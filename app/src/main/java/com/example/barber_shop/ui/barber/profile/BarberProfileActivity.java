package com.example.barber_shop.ui.barber.profile;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.RatingBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.NestedScrollView;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.model.User;
import com.example.barber_shop.data.remote.dto.response.ReviewResponse;
import com.example.barber_shop.data.repository.AuthSessionRepository;
import com.example.barber_shop.data.repository.BarberProfileRemoteRepository;
import com.example.barber_shop.data.repository.BarberProfileRemoteRepository.ProfessionalProfileData;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.text.NumberFormat;
import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

public class BarberProfileActivity extends AppCompatActivity {

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private static final String VIETNAM_TIME_ZONE =
            "Asia/Ho_Chi_Minh";

    private static final String NOT_AVAILABLE = "—";

    private static final String NOT_UPDATED =
            "Chưa cập nhật";

    private SessionManager sessionManager;
    private SessionManager.SessionSnapshot screenSession;

    private NestedScrollView scrollContent;
    private RatingBar ratingBarAverage;

    private User currentUser;

    private long accountRequestVersion;
    private long professionalRequestVersion;

    private boolean isScreenActive;
    private boolean isLoadingAccount;
    private boolean isLoadingProfessional;
    private boolean isOpeningEditProfile;
    private boolean isLoggingOut;
    private boolean isShowingLogoutDialog;
    private boolean isRedirectingToLogin;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);
        screenSession = sessionManager.getSessionSnapshot();

        if (!ensureBarberSession()) {
            return;
        }

        EdgeToEdge.enable(this);

        setContentView(R.layout.activity_barber_profile);

        setupWindowInsets();
        initViews();
        setupListeners();
        updateActionButtons();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (isFinishing()
                || isDestroyed()
                || isRedirectingToLogin) {
            return;
        }

        isScreenActive = true;

        if (isLoggingOut) {
            updateActionButtons();
            return;
        }

        if (!ensureBarberSession()) {
            return;
        }

        isOpeningEditProfile = false;

        loadProfile();
    }

    @Override
    protected void onPause() {
        isScreenActive = false;

        invalidateProfileRequests();

        super.onPause();
    }

    @Override
    protected void onDestroy() {
        isScreenActive = false;

        invalidateProfileRequests();

        currentUser = null;

        super.onDestroy();
    }

    private void setupWindowInsets() {
        View root =
                findViewById(R.id.barberProfileRoot);

        int initialLeft = root.getPaddingLeft();
        int initialTop = root.getPaddingTop();
        int initialRight = root.getPaddingRight();
        int initialBottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (view, windowInsets) -> {

                    Insets insets = windowInsets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
                                    | WindowInsetsCompat.Type.displayCutout()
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
        scrollContent =
                findViewById(
                        R.id.scrollBarberProfileContent
                );

        ratingBarAverage =
                findViewById(
                        R.id.ratingBarBarberProfileAverage
                );

        ratingBarAverage.setIsIndicator(true);
        ratingBarAverage.setSaveEnabled(false);
    }

    private void setupListeners() {
        findViewById(
                R.id.btnBarberProfileBack
        ).setOnClickListener(view -> {
            if (!isLoggingOut) {
                finish();
            }
        });

        findViewById(
                R.id.btnBarberProfileRefresh
        ).setOnClickListener(
                view -> loadProfile()
        );

        findViewById(
                R.id.btnBarberProfileRetry
        ).setOnClickListener(
                view -> loadProfile()
        );

        findViewById(
                R.id.btnBarberProfileEdit
        ).setOnClickListener(
                view -> openEditProfile()
        );

        findViewById(
                R.id.btnBarberProfileProfessionalRetry
        ).setOnClickListener(
                view -> loadProfessionalProfile()
        );

        findViewById(
                R.id.btnBarberProfileProfessionalPartialRetry
        ).setOnClickListener(
                view -> loadProfessionalProfile()
        );

        findViewById(
                R.id.btnBarberProfileLogout
        ).setOnClickListener(
                view -> confirmLogout()
        );

        getOnBackPressedDispatcher().addCallback(
                this,
                new androidx.activity.OnBackPressedCallback(true) {

                    @Override
                    public void handleOnBackPressed() {
                        if (!isLoggingOut) {
                            finish();
                        }
                    }
                }
        );
    }

    private void loadProfile() {
        if (!canUpdateScreen()
                || isLoadingAccount
                || isOpeningEditProfile
                || !ensureBarberSession()) {
            return;
        }

        invalidateProfileRequests();

        currentUser = null;

        long requestVersion =
                accountRequestVersion;

        isLoadingAccount = true;

        resetProfessionalContent();
        setLogoutMessage(null);
        showAccountLoading();

        BarberProfileRemoteRepository.getMyAccountProfile(
                getApplicationContext(),
                new BarberProfileRemoteRepository
                        .ResultCallback<User>() {

                    @Override
                    public void onSuccess(
                            @NonNull User user
                    ) {
                        runOnUiThread(() -> {

                            if (!canApplyAccountResult(
                                    requestVersion
                            )) {
                                return;
                            }

                            isLoadingAccount = false;

                            if (!isValidAccountProfile(user)) {
                                showAccountError(
                                        "Thông tin tài khoản Barber "
                                                + "không hợp lệ."
                                );
                                return;
                            }

                            currentUser = user;

                            displayAccountProfile(user);

                            showAccountContent();

                            loadProfessionalProfile();
                        });
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        runOnUiThread(() -> {

                            if (!canApplyAccountResult(
                                    requestVersion
                            )) {
                                return;
                            }

                            showAccountError(message);
                        });
                    }
                }
        );
    }

    private boolean isValidAccountProfile(
            @Nullable User user
    ) {
        return user != null
                && screenSession != null
                && sameUuid(
                user.getUserId(),
                screenSession.getUserId()
        )
                && user.isBarber()
                && user.isActive()
                && !isBlank(user.getFullName())
                && !isBlank(user.getEmail());
    }

    private void displayAccountProfile(
            @NonNull User user
    ) {
        String fullName =
                displayValue(
                        user.getFullName(),
                        NOT_UPDATED
                );

        String email =
                displayValue(
                        user.getEmail(),
                        NOT_UPDATED
                );

        setText(
                R.id.txtBarberProfileAvatar,
                getNameInitials(fullName)
        );

        setText(
                R.id.txtBarberProfileHeaderName,
                fullName
        );

        setText(
                R.id.txtBarberProfileHeaderEmail,
                email
        );

        setText(
                R.id.txtBarberProfileFullName,
                fullName
        );

        setText(
                R.id.txtBarberProfileEmail,
                email
        );

        setText(
                R.id.txtBarberProfilePhoneNumber,
                displayValue(
                        user.getPhoneNumber(),
                        NOT_UPDATED
                )
        );

        setText(
                R.id.txtBarberProfileBirthDate,
                formatBirthDate(user.getBirthDate())
        );

        setText(
                R.id.txtBarberProfileAddress,
                displayValue(
                        user.getAddress(),
                        NOT_UPDATED
                )
        );

        setText(
                R.id.txtBarberProfileUserId,
                user.getUserId()
        );

        setText(
                R.id.txtBarberProfileRole,
                "Barber"
        );

        setText(
                R.id.txtBarberProfileCreatedAt,
                formatDateTime(user.getCreatedAt())
        );

        setText(
                R.id.txtBarberProfileUpdatedAt,
                formatDateTime(user.getUpdatedAt())
        );

        displayAccountStatus(user);
    }

    private void displayAccountStatus(
            @NonNull User user
    ) {
        String headerStatus;
        String accountStatus;

        int statusColor;

        if (user.isActive()) {
            headerStatus = "Tài khoản đang hoạt động";
            accountStatus = "Đang hoạt động";

            statusColor = R.color.success;

        } else if (user.isInactive()) {
            headerStatus = "Tài khoản không hoạt động";
            accountStatus = "Không hoạt động";

            statusColor = R.color.error;

        } else {
            headerStatus = "Tài khoản Barber";
            accountStatus = NOT_AVAILABLE;

            statusColor = R.color.text_secondary;
        }

        setText(
                R.id.txtBarberProfileHeaderStatus,
                headerStatus
        );

        setTextColor(
                R.id.txtBarberProfileHeaderStatus,
                statusColor
        );

        setText(
                R.id.txtBarberProfileAccountStatus,
                accountStatus
        );

        setTextColor(
                R.id.txtBarberProfileAccountStatus,
                statusColor
        );
    }

    private void loadProfessionalProfile() {
        if (!canUpdateScreen()
                || isLoadingAccount
                || isLoadingProfessional
                || isOpeningEditProfile
                || currentUser == null
                || !ensureBarberSession()) {
            return;
        }

        long expectedAccountVersion =
                accountRequestVersion;

        long expectedProfessionalVersion =
                ++professionalRequestVersion;

        String expectedUserId =
                currentUser.getUserId();

        isLoadingProfessional = true;

        resetProfessionalContent();

        showProfessionalLoading();

        BarberProfileRemoteRepository.getMyProfessionalProfile(
                getApplicationContext(),
                new BarberProfileRemoteRepository
                        .ResultCallback<ProfessionalProfileData>() {

                    @Override
                    public void onSuccess(
                            @NonNull ProfessionalProfileData data
                    ) {
                        runOnUiThread(() -> {

                            if (!canApplyProfessionalResult(
                                    expectedAccountVersion,
                                    expectedProfessionalVersion,
                                    expectedUserId
                            )) {
                                return;
                            }

                            isLoadingProfessional = false;

                            if (!isValidProfessionalProfile(
                                    data,
                                    expectedUserId
                            )) {
                                showProfessionalError(
                                        "Dữ liệu hồ sơ nghề nghiệp "
                                                + "không hợp lệ."
                                );
                                return;
                            }

                            displayProfessionalProfile(data);

                            showProfessionalContent();
                        });
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        runOnUiThread(() -> {

                            if (!canApplyProfessionalResult(
                                    expectedAccountVersion,
                                    expectedProfessionalVersion,
                                    expectedUserId
                            )) {
                                return;
                            }

                            showProfessionalError(message);
                        });
                    }
                }
        );
    }

    private boolean isValidProfessionalProfile(
            @Nullable ProfessionalProfileData data,
            @NonNull String expectedUserId
    ) {
        return data != null
                && data.belongsToUser(expectedUserId)
                && ReviewResponse.isValidUuid(
                data.getBarberId()
        );
    }

    private void displayProfessionalProfile(
            @NonNull ProfessionalProfileData data
    ) {
        displayBarberInformation(data);

        displayBranchInformation(data);

        displayReviewInformation(data);

        setVisible(
                R.id.btnBarberProfileProfessionalPartialRetry,
                !data.hasCompleteInformation()
                        || data.hasErrors()
        );
    }

    private void displayBarberInformation(
            @NonNull ProfessionalProfileData data
    ) {
        setText(
                R.id.txtBarberProfileBarberId,
                data.getBarberId()
        );

        boolean hasBarberProfile =
                data.hasBarberProfile();

        setVisible(
                R.id.layoutBarberProfileBarberDetails,
                hasBarberProfile
        );

        if (!hasBarberProfile) {
            setSectionError(
                    R.id.txtBarberProfileBarberError,
                    displayValue(
                            data.getBarberError(),
                            "Không thể tải thông tin nghề nghiệp."
                    )
            );

            return;
        }

        setSectionError(
                R.id.txtBarberProfileBarberError,
                null
        );

        setText(
                R.id.txtBarberProfileBarberName,
                displayValue(
                        data.getBarberName(),
                        NOT_UPDATED
                )
        );

        Integer experienceYears =
                data.getExperienceYears();

        setText(
                R.id.txtBarberProfileExperienceYears,
                experienceYears == null
                        ? NOT_AVAILABLE
                        : formatCount(experienceYears) + " năm"
        );

        setText(
                R.id.txtBarberProfileBio,
                displayValue(
                        data.getBarberBio(),
                        NOT_UPDATED
                )
        );

        displayBarberStatus(data.getBarberStatus());
    }

    private void displayBarberStatus(
            @Nullable String status
    ) {
        String displayStatus;
        int statusColor;

        if ("ACTIVE".equalsIgnoreCase(status)) {
            displayStatus = "Đang hoạt động";
            statusColor = R.color.success;

        } else if ("INACTIVE".equalsIgnoreCase(status)) {
            displayStatus = "Không hoạt động";
            statusColor = R.color.error;

        } else {
            displayStatus = NOT_AVAILABLE;
            statusColor = R.color.text_secondary;
        }

        setText(
                R.id.txtBarberProfileBarberStatus,
                displayStatus
        );

        setTextColor(
                R.id.txtBarberProfileBarberStatus,
                statusColor
        );
    }

    private void displayBranchInformation(
            @NonNull ProfessionalProfileData data
    ) {
        String branchId =
                data.getBranchId();

        boolean hasBranchId =
                ReviewResponse.isValidUuid(branchId);

        setVisible(
                R.id.layoutBarberProfileBranchIdentity,
                hasBranchId
        );

        setText(
                R.id.txtBarberProfileBranchId,
                hasBranchId
                        ? branchId
                        : NOT_AVAILABLE
        );

        boolean hasBranchInformation =
                data.hasBranchInformation();

        setVisible(
                R.id.layoutBarberProfileBranchDetails,
                hasBranchInformation
        );

        if (!hasBranchInformation) {
            setSectionError(
                    R.id.txtBarberProfileBranchError,
                    displayValue(
                            data.getBranchError(),
                            "Không thể tải thông tin chi nhánh."
                    )
            );

            return;
        }

        setSectionError(
                R.id.txtBarberProfileBranchError,
                null
        );

        setText(
                R.id.txtBarberProfileBranchName,
                displayValue(
                        data.getBranchName(),
                        NOT_AVAILABLE
                )
        );

        setText(
                R.id.txtBarberProfileBranchAddress,
                displayValue(
                        data.getBranchAddress(),
                        NOT_UPDATED
                )
        );
    }

    private void displayReviewInformation(
            @NonNull ProfessionalProfileData data
    ) {
        boolean hasReviewStatistics =
                data.hasReviewStatistics();

        setVisible(
                R.id.layoutBarberProfileReviewDetails,
                hasReviewStatistics
        );

        if (!hasReviewStatistics) {
            ratingBarAverage.setRating(0f);

            setSectionError(
                    R.id.txtBarberProfileReviewError,
                    displayValue(
                            data.getReviewError(),
                            "Không thể tải thống kê đánh giá."
                    )
            );

            return;
        }

        setSectionError(
                R.id.txtBarberProfileReviewError,
                null
        );

        setText(
                R.id.txtBarberProfileTotalReviews,
                formatNullableCount(
                        data.getTotalReviewCount()
                )
        );

        setText(
                R.id.txtBarberProfileVisibleReviews,
                formatNullableCount(
                        data.getVisibleReviewCount()
                )
        );

        setText(
                R.id.txtBarberProfileHiddenReviews,
                formatNullableCount(
                        data.getHiddenReviewCount()
                )
        );

        Double averageRating =
                data.getAverageRating();

        if (data.hasVisibleReviews()
                && averageRating != null) {

            setText(
                    R.id.txtBarberProfileAverageRating,
                    String.format(
                            VIETNAM_LOCALE,
                            "%.2f/5",
                            averageRating
                    )
            );

            ratingBarAverage.setRating(
                    averageRating.floatValue()
            );

            setVisible(
                    R.id.txtBarberProfileReviewEmpty,
                    false
            );

        } else {

            setText(
                    R.id.txtBarberProfileAverageRating,
                    NOT_AVAILABLE
            );

            ratingBarAverage.setRating(0f);

            Integer totalReviews =
                    data.getTotalReviewCount();

            String emptyMessage =
                    totalReviews != null
                            && totalReviews > 0
                            ? "Hiện không có đánh giá công khai "
                              + "để tính điểm trung bình."
                            : "Bạn chưa nhận được đánh giá "
                              + "từ khách hàng.";

            setText(
                    R.id.txtBarberProfileReviewEmpty,
                    emptyMessage
            );

            setVisible(
                    R.id.txtBarberProfileReviewEmpty,
                    true
            );
        }
    }

    private void openEditProfile() {
        if (!canUpdateScreen()
                || isLoadingAccount
                || isOpeningEditProfile
                || currentUser == null
                || !ensureBarberSession()) {
            return;
        }

        isOpeningEditProfile = true;

        updateActionButtons();

        Intent intent = new Intent(
                this,
                BarberEditProfileActivity.class
        );

        try {
            startActivity(intent);

        } catch (ActivityNotFoundException exception) {
            isOpeningEditProfile = false;

            updateActionButtons();

            Toast.makeText(
                    this,
                    "Không thể mở màn hình chỉnh sửa hồ sơ.",
                    Toast.LENGTH_SHORT
            ).show();
        }
    }

    private void confirmLogout() {
        if (!canUpdateScreen()
                || isOpeningEditProfile
                || isShowingLogoutDialog
                || !ensureBarberSession()) {
            return;
        }

        isShowingLogoutDialog = true;

        androidx.appcompat.app.AlertDialog dialog =
                new MaterialAlertDialogBuilder(this)
                        .setTitle("Đăng xuất")
                        .setMessage(
                                "Bạn có chắc chắn muốn đăng xuất "
                                        + "khỏi tài khoản Barber không?"
                        )
                        .setNegativeButton("Hủy", null)
                        .setPositiveButton(
                                "Đăng xuất",
                                (dialogInterface, which) ->
                                        performLogout()
                        )
                        .create();

        dialog.setOnDismissListener(
                dialogInterface -> {
                    isShowingLogoutDialog = false;
                }
        );

        dialog.show();
    }

    private void performLogout() {
        if (!canUpdateScreen()
                || isLoggingOut
                || !ensureBarberSession()) {
            return;
        }

        isLoggingOut = true;

        invalidateProfileRequests();

        currentUser = null;

        setVisible(
                R.id.scrollBarberProfileContent,
                false
        );

        setVisible(
                R.id.layoutBarberProfileLoading,
                false
        );

        setVisible(
                R.id.layoutBarberProfileError,
                false
        );

        setVisible(
                R.id.layoutBarberProfileLogoutLoading,
                true
        );

        setLogoutMessage(null);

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
        if (isFinishing()
                || isDestroyed()
                || isRedirectingToLogin) {
            return;
        }

        isLoggingOut = false;

        setVisible(
                R.id.layoutBarberProfileLogoutLoading,
                false
        );

        String message =
                displayValue(
                        result.getMessage(),
                        "Không xác định được kết quả đăng xuất."
                );

        if (result.isSignedOut()) {

            if (sessionManager.isLoggedIn()) {
                finish();
                return;
            }

            Toast.makeText(
                    getApplicationContext(),
                    message,
                    Toast.LENGTH_LONG
            ).show();

            openLogin();

            return;
        }

        if (!hasValidBarberSession()) {

            if (sessionManager.hasAuthenticatedSession()) {
                finish();

            } else {

                Toast.makeText(
                        getApplicationContext(),
                        message,
                        Toast.LENGTH_LONG
                ).show();

                openLogin();
            }

            return;
        }

        if (isScreenActive) {

            loadProfile();

            setLogoutMessage(message);

        } else {
            setLogoutMessage(message);

            updateActionButtons();
        }
    }

    private void resetProfessionalContent() {
        setVisible(
                R.id.layoutBarberProfileProfessionalLoading,
                false
        );

        setVisible(
                R.id.layoutBarberProfileProfessionalError,
                false
        );

        setVisible(
                R.id.layoutBarberProfileProfessionalContent,
                false
        );

        setVisible(
                R.id.layoutBarberProfileBarberDetails,
                false
        );

        setVisible(
                R.id.layoutBarberProfileBranchIdentity,
                false
        );

        setVisible(
                R.id.layoutBarberProfileBranchDetails,
                false
        );

        setVisible(
                R.id.layoutBarberProfileReviewDetails,
                false
        );

        setVisible(
                R.id.txtBarberProfileReviewEmpty,
                false
        );

        setVisible(
                R.id.btnBarberProfileProfessionalPartialRetry,
                false
        );

        setSectionError(
                R.id.txtBarberProfileBarberError,
                null
        );

        setSectionError(
                R.id.txtBarberProfileBranchError,
                null
        );

        setSectionError(
                R.id.txtBarberProfileReviewError,
                null
        );

        ratingBarAverage.setRating(0f);
    }

    private void showAccountLoading() {
        setVisible(
                R.id.scrollBarberProfileContent,
                false
        );

        setVisible(
                R.id.layoutBarberProfileError,
                false
        );

        setVisible(
                R.id.layoutBarberProfileLoading,
                true
        );

        updateActionButtons();
    }

    private void showAccountContent() {
        setVisible(
                R.id.layoutBarberProfileLoading,
                false
        );

        setVisible(
                R.id.layoutBarberProfileError,
                false
        );

        setVisible(
                R.id.scrollBarberProfileContent,
                true
        );

        updateActionButtons();
    }

    private void showAccountError(
            @Nullable String message
    ) {
        invalidateProfileRequests();

        currentUser = null;

        setVisible(
                R.id.scrollBarberProfileContent,
                false
        );

        setVisible(
                R.id.layoutBarberProfileLoading,
                false
        );

        setVisible(
                R.id.layoutBarberProfileError,
                true
        );

        setText(
                R.id.txtBarberProfileError,
                displayValue(
                        message,
                        "Không thể tải hồ sơ tài khoản. "
                                + "Vui lòng thử lại."
                )
        );

        updateActionButtons();
    }

    private void showProfessionalLoading() {
        setVisible(
                R.id.layoutBarberProfileProfessionalContent,
                false
        );

        setVisible(
                R.id.layoutBarberProfileProfessionalError,
                false
        );

        setVisible(
                R.id.layoutBarberProfileProfessionalLoading,
                true
        );

        updateActionButtons();
    }

    private void showProfessionalContent() {
        setVisible(
                R.id.layoutBarberProfileProfessionalLoading,
                false
        );

        setVisible(
                R.id.layoutBarberProfileProfessionalError,
                false
        );

        setVisible(
                R.id.layoutBarberProfileProfessionalContent,
                true
        );

        updateActionButtons();
    }

    private void showProfessionalError(
            @Nullable String message
    ) {
        isLoadingProfessional = false;

        setVisible(
                R.id.layoutBarberProfileProfessionalLoading,
                false
        );

        setVisible(
                R.id.layoutBarberProfileProfessionalContent,
                false
        );

        setVisible(
                R.id.layoutBarberProfileProfessionalError,
                true
        );

        setText(
                R.id.txtBarberProfileProfessionalError,
                displayValue(
                        message,
                        "Không thể tải hồ sơ nghề nghiệp. "
                                + "Vui lòng thử lại."
                )
        );

        updateActionButtons();
    }

    private void setSectionError(
            int viewId,
            @Nullable String message
    ) {
        setText(
                viewId,
                isBlank(message)
                        ? ""
                        : message.trim()
        );

        setVisible(
                viewId,
                !isBlank(message)
        );
    }

    private void setLogoutMessage(
            @Nullable String message
    ) {
        setSectionError(
                R.id.txtBarberProfileLogoutMessage,
                message
        );
    }

    private void updateActionButtons() {
        boolean canInteract =
                canUpdateScreen()
                        && !isOpeningEditProfile;

        boolean canLoadAccount =
                canInteract
                        && !isLoadingAccount
                        && !isLoadingProfessional;

        boolean canEdit =
                canInteract
                        && !isLoadingAccount
                        && currentUser != null;

        boolean canLoadProfessional =
                canEdit
                        && !isLoadingProfessional;

        setEnabled(
                R.id.btnBarberProfileBack,
                canInteract
        );

        setEnabled(
                R.id.btnBarberProfileRefresh,
                canLoadAccount
        );

        setEnabled(
                R.id.btnBarberProfileRetry,
                canLoadAccount
        );

        setEnabled(
                R.id.btnBarberProfileEdit,
                canEdit
        );

        setEnabled(
                R.id.btnBarberProfileProfessionalRetry,
                canLoadProfessional
        );

        setEnabled(
                R.id.btnBarberProfileProfessionalPartialRetry,
                canLoadProfessional
        );

        setEnabled(
                R.id.btnBarberProfileLogout,
                canInteract
        );
    }

    private boolean canApplyAccountResult(
            long expectedVersion
    ) {
        return expectedVersion == accountRequestVersion
                && isLoadingAccount
                && canUpdateScreen()
                && ensureBarberSession();
    }

    private boolean canApplyProfessionalResult(
            long expectedAccountVersion,
            long expectedProfessionalVersion,
            @NonNull String expectedUserId
    ) {
        return expectedAccountVersion == accountRequestVersion
                && expectedProfessionalVersion
                == professionalRequestVersion
                && isLoadingProfessional
                && !isLoadingAccount
                && canUpdateScreen()
                && currentUser != null
                && sameUuid(
                currentUser.getUserId(),
                expectedUserId
        )
                && ensureBarberSession();
    }

    private boolean canUpdateScreen() {
        return isScreenActive
                && !isLoggingOut
                && !isFinishing()
                && !isDestroyed()
                && !isRedirectingToLogin;
    }

    private void invalidateProfileRequests() {
        accountRequestVersion++;

        professionalRequestVersion++;

        isLoadingAccount = false;
        isLoadingProfessional = false;
    }

    private boolean hasValidBarberSession() {
        if (sessionManager == null
                || screenSession == null
                || isFinishing()
                || isDestroyed()
                || isRedirectingToLogin) {
            return false;
        }

        SessionManager.SessionSnapshot currentSnapshot =
                sessionManager.getSessionSnapshot();

        return currentSnapshot != null
                && currentSnapshot.isAuthenticated()
                && SessionManager.ROLE_BARBER.equals(
                currentSnapshot.getUserRole()
        )
                && ReviewResponse.isValidUuid(
                currentSnapshot.getUserId()
        )
                && sessionManager.isCurrentSession(
                screenSession
        );
    }

    private boolean ensureBarberSession() {
        if (isFinishing()
                || isDestroyed()
                || isRedirectingToLogin
                || isLoggingOut) {
            return false;
        }

        if (hasValidBarberSession()) {
            return true;
        }

        currentUser = null;

        invalidateProfileRequests();

        if (scrollContent != null) {
            scrollContent.setVisibility(View.GONE);
        }

        if (sessionManager != null
                && sessionManager.hasAuthenticatedSession()) {
            finish();

        } else {
            openLogin();
        }

        return false;
    }

    private void openLogin() {
        if (isFinishing()
                || isDestroyed()
                || isRedirectingToLogin) {
            return;
        }

        isRedirectingToLogin = true;
        isScreenActive = false;

        invalidateProfileRequests();

        currentUser = null;

        if (scrollContent != null) {
            scrollContent.setVisibility(View.GONE);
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

    @NonNull
    private String getNameInitials(
            @Nullable String fullName
    ) {
        if (isBlank(fullName)) {
            return "B";
        }

        String[] nameParts =
                fullName.trim().split("\\s+");

        if (nameParts.length == 0) {
            return "B";
        }

        String firstInitial =
                getFirstCharacter(nameParts[0]);

        if (nameParts.length == 1) {
            return firstInitial.toUpperCase(
                    VIETNAM_LOCALE
            );
        }

        String lastInitial =
                getFirstCharacter(
                        nameParts[nameParts.length - 1]
                );

        return (firstInitial + lastInitial)
                .toUpperCase(VIETNAM_LOCALE);
    }

    @NonNull
    private String getFirstCharacter(
            @NonNull String value
    ) {
        if (value.isEmpty()) {
            return "";
        }

        int codePoint =
                value.codePointAt(0);

        return new String(
                Character.toChars(codePoint)
        );
    }

    @NonNull
    private String formatBirthDate(
            @Nullable String birthDate
    ) {
        if (isBlank(birthDate)) {
            return NOT_UPDATED;
        }

        String normalized =
                birthDate.trim();

        if (!normalized.matches(
                "\\d{4}-\\d{2}-\\d{2}"
        )) {
            return NOT_AVAILABLE;
        }

        Date date = parseDate(
                normalized,
                "yyyy-MM-dd",
                "UTC"
        );

        if (date == null) {
            return NOT_AVAILABLE;
        }

        SimpleDateFormat displayFormat =
                new SimpleDateFormat(
                        "dd/MM/yyyy",
                        VIETNAM_LOCALE
                );

        displayFormat.setTimeZone(
                TimeZone.getTimeZone("UTC")
        );

        return displayFormat.format(date);
    }

    @NonNull
    private String formatDateTime(
            @Nullable String value
    ) {
        if (isBlank(value)) {
            return NOT_AVAILABLE;
        }

        String normalized =
                value.trim();

        Date date = parseDate(
                normalized,
                "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
                "UTC"
        );

        if (date == null) {
            date = parseDate(
                    normalized,
                    "yyyy-MM-dd'T'HH:mm:ssXXX",
                    "UTC"
            );
        }

        if (date == null) {
            return NOT_AVAILABLE;
        }

        SimpleDateFormat displayFormat =
                new SimpleDateFormat(
                        "dd/MM/yyyy • HH:mm",
                        VIETNAM_LOCALE
                );

        displayFormat.setTimeZone(
                TimeZone.getTimeZone(
                        VIETNAM_TIME_ZONE
                )
        );

        return displayFormat.format(date);
    }

    @Nullable
    private Date parseDate(
            @NonNull String value,
            @NonNull String pattern,
            @NonNull String timeZone
    ) {
        SimpleDateFormat dateFormat =
                new SimpleDateFormat(
                        pattern,
                        Locale.US
                );

        dateFormat.setLenient(false);

        dateFormat.setTimeZone(
                TimeZone.getTimeZone(timeZone)
        );

        ParsePosition position =
                new ParsePosition(0);

        Date date =
                dateFormat.parse(value, position);

        if (date == null
                || position.getErrorIndex() >= 0
                || position.getIndex() != value.length()) {
            return null;
        }

        return date;
    }

    @NonNull
    private String formatCount(int count) {
        return NumberFormat.getIntegerInstance(
                VIETNAM_LOCALE
        ).format(count);
    }

    @NonNull
    private String formatNullableCount(
            @Nullable Integer count
    ) {
        return count == null
                ? NOT_AVAILABLE
                : formatCount(count);
    }

    private boolean sameUuid(
            @Nullable String firstId,
            @Nullable String secondId
    ) {
        return firstId != null
                && secondId != null
                && ReviewResponse.isValidUuid(firstId)
                && ReviewResponse.isValidUuid(secondId)
                && firstId.equalsIgnoreCase(secondId);
    }

    private boolean isBlank(
            @Nullable String value
    ) {
        return value == null
                || value.trim().isEmpty();
    }

    @NonNull
    private String displayValue(
            @Nullable String value,
            @NonNull String fallback
    ) {
        return isBlank(value)
                ? fallback
                : value.trim();
    }

    private void setText(
            int viewId,
            @Nullable String value
    ) {
        TextView textView =
                findViewById(viewId);

        textView.setText(value);
    }

    private void setTextColor(
            int viewId,
            int colorResId
    ) {
        TextView textView =
                findViewById(viewId);

        textView.setTextColor(
                ContextCompat.getColor(
                        this,
                        colorResId
                )
        );
    }

    private void setVisible(
            int viewId,
            boolean visible
    ) {
        findViewById(viewId).setVisibility(
                visible
                        ? View.VISIBLE
                        : View.GONE
        );
    }

    private void setEnabled(
            int viewId,
            boolean enabled
    ) {
        findViewById(viewId).setEnabled(enabled);
    }
}