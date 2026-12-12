# CHƯƠNG 3. CƠ CHẾ BẢO MẬT

Hệ thống **Football Booking Android** (ứng dụng đặt sân bóng đá theo mô hình Marketplace gồm 3 vai trò `customer`, `owner`, `admin` kết hợp Firebase và Backend FastAPI) áp dụng mô hình **Phòng thủ chiều sâu (Defense-in-Depth)**. Năm cơ chế bảo mật trọng tâm được thiết kế liên kết chặt chẽ với nhau trên cả hai phía **Android Client (Java, MVVM)** và **Trusted Backend (Python FastAPI)** nhằm bảo vệ danh tính, dữ liệu nhạy cảm, giao dịch tài chính và chống tự động hóa độc hại (bot/spam).

```mermaid
flowchart TD
    U["Người dùng Android App"] --> R["3.5 reCAPTCHA Enterprise SDK<br/>(Chấm điểm rủi ro 0.1 / 0.3 / 0.7 / 0.9)"]
    R --> A["3.1 Firebase Auth JWT (RS256)<br/>+ Custom Claims & Revocation"]
    U --> KS["3.2 AndroidKeyStore AES-256-GCM<br/>(Mã hóa cục bộ trên luồng nền)"]
    A -->|"HTTPS + TLS 1.3 + Bearer JWT"| API["FastAPI Trusted Backend"]
    API --> V1["Xác minh 3.5 reCAPTCHA Assessment<br/>(valid + action + package + score)"]
    V1 --> V2["Xác minh 3.1 JWT RS256<br/>(check_revoked=True)"]
    V2 --> V3["Xác thực bước hai 3.3 OTP / TOTP<br/>hoặc 3.4 PIN Argon2id"]
    V3 -->|"Cấp Step-Up JWT (HS256, 5 phút, jti dùng 1 lần)"| ACT["Thực thi tác vụ nhạy cảm<br/>(Reset mật khẩu / Xác nhận tiền mặt / Kho STK)"]
    ACT --> AES["3.2 AES-256-GCM + AAD<br/>(Mã hóa PII & TOTP Secret)"]
    AES --> FS["Cloud Firestore<br/>(users_security, otp_challenges, jwt_used_jti khóa client)"]
```

---

## 3.1. Cơ chế bảo mật JWT (JSON Web Token)

### 3.1.1. Nguyên lý hoạt động và công thức mật mã

JWT (chuẩn **RFC 7519**) là chuỗi ký tự tự chứa thông tin xác thực gồm 3 thành phần phân tách bởi dấu chấm:

$$\text{JWT} = \text{Base64URL}(\text{Header}) \parallel \text{"."} \parallel \text{Base64URL}(\text{Payload}) \parallel \text{"."} \parallel \text{Base64URL}(\text{Signature})$$

Hệ thống áp dụng **mô hình JWT hai tầng** phù hợp với ranh giới tin cậy (Trust Boundary):

1. **Tầng 1 — Session JWT (Firebase Auth ID Token, thuật toán bất đối xứng `RS256`):**
   * Firebase Authentication đóng vai trò Identity Provider (IdP), ký phát hành token bằng khóa bí mật RSA-2048:
     $$S_{\text{RS256}} = \text{RSASSA-PKCS1-v1\_5-SHA256}\big(K_{\text{priv}},\, M\big), \quad M = \text{Base64URL}(H) \parallel \text{"."} \parallel \text{Base64URL}(P)$$
   * FastAPI Backend xác minh chữ ký bằng khóa công khai JWKS của Google kèm cờ `check_revoked=True` để kiểm tra trạng thái thu hồi phiên và vô hiệu hóa tài khoản.
   * **Custom Claims & Revocation:** Khi Admin tạo/cập nhật vai trò hoặc khóa tài khoản qua Backend, hệ thống đồng bộ `role` và `status` vào JWT Custom Claims (`auth.set_custom_user_claims`) và gọi `auth.revoke_refresh_tokens(uid)` để cắt ngay hiệu lực mọi phiên cũ.

2. **Tầng 2 — Step-Up Action JWT (Backend tự phát hành, thuật toán đối xứng `HS256`):**
   * Chỉ được cấp **sau khi** người dùng vượt qua yếu tố xác thực thứ hai (Email OTP, TOTP 2FA hoặc Mã PIN giao dịch Argon2id).
   * Công thức tạo chữ ký HMAC-SHA256 với khóa bí mật $K_{\text{jwt}}$ ($\ge 256\text{-bit}$):
     $$S_{\text{HS256}} = \text{HMAC-SHA256}(K_{\text{jwt}},\, M) = \text{SHA256}\Big((K' \oplus \text{opad}) \parallel \text{SHA256}\big((K' \oplus \text{ipad}) \parallel M\big)\Big)$$
   * Thời hạn sống cực ngắn (`exp - iat = 300s`), gắn chặt chủ thể (`sub`), mục đích sử dụng (`purpose` như `password_reset`, `cash_confirm`) và mã định danh ngẫu nhiên 128-bit (`jti`) để chống phát lại.

### 3.1.2. Phòng chống các lỗ hổng JWT kinh điển

| Vector tấn công | Cơ chế phòng thủ trong mã nguồn |
| :--- | :--- |
| **Algorithm `none` / Confusion (`RS256` $\to$ `HS256`)** | Khóa cứng whitelist `header["alg"] == "HS256"` và `header["typ"] == "JWT"` trước khi kiểm tra chữ ký ([jwt_service.py](../../backend/services/jwt_service.py)). |
| **Timing Attack (So sánh chữ ký theo thời gian)** | Dùng `hmac.compare_digest(provided_sig, expected_sig)` chạy thời gian hằng số $O(n)$. |
| **Token Replay (Dùng lại token đặt lại mật khẩu / xác nhận tiền)** | Mỗi Step-Up JWT có `jti` 128-bit CSPRNG; khi thực thi tác vụ, Backend ghi `jti` vào collection `jwt_used_jti` bên trong Firestore Transaction — lần dùng thứ 2 bị từ chối `HTTP 401`. |
| **Cross-Purpose Reuse (Lấy token mục đích khác)** | Xác minh `payload["purpose"] == expected_purpose` và `payload["sub"] == uid`. |
| **Privilege Escalation qua Admin API** | Loại bỏ `"admin"` khỏi `ALLOWED_ROLES` trong [admin_users.py](../../backend/api/admin_users.py), chỉ cho phép cấp Admin từ Firebase Console/CLI. |
| **Rò rỉ `Authorization` header** | Client Android dùng `paymentHttpClient` tắt HTTP logging, tắt `followRedirects(false)` và bật `redactHeader("Authorization")` trong [RetrofitClient.java](../../app/src/main/java/com/example/footballbooking/data/remote/RetrofitClient.java). |

### 3.1.3. Luồng thực thi JWT xác thực hai tầng

```mermaid
sequenceDiagram
    autonumber
    participant App as Android App
    participant FA as Firebase Auth (RS256)
    participant BE as FastAPI Backend (HS256)
    participant DB as Firestore

    App->>FA: Đăng nhập / getIdToken(forceRefresh)
    FA-->>App: Firebase ID Token (JWT RS256, TTL 1h)
    App->>BE: POST /security/pin/verify (Bearer RS256 + PIN 6 số)
    BE->>FA: verify_id_token(check_revoked=True)
    BE->>DB: Đọc users_security/{uid}.pinHash
    BE->>BE: Xác minh Argon2id (trong threadpool)
    BE-->>App: Step-Up Action JWT (HS256, purpose=cash_confirm, jti, TTL 5p)
    App->>BE: POST /payments/cash/confirm (Bearer RS256 + stepUpToken)
    BE->>BE: Verify HS256 + iss/aud/sub/purpose/exp
    BE->>DB: Transaction: kiểm tra & ghi jwt_used_jti/{jti} + cập nhật paymentStatus=paid
    BE-->>App: HTTP 200 OK
```

### 3.1.4. Vị trí triển khai trong mã nguồn
* **Backend:** [backend/services/jwt_service.py](../../backend/services/jwt_service.py), [backend/services/firestore_service.py](../../backend/services/firestore_service.py), [backend/api/security.py](../../backend/api/security.py), [backend/api/admin_users.py](../../backend/api/admin_users.py), [backend/api/cash.py](../../backend/api/cash.py).
* **Android:** [SecurityRepository.java](../../app/src/main/java/com/example/footballbooking/data/repository/SecurityRepository.java), [OwnerRepository.java](../../app/src/main/java/com/example/footballbooking/data/repository/OwnerRepository.java), [RetrofitClient.java](../../app/src/main/java/com/example/footballbooking/data/remote/RetrofitClient.java).

---

## 3.2. Bảo mật mã hóa AES (AES-256-GCM)

