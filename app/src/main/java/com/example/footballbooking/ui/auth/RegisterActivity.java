package com.example.footballbooking.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.text.Html;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.example.footballbooking.data.repository.SecurityRepository;
import com.example.footballbooking.databinding.ActivityRegisterBinding;
import com.example.footballbooking.security.RecaptchaManager;

/**
 * RegisterActivity — Màn hình đăng ký tài khoản Customer / Owner (kèm 3.5 reCAPTCHA).
 */
public class RegisterActivity extends AppCompatActivity {

    private ActivityRegisterBinding binding;
    private AuthViewModel authViewModel;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityRegisterBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        authViewModel = new ViewModelProvider(this).get(AuthViewModel.class);
        RecaptchaManager.getInstance().warmUp(getApplication());

        setupUI();
        observeViewModel();
    }

    private void setupUI() {
        binding.tvGoLogin.setText(Html.fromHtml(
                getString(com.example.footballbooking.R.string.text_have_account),
                Html.FROM_HTML_MODE_COMPACT));

        binding.btnBack.setOnClickListener(v -> {
            finish();
            overridePendingTransition(android.R.anim.slide_in_left,
                                       android.R.anim.slide_out_right);
        });

        binding.etConfirmPassword.setOnEditorActionListener((v, actionId, event) -> {
            attemptRegister();
            return true;
        });

        binding.btnRegister.setOnClickListener(v -> attemptRegister());

        binding.tvGoLogin.setOnClickListener(v -> {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
        });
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
                        if (com.example.footballbooking.utils.Constants.ROLE_OWNER_PENDING.equals(resource.data.getRole())) {
                            android.widget.Toast.makeText(this, "Đăng ký thành công! Vui lòng chờ Admin xét duyệt.", android.widget.Toast.LENGTH_LONG).show();
                        } else {
                            android.widget.Toast.makeText(this, "Đăng ký thành công!", android.widget.Toast.LENGTH_SHORT).show();
                        }
                        com.example.footballbooking.data.repository.AuthRepository.getInstance().logout();
                        Intent intent = new Intent(this, LoginActivity.class);
                        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK |
                                        Intent.FLAG_ACTIVITY_CLEAR_TASK);
                        startActivity(intent);
                    }
                    break;

                case ERROR:
                    showLoading(false);
                    showError(resource.message);
                    break;
            }
        });
    }

    private void attemptRegister() {
        hideError();

        String displayName      = getText(binding.etDisplayName);
        String phone            = getText(binding.etPhone);
        String email            = getText(binding.etEmail);
        String password         = getText(binding.etPassword);
        String confirmPassword  = getText(binding.etConfirmPassword);

        String role = com.example.footballbooking.utils.Constants.ROLE_CUSTOMER;
        if (binding.rbOwner.isChecked()) {
            role = com.example.footballbooking.utils.Constants.ROLE_OWNER;
        }

        String error = authViewModel.validateRegisterInput(
                email, password, confirmPassword, displayName, phone);

        if (error != null) {
            showError(error);
            return;
        }

        final String selectedRole = role;
        if (!RecaptchaManager.getInstance().isConfigured()) {
            authViewModel.register(email, password, displayName, phone, selectedRole);
            return;
        }
        showLoading(true);
        RecaptchaManager.getInstance().execute(
                getApplication(),
                RecaptchaManager.ACTION_SIGNUP,
                token -> SecurityRepository.getInstance().verifyRecaptcha(token, "SIGNUP", res -> {
                    if (isFinishing() || isDestroyed() || res.isLoading()) return;
                    if (res.isSuccess() && res.data != null && !"block".equals(res.data.decision)) {
                        authViewModel.register(email, password, displayName, phone, selectedRole);
                    } else {
                        showLoading(false);
                        showError(res.message != null
                                ? res.message
                                : "Đăng ký bị từ chối bởi bảo vệ chống bot (reCAPTCHA).");
                    }
                }),
                errMsg -> {
                    if (isFinishing() || isDestroyed()) return;
                    showLoading(false);
                    showError(errMsg);
                }
        );
    }

    private String getText(android.widget.EditText et) {
        return et.getText() != null ? et.getText().toString().trim() : "";
    }

    private void showLoading(boolean isLoading) {
        binding.btnRegister.setEnabled(!isLoading);
        binding.progressRegister.setVisibility(isLoading ? View.VISIBLE : View.GONE);
        binding.btnRegister.setText(isLoading ? "Đang tạo tài khoản…"
                : getString(com.example.footballbooking.R.string.btn_register));
    }

    private void showError(String message) {
        binding.tvError.setVisibility(View.VISIBLE);
        binding.tvError.setText(message);
    }

    private void hideError() {
        binding.tvError.setVisibility(View.GONE);
    }
}
