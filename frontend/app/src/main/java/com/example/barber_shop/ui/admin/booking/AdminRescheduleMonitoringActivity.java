
package com.example.barber_shop.ui.admin.booking;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.ProgressBar;
import android.widget.TextView;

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
import com.example.barber_shop.data.model.BarberRescheduleRequest;
import com.example.barber_shop.data.model.Booking;
import com.example.barber_shop.data.model.Branch;
import com.example.barber_shop.data.repository.BarberRescheduleRepository;
import com.example.barber_shop.data.repository.BookingRepository;
import com.example.barber_shop.data.repository.BranchRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AdminRescheduleMonitoringActivity extends AppCompatActivity {

    private static final String TAG = "AdminRescheduleMonitoring";
    private static final String STATE_BRANCH = "admin_reschedule_branch";
    private static final String STATE_STATUS = "admin_reschedule_status";
    private static final String STATE_QUERY = "admin_reschedule_query";
    private static final Locale VIETNAM_LOCALE = new Locale("vi", "VN");

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final List<BarberRescheduleRequest> allRequests = new ArrayList<>();
    private final List<Booking> allBookings = new ArrayList<>();
    private final List<Branch> allBranches = new ArrayList<>();
    private final Map<String, Booking> bookingsByCode = new LinkedHashMap<>();
    private final List<FilterOption> branchOptions = new ArrayList<>();
    private final List<FilterOption> statusOptions = new ArrayList<>();

    private SessionManager sessionManager;
    private AdminRescheduleMonitoringAdapter requestAdapter;

    private TextInputEditText edtSearch;
    private MaterialAutoCompleteTextView actBranch;
    private MaterialAutoCompleteTextView actStatus;
    private RecyclerView recyclerRequests;
    private ProgressBar progressHeader;
    private TextView txtTotal;
    private TextView txtPending;
    private TextView txtResponded;
    private TextView txtResult;
    private TextView txtEmptyTitle;
    private TextView txtEmptyMessage;
    private TextView txtErrorMessage;

    private View layoutLoading;
    private View layoutEmpty;
    private View layoutError;
    private View btnReset;
    private View btnRefresh;
    private View btnRetry;

    private String selectedBranchId = "";
    private String selectedStatus = "";
    private String searchQuery = "";

    private int requestVersion;
    private boolean dataReady;
    private boolean loading;
    private boolean initialized;
    private boolean hasResumedOnce;
    private boolean redirectingToLogin;

    private enum ContentState {
        LOADING, LIST, EMPTY, ERROR
    }

    private static final class FilterOption {
        private final String id;
        private final String label;

        private FilterOption(String id, String label) {
            this.id = id;
            this.label = label;
        }
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        sessionManager = new SessionManager(this);

        if (!ensureAdminSession()) {
            return;
        }

        if (savedInstanceState != null) {
            selectedBranchId = safeText(savedInstanceState.getString(STATE_BRANCH));
            selectedStatus = safeText(savedInstanceState.getString(STATE_STATUS));
            searchQuery = safeText(savedInstanceState.getString(STATE_QUERY));
        }

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_admin_reschedule_monitoring);
        setupWindowInsets();
        initViews();
        setupRecyclerView();
        setupInitialFilters();
        setupListeners();
        edtSearch.setText(searchQuery);

        if (edtSearch.getText() != null) {
            edtSearch.setSelection(edtSearch.getText().length());
        }

        initialized = true;
        loadRequests();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (!initialized || redirectingToLogin || !ensureAdminSession()) {
            return;
        }

        if (hasResumedOnce) {
            loadRequests();
        }

        hasResumedOnce = true;
    }

    private void setupWindowInsets() {
        View root = findViewById(R.id.adminRescheduleMonitoringRoot);
        int left = root.getPaddingLeft();
        int top = root.getPaddingTop();
        int right = root.getPaddingRight();
        int bottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());

            view.setPadding(
                    left + bars.left,
                    top + bars.top,
                    right + bars.right,
                    bottom + bars.bottom
            );

            return insets;
        });

        ViewCompat.requestApplyInsets(root);
    }

    private void initViews() {
        edtSearch = findViewById(R.id.edtAdminRescheduleSearch);
        actBranch = findViewById(R.id.actAdminRescheduleBranch);
        actStatus = findViewById(R.id.actAdminRescheduleStatus);
        recyclerRequests = findViewById(R.id.recyclerAdminRescheduleRequests);
        progressHeader = findViewById(R.id.progressAdminRescheduleHeader);

        txtTotal = findViewById(R.id.txtAdminRescheduleTotalCount);
        txtPending = findViewById(R.id.txtAdminReschedulePendingCount);
        txtResponded = findViewById(R.id.txtAdminRescheduleRespondedCount);
        txtResult = findViewById(R.id.txtAdminRescheduleResultCount);

        txtEmptyTitle = findViewById(R.id.txtAdminRescheduleEmptyTitle);
        txtEmptyMessage = findViewById(R.id.txtAdminRescheduleEmptyMessage);
        txtErrorMessage = findViewById(R.id.txtAdminRescheduleErrorMessage);

        layoutLoading = findViewById(R.id.layoutAdminRescheduleLoading);
        layoutEmpty = findViewById(R.id.layoutAdminRescheduleEmpty);
        layoutError = findViewById(R.id.layoutAdminRescheduleError);

        btnReset = findViewById(R.id.btnAdminRescheduleResetFilters);
        btnRefresh = findViewById(R.id.btnAdminRescheduleRefresh);
        btnRetry = findViewById(R.id.btnAdminRescheduleRetry);
    }

    private void setupRecyclerView() {
        requestAdapter = new AdminRescheduleMonitoringAdapter(
                this::showRequestDetail
        );

        recyclerRequests.setLayoutManager(
                new LinearLayoutManager(this)
        );

        recyclerRequests.setAdapter(requestAdapter);
        recyclerRequests.setHasFixedSize(false);
    }

    private void setupInitialFilters() {
        branchOptions.add(
                new FilterOption("", "Tất cả chi nhánh")
        );

        statusOptions.add(
                new FilterOption("", "Tất cả trạng thái")
        );

        statusOptions.add(new FilterOption(
                BarberRescheduleRequest.STATUS_PENDING,
                "Chờ phản hồi"
        ));

        statusOptions.add(new FilterOption(
                BarberRescheduleRequest.STATUS_ACCEPTED,
                "Đã chấp nhận"
        ));

        statusOptions.add(new FilterOption(
                BarberRescheduleRequest.STATUS_REJECTED,
                "Đã từ chối"
        ));

        statusOptions.add(new FilterOption(
                BarberRescheduleRequest.STATUS_CANCELLED,
                "Đã hủy"
        ));

        if (!containsOption(statusOptions, selectedStatus)) {
            selectedStatus = "";
        }

        updateDropdown(actBranch, branchOptions);
        updateDropdown(actStatus, statusOptions);
        restoreFilterLabels();
    }

    private void setupListeners() {
        MaterialToolbar toolbar = findViewById(
                R.id.toolbarAdminRescheduleMonitoring
        );

        toolbar.setNavigationOnClickListener(
                view -> finish()
        );

        edtSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(
                    CharSequence s,
                    int start,
                    int count,
                    int after
            ) {
            }

            @Override
            public void onTextChanged(
                    CharSequence s,
                    int start,
                    int before,
                    int count
            ) {
                searchQuery = s == null ? "" : s.toString();

                if (dataReady) {
                    applyFilters();
                }
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        actBranch.setOnItemClickListener(
                (parent, view, position, id) -> {
                    if (!dataReady
                            || loading
                            || position < 0
                            || position >= branchOptions.size()) {
                        restoreFilterLabels();
                        return;
                    }

                    selectedBranchId = branchOptions.get(position).id;
                    restoreFilterLabels();
                    applyFilters();
                }
        );

        actStatus.setOnItemClickListener(
                (parent, view, position, id) -> {
                    if (!dataReady
                            || loading
                            || position < 0
                            || position >= statusOptions.size()) {
                        restoreFilterLabels();
                        return;
                    }

                    selectedStatus = statusOptions.get(position).id;
                    restoreFilterLabels();
                    applyFilters();
                }
        );

        btnReset.setOnClickListener(
                view -> resetFilters()
        );

        btnRefresh.setOnClickListener(
                view -> loadRequests()
        );

        btnRetry.setOnClickListener(
                view -> loadRequests()
        );
    }

    private void loadRequests() {
        if (!ensureAdminSession() || executor.isShutdown()) {
            return;
        }

        int currentVersion = ++requestVersion;

        loading = true;
        dataReady = false;

        requestAdapter.setInteractionEnabled(false);
        txtResult.setText("Đang tải đề xuất...");

        setContentState(ContentState.LOADING);
        updateControlAvailability();

        executor.execute(() -> {
            try {
                List<BarberRescheduleRequest> requests =
                        BarberRescheduleRepository.getRequestsForAdmin(
                                getApplicationContext()
                        );

                List<Booking> bookings =
                        BookingRepository.getBookingsForAdmin(
                                getApplicationContext()
                        );

                List<Branch> branches =
                        BranchRepository.getManagedBranches(
                                getApplicationContext()
                        );

                runOnUiThread(() -> {
                    if (!canHandleResult(currentVersion)) {
                        return;
                    }

                    allRequests.clear();
                    allRequests.addAll(requests);

                    allBookings.clear();
                    allBookings.addAll(bookings);

                    allBranches.clear();
                    allBranches.addAll(branches);

                    rebuildBookingLookup();
                    rebuildBranchOptions();
                    restoreFilterLabels();

                    requestAdapter.updateReferenceData(
                            allBookings,
                            Collections.emptyMap()
                    );

                    updateStatistics();

                    loading = false;
                    dataReady = true;

                    requestAdapter.setInteractionEnabled(true);
                    updateControlAvailability();
                    applyFilters();
                });

            } catch (RuntimeException exception) {
                Log.e(
                        TAG,
                        "Không thể tải đề xuất đổi lịch",
                        exception
                );

                runOnUiThread(() -> {
                    if (!canHandleResult(currentVersion)) {
                        return;
                    }

                    loading = false;
                    dataReady = false;

                    allRequests.clear();
                    allBookings.clear();
                    allBranches.clear();
                    bookingsByCode.clear();

                    requestAdapter.clearRequests();
                    requestAdapter.setInteractionEnabled(false);

                    txtTotal.setText("—");
                    txtPending.setText("—");
                    txtResponded.setText("—");

                    txtResult.setText("Không thể tải dữ liệu");

                    txtErrorMessage.setText(
                            "Không thể tải danh sách đề xuất đổi lịch. Vui lòng thử lại."
                    );

                    updateControlAvailability();
                    setContentState(ContentState.ERROR);
                });
            }
        });
    }

    private void rebuildBookingLookup() {
        bookingsByCode.clear();

        for (Booking booking : allBookings) {
            if (booking != null
                    && normalized(booking.getBookingCode()) != null) {
                bookingsByCode.put(
                        booking.getBookingCode().trim(),
                        booking
                );
            }
        }
    }

    @Nullable
    private Booking getRelatedBooking(
            @NonNull BarberRescheduleRequest request
    ) {
        Booking booking = bookingsByCode.get(
                request.getBookingCode()
        );

        if (booking == null
                || !request.getBarberId().equals(booking.getBarberId())) {
            return null;
        }

        return booking;
    }

    private void rebuildBranchOptions() {
        Map<String, String> names = new LinkedHashMap<>();

        for (Branch branch : allBranches) {
            if (branch != null
                    && normalized(branch.getId()) != null) {
                names.put(
                        branch.getId().trim(),
                        displayText(branch.getName(), branch.getId())
                );
            }
        }

        Map<String, String> usedBranches = new LinkedHashMap<>();

        for (BarberRescheduleRequest request : allRequests) {
            Booking booking = getRelatedBooking(request);

            if (booking == null
                    || normalized(booking.getBranchId()) == null) {
                continue;
            }

            String id = booking.getBranchId().trim();

            String name = displayText(
                    booking.getBranchName(),
                    names.getOrDefault(id, id)
            );

            usedBranches.put(id, name);
        }

        List<FilterOption> sorted = new ArrayList<>();

        for (Map.Entry<String, String> entry : usedBranches.entrySet()) {
            sorted.add(new FilterOption(
                    entry.getKey(),
                    entry.getValue() + " (" + entry.getKey() + ")"
            ));
        }

        sorted.sort(
                (first, second) ->
                        first.label.compareToIgnoreCase(second.label)
        );

        branchOptions.clear();
        branchOptions.add(
                new FilterOption("", "Tất cả chi nhánh")
        );

        branchOptions.addAll(sorted);

        if (!containsOption(branchOptions, selectedBranchId)) {
            selectedBranchId = "";
        }

        updateDropdown(actBranch, branchOptions);
    }

    private void updateDropdown(
            @NonNull MaterialAutoCompleteTextView dropdown,
            @NonNull List<FilterOption> options
    ) {
        List<String> labels = new ArrayList<>();

        for (FilterOption option : options) {
            labels.add(option.label);
        }

        dropdown.setAdapter(
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_list_item_1,
                        labels
                )
        );
    }

    private void restoreFilterLabels() {
        actBranch.setText(
                labelForSelection(branchOptions, selectedBranchId),
                false
        );

        actStatus.setText(
                labelForSelection(statusOptions, selectedStatus),
                false
        );
    }

    private void updateStatistics() {
        int pending = 0;
        int responded = 0;

        for (BarberRescheduleRequest request : allRequests) {
            if (request.isPending()) {
                pending++;
            } else if (request.isAccepted() || request.isRejected()) {
                responded++;
            }
        }

        txtTotal.setText(
                String.valueOf(allRequests.size())
        );

        txtPending.setText(
                String.valueOf(pending)
        );

        txtResponded.setText(
                String.valueOf(responded)
        );
    }

    private void applyFilters() {
        if (!dataReady) {
            return;
        }

        String keyword = searchQuery.trim()
                .toLowerCase(Locale.ROOT);

        List<BarberRescheduleRequest> filtered = new ArrayList<>();

        for (BarberRescheduleRequest request : allRequests) {
            if (!matchesStatus(request)
                    || !matchesBranch(request)) {
                continue;
            }

            if (!matchesSearch(request, keyword)) {
                continue;
            }

            filtered.add(request);
        }

        requestAdapter.updateRequests(filtered);

        txtResult.setText(
                "Hiển thị "
                        + filtered.size()
                        + " / "
                        + allRequests.size()
                        + " đề xuất"
        );

        if (filtered.isEmpty()) {
            boolean filteredState = !selectedBranchId.isEmpty()
                    || !selectedStatus.isEmpty()
                    || !keyword.isEmpty();

            txtEmptyTitle.setText(
                    filteredState
                            ? "Không tìm thấy đề xuất"
                            : "Chưa có đề xuất đổi lịch"
            );

            txtEmptyMessage.setText(
                    filteredState
                            ? "Không có đề xuất phù hợp với tìm kiếm hoặc bộ lọc."
                            : "Các đề xuất đổi lịch của Barber sẽ xuất hiện tại đây."
            );

            setContentState(ContentState.EMPTY);
        } else {
            setContentState(ContentState.LIST);
        }
    }

    private boolean matchesStatus(
            @NonNull BarberRescheduleRequest request
    ) {
        return selectedStatus.isEmpty()
                || selectedStatus.equals(request.getStatus());
    }

    private boolean matchesBranch(
            @NonNull BarberRescheduleRequest request
    ) {
        if (selectedBranchId.isEmpty()) {
            return true;
        }

        Booking booking = getRelatedBooking(request);

        return booking != null
                && selectedBranchId.equals(booking.getBranchId());
    }

    private boolean matchesSearch(
            @NonNull BarberRescheduleRequest request,
            @NonNull String keyword
    ) {
        if (keyword.isEmpty()) {
            return true;
        }

        if (containsKeyword(request.getRequestId(), keyword)
                || containsKeyword(request.getBookingCode(), keyword)
                || containsKeyword(request.getBarberId(), keyword)
                || containsKeyword(request.getServiceName(), keyword)
                || containsKeyword(request.getReason(), keyword)
                || containsKeyword(request.getNote(), keyword)
                || containsKeyword(request.getStatusDisplayName(), keyword)) {
            return true;
        }

        Booking booking = getRelatedBooking(request);

        return booking != null && (
                containsKeyword(booking.getCustomerId(), keyword)
                        || containsKeyword(booking.getBarberName(), keyword)
                        || containsKeyword(booking.getBranchName(), keyword)
                        || containsKeyword(booking.getBranchId(), keyword)
        );
    }

    private void resetFilters() {
        selectedBranchId = "";
        selectedStatus = "";
        searchQuery = "";

        restoreFilterLabels();
        edtSearch.setText("");

        if (dataReady) {
            applyFilters();
        }
    }

    private void showRequestDetail(
            @NonNull BarberRescheduleRequest request
    ) {
        if (!ensureAdminSession()) {
            return;
        }

        Booking booking = getRelatedBooking(request);

        String customer = booking == null
                ? "Chưa có thông tin"
                : displayText(
                booking.getCustomerId(),
                "Chưa có thông tin"
        );

        String barber = booking == null
                ? request.getBarberId()
                : displayText(
                booking.getBarberName(),
                request.getBarberId()
        );

        String branch = booking == null
                ? "Chưa có thông tin"
                : displayText(
                booking.getBranchName(),
                booking.getBranchId()
        );

        String createdAt = new SimpleDateFormat(
                "HH:mm dd/MM/yyyy",
                VIETNAM_LOCALE
        ).format(
                new Date(request.getCreatedAtMillis())
        );

        String detail = "Mã đề xuất: " + request.getRequestId()
                + "\nMã Booking: " + request.getBookingCode()
                + "\nTrạng thái: " + request.getStatusDisplayName()
                + "\n\nKhách hàng: " + customer
                + "\nBarber: " + barber
                + "\nChi nhánh: " + branch
                + "\nDịch vụ: " + request.getServiceName()
                + "\n\nLịch ban đầu: " + request.getOriginalDateTimeDisplay()
                + "\nLịch đề xuất: " + request.getProposedDateTimeDisplay()
                + "\n\nLý do: " + request.getReason()
                + "\nGhi chú: " + displayText(request.getNote(), "Không có")
                + "\nTạo lúc: " + createdAt;

        new MaterialAlertDialogBuilder(this)
                .setTitle("Chi tiết đề xuất đổi lịch")
                .setMessage(detail)
                .setPositiveButton(
                        "Đóng",
                        (dialog, which) -> dialog.dismiss()
                )
                .show();
    }

    private void updateControlAvailability() {
        actBranch.setEnabled(dataReady && !loading);
        actStatus.setEnabled(dataReady && !loading);
        btnReset.setEnabled(!loading);
        btnRefresh.setEnabled(!loading);
    }

    private void setContentState(
            @NonNull ContentState state
    ) {
        recyclerRequests.setVisibility(
                state == ContentState.LIST
                        ? View.VISIBLE
                        : View.GONE
        );

        layoutLoading.setVisibility(
                state == ContentState.LOADING
                        ? View.VISIBLE
                        : View.GONE
        );

        layoutEmpty.setVisibility(
                state == ContentState.EMPTY
                        ? View.VISIBLE
                        : View.GONE
        );

        layoutError.setVisibility(
                state == ContentState.ERROR
                        ? View.VISIBLE
                        : View.GONE
        );

        progressHeader.setVisibility(
                state == ContentState.LOADING
                        ? View.VISIBLE
                        : View.GONE
        );
    }

    private boolean canHandleResult(int version) {
        return version == requestVersion
                && !isFinishing()
                && !isDestroyed()
                && !redirectingToLogin
                && ensureAdminSession();
    }

    private boolean ensureAdminSession() {
        if (sessionManager != null
                && sessionManager.isAdmin()
                && normalized(sessionManager.getUserId()) != null) {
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

    private static boolean containsOption(
            List<FilterOption> options,
            String id
    ) {
        for (FilterOption option : options) {
            if (option.id.equals(id)) {
                return true;
            }
        }

        return false;
    }

    @NonNull
    private static String labelForSelection(
            List<FilterOption> options,
            String id
    ) {
        for (FilterOption option : options) {
            if (option.id.equals(id)) {
                return option.label;
            }
        }

        return options.get(0).label;
    }

    private static boolean containsKeyword(
            @Nullable String value,
            String keyword
    ) {
        return value != null
                && value.toLowerCase(Locale.ROOT).contains(keyword);
    }

    @NonNull
    private static String displayText(
            @Nullable String value,
            @Nullable String fallback
    ) {
        String text = normalized(value);

        if (text != null) {
            return text;
        }

        String backup = normalized(fallback);

        return backup == null
                ? "Chưa có thông tin"
                : backup;
    }

    @NonNull
    private static String safeText(
            @Nullable String value
    ) {
        return value == null ? "" : value;
    }

    @Nullable
    private static String normalized(
            @Nullable String value
    ) {
        return value == null || value.trim().isEmpty()
                ? null
                : value.trim();
    }

    @Override
    protected void onSaveInstanceState(
            @NonNull Bundle outState
    ) {
        outState.putString(STATE_BRANCH, selectedBranchId);
        outState.putString(STATE_STATUS, selectedStatus);
        outState.putString(STATE_QUERY, searchQuery);

        super.onSaveInstanceState(outState);
    }

    @Override
    protected void onDestroy() {
        ++requestVersion;
        executor.shutdownNow();
        super.onDestroy();
    }
}
