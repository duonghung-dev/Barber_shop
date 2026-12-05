
package com.example.barber_shop.ui.customer.booking;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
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
import com.example.barber_shop.data.remote.dto.response.SalonSettingsResponse;
import com.example.barber_shop.data.repository.BarberRepository;
import com.example.barber_shop.data.repository.BranchRepository;
import com.example.barber_shop.data.repository.ServiceRepository;
import com.example.barber_shop.data.repository.SalonSettingsRemoteRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.example.barber_shop.ui.customer.review.CustomerReviewActivity;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.gson.annotations.SerializedName;

import java.text.NumberFormat;
import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.regex.Pattern;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.PATCH;
import retrofit2.http.Path;

public class CustomerBookingDetailActivity extends AppCompatActivity {

    public static final String EXTRA_BOOKING_CODE =
            "extra_booking_code";

    private static final Pattern UUID_PATTERN = Pattern.compile(
            "^[0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}$"
    );

    private static final Locale VIETNAMESE =
            new Locale("vi", "VN");

    private static final TimeZone VIETNAM_TIMEZONE =
            TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    private MaterialToolbar toolbarCustomerBookingDetail;
    private ScrollView scrollCustomerBookingDetail;

    private TextView txtDetailBookingCode;
    private TextView txtDetailBookingStatus;
    private TextView txtDetailBranchName;
    private TextView txtDetailServiceName;
    private TextView txtDetailBarberName;
    private TextView txtDetailBookingDate;
    private TextView txtDetailBookingTime;
    private TextView txtDetailDuration;
    private TextView txtDetailTotalPrice;
    private TextView txtDetailNotice;

    private ProgressBar progressCustomerBookingDetail;

    private LinearLayout layoutCustomerBookingDetailError;
    private TextView txtCustomerBookingDetailError;

    private MaterialButton btnDetailCopyCode;
    private MaterialButton btnDetailCancelBooking;
    private MaterialButton btnDetailReviewBooking;
    private MaterialButton btnDetailBackToList;

    private SessionManager sessionManager;

    private String currentBookingCode;
    private BookingDetailResponse currentBooking;

    private boolean hasReview;
    private boolean isLoading;
    private boolean isCancelling;
    private boolean isRedirectingToLogin;

    private int loadRequestVersion;
    private int cancelRequestVersion;

    private Call<ApiResponse<BookingDetailResponse>> detailCall;
    private Call<ApiResponse<BookingDetailResponse>> cancelCall;
    private Call<ApiResponse<List<ReviewSummary>>> reviewCall;
    private Call<ApiResponse<SalonSettingsResponse>> salonSettingsCall;

    private AlertDialog cancelConfirmationDialog;


    // =================================================
    // API INTERFACE
    // =================================================

    private interface BookingDetailApi {

        @GET("bookings/me/{id}")
        Call<ApiResponse<BookingDetailResponse>> getDetail(
                @Path("id") String bookingId
        );

        @PATCH("bookings/me/{id}/cancel")
        Call<ApiResponse<BookingDetailResponse>> cancel(
                @Path("id") String bookingId,
                @Body Map<String, String> body
        );

        @GET("reviews/me")
        Call<ApiResponse<List<ReviewSummary>>> getMyReviews();
    }


    // =================================================
    // RESPONSE MODELS
    // =================================================

    private static final class BookingDetailResponse {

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

        @SerializedName("startAt")
        private String startAt;

        @SerializedName("endAt")
        private String endAt;

        @SerializedName("status")
        private String status;

        @SerializedName("finalPrice")
        private long finalPrice;
    }

    private static final class ReviewSummary {

        @SerializedName("bookingId")
        private String bookingId;
    }


    // =================================================
    // ACTIVITY LIFECYCLE
    // =================================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);

        if (!ensureCustomerSession()) {
            return;
        }

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_customer_booking_detail
        );

        setupWindowInsets();
        initViews();
        setupListeners();

        currentBookingCode = normalizeValue(
                getIntent().getStringExtra(EXTRA_BOOKING_CODE)
        );

        if (!isValidUuid(currentBookingCode)) {
            showLoadError(
                    "Mã lịch hẹn không đúng định dạng UUID."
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

        if (!isCancelling && isValidUuid(currentBookingCode)) {
            loadBookingDetail();
        }
    }

    @Override
    protected void onDestroy() {

        loadRequestVersion++;
        cancelRequestVersion++;

        dismissCancelConfirmation();

        if (detailCall != null) {
            detailCall.cancel();
        }

        if (cancelCall != null) {
            cancelCall.cancel();
        }

        if (reviewCall != null) {
            reviewCall.cancel();
        }

        super.onDestroy();
    }


    // =================================================
    // WINDOW INSETS
    // =================================================

    private void setupWindowInsets() {

        View root = findViewById(
                R.id.customerBookingDetailRoot
        );

        int left = root.getPaddingLeft();
        int top = root.getPaddingTop();
        int right = root.getPaddingRight();
        int bottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (view, windowInsets) -> {

                    Insets insets = windowInsets.getInsets(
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


    // =================================================
    // INITIALIZE VIEWS
    // =================================================

    private void initViews() {

        toolbarCustomerBookingDetail = findViewById(
                R.id.toolbarCustomerBookingDetail
        );

        scrollCustomerBookingDetail = findViewById(
                R.id.scrollCustomerBookingDetail
        );

        txtDetailBookingCode = findViewById(
                R.id.txtDetailBookingCode
        );

        txtDetailBookingStatus = findViewById(
                R.id.txtDetailBookingStatus
        );

        txtDetailBranchName = findViewById(
                R.id.txtDetailBranchName
        );

        txtDetailServiceName = findViewById(
                R.id.txtDetailServiceName
        );

        txtDetailBarberName = findViewById(
                R.id.txtDetailBarberName
        );

        txtDetailBookingDate = findViewById(
                R.id.txtDetailBookingDate
        );

        txtDetailBookingTime = findViewById(
                R.id.txtDetailBookingTime
        );

        txtDetailDuration = findViewById(
                R.id.txtDetailDuration
        );

        txtDetailTotalPrice = findViewById(
                R.id.txtDetailTotalPrice
        );

        txtDetailNotice = findViewById(
                R.id.txtDetailNotice
        );

        progressCustomerBookingDetail = findViewById(
                R.id.progressCustomerBookingDetail
        );

        layoutCustomerBookingDetailError = findViewById(
                R.id.layoutCustomerBookingDetailError
        );

        txtCustomerBookingDetailError = findViewById(
                R.id.txtCustomerBookingDetailError
        );

        btnDetailCopyCode = findViewById(
                R.id.btnDetailCopyCode
        );

        btnDetailCancelBooking = findViewById(
                R.id.btnDetailCancelBooking
        );

        btnDetailReviewBooking = findViewById(
                R.id.btnDetailReviewBooking
        );

        btnDetailBackToList = findViewById(
                R.id.btnDetailBackToList
        );
    }


    // =================================================
    // SETUP LISTENERS
    // =================================================

    private void setupListeners() {

        toolbarCustomerBookingDetail.setNavigationOnClickListener(
                v -> goBack()
        );

        btnDetailCopyCode.setOnClickListener(
                v -> copyBookingCode()
        );

        btnDetailCancelBooking.setOnClickListener(
                v -> confirmCancelBooking()
        );

        btnDetailReviewBooking.setOnClickListener(
                v -> openReviewBooking()
        );

        btnDetailBackToList.setOnClickListener(
                v -> goBack()
        );

        layoutCustomerBookingDetailError.setOnClickListener(
                v -> {
                    if (!isLoading
                            && !isCancelling
                            && isValidUuid(currentBookingCode)) {
                        loadBookingDetail();
                    }
                }
        );

        getOnBackPressedDispatcher().addCallback(
                this,
                new OnBackPressedCallback(true) {

                    @Override
                    public void handleOnBackPressed() {
                        goBack();
                    }
                }
        );
    }

    private void goBack() {

        if (isCancelling) {

            showToast(
                    "Đang xử lý yêu cầu hủy lịch. Vui lòng kiểm tra kết quả."
            );

            return;
        }

        finish();
    }


    // =================================================
    // LOAD BOOKING DETAIL
    // =================================================

    private void loadBookingDetail() {

        if (!ensureCustomerSession()
                || !isValidUuid(currentBookingCode)) {
            return;
        }

        String customerId = normalizeValue(
                sessionManager.getUserId()
        );

        if (!isValidUuid(customerId)) {

            showLoadError(
                    "Không tìm thấy tài khoản Customer hợp lệ."
            );

            return;
        }

        dismissCancelConfirmation();

        final int version = ++loadRequestVersion;

        if (detailCall != null) {
            detailCall.cancel();
        }

        if (reviewCall != null) {
            reviewCall.cancel();
        }

        currentBooking = null;
        hasReview = false;
        isLoading = true;

        showLoading();

        try {

            BookingDetailApi api = RetrofitClient
                    .getAuthenticatedInstance(this)
                    .create(BookingDetailApi.class);

            detailCall = api.getDetail(currentBookingCode);

            detailCall.enqueue(
                    new Callback<ApiResponse<BookingDetailResponse>>() {

                        @Override
                        public void onResponse(
                                @NonNull Call<ApiResponse<BookingDetailResponse>> call,
                                @NonNull Response<ApiResponse<BookingDetailResponse>> response
                        ) {

                            if (!isCurrentRequest(version, customerId)) {
                                return;
                            }

                            ApiResponse<BookingDetailResponse> body =
                                    response.body();

                            if (!response.isSuccessful()) {

                                showLoadError(
                                        getHttpError(response.code())
                                );

                                return;
                            }

                            if (body == null
                                    || !body.isSuccess()
                                    || !isValidBooking(
                                    body.getData(),
                                    customerId
                            )) {

                                showLoadError(
                                        "Backend trả về thông tin Booking không hợp lệ."
                                );

                                return;
                            }

                            currentBooking = body.getData();
                            isLoading = false;

                            displayBookingInfo();

                            loadNames(version, customerId);

                            if ("COMPLETED".equalsIgnoreCase(
                                    currentBooking.status
                            )) {

                                loadReviewStatus(
                                        version,
                                        customerId
                                );
                            }
                        }

                        @Override
                        public void onFailure(
                                @NonNull Call<ApiResponse<BookingDetailResponse>> call,
                                @NonNull Throwable throwable
                        ) {

                            if (isCurrentRequest(version, customerId)
                                    && !call.isCanceled()) {

                                showLoadError(
                                        "Không thể kết nối để tải chi tiết lịch hẹn."
                                );
                            }
                        }
                    }
            );

        } catch (RuntimeException exception) {

            if (isCurrentRequest(version, customerId)) {

                showLoadError(
                        "Không thể khởi tạo yêu cầu lấy lịch hẹn."
                );
            }
        }
    }


    // =================================================
    // VALIDATE BOOKING
    // =================================================

    private boolean isValidBooking(
            @Nullable BookingDetailResponse booking,
            @NonNull String customerId
    ) {

        if (booking == null
                || !currentBookingCode.equalsIgnoreCase(booking.id)
                || !customerId.equalsIgnoreCase(booking.customerId)
                || !isValidUuid(booking.branchId)
                || !isValidUuid(booking.serviceId)
                || !isValidUuid(booking.barberId)
                || isBlank(booking.status)
                || booking.finalPrice < 0) {

            return false;
        }

        Date start = parseIsoDate(booking.startAt);
        Date end = parseIsoDate(booking.endAt);

        return start != null
                && end != null
                && end.after(start);
    }


    // =================================================
    // LOADING AND ERROR STATES
    // =================================================

    private void showLoading() {

        scrollCustomerBookingDetail.setVisibility(View.GONE);

        layoutCustomerBookingDetailError.setVisibility(View.GONE);

        progressCustomerBookingDetail.setVisibility(View.VISIBLE);

        btnDetailCopyCode.setEnabled(false);

        hideActionButtons();

        btnDetailBackToList.setEnabled(!isCancelling);
    }

    private void showLoadError(@NonNull String message) {

        currentBooking = null;
        hasReview = false;
        isLoading = false;

        progressCustomerBookingDetail.setVisibility(View.GONE);

        scrollCustomerBookingDetail.setVisibility(View.GONE);

        layoutCustomerBookingDetailError.setVisibility(View.VISIBLE);

        txtCustomerBookingDetailError.setText(
                isValidUuid(currentBookingCode)
                        ? message + "\nChạm để thử lại."
                        : message
        );

        btnDetailCopyCode.setEnabled(false);

        btnDetailBackToList.setEnabled(!isCancelling);

        hideActionButtons();
    }

    private void hideActionButtons() {

        btnDetailCancelBooking.setEnabled(false);

        btnDetailReviewBooking.setEnabled(false);

        btnDetailCancelBooking.setVisibility(View.GONE);

        btnDetailReviewBooking.setVisibility(View.GONE);
    }


    // =================================================
    // DISPLAY BOOKING INFORMATION
    // =================================================

    private void displayBookingInfo() {

        if (currentBooking == null) {
            return;
        }

        Date start = parseIsoDate(currentBooking.startAt);

        Date end = parseIsoDate(currentBooking.endAt);

        txtDetailBookingCode.setText(currentBooking.id);

        txtDetailBookingCode.setTextSize(16f);

        txtDetailBookingStatus.setText(
                getStatusDisplayName(currentBooking.status)
        );

        txtDetailBookingStatus.setTextColor(
                getBookingStatusColor(currentBooking.status)
        );

        txtDetailBranchName.setText(
                "Chi nhánh (" + currentBooking.branchId + ")"
        );

        txtDetailServiceName.setText(
                "Dịch vụ (" + currentBooking.serviceId + ")"
        );

        txtDetailBarberName.setText(
                "Barber (" + currentBooking.barberId + ")"
        );

        txtDetailBookingDate.setText(
                formatDate(start, "EEEE, dd/MM/yyyy")
        );

        txtDetailBookingTime.setText(
                formatDate(start, "HH:mm")
        );

        if (start != null && end != null) {

            long duration =
                    (end.getTime() - start.getTime()) / 60000L;

            txtDetailDuration.setText(
                    duration + " phút"
            );

        } else {

            txtDetailDuration.setText("-- phút");
        }

        txtDetailTotalPrice.setText(

                NumberFormat.getNumberInstance(VIETNAMESE)
                        .format(currentBooking.finalPrice) + " đ"
        );

        String notice =
                "Lịch hẹn được tải trực tiếp từ PostgreSQL. "
                        + "Trạng thái hiện tại: "
                        + getStatusDisplayName(currentBooking.status)
                        + ".";

        if (isActiveStatus(currentBooking.status)
                && !isBookingInFuture()) {

            notice += "\nLịch hẹn đã qua giờ bắt đầu nhưng trạng thái chưa được cập nhật.";
        }

        txtDetailNotice.setText(notice);

        progressCustomerBookingDetail.setVisibility(View.GONE);

        layoutCustomerBookingDetailError.setVisibility(View.GONE);

        scrollCustomerBookingDetail.setVisibility(View.VISIBLE);

        btnDetailCopyCode.setEnabled(true);

        btnDetailBackToList.setEnabled(!isCancelling);

        updateActionButtons();
    }


    // =================================================
    // LOAD BRANCH, SERVICE AND BARBER NAMES
    // =================================================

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

                        if (isCurrentRequest(version, customerId)
                                && branchId.equalsIgnoreCase(
                                branch.getId()
                        )
                                && !isBlank(branch.getName())) {

                            txtDetailBranchName.setText(
                                    branch.getName()
                            );
                        }
                    }

                    @Override
                    public void onError(@NonNull String message) {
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

                        if (isCurrentRequest(version, customerId)
                                && serviceId.equalsIgnoreCase(
                                service.getId()
                        )
                                && !isBlank(service.getName())) {

                            txtDetailServiceName.setText(
                                    service.getName()
                            );
                        }
                    }

                    @Override
                    public void onError(@NonNull String message) {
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

                        if (isCurrentRequest(version, customerId)
                                && barberId.equalsIgnoreCase(
                                barber.getId()
                        )
                                && !isBlank(barber.getName())) {

                            txtDetailBarberName.setText(
                                    barber.getName()
                            );
                        }
                    }

                    @Override
                    public void onError(@NonNull String message) {
                    }
                }
        );
    }


    // =================================================
    // LOAD REVIEW STATUS
    // =================================================

    private void loadReviewStatus(
            int version,
            @NonNull String customerId
    ) {

        if (reviewCall != null) {
            reviewCall.cancel();
        }

        try {

            BookingDetailApi api = RetrofitClient
                    .getAuthenticatedInstance(this)
                    .create(BookingDetailApi.class);

            reviewCall = api.getMyReviews();

            reviewCall.enqueue(
                    new Callback<ApiResponse<List<ReviewSummary>>>() {

                        @Override
                        public void onResponse(
                                @NonNull Call<ApiResponse<List<ReviewSummary>>> call,
                                @NonNull Response<ApiResponse<List<ReviewSummary>>> response
                        ) {

                            if (!isCurrentRequest(version, customerId)
                                    || currentBooking == null) {
                                return;
                            }

                            ApiResponse<List<ReviewSummary>> body =
                                    response.body();

                            if (response.isSuccessful()
                                    && body != null
                                    && body.isSuccess()
                                    && body.getData() != null) {

                                for (ReviewSummary review : body.getData()) {

                                    if (review != null
                                            && currentBooking.id.equalsIgnoreCase(
                                            review.bookingId
                                    )) {

                                        hasReview = true;

                                        break;
                                    }
                                }
                            }

                            updateActionButtons();
                        }

                        @Override
                        public void onFailure(
                                @NonNull Call<ApiResponse<List<ReviewSummary>>> call,
                                @NonNull Throwable throwable
                        ) {

                            if (isCurrentRequest(version, customerId)) {

                                updateActionButtons();
                            }
                        }
                    }
            );

        } catch (RuntimeException exception) {

            updateActionButtons();
        }
    }


    // =================================================
    // BOOKING CONDITIONS
    // =================================================

    private boolean isBookingInFuture() {

        Date start = currentBooking == null

                ? null

                : parseIsoDate(currentBooking.startAt);

        return start != null
                && start.getTime() > System.currentTimeMillis();
    }

    private boolean isActiveStatus(@Nullable String status) {

        return "PENDING".equalsIgnoreCase(status)
                || "CONFIRMED".equalsIgnoreCase(status);
    }

    private boolean canModifyBooking() {

        return currentBooking != null
                && !isLoading
                && !isCancelling
                && isActiveStatus(currentBooking.status)
                && isBookingInFuture()
                && sessionManager.isCustomer()
                && sessionManager.hasAuthenticatedSession()
                && currentBooking.customerId.equalsIgnoreCase(
                sessionManager.getUserId()
        );
    }


    // =================================================
    // UPDATE ACTION BUTTONS
    // =================================================

    private void updateActionButtons() {

        boolean canModify = canModifyBooking();

        btnDetailCancelBooking.setVisibility(
                canModify ? View.VISIBLE : View.GONE
        );

        btnDetailCancelBooking.setEnabled(canModify);


        boolean canReview = currentBooking != null
                && !isLoading
                && !isCancelling
                && sessionManager.isCustomer()
                && sessionManager.hasAuthenticatedSession()
                && "COMPLETED".equalsIgnoreCase(
                currentBooking.status
        );

        btnDetailReviewBooking.setVisibility(
                canReview ? View.VISIBLE : View.GONE
        );

        btnDetailReviewBooking.setEnabled(canReview);

        btnDetailReviewBooking.setText(
                hasReview
                        ? "Xem đánh giá"
                        : "Đánh giá dịch vụ"
        );
    }


    // =================================================
    // COPY BOOKING CODE
    // =================================================

    private void copyBookingCode() {

        if (currentBooking == null
                || !ensureCustomerSession()) {
            return;
        }

        ClipboardManager clipboard =
                (ClipboardManager) getSystemService(
                        Context.CLIPBOARD_SERVICE
                );

        if (clipboard == null) {

            showToast(
                    "Không thể sử dụng bộ nhớ tạm."
            );

            return;
        }

        clipboard.setPrimaryClip(

                ClipData.newPlainText(
                        "Mã lịch hẹn",
                        currentBooking.id
                )
        );

        showToast(
                "Đã sao chép mã lịch hẹn."
        );
    }


    // =================================================
    // OPEN REVIEW SCREEN
    // =================================================

    private void openReviewBooking() {

        if (isLoading
                || isCancelling
                || currentBooking == null
                || !ensureCustomerSession()) {
            return;
        }

        String customerId = normalizeValue(
                sessionManager.getUserId()
        );

        boolean canReview =
                customerId != null
                        && customerId.equalsIgnoreCase(
                        currentBooking.customerId
                )
                        && "COMPLETED".equalsIgnoreCase(
                        currentBooking.status
                )
                        && isValidUuid(currentBooking.id);

        if (!canReview) {

            updateActionButtons();

            showToast(
                    "Lịch hẹn chưa đủ điều kiện đánh giá."
            );

            return;
        }

        Intent intent = new Intent(
                this,
                CustomerReviewActivity.class
        );

        intent.putExtra(
                CustomerReviewActivity.EXTRA_BOOKING_CODE,
                currentBooking.id
        );

        startActivity(intent);
    }


    // =================================================
    // CONFIRM CANCELLATION
    // =================================================

    private void confirmCancelBooking() {

        if (!ensureCustomerSession() || !canModifyBooking()) {

            updateActionButtons();

            showToast(
                    "Lịch hẹn này hiện không thể hủy."
            );

            return;
        }

        if (cancelConfirmationDialog != null) {
            return;
        }

        final int version = loadRequestVersion;

        final String customerId =
                sessionManager.getUserId();

        final String bookingId =
                currentBooking.id;

        final String message =
                "Mã lịch hẹn: "
                        + bookingId
                        + "\n\nDịch vụ: "
                        + txtDetailServiceName.getText()
                        + "\nBarber: "
                        + txtDetailBarberName.getText()
                        + "\nNgày: "
                        + txtDetailBookingDate.getText()
                        + "\nGiờ: "
                        + txtDetailBookingTime.getText();

        AlertDialog dialog =
                new MaterialAlertDialogBuilder(this)

                        .setTitle("Xác nhận hủy lịch hẹn")

                        .setMessage(
                                buildCancelMessage(
                                        message,
                                        "Đang tải chính sách hủy lịch..."
                                )
                        )

                        .setNegativeButton(
                                "Giữ lịch",
                                (d, which) -> d.dismiss()
                        )

                        .setPositiveButton(
                                "Xác nhận hủy",
                                (d, which) -> {

                                    if (isCurrentRequest(
                                            version,
                                            customerId
                                    )
                                            && currentBooking != null
                                            && bookingId.equalsIgnoreCase(
                                            currentBooking.id
                                    )
                                            && canModifyBooking()) {

                                        performCancelBooking();

                                    } else {

                                        showToast(
                                                "Lịch hẹn không còn đủ điều kiện hủy."
                                        );
                                    }
                                }
                        )

                        .create();


        cancelConfirmationDialog = dialog;

        dialog.setOnDismissListener(d -> {

            if (cancelConfirmationDialog == dialog) {

                cancelConfirmationDialog = null;

                cancelSalonSettingsRequest();
            }
        });

        dialog.show();

        dialog.getButton(
                AlertDialog.BUTTON_POSITIVE
        ).setEnabled(false);


        salonSettingsCall =
                SalonSettingsRemoteRepository.getSalonSettings(

                        new SalonSettingsRemoteRepository
                                .SalonSettingsCallback() {

                            @Override
                            public void onSuccess(
                                    @NonNull SalonSettingsResponse settings
                            ) {

                                runOnUiThread(() ->
                                        updateCancellationPolicy(
                                                dialog,
                                                version,
                                                customerId,
                                                bookingId,
                                                message,
                                                settings.hasCancellationPolicy()
                                                        ? settings.getCancellationPolicy()
                                                        : "Salon chưa cập nhật chính sách hủy lịch."
                                        )
                                );
                            }

                            @Override
                            public void onError(
                                    @NonNull String error
                            ) {

                                runOnUiThread(() ->
                                        updateCancellationPolicy(
                                                dialog,
                                                version,
                                                customerId,
                                                bookingId,
                                                message,
                                                "Không thể tải chính sách hủy lịch từ hệ thống. "
                                                        + "Bạn vẫn có thể yêu cầu hủy nếu lịch hẹn còn đủ điều kiện."
                                        )
                                );
                            }
                        }
                );
    }


    // =================================================
    // CANCELLATION POLICY
    // =================================================

    private String buildCancelMessage(
            String bookingInfo,
            String policy
    ) {

        return bookingInfo
                + "\n\nChính sách hủy lịch:\n"
                + policy
                + "\n\nBạn có chắc chắn muốn hủy lịch hẹn này?";
    }

    private void updateCancellationPolicy(
            @NonNull AlertDialog dialog,
            int version,
            @NonNull String customerId,
            @NonNull String bookingId,
            @NonNull String message,
            @NonNull String policy
    ) {

        if (cancelConfirmationDialog != dialog
                || !dialog.isShowing()) {
            return;
        }

        if (!isCurrentRequest(version, customerId)
                || currentBooking == null
                || !bookingId.equalsIgnoreCase(currentBooking.id)) {

            dismissCancelConfirmation();

            return;
        }

        dialog.setMessage(
                buildCancelMessage(
                        message,
                        policy
                )
        );

        dialog.getButton(
                AlertDialog.BUTTON_POSITIVE
        ).setEnabled(
                canModifyBooking()
        );
    }

    private void cancelSalonSettingsRequest() {

        if (salonSettingsCall != null) {

            salonSettingsCall.cancel();

            salonSettingsCall = null;
        }
    }

    private void dismissCancelConfirmation() {

        AlertDialog dialog = cancelConfirmationDialog;

        cancelConfirmationDialog = null;

        cancelSalonSettingsRequest();

        if (dialog != null) {

            dialog.dismiss();
        }
    }


    // =================================================
    // CANCEL BOOKING VIA BACKEND
    // =================================================

    private void performCancelBooking() {

        if (!canModifyBooking()
                || !ensureCustomerSession()) {
            return;
        }

        final String customerId =
                sessionManager.getUserId();

        final String bookingId =
                currentBooking.id;

        final int version = ++cancelRequestVersion;

        isCancelling = true;
        isLoading = true;

        showLoading();

        try {

            BookingDetailApi api = RetrofitClient
                    .getAuthenticatedInstance(this)
                    .create(BookingDetailApi.class);

            cancelCall = api.cancel(
                    bookingId,
                    new HashMap<>()
            );

            cancelCall.enqueue(
                    new Callback<ApiResponse<BookingDetailResponse>>() {

                        @Override
                        public void onResponse(
                                @NonNull Call<ApiResponse<BookingDetailResponse>> call,
                                @NonNull Response<ApiResponse<BookingDetailResponse>> response
                        ) {

                            if (!isCurrentCancelRequest(
                                    version,
                                    customerId
                            )) {
                                return;
                            }

                            isCancelling = false;

                            ApiResponse<BookingDetailResponse> body =
                                    response.body();

                            boolean cancelled =
                                    response.isSuccessful()
                                            && body != null
                                            && body.isSuccess()
                                            && body.getData() != null
                                            && bookingId.equalsIgnoreCase(
                                            body.getData().id
                                    )
                                            && customerId.equalsIgnoreCase(
                                            body.getData().customerId
                                    )
                                            && "CANCELLED".equalsIgnoreCase(
                                            body.getData().status
                                    );

                            if (cancelled) {

                                showResultDialog(
                                        "Hủy lịch thành công",
                                        "Lịch hẹn "
                                                + bookingId
                                                + " đã được hủy trên Backend."
                                );

                            } else {

                                showResultDialog(
                                        "Chưa xác nhận hủy lịch",
                                        response.isSuccessful()
                                                ? "Phản hồi hủy lịch chưa hợp lệ. "
                                                  + "Đang tải lại trạng thái thực tế."
                                                : getHttpError(response.code())
                                );
                            }

                            loadBookingDetail();
                        }

                        @Override
                        public void onFailure(
                                @NonNull Call<ApiResponse<BookingDetailResponse>> call,
                                @NonNull Throwable throwable
                        ) {

                            if (!isCurrentCancelRequest(
                                    version,
                                    customerId
                            )) {
                                return;
                            }

                            isCancelling = false;

                            showResultDialog(
                                    "Chưa rõ kết quả hủy lịch",
                                    "Kết nối bị gián đoạn. Yêu cầu có thể "
                                            + "đã được xử lý. Ứng dụng sẽ tải lại "
                                            + "trạng thái từ Backend trước khi "
                                            + "cho thao tác tiếp."
                            );

                            loadBookingDetail();
                        }
                    }
            );

        } catch (RuntimeException exception) {

            if (isCurrentCancelRequest(
                    version,
                    customerId
            )) {

                isCancelling = false;

                showResultDialog(
                        "Chưa rõ kết quả hủy lịch",
                        "Không thể gửi hoặc xác minh yêu cầu hủy. "
                                + "Đang tải lại Booking."
                );

                loadBookingDetail();
            }
        }
    }


    // =================================================
    // RESULT DIALOG
    // =================================================

    private void showResultDialog(
            @NonNull String title,
            @NonNull String message
    ) {

        if (isFinishing() || isDestroyed()) {
            return;
        }

        new MaterialAlertDialogBuilder(this)

                .setTitle(title)

                .setMessage(message)

                .setPositiveButton(
                        "Đã hiểu",
                        (dialog, which) -> dialog.dismiss()
                )

                .show();
    }


    // =================================================
    // REQUEST VALIDATION
    // =================================================

    private boolean isCurrentCancelRequest(
            int version,
            @NonNull String customerId
    ) {

        return version == cancelRequestVersion
                && isCancelling
                && !isFinishing()
                && !isDestroyed()
                && !isRedirectingToLogin
                && sessionManager.isCustomer()
                && sessionManager.hasAuthenticatedSession()
                && customerId.equalsIgnoreCase(
                sessionManager.getUserId()
        );
    }

    private boolean isCurrentRequest(
            int version,
            @NonNull String customerId
    ) {

        return version == loadRequestVersion
                && !isFinishing()
                && !isDestroyed()
                && !isRedirectingToLogin
                && sessionManager.isCustomer()
                && sessionManager.hasAuthenticatedSession()
                && customerId.equalsIgnoreCase(
                sessionManager.getUserId()
        );
    }


    // =================================================
    // DATE UTILITIES
    // =================================================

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

            SimpleDateFormat parser =
                    new SimpleDateFormat(
                            pattern,
                            Locale.US
                    );

            parser.setTimeZone(
                    TimeZone.getTimeZone("UTC")
            );

            parser.setLenient(false);

            ParsePosition position =
                    new ParsePosition(0);

            Date result = parser.parse(
                    value,
                    position
            );

            if (result != null
                    && position.getIndex() == value.length()) {

                return result;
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


    // =================================================
    // BOOKING STATUS DISPLAY
    // =================================================

    @NonNull
    private String getStatusDisplayName(
            @Nullable String status
    ) {

        if (status == null) {
            return "Chưa xác định";
        }

        switch (status.toUpperCase(Locale.ROOT)) {

            case "PENDING":
                return "Chờ xác nhận";

            case "CONFIRMED":
                return "Đã xác nhận";

            case "IN_PROGRESS":
                return "Đang thực hiện";

            case "COMPLETED":
                return "Đã hoàn thành";

            case "CANCELLED":
                return "Đã hủy";

            default:
                return status;
        }
    }

    private int getBookingStatusColor(
            @Nullable String status
    ) {

        if (status == null) {
            return Color.parseColor("#756F69");
        }

        switch (status.toUpperCase(Locale.ROOT)) {

            case "PENDING":
                return Color.parseColor("#B26A00");

            case "CONFIRMED":
                return Color.parseColor("#2563EB");

            case "IN_PROGRESS":
                return Color.parseColor("#2563EB");

            case "COMPLETED":
                return Color.parseColor("#16A34A");

            case "CANCELLED":
                return Color.parseColor("#DC2626");

            default:
                return Color.parseColor("#756F69");
        }
    }


    // =================================================
    // HTTP ERROR HANDLING
    // =================================================

    @NonNull
    private String getHttpError(int code) {

        if (code == 400) {
            return "Thông tin yêu cầu không hợp lệ.";
        }

        if (code == 401) {
            return "Phiên đăng nhập không hợp lệ. Vui lòng đăng nhập lại.";
        }

        if (code == 403) {
            return "Bạn không có quyền thao tác trên Booking này.";
        }

        if (code == 404) {
            return "Không tìm thấy lịch hẹn thuộc tài khoản của bạn.";
        }

        if (code == 409) {
            return "Lịch hẹn không còn đủ điều kiện hoặc đã qua giờ cho phép hủy.";
        }

        if (code == 429) {
            return "Bạn gửi quá nhiều yêu cầu. Vui lòng thử lại sau.";
        }

        if (code >= 500) {
            return "Máy chủ gặp sự cố. Vui lòng thử lại.";
        }

        return "Yêu cầu không thành công (HTTP "
                + code
                + ").";
    }


    // =================================================
    // STRING AND UUID UTILITIES
    // =================================================

    @Nullable
    private String normalizeValue(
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


    // =================================================
    // SESSION MANAGEMENT
    // =================================================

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

        dismissCancelConfirmation();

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


    // =================================================
    // TOAST
    // =================================================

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
