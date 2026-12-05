package com.example.barber_shop.ui.admin.customer;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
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
import com.example.barber_shop.data.remote.dto.response.BookingResponse;
import com.example.barber_shop.data.remote.dto.response.UserProfileResponse;
import com.example.barber_shop.data.repository.AdminBookingRemoteRepository;
import com.example.barber_shop.data.repository.AdminCustomerRemoteRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

public class AdminCustomerListActivity extends AppCompatActivity {

    private static final String STATE_SEARCH =
            "admin_customer_search";

    private static final String STATE_FILTER =
            "admin_customer_filter";

    private static final String STATE_STATUS =
            "admin_customer_status";

    private static final String STATE_SESSION =
            "admin_customer_session";

    private static final String FILTER_ALL = "ALL";

    private static final String FILTER_BOOKED = "BOOKED";

    private static final String FILTER_NOT_BOOKED = "NOT_BOOKED";

    private final List<UserProfileResponse> allCustomers =
            new ArrayList<>();

    private final List<BookingResponse> allBookings =
            new ArrayList<>();

    private final Map<String, Integer> bookingCounts =
            new HashMap<>();

    private SessionManager sessionManager;

    private SessionManager.SessionSnapshot screenSession;

    private AdminCustomerAdapter customerAdapter;

    private TextInputEditText edtSearch;

    private MaterialAutoCompleteTextView actBookingFilter;

    private MaterialAutoCompleteTextView actStatusFilter;

    private RecyclerView recyclerCustomers;

    private String searchQuery = "";

    private String selectedFilter = FILTER_ALL;

    private String selectedStatus =
            AdminCustomerRemoteRepository.STATUS_ALL;

    private int loadVersion;

    private boolean initialized;

    private boolean hasResumedOnce;

    private boolean redirectingToLogin;

    private boolean dataReady;

    private boolean bookingDataAvailable;

    private boolean loading;

    private boolean updatingControls;

    private enum ContentState {
        LOADING,
        LIST,
        EMPTY,
        ERROR
    }

    private static final class FilterOption {

        private final String value;

        private final String label;

        private FilterOption(
                String value,
                String label
        ) {
            this.value = value;
            this.label = label;
        }

        @NonNull
        @Override
        public String toString() {
            return label;
        }
    }

