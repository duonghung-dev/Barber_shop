package com.example.barber_shop.ui.barber.review;

import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.widget.RatingBar;
import android.widget.TextView;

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
import com.example.barber_shop.data.remote.dto.response.BookingResponse;
import com.example.barber_shop.data.remote.dto.response.ReviewResponse;
import com.example.barber_shop.data.remote.dto.response.ServiceResponse;
import com.example.barber_shop.data.repository.BarberBookingRemoteRepository;
import com.example.barber_shop.data.repository.BarberReviewRemoteRepository;
import com.example.barber_shop.data.repository.ServiceRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.example.barber_shop.ui.barber.booking.BarberBookingDetailActivity;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

public class BarberReviewDetailActivity extends AppCompatActivity {

    public static final String EXTRA_REVIEW_ID =
            "extra_review_id";

    private static final String NOT_AVAILABLE = "—";

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private static final String VIETNAM_TIME_ZONE =
            "Asia/Ho_Chi_Minh";

    private SessionManager sessionManager;
    private SessionManager.SessionSnapshot screenSession;

    private NestedScrollView scrollReviewDetail;
    private RatingBar ratingBarReview;

    private String reviewId;
    private ReviewResponse currentReview;

    private long loadRequestVersion;
    private long serviceRequestVersion;
    private long bookingRequestVersion;

    private boolean isScreenActive;
    private boolean isLoading;
    private boolean isLoadingService;
    private boolean isCheckingBooking;
    private boolean isOpeningBooking;
    private boolean isRedirectingToLogin;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);
        screenSession = sessionManager.getSessionSnapshot();

        if (!hasValidBarberSession()) {
            openLogin();
            return;
        }

        readIntentData();

        EdgeToEdge.enable(this);

        setContentView(R.layout.activity_barber_review_detail);

        setupWindowInsets();
        initViews();
        setupListeners();
        updateActionButtons();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (!ensureBarberSession()) {
            return;
        }

        isScreenActive = true;
        isOpeningBooking = false;

        loadReviewDetail();
    }

    @Override
    protected void onPause() {
        isScreenActive = false;

        invalidateRequests();

        super.onPause();
    }

    @Override
    protected void onDestroy() {
        isScreenActive = false;

        invalidateRequests();

        currentReview = null;

        super.onDestroy();
    }

    private void readIntentData() {
        Intent intent = getIntent();

        reviewId = intent == null
                ? null
                : normalizeId(
                intent.getStringExtra(EXTRA_REVIEW_ID)
        );
    }

    private void setupWindowInsets() {
        View root = findViewById(R.id.barberReviewDetailRoot);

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
        scrollReviewDetail =
                findViewById(R.id.scrollBarberReviewDetail);

        ratingBarReview =
                findViewById(R.id.ratingBarBarberReviewDetailBarber);

        ratingBarReview.setIsIndicator(true);
        ratingBarReview.setSaveEnabled(false);
    }

    private void setupListeners() {
        findViewById(R.id.btnBarberReviewDetailBack)
                .setOnClickListener(view -> finish());

        findViewById(R.id.btnBarberReviewDetailRefresh)
                .setOnClickListener(view -> loadReviewDetail());

        findViewById(R.id.btnBarberReviewDetailRetry)
                .setOnClickListener(view -> loadReviewDetail());

        findViewById(R.id.btnBarberReviewDetailViewBooking)
                .setOnClickListener(view -> openRelatedBooking());
    }

    private void loadReviewDetail() {
        if (!isScreenActive
                || isLoading
                || isCheckingBooking
                || isOpeningBooking
                || !ensureBarberSession()) {
            return;
        }

        if (!ReviewResponse.isValidUuid(reviewId)) {
            showError(
                    "Mã đánh giá không hợp lệ. "
                            + "Vui lòng quay lại danh sách đánh giá."
            );
            return;
        }

        invalidateRequests();

        long requestVersion = loadRequestVersion;
        String requestedReviewId = reviewId;

        currentReview = null;
        isLoading = true;

        showLoading();

        BarberReviewRemoteRepository.getMyReviewById(
                this,
                requestedReviewId,
                new BarberReviewRemoteRepository
                        .ResultCallback<ReviewResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull ReviewResponse review
                    ) {
                        runOnUiThread(() -> {
                            if (!canApplyLoadResult(
                                    requestVersion,
                                    requestedReviewId
                            )) {
                                return;
                            }

                            if (!review.isValid()
                                    || !review.matchesId(
                                    requestedReviewId
                            )) {
                                showError(
                                        "Dữ liệu đánh giá trả về "
                                                + "không hợp lệ."
                                );
                                return;
                            }

                            currentReview = review;
                            isLoading = false;

                            bindReviewDetail(review);
                            showContent();
                            loadServiceInformation(review);
                        });
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        runOnUiThread(() -> {
                            if (!canApplyLoadResult(
                                    requestVersion,
                                    requestedReviewId
                            )) {
                                return;
                            }

                            showError(
                                    safeMessage(
                                            message,
                                            "Không thể tải chi tiết "
                                                    + "đánh giá. Vui lòng thử lại."
                                    )
                            );
                        });
                    }
                }
        );
    }

    private void bindReviewDetail(
            @NonNull ReviewResponse review
    ) {
        bindCustomerInformation(review);
        bindRatingInformation(review);
        bindCommentInformation(review);
        bindModerationInformation(review);
        bindRelatedBookingInformation(review);
    }

    private void bindCustomerInformation(
            @NonNull ReviewResponse review
    ) {
        setText(
                R.id.txtBarberReviewDetailAvatar,
                "KH"
        );

        setText(
                R.id.txtBarberReviewDetailCustomerName,
                "Khách hàng"
        );

        setText(
                R.id.txtBarberReviewDetailReviewId,
                review.getId()
        );

        setText(
                R.id.txtBarberReviewDetailCustomerId,
                review.getCustomerId()
        );

        setText(
                R.id.txtBarberReviewDetailCreatedAt,
                formatDateTime(review.getCreatedAtTimestamp())
        );

        setText(
                R.id.txtBarberReviewDetailUpdatedAt,
                formatDateTime(review.getUpdatedAtTimestamp())
        );
    }

    private void bindRatingInformation(
            @NonNull ReviewResponse review
    ) {
        ratingBarReview.setRating(review.getRating());

        setText(
                R.id.txtBarberReviewDetailBarberRating,
                review.getRatingDisplayText()
        );

        setText(
                R.id.txtBarberReviewDetailRatingLabel,
                review.getRatingDisplayName()
        );
    }

    private void bindCommentInformation(
            @NonNull ReviewResponse review
    ) {
        TextView commentView =
                findViewById(R.id.txtBarberReviewDetailComment);

        commentView.setText(review.getCommentDisplayText());

        commentView.setTextColor(
                color(
                        review.hasComment()
                                ? R.color.text_primary
                                : R.color.text_secondary
                )
        );

        commentView.setTypeface(
                commentView.getTypeface(),
                review.hasComment()
                        ? Typeface.NORMAL
                        : Typeface.ITALIC
        );
    }

    private void bindModerationInformation(
            @NonNull ReviewResponse review
    ) {
        TextView statusView =
                findViewById(R.id.txtBarberReviewDetailStatus);

        statusView.setText(review.getStatusDisplayName());

        if (review.isVisible()) {
            statusView.setTextColor(color(R.color.success));

            setText(
                    R.id.txtBarberReviewDetailStatusHint,
                    "Đánh giá đang được hiển thị công khai "
                            + "và được tính vào điểm đánh giá "
                            + "trung bình của Barber."
            );

        } else if (review.isHidden()) {
            statusView.setTextColor(color(R.color.primary_dark));

            setText(
                    R.id.txtBarberReviewDetailStatusHint,
                    "Đánh giá đã bị ẩn, không được hiển thị "
                            + "công khai và không được tính "
                            + "vào điểm đánh giá trung bình."
            );

        } else {
            statusView.setTextColor(color(R.color.text_secondary));

            setText(
                    R.id.txtBarberReviewDetailStatusHint,
                    "Không xác định được trạng thái đánh giá."
            );
        }

        boolean hasReason = review.hasModerationReason();

        setVisible(
                R.id.layoutBarberReviewDetailModerationReason,
                hasReason
        );

        setText(
                R.id.txtBarberReviewDetailModerationReason,
                hasReason ? review.getModerationReason() : ""
        );

        boolean hasModeratedAt = review.hasModeratedAt();

        setVisible(
                R.id.layoutBarberReviewDetailModeratedAt,
                hasModeratedAt
        );

        setText(
                R.id.txtBarberReviewDetailModeratedAt,
                hasModeratedAt
                        ? formatDateTime(
                        review.getModeratedAtTimestamp()
                )
                        : ""
        );

        boolean hasModeratedBy = review.hasModeratedByUserId();

        setVisible(
                R.id.layoutBarberReviewDetailModeratedBy,
                hasModeratedBy
        );

        setText(
                R.id.txtBarberReviewDetailModeratedBy,
                hasModeratedBy
                        ? review.getModeratedByUserId()
                        : ""
        );
    }

    private void bindRelatedBookingInformation(
            @NonNull ReviewResponse review
    ) {
        setVisible(
                R.id.layoutBarberReviewDetailBooking,
                true
        );

        setText(
                R.id.txtBarberReviewDetailServiceId,
                review.getServiceId()
        );

        setText(
                R.id.txtBarberReviewDetailServiceName,
                NOT_AVAILABLE
        );

        setText(
                R.id.txtBarberReviewDetailBookingCode,
                review.getBookingId()
        );

        setServiceMessage(null);
        setBookingMessage(null, false);

        setVisible(
                R.id.progressBarBarberReviewDetailBooking,
                false
        );
    }

    private void loadServiceInformation(
            @NonNull ReviewResponse review
    ) {
        if (!isScreenActive
                || currentReview != review
                || !ensureBarberSession()) {
            return;
        }

        String requestedServiceId = review.getServiceId();

        if (!ReviewResponse.isValidUuid(requestedServiceId)) {
            showServiceUnavailable();
            return;
        }

        long currentLoadVersion = loadRequestVersion;
        long currentServiceVersion = ++serviceRequestVersion;

        isLoadingService = true;

        setText(
                R.id.txtBarberReviewDetailServiceName,
                NOT_AVAILABLE
        );

        setServiceMessage("Đang tải thông tin dịch vụ...");

        ServiceRepository.getPublicServiceById(
                requestedServiceId,
                new ServiceRepository.PublicServiceCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull ServiceResponse service
                    ) {
                        runOnUiThread(() -> {
                            if (!canApplyServiceResult(
                                    currentLoadVersion,
                                    currentServiceVersion,
                                    review
                            )) {
                                return;
                            }

                            isLoadingService = false;

                            if (!sameUuid(
                                    requestedServiceId,
                                    service.getId()
                            )
                                    || !service.isActive()
                                    || isBlank(service.getName())) {
                                showServiceUnavailable();
                                return;
                            }

                            setText(
                                    R.id.txtBarberReviewDetailServiceName,
                                    service.getName().trim()
                            );

                            setServiceMessage(null);
                        });
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        runOnUiThread(() -> {
                            if (!canApplyServiceResult(
                                    currentLoadVersion,
                                    currentServiceVersion,
                                    review
                            )) {
                                return;
                            }

                            showServiceUnavailable();
                        });
                    }
                }
        );
    }

    private void showServiceUnavailable() {
        isLoadingService = false;

        setText(
                R.id.txtBarberReviewDetailServiceName,
                "Không có thông tin"
        );

        setServiceMessage(
                "Không thể tải tên dịch vụ. "
                        + "Dịch vụ có thể đã ngừng hoạt động "
                        + "hoặc hiện không thể truy cập. "
                        + "Mã dịch vụ vẫn được giữ nguyên."
        );
    }

    private void setServiceMessage(
            @Nullable String message
    ) {
        setText(
                R.id.txtBarberReviewDetailServiceMessage,
                message == null ? "" : message
        );

        setVisible(
                R.id.txtBarberReviewDetailServiceMessage,
                !isBlank(message)
        );
    }

    private void openRelatedBooking() {
        if (!isScreenActive
                || isLoading
                || isCheckingBooking
                || isOpeningBooking
                || currentReview == null
                || !ensureBarberSession()) {
            return;
        }

        ReviewResponse requestedReview = currentReview;

        if (!requestedReview.isValid()
                || !requestedReview.matchesId(reviewId)) {
            setBookingMessage(
                    "Thông tin đánh giá không hợp lệ.",
                    true
            );
            return;
        }

        String requestedBookingId =
                requestedReview.getBookingId();

        if (!ReviewResponse.isValidUuid(requestedBookingId)) {
            setBookingMessage(
                    "Mã lịch hẹn không hợp lệ.",
                    true
            );
            return;
        }

        long currentLoadVersion = loadRequestVersion;
        long currentBookingVersion = ++bookingRequestVersion;

        isCheckingBooking = true;

        setVisible(
                R.id.progressBarBarberReviewDetailBooking,
                true
        );

        setBookingMessage(
                "Đang kiểm tra lịch hẹn liên quan...",
                false
        );

        updateActionButtons();

        BarberBookingRemoteRepository.getBarberBookingById(
                this,
                requestedBookingId,
                new BarberBookingRemoteRepository.BookingCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull BookingResponse booking
                    ) {
                        runOnUiThread(() -> {
                            if (!canApplyBookingResult(
                                    currentLoadVersion,
                                    currentBookingVersion,
                                    requestedReview
                            )) {
                                return;
                            }

                            isCheckingBooking = false;

                            setVisible(
                                    R.id.progressBarBarberReviewDetailBooking,
                                    false
                            );

                            String validationError =
                                    validateRelatedBooking(
                                            requestedReview,
                                            booking
                                    );

                            if (validationError != null) {
                                setBookingMessage(
                                        validationError,
                                        true
                                );

                                updateActionButtons();
                                return;
                            }

                            openBookingDetail(booking.getId());
                        });
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        runOnUiThread(() -> {
                            if (!canApplyBookingResult(
                                    currentLoadVersion,
                                    currentBookingVersion,
                                    requestedReview
                            )) {
                                return;
                            }

                            isCheckingBooking = false;

                            setVisible(
                                    R.id.progressBarBarberReviewDetailBooking,
                                    false
                            );

                            setBookingMessage(
                                    safeMessage(
                                            message,
                                            "Không thể kiểm tra lịch hẹn. "
                                                    + "Vui lòng thử lại."
                                    ),
                                    true
                            );

                            updateActionButtons();
                        });
                    }
                }
        );
    }

    @Nullable
    private String validateRelatedBooking(
            @NonNull ReviewResponse review,
            @NonNull BookingResponse booking
    ) {
        if (!sameUuid(
                review.getBookingId(),
                booking.getId()
        )) {
            return "Mã lịch hẹn không khớp với đánh giá.";
        }

        if (!sameUuid(
                review.getBarberId(),
                booking.getBarberId()
        )) {
            return "Thông tin Barber của lịch hẹn "
                    + "không khớp với đánh giá.";
        }

        if (!sameUuid(
                review.getCustomerId(),
                booking.getCustomerId()
        )) {
            return "Thông tin khách hàng của lịch hẹn "
                    + "không khớp với đánh giá.";
        }

        if (!sameUuid(
                review.getBranchId(),
                booking.getBranchId()
        )) {
            return "Thông tin chi nhánh của lịch hẹn "
                    + "không khớp với đánh giá.";
        }

        if (!sameUuid(
                review.getServiceId(),
                booking.getServiceId()
        )) {
            return "Thông tin dịch vụ của lịch hẹn "
                    + "không khớp với đánh giá.";
        }

        if (!booking.isCompleted()) {
            return "Lịch hẹn liên quan chưa ở trạng thái "
                    + "hoàn thành.";
        }

        return null;
    }

    private void openBookingDetail(
            @NonNull String bookingId
    ) {
        if (!isScreenActive
                || isOpeningBooking
                || currentReview == null
                || !sameUuid(
                currentReview.getBookingId(),
                bookingId
        )
                || !ensureBarberSession()) {
            updateActionButtons();
            return;
        }

        isOpeningBooking = true;

        setBookingMessage(null, false);

        updateActionButtons();

        Intent intent = new Intent(
                this,
                BarberBookingDetailActivity.class
        );

        intent.putExtra(
                BarberBookingDetailActivity.EXTRA_BOOKING_ID,
                bookingId
        );

        try {
            startActivity(intent);

        } catch (android.content.ActivityNotFoundException exception) {
            isOpeningBooking = false;

            setBookingMessage(
                    "Không thể mở màn hình chi tiết lịch hẹn.",
                    true
            );

            updateActionButtons();
        }
    }

    private void setBookingMessage(
            @Nullable String message,
            boolean isError
    ) {
        TextView messageView =
                findViewById(
                        R.id.txtBarberReviewDetailBookingMessage
                );

        messageView.setText(
                message == null ? "" : message
        );

        messageView.setTextColor(
                color(
                        isError
                                ? R.color.error
                                : R.color.text_secondary
                )
        );

        messageView.setVisibility(
                isBlank(message)
                        ? View.GONE
                        : View.VISIBLE
        );
    }

    private boolean canApplyLoadResult(
            long expectedVersion,
            @NonNull String expectedReviewId
    ) {
        return expectedVersion == loadRequestVersion
                && isLoading
                && canUpdateScreen()
                && sameUuid(reviewId, expectedReviewId)
                && ensureBarberSession();
    }

    private boolean canApplyServiceResult(
            long expectedLoadVersion,
            long expectedServiceVersion,
            @NonNull ReviewResponse expectedReview
    ) {
        return expectedLoadVersion == loadRequestVersion
                && expectedServiceVersion == serviceRequestVersion
                && isLoadingService
                && !isLoading
                && canUpdateScreen()
                && currentReview == expectedReview
                && expectedReview.matchesId(reviewId)
                && ensureBarberSession();
    }

    private boolean canApplyBookingResult(
            long expectedLoadVersion,
            long expectedBookingVersion,
            @NonNull ReviewResponse expectedReview
    ) {
        return expectedLoadVersion == loadRequestVersion
                && expectedBookingVersion == bookingRequestVersion
                && isCheckingBooking
                && !isLoading
                && canUpdateScreen()
                && currentReview == expectedReview
                && expectedReview.matchesId(reviewId)
                && ensureBarberSession();
    }

    private boolean canUpdateScreen() {
        return isScreenActive
                && !isFinishing()
                && !isDestroyed()
                && !isRedirectingToLogin;
    }

    private void invalidateRequests() {
        loadRequestVersion++;
        serviceRequestVersion++;
        bookingRequestVersion++;

        isLoading = false;
        isLoadingService = false;
        isCheckingBooking = false;
    }

    private void showLoading() {
        setVisible(
                R.id.scrollBarberReviewDetail,
                false
        );

        setVisible(
                R.id.layoutBarberReviewDetailLoading,
                true
        );

        setVisible(
                R.id.layoutBarberReviewDetailError,
                false
        );

        updateActionButtons();
    }

    private void showContent() {
        setVisible(
                R.id.layoutBarberReviewDetailLoading,
                false
        );

        setVisible(
                R.id.layoutBarberReviewDetailError,
                false
        );

        setVisible(
                R.id.scrollBarberReviewDetail,
                true
        );

        updateActionButtons();
    }

    private void showError(
            @NonNull String message
    ) {
        invalidateRequests();

        currentReview = null;

        setVisible(
                R.id.scrollBarberReviewDetail,
                false
        );

        setVisible(
                R.id.layoutBarberReviewDetailLoading,
                false
        );

        setVisible(
                R.id.layoutBarberReviewDetailError,
                true
        );

        setText(
                R.id.txtBarberReviewDetailError,
                message
        );

        updateActionButtons();
    }

    private void updateActionButtons() {
        boolean canRequest =
                canUpdateScreen()
                        && !isLoading
                        && !isCheckingBooking
                        && !isOpeningBooking
                        && ReviewResponse.isValidUuid(reviewId);

        setEnabled(
                R.id.btnBarberReviewDetailRefresh,
                canRequest
        );

        setEnabled(
                R.id.btnBarberReviewDetailRetry,
                canRequest
        );

        boolean canOpenBooking =
                canRequest
                        && currentReview != null
                        && currentReview.matchesId(reviewId)
                        && currentReview.hasValidBookingId();

        setEnabled(
                R.id.btnBarberReviewDetailViewBooking,
                canOpenBooking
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
                && sessionManager.isCurrentSession(screenSession);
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

        invalidateRequests();

        currentReview = null;

        if (scrollReviewDetail != null) {
            scrollReviewDetail.setVisibility(View.GONE);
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
    private String formatDateTime(
            @Nullable Long timestamp
    ) {
        if (timestamp == null) {
            return NOT_AVAILABLE;
        }

        SimpleDateFormat dateFormat = new SimpleDateFormat(
                "dd/MM/yyyy • HH:mm",
                VIETNAM_LOCALE
        );

        dateFormat.setTimeZone(
                TimeZone.getTimeZone(VIETNAM_TIME_ZONE)
        );

        return dateFormat.format(new Date(timestamp));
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

    @Nullable
    private String normalizeId(
            @Nullable String value
    ) {
        return value == null
                ? null
                : value.trim().toLowerCase(Locale.ROOT);
    }

    private boolean isBlank(
            @Nullable String value
    ) {
        return value == null || value.trim().isEmpty();
    }

    @NonNull
    private String safeMessage(
            @Nullable String message,
            @NonNull String fallback
    ) {
        return isBlank(message)
                ? fallback
                : message.trim();
    }

    private void setText(
            int viewId,
            @Nullable String value
    ) {
        TextView textView = findViewById(viewId);
        textView.setText(value);
    }

    private void setVisible(
            int viewId,
            boolean visible
    ) {
        findViewById(viewId).setVisibility(
                visible ? View.VISIBLE : View.GONE
        );
    }

    private void setEnabled(
            int viewId,
            boolean enabled
    ) {
        findViewById(viewId).setEnabled(enabled);
    }

    private int color(int colorResId) {
        return ContextCompat.getColor(this, colorResId);
    }
}