"""M6 — Xác minh nguồn gốc (provenance) thư viện Python theo PEP 740.

Hash trong backend/pylock.toml chỉ chứng minh "file không đổi so với lúc khoá".
Attestation PEP 740 chứng minh thêm: file đó do ĐÚNG pipeline CI của tác giả
(GitHub/GitLab/Google, qua Trusted Publishing) build và ký bằng Sigstore, ghi vào
nhật ký minh bạch Rekor. Kẻ chiếm tài khoản PyPI của tác giả không thể giả.

Với mỗi gói trong pylock.toml, script lấy hash SHA-256 đã khoá của một file phân
phối, tải attestation từ PyPI Integrity API rồi XÁC MINH CHỮ KÝ (không chỉ kiểm
tra có tồn tại) với danh tính publisher ghi trong attestation.

Cần: pip install pypi-attestations   (công cụ dev, không cài vào backend)
Chạy (thư mục gốc repo): python tools/verify_provenance.py
Kết quả: in bảng + ghi backend/sbom/provenance.json
"""
import json
import sys
import tomllib
import urllib.error
import urllib.request
from pathlib import Path

from pypi_attestations import Distribution, Provenance

ROOT = Path(__file__).resolve().parents[1]
LOCK = ROOT / "backend/pylock.toml"
OUT = ROOT / "backend/sbom/provenance.json"
INTEGRITY = "https://pypi.org/integrity/{name}/{version}/{file}/provenance"


def pick_file(pkg: dict) -> dict | None:
    """Một file đại diện: wheel Windows cp313 nếu có, rồi wheel thuần Python, rồi sdist."""
    wheels = pkg.get("wheels", [])
    for test in (lambda n: "cp313" in n and "win_amd64" in n, lambda n: "none-any" in n, lambda n: True):
        for wheel in wheels:
            name = wheel["url"].rsplit("/", 1)[-1]
            if test(name):
                return {"file": name, "sha256": wheel["hashes"]["sha256"]}
    if "sdist" in pkg:
        return {"file": pkg["sdist"]["url"].rsplit("/", 1)[-1], "sha256": pkg["sdist"]["hashes"]["sha256"]}
    return None


def verify(pkg: dict) -> dict:
    target = pick_file(pkg)
    result = {"name": pkg["name"], "version": pkg["version"], "status": "no-file", "publisher": None}
    if not target:
        return result
    result["file"] = target["file"]
    url = INTEGRITY.format(name=pkg["name"], version=pkg["version"], file=target["file"])
    request = urllib.request.Request(url, headers={"Accept": "application/vnd.pypi.integrity.v1+json"})
    try:
        provenance = Provenance.model_validate_json(urllib.request.urlopen(request, timeout=30).read())
    except urllib.error.HTTPError as error:
        result["status"] = "no-attestation" if error.code == 404 else f"http-{error.code}"
        return result
    dist = Distribution(name=target["file"], digest=target["sha256"])  # đúng hash đã khoá
    try:
        for bundle in provenance.attestation_bundles:
            for attestation in bundle.attestations:
                attestation.verify(bundle.publisher, dist)
            publisher = bundle.publisher
            result["publisher"] = f"{publisher.kind}:{getattr(publisher, 'repository', '')}".rstrip(":")
        result["status"] = "verified"
    except Exception as error:  # chữ ký sai / không khớp hash / sai danh tính
        result["status"] = "INVALID"
        result["error"] = f"{type(error).__name__}: {error}"[:200]
    return result


def main() -> None:
    if hasattr(sys.stdout, "reconfigure"):
        sys.stdout.reconfigure(encoding="utf-8")
    packages = tomllib.loads(LOCK.read_text(encoding="utf-8"))["packages"]
    results = [verify(pkg) for pkg in packages]
    for r in sorted(results, key=lambda r: (r["status"] != "verified", r["name"])):
        print(f"  {r['status']:<15} {r['name']}=={r['version']:<12} {r.get('publisher') or ''}")
    counts = {s: sum(r["status"] == s for r in results) for s in {r["status"] for r in results}}
    verified = counts.get("verified", 0)
    print(f"\nĐã xác minh chữ ký Sigstore: {verified}/{len(results)} gói; "
          f"không có attestation: {counts.get('no-attestation', 0)}; "
          f"chữ ký KHÔNG hợp lệ: {counts.get('INVALID', 0)}")
    OUT.parent.mkdir(exist_ok=True)
    OUT.write_text(json.dumps({"verified": verified, "total": len(results), "counts": counts,
                               "packages": results}, ensure_ascii=False, indent=2), encoding="utf-8")
    sys.exit(1 if counts.get("INVALID") else 0)


if __name__ == "__main__":
    main()
