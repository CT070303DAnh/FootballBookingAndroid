# Tối ưu hiệu năng và bảo mật — Kết quả đo trước/sau

Đề tài môn Tối ưu phần mềm. Tài liệu này ghi lại 4 hạng mục tối ưu. Với mỗi hạng mục có: điểm nghẽn, nguyên nhân, cách sửa, số đo **trước** và **sau** trên cùng điều kiện, và các đánh đổi. Số liệu gốc nằm trong [ket-qua/](ket-qua/).

## Tóm tắt

| # | Hạng mục | Chỉ số | Trước | Sau | Cải thiện |
|---|---|---|---:|---:|---:|
| 1 | Backend: tạo phiên PayOS khi 20 khách thanh toán cùng lúc | Tổng thời gian | 1671 ms | 244 ms | **6,8×** |
| | | Độ trễ `/health` p95 trong lúc tải | 1629 ms | 6 ms | **270×** |
| | | Số httpx client được tạo (rò rỉ) | 20 | 1 | **−95%** |
| 2 | Android: AI gợi ý top 10 trên 200 sân | Thời gian tính (trung vị) | 444 µs | 76 µs | **5,9×** |
| | | Bộ nhớ cấp phát mỗi lần | 245 KB | 33 KB | **−87%** |
| 3 | Firestore: mở màn hình tìm sân trống (300 sân) | Lượt đọc tính phí | 1020 | 705 | **−31%** |
| | Firestore: mở trang chủ (300 sân) | Lượt đọc tính phí | 300 | 200 | **−33%** |
| | | Sân chưa duyệt bị lộ cho khách | 40 | 0 | **đã chặn** |
| 4 | Rate limiting: 300 request token rác từ 1 IP | Lượt gọi Firebase Auth | 300 | 60 | **−80%** |
| | Rate limiting: 1 tài khoản spam 100 lần tạo phiên | Transaction Firestore | 100 | 5 | **−95%** |
| | | Chi phí kiểm tra limiter | — | ~1 µs | không đáng kể |

---

## 1. Backend: event loop bị chặn và rò rỉ kết nối PayOS

**Điểm nghẽn.** Có hai vấn đề:
- Trong [payos_service.py](../../backend/services/payos_service.py), `create_session` và `settle_webhook` là hàm `async`, nhưng gọi trực tiếp SDK Firestore đồng bộ (`transaction`, `update`, `stream`). Trong lúc chờ Firestore, event loop của FastAPI bị chặn hoàn toàn: mọi request khác phải xếp hàng, kể cả webhook xác nhận thanh toán và health check.
- `get_payos_client()` tạo `AsyncPayOS()` mới ở mỗi request. Mỗi lần như vậy sinh một `httpx.AsyncClient` và không bao giờ đóng lại. Hậu quả là rò rỉ socket, và lần nào gọi PayOS cũng phải bắt tay TCP/TLS lại vì mất keep-alive.

**Cách sửa.**
- Đưa I/O đồng bộ vào threadpool bằng `run_in_threadpool`.
- Mỗi event loop dùng chung một client PayOS, lưu trong `WeakKeyDictionary` theo loop. Client được đóng khi server tắt thông qua `lifespan` trong [main.py](../../backend/main.py).

**Cách đo.** [bench_payos_concurrency.py](../../backend/benchmarks/bench_payos_concurrency.py) gửi 20 request đồng thời qua ASGI transport, đồng thời liên tục đo `/health`. Độ trễ I/O được giả lập cố định để kết quả lặp lại được: Firestore transaction 60 ms, update 20 ms, PayOS 120 ms.

| Chỉ số | Trước | Sau |
|---|---:|---:|
| Tổng thời gian 20 request | 1670,9 ms | 244,0 ms |
| Trung bình mỗi request | 83,5 ms | 12,2 ms |
| Số mẫu `/health` đo được | 1 | 15 |
| `/health` p50 / p95 | 1629 / 1629 ms | 2,5 / 6,0 ms |
| httpx client được tạo | 20 | 1 |

Bản trước xử lý tuần tự: 20 × (60 + 20) ms ≈ 1,6 s. Bản sau xử lý song song nên thời gian tổng tiến gần đến thời gian của một request đơn lẻ (60 + 120 + 20 = 200 ms).

**Kiểm chứng.** [test_payos_service.py](../../backend/tests/test_payos_service.py) xác nhận rằng transaction và webhook chạy ở worker thread, client được dùng lại và được đóng, phiên cũ không gọi lại PayOS, và lỗi từ PayOS đánh dấu phiên là `failed`.

## 2. Android: thuật toán AI gợi ý — từ sắp xếp toàn bộ sang top-K

**Điểm nghẽn.** Bản cũ của [AiScoringEngine.rankPitches](../../app/src/main/java/com/example/footballbooking/utils/AiScoringEngine.java) làm những việc sau:
- Tính điểm cho **mọi** sân.
- Tạo câu giải thích (`StringBuilder` + `String.format`) cho mọi sân.
- Sắp xếp toàn bộ danh sách, độ phức tạp O(n log n).
- Sau đó `AiViewModel` chỉ lấy 10 phần tử đầu. Hơn 95% chuỗi đã tạo bị bỏ đi.
- Ngoài ra, `hasCover()` bị gọi hai lần cho mỗi sân.

**Cách sửa.** Dùng hàm mới `rankTopPitches(..., K)`:
- Dùng min-heap kích thước K, độ phức tạp O(n log K).
- Chỉ tạo câu giải thích cho K sân sẽ được hiển thị.
- Gọi `hasCover` đúng một lần cho mỗi sân.
- Tính khoảng cách bằng công thức Haversine thuần Java, nhờ đó đo được trên JVM.
- Khi hai sân bằng điểm, giữ nguyên thứ tự đầu vào, tương đương với sắp xếp ổn định của bản cũ.

**Tính đúng.** [AiScoringEngineTest](../../app/src/test/java/com/example/footballbooking/utils/AiScoringEngineTest.java) so sánh với bản sao thuật toán cũ ([LegacyAiScoringEngine](../../app/src/test/java/com/example/footballbooking/utils/LegacyAiScoringEngine.java)) trên 25 seed ngẫu nhiên, nhiều kích thước n và K. Kết quả trùng khớp hoàn toàn về thứ tự, từng điểm thành phần và câu giải thích. Test còn bao phủ các trường hợp: không có GPS, sân bằng điểm, sân bảo trì, và K = 0.

**Cách đo.** [AiScoringBenchmarkTest](../../app/src/test/java/com/example/footballbooking/utils/AiScoringBenchmarkTest.java) đo trên JVM 21, K = 10. Mỗi phép đo được warm-up JIT trước, rồi lấy trung vị của 31–101 lần chạy. Bộ nhớ cấp phát đo bằng `ThreadMXBean`.

| Số sân | Cũ (µs) | Mới (µs) | Nhanh hơn | Cũ (KB cấp phát) | Mới (KB cấp phát) |
|---:|---:|---:|---:|---:|---:|
| 50 | 178,8 | 53,8 | 3,3× | 65,2 | 19,2 |
| 200 | 444,2 | 75,8 | 5,9× | 245,0 | 32,8 |
| 1 000 | 1 205,7 | 244,9 | 4,9× | 1 145,0 | 103,3 |
| 5 000 | 5 391,4 | 1 407,5 | 3,8× | 5 757,8 | 460,6 |
| 20 000 | 25 519,7 | 4 455,9 | 5,7× | 22 886,4 | 1 777,0 |

Lượng bộ nhớ cấp phát giảm có ý nghĩa thực tế trên Android: ít rác hơn thì GC chạy ít hơn, và màn hình ít bị giật hơn.

**Hạn chế.** Số đo lấy trên JVM của máy tính, không phải trên điện thoại. Giá trị tuyệt đối trên máy thật sẽ khác, nhưng tỷ lệ cải thiện phản ánh đúng thay đổi về độ phức tạp thuật toán. Haversine lệch dưới 0,5% so với `Location.distanceBetween` (WGS84), nên không ảnh hưởng đáng kể tới điểm khoảng cách.

## 3. Firestore: giảm lượt đọc và chặn lộ sân chưa duyệt

**Điểm nghẽn** (so với commit `4e611ce`):
- Trang chủ lắng nghe **toàn bộ** collection `pitches`, rồi mới lọc ở client. Cách này tải cả sân đã đóng, sân chờ duyệt và sân bị từ chối.
- Màn hình tìm sân trống lấy mọi sân `available` (kể cả sân chưa duyệt). Với **mỗi** sân, app đọc thêm `timeSlots` (1 lượt, kể cả khi rỗng) và `availability` (1 lượt). Đây là mẫu N+1.

**Cách sửa.**
- Lọc `status == available` và `moderationStatus == approved` ngay trên server.
- Sân dùng slot mặc định thì bỏ qua bước đọc `timeSlots`, chỉ kiểm tra trong bộ nhớ.
- Dùng phân trang `startAfter` thay cho `limit` cố định. Benchmark phát hiện rằng `limit(200)` âm thầm bỏ sót sân khi có hơn 200 sân đạt điều kiện.
- Rules chỉ cho khách đọc sân đã duyệt, và chỉ sân đã duyệt mới được tìm thấy ([FIX_PITCH_DISCOVERY](../FIX_PITCH_DISCOVERY.md)).

**Cách đo.** [perf.reads.mjs](../../tests/firestore/perf.reads.mjs) chạy cả truy vấn cũ và mới trên Firestore emulator, cùng một bộ dữ liệu. Phân bố dữ liệu như sau:
- 10% sân đóng hoặc bảo trì
- 15% sân chờ duyệt hoặc bị từ chối
- 10% sân có lịch riêng
- 5% sân chưa chuẩn bị lịch

Lượt đọc được tính theo bảng giá Firestore. Script còn kiểm tra rằng kết quả tìm sân mới khớp với kết quả cũ sau khi loại sân chưa duyệt.

| Số sân | Trang chủ: trước | sau | Tìm sân: trước | sau | Sân chưa duyệt bị lộ (trước) |
|---:|---:|---:|---:|---:|---:|
| 50 | 50 | 35 | 174 | 121 | 8 |
| 150 | 150 | 110 | 514 | 356 | 21 |
| 300 | 300 | 200 | 1 020 | 705 | 40 |

Thời gian đo trên emulator cho màn hình tìm sân với 300 sân giảm từ 976 ms xuống 599 ms. Con số này chỉ để tham khảo, vì emulator không có độ trễ mạng thật.

**Phương án đã cân nhắc nhưng không chọn.** Có thể bỏ mẫu N+1 đọc `availability` bằng `collectionGroup('availability').where('date', '==', d)`, khi đó chỉ trả về những ngày đã có người đặt. Tuy nhiên, rules cho truy vấn `list` không thể dùng `get()` theo `pitchId` của từng document. Để làm vậy, phải cho mọi người dùng đọc lịch của mọi sân, kể cả sân chưa duyệt và `bookingId`. Nhóm chọn giữ bảo mật và chấp nhận mỗi sân tốn 1 lượt đọc.

## 4. Rate limiting — bảo mật đồng thời tiết kiệm tài nguyên

**Điểm nghẽn.** Mọi API có xác thực đều gọi `verify_id_token(check_revoked=True)`. Hàm này gọi mạng tới Firebase Auth, nên tốn độ trễ và quota. Sau đó API còn đọc hoặc ghi Firestore. Khi không có giới hạn, có hai kiểu tấn công:
- Gửi token rác để tiêu hao quota Firebase và làm chậm người dùng thật (DoS ở tầng ứng dụng).
- Một tài khoản spam tạo hàng loạt phiên thanh toán.

**Cách sửa.** Thêm [rate_limit.py](../../backend/services/rate_limit.py), dùng thuật toán token bucket, không cần thư viện ngoài:
- **Theo IP, trước bước xác thực** (120 request/phút, burst 60). Guard được đặt làm tham số đầu của `customer_uid`, `owner_uid` và `admin_uid`, nên request bị chặn chỉ tốn khoảng 1 µs và không gọi Firebase.
- **Theo UID, sau bước xác thực**, cho các thao tác ghi tốn kém:

  | Thao tác | Giới hạn |
  |---|---|
  | Tạo phiên thanh toán | 10/phút |
  | Gửi đánh giá | 5/phút |
  | Xác nhận tiền mặt | 30/phút |
  | Admin sửa user | 30/phút |

- Webhook PayOS có giới hạn IP riêng, rộng hơn.
- Khi bị chặn, API trả `429` kèm header `Retry-After`.
- Bộ nhớ của limiter có giới hạn (`max_keys`): các bucket đã hồi đầy token được xoá trước.

**Cách đo.** [bench_rate_limit.py](../../backend/benchmarks/bench_rate_limit.py), giả lập `verify_id_token` mất 80 ms và Firestore transaction mất 60 ms.

| Kịch bản | Trước | Sau |
|---|---|---|
| A. 300 token rác từ 1 IP | 300 lượt gọi Firebase Auth, 300 × 401 | **60** lượt gọi, 60 × 401 + 240 × 429 |
| B. 1 tài khoản gửi 100 yêu cầu tạo phiên | 100 transaction Firestore | **5** transaction, 95 × 429 |
| C. Người dùng bình thường, 6 request | 6 × 200 | 6 × 200 (không bị chặn nhầm) |
| Chi phí một lần kiểm tra | — | 0,7–1,2 µs |

Thời gian tổng của kịch bản A dao động nhiều giữa các lần chạy (528–1331 ms), vì nó chủ yếu phản ánh chi phí xử lý 300 request trong cùng một process. Vì vậy chỉ số chính là số lượt gọi Firebase và số transaction Firestore, hai chỉ số này ổn định qua mọi lần chạy.

**Kiểm chứng.** [test_rate_limit.py](../../backend/tests/test_rate_limit.py) kiểm tra các điểm sau:
- Burst và tốc độ hồi token.
- Các khóa độc lập với nhau.
- Bộ nhớ không vượt giới hạn.
- Header `Retry-After` có mặt khi bị chặn.
- Có thể tắt limiter bằng biến môi trường.
- Khi bị chặn theo IP thì Firebase không được gọi.
- Người dùng khác không bị ảnh hưởng.

**Giới hạn của cách làm.**
- Bộ đếm nằm trong RAM của một process. Khi chạy nhiều worker hoặc instance, cần chuyển sang kho dùng chung như Redis.
- Khi chạy sau ngrok hoặc reverse proxy, phải chạy uvicorn với `--proxy-headers --forwarded-allow-ips=<IP proxy>`. Nếu không, mọi người dùng sẽ có chung một IP.

## Cách chạy lại các phép đo

```powershell
# 1 + 4. Backend (không cần Firebase/PayOS thật)
cd backend
python -m benchmarks.bench_payos_concurrency
python -m benchmarks.bench_rate_limit
python -m unittest discover -s tests

# 2. AI scoring (JVM)
.\gradlew :app:testDebugUnitTest --tests "*AiScoringBenchmarkTest" -Pbenchmark
#    → app/build/benchmark/ai_scoring.txt

# 3. Lượt đọc Firestore (cần Java cho emulator)
cd tests/firestore
npm run perf:reads
#    → docs/toi-uu/ket-qua/firestore_reads.md
```

Trên Windows, đôi khi `firebase emulators:exec` không tắt được tiến trình Java của emulator. Nếu lần chạy sau báo `port taken`, hãy dừng tiến trình đang chiếm cổng 8089.

## Hướng phát triển tiếp

- **Đo trên thiết bị thật:** Macrobenchmark và Baseline Profiles cho thời gian khởi động và độ mượt khi cuộn, Firebase Performance Monitoring cho độ trễ thực tế.
- **Báo cáo doanh thu:** hiện tải mọi booking trong tháng về điện thoại để cộng. Có thể dùng truy vấn tổng hợp `sum()/count()`, hoặc tính sẵn vào document `stats/{ownerId}/{month}` khi thanh toán được ghi nhận.
- **Trang chủ:** chuyển listener `limit(200)` sang Paging 3 với `startAfter` để hỗ trợ hơn 200 sân.
- **Custom Claims cho role:** giúp rules không phải `get()` document user ở mỗi request. Cách này cần cơ chế làm mới token khi đổi role hoặc khoá tài khoản.
- **Firebase App Check:** chặn client giả ngay từ tầng Firebase.
