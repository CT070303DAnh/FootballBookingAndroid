package com.example.footballbooking.data.remote;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import okhttp3.ConnectionPool;
import okhttp3.Interceptor;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.logging.HttpLoggingInterceptor;

/**
 * Kiểm chứng tối ưu OkHttp ConnectionPool & Dispatcher dùng chung trong RetrofitClient,
 * và đo đối chứng số lần bắt tay TCP + độ trễ giữa có/không tái sử dụng kết nối (Keep-Alive).
 */
public class OkHttpConnectionPoolTest {

    @Test
    public void retrofitClientSharesConnectionPoolAndDispatcherWithSecurePaymentConfig() {
        RetrofitClient singleton = RetrofitClient.getInstance();
        OkHttpClient weather = singleton.getWeatherHttpClient();
        OkHttpClient payment = singleton.getPaymentHttpClient();

        // Dùng chung đúng 1 ConnectionPool và 1 Dispatcher (nhờ newBuilder())
        assertSame("Weather và Payment phải chia sẻ cùng ConnectionPool",
                weather.connectionPool(), payment.connectionPool());
        assertSame("Weather và Payment phải chia sẻ cùng Dispatcher",
                weather.dispatcher(), payment.dispatcher());

        // Cấu hình riêng vẫn được bảo toàn
        assertEquals(15_000, weather.readTimeoutMillis());
        assertEquals(20_000, payment.readTimeoutMillis());
        assertEquals(20_000, payment.writeTimeoutMillis());
        assertFalse("Payment client không được tự động theo dõi redirect",
                payment.followRedirects());
        assertTrue("Weather client giữ mặc định followRedirects",
                weather.followRedirects());

        // Đảm bảo Payment client không gắn HttpLoggingInterceptor (tránh lộ Authorization token)
        for (Interceptor interceptor : payment.interceptors()) {
            assertFalse("Payment client không được gắn HttpLoggingInterceptor",
                    interceptor instanceof HttpLoggingInterceptor);
        }
    }

    @Test
    public void connectionPoolReusesSingleTcpConnectionAcrossTwentyRequests() throws Exception {
        final int requestsPerRound = 20;
        final int warmupRounds = 3;
        final int measuredRounds = 11;

        try (CountingKeepAliveServer server = new CountingKeepAliveServer()) {
            String url = "http://127.0.0.1:" + server.getPort() + "/ping";

            // Warm-up JIT
            for (int r = 0; r < warmupRounds; r++) {
                runWithNewClientPerRequest(url, 5);
                runWithPooledClient(url, 5);
            }

            double[] unpooledMs = new double[measuredRounds];
            double[] pooledMs = new double[measuredRounds];
            int unpooledAccepts = 0;
            int pooledAccepts = 0;

            for (int r = 0; r < measuredRounds; r++) {
                server.resetAccepts();
                long t0 = System.nanoTime();
                runWithNewClientPerRequest(url, requestsPerRound);
                unpooledMs[r] = (System.nanoTime() - t0) / 1_000_000.0;
                unpooledAccepts = server.getAccepts();

                server.resetAccepts();
                long t1 = System.nanoTime();
                runWithPooledClient(url, requestsPerRound);
                pooledMs[r] = (System.nanoTime() - t1) / 1_000_000.0;
                pooledAccepts = server.getAccepts();
            }

            Arrays.sort(unpooledMs);
            Arrays.sort(pooledMs);
            double medianUnpooled = unpooledMs[measuredRounds / 2];
            double medianPooled = pooledMs[measuredRounds / 2];

            System.out.printf(
                    "OKHTTP_POOL_BENCH requests=%d unpooled_tcp=%d pooled_tcp=%d "
                            + "unpooled_median_ms=%.2f pooled_median_ms=%.2f speedup=%.2fx%n",
                    requestsPerRound, unpooledAccepts, pooledAccepts,
                    medianUnpooled, medianPooled, medianUnpooled / medianPooled);

            assertEquals("Không tái dùng kết nối phải mở 20 kết nối TCP cho 20 request",
                    requestsPerRound, unpooledAccepts);
            assertEquals("ConnectionPool Keep-Alive chỉ mở đúng 1 kết nối TCP cho 20 request",
                    1, pooledAccepts);
        }
    }

