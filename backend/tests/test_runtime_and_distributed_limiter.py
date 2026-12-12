"""Kiểm thử cấu hình anyio threadpool limiter và Token Bucket phân tán (đa worker)."""
from __future__ import annotations

import asyncio
import os
import threading
import unittest
from unittest.mock import patch

import anyio

from services.runtime_tuning import (
    DistributedTokenBucketLimiter,
    REDIS_TOKEN_BUCKET_LUA,
    configure_anyio_threadpool,
    recommended_threadpool_tokens,
)


class _InMemoryAtomicRedisStub:
    """Mô phỏng kho Redis dùng chung giữa nhiều worker process (chạy kịch bản Lua nguyên tử)."""

    def __init__(self) -> None:
        self._lock = threading.Lock()
        self._hashes: dict[str, tuple[float, float]] = {}
        self.eval_calls = 0

    def eval(self, script: str, numkeys: int, key: str, burst_s: str,
             rate_s: str, now_s: str, ttl_ms_s: str) -> str:
        assert script == REDIS_TOKEN_BUCKET_LUA
        assert numkeys == 1
        assert int(ttl_ms_s) >= 1000
        burst = float(burst_s)
        rate = float(rate_s)
        now = float(now_s)
        with self._lock:
            self.eval_calls += 1
            entry = self._hashes.get(key)
            if entry is None:
                tokens, updated = burst, now
            else:
                tokens, updated = entry
                elapsed = max(0.0, now - updated)
                tokens = min(burst, tokens + elapsed * rate)
                updated = now
            retry_after = 0.0
            if tokens >= 1.0:
                tokens -= 1.0
            else:
                retry_after = (1.0 - tokens) / rate
            self._hashes[key] = (tokens, updated)
            return str(retry_after)


class RuntimeAndDistributedLimiterTest(unittest.TestCase):

    def test_recommended_threadpool_tokens_respects_cpu_bounds_and_env(self) -> None:
        with patch.dict(os.environ, {}, clear=False):
            os.environ.pop("BACKEND_THREADPOOL_TOKENS", None)
            self.assertEqual(8, recommended_threadpool_tokens(cpu_count=2))
            self.assertEqual(16, recommended_threadpool_tokens(cpu_count=8))
            self.assertEqual(32, recommended_threadpool_tokens(cpu_count=32))
        with patch.dict(os.environ, {"BACKEND_THREADPOOL_TOKENS": "12"}):
            self.assertEqual(12, recommended_threadpool_tokens(cpu_count=16))

    def test_configure_anyio_threadpool_updates_default_limiter(self) -> None:
        async def _run() -> int:
            configured = configure_anyio_threadpool(tokens=16)
            limiter = anyio.to_thread.current_default_thread_limiter()
            self.assertEqual(16, int(limiter.total_tokens))
            return configured

        self.assertEqual(16, asyncio.run(_run()))

    def test_two_workers_share_exact_burst_with_redis_backend(self) -> None:
        """So sánh: 2 worker dùng RAM riêng bị lọt 10/5 request; dùng Redis chung chặn chính xác 5/5."""
        now = [1_700_000_000.0]
        clock = lambda: now[0]

        # 1) RAM riêng từng worker: mỗi worker cho 5 -> tổng 10 yêu cầu lọt qua (lệch 2x)
        ram_w1 = DistributedTokenBucketLimiter("pay", per_minute=10, burst=5, clock=clock)
        ram_w2 = DistributedTokenBucketLimiter("pay", per_minute=10, burst=5, clock=clock)
        ram_allowed = sum(
            1 for i in range(12)
            if (ram_w1 if i % 2 == 0 else ram_w2).hit("uid-spam") == 0.0
        )
        self.assertEqual(10, ram_allowed)

        # 2) Redis dùng chung: 2 worker chia sẻ đúng 1 xô -> chỉ 5 yêu cầu lọt qua
        shared_redis = _InMemoryAtomicRedisStub()
        redis_w1 = DistributedTokenBucketLimiter(
            "pay", per_minute=10, burst=5, redis_client=shared_redis, wall_clock=clock
        )
        redis_w2 = DistributedTokenBucketLimiter(
            "pay", per_minute=10, burst=5, redis_client=shared_redis, wall_clock=clock
        )
        self.assertEqual("redis", redis_w1.backend_mode)

        redis_allowed = 0
        blocked_retries = []
        for i in range(12):
            wait = (redis_w1 if i % 2 == 0 else redis_w2).hit("uid-spam")
            if wait == 0.0:
                redis_allowed += 1
            else:
                blocked_retries.append(wait)

        self.assertEqual(5, redis_allowed)
        self.assertEqual(7, len(blocked_retries))
        self.assertTrue(all(w > 0 for w in blocked_retries))
        self.assertEqual(12, shared_redis.eval_calls)

        # Sau 6 giây (rate = 10/60 = 1/6 token/s) hồi đúng 1 token dùng chung cho cả 2 worker
        now[0] += 6.0
        self.assertEqual(0.0, redis_w2.hit("uid-spam"))
        self.assertGreater(redis_w1.hit("uid-spam"), 0.0)

    def test_production_rate_limiters_wire_into_redis_lua_and_fallback(self) -> None:
        """Kiểm chứng 6 bộ limiter thực tế trong rate_limit.py tự chạy qua Redis Lua khi cấu hình."""
        from fastapi import HTTPException
        from services import rate_limit

        shared_redis = _InMemoryAtomicRedisStub()
        try:
            mode = rate_limit.configure_redis_limiters(shared_redis)
            self.assertEqual("redis", mode)
            self.assertTrue(all(l.backend_mode == "redis" for l in rate_limit.ALL_LIMITERS))

            # PAYMENT_SESSION_BY_UID có burst = 5 -> 5 lần đầu cho qua, lần thứ 6 ném HTTP 429
            for _ in range(5):
                rate_limit.PAYMENT_SESSION_BY_UID.check("uid-wired-redis")
            with self.assertRaises(HTTPException) as ctx:
                rate_limit.PAYMENT_SESSION_BY_UID.check("uid-wired-redis")
            self.assertEqual(429, ctx.exception.status_code)
            self.assertGreaterEqual(shared_redis.eval_calls, 6)
        finally:
            self.assertEqual("memory", rate_limit.configure_redis_limiters(None))
            rate_limit.reset_all()


if __name__ == "__main__":
    unittest.main()
