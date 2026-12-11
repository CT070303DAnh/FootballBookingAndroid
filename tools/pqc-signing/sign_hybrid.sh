#!/usr/bin/env bash
# N2 — Ký APK lai hậu lượng tử (APK Signature Scheme v3.2: EC P-256 + ML-DSA-65).
#
# Yêu cầu:
#   - OpenSSL >= 3.5 (tạo khoá ML-DSA)       — Git for Windows đã có
#   - Android build-tools >= 37.0.0 (apksigner có --hybrid-signer-role)
#   - JDK >= 24 (Java có KeyFactory ML-DSA, JEP 497), ví dụ JDK 25 LTS:
#       export JAVA_HOME="/c/Program Files/Eclipse Adoptium/jdk-25..."
#
# Chạy (Git Bash, từ thư mục gốc repo):
#   ./gradlew :app:assembleDebug
#   bash tools/pqc-signing/sign_hybrid.sh app/build/outputs/apk/debug/app-debug.apk
#
# Kết quả: tools/pqc-signing/out/app-hybrid.apk và báo cáo `apksigner verify`.
# Khoá nằm ở tools/pqc-signing/keys/ (đã .gitignore — KHÔNG commit khoá riêng).
set -euo pipefail
export MSYS_NO_PATHCONV=1

HERE="$(cd "$(dirname "$0")" && pwd)"
KEYS="$HERE/keys"; OUT="$HERE/out"
IN_APK="${1:?Truyền đường dẫn APK cần ký}"
SDK="${ANDROID_HOME:-$LOCALAPPDATA/Android/Sdk}"
BT="${BUILD_TOOLS:-$SDK/build-tools/37.0.0}"
JAVA="${JAVA_HOME:+$JAVA_HOME/bin/}java"
APKSIGNER=("$JAVA" -jar "$BT/lib/apksigner.jar")
mkdir -p "$KEYS" "$OUT"

if ! "$JAVA" -version 2>&1 | grep -Eq 'version "(2[4-9]|[3-9][0-9])'; then
  echo "Cần JDK >= 24 (đang dùng: $("$JAVA" -version 2>&1 | head -1)). Đặt JAVA_HOME rồi chạy lại." >&2
  exit 1
fi

# 1) Khoá cổ điển (EC P-256) + khoá hậu lượng tử (ML-DSA-65), mỗi khoá một chứng chỉ tự ký.
if [ ! -f "$KEYS/pqc.pk8" ]; then
  openssl req -x509 -newkey ec -pkeyopt ec_paramgen_curve:P-256 -nodes -days 9125 \
    -subj "/CN=FootballBooking classical" -keyout "$KEYS/classical.pem" -out "$KEYS/classical.x509.pem"
  openssl genpkey -algorithm ML-DSA-65 -out "$KEYS/pqc.pem"
  openssl req -x509 -new -key "$KEYS/pqc.pem" -days 9125 \
    -subj "/CN=FootballBooking ML-DSA-65" -out "$KEYS/pqc.x509.pem"
  for k in classical pqc; do
    openssl pkcs8 -topk8 -nocrypt -in "$KEYS/$k.pem" -outform DER -out "$KEYS/$k.pk8"
  done
fi

# 2) Căn chỉnh rồi ký: signer 1 = cổ điển (v1/v2/v3.0 cho máy cũ + vai trò classical của v3.2),
#    signer 2 = ML-DSA (vai trò pqc của v3.2, chỉ Android 17+ kiểm tra).
"$BT/zipalign" -f -p 4 "$IN_APK" "$OUT/aligned.apk"
"${APKSIGNER[@]}" sign \
  --key "$KEYS/classical.pk8" --cert "$KEYS/classical.x509.pem" --hybrid-signer-role classical \
  --next-signer \
  --key "$KEYS/pqc.pk8" --cert "$KEYS/pqc.x509.pem" --hybrid-signer-role pqc \
  --out "$OUT/app-hybrid.apk" "$OUT/aligned.apk"

# 3) Kiểm tra: so APK gốc (chỉ chữ ký cổ điển) với APK đã ký lai.
echo "===== APK gốc ====="
"${APKSIGNER[@]}" verify -v --print-certs "$IN_APK" | grep -E "Verified using|Signer|certificate DN|key algorithm" || true
echo "===== APK ký lai v3.2 ====="
"${APKSIGNER[@]}" verify -v --print-certs "$OUT/app-hybrid.apk" | tee "$OUT/verify.txt" \
  | grep -E "Verified using|Signer|certificate DN|key algorithm" || true
