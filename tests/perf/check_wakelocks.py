"""N7 — Kiểm tra wake lock theo chỉ số Android Vitals "excessive partial wake locks"
(Google Play áp dụng từ 1/3/2026: một phiên bị tính là vi phạm khi giữ wake lock
không được miễn trừ tổng cộng hơn 2 giờ trong 24 giờ).

Cách dùng (cần adb + máy/emulator, app đã cài):
    python tests/perf/check_wakelocks.py reset
    # dùng app bình thường vài phút (Home, tìm sân, đặt sân, chat), rồi tắt màn hình
    # và để yên tối thiểu 10 phút
    python tests/perf/check_wakelocks.py report

`report` in:
  - wake lock app ĐANG giữ (dumpsys power)
  - tổng thời gian từng wake lock partial của app từ lúc reset (dumpsys batterystats),
    gồm cả wake lock do SDK (Firebase/FCM, WorkManager…) giữ thay cho app
  - kết luận so với ngưỡng 2 giờ/24 giờ (quy đổi theo thời gian đo)
"""
import argparse
import json
import re
import subprocess
import sys
from pathlib import Path

PACKAGE = "com.example.footballbooking"
RESULTS = Path(__file__).resolve().parent / "results"
LIMIT_MS_PER_24H = 2 * 3600 * 1000


def adb(*args: str) -> str:
    return subprocess.run(["adb", "shell", *args], capture_output=True, text=True,
                          encoding="utf-8", errors="replace", check=True).stdout


def to_ms(text: str) -> int:
    total = 0
    for value, unit in re.findall(r"(\d+)(h|ms|m|s)", text):
        total += int(value) * {"h": 3600000, "m": 60000, "s": 1000, "ms": 1}[unit]
    return total


def report() -> None:
    held = [line.strip() for line in adb("dumpsys", "power").splitlines()
            if PACKAGE in line and "WAKE_LOCK" in line.upper()]
    stats = adb("dumpsys", "batterystats", PACKAGE)
    since = re.search(r"Time on battery: ([\dhms ]+?)\s*\(", stats)
    measured_ms = to_ms(since.group(1)) if since else 0
    locks = {}
    for name, duration in re.findall(r"Wake lock (\S+?): ([\dhms ]+?) partial", stats):
        locks[name] = locks.get(name, 0) + to_ms(duration)
    total_ms = sum(locks.values())
    scaled = total_ms * (24 * 3600 * 1000 / measured_ms) if measured_ms else 0

    print(f"Gói: {PACKAGE}")
    print(f"Wake lock đang giữ ngay lúc này: {len(held)}")
    for line in held:
        print(f"  {line}")
    print(f"Thời gian đo (trên pin) : {measured_ms / 60000:.1f} phút")
    print(f"Wake lock partial       : {len(locks)} loại, tổng {total_ms / 1000:.1f} s")
    for name, ms in sorted(locks.items(), key=lambda kv: -kv[1]):
        print(f"  {name:<60} {ms / 1000:8.1f} s")
    verdict = "ĐẠT" if scaled < LIMIT_MS_PER_24H else "VƯỢT NGƯỠNG"
    print(f"Quy đổi 24 giờ          : {scaled / 60000:.1f} phút / ngưỡng 120 phút → {verdict}")
    RESULTS.mkdir(exist_ok=True)
    (RESULTS / "wakelocks.json").write_text(json.dumps({
        "held_now": held, "measured_ms": measured_ms, "locks_ms": locks,
        "total_ms": total_ms, "scaled_24h_ms": scaled, "verdict": verdict}, indent=2,
        ensure_ascii=False), encoding="utf-8")


def main() -> None:
    if hasattr(sys.stdout, "reconfigure"):
        sys.stdout.reconfigure(encoding="utf-8")
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("cmd", choices=["reset", "report"])
    args = parser.parse_args()
    if args.cmd == "reset":
        adb("dumpsys", "batterystats", "--reset")
        adb("dumpsys", "battery", "unplug")  # emulator/máy cắm sạc: giả lập chạy pin
        print("Đã reset batterystats và giả lập rút sạc. Dùng app rồi tắt màn hình ≥ 10 phút, "
              "sau đó chạy: python tests/perf/check_wakelocks.py report  (xong: adb shell dumpsys battery reset)")
    else:
        report()


if __name__ == "__main__":
    main()
