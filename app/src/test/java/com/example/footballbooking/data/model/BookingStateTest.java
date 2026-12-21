package com.example.footballbooking.data.model;

import org.junit.Test;

import static org.junit.Assert.*;

public class BookingStateTest {
    @Test public void onlyPendingAndApprovedCanBeCancelled() {
        Booking booking = new Booking();
        for (String status : new String[]{"pending", "approved"}) {
            booking.setBookingStatus(status);
            assertTrue(status, booking.isCancellable());
        }
        for (String status : new String[]{null, "", "cancelled", "rejected", "unknown"}) {
            booking.setBookingStatus(status);
            assertFalse(status, booking.isCancellable());
        }
    }

    @Test public void approvalAloneDoesNotEstablishPayment() {
        Booking booking = new Booking();
        booking.setBookingStatus("approved");
        for (String status : new String[]{null, "", "pending", "unpaid", "refunded"}) {
            booking.setPaymentStatus(status);
            assertFalse(status, booking.isPaid());
        }
        booking.setPaymentStatus("paid");
        assertTrue(booking.isPaid());
    }
}
