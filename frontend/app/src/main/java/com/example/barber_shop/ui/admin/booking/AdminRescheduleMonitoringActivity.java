package com.example.barber_shop.ui.admin.booking;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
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
import com.example.barber_shop.data.remote.dto.response.RescheduleResponse;
import com.example.barber_shop.data.remote.dto.response.ServiceResponse;
import com.example.barber_shop.data.remote.dto.response.UserProfileResponse;
import com.example.barber_shop.data.repository.AdminBarberRemoteRepository;
import com.example.barber_shop.data.repository.AdminBookingRemoteRepository;
import com.example.barber_shop.data.repository.AdminBranchRemoteRepository;
import com.example.barber_shop.data.repository.AdminRescheduleRemoteRepository;
import com.example.barber_shop.data.repository.AdminServiceRemoteRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class AdminRescheduleMonitoringActivity
        extends AppCompatActivity {

    private static final String STATE_BRANCH =
            "admin_reschedule_branch";

    private static final String STATE_STATUS =
            "admin_reschedule_status";

    private static final String STATE_QUERY =
            "admin_reschedule_query";

    private static final String STATE_BARBER =
            "admin_reschedule_barber";

    private static final String STATE_CUSTOMER =
            "admin_reschedule_customer";

    private static final String STATE_SESSION =
            "admin_reschedule_session";

    private static final int CUSTOMER_PAGE_LIMIT = 100;

    private final List<RescheduleResponse> allRequests =
            new ArrayList<>();

    private final List<BookingResponse> allBookings =
            new ArrayList<>();

    private final List<BranchResponse> branches =
            new ArrayList<>();

    private final List<BarberResponse> barbers =
            new ArrayList<>();

    private final List<ServiceResponse> services =
            new ArrayList<>();

    private final Map<String, UserProfileResponse> customers =
            new LinkedHashMap<>();

    private final Map<String, String> referenceErrors =
            new LinkedHashMap<>();

    private SessionManager sessionManager;

    private SessionManager.SessionSnapshot screenSession;

    private AdminRescheduleMonitoringAdapter requestAdapter;

    private MaterialToolbar toolbar;

    private TextInputEditText edtSearch;

    private MaterialAutoCompleteTextView actBranch;

    private MaterialAutoCompleteTextView actStatus;

    private MaterialAutoCompleteTextView actBarber;

    private MaterialAutoCompleteTextView actCustomer;

    private RecyclerView recyclerRequests;

    private String selectedBranchId = "";

    private String selectedStatus = "";

    private String selectedBarberId = "";

    private String selectedCustomerId = "";

    private String searchQuery = "";

    private String draftBarberId = "";

    private String draftCustomerId = "";

    private int requestVersion;

    private int remainingReferences;

    private int expectedCustomerTotal = -1;

    private int expectedCustomerPages = -1;

    private boolean loading;

    private boolean loadingReferences;

    private boolean loadingDetail;

    private boolean dataReady;

    private boolean initialized;

    private boolean hasResumedOnce;

    private boolean redirectingToLogin;

    private boolean advancedFiltersOpen;

    private boolean updatingControls;

    @Nullable
    private AlertDialog activeDialog;

    @Nullable
    private Call<ApiResponse<AdminCustomerPageResponse>>
            customerPageCall;

    private ContentState contentState =
            ContentState.LOADING;

    private enum ContentState {
        LOADING,
        LIST,
        EMPTY,
        ERROR
    }

    private interface SelectionListener {

        void onSelected(String value);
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
                R.layout.activity_admin_reschedule_monitoring
        );

        initViews();

        setupWindowInsets();

        setupRecyclerView();

        setupListeners();

        setupBackHandler();

        rebuildFilterOptions();

        updatingControls = true;

        edtSearch.setText(searchQuery);

        updatingControls = false;

        initialized = true;

        loadRequests();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (!initialized
                || redirectingToLogin
                || !ensureAdminSession()) {

            return;
        }

        if (hasResumedOnce
                && !loading
                && !loadingDetail
                && !advancedFiltersOpen
                && activeDialog == null) {

            loadRequests();
        }

        hasResumedOnce = true;
    }

    private void initViews() {

        toolbar = findViewById(
                R.id.toolbarAdminRescheduleMonitoring
        );

        edtSearch = findViewById(
                R.id.edtAdminRescheduleSearch
        );

        actBranch = findViewById(
                R.id.actAdminRescheduleBranch
        );

        actStatus = findViewById(
                R.id.actAdminRescheduleStatus
        );

        actBarber = findViewById(
                R.id.actAdminRescheduleBarber
        );

        actCustomer = findViewById(
                R.id.actAdminRescheduleCustomer
        );

        recyclerRequests = findViewById(
                R.id.recyclerAdminRescheduleRequests
        );

        edtSearch.setSaveEnabled(false);

        actBranch.setSaveEnabled(false);

        actStatus.setSaveEnabled(false);

        actBarber.setSaveEnabled(false);

        actCustomer.setSaveEnabled(false);
    }

    private void setupWindowInsets() {

        View root = findViewById(
                R.id.adminRescheduleMonitoringRoot
        );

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

        requestAdapter =
                new AdminRescheduleMonitoringAdapter(
                        this::showRequestDetail
                );

        recyclerRequests.setLayoutManager(
                new LinearLayoutManager(this)
        );

        recyclerRequests.setAdapter(
                requestAdapter
        );

        recyclerRequests.setHasFixedSize(false);
    }

    private void setupListeners() {

        toolbar.setNavigationOnClickListener(
                view -> handleBack()
        );

        edtSearch.addTextChangedListener(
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
                            applyFilters();
                        }
                    }

                    @Override
                    public void afterTextChanged(
                            Editable text
                    ) {
                    }
                }
        );

        edtSearch.setOnEditorActionListener(
                (view, actionId, event) -> {

                    if (actionId
                            == android.view.inputmethod
                            .EditorInfo.IME_ACTION_SEARCH) {

                        hideKeyboard();

                        edtSearch.clearFocus();

                        return true;
                    }

                    return false;
                }
        );

        bindSelection(
                actBranch,
                value -> {

                    if (!canUseFilters()) {

                        rebuildFilterOptions();

                        return;
                    }

                    selectedBranchId = value;

                    applyFilters();
                }
        );

        bindSelection(
                actStatus,
                value -> {

                    if (!canUseFilters()) {

                        rebuildFilterOptions();

                        return;
                    }

                    selectedStatus = value;

                    applyFilters();
                }
        );

        bindSelection(
                actBarber,
                value -> {

                    if (advancedFiltersOpen
                            && !loading
                            && ensureAdminSession()) {

                        draftBarberId = value;

                        hideFilterError();
                    }
                }
        );

        bindSelection(
                actCustomer,
                value -> {

                    if (advancedFiltersOpen
                            && !loading
                            && ensureAdminSession()) {

                        draftCustomerId = value;

                        hideFilterError();
                    }
                }
        );

        findViewById(
                R.id.btnAdminRescheduleResetFilters
        ).setOnClickListener(
                view -> resetFilters()
        );

        findViewById(
                R.id.btnAdminRescheduleRefresh
        ).setOnClickListener(
                view -> loadRequests()
        );

        findViewById(
                R.id.btnAdminRescheduleRetry
        ).setOnClickListener(
                view -> loadRequests()
        );

        findViewById(
                R.id.btnAdminRescheduleAdvancedFilters
        ).setOnClickListener(
                view -> openAdvancedFilters()
        );

        findViewById(
                R.id.btnAdminRescheduleCloseFilters
        ).setOnClickListener(
                view -> closeAdvancedFilters()
        );

        findViewById(
                R.id.btnAdminRescheduleApplyFilters
        ).setOnClickListener(
                view -> applyAdvancedFilters()
        );

        findViewById(
                R.id.btnAdminRescheduleClearAdvancedFilters
        ).setOnClickListener(
                view -> clearAdvancedFilters()
        );
    }

    private void bindSelection(
            MaterialAutoCompleteTextView dropdown,
            SelectionListener listener
    ) {
        dropdown.setOnItemClickListener(
                (parent, view, position, id) -> {

                    if (updatingControls) {
                        return;
                    }

                    Object item =
                            parent.getItemAtPosition(position);

                    if (item instanceof FilterOption) {

                        listener.onSelected(
                                ((FilterOption) item).id
                        );
                    }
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

    private void loadRequests() {

        if (loading
                || loadingDetail
                || advancedFiltersOpen
                || activeDialog != null
                || !ensureAdminSession()) {

            return;
        }

        int version = ++requestVersion;

        cancelCustomerRequest();

        loading = true;

        loadingReferences = false;

        dataReady = false;

        remainingReferences = 0;

        expectedCustomerTotal = -1;

        expectedCustomerPages = -1;

        allRequests.clear();

        allBookings.clear();

        branches.clear();

        barbers.clear();

        services.clear();

        customers.clear();

        referenceErrors.clear();

        requestAdapter.clearRequests();

        requestAdapter.clearReferenceData();

        clearStatistics();

        visible(
                R.id.cardAdminRescheduleReferenceWarning,
                false
        );

        visible(
                R.id.cardAdminRescheduleActiveFilters,
                false
        );

        showLoading(
                "Đang tải danh sách đề xuất đổi lịch..."
        );

        AdminRescheduleRemoteRepository.getAllRequests(
                this,
                new AdminRescheduleRemoteRepository
                        .ResultCallback<List<RescheduleResponse>>() {

                    @Override
                    public void onSuccess(
                            @NonNull List<RescheduleResponse> data
                    ) {
                        if (!canHandleResult(version)) {
                            return;
                        }

                        allRequests.addAll(data);

                        if (allRequests.isEmpty()) {

                            finishLoading(version);

                            return;
                        }

                        loadReferenceData(version);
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

    private void loadReferenceData(
            int version
    ) {
        if (!canHandleResult(version)) {
            return;
        }

        loadingReferences = true;

        remainingReferences = 5;

        showLoading(
                "Đang tải thông tin lịch hẹn, "
                        + "chi nhánh, Barber, dịch vụ "
                        + "và khách hàng..."
        );

        loadBookings(version);

        loadBranches(version);

        loadBarbers(version);

        loadServices(version);

        loadCustomerPage(
                version,
                1
        );
    }

    private void loadBookings(
            int version
    ) {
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

                        finishReference(
                                version,
                                "Lịch hẹn",
                                null
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        finishReference(
                                version,
                                "Lịch hẹn",
                                message
                        );
                    }
                }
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

                        branches.clear();

                        branches.addAll(data);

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

                        barbers.clear();

                        barbers.addAll(data);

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

                        services.clear();

                        services.addAll(data);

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

                                int code = response.code();

                                closeErrorBody(response);

                                finishReference(
                                        version,
                                        "Khách hàng",
                                        "Không thể tải thông tin khách hàng "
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
                                        "Dữ liệu khách hàng không hợp lệ."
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
                    "Thông tin phân trang không hợp lệ."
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
                        || expectedCustomerPages
                        != data.getTotalPages()
        ) {

            finishReference(
                    version,
                    "Khách hàng",
                    "Danh sách khách hàng đã thay đổi "
                            + "trong quá trình tải."
            );

            return;
        }

        for (UserProfileResponse customer
                : data.getCustomers()) {

            if (customer == null
                    || !RescheduleResponse.isValidUuid(
                    customer.getId()
            )
                    || !SessionManager.ROLE_CUSTOMER.equals(
                    customer.getRole()
            )) {

                finishReference(
                        version,
                        "Khách hàng",
                        "Thông tin khách hàng không hợp lệ."
                );

                return;
            }

            String customerId =
                    key(customer.getId());

            if (customers.containsKey(customerId)) {

                finishReference(
                        version,
                        "Khách hàng",
                        "Phát hiện dữ liệu khách hàng bị trùng."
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
                        "Trang khách hàng chưa đầy đủ."
                );

                return;
            }

            text(R.id.txtAdminRescheduleLoadingMessage)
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

        if (remainingReferences == 0) {

            finishLoading(version);
        }
    }

    private void finishLoading(
            int version
    ) {
        if (!canHandleResult(version)) {
            return;
        }

        loading = false;

        loadingReferences = false;

        dataReady = true;

        updateAdapterReferences();

        sortRequests();

        rebuildFilterOptions();

        updateStatistics();

        updateReferenceWarning();

        applyFilters();
    }

    private void updateAdapterReferences() {

        requestAdapter.updateReferenceData(
                allBookings,
                new ArrayList<>(customers.values()),
                barbers,
                branches,
                services
        );
    }

    private void sortRequests() {

        allRequests.sort(
                (first, second) -> {

                    Long firstTime =
                            first.getCreatedTimestamp();

                    Long secondTime =
                            second.getCreatedTimestamp();

                    long firstValue =
                            firstTime == null
                                    ? Long.MIN_VALUE
                                    : firstTime;

                    long secondValue =
                            secondTime == null
                                    ? Long.MIN_VALUE
                                    : secondTime;

                    int result =
                            Long.compare(
                                    secondValue,
                                    firstValue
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

    private void rebuildFilterOptions() {

        updatingControls = true;

        try {

            bindDropdown(
                    actBranch,
                    buildBranchOptions(),
                    selectedBranchId
            );

            bindDropdown(
                    actStatus,
                    buildStatusOptions(),
                    selectedStatus
            );

            bindDropdown(
                    actBarber,
                    buildBarberOptions(),
                    advancedFiltersOpen
                            ? draftBarberId
                            : selectedBarberId
            );

            bindDropdown(
                    actCustomer,
                    buildCustomerOptions(),
                    advancedFiltersOpen
                            ? draftCustomerId
                            : selectedCustomerId
            );

        } finally {

            updatingControls = false;
        }
    }

    private List<FilterOption> buildBranchOptions() {

        Map<String, String> values =
                new LinkedHashMap<>();

        for (RescheduleResponse request : allRequests) {

            String branchId =
                    requestAdapter.resolveBranchId(request);

            if (!key(branchId).isEmpty()) {

                values.put(
                        key(branchId),
                        requestAdapter.resolveBranchName(
                                branchId
                        )
                );
            }
        }

        addMissingSelection(
                values,
                selectedBranchId,
                requestAdapter.resolveBranchName(
                        selectedBranchId
                )
        );

        return buildOptions(
                values,
                "Tất cả chi nhánh"
        );
    }

    private List<FilterOption> buildBarberOptions() {

        Map<String, String> values =
                new LinkedHashMap<>();

        for (RescheduleResponse request : allRequests) {

            String barberId =
                    key(request.getBarberId());

            if (!barberId.isEmpty()) {

                values.put(
                        barberId,
                        requestAdapter.resolveBarberName(
                                barberId
                        )
                );
            }
        }

        String currentId =
                advancedFiltersOpen
                        ? draftBarberId
                        : selectedBarberId;

        addMissingSelection(
                values,
                currentId,
                requestAdapter.resolveBarberName(
                        currentId
                )
        );

        return buildOptions(
                values,
                "Tất cả Barber"
        );
    }

    private List<FilterOption> buildCustomerOptions() {

        Map<String, String> values =
                new LinkedHashMap<>();

        for (RescheduleResponse request : allRequests) {

            String customerId =
                    key(request.getCustomerId());

            if (customerId.isEmpty()) {
                continue;
            }

            String name =
                    requestAdapter.resolveCustomerName(
                            customerId
                    );

            String phone =
                    safeText(
                            requestAdapter.resolveCustomerPhone(
                                    customerId
                            )
                    );

            if (!phone.isEmpty()) {

                name += " · " + phone;
            }

            values.put(
                    customerId,
                    name
            );
        }

        String currentId =
                advancedFiltersOpen
                        ? draftCustomerId
                        : selectedCustomerId;

        addMissingSelection(
                values,
                currentId,
                requestAdapter.resolveCustomerName(
                        currentId
                )
        );

        return buildOptions(
                values,
                "Tất cả khách hàng"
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
                RescheduleResponse.STATUS_PENDING,
                RescheduleResponse.STATUS_ACCEPTED,
                RescheduleResponse.STATUS_REJECTED,
                RescheduleResponse.STATUS_CANCELLED
        };

        for (String status : statuses) {

            options.add(
                    new FilterOption(
                            status,
                            AdminRescheduleMonitoringAdapter
                                    .getStatusDisplayName(status)
                    )
            );
        }

        return options;
    }

    private void addMissingSelection(
            Map<String, String> values,
            @Nullable String id,
            String label
    ) {
        String normalizedId =
                key(id);

        if (!normalizedId.isEmpty()
                && !values.containsKey(normalizedId)) {

            values.put(
                    normalizedId,
                    label
            );
        }
    }

    private List<FilterOption> buildOptions(
            Map<String, String> values,
            String allLabel
    ) {
        List<FilterOption> options =
                new ArrayList<>();

        options.add(
                new FilterOption(
                        "",
                        allLabel
                )
        );

        List<Map.Entry<String, String>> entries =
                new ArrayList<>(
                        values.entrySet()
                );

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

    private void updateStatistics() {

        int pending = 0;

        int accepted = 0;

        int rejected = 0;

        int cancelled = 0;

        for (RescheduleResponse request : allRequests) {

            if (request.isPending()) {

                pending++;

            } else if (request.isAccepted()) {

                accepted++;

            } else if (request.isRejected()) {

                rejected++;

            } else if (request.isCancelled()) {

                cancelled++;
            }
        }

        text(R.id.txtAdminRescheduleTotalCount)
                .setText(
                        String.valueOf(
                                allRequests.size()
                        )
                );

        text(R.id.txtAdminReschedulePendingCount)
                .setText(
                        String.valueOf(pending)
                );

        text(R.id.txtAdminRescheduleRespondedCount)
                .setText(
                        String.valueOf(
                                accepted + rejected
                        )
                );

        text(R.id.txtAdminRescheduleAcceptedCount)
                .setText(
                        String.valueOf(accepted)
                );

        text(R.id.txtAdminRescheduleRejectedCount)
                .setText(
                        String.valueOf(rejected)
                );

        text(R.id.txtAdminRescheduleCancelledCount)
                .setText(
                        String.valueOf(cancelled)
                );

        text(R.id.txtAdminRescheduleSummaryScope)
                .setText("Tất cả");
    }

    private void clearStatistics() {

        int[] ids = {
                R.id.txtAdminRescheduleTotalCount,
                R.id.txtAdminReschedulePendingCount,
                R.id.txtAdminRescheduleRespondedCount,
                R.id.txtAdminRescheduleAcceptedCount,
                R.id.txtAdminRescheduleRejectedCount,
                R.id.txtAdminRescheduleCancelledCount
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

        List<RescheduleResponse> filteredRequests =
                new ArrayList<>();

        String keyword =
                normalizeSearch(searchQuery);

        for (RescheduleResponse request : allRequests) {

            if (!matchesStatus(request)) {
                continue;
            }

            if (!matchesBranch(request)) {
                continue;
            }

            if (!matchesBarber(request)) {
                continue;
            }

            if (!matchesCustomer(request)) {
                continue;
            }

            if (!matchesSearch(request, keyword)) {
                continue;
            }

            filteredRequests.add(request);
        }

        requestAdapter.updateRequests(
                filteredRequests
        );

        text(R.id.txtAdminRescheduleResultCount)
                .setText(
                        "Hiển thị "
                                + filteredRequests.size()
                                + "/"
                                + allRequests.size()
                                + " đề xuất"
                );

        if (filteredRequests.isEmpty()) {

            text(R.id.txtAdminRescheduleEmptyTitle)
                    .setText(
                            hasFilters()
                                    ? "Không tìm thấy đề xuất"
                                    : "Chưa có đề xuất đổi lịch"
                    );

            text(R.id.txtAdminRescheduleEmptyMessage)
                    .setText(
                            hasFilters()
                                    ? "Không có đề xuất phù hợp "
                                      + "với tìm kiếm hoặc bộ lọc."
                                    : "Các đề xuất đổi lịch của Barber "
                                      + "sẽ xuất hiện tại đây."
                    );

            contentState =
                    ContentState.EMPTY;

        } else {

            contentState =
                    ContentState.LIST;
        }

        updateActiveFilters();

        renderContentState();

        updateControls();
    }

    private boolean matchesStatus(
            RescheduleResponse request
    ) {
        return selectedStatus.isEmpty()
                || selectedStatus.equals(
                request.getStatus()
        );
    }

    private boolean matchesBranch(
            RescheduleResponse request
    ) {
        return selectedBranchId.isEmpty()
                || selectedBranchId.equals(
                key(
                        requestAdapter.resolveBranchId(
                                request
                        )
                )
        );
    }

    private boolean matchesBarber(
            RescheduleResponse request
    ) {
        return selectedBarberId.isEmpty()
                || selectedBarberId.equals(
                key(
                        request.getBarberId()
                )
        );
    }

    private boolean matchesCustomer(
            RescheduleResponse request
    ) {
        return selectedCustomerId.isEmpty()
                || selectedCustomerId.equals(
                key(
                        request.getCustomerId()
                )
        );
    }

    private boolean matchesSearch(
            RescheduleResponse request,
            String keyword
    ) {
        if (keyword.isEmpty()) {
            return true;
        }

        BookingResponse booking =
                requestAdapter.findRelatedBooking(
                        request
                );

        UserProfileResponse customer =
                customers.get(
                        key(request.getCustomerId())
                );

        String searchable =
                safeText(request.getId())
                        + " "
                        + safeText(request.getBookingId())
                        + " "
                        + safeText(request.getBarberId())
                        + " "
                        + safeText(request.getCustomerId())
                        + " "
                        + safeText(request.getReason())
                        + " "
                        + safeText(request.getStatus())
                        + " "
                        + requestAdapter.resolveCustomerName(
                        request.getCustomerId()
                )
                        + " "
                        + safeText(
                        requestAdapter.resolveCustomerPhone(
                                request.getCustomerId()
                        )
                )
                        + " "
                        + requestAdapter.resolveBarberName(
                        request.getBarberId()
                )
                        + " "
                        + AdminRescheduleMonitoringAdapter
                        .getStatusDisplayName(
                                request.getStatus()
                        )
                        + " "
                        + AdminRescheduleMonitoringAdapter
                        .formatOriginalDateTime(request)
                        + " "
                        + AdminRescheduleMonitoringAdapter
                        .formatProposedDateTime(request);

        if (customer != null) {

            searchable += " "
                    + safeText(
                    customer.getEmail()
            );
        }

        if (booking != null) {

            searchable += " "
                    + safeText(booking.getBranchId())
                    + " "
                    + safeText(booking.getServiceId())
                    + " "
                    + safeText(booking.getNote())
                    + " "
                    + requestAdapter.resolveBranchName(
                    booking.getBranchId()
            )
                    + " "
                    + requestAdapter.resolveServiceName(
                    booking.getServiceId()
            );
        }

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

    private void openAdvancedFilters() {

        if (!canUseFilters()) {
            return;
        }

        hideKeyboard();

        edtSearch.clearFocus();

        draftBarberId =
                selectedBarberId;

        draftCustomerId =
                selectedCustomerId;

        advancedFiltersOpen = true;

        hideFilterError();

        rebuildFilterOptions();

        toolbar.setTitle(
                "Bộ lọc nâng cao"
        );

        renderContentState();

        updateControls();
    }

    private void closeAdvancedFilters() {

        advancedFiltersOpen = false;

        hideFilterError();

        toolbar.setTitle(
                "Theo dõi đề xuất đổi lịch"
        );

        rebuildFilterOptions();

        renderContentState();

        updateControls();
    }

    private void applyAdvancedFilters() {

        if (!advancedFiltersOpen
                || loading
                || !dataReady
                || !ensureAdminSession()) {

            return;
        }

        if ((!draftBarberId.isEmpty()
                && !RescheduleResponse.isValidUuid(
                draftBarberId
        ))
                || (!draftCustomerId.isEmpty()
                && !RescheduleResponse.isValidUuid(
                draftCustomerId
        ))) {

            showFilterError(
                    "Thông tin bộ lọc không hợp lệ."
            );

            return;
        }

        selectedBarberId =
                draftBarberId;

        selectedCustomerId =
                draftCustomerId;

        closeAdvancedFilters();

        applyFilters();
    }

    private void clearAdvancedFilters() {

        if (!advancedFiltersOpen) {
            return;
        }

        draftBarberId = "";

        draftCustomerId = "";

        hideFilterError();

        rebuildFilterOptions();
    }

    private void resetFilters() {

        if (!canUseFilters()) {
            return;
        }

        selectedBranchId = "";

        selectedStatus = "";

        selectedBarberId = "";

        selectedCustomerId = "";

        draftBarberId = "";

        draftCustomerId = "";

        searchQuery = "";

        updatingControls = true;

        edtSearch.setText("");

        updatingControls = false;

        hideKeyboard();

        edtSearch.clearFocus();

        rebuildFilterOptions();

        applyFilters();
    }

    private boolean hasFilters() {

        return !selectedBranchId.isEmpty()
                || !selectedStatus.isEmpty()
                || !selectedBarberId.isEmpty()
                || !selectedCustomerId.isEmpty()
                || !safeText(searchQuery).isEmpty();
    }

    private void updateActiveFilters() {

        List<String> filters =
                new ArrayList<>();

        if (!selectedBranchId.isEmpty()) {

            filters.add(
                    "Chi nhánh: "
                            + requestAdapter.resolveBranchName(
                            selectedBranchId
                    )
            );
        }

        if (!selectedStatus.isEmpty()) {

            filters.add(
                    "Trạng thái: "
                            + AdminRescheduleMonitoringAdapter
                            .getStatusDisplayName(
                                    selectedStatus
                            )
            );
        }

        if (!selectedBarberId.isEmpty()) {

            filters.add(
                    "Barber: "
                            + requestAdapter.resolveBarberName(
                            selectedBarberId
                    )
            );
        }

        if (!selectedCustomerId.isEmpty()) {

            filters.add(
                    "Khách hàng: "
                            + requestAdapter.resolveCustomerName(
                            selectedCustomerId
                    )
            );
        }

        text(R.id.txtAdminRescheduleActiveFilters)
                .setText(
                        android.text.TextUtils.join(
                                "\n",
                                filters
                        )
                );

        visible(
                R.id.cardAdminRescheduleActiveFilters,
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

        boolean missingBooking = false;

        boolean missingCustomer = false;

        boolean missingBarber = false;

        boolean missingBranch = false;

        boolean missingService = false;

        for (RescheduleResponse request : allRequests) {

            BookingResponse booking =
                    requestAdapter.findRelatedBooking(
                            request
                    );

            missingCustomer |=
                    !customers.containsKey(
                            key(request.getCustomerId())
                    );

            missingBarber |=
                    !hasBarber(
                            request.getBarberId()
                    );

            if (booking == null) {

                missingBooking = true;

                continue;
            }

            missingBranch |=
                    !hasBranch(
                            booking.getBranchId()
                    );

            missingService |=
                    !hasService(
                            booking.getServiceId()
                    );
        }

        if (missingBooking) {

            warnings.add(
                    "Một số Booking liên quan chưa xác định. "
                            + "Kết quả lọc theo chi nhánh "
                            + "có thể chưa đầy đủ."
            );
        }

        if (missingCustomer
                || missingBarber
                || missingBranch
                || missingService) {

            warnings.add(
                    "Một số thông tin tham chiếu chưa đầy đủ. "
                            + "Hệ thống hiển thị UUID "
                            + "hoặc thông báo chưa xác định."
            );
        }

        text(R.id.txtAdminRescheduleReferenceWarning)
                .setText(
                        android.text.TextUtils.join(
                                "\n",
                                warnings
                        )
                );

        visible(
                R.id.cardAdminRescheduleReferenceWarning,
                !warnings.isEmpty()
        );

        text(R.id.txtAdminRescheduleReferenceHint)
                .setText(
                        warnings.isEmpty()
                                ? "Chọn tất cả nếu không muốn "
                                  + "giới hạn Barber hoặc khách hàng."
                                : "Thông tin tham chiếu chưa đầy đủ. "
                                  + "Bạn vẫn có thể lọc theo UUID "
                                  + "của các đề xuất đã tải."
                );
    }

    private boolean hasBarber(
            String barberId
    ) {
        for (BarberResponse barber : barbers) {

            if (barber != null
                    && sameId(
                    barberId,
                    barber.getId()
            )) {

                return true;
            }
        }

        return false;
    }

    private boolean hasBranch(
            String branchId
    ) {
        for (BranchResponse branch : branches) {

            if (branch != null
                    && sameId(
                    branchId,
                    branch.getId()
            )) {

                return true;
            }
        }

        return false;
    }

    private boolean hasService(
            String serviceId
    ) {
        for (ServiceResponse service : services) {

            if (service != null
                    && sameId(
                    serviceId,
                    service.getId()
            )) {

                return true;
            }
        }

        return false;
    }

    private void showRequestDetail(
            @NonNull RescheduleResponse request
    ) {
        if (!canUseFilters()
                || loadingDetail
                || activeDialog != null) {

            return;
        }

        if (!AdminRescheduleRemoteRepository
                .isValidRequest(request)) {

            showDetailError(
                    "Thông tin đề xuất đổi lịch không hợp lệ."
            );

            return;
        }

        hideKeyboard();

        edtSearch.clearFocus();

        int version = ++requestVersion;

        loadingDetail = true;

        text(R.id.txtAdminRescheduleResultCount)
                .setText(
                        "Đang tải chi tiết đề xuất..."
                );

        updateControls();

        AdminRescheduleRemoteRepository.getRequestById(
                this,
                request.getId(),
                new AdminRescheduleRemoteRepository
                        .ResultCallback<RescheduleResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull RescheduleResponse latest
                    ) {
                        if (!canHandleResult(version)) {
                            return;
                        }

                        if (!sameId(
                                request.getId(),
                                latest.getId()
                        )) {

                            finishDetailError(
                                    "Dữ liệu đề xuất không khớp yêu cầu."
                            );

                            return;
                        }

                        replaceRequest(latest);

                        loadRelatedBookingForDetail(
                                version,
                                latest
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canHandleResult(version)) {
                            return;
                        }

                        finishDetailError(message);
                    }
                }
        );
    }

    private void replaceRequest(
            RescheduleResponse updated
    ) {
        for (int i = 0; i < allRequests.size(); i++) {

            if (sameId(
                    allRequests.get(i).getId(),
                    updated.getId()
            )) {

                allRequests.set(
                        i,
                        updated
                );

                sortRequests();

                return;
            }
        }

        allRequests.add(updated);

        sortRequests();
    }

    private void loadRelatedBookingForDetail(
            int version,
            RescheduleResponse request
    ) {
        AdminBookingRemoteRepository.getBookingById(
                this,
                request.getBookingId(),
                new AdminBookingRemoteRepository
                        .ResultCallback<BookingResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull BookingResponse booking
                    ) {
                        if (!canHandleResult(version)) {
                            return;
                        }

                        if (!sameId(
                                request.getBookingId(),
                                booking.getId()
                        )
                                || !sameId(
                                request.getCustomerId(),
                                booking.getCustomerId()
                        )
                                || !sameId(
                                request.getBarberId(),
                                booking.getBarberId()
                        )) {

                            finishRequestDetail(
                                    request,
                                    null,
                                    "Thông tin Booking liên quan "
                                            + "không khớp đề xuất."
                            );

                            return;
                        }

                        replaceBooking(booking);

                        finishRequestDetail(
                                request,
                                booking,
                                null
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canHandleResult(version)) {
                            return;
                        }

                        finishRequestDetail(
                                request,
                                null,
                                "Chưa thể tải Booking mới nhất: "
                                        + message
                        );
                    }
                }
        );
    }

    private void replaceBooking(
            BookingResponse updated
    ) {
        for (int i = 0; i < allBookings.size(); i++) {

            if (sameId(
                    allBookings.get(i).getId(),
                    updated.getId()
            )) {

                allBookings.set(
                        i,
                        updated
                );

                return;
            }
        }

        allBookings.add(updated);
    }

    private void finishRequestDetail(
            RescheduleResponse request,
            @Nullable BookingResponse booking,
            @Nullable String warning
    ) {
        loadingDetail = false;

        updateAdapterReferences();

        rebuildFilterOptions();

        updateStatistics();

        updateReferenceWarning();

        applyFilters();

        showDetailDialog(
                request,
                booking,
                warning
        );
    }

    private void showDetailDialog(
            RescheduleResponse request,
            @Nullable BookingResponse booking,
            @Nullable String warning
    ) {
        if (!ensureAdminSession()) {
            return;
        }

        StringBuilder detail =
                new StringBuilder();

        detail.append("Mã đề xuất:\n")
                .append(request.getId());

        detail.append("\n\nMã Booking:\n")
                .append(request.getBookingId());

        detail.append("\n\nTrạng thái đề xuất: ")
                .append(
                        AdminRescheduleMonitoringAdapter
                                .getStatusDisplayName(
                                        request.getStatus()
                                )
                );

        detail.append("\n")
                .append(
                        AdminRescheduleMonitoringAdapter
                                .getStatusDescription(
                                        request.getStatus()
                                )
                );

        detail.append("\n\nKhách hàng: ")
                .append(
                        requestAdapter.resolveCustomerName(
                                request.getCustomerId()
                        )
                );

        String phone =
                safeText(
                        requestAdapter.resolveCustomerPhone(
                                request.getCustomerId()
                        )
                );

        if (!phone.isEmpty()) {

            detail.append("\nSố điện thoại: ")
                    .append(phone);
        }

        detail.append("\nBarber: ")
                .append(
                        requestAdapter.resolveBarberName(
                                request.getBarberId()
                        )
                );

        if (booking != null) {

            detail.append("\nChi nhánh: ")
                    .append(
                            requestAdapter.resolveBranchName(
                                    booking.getBranchId()
                            )
                    );

            detail.append("\nDịch vụ: ")
                    .append(
                            requestAdapter.resolveServiceName(
                                    booking.getServiceId()
                            )
                    );
        }

        detail.append("\n\nLỊCH HẸN BAN ĐẦU\n")
                .append(
                        AdminRescheduleMonitoringAdapter
                                .formatOriginalDateTime(
                                        request
                                )
                );

        detail.append("\nThời lượng: ")
                .append(
                        AdminRescheduleMonitoringAdapter
                                .formatDuration(
                                        request
                                                .getOriginalDurationMinutes()
                                )
                );

        detail.append("\n\nLỊCH HẸN ĐỀ XUẤT\n")
                .append(
                        AdminRescheduleMonitoringAdapter
                                .formatProposedDateTime(
                                        request
                                )
                );

        detail.append("\nThời lượng: ")
                .append(
                        AdminRescheduleMonitoringAdapter
                                .formatDuration(
                                        request
                                                .getProposedDurationMinutes()
                                )
                );

        detail.append("\n\nLý do đổi lịch:\n")
                .append(
                        display(
                                request.getReason(),
                                "Không có lý do"
                        )
                );

        detail.append("\n\nTạo lúc: ")
                .append(
                        AdminRescheduleMonitoringAdapter
                                .formatDateTime(
                                        request.getCreatedTimestamp()
                                )
                );

        if (request.getDecidedTimestamp() != null) {

            detail.append(
                    request.isCancelled()
                            ? "\nHủy lúc: "
                            : "\nPhản hồi lúc: "
            ).append(
                    AdminRescheduleMonitoringAdapter
                            .formatDateTime(
                                    request.getDecidedTimestamp()
                            )
            );
        }

        String decidedBy =
                safeText(
                        request.getDecidedByUserId()
                );

        if (!decidedBy.isEmpty()) {

            detail.append("\nTài khoản xử lý:\n")
                    .append(decidedBy);

        } else if (request.isCancelled()) {

            detail.append(
                    "\nTài khoản xử lý: "
                            + "Không có thông tin"
            );
        }

        detail.append("\nCập nhật gần nhất: ")
                .append(
                        AdminRescheduleMonitoringAdapter
                                .formatDateTime(
                                        request.getUpdatedTimestamp()
                                )
                );

        if (booking != null) {

            detail.append("\n\nBOOKING HIỆN TẠI");

            detail.append("\nTrạng thái: ")
                    .append(
                            AdminBookingAdapter
                                    .getStatusDisplayName(
                                            booking.getStatus()
                                    )
                    );

            detail.append("\nThời gian: ")
                    .append(
                            AdminBookingAdapter
                                    .formatBookingDate(
                                            booking.getStartAt()
                                    )
                    )
                    .append(" · ")
                    .append(
                            AdminBookingAdapter
                                    .formatBookingTimeRange(
                                            booking.getStartAt(),
                                            booking.getEndAt()
                                    )
                    );

            detail.append("\nGhi chú Booking: ")
                    .append(
                            display(
                                    booking.getNote(),
                                    "Không có"
                            )
                    );

            detail.append("\nTổng tiền dịch vụ: ")
                    .append(
                            AdminBookingAdapter
                                    .formatCurrency(
                                            booking.getFinalPrice()
                                    )
                    );
        }

        if (warning != null) {

            detail.append("\n\nLưu ý:\n")
                    .append(warning);
        }

        detail.append(
                "\n\nTên khách hàng, Barber và các thông tin "
                        + "tham chiếu được lấy từ lần tải danh sách."
        );

        detail.append(
                "\n\nAdmin chỉ có quyền giám sát "
                        + "đề xuất đổi lịch."
        );

        AlertDialog dialog =
                new MaterialAlertDialogBuilder(this)
                        .setTitle(
                                "Chi tiết đề xuất đổi lịch"
                        )
                        .setMessage(
                                detail.toString()
                        )
                        .setNegativeButton(
                                "Đóng",
                                null
                        )
                        .setPositiveButton(
                                "Xem lịch hẹn",
                                (dismissed, which) -> {

                                    activeDialog = null;

                                    openRelatedBooking(
                                            request.getBookingId()
                                    );
                                }
                        )
                        .create();

        showTrackedDialog(dialog);
    }

    private void openRelatedBooking(
            String bookingId
    ) {
        if (!ensureAdminSession()) {
            return;
        }

        if (!RescheduleResponse.isValidUuid(
                bookingId
        )) {

            showDetailError(
                    "Mã lịch hẹn liên quan không hợp lệ."
            );

            return;
        }

        Intent intent =
                new Intent(
                        this,
                        AdminBookingDetailActivity.class
                );

        intent.putExtra(
                AdminBookingDetailActivity.EXTRA_BOOKING_CODE,
                bookingId
        );

        startActivity(intent);
    }

    private void finishDetailError(
            String message
    ) {
        loadingDetail = false;

        updateStatistics();

        applyFilters();

        showDetailError(message);
    }

    private void showDetailError(
            String message
    ) {
        if (!ensureAdminSession()
                || isFinishing()
                || isDestroyed()) {

            return;
        }

        AlertDialog dialog =
                new MaterialAlertDialogBuilder(this)
                        .setTitle(
                                "Không thể tải chi tiết"
                        )
                        .setMessage(
                                display(
                                        message,
                                        "Vui lòng thử lại."
                                )
                        )
                        .setPositiveButton(
                                "Đóng",
                                null
                        )
                        .create();

        showTrackedDialog(dialog);
    }

    private void showTrackedDialog(
            AlertDialog dialog
    ) {
        if (isFinishing()
                || isDestroyed()
                || activeDialog != null) {

            return;
        }

        activeDialog = dialog;

        dialog.setOnDismissListener(
                dismissed -> {

                    if (activeDialog == dialog) {

                        activeDialog = null;
                    }

                    if (initialized
                            && !isFinishing()
                            && !isDestroyed()) {

                        updateControls();
                    }
                }
        );

        dialog.show();

        updateControls();
    }

    private void showLoading(
            String message
    ) {
        contentState =
                ContentState.LOADING;

        text(R.id.txtAdminRescheduleLoadingMessage)
                .setText(message);

        text(R.id.txtAdminRescheduleResultCount)
                .setText(
                        "Đang tải dữ liệu..."
                );

        renderContentState();

        updateControls();
    }

    private void showLoadError(
            String message
    ) {
        loading = false;

        loadingReferences = false;

        loadingDetail = false;

        dataReady = false;

        remainingReferences = 0;

        allRequests.clear();

        requestAdapter.clearRequests();

        requestAdapter.clearReferenceData();

        clearStatistics();

        contentState =
                ContentState.ERROR;

        text(R.id.txtAdminRescheduleErrorMessage)
                .setText(
                        display(
                                message,
                                "Không thể tải danh sách đề xuất. "
                                        + "Vui lòng thử lại."
                        )
                );

        text(R.id.txtAdminRescheduleResultCount)
                .setText(
                        "Không thể tải dữ liệu"
                );

        renderContentState();

        updateControls();
    }

    private void renderContentState() {

        visible(
                R.id.layoutAdminRescheduleHeader,
                !advancedFiltersOpen
        );

        visible(
                R.id.layoutAdminRescheduleAdvancedFilters,
                advancedFiltersOpen
        );

        visible(
                R.id.recyclerAdminRescheduleRequests,
                !advancedFiltersOpen
                        && contentState
                        == ContentState.LIST
        );

        visible(
                R.id.layoutAdminRescheduleLoading,
                !advancedFiltersOpen
                        && contentState
                        == ContentState.LOADING
        );

        visible(
                R.id.layoutAdminRescheduleEmpty,
                !advancedFiltersOpen
                        && contentState
                        == ContentState.EMPTY
        );

        visible(
                R.id.layoutAdminRescheduleError,
                !advancedFiltersOpen
                        && contentState
                        == ContentState.ERROR
        );
    }

    private void updateControls() {

        boolean idle =
                !loading
                        && !loadingDetail
                        && !advancedFiltersOpen
                        && activeDialog == null;

        boolean filtersEnabled =
                idle && dataReady;

        edtSearch.setEnabled(filtersEnabled);

        actBranch.setEnabled(filtersEnabled);

        actStatus.setEnabled(filtersEnabled);

        enabled(
                R.id.btnAdminRescheduleAdvancedFilters,
                filtersEnabled
        );

        enabled(
                R.id.btnAdminRescheduleResetFilters,
                filtersEnabled && hasFilters()
        );

        enabled(
                R.id.btnAdminRescheduleRefresh,
                idle
        );

        enabled(
                R.id.btnAdminRescheduleRetry,
                idle
        );

        boolean advancedEnabled =
                advancedFiltersOpen
                        && dataReady
                        && !loading
                        && !loadingDetail;

        actBarber.setEnabled(
                advancedEnabled
        );

        actCustomer.setEnabled(
                advancedEnabled
        );

        enabled(
                R.id.btnAdminRescheduleApplyFilters,
                advancedEnabled
        );

        enabled(
                R.id.btnAdminRescheduleClearAdvancedFilters,
                advancedEnabled
        );

        enabled(
                R.id.btnAdminRescheduleCloseFilters,
                advancedFiltersOpen
        );

        visible(
                R.id.progressAdminRescheduleHeader,
                loading || loadingDetail
        );

        visible(
                R.id.progressAdminRescheduleReferences,
                loadingReferences
        );

        requestAdapter.setInteractionEnabled(
                filtersEnabled
        );
    }

    private boolean canUseFilters() {

        return dataReady
                && !loading
                && !loadingDetail
                && !advancedFiltersOpen
                && activeDialog == null
                && ensureAdminSession();
    }

    private void showFilterError(
            String message
    ) {
        text(R.id.txtAdminRescheduleFilterError)
                .setText(message);

        visible(
                R.id.txtAdminRescheduleFilterError,
                true
        );
    }

    private void hideFilterError() {

        text(R.id.txtAdminRescheduleFilterError)
                .setText("");

        visible(
                R.id.txtAdminRescheduleFilterError,
                false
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

        if (activeDialog != null) {

            activeDialog.dismiss();

            activeDialog = null;
        }

        if (requestAdapter != null) {

            requestAdapter.setInteractionEnabled(false);

            requestAdapter.clearRequests();

            requestAdapter.clearReferenceData();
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
                || !Objects.equals(
                screenSession.getGeneration(),
                state.getString(STATE_SESSION)
        )) {

            return;
        }

        selectedBranchId =
                key(
                        state.getString(STATE_BRANCH)
                );

        selectedBarberId =
                key(
                        state.getString(STATE_BARBER)
                );

        selectedCustomerId =
                key(
                        state.getString(STATE_CUSTOMER)
                );

        selectedStatus =
                safeText(
                        state.getString(STATE_STATUS)
                );

        searchQuery =
                safeText(
                        state.getString(STATE_QUERY)
                );

        if (!selectedStatus.isEmpty()
                && !AdminRescheduleRemoteRepository
                .isValidStatus(selectedStatus)) {

            selectedStatus = "";
        }

        if (!RescheduleResponse.isValidUuid(
                selectedBranchId
        )) {

            selectedBranchId = "";
        }

        if (!RescheduleResponse.isValidUuid(
                selectedBarberId
        )) {

            selectedBarberId = "";
        }

        if (!RescheduleResponse.isValidUuid(
                selectedCustomerId
        )) {

            selectedCustomerId = "";
        }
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

    private void cancelCustomerRequest() {

        if (customerPageCall != null) {

            customerPageCall.cancel();

            customerPageCall = null;
        }
    }

    private void closeErrorBody(
            Response<?> response
    ) {
        ResponseBody body =
                response.errorBody();

        if (body != null) {

            body.close();
        }
    }

    private String shortId(
            String id
    ) {
        return id.length() > 8
                ? id.substring(0, 8)
                : id;
    }

    private boolean sameId(
            @Nullable String first,
            @Nullable String second
    ) {
        return !key(first).isEmpty()
                && key(first).equals(
                key(second)
        );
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

    private TextView text(
            int resourceId
    ) {
        return findViewById(resourceId);
    }

    private void enabled(
            int resourceId,
            boolean enabled
    ) {
        findViewById(resourceId)
                .setEnabled(enabled);
    }

    private void visible(
            int resourceId,
            boolean visible
    ) {
        findViewById(resourceId)
                .setVisibility(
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
                STATE_BRANCH,
                selectedBranchId
        );

        outState.putString(
                STATE_STATUS,
                selectedStatus
        );

        outState.putString(
                STATE_BARBER,
                selectedBarberId
        );

        outState.putString(
                STATE_CUSTOMER,
                selectedCustomerId
        );

        outState.putString(
                STATE_QUERY,
                searchQuery
        );
    }

    @Override
    protected void onDestroy() {

        ++requestVersion;

        initialized = false;

        cancelCustomerRequest();

        if (activeDialog != null) {

            activeDialog.dismiss();

            activeDialog = null;
        }

        if (recyclerRequests != null) {

            recyclerRequests.setAdapter(null);
        }

        super.onDestroy();
    }
}