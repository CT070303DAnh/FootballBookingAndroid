# Báo cáo tối ưu hiệu năng và bảo mật — Football Booking

**Môn:** Tối ưu phần mềm · **Đề tài:** Tối ưu hiệu năng và bảo mật
**Hệ thống:** ứng dụng Android đặt sân bóng (Java, MVVM, Firebase) và backend FastAPI thanh toán PayOS

---

## 1. Mục tiêu và phương pháp

Báo cáo tổng hợp toàn bộ các tối ưu đã thực hiện trên dự án. Các tối ưu chia làm ba nhóm:

- **Hiệu năng có số đo:** mỗi hạng mục được đo **trước và sau** trên cùng điều kiện.
- **Bảo mật gắn với hiệu năng:** những thay đổi vừa chặn tấn công, vừa giảm tài nguyên tiêu tốn.
- **Các tối ưu khác đã làm:** có mô tả và minh chứng trong code, nhưng chưa định lượng.

Mọi phép đo tuân theo ba nguyên tắc:

1. **Cùng điều kiện.** Bản cũ và bản mới chạy cùng dữ liệu và cùng kịch bản. Độ trễ mạng được giả lập cố định khi cần, để kết quả lặp lại được.
2. **Đo trên mã thật.** Các phép đo biên dịch hoặc chạy **mã nguồn thật** của từng phiên bản (lấy theo commit Git). Chỉ những phụ thuộc bên ngoài (Firebase, Retrofit, Android framework) được thay bằng lớp giả có bộ đếm.
3. **Tối ưu không được làm sai chức năng.** Mỗi tối ưu có test chứng minh kết quả không đổi, hoặc chỉ thay đổi đúng chỗ mong muốn.

Mốc "bản gốc" là commit `81897b1` (Initial commit) hoặc `4e611ce` (trước đợt tối ưu gần nhất), tuỳ hạng mục. Số liệu gốc nằm trong [ket-qua/](ket-qua/).

---

## 2. Tổng hợp kết quả

| # | Hạng mục | Chỉ số | Trước | Sau | Cải thiện |
|---|---|---|---:|---:|---:|
| 1 | Backend PayOS, 20 khách thanh toán đồng thời | Tổng thời gian | 1 671 ms | 244 ms | **6,8×** |
| | | `/health` p95 trong lúc tải | 1 629 ms | 6 ms | **270×** |
| | | httpx client được tạo (rò rỉ) | 20 | 1 | −95% |
| 2 | AI gợi ý top 10 trên 200 sân | Thời gian tính (trung vị) | 444 µs | 76 µs | **5,9×** |
| | | Bộ nhớ cấp phát mỗi lần | 245 KB | 33 KB | −87% |
| 3 | Mở màn tìm sân trống (300 sân) | Lượt đọc Firestore | 1 020 | 705 | −31% |
| | Mở trang chủ (300 sân) | Lượt đọc Firestore | 300 | 200 | −33% |
| 4 | Mở màn AI 10 lần, không GPS | Lần gọi OpenWeather | 10 | 1 | **−90%** |
| | Mở màn AI 10 lần, ViewModel tạo lại | Lần gọi OpenWeather | 1–10 | 1 | tới −90% |
| | Đổi vị trí (TP.HCM → Hà Nội) | Lần trả thời tiết **sai vị trí** | 5 | 0 | **đã sửa** |
| 5 | Phiên dùng app: Home → AI → xoay 3 lần → … | Trang chủ có listener realtime | **0** từ bước 2 | 1 | **đã sửa** |
| | | Listener đã gỡ vẫn ghi dữ liệu | 6 | 0 | **đã sửa** |
| 6 | Rate limiting: 300 token rác từ 1 IP | Lượt gọi Firebase Auth | 300 | 60 | −80% |
| | 1 tài khoản spam 100 lần tạo phiên | Transaction Firestore | 100 | 5 | −95% |
| 7 | Quyền đọc sân (300 sân) | Sân chưa duyệt lộ cho khách | 40 | 0 | **đã chặn** |

---

## 3. Phần A — Tối ưu hiệu năng có số đo

### A1. Backend: event loop bị chặn và rò rỉ kết nối PayOS

**Vấn đề.** Có hai vấn đề:
- Trong [payos_service.py](../../backend/services/payos_service.py), hàm `create_session` và `settle_webhook` là `async`, nhưng gọi trực tiếp SDK Firestore đồng bộ. Trong lúc chờ Firestore, event loop của FastAPI bị chặn: mọi request khác phải xếp hàng, kể cả webhook xác nhận tiền và health check.
- `get_payos_client()` tạo `AsyncPayOS()` mới ở mỗi request, kèm một `httpx.AsyncClient` không bao giờ được đóng. Hậu quả là rò rỉ socket, và lần gọi nào cũng phải bắt tay TLS lại từ đầu.

**Giải pháp.**
- Đưa I/O đồng bộ vào threadpool bằng `run_in_threadpool`.
- Dùng chung một client cho mỗi event loop (lưu trong `WeakKeyDictionary`).
- Đóng client khi server tắt, thông qua `lifespan`.

**Đo.** [bench_payos_concurrency.py](../../backend/benchmarks/bench_payos_concurrency.py) gửi 20 request đồng thời, đồng thời đo `/health` song song. Độ trễ giả lập: Firestore transaction 60 ms, update 20 ms, PayOS 120 ms.

| Chỉ số | Trước | Sau |
|---|---:|---:|
| Tổng thời gian 20 request | 1 670,9 ms | 244,0 ms |
| `/health` p50 / p95 | 1 629 / 1 629 ms | 2,5 / 6,0 ms |
| httpx client được tạo | 20 | 1 |

Bản cũ xử lý tuần tự (20 × 80 ms ≈ 1,6 s). Bản mới xử lý song song, nên tổng thời gian tiến gần đến thời gian của một request (khoảng 200 ms).

**Kiểm chứng:** [test_payos_service.py](../../backend/tests/test_payos_service.py), 7 test.

### A2. Thuật toán AI gợi ý: từ sắp xếp toàn bộ sang top-K

**Vấn đề.** Bản cũ làm những việc sau với mọi sân:
- Tính điểm.
- Tạo câu giải thích (`String.format`).
- Sắp xếp toàn bộ danh sách, độ phức tạp O(n log n).

Sau đó UI chỉ dùng 10 phần tử đầu. Như vậy hơn 95% chuỗi đã tạo bị bỏ đi.

**Giải pháp.** Hàm [AiScoringEngine.rankTopPitches](../../app/src/main/java/com/example/footballbooking/utils/AiScoringEngine.java):
- Dùng min-heap kích thước K, độ phức tạp O(n log K).
- Chỉ tạo câu giải thích cho K sân sẽ hiển thị.
- Kiểm tra "mái che" một lần cho mỗi sân thay vì hai lần.
- Khi bằng điểm, giữ nguyên thứ tự đầu vào, giống sắp xếp ổn định của bản cũ.

**Đo.** Đo trên JVM 21, K = 10, lấy trung vị sau khi warm-up JIT ([AiScoringBenchmarkTest](../../app/src/test/java/com/example/footballbooking/utils/AiScoringBenchmarkTest.java)).

| Số sân | Cũ (µs) | Mới (µs) | Nhanh hơn | Cấp phát cũ (KB) | Cấp phát mới (KB) |
|---:|---:|---:|---:|---:|---:|
| 50 | 178,8 | 53,8 | 3,3× | 65,2 | 19,2 |
| 200 | 444,2 | 75,8 | 5,9× | 245,0 | 32,8 |
| 1 000 | 1 205,7 | 244,9 | 4,9× | 1 145,0 | 103,3 |
| 5 000 | 5 391,4 | 1 407,5 | 3,8× | 5 757,8 | 460,6 |
| 20 000 | 25 519,7 | 4 455,9 | 5,7× | 22 886,4 | 1 777,0 |

Cấp phát ít hơn nghĩa là GC trên Android chạy ít hơn, và màn hình ít bị giật hơn.

**Kiểm chứng.** [AiScoringEngineTest](../../app/src/test/java/com/example/footballbooking/utils/AiScoringEngineTest.java) so sánh với bản sao thuật toán cũ trên 25 seed ngẫu nhiên. Kết quả trùng **hoàn toàn** về thứ tự, từng điểm thành phần và câu giải thích.

### A3. Firestore: giảm lượt đọc tính phí

**Vấn đề.** Đây là tình trạng ở commit `4e611ce`:
- Trang chủ lắng nghe **toàn bộ** collection `pitches`, rồi mới lọc ở client.
- Màn tìm sân trống đọc thêm `timeSlots` và `availability` cho **từng** sân (mẫu N+1). Lượt đọc `timeSlots` diễn ra cả khi sân dùng lịch mặc định và collection đó rỗng.

**Giải pháp.**
- Lọc `status` và `moderationStatus` ngay trên server.
- Bỏ lượt đọc `timeSlots` với sân dùng lịch mặc định, thay bằng kiểm tra trong bộ nhớ.
- Dùng phân trang `startAfter` thay cho `limit` cố định.

**Đo.** [perf.reads.mjs](../../tests/firestore/perf.reads.mjs) chạy trên Firestore emulator. Lượt đọc được tính theo bảng giá Firestore. Script còn kiểm tra kết quả tìm sân mới khớp với kết quả cũ sau khi loại sân chưa duyệt.

| Số sân | Trang chủ: trước | sau | Tìm sân: trước | sau |
|---:|---:|---:|---:|---:|
| 50 | 50 | 35 | 174 | 121 |
| 150 | 150 | 110 | 514 | 356 |
| 300 | 300 | 200 | 1 020 | 705 |

### A4. Cache thời tiết

**Vấn đề ở bản gốc** (`81897b1`, [WeatherRepository](../../app/src/main/java/com/example/footballbooking/data/repository/WeatherRepository.java) là singleton):
- Nhánh không có GPS (`getWeatherHanoi`) **không có cache**, nên lần mở màn AI nào cũng gọi API.
- Nhánh có GPS có cache, nhưng **không kiểm tra toạ độ**. Người dùng đổi vị trí trong vòng 10 phút vẫn nhận thời tiết của nơi cũ.
- Request cũ trả về muộn có thể ghi đè kết quả mới.

**Giải pháp, chia hai bước:**
1. *Bước 1 ([FIX_WEATHER_REQUESTS](../FIX_WEATHER_REQUESTS.md)):*
   - Cache theo khoá toạ độ hoặc thành phố, hết hạn sau 10 phút, dùng đồng hồ monotonic.
   - Request mới huỷ request cũ, callback muộn bị bỏ qua nhờ số thế hệ.
   - Mỗi ViewModel có repository riêng.
2. *Bước 2 (đợt này):* phép đo phát hiện ra **hồi quy** của bước 1. Vì cache nằm trong repository riêng của từng ViewModel, mỗi khi ViewModel bị tạo lại (process bị hệ thống thu hồi, đăng xuất rồi đăng nhập lại) thì cache mất, và số lần gọi tăng từ 1 lên 10. Bước này đưa **cache lên mức process (static)**, còn phần huỷ request và số thế hệ vẫn riêng cho từng ViewModel.

**Đo.** [measure_lifecycle.py](../../tests/lifecycle/measure_lifecycle.py) biên dịch `WeatherRepository` thật của từng phiên bản, dùng API giả có đếm số lần gọi. Mỗi lần mở cách nhau 1 phút, tức là vẫn trong hạn cache.

| Kịch bản (mở màn AI 10 lần) | Bản gốc | Bước 1 (HEAD) | Bước 2 (hiện tại) |
|---|---:|---:|---:|
| Có GPS, ViewModel được giữ (xoay màn hình, chuyển tab) | 1 | 1 | **1** |
| Không GPS, ViewModel được giữ | 10 | 1 | **1** |
| Có GPS, ViewModel tạo lại mỗi lần | 1 | 10 ⚠ | **1** |
| Không GPS, ViewModel tạo lại mỗi lần | 10 | 10 | **1** |
| 5 lần ở TP.HCM rồi 5 lần ở Hà Nội | 1 (⚠ **5 lần sai vị trí**) | 2 | **2** |
| Mở lại khi request trước chưa về, vị trí đã đổi | 2 gọi, **1 lần hiện kết quả cũ** | 2 gọi, 0 | **2 gọi, 0** |

Bản hiện tại đạt mức tối thiểu ở mọi kịch bản: mỗi vị trí chỉ gọi API một lần trong 10 phút, và không bao giờ trả sai vị trí. Hàng "đổi vị trí" cho thấy bản gốc chỉ gọi ít vì nó **trả sai dữ liệu**, đó không phải là tối ưu.

Ngoài cache thời tiết, `AiViewModel` còn có cache kết quả gợi ý trong 30 giây. Mở lại màn AI trong vòng 30 giây thì không tính lại điểm và không gọi cả thời tiết lẫn Firestore. Lớp cache này không được tính trong bảng trên.

**Kiểm chứng:** [check_weather_requests.py](../../tests/lifecycle/check_weather_requests.py), 12 kiểm tra đều đạt.

### A5. Vòng đời listener Firestore

**Vấn đề ở bản gốc.** `PitchRepository` là singleton chỉ có **một ô** chứa listener, nhưng được dùng chung bởi `PitchViewModel` (trang chủ và bản đồ, gắn với Activity) và `AiViewModel` (tab AI). Hậu quả:
- Khi màn AI đăng ký listener, nó **gỡ mất listener của trang chủ**. Vì `PitchViewModel` chỉ đăng ký một lần trong constructor, trang chủ mất cập nhật realtime cho đến hết phiên.
- Khi `AiViewModel` bị huỷ, nó gỡ luôn listener đang dùng chung, nên không còn listener nào.
- Callback đã xếp hàng trên main thread trước lúc `remove()` vẫn ghi vào LiveData, tức là dữ liệu cũ có thể đè lên dữ liệu mới.

**Giải pháp** ([FIX_LISTENER_LIFECYCLE](../FIX_LISTENER_LIFECYCLE.md)):
- Mỗi ViewModel có repository riêng (`createScoped()`), nên `onCleared()` chỉ gỡ listener của chính nó.
- Dùng số thế hệ để bỏ qua callback đến sau khi đã gỡ.

**Đo.** Cũng bằng [measure_lifecycle.py](../../tests/lifecycle/measure_lifecycle.py). Script biên dịch `PitchRepository` thật, rồi chạy một phiên dùng app mô phỏng đúng chuỗi lời gọi trong code. Mỗi ô gồm bốn số: **listener đang sống** / **listener cấp dữ liệu cho trang chủ** (đúng phải là 1) / listener mồ côi / listener đã gỡ nhưng callback muộn vẫn ghi dữ liệu.

| Bước trong phiên dùng app | Bản gốc | Hiện tại |
|---|---|---|
| 1. Mở app, vào trang chủ | 1 / 1 / 0 / 0 | 1 / 1 / 0 / 0 |
| 2. Chuyển sang tab AI | 1 / **0** ⚠ / 0 / 1 | 2 / 1 / 0 / 0 |
| 3. Xoay màn hình 3 lần ở tab AI | 1 / **0** ⚠ / 0 / 4 | 2 / 1 / 0 / 0 |
| 4. Quay lại trang chủ | 1 / **0** ⚠ / 0 / 4 | 2 / 1 / 0 / 0 |
| 5. Mở lại tab AI | 1 / **0** ⚠ / 0 / 5 | 2 / 1 / 0 / 0 |
| 6. ViewModel AI bị huỷ | **0** / **0** ⚠ / 0 / 6 | 1 / 1 / 0 / 0 |

