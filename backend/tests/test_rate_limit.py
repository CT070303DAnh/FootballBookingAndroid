import unittest
from unittest.mock import patch

from fastapi import HTTPException
from fastapi.testclient import TestClient

import main
from api import payos as payos_api
from services import rate_limit
from services.rate_limit import TokenBucketLimiter


class FakeClock:
    def __init__(self):
        self.now = 1000.0

    def __call__(self):
        return self.now


class TokenBucketTest(unittest.TestCase):
    def test_burst_then_refill(self):
        clock = FakeClock()
        limiter = TokenBucketLimiter("t", per_minute=60, burst=3, clock=clock)
        self.assertEqual([limiter.hit("a") for _ in range(3)], [0.0, 0.0, 0.0])
        self.assertAlmostEqual(limiter.hit("a"), 1.0)      # chờ 1 s cho 1 token
        clock.now += 1.0
        self.assertEqual(limiter.hit("a"), 0.0)
        self.assertGreater(limiter.hit("a"), 0.0)

    def test_keys_are_independent(self):
        limiter = TokenBucketLimiter("t", per_minute=1, burst=1, clock=FakeClock())
        self.assertEqual(limiter.hit("a"), 0.0)
        self.assertGreater(limiter.hit("a"), 0.0)
        self.assertEqual(limiter.hit("b"), 0.0)

    def test_refill_is_capped_at_burst(self):
        clock = FakeClock()
        limiter = TokenBucketLimiter("t", per_minute=60, burst=2, clock=clock)
        clock.now += 3600
        self.assertEqual([limiter.hit("a") for _ in range(2)], [0.0, 0.0])
        self.assertGreater(limiter.hit("a"), 0.0)

    def test_memory_is_bounded(self):
        clock = FakeClock()
        limiter = TokenBucketLimiter("t", per_minute=60, burst=1, max_keys=100, clock=clock)
        for i in range(1000):
            limiter.hit(f"k{i}")
            clock.now += 0.001
        self.assertLessEqual(len(limiter._buckets), 100)

    def test_check_raises_429_with_retry_after(self):
        limiter = TokenBucketLimiter("t", per_minute=6, burst=1, clock=FakeClock())
        limiter.check("a")
        with self.assertRaises(HTTPException) as ctx:
            limiter.check("a")
        self.assertEqual(ctx.exception.status_code, 429)
        self.assertEqual(ctx.exception.headers["Retry-After"], "10")

    def test_can_be_disabled_by_env(self):
        limiter = TokenBucketLimiter("t", per_minute=1, burst=1, clock=FakeClock())
        with patch.dict("os.environ", {"RATE_LIMIT_ENABLED": "false"}):
            for _ in range(5):
                limiter.check("a")


class EndpointRateLimitTest(unittest.TestCase):
    def setUp(self):
        rate_limit.reset_all()
        self._env_patch = patch.dict("os.environ", {"RECAPTCHA_ENABLED": "false"})
        self._env_patch.start()
        self.client = TestClient(main.app)

    def tearDown(self):
        self._env_patch.stop()
        rate_limit.reset_all()

    def test_ip_limit_runs_before_firebase_token_verification(self):
        calls = []

        def verify(token, *, check_revoked=False):
            calls.append(token)
            raise ValueError("invalid")

        burst = int(rate_limit.AUTH_BY_IP.burst)
        # Đồng hồ đứng yên: với đồng hồ thật, 60 request mất > 0,5 s và bucket
        # (2 token/s) kịp hồi 1 token → test chập chờn tuỳ tốc độ máy.
        with patch.object(payos_api, "verify_firebase_token", verify), \
                patch.object(rate_limit.AUTH_BY_IP, "_clock", lambda: 1_000.0):
            codes = [self.client.post("/payments/payos/sessions", json={"bookingId": "b1"},
                                      headers={"Authorization": f"Bearer junk{i}"}).status_code
                     for i in range(burst + 20)]
        self.assertEqual(codes[:burst], [401] * burst)
        self.assertEqual(codes[burst:], [429] * 20)
        self.assertEqual(len(calls), burst)  # request bị chặn không gọi Firebase

    def test_payment_session_limit_per_uid(self):
        reserved = []

        async def create(uid, booking_id):
            reserved.append(uid)
            return {"status": "pending"}

        burst = int(rate_limit.PAYMENT_SESSION_BY_UID.burst)
        with patch.object(payos_api, "verify_firebase_token", lambda t, **_: {"uid": t}), \
                patch.object(payos_api, "create_session", create):
            spam = [self.client.post("/payments/payos/sessions", json={"bookingId": "b1"},
                                     headers={"Authorization": "Bearer spammer"}) for _ in range(burst + 5)]
            other = self.client.post("/payments/payos/sessions", json={"bookingId": "b1"},
                                     headers={"Authorization": "Bearer alice"})
        self.assertEqual([r.status_code for r in spam], [200] * burst + [429] * 5)
        self.assertIn("Retry-After", spam[-1].headers)
        self.assertEqual(other.status_code, 200)  # người khác không bị ảnh hưởng
        self.assertEqual(reserved.count("spammer"), burst)


if __name__ == "__main__":
    unittest.main()
