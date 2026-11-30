
package com.example.barber_shop.ui.admin.profile;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.util.Patterns;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.NestedScrollView;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.model.User;
import com.example.barber_shop.data.repository.AdminProfileRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class AdminEditProfileActivity
        extends AppCompatActivity {

    private MaterialToolbar toolbarAdminEditProfile;

    private NestedScrollView scrollAdminEditProfileContent;

    private TextView txtAdminEditProfileAccountId;
    private TextView txtAdminEditProfileRole;
    private TextView txtAdminEditProfileErrorMessage;

    private TextInputLayout tilAdminEditProfileFullName;
    private TextInputLayout tilAdminEditProfileEmail;
    private TextInputLayout tilAdminEditProfilePhone;

    private TextInputEditText edtAdminEditProfileFullName;
    private TextInputEditText edtAdminEditProfileEmail;
    private TextInputEditText edtAdminEditProfilePhone;

    private MaterialButton btnAdminEditProfileSave;
    private MaterialButton btnAdminEditProfileCancel;
    private MaterialButton btnAdminEditProfileRetry;

    private View layoutAdminEditProfileLoading;
    private View layoutAdminEditProfileError;
    private View layoutAdminEditProfileActions;
    private View layoutAdminEditProfileSaving;

    private SessionManager sessionManager;

    private User currentAdmin;

    private String expectedAdminId;

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    private int loadGeneration = 0;

    private boolean isLoading = false;
    private boolean isSaving = false;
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
                R.layout.activity_admin_edit_profile
        );

        setupWindowInsets();
        initViews();
        setupToolbar();
        setupListeners();
        setupBackPressed();

        loadAdminProfile();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (isFinishing() || isRedirectingToLogin) {
            return;
        }

        if (!hasValidAdminSession()) {
            redirectToLogin();
            return;
        }

        if (expectedAdminId != null
                && !expectedAdminId.equals(
                sessionManager.getUserId().trim()
        )) {

            showToast(
                    "Phiên tài khoản đã thay đổi."
            );

            finish();
        }
    }

    private void setupWindowInsets() {
        View root = findViewById(
                R.id.adminEditProfileRoot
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
        toolbarAdminEditProfile = findViewById(
                R.id.toolbarAdminEditProfile
        );

        scrollAdminEditProfileContent = findViewById(
                R.id.scrollAdminEditProfileContent
        );

        txtAdminEditProfileAccountId = findViewById(
                R.id.txtAdminEditProfileAccountId
        );

        txtAdminEditProfileRole = findViewById(
                R.id.txtAdminEditProfileRole
        );

        txtAdminEditProfileErrorMessage = findViewById(
                R.id.txtAdminEditProfileErrorMessage
        );

        tilAdminEditProfileFullName = findViewById(
                R.id.tilAdminEditProfileFullName
        );

        tilAdminEditProfileEmail = findViewById(
                R.id.tilAdminEditProfileEmail
        );

        tilAdminEditProfilePhone = findViewById(
                R.id.tilAdminEditProfilePhone
        );

        edtAdminEditProfileFullName = findViewById(
                R.id.edtAdminEditProfileFullName
        );

        edtAdminEditProfileEmail = findViewById(
                R.id.edtAdminEditProfileEmail
        );

        edtAdminEditProfilePhone = findViewById(
                R.id.edtAdminEditProfilePhone
        );

        btnAdminEditProfileSave = findViewById(
                R.id.btnAdminEditProfileSave
        );

        btnAdminEditProfileCancel = findViewById(
                R.id.btnAdminEditProfileCancel
        );

        btnAdminEditProfileRetry = findViewById(
                R.id.btnAdminEditProfileRetry
        );

        layoutAdminEditProfileLoading = findViewById(
                R.id.layoutAdminEditProfileLoading
        );

        layoutAdminEditProfileError = findViewById(
                R.id.layoutAdminEditProfileError
        );

        layoutAdminEditProfileActions = findViewById(
                R.id.layoutAdminEditProfileActions
        );

        layoutAdminEditProfileSaving = findViewById(
                R.id.layoutAdminEditProfileSaving
        );
    }

    private void setupToolbar() {
        toolbarAdminEditProfile.setNavigationOnClickListener(
                view -> requestExit()
        );
    }

    private void setupListeners() {
        btnAdminEditProfileSave.setOnClickListener(
                view -> saveChanges()
        );

        btnAdminEditProfileCancel.setOnClickListener(
                view -> requestExit()
        );

        btnAdminEditProfileRetry.setOnClickListener(
                view -> loadAdminProfile()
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

    private void loadAdminProfile() {
        if (isLoading
                || isSaving
                || isRedirectingToLogin) {
            return;
        }

        if (!ensureAdminSession()) {
            return;
        }

        isLoading = true;

        final int requestGeneration =
                ++loadGeneration;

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
                        || requestGeneration != loadGeneration) {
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
                    String message = resultError.getMessage();

                    if (message == null
                            || message.trim().isEmpty()) {
                        message =
                                "Không thể tải thông tin hồ sơ Admin.";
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
                            "Thông tin hồ sơ Admin không hợp lệ."
                    );

                    return;
                }

                currentAdmin = resultAdmin;

                bindAdminProfile(resultAdmin);
                showContentState();
            });
        });
    }

    private void bindAdminProfile(
            @NonNull User admin
    ) {
        txtAdminEditProfileAccountId.setText(
                admin.getUserId()
        );

        txtAdminEditProfileRole.setText(
                "Quản trị viên"
        );

        edtAdminEditProfileFullName.setText(
                admin.getFullName()
        );

        edtAdminEditProfileEmail.setText(
                admin.getEmail()
        );

        edtAdminEditProfilePhone.setText(
                admin.getPhoneNumber()
        );

        clearInputErrors();
    }

    private void saveChanges() {
        if (isLoading
                || isSaving
                || isRedirectingToLogin) {
            return;
        }

        if (!ensureAdminSession()) {
            return;
        }

        if (currentAdmin == null) {
            showToast(
                    "Chưa có thông tin hồ sơ để cập nhật."
            );
            return;
        }

        clearInputErrors();

        String fullName = getInputText(
                edtAdminEditProfileFullName
        );

        String email = getInputText(
                edtAdminEditProfileEmail
        );

        String phoneNumber = getInputText(
                edtAdminEditProfilePhone
        );

        if (!validateInputs(
                fullName,
                email,
                phoneNumber
        )) {
            return;
        }

        if (!hasUnsavedChanges()) {
            showToast(
                    "Thông tin hồ sơ không có thay đổi."
            );

            finish();
            return;
        }

        isSaving = true;

        final int requestGeneration =
                ++loadGeneration;

        showSavingState();

        executor.execute(() -> {
            User updatedAdmin = null;
            RuntimeException saveError = null;

            try {
                updatedAdmin =
                        AdminProfileRepository
                                .updateCurrentAdminProfile(
                                        getApplicationContext(),
                                        fullName,
                                        email,
                                        phoneNumber
                                );

            } catch (RuntimeException exception) {
                saveError = exception;
            }

            final User resultAdmin = updatedAdmin;
            final RuntimeException resultError = saveError;

            runOnUiThread(() -> {
                if (!isActivityActive()
                        || requestGeneration != loadGeneration) {
                    return;
                }

                isSaving = false;

                if (!ensureAdminSession()) {
                    return;
                }

                if (resultError instanceof SecurityException) {
                    redirectToLogin();
                    return;
                }

                if (resultError != null) {
                    restoreFormState();

                    String message = resultError.getMessage();

                    if (message == null
                            || message.trim().isEmpty()) {
                        message =
                                "Không thể lưu thông tin hồ sơ.";
                    }

                    showToast(message);
                    return;
                }

                if (resultAdmin == null
                        || !resultAdmin.isAdmin()
                        || !expectedAdminId.equals(
                        resultAdmin.getUserId()
                )) {

                    restoreFormState();

                    showToast(
                            "Dữ liệu hồ sơ sau khi lưu không hợp lệ."
                    );

                    return;
                }

                currentAdmin = resultAdmin;

                showToast(
                        "Cập nhật hồ sơ Admin thành công."
                );

                setResult(RESULT_OK);
                finish();
            });
        });
    }

    private boolean validateInputs(
            String fullName,
            String email,
            String phoneNumber
    ) {
        if (fullName.isEmpty()) {
            tilAdminEditProfileFullName.setError(
                    "Vui lòng nhập họ và tên."
            );

            edtAdminEditProfileFullName.requestFocus();
            return false;
        }

        if (fullName.length() > 100) {
            tilAdminEditProfileFullName.setError(
                    "Họ và tên không được vượt quá 100 ký tự."
            );

            edtAdminEditProfileFullName.requestFocus();
            return false;
        }

        if (email.isEmpty()) {
            tilAdminEditProfileEmail.setError(
                    "Vui lòng nhập địa chỉ email."
            );

            edtAdminEditProfileEmail.requestFocus();
            return false;
        }

        if (email.length() > 254
                || !Patterns.EMAIL_ADDRESS
                .matcher(email)
                .matches()) {

            tilAdminEditProfileEmail.setError(
                    "Địa chỉ email không hợp lệ."
            );

            edtAdminEditProfileEmail.requestFocus();
            return false;
        }

        if (!phoneNumber.isEmpty()
                && !phoneNumber.matches(
                "^0[35789][0-9]{8}$"
        )) {

            tilAdminEditProfilePhone.setError(
                    "Số điện thoại không hợp lệ."
            );

            edtAdminEditProfilePhone.requestFocus();
            return false;
        }

        return true;
    }

    private void clearInputErrors() {
        tilAdminEditProfileFullName.setError(null);
        tilAdminEditProfileEmail.setError(null);
        tilAdminEditProfilePhone.setError(null);
    }

    private boolean hasUnsavedChanges() {
        if (currentAdmin == null) {
            return false;
        }

        String fullName = getInputText(
                edtAdminEditProfileFullName
        );

        String email = getInputText(
                edtAdminEditProfileEmail
        );

        String phoneNumber = getInputText(
                edtAdminEditProfilePhone
        );

        return !fullName.equals(
                currentAdmin.getFullName()
        ) || !email.equals(
                currentAdmin.getEmail()
        ) || !phoneNumber.equals(
                currentAdmin.getPhoneNumber()
        );
    }

    private void requestExit() {
        if (isSaving) {
            showToast(
                    "Đang lưu hồ sơ, vui lòng hoàn tất thao tác."
            );
            return;
        }

        if (isLoading || !hasUnsavedChanges()) {
            finish();
            return;
        }

        showDiscardChangesConfirmation();
    }

    private void showDiscardChangesConfirmation() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Hủy chỉnh sửa?")
                .setMessage(
                        "Bạn có thay đổi chưa được lưu. "
                                + "Bạn có muốn rời màn hình "
                                + "và bỏ những thay đổi này không?"
                )
                .setNegativeButton(
                        "Tiếp tục chỉnh sửa",
                        (dialog, which) -> dialog.dismiss()
                )
                .setPositiveButton(
                        "Bỏ thay đổi",
                        (dialog, which) -> finish()
                )
                .show();
    }

    private void showLoadingState() {
        scrollAdminEditProfileContent.setVisibility(
                View.GONE
        );

        layoutAdminEditProfileActions.setVisibility(
                View.GONE
        );

        layoutAdminEditProfileError.setVisibility(
                View.GONE
        );

        layoutAdminEditProfileLoading.setVisibility(
                View.VISIBLE
        );
    }

    private void showContentState() {
        layoutAdminEditProfileLoading.setVisibility(
                View.GONE
        );

        layoutAdminEditProfileError.setVisibility(
                View.GONE
        );

        layoutAdminEditProfileSaving.setVisibility(
                View.GONE
        );

        scrollAdminEditProfileContent.setVisibility(
                View.VISIBLE
        );

        layoutAdminEditProfileActions.setVisibility(
                View.VISIBLE
        );

        setFormEnabled(true);
    }

    private void showErrorState(
            String message
    ) {
        layoutAdminEditProfileLoading.setVisibility(
                View.GONE
        );

        scrollAdminEditProfileContent.setVisibility(
                View.GONE
        );

        layoutAdminEditProfileActions.setVisibility(
                View.GONE
        );

        txtAdminEditProfileErrorMessage.setText(
                message
        );

        layoutAdminEditProfileError.setVisibility(
                View.VISIBLE
        );
    }

    private void showSavingState() {
        setFormEnabled(false);

        layoutAdminEditProfileSaving.setVisibility(
                View.VISIBLE
        );
    }

    private void restoreFormState() {
        layoutAdminEditProfileSaving.setVisibility(
                View.GONE
        );

        setFormEnabled(true);
    }

    private void setFormEnabled(
            boolean enabled
    ) {
        edtAdminEditProfileFullName.setEnabled(
                enabled
        );

        edtAdminEditProfileEmail.setEnabled(
                enabled
        );

        edtAdminEditProfilePhone.setEnabled(
                enabled
        );

        btnAdminEditProfileSave.setEnabled(
                enabled
        );

        btnAdminEditProfileCancel.setEnabled(
                enabled
        );
    }

    @NonNull
    private String getInputText(
            TextInputEditText editText
    ) {
        Editable editable = editText.getText();

        if (editable == null) {
            return "";
        }

        return editable.toString().trim();
    }

    private boolean hasValidAdminSession() {
        if (sessionManager == null
                || !sessionManager.isAdmin()) {
            return false;
        }

        String userId = sessionManager.getUserId();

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
        loadGeneration++;

        Intent intent = new Intent(
                AdminEditProfileActivity.this,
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
            @NonNull String message
    ) {
        Toast.makeText(
                this,
                message,
                Toast.LENGTH_SHORT
        ).show();
    }

    @Override
    protected void onDestroy() {
        loadGeneration++;

        executor.shutdown();

        super.onDestroy();
    }
}
