"""N4 — Đo mức bảo vệ chuỗi cung ứng phần mềm (OWASP Top 10:2025 A03).

Chạy từ thư mục gốc repo:
    python tools/check_supply_chain.py

Chỉ số (trước → sau khi áp dụng N4):
  Backend : số thư viện (kể cả gián tiếp) được khoá phiên bản + hash SHA-256
  Android : số thành phần Gradle có checksum trong gradle/verification-metadata.xml
  JitPack : kho JitPack có bị giới hạn đúng module cần dùng không
  SBOM    : có danh sách thành phần CycloneDX không
"""
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]


def backend() -> dict:
    direct = [line.strip() for line in (ROOT / "backend/requirements.txt").read_text(encoding="utf-8").splitlines()
              if line.strip() and not line.startswith("#")]
    lock = ROOT / "backend/requirements.lock"
    locked = hashed = 0
    if lock.exists():
        text = lock.read_text(encoding="utf-8")
        blocks = re.split(r"\n(?=[A-Za-z0-9_.\-\[\]]+==)", "\n" + text)
        for block in blocks:
            if re.match(r"\s*[A-Za-z0-9_.\-\[\]]+==", block):
                locked += 1
                hashed += "--hash=sha256:" in block
    return {"direct": len(direct), "direct_exact_pin": sum("==" in d for d in direct),
            "lock_file": lock.exists(), "locked": locked, "hashed": hashed}


def gradle() -> dict:
    meta = ROOT / "gradle/verification-metadata.xml"
    settings = (ROOT / "settings.gradle.kts").read_text(encoding="utf-8")
    jitpack = re.search(r'maven\s*\{\s*url\s*=\s*uri\("https://jitpack\.io"\)(.*?)\n    \}', settings, re.S)
    scoped = bool(jitpack and "content" in jitpack.group(1))
    if not meta.exists():
        return {"metadata": False, "components": 0, "artifacts": 0, "jitpack_scoped": scoped}
    text = meta.read_text(encoding="utf-8")
    return {"metadata": True,
            "verify_checksums": "<verify-metadata>true</verify-metadata>" in text,
            "components": text.count("<component "),
            "artifacts": len(re.findall(r'<sha256 value="', text)),
            "jitpack_scoped": scoped}


def pylock() -> dict:
    """PEP 751: số gói trong backend/pylock.toml có hash cho mọi file phân phối."""
    path = ROOT / "backend/pylock.toml"
    if not path.exists():
        return {"pylock": False, "packages": 0, "hashed": 0}
    import tomllib
    packages = tomllib.loads(path.read_text(encoding="utf-8")).get("packages", [])
    files = lambda p: p.get("wheels", []) + ([p["sdist"]] if "sdist" in p else [])
    hashed = sum(bool(files(p)) and all("sha256" in f.get("hashes", {}) for f in files(p)) for p in packages)
    return {"pylock": True, "packages": len(packages), "hashed": hashed}


def sbom() -> dict:
    path = ROOT / "backend/sbom/backend.cdx.json"
    prov = ROOT / "backend/sbom/provenance.json"
    result = {"backend_sbom": path.exists(), "components": 0, "provenance_verified": 0, "provenance_total": 0}
    if path.exists():
        result["components"] = len(json.loads(path.read_text(encoding="utf-8")).get("components", []))
    if prov.exists():  # sinh bởi tools/verify_provenance.py (PEP 740)
        data = json.loads(prov.read_text(encoding="utf-8"))
        result.update(provenance_verified=data["verified"], provenance_total=data["total"])
    return result


def main() -> None:
    if hasattr(sys.stdout, "reconfigure"):
        sys.stdout.reconfigure(encoding="utf-8")
    b, p, g, s = backend(), pylock(), gradle(), sbom()
    print("== Backend (Python)")
    print(f"  Khai báo trực tiếp       : {b['direct']} (ghim chính xác '==': {b['direct_exact_pin']})")
    print(f"  requirements.lock        : {'có' if b['lock_file'] else 'KHÔNG'}"
          f" — {b['locked']} gói khoá phiên bản, {b['hashed']} gói có hash SHA-256")
    print(f"  pylock.toml (PEP 751)    : {'có' if p['pylock'] else 'KHÔNG'}"
          f" — {p['packages']} gói, {p['hashed']} gói có hash cho mọi file")
    print(f"  Nguồn gốc PEP 740        : {s['provenance_verified']}/{s['provenance_total'] or b['locked']}"
          " gói đã xác minh chữ ký Sigstore")
    print("== Android (Gradle)")
    print(f"  verification-metadata.xml: {'có' if g['metadata'] else 'KHÔNG'}"
          f" — {g['components']} thành phần, {g['artifacts']} file có SHA-256")
    print(f"  JitPack giới hạn module  : {'có' if g['jitpack_scoped'] else 'KHÔNG (mọi group com.github.* đều có thể bị trả về từ JitPack)'}")
    print("== SBOM")
    print(f"  backend.cdx.json         : {'có' if s['backend_sbom'] else 'KHÔNG'} — {s['components']} thành phần")
    print(json.dumps({"backend": b, "pylock": p, "gradle": g, "sbom": s}, ensure_ascii=False))


if __name__ == "__main__":
    main()
