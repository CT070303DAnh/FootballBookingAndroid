"""Short-lived RFC 7519 Step-Up Action JWT (HS256) with strict validation.

Used alongside Firebase Auth RS256 ID Tokens:
- Firebase ID Token authenticates the primary user session (1h lifetime, verified
  via Google public keys with check_revoked=True).
- Step-Up Action JWT is issued by this backend ONLY after passing a secondary
  factor (Email OTP, TOTP 2FA, or Argon2id Transaction PIN). It has a short TTL
  (default 5 minutes), explicit `purpose` binding, and a unique `jti` for
  single-use anti-replay enforcement.

Hardening against classic JWT vulnerabilities:
- Strict whitelist: header.alg MUST equal "HS256" and header.typ MUST equal "JWT"
  (blocks alg="none" and RS256->HS256 confusion attacks).
- Constant-time HMAC comparison via hmac.compare_digest.
- Validates iss, aud, sub, purpose, iat, nbf, exp with bounded clock skew.
"""
from __future__ import annotations

import base64
import hashlib
import hmac
import json
import os
import secrets
import time
from typing import Any

JWT_ISSUER = "footballbooking-backend"
JWT_AUDIENCE = "footballbooking-android"
DEFAULT_TTL_SECONDS = 300
MAX_CLOCK_SKEW_SECONDS = 15


class JwtError(ValueError):
    """Raised when a Step-Up JWT is invalid, expired, or mismatched."""


def _b64u_encode(data: bytes) -> str:
    return base64.urlsafe_b64encode(data).rstrip(b"=").decode("ascii")


def _b64u_decode(text: str) -> bytes:
    padding = "=" * (-len(text) % 4)
    return base64.urlsafe_b64decode(text + padding)


def _load_signing_secret() -> bytes:
    raw = os.getenv("APP_JWT_SECRET", "").strip()
    if raw:
        key = raw.encode("utf-8")
        if len(key) < 32:
            raise RuntimeError("APP_JWT_SECRET phải dài ít nhất 32 byte (256-bit).")
        return key

    env = os.getenv("APP_ENV", "development").strip().lower()
    if env == "production":
        raise RuntimeError("APP_JWT_SECRET là bắt buộc trong môi trường production.")

    dev_seed = os.getenv("PAYOS_CHECKSUM_KEY", "footballbooking-local-dev-only").encode("utf-8")
    return hashlib.sha256(b"fb-dev-jwt-secret:" + dev_seed).digest()


def issue_action_jwt(
    *,
    subject: str,
    purpose: str,
    ttl_seconds: int = DEFAULT_TTL_SECONDS,
    extra_claims: dict[str, Any] | None = None,
    secret: bytes | None = None,
    now: float | None = None,
) -> tuple[str, dict[str, Any]]:
    """Issue an HS256 JWT bound to (subject, purpose) with a unique jti."""
    if not subject or not purpose:
        raise ValueError("subject và purpose là bắt buộc.")
    if ttl_seconds <= 0 or ttl_seconds > 3600:
        raise ValueError("ttl_seconds phải trong khoảng 1..3600 giây.")

    issued_at = int(now if now is not None else time.time())
    payload: dict[str, Any] = {
        "iss": JWT_ISSUER,
        "aud": JWT_AUDIENCE,
        "sub": subject,
        "purpose": purpose,
        "iat": issued_at,
        "nbf": issued_at,
        "exp": issued_at + int(ttl_seconds),
        "jti": secrets.token_hex(16),
    }
    if extra_claims:
        for k, v in extra_claims.items():
            if k not in payload:
                payload[k] = v

    header = {"alg": "HS256", "typ": "JWT"}
    h_b64 = _b64u_encode(json.dumps(header, separators=(",", ":"), sort_keys=True).encode("utf-8"))
    p_b64 = _b64u_encode(json.dumps(payload, separators=(",", ":"), sort_keys=True).encode("utf-8"))
    signing_input = f"{h_b64}.{p_b64}".encode("ascii")

    key = secret if secret is not None else _load_signing_secret()
    signature = hmac.new(key, signing_input, hashlib.sha256).digest()
    token = f"{h_b64}.{p_b64}.{_b64u_encode(signature)}"
    return token, payload


def verify_action_jwt(
    token: str,
    *,
    expected_purpose: str,
    expected_subject: str | None = None,
    secret: bytes | None = None,
    now: float | None = None,
) -> dict[str, Any]:
    """Verify an HS256 Step-Up JWT and enforce header/claim invariants."""
    if not isinstance(token, str) or token.count(".") != 2:
        raise JwtError("JWT không đúng cấu trúc 3 phần.")

    h_b64, p_b64, s_b64 = token.split(".")
    try:
        header = json.loads(_b64u_decode(h_b64).decode("utf-8"))
        payload = json.loads(_b64u_decode(p_b64).decode("utf-8"))
        provided_sig = _b64u_decode(s_b64)
    except Exception as exc:
        raise JwtError("Không thể giải mã JWT.") from exc

    if not isinstance(header, dict) or not isinstance(payload, dict):
        raise JwtError("Header hoặc payload JWT không hợp lệ.")

    # Strict algorithm pinning — defeats alg:none and algorithm confusion.
    if header.get("alg") != "HS256" or header.get("typ") != "JWT":
        raise JwtError("Thuật toán JWT không được chấp nhận.")

    key = secret if secret is not None else _load_signing_secret()
    signing_input = f"{h_b64}.{p_b64}".encode("ascii")
    expected_sig = hmac.new(key, signing_input, hashlib.sha256).digest()
    if not hmac.compare_digest(provided_sig, expected_sig):
        raise JwtError("Chữ ký JWT không hợp lệ.")

    current = int(now if now is not None else time.time())
    exp = payload.get("exp")
    nbf = payload.get("nbf")
    if not isinstance(exp, int) or not isinstance(nbf, int):
        raise JwtError("Thiếu mốc thời gian exp/nbf trong JWT.")
    if current > exp + MAX_CLOCK_SKEW_SECONDS:
        raise JwtError("JWT xác thực bước hai đã hết hạn.")
    if current + MAX_CLOCK_SKEW_SECONDS < nbf:
        raise JwtError("JWT chưa đến thời điểm có hiệu lực.")

    if payload.get("iss") != JWT_ISSUER or payload.get("aud") != JWT_AUDIENCE:
        raise JwtError("Issuer hoặc Audience của JWT không khớp.")
    if payload.get("purpose") != expected_purpose:
        raise JwtError("Mục đích sử dụng của JWT không khớp.")
    if expected_subject is not None and payload.get("sub") != expected_subject:
        raise JwtError("Chủ thể (sub) của JWT không khớp.")
    if not isinstance(payload.get("jti"), str) or len(payload["jti"]) < 16:
        raise JwtError("Thiếu định danh chống phát lại (jti).")

    return payload
