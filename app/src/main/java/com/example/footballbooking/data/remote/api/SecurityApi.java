package com.example.footballbooking.data.remote.api;

import androidx.annotation.Keep;

import com.google.gson.annotations.SerializedName;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.POST;

/**
 * SecurityApi — Backend API cho các cơ chế Chương 3:
 * - 3.1 JWT (Custom Claims sync & Step-Up Action JWT)
 * - 3.2 AES-256-GCM (Bank vault & TOTP encrypted storage)
 * - 3.3 OTP (Email OTP đặt lại mật khẩu & TOTP 2FA RFC 6238)
 * - 3.4 Argon2id (Mã PIN giao dịch 6 số)
 */
public interface SecurityApi {

    @GET("security/status")
    Call<SecurityStatusResponse> getStatus(@Header("Authorization") String authorization);

    @POST("security/jwt/sync-claims")
    Call<SimpleOkResponse> syncClaims(@Header("Authorization") String authorization);

    // ===== 3.5 reCAPTCHA v3 / ENTERPRISE =====
    @POST("security/recaptcha/verify")
    Call<RecaptchaVerifyResponse> verifyRecaptcha(@Body RecaptchaVerifyRequest request);

    // ===== 3.3 EMAIL OTP — QUÊN MẬT KHẨU =====
    @POST("security/otp/password-reset/request")
    Call<OtpRequestResponse> requestPasswordResetOtp(@Body EmailRequest request);

    @POST("security/otp/password-reset/verify")
    Call<OtpVerifyResponse> verifyPasswordResetOtp(@Body OtpVerifyRequest request);

    @POST("security/otp/password-reset/confirm")
    Call<SimpleOkResponse> confirmPasswordReset(@Body PasswordResetConfirmRequest request);

    @POST("security/password/change")
    Call<SimpleOkResponse> changePassword(@Header("Authorization") String authorization,
                                          @Body ChangePasswordRequest request);

    // ===== 3.3 + 3.2 TOTP 2FA (RFC 6238 + AES-256-GCM) =====
    @POST("security/totp/setup")
    Call<TotpSetupResponse> setupTotp(@Header("Authorization") String authorization);

    @POST("security/totp/enable")
    Call<SimpleOkResponse> enableTotp(@Header("Authorization") String authorization,
                                      @Body TotpCodeRequest request);

    @POST("security/totp/verify")
    Call<StepUpTokenResponse> verifyTotp(@Header("Authorization") String authorization,
                                         @Body TotpCodeRequest request);

    // ===== 3.4 ARGON2ID TRANSACTION PIN =====
    @POST("security/pin/set")
    Call<SimpleOkResponse> setPin(@Header("Authorization") String authorization,
                                  @Body PinSetRequest request);

    @POST("security/pin/verify")
    Call<StepUpTokenResponse> verifyPin(@Header("Authorization") String authorization,
                                        @Body PinVerifyRequest request);

    // ===== 3.2 AES-256-GCM BANK ACCOUNT VAULT =====
    @POST("security/vault/bank-account")
    Call<BankVaultResponse> saveBankVault(@Header("Authorization") String authorization,
                                          @Body BankVaultRequest request);

    @GET("security/vault/bank-account")
    Call<BankVaultResponse> getBankVault(@Header("Authorization") String authorization);

    // ==================== DTOs ====================

    @Keep
    class EmailRequest {
        @SerializedName("email") public final String email;
        @SerializedName("recaptchaToken") public final String recaptchaToken;
        public EmailRequest(String email) { this(email, null); }
        public EmailRequest(String email, String recaptchaToken) {
            this.email = email;
            this.recaptchaToken = recaptchaToken;
        }
    }

    @Keep
    class RecaptchaVerifyRequest {
        @SerializedName("token") public final String token;
        @SerializedName("action") public final String action;

        public RecaptchaVerifyRequest(String token, String action) {
            this.token = token;
            this.action = action;
        }
    }

    @Keep
    class RecaptchaVerifyResponse {
        @SerializedName("ok") public boolean ok;
        @SerializedName("decision") public String decision;
        @SerializedName("score") public float score;
        @SerializedName("action") public String action;
    }

