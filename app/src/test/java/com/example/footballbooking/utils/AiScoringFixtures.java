package com.example.footballbooking.utils;

import com.example.footballbooking.data.model.Pitch;
import com.google.firebase.firestore.GeoPoint;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Dữ liệu sân giả lập quanh TP.HCM, sinh tất định theo seed. */
final class AiScoringFixtures {
    static final double USER_LAT = 10.7769;
    static final double USER_LNG = 106.7009;

    private AiScoringFixtures() {}

    static List<Pitch> pitches(int n, long seed) {
        Random random = new Random(seed);
        List<Pitch> result = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            Pitch p = new Pitch();
            p.setPitchId("p" + i);
            p.setName("Sân " + i);
            // 10% bảo trì, như dữ liệu thật có sân tạm đóng
            p.setStatus(random.nextInt(10) == 0 ? Constants.PITCH_MAINTENANCE : Constants.PITCH_AVAILABLE);
            if (random.nextInt(20) != 0) { // 5% sân thiếu tọa độ
                p.setLocation(new GeoPoint(USER_LAT + (random.nextDouble() - 0.5) * 0.6,
                        USER_LNG + (random.nextDouble() - 0.5) * 0.6));
            }
            // Rating làm tròn 0.5 để có nhiều sân bằng điểm (kiểm tra tie-break)
            p.setRating(Math.round(random.nextFloat() * 10) / 2f);
            p.setAmenities(random.nextBoolean()
                    ? Arrays.asList("Wifi", "Có mái che", "Bãi gửi xe")
                    : Collections.singletonList("Wifi"));
            result.add(p);
        }
        return result;
    }

    static Map<String, Integer> history(int n, long seed) {
        Random random = new Random(seed ^ 0x5DEECE66DL);
        Map<String, Integer> history = new HashMap<>();
        for (int i = 0; i < Math.min(n, 30); i++) {
            history.put("p" + random.nextInt(Math.max(1, n)), 1 + random.nextInt(8));
        }
        return history;
    }
}
