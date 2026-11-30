package com.example.barber_shop.ui.customer.booking;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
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
import com.example.barber_shop.data.remote.dto.response.SalonSettingsResponse;
import com.example.barber_shop.data.repository.BarberRepository;
import com.example.barber_shop.data.repository.BranchRepository;
import com.example.barber_shop.data.repository.ServiceRepository;
import com.example.barber_shop.data.repository.SalonSettingsRemoteRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.gson.annotations.SerializedName;

import java.text.NumberFormat;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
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
import retrofit2.http.POST;
import retrofit2.http.Query;

public class CustomerBookingConfirmationActivity extends AppCompatActivity {

    public static final String EXTRA_BRANCH_ID =
            CustomerSelectDateTimeActivity.EXTRA_BRANCH_ID;

    public static final String EXTRA_SERVICE_ID =
            CustomerSelectDateTimeActivity.EXTRA_SERVICE_ID;

    public static final String EXTRA_BARBER_ID =
            CustomerSelectDateTimeActivity.EXTRA_BARBER_ID;

    public static final String EXTRA_BOOKING_DATE =
            CustomerSelectDateTimeActivity.EXTRA_BOOKING_DATE;

    public static final String EXTRA_BOOKING_TIME =
            CustomerSelectDateTimeActivity.EXTRA_BOOKING_TIME;

    private static final String STATE_BOOKING_CREATED =
            "state_booking_created";

    private static final String STATE_BOOKING_ID =
            "state_booking_id";

    private static final String STATE_SUBMISSION_UNCERTAIN =
            "state_submission_uncertain";

    private static final Pattern UUID_PATTERN = Pattern.compile(
            "^[0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}$"
    );

    private static final Pattern DATE_PATTERN =
            Pattern.compile("^\\d{4}-\\d{2}-\\d{2}$");

    private static final Pattern TIME_PATTERN =
            Pattern.compile("^([01]\\d|2[0-3]):[0-5]\\d$");

    private static final Locale VIETNAMESE =
            new Locale("vi", "VN");

    private static final TimeZone VIETNAM_TIMEZONE =
            TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    private MaterialToolbar toolbarCustomerBookingConfirmation;

    private TextView txtConfirmBranchName;
    private TextView txtConfirmBranchAddress;
    private TextView txtConfirmServiceName;
    private TextView txtConfirmServiceDuration;
    private TextView txtConfirmBarberName;
    private TextView txtConfirmBookingDate;
    private TextView txtConfirmBookingTime;
    private TextView txtConfirmCustomerName;
    private TextView txtConfirmServicePrice;
    private TextView txtConfirmTotalPrice;
    private TextView txtConfirmBookingStatus;
    private TextView txtConfirmBookingNotice;
    private TextView txtConfirmBookingPolicy;

    private MaterialButton btnConfirmEditDateTime;
    private MaterialButton btnConfirmBooking;
    private MaterialButton btnConfirmRetryBookingPolicy;

    private SessionManager sessionManager;

    private BranchResponse currentBranch;
    private ServiceResponse currentService;
    private BarberResponse currentBarber;
    private PromotionPreview currentPreview;

    private String currentBranchId;
    private String currentServiceId;
    private String currentBarberId;
    private String bookingDate;
    private String bookingTime;
    private String startAt;
    private String createdBookingId;

    private Calendar selectedDateTime;

    private boolean isLoading;
    private boolean isReady;
    private boolean isSubmitting;
    private boolean isCheckingExisting;
    private boolean bookingCreated;
    private boolean submissionUncertain;
    private boolean isRedirectingToLogin;
    private boolean isNavigatingToSuccess;

    private String loadError;
    private int requestVersion;
    private int policyRequestVersion;

    private Call<ApiResponse<PromotionPreview>> previewCall;
    private Call<ApiResponse<AvailabilityResponse>> availabilityCall;
    private Call<ApiResponse<CreatedBooking>> createCall;
    private Call<ApiResponse<List<CreatedBooking>>> myBookingsCall;
    private Call<ApiResponse<SalonSettingsResponse>> salonSettingsCall;

    private interface BookingConfirmationApi {

        @POST("promotions/preview")
        Call<ApiResponse<PromotionPreview>> preview(
                @Body PromotionPreviewRequest request
        );

        @GET("schedules/availability")
        Call<ApiResponse<AvailabilityResponse>> availability(
                @Query("barberId") String barberId,
                @Query("serviceId") String serviceId,
                @Query("date") String date
        );

        @POST("bookings")
        Call<ApiResponse<CreatedBooking>> create(
                @Body CreateBookingRequest request
        );

        @GET("bookings/me")
        Call<ApiResponse<List<CreatedBooking>>> myBookings();
    }

    private static final class PromotionPreviewRequest {

        private final String serviceId;
        private final String appointmentDate;

        private PromotionPreviewRequest(
                String serviceId,
                String appointmentDate
        ) {
            this.serviceId = serviceId;
            this.appointmentDate = appointmentDate;
        }
    }

    private static final class PromotionPreview {

        @SerializedName("serviceId")
        private String serviceId;

        @SerializedName("appointmentDate")
        private String appointmentDate;

        @SerializedName("timezone")
        private String timezone;

        @SerializedName("originalPrice")
        private long originalPrice;

        @SerializedName("discountAmount")
        private long discountAmount;

        @SerializedName("finalPrice")
        private long finalPrice;

        @SerializedName("promotionName")
        private String promotionName;

        @SerializedName("discountPercent")
        private int discountPercent;
    }

    private static final class AvailabilityResponse {

        @SerializedName("barberId")
        private String barberId;

