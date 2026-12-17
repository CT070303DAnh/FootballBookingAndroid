package com.example.footballbooking.data.remote.api;

import androidx.annotation.Keep;

import com.google.gson.annotations.SerializedName;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.PUT;
import retrofit2.http.Path;

/**
 * OwnerPitchApi — Quản lý khung giờ (thời gian, độ dài slot) và giá tiền từng slot của Chủ sân.
 */
public interface OwnerPitchApi {

    @GET("owner/pitches/{pitchId}/time-slots")
    Call<TimeSlotsResponse> getTimeSlots(@Header("Authorization") String authorization,
                                         @Path("pitchId") String pitchId);

    @PUT("owner/pitches/{pitchId}/time-slots")
    Call<UpdateTimeSlotsResponse> updateTimeSlots(@Header("Authorization") String authorization,
                                                  @Path("pitchId") String pitchId,
                                                  @Body UpdateTimeSlotsRequest request);

    @Keep
    class SlotItem {
        @SerializedName("slotId") public String slotId;
        @SerializedName("startTime") public String startTime;
        @SerializedName("endTime") public String endTime;
        @SerializedName("durationMinutes") public int durationMinutes;
        @SerializedName("price") public double price;
        @SerializedName("isPeakHour") public boolean isPeakHour;
        @SerializedName("isActive") public boolean isActive;

        public SlotItem() {}

        public SlotItem(String slotId, String startTime, String endTime,
                        int durationMinutes, double price, boolean isPeakHour, boolean isActive) {
            this.slotId = slotId;
            this.startTime = startTime;
            this.endTime = endTime;
            this.durationMinutes = durationMinutes;
            this.price = price;
            this.isPeakHour = isPeakHour;
            this.isActive = isActive;
        }
    }

    @Keep
    class UpdateTimeSlotsRequest {
        @SerializedName("slots") public final List<SlotItemPayload> slots;

        public UpdateTimeSlotsRequest(List<SlotItemPayload> slots) {
            this.slots = slots;
        }
    }

    @Keep
    class SlotItemPayload {
        @SerializedName("slotId") public final String slotId;
        @SerializedName("startTime") public final String startTime;
        @SerializedName("endTime") public final String endTime;
        @SerializedName("price") public final double price;
        @SerializedName("isPeakHour") public final boolean isPeakHour;
        @SerializedName("isActive") public final boolean isActive;

        public SlotItemPayload(String slotId, String startTime, String endTime,
                               double price, boolean isPeakHour, boolean isActive) {
            this.slotId = slotId;
            this.startTime = startTime;
            this.endTime = endTime;
            this.price = price;
            this.isPeakHour = isPeakHour;
            this.isActive = isActive;
        }
    }

    @Keep
    class TimeSlotsResponse {
        @SerializedName("ok") public boolean ok;
        @SerializedName("pitchId") public String pitchId;
        @SerializedName("pitchName") public String pitchName;
        @SerializedName("pitchBasePrice") public double pitchBasePrice;
        @SerializedName("useDefaultSlots") public boolean useDefaultSlots;
        @SerializedName("slots") public List<SlotItem> slots;
        @SerializedName("lockedSlotIds") public List<String> lockedSlotIds;
    }

    @Keep
    class UpdateTimeSlotsResponse {
        @SerializedName("ok") public boolean ok;
        @SerializedName("pitchId") public String pitchId;
        @SerializedName("count") public int count;
        @SerializedName("message") public String message;
        @SerializedName("slots") public List<SlotItem> slots;
    }
}
