package com.example.barber_shop.ui.barber.booking;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.NestedScrollView;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.dto.response.BarberResponse;
import com.example.barber_shop.data.remote.dto.response.BookingResponse;
import com.example.barber_shop.data.remote.dto.response.BranchResponse;
import com.example.barber_shop.data.remote.dto.response.ServiceResponse;
import com.example.barber_shop.data.repository.BarberBookingRemoteRepository;
import com.example.barber_shop.data.repository.BarberRepository;
import com.example.barber_shop.data.repository.BranchRepository;
import com.example.barber_shop.data.repository.ServiceRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.chip.Chip;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.text.NumberFormat;
import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import java.util.regex.Pattern;

public class BarberBookingDetailActivity extends AppCompatActivity {

    public static final String EXTRA_BOOKING_CODE =
            "extra_booking_code";

    public static final String EXTRA_BOOKING_ID =
            "extra_booking_id";

    private static final String TEXT_NOT_AVAILABLE = "—";

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private static final TimeZone VIETNAM_TIME_ZONE =
            TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    private static final Pattern UUID_PATTERN = Pattern.compile(
            "^[0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}$"
    );

    private View btnBarberDetailBack;
    private View btnBarberDetailRefresh;

    private NestedScrollView scrollBarberBookingDetail;

    private TextView txtBarberDetailBookingCode;
    private Chip chipBarberDetailStatus;

    private TextView txtBarberDetailCustomerId;
    private TextView txtBarberDetailServiceName;
    private TextView txtBarberDetailBarberName;
    private TextView txtBarberDetailBranchName;

    private TextView txtBarberDetailBookingDate;
    private TextView txtBarberDetailBookingTime;
    private TextView txtBarberDetailDuration;

    private TextView txtBarberDetailConfirmedAt;
    private TextView txtBarberDetailStartedAt;
    private TextView txtBarberDetailCompletedAt;
    private TextView txtBarberDetailActualDuration;

    private TextView txtBarberDetailOriginalPrice;
    private TextView txtBarberDetailPromotionName;
    private TextView txtBarberDetailDiscountAmount;
    private TextView txtBarberDetailTotalPrice;

    private View layoutBarberDetailPromotion;

    private View cardBarberDetailNote;
    private TextView txtBarberDetailNote;

    private View cardBarberDetailCancellation;
    private TextView txtBarberDetailCancellationReason;
    private TextView txtBarberDetailCancelledByRole;
    private TextView txtBarberDetailCancelledAt;

    private TextView txtBarberDetailStatusMessage;

    private View cardBarberDetailActions;
    private View btnBarberDetailStartBooking;
    private View btnBarberDetailCompleteBooking;
    private View btnBarberDetailProposeReschedule;
    private View layoutBarberDetailUpdating;

    private View layoutBarberDetailLoading;
    private View layoutBarberDetailError;

    private TextView txtBarberDetailError;
    private View btnBarberDetailRetry;

    private SessionManager sessionManager;

    private SessionManager.SessionSnapshot screenSession;

    private SessionManager.SessionSnapshot loadedSession;

    private BookingResponse currentBooking;

    private String bookingId;

    private String mutationNotice;

    private boolean isLoading = false;
    private boolean isUpdating = false;
    private boolean isScreenActive = false;
    private boolean isRedirectingToLogin = false;

    private long loadRequestVersion = 0;

    private AlertDialog activeDialog;

    private final Handler mainHandler =
            new Handler(Looper.getMainLooper());

    private final Runnable actionRefreshRunnable = () -> {

        if (isScreenActive
                && !isFinishing()
                && !isDestroyed()
                && !isLoading
                && !isUpdating
                && currentBooking != null
                && ensureBarberSession()) {

            renderBookingActions();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);

        screenSession = sessionManager.getSessionSnapshot();

        if (!isValidBarberSnapshot(screenSession)) {
            openLogin();
            return;
        }

        bookingId = readBookingId();

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_barber_booking_detail
        );

        setupWindowInsets();
        initViews();
        setupListeners();

        if (!isValidUuid(bookingId)) {

            showError(
                    "Mã lịch hẹn không hợp lệ hoặc chưa được cung cấp."
            );

            btnBarberDetailRetry.setEnabled(false);
            btnBarberDetailRefresh.setEnabled(false);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (isFinishing()
                || isRedirectingToLogin
                || !ensureBarberSession()) {
            return;
        }

        isScreenActive = true;

        if (!isValidUuid(bookingId)) {
            return;
        }

        if (isUpdating) {

            renderBookingActions();

            return;
        }

        loadBookingDetail();
    }

    @Override
    protected void onPause() {

        isScreenActive = false;

        loadRequestVersion++;

        isLoading = false;

        mainHandler.removeCallbacks(
                actionRefreshRunnable
        );

        dismissActiveDialog();

        super.onPause();
    }

    @Override
    protected void onDestroy() {

        isScreenActive = false;

        loadRequestVersion++;

        mainHandler.removeCallbacksAndMessages(null);

        dismissActiveDialog();

        currentBooking = null;
        loadedSession = null;

        super.onDestroy();
    }

    @Nullable
    private String readBookingId() {

        Intent intent = getIntent();

        if (intent == null) {
            return null;
        }

        String id = intent.getStringExtra(
                EXTRA_BOOKING_ID
        );

        if (isBlank(id)) {

            id = intent.getStringExtra(
                    EXTRA_BOOKING_CODE
            );
        }

        return normalizeOptional(id);
    }

    private void setupWindowInsets() {

        View root = findViewById(
                R.id.barberBookingDetailRoot
        );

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

        btnBarberDetailBack = findViewById(
                R.id.btnBarberDetailBack
        );

        btnBarberDetailRefresh = findViewById(
                R.id.btnBarberDetailRefresh
        );

        scrollBarberBookingDetail = findViewById(
                R.id.scrollBarberBookingDetail
        );

        txtBarberDetailBookingCode = findViewById(
                R.id.txtBarberDetailBookingCode
        );

        chipBarberDetailStatus = findViewById(
                R.id.chipBarberDetailStatus
        );

        txtBarberDetailCustomerId = findViewById(
                R.id.txtBarberDetailCustomerId
        );

        txtBarberDetailServiceName = findViewById(
                R.id.txtBarberDetailServiceName
        );

        txtBarberDetailBarberName = findViewById(
                R.id.txtBarberDetailBarberName
        );

        txtBarberDetailBranchName = findViewById(
                R.id.txtBarberDetailBranchName
        );

        txtBarberDetailBookingDate = findViewById(
                R.id.txtBarberDetailBookingDate
        );

        txtBarberDetailBookingTime = findViewById(
                R.id.txtBarberDetailBookingTime
        );

        txtBarberDetailDuration = findViewById(
                R.id.txtBarberDetailDuration
        );

        txtBarberDetailConfirmedAt = findViewById(
                R.id.txtBarberDetailConfirmedAt
        );

        txtBarberDetailStartedAt = findViewById(
                R.id.txtBarberDetailStartedAt
        );

        txtBarberDetailCompletedAt = findViewById(
                R.id.txtBarberDetailCompletedAt
        );

        txtBarberDetailActualDuration = findViewById(
                R.id.txtBarberDetailActualDuration
        );

        txtBarberDetailOriginalPrice = findViewById(
                R.id.txtBarberDetailOriginalPrice
        );

        txtBarberDetailPromotionName = findViewById(
                R.id.txtBarberDetailPromotionName
        );

        txtBarberDetailDiscountAmount = findViewById(
                R.id.txtBarberDetailDiscountAmount
        );

        txtBarberDetailTotalPrice = findViewById(
                R.id.txtBarberDetailTotalPrice
        );

        layoutBarberDetailPromotion = findViewById(
                R.id.layoutBarberDetailPromotion
        );

        cardBarberDetailNote = findViewById(
                R.id.cardBarberDetailNote
        );

        txtBarberDetailNote = findViewById(
                R.id.txtBarberDetailNote
        );

        cardBarberDetailCancellation = findViewById(
                R.id.cardBarberDetailCancellation
        );

        txtBarberDetailCancellationReason = findViewById(
                R.id.txtBarberDetailCancellationReason
        );

        txtBarberDetailCancelledByRole = findViewById(
                R.id.txtBarberDetailCancelledByRole
        );

        txtBarberDetailCancelledAt = findViewById(
                R.id.txtBarberDetailCancelledAt
        );

        txtBarberDetailStatusMessage = findViewById(
                R.id.txtBarberDetailStatusMessage
        );

        cardBarberDetailActions = findViewById(
                R.id.cardBarberDetailActions
        );

        btnBarberDetailStartBooking = findViewById(
                R.id.btnBarberDetailStartBooking
        );

        btnBarberDetailCompleteBooking = findViewById(
                R.id.btnBarberDetailCompleteBooking
        );

        btnBarberDetailProposeReschedule = findViewById(
                R.id.btnBarberDetailProposeReschedule
        );

        layoutBarberDetailUpdating = findViewById(
                R.id.layoutBarberDetailUpdating
        );

        layoutBarberDetailLoading = findViewById(
                R.id.layoutBarberDetailLoading
        );

        layoutBarberDetailError = findViewById(
                R.id.layoutBarberDetailError
        );

        txtBarberDetailError = findViewById(
                R.id.txtBarberDetailError
        );

        btnBarberDetailRetry = findViewById(
                R.id.btnBarberDetailRetry
        );
    }

    private void setupListeners() {

        btnBarberDetailBack.setOnClickListener(
                v -> finish()
        );

        btnBarberDetailRefresh.setOnClickListener(
                v -> refreshBookingDetail()
        );

        btnBarberDetailRetry.setOnClickListener(
                v -> refreshBookingDetail()
        );

        btnBarberDetailStartBooking.setOnClickListener(
                v -> handleStartBooking()
        );

        btnBarberDetailCompleteBooking.setOnClickListener(
                v -> handleCompleteBooking()
        );

        btnBarberDetailProposeReschedule.setOnClickListener(
                v -> handleProposeReschedule()
        );
    }

    private void refreshBookingDetail() {

        if (!isScreenActive
                || isLoading
                || isUpdating
                || !ensureBarberSession()) {
            return;
        }

        mutationNotice = null;

        loadBookingDetail();
    }

    private void loadBookingDetail() {

        if (!isScreenActive
                || isUpdating
                || !ensureBarberSession()) {
            return;
        }

        if (!isValidUuid(bookingId)) {

            showError(
                    "Mã lịch hẹn không hợp lệ."
            );

            return;
        }

        final SessionManager.SessionSnapshot snapshot =
                sessionManager.getSessionSnapshot();

        final long requestVersion =
                ++loadRequestVersion;

        currentBooking = null;
        loadedSession = null;

        showLoading();

        BarberBookingRemoteRepository
                .getBarberBookingById(
                        this,
                        bookingId,
                        new BarberBookingRemoteRepository.BookingCallback() {

                            @Override
                            public void onSuccess(
                                    @NonNull BookingResponse booking
                            ) {
                                if (!canApplyLoadResult(
                                        requestVersion,
                                        snapshot
                                )) {
                                    return;
                                }

                                currentBooking = booking;

                                loadedSession = snapshot;

                                isLoading = false;

                                bindBookingDetail(booking);

                                showContent();

                                renderBookingActions();

                                loadReferenceData(
                                        booking,
                                        requestVersion,
                                        snapshot
                                );
                            }

                            @Override
                            public void onError(
                                    @NonNull String message
                            ) {
                                if (!canApplyLoadResult(
                                        requestVersion,
                                        snapshot
                                )) {
                                    return;
                                }

                                isLoading = false;

                                currentBooking = null;
                                loadedSession = null;

                                showError(message);
                            }
                        }
                );
    }

    private void bindBookingDetail(
            @NonNull BookingResponse booking
    ) {
        txtBarberDetailBookingCode.setText(
                safeText(booking.getId())
        );

        txtBarberDetailCustomerId.setText(
                safeText(booking.getCustomerId())
        );

        txtBarberDetailServiceName.setText(
                safeText(booking.getServiceId())
        );

        txtBarberDetailBarberName.setText(
                safeText(booking.getBarberId())
        );

        txtBarberDetailBranchName.setText(
                safeText(booking.getBranchId())
        );

        bindStatus(booking.getStatus());

        bindBookingTime(booking);

        bindActualServiceTime(booking);

        bindPricing(booking);

        bindNote(booking.getNote());

        bindCancellationInformation(booking);
    }

    private void loadReferenceData(
            @NonNull BookingResponse booking,
            long requestVersion,
            @NonNull SessionManager.SessionSnapshot snapshot
    ) {
        loadServiceInformation(
                booking.getServiceId(),
                requestVersion,
                snapshot
        );

        loadBranchInformation(
                booking.getBranchId(),
                requestVersion,
                snapshot
        );

        loadBarberInformation(
                booking.getBarberId(),
                requestVersion,
                snapshot
        );
    }

    private void loadServiceInformation(
            @NonNull String serviceId,
            long requestVersion,
            @NonNull SessionManager.SessionSnapshot snapshot
    ) {
        ServiceRepository.getPublicServiceById(
                serviceId,
                new ServiceRepository.PublicServiceCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull ServiceResponse service
                    ) {
                        if (!canApplyLoadResult(
                                requestVersion,
                                snapshot
                        )) {
                            return;
                        }

                        if (serviceId.equalsIgnoreCase(
                                service.getId()
                        ) && !isBlank(service.getName())) {

                            txtBarberDetailServiceName.setText(
                                    service.getName().trim()
                            );
                        }
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canApplyLoadResult(
                                requestVersion,
                                snapshot
                        )) {
                            return;
                        }

                        txtBarberDetailServiceName.setText(
                                safeText(serviceId)
                        );
                    }
                }
        );
    }

    private void loadBranchInformation(
            @NonNull String branchId,
            long requestVersion,
            @NonNull SessionManager.SessionSnapshot snapshot
    ) {
        BranchRepository.getPublicBranchById(
                branchId,
                new BranchRepository.PublicBranchCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull BranchResponse branch
                    ) {
                        if (!canApplyLoadResult(
                                requestVersion,
                                snapshot
                        )) {
                            return;
                        }

                        if (branchId.equalsIgnoreCase(
                                branch.getId()
                        ) && !isBlank(branch.getName())) {

                            txtBarberDetailBranchName.setText(
                                    branch.getName().trim()
                            );
                        }
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canApplyLoadResult(
                                requestVersion,
                                snapshot
                        )) {
                            return;
                        }

                        txtBarberDetailBranchName.setText(
                                safeText(branchId)
                        );
                    }
                }
        );
    }

    private void loadBarberInformation(
            @NonNull String barberId,
            long requestVersion,
            @NonNull SessionManager.SessionSnapshot snapshot
    ) {
        BarberRepository.getPublicBarberById(
                barberId,
                new BarberRepository.PublicBarberCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull BarberResponse barber
                    ) {
                        if (!canApplyLoadResult(
                                requestVersion,
                                snapshot
                        )) {
                            return;
                        }

                        if (barberId.equalsIgnoreCase(
                                barber.getId()
                        ) && !isBlank(barber.getName())) {

                            txtBarberDetailBarberName.setText(
                                    barber.getName().trim()
                            );
                        }
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canApplyLoadResult(
                                requestVersion,
                                snapshot
                        )) {
                            return;
                        }

                        txtBarberDetailBarberName.setText(
                                safeText(barberId)
                        );
                    }
                }
        );
    }

    private void bindStatus(
            @Nullable String status
    ) {
        String normalizedStatus = isBlank(status)
                ? ""
                : status.trim().toUpperCase(Locale.ROOT);

        int statusColorRes;
        String statusText;

        switch (normalizedStatus) {

            case BookingResponse.STATUS_PENDING:

                statusColorRes = R.color.status_pending;
                statusText = "Chờ xác nhận";
                break;

            case BookingResponse.STATUS_CONFIRMED:

                statusColorRes = R.color.status_confirmed;
                statusText = "Đã xác nhận";
                break;

            case BookingResponse.STATUS_IN_PROGRESS:

                statusColorRes = R.color.status_in_progress;
                statusText = "Đang thực hiện";
                break;

            case BookingResponse.STATUS_COMPLETED:

                statusColorRes = R.color.status_completed;
                statusText = "Đã hoàn thành";
                break;

            case BookingResponse.STATUS_CANCELLED:

                statusColorRes = R.color.status_cancelled;
                statusText = "Đã hủy";
                break;

            default:

                statusColorRes = R.color.text_secondary;
                statusText = "Không xác định";
                break;
        }

        chipBarberDetailStatus.setText(statusText);

        chipBarberDetailStatus.setTextColor(
                ContextCompat.getColor(
                        this,
                        statusColorRes
                )
        );

        chipBarberDetailStatus.setChipBackgroundColor(
                ColorStateList.valueOf(
                        ContextCompat.getColor(
                                this,
                                R.color.surface
                        )
                )
        );

        chipBarberDetailStatus.setCheckable(false);
        chipBarberDetailStatus.setClickable(false);
    }

    private void bindBookingTime(
            @NonNull BookingResponse booking
    ) {
        Date startAt = parseIsoDate(
                booking.getStartAt()
        );

        Date endAt = parseIsoDate(
                booking.getEndAt()
        );

        txtBarberDetailBookingDate.setText(
                formatDate(
                        startAt,
                        "EEEE, dd/MM/yyyy"
                )
        );

        if (startAt == null) {

            txtBarberDetailBookingTime.setText(
                    TEXT_NOT_AVAILABLE
            );

        } else if (endAt == null
                || !endAt.after(startAt)) {

            txtBarberDetailBookingTime.setText(
                    formatDate(
                            startAt,
                            "HH:mm"
                    )
            );

        } else {

            String startDate = formatDate(
                    startAt,
                    "dd/MM/yyyy"
            );

            String endDate = formatDate(
                    endAt,
                    "dd/MM/yyyy"
            );

            String startTime = formatDate(
                    startAt,
                    "HH:mm"
            );

            String endTime = formatDate(
                    endAt,
                    "HH:mm"
            );

            if (startDate.equals(endDate)) {

                txtBarberDetailBookingTime.setText(
                        startTime + " – " + endTime
                );

            } else {

                txtBarberDetailBookingTime.setText(
                        startTime
                                + " – "
                                + endTime
                                + " ("
                                + endDate
                                + ")"
                );
            }
        }

        txtBarberDetailDuration.setText(
                formatDuration(
                        startAt,
                        endAt
                )
        );
    }

    private void bindActualServiceTime(
            @NonNull BookingResponse booking
    ) {
        Date confirmedAt = parseIsoDate(
                booking.getConfirmedAt()
        );

        Date startedAt = parseIsoDate(
                booking.getStartedAt()
        );

        Date completedAt = parseIsoDate(
                booking.getCompletedAt()
        );

        txtBarberDetailConfirmedAt.setText(
                formatDate(
                        confirmedAt,
                        "HH:mm • dd/MM/yyyy"
                )
        );

        txtBarberDetailStartedAt.setText(
                formatDate(
                        startedAt,
                        "HH:mm • dd/MM/yyyy"
                )
        );

        txtBarberDetailCompletedAt.setText(
                formatDate(
                        completedAt,
                        "HH:mm • dd/MM/yyyy"
                )
        );

        txtBarberDetailActualDuration.setText(
                formatDuration(
                        startedAt,
                        completedAt
                )
        );
    }

    private void bindPricing(
            @NonNull BookingResponse booking
    ) {
        long originalPrice =
                booking.getOriginalPrice();

        long discountAmount =
                booking.getDiscountAmount();

        long finalPrice =
                booking.getFinalPrice();

        int discountPercent =
                booking.getDiscountPercent();

        boolean validPricing =
                originalPrice >= 0
                        && discountAmount >= 0
                        && discountAmount <= originalPrice
                        && finalPrice >= 0
                        && finalPrice == originalPrice
                        - discountAmount
                        && discountPercent >= 0
                        && discountPercent <= 100;

        txtBarberDetailOriginalPrice.setText(
                validPricing
                        ? formatCurrency(originalPrice)
                        : TEXT_NOT_AVAILABLE
        );

        txtBarberDetailTotalPrice.setText(
                validPricing
                        ? formatCurrency(finalPrice)
                        : TEXT_NOT_AVAILABLE
        );

        boolean hasPromotion =
                booking.hasPromotion()
                        || !isBlank(booking.getPromotionName())
                        || discountAmount > 0
                        || discountPercent > 0;

        if (!hasPromotion) {

            layoutBarberDetailPromotion.setVisibility(
                    View.GONE
            );

            txtBarberDetailPromotionName.setText("");

            txtBarberDetailDiscountAmount.setText("");

            return;
        }

        layoutBarberDetailPromotion.setVisibility(
                View.VISIBLE
        );

        String promotionName = normalizeOptional(
                booking.getPromotionName()
        );

        if (promotionName == null) {

            promotionName = booking.hasPromotion()
                    ? "Mã khuyến mãi: "
                      + booking.getPromotionId()
                    : "Khuyến mãi áp dụng";
        }

        if (discountPercent > 0
                && discountPercent <= 100) {

            promotionName +=
                    " (" + discountPercent + "%)";
        }

        txtBarberDetailPromotionName.setText(
                promotionName
        );

        if (!validPricing) {

            txtBarberDetailDiscountAmount.setText(
                    TEXT_NOT_AVAILABLE
            );

        } else {

            txtBarberDetailDiscountAmount.setText(
                    discountAmount > 0
                            ? "−" + formatCurrency(discountAmount)
                            : formatCurrency(0)
            );
        }
    }

    private void bindNote(
            @Nullable String note
    ) {
        if (isBlank(note)) {

            cardBarberDetailNote.setVisibility(
                    View.GONE
            );

            txtBarberDetailNote.setText("");

            return;
        }

        txtBarberDetailNote.setText(
                note.trim()
        );

        cardBarberDetailNote.setVisibility(
                View.VISIBLE
        );
    }

    private void bindCancellationInformation(
            @NonNull BookingResponse booking
    ) {
        if (!booking.isCancelled()) {

            cardBarberDetailCancellation.setVisibility(
                    View.GONE
            );

            txtBarberDetailCancellationReason.setText("");
            txtBarberDetailCancelledByRole.setText("");
            txtBarberDetailCancelledAt.setText("");

            return;
        }

        cardBarberDetailCancellation.setVisibility(
                View.VISIBLE
        );

        txtBarberDetailCancellationReason.setText(
                isBlank(booking.getCancellationReason())
                        ? "Không có thông tin lý do hủy"
                        : booking.getCancellationReason().trim()
        );

        txtBarberDetailCancelledByRole.setText(
                formatRole(
                        booking.getCancelledByRole()
                )
        );

        txtBarberDetailCancelledAt.setText(
                formatDate(
                        parseIsoDate(
                                booking.getCancelledAt()
                        ),
                        "HH:mm • dd/MM/yyyy"
                )
        );
    }

    @NonNull
    private String formatRole(
            @Nullable String role
    ) {
        if (isBlank(role)) {
            return TEXT_NOT_AVAILABLE;
        }

        switch (role.trim().toUpperCase(Locale.ROOT)) {

            case SessionManager.ROLE_CUSTOMER:
                return "Khách hàng";

            case SessionManager.ROLE_ADMIN:
                return "Quản trị viên";

            case SessionManager.ROLE_BARBER:
                return "Barber";

            default:
                return role.trim();
        }
    }

    private void renderBookingActions() {

        mainHandler.removeCallbacks(
                actionRefreshRunnable
        );

        hideActionButtons();

        if (isUpdating) {

            cardBarberDetailActions.setVisibility(
                    View.VISIBLE
            );

            layoutBarberDetailUpdating.setVisibility(
                    View.VISIBLE
            );

            btnBarberDetailRefresh.setEnabled(false);

            return;
        }

        layoutBarberDetailUpdating.setVisibility(
                View.GONE
        );

        btnBarberDetailRefresh.setEnabled(
                !isLoading && isValidUuid(bookingId)
        );

        if (isLoading
                || currentBooking == null
                || !sessionManager.isCurrentSession(
                loadedSession
        )) {

            cardBarberDetailActions.setVisibility(
                    View.GONE
            );

            return;
        }

        if (currentBooking.isPending()) {

            setStatusMessage(
                    "Lịch hẹn đang chờ quản trị viên xác nhận. "
                            + "Bạn chưa thể bắt đầu phục vụ."
            );

            hideActionCard();

            return;
        }

        if (currentBooking.isConfirmed()) {

            Date startAt = parseIsoDate(
                    currentBooking.getStartAt()
            );

            if (startAt == null) {

                setStatusMessage(
                        "Thời gian hẹn không hợp lệ. "
                                + "Vui lòng làm mới dữ liệu."
                );

                hideActionCard();

                return;
            }

            cardBarberDetailActions.setVisibility(
                    View.VISIBLE
            );

            long remainingMillis =
                    startAt.getTime()
                            - System.currentTimeMillis();

            if (remainingMillis <= 0) {

                btnBarberDetailStartBooking.setVisibility(
                        View.VISIBLE
                );

                btnBarberDetailStartBooking.setEnabled(true);

                setStatusMessage(
                        "Đã đến thời gian hẹn. "
                                + "Bạn có thể bắt đầu phục vụ khách hàng."
                );

            } else {

                btnBarberDetailProposeReschedule.setVisibility(
                        View.VISIBLE
                );

                btnBarberDetailProposeReschedule.setEnabled(
                        true
                );

                setStatusMessage(
                        "Lịch hẹn đã được xác nhận nhưng chưa đến giờ phục vụ. "
                                + "Bạn có thể đề xuất đổi lịch nếu cần."
                );

                long delay = Math.min(
                        remainingMillis + 100L,
                        60000L
                );

                mainHandler.postDelayed(
                        actionRefreshRunnable,
                        delay
                );
            }

            return;
        }

        if (currentBooking.isInProgress()) {

            cardBarberDetailActions.setVisibility(
                    View.VISIBLE
            );

            btnBarberDetailCompleteBooking.setVisibility(
                    View.VISIBLE
            );

            btnBarberDetailCompleteBooking.setEnabled(
                    true
            );

            setStatusMessage(
                    "Dịch vụ đang được thực hiện. "
                            + "Hãy cập nhật trạng thái khi đã phục vụ xong."
            );

            return;
        }

        if (currentBooking.isCompleted()) {

            setStatusMessage(
                    "Lịch hẹn đã hoàn thành. "
                            + "Bạn có thể xem lại thông tin phục vụ."
            );

            hideActionCard();

            return;
        }

        if (currentBooking.isCancelled()) {

            setStatusMessage(
                    "Lịch hẹn đã bị hủy và không thể tiếp tục phục vụ."
            );

            hideActionCard();

            return;
        }

        setStatusMessage(
                "Không xác định được trạng thái lịch hẹn. "
                        + "Vui lòng tải lại dữ liệu."
        );

        hideActionCard();
    }

    private void setStatusMessage(
            @NonNull String message
    ) {
        if (!isBlank(mutationNotice)) {

            message += "\n\n" + mutationNotice;
        }

        txtBarberDetailStatusMessage.setText(
                message
        );
    }

    private void hideActionButtons() {

        btnBarberDetailStartBooking.setVisibility(
                View.GONE
        );

        btnBarberDetailCompleteBooking.setVisibility(
                View.GONE
        );

        btnBarberDetailProposeReschedule.setVisibility(
                View.GONE
        );

        btnBarberDetailStartBooking.setEnabled(false);
        btnBarberDetailCompleteBooking.setEnabled(false);
        btnBarberDetailProposeReschedule.setEnabled(false);
    }

    private void hideActionCard() {

        mainHandler.removeCallbacks(
                actionRefreshRunnable
        );

        hideActionButtons();

        layoutBarberDetailUpdating.setVisibility(
                View.GONE
        );

        cardBarberDetailActions.setVisibility(
                View.GONE
        );
    }

    private void handleStartBooking() {

        if (!canPerformBookingAction()) {
            return;
        }

        if (!canStartBooking(currentBooking)) {

            renderBookingActions();

            Toast.makeText(
                    this,
                    "Chưa đủ điều kiện bắt đầu phục vụ.",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        showConfirmationDialog(
                "Bắt đầu phục vụ",
                "Bạn xác nhận đã bắt đầu phục vụ khách hàng này?\n\n"
                        + "Trạng thái lịch hẹn sẽ được chuyển sang Đang thực hiện.",
                "Bắt đầu",
                () -> submitBookingStatus(
                        BookingResponse.STATUS_IN_PROGRESS
                )
        );
    }

    private void handleCompleteBooking() {

        if (!canPerformBookingAction()) {
            return;
        }

        if (!currentBooking.isInProgress()) {

            renderBookingActions();

            return;
        }

        showConfirmationDialog(
                "Hoàn thành dịch vụ",
                "Bạn xác nhận đã hoàn thành toàn bộ dịch vụ của lịch hẹn này?\n\n"
                        + "Sau khi cập nhật, lịch hẹn sẽ chuyển sang Đã hoàn thành.",
                "Hoàn thành",
                () -> submitBookingStatus(
                        BookingResponse.STATUS_COMPLETED
                )
        );
    }

    private void handleProposeReschedule() {

        if (!canPerformBookingAction()) {
            return;
        }

        if (!canProposeReschedule(currentBooking)) {

            renderBookingActions();

            Toast.makeText(
                    this,
                    "Lịch hẹn không còn đủ điều kiện đề xuất đổi lịch.",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        dismissActiveDialog();

        activeDialog = new MaterialAlertDialogBuilder(this)
                .setTitle("Đề xuất đổi lịch")
                .setMessage(
                        "Lịch hẹn hiện đủ điều kiện cơ bản để đề xuất đổi lịch.\n\n"
                                + "Chức năng chọn khung giờ mới và gửi đề xuất "
                                + "chưa được kết nối trong phiên bản hiện tại.\n\n"
                                + "Lịch hẹn vẫn giữ nguyên thời gian đã xác nhận."
                )
                .setPositiveButton(
                        "Đã hiểu",
                        null
                )
                .create();

        activeDialog.show();
    }

    private void showConfirmationDialog(
            @NonNull String title,
            @NonNull String message,
            @NonNull String positiveText,
            @NonNull Runnable confirmedAction
    ) {
        if (!isScreenActive
                || isLoading
                || isUpdating) {
            return;
        }

        dismissActiveDialog();

        activeDialog = new MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setMessage(message)
                .setNegativeButton(
                        "Quay lại",
                        null
                )
                .setPositiveButton(
                        positiveText,
                        (dialog, which) ->
                                confirmedAction.run()
                )
                .create();

        activeDialog.show();
    }

    private void dismissActiveDialog() {

        if (activeDialog != null) {

            if (activeDialog.isShowing()) {
                activeDialog.dismiss();
            }

            activeDialog = null;
        }
    }

    private boolean canPerformBookingAction() {

        if (!isScreenActive
                || isFinishing()
                || isDestroyed()
                || isLoading
                || isUpdating
                || currentBooking == null
                || !ensureBarberSession()) {
            return false;
        }

        if (!sessionManager.isCurrentSession(
                loadedSession
        )) {

            loadBookingDetail();

            return false;
        }

        return true;
    }

    private boolean canStartBooking(
            @Nullable BookingResponse booking
    ) {
        if (booking == null
                || !booking.isConfirmed()) {
            return false;
        }

        Date startAt = parseIsoDate(
                booking.getStartAt()
        );

        return startAt != null
                && System.currentTimeMillis()
                >= startAt.getTime();
    }

    private boolean canProposeReschedule(
            @Nullable BookingResponse booking
    ) {
        if (booking == null
                || !booking.isConfirmed()) {
            return false;
        }

        Date startAt = parseIsoDate(
                booking.getStartAt()
        );

        return startAt != null
                && System.currentTimeMillis()
                < startAt.getTime();
    }

    private void submitBookingStatus(
            @NonNull String targetStatus
    ) {
        if (!canPerformBookingAction()) {
            return;
        }

        if (BookingResponse.STATUS_IN_PROGRESS.equals(
                targetStatus
        )) {

            if (!canStartBooking(currentBooking)) {

                renderBookingActions();

                return;
            }

        } else if (BookingResponse.STATUS_COMPLETED.equals(
                targetStatus
        )) {

            if (!currentBooking.isInProgress()) {

                renderBookingActions();

                return;
            }

        } else {

            return;
        }

        final SessionManager.SessionSnapshot snapshot =
                sessionManager.getSessionSnapshot();

        final String requestBookingId =
                currentBooking.getId();

        mutationNotice = null;

        isUpdating = true;

        loadRequestVersion++;

        renderBookingActions();

        BarberBookingRemoteRepository.BookingCallback callback =
                new BarberBookingRemoteRepository.BookingCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull BookingResponse booking
                    ) {
                        if (isFinishing()
                                || isDestroyed()) {
                            return;
                        }

                        isUpdating = false;

                        if (!isValidMutationSession(
                                snapshot
                        )) {

                            if (isScreenActive) {
                                openLogin();
                            }

                            return;
                        }

                        currentBooking = null;
                        loadedSession = null;

                        mutationNotice =
                                booking.isCompleted()
                                        ? "Hoàn thành dịch vụ thành công."
                                        : "Bắt đầu phục vụ thành công.";

                        setResult(RESULT_OK);

                        if (isScreenActive) {

                            Toast.makeText(
                                    BarberBookingDetailActivity.this,
                                    mutationNotice,
                                    Toast.LENGTH_SHORT
                            ).show();

                            loadBookingDetail();
                        }
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (isFinishing()
                                || isDestroyed()) {
                            return;
                        }

                        isUpdating = false;

                        if (!isValidMutationSession(
                                snapshot
                        )) {

                            if (isScreenActive) {
                                openLogin();
                            }

                            return;
                        }

                        currentBooking = null;
                        loadedSession = null;

                        mutationNotice = isBlank(message)
                                ? "Chưa thể xác nhận kết quả cập nhật lịch hẹn."
                                : message.trim();

                        if (isScreenActive) {

                            Toast.makeText(
                                    BarberBookingDetailActivity.this,
                                    mutationNotice,
                                    Toast.LENGTH_LONG
                            ).show();

                            loadBookingDetail();
                        }
                    }
                };

        if (BookingResponse.STATUS_IN_PROGRESS.equals(
                targetStatus
        )) {

            BarberBookingRemoteRepository.startBooking(
                    this,
                    requestBookingId,
                    callback
            );

        } else {

            BarberBookingRemoteRepository.completeBooking(
                    this,
                    requestBookingId,
                    callback
            );
        }
    }

    private boolean isValidMutationSession(
            @NonNull SessionManager.SessionSnapshot snapshot
    ) {
        return isValidBarberSnapshot(
                sessionManager.getSessionSnapshot()
        )
                && sessionManager.isCurrentSession(
                screenSession
        )
                && sessionManager.isCurrentSession(
                snapshot
        );
    }

    private void showLoading() {

        isLoading = true;

        mainHandler.removeCallbacks(
                actionRefreshRunnable
        );

        btnBarberDetailRefresh.setEnabled(false);
        btnBarberDetailRetry.setEnabled(false);

        scrollBarberBookingDetail.setVisibility(
                View.GONE
        );

        layoutBarberDetailError.setVisibility(
                View.GONE
        );

        layoutBarberDetailLoading.setVisibility(
                View.VISIBLE
        );

        hideActionCard();
    }

    private void showContent() {

        isLoading = false;

        layoutBarberDetailLoading.setVisibility(
                View.GONE
        );

        layoutBarberDetailError.setVisibility(
                View.GONE
        );

        scrollBarberBookingDetail.setVisibility(
                View.VISIBLE
        );

        btnBarberDetailRefresh.setEnabled(
                !isUpdating
        );

        btnBarberDetailRetry.setEnabled(true);
    }

    private void showError(
            @Nullable String message
    ) {
        isLoading = false;

        currentBooking = null;
        loadedSession = null;

        mainHandler.removeCallbacks(
                actionRefreshRunnable
        );

        hideActionCard();

        scrollBarberBookingDetail.setVisibility(
                View.GONE
        );

        layoutBarberDetailLoading.setVisibility(
                View.GONE
        );

        String errorMessage = isBlank(message)
                ? "Không thể tải thông tin lịch hẹn. "
                  + "Vui lòng thử lại."
                : message.trim();

        if (!isBlank(mutationNotice)) {

            errorMessage += "\n\n" + mutationNotice;
        }

        txtBarberDetailError.setText(
                errorMessage
        );

        layoutBarberDetailError.setVisibility(
                View.VISIBLE
        );

        boolean canRetry =
                !isUpdating
                        && isValidUuid(bookingId);

        btnBarberDetailRefresh.setEnabled(canRetry);
        btnBarberDetailRetry.setEnabled(canRetry);
    }

    private boolean canApplyLoadResult(
            long requestVersion,
            @NonNull SessionManager.SessionSnapshot snapshot
    ) {
        if (!isScreenActive
                || isFinishing()
                || isDestroyed()
                || isRedirectingToLogin
                || requestVersion != loadRequestVersion) {
            return false;
        }

        if (!ensureBarberSession()) {
            return false;
        }

        return sessionManager.isCurrentSession(
                snapshot
        );
    }

    private boolean isValidBarberSnapshot(
            @Nullable SessionManager.SessionSnapshot snapshot
    ) {
        return snapshot != null
                && snapshot.isAuthenticated()
                && SessionManager.ROLE_BARBER.equals(
                snapshot.getUserRole()
        )
                && !isBlank(
                snapshot.getUserId()
        );
    }

    private boolean ensureBarberSession() {

        if (sessionManager != null
                && isValidBarberSnapshot(
                sessionManager.getSessionSnapshot()
        )
                && sessionManager.isCurrentSession(
                screenSession
        )) {

            return true;
        }

        openLogin();

        return false;
    }

    private void openLogin() {

        if (isRedirectingToLogin) {
            return;
        }

        isRedirectingToLogin = true;

        isScreenActive = false;
        isLoading = false;

        loadRequestVersion++;

        currentBooking = null;
        loadedSession = null;

        mainHandler.removeCallbacksAndMessages(null);

        dismissActiveDialog();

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

    @Nullable
    private Date parseIsoDate(
            @Nullable String value
    ) {
        if (isBlank(value)) {
            return null;
        }

        String normalizedValue = value.trim();

        String[] patterns = {
                "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
                "yyyy-MM-dd'T'HH:mm:ssXXX"
        };

        for (String pattern : patterns) {

            SimpleDateFormat formatter =
                    new SimpleDateFormat(
                            pattern,
                            Locale.US
                    );

            formatter.setTimeZone(
                    TimeZone.getTimeZone("UTC")
            );

            formatter.setLenient(false);

            ParsePosition position =
                    new ParsePosition(0);

            Date parsedDate = formatter.parse(
                    normalizedValue,
                    position
            );

            if (parsedDate != null
                    && position.getIndex()
                    == normalizedValue.length()) {

                return parsedDate;
            }
        }

        return null;
    }

    @NonNull
    private String formatDate(
            @Nullable Date date,
            @NonNull String pattern
    ) {
        if (date == null) {
            return TEXT_NOT_AVAILABLE;
        }

        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        pattern,
                        VIETNAM_LOCALE
                );

        formatter.setTimeZone(
                VIETNAM_TIME_ZONE
        );

        return formatter.format(date);
    }

    @NonNull
    private String formatDuration(
            @Nullable Date start,
            @Nullable Date end
    ) {
        if (start == null
                || end == null
                || end.before(start)) {

            return TEXT_NOT_AVAILABLE;
        }

        long durationMillis =
                end.getTime() - start.getTime();

        if (durationMillis == 0) {
            return "0 phút";
        }

        long totalMinutes =
                durationMillis / 60000L;

        if (totalMinutes == 0) {
            return "Dưới 1 phút";
        }

        long hours = totalMinutes / 60L;

        long minutes = totalMinutes % 60L;

        if (hours == 0) {
            return minutes + " phút";
        }

        if (minutes == 0) {
            return hours + " giờ";
        }

        return hours
                + " giờ "
                + minutes
                + " phút";
    }

    @NonNull
    private String formatCurrency(
            long amount
    ) {
        if (amount < 0) {
            return TEXT_NOT_AVAILABLE;
        }

        return NumberFormat.getIntegerInstance(
                VIETNAM_LOCALE
        ).format(amount) + " ₫";
    }

    private boolean isValidUuid(
            @Nullable String value
    ) {
        return value != null
                && UUID_PATTERN.matcher(
                value.trim()
        ).matches();
    }

    @NonNull
    private String safeText(
            @Nullable String value
    ) {
        return isBlank(value)
                ? TEXT_NOT_AVAILABLE
                : value.trim();
    }

    @Nullable
    private String normalizeOptional(
            @Nullable String value
    ) {
        return isBlank(value)
                ? null
                : value.trim();
    }

    private boolean isBlank(
            @Nullable String value
    ) {
        return value == null
                || value.trim().isEmpty();
    }
}