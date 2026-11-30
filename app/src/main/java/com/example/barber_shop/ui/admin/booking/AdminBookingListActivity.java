
package com.example.barber_shop.ui.admin.booking;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.MenuItem;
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
import com.example.barber_shop.data.model.Booking;
import com.example.barber_shop.data.model.Branch;
import com.example.barber_shop.data.repository.BookingRepository;
import com.example.barber_shop.data.repository.BranchRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;

import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AdminBookingListActivity extends AppCompatActivity {

    private static final String TAG = "AdminBookingListActivity";
    private static final int MENU_RESCHEDULE_MONITORING = 1701;
    private static final String STATE_BRANCH_ID = "state_admin_booking_branch_id";
    private static final String STATE_STATUS = "state_admin_booking_status";
    private static final String STATE_DATE = "state_admin_booking_date";
    private static final String STATE_SEARCH = "state_admin_booking_search";
    private static final Locale VIETNAM_LOCALE = new Locale("vi", "VN");

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final List<Booking> allBookings = new ArrayList<>();
    private final List<Branch> allBranches = new ArrayList<>();
    private final List<FilterOption> branchOptions = new ArrayList<>();
    private final List<FilterOption> statusOptions = new ArrayList<>();

    private SessionManager sessionManager;
    private AdminBookingAdapter bookingAdapter;
    private MaterialToolbar toolbarAdminBookingList;
    private TextInputEditText edtAdminBookingSearch;
    private MaterialAutoCompleteTextView actAdminBookingBranch;
    private MaterialAutoCompleteTextView actAdminBookingStatus;
    private RecyclerView recyclerAdminBookingList;
    private ProgressBar progressAdminBookingHeader;

    private TextView txtAdminBookingTotalCount;
    private TextView txtAdminBookingPendingCount;
    private TextView txtAdminBookingConfirmedCount;
    private TextView txtAdminBookingResultCount;
    private TextView txtAdminBookingEmptyTitle;
    private TextView txtAdminBookingEmptyMessage;
    private TextView txtAdminBookingErrorMessage;

    private MaterialButton btnAdminBookingSelectDate;
    private View btnAdminBookingClearDate;
    private View btnAdminBookingResetFilters;
    private View btnAdminBookingRefresh;
    private View btnAdminBookingRetry;

    private View layoutAdminBookingLoading;
    private View layoutAdminBookingEmpty;
    private View layoutAdminBookingError;

    private String selectedBranchId = "";
    private String selectedStatus = "";
    private String selectedDate = "";
    private String searchQuery = "";

    private int requestVersion;
    private boolean viewsInitialized;
    private boolean hasResumedOnce;
    private boolean redirectingToLogin;
    private boolean loading;
    private boolean dataReady;

    private enum ContentState {
        LOADING,
        LIST,
        EMPTY,
        ERROR
    }

    private static final class FilterOption {

        private final String id;
        private final String label;

        private FilterOption(
                @NonNull String id,
                @NonNull String label
        ) {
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
            selectedBranchId = safeString(
                    savedInstanceState.getString(STATE_BRANCH_ID)
            );
            selectedStatus = safeString(
                    savedInstanceState.getString(STATE_STATUS)
            );
            selectedDate = safeString(
                    savedInstanceState.getString(STATE_DATE)
            );
            searchQuery = safeString(
                    savedInstanceState.getString(STATE_SEARCH)
            );
        }

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_admin_booking_list);

        setupWindowInsets();
        initViews();
        setupRecyclerView();
        setupInitialFilters();
        setupListeners();

        edtAdminBookingSearch.setText(searchQuery);

        if (edtAdminBookingSearch.getText() != null) {
            edtAdminBookingSearch.setSelection(
                    edtAdminBookingSearch.getText().length()
            );
        }

        updateDateControls();
        viewsInitialized = true;
        loadBookings();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (!viewsInitialized || redirectingToLogin) {
            return;
        }

        if (!ensureAdminSession()) {
            return;
        }

        if (hasResumedOnce) {
            loadBookings();
        }

        hasResumedOnce = true;
    }

    private void setupWindowInsets() {
        View root = findViewById(R.id.adminBookingListRoot);

        int left = root.getPaddingLeft();
        int top = root.getPaddingTop();
        int right = root.getPaddingRight();
        int bottom = root.getPaddingBottom();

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
        toolbarAdminBookingList = findViewById(
                R.id.toolbarAdminBookingList
        );
        edtAdminBookingSearch = findViewById(
                R.id.edtAdminBookingSearch
        );
        actAdminBookingBranch = findViewById(
                R.id.actAdminBookingBranch
        );
        actAdminBookingStatus = findViewById(
                R.id.actAdminBookingStatus
        );
        recyclerAdminBookingList = findViewById(
                R.id.recyclerAdminBookingList
        );
        progressAdminBookingHeader = findViewById(
                R.id.progressAdminBookingHeader
        );

        txtAdminBookingTotalCount = findViewById(
                R.id.txtAdminBookingTotalCount
        );
        txtAdminBookingPendingCount = findViewById(
                R.id.txtAdminBookingPendingCount
        );
        txtAdminBookingConfirmedCount = findViewById(
                R.id.txtAdminBookingConfirmedCount
        );
        txtAdminBookingResultCount = findViewById(
                R.id.txtAdminBookingResultCount
        );
        txtAdminBookingEmptyTitle = findViewById(
                R.id.txtAdminBookingEmptyTitle
        );
        txtAdminBookingEmptyMessage = findViewById(
                R.id.txtAdminBookingEmptyMessage
        );
        txtAdminBookingErrorMessage = findViewById(
                R.id.txtAdminBookingErrorMessage
        );

        btnAdminBookingSelectDate = findViewById(
                R.id.btnAdminBookingSelectDate
        );
        btnAdminBookingClearDate = findViewById(
                R.id.btnAdminBookingClearDate
        );
        btnAdminBookingResetFilters = findViewById(
                R.id.btnAdminBookingResetFilters
        );
        btnAdminBookingRefresh = findViewById(
                R.id.btnAdminBookingRefresh
        );
        btnAdminBookingRetry = findViewById(
                R.id.btnAdminBookingRetry
        );

        layoutAdminBookingLoading = findViewById(
                R.id.layoutAdminBookingLoading
        );
        layoutAdminBookingEmpty = findViewById(
                R.id.layoutAdminBookingEmpty
        );
        layoutAdminBookingError = findViewById(
                R.id.layoutAdminBookingError
        );
    }

    private void setupRecyclerView() {
        bookingAdapter = new AdminBookingAdapter(
                this::openBookingDetail
        );

        recyclerAdminBookingList.setLayoutManager(
                new LinearLayoutManager(this)
        );
        recyclerAdminBookingList.setHasFixedSize(false);
        recyclerAdminBookingList.setAdapter(bookingAdapter);
    }

    private void setupInitialFilters() {
        branchOptions.clear();
        branchOptions.add(
                new FilterOption("", "Tất cả chi nhánh")
        );

        statusOptions.clear();
        statusOptions.add(
                new FilterOption("", "Tất cả trạng thái")
        );
        statusOptions.add(
                new FilterOption(Booking.STATUS_PENDING, "Chờ xác nhận")
        );
        statusOptions.add(
                new FilterOption(Booking.STATUS_CONFIRMED, "Đã xác nhận")
        );
        statusOptions.add(
                new FilterOption(Booking.STATUS_COMPLETED, "Đã hoàn thành")
        );
        statusOptions.add(
                new FilterOption(Booking.STATUS_CANCELLED, "Đã hủy")
        );

        updateDropdown(actAdminBookingBranch, branchOptions);
        updateDropdown(actAdminBookingStatus, statusOptions);
        restoreFilterLabels();
    }

    private void setupListeners() {
        toolbarAdminBookingList.setNavigationOnClickListener(
                view -> finish()
        );

        toolbarAdminBookingList.getMenu()
                .add(0, MENU_RESCHEDULE_MONITORING, 0, "Theo dõi đề xuất đổi lịch")
                .setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER);

        toolbarAdminBookingList.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == MENU_RESCHEDULE_MONITORING) {
                openRescheduleMonitoring();
                return true;
            }

            return false;
        });

        edtAdminBookingSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(
                    CharSequence text,
                    int start,
                    int count,
                    int after
            ) {
            }

            @Override
            public void onTextChanged(
                    CharSequence text,
                    int start,
                    int before,
                    int count
            ) {
                searchQuery = text == null ? "" : text.toString();

                if (dataReady) {
                    applyFilters();
                }
            }

            @Override
            public void afterTextChanged(Editable text) {
            }
        });

        actAdminBookingBranch.setOnItemClickListener(
                (parent, view, position, id) -> {
                    if (loading
                            || !dataReady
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

        actAdminBookingStatus.setOnItemClickListener(
                (parent, view, position, id) -> {
                    if (loading
                            || !dataReady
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

        btnAdminBookingSelectDate.setOnClickListener(
                view -> showDatePicker()
        );

        btnAdminBookingClearDate.setOnClickListener(
                view -> clearSelectedDate()
        );

        btnAdminBookingResetFilters.setOnClickListener(
                view -> resetFilters()
        );

        btnAdminBookingRefresh.setOnClickListener(
                view -> loadBookings()
        );

        btnAdminBookingRetry.setOnClickListener(
                view -> loadBookings()
        );
    }

    private void loadBookings() {
        if (!ensureAdminSession() || executor.isShutdown()) {
            return;
        }

        int currentRequest = ++requestVersion;

        loading = true;
        dataReady = false;

        setContentState(ContentState.LOADING);

        txtAdminBookingResultCount.setText(
                "Đang tải lịch hẹn..."
        );

        bookingAdapter.setInteractionEnabled(false);
        updateControlAvailability();

        executor.execute(() -> {
            try {
                List<Booking> bookings =
                        BookingRepository.getBookingsForAdmin(
                                getApplicationContext()
                        );

                List<Branch> branches =
                        BranchRepository.getManagedBranches(
                                getApplicationContext()
                        );

                runOnUiThread(() -> {
                    if (!canHandleResult(currentRequest)) {
                        return;
                    }

                    allBookings.clear();
                    allBookings.addAll(bookings);

                    allBranches.clear();
                    allBranches.addAll(branches);

                    loading = false;
                    dataReady = true;

                    buildBranchOptions();
                    restoreFilterLabels();
                    updateStatistics();
                    updateControlAvailability();

                    bookingAdapter.setInteractionEnabled(true);
                    applyFilters();
                });

            } catch (RuntimeException exception) {
                Log.e(
                        TAG,
                        "Không thể tải danh sách Booking.",
                        exception
                );

                runOnUiThread(() -> {
                    if (!canHandleResult(currentRequest)) {
                        return;
                    }

                    loading = false;
                    dataReady = false;

                    allBookings.clear();
                    allBranches.clear();

                    bookingAdapter.clearBookings();
                    bookingAdapter.setInteractionEnabled(false);

                    txtAdminBookingTotalCount.setText("—");
                    txtAdminBookingPendingCount.setText("—");
                    txtAdminBookingConfirmedCount.setText("—");

                    txtAdminBookingResultCount.setText(
                            "Không thể tải dữ liệu"
                    );

                    txtAdminBookingErrorMessage.setText(
                            "Không thể tải danh sách lịch hẹn. "
                                    + "Vui lòng kiểm tra và thử lại."
                    );

                    updateControlAvailability();
                    setContentState(ContentState.ERROR);
                });
            }
        });
    }

    private void buildBranchOptions() {
        branchOptions.clear();
        branchOptions.add(
                new FilterOption("", "Tất cả chi nhánh")
        );

        Map<String, String> branchNames =
                new LinkedHashMap<>();

        for (Branch branch : allBranches) {
            if (branch == null) {
                continue;
            }

            String branchId = normalizeText(branch.getId());

            if (branchId == null) {
                continue;
            }

            branchNames.put(
                    branchId,
                    displayText(branch.getName(), branchId)
            );
        }

        for (Booking booking : allBookings) {
            if (booking == null) {
                continue;
            }

            String branchId = normalizeText(booking.getBranchId());

            if (branchId == null) {
                continue;
            }

            if (!branchNames.containsKey(branchId)) {
                branchNames.put(
                        branchId,
                        displayText(booking.getBranchName(), branchId)
                );
            }
        }

        List<FilterOption> sortedOptions = new ArrayList<>();

        for (Map.Entry<String, String> entry : branchNames.entrySet()) {
            String id = entry.getKey();
            String label = entry.getValue() + " (" + id + ")";

            sortedOptions.add(
                    new FilterOption(id, label)
            );
        }

        Collections.sort(
                sortedOptions,
                (first, second) ->
                        first.label.compareToIgnoreCase(second.label)
        );

        branchOptions.addAll(sortedOptions);

        boolean selectedExists = selectedBranchId.isEmpty();

        for (FilterOption option : branchOptions) {
            if (option.id.equalsIgnoreCase(selectedBranchId)) {
                selectedBranchId = option.id;
                selectedExists = true;
                break;
            }
        }

        if (!selectedExists) {
            selectedBranchId = "";
        }

        updateDropdown(actAdminBookingBranch, branchOptions);
    }

    private void updateDropdown(
            @NonNull MaterialAutoCompleteTextView dropdown,
            @NonNull List<FilterOption> options
    ) {
        List<String> labels = new ArrayList<>();

        for (FilterOption option : options) {
            labels.add(option.label);
        }

        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_list_item_1,
                labels
        );

        dropdown.setAdapter(adapter);
    }

    private void restoreFilterLabels() {
        actAdminBookingBranch.setText(
                labelForSelection(branchOptions, selectedBranchId),
                false
        );

        actAdminBookingStatus.setText(
                labelForSelection(statusOptions, selectedStatus),
                false
        );
    }

    private void updateStatistics() {
        int totalCount = allBookings.size();
        int pendingCount = 0;
        int confirmedCount = 0;

        for (Booking booking : allBookings) {
            if (booking == null) {
                continue;
            }

            if (Booking.STATUS_PENDING.equals(booking.getStatus())) {
                pendingCount++;
            } else if (Booking.STATUS_CONFIRMED.equals(booking.getStatus())) {
                confirmedCount++;
            }
        }

        txtAdminBookingTotalCount.setText(
                String.valueOf(totalCount)
        );

        txtAdminBookingPendingCount.setText(
                String.valueOf(pendingCount)
        );

        txtAdminBookingConfirmedCount.setText(
                String.valueOf(confirmedCount)
        );
    }

    private void applyFilters() {
        if (!dataReady) {
            return;
        }

        List<Booking> filteredBookings = new ArrayList<>();

        String keyword = searchQuery.trim()
                .toLowerCase(Locale.ROOT);

        for (Booking booking : allBookings) {
            if (booking == null) {
                continue;
            }

            if (!matchesBranch(booking)) {
                continue;
            }

            if (!matchesStatus(booking)) {
                continue;
            }

            if (!matchesDate(booking)) {
                continue;
            }

            if (!matchesSearch(booking, keyword)) {
                continue;
            }

            filteredBookings.add(booking);
        }

        bookingAdapter.updateBookings(filteredBookings);

        txtAdminBookingResultCount.setText(
                "Hiển thị "
                        + filteredBookings.size()
                        + " / "
                        + allBookings.size()
                        + " lịch hẹn"
        );

        if (filteredBookings.isEmpty()) {
            boolean filtersApplied = hasActiveFilters();

            txtAdminBookingEmptyTitle.setText(
                    filtersApplied
                            ? "Không tìm thấy lịch hẹn"
                            : "Chưa có lịch hẹn"
            );

            txtAdminBookingEmptyMessage.setText(
                    filtersApplied
                            ? "Không có Booking phù hợp với "
                              + "điều kiện tìm kiếm hoặc bộ lọc."
                            : "Chưa có Booking nào được tạo "
                              + "trong hệ thống."
            );

            setContentState(ContentState.EMPTY);
        } else {
            setContentState(ContentState.LIST);
        }
    }

    private boolean matchesBranch(
            @NonNull Booking booking
    ) {
        return selectedBranchId.isEmpty()
                || selectedBranchId.equalsIgnoreCase(
                safeString(booking.getBranchId())
        );
    }

    private boolean matchesStatus(
            @NonNull Booking booking
    ) {
        return selectedStatus.isEmpty()
                || selectedStatus.equalsIgnoreCase(
                safeString(booking.getStatus())
        );
    }

    private boolean matchesDate(
            @NonNull Booking booking
    ) {
        return selectedDate.isEmpty()
                || selectedDate.equals(
                safeString(booking.getBookingDate())
        );
    }

    private boolean matchesSearch(
            @NonNull Booking booking,
            @NonNull String keyword
    ) {
        if (keyword.isEmpty()) {
            return true;
        }

        return containsKeyword(booking.getBookingCode(), keyword)
                || containsKeyword(booking.getCustomerId(), keyword)
                || containsKeyword(booking.getBranchName(), keyword)
                || containsKeyword(booking.getServiceName(), keyword)
                || containsKeyword(booking.getBarberName(), keyword)
                || containsKeyword(booking.getStatusDisplayName(), keyword);
    }

    private boolean hasActiveFilters() {
        return !selectedBranchId.isEmpty()
                || !selectedStatus.isEmpty()
                || !selectedDate.isEmpty()
                || !searchQuery.trim().isEmpty();
    }

    private void showDatePicker() {
        if (!ensureAdminSession()) {
            return;
        }

        Calendar calendar = Calendar.getInstance();

        Date existingDate = parseIsoDate(selectedDate);

        if (existingDate != null) {
            calendar.setTime(existingDate);
        }

        DatePickerDialog datePickerDialog = new DatePickerDialog(
                this,
                (view, year, month, dayOfMonth) -> {
                    selectedDate = String.format(
                            Locale.US,
                            "%04d-%02d-%02d",
                            year,
                            month + 1,
                            dayOfMonth
                    );

                    updateDateControls();

                    if (dataReady) {
                        applyFilters();
                    }
                },
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)
        );

        datePickerDialog.show();
    }

    private void clearSelectedDate() {
        selectedDate = "";
        updateDateControls();

        if (dataReady) {
            applyFilters();
        }
    }

    private void updateDateControls() {
        if (selectedDate.isEmpty()) {
            btnAdminBookingSelectDate.setText("Chọn ngày");
            btnAdminBookingClearDate.setVisibility(View.GONE);
        } else {
            btnAdminBookingSelectDate.setText(
                    "Ngày: " + formatDisplayDate(selectedDate)
            );

            btnAdminBookingClearDate.setVisibility(View.VISIBLE);
        }
    }

    private void resetFilters() {
        selectedBranchId = "";
        selectedStatus = "";
        selectedDate = "";
        searchQuery = "";

        restoreFilterLabels();
        updateDateControls();

        edtAdminBookingSearch.setText("");

        if (dataReady) {
            applyFilters();
        }
    }

    private void updateControlAvailability() {
        actAdminBookingBranch.setEnabled(!loading && dataReady);
        actAdminBookingStatus.setEnabled(!loading && dataReady);
        btnAdminBookingSelectDate.setEnabled(!loading && dataReady);
        btnAdminBookingClearDate.setEnabled(!loading && dataReady);
        btnAdminBookingResetFilters.setEnabled(!loading);
        btnAdminBookingRefresh.setEnabled(!loading);
    }

    private void openBookingDetail(
            @NonNull Booking booking
    ) {
        if (!ensureAdminSession()) {
            return;
        }

        String code = normalizeText(
                booking.getBookingCode()
        );

        if (code == null) {
            new MaterialAlertDialogBuilder(this)
                    .setTitle("Không thể mở chi tiết")
                    .setMessage("Mã Booking không hợp lệ.")
                    .setPositiveButton(
                            "Đóng",
                            (dialog, which) -> dialog.dismiss()
                    )
                    .show();
            return;
        }

        Intent intent = new Intent(
                this,
                AdminBookingDetailActivity.class
        );

        intent.putExtra(
                AdminBookingDetailActivity.EXTRA_BOOKING_CODE,
                code
        );

        startActivity(intent);
    }

    private void openRescheduleMonitoring() {
        if (!ensureAdminSession()) {
            return;
        }

        startActivity(new Intent(
                this,
                AdminRescheduleMonitoringActivity.class
        ));
    }

    private void setContentState(
            @NonNull ContentState state
    ) {
        layoutAdminBookingLoading.setVisibility(
                state == ContentState.LOADING
                        ? View.VISIBLE
                        : View.GONE
        );

        layoutAdminBookingEmpty.setVisibility(
                state == ContentState.EMPTY
                        ? View.VISIBLE
                        : View.GONE
        );

        layoutAdminBookingError.setVisibility(
                state == ContentState.ERROR
                        ? View.VISIBLE
                        : View.GONE
        );

        recyclerAdminBookingList.setVisibility(
                state == ContentState.LIST
                        ? View.VISIBLE
                        : View.GONE
        );

        progressAdminBookingHeader.setVisibility(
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
                && normalizeText(sessionManager.getUserId()) != null) {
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

    @NonNull
    private static String labelForSelection(
            @NonNull List<FilterOption> options,
            @NonNull String selectedId
    ) {
        for (FilterOption option : options) {
            if (option.id.equalsIgnoreCase(selectedId)) {
                return option.label;
            }
        }

        return options.isEmpty()
                ? ""
                : options.get(0).label;
    }

    private static boolean containsKeyword(
            @Nullable String value,
            @NonNull String keyword
    ) {
        return value != null
                && value.toLowerCase(Locale.ROOT).contains(keyword);
    }

    @Nullable
    private static Date parseIsoDate(
            @Nullable String isoDate
    ) {
        String normalized = normalizeText(isoDate);

        if (normalized == null) {
            return null;
        }

        SimpleDateFormat formatter = new SimpleDateFormat(
                "yyyy-MM-dd",
                Locale.US
        );

        formatter.setLenient(false);

        ParsePosition position = new ParsePosition(0);

        Date parsed = formatter.parse(
                normalized,
                position
        );

        if (parsed == null
                || position.getIndex() != normalized.length()) {
            return null;
        }

        return parsed;
    }

    @NonNull
    private static String formatDisplayDate(
            @Nullable String isoDate
    ) {
        Date parsed = parseIsoDate(isoDate);

        if (parsed == null) {
            return displayText(isoDate, "—");
        }

        SimpleDateFormat formatter = new SimpleDateFormat(
                "dd/MM/yyyy",
                VIETNAM_LOCALE
        );

        return formatter.format(parsed);
    }

    @NonNull
    private static String displayText(
            @Nullable String value,
            @NonNull String fallback
    ) {
        String normalized = normalizeText(value);

        return normalized == null
                ? fallback
                : normalized;
    }

    @NonNull
    private static String safeString(
            @Nullable String value
    ) {
        return value == null ? "" : value;
    }

    @Nullable
    private static String normalizeText(
            @Nullable String value
    ) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }

        return value.trim();
    }

    @Override
    protected void onSaveInstanceState(
            @NonNull Bundle outState
    ) {
        outState.putString(STATE_BRANCH_ID, selectedBranchId);
        outState.putString(STATE_STATUS, selectedStatus);
        outState.putString(STATE_DATE, selectedDate);
        outState.putString(STATE_SEARCH, searchQuery);

        super.onSaveInstanceState(outState);
    }

    @Override
    protected void onDestroy() {
        ++requestVersion;
        executor.shutdownNow();
        super.onDestroy();
    }
}
