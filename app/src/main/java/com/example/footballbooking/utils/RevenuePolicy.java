package com.example.footballbooking.utils;

import com.example.footballbooking.data.model.Booking;

import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.Locale;
import java.util.TimeZone;
import java.util.regex.Pattern;

/**
 * Chính sách doanh thu theo tháng.
 *
 * Doanh thu được ghi nhận khi đơn đã được duyệt và paymentStatus = paid.
 * Vì vậy policy này bao phủ cả PayOS/VietQR đã nhận tiền và tiền mặt đã
 * được chủ sân xác nhận; mọi đơn unpaid/refunded đều bị loại.
 */
public final class RevenuePolicy {
    private static final Pattern DATE = Pattern.compile("[0-9]{4}-[0-9]{2}-[0-9]{2}");

    private RevenuePolicy() { }

    private static boolean validBookingDate(String date) {
        if (date == null || !DATE.matcher(date).matches()) return false;
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        format.setTimeZone(TimeZone.getTimeZone("UTC"));
        format.setLenient(false);
        return format.parse(date, new ParsePosition(0)) != null;
    }

    /**
     * Kiểm tra một booking có được ghi nhận vào doanh thu hay không,
     * không phụ thuộc tháng báo cáo.
     */
    public static boolean includesPaidBooking(Booking booking) {
        return booking != null
                && Constants.PAYMENT_PAID.equals(booking.getPaymentStatus())
                && Constants.STATUS_APPROVED.equals(booking.getBookingStatus())
                && Double.isFinite(booking.getTotalAmount())
                && booking.getTotalAmount() >= 0
                && validBookingDate(booking.getBookingDate());
    }

    public static boolean includes(Booking booking, String month) {
        return month != null && month.length() == 7 && includesPaidBooking(booking)
                && booking.getBookingDate().startsWith(month + "-");
    }
}
