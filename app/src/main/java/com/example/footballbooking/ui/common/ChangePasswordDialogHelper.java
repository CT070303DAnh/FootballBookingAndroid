package com.example.footballbooking.ui.common;

import android.content.Context;
import android.text.InputType;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import com.example.footballbooking.data.repository.SecurityRepository;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

/**
 * ChangePasswordDialogHelper — Hộp thoại Đổi mật khẩu dùng chung cho Customer và Owner.
 * Luồng bảo mật:
 * 1. Kiểm tra độ mạnh mật khẩu mới (8-128 ký tự, chữ hoa, chữ thường, số) & không trùng mật khẩu cũ.
 * 2. Re-authenticate bằng mật khẩu hiện tại trên Firebase Auth (làm mới auth_time).
 * 3. Gọi Backend POST /security/password/change cập nhật Firebase Auth + revoke_refresh_tokens().
 * 4. Đăng xuất an toàn để người dùng đăng nhập lại bằng mật khẩu mới.
 */
public final class ChangePasswordDialogHelper {

    private ChangePasswordDialogHelper() {}

    public static void show(@NonNull Fragment fragment, @NonNull Runnable onLogoutRequired) {
        if (!fragment.isAdded()) return;
        Context context = fragment.requireContext();

        TextInputLayout tilCurrent = createPasswordField(context, "Mật khẩu hiện tại");
        TextInputLayout tilNew = createPasswordField(context, "Mật khẩu mới (≥ 8 ký tự, Hoa/thường/số)");
        TextInputLayout tilConfirm = createPasswordField(context, "Xác nhận mật khẩu mới");

        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        int padH = dp(context, 20);
        int padTop = dp(context, 12);
        container.setPadding(padH, padTop, padH, 0);
        container.addView(tilCurrent);
        container.addView(tilNew);
        container.addView(tilConfirm);

        AlertDialog dialog = new MaterialAlertDialogBuilder(context)
                .setTitle("Đổi mật khẩu")
                .setMessage("Sau khi đổi mật khẩu, mọi phiên đăng nhập cũ sẽ bị thu hồi và bạn cần đăng nhập lại.")
                .setView(container)
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Đổi mật khẩu", null)
                .create();

        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    tilCurrent.setError(null);
                    tilNew.setError(null);
                    tilConfirm.setError(null);

                    String currentPass = textOf(tilCurrent);
                    String newPass = textOf(tilNew);
                    String confirmPass = textOf(tilConfirm);

                    if (currentPass.isEmpty()) {
                        tilCurrent.setError("Vui lòng nhập mật khẩu hiện tại");
                        return;
                    }
                    String strengthErr = validateStrength(newPass);
                    if (strengthErr != null) {
                        tilNew.setError(strengthErr);
                        return;
                    }
                    if (newPass.equals(currentPass)) {
                        tilNew.setError("Mật khẩu mới phải khác mật khẩu hiện tại");
                        return;
                    }
                    if (!newPass.equals(confirmPass)) {
                        tilConfirm.setError("Mật khẩu xác nhận không khớp");
                        return;
                    }

                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setText("Đang xử lý...");
                    dialog.setCancelable(false);

                    SecurityRepository.getInstance().changePassword(currentPass, newPass, resource -> {
                        if (!fragment.isAdded() || resource == null || resource.isLoading()) return;
                        dialog.setCancelable(true);
                        if (dialog.isShowing()) {
                            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setText("Đổi mật khẩu");
                        }
                        if (resource.isSuccess()) {
                            if (dialog.isShowing()) dialog.dismiss();
                            Toast.makeText(
                                    fragment.requireContext().getApplicationContext(),
                                    "Đổi mật khẩu thành công. Vui lòng đăng nhập lại bằng mật khẩu mới.",
                                    Toast.LENGTH_LONG
                            ).show();
                            onLogoutRequired.run();
                        } else {
                            String err = resource.message != null
                                    ? resource.message
                                    : "Không thể đổi mật khẩu. Vui lòng thử lại.";
                            if (err.toLowerCase().contains("hiện tại")) {
                                tilCurrent.setError(err);
                            } else {
                                tilNew.setError(err);
                            }
                        }
                    });
                }));

        dialog.show();
    }

    private static TextInputLayout createPasswordField(Context context, String hint) {
        TextInputLayout layout = new TextInputLayout(
                context, null, com.google.android.material.R.attr.textInputOutlinedStyle);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = dp(context, 10);
        layout.setLayoutParams(params);
        layout.setHint(hint);
        layout.setEndIconMode(TextInputLayout.END_ICON_PASSWORD_TOGGLE);

        TextInputEditText editText = new TextInputEditText(layout.getContext());
        editText.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        editText.setSingleLine(true);
        layout.addView(editText);
        return layout;
    }

    private static String textOf(TextInputLayout layout) {
        if (layout.getEditText() == null || layout.getEditText().getText() == null) return "";
        return layout.getEditText().getText().toString();
    }

    private static String validateStrength(String password) {
        if (password == null || password.length() < 8 || password.length() > 128) {
            return "Mật khẩu phải từ 8 đến 128 ký tự";
        }
        boolean hasUpper = false;
        boolean hasLower = false;
        boolean hasDigit = false;
        for (int i = 0; i < password.length(); i++) {
            char c = password.charAt(i);
            if (Character.isUpperCase(c)) hasUpper = true;
            else if (Character.isLowerCase(c)) hasLower = true;
            else if (Character.isDigit(c)) hasDigit = true;
        }
        if (!hasUpper || !hasLower || !hasDigit) {
            return "Mật khẩu cần ít nhất 1 chữ hoa, 1 chữ thường và 1 chữ số";
        }
        return null;
    }

    private static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
