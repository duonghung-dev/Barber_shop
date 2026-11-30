package com.example.barber_shop.ui.barber.booking;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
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
import com.example.barber_shop.data.remote.dto.response.BookingResponse;
import com.example.barber_shop.data.remote.dto.response.BranchResponse;
import com.example.barber_shop.data.remote.dto.response.ServiceResponse;
import com.example.barber_shop.data.repository.BarberBookingRemoteRepository;
import com.example.barber_shop.data.repository.BranchRepository;
import com.example.barber_shop.data.repository.ServiceRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;

import java.text.NumberFormat;
import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;

public class BarberBookingActivity extends AppCompatActivity {

    private static final String STATE_SELECTED_FILTER = "state_selected_filter";
    private static final String STATE_START_DATE = "state_start_date";
    private static final String STATE_END_DATE = "state_end_date";
    private static final String STATE_SEARCH_QUERY = "state_search_query";
    private static final String STATE_SORT_DESCENDING = "state_sort_descending";
    private static final String STATE_FILTERS_EXPANDED = "state_filters_expanded";

    private static final String COUNT_NOT_LOADED = "—";

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private static final TimeZone VIETNAM_TIME_ZONE =
            TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    private static final TimeZone UTC_TIME_ZONE =
            TimeZone.getTimeZone("UTC");

    private View btnBarberBookingBack;
    private View btnBarberBookingRefresh;

    private TextView txtBarberBookingTotalCount;
    private TextView txtBarberBookingPendingCount;
    private TextView txtBarberBookingConfirmedCount;
    private TextView txtBarberBookingInProgressCount;
    private TextView txtBarberBookingCompletedCount;
    private TextView txtBarberBookingCancelledCount;
    private TextView txtBarberBookingDateRange;
    private TextView txtBarberBookingResultCount;

    private TextInputEditText edtBarberBookingSearch;

    private MaterialButton btnBarberBookingSelectDate;
    private MaterialButton btnBarberBookingSelectEndDate;
    private MaterialButton btnBarberBookingSort;
    private MaterialButton btnBarberBookingToggleFilters;

    private View btnBarberBookingClearDate;
    private View btnBarberBookingResetFilters;
    private View layoutBarberBookingAdvancedFilters;

    private ChipGroup chipGroupBarberBookingStatus;

    private RecyclerView recyclerBarberBookings;
    private BarberTodayBookingAdapter bookingAdapter;

    private View layoutBarberBookingEmpty;
    private TextView txtBarberBookingEmptyTitle;
    private TextView txtBarberBookingEmptyMessage;
    private View btnBarberBookingClearFilters;

    private View layoutBarberBookingLoading;

    private View layoutBarberBookingError;
    private TextView txtBarberBookingError;
    private View btnBarberBookingRetry;

    private SessionManager sessionManager;
    private SessionManager.SessionSnapshot loadedSession;

    private final List<BookingResponse> allBookings =
            new ArrayList<>();

    private final Map<String, String> serviceNames =
            new HashMap<>();

    private final Map<String, String> branchNames =
            new HashMap<>();

    private final Map<String, Long> bookingStartTimes =
            new HashMap<>();

    private final Set<String> visibleBookingIds =
            new HashSet<>();

    private int selectedFilterId = R.id.chipBarberBookingAll;

    private String selectedStartDate;
    private String selectedEndDate;
    private String searchQuery = "";

    private boolean sortDescending = true;
    private boolean filtersExpanded = false;
    private boolean updatingControls = false;

    private boolean hasLoadedData = false;
    private boolean isLoading = false;
    private boolean isScreenActive = false;
    private boolean isRedirectingToLogin = false;

    private boolean serviceCatalogLoading = false;
    private boolean branchCatalogLoading = false;
    private boolean serviceCatalogFailed = false;
    private boolean branchCatalogFailed = false;

