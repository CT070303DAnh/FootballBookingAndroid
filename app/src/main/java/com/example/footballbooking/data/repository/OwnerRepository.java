package com.example.footballbooking.data.repository;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.net.Uri;
import androidx.annotation.Nullable;
import androidx.lifecycle.MutableLiveData;

import com.example.footballbooking.data.model.Booking;
import com.example.footballbooking.data.model.Pitch;
import com.example.footballbooking.data.model.PitchVerification;
import com.example.footballbooking.utils.Constants;
import com.example.footballbooking.utils.Resource;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.WriteBatch;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageMetadata;
import com.google.firebase.storage.StorageReference;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * OwnerRepository — Nghiệp vụ dành riêng cho Chủ sân (Owner).
 *
 * NGUYÊN TẮC PHÂN QUYỀN:
 * - Owner chỉ THẤY và THAO TÁC sân có ownerId == uid của mình.
 * - Firestore Security Rules sẽ enforce điều này ở server-side.
 * - Client-side: tất cả query đều có .whereEqualTo("ownerId", uid).
 *
 * KHÁC BIỆT SO VỚI AdminRepository:
 * - Admin: xem TẤT CẢ sân / đơn.
 * - Owner: chỉ xem SÂN CỦA MÌNH và đơn đặt TRÊN SÂN ĐÓ.
 */
public class OwnerRepository {

    private final FirebaseFirestore mDb;
    private final FirebaseStorage   mStorage;

    private ListenerRegistration pitchListener;
    private ListenerRegistration bookingListener;

    private static OwnerRepository instance;

    private OwnerRepository() {
        mDb      = FirebaseFirestore.getInstance();
        mStorage = FirebaseStorage.getInstance();
    }

    public static synchronized OwnerRepository getInstance() {
        if (instance == null) instance = new OwnerRepository();
        return instance;
    }

    // ============================================================
    // PITCH MANAGEMENT — chỉ sân của owner này
    // ============================================================

    /**
     * Lắng nghe realtime sân của owner hiện tại.
     * @param ownerId  UID của owner đang đăng nhập
     */
    public void getMyPitches(String ownerId,
                             MutableLiveData<Resource<List<Pitch>>> result) {
        result.setValue(Resource.loading(null));
        detachPitchListener();

        pitchListener = mDb.collection(Constants.COL_PITCHES)
                .whereEqualTo("ownerId", ownerId)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(200)
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null) {
                        result.setValue(Resource.error(error.getMessage(), null));
                        return;
                    }
                    result.setValue(Resource.success(
                            snapshots != null ? snapshots.toObjects(Pitch.class) : null));
                });
    }

    private static final long MAX_IMAGE_BYTES = 5L * 1024 * 1024;

    /**
     * Tạo sân mới (legacy — không khuyến khích bỏ qua ảnh xác minh).
     */
    public void createMyPitch(Pitch pitch, String ownerId, String ownerName, String ownerPhone,
                              MutableLiveData<Resource<Pitch>> result) {
        result.setValue(Resource.loading(null));

        String pitchId = mDb.collection(Constants.COL_PITCHES).document().getId();
        pitch.setPitchId(pitchId);
        pitch.setOwnerId(ownerId);
        pitch.setOwnerName(ownerName);
        pitch.setOwnerPhone(ownerPhone);
        pitch.setStatus(Constants.PITCH_AVAILABLE);
        pitch.setModerationStatus(Constants.PITCH_MODERATION_PENDING);
        pitch.setModerationReason("");
        pitch.setModerationBy("");
        pitch.setRating(0f);
        pitch.setTotalReviews(0);

        mDb.collection(Constants.COL_PITCHES).document(pitchId).set(pitch)
                .addOnSuccessListener(v -> result.setValue(Resource.success(pitch)))
                .addOnFailureListener(e -> result.setValue(
                        Resource.error("Tạo sân thất bại: " + e.getMessage(), null)));
    }

    /**
     * Tạo sân mới KÈM 4 ảnh xác minh chống giả mạo:
     * 1. Ảnh chụp thực tế sân -> pitches/{pitchId}/...
     * 2. CCCD mặt trước, CCCD mặt sau, Giấy tờ đăng ký sân -> pitch_verification/{pitchId}/...
     * URL nhạy cảm lưu riêng ở pitch_verifications/{pitchId} (chỉ Owner sân đó & Admin đọc).
     */
    public void createMyPitchWithVerification(
            Context context,
            Pitch pitch,
            String ownerId,
            String ownerName,
            String ownerPhone,
            Uri cccdFrontUri,
            Uri cccdBackUri,
            Uri legalDocUri,
            Uri pitchPhotoUri,
            MutableLiveData<Resource<Pitch>> result) {
        String err = validateAllVerificationImages(context, cccdFrontUri, cccdBackUri, legalDocUri, pitchPhotoUri);
        if (err != null) {
            result.setValue(Resource.error(err, null));
            return;
        }
        result.setValue(Resource.loading(null));

        String pitchId = mDb.collection(Constants.COL_PITCHES).document().getId();
        pitch.setPitchId(pitchId);
        pitch.setOwnerId(ownerId);
        pitch.setOwnerName(ownerName);
        pitch.setOwnerPhone(ownerPhone);
        pitch.setStatus(Constants.PITCH_AVAILABLE);
        pitch.setModerationStatus(Constants.PITCH_MODERATION_PENDING);
        pitch.setModerationReason("");
        pitch.setModerationBy("");
        pitch.setRating(0f);
        pitch.setTotalReviews(0);
        pitch.setHasVerificationDocs(false);
        pitch.setImageUrls(new java.util.ArrayList<>());

        mDb.collection(Constants.COL_PITCHES).document(pitchId).set(pitch)
                .addOnFailureListener(e -> result.setValue(
                        Resource.error("Tạo sân thất bại: " + e.getMessage(), null)))
                .addOnSuccessListener(unused -> {
                    Task<String> tPitch = uploadImage(context, "pitches/" + pitchId + "/pitch_" + UUID.randomUUID() + ".jpg", pitchPhotoUri);
                    Task<String> tFront = uploadImage(context, "pitch_verification/" + pitchId + "/cccd_front_" + UUID.randomUUID() + ".jpg", cccdFrontUri);
                    Task<String> tBack = uploadImage(context, "pitch_verification/" + pitchId + "/cccd_back_" + UUID.randomUUID() + ".jpg", cccdBackUri);
                    Task<String> tLegal = uploadImage(context, "pitch_verification/" + pitchId + "/legal_doc_" + UUID.randomUUID() + ".jpg", legalDocUri);

                    Tasks.whenAllSuccess(tPitch, tFront, tBack, tLegal)
                            .addOnFailureListener(e -> result.setValue(
                                    Resource.error("Tải ảnh xác minh thất bại: " + e.getMessage()
                                            + ". Bạn có thể bấm Lưu lại để thử tải tiếp.", pitch)))
                            .addOnSuccessListener(urls -> {
                                String pitchUrl = String.valueOf(urls.get(0));
                                String frontUrl = String.valueOf(urls.get(1));
                                String backUrl = String.valueOf(urls.get(2));
                                String legalUrl = String.valueOf(urls.get(3));

                                WriteBatch batch = mDb.batch();
                                Map<String, Object> verification = new HashMap<>();
                                verification.put("pitchId", pitchId);
                                verification.put("ownerId", ownerId);
                                verification.put("cccdFrontUrl", frontUrl);
                                verification.put("cccdBackUrl", backUrl);
                                verification.put("legalDocUrl", legalUrl);
                                verification.put("updatedAt", FieldValue.serverTimestamp());
                                batch.set(mDb.collection(Constants.COL_PITCH_VERIFICATIONS).document(pitchId), verification);

                                List<String> imageUrls = java.util.Collections.singletonList(pitchUrl);
                                Map<String, Object> pitchPatch = new HashMap<>();
                                pitchPatch.put("imageUrls", imageUrls);
                                pitchPatch.put("hasVerificationDocs", true);
                                pitchPatch.put("updatedAt", FieldValue.serverTimestamp());
                                batch.update(mDb.collection(Constants.COL_PITCHES).document(pitchId), pitchPatch);

                                batch.commit()
                                        .addOnSuccessListener(done -> {
                                            pitch.setImageUrls(new java.util.ArrayList<>(imageUrls));
                                            pitch.setHasVerificationDocs(true);
                                            result.setValue(Resource.success(pitch));
                                        })
                                        .addOnFailureListener(e -> result.setValue(
                                                Resource.error("Lưu hồ sơ xác minh thất bại: " + e.getMessage(), pitch)));
                            });
                });
    }

    public void loadPitchVerification(String pitchId, MutableLiveData<Resource<PitchVerification>> result) {
        if (pitchId == null || pitchId.trim().isEmpty()) {
            result.setValue(Resource.error("ID sân không hợp lệ", null));
            return;
        }
        result.setValue(Resource.loading(null));
        mDb.collection(Constants.COL_PITCH_VERIFICATIONS).document(pitchId).get()
                .addOnSuccessListener(snap -> {
                    PitchVerification data = snap.exists() ? snap.toObject(PitchVerification.class) : null;
                    result.setValue(Resource.success(data));
                })
                .addOnFailureListener(e -> result.setValue(Resource.error(e.getMessage(), null)));
    }

    public void updateMyPitchWithVerification(
            Context context,
            Pitch pitch,
            String ownerId,
            @Nullable Uri newCccdFrontUri,
            @Nullable Uri newCccdBackUri,
            @Nullable Uri newLegalDocUri,
            @Nullable Uri newPitchPhotoUri,
            @Nullable PitchVerification existingVerification,
            MutableLiveData<Resource<Boolean>> result) {
        if (pitch == null || pitch.getPitchId() == null) {
            result.setValue(Resource.error("Dữ liệu sân không hợp lệ", false));
            return;
        }
        if (!ownerId.equals(pitch.getOwnerId())) {
            result.setValue(Resource.error("Không có quyền chỉnh sửa sân này", false));
            return;
        }
        Uri[] picks = {newCccdFrontUri, newCccdBackUri, newLegalDocUri, newPitchPhotoUri};
        String[] labels = {"Ảnh CCCD mặt trước", "Ảnh CCCD mặt sau", "Giấy tờ sân", "Ảnh thực tế sân"};
        for (int i = 0; i < picks.length; i++) {
            if (picks[i] != null) {
                String err = validateSingleImage(context, picks[i], labels[i]);
                if (err != null) {
                    result.setValue(Resource.error(err, false));
                    return;
                }
            }
        }
        result.setValue(Resource.loading(null));

        String pitchId = pitch.getPitchId();
        String existingFront = existingVerification != null ? existingVerification.getCccdFrontUrl() : null;
        String existingBack = existingVerification != null ? existingVerification.getCccdBackUrl() : null;
        String existingLegal = existingVerification != null ? existingVerification.getLegalDocUrl() : null;
        String existingPitchImg = (pitch.getImageUrls() != null && !pitch.getImageUrls().isEmpty())
                ? pitch.getImageUrls().get(0) : null;

        Task<String> tPitch = newPitchPhotoUri != null
                ? uploadImage(context, "pitches/" + pitchId + "/pitch_" + UUID.randomUUID() + ".jpg", newPitchPhotoUri)
                : Tasks.forResult(existingPitchImg);
        Task<String> tFront = newCccdFrontUri != null
                ? uploadImage(context, "pitch_verification/" + pitchId + "/cccd_front_" + UUID.randomUUID() + ".jpg", newCccdFrontUri)
                : Tasks.forResult(existingFront);
        Task<String> tBack = newCccdBackUri != null
                ? uploadImage(context, "pitch_verification/" + pitchId + "/cccd_back_" + UUID.randomUUID() + ".jpg", newCccdBackUri)
                : Tasks.forResult(existingBack);
        Task<String> tLegal = newLegalDocUri != null
                ? uploadImage(context, "pitch_verification/" + pitchId + "/legal_doc_" + UUID.randomUUID() + ".jpg", newLegalDocUri)
                : Tasks.forResult(existingLegal);

        Tasks.whenAllSuccess(tPitch, tFront, tBack, tLegal)
                .addOnFailureListener(e -> result.setValue(
                        Resource.error("Tải ảnh lên thất bại: " + e.getMessage(), false)))
                .addOnSuccessListener(urls -> {
                    String pitchUrl = urls.get(0) != null ? String.valueOf(urls.get(0)) : null;
                    String frontUrl = urls.get(1) != null ? String.valueOf(urls.get(1)) : null;
                    String backUrl = urls.get(2) != null ? String.valueOf(urls.get(2)) : null;
                    String legalUrl = urls.get(3) != null ? String.valueOf(urls.get(3)) : null;

                    if (pitchUrl == null || frontUrl == null || backUrl == null || legalUrl == null) {
                        result.setValue(Resource.error(
                                "Vui lòng cung cấp đủ 4 ảnh xác minh (2 mặt CCCD, giấy tờ sân, ảnh thực tế sân)", false));
                        return;
                    }

                    List<String> updatedImages = new java.util.ArrayList<>();
                    updatedImages.add(pitchUrl);
                    if (pitch.getImageUrls() != null) {
                        for (int i = 1; i < pitch.getImageUrls().size(); i++) {
                            updatedImages.add(pitch.getImageUrls().get(i));
                        }
                    }

                    WriteBatch batch = mDb.batch();
                    Map<String, Object> verification = new HashMap<>();
                    verification.put("pitchId", pitchId);
                    verification.put("ownerId", ownerId);
                    verification.put("cccdFrontUrl", frontUrl);
                    verification.put("cccdBackUrl", backUrl);
                    verification.put("legalDocUrl", legalUrl);
                    verification.put("updatedAt", FieldValue.serverTimestamp());
                    batch.set(mDb.collection(Constants.COL_PITCH_VERIFICATIONS).document(pitchId), verification);

                    Map<String, Object> updates = new HashMap<>();
                    updates.put("name", pitch.getName());
                    updates.put("description", pitch.getDescription() == null ? "" : pitch.getDescription());
                    updates.put("type", pitch.getType());
                    updates.put("status", pitch.getStatus());
                    updates.put("address", pitch.getAddress());
                    updates.put("location", pitch.getLocation());
                    updates.put("imageUrls", updatedImages);
                    updates.put("amenities", pitch.getAmenities() == null ? java.util.Collections.emptyList() : pitch.getAmenities());
                    updates.put("basePrice", pitch.getBasePrice());
                    updates.put("ownerName", pitch.getOwnerName() == null ? "" : pitch.getOwnerName());
                    updates.put("ownerPhone", pitch.getOwnerPhone() == null ? "" : pitch.getOwnerPhone());
                    updates.put("hasVerificationDocs", true);
                    updates.put("updatedAt", FieldValue.serverTimestamp());
                    batch.update(mDb.collection(Constants.COL_PITCHES).document(pitchId), updates);

                    batch.commit()
                            .addOnSuccessListener(v -> result.setValue(Resource.success(true)))
                            .addOnFailureListener(e -> result.setValue(Resource.error(e.getMessage(), false)));
                });
    }

    private String validateAllVerificationImages(Context context, Uri cccdFront, Uri cccdBack,
                                                 Uri legalDoc, Uri pitchPhoto) {
        if (cccdFront == null) return "Vui lòng chọn ảnh CCCD mặt trước";
        if (cccdBack == null) return "Vui lòng chọn ảnh CCCD mặt sau";
        if (legalDoc == null) return "Vui lòng chọn ảnh giấy tờ đăng ký sân";
        if (pitchPhoto == null) return "Vui lòng chọn ảnh chụp thực tế sân bóng";
        String e;
        if ((e = validateSingleImage(context, cccdFront, "Ảnh CCCD mặt trước")) != null) return e;
        if ((e = validateSingleImage(context, cccdBack, "Ảnh CCCD mặt sau")) != null) return e;
        if ((e = validateSingleImage(context, legalDoc, "Ảnh giấy tờ sân")) != null) return e;
        return validateSingleImage(context, pitchPhoto, "Ảnh thực tế sân");
    }

    @Nullable
    private String validateSingleImage(Context context, Uri uri, String label) {
        if (context == null || uri == null) return label + " không hợp lệ";
        String mime = context.getContentResolver().getType(uri);
        if (mime != null && !mime.startsWith("image/")) {
            return label + " phải là tệp hình ảnh";
        }
        try (AssetFileDescriptor afd = context.getContentResolver().openAssetFileDescriptor(uri, "r")) {
            if (afd != null && afd.getLength() > 0 && afd.getLength() >= MAX_IMAGE_BYTES) {
                return label + " vượt quá 5 MB";
            }
        } catch (Exception ignored) {
            // Let Firebase Storage rules check exact stream size if length is unavailable.
        }
        return null;
    }

    private Task<String> uploadImage(Context context, String storagePath, Uri uri) {
        StorageReference ref = mStorage.getReference().child(storagePath);
        String mime = context != null ? context.getContentResolver().getType(uri) : null;
        StorageMetadata metadata = new StorageMetadata.Builder()
                .setContentType(mime != null && mime.startsWith("image/") ? mime : "image/jpeg")
                .build();
        return ref.putFile(uri, metadata)
                .continueWithTask(task -> {
                    if (!task.isSuccessful()) {
                        throw task.getException() != null
                                ? task.getException()
                                : new IllegalStateException("Upload thất bại");
                    }
                    return ref.getDownloadUrl();
                })
                .continueWith(task -> {
                    if (!task.isSuccessful() || task.getResult() == null) {
                        throw task.getException() != null
                                ? task.getException()
                                : new IllegalStateException("Không lấy được URL ảnh");
                    }
                    return task.getResult().toString();
                });
    }

    /**
     * Cập nhật thông tin sân — kiểm tra ownerId trước khi cho phép.
     */
    public void updateMyPitch(Pitch pitch, String ownerId,
                              MutableLiveData<Resource<Boolean>> result) {
        if (pitch == null || pitch.getPitchId() == null) {
            result.setValue(Resource.error("Dữ liệu sân không hợp lệ", false));
            return;
        }
        if (!ownerId.equals(pitch.getOwnerId())) {
            result.setValue(Resource.error("Không có quyền chỉnh sửa sân này", false));
            return;
        }
        result.setValue(Resource.loading(null));
        // Chỉ gửi các trường owner được phép sửa; không ghi đè moderationStatus
        // hoặc các trường rating/chính sách bằng dữ liệu cũ trong client.
        Map<String, Object> updates = new HashMap<>();
        updates.put("name", pitch.getName());
        updates.put("description", pitch.getDescription() == null ? "" : pitch.getDescription());
        updates.put("type", pitch.getType());
        updates.put("status", pitch.getStatus());
        updates.put("address", pitch.getAddress());
        updates.put("location", pitch.getLocation());
        updates.put("imageUrls", pitch.getImageUrls() == null ? java.util.Collections.emptyList() : pitch.getImageUrls());
        updates.put("amenities", pitch.getAmenities() == null ? java.util.Collections.emptyList() : pitch.getAmenities());
        updates.put("basePrice", pitch.getBasePrice());
        updates.put("ownerName", pitch.getOwnerName() == null ? "" : pitch.getOwnerName());
        updates.put("ownerPhone", pitch.getOwnerPhone() == null ? "" : pitch.getOwnerPhone());
        updates.put("updatedAt", FieldValue.serverTimestamp());
        mDb.collection(Constants.COL_PITCHES).document(pitch.getPitchId())
                .update(updates)
                .addOnSuccessListener(v -> result.setValue(Resource.success(true)))
                .addOnFailureListener(e -> result.setValue(
                        Resource.error(e.getMessage(), false)));
    }

    /**
     * Đóng sân (soft delete) — chỉ chủ sân mới được phép.
     */
    public void closeMyPitch(String pitchId, String ownerId,
                             MutableLiveData<Resource<Boolean>> result) {
        if (pitchId == null) {
            result.setValue(Resource.error("ID sân không hợp lệ", false));
            return;
        }
        // Verify ownership trước
        mDb.collection(Constants.COL_PITCHES).document(pitchId).get()
                .addOnSuccessListener(doc -> {
                    if (!doc.exists() || !ownerId.equals(doc.getString("ownerId"))) {
                        result.setValue(Resource.error("Không có quyền thao tác", false));
                        return;
                    }
                    doc.getReference().update("status", Constants.PITCH_CLOSED,
                                    "updatedAt", FieldValue.serverTimestamp())
                            .addOnSuccessListener(v -> result.setValue(Resource.success(true)))
                            .addOnFailureListener(e -> result.setValue(
                                    Resource.error(e.getMessage(), false)));
                })
                .addOnFailureListener(e -> result.setValue(
                        Resource.error(e.getMessage(), false)));
    }

    /**
     * Upload ảnh sân — giống AdminRepository.
     */
    public void uploadPitchImage(String pitchId, android.net.Uri imageUri,
                                 MutableLiveData<Resource<String>> result) {
        if (pitchId == null) {
            result.setValue(Resource.error("ID sân không hợp lệ", null));
            return;
        }
        result.setValue(Resource.loading(null));
        String fileName = UUID.randomUUID() + ".jpg";
        StorageReference ref = mStorage.getReference()
                .child("pitches").child(pitchId).child(fileName);

        ref.putFile(imageUri)
                .addOnSuccessListener(task -> ref.getDownloadUrl()
                        .addOnSuccessListener(uri -> {
                            // Append URL vào imageUrls của pitch
                            Map<String, Object> update = new HashMap<>();
                            update.put("imageUrls",
                                    com.google.firebase.firestore.FieldValue.arrayUnion(uri.toString()));
                            update.put("updatedAt", FieldValue.serverTimestamp());
                            mDb.collection(Constants.COL_PITCHES).document(pitchId)
                                    .update(update)
                                    .addOnSuccessListener(v -> result.setValue(
                                            Resource.success(uri.toString())))
                                    .addOnFailureListener(e -> result.setValue(
                                            Resource.error("Không thể cập nhật ảnh sân", null)));
                        })
                        .addOnFailureListener(e -> result.setValue(
                                Resource.error("Không thể lấy URL ảnh", null))))
                .addOnFailureListener(e -> result.setValue(
                        Resource.error("Upload ảnh thất bại", null)));
    }

    // ============================================================
    // BOOKING MANAGEMENT — đơn trên sân của owner
    // ============================================================

    /**
     * Lắng nghe realtime TẤT CẢ đơn đặt sân trên các sân của owner.
     * Query: bookings WHERE pitchOwnerId == ownerId (cần denormalize field này).
     */
    public void getBookingsForMyPitches(String ownerId,
                                        MutableLiveData<Resource<List<Booking>>> result) {
        result.setValue(Resource.loading(null));
        detachBookingListener();

        bookingListener = mDb.collection(Constants.COL_BOOKINGS)
                .whereEqualTo("pitchOwnerId", ownerId)  // field denormalized trong Booking
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(200)
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null) {
                        result.setValue(Resource.error(error.getMessage(), null));
                        return;
                    }
                    result.setValue(Resource.success(
                            snapshots != null ? snapshots.toObjects(Booking.class) : null));
                });
    }

    /**
     * DUYỆT đơn đặt sân — giống Admin nhưng owner chỉ duyệt sân của mình.
     */
    public void approveBooking(Booking booking, String ownerId,
                               MutableLiveData<Resource<Boolean>> result) {
        if (booking == null || booking.getBookingId() == null || booking.getPitchId() == null || booking.getBookingDate() == null) {
            result.setValue(Resource.error("Dữ liệu đơn hàng không hợp lệ", false));
            return;
        }
        if (!ownerId.equals(booking.getPitchOwnerId())) {
            result.setValue(Resource.error("Không có quyền duyệt đơn này", false));
            return;
        }
        result.setValue(Resource.loading(null));

        BookingRepository.getInstance().transitionBooking(booking.getBookingId(), Constants.STATUS_APPROVED, null)
                .addOnSuccessListener(v -> result.setValue(Resource.success(true)))
                .addOnFailureListener(e -> result.setValue(Resource.error("Duyệt thất bại: " + e.getMessage(), false)));
    }

    /**
     * TỪ CHỐI đơn đặt sân.
     */
    public void rejectBooking(Booking booking, String reason, String ownerId,
                              MutableLiveData<Resource<Boolean>> result) {
        if (booking == null || booking.getBookingId() == null) {
            result.setValue(Resource.error("Dữ liệu đơn hàng không hợp lệ", false));
            return;
        }
        if (!ownerId.equals(booking.getPitchOwnerId())) {
            result.setValue(Resource.error("Không có quyền từ chối đơn này", false));
            return;
        }
        result.setValue(Resource.loading(null));

        BookingRepository.getInstance().transitionBooking(booking.getBookingId(), Constants.STATUS_REJECTED, reason)
                .addOnSuccessListener(v -> result.setValue(Resource.success(true)))
                .addOnFailureListener(e -> result.setValue(Resource.error("Từ chối thất bại: " + e.getMessage(), false)));
    }

    /**
     * Cập nhật match status (Chủ sân cũng có thể làm điều này).
     */
    public void updateMatchStatus(String bookingId, String matchStatus,
                                  MutableLiveData<Resource<Boolean>> result) {
        if (bookingId == null) {
            result.setValue(Resource.error("ID đơn hàng không hợp lệ", false));
            return;
        }
        mDb.collection(Constants.COL_BOOKINGS).document(bookingId)
                .update("matchStatus", matchStatus)
                .addOnSuccessListener(v -> result.setValue(Resource.success(true)))
                .addOnFailureListener(e -> result.setValue(Resource.error(e.getMessage(), false)));
    }

    public void confirmCashPayment(Booking booking, String ownerId,
                                   MutableLiveData<Resource<Boolean>> result) {
        confirmCashPayment(booking, ownerId, null, result);
    }

    /** Xác nhận đã nhận tiền mặt tại sân (hỗ trợ Step-Up JWT từ PIN Argon2id / TOTP). */
    public void confirmCashPayment(Booking booking, String ownerId, String stepUpToken,
                                   MutableLiveData<Resource<Boolean>> result) {
        if (booking == null || booking.getBookingId() == null) {
            result.setValue(Resource.error("Dữ liệu đơn hàng không hợp lệ", false));
            return;
        }
        if (!ownerId.equals(booking.getPitchOwnerId())) {
            result.setValue(Resource.error("Không có quyền thao tác đơn này", false));
            return;
        }
        if (!Constants.METHOD_CASH.equals(booking.getPaymentMethod())
                || !Constants.PAYMENT_UNPAID.equals(booking.getPaymentStatus())) {
            result.setValue(Resource.error("Đơn này không phải thanh toán tiền mặt chưa xác nhận", false));
            return;
        }
        result.setValue(Resource.loading(null));
        // Payment fields are protected by Firestore Rules. Settlement must be
        // performed by the trusted backend, not by a client-side update.
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null || !ownerId.equals(user.getUid())) {
            result.setValue(Resource.error("Phiên đăng nhập chủ sân không hợp lệ", false));
            return;
        }
        user.getIdToken(false).addOnCompleteListener(tokenTask -> {
            if (!tokenTask.isSuccessful() || tokenTask.getResult() == null
                    || tokenTask.getResult().getToken() == null) {
                result.setValue(Resource.error("Không xác thực được chủ sân", false));
                return;
            }
            com.example.footballbooking.data.remote.api.PaymentApi api =
                    com.example.footballbooking.data.remote.RetrofitClient.getInstance().getPaymentApi();
            api.confirmCashPayment(
                    "Bearer " + tokenTask.getResult().getToken(),
                    new com.example.footballbooking.data.remote.api.PaymentApi.CashConfirmRequest(
                            booking.getBookingId(), stepUpToken))
                    .enqueue(new retrofit2.Callback<com.example.footballbooking.data.remote.api.PaymentApi.CashConfirmation>() {
                        @Override
                        public void onResponse(retrofit2.Call<com.example.footballbooking.data.remote.api.PaymentApi.CashConfirmation> call,
                                               retrofit2.Response<com.example.footballbooking.data.remote.api.PaymentApi.CashConfirmation> response) {
                            if (response.isSuccessful() && response.body() != null && response.body().ok) {
                                result.setValue(Resource.success(true));
                            } else {
                                result.setValue(Resource.error(
                                        "Xác nhận thanh toán thất bại (HTTP " + response.code() + ")", false));
                            }
                        }

                        @Override
                        public void onFailure(retrofit2.Call<com.example.footballbooking.data.remote.api.PaymentApi.CashConfirmation> call,
                                              Throwable error) {
                            result.setValue(Resource.error("Không thể kết nối máy chủ thanh toán", false));
                        }
                    });
        });
    }

    /**
     * Lấy booking theo tháng để tính doanh thu — chỉ của sân owner.
     */
    private long reportGeneration;

    public void getMyBookingsByMonth(String ownerId, String yearMonth,
                                     MutableLiveData<Resource<List<Booking>>> result) {
        final long generation = ++reportGeneration;
        result.setValue(Resource.loading(null));
        mDb.collection(Constants.COL_BOOKINGS)
                .whereEqualTo("pitchOwnerId", ownerId)
                .whereGreaterThanOrEqualTo("bookingDate", yearMonth + "-01")
                .whereLessThanOrEqualTo("bookingDate", yearMonth + "-31")
                .get()
                .addOnSuccessListener(snap -> {
                    if (generation == reportGeneration) result.setValue(Resource.success(snap.toObjects(Booking.class)));
                })
                .addOnFailureListener(e -> {
                    if (generation == reportGeneration) result.setValue(Resource.error(e.getMessage(), null));
                });
    }

    // ============================================================
    // CLEANUP
    // ============================================================

    public void detachPitchListener() {
        if (pitchListener != null) { pitchListener.remove(); pitchListener = null; }
    }

    public void detachBookingListener() {
        if (bookingListener != null) { bookingListener.remove(); bookingListener = null; }
    }

    public void detachAll() {
        detachPitchListener();
        detachBookingListener();
    }

    // ============================================================
    // TIME SLOTS & PER-SLOT PRICING MANAGEMENT (via trusted Backend)
    // ============================================================

    public void loadPitchTimeSlots(
            String pitchId,
            MutableLiveData<Resource<com.example.footballbooking.data.remote.api.OwnerPitchApi.TimeSlotsResponse>> result) {
        if (pitchId == null || pitchId.trim().isEmpty()) {
            result.setValue(Resource.error("ID sân không hợp lệ", null));
            return;
        }
        withOwnerBearer(false,
                bearer -> com.example.footballbooking.data.remote.RetrofitClient.getInstance()
                        .getOwnerPitchApi().getTimeSlots(bearer, pitchId),
                result);
    }

    public void savePitchTimeSlots(
            String pitchId,
            List<com.example.footballbooking.data.remote.api.OwnerPitchApi.SlotItemPayload> slots,
            MutableLiveData<Resource<com.example.footballbooking.data.remote.api.OwnerPitchApi.UpdateTimeSlotsResponse>> result) {
        if (pitchId == null || pitchId.trim().isEmpty() || slots == null || slots.isEmpty()) {
            result.setValue(Resource.error("Danh sách khung giờ không hợp lệ", null));
            return;
        }
        com.example.footballbooking.data.remote.api.OwnerPitchApi.UpdateTimeSlotsRequest request =
                new com.example.footballbooking.data.remote.api.OwnerPitchApi.UpdateTimeSlotsRequest(slots);
        withOwnerBearer(false,
                bearer -> com.example.footballbooking.data.remote.RetrofitClient.getInstance()
                        .getOwnerPitchApi().updateTimeSlots(bearer, pitchId, request),
                result);
    }

    private interface OwnerCallFactory<T> {
        retrofit2.Call<T> create(String bearer);
    }

    private <T> void withOwnerBearer(boolean forceRefresh,
                                     OwnerCallFactory<T> factory,
                                     MutableLiveData<Resource<T>> result) {
        if (!forceRefresh) {
            result.setValue(Resource.loading(null));
        }
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            result.setValue(Resource.error("Vui lòng đăng nhập lại", null));
            return;
        }
        user.getIdToken(forceRefresh).addOnCompleteListener(task -> {
            if (!task.isSuccessful() || task.getResult() == null
                    || task.getResult().getToken() == null) {
                result.setValue(Resource.error("Không xác thực được tài khoản chủ sân", null));
                return;
            }
            String bearer = "Bearer " + task.getResult().getToken();
            factory.create(bearer).enqueue(new retrofit2.Callback<T>() {
                @Override
                public void onResponse(retrofit2.Call<T> call, retrofit2.Response<T> response) {
                    if (response.code() == 401 && !forceRefresh) {
                        withOwnerBearer(true, factory, result);
                        return;
                    }
                    if (response.isSuccessful() && response.body() != null) {
                        result.setValue(Resource.success(response.body()));
                        return;
                    }
                    result.setValue(Resource.error(extractErrorDetail(response), null));
                }

                @Override
                public void onFailure(retrofit2.Call<T> call, Throwable t) {
                    result.setValue(Resource.error("Không kết nối được máy chủ: " + t.getMessage(), null));
                }
            });
        });
    }

    private String extractErrorDetail(retrofit2.Response<?> response) {
        String message = "Thao tác thất bại (HTTP " + response.code() + ")";
        if (response.errorBody() != null) {
            try {
                com.google.gson.JsonObject obj = com.google.gson.JsonParser
                        .parseString(response.errorBody().string()).getAsJsonObject();
                if (obj.has("detail") && obj.get("detail").isJsonPrimitive()) {
                    message = obj.get("detail").getAsString();
                }
            } catch (Exception ignored) {
                // Keep safe fallback message.
            }
        }
        return message;
    }
}
