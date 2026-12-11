"""Tinh chỉnh threadpool anyio và Token Bucket phân tán (Redis) cho đa worker.

Vì thư viện ``grpcio`` của Firebase Admin SDK chưa hỗ trợ đầy đủ Python 3.14t
(không GIL), phương án khai thác đa nhân CPU ổn định trên production là chạy
nhiều worker process (``uvicorn main:app --workers N --proxy-headers``), kết hợp:
1. Giới hạn tường minh hồ luồng ``anyio`` dùng cho ``run_in_threadpool`` để tránh
   chuyển ngữ cảnh (context switching) quá mức trên mỗi worker.
2. Bộ giới hạn tần suất Token Bucket dùng chung trên Redis bằng kịch bản Lua
   nguyên tử (atomic), đảm bảo N worker không làm nhân N lần hạn mức burst.
"""
from __future__ import annotations

import math
import os
import threading
import time
from dataclasses import dataclass
from typing import Any

import anyio

# Kịch bản Lua chạy nguyên tử trên Redis Server: đọc, nạp token theo thời gian
# thực, trừ 1 token nếu đủ và đặt TTL tự dọn khi xô hồi đầy.
REDIS_TOKEN_BUCKET_LUA = """
local key = KEYS[1]
local burst = tonumber(ARGV[1])
local rate = tonumber(ARGV[2])
local now = tonumber(ARGV[3])
local ttl_ms = tonumber(ARGV[4])

local data = redis.call('HMGET', key, 'tokens', 'updated')
local tokens = tonumber(data[1])
local updated = tonumber(data[2])

if tokens == nil or updated == nil then
    tokens = burst
    updated = now
else
    local elapsed = math.max(0, now - updated)
    tokens = math.min(burst, tokens + elapsed * rate)
    updated = now
end

local retry_after = 0.0
if tokens >= 1.0 then
    tokens = tokens - 1.0
else
    retry_after = (1.0 - tokens) / rate
end

redis.call('HSET', key, 'tokens', tostring(tokens), 'updated', tostring(updated))
redis.call('PEXPIRE', key, ttl_ms)
return tostring(retry_after)
""".strip()


def recommended_threadpool_tokens(cpu_count: int | None = None) -> int:
    """Tính số luồng nền tối ưu cho mỗi worker (mặc định 2x nhân, nằm trong [8, 32])."""
    raw = os.getenv("BACKEND_THREADPOOL_TOKENS", "").strip()
    if raw:
        val = int(raw)
        if val <= 0:
            raise ValueError("BACKEND_THREADPOOL_TOKENS phải lớn hơn 0")
        return val
    cores = cpu_count or os.cpu_count() or 4
    return min(32, max(8, cores * 2))


def configure_anyio_threadpool(tokens: int | None = None) -> int:
    """Đặt giới hạn luồng cho ``run_in_threadpool`` của FastAPI/Starlette."""
    target = tokens if tokens is not None else recommended_threadpool_tokens()
    limiter = anyio.to_thread.current_default_thread_limiter()
    limiter.total_tokens = target
    return int(limiter.total_tokens)


@dataclass
class _LocalBucket:
    tokens: float
    updated: float


class DistributedTokenBucketLimiter:
    """Token Bucket dùng chung giữa nhiều worker qua Redis (Lua nguyên tử),
    tự động dự phòng về bộ nhớ RAM khi không cấu hình ``REDIS_URL``.
    """

    def __init__(
        self,
        name: str,
        per_minute: float,
        burst: int,
        redis_client: Any = None,
        max_keys: int = 50_000,
        clock=time.monotonic,
        wall_clock=time.time,
    ):
        if per_minute <= 0 or burst <= 0:
            raise ValueError("per_minute và burst phải dương")
        self.name = name
        self.rate = per_minute / 60.0
        self.burst = float(burst)
        self.max_keys = max_keys
        self._clock = clock
        self._wall_clock = wall_clock
        self._redis = redis_client
        self._local_buckets: dict[str, _LocalBucket] = {}
        self._lock = threading.Lock()

    @property
    def backend_mode(self) -> str:
        return "redis" if self._redis is not None else "memory"

    def hit(self, key: str) -> float:
        """Tiêu 1 token. Trả về 0.0 nếu được phép, ngược lại số giây cần chờ."""
        if self._redis is not None:
            redis_key = f"rl:{self.name}:{key}"
            ttl_ms = max(1000, int(math.ceil((self.burst / self.rate) * 1000 * 2)))
            now = float(self._wall_clock())
            raw = self._redis.eval(
                REDIS_TOKEN_BUCKET_LUA,
                1,
                redis_key,
                str(self.burst),
                str(self.rate),
                f"{now:.6f}",
                str(ttl_ms),
            )
            return float(raw)

        now = self._clock()
        with self._lock:
            bucket = self._local_buckets.get(key)
            if bucket is None:
                if len(self._local_buckets) >= self.max_keys:
                    self._evict_full(now)
                bucket = self._local_buckets[key] = _LocalBucket(self.burst, now)
            else:
                bucket.tokens = min(
                    self.burst, bucket.tokens + (now - bucket.updated) * self.rate
                )
                bucket.updated = now
            if bucket.tokens >= 1.0:
                bucket.tokens -= 1.0
                return 0.0
            return (1.0 - bucket.tokens) / self.rate

    def _evict_full(self, now: float) -> None:
        full_after = self.burst / self.rate
        stale = [k for k, b in self._local_buckets.items() if now - b.updated >= full_after]
        for key in stale:
            del self._local_buckets[key]
        if len(self._local_buckets) >= self.max_keys:
            oldest = min(self._local_buckets, key=lambda k: self._local_buckets[k].updated)
            del self._local_buckets[oldest]


def create_redis_client_from_env() -> Any:
    """Kết nối Redis nếu ``REDIS_URL`` được cấu hình và gói ``redis`` sẵn có."""
    url = os.getenv("REDIS_URL", "").strip()
    if not url:
        return None
    import redis  # optional dependency for multi-worker deployment

    return redis.Redis.from_url(url, decode_responses=True, socket_timeout=0.5)
