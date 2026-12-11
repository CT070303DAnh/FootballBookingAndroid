package com.example.footballbooking.utils;

import com.example.footballbooking.data.model.Pitch;
import com.example.footballbooking.data.model.WeatherData;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Bản sao thuật toán AI Scoring TRƯỚC khi tối ưu (commit 4e611ce), chỉ dùng làm
 * mốc so sánh trong test/benchmark. Khác biệt duy nhất: khoảng cách lấy từ
 * AiScoringEngine.distanceKm (Haversine) thay cho android.location.Location,
 * vì lớp Location không chạy được trên JVM. Hai bản dùng cùng hàm khoảng cách
 * nên so sánh công bằng.
 *
 * Luồng cũ: tính điểm + tạo câu lý giải cho MỌI sân → sắp xếp toàn bộ
 * → AiViewModel cắt subList(0, 10).
 */
final class LegacyAiScoringEngine {

    private LegacyAiScoringEngine() {}

    static List<AiScoringEngine.ScoredPitch> rankPitches(
            List<Pitch> pitches, Double userLat, Double userLng,
            WeatherData weather, Map<String, Integer> bookingHistory) {

        if (pitches == null || pitches.isEmpty()) return new ArrayList<>();
        boolean hasUser = userLat != null && userLng != null;

        int maxBookingCount = 1;
        if (bookingHistory != null && !bookingHistory.isEmpty()) {
            for (int count : bookingHistory.values()) {
                if (count > maxBookingCount) maxBookingCount = count;
            }
        }

        List<AiScoringEngine.ScoredPitch> results = new ArrayList<>();
        float weatherScore = weather != null ? weather.getWeatherScore() : 0.5f;

        for (Pitch pitch : pitches) {
            if (Constants.PITCH_MAINTENANCE.equals(pitch.getStatus())) continue;

            float distKm = (!hasUser || pitch.getLocation() == null) ? 999f
                    : AiScoringEngine.distanceKm(userLat, userLng,
                    pitch.getLocation().getLatitude(), pitch.getLocation().getLongitude());
            float distScore = !hasUser ? 0.5f : (float) Math.exp(-0.05 * distKm);

            float adjWeatherScore = weatherScore;
            if (hasCover(pitch)) {
                adjWeatherScore = Math.min(1.0f, weatherScore + 0.2f);
            }
            float ratingScore = pitch.getRating() / 5.0f;
            int bookCount = 0;
            if (bookingHistory != null && pitch.getPitchId() != null) {
                bookCount = bookingHistory.getOrDefault(pitch.getPitchId(), 0);
            }
            float histScore = maxBookingCount > 0 ? (float) bookCount / maxBookingCount : 0f;

            float totalScore = Constants.WEIGHT_DISTANCE * distScore
                    + Constants.WEIGHT_WEATHER  * adjWeatherScore
                    + Constants.WEIGHT_RATING   * ratingScore
                    + Constants.WEIGHT_HISTORY  * histScore;
            totalScore = Math.max(0f, Math.min(1f, totalScore));

            String recommendation = buildRecommendation(
                    pitch, distKm, adjWeatherScore, ratingScore, weather, bookCount);

            results.add(new AiScoringEngine.ScoredPitch(pitch, totalScore, distScore,
                    adjWeatherScore, ratingScore, histScore, distKm, recommendation));
        }
        Collections.sort(results, (a, b) -> Float.compare(b.totalScore, a.totalScore));
        return results;
    }

    /** Như AiViewModel cũ: xếp hạng toàn bộ rồi lấy 10 phần tử đầu. */
    static List<AiScoringEngine.ScoredPitch> top(List<Pitch> pitches, Double lat, Double lng,
                                                 WeatherData weather, Map<String, Integer> history,
                                                 int k) {
        List<AiScoringEngine.ScoredPitch> scored = rankPitches(pitches, lat, lng, weather, history);
        return new ArrayList<>(scored.size() > k ? scored.subList(0, k) : scored);
    }

    private static boolean hasCover(Pitch pitch) {
        if (pitch.getAmenities() == null) return false;
        for (String amenity : pitch.getAmenities()) {
            if (amenity != null && amenity.toLowerCase().contains("mái")) return true;
        }
        return false;
    }

    private static String buildRecommendation(Pitch pitch, float distKm, float weatherScore,
                                              float ratingScore, WeatherData weather, int bookCount) {
        StringBuilder sb = new StringBuilder();
        if (weather != null) {
            sb.append(weather.getWeatherEmoji()).append(" ")
              .append(weather.getDescription()).append(", ");
        }
        if (distKm < 1f) {
            sb.append("chỉ ").append(Math.round(distKm * 1000)).append("m từ bạn");
        } else if (distKm < 5f) {
            sb.append(String.format("%.1f km từ bạn", distKm));
        } else {
            sb.append(String.format("%.0f km - hơi xa", distKm));
        }
        if (ratingScore >= 0.9f) {
            sb.append(", ⭐ Rating xuất sắc ").append(pitch.getRating());
        } else if (ratingScore >= 0.7f) {
            sb.append(", ⭐ Rating tốt ").append(pitch.getRating());
        }
        if (bookCount > 0) {
            sb.append(", bạn đã đặt ").append(bookCount).append(" lần");
        }
        if (hasCover(pitch) && weatherScore < 0.5f) {
            sb.append(" 🏠 (có mái che, phù hợp thời tiết này)");
        }
        return sb.toString();
    }
}
