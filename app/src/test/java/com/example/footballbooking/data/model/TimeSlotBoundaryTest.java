package com.example.footballbooking.data.model;

import org.junit.Test;

import static org.junit.Assert.*;

public class TimeSlotBoundaryTest {
    @Test public void reservedAndPendingSlotsOverrideAvailabilityFlag() {
        TimeSlot slot = new TimeSlot();
        slot.setAvailable(true);
        for (String status : new String[]{"booked", "Pending", "RESERVED"}) {
            slot.setStatus(status);
            assertTrue(status, slot.isBooked());
            assertFalse(status, slot.isAvailable());
        }
    }

    @Test public void closedSlotsAreUnavailableWithoutABooking() {
        TimeSlot slot = new TimeSlot();
        for (String status : new String[]{"past", "unavailable"}) {
            slot.setStatus(status);
            assertFalse(status, slot.isBooked());
            assertFalse(status, slot.isAvailable());
        }
    }

    @Test public void availabilityFlagCanBlockAnOpenSlot() {
        TimeSlot slot = new TimeSlot();
        assertTrue(slot.isAvailable());
        slot.setAvailable(false);
        assertFalse(slot.isAvailable());
    }

    @Test public void explicitFreePriceOverridesPeakSurcharge() {
        TimeSlot slot = new TimeSlot("18:00", "19:00", true, 30000);
        slot.setPrice(0.0);
        assertTrue(slot.hasCustomPrice());
        assertEquals(0, slot.getEffectivePrice(200000), 0);
    }

    @Test public void invalidPricesFallBackToPeakOrRegularRate() {
        TimeSlot slot = new TimeSlot("18:00", "19:00", true, 30000);
        for (Double price : new Double[]{null, -1.0, Double.NaN, Double.POSITIVE_INFINITY}) {
            slot.setPrice(price);
            assertFalse(slot.hasCustomPrice());
            slot.setPeakHour(true);
            assertEquals(230000, slot.getEffectivePrice(200000), 0);
            slot.setPeakHour(false);
            assertEquals(200000, slot.getEffectivePrice(200000), 0);
        }
    }

    @Test public void rejectsMalformedTimesAndOvernightRanges() {
        for (String start : new String[]{null, "", "9:00", "09-00", "ab:00", "08:60", "24:00"}) {
            assertEquals(start, -1, TimeSlot.parseDurationMinutes(start, "10:00"));
        }
        for (String end : new String[]{null, "24:01", "23:00", "00:30"}) {
            assertEquals(end, -1, TimeSlot.parseDurationMinutes("23:00", end));
        }
    }

    @Test public void minuteOutsideEitherDurationLimitIsRejected() {
        assertFalse(TimeSlot.isValidTimeRange("23:31", "24:00"));
        assertTrue(TimeSlot.isValidTimeRange("23:30", "24:00"));
        assertTrue(TimeSlot.isValidTimeRange("19:59", "23:59"));
        assertFalse(TimeSlot.isValidTimeRange("19:59", "24:00"));
    }

    @Test public void parsedDurationTakesPriorityThenStoredValueThenDefault() {
        TimeSlot slot = new TimeSlot("23:15", "24:00", false, 0);
        slot.setDurationMinutes(60);
        assertEquals(45, slot.resolveDurationMinutes());
        slot.setEndTime(null);
        assertEquals(60, slot.resolveDurationMinutes());
        slot.setDurationMinutes(-1);
        assertEquals(90, slot.resolveDurationMinutes());
    }

    @Test public void rejectsSignedHourOrMinuteComponents() {
        for (String start : new String[]{"+9:00", "09:+0", "-0:00", "０９:00"}) {
            assertEquals(start, -1, TimeSlot.parseDurationMinutes(start, "10:00"));
        }
    }

    @Test public void rejectsSignedEndTime() {
        assertEquals(-1, TimeSlot.parseDurationMinutes("08:00", "+9:00"));
        assertEquals(-1, TimeSlot.parseDurationMinutes("08:00", "09:-0"));
    }

    @Test public void invalidEndDoesNotWrapIntoAnotherDay() {
        assertEquals(-1, TimeSlot.parseDurationMinutes("23:59", "00:00"));
        assertEquals(1, TimeSlot.parseDurationMinutes("23:59", "24:00"));
        assertFalse(TimeSlot.isValidTimeRange("23:59", "24:00"));
    }
}
