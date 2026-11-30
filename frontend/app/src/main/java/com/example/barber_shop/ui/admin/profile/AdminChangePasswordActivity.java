
package com.example.barber_shop.ui.admin.profile;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.NestedScrollView;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.model.User;
import com.example.barber_shop.data.repository.AdminProfileRepository;
import com.example.barber_shop.data.repository.AuthRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class AdminChangePasswordActivity
        extends AppCompatActivity {

    private static final int MIN_PASSWORD_LENGTH = 8;
    private static final int MAX_PASSWORD_LENGTH = 128;

    private MaterialToolbar toolbarAdminChangePassword;

    private NestedScrollView scrollAdminChangePasswordContent;

    private TextView txtAdminChangePasswordEmail;
    private TextView txtAdminChangePasswordRole;
    private TextView txtAdminChangePasswordErrorMessage;

    private TextInputLayout tilAdminChangePasswordCurrent;
    private TextInputLayout tilAdminChangePasswordNew;
    private TextInputLayout tilAdminChangePasswordConfirm;

    private TextInputEditText edtAdminChangePasswordCurrent;
    private TextInputEditText edtAdminChangePasswordNew;
    private TextInputEditText edtAdminChangePasswordConfirm;

    private MaterialButton btnAdminChangePasswordSave;
    private MaterialButton btnAdminChangePasswordCancel;
    private MaterialButton btnAdminChangePasswordRetry;

    private View layoutAdminChangePasswordLoading;
    private View layoutAdminChangePasswordError;
    private View layoutAdminChangePasswordActions;
    private View layoutAdminChangePasswordSaving;

    private SessionManager sessionManager;

    private String expectedAdminId;

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    private int requestGeneration = 0;

    private boolean isLoading = false;
    private boolean isSaving = false;
    private boolean isAccountLoaded = false;
    private boolean isRedirectingToLogin = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);

        if (!hasValidAdminSession()) {
            redirectToLogin();
            return;
        }

        expectedAdminId =
                sessionManager.getUserId().trim();

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_admin_change_password
        );

        setupWindowInsets();
        initViews();
        setupPasswordFieldSecurity();
        setupToolbar();
        setupListeners();
        setupBackPressed();

        loadAdminAccount();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (isFinishing() || isRedirectingToLogin) {
            return;
        }

        ensureAdminSession();
    }

    private void setupWindowInsets() {
        View root = findViewById(
                R.id.adminChangePasswordRoot
        );

        final int initialLeft =
                root.getPaddingLeft();

        final int initialTop =
                root.getPaddingTop();

        final int initialRight =
                root.getPaddingRight();

        final int initialBottom =
                root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (view, windowInsets) -> {

                    Insets insets = windowInsets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
                    );

                    view.setPadding(
                            initialLeft + insets.left,
                            initialTop + insets.top,
                            initialRight + insets.right,
                            initialBottom + insets.bottom
                    );

                    return windowInsets;
                }
        );

        ViewCompat.requestApplyInsets(root);
    }

    private void initViews() {
        toolbarAdminChangePassword = findViewById(
                R.id.toolbarAdminChangePassword
        );

        scrollAdminChangePasswordContent = findViewById(
                R.id.scrollAdminChangePasswordContent
        );

        txtAdminChangePasswordEmail = findViewById(
                R.id.txtAdminChangePasswordEmail
        );

        txtAdminChangePasswordRole = findViewById(
                R.id.txtAdminChangePasswordRole
        );

        txtAdminChangePasswordErrorMessage = findViewById(
                R.id.txtAdminChangePasswordErrorMessage
        );

        tilAdminChangePasswordCurrent = findViewById(
                R.id.tilAdminChangePasswordCurrent
        );

        tilAdminChangePasswordNew = findViewById(
                R.id.tilAdminChangePasswordNew
        );

        tilAdminChangePasswordConfirm = findViewById(
                R.id.tilAdminChangePasswordConfirm
        );

        edtAdminChangePasswordCurrent = findViewById(
                R.id.edtAdminChangePasswordCurrent
        );

        edtAdminChangePasswordNew = findViewById(
                R.id.edtAdminChangePasswordNew
        );

        edtAdminChangePasswordConfirm = findViewById(
                R.id.edtAdminChangePasswordConfirm
        );

        btnAdminChangePasswordSave = findViewById(
                R.id.btnAdminChangePasswordSave
        );

        btnAdminChangePasswordCancel = findViewById(
                R.id.btnAdminChangePasswordCancel
        );

        btnAdminChangePasswordRetry = findViewById(
                R.id.btnAdminChangePasswordRetry
        );

        layoutAdminChangePasswordLoading = findViewById(
                R.id.layoutAdminChangePasswordLoading
        );

        layoutAdminChangePasswordError = findViewById(
                R.id.layoutAdminChangePasswordError
        );

        layoutAdminChangePasswordActions = findViewById(
                R.id.layoutAdminChangePasswordActions
        );

        layoutAdminChangePasswordSaving = findViewById(
                R.id.layoutAdminChangePasswordSaving
        );
    }

    private void setupPasswordFieldSecurity() {
        edtAdminChangePasswordCurrent.setSaveEnabled(
                false
        );

        edtAdminChangePasswordNew.setSaveEnabled(
                false
        );

        edtAdminChangePasswordConfirm.setSaveEnabled(
                false
        );
    }

    private void setupToolbar() {
        toolbarAdminChangePassword
                .setNavigationOnClickListener(
                        view -> requestExit()
                );
    }

    private void setupListeners() {
        btnAdminChangePasswordSave.setOnClickListener(
                view -> changePassword()
        );

        btnAdminChangePasswordCancel.setOnClickListener(
                view -> requestExit()
        );

        btnAdminChangePasswordRetry.setOnClickListener(
                view -> loadAdminAccount()
        );
    }

    private void setupBackPressed() {
        getOnBackPressedDispatcher().addCallback(
                this,
                new OnBackPressedCallback(true) {
                    @Override
                    public void handleOnBackPressed() {
                        requestExit();
                    }
                }
        );
    }

    private void loadAdminAccount() {
        if (isLoading
                || isSaving
                || isRedirectingToLogin) {
            return;
        }

        if (!ensureAdminSession()) {
            return;
        }

        isLoading = true;
        isAccountLoaded = false;

        final int currentGeneration =
                ++requestGeneration;

        showLoadingState();

        executor.execute(() -> {
            User loadedAdmin = null;
            RuntimeException loadError = null;

            try {
                loadedAdmin =
                        AdminProfileRepository.getCurrentAdmin(
                                getApplicationContext()
                        );

            } catch (RuntimeException exception) {
                loadError = exception;
            }

            final User resultAdmin = loadedAdmin;
            final RuntimeException resultError = loadError;

            runOnUiThread(() -> {
                if (!isActivityActive()
                        || currentGeneration != requestGeneration) {
                    return;
                }

                isLoading = false;

                if (!ensureAdminSession()) {
                    return;
                }

                if (resultError instanceof SecurityException) {
                    redirectToLogin();
                    return;
                }

                if (resultError != null) {
                    String message =
                            resultError.getMessage();

                    if (message == null
                            || message.trim().isEmpty()) {
                        message =
                                "Không thể tải thông tin tài khoản Admin.";
                    }

                    showErrorState(message);
                    return;
                }

                if (resultAdmin == null
                        || !resultAdmin.isAdmin()
                        || !expectedAdminId.equals(
                        resultAdmin.getUserId()
                )) {

                    showErrorState(
                            "Thông tin tài khoản Admin không hợp lệ."
                    );
                    return;
                }

                bindAdminAccount(resultAdmin);

                isAccountLoaded = true;

                showContentState();
            });
        });
    }

    private void bindAdminAccount(
            User admin
    ) {
        txtAdminChangePasswordEmail.setText(
                admin.getEmail()
        );

        txtAdminChangePasswordRole.setText(
                "Quản trị viên"
        );

        clearPasswordFields();
        clearInputErrors();
    }

    private void changePassword() {
        if (isLoading
                || isSaving
                || isRedirectingToLogin) {
            return;
        }

        if (!ensureAdminSession()) {
            return;
        }

        if (!isAccountLoaded) {
            showToast(
                    "Chưa tải được thông tin tài khoản Admin."
            );
            return;
        }

        clearInputErrors();

        String currentPassword = getPasswordText(
                edtAdminChangePasswordCurrent
        );

        String newPassword = getPasswordText(
                edtAdminChangePasswordNew
        );

        String confirmPassword = getPasswordText(
                edtAdminChangePasswordConfirm
        );

        if (!validateInputs(
                currentPassword,
                newPassword,
                confirmPassword
        )) {
            return;
        }

        isSaving = true;

        final int currentGeneration =
                ++requestGeneration;

        showSavingState();

        executor.execute(() -> {
            AuthRepository.AuthResult authResult = null;
            RuntimeException saveError = null;

            try {
                authResult =
                        AuthRepository.changeCurrentUserPassword(
                                getApplicationContext(),
                                currentPassword,
                                newPassword
                        );

            } catch (RuntimeException exception) {
                saveError = exception;
            }

            final AuthRepository.AuthResult result =
                    authResult;

            final RuntimeException resultError =
                    saveError;

            runOnUiThread(() -> {
                if (!isActivityActive()
                        || currentGeneration != requestGeneration) {
                    return;
                }

                isSaving = false;

                if (!ensureAdminSession()) {
                    return;
                }

                restoreFormState();

                if (resultError != null) {
                    clearPasswordFields();

                    showToast(
                            "Không thể xử lý yêu cầu đổi mật khẩu."
                    );
                    return;
                }

                if (result == null) {
                    clearPasswordFields();

                    showToast(
                            "Không nhận được kết quả xác thực."
                    );
                    return;
                }

                if (result.getStatus()
                        == AuthRepository.AuthStatus.SESSION_INVALID) {

                    clearPasswordFields();
                    redirectToLogin();
                    return;
                }

                if (result.isSuccess()) {
                    clearPasswordFields();

                    showToast(
                            "Đổi mật khẩu thành công."
                    );

                    setResult(RESULT_OK);
                    finish();
                    return;
                }

                if (result.getStatus()
                        == AuthRepository.AuthStatus.NOT_IMPLEMENTED) {

                    clearPasswordFields();

                    showBackendUnavailableDialog(
                            result.getMessage()
                    );
                    return;
                }

                String message = result.getMessage();

                if (message == null
                        || message.trim().isEmpty()) {
                    message =
                            "Không thể thay đổi mật khẩu.";
                }

                showToast(message);
            });
        });
    }

    private boolean validateInputs(
            String currentPassword,
            String newPassword,
            String confirmPassword
    ) {
        if (currentPassword.isEmpty()) {
            tilAdminChangePasswordCurrent.setError(
                    "Vui lòng nhập mật khẩu hiện tại."
            );

            edtAdminChangePasswordCurrent.requestFocus();
            return false;
        }

        if (currentPassword.length()
                > MAX_PASSWORD_LENGTH) {

            tilAdminChangePasswordCurrent.setError(
                    "Mật khẩu hiện tại vượt quá độ dài cho phép."
            );

            edtAdminChangePasswordCurrent.requestFocus();
            return false;
        }

        if (newPassword.isEmpty()) {
            tilAdminChangePasswordNew.setError(
                    "Vui lòng nhập mật khẩu mới."
            );

            edtAdminChangePasswordNew.requestFocus();
            return false;
        }

        if (newPassword.length()
                < MIN_PASSWORD_LENGTH) {

            tilAdminChangePasswordNew.setError(
                    "Mật khẩu mới phải có ít nhất 8 ký tự."
            );

            edtAdminChangePasswordNew.requestFocus();
            return false;
        }

        if (newPassword.length()
                > MAX_PASSWORD_LENGTH) {

            tilAdminChangePasswordNew.setError(
                    "Mật khẩu mới không được vượt quá 128 ký tự."
            );

            edtAdminChangePasswordNew.requestFocus();
            return false;
        }

        if (newPassword.equals(currentPassword)) {
            tilAdminChangePasswordNew.setError(
                    "Mật khẩu mới phải khác mật khẩu hiện tại."
            );

            edtAdminChangePasswordNew.requestFocus();
            return false;
        }

        if (confirmPassword.isEmpty()) {
            tilAdminChangePasswordConfirm.setError(
                    "Vui lòng xác nhận mật khẩu mới."
            );

            edtAdminChangePasswordConfirm.requestFocus();
            return false;
        }

        if (!newPassword.equals(confirmPassword)) {
            tilAdminChangePasswordConfirm.setError(
                    "Xác nhận mật khẩu mới không khớp."
            );

            edtAdminChangePasswordConfirm.requestFocus();
            return false;
        }

        return true;
    }

    private void clearInputErrors() {
        tilAdminChangePasswordCurrent.setError(null);
        tilAdminChangePasswordNew.setError(null);
        tilAdminChangePasswordConfirm.setError(null);
    }

    private void clearPasswordFields() {
        edtAdminChangePasswordCurrent.setText("");
        edtAdminChangePasswordNew.setText("");
        edtAdminChangePasswordConfirm.setText("");
    }

    private String getPasswordText(
            TextInputEditText editText
    ) {
        Editable editable = editText.getText();

        if (editable == null) {
            return "";
        }

        return editable.toString();
    }

    private boolean hasEnteredPassword() {
        if (edtAdminChangePasswordCurrent == null
                || edtAdminChangePasswordNew == null
                || edtAdminChangePasswordConfirm == null) {
            return false;
        }

        return !getPasswordText(
                edtAdminChangePasswordCurrent
        ).isEmpty()
                || !getPasswordText(
                edtAdminChangePasswordNew
        ).isEmpty()
                || !getPasswordText(
                edtAdminChangePasswordConfirm
        ).isEmpty();
    }

    private void requestExit() {
        if (isSaving) {
            showToast(
                    "Đang xử lý yêu cầu đổi mật khẩu."
            );
            return;
        }

        if (isLoading || !hasEnteredPassword()) {
            finish();
            return;
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle("Hủy đổi mật khẩu?")
                .setMessage(
                        "Các mật khẩu đã nhập sẽ không được lưu. "
                                + "Bạn có chắc chắn muốn thoát?"
                )
                .setNegativeButton(
                        "Tiếp tục chỉnh sửa",
                        (dialog, which) -> dialog.dismiss()
                )
                .setPositiveButton(
                        "Thoát",
                        (dialog, which) -> {
                            clearPasswordFields();
                            finish();
                        }
                )
                .show();
    }

    private void showBackendUnavailableDialog(
            String message
    ) {
        String displayMessage = message;

        if (displayMessage == null
                || displayMessage.trim().isEmpty()) {
            displayMessage =
                    "Chức năng đổi mật khẩu chưa được "
                            + "kết nối với Backend.";
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle("Chưa thể đổi mật khẩu")
                .setMessage(displayMessage)
                .setPositiveButton(
                        "Đã hiểu",
                        (dialog, which) -> dialog.dismiss()
                )
                .show();
    }

    private void showLoadingState() {
        scrollAdminChangePasswordContent.setVisibility(
                View.GONE
        );

        layoutAdminChangePasswordActions.setVisibility(
                View.GONE
        );

        layoutAdminChangePasswordError.setVisibility(
                View.GONE
        );

        layoutAdminChangePasswordLoading.setVisibility(
                View.VISIBLE
        );
    }

    private void showContentState() {
        layoutAdminChangePasswordLoading.setVisibility(
                View.GONE
        );

        layoutAdminChangePasswordError.setVisibility(
                View.GONE
        );

        scrollAdminChangePasswordContent.setVisibility(
                View.VISIBLE
        );

        layoutAdminChangePasswordActions.setVisibility(
                View.VISIBLE
        );

        layoutAdminChangePasswordSaving.setVisibility(
                View.GONE
        );

        setFormEnabled(true);
    }

    private void showErrorState(
            String message
    ) {
        layoutAdminChangePasswordLoading.setVisibility(
                View.GONE
        );

        scrollAdminChangePasswordContent.setVisibility(
                View.GONE
        );

        layoutAdminChangePasswordActions.setVisibility(
                View.GONE
        );

        txtAdminChangePasswordErrorMessage.setText(
                message
        );

        layoutAdminChangePasswordError.setVisibility(
                View.VISIBLE
        );
    }

    private void showSavingState() {
        setFormEnabled(false);

        layoutAdminChangePasswordSaving.setVisibility(
                View.VISIBLE
        );
    }

    private void restoreFormState() {
        layoutAdminChangePasswordSaving.setVisibility(
                View.GONE
        );

        setFormEnabled(true);
    }

    private void setFormEnabled(
            boolean enabled
    ) {
        edtAdminChangePasswordCurrent.setEnabled(
                enabled
        );

        edtAdminChangePasswordNew.setEnabled(
                enabled
        );

        edtAdminChangePasswordConfirm.setEnabled(
                enabled
        );

        btnAdminChangePasswordSave.setEnabled(
                enabled
        );

        btnAdminChangePasswordCancel.setEnabled(
                enabled
        );
    }

    private boolean hasValidAdminSession() {
        if (sessionManager == null
                || !sessionManager.isAdmin()) {
            return false;
        }

        String userId =
                sessionManager.getUserId();

        return userId != null
                && !userId.trim().isEmpty();
    }

    private boolean ensureAdminSession() {
        if (!hasValidAdminSession()) {
            redirectToLogin();
            return false;
        }

        String currentAdminId =
                sessionManager.getUserId().trim();

        if (expectedAdminId != null
                && !expectedAdminId.equals(currentAdminId)) {

            showToast(
                    "Phiên tài khoản đã thay đổi."
            );

            finish();
            return false;
        }

        return true;
    }

    private void redirectToLogin() {
        if (isFinishing() || isDestroyed()) {
            return;
        }

        isRedirectingToLogin = true;
        requestGeneration++;

        Intent intent = new Intent(
                AdminChangePasswordActivity.this,
                LoginActivity.class
        );

        intent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);
        finish();
    }

    private boolean isActivityActive() {
        return !isFinishing()
                && !isDestroyed()
                && !isRedirectingToLogin;
    }

    private void showToast(
            String message
    ) {
        Toast.makeText(
                this,
                message,
                Toast.LENGTH_SHORT
        ).show();
    }

    @Override
    protected void onDestroy() {
        requestGeneration++;

        executor.shutdownNow();

        super.onDestroy();
    }
}

