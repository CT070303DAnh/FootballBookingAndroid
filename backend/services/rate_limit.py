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
from typing import Any

from fastapi import HTTPException, Request

from services.runtime_tuning import (
    REDIS_TOKEN_BUCKET_LUA,
    create_redis_client_from_env,
)


@dataclass
class _Bucket:
    tokens: float
    updated: float


class TokenBucketLimiter:
    """Mỗi khóa có ``burst`` token, hồi ``per_minute`` token mỗi phút.

    Mặc định chạy trong RAM (chi phí ~1 µs). Khi gắn ``redis_client`` (ví dụ qua
    biến môi trường ``REDIS_URL`` lúc chạy nhiều worker ``uvicorn --workers N``),
    bộ đếm tự động dùng kịch bản Lua nguyên tử trên Redis để chia sẻ chung hạn mức.
    """

    def __init__(self, name: str, per_minute: float, burst: int, max_keys: int = 50_000,
                 clock=time.monotonic, redis_client: Any = None, wall_clock=time.time):
        if per_minute <= 0 or burst <= 0:
            raise ValueError("per_minute và burst phải dương")
        self.name = name
        self.rate = per_minute / 60.0
        self.burst = float(burst)
        self.max_keys = max_keys
        self._clock = clock
        self._wall_clock = wall_clock
        self._redis = redis_client
        self._buckets: dict[str, _Bucket] = {}
        self._lock = threading.Lock()  # dependency đồng bộ chạy trong threadpool

    @property
    def backend_mode(self) -> str:
        return "redis" if self._redis is not None else "memory"

    def set_redis_client(self, redis_client: Any) -> None:
        with self._lock:
            self._redis = redis_client

    def hit(self, key: str) -> float:
        """Tiêu 1 token. Trả về 0 nếu được phép, ngược lại số giây cần chờ."""
        if self._redis is not None:
            redis_key = f"rl:{self.name}:{key}"
            ttl_ms = max(1000, int(math.ceil((self.burst / self.rate) * 1000 * 2)))
            now_wall = float(self._wall_clock())
            raw = self._redis.eval(
                REDIS_TOKEN_BUCKET_LUA,
                1,
                redis_key,
                str(self.burst),
                str(self.rate),
                f"{now_wall:.6f}",
                str(ttl_ms),
            )
            return float(raw)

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

ALL_LIMITERS = (AUTH_BY_IP, PAYMENT_SESSION_BY_UID, REVIEW_BY_UID,
                CASH_CONFIRM_BY_UID, ADMIN_WRITE_BY_UID, WEBHOOK_BY_IP)


def configure_redis_limiters(redis_client: Any = None, *, from_env: bool = False) -> str:
    """Gắn Redis dùng chung cho cả 6 bộ limiter (hoặc lùi về RAM khi ``None``)."""
    client = create_redis_client_from_env() if from_env else redis_client
    for limiter in ALL_LIMITERS:
        limiter.set_redis_client(client)
    return "redis" if client is not None else "memory"


def auth_ip_guard(request: Request) -> None:
    """Dependency: đặt làm tham số đầu của các hàm xác thực để chạy trước."""
    AUTH_BY_IP.check(client_ip(request))


def webhook_ip_guard(request: Request) -> None:
    WEBHOOK_BY_IP.check(client_ip(request))


def reset_all() -> None:
    for limiter in ALL_LIMITERS:
        limiter.reset()
