"""OTP engine: Challenge-Response Email OTP + TOTP 2FA (RFC 6238 / RFC 4226).

Security properties:
1. Email OTP (Password Reset / Step-Up):
   - 6-digit numeric code generated with CSPRNG (`secrets.randbelow`).
   - NEVER stored in plaintext: stored as HMAC-SHA256(pepper, id:target:purpose:code).
   - 5-minute TTL, max 5 failed attempts, single-use (consumed atomically).
   - Constant-time comparison via `hmac.compare_digest`.
2. TOTP (RFC 6238 — Google Authenticator compatible):
   - 160-bit Base32 secret generated via CSPRNG and encrypted at rest using
     AES-256-GCM (see `aes_crypto.py`) with AAD = `users_security:{uid}:totpSecret`.
   - 30-second time step, 6 digits, +/-1 step clock drift tolerance.
   - Anti-replay: records `lastTotpStep` so a valid 6-digit code cannot be
     reused within the same 30-second window.
"""
from __future__ import annotations

import base64
import hashlib
import hmac
import logging
import os
import secrets
import smtplib
import struct
import time
from email.message import EmailMessage
from urllib.parse import quote

logger = logging.getLogger(__name__)

OTP_DIGITS = 6
OTP_TTL_SECONDS = 300
OTP_MAX_ATTEMPTS = 5
TOTP_STEP_SECONDS = 30
TOTP_WINDOW = 1
TOTP_ISSUER = "FootballBooking"


def _otp_pepper() -> bytes:
    raw = os.getenv("APP_OTP_PEPPER", "").strip()
    if raw:
        return raw.encode("utf-8")
    env = os.getenv("APP_ENV", "development").strip().lower()
    if env == "production":
        raise RuntimeError("APP_OTP_PEPPER là bắt buộc trong môi trường production.")
    dev_seed = os.getenv("PAYOS_CHECKSUM_KEY", "footballbooking-local-dev-only").encode("utf-8")
    return hashlib.sha256(b"fb-dev-otp-pepper:" + dev_seed).digest()


# ============================================================
# 1. CHALLENGE-RESPONSE EMAIL OTP
# ============================================================

def generate_numeric_otp(digits: int = OTP_DIGITS) -> str:
    """Generate a cryptographically secure numeric OTP string."""
    return f"{secrets.randbelow(10 ** digits):0{digits}d}"


def hash_otp(challenge_id: str, target: str, purpose: str, code: str, *, pepper: bytes | None = None) -> str:
    """Compute HMAC-SHA256 digest of an OTP bound to challenge context."""
    key = pepper if pepper is not None else _otp_pepper()
    msg = f"{challenge_id}:{target.strip().lower()}:{purpose}:{code.strip()}".encode("utf-8")
    return hmac.new(key, msg, hashlib.sha256).hexdigest()


def verify_otp_hash(
    challenge_id: str,
    target: str,
    purpose: str,
    code: str,
    expected_hash: str,
    *,
    pepper: bytes | None = None,
) -> bool:
    """Constant-time verification of a submitted OTP against its stored HMAC."""
    if not code or not expected_hash:
        return False
    actual = hash_otp(challenge_id, target, purpose, code, pepper=pepper)
    return hmac.compare_digest(actual, expected_hash)


