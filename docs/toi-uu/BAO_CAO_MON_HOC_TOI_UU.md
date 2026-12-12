<div align="center">

**BAN CƠ YẾU CHÍNH PHỦ**  
**HỌC VIỆN KỸ THUẬT MẬT MÃ**  
~~~~~~*~~~~~~

# BÁO CÁO MÔN HỌC
## TỐI ƯU PHẦN MỀM DI ĐỘNG

### ĐỀ TÀI:
### TỐI ƯU HÓA HIỆU NĂNG VÀ BẢO MẬT CHO ỨNG DỤNG DI ĐỘNG ĐẶT SÂN BÓNG ĐÁ TÍCH HỢP AI GỢI Ý (FOOTBALL PITCH BOOKING AI)

**Giáo viên hướng dẫn:** ThS. Lê Bá Cường *(cập nhật nếu khác)*  
**Thực hiện:** Nhóm …  
- Trần Hải Đăng – *(MSSV)*  
- *(Họ tên thành viên 2 – MSSV)*  
- *(Họ tên thành viên 3 – MSSV)*  
- *(Họ tên thành viên 4 – MSSV)*  

**HÀ NỘI – 2026**

</div>

---

# MỤC LỤC

- [DANH MỤC BẢNG BIỂU](#danh-mục-bảng-biểu)
- [LỜI MỞ ĐẦU](#lời-mở-đầu)
- [CHƯƠNG 1: CƠ SỞ LÝ THUYẾT](#chương-1-cơ-sở-lý-thuyết)
  - [1.1 Đặt vấn đề](#11-đặt-vấn-đề)
  - [1.2 Những hạn chế của Smartphone và kiến trúc di động hiện nay](#12-những-hạn-chế-của-smartphone-và-kiến-trúc-di-động-hiện-nay)
    - [1.2.1 Giới hạn bộ nhớ, CPU và bộ thu gom rác trên Android](#121-giới-hạn-bộ-nhớ-cpu-và-bộ-thu-gom-rác-trên-android)
    - [1.2.2 Hạn chế kết nối mạng di động, chi phí đám mây và nút cổ chai đồng thời](#122-hạn-chế-kết-nối-mạng-di-động-chi-phí-đám-mây-và-nút-cổ-chai-đồng-thời)
    - [1.2.3 Nguy cơ mất an toàn thông tin, lạm dụng API và rủi ro chuỗi cung ứng](#123-nguy-cơ-mất-an-toàn-thông-tin-lạm-dụng-api-và-rủi-ro-chuỗi-cung-ứng)
  - [1.3 Các giải pháp](#13-các-giải-pháp)
  - [1.4 Các cơ chế và thuật toán tối ưu hiện đại](#14-các-cơ-chế-và-thuật-toán-tối-ưu-hiện-đại)
    - [1.4.1 Thuật toán chọn Top-K bằng Min-Heap và tính toán trì hoãn](#141-thuật-toán-chọn-top-k-bằng-min-heap-và-tính-toán-trì-hoãn)
    - [1.4.2 Xử lý bất đồng bộ, tái sử dụng kết nối và chế độ đa luồng không GIL trên Python](#142-xử-lý-bất-đồng-bộ-tái-sử-dụng-kết-nối-và-chế-độ-đa-luồng-không-gil-trên-python)
    - [1.4.3 Tối ưu truy vấn Cloud Firestore, lưu đệm theo vòng đời và thu gọn gói bằng R8](#143-tối-ưu-truy-vấn-cloud-firestore-lưu-đệm-theo-vòng-đời-và-thu-gọn-gói-bằng-r8)
    - [1.4.4 Giới hạn tần suất Token Bucket, bảo mật chuỗi cung ứng và mật mã hậu lượng tử](#144-giới-hạn-tần-suất-token-bucket-bảo-mật-chuỗi-cung-ứng-và-mật-mã-hậu-lượng-tử)
  - [1.5 Mô hình hoạt động tổng thể của ứng dụng](#15-mô-hình-hoạt-động-tổng-thể-của-ứng-dụng)
    - [1.5.1 Quy trình gợi ý sân bằng AI, lưu đệm thời tiết và quản lý vòng đời dữ liệu](#151-quy-trình-gợi-ý-sân-bằng-ai-lưu-đệm-thời-tiết-và-quản-lý-vòng-đời-dữ-liệu)
    - [1.5.2 Quy trình tìm sân trống và xử lý thanh toán PayOS bất đồng bộ](#152-quy-trình-tìm-sân-trống-và-xử-lý-thanh-toán-payos-bất-đồng-bộ)
    - [1.5.3 Quy trình bảo vệ đa tầng cho người dùng, dữ liệu và chuỗi cung ứng](#153-quy-trình-bảo-vệ-đa-tầng-cho-người-dùng-dữ-liệu-và-chuỗi-cung-ứng)
  - [1.6 Tổng kết chương 1](#16-tổng-kết-chương-1)
- [CHƯƠNG 2: CÁC GIẢI PHÁP TỐI ƯU HIỆU NĂNG VÀ BẢO MẬT TRONG FOOTBALL BOOKING](#chương-2-các-giải-pháp-tối-ưu-hiệu-năng-và-bảo-mật-trong-football-booking)
  - [2.1 Tối ưu hiệu năng trên ứng dụng Android và Cloud Firestore](#21-tối-ưu-hiệu-năng-trên-ứng-dụng-android-và-cloud-firestore)
    - [2.1.1 Thuật toán gợi ý sân Top-K bằng Min-Heap](#211-thuật-toán-gợi-ý-sân-top-k-bằng-min-heap)
    - [2.1.2 Tối ưu bộ nhớ đệm thời tiết](#212-tối-ưu-bộ-nhớ-đệm-thời-tiết)
    - [2.1.3 Quản lý vòng đời bộ lắng nghe dữ liệu Firestore](#213-quản-lý-vòng-đời-bộ-lắng-nghe-dữ-liệu-firestore)
    - [2.1.4 Tối ưu truy vấn dữ liệu trên Cloud Firestore](#214-tối-ưu-truy-vấn-dữ-liệu-trên-cloud-firestore)
    - [2.1.5 Thu gọn gói tài nguyên R8](#215-thu-gọn-gói-tài-nguyên-r8)
    - [2.1.6 Tối ưu kết nối TCP/TLS phía Android bằng OkHttp Connection Pooling](#216-tối-ưu-kết-nối-tcptls-phía-android-bằng-okhttp-connection-pooling)
    - [2.1.7 Tối ưu luồng nền Android, DiffUtil, Baseline Profiles và tương thích trang nhớ 16 KB](#217-tối-ưu-luồng-nền-android-diffutil-baseline-profiles-và-tương-thích-trang-nhớ-16-kb)
  - [2.2 Tối ưu hiệu năng đồng thời trên Backend FastAPI](#22-tối-ưu-hiệu-năng-đồng-thời-trên-backend-fastapi)
    - [2.2.1 Tách I/O đồng bộ khỏi Event Loop và tái sử dụng PayOS Client](#221-tách-io-đồng-bộ-khỏi-event-loop-và-tái-sử-dụng-payos-client)
    - [2.2.2 Khai thác đa nhân với Python 3.14 Free-Threading và mô hình đa worker kết hợp Redis](#222-khai-thác-đa-nhân-với-python-314-free-threading-và-mô-hình-đa-worker-kết-hợp-redis)
  - [2.3 Các giải pháp bảo mật gắn với hiệu năng và bảo mật nâng cao](#23-các-giải-pháp-bảo-mật-gắn-với-hiệu-năng-và-bảo-mật-nâng-cao)
    - [2.3.1 Giới hạn tần suất hai tầng bằng Token Bucket](#231-giới-hạn-tần-suất-hai-tầng-bằng-token-bucket)
    - [2.3.2 Kiểm soát truy cập và toàn vẹn nghiệp vụ trên Firebase](#232-kiểm-soát-truy-cập-và-toàn-vẹn-nghiệp-vụ-trên-firebase)
    - [2.3.3 Cấu hình bảo mật mạng Android 16](#233-cấu-hình-bảo-mật-mạng-android-16)
    - [2.3.4 Bảo vệ chuỗi cung ứng phần mềm](#234-bảo-vệ-chuỗi-cung-ứng-phần-mềm)
    - [2.3.5 Khảo sát chuyển dịch sang mật mã hậu lượng tử (PQC)](#235-khảo-sát-chuyển-dịch-sang-mật-mã-hậu-lượng-tử-pqc)
    - [2.3.6 Thiết kế bảo mật tổng thể theo khung chuẩn OWASP MASVS v2](#236-thiết-kế-bảo-mật-tổng-thể-theo-khung-chuẩn-owasp-masvs-v2)
  - [2.4 Tổng kết chương 2](#24-tổng-kết-chương-2)
- [CHƯƠNG 3: KẾT QUẢ THỰC NGHIỆM VÀ ĐÁNH GIÁ TỐI ƯU](#chương-3-kết-quả-thực-nghiệm-và-đánh-giá-tối-ưu)
  - [3.1 Phân tích điểm nghẽn, môi trường và phương pháp thực nghiệm](#31-phân-tích-điểm-nghẽn-môi-trường-và-phương-pháp-thực-nghiệm)
    - [3.1.1 Phân tích các điểm nghẽn hệ thống](#311-phân-tích-các-điểm-nghẽn-hệ-thống)
    - [3.1.2 Môi trường và dữ liệu kiểm thử](#312-môi-trường-và-dữ-liệu-kiểm-thử)
    - [3.1.3 Phương pháp đo trước – sau và kiểm chứng đúng đắn](#313-phương-pháp-đo-trước--sau-và-kiểm-chứng-đúng-đắn)
  - [3.2 Kết quả tối ưu hiệu năng phía Android và Cloud Firestore](#32-kết-quả-tối-ưu-hiệu-năng-phía-android-và-cloud-firestore)
    - [3.2.1 Thuật toán AI gợi ý Top-K: thời gian tính và bộ nhớ cấp phát](#321-thuật-toán-ai-gợi-ý-top-k-thời-gian-tính-và-bộ-nhớ-cấp-phát)
    - [3.2.2 Giảm lượt đọc Cloud Firestore và kiểm soát hiển thị bằng Security Rules](#322-giảm-lượt-đọc-cloud-firestore-và-kiểm-soát-hiển-thị-bằng-security-rules)
    - [3.2.3 Bộ nhớ đệm thời tiết và quản lý vòng đời Listener Firestore](#323-bộ-nhớ-đệm-thời-tiết-và-quản-lý-vòng-đời-listener-firestore)
    - [3.2.4 Tối ưu bắt tay TCP/TLS phía Android với OkHttp ConnectionPool](#324-tối-ưu-bắt-tay-tcptls-phía-android-với-okhttp-connectionpool)
    - [3.2.5 Kiểm chứng luồng nền ưu tiên thấp, DiffUtil, Baseline Profiles và trang nhớ 16 KB](#325-kiểm-chứng-luồng-nền-ưu-tiên-thấp-diffutil-baseline-profiles-và-trang-nhớ-16-kb)
  - [3.3 Kết quả tối ưu hiệu năng đồng thời phía Backend](#33-kết-quả-tối-ưu-hiệu-năng-đồng-thời-phía-backend)
    - [3.3.1 Xử lý bất đồng bộ PayOS và độ trễ endpoint /health](#331-xử-lý-bất-đồng-bộ-payos-và-độ-trễ-endpoint-health)
    - [3.3.2 Benchmark Free-Threading và kiểm chứng đa worker kết hợp Redis](#332-benchmark-free-threading-và-kiểm-chứng-đa-worker-kết-hợp-redis)
  - [3.4 Kết quả kiểm thử giới hạn tần suất và các tối ưu bổ sung](#34-kết-quả-kiểm-thử-giới-hạn-tần-suất-và-các-tối-ưu-bổ-sung)
    - [3.4.1 Giới hạn tần suất hai tầng (Token Bucket Rate Limiting)](#341-giới-hạn-tần-suất-hai-tầng-token-bucket-rate-limiting)
    - [3.4.2 Các tối ưu bổ sung về giao diện, xử lý tranh chấp và bản phát hành](#342-các-tối-ưu-bổ-sung-về-giao-diện-xử-lý-tranh-chấp-và-bản-phát-hành)
  - [3.5 Tối ưu theo các chuẩn mới 2025–2026 và đối chiếu OWASP MASVS](#35-tối-ưu-theo-các-chuẩn-mới-20252026-và-đối-chiếu-owasp-masvs)
    - [3.5.1 Bảo vệ chuỗi cung ứng phần mềm theo OWASP Top 10:2025 A03](#351-bảo-vệ-chuỗi-cung-ứng-phần-mềm-theo-owasp-top-102025-a03)
    - [3.5.2 Lock file chuẩn pylock.toml theo PEP 751](#352-lock-file-chuẩn-pylocktoml-theo-pep-751)
    - [3.5.3 Xác minh nguồn gốc thư viện theo PEP 740 (Sigstore)](#353-xác-minh-nguồn-gốc-thư-viện-theo-pep-740-sigstore)
    - [3.5.4 Thu gọn tài nguyên kiểu mới của R8 (AGP 8.12 / 9.0)](#354-thu-gọn-tài-nguyên-kiểu-mới-của-r8-agp-812--90)
    - [3.5.5 Bảo mật mạng theo Android 16: Certificate Transparency, ECH và chặn HTTP](#355-bảo-mật-mạng-theo-android-16-certificate-transparency-ech-và-chặn-http)
    - [3.5.6 Khảo sát bắt tay TLS 1.3 lai hậu lượng tử và hiện trạng ký APK lai v3.2](#356-khảo-sát-bắt-tay-tls-13-lai-hậu-lượng-tử-và-hiện-trạng-ký-apk-lai-v32)
    - [3.5.7 Đối chiếu và đánh giá mức độ đáp ứng chuẩn OWASP MASVS v2](#357-đối-chiếu-và-đánh-giá-mức-độ-đáp-ứng-chuẩn-owasp-masvs-v2)
  - [3.6 Đánh giá tổng hợp các chỉ số, kiểm thử hồi quy, lỗi phát hiện và phân tích đánh đổi](#36-đánh-giá-tổng-hợp-các-chỉ-số-kiểm-thử-hồi-quy-lỗi-phát-hiện-và-phân-tích-đánh-đổi)
    - [3.6.1 Biểu đồ và bảng tổng hợp chỉ số hiệu năng – bảo mật](#361-biểu-đồ-và-bảng-tổng-hợp-chỉ-số-hiệu-năng--bảo-mật)
    - [3.6.2 Kiểm thử hồi quy toàn hệ thống](#362-kiểm-thử-hồi-quy-toàn-hệ-thống)
    - [3.6.3 Các lỗi phát hiện được nhờ đo đạc đối chứng](#363-các-lỗi-phát-hiện-được-nhờ-đo-đạc-đối-chứng)
    - [3.6.4 Phân tích đánh đổi và tổng kết chương 3](#364-phân-tích-đánh-đổi-và-tổng-kết-chương-3)
- [KẾT LUẬN](#kết-luận)
- [TÀI LIỆU THAM KHẢO](#tài-liệu-tham-khảo)
- [PHỤ LỤC](#phụ-lục)
  - [A. Các tệp mã nguồn và kiểm thử đối chiếu](#a-các-tệp-mã-nguồn-và-kiểm-thử-đối-chiếu)
  - [B. Tái hiện các phép đo hiệu năng](#b-tái-hiện-các-phép-đo-hiệu-năng)
  - [C. Tái hiện các kiểm thử bảo mật và kịch bản demo chuẩn 2025–2026](#c-tái-hiện-các-kiểm-thử-bảo-mật-và-kịch-bản-demo-chuẩn-20252026)
  - [D. Phạm vi thực hiện và các giới hạn chưa đo trên thiết bị thật](#d-phạm-vi-thực-hiện-và-các-giới-hạn-chưa-đo-trên-thiết-bị-thật)

---

# DANH MỤC BẢNG BIỂU

- **Bảng 2.1.** Cấu hình các bộ giới hạn tần suất (Token Bucket) trên Backend FastAPI
- **Bảng 2.2.** Các bản sửa bảo mật nền tảng đã triển khai trong hệ thống
- **Bảng 3.1.** Phân tích các điểm nghẽn hiệu năng và bảo mật trong hệ thống
- **Bảng 3.2.** Môi trường thu thập kết quả thực nghiệm
- **Bảng 3.3.** Thời gian tính toán và lượng bộ nhớ cấp phát của thuật toán AI gợi ý (K = 10)
- **Bảng 3.4.** Số lượt đọc Cloud Firestore tính phí và số sân chưa duyệt bị lộ theo quy mô dữ liệu
- **Bảng 3.5.** Số lần gọi OpenWeather API qua các kịch bản mở màn hình AI (10 lần, hạn cache 10 phút)
- **Bảng 3.6.** Trạng thái Firestore Listener danh sách sân trong phiên sử dụng 6 bước
- **Bảng 3.7.** Kết quả kiểm chứng và đo đối chứng OkHttp ConnectionPool (20 yêu cầu liên tiếp)
- **Bảng 3.8.** Kết quả kiểm chứng tối ưu luồng nền Android, DiffUtil, Baseline Profile và trang nhớ 16 KB
- **Bảng 3.9.** Kết quả benchmark 20 yêu cầu tạo phiên thanh toán PayOS đồng thời
- **Bảng 3.10.** Thông lượng xác minh webhook PayOS (webhook/giây) trên Python 3.13, 3.14 (GIL) và 3.14t (không GIL)
- **Bảng 3.11.** Kết quả kiểm chứng tinh chỉnh threadpool `anyio` và Rate Limiting phân tán trên Redis (2 worker)
- **Bảng 3.12.** Kết quả kiểm thử Rate Limiting trong ba kịch bản tấn công và sử dụng bình thường
- **Bảng 3.13.** Các tối ưu bổ sung về giao diện và xử lý dữ liệu đã triển khai
- **Bảng 3.14.** Tổng hợp năm kỹ thuật tối ưu theo chuẩn mới 2025–2026 đã triển khai và kiểm chứng
- **Bảng 3.15.** Mức độ bảo vệ chuỗi cung ứng phần mềm trước và sau khi áp dụng (OWASP A03:2025)
- **Bảng 3.16.** Kết quả kiểm chứng tệp khóa chuẩn `pylock.toml` theo PEP 751
- **Bảng 3.17.** Kết quả xác minh nguồn gốc gói Python theo PEP 740 (Sigstore)
- **Bảng 3.18.** So sánh kích thước APK phát hành trước và sau khi bật R8 Optimized Resource Shrinking
- **Bảng 3.19.** Cấu hình bảo mật mạng Android 16 giữa bản phát hành (Release) và bản phát triển (Debug)
- **Bảng 3.20.** Kết quả khảo sát bắt tay TLS 1.3 cổ điển (`X25519`) và lai hậu lượng tử (`X25519MLKEM768`)
- **Bảng 3.21.** Bảng đối chiếu mức độ đáp ứng bảo mật của hệ thống theo khung chuẩn OWASP MASVS v2
- **Bảng 3.22.** Tổng hợp kết quả kiểm thử hồi quy trên toàn hệ thống
- **Bảng 3.23.** Các lỗi logic và hồi quy hiệu năng phát hiện được nhờ đo đạc đối chứng
- **Bảng 3.24.** Tổng hợp các chỉ số tối ưu hiệu năng và bảo mật chính đã định lượng

---

# LỜI MỞ ĐẦU

Các ứng dụng thương mại dịch vụ trên nền tảng di động, đặc biệt là hệ thống đặt sân bóng đá theo mô hình sàn giao dịch gồm nhiều vai trò (khách hàng, chủ sân, quản trị viên), phải đáp ứng đồng thời nhiều yêu cầu khắt khe: hiển thị danh sách sân theo thời gian thực, tìm kiếm khung giờ trống chính xác, gợi ý sân thông minh theo vị trí và thời tiết, xử lý thanh toán trực tuyến và bảo vệ giao dịch tài chính. Trong thực tế vận hành, nếu kiến trúc truy vấn dữ liệu, thuật toán xử lý trên thiết bị, mô hình xử lý đồng thời phía máy chủ hoặc cơ chế kiểm soát truy cập không được tối ưu bài bản, hệ thống rất dễ gặp tình trạng nghẽn yêu cầu, phát sinh chi phí đám mây lớn, rò rỉ tài nguyên vòng đời và đối mặt với các nguy cơ tấn công ứng dụng lẫn chuỗi cung ứng phần mềm.

Báo cáo sử dụng **Football Pitch Booking AI**, một hệ thống gồm ứng dụng di động Android (viết bằng Java theo kiến trúc MVVM – mô hình tách biệt giao diện với lớp giữ trạng thái và dữ liệu), nền tảng đám mây Firebase (xác thực người dùng Authentication, cơ sở dữ liệu Cloud Firestore, kho ảnh Cloud Storage và thông báo đẩy FCM) cùng máy chủ phụ trợ FastAPI (Python, tích hợp cổng thanh toán PayOS), làm đối tượng nghiên cứu và thực nghiệm. Trọng tâm của đề tài là hai trụ cột gắn kết chặt chẽ: **tối ưu hóa hiệu năng** (từ thuật toán chọn Top-K trên thiết bị, giảm lượt đọc Firestore, quản lý vòng đời luồng dữ liệu và bộ nhớ đệm thời tiết, thu gọn gói cài đặt APK bằng R8 đến giải phóng vòng lặp sự kiện trên FastAPI và đánh giá đa luồng không khóa GIL trên Python 3.14) và **tối ưu hóa bảo mật** (giới hạn tần suất hai tầng bằng thuật toán Token Bucket, kiểm soát truy cập dữ liệu và cấu hình an toàn mạng Android 16, bảo vệ chuỗi cung ứng thư viện theo chuẩn OWASP Top 10:2025 A03 cùng khảo sát chuyển dịch sang mật mã hậu lượng tử cho đường truyền TLS và ký gói APK).

Mọi phép đo trong báo cáo đều tuân thủ nguyên tắc đối chứng trước – sau trên cùng bộ dữ liệu và chạy trên mã nguồn thực tế đối chiếu theo lịch sử Git (mốc gốc từ bản ghi mã nguồn `81897b1` và mốc trước đợt tối ưu `4e611ce`). Bản báo cáo tập trung vào các phép đo kiểm chứng được trên máy phát triển, máy ảo Java (JVM), trình giả lập Firestore cục bộ (Firestore Emulator), môi trường máy chủ bất đồng bộ cục bộ (ASGI) và gói APK phát hành; không suy diễn các chỉ số giật khung hình (jank) hay thời lượng giữ khóa đánh thức CPU (wake lock) trên phần cứng điện thoại vật lý khi chưa có lượt đo thiết bị thật. Phạm vi đã hoàn thiện và các giới hạn thực hiện được phân định rõ tại Phụ lục D.

---

# CHƯƠNG 1: CƠ SỞ LÝ THUYẾT

## 1.1 Đặt vấn đề

Trong một ứng dụng đặt sân bóng đá tích hợp AI tư vấn và thanh toán trực tuyến, trải nghiệm người dùng, chi phí vận hành hạ tầng đám mây và độ an toàn giao dịch chịu tác động trực tiếp từ cả phía thiết bị di động lẫn phía máy chủ. Báo cáo tập trung giải quyết hai nhóm vấn đề cốt lõi:

- **Hiệu năng và tài nguyên hệ thống:** Trên thiết bị Android, thuật toán gợi ý sân có thể cấp phát dư thừa nhiều đối tượng trung gian và sắp xếp toàn bộ danh sách dù chỉ hiển thị một số lượng nhỏ; dữ liệu thời tiết bị gọi mạng lặp lại hoặc trả sai vị trí khi thay đổi tọa độ hay khi thành phần quản lý trạng thái màn hình bị khởi tạo lại; luồng lắng nghe dữ liệu thời gian thực của Firestore bị ghi đè sai chủ sở hữu; truy vấn danh sách và tìm khung giờ trống phát sinh mẫu truy vấn N+1 gây đội chi phí lượt đọc; và gói cài đặt APK chứa nhiều tài nguyên không dùng đến. Ở phía máy chủ FastAPI, việc gọi thư viện truy cập Firestore đồng bộ trực tiếp bên trong hàm xử lý bất đồng bộ làm chặn toàn bộ vòng lặp sự kiện, việc tạo mới đối tượng kết nối HTTP cho mỗi yêu cầu gây rò rỉ tài nguyên mạng, và khóa toàn cục GIL (Global Interpreter Lock) của Python giới hạn khả năng xử lý song song các tác vụ nặng CPU như xác minh chữ ký thông báo thanh toán (webhook).
- **Bảo mật dữ liệu, API và chuỗi cung ứng:** Khi thiếu cơ chế giới hạn tần suất trước bước xác thực, kẻ tấn công có thể gửi lượng lớn thẻ xác thực (token) giả để tiêu hao hạn mức dịch vụ xác thực Firebase Auth hoặc tạo hàng loạt phiên thanh toán rác vào Firestore. Nếu quy tắc truy vấn và quy tắc bảo mật Firestore không đồng bộ, các sân chưa được quản trị viên kiểm duyệt có thể bị lộ ra phía khách hàng, hoặc người dùng có thể tự nâng quyền và can thiệp giá trị đơn hàng. Ở tầng sâu hơn, chuỗi cung ứng thư viện của Python và Android nếu không khóa mã băm toàn vẹn (SHA-256) và xác minh nguồn gốc sẽ dễ bị tấn công tráo gói (nhóm A03 trong OWASP Top 10:2025), đồng thời dữ liệu truyền qua giao thức TLS cổ điển đối mặt với nguy cơ bị thu thập trước rồi giải mã sau khi máy tính lượng tử phát triển.

## 1.2 Những hạn chế của Smartphone và kiến trúc di động hiện nay

### 1.2.1 Giới hạn bộ nhớ, CPU và bộ thu gom rác trên Android

Thiết bị di động hoạt động với dung lượng RAM, công suất CPU và nguồn pin có giới hạn. Trên môi trường thực thi Android Runtime (ART), việc tạo ra hàng loạt đối tượng ngắn hạn (như bộ đệm ghép chuỗi, chuỗi định dạng văn bản hay danh sách trung gian) trong các vòng lặp tính toán không chỉ tiêu tốn chu kỳ CPU mà còn tạo áp lực lên bộ thu gom rác (Garbage Collector – GC). Khi GC phải chạy thường xuyên trong lúc người dùng thao tác, khung hình giao diện dễ bị giật cục.

Bên cạnh đó, vòng đời các thành phần giao diện và quản lý trạng thái trên Android thay đổi liên tục khi người dùng chuyển mục, xoay màn hình hoặc khi hệ điều hành thu hồi tiến trình chạy nền để giải phóng RAM. Nếu ứng dụng dùng mô hình một thực thể duy nhất dùng chung toàn hệ thống (singleton) một cách không phù hợp để quản lý bộ lắng nghe dữ liệu thời gian thực (listener), hoặc đặt bộ nhớ đệm sai phạm vi vòng đời, ứng dụng sẽ gặp hiện tượng mất cập nhật thời gian thực, nhận hàm gọi lại (callback) đến trễ làm ghi đè dữ liệu mới, hoặc gọi lại API mạng lặp đi lặp lại. Ngoài ra, kích thước tệp cài đặt APK lớn làm tăng thời gian tải, chiếm bộ nhớ lưu trữ và tăng chi phí nạp tài nguyên khi khởi chạy.

### 1.2.2 Hạn chế kết nối mạng di động, chi phí đám mây và nút cổ chai đồng thời

Mạng di động có độ trễ cao và băng thông biến động. Mỗi lượt truy vấn dư thừa tới dịch vụ đám mây như Cloud Firestore hay dịch vụ thời tiết OpenWeather không chỉ làm tăng độ trễ hiển thị màn hình mà còn trực tiếp tạo ra chi phí vận hành (Firestore tính phí theo số lượng tài liệu đọc và tính tối thiểu 1 lượt đọc ngay cả với truy vấn trả về tập rỗng). Đặc biệt, mẫu truy vấn N+1 (lấy danh sách N phần tử rồi lặp từng phần tử để đọc thêm tập dữ liệu con gắn với từng tài liệu) khiến tổng số lượt đọc tăng tuyến tính theo bội số của N.

Ở phía máy chủ phụ trợ Python sử dụng FastAPI, toàn bộ các kết nối đồng thời chia sẻ chung một vòng lặp sự kiện đơn luồng (event loop). Chỉ cần một thao tác vào/ra (I/O) đồng bộ chạy trực tiếp trên vòng lặp sự kiện này, toàn bộ các yêu cầu khác — bao gồm cả điểm kiểm tra sức khỏe hệ thống và thông báo xác nhận thanh toán từ cổng thanh toán — sẽ bị xếp hàng chờ tuần tự. Mặt khác, với các tác vụ nặng CPU chạy đa luồng (như phân tích JSON, kiểm tra lược đồ dữ liệu và tính mã xác thực thông điệp HMAC-SHA256 trên số lượng lớn webhook), khóa toàn cục GIL của CPython truyền thống khiến các luồng không thể thực thi mã Python song song thực sự trên nhiều nhân CPU.

### 1.2.3 Nguy cơ mất an toàn thông tin, lạm dụng API và rủi ro chuỗi cung ứng

Ứng dụng đặt sân bóng lưu trữ và xử lý nhiều nhóm dữ liệu nhạy cảm: thông tin định danh khách hàng, tọa độ GPS, lịch sử đặt sân, tài khoản ngân hàng chủ sân, phiên giao dịch thanh toán và các khóa bí mật của hệ thống. Những nguy cơ điển hình bao gồm:

- **Tấn công từ chối dịch vụ tầng ứng dụng (Application-layer DoS) và cạn kiệt hạn mức:** Gửi yêu cầu ồ ạt kèm thẻ xác thực không hợp lệ để ép máy chủ liên tục gọi mạng tới Firebase Authentication, hoặc dùng một tài khoản hợp lệ gửi liên tiếp yêu cầu tạo phiên thanh toán.
- **Lỗ hổng phân quyền và toàn vẹn nghiệp vụ:** Tin tưởng dữ liệu giá tiền, vai trò hoặc trạng thái thanh toán gửi lên từ phía ứng dụng khách thay vì đối chiếu tại máy chủ và quy tắc bảo mật cơ sở dữ liệu.
- **Rủi ro chuỗi cung ứng phần mềm (OWASP Top 10:2025 – A03 Software Supply Chain Failures):** Khai báo thư viện không ghim phiên bản cụ thể, không kiểm tra mã băm SHA-256 đối với các thư viện phụ thuộc gián tiếp (transitive dependencies), hoặc cho phép kho lưu trữ thư viện bên thứ ba phân giải trùng tên gói thuộc các nhà cung cấp lớn.
- **Nguy cơ nghe lén đường truyền và mối đe dọa lượng tử:** Truyền dữ liệu không mã hóa qua HTTP bản rõ, chứng chỉ số giả mạo (tấn công xen giữa – MITM), và kịch bản "thu thập hôm nay, giải mã tương lai" (*Harvest Now, Decrypt Later*) nhắm vào các phiên trao đổi khóa TLS cổ điển (như thuật toán đường cong Elliptic X25519) hoặc chữ ký số phân phối ứng dụng.

## 1.3 Các giải pháp

Để giải quyết các vấn đề trên, nhóm em triển khai hai nhóm giải pháp hỗ trợ lẫn nhau trên toàn hệ thống (chi tiết kiến trúc cài đặt và mã nguồn tiêu biểu được trình bày ở Chương 2):

**1. Nhóm giải pháp tối ưu hiệu năng và tài nguyên:**
- Thay cách sắp xếp toàn bộ danh sách sân có độ phức tạp $O(n \log n)$ bằng thuật toán chọn Top-K sử dụng hàng đợi ưu tiên cực tiểu (min-heap) có độ phức tạp $O(n \log K)$, kết hợp nguyên lý tính toán trì hoãn (chỉ tạo câu giải thích gợi ý cho đúng $K$ sân được chọn hiển thị thay vì tạo cho toàn bộ danh sách).
- Giảm số lượt đọc trên cơ sở dữ liệu đám mây Cloud Firestore bằng cách đẩy điều kiện lọc sân (trạng thái hoạt động và trạng thái kiểm duyệt) lên xử lý ngay tại máy chủ, bỏ bước đọc bảng khung giờ riêng đối với các sân dùng khung giờ mặc định, và áp dụng phân trang theo mốc phần tử cuối thay vì đặt giới hạn số lượng cố định.
- Thiết kế lại cơ chế lưu đệm thời tiết theo hướng chia sẻ bộ nhớ đệm trên toàn tiến trình ứng dụng (phân biệt khóa theo tọa độ hoặc thành phố, đo thời hạn bằng đồng hồ đơn điệu và đánh số thứ tự yêu cầu để loại bỏ phản hồi đến muộn), đồng thời tách riêng đối tượng quản lý luồng dữ liệu thời gian thực cho từng màn hình để tránh xung đột vòng đời.
- Kích hoạt trình tối ưu hóa mã nguồn R8 kết hợp chế độ loại bỏ tài nguyên không dùng đến trên bộ công cụ xây dựng Android thế hệ mới (Android Gradle Plugin 9.2.1) nhằm giảm dung lượng gói cài đặt APK phát hành; đồng thời chuẩn hóa việc dùng chung một hồ kết nối mạng và bộ điều phối luồng của thư viện OkHttp trên toàn ứng dụng Android để tái sử dụng kết nối TCP/TLS (HTTP keep-alive).
- Tối ưu tương tác giữa ứng dụng Android và bộ lập lịch CPU/bộ nhớ ảo: hạ độ ưu tiên luồng xử lý nền xuống mức nền của hệ điều hành (nice +10) để nhường CPU tối đa cho luồng vẽ giao diện, thay thế việc vẽ lại toàn bộ danh sách bằng so sánh sai khác trên luồng nền (`ListAdapter` + `DiffUtil` và cập nhật cục bộ theo payload), biên dịch sẵn các đường chạy nóng bằng **Baseline Profiles** cho ART và kiểm chứng căn chỉnh gói APK tương thích trang nhớ **16 KB** của nhân Linux trên Android 15/16.
- Giải phóng vòng lặp sự kiện (event loop) của máy chủ phụ trợ FastAPI bằng cách chuyển các thao tác đọc/ghi cơ sở dữ liệu đồng bộ sang nhóm luồng xử lý nền (có tinh chỉnh giới hạn kích thước threadpool), tái sử dụng một đối tượng kết nối HTTP duy nhất tới cổng thanh toán PayOS cho mỗi vòng lặp sự kiện và đóng kết nối khi máy chủ dừng, đồng thời đánh giá khả năng khai thác đa nhân CPU bằng chế độ đa luồng không khóa toàn cục GIL trên Python 3.14 và xây dựng phương án chạy đa tiến trình (multi-worker) kết hợp bộ giới hạn tần suất phân tán trên Redis cho môi trường triển khai thực tế.

**2. Nhóm giải pháp bảo mật gắn với hiệu năng và bảo mật nâng cao:**
- Áp dụng cơ chế giới hạn tần suất yêu cầu hai tầng (tầng thứ nhất theo địa chỉ IP chạy trước bước xác thực tài khoản; tầng thứ hai theo mã định danh người dùng chạy sau khi xác thực) dựa trên thuật toán xô thẻ bài (Token Bucket) tự cài đặt bằng Python thuần, vừa ngăn chặn tấn công làm tràn yêu cầu vừa tiết kiệm trực tiếp hạn mức xác thực và giao dịch cơ sở dữ liệu.
- Siết chặt quy tắc phân quyền truy cập cơ sở dữ liệu (Firestore Security Rules), quy tắc lưu trữ tệp (Storage Rules) và cấu hình an toàn mạng trên Android 16 (chặn kết nối HTTP không mã hóa ở bản phát hành, bật kiểm tra minh bạch chứng chỉ và mã hóa tên miền), đồng bộ quyền truy cập với truy vấn để chỉ hiển thị những sân đã được kiểm duyệt, và đối chiếu toàn bộ kiến trúc bảo vệ theo khung chuẩn kiểm định ứng dụng di động **OWASP MASVS v2**.
- Tăng cường an toàn chuỗi cung ứng thư viện theo chuẩn OWASP Top 10:2025 (nhóm A03) bằng cách khóa chặt phiên bản kèm mã băm toàn vẹn SHA-256 cho toàn bộ thư viện trực tiếp và gián tiếp ở cả máy chủ Python (kể cả tệp khóa chuẩn mới PEP 751) lẫn ứng dụng Android, giới hạn phạm vi kho thư viện bên thứ ba, xuất danh mục thành phần phần mềm (SBOM) và xác minh nguồn gốc gói bằng chữ ký số Sigstore (PEP 740).
- Khảo sát chuyển dịch đường truyền sang giao thức TLS 1.3 sử dụng cơ chế trao đổi khóa lai hậu lượng tử (thuật toán cổ điển X25519 kết hợp ML-KEM theo chuẩn NIST FIPS 203), đồng thời xây dựng quy trình ký lai gói cài đặt ứng dụng Android (EC P-256 kết hợp ML-DSA theo chuẩn NIST FIPS 204).

## 1.4 Các cơ chế và thuật toán tối ưu hiện đại

### 1.4.1 Thuật toán chọn Top-K bằng Min-Heap và tính toán trì hoãn

Khi màn hình gợi ý chỉ cần chọn ra $K$ sân có điểm số cao nhất từ danh sách $n$ sân (với $K \ll n$, chẳng hạn $K = 10$), cách làm thông thường là tính toán đầy đủ thông tin rồi sắp xếp toàn bộ danh sách. Cách này tốn độ phức tạp thời gian $O(n \log n)$ và buộc ứng dụng phải khởi tạo đầy đủ các đối tượng kết quả cho cả $n$ phần tử, dù phần lớn trong số đó sẽ bị bỏ đi.

Nếu duy trì một hàng đợi ưu tiên cực tiểu (min-heap) có sức chứa tối đa $K$ phần tử — trong đó phần tử có điểm thấp nhất trong nhóm $K$ ứng viên luôn nằm ở đỉnh — thì mỗi khi xét một sân mới, chương trình chỉ cần so sánh điểm của sân đó với phần tử ở đỉnh trong thời gian $O(1)$. Nếu điểm cao hơn đỉnh, phần tử đỉnh được loại ra và sân mới được đưa vào với chi phí $O(\log K)$. Nhờ đó, độ phức tạp thời gian toàn bài toán giảm xuống còn $O(n \log K)$. Kết hợp với nguyên lý **tính toán trì hoãn (Lazy Evaluation)** — chỉ tạo các chuỗi văn bản giải thích chi tiết sau khi đã chọn xong đúng $K$ sân tốt nhất — ứng dụng tránh được phần lớn việc cấp phát bộ nhớ tạm thời, từ đó giảm đáng kể tần suất chạy bộ thu gom rác (GC) trên thiết bị Android.

### 1.4.2 Xử lý bất đồng bộ, tái sử dụng kết nối và chế độ đa luồng không GIL trên Python

Trong mô hình máy chủ bất đồng bộ đơn luồng như FastAPI (xây dựng trên nền tảng lập trình bất đồng bộ của Python), toàn bộ các yêu cầu đến cùng chia sẻ một vòng lặp sự kiện (event loop). Khi một tác vụ chờ mạng bất đồng bộ tạm dừng để chờ dữ liệu, nó sẽ nhường quyền xử lý lại cho vòng lặp sự kiện, nhờ vậy máy chủ có thể phục vụ đồng thời nhiều kết nối với chi phí chuyển ngữ cảnh rất thấp. Tuy nhiên, nếu một thao tác đọc/ghi đồng bộ (như thư viện truy cập cơ sở dữ liệu Firestore phía máy chủ) được gọi trực tiếp trên vòng lặp sự kiện, toàn bộ máy chủ sẽ bị đứng chờ cho đến khi thao tác đó hoàn tất. Cách xử lý đúng là đẩy các thao tác đồng bộ sang một nhóm luồng xử lý nền (worker threadpool) để vòng lặp sự kiện luôn rảnh tay tiếp nhận yêu cầu mới.

Bên cạnh đó, việc tái sử dụng phiên kết nối HTTP thông qua cơ chế hồ kết nối (connection pooling) giúp duy trì kết nối TCP/TLS đã thiết lập sẵn (HTTP keep-alive), tránh phải thực hiện lại quá trình bắt tay mạng ở mỗi yêu cầu và ngăn ngừa hiện tượng rò rỉ tài nguyên kết nối (socket). Cơ chế này cần được tuân thủ đồng bộ ở cả **phía ứng dụng Android** (dùng chung một hồ kết nối và bộ điều phối luồng của OkHttp cho các dịch vụ mạng thay vì tạo nhiều thực thể độc lập) lẫn **phía máy chủ phụ trợ** (dùng chung một client HTTP bất đồng bộ cho mỗi vòng lặp sự kiện).

Đối với các tác vụ tính toán nặng CPU chạy song song trên nhiều luồng nền (như phân tích dữ liệu JSON, kiểm tra lược đồ và tính toán mã xác thực chữ ký webhook), trình thông dịch Python truyền thống bị giới hạn bởi khóa toàn cục GIL (Global Interpreter Lock — cơ chế chỉ cho phép một luồng thực thi mã Python tại một thời điểm). Chế độ **Python Free-Threading** (theo tiêu chuẩn PEP 703 trên Python 3.14) cho phép tắt khóa GIL, giúp nhiều luồng thực thi mã Python song song thực sự trên nhiều nhân CPU vật lý.

### 1.4.3 Tối ưu truy vấn Cloud Firestore, lưu đệm theo vòng đời và thu gọn gói bằng R8

Cloud Firestore là cơ sở dữ liệu phi quan hệ (NoSQL) lưu trữ dữ liệu dưới dạng các tập hợp tài liệu; tốc độ phản hồi và chi phí vận hành phụ thuộc trực tiếp vào số lượng tài liệu máy chủ phải đọc và gửi về thiết bị. Ba nguyên tắc tối ưu chính gồm: (1) đưa các điều kiện lọc lên phía máy chủ để không truyền tải dữ liệu không cần thiết về điện thoại; (2) tránh mẫu truy vấn N+1 (lấy danh sách N phần tử rồi lặp từng phần tử để gửi thêm truy vấn con) bằng cách tận dụng quy tắc nghiệp vụ hoặc kiểm tra trong bộ nhớ; và (3) áp dụng phân trang theo con trỏ (đọc tiếp từ mốc tài liệu cuối cùng của trang trước) thay vì cắt cứng theo một số lượng cố định, giúp vừa kiểm soát lượng đọc mỗi đợt vừa không bỏ sót dữ liệu khi tập kết quả lớn.

Trên Android, để quản lý vòng đời dữ liệu an toàn và hiệu quả, cần phân tách rõ hai phạm vi:
- **Dữ liệu có thể chia sẻ dùng chung** (như bộ nhớ đệm thông tin thời tiết theo vị trí) nên được lưu ở phạm vi toàn tiến trình ứng dụng, giúp không bị mất dữ liệu đệm khi thành phần quản lý trạng thái màn hình bị hệ thống tạo lại; thời gian hết hạn cần tính theo đồng hồ đơn điệu (đồng hồ đếm thời gian trôi liên tục của hệ thống, không bị sai lệch nếu người dùng đổi giờ thiết bị).
- **Tài nguyên mạng gắn với từng màn hình** (như kết nối lắng nghe dữ liệu thời gian thực hoặc yêu cầu mạng đang chờ phản hồi) phải thuộc quyền sở hữu riêng của từng thành phần quản lý màn hình, kèm biến đếm số thứ tự yêu cầu để chủ động hủy kết nối khi màn hình bị đóng và bỏ qua mọi phản hồi đến trễ.

Ở bước đóng gói bản phát hành, công cụ tối ưu hóa **R8** của Android kết hợp chế độ thu gọn tài nguyên tối ưu (*Optimized Resource Shrinking*, ra mắt từ AGP 8.12 và mặc định từ AGP 9.0) sẽ gộp chung quá trình phân tích mã thực thi và tài nguyên giao diện, từ đó loại bỏ đồng thời các lớp mã không được gọi, các tệp hình ảnh/giao diện thừa và các mục dư thừa trong bảng chỉ mục tài nguyên của gói cài đặt.

### 1.4.4 Giới hạn tần suất Token Bucket, bảo mật chuỗi cung ứng và mật mã hậu lượng tử

**Token Bucket (thuật toán xô thẻ bài)** là cơ chế giới hạn tần suất yêu cầu linh hoạt: mỗi nguồn truy cập được cấp một xô chứa tối đa $B$ thẻ bài (dung lượng burst, cho phép người dùng thật gửi dồn một nhóm yêu cầu hợp lệ trong thời gian ngắn), đồng thời các thẻ bài được nạp lại đều đặn theo tốc độ cố định $r$ thẻ/giây:

$\text{tokens}(t) = \min(B,\ \text{tokens}(t_0) + r \times (t - t_0))$

Mỗi yêu cầu tiêu thụ một thẻ bài; khi xô cạn, yêu cầu bị từ chối với mã `HTTP 429` (*Too Many Requests*) kèm thời gian đề nghị chờ. Khi đặt lớp kiểm tra theo địa chỉ IP chạy ngay trước bước xác thực tài khoản, các yêu cầu rác vượt ngưỡng sẽ bị từ chối trong vài micro-giây mà không phát sinh bất kỳ lượt gọi mạng nào tới hệ thống xác thực.

Về **bảo mật chuỗi cung ứng phần mềm** (nhóm A03 trong danh sách OWASP Top 10:2025), mô hình phòng vệ hiện đại gồm bốn lớp:
1. Cố định phiên bản của mọi thư viện trực tiếp lẫn gián tiếp kèm mã băm toàn vẹn SHA-256 (theo định dạng tệp khóa chuẩn PEP 751 đối với Python và tệp kiểm định siêu dữ liệu đối với hệ thống xây dựng Gradle của Android).
2. Giới hạn phạm vi phân giải của các kho thư viện bên thứ ba để mỗi kho chỉ được cung cấp đúng thư viện được chỉ định, ngăn chặn tấn công giả mạo tên gói (*dependency confusion*).
3. Xuất danh mục thành phần phần mềm **SBOM** (*Software Bill of Materials*) theo chuẩn CycloneDX nhằm kiểm kê đầy đủ các thư viện phụ thuộc để phục vụ rà soát lỗ hổng.
4. Xác minh nguồn gốc đóng gói bằng chữ ký số theo chuẩn **PEP 740 / Sigstore** (đối chiếu với nhật ký minh bạch công khai Rekor), đảm bảo tệp thư viện được biên dịch từ đúng quy trình tự động của tác giả gốc thay vì bị tráo đổi khi tài khoản phân phối bị xâm nhập.

Về **mật mã hậu lượng tử (Post-Quantum Cryptography – PQC)**, trước nguy cơ máy tính lượng tử trong tương lai có thể phá vỡ các thuật toán khóa công khai hiện nay, Viện Tiêu chuẩn và Công nghệ Quốc gia Hoa Kỳ (NIST) đã ban hành chuẩn đóng gói khóa **ML-KEM (FIPS 203)** và chuẩn chữ ký số **ML-DSA (FIPS 204)**. Trong giai đoạn chuyển tiếp, mô hình lai (*hybrid*) kết hợp song song một thuật toán cổ điển và một thuật toán hậu lượng tử — cụ thể là nhóm trao đổi khóa lai `X25519MLKEM768` trong TLS 1.3 (hỗ trợ từ OpenSSL 3.5) và sơ đồ ký gói ứng dụng lai APK v3.2 (`EC P-256 + ML-DSA-65`) — đảm bảo dữ liệu vẫn an toàn chừng nào ít nhất một trong hai cơ chế chưa bị phá vỡ, đồng thời vẫn tương thích ngược với các thiết bị cũ.

Để đánh giá một cách hệ thống mọi lớp bảo vệ trên ứng dụng di động thay vì kiểm tra rời rạc, ngành an toàn thông tin sử dụng khung chuẩn **OWASP Mobile Application Security Verification Standard (MASVS v2)**, phân tách các yêu cầu bảo mật cốt lõi thành tám nhóm độc lập: lưu trữ dữ liệu (`STORAGE`), mật mã (`CRYPTO`), xác thực (`AUTH`), giao tiếp mạng (`NETWORK`), tương tác nền tảng (`PLATFORM`), chất lượng mã nguồn (`CODE`), chống phân tích/giả mạo (`RESILIENCE`) và quyền riêng tư (`PRIVACY`).

## 1.5 Mô hình hoạt động tổng thể của ứng dụng

### 1.5.1 Quy trình gợi ý sân bằng AI, lưu đệm thời tiết và quản lý vòng đời dữ liệu

Khi người dùng mở ứng dụng, màn hình Trang chủ khởi tạo một bộ quản lý dữ liệu sân độc lập để đăng ký lắng nghe danh sách các sân đã được kiểm duyệt và đang mở cửa theo thời gian thực từ Cloud Firestore. Khi người dùng chuyển sang mục Gợi ý AI, màn hình này cũng tạo bộ quản lý dữ liệu sân và bộ quản lý dữ liệu thời tiết riêng biệt theo đúng vòng đời của mình, đảm bảo việc đóng hoặc xoay màn hình Gợi ý AI không làm ngắt kết nối cập nhật thời gian thực của Trang chủ.

Trước khi gửi yêu cầu ra bên ngoài, bộ quản lý thời tiết kiểm tra bộ nhớ đệm dùng chung toàn tiến trình theo khóa vị trí hiện tại (tọa độ GPS hoặc thành phố mặc định) trong thời hạn 10 phút tính theo đồng hồ đơn điệu. Nếu dữ liệu đệm vẫn khớp vị trí và còn hạn, ứng dụng sử dụng ngay mà không gọi tới dịch vụ thời tiết OpenWeather; ngược lại, yêu cầu mạng cũ đang dở dang sẽ bị hủy và tăng số thứ tự yêu cầu để loại bỏ hoàn toàn các phản hồi trả về muộn. Khi đã có đủ danh sách sân, thông tin thời tiết và lịch sử đặt sân của người dùng, ứng dụng chuyển bước chấm điểm và chọn 10 sân phù hợp nhất sang luồng xử lý nền để không làm đứng giao diện, đồng thời lưu tạm kết quả gợi ý trong 30 giây nhằm tránh tính toán lặp lại khi người dùng quay lại màn hình trong thời gian ngắn.

### 1.5.2 Quy trình tìm sân trống và xử lý thanh toán PayOS bất đồng bộ

Tại màn hình tìm sân trống theo ngày và khung giờ, ứng dụng truy vấn Cloud Firestore theo từng trang dữ liệu nối tiếp nhau, chỉ lấy các sân đang ở trạng thái sẵn sàng và đã được quản trị viên phê duyệt. Đối với các sân áp dụng bộ khung giờ hoạt động mặc định, ứng dụng kiểm tra trực tiếp trong bộ nhớ điện thoại thay vì gửi thêm một lượt đọc bảng khung giờ riêng lên máy chủ đám mây, sau đó mới đối chiếu tình trạng lịch đã đặt của từng sân.

Khi khách hàng thực hiện thanh toán trực tuyến, ứng dụng Android gửi yêu cầu tạo phiên thanh toán kèm thẻ xác thực người dùng (Firebase ID Token) qua giao thức HTTPS tới máy chủ phụ trợ FastAPI. Tại máy chủ, yêu cầu đi qua bốn bước kiểm soát liên tiếp: (1) kiểm tra giới hạn tần suất theo địa chỉ IP trước khi xác thực; (2) xác minh tính hợp lệ và tình trạng chưa bị thu hồi của thẻ xác thực người dùng; (3) kiểm tra giới hạn tần suất theo mã định danh người dùng; và (4) đẩy giao dịch khởi tạo phiên trên Firestore sang nhóm luồng xử lý nền, gọi cổng thanh toán PayOS bằng đối tượng kết nối HTTP dùng chung để lấy mã QR/đường dẫn thanh toán rồi lưu lại trạng thái phiên. Khi khách hàng hoàn tất chuyển khoản, cổng PayOS gửi thông báo kết quả (webhook) có đính kèm chữ ký điện tử HMAC-SHA256 về máy chủ; chỉ sau khi xác minh chữ ký hợp lệ, máy chủ mới cập nhật trạng thái đã thanh toán cho đơn đặt sân trong một giao dịch nguyên tử trên cơ sở dữ liệu.

### 1.5.3 Quy trình bảo vệ đa tầng cho người dùng, dữ liệu và chuỗi cung ứng

Hệ thống triển khai cơ chế bảo vệ theo chiều sâu trên năm tầng:
- **Tầng thiết bị và đường truyền mạng:** Chặn hoàn toàn kết nối HTTP không mã hóa ở bản phát hành, yêu cầu kiểm tra minh bạch chứng chỉ số (Certificate Transparency) để chống chứng chỉ giả mạo, bật chế độ mã hóa tên miền (ECH) cho các phiên bản Android mới hỗ trợ, tắt tính năng tự động sao lưu dữ liệu ứng dụng ra ngoài, chỉ cho phép ghi nhật ký nội dung mạng ở bản phát triển và áp dụng thu gọn, làm rối mã nguồn bằng R8 khi đóng gói.
- **Tầng xác thực và API máy chủ:** Bắt buộc kiểm tra trạng thái thu hồi thẻ xác thực ở mọi yêu cầu nhạy cảm, áp dụng giới hạn tần suất hai tầng bằng thuật toán Token Bucket, lưu giữ toàn bộ khóa bí mật thanh toán ở phía máy chủ và chỉ chấp nhận cập nhật trạng thái thanh toán từ thông báo webhook đã xác minh chữ ký.
- **Tầng cơ sở dữ liệu và lưu trữ đám mây:** Áp dụng quy tắc bảo mật trực tiếp tại máy chủ Firestore và Cloud Storage để phân quyền đọc/ghi chặt chẽ theo từng vai trò (khách hàng, chủ sân, quản trị viên), chặn hoàn toàn quyền truy cập trực tiếp từ thiết bị vào bảng lưu phiên thanh toán, ngăn người dùng tự chỉnh sửa vai trò tài khoản và kiểm tra tính hợp lệ của giá tiền cũng như khung giờ ngay khi tạo đơn đặt sân.
- **Tầng mã hóa vận chuyển hậu lượng tử:** Hỗ trợ thương lượng trao đổi khóa lai hậu lượng tử trên TLS 1.3 giữa ứng dụng với máy chủ phụ trợ chạy Python 3.14 / OpenSSL 3.5+, cũng như trên các kết nối từ máy chủ tới hạ tầng đám mây Google và cổng thanh toán PayOS.
- **Tầng chuỗi cung ứng xây dựng phần mềm:** Khóa cố định phiên bản kèm mã băm SHA-256 cho toàn bộ thư viện phụ thuộc của cả Python và Android Gradle, giới hạn phạm vi kho thư viện ngoài, xác minh nguồn gốc đóng gói bằng chữ ký số Sigstore và duy trì danh mục thành phần phần mềm SBOM.

## 1.6 Tổng kết chương 1

Chương 1 đã hệ thống hóa các vấn đề hiệu năng và bảo mật đặc thù của ứng dụng di động đặt sân bóng đá trên nền tảng Android – Firebase – FastAPI, đồng thời trình bày cơ sở lý thuyết cho các kỹ thuật tối ưu hiện đại gồm: thuật toán chọn Top-K bằng min-heap kết hợp tính toán trì hoãn, xử lý bất đồng bộ với nhóm luồng nền và chế độ đa luồng không GIL trên Python, tối ưu truy vấn Firestore cùng quản lý vòng đời bộ nhớ đệm/luồng lắng nghe, thu gọn gói bằng R8, giới hạn tần suất Token Bucket, bảo mật chuỗi cung ứng theo chuẩn OWASP A03:2025 và mật mã hậu lượng tử. Đây là nền tảng trực tiếp để trình bày chi tiết các giải pháp cài đặt trong Chương 2.

---

# CHƯƠNG 2: CÁC GIẢI PHÁP TỐI ƯU HIỆU NĂNG VÀ BẢO MẬT TRONG FOOTBALL BOOKING

## 2.1 Tối ưu hiệu năng trên ứng dụng Android và Cloud Firestore

### 2.1.1 Thuật toán gợi ý sân Top-K bằng Min-Heap

Trong ứng dụng Android, bộ chấm điểm gợi ý sân đánh giá từng sân theo công thức trọng số gồm bốn tiêu chí: khoảng cách từ người dùng đến sân (30%), điều kiện thời tiết (25%), điểm đánh giá trung bình (25%) và lịch sử đặt sân của khách hàng (20%). Ở phiên bản ban đầu, thuật toán chấm điểm cho toàn bộ $n$ sân, kiểm tra tiện ích mái che lặp lại hai lần trên mỗi sân, tạo sẵn câu giải thích gợi ý bằng tiếng Việt cho tất cả các sân rồi sắp xếp toàn bộ danh sách với độ phức tạp $O(n \log n)$ — trong khi màn hình gợi ý chỉ hiển thị tối đa 10 sân đứng đầu. Với quy mô 200 sân, khoảng 95% chuỗi giải thích được cấp phát bộ nhớ rồi lập tức bị loại bỏ.

Để khắc phục, nhóm em cải tiến lại luồng chọn Top-K trong tệp `AiScoringEngine.java` theo bốn hướng:
- **Dùng hàng đợi ưu tiên cực tiểu (min-heap) kích thước $K$:** Trong lúc duyệt danh sách, ứng dụng chỉ giữ lại thông tin số gọn nhẹ của tối đa $K$ ứng viên tốt nhất. Ứng viên có điểm thấp nhất trong nhóm này luôn nằm ở đỉnh hàng đợi; nếu hai sân bằng điểm, sân xuất hiện trước trong danh sách đầu vào được ưu tiên giữ lại để đảm bảo thứ tự kết quả khớp hoàn toàn với cách sắp xếp ổn định trước đây.
- **Tính toán trì hoãn:** Việc ghép và định dạng câu giải thích tiếng Việt chỉ thực hiện ở bước cuối cho đúng $K$ sân sẽ hiển thị lên giao diện.
- **Loại bỏ kiểm tra lặp thừa:** Thông tin sân có mái che hay không chỉ kiểm tra một lần duy nhất cho mỗi sân rồi dùng lại ở cả bước cộng điểm thời tiết lẫn bước tạo câu giải thích.
- **Tính khoảng cách bằng công thức Haversine thuần Java:** Thay thế hàm đo khoảng cách phụ thuộc hệ điều hành Android bằng công thức hình học cầu thuần Java (với bán kính trung bình Trái Đất 6.371,0088 km), cho phép kiểm thử và đo hiệu năng độc lập trên máy ảo Java (JVM).

Đoạn mã tiêu biểu minh họa bước lọc Top-K bằng min-heap và tạo câu giải thích trì hoãn trong `AiScoringEngine.java`:

```java
// Min-heap kích thước K: ứng viên thấp điểm nhất trong Top-K luôn nằm ở đỉnh
PriorityQueue<Candidate> heap =
        new PriorityQueue<>(capacity + 1, BEST_FIRST.reversed());

for (int i = 0; i < pitches.size(); i++) {
    Pitch pitch = pitches.get(i);
    if (Constants.PITCH_MAINTENANCE.equals(pitch.getStatus())) continue;

    // ... Chấm điểm theo 4 tiêu chí -> totalScore ...

    // Đã đủ K sân và sân mới không cao điểm hơn đỉnh heap -> loại ngay trong O(1)
    if (heap.size() >= capacity) {
        if (totalScore <= heap.peek().total) continue;
        heap.poll();
    }
    heap.add(new Candidate(i, pitch, totalScore, distScore, adjWeatherScore,
            ratingScore, histScore, distKm, bookCount, cover));
}

// Chỉ sắp xếp và tạo câu giải thích cho đúng K sân được chọn
List<Candidate> top = new ArrayList<>(heap);
top.sort(BEST_FIRST);
for (Candidate c : top) {
    String recommendation = buildRecommendation(
            c.pitch, c.distKm, c.weather, c.rating, weather, c.bookCount, c.cover);
    results.add(new ScoredPitch(c.pitch, c.total, c.dist, c.weather,
            c.rating, c.history, c.distKm, recommendation));
}
```

Nhờ loại sớm các sân không đủ điều kiện ngay ở bước so sánh $O(1)$ và chỉ sinh chuỗi giải thích cho $K$ kết quả cuối cùng, thuật toán giảm mạnh cả thời gian tính toán lẫn lượng bộ nhớ tạm phải thu gom rác.

### 2.1.2 Tối ưu bộ nhớ đệm thời tiết

Ở phiên bản gốc (`81897b1`), nhánh lấy thời tiết mặc định tại Hà Nội khi không có GPS trong `WeatherRepository.java` hoàn toàn không có bộ nhớ đệm nên mỗi lần mở màn hình gợi ý đều gọi mạng tới dịch vụ OpenWeather; nhánh có GPS tuy có lưu đệm nhưng lại không kiểm tra vị trí có thay đổi hay không, nên khi người dùng di chuyển sang nơi khác trong vòng 10 phút vẫn nhận thời tiết của địa điểm cũ; ngoài ra, phản hồi từ yêu cầu mạng cũ trả về muộn có thể ghi đè lên kết quả mới. Ở đợt sửa đầu tiên, việc tách bộ quản lý thời tiết theo từng màn hình đã sửa được lỗi sai vị trí và phản hồi trễ, nhưng lại gây ra **hồi quy hiệu năng**: mỗi khi thành phần giữ trạng thái màn hình bị khởi tạo lại (do hệ điều hành thu hồi bộ nhớ hoặc người dùng đăng nhập lại), bộ nhớ đệm bị mất trắng.

Giải pháp hoàn thiện tách rõ hai phạm vi lưu trữ:
- **Bộ nhớ đệm dùng chung cho toàn tiến trình ứng dụng:** Dữ liệu thời tiết đã tải, khóa định danh vị trí tương ứng (theo tọa độ GPS hoặc tên thành phố) và mốc thời gian tải gần nhất (đo bằng đồng hồ đơn điệu của hệ thống, thời hạn 10 phút) được dùng chung giữa các lần khởi tạo màn hình.
- **Vòng đời yêu cầu mạng riêng cho từng màn hình:** Mỗi màn hình sở hữu một bộ quản lý độc lập để chủ động hủy yêu cầu mạng đang chạy khi đóng màn hình, đồng thời tăng một biến đếm thứ tự yêu cầu (số thế hệ) nhằm bỏ qua mọi phản hồi trả về muộn.

Đoạn mã tiêu biểu minh họa cơ chế kiểm tra bộ nhớ đệm mức tiến trình kết hợp chặn phản hồi trễ trong `WeatherRepository.java`:

```java
// Bộ nhớ đệm dùng chung toàn tiến trình (không mất khi màn hình tạo lại)
private static WeatherData cachedWeather;
private static String cachedKey;
private static long lastFetchTime;
private static final long CACHE_DURATION_MS = 10 * 60 * 1000;

// Kiểm tra khớp vị trí và còn hạn 10 phút theo đồng hồ đơn điệu
cancelPending(); // Hủy yêu cầu cũ và tăng biến đếm thế hệ (generation)
final long requestGeneration = generation;
if (cachedWeather != null && key.equals(cachedKey)
        && SystemClock.elapsedRealtime() - lastFetchTime < CACHE_DURATION_MS) {
    result.setValue(Resource.success(cachedWeather));
    return;
}

// Khi mạng trả về: bỏ qua nếu đã có yêu cầu mới hơn hoặc màn hình đã đóng
if (requestGeneration != generation) return;
cachedWeather = body;
cachedKey = key;
lastFetchTime = SystemClock.elapsedRealtime();
```

Bên cạnh bộ nhớ đệm thời tiết 10 phút, màn hình gợi ý AI còn lưu tạm danh sách kết quả xếp hạng trong 30 giây theo vị trí để tránh chấm điểm lại hoặc gọi mạng khi người dùng quay lại màn hình trong thời gian ngắn.

### 2.1.3 Quản lý vòng đời bộ lắng nghe dữ liệu Firestore

Ở phiên bản gốc, toàn bộ ứng dụng dùng chung duy nhất một đối tượng quản lý danh sách sân (`PitchRepository.java`) chỉ có một kết nối lắng nghe thời gian thực, dù cả màn hình Trang chủ lẫn màn hình Gợi ý AI đều cùng sử dụng. Hệ quả là khi người dùng chuyển sang mục Gợi ý AI, kết nối cập nhật thời gian thực của Trang chủ bị gỡ mất; khi màn hình AI bị đóng, kết nối dùng chung cũng bị xóa sạch khiến Trang chủ ngừng cập nhật cho đến hết phiên, trong khi các phản hồi cũ còn tồn đọng trong hàng đợi vẫn ghi đè lên giao diện.

Nhóm em khắc phục bằng cách cấp phát riêng bộ quản lý dữ liệu sân theo vòng đời của từng màn hình, kèm một biến đếm thế hệ tăng lên mỗi khi gỡ kết nối để chặn mọi phản hồi đến sau thời điểm hủy:

```java
detachPitchListListener(); // Gỡ listener cũ và tăng biến đếm listGeneration
final long generation = listGeneration;

pitchListListener = mDb.collection(Constants.COL_PITCHES)
        .whereEqualTo("status", Constants.PITCH_AVAILABLE)
        .whereEqualTo("moderationStatus", Constants.PITCH_MODERATION_APPROVED)
        .limit(MAX_DISCOVERABLE_PITCHES)
        .addSnapshotListener((snapshots, error) -> {
            if (generation != listGeneration) return; // Chặn phản hồi cũ sau khi đã gỡ
            // Lọc từ khóa tìm kiếm và sắp xếp theo điểm đánh giá ở phía thiết bị
        });
```

Khi màn hình Gợi ý AI bị hủy, hàm dọn dẹp vòng đời chỉ hủy yêu cầu thời tiết và gỡ đúng listener thuộc sở hữu của màn hình đó, hoàn toàn không ảnh hưởng tới luồng cập nhật thời gian thực của Trang chủ.

### 2.1.4 Tối ưu truy vấn dữ liệu trên Cloud Firestore

So với phiên bản trước đợt tối ưu (`4e611ce`), nhóm em thực hiện ba điều chỉnh chính trên luồng tải danh sách sân và luồng tìm sân trống:
- **Đẩy điều kiện lọc lên máy chủ đám mây:** Chỉ yêu cầu máy chủ Firestore trả về các sân đang hoạt động và đã được quản trị viên phê duyệt, thay vì tải toàn bộ bảng sân (gồm cả sân bảo trì, đã đóng, chờ duyệt hoặc bị từ chối) về điện thoại rồi mới lọc. Nhóm bỏ sắp xếp theo điểm đánh giá ở phía máy chủ và chuyển sang sắp xếp trên thiết bị để không làm ẩn nhầm các sân cũ chưa có điểm đánh giá, đồng thời giảm số chỉ mục phức hợp phải duy trì.
- **Giảm mẫu truy vấn N+1 khi tìm sân trống:** Trước đây, với mỗi sân tìm được, ứng dụng đều gửi thêm hai lượt đọc riêng lẻ lên máy chủ để kiểm tra bảng khung giờ riêng và bảng lịch đã đặt (tốn phí ngay cả khi bảng khung giờ riêng trống). Ở bản mới, các sân áp dụng bộ khung giờ mặc định được kiểm tra trực tiếp trong bộ nhớ điện thoại, bỏ hoàn toàn lượt đọc bảng khung giờ thừa.
- **Chuyển sang phân trang theo con trỏ:** Ở màn hình tìm sân trống, giới hạn lấy cố định 200 sân được thay bằng cơ chế đọc nối tiếp từng trang từ mốc phần tử cuối trang trước (mỗi trang 200 sân, tối đa 10 trang), giúp vừa kiểm soát lượng dữ liệu tải về vừa không bỏ sót sân hợp lệ khi hệ thống có hơn 200 sân.

### 2.1.5 Thu gọn gói tài nguyên R8

Trên cấu hình bản phát hành (`app/build.gradle.kts`) với Android Gradle Plugin 9.2.1, nhóm em kích hoạt đồng thời chế độ tối ưu mã nguồn (`isMinifyEnabled = true`) và chế độ loại bỏ tài nguyên không tham chiếu của trình tối ưu **R8** (*Optimized Resource Shrinking*, bật qua `isShrinkResources = true`). Cơ chế này hợp nhất bước phân tích mã thực thi và tài nguyên giao diện vào cùng một quy trình biên dịch, giúp cắt giảm đáng kể số tệp hình ảnh/bố cục thừa từ các thư viện bên ngoài, dung lượng bảng chỉ mục tài nguyên (`resources.arsc`) và tệp mã thực thi (`classes.dex`) trong gói APK phát hành.

### 2.1.6 Tối ưu kết nối TCP/TLS phía Android bằng OkHttp Connection Pooling

Khi ứng dụng Android giao tiếp nhiều lần với dịch vụ thời tiết và máy chủ thanh toán, mỗi lần thiết lập lại kết nối mạng mới đều phải tốn chi phí bắt tay TCP và bắt tay TLS. Thư viện mạng OkHttp hỗ trợ sẵn cơ chế hồ kết nối (`ConnectionPool`) và giữ kết nối sống (HTTP Keep-Alive), nhưng chỉ phát huy đầy đủ khi các dịch vụ mạng cùng kế thừa từ một thực thể nền thay vì tạo nhiều `OkHttpClient` độc lập.

Khi rà soát lớp `RetrofitClient.java`, nhóm em phát hiện dù thiết kế dự kiến dùng chung một kết nối, mã nguồn thực tế lại khởi tạo **hai `OkHttpClient` hoàn toàn riêng biệt** (một client cho API thời tiết, đánh giá, quản trị người dùng và một client riêng cho API thanh toán) — làm nhân đôi số hồ kết nối và bộ điều phối luồng nền (`Dispatcher`). Nhóm em tái cấu trúc bằng cách tạo duy nhất một client nền có `ConnectionPool` tường minh (giữ tối đa 5 kết nối nhàn rỗi trong 5 phút), sau đó dùng phương thức `newBuilder()` để phái sinh cấu hình dùng chung cho cả **4 dịch vụ API** (`WeatherApiService`, `PaymentApi`, `ReviewApi`, `AdminUserApi`). Cách làm này vừa **chia sẻ đúng một `ConnectionPool` và một `Dispatcher`** toàn ứng dụng, vừa giữ trọn chính sách bảo mật riêng cho luồng thanh toán (tắt tự động chuyển hướng `followRedirects(false)` để chống lộ thẻ xác thực và không gắn bộ ghi log mạng).

Đoạn mã tiêu biểu trong `app/src/main/java/com/example/footballbooking/data/remote/RetrofitClient.java`:

```java
// Client nền duy nhất: giữ chung 1 ConnectionPool và 1 Dispatcher toàn ứng dụng
OkHttpClient sharedBaseClient = new OkHttpClient.Builder()
        .connectionPool(new ConnectionPool(5, 5L, TimeUnit.MINUTES))
        .connectTimeout(15, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build();

// Phái sinh qua newBuilder(): chia sẻ cùng ConnectionPool & Dispatcher, giữ chính sách riêng
weatherHttpClient = sharedBaseClient.newBuilder()
        .addInterceptor(loggingInterceptor) // Chỉ bật log BASIC ở bản debug
        .readTimeout(15, TimeUnit.SECONDS).writeTimeout(15, TimeUnit.SECONDS).build();

paymentHttpClient = sharedBaseClient.newBuilder()
        .readTimeout(20, TimeUnit.SECONDS).writeTimeout(20, TimeUnit.SECONDS)
        .followRedirects(false) // Chặn chuyển hướng tự động, không gắn logging interceptor
        .build();
```

### 2.1.7 Tối ưu luồng nền Android, DiffUtil, Baseline Profiles và tương thích trang nhớ 16 KB

Bên cạnh các tối ưu thuật toán và mạng, nhóm em rà soát trực tiếp cách ứng dụng Android sử dụng bộ lập lịch CPU, luồng vẽ giao diện (Main Thread / RenderThread), trình biên dịch ART và bộ nhớ ảo trang 16 KB của nhân Linux trên Android 15/16:

1. **Hạ độ ưu tiên luồng nền bằng `THREAD_PRIORITY_BACKGROUND` (và lý giải thiết kế 1 luồng cho AI):**  
   Trước đây, luồng nền chấm điểm gợi ý sân và luồng tra cứu địa chỉ bản đồ chạy ở mức ưu tiên mặc định (`nice = 0`), ngang hàng với luồng giao diện. Nhóm em tạo lớp `BackgroundThreadFactory.java` tự động đặt tên luồng và hạ mức ưu tiên xuống `Process.THREAD_PRIORITY_BACKGROUND` (tương ứng mức `nice = +10` trên bộ lập lịch nhân Linux), áp dụng cho cả bộ thực thi chấm điểm AI và tra cứu địa chỉ. Nhờ đó, khi người dùng đang cuộn danh sách, nhân hệ điều hành luôn ưu tiên CPU cho luồng vẽ giao diện. Về việc **không chia song song thuật toán AI ra nhiều nhân CPU trên Android**: sau khi tối ưu Top-K, việc chấm điểm 200 sân trên một luồng chỉ tốn 75,8 µs (≈ 0,076 ms) — nhỏ hơn rất nhiều so với chi phí chia tác vụ và đồng bộ nhiều luồng, nên chạy tuần tự trên 1 luồng nền ưu tiên thấp là lựa chọn tối ưu nhất.

2. **Loại bỏ hoàn toàn `notifyDataSetChanged()` bằng `ListAdapter` + `DiffUtil` và cập nhật cục bộ:**  
   Ở bản cũ, 5 danh sách (`PitchAdapter`, `AdminUserAdapter`, `BookingAdapter`, `OwnerBookingAdapter`, và `ServiceSelectAdapter` trong `BookingActivity`) vẫn gọi `notifyDataSetChanged()`, buộc luồng chính vẽ lại toàn bộ các dòng ngay cả khi chỉ đổi tọa độ GPS, trạng thái đánh giá/nút theo thời gian, hoặc cờ đang xử lý thao tác quản trị. Nhóm em nâng cấp `AdminUserAdapter` và `ServiceSelectAdapter` sang `ListAdapter` dùng `DiffUtil` (tính toán sai khác trên luồng nền), đồng thời thay toàn bộ các lời gọi `notifyDataSetChanged()` bằng cơ chế truyền payload cục bộ (`PAYLOAD_LOCATION` trong `PitchAdapter`, `PAYLOAD_PROGRESS` cho cả ba trạng thái duyệt/khóa/CRUD trong `AdminUserAdapter`, `PAYLOAD_TIME_OR_REVIEW` trong `BookingAdapter`, `PAYLOAD_CASH_STATE` trong `OwnerBookingAdapter`, và `PAYLOAD_SELECTION` trong `ServiceSelectAdapter`) — đưa số lời gọi `notifyDataSetChanged()` trên toàn bộ mã nguồn ứng dụng (`app/src/main/java`) về **0**.

3. **Biên dịch sẵn đường chạy nóng với Baseline Profiles và kiểm chứng trang nhớ 16 KB:**  
   Nhóm em bổ sung thư viện `androidx.profileinstaller:1.4.1` cùng tệp quy tắc `app/src/main/baseline-prof.txt` bao phủ các đường chạy nóng lúc khởi động và hiển thị danh sách (màn hình chào, đăng nhập, Trang chủ, Gợi ý AI, bộ chấm điểm, kho dữ liệu và adapter), giúp trình biên dịch ART biên dịch trước sang mã máy (AOT) thay vì phải biên dịch JIT lúc người dùng mới mở ứng dụng. Đồng thời, gói APK phát hành được kiểm chứng căn chỉnh 16 KB bằng công cụ `zipalign -c -P 16` để đáp ứng yêu cầu quản lý bộ nhớ ảo trang 16 KB trên Android 15/16.

Đoạn mã tiêu biểu của lớp tạo luồng nền ưu tiên thấp trong `BackgroundThreadFactory.java`:

```java
// Tạo luồng nền có tên rõ ràng và hạ ưu tiên Linux nice +10 để nhường CPU cho UI Thread
@Override
public Thread newThread(Runnable r) {
    Thread thread = new Thread(() -> {
        Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND);
        r.run();
    }, prefix + "-" + counter.getAndIncrement());
    thread.setDaemon(true);
    return thread;
}
```

## 2.2 Tối ưu hiệu năng đồng thời trên Backend FastAPI

### 2.2.1 Tách I/O đồng bộ khỏi Event Loop và tái sử dụng PayOS Client

Ở phía máy chủ phụ trợ thanh toán (`backend/services/payos_service.py` và `backend/main.py`), phân tích trước tối ưu chỉ ra hai điểm nghẽn nghiêm trọng:
1. Các luồng xử lý tạo phiên thanh toán và tiếp nhận thông báo từ PayOS tuy được viết dưới dạng bất đồng bộ nhưng lại gọi trực tiếp thư viện truy cập Firestore đồng bộ. Trong suốt thời gian chờ cơ sở dữ liệu phản hồi, toàn bộ vòng lặp sự kiện (event loop) của máy chủ FastAPI bị đóng băng, buộc mọi yêu cầu khác — kể cả điểm kiểm tra sức khỏe `/health` và các thông báo thanh toán đến cùng lúc — phải xếp hàng chờ tuần tự.
2. Ở mỗi yêu cầu thanh toán, máy chủ lại khởi tạo một đối tượng kết nối HTTP mới tới PayOS và không bao giờ đóng, gây rò rỉ tài nguyên kết nối (socket) đồng thời đánh mất cơ chế tái sử dụng kết nối (HTTP keep-alive), khiến lần gọi nào cũng phải bắt tay TCP/TLS lại từ đầu.

Nhóm em xử lý đồng thời cả hai vấn đề bằng cách đẩy toàn bộ thao tác đọc/ghi Firestore đồng bộ sang nhóm luồng xử lý nền, đồng thời lưu và tái sử dụng đúng một đối tượng kết nối PayOS cho mỗi vòng lặp sự kiện thông qua từ điển tham chiếu yếu (tự giải phóng bộ nhớ khi vòng lặp kết thúc) và đóng sạch kết nối khi máy chủ dừng hoạt động.

Đoạn mã tiêu biểu minh họa hai cơ chế trên trong `payos_service.py` và `main.py`:

```python
# 1) Dùng chung một kết nối PayOS cho mỗi event loop (tránh rò rỉ socket, giữ HTTP keep-alive)
_payos_clients = weakref.WeakKeyDictionary()

def get_payos_client(config: Settings) -> AsyncPayOS:
    clients = _payos_clients.setdefault(asyncio.get_running_loop(), {})
    key = (config.client_id, config.api_key, config.checksum_key)
    if key not in clients:
        clients[key] = AsyncPayOS(
            client_id=config.client_id, api_key=config.api_key, checksum_key=config.checksum_key
        )
    return clients[key]

# 2) Đẩy thao tác Firestore đồng bộ sang threadpool để giải phóng event loop
session, booking, is_new = await run_in_threadpool(_reserve_session, uid, booking_id)
if not is_new:
    return _session_result(session, booking, include_url=True)  # Tái dùng phiên còn hiệu lực
response = await get_payos_client(config).payment_requests.create(request)
await run_in_threadpool(_update_session, session["paymentRef"], update)

# 3) Đóng toàn bộ kết nối HTTP dùng chung khi máy chủ tắt (trong main.py)
@asynccontextmanager
async def lifespan(_app: FastAPI):
    yield
    await close_payos_clients()
```

Ngoài ra, nếu đơn đặt sân đã có sẵn một phiên thanh toán còn hiệu lực, máy chủ trả lại ngay thông tin phiên cũ mà không tạo lặp yêu cầu sang cổng PayOS.

### 2.2.2 Khai thác đa nhân với Python 3.14 Free-Threading và mô hình đa worker kết hợp Redis

Sau khi chuyển các thao tác đồng bộ sang nhóm luồng nền, phần chờ mạng cơ sở dữ liệu vốn tự nhả khóa toàn cục GIL nên mở rộng tốt theo số luồng. Tuy nhiên, bước xác minh chữ ký thông báo thanh toán từ PayOS (gồm phân tích JSON, kiểm tra cấu trúc dữ liệu, sắp xếp các trường và tính chữ ký HMAC-SHA256) lại là tác vụ nặng CPU. Trên các phiên bản Python truyền thống bật khóa GIL (3.13 và 3.14 mặc định), nhiều luồng xử lý cùng lúc vẫn bị tuần tự hóa. Nhóm em giải quyết bài toán đa nhân theo hai hướng bổ trợ nhau:

1. **Đánh giá Python 3.14 Free-Threading (tắt GIL theo PEP 703):** Xây dựng phép đo trực tiếp trên mã xác minh thật của thư viện PayOS ở cả kịch bản thuần CPU và hỗn hợp I/O (kết quả ở mục 3.3.2). Do thư viện `grpcio` của Firebase Admin SDK chưa hỗ trợ đầy đủ chế độ không GIL, phương án này đóng vai trò định lượng tiềm năng tăng tốc khi hệ sinh thái hoàn thiện.
2. **Giải pháp đa nhân thực tế cho môi trường sản xuất (`backend/services/runtime_tuning.py` và `backend/main.py`):**
   - **Tinh chỉnh giới hạn nhóm luồng nền (`anyio` threadpool limiter):** Khi máy chủ khởi động trong `lifespan`, hệ thống chủ động thiết lập số luồng nền theo công thức `min(32, max(8, 2 × số_CPU))` (hoặc nhận giá trị tường minh từ biến môi trường `BACKEND_THREADPOOL_TOKENS`) thay vì để mặc định cố định 40 luồng, giúp tránh bùng nổ chuyển ngữ cảnh khi chạy nhiều tiến trình trên cùng máy chủ.
   - **Chạy nhiều tiến trình worker kết hợp giới hạn tần suất phân tán trên Redis:** Để khai thác trọn vẹn nhiều nhân CPU ngay trên Python 3.13, máy chủ chạy ở chế độ đa tiến trình (`uvicorn main:app --workers N --proxy-headers`). Vì bộ đếm Token Bucket trong RAM bị tách rời giữa các tiến trình (với $N$ worker, giới hạn burst sẽ bị nới lỏng thành $N \times B$), nhóm em bổ sung kịch bản Lua chạy nguyên tử trên Redis trong `runtime_tuning.py` và **nối trực tiếp vào toàn bộ 6 bộ giới hạn thực tế** trong `backend/services/rate_limit.py` (kích hoạt tự động qua `configure_redis_limiters(from_env=True)` trong `lifespan` của `backend/main.py` khi cấu hình `REDIS_URL`, và tự dự phòng về bộ nhớ RAM cục bộ khi không đặt `REDIS_URL`).

Đoạn mã tiêu biểu cấu hình nhóm luồng `anyio` và lớp điều phối Redis Token Bucket trong `backend/services/runtime_tuning.py`:

```python
# 1) Thiết lập giới hạn threadpool nền của FastAPI/AnyIO trong lifespan
def configure_anyio_threadpool(tokens: int | None = None) -> int:
    target = tokens if tokens is not None else recommended_threadpool_tokens()
    anyio.to_thread.current_default_thread_limiter().total_tokens = target
    return target

# 2) Thực thi Token Bucket nguyên tử bằng Lua trên Redis (dùng chung cho mọi worker)
retry_after_ms = int(self._redis.eval(
    REDIS_TOKEN_BUCKET_LUA, 1, f"{self.key_prefix}:{key}",
    str(self.rate), str(self.burst), f"{now:.6f}", str(self.ttl_seconds),
))
```

## 2.3 Các giải pháp bảo mật gắn với hiệu năng và bảo mật nâng cao

### 2.3.1 Giới hạn tần suất hai tầng bằng Token Bucket

Mỗi yêu cầu cần đăng nhập tới máy chủ FastAPI đều phải gọi mạng tới dịch vụ Firebase Authentication để xác minh tính hợp lệ và tình trạng thu hồi của thẻ đăng nhập trước khi đọc hoặc ghi Firestore. Nếu thiếu kiểm soát tần suất, kẻ tấn công có thể liên tục gửi thẻ giả làm cạn kiệt hạn mức xác thực hoặc dùng một tài khoản tạo hàng loạt phiên thanh toán rác.

Nhóm em tự xây dựng bộ giới hạn tần suất bằng Python thuần (`backend/services/rate_limit.py`) theo thuật toán xô thẻ bài (Token Bucket), có khóa đồng bộ bảo vệ truy cập đa luồng, có thể bật/tắt linh hoạt qua biến môi trường và giới hạn tối đa 50.000 khóa trong bộ nhớ (khi đạt trần, hệ thống tự xóa các xô đã nạp đầy thẻ trước để tránh cạn RAM). Hệ thống áp dụng **kiểm soát hai tầng độc lập**:
- **Tầng 1 – Giới hạn theo địa chỉ IP trước bước xác thực:** Chạy đầu tiên trước khi gọi sang Firebase Auth. Yêu cầu rác vượt ngưỡng bị từ chối ngay trong khoảng 1 µs với mã phản hồi `HTTP 429` (vượt quá tần suất) kèm tiêu đề `Retry-After` (thời gian đề nghị thử lại), không tiêu tốn bất kỳ lượt gọi mạng nào.
- **Tầng 2 – Giới hạn theo mã định danh người dùng (UID) sau khi xác thực:** Đặt ngưỡng chặt cho từng thao tác ghi tốn kém (tạo phiên thanh toán, gửi đánh giá, xác nhận thu tiền mặt, quản trị tài khoản) để ngăn một tài khoản hợp lệ lạm dụng hệ thống.

Đoạn mã tiêu biểu của bước tính nạp thẻ và kiểm tra giới hạn trong `rate_limit.py`:

```python
with self._lock:
    bucket = self._buckets.get(key)
    if bucket is None:
        if len(self._buckets) >= self.max_keys:
            self._evict_full(now)  # Dọn các xô đã hồi đầy để giới hạn RAM
        bucket = self._buckets[key] = _Bucket(self.burst, now)
    else:
        # Nạp thêm thẻ bài theo thời gian đã trôi qua, tối đa bằng dung lượng burst
        bucket.tokens = min(self.burst, bucket.tokens + (now - bucket.updated) * self.rate)
        bucket.updated = now
    if bucket.tokens >= 1.0:
        bucket.tokens -= 1.0
        return 0.0  # Cho phép đi tiếp
    return (1.0 - bucket.tokens) / self.rate  # Vượt ngưỡng: trả số giây cần chờ
```

Cấu hình chi tiết của sáu bộ giới hạn tần suất trong hệ thống được tổng hợp ở Bảng 2.1.

**Bảng 2.1.** Cấu hình các bộ giới hạn tần suất (Token Bucket) trên Backend FastAPI

| Bộ giới hạn | Khóa áp dụng | Tốc độ hồi (req/phút) | Dung lượng burst | Vị trí trong luồng xử lý |
|---|---|---:|---:|---|
| Chặn tràn xác thực (`AUTH_BY_IP`) | Địa chỉ IP nguồn | 120 | 60 | Trước bước xác minh thẻ đăng nhập |
| Tạo phiên thanh toán (`PAYMENT_SESSION_BY_UID`) | UID khách hàng | 10 | 5 | Sau xác thực, trước giao dịch tạo phiên |
| Gửi đánh giá sân (`REVIEW_BY_UID`) | UID khách hàng | 5 | 3 | Sau xác thực, trước khi ghi đánh giá |
| Xác nhận tiền mặt (`CASH_CONFIRM_BY_UID`) | UID chủ sân | 30 | 10 | Sau xác thực, trước xác nhận thu tiền |
| Quản trị tài khoản (`ADMIN_WRITE_BY_UID`) | UID quản trị viên | 30 | 10 | Sau xác thực, trước sửa trạng thái tài khoản |
| Nhận webhook PayOS (`WEBHOOK_BY_IP`) | Địa chỉ IP nguồn | 300 | 100 | Trước bước xác minh chữ ký webhook |

### 2.3.2 Kiểm soát truy cập và toàn vẹn nghiệp vụ trên Firebase

Nhóm em đồng bộ quy tắc phân quyền tại máy chủ cơ sở dữ liệu (`firestore.rules`) và kho lưu trữ ảnh (`storage.rules`) với các truy vấn của ứng dụng: khách hàng chỉ được đọc các sân đang hoạt động và đã được phê duyệt, trong khi chủ sân vẫn thấy sân của mình và quản trị viên thấy toàn bộ. Các sân cũ chưa có trường trạng thái kiểm duyệt được quy tắc mặc định coi là đã duyệt để không bị ẩn khi nâng cấp; quy tắc này áp dụng thống nhất cho cả lịch khung giờ và lịch đặt sân.

Trong quá trình thiết kế, nhóm em đã cân nhắc một **đánh đổi quan trọng giữa bảo mật và hiệu năng**: có thể loại bỏ hoàn toàn mẫu truy vấn N+1 khi kiểm tra lịch đặt bằng cách dùng truy vấn gộp theo ngày trên toàn bộ các bảng lịch trống của hệ thống. Tuy nhiên, quy tắc bảo mật Firestore cho truy vấn danh sách không cho phép kiểm tra trạng thái duyệt của từng sân riêng lẻ; muốn chạy truy vấn gộp, hệ thống buộc phải mở quyền đọc lịch đặt của mọi sân (kể cả sân chưa duyệt và mã đơn đặt của người khác). Nhóm em lựa chọn **ưu tiên bảo mật**, giữ quyền đọc chặt theo từng sân đã duyệt và chấp nhận 1 lượt đọc lịch trống cho mỗi sân đó.

Các bản sửa bảo mật nền tảng đã tích hợp đầy đủ trong dự án được tóm lược ở Bảng 2.2.

**Bảng 2.2.** Các bản sửa bảo mật nền tảng đã triển khai trong hệ thống

| Mã | Hạng mục bảo mật | Cơ chế thực hiện |
|---|---|---|
| C1 | Chống tự nâng quyền hồ sơ | Quy tắc Firestore chỉ cho người dùng tự sửa tên, số điện thoại, ảnh đại diện và mã thiết bị nhận thông báo; tuyệt đối không suy vai trò từ email |
| C2 | Toàn vẹn đơn đặt sân | Quy tắc kiểm tra giá tiền, khung giờ ở tương lai, dịch vụ kèm theo; ghi đơn đặt và khóa lịch trống trong cùng giao dịch nguyên tử |
| C3 | Xác minh thanh toán phía máy chủ | Toàn bộ khóa bí mật PayOS chỉ nằm ở máy chủ phụ trợ; số tiền lấy từ Firestore; chỉ thông báo webhook có chữ ký hợp lệ mới ghi nhận đã thanh toán; khóa hoàn toàn bảng phiên thanh toán đối với ứng dụng khách |
| H11 | Quy trình kiểm duyệt chủ sân | Bắt buộc quản trị viên duyệt vai trò chủ sân; tài khoản thiếu vai trò hoặc có vai trò không hợp lệ bị từ chối thay vì mặc định thành khách hàng |
| Bổ sung | Lưu trữ & cấu hình ứng dụng | Quy tắc lưu trữ chỉ cho tải ảnh dưới 5 MB và đúng chủ sân; phân quyền tin nhắn trò chuyện; tắt tự động sao lưu dữ liệu ứng dụng; bắt buộc kiểm tra thẻ đăng nhập chưa bị thu hồi |

### 2.3.3 Cấu hình bảo mật mạng Android 16

Đối với bản phát hành chính thức (`app/src/main/res/xml/network_security_config.xml` và `app/build.gradle.kts`), kịch bản xây dựng Android tự động kiểm tra bắt buộc mọi địa chỉ máy chủ phụ trợ và thanh toán đều phải dùng giao thức `https://`. Đồng thời, tệp cấu hình an toàn mạng thiết lập ba lớp bảo vệ đường truyền: cấm hoàn toàn lưu lượng HTTP không mã hóa, bật kiểm tra **Minh bạch chứng chỉ (Certificate Transparency)** để chặn chứng chỉ giả mạo/cấp nhầm trên Android 16+, và bật **Mã hóa tên miền (Encrypted Client Hello – ECH)** để ẩn tên miền đích khi chạy trên Android 17+ với máy chủ hỗ trợ. Riêng bản phát triển tách sang `app/src/debug/res/xml/network_security_config.xml`, vẫn đặt `cleartextTrafficPermitted="false"` ở `base-config` và chỉ mở ngoại lệ `<domain-config cleartextTrafficPermitted="true">` cho ba địa chỉ cục bộ `10.0.2.2`, `localhost` và `127.0.0.1`.

### 2.3.4 Bảo vệ chuỗi cung ứng phần mềm

Trước khi tối ưu, máy chủ Python chỉ khai báo 8 thư viện trực tiếp theo khoảng phiên bản mà không ghim phiên bản cụ thể hay mã băm toàn vẹn, chưa có danh mục thành phần phần mềm SBOM, và cấu hình kho tải của Android cho phép kho bên thứ ba JitPack phân giải không giới hạn mọi thư viện. Nhóm em triển khai phòng vệ bốn lớp theo chuẩn **OWASP Top 10:2025 – A03**:
- **Khóa phiên bản và mã băm phía máy chủ Python:** Tạo tệp khóa truyền thống (`requirements.lock`, cài đặt bắt buộc đối chiếu mã băm) và tệp khóa theo chuẩn mới **PEP 751** (`pylock.toml`), cố định toàn bộ 52 gói trực tiếp và gián tiếp kèm mã băm SHA-256 cho mọi tệp phân phối.
- **Xác minh nguồn gốc đóng gói PEP 740:** Xây dựng công cụ kiểm tra tự động tải chứng thực từ PyPI và xác minh chữ ký số **Sigstore** khớp đúng với mã băm SHA-256 đã khóa, bảo đảm gói do đúng quy trình xây dựng của tác giả gốc phát hành.
- **Kiểm định toàn vẹn và cô lập kho phía Android Gradle:** Kích hoạt tệp kiểm định phụ thuộc (`gradle/verification-metadata.xml`) lưu mã băm SHA-256 cho 553 thành phần (964 tệp, bao gồm cả `androidx.profileinstaller:profileinstaller:1.4.1`), đồng thời giới hạn kho JitPack trong cấu hình dự án chỉ được phép cung cấp duy nhất thư viện vẽ biểu đồ đang sử dụng (`MPAndroidChart`).
- **Danh mục thành phần phần mềm SBOM:** Xuất tệp kiểm kê thành phần theo chuẩn CycloneDX 1.6 (`backend.cdx.json`) và tự động hóa kiểm tra tình trạng chuỗi cung ứng.

### 2.3.5 Khảo sát chuyển dịch sang mật mã hậu lượng tử (PQC)

- **TLS 1.3 lai hậu lượng tử trên máy chủ:** Khi nâng cấp môi trường chạy máy chủ FastAPI từ Python 3.13 (đi kèm OpenSSL 3.0.16) lên Python 3.14 (đi kèm OpenSSL 3.5.9), máy chủ tự động ưu tiên thương lượng nhóm trao đổi khóa lai hậu lượng tử **`X25519MLKEM768`** (chuẩn NIST FIPS 203) mà không cần thay đổi mã nguồn ứng dụng.
- **Ký gói APK lai hậu lượng tử v3.2:** Nhóm em xây dựng quy trình và kịch bản tự động tạo đồng thời khóa cổ điển `EC P-256` và khóa hậu lượng tử `ML-DSA-65` (chuẩn NIST FIPS 204) bằng OpenSSL 3.5+, sẵn sàng ký gói ứng dụng theo sơ đồ APK Signature Scheme v3.2 khi triển khai trên Android 17+.

### 2.3.6 Thiết kế bảo mật tổng thể theo khung chuẩn OWASP MASVS v2

Để tránh việc xử lý các lỗ hổng một cách rời rạc và đảm bảo không bỏ sót bề mặt tấn công trên ứng dụng di động, nhóm em áp dụng khung tiêu chuẩn **OWASP Mobile Application Security Verification Standard (MASVS v2)** để đối chiếu toàn bộ thiết kế phòng vệ theo tám nhóm kiểm soát:
- **Lưu trữ (`MASVS-STORAGE`) & Quyền riêng tư (`MASVS-PRIVACY`):** Tắt sao lưu tự động ứng dụng, không lưu khóa bí mật vào mã nguồn hay tệp APK, tắt nhật ký HTTP ở bản phát hành (và tách hẳn khỏi luồng thanh toán), chỉ giữ tọa độ GPS trong bộ nhớ tạm và khai báo tối thiểu các quyền hệ thống cần thiết.
- **Mạng (`MASVS-NETWORK`) & Nền tảng (`MASVS-PLATFORM`):** Bắt buộc HTTPS kèm Certificate Transparency và ECH ở bản release, tắt chuyển hướng tự động cho luồng thanh toán, đồng thời đóng thuộc tính xuất khẩu (`android:exported="false"`) cho toàn bộ 8 màn hình (Activity) nội bộ và 1 dịch vụ nền (`MyFirebaseMessagingService`, tổng 9 thành phần); riêng màn hình nhận liên kết thanh toán (`PaymentActivity`) chỉ dùng để điều hướng giao diện, tuyệt đối không tin liên kết sâu để chốt trạng thái đã thanh toán.
- **Xác thực (`MASVS-AUTH`), Mật mã (`MASVS-CRYPTO`), Chất lượng mã (`MASVS-CODE`) & Chống giả mạo (`MASVS-RESILIENCE`):** Kiểm tra thẻ thu hồi ở máy chủ, giới hạn tần suất hai tầng, phân quyền Firestore/Storage chặt theo vai trò, xác minh chữ ký HMAC-SHA256 cho webhook PayOS, khóa toàn vẹn chuỗi cung ứng thư viện và thu gọn/làm rối mã nguồn bằng R8. Bảng đối chiếu chi tiết từng tiêu chí và các khoảng trống còn lại được đánh giá ở mục 3.5.7.

## 2.4 Tổng kết chương 2

Chương 2 đã trình bày thiết kế giải pháp và các đoạn mã minh họa cốt lõi cho những tối ưu trong Football Booking trên ba mảng: ứng dụng Android và Cloud Firestore (thuật toán Top-K min-heap, bộ nhớ đệm thời tiết, tách vòng đời listener, tối ưu truy vấn, thu gọn tài nguyên R8, chia sẻ OkHttp `ConnectionPool`, hạ ưu tiên luồng nền, `ListAdapter + DiffUtil`, Baseline Profiles và tương thích trang nhớ 16 KB), máy chủ phụ trợ FastAPI (giải phóng event loop, tái sử dụng PayOS client, tinh chỉnh threadpool `anyio`, đa worker kết hợp Redis và đánh giá Python 3.14 Free-Threading), cùng lớp Bảo mật đa tầng chuẩn 2025–2026 đối chiếu theo khung OWASP MASVS v2. Toàn bộ kết quả đo đạc đối chứng, kiểm thử hồi quy và phân tích đánh đổi được trình bày chi tiết ở Chương 3.

---

# CHƯƠNG 3: KẾT QUẢ THỰC NGHIỆM VÀ ĐÁNH GIÁ TỐI ƯU

## 3.1 Phân tích điểm nghẽn, môi trường và phương pháp thực nghiệm

### 3.1.1 Phân tích các điểm nghẽn hệ thống

Ứng dụng đặt sân bóng trước khi tối ưu đã vận hành đúng các chức năng nghiệp vụ cơ bản, nhưng chưa được kiểm tra dưới tải đồng thời và quy mô dữ liệu lớn. Bài toán thực nghiệm đặt ra là xác định các điểm tiêu tốn tài nguyên hoặc lỗ hổng bảo mật trên các luồng sử dụng chính (Bảng 3.1), triển khai tối ưu và chứng minh bằng số liệu đối chứng rằng giải pháp mang lại hiệu quả thực sự mà không làm sai lệch kết quả nghiệp vụ.

**Bảng 3.1.** Phân tích các điểm nghẽn hiệu năng và bảo mật trong hệ thống

| Hạng mục | Luồng nghiệp vụ | Điểm nghẽn trước tối ưu | Loại tài nguyên / rủi ro |
|---|---|---|---|
| Backend PayOS | Tạo phiên thanh toán, webhook | Lệnh Firestore đồng bộ trong hàm `async` chặn event loop; mỗi request tạo một HTTP client mới không đóng | Thời gian phản hồi, rò rỉ socket |
| Gợi ý AI | Màn hình Gợi ý sân | Sắp xếp toàn bộ danh sách và tạo câu giải thích cho mọi sân dù chỉ hiển thị 10 sân | CPU, bộ nhớ cấp phát (GC) |
| Truy vấn Firestore | Trang chủ, Tìm sân trống | Tải toàn bộ bảng sân rồi lọc ở client; mẫu N+1 đọc thêm khung giờ cho từng sân | Lượt đọc tính phí Firestore |
| Thời tiết | Màn hình Gợi ý AI | Không có cache khi không có GPS; cache không khóa theo vị trí; callback trễ ghi đè dữ liệu mới | Số lần gọi API ngoài, đúng đắn |
| Vòng đời Listener | Trang chủ và tab AI | Hai màn hình dùng chung một ô listener; callback sau khi gỡ vẫn ghi đè giao diện | Listener thời gian thực, đúng đắn |
| Bảo vệ API | Mọi API có xác thực | Không giới hạn tần suất; mỗi yêu cầu rác tốn một lượt gọi mạng tới Firebase Auth | Hạn mức (quota), khả dụng |
| Kiểm soát hiển thị | Danh sách sân | Khách hàng đọc được cả sân chờ duyệt hoặc bị từ chối | Bảo mật dữ liệu, lượt đọc thừa |
| Kết nối mạng Android | Giao tiếp HTTP (OkHttp) | Khởi tạo 2 `OkHttpClient` riêng lẻ cho thời tiết và thanh toán, nhân đôi hồ kết nối và luồng nền | Bắt tay TCP/TLS, luồng nền |
| Luồng nền, danh sách & ART | UI/RenderThread, RecyclerView, khởi động | Luồng nền chạy mức ưu tiên mặc định (`nice = 0`); 5 adapter gọi `notifyDataSetChanged()` vẽ lại toàn bộ danh sách; chưa có Baseline Profile và chưa kiểm chứng trang nhớ 16 KB | CPU lập lịch, giật khung hình, thời gian khởi động |

### 3.1.2 Môi trường và dữ liệu kiểm thử

Toàn bộ các phép đo đối chứng và kiểm thử tự động được thực hiện trên máy phát triển Windows (CPU 16 luồng logic). Môi trường thu thập số liệu được tổng hợp ở Bảng 3.2.

**Bảng 3.2.** Môi trường thu thập kết quả thực nghiệm

| Thành phần | Mô tả phiên bản và cấu hình |
|---|---|
| Mã nguồn đối chiếu | `FootballBookingAndroid` (Android Java/MVVM + Firebase + Backend FastAPI); mốc trước tối ưu: commit `81897b1` (vòng đời thời tiết/listener) và `4e611ce` (các hạng mục còn lại) |
| Môi trường Android & JVM | JVM 21.0.11 (JUnit 4, `ThreadMXBean` đo cấp phát bộ nhớ theo luồng); Android Gradle Plugin 9.2.1, R8 (`compileSdk = 36`, `minSdk = 24`) |
| Môi trường Firestore | Firebase Local Emulator Suite (cổng 8089), bộ kiểm thử quy tắc Node.js (`@firebase/rules-unit-testing`) |
| Môi trường Backend Python | Python 3.13.7 (OpenSSL 3.0.16, GIL bật), Python 3.14.10 (OpenSSL 3.5.9, GIL bật) và Python 3.14.10 free-threaded (GIL tắt) trên CPU 16 nhân |
| Công cụ kiểm chứng bảo mật & APK | `openssl s_client` 3.5.8, `pip --require-hashes`, `uv` (PEP 751), `pypi-attestations` (PEP 740 / Sigstore), `aapt2`, `apksigner`, `zipalign -c -P 16` (Android Build-Tools 37.0.0) |

Bộ dữ liệu kiểm thử được thiết kế cố định cho từng bài đo:
- **Thuật toán AI gợi ý Top-K:** 25 hạt giống ngẫu nhiên (seed 1–25) sinh dữ liệu sân có tọa độ, đánh giá, mái che, trạng thái bảo trì và lịch sử đặt sân ở năm quy mô ($n \in \{50, 200, 1.000, 5.000, 20.000\}$, $K = 10$).
- **Cloud Firestore:** Dữ liệu giả lập tất định ở ba quy mô 50, 150 và 300 sân với phân bố: 5% sân đóng, 5% sân bảo trì, 15% sân chưa duyệt hoặc bị từ chối, 10% sân có lịch khung giờ riêng và 1/3 số sân có lịch đã đặt trong ngày tìm kiếm.
- **Vòng đời bộ nhớ đệm & Listener:** Kịch bản mở màn AI 10 lần cách nhau 1 phút (trong hạn cache 10 phút), kịch bản di chuyển từ TP.HCM ra Hà Nội, và phiên sử dụng 6 bước liên tiếp.
- **Backend PayOS & Rate Limit:** 20 yêu cầu tạo phiên đồng thời (độ trễ I/O giả lập cố định: giao dịch Firestore 60 ms, cập nhật 20 ms, gọi PayOS 120 ms); 300 token rác từ 1 IP, 100 yêu cầu spam từ 1 tài khoản và 6 yêu cầu người dùng bình thường (giả lập xác minh token 80 ms, giao dịch Firestore 60 ms).
- **Free-Threading & Chuỗi cung ứng:** 4.000 webhook PayOS có chữ ký HMAC-SHA256 thật cho tải CPU-bound và 400 webhook kèm 20 ms chờ cho tải I/O-bound; toàn bộ 52 gói Python của Backend và 553 thành phần (964 tệp) của Android Gradle.

### 3.1.3 Phương pháp đo trước – sau và kiểm chứng đúng đắn

Mọi phép đo tuân thủ bốn nguyên tắc kiểm soát sai số:
1. **Cùng điều kiện:** Bản cũ và bản mới chạy trên cùng dữ liệu, cùng kịch bản và cùng máy tính; các độ trễ mạng bên ngoài được giả lập cố định khi cần để kết quả lặp lại chính xác.
2. **Đo trên mã nguồn thật:** Chỉ các phụ thuộc bên ngoài (Firebase, Retrofit, Android framework) được thay bằng lớp giả có bộ đếm; toàn bộ logic cần đo đều là mã nguồn thật lấy theo từng mốc commit Git.
3. **Thống kê bền vững:** Các phép đo vi chuẩn trên JVM đều chạy làm nóng trình biên dịch động (warm-up JIT) trước khi lấy giá trị trung vị của 31–101 lượt chạy nhằm loại bỏ nhiễu khởi động.
4. **Kiểm tra đúng đắn bắt buộc:** Mỗi phép đo đều đối chiếu kết quả giữa bản cũ và bản mới (thứ tự sân gợi ý, danh sách sân trống sau khi loại sân chưa duyệt); nếu có bất kỳ sai lệch nào, kịch bản lập tức dừng với lỗi. Riêng nhóm chuỗi cung ứng có thêm bước kiểm thử chống giả mạo (*tamper demo*) bằng cách sửa 1 ký tự mã băm SHA-256 trên từng lớp phòng vệ.

## 3.2 Kết quả tối ưu hiệu năng phía Android và Cloud Firestore

### 3.2.1 Thuật toán AI gợi ý Top-K: thời gian tính và bộ nhớ cấp phát

Màn hình gợi ý AI (`AiViewModel`) gọi hàm chọn Top-K với `K = 10` trên một luồng nền (executor). Bảng 3.3 trình bày trung vị thời gian xử lý và dung lượng bộ nhớ cấp phát đo bằng `ThreadMXBean` trên JVM 21.0.11 (`AiScoringBenchmarkTest`) qua 5 quy mô dữ liệu.

**Bảng 3.3.** Thời gian tính toán và lượng bộ nhớ cấp phát của thuật toán AI gợi ý (K = 10)

| Số sân ($n$) | Bản cũ (µs) | Bản mới (µs) | Mức tăng tốc | Cấp phát cũ (KB) | Cấp phát mới (KB) | Giảm bộ nhớ |
|---:|---:|---:|---:|---:|---:|---:|
| 50 | 178,8 | 53,8 | 3,3× | 65,2 | 19,2 | −70,6% |
| 200 | 444,2 | 75,8 | **5,9×** | 245,0 | 32,8 | **−86,6%** |
| 1.000 | 1.205,7 | 244,9 | 4,9× | 1.145,0 | 103,3 | −91,0% |
| 5.000 | 5.391,4 | 1.407,5 | 3,8× | 5.757,8 | 460,6 | −92,0% |
| 20.000 | 25.519,7 | 4.455,9 | 5,7× | 22.886,4 | 1.777,0 | −92,2% |

Tại quy mô thực tế 200 sân, thời gian xếp hạng giảm từ 444,2 µs xuống 75,8 µs (**nhanh hơn 5,9×**) và bộ nhớ cấp phát mỗi lần gọi giảm từ 245,0 KB xuống 32,8 KB (**−86,6%**). Mức cấp phát giảm 70–92% ở mọi quy mô giúp giảm trực tiếp tần suất chạy Garbage Collector và hạn chế giật khung hình trên thiết bị Android cấu hình thấp. Bộ kiểm thử `AiScoringEngineTest` so sánh với bản sao thuật toán cũ trên 25 bộ dữ liệu ngẫu nhiên xác nhận kết quả trùng khớp hoàn toàn về thứ tự, từng điểm thành phần và câu giải thích. Sai lệch giữa công thức Haversine và `Location.distanceBetween` (WGS84) dưới 0,5%, không ảnh hưởng thứ hạng.

### 3.2.2 Giảm lượt đọc Cloud Firestore và kiểm soát hiển thị bằng Security Rules

Kịch bản `tests/firestore/perf.reads.mjs` chạy đối chứng truy vấn trước và sau tối ưu trên Firebase Firestore Emulator, tính lượt đọc theo đúng bảng giá của Google Cloud Firestore. Màn hình tìm sân trống áp dụng phân trang `startAfter` (mỗi trang 200 sân, tối đa 10 trang) và bỏ qua lượt đọc `timeSlots` đối với sân dùng khung giờ mặc định (kiểm tra trong bộ nhớ bằng `isDefaultSlot`).

**Bảng 3.4.** Số lượt đọc Cloud Firestore tính phí và số sân chưa duyệt bị lộ theo quy mô dữ liệu

| Số sân | Trang chủ: trước | Trang chủ: sau | Giảm | Tìm sân trống: trước | Tìm sân trống: sau | Giảm | Sân chưa duyệt bị lộ (trước → sau) |
|---:|---:|---:|---:|---:|---:|---:|---:|
| 50 | 50 | 35 | −30% | 174 | 121 | −30% | 8 → **0** |
| 150 | 150 | 110 | −27% | 514 | 356 | −31% | 21 → **0** |
| 300 | 300 | 200 | **−33%** | 1.020 | 705 | **−31%** | 40 → **0** |

**Ý nghĩa thực tế về chi phí:** Ở quy mô 300 sân, mỗi lần khách hàng mở màn hình tìm sân trống tiết kiệm được **315 lượt đọc** (từ 1.020 xuống 705). Với lưu lượng 100 lượt tìm kiếm mỗi ngày, lượng tiết kiệm đạt khoảng **31.500 lượt đọc/ngày** — tương đương **hơn một nửa hạn mức miễn phí 50.000 lượt đọc/ngày** của gói Firebase Spark. Thời gian phản hồi trên emulator cho màn tìm sân ở 300 sân giảm từ 976 ms xuống 599 ms (tham khảo do không có độ trễ mạng thật).

**Kiểm soát hiển thị bằng Security Rules:** Ở bản cũ, quy tắc Firestore cho phép mọi người dùng đăng nhập đọc toàn bộ bảng sân, khiến 40/300 sân chưa duyệt hoặc bị từ chối vẫn bị lộ trong kết quả tìm kiếm của khách hàng. Quy tắc mới đồng bộ chặt với truy vấn ứng dụng thông qua hàm kiểm tra `canReadPitchDocument()` trong `firestore.rules` (áp dụng cho cả `timeSlots` và `availability`):

```javascript
function canReadPitchDocument() {
  return isActiveUser()
    && (isAdmin()
        || (isOwner() && resource.data.get('ownerId', '') == request.auth.uid)
        || (resource.data.get('status', '') == 'available'
            && resource.data.get('moderationStatus', 'approved') == 'approved'));
}
```

Vì Firestore Rules kiểm tra trực tiếp câu truy vấn chứ không tự lọc hộ, ứng dụng và rules phải triển khai đồng bộ theo đúng thứ tự an toàn: **chạy kịch bản bổ sung trường cho sân cũ (`backfill_pitch_discovery.py`, mặc định chạy thử và chỉ ghi khi truyền `--apply`) → phát hành ứng dụng mới → cập nhật rules**. Bài kiểm thử `"only approved available pitches are discoverable by customers"` cùng toàn bộ bộ kiểm thử Security Rules chạy trên emulator (**51/51 bài `test()`** hiện có trong 3 tệp `*.rules.test.mjs` trên nhánh `main`; trước khi hợp nhất bỏ các bài kiểm tra VNPay cũ từng đạt 70/70) đều đạt, giảm số sân chưa duyệt bị lộ từ **40 xuống 0**.

### 3.2.3 Bộ nhớ đệm thời tiết và quản lý vòng đời Listener Firestore

Kịch bản `tests/lifecycle/measure_lifecycle.py` biên dịch mã nguồn Java thật của `WeatherRepository.java` và `PitchRepository.java` từ ba mốc (bản gốc `81897b1`, Bước 1 `HEAD` và Bước 2 hiện tại) để chạy mô phỏng chính xác chuỗi lời gọi của ứng dụng.

**Bảng 3.5.** Số lần gọi OpenWeather API qua các kịch bản mở màn hình AI (10 lần, hạn cache 10 phút)

| Kịch bản kiểm thử (mỗi lần mở cách nhau 1 phút) | Bản gốc (`81897b1`) | Bước 1 (`HEAD`) | Bước 2 (hiện tại) |
|---|---:|---:|---:|
| Có GPS, `ViewModel` được giữ (xoay màn hình, chuyển tab) | 1 | 1 | **1** |
| Không GPS (mặc định Hà Nội), `ViewModel` được giữ | 10 | 1 | **1** |
| Có GPS, `ViewModel` bị tạo lại mỗi lần | 1 | 10 *(hồi quy)* | **1** |
| Không GPS, `ViewModel` bị tạo lại mỗi lần | 10 | 10 | **1** |
| 5 lần ở TP.HCM rồi 5 lần ở Hà Nội | 1 *(⚠ 5 lần sai vị trí)* | 2 | **2** |
| Mở lại khi request trước chưa về (vị trí đã đổi) | 2 gọi, **1 lần hiện dữ liệu cũ** | 2 gọi, 0 lỗi | **2 gọi, 0 lỗi** |

Bản hiện tại đạt số lần gọi mạng tối thiểu ở mọi kịch bản (**giảm tới 90%**) và không bao giờ trả sai vị trí hay hiển thị dữ liệu cũ. Bản gốc ở kịch bản đổi vị trí chỉ gọi ít vì trả sai dữ liệu của vị trí trước đó. Ngoài bộ nhớ đệm thời tiết 10 phút, `AiViewModel` còn có bộ nhớ đệm kết quả gợi ý 30 giây nên mở lại màn AI trong khoảng này không tính lại điểm và không gọi mạng. Toàn bộ **12/12 kiểm tra** trong `check_weather_requests.py` đều đạt.

**Bảng 3.6.** Trạng thái Firestore Listener danh sách sân trong phiên sử dụng 6 bước  
*(Định dạng ô: listener đang sống / listener cấp dữ liệu cho Trang chủ [đúng = 1] / listener mồ côi / listener đã gỡ nhưng callback muộn vẫn ghi dữ liệu)*

| Bước trong phiên dùng ứng dụng | Bản gốc (`81897b1`) | Hiện tại |
|---|---|---|
| 1. Mở ứng dụng, vào Trang chủ | 1 / 1 / 0 / 0 | 1 / 1 / 0 / 0 |
| 2. Chuyển sang tab AI | 1 / **0** ⚠ / 0 / 1 | 2 / 1 / 0 / 0 |
| 3. Xoay màn hình 3 lần ở tab AI | 1 / **0** ⚠ / 0 / 4 | 2 / 1 / 0 / 0 |
| 4. Quay lại Trang chủ | 1 / **0** ⚠ / 0 / 4 | 2 / 1 / 0 / 0 |
| 5. Mở lại tab AI | 1 / **0** ⚠ / 0 / 5 | 2 / 1 / 0 / 0 |
| 6. `AiViewModel` bị hủy | **0** / **0** ⚠ / 0 / 6 | 1 / 1 / 0 / 0 |

Bản gốc không tích lũy số listener (luôn tối đa 1 do dùng singleton), nhưng mắc lỗi **sai chủ sở hữu**: Trang chủ mất cập nhật thời gian thực từ bước 2 và có 6 listener đã gỡ nhưng callback muộn vẫn đẩy dữ liệu cũ vào giao diện. Ở bản hiện tại, mỗi màn hình còn sống giữ đúng 1 listener độc lập; khi `AiViewModel.onCleared()` chạy, nó chỉ hủy yêu cầu thời tiết và gỡ listener sân/đơn của riêng mình mà không đụng tới Trang chủ. Giả định `ViewModel` được giữ khi chuyển tab dựa trên cơ chế *multiple back stack* của Navigation Component 2.8 kết hợp `NavigationUI.setupWithNavController`.

### 3.2.4 Tối ưu bắt tay TCP/TLS phía Android với OkHttp ConnectionPool

Nhóm em xây dựng bộ kiểm thử tự động `OkHttpConnectionPoolTest` chạy trên JVM để xác minh hai nội dung: (1) toàn bộ 4 dịch vụ mạng trong `RetrofitClient` (`WeatherApiService`, `PaymentApi`, `ReviewApi`, `AdminUserApi`) đều dùng chung đúng một thực thể `ConnectionPool` và một `Dispatcher` thông qua `sharedBaseClient.newBuilder()` (đồng thời giữ `followRedirects(false)` và không gắn `HttpLoggingInterceptor` lên luồng thanh toán); và (2) đo đối chứng số lần bắt tay TCP cùng tổng thời gian xử lý 20 yêu cầu liên tiếp tới một máy chủ HTTP/1.1 Keep-Alive chạy cục bộ (`127.0.0.1`), lấy trung vị qua 11 vòng đo sau 3 vòng làm nóng JIT (Bảng 3.7).

**Bảng 3.7.** Kết quả kiểm chứng và đo đối chứng OkHttp ConnectionPool (20 yêu cầu liên tiếp)

| Chỉ số đo (`OkHttpConnectionPoolTest`) | Không tái dùng kết nối / 2 client riêng | Dùng chung `ConnectionPool` (Keep-Alive) | Cải thiện |
|---|---:|---:|---:|
| Số `ConnectionPool` / `Dispatcher` trong `RetrofitClient` | 2 | **1** | **−50%** |
| Số lần bắt tay mở kết nối TCP (cho 20 request) | 20 | **1** | **−95%** |
| Tổng thời gian trung vị 20 request (loopback cục bộ) | 45,29 ms | **9,48 ms** | **Nhanh hơn 4,78× (−79,1%)** |
| Chính sách bảo mật `paymentHttpClient` | — | `followRedirects=false`, 0 logging interceptor | **2/2 test đạt** |

Phép đo trên loopback chỉ tính riêng chi phí bắt tay TCP trong cùng máy; khi ứng dụng hoạt động trên mạng di động thật (4G/Wi-Fi) qua giao thức HTTPS, việc tái sử dụng kết nối còn loại bỏ thêm 19 lần bắt tay TLS 1.3 lặp lại, giúp giảm độ trễ thực tế rõ rệt hơn nữa.

### 3.2.5 Kiểm chứng luồng nền ưu tiên thấp, DiffUtil, Baseline Profiles và trang nhớ 16 KB

Nhóm em kiểm chứng bốn hạng mục tối ưu tầng luồng, giao diện, biên dịch ART và trang nhớ 16 KB bằng bộ kiểm thử tự động `BackgroundThreadingAndDiffTest` (chạy trên JVM), quá trình biên dịch APK bản phát hành (`:app:assembleRelease`) và công cụ căn chỉnh gói chính thức `zipalign` của Android Build-Tools 37.0.0 (Bảng 3.8).

**Bảng 3.8.** Kết quả kiểm chứng tối ưu luồng nền Android, DiffUtil, Baseline Profile và trang nhớ 16 KB

| Hạng mục kiểm chứng | Trước tối ưu | Sau tối ưu | Kết quả / Cải thiện |
|---|---|---|---|
| Độ ưu tiên luồng nền (`scoreExecutor`, `geocoderExecutor`) | Mặc định (`nice = 0`, tên chung) | `BackgroundThreadFactory` (`THREAD_PRIORITY_BACKGROUND`, `nice = +10`, daemon có tên) | **Đạt** (nhường CPU cho UI/RenderThread) |
| Số lần rebind khi đổi 1/200 sân (`BackgroundThreadingAndDiffTest`) | 200 / 200 phần tử (`notifyDataSetChanged()`) | **1 / 200 phần tử** (`DiffUtil`) | **−99,5%** lượt gắn lại view |
| Adapter loại bỏ `notifyDataSetChanged()` | 5 adapter dùng `notifyDataSetChanged()` | `PitchAdapter`, `AdminUserAdapter`, `BookingAdapter`, `OwnerBookingAdapter`, `ServiceSelectAdapter` (`BookingActivity`) | **0** lời gọi `notifyDataSetChanged()` trên toàn `app/src/main/java` (`3/3` test đạt) |
| Baseline Profile trong APK release (`assets/dexopt/baseline.prof`) | 2.846 B *(chỉ mặc định thư viện)* | **3.090 B (+244 B)** + `baseline.profm` (437 B) + `profileinstaller:1.4.1` (APK cuối: 4.217.664 B) | Biên dịch thành công trên `main` (`compileReleaseArtProfile`) |
| Tương thích trang nhớ 16 KB (`zipalign -c -P 16 4`) | Chưa kiểm chứng | `exit code = 0` (**Đạt**); số thư viện native `.so` = **0** | **100% tương thích** trang nhớ 16 KB (Android 15/16) |

**Ghi chú về phép đo tầng thiết bị thật:** Khi kiểm tra qua công cụ `adb devices` tại thời điểm thực nghiệm, máy chưa có thiết bị vật lý hoặc trình giả lập nào đang khởi động (`0` thiết bị kết nối, dù máy ảo `Pixel_10_Pro_XL` đã cài sẵn trên đĩa). Vì vậy, nhóm em chưa chạy thu thập số liệu thực địa cho hai kịch bản `tests/perf/check_wakelocks.py`, `tests/perf/measure_jank.py` và Android Studio CPU Profiler, và không nội suy các chỉ số phần cứng này trong báo cáo (xem thêm Phụ lục D).

## 3.3 Kết quả tối ưu hiệu năng đồng thời phía Backend

### 3.3.1 Xử lý bất đồng bộ PayOS và độ trễ endpoint /health

Kịch bản `backend/benchmarks/bench_payos_concurrency.py` gửi đồng thời 20 yêu cầu tạo phiên thanh toán qua ASGI cục bộ trong khi liên tục thăm dò `/health` (độ trễ giả lập cố định: giao dịch Firestore 60 ms, cập nhật 20 ms, gọi PayOS 120 ms).

**Bảng 3.9.** Kết quả benchmark 20 yêu cầu tạo phiên thanh toán PayOS đồng thời

| Chỉ số đo | Trước tối ưu | Sau tối ưu | Mức cải thiện |
|---|---:|---:|---:|
| Tổng thời gian 20 request | 1.670,9 ms | 244,0 ms | **Nhanh hơn 6,8×** |
| Thời gian trung bình mỗi request | 83,5 ms | 12,2 ms | **Nhanh hơn 6,8×** |
| Số mẫu `/health` thu được trong lúc tải | 1 | 15 | Tăng 15× |
| Độ trễ `/health` p50 (trung vị) | 1.629,2 ms | 2,5 ms | Giảm 99,8% |
| Độ trễ `/health` p95 | 1.629,2 ms | 6,0 ms | **Nhanh hơn ~271×** |
| Số `httpx.AsyncClient` được tạo | 20 | 1 | **−95%** |

Ở bản cũ, 20 thao tác Firestore đồng bộ xếp hàng tuần tự ($20 \times 80\text{ ms} \approx 1,6\text{ s}$) và chặn luôn kiểm tra sức khỏe `/health`. Ở bản mới, các yêu cầu thực thi song song nên tổng thời gian tiến gần thời gian của một yêu cầu đơn lẻ (~200 ms), `/health` p95 chỉ còn 6,0 ms và không còn rò rỉ HTTP client. Kiểm chứng bằng **7/7 bài kiểm thử** trong `backend/tests/test_payos_service.py`.

### 3.3.2 Benchmark Free-Threading và kiểm chứng đa worker kết hợp Redis

Kịch bản `backend/benchmarks/bench_free_threading.py` chạy trực tiếp hàm xác minh webhook thật của thư viện `payos` trên máy 16 nhân để so sánh Python 3.13, Python 3.14 (bật GIL) và Python 3.14t (tắt GIL), trình bày ở Bảng 3.10.

**Bảng 3.10.** Thông lượng xác minh webhook PayOS (webhook/giây) trên Python 3.13, 3.14 (GIL) và 3.14t (không GIL)

| Kịch bản | Số luồng | Python 3.13.7 (GIL) | Python 3.14.10 (GIL) | Python 3.14.10t (không GIL) | Tỷ lệ 3.14t / 3.13.7 |
|---|---:|---:|---:|---:|---:|
| **CPU-bound** (chỉ verify 4.000 webhook) | 1 | 19.320,4 | 13.458,3 | 11.803,9 | 0,61× |
| | 4 | 19.048,3 | 18.168,3 | 46.405,7 | 2,44× |
| | 8 | 18.792,0 | 18.234,3 | **68.005,3** | **3,62×** |
| | 12 | 18.501,9 | — | 37.787,7 | 2,04× |
| | 16 | 19.141,5 | 18.124,2 | 39.949,9 | 2,09× |
| **I/O-bound** (verify + 20 ms chờ, 400 webhook) | 1 | 48,1 | 48,1 | 47,8 | 0,99× |
| | 4 | 191,9 | 192,2 | 191,6 | 1,00× |
| | 8 | 384,6 | 382,1 | 383,7 | 1,00× |
| | 16 | 763,0 | 761,4 | 763,5 | 1,00× |

Trên tải **thuần CPU**, Python 3.14t đạt đỉnh **68.005,3 webhook/giây** ở 8 luồng (tăng tốc **5,76×** so với 1 luồng của chính nó và **3,62×** so với Python 3.13 bật GIL); vượt quá số nhân vật lý (12–16 luồng), thông lượng giảm do tranh chấp nhân siêu phân luồng và bộ nhớ đệm. Trên tải **I/O-bound**, cả ba phiên bản gần tương đương (~763 webhook/giây ở 16 luồng) vì chờ I/O tự nhả GIL.

Do thư viện `grpcio` của Firebase Admin SDK chưa hỗ trợ đầy đủ Python 3.14t không GIL, giải pháp khai thác đa nhân CPU khả thi nhất trên môi trường sản xuất hiện nay là chạy nhiều tiến trình worker (`uvicorn main:app --workers N --proxy-headers`) kết hợp giới hạn threadpool `anyio` và bộ đếm Token Bucket dùng chung trên Redis. Nhóm em kiểm chứng hai cơ chế này bằng bộ kiểm thử `backend/tests/test_runtime_and_distributed_limiter.py` (Bảng 3.11).

**Bảng 3.11.** Kết quả kiểm chứng tinh chỉnh threadpool `anyio` và Rate Limiting phân tán trên Redis (2 worker)

| Kịch bản kiểm chứng (`test_runtime_and_distributed_limiter.py`) | Kết quả trước (RAM riêng từng worker / mặc định) | Kết quả sau (`anyio` limiter + Redis Lua nguyên tử) | Đánh giá |
|---|---|---|---|
| Tinh chỉnh giới hạn luồng nền `anyio` trong `lifespan` | Mặc định cố định 40 luồng | Cấu hình theo `min(32, max(8, 2 × CPU))` hoặc `BACKEND_THREADPOOL_TOKENS`, cập nhật đúng `total_tokens` | **Đạt** (kiểm soát chuyển ngữ cảnh khi chạy đa worker) |
| 12 request luân phiên qua 2 worker (cấu hình burst = 5, 10 req/phút) | Lọt **10 / 5** yêu cầu *(vượt ngưỡng gấp 2×)* | Cho qua đúng **5 / 5** yêu cầu, chặn chính xác 7 yêu cầu kèm `Retry-After > 0` | **Khắc phục triệt để** lỗi nhân đôi burst trên đa worker |
| Tốc độ hồi thẻ sau 6 giây và tích hợp 6 bộ limiter thật (`rate_limit.py`) | — | Hồi đúng **1 thẻ** sau 6 giây; cả 6 bộ limiter thực tế (`AUTH_BY_IP`, `PAYMENT_SESSION_BY_UID`, …) tự động nối sang Redis Lua qua `configure_redis_limiters()` và trả `HTTP 429` đúng ngưỡng, lùi về RAM khi không đặt `REDIS_URL` | **4/4 bài kiểm thử đạt** |

## 3.4 Kết quả kiểm thử giới hạn tần suất và các tối ưu bổ sung

### 3.4.1 Giới hạn tần suất hai tầng (Token Bucket Rate Limiting)

Kịch bản `backend/benchmarks/bench_rate_limit.py` đánh giá ba tình huống (giả lập xác minh thẻ Firebase 80 ms, giao dịch Firestore 60 ms). Bộ giới hạn hỗ trợ bật/tắt bằng biến môi trường `RATE_LIMIT_ENABLED`.

**Bảng 3.12.** Kết quả kiểm thử Rate Limiting trong ba kịch bản tấn công và sử dụng bình thường

| Kịch bản | Trước tối ưu | Sau tối ưu | Mức giảm tài nguyên |
|---|---|---|---|
| A. 300 yêu cầu token rác từ 1 IP | 300 gọi Firebase Auth (300 × `401`) | **60** gọi Firebase Auth (60 × `401` + 240 × `429`) | **−80%** lượt gọi Firebase Auth |
| B. 1 tài khoản spam 100 lần tạo phiên | 100 giao dịch Firestore (100 × `200`) | **5** giao dịch Firestore (5 × `200` + 95 × `429`) | **−95%** giao dịch Firestore |
| C. Người dùng bình thường (6 req) | 6 × `200` (3 giao dịch) | 6 × `200` (3 giao dịch) | 0 yêu cầu bị chặn nhầm |
| Chi phí kiểm tra 1 lần | — | **0,70–1,22 µs** | Không đáng kể |

Kiểm chứng bằng **8/8 bài kiểm thử** trong `backend/tests/test_rate_limit.py` (bao gồm bài kiểm tra chứng minh yêu cầu bị chặn ở tầng IP hoàn toàn không gọi sang Firebase). Đáng chú ý, trong quá trình kiểm chứng liên tục, bài kiểm thử `test_ip_limit_runs_before_firebase_token_verification` từng gặp hiện tượng chập chờn (flaky): do bộ giới hạn hồi 2 token/giây, khi 60 yêu cầu chạy quá 0,5 giây thì yêu cầu thứ 61 lọt qua. Nhóm em đã sửa bài kiểm thử dùng đồng hồ đứng yên (mock clock) thay vì thay đổi logic giới hạn, sau đó bài kiểm thử chạy đạt ổn định **15/15 lần**.

### 3.4.2 Các tối ưu bổ sung về giao diện, xử lý tranh chấp và bản phát hành

Ngoài các hạng mục có số đo đối chứng, hệ thống còn tích hợp đồng bộ nhiều tối ưu về trải nghiệm giao diện, xử lý tranh chấp và độ an toàn bản phát hành (Bảng 3.13).

**Bảng 3.13.** Các tối ưu bổ sung về giao diện và xử lý dữ liệu đã triển khai

| Nhóm | Tối ưu đã cài đặt trong mã nguồn | Lợi ích thực tế |
|---|---|---|
| Giao diện & luồng nền | Tính điểm AI và tra cứu địa chỉ trên executor nền hạ ưu tiên `THREAD_PRIORITY_BACKGROUND`; tác vụ mới tự hủy tác vụ cũ | Không chặn luồng giao diện chính, nhường CPU cho UI/RenderThread, không hiển thị kết quả cũ |
| Cảm nhận tốc độ | Khung tải tạm Skeleton loading (Shimmer), lưu đệm ảnh (Glide), `ListAdapter + DiffUtil` và Baseline Profiles | Màn hình mượt hơn, không tải lặp lại ảnh sân, giảm biên dịch JIT lúc khởi động |
| Trạng thái giao diện | Danh sách dịch vụ (`RecyclerView`) đồng bộ lại từ `ViewModel` có số phiên bản phản hồi; `SavedStateHandle` chỉ lưu mã định danh rồi đối chiếu dữ liệu mới; hủy hoạt ảnh màn hình chào khi đóng | Không tái dùng nhầm ô chọn, không tin giá cũ khi tiến trình bị thu hồi, không rò rỉ hoặc điều hướng lặp |
| Giới hạn dữ liệu & bộ nhớ | Đặt `limit()` cho lịch sử đơn và đơn chủ sân (200), đánh giá (100), tin nhắn chat (50); tái sử dụng phiên thanh toán PayOS còn hiệu lực | Chặn trên lượt đọc và bộ nhớ, không tạo trùng link PayOS |
| Xử lý tranh chấp | Giao dịch nguyên tử Firestore cho đặt sân, duyệt, hủy, thanh toán; chặn bấm gửi đơn trùng trong `ViewModel`; xếp hàng phản hồi thanh toán khi đang có yêu cầu chạy | Hai người đặt cùng khung giờ chỉ một người thành công; không tạo đơn đôi và không mất kết quả thanh toán |
| Bản phát hành | Tắt log HTTP OkHttp ở bản release (chỉ bật ở debug); bắt buộc HTTPS; tắt sao lưu tự động (`allowBackup=false`) | Bỏ chi phí ghi log, tránh lộ thẻ xác thực trong logcat |

## 3.5 Tối ưu theo các chuẩn mới 2025–2026 và đối chiếu OWASP MASVS

Bên cạnh các kỹ thuật tối ưu kinh điển ở mục 3.2–3.4, nhóm em đã đưa vào mã nguồn và kiểm chứng trực tiếp **năm kỹ thuật hiệu năng và bảo mật theo các tiêu chuẩn mới giai đoạn 2024–2026** (Bảng 3.14; ngày phát hành tiêu chuẩn được đối chiếu tại thời điểm 18/11/2026), khảo sát tính sẵn sàng của mật mã hậu lượng tử (mục 3.5.6) và đánh giá tổng thể toàn ứng dụng theo khung chuẩn **OWASP MASVS v2** (mục 3.5.7).

**Bảng 3.14.** Tổng hợp năm kỹ thuật tối ưu theo chuẩn mới 2025–2026 đã triển khai và kiểm chứng

| Mục | Kỹ thuật chuẩn mới | Thời điểm ra đời | Phân loại | Kết quả Trước → Sau |
|---|---|---|---|---|
| 3.5.1 | Khóa phiên bản kèm SHA-256, Gradle verification & SBOM theo OWASP Top 10:2025 A03 | 11/2025 (RC), 01/2026 | Bảo mật | Gói có hash: `0 → 52/52` (Python), `0 → 553` thành phần (Gradle) |
| 3.5.2 | Tệp khóa chuẩn `pylock.toml` theo PEP 751 | Chấp thuận 31/03/2025 | Bảo mật | Định dạng riêng của pip → chuẩn chính thức, `52/52` gói (675 hash) |
| 3.5.3 | Xác minh nguồn gốc thư viện theo PEP 740 (Sigstore) | PyPI hỗ trợ 14/11/2024 | Bảo mật | Gói xác minh chữ ký nguồn gốc: `0 → 29/52` (0 lỗi) |
| 3.5.4 | Thu gọn tài nguyên kiểu mới của R8 (*Optimized Resource Shrinking*) | AGP 8.12 (2025), mặc định từ AGP 9.0 | Hiệu năng | APK release: `5,03 MB → 4,22 MB` (**−16,1%**) |
| 3.5.5 | Certificate Transparency, ECH và chặn HTTP theo Android 16 | Android 16 (2025) | Bảo mật | Chưa kiểm tra CT/HTTP → bật đủ cả ba, xác minh trực tiếp trong APK |

### 3.5.1 Bảo vệ chuỗi cung ứng phần mềm theo OWASP Top 10:2025 A03

**Nguy cơ thực tế trước khi sửa:** Dự án tồn tại ba lỗ hổng chuỗi cung ứng điển hình: (1) `backend/requirements.txt` chỉ khai báo khoảng phiên bản (như `fastapi>=0.115,<1`) nên lần cài sau có thể kéo phiên bản bị chèn mã độc chạy trên máy chủ chứa khóa PayOS và Firebase Admin; (2) kho JitPack không bị giới hạn phạm vi nên có thể trả lời cho mọi gói thuộc nhóm `com.github.*` — bao gồm cả thư viện ảnh Glide (`com.github.bumptech.glide`); và (3) hệ thống xây dựng Gradle không kiểm tra mã băm của các tệp tải về.

**Triển khai và kiểm chứng:** Nhóm em sinh `backend/requirements.lock` bằng `uv pip compile --generate-hashes --universal` (cài bằng `pip install --require-hashes -r requirements.lock`), tạo `gradle/verification-metadata.xml` lưu mã băm SHA-256 của 964 tệp thuộc 553 thành phần (đã cập nhật thêm `androidx.profileinstaller:profileinstaller:1.4.1`, miễn các tệp `-sources.jar` và `-javadoc.jar` do IDE tự tải), cô lập kho JitPack chỉ cho phép đúng `com.github.PhilJay:MPAndroidChart`, và xuất danh mục thành phần SBOM CycloneDX 1.6 (`backend/sbom/backend.cdx.json`, 52 thành phần).

**Bảng 3.15.** Mức độ bảo vệ chuỗi cung ứng phần mềm trước và sau khi áp dụng (OWASP A03:2025)

| Chỉ số kiểm tra (`tools/check_supply_chain.py`) | Trước | Sau |
|---|---|---|
| Gói Python khóa phiên bản kèm SHA-256 | 0 / 52 | **52 / 52** |
| Thành phần Android Gradle có SHA-256 | 0 | **553 thành phần (964 tệp)** |
| Giới hạn phạm vi kho JitPack đúng module | Không | **Có** (chỉ `MPAndroidChart`) |
| Danh mục SBOM CycloneDX 1.6 | Không | **Có (52 thành phần)** |
| Kiểm thử giả mạo (sửa 1 ký tự mã băm) | Cài và biên dịch bình thường | **Chặn và dừng ngay** |

**Thực nghiệm chống giả mạo (tamper demo):** Khi sửa đúng 1 ký tự SHA-256 của gói `httpx==0.28.1` trong `requirements.lock`, lệnh `pip install --require-hashes` lập tức báo lỗi `THESE PACKAGES DO NOT MATCH THE HASHES` và dừng cài đặt. Tương tự, khi sửa 1 ký tự SHA-256 của `okhttp-4.12.0.jar` trong `gradle/verification-metadata.xml`, quá trình biên dịch Gradle dừng sau 4 giây với cảnh báo `Dependency verification failed ... This can indicate that a dependency has been compromised`. Sau khi khôi phục tệp gốc, cài môi trường ảo Python mới từ tệp khóa chạy đạt toàn bộ bộ kiểm thử backend hiện tại (**34 đạt, 4 bỏ qua** cần emulator; trước khi dọn bộ VNPay cũ từng đạt 76/76 và 27 bỏ qua); biên dịch Android bản debug, release và **19/19 unit test** đều đạt.

**Chi phí vận hành:** Mỗi lần nâng cấp thư viện cần tạo lại tệp khóa (bằng `uv pip compile`) và cập nhật siêu dữ liệu Gradle (`gradlew --write-verification-metadata sha256`), sau đó kiểm tra thay đổi (diff) trước khi đưa vào kho mã nguồn.

### 3.5.2 Lock file chuẩn pylock.toml theo PEP 751

Tệp `requirements.lock` là định dạng riêng của `pip`, không có đặc tả chuẩn và không lưu đường dẫn nguồn hay kích thước tệp phân phối. Tiêu chuẩn **PEP 751** (được Python chấp thuận ngày 31/03/2025) định nghĩa tệp khóa chuẩn đầu tiên `pylock.toml` dạng TOML, ghi đầy đủ phiên bản, URL tải, kích thước, thời điểm tải lên và mã băm SHA-256 cho mọi gói bánh xe (`wheel`) và mã nguồn (`sdist`). Nhóm em sinh `backend/pylock.toml` bằng `uv pip compile --format pylock.toml` và kiểm chứng cài đặt bằng `uv pip install -r pylock.toml` (Bảng 3.16).

**Bảng 3.16.** Kết quả kiểm chứng tệp khóa chuẩn `pylock.toml` theo PEP 751

| Tiêu chí kiểm chứng | Kết quả ghi nhận |
|---|---|
| Số gói và tổng số mã băm | **52 gói, 675 mã băm SHA-256**; 52/52 gói có hash cho mọi tệp phân phối |
| Đối chiếu với `requirements.lock` | **52/52 phiên bản trùng khớp hoàn toàn** |
| Cài vào môi trường ảo mới và chạy kiểm thử backend | **34 đạt, 0 lỗi** (4 bỏ qua cần emulator trên nhánh `main` sau khi bỏ VNPay; trước đó 76 đạt / 27 bỏ qua), chạy ổn định **3/3 lần** |
| Sửa 1 ký tự mã băm của gói wheel `httpx==0.28.1` | Bị chặn ngay: `Hash mismatch for httpx==0.28.1` |

**Giới hạn công cụ:** Tại thời điểm kiểm thử, `pip 25.2` mới hỗ trợ tạo `pylock.toml` chứ chưa hỗ trợ cài đặt trực tiếp từ tệp này, vì vậy nhóm em duy trì song song cả `requirements.lock` (cho `pip`) và `pylock.toml` (cho `uv` và các công cụ chuẩn mới).

### 3.5.3 Xác minh nguồn gốc thư viện theo PEP 740 (Sigstore)

Mã băm SHA-256 chỉ chứng minh tệp không thay đổi kể từ lúc khóa; nếu tài khoản PyPI của tác giả bị chiếm và tải lên bản mã độc trước thời điểm khóa thì mã băm đó vẫn bị khóa nhầm. Chuẩn **PEP 740** (PyPI hỗ trợ từ 14/11/2024) gắn kèm chữ ký số **Sigstore** (ghi vào nhật ký minh bạch Rekor) cho các gói phát hành qua quy trình CI tin cậy (*Trusted Publishing*). Công cụ `tools/verify_provenance.py` thực hiện ba bước cho từng gói trong `pylock.toml`: (1) lấy mã băm SHA-256 đã khóa của tệp phân phối đại diện, (2) tải chứng thực từ PyPI Integrity API, và (3) xác minh mật mã chữ ký qua thư viện `pypi-attestations` khớp với cả danh tính tác giả lẫn mã băm đã khóa.

**Bảng 3.17.** Kết quả xác minh nguồn gốc gói Python theo PEP 740 (Sigstore)

| Trạng thái xác minh | Số gói | Các gói tiêu biểu trong dự án |
|---|---:|---|
| Chữ ký Sigstore hợp lệ, khớp đúng hash đã khóa | **29 / 52** | `pydantic` (`GitHub:pydantic/pydantic`), `starlette`, `uvicorn`, `cryptography`, `firebase-admin`, 8 gói Google ký bằng danh tính Google |
| Chưa có chứng thực trên PyPI (`no-attestation`) | 23 / 52 | `fastapi`, `httpx`, `payos`, `grpcio`, `protobuf`, `pydantic-core` |
| Chữ ký không hợp lệ (`INVALID`) | **0** | Không có |

Kiểm thử đối chứng ngược cho kết quả chính xác: với mã băm thật, `pydantic` được xác minh thành công (`verified GitHub:pydantic/pydantic`); khi thay bằng mã băm giả `000…0`, hệ thống lập tức từ chối với lỗi `INVALID VerificationError: subject does not match distribution digest`. **Rủi ro còn lại:** 23/52 gói chưa được tác giả bật ký PEP 740 (gồm cả `payos` và `fastapi`) vẫn dựa vào lớp bảo vệ mã băm SHA-256 đã khóa; kịch bản kiểm tra được chạy lại ở mỗi đợt nâng cấp thư viện và trả mã lỗi khác 0 nếu gặp bất kỳ chữ ký sai lệch nào.

### 3.5.4 Thu gọn tài nguyên kiểu mới của R8 (AGP 8.12 / 9.0)

Trước khi sửa, cấu hình phát hành chỉ bật `isMinifyEnabled = true` nên R8 mới thu gọn mã nguồn mà giữ lại toàn bộ tài nguyên (layout, hình ảnh, chuỗi văn bản) kéo theo từ các thư viện bên ngoài. Chế độ **Optimized Resource Shrinking** (xuất hiện từ AGP 8.12 và trở thành mặc định từ AGP 9.0) hợp nhất bước loại bỏ tài nguyên vào cùng đường ống tối ưu mã của R8. Trước khi bật `isShrinkResources = true` trên AGP 9.2.1, nhóm em đã rà soát toàn bộ mã nguồn xác nhận không dùng cơ chế tra cứu tài nguyên động theo tên (`getIdentifier`) nên không có nguy cơ xóa nhầm. Nhật ký biên dịch ghi nhận tác vụ mới `convertShrunkResourcesToBinaryRelease` xác nhận đường ống tối ưu mới đã hoạt động.

**Bảng 3.18.** So sánh kích thước APK phát hành trước và sau khi bật R8 Optimized Resource Shrinking

| Thành phần của `app-release-unsigned.apk` | Trước (chỉ `isMinifyEnabled`) | Sau (+ `isShrinkResources = true` & Baseline Profile) | Thay đổi |
|---|---:|---:|---:|
| Tổng kích thước gói APK | 5.026.918 B (~4,79 MB) | 4.217.664 B (~4,02 MB) | **−809.254 B (−16,1%)** |
| Số tệp trong thư mục `res/` | 1.064 tệp (991.758 B) | 744 tệp (727.198 B) | **−320 tệp (−26,7%)** |
| Bảng chỉ mục `resources.arsc` | 1.525.028 B | 926.660 B | **−598.368 B (−39,2%)** |
| Tệp mã thực thi `classes.dex` | 6.030.296 B | 5.965.156 B | −65.140 B (−1,1%) |

Dung lượng APK giảm 16,1% giúp tải và cài đặt nhanh hơn, trong khi bảng chỉ mục `resources.arsc` nhỏ hơn 39,2% giúp giảm chi phí nạp tài nguyên lúc khởi động ứng dụng. Kiểm tra mã băm Gradle và toàn bộ unit test đều đạt; do tệp phát hành ở bước đo này chưa ký nên cần cài đặt và kiểm tra thủ công các màn hình chính trước khi đưa lên kho ứng dụng.

### 3.5.5 Bảo mật mạng theo Android 16: Certificate Transparency, ECH và chặn HTTP

**Hiện trạng trước khi sửa:** Ứng dụng chưa có tệp `network_security_config.xml`; bản debug đặt `android:usesCleartextTraffic="true"` cho toàn bộ ứng dụng, bản release chỉ dựa vào mặc định hệ điều hành, và chưa khai báo kiểm tra **Certificate Transparency (CT)** (trên Android 16 phải chủ động khai báo để có hiệu lực). Nhóm em tách riêng cấu hình cho bản phát hành (`app/src/main/res/xml/network_security_config.xml`) và bản phát triển (`app/src/debug/res/xml/`), chi tiết so sánh ở Bảng 3.19.

**Bảng 3.19.** Cấu hình bảo mật mạng Android 16 giữa bản phát hành (Release) và bản phát triển (Debug)

| Thiết lập bảo mật mạng | Bản Release | Bản Debug | Tác dụng bảo vệ |
|---|---|---|---|
| `cleartextTrafficPermitted` | `false` (`base-config`) | `false` ở `base-config`; chỉ mở `true` qua `<domain-config>` cho `10.0.2.2`, `localhost`, `127.0.0.1` | Chặn HTTP ra ngoài ở cả bản release lẫn debug, chỉ cho phép máy chủ phát triển cục bộ |
| `<certificateTransparency enabled="true"/>` | Bật | Bật | Chỉ chấp nhận chứng chỉ đã ghi nhận trong nhật ký CT công khai, chống chứng chỉ giả (MITM); có hiệu lực ngay từ Android 16 với `targetSdk = 36` |
| `<domainEncryption mode="enabled"/>` (ECH) | Bật | Bật | Mã hóa tên miền (SNI) khi bắt tay TLS trên Android 17+ khi máy khách và máy chủ cùng hỗ trợ |
| `debug-overrides` (CA người dùng) | Không | Có | Chỉ cho phép kiểm thử soi lưu lượng bằng proxy trên bản debug, chặn hoàn toàn ở bản release |

**Kiểm chứng trực tiếp trên gói APK phát hành:** Dùng công cụ `aapt2 dump xmltree` phân tích gói `app-release-unsigned.apk` xác nhận tệp `AndroidManifest.xml` đã trỏ đúng tới `networkSecurityConfig`, và tệp cấu hình bên trong gói APK (được R8 tối ưu đổi tên thành `res/8G.xml`) chứa đầy đủ ba thuộc tính `cleartextTrafficPermitted=false`, `certificateTransparency enabled=true` và `domainEncryption mode="enabled"`. Các phiên bản Android 15 trở xuống sẽ bỏ qua an toàn hai thẻ mới CT và ECH mà không gây lỗi khởi chạy.

### 3.5.6 Khảo sát bắt tay TLS 1.3 lai hậu lượng tử và hiện trạng ký APK lai v3.2

Ngoài năm hạng mục chuẩn mới đã hoàn thiện ở mục 3.5.1–3.5.5, nhóm em khảo sát mức độ sẵn sàng chuyển dịch sang mật mã hậu lượng tử bằng công cụ `backend/tools/pq_tls.py` (đo ngày 16/11/2026 với máy khách Python 3.14.10 / OpenSSL 3.5.9 và `openssl s_client` 3.5.8).

**Bảng 3.20.** Kết quả khảo sát bắt tay TLS 1.3 cổ điển (`X25519`) và lai hậu lượng tử (`X25519MLKEM768`)

| Đích kết nối | Nhóm khóa thương lượng | Dữ liệu bắt tay (gửi / nhận) | Thời gian bắt tay (trung vị) |
|---|---|---:|---:|
| `127.0.0.1:8443` (Backend Python 3.13 / OpenSSL 3.0.16) | `X25519` *(không hỗ trợ PQ)* | 322 B / 809 B | 4,66 ms *(300 lần)* |
| `127.0.0.1:8444` (Backend Python 3.14 / OpenSSL 3.5.9) | **`X25519MLKEM768`** | 1.498 B / 1.899 B | 5,71 ms *(300 lần)* |
| `firestore.googleapis.com:443` | **`X25519MLKEM768`** | 1.513 B / 4.241 B | 92,78 ms *(15 lần)* |
| `api-merchant.payos.vn:443` | **`X25519MLKEM768`** | 1.510 B / 3.861 B | 99,16 ms *(15 lần)* |

Đo vi chuẩn bằng `openssl speed` cho thấy `X25519` tốn 0,048 ms/phép toán, còn `X25519MLKEM768` tốn 0,140 ms (tạo khóa), 0,177 ms (đóng gói khóa) và 0,130 ms (giải đóng gói). Chênh lệch bắt tay cục bộ chỉ tăng **+1,05 ms** (được khấu hao nhờ HTTP keep-alive), và cả hai hạ tầng đối tác thực tế (Google Firestore, PayOS) đều đã hỗ trợ sẵn `X25519MLKEM768`. Với **ký APK lai v3.2**, kiểm tra bằng `apksigner verify` cho thấy APK hiện chỉ ký theo lược đồ v2 (`v2 = true`, `v3/v3.2 = false`); nhóm đã hoàn thiện kịch bản `tools/pqc-signing/sign_hybrid.sh` và sinh sẵn cặp khóa EC P-256 + ML-DSA-65, sẵn sàng ký xác minh khi triển khai môi trường JDK 24+ và Android Build-Tools 37+.

### 3.5.7 Đối chiếu và đánh giá mức độ đáp ứng chuẩn OWASP MASVS v2

Để đánh giá bức tranh bảo mật tổng thể của ứng dụng di động một cách khách quan, nhóm em đối chiếu toàn bộ các kiểm soát hiện có trong mã nguồn với tám nhóm tiêu chuẩn của **OWASP MASVS v2** (Bảng 3.21).

**Bảng 3.21.** Bảng đối chiếu mức độ đáp ứng bảo mật của hệ thống theo khung chuẩn OWASP MASVS v2

| Nhóm OWASP MASVS v2 | Mức đáp ứng | Minh chứng đã triển khai trong dự án | Khoảng trống cần hoàn thiện tiếp |
|---|---|---|---|
| **MASVS-STORAGE** *(Lưu trữ dữ liệu)* | **Đạt** | Đặt `allowBackup="false"`, cấu hình `dataExtractionRules`/`backup_rules`; khóa bí mật PayOS chỉ nằm ở backend; API key nạp từ `local.properties`; log OkHttp tắt ở release và không gắn vào `paymentHttpClient` | `OPENWEATHER_API_KEY` hiện vẫn đưa vào `BuildConfig` phía client (có thể chuyển qua proxy backend nếu cần ẩn hoàn toàn) |
| **MASVS-CRYPTO** *(Mật mã)* | **Đạt một phần** | Mật khẩu băm bởi Firebase Auth; webhook PayOS xác minh chữ ký HMAC-SHA256 phía backend; TLS 1.3 (+ khảo sát `X25519MLKEM768`) | Một số trường nhạy cảm trong Firestore (số tài khoản ngân hàng chủ sân, lương nhân viên) mới dựa vào mã hóa hạ tầng Google + Rules, chưa bật mã hóa phong bì (*Envelope Encryption*) tầng ứng dụng |
| **MASVS-AUTH** *(Xác thực & phân quyền)* | **Đạt** | Firebase Authentication kèm `verify_id_token(check_revoked=True)`; Token Bucket hai tầng (IP trước xác thực + UID sau xác thực, tự động nối Redis Lua khi đặt `REDIS_URL`); Firestore Rules C1/H11 chống tự nâng quyền và duyệt chủ sân (`51/51` test trên `main`) | Chưa gắn vai trò qua Custom Claims trong JWT để bỏ lượt `get()` tài liệu user trong Rules |
| **MASVS-NETWORK** *(Giao tiếp mạng)* | **Đạt** | `network_security_config.xml` chặn hoàn toàn HTTP ở release (và giới hạn domain cục bộ ở debug), bật Certificate Transparency (Android 16) và ECH (Android 17+); kiểm tra bắt buộc `https://` lúc build release; `paymentHttpClient` tắt `followRedirects(false)` | Chưa kiểm thử thực địa ECH và Certificate Pinning qua proxy trên thiết bị thật Android 16/17 |
| **MASVS-PLATFORM** *(Tương tác nền tảng)* | **Đạt** | Khóa `android:exported="false"` cho toàn bộ 8 Activity nội bộ và 1 dịch vụ nền (`MyFirebaseMessagingService`, tổng 9 thành phần); chỉ `SplashActivity` và deep link `PaymentActivity` (`footballbooking://payment_result`) được exported, và deep link chỉ điều hướng giao diện (không tự ghi `paid`) | Cần kiểm thử fuzzing đầu vào deep link `payment_ref` trên thiết bị thật |
| **MASVS-CODE** *(Chất lượng mã & phụ thuộc)* | **Đạt** | R8 `isMinifyEnabled = true` + `isShrinkResources = true` (−16,1% APK); khóa mã băm chuỗi cung ứng SHA-256 (52 gói Python, 553 thành phần / 964 tệp Gradle), giới hạn kho JitPack, SBOM CycloneDX, PEP 751 & PEP 740 | Cần bổ sung quy tắc `-keep` cho các lớp `data.model.**` trong `proguard-rules.pro` trước khi phát hành chính thức bản release để tránh R8 làm rối tên trường Firestore/Gson |
| **MASVS-RESILIENCE** *(Chống dịch ngược & giả mạo)* | **Đạt một phần** | Làm rối mã bytecode bằng R8; toàn bộ logic kiểm tra giá, khung giờ và chốt thanh toán được cưỡng chế phía máy chủ và Firestore Rules (C2, C3) nên chỉnh sửa client không thể gian lận đơn | Chưa tích hợp Firebase App Check (xác thực ứng dụng khách hợp lệ) và kiểm tra môi trường root/hook lúc chạy |
| **MASVS-PRIVACY** *(Quyền riêng tư)* | **Đạt** | Tọa độ GPS chỉ giữ trong RAM để tính khoảng cách/thời tiết, không ghi xuống bộ nhớ máy; chỉ yêu cầu quyền tối thiểu (`INTERNET`, `LOCATION`, `POST_NOTIFICATIONS`, `READ_MEDIA_IMAGES`); Storage Rules giới hạn ảnh < 5 MB đúng chủ sân | Cần bổ sung màn hình đồng ý chính sách dữ liệu cá nhân theo Nghị định 13/2023/NĐ-CP trước khi phát hành công khai |

Kết quả đối chiếu cho thấy hệ thống đạt **6/8 nhóm MASVS v2 ở mức Đạt** (`STORAGE`, `AUTH`, `NETWORK`, `PLATFORM`, `CODE`, `PRIVACY`) và **2/8 nhóm ở mức Đạt một phần** (`CRYPTO`, `RESILIENCE`), đồng thời xác định rõ ràng các hạng mục ưu tiên cho giai đoạn phát triển tiếp theo (Firebase App Check, bổ sung rule `-keep` cho `proguard-rules.pro` và mã hóa phong bì trường tài chính).

## 3.6 Đánh giá tổng hợp các chỉ số, kiểm thử hồi quy, lỗi phát hiện và phân tích đánh đổi

### 3.6.1 Biểu đồ và bảng tổng hợp chỉ số hiệu năng – bảo mật

Hình 3.1 trực quan hóa mức cắt giảm đạt được trên 11 chỉ số hiệu năng và bảo mật chính đã đo đối chứng trước – sau trên cùng dữ liệu và kịch bản.

![Biểu đồ tổng hợp mức giảm tài nguyên và rủi ro trên 11 chỉ số hiệu năng và bảo mật chính](C:\Users\Lenovo\.gemini\antigravity\brain\57700b86-8313-41e2-b77c-dccbd1d2b655\scratch\hinh_3_1_tong_hop_chi_so.png)

Mức giảm lớn nhất tập trung ở backend thanh toán, bộ nhớ đệm thời tiết và chống spam (đều vượt 80–99%), vì đây là những điểm mà phiên bản cũ thực hiện công việc thừa theo cấp số nhân hoặc tuần tự hóa toàn bộ tải. Lượt đọc Cloud Firestore giảm khoảng một phần ba (30,9–33,3%) do phần lớn các sân hợp lệ vẫn cần được đọc để hiển thị cho khách; phần tiết kiệm đến từ việc chặn tải sân không hợp lệ và bỏ lượt đọc khung giờ rỗng. Ngoài các chỉ số định lượng trên, hai lỗi đúng đắn nghiêm trọng cũng được xử lý dứt điểm: lỗi trả thời tiết sai vị trí (từ 5 lần giảm về 0) và lỗi Trang chủ mất cập nhật thời gian thực (từ 0 listener về ổn định 1 listener).

### 3.6.2 Kiểm thử hồi quy toàn hệ thống

Toàn bộ các bộ kiểm thử tự động đã được chạy lại sau khi tích hợp đầy đủ các tối ưu để bảo đảm không phát sinh lỗi hồi quy (Bảng 3.22).

**Bảng 3.22.** Tổng hợp kết quả kiểm thử hồi quy trên toàn hệ thống

| Bộ kiểm thử | Quy mô kiểm thử | Kết quả |
|---|---|---|
| Firestore Security Rules (chạy trên Emulator) | 51 bài `test()` trong 3 tệp `*.rules.test.mjs` trên `main` *(70 bài trước khi dọn nhánh cũ)* | **51/51 đạt** |
| Backend Python (`unittest` toàn bộ dự án `main`) | 38 bài kiểm thử *(gồm 34 bài chạy trực tiếp + 4 bài cần emulator; đã loại bỏ bộ VNPay cũ)* | **34 đạt**, 4 bỏ qua |
| — Trong đó: Runtime & Redis Limiter (`test_runtime_and_distributed_limiter.py`) | 4 bài kiểm thử *(threadpool anyio, 2-worker Redis Lua, nối 6 limiter thực tế)* | **4/4 đạt** |
| Android unit test (`AiScoringEngineTest`, `RevenuePolicyTest` & các test gốc) | 14 bài kiểm thử *(5 bài đối chiếu thuật toán cũ trên 25 seed, 7 bài `RevenuePolicyTest`, 1 benchmark, 1 mẫu)* | **14/14 đạt** |
| Kiểm thử OkHttp ConnectionPool (`OkHttpConnectionPoolTest`) | 2 bài kiểm thử *(chia sẻ pool/dispatcher cho 4 API + 20 req loopback)* | **2/2 đạt** |
| Kiểm thử luồng nền & DiffUtil (`BackgroundThreadingAndDiffTest`) | 3 bài kiểm thử *(nice +10, rebind 200 → 1, diff model `User`)* | **3/3 đạt** |
| Kiểm thử vòng đời thời tiết (`check_weather_requests.py`) | 12 trường hợp kiểm tra | **12/12 đạt** |
| Đối chiếu danh sách sân trống (`perf.reads.mjs`) | Đối chiếu kết quả cũ và mới trên 50, 150, 300 sân | **Khớp 100% ở cả 3 quy mô** |

### 3.6.3 Các lỗi phát hiện được nhờ đo đạc đối chứng

Một kết quả rất giá trị của nguyên tắc *"đo trước khi sửa, đo lại sau khi sửa trên mã thật"* là phát hiện sớm 6 lỗi logic, cấu hình và hồi quy mà việc rà soát mã nguồn thủ công bỏ sót (Bảng 3.23).

**Bảng 3.23.** Các lỗi logic và hồi quy hiệu năng phát hiện được nhờ đo đạc đối chứng

| Lỗi phát hiện được | Công cụ / phép đo phát hiện | Cách khắc phục |
|---|---|---|
| Giới hạn `limit(200)` âm thầm bỏ sót sân còn trống khi hệ thống vượt 200 sân | Kịch bản `perf.reads.mjs` so sánh kết quả cũ và mới ở mức 300 sân | Chuyển sang phân trang nối tiếp `startAfter` |
| Lối tắt sân dùng lịch mặc định không kiểm tra khung giờ có thuộc lịch mặc định hay không | Đối chiếu logic với bản cũ khi viết phép đo lượt đọc | Bổ sung hàm kiểm tra `isDefaultSlot` trong bộ nhớ |
| Đưa bộ nhớ đệm thời tiết vào từng `ViewModel` gây hồi quy 1 → 10 lần gọi API | Phép đo vòng đời `measure_lifecycle.py` | Tách bộ nhớ đệm lên mức tiến trình (`static`), giữ phần hủy yêu cầu theo từng `ViewModel` |
| Dữ liệu sân cũ thiếu trường `moderationStatus` hoặc `rating` bị ẩn mất | Phân tích truy vấn mới kết hợp quy tắc bảo mật | Rules mặc định coi sân cũ là `approved`, viết kịch bản `backfill_pitch_discovery.py` và sắp xếp `rating` ở client |
| Bài kiểm thử giới hạn IP chập chờn khi chạy lâu hơn 0,5 giây (hồi 2 token/giây) | Chạy lặp kiểm thử sau khi khóa gói `pylock.toml` | Sửa bài kiểm thử dùng đồng hồ đứng yên (mock clock), chạy đạt ổn định 15/15 lần |
| `RetrofitClient` tạo 2 `OkHttpClient` độc lập dù thiết kế dùng chung 1 hồ kết nối | Rà soát tối ưu OkHttp và kiểm thử `OkHttpConnectionPoolTest` | Chuyển sang `sharedBaseClient.newBuilder()` dùng chung 1 `ConnectionPool` và 1 `Dispatcher` |

### 3.6.4 Phân tích đánh đổi và tổng kết chương 3

Mọi quyết định tối ưu trong hệ thống đều cân nhắc rõ ràng các đánh đổi kỹ thuật:
- **Ưu tiên bảo mật hơn lượt đọc tối thiểu:** Nhóm có thể loại bỏ hoàn toàn mẫu N+1 đọc `availability` bằng truy vấn `collectionGroup`, nhưng do Firestore Rules không thể kiểm tra từng sân trên truy vấn danh sách nên buộc phải mở quyền đọc lịch mọi sân (kể cả sân chưa duyệt). Nhóm chọn giữ bảo mật.
- **Độ tươi dữ liệu của bộ nhớ đệm thời tiết:** Bộ nhớ đệm dùng chung toàn tiến trình có thể giữ dữ liệu cũ tối đa 10 phút; người dùng luôn có thể kéo để làm mới (thao tác này chủ động xóa bộ nhớ đệm).
- **Ngưỡng giới hạn tần suất IP với mạng dùng chung (NAT/Wi-Fi):** Giới hạn theo địa chỉ IP có nguy cơ ảnh hưởng nếu nhiều người dùng truy cập cùng một mạng trường học hoặc quán cà phê; do đó ngưỡng 120 yêu cầu/phút (burst 60) được đặt cao hơn nhiều lần nhu cầu của một người dùng thông thường.
- **Chi phí kiểm tra thẻ đăng nhập bị thu hồi:** Bật `check_revoked=True` tốn thêm một lượt gọi mạng tới Firebase ở mỗi yêu cầu, nhưng giúp khóa tức thời tài khoản bị vô hiệu hóa; lớp giới hạn tần suất theo IP đặt phía trước giúp bù lại hoàn toàn chi phí khi bị tấn công rác.

Tổng hợp toàn bộ các chỉ số hiệu năng và bảo mật chính đã định lượng trong đề tài được trình bày tại Bảng 3.24.

**Bảng 3.24.** Tổng hợp các chỉ số tối ưu hiệu năng và bảo mật chính đã định lượng

| Nhóm | Hạng mục | Chỉ số chính | Trước | Sau | Cải thiện |
|---|---|---|---:|---:|---:|
| Hiệu năng | Backend PayOS (20 khách đồng thời) | Tổng thời gian / `/health` p95 | 1.670,9 / 1.629,2 ms | 244,0 / 6,0 ms | **6,8× / ~271×** |
| Hiệu năng | Backend PayOS (20 khách đồng thời) | Số `httpx` client được tạo | 20 | 1 | **−95%** |
| Hiệu năng | Android OkHttp (`RetrofitClient`, 20 req) | Bắt tay TCP / Thời gian loopback | 20 lần / 45,29 ms | 1 lần / 9,48 ms | **−95% / 4,78×** |
| Hiệu năng | Android Luồng nền & `DiffUtil` (200 sân) | Lượt rebind / Ưu tiên luồng nền | 200 phần tử / `nice = 0` | **1 phần tử / `nice = +10`** | **−99,5% rebind** |
| Hiệu năng | Android Baseline Profile & Trang nhớ 16 KB | `baseline.prof` / `zipalign -P 16` | 2.846 B / Chưa kiểm | **3.090 B / Đạt (`0` `.so`)** | **Sẵn sàng AOT & 16 KB** |
| Hiệu năng | Python 3.14t Free-Threading (8 luồng CPU) | Thông lượng xác minh webhook | 18.792,0 /s (3.13) | 68.005,3 /s | **3,62×** |
| Hiệu năng | Backend đa worker + Redis Lua (`rate_limit.py`) | Burst 5 req / `anyio` threadpool | Lọt 10/5 / mặc định 40 | **Chuẩn 5/5 (4/4 test) / cấu hình động** | **Chặn đúng ngưỡng** |
| Hiệu năng | Android AI gợi ý Top-10 (200 sân) | Thời gian / Bộ nhớ cấp phát | 444,2 µs / 245,0 KB | 75,8 µs / 32,8 KB | **5,9× / −86,6%** |
| Hiệu năng | Cloud Firestore (300 sân) | Lượt đọc Trang chủ / Tìm sân | 300 / 1.020 | 200 / 705 | **−33% / −31%** |
| Hiệu năng | Bộ nhớ đệm thời tiết (10 lần, không GPS) | Lần gọi OpenWeather / Sai vị trí | 10 / 5 lần sai | 1 / 0 lần sai | **−90% / đã sửa** |
| Hiệu năng | Vòng đời Listener Firestore | Listener Trang chủ / Callback muộn | 0 từ bước 2 / 6 | 1 ổn định / 0 | **Đã sửa triệt để** |
| Hiệu năng | Thu gọn R8 (APK phát hành) | Dung lượng APK / `resources.arsc` | 5,03 MB / 1,53 MB | 4,22 MB / 0,93 MB | **−16,1% / −39,2%** |
| Bảo mật | Rate Limiting (300 rác / 100 spam) | Gọi Firebase Auth / Giao dịch Firestore | 300 / 100 | 60 / 5 | **−80% / −95%** |
| Bảo mật | Firestore Security Rules (300 sân) | Sân chưa duyệt bị lộ | 40 | 0 | **Đã chặn 100%** |
| Bảo mật | Chuỗi cung ứng (OWASP A03 + PEP 751/740) | Gói khóa hash / Sigstore / Tamper | 0 / 0 / không chặn | 52 Py + 553 Gradle / 29 / chặn 4/4 | **100% khóa hash** |
| Bảo mật | Android 16 Network Security Config | Chặn HTTP + CT + ECH trong APK | Chưa cấu hình | Xác minh `aapt2` đủ 3 lớp | **Đã bật & kiểm chứng** |
| Bảo mật | Đánh giá chuẩn OWASP MASVS v2 | Mức đáp ứng 8 nhóm kiểm soát | Chưa đối chiếu | **6/8 Đạt**, 2/8 Đạt một phần | **Chuẩn hóa toàn diện** |
| Bảo mật | Khảo sát PQ-TLS 1.3 (`X25519MLKEM768`) | Bắt tay lai hậu lượng tử | Không hỗ trợ | Hỗ trợ (+1,05 ms cục bộ) | **Sẵn sàng PQ** |

---

# KẾT LUẬN

Báo cáo đã phân tích, triển khai và định lượng toàn diện các giải pháp tối ưu hóa hiệu năng và bảo mật cho hệ thống **Football Pitch Booking AI** (ứng dụng Android Java/MVVM, nền tảng Firebase và máy chủ phụ trợ FastAPI thanh toán PayOS). Về hiệu năng, các cải tiến trải rộng từ thuật toán chọn Top-K bằng min-heap trên thiết bị (nhanh hơn tới 5,9×, giảm 86,6% bộ nhớ cấp phát ở 200 sân), cắt giảm 31–33% lượt đọc Cloud Firestore (tiết kiệm hơn nửa hạn mức miễn phí ngày ở mức 100 lượt tìm/ngày), giảm tới 90% lượt gọi OpenWeather và sửa triệt để lỗi vòng đời listener, tối ưu chia sẻ OkHttp `ConnectionPool` cho cả 4 dịch vụ API giúp giảm 95% lượt bắt tay TCP (nhanh hơn 4,78× trên 20 request cục bộ), hạ độ ưu tiên luồng nền (`nice = +10`), loại bỏ hoàn toàn `notifyDataSetChanged()` trên toàn bộ ứng dụng bằng `ListAdapter + DiffUtil` và cập nhật cục bộ (giảm 99,5% lượt rebind), tích hợp Baseline Profiles (`baseline.prof` tăng từ 2.846 B lên 3.090 B) và kiểm chứng tương thích trang nhớ 16 KB (`zipalign -c -P 16` đạt, 0 thư viện `.so`), thu gọn 16,1% kích thước gói APK nhờ R8 (còn 4,22 MB ngay cả khi đã nhúng Baseline Profile), đến giải phóng vòng lặp sự kiện FastAPI (tăng tốc 6,8× cho 20 phiên thanh toán đồng thời, giảm độ trễ `/health` p95 xuống 6,0 ms), tinh chỉnh threadpool `anyio` kết hợp nối 6 bộ giới hạn trong `rate_limit.py` sang Redis Lua cho mô hình đa worker và chứng minh tốc độ tăng 3,62× trên tải CPU xác minh webhook với Python 3.14 Free-Threading. Về bảo mật, cơ chế Token Bucket hai tầng cắt giảm 80% lượt gọi Firebase Auth rác và 95% giao dịch spam với chi phí ~1 µs; quy tắc Firestore chặn 100% sân chưa duyệt (`51/51` test trên `main`); cấu hình bảo mật mạng Android 16 bật đủ chặn HTTP (giới hạn domain cục bộ cả ở debug), Certificate Transparency và ECH (xác minh trực tiếp trong APK bằng `aapt2`); chuỗi cung ứng phần mềm đạt chuẩn OWASP A03:2025, PEP 751 và PEP 740 (`52` gói Python, `553` thành phần / `964` tệp Gradle, chặn 4/4 thử nghiệm giả mạo); hệ thống đạt **6/8 nhóm kiểm soát OWASP MASVS v2** ở mức Đạt (2/8 Đạt một phần); và kết nối máy chủ đã sẵn sàng trao đổi khóa lai hậu lượng tử `X25519MLKEM768`.

Các kết quả trên có giá trị trong phạm vi môi trường kiểm thử đã mô tả (JVM máy tính, Firestore Emulator, ASGI cục bộ và kiểm chứng APK). Một số giới hạn cần tiếp tục hoàn thiện trong giai đoạn sau gồm:
1. **Đo thực địa trên thiết bị Android thật / máy ảo khởi động:** Dùng Jetpack Macrobenchmark và Android Studio CPU Profiler để đo thời gian khởi động lạnh trước/sau Baseline Profiles, đồng thời chạy hai kịch bản đã chuẩn bị sẵn cho khóa đánh thức CPU Android Vitals 2026 (`tests/perf/check_wakelocks.py`) cùng độ giật khung hình trên Android 17 (`tests/perf/measure_jank.py`) khi kết nối thiết bị hoặc khởi động máy ảo `Pixel_10_Pro_XL`.
2. **Triển khai thực tế hạ tầng đa worker với Redis:** Chạy cụm máy chủ FastAPI với `uvicorn --workers N --proxy-headers` kết nối tới máy chủ Redis thực tế (cấu hình `REDIS_URL`) để đo tải đa tiến trình ở môi trường mạng thật.
3. **Tối ưu kiến trúc và chuẩn 2026 còn lại:** Nâng cấp Trang chủ sang Paging 3 (`startAfter`), dùng truy vấn tổng hợp `sum()/count()` cho báo cáo doanh thu, áp dụng Custom Claims cho vai trò và Firebase App Check, nâng cấp `targetSdk = 37` khi SDK Platform 37 sẵn sàng, hoàn tất triển khai PQ-TLS / ký APK lai v3.2 và đánh giá Firestore Pipelines (Enterprise) để gộp truy vấn tìm sân trống.

---

# TÀI LIỆU THAM KHẢO

[1] Google Firebase, *Cloud Firestore Pricing & Security Rules*. https://firebase.google.com/docs/firestore  
[2] Google Firebase, *Paginate data with query cursors & Firestore Pipelines (GA 4/2026)*. https://firebase.google.com/docs/firestore/query-data/query-cursors  
[3] Android Developers, *Enable app optimization with R8 & Optimized Resource Shrinking (AGP 8.12 / 9.0)*. https://developer.android.com/build/shrink-code  
[4] Android Developers, *Network security configuration (Certificate Transparency & Domain Encryption – Android 16/17)*. https://developer.android.com/privacy-and-security/security-config  
[5] Android Developers, *ViewModel overview, Baseline Profiles & Support 16 KB page sizes*. https://developer.android.com/topic/performance/baselineprofiles/overview ; https://developer.android.com/guide/practices/page-sizes  
[6] FastAPI & Starlette Documentation, *Concurrency and async / await*; HTTPX Clients. https://fastapi.tiangolo.com/async/  
[7] IETF RFC 6585, *Additional HTTP Status Codes (429 Too Many Requests)*. https://www.rfc-editor.org/rfc/rfc6585  
[8] Cormen, T. H., Leiserson, C. E., Rivest, R. L., Stein, C., *Introduction to Algorithms*, 4th ed., MIT Press, 2022 (chương Heapsort và hàng đợi ưu tiên).  
[9] OWASP Foundation, *OWASP Top 10:2025 – A03 Software Supply Chain Failures* & *OWASP Mobile Application Security (MAS / MASVS v2)*. https://owasp.org/Top10/ ; https://mas.owasp.org/  
[10] Gradle Documentation, *Verifying dependencies (gradle/verification-metadata.xml)* & OWASP *CycloneDX SBOM Capabilities*. https://docs.gradle.org/current/userguide/dependency_verification.html ; https://cyclonedx.org/capabilities/  
[11] Square OkHttp Documentation, *ConnectionPool (HTTP Keep-Alive & Connection Pooling)*; Stripe Docs, *Checking Webhook Signatures (HMAC verification reference)*. https://square.github.io/okhttp/4.x/okhttp/okhttp3/-connection-pool/ ; https://stripe.com/docs/webhooks/signatures  
[12] Python Enhancement Proposals: *PEP 703 (Free-Threading)*, *PEP 740 (Digital Attestations / Sigstore)*, *PEP 751 (pylock.toml)*. https://peps.python.org/  
[13] NIST, *FIPS 203 (ML-KEM)* & *FIPS 204 (ML-DSA)*, 2024; Google Security Blog, *Post-Quantum Cryptography*. https://csrc.nist.gov/publications/fips ; https://security.googleblog.com/search/label/Post-Quantum%20Cryptography  
[14] FootballBookingAndroid, *Kho mã nguồn dự án* (mốc đối chiếu `81897b1`, `4e611ce` và bản làm việc). https://github.com/CT070303DAnh/FootballBookingAndroid  

---

# PHỤ LỤC

## A. Các tệp mã nguồn và kiểm thử đối chiếu

- **Android – Thuật toán AI Top-K, Luồng nền & DiffUtil:**
  - `app/src/main/java/com/example/footballbooking/utils/AiScoringEngine.java`
  - `app/src/main/java/com/example/footballbooking/utils/BackgroundThreadFactory.java`
  - `app/src/main/java/com/example/footballbooking/ui/common/adapter/PitchAdapter.java`, `BookingAdapter.java`, `OwnerBookingAdapter.java`
  - `app/src/main/java/com/example/footballbooking/ui/admin/user/AdminUserAdapter.java`, `ui/customer/booking/BookingActivity.java`
  - `app/src/test/java/com/example/footballbooking/utils/AiScoringEngineTest.java`, `AiScoringBenchmarkTest.java`, `LegacyAiScoringEngine.java`, `RevenuePolicyTest.java`
  - `app/src/test/java/com/example/footballbooking/utils/BackgroundThreadingAndDiffTest.java`
  - `app/src/androidTest/java/com/example/footballbooking/BookingSelectionTest.java`, `PaymentEntryTest.java`
- **Android – Vòng đời, Bộ nhớ đệm, Mạng OkHttp, Baseline Profiles, Firestore & Cấu hình phát hành:**
  - `app/src/main/java/com/example/footballbooking/data/repository/WeatherRepository.java`
  - `app/src/main/java/com/example/footballbooking/data/repository/PitchRepository.java`
  - `app/src/main/java/com/example/footballbooking/data/repository/AvailabilityRepository.java`
  - `app/src/main/java/com/example/footballbooking/data/remote/RetrofitClient.java`
  - `app/src/test/java/com/example/footballbooking/data/remote/OkHttpConnectionPoolTest.java`
  - `app/src/main/baseline-prof.txt`, `app/src/main/res/xml/network_security_config.xml`, `app/src/debug/res/xml/network_security_config.xml`
  - `app/build.gradle.kts`, `settings.gradle.kts`, `gradle/verification-metadata.xml`
- **Backend FastAPI – Đồng thời PayOS, Giới hạn tần suất, Đa worker Redis & Free-Threading:**
  - `backend/main.py`, `backend/services/payos_service.py`, `backend/services/rate_limit.py`, `backend/services/runtime_tuning.py`
  - `backend/tests/test_payos_service.py`, `backend/tests/test_rate_limit.py`, `backend/tests/test_runtime_and_distributed_limiter.py`, `backend/tests/test_backfill_pitch_discovery.py`
  - `backend/benchmarks/bench_payos_concurrency.py`, `backend/benchmarks/bench_rate_limit.py`, `backend/benchmarks/bench_free_threading.py`
- **Bảo mật, Chuỗi cung ứng, PQ-TLS & Ký APK hậu lượng tử:**
  - `firestore.rules`, `storage.rules`, `tests/firestore/perf.reads.mjs`, `tests/firestore/*.rules.test.mjs`
  - `backend/requirements.lock`, `backend/pylock.toml`, `backend/sbom/backend.cdx.json`, `backend/sbom/provenance.json`
  - `tools/check_supply_chain.py`, `tools/verify_provenance.py`, `backend/tools/pq_tls.py`, `tools/pqc-signing/sign_hybrid.sh`
- **Số liệu gốc đã lưu trữ:** `docs/toi-uu/ket-qua/` và `docs/toi-uu/ket-qua-2026/`

## B. Tái hiện các phép đo hiệu năng

```powershell
# 1. Backend: PayOS đồng thời, runtime threadpool/Redis limiter và unit test
cd backend
python -m benchmarks.bench_payos_concurrency
python -m unittest tests/test_runtime_and_distributed_limiter.py -v
python -m unittest discover -s tests

# 2. Backend: Python 3.14 Free-Threading (chạy lần lượt với 3.13, 3.14, 3.14t)
python -m benchmarks.bench_free_threading --json benchmarks/results/free_threading_313.json
python3.14t -m benchmarks.bench_free_threading --json benchmarks/results/free_threading_314t.json

# 3. Android: Benchmark AI Scoring Top-K, OkHttp ConnectionPool & Luồng nền/DiffUtil (JVM)
.\gradlew :app:testDebugUnitTest --tests "*AiScoringBenchmarkTest" -Pbenchmark
.\gradlew :app:testDebugUnitTest --tests "*OkHttpConnectionPoolTest" --info
.\gradlew :app:testDebugUnitTest --tests "*BackgroundThreadingAndDiffTest" --info

# 4. Android: Biên dịch APK release kèm Baseline Profile và kiểm chứng căn chỉnh trang nhớ 16 KB
.\gradlew.bat :app:assembleRelease -PBACKEND_BASE_URL=https://api.footballbooking.example/ -PPAYMENT_BASE_URL=https://api.footballbooking.example/ -POPENWEATHER_API_KEY=demo-key -PGOOGLE_MAPS_API_KEY=demo-key
& "$env:LOCALAPPDATA\Android\Sdk\build-tools\37.0.0\zipalign.exe" -c -P 16 4 app\build\outputs\apk\release\app-release-unsigned.apk

# 5. Android: Bộ nhớ đệm thời tiết & vòng đời Listener Firestore (cần JDK)
python tests/lifecycle/measure_lifecycle.py
python tests/lifecycle/check_weather_requests.py

# 6. Firestore: Đếm lượt đọc và chạy 51 bài kiểm thử Security Rules (cần Java cho emulator)
cd tests/firestore
npm run perf:reads
npm test
```

## C. Tái hiện các kiểm thử bảo mật và kịch bản demo chuẩn 2025–2026

```powershell
# 1. Benchmark Rate Limiting
cd backend
python -m benchmarks.bench_rate_limit

# 2. Kiểm tra chuỗi cung ứng (OWASP A03), pylock.toml (PEP 751) và Sigstore (PEP 740)
cd ..
python tools/check_supply_chain.py
python tools/verify_provenance.py

# 3. Kiểm chứng cài đặt môi trường mới từ pylock.toml
cd backend
uv venv -p 3.13 .venv-demo
uv pip install -p .venv-demo -r pylock.toml

# 4. Biên dịch APK release và kiểm chứng networkSecurityConfig bằng aapt2
cd ..
.\gradlew.bat :app:assembleRelease -PBACKEND_BASE_URL=https://<domain-backend>/
& "$env:LOCALAPPDATA\Android\Sdk\build-tools\37.0.0\aapt2.exe" dump xmltree app\build\outputs\apk\release\app-release-unsigned.apk --file AndroidManifest.xml

# 5. Khảo sát bắt tay TLS 1.3 lai hậu lượng tử (X25519MLKEM768)
cd backend
python tools/pq_tls.py cert
python tools/pq_tls.py check 127.0.0.1:8444 firestore.googleapis.com:443 api-merchant.payos.vn:443 --rounds 15
```

## D. Phạm vi thực hiện và các giới hạn chưa đo trên thiết bị thật

1. **Giới hạn môi trường đo hiện tại:** Thuật toán AI, `OkHttpConnectionPoolTest` và `BackgroundThreadingAndDiffTest` đo trên JVM máy tính (tỷ lệ cải thiện phản ánh đúng độ phức tạp thuật toán và kiến trúc, giá trị tuyệt đối trên điện thoại sẽ khác); backend dùng độ trễ giả lập cố định và Redis giả lập thực thi Lua nguyên tử trong unit test; phép đo vòng đời chạy trên mã repository thật nhưng chuỗi lời gọi `ViewModel` được mô phỏng bằng kịch bản; chưa đo trực tiếp mức tiêu thụ pin thực tế.
2. **Các hạng mục cần thiết bị/hạ tầng thực tế để hoàn tất đo thực địa:**
   - **Đo wake lock, độ giật khung hình và CPU Profiler trên thiết bị/emulator:** Tại thời điểm kiểm chứng, `adb devices` ghi nhận `0` thiết bị đang kết nối (AVD `Pixel_10_Pro_XL` có sẵn trên máy nhưng chưa khởi động). Hai kịch bản `tests/perf/check_wakelocks.py` (ngưỡng wake lock < 2 giờ/24 giờ theo Android Vitals 2026) và `tests/perf/measure_jank.py` (đo jank với `MessageQueue` không khóa khi `targetSdk = 37`), cùng Android Studio CPU Profiler và Jetpack Macrobenchmark cho Baseline Profiles, cần được chạy khi có thiết bị thật hoặc máy ảo đang hoạt động.
   - **TLS hậu lượng tử (ML-KEM):** Đã đo thành công cục bộ và tới Firestore/PayOS; cần triển khai backend thực tế với HTTPS công khai và kiểm tra qua proxy/Android.
   - **Ký APK lai v3.2 (ML-DSA-65):** Đã có khóa thử nghiệm và kịch bản `sign_hybrid.sh`, cần môi trường JDK 24+ và Android Build-Tools 37+ để xuất và xác minh `app-hybrid.apk`.
   - **Python 3.14 không GIL & cụm Redis sản xuất:** Đã đo thông lượng xác minh webhook tăng 3,62× trên 3.14t nhưng thư viện `grpcio` chưa hỗ trợ đầy đủ nên production chạy Python 3.13 đa worker (`uvicorn --workers N --proxy-headers`); cần kết nối tới máy chủ Redis thực tế để đo tải mạng đa tiến trình.
   - **Kiểm thử cần cập nhật thêm:** Một phần kịch bản kiểm tra tìm kiếm cũ trong `tests/lifecycle/check_pitch_listeners.py` (trước commit `499f82e`) cần viết lại cho khớp truy vấn mới, và phép đo vòng đời hiện mới bao phủ `PitchRepository` (chưa mở rộng sang `BookingRepository`).
