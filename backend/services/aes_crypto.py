"""Field-level AES-256-GCM (AEAD) encryption with HKDF domain separation.

Format: "v1:" + base64url_nopad(nonce_12B || ciphertext || tag_16B)

Security properties:
- Confidentiality + Integrity + Authenticity via AES-256-GCM (NIST SP 800-38D).
- Every encryption generates a fresh 96-bit CSPRNG nonce (never reused).
- Mandatory AAD binds ciphertext to its exact (collection, doc_id, field)
  context, preventing ciphertext-swapping across records or fields.
- Domain-separated subkeys derived from APP_AES_MASTER_KEY via HKDF-SHA256.
"""
from __future__ import annotations

import base64
import hashlib
import os
import secrets
from functools import lru_cache

from cryptography.exceptions import InvalidTag
from cryptography.hazmat.primitives import hashes
from cryptography.hazmat.primitives.ciphers.aead import AESGCM
from cryptography.hazmat.primitives.kdf.hkdf import HKDF

VERSION_PREFIX = "v1:"
NONCE_LEN = 12
TAG_LEN = 16
KEY_LEN = 32


class CryptoConfigError(RuntimeError):
    """Raised when master encryption key is missing or malformed."""


class DecryptionError(ValueError):
    """Raised when ciphertext is malformed, tampered, or AAD mismatches."""


def _b64u_encode(data: bytes) -> str:
    return base64.urlsafe_b64encode(data).rstrip(b"=").decode("ascii")


def _b64u_decode(text: str) -> bytes:
    padding = "=" * (-len(text) % 4)
    return base64.urlsafe_b64decode(text + padding)


def _load_master_key() -> bytes:
    raw = os.getenv("APP_AES_MASTER_KEY", "").strip()
    if raw:
        # Accept 64-char hex or base64/base64url encoded 32-byte key.
        if len(raw) == 64 and all(c in "0123456789abcdefABCDEF" for c in raw):
            key = bytes.fromhex(raw)
        else:
            try:
                key = _b64u_decode(raw)
            except Exception as exc:
                raise CryptoConfigError("APP_AES_MASTER_KEY không đúng định dạng hex/base64.") from exc
        if len(key) != KEY_LEN:
            raise CryptoConfigError("APP_AES_MASTER_KEY phải dài đúng 32 byte (256-bit).")
        return key

    env = os.getenv("APP_ENV", "development").strip().lower()
    if env == "production":
        raise CryptoConfigError("APP_AES_MASTER_KEY là bắt buộc trong môi trường production.")

    # Non-production deterministic derivation from explicit dev seed so local
    # tests/emulator work out of the box without hardcoding a production key.
    dev_seed = os.getenv("PAYOS_CHECKSUM_KEY", "footballbooking-local-dev-only").encode("utf-8")
    return hashlib.sha256(b"fb-dev-aes-master:" + dev_seed).digest()


@lru_cache(maxsize=16)
def _derive_subkey(master_key: bytes, purpose: str) -> bytes:
    hkdf = HKDF(
        algorithm=hashes.SHA256(),
        length=KEY_LEN,
        salt=b"footballbooking-aes-gcm-v1",
        info=purpose.encode("utf-8"),
    )
    return hkdf.derive(master_key)


def get_key(purpose: str = "pii") -> bytes:
    if not purpose or len(purpose) > 64:
        raise ValueError("purpose không hợp lệ")
    return _derive_subkey(_load_master_key(), purpose)


def clear_key_cache() -> None:
    """Clear HKDF subkey cache (useful when env vars change in tests)."""
    _derive_subkey.cache_clear()


def encrypt_field(
    plaintext: str,
    *,
    aad: str,
    purpose: str = "pii",
    key: bytes | None = None,
) -> str:
    """Encrypt a UTF-8 string with AES-256-GCM and return versioned token."""
    if not isinstance(plaintext, str):
        raise TypeError("plaintext phải là str")
    if not aad:
        raise ValueError("AAD là bắt buộc để chống tráo bản mã (ciphertext swapping)")

    subkey = key if key is not None else get_key(purpose)
    if len(subkey) != KEY_LEN:
        raise ValueError("Khóa AES-256 phải dài đúng 32 byte")

    nonce = secrets.token_bytes(NONCE_LEN)
    aesgcm = AESGCM(subkey)
    ct_and_tag = aesgcm.encrypt(nonce, plaintext.encode("utf-8"), aad.encode("utf-8"))
    return VERSION_PREFIX + _b64u_encode(nonce + ct_and_tag)


def decrypt_field(
    token: str,
    *,
    aad: str,
    purpose: str = "pii",
    key: bytes | None = None,
) -> str:
    """Decrypt and authenticate a versioned AES-256-GCM field token."""
    if not isinstance(token, str) or not token.startswith(VERSION_PREFIX):
        raise DecryptionError("Bản mã không đúng phiên bản hỗ trợ.")
    if not aad:
        raise ValueError("AAD là bắt buộc khi giải mã.")

    subkey = key if key is not None else get_key(purpose)
    if len(subkey) != KEY_LEN:
        raise ValueError("Khóa AES-256 phải dài đúng 32 byte")

    try:
        blob = _b64u_decode(token[len(VERSION_PREFIX):])
    except Exception as exc:
        raise DecryptionError("Bản mã base64 không hợp lệ.") from exc

    if len(blob) < NONCE_LEN + TAG_LEN:
        raise DecryptionError("Bản mã bị cắt ngắn.")

    nonce = blob[:NONCE_LEN]
    ct_and_tag = blob[NONCE_LEN:]
    try:
        plain = AESGCM(subkey).decrypt(nonce, ct_and_tag, aad.encode("utf-8"))
    except InvalidTag as exc:
        raise DecryptionError("Xác thực GCM thất bại (dữ liệu bị sửa đổi hoặc sai AAD/khóa).") from exc
    return plain.decode("utf-8")


def mask_sensitive(value: str, visible_tail: int = 4) -> str:
    """Return a display-safe masked representation (e.g. ******5678)."""
    cleaned = (value or "").strip()
    if not cleaned:
        return ""
    if len(cleaned) <= visible_tail:
        return "*" * len(cleaned)
    return ("*" * (len(cleaned) - visible_tail)) + cleaned[-visible_tail:]
