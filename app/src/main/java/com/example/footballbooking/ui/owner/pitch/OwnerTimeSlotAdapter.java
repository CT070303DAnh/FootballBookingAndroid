package com.example.footballbooking.ui.owner.pitch;

import android.app.TimePickerDialog;
import android.content.Context;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.footballbooking.databinding.ItemOwnerTimeSlotBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * OwnerTimeSlotAdapter — Cho phép chủ sân chỉnh giờ bắt đầu, giờ kết thúc,
 * độ dài từng slot (30–240 phút), giá tiền riêng và bật/tắt từng khung giờ.
 */
public class OwnerTimeSlotAdapter extends RecyclerView.Adapter<OwnerTimeSlotAdapter.SlotVH> {

    public static class EditableSlot {
        public String slotId;
        public int startMinutes;
        public int endMinutes;
        public long price;
        public boolean isPeakHour;
        public boolean isActive;

        public EditableSlot(String slotId, int startMinutes, int endMinutes,
                            long price, boolean isPeakHour, boolean isActive) {
            this.slotId = slotId;
            this.startMinutes = startMinutes;
            this.endMinutes = endMinutes;
            this.price = price;
            this.isPeakHour = isPeakHour;
            this.isActive = isActive;
        }

        public int durationMinutes() {
            return Math.max(30, endMinutes - startMinutes);
        }
    }

    private final List<EditableSlot> items = new ArrayList<>();
    private final Set<String> lockedSlotIds = new HashSet<>();

    public void setData(List<EditableSlot> newItems, List<String> lockedIds) {
        items.clear();
        if (newItems != null) items.addAll(newItems);
        lockedSlotIds.clear();
        if (lockedIds != null) lockedSlotIds.addAll(lockedIds);
        notifyDataSetChanged();
    }

    public List<EditableSlot> getItems() {
        return items;
    }

    public void addSlot(EditableSlot slot) {
        items.add(slot);
        notifyItemInserted(items.size() - 1);
    }

    @NonNull
    @Override
    public SlotVH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new SlotVH(ItemOwnerTimeSlotBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull SlotVH holder, int position) {
        holder.bind(items.get(position), position);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    public static final int END_OF_DAY_MINUTES = 24 * 60;

    public static String formatMinutes(int totalMinutes) {
        int clamped = Math.max(0, Math.min(END_OF_DAY_MINUTES, totalMinutes));
        if (clamped == END_OF_DAY_MINUTES) return "24:00";
        return String.format(Locale.US, "%02d:%02d", clamped / 60, clamped % 60);
    }

    public static int parseMinutes(String hhmm, int fallback) {
        return parseMinutes(hhmm, fallback, false);
    }

    public static int parseMinutes(String hhmm, int fallback, boolean allow2400) {
        if (hhmm == null || hhmm.length() != 5 || hhmm.charAt(2) != ':') return fallback;
        if (allow2400 && "24:00".equals(hhmm)) return END_OF_DAY_MINUTES;
        try {
            int h = Integer.parseInt(hhmm.substring(0, 2));
            int m = Integer.parseInt(hhmm.substring(3, 5));
            if (h < 0 || h > 23 || m < 0 || m > 59) return fallback;
            return h * 60 + m;
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    class SlotVH extends RecyclerView.ViewHolder {
        private final ItemOwnerTimeSlotBinding b;
        private TextWatcher priceWatcher;

        SlotVH(ItemOwnerTimeSlotBinding binding) {
            super(binding.getRoot());
            this.b = binding;
        }

        void bind(EditableSlot item, int position) {
            Context ctx = b.getRoot().getContext();
            boolean isLocked = item.slotId != null && lockedSlotIds.contains(item.slotId);

            b.tvSlotLabel.setText("Khung #" + (position + 1) + " (" + item.slotId + ")");
            b.tvSlotLocked.setVisibility(isLocked ? View.VISIBLE : View.GONE);

            b.switchSlotActive.setOnCheckedChangeListener(null);
            b.switchSlotActive.setChecked(item.isActive);
            b.switchSlotActive.setEnabled(!isLocked);
            b.switchSlotActive.setOnCheckedChangeListener((btn, checked) -> item.isActive = checked);

            b.btnRemoveSlot.setEnabled(!isLocked);
            b.btnRemoveSlot.setAlpha(isLocked ? 0.35f : 1.0f);
            b.btnRemoveSlot.setOnClickListener(v -> {
                int pos = getBindingAdapterPosition();
                if (pos == RecyclerView.NO_POSITION) return;
                if (isLocked) {
                    Toast.makeText(ctx, "Khung giờ đang có đơn đặt, không thể xóa", Toast.LENGTH_SHORT).show();
                    return;
                }
                items.remove(pos);
                notifyItemRemoved(pos);
                notifyItemRangeChanged(pos, items.size() - pos);
            });

            updateTimeButtons(item);

            b.btnStartTime.setOnClickListener(v -> {
                if (isLocked) {
                    Toast.makeText(ctx, "Khung giờ đang có đơn đặt, chỉ có thể đổi giá tiền", Toast.LENGTH_SHORT).show();
                    return;
                }
                int h = item.startMinutes / 60;
                int m = item.startMinutes % 60;
                new TimePickerDialog(ctx, (picker, hourOfDay, minute) -> {
                    int newStart = hourOfDay * 60 + minute;
                    int dur = item.durationMinutes();
                    int newEnd = newStart + dur;
                    if (newEnd > END_OF_DAY_MINUTES) {
                        Toast.makeText(ctx, "Giờ kết thúc không được vượt quá 24:00", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    item.startMinutes = newStart;
                    item.endMinutes = newEnd;
                    updateTimeButtons(item);
                }, h, m, true).show();
            });

            b.btnEndTime.setOnClickListener(v -> {
                if (isLocked) {
                    Toast.makeText(ctx, "Khung giờ đang có đơn đặt, chỉ có thể đổi giá tiền", Toast.LENGTH_SHORT).show();
                    return;
                }
                int h = (item.endMinutes >= END_OF_DAY_MINUTES) ? 0 : (item.endMinutes / 60);
                int m = (item.endMinutes >= END_OF_DAY_MINUTES) ? 0 : (item.endMinutes % 60);
                new TimePickerDialog(ctx, (picker, hourOfDay, minute) -> {
                    // Chọn 00:00 làm giờ kết thúc tương ứng với 24:00 (cuối ngày).
                    int newEnd = (hourOfDay == 0 && minute == 0) ? END_OF_DAY_MINUTES : (hourOfDay * 60 + minute);
                    int diff = newEnd - item.startMinutes;
                    if (diff < 30 || diff > 240) {
                        Toast.makeText(ctx, "Mỗi khung giờ phải dài từ 30 đến 240 phút", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    item.endMinutes = newEnd;
                    updateTimeButtons(item);
                }, h, m, true).show();
            });

            b.btnDuration.setOnClickListener(v -> {
                if (isLocked) {
                    Toast.makeText(ctx, "Khung giờ đang có đơn đặt, chỉ có thể đổi giá tiền", Toast.LENGTH_SHORT).show();
                    return;
                }
                showDurationPicker(ctx, item);
            });

            if (priceWatcher != null) {
                b.etSlotPrice.removeTextChangedListener(priceWatcher);
            }
            b.etSlotPrice.setText(String.valueOf(item.price));
            priceWatcher = new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
                @Override public void afterTextChanged(Editable s) {
                    try {
                        String raw = s == null ? "" : s.toString().trim();
                        item.price = raw.isEmpty() ? 0L : Long.parseLong(raw);
                    } catch (NumberFormatException ignored) {
                        item.price = 0L;
                    }
                }
            };
            b.etSlotPrice.addTextChangedListener(priceWatcher);

            b.cbPeakHour.setOnCheckedChangeListener(null);
            b.cbPeakHour.setChecked(item.isPeakHour);
            b.cbPeakHour.setOnCheckedChangeListener((btn, checked) -> item.isPeakHour = checked);
        }

        private void updateTimeButtons(EditableSlot item) {
            b.btnStartTime.setText(formatMinutes(item.startMinutes));
            b.btnEndTime.setText(formatMinutes(item.endMinutes));
            b.btnDuration.setText(item.durationMinutes() + " phút ▾");
        }

        private void showDurationPicker(Context ctx, EditableSlot item) {
            final int[] presets = {30, 45, 60, 75, 90, 120, 150, 180};
            String[] labels = {"30 phút", "45 phút", "60 phút", "75 phút", "90 phút", "120 phút", "150 phút", "180 phút", "Nhập số phút khác..."};
            new MaterialAlertDialogBuilder(ctx)
                    .setTitle("Chọn độ dài khung giờ")
                    .setItems(labels, (d, which) -> {
                        if (which < presets.length) {
                            applyDuration(ctx, item, presets[which]);
                        } else {
                            EditText input = new EditText(ctx);
                            input.setInputType(InputType.TYPE_CLASS_NUMBER);
                            input.setHint("Từ 30 đến 240 phút");
                            input.setText(String.valueOf(item.durationMinutes()));
                            new MaterialAlertDialogBuilder(ctx)
                                    .setTitle("Nhập độ dài (phút)")
                                    .setView(input)
                                    .setNegativeButton("Hủy", null)
                                    .setPositiveButton("Áp dụng", (dd, w) -> {
                                        try {
                                            int minutes = Integer.parseInt(input.getText().toString().trim());
                                            applyDuration(ctx, item, minutes);
                                        } catch (NumberFormatException e) {
                                            Toast.makeText(ctx, "Số phút không hợp lệ", Toast.LENGTH_SHORT).show();
                                        }
                                    })
                                    .show();
                        }
                    })
                    .show();
        }

        private void applyDuration(Context ctx, EditableSlot item, int minutes) {
            if (minutes < 30 || minutes > 240) {
                Toast.makeText(ctx, "Độ dài phải từ 30 đến 240 phút", Toast.LENGTH_SHORT).show();
                return;
            }
            int newEnd = item.startMinutes + minutes;
            if (newEnd > END_OF_DAY_MINUTES) {
                Toast.makeText(ctx, "Giờ kết thúc vượt quá 24:00", Toast.LENGTH_SHORT).show();
                return;
            }
            item.endMinutes = newEnd;
            updateTimeButtons(item);
        }
    }
}