### 3.2.1. Nguyên lý hoạt động và công thức mật mã

Hệ thống **không sử dụng AES-ECB** (lộ cấu trúc dữ liệu) hoặc **AES-CBC thuần** (thiếu xác thực toàn vẹn, dễ bị Padding Oracle Attack), mà chuẩn hóa toàn bộ trên **AES-256-GCM** (Authenticated Encryption with Associated Data — **NIST SP 800-38D**):

$$(C,\, T) = \text{AES-256-GCM-Enc}\big(K_{256},\, N_{96},\, P,\, \text{AAD}\big)$$

Trong đó:
* $K_{256}$: Khóa bí mật 256-bit (32 byte). Ở Backend, các khóa con tách biệt theo miền (`pii`, `totp`) được dẫn xuất từ khóa chủ `APP_AES_MASTER_KEY` qua **HKDF-SHA256 (RFC 5869)**:
  $$K_{\text{purpose}} = \text{HKDF-Expand}\big(\text{HKDF-Extract}(\text{salt}, K_{\text{master}}),\, \text{info}=\text{purpose},\, L=32\big)$$
* $N_{96}$: Nonce / IV dài 12 byte (96-bit) sinh mới ngẫu nhiên bằng bộ sinh số ngẫu nhiên mật mã học (`secrets.token_bytes(12)` ở Python, OS TEE randomized IV ở `AndroidKeyStore`) cho **mọi phép mã hóa** — đảm bảo không bao giờ tái sử dụng cặp $(K, N)$.
* $P$: Bản rõ UTF-8; $C$: Bản mã có cùng độ dài với $P$ (tạo bởi chế độ đếm CTR: $C_i = P_i \oplus E_K(\text{Counter}_i)$).
* $\text{AAD}$ (Additional Authenticated Data): Dữ liệu ngữ cảnh không mã hóa nhưng được xác thực trong thẻ GHASH (ví dụ `users_security:{uid}:totpSecret` hoặc `secure_pref:last_login_email`).
* $T$: Thẻ xác thực GMAC 128-bit (16 byte) tính trên trường hữu hạn $\text{GF}(2^{128})$ giúp phát hiện ngay lập tức mọi sửa đổi dù chỉ 1 bit trên $N$, $C$, $T$ hoặc $\text{AAD}$.

**Định dạng gói dữ liệu lưu trữ (Wire Format):**

$$\text{Token} = \text{"v1:"} \parallel \text{Base64URL}_{\text{nopad}}\big(N_{12\text{B}} \parallel C \parallel T_{16\text{B}}\big)$$

Khi giải mã, chỉ cần một trong ba yếu tố bị sai (khóa, bản mã bị thay đổi 1 bit, hoặc kẻ tấn công copy bản mã của người dùng A dán sang bản ghi của người dùng B — **Ciphertext Swapping Attack**), hàm giải mã sẽ ném ngoại lệ `InvalidTag` / `AEADBadTagException` và từ chối trả về bản rõ.

### 3.2.2. Áp dụng thực tế trên hai tầng kiến trúc

1. **Tầng Backend — Field-Level Encrypted Vault ([aes_crypto.py](../../backend/services/aes_crypto.py), [security.py](../../backend/api/security.py)):**
   * Mã hóa **khóa bí mật TOTP 2FA** (`totpSecretEnc`) với `AAD = "users_security:{uid}:totpSecret"`.
   * Mã hóa **số tài khoản ngân hàng nhận tiền của Chủ sân** (`bankAccountEnc`) với `AAD = "users_security:{uid}:bankAccount"`, đồng thời chỉ lưu chuỗi che mờ (`******5678`) để hiển thị lên UI.
   * Collection `users_security/{uid}` bị khóa hoàn toàn quyền đọc/ghi từ Android client trong [firestore.rules](../../firestore.rules).

