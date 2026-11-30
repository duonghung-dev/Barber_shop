
package com.example.barber_shop.ui.customer.booking;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.model.Booking;
import com.example.barber_shop.data.remote.client.RetrofitClient;
import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.BarberResponse;
import com.example.barber_shop.data.remote.dto.response.BranchResponse;
import com.example.barber_shop.data.remote.dto.response.ServiceResponse;
import com.example.barber_shop.data.repository.BarberRepository;
import com.example.barber_shop.data.repository.BranchRepository;
import com.example.barber_shop.data.repository.ServiceRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.example.barber_shop.ui.customer.service.CustomerServiceListActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;
import com.google.gson.annotations.SerializedName;

import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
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
import retrofit2.http.GET;

public class CustomerMyBookingsActivity extends AppCompatActivity {

    private static final int FILTER_ALL = 0;
    private static final int FILTER_UPCOMING = 1;
    private static final int FILTER_HISTORY = 2;
    private static final String STATE_FILTER = "state_booking_filter";
    private static final Locale VIETNAMESE = new Locale("vi", "VN");
    private static final TimeZone VIETNAM_TIMEZONE = TimeZone.getTimeZone("Asia/Ho_Chi_Minh");
    private static final Pattern UUID_PATTERN = Pattern.compile(
            "^[0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}$"
    );

    private MaterialToolbar toolbarCustomerMyBookings;
    private ChipGroup chipGroupCustomerBookingFilters;
    private TextView txtCustomerBookingCount;
    private RecyclerView recyclerCustomerBookings;
    private LinearLayout layoutEmptyCustomerBookings;
    private TextView txtEmptyCustomerBookingsTitle;
    private TextView txtEmptyCustomerBookingsSubtitle;
    private ProgressBar progressCustomerBookings;
    private MaterialButton btnCustomerCreateNewBooking;

    private SessionManager sessionManager;
    private CustomerBookingAdapter bookingAdapter;
    private final List<BookingItemResponse> bookingRecords = new ArrayList<>();
    private final List<Booking> allBookings = new ArrayList<>();
    private final Map<String, String> branchNames = new HashMap<>();
    private final Map<String, String> serviceNames = new HashMap<>();
    private final Map<String, String> barberNames = new HashMap<>();
    private Call<ApiResponse<List<BookingItemResponse>>> bookingCall;
    private int currentFilter = FILTER_ALL;
    private int loadRequestVersion;
    private boolean isLoading;
    private boolean isRedirectingToLogin;
    private boolean hasLoadError;

    private interface MyBookingsApi {
        @GET("bookings/me")
        Call<ApiResponse<List<BookingItemResponse>>> getMyBookings();
    }

    private static final class BookingItemResponse {
        @SerializedName("id") private String id;
        @SerializedName("customerId") private String customerId;
        @SerializedName("branchId") private String branchId;
        @SerializedName("serviceId") private String serviceId;
        @SerializedName("barberId") private String barberId;
        @SerializedName("startAt") private String startAt;
        @SerializedName("endAt") private String endAt;
        @SerializedName("status") private String status;
        @SerializedName("finalPrice") private long finalPrice;
        @SerializedName("createdAt") private String createdAt;
    }

    private static final class ServerBooking extends Booking {
        private final String serverStatus;
        private final long startMillis;

        private ServerBooking(BookingItemResponse source, String branchName,
                              String serviceName, String barberName,
                              String date, String time, int duration,
                              long createdMillis, long startMillis) {
            super(source.id, source.customerId, source.branchId,
                    source.serviceId, source.barberId, branchName,
                    serviceName, barberName, date, time, duration,
                    source.finalPrice, getSupportedStatus(source.status), createdMillis);
            this.serverStatus = source.status;
            this.startMillis = startMillis;
        }

        private static String getSupportedStatus(String status) {
            if (Booking.STATUS_PENDING.equals(status)
                    || Booking.STATUS_CONFIRMED.equals(status)
                    || Booking.STATUS_COMPLETED.equals(status)
                    || Booking.STATUS_CANCELLED.equals(status)) {
                return status;
            }
            return Booking.STATUS_CONFIRMED;
        }

