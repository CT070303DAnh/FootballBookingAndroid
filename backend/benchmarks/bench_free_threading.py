"""Benchmark N5: xác minh webhook PayOS song song — Python có GIL vs không GIL.

Chạy từ thư mục backend, lần lượt với từng trình thông dịch:
    python    -m benchmarks.bench_free_threading      # 3.13 (có GIL)
    python3.14t -m benchmarks.bench_free_threading    # 3.14 free-threaded

Khối việc là code THẬT của thư viện payos: ``PayOS.webhooks.verify(body)``
(parse JSON → kiểm tra Pydantic → sắp xếp field → HMAC-SHA256 → so chữ ký).
Không gọi mạng. Đây là phần CPU mà backend chạy trong threadpool khi nhận
webhook (services/payos_service.settle_webhook).

Hai kịch bản:
  cpu : chỉ verify webhook        → bị GIL giới hạn, bản không GIL tăng tốc theo nhân
  io  : verify + chờ 20 ms (giả lập Firestore) → I/O đã nhả GIL, khác biệt nhỏ

Chỉ số: throughput (webhook/giây) theo số luồng 1/2/4/8/16 và speedup so với 1 luồng.
"""
import argparse
import json
import os
import sys
import time
from concurrent.futures import ThreadPoolExecutor

from payos import PayOS
from payos._crypto.provider import CryptoProvider

CHECKSUM_KEY = "bench-checksum-key-0123456789abcdef"


def make_webhook_body(order_code: int) -> bytes:
    data = {
        "orderCode": order_code, "amount": 200000, "description": f"DATSAN{order_code}",
        "accountNumber": "0123456789", "reference": f"FT{order_code:010d}",
        "transactionDateTime": "2026-11-16 19:30:00", "currency": "VND",
        "paymentLinkId": f"link{order_code:08d}", "code": "00", "desc": "success",
        "counterAccountBankId": "", "counterAccountBankName": "", "counterAccountName": "",
        "counterAccountNumber": "", "virtualAccountName": "", "virtualAccountNumber": "",
    }
    signature = CryptoProvider().create_signature_from_object(data, CHECKSUM_KEY)
    return json.dumps({"code": "00", "desc": "success", "success": True,
                       "data": data, "signature": signature}).encode()


def run(client: PayOS, bodies: list, workers: int, io_ms: float) -> float:
    def handle(body: bytes):
        result = client.webhooks.verify(body)
        if io_ms:
            time.sleep(io_ms / 1000)  # Firestore SDK đồng bộ (nhả GIL khi chờ)
        return result.order_code

    started = time.perf_counter()
    with ThreadPoolExecutor(max_workers=workers) as pool:
        codes = list(pool.map(handle, bodies))
    elapsed = time.perf_counter() - started
    assert len(codes) == len(bodies)
    return len(bodies) / elapsed


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--webhooks", type=int, default=4000)
    parser.add_argument("--io-webhooks", type=int, default=400)
    parser.add_argument("--io-ms", type=float, default=20.0)
    parser.add_argument("--rounds", type=int, default=3)
    parser.add_argument("--workers", default="1,2,4,8,16")
    parser.add_argument("--json", help="ghi kết quả ra file JSON")
    args = parser.parse_args()
    if hasattr(sys.stdout, "reconfigure"):
        sys.stdout.reconfigure(encoding="utf-8")  # console Windows mặc định cp1252

    gil =getattr(sys, "_is_gil_enabled", lambda: True)()
    client = PayOS(client_id="bench", api_key="bench", checksum_key=CHECKSUM_KEY)
    workers = [int(w) for w in args.workers.split(",")]
    cpu_bodies = [make_webhook_body(i) for i in range(1, args.webhooks + 1)]
    io_bodies = cpu_bodies[: args.io_webhooks]
    run(client, cpu_bodies[:200], 4, 0)  # warm-up

    print(f"Python {sys.version.split()[0]} | GIL bật: {gil} | CPU: {os.cpu_count()} nhân")
    report = {"python": sys.version.split()[0], "gil": gil, "cpu": os.cpu_count(),
              "cpu_bound": {}, "io_bound": {}}
    for name, bodies, io_ms in (("cpu_bound", cpu_bodies, 0.0),
                                ("io_bound", io_bodies, args.io_ms)):
        label = "CPU (chỉ verify)" if io_ms == 0 else f"I/O (verify + chờ {io_ms:.0f} ms)"
        print(f"\n[{label}] {len(bodies)} webhook, lấy tốt nhất {args.rounds} lần")
        base = None
        for w in workers:
            tput = max(run(client, bodies, w, io_ms) for _ in range(args.rounds))
            base = base or tput
            report[name][w] = round(tput, 1)
            print(f"  {w:>2} luồng: {tput:>9.1f} webhook/s   speedup x{tput / base:.2f}")
    if args.json:
        with open(args.json, "w", encoding="utf-8") as fh:
            json.dump(report, fh, ensure_ascii=False, indent=2)


if __name__ == "__main__":
    main()