2. **Tầng Android Client — Hardware-Backed `AndroidKeyStore` ([KeystoreAesCipher.java](../../app/src/main/java/com/example/footballbooking/security/KeystoreAesCipher.java), [SecureLocalStore.java](../../app/src/main/java/com/example/footballbooking/security/SecureLocalStore.java)):**
   * Khóa AES-256 (`fb_aes256_gcm_master_v1`) được tạo và lưu giữ bên trong phần cứng **TEE/Keymaster (`AndroidKeyStore`)** với `setRandomizedEncryptionRequired(true)` — vật liệu khóa không bao giờ xuất ra bộ nhớ RAM của tiến trình ứng dụng.
   * Toàn bộ thao tác Keystore IPC và `Cipher.doFinal()` được chạy trên luồng nền chuyên dụng (`fb-keystore-crypto`) qua `SecureLocalStore` để không làm giật UI (tránh ANR/Jank).
   * Kết hợp khóa `data_extraction_rules.xml` (loại trừ cả `cloud-backup` và `device-transfer` trên Android 12+) và xóa sạch kho mã hóa + WebView cookies/DOM storage khi đăng xuất trong [AuthRepository.java](../../app/src/main/java/com/example/footballbooking/data/repository/AuthRepository.java).

```mermaid
flowchart LR
    P["Dữ liệu nhạy cảm<br/>(STK Ngân hàng / TOTP Secret / Local Pref)"] --> ENC["AES-256-GCM Encrypt"]
    N["Nonce 96-bit (CSPRNG)"] --> ENC
    K["Khóa 256-bit<br/>(HKDF-SHA256 / AndroidKeyStore TEE)"] --> ENC
    AAD["AAD Context<br/>(collection:uid:field)"] --> ENC
    ENC --> PKT["v1:Base64URL(Nonce || Ciphertext || Tag 128-bit)"]
    PKT -->|"Lưu trữ"| DB["Firestore users_security / SharedPreferences"]
```

---

## 3.3. OTP (One-Time Password)

Hệ thống triển khai **cả hai chuẩn OTP** cho hai kịch bản nghiệp vụ khác nhau:

### 3.3.1. Email OTP theo cơ chế Challenge-Response (Đặt lại mật khẩu)

* **Sinh mã:** Dùng CSPRNG `secrets.randbelow(1_000_000)` tạo mã 6 chữ số phân bố đều.
* **Không lưu OTP dạng rõ:** Backend tính giá trị băm có khóa bí mật phía server (*pepper*) gắn chặt với ngữ cảnh yêu cầu:
  $$H_{\text{otp}} = \text{HMAC-SHA256}\big(K_{\text{pepper}},\, \text{challengeId} \parallel \text{":"} \parallel \text{email} \parallel \text{":"} \parallel \text{purpose} \parallel \text{":"} \parallel \text{otp}\big)$$
  Chỉ lưu $H_{\text{otp}}$ vào `otp_challenges/{challengeId}` kèm `expiresAt` (TTL 5 phút), `attempts = 0` (khóa sau 5 lần sai), `used = false`.
* **Chống User Enumeration & Email Bombing:** Phản hồi `POST /security/otp/password-reset/request` luôn trả thông điệp trung tính dù email có tồn tại hay không; bị giới hạn tốc độ bởi `OTP_REQUEST_BY_IP` (5 req/phút, burst 3) và bắt buộc vượt qua **3.5 reCAPTCHA (`PASSWORD_RESET`)**.
* **Tiêu thụ nguyên tử:** Việc kiểm tra `used`, `expiresAt`, `attempts` và đánh dấu `used = true` diễn ra bên trong một **Firestore Transaction**. Xác minh thành công sẽ phát hành Step-Up JWT (`purpose = "password_reset"`, TTL 5 phút) để gọi bước đặt mật khẩu mới và thu hồi toàn bộ phiên cũ.

```mermaid
sequenceDiagram
    autonumber
    participant App as LoginActivity (Android)
    participant BE as FastAPI Backend
    participant SMTP as SMTP TLS / Mail
    participant DB as Firestore (otp_challenges)

    App->>BE: POST /security/otp/password-reset/request (email + reCAPTCHA token)
    BE->>BE: Verify reCAPTCHA (PASSWORD_RESET) + Rate Limit IP
    BE->>DB: Lưu HMAC-SHA256(OTP), TTL=5p, attempts=0, used=false
    BE->>SMTP: Gửi Email OTP 6 số qua STARTTLS
    BE-->>App: {challengeId, expiresInSeconds: 300}
    App->>BE: POST /security/otp/password-reset/verify (challengeId, email, otp)
    BE->>DB: Transaction: kiểm tra TTL, attempts < 5, HMAC constant-time -> set used=true
    BE-->>App: {resetToken: HS256 Step-Up JWT (jti)}
    App->>BE: POST /security/otp/password-reset/confirm (resetToken, newPassword)
    BE->>DB: Transaction: ghi jwt_used_jti/{jti} (chống replay)
    BE->>BE: Firebase Admin update_user(password) + revoke_refresh_tokens(uid)
    BE-->>App: HTTP 200 OK
```

### 3.3.2. TOTP 2FA theo chuẩn RFC 6238 / RFC 4226 (Cho tài khoản Chủ sân / Quản trị)

* **Nguyên lý toán học:**
  1. Sinh khóa chia sẻ $K$ dài 160-bit bằng CSPRNG, mã hóa Base32 (RFC 3548), xuất chuẩn `otpauth://totp/FootballBooking:{email}?secret=...&algorithm=SHA1&digits=6&period=30` tương thích Google Authenticator.
  2. Bước thời gian (Time-Step):
     $$C_T = \left\lfloor \frac{T_{\text{unix}}}{30} \right\rfloor$$
  3. Tính hàm HOTP (RFC 4226) với Dynamic Truncation:
     $$H = \text{HMAC-SHA1}\big(K,\, \text{uint64\_be}(C_T)\big), \quad \text{offset} = H[19] \mathbin{\&} \text{0x0F}$$
     $$\text{Code} = \big(\text{uint32\_be}(H[\text{offset}..\text{offset}+3]) \mathbin{\&} \text{0x7FFFFFFF}\big) \bmod 10^6$$
* **Chống phát lại trong cùng cửa sổ 30 giây:** Backend chấp nhận sai lệch đồng hồ $\Delta \in \{-1, 0, +1\}$, nhưng chỉ chấp nhận khi `candidate_step > lastTotpStep` và cập nhật `lastTotpStep = matched_step` trong Firestore Transaction — khiến một mã 6 số hợp lệ **không bao giờ dùng được lần thứ 2**.
* **Bảo vệ khóa bí mật:** $K$ được mã hóa bằng **AES-256-GCM (mục 3.2)** trước khi lưu vào `users_security/{uid}.totpSecretEnc`.

### 3.3.3. Vị trí triển khai
* **Backend:** [backend/services/otp_service.py](../../backend/services/otp_service.py), [backend/api/security.py](../../backend/api/security.py), [backend/services/rate_limit.py](../../backend/services/rate_limit.py).
* **Android:** [LoginActivity.java](../../app/src/main/java/com/example/footballbooking/ui/auth/LoginActivity.java) (luồng Quên mật khẩu), [OwnerProfileFragment.java](../../app/src/main/java/com/example/footballbooking/ui/owner/profile/OwnerProfileFragment.java) (thiết lập TOTP 2FA), [OwnerBookingFragment.java](../../app/src/main/java/com/example/footballbooking/ui/owner/booking/OwnerBookingFragment.java) (nhập mã TOTP/PIN khi xác nhận thu tiền mặt).

---

## 3.4. Sử dụng hàm Hash (băm) để bảo vệ mật khẩu và mã PIN

### 3.4.1. Nguyên lý mật mã: Phân biệt Băm một chiều (Hashing) và Mã hóa (Encryption)

* **Hàm băm mật khẩu (Password Hashing / KDF)** là phép ánh xạ **một chiều** $H(\text{password}, \text{salt}) \to \text{digest}$ (không có hàm giải mã ngược), có tính kháng tiền ảnh (*pre-image resistance*) và bắt buộc phải có **Salt ngẫu nhiên duy nhất** cho từng người dùng để vô hiệu hóa bảng cầu vồng (*Rainbow Table*) và ngăn phát hiện mật khẩu trùng lặp.
* Các hàm băm nhanh như MD5, SHA-1, SHA-256 **không an toàn cho mật khẩu/PIN** vì GPU hiện đại có thể thử hàng tỷ tổ hợp/giây (đặc biệt với mã PIN 6 số chỉ có $10^6$ tổ hợp). Do đó hệ thống bắt buộc sử dụng **Memory-Hard KDF** (kháng GPU/ASIC).

### 3.4.2. Kiến trúc băm hai lớp trong dự án

| Đối tượng bí mật | Thuật toán KDF | Tham số & Định dạng | Nơi xử lý |
| :--- | :--- | :--- | :--- |
| **Mật khẩu đăng nhập tài khoản** | **Firebase Modified Scrypt** | Salt riêng từng user + `signer_key` + `salt_separator` | Firebase Authentication (Backend không lưu bản sao mật khẩu trên Firestore để thu hẹp bề mặt tấn công) |
| **Mã PIN giao dịch 6 số của Chủ sân** (dùng để xác nhận thu tiền mặt) | **Argon2id (RFC 9106)** — khuyến nghị số 1 của OWASP | `m = 19456 KiB` (19 MiB), `t = 2`, `p = 1`, Salt 16 byte CSPRNG, Digest 32 byte, chuỗi chuẩn PHC: `$argon2id$v=19$m=19456,t=2,p=1$<salt>$<hash>` | [backend/services/password_hash.py](../../backend/services/password_hash.py) |
| **Mã OTP 6 số đang chờ xác thực** | **HMAC-SHA256** (có Server Pepper) | Ràng buộc `challengeId:email:purpose:otp`, TTL 5 phút | [backend/services/otp_service.py](../../backend/services/otp_service.py) |

### 3.4.3. Cân bằng bảo mật và hiệu năng cho Argon2id
* **Chống Brute-Force trực tuyến:** Vì mã PIN 6 số có không gian khóa nhỏ ($10^6$), ngoài chi phí tính toán ~50 ms + 19 MiB RAM của Argon2id, hệ thống áp dụng thêm **khóa tạm thời 15 phút sau 5 lần nhập sai liên tiếp** (`pinLockedUntil` lưu trên `users_security/{uid}`), từ chối các mã PIN yếu (`123456`, `111111`, `654321`...) và giới hạn tốc độ bằng `SECURITY_WRITE_BY_UID`.
* **Chống chặn Event Loop (Tối ưu hiệu năng):** Vì mỗi lần băm/kiểm tra Argon2id tiêu tốn ~50 ms CPU và 19 MiB RAM, các endpoint `/security/pin/set` và `/security/pin/verify` trong [security.py](../../backend/api/security.py) luôn đẩy việc tính toán vào `run_in_threadpool(...)` để event loop bất đồng bộ của FastAPI vẫn xử lý mượt các request khác (như webhook PayOS và `/health`).

---

## 3.5. Bảo mật bằng reCAPTCHA v3 (Google Cloud reCAPTCHA Enterprise Android SDK)

### 3.5.1. Nguyên lý hoạt động trên Android Native (Gói Essentials)

Trên ứng dụng Android Native, thay vì nhúng script WebView (dễ bị giả mạo), dự án tích hợp trực tiếp **Google Cloud reCAPTCHA Enterprise Android SDK** (`com.google.android.recaptcha:recaptcha:18.9.4`) sử dụng chính cơ chế chấm điểm ngầm không tương tác của reCAPTCHA v3:

1. **Khởi tạo trước (Warm-up):** `RecaptchaManager.warmUp(application)` gọi `Recaptcha.fetchTaskClient(app, SITE_KEY)` ngay khi mở màn hình để thu thập tín hiệu môi trường ở nền, triệt tiêu độ trễ khi người dùng thao tác.
2. **Phát hành token theo hành động:** Khi người dùng bấm thực hiện thao tác nhạy cảm, client gọi `executeTask(action)` lấy token dùng 1 lần gắn nhãn hành động cụ thể (`LOGIN`, `SIGNUP`, `PASSWORD_RESET`, `CREATE_PAYMENT`, `SUBMIT_REVIEW`).
3. **Đánh giá rủi ro phía Backend (4 tầng kiểm tra):** Backend dùng Service Account OAuth2 gọi REST API `POST https://recaptchaenterprise.googleapis.com/v1/projects/androidbookingfootballai/assessments` và bắt buộc kiểm tra đủ 4 điều kiện:
   * `tokenProperties.valid == true`
   * `tokenProperties.action == expected_action` (chống tấn công lấy token hành động nhẹ đem dùng cho hành động nhạy cảm)
   * `tokenProperties.androidPackageName == "com.example.footballbooking"` (chống lấy token từ APK giả mạo)
   * **Adaptive Risk Policy cho 4 nấc điểm gói Essentials (`0.1`, `0.3`, `0.7`, `0.9`):**

$$\text{Decision}(s) = \begin{cases} \text{ALLOW} & \text{nếu } s \ge 0.7 \quad (s \in \{0.7, 0.9\}) \\ \text{CHALLENGE} & \text{nếu } 0.3 \le s < 0.7 \quad (s = 0.3) \\ \text{BLOCK (HTTP 403)} & \text{nếu } s < 0.3 \quad (s = 0.1) \end{cases}$$

### 3.5.2. Sơ đồ luồng tích hợp reCAPTCHA

