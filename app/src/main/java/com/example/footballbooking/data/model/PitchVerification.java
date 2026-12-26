package com.example.footballbooking.data.model;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.ServerTimestamp;

/**
 * Hồ sơ xác minh chống giả mạo khi Owner đăng ký sân mới:
 * - Ảnh CCCD mặt trước
 * - Ảnh CCCD mặt sau
 * - Ảnh giấy tờ đăng ký / pháp lý sân
 * Lưu tách biệt trong collection `pitch_verifications/{pitchId}` (chỉ Owner sân đó và Admin đọc).
 */
public class PitchVerification {

    private String pitchId;
    private String ownerId;
    private String cccdFrontUrl;
    private String cccdBackUrl;
    private String legalDocUrl;

    @ServerTimestamp
    private Timestamp updatedAt;

    public PitchVerification() {}

    public String getPitchId() { return pitchId; }
    public void setPitchId(String pitchId) { this.pitchId = pitchId; }

    public String getOwnerId() { return ownerId; }
    public void setOwnerId(String ownerId) { this.ownerId = ownerId; }

    public String getCccdFrontUrl() { return cccdFrontUrl; }
    public void setCccdFrontUrl(String cccdFrontUrl) { this.cccdFrontUrl = cccdFrontUrl; }

    public String getCccdBackUrl() { return cccdBackUrl; }
    public void setCccdBackUrl(String cccdBackUrl) { this.cccdBackUrl = cccdBackUrl; }

    public String getLegalDocUrl() { return legalDocUrl; }
    public void setLegalDocUrl(String legalDocUrl) { this.legalDocUrl = legalDocUrl; }

    public Timestamp getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Timestamp updatedAt) { this.updatedAt = updatedAt; }

    @com.google.firebase.firestore.Exclude
    public boolean isComplete() {
        return isValidUrl(cccdFrontUrl) && isValidUrl(cccdBackUrl) && isValidUrl(legalDocUrl);
    }

    private static boolean isValidUrl(String url) {
        return url != null && url.trim().startsWith("https://");
    }
}
