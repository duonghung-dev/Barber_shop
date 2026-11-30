package com.example.barber_shop.ui.customer.profile;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.NestedScrollView;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.model.User;
import com.example.barber_shop.data.repository.AuthSessionRepository;
import com.example.barber_shop.data.repository.UserRemoteRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.example.barber_shop.ui.customer.booking.CustomerMyBookingsActivity;
import com.example.barber_shop.ui.customer.booking.CustomerBookingHistoryActivity;
import com.example.barber_shop.ui.customer.barber.CustomerFavoriteBarbersActivity;
import com.example.barber_shop.ui.customer.notification.CustomerNotificationsActivity;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.Locale;

public class CustomerProfileActivity extends AppCompatActivity {

    private static final String TEXT_NOT_UPDATED = "Chưa cập nhật";

    private ImageButton btnCustomerProfileBack;

    private NestedScrollView scrollCustomerProfileContent;

    private TextView txtCustomerProfileAvatar;
    private TextView txtCustomerProfileName;
    private TextView txtCustomerProfileEmail;
    private TextView txtCustomerProfileFullNameValue;
    private TextView txtCustomerProfileEmailValue;
    private TextView txtCustomerProfilePhoneValue;
    private TextView txtCustomerProfileBirthDateValue;
    private TextView txtCustomerProfileAddressValue;

    private MaterialButton btnCustomerProfileEdit;

    private LinearLayout rowCustomerProfileBookings;
    private LinearLayout rowCustomerProfileHistory;
    private LinearLayout rowCustomerProfileFavorites;
    private LinearLayout rowCustomerProfileNotifications;
    private LinearLayout rowCustomerProfileChangePassword;
    private LinearLayout rowCustomerProfileSalonInformation;

    private MaterialButton btnCustomerProfileLogout;

    private ProgressBar progressCustomerProfile;

    private LinearLayout layoutCustomerProfileError;

    private TextView txtCustomerProfileError;

    private MaterialButton btnCustomerProfileRetry;

    private SessionManager sessionManager;

    private User currentUser;

    private int loadRequestVersion = 0;

    private boolean isRedirectingToLogin = false;
    private boolean isLoggingOut = false;
    private boolean isLoading = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);

        if (!ensureCustomerSession()) {
            return;
        }

        EdgeToEdge.enable(this);

        setContentView(R.layout.activity_customer_profile);

        setupWindowInsets();

        initViews();

        setupListeners();
    }

    private void setupWindowInsets() {

        View root = findViewById(R.id.customerProfileRoot);

        final int initialLeft = root.getPaddingLeft();
        final int initialTop = root.getPaddingTop();
        final int initialRight = root.getPaddingRight();
        final int initialBottom = root.getPaddingBottom();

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

        btnCustomerProfileBack = findViewById(
                R.id.btnCustomerProfileBack
        );

        scrollCustomerProfileContent = findViewById(
                R.id.scrollCustomerProfileContent
        );

        txtCustomerProfileAvatar = findViewById(
                R.id.txtCustomerProfileAvatar
        );

        txtCustomerProfileName = findViewById(
                R.id.txtCustomerProfileName
        );

        txtCustomerProfileEmail = findViewById(
                R.id.txtCustomerProfileEmail
        );

        txtCustomerProfileFullNameValue = findViewById(
                R.id.txtCustomerProfileFullNameValue
        );

        txtCustomerProfileEmailValue = findViewById(
                R.id.txtCustomerProfileEmailValue
        );

        txtCustomerProfilePhoneValue = findViewById(
                R.id.txtCustomerProfilePhoneValue
        );

        txtCustomerProfileBirthDateValue = findViewById(
                R.id.txtCustomerProfileBirthDateValue
        );

        txtCustomerProfileAddressValue = findViewById(
                R.id.txtCustomerProfileAddressValue
        );

        btnCustomerProfileEdit = findViewById(
                R.id.btnCustomerProfileEdit
        );

        rowCustomerProfileBookings = findViewById(
                R.id.rowCustomerProfileBookings
        );

        rowCustomerProfileHistory = findViewById(
                R.id.rowCustomerProfileHistory
        );

        rowCustomerProfileFavorites = findViewById(
                R.id.rowCustomerProfileFavorites
        );

        rowCustomerProfileNotifications = findViewById(
                R.id.rowCustomerProfileNotifications
        );

        rowCustomerProfileChangePassword = findViewById(
                R.id.rowCustomerProfileChangePassword
        );

        rowCustomerProfileSalonInformation = findViewById(
                R.id.rowCustomerProfileSalonInformation
        );

        btnCustomerProfileLogout = findViewById(
                R.id.btnCustomerProfileLogout
        );

        progressCustomerProfile = findViewById(
                R.id.progressCustomerProfile
        );

        layoutCustomerProfileError = findViewById(
                R.id.layoutCustomerProfileError
        );

        txtCustomerProfileError = findViewById(
                R.id.txtCustomerProfileError
        );

        btnCustomerProfileRetry = findViewById(
                R.id.btnCustomerProfileRetry
        );
    }

    private void setupListeners() {

        btnCustomerProfileBack.setOnClickListener(
                v -> finish()
        );

        btnCustomerProfileEdit.setOnClickListener(
                v -> openEditProfile()
        );

        rowCustomerProfileBookings.setOnClickListener(
                v -> openMyBookings()
        );

        rowCustomerProfileHistory.setOnClickListener(
                v -> openBookingHistory()
        );

        rowCustomerProfileFavorites.setOnClickListener(
                v -> openFavoriteBarbers()
        );

        rowCustomerProfileNotifications.setOnClickListener(
                v -> openNotifications()
        );

        rowCustomerProfileChangePassword.setOnClickListener(
                v -> openChangePassword()
        );

        rowCustomerProfileSalonInformation.setOnClickListener(
                v -> openSalonInformation()
        );

        btnCustomerProfileLogout.setOnClickListener(
                v -> showLogoutConfirmation()
        );

        btnCustomerProfileRetry.setOnClickListener(
                v -> loadUserProfile()
        );
    }

    @Override
    protected void onResume() {

        super.onResume();

        if (isFinishing()
                || isDestroyed()
                || isRedirectingToLogin
                || isLoggingOut) {

            return;
        }

        if (!ensureCustomerSession()) {
            return;
        }

        loadUserProfile();
    }

    private void loadUserProfile() {

        if (isFinishing()
                || isDestroyed()
                || isRedirectingToLogin
                || isLoggingOut) {

            return;
        }

        if (!ensureCustomerSession()) {
            return;
        }

        final String expectedUserId =
                sessionManager.getUserId();

        final int requestVersion =
                ++loadRequestVersion;

        currentUser = null;

        showLoading();

        UserRemoteRepository.getMyProfile(
                getApplicationContext(),
                new UserRemoteRepository.UserCallback() {

                    @Override
                    public void onSuccess(@NonNull User user) {

                        runOnUiThread(() -> {

                            if (!isValidLoadCallback(
                                    requestVersion,
                                    expectedUserId
                            )) {

                                return;
                            }

                            if (!expectedUserId.equals(
                                    user.getUserId()
                            ) || !user.isCustomer()) {

                                showError(
                                        "Thông tin khách hàng không thuộc tài khoản hiện tại."
                                );

                                return;
                            }

                            if (!user.isActive()) {

                                showError(
                                        "Tài khoản hiện không hoạt động."
                                );

                                return;
                            }

                            currentUser = user;

                            displayUserProfile(currentUser);
                        });
                    }

                    @Override
                    public void onError(@NonNull String message) {

                        runOnUiThread(() -> {

                            if (!isValidLoadCallback(
                                    requestVersion,
                                    expectedUserId
                            )) {

                                return;
                            }

                            showError(message);
                        });
                    }
                }
        );
    }

    private boolean isValidLoadCallback(
            int requestVersion,
            String expectedUserId
    ) {

        if (isFinishing()
                || isDestroyed()
                || isRedirectingToLogin
                || isLoggingOut) {

            return false;
        }

        if (requestVersion != loadRequestVersion) {

            return false;
        }

        if (!isSameCustomerSession(expectedUserId)) {

            openLogin();

            return false;
        }

        return true;
    }

    private void displayUserProfile(User user) {

        if (user == null) {

            showError(
                    "Không tìm thấy thông tin khách hàng."
            );

            return;
        }

        String fullName = user.getFullName();

        String email = user.getEmail();

        String phoneNumber = user.getPhoneNumber();

        String birthDate = user.getBirthDate();

        String address = user.getAddress();

        txtCustomerProfileAvatar.setText(
                getNameInitials(fullName)
        );

        txtCustomerProfileName.setText(
                getDisplayValue(fullName)
        );

        txtCustomerProfileEmail.setText(
                getDisplayValue(email)
        );

        txtCustomerProfileFullNameValue.setText(
                getDisplayValue(fullName)
        );

        txtCustomerProfileEmailValue.setText(
                getDisplayValue(email)
        );

        txtCustomerProfilePhoneValue.setText(
                getDisplayValue(phoneNumber)
        );

        txtCustomerProfileBirthDateValue.setText(
                formatBirthDate(birthDate)
        );

        txtCustomerProfileAddressValue.setText(
                getDisplayValue(address)
        );

        showContent();
    }

    private String formatBirthDate(String birthDate) {

        if (birthDate == null
                || birthDate.trim().isEmpty()) {

            return TEXT_NOT_UPDATED;
        }

        String normalized = birthDate.trim();

        if (normalized.matches("\\d{4}-\\d{2}-\\d{2}")) {

            String[] dateParts = normalized.split("-");

            return dateParts[2]
                    + "/"
                    + dateParts[1]
                    + "/"
                    + dateParts[0];
        }

        return normalized;
    }

    private String getNameInitials(String fullName) {

        if (fullName == null
                || fullName.trim().isEmpty()) {

            return "KH";
        }

        String[] nameParts = fullName.trim().split("\\s+");

        String firstNamePart = nameParts[0];

        String firstInitial = firstNamePart.substring(0, 1);

        if (nameParts.length == 1) {

            return firstInitial.toUpperCase(
                    new Locale("vi", "VN")
            );
        }

        String lastNamePart = nameParts[nameParts.length - 1];

        String lastInitial = lastNamePart.substring(0, 1);

        return (firstInitial + lastInitial).toUpperCase(
                new Locale("vi", "VN")
        );
    }

    private String getDisplayValue(String value) {

        if (value == null
                || value.trim().isEmpty()) {

            return TEXT_NOT_UPDATED;
        }

        return value.trim();
    }

    private void showLoading() {

        isLoading = true;

        progressCustomerProfile.setVisibility(View.VISIBLE);

        scrollCustomerProfileContent.setVisibility(View.GONE);

        layoutCustomerProfileError.setVisibility(View.GONE);

        updateActionStates();
    }

    private void showContent() {

        isLoading = false;

        progressCustomerProfile.setVisibility(View.GONE);

        layoutCustomerProfileError.setVisibility(View.GONE);

        scrollCustomerProfileContent.setVisibility(View.VISIBLE);

        updateActionStates();
    }

    private void showError(String message) {

        isLoading = false;

        currentUser = null;

        progressCustomerProfile.setVisibility(View.GONE);

        scrollCustomerProfileContent.setVisibility(View.GONE);

        txtCustomerProfileError.setText(
                getErrorMessage(message)
        );

        layoutCustomerProfileError.setVisibility(View.VISIBLE);

        updateActionStates();
    }

    private String getErrorMessage(String message) {

        if (message == null
                || message.trim().isEmpty()) {

            return "Đã xảy ra lỗi khi tải hồ sơ.";
        }

        return message.trim();
    }

    private boolean canInteract() {

        return !isLoading
                && !isLoggingOut
                && !isRedirectingToLogin
                && !isFinishing()
                && !isDestroyed()
                && currentUser != null;
    }

    private void updateActionStates() {

        boolean enabled = canInteract();

        btnCustomerProfileEdit.setEnabled(enabled);

        rowCustomerProfileBookings.setEnabled(enabled);

        rowCustomerProfileHistory.setEnabled(enabled);

        rowCustomerProfileFavorites.setEnabled(enabled);

        rowCustomerProfileNotifications.setEnabled(enabled);

        rowCustomerProfileChangePassword.setEnabled(enabled);

        rowCustomerProfileSalonInformation.setEnabled(enabled);

        btnCustomerProfileLogout.setEnabled(enabled);

        btnCustomerProfileRetry.setEnabled(
                !isLoading
                        && !isLoggingOut
                        && !isRedirectingToLogin
        );
    }

    private boolean ensureCustomerSession() {

        if (isFinishing()
                || isDestroyed()
                || isRedirectingToLogin) {

            return false;
        }

        if (sessionManager != null
                && sessionManager.isCustomer()
                && sessionManager.hasAuthenticatedSession()
                && !isBlank(sessionManager.getUserId())) {

            return true;
        }

        openLogin();

        return false;
    }

    private boolean isSameCustomerSession(String expectedUserId) {

        return sessionManager != null
                && sessionManager.isCustomer()
                && sessionManager.hasAuthenticatedSession()
                && !isBlank(expectedUserId)
                && expectedUserId.equals(
                sessionManager.getUserId()
        );
    }

    private boolean isBlank(String value) {

        return value == null
                || value.trim().isEmpty();
    }

    private void openEditProfile() {

        if (!ensureCustomerSession()) {
            return;
        }

        if (!canInteract()) {
            return;
        }

        Intent intent = new Intent(
                CustomerProfileActivity.this,
                CustomerEditProfileActivity.class
        );

        startActivity(intent);
    }

    private void openMyBookings() {

        if (!ensureCustomerSession()
                || !canInteract()) {

            return;
        }

        Intent intent = new Intent(
                CustomerProfileActivity.this,
                CustomerMyBookingsActivity.class
        );

        startActivity(intent);
    }

    private void openBookingHistory() {

        if (!ensureCustomerSession()
                || !canInteract()) {

            return;
        }

        Intent intent = new Intent(
                CustomerProfileActivity.this,
                CustomerBookingHistoryActivity.class
        );

        startActivity(intent);
    }

    private void openFavoriteBarbers() {

        if (!ensureCustomerSession()
                || !canInteract()) {

            return;
        }

        Intent intent = new Intent(
                CustomerProfileActivity.this,
                CustomerFavoriteBarbersActivity.class
        );

        startActivity(intent);
    }

    private void openNotifications() {

        if (!ensureCustomerSession()
                || !canInteract()) {

            return;
        }

        Intent intent = new Intent(
                CustomerProfileActivity.this,
                CustomerNotificationsActivity.class
        );

        startActivity(intent);
    }

    private void openChangePassword() {

        if (!ensureCustomerSession()
                || !canInteract()) {

            return;
        }

        if (!isSameCustomerSession(currentUser.getUserId())) {

            loadUserProfile();

            return;
        }

        Intent intent = new Intent(
                CustomerProfileActivity.this,
                CustomerChangePasswordActivity.class
        );

        startActivity(intent);
    }

    private void openSalonInformation() {

        if (!ensureCustomerSession()
                || !canInteract()) {

            return;
        }

        if (!isSameCustomerSession(currentUser.getUserId())) {

            loadUserProfile();

            return;
        }

        Intent intent = new Intent(
                CustomerProfileActivity.this,
                CustomerSalonInformationActivity.class
        );

        startActivity(intent);
    }

    private void showLogoutConfirmation() {

        if (!ensureCustomerSession()
                || !canInteract()) {

            return;
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle("Đăng xuất")
                .setMessage(
                        "Bạn có chắc chắn muốn đăng xuất khỏi tài khoản?"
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

        if (isLoggingOut
                || isRedirectingToLogin
                || isFinishing()
                || isDestroyed()) {

            return;
        }

        if (!ensureCustomerSession()) {
            return;
        }

        isLoggingOut = true;

        loadRequestVersion++;

        currentUser = null;

        showLoading();

        AuthSessionRepository.logout(
                getApplicationContext(),
                result -> runOnUiThread(() -> {

                    isLoggingOut = false;

                    if (isFinishing()
                            || isDestroyed()
                            || isRedirectingToLogin) {

                        return;
                    }

                    if (result.isSignedOut()) {

                        currentUser = null;

                        Toast.makeText(
                                CustomerProfileActivity.this,
                                result.getMessage(),
                                Toast.LENGTH_LONG
                        ).show();

                        openLogin();

                        return;
                    }

                    Toast.makeText(
                            CustomerProfileActivity.this,
                            result.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();

                    if (!ensureCustomerSession()) {

                        return;
                    }

                    loadUserProfile();
                })
        );
    }

    private void openLogin() {

        if (isRedirectingToLogin
                || isFinishing()
                || isDestroyed()) {

            return;
        }

        isRedirectingToLogin = true;

        loadRequestVersion++;

        currentUser = null;

        Intent intent = new Intent(
                CustomerProfileActivity.this,
                LoginActivity.class
        );

        intent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);

        finish();
    }

    @Override
    protected void onDestroy() {

        loadRequestVersion++;

        currentUser = null;

        super.onDestroy();
    }
}