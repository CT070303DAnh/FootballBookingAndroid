package com.example.footballbooking.ui.owner.booking;

import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.footballbooking.data.model.Booking;
import com.example.footballbooking.databinding.FragmentAdminBookingBinding;
import com.example.footballbooking.ui.common.chat.ChatActivity;
import com.example.footballbooking.ui.common.adapter.OwnerBookingAdapter;
import com.example.footballbooking.ui.owner.OwnerViewModel;
import com.example.footballbooking.utils.BookingExpiryWorker;
import com.example.footballbooking.utils.Constants;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.tabs.TabLayout;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * OwnerBookingFragment — Duyệt đơn đặt sân cho Chủ sân.
 * Tái sử dụng layout fragment_admin_booking.xml và AdminBookingAdapter.
 * Chỉ hiển thị đơn thuộc sân của Owner (filter bởi OwnerRepository).
 */
public class OwnerBookingFragment extends Fragment
        implements OwnerBookingAdapter.OnOwnerBookingActionListener {

    private FragmentAdminBookingBinding binding;
    private OwnerViewModel ownerViewModel;
    private OwnerBookingAdapter adapter;

    private List<Booking> allBookings = new ArrayList<>();
    private int currentTab = 0;
    private final android.os.Handler clockHandler =
            new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable clockRefresh = new Runnable() {
        @Override
        public void run() {
            if (binding != null && adapter != null) {
                adapter.refreshTimeSensitiveState();
                clockHandler.postDelayed(this, 30_000L);
            }
        }
    };

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             ViewGroup container, Bundle savedInstanceState) {
        // Tái sử dụng layout Admin Booking
        binding = FragmentAdminBookingBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        ownerViewModel = new ViewModelProvider(requireActivity()).get(OwnerViewModel.class);

        adapter = new OwnerBookingAdapter(this);
        binding.rvAdminBookings.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvAdminBookings.setAdapter(adapter);

        binding.tabLayoutBooking.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                currentTab = tab.getPosition();
                filterAndUpdate();
            }
            @Override public void onTabUnselected(TabLayout.Tab tab) {}
            @Override public void onTabReselected(TabLayout.Tab tab) {}
        });

        // Tự động từ chối đơn quá hạn trước khi hiển thị danh sách
        BookingExpiryWorker.autoRejectExpiredBookings(() -> {
            if (isAdded() && ownerViewModel != null) {
                observeViewModel();
            }
        });
    }

    private void observeViewModel() {
        ownerViewModel.getMyBookings().observe(getViewLifecycleOwner(), resource -> {
            if (resource == null) return;
            binding.progressAdminBooking.setVisibility(
                    resource.isLoading() ? View.VISIBLE : View.GONE);
            if (resource.isSuccess() && resource.data != null) {
                allBookings = resource.data;
                filterAndUpdate();
            } else if (resource.isError()) {
                Snackbar.make(binding.getRoot(), resource.message, Snackbar.LENGTH_LONG).show();
            }
        });

        ownerViewModel.getActionResult().observe(getViewLifecycleOwner(), resource -> {
            if (resource != null && resource.isSuccess())
                Snackbar.make(binding.getRoot(), "✅ Thao tác thành công", Snackbar.LENGTH_SHORT).show();
            else if (resource != null && resource.isError())
                Snackbar.make(binding.getRoot(), "Lỗi: " + resource.message, Snackbar.LENGTH_LONG).show();
        });
    }

    @Override
    public void onStart() {
        super.onStart();
        clockHandler.removeCallbacks(clockRefresh);
        clockHandler.post(clockRefresh);
    }

    @Override
    public void onStop() {
        clockHandler.removeCallbacks(clockRefresh);
        super.onStop();
    }

    private void filterAndUpdate() {
        List<Booking> filtered;
        switch (currentTab) {
            case 1:
                filtered = allBookings.stream()
                        .filter(b -> Constants.STATUS_PENDING.equals(b.getBookingStatus()))
                        .collect(Collectors.toList());
                break;
            case 2:
                filtered = allBookings.stream()
                        .filter(b -> Constants.STATUS_APPROVED.equals(b.getBookingStatus()))
                        .collect(Collectors.toList());
                break;
            case 3:
                filtered = allBookings.stream()
                        .filter(b -> Constants.STATUS_REJECTED.equals(b.getBookingStatus())
                                || Constants.STATUS_CANCELLED.equals(b.getBookingStatus()))
                        .collect(Collectors.toList());
                break;
            default:
                filtered = allBookings;
        }

        boolean isEmpty = filtered.isEmpty();
        binding.rvAdminBookings.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
        binding.layoutAdminBookingEmpty.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
        if (!isEmpty) adapter.submitList(new ArrayList<>(filtered));
    }

    @Override
    public void onApprove(Booking booking) {
        new AlertDialog.Builder(requireContext())
                .setTitle("Duyệt đơn?")
                .setMessage("Xác nhận duyệt đơn của " + booking.getCustomerName()
                        + "\n🏟️ " + booking.getPitchName()
                        + "\n⏰ " + booking.getStartTime() + " - " + booking.getBookingDate())
                .setPositiveButton("✓ Duyệt", (d, w) -> ownerViewModel.approveBooking(booking))
                .setNegativeButton("Hủy", null)
                .show();
    }

    @Override
    public void onReject(Booking booking) {
        EditText etReason = new EditText(requireContext());
        etReason.setHint("Lý do từ chối");
        etReason.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        LinearLayout container = new LinearLayout(requireContext());
        container.setPadding(48, 24, 48, 0);
        container.addView(etReason);

        new AlertDialog.Builder(requireContext())
                .setTitle("Từ chối đơn đặt sân")
                .setView(container)
                .setPositiveButton("Từ chối", (d, w) -> {
                    String reason = etReason.getText().toString().trim();
                    if (reason.isEmpty()) {
                        Snackbar.make(binding.getRoot(), "Nhập lý do từ chối", Snackbar.LENGTH_SHORT).show();
                        return;
                    }
                    ownerViewModel.rejectBooking(booking, reason);
                })
                .setNegativeButton("Hủy", null).show();
    }

    @Override
    public void onMatchStatusChange(String bookingId, String newStatus) {
        ownerViewModel.updateMatchStatus(bookingId, newStatus);
    }

    @Override
    public void onConfirmCashPayment(Booking booking) {
        com.example.footballbooking.data.repository.SecurityRepository.getInstance()
                .getSecurityStatus(statusRes -> {
                    if (!isAdded() || statusRes.isLoading()) return;
                    boolean requiresPin = statusRes.isSuccess() && statusRes.data != null && statusRes.data.pinEnabled;
                    boolean requiresTotp = statusRes.isSuccess() && statusRes.data != null && statusRes.data.totpEnabled;
                    if (requiresPin || requiresTotp) {
                        showStepUpCashConfirmDialog(booking, requiresPin);
                    } else {
                        new AlertDialog.Builder(requireContext())
                                .setTitle("Xác nhận đã nhận tiền")
                                .setMessage("Xác nhận đã nhận đủ "
                                        + java.text.NumberFormat.getNumberInstance(new java.util.Locale("vi", "VN"))
                                        .format((long) booking.getTotalAmount())
                                        + "đ tiền mặt từ khách hàng?")
                                .setPositiveButton("Xác nhận", (dialog, which) ->
                                        ownerViewModel.confirmCashPayment(booking))
                                .setNegativeButton("Hủy", null)
                                .show();
                    }
                });
    }

    private void showStepUpCashConfirmDialog(Booking booking, boolean usePin) {
        EditText etCode = new EditText(requireContext());
        etCode.setHint(usePin ? "Nhập mã PIN giao dịch 6 số" : "Nhập mã TOTP 6 số");
        etCode.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        LinearLayout container = new LinearLayout(requireContext());
        container.setPadding(48, 24, 48, 0);
        container.addView(etCode);

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle(usePin ? "Xác thực PIN (Argon2id)" : "Xác thực TOTP 2FA")
                .setMessage("Xác nhận thu "
                        + java.text.NumberFormat.getNumberInstance(new java.util.Locale("vi", "VN"))
                        .format((long) booking.getTotalAmount())
                        + "đ tiền mặt.")
                .setView(container)
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Xác nhận", null)
                .create();

        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String code = etCode.getText() == null ? "" : etCode.getText().toString().trim();
            if (!code.matches("^[0-9]{6}$")) {
                etCode.setError("Vui lòng nhập đúng 6 chữ số");
                return;
            }
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
            java.util.function.Consumer<com.example.footballbooking.utils.Resource<
                    com.example.footballbooking.data.remote.api.SecurityApi.StepUpTokenResponse>> handler = res -> {
                if (!isAdded() || res.isLoading()) return;
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                if (res.isSuccess() && res.data != null && res.data.stepUpToken != null) {
                    dialog.dismiss();
                    ownerViewModel.confirmCashPayment(booking, res.data.stepUpToken);
                } else {
                    etCode.setError(res.message != null ? res.message : "Xác thực bước hai thất bại");
                }
            };
            if (usePin) {
                com.example.footballbooking.data.repository.SecurityRepository.getInstance()
                        .verifyTransactionPin(code, "cash_confirm", handler);
            } else {
                com.example.footballbooking.data.repository.SecurityRepository.getInstance()
                        .verifyTotp(code, "cash_confirm", handler);
            }
        }));
        dialog.show();
    }

    @Override
    public void onChatClick(Booking booking) {
        if (booking == null || booking.getBookingId() == null) return;
        android.content.Intent intent = new android.content.Intent(
                requireContext(), ChatActivity.class);
        intent.putExtra(Constants.EXTRA_BOOKING_ID, booking.getBookingId());
        startActivity(intent);
    }

    @Override
    public void onDestroyView() {
        clockHandler.removeCallbacks(clockRefresh);
        super.onDestroyView();
        binding = null;
    }
}