    private long loadRequestVersion = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);

        if (!hasValidBarberSession()) {
            openLogin();
            return;
        }

        restoreScreenState(savedInstanceState);

        EdgeToEdge.enable(this);

        setContentView(R.layout.activity_barber_booking);

        setupWindowInsets();
        initViews();
        setupRecyclerView();
        setupStatusFilters();
        setupSearch();
        setupListeners();
        updateFilterControls();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (isFinishing()
                || isRedirectingToLogin
                || !ensureBarberSession()) {
            return;
        }

        isScreenActive = true;

        loadBookings();
    }

    @Override
    protected void onPause() {
        isScreenActive = false;
        isLoading = false;

        loadRequestVersion++;

        super.onPause();
    }

    @Override
    protected void onDestroy() {
        isScreenActive = false;
        isLoading = false;

        loadRequestVersion++;

        loadedSession = null;

        allBookings.clear();
        serviceNames.clear();
        branchNames.clear();
        bookingStartTimes.clear();
        visibleBookingIds.clear();

        super.onDestroy();
    }

    private void restoreScreenState(
            @Nullable Bundle savedInstanceState
    ) {
        if (savedInstanceState == null) {
            return;
        }

        int restoredFilter = savedInstanceState.getInt(
                STATE_SELECTED_FILTER,
                R.id.chipBarberBookingAll
        );

        if (isSupportedFilter(restoredFilter)) {
            selectedFilterId = restoredFilter;
        }

        selectedStartDate = normalizeOptional(
                savedInstanceState.getString(
                        STATE_START_DATE
                )
        );

        selectedEndDate = normalizeOptional(
                savedInstanceState.getString(
                        STATE_END_DATE
                )
        );

        searchQuery = savedInstanceState.getString(
                STATE_SEARCH_QUERY,
                ""
        );

        sortDescending = savedInstanceState.getBoolean(
                STATE_SORT_DESCENDING,
                true
        );

        filtersExpanded = savedInstanceState.getBoolean(
                STATE_FILTERS_EXPANDED,
                false
        );

        if (!isValidDateRange(
                selectedStartDate,
                selectedEndDate
        )) {
            selectedStartDate = null;
            selectedEndDate = null;
        }
    }

    private void setupWindowInsets() {
        View root = findViewById(
                R.id.barberBookingRoot
        );

        final int initialLeft = root.getPaddingLeft();
        final int initialTop = root.getPaddingTop();
        final int initialRight = root.getPaddingRight();
        final int initialBottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (view, windowInsets) -> {

                    Insets insets = windowInsets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
                                    | WindowInsetsCompat.Type.ime()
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
        btnBarberBookingBack = findViewById(
                R.id.btnBarberBookingBack
        );

        btnBarberBookingRefresh = findViewById(
                R.id.btnBarberBookingRefresh
        );

        txtBarberBookingTotalCount = findViewById(
                R.id.txtBarberBookingTotalCount
        );

        txtBarberBookingPendingCount = findViewById(
                R.id.txtBarberBookingPendingCount
        );

        txtBarberBookingConfirmedCount = findViewById(
                R.id.txtBarberBookingConfirmedCount
        );

        txtBarberBookingInProgressCount = findViewById(
                R.id.txtBarberBookingInProgressCount
        );

        txtBarberBookingCompletedCount = findViewById(
                R.id.txtBarberBookingCompletedCount
        );

        txtBarberBookingCancelledCount = findViewById(
                R.id.txtBarberBookingCancelledCount
        );

        txtBarberBookingDateRange = findViewById(
                R.id.txtBarberBookingDateRange
        );

        txtBarberBookingResultCount = findViewById(
                R.id.txtBarberBookingResultCount
        );

        edtBarberBookingSearch = findViewById(
                R.id.edtBarberBookingSearch
        );

        btnBarberBookingSelectDate = findViewById(
                R.id.btnBarberBookingSelectDate
        );

        btnBarberBookingSelectEndDate = findViewById(
                R.id.btnBarberBookingSelectEndDate
        );

        btnBarberBookingClearDate = findViewById(
                R.id.btnBarberBookingClearDate
        );

        btnBarberBookingSort = findViewById(
                R.id.btnBarberBookingSort
        );

        btnBarberBookingToggleFilters = findViewById(
                R.id.btnBarberBookingToggleFilters
        );

        btnBarberBookingResetFilters = findViewById(
                R.id.btnBarberBookingResetFilters
        );

        layoutBarberBookingAdvancedFilters = findViewById(
                R.id.layoutBarberBookingAdvancedFilters
        );

        chipGroupBarberBookingStatus = findViewById(
                R.id.chipGroupBarberBookingStatus
        );

        recyclerBarberBookings = findViewById(
                R.id.recyclerBarberBookings
        );

        layoutBarberBookingEmpty = findViewById(
                R.id.layoutBarberBookingEmpty
        );

        txtBarberBookingEmptyTitle = findViewById(
                R.id.txtBarberBookingEmptyTitle
        );

        txtBarberBookingEmptyMessage = findViewById(
                R.id.txtBarberBookingEmptyMessage
        );

        btnBarberBookingClearFilters = findViewById(
                R.id.btnBarberBookingClearFilters
        );

        layoutBarberBookingLoading = findViewById(
                R.id.layoutBarberBookingLoading
        );

        layoutBarberBookingError = findViewById(
                R.id.layoutBarberBookingError
        );

        txtBarberBookingError = findViewById(
                R.id.txtBarberBookingError
        );

        btnBarberBookingRetry = findViewById(
                R.id.btnBarberBookingRetry
        );
    }

    private void setupRecyclerView() {
        bookingAdapter = new BarberTodayBookingAdapter(
                this::showBookingDetails
        );

        recyclerBarberBookings.setLayoutManager(
                new LinearLayoutManager(this)
        );

        recyclerBarberBookings.setHasFixedSize(true);

        recyclerBarberBookings.setAdapter(
                bookingAdapter
        );

        recyclerBarberBookings.setVisibility(
                View.GONE
        );
    }

    private void setupStatusFilters() {
        chipGroupBarberBookingStatus.check(
                selectedFilterId
        );

        chipGroupBarberBookingStatus
                .setOnCheckedStateChangeListener(
                        (group, checkedIds) -> {

                            if (updatingControls
                                    || checkedIds.isEmpty()) {
                                return;
                            }

                            int checkedId =
                                    checkedIds.get(0);

                            if (!isSupportedFilter(
                                    checkedId
                            )) {
                                return;
                            }

                            selectedFilterId = checkedId;

                            applyFilters();
                        }
                );
    }

    private void setupSearch() {
        edtBarberBookingSearch.setText(
                searchQuery
        );

        edtBarberBookingSearch.addTextChangedListener(
                new TextWatcher() {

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
                        if (updatingControls) {
                            return;
                        }

                        searchQuery =
                                s.toString().trim();

                        applyFilters();
                    }

                    @Override
                    public void afterTextChanged(
                            Editable s
                    ) {
                    }
                }
        );
    }

    private void setupListeners() {
        btnBarberBookingBack.setOnClickListener(
                v -> finish()
        );

        btnBarberBookingRefresh.setOnClickListener(
                v -> refreshBookings()
        );

        btnBarberBookingRetry.setOnClickListener(
                v -> refreshBookings()
        );

        btnBarberBookingSelectDate.setOnClickListener(
                v -> showDatePicker(true)
        );

        btnBarberBookingSelectEndDate.setOnClickListener(
                v -> showDatePicker(false)
        );

        btnBarberBookingClearDate.setOnClickListener(
                v -> clearDateFilter()
        );

        btnBarberBookingSort.setOnClickListener(
                v -> showSortDialog()
        );

        btnBarberBookingToggleFilters.setOnClickListener(
                v -> toggleAdvancedFilters()
        );

        btnBarberBookingResetFilters.setOnClickListener(
                v -> clearAllFilters()
        );

        btnBarberBookingClearFilters.setOnClickListener(
                v -> clearAllFilters()
        );
    }

    private void toggleAdvancedFilters() {
        filtersExpanded = !filtersExpanded;

        updateAdvancedFilters();
    }

    private void updateAdvancedFilters() {
        layoutBarberBookingAdvancedFilters.setVisibility(
                filtersExpanded
                        ? View.VISIBLE
                        : View.GONE
        );

        btnBarberBookingToggleFilters.setText(
                filtersExpanded
                        ? "Bộ lọc nâng cao ▴"
                        : "Bộ lọc nâng cao ▾"
        );
    }

    private void updateFilterControls() {
        updatingControls = true;

        chipGroupBarberBookingStatus.check(
                selectedFilterId
        );

        edtBarberBookingSearch.setText(
                searchQuery
        );

        updateDateFilterButtons();
        updateSortButton();
        updateAdvancedFilters();

        updatingControls = false;
    }

    private void showDatePicker(
            boolean selectingStartDate
    ) {
        if (!isScreenActive
                || !ensureBarberSession()) {
            return;
        }

        Calendar calendar = Calendar.getInstance(
                VIETNAM_TIME_ZONE
        );

        String currentDate = selectingStartDate
                ? selectedStartDate
                : selectedEndDate;

        if (currentDate == null) {
            currentDate = selectingStartDate
                    ? selectedEndDate
                    : selectedStartDate;
        }

        Date parsedDate = parseLocalDate(
                currentDate
        );

        if (parsedDate != null) {
            calendar.setTime(parsedDate);
        }

        DatePickerDialog dialog = new DatePickerDialog(
                this,
                (view, year, month, day) -> {

                    String selectedDate = String.format(
                            Locale.US,
                            "%04d-%02d-%02d",
                            year,
                            month + 1,
                            day
                    );

                    applySelectedDate(
                            selectingStartDate,
                            selectedDate
                    );
                },
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)
        );

        dialog.show();
    }

    private void applySelectedDate(
            boolean selectingStartDate,
            @NonNull String selectedDate
    ) {
        if (!isScreenActive
                || !ensureBarberSession()) {
            return;
        }

        String newStartDate = selectingStartDate
                ? selectedDate
                : selectedStartDate;

        String newEndDate = selectingStartDate
                ? selectedEndDate
                : selectedDate;

        if (!isValidDateRange(
                newStartDate,
                newEndDate
        )) {
            Toast.makeText(
                    this,
                    "Ngày kết thúc không được trước ngày bắt đầu.",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        selectedStartDate = newStartDate;
        selectedEndDate = newEndDate;

        updateDateFilterButtons();

        loadBookings();
    }

    private void updateDateFilterButtons() {
        btnBarberBookingSelectDate.setText(
                selectedStartDate == null
                        ? "Chọn ngày"
                        : formatLocalDate(
                        selectedStartDate
                )
        );

        btnBarberBookingSelectEndDate.setText(
                selectedEndDate == null
                        ? "Chọn ngày"
                        : formatLocalDate(
                        selectedEndDate
                )
        );

        btnBarberBookingClearDate.setVisibility(
                hasDateFilter()
                        ? View.VISIBLE
                        : View.GONE
        );

        txtBarberBookingDateRange.setText(
                getDateRangeText()
        );
    }

    @NonNull
    private String getDateRangeText() {
        if (selectedStartDate == null
                && selectedEndDate == null) {
            return "Tất cả thời gian";
        }

        if (selectedStartDate != null
                && selectedEndDate == null) {
            return "Từ "
                    + formatLocalDate(
                    selectedStartDate
            );
        }

        if (selectedStartDate == null) {
            return "Đến hết "
                    + formatLocalDate(
                    selectedEndDate
            );
        }

        if (selectedStartDate.equals(
                selectedEndDate
        )) {
            return formatLocalDate(
                    selectedStartDate
            );
        }

        return formatLocalDate(selectedStartDate)
                + " – "
                + formatLocalDate(selectedEndDate);
    }

    private void clearDateFilter() {
        if (!isScreenActive
                || !ensureBarberSession()) {
            return;
        }

        if (!hasDateFilter()) {
            return;
        }

        selectedStartDate = null;
        selectedEndDate = null;

        updateDateFilterButtons();

        loadBookings();
    }

    private boolean hasDateFilter() {
        return selectedStartDate != null
                || selectedEndDate != null;
    }

    private boolean isValidDateRange(
            @Nullable String startDate,
            @Nullable String endDate
    ) {
        Date start = parseLocalDate(startDate);
        Date end = parseLocalDate(endDate);

        if (startDate != null && start == null) {
            return false;
        }

        if (endDate != null && end == null) {
            return false;
        }

        return start == null
                || end == null
                || !start.after(end);
    }

    private void showSortDialog() {
        if (!isScreenActive
                || !ensureBarberSession()) {
            return;
        }

        String[] options = {
                "Mới nhất trước",
                "Cũ nhất trước"
        };

        new MaterialAlertDialogBuilder(this)
                .setTitle("Sắp xếp theo thời gian hẹn")
                .setSingleChoiceItems(
                        options,
                        sortDescending ? 0 : 1,
                        (dialog, which) -> {

                            sortDescending = which == 0;

                            updateSortButton();

                            applyFilters();

                            dialog.dismiss();
                        }
                )
                .setNegativeButton(
                        "Đóng",
                        null
                )
                .show();
    }

    private void updateSortButton() {
        btnBarberBookingSort.setText(
                sortDescending
                        ? "Mới nhất trước ▾"
                        : "Cũ nhất trước ▾"
        );
    }

    private void clearAllFilters() {
        if (!isScreenActive
                || !ensureBarberSession()) {
            return;
        }

        boolean shouldReload =
                hasDateFilter() || !hasLoadedData;

        selectedStartDate = null;
        selectedEndDate = null;

        selectedFilterId =
                R.id.chipBarberBookingAll;

        searchQuery = "";
        sortDescending = true;
        filtersExpanded = false;

        updateFilterControls();

        if (shouldReload) {
            loadBookings();
        } else {
            applyFilters();
        }
    }

    private boolean hasActiveFilters() {
        return hasDateFilter()
                || !isBlank(searchQuery)
                || selectedFilterId
                != R.id.chipBarberBookingAll;
    }

    private void refreshBookings() {
        if (!isScreenActive
                || isLoading
                || !ensureBarberSession()) {
            return;
        }

        loadBookings();
    }

    private void loadBookings() {
        if (!isScreenActive
                || !ensureBarberSession()) {
            return;
        }

        final SessionManager.SessionSnapshot snapshot =
                sessionManager.getSessionSnapshot();

        if (!isValidBarberSnapshot(snapshot)) {
            openLogin();
            return;
        }

        if (!isValidDateRange(
                selectedStartDate,
                selectedEndDate
        )) {
            Toast.makeText(
                    this,
                    "Khoảng ngày hẹn không hợp lệ.",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        String startFrom = buildStartFrom(
                selectedStartDate
        );

        String startTo = buildStartTo(
                selectedEndDate
        );

        final long requestVersion =
                ++loadRequestVersion;

        resetBookingData();

        updateDateFilterButtons();

        showLoading();

        BarberBookingRemoteRepository
                .getBarberBookingsFiltered(
                        this,
                        null,
                        startFrom,
                        startTo,
                        new BarberBookingRemoteRepository.BarberBookingsCallback() {

                            @Override
                            public void onSuccess(
                                    @NonNull List<BookingResponse> bookings
                            ) {
                                if (!canApplyResult(
                                        requestVersion,
                                        snapshot
                                )) {
                                    return;
                                }

                                allBookings.clear();
                                allBookings.addAll(bookings);

                                prepareBookingStartTimes();

                                loadedSession = snapshot;
                                hasLoadedData = true;

                                serviceCatalogLoading =
                                        !bookings.isEmpty();

                                branchCatalogLoading =
                                        !bookings.isEmpty();

                                setLoadingState(false);

                                updateStatistics();

                                applyFilters();

                                if (!bookings.isEmpty()) {

                                    loadServiceCatalog(
                                            requestVersion,
                                            snapshot
                                    );

                                    loadBranchCatalog(
                                            requestVersion,
                                            snapshot
                                    );
                                }
                            }

                            @Override
                            public void onError(
                                    @NonNull String message
                            ) {
                                if (!canApplyResult(
                                        requestVersion,
                                        snapshot
                                )) {
                                    return;
                                }

                                hasLoadedData = false;
                                loadedSession = null;

                                setLoadingState(false);

                                resetStatistics();

                                txtBarberBookingResultCount
                                        .setText(
                                                "Không thể tải lịch hẹn"
                                        );

                                showError(message);
                            }
                        }
                );
    }

    private void loadServiceCatalog(
            long requestVersion,
            @NonNull SessionManager.SessionSnapshot snapshot
    ) {
        ServiceRepository.getPublicServices(
                new ServiceRepository.PublicServicesCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull List<ServiceResponse> services
                    ) {
                        if (!canApplyResult(
                                requestVersion,
                                snapshot
                        )) {
                            return;
                        }

                        serviceNames.clear();

                        for (ServiceResponse service
                                : services) {

                            if (service == null
                                    || isBlank(service.getId())
                                    || isBlank(service.getName())) {
                                continue;
                            }

                            serviceNames.put(
                                    normalizeId(service.getId()),
                                    service.getName().trim()
                            );
                        }

                        serviceCatalogLoading = false;
                        serviceCatalogFailed = false;

                        bookingAdapter.setServiceCatalog(
                                services
                        );

                        applyFilters();
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canApplyResult(
                                requestVersion,
                                snapshot
                        )) {
                            return;
                        }

                        serviceNames.clear();

                        serviceCatalogLoading = false;
                        serviceCatalogFailed = true;

                        bookingAdapter.setServiceCatalog(
                                null
                        );

                        applyFilters();
                    }
                }
        );
    }

    private void loadBranchCatalog(
            long requestVersion,
            @NonNull SessionManager.SessionSnapshot snapshot
    ) {
        BranchRepository.getPublicBranches(
                new BranchRepository.PublicBranchesCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull List<BranchResponse> branches
                    ) {
                        if (!canApplyResult(
                                requestVersion,
                                snapshot
                        )) {
                            return;
                        }

                        branchNames.clear();

                        for (BranchResponse branch
                                : branches) {

                            if (branch == null
                                    || isBlank(branch.getId())
                                    || isBlank(branch.getName())) {
                                continue;
                            }

                            branchNames.put(
                                    normalizeId(branch.getId()),
                                    branch.getName().trim()
                            );
                        }

                        branchCatalogLoading = false;
                        branchCatalogFailed = false;

                        bookingAdapter.setBranchCatalog(
                                branches
                        );

                        applyFilters();
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canApplyResult(
                                requestVersion,
                                snapshot
                        )) {
                            return;
                        }

                        branchNames.clear();

                        branchCatalogLoading = false;
                        branchCatalogFailed = true;

                        bookingAdapter.setBranchCatalog(
                                null
                        );

                        applyFilters();
                    }
                }
        );
    }

    private void prepareBookingStartTimes() {
        bookingStartTimes.clear();

        for (BookingResponse booking
                : allBookings) {

            Date startAt = parseIsoDate(
                    booking.getStartAt()
            );

            if (startAt != null) {
                bookingStartTimes.put(
                        booking.getId(),
                        startAt.getTime()
                );
            }
        }
    }

    private void updateStatistics() {
        int pendingCount = 0;
        int confirmedCount = 0;
        int inProgressCount = 0;
        int completedCount = 0;
        int cancelledCount = 0;

        for (BookingResponse booking
                : allBookings) {

            if (booking.isPending()) {
                pendingCount++;

            } else if (booking.isConfirmed()) {
                confirmedCount++;

            } else if (booking.isInProgress()) {
                inProgressCount++;

            } else if (booking.isCompleted()) {
                completedCount++;

            } else if (booking.isCancelled()) {
                cancelledCount++;
            }
        }

        setCount(
                txtBarberBookingTotalCount,
                allBookings.size()
        );

        setCount(
                txtBarberBookingPendingCount,
                pendingCount
        );

        setCount(
                txtBarberBookingConfirmedCount,
                confirmedCount
        );

        setCount(
                txtBarberBookingInProgressCount,
                inProgressCount
        );

        setCount(
                txtBarberBookingCompletedCount,
                completedCount
        );

        setCount(
                txtBarberBookingCancelledCount,
                cancelledCount
        );
    }

    private void applyFilters() {
        if (!hasLoadedData
                || !isScreenActive
                || !ensureBarberSession()) {
            return;
        }

        if (!sessionManager.isCurrentSession(
                loadedSession
        )) {
            loadBookings();
            return;
        }

        String selectedStatus =
                getSelectedStatus();

        String normalizedQuery =
                normalizeSearchText(
                        searchQuery
                );

        List<BookingResponse> filteredBookings =
                new ArrayList<>();

        for (BookingResponse booking
                : allBookings) {

            if (selectedStatus != null
                    && !selectedStatus.equalsIgnoreCase(
                    booking.getStatus()
            )) {
                continue;
            }

            if (!matchesSearch(
                    booking,
                    normalizedQuery
            )) {
                continue;
            }

            filteredBookings.add(booking);
        }

        sortBookings(filteredBookings);

        visibleBookingIds.clear();

        for (BookingResponse booking
                : filteredBookings) {
            visibleBookingIds.add(
                    booking.getId()
            );
        }

        bookingAdapter.setBookings(
                filteredBookings
        );

        txtBarberBookingResultCount.setText(
                "Hiển thị "
                        + formatCount(
                        filteredBookings.size()
                )
                        + "/"
                        + formatCount(
                        allBookings.size()
                )
                        + " lịch hẹn"
        );

        if (filteredBookings.isEmpty()) {
            showFilteredEmptyState();
            return;
        }

        if (!normalizedQuery.isEmpty()
                && isCatalogLoading()) {

            txtBarberBookingResultCount.append(
                    "\nĐang cập nhật tên dịch vụ, chi nhánh..."
            );

        } else if (!normalizedQuery.isEmpty()
                && hasCatalogError()) {

            txtBarberBookingResultCount.append(
                    "\nMột số tên chưa tải được."
            );
        }

        showBookingList();
    }

    private boolean matchesSearch(
            @NonNull BookingResponse booking,
            @NonNull String normalizedQuery
    ) {
        if (normalizedQuery.isEmpty()) {
            return true;
        }

        String serviceName = serviceNames.get(
                normalizeId(
                        booking.getServiceId()
                )
        );

        String branchName = branchNames.get(
                normalizeId(
                        booking.getBranchId()
                )
        );

        return containsQuery(
                booking.getId(),
                normalizedQuery
        )
                || containsQuery(
                booking.getCustomerId(),
                normalizedQuery
        )
                || containsQuery(
                booking.getServiceId(),
                normalizedQuery
        )
                || containsQuery(
                booking.getBranchId(),
                normalizedQuery
        )
                || containsQuery(
                serviceName,
                normalizedQuery
        )
                || containsQuery(
                branchName,
                normalizedQuery
        );
    }

    private boolean containsQuery(
            @Nullable String value,
            @NonNull String query
    ) {
        return normalizeSearchText(value)
                .contains(query);
    }

    private void sortBookings(
            @NonNull List<BookingResponse> bookings
    ) {
        bookings.sort((first, second) -> {

            Long firstTime = bookingStartTimes.get(
                    first.getId()
            );

            Long secondTime = bookingStartTimes.get(
                    second.getId()
            );

            if (firstTime == null
                    && secondTime == null) {

                return normalizeId(first.getId())
                        .compareTo(
                                normalizeId(second.getId())
                        );
            }

            if (firstTime == null) {
                return 1;
            }

            if (secondTime == null) {
                return -1;
            }

            int result = sortDescending
                    ? Long.compare(secondTime, firstTime)
                    : Long.compare(firstTime, secondTime);

            if (result != 0) {
                return result;
            }

            return normalizeId(first.getId())
                    .compareTo(
                            normalizeId(second.getId())
                    );
        });
    }

    private boolean isSupportedFilter(
            int filterId
    ) {
        return filterId == R.id.chipBarberBookingAll
                || filterId == R.id.chipBarberBookingPending
                || filterId == R.id.chipBarberBookingConfirmed
                || filterId == R.id.chipBarberBookingInProgress
                || filterId == R.id.chipBarberBookingCompleted
                || filterId == R.id.chipBarberBookingCancelled;
    }

    @Nullable
    private String getSelectedStatus() {
        if (selectedFilterId
                == R.id.chipBarberBookingPending) {

            return BookingResponse.STATUS_PENDING;
        }

        if (selectedFilterId
                == R.id.chipBarberBookingConfirmed) {

            return BookingResponse.STATUS_CONFIRMED;
        }

        if (selectedFilterId
                == R.id.chipBarberBookingInProgress) {

            return BookingResponse.STATUS_IN_PROGRESS;
        }

        if (selectedFilterId
                == R.id.chipBarberBookingCompleted) {

            return BookingResponse.STATUS_COMPLETED;
        }

        if (selectedFilterId
                == R.id.chipBarberBookingCancelled) {

            return BookingResponse.STATUS_CANCELLED;
        }

        return null;
    }

    private void resetBookingData() {
        hasLoadedData = false;
        loadedSession = null;

        allBookings.clear();
        serviceNames.clear();
        branchNames.clear();
        bookingStartTimes.clear();
        visibleBookingIds.clear();

        serviceCatalogLoading = false;
        branchCatalogLoading = false;
        serviceCatalogFailed = false;
        branchCatalogFailed = false;

        bookingAdapter.submitList(null);

        bookingAdapter.clearReferenceData();

        resetStatistics();

        txtBarberBookingResultCount.setText(
                "Đang tải danh sách..."
        );
    }

    private void resetStatistics() {
        TextView[] statistics = {
                txtBarberBookingTotalCount,
                txtBarberBookingPendingCount,
                txtBarberBookingConfirmedCount,
                txtBarberBookingInProgressCount,
                txtBarberBookingCompletedCount,
                txtBarberBookingCancelledCount
        };

        for (TextView statistic : statistics) {
            statistic.setText(
                    COUNT_NOT_LOADED
            );
        }
    }

    private void setCount(
            @NonNull TextView textView,
            int count
    ) {
        textView.setText(
                formatCount(count)
        );
    }

    @NonNull
    private String formatCount(int count) {
        return NumberFormat.getIntegerInstance(
                VIETNAM_LOCALE
        ).format(count);
    }

    private boolean isCatalogLoading() {
        return serviceCatalogLoading
                || branchCatalogLoading;
    }

    private boolean hasCatalogError() {
        return serviceCatalogFailed
                || branchCatalogFailed;
    }

    private void showFilteredEmptyState() {
        if (allBookings.isEmpty()) {

            if (hasDateFilter()) {

                showEmptyState(
                        "Không có lịch hẹn",
                        "Không có lịch hẹn nào trong khoảng ngày đã chọn."
                );

            } else {

                showEmptyState(
                        "Chưa có lịch hẹn",
                        "Bạn chưa có lịch hẹn nào được phân công."
                );
            }

            return;
        }

        if (!isBlank(searchQuery)
                && isCatalogLoading()) {

            showEmptyState(
                    "Đang cập nhật danh mục",
                    "Hệ thống đang tải tên dịch vụ và chi nhánh để hoàn thiện kết quả tìm kiếm."
            );

            return;
        }

        String message =
                "Không có lịch hẹn nào phù hợp với điều kiện tìm kiếm hoặc bộ lọc hiện tại.";

        if (!isBlank(searchQuery)
                && hasCatalogError()) {

            message += "\nMột số tên dịch vụ hoặc chi nhánh chưa tải được. Vui lòng làm mới danh sách.";
        }

        showEmptyState(
                "Không tìm thấy lịch hẹn",
                message
        );
    }

    private void setLoadingState(
            boolean loading
    ) {
        isLoading = loading;

        btnBarberBookingRefresh.setEnabled(
                !loading
        );

        btnBarberBookingRetry.setEnabled(
                !loading
        );
    }

    private void showLoading() {
        setLoadingState(true);

        recyclerBarberBookings.setVisibility(
                View.GONE
        );

        layoutBarberBookingEmpty.setVisibility(
                View.GONE
        );

        layoutBarberBookingError.setVisibility(
                View.GONE
        );

        layoutBarberBookingLoading.setVisibility(
                View.VISIBLE
        );
    }

    private void showBookingList() {
        layoutBarberBookingLoading.setVisibility(
                View.GONE
        );

        layoutBarberBookingEmpty.setVisibility(
                View.GONE
        );

        layoutBarberBookingError.setVisibility(
                View.GONE
        );

        recyclerBarberBookings.setVisibility(
                View.VISIBLE
        );
    }

    private void showEmptyState(
            @NonNull String title,
            @NonNull String message
    ) {
        recyclerBarberBookings.setVisibility(
                View.GONE
        );

        layoutBarberBookingLoading.setVisibility(
                View.GONE
        );

        layoutBarberBookingError.setVisibility(
                View.GONE
        );

        txtBarberBookingEmptyTitle.setText(
                title
        );

        txtBarberBookingEmptyMessage.setText(
                message
        );

        btnBarberBookingClearFilters.setVisibility(
                hasActiveFilters()
                        ? View.VISIBLE
                        : View.GONE
        );

        layoutBarberBookingEmpty.setVisibility(
                View.VISIBLE
        );
    }

    private void showError(
            @Nullable String message
    ) {
        recyclerBarberBookings.setVisibility(
                View.GONE
        );

        layoutBarberBookingLoading.setVisibility(
                View.GONE
        );

        layoutBarberBookingEmpty.setVisibility(
                View.GONE
        );

        if (isBlank(message)) {
            message =
                    "Không thể tải dữ liệu lịch hẹn. Vui lòng thử lại.";
        }

        txtBarberBookingError.setText(
                message
        );

        layoutBarberBookingError.setVisibility(
                View.VISIBLE
        );
    }

    private void showBookingDetails(
            @NonNull BookingResponse booking
    ) {
        if (!isScreenActive
                || isLoading
                || !hasLoadedData
                || !ensureBarberSession()) {
            return;
        }

        if (!sessionManager.isCurrentSession(
                loadedSession
        )) {
            loadBookings();
            return;
        }

        String bookingId = booking.getId();

        if (isBlank(bookingId)
                || !visibleBookingIds.contains(
                bookingId
        )) {
            return;
        }

        Intent intent = new Intent(
                this,
                BarberBookingDetailActivity.class
        );

        intent.putExtra(
                BarberBookingDetailActivity.EXTRA_BOOKING_CODE,
                bookingId
        );

        startActivity(intent);
    }

    private boolean canApplyResult(
            long requestVersion,
            @NonNull SessionManager.SessionSnapshot snapshot
    ) {
        if (!isScreenActive
                || isFinishing()
                || isDestroyed()
                || isRedirectingToLogin
                || requestVersion != loadRequestVersion) {

            return false;
        }

        if (!hasValidBarberSession()) {
            openLogin();
            return false;
        }

        if (!sessionManager.isCurrentSession(
                snapshot
        )) {
            loadBookings();
            return false;
        }

        return true;
    }

    private boolean isValidBarberSnapshot(
            @Nullable SessionManager.SessionSnapshot snapshot
    ) {
        return snapshot != null
                && snapshot.isAuthenticated()
                && SessionManager.ROLE_BARBER.equals(
                snapshot.getUserRole()
        )
                && !isBlank(
                snapshot.getUserId()
        );
    }

    private boolean hasValidBarberSession() {
        return sessionManager != null
                && isValidBarberSnapshot(
                sessionManager.getSessionSnapshot()
        );
    }

    private boolean ensureBarberSession() {
        if (hasValidBarberSession()) {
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
        isScreenActive = false;
        isLoading = false;
        hasLoadedData = false;

        loadedSession = null;

        loadRequestVersion++;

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

    @Nullable
    private String buildStartFrom(
            @Nullable String dateValue
    ) {
        Date date = parseLocalDate(
                dateValue
        );

        if (date == null) {
            return null;
        }

        return formatUtcDate(date);
    }

    @Nullable
    private String buildStartTo(
            @Nullable String dateValue
    ) {
        Date date = parseLocalDate(
                dateValue
        );

        if (date == null) {
            return null;
        }

        Calendar calendar = Calendar.getInstance(
                VIETNAM_TIME_ZONE
        );

        calendar.setTime(date);

        calendar.add(
                Calendar.DAY_OF_MONTH,
                1
        );

        return formatUtcDate(
                calendar.getTime()
        );
    }

    @NonNull
    private String formatUtcDate(
            @NonNull Date date
    ) {
        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
                        Locale.US
                );

        formatter.setTimeZone(
                UTC_TIME_ZONE
        );

        return formatter.format(date);
    }

    @Nullable
    private Date parseLocalDate(
            @Nullable String value
    ) {
        if (isBlank(value)
                || !value.matches(
                "[0-9]{4}-[0-9]{2}-[0-9]{2}"
        )) {
            return null;
        }

        return parseDate(
                value,
                "yyyy-MM-dd",
                VIETNAM_TIME_ZONE
        );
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
                "yyyy-MM-dd'T'HH:mm:ssXXX"
        };

        for (String pattern : patterns) {

            Date date = parseDate(
                    value.trim(),
                    pattern,
                    UTC_TIME_ZONE
            );

            if (date != null) {
                return date;
            }
        }

        return null;
    }

    @Nullable
    private Date parseDate(
            @Nullable String value,
            @NonNull String pattern,
            @NonNull TimeZone timeZone
    ) {
        if (isBlank(value)) {
            return null;
        }

        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        pattern,
                        Locale.US
                );

        formatter.setTimeZone(
                timeZone
        );

        formatter.setLenient(false);

        ParsePosition position =
                new ParsePosition(0);

        Date result = formatter.parse(
                value,
                position
        );

        if (result == null
                || position.getIndex()
                != value.length()) {

            return null;
        }

        return result;
    }

    @NonNull
    private String formatLocalDate(
            @Nullable String value
    ) {
        Date date = parseLocalDate(
                value
        );

        if (date == null) {
            return "Chưa cập nhật";
        }

        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        "dd/MM/yyyy",
                        VIETNAM_LOCALE
                );

        formatter.setTimeZone(
                VIETNAM_TIME_ZONE
        );

        return formatter.format(date);
    }

    @NonNull
    private String normalizeSearchText(
            @Nullable String value
    ) {
        return isBlank(value)
                ? ""
                : value.trim().toLowerCase(
                VIETNAM_LOCALE
        );
    }

    @NonNull
    private String normalizeId(
            @Nullable String value
    ) {
        return isBlank(value)
                ? ""
                : value.trim().toLowerCase(
                Locale.ROOT
        );
    }

    @Nullable
    private String normalizeOptional(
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

    @Override
    protected void onSaveInstanceState(
            @NonNull Bundle outState
    ) {
        outState.putInt(
                STATE_SELECTED_FILTER,
                selectedFilterId
        );

        outState.putString(
                STATE_START_DATE,
                selectedStartDate
        );

        outState.putString(
                STATE_END_DATE,
                selectedEndDate
        );

        outState.putString(
                STATE_SEARCH_QUERY,
                searchQuery
        );

        outState.putBoolean(
                STATE_SORT_DESCENDING,
                sortDescending
        );

        outState.putBoolean(
                STATE_FILTERS_EXPANDED,
                filtersExpanded
        );

        super.onSaveInstanceState(outState);
    }
}