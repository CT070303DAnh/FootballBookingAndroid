package com.example.footballbooking.data.remote;

import com.example.footballbooking.data.remote.api.WeatherApiService;
import com.example.footballbooking.data.remote.api.PaymentApi;
import com.example.footballbooking.data.remote.api.ReviewApi;
import com.example.footballbooking.data.remote.api.AdminUserApi;
import com.example.footballbooking.data.remote.api.OwnerPitchApi;
import com.example.footballbooking.data.remote.api.SecurityApi;
import com.example.footballbooking.utils.Constants;

import okhttp3.ConnectionPool;
import okhttp3.OkHttpClient;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import java.util.concurrent.TimeUnit;

/**
 * RetrofitClient — Singleton factory tạo Retrofit instances.
 *
 * THIẾT KẾ:
 * - 1 OkHttpClient nền duy nhất (shared ConnectionPool + Dispatcher) dùng chung
 *   cho toàn ứng dụng qua newBuilder() để tái sử dụng kết nối TCP/TLS (HTTP Keep-Alive).
 * - Logging interceptor chỉ bật ở DEBUG build và KHÔNG gắn lên paymentHttpClient.
 * - Payment client tắt followRedirects(false) để tránh lộ Authorization header.
 */
public class RetrofitClient {

    static final int MAX_IDLE_CONNECTIONS = 5;
    static final long KEEP_ALIVE_MINUTES = 5L;

    private static RetrofitClient instance;

    private final OkHttpClient sharedBaseClient;
    private final OkHttpClient weatherHttpClient;
    private final OkHttpClient paymentHttpClient;
    private final WeatherApiService weatherApiService;
    private final PaymentApi paymentApi;
    private final ReviewApi reviewApi;
    private final AdminUserApi adminUserApi;
    private final SecurityApi securityApi;
    private final OwnerPitchApi ownerPitchApi;

    private RetrofitClient() {
        // Logging interceptor (chỉ log mức BASIC ở debug, ẩn Authorization, tắt hẳn ở release)
        HttpLoggingInterceptor loggingInterceptor = new HttpLoggingInterceptor();
        loggingInterceptor.redactHeader("Authorization");
        loggingInterceptor.setLevel(
                com.example.footballbooking.BuildConfig.DEBUG
                        ? HttpLoggingInterceptor.Level.BASIC
                        : HttpLoggingInterceptor.Level.NONE
        );

        // Client nền duy nhất: giữ chung 1 ConnectionPool (5 kết nối nhàn rỗi / 5 phút)
        // và 1 Dispatcher cho mọi dịch vụ HTTP trong app.
        sharedBaseClient = new OkHttpClient.Builder()
                .connectionPool(new ConnectionPool(
                        MAX_IDLE_CONNECTIONS, KEEP_ALIVE_MINUTES, TimeUnit.MINUTES))
                .connectTimeout(15, TimeUnit.SECONDS)
                .retryOnConnectionFailure(true)
                .build();

        // Phái sinh qua newBuilder(): chia sẻ cùng ConnectionPool & Dispatcher
        weatherHttpClient = sharedBaseClient.newBuilder()
                .addInterceptor(loggingInterceptor)
                .readTimeout(15, TimeUnit.SECONDS)
                .writeTimeout(15, TimeUnit.SECONDS)
                .build();

        // Luồng thanh toán chia sẻ ConnectionPool nhưng giữ chính sách bảo mật riêng:
        // không ghi log HTTP và chặn tự động chuyển hướng.
        paymentHttpClient = sharedBaseClient.newBuilder()
                .readTimeout(20, TimeUnit.SECONDS)
                .writeTimeout(20, TimeUnit.SECONDS)
                .followRedirects(false)
                .build();

        // Retrofit instance cho Weather API
        Retrofit weatherRetrofit = new Retrofit.Builder()
                .baseUrl(Constants.WEATHER_BASE_URL)
                .client(weatherHttpClient)
                .addConverterFactory(GsonConverterFactory.create())
                .build();

        weatherApiService = weatherRetrofit.create(WeatherApiService.class);

        paymentApi = new Retrofit.Builder()
                .baseUrl(com.example.footballbooking.BuildConfig.PAYMENT_BASE_URL)
                .client(paymentHttpClient)
                .addConverterFactory(GsonConverterFactory.create())
                .build().create(PaymentApi.class);

        reviewApi = new Retrofit.Builder()
                .baseUrl(com.example.footballbooking.BuildConfig.PAYMENT_BASE_URL)
                .client(weatherHttpClient)
                .addConverterFactory(GsonConverterFactory.create())
                .build().create(ReviewApi.class);

        adminUserApi = new Retrofit.Builder()
                .baseUrl(com.example.footballbooking.BuildConfig.PAYMENT_BASE_URL)
                .client(weatherHttpClient)
                .addConverterFactory(GsonConverterFactory.create())
                .build().create(AdminUserApi.class);

        // Security API dùng paymentHttpClient (không log HTTP, không followRedirects)
        securityApi = new Retrofit.Builder()
                .baseUrl(com.example.footballbooking.BuildConfig.PAYMENT_BASE_URL)
                .client(paymentHttpClient)
                .addConverterFactory(GsonConverterFactory.create())
                .build().create(SecurityApi.class);

        ownerPitchApi = new Retrofit.Builder()
                .baseUrl(com.example.footballbooking.BuildConfig.PAYMENT_BASE_URL)
                .client(paymentHttpClient)
                .addConverterFactory(GsonConverterFactory.create())
                .build().create(OwnerPitchApi.class);
    }

    public static synchronized RetrofitClient getInstance() {
        if (instance == null) instance = new RetrofitClient();
        return instance;
    }

    public WeatherApiService getWeatherApiService() {
        return weatherApiService;
    }

    public PaymentApi getPaymentApi() { return paymentApi; }

    public ReviewApi getReviewApi() { return reviewApi; }

    public AdminUserApi getAdminUserApi() { return adminUserApi; }

    public SecurityApi getSecurityApi() { return securityApi; }

    public OwnerPitchApi getOwnerPitchApi() { return ownerPitchApi; }

    OkHttpClient getWeatherHttpClient() {
        return weatherHttpClient;
    }

    OkHttpClient getPaymentHttpClient() {
        return paymentHttpClient;
    }
}
