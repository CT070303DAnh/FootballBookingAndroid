"""Security API endpoints implementing:
- 3.1 JWT (Firebase RS256 ID Token verification + Custom Claims sync + Short-lived HS256 Step-Up Action JWT)
- 3.2 AES-256-GCM (Field-level encryption with AAD binding for TOTP secrets and payout bank accounts)
- 3.3 OTP (Email OTP for Password Reset + RFC 6238 TOTP 2FA with anti-replay)
- 3.4 Password / PIN Hashing (Argon2id RFC 9106 memory-hard hashing for Owner/Admin Transaction PIN)
"""
from __future__ import annotations

import logging
import os
import re
import secrets
from datetime import datetime, timedelta, timezone
from typing import Any

from fastapi import APIRouter, Depends, Header, HTTPException
from fastapi.responses import JSONResponse
from firebase_admin import auth, firestore
from pydantic import BaseModel, ConfigDict, Field
from starlette.concurrency import run_in_threadpool

from services import aes_crypto, jwt_service, otp_service, password_hash, recaptcha_service
from services.firestore_service import get_db, get_user, verify_firebase_token
from services.rate_limit import (
    SECURITY_WRITE_BY_UID,
    auth_ip_guard,
    otp_request_ip_guard,
    otp_verify_ip_guard,
)

router = APIRouter(prefix="/security", tags=["security"])
logger = logging.getLogger(__name__)

EMAIL_RE = re.compile(r"^[^\s@]+@[^\s@]+\.[^\s@]+$")
PIN_LOCKOUT_MAX_ATTEMPTS = 5
PIN_LOCKOUT_MINUTES = 15
RECENT_AUTH_MAX_AGE_SECONDS = 300
ALLOWED_STEPUP_PURPOSES = {"cash_confirm", "bank_update", "admin_action"}


# ============================================================
# REQUEST MODELS
# ============================================================

class PasswordResetOtpRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")
    email: str = Field(min_length=3, max_length=254)
    recaptchaToken: str | None = Field(default=None, max_length=16384)


class RecaptchaVerifyRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")
    token: str = Field(min_length=10, max_length=16384)
    action: str = Field(min_length=1, max_length=64, pattern=r"^[A-Za-z0-9_/-]+$")


class PasswordResetOtpVerifyRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")
    challengeId: str = Field(min_length=16, max_length=64, pattern=r"^[a-f0-9]+$")
    email: str = Field(min_length=3, max_length=254)
    otp: str = Field(min_length=6, max_length=6, pattern=r"^[0-9]{6}$")


class PasswordResetConfirmRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")
    resetToken: str = Field(min_length=20, max_length=2048)
    newPassword: str = Field(min_length=8, max_length=128)


class ChangePasswordRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")
    newPassword: str = Field(min_length=8, max_length=128)


class TotpCodeRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")
    code: str = Field(min_length=6, max_length=6, pattern=r"^[0-9]{6}$")
    purpose: str = Field(default="cash_confirm", max_length=32)


class PinSetRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")
    pin: str = Field(min_length=6, max_length=6, pattern=r"^[0-9]{6}$")
    currentPin: str | None = Field(default=None, min_length=6, max_length=6, pattern=r"^[0-9]{6}$")


class PinVerifyRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")
    pin: str = Field(min_length=6, max_length=6, pattern=r"^[0-9]{6}$")
    purpose: str = Field(default="cash_confirm", max_length=32)


class BankVaultRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")
    bankName: str = Field(min_length=2, max_length=80)
    bankAccountNumber: str = Field(min_length=6, max_length=30, pattern=r"^[0-9A-Za-z -]+$")


# ============================================================
# AUTH DEPENDENCY (JWT RS256 + active profile check)
# ============================================================

def authenticated_user(
    _ip: None = Depends(auth_ip_guard),
    authorization: str | None = Header(default=None),
) -> dict[str, Any]:
    if not authorization or not authorization.startswith("Bearer "):
        raise HTTPException(401, "Thiếu Firebase ID token")
    try:
        claims = verify_firebase_token(authorization[7:], check_revoked=True)
        profile = get_user(claims["uid"])
    except Exception:
        raise HTTPException(401, "Phiên đăng nhập không hợp lệ") from None
    if profile.get("status", "active") != "active":
        raise HTTPException(403, "Tài khoản đang bị khóa")
    return {**profile, "_auth_time": claims.get("auth_time")}


def _no_store(payload: dict[str, Any], status_code: int = 200) -> JSONResponse:
    return JSONResponse(payload, status_code=status_code, headers={"Cache-Control": "no-store"})


def _aware(dt: datetime) -> datetime:
    return dt.replace(tzinfo=timezone.utc) if dt.tzinfo is None else dt


def _dev_echo_enabled() -> bool:
    env = os.getenv("APP_ENV", "development").strip().lower()
    flag = os.getenv("OTP_DEV_ECHO", "false").strip().lower() in {"1", "true", "yes"}
    return env != "production" and flag


# ============================================================
# 1. SECURITY STATUS + CUSTOM CLAIMS SYNC (3.1 JWT)
# ============================================================

@router.get("/status")
def get_security_status(user: dict[str, Any] = Depends(authenticated_user)):
    uid = user["uid"]
    sec_doc = get_db().collection("users_security").document(uid).get().to_dict() or {}
    return _no_store({
        "uid": uid,
        "role": user.get("role", "customer"),
        "totpEnabled": bool(sec_doc.get("totpEnabled", False)),
        "pinEnabled": bool(sec_doc.get("pinHash")),
        "bankAccountEncrypted": bool(sec_doc.get("bankAccountEnc")),
        "bankAccountMasked": sec_doc.get("bankAccountMasked", ""),
    })


@router.post("/jwt/sync-claims")
def sync_own_claims(user: dict[str, Any] = Depends(authenticated_user)):
    """Synchronize trusted Firestore role/status into Firebase JWT Custom Claims."""
    uid = user["uid"]
    SECURITY_WRITE_BY_UID.check(uid)
    role = user.get("role", "customer")
    status = user.get("status", "active")
    auth.set_custom_user_claims(uid, {"role": role, "status": status})
    return _no_store({
        "ok": True,
        "claims": {"role": role, "status": status},
        "message": "Đã đồng bộ Custom Claims vào JWT. Client cần làm mới ID token.",
    })


# ============================================================
# 2. EMAIL OTP — FORGOT PASSWORD FLOW (3.3 OTP + 3.1 JWT + 3.4 HASH)
# ============================================================

def _create_password_reset_challenge(email: str) -> tuple[str, str, bool]:
    """Create HMAC-hashed OTP challenge in Firestore. Returns (challenge_id, otp, delivered)."""
    db = get_db()
    challenge_id = secrets.token_hex(16)
    otp_code = otp_service.generate_numeric_otp()
    now = datetime.now(timezone.utc)
    expires_at = now + timedelta(seconds=otp_service.OTP_TTL_SECONDS)

    # Check if user exists in Firebase Auth; never reveal existence to caller.
    target_uid = None
    try:
        user_record = auth.get_user_by_email(email)
        if not user_record.disabled:
            target_uid = user_record.uid
    except auth.UserNotFoundError:
        target_uid = None

    otp_hash = otp_service.hash_otp(challenge_id, email, "password_reset", otp_code)
    db.collection("otp_challenges").document(challenge_id).set({
        "challengeId": challenge_id,
        "email": email,
        "targetUid": target_uid,
        "purpose": "password_reset",
        "otpHash": otp_hash,
        "attempts": 0,
        "used": False,
        "createdAt": now,
        "expiresAt": expires_at,
    })

    delivered = False
    if target_uid is not None:
        delivered = otp_service.send_otp_email(email, otp_code, "đặt lại mật khẩu")
    return challenge_id, otp_code, delivered


@router.post("/recaptcha/verify")
async def verify_recaptcha_endpoint(
    payload: RecaptchaVerifyRequest,
    _ip: None = Depends(auth_ip_guard),
):
    """3.5 reCAPTCHA v3/Enterprise standalone verification (LOGIN, SIGNUP, ...)."""
    try:
        result = await recaptcha_service.verify_recaptcha_token(
            payload.token,
            expected_action=payload.action,
            require_allow=False,
        )
    except recaptcha_service.RecaptchaError as exc:
        raise HTTPException(exc.status, str(exc)) from None
    return _no_store({
        "ok": True,
        "decision": result.decision,
        "score": result.score,
        "action": result.action,
        "reasons": result.reasons,
    })


@router.post("/otp/password-reset/request")
async def request_password_reset_otp(
    payload: PasswordResetOtpRequest,
    _ip: None = Depends(otp_request_ip_guard),
):
    email = payload.email.strip().lower()
    if not EMAIL_RE.fullmatch(email):
        raise HTTPException(400, "Email không hợp lệ")

    try:
        await recaptcha_service.verify_recaptcha_token(
            payload.recaptchaToken,
            expected_action="PASSWORD_RESET",
            require_allow=True,
        )
    except recaptcha_service.RecaptchaError as exc:
        raise HTTPException(exc.status, str(exc)) from None

    challenge_id, otp_code, delivered = await run_in_threadpool(_create_password_reset_challenge, email)
    response: dict[str, Any] = {
        "ok": True,
        "challengeId": challenge_id,
        "expiresInSeconds": otp_service.OTP_TTL_SECONDS,
        "message": "Nếu email tồn tại trong hệ thống, mã OTP 6 số đã được gửi.",
    }
    if not delivered and _dev_echo_enabled():
        response["devOtp"] = otp_code
    return _no_store(response)


def _verify_password_reset_otp(challenge_id: str, email: str, otp_code: str) -> tuple[str, dict[str, Any]]:
    db = get_db()
    ref = db.collection("otp_challenges").document(challenge_id)

    @firestore.transactional
    def consume(tx):
        snap = ref.get(transaction=tx)
        if not snap.exists:
            raise HTTPException(400, "Mã OTP không hợp lệ hoặc đã hết hạn")
        data = snap.to_dict() or {}
        if data.get("purpose") != "password_reset" or data.get("email") != email:
            raise HTTPException(400, "Mã OTP không khớp yêu cầu")
        if data.get("used"):
            raise HTTPException(400, "Mã OTP này đã được sử dụng")
        if _aware(data["expiresAt"]) <= datetime.now(timezone.utc):
            raise HTTPException(400, "Mã OTP đã hết hạn")
        attempts = int(data.get("attempts") or 0)
        if attempts >= otp_service.OTP_MAX_ATTEMPTS:
            raise HTTPException(429, "Nhập sai OTP quá số lần cho phép. Vui lòng yêu cầu mã mới.")

        valid = otp_service.verify_otp_hash(
            challenge_id, email, "password_reset", otp_code, data.get("otpHash", "")
        )
        if not valid or not data.get("targetUid"):
            tx.update(ref, {"attempts": attempts + 1})
            raise HTTPException(400, "Mã OTP không chính xác")

        tx.update(ref, {
            "used": True,
            "verifiedAt": firestore.SERVER_TIMESTAMP,
        })
        return data["targetUid"]

    target_uid = consume(db.transaction())
    return jwt_service.issue_action_jwt(
        subject=target_uid,
        purpose="password_reset",
        ttl_seconds=300,
        extra_claims={"email": email},
    )


@router.post("/otp/password-reset/verify")
async def verify_password_reset_otp(
    payload: PasswordResetOtpVerifyRequest,
    _ip: None = Depends(otp_verify_ip_guard),
):
    email = payload.email.strip().lower()
    token, claims = await run_in_threadpool(
        _verify_password_reset_otp, payload.challengeId, email, payload.otp
    )
    return _no_store({
        "ok": True,
        "resetToken": token,
        "expiresAt": claims["exp"],
    })


def _confirm_password_reset(reset_token: str, new_password: str) -> None:
    err = password_hash.validate_password_strength(new_password)
    if err:
        raise HTTPException(400, err)

    try:
        claims = jwt_service.verify_action_jwt(reset_token, expected_purpose="password_reset")
    except jwt_service.JwtError as exc:
        raise HTTPException(401, str(exc)) from None

    uid = claims["sub"]
    jti = claims["jti"]
    db = get_db()
    jti_ref = db.collection("jwt_used_jti").document(jti)

    @firestore.transactional
    def mark_jti_used(tx):
        if jti_ref.get(transaction=tx).exists:
            raise HTTPException(401, "Token đặt lại mật khẩu đã được sử dụng")
        tx.create(jti_ref, {
            "jti": jti,
            "uid": uid,
            "purpose": "password_reset",
            "usedAt": firestore.SERVER_TIMESTAMP,
        })

    mark_jti_used(db.transaction())
    # Firebase Auth hashes password with Modified Scrypt and invalidates old sessions.
    auth.update_user(uid, password=new_password)
    auth.revoke_refresh_tokens(uid)


@router.post("/otp/password-reset/confirm")
async def confirm_password_reset(
    payload: PasswordResetConfirmRequest,
    _ip: None = Depends(otp_verify_ip_guard),
):
    await run_in_threadpool(_confirm_password_reset, payload.resetToken, payload.newPassword)
    return _no_store({
        "ok": True,
        "message": "Đặt lại mật khẩu thành công. Mọi phiên đăng nhập cũ đã bị thu hồi.",
    })


def _change_password_in_auth(uid: str, new_password: str) -> None:
    auth.update_user(uid, password=new_password)
    auth.revoke_refresh_tokens(uid)


@router.post("/password/change")
async def change_password(
    payload: ChangePasswordRequest,
    user: dict[str, Any] = Depends(authenticated_user),
):
    """Đổi mật khẩu cho người dùng đang đăng nhập (Customer / Owner).

    Yêu cầu client đã re-authenticate bằng mật khẩu hiện tại (auth_time <= 5 phút),
    kiểm tra chính sách mật khẩu mạnh, cập nhật lên Firebase Auth và thu hồi toàn bộ
    refresh token cũ.
    """
    uid = user["uid"]
    SECURITY_WRITE_BY_UID.check(uid)

    auth_time = user.get("_auth_time")
    now_ts = int(datetime.now(timezone.utc).timestamp())
    if not isinstance(auth_time, (int, float)) or (now_ts - int(auth_time)) > RECENT_AUTH_MAX_AGE_SECONDS:
        raise HTTPException(
            403,
            "Phiên xác thực đã cũ. Vui lòng nhập lại mật khẩu hiện tại để đổi mật khẩu.",
        )

    err = password_hash.validate_password_strength(payload.newPassword)
    if err:
        raise HTTPException(400, err)

    await run_in_threadpool(_change_password_in_auth, uid, payload.newPassword)
    return _no_store({
        "ok": True,
        "message": "Đổi mật khẩu thành công. Mọi phiên đăng nhập cũ đã bị thu hồi.",
    })


# ============================================================
# 3. TOTP 2FA (RFC 6238) + AES-256-GCM AT-REST STORAGE (3.2 + 3.3)
# ============================================================

@router.post("/totp/setup")
def setup_totp(user: dict[str, Any] = Depends(authenticated_user)):
    uid = user["uid"]
    SECURITY_WRITE_BY_UID.check(uid)
    secret_b32 = otp_service.generate_totp_secret()
    aad = f"users_security:{uid}:totpSecretPending"
    encrypted_pending = aes_crypto.encrypt_field(secret_b32, aad=aad, purpose="totp")

    get_db().collection("users_security").document(uid).set({
        "totpSecretPendingEnc": encrypted_pending,
        "updatedAt": firestore.SERVER_TIMESTAMP,
    }, merge=True)

    account_label = user.get("email") or uid
    return _no_store({
        "ok": True,
        "secret": secret_b32,
        "otpauthUri": otp_service.build_otpauth_uri(secret_b32, account_label),
    })


@router.post("/totp/enable")
def enable_totp(payload: TotpCodeRequest, user: dict[str, Any] = Depends(authenticated_user)):
    uid = user["uid"]
    SECURITY_WRITE_BY_UID.check(uid)
    db = get_db()
    ref = db.collection("users_security").document(uid)

    @firestore.transactional
    def activate(tx):
        doc = ref.get(transaction=tx).to_dict() or {}
        pending_enc = doc.get("totpSecretPendingEnc")
        if not pending_enc:
            raise HTTPException(400, "Chưa khởi tạo thiết lập TOTP")
        try:
            secret_b32 = aes_crypto.decrypt_field(
                pending_enc, aad=f"users_security:{uid}:totpSecretPending", purpose="totp"
            )
        except aes_crypto.DecryptionError:
            raise HTTPException(500, "Không giải mã được bí mật TOTP") from None

        valid, matched_step = otp_service.verify_totp(secret_b32, payload.code)
        if not valid or matched_step is None:
            raise HTTPException(400, "Mã xác thực 6 số (TOTP) không đúng")

        active_enc = aes_crypto.encrypt_field(
            secret_b32, aad=f"users_security:{uid}:totpSecret", purpose="totp"
        )
        tx.set(ref, {
            "totpEnabled": True,
            "totpSecretEnc": active_enc,
            "totpSecretPendingEnc": firestore.DELETE_FIELD,
            "lastTotpStep": matched_step,
            "updatedAt": firestore.SERVER_TIMESTAMP,
        }, merge=True)

    activate(db.transaction())
    return _no_store({"ok": True, "totpEnabled": True})


@router.post("/totp/verify")
def verify_totp_step_up(payload: TotpCodeRequest, user: dict[str, Any] = Depends(authenticated_user)):
    uid = user["uid"]
    SECURITY_WRITE_BY_UID.check(uid)
    if payload.purpose not in ALLOWED_STEPUP_PURPOSES:
        raise HTTPException(400, "Mục đích xác thực không hợp lệ")

    db = get_db()
    ref = db.collection("users_security").document(uid)

    @firestore.transactional
    def check_and_consume(tx):
        doc = ref.get(transaction=tx).to_dict() or {}
        if not doc.get("totpEnabled") or not doc.get("totpSecretEnc"):
            raise HTTPException(400, "Tài khoản chưa bật xác thực 2 lớp (TOTP)")
        try:
            secret_b32 = aes_crypto.decrypt_field(
                doc["totpSecretEnc"], aad=f"users_security:{uid}:totpSecret", purpose="totp"
            )
        except aes_crypto.DecryptionError:
            raise HTTPException(500, "Lỗi toàn vẹn khóa TOTP") from None

        valid, matched_step = otp_service.verify_totp(
            secret_b32, payload.code, last_used_step=doc.get("lastTotpStep")
        )
        if not valid or matched_step is None:
            raise HTTPException(401, "Mã TOTP không hợp lệ hoặc đã được sử dụng")

        tx.update(ref, {
            "lastTotpStep": matched_step,
            "updatedAt": firestore.SERVER_TIMESTAMP,
        })

    check_and_consume(db.transaction())
    token, claims = jwt_service.issue_action_jwt(
        subject=uid, purpose=payload.purpose, ttl_seconds=300, extra_claims={"amr": "totp"}
    )
    return _no_store({"ok": True, "stepUpToken": token, "expiresAt": claims["exp"]})


# ============================================================
# 4. TRANSACTION PIN WITH ARGON2ID (3.4 HASH + 3.1 STEP-UP JWT)
# ============================================================

def _set_transaction_pin(uid: str, new_pin: str, current_pin: str | None) -> None:
    err = password_hash.validate_pin(new_pin)
    if err:
        raise HTTPException(400, err)

    db = get_db()
    ref = db.collection("users_security").document(uid)
    existing = ref.get().to_dict() or {}
    existing_hash = existing.get("pinHash")
    if existing_hash:
        if not current_pin or not password_hash.verify_secret(current_pin, existing_hash):
            raise HTTPException(401, "Mã PIN hiện tại không chính xác")

    new_hash = password_hash.hash_secret(new_pin)
    ref.set({
        "pinHash": new_hash,
        "pinFailedAttempts": 0,
        "pinLockedUntil": None,
        "updatedAt": firestore.SERVER_TIMESTAMP,
    }, merge=True)


@router.post("/pin/set")
async def set_transaction_pin(
    payload: PinSetRequest,
    user: dict[str, Any] = Depends(authenticated_user),
):
    uid = user["uid"]
    SECURITY_WRITE_BY_UID.check(uid)
    # Argon2id is CPU + memory intensive (~19 MiB); always run off event loop.
    await run_in_threadpool(_set_transaction_pin, uid, payload.pin, payload.currentPin)
    return _no_store({"ok": True, "pinEnabled": True})


def _verify_transaction_pin(uid: str, pin: str, purpose: str) -> tuple[str, dict[str, Any]]:
    if purpose not in ALLOWED_STEPUP_PURPOSES:
        raise HTTPException(400, "Mục đích xác thực không hợp lệ")

    db = get_db()
    ref = db.collection("users_security").document(uid)
    doc = ref.get().to_dict() or {}
    pin_hash = doc.get("pinHash")
    if not pin_hash:
        raise HTTPException(400, "Tài khoản chưa thiết lập mã PIN giao dịch")

    now = datetime.now(timezone.utc)
    locked_until = doc.get("pinLockedUntil")
    if isinstance(locked_until, datetime) and _aware(locked_until) > now:
        raise HTTPException(429, "Mã PIN đang tạm khóa do nhập sai nhiều lần. Vui lòng thử lại sau.")

    if not password_hash.verify_secret(pin, pin_hash):
        attempts = int(doc.get("pinFailedAttempts") or 0) + 1
        update: dict[str, Any] = {
            "pinFailedAttempts": attempts,
            "updatedAt": firestore.SERVER_TIMESTAMP,
        }
        if attempts >= PIN_LOCKOUT_MAX_ATTEMPTS:
            update["pinLockedUntil"] = now + timedelta(minutes=PIN_LOCKOUT_MINUTES)
            update["pinFailedAttempts"] = 0
        ref.set(update, merge=True)
        raise HTTPException(401, "Mã PIN không chính xác")

    ref.set({
        "pinFailedAttempts": 0,
        "pinLockedUntil": None,
        "updatedAt": firestore.SERVER_TIMESTAMP,
    }, merge=True)
    return jwt_service.issue_action_jwt(
        subject=uid, purpose=purpose, ttl_seconds=300, extra_claims={"amr": "argon2id_pin"}
    )


@router.post("/pin/verify")
async def verify_transaction_pin(
    payload: PinVerifyRequest,
    user: dict[str, Any] = Depends(authenticated_user),
):
    uid = user["uid"]
    SECURITY_WRITE_BY_UID.check(uid)
    token, claims = await run_in_threadpool(_verify_transaction_pin, uid, payload.pin, payload.purpose)
    return _no_store({"ok": True, "stepUpToken": token, "expiresAt": claims["exp"]})


# ============================================================
# 5. AES-256-GCM ENCRYPTED PAYOUT BANK VAULT (3.2 AES)
# ============================================================

@router.post("/vault/bank-account")
def save_encrypted_bank_account(
    payload: BankVaultRequest,
    user: dict[str, Any] = Depends(authenticated_user),
):
    uid = user["uid"]
    if user.get("role") not in {"owner", "admin"}:
        raise HTTPException(403, "Chỉ chủ sân hoặc quản trị viên mới được lưu tài khoản nhận tiền")
    SECURITY_WRITE_BY_UID.check(uid)

    account_clean = re.sub(r"\s+", "", payload.bankAccountNumber)
    enc = aes_crypto.encrypt_field(
        account_clean, aad=f"users_security:{uid}:bankAccount", purpose="pii"
    )
    masked = aes_crypto.mask_sensitive(account_clean, visible_tail=4)

    db = get_db()
    db.collection("users_security").document(uid).set({
        "bankName": payload.bankName.strip(),
        "bankAccountEnc": enc,
        "bankAccountMasked": masked,
        "updatedAt": firestore.SERVER_TIMESTAMP,
    }, merge=True)
    return _no_store({
        "ok": True,
        "bankName": payload.bankName.strip(),
        "bankAccountMasked": masked,
    })


@router.get("/vault/bank-account")
def read_encrypted_bank_account(user: dict[str, Any] = Depends(authenticated_user)):
    uid = user["uid"]
    if user.get("role") not in {"owner", "admin"}:
        raise HTTPException(403, "Không có quyền truy cập")
    doc = get_db().collection("users_security").document(uid).get().to_dict() or {}
    enc = doc.get("bankAccountEnc")
    if not enc:
        return _no_store({"bankName": "", "bankAccountNumber": "", "bankAccountMasked": ""})
    try:
        plain = aes_crypto.decrypt_field(
            enc, aad=f"users_security:{uid}:bankAccount", purpose="pii"
        )
    except aes_crypto.DecryptionError:
        raise HTTPException(500, "Lỗi toàn vẹn dữ liệu mã hóa tài khoản ngân hàng") from None
    return _no_store({
        "bankName": doc.get("bankName", ""),
        "bankAccountNumber": plain,
        "bankAccountMasked": doc.get("bankAccountMasked", ""),
    })