        @SerializedName("serviceId")
        private String serviceId;

        @SerializedName("date")
        private String date;

        @SerializedName("slots")
        private List<AvailableSlot> slots;
    }

    private static final class AvailableSlot {

        @SerializedName("startAt")
        private String startAt;

        @SerializedName("isAvailable")
        private Boolean isAvailable;
    }

    private static final class CreateBookingRequest {

        private final String barberId;
        private final String serviceId;
        private final String startAt;

        private CreateBookingRequest(
                String barberId,
                String serviceId,
                String startAt
        ) {
            this.barberId = barberId;
            this.serviceId = serviceId;
            this.startAt = startAt;
        }
    }

    private static final class CreatedBooking {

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

        @SerializedName("status")
        private String status;

        @SerializedName("finalPrice")
        private long finalPrice;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);

        if (!ensureCustomerSession()) {
            return;
        }

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_customer_booking_confirmation
        );

        setupWindowInsets();
        initViews();
        setupListeners();
        setupBackNavigation();

        if (!readIntentData()) {
            return;
        }

        restoreBookingState(savedInstanceState);

        if (bookingCreated && isValidUuid(createdBookingId)) {
            openBookingSuccess(createdBookingId);
            return;
        }

        loadBookingData();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (!isFinishing()
                && !isRedirectingToLogin
                && ensureCustomerSession()) {
            updateConfirmationState();
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);

        outState.putBoolean(
                STATE_BOOKING_CREATED,
                bookingCreated
        );

        outState.putString(
                STATE_BOOKING_ID,
                createdBookingId
        );

        outState.putBoolean(
                STATE_SUBMISSION_UNCERTAIN,
                submissionUncertain || isSubmitting || isCheckingExisting
        );
    }

    @Override
    protected void onDestroy() {
        requestVersion++;
        policyRequestVersion++;

        if (previewCall != null) {
            previewCall.cancel();
        }

        if (availabilityCall != null) {
            availabilityCall.cancel();
        }

        if (createCall != null) {
            createCall.cancel();
        }

        if (myBookingsCall != null) {
            myBookingsCall.cancel();
        }

        cancelSalonSettingsRequest();

        super.onDestroy();
    }

    private void restoreBookingState(@Nullable Bundle state) {
        if (state == null) {
            return;
        }

        bookingCreated = state.getBoolean(
                STATE_BOOKING_CREATED,
                false
        );

        createdBookingId = state.getString(
                STATE_BOOKING_ID
        );

        submissionUncertain = state.getBoolean(
                STATE_SUBMISSION_UNCERTAIN,
                false
        );
    }

    private void setupWindowInsets() {
        View root = findViewById(
                R.id.customerBookingConfirmationRoot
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

    private void initViews() {
        toolbarCustomerBookingConfirmation = findViewById(
                R.id.toolbarCustomerBookingConfirmation
        );

        txtConfirmBranchName = findViewById(
                R.id.txtConfirmBranchName
        );

        txtConfirmBranchAddress = findViewById(
                R.id.txtConfirmBranchAddress
        );

        txtConfirmServiceName = findViewById(
                R.id.txtConfirmServiceName
        );

        txtConfirmServiceDuration = findViewById(
                R.id.txtConfirmServiceDuration
        );

        txtConfirmBarberName = findViewById(
                R.id.txtConfirmBarberName
        );

        txtConfirmBookingDate = findViewById(
                R.id.txtConfirmBookingDate
        );

        txtConfirmBookingTime = findViewById(
                R.id.txtConfirmBookingTime
        );

        txtConfirmCustomerName = findViewById(
                R.id.txtConfirmCustomerName
        );

        txtConfirmServicePrice = findViewById(
                R.id.txtConfirmServicePrice
        );

        txtConfirmTotalPrice = findViewById(
                R.id.txtConfirmTotalPrice
        );

        txtConfirmBookingStatus = findViewById(
                R.id.txtConfirmBookingStatus
        );

        txtConfirmBookingNotice = findViewById(
                R.id.txtConfirmBookingNotice
        );

        txtConfirmBookingPolicy = findViewById(
                R.id.txtConfirmBookingPolicy
        );

        btnConfirmEditDateTime = findViewById(
                R.id.btnConfirmEditDateTime
        );

        btnConfirmBooking = findViewById(
                R.id.btnConfirmBooking
        );

        btnConfirmRetryBookingPolicy = findViewById(
                R.id.btnConfirmRetryBookingPolicy
        );
    }

    private void setupListeners() {
        toolbarCustomerBookingConfirmation
                .setNavigationOnClickListener(
                        v -> handleBackNavigation()
                );

        btnConfirmEditDateTime.setOnClickListener(
                v -> editBookingDateTime()
        );

        btnConfirmRetryBookingPolicy.setOnClickListener(
                v -> retryBookingPolicy()
        );

        btnConfirmBooking.setOnClickListener(v -> {
            if (isCheckingExisting || isSubmitting) {
                return;
            }

            if (submissionUncertain) {
                checkExistingBooking(
                        "Đang kiểm tra lịch hẹn trên máy chủ."
                );
            } else if (loadError != null) {
                loadBookingData();
            } else {
                confirmBooking();
            }
        });
    }

    private void setupBackNavigation() {
        getOnBackPressedDispatcher().addCallback(
                this,
                new OnBackPressedCallback(true) {
                    @Override
                    public void handleOnBackPressed() {
                        handleBackNavigation();
                    }
                }
        );
    }

    private boolean readIntentData() {
        currentBranchId = normalizeValue(
                getIntent().getStringExtra(EXTRA_BRANCH_ID)
        );

        currentServiceId = normalizeValue(
                getIntent().getStringExtra(EXTRA_SERVICE_ID)
        );

        currentBarberId = normalizeValue(
                getIntent().getStringExtra(EXTRA_BARBER_ID)
        );

        bookingDate = normalizeValue(
                getIntent().getStringExtra(EXTRA_BOOKING_DATE)
        );

        bookingTime = normalizeValue(
                getIntent().getStringExtra(EXTRA_BOOKING_TIME)
        );

        if (!isValidUuid(currentBranchId)
                || !isValidUuid(currentServiceId)
                || !isValidUuid(currentBarberId)) {
            showErrorAndFinish(
                    "Mã chi nhánh, dịch vụ hoặc Barber không hợp lệ."
            );
            return false;
        }

        selectedDateTime = parseBookingDateTime(
                bookingDate,
                bookingTime
        );

        if (selectedDateTime == null) {
            showErrorAndFinish(
                    "Ngày hoặc giờ đặt lịch không đúng định dạng."
            );
            return false;
        }

        startAt = bookingDate
                + "T"
                + bookingTime
                + ":00+07:00";

        return true;
    }

    private void loadBookingData() {
        if (!ensureCustomerSession()
                || isSubmitting
                || isCheckingExisting) {
            return;
        }

        final int version = ++requestVersion;
        final String userId = sessionManager.getUserId();

        isLoading = true;
        isReady = false;
        loadError = null;

        currentBranch = null;
        currentService = null;
        currentBarber = null;
        currentPreview = null;

        txtConfirmBranchName.setText(
                "Đang tải chi nhánh..."
        );

        txtConfirmBranchAddress.setText("--");

        txtConfirmServiceName.setText(
                "Đang tải dịch vụ..."
        );

        txtConfirmServiceDuration.setText("--");

        txtConfirmBarberName.setText(
                "Đang tải Barber..."
        );

        txtConfirmServicePrice.setText("--");
        txtConfirmTotalPrice.setText("--");

        txtConfirmBookingTime.setText(bookingTime);

        txtConfirmBookingDate.setText(
                formatBookingDate(selectedDateTime)
        );

        txtConfirmCustomerName.setText(
                isBlank(sessionManager.getUserName())
                        ? "Khách hàng"
                        : sessionManager.getUserName()
        );

        updateConfirmationState();

        loadBookingPolicy(version, userId);

        BranchRepository.getPublicBranchById(
                currentBranchId,
                new BranchRepository.PublicBranchCallback() {

                    @Override
                    public void onSuccess(@NonNull BranchResponse branch) {
                        if (!isCurrentRequest(version, userId)) {
                            return;
                        }

                        if (!branch.isActive()
                                || !currentBranchId.equalsIgnoreCase(
                                branch.getId()
                        )) {
                            showLoadError(
                                    "Chi nhánh đã chọn không còn hoạt động."
                            );
                            return;
                        }

                        currentBranch = branch;

                        loadService(version, userId);
                    }

                    @Override
                    public void onError(@NonNull String message) {
                        if (isCurrentRequest(version, userId)) {
                            showLoadError(message);
                        }
                    }
                }
        );
    }

    private void loadBookingPolicy(
            int version,
            @NonNull String userId
    ) {
        final int policyVersion = ++policyRequestVersion;

        cancelSalonSettingsRequest();

        txtConfirmBookingPolicy.setText(
                "Đang tải chính sách đặt lịch..."
        );

        btnConfirmRetryBookingPolicy.setVisibility(View.GONE);
        btnConfirmRetryBookingPolicy.setEnabled(false);

        salonSettingsCall =
                SalonSettingsRemoteRepository.getSalonSettings(
                        new SalonSettingsRemoteRepository.SalonSettingsCallback() {

                            @Override
                            public void onSuccess(
                                    @NonNull SalonSettingsResponse settings
                            ) {
                                runOnUiThread(() -> {
                                    if (!isCurrentPolicyRequest(
                                            version,
                                            policyVersion,
                                            userId
                                    )) {
                                        return;
                                    }

                                    displayBookingPolicy(settings);
                                });
                            }

                            @Override
                            public void onError(
                                    @NonNull String message
                            ) {
                                runOnUiThread(() -> {
                                    if (!isCurrentPolicyRequest(
                                            version,
                                            policyVersion,
                                            userId
                                    )) {
                                        return;
                                    }

                                    showBookingPolicyError();
                                });
                            }
                        }
                );
    }

    private void displayBookingPolicy(
            @NonNull SalonSettingsResponse settings
    ) {
        if (settings.hasBookingPolicy()) {
            txtConfirmBookingPolicy.setText(
                    settings.getBookingPolicy()
            );
        } else {
            txtConfirmBookingPolicy.setText(
                    "Salon chưa cập nhật chính sách đặt lịch."
            );
        }

        btnConfirmRetryBookingPolicy.setEnabled(false);
        btnConfirmRetryBookingPolicy.setVisibility(View.GONE);
    }

    private void showBookingPolicyError() {
        txtConfirmBookingPolicy.setText(
                "Không thể tải chính sách đặt lịch từ hệ thống. "
                        + "Bạn có thể thử tải lại."
        );

        btnConfirmRetryBookingPolicy.setVisibility(View.VISIBLE);

        btnConfirmRetryBookingPolicy.setEnabled(
                !bookingCreated
                        && !isRedirectingToLogin
                        && !isFinishing()
                        && !isDestroyed()
        );
    }

    private void retryBookingPolicy() {
        if (bookingCreated
                || isRedirectingToLogin
                || isFinishing()
                || isDestroyed()
                || !ensureCustomerSession()) {
            return;
        }

        loadBookingPolicy(
                requestVersion,
                sessionManager.getUserId()
        );
    }

    private boolean isCurrentPolicyRequest(
            int version,
            int policyVersion,
            @NonNull String userId
    ) {
        return policyVersion == policyRequestVersion
                && isCurrentRequest(version, userId)
                && !bookingCreated
                && !isNavigatingToSuccess;
    }

    private void cancelSalonSettingsRequest() {
        if (salonSettingsCall != null) {
            salonSettingsCall.cancel();
            salonSettingsCall = null;
        }
    }

    private void loadService(
            int version,
            @NonNull String userId
    ) {
        ServiceRepository.getPublicServiceById(
                currentServiceId,
                new ServiceRepository.PublicServiceCallback() {

                    @Override
                    public void onSuccess(@NonNull ServiceResponse service) {
                        if (!isCurrentRequest(version, userId)) {
                            return;
                        }

                        if (!service.isActive()
                                || service.getDurationMinutes() <= 0
                                || !currentServiceId.equalsIgnoreCase(
                                service.getId()
                        )) {
                            showLoadError(
                                    "Dịch vụ đã chọn không còn khả dụng."
                            );
                            return;
                        }

                        currentService = service;

                        loadBarber(version, userId);
                    }

                    @Override
                    public void onError(@NonNull String message) {
                        if (isCurrentRequest(version, userId)) {
                            showLoadError(message);
                        }
                    }
                }
        );
    }

    private void loadBarber(
            int version,
            @NonNull String userId
    ) {
        BarberRepository.getPublicBarberById(
                currentBarberId,
                new BarberRepository.PublicBarberCallback() {

                    @Override
                    public void onSuccess(@NonNull BarberResponse barber) {
                        if (!isCurrentRequest(version, userId)) {
                            return;
                        }

                        if (!barber.isActive()
                                || !currentBarberId.equalsIgnoreCase(
                                barber.getId()
                        )
                                || !currentBranchId.equalsIgnoreCase(
                                barber.getBranchId()
                        )
                                || !hasService(
                                barber.getServiceIds(),
                                currentServiceId
                        )) {
                            showLoadError(
                                    "Barber không thuộc chi nhánh hoặc không cung cấp dịch vụ này."
                            );
                            return;
                        }

                        currentBarber = barber;

                        displayBookingInfo();
                        loadPromotionPreview(version, userId);
                    }

                    @Override
                    public void onError(@NonNull String message) {
                        if (isCurrentRequest(version, userId)) {
                            showLoadError(message);
                        }
                    }
                }
        );
    }

    private void displayBookingInfo() {
        txtConfirmBranchName.setText(
                isBlank(currentBranch.getName())
                        ? "Chi nhánh"
                        : currentBranch.getName()
        );

        txtConfirmBranchAddress.setText(
                isBlank(currentBranch.getAddress())
                        ? "Chưa cập nhật địa chỉ"
                        : currentBranch.getAddress()
        );

        txtConfirmServiceName.setText(
                currentService.getName()
        );

        txtConfirmServiceDuration.setText(
                String.format(
                        VIETNAMESE,
                        "%d phút",
                        currentService.getDurationMinutes()
                )
        );

        txtConfirmBarberName.setText(
                isBlank(currentBarber.getName())
                        ? "Barber"
                        : currentBarber.getName()
        );

        txtConfirmBookingDate.setText(
                formatBookingDate(selectedDateTime)
        );

        txtConfirmBookingTime.setText(
                bookingTime
        );

        txtConfirmCustomerName.setText(
                isBlank(sessionManager.getUserName())
                        ? "Khách hàng"
                        : sessionManager.getUserName()
        );

        txtConfirmServicePrice.setText(
                formatMoney(currentService.getPrice())
        );

        txtConfirmTotalPrice.setText(
                "Đang tính..."
        );
    }

    private void loadPromotionPreview(
            int version,
            @NonNull String userId
    ) {
        if (previewCall != null) {
            previewCall.cancel();
        }

        try {
            BookingConfirmationApi api = RetrofitClient
                    .getAuthenticatedInstance(this)
                    .create(BookingConfirmationApi.class);

            previewCall = api.preview(
                    new PromotionPreviewRequest(
                            currentServiceId,
                            bookingDate
                    )
            );

            previewCall.enqueue(
                    new Callback<ApiResponse<PromotionPreview>>() {

                        @Override
                        public void onResponse(
                                @NonNull Call<ApiResponse<PromotionPreview>> call,
                                @NonNull Response<ApiResponse<PromotionPreview>> response
                        ) {
                            if (!isCurrentRequest(version, userId)) {
                                return;
                            }

                            ApiResponse<PromotionPreview> body =
                                    response.body();

                            if (!response.isSuccessful()
                                    || body == null
                                    || !body.isSuccess()
                                    || !isValidPreview(body.getData())) {
                                showLoadError(
                                        response.isSuccessful()
                                                ? "Không thể xác định giá dịch vụ và ưu đãi."
                                                : getHttpError(response.code())
                                );
                                return;
                            }

                            currentPreview = body.getData();
                            isLoading = false;
                            isReady = true;

                            txtConfirmServicePrice.setText(
                                    formatMoney(
                                            currentPreview.originalPrice
                                    )
                            );

                            txtConfirmTotalPrice.setText(
                                    formatMoney(
                                            currentPreview.finalPrice
                                    )
                            );

                            if (currentPreview.discountAmount > 0) {
                                txtConfirmBookingNotice.setText(
                                        "Ưu đãi dự kiến: "
                                                + (isBlank(
                                                currentPreview.promotionName
                                        )
                                                ? currentPreview.discountPercent
                                                  + "%"
                                                : currentPreview.promotionName)
                                                + ". Giảm "
                                                + formatMoney(
                                                currentPreview.discountAmount
                                        )
                                                + ". Giá cuối cùng do Backend xác nhận khi tạo lịch."
                                );
                            } else {
                                txtConfirmBookingNotice.setText(
                                        "Giá và khung giờ có thể thay đổi trước khi xác nhận. "
                                                + "Lịch hẹn chỉ được ghi nhận khi Backend tạo Booking thành công."
                                );
                            }

                            updateConfirmationState();

                            if (submissionUncertain) {
                                checkExistingBooking(
                                        "Đang kiểm tra kết quả đặt lịch trước đó."
                                );
                            }
                        }

                        @Override
                        public void onFailure(
                                @NonNull Call<ApiResponse<PromotionPreview>> call,
                                @NonNull Throwable throwable
                        ) {
                            if (isCurrentRequest(version, userId)
                                    && !call.isCanceled()) {
                                showLoadError(
                                        "Không thể tải giá sau ưu đãi từ Backend."
                                );
                            }
                        }
                    }
            );

        } catch (RuntimeException exception) {
            if (isCurrentRequest(version, userId)) {
                showLoadError(
                        "Không thể khởi tạo yêu cầu tính giá dịch vụ."
                );
            }
        }
    }

    private boolean isValidPreview(
            @Nullable PromotionPreview preview
    ) {
        return preview != null
                && currentServiceId.equalsIgnoreCase(preview.serviceId)
                && bookingDate.equals(preview.appointmentDate)
                && "Asia/Ho_Chi_Minh".equals(preview.timezone)
                && currentService != null
                && preview.originalPrice == currentService.getPrice()
                && preview.discountAmount >= 0
                && preview.discountAmount <= preview.originalPrice
                && preview.finalPrice ==
                preview.originalPrice - preview.discountAmount
                && preview.discountPercent >= 0
                && preview.discountPercent <= 100;
    }

    private void showLoadError(@Nullable String error) {
        isLoading = false;
        isReady = false;

        loadError = isBlank(error)
                ? "Không thể tải dữ liệu xác nhận."
                : error.trim();

        updateConfirmationState();
    }

    private void confirmBooking() {
        if (isSubmitting
                || isCheckingExisting
                || bookingCreated
                || submissionUncertain
                || !isReady
                || !ensureCustomerSession()) {
            return;
        }

        String error = getTimeValidationError();

        if (error != null) {
            showToast(error);
            updateConfirmationState();
            return;
        }

        isSubmitting = true;

        updateConfirmationState();
        verifyTimeSlot();
    }

    private void verifyTimeSlot() {
        final int version = requestVersion;
        final String userId = sessionManager.getUserId();

        try {
            BookingConfirmationApi api = RetrofitClient
                    .getInstance()
                    .create(BookingConfirmationApi.class);

            availabilityCall = api.availability(
                    currentBarberId,
                    currentServiceId,
                    bookingDate
            );

            availabilityCall.enqueue(
                    new Callback<ApiResponse<AvailabilityResponse>>() {

                        @Override
                        public void onResponse(
                                @NonNull Call<ApiResponse<AvailabilityResponse>> call,
                                @NonNull Response<ApiResponse<AvailabilityResponse>> response
                        ) {
                            if (!isCurrentRequest(version, userId)
                                    || !isSubmitting) {
                                return;
                            }

                            ApiResponse<AvailabilityResponse> body =
                                    response.body();

                            if (!response.isSuccessful()
                                    || body == null
                                    || !body.isSuccess()
                                    || !isValidAvailability(
                                    body.getData()
                            )) {
                                isSubmitting = false;
                                updateConfirmationState();

                                showFailureDialog(
                                        response.isSuccessful()
                                                ? "Không thể kiểm tra lịch Barber. Vui lòng thử lại."
                                                : getHttpError(response.code())
                                );
                                return;
                            }

                            boolean available = false;

                            for (AvailableSlot slot : body.getData().slots) {
                                if (slot != null
                                        && !Boolean.FALSE.equals(
                                        slot.isAvailable
                                )
                                        && startAt.equals(slot.startAt)) {
                                    available = true;
                                    break;
                                }
                            }

                            if (!available) {
                                isSubmitting = false;
                                updateConfirmationState();

                                showFailureDialog(
                                        "Khung giờ đã chọn không còn trống. "
                                                + "Vui lòng quay lại chọn giờ khác."
                                );
                                return;
                            }

                            sendCreateBooking(version, userId);
                        }

                        @Override
                        public void onFailure(
                                @NonNull Call<ApiResponse<AvailabilityResponse>> call,
                                @NonNull Throwable throwable
                        ) {
                            if (isCurrentRequest(version, userId)
                                    && isSubmitting
                                    && !call.isCanceled()) {
                                isSubmitting = false;
                                updateConfirmationState();

                                showFailureDialog(
                                        "Không thể kiểm tra giờ trống. Vui lòng thử lại."
                                );
                            }
                        }
                    }
            );

        } catch (RuntimeException exception) {
            if (isCurrentRequest(version, userId)) {
                isSubmitting = false;
                updateConfirmationState();

                showFailureDialog(
                        "Không thể khởi tạo yêu cầu kiểm tra khung giờ."
                );
            }
        }
    }

    private boolean isValidAvailability(
            @Nullable AvailabilityResponse data
    ) {
        return data != null
                && currentBarberId.equalsIgnoreCase(data.barberId)
                && currentServiceId.equalsIgnoreCase(data.serviceId)
                && bookingDate.equals(data.date)
                && data.slots != null;
    }

    private void sendCreateBooking(
            int version,
            @NonNull String userId
    ) {
        try {
            BookingConfirmationApi api = RetrofitClient
                    .getAuthenticatedInstance(this)
                    .create(BookingConfirmationApi.class);

            createCall = api.create(
                    new CreateBookingRequest(
                            currentBarberId,
                            currentServiceId,
                            startAt
                    )
            );

            createCall.enqueue(
                    new Callback<ApiResponse<CreatedBooking>>() {

                        @Override
                        public void onResponse(
                                @NonNull Call<ApiResponse<CreatedBooking>> call,
                                @NonNull Response<ApiResponse<CreatedBooking>> response
                        ) {
                            if (!isCurrentRequest(version, userId)
                                    || !isSubmitting) {
                                return;
                            }

                            isSubmitting = false;

                            ApiResponse<CreatedBooking> body =
                                    response.body();

                            if (response.code() == 201
                                    && body != null
                                    && body.isSuccess()
                                    && isValidCreatedBooking(
                                    body.getData(),
                                    userId
                            )) {
                                bookingCreated = true;
                                submissionUncertain = false;
                                createdBookingId = body.getData().id;

                                updateConfirmationState();
                                openBookingSuccess(createdBookingId);
                                return;
                            }

                            if (response.isSuccessful()
                                    || response.code() == 409) {
                                submissionUncertain = true;
                                updateConfirmationState();

                                checkExistingBooking(
                                        "Đang kiểm tra Booking đã được ghi nhận hay chưa."
                                );
                                return;
                            }

                            updateConfirmationState();

                            showFailureDialog(
                                    getHttpError(response.code())
                            );
                        }

                        @Override
                        public void onFailure(
                                @NonNull Call<ApiResponse<CreatedBooking>> call,
                                @NonNull Throwable throwable
                        ) {
                            if (!isCurrentRequest(version, userId)
                                    || !isSubmitting) {
                                return;
                            }

                            isSubmitting = false;
                            submissionUncertain = true;

                            updateConfirmationState();

                            checkExistingBooking(
                                    "Kết nối bị gián đoạn. Đang kiểm tra Booking trên máy chủ."
                            );
                        }
                    }
            );

        } catch (RuntimeException exception) {
            if (isCurrentRequest(version, userId)) {
                isSubmitting = false;
                submissionUncertain = true;

                updateConfirmationState();

                checkExistingBooking(
                        "Đang kiểm tra kết quả tạo Booking."
                );
            }
        }
    }

    private boolean isValidCreatedBooking(
            @Nullable CreatedBooking booking,
            @NonNull String userId
    ) {
        return booking != null
                && isValidUuid(booking.id)
                && userId.equalsIgnoreCase(booking.customerId)
                && currentBranchId.equalsIgnoreCase(booking.branchId)
                && currentServiceId.equalsIgnoreCase(booking.serviceId)
                && currentBarberId.equalsIgnoreCase(booking.barberId)
                && selectedDateTime != null
                && parseUtcMillis(booking.startAt)
                == selectedDateTime.getTimeInMillis();
    }

    private void checkExistingBooking(
            @NonNull String status
    ) {
        if (isCheckingExisting
                || bookingCreated
                || !ensureCustomerSession()) {
            return;
        }

        final int version = requestVersion;
        final String userId = sessionManager.getUserId();

        isCheckingExisting = true;

        txtConfirmBookingStatus.setText(status);
        updateConfirmationState();

        if (myBookingsCall != null) {
            myBookingsCall.cancel();
        }

        try {
            BookingConfirmationApi api = RetrofitClient
                    .getAuthenticatedInstance(this)
                    .create(BookingConfirmationApi.class);

            myBookingsCall = api.myBookings();

            myBookingsCall.enqueue(
                    new Callback<ApiResponse<List<CreatedBooking>>>() {

                        @Override
                        public void onResponse(
                                @NonNull Call<ApiResponse<List<CreatedBooking>>> call,
                                @NonNull Response<ApiResponse<List<CreatedBooking>>> response
                        ) {
                            if (!isCurrentRequest(version, userId)
                                    || !isCheckingExisting) {
                                return;
                            }

                            isCheckingExisting = false;

                            ApiResponse<List<CreatedBooking>> body =
                                    response.body();

                            if (!response.isSuccessful()
                                    || body == null
                                    || !body.isSuccess()
                                    || body.getData() == null) {
                                showUncertainResult(
                                        "Chưa thể kiểm tra Booking trên máy chủ. "
                                                + "Vui lòng thử kiểm tra lại."
                                );
                                return;
                            }

                            for (CreatedBooking booking : body.getData()) {
                                if (isValidCreatedBooking(
                                        booking,
                                        userId
                                )
                                        && !"CANCELLED".equalsIgnoreCase(
                                        booking.status
                                )) {
                                    bookingCreated = true;
                                    submissionUncertain = false;
                                    createdBookingId = booking.id;

                                    updateConfirmationState();
                                    openBookingSuccess(createdBookingId);
                                    return;
                                }
                            }

                            showUncertainResult(
                                    "Chưa tìm thấy lịch tương ứng. "
                                            + "Nếu vừa mất kết nối, yêu cầu cũ vẫn có thể đang xử lý. "
                                            + "Hãy kiểm tra lại trước khi tạo lịch mới."
                            );
                        }

                        @Override
                        public void onFailure(
                                @NonNull Call<ApiResponse<List<CreatedBooking>>> call,
                                @NonNull Throwable throwable
                        ) {
                            if (isCurrentRequest(version, userId)
                                    && isCheckingExisting
                                    && !call.isCanceled()) {
                                isCheckingExisting = false;

                                showUncertainResult(
                                        "Không kết nối được để xác minh lịch hẹn. "
                                                + "Chạm Kiểm tra lại."
                                );
                            }
                        }
                    }
            );

        } catch (RuntimeException exception) {
            if (isCurrentRequest(version, userId)) {
                isCheckingExisting = false;

                showUncertainResult(
                        "Không thể khởi tạo yêu cầu kiểm tra lịch hẹn."
                );
            }
        }
    }

    private void showUncertainResult(
            @NonNull String message
    ) {
        submissionUncertain = true;

        updateConfirmationState();
        txtConfirmBookingStatus.setText(message);

        new MaterialAlertDialogBuilder(this)
                .setTitle("Chưa xác định kết quả đặt lịch")
                .setMessage(message)
                .setPositiveButton(
                        "Đã hiểu",
                        (dialog, which) -> dialog.dismiss()
                )
                .show();
    }

    private void handleBackNavigation() {
        if (isSubmitting || isCheckingExisting) {
            showToast(
                    "Đang kiểm tra hoặc tạo lịch hẹn. "
                            + "Vui lòng không quay lại."
            );
            return;
        }

        if (bookingCreated) {
            openBookingSuccess(createdBookingId);
            return;
        }

        if (submissionUncertain) {
            new MaterialAlertDialogBuilder(this)
                    .setTitle("Kết quả đặt lịch chưa rõ")
                    .setMessage(
                            "Yêu cầu tạo lịch có thể đã tới máy chủ. "
                                    + "Hãy kiểm tra danh sách lịch hẹn trước khi đặt lại "
                                    + "để tránh trùng lịch."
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

    private void editBookingDateTime() {
        handleBackNavigation();
    }

    private void updateConfirmationState() {
        if (btnConfirmBooking == null) {
            return;
        }

        btnConfirmEditDateTime.setEnabled(
                !isSubmitting
                        && !isCheckingExisting
                        && !bookingCreated
        );

        if (bookingCreated) {
            btnConfirmBooking.setEnabled(false);
            btnConfirmBooking.setText(
                    "Đã ghi nhận lịch hẹn"
            );

            txtConfirmBookingStatus.setText(
                    "Booking đã được tạo trên Backend. Mã: "
                            + createdBookingId
            );
            return;
        }

        if (isSubmitting) {
            btnConfirmBooking.setEnabled(false);
            btnConfirmBooking.setText(
                    "Đang tạo Booking..."
            );

            txtConfirmBookingStatus.setText(
                    "Máy chủ đang kiểm tra và ghi nhận lịch hẹn."
            );
            return;
        }

        if (isCheckingExisting) {
            btnConfirmBooking.setEnabled(false);
            btnConfirmBooking.setText(
                    "Đang kiểm tra kết quả..."
            );

            txtConfirmBookingStatus.setText(
                    "Đang kiểm tra danh sách Booking trên Backend."
            );
            return;
        }

        if (submissionUncertain) {
            btnConfirmBooking.setEnabled(true);
            btnConfirmBooking.setText(
                    "Kiểm tra lại lịch hẹn"
            );

            txtConfirmBookingStatus.setText(
                    "Chưa xác định kết quả yêu cầu trước. "
                            + "Không gửi tạo lịch lần nữa."
            );
            return;
        }

        if (loadError != null) {
            btnConfirmBooking.setEnabled(true);
            btnConfirmBooking.setText(
                    "Thử tải lại"
            );

            txtConfirmBookingStatus.setText(
                    loadError
            );
            return;
        }

        if (isLoading || !isReady) {
            btnConfirmBooking.setEnabled(false);
            btnConfirmBooking.setText(
                    "Đang tải thông tin..."
            );

            txtConfirmBookingStatus.setText(
                    "Đang kiểm tra chi nhánh, dịch vụ, Barber và giá dự kiến."
            );
            return;
        }

        String validationError = getTimeValidationError();

        if (validationError != null) {
            btnConfirmBooking.setEnabled(false);
            btnConfirmBooking.setText(
                    "Xác nhận đặt lịch"
            );

            txtConfirmBookingStatus.setText(
                    validationError
            );
            return;
        }

        btnConfirmBooking.setEnabled(true);
        btnConfirmBooking.setText(
                "Xác nhận đặt lịch"
        );

        txtConfirmBookingStatus.setText(
                "Thông tin hợp lệ. Giờ trống và giá sẽ được kiểm tra lại khi tạo lịch."
        );
    }

    @Nullable
    private String getTimeValidationError() {
        if (selectedDateTime == null
                || currentService == null
                || currentPreview == null) {
            return "Thông tin đặt lịch chưa đầy đủ.";
        }

        if (selectedDateTime.getTimeInMillis()
                <= System.currentTimeMillis()) {
            return "Thời gian đã chọn đã qua. "
                    + "Vui lòng chỉnh sửa ngày giờ.";
        }

        if (currentService.getDurationMinutes() <= 0) {
            return "Thời lượng dịch vụ không hợp lệ.";
        }

        return null;
    }

    private void openBookingSuccess(
            @Nullable String bookingId
    ) {
        if (isNavigatingToSuccess
                || !isValidUuid(bookingId)
                || !ensureCustomerSession()) {
            return;
        }

        isNavigatingToSuccess = true;

        Intent intent = new Intent(
                this,
                CustomerBookingSuccessActivity.class
        );

        intent.putExtra(
                CustomerBookingSuccessActivity.EXTRA_BOOKING_CODE,
                bookingId
        );

        intent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);
        finish();
    }

    private boolean isCurrentRequest(
            int version,
            @NonNull String userId
    ) {
        return version == requestVersion
                && !isFinishing()
                && !isDestroyed()
                && !isRedirectingToLogin
                && sessionManager.isCustomer()
                && sessionManager.hasAuthenticatedSession()
                && userId.equals(sessionManager.getUserId());
    }

    @Nullable
    private Calendar parseBookingDateTime(
            @Nullable String date,
            @Nullable String time
    ) {
        if (date == null
                || time == null
                || !DATE_PATTERN.matcher(date).matches()
                || !TIME_PATTERN.matcher(time).matches()) {
            return null;
        }

        SimpleDateFormat parser = new SimpleDateFormat(
                "yyyy-MM-dd HH:mm",
                Locale.US
        );

        parser.setTimeZone(VIETNAM_TIMEZONE);
        parser.setLenient(false);

        try {
            Date parsed = parser.parse(
                    date + " " + time
            );

            if (parsed == null) {
                return null;
            }

            Calendar calendar = Calendar.getInstance(
                    VIETNAM_TIMEZONE
            );

            calendar.setTime(parsed);

            if (!date.equals(formatDateOnly(calendar))
                    || !time.equals(formatTimeOnly(calendar))) {
                return null;
            }

            return calendar;

        } catch (ParseException exception) {
            return null;
        }
    }

    @NonNull
    private String formatBookingDate(
            @NonNull Calendar date
    ) {
        SimpleDateFormat formatter = new SimpleDateFormat(
                "EEEE, dd/MM/yyyy",
                VIETNAMESE
        );

        formatter.setTimeZone(
                VIETNAM_TIMEZONE
        );

        return formatter.format(
                date.getTime()
        );
    }

    @NonNull
    private String formatDateOnly(
            @NonNull Calendar date
    ) {
        SimpleDateFormat formatter = new SimpleDateFormat(
                "yyyy-MM-dd",
                Locale.US
        );

        formatter.setTimeZone(
                VIETNAM_TIMEZONE
        );

        return formatter.format(
                date.getTime()
        );
    }

    @NonNull
    private String formatTimeOnly(
            @NonNull Calendar date
    ) {
        SimpleDateFormat formatter = new SimpleDateFormat(
                "HH:mm",
                Locale.US
        );

        formatter.setTimeZone(
                VIETNAM_TIMEZONE
        );

        return formatter.format(
                date.getTime()
        );
    }

    private long parseUtcMillis(
            @Nullable String value
    ) {
        if (isBlank(value)) {
            return -1L;
        }

        SimpleDateFormat formatter = new SimpleDateFormat(
                "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
                Locale.US
        );

        formatter.setTimeZone(
                TimeZone.getTimeZone("UTC")
        );

        formatter.setLenient(false);

        try {
            Date result = formatter.parse(value);

            return result == null
                    ? -1L
                    : result.getTime();

        } catch (ParseException exception) {
            return -1L;
        }
    }

    @NonNull
    private String formatMoney(long amount) {
        return NumberFormat
                .getNumberInstance(VIETNAMESE)
                .format(amount) + " đ";
    }

    private boolean hasService(
            @Nullable List<String> ids,
            @NonNull String serviceId
    ) {
        if (ids == null) {
            return false;
        }

        for (String id : ids) {
            if (serviceId.equalsIgnoreCase(id)) {
                return true;
            }
        }

        return false;
    }

    @Nullable
    private String normalizeValue(
            @Nullable String value
    ) {
        return isBlank(value)
                ? null
                : value.trim();
    }

    private boolean isValidUuid(
            @Nullable String value
    ) {
        return value != null
                && UUID_PATTERN.matcher(value).matches();
    }

    private boolean isBlank(
            @Nullable String value
    ) {
        return value == null
                || value.trim().isEmpty();
    }

    @NonNull
    private String getHttpError(int statusCode) {
        if (statusCode == 400) {
            return "Thông tin gửi lên Backend không hợp lệ.";
        }

        if (statusCode == 401) {
            return "Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.";
        }

        if (statusCode == 403) {
            return "Tài khoản không có quyền đặt lịch.";
        }

        if (statusCode == 404) {
            return "Barber, chi nhánh hoặc dịch vụ không còn tồn tại.";
        }

        if (statusCode == 409) {
            return "Khung giờ đã chọn có xung đột hoặc không còn khả dụng.";
        }

        if (statusCode == 429) {
            return "Bạn đang gửi quá nhiều yêu cầu. Vui lòng thử lại sau.";
        }

        if (statusCode >= 500) {
            return "Máy chủ gặp sự cố. Vui lòng thử lại sau.";
        }

        return "Yêu cầu không thành công (HTTP "
                + statusCode
                + ").";
    }

    private void showFailureDialog(
            @NonNull String error
    ) {
        if (isFinishing() || isDestroyed()) {
            return;
        }

        txtConfirmBookingStatus.setText(error);

        new MaterialAlertDialogBuilder(this)
                .setTitle("Đặt lịch chưa thành công")
                .setMessage(error)
                .setPositiveButton(
                        "Đã hiểu",
                        (dialog, which) -> dialog.dismiss()
                )
                .show();
    }

    private void showToast(
            @NonNull String text
    ) {
        Toast.makeText(
                this,
                text,
                Toast.LENGTH_SHORT
        ).show();
    }

    private void showErrorAndFinish(
            @NonNull String text
    ) {
        showToast(text);
        finish();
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

        policyRequestVersion++;
        cancelSalonSettingsRequest();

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
}