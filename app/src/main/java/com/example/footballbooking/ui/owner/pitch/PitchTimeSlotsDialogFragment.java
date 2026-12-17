package com.example.footballbooking.ui.owner.pitch;

import android.app.Dialog;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.footballbooking.R;
import com.example.footballbooking.data.remote.api.OwnerPitchApi;
import com.example.footballbooking.databinding.DialogPitchTimeSlotsBinding;
import com.example.footballbooking.ui.owner.OwnerViewModel;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * PitchTimeSlotsDialogFragment — Giao diện cho Owner tùy chỉnh:
 * - Giờ bắt đầu / giờ kết thúc từng khung giờ
 * - Độ dài mỗi slot (45 / 60 / 90 / 120 phút hoặc tùy chỉnh 30–240 phút)
 * - Giá tiền riêng từng khung giờ (VNĐ)
 */
public class PitchTimeSlotsDialogFragment extends BottomSheetDialogFragment {

    private static final String ARG_PITCH_ID = "PITCH_ID";
    private static final String ARG_PITCH_NAME = "PITCH_NAME";

    private DialogPitchTimeSlotsBinding binding;
    private OwnerViewModel ownerViewModel;
    private OwnerTimeSlotAdapter adapter;

    private String pitchId;
    private String pitchName;
    private double pitchBasePrice = 200000;
    private int genOpenMinutes = 6 * 60;
    private int genCloseMinutes = 22 * 60;
    private final List<String> lockedSlotIds = new ArrayList<>();

    public static PitchTimeSlotsDialogFragment newInstance(@NonNull String pitchId, @Nullable String pitchName) {
        PitchTimeSlotsDialogFragment fragment = new PitchTimeSlotsDialogFragment();
        Bundle args = new Bundle();
        args.putString(ARG_PITCH_ID, pitchId);
        args.putString(ARG_PITCH_NAME, pitchName == null ? "" : pitchName);
        fragment.setArguments(args);
        return fragment;
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        BottomSheetDialog dialog = (BottomSheetDialog) super.onCreateDialog(savedInstanceState);
        dialog.setOnShowListener(d -> {
            View sheet = dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (sheet != null) {
                BottomSheetBehavior<View> behavior = BottomSheetBehavior.from(sheet);
                behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
                behavior.setSkipCollapsed(true);
            }
        });
        return dialog;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = DialogPitchTimeSlotsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        if (getArguments() != null) {
            pitchId = getArguments().getString(ARG_PITCH_ID, "");
            pitchName = getArguments().getString(ARG_PITCH_NAME, "");
        }
        ownerViewModel = new ViewModelProvider(requireActivity()).get(OwnerViewModel.class);
        ownerViewModel.clearSavePitchSlotsResult();

        binding.tvSlotsPitchTitle.setText("Khung giờ & Giá — " + pitchName);
        adapter = new OwnerTimeSlotAdapter();
        binding.rvOwnerSlots.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvOwnerSlots.setAdapter(adapter);

        setupGeneratorControls();
        setupActions();
        observeViewModel();

        ownerViewModel.loadPitchTimeSlots(pitchId);
    }

    private void setupGeneratorControls() {
        updateGenTimeLabels();
        binding.btnGenOpen.setOnClickListener(v ->
                new TimePickerDialog(requireContext(), (p, h, m) -> {
                    genOpenMinutes = h * 60 + m;
                    updateGenTimeLabels();
                }, genOpenMinutes / 60, genOpenMinutes % 60, true).show());

        binding.btnGenClose.setOnClickListener(v ->
                new TimePickerDialog(requireContext(), (p, h, m) -> {
                    genCloseMinutes = h * 60 + m;
                    updateGenTimeLabels();
                }, genCloseMinutes / 60, genCloseMinutes % 60, true).show());

        binding.chipGroupDuration.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            int id = checkedIds.get(0);
            if (id == R.id.chip_dur_45) binding.etGenDuration.setText("45");
            else if (id == R.id.chip_dur_60) binding.etGenDuration.setText("60");
            else if (id == R.id.chip_dur_90) binding.etGenDuration.setText("90");
            else if (id == R.id.chip_dur_120) binding.etGenDuration.setText("120");
        });

        binding.btnGenerateSlots.setOnClickListener(v -> {
            if (!lockedSlotIds.isEmpty()) {
                new MaterialAlertDialogBuilder(requireContext())
                        .setTitle("Có khung giờ đang có đơn đặt")
                        .setMessage("Các khung giờ đang có đơn đặt sắp tới sẽ được giữ nguyên giờ để không ảnh hưởng khách hàng. Tiếp tục tạo lại các khung còn lại?")
                        .setNegativeButton("Hủy", null)
                        .setPositiveButton("Tạo lại", (d, w) -> regenerateSlotsPreservingLocked())
                        .show();
            } else {
                regenerateSlotsPreservingLocked();
            }
        });
    }

    private void setupActions() {
        binding.btnAddSlot.setOnClickListener(v -> appendNextSlot());
        binding.btnCancelSlots.setOnClickListener(v -> dismiss());
        binding.btnSaveSlots.setOnClickListener(v -> saveSlots());
    }

    private void observeViewModel() {
        ownerViewModel.getPitchSlotsResult().observe(getViewLifecycleOwner(), resource -> {
            if (binding == null || resource == null) return;
            binding.progressSlots.setVisibility(resource.isLoading() ? View.VISIBLE : View.GONE);
            if (resource.isSuccess() && resource.data != null) {
                binding.tvSlotsError.setVisibility(View.GONE);
                pitchBasePrice = resource.data.pitchBasePrice;
                binding.etGenPrice.setText(String.valueOf(Math.round(pitchBasePrice)));
                if (resource.data.pitchName != null && !resource.data.pitchName.isEmpty()) {
                    binding.tvSlotsPitchTitle.setText("Khung giờ & Giá — " + resource.data.pitchName);
                }
                lockedSlotIds.clear();
                if (resource.data.lockedSlotIds != null) {
                    lockedSlotIds.addAll(resource.data.lockedSlotIds);
                }
                List<OwnerTimeSlotAdapter.EditableSlot> editable = new ArrayList<>();
                if (resource.data.slots != null) {
                    for (OwnerPitchApi.SlotItem item : resource.data.slots) {
                        int s = OwnerTimeSlotAdapter.parseMinutes(item.startTime, 6 * 60);
                        int e = OwnerTimeSlotAdapter.parseMinutes(item.endTime, s + 90);
                        editable.add(new OwnerTimeSlotAdapter.EditableSlot(
                                item.slotId, s, e, Math.round(item.price), item.isPeakHour, item.isActive));
                    }
                }
                adapter.setData(editable, lockedSlotIds);
            } else if (resource.isError()) {
                showInlineError(resource.message != null ? resource.message : "Không tải được danh sách khung giờ");
            }
        });

        ownerViewModel.getSavePitchSlotsResult().observe(getViewLifecycleOwner(), resource -> {
            if (binding == null || resource == null) return;
            binding.progressSlots.setVisibility(resource.isLoading() ? View.VISIBLE : View.GONE);
            binding.btnSaveSlots.setEnabled(!resource.isLoading());
            if (resource.isSuccess() && resource.data != null) {
                Toast.makeText(requireContext(),
                        resource.data.message != null ? resource.data.message : "Đã lưu khung giờ thành công",
                        Toast.LENGTH_LONG).show();
                ownerViewModel.clearSavePitchSlotsResult();
                dismiss();
            } else if (resource.isError()) {
                showInlineError(resource.message != null ? resource.message : "Lưu khung giờ thất bại");
            }
        });
    }

    private void regenerateSlotsPreservingLocked() {
        int duration = readGenDuration();
        if (duration < 30 || duration > 240) {
            showInlineError("Độ dài mỗi slot phải từ 30 đến 240 phút.");
            return;
        }
        if (genCloseMinutes - genOpenMinutes < duration) {
            showInlineError("Khoảng giờ mở–đóng cửa phải đủ ít nhất 1 khung giờ.");
            return;
        }
        long defaultPrice = readGenPrice();

        Map<String, OwnerTimeSlotAdapter.EditableSlot> lockedMap = new HashMap<>();
        for (OwnerTimeSlotAdapter.EditableSlot cur : adapter.getItems()) {
            if (cur.slotId != null && lockedSlotIds.contains(cur.slotId)) {
                lockedMap.put(cur.slotId, cur);
            }
        }

        List<OwnerTimeSlotAdapter.EditableSlot> generated = new ArrayList<>(lockedMap.values());
        int cursor = genOpenMinutes;
        int index = 1;
        Set<String> usedIds = new HashSet<>(lockedMap.keySet());
        while (cursor + duration <= genCloseMinutes && generated.size() < 24) {
            int end = cursor + duration;
            boolean overlapsLocked = false;
            for (OwnerTimeSlotAdapter.EditableSlot locked : lockedMap.values()) {
                if (Math.max(cursor, locked.startMinutes) < Math.min(end, locked.endMinutes)) {
                    overlapsLocked = true;
                    break;
                }
            }
            if (!overlapsLocked) {
                String candidateId;
                do {
                    candidateId = "slot_" + index++;
                } while (usedIds.contains(candidateId));
                usedIds.add(candidateId);
                boolean peak = cursor >= 17 * 60 && cursor < 21 * 60;
                generated.add(new OwnerTimeSlotAdapter.EditableSlot(
                        candidateId, cursor, end, defaultPrice, peak, true));
            }
            cursor = end;
        }
        generated.sort(Comparator.comparingInt(s -> s.startMinutes));
        binding.tvSlotsError.setVisibility(View.GONE);
        adapter.setData(generated, lockedSlotIds);
    }

    private void appendNextSlot() {
        List<OwnerTimeSlotAdapter.EditableSlot> current = adapter.getItems();
        if (current.size() >= 24) {
            showInlineError("Mỗi sân hỗ trợ tối đa 24 khung giờ.");
            return;
        }
        int duration = Math.max(30, Math.min(240, readGenDuration()));
        int nextStart = genOpenMinutes;
        for (OwnerTimeSlotAdapter.EditableSlot s : current) {
            if (s.endMinutes > nextStart) nextStart = s.endMinutes;
        }
        if (nextStart + duration > 23 * 60 + 59) {
            nextStart = Math.max(0, 23 * 60 + 59 - duration);
        }
        String newId = "slot_" + UUID.randomUUID().toString().substring(0, 8);
        boolean peak = nextStart >= 17 * 60 && nextStart < 21 * 60;
        adapter.addSlot(new OwnerTimeSlotAdapter.EditableSlot(
                newId, nextStart, nextStart + duration, readGenPrice(), peak, true));
        binding.tvSlotsError.setVisibility(View.GONE);
    }

    private void saveSlots() {
        List<OwnerTimeSlotAdapter.EditableSlot> items = new ArrayList<>(adapter.getItems());
        if (items.isEmpty()) {
            showInlineError("Vui lòng tạo ít nhất 1 khung giờ.");
            return;
        }
        items.sort(Comparator.comparingInt(s -> s.startMinutes));
        for (int i = 0; i < items.size(); i++) {
            OwnerTimeSlotAdapter.EditableSlot cur = items.get(i);
            int dur = cur.endMinutes - cur.startMinutes;
            if (dur < 30 || dur > 240) {
                showInlineError("Khung " + OwnerTimeSlotAdapter.formatMinutes(cur.startMinutes)
                        + "-" + OwnerTimeSlotAdapter.formatMinutes(cur.endMinutes)
                        + " phải dài từ 30 đến 240 phút.");
                return;
            }
            if (cur.price < 0 || cur.price > 10_000_000L) {
                showInlineError("Giá tiền mỗi khung giờ phải từ 0 đến 10.000.000đ.");
                return;
            }
            if (i > 0 && items.get(i - 1).endMinutes > cur.startMinutes) {
                OwnerTimeSlotAdapter.EditableSlot prev = items.get(i - 1);
                showInlineError("Khung " + OwnerTimeSlotAdapter.formatMinutes(cur.startMinutes)
                        + "-" + OwnerTimeSlotAdapter.formatMinutes(cur.endMinutes)
                        + " bị trùng thời gian với "
                        + OwnerTimeSlotAdapter.formatMinutes(prev.startMinutes)
                        + "-" + OwnerTimeSlotAdapter.formatMinutes(prev.endMinutes) + ".");
                return;
            }
        }

        List<OwnerPitchApi.SlotItemPayload> payloads = new ArrayList<>(items.size());
        for (OwnerTimeSlotAdapter.EditableSlot item : items) {
            payloads.add(new OwnerPitchApi.SlotItemPayload(
                    item.slotId,
                    OwnerTimeSlotAdapter.formatMinutes(item.startMinutes),
                    OwnerTimeSlotAdapter.formatMinutes(item.endMinutes),
                    item.price,
                    item.isPeakHour,
                    item.isActive
            ));
        }
        binding.tvSlotsError.setVisibility(View.GONE);
        ownerViewModel.savePitchTimeSlots(pitchId, payloads);
    }

    private int readGenDuration() {
        try {
            String raw = binding.etGenDuration.getText() == null ? "" : binding.etGenDuration.getText().toString().trim();
            return raw.isEmpty() ? 90 : Integer.parseInt(raw);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private long readGenPrice() {
        try {
            String raw = binding.etGenPrice.getText() == null ? "" : binding.etGenPrice.getText().toString().trim();
            long val = raw.isEmpty() ? Math.round(pitchBasePrice) : Long.parseLong(raw);
            return Math.max(0L, val);
        } catch (NumberFormatException e) {
            return Math.round(pitchBasePrice);
        }
    }

    private void updateGenTimeLabels() {
        binding.btnGenOpen.setText("Mở: " + OwnerTimeSlotAdapter.formatMinutes(genOpenMinutes));
        binding.btnGenClose.setText("Đóng: " + OwnerTimeSlotAdapter.formatMinutes(genCloseMinutes));
    }

    private void showInlineError(String msg) {
        binding.tvSlotsError.setText(msg);
        binding.tvSlotsError.setVisibility(View.VISIBLE);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
