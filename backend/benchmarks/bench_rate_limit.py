"""Benchmark: chi phí của request spam khi có/không có rate limiting.

Chạy từ thư mục backend:
    python -m benchmarks.bench_rate_limit

Giả lập (không cần Firebase thật):
  - verify_id_token(check_revoked=True): 80 ms, gọi mạng tới Firebase Auth
  - Firestore transaction giữ phiên thanh toán: 60 ms

Kịch bản:
  A. Kẻ tấn công gửi 300 request token rác từ 1 IP tới POST /payments/payos/sessions
  B. Một tài khoản hợp lệ spam 100 lần tạo phiên thanh toán
  C. Người dùng bình thường: 3 lần tạo phiên + xem trạng thái → không được bị chặn
"""
import asyncio
import logging
import time
from datetime import datetime, timedelta, timezone
from unittest.mock import patch

import httpx

import main
from api import payos as payos_api
from services import payos_service

VERIFY_S = 0.080
FIRESTORE_TX_S = 0.060


class Counter:
    verify = 0
    reserve = 0


def fake_verify(token, *, check_revoked=False):
    Counter.verify += 1
    time.sleep(VERIFY_S)
    if not token.startswith("good-"):
        raise ValueError("Firebase ID token không hợp lệ")
    return {"uid": token[5:]}


def fake_reserve(uid, booking_id):
    Counter.reserve += 1
    time.sleep(FIRESTORE_TX_S)
    now = datetime.now(timezone.utc)
    session = {"bookingId": booking_id, "customerId": uid, "paymentRef": "a" * 32,
               "payosOrderCode": 1, "amountVnd": 200000, "status": "pending",
               "createdAt": now, "expiresAt": now + timedelta(minutes=15),
               "paymentUrl": "https://pay.example/x"}
    return session, {"bookingStatus": "pending", "paymentStatus": "unpaid"}, False


def fake_status(uid, payment_ref):
    time.sleep(FIRESTORE_TX_S)
    return {"paymentRef": payment_ref, "status": "pending"}


def reset():
    Counter.verify = Counter.reserve = 0
    try:
        from services import rate_limit
        rate_limit.reset_all()
    except ImportError:
        pass


async def scenario(name, requests):
    reset()
    transport = httpx.ASGITransport(app=main.app, client=("203.0.113.7", 50000))
    async with httpx.AsyncClient(transport=transport, base_url="http://bench") as client:
        started = time.perf_counter()
        responses = await asyncio.gather(*[client.request(m, url, headers=h, json=j)
                                           for m, url, h, j in requests])
        elapsed = (time.perf_counter() - started) * 1000
    codes = {}
    for r in responses:
        codes[r.status_code] = codes.get(r.status_code, 0) + 1
    return {"kịch bản": name, "request": len(requests), "mã HTTP": codes,
            "gọi Firebase Auth": Counter.verify, "transaction Firestore": Counter.reserve,
            "thời gian (ms)": round(elapsed)}


def main_cli():
    logging.disable(logging.CRITICAL)
    session_url = "/payments/payos/sessions"
    with patch.object(payos_api, "verify_firebase_token", fake_verify), \
            patch.object(payos_service, "_reserve_session", fake_reserve), \
            patch.object(payos_api, "payment_status", fake_status), \
            patch.object(payos_service.Settings, "load", classmethod(lambda cls: None)):
        attack = [("POST", session_url, {"Authorization": f"Bearer junk-{i}"}, {"bookingId": "b1"})
                  for i in range(300)]
        spam = [("POST", session_url, {"Authorization": "Bearer good-spammer"}, {"bookingId": "b1"})
                for _ in range(100)]
        normal = ([("POST", session_url, {"Authorization": "Bearer good-alice"}, {"bookingId": "b1"})] * 3
                  + [("GET", f"{session_url}/{'a' * 32}", {"Authorization": "Bearer good-alice"}, None)] * 3)
        rows = [asyncio.run(scenario("A. token rác từ 1 IP", attack)),
                asyncio.run(scenario("B. 1 tài khoản spam", spam)),
                asyncio.run(scenario("C. người dùng bình thường", normal))]
    print(f"Giả lập: verify_id_token {VERIFY_S*1000:.0f} ms, Firestore tx {FIRESTORE_TX_S*1000:.0f} ms")
    for row in rows:
        print(" | ".join(f"{k}: {v}" for k, v in row.items()))

    try:
        from services.rate_limit import TokenBucketLimiter
    except ImportError:
        return
    limiter = TokenBucketLimiter("bench", per_minute=1e9, burst=10**9)
    n = 200_000
    started = time.perf_counter()
    for i in range(n):
        limiter.hit(f"ip-{i % 1000}")
    print(f"Chi phí 1 lần kiểm tra limiter: {(time.perf_counter() - started) / n * 1e6:.2f} µs")


if __name__ == "__main__":
    main_cli()
