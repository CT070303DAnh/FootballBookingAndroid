package com.example.footballbooking.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.example.footballbooking.data.model.Pitch;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** Bản tối ưu phải cho kết quả giống hệt bản cũ (thứ tự, điểm, câu lý giải). */
public class AiScoringEngineTest {

    private static void assertSameRanking(List<AiScoringEngine.ScoredPitch> expected,
                                          List<AiScoringEngine.ScoredPitch> actual) {
        assertEquals(expected.size(), actual.size());
        for (int i = 0; i < expected.size(); i++) {
            AiScoringEngine.ScoredPitch e = expected.get(i), a = actual.get(i);
            assertEquals("vị trí " + i, e.pitch.getPitchId(), a.pitch.getPitchId());
            assertEquals(e.totalScore, a.totalScore, 0f);
            assertEquals(e.distanceScore, a.distanceScore, 0f);
            assertEquals(e.weatherScore, a.weatherScore, 0f);
            assertEquals(e.ratingScore, a.ratingScore, 0f);
            assertEquals(e.historyScore, a.historyScore, 0f);
            assertEquals(e.distanceKm, a.distanceKm, 0f);
            assertEquals(e.recommendation, a.recommendation);
        }
    }

    @Test public void topKMatchesLegacyFullSortOnRandomData() {
        for (long seed = 1; seed <= 25; seed++) {
            for (int n : new int[]{0, 1, 5, 10, 11, 57, 300}) {
                List<Pitch> pitches = AiScoringFixtures.pitches(n, seed);
                Map<String, Integer> history = AiScoringFixtures.history(n, seed);
                for (int k : new int[]{1, 3, 10, 1000}) {
                    assertSameRanking(
                            LegacyAiScoringEngine.top(pitches, AiScoringFixtures.USER_LAT,
                                    AiScoringFixtures.USER_LNG, null, history, k),
                            AiScoringEngine.rankTopPitches(pitches, AiScoringFixtures.USER_LAT,
                                    AiScoringFixtures.USER_LNG, null, history, k));
                }
            }
        }
    }

    @Test public void withoutGpsAllDistanceScoresAreNeutralAndOrderStillMatches() {
        List<Pitch> pitches = AiScoringFixtures.pitches(200, 7);
        List<AiScoringEngine.ScoredPitch> actual =
                AiScoringEngine.rankTopPitches(pitches, null, null, null, Collections.emptyMap(), 10);
        assertSameRanking(LegacyAiScoringEngine.top(pitches, null, null, null,
                Collections.emptyMap(), 10), actual);
        for (AiScoringEngine.ScoredPitch p : actual) assertEquals(0.5f, p.distanceScore, 0f);
    }

    @Test public void equalScoresKeepInputOrderLikeStableSort() {
        List<Pitch> same = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            Pitch p = new Pitch();
            p.setPitchId("same" + i);
            p.setStatus(Constants.PITCH_AVAILABLE);
            p.setRating(4f);
            same.add(p);
        }
        List<AiScoringEngine.ScoredPitch> top =
                AiScoringEngine.rankTopPitches(same, null, null, null, null, 10);
        for (int i = 0; i < 10; i++) assertEquals("same" + i, top.get(i).pitch.getPitchId());
    }

    @Test public void maintenancePitchesAreSkippedAndLimitIsRespected() {
        List<Pitch> pitches = AiScoringFixtures.pitches(500, 3);
        List<AiScoringEngine.ScoredPitch> top = AiScoringEngine.rankTopPitches(
                pitches, AiScoringFixtures.USER_LAT, AiScoringFixtures.USER_LNG, null, null, 10);
        assertEquals(10, top.size());
        for (int i = 0; i < top.size(); i++) {
            assertTrue(!Constants.PITCH_MAINTENANCE.equals(top.get(i).pitch.getStatus()));
            if (i > 0) assertTrue(top.get(i - 1).totalScore >= top.get(i).totalScore);
        }
        assertTrue(AiScoringEngine.rankTopPitches(pitches, null, null, null, null, 0).isEmpty());
    }

    @Test public void haversineMatchesKnownDistance() {
        // Nhà thờ Đức Bà → Chợ Bến Thành ≈ 1.0 km
        float km = AiScoringEngine.distanceKm(10.7798, 106.6990, 10.7725, 106.6980);
        assertEquals(0.82f, km, 0.02f);
        assertEquals(0f, AiScoringEngine.distanceKm(10, 106, 10, 106), 0f);
    }
}
