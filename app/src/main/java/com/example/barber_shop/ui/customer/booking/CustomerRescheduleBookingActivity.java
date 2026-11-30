
package com.example.barber_shop.ui.customer.booking;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.client.RetrofitClient;
import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.BarberResponse;
import com.example.barber_shop.data.remote.dto.response.BranchResponse;
import com.example.barber_shop.data.remote.dto.response.ServiceResponse;
import com.example.barber_shop.data.repository.BarberRepository;
import com.example.barber_shop.data.repository.BranchRepository;
import com.example.barber_shop.data.repository.ServiceRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.gson.annotations.SerializedName;

import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.regex.Pattern;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.PATCH;
import retrofit2.http.Path;

public class CustomerRescheduleBookingActivity extends AppCompatActivity {

    public static final String EXTRA_BOOKING_CODE = "extra_booking_code";
    public static final String EXTRA_RESCHEDULE_REQUEST_ID = "extra_reschedule_request_id";

    private static final String STATE_UNCERTAIN = "reschedule_uncertain";
    private static final String STATE_DECISION = "reschedule_pending_decision";
    private static final String STATE_REQUEST_ID = "reschedule_pending_request_id";

    private static final Pattern UUID_PATTERN = Pattern.compile(
            "^[0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}$"
    );

    private static final Locale VIETNAMESE = new Locale("vi", "VN");
    private static final TimeZone VIETNAM_TIMEZONE =
            TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    private MaterialToolbar toolbarCustomerRescheduleBooking;
    private ScrollView scrollCustomerRescheduleBooking;
    private TextView txtRescheduleBookingCode;
    private TextView txtRescheduleBookingStatus;
    private TextView txtRescheduleBranchName;
    private TextView txtRescheduleServiceName;
    private TextView txtRescheduleBarberName;
    private TextView txtRescheduleDuration;
    private TextView txtRescheduleCurrentDate;
    private TextView txtRescheduleCurrentTime;
    private TextView txtRescheduleSelectedDate;
    private TextView txtRescheduleTimeHint;
    private TextView txtRescheduleSelectedTime;
    private TextView txtRescheduleNotice;
    private TextView txtRescheduleConfirmationStatus;
    private TextView txtCustomerRescheduleError;
    private MaterialButton btnRescheduleSelectDate;
    private MaterialButton btnConfirmReschedule;
    private MaterialButton btnRejectReschedule;
    private ChipGroup chipGroupRescheduleTimeSlots;
    private ProgressBar progressCustomerRescheduleBooking;
    private LinearLayout layoutCustomerRescheduleError;

    private SessionManager sessionManager;
    private String bookingIdFromIntent;
    private String requestIdFromIntent;
    private RescheduleRequest currentRequest;
    private BookingResponse currentBooking;

    private Call<ApiResponse<List<RescheduleRequest>>> requestListCall;
    private Call<ApiResponse<BookingResponse>> bookingCall;
    private Call<ApiResponse<DecisionResponse>> decisionCall;

    private int loadVersion;
    private int decisionVersion;

    private boolean isLoading;
    private boolean isSubmitting;
    private boolean isRedirectingToLogin;
    private boolean resultUncertain;

    private String uncertainDecision;
    private String uncertainRequestId;

    private interface RescheduleApi {

        @GET("reschedules/me")
        Call<ApiResponse<List<RescheduleRequest>>> getMyRequests();

        @GET("bookings/me/{id}")
        Call<ApiResponse<BookingResponse>> getMyBooking(
                @Path("id") String id
        );

        @PATCH("reschedules/me/{requestId}/decision")
        Call<ApiResponse<DecisionResponse>> decide(
                @Path("requestId") String requestId,
                @Body DecisionPayload body
        );
    }

    private static final class RescheduleRequest {

        @SerializedName("id")
        private String id;

        @SerializedName("bookingId")
        private String bookingId;

        @SerializedName("customerId")
        private String customerId;

        @SerializedName("barberId")
        private String barberId;

        @SerializedName("originalStartAt")
        private String originalStartAt;

        @SerializedName("originalEndAt")
        private String originalEndAt;

        @SerializedName("proposedStartAt")
        private String proposedStartAt;

        @SerializedName("proposedEndAt")
        private String proposedEndAt;

        @SerializedName("reason")
        private String reason;

        @SerializedName("status")
        private String status;

        @SerializedName("createdAt")
        private String createdAt;
    }

    private static final class BookingResponse {

        @SerializedName("id")
        private String id;

        @SerializedName("customerId")
        private String customerId;

        @SerializedName("branchId")
        private String branchId;

        @SerializedName("serviceId")
        private String serviceId;

        @SerializedName("barberId")
        private String barberId;

        @SerializedName("status")
        private String status;

        @SerializedName("startAt")
        private String startAt;

        @SerializedName("endAt")
        private String endAt;
    }

    private static final class DecisionPayload {

        private final String decision;

        private DecisionPayload(String decision) {
            this.decision = decision;
        }
    }

    private static final class DecisionResponse {

        @SerializedName("request")
        private RescheduleRequest request;

        @SerializedName("booking")
        private BookingResponse booking;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);

        if (!ensureCustomerSession()) {
            return;
        }

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_customer_reschedule_booking);

        setupWindowInsets();
        initViews();
        prepareDecisionLayout();
        setupListeners();

        bookingIdFromIntent = normalize(
                getIntent().getStringExtra(EXTRA_BOOKING_CODE)
        );

        requestIdFromIntent = normalize(
                getIntent().getStringExtra(EXTRA_RESCHEDULE_REQUEST_ID)
        );

        if (savedInstanceState != null) {
            resultUncertain = savedInstanceState.getBoolean(
                    STATE_UNCERTAIN,
                    false
            );

            uncertainDecision = savedInstanceState.getString(
                    STATE_DECISION
            );

            uncertainRequestId = savedInstanceState.getString(
                    STATE_REQUEST_ID
            );
        }

        if ((!isValidUuid(bookingIdFromIntent)
                && !isValidUuid(requestIdFromIntent))
                || (bookingIdFromIntent != null
                && !isValidUuid(bookingIdFromIntent))
                || (requestIdFromIntent != null
                && !isValidUuid(requestIdFromIntent))) {

            showError(
                    "Không có mã Booking hoặc mã đề xuất đổi lịch hợp lệ."
            );
        }
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (isFinishing()
                || isRedirectingToLogin
                || !ensureCustomerSession()) {
            return;
        }

        if (!isSubmitting
                && (isValidUuid(bookingIdFromIntent)
                || isValidUuid(requestIdFromIntent))) {

            loadReschedule();
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);

        outState.putBoolean(
                STATE_UNCERTAIN,
                resultUncertain || isSubmitting
        );

        outState.putString(
                STATE_DECISION,
                uncertainDecision
        );

        outState.putString(
                STATE_REQUEST_ID,
                uncertainRequestId
        );
    }

    @Override
    protected void onDestroy() {
        loadVersion++;
        decisionVersion++;

        if (requestListCall != null) {
            requestListCall.cancel();
        }

        if (bookingCall != null) {
            bookingCall.cancel();
        }

        if (decisionCall != null) {
            decisionCall.cancel();
        }

        super.onDestroy();
    }

    private void setupWindowInsets() {
        View root = findViewById(
                R.id.customerRescheduleBookingRoot
        );

        int left = root.getPaddingLeft();
        int top = root.getPaddingTop();
        int right = root.getPaddingRight();
        int bottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (view, insets) -> {
                    Insets bars = insets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
                    );

                    view.setPadding(
                            left + bars.left,
                            top + bars.top,
                            right + bars.right,
                            bottom + bars.bottom
                    );

                    return insets;
                }
        );

        ViewCompat.requestApplyInsets(root);
    }

    private void initViews() {
        toolbarCustomerRescheduleBooking = findViewById(
                R.id.toolbarCustomerRescheduleBooking
        );

        scrollCustomerRescheduleBooking = findViewById(
                R.id.scrollCustomerRescheduleBooking
        );

        txtRescheduleBookingCode = findViewById(
                R.id.txtRescheduleBookingCode
        );

        txtRescheduleBookingStatus = findViewById(
                R.id.txtRescheduleBookingStatus
        );

        txtRescheduleBranchName = findViewById(
                R.id.txtRescheduleBranchName
        );

        txtRescheduleServiceName = findViewById(
                R.id.txtRescheduleServiceName
        );

        txtRescheduleBarberName = findViewById(
                R.id.txtRescheduleBarberName
        );

        txtRescheduleDuration = findViewById(
                R.id.txtRescheduleDuration
        );

        txtRescheduleCurrentDate = findViewById(
                R.id.txtRescheduleCurrentDate
        );

        txtRescheduleCurrentTime = findViewById(
                R.id.txtRescheduleCurrentTime
        );

        txtRescheduleSelectedDate = findViewById(
                R.id.txtRescheduleSelectedDate
        );

        txtRescheduleTimeHint = findViewById(
                R.id.txtRescheduleTimeHint
        );

        txtRescheduleSelectedTime = findViewById(
                R.id.txtRescheduleSelectedTime
        );

        txtRescheduleNotice = findViewById(
                R.id.txtRescheduleNotice
        );

        txtRescheduleConfirmationStatus = findViewById(
                R.id.txtRescheduleConfirmationStatus
        );

        txtCustomerRescheduleError = findViewById(
                R.id.txtCustomerRescheduleError
        );

        btnRescheduleSelectDate = findViewById(
                R.id.btnRescheduleSelectDate
        );

        btnConfirmReschedule = findViewById(
                R.id.btnConfirmReschedule
        );

        chipGroupRescheduleTimeSlots = findViewById(
                R.id.chipGroupRescheduleTimeSlots
        );

        progressCustomerRescheduleBooking = findViewById(
                R.id.progressCustomerRescheduleBooking
        );

        layoutCustomerRescheduleError = findViewById(
                R.id.layoutCustomerRescheduleError
        );
    }

    private void prepareDecisionLayout() {
        toolbarCustomerRescheduleBooking.setTitle(
                "Đề xuất đổi lịch từ Barber"
        );

        btnRescheduleSelectDate.setVisibility(View.GONE);
        chipGroupRescheduleTimeSlots.setVisibility(View.GONE);

        replaceStaticText(scrollCustomerRescheduleBooking);

        btnConfirmReschedule.setText(
                "Chấp nhận đề xuất"
        );

        btnRejectReschedule = new MaterialButton(
                this,
                null,
                com.google.android.material.R.attr.materialButtonOutlinedStyle
        );

        btnRejectReschedule.setText(
                "Từ chối đề xuất"
        );

        btnRejectReschedule.setAllCaps(false);
        btnRejectReschedule.setEnabled(false);

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        dp(52)
                );

        params.topMargin = dp(8);

        LinearLayout parent =
                (LinearLayout) btnConfirmReschedule.getParent();

        parent.addView(
                btnRejectReschedule,
                parent.indexOfChild(btnConfirmReschedule) + 1,
                params
        );

        updateActions();
    }

    private void replaceStaticText(View view) {
        if (view instanceof TextView) {
            TextView textView = (TextView) view;

            String text = textView
                    .getText()
                    .toString()
                    .trim();

            if (text.equals("Thay đổi thời gian hẹn")) {
                textView.setText(
                        "Phản hồi đề xuất đổi lịch"
                );

            } else if (text.startsWith(
                    "Vui lòng chọn ngày và giờ mới"
            )) {
                textView.setText(
                        "Barber đã đề xuất thời gian mới. "
                                + "Bạn có quyền chấp nhận hoặc từ chối."
                );

            } else if (text.equals("CHỌN NGÀY HẸN MỚI")) {
                textView.setText(
                        "NGÀY BARBER ĐỀ XUẤT"
                );

            } else if (text.equals("CHỌN GIỜ HẸN MỚI")) {
                textView.setText(
                        "GIỜ BARBER ĐỀ XUẤT"
                );

            } else if (text.startsWith(
                    "Chỉ được chọn ngày hôm nay"
            )) {
                textView.setText(
                        "Thời gian đề xuất do Barber gửi "
                                + "và không thể sửa tại đây."
                );

            } else if (text.startsWith(
                    "Buổi sáng: 08:00"
            )) {
                textView.setVisibility(View.GONE);

            } else if (text.equals("THỜI GIAN HIỆN TẠI")) {
                textView.setText(
                        "THỜI GIAN BOOKING TRÊN HỆ THỐNG"
                );
            }
        }

        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;

            for (int i = 0; i < group.getChildCount(); i++) {
                replaceStaticText(
                        group.getChildAt(i)
                );
            }
        }
    }

    private int dp(int value) {
        return (int) (
                value * getResources()
                        .getDisplayMetrics()
                        .density + 0.5f
        );
    }

    private void setupListeners() {
        toolbarCustomerRescheduleBooking
                .setNavigationOnClickListener(
                        v -> handleBack()
                );

        btnConfirmReschedule.setOnClickListener(
                v -> {
                    if (resultUncertain) {
                        loadReschedule();
                    } else {
                        confirmDecision("ACCEPTED");
                    }
                }
        );

        btnRejectReschedule.setOnClickListener(
                v -> confirmDecision("REJECTED")
        );

        layoutCustomerRescheduleError.setOnClickListener(
                v -> {
                    if (!isLoading && !isSubmitting) {
                        loadReschedule();
                    }
                }
        );

        getOnBackPressedDispatcher().addCallback(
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
        if (isSubmitting) {
            showToast(
                    "Đang gửi phản hồi. Vui lòng kiểm tra "
                            + "kết quả trước khi rời màn hình."
            );
            return;
        }

        if (resultUncertain) {
            new MaterialAlertDialogBuilder(this)
                    .setTitle("Chưa xác định kết quả")
                    .setMessage(
                            "Phản hồi có thể đã được Backend xử lý. "
                                    + "Hãy kiểm tra lại trước khi thao tác "
                                    + "trên đề xuất này."
                    )
                    .setNegativeButton(
                            "Ở lại",
                            (dialog, which) -> dialog.dismiss()
                    )
                    .setPositiveButton(
                            "Rời màn hình",
                            (dialog, which) -> finish()
                    )
                    .show();

            return;
        }

        finish();
    }

    private void loadReschedule() {
        if (!ensureCustomerSession() || isSubmitting) {
            return;
        }

        if ((!isValidUuid(bookingIdFromIntent)
                && !isValidUuid(requestIdFromIntent))
                || (bookingIdFromIntent != null
                && !isValidUuid(bookingIdFromIntent))
                || (requestIdFromIntent != null
                && !isValidUuid(requestIdFromIntent))) {

            showError(
                    "Mã Booking hoặc mã đề xuất đổi lịch không hợp lệ."
            );
            return;
        }

        final String customerId = normalize(
                sessionManager.getUserId()
        );

        if (!isValidUuid(customerId)) {
            showError(
                    "Không xác định được tài khoản Customer."
            );
            return;
        }

        final int version = ++loadVersion;

        if (requestListCall != null) {
            requestListCall.cancel();
        }

        if (bookingCall != null) {
            bookingCall.cancel();
        }

        currentRequest = null;
        currentBooking = null;
        isLoading = true;

        showLoading();

        try {
            RescheduleApi api = RetrofitClient
                    .getAuthenticatedInstance(this)
                    .create(RescheduleApi.class);

            requestListCall = api.getMyRequests();

            requestListCall.enqueue(
                    new Callback<ApiResponse<List<RescheduleRequest>>>() {

                        @Override
                        public void onResponse(
                                @NonNull Call<ApiResponse<List<RescheduleRequest>>> call,
                                @NonNull Response<ApiResponse<List<RescheduleRequest>>> response
                        ) {
                            if (!isCurrentLoad(
                                    version,
                                    customerId
                            )) {
                                return;
                            }

                            ApiResponse<List<RescheduleRequest>> body =
                                    response.body();

                            if (!response.isSuccessful()) {
                                showError(
                                        getHttpError(response.code())
                                );
                                return;
                            }

                            if (body == null
                                    || !body.isSuccess()
                                    || body.getData() == null) {
                                showError(
                                        "Backend trả về danh sách đề xuất không hợp lệ."
                                );
                                return;
                            }

                            RescheduleRequest selected = selectRequest(
                                    body.getData(),
                                    customerId
                            );

                            if (selected == null) {
                                showError(
                                        "Chưa có đề xuất đổi lịch của Barber "
                                                + "cho lịch hẹn này. Chạm để tải lại."
                                );
                                return;
                            }

                            currentRequest = selected;

                            loadBooking(
                                    version,
                                    customerId,
                                    selected.bookingId
                            );
                        }

                        @Override
                        public void onFailure(
                                @NonNull Call<ApiResponse<List<RescheduleRequest>>> call,
                                @NonNull Throwable throwable
                        ) {
                            if (isCurrentLoad(version, customerId)
                                    && !call.isCanceled()) {
                                showError(
                                        "Không thể kết nối để lấy đề xuất "
                                                + "đổi lịch. Chạm để thử lại."
                                );
                            }
                        }
                    }
            );

        } catch (RuntimeException exception) {
            if (isCurrentLoad(version, customerId)) {
                showError(
                        "Không thể khởi tạo yêu cầu tải đề xuất đổi lịch."
                );
            }
        }
    }

    @Nullable
    private RescheduleRequest selectRequest(
            @NonNull List<RescheduleRequest> requests,
            @NonNull String customerId
    ) {
        RescheduleRequest latest = null;

        for (RescheduleRequest request : requests) {
            if (!isValidRequest(request, customerId)) {
                continue;
            }

            if (isValidUuid(requestIdFromIntent)
                    && !requestIdFromIntent.equalsIgnoreCase(
                    request.id
            )) {
                continue;
            }

            if (isValidUuid(bookingIdFromIntent)
                    && !bookingIdFromIntent.equalsIgnoreCase(
                    request.bookingId
            )) {
                continue;
            }

            if (latest == null) {
                latest = request;
            }

            if ("PENDING".equals(request.status)) {
                return request;
            }
        }

        return latest;
    }

    private boolean isValidRequest(
            @Nullable RescheduleRequest request,
            @NonNull String customerId
    ) {
        return request != null
                && isValidUuid(request.id)
                && isValidUuid(request.bookingId)
                && isValidUuid(request.customerId)
                && isValidUuid(request.barberId)
                && customerId.equalsIgnoreCase(
                request.customerId
        )
                && parseIsoDate(request.originalStartAt) != null
                && parseIsoDate(request.originalEndAt) != null
                && parseIsoDate(request.proposedStartAt) != null
                && parseIsoDate(request.proposedEndAt) != null
                && parseIsoDate(request.originalEndAt).after(
                parseIsoDate(request.originalStartAt)
        )
                && parseIsoDate(request.proposedEndAt).after(
                parseIsoDate(request.proposedStartAt)
        )
                && isKnownRequestStatus(request.status);
    }

    private void loadBooking(
            int version,
            @NonNull String customerId,
            @NonNull String bookingId
    ) {
        try {
            RescheduleApi api = RetrofitClient
                    .getAuthenticatedInstance(this)
                    .create(RescheduleApi.class);

            bookingCall = api.getMyBooking(bookingId);

            bookingCall.enqueue(
                    new Callback<ApiResponse<BookingResponse>>() {

                        @Override
                        public void onResponse(
                                @NonNull Call<ApiResponse<BookingResponse>> call,
                                @NonNull Response<ApiResponse<BookingResponse>> response
                        ) {
                            if (!isCurrentLoad(version, customerId)) {
                                return;
                            }

                            ApiResponse<BookingResponse> body =
                                    response.body();

                            if (!response.isSuccessful()) {
                                showError(
                                        getHttpError(response.code())
                                );
                                return;
                            }

                            if (body == null
                                    || !body.isSuccess()
                                    || !isValidBooking(
                                    body.getData(),
                                    customerId,
                                    bookingId
                            )) {
                                showError(
                                        "Thông tin Booking của đề xuất không hợp lệ."
                                );
                                return;
                            }

                            currentBooking = body.getData();
                            isLoading = false;

                            displayData();
                            loadNames(version, customerId);
                        }

                        @Override
                        public void onFailure(
                                @NonNull Call<ApiResponse<BookingResponse>> call,
                                @NonNull Throwable throwable
                        ) {
                            if (isCurrentLoad(version, customerId)
                                    && !call.isCanceled()) {
                                showError(
                                        "Không thể tải Booking để đối chiếu "
                                                + "đề xuất. Chạm để thử lại."
                                );
                            }
                        }
                    }
            );

        } catch (RuntimeException exception) {
            if (isCurrentLoad(version, customerId)) {
                showError(
                        "Không thể khởi tạo yêu cầu xem Booking."
                );
            }
        }
    }

    private boolean isValidBooking(
            @Nullable BookingResponse booking,
            @NonNull String customerId,
            @NonNull String bookingId
    ) {
        if (booking == null
                || !bookingId.equalsIgnoreCase(booking.id)
                || !customerId.equalsIgnoreCase(
                booking.customerId
        )
                || !isValidUuid(booking.branchId)
                || !isValidUuid(booking.serviceId)
                || !isValidUuid(booking.barberId)
                || !booking.barberId.equalsIgnoreCase(
                currentRequest.barberId
        )
                || !isKnownBookingStatus(booking.status)) {
            return false;
        }

        Date start = parseIsoDate(booking.startAt);
        Date end = parseIsoDate(booking.endAt);

        return start != null
                && end != null
                && end.after(start);
    }

    private void displayData() {
        RescheduleRequest request = currentRequest;
        BookingResponse booking = currentBooking;

        if (request == null || booking == null) {
            return;
        }

        txtRescheduleBookingCode.setText(
                booking.id
        );

        txtRescheduleBookingStatus.setText(
                getBookingStatusLabel(booking.status)
        );

        txtRescheduleBranchName.setText(
                "Chi nhánh (" + booking.branchId + ")"
        );

        txtRescheduleServiceName.setText(
                "Dịch vụ (" + booking.serviceId + ")"
        );

        txtRescheduleBarberName.setText(
                "Barber (" + booking.barberId + ")"
        );

        Date start = parseIsoDate(booking.startAt);
        Date end = parseIsoDate(booking.endAt);

        long duration = start != null && end != null
                ? (end.getTime() - start.getTime()) / 60000L
                : 0;

        txtRescheduleDuration.setText(
                duration > 0
                        ? duration + " phút"
                        : "-- phút"
        );

        txtRescheduleCurrentDate.setText(
                formatDate(
                        start,
                        "EEEE, dd/MM/yyyy"
                )
        );

        txtRescheduleCurrentTime.setText(
                formatDate(
                        start,
                        "HH:mm"
                )
        );

        txtRescheduleSelectedDate.setText(
                formatDate(
                        parseIsoDate(request.proposedStartAt),
                        "EEEE, dd/MM/yyyy"
                )
        );

        txtRescheduleSelectedTime.setText(
                "Giờ Barber đề xuất: "
                        + formatDate(
                        parseIsoDate(request.proposedStartAt),
                        "HH:mm"
                )
                        + " – "
                        + formatDate(
                        parseIsoDate(request.proposedEndAt),
                        "HH:mm"
                )
        );

        txtRescheduleTimeHint.setText(
                "Trạng thái đề xuất: "
                        + getRequestStatusLabel(request.status)
        );

        txtRescheduleNotice.setText(
                (isBlank(request.reason)
                        ? "Barber chưa cung cấp lý do đổi lịch."
                        : "Lý do từ Barber: "
                          + request.reason.trim())
                        + "\nChi nhánh, Barber và dịch vụ không đổi. "
                        + "Chỉ Backend được cập nhật thời gian "
                        + "Booking sau khi bạn chấp nhận."
        );

        progressCustomerRescheduleBooking.setVisibility(
                View.GONE
        );

        layoutCustomerRescheduleError.setVisibility(
                View.GONE
        );

        scrollCustomerRescheduleBooking.setVisibility(
                View.VISIBLE
        );

        if (resultUncertain
                && request.id.equalsIgnoreCase(
                uncertainRequestId
        )) {

            if (uncertainDecision != null
                    && uncertainDecision.equals(
                    request.status
            )) {

                resultUncertain = false;

                showToast(
                        "Backend đã ghi nhận quyết định: "
                                + getRequestStatusLabel(
                                request.status
                        )
                );

            } else if (!"PENDING".equals(request.status)) {
                resultUncertain = false;
            }
        }

        updateActions();
    }

    private void loadNames(
            int version,
            @NonNull String customerId
    ) {
        if (currentBooking == null) {
            return;
        }

        final String branchId = currentBooking.branchId;
        final String serviceId = currentBooking.serviceId;
        final String barberId = currentBooking.barberId;

        BranchRepository.getPublicBranchById(
                branchId,
                new BranchRepository.PublicBranchCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull BranchResponse branch
                    ) {
                        if (isCurrentLoad(version, customerId)
                                && branchId.equalsIgnoreCase(
                                branch.getId()
                        )
                                && !isBlank(branch.getName())) {

                            txtRescheduleBranchName.setText(
                                    branch.getName()
                            );
                        }
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                    }
                }
        );

        ServiceRepository.getPublicServiceById(
                serviceId,
                new ServiceRepository.PublicServiceCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull ServiceResponse service
                    ) {
                        if (isCurrentLoad(version, customerId)
                                && serviceId.equalsIgnoreCase(
                                service.getId()
                        )
                                && !isBlank(service.getName())) {

                            txtRescheduleServiceName.setText(
                                    service.getName()
                            );
                        }
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                    }
                }
        );

        BarberRepository.getPublicBarberById(
                barberId,
                new BarberRepository.PublicBarberCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull BarberResponse barber
                    ) {
                        if (isCurrentLoad(version, customerId)
                                && barberId.equalsIgnoreCase(
                                barber.getId()
                        )
                                && !isBlank(barber.getName())) {

                            txtRescheduleBarberName.setText(
                                    barber.getName()
                            );
                        }
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                    }
                }
        );
    }

    private boolean canReject() {
        return currentRequest != null
                && currentBooking != null
                && !isLoading
                && !isSubmitting
                && !resultUncertain
                && "PENDING".equals(currentRequest.status)
                && "CONFIRMED".equals(currentBooking.status);
    }

    private boolean canAccept() {
        if (!canReject()) {
            return false;
        }

        Date currentStart = parseIsoDate(
                currentBooking.startAt
        );

        Date originalStart = parseIsoDate(
                currentRequest.originalStartAt
        );

        Date originalEnd = parseIsoDate(
                currentRequest.originalEndAt
        );

        Date currentEnd = parseIsoDate(
                currentBooking.endAt
        );

        Date proposedStart = parseIsoDate(
                currentRequest.proposedStartAt
        );

        return currentStart != null
                && originalStart != null
                && originalEnd != null
                && currentEnd != null
                && proposedStart != null
                && currentStart.getTime()
                == originalStart.getTime()
                && currentEnd.getTime()
                == originalEnd.getTime()
                && currentStart.after(new Date())
                && proposedStart.after(new Date());
    }

    private void updateActions() {
        if (btnConfirmReschedule == null
                || btnRejectReschedule == null) {
            return;
        }

        btnConfirmReschedule.setEnabled(false);
        btnRejectReschedule.setEnabled(false);
        btnRejectReschedule.setVisibility(View.GONE);

        if (isLoading) {
            btnConfirmReschedule.setText(
                    "Đang tải đề xuất..."
            );

            txtRescheduleConfirmationStatus.setText(
                    "Đang lấy thông tin từ Backend."
            );
            return;
        }

        if (isSubmitting) {
            btnConfirmReschedule.setText(
                    "Đang gửi quyết định..."
            );

            txtRescheduleConfirmationStatus.setText(
                    "Backend đang xử lý. Không gửi yêu cầu thứ hai."
            );
            return;
        }

        if (resultUncertain) {
            btnConfirmReschedule.setText(
                    "Kiểm tra lại kết quả"
            );

            btnConfirmReschedule.setEnabled(true);

            txtRescheduleConfirmationStatus.setText(
                    "Kết quả gửi quyết định chưa rõ. "
                            + "Chỉ kiểm tra lại, không gửi trùng."
            );
            return;
        }

        if (currentRequest == null
                || currentBooking == null) {

            btnConfirmReschedule.setText(
                    "Chưa có đề xuất"
            );

            txtRescheduleConfirmationStatus.setText(
                    "Không có đề xuất hợp lệ để phản hồi."
            );
            return;
        }

        if (!"PENDING".equals(currentRequest.status)) {
            btnConfirmReschedule.setText(
                    "Đã xử lý đề xuất"
            );

            txtRescheduleConfirmationStatus.setText(
                    "Đề xuất đã ở trạng thái: "
                            + getRequestStatusLabel(
                            currentRequest.status
                    )
            );
            return;
        }

        btnConfirmReschedule.setText(
                "Chấp nhận đề xuất"
        );

        btnConfirmReschedule.setEnabled(
                canAccept()
        );

        btnRejectReschedule.setVisibility(
                View.VISIBLE
        );

        btnRejectReschedule.setEnabled(
                canReject()
        );

        if (canAccept()) {
            txtRescheduleConfirmationStatus.setText(
                    "Bạn có thể chấp nhận hoặc từ chối "
                            + "thời gian Barber đề xuất."
            );

        } else if (canReject()) {
            txtRescheduleConfirmationStatus.setText(
                    "Thời gian đề xuất không còn phù hợp "
                            + "hoặc Booking đã thay đổi. "
                            + "Bạn vẫn có thể từ chối."
            );

        } else {
            txtRescheduleConfirmationStatus.setText(
                    "Booking không còn ở trạng thái "
                            + "cho phép xử lý đề xuất."
            );
        }
    }

    private void confirmDecision(
            @NonNull String decision
    ) {
        boolean permitted = "ACCEPTED".equals(decision)
                ? canAccept()
                : canReject();

        if (!permitted || !ensureCustomerSession()) {
            showToast(
                    "Đề xuất hiện không còn đủ điều kiện "
                            + "cho thao tác này."
            );
            return;
        }

        boolean accept = "ACCEPTED".equals(
                decision
        );

        String message =
                (accept
                        ? "Bạn đồng ý chuyển Booking sang:\n"
                        : "Bạn muốn giữ nguyên giờ Booking và từ chối:\n")
                        + formatDate(
                        parseIsoDate(
                                currentRequest.proposedStartAt
                        ),
                        "dd/MM/yyyy HH:mm"
                )
                        + "?\n\n"
                        + (accept
                        ? "Backend sẽ kiểm tra giờ trống "
                          + "một lần nữa trước khi cập nhật."
                        : "Barber sẽ được thông báo "
                          + "về quyết định từ chối.");

        new MaterialAlertDialogBuilder(this)
                .setTitle(
                        accept
                                ? "Chấp nhận đổi lịch"
                                : "Từ chối đổi lịch"
                )
                .setMessage(message)
                .setNegativeButton(
                        "Quay lại",
                        (dialog, which) -> dialog.dismiss()
                )
                .setPositiveButton(
                        accept
                                ? "Chấp nhận"
                                : "Từ chối",
                        (dialog, which) ->
                                sendDecision(decision)
                )
                .show();
    }

    private void sendDecision(
            @NonNull String decision
    ) {
        if (isSubmitting
                || resultUncertain
                || currentRequest == null) {
            return;
        }

        if ("ACCEPTED".equals(decision)
                ? !canAccept()
                : !canReject()) {
            return;
        }

        final String customerId =
                sessionManager.getUserId();

        final String requestId =
                currentRequest.id;

        final int version =
                ++decisionVersion;

        isSubmitting = true;
        uncertainDecision = decision;
        uncertainRequestId = requestId;

        updateActions();

        try {
            RescheduleApi api = RetrofitClient
                    .getAuthenticatedInstance(this)
                    .create(RescheduleApi.class);

            decisionCall = api.decide(
                    requestId,
                    new DecisionPayload(decision)
            );

            decisionCall.enqueue(
                    new Callback<ApiResponse<DecisionResponse>>() {

                        @Override
                        public void onResponse(
                                @NonNull Call<ApiResponse<DecisionResponse>> call,
                                @NonNull Response<ApiResponse<DecisionResponse>> response
                        ) {
                            if (!isCurrentDecision(
                                    version,
                                    customerId
                            )) {
                                return;
                            }

                            isSubmitting = false;

                            ApiResponse<DecisionResponse> body =
                                    response.body();

                            boolean confirmed =
                                    response.isSuccessful()
                                            && body != null
                                            && body.isSuccess()
                                            && body.getData() != null
                                            && body.getData().request != null
                                            && requestId.equalsIgnoreCase(
                                            body.getData().request.id
                                    )
                                            && decision.equals(
                                            body.getData().request.status
                                    );

                            resultUncertain = !confirmed;

                            if (confirmed) {
                                showToast(
                                        "Đã "
                                                + ("ACCEPTED".equals(decision)
                                                ? "chấp nhận"
                                                : "từ chối")
                                                + " đề xuất đổi lịch."
                                );
                            } else {
                                showToast(
                                        "Chưa xác minh được quyết định. "
                                                + "Đang đọc lại Backend."
                                );
                            }

                            loadReschedule();
                        }

                        @Override
                        public void onFailure(
                                @NonNull Call<ApiResponse<DecisionResponse>> call,
                                @NonNull Throwable throwable
                        ) {
                            if (!isCurrentDecision(
                                    version,
                                    customerId
                            )) {
                                return;
                            }

                            isSubmitting = false;
                            resultUncertain = true;

                            showToast(
                                    "Kết nối gián đoạn. Đang kiểm tra "
                                            + "trạng thái đề xuất."
                            );

                            loadReschedule();
                        }
                    }
            );

        } catch (RuntimeException exception) {
            if (isCurrentDecision(
                    version,
                    customerId
            )) {
                isSubmitting = false;
                resultUncertain = true;

                loadReschedule();
            }
        }
    }

    private boolean isCurrentLoad(
            int version,
            @NonNull String customerId
    ) {
        return version == loadVersion
                && !isFinishing()
                && !isDestroyed()
                && !isRedirectingToLogin
                && sessionManager.isCustomer()
                && sessionManager.hasAuthenticatedSession()
                && customerId.equalsIgnoreCase(
                sessionManager.getUserId()
        );
    }

    private boolean isCurrentDecision(
            int version,
            @NonNull String customerId
    ) {
        return version == decisionVersion
                && isSubmitting
                && !isFinishing()
                && !isDestroyed()
                && !isRedirectingToLogin
                && sessionManager.isCustomer()
                && sessionManager.hasAuthenticatedSession()
                && customerId.equalsIgnoreCase(
                sessionManager.getUserId()
        );
    }

    private void showLoading() {
        scrollCustomerRescheduleBooking.setVisibility(
                View.GONE
        );

        layoutCustomerRescheduleError.setVisibility(
                View.GONE
        );

        progressCustomerRescheduleBooking.setVisibility(
                View.VISIBLE
        );

        updateActions();
    }

    private void showError(
            @NonNull String message
    ) {
        isLoading = false;

        progressCustomerRescheduleBooking.setVisibility(
                View.GONE
        );

        scrollCustomerRescheduleBooking.setVisibility(
                View.GONE
        );

        layoutCustomerRescheduleError.setVisibility(
                View.VISIBLE
        );

        txtCustomerRescheduleError.setText(
                message + "\nChạm để tải lại."
        );

        updateActions();
    }

    private boolean isKnownBookingStatus(
            @Nullable String status
    ) {
        return "PENDING".equals(status)
                || "CONFIRMED".equals(status)
                || "IN_PROGRESS".equals(status)
                || "COMPLETED".equals(status)
                || "CANCELLED".equals(status);
    }

    private boolean isKnownRequestStatus(
            @Nullable String status
    ) {
        return "PENDING".equals(status)
                || "ACCEPTED".equals(status)
                || "REJECTED".equals(status)
                || "CANCELLED".equals(status);
    }

    @NonNull
    private String getBookingStatusLabel(
            @Nullable String status
    ) {
        if ("PENDING".equals(status)) {
            return "Chờ xác nhận";
        }

        if ("CONFIRMED".equals(status)) {
            return "Đã xác nhận";
        }

        if ("IN_PROGRESS".equals(status)) {
            return "Đang thực hiện";
        }

        if ("COMPLETED".equals(status)) {
            return "Đã hoàn thành";
        }

        if ("CANCELLED".equals(status)) {
            return "Đã hủy";
        }

        return "Không xác định";
    }

    @NonNull
    private String getRequestStatusLabel(
            @Nullable String status
    ) {
        if ("PENDING".equals(status)) {
            return "Chờ Customer quyết định";
        }

        if ("ACCEPTED".equals(status)) {
            return "Đã chấp nhận";
        }

        if ("REJECTED".equals(status)) {
            return "Đã từ chối";
        }

        if ("CANCELLED".equals(status)) {
            return "Đã hủy đề xuất";
        }

        return "Không xác định";
    }

    @Nullable
    private Date parseIsoDate(
            @Nullable String value
    ) {
        if (isBlank(value)) {
            return null;
        }

        String[] patterns = {
                "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
                "yyyy-MM-dd'T'HH:mm:ssXXX",
                "yyyy-MM-dd'T'HH:mm:ss.SSSX",
                "yyyy-MM-dd'T'HH:mm:ssX"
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

            Date parsed = formatter.parse(
                    value,
                    position
            );

            if (parsed != null
                    && position.getIndex() == value.length()) {
                return parsed;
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
            return "--";
        }

        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        pattern,
                        VIETNAMESE
                );

        formatter.setTimeZone(
                VIETNAM_TIMEZONE
        );

        return formatter.format(date);
    }

    @NonNull
    private String getHttpError(
            int code
    ) {
        if (code == 400) {
            return "Dữ liệu phản hồi không hợp lệ.";
        }

        if (code == 401) {
            return "Phiên đăng nhập đã hết hạn.";
        }

        if (code == 403) {
            return "Tài khoản không có quyền phản hồi đề xuất.";
        }

        if (code == 404) {
            return "Không tìm thấy đề xuất hoặc Booking của bạn.";
        }

        if (code == 409) {
            return "Đề xuất đã thay đổi hoặc giờ đề xuất "
                    + "không còn khả dụng.";
        }

        if (code >= 500) {
            return "Máy chủ đang gặp sự cố.";
        }

        return "Không thể xử lý yêu cầu (HTTP "
                + code
                + ").";
    }

    @Nullable
    private String normalize(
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

    private boolean isValidUuid(
            @Nullable String value
    ) {
        return value != null
                && UUID_PATTERN.matcher(
                value.trim()
        ).matches();
    }

    private boolean ensureCustomerSession() {
        if (sessionManager.isCustomer()
                && sessionManager.hasAuthenticatedSession()) {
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

    private void showToast(
            @NonNull String message
    ) {
        Toast.makeText(
                this,
                message,
                Toast.LENGTH_SHORT
        ).show();
    }
}
