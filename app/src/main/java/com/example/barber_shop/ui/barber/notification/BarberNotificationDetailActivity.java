package com.example.barber_shop.ui.barber.notification;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.dto.response.NotificationResponse;
import com.example.barber_shop.data.repository.BarberNotificationRemoteRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.example.barber_shop.ui.barber.booking.BarberBookingDetailActivity;
import com.google.android.material.chip.Chip;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Objects;
import java.util.TimeZone;

public class BarberNotificationDetailActivity extends AppCompatActivity {

    public static final String EXTRA_NOTIFICATION_ID =
            "extra_notification_id";

    private static final String STATE_SESSION_GENERATION =
            "state_session_generation";

    private static final String STATE_SESSION_USER_ID =
            "state_session_user_id";

    private static final String STATE_NOTIFICATION_ID =
            "state_notification_id";

    private static final String STATE_READ_RECOVERY =
            "state_read_recovery";

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private static final String VIETNAM_TIME_ZONE =
            "Asia/Ho_Chi_Minh";

    private static final String NOT_AVAILABLE = "—";

    private enum ScreenState {
        IDLE,
        LOADING,
        UPDATING,
        CHECKING
    }

    private SessionManager sessionManager;

    private SessionManager.SessionSnapshot screenSession;

    private NotificationResponse currentNotification;

    private String notificationId;

    private ScreenState screenState =
            ScreenState.IDLE;

    private long requestVersion;

    private boolean isScreenActive;

    private boolean isRedirectingToLogin;

    private boolean isOpeningReference;

    private boolean requiresReadRecovery;

    private boolean isReadStatusUncertain;

    private String loadError;

    private String readWarning;

    @Override
    protected void onCreate(
            Bundle savedInstanceState
    ) {
        super.onCreate(savedInstanceState);

        sessionManager =
                new SessionManager(this);

        screenSession =
                sessionManager.getSessionSnapshot();

        if (!hasValidBarberSession()) {

            openLogin();

            return;
        }

        notificationId =
                getNotificationIdFromIntent();

        restoreScreenState(savedInstanceState);

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_barber_notification_detail
        );

        setupWindowInsets();

        setupListeners();

        if (!NotificationResponse.isValidUuid(
                notificationId
        )) {

            loadError =
                    "Không xác định được UUID thông báo hợp lệ.";

            screenState =
                    ScreenState.IDLE;

        } else {

            screenState =
                    ScreenState.LOADING;
        }

        renderScreen();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (!ensureBarberSession()) {
            return;
        }

        isScreenActive = true;

        isOpeningReference = false;

        if (!NotificationResponse.isValidUuid(
                notificationId
        )) {

            showLoadError(
                    "Không xác định được UUID thông báo hợp lệ."
            );

            return;
        }

        if (isBusy()) {

            renderScreen();

            if (requestVersion > 0) {
                return;
            }
        }

        fetchNotification(
                !requiresReadRecovery,
                false
        );
    }

    @Override
    protected void onPause() {

        isScreenActive = false;

        super.onPause();
    }

    @Override
    protected void onSaveInstanceState(
            @NonNull Bundle outState
    ) {
        if (screenSession != null) {

            outState.putString(
                    STATE_SESSION_GENERATION,
                    screenSession.getGeneration()
            );

            outState.putString(
                    STATE_SESSION_USER_ID,
                    screenSession.getUserId()
            );

            outState.putString(
                    STATE_NOTIFICATION_ID,
                    notificationId
            );

            outState.putBoolean(
                    STATE_READ_RECOVERY,
                    requiresReadRecovery
                            || screenState == ScreenState.UPDATING
                            || screenState == ScreenState.CHECKING
            );
        }

        super.onSaveInstanceState(outState);
    }

    @Override
    protected void onDestroy() {

        isScreenActive = false;

        requestVersion++;

        currentNotification = null;

        screenState =
                ScreenState.IDLE;

        super.onDestroy();
    }

    @Nullable
    private String getNotificationIdFromIntent() {

        Intent intent =
                getIntent();

        if (intent == null) {
            return null;
        }

        String value =
                intent.getStringExtra(
                        EXTRA_NOTIFICATION_ID
                );

        if (value == null) {
            return null;
        }

        String normalizedValue =
                value.trim()
                        .toLowerCase(Locale.ROOT);

        return NotificationResponse.isValidUuid(
                normalizedValue
        ) ? normalizedValue : null;
    }

    private void restoreScreenState(
            @Nullable Bundle savedInstanceState
    ) {
        if (savedInstanceState == null
                || screenSession == null) {

            return;
        }

        boolean sameSession =
                Objects.equals(
                        screenSession.getGeneration(),
                        savedInstanceState.getString(
                                STATE_SESSION_GENERATION
                        )
                ) && Objects.equals(
                        screenSession.getUserId(),
                        savedInstanceState.getString(
                                STATE_SESSION_USER_ID
                        )
                );

        boolean sameNotification =
                Objects.equals(
                        notificationId,
                        savedInstanceState.getString(
                                STATE_NOTIFICATION_ID
                        )
                );

        if (!sameSession || !sameNotification) {
            return;
        }

        requiresReadRecovery =
                savedInstanceState.getBoolean(
                        STATE_READ_RECOVERY,
                        false
                );

        if (requiresReadRecovery) {

            isReadStatusUncertain = true;

            readWarning =
                    "Chưa xác định được kết quả cập nhật trước đó. "
                            + "Cần kiểm tra lại trạng thái từ hệ thống.";
        }
    }

    private void setupWindowInsets() {

        View root =
                findViewById(
                        R.id.barberNotificationDetailRoot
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

    private void setupListeners() {

        findViewById(
                R.id.btnBarberNotificationDetailBack
        ).setOnClickListener(
                view -> finish()
        );

        findViewById(
                R.id.btnBarberNotificationDetailRefresh
        ).setOnClickListener(
                view -> refreshNotification()
        );

        findViewById(
                R.id.btnBarberNotificationDetailRetry
        ).setOnClickListener(
                view -> refreshNotification()
        );

        findViewById(
                R.id.btnBarberNotificationDetailRetryRead
        ).setOnClickListener(
                view -> retryReadUpdate()
        );

        findViewById(
                R.id.btnBarberNotificationDetailViewBooking
        ).setOnClickListener(
                view -> openRelatedReference()
        );
    }

    private void refreshNotification() {

        if (!isScreenActive
                || isBusy()
                || !ensureBarberSession()) {

            return;
        }

        if (!NotificationResponse.isValidUuid(
                notificationId
        )) {

            showLoadError(
                    "UUID thông báo không hợp lệ."
            );

            return;
        }

        fetchNotification(
                !requiresReadRecovery,
                currentNotification != null
                        && requiresReadRecovery
        );
    }

    private void fetchNotification(
            boolean autoMarkAsRead,
            boolean keepCurrentContent
    ) {
        if (!ensureBarberSession()) {
            return;
        }

        if (!NotificationResponse.isValidUuid(
                notificationId
        )) {

            showLoadError(
                    "UUID thông báo không hợp lệ."
            );

            return;
        }

        long currentRequestVersion =
                ++requestVersion;

        boolean preserveContent =
                keepCurrentContent
                        && currentNotification != null;

        loadError = null;

        if (preserveContent) {

            screenState =
                    ScreenState.CHECKING;

        } else {

            screenState =
                    ScreenState.LOADING;

            currentNotification = null;
        }

        renderIfActive();

        BarberNotificationRemoteRepository.getMyNotificationById(
                this,
                notificationId,
                new BarberNotificationRemoteRepository
                        .ResultCallback<NotificationResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull NotificationResponse data
                    ) {
                        runOnUiThread(() -> {

                            if (!canApplyResult(
                                    currentRequestVersion
                            )) {

                                return;
                            }

                            if (!isValidNotification(data)) {

                                handleFetchError(
                                        "Dữ liệu thông báo không hợp lệ "
                                                + "hoặc không thuộc tài khoản hiện tại.",
                                        preserveContent
                                );

                                return;
                            }

                            handleFetchedNotification(
                                    data,
                                    autoMarkAsRead
                            );
                        });
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        runOnUiThread(() -> {

                            if (!canApplyResult(
                                    currentRequestVersion
                            )) {

                                return;
                            }

                            handleFetchError(
                                    message,
                                    preserveContent
                            );
                        });
                    }
                }
        );
    }

    private void handleFetchedNotification(
            @NonNull NotificationResponse notification,
            boolean autoMarkAsRead
    ) {
        currentNotification = notification;

        screenState =
                ScreenState.IDLE;

        loadError = null;

        isReadStatusUncertain = false;

        if (notification.isRead()) {

            requiresReadRecovery = false;

            readWarning = null;

            renderIfActive();

            return;
        }

        if (autoMarkAsRead && isScreenActive) {

            startMarkAsRead();

            return;
        }

        if (requiresReadRecovery) {

            readWarning =
                    "Theo lần kiểm tra gần nhất, "
                            + "thông báo vẫn chưa được đánh dấu đã đọc. "
                            + "Bạn có thể thử lại cập nhật trạng thái.";

        } else {

            readWarning = null;
        }

        renderIfActive();
    }

    private void handleFetchError(
            @Nullable String message,
            boolean preserveContent
    ) {
        screenState =
                ScreenState.IDLE;

        if (preserveContent
                && currentNotification != null) {

            requiresReadRecovery = true;

            isReadStatusUncertain = true;

            readWarning =
                    "Không thể kiểm tra lại trạng thái đọc. "
                            + safeMessage(
                            message,
                            "Vui lòng kiểm tra kết nối và thử lại."
                    )
                            + "\nBạn vẫn có thể xem nội dung thông báo đã tải.";

            loadError = null;

            renderIfActive();

            return;
        }

        showLoadError(message);
    }

    private void startMarkAsRead() {

        if (!isScreenActive
                || !ensureBarberSession()
                || currentNotification == null
                || !isValidNotification(
                currentNotification
        )
                || !currentNotification.isUnread()
                || isBusy()) {

            return;
        }

        long currentRequestVersion =
                ++requestVersion;

        screenState =
                ScreenState.UPDATING;

        requiresReadRecovery = true;

        isReadStatusUncertain = false;

        readWarning = null;

        renderScreen();

        BarberNotificationRemoteRepository.markMyNotificationAsRead(
                this,
                notificationId,
                new BarberNotificationRemoteRepository
                        .UpdateCallback<NotificationResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull NotificationResponse data
                    ) {
                        runOnUiThread(() -> {

                            if (!canApplyResult(
                                    currentRequestVersion
                            )) {

                                return;
                            }

                            if (!isValidNotification(data)
                                    || !data.isRead()) {

                                verifyReadStatus();

                                return;
                            }

                            currentNotification = data;

                            screenState =
                                    ScreenState.IDLE;

                            requiresReadRecovery = false;

                            isReadStatusUncertain = false;

                            readWarning = null;

                            renderIfActive();
                        });
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        runOnUiThread(() -> {

                            if (!canApplyResult(
                                    currentRequestVersion
                            )) {

                                return;
                            }

                            verifyReadStatus();
                        });
                    }

                    @Override
                    public void onUnknownResult(
                            @NonNull String message
                    ) {
                        runOnUiThread(() -> {

                            if (!canApplyResult(
                                    currentRequestVersion
                            )) {

                                return;
                            }

                            verifyReadStatus();
                        });
                    }
                }
        );
    }

    private void verifyReadStatus() {

        requiresReadRecovery = true;

        isReadStatusUncertain = true;

        readWarning = null;

        screenState =
                ScreenState.CHECKING;

        fetchNotification(
                false,
                true
        );
    }

    private void retryReadUpdate() {

        if (!isScreenActive
                || isBusy()
                || !ensureBarberSession()
                || currentNotification == null
                || !requiresReadRecovery) {

            return;
        }

        fetchNotification(
                true,
                true
        );
    }

    private boolean isValidNotification(
            @Nullable NotificationResponse notification
    ) {
        return notification != null
                && screenSession != null
                && notification.isValidForRequest(
                screenSession.getUserId(),
                notificationId
        );
    }

    private boolean canApplyResult(
            long expectedVersion
    ) {
        return expectedVersion == requestVersion
                && !isFinishing()
                && !isDestroyed()
                && !isRedirectingToLogin
                && ensureBarberSession();
    }

    private boolean isBusy() {

        return screenState != ScreenState.IDLE;
    }

    private void renderIfActive() {

        if (isScreenActive
                && !isFinishing()
                && !isDestroyed()
                && !isRedirectingToLogin) {

            renderScreen();
        }
    }

    private void renderScreen() {

        boolean hasContent =
                currentNotification != null
                        && loadError == null;

        boolean showLoading =
                !hasContent
                        && screenState == ScreenState.LOADING;

        boolean showError =
                !hasContent
                        && loadError != null;

        setVisible(
                R.id.scrollBarberNotificationDetail,
                hasContent
        );

        setVisible(
                R.id.layoutBarberNotificationDetailLoading,
                showLoading
        );

        setVisible(
                R.id.layoutBarberNotificationDetailError,
                showError
        );

        setEnabled(
                R.id.btnBarberNotificationDetailRefresh,
                !isBusy()
                        && NotificationResponse.isValidUuid(
                        notificationId
                )
        );

        setEnabled(
                R.id.btnBarberNotificationDetailRetry,
                !isBusy()
                        && NotificationResponse.isValidUuid(
                        notificationId
                )
        );

        if (showError) {

            setText(
                    R.id.txtBarberNotificationDetailError,
                    loadError
            );
        }

        if (hasContent) {

            renderNotificationContent(
                    currentNotification
            );

            renderReadStatus(
                    currentNotification
            );

            renderUpdateState();

            renderRelatedReference(
                    currentNotification
            );

        } else {

            setEnabled(
                    R.id.btnBarberNotificationDetailViewBooking,
                    false
            );

            setEnabled(
                    R.id.btnBarberNotificationDetailRetryRead,
                    false
            );

            setVisible(
                    R.id.layoutBarberNotificationDetailUpdating,
                    false
            );

            setVisible(
                    R.id.layoutBarberNotificationDetailStatusWarning,
                    false
            );
        }
    }

    private void renderNotificationContent(
            @NonNull NotificationResponse notification
    ) {
        setText(
                R.id.txtBarberNotificationDetailType,
                notification.getTypeDisplayName()
        );

        setText(
                R.id.txtBarberNotificationDetailTitle,
                notification.getTitle()
        );

        setText(
                R.id.txtBarberNotificationDetailMessage,
                notification.getMessage()
        );

        setText(
                R.id.txtBarberNotificationDetailCreatedAt,
                formatDateTime(
                        notification.getCreatedAtTimestamp()
                )
        );

        renderNotificationIcon(
                notification
        );
    }

    private void renderNotificationIcon(
            @NonNull NotificationResponse notification
    ) {
        int iconResId =
                R.drawable.ic_barber_nav_notification;

        int iconColorResId =
                R.color.primary;

        switch (notification.getType()) {

            case NotificationResponse.TYPE_BOOKING_CREATED:

                iconResId =
                        R.drawable.ic_barber_nav_booking;

                iconColorResId =
                        R.color.primary;

                break;

            case NotificationResponse.TYPE_BOOKING_CONFIRMED:

                iconResId =
                        R.drawable.ic_barber_nav_booking;

                iconColorResId =
                        R.color.status_confirmed;

                break;

            case NotificationResponse.TYPE_BOOKING_CANCELLED:

                iconResId =
                        R.drawable.ic_barber_warning;

                iconColorResId =
                        R.color.status_cancelled;

                break;

            case NotificationResponse.TYPE_BOOKING_COMPLETED:

                iconResId =
                        R.drawable.ic_barber_completed;

                iconColorResId =
                        R.color.status_completed;

                break;

            case NotificationResponse.TYPE_RESCHEDULE_REQUESTED:

                iconResId =
                        R.drawable.ic_barber_reschedule;

                iconColorResId =
                        R.color.status_pending;

                break;

            case NotificationResponse.TYPE_RESCHEDULE_ACCEPTED:

                iconResId =
                        R.drawable.ic_barber_reschedule;

                iconColorResId =
                        R.color.success;

                break;

            case NotificationResponse.TYPE_RESCHEDULE_REJECTED:

                iconResId =
                        R.drawable.ic_barber_reschedule;

                iconColorResId =
                        R.color.error;

                break;

            default:

                break;
        }

        setImage(
                R.id.imgBarberNotificationDetailIcon,
                iconResId,
                iconColorResId
        );

        TextView typeText =
                findViewById(
                        R.id.txtBarberNotificationDetailType
                );

        typeText.setTextColor(
                color(
                        R.color.primary_dark
                )
        );
    }

    private void renderReadStatus(
            @NonNull NotificationResponse notification
    ) {
        Chip readStatusChip =
                findViewById(
                        R.id.chipBarberNotificationDetailReadStatus
                );

        String statusText;

        String readAtText;

        int statusColor;

        if (isReadStatusUncertain) {

            statusText =
                    "Chưa xác nhận";

            readAtText =
                    "Chưa xác định";

            statusColor =
                    R.color.primary_dark;

        } else if (notification.isRead()) {

            statusText =
                    notification.getStatusDisplayName();

            readAtText =
                    formatDateTime(
                            notification.getReadAtTimestamp()
                    );

            statusColor =
                    R.color.success;

        } else {

            statusText =
                    notification.getStatusDisplayName();

            readAtText =
                    "Chưa đọc";

            statusColor =
                    R.color.primary_dark;
        }

        readStatusChip.setText(
                statusText
        );

        readStatusChip.setTextColor(
                color(statusColor)
        );

        readStatusChip.setChipBackgroundColor(
                ColorStateList.valueOf(
                        color(R.color.white)
                )
        );

        readStatusChip.setCheckable(false);

        readStatusChip.setClickable(false);

        readStatusChip.setCheckedIconVisible(false);

        setVisible(
                R.id.layoutBarberNotificationDetailReadAt,
                true
        );

        setText(
                R.id.txtBarberNotificationDetailReadAt,
                readAtText
        );
    }

    private void renderUpdateState() {

        boolean isUpdating =
                screenState == ScreenState.UPDATING;

        boolean isChecking =
                screenState == ScreenState.CHECKING;

        boolean showProgress =
                isUpdating || isChecking;

        setVisible(
                R.id.layoutBarberNotificationDetailUpdating,
                showProgress
        );

        if (showProgress) {

            setText(
                    R.id.txtBarberNotificationDetailUpdateMessage,
                    isChecking
                            ? "Đang kiểm tra lại trạng thái đọc từ hệ thống..."
                            : "Đang cập nhật trạng thái đọc..."
            );
        }

        boolean hasWarning =
                !showProgress
                        && readWarning != null
                        && !readWarning.trim().isEmpty();

        setVisible(
                R.id.layoutBarberNotificationDetailStatusWarning,
                hasWarning
        );

        if (hasWarning) {

            setText(
                    R.id.txtBarberNotificationDetailStatusWarning,
                    readWarning
            );
        }

        setEnabled(
                R.id.btnBarberNotificationDetailRetryRead,
                hasWarning
                        && requiresReadRecovery
                        && !isBusy()
        );
    }

    private void renderRelatedReference(
            @NonNull NotificationResponse notification
    ) {
        String bookingId =
                notification.getBookingId();

        String rescheduleRequestId =
                notification.getRescheduleRequestId();

        if (NotificationResponse.isValidUuid(
                bookingId
        )) {

            setVisible(
                    R.id.layoutBarberNotificationDetailBooking,
                    true
            );

            setText(
                    R.id.txtBarberNotificationDetailReferenceTitle,
                    "Lịch hẹn liên quan"
            );

            setText(
                    R.id.txtBarberNotificationDetailReferenceLabel,
                    "Mã lịch hẹn"
            );

            setText(
                    R.id.txtBarberNotificationDetailBookingCode,
                    bookingId
            );

            setText(
                    R.id.txtBarberNotificationDetailReferenceDescription,
                    "Xem thông tin và trạng thái lịch hẹn "
                            + "liên quan đến thông báo này."
            );

            setText(
                    R.id.btnBarberNotificationDetailViewBooking,
                    "Xem chi tiết lịch hẹn"
            );

            setImage(
                    R.id.imgBarberNotificationDetailReferenceIcon,
                    R.drawable.ic_barber_nav_booking,
                    R.color.primary
            );

            setEnabled(
                    R.id.btnBarberNotificationDetailViewBooking,
                    !isBusy()
                            && !isOpeningReference
            );

            return;
        }

        if (NotificationResponse.isValidUuid(
                rescheduleRequestId
        )) {

            setVisible(
                    R.id.layoutBarberNotificationDetailBooking,
                    true
            );

            setText(
                    R.id.txtBarberNotificationDetailReferenceTitle,
                    "Đề xuất đổi lịch liên quan"
            );

            setText(
                    R.id.txtBarberNotificationDetailReferenceLabel,
                    "Mã đề xuất đổi lịch"
            );

            setText(
                    R.id.txtBarberNotificationDetailBookingCode,
                    rescheduleRequestId
            );

            setText(
                    R.id.txtBarberNotificationDetailReferenceDescription,
                    "Thông báo liên quan đến đề xuất đổi lịch. "
                            + "Chức năng mở trực tiếp đề xuất đang được hoàn thiện."
            );

            setText(
                    R.id.btnBarberNotificationDetailViewBooking,
                    "Xem đề xuất đổi lịch"
            );

            setImage(
                    R.id.imgBarberNotificationDetailReferenceIcon,
                    R.drawable.ic_barber_reschedule,
                    R.color.primary
            );

            setEnabled(
                    R.id.btnBarberNotificationDetailViewBooking,
                    false
            );

            return;
        }

        setVisible(
                R.id.layoutBarberNotificationDetailBooking,
                false
        );

        setEnabled(
                R.id.btnBarberNotificationDetailViewBooking,
                false
        );
    }

    private void openRelatedReference() {

        if (!isScreenActive
                || !ensureBarberSession()
                || isBusy()
                || isOpeningReference
                || !isValidNotification(
                currentNotification
        )) {

            return;
        }

        String bookingId =
                currentNotification.getBookingId();

        if (!NotificationResponse.isValidUuid(
                bookingId
        )) {

            return;
        }

        isOpeningReference = true;

        setEnabled(
                R.id.btnBarberNotificationDetailViewBooking,
                false
        );

        Intent intent =
                new Intent(
                        this,
                        BarberBookingDetailActivity.class
                );

        intent.putExtra(
                BarberBookingDetailActivity.EXTRA_BOOKING_ID,
                bookingId
        );

        startActivity(intent);
    }

    private void showLoadError(
            @Nullable String message
    ) {
        screenState =
                ScreenState.IDLE;

        currentNotification = null;

        loadError =
                safeMessage(
                        message,
                        "Không thể tải chi tiết thông báo. "
                                + "Vui lòng thử lại."
                );

        renderIfActive();
    }

    @NonNull
    private String formatDateTime(
            @Nullable Long timestamp
    ) {
        if (timestamp == null) {
            return NOT_AVAILABLE;
        }

        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        "dd/MM/yyyy • HH:mm",
                        VIETNAM_LOCALE
                );

        formatter.setTimeZone(
                TimeZone.getTimeZone(
                        VIETNAM_TIME_ZONE
                )
        );

        return formatter.format(
                new Date(timestamp)
        );
    }

    private boolean hasValidBarberSession() {

        if (sessionManager == null
                || screenSession == null
                || isFinishing()
                || isDestroyed()
                || isRedirectingToLogin) {

            return false;
        }

        SessionManager.SessionSnapshot current =
                sessionManager.getSessionSnapshot();

        return current != null
                && current.isAuthenticated()
                && SessionManager.ROLE_BARBER.equals(
                current.getUserRole()
        )
                && NotificationResponse.isValidUuid(
                current.getUserId()
        )
                && sessionManager.isCurrentSession(
                screenSession
        );
    }

    private boolean ensureBarberSession() {

        if (isFinishing()
                || isDestroyed()
                || isRedirectingToLogin) {

            return false;
        }

        if (hasValidBarberSession()) {
            return true;
        }

        openLogin();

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

        requestVersion++;

        currentNotification = null;

        screenState =
                ScreenState.IDLE;

        Intent intent =
                new Intent(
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

    private void setText(
            int viewId,
            @Nullable String value
    ) {
        TextView textView =
                findViewById(viewId);

        textView.setText(value);
    }

    private void setVisible(
            int viewId,
            boolean visible
    ) {
        View view =
                findViewById(viewId);

        view.setVisibility(
                visible
                        ? View.VISIBLE
                        : View.GONE
        );
    }

    private void setEnabled(
            int viewId,
            boolean enabled
    ) {
        findViewById(viewId)
                .setEnabled(enabled);
    }

    private void setImage(
            int viewId,
            int drawableResId,
            int colorResId
    ) {
        ImageView imageView =
                findViewById(viewId);

        imageView.setImageResource(
                drawableResId
        );

        imageView.setImageTintList(
                ColorStateList.valueOf(
                        color(colorResId)
                )
        );
    }

    private int color(
            int colorResId
    ) {
        return ContextCompat.getColor(
                this,
                colorResId
        );
    }

    @NonNull
    private String safeMessage(
            @Nullable String message,
            @NonNull String fallback
    ) {
        return message == null
                || message.trim().isEmpty()
                ? fallback
                : message.trim();
    }
}