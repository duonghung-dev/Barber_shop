
package com.example.barber_shop.ui.admin.barber;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.ArrayAdapter;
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
import com.example.barber_shop.data.remote.dto.response.BarberResponse;
import com.example.barber_shop.data.remote.dto.response.BranchResponse;
import com.example.barber_shop.data.remote.dto.response.ServiceResponse;
import com.example.barber_shop.data.repository.AdminBarberRemoteRepository;
import com.example.barber_shop.data.repository.AdminBranchRemoteRepository;
import com.example.barber_shop.data.repository.AdminServiceRemoteRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class AdminBarberListActivity
        extends AppCompatActivity {

    private static final long SEARCH_DELAY = 350L;

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private static final String STATE_SEARCH =
            "state_admin_barber_search";

    private static final String STATE_BRANCH_ID =
            "state_selected_admin_barber_branch_id";

    private static final String STATE_SERVICE_ID =
            "state_selected_admin_barber_service_id";

    private static final String STATE_STATUS =
            "state_selected_admin_barber_status";

    private static final String STATE_SESSION =
            "state_admin_barber_session";

    private MaterialToolbar toolbarAdminBarberList;

    private TextInputEditText edtAdminBarberSearch;

    private MaterialAutoCompleteTextView
            actAdminBarberBranchFilter;

    private MaterialAutoCompleteTextView
            actAdminBarberServiceFilter;

    private ChipGroup chipGroupAdminBarberStatus;

    private TextView txtAdminBarberResultCount;

    private ProgressBar progressAdminBarberHeader;

    private RecyclerView recyclerAdminBarbers;

    private View layoutAdminBarberLoading;
    private View layoutAdminBarberUnavailable;
    private View layoutAdminBarberEmpty;
    private View layoutAdminBarberError;
    private View layoutAdminBarberFilterError;

    private TextView txtAdminBarberEmptyTitle;
    private TextView txtAdminBarberEmptyMessage;
    private TextView txtAdminBarberErrorMessage;
    private TextView txtAdminBarberFilterError;

    private View btnAdminBarberRetry;
    private View btnAdminBarberFilterRetry;
    private View btnAdminAddBarber;

    private AdminBarberAdapter barberAdapter;

    private SessionManager sessionManager;

    private SessionManager.SessionSnapshot screenSession;

    private final Handler searchHandler =
            new Handler(Looper.getMainLooper());

    private final Runnable searchRunnable =
            this::loadBarbers;

    private final List<FilterOption> branchOptions =
            new ArrayList<>();

    private final List<FilterOption> serviceOptions =
            new ArrayList<>();

    private String selectedBranchId = "";

    private String selectedServiceId = "";

    @Nullable
    private String branchFilterError;

    @Nullable
    private String serviceFilterError;

    private boolean isScreenActive;

    private boolean isRedirectingToLogin;

    private boolean isUpdatingFilters;

    private boolean isLoadingBranches;

    private boolean isLoadingServices;

    private int barberRequestVersion;

    private int filterRequestVersion;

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

        if (!hasValidAdminSession()) {

            openLogin();

            return;
        }

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_admin_barber_list
        );

        setupWindowInsets();

        initViews();

        setupRecyclerView();

        restoreFilters(savedInstanceState);

        setupFilterViews();

        setupListeners();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (isFinishing()
                || isDestroyed()
                || isRedirectingToLogin) {

            return;
        }

        if (!ensureAdminSession()) {

            return;
        }

        isScreenActive = true;

        loadFilters();

        loadBarbers();
    }

    @Override
    protected void onPause() {

        isScreenActive = false;

        searchHandler.removeCallbacks(
                searchRunnable
        );

        ++barberRequestVersion;

        ++filterRequestVersion;

        super.onPause();
    }

    private void setupWindowInsets() {

        View root = findViewById(
                R.id.adminBarberListRoot
        );

        int initialLeft =
                root.getPaddingLeft();

        int initialTop =
                root.getPaddingTop();

        int initialRight =
                root.getPaddingRight();

        int initialBottom =
                root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (view, windowInsets) -> {

                    Insets insets =
                            windowInsets.getInsets(
                                    WindowInsetsCompat
                                            .Type.systemBars()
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

        toolbarAdminBarberList = findViewById(
                R.id.toolbarAdminBarberList
        );

        edtAdminBarberSearch = findViewById(
                R.id.edtAdminBarberSearch
        );

        actAdminBarberBranchFilter = findViewById(
                R.id.actAdminBarberBranchFilter
        );

        actAdminBarberServiceFilter = findViewById(
                R.id.actAdminBarberServiceFilter
        );

        chipGroupAdminBarberStatus = findViewById(
                R.id.chipGroupAdminBarberStatus
        );

        txtAdminBarberResultCount = findViewById(
                R.id.txtAdminBarberResultCount
        );

        progressAdminBarberHeader = findViewById(
                R.id.progressAdminBarberHeader
        );

        recyclerAdminBarbers = findViewById(
                R.id.recyclerAdminBarbers
        );

        layoutAdminBarberLoading = findViewById(
                R.id.layoutAdminBarberLoading
        );

        layoutAdminBarberUnavailable = findViewById(
                R.id.layoutAdminBarberUnavailable
        );

        layoutAdminBarberEmpty = findViewById(
                R.id.layoutAdminBarberEmpty
        );

        layoutAdminBarberError = findViewById(
                R.id.layoutAdminBarberError
        );

        layoutAdminBarberFilterError = findViewById(
                R.id.layoutAdminBarberFilterError
        );

        txtAdminBarberEmptyTitle = findViewById(
                R.id.txtAdminBarberEmptyTitle
        );

        txtAdminBarberEmptyMessage = findViewById(
                R.id.txtAdminBarberEmptyMessage
        );

        txtAdminBarberErrorMessage = findViewById(
                R.id.txtAdminBarberErrorMessage
        );

        txtAdminBarberFilterError = findViewById(
                R.id.txtAdminBarberFilterError
        );

        btnAdminBarberRetry = findViewById(
                R.id.btnAdminBarberRetry
        );

        btnAdminBarberFilterRetry = findViewById(
                R.id.btnAdminBarberFilterRetry
        );

        btnAdminAddBarber = findViewById(
                R.id.btnAdminAddBarber
        );

        edtAdminBarberSearch.setSaveEnabled(false);

        actAdminBarberBranchFilter.setSaveEnabled(false);

        actAdminBarberServiceFilter.setSaveEnabled(false);

        chipGroupAdminBarberStatus.setSaveEnabled(false);

        findViewById(
                R.id.chipAdminBarberAll
        ).setSaveEnabled(false);

        findViewById(
                R.id.chipAdminBarberActive
        ).setSaveEnabled(false);

        findViewById(
                R.id.chipAdminBarberInactive
        ).setSaveEnabled(false);
    }

    private void setupRecyclerView() {

        barberAdapter =
                new AdminBarberAdapter(
                        this::openBarberDetail
                );

        recyclerAdminBarbers.setLayoutManager(
                new LinearLayoutManager(this)
        );

        recyclerAdminBarbers.setHasFixedSize(
                false
        );

        recyclerAdminBarbers.setAdapter(
                barberAdapter
        );
    }

    private void restoreFilters(
            @Nullable Bundle savedInstanceState
    ) {
        if (savedInstanceState == null
                || screenSession == null) {

            return;
        }

        String savedSession =
                savedInstanceState.getString(
                        STATE_SESSION
                );

        if (!screenSession.getGeneration()
                .equals(savedSession)) {

            return;
        }

        selectedBranchId =
                safeText(
                        savedInstanceState.getString(
                                STATE_BRANCH_ID
                        )
                );

        selectedServiceId =
                safeText(
                        savedInstanceState.getString(
                                STATE_SERVICE_ID
                        )
                );

        edtAdminBarberSearch.setText(
                savedInstanceState.getString(
                        STATE_SEARCH,
                        ""
                )
        );

        int selectedStatus =
                savedInstanceState.getInt(
                        STATE_STATUS,
                        R.id.chipAdminBarberAll
                );

        if (selectedStatus != R.id.chipAdminBarberActive
                && selectedStatus
                != R.id.chipAdminBarberInactive) {

            selectedStatus =
                    R.id.chipAdminBarberAll;
        }

        chipGroupAdminBarberStatus.check(
                selectedStatus
        );
    }

    private void setupFilterViews() {

        actAdminBarberBranchFilter.setKeyListener(
                null
        );

        actAdminBarberServiceFilter.setKeyListener(
                null
        );

        branchOptions.add(
                new FilterOption(
                        "",
                        "Tất cả chi nhánh"
                )
        );

        serviceOptions.add(
                new FilterOption(
                        "",
                        "Tất cả dịch vụ"
                )
        );

        if (!selectedBranchId.isEmpty()) {

            branchOptions.add(
                    new FilterOption(
                            selectedBranchId,
                            "Chi nhánh đã chọn"
                    )
            );
        }

        if (!selectedServiceId.isEmpty()) {

            serviceOptions.add(
                    new FilterOption(
                            selectedServiceId,
                            "Dịch vụ đã chọn"
                    )
            );
        }

        applyDropdown(
                actAdminBarberBranchFilter,
                branchOptions,
                selectedBranchId
        );

        applyDropdown(
                actAdminBarberServiceFilter,
                serviceOptions,
                selectedServiceId
        );

        actAdminBarberBranchFilter.setEnabled(false);

        actAdminBarberServiceFilter.setEnabled(false);

        actAdminBarberBranchFilter.setOnItemClickListener(
                (parent, view, position, id) -> {

                    Object item =
                            parent.getItemAtPosition(position);

                    if (isUpdatingFilters
                            || !(item instanceof FilterOption)) {

                        return;
                    }

                    FilterOption option =
                            (FilterOption) item;

                    selectedBranchId =
                            option.id;

                    if (isScreenActive) {

                        loadBarbers();
                    }
                }
        );

        actAdminBarberServiceFilter.setOnItemClickListener(
                (parent, view, position, id) -> {

                    Object item =
                            parent.getItemAtPosition(position);

                    if (isUpdatingFilters
                            || !(item instanceof FilterOption)) {

                        return;
                    }

                    FilterOption option =
                            (FilterOption) item;

                    selectedServiceId =
                            option.id;

                    if (isScreenActive) {

                        loadBarbers();
                    }
                }
        );
    }

    private void setupListeners() {

        toolbarAdminBarberList
                .setNavigationOnClickListener(
                        view -> getOnBackPressedDispatcher()
                                .onBackPressed()
                );

        edtAdminBarberSearch.addTextChangedListener(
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
                        scheduleSearch();
                    }

                    @Override
                    public void afterTextChanged(
                            Editable editable
                    ) {
                    }
                }
        );

        chipGroupAdminBarberStatus
                .setOnCheckedStateChangeListener(
                        (group, checkedIds) -> {

                            if (isScreenActive
                                    && !isUpdatingFilters) {

                                loadBarbers();
                            }
                        }
                );

        btnAdminBarberRetry.setOnClickListener(
                view -> loadBarbers()
        );

        btnAdminBarberFilterRetry.setOnClickListener(
                view -> loadFilters()
        );

        btnAdminAddBarber.setOnClickListener(
                view -> openAddBarber()
        );
    }

    private void loadFilters() {

        if (!isScreenActive
                || !ensureAdminSession()) {

            return;
        }

        int version =
                ++filterRequestVersion;

        isLoadingBranches = true;

        isLoadingServices = true;

        branchFilterError = null;

        serviceFilterError = null;

        actAdminBarberBranchFilter.setEnabled(
                false
        );

        actAdminBarberServiceFilter.setEnabled(
                false
        );

        updateFilterErrorState();

        AdminBranchRemoteRepository.getBranches(
                this,
                null,
                AdminBranchRemoteRepository.STATUS_ALL,
                new AdminBranchRemoteRepository
                        .ResultCallback<List<BranchResponse>>() {

                    @Override
                    public void onSuccess(
                            @NonNull List<BranchResponse> branches
                    ) {
                        if (!canHandleFilterResult(version)) {

                            return;
                        }

                        isLoadingBranches = false;

                        branchFilterError = null;

                        barberAdapter.updateBranches(
                                branches
                        );

                        updateBranchFilterOptions(
                                branches
                        );

                        actAdminBarberBranchFilter
                                .setEnabled(true);

                        updateFilterErrorState();
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canHandleFilterResult(version)) {

                            return;
                        }

                        isLoadingBranches = false;

                        branchFilterError =
                                "Chi nhánh: " + message;

                        actAdminBarberBranchFilter.setEnabled(
                                branchOptions.size() > 1
                        );

                        updateFilterErrorState();
                    }
                }
        );

        AdminServiceRemoteRepository.getAllServices(
                this,
                new AdminServiceRemoteRepository
                        .ResultCallback<List<ServiceResponse>>() {

                    @Override
                    public void onSuccess(
                            @NonNull List<ServiceResponse> services
                    ) {
                        if (!canHandleFilterResult(version)) {

                            return;
                        }

                        isLoadingServices = false;

                        serviceFilterError = null;

                        updateServiceFilterOptions(
                                services
                        );

                        actAdminBarberServiceFilter
                                .setEnabled(true);

                        updateFilterErrorState();
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canHandleFilterResult(version)) {

                            return;
                        }

                        isLoadingServices = false;

                        serviceFilterError =
                                "Dịch vụ: " + message;

                        actAdminBarberServiceFilter.setEnabled(
                                serviceOptions.size() > 1
                        );

                        updateFilterErrorState();
                    }
                }
        );
    }

    private void updateBranchFilterOptions(
            @NonNull List<BranchResponse> branches
    ) {
        branchOptions.clear();

        branchOptions.add(
                new FilterOption(
                        "",
                        "Tất cả chi nhánh"
                )
        );

        for (BranchResponse branch : branches) {

            if (branch == null
                    || safeText(branch.getId()).isEmpty()) {

                continue;
            }

            String branchId =
                    safeText(branch.getId());

            String label =
                    safeText(branch.getName());

            if (label.isEmpty()) {

                label = "Chi nhánh: " + branchId;
            }

            if (!branch.isActive()) {

                label += " (Ngừng hoạt động)";
            }

            branchOptions.add(
                    new FilterOption(
                            branchId,
                            label
                    )
            );
        }

        String previousSelection =
                selectedBranchId;

        if (!containsOption(
                branchOptions,
                selectedBranchId
        )) {

            selectedBranchId = "";
        }

        applyDropdown(
                actAdminBarberBranchFilter,
                branchOptions,
                selectedBranchId
        );

        if (!previousSelection.equalsIgnoreCase(
                selectedBranchId
        )) {

            loadBarbers();
        }
    }

    private void updateServiceFilterOptions(
            @NonNull List<ServiceResponse> services
    ) {
        serviceOptions.clear();

        serviceOptions.add(
                new FilterOption(
                        "",
                        "Tất cả dịch vụ"
                )
        );

        for (ServiceResponse service : services) {

            if (service == null
                    || safeText(service.getId()).isEmpty()) {

                continue;
            }

            String serviceId =
                    safeText(service.getId());

            String label =
                    safeText(service.getName());

            if (label.isEmpty()) {

                label = "Dịch vụ: " + serviceId;
            }

            if ("INACTIVE".equalsIgnoreCase(
                    service.getStatus()
            )) {

                label += " (Ngừng hoạt động)";
            }

            serviceOptions.add(
                    new FilterOption(
                            serviceId,
                            label
                    )
            );
        }

        String previousSelection =
                selectedServiceId;

        if (!containsOption(
                serviceOptions,
                selectedServiceId
        )) {

            selectedServiceId = "";
        }

        applyDropdown(
                actAdminBarberServiceFilter,
                serviceOptions,
                selectedServiceId
        );

        if (!previousSelection.equalsIgnoreCase(
                selectedServiceId
        )) {

            loadBarbers();
        }
    }

    private void applyDropdown(
            @NonNull MaterialAutoCompleteTextView dropdown,
            @NonNull List<FilterOption> options,
            @NonNull String selectedId
    ) {
        isUpdatingFilters = true;

        try {

            ArrayAdapter<FilterOption> adapter =
                    new ArrayAdapter<>(
                            this,
                            android.R.layout.simple_dropdown_item_1line,
                            new ArrayList<>(options)
                    );

            dropdown.setAdapter(adapter);

            FilterOption selectedOption =
                    findOption(
                            options,
                            selectedId
                    );

            if (selectedOption == null
                    && !options.isEmpty()) {

                selectedOption =
                        options.get(0);
            }

            dropdown.setText(
                    selectedOption == null
                            ? ""
                            : selectedOption.label,
                    false
            );

        } finally {

            isUpdatingFilters = false;
        }
    }

    @Nullable
    private FilterOption findOption(
            @NonNull List<FilterOption> options,
            @NonNull String selectedId
    ) {
        for (FilterOption option : options) {

            if (option.id.equalsIgnoreCase(selectedId)) {

                return option;
            }
        }

        return null;
    }

    private boolean containsOption(
            @NonNull List<FilterOption> options,
            @NonNull String selectedId
    ) {
        return findOption(
                options,
                selectedId
        ) != null;
    }

    private void updateFilterErrorState() {

        StringBuilder errorMessage =
                new StringBuilder();

        if (branchFilterError != null) {

            errorMessage.append(
                    branchFilterError
            );
        }

        if (serviceFilterError != null) {

            if (errorMessage.length() > 0) {

                errorMessage.append("\n");
            }

            errorMessage.append(
                    serviceFilterError
            );
        }

        boolean hasError =
                errorMessage.length() > 0;

        txtAdminBarberFilterError.setText(
                errorMessage.toString()
        );

        layoutAdminBarberFilterError.setVisibility(
                hasError
                        ? View.VISIBLE
                        : View.GONE
        );

        btnAdminBarberFilterRetry.setEnabled(
                !isLoadingBranches
                        && !isLoadingServices
        );
    }

    private void scheduleSearch() {

        if (!isScreenActive
                || isRedirectingToLogin
                || isFinishing()
                || isDestroyed()) {

            return;
        }

        searchHandler.removeCallbacks(
                searchRunnable
        );

        ++barberRequestVersion;

        txtAdminBarberResultCount.setText(
                "Đang tìm kiếm Barber..."
        );

        barberAdapter.clearBarbers();

        showContentState(
                ContentState.LOADING
        );

        searchHandler.postDelayed(
                searchRunnable,
                SEARCH_DELAY
        );
    }

    private void loadBarbers() {

        searchHandler.removeCallbacks(
                searchRunnable
        );

        if (!isScreenActive
                || isFinishing()
                || isDestroyed()) {

            return;
        }

        if (!ensureAdminSession()) {

            return;
        }

        int version =
                ++barberRequestVersion;

        String search =
                getSearchQuery();

        String branchId =
                selectedBranchId.isEmpty()
                        ? null
                        : selectedBranchId;

        String serviceId =
                selectedServiceId.isEmpty()
                        ? null
                        : selectedServiceId;

        String status =
                getSelectedStatus();

        txtAdminBarberResultCount.setText(
                "Đang tải danh sách Barber..."
        );

        barberAdapter.clearBarbers();

        showContentState(
                ContentState.LOADING
        );

        AdminBarberRemoteRepository.getBarbers(
                this,
                search,
                branchId,
                serviceId,
                status,
                new AdminBarberRemoteRepository
                        .ResultCallback<List<BarberResponse>>() {

                    @Override
                    public void onSuccess(
                            @NonNull List<BarberResponse> barbers
                    ) {
                        if (!canHandleBarberResult(version)) {

                            return;
                        }

                        handleLoadSuccess(
                                barbers,
                                search,
                                branchId,
                                serviceId,
                                status
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canHandleBarberResult(version)) {

                            return;
                        }

                        handleLoadError(message);
                    }
                }
        );
    }

    @Nullable
    private String getSearchQuery() {

        String query =
                safeText(
                        edtAdminBarberSearch.getText() == null
                                ? null
                                : edtAdminBarberSearch
                                .getText()
                                .toString()
                );

        return query.isEmpty()
                ? null
                : query;
    }

    @NonNull
    private String getSelectedStatus() {

        int checkedId =
                chipGroupAdminBarberStatus
                        .getCheckedChipId();

        if (checkedId == R.id.chipAdminBarberActive) {

            return AdminBarberRemoteRepository
                    .STATUS_ACTIVE;
        }

        if (checkedId == R.id.chipAdminBarberInactive) {

            return AdminBarberRemoteRepository
                    .STATUS_INACTIVE;
        }

        return AdminBarberRemoteRepository
                .STATUS_ALL;
    }

    private void handleLoadSuccess(
            @NonNull List<BarberResponse> barbers,
            @Nullable String search,
            @Nullable String branchId,
            @Nullable String serviceId,
            @NonNull String status
    ) {
        barberAdapter.updateBarbers(
                barbers
        );

        String formattedCount =
                NumberFormat
                        .getIntegerInstance(
                                VIETNAM_LOCALE
                        )
                        .format(barbers.size());

        txtAdminBarberResultCount.setText(
                formattedCount + " Barber"
        );

        if (barbers.isEmpty()) {

            showEmptyState(
                    search,
                    branchId,
                    serviceId,
                    status
            );

            return;
        }

        showContentState(
                ContentState.LIST
        );
    }

    private void showEmptyState(
            @Nullable String search,
            @Nullable String branchId,
            @Nullable String serviceId,
            @NonNull String status
    ) {
        boolean hasFilter =
                !safeText(search).isEmpty()
                        || !safeText(branchId).isEmpty()
                        || !safeText(serviceId).isEmpty()
                        || !AdminBarberRemoteRepository
                        .STATUS_ALL.equals(status);

        if (hasFilter) {

            txtAdminBarberEmptyTitle.setText(
                    "Không tìm thấy Barber"
            );

            txtAdminBarberEmptyMessage.setText(
                    "Không có Barber phù hợp với từ khóa "
                            + "hoặc bộ lọc hiện tại."
            );

        } else {

            txtAdminBarberEmptyTitle.setText(
                    "Chưa có Barber nào"
            );

            txtAdminBarberEmptyMessage.setText(
                    "Bạn có thể thêm hồ sơ Barber mới "
                            + "bằng nút Thêm Barber bên dưới."
            );
        }

        showContentState(
                ContentState.EMPTY
        );
    }

    private void handleLoadError(
            @Nullable String message
    ) {
        barberAdapter.clearBarbers();

        txtAdminBarberResultCount.setText(
                "Không thể tải danh sách Barber"
        );

        String errorMessage =
                safeText(message);

        if (errorMessage.isEmpty()) {

            errorMessage =
                    "Không thể tải dữ liệu Barber. "
                            + "Vui lòng kiểm tra kết nối "
                            + "và thử lại.";
        }

        txtAdminBarberErrorMessage.setText(
                errorMessage
        );

        showContentState(
                ContentState.ERROR
        );
    }

    private void showContentState(
            @NonNull ContentState state
    ) {
        boolean isLoading =
                state == ContentState.LOADING;

        boolean isList =
                state == ContentState.LIST;

        boolean isEmpty =
                state == ContentState.EMPTY;

        boolean isError =
                state == ContentState.ERROR;

        progressAdminBarberHeader.setVisibility(
                isLoading
                        ? View.VISIBLE
                        : View.GONE
        );

        recyclerAdminBarbers.setVisibility(
                isList
                        ? View.VISIBLE
                        : View.GONE
        );

        layoutAdminBarberLoading.setVisibility(
                isLoading
                        ? View.VISIBLE
                        : View.GONE
        );

        layoutAdminBarberUnavailable.setVisibility(
                View.GONE
        );

        layoutAdminBarberEmpty.setVisibility(
                isEmpty
                        ? View.VISIBLE
                        : View.GONE
        );

        layoutAdminBarberError.setVisibility(
                isError
                        ? View.VISIBLE
                        : View.GONE
        );

        btnAdminBarberRetry.setEnabled(
                !isLoading
        );
    }

    private boolean canHandleBarberResult(
            int version
    ) {
        return version == barberRequestVersion
                && canHandleScreenResult();
    }

    private boolean canHandleFilterResult(
            int version
    ) {
        return version == filterRequestVersion
                && canHandleScreenResult();
    }

    private boolean canHandleScreenResult() {

        if (!isScreenActive
                || isFinishing()
                || isDestroyed()
                || isRedirectingToLogin) {

            return false;
        }

        return ensureAdminSession();
    }

    private void openBarberDetail(
            @NonNull BarberResponse barber
    ) {
        if (!ensureAdminSession()) {

            return;
        }

        String barberId =
                safeText(barber.getId());

        if (barberId.isEmpty()) {

            Toast.makeText(
                    this,
                    "Không tìm thấy thông tin Barber.",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        Intent intent =
                new Intent(
                        this,
                        AdminBarberDetailActivity.class
                );

        intent.putExtra(
                AdminBarberDetailActivity.EXTRA_BARBER_ID,
                barberId
        );

        startActivity(intent);
    }

    private void openAddBarber() {

        if (!ensureAdminSession()) {

            return;
        }

        Intent intent =
                new Intent(
                        this,
                        AdminBarberFormActivity.class
                );

        startActivity(intent);
    }

    private boolean hasValidAdminSession() {

        return sessionManager != null
                && screenSession != null
                && screenSession.isAuthenticated()
                && SessionManager.ROLE_ADMIN.equals(
                screenSession.getUserRole()
        )
                && sessionManager.isAdmin()
                && sessionManager.hasAuthenticatedSession()
                && sessionManager.isCurrentSession(
                screenSession
        )
                && !safeText(
                sessionManager.getUserId()
        ).isEmpty();
    }

    private boolean ensureAdminSession() {

        if (hasValidAdminSession()) {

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

        ++barberRequestVersion;

        ++filterRequestVersion;

        searchHandler.removeCallbacks(
                searchRunnable
        );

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

    @NonNull
    private String safeText(
            @Nullable String value
    ) {
        return value == null
                ? ""
                : value.trim();
    }

    @Override
    protected void onSaveInstanceState(
            @NonNull Bundle outState
    ) {
        super.onSaveInstanceState(outState);

        if (edtAdminBarberSearch == null
                || screenSession == null
                || !hasValidAdminSession()) {

            return;
        }

        outState.putString(
                STATE_SESSION,
                screenSession.getGeneration()
        );

        outState.putString(
                STATE_SEARCH,
                getSearchQuery()
        );

        outState.putString(
                STATE_BRANCH_ID,
                selectedBranchId
        );

        outState.putString(
                STATE_SERVICE_ID,
                selectedServiceId
        );

        outState.putInt(
                STATE_STATUS,
                chipGroupAdminBarberStatus
                        .getCheckedChipId()
        );
    }

    @Override
    protected void onDestroy() {

        isScreenActive = false;

        ++barberRequestVersion;

        ++filterRequestVersion;

        searchHandler.removeCallbacksAndMessages(
                null
        );

        if (recyclerAdminBarbers != null) {

            recyclerAdminBarbers.setAdapter(null);
        }

        super.onDestroy();
    }
}
