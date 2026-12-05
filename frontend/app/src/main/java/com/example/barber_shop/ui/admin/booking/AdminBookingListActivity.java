
package com.example.barber_shop.ui.admin.booking;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.MenuItem;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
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
import com.example.barber_shop.data.remote.api.UserApi;
import com.example.barber_shop.data.remote.client.RetrofitClient;
import com.example.barber_shop.data.remote.dto.response.AdminCustomerPageResponse;
import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.BarberResponse;
import com.example.barber_shop.data.remote.dto.response.BookingResponse;
import com.example.barber_shop.data.remote.dto.response.BranchResponse;
import com.example.barber_shop.data.remote.dto.response.ServiceResponse;
import com.example.barber_shop.data.remote.dto.response.UserProfileResponse;
import com.example.barber_shop.data.repository.AdminBarberRemoteRepository;
import com.example.barber_shop.data.repository.AdminBookingRemoteRepository;
import com.example.barber_shop.data.repository.AdminBranchRemoteRepository;
import com.example.barber_shop.data.repository.AdminServiceRemoteRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;

import java.text.Normalizer;
import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class AdminBookingListActivity extends AppCompatActivity {

    private static final int MENU_RESCHEDULE_MONITORING = 1701;

    private static final int CUSTOMER_PAGE_LIMIT = 100;

    private static final String STATE_BRANCH_ID =
            "state_admin_booking_branch_id";

    private static final String STATE_BARBER_ID =
            "state_admin_booking_barber_id";

    private static final String STATE_CUSTOMER_ID =
            "state_admin_booking_customer_id";

    private static final String STATE_SERVICE_ID =
            "state_admin_booking_service_id";

    private static final String STATE_STATUS =
            "state_admin_booking_status";

    private static final String STATE_DATE =
            "state_admin_booking_date";

    private static final String STATE_DATE_FROM =
            "state_admin_booking_date_from";

    private static final String STATE_DATE_TO =
            "state_admin_booking_date_to";

    private static final String STATE_SEARCH =
            "state_admin_booking_search";

    private static final String STATE_SESSION =
            "state_admin_booking_session";

    private static final TimeZone VIETNAM_TIME_ZONE =
            TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private final List<BookingResponse> allBookings =
            new ArrayList<>();

    private final Map<String, BranchResponse> branches =
            new LinkedHashMap<>();

    private final Map<String, BarberResponse> barbers =
            new LinkedHashMap<>();

    private final Map<String, ServiceResponse> services =
            new LinkedHashMap<>();

    private final Map<String, UserProfileResponse> customers =
            new LinkedHashMap<>();

    private final Map<String, String> referenceErrors =
            new LinkedHashMap<>();

    private SessionManager sessionManager;

    private SessionManager.SessionSnapshot screenSession;

    private AdminBookingAdapter bookingAdapter;

    private MaterialToolbar toolbar;

    private TextInputEditText searchInput;

    private MaterialAutoCompleteTextView branchDropdown;
    private MaterialAutoCompleteTextView statusDropdown;
    private MaterialAutoCompleteTextView barberDropdown;
    private MaterialAutoCompleteTextView customerDropdown;
    private MaterialAutoCompleteTextView serviceDropdown;

    private RecyclerView recyclerBookings;

    private MaterialButton btnRefresh;
    private MaterialButton btnRetry;
    private MaterialButton btnResetFilters;
    private MaterialButton btnAdvancedFilters;
    private MaterialButton btnApplyFilters;
    private MaterialButton btnCloseFilters;
    private MaterialButton btnSelectDate;
    private MaterialButton btnClearDate;

    private String selectedBranchId = "";
    private String selectedBarberId = "";
    private String selectedCustomerId = "";
    private String selectedServiceId = "";
    private String selectedStatus = "";
    private String selectedDateFrom = "";
    private String selectedDateTo = "";
    private String searchQuery = "";

    private String draftBarberId = "";
    private String draftCustomerId = "";
    private String draftServiceId = "";
    private String draftDateFrom = "";
    private String draftDateTo = "";

    private int requestVersion;
    private int remainingReferences;

    private int expectedCustomerTotal = -1;
    private int expectedCustomerPages = -1;

    private boolean loading;
    private boolean loadingReferences;
    private boolean referencesReady;
    private boolean dataReady;
    private boolean advancedFiltersOpen;
    private boolean viewsInitialized;
    private boolean hasResumedOnce;
    private boolean redirectingToLogin;
    private boolean updatingControls;

    private ContentState contentState =
            ContentState.LOADING;

    @Nullable
    private Call<ApiResponse<AdminCustomerPageResponse>>
            customerPageCall;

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
                String id,
                String label
        ) {
            this.id = id;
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

        sessionManager =
                new SessionManager(this);

        screenSession =
                sessionManager.getSessionSnapshot();

        if (!ensureAdminSession()) {
            return;
        }

        restoreState(savedInstanceState);

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_admin_booking_list
        );

        initViews();

        setupWindowInsets();

        setupRecyclerView();

        setupListeners();

        setupBackHandler();

        searchInput.setText(searchQuery);

        rebuildFilterOptions();

        viewsInitialized = true;

        loadAllData();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (!viewsInitialized
                || redirectingToLogin
                || !ensureAdminSession()) {

            return;
        }

        if (hasResumedOnce
                && !loading
                && !advancedFiltersOpen) {

            loadAllData();
        }

        hasResumedOnce = true;
    }

    private void initViews() {

        toolbar = findViewById(
                R.id.toolbarAdminBookingList
        );

        searchInput = findViewById(
                R.id.edtAdminBookingSearch
        );

        branchDropdown = findViewById(
                R.id.actAdminBookingBranch
        );

        statusDropdown = findViewById(
                R.id.actAdminBookingStatus
        );

        barberDropdown = findViewById(
                R.id.actAdminBookingBarber
        );

        customerDropdown = findViewById(
                R.id.actAdminBookingCustomer
        );

        serviceDropdown = findViewById(
                R.id.actAdminBookingService
        );

        recyclerBookings = findViewById(
                R.id.recyclerAdminBookingList
        );

        btnRefresh = findViewById(
                R.id.btnAdminBookingRefresh
        );

        btnRetry = findViewById(
                R.id.btnAdminBookingRetry
        );

        btnResetFilters = findViewById(
                R.id.btnAdminBookingResetFilters
        );

        btnAdvancedFilters = findViewById(
                R.id.btnAdminBookingAdvancedFilters
        );

        btnApplyFilters = findViewById(
                R.id.btnAdminBookingApplyFilters
        );

        btnCloseFilters = findViewById(
                R.id.btnAdminBookingCloseFilters
        );

        btnSelectDate = findViewById(
                R.id.btnAdminBookingSelectDate
        );

        btnClearDate = findViewById(
                R.id.btnAdminBookingClearDate
        );

        searchInput.setSaveEnabled(false);
        branchDropdown.setSaveEnabled(false);
        statusDropdown.setSaveEnabled(false);
        barberDropdown.setSaveEnabled(false);
        customerDropdown.setSaveEnabled(false);
        serviceDropdown.setSaveEnabled(false);
    }

    private void setupWindowInsets() {

        View root =
                findViewById(R.id.adminBookingListRoot);

        int left = root.getPaddingLeft();
        int top = root.getPaddingTop();
        int right = root.getPaddingRight();
        int bottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (view, windowInsets) -> {

                    Insets insets =
                            windowInsets.getInsets(
                                    WindowInsetsCompat.Type.systemBars()
                                            | WindowInsetsCompat.Type.ime()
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

    private void setupRecyclerView() {

        bookingAdapter =
                new AdminBookingAdapter(
                        this::openBookingDetail
                );

        recyclerBookings.setLayoutManager(
                new LinearLayoutManager(this)
        );

        recyclerBookings.setHasFixedSize(false);

        recyclerBookings.setAdapter(
                bookingAdapter
        );
    }

    private void setupListeners() {

        toolbar.setNavigationOnClickListener(
                view -> handleBack()
        );

        toolbar.getMenu()
                .add(
                        0,
                        MENU_RESCHEDULE_MONITORING,
                        0,
                        "Theo dõi đề xuất đổi lịch"
                )
                .setShowAsAction(
                        MenuItem.SHOW_AS_ACTION_NEVER
                );

        toolbar.setOnMenuItemClickListener(
                item -> {

                    if (item.getItemId()
                            == MENU_RESCHEDULE_MONITORING) {

                        openRescheduleMonitoring();

                        return true;
                    }

                    return false;
                }
        );

        searchInput.addTextChangedListener(
                new TextWatcher() {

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
                        if (updatingControls) {

                            return;
                        }

                        searchQuery =
                                text == null
                                        ? ""
                                        : text.toString();

                        if (dataReady && !loading) {

                            renderBookings();
                        }
                    }

                    @Override
                    public void afterTextChanged(
                            Editable text
                    ) {
                    }
                }
        );

        branchDropdown.setOnItemClickListener(
                (parent, view, position, id) -> {

                    if (!canUseFilters()) {

                        rebuildFilterOptions();

                        return;
                    }

                    Object item =
                            parent.getItemAtPosition(position);

                    if (!(item instanceof FilterOption)) {

                        return;
                    }

                    String nextId =
                            ((FilterOption) item).id;

                    if (selectedBranchId.equals(nextId)) {

                        return;
                    }

                    selectedBranchId = nextId;

                    selectedBarberId = "";

                    rebuildFilterOptions();

                    loadScopedBookings();
                }
        );

        statusDropdown.setOnItemClickListener(
                (parent, view, position, id) -> {

                    if (!dataReady
                            || loading
                            || advancedFiltersOpen
                            || !ensureAdminSession()) {

                        rebuildFilterOptions();

                        return;
                    }

                    Object item =
                            parent.getItemAtPosition(position);

                    if (!(item instanceof FilterOption)) {

                        return;
                    }

                    selectedStatus =
                            ((FilterOption) item).id;

                    renderBookings();
                }
        );

        barberDropdown.setOnItemClickListener(
                (parent, view, position, id) -> {

                    if (!advancedFiltersOpen) {

                        return;
                    }

                    Object item =
                            parent.getItemAtPosition(position);

                    if (item instanceof FilterOption) {

                        draftBarberId =
                                ((FilterOption) item).id;

                        hideFilterError();
                    }
                }
        );

        customerDropdown.setOnItemClickListener(
                (parent, view, position, id) -> {

                    if (!advancedFiltersOpen) {

                        return;
                    }

                    Object item =
                            parent.getItemAtPosition(position);

                    if (item instanceof FilterOption) {

                        draftCustomerId =
                                ((FilterOption) item).id;

                        hideFilterError();
                    }
                }
        );

        serviceDropdown.setOnItemClickListener(
                (parent, view, position, id) -> {

                    if (!advancedFiltersOpen) {

                        return;
                    }

                    Object item =
                            parent.getItemAtPosition(position);

                    if (item instanceof FilterOption) {

                        draftServiceId =
                                ((FilterOption) item).id;

                        hideFilterError();
                    }
                }
        );

        btnRefresh.setOnClickListener(
                view -> loadAllData()
        );

        btnRetry.setOnClickListener(
                view -> loadAllData()
        );

        btnResetFilters.setOnClickListener(
                view -> resetFilters()
        );

        btnAdvancedFilters.setOnClickListener(
                view -> openAdvancedFilters()
        );

        btnCloseFilters.setOnClickListener(
                view -> closeAdvancedFilters()
        );

        btnApplyFilters.setOnClickListener(
                view -> applyAdvancedFilters()
        );

        btnSelectDate.setOnClickListener(
                view -> openDateRangePicker()
        );

        btnClearDate.setOnClickListener(
                view -> {

                    draftDateFrom = "";
                    draftDateTo = "";

                    updateDateControls();

                    hideFilterError();
                }
        );

        text(R.id.txtAdminBookingDateFrom)
                .setOnClickListener(
                        view -> pickDate(true, false)
                );

        text(R.id.txtAdminBookingDateTo)
                .setOnClickListener(
                        view -> pickDate(false, false)
                );

        searchInput.setOnEditorActionListener(
                (view, actionId, event) -> {

                    if (actionId
                            == android.view.inputmethod
                            .EditorInfo.IME_ACTION_SEARCH) {

                        hideKeyboard();

                        searchInput.clearFocus();

                        return true;
                    }

                    return false;
                }
        );
    }

    private void setupBackHandler() {

        getOnBackPressedDispatcher()
                .addCallback(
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

        if (advancedFiltersOpen) {

            closeAdvancedFilters();

            return;
        }

        finish();
    }

    private void loadAllData() {

        if (loading
                || advancedFiltersOpen
                || !ensureAdminSession()) {

            return;
        }

        int version =
                ++requestVersion;

        loading = true;

        loadingReferences = true;

        referencesReady = false;

        dataReady = false;

        remainingReferences = 4;

        expectedCustomerTotal = -1;

        expectedCustomerPages = -1;

        branches.clear();
        barbers.clear();
        services.clear();
        customers.clear();

        referenceErrors.clear();

        allBookings.clear();

        bookingAdapter.clearBookings();

        bookingAdapter.clearReferenceData();

        clearSummary();

        showLoading(
                "Đang tải thông tin chi nhánh, "
                        + "Barber, dịch vụ và khách hàng..."
        );

        loadBranches(version);

        loadBarbers(version);

        loadServices(version);

        loadCustomerPage(
                version,
                1
        );
    }

    private void loadBranches(
            int version
    ) {
        AdminBranchRemoteRepository.getBranches(
                this,
                null,
                AdminBranchRemoteRepository.STATUS_ALL,
                new AdminBranchRemoteRepository
                        .ResultCallback<List<BranchResponse>>() {

                    @Override
                    public void onSuccess(
                            @NonNull List<BranchResponse> data
                    ) {
                        if (!canHandleResult(version)) {

                            return;
                        }

                        for (BranchResponse branch : data) {

                            if (branch != null
                                    && !key(branch.getId()).isEmpty()) {

                                branches.put(
                                        key(branch.getId()),
                                        branch
                                );
                            }
                        }

                        finishReference(
                                version,
                                "Chi nhánh",
                                null
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        finishReference(
                                version,
                                "Chi nhánh",
                                message
                        );
                    }
                }
        );
    }

    private void loadBarbers(
            int version
    ) {
        AdminBarberRemoteRepository.getBarbers(
                this,
                null,
                null,
                null,
                AdminBarberRemoteRepository.STATUS_ALL,
                new AdminBarberRemoteRepository
                        .ResultCallback<List<BarberResponse>>() {

                    @Override
                    public void onSuccess(
                            @NonNull List<BarberResponse> data
                    ) {
                        if (!canHandleResult(version)) {

                            return;
                        }

                        for (BarberResponse barber : data) {

                            if (barber != null
                                    && !key(barber.getId()).isEmpty()) {

                                barbers.put(
                                        key(barber.getId()),
                                        barber
                                );
                            }
                        }

                        finishReference(
                                version,
                                "Barber",
                                null
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        finishReference(
                                version,
                                "Barber",
                                message
                        );
                    }
                }
        );
    }

    private void loadServices(
            int version
    ) {
        AdminServiceRemoteRepository.getAllServices(
                this,
                new AdminServiceRemoteRepository
                        .ResultCallback<List<ServiceResponse>>() {

                    @Override
                    public void onSuccess(
                            @NonNull List<ServiceResponse> data
                    ) {
                        if (!canHandleResult(version)) {

                            return;
                        }

                        for (ServiceResponse service : data) {

                            if (service != null
                                    && !key(service.getId()).isEmpty()) {

                                services.put(
                                        key(service.getId()),
                                        service
                                );
                            }
                        }

                        finishReference(
                                version,
                                "Dịch vụ",
                                null
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        finishReference(
                                version,
                                "Dịch vụ",
                                message
                        );
                    }
                }
        );
    }

    private void loadCustomerPage(
            int version,
            int page
    ) {
        if (!canHandleResult(version)) {

            return;
        }

        try {

            UserApi api =
                    RetrofitClient
                            .getAuthenticatedInstance(
                                    getApplicationContext()
                            )
                            .create(UserApi.class);

            customerPageCall =
                    api.getAdminCustomers(
                            null,
                            null,
                            page,
                            CUSTOMER_PAGE_LIMIT
                    );

            customerPageCall.enqueue(
                    new Callback<
                            ApiResponse<AdminCustomerPageResponse>>() {

                        @Override
                        public void onResponse(
                                @NonNull Call<
                                        ApiResponse<AdminCustomerPageResponse>>
                                        call,
                                @NonNull Response<
                                        ApiResponse<AdminCustomerPageResponse>>
                                        response
                        ) {
                            if (!canHandleResult(version)) {

                                closeErrorBody(response);

                                return;
                            }

                            customerPageCall = null;

                            if (!response.isSuccessful()) {

                                int code =
                                        response.code();

                                closeErrorBody(response);

                                finishReference(
                                        version,
                                        "Khách hàng",
                                        "Không thể tải khách hàng "
                                                + "(HTTP " + code + ")."
                                );

                                return;
                            }

                            ApiResponse<AdminCustomerPageResponse> body =
                                    response.body();

                            if (body == null
                                    || !body.isSuccess()
                                    || body.getData() == null) {

                                finishReference(
                                        version,
                                        "Khách hàng",
                                        "Backend không trả về "
                                                + "danh sách khách hàng hợp lệ."
                                );

                                return;
                            }

                            handleCustomerPage(
                                    version,
                                    page,
                                    body.getData()
                            );
                        }

                        @Override
                        public void onFailure(
                                @NonNull Call<
                                        ApiResponse<AdminCustomerPageResponse>>
                                        call,
                                @NonNull Throwable throwable
                        ) {
                            if (!canHandleResult(version)) {

                                return;
                            }

                            customerPageCall = null;

                            finishReference(
                                    version,
                                    "Khách hàng",
                                    "Không thể tải đầy đủ "
                                            + "danh sách khách hàng."
                            );
                        }
                    }
            );

        } catch (RuntimeException exception) {

            customerPageCall = null;

            finishReference(
                    version,
                    "Khách hàng",
                    "Không thể khởi tạo yêu cầu khách hàng."
            );
        }
    }

    private void handleCustomerPage(
            int version,
            int page,
            AdminCustomerPageResponse data
    ) {
        if (!canHandleResult(version)) {

            return;
        }

        if (!data.isValid()
                || data.getPage() != page
                || data.getLimit() != CUSTOMER_PAGE_LIMIT) {

            finishReference(
                    version,
                    "Khách hàng",
                    "Thông tin phân trang khách hàng không hợp lệ."
            );

            return;
        }

        int calculatedPages =
                (int) (
                        (data.getTotal()
                                + (long) CUSTOMER_PAGE_LIMIT
                                - 1L)
                                / CUSTOMER_PAGE_LIMIT
                );

        if (data.getTotalPages() != calculatedPages) {

            finishReference(
                    version,
                    "Khách hàng",
                    "Số trang khách hàng không hợp lệ."
            );

            return;
        }

        if (page == 1) {

            expectedCustomerTotal =
                    data.getTotal();

            expectedCustomerPages =
                    data.getTotalPages();

        } else if (
                expectedCustomerTotal != data.getTotal()
                        || expectedCustomerPages != data.getTotalPages()
        ) {

            finishReference(
                    version,
                    "Khách hàng",
                    "Danh sách khách hàng đã thay đổi "
                            + "trong quá trình tải. "
                            + "Vui lòng làm mới dữ liệu."
            );

            return;
        }

        for (UserProfileResponse customer
                : data.getCustomers()) {

            if (customer == null
                    || key(customer.getId()).isEmpty()
                    || !SessionManager.ROLE_CUSTOMER.equals(
                    customer.getRole()
            )) {

                finishReference(
                        version,
                        "Khách hàng",
                        "Thông tin tài khoản khách hàng không hợp lệ."
                );

                return;
            }

            String customerId =
                    key(customer.getId());

            if (customers.containsKey(customerId)) {

                finishReference(
                        version,
                        "Khách hàng",
                        "Danh sách khách hàng có bản ghi trùng."
                );

                return;
            }

            customers.put(
                    customerId,
                    customer
            );
        }

        if (page < expectedCustomerPages) {

            if (data.getCustomers().size()
                    != CUSTOMER_PAGE_LIMIT) {

                finishReference(
                        version,
                        "Khách hàng",
                        "Trang khách hàng trả về chưa đầy đủ."
                );

                return;
            }

            text(R.id.txtAdminBookingLoadingMessage)
                    .setText(
                            "Đang tải khách hàng: trang "
                                    + page
                                    + "/"
                                    + expectedCustomerPages
                    );

            loadCustomerPage(
                    version,
                    page + 1
            );

            return;
        }

        if (customers.size()
                != expectedCustomerTotal) {

            finishReference(
                    version,
                    "Khách hàng",
                    "Chưa tải đủ số lượng khách hàng."
            );

            return;
        }

        finishReference(
                version,
                "Khách hàng",
                null
        );
    }

    private void finishReference(
            int version,
            String source,
            @Nullable String error
    ) {
        if (!canHandleResult(version)
                || !loadingReferences
                || remainingReferences <= 0) {

            return;
        }

        if (error != null) {

            referenceErrors.put(
                    source,
                    error
            );
        }

        remainingReferences--;

        if (remainingReferences > 0) {

            return;
        }

        loadingReferences = false;

        referencesReady = true;

        bookingAdapter.updateReferenceData(
                new ArrayList<>(customers.values()),
                new ArrayList<>(branches.values()),
                new ArrayList<>(barbers.values()),
                new ArrayList<>(services.values())
        );

        rebuildFilterOptions();

        loadBookingsInternal(version);
    }

    private void loadScopedBookings() {

        if (loading
                || !referencesReady
                || !ensureAdminSession()) {

            return;
        }

        int version =
                ++requestVersion;

        loadBookingsInternal(version);
    }

    private void loadBookingsInternal(
            int version
    ) {
        if (!canHandleResult(version)) {

            return;
        }

        loading = true;

        dataReady = false;

        allBookings.clear();

        bookingAdapter.clearBookings();

        clearSummary();

        showLoading(
                "Đang tải danh sách lịch hẹn..."
        );

        String startFrom =
                createApiDate(
                        selectedDateFrom,
                        false
                );

        String startTo =
                createApiDate(
                        selectedDateTo,
                        true
                );

        if ((!selectedDateFrom.isEmpty()
                && startFrom == null)
                || (!selectedDateTo.isEmpty()
                && startTo == null)
                || !isValidDateRange(
                selectedDateFrom,
                selectedDateTo
        )) {

            showLoadError(
                    "Khoảng ngày lọc lịch hẹn không hợp lệ."
            );

            return;
        }

        AdminBookingRemoteRepository.getBookings(
                this,
                nullIfEmpty(selectedCustomerId),
                nullIfEmpty(selectedBarberId),
                nullIfEmpty(selectedBranchId),
                nullIfEmpty(selectedServiceId),
                null,
                startFrom,
                startTo,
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

                        sortBookings(allBookings);

                        loading = false;

                        dataReady = true;

                        rebuildFilterOptions();

                        renderBookings();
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

    private void sortBookings(
            List<BookingResponse> data
    ) {
        long now =
                System.currentTimeMillis();

        data.sort(
                (first, second) -> {

                    long firstStart =
                            getStartTimestamp(first);

                    long secondStart =
                            getStartTimestamp(second);

                    boolean firstFuture =
                            firstStart >= now;

                    boolean secondFuture =
                            secondStart >= now;

                    if (firstFuture != secondFuture) {

                        return firstFuture
                                ? -1
                                : 1;
                    }

                    int result =
                            firstFuture
                                    ? Long.compare(
                                    firstStart,
                                    secondStart
                            )
                                    : Long.compare(
                                    secondStart,
                                    firstStart
                            );

                    if (result != 0) {

                        return result;
                    }

                    return key(first.getId())
                            .compareTo(
                                    key(second.getId())
                            );
                }
        );
    }

    private long getStartTimestamp(
            BookingResponse booking
    ) {
        Long timestamp =
                AdminBookingRemoteRepository
                        .parseTimestamp(
                                booking.getStartAt()
                        );

        return timestamp == null
                ? Long.MIN_VALUE
                : timestamp;
    }

    private void rebuildFilterOptions() {

        updatingControls = true;

        try {

            bindDropdown(
                    branchDropdown,
                    buildBranchOptions(),
                    selectedBranchId
            );

            bindDropdown(
                    statusDropdown,
                    buildStatusOptions(),
                    selectedStatus
            );

            bindDropdown(
                    barberDropdown,
                    buildBarberOptions(),
                    advancedFiltersOpen
                            ? draftBarberId
                            : selectedBarberId
            );

            bindDropdown(
                    customerDropdown,
                    buildCustomerOptions(),
                    advancedFiltersOpen
                            ? draftCustomerId
                            : selectedCustomerId
            );

            bindDropdown(
                    serviceDropdown,
                    buildServiceOptions(),
                    advancedFiltersOpen
                            ? draftServiceId
                            : selectedServiceId
            );

        } finally {

            updatingControls = false;
        }
    }

    private List<FilterOption> buildBranchOptions() {

        Map<String, String> options =
                new LinkedHashMap<>();

        for (BranchResponse branch
                : branches.values()) {

            String label =
                    display(
                            branch.getName(),
                            branch.getId()
                    );

            if (!branch.isActive()) {

                label += " · Ngừng hoạt động";
            }

            addOption(
                    options,
                    branch.getId(),
                    label
            );
        }

        for (BookingResponse booking : allBookings) {

            addMissingOption(
                    options,
                    booking.getBranchId(),
                    bookingAdapter.resolveBranchName(
                            booking.getBranchId()
                    )
            );
        }

        addMissingOption(
                options,
                selectedBranchId,
                bookingAdapter.resolveBranchName(
                        selectedBranchId
                )
        );

        return createOptions(
                options,
                "Tất cả chi nhánh"
        );
    }

    private List<FilterOption> buildBarberOptions() {

        Map<String, String> options =
                new LinkedHashMap<>();

        for (BarberResponse barber
                : barbers.values()) {

            String label =
                    display(
                            barber.getName(),
                            barber.getId()
                    );

            String branchName =
                    bookingAdapter.resolveBranchName(
                            barber.getBranchId()
                    );

            label += " · " + branchName;

            if (!barber.isActive()) {

                label += " · Ngừng hoạt động";
            }

            addOption(
                    options,
                    barber.getId(),
                    label
            );
        }

        for (BookingResponse booking : allBookings) {

            addMissingOption(
                    options,
                    booking.getBarberId(),
                    bookingAdapter.resolveBarberName(
                            booking.getBarberId()
                    )
            );
        }

        String currentId =
                advancedFiltersOpen
                        ? draftBarberId
                        : selectedBarberId;

        addMissingOption(
                options,
                currentId,
                bookingAdapter.resolveBarberName(currentId)
        );

        return createOptions(
                options,
                "Tất cả Barber"
        );
    }

    private List<FilterOption> buildCustomerOptions() {

        Map<String, String> options =
                new LinkedHashMap<>();

        for (UserProfileResponse customer
                : customers.values()) {

            String label =
                    display(
                            customer.getFullName(),
                            customer.getId()
                    );

            String phone =
                    safeText(
                            customer.getPhoneNumber()
                    );

            if (!phone.isEmpty()) {

                label += " · " + phone;
            }

            if (!customer.isActive()) {

                label += " · Ngừng hoạt động";
            }

            addOption(
                    options,
                    customer.getId(),
                    label
            );
        }

        for (BookingResponse booking : allBookings) {

            addMissingOption(
                    options,
                    booking.getCustomerId(),
                    bookingAdapter.resolveCustomerName(
                            booking.getCustomerId()
                    )
            );
        }

        String currentId =
                advancedFiltersOpen
                        ? draftCustomerId
                        : selectedCustomerId;

        addMissingOption(
                options,
                currentId,
                bookingAdapter.resolveCustomerName(currentId)
        );

        return createOptions(
                options,
                "Tất cả khách hàng"
        );
    }

    private List<FilterOption> buildServiceOptions() {

        Map<String, String> options =
                new LinkedHashMap<>();

        for (ServiceResponse service
                : services.values()) {

            String label =
                    display(
                            service.getName(),
                            service.getId()
                    );

            if (!service.isActive()) {

                label += " · Ngừng hoạt động";
            }

            addOption(
                    options,
                    service.getId(),
                    label
            );
        }

        for (BookingResponse booking : allBookings) {

            addMissingOption(
                    options,
                    booking.getServiceId(),
                    bookingAdapter.resolveServiceName(
                            booking.getServiceId()
                    )
            );
        }

        String currentId =
                advancedFiltersOpen
                        ? draftServiceId
                        : selectedServiceId;

        addMissingOption(
                options,
                currentId,
                bookingAdapter.resolveServiceName(currentId)
        );

        return createOptions(
                options,
                "Tất cả dịch vụ"
        );
    }

    private List<FilterOption> buildStatusOptions() {

        List<FilterOption> options =
                new ArrayList<>();

        options.add(
                new FilterOption(
                        "",
                        "Tất cả trạng thái"
                )
        );

        String[] statuses = {
                BookingResponse.STATUS_PENDING,
                BookingResponse.STATUS_CONFIRMED,
                BookingResponse.STATUS_IN_PROGRESS,
                BookingResponse.STATUS_COMPLETED,
                BookingResponse.STATUS_CANCELLED
        };

        for (String status : statuses) {

            options.add(
                    new FilterOption(
                            status,
                            AdminBookingAdapter
                                    .getStatusDisplayName(
                                            status
                                    )
                    )
            );
        }

        return options;
    }

    private void addOption(
            Map<String, String> options,
            @Nullable String id,
            @Nullable String label
    ) {
        String normalizedId =
                key(id);

        if (normalizedId.isEmpty()) {

            return;
        }

        options.put(
                normalizedId,
                display(label, normalizedId)
        );
    }

    private void addMissingOption(
            Map<String, String> options,
            @Nullable String id,
            @Nullable String label
    ) {
        String normalizedId =
                key(id);

        if (!normalizedId.isEmpty()
                && !options.containsKey(normalizedId)) {

            addOption(
                    options,
                    normalizedId,
                    label
            );
        }
    }

    private List<FilterOption> createOptions(
            Map<String, String> values,
            String allLabel
    ) {
        List<FilterOption> options =
                new ArrayList<>();

        List<Map.Entry<String, String>> entries =
                new ArrayList<>(values.entrySet());

        entries.sort(
                (first, second) -> {

                    int result =
                            first.getValue()
                                    .compareToIgnoreCase(
                                            second.getValue()
                                    );

                    if (result != 0) {

                        return result;
                    }

                    return first.getKey()
                            .compareTo(
                                    second.getKey()
                            );
                }
        );

        options.add(
                new FilterOption(
                        "",
                        allLabel
                )
        );

        for (Map.Entry<String, String> entry
                : entries) {

            options.add(
                    new FilterOption(
                            entry.getKey(),
                            entry.getValue()
                                    + " ("
                                    + shortId(entry.getKey())
                                    + ")"
                    )
            );
        }

        return options;
    }

    private void bindDropdown(
            MaterialAutoCompleteTextView dropdown,
            List<FilterOption> options,
            String selectedId
    ) {
        ArrayAdapter<FilterOption> adapter =
                new ArrayAdapter<>(
                        this,
                        android.R.layout
                                .simple_dropdown_item_1line,
                        options
                );

        dropdown.setAdapter(adapter);

        String selectedLabel =
                options.isEmpty()
                        ? ""
                        : options.get(0).label;

        for (FilterOption option : options) {

            if (option.id.equals(selectedId)) {

                selectedLabel =
                        option.label;

                break;
            }
        }

        dropdown.setText(
                selectedLabel,
                false
        );
    }

    private void renderBookings() {

        if (!dataReady
                || loading
                || !ensureAdminSession()) {

            return;
        }

        updateSummary();

        List<BookingResponse> filtered =
                new ArrayList<>();

        String keyword =
                normalizeSearch(searchQuery);

        for (BookingResponse booking : allBookings) {

            if (!selectedStatus.isEmpty()
                    && !selectedStatus.equals(
                    booking.getStatus()
            )) {

                continue;
            }

            if (!matchesSearch(
                    booking,
                    keyword
            )) {

                continue;
            }

            filtered.add(booking);
        }

        bookingAdapter.updateBookings(
                filtered
        );

        text(R.id.txtAdminBookingResultCount)
                .setText(
                        filtered.size()
                                + "/"
                                + allBookings.size()
                                + " lịch hẹn"
                );

        if (filtered.isEmpty()) {

            if (allBookings.isEmpty()) {

                text(R.id.txtAdminBookingEmptyTitle)
                        .setText(
                                "Chưa có lịch hẹn"
                        );

                text(R.id.txtAdminBookingEmptyMessage)
                        .setText(
                                hasScopeFilters()
                                        ? "Không có lịch hẹn "
                                          + "thuộc phạm vi bộ lọc."
                                        : "Chưa có lịch hẹn nào "
                                          + "trong hệ thống."
                        );

            } else {

                text(R.id.txtAdminBookingEmptyTitle)
                        .setText(
                                "Không tìm thấy lịch hẹn"
                        );

                text(R.id.txtAdminBookingEmptyMessage)
                        .setText(
                                "Thử thay đổi trạng thái "
                                        + "hoặc từ khóa tìm kiếm."
                        );
            }

            contentState =
                    ContentState.EMPTY;

        } else {

            contentState =
                    ContentState.LIST;
        }

        updateActiveFilters();

        updateReferenceWarning();

        renderContentState();

        updateControls();
    }

    private boolean matchesSearch(
            BookingResponse booking,
            String keyword
    ) {
        if (keyword.isEmpty()) {

            return true;
        }

        String customerName =
                bookingAdapter.resolveCustomerName(
                        booking.getCustomerId()
                );

        String customerPhone =
                bookingAdapter.resolveCustomerPhone(
                        booking.getCustomerId()
                );

        UserProfileResponse customer =
                customers.get(
                        key(booking.getCustomerId())
                );

        String email =
                customer == null
                        ? ""
                        : safeText(customer.getEmail());

        String searchable =
                safeText(booking.getId())
                        + " "
                        + safeText(booking.getCustomerId())
                        + " "
                        + safeText(booking.getBarberId())
                        + " "
                        + safeText(booking.getBranchId())
                        + " "
                        + safeText(booking.getServiceId())
                        + " "
                        + customerName
                        + " "
                        + safeText(customerPhone)
                        + " "
                        + email
                        + " "
                        + bookingAdapter.resolveBranchName(
                        booking.getBranchId()
                )
                        + " "
                        + bookingAdapter.resolveBarberName(
                        booking.getBarberId()
                )
                        + " "
                        + bookingAdapter.resolveServiceName(
                        booking.getServiceId()
                )
                        + " "
                        + AdminBookingAdapter.formatBookingDate(
                        booking.getStartAt()
                )
                        + " "
                        + AdminBookingAdapter.getStatusDisplayName(
                        booking.getStatus()
                )
                        + " "
                        + safeText(
                        booking.getPromotionName()
                );

        String normalized =
                normalizeSearch(searchable);

        for (String token : keyword.split("\\s+")) {

            if (!normalized.contains(token)) {

                return false;
            }
        }

        return true;
    }

    private String normalizeSearch(
            @Nullable String value
    ) {
        String normalized =
                Normalizer.normalize(
                        safeText(value)
                                .toLowerCase(Locale.ROOT),
                        Normalizer.Form.NFD
                );

        return normalized
                .replaceAll("\\p{M}+", "")
                .replace('đ', 'd')
                .replaceAll("\\s+", " ")
                .trim();
    }

    private void updateSummary() {

        int pending = 0;
        int confirmed = 0;
        int inProgress = 0;
        int completed = 0;
        int cancelled = 0;

        for (BookingResponse booking : allBookings) {

            if (booking.isPending()) {

                pending++;

            } else if (booking.isConfirmed()) {

                confirmed++;

            } else if (booking.isInProgress()) {

                inProgress++;

            } else if (booking.isCompleted()) {

                completed++;

            } else if (booking.isCancelled()) {

                cancelled++;
            }
        }

        text(R.id.txtAdminBookingTotalCount)
                .setText(
                        String.valueOf(
                                allBookings.size()
                        )
                );

        text(R.id.txtAdminBookingPendingCount)
                .setText(
                        String.valueOf(pending)
                );

        text(R.id.txtAdminBookingConfirmedCount)
                .setText(
                        String.valueOf(confirmed)
                );

        text(R.id.txtAdminBookingInProgressCount)
                .setText(
                        String.valueOf(inProgress)
                );

        text(R.id.txtAdminBookingCompletedCount)
                .setText(
                        String.valueOf(completed)
                );

        text(R.id.txtAdminBookingCancelledCount)
                .setText(
                        String.valueOf(cancelled)
                );

        text(R.id.txtAdminBookingSummaryScope)
                .setText(
                        hasScopeFilters()
                                ? "Theo bộ lọc"
                                : "Tất cả"
                );
    }

    private void clearSummary() {

        int[] countIds = {
                R.id.txtAdminBookingTotalCount,
                R.id.txtAdminBookingPendingCount,
                R.id.txtAdminBookingConfirmedCount,
                R.id.txtAdminBookingInProgressCount,
                R.id.txtAdminBookingCompletedCount,
                R.id.txtAdminBookingCancelledCount
        };

        for (int id : countIds) {

            text(id).setText("—");
        }

        text(R.id.txtAdminBookingSummaryScope)
                .setText(
                        hasScopeFilters()
                                ? "Theo bộ lọc"
                                : "Tất cả"
                );
    }

    private void openAdvancedFilters() {

        if (!canUseFilters()) {

            return;
        }

        hideKeyboard();

        searchInput.clearFocus();

        draftBarberId =
                selectedBarberId;

        draftCustomerId =
                selectedCustomerId;

        draftServiceId =
                selectedServiceId;

        draftDateFrom =
                selectedDateFrom;

        draftDateTo =
                selectedDateTo;

        advancedFiltersOpen = true;

        hideFilterError();

        rebuildFilterOptions();

        updateDateControls();

        toolbar.setTitle(
                "Bộ lọc nâng cao"
        );

        renderContentState();

        updateControls();
    }

    private void closeAdvancedFilters() {

        advancedFiltersOpen = false;

        hideKeyboard();

        hideFilterError();

        toolbar.setTitle(
                "Quản lý lịch hẹn"
        );

        rebuildFilterOptions();

        renderContentState();

        updateControls();
    }

    private void applyAdvancedFilters() {

        if (!advancedFiltersOpen
                || loading
                || !ensureAdminSession()) {

            return;
        }

        if (!isValidDateRange(
                draftDateFrom,
                draftDateTo
        )) {

            showFilterError(
                    "Vui lòng chọn đầy đủ khoảng ngày. "
                            + "Ngày kết thúc không được "
                            + "trước ngày bắt đầu."
            );

            return;
        }

        boolean changed =
                !selectedBarberId.equals(draftBarberId)
                        || !selectedCustomerId.equals(draftCustomerId)
                        || !selectedServiceId.equals(draftServiceId)
                        || !selectedDateFrom.equals(draftDateFrom)
                        || !selectedDateTo.equals(draftDateTo);

        selectedBarberId =
                draftBarberId;

        selectedCustomerId =
                draftCustomerId;

        selectedServiceId =
                draftServiceId;

        selectedDateFrom =
                draftDateFrom;

        selectedDateTo =
                draftDateTo;

        closeAdvancedFilters();

        updateActiveFilters();

        if (changed || !dataReady) {

            loadScopedBookings();

        } else {

            renderBookings();
        }
    }

    private void openDateRangePicker() {

        if (!advancedFiltersOpen
                || loading) {

            return;
        }

        pickDate(
                true,
                true
        );
    }

    private void pickDate(
            boolean selectingFrom,
            boolean openEndPickerAfter
    ) {
        if (!advancedFiltersOpen
                || loading
                || !ensureAdminSession()) {

            return;
        }

        String currentValue =
                selectingFrom
                        ? draftDateFrom
                        : draftDateTo;

        Calendar initial =
                Calendar.getInstance(
                        VIETNAM_TIME_ZONE
                );

        Date parsed =
                parseLocalDate(currentValue);

        if (parsed != null) {

            initial.setTime(parsed);

        } else if (!selectingFrom) {

            Date start =
                    parseLocalDate(
                            draftDateFrom
                    );

            if (start != null) {

                initial.setTime(start);
            }
        }

        DatePickerDialog dialog =
                new DatePickerDialog(
                        this,
                        (picker, year, month, day) -> {

                            if (!advancedFiltersOpen
                                    || !ensureAdminSession()) {

                                return;
                            }

                            String value =
                                    String.format(
                                            Locale.US,
                                            "%04d-%02d-%02d",
                                            year,
                                            month + 1,
                                            day
                                    );

                            if (selectingFrom) {

                                draftDateFrom =
                                        value;

                                if (!draftDateTo.isEmpty()
                                        && draftDateTo.compareTo(
                                        draftDateFrom
                                ) < 0) {

                                    draftDateTo =
                                            draftDateFrom;
                                }

                            } else {

                                if (!draftDateFrom.isEmpty()
                                        && value.compareTo(
                                        draftDateFrom
                                ) < 0) {

                                    showFilterError(
                                            "Ngày kết thúc "
                                                    + "không được trước "
                                                    + "ngày bắt đầu."
                                    );

                                    return;
                                }

                                draftDateTo =
                                        value;
                            }

                            hideFilterError();

                            updateDateControls();

                            if (selectingFrom
                                    && openEndPickerAfter) {

                                pickDate(
                                        false,
                                        false
                                );
                            }
                        },
                        initial.get(Calendar.YEAR),
                        initial.get(Calendar.MONTH),
                        initial.get(Calendar.DAY_OF_MONTH)
                );

        dialog.setTitle(
                selectingFrom
                        ? "Chọn ngày bắt đầu"
                        : "Chọn ngày kết thúc"
        );

        dialog.show();
    }

    private void updateDateControls() {

        text(R.id.txtAdminBookingDateFrom)
                .setText(
                        displayDate(draftDateFrom)
                );

        text(R.id.txtAdminBookingDateTo)
                .setText(
                        displayDate(draftDateTo)
                );

        visible(
                R.id.btnAdminBookingClearDate,
                !draftDateFrom.isEmpty()
                        || !draftDateTo.isEmpty()
        );

        if (isValidDateRange(
                draftDateFrom,
                draftDateTo
        ) && !draftDateFrom.isEmpty()) {

            text(R.id.txtAdminBookingDateHint)
                    .setText(
                            "Bao gồm toàn bộ lịch hẹn từ "
                                    + displayDate(draftDateFrom)
                                    + " đến hết "
                                    + displayDate(draftDateTo)
                                    + ", theo giờ Việt Nam."
                    );

        } else {

            text(R.id.txtAdminBookingDateHint)
                    .setText(
                            "Có thể chọn cùng một ngày "
                                    + "để xem lịch hẹn trong ngày đó."
                    );
        }
    }

    private boolean isValidDateRange(
            String from,
            String to
    ) {
        if (from.isEmpty()
                && to.isEmpty()) {

            return true;
        }

        if (from.isEmpty()
                || to.isEmpty()) {

            return false;
        }

        Date start =
                parseLocalDate(from);

        Date end =
                parseLocalDate(to);

        return start != null
                && end != null
                && !end.before(start);
    }

    @Nullable
    private Date parseLocalDate(
            @Nullable String value
    ) {
        String normalized =
                safeText(value);

        if (!normalized.matches(
                "\\d{4}-\\d{2}-\\d{2}"
        )) {

            return null;
        }

        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        "yyyy-MM-dd",
                        Locale.US
                );

        formatter.setTimeZone(
                VIETNAM_TIME_ZONE
        );

        formatter.setLenient(false);

        ParsePosition position =
                new ParsePosition(0);

        Date parsed =
                formatter.parse(
                        normalized,
                        position
                );

        if (parsed == null
                || position.getIndex()
                != normalized.length()) {

            return null;
        }

        return parsed;
    }

    @Nullable
    private String createApiDate(
            String value,
            boolean exclusiveEnd
    ) {
        if (value.isEmpty()) {

            return null;
        }

        Date parsed =
                parseLocalDate(value);

        if (parsed == null) {

            return null;
        }

        Calendar calendar =
                Calendar.getInstance(
                        VIETNAM_TIME_ZONE
                );

        calendar.setTime(parsed);

        if (exclusiveEnd) {

            calendar.add(
                    Calendar.DAY_OF_MONTH,
                    1
            );
        }

        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        "yyyy-MM-dd'T'HH:mm:ssXXX",
                        Locale.US
                );

        formatter.setTimeZone(
                VIETNAM_TIME_ZONE
        );

        return formatter.format(
                calendar.getTime()
        );
    }

    private String displayDate(
            String value
    ) {
        Date parsed =
                parseLocalDate(value);

        if (parsed == null) {

            return "Chưa chọn";
        }

        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        "dd/MM/yyyy",
                        VIETNAM_LOCALE
                );

        formatter.setTimeZone(
                VIETNAM_TIME_ZONE
        );

        return formatter.format(parsed);
    }

    private void resetFilters() {

        if (!canUseFilters()) {

            return;
        }

        boolean scopeChanged =
                hasScopeFilters();

        selectedBranchId = "";
        selectedBarberId = "";
        selectedCustomerId = "";
        selectedServiceId = "";
        selectedStatus = "";
        selectedDateFrom = "";
        selectedDateTo = "";

        draftBarberId = "";
        draftCustomerId = "";
        draftServiceId = "";
        draftDateFrom = "";
        draftDateTo = "";

        searchQuery = "";

        updatingControls = true;

        searchInput.setText("");

        updatingControls = false;

        hideKeyboard();

        searchInput.clearFocus();

        rebuildFilterOptions();

        updateActiveFilters();

        if (scopeChanged || !dataReady) {

            loadScopedBookings();

        } else {

            renderBookings();
        }
    }

    private boolean hasScopeFilters() {

        return !selectedBranchId.isEmpty()
                || !selectedBarberId.isEmpty()
                || !selectedCustomerId.isEmpty()
                || !selectedServiceId.isEmpty()
                || !selectedDateFrom.isEmpty()
                || !selectedDateTo.isEmpty();
    }

    private boolean hasAnyFilters() {

        return hasScopeFilters()
                || !selectedStatus.isEmpty()
                || !safeText(searchQuery).isEmpty();
    }

    private void updateActiveFilters() {

        List<String> filters =
                new ArrayList<>();

        if (!selectedBranchId.isEmpty()) {

            filters.add(
                    "Chi nhánh: "
                            + bookingAdapter.resolveBranchName(
                            selectedBranchId
                    )
            );
        }

        if (!selectedBarberId.isEmpty()) {

            filters.add(
                    "Barber: "
                            + bookingAdapter.resolveBarberName(
                            selectedBarberId
                    )
            );
        }

        if (!selectedCustomerId.isEmpty()) {

            filters.add(
                    "Khách hàng: "
                            + bookingAdapter.resolveCustomerName(
                            selectedCustomerId
                    )
            );
        }

        if (!selectedServiceId.isEmpty()) {

            filters.add(
                    "Dịch vụ: "
                            + bookingAdapter.resolveServiceName(
                            selectedServiceId
                    )
            );
        }

        if (!selectedStatus.isEmpty()) {

            filters.add(
                    "Trạng thái: "
                            + AdminBookingAdapter
                            .getStatusDisplayName(
                                    selectedStatus
                            )
            );
        }

        if (!selectedDateFrom.isEmpty()
                && !selectedDateTo.isEmpty()) {

            filters.add(
                    "Ngày: "
                            + displayDate(selectedDateFrom)
                            + " – "
                            + displayDate(selectedDateTo)
            );
        }

        text(R.id.txtAdminBookingActiveFilters)
                .setText(
                        android.text.TextUtils.join(
                                "\n",
                                filters
                        )
                );

        visible(
                R.id.cardAdminBookingActiveFilters,
                !filters.isEmpty()
        );
    }

    private void updateReferenceWarning() {

        List<String> warnings =
                new ArrayList<>();

        for (Map.Entry<String, String> entry
                : referenceErrors.entrySet()) {

            warnings.add(
                    entry.getKey()
                            + ": "
                            + entry.getValue()
            );
        }

        boolean missingCustomer = false;
        boolean missingBranch = false;
        boolean missingBarber = false;
        boolean missingService = false;

        for (BookingResponse booking : allBookings) {

            missingCustomer |=
                    !customers.containsKey(
                            key(booking.getCustomerId())
                    );

            missingBranch |=
                    !branches.containsKey(
                            key(booking.getBranchId())
                    );

            missingBarber |=
                    !barbers.containsKey(
                            key(booking.getBarberId())
                    );

            missingService |=
                    !services.containsKey(
                            key(booking.getServiceId())
                    );
        }

        if (missingCustomer
                || missingBranch
                || missingBarber
                || missingService) {

            warnings.add(
                    "Một số tên hoặc thông tin liên quan "
                            + "chưa xác định được. "
                            + "Hệ thống hiển thị UUID tương ứng."
            );
        }

        if (!referenceErrors.isEmpty()) {

            warnings.add(
                    "Một số bộ lọc và kết quả tìm kiếm "
                            + "theo tên có thể chưa đầy đủ."
            );
        }

        String message =
                android.text.TextUtils.join(
                        "\n",
                        warnings
                );

        text(R.id.txtAdminBookingReferenceWarning)
                .setText(message);

        visible(
                R.id.cardAdminBookingReferenceWarning,
                !warnings.isEmpty()
        );

        text(R.id.txtAdminBookingReferenceHint)
                .setText(
                        warnings.isEmpty()
                                ? "Chọn tất cả nếu không muốn "
                                  + "giới hạn đối tượng lịch hẹn."
                                : "Dữ liệu tham chiếu chưa đầy đủ. "
                                  + "Có thể sử dụng các UUID "
                                  + "đang có trong danh sách."
                );
    }

    private void showLoading(
            String message
    ) {
        contentState =
                ContentState.LOADING;

        text(R.id.txtAdminBookingLoadingMessage)
                .setText(message);

        text(R.id.txtAdminBookingResultCount)
                .setText(
                        "Đang tải dữ liệu..."
                );

        updateActiveFilters();

        updateReferenceWarning();

        renderContentState();

        updateControls();
    }

    private void showLoadError(
            String message
    ) {
        loading = false;

        loadingReferences = false;

        dataReady = false;

        allBookings.clear();

        bookingAdapter.clearBookings();

        clearSummary();

        contentState =
                ContentState.ERROR;

        text(R.id.txtAdminBookingResultCount)
                .setText(
                        "Không thể tải dữ liệu"
                );

        text(R.id.txtAdminBookingErrorMessage)
                .setText(
                        display(
                                message,
                                "Không thể tải lịch hẹn. "
                                        + "Vui lòng thử lại."
                        )
                );

        updateActiveFilters();

        updateReferenceWarning();

        renderContentState();

        updateControls();
    }

    private void renderContentState() {

        visible(
                R.id.layoutAdminBookingHeader,
                !advancedFiltersOpen
        );

        visible(
                R.id.layoutAdminBookingAdvancedFilters,
                advancedFiltersOpen
        );

        visible(
                R.id.recyclerAdminBookingList,
                !advancedFiltersOpen
                        && contentState
                        == ContentState.LIST
        );

        visible(
                R.id.layoutAdminBookingLoading,
                !advancedFiltersOpen
                        && contentState
                        == ContentState.LOADING
        );

        visible(
                R.id.layoutAdminBookingEmpty,
                !advancedFiltersOpen
                        && contentState
                        == ContentState.EMPTY
        );

        visible(
                R.id.layoutAdminBookingError,
                !advancedFiltersOpen
                        && contentState
                        == ContentState.ERROR
        );
    }

    private void updateControls() {

        boolean idle =
                !loading
                        && !advancedFiltersOpen;

        boolean filtersEnabled =
                idle && referencesReady;

        searchInput.setEnabled(
                idle && dataReady
        );

        branchDropdown.setEnabled(
                filtersEnabled
        );

        statusDropdown.setEnabled(
                idle && dataReady
        );

        btnAdvancedFilters.setEnabled(
                filtersEnabled
        );

        btnResetFilters.setEnabled(
                filtersEnabled
                        && hasAnyFilters()
        );

        btnRefresh.setEnabled(idle);

        btnRetry.setEnabled(idle);

        boolean advancedEnabled =
                advancedFiltersOpen
                        && referencesReady
                        && !loading;

        barberDropdown.setEnabled(
                advancedEnabled
        );

        customerDropdown.setEnabled(
                advancedEnabled
        );

        serviceDropdown.setEnabled(
                advancedEnabled
        );

        btnSelectDate.setEnabled(
                advancedEnabled
        );

        btnClearDate.setEnabled(
                advancedEnabled
        );

        btnApplyFilters.setEnabled(
                advancedEnabled
        );

        btnCloseFilters.setEnabled(
                advancedFiltersOpen
        );

        text(R.id.txtAdminBookingDateFrom)
                .setEnabled(advancedEnabled);

        text(R.id.txtAdminBookingDateTo)
                .setEnabled(advancedEnabled);

        bookingAdapter.setInteractionEnabled(
                idle && dataReady
        );

        visible(
                R.id.progressAdminBookingHeader,
                loading
        );

        visible(
                R.id.progressAdminBookingReferences,
                loadingReferences
        );

        MenuItem monitoringItem =
                toolbar.getMenu().findItem(
                        MENU_RESCHEDULE_MONITORING
                );

        if (monitoringItem != null) {

            monitoringItem.setVisible(
                    !advancedFiltersOpen
            );

            monitoringItem.setEnabled(idle);
        }
    }

    private boolean canUseFilters() {

        return referencesReady
                && !loading
                && !advancedFiltersOpen
                && ensureAdminSession();
    }

    private void showFilterError(
            String message
    ) {
        text(R.id.txtAdminBookingFilterError)
                .setText(message);

        visible(
                R.id.txtAdminBookingFilterError,
                true
        );
    }

    private void hideFilterError() {

        text(R.id.txtAdminBookingFilterError)
                .setText("");

        visible(
                R.id.txtAdminBookingFilterError,
                false
        );
    }

    private void openBookingDetail(
            @NonNull BookingResponse booking
    ) {
        if (loading
                || !dataReady
                || advancedFiltersOpen
                || !ensureAdminSession()) {

            return;
        }

        if (!AdminBookingRemoteRepository
                .isValidBooking(booking)) {

            new MaterialAlertDialogBuilder(this)
                    .setTitle(
                            "Không thể mở chi tiết"
                    )
                    .setMessage(
                            "Thông tin lịch hẹn không hợp lệ."
                    )
                    .setPositiveButton(
                            "Đóng",
                            null
                    )
                    .show();

            return;
        }

        Intent intent =
                new Intent(
                        this,
                        AdminBookingDetailActivity.class
                );

        intent.putExtra(
                AdminBookingDetailActivity.EXTRA_BOOKING_CODE,
                booking.getId()
        );

        startActivity(intent);
    }

    private void openRescheduleMonitoring() {

        if (loading
                || advancedFiltersOpen
                || !ensureAdminSession()) {

            return;
        }

        startActivity(
                new Intent(
                        this,
                        AdminRescheduleMonitoringActivity.class
                )
        );
    }

    private boolean canHandleResult(
            int version
    ) {
        return version == requestVersion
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
                && sessionManager.hasAuthenticatedSession()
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

        ++requestVersion;

        cancelCustomerRequest();

        if (bookingAdapter != null) {

            bookingAdapter.setInteractionEnabled(false);

            bookingAdapter.clearBookings();

            bookingAdapter.clearReferenceData();
        }

        Intent intent =
                new Intent(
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
                || !screenSession.getGeneration().equals(
                state.getString(STATE_SESSION)
        )) {

            return;
        }

        selectedBranchId =
                key(
                        state.getString(
                                STATE_BRANCH_ID
                        )
                );

        selectedBarberId =
                key(
                        state.getString(
                                STATE_BARBER_ID
                        )
                );

        selectedCustomerId =
                key(
                        state.getString(
                                STATE_CUSTOMER_ID
                        )
                );

        selectedServiceId =
                key(
                        state.getString(
                                STATE_SERVICE_ID
                        )
                );

        selectedStatus =
                safeText(
                        state.getString(
                                STATE_STATUS
                        )
                );

        if (!selectedStatus.isEmpty()
                && !AdminBookingRemoteRepository
                .isValidStatus(selectedStatus)) {

            selectedStatus = "";
        }

        selectedDateFrom =
                safeText(
                        state.getString(
                                STATE_DATE_FROM
                        )
                );

        selectedDateTo =
                safeText(
                        state.getString(
                                STATE_DATE_TO
                        )
                );

        if (selectedDateFrom.isEmpty()
                && selectedDateTo.isEmpty()) {

            String previousDate =
                    safeText(
                            state.getString(
                                    STATE_DATE
                            )
                    );

            if (parseLocalDate(previousDate) != null) {

                selectedDateFrom =
                        previousDate;

                selectedDateTo =
                        previousDate;
            }
        }

        if (!isValidDateRange(
                selectedDateFrom,
                selectedDateTo
        )) {

            selectedDateFrom = "";

            selectedDateTo = "";
        }

        searchQuery =
                safeText(
                        state.getString(
                                STATE_SEARCH
                        )
                );
    }

    private void hideKeyboard() {

        View focused =
                getCurrentFocus();

        if (focused == null) {

            return;
        }

        InputMethodManager manager =
                getSystemService(
                        InputMethodManager.class
                );

        if (manager != null) {

            manager.hideSoftInputFromWindow(
                    focused.getWindowToken(),
                    0
            );
        }
    }

    private void closeErrorBody(
            Response<?> response
    ) {
        ResponseBody errorBody =
                response.errorBody();

        if (errorBody != null) {

            errorBody.close();
        }
    }

    private void cancelCustomerRequest() {

        if (customerPageCall != null) {

            customerPageCall.cancel();

            customerPageCall = null;
        }
    }

    private String shortId(
            String value
    ) {
        return value.length() > 8
                ? value.substring(0, 8)
                : value;
    }

    private String key(
            @Nullable String value
    ) {
        return safeText(value)
                .toLowerCase(Locale.ROOT);
    }

    private String safeText(
            @Nullable String value
    ) {
        return value == null
                ? ""
                : value.trim();
    }

    private String display(
            @Nullable String value,
            String fallback
    ) {
        String normalized =
                safeText(value);

        return normalized.isEmpty()
                ? fallback
                : normalized;
    }

    @Nullable
    private String nullIfEmpty(
            @Nullable String value
    ) {
        String normalized =
                safeText(value);

        return normalized.isEmpty()
                ? null
                : normalized;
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
        View view =
                findViewById(resourceId);

        view.setVisibility(
                visible
                        ? View.VISIBLE
                        : View.GONE
        );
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
                STATE_BRANCH_ID,
                selectedBranchId
        );

        outState.putString(
                STATE_BARBER_ID,
                selectedBarberId
        );

        outState.putString(
                STATE_CUSTOMER_ID,
                selectedCustomerId
        );

        outState.putString(
                STATE_SERVICE_ID,
                selectedServiceId
        );

        outState.putString(
                STATE_STATUS,
                selectedStatus
        );

        outState.putString(
                STATE_DATE_FROM,
                selectedDateFrom
        );

        outState.putString(
                STATE_DATE_TO,
                selectedDateTo
        );

        outState.putString(
                STATE_SEARCH,
                searchQuery
        );
    }

    @Override
    protected void onDestroy() {

        ++requestVersion;

        viewsInitialized = false;

        cancelCustomerRequest();

        if (recyclerBookings != null) {

            recyclerBookings.setAdapter(null);
        }

        super.onDestroy();
    }
}
