package com.example.footballbooking.ui.common.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.footballbooking.R;
import com.example.footballbooking.data.model.TimeSlot;
import com.example.footballbooking.databinding.ItemTimeSlotBinding;

import java.text.NumberFormat;
import java.util.Locale;
import java.util.Objects;

/**
 * TimeSlotAdapter — Grid adapter cho lưới chọn khung giờ.
 * Hiển thị màu khác nhau theo trạng thái: available (xanh), booked (đã đặt - đỏ/xám), selected (đậm xanh).
 */
public class TimeSlotAdapter extends ListAdapter<TimeSlot, TimeSlotAdapter.SlotViewHolder> {

    public interface OnSlotClickListener {
        void onSlotClick(TimeSlot slot);
    }

    private final OnSlotClickListener listener;
    private final NumberFormat currencyFmt = NumberFormat.getNumberInstance(new Locale("vi", "VN"));
    private String selectedSlotId = null; // ID slot đang được chọn

    private static final DiffUtil.ItemCallback<TimeSlot> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<TimeSlot>() {
                @Override
                public boolean areItemsTheSame(@NonNull TimeSlot o, @NonNull TimeSlot n) {
                    return o.getSlotId() != null && o.getSlotId().equals(n.getSlotId());
                }
                @Override
                public boolean areContentsTheSame(@NonNull TimeSlot o, @NonNull TimeSlot n) {
                    return Objects.equals(o.getStartTime(), n.getStartTime())
                            && Objects.equals(o.getEndTime(), n.getEndTime())
                            && o.isActive() == n.isActive()
                            && o.isPeakHour() == n.isPeakHour()
                            && o.getSurcharge() == n.getSurcharge()
                            && Objects.equals(o.getPrice(), n.getPrice())
                            && o.isAvailable() == n.isAvailable()
                            && Objects.equals(o.getStatus(), n.getStatus());
                }
            };

    public TimeSlotAdapter(OnSlotClickListener listener) {
        super(DIFF_CALLBACK);
        this.listener = listener;
    }

    public void setSelectedSlotId(String slotId) {
        String previousSlotId = this.selectedSlotId;
        this.selectedSlotId = slotId;
        notifySlotChanged(previousSlotId);
        notifySlotChanged(slotId);
    }

    private void notifySlotChanged(String slotId) {
        if (slotId == null) return;
        for (int i = 0; i < getItemCount(); i++) {
            if (slotId.equals(getItem(i).getSlotId())) {
                notifyItemChanged(i);
                return;
            }
        }
    }

    @NonNull
    @Override
    public SlotViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemTimeSlotBinding binding = ItemTimeSlotBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new SlotViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull SlotViewHolder holder, int position) {
        holder.bind(getItem(position), listener, selectedSlotId, currencyFmt);
    }

    static class SlotViewHolder extends RecyclerView.ViewHolder {
        private final ItemTimeSlotBinding b;

        SlotViewHolder(ItemTimeSlotBinding binding) {
            super(binding.getRoot());
            this.b = binding;
        }

        void bind(TimeSlot slot, OnSlotClickListener listener, String selectedSlotId,
                  NumberFormat currencyFmt) {
            android.content.Context ctx = b.getRoot().getContext();
            b.tvSlotTime.setText(slot.getStartTime() + " - " + slot.getEndTime());
            b.tvPeakBadge.setVisibility(slot.isPeakHour() ? View.VISIBLE : View.GONE);
            if (slot.hasCustomPrice()) {
                b.tvSlotPrice.setVisibility(View.VISIBLE);
                b.tvSlotPrice.setText(currencyFmt.format(Math.round(slot.getPrice())) + "đ");
            } else if (slot.isPeakHour() && slot.getSurcharge() > 0) {
                b.tvSlotPrice.setVisibility(View.VISIBLE);
                b.tvSlotPrice.setText("+" + currencyFmt.format(Math.round(slot.getSurcharge())) + "đ");
            } else {
                b.tvSlotPrice.setVisibility(View.GONE);
            }

            boolean isBooked = slot.isBooked()
                    || "booked".equalsIgnoreCase(slot.getStatus())
                    || "pending".equalsIgnoreCase(slot.getStatus());
            boolean isPast = "past".equalsIgnoreCase(slot.getStatus());
            boolean isAvailable = slot.isAvailable() && !isBooked && !isPast;

            boolean isSelected = isAvailable && slot.getSlotId() != null
                    && slot.getSlotId().equals(selectedSlotId);

            if (!isAvailable) {
                // Khung giờ đã được đặt hoặc đã qua
                b.cardTimeSlot.setAlpha(0.65f);
                b.cardTimeSlot.setStrokeWidth(1);
                b.cardTimeSlot.setStrokeColor(ContextCompat.getColor(ctx, R.color.divider));
                b.cardTimeSlot.setCardBackgroundColor(ContextCompat.getColor(ctx, R.color.background_dark));
                b.tvSlotTime.setTextColor(ContextCompat.getColor(ctx, R.color.text_secondary));

                if (isPast) {
                    b.tvSlotStatus.setText("Đã qua");
                    b.tvSlotStatus.setTextColor(ContextCompat.getColor(ctx, R.color.text_secondary));
                } else {
                    // Trạng thái cho khung giờ đã được đặt
                    b.tvSlotStatus.setText("🔒 Đã đặt");
                    b.tvSlotStatus.setTextColor(ContextCompat.getColor(ctx, R.color.status_rejected));
                }

                b.cardTimeSlot.setOnClickListener(v -> {
                    if (listener != null) listener.onSlotClick(slot);
                });
            } else {
                // Khung giờ còn trống
                b.cardTimeSlot.setAlpha(1.0f);

                if (isSelected) {
                    // Đang chọn → xanh đậm
                    b.cardTimeSlot.setStrokeColor(
                            ContextCompat.getColor(ctx, R.color.primary_light));
                    b.cardTimeSlot.setStrokeWidth(3);
                    b.cardTimeSlot.setCardBackgroundColor(
                            ContextCompat.getColor(ctx, R.color.primary_variant));
                    b.tvSlotTime.setTextColor(
                            ContextCompat.getColor(ctx, R.color.white));
                    b.tvSlotStatus.setText("✓ Đã chọn");
                    b.tvSlotStatus.setTextColor(
                            ContextCompat.getColor(ctx, R.color.primary_light));
                } else {
                    // Bình thường
                    b.cardTimeSlot.setStrokeWidth(1);
                    b.cardTimeSlot.setStrokeColor(
                            ContextCompat.getColor(ctx, R.color.divider));
                    b.cardTimeSlot.setCardBackgroundColor(
                            ContextCompat.getColor(ctx, R.color.background_card));
                    b.tvSlotTime.setTextColor(
                            ContextCompat.getColor(ctx, R.color.text_primary));
                    b.tvSlotStatus.setText("Còn trống");
                    b.tvSlotStatus.setTextColor(
                            ContextCompat.getColor(ctx, R.color.status_approved));
                }

                b.cardTimeSlot.setOnClickListener(v -> {
                    if (listener != null) listener.onSlotClick(slot);
                });
            }
        }
    }
}
