# Tối ưu truy vấn khám phá sân và siết quyền đọc sân

## Thay đổi

- [PitchRepository](../app/src/main/java/com/example/footballbooking/data/repository/PitchRepository.java) và [AvailabilityRepository](../app/src/main/java/com/example/footballbooking/data/repository/AvailabilityRepository.java) lọc `status == available` và `moderationStatus == approved` ngay trên server, có `limit(200)`. Không còn tải toàn bộ collection `pitches` về máy.
- **Không dùng `orderBy("rating")` trên server.** Firestore bỏ qua document thiếu trường được sắp xếp, nên sân chưa có `rating` sẽ biến mất. Kết quả vẫn được sắp xếp theo rating ở client như trước. Các truy vấn chỉ còn điều kiện `==`, được phục vụ bằng index đơn trường, **không cần composite index**.
- Sân dùng slot mặc định không còn đọc `timeSlots`, nên mỗi sân bớt một lần đọc khi tìm sân trống.
- [firestore.rules](../firestore.rules): sân chưa được duyệt hoặc không ở trạng thái `available` chỉ có admin hoặc chủ sân đó đọc được (cả document lẫn `timeSlots`/`availability`). Sân cũ thiếu `moderationStatus` được coi là `approved`, khớp với `Pitch.getEffectiveModerationStatus()` và rules đặt sân.
- Sửa chuỗi lỗi tiếng Việt bị sai encoding trong `AvailabilityRepository`.

## Dữ liệu cũ

Điều kiện `where('moderationStatus', '==', 'approved')` không khớp với document **không có** trường này. Script [backfill_pitch_discovery](../backend/tools/backfill_pitch_discovery.py) bổ sung `moderationStatus: 'approved'` và `rating: 0` cho những sân còn thiếu. Script chỉ thêm trường bị thiếu và không bao giờ đổi giá trị đang có.

## Thứ tự triển khai

Rules mới từ chối truy vấn `pitches` không có bộ lọc (bản Android cũ), còn bản Android mới cần dữ liệu đã backfill. Vì vậy cần làm theo thứ tự:

1. Backfill dữ liệu (chạy thử trước, sau đó mới ghi):
   ```powershell
   cd backend
   python -m tools.backfill_pitch_discovery --project androidbookingfootballai
   python -m tools.backfill_pitch_discovery --project androidbookingfootballai --apply
   ```
2. Phát hành bản Android mới. Truy vấn mới vẫn chạy được với rules cũ.
3. Khi không còn người dùng bản cũ: `firebase deploy --only firestore:rules`.

Index mới trong `firestore.indexes.json` không bắt buộc nữa. Có thể deploy hoặc bỏ qua.

## Kiểm thử

- `tests/firestore`: `npm test` cho kết quả 70/70. Test mới kiểm tra sân cũ đọc được, sân `pending` bị ẩn với khách và chủ sân khác, và truy vấn khám phá sân được rules chấp nhận, chỉ trả sân đã duyệt.
- `backend`: `python -m unittest discover -s tests`, có thêm test cho script backfill.
