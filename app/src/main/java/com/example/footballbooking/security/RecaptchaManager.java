package com.example.footballbooking.security;

import android.app.Application;
import android.util.Log;

import com.example.footballbooking.BuildConfig;
import com.google.android.gms.tasks.Task;
import com.google.android.recaptcha.Recaptcha;
import com.google.android.recaptcha.RecaptchaAction;
import com.google.android.recaptcha.RecaptchaTasksClient;

import java.util.function.Consumer;

/**
 * RecaptchaManager — Quản lý vòng đời Google Cloud reCAPTCHA Enterprise Android SDK (mục 3.5).
 *
 * THIẾT KẾ HIỆU NĂNG & BẢO MẬT:
 * - Khởi tạo trước (warm-up) bằng Recaptcha.fetchTaskClient() một lần duy nhất
 *   ở mức Application để tránh trễ UI khi người dùng bấm Đăng nhập / Đăng ký / Quên mật khẩu.
 * - Mỗi hành động dùng RecaptchaAction riêng biệt (LOGIN, SIGNUP, PASSWORD_RESET,
 *   CREATE_PAYMENT, SUBMIT_REVIEW) để Backend đối chiếu chống đánh tráo token giữa các luồng.
 * - Timeout mặc định 10 giây tránh treo UI khi mạng chậm.
 */
public final class RecaptchaManager {

    private static final String TAG = "RecaptchaManager";
    private static final long EXECUTE_TIMEOUT_MS = 10_000L;

    public static final RecaptchaAction ACTION_LOGIN = RecaptchaAction.LOGIN;
    public static final RecaptchaAction ACTION_SIGNUP = RecaptchaAction.SIGNUP;
    public static final RecaptchaAction ACTION_PASSWORD_RESET = RecaptchaAction.custom("PASSWORD_RESET");
    public static final RecaptchaAction ACTION_CREATE_PAYMENT = RecaptchaAction.custom("CREATE_PAYMENT");
    public static final RecaptchaAction ACTION_SUBMIT_REVIEW = RecaptchaAction.custom("SUBMIT_REVIEW");

    private static volatile RecaptchaManager instance;

    private volatile RecaptchaTasksClient tasksClient;
    private volatile Task<RecaptchaTasksClient> pendingInitTask;

    private RecaptchaManager() {}

    public static RecaptchaManager getInstance() {
        if (instance == null) {
            synchronized (RecaptchaManager.class) {
                if (instance == null) {
                    instance = new RecaptchaManager();
                }
            }
        }
        return instance;
    }

    public boolean isConfigured() {
        return BuildConfig.RECAPTCHA_SITE_KEY != null
                && !BuildConfig.RECAPTCHA_SITE_KEY.trim().isEmpty();
    }

    /** Khởi tạo trước client ngay khi mở Login/Register để sẵn sàng khi người dùng thao tác. */
    public synchronized void warmUp(Application application) {
        if (!isConfigured() || application == null || tasksClient != null) return;
        if (pendingInitTask != null && !pendingInitTask.isComplete()) return;

        pendingInitTask = Recaptcha.fetchTaskClient(application, BuildConfig.RECAPTCHA_SITE_KEY)
                .addOnSuccessListener(client -> {
                    tasksClient = client;
                    Log.d(TAG, "reCAPTCHA client initialized");
                })
                .addOnFailureListener(e -> {
                    pendingInitTask = null;
                    Log.w(TAG, "reCAPTCHA init failed: " + e.getMessage());
                });
    }

    /**
     * Xin token reCAPTCHA dùng 1 lần cho hành động cụ thể.
     * Nếu Site Key chưa cấu hình (chỉ trong test cục bộ), trả về null để luồng dev xử lý.
     */
    public void execute(Application application,
                        RecaptchaAction action,
                        Consumer<String> onToken,
                        Consumer<String> onError) {
        if (!isConfigured()) {
            if (onToken != null) onToken.accept(null);
            return;
        }
        RecaptchaTasksClient readyClient = tasksClient;
        if (readyClient != null) {
            runExecuteTask(readyClient, action, onToken, onError);
            return;
        }
        if (application == null) {
            if (onError != null) onError.accept("Không khởi tạo được reCAPTCHA.");
            return;
        }
        Recaptcha.fetchTaskClient(application, BuildConfig.RECAPTCHA_SITE_KEY)
                .addOnSuccessListener(client -> {
                    tasksClient = client;
                    runExecuteTask(client, action, onToken, onError);
                })
                .addOnFailureListener(e -> {
                    Log.w(TAG, "reCAPTCHA fetchClient failed: " + e.getMessage());
                    if (onError != null) {
                        onError.accept("Không khởi tạo được xác thực reCAPTCHA. Vui lòng kiểm tra mạng.");
                    }
                });
    }

    private void runExecuteTask(RecaptchaTasksClient client,
                                RecaptchaAction action,
                                Consumer<String> onToken,
                                Consumer<String> onError) {
        client.executeTask(action, EXECUTE_TIMEOUT_MS)
                .addOnSuccessListener(token -> {
                    if (onToken != null) onToken.accept(token);
                })
                .addOnFailureListener(e -> {
                    Log.w(TAG, "reCAPTCHA execute failed for action=" + action.getAction()
                            + ": " + e.getMessage());
                    if (onError != null) {
                        onError.accept("Xác thực chống bot (reCAPTCHA) thất bại. Vui lòng thử lại.");
                    }
                });
    }
}
