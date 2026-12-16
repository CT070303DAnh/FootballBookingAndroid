package com.example.footballbooking.data.repository;

import androidx.annotation.NonNull;

import com.example.footballbooking.data.remote.RetrofitClient;
import com.example.footballbooking.data.remote.api.SecurityApi;
import com.example.footballbooking.utils.Resource;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseUser;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.function.Consumer;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * SecurityRepository — Giao tiếp Backend Security API cho các cơ chế:
 * 3.1 JWT (Firebase RS256 + Step-Up HS256), 3.2 AES-256-GCM Vault,
 * 3.3 Email OTP & TOTP 2FA, 3.4 Argon2id Transaction PIN.
 */
public class SecurityRepository {

    private static SecurityRepository instance;
    private final SecurityApi api;

    private SecurityRepository() {
        this.api = RetrofitClient.getInstance().getSecurityApi();
    }

    public static synchronized SecurityRepository getInstance() {
        if (instance == null) {
            instance = new SecurityRepository();
        }
        return instance;
    }

    // ===== 3.5 reCAPTCHA v3 / ENTERPRISE =====

    public void verifyRecaptcha(String token, String action,
                                Consumer<Resource<SecurityApi.RecaptchaVerifyResponse>> callback) {
        callback.accept(Resource.loading(null));
        enqueue(api.verifyRecaptcha(new SecurityApi.RecaptchaVerifyRequest(token, action)), callback);
    }

    // ===== 3.3 EMAIL OTP — QUÊN MẬT KHẨU (KHÔNG CẦN ĐĂNG NHẬP) =====

    public void requestPasswordResetOtp(String email,
                                        Consumer<Resource<SecurityApi.OtpRequestResponse>> callback) {
        requestPasswordResetOtp(email, null, callback);
    }

    public void requestPasswordResetOtp(String email, String recaptchaToken,
                                        Consumer<Resource<SecurityApi.OtpRequestResponse>> callback) {
        callback.accept(Resource.loading(null));
        enqueue(api.requestPasswordResetOtp(
                new SecurityApi.EmailRequest(email, recaptchaToken)), callback);
    }

    public void verifyPasswordResetOtp(String challengeId, String email, String otp,
                                       Consumer<Resource<SecurityApi.OtpVerifyResponse>> callback) {
        callback.accept(Resource.loading(null));
        enqueue(api.verifyPasswordResetOtp(
                new SecurityApi.OtpVerifyRequest(challengeId, email, otp)), callback);
    }

    public void confirmPasswordReset(String resetToken, String newPassword,
                                     Consumer<Resource<SecurityApi.SimpleOkResponse>> callback) {
        callback.accept(Resource.loading(null));
        enqueue(api.confirmPasswordReset(
                new SecurityApi.PasswordResetConfirmRequest(resetToken, newPassword)), callback);
    }

    // ===== CÁC THAO TÁC CẦN FIREBASE JWT =====

    public void getSecurityStatus(Consumer<Resource<SecurityApi.SecurityStatusResponse>> callback) {
        withBearerToken(false, bearer -> api.getStatus(bearer), callback);
    }

    public void setupTotp(Consumer<Resource<SecurityApi.TotpSetupResponse>> callback) {
        withBearerToken(false, bearer -> api.setupTotp(bearer), callback);
    }

    public void enableTotp(String code, Consumer<Resource<SecurityApi.SimpleOkResponse>> callback) {
        withBearerToken(false,
                bearer -> api.enableTotp(bearer, new SecurityApi.TotpCodeRequest(code, "cash_confirm")),
                callback);
    }

    public void verifyTotp(String code, String purpose,
                           Consumer<Resource<SecurityApi.StepUpTokenResponse>> callback) {
        withBearerToken(false,
                bearer -> api.verifyTotp(bearer, new SecurityApi.TotpCodeRequest(code, purpose)),
                callback);
    }

    public void setTransactionPin(String newPin, String currentPin,
                                  Consumer<Resource<SecurityApi.SimpleOkResponse>> callback) {
        withBearerToken(false,
                bearer -> api.setPin(bearer, new SecurityApi.PinSetRequest(newPin, currentPin)),
                callback);
    }

    public void verifyTransactionPin(String pin, String purpose,
                                     Consumer<Resource<SecurityApi.StepUpTokenResponse>> callback) {
        withBearerToken(false,
                bearer -> api.verifyPin(bearer, new SecurityApi.PinVerifyRequest(pin, purpose)),
                callback);
    }

    public void saveEncryptedBankAccount(String bankName, String accountNumber,
                                         Consumer<Resource<SecurityApi.BankVaultResponse>> callback) {
        withBearerToken(false,
                bearer -> api.saveBankVault(bearer,
                        new SecurityApi.BankVaultRequest(bankName, accountNumber)),
                callback);
    }