Cách đọc bảng:
- **Bản gốc** không bị rò rỉ theo nghĩa tích luỹ listener: lúc nào cũng nhiều nhất 1 listener, nhờ singleton. Lỗi của nó là **sai chủ sở hữu**. Trang chủ mất realtime từ bước 2, và 6 listener đã gỡ vẫn đẩy dữ liệu cũ vào UI.
- **Bản hiện tại** giữ đúng một listener cho mỗi màn hình còn sống. Xoay màn hình không làm tăng số listener, vì listener cũ được thay chứ không cộng thêm. Không có listener mồ côi, và không có callback muộn nào được nhận.

Việc giả định ViewModel được giữ khi chuyển tab dựa trên cơ chế multiple back stack của Navigation Component 2.4+ (dự án dùng 2.8, kết hợp `NavigationUI.setupWithNavController`).

---

## 4. Phần B — Bảo mật gắn với hiệu năng

### B1. Rate limiting (có số đo)

**Vấn đề.** Mọi API có xác thực đều gọi `verify_id_token(check_revoked=True)`, tức là một lượt gọi mạng tới Firebase Auth, rồi mới đọc hoặc ghi Firestore. Khi không có giới hạn, kẻ tấn công có thể spam để tiêu hao quota và chi phí, làm chậm người dùng thật (DoS ở tầng ứng dụng), hoặc tạo hàng loạt phiên thanh toán.

**Giải pháp.** Thêm [rate_limit.py](../../backend/services/rate_limit.py), dùng token bucket, không cần thư viện ngoài:
- **Theo IP, trước bước xác thực:** 120 request/phút. Request bị chặn chỉ tốn khoảng 1 µs và không gọi Firebase.
- **Theo UID, sau bước xác thực:** tạo phiên thanh toán 10/phút, gửi đánh giá 5/phút, xác nhận tiền mặt và admin sửa user 30/phút.
- Khi bị chặn, API trả `429` kèm header `Retry-After`. Bộ nhớ của limiter có giới hạn.

| Kịch bản | Trước | Sau |
|---|---|---|
| 300 request token rác từ 1 IP | 300 lượt gọi Firebase Auth | **60** lượt gọi (240 bị chặn bằng 429) |
| 1 tài khoản gửi 100 yêu cầu tạo phiên | 100 transaction Firestore | **5** transaction |
| Người dùng bình thường, 6 request | 6 × 200 | 6 × 200 (không bị chặn nhầm) |

**Kiểm chứng:** [test_rate_limit.py](../../backend/tests/test_rate_limit.py), 8 test. Có test chứng minh request bị chặn theo IP không gọi tới Firebase.

### B2. Chỉ hiển thị sân đã duyệt (có số đo)

Firestore rules và truy vấn mới chỉ cho khách thấy sân `available` và đã được duyệt ([FIX_PITCH_DISCOVERY](../FIX_PITCH_DISCOVERY.md)). Thay đổi này đồng thời giảm lượt đọc ở mục A3. Với bộ dữ liệu 300 sân, bản cũ để lộ **40 sân chưa duyệt** cho khách, bản mới lộ **0**. Có 70 test rules chạy trên emulator, đều đạt.

### B3. Các bản sửa bảo mật nền tảng (không định lượng)

| Mã | Nội dung | Tài liệu |
|---|---|---|
| C1 | Chặn tự nâng quyền: user chỉ sửa được tên, SĐT, avatar, fcmToken. Không suy role từ email | [FIX_C1](../FIX_C1_PROFILE_AUTHORIZATION.md) |
| C2 | Toàn vẹn đơn: rules kiểm tra giá, slot, dịch vụ, giờ ở tương lai. Booking và khoá lịch ghi trong cùng transaction | [FIX_C2](../FIX_C2_BOOKING_INTEGRITY.md) |
| C3 | Secret thanh toán chỉ có ở backend. Số tiền lấy từ Firestore. Chỉ webhook có chữ ký mới ghi `paid` | [FIX_C3](../FIX_C3_PAYMENT_VERIFICATION.md) |
| H11 | Quy trình duyệt chủ sân. Role thiếu hoặc lạ bị từ chối, không mặc định thành customer | [FIX_H11](../FIX_H11_OWNER_APPROVAL.md) |
| — | Storage rules (chỉ ảnh, dưới 5 MB, đúng chủ sân), phân quyền chat, `allowBackup=false`, bắt buộc HTTPS ở bản release, `check_revoked=True`, khoá `payment_sessions` với client | [firestore.rules](../../firestore.rules), [storage.rules](../../storage.rules) |

---

## 5. Phần C — Các tối ưu khác đã thực hiện (chưa định lượng)

| Nhóm | Tối ưu | Lợi ích |
|---|---|---|
| Cache | Cache kết quả gợi ý AI 30 giây theo vị trí | Mở lại màn AI không tính lại điểm, không gọi mạng |
| Cache | Dùng lại phiên thanh toán còn hiệu lực | Không tạo link PayOS trùng, bớt lệnh gọi API |
| Giới hạn dữ liệu | `limit()` cho các listener: lịch sử đơn và đơn của owner 200, review 100, chat 50, danh sách admin | Chặn trên lượt đọc và bộ nhớ |
| Giới hạn dữ liệu | Bỏ `orderBy("rating")` trên server, sắp xếp ở client | Không cần composite index, sân thiếu rating không bị mất |
| Luồng xử lý | Tính điểm AI trên executor nền, task mới huỷ task cũ | Không chặn UI thread |
| Luồng xử lý | Callback thanh toán đến lúc đang có request được xếp hàng chờ | Không mất kết quả thanh toán |
| Đúng đắn khi tranh chấp | Transaction cho đặt sân, duyệt, huỷ, thanh toán | Hai người đặt cùng slot thì chỉ một người thắng |
| Đúng đắn khi tranh chấp | Chặn gửi đơn trùng trong ViewModel | Không tạo đơn đôi |
| Trạng thái UI | RecyclerView dịch vụ bind lại từ ViewModel, có số phiên bản cho phản hồi | Không tái dùng sai checkbox, phản hồi cũ không ghi đè |
| Trạng thái UI | `SavedStateHandle` chỉ lưu ID rồi đối chiếu dữ liệu mới | Khôi phục đúng, không tin giá cũ |
| Trạng thái UI | Splash huỷ animation và callback khi bị đóng | Không rò rỉ, không điều hướng lặp |
| Cảm nhận tốc độ | Skeleton loading (Shimmer), cache ảnh (Glide) | Màn hình có cảm giác nhanh hơn |
| Bản phát hành | R8/ProGuard (`isMinifyEnabled`), log HTTP chỉ ở bản debug | APK nhỏ hơn, không tốn chi phí ghi log |
| Đo đạc | Log `scoring_ms` ở AiViewModel, log thời gian tạo phiên và xử lý webhook ở backend | Có dữ liệu để theo dõi hiệu năng thực tế |

---

## 6. Lỗi phát hiện được nhờ đo đạc

Một kết quả quan trọng của đề tài: việc đo trước và sau phát hiện ra những lỗi mà review code bỏ sót.

| Lỗi | Phát hiện bởi | Xử lý |
|---|---|---|
| `limit(200)` âm thầm bỏ sót sân còn trống khi có hơn 200 sân | Script đếm lượt đọc so sánh kết quả cũ và mới | Phân trang `startAfter` |
| Lối tắt "lịch mặc định" không còn kiểm tra slot có thuộc lịch hay không | Đối chiếu logic với bản cũ khi viết phép đo | Thêm kiểm tra trong bộ nhớ |
| Cache thời tiết theo ViewModel làm hồi quy (1 → 10 lần gọi) | Phép đo A4 | Đưa cache lên mức process |
| Sân cũ thiếu `moderationStatus` hoặc `rating` bị ẩn | Phân tích truy vấn mới | Rules mặc định `approved`, có script backfill |
| Script kiểm tra listener cũ hỏng do đổi API | Chạy lại toàn bộ kiểm thử | Bổ sung lớp giả (xem mục 7) |

---

## 7. Hạn chế và đánh đổi

- **Môi trường đo.**
  - AI scoring đo trên JVM của máy tính, không phải điện thoại. Tỷ lệ cải thiện phản ánh độ phức tạp thuật toán, còn giá trị tuyệt đối sẽ khác.
  - Backend dùng độ trễ giả lập cố định.
  - Lượt đọc Firestore đo trên emulator, nhưng được tính theo đúng quy tắc của bảng giá.
- **Mô hình ViewModel.** Phép đo A4 và A5 dùng repository thật, còn ViewModel được mô phỏng bằng chuỗi lời gọi trích từ code, chưa chạy trên thiết bị.
- **Đánh đổi bảo mật và hiệu năng.** Có thể bỏ mẫu N+1 đọc `availability` bằng truy vấn `collectionGroup`. Tuy nhiên, rules cho truy vấn danh sách không thể kiểm tra từng sân, nên phải cho mọi người đọc lịch của mọi sân, kể cả sân chưa duyệt. Nhóm chọn **giữ bảo mật**.
- **Rate limiter chạy trong RAM của một process.** Khi chạy nhiều worker, cần chuyển sang Redis. Khi chạy sau proxy hoặc ngrok, phải bật `--proxy-headers`.
- **Cache thời tiết dùng chung** có thể giữ dữ liệu tối đa 10 phút. Người dùng vẫn có thể kéo để làm mới, thao tác này xoá cache.
- **Kiểm thử chưa hoàn chỉnh.** Phần kiểm tra tìm kiếm trong [check_pitch_listeners.py](../../tests/lifecycle/check_pitch_listeners.py) còn viết theo cách tìm kiếm cũ (truy vấn `get()`), trước commit `499f82e`. Phần này cần viết lại.

---

## 8. Tái lập kết quả

```powershell
# Backend (không cần Firebase/PayOS thật)
cd backend
python -m benchmarks.bench_payos_concurrency
python -m benchmarks.bench_rate_limit
python -m unittest discover -s tests

# AI scoring (JVM)
.\gradlew :app:testDebugUnitTest --tests "*AiScoringBenchmarkTest" -Pbenchmark

# Cache thời tiết + vòng đời listener (cần JDK)
python tests/lifecycle/measure_lifecycle.py
python tests/lifecycle/check_weather_requests.py

# Lượt đọc Firestore và rules (cần Java cho emulator)
cd tests/firestore
npm run perf:reads
npm test
```

---

## 9. Hướng phát triển

1. **Đo trên thiết bị thật:** Macrobenchmark và Baseline Profiles (khởi động, độ mượt khi cuộn), Firebase Performance Monitoring.
2. **Báo cáo doanh thu:** dùng truy vấn tổng hợp `sum()/count()`, hoặc tính sẵn `stats/{ownerId}/{month}` thay vì tải mọi booking về máy.
3. **Trang chủ:** dùng Paging 3 với `startAfter` để hỗ trợ hơn 200 sân.
4. **Custom Claims cho role:** rules không cần `get()` document user ở mỗi request.
5. **Firebase App Check:** chặn client giả ngay từ tầng Firebase.
6. **Mở rộng phép đo A5 sang `BookingRepository`:** repository này đã dùng `createScoped()` cho AI và lịch sử đơn, nhưng phép đo hiện mới bao phủ `PitchRepository`.
