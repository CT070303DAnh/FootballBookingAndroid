package com.example.footballbooking.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.text.Html;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.example.footballbooking.data.repository.SecurityRepository;
import com.example.footballbooking.databinding.ActivityLoginBinding;
import com.example.footballbooking.security.RecaptchaManager;
import com.example.footballbooking.security.SecureLocalStore;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

/**
 * LoginActivity — Màn hình đăng nhập.
 *
 * PATTERN: Observe LiveData từ ViewModel.
 * Activity KHÔNG chứa business logic.
 * Tất cả validation và Firebase call nằm trong ViewModel/Repository.
 */
public class LoginActivity extends AppCompatActivity {

    private ActivityLoginBinding binding;
    private AuthViewModel authViewModel;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityLoginBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        // Khởi tạo ViewModel
        authViewModel = new ViewModelProvider(this).get(AuthViewModel.class);
        // Khởi tạo trước reCAPTCHA Enterprise SDK để tránh trễ khi bấm Đăng nhập
        RecaptchaManager.getInstance().warmUp(getApplication());

        setupUI();
        observeViewModel();
    }

    private void setupUI() {
        // Kiểm tra nếu có lỗi từ SplashActivity (ví dụ bị Blocked)
        String splashError = getIntent().getStringExtra("ERROR_MESSAGE");
        if (splashError != null) {
            showError(splashError);
        }

        // Khôi phục email đăng nhập gần nhất từ kho mã hóa AndroidKeyStore AES-256-GCM
        SecureLocalStore.getInstance(this).getStringAsync("last_login_email", email -> {
            if (binding != null && email != null && !email.isEmpty()
                    && (binding.etEmail.getText() == null || binding.etEmail.getText().toString().isEmpty())) {
                binding.etEmail.setText(email);
            }
        });

        // Render HTML cho text "Chưa có tài khoản? Đăng ký ngay"
        binding.tvGoRegister.setText(Html.fromHtml(
                getString(com.example.footballbooking.R.string.text_no_account),
                Html.FROM_HTML_MODE_COMPACT));

        // Nút Đăng nhập
        binding.btnLogin.setOnClickListener(v -> attemptLogin());

        // Enter key trên keyboard cũng trigger login
        binding.etPassword.setOnEditorActionListener((v, actionId, event) -> {
            attemptLogin();
            return true;
        });

        // Điều hướng sang màn hình Đăng ký
        binding.tvGoRegister.setOnClickListener(v -> {
            startActivity(new Intent(this, RegisterActivity.class));
            overridePendingTransition(android.R.anim.slide_in_left,
                                       android.R.anim.slide_out_right);
        });

        // Quên mật khẩu — luồng Email OTP (3.3) -> HS256 Reset JWT (3.1) -> Đặt mật khẩu mới
        binding.tvForgotPassword.setOnClickListener(v -> showForgotPasswordEmailDialog());
    }

    private void observeViewModel() {
        authViewModel.getAuthResult().observe(this, resource -> {
            if (resource == null) return;

            switch (resource.status) {
                case LOADING:
                    showLoading(true);
                    break;

                case SUCCESS:
                    showLoading(false);
                    if (resource.data != null) {
                        if (resource.data.getEmail() != null) {
                            SecureLocalStore.getInstance(this).putStringAsync(
                                    "last_login_email", resource.data.getEmail(), null);
                        }
                        // Phân quyền điều hướng
                        navigateByRole(resource.data.getRole());
                    }
                    break;

                case ERROR:
                    showLoading(false);
                    showError(resource.message);
                    break;
            }
        });
    }

    private void attemptLogin() {
        // Clear error trước
        hideError();

        String email    = binding.etEmail.getText() != null
                          ? binding.etEmail.getText().toString().trim() : "";
        String password = binding.etPassword.getText() != null
                          ? binding.etPassword.getText().toString() : "";

        // Validate input ở ViewModel
        String validationError = authViewModel.validateLoginInput(email, password);
        if (validationError != null) {
            showError(validationError);
            return;
        }

        // 3.5 reCAPTCHA v3 / Enterprise: lấy token và chấm điểm rủi ro ở Backend trước khi login
        if (!RecaptchaManager.getInstance().isConfigured()) {
            authViewModel.loginWithEmail(email, password);
            return;
        }
        showLoading(true);
        RecaptchaManager.getInstance().execute(
                getApplication(),
                RecaptchaManager.ACTION_LOGIN,
                token -> SecurityRepository.getInstance().verifyRecaptcha(token, "LOGIN", res -> {
                    if (isFinishing() || isDestroyed() || res.isLoading()) return;
                    if (res.isSuccess() && res.data != null && !"block".equals(res.data.decision)) {
                        authViewModel.loginWithEmail(email, password);
                    } else {
                        showLoading(false);
                        showError(res.message != null
                                ? res.message
                                : "Yêu cầu bị từ chối bởi bảo vệ chống bot (reCAPTCHA).");
                    }
                }),
                errMsg -> {
                    if (isFinishing() || isDestroyed()) return;
                    showLoading(false);
                    showError(errMsg);
                }
        );
    }

    private void navigateByRole(String role) {
        RoleDestination destination = RoleDestination.fromRole(role);
        if (destination == RoleDestination.ADMIN) {
            startActivity(new Intent(this,
                    com.example.footballbooking.ui.admin.AdminDashboardActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            finish();
        } else if (destination == RoleDestination.OWNER) {
            startActivity(new Intent(this,
                    com.example.footballbooking.ui.owner.OwnerDashboardActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            finish();
        } else if (destination == RoleDestination.PENDING) {
            // Chủ sân chờ Admin duyệt — chưa vào được Dashboard
            com.example.footballbooking.data.repository.AuthRepository.getInstance().logout();
            showError("Tài khoản chủ sân đang chờ Admin xét duyệt. Vui lòng đăng nhập lại sau khi được duyệt.");
        } else if (destination == RoleDestination.CUSTOMER) {
            // customer (mặc định)
            startActivity(new Intent(this, com.example.footballbooking.ui.customer.CustomerMainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            finish();
        } else {
            com.example.footballbooking.data.repository.AuthRepository.getInstance().logout();
            showError("Quyền tài khoản không hợp lệ. Vui lòng liên hệ quản trị viên.");
        }
    }

    private void showLoading(boolean isLoading) {
        binding.btnLogin.setEnabled(!isLoading);
        binding.progressLogin.setVisibility(isLoading ? View.VISIBLE : View.GONE);
        binding.btnLogin.setText(isLoading ? "Đang đăng nhập…" : getString(
                com.example.footballbooking.R.string.btn_login));
    }

    private void showError(String message) {
        binding.tvError.setVisibility(View.VISIBLE);
        binding.tvError.setText(message);
        // Animate shake effect
        binding.tvError.animate()
                .translationX(-10f).setDuration(50)
                .withEndAction(() -> binding.tvError.animate()
                        .translationX(10f).setDuration(50)
                        .withEndAction(() -> binding.tvError.animate()
                                .translationX(0f).setDuration(50).start())
                        .start())
                .start();
    }

    private void hideError() {
        binding.tvError.setVisibility(View.GONE);
        binding.tvError.setText("");
        // Clear TextInputLayout errors
        binding.tilEmail.setError(null);
        binding.tilPassword.setError(null);
    }

    // ============================================================
    // QUÊN MẬT KHẨU QUA EMAIL OTP + HS256 STEP-UP JWT (3.1 & 3.3)
    // ============================================================

    private void showForgotPasswordEmailDialog() {
        EditText etEmail = new EditText(this);
        etEmail.setHint("Nhập email tài khoản");
        etEmail.setInputType(InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        if (binding.etEmail.getText() != null) {
            etEmail.setText(binding.etEmail.getText().toString().trim());
        }
        LinearLayout box = paddedContainer(etEmail);

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle("Quên mật khẩu (OTP)")
                .setMessage("Hệ thống sẽ gửi mã OTP 6 chữ số có hiệu lực 5 phút tới email của bạn.")
                .setView(box)
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Gửi mã OTP", null)
                .create();

        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String email = etEmail.getText() == null ? "" : etEmail.getText().toString().trim();
            if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                etEmail.setError("Email không đúng định dạng");
                return;
            }
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
            RecaptchaManager.getInstance().execute(
                    getApplication(),
                    RecaptchaManager.ACTION_PASSWORD_RESET,
                    recaptchaToken -> SecurityRepository.getInstance().requestPasswordResetOtp(
                            email, recaptchaToken, resource -> {
                                if (isFinishing() || isDestroyed() || resource.isLoading()) return;
                                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                                if (resource.isSuccess() && resource.data != null) {
                                    dialog.dismiss();
                                    String hint = resource.data.devOtp != null
                                            ? " (Dev OTP: " + resource.data.devOtp + ")" : "";
                                    Toast.makeText(this, "Đã gửi yêu cầu OTP" + hint, Toast.LENGTH_LONG).show();
                                    showVerifyOtpAndResetDialog(email, resource.data.challengeId);
                                } else if (resource.isError()) {
                                    Snackbar.make(binding.getRoot(),
                                            resource.message != null ? resource.message : "Không thể gửi OTP",
                                            Snackbar.LENGTH_LONG).show();
                                }
                            }),
                    errMsg -> {
                        if (isFinishing() || isDestroyed()) return;
                        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                        Snackbar.make(binding.getRoot(), errMsg, Snackbar.LENGTH_LONG).show();
                    });
        }));
        dialog.show();
    }

    private void showVerifyOtpAndResetDialog(String email, String challengeId) {
        EditText etOtp = new EditText(this);
        etOtp.setHint("Mã OTP 6 chữ số");
        etOtp.setInputType(InputType.TYPE_CLASS_NUMBER);

        EditText etNewPassword = new EditText(this);
        etNewPassword.setHint("Mật khẩu mới (≥8 ký tự, có chữ hoa, thường, số)");
        etNewPassword.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);

        LinearLayout box = paddedContainer(etOtp, etNewPassword);

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle("Xác nhận OTP & Mật khẩu mới")
                .setMessage("Nhập mã OTP 6 số đã gửi về " + email + " và mật khẩu mới.")
                .setView(box)
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Đặt lại mật khẩu", null)
                .create();

        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String otp = etOtp.getText() == null ? "" : etOtp.getText().toString().trim();
            String newPass = etNewPassword.getText() == null ? "" : etNewPassword.getText().toString();
            if (!otp.matches("^[0-9]{6}$")) {
                etOtp.setError("Mã OTP phải gồm đúng 6 chữ số");
                return;
            }
            if (newPass.length() < 8) {
                etNewPassword.setError("Mật khẩu tối thiểu 8 ký tự");
                return;
            }
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
            SecurityRepository.getInstance().verifyPasswordResetOtp(challengeId, email, otp, verifyRes -> {
                if (isFinishing() || isDestroyed() || verifyRes.isLoading()) return;
                if (!verifyRes.isSuccess() || verifyRes.data == null || verifyRes.data.resetToken == null) {
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                    etOtp.setError(verifyRes.message != null ? verifyRes.message : "Mã OTP không hợp lệ");
                    return;
                }
                SecurityRepository.getInstance().confirmPasswordReset(
                        verifyRes.data.resetToken, newPass, confirmRes -> {
                            if (isFinishing() || isDestroyed() || confirmRes.isLoading()) return;
                            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                            if (confirmRes.isSuccess()) {
                                dialog.dismiss();
                                Snackbar.make(binding.getRoot(),
                                        "Đặt lại mật khẩu thành công. Vui lòng đăng nhập lại.",
                                        Snackbar.LENGTH_LONG).show();
                            } else {
                                etNewPassword.setError(confirmRes.message != null
                                        ? confirmRes.message : "Đặt lại mật khẩu thất bại");
                            }
                        });
            });
        }));
        dialog.show();
    }

    private LinearLayout paddedContainer(View... views) {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 20, 48, 8);
        for (View view : views) {
            layout.addView(view);
        }
        return layout;
    }
}