        @Override
        public String getStatus() {
            return serverStatus;
        }

        @Override
        public String getStatusDisplayName() {
            if ("IN_PROGRESS".equals(serverStatus)) {
                return "Đang thực hiện";
            }
            if (Booking.STATUS_PENDING.equals(serverStatus)
                    || Booking.STATUS_CONFIRMED.equals(serverStatus)
                    || Booking.STATUS_COMPLETED.equals(serverStatus)
                    || Booking.STATUS_CANCELLED.equals(serverStatus)) {
                return super.getStatusDisplayName();
            }
            return "Trạng thái: " + serverStatus;
        }

        @Override
        public boolean isActive() {
            return Booking.STATUS_PENDING.equals(serverStatus)
                    || Booking.STATUS_CONFIRMED.equals(serverStatus);
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        sessionManager = new SessionManager(this);
        if (!ensureCustomerSession()) {
            return;
        }
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_customer_my_bookings);
        setupWindowInsets();
        initViews();
        setupRecyclerView();
        setupListeners();
        if (savedInstanceState != null) {
            currentFilter = savedInstanceState.getInt(STATE_FILTER, FILTER_ALL);
        }
        if (currentFilter < FILTER_ALL || currentFilter > FILTER_HISTORY) {
            currentFilter = FILTER_ALL;
        }
        chipGroupCustomerBookingFilters.check(
                currentFilter == FILTER_UPCOMING
                        ? R.id.chipCustomerBookingUpcoming
                        : currentFilter == FILTER_HISTORY
                          ? R.id.chipCustomerBookingHistory
                          : R.id.chipCustomerBookingAll
        );
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!isFinishing() && !isRedirectingToLogin && ensureCustomerSession()) {
            loadBookings();
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_FILTER, currentFilter);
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
        View root = findViewById(R.id.customerMyBookingsRoot);
        int left = root.getPaddingLeft();
        int top = root.getPaddingTop();
        int right = root.getPaddingRight();
        int bottom = root.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, windowInsets) -> {
            Insets insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(left + insets.left, top + insets.top,
                    right + insets.right, bottom + insets.bottom);
            return windowInsets;
        });
        ViewCompat.requestApplyInsets(root);
    }

    private void initViews() {
        toolbarCustomerMyBookings = findViewById(R.id.toolbarCustomerMyBookings);
        chipGroupCustomerBookingFilters = findViewById(R.id.chipGroupCustomerBookingFilters);
        txtCustomerBookingCount = findViewById(R.id.txtCustomerBookingCount);
        recyclerCustomerBookings = findViewById(R.id.recyclerCustomerBookings);
        layoutEmptyCustomerBookings = findViewById(R.id.layoutEmptyCustomerBookings);
        txtEmptyCustomerBookingsTitle = findViewById(R.id.txtEmptyCustomerBookingsTitle);
        txtEmptyCustomerBookingsSubtitle = findViewById(R.id.txtEmptyCustomerBookingsSubtitle);
        progressCustomerBookings = findViewById(R.id.progressCustomerBookings);
        btnCustomerCreateNewBooking = findViewById(R.id.btnCustomerCreateNewBooking);
    }

    private void setupRecyclerView() {
        bookingAdapter = new CustomerBookingAdapter(this::showBookingDetails);
        recyclerCustomerBookings.setLayoutManager(new LinearLayoutManager(this));
        recyclerCustomerBookings.setAdapter(bookingAdapter);
    }

    private void setupListeners() {
        toolbarCustomerMyBookings.setNavigationOnClickListener(v -> finish());
        chipGroupCustomerBookingFilters.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) {
                return;
            }
            int id = checkedIds.get(0);
            currentFilter = id == R.id.chipCustomerBookingUpcoming
                    ? FILTER_UPCOMING
                    : id == R.id.chipCustomerBookingHistory
                      ? FILTER_HISTORY : FILTER_ALL;
            if (!isLoading && !hasLoadError) {
                applyBookingFilter();
            }
        });
        btnCustomerCreateNewBooking.setOnClickListener(v -> openNewBooking());
    }

    private void loadBookings() {
        if (!ensureCustomerSession()) {
            return;
        }
        final String userId = normalizeValue(sessionManager.getUserId());
        if (!isValidUuid(userId)) {
            showLoadingError("Không tìm thấy mã Customer hợp lệ.");
            return;
        }
        final int version = ++loadRequestVersion;
        if (bookingCall != null) {
            bookingCall.cancel();
        }
        isLoading = true;
        hasLoadError = false;
        bookingRecords.clear();
        allBookings.clear();
        branchNames.clear();
        serviceNames.clear();
        barberNames.clear();
        bookingAdapter.submitList(new ArrayList<>());
        progressCustomerBookings.setVisibility(View.VISIBLE);
        recyclerCustomerBookings.setVisibility(View.GONE);
        layoutEmptyCustomerBookings.setVisibility(View.GONE);
        txtCustomerBookingCount.setText("Đang tải lịch hẹn...");
        clearRetryAction();

        try {
            MyBookingsApi api = RetrofitClient.getAuthenticatedInstance(this)
                    .create(MyBookingsApi.class);
            bookingCall = api.getMyBookings();
            bookingCall.enqueue(new Callback<ApiResponse<List<BookingItemResponse>>>() {
                @Override
                public void onResponse(
                        @NonNull Call<ApiResponse<List<BookingItemResponse>>> call,
                        @NonNull Response<ApiResponse<List<BookingItemResponse>>> response) {
                    if (!isCurrentRequest(version, userId)) {
                        return;
                    }
                    ApiResponse<List<BookingItemResponse>> body = response.body();
                    if (!response.isSuccessful()) {
                        showLoadingError(getHttpError(response.code()));
                        return;
                    }
                    if (body == null || !body.isSuccess() || body.getData() == null) {
                        showLoadingError("Backend trả về danh sách lịch hẹn không hợp lệ.");
                        return;
                    }
                    for (BookingItemResponse item : body.getData()) {
                        if (!isValidBookingRecord(item, userId)) {
                            showLoadingError("Dữ liệu lịch hẹn từ Backend chưa đầy đủ hoặc không hợp lệ.");
                            return;
                        }
                    }
                    bookingRecords.clear();
                    bookingRecords.addAll(body.getData());
                    isLoading = false;
                    progressCustomerBookings.setVisibility(View.GONE);
                    rebuildBookingList();
                    if (!bookingRecords.isEmpty()) {
                        loadDisplayNames(version, userId);
                    }
                }

                @Override
                public void onFailure(
                        @NonNull Call<ApiResponse<List<BookingItemResponse>>> call,
                        @NonNull Throwable throwable) {
                    if (isCurrentRequest(version, userId) && !call.isCanceled()) {
                        showLoadingError("Không thể kết nối Backend để tải danh sách lịch hẹn.");
                    }
                }
            });
        } catch (RuntimeException exception) {
            if (isCurrentRequest(version, userId)) {
                showLoadingError("Không thể khởi tạo yêu cầu tải lịch hẹn.");
            }
        }
    }

    private boolean isValidBookingRecord(@Nullable BookingItemResponse item,
                                         @NonNull String userId) {
        if (item == null || !isValidUuid(item.id)
                || !userId.equalsIgnoreCase(item.customerId)
                || !isValidUuid(item.branchId)
                || !isValidUuid(item.serviceId)
                || !isValidUuid(item.barberId)
                || isBlank(item.status) || item.finalPrice < 0) {
            return false;
        }
        Date start = parseIsoDate(item.startAt);
        Date end = parseIsoDate(item.endAt);
        return start != null && end != null && end.after(start);
    }

    private void loadDisplayNames(int version, @NonNull String userId) {
        BranchRepository.getPublicBranches(new BranchRepository.PublicBranchesCallback() {
            @Override
            public void onSuccess(@NonNull List<BranchResponse> branches) {
                if (!isCurrentRequest(version, userId)) {
                    return;
                }
                branchNames.clear();
                for (BranchResponse branch : branches) {
                    if (branch != null && isValidUuid(branch.getId())
                            && !isBlank(branch.getName())) {
                        branchNames.put(normalizeKey(branch.getId()), branch.getName());
                    }
                }
                rebuildBookingList();
            }

            @Override
            public void onError(@NonNull String message) {
            }
        });

        ServiceRepository.getPublicServices(new ServiceRepository.PublicServicesCallback() {
            @Override
            public void onSuccess(@NonNull List<ServiceResponse> services) {
                if (!isCurrentRequest(version, userId)) {
                    return;
                }
                serviceNames.clear();
                for (ServiceResponse service : services) {
                    if (service != null && isValidUuid(service.getId())
                            && !isBlank(service.getName())) {
                        serviceNames.put(normalizeKey(service.getId()), service.getName());
                    }
                }
                rebuildBookingList();
            }

            @Override
            public void onError(@NonNull String message) {
            }
        });

        BarberRepository.getPublicBarbers(new BarberRepository.PublicBarbersCallback() {
            @Override
            public void onSuccess(@NonNull List<BarberResponse> barbers) {
                if (!isCurrentRequest(version, userId)) {
                    return;
                }
                barberNames.clear();
                for (BarberResponse barber : barbers) {
                    if (barber != null && isValidUuid(barber.getId())
                            && !isBlank(barber.getName())) {
                        barberNames.put(normalizeKey(barber.getId()), barber.getName());
                    }
                }
                rebuildBookingList();
            }

            @Override
            public void onError(@NonNull String message) {
            }
        });
    }

    private void rebuildBookingList() {
        allBookings.clear();
        for (BookingItemResponse item : bookingRecords) {
            Date start = parseIsoDate(item.startAt);
            Date end = parseIsoDate(item.endAt);
            if (start == null || end == null) {
                continue;
            }
            String branchName = branchNames.get(normalizeKey(item.branchId));
            String serviceName = serviceNames.get(normalizeKey(item.serviceId));
            String barberName = barberNames.get(normalizeKey(item.barberId));
            SimpleDateFormat dateFormatter = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            SimpleDateFormat timeFormatter = new SimpleDateFormat("HH:mm", Locale.US);
            dateFormatter.setTimeZone(VIETNAM_TIMEZONE);
            timeFormatter.setTimeZone(VIETNAM_TIMEZONE);
            long duration = (end.getTime() - start.getTime()) / 60000L;
            Date createdAt = parseIsoDate(item.createdAt);
            long createdMillis = createdAt != null
                    ? createdAt.getTime() : System.currentTimeMillis();
            allBookings.add(new ServerBooking(
                    item,
                    branchName != null ? branchName : "Chi nhánh (" + item.branchId + ")",
                    serviceName != null ? serviceName : "Dịch vụ (" + item.serviceId + ")",
                    barberName != null ? barberName : "Barber (" + item.barberId + ")",
                    dateFormatter.format(start),
                    timeFormatter.format(start),
                    (int) Math.min(Integer.MAX_VALUE, duration),
                    createdMillis,
                    start.getTime()
            ));
        }
        applyBookingFilter();
    }

    private void applyBookingFilter() {
        if (isLoading || hasLoadError) {
            return;
        }
        List<Booking> filtered = new ArrayList<>();
        for (Booking booking : allBookings) {
            boolean upcoming = isUpcomingBooking(booking);
            if (currentFilter == FILTER_ALL
                    || currentFilter == FILTER_UPCOMING && upcoming
                    || currentFilter == FILTER_HISTORY && !upcoming) {
                filtered.add(booking);
            }
        }
        bookingAdapter.submitList(filtered);
        txtCustomerBookingCount.setText(
                String.format(VIETNAMESE, "%d lịch hẹn", filtered.size())
        );
        if (filtered.isEmpty()) {
            recyclerCustomerBookings.setVisibility(View.GONE);
            showEmptyState();
        } else {
            layoutEmptyCustomerBookings.setVisibility(View.GONE);
            recyclerCustomerBookings.setVisibility(View.VISIBLE);
        }
    }

    private boolean isUpcomingBooking(@NonNull Booking booking) {
        return booking.isActive() && booking instanceof ServerBooking
                && ((ServerBooking) booking).startMillis > System.currentTimeMillis();
    }

    private void showEmptyState() {
        layoutEmptyCustomerBookings.setVisibility(View.VISIBLE);
        clearRetryAction();
        if (currentFilter == FILTER_UPCOMING) {
            txtEmptyCustomerBookingsTitle.setText("Không có lịch hẹn sắp tới");
            txtEmptyCustomerBookingsSubtitle.setText(
                    "Bạn chưa có lịch hẹn nào đang chờ trong thời gian tới."
            );
        } else if (currentFilter == FILTER_HISTORY) {
            txtEmptyCustomerBookingsTitle.setText("Chưa có lịch sử đặt lịch");
            txtEmptyCustomerBookingsSubtitle.setText(
                    "Các lịch đã hoàn thành, đã hủy hoặc đã qua giờ sẽ xuất hiện tại đây."
            );
        } else {
            txtEmptyCustomerBookingsTitle.setText("Chưa có lịch hẹn");
            txtEmptyCustomerBookingsSubtitle.setText(
                    "Bạn có thể bắt đầu đặt lịch để trải nghiệm dịch vụ."
            );
        }
    }

    private void showLoadingError(@NonNull String message) {
        isLoading = false;
        hasLoadError = true;
        progressCustomerBookings.setVisibility(View.GONE);
        recyclerCustomerBookings.setVisibility(View.GONE);
        layoutEmptyCustomerBookings.setVisibility(View.VISIBLE);
        txtCustomerBookingCount.setText("Không thể tải lịch hẹn");
        txtEmptyCustomerBookingsTitle.setText("Đã xảy ra lỗi");
        txtEmptyCustomerBookingsSubtitle.setText(message + "\nChạm để thử lại.");
        layoutEmptyCustomerBookings.setClickable(true);
        layoutEmptyCustomerBookings.setOnClickListener(v -> loadBookings());
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private void clearRetryAction() {
        layoutEmptyCustomerBookings.setOnClickListener(null);
        layoutEmptyCustomerBookings.setClickable(false);
    }

    private void showBookingDetails(@Nullable Booking booking) {
        if (booking == null || !ensureCustomerSession()) {
            return;
        }
        String userId = normalizeValue(sessionManager.getUserId());
        if (userId == null || !userId.equalsIgnoreCase(booking.getCustomerId())) {
            Toast.makeText(this, "Bạn không có quyền xem lịch hẹn này.",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        String bookingId = normalizeValue(booking.getBookingCode());
        if (!isValidUuid(bookingId)) {
            Toast.makeText(this, "Mã lịch hẹn không hợp lệ.", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(this, CustomerBookingDetailActivity.class);
        intent.putExtra(CustomerBookingDetailActivity.EXTRA_BOOKING_CODE, bookingId);
        startActivity(intent);
    }

    private void openNewBooking() {
        if (!ensureCustomerSession()) {
            return;
        }
        Intent intent = new Intent(this, CustomerServiceListActivity.class);
        intent.putExtra(CustomerServiceListActivity.EXTRA_BOOKING_MODE, true);
        startActivity(intent);
    }

    private boolean isCurrentRequest(int version, @NonNull String userId) {
        return !isFinishing() && !isDestroyed() && !isRedirectingToLogin
                && version == loadRequestVersion
                && sessionManager.isCustomer()
                && sessionManager.hasAuthenticatedSession()
                && userId.equalsIgnoreCase(sessionManager.getUserId());
    }

    private boolean ensureCustomerSession() {
        if (sessionManager.isCustomer() && sessionManager.hasAuthenticatedSession()) {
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
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    @NonNull
    private String getHttpError(int code) {
        if (code == 401) return "Phiên đăng nhập không còn hợp lệ. Vui lòng đăng nhập lại.";
        if (code == 403) return "Tài khoản không có quyền xem danh sách lịch hẹn.";
        if (code == 429) return "Bạn đang gửi quá nhiều yêu cầu. Vui lòng thử lại sau.";
        if (code >= 500) return "Máy chủ đang gặp sự cố khi tải lịch hẹn.";
        return "Không thể tải lịch hẹn (HTTP " + code + ").";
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

    @NonNull
    private String normalizeKey(@Nullable String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }
}
