
package com.example.barber_shop.ui.customer.booking;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.util.TypedValue;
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
import com.example.barber_shop.data.repository.BarberRepository;
import com.example.barber_shop.data.repository.BranchRepository;
import com.example.barber_shop.data.repository.ServiceRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.gson.annotations.SerializedName;

import java.text.NumberFormat;
import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import java.util.regex.Pattern;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import retrofit2.http.GET;
import retrofit2.http.Path;

public class CustomerBookingSuccessActivity extends AppCompatActivity {

    public static final String EXTRA_BOOKING_CODE = "extra_booking_code";
    public static final String EXTRA_BOOKING_ID = EXTRA_BOOKING_CODE;

    private static final Pattern UUID_PATTERN = Pattern.compile(
            "^[0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}$"
    );

    private static final Locale VIETNAMESE = new Locale("vi", "VN");
    private static final TimeZone VIETNAM_TIMEZONE =
            TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    private MaterialToolbar toolbarCustomerBookingSuccess;
    private TextView txtSuccessBookingCode;
    private TextView txtSuccessBookingStatus;
    private TextView txtSuccessBranchName;
    private TextView txtSuccessServiceName;
    private TextView txtSuccessBarberName;
    private TextView txtSuccessBookingDate;
    private TextView txtSuccessBookingTime;
    private TextView txtSuccessDuration;
    private TextView txtSuccessTotalPrice;
    private TextView txtSuccessNotice;
    private MaterialButton btnSuccessCopyCode;
    private MaterialButton btnSuccessBackHome;

    private SessionManager sessionManager;
    private BookingDetailResponse currentBooking;
    private String currentBookingId;
    private Call<ApiResponse<BookingDetailResponse>> bookingCall;
    private boolean isLoading;
    private boolean hasResumed;
    private boolean isRedirectingToLogin;
    private int loadRequestVersion;

    private interface BookingSuccessApi {
        @GET("bookings/me/{id}")
        Call<ApiResponse<BookingDetailResponse>> getMyBookingById(
                @Path("id") String bookingId
        );
    }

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

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);

        if (!ensureCustomerSession()) {
            return;
        }

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_customer_booking_success);

        setupWindowInsets();
        initViews();
        setupListeners();

        currentBookingId = normalizeValue(
                getIntent().getStringExtra(EXTRA_BOOKING_CODE)
        );

        if (!isValidUuid(currentBookingId)) {
            showLoadError("Mã lịch hẹn không đúng định dạng UUID.");
            return;
        }

        loadBookingDetail();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (isFinishing() || isRedirectingToLogin || !ensureCustomerSession()) {
            return;
        }

        if (hasResumed && !isLoading && isValidUuid(currentBookingId)) {
            loadBookingDetail();
        }

        hasResumed = true;
    }

    @Override
    protected void onDestroy() {
        loadRequestVersion++;

        if (bookingCall != null) {
            bookingCall.cancel();
        }

        super.onDestroy();
    }

    private void setupWindowInsets() {
        View root = findViewById(R.id.customerBookingSuccessRoot);

        final int left = root.getPaddingLeft();
        final int top = root.getPaddingTop();
        final int right = root.getPaddingRight();
        final int bottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(root, (view, windowInsets) -> {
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
        });

        ViewCompat.requestApplyInsets(root);
    }

    private void initViews() {
        toolbarCustomerBookingSuccess = findViewById(R.id.toolbarCustomerBookingSuccess);
        txtSuccessBookingCode = findViewById(R.id.txtSuccessBookingCode);
        txtSuccessBookingStatus = findViewById(R.id.txtSuccessBookingStatus);
        txtSuccessBranchName = findViewById(R.id.txtSuccessBranchName);
        txtSuccessServiceName = findViewById(R.id.txtSuccessServiceName);
        txtSuccessBarberName = findViewById(R.id.txtSuccessBarberName);
        txtSuccessBookingDate = findViewById(R.id.txtSuccessBookingDate);
        txtSuccessBookingTime = findViewById(R.id.txtSuccessBookingTime);
        txtSuccessDuration = findViewById(R.id.txtSuccessDuration);
        txtSuccessTotalPrice = findViewById(R.id.txtSuccessTotalPrice);
        txtSuccessNotice = findViewById(R.id.txtSuccessNotice);
        btnSuccessCopyCode = findViewById(R.id.btnSuccessCopyCode);
        btnSuccessBackHome = findViewById(R.id.btnSuccessBackHome);

        txtSuccessBookingCode.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f);
    }

    private void setupListeners() {
        toolbarCustomerBookingSuccess.setNavigationOnClickListener(
                v -> openCustomerHome()
        );

        btnSuccessCopyCode.setOnClickListener(v -> copyBookingCode());
        btnSuccessBackHome.setOnClickListener(v -> openCustomerHome());

        getOnBackPressedDispatcher().addCallback(
                this,
                new OnBackPressedCallback(true) {
                    @Override
                    public void handleOnBackPressed() {
                        openCustomerHome();
                    }
                }
        );
    }

    private void loadBookingDetail() {
        if (!ensureCustomerSession() || !isValidUuid(currentBookingId)) {
            return;
        }

        final String userId = sessionManager.getUserId();
        final int version = ++loadRequestVersion;

        if (bookingCall != null) {
            bookingCall.cancel();
        }

        currentBooking = null;
        isLoading = true;
        showLoading();

        try {
            BookingSuccessApi api = RetrofitClient
                    .getAuthenticatedInstance(this)
                    .create(BookingSuccessApi.class);

            bookingCall = api.getMyBookingById(currentBookingId);

            bookingCall.enqueue(new Callback<ApiResponse<BookingDetailResponse>>() {
                @Override
                public void onResponse(
                        @NonNull Call<ApiResponse<BookingDetailResponse>> call,
                        @NonNull Response<ApiResponse<BookingDetailResponse>> response
                ) {
                    if (!isCurrentRequest(version, userId)) {
                        return;
                    }

                    ApiResponse<BookingDetailResponse> body = response.body();

                    if (!response.isSuccessful()) {
                        showLoadError(getHttpError(response.code()));
                        return;
                    }

                    if (body == null || !body.isSuccess()
                            || !isValidBooking(body.getData(), userId)) {
                        showLoadError("Thông tin lịch hẹn trả về từ Backend không hợp lệ.");
                        return;
                    }

                    currentBooking = body.getData();
                    isLoading = false;
                    displayBookingInfo();
                    loadNames(version, userId);
                }

                @Override
                public void onFailure(
                        @NonNull Call<ApiResponse<BookingDetailResponse>> call,
                        @NonNull Throwable throwable
                ) {
                    if (isCurrentRequest(version, userId) && !call.isCanceled()) {
                        showLoadError("Không thể kết nối để tải lịch hẹn từ Backend.");
                    }
                }
            });
        } catch (RuntimeException exception) {
            if (isCurrentRequest(version, userId)) {
                showLoadError("Không thể khởi tạo yêu cầu lấy chi tiết lịch hẹn.");
            }
        }
    }

    private boolean isValidBooking(
            @Nullable BookingDetailResponse booking,
            @NonNull String userId
    ) {
        if (booking == null
                || !currentBookingId.equalsIgnoreCase(booking.id)
                || !userId.equalsIgnoreCase(booking.customerId)
                || !isValidUuid(booking.branchId)
                || !isValidUuid(booking.serviceId)
                || !isValidUuid(booking.barberId)
                || isBlank(booking.status)
                || booking.finalPrice < 0) {
            return false;
        }

        Date start = parseIsoDate(booking.startAt);
        Date end = parseIsoDate(booking.endAt);

        return start != null && end != null && end.after(start);
    }

    private void showLoading() {
        txtSuccessBookingCode.setText("Đang tải...");
        txtSuccessBookingStatus.setText("Đang xác minh...");
        txtSuccessBranchName.setText("Đang tải...");
        txtSuccessServiceName.setText("Đang tải...");
        txtSuccessBarberName.setText("Đang tải...");
        txtSuccessBookingDate.setText("--");
        txtSuccessBookingTime.setText("--:--");
        txtSuccessDuration.setText("-- phút");
        txtSuccessTotalPrice.setText("-- đ");
        txtSuccessNotice.setText("Đang xác minh lịch hẹn trong PostgreSQL...");
        txtSuccessNotice.setClickable(false);
        txtSuccessNotice.setOnClickListener(null);
        btnSuccessCopyCode.setEnabled(false);
    }

    private void displayBookingInfo() {
        if (currentBooking == null) {
            return;
        }

        Date start = parseIsoDate(currentBooking.startAt);
        Date end = parseIsoDate(currentBooking.endAt);

        txtSuccessBookingCode.setText(currentBooking.id);
        txtSuccessBookingStatus.setText(getStatusDisplayName(currentBooking.status));
        txtSuccessBranchName.setText("Đang tải tên chi nhánh...");
        txtSuccessServiceName.setText("Đang tải tên dịch vụ...");
        txtSuccessBarberName.setText("Đang tải tên Barber...");
        txtSuccessBookingDate.setText(formatDate(start, "EEEE, dd/MM/yyyy"));
        txtSuccessBookingTime.setText(formatDate(start, "HH:mm"));

        if (start != null && end != null) {
            long minutes = (end.getTime() - start.getTime()) / 60000L;
            txtSuccessDuration.setText(minutes > 0 ? minutes + " phút" : "-- phút");
        }

        txtSuccessTotalPrice.setText(
                NumberFormat.getNumberInstance(VIETNAMESE)
                        .format(currentBooking.finalPrice) + " đ"
        );

        txtSuccessNotice.setText(
                "Lịch hẹn đã được xác minh từ Backend. Trạng thái hiện tại: "
                        + getStatusDisplayName(currentBooking.status)
                        + ". Bạn có thể sao chép mã UUID để tra cứu lịch hẹn."
        );

        btnSuccessCopyCode.setEnabled(true);
    }

    private void loadNames(int version, @NonNull String userId) {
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
                    public void onSuccess(@NonNull BranchResponse branch) {
                        if (isCurrentRequest(version, userId)
                                && branchId.equalsIgnoreCase(branch.getId())) {
                            txtSuccessBranchName.setText(
                                    isBlank(branch.getName())
                                            ? "Chi nhánh (" + branchId + ")"
                                            : branch.getName()
                            );
                        }
                    }

                    @Override
                    public void onError(@NonNull String message) {
                        if (isCurrentRequest(version, userId)) {
                            txtSuccessBranchName.setText("Chi nhánh (" + branchId + ")");
                        }
                    }
                }
        );

        ServiceRepository.getPublicServiceById(
                serviceId,
                new ServiceRepository.PublicServiceCallback() {
                    @Override
                    public void onSuccess(@NonNull ServiceResponse service) {
                        if (isCurrentRequest(version, userId)
                                && serviceId.equalsIgnoreCase(service.getId())) {
                            txtSuccessServiceName.setText(
                                    isBlank(service.getName())
                                            ? "Dịch vụ (" + serviceId + ")"
                                            : service.getName()
                            );
                        }
                    }

                    @Override
                    public void onError(@NonNull String message) {
                        if (isCurrentRequest(version, userId)) {
                            txtSuccessServiceName.setText("Dịch vụ (" + serviceId + ")");
                        }
                    }
                }
        );

        BarberRepository.getPublicBarberById(
                barberId,
                new BarberRepository.PublicBarberCallback() {
                    @Override
                    public void onSuccess(@NonNull BarberResponse barber) {
                        if (isCurrentRequest(version, userId)
                                && barberId.equalsIgnoreCase(barber.getId())) {
                            txtSuccessBarberName.setText(
                                    isBlank(barber.getName())
                                            ? "Barber (" + barberId + ")"
                                            : barber.getName()
                            );
                        }
                    }

                    @Override
                    public void onError(@NonNull String message) {
                        if (isCurrentRequest(version, userId)) {
                            txtSuccessBarberName.setText("Barber (" + barberId + ")");
                        }
                    }
                }
        );
    }

    private void showLoadError(@NonNull String message) {
        isLoading = false;
        currentBooking = null;
        txtSuccessBookingCode.setText("--");
        txtSuccessBookingStatus.setText("Chưa thể xác minh lịch hẹn");
        txtSuccessBranchName.setText("--");
        txtSuccessServiceName.setText("--");
        txtSuccessBarberName.setText("--");
        txtSuccessBookingDate.setText("--");
        txtSuccessBookingTime.setText("--:--");
        txtSuccessDuration.setText("-- phút");
        txtSuccessTotalPrice.setText("-- đ");
        btnSuccessCopyCode.setEnabled(false);
        txtSuccessNotice.setText(message + "\nChạm để thử tải lại.");
        txtSuccessNotice.setClickable(true);
        txtSuccessNotice.setOnClickListener(
                v -> {
                    if (!isLoading && isValidUuid(currentBookingId)) {
                        loadBookingDetail();
                    }
                }
        );
    }

    private void copyBookingCode() {
        if (currentBooking == null || !ensureCustomerSession()) {
            Toast.makeText(this, "Chưa có mã lịch hẹn để sao chép.", Toast.LENGTH_SHORT).show();
            return;
        }

        ClipboardManager clipboard = (ClipboardManager) getSystemService(
                Context.CLIPBOARD_SERVICE
        );

        if (clipboard == null) {
            Toast.makeText(this, "Không thể truy cập bộ nhớ tạm.", Toast.LENGTH_SHORT).show();
            return;
        }

        clipboard.setPrimaryClip(
                ClipData.newPlainText("Mã lịch hẹn", currentBooking.id)
        );

        Toast.makeText(this, "Đã sao chép mã lịch hẹn.", Toast.LENGTH_SHORT).show();
    }

    private void openCustomerHome() {
        Intent launchIntent = getPackageManager().getLaunchIntentForPackage(
                getPackageName()
        );

        if (launchIntent != null) {
            launchIntent.addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK
            );
            startActivity(launchIntent);
            finish();
        } else {
            finishAffinity();
        }
    }

    private void openLogin() {
        if (isRedirectingToLogin) {
            return;
        }

        isRedirectingToLogin = true;
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK
        );
        startActivity(intent);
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

    private boolean isCurrentRequest(int version, @NonNull String userId) {
        return !isFinishing()
                && !isDestroyed()
                && !isRedirectingToLogin
                && version == loadRequestVersion
                && sessionManager.isCustomer()
                && sessionManager.hasAuthenticatedSession()
                && userId.equals(sessionManager.getUserId());
    }

    @NonNull
    private String getStatusDisplayName(@Nullable String status) {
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
                return "Hoàn thành";
            case "CANCELLED":
                return "Đã hủy";
            default:
                return status;
        }
    }

    @Nullable
    private Date parseIsoDate(@Nullable String value) {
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
            SimpleDateFormat parser = new SimpleDateFormat(pattern, Locale.US);
            parser.setTimeZone(TimeZone.getTimeZone("UTC"));
            parser.setLenient(false);
            ParsePosition position = new ParsePosition(0);
            Date parsed = parser.parse(value, position);

            if (parsed != null && position.getIndex() == value.length()) {
                return parsed;
            }
        }

        return null;
    }

    @NonNull
    private String formatDate(@Nullable Date date, @NonNull String pattern) {
        if (date == null) {
            return "--";
        }

        SimpleDateFormat formatter = new SimpleDateFormat(pattern, VIETNAMESE);
        formatter.setTimeZone(VIETNAM_TIMEZONE);
        return formatter.format(date);
    }

    @NonNull
    private String getHttpError(int code) {
        if (code == 400) {
            return "Mã lịch hẹn không hợp lệ.";
        }
        if (code == 401) {
            return "Phiên đăng nhập không hợp lệ. Vui lòng đăng nhập lại.";
        }
        if (code == 403) {
            return "Bạn không có quyền xem lịch hẹn này.";
        }
        if (code == 404) {
            return "Không tìm thấy lịch hẹn thuộc tài khoản của bạn.";
        }
        if (code >= 500) {
            return "Máy chủ gặp sự cố khi tải lịch hẹn.";
        }
        return "Không thể tải lịch hẹn (HTTP " + code + ").";
    }

    private boolean isValidUuid(@Nullable String value) {
        return value != null && UUID_PATTERN.matcher(value.trim()).matches();
    }

    private boolean isBlank(@Nullable String value) {
        return value == null || value.trim().isEmpty();
    }

    @Nullable
    private String normalizeValue(@Nullable String value) {
        return isBlank(value) ? null : value.trim();
    }
}
