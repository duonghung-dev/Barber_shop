package com.example.barber_shop.ui.admin.booking;

import android.content.Intent;
import android.graphics.Paint;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.view.View;
import android.widget.LinearLayout;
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
import com.example.barber_shop.data.remote.api.UserApi;
import com.example.barber_shop.data.remote.client.RetrofitClient;
import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.BarberResponse;
import com.example.barber_shop.data.remote.dto.response.BookingResponse;
import com.example.barber_shop.data.remote.dto.response.BranchResponse;
import com.example.barber_shop.data.remote.dto.response.ServiceResponse;
import com.example.barber_shop.data.remote.dto.response.UserProfileResponse;
import com.example.barber_shop.data.repository.AdminBarberRemoteRepository;
import com.example.barber_shop.data.repository.AdminBookingRemoteRepository;
import com.example.barber_shop.data.repository.AdminBranchRemoteRepository;
import com.example.barber_shop.data.repository.AdminServiceRemoteRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class AdminBookingDetailActivity extends AppCompatActivity {

    public static final String EXTRA_BOOKING_CODE =
            "extra_admin_booking_code";

    private static final String STATE_BOOKING_CODE =
            "state_admin_booking_detail_code";

    private static final String STATE_SESSION =
            "state_admin_booking_detail_session";

    private static final String STATE_PENDING_ACTION =
            "state_admin_booking_detail_pending_action";

    private static final String ACTION_CONFIRM = "CONFIRM";

    private static final String ACTION_CANCEL = "CANCEL";

    private static final Pattern UUID_PATTERN =
            Pattern.compile(
                    "^[0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}$"
            );

    private SessionManager sessionManager;

    private SessionManager.SessionSnapshot screenSession;

    private MaterialToolbar toolbar;

    private MaterialButton btnConfirm;
    private MaterialButton btnCancel;
    private MaterialButton btnComplete;
    private MaterialButton btnRetry;
    private MaterialButton btnRefresh;
    private MaterialButton btnReload;

    private String bookingCode = "";

    private String pendingAction = "";

    private String actionMessage = "";

    private int requestVersion;

    private int remainingReferences;

    private boolean loading;

    private boolean loadingReferences;

    private boolean processingAction;

    private boolean viewsInitialized;

    private boolean hasResumedOnce;

    private boolean redirectingToLogin;

    private boolean requiresRefresh;

    @Nullable
    private BookingResponse currentBooking;

    @Nullable
    private Call<ApiResponse<UserProfileResponse>> customerCall;

    @Nullable
    private AlertDialog activeDialog;

    private final List<String> referenceErrors =
            new ArrayList<>();

    private enum ContentState {
        LOADING,
        CONTENT,
        ERROR
    }

    @Override
    protected void onCreate(
            @Nullable Bundle savedInstanceState
    ) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);

        screenSession =
                sessionManager.getSessionSnapshot();

        if (!ensureAdminSession()) {
            return;
        }

        readIntentData();

        restoreState(savedInstanceState);

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_admin_booking_detail
        );

        initViews();

        setupWindowInsets();

        setupListeners();

        setupBackHandler();

        viewsInitialized = true;

        loadBooking();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (!viewsInitialized
                || redirectingToLogin
                || !ensureAdminSession()) {

            return;
        }

        if (hasResumedOnce
                && !loading
                && !loadingReferences
                && !processingAction
                && !requiresRefresh
                && activeDialog == null) {

            loadBooking();
        }

        hasResumedOnce = true;
    }

    private void initViews() {

        toolbar = findViewById(
                R.id.toolbarAdminBookingDetail
        );

        btnConfirm = findViewById(
                R.id.btnAdminBookingDetailConfirm
        );

        btnCancel = findViewById(
                R.id.btnAdminBookingDetailCancel
        );

        btnComplete = findViewById(
                R.id.btnAdminBookingDetailComplete
        );

        btnRetry = findViewById(
                R.id.btnAdminBookingDetailRetry
        );

        btnRefresh = findViewById(
                R.id.btnAdminBookingDetailRefresh
        );

        btnReload = findViewById(
                R.id.btnAdminBookingDetailReload
        );

        btnComplete.setEnabled(false);

        btnComplete.setVisibility(View.GONE);

        btnComplete.setOnClickListener(null);
    }

    private void setupWindowInsets() {

        View root = findViewById(
                R.id.adminBookingDetailRoot
        );

        int left = root.getPaddingLeft();
        int top = root.getPaddingTop();
        int right = root.getPaddingRight();
        int bottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (view, windowInsets) -> {

                    Insets insets =
                            windowInsets.getInsets(
                                    WindowInsetsCompat.Type.systemBars()
                            );

                    view.setPadding(
                            left + insets.left,
                            top + insets.top,
                            right + insets.right,
                            bottom + insets.bottom
                    );

                    return windowInsets;
                }
        );

        ViewCompat.requestApplyInsets(root);
    }

    private void setupListeners() {

        toolbar.setNavigationOnClickListener(
                view -> attemptToLeave()
        );

        btnRetry.setOnClickListener(
                view -> loadBooking()
        );

        btnRefresh.setOnClickListener(
                view -> loadBooking()
        );

        btnReload.setOnClickListener(
                view -> loadBooking()
        );

        btnConfirm.setOnClickListener(
                view -> showConfirmDialog()
        );

        btnCancel.setOnClickListener(
                view -> showCancelDialog()
        );
    }

    private void setupBackHandler() {

        getOnBackPressedDispatcher().addCallback(
                this,
                new OnBackPressedCallback(true) {

                    @Override
                    public void handleOnBackPressed() {

                        attemptToLeave();
                    }
                }
        );
    }

    private void readIntentData() {

        Intent intent = getIntent();

        if (intent != null) {

            bookingCode = safeText(
                    intent.getStringExtra(
                            EXTRA_BOOKING_CODE
                    )
            );
        }
    }

    private void loadBooking() {

        if (loading
                || processingAction
                || activeDialog != null
                || !ensureAdminSession()) {

            return;
        }

        if (!isValidUuid(bookingCode)) {

            showError(
                    "Mã lịch hẹn không phải UUID hợp lệ. "
                            + "Vui lòng mở lại lịch hẹn "
                            + "từ danh sách sử dụng dữ liệu Backend."
            );

            btnRetry.setEnabled(false);

            return;
        }

        int version = ++requestVersion;

        cancelCustomerCall();

        loading = true;

        loadingReferences = false;

        remainingReferences = 0;

        currentBooking = null;

        referenceErrors.clear();

        setContentState(
                ContentState.LOADING
        );

        text(R.id.txtAdminBookingDetailLoadingMessage)
                .setText(
                        requiresRefresh
                                ? "Đang kiểm tra trạng thái lịch hẹn..."
                                : "Đang tải chi tiết lịch hẹn..."
                );

        updateActions();

        AdminBookingRemoteRepository.getBookingById(
                this,
                bookingCode,
                new AdminBookingRemoteRepository
                        .ResultCallback<BookingResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull BookingResponse booking
                    ) {
                        if (!canHandleResult(version)) {

                            return;
                        }

                        loading = false;

                        if (!isMatchingBooking(booking)) {

                            showError(
                                    "Thông tin lịch hẹn trả về "
                                            + "không khớp yêu cầu."
                            );

                            return;
                        }

                        if (requiresRefresh
                                || !pendingAction.isEmpty()) {

                            resolvePendingAction(booking);
                        }

                        displayBooking(
                                version,
                                booking
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canHandleResult(version)) {

                            return;
                        }

                        showError(message);
                    }
                }
        );
    }

    private boolean isMatchingBooking(
            @Nullable BookingResponse booking
    ) {
        return booking != null
                && AdminBookingRemoteRepository
                .isValidBooking(booking)
                && sameId(
                bookingCode,
                booking.getId()
        );
    }

    private void displayBooking(
            int version,
            @NonNull BookingResponse booking
    ) {
        if (!canHandleResult(version)) {

            return;
        }

        currentBooking = booking;

        referenceErrors.clear();

        bindBookingInformation(booking);

        bindReferencePlaceholders(booking);

        bindDateTime(booking);

        bindNote(booking);

        bindPricing(booking);

        bindTimeline(booking);

        bindCancellation(booking);

        setContentState(
                ContentState.CONTENT
        );

        loadReferences(
                version,
                booking
        );
    }

    private void bindBookingInformation(
            @NonNull BookingResponse booking
    ) {
        text(R.id.txtAdminBookingDetailCode)
                .setText(
                        booking.getId()
                );

        text(R.id.txtAdminBookingDetailStatus)
                .setText(
                        AdminBookingAdapter
                                .getStatusDisplayName(
                                        booking.getStatus()
                                )
                );

        int statusColor =
                AdminBookingAdapter.getStatusColor(
                        this,
                        booking.getStatus()
                );

        int surfaceColor =
                ContextCompat.getColor(
                        this,
                        R.color.surface
                );

        MaterialCardView cardStatus =
                findViewById(
                        R.id.cardAdminBookingDetailStatus
                );

        text(R.id.txtAdminBookingDetailStatus)
                .setTextColor(statusColor);

        cardStatus.setCardBackgroundColor(
                ColorUtils.blendARGB(
                        surfaceColor,
                        statusColor,
                        0.12f
                )
        );

        text(R.id.txtAdminBookingDetailStatusDescription)
                .setText(
                        getStatusDescription(booking)
                );

        visible(
                R.id.txtAdminBookingDetailStatusDescription,
                true
        );

        visible(
                R.id.btnAdminBookingDetailRefresh,
                true
        );
    }

    private void bindReferencePlaceholders(
            @NonNull BookingResponse booking
    ) {
        text(R.id.txtAdminBookingDetailCustomerId)
                .setText(
                        booking.getCustomerId()
                );

        text(R.id.txtAdminBookingDetailBranchId)
                .setText(
                        booking.getBranchId()
                );

        text(R.id.txtAdminBookingDetailBarberId)
                .setText(
                        booking.getBarberId()
                );

        text(R.id.txtAdminBookingDetailServiceId)
                .setText(
                        booking.getServiceId()
                );

        text(R.id.txtAdminBookingDetailCustomerName)
                .setText("Đang tải thông tin...");

        text(R.id.txtAdminBookingDetailBranchName)
                .setText("Đang tải thông tin...");

        text(R.id.txtAdminBookingDetailBarberName)
                .setText("Đang tải thông tin...");

        text(R.id.txtAdminBookingDetailServiceName)
                .setText("Đang tải thông tin...");

        text(R.id.txtAdminBookingDetailCustomerPhone)
                .setText("");

        visible(
                R.id.layoutAdminBookingDetailCustomerPhone,
                false
        );

        visible(
                R.id.cardAdminBookingDetailReferenceWarning,
                false
        );
    }

    private void bindDateTime(
            @NonNull BookingResponse booking
    ) {
        text(R.id.txtAdminBookingDetailDate)
                .setText(
                        AdminBookingAdapter.formatBookingDate(
                                booking.getStartAt()
                        )
                );

        text(R.id.txtAdminBookingDetailTime)
                .setText(
                        AdminBookingAdapter.formatBookingTimeRange(
                                booking.getStartAt(),
                                booking.getEndAt()
                        )
                );

        text(R.id.txtAdminBookingDetailDuration)
                .setText(
                        AdminBookingAdapter.formatDuration(
                                AdminBookingAdapter
                                        .getDurationMinutes(booking)
                        )
                );

        text(R.id.txtAdminBookingDetailCreatedAt)
                .setText(
                        formatDateTime(
                                booking.getCreatedAt()
                        )
                );
    }

    private void bindNote(
            @NonNull BookingResponse booking
    ) {
        String note =
                safeText(booking.getNote());

        text(R.id.txtAdminBookingDetailNote)
                .setText(note);

        visible(
                R.id.layoutAdminBookingDetailNote,
                !note.isEmpty()
        );
    }

    private void bindPricing(
            @NonNull BookingResponse booking
    ) {
        visible(
                R.id.layoutAdminBookingDetailPricing,
                true
        );

        visible(
                R.id.txtAdminBookingDetailPricingHint,
                true
        );

        TextView originalPrice =
                text(
                        R.id.txtAdminBookingDetailOriginalPrice
                );

        originalPrice.setText(
                AdminBookingAdapter.formatCurrency(
                        booking.getOriginalPrice()
                )
        );

        int flags =
                originalPrice.getPaintFlags();

        if (booking.getDiscountAmount() > 0) {

            originalPrice.setPaintFlags(
                    flags | Paint.STRIKE_THRU_TEXT_FLAG
            );

        } else {

            originalPrice.setPaintFlags(
                    flags & ~Paint.STRIKE_THRU_TEXT_FLAG
            );
        }

        text(R.id.txtAdminBookingDetailDiscountAmount)
                .setText(
                        AdminBookingAdapter.formatDiscountAmount(
                                booking.getDiscountAmount()
                        )
                );

        text(R.id.txtAdminBookingDetailTotalPrice)
                .setText(
                        AdminBookingAdapter.formatCurrency(
                                booking.getFinalPrice()
                        )
                );

        boolean hasPromotion =
                booking.hasPromotion()
                        || booking.getDiscountAmount() > 0;

        visible(
                R.id.cardAdminBookingDetailPromotion,
                hasPromotion
        );

        if (hasPromotion) {

            text(R.id.txtAdminBookingDetailPromotionName)
                    .setText(
                            AdminBookingAdapter.formatPromotionName(
                                    booking
                            )
                    );

            text(R.id.txtAdminBookingDetailPromotionType)
                    .setText(
                            AdminBookingAdapter.getPromotionTypeDisplayName(
                                    booking.getPromotionType()
                            )
                    );

            String promotionId =
                    safeText(
                            booking.getPromotionId()
                    );

            text(R.id.txtAdminBookingDetailPromotionId)
                    .setText(
                            "UUID: " + promotionId
                    );

            visible(
                    R.id.txtAdminBookingDetailPromotionId,
                    !promotionId.isEmpty()
            );

        } else {

            text(R.id.txtAdminBookingDetailPromotionName)
                    .setText("");

            text(R.id.txtAdminBookingDetailPromotionType)
                    .setText("");

            text(R.id.txtAdminBookingDetailPromotionId)
                    .setText("");
        }
    }

    private void bindTimeline(
            @NonNull BookingResponse booking
    ) {
        visible(
                R.id.cardAdminBookingDetailTimeline,
                true
        );

        text(R.id.txtAdminBookingDetailTimelineCreatedAt)
                .setText(
                        formatDateTime(
                                booking.getCreatedAt()
                        )
                );

        bindTimelineRow(
                R.id.layoutAdminBookingDetailConfirmedAt,
                R.id.txtAdminBookingDetailConfirmedAt,
                booking.getConfirmedAt()
        );

        bindTimelineRow(
                R.id.layoutAdminBookingDetailStartedAt,
                R.id.txtAdminBookingDetailStartedAt,
                booking.getStartedAt()
        );

        bindTimelineRow(
                R.id.layoutAdminBookingDetailCompletedAt,
                R.id.txtAdminBookingDetailCompletedAt,
                booking.getCompletedAt()
        );

        bindTimelineRow(
                R.id.layoutAdminBookingDetailTimelineCancelledAt,
                R.id.txtAdminBookingDetailTimelineCancelledAt,
                booking.getCancelledAt()
        );

        String updatedAt =
                safeText(
                        booking.getUpdatedAt()
                );

        text(R.id.txtAdminBookingDetailUpdatedAt)
                .setText(
                        "Cập nhật gần nhất: "
                                + formatDateTime(updatedAt)
                );

        visible(
                R.id.txtAdminBookingDetailUpdatedAt,
                !updatedAt.isEmpty()
        );
    }

    private void bindTimelineRow(
            int layoutId,
            int textId,
            @Nullable String timestamp
    ) {
        boolean hasTimestamp =
                !safeText(timestamp).isEmpty();

        text(textId).setText(
                hasTimestamp
                        ? formatDateTime(timestamp)
                        : ""
        );

        visible(
                layoutId,
                hasTimestamp
        );
    }

    private void bindCancellation(
            @NonNull BookingResponse booking
    ) {
        visible(
                R.id.cardAdminBookingDetailCancellation,
                booking.isCancelled()
        );

        if (!booking.isCancelled()) {

            text(R.id.txtAdminBookingDetailCancellationReason)
                    .setText("");

            text(R.id.txtAdminBookingDetailCancelledByRole)
                    .setText("");

            text(R.id.txtAdminBookingDetailCancelledByUserId)
                    .setText("");

            text(R.id.txtAdminBookingDetailCancelledAt)
                    .setText("");

            visible(
                    R.id.layoutAdminBookingDetailCancelledByUser,
                    false
            );

            return;
        }

        text(R.id.txtAdminBookingDetailCancellationReason)
                .setText(
                        display(
                                booking.getCancellationReason(),
                                "Không có thông tin lý do hủy"
                        )
                );

        text(R.id.txtAdminBookingDetailCancelledByRole)
                .setText(
                        getRoleDisplayName(
                                booking.getCancelledByRole()
                        )
                );

        String cancelledBy =
                safeText(
                        booking.getCancelledByUserId()
                );

        text(R.id.txtAdminBookingDetailCancelledByUserId)
                .setText(cancelledBy);

        visible(
                R.id.layoutAdminBookingDetailCancelledByUser,
                !cancelledBy.isEmpty()
        );

        text(R.id.txtAdminBookingDetailCancelledAt)
                .setText(
                        formatDateTime(
                                booking.getCancelledAt()
                        )
                );
    }

    private void loadReferences(
            int version,
            @NonNull BookingResponse booking
    ) {
        if (!canHandleResult(version)) {

            return;
        }

        loadingReferences = true;

        remainingReferences = 4;

        referenceErrors.clear();

        updateActions();

        loadCustomer(
                version,
                booking.getCustomerId()
        );

        loadBranch(
                version,
                booking.getBranchId()
        );

        loadBarber(
                version,
                booking.getBarberId()
        );

        loadService(
                version,
                booking.getServiceId()
        );
    }

    private void loadCustomer(
            int version,
            String customerId
    ) {
        try {

            UserApi api =
                    RetrofitClient
                            .getAuthenticatedInstance(
                                    getApplicationContext()
                            )
                            .create(UserApi.class);

            customerCall =
                    api.getAdminCustomerById(
                            customerId
                    );

            customerCall.enqueue(
                    new Callback<ApiResponse<UserProfileResponse>>() {

                        @Override
                        public void onResponse(
                                @NonNull Call<ApiResponse<UserProfileResponse>> call,
                                @NonNull Response<ApiResponse<UserProfileResponse>> response
                        ) {
                            if (!canHandleResult(version)) {

                                closeErrorBody(response);

                                return;
                            }

                            customerCall = null;

                            if (!response.isSuccessful()) {

                                int code =
                                        response.code();

                                closeErrorBody(response);

                                showReferenceFailure(
                                        version,
                                        R.id.txtAdminBookingDetailCustomerName,
                                        "Khách hàng",
                                        "HTTP " + code
                                );

                                return;
                            }

                            ApiResponse<UserProfileResponse> body =
                                    response.body();

                            UserProfileResponse customer =
                                    body == null
                                            ? null
                                            : body.getData();

                            if (body == null
                                    || !body.isSuccess()
                                    || customer == null
                                    || !sameId(
                                    customerId,
                                    customer.getId()
                            )
                                    || !SessionManager.ROLE_CUSTOMER.equals(
                                    customer.getRole()
                            )) {

                                showReferenceFailure(
                                        version,
                                        R.id.txtAdminBookingDetailCustomerName,
                                        "Khách hàng",
                                        "Dữ liệu không hợp lệ"
                                );

                                return;
                            }

                            text(R.id.txtAdminBookingDetailCustomerName)
                                    .setText(
                                            display(
                                                    customer.getFullName(),
                                                    "Chưa có tên khách hàng"
                                            )
                                    );

                            String phone =
                                    safeText(
                                            customer.getPhoneNumber()
                                    );

                            text(R.id.txtAdminBookingDetailCustomerPhone)
                                    .setText(phone);

                            visible(
                                    R.id.layoutAdminBookingDetailCustomerPhone,
                                    !phone.isEmpty()
                            );

                            finishReference(
                                    version,
                                    null
                            );
                        }

                        @Override
                        public void onFailure(
                                @NonNull Call<ApiResponse<UserProfileResponse>> call,
                                @NonNull Throwable throwable
                        ) {
                            if (!canHandleResult(version)) {

                                return;
                            }

                            customerCall = null;

                            showReferenceFailure(
                                    version,
                                    R.id.txtAdminBookingDetailCustomerName,
                                    "Khách hàng",
                                    "Không thể tải thông tin"
                            );
                        }
                    }
            );

        } catch (RuntimeException exception) {

            customerCall = null;

            showReferenceFailure(
                    version,
                    R.id.txtAdminBookingDetailCustomerName,
                    "Khách hàng",
                    "Không thể khởi tạo yêu cầu"
            );
        }
    }

    private void loadBranch(
            int version,
            String branchId
    ) {
        AdminBranchRemoteRepository.getBranchById(
                this,
                branchId,
                new AdminBranchRemoteRepository
                        .ResultCallback<BranchResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull BranchResponse branch
                    ) {
                        if (!canHandleResult(version)) {

                            return;
                        }

                        if (!sameId(
                                branchId,
                                branch.getId()
                        )) {

                            showReferenceFailure(
                                    version,
                                    R.id.txtAdminBookingDetailBranchName,
                                    "Chi nhánh",
                                    "UUID không khớp"
                            );

                            return;
                        }

                        String name =
                                display(
                                        branch.getName(),
                                        "Chưa có tên chi nhánh"
                                );

                        if (!branch.isActive()) {

                            name += " · Ngừng hoạt động";
                        }

                        text(R.id.txtAdminBookingDetailBranchName)
                                .setText(name);

                        finishReference(
                                version,
                                null
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        showReferenceFailure(
                                version,
                                R.id.txtAdminBookingDetailBranchName,
                                "Chi nhánh",
                                message
                        );
                    }
                }
        );
    }

    private void loadBarber(
            int version,
            String barberId
    ) {
        AdminBarberRemoteRepository.getBarberById(
                this,
                barberId,
                new AdminBarberRemoteRepository
                        .ResultCallback<BarberResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull BarberResponse barber
                    ) {
                        if (!canHandleResult(version)) {

                            return;
                        }

                        if (!sameId(
                                barberId,
                                barber.getId()
                        )) {

                            showReferenceFailure(
                                    version,
                                    R.id.txtAdminBookingDetailBarberName,
                                    "Barber",
                                    "UUID không khớp"
                            );

                            return;
                        }

                        String name =
                                display(
                                        barber.getName(),
                                        "Chưa có tên Barber"
                                );

                        if (!barber.isActive()) {

                            name += " · Ngừng hoạt động";
                        }

                        text(R.id.txtAdminBookingDetailBarberName)
                                .setText(name);

                        finishReference(
                                version,
                                null
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        showReferenceFailure(
                                version,
                                R.id.txtAdminBookingDetailBarberName,
                                "Barber",
                                message
                        );
                    }
                }
        );
    }

    private void loadService(
            int version,
            String serviceId
    ) {
        AdminServiceRemoteRepository.getServiceById(
                this,
                serviceId,
                new AdminServiceRemoteRepository
                        .ResultCallback<ServiceResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull ServiceResponse service
                    ) {
                        if (!canHandleResult(version)) {

                            return;
                        }

                        if (!sameId(
                                serviceId,
                                service.getId()
                        )) {

                            showReferenceFailure(
                                    version,
                                    R.id.txtAdminBookingDetailServiceName,
                                    "Dịch vụ",
                                    "UUID không khớp"
                            );

                            return;
                        }

                        String name =
                                display(
                                        service.getName(),
                                        "Chưa có tên dịch vụ"
                                );

                        if (!service.isActive()) {

                            name += " · Ngừng hoạt động";
                        }

                        text(R.id.txtAdminBookingDetailServiceName)
                                .setText(name);

                        finishReference(
                                version,
                                null
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        showReferenceFailure(
                                version,
                                R.id.txtAdminBookingDetailServiceName,
                                "Dịch vụ",
                                message
                        );
                    }
                }
        );
    }

    private void showReferenceFailure(
            int version,
            int textId,
            String source,
            @Nullable String message
    ) {
        if (!canHandleResult(version)) {

            return;
        }

        text(textId).setText(
                "Chưa xác định "
                        + source.toLowerCase(
                        java.util.Locale.ROOT
                )
        );

        finishReference(
                version,
                source + ": "
                        + display(
                        message,
                        "Không thể tải thông tin"
                )
        );
    }

    private void finishReference(
            int version,
            @Nullable String error
    ) {
        if (!canHandleResult(version)
                || !loadingReferences
                || remainingReferences <= 0) {

            return;
        }

        if (error != null) {

            referenceErrors.add(error);
        }

        remainingReferences--;

        if (remainingReferences > 0) {

            return;
        }

        loadingReferences = false;

        String warning =
                android.text.TextUtils.join(
                        "\n",
                        referenceErrors
                );

        text(R.id.txtAdminBookingDetailReferenceWarning)
                .setText(
                        referenceErrors.isEmpty()
                                ? ""
                                : "Một số thông tin tham chiếu "
                                  + "chưa được tải đầy đủ.\n\n"
                                  + warning
                                  + "\n\nUUID vẫn được hiển thị "
                                  + "theo dữ liệu lịch hẹn."
                );

        visible(
                R.id.cardAdminBookingDetailReferenceWarning,
                !referenceErrors.isEmpty()
        );

        updateActions();
    }

    private void showConfirmDialog() {

        if (!canStartAction()
                || !AdminBookingRemoteRepository
                .canConfirm(currentBooking)) {

            return;
        }

        BookingResponse booking =
                currentBooking;

        String message =
                "Bạn có chắc chắn muốn xác nhận "
                        + "lịch hẹn này không?"
                        + "\n\n"
                        + buildBookingSummary(booking)
                        + "\n\nBackend sẽ kiểm tra lại lịch trống, "
                        + "dịch vụ và các điều kiện liên quan.";

        AlertDialog dialog =
                new MaterialAlertDialogBuilder(this)
                        .setTitle("Xác nhận lịch hẹn")
                        .setMessage(message)
                        .setNegativeButton(
                                "Quay lại",
                                null
                        )
                        .setPositiveButton(
                                "Xác nhận",
                                (d, which) -> {

                                    activeDialog = null;

                                    verifyBeforeAction(
                                            booking,
                                            ACTION_CONFIRM,
                                            ""
                                    );
                                }
                        )
                        .create();

        showTrackedDialog(dialog);
    }

    private void showCancelDialog() {

        if (!canStartAction()
                || !AdminBookingRemoteRepository
                .canCancel(currentBooking)) {

            return;
        }

        BookingResponse booking =
                currentBooking;

        LinearLayout container =
                new LinearLayout(this);

        container.setOrientation(
                LinearLayout.VERTICAL
        );

        container.setPadding(
                dp(24),
                dp(8),
                dp(24),
                dp(8)
        );

        TextView summary =
                new TextView(this);

        summary.setText(
                buildBookingSummary(booking)
                        + "\n\nVui lòng nhập lý do hủy lịch. "
                        + "Thông tin này sẽ được lưu trên hệ thống."
        );

        summary.setTextSize(14);

        summary.setTextColor(
                ContextCompat.getColor(
                        this,
                        R.color.text_primary
                )
        );

        container.addView(
                summary,
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                )
        );

        TextInputLayout reasonLayout =
                new TextInputLayout(
                        this,
                        null,
                        com.google.android.material.R.attr
                                .textInputOutlinedStyle
                );

        reasonLayout.setHint(
                "Lý do hủy lịch *"
        );

        reasonLayout.setBoxBackgroundMode(
                TextInputLayout.BOX_BACKGROUND_OUTLINE
        );

        reasonLayout.setCounterEnabled(true);

        reasonLayout.setCounterMaxLength(
                AdminBookingRemoteRepository
                        .MAX_CANCEL_REASON_LENGTH
        );

        TextInputEditText reasonInput =
                new TextInputEditText(
                        reasonLayout.getContext()
                );

        reasonInput.setInputType(
                InputType.TYPE_CLASS_TEXT
                        | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                        | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        );

        reasonInput.setMinLines(3);

        reasonInput.setMaxLines(5);

        reasonInput.setGravity(
                android.view.Gravity.TOP
                        | android.view.Gravity.START
        );

        reasonInput.setFilters(
                new InputFilter[]{
                        new InputFilter.LengthFilter(
                                AdminBookingRemoteRepository
                                        .MAX_CANCEL_REASON_LENGTH
                        )
                }
        );

        reasonLayout.addView(
                reasonInput,
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                )
        );

        LinearLayout.LayoutParams reasonParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        reasonParams.topMargin = dp(16);

        container.addView(
                reasonLayout,
                reasonParams
        );

        AlertDialog dialog =
                new MaterialAlertDialogBuilder(this)
                        .setTitle("Hủy lịch hẹn")
                        .setView(container)
                        .setNegativeButton(
                                "Quay lại",
                                null
                        )
                        .setPositiveButton(
                                "Xác nhận hủy",
                                null
                        )
                        .create();

        showTrackedDialog(dialog);

        dialog.getButton(
                AlertDialog.BUTTON_POSITIVE
        ).setTextColor(
                ContextCompat.getColor(
                        this,
                        R.color.status_cancelled
                )
        );

        dialog.getButton(
                AlertDialog.BUTTON_POSITIVE
        ).setOnClickListener(
                view -> {

                    String reason =
                            reasonInput.getText() == null
                                    ? ""
                                    : reasonInput.getText()
                                    .toString()
                                    .trim();

                    if (reason.isEmpty()) {

                        reasonLayout.setError(
                                "Vui lòng nhập lý do hủy lịch."
                        );

                        return;
                    }

                    if (reason.length()
                            > AdminBookingRemoteRepository
                            .MAX_CANCEL_REASON_LENGTH) {

                        reasonLayout.setError(
                                "Lý do hủy không được "
                                        + "vượt quá 500 ký tự."
                        );

                        return;
                    }

                    if (reason.indexOf('\0') >= 0) {

                        reasonLayout.setError(
                                "Lý do hủy chứa ký tự không hợp lệ."
                        );

                        return;
                    }

                    reasonLayout.setError(null);

                    activeDialog = null;

                    dialog.dismiss();

                    verifyBeforeAction(
                            booking,
                            ACTION_CANCEL,
                            reason
                    );
                }
        );
    }

    private String buildBookingSummary(
            @NonNull BookingResponse booking
    ) {
        return "Khách hàng: "
                + text(R.id.txtAdminBookingDetailCustomerName)
                .getText()
                + "\nChi nhánh: "
                + text(R.id.txtAdminBookingDetailBranchName)
                .getText()
                + "\nDịch vụ: "
                + text(R.id.txtAdminBookingDetailServiceName)
                .getText()
                + "\nNgày hẹn: "
                + AdminBookingAdapter.formatBookingDate(
                booking.getStartAt()
        )
                + "\nGiờ hẹn: "
                + AdminBookingAdapter.formatBookingTimeRange(
                booking.getStartAt(),
                booking.getEndAt()
        )
                + "\nTổng tiền: "
                + AdminBookingAdapter.formatCurrency(
                booking.getFinalPrice()
        );
    }

    private void verifyBeforeAction(
            @NonNull BookingResponse displayedBooking,
            String action,
            String reason
    ) {
        if (!canStartAction()) {

            return;
        }

        int version =
                ++requestVersion;

        processingAction = true;

        actionMessage = "";

        updateActions();

        AdminBookingRemoteRepository.getBookingById(
                this,
                bookingCode,
                new AdminBookingRemoteRepository
                        .ResultCallback<BookingResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull BookingResponse latest
                    ) {
                        if (!canHandleResult(version)) {

                            return;
                        }

                        if (!isMatchingBooking(latest)) {

                            requireFreshData(
                                    "Thông tin lịch hẹn không hợp lệ. "
                                            + "Vui lòng tải lại dữ liệu."
                            );

                            return;
                        }

                        if (!sameActionSnapshot(
                                displayedBooking,
                                latest
                        )) {

                            processingAction = false;

                            actionMessage =
                                    "Lịch hẹn đã thay đổi. "
                                            + "Vui lòng kiểm tra thông tin "
                                            + "mới nhất và xác nhận lại.";

                            displayBooking(
                                    version,
                                    latest
                            );

                            Toast.makeText(
                                    AdminBookingDetailActivity.this,
                                    actionMessage,
                                    Toast.LENGTH_LONG
                            ).show();

                            return;
                        }

                        boolean allowed =
                                ACTION_CONFIRM.equals(action)
                                        ? AdminBookingRemoteRepository
                                        .canConfirm(latest)
                                        : ACTION_CANCEL.equals(action)
                                          && AdminBookingRemoteRepository
                                        .canCancel(latest);

                        if (!allowed) {

                            processingAction = false;

                            actionMessage =
                                    "Trạng thái hiện tại không cho phép "
                                            + "thực hiện thao tác này.";

                            displayBooking(
                                    version,
                                    latest
                            );

                            return;
                        }

                        currentBooking = latest;

                        submitAction(
                                version,
                                action,
                                reason
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canHandleResult(version)) {

                            return;
                        }

                        requireFreshData(
                                "Chưa gửi yêu cầu cập nhật. "
                                        + "Không thể kiểm tra lại "
                                        + "lịch hẹn.\n\n"
                                        + message
                        );
                    }
                }
        );
    }

    private void submitAction(
            int version,
            String action,
            String reason
    ) {
        if (!processingAction
                || !canHandleResult(version)) {

            return;
        }

        pendingAction = action;

        updateActions();

        AdminBookingRemoteRepository
                .MutationCallback<BookingResponse> callback =
                new AdminBookingRemoteRepository
                        .MutationCallback<BookingResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull BookingResponse booking
                    ) {
                        if (!canHandleResult(version)) {

                            return;
                        }

                        boolean expectedStatus =
                                ACTION_CONFIRM.equals(action)
                                        ? booking.isConfirmed()
                                        : booking.isCancelled();

                        if (!isMatchingBooking(booking)
                                || !expectedStatus) {

                            handleUnknownResult(
                                    "Phản hồi cập nhật "
                                            + "không khớp yêu cầu."
                            );

                            return;
                        }

                        handleActionSuccess(action);
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canHandleResult(version)) {

                            return;
                        }

                        pendingAction = "";

                        requireFreshData(
                                message
                        );
                    }

                    @Override
                    public void onUnknownResult(
                            @NonNull String message
                    ) {
                        if (!canHandleResult(version)) {

                            return;
                        }

                        handleUnknownResult(message);
                    }
                };

        if (ACTION_CONFIRM.equals(action)) {

            AdminBookingRemoteRepository.confirmBooking(
                    this,
                    bookingCode,
                    callback
            );

        } else if (ACTION_CANCEL.equals(action)) {

            AdminBookingRemoteRepository.cancelBooking(
                    this,
                    bookingCode,
                    reason,
                    callback
            );

        } else {

            pendingAction = "";

            requireFreshData(
                    "Thao tác lịch hẹn không hợp lệ."
            );
        }
    }

    private void handleActionSuccess(
            String action
    ) {
        processingAction = false;

        pendingAction = "";

        requiresRefresh = false;

        actionMessage = "";

        String message =
                ACTION_CONFIRM.equals(action)
                        ? "Đã xác nhận lịch hẹn thành công."
                        : "Đã hủy lịch hẹn thành công.";

        setResult(RESULT_OK);

        Toast.makeText(
                this,
                message,
                Toast.LENGTH_SHORT
        ).show();

        loadBooking();
    }

    private void requireFreshData(
            @Nullable String message
    ) {
        processingAction = false;

        requiresRefresh = true;

        actionMessage =
                display(
                        message,
                        "Không thể thực hiện thao tác."
                );

        updateActions();
    }

    private void handleUnknownResult(
            @Nullable String message
    ) {
        processingAction = false;

        requiresRefresh = true;

        actionMessage =
                display(
                        message,
                        "Chưa xác định được "
                                + "kết quả cập nhật lịch hẹn."
                );

        updateActions();

        if (activeDialog == null) {

            AlertDialog dialog =
                    new MaterialAlertDialogBuilder(this)
                            .setTitle("Cần xác minh kết quả")
                            .setMessage(
                                    actionMessage
                                            + "\n\nKhông thực hiện lại "
                                            + "thao tác trước khi tải "
                                            + "thông tin mới nhất."
                            )
                            .setNegativeButton(
                                    "Đóng",
                                    null
                            )
                            .setPositiveButton(
                                    "Tải lại",
                                    (d, which) -> {

                                        activeDialog = null;

                                        loadBooking();
                                    }
                            )
                            .create();

            showTrackedDialog(dialog);
        }
    }

    private void resolvePendingAction(
            @NonNull BookingResponse booking
    ) {
        String previousAction =
                pendingAction;

        String status =
                AdminBookingAdapter.getStatusDisplayName(
                        booking.getStatus()
                );

        String message;

        if (ACTION_CONFIRM.equals(previousAction)) {

            if (booking.isConfirmed()
                    || booking.isInProgress()
                    || booking.isCompleted()) {

                message =
                        "Lịch hẹn hiện có trạng thái: "
                                + status
                                + ". Yêu cầu xác nhận không cần "
                                + "thực hiện lại.";

            } else if (booking.isCancelled()) {

                message =
                        "Lịch hẹn hiện đã bị hủy. "
                                + "Không thể xác nhận lại.";

            } else {

                message =
                        "Lịch hẹn hiện vẫn đang chờ xác nhận. "
                                + "Chưa thể khẳng định yêu cầu "
                                + "trước đó đã thất bại. "
                                + "Vui lòng kiểm tra trước khi "
                                + "thực hiện lại.";
            }

        } else if (ACTION_CANCEL.equals(previousAction)) {

            if (booking.isCancelled()) {

                message =
                        "Lịch hẹn hiện đã bị hủy. "
                                + "Không cần gửi lại yêu cầu hủy.";

            } else {

                message =
                        "Trạng thái hiện tại: "
                                + status
                                + ". Chưa thể khẳng định yêu cầu "
                                + "hủy trước đó đã thất bại. "
                                + "Vui lòng kiểm tra kỹ dữ liệu.";
            }

        } else {

            message =
                    "Đã tải lại thông tin lịch hẹn. "
                            + "Trạng thái hiện tại: "
                            + status
                            + ".";
        }

        pendingAction = "";

        requiresRefresh = false;

        actionMessage = "";

        AlertDialog dialog =
                new MaterialAlertDialogBuilder(this)
                        .setTitle("Kết quả kiểm tra lại")
                        .setMessage(message)
                        .setPositiveButton(
                                "Đã hiểu",
                                null
                        )
                        .create();

        showTrackedDialog(dialog);
    }

    private boolean sameActionSnapshot(
            @NonNull BookingResponse first,
            @NonNull BookingResponse second
    ) {
        return sameId(
                first.getId(),
                second.getId()
        )
                && sameId(
                first.getCustomerId(),
                second.getCustomerId()
        )
                && sameId(
                first.getBranchId(),
                second.getBranchId()
        )
                && sameId(
                first.getBarberId(),
                second.getBarberId()
        )
                && sameId(
                first.getServiceId(),
                second.getServiceId()
        )
                && Objects.equals(
                first.getStatus(),
                second.getStatus()
        )
                && Objects.equals(
                first.getStartAt(),
                second.getStartAt()
        )
                && Objects.equals(
                first.getEndAt(),
                second.getEndAt()
        )
                && Objects.equals(
                first.getUpdatedAt(),
                second.getUpdatedAt()
        )
                && Objects.equals(
                first.getNote(),
                second.getNote()
        )
                && Objects.equals(
                first.getPromotionId(),
                second.getPromotionId()
        )
                && first.getOriginalPrice()
                == second.getOriginalPrice()
                && first.getDiscountAmount()
                == second.getDiscountAmount()
                && first.getFinalPrice()
                == second.getFinalPrice();
    }

    private boolean canStartAction() {

        return currentBooking != null
                && !loading
                && !loadingReferences
                && !processingAction
                && !requiresRefresh
                && pendingAction.isEmpty()
                && activeDialog == null
                && ensureAdminSession();
    }

    private void updateActions() {

        boolean hasBooking =
                currentBooking != null;

        boolean idle =
                !loading
                        && !loadingReferences
                        && !processingAction
                        && activeDialog == null;

        boolean canInteract =
                idle
                        && hasBooking
                        && !requiresRefresh
                        && pendingAction.isEmpty();

        boolean canConfirm =
                hasBooking
                        && AdminBookingRemoteRepository
                        .canConfirm(currentBooking);

        boolean canCancel =
                hasBooking
                        && AdminBookingRemoteRepository
                        .canCancel(currentBooking);

        btnConfirm.setVisibility(
                canConfirm
                        ? View.VISIBLE
                        : View.GONE
        );

        btnCancel.setVisibility(
                canCancel
                        ? View.VISIBLE
                        : View.GONE
        );

        btnConfirm.setEnabled(
                canInteract && canConfirm
        );

        btnCancel.setEnabled(
                canInteract && canCancel
        );

        btnComplete.setVisibility(View.GONE);

        btnComplete.setEnabled(false);

        btnRefresh.setEnabled(idle);

        btnRetry.setEnabled(idle);

        btnReload.setEnabled(
                idle && requiresRefresh
        );

        visible(
                R.id.layoutAdminBookingDetailActions,
                hasBooking && !loading
        );

        visible(
                R.id.layoutAdminBookingDetailActionButtons,
                canConfirm || canCancel
        );

        visible(
                R.id.progressAdminBookingDetailReferences,
                loadingReferences
        );

        visible(
                R.id.progressAdminBookingDetailProcessing,
                processingAction
        );

        visible(
                R.id.btnAdminBookingDetailReload,
                hasBooking && requiresRefresh
        );

        visible(
                R.id.cardAdminBookingDetailActionWarning,
                requiresRefresh
        );

        text(R.id.txtAdminBookingDetailActionWarning)
                .setText(
                        pendingAction.isEmpty()
                                ? "Cần tải lại thông tin lịch hẹn "
                                  + "trước khi thao tác tiếp."
                                : "Kết quả cập nhật chưa được xác định. "
                                  + "Dữ liệu đang hiển thị có thể "
                                  + "không còn mới nhất."
                );

        text(R.id.txtAdminBookingDetailActionError)
                .setText(actionMessage);

        visible(
                R.id.txtAdminBookingDetailActionError,
                !actionMessage.isEmpty()
        );

        String hint;

        if (processingAction) {

            if (ACTION_CONFIRM.equals(pendingAction)) {

                hint = "Đang xác nhận lịch hẹn...";

            } else if (ACTION_CANCEL.equals(pendingAction)) {

                hint = "Đang hủy lịch hẹn...";

            } else {

                hint = "Đang kiểm tra thông tin mới nhất...";
            }

        } else if (requiresRefresh) {

            hint = "Vui lòng kiểm tra lại dữ liệu.";

        } else if (loadingReferences) {

            hint = "Đang tải thông tin liên quan...";

        } else if (hasBooking) {

            hint =
                    getStatusDescription(
                            currentBooking
                    );

        } else {

            hint = "";
        }

        text(R.id.txtAdminBookingDetailActionHint)
                .setText(hint);
    }

    private String getStatusDescription(
            @NonNull BookingResponse booking
    ) {
        if (booking.isPending()) {

            return "Lịch hẹn đang chờ Admin xác nhận. "
                    + "Bạn có thể xác nhận hoặc hủy lịch.";
        }

        if (booking.isConfirmed()) {

            return "Lịch hẹn đã được xác nhận. "
                    + "Barber sẽ thực hiện dịch vụ "
                    + "theo lịch đã đặt.";
        }

        if (booking.isInProgress()) {

            return "Barber đang thực hiện dịch vụ. "
                    + "Admin chỉ có quyền xem thông tin.";
        }

        if (booking.isCompleted()) {

            return "Dịch vụ đã hoàn thành. "
                    + "Không thể xác nhận hoặc hủy lại.";
        }

        if (booking.isCancelled()) {

            return "Lịch hẹn đã bị hủy. "
                    + "Bạn có thể xem lý do và "
                    + "thông tin thực hiện hủy.";
        }

        return "Trạng thái lịch hẹn chưa xác định.";
    }

    private String getRoleDisplayName(
            @Nullable String role
    ) {
        switch (safeText(role)) {

            case SessionManager.ROLE_ADMIN:
                return "Admin";

            case SessionManager.ROLE_CUSTOMER:
                return "Khách hàng";

            case SessionManager.ROLE_BARBER:
                return "Barber";

            default:
                return display(
                        role,
                        "Chưa xác định"
                );
        }
    }

    private void setContentState(
            @NonNull ContentState state
    ) {
        visible(
                R.id.scrollAdminBookingDetail,
                state == ContentState.CONTENT
        );

        visible(
                R.id.layoutAdminBookingDetailLoading,
                state == ContentState.LOADING
        );

        visible(
                R.id.layoutAdminBookingDetailError,
                state == ContentState.ERROR
        );

        visible(
                R.id.layoutAdminBookingDetailActions,
                state == ContentState.CONTENT
        );
    }

    private void showError(
            @Nullable String message
    ) {
        loading = false;

        loadingReferences = false;

        processingAction = false;

        remainingReferences = 0;

        currentBooking = null;

        String error =
                display(
                        message,
                        "Không thể tải thông tin lịch hẹn."
                );

        if (requiresRefresh
                || !pendingAction.isEmpty()) {

            error += "\n\nChưa xác minh được kết quả "
                    + "cập nhật trước đó. "
                    + "Vui lòng thử tải lại dữ liệu.";
        }

        text(R.id.txtAdminBookingDetailErrorMessage)
                .setText(error);

        setContentState(
                ContentState.ERROR
        );

        updateActions();
    }

    private void showTrackedDialog(
            @NonNull AlertDialog dialog
    ) {
        if (isFinishing()
                || isDestroyed()) {

            return;
        }

        activeDialog = dialog;

        dialog.setOnDismissListener(
                dismissed -> {

                    if (activeDialog == dialog) {

                        activeDialog = null;
                    }

                    if (viewsInitialized
                            && !isFinishing()
                            && !isDestroyed()) {

                        updateActions();
                    }
                }
        );

        dialog.show();

        updateActions();
    }

    private void attemptToLeave() {

        if (processingAction) {

            Toast.makeText(
                    this,
                    "Đang xử lý yêu cầu lịch hẹn.",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        if (activeDialog != null) {

            return;
        }

        if (requiresRefresh
                || !pendingAction.isEmpty()) {

            AlertDialog dialog =
                    new MaterialAlertDialogBuilder(this)
                            .setTitle("Rời khỏi màn hình?")
                            .setMessage(
                                    "Kết quả cập nhật trước đó "
                                            + "chưa được xác minh đầy đủ. "
                                            + "Bạn nên tải lại dữ liệu "
                                            + "trước khi rời khỏi màn hình."
                            )
                            .setNegativeButton(
                                    "Ở lại",
                                    null
                            )
                            .setPositiveButton(
                                    "Rời trang",
                                    (d, which) -> finish()
                            )
                            .create();

            showTrackedDialog(dialog);

            return;
        }

        finish();
    }

    private boolean canHandleResult(
            int version
    ) {
        return version == requestVersion
                && !isFinishing()
                && !isDestroyed()
                && !redirectingToLogin
                && ensureAdminSession();
    }

    private boolean hasValidAdminSession() {

        return sessionManager != null
                && screenSession != null
                && screenSession.isAuthenticated()
                && SessionManager.ROLE_ADMIN.equals(
                screenSession.getUserRole()
        )
                && sessionManager.isAdmin()
                && sessionManager.hasAuthenticatedSession()
                && sessionManager.isCurrentSession(
                screenSession
        );
    }

    private boolean ensureAdminSession() {

        if (hasValidAdminSession()) {

            return true;
        }

        openLogin();

        return false;
    }

    private void openLogin() {

        if (redirectingToLogin) {

            return;
        }

        redirectingToLogin = true;

        ++requestVersion;

        cancelCustomerCall();

        if (activeDialog != null) {

            activeDialog.dismiss();

            activeDialog = null;
        }

        currentBooking = null;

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

    private void restoreState(
            @Nullable Bundle state
    ) {
        if (state == null
                || screenSession == null
                || !Objects.equals(
                screenSession.getGeneration(),
                state.getString(STATE_SESSION)
        )) {

            return;
        }

        String savedBookingCode =
                safeText(
                        state.getString(
                                STATE_BOOKING_CODE
                        )
                );

        if (!savedBookingCode.isEmpty()) {

            bookingCode = savedBookingCode;
        }

        String savedAction =
                safeText(
                        state.getString(
                                STATE_PENDING_ACTION
                        )
                );

        if (ACTION_CONFIRM.equals(savedAction)
                || ACTION_CANCEL.equals(savedAction)) {

            pendingAction = savedAction;

            requiresRefresh = true;
        }
    }

    private void cancelCustomerCall() {

        if (customerCall != null) {

            customerCall.cancel();

            customerCall = null;
        }
    }

    private void closeErrorBody(
            @NonNull Response<?> response
    ) {
        ResponseBody errorBody =
                response.errorBody();

        if (errorBody != null) {

            errorBody.close();
        }
    }

    private boolean isValidUuid(
            @Nullable String value
    ) {
        return value != null
                && UUID_PATTERN.matcher(value).matches();
    }

    private boolean sameId(
            @Nullable String first,
            @Nullable String second
    ) {
        return isValidUuid(first)
                && isValidUuid(second)
                && first.equalsIgnoreCase(second);
    }

    private String formatDateTime(
            @Nullable String value
    ) {
        if (safeText(value).isEmpty()) {

            return "Chưa xác định";
        }

        String result =
                AdminBookingAdapter.formatBookingDateTime(
                        value
                );

        return "—".equals(result)
                ? "Chưa xác định"
                : result;
    }

    private String safeText(
            @Nullable String value
    ) {
        return value == null
                ? ""
                : value.trim();
    }

    private String display(
            @Nullable String value,
            String fallback
    ) {
        String normalized =
                safeText(value);

        return normalized.isEmpty()
                ? fallback
                : normalized;
    }

    private TextView text(
            int resourceId
    ) {
        return findViewById(resourceId);
    }

    private void visible(
            int resourceId,
            boolean visible
    ) {
        View view =
                findViewById(resourceId);

        view.setVisibility(
                visible
                        ? View.VISIBLE
                        : View.GONE
        );
    }

    private int dp(
            int value
    ) {
        return Math.round(
                value
                        * getResources()
                        .getDisplayMetrics().density
        );
    }

    @Override
    protected void onSaveInstanceState(
            @NonNull Bundle outState
    ) {
        super.onSaveInstanceState(outState);

        if (!hasValidAdminSession()) {

            return;
        }

        outState.putString(
                STATE_SESSION,
                screenSession.getGeneration()
        );

        outState.putString(
                STATE_BOOKING_CODE,
                bookingCode
        );

        outState.putString(
                STATE_PENDING_ACTION,
                pendingAction
        );
    }

    @Override
    protected void onDestroy() {

        ++requestVersion;

        viewsInitialized = false;

        cancelCustomerCall();

        if (activeDialog != null) {

            activeDialog.dismiss();

            activeDialog = null;
        }

        super.onDestroy();
    }
}