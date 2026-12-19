package com.example.footballbooking.data.model;

/**
 * Model ánh xạ với sub-collection "timeSlots" của pitches.
 * Mỗi sân có nhiều khung giờ, mỗi khung giờ có thể là giờ cao điểm.
 */
public class TimeSlot {

    private String slotId;
    private String startTime;   // "06:00"
    private String endTime;     // "07:30"
    private Integer durationMinutes;
    private Double price;       // Giá riêng cho slot (null = dùng basePrice + surcharge)
    private boolean isPeakHour; // true = giờ cao điểm
    private double surcharge;   // Phụ phí VND nếu không đặt price riêng và isPeakHour = true
    private boolean isActive = true;
    private String status = "available"; // "available", "booked", "pending", "past"
    private boolean available = true;

    // --- No-arg constructor bắt buộc ---
    public TimeSlot() {}

    public TimeSlot(String slotId, String startTime, String endTime,
                    boolean isPeakHour, double surcharge) {
        this.slotId = slotId;
        this.startTime = startTime;
        this.endTime = endTime;
        this.isPeakHour = isPeakHour;
        this.surcharge = surcharge;
        this.isActive = true;
        this.status = "available";
        this.available = true;
    }

    public TimeSlot(String startTime, String endTime,
                    boolean isPeakHour, double surcharge) {
        this(null, startTime, endTime, isPeakHour, surcharge);
    }

    // --- Getters & Setters ---
    public String getSlotId() { return slotId; }
    public void setSlotId(String slotId) { this.slotId = slotId; }

    public String getStartTime() { return startTime; }
    public void setStartTime(String startTime) { this.startTime = startTime; }

    public String getEndTime() { return endTime; }
    public void setEndTime(String endTime) { this.endTime = endTime; }

    public Integer getDurationMinutes() { return durationMinutes; }
    public void setDurationMinutes(Integer durationMinutes) { this.durationMinutes = durationMinutes; }

    public Double getPrice() { return price; }
    public void setPrice(Double price) { this.price = price; }

    @com.google.firebase.firestore.Exclude
    public boolean hasCustomPrice() {
        return price != null && Double.isFinite(price) && price >= 0;
    }

    @com.google.firebase.firestore.Exclude
    public double getEffectivePrice(double pitchBasePrice) {
        if (hasCustomPrice()) return price;
        return pitchBasePrice + (isPeakHour ? surcharge : 0);
    }

    @com.google.firebase.firestore.Exclude
    public int resolveDurationMinutes() {
        int parsed = parseDurationMinutes(startTime, endTime);
        if (parsed > 0) return parsed;
        return durationMinutes != null && durationMinutes > 0 ? durationMinutes : 90;
    }

    public static int parseDurationMinutes(String start, String end) {
        int s = parseHhmmMinutes(start, false);
        int e = parseHhmmMinutes(end, true);
        return (s >= 0 && e > s) ? (e - s) : -1;
    }

    public static boolean isValidTimeRange(String start, String end) {
        int diff = parseDurationMinutes(start, end);
        return diff >= 30 && diff <= 240;
    }

    private static int parseHhmmMinutes(String value, boolean allow2400) {
        if (value == null || value.length() != 5 || value.charAt(2) != ':') return -1;
        if (allow2400 && "24:00".equals(value)) return 1440;
        try {
            int h = Integer.parseInt(value.substring(0, 2));
            int m = Integer.parseInt(value.substring(3, 5));
            if (h < 0 || h > 23 || m < 0 || m > 59) return -1;
            return h * 60 + m;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    @com.google.firebase.firestore.PropertyName("isPeakHour")
    public boolean isPeakHour() { return isPeakHour; }
    @com.google.firebase.firestore.PropertyName("isPeakHour")
    public void setPeakHour(boolean peakHour) { isPeakHour = peakHour; }

    public double getSurcharge() { return surcharge; }
    public void setSurcharge(double surcharge) { this.surcharge = surcharge; }

    @com.google.firebase.firestore.PropertyName("isActive")
    public boolean isActive() { return isActive; }
    @com.google.firebase.firestore.PropertyName("isActive")
    public void setActive(boolean active) { isActive = active; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public boolean isBooked() {
        return "booked".equalsIgnoreCase(status)
                || "pending".equalsIgnoreCase(status)
                || "reserved".equalsIgnoreCase(status);
    }

    public boolean isAvailable() {
        if ("booked".equalsIgnoreCase(status)
                || "pending".equalsIgnoreCase(status)
                || "reserved".equalsIgnoreCase(status)
                || "past".equalsIgnoreCase(status)
                || "unavailable".equalsIgnoreCase(status)) {
            return false;
        }
        return available;
    }

    public void setAvailable(boolean available) { this.available = available; }


    /** Trả về label đẹp cho UI, VD: "06:00 - 07:30 ⚡ Giờ cao điểm" */
    public String getDisplayLabel() {
        String base = startTime + " - " + endTime;
        return isPeakHour ? base + " ⚡ Cao điểm" : base;
    }
}