def send_otp_email(to_email: str, otp_code: str, purpose_label: str) -> bool:
    """Send OTP over SMTP with STARTTLS. Returns True if delivered via SMTP.

    If SMTP is not configured in development mode, returns False without raising
    so local/demo environments can still exercise the OTP flow safely.
    """
    host = os.getenv("SMTP_HOST", "").strip()
    port = int(os.getenv("SMTP_PORT", "587").strip() or "587")
    user = os.getenv("SMTP_USER", "").strip()
    password = os.getenv("SMTP_PASS", "").strip()
    sender = os.getenv("SMTP_FROM", user).strip() or "no-reply@footballbooking.local"

    if not host or not user or not password:
        env = os.getenv("APP_ENV", "development").strip().lower()
        if env == "production":
            raise RuntimeError("SMTP chưa được cấu hình để gửi mã OTP.")
        logger.warning("SMTP chưa cấu hình (dev mode); bỏ qua gửi email thật tới %s", to_email)
        return False

    msg = EmailMessage()
    msg["Subject"] = f"[FootballBooking] Mã OTP {purpose_label}"
    msg["From"] = sender
    msg["To"] = to_email
    msg.set_content(
        f"Mã OTP xác thực {purpose_label} của bạn là: {otp_code}\n\n"
        f"Mã có hiệu lực trong {OTP_TTL_SECONDS // 60} phút và chỉ dùng một lần.\n"
        "Tuyệt đối không chia sẻ mã này cho bất kỳ ai."
    )

    with smtplib.SMTP(host, port, timeout=15) as smtp:
        smtp.ehlo()
        smtp.starttls()
        smtp.ehlo()
        smtp.login(user, password)
        smtp.send_message(msg)
    return True


# ============================================================
# 2. TOTP 2FA (RFC 6238 + RFC 4226)
# ============================================================

def generate_totp_secret(num_bytes: int = 20) -> str:
    """Generate a 160-bit Base32 TOTP secret (unpadded, RFC 3548)."""
    raw = secrets.token_bytes(num_bytes)
    return base64.b32encode(raw).decode("ascii").rstrip("=")


def _decode_base32_secret(secret_b32: str) -> bytes:
    cleaned = secret_b32.strip().replace(" ", "").upper()
    padding = "=" * (-len(cleaned) % 8)
    return base64.b32decode(cleaned + padding, casefold=True)


def hotp_at(secret_b32: str, counter: int, digits: int = OTP_DIGITS) -> str:
    """Compute RFC 4226 HOTP value for a given 64-bit big-endian counter."""
    key = _decode_base32_secret(secret_b32)
    msg = struct.pack(">Q", counter)
    digest = hmac.new(key, msg, hashlib.sha1).digest()
    offset = digest[-1] & 0x0F
    code_int = struct.unpack(">I", digest[offset:offset + 4])[0] & 0x7FFFFFFF
    return f"{code_int % (10 ** digits):0{digits}d}"


def totp_now(
    secret_b32: str,
    *,
    timestamp: float | None = None,
    step: int = TOTP_STEP_SECONDS,
    digits: int = OTP_DIGITS,
) -> tuple[str, int]:
    """Return (6-digit TOTP code, current time step)."""
    ts = int(timestamp if timestamp is not None else time.time())
    time_step = ts // step
    return hotp_at(secret_b32, time_step, digits=digits), time_step


def verify_totp(
    secret_b32: str,
    code: str,
    *,
    last_used_step: int | None = None,
    timestamp: float | None = None,
    window: int = TOTP_WINDOW,
    step: int = TOTP_STEP_SECONDS,
) -> tuple[bool, int | None]:
    """Verify a 6-digit TOTP code with clock-drift tolerance and anti-replay.

    Returns (True, matched_step) if valid and strictly newer than `last_used_step`.
    """
    if not isinstance(code, str) or not code.isdigit() or len(code) != OTP_DIGITS:
        return False, None

    ts = int(timestamp if timestamp is not None else time.time())
    current_step = ts // step

    for delta in range(-window, window + 1):
        candidate_step = current_step + delta
        if candidate_step < 0:
            continue
        if last_used_step is not None and candidate_step <= last_used_step:
            continue
        expected = hotp_at(secret_b32, candidate_step)
        if hmac.compare_digest(code, expected):
            return True, candidate_step

    return False, None


def build_otpauth_uri(secret_b32: str, account_name: str, issuer: str = TOTP_ISSUER) -> str:
    """Build standard Google Authenticator provisioning URI."""
    label = quote(f"{issuer}:{account_name}")
    return (
        f"otpauth://totp/{label}"
        f"?secret={quote(secret_b32)}"
        f"&issuer={quote(issuer)}"
        f"&algorithm=SHA1&digits={OTP_DIGITS}&period={TOTP_STEP_SECONDS}"
    )
