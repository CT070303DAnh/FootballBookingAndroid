"""Memory-hard password & transaction PIN hashing using Argon2id (RFC 9106).

OWASP Password Storage Cheat Sheet defaults:
- Algorithm: Argon2id (hybrid resistance against GPU/ASIC and side-channel)
- Memory cost: 19 MiB (19456 KiB)
- Iterations (time cost): 2
- Parallelism (lanes): 1
- Salt: 16 bytes (128-bit) CSPRNG per secret
- Digest: 32 bytes (256-bit)

Encoded in standard PHC string format:
    $argon2id$v=19$m=19456,t=2,p=1$<base64_salt>$<base64_hash>
"""
from __future__ import annotations

import base64
import re
import secrets
from dataclasses import dataclass

from cryptography.exceptions import InvalidKey
from cryptography.hazmat.primitives.kdf.argon2 import Argon2id

ARGON2_VERSION = 19
DEFAULT_MEMORY_KIB = 19456  # 19 MiB (OWASP recommended minimum for t=2, p=1)
DEFAULT_ITERATIONS = 2
DEFAULT_LANES = 1
DEFAULT_SALT_LEN = 16
DEFAULT_HASH_LEN = 32

PIN_PATTERN = re.compile(r"^[0-9]{6}$")
PHC_PATTERN = re.compile(
    r"^\$argon2id\$v=(?P<v>\d+)\$m=(?P<m>\d+),t=(?P<t>\d+),p=(?P<p>\d+)"
    r"\$(?P<salt>[A-Za-z0-9+/=]+)\$(?P<digest>[A-Za-z0-9+/=]+)$"
)


@dataclass(frozen=True)
class Argon2Params:
    memory_cost: int = DEFAULT_MEMORY_KIB
    iterations: int = DEFAULT_ITERATIONS
    lanes: int = DEFAULT_LANES
    length: int = DEFAULT_HASH_LEN
    salt_len: int = DEFAULT_SALT_LEN


def _b64_nopad(data: bytes) -> str:
    return base64.b64encode(data).rstrip(b"=").decode("ascii")


def _b64_decode(text: str) -> bytes:
    padding = "=" * (-len(text) % 4)
    return base64.b64decode(text + padding)


def hash_secret(secret: str, *, params: Argon2Params | None = None) -> str:
    """Hash a password or PIN with Argon2id and a unique 128-bit random salt."""
    if not isinstance(secret, str) or not secret:
        raise ValueError("Giá trị bí mật không được để trống.")
    cfg = params or Argon2Params()
    salt = secrets.token_bytes(cfg.salt_len)
    kdf = Argon2id(
        salt=salt,
        length=cfg.length,
        iterations=cfg.iterations,
        lanes=cfg.lanes,
        memory_cost=cfg.memory_cost,
    )
    digest = kdf.derive(secret.encode("utf-8"))
    return (
        f"$argon2id$v={ARGON2_VERSION}$m={cfg.memory_cost},t={cfg.iterations},p={cfg.lanes}"
        f"${_b64_nopad(salt)}${_b64_nopad(digest)}"
    )


def verify_secret(secret: str, phc_hash: str) -> bool:
    """Verify a plaintext password or PIN against an Argon2id PHC string."""
    if not isinstance(secret, str) or not isinstance(phc_hash, str) or not secret:
        return False
    match = PHC_PATTERN.fullmatch(phc_hash.strip())
    if not match:
        return False
    try:
        version = int(match.group("v"))
        memory_cost = int(match.group("m"))
        iterations = int(match.group("t"))
        lanes = int(match.group("p"))
        if version != ARGON2_VERSION or memory_cost < 8 or iterations < 1 or lanes < 1:
            return False
        # Prevent DoS from corrupted/maliciously huge memory_cost values.
        if memory_cost > 262144 or iterations > 20 or lanes > 8:
            return False
        salt = _b64_decode(match.group("salt"))
        expected = _b64_decode(match.group("digest"))
        kdf = Argon2id(
            salt=salt,
            length=len(expected),
            iterations=iterations,
            lanes=lanes,
            memory_cost=memory_cost,
        )
        kdf.verify(secret.encode("utf-8"), expected)
        return True
    except (InvalidKey, ValueError):
        return False


def validate_pin(pin: str) -> str | None:
    """Validate 6-digit numeric PIN and reject trivial sequences."""
    if not isinstance(pin, str) or not PIN_PATTERN.fullmatch(pin):
        return "Mã PIN phải gồm đúng 6 chữ số."
    if len(set(pin)) == 1:
        return "Mã PIN không được gồm 6 chữ số giống nhau."
    if pin in {"123456", "654321", "012345", "543210"}:
        return "Mã PIN quá đơn giản, vui lòng chọn mã PIN khác."
    return None


def validate_password_strength(password: str) -> str | None:
    """Validate password policy for reset/security flows."""
    if not isinstance(password, str) or len(password) < 8 or len(password) > 128:
        return "Mật khẩu phải từ 8 đến 128 ký tự."
    has_upper = any(c.isupper() for c in password)
    has_lower = any(c.islower() for c in password)
    has_digit = any(c.isdigit() for c in password)
    if not (has_upper and has_lower and has_digit):
        return "Mật khẩu phải có ít nhất 1 chữ hoa, 1 chữ thường và 1 chữ số."
    return None