    @Override
    protected void onCreate(
            @Nullable Bundle savedInstanceState
    ) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);

        screenSession = sessionManager.getSessionSnapshot();

        if (!ensureAdminSession()) {
            return;
        }

        restoreState(savedInstanceState);

        EdgeToEdge.enable(this);

        setContentView(R.layout.activity_admin_customer_list);

        setupWindowInsets();

        initViews();

        setupRecyclerView();

        setupFilters();

        setupListeners();

        updatingControls = true;

        edtSearch.setText(searchQuery);

        if (edtSearch.getText() != null) {

            edtSearch.setSelection(
                    edtSearch.getText().length()
            );
        }

        updateFilterLabels();

        updatingControls = false;

        initialized = true;

        loadCustomers();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (!initialized
                || redirectingToLogin
                || !ensureAdminSession()) {

            return;
        }

        if (hasResumedOnce && !loading) {

            loadCustomers();
        }

        hasResumedOnce = true;
    }

    private void setupWindowInsets() {

        View root = findViewById(
                R.id.adminCustomerListRoot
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
                                    | WindowInsetsCompat.Type.ime()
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

        edtSearch = findViewById(
                R.id.edtAdminCustomerSearch
        );

        actBookingFilter = findViewById(
                R.id.actAdminCustomerBookingFilter
        );

        actStatusFilter = findViewById(
                R.id.actAdminCustomerStatusFilter
        );

        recyclerCustomers = findViewById(
                R.id.recyclerAdminCustomers
        );

        edtSearch.setSaveEnabled(false);

        actBookingFilter.setSaveEnabled(false);

        actStatusFilter.setSaveEnabled(false);
    }

    private void setupRecyclerView() {

        customerAdapter = new AdminCustomerAdapter(
                this::openCustomerDetail
        );

        recyclerCustomers.setLayoutManager(
                new LinearLayoutManager(this)
        );

        recyclerCustomers.setAdapter(customerAdapter);

        recyclerCustomers.setHasFixedSize(false);
    }

    private void setupFilters() {

        List<FilterOption> bookingOptions =
                new ArrayList<>();

        bookingOptions.add(
                new FilterOption(
                        FILTER_ALL,
                        "Tất cả khách hàng"
                )
        );

        bookingOptions.add(
                new FilterOption(
                        FILTER_BOOKED,
                        "Đã từng đặt lịch"
                )
        );

        bookingOptions.add(
                new FilterOption(
                        FILTER_NOT_BOOKED,
                        "Chưa đặt lịch"
                )
        );

        actBookingFilter.setAdapter(
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_dropdown_item_1line,
                        bookingOptions
                )
        );

        List<FilterOption> statusOptions =
                new ArrayList<>();

        statusOptions.add(
                new FilterOption(
                        AdminCustomerRemoteRepository.STATUS_ALL,
                        "Tất cả tài khoản"
                )
        );

        statusOptions.add(
                new FilterOption(
                        AdminCustomerRemoteRepository.STATUS_ACTIVE,
                        "Đang hoạt động"
                )
        );

        statusOptions.add(
                new FilterOption(
                        AdminCustomerRemoteRepository.STATUS_INACTIVE,
                        "Đã vô hiệu hóa"
                )
        );

        actStatusFilter.setAdapter(
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_dropdown_item_1line,
                        statusOptions
                )
        );
    }

    private void setupListeners() {

        MaterialToolbar toolbar = findViewById(
                R.id.toolbarAdminCustomerList
        );

        toolbar.setNavigationOnClickListener(
                view -> finish()
        );

        edtSearch.addTextChangedListener(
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

                        searchQuery = s == null
                                ? ""
                                : s.toString();

                        if (dataReady && !loading) {

                            applyFilters();
                        }
                    }

                    @Override
                    public void afterTextChanged(
                            Editable s
                    ) {
                    }
                }
        );

        edtSearch.setOnEditorActionListener(
                (view, actionId, event) -> {

                    if (actionId == EditorInfo.IME_ACTION_SEARCH) {

                        hideKeyboard();

                        edtSearch.clearFocus();

                        return true;
                    }

                    return false;
                }
        );

        actBookingFilter.setOnItemClickListener(
                (parent, view, position, id) -> {

                    if (!canUseFilters()
                            || !bookingDataAvailable) {

                        updateFilterLabels();

                        return;
                    }

                    Object item =
                            parent.getItemAtPosition(position);

                    if (item instanceof FilterOption) {

                        selectedFilter =
                                ((FilterOption) item).value;

                        updateFilterLabels();

                        applyFilters();
                    }
                }
        );

        actStatusFilter.setOnItemClickListener(
                (parent, view, position, id) -> {

                    if (!canUseFilters()) {

                        updateFilterLabels();

                        return;
                    }

                    Object item =
                            parent.getItemAtPosition(position);

                    if (item instanceof FilterOption) {

                        selectedStatus =
                                ((FilterOption) item).value;

                        updateFilterLabels();

                        applyFilters();
                    }
                }
        );

        findViewById(
                R.id.btnAdminCustomerResetFilters
        ).setOnClickListener(
                view -> resetFilters()
        );

        findViewById(
                R.id.btnAdminCustomerRefresh
        ).setOnClickListener(
                view -> loadCustomers()
        );

        findViewById(
                R.id.btnAdminCustomerRetry
        ).setOnClickListener(
                view -> loadCustomers()
        );
    }

    private void loadCustomers() {

        if (loading || !ensureAdminSession()) {
            return;
        }

        int version = ++loadVersion;

        hideKeyboard();

        edtSearch.clearFocus();

        loading = true;

        dataReady = false;

        bookingDataAvailable = false;

        allCustomers.clear();

        allBookings.clear();

        bookingCounts.clear();

        customerAdapter.clearCustomers();

        customerAdapter.setInteractionEnabled(false);

        clearStatistics();

        visible(
                R.id.cardAdminCustomerReferenceWarning,
                false
        );

        visible(
                R.id.cardAdminCustomerActiveFilters,
                false
        );

        text(R.id.txtAdminCustomerResultCount)
                .setText("Đang tải dữ liệu...");

        text(R.id.txtAdminCustomerLoadingMessage)
                .setText("Đang tải danh sách khách hàng...");

        setContentState(ContentState.LOADING);

        updateControlAvailability();

        AdminCustomerRemoteRepository.getAllCustomers(
                this,
                new AdminCustomerRemoteRepository
                        .ResultCallback<List<UserProfileResponse>>() {

                    @Override
                    public void onSuccess(
                            @NonNull List<UserProfileResponse> data
                    ) {
                        if (!canHandleResult(version)) {
                            return;
                        }

                        allCustomers.clear();

                        allCustomers.addAll(data);

                        if (allCustomers.isEmpty()) {

                            bookingDataAvailable = true;

                            finishLoading(version, null);

                            return;
                        }

                        loadBookings(version);
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canHandleResult(version)) {
                            return;
                        }

                        showLoadError(message);
                    }
                }
        );
    }

    private void loadBookings(
            int version
    ) {
        if (!canHandleResult(version)) {
            return;
        }

        text(R.id.txtAdminCustomerLoadingMessage)
                .setText("Đang tải lịch sử đặt lịch của khách hàng...");

        AdminBookingRemoteRepository.getAllBookings(
                this,
                new AdminBookingRemoteRepository
                        .ResultCallback<List<BookingResponse>>() {

                    @Override
                    public void onSuccess(
                            @NonNull List<BookingResponse> data
                    ) {
                        if (!canHandleResult(version)) {
                            return;
                        }

                        allBookings.clear();

                        allBookings.addAll(data);

                        bookingCounts.clear();

                        bookingCounts.putAll(
                                AdminCustomerAdapter
                                        .calculateBookingCounts(
                                                allBookings
                                        )
                        );

                        bookingDataAvailable = true;

                        finishLoading(version, null);
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canHandleResult(version)) {
                            return;
                        }

                        allBookings.clear();

                        bookingCounts.clear();

                        bookingDataAvailable = false;

                        finishLoading(version, message);
                    }
                }
        );
    }

    private void finishLoading(
            int version,
            @Nullable String bookingError
    ) {
        if (!canHandleResult(version)) {
            return;
        }

        loading = false;

        dataReady = true;

        if (!bookingDataAvailable) {

            boolean filterWasActive =
                    !FILTER_ALL.equals(selectedFilter);

            selectedFilter = FILTER_ALL;

            String warning =
                    "Chưa thể tải lịch sử đặt lịch. "
                            + "Số lượng Booking và thống kê "
                            + "lịch sử hiện chưa xác định.";

            if (filterWasActive) {

                warning += "\nBộ lọc lịch sử đặt lịch "
                        + "đã được đặt lại.";
            }

            String error = safeText(bookingError);

            if (!error.isEmpty()) {

                warning += "\nChi tiết: " + error;
            }

            warning += "\nVui lòng làm mới dữ liệu để thử lại.";

            text(R.id.txtAdminCustomerReferenceWarning)
                    .setText(warning);

            visible(
                    R.id.cardAdminCustomerReferenceWarning,
                    true
            );

        } else {

            visible(
                    R.id.cardAdminCustomerReferenceWarning,
                    false
            );
        }

        updateFilterLabels();

        updateStatistics();

        applyFilters();
    }

    private void updateStatistics() {

        int active = 0;

        int inactive = 0;

        int booked = 0;

        int notBooked = 0;

        for (UserProfileResponse customer : allCustomers) {

            String status = customer.getStatus();

            if (AdminCustomerRemoteRepository.STATUS_ACTIVE
                    .equals(status)) {

                active++;

            } else if (
                    AdminCustomerRemoteRepository.STATUS_INACTIVE
                            .equals(status)
            ) {

                inactive++;
            }

            if (bookingDataAvailable) {

                int count = getBookingCount(
                        customer.getId()
                );

                if (count > 0) {

                    booked++;

                } else if (count == 0) {

                    notBooked++;
                }
            }
        }

        text(R.id.txtAdminCustomerTotalCount)
                .setText(
                        String.valueOf(allCustomers.size())
                );

        text(R.id.txtAdminCustomerActiveCount)
                .setText(
                        String.valueOf(active)
                );

        text(R.id.txtAdminCustomerInactiveCount)
                .setText(
                        String.valueOf(inactive)
                );

        text(R.id.txtAdminCustomerBookedCount)
                .setText(
                        bookingDataAvailable
                                ? String.valueOf(booked)
                                : "—"
                );

        text(R.id.txtAdminCustomerNotBookedCount)
                .setText(
                        bookingDataAvailable
                                ? String.valueOf(notBooked)
                                : "—"
                );

        text(R.id.txtAdminCustomerSummaryScope)
                .setText("Tất cả");
    }

    private void clearStatistics() {

        int[] ids = {
                R.id.txtAdminCustomerTotalCount,
                R.id.txtAdminCustomerActiveCount,
                R.id.txtAdminCustomerInactiveCount,
                R.id.txtAdminCustomerBookedCount,
                R.id.txtAdminCustomerNotBookedCount
        };

        for (int id : ids) {

            text(id).setText("—");
        }
    }

    private void applyFilters() {

        if (!dataReady
                || loading
                || !ensureAdminSession()) {

            return;
        }

        String keyword =
                normalizeSearch(searchQuery);

        List<UserProfileResponse> filteredCustomers =
                new ArrayList<>();

        for (UserProfileResponse customer : allCustomers) {

            if (!AdminCustomerRemoteRepository
                    .isValidCustomer(customer)) {

                continue;
            }

            if (!matchesAccountStatus(customer)) {

                continue;
            }

            if (!matchesBookingFilter(customer)) {

                continue;
            }

            if (!matchesSearch(customer, keyword)) {

                continue;
            }

            filteredCustomers.add(customer);
        }

        customerAdapter.updateCustomers(
                filteredCustomers,
                bookingDataAvailable
                        ? allBookings
                        : null
        );

        text(R.id.txtAdminCustomerResultCount)
                .setText(
                        "Hiển thị "
                                + filteredCustomers.size()
                                + "/"
                                + allCustomers.size()
                                + " khách hàng"
                );

        updateActiveFilters();

        if (filteredCustomers.isEmpty()) {

            text(R.id.txtAdminCustomerEmptyTitle)
                    .setText(
                            hasFilters()
                                    ? "Không tìm thấy khách hàng"
                                    : "Chưa có khách hàng"
                    );

            text(R.id.txtAdminCustomerEmptyMessage)
                    .setText(
                            hasFilters()
                                    ? "Không có khách hàng phù hợp "
                                      + "với từ khóa hoặc bộ lọc."
                                    : "Danh sách khách hàng "
                                      + "sẽ hiển thị tại đây."
                    );

            setContentState(ContentState.EMPTY);

        } else {

            setContentState(ContentState.LIST);
        }

        updateControlAvailability();
    }

    private boolean matchesAccountStatus(
            @NonNull UserProfileResponse customer
    ) {
        return AdminCustomerRemoteRepository.STATUS_ALL
                .equals(selectedStatus)
                || selectedStatus.equals(
                customer.getStatus()
        );
    }

    private boolean matchesBookingFilter(
            @NonNull UserProfileResponse customer
    ) {
        if (FILTER_ALL.equals(selectedFilter)) {

            return true;
        }

        if (!bookingDataAvailable) {

            return false;
        }

        int count = getBookingCount(
                customer.getId()
        );

        if (FILTER_BOOKED.equals(selectedFilter)) {

            return count > 0;
        }

        if (FILTER_NOT_BOOKED.equals(selectedFilter)) {

            return count == 0;
        }

        return false;
    }

    private boolean matchesSearch(
            @NonNull UserProfileResponse customer,
            @NonNull String keyword
    ) {
        if (keyword.isEmpty()) {

            return true;
        }

        String searchable =
                safeText(customer.getFullName())
                        + " "
                        + safeText(customer.getId())
                        + " "
                        + safeText(customer.getEmail())
                        + " "
                        + safeText(customer.getPhoneNumber());

        String normalized =
                normalizeSearch(searchable);

        for (String token : keyword.split("\\s+")) {

            if (!normalized.contains(token)) {

                return false;
            }
        }

        return true;
    }

    private int getBookingCount(
            @Nullable String customerId
    ) {
        if (!bookingDataAvailable) {

            return AdminCustomerAdapter.UNKNOWN_BOOKING_COUNT;
        }

        String id =
                AdminCustomerAdapter.normalizeId(customerId);

        if (id == null) {

            return AdminCustomerAdapter.UNKNOWN_BOOKING_COUNT;
        }

        return bookingCounts.getOrDefault(id, 0);
    }

    private void resetFilters() {

        if (!canUseFilters()) {

            return;
        }

        selectedFilter = FILTER_ALL;

        selectedStatus =
                AdminCustomerRemoteRepository.STATUS_ALL;

        searchQuery = "";

        updatingControls = true;

        edtSearch.setText("");

        updateFilterLabels();

        updatingControls = false;

        hideKeyboard();

        edtSearch.clearFocus();

        applyFilters();
    }

    private void updateFilterLabels() {

        actBookingFilter.setText(
                getBookingFilterLabel(),
                false
        );

        actStatusFilter.setText(
                getAccountFilterLabel(),
                false
        );
    }

    @NonNull
    private String getBookingFilterLabel() {

        if (FILTER_BOOKED.equals(selectedFilter)) {

            return "Đã từng đặt lịch";
        }

        if (FILTER_NOT_BOOKED.equals(selectedFilter)) {

            return "Chưa đặt lịch";
        }

        return "Tất cả khách hàng";
    }

    @NonNull
    private String getAccountFilterLabel() {

        if (AdminCustomerRemoteRepository.STATUS_ALL
                .equals(selectedStatus)) {

            return "Tất cả tài khoản";
        }

        return AdminCustomerAdapter
                .getAccountStatusDisplayName(
                        selectedStatus
                );
    }

    private void updateActiveFilters() {

        List<String> labels = new ArrayList<>();

        if (!safeText(searchQuery).isEmpty()) {

            labels.add(
                    "Tìm kiếm: " + searchQuery.trim()
            );
        }

        if (!AdminCustomerRemoteRepository.STATUS_ALL
                .equals(selectedStatus)) {

            labels.add(
                    "Tài khoản: " + getAccountFilterLabel()
            );
        }

        if (!FILTER_ALL.equals(selectedFilter)) {

            labels.add(
                    "Lịch sử: " + getBookingFilterLabel()
            );
        }

        text(R.id.txtAdminCustomerActiveFilters)
                .setText(
                        android.text.TextUtils.join(
                                "\n",
                                labels
                        )
                );

        visible(
                R.id.cardAdminCustomerActiveFilters,
                !labels.isEmpty()
        );
    }

    private boolean hasFilters() {

        return !safeText(searchQuery).isEmpty()
                || !FILTER_ALL.equals(selectedFilter)
                || !AdminCustomerRemoteRepository.STATUS_ALL
                .equals(selectedStatus);
    }

    private boolean canUseFilters() {

        return dataReady
                && !loading
                && ensureAdminSession();
    }

    private void openCustomerDetail(
            @NonNull UserProfileResponse customer
    ) {
        if (!ensureAdminSession()
                || !dataReady
                || loading
                || !AdminCustomerRemoteRepository
                .isValidCustomer(customer)) {

            return;
        }

        String customerId =
                AdminCustomerAdapter.normalizeId(
                        customer.getId()
                );

        if (customerId == null) {

            return;
        }

        hideKeyboard();

        edtSearch.clearFocus();

        Intent intent = new Intent(
                this,
                AdminCustomerDetailActivity.class
        );

        intent.putExtra(
                AdminCustomerDetailActivity.EXTRA_CUSTOMER_ID,
                customerId
        );

        startActivity(intent);
    }

    private void showLoadError(
            @Nullable String message
    ) {
        loading = false;

        dataReady = false;

        bookingDataAvailable = false;

        allCustomers.clear();

        allBookings.clear();

        bookingCounts.clear();

        customerAdapter.clearCustomers();

        customerAdapter.setInteractionEnabled(false);

        clearStatistics();

        visible(
                R.id.cardAdminCustomerActiveFilters,
                false
        );

        visible(
                R.id.cardAdminCustomerReferenceWarning,
                false
        );

        text(R.id.txtAdminCustomerResultCount)
                .setText("Không thể tải dữ liệu");

        text(R.id.txtAdminCustomerErrorMessage)
                .setText(
                        AdminCustomerAdapter.displayText(
                                message,
                                "Không thể tải danh sách khách hàng. "
                                        + "Vui lòng thử lại."
                        )
                );

        setContentState(ContentState.ERROR);

        updateControlAvailability();
    }

    private void updateControlAvailability() {

        boolean filtersEnabled =
                dataReady && !loading;

        boolean bookingFilterEnabled =
                filtersEnabled && bookingDataAvailable;

        edtSearch.setEnabled(filtersEnabled);

        actStatusFilter.setEnabled(filtersEnabled);

        actBookingFilter.setEnabled(
                bookingFilterEnabled
        );

        enabled(
                R.id.tilAdminCustomerSearch,
                filtersEnabled
        );

        enabled(
                R.id.tilAdminCustomerStatusFilter,
                filtersEnabled
        );

        enabled(
                R.id.tilAdminCustomerBookingFilter,
                bookingFilterEnabled
        );

        enabled(
                R.id.btnAdminCustomerResetFilters,
                filtersEnabled && hasFilters()
        );

        enabled(
                R.id.btnAdminCustomerRefresh,
                !loading
        );

        enabled(
                R.id.btnAdminCustomerRetry,
                !loading
        );

        customerAdapter.setInteractionEnabled(
                filtersEnabled
        );
    }

    private void setContentState(
            @NonNull ContentState state
    ) {
        visible(
                R.id.recyclerAdminCustomers,
                state == ContentState.LIST
        );

        visible(
                R.id.layoutAdminCustomerLoading,
                state == ContentState.LOADING
        );

        visible(
                R.id.layoutAdminCustomerEmpty,
                state == ContentState.EMPTY
        );

        visible(
                R.id.layoutAdminCustomerError,
                state == ContentState.ERROR
        );

        visible(
                R.id.progressAdminCustomerHeader,
                state == ContentState.LOADING
        );
    }

    private boolean canHandleResult(
            int version
    ) {
        return version == loadVersion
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
                && AdminCustomerRemoteRepository.isValidUuid(
                screenSession.getUserId()
        )
                && sessionManager.isAdmin()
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

        ++loadVersion;

        allCustomers.clear();

        allBookings.clear();

        bookingCounts.clear();

        if (customerAdapter != null) {

            customerAdapter.setInteractionEnabled(false);

            customerAdapter.clearCustomers();
        }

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

        searchQuery = safeText(
                state.getString(STATE_SEARCH)
        );

        if (searchQuery.length()
                > AdminCustomerRemoteRepository.MAX_SEARCH_LENGTH) {

            searchQuery = searchQuery.substring(
                    0,
                    AdminCustomerRemoteRepository.MAX_SEARCH_LENGTH
            );
        }

        selectedFilter = safeText(
                state.getString(STATE_FILTER)
        );

        selectedStatus = safeText(
                state.getString(STATE_STATUS)
        );

        if (!FILTER_BOOKED.equals(selectedFilter)
                && !FILTER_NOT_BOOKED.equals(selectedFilter)) {

            selectedFilter = FILTER_ALL;
        }

        if (!AdminCustomerRemoteRepository
                .isValidStatus(selectedStatus)) {

            selectedStatus =
                    AdminCustomerRemoteRepository.STATUS_ALL;
        }
    }

    private void hideKeyboard() {

        View focused = getCurrentFocus();

        if (focused == null) {

            return;
        }

        InputMethodManager manager =
                getSystemService(InputMethodManager.class);

        if (manager != null) {

            manager.hideSoftInputFromWindow(
                    focused.getWindowToken(),
                    0
            );
        }
    }

    @NonNull
    private static String normalizeSearch(
            @Nullable String value
    ) {
        return Normalizer.normalize(
                        safeText(value)
                                .toLowerCase(Locale.ROOT),
                        Normalizer.Form.NFD
                )
                .replaceAll("\\p{M}+", "")
                .replace('đ', 'd')
                .replaceAll("\\s+", " ")
                .trim();
    }

    @NonNull
    private static String safeText(
            @Nullable String value
    ) {
        return value == null
                ? ""
                : value.trim();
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
        findViewById(resourceId).setVisibility(
                visible
                        ? View.VISIBLE
                        : View.GONE
        );
    }

    private void enabled(
            int resourceId,
            boolean enabled
    ) {
        findViewById(resourceId).setEnabled(enabled);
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
                STATE_SEARCH,
                searchQuery
        );

        outState.putString(
                STATE_FILTER,
                selectedFilter
        );

        outState.putString(
                STATE_STATUS,
                selectedStatus
        );
    }

    @Override
    protected void onDestroy() {

        ++loadVersion;

        initialized = false;

        allCustomers.clear();

        allBookings.clear();

        bookingCounts.clear();

        if (recyclerCustomers != null) {

            recyclerCustomers.setAdapter(null);
        }

        super.onDestroy();
    }
}