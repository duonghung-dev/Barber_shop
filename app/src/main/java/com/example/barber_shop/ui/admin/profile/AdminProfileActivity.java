
package com.example.barber_shop.ui.admin.profile;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.NestedScrollView;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.model.User;
import com.example.barber_shop.data.repository.AdminProfileRepository;
import com.example.barber_shop.ui.admin.settings.AdminSettingsActivity;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class AdminProfileActivity
        extends AppCompatActivity {

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private MaterialToolbar toolbarAdminProfile;

    private NestedScrollView scrollAdminProfileContent;

    private TextView txtAdminProfileAvatarInitial;
    private TextView txtAdminProfileName;
    private TextView txtAdminProfileRole;
    private TextView txtAdminProfileAccountId;

    private TextView txtAdminProfileFullName;
    private TextView txtAdminProfileEmail;
    private TextView txtAdminProfilePhone;
    private TextView txtAdminProfileAccountRole;

    private View cardAdminProfileEdit;
    private View cardAdminProfileChangePassword;
    private View cardAdminProfileSettings;

    private View btnAdminProfileLogout;
    private View btnAdminProfileRetry;

    private View layoutAdminProfileLoading;
    private View layoutAdminProfileError;

    private TextView txtAdminProfileErrorTitle;
    private TextView txtAdminProfileErrorMessage;

    private SessionManager sessionManager;

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    private int loadGeneration = 0;

    private boolean isLoading = false;
    private boolean isRedirectingToLogin = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);

        if (!hasValidAdminSession()) {
            redirectToLogin();
            return;
        }

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_admin_profile
        );

        setupWindowInsets();
        initViews();
        setupToolbar();
        setupListeners();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (isFinishing()
                || isRedirectingToLogin) {
            return;
        }

        if (!hasValidAdminSession()) {
            redirectToLogin();
            return;
        }

        if (scrollAdminProfileContent != null) {
            loadAdminProfile();
        }
    }

    private void setupWindowInsets() {
        View root = findViewById(
                R.id.adminProfileRoot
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
        toolbarAdminProfile = findViewById(
                R.id.toolbarAdminProfile
        );

        scrollAdminProfileContent = findViewById(
                R.id.scrollAdminProfileContent
        );

        txtAdminProfileAvatarInitial = findViewById(
                R.id.txtAdminProfileAvatarInitial
        );

        txtAdminProfileName = findViewById(
                R.id.txtAdminProfileName
        );

        txtAdminProfileRole = findViewById(
                R.id.txtAdminProfileRole
        );

        txtAdminProfileAccountId = findViewById(
                R.id.txtAdminProfileAccountId
        );

        txtAdminProfileFullName = findViewById(
                R.id.txtAdminProfileFullName
        );

        txtAdminProfileEmail = findViewById(
                R.id.txtAdminProfileEmail
        );

        txtAdminProfilePhone = findViewById(
                R.id.txtAdminProfilePhone
        );

        txtAdminProfileAccountRole = findViewById(
                R.id.txtAdminProfileAccountRole
        );

        cardAdminProfileEdit = findViewById(
                R.id.cardAdminProfileEdit
        );

        cardAdminProfileChangePassword = findViewById(
                R.id.cardAdminProfileChangePassword
        );

        cardAdminProfileSettings = findViewById(
                R.id.cardAdminProfileSettings
        );

        btnAdminProfileLogout = findViewById(
                R.id.btnAdminProfileLogout
        );

        btnAdminProfileRetry = findViewById(
                R.id.btnAdminProfileRetry
        );

        layoutAdminProfileLoading = findViewById(
                R.id.layoutAdminProfileLoading
        );

        layoutAdminProfileError = findViewById(
                R.id.layoutAdminProfileError
        );

        txtAdminProfileErrorTitle = findViewById(
                R.id.txtAdminProfileErrorTitle
        );

        txtAdminProfileErrorMessage = findViewById(
                R.id.txtAdminProfileErrorMessage
        );
    }

    private void setupToolbar() {
        toolbarAdminProfile.setNavigationOnClickListener(
                view -> getOnBackPressedDispatcher()
                        .onBackPressed()
        );
    }

    private void setupListeners() {
        cardAdminProfileEdit.setOnClickListener(
                view -> openEditProfile()
        );

        cardAdminProfileChangePassword.setOnClickListener(
                view -> openChangePassword()
        );

        cardAdminProfileSettings.setOnClickListener(
                view -> openSettings()
        );

        btnAdminProfileLogout.setOnClickListener(
                view -> showLogoutConfirmation()
        );

        btnAdminProfileRetry.setOnClickListener(
                view -> loadAdminProfile()
        );
    }

    private void loadAdminProfile() {
        if (isLoading || isRedirectingToLogin) {
            return;
        }

        if (!hasValidAdminSession()) {
            redirectToLogin();
            return;
        }

        isLoading = true;

        final int currentGeneration =
                ++loadGeneration;

        final String expectedAdminId =
                sessionManager.getUserId().trim();

        showLoadingState();

        executor.execute(() -> {
            User loadedUser = null;
            RuntimeException loadError = null;

            try {
                loadedUser =
                        AdminProfileRepository.getCurrentAdmin(
                                getApplicationContext()
                        );

            } catch (RuntimeException exception) {
                loadError = exception;
            }

            final User resultUser = loadedUser;
            final RuntimeException resultError = loadError;

            runOnUiThread(() -> {
                if (!isActivityActive()
                        || currentGeneration != loadGeneration) {
                    return;
                }

                isLoading = false;

                if (!hasValidAdminSession()
                        || !expectedAdminId.equals(
                        sessionManager.getUserId().trim()
                )) {

                    redirectToLogin();
                    return;
                }

                if (resultError instanceof SecurityException) {
                    redirectToLogin();
                    return;
                }

                if (resultError != null) {
                    String errorMessage =
                            resultError.getMessage();

                    if (errorMessage == null
                            || errorMessage.trim().isEmpty()) {

                        errorMessage =
                                "Không thể tải thông tin hồ sơ Admin.";
                    }

                    showErrorState(errorMessage);
                    return;
                }

                if (resultUser == null
                        || !resultUser.isAdmin()
                        || !expectedAdminId.equals(
                        resultUser.getUserId()
                )) {

                    showErrorState(
                            "Thông tin hồ sơ Admin không hợp lệ."
                    );

                    return;
                }

                bindAdminProfile(resultUser);
                showContentState();
            });
        });
    }

    private void bindAdminProfile(
            User admin
    ) {
        String fullName =
                admin.getFullName();

        String email =
                admin.getEmail();

        String phone =
                admin.getPhoneNumber();

        txtAdminProfileAvatarInitial.setText(
                getAvatarInitial(fullName)
        );

        txtAdminProfileName.setText(
                fullName
        );

        txtAdminProfileRole.setText(
                "Quản trị viên"
        );

        txtAdminProfileAccountId.setText(
                "ID: " + admin.getUserId()
        );

        txtAdminProfileFullName.setText(
                fullName
        );

        txtAdminProfileEmail.setText(
                email
        );

        txtAdminProfilePhone.setText(
                admin.hasPhoneNumber()
                        ? phone
                        : "Chưa cập nhật"
        );

        txtAdminProfileAccountRole.setText(
                "Quản trị viên"
        );
    }

    private String getAvatarInitial(
            String fullName
    ) {
        if (fullName == null
                || fullName.trim().isEmpty()) {
            return "A";
        }

        String[] nameParts =
                fullName.trim().split("\\s+");

        String lastPart =
                nameParts[nameParts.length - 1];

        if (lastPart.isEmpty()) {
            return "A";
        }

        int firstCodePoint =
                lastPart.codePointAt(0);

        return new String(
                Character.toChars(firstCodePoint)
        ).toUpperCase(VIETNAM_LOCALE);
    }

    private void showLoadingState() {
        scrollAdminProfileContent.setVisibility(
                View.GONE
        );

        layoutAdminProfileError.setVisibility(
                View.GONE
        );

        layoutAdminProfileLoading.setVisibility(
                View.VISIBLE
        );
    }

    private void showContentState() {
        layoutAdminProfileLoading.setVisibility(
                View.GONE
        );

        layoutAdminProfileError.setVisibility(
                View.GONE
        );

        scrollAdminProfileContent.setVisibility(
                View.VISIBLE
        );
    }

    private void showErrorState(
            String message
    ) {
        layoutAdminProfileLoading.setVisibility(
                View.GONE
        );

        scrollAdminProfileContent.setVisibility(
                View.GONE
        );

        txtAdminProfileErrorTitle.setText(
                "Không thể tải hồ sơ"
        );

        txtAdminProfileErrorMessage.setText(
                message
        );

        layoutAdminProfileError.setVisibility(
                View.VISIBLE
        );
    }

    private void openEditProfile() {
        if (!ensureAdminSession()) {
            return;
        }

        Intent intent = new Intent(
                AdminProfileActivity.this,
                AdminEditProfileActivity.class
        );

        startActivity(intent);
    }

    private void openChangePassword() {
        if (!ensureAdminSession()) {
            return;
        }

        Intent intent = new Intent(
                AdminProfileActivity.this,
                AdminChangePasswordActivity.class
        );

        startActivity(intent);
    }

    private void openSettings() {
        if (!ensureAdminSession()) {
            return;
        }

        Intent intent = new Intent(
                AdminProfileActivity.this,
                AdminSettingsActivity.class
        );

        startActivity(intent);
    }

    private void showPendingScreen(
            String screenName
    ) {
        Toast.makeText(
                this,
                screenName
                        + " sẽ được triển khai ở giai đoạn tiếp theo.",
                Toast.LENGTH_SHORT
        ).show();
    }

    private void showLogoutConfirmation() {
        if (!ensureAdminSession()) {
            return;
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle("Đăng xuất")
                .setMessage(
                        "Bạn có chắc chắn muốn đăng xuất "
                                + "khỏi tài khoản quản trị viên?"
                )
                .setNegativeButton(
                        "Hủy",
                        (dialog, which) -> dialog.dismiss()
                )
                .setPositiveButton(
                        "Đăng xuất",
                        (dialog, which) -> performLogout()
                )
                .show();
    }

    private void performLogout() {
        if (isRedirectingToLogin) {
            return;
        }

        isRedirectingToLogin = true;
        loadGeneration++;

        btnAdminProfileLogout.setEnabled(false);

        executor.execute(() -> {
            sessionManager.logout();

            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }

                redirectToLogin();
            });
        });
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
        if (hasValidAdminSession()) {
            return true;
        }

        redirectToLogin();
        return false;
    }

    private void redirectToLogin() {
        if (isFinishing() || isDestroyed()) {
            return;
        }

        isRedirectingToLogin = true;
        loadGeneration++;

        Intent intent = new Intent(
                AdminProfileActivity.this,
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

    @Override
    protected void onDestroy() {
        loadGeneration++;

        executor.shutdownNow();

        super.onDestroy();
    }
}
