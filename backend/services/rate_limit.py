"""Giới hạn tần suất request (rate limiting) bằng thuật toán token bucket.

Vì sao vừa là bảo mật vừa là tối ưu:
- Mỗi request có xác thực gọi ``verify_id_token(check_revoked=True)`` — một
  lượt gọi mạng tới Firebase Auth — rồi mới đọc/ghi Firestore. Không giới hạn
  thì kẻ tấn công có thể spam để tiêu hao quota/chi phí và làm chậm người dùng
  thật (DoS ở tầng ứng dụng), hoặc tạo hàng loạt phiên thanh toán.
- Giới hạn theo IP chạy TRƯỚC bước xác thực, nên request rác bị từ chối với chi
  phí ~µs, không tốn lượt gọi Firebase nào. Giới hạn theo UID chạy sau xác
  thực để chặn một tài khoản spam thao tác ghi tốn kém.

Bộ đếm nằm trong bộ nhớ của một process. Khi chạy nhiều worker/instance cần
chuyển sang kho dùng chung (ví dụ Redis) — xem docs/toi-uu/BAO_CAO_TOI_UU.md.
Sau reverse proxy/ngrok, chạy uvicorn với ``--proxy-headers
--forwarded-allow-ips=<IP proxy>`` để ``request.client.host`` là IP thật.
"""
from __future__ import annotations

import math
import os
import threading
import time
from dataclasses import dataclass

from fastapi import HTTPException, Request


@dataclass
class _Bucket:
    tokens: float
    updated: float


class TokenBucketLimiter:
    """Mỗi khóa có ``burst`` token, hồi ``per_minute`` token mỗi phút."""

    def __init__(self, name: str, per_minute: float, burst: int, max_keys: int = 50_000,
                 clock=time.monotonic):
        if per_minute <= 0 or burst <= 0:
            raise ValueError("per_minute và burst phải dương")
        self.name = name
        self.rate = per_minute / 60.0
        self.burst = float(burst)
        self.max_keys = max_keys
        self._clock = clock
        self._buckets: dict[str, _Bucket] = {}
        self._lock = threading.Lock()  # dependency đồng bộ chạy trong threadpool

    def hit(self, key: str) -> float:
        """Tiêu 1 token. Trả về 0 nếu được phép, ngược lại số giây cần chờ."""
        now = self._clock()
        with self._lock:
            bucket = self._buckets.get(key)
            if bucket is None:
                if len(self._buckets) >= self.max_keys:
                    self._evict_full(now)
                bucket = self._buckets[key] = _Bucket(self.burst, now)
            else:
                bucket.tokens = min(self.burst, bucket.tokens + (now - bucket.updated) * self.rate)
                bucket.updated = now
            if bucket.tokens >= 1.0:
                bucket.tokens -= 1.0
                return 0.0
            return (1.0 - bucket.tokens) / self.rate

    def check(self, key: str) -> None:
        if not enabled():
            return
        retry_after = self.hit(key)
        if retry_after > 0:
            raise HTTPException(
                429, "Bạn thao tác quá nhanh. Vui lòng thử lại sau ít phút.",
                headers={"Retry-After": str(max(1, math.ceil(retry_after)))})

    def _evict_full(self, now: float) -> None:
        # Bucket đã hồi đầy không còn mang thông tin → xóa được an toàn.
        full_after = self.burst / self.rate
        stale = [k for k, b in self._buckets.items() if now - b.updated >= full_after]
        for key in stale:
            del self._buckets[key]
        if len(self._buckets) >= self.max_keys:  # vẫn đầy: bỏ khóa cũ nhất
            oldest = min(self._buckets, key=lambda k: self._buckets[k].updated)
            del self._buckets[oldest]

    def reset(self) -> None:
        with self._lock:
            self._buckets.clear()


def enabled() -> bool:
    return os.getenv("RATE_LIMIT_ENABLED", "true").strip().lower() not in {"0", "false", "no"}


def client_ip(request: Request) -> str:
    return request.client.host if request.client else "unknown"


# ---- Cấu hình ----
# Theo IP, trước xác thực: đủ rộng cho nhiều người dùng chung NAT/Wi-Fi.
AUTH_BY_IP = TokenBucketLimiter("auth-ip", per_minute=120, burst=60)
# Theo UID, sau xác thực, cho thao tác ghi tốn kém.
PAYMENT_SESSION_BY_UID = TokenBucketLimiter("payment-session-uid", per_minute=10, burst=5)
REVIEW_BY_UID = TokenBucketLimiter("review-uid", per_minute=5, burst=3)
CASH_CONFIRM_BY_UID = TokenBucketLimiter("cash-confirm-uid", per_minute=30, burst=10)
ADMIN_WRITE_BY_UID = TokenBucketLimiter("admin-write-uid", per_minute=30, burst=10)
# Webhook PayOS: xác minh chữ ký là phép tính local, chỉ chặn lũ request.
WEBHOOK_BY_IP = TokenBucketLimiter("webhook-ip", per_minute=300, burst=100)
# OTP & Security endpoints: siết chặt chống email bombing và brute-force mã 6 số.
OTP_REQUEST_BY_IP = TokenBucketLimiter("otp-request-ip", per_minute=5, burst=3)
OTP_VERIFY_BY_IP = TokenBucketLimiter("otp-verify-ip", per_minute=15, burst=5)
SECURITY_WRITE_BY_UID = TokenBucketLimiter("security-write-uid", per_minute=15, burst=5)

ALL_LIMITERS = (AUTH_BY_IP, PAYMENT_SESSION_BY_UID, REVIEW_BY_UID,
                CASH_CONFIRM_BY_UID, ADMIN_WRITE_BY_UID, WEBHOOK_BY_IP,
                OTP_REQUEST_BY_IP, OTP_VERIFY_BY_IP, SECURITY_WRITE_BY_UID)


def auth_ip_guard(request: Request) -> None:
    """Dependency: đặt làm tham số đầu của các hàm xác thực để chạy trước."""
    AUTH_BY_IP.check(client_ip(request))


def webhook_ip_guard(request: Request) -> None:
    WEBHOOK_BY_IP.check(client_ip(request))


def otp_request_ip_guard(request: Request) -> None:
    OTP_REQUEST_BY_IP.check(client_ip(request))


def otp_verify_ip_guard(request: Request) -> None:
    OTP_VERIFY_BY_IP.check(client_ip(request))


def reset_all() -> None:
    for limiter in ALL_LIMITERS:
        limiter.reset()
