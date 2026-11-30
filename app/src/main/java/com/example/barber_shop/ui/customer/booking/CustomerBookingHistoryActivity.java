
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
import java.util.Collections;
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

public class CustomerBookingHistoryActivity extends AppCompatActivity {

    private static final int FILTER_ALL = 0;
    private static final int FILTER_COMPLETED = 1;
    private static final int FILTER_CANCELLED = 2;
    private static final int FILTER_OVERDUE = 3;
    private static final String STATE_CURRENT_FILTER = "state_current_history_filter";
    private static final Locale VIETNAMESE = new Locale("vi", "VN");
    private static final TimeZone VIETNAM_TIMEZONE = TimeZone.getTimeZone("Asia/Ho_Chi_Minh");
    private static final Pattern UUID_PATTERN = Pattern.compile(
            "^[0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}$"
    );

    private MaterialToolbar toolbarCustomerBookingHistory;
    private TextView txtCustomerHistoryTotal;
    private TextView txtCustomerHistoryCount;
    private ChipGroup chipGroupCustomerHistoryFilters;
    private RecyclerView recyclerCustomerBookingHistory;
    private LinearLayout layoutEmptyCustomerBookingHistory;
    private TextView txtEmptyCustomerHistoryTitle;
    private TextView txtEmptyCustomerHistorySubtitle;
    private MaterialButton btnCustomerHistoryExploreServices;
    private ProgressBar progressCustomerBookingHistory;

    private SessionManager sessionManager;
    private CustomerBookingAdapter bookingAdapter;
    private final List<BookingItemResponse> bookingRecords = new ArrayList<>();
    private final List<HistoryBooking> allHistoryBookings = new ArrayList<>();
    private final Map<String, String> branchNames = new HashMap<>();
    private final Map<String, String> serviceNames = new HashMap<>();
    private final Map<String, String> barberNames = new HashMap<>();
    private Call<ApiResponse<List<BookingItemResponse>>> historyCall;
    private int currentFilter = FILTER_ALL;
    private int loadRequestVersion;
    private boolean isLoading;
    private boolean hasLoadError;
    private boolean isRedirectingToLogin;

    private interface BookingHistoryApi {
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

    private static final class HistoryBooking extends Booking {
        private final String serverStatus;
        private final long startMillis;
        private final boolean overdue;

        private HistoryBooking(
                @NonNull BookingItemResponse item,
                @NonNull String branchName,
                @NonNull String serviceName,
                @NonNull String barberName,
                @NonNull String date,
                @NonNull String time,
                int durationMinutes,
                long createdAtMillis,
                long startMillis,
                boolean overdue
        ) {
            super(
                    item.id,
                    item.customerId,
                    item.branchId,
                    item.serviceId,
                    item.barberId,
                    branchName,
                    serviceName,
                    barberName,
                    date,
                    time,
                    durationMinutes,
                    item.finalPrice,
                    "IN_PROGRESS".equals(item.status)
                            ? Booking.STATUS_CONFIRMED : item.status,
                    createdAtMillis
            );
            serverStatus = item.status;
            this.startMillis = startMillis;
            this.overdue = overdue;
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
            String display = super.getStatusDisplayName();
            return overdue ? display + " · Đã qua giờ" : display;
        }

        @Override
        public boolean isActive() {
            return false;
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
        setContentView(R.layout.activity_customer_booking_history);
        setupWindowInsets();
        initViews();
        setupRecyclerView();
        setupListeners();

        if (savedInstanceState != null) {
            int savedFilter = savedInstanceState.getInt(STATE_CURRENT_FILTER, FILTER_ALL);
            if (savedFilter >= FILTER_ALL && savedFilter <= FILTER_OVERDUE) {
                currentFilter = savedFilter;
            }
        }

        isLoading = true;
        chipGroupCustomerHistoryFilters.check(getChipIdForCurrentFilter());
        showLoading();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!isFinishing() && !isRedirectingToLogin && ensureCustomerSession()) {
            loadBookingHistory();
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_CURRENT_FILTER, currentFilter);
    }

    @Override
    protected void onDestroy() {
        loadRequestVersion++;
        if (historyCall != null) {
            historyCall.cancel();
        }
        super.onDestroy();
    }

    private void setupWindowInsets() {
        View root = findViewById(R.id.customerBookingHistoryRoot);
        int left = root.getPaddingLeft();
        int top = root.getPaddingTop();
        int right = root.getPaddingRight();
        int bottom = root.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(left + bars.left, top + bars.top,
                    right + bars.right, bottom + bars.bottom);
            return insets;
        });
        ViewCompat.requestApplyInsets(root);
    }

    private void initViews() {
        toolbarCustomerBookingHistory = findViewById(R.id.toolbarCustomerBookingHistory);
        txtCustomerHistoryTotal = findViewById(R.id.txtCustomerHistoryTotal);
        txtCustomerHistoryCount = findViewById(R.id.txtCustomerHistoryCount);
        chipGroupCustomerHistoryFilters = findViewById(R.id.chipGroupCustomerHistoryFilters);
        recyclerCustomerBookingHistory = findViewById(R.id.recyclerCustomerBookingHistory);
        layoutEmptyCustomerBookingHistory = findViewById(R.id.layoutEmptyCustomerBookingHistory);
        txtEmptyCustomerHistoryTitle = findViewById(R.id.txtEmptyCustomerHistoryTitle);
        txtEmptyCustomerHistorySubtitle = findViewById(R.id.txtEmptyCustomerHistorySubtitle);
        btnCustomerHistoryExploreServices = findViewById(R.id.btnCustomerHistoryExploreServices);
        progressCustomerBookingHistory = findViewById(R.id.progressCustomerBookingHistory);
    }

    private void setupRecyclerView() {
        bookingAdapter = new CustomerBookingAdapter(this::showBookingDetails);
        recyclerCustomerBookingHistory.setLayoutManager(new LinearLayoutManager(this));
        recyclerCustomerBookingHistory.setAdapter(bookingAdapter);
    }

    private void setupListeners() {
        toolbarCustomerBookingHistory.setNavigationOnClickListener(v -> finish());
        chipGroupCustomerHistoryFilters.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) {
                return;
            }
            int checkedId = checkedIds.get(0);
            if (checkedId == R.id.chipCustomerHistoryCompleted) {
                currentFilter = FILTER_COMPLETED;
            } else if (checkedId == R.id.chipCustomerHistoryCancelled) {
                currentFilter = FILTER_CANCELLED;
            } else if (checkedId == R.id.chipCustomerHistoryOverdue) {
                currentFilter = FILTER_OVERDUE;
            } else {
                currentFilter = FILTER_ALL;
            }
            if (!isLoading && !hasLoadError) {
                applyHistoryFilter();
            }
        });
        btnCustomerHistoryExploreServices.setOnClickListener(v -> openServices());
        layoutEmptyCustomerBookingHistory.setOnClickListener(v -> {
            if (hasLoadError && !isLoading) {
                loadBookingHistory();
            }
        });
    }

    private int getChipIdForCurrentFilter() {
        switch (currentFilter) {
            case FILTER_COMPLETED:
                return R.id.chipCustomerHistoryCompleted;
            case FILTER_CANCELLED:
                return R.id.chipCustomerHistoryCancelled;
            case FILTER_OVERDUE:
                return R.id.chipCustomerHistoryOverdue;
            default:
                return R.id.chipCustomerHistoryAll;
        }
    }

    private void loadBookingHistory() {
        if (!ensureCustomerSession()) {
            return;
        }
        final String customerId = normalizeValue(sessionManager.getUserId());
        if (!isValidUuid(customerId)) {
            showLoadingError("Không tìm thấy mã Customer hợp lệ.");
            return;
        }
        final int version = ++loadRequestVersion;
        if (historyCall != null) {
            historyCall.cancel();
        }
        isLoading = true;
        hasLoadError = false;
        bookingRecords.clear();
        allHistoryBookings.clear();
        branchNames.clear();
        serviceNames.clear();
        barberNames.clear();
        bookingAdapter.submitList(new ArrayList<>());
        showLoading();

        try {
            BookingHistoryApi api = RetrofitClient
                    .getAuthenticatedInstance(this)
                    .create(BookingHistoryApi.class);
            historyCall = api.getMyBookings();
            historyCall.enqueue(new Callback<ApiResponse<List<BookingItemResponse>>>() {
                @Override
                public void onResponse(
                        @NonNull Call<ApiResponse<List<BookingItemResponse>>> call,
                        @NonNull Response<ApiResponse<List<BookingItemResponse>>> response
                ) {
                    if (!isCurrentRequest(version, customerId)) {
                        return;
                    }
                    ApiResponse<List<BookingItemResponse>> body = response.body();
                    if (!response.isSuccessful()) {
                        showLoadingError(getHttpError(response.code()));
                        return;
                    }
                    if (body == null || !body.isSuccess() || body.getData() == null) {
                        showLoadingError("Backend trả về lịch sử đặt lịch không hợp lệ.");
                        return;
                    }
                    for (BookingItemResponse item : body.getData()) {
                        if (!isValidBooking(item, customerId)) {
                            showLoadingError("Một lịch hẹn từ Backend có dữ liệu không hợp lệ.");
                            return;
                        }
                    }
                    bookingRecords.addAll(body.getData());
                    isLoading = false;
                    progressCustomerBookingHistory.setVisibility(View.GONE);
                    rebuildHistoryList();
                    if (!allHistoryBookings.isEmpty()) {
                        loadDisplayNames(version, customerId);
                    }
                }

                @Override
                public void onFailure(
                        @NonNull Call<ApiResponse<List<BookingItemResponse>>> call,
                        @NonNull Throwable throwable
                ) {
                    if (isCurrentRequest(version, customerId) && !call.isCanceled()) {
                        showLoadingError("Không thể kết nối Backend để tải lịch sử đặt lịch.");
                    }
                }
            });
        } catch (RuntimeException exception) {
            if (isCurrentRequest(version, customerId)) {
                showLoadingError("Không thể khởi tạo yêu cầu tải lịch sử đặt lịch.");
            }
        }
    }

    private boolean isValidBooking(@Nullable BookingItemResponse item, @NonNull String customerId) {
        if (item == null || !isValidUuid(item.id)
                || !customerId.equalsIgnoreCase(item.customerId)
                || !isValidUuid(item.branchId)
                || !isValidUuid(item.serviceId)
                || !isValidUuid(item.barberId)
                || item.finalPrice < 0 || !isRecognizedStatus(item.status)) {
            return false;
        }
        Date start = parseIsoDate(item.startAt);
        Date end = parseIsoDate(item.endAt);
        return start != null && end != null && end.after(start);
    }

    private boolean isRecognizedStatus(@Nullable String status) {
        return Booking.STATUS_PENDING.equals(status)
                || Booking.STATUS_CONFIRMED.equals(status)
                || "IN_PROGRESS".equals(status)
                || Booking.STATUS_COMPLETED.equals(status)
                || Booking.STATUS_CANCELLED.equals(status);
    }

    private boolean isHistoryRecord(@NonNull BookingItemResponse item, long startMillis) {
        return Booking.STATUS_COMPLETED.equals(item.status)
                || Booking.STATUS_CANCELLED.equals(item.status)
                || "IN_PROGRESS".equals(item.status)
                || isOverdueRecord(item.status, startMillis);
    }

    private boolean isOverdueRecord(@Nullable String status, long startMillis) {
        return (Booking.STATUS_PENDING.equals(status)
                || Booking.STATUS_CONFIRMED.equals(status))
                && startMillis <= System.currentTimeMillis();
    }

    private void loadDisplayNames(int version, @NonNull String customerId) {
        BranchRepository.getPublicBranches(new BranchRepository.PublicBranchesCallback() {
            @Override
            public void onSuccess(@NonNull List<BranchResponse> branches) {
                if (!isCurrentRequest(version, customerId)) {
                    return;
                }
                branchNames.clear();
                for (BranchResponse branch : branches) {
                    if (branch != null && isValidUuid(branch.getId())
                            && !isBlank(branch.getName())) {
                        branchNames.put(normalizeKey(branch.getId()), branch.getName());
                    }
                }
                rebuildHistoryList();
            }

            @Override
            public void onError(@NonNull String message) {
            }
        });

        ServiceRepository.getPublicServices(new ServiceRepository.PublicServicesCallback() {
            @Override
            public void onSuccess(@NonNull List<ServiceResponse> services) {
                if (!isCurrentRequest(version, customerId)) {
                    return;
                }
                serviceNames.clear();
                for (ServiceResponse service : services) {
                    if (service != null && isValidUuid(service.getId())
                            && !isBlank(service.getName())) {
                        serviceNames.put(normalizeKey(service.getId()), service.getName());
                    }
                }
                rebuildHistoryList();
            }

            @Override
            public void onError(@NonNull String message) {
            }
        });

        BarberRepository.getPublicBarbers(new BarberRepository.PublicBarbersCallback() {
            @Override
            public void onSuccess(@NonNull List<BarberResponse> barbers) {
                if (!isCurrentRequest(version, customerId)) {
                    return;
                }
                barberNames.clear();
                for (BarberResponse barber : barbers) {
                    if (barber != null && isValidUuid(barber.getId())
                            && !isBlank(barber.getName())) {
                        barberNames.put(normalizeKey(barber.getId()), barber.getName());
                    }
                }
                rebuildHistoryList();
            }

            @Override
            public void onError(@NonNull String message) {
            }
        });
    }

    private void rebuildHistoryList() {
        allHistoryBookings.clear();
        for (BookingItemResponse item : bookingRecords) {
            Date start = parseIsoDate(item.startAt);
            Date end = parseIsoDate(item.endAt);
            if (start == null || end == null || !isHistoryRecord(item, start.getTime())) {
                continue;
            }
            SimpleDateFormat dateFormatter = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            SimpleDateFormat timeFormatter = new SimpleDateFormat("HH:mm", Locale.US);
            dateFormatter.setTimeZone(VIETNAM_TIMEZONE);
            timeFormatter.setTimeZone(VIETNAM_TIMEZONE);
            Date createdAt = parseIsoDate(item.createdAt);
            long duration = (end.getTime() - start.getTime()) / 60000L;
            String branchName = branchNames.get(normalizeKey(item.branchId));
            String serviceName = serviceNames.get(normalizeKey(item.serviceId));
            String barberName = barberNames.get(normalizeKey(item.barberId));
            allHistoryBookings.add(new HistoryBooking(
                    item,
                    branchName != null ? branchName : "Chi nhánh (" + item.branchId + ")",
                    serviceName != null ? serviceName : "Dịch vụ (" + item.serviceId + ")",
                    barberName != null ? barberName : "Barber (" + item.barberId + ")",
                    dateFormatter.format(start),
                    timeFormatter.format(start),
                    (int) Math.min(Integer.MAX_VALUE, duration),
                    createdAt == null ? start.getTime() : createdAt.getTime(),
                    start.getTime(),
                    isOverdueRecord(item.status, start.getTime())
            ));
        }
        Collections.sort(allHistoryBookings,
                (first, second) -> Long.compare(second.startMillis, first.startMillis));
        applyHistoryFilter();
    }

    private void applyHistoryFilter() {
        if (isLoading || hasLoadError) {
            return;
        }
        List<Booking> filtered = new ArrayList<>();
        for (HistoryBooking booking : allHistoryBookings) {
            boolean include;
            switch (currentFilter) {
                case FILTER_COMPLETED:
                    include = Booking.STATUS_COMPLETED.equals(booking.getStatus());
                    break;
                case FILTER_CANCELLED:
                    include = Booking.STATUS_CANCELLED.equals(booking.getStatus());
                    break;
                case FILTER_OVERDUE:
                    include = booking.overdue;
                    break;
                default:
                    include = true;
                    break;
            }
            if (include) {
                filtered.add(booking);
            }
        }
        bookingAdapter.submitList(filtered);
        txtCustomerHistoryTotal.setText(
                String.format(VIETNAMESE, "%d lịch hẹn", allHistoryBookings.size())
        );
        txtCustomerHistoryCount.setText(
                String.format(VIETNAMESE, "%d kết quả", filtered.size())
        );
        if (filtered.isEmpty()) {
            recyclerCustomerBookingHistory.setVisibility(View.GONE);
            showEmptyState();
        } else {
            layoutEmptyCustomerBookingHistory.setVisibility(View.GONE);
            recyclerCustomerBookingHistory.setVisibility(View.VISIBLE);
        }
    }

    private void showLoading() {
        progressCustomerBookingHistory.setVisibility(View.VISIBLE);
        recyclerCustomerBookingHistory.setVisibility(View.GONE);
        layoutEmptyCustomerBookingHistory.setVisibility(View.GONE);
        txtCustomerHistoryTotal.setText("Đang tải...");
        txtCustomerHistoryCount.setText("Đang tải lịch sử...");
    }

    private void showEmptyState() {
        layoutEmptyCustomerBookingHistory.setVisibility(View.VISIBLE);
        layoutEmptyCustomerBookingHistory.setClickable(false);
        if (allHistoryBookings.isEmpty()) {
            txtEmptyCustomerHistoryTitle.setText("Chưa có lịch sử đặt lịch");
            txtEmptyCustomerHistorySubtitle.setText(
                    "Các lịch đã hoàn thành, đã hủy, đang thực hiện hoặc quá giờ sẽ xuất hiện tại đây."
            );
            btnCustomerHistoryExploreServices.setVisibility(View.VISIBLE);
            return;
        }
        btnCustomerHistoryExploreServices.setVisibility(View.GONE);
        switch (currentFilter) {
            case FILTER_COMPLETED:
                txtEmptyCustomerHistoryTitle.setText("Chưa có lịch hẹn hoàn thành");
                txtEmptyCustomerHistorySubtitle.setText("Bạn chưa có lịch hẹn ở trạng thái hoàn thành.");
                break;
            case FILTER_CANCELLED:
                txtEmptyCustomerHistoryTitle.setText("Chưa có lịch hẹn đã hủy");
                txtEmptyCustomerHistorySubtitle.setText("Bạn chưa có lịch hẹn ở trạng thái đã hủy.");
                break;
            case FILTER_OVERDUE:
                txtEmptyCustomerHistoryTitle.setText("Không có lịch hẹn quá giờ");
                txtEmptyCustomerHistorySubtitle.setText(
                        "Không có lịch PENDING hoặc CONFIRMED nào đã qua giờ bắt đầu."
                );
                break;
            default:
                txtEmptyCustomerHistoryTitle.setText("Không tìm thấy lịch sử");
                txtEmptyCustomerHistorySubtitle.setText("Hiện chưa có lịch hẹn phù hợp.");
                break;
        }
    }

    private void showLoadingError(@NonNull String message) {
        isLoading = false;
        hasLoadError = true;
        bookingRecords.clear();
        allHistoryBookings.clear();
        bookingAdapter.submitList(new ArrayList<>());
        progressCustomerBookingHistory.setVisibility(View.GONE);
        recyclerCustomerBookingHistory.setVisibility(View.GONE);
        layoutEmptyCustomerBookingHistory.setVisibility(View.VISIBLE);
        layoutEmptyCustomerBookingHistory.setClickable(true);
        txtCustomerHistoryTotal.setText("Không thể tải dữ liệu");
        txtCustomerHistoryCount.setText("Không thể tải lịch sử");
        txtEmptyCustomerHistoryTitle.setText("Đã xảy ra lỗi");
        txtEmptyCustomerHistorySubtitle.setText(message + "\nChạm để thử lại.");
        btnCustomerHistoryExploreServices.setVisibility(View.GONE);
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private void showBookingDetails(@Nullable Booking booking) {
        if (booking == null || !ensureCustomerSession()) {
            return;
        }
        String customerId = normalizeValue(sessionManager.getUserId());
        if (customerId == null || !customerId.equalsIgnoreCase(booking.getCustomerId())) {
            showToast("Bạn không có quyền xem lịch hẹn này.");
            return;
        }
        String bookingId = normalizeValue(booking.getBookingCode());
        if (!isValidUuid(bookingId)) {
            showToast("Mã lịch hẹn không hợp lệ.");
            return;
        }
        Intent intent = new Intent(this, CustomerBookingDetailActivity.class);
        intent.putExtra(CustomerBookingDetailActivity.EXTRA_BOOKING_CODE, bookingId);
        startActivity(intent);
    }

    private void openServices() {
        if (!ensureCustomerSession()) {
            return;
        }
        Intent intent = new Intent(this, CustomerServiceListActivity.class);
        intent.putExtra(CustomerServiceListActivity.EXTRA_BOOKING_MODE, true);
        startActivity(intent);
    }

    private boolean isCurrentRequest(int version, @NonNull String customerId) {
        return version == loadRequestVersion
                && !isFinishing()
                && !isDestroyed()
                && !isRedirectingToLogin
                && sessionManager.isCustomer()
                && sessionManager.hasAuthenticatedSession()
                && customerId.equalsIgnoreCase(sessionManager.getUserId());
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
    private String getHttpError(int status) {
        if (status == 400) return "Thông tin yêu cầu không hợp lệ.";
        if (status == 401) return "Phiên đăng nhập không hợp lệ. Vui lòng đăng nhập lại.";
        if (status == 403) return "Tài khoản không có quyền xem lịch hẹn.";
        if (status == 429) return "Bạn đang gửi quá nhiều yêu cầu. Vui lòng thử lại sau.";
        if (status >= 500) return "Máy chủ đang gặp sự cố khi tải lịch sử.";
        return "Không thể tải lịch sử (HTTP " + status + ").";
    }

    private void showToast(@NonNull String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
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
