package com.example.footballbooking.ui.owner.profile;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.example.footballbooking.data.model.User;
import com.example.footballbooking.data.repository.AuthRepository;
import com.example.footballbooking.data.repository.SecurityRepository;
import com.example.footballbooking.databinding.FragmentOwnerProfileBinding;
import com.example.footballbooking.ui.auth.LoginActivity;
import com.example.footballbooking.ui.common.ChangePasswordDialogHelper;
import com.example.footballbooking.ui.owner.OwnerViewModel;
import com.example.footballbooking.utils.Constants;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

/**
 * OwnerProfileFragment — Hồ sơ chủ sân & quản lý bảo mật:
 * - 3.2 AES-256-GCM Encrypted Bank Vault
 * - 3.3 TOTP 2FA (RFC 6238)
 * - 3.4 Argon2id Transaction PIN
 */
public class OwnerProfileFragment extends Fragment {

    private FragmentOwnerProfileBinding binding;
    private OwnerViewModel ownerViewModel;
    private boolean pinEnabled;
    private boolean totpEnabled;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentOwnerProfileBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        ownerViewModel = new ViewModelProvider(requireActivity()).get(OwnerViewModel.class);

        bindOwnerInfo();
        setupSecurityActions();
        loadSecurityStatus();
        setupLogout();
    }

    private void bindOwnerInfo() {
        User owner = ownerViewModel.getCurrentOwner();
        if (owner == null) return;

        binding.tvOwnerProfileName.setText(owner.getDisplayName());
        binding.tvOwnerProfileEmail.setText(owner.getEmail());
        binding.tvOwnerProfilePhone.setText(valueOrFallback(
                owner.getPhoneNumber(), "Chưa cập nhật"));

        String bankName = valueOrFallback(owner.getBankName(),
                Constants.DEFAULT_OWNER_BANK_NAME);
        String accountNumber = valueOrFallback(owner.getBankAccountNumber(),
                Constants.normalizeOwnerBankAccount(owner.getPhoneNumber()));
        binding.tvOwnerProfileBank.setText(bankName);
        binding.tvOwnerProfileBankAccount.setText(valueOrFallback(
                accountNumber, "Chưa cập nhật"));
        binding.chipOwnerStatus.setText("✓ Chủ sân đã xác minh");
    }

    private void setupSecurityActions() {
        binding.btnSetupTotp.setOnClickListener(v -> startTotpSetupFlow());
        binding.btnSetTransactionPin.setOnClickListener(v -> showSetPinDialog());
        binding.btnEncryptBankVault.setOnClickListener(v -> showBankVaultDialog());
        binding.btnOwnerChangePassword.setOnClickListener(v ->
                ChangePasswordDialogHelper.show(this, this::performSecureLogout));
    }

    private void loadSecurityStatus() {
        SecurityRepository.getInstance().getSecurityStatus(resource -> {
            if (!isAdded() || binding == null || resource.isLoading()) return;
            if (resource.isSuccess() && resource.data != null) {
                totpEnabled = resource.data.totpEnabled;
                pinEnabled = resource.data.pinEnabled;
                StringBuilder summary = new StringBuilder();
                summary.append("• TOTP 2FA: ").append(totpEnabled ? "Đã bật ✓" : "Chưa bật").append('\n');
                summary.append("• Mã PIN giao dịch (Argon2id): ").append(pinEnabled ? "Đã thiết lập ✓" : "Chưa đặt").append('\n');
                summary.append("• Kho STK AES-256-GCM: ").append(resource.data.bankAccountEncrypted
                        ? "Đã mã hóa (" + resource.data.bankAccountMasked + ") ✓"
                        : "Chưa mã hóa");
                binding.tvOwnerSecurityStatus.setText(summary.toString());
            } else if (resource.isError()) {
                binding.tvOwnerSecurityStatus.setText("Không thể tải trạng thái bảo mật từ backend.");
            }
        });
    }

    private void startTotpSetupFlow() {
        SecurityRepository.getInstance().setupTotp(resource -> {
            if (!isAdded() || binding == null || resource.isLoading()) return;
            if (!resource.isSuccess() || resource.data == null) {
                showMessage(resource.message != null ? resource.message : "Không thể khởi tạo TOTP");
                return;
            }
            String secret = resource.data.secret;
            EditText etCode = new EditText(requireContext());
            etCode.setHint("Nhập mã 6 số từ Google Authenticator");
            etCode.setInputType(InputType.TYPE_CLASS_NUMBER);
            LinearLayout box = paddedBox(etCode);

            AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                    .setTitle("Kích hoạt TOTP 2FA (RFC 6238)")
                    .setMessage("Thêm khóa bí mật sau vào Google Authenticator (thời gian 30 giây, SHA-1):\n\n"
                            + secret + "\n\nSau đó nhập mã 6 số để xác nhận:")
                    .setView(box)
                    .setNeutralButton("Copy khóa", (d, w) -> {
                        ClipboardManager cm = (ClipboardManager) requireContext()
                                .getSystemService(Context.CLIPBOARD_SERVICE);
                        if (cm != null) {
                            cm.setPrimaryClip(ClipData.newPlainText("TOTP Secret", secret));
                            Toast.makeText(requireContext(), "Đã copy khóa TOTP", Toast.LENGTH_SHORT).show();
                        }
                    })
                    .setNegativeButton("Hủy", null)
                    .setPositiveButton("Kích hoạt", null)
                    .create();

            dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                    .setOnClickListener(v -> {
                        String code = etCode.getText() == null ? "" : etCode.getText().toString().trim();
                        if (!code.matches("^[0-9]{6}$")) {
                            etCode.setError("Nhập đủ 6 chữ số");
                            return;
                        }
                        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
                        SecurityRepository.getInstance().enableTotp(code, enableRes -> {
                            if (!isAdded() || enableRes.isLoading()) return;
                            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                            if (enableRes.isSuccess()) {
                                dialog.dismiss();
                                showMessage("Đã bật xác thực 2 lớp TOTP 2FA thành công");
                                loadSecurityStatus();
                            } else {
                                etCode.setError(enableRes.message != null ? enableRes.message : "Mã TOTP sai");
                            }
                        });
                    }));
            dialog.show();
        });
    }

    private void showSetPinDialog() {
        EditText etCurrent = new EditText(requireContext());
        etCurrent.setHint("Mã PIN hiện tại (6 số)");
        etCurrent.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        etCurrent.setVisibility(pinEnabled ? View.VISIBLE : View.GONE);

        EditText etNewPin = new EditText(requireContext());
        etNewPin.setHint("Mã PIN mới (6 chữ số)");
        etNewPin.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);

        LinearLayout box = paddedBox(etCurrent, etNewPin);
        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(pinEnabled ? "Đổi mã PIN giao dịch" : "Đặt mã PIN giao dịch")
                .setMessage("Mã PIN được băm bằng Argon2id (19 MiB) và dùng để xác nhận thu tiền mặt.")
                .setView(box)
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Lưu mã PIN", null)
                .create();

        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String currentPin = pinEnabled && etCurrent.getText() != null
                            ? etCurrent.getText().toString().trim() : null;
                    String newPin = etNewPin.getText() == null ? "" : etNewPin.getText().toString().trim();
                    if (!newPin.matches("^[0-9]{6}$")) {
                        etNewPin.setError("Mã PIN phải gồm đúng 6 chữ số");
                        return;
                    }
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
                    SecurityRepository.getInstance().setTransactionPin(newPin, currentPin, res -> {
                        if (!isAdded() || res.isLoading()) return;
                        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                        if (res.isSuccess()) {
                            dialog.dismiss();
                            showMessage("Đã lưu mã PIN giao dịch (Argon2id)");
                            loadSecurityStatus();
                        } else {
                            etNewPin.setError(res.message != null ? res.message : "Không thể lưu PIN");
                        }
                    });
                }));
        dialog.show();
    }

    private void showBankVaultDialog() {
        User owner = ownerViewModel.getCurrentOwner();
        EditText etBank = new EditText(requireContext());
        etBank.setHint("Tên ngân hàng (VD: MB Bank)");
        etBank.setText(owner != null ? valueOrFallback(owner.getBankName(), Constants.DEFAULT_OWNER_BANK_NAME) : "MB Bank");

        EditText etAccount = new EditText(requireContext());
        etAccount.setHint("Số tài khoản nhận tiền");
        etAccount.setInputType(InputType.TYPE_CLASS_NUMBER);
        if (owner != null) {
            etAccount.setText(valueOrFallback(owner.getBankAccountNumber(),
                    Constants.normalizeOwnerBankAccount(owner.getPhoneNumber())));
        }

        LinearLayout box = paddedBox(etBank, etAccount);
        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Kho mã hóa AES-256-GCM")
                .setMessage("Số tài khoản sẽ được mã hóa bằng AES-256-GCM (AAD-bound) trước khi lưu trữ.")
                .setView(box)
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Mã hóa & Lưu", null)
                .create();

        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String bank = etBank.getText() == null ? "" : etBank.getText().toString().trim();
                    String acct = etAccount.getText() == null ? "" : etAccount.getText().toString().trim();
                    if (bank.length() < 2 || acct.length() < 6) {
                        etAccount.setError("Thông tin ngân hàng không hợp lệ");
                        return;
                    }
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
                    SecurityRepository.getInstance().saveEncryptedBankAccount(bank, acct, res -> {
                        if (!isAdded() || res.isLoading()) return;
                        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                        if (res.isSuccess() && res.data != null) {
                            dialog.dismiss();
                            binding.tvOwnerProfileBank.setText(res.data.bankName);
                            binding.tvOwnerProfileBankAccount.setText(res.data.bankAccountMasked);
                            showMessage("Đã mã hóa STK bằng AES-256-GCM");
                            loadSecurityStatus();
                        } else {
                            etAccount.setError(res.message != null ? res.message : "Lưu thất bại");
                        }
                    });
                }));
        dialog.show();
    }

    private LinearLayout paddedBox(View... views) {
        LinearLayout layout = new LinearLayout(requireContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 20, 48, 8);
        for (View v : views) layout.addView(v);
        return layout;
    }

    private void showMessage(String text) {
        if (binding != null) {
            Snackbar.make(binding.getRoot(), text, Snackbar.LENGTH_LONG).show();
        }
    }

    private String valueOrFallback(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value;
    }

    private void setupLogout() {
        binding.btnOwnerLogout.setOnClickListener(v ->
                new AlertDialog.Builder(requireContext())
                        .setTitle("Đăng xuất")
                        .setMessage("Bạn muốn đăng xuất khỏi tài khoản chủ sân?")
                        .setPositiveButton("Đăng xuất", (d, w) -> performSecureLogout())
                        .setNegativeButton("Hủy", null)
                        .show());
    }

    private void performSecureLogout() {
        if (!isAdded()) return;
        AuthRepository.getInstance().logout(requireContext(), () -> {
            if (!isAdded()) return;
            Intent intent = new Intent(requireContext(), LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            requireActivity().finish();
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