    private static void runWithNewClientPerRequest(String url, int count) throws IOException {
        for (int i = 0; i < count; i++) {
            OkHttpClient client = new OkHttpClient.Builder()
                    .connectionPool(new ConnectionPool(0, 1, TimeUnit.MILLISECONDS))
                    .build();
            try (Response resp = client.newCall(new Request.Builder()
                    .url(url).header("Connection", "close").build()).execute()) {
                assertEquals(200, resp.code());
                resp.body().string();
            } finally {
                client.connectionPool().evictAll();
                client.dispatcher().executorService().shutdown();
            }
        }
    }

    private static void runWithPooledClient(String url, int count) throws IOException {
        OkHttpClient shared = new OkHttpClient.Builder()
                .connectionPool(new ConnectionPool(5, 5, TimeUnit.MINUTES))
                .build();
        OkHttpClient derived = shared.newBuilder().followRedirects(false).build();
        try {
            for (int i = 0; i < count; i++) {
                // Luân phiên gọi qua 2 client kế thừa cùng ConnectionPool (như Weather & Payment)
                OkHttpClient caller = (i % 2 == 0) ? shared : derived;
                try (Response resp = caller.newCall(new Request.Builder().url(url).build()).execute()) {
                    assertEquals(200, resp.code());
                    resp.body().string();
                }
            }
        } finally {
            shared.connectionPool().evictAll();
            shared.dispatcher().executorService().shutdown();
        }
    }

    /** Máy chủ HTTP/1.1 Keep-Alive tối giản trên loopback để đếm chính xác số kết nối TCP mở mới. */
    private static final class CountingKeepAliveServer implements AutoCloseable {
        private static final byte[] BODY = "{\"ok\":true}".getBytes(StandardCharsets.UTF_8);
        private static final byte[] KEEP_ALIVE_RESP = (
                "HTTP/1.1 200 OK\r\n"
                        + "Content-Type: application/json\r\n"
                        + "Content-Length: " + BODY.length + "\r\n"
                        + "Connection: keep-alive\r\n\r\n"
                        + "{\"ok\":true}").getBytes(StandardCharsets.UTF_8);
        private static final byte[] CLOSE_RESP = (
                "HTTP/1.1 200 OK\r\n"
                        + "Content-Type: application/json\r\n"
                        + "Content-Length: " + BODY.length + "\r\n"
                        + "Connection: close\r\n\r\n"
                        + "{\"ok\":true}").getBytes(StandardCharsets.UTF_8);

        private final ServerSocket serverSocket;
        private final ExecutorService workers = Executors.newCachedThreadPool();
        private final AtomicBoolean running = new AtomicBoolean(true);
        private final AtomicInteger accepts = new AtomicInteger(0);
        private final Thread acceptThread;

        CountingKeepAliveServer() throws IOException {
            serverSocket = new ServerSocket(0, 64, InetAddress.getByName("127.0.0.1"));
            acceptThread = new Thread(this::acceptLoop, "okhttp-bench-server");
            acceptThread.setDaemon(true);
            acceptThread.start();
        }

        int getPort() { return serverSocket.getLocalPort(); }
        void resetAccepts() { accepts.set(0); }
        int getAccepts() { return accepts.get(); }

        private void acceptLoop() {
            while (running.get()) {
                try {
                    Socket socket = serverSocket.accept();
                    accepts.incrementAndGet();
                    workers.execute(() -> handleSocket(socket));
                } catch (IOException ignored) {
                    // Server đóng khi kết thúc test
                }
            }
        }

        private void handleSocket(Socket socket) {
            try (Socket s = socket;
                 BufferedReader in = new BufferedReader(
                         new InputStreamReader(s.getInputStream(), StandardCharsets.US_ASCII));
                 OutputStream out = s.getOutputStream()) {
                while (running.get()) {
                    String requestLine = in.readLine();
                    if (requestLine == null) break;
                    boolean clientWantsClose = false;
                    String header;
                    while ((header = in.readLine()) != null && !header.isEmpty()) {
                        if (header.equalsIgnoreCase("Connection: close")) {
                            clientWantsClose = true;
                        }
                    }
                    out.write(clientWantsClose ? CLOSE_RESP : KEEP_ALIVE_RESP);
                    out.flush();
                    if (clientWantsClose) break;
                }
            } catch (IOException ignored) {
            }
        }

        @Override
        public void close() throws IOException {
            running.set(false);
            serverSocket.close();
            workers.shutdownNow();
        }
    }
}
