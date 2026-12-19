package com.example.footballbooking.data.model;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class TimeSlotTest {

    @Test
    public void validatesCustomSlotDurationsBetween30And240Minutes() {
        assertTrue(TimeSlot.isValidTimeRange("06:00", "06:30"));   // 30m
        assertTrue(TimeSlot.isValidTimeRange("06:00", "07:00"));   // 60m
        assertTrue(TimeSlot.isValidTimeRange("17:30", "19:00"));   // 90m
        assertTrue(TimeSlot.isValidTimeRange("18:00", "20:00"));   // 120m
        assertTrue(TimeSlot.isValidTimeRange("18:00", "22:00"));   // 240m
        assertTrue(TimeSlot.isValidTimeRange("22:30", "24:00"));   // 90m ending at midnight 24:00
        assertTrue(TimeSlot.isValidTimeRange("23:00", "24:00"));   // 60m ending at midnight 24:00

        assertFalse(TimeSlot.isValidTimeRange("06:00", "06:20"));  // too short
        assertFalse(TimeSlot.isValidTimeRange("06:00", "10:30"));  // > 240m
        assertFalse(TimeSlot.isValidTimeRange("09:00", "08:00"));  // reversed
        assertFalse(TimeSlot.isValidTimeRange("24:00", "24:00"));  // 24:00 invalid as startTime
        assertFalse(TimeSlot.isValidTimeRange("25:00", "26:00"));  // invalid HH
    }

    @Test
    public void resolvesCustomPriceOrFallsBackToBasePlusSurcharge() {
        TimeSlot legacyPeak = new TimeSlot("slot_6", "17:00", "18:30", true, 30000);
        assertFalse(legacyPeak.hasCustomPrice());
        assertEquals(230000.0, legacyPeak.getEffectivePrice(200000.0), 0.001);

        TimeSlot customCheaper = new TimeSlot("custom_1", "06:00", "07:00", false, 0);
        customCheaper.setPrice(140000.0);
        assertTrue(customCheaper.hasCustomPrice());
        assertEquals(140000.0, customCheaper.getEffectivePrice(200000.0), 0.001);
    }
}