```mermaid
sequenceDiagram
    autonumber
    participant App as Android App (RecaptchaManager)
    participant SDK as reCAPTCHA Android SDK
    participant BE as FastAPI Backend
    participant GCP as Google Cloud reCAPTCHA API

    App->>SDK: warmUp() -> fetchTaskClient(SITE_KEY)
    App->>SDK: executeTask(RecaptchaAction.LOGIN / PASSWORD_RESET / CREATE_PAYMENT)
    SDK-->>App: One-time recaptchaToken
    App->>BE: Gửi request kèm recaptchaToken
    BE->>GCP: POST /v1/projects/androidbookingfootballai/assessments (OAuth2)
    GCP-->>BE: {tokenProperties: {valid, action, androidPackageName}, riskAnalysis: {score}}
    BE->>BE: Kiểm tra valid + action + package + score threshold
    alt score < 0.3 hoặc sai action/package
        BE-->>App: HTTP 403 Forbidden (Chặn bot)
    else score >= 0.7 (ALLOW)
        BE-->>App: Cho phép tiếp tục nghiệp vụ
    end
```

### 3.5.3. Các luồng được bảo vệ và vị trí mã nguồn
* **Đăng nhập (`LOGIN`) & Quên mật khẩu (`PASSWORD_RESET`, yêu cầu nghiêm ngặt `ALLOW`):** [LoginActivity.java](../../app/src/main/java/com/example/footballbooking/ui/auth/LoginActivity.java) $\to$ [security.py](../../backend/api/security.py).
* **Đăng ký tài khoản (`SIGNUP`):** [RegisterActivity.java](../../app/src/main/java/com/example/footballbooking/ui/auth/RegisterActivity.java) $\to$ [security.py](../../backend/api/security.py).
* **Khởi tạo phiên thanh toán PayOS (`CREATE_PAYMENT`):** [PaymentActivity.java](../../app/src/main/java/com/example/footballbooking/ui/customer/payment/PaymentActivity.java) $\to$ [payos.py](../../backend/api/payos.py).
* **Gửi đánh giá sân (`SUBMIT_REVIEW`):** [ReviewRepository.java](../../app/src/main/java/com/example/footballbooking/data/repository/ReviewRepository.java) $\to$ [reviews.py](../../backend/api/reviews.py).
* **Cấu hình chuỗi cung ứng:** Khóa SHA-256 của SDK `com.google.android.recaptcha:recaptcha:18.9.4` đã được ghi nhận vào [gradle/verification-metadata.xml](../../gradle/verification-metadata.xml) (576 thành phần / 1.005 artifacts); Backend gọi REST trực tiếp bằng `httpx` + `google.auth` có sẵn nên giữ nguyên 52/52 gói khóa SHA-256.

---

## 3.6. Kết quả kiểm thử, đo đạc thực nghiệm và Gia cố nền tảng

### 3.6.1. Đo đạc chi phí hiệu năng thực tế các phép toán mật mã

Đo trực tiếp trên mã nguồn thật (Python 3.13.7, `cryptography 50.0.2`, lấy trung vị sau bước warm-up):

| Cơ chế | Phép toán đo | Độ trễ trung vị | Đánh giá tác động hiệu năng |
| :--- | :--- | ---: | :--- |
| **3.2 AES-256-GCM** | Mã hóa trường STK (`encrypt_field`) | **0,0083 ms** (8,3 µs) | Không đáng kể nhờ phần cứng AES-NI |
| **3.2 AES-256-GCM** | Giải mã & xác thực GCM Tag (`decrypt_field`) | **0,0074 ms** (7,4 µs) | Nhanh, phát hiện sửa đổi 1 bit tức thì |
| **3.1 JWT (HS256)** | Ký phát hành Step-Up JWT (`issue_action_jwt`) | **0,0228 ms** (22,8 µs) | Rất nhẹ, không ảnh hưởng latency API |
| **3.1 JWT (HS256)** | Xác minh chữ ký & claims (`verify_action_jwt`) | **0,0221 ms** (22,1 µs) | Xác minh cục bộ không tốn RTT mạng |
| **3.3 TOTP (RFC 6238)** | Xác minh cửa sổ $\pm 1$ (`verify_totp`) | **0,0318 ms** (31,8 µs) | Tức thời, không phụ thuộc SMS gateway |
| **3.4 Argon2id** | Băm mã PIN (`m=19456 KiB, t=2, p=1`) | **49,28 ms** | Chủ đích tốn ~50 ms + 19 MiB để cản brute-force GPU; chạy trong `run_in_threadpool` |
| **3.4 Argon2id** | Kiểm tra mã PIN (`verify_secret`) | **50,30 ms** | Chống tấn công offline, không chặn event loop |

