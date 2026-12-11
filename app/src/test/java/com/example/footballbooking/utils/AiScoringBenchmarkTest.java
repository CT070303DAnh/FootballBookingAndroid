package com.example.footballbooking.utils;

import static org.junit.Assert.assertEquals;

import com.example.footballbooking.data.model.Pitch;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Micro-benchmark AI Scoring trên JVM: bản cũ (xếp hạng toàn bộ + tạo câu lý
 * giải cho mọi sân) so với bản tối ưu (min-heap top-K, chỉ tạo câu cho K sân).
 *
 * Chạy: gradlew :app:testDebugUnitTest --tests "*AiScoringBenchmarkTest" -Pbenchmark
 * Kết quả in ra và ghi vào app/build/benchmark/ai_scoring.txt
 *
 * Đây là số đo trên JVM của máy tính, không phải trên điện thoại; giá trị
 * tuyệt đối sẽ khác, nhưng tỷ lệ cải thiện phản ánh độ phức tạp thuật toán.
 */
public class AiScoringBenchmarkTest {

    private static final int K = 10;
    private static volatile Object sink;

    private interface Ranker { List<AiScoringEngine.ScoredPitch> run(); }

    /** Trả về thời gian trung vị (µs) của nhiều lần đo, sau khi warm-up JIT. */
    private static double medianMicros(Ranker ranker, int warmup, int runs) {
        for (int i = 0; i < warmup; i++) sink = ranker.run();
        double[] samples = new double[runs];
        for (int i = 0; i < runs; i++) {
            long start = System.nanoTime();
            sink = ranker.run();
            samples[i] = (System.nanoTime() - start) / 1_000.0;
        }
        Arrays.sort(samples);
        return samples[runs / 2];
    }

    /**
     * Số byte cấp phát trung bình mỗi lần chạy. Unit test Android biên dịch với
     * android.jar (không có java.lang.management) nên gọi qua reflection; khi
     * chạy là JVM đầy đủ.
     */
    private static long allocatedBytes(Ranker ranker) throws Exception {
        Object bean = Class.forName("java.lang.management.ManagementFactory")
                .getMethod("getThreadMXBean").invoke(null);
        java.lang.reflect.Method allocated = Class.forName("com.sun.management.ThreadMXBean")
                .getMethod("getThreadAllocatedBytes", long.class);
        long id = Thread.currentThread().getId();
        long before = (long) allocated.invoke(bean, id);
        for (int i = 0; i < 20; i++) sink = ranker.run();
        return ((long) allocated.invoke(bean, id) - before) / 20;
    }

    @Test public void benchmarkLegacyVersusTopK() throws Exception {
        if (System.getProperty("benchmark") == null) return; // bỏ qua trong lần test thường

        StringBuilder report = new StringBuilder();
        report.append(String.format(Locale.US, "%8s | %14s | %14s | %7s | %13s | %13s%n",
                "So san", "Cu (us)", "Moi (us)", "Nhanh", "Cu (KB cap)", "Moi (KB cap)"));
        report.append("---------+----------------+----------------+---------+---------------+--------------\n");

        for (int n : new int[]{50, 200, 1_000, 5_000, 20_000}) {
            List<Pitch> pitches = AiScoringFixtures.pitches(n, 42);
            Map<String, Integer> history = AiScoringFixtures.history(n, 42);
            Ranker legacy = () -> LegacyAiScoringEngine.top(pitches,
                    AiScoringFixtures.USER_LAT, AiScoringFixtures.USER_LNG, null, history, K);
            Ranker optimized = () -> AiScoringEngine.rankTopPitches(pitches,
                    AiScoringFixtures.USER_LAT, AiScoringFixtures.USER_LNG, null, history, K);

            assertEquals(legacy.run().get(0).pitch.getPitchId(), optimized.run().get(0).pitch.getPitchId());

            int runs = n >= 5_000 ? 31 : 101;
            double legacyUs = medianMicros(legacy, runs, runs);
            double optimizedUs = medianMicros(optimized, runs, runs);
            report.append(String.format(Locale.US, "%8d | %14.1f | %14.1f | %6.1fx | %13.1f | %13.1f%n",
                    n, legacyUs, optimizedUs, legacyUs / optimizedUs,
                    allocatedBytes(legacy) / 1024.0, allocatedBytes(optimized) / 1024.0));
        }

        System.out.println(report);
        java.io.File out = new java.io.File("build/benchmark/ai_scoring.txt");
        out.getParentFile().mkdirs();
        try (java.io.Writer w = new java.io.OutputStreamWriter(
                new java.io.FileOutputStream(out), java.nio.charset.StandardCharsets.UTF_8)) {
            w.write("JVM " + System.getProperty("java.version") + ", K=" + K + ", trung vi\n");
            w.write(report.toString());
        }
    }
}
