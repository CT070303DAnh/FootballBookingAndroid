"""Benchmark: tạo phiên PayOS khi nhiều khách thanh toán đồng thời.

Chạy từ thư mục backend:
    python -m benchmarks.bench_payos_concurrency [--requests 20]

Không cần Firebase/PayOS thật. Độ trễ mạng được giả lập để thấy rõ ảnh hưởng
kiến trúc (không đo tốc độ mạng của máy):
  - Firestore transaction giữ phiên: 60 ms (I/O đồng bộ, như SDK firebase_admin)
  - Firestore update sau khi tạo link: 20 ms (I/O đồng bộ)
  - PayOS API tạo payment link:        120 ms (I/O bất đồng bộ, httpx)

Chỉ số:
  - total_ms:      thời gian xử lý N request đồng thời
  - health_p95_ms: độ trễ /health đo song song (event loop có bị chặn không)
  - http_clients:  số httpx client PayOS được tạo (rò rỉ kết nối)
"""
import argparse
import asyncio
import logging
import statistics
import time
from datetime import datetime, timedelta, timezone
from types import SimpleNamespace
from unittest.mock import patch

import httpx

import main
from api import payos as payos_api
from services import payos_service

FIRESTORE_TX_S = 0.060
FIRESTORE_UPDATE_S = 0.020
PAYOS_API_S = 0.120


class FakeAsyncPayOS:
    instances = 0

    def __init__(self, **_kwargs):
        FakeAsyncPayOS.instances += 1
        self.payment_requests = SimpleNamespace(create=self._create)

    async def _create(self, request):
        await asyncio.sleep(PAYOS_API_S)
        return SimpleNamespace(
            order_code=request.order_code, amount=request.amount,
            checkout_url="https://pay.example/checkout", qr_code="qr",
            account_name="A", account_number="1", payment_link_id="link", status="PENDING")

    async def aclose(self):
        pass


def fake_reserve(uid, booking_id):
    time.sleep(FIRESTORE_TX_S)  # Firestore SDK đồng bộ: chặn thread đang chạy
    now = datetime.now(timezone.utc)
    session = {
        "bookingId": booking_id, "customerId": uid, "paymentRef": "a" * 32,
        "payosOrderCode": 123, "amountVnd": 200000, "status": "pending",
        "createdAt": now, "expiresAt": now + timedelta(minutes=15),
    }
    booking = {"bookingStatus": "pending", "paymentStatus": "unpaid"}
    return session, booking, True


class FakeDocument:
    def update(self, _data):
        time.sleep(FIRESTORE_UPDATE_S)


class FakeDb:
    def collection(self, _name):
        return SimpleNamespace(document=lambda _id: FakeDocument())


SETTINGS = payos_service.Settings("id", "key", "checksum", "https://x/return",
                                  "https://x/cancel", "https://x/webhook")


async def run(n: int) -> dict:
    FakeAsyncPayOS.instances = 0
    payos_service.reset_payos_clients() if hasattr(payos_service, "reset_payos_clients") else None
    main.app.dependency_overrides[payos_api.customer_uid] = lambda: "customer"
    transport = httpx.ASGITransport(app=main.app)
    health_latencies = []
    async with httpx.AsyncClient(transport=transport, base_url="http://bench") as client:
        stop = asyncio.Event()

        async def probe_health():
            while not stop.is_set():
                started = time.perf_counter()
                await client.get("/health")
                health_latencies.append((time.perf_counter() - started) * 1000)
                await asyncio.sleep(0.005)

        prober = asyncio.create_task(probe_health())
        started = time.perf_counter()
        responses = await asyncio.gather(*[
            client.post("/payments/payos/sessions", json={"bookingId": f"b{i}"})
            for i in range(n)])
        total_ms = (time.perf_counter() - started) * 1000
        stop.set()
        await prober
    main.app.dependency_overrides.clear()
    assert all(r.status_code == 200 for r in responses), [r.text for r in responses]
    health_latencies.sort()
    p95 = health_latencies[max(0, int(len(health_latencies) * 0.95) - 1)]
    return {
        "requests": n,
        "total_ms": round(total_ms, 1),
        "avg_ms_per_request": round(total_ms / n, 1),
        "health_samples": len(health_latencies),
        "health_p50_ms": round(statistics.median(health_latencies), 1),
        "health_p95_ms": round(p95, 1),
        "http_clients": FakeAsyncPayOS.instances,
    }


def main_cli():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--requests", type=int, default=20)
    parser.add_argument("--rounds", type=int, default=3)
    args = parser.parse_args()
    logging.disable(logging.CRITICAL)
    with patch.object(payos_service, "AsyncPayOS", FakeAsyncPayOS), \
            patch.object(payos_service, "_reserve_session", fake_reserve), \
            patch.object(payos_service, "get_db", lambda: FakeDb()), \
            patch.object(payos_service.Settings, "load", classmethod(lambda cls: SETTINGS)), \
            patch("main.PayOSSettings.load", lambda: SETTINGS):
        results = [asyncio.run(run(args.requests)) for _ in range(args.rounds)]
    best = min(results, key=lambda r: r["total_ms"])
    print(f"Mô phỏng: Firestore tx {FIRESTORE_TX_S*1000:.0f} ms, update "
          f"{FIRESTORE_UPDATE_S*1000:.0f} ms, PayOS {PAYOS_API_S*1000:.0f} ms")
    for key, value in best.items():
        print(f"{key:>20}: {value}")


if __name__ == "__main__":
    main_cli()
