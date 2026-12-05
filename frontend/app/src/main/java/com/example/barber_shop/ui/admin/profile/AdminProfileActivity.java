package com.example.barber_shop.ui.admin.profile;

import android.content.Intent;
import android.os.Bundle;
import android.view.MenuItem;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.model.User;
import com.example.barber_shop.data.repository.AdminProfileRemoteRepository;
import com.example.barber_shop.data.repository.AuthSessionRepository;
import com.example.barber_shop.ui.admin.settings.AdminSettingsActivity;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

public final class AdminProfileActivity
        extends AppCompatActivity {

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private static final TimeZone VIETNAM_TIME_ZONE =
            TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    private static final String NOT_UPDATED =
            "Chưa cập nhật";

    private SessionManager sessionManager;

    private SessionManager.SessionSnapshot screenSession;

    @Nullable
    private User currentAdmin;

    @Nullable
    private AlertDialog logoutDialog;

    private MenuItem logoutMenuItem;

    private int requestVersion = 0;

    private boolean initialized = false;

    private boolean isLoading = false;

    private boolean isLoggingOut = false;

    private boolean isRedirectingToLogin = false;

    @Override
    protected void onCreate(
            @Nullable Bundle savedInstanceState
    ) {
        super.onCreate(savedInstanceState);

        sessionManager =
                new SessionManager(this);

        screenSession =
                sessionManager.getSessionSnapshot();

        if (!ensureAdminSession()) {
            return;
        }

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_admin_profile
        );

        setupWindowInsets();

        setupToolbar();

        setupListeners();

        setupBackHandler();

        initialized = true;

        showLoadingState(
                "Đang tải thông tin tài khoản..."
        );

        updateActionButtons();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (!initialized
                || !isActivityActive()
                || isLoggingOut) {

            return;
        }

        if (!ensureAdminSession()) {
            return;
        }

        if (!isLoading && logoutDialog == null) {

            loadAdminProfile();
        }
    }

    private void setupWindowInsets() {

        View root = findViewById(
                R.id.adminProfileRoot
        );

        int initialLeft =
                root.getPaddingLeft();

        int initialTop =
                root.getPaddingTop();

        int initialRight =
                root.getPaddingRight();

        int initialBottom =
                root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (view, windowInsets) -> {

                    Insets insets =
                            windowInsets.getInsets(
                                    WindowInsetsCompat
                                            .Type.systemBars()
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

    private void setupToolbar() {

        MaterialToolbar toolbar = findViewById(
                R.id.toolbarAdminProfile
        );

        toolbar.setNavigationOnClickListener(
                view -> handleBack()
        );

        logoutMenuItem =
                toolbar.getMenu().add(
                        "Đăng xuất"
                );

        logoutMenuItem.setShowAsAction(
                MenuItem.SHOW_AS_ACTION_NEVER
        );

        logoutMenuItem.setVisible(false);

        logoutMenuItem.setOnMenuItemClickListener(
                item -> {

                    showLogoutConfirmation();

                    return true;
                }
        );
    }

    private void setupListeners() {

        view(R.id.cardAdminProfileEdit)
                .setOnClickListener(
                        v -> openEditProfile()
                );

        view(R.id.cardAdminProfileChangePassword)
                .setOnClickListener(
                        v -> openChangePassword()
                );

        view(R.id.cardAdminProfileSettings)
                .setOnClickListener(
                        v -> openSettings()
                );

        view(R.id.btnAdminProfileLogout)
                .setOnClickListener(
                        v -> showLogoutConfirmation()
                );

        view(R.id.btnAdminProfileRetry)
                .setOnClickListener(
                        v -> loadAdminProfile()
                );

        view(R.id.btnAdminProfileRefresh)
                .setOnClickListener(
                        v -> loadAdminProfile()
                );
    }

    private void setupBackHandler() {

        getOnBackPressedDispatcher()
                .addCallback(
                        this,
                        new OnBackPressedCallback(true) {

                            @Override
                            public void handleOnBackPressed() {

                                handleBack();
                            }
                        }
                );
    }

    private void handleBack() {

        if (isLoggingOut) {

            showToast(
                    "Đang xử lý yêu cầu đăng xuất."
            );

            return;
        }

        finish();
    }

    private void loadAdminProfile() {

        if (!initialized
                || !isActivityActive()
                || isLoading
                || isLoggingOut
                || logoutDialog != null
                || !ensureAdminSession()) {

            return;
        }

        isLoading = true;

        currentAdmin = null;

        final int version =
                ++requestVersion;

        showLoadingState(
                "Đang tải thông tin tài khoản..."
        );

        updateActionButtons();

        AdminProfileRemoteRepository.getMyProfile(
                getApplicationContext(),
                new AdminProfileRemoteRepository
                        .ResultCallback<User>() {

                    @Override
                    public void onSuccess(
                            @NonNull User admin
                    ) {
                        runOnUiThread(() -> {

                            if (!canHandleResult(version)) {

                                return;
                            }

                            isLoading = false;

                            if (!isValidCurrentAdmin(admin)) {

                                showErrorState(
                                        "Thông tin hồ sơ ADMIN "
                                                + "không hợp lệ."
                                );

                                return;
                            }

                            currentAdmin = admin;

                            bindAdminProfile(admin);

                            showContentState();
                        });
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        runOnUiThread(() -> {

                            if (!canHandleResult(version)) {

                                return;
                            }

                            isLoading = false;

                            currentAdmin = null;

                            showErrorState(message);
                        });
                    }
                }
        );
    }

    private void bindAdminProfile(
            @NonNull User admin
    ) {
        String fullName =
                displayValue(
                        admin.getFullName(),
                        NOT_UPDATED
                );

        text(R.id.txtAdminProfileAvatarInitial)
                .setText(
                        getAvatarInitial(fullName)
                );

        text(R.id.txtAdminProfileName)
                .setText(fullName);

        text(R.id.txtAdminProfileRole)
                .setText(
                        getRoleDisplayName(
                                admin.getRole()
                        )
                );

        text(R.id.txtAdminProfileAccountId)
                .setText(
                        "ID: " + admin.getUserId()
                );

        text(R.id.txtAdminProfileFullName)
                .setText(fullName);

        text(R.id.txtAdminProfileEmail)
                .setText(
                        displayValue(
                                admin.getEmail(),
                                NOT_UPDATED
                        )
                );

        text(R.id.txtAdminProfilePhone)
                .setText(
                        displayValue(
                                admin.getPhoneNumber(),
                                NOT_UPDATED
                        )
                );

        text(R.id.txtAdminProfileBirthDate)
                .setText(
                        formatBirthDate(
                                admin.getBirthDate()
                        )
                );

        text(R.id.txtAdminProfileAddress)
                .setText(
                        displayValue(
                                admin.getAddress(),
                                NOT_UPDATED
                        )
                );

        text(R.id.txtAdminProfileAccountRole)
                .setText(
                        getRoleDisplayName(
                                admin.getRole()
                        )
                );

        text(R.id.txtAdminProfileCreatedAt)
                .setText(
                        formatDateTime(
                                admin.getCreatedAt()
                        )
                );

        text(R.id.txtAdminProfileUpdatedAt)
                .setText(
                        formatDateTime(
                                admin.getUpdatedAt()
                        )
                );

        bindAccountStatus(admin);

        visible(
                R.id.layoutAdminProfileAdditionalInformation,
                true
        );

        visible(
                R.id.layoutAdminProfileAccountInformation,
                true
        );

        visible(
                R.id.btnAdminProfileRefresh,
                true
        );
    }

    private void bindAccountStatus(
            @NonNull User admin
    ) {
        TextView txtStatus = findViewById(
                R.id.txtAdminProfileStatus
        );

        MaterialCardView cardStatus =
                findViewById(
                        R.id.cardAdminProfileStatus
                );

        String status =
                admin.getStatus();

        int statusColor;

        if (User.STATUS_ACTIVE.equals(status)) {

            txtStatus.setText(
                    "Đang hoạt động"
            );

            statusColor =
                    ContextCompat.getColor(
                            this,
                            R.color.success
                    );

        } else if (
                User.STATUS_INACTIVE.equals(status)
        ) {

            txtStatus.setText(
                    "Ngừng hoạt động"
            );

            statusColor =
                    ContextCompat.getColor(
                            this,
                            R.color.error
                    );

        } else {

            txtStatus.setText(
                    "Chưa xác định"
            );

            statusColor =
                    ContextCompat.getColor(
                            this,
                            R.color.text_secondary
                    );
        }

        txtStatus.setTextColor(statusColor);

        int surfaceColor =
                ContextCompat.getColor(
                        this,
                        R.color.surface
                );

        cardStatus.setCardBackgroundColor(
                ColorUtils.blendARGB(
                        surfaceColor,
                        statusColor,
                        0.12f
                )
        );
    }

    @NonNull
    private String getAvatarInitial(
            @Nullable String fullName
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

    @NonNull
    private static String getRoleDisplayName(
            @Nullable String role
    ) {
        if (User.ROLE_ADMIN.equals(role)) {

            return "Quản trị viên";
        }

        if (User.ROLE_BARBER.equals(role)) {

            return "Thợ cắt tóc";
        }

        if (User.ROLE_CUSTOMER.equals(role)) {

            return "Khách hàng";
        }

        return "Chưa xác định";
    }

    @NonNull
    private static String formatBirthDate(
            @Nullable String birthDate
    ) {
        if (birthDate == null
                || birthDate.trim().isEmpty()) {

            return NOT_UPDATED;
        }

        String normalized =
                birthDate.trim();

        if (!AdminProfileRemoteRepository
                .isValidBirthDate(normalized)) {

            return "Ngày sinh không hợp lệ";
        }

        return normalized.substring(8, 10)
                + "/"
                + normalized.substring(5, 7)
                + "/"
                + normalized.substring(0, 4);
    }

    @NonNull
    private static String formatDateTime(
            @Nullable String value
    ) {
        if (value == null
                || value.trim().isEmpty()) {

            return NOT_UPDATED;
        }

        String normalized =
                value.trim();

        String[] supportedPatterns = {
                "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
                "yyyy-MM-dd'T'HH:mm:ssXXX"
        };

        Date parsedDate = null;

        for (String pattern : supportedPatterns) {

            SimpleDateFormat inputFormatter =
                    new SimpleDateFormat(
                            pattern,
                            Locale.US
                    );

            inputFormatter.setLenient(false);

            inputFormatter.setTimeZone(
                    TimeZone.getTimeZone("UTC")
            );

            ParsePosition position =
                    new ParsePosition(0);

            Date result =
                    inputFormatter.parse(
                            normalized,
                            position
                    );

            if (result != null
                    && position.getIndex()
                    == normalized.length()) {

                parsedDate = result;

                break;
            }
        }

        if (parsedDate == null) {

            return "Thời gian không hợp lệ";
        }

        SimpleDateFormat outputFormatter =
                new SimpleDateFormat(
                        "dd/MM/yyyy HH:mm",
                        VIETNAM_LOCALE
                );

        outputFormatter.setTimeZone(
                VIETNAM_TIME_ZONE
        );

        return outputFormatter.format(
                parsedDate
        );
    }

    @NonNull
    private static String displayValue(
            @Nullable String value,
            @NonNull String fallback
    ) {
        if (value == null
                || value.trim().isEmpty()) {

            return fallback;
        }

        return value.trim();
    }

    private void showLoadingState(
            @NonNull String message
    ) {
        visible(
                R.id.scrollAdminProfileContent,
                false
        );

        visible(
                R.id.layoutAdminProfileError,
                false
        );

        text(R.id.txtAdminProfileLoadingMessage)
                .setText(message);

        visible(
                R.id.layoutAdminProfileLoading,
                true
        );

        if (logoutMenuItem != null) {

            logoutMenuItem.setVisible(false);
        }
    }

    private void showContentState() {

        visible(
                R.id.layoutAdminProfileLoading,
                false
        );

        visible(
                R.id.layoutAdminProfileError,
                false
        );

        visible(
                R.id.scrollAdminProfileContent,
                true
        );

        if (logoutMenuItem != null) {

            logoutMenuItem.setVisible(false);
        }

        updateActionButtons();
    }

    private void showErrorState(
            @Nullable String message
    ) {
        currentAdmin = null;

        visible(
                R.id.layoutAdminProfileLoading,
                false
        );

        visible(
                R.id.scrollAdminProfileContent,
                false
        );

        text(R.id.txtAdminProfileErrorTitle)
                .setText(
                        "Không thể tải hồ sơ"
                );

        text(R.id.txtAdminProfileErrorMessage)
                .setText(
                        displayValue(
                                message,
                                "Không thể tải thông tin "
                                        + "hồ sơ từ hệ thống."
                        )
                );

        visible(
                R.id.layoutAdminProfileError,
                true
        );

        if (logoutMenuItem != null) {

            logoutMenuItem.setVisible(true);
        }

        updateActionButtons();
    }

    private void openEditProfile() {

        if (!canOpenAccountScreen()) {

            return;
        }

        Intent intent = new Intent(
                this,
                AdminEditProfileActivity.class
        );

        startActivity(intent);
    }

    private void openChangePassword() {

        if (!canOpenAccountScreen()) {

            return;
        }

        Intent intent = new Intent(
                this,
                AdminChangePasswordActivity.class
        );

        startActivity(intent);
    }

    private void openSettings() {

        if (!canOpenAccountScreen()) {

            return;
        }

        Intent intent = new Intent(
                this,
                AdminSettingsActivity.class
        );

        startActivity(intent);
    }

    private void showLogoutConfirmation() {

        if (!initialized
                || !isActivityActive()
                || isLoading
                || isLoggingOut
                || logoutDialog != null
                || !ensureAdminSession()) {

            return;
        }

        AlertDialog dialog =
                new MaterialAlertDialogBuilder(this)
                        .setTitle("Đăng xuất")
                        .setMessage(
                                "Bạn có chắc chắn muốn "
                                        + "đăng xuất khỏi "
                                        + "tài khoản quản trị viên?"
                        )
                        .setNegativeButton(
                                "Hủy",
                                null
                        )
                        .setPositiveButton(
                                "Đăng xuất",
                                (dialogInterface, which) -> {

                                    logoutDialog = null;

                                    dialogInterface.dismiss();

                                    performLogout();
                                }
                        )
                        .create();

        logoutDialog = dialog;

        dialog.setOnDismissListener(
                dismissed -> {

                    if (logoutDialog == dialog) {

                        logoutDialog = null;
                    }

                    if (initialized
                            && isActivityActive()) {

                        updateActionButtons();
                    }
                }
        );

        dialog.show();

        updateActionButtons();
    }

    private void performLogout() {

        if (!isActivityActive()
                || isLoggingOut
                || isLoading
                || !ensureAdminSession()) {

            return;
        }

        isLoggingOut = true;

        ++requestVersion;

        currentAdmin = null;

        showLoadingState(
                "Đang đăng xuất khỏi tài khoản..."
        );

        updateActionButtons();

        AuthSessionRepository.logout(
                getApplicationContext(),
                result -> runOnUiThread(
                        () -> handleLogoutResult(result)
                )
        );
    }

    private void handleLogoutResult(
            @NonNull AuthSessionRepository.LogoutResult result
    ) {
        if (!isActivityActive()) {

            return;
        }

        isLoggingOut = false;

        String message =
                displayValue(
                        result.getMessage(),
                        "Chưa xác định được "
                                + "kết quả đăng xuất."
                );

        if (result.isSignedOut()) {

            currentAdmin = null;

            if (sessionManager.isLoggedIn()) {

                finish();

                return;
            }

            Toast.makeText(
                    getApplicationContext(),
                    message,
                    Toast.LENGTH_LONG
            ).show();

            redirectToLogin();

            return;
        }

        showToast(message);

        if (!ensureAdminSession()) {

            return;
        }

        loadAdminProfile();
    }

    private void updateActionButtons() {

        if (!initialized) {

            return;
        }

        boolean idle =
                isActivityActive()
                        && !isLoading
                        && !isLoggingOut
                        && logoutDialog == null;

        boolean validSession =
                hasValidAdminSession();

        boolean profileAvailable =
                idle
                        && validSession
                        && isValidCurrentAdmin(
                        currentAdmin
                );

        setCardEnabled(
                R.id.cardAdminProfileEdit,
                profileAvailable
        );

        setCardEnabled(
                R.id.cardAdminProfileChangePassword,
                profileAvailable
        );

        setCardEnabled(
                R.id.cardAdminProfileSettings,
                profileAvailable
        );

        view(R.id.btnAdminProfileRefresh)
                .setEnabled(
                        idle && validSession
                );

        view(R.id.btnAdminProfileRetry)
                .setEnabled(
                        idle && validSession
                );

        view(R.id.btnAdminProfileLogout)
                .setEnabled(
                        idle && validSession
                );

        if (logoutMenuItem != null) {

            logoutMenuItem.setEnabled(
                    idle && validSession
            );
        }
    }

    private void setCardEnabled(
            int id,
            boolean enabled
    ) {
        View card = view(id);

        card.setEnabled(enabled);

        card.setClickable(enabled);

        card.setFocusable(enabled);

        card.setAlpha(
                enabled ? 1.0f : 0.6f
        );
    }

    private boolean canOpenAccountScreen() {

        return initialized
                && isActivityActive()
                && !isLoading
                && !isLoggingOut
                && logoutDialog == null
                && ensureAdminSession()
                && isValidCurrentAdmin(
                currentAdmin
        );
    }

    private boolean isValidCurrentAdmin(
            @Nullable User admin
    ) {
        return screenSession != null
                && AdminProfileRemoteRepository
                .isValidAdminProfile(admin)
                && screenSession.getUserId().equals(
                admin.getUserId()
        );
    }

    private boolean hasValidAdminSession() {

        if (sessionManager == null
                || screenSession == null
                || !sessionManager.isCurrentSession(
                screenSession
        )) {

            return false;
        }

        SessionManager.SessionSnapshot currentSession =
                sessionManager.getSessionSnapshot();

        return currentSession != null
                && currentSession.isAuthenticated()
                && SessionManager.ROLE_ADMIN.equals(
                currentSession.getUserRole()
        )
                && AdminProfileRemoteRepository
                .isValidUuid(
                        currentSession.getUserId()
                )
                && sessionManager.isAdmin()
                && sessionManager.isCurrentSession(
                screenSession
        );
    }

    private boolean ensureAdminSession() {

        if (hasValidAdminSession()) {

            return true;
        }

        if (sessionManager != null) {

            SessionManager.SessionSnapshot currentSession =
                    sessionManager.getSessionSnapshot();

            if (currentSession != null
                    && currentSession.isAuthenticated()) {

                currentAdmin = null;

                ++requestVersion;

                finish();

                return false;
            }

            if (screenSession != null) {

                sessionManager.logoutIfCurrent(
                        screenSession
                );
            }
        }

        redirectToLogin();

        return false;
    }

    private boolean canHandleResult(
            int version
    ) {
        return initialized
                && version == requestVersion
                && isActivityActive()
                && !isLoggingOut
                && ensureAdminSession();
    }

    private boolean isActivityActive() {

        return !isFinishing()
                && !isDestroyed()
                && !isRedirectingToLogin;
    }

    private void redirectToLogin() {

        if (!isActivityActive()) {

            return;
        }

        if (sessionManager != null
                && sessionManager.hasAuthenticatedSession()) {

            finish();

            return;
        }

        isRedirectingToLogin = true;

        ++requestVersion;

        currentAdmin = null;

        if (logoutDialog != null) {

            logoutDialog.dismiss();

            logoutDialog = null;
        }

        Intent intent = new Intent(
                this,
                LoginActivity.class
        );

        intent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);

        finish();
    }

    private View view(
            int id
    ) {
        return findViewById(id);
    }

    private TextView text(
            int id
    ) {
        return findViewById(id);
    }

    private void visible(
            int id,
            boolean visible
    ) {
        view(id).setVisibility(
                visible
                        ? View.VISIBLE
                        : View.GONE
        );
    }

    private void showToast(
            @NonNull String message
    ) {
        if (isActivityActive()) {

            Toast.makeText(
                    this,
                    message,
                    Toast.LENGTH_SHORT
            ).show();
        }
    }

    @Override
    protected void onDestroy() {

        ++requestVersion;

        initialized = false;

        currentAdmin = null;

        if (logoutDialog != null) {

            logoutDialog.dismiss();

            logoutDialog = null;
        }

        super.onDestroy();
    }
}