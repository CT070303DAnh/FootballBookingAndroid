# Cache thời tiết và vòng đời listener — số đo

Sinh bởi `python tests/lifecycle/measure_lifecycle.py`. Mỗi lần mở cách nhau 1 phút (trong hạn cache 10 phút); cache gợi ý 30 giây của AiViewModel không được tính.

## Số lần gọi OpenWeather API

| Kịch bản | Bản gốc (81897b1) | HEAD | Hiện tại |
|---|---:|---:|---:|
| Mở màn AI 10 lần, có GPS, ViewModel được giữ (xoay/chuyển tab) | 1 | 1 | 1 |
| Mở màn AI 10 lần, không GPS (fallback Hà Nội), ViewModel được giữ | 10 | 1 | 1 |
| Mở màn AI 10 lần, có GPS, ViewModel tạo lại mỗi lần | 1 | 10 | 1 |
| Mở màn AI 10 lần, không GPS, ViewModel tạo lại mỗi lần | 10 | 10 | 1 |
| Mở 10 lần, 5 lần ở TP.HCM rồi 5 lần ở Hà Nội | 1 (⚠ 5 lần sai vị trí) | 2 | 2 |
| Mở lại khi request trước chưa về (vị trí đã đổi) | 2 gọi, 1 lần hiện kết quả cũ | 2 gọi, 0 lần hiện kết quả cũ | 2 gọi, 0 lần hiện kết quả cũ |

## Listener Firestore danh sách sân

Mỗi ô: **listener đang sống** / **listener cấp dữ liệu cho trang chủ** (đúng phải là 1) / listener mồ côi (chủ đã huỷ) / số listener đã gỡ mà callback muộn vẫn ghi dữ liệu.

| Bước | Bản gốc (81897b1) | HEAD | Hiện tại |
|---|---|---|---|
| 1. Mở app — trang chủ | 1 / 1 / 0 / 0 | 1 / 1 / 0 / 0 | 1 / 1 / 0 / 0 |
| 2. Chuyển sang tab AI | 1 / **0** ⚠ / 0 / 1 | 2 / 1 / 0 / 0 | 2 / 1 / 0 / 0 |
| 3. Xoay màn hình 3 lần ở tab AI | 1 / **0** ⚠ / 0 / 4 | 2 / 1 / 0 / 0 | 2 / 1 / 0 / 0 |
| 4. Quay lại trang chủ | 1 / **0** ⚠ / 0 / 4 | 2 / 1 / 0 / 0 | 2 / 1 / 0 / 0 |
| 5. Mở lại tab AI | 1 / **0** ⚠ / 0 / 5 | 2 / 1 / 0 / 0 | 2 / 1 / 0 / 0 |
| 6. ViewModel AI bị huỷ | 0 / **0** ⚠ / 0 / 6 | 1 / 1 / 0 / 0 | 1 / 1 / 0 / 0 |
| Tổng số lần đăng ký listener | 6 | 6 | 6 |
| Listener đã gỡ nhưng callback muộn vẫn ghi dữ liệu | 6 | 0 | 0 |