### 3.6.2. Tổng hợp kết quả kiểm thử tự động

| Bộ kiểm thử | Phạm vi xác minh | Kết quả |
| :--- | :--- | :--- |
| **Backend Unit & Integration Tests** (`backend/tests/test_security_mechanisms.py` + bộ test hiện có) | • AES-256-GCM roundtrip, nonce duy nhất, chặn AAD swap & tamper 1 bit<br/>• JWT HS256 chặn `alg: none`, hết hạn, sai `purpose`, chống replay `jti`<br/>• Email OTP HMAC-SHA256, chống dùng lại & giới hạn lượt thử<br/>• TOTP khớp test vector chuẩn **RFC 6238** (`T=59s` $\to$ `287082`), chặn replay trong cửa sổ 30s<br/>• Argon2id salt duy nhất, chính sách PIN/mật khẩu, ép bước hai khi xác nhận tiền mặt<br/>• reCAPTCHA 4 nấc Essentials (`0.1/0.3/0.7/0.9`), chặn sai `action` / sai `androidPackageName`<br/>• Admin API chặn leo thang quyền `role="admin"` | **56/56 PASS** (4 test emulator được skip khi không chạy emulator) |
| **Android JVM Unit Tests** (`app/src/test/java/com/example/footballbooking/security/AesGcmCoreTest.java` + bộ test hiện có) | • Biên dịch toàn bộ Android app với SDK reCAPTCHA 18.9.4<br/>• Xác minh `AesGcmCore`: unique 96-bit IV, `AEADBadTagException` khi sai AAD, sửa 1 bit tag hoặc sai khóa | **`BUILD SUCCESSFUL`** (100% PASS) |
| **Supply Chain Audit** (`tools/check_supply_chain.py`) | • Gradle SHA-256 verification: 576 components / 1.005 artifacts + JitPack scoped<br/>• Python: 52/52 gói khóa SHA-256 (`requirements.lock`, `pylock.toml`), SBOM `backend.cdx.json` | **PASS 100%** |

### 3.6.3. Các lớp gia cố bảo mật nền tảng đi kèm (OWASP MASVS)
* **Chống lộ dữ liệu cục bộ (MASVS-STORAGE-2):** Khóa đồng thời `cloud-backup` và `device-transfer` trong [data_extraction_rules.xml](../../app/src/main/res/xml/data_extraction_rules.xml); bật `FLAG_SECURE` trên màn hình thanh toán [PaymentActivity.java](../../app/src/main/java/com/example/footballbooking/ui/customer/payment/PaymentActivity.java); xóa sạch `SecureLocalStore`, WebView cookies/storage và detach listener khi đăng xuất.
* **Chống dịch ngược & R8 Full Mode (MASVS-RESILIENCE):** Cấu hình [app/proguard-rules.pro](../../app/proguard-rules.pro) bảo vệ reflection cho POJO Firestore/Retrofit, ẩn tên file nguồn (`-renamesourcefileattribute SourceFile`) và loại bỏ hoàn toàn `Log.v/d/i` ở bản Release.
* **Chống tấn công Deep Link & HTTP Headers (MASVS-PLATFORM-2):** Bảo vệ WebView đang thanh toán khỏi Intent deep link giả mạo từ ứng dụng thứ 3; bổ sung HTTP security headers (`X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy: no-referrer`) và tắt Swagger/OpenAPI ở môi trường `APP_ENV=production` trong [backend/main.py](../../backend/main.py).

### 3.6.4. Lệnh tái lập toàn bộ kiểm thử

```powershell
# 1. Chạy toàn bộ 56 kiểm thử Backend (bao gồm 3.1 - 3.5)
Push-Location backend
.\.venv\Scripts\python.exe -m unittest discover -s tests -v
Pop-Location

# 2. Chạy kiểm thử Android (biên dịch + AesGcmCoreTest + AiScoringEngineTest + RevenuePolicyTest)
.\gradlew.bat :app:testDebugUnitTest

# 3. Kiểm tra toàn vẹn chuỗi cung ứng (Gradle SHA-256 + Python lockfiles + SBOM)
.\backend\.venv\Scripts\python.exe tools\check_supply_chain.py
```
