"""N1 — TLS hậu lượng tử (ML-KEM) cho backend.

Ba lệnh con (cần OpenSSL >= 3.5 trên PATH, ví dụ openssl của Git for Windows):

  cert   Tạo chứng chỉ dev tự ký (ECDSA P-256) cho localhost/127.0.0.1/10.0.2.2
         python tools/pq_tls.py cert

  check  Bắt tay TLS tới các host, in nhóm trao đổi khoá đã thương lượng,
         số byte bắt tay và thời gian trung bình; so X25519 (cổ điển) với
         X25519MLKEM768 (lai hậu lượng tử).
         python tools/pq_tls.py check 127.0.0.1:8443 firestore.googleapis.com:443

Chạy backend có TLS (uvicorn dùng OpenSSL đi kèm Python):
  - Python 3.13 (OpenSSL 3.0)  → chỉ X25519           (TRƯỚC)
  - Python 3.14 (OpenSSL 3.5)  → X25519MLKEM768 mặc định (SAU), không cần cấu hình
  python -m uvicorn main:app --port 8443 --ssl-keyfile certs/dev-key.pem --ssl-certfile certs/dev-cert.pem
"""
import argparse
import re
import shutil
import socket
import ssl
import statistics
import subprocess
import sys
import time
from pathlib import Path

BACKEND = Path(__file__).resolve().parents[1]
CERT_DIR = BACKEND / "certs"
GROUPS = {"classical": "X25519", "hybrid-pq": "X25519MLKEM768"}


def openssl() -> str:
    exe = shutil.which("openssl")
    if not exe:
        sys.exit("Không tìm thấy openssl trên PATH (cần >= 3.5).")
    version = subprocess.run([exe, "version"], capture_output=True, text=True).stdout
    major, minor = map(int, re.search(r"OpenSSL (\d+)\.(\d+)", version).groups())
    if (major, minor) < (3, 5):
        sys.exit(f"{version.strip()} chưa hỗ trợ ML-KEM, cần >= 3.5.")
    return exe


def make_cert() -> None:
    CERT_DIR.mkdir(exist_ok=True)
    key, cert = CERT_DIR / "dev-key.pem", CERT_DIR / "dev-cert.pem"
    subprocess.run([
        openssl(), "req", "-x509", "-newkey", "ec", "-pkeyopt", "ec_paramgen_curve:P-256",
        "-nodes", "-days", "365", "-subj", "/CN=footballbooking-dev",
        "-addext", "subjectAltName=DNS:localhost,IP:127.0.0.1,IP:10.0.2.2",
        "-keyout", str(key), "-out", str(cert)], check=True, capture_output=True)
    print(f"Đã tạo {cert.relative_to(BACKEND)} và {key.relative_to(BACKEND)}")


def handshake(exe: str, target: str, group: str) -> dict:
    """Một lần bắt tay bằng openssl s_client: nhóm khoá thương lượng + số byte."""
    host = target.rsplit(":", 1)[0]
    proc = subprocess.run(
        [exe, "s_client", "-connect", target, "-servername", host, "-groups", group,
         "-tls1_3"], input="", capture_output=True, text=True, timeout=20)
    out = proc.stdout + proc.stderr
    # OpenSSL in "Negotiated TLS1.3 group" cho nhóm lai, "Peer Temp Key" cho X25519.
    negotiated = (re.search(r"Negotiated TLS1\.3 group: (\S+)", out)
                  or re.search(r"Peer Temp Key: ([^,\s]+)", out))
    sizes = re.search(r"handshake has read (\d+) bytes and written (\d+) bytes", out)
    read = int(sizes.group(1)) if sizes else 0
    return {
        "group": negotiated.group(1) if negotiated and read else None,
        "read": read,
        "written": int(sizes.group(2)) if sizes else 0,
    }


def handshake_ms(target: str, rounds: int) -> float:
    """Thời gian bắt tay TLS 1.3 đầy đủ (kết nối mới mỗi lần) bằng ssl của Python
    đang chạy — với Python 3.14 (OpenSSL 3.5) client đề xuất X25519MLKEM768 trước."""
    host, port = target.rsplit(":", 1)
    ctx = ssl.create_default_context()
    ctx.check_hostname = False
    ctx.verify_mode = ssl.CERT_NONE  # chỉ đo thời gian; chứng chỉ dev tự ký
    ctx.minimum_version = ssl.TLSVersion.TLSv1_3
    samples = []
    for _ in range(rounds):
        raw = socket.create_connection((host, int(port)), timeout=10)
        started = time.perf_counter()
        tls = ctx.wrap_socket(raw, server_hostname=host)
        samples.append((time.perf_counter() - started) * 1000)
        tls.close()
    return statistics.median(samples)


def check(targets: list, rounds: int) -> None:
    exe = openssl()
    print(f"Client s_client: {subprocess.run([exe, 'version'], capture_output=True, text=True).stdout.strip()}")
    print(f"Client đo thời gian: Python {sys.version.split()[0]} / {ssl.OPENSSL_VERSION}")
    for target in targets:
        print(f"\n== {target}")
        offered = handshake(exe, target, "X25519MLKEM768:X25519")
        print(f"  Client đề xuất cả hai → server chọn: {offered['group'] or 'không bắt tay được'}")
        for label, group in GROUPS.items():
            result = handshake(exe, target, group)
            if not result["group"]:
                print(f"  {label:<10} {group:<15} server KHÔNG hỗ trợ")
                continue
            print(f"  {label:<10} {group:<15} bắt tay: gửi {result['written']:>5} B, nhận {result['read']:>5} B")
        print(f"  Thời gian bắt tay (trung vị {rounds} lần): {handshake_ms(target, rounds):.2f} ms")


def main() -> None:
    if hasattr(sys.stdout, "reconfigure"):
        sys.stdout.reconfigure(encoding="utf-8")
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    sub = parser.add_subparsers(dest="cmd", required=True)
    sub.add_parser("cert")
    chk = sub.add_parser("check")
    chk.add_argument("targets", nargs="+", help="host:port")
    chk.add_argument("--rounds", type=int, default=10)
    sub.add_parser("info", help="OpenSSL mà Python hiện tại dùng cho uvicorn")
    args = parser.parse_args()
    if args.cmd == "cert":
        make_cert()
    elif args.cmd == "check":
        check(args.targets, args.rounds)
    else:
        print(f"Python {sys.version.split()[0]} dùng {ssl.OPENSSL_VERSION}")


if __name__ == "__main__":
    main()