    @Keep
    class OtpRequestResponse {
        @SerializedName("ok") public boolean ok;
        @SerializedName("challengeId") public String challengeId;
        @SerializedName("expiresInSeconds") public int expiresInSeconds;
        @SerializedName("message") public String message;
        @SerializedName("devOtp") public String devOtp;
    }

    @Keep
    class OtpVerifyRequest {
        @SerializedName("challengeId") public final String challengeId;
        @SerializedName("email") public final String email;
        @SerializedName("otp") public final String otp;

        public OtpVerifyRequest(String challengeId, String email, String otp) {
            this.challengeId = challengeId;
            this.email = email;
            this.otp = otp;
        }
    }

    @Keep
    class OtpVerifyResponse {
        @SerializedName("ok") public boolean ok;
        @SerializedName("resetToken") public String resetToken;
        @SerializedName("expiresAt") public long expiresAt;
    }

    @Keep
    class PasswordResetConfirmRequest {
        @SerializedName("resetToken") public final String resetToken;
        @SerializedName("newPassword") public final String newPassword;

        public PasswordResetConfirmRequest(String resetToken, String newPassword) {
            this.resetToken = resetToken;
            this.newPassword = newPassword;
        }
    }

    @Keep
    class ChangePasswordRequest {
        @SerializedName("newPassword") public final String newPassword;

        public ChangePasswordRequest(String newPassword) {
            this.newPassword = newPassword;
        }
    }

    @Keep
    class TotpSetupResponse {
        @SerializedName("ok") public boolean ok;
        @SerializedName("secret") public String secret;
        @SerializedName("otpauthUri") public String otpauthUri;
    }

    @Keep
    class TotpCodeRequest {
        @SerializedName("code") public final String code;
        @SerializedName("purpose") public final String purpose;

        public TotpCodeRequest(String code, String purpose) {
            this.code = code;
            this.purpose = purpose;
        }
    }

    @Keep
    class PinSetRequest {
        @SerializedName("pin") public final String pin;
        @SerializedName("currentPin") public final String currentPin;

        public PinSetRequest(String pin, String currentPin) {
            this.pin = pin;
            this.currentPin = currentPin;
        }
    }

    @Keep
    class PinVerifyRequest {
        @SerializedName("pin") public final String pin;
        @SerializedName("purpose") public final String purpose;

        public PinVerifyRequest(String pin, String purpose) {
            this.pin = pin;
            this.purpose = purpose;
        }
    }

    @Keep
    class StepUpTokenResponse {
        @SerializedName("ok") public boolean ok;
        @SerializedName("stepUpToken") public String stepUpToken;
        @SerializedName("expiresAt") public long expiresAt;
    }

    @Keep
    class SecurityStatusResponse {
        @SerializedName("uid") public String uid;
        @SerializedName("role") public String role;
        @SerializedName("totpEnabled") public boolean totpEnabled;
        @SerializedName("pinEnabled") public boolean pinEnabled;
        @SerializedName("bankAccountEncrypted") public boolean bankAccountEncrypted;
        @SerializedName("bankAccountMasked") public String bankAccountMasked;
    }

    @Keep
    class BankVaultRequest {
        @SerializedName("bankName") public final String bankName;
        @SerializedName("bankAccountNumber") public final String bankAccountNumber;

        public BankVaultRequest(String bankName, String bankAccountNumber) {
            this.bankName = bankName;
            this.bankAccountNumber = bankAccountNumber;
        }
    }

    @Keep
    class BankVaultResponse {
        @SerializedName("ok") public boolean ok;
        @SerializedName("bankName") public String bankName;
        @SerializedName("bankAccountNumber") public String bankAccountNumber;
        @SerializedName("bankAccountMasked") public String bankAccountMasked;
    }

    @Keep
    class SimpleOkResponse {
        @SerializedName("ok") public boolean ok;
        @SerializedName("message") public String message;
        @SerializedName("totpEnabled") public boolean totpEnabled;
        @SerializedName("pinEnabled") public boolean pinEnabled;
    }
}
