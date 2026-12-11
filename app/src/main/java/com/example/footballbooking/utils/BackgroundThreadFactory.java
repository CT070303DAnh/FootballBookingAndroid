package com.example.footballbooking.utils;

import android.os.Process;

import androidx.annotation.NonNull;

import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * ThreadFactory chuẩn cho các luồng nền trong ứng dụng Android.
 *
 * Hạ độ ưu tiên luồng xuống {@link Process#THREAD_PRIORITY_BACKGROUND} (Linux nice = +10)
 * để bộ lập lịch nhân Linux (CFS) luôn ưu tiên CPU cho Main Thread (UI) và RenderThread
 * khi người dùng đang cuộn hoặc tương tác giao diện.
 */
public final class BackgroundThreadFactory implements ThreadFactory {

    private final String prefix;
    private final AtomicInteger counter = new AtomicInteger(1);

    public BackgroundThreadFactory(@NonNull String prefix) {
        this.prefix = prefix;
    }

    @Override
    public Thread newThread(@NonNull Runnable r) {
        Runnable wrapped = () -> {
            try {
                Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND);
            } catch (Throwable ignored) {
                // Cho phép chạy an toàn trên unit test JVM không có Android Process native
            }
            r.run();
        };
        Thread thread = new Thread(wrapped, prefix + "-" + counter.getAndIncrement());
        thread.setDaemon(true);
        return thread;
    }
}
