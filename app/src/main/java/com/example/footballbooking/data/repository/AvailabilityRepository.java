package com.example.footballbooking.data.repository;

import androidx.annotation.NonNull;

import com.example.footballbooking.data.model.Pitch;
import com.example.footballbooking.data.model.TimeSlot;
import com.example.footballbooking.utils.Constants;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

/** Loads bookable pitches that are free for one fixed 90-minute slot. */
public class AvailabilityRepository {

    /** Kích thước một trang khi quét danh sách sân. */
    private static final int PAGE_SIZE = 200;
    /** Giới hạn an toàn: tối đa 10 trang (2.000 sân) cho một lần tìm. */
    private static final int MAX_PAGES = 10;

    private final FirebaseFirestore db = FirebaseFirestore.getInstance();

    public Task<List<Pitch>> findAvailablePitches(String date, TimeSlot targetSlot) {
        if (date == null || targetSlot == null || targetSlot.getSlotId() == null) {
            return Tasks.forException(new IllegalArgumentException("Ngày hoặc slot không hợp lệ"));
        }

        return loadDiscoverablePitches(null, new ArrayList<>(), 0)
                .continueWithTask(task -> {
                    if (!task.isSuccessful()) {
                        Exception error = task.getException();
                        throw error != null ? error : new IllegalStateException("Không tải được danh sách sân");
                    }

                    List<Task<Pitch>> checks = new ArrayList<>();
                    for (DocumentSnapshot document : task.getResult()) {
                        Pitch pitch = document.toObject(Pitch.class);
                        if (pitch == null) continue;
                        if (pitch.getPitchId() == null || pitch.getPitchId().trim().isEmpty()) {
                            pitch.setPitchId(document.getId());
                        }
                        checks.add(checkPitch(date, targetSlot, pitch));
                    }

                    return Tasks.whenAllSuccess(checks).continueWith(completed -> {
                        List<Pitch> available = new ArrayList<>();
                        for (Object value : completed.getResult()) {
                            if (value instanceof Pitch) available.add((Pitch) value);
                        }
                        available.sort(Comparator.comparing(Pitch::getRating).reversed());
                        return available;
                    });
                });
    }

    /**
     * Quét các sân đang mở và đã duyệt theo từng trang PAGE_SIZE (startAfter theo
     * ID document — thứ tự mặc định, không cần composite index). Một limit cố định
     * sẽ âm thầm bỏ sót sân khi có nhiều hơn PAGE_SIZE sân; phân trang thì không,
     * và số lượt đọc vẫn bằng đúng số sân khớp điều kiện.
     * Không orderBy("rating") trên server: Firestore loại document thiếu rating.
     */
    private Task<List<DocumentSnapshot>> loadDiscoverablePitches(
            DocumentSnapshot after, List<DocumentSnapshot> collected, int page) {
        Query query = db.collection(Constants.COL_PITCHES)
                .whereEqualTo("status", Constants.PITCH_AVAILABLE)
                .whereEqualTo("moderationStatus", Constants.PITCH_MODERATION_APPROVED)
                .limit(PAGE_SIZE);
        if (after != null) query = query.startAfter(after);
        return query.get().continueWithTask(task -> {
            if (!task.isSuccessful()) {
                Exception error = task.getException();
                throw error != null ? error : new IllegalStateException("Không tải được danh sách sân");
            }
            List<DocumentSnapshot> documents = task.getResult().getDocuments();
            collected.addAll(documents);
            if (documents.size() < PAGE_SIZE || page + 1 >= MAX_PAGES) {
                return Tasks.forResult(collected);
            }
            return loadDiscoverablePitches(documents.get(documents.size() - 1), collected, page + 1);
        });
    }

    private Task<Pitch> checkPitch(String date, TimeSlot targetSlot, Pitch pitch) {
        if (pitch.getBookingPolicyVersion() != 2 || !pitch.isApprovedForDiscovery()) {
            return Tasks.forResult(null);
        }

        Task<DocumentSnapshot> availability = db.collection(Constants.COL_PITCHES)
                .document(pitch.getPitchId())
                .collection(Constants.SUB_AVAILABILITY)
                .document(date)
                .get();

        // The fixed 90-minute policy already defines the default slots. Avoid
        // one extra Firestore read per pitch when the pitch uses those slots.
        if (pitch.getUseDefaultSlots()) {
            // Vẫn phải xác nhận slot cần tìm thuộc lịch mặc định (kiểm tra trong bộ nhớ).
            if (!isDefaultSlot(targetSlot)) return Tasks.forResult(null);
            return availability.continueWith(task -> {
                if (!task.isSuccessful()) {
                    Exception error = task.getException();
                    throw error != null ? error
                            : new IllegalStateException("Không tải được trạng thái sân");
                }
                DocumentSnapshot availabilityDocument = task.getResult();
                if (isPast(date, targetSlot.getStartTime())
                        || isOccupied(availabilityDocument, targetSlot)) return null;
                return pitch;
            });
        }

        Task<QuerySnapshot> configuredSlots = db.collection(Constants.COL_PITCHES)
                .document(pitch.getPitchId())
                .collection(Constants.SUB_TIME_SLOTS)
                .limit(20)
                .get();

        return Tasks.whenAllSuccess(configuredSlots, availability).continueWith(task -> {
            List<Object> values = task.getResult();
            QuerySnapshot slotsSnapshot = (QuerySnapshot) values.get(0);
            DocumentSnapshot availabilityDocument = (DocumentSnapshot) values.get(1);

            if (!hasFixedSlot(slotsSnapshot, pitch, targetSlot)) return null;
            if (isPast(date, targetSlot.getStartTime())) return null;
            if (isOccupied(availabilityDocument, targetSlot)) return null;
            return pitch;
        });
    }

    private static boolean isDefaultSlot(TimeSlot target) {
        for (TimeSlot slot : BookingRepository.getDefaultTimeSlots()) {
            if (slot.isActive()
                    && slot.getSlotId().equals(target.getSlotId())
                    && slot.getStartTime().equals(target.getStartTime())
                    && slot.getEndTime().equals(target.getEndTime())) {
                return true;
            }
        }
        return false;
    }

    private boolean hasFixedSlot(QuerySnapshot snapshot, Pitch pitch, TimeSlot target) {
        if (snapshot == null || snapshot.isEmpty()) {
            return pitch.getUseDefaultSlots();
        }
        for (DocumentSnapshot document : snapshot.getDocuments()) {
            Boolean active = document.getBoolean("isActive");
            String start = document.getString("startTime");
            String end = document.getString("endTime");
            if (Boolean.TRUE.equals(active)
                    && target.getSlotId().equals(document.getId())
                    && target.getStartTime().equals(start)
                    && target.getEndTime().equals(end)) {
                return true;
            }
        }
        return false;
    }

    private boolean isOccupied(DocumentSnapshot availability, TimeSlot target) {
        if (availability == null || !availability.exists()) return false;
        Object rawSlots = availability.get("slots");
        if (!(rawSlots instanceof Map)) return false;

        Map<?, ?> slots = (Map<?, ?>) rawSlots;
        Object rawState = slots.get(target.getSlotId());
        if (!(rawState instanceof Map)) return false;
        Object status = ((Map<?, ?>) rawState).get("status");
        if (status == null) return false;
        String normalized = String.valueOf(status).trim().toLowerCase(Locale.ROOT);
        return normalized.equals("pending")
                || normalized.equals("reserved")
                || normalized.equals("booked")
                || normalized.equals("held")
                || normalized.equals("occupied");
    }

    private boolean isPast(String date, String startTime) {
        TimeZone zone = TimeZone.getTimeZone("Asia/Ho_Chi_Minh");
        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm", Locale.US);
        dateFormat.setTimeZone(zone);
        timeFormat.setTimeZone(zone);

        Date now = new Date();
        String today = dateFormat.format(now);
        if (date.compareTo(today) < 0) return true;
        return date.equals(today) && startTime != null
                && startTime.compareTo(timeFormat.format(now)) <= 0;
    }
}
