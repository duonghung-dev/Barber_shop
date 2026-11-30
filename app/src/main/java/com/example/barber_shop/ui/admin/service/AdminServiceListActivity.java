
package com.example.barber_shop.ui.admin.service;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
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
import com.example.barber_shop.data.model.SalonService;
import com.example.barber_shop.data.repository.ServiceRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AdminServiceListActivity extends AppCompatActivity {

    private static final String TAG =
            "AdminServiceListActivity";

    private static final String STATE_SELECTED_CATEGORY =
            "state_selected_admin_service_category";

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private MaterialToolbar toolbarAdminServiceList;

    private TextInputEditText edtAdminServiceSearch;

    private MaterialAutoCompleteTextView actAdminServiceCategoryFilter;

    private ChipGroup chipGroupAdminServiceStatus;

    private TextView txtAdminServiceResultCount;

    private ProgressBar progressAdminServiceHeader;

    private RecyclerView recyclerAdminServices;

    private View layoutAdminServiceLoading;
    private View layoutAdminServiceUnavailable;
    private View layoutAdminServiceEmpty;
    private View layoutAdminServiceError;

    private TextView txtAdminServiceEmptyTitle;
    private TextView txtAdminServiceEmptyMessage;
    private TextView txtAdminServiceErrorMessage;

    private View btnAdminServiceRetry;
    private View btnAdminAddService;

    private AdminServiceAdapter serviceAdapter;

    private SessionManager sessionManager;

    private final ExecutorService serviceExecutor =
            Executors.newSingleThreadExecutor();

    private final List<SalonService> allServices =
            new ArrayList<>();

    private final List<CategoryOption> categoryOptions =
            new ArrayList<>();

    private String selectedCategory = "";

    private boolean isDataReady = false;
    private boolean isRedirectingToLogin = false;

    private int loadRequestVersion = 0;

    private enum ContentState {
        LOADING,
        LIST,
        EMPTY,
        ERROR
    }

    private static final class CategoryOption {

        private final String category;
        private final String label;

        private CategoryOption(
                @NonNull String category,
                @NonNull String label
        ) {
            this.category = category;
            this.label = label;
        }
    }

    @Override
    protected void onCreate(
            @Nullable Bundle savedInstanceState
    ) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);

        if (!hasValidAdminSession()) {
            openLogin();
            return;
        }

        if (savedInstanceState != null) {
            selectedCategory =
                    savedInstanceState.getString(
                            STATE_SELECTED_CATEGORY,
                            ""
                    );
        }

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_admin_service_list
        );

        setupWindowInsets();
        initViews();
        setupRecyclerView();
        setupCategoryFilter();
        setupListeners();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (isFinishing() || isRedirectingToLogin) {
            return;
        }

        if (!ensureAdminSession()) {
            return;
        }

        loadServices();
    }

    private void setupWindowInsets() {
        View root = findViewById(
                R.id.adminServiceListRoot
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
        toolbarAdminServiceList = findViewById(
                R.id.toolbarAdminServiceList
        );

        edtAdminServiceSearch = findViewById(
                R.id.edtAdminServiceSearch
        );

        actAdminServiceCategoryFilter = findViewById(
                R.id.actAdminServiceCategoryFilter
        );

        chipGroupAdminServiceStatus = findViewById(
                R.id.chipGroupAdminServiceStatus
        );

        txtAdminServiceResultCount = findViewById(
                R.id.txtAdminServiceResultCount
        );

        progressAdminServiceHeader = findViewById(
                R.id.progressAdminServiceHeader
        );

        recyclerAdminServices = findViewById(
                R.id.recyclerAdminServices
        );

        layoutAdminServiceLoading = findViewById(
                R.id.layoutAdminServiceLoading
        );

        layoutAdminServiceUnavailable = findViewById(
                R.id.layoutAdminServiceUnavailable
        );

        layoutAdminServiceEmpty = findViewById(
                R.id.layoutAdminServiceEmpty
        );

        layoutAdminServiceError = findViewById(
                R.id.layoutAdminServiceError
        );

        txtAdminServiceEmptyTitle = findViewById(
                R.id.txtAdminServiceEmptyTitle
        );

        txtAdminServiceEmptyMessage = findViewById(
                R.id.txtAdminServiceEmptyMessage
        );

        txtAdminServiceErrorMessage = findViewById(
                R.id.txtAdminServiceErrorMessage
        );

        btnAdminServiceRetry = findViewById(
                R.id.btnAdminServiceRetry
        );

        btnAdminAddService = findViewById(
                R.id.btnAdminAddService
        );
    }

    private void setupRecyclerView() {
        serviceAdapter = new AdminServiceAdapter(
                this::openServiceDetail
        );

        recyclerAdminServices.setLayoutManager(
                new LinearLayoutManager(this)
        );

        recyclerAdminServices.setHasFixedSize(false);

        recyclerAdminServices.setAdapter(
                serviceAdapter
        );
    }

    private void setupCategoryFilter() {
        updateCategoryFilterOptions(
                new ArrayList<>()
        );

        actAdminServiceCategoryFilter.setOnItemClickListener(
                (parent, view, position, id) -> {

                    if (position < 0
                            || position >= categoryOptions.size()) {
                        return;
                    }

                    selectedCategory =
                            categoryOptions.get(position).category;

                    if (isDataReady) {
                        applyFilters();
                    }
                }
        );
    }

    private void updateCategoryFilterOptions(
            @NonNull List<SalonService> services
    ) {
        List<String> categories =
                new ArrayList<>();

        for (SalonService service : services) {
            if (service == null) {
                continue;
            }

            String category = service.getCategory();

            if (category == null
                    || category.trim().isEmpty()) {
                continue;
            }

            String normalizedCategory =
                    category.trim();

            boolean alreadyExists = false;

            for (String existingCategory : categories) {
                if (existingCategory.equalsIgnoreCase(
                        normalizedCategory
                )) {
                    alreadyExists = true;
                    break;
                }
            }

            if (!alreadyExists) {
                categories.add(normalizedCategory);
            }
        }

        Collections.sort(
                categories,
                String.CASE_INSENSITIVE_ORDER
        );

        categoryOptions.clear();

        categoryOptions.add(
                new CategoryOption(
                        "",
                        "Tất cả danh mục"
                )
        );

        for (String category : categories) {
            categoryOptions.add(
                    new CategoryOption(
                            category,
                            category
                    )
            );
        }

        List<String> labels =
                new ArrayList<>();

        String selectedLabel =
                "Tất cả danh mục";

        boolean selectedCategoryExists =
                selectedCategory.isEmpty();

        for (CategoryOption option : categoryOptions) {
            labels.add(option.label);

            if (!selectedCategory.isEmpty()
                    && option.category.equalsIgnoreCase(
                    selectedCategory
            )) {
                selectedCategoryExists = true;
                selectedCategory = option.category;
                selectedLabel = option.label;
            }
        }

        if (!selectedCategoryExists) {
            selectedCategory = "";
            selectedLabel = "Tất cả danh mục";
        }

        ArrayAdapter<String> dropdownAdapter =
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_list_item_1,
                        labels
                );

        actAdminServiceCategoryFilter.setAdapter(
                dropdownAdapter
        );

        actAdminServiceCategoryFilter.setText(
                selectedLabel,
                false
        );
    }

    private void setupListeners() {
        toolbarAdminServiceList.setNavigationOnClickListener(
                v -> getOnBackPressedDispatcher().onBackPressed()
        );

        edtAdminServiceSearch.addTextChangedListener(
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
                        if (isDataReady) {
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

        chipGroupAdminServiceStatus
                .setOnCheckedStateChangeListener(
                        (group, checkedIds) -> {

                            if (isDataReady) {
                                applyFilters();
                            }
                        }
                );

        btnAdminServiceRetry.setOnClickListener(
                v -> loadServices()
        );

        btnAdminAddService.setOnClickListener(
                v -> openAddService()
        );
    }

    private void loadServices() {
        if (!ensureAdminSession()) {
            return;
        }

        if (serviceExecutor.isShutdown()) {
            return;
        }

        isDataReady = false;

        int currentRequestVersion =
                ++loadRequestVersion;

        txtAdminServiceResultCount.setText(
                "Đang tải danh sách dịch vụ..."
        );

        showContentState(
                ContentState.LOADING
        );

        serviceExecutor.execute(() -> {
            try {
                List<SalonService> services =
                        ServiceRepository.getManagedServices(
                                getApplicationContext()
                        );

                runOnUiThread(() -> {

                    if (!canHandleLoadResult(
                            currentRequestVersion
                    )) {
                        return;
                    }

                    allServices.clear();
                    allServices.addAll(services);

                    updateCategoryFilterOptions(
                            allServices
                    );

                    isDataReady = true;

                    applyFilters();
                });

            } catch (RuntimeException exception) {
                Log.e(
                        TAG,
                        "Không thể tải danh sách dịch vụ.",
                        exception
                );

                runOnUiThread(() -> {

                    if (!canHandleLoadResult(
                            currentRequestVersion
                    )) {
                        return;
                    }

                    handleLoadError();
                });
            }
        });
    }

    private boolean canHandleLoadResult(
            int requestVersion
    ) {
        if (isFinishing()
                || isDestroyed()
                || isRedirectingToLogin) {
            return false;
        }

        if (requestVersion != loadRequestVersion) {
            return false;
        }

        return ensureAdminSession();
    }

    private void applyFilters() {
        if (!isDataReady) {
            return;
        }

        String searchQuery =
                getSearchQuery();

        int selectedStatusId =
                chipGroupAdminServiceStatus
                        .getCheckedChipId();

        List<SalonService> filteredServices =
                new ArrayList<>();

        for (SalonService service : allServices) {

            if (!matchesSearch(
                    service,
                    searchQuery
            )) {
                continue;
            }

            if (!matchesCategory(
                    service
            )) {
                continue;
            }

            if (!matchesStatus(
                    service,
                    selectedStatusId
            )) {
                continue;
            }

            filteredServices.add(service);
        }

        serviceAdapter.updateServices(
                filteredServices
        );

        updateResultCount(
                filteredServices.size(),
                allServices.size(),
                searchQuery,
                selectedStatusId
        );

        if (filteredServices.isEmpty()) {
            showEmptyState(
                    searchQuery,
                    selectedStatusId
            );

            return;
        }

        showContentState(
                ContentState.LIST
        );
    }

    @NonNull
    private String getSearchQuery() {
        if (edtAdminServiceSearch.getText() == null) {
            return "";
        }

        return edtAdminServiceSearch.getText()
                .toString()
                .trim()
                .toLowerCase(VIETNAM_LOCALE);
    }

    private boolean matchesSearch(
            @NonNull SalonService service,
            @NonNull String searchQuery
    ) {
        if (searchQuery.isEmpty()) {
            return true;
        }

        String name = normalizeSearchText(
                service.getName()
        );

        String id = normalizeSearchText(
                service.getId()
        );

        return name.contains(searchQuery)
                || id.contains(searchQuery);
    }

    @NonNull
    private String normalizeSearchText(
            @Nullable String value
    ) {
        if (value == null) {
            return "";
        }

        return value.trim()
                .toLowerCase(VIETNAM_LOCALE);
    }

    private boolean matchesCategory(
            @NonNull SalonService service
    ) {
        if (selectedCategory.isEmpty()) {
            return true;
        }

        String serviceCategory =
                service.getCategory();

        return serviceCategory != null
                && serviceCategory.trim().equalsIgnoreCase(
                selectedCategory
        );
    }

    private boolean matchesStatus(
            @NonNull SalonService service,
            int selectedStatusId
    ) {
        if (selectedStatusId
                == R.id.chipAdminServiceActive) {
            return service.isActive();
        }

        if (selectedStatusId
                == R.id.chipAdminServiceInactive) {
            return service.isInactive();
        }

        return true;
    }

    private void updateResultCount(
            int filteredCount,
            int totalCount,
            @NonNull String searchQuery,
            int selectedStatusId
    ) {
        boolean isFiltering =
                !searchQuery.isEmpty()
                        || !selectedCategory.isEmpty()
                        || selectedStatusId
                        == R.id.chipAdminServiceActive
                        || selectedStatusId
                        == R.id.chipAdminServiceInactive;

        if (isFiltering) {
            txtAdminServiceResultCount.setText(
                    String.format(
                            VIETNAM_LOCALE,
                            "Hiển thị %d/%d dịch vụ",
                            filteredCount,
                            totalCount
                    )
            );

            return;
        }

        txtAdminServiceResultCount.setText(
                String.format(
                        VIETNAM_LOCALE,
                        "%d dịch vụ",
                        totalCount
                )
        );
    }

    private void showEmptyState(
            @NonNull String searchQuery,
            int selectedStatusId
    ) {
        if (allServices.isEmpty()) {
            txtAdminServiceEmptyTitle.setText(
                    "Chưa có dịch vụ nào"
            );

            txtAdminServiceEmptyMessage.setText(
                    "Hiện chưa có dịch vụ nào được lưu "
                            + "trong dữ liệu quản trị trên thiết bị."
            );

        } else if (!searchQuery.isEmpty()
                || !selectedCategory.isEmpty()
                || selectedStatusId
                == R.id.chipAdminServiceActive
                || selectedStatusId
                == R.id.chipAdminServiceInactive) {

            txtAdminServiceEmptyTitle.setText(
                    "Không tìm thấy dịch vụ"
            );

            txtAdminServiceEmptyMessage.setText(
                    "Không có dịch vụ phù hợp. "
                            + "Hãy thử thay đổi từ khóa, "
                            + "danh mục hoặc bộ lọc trạng thái."
            );

        } else {
            txtAdminServiceEmptyTitle.setText(
                    "Danh sách dịch vụ trống"
            );

            txtAdminServiceEmptyMessage.setText(
                    "Chưa có dịch vụ nào để hiển thị."
            );
        }

        showContentState(
                ContentState.EMPTY
        );
    }

    private void handleLoadError() {
        isDataReady = false;

        allServices.clear();

        serviceAdapter.clearServices();

        txtAdminServiceResultCount.setText(
                "Không thể tải danh sách dịch vụ"
        );

        txtAdminServiceErrorMessage.setText(
                "Không thể đọc dữ liệu dịch vụ đã lưu. "
                        + "Vui lòng thử lại."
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

        progressAdminServiceHeader.setVisibility(
                isLoading ? View.VISIBLE : View.GONE
        );

        recyclerAdminServices.setVisibility(
                isList ? View.VISIBLE : View.GONE
        );

        layoutAdminServiceLoading.setVisibility(
                isLoading ? View.VISIBLE : View.GONE
        );

        layoutAdminServiceUnavailable.setVisibility(
                View.GONE
        );

        layoutAdminServiceEmpty.setVisibility(
                isEmpty ? View.VISIBLE : View.GONE
        );

        layoutAdminServiceError.setVisibility(
                isError ? View.VISIBLE : View.GONE
        );
    }

    private void openServiceDetail(
            @Nullable SalonService service
    ) {
        if (!ensureAdminSession()) {
            return;
        }

        if (service == null
                || service.getId() == null
                || service.getId().trim().isEmpty()) {

            Toast.makeText(
                    this,
                    "Không tìm thấy thông tin dịch vụ.",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        Intent intent = new Intent(
                AdminServiceListActivity.this,
                AdminServiceDetailActivity.class
        );

        intent.putExtra(
                AdminServiceDetailActivity.EXTRA_SERVICE_ID,
                service.getId().trim()
        );

        startActivity(intent);
    }

    private void openAddService() {
        if (!ensureAdminSession()) {
            return;
        }

        Intent intent = new Intent(
                AdminServiceListActivity.this,
                AdminServiceFormActivity.class
        );

        startActivity(intent);
    }

    private boolean hasValidAdminSession() {
        if (sessionManager == null
                || !sessionManager.isAdmin()) {
            return false;
        }

        String userId =
                sessionManager.getUserId();

        return userId != null
                && !userId.trim().isEmpty();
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

        Intent intent = new Intent(
                AdminServiceListActivity.this,
                LoginActivity.class
        );

        intent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);
        finish();
    }

    @Override
    protected void onSaveInstanceState(
            @NonNull Bundle outState
    ) {
        outState.putString(
                STATE_SELECTED_CATEGORY,
                selectedCategory
        );

        super.onSaveInstanceState(outState);
    }

    @Override
    protected void onDestroy() {
        serviceExecutor.shutdownNow();

        super.onDestroy();
    }
}