    public void getEncryptedBankAccount(Consumer<Resource<SecurityApi.BankVaultResponse>> callback) {
        withBearerToken(false, bearer -> api.getBankVault(bearer), callback);
    }

    /**
     * Đổi mật khẩu an toàn cho Customer / Owner đang đăng nhập:
     * 1. Bắt buộc re-authenticate bằng mật khẩu hiện tại trên Firebase Auth (làm mới auth_time).
     * 2. Lấy Firebase ID Token mới nhất (forceRefresh = true).
     * 3. Gửi về Backend POST /security/password/change để kiểm tra auth_time, độ mạnh mật khẩu,
     *    cập nhật lên Firebase Auth và thu hồi toàn bộ refresh token cũ.
     */
    public void changePassword(String currentPassword, String newPassword,
                               Consumer<Resource<SecurityApi.SimpleOkResponse>> callback) {
        callback.accept(Resource.loading(null));
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null || user.getEmail() == null || user.getEmail().trim().isEmpty()) {
            callback.accept(Resource.error("Vui lòng đăng nhập lại", null));
            return;
        }
        AuthCredential credential = EmailAuthProvider.getCredential(user.getEmail(), currentPassword);
        user.reauthenticate(credential).addOnCompleteListener(reauthTask -> {
            if (!reauthTask.isSuccessful()) {
                Exception ex = reauthTask.getException();
                String msg;
                if (ex instanceof FirebaseNetworkException) {
                    msg = "Không có kết nối mạng. Vui lòng thử lại.";
                } else if (ex instanceof FirebaseAuthInvalidCredentialsException) {
                    msg = "Mật khẩu hiện tại không chính xác.";
                } else {
                    msg = "Xác thực mật khẩu hiện tại thất bại. Vui lòng kiểm tra lại.";
                }
                callback.accept(Resource.error(msg, null));
                return;
            }
            user.getIdToken(true).addOnCompleteListener(tokenTask -> {
                if (!tokenTask.isSuccessful() || tokenTask.getResult() == null
                        || tokenTask.getResult().getToken() == null) {
                    callback.accept(Resource.error("Không làm mới được JWT xác thực", null));
                    return;
                }
                String bearer = "Bearer " + tokenTask.getResult().getToken();
                enqueue(api.changePassword(bearer, new SecurityApi.ChangePasswordRequest(newPassword)),
                        callback);
            });
        });
    }

    private interface AuthorizedCallFactory<T> {
        Call<T> create(String bearer);
    }

    private <T> void withBearerToken(boolean forceRefresh,
                                     AuthorizedCallFactory<T> factory,
                                     Consumer<Resource<T>> callback) {
        if (!forceRefresh) {
            callback.accept(Resource.loading(null));
        }
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            callback.accept(Resource.error("Vui lòng đăng nhập lại", null));
            return;
        }
        user.getIdToken(forceRefresh).addOnCompleteListener(task -> {
            if (!task.isSuccessful() || task.getResult() == null
                    || task.getResult().getToken() == null) {
                callback.accept(Resource.error("Không lấy được JWT xác thực", null));
                return;
            }
            String bearer = "Bearer " + task.getResult().getToken();
            factory.create(bearer).enqueue(new Callback<T>() {
                @Override
                public void onResponse(@NonNull Call<T> call, @NonNull Response<T> response) {
                    if (response.code() == 401 && !forceRefresh) {
                        withBearerToken(true, factory, callback);
                        return;
                    }
                    deliverResponse(response, callback);
                }

                @Override
                public void onFailure(@NonNull Call<T> call, @NonNull Throwable t) {
                    callback.accept(Resource.error("Không kết nối được máy chủ bảo mật", null));
                }
            });
        });
    }

    private <T> void enqueue(Call<T> call, Consumer<Resource<T>> callback) {
        call.enqueue(new Callback<T>() {
            @Override
            public void onResponse(@NonNull Call<T> call, @NonNull Response<T> response) {
                deliverResponse(response, callback);
            }

            @Override
            public void onFailure(@NonNull Call<T> call, @NonNull Throwable t) {
                callback.accept(Resource.error("Không kết nối được máy chủ bảo mật", null));
            }
        });
    }

    private <T> void deliverResponse(Response<T> response, Consumer<Resource<T>> callback) {
        if (response.isSuccessful() && response.body() != null) {
            callback.accept(Resource.success(response.body()));
            return;
        }
        String message = "Yêu cầu bị từ chối (HTTP " + response.code() + ")";
        if (response.errorBody() != null) {
            try {
                JsonObject obj = JsonParser.parseString(response.errorBody().string())
                        .getAsJsonObject();
                if (obj.has("detail") && obj.get("detail").isJsonPrimitive()) {
                    message = obj.get("detail").getAsString();
                }
            } catch (Exception ignored) {
                // Keep safe fallback message.
            }
        }
        callback.accept(Resource.error(message, null));
    }
}
