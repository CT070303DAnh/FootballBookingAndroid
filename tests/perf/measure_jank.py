"""Đo giật khung hình (jank) khi cuộn danh sách sân — dùng cho mục Android 17
(MessageQueue không khoá, có hiệu lực khi targetSdk = 37).

Cách dùng (cần adb + máy/emulator Android 17, app đã mở ở màn danh sách sân):
    python tests/perf/measure_jank.py run --label target36 --swipes 30
    # đổi targetSdk = 37 trong app/build.gradle.kts, cài lại, mở lại đúng màn đó
    python tests/perf/measure_jank.py run --label target37 --swipes 30
    python tests/perf/measure_jank.py compare target36 target37

Số liệu lấy từ `adb shell dumpsys gfxinfo <package>`: tổng khung hình, % khung
hình giật, phân vị 90/95/99 thời gian khung hình. Kết quả lưu ở
tests/perf/results/jank_<label>.json.
"""
import argparse
import json
import re
import subprocess
import sys
import time
from pathlib import Path

PACKAGE = "com.example.footballbooking"
RESULTS = Path(__file__).resolve().parent / "results"


def adb(*args: str) -> str:
    return subprocess.run(["adb", "shell", *args], capture_output=True, text=True,
                          encoding="utf-8", errors="replace", check=True).stdout


def screen_size() -> tuple:
    match = re.search(r"(\d+)x(\d+)", adb("wm", "size"))
    return (int(match.group(1)), int(match.group(2))) if match else (1080, 2400)


def parse(text: str) -> dict:
    def num(pattern, cast=float):
        match = re.search(pattern, text)
        return cast(match.group(1)) if match else None
    return {
        "frames": num(r"Total frames rendered: (\d+)", int),
        "janky": num(r"Janky frames: (\d+)", int),
        "janky_pct": num(r"Janky frames: \d+ \(([\d.]+)%\)"),
        "p50_ms": num(r"50th percentile: (\d+)ms"),
        "p90_ms": num(r"90th percentile: (\d+)ms"),
        "p95_ms": num(r"95th percentile: (\d+)ms"),
        "p99_ms": num(r"99th percentile: (\d+)ms"),
        "slow_ui_thread": num(r"Number Slow UI thread: (\d+)", int),
    }


def run(label: str, swipes: int) -> None:
    width, height = screen_size()
    x, top, bottom = width // 2, int(height * 0.25), int(height * 0.75)
    adb("dumpsys", "gfxinfo", PACKAGE, "reset")
    for i in range(swipes):
        start, end = (bottom, top) if i % 2 == 0 else (top, bottom)
        adb("input", "swipe", str(x), str(start), str(x), str(end), "180")
        time.sleep(0.4)
    result = parse(adb("dumpsys", "gfxinfo", PACKAGE))
    result.update(label=label, swipes=swipes,
                  sdk=adb("getprop", "ro.build.version.sdk").strip())
    RESULTS.mkdir(exist_ok=True)
    (RESULTS / f"jank_{label}.json").write_text(json.dumps(result, indent=2), encoding="utf-8")
    print(json.dumps(result, ensure_ascii=False, indent=2))


def compare(before: str, after: str) -> None:
    a = json.loads((RESULTS / f"jank_{before}.json").read_text(encoding="utf-8"))
    b = json.loads((RESULTS / f"jank_{after}.json").read_text(encoding="utf-8"))
    print(f"{'chỉ số':<16}{before:>12}{after:>12}")
    for key in ("frames", "janky", "janky_pct", "p90_ms", "p95_ms", "p99_ms", "slow_ui_thread"):
        print(f"{key:<16}{str(a.get(key)):>12}{str(b.get(key)):>12}")


def main() -> None:
    if hasattr(sys.stdout, "reconfigure"):
        sys.stdout.reconfigure(encoding="utf-8")
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    sub = parser.add_subparsers(dest="cmd", required=True)
    r = sub.add_parser("run")
    r.add_argument("--label", required=True)
    r.add_argument("--swipes", type=int, default=30)
    c = sub.add_parser("compare")
    c.add_argument("before")
    c.add_argument("after")
    args = parser.parse_args()
    run(args.label, args.swipes) if args.cmd == "run" else compare(args.before, args.after)


if __name__ == "__main__":
    main()
