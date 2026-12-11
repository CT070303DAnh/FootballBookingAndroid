package com.example.footballbooking.utils;

import android.location.Location;

import com.example.footballbooking.data.model.Pitch;
import com.example.footballbooking.data.model.WeatherData;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * AiScoringEngine — Thuật toán gợi ý sân thông minh bằng Weighted Scoring.
 *
 * ═══════════════════════════════════════════════════════════
 * CÔNG THỨC TỔNG QUÁT:
 * AI_Score = W_distance × S_distance
 *          + W_weather  × S_weather
 *          + W_rating   × S_rating
 *          + W_history  × S_history
 *
 * Trong đó:
 * - W_* là trọng số (tổng = 1.0, xem Constants.java)
 * - S_* là điểm thành phần, chuẩn hóa về [0.0, 1.0]
 * ═══════════════════════════════════════════════════════════
 *
 * TRỌNG SỐ:
 * ┌────────────────┬──────────┬───────────────────────────────────┐
 * │ Yếu tố        │ Trọng số │ Lý do                             │
 * ├────────────────┼──────────┼───────────────────────────────────┤
 * │ Khoảng cách   │  30%     │ User ưu tiên sân gần nhà          │
 * │ Thời tiết     │  25%     │ Thời tiết ảnh hưởng trải nghiệm   │
 * │ Rating        │  25%     │ Chất lượng sân quan trọng          │
 * │ Lịch sử       │  20%     │ Sân quen → tâm lý thoải mái        │
 * └────────────────┴──────────┴───────────────────────────────────┘
 *
 * TỐI ƯU (xem docs/toi-uu/BAO_CAO_TOI_UU.md):
 * - Top-K bằng min-heap kích thước K: O(n log K) thay vì sắp xếp toàn bộ O(n log n).
 * - Chỉ tạo câu lý giải (StringBuilder + String.format) cho K sân được hiển thị,
 *   không tạo cho mọi sân rồi bỏ đi.
 * - Kiểm tra "mái che" một lần cho mỗi sân thay vì hai lần.
 * - Khoảng cách dùng công thức Haversine thuần Java (không phụ thuộc
 *   android.location), nên đo được bằng unit test trên JVM.
 * Kết quả (thứ tự, điểm) giống hệt bản cũ — được kiểm chứng bằng
 * AiScoringEngineTest.
 */
public class AiScoringEngine {

    /** Bán kính trung bình của Trái Đất (km), theo IUGG. */
    private static final double EARTH_RADIUS_KM = 6371.0088;
    /** Khoảng cách quy ước khi không có GPS hoặc sân không có tọa độ. */
    private static final float UNKNOWN_DISTANCE_KM = 999f;

    /**
     * Kết quả gợi ý cho 1 sân — bao gồm điểm số và lý giải.
     */
    public static class ScoredPitch {
        public final Pitch pitch;
        public final float totalScore;      // [0.0, 1.0]
        public final float distanceScore;   // điểm thành phần
        public final float weatherScore;
        public final float ratingScore;
        public final float historyScore;
        public final float distanceKm;      // khoảng cách thực tế (km)
        public final String recommendation; // Lý giải bằng tiếng Việt

        public ScoredPitch(Pitch pitch, float total, float dist, float weather,
                           float rating, float history, float distanceKm,
                           String recommendation) {
            this.pitch         = pitch;
            this.totalScore    = total;
            this.distanceScore = dist;
            this.weatherScore  = weather;
            this.ratingScore   = rating;
            this.historyScore  = history;
            this.distanceKm    = distanceKm;
            this.recommendation = recommendation;
        }

        /** Điểm % để hiển thị trên UI */
        public int getScorePercent() {
            return Math.round(totalScore * 100);
        }
    }

    /** Điểm trung gian, chưa có câu lý giải. */
    private static final class Candidate {
        final int index;
        final Pitch pitch;
        final float total, dist, weather, rating, history, distKm;
        final int bookCount;
        final boolean cover;

        Candidate(int index, Pitch pitch, float total, float dist, float weather,
                  float rating, float history, float distKm, int bookCount, boolean cover) {
            this.index = index; this.pitch = pitch; this.total = total;
            this.dist = dist; this.weather = weather; this.rating = rating;
            this.history = history; this.distKm = distKm;
            this.bookCount = bookCount; this.cover = cover;
        }
    }

    /** Điểm cao trước; bằng điểm thì giữ thứ tự đầu vào (như Collections.sort ổn định). */
    private static final Comparator<Candidate> BEST_FIRST = (a, b) -> {
        int byScore = Float.compare(b.total, a.total);
        return byScore != 0 ? byScore : Integer.compare(a.index, b.index);
    };

    // ============================================================
    // METHOD CHÍNH
    // ============================================================

    /**
     * Xếp hạng toàn bộ sân (giữ API cũ).
     */
    public static List<ScoredPitch> rankPitches(
            List<Pitch> pitches,
            Location userLocation,
            WeatherData weather,
            Map<String, Integer> bookingHistory) {
        return rankTopPitches(pitches,
                userLocation != null ? userLocation.getLatitude() : null,
                userLocation != null ? userLocation.getLongitude() : null,
                weather, bookingHistory, Integer.MAX_VALUE);
    }

    /**
     * Lấy K sân điểm cao nhất, đã sắp xếp giảm dần theo AI Score.
     *
     * @param pitches         Danh sách sân cần xếp hạng
     * @param userLat         Vĩ độ user (null nếu không có GPS)
     * @param userLng         Kinh độ user (null nếu không có GPS)
     * @param weather         Dữ liệu thời tiết hiện tại (có thể null)
     * @param bookingHistory  Map: pitchId → số lần user đã đặt sân này
     * @param limit           Số sân cần lấy (K)
     */
    public static List<ScoredPitch> rankTopPitches(
            List<Pitch> pitches,
            Double userLat,
            Double userLng,
            WeatherData weather,
            Map<String, Integer> bookingHistory,
            int limit) {

        if (pitches == null || pitches.isEmpty() || limit <= 0) return new ArrayList<>();
        final boolean hasUserLocation = userLat != null && userLng != null;

        // Tính max booking count để chuẩn hóa history score
        int maxBookingCount = 1;
        if (bookingHistory != null && !bookingHistory.isEmpty()) {
            for (int count : bookingHistory.values()) {
                if (count > maxBookingCount) maxBookingCount = count;
            }
        }

        float weatherScore = weather != null ? weather.getWeatherScore() : 0.5f;
        int capacity = Math.min(limit, pitches.size());
        // Min-heap theo BEST_FIRST đảo ngược: đỉnh heap là ứng viên tệ nhất trong top-K.
        PriorityQueue<Candidate> heap = new PriorityQueue<>(capacity + 1, BEST_FIRST.reversed());

        for (int i = 0; i < pitches.size(); i++) {
            Pitch pitch = pitches.get(i);
            // Bỏ qua sân đang bảo trì
            if (Constants.PITCH_MAINTENANCE.equals(pitch.getStatus())) continue;

            // 1. Distance Score
            float distKm = UNKNOWN_DISTANCE_KM;
            if (hasUserLocation && pitch.getLocation() != null) {
                distKm = distanceKm(userLat, userLng,
                        pitch.getLocation().getLatitude(), pitch.getLocation().getLongitude());
            }
            float distScore = calcDistanceScore(distKm, hasUserLocation);

            // 2. Weather Score — sân có mái che được cộng 20%
            boolean cover = hasCover(pitch);
            float adjWeatherScore = cover ? Math.min(1.0f, weatherScore + 0.2f) : weatherScore;

            // 3. Rating Score — chuẩn hóa từ [0-5] → [0-1]
            float ratingScore = pitch.getRating() / 5.0f;

            // 4. History Score — user đã đặt bao nhiêu lần
            int bookCount = 0;
            if (bookingHistory != null && pitch.getPitchId() != null) {
                bookCount = bookingHistory.getOrDefault(pitch.getPitchId(), 0);
            }
            float histScore = maxBookingCount > 0
                    ? (float) bookCount / maxBookingCount : 0f;

            // 5. TỔNG HỢP ĐIỂM với trọng số, clamp [0, 1]
            float totalScore = Constants.WEIGHT_DISTANCE * distScore
                    + Constants.WEIGHT_WEATHER  * adjWeatherScore
                    + Constants.WEIGHT_RATING   * ratingScore
                    + Constants.WEIGHT_HISTORY  * histScore;
            totalScore = Math.max(0f, Math.min(1f, totalScore));

            // Heap đã đủ K: chỉ thay khi điểm cao hơn hẳn ứng viên tệ nhất.
            // (Bằng điểm thì sân xuất hiện trước thắng, giống sắp xếp ổn định.)
            if (heap.size() >= capacity) {
                if (totalScore <= heap.peek().total) continue;
                heap.poll();
            }
            heap.add(new Candidate(i, pitch, totalScore, distScore, adjWeatherScore,
                    ratingScore, histScore, distKm, bookCount, cover));
        }

        List<Candidate> top = new ArrayList<>(heap);
        top.sort(BEST_FIRST);

        // Chỉ tạo câu lý giải cho K sân sẽ hiển thị
        List<ScoredPitch> results = new ArrayList<>(top.size());
        for (Candidate c : top) {
            String recommendation = buildRecommendation(
                    c.pitch, c.distKm, c.weather, c.rating, weather, c.bookCount, c.cover);
            results.add(new ScoredPitch(c.pitch, c.total, c.dist, c.weather,
                    c.rating, c.history, c.distKm, recommendation));
        }
        return results;
    }

    // ============================================================
    // HELPERS
    // ============================================================

    /** Khoảng cách mặt cầu (km) giữa hai tọa độ, công thức Haversine. */
    public static float distanceKm(double lat1, double lng1, double lat2, double lng2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return (float) (2 * EARTH_RADIUS_KM * Math.asin(Math.min(1.0, Math.sqrt(a))));
    }

    /**
     * Chuyển khoảng cách (km) → điểm [0, 1].
     *
     * Logic phi tuyến (dùng hàm mũ):
     * 0 km  → 1.0  (gần nhất, điểm tuyệt đối)
     * 2 km  → 0.82
     * 5 km  → 0.61
     * 10 km → 0.37
     * 20 km → 0.14
     * ≥50 km → ≈ 0.0
     */
    static float calcDistanceScore(float distKm, boolean hasUserLocation) {
        if (!hasUserLocation) return 0.5f; // Không có GPS → điểm trung bình
        // Công thức: score = e^(-0.05 × distance)
        return (float) Math.exp(-0.05 * distKm);
    }

    /** Kiểm tra sân có mái che không */
    static boolean hasCover(Pitch pitch) {
        if (pitch.getAmenities() == null) return false;
        for (String amenity : pitch.getAmenities()) {
            if (amenity != null && amenity.toLowerCase().contains("mái")) return true;
        }
        return false;
    }

    /**
     * Tự động tạo câu lý giải bằng tiếng Việt cho UI.
     * Mỗi sân sẽ có 1 câu giải thích ngắn gọn tại sao được gợi ý.
     */
    private static String buildRecommendation(
            Pitch pitch, float distKm, float weatherScore,
            float ratingScore, WeatherData weather, int bookCount, boolean cover) {

        StringBuilder sb = new StringBuilder();

        // Thời tiết
        if (weather != null) {
            sb.append(weather.getWeatherEmoji()).append(" ")
              .append(weather.getDescription()).append(", ");
        }

        // Khoảng cách
        if (distKm < 1f) {
            sb.append("chỉ ").append(Math.round(distKm * 1000)).append("m từ bạn");
        } else if (distKm < 5f) {
            sb.append(String.format("%.1f km từ bạn", distKm));
        } else {
            sb.append(String.format("%.0f km - hơi xa", distKm));
        }

        // Rating
        if (ratingScore >= 0.9f) {
            sb.append(", ⭐ Rating xuất sắc ").append(pitch.getRating());
        } else if (ratingScore >= 0.7f) {
            sb.append(", ⭐ Rating tốt ").append(pitch.getRating());
        }

        // Lịch sử
        if (bookCount > 0) {
            sb.append(", bạn đã đặt ").append(bookCount).append(" lần");
        }

        // Mái che + thời tiết xấu
        if (cover && weatherScore < 0.5f) {
            sb.append(" 🏠 (có mái che, phù hợp thời tiết này)");
        }

        return sb.toString();
    }
}
