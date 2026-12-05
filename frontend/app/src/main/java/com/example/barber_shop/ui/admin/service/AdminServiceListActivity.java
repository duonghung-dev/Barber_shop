
package com.example.barber_shop.ui.admin.service;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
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
import com.example.barber_shop.data.remote.dto.response.ServiceResponse;
import com.example.barber_shop.data.repository.AdminServiceRemoteRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputEditText;

import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public class AdminServiceListActivity
        extends AppCompatActivity {

    private static final long SEARCH_DELAY = 350L;

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private static final String STATE_SEARCH =
            "state_admin_service_search";

    private static final String STATE_STATUS =
            "state_admin_service_status";

    private static final String STATE_SESSION =
            "state_admin_service_session";

    private MaterialToolbar toolbarAdminServiceList;

    private TextInputEditText edtAdminServiceSearch;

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

    private SessionManager.SessionSnapshot screenSession;

    private final Handler searchHandler =
            new Handler(Looper.getMainLooper());

    private final Runnable searchRunnable =
            this::loadServices;

    private boolean isScreenActive;

    private boolean isRedirectingToLogin;

    private int loadRequestVersion;

    private enum ContentState {

        LOADING,
        LIST,
        EMPTY,
        ERROR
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
                R.layout.activity_admin_service_list
        );

        setupWindowInsets();

        initViews();

        setupRecyclerView();

        restoreFilters(savedInstanceState);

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

        loadServices();
    }

    @Override
    protected void onPause() {

        isScreenActive = false;

        ++loadRequestVersion;

        searchHandler.removeCallbacks(
                searchRunnable
        );

        super.onPause();
    }

    private void setupWindowInsets() {

        View root = findViewById(
                R.id.adminServiceListRoot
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

        toolbarAdminServiceList =
                findViewById(
                        R.id.toolbarAdminServiceList
                );

        edtAdminServiceSearch =
                findViewById(
                        R.id.edtAdminServiceSearch
                );

        chipGroupAdminServiceStatus =
                findViewById(
                        R.id.chipGroupAdminServiceStatus
                );

        txtAdminServiceResultCount =
                findViewById(
                        R.id.txtAdminServiceResultCount
                );

        progressAdminServiceHeader =
                findViewById(
                        R.id.progressAdminServiceHeader
                );

        recyclerAdminServices =
                findViewById(
                        R.id.recyclerAdminServices
                );

        layoutAdminServiceLoading =
                findViewById(
                        R.id.layoutAdminServiceLoading
                );

        layoutAdminServiceUnavailable =
                findViewById(
                        R.id.layoutAdminServiceUnavailable
                );

        layoutAdminServiceEmpty =
                findViewById(
                        R.id.layoutAdminServiceEmpty
                );

        layoutAdminServiceError =
                findViewById(
                        R.id.layoutAdminServiceError
                );

        txtAdminServiceEmptyTitle =
                findViewById(
                        R.id.txtAdminServiceEmptyTitle
                );

        txtAdminServiceEmptyMessage =
                findViewById(
                        R.id.txtAdminServiceEmptyMessage
                );

        txtAdminServiceErrorMessage =
                findViewById(
                        R.id.txtAdminServiceErrorMessage
                );

        btnAdminServiceRetry =
                findViewById(
                        R.id.btnAdminServiceRetry
                );

        btnAdminAddService =
                findViewById(
                        R.id.btnAdminAddService
                );

        findViewById(
                R.id.tilAdminServiceCategoryFilter
        ).setVisibility(View.GONE);

        findViewById(
                R.id.actAdminServiceCategoryFilter
        ).setEnabled(false);

        edtAdminServiceSearch.setSaveEnabled(false);

        chipGroupAdminServiceStatus.setSaveEnabled(false);

        findViewById(
                R.id.chipAdminServiceAll
        ).setSaveEnabled(false);

        findViewById(
                R.id.chipAdminServiceActive
        ).setSaveEnabled(false);

        findViewById(
                R.id.chipAdminServiceInactive
        ).setSaveEnabled(false);
    }

    private void setupRecyclerView() {

        serviceAdapter =
                new AdminServiceAdapter(
                        this::openServiceDetail
                );

        recyclerAdminServices.setLayoutManager(
                new LinearLayoutManager(this)
        );

        recyclerAdminServices.setHasFixedSize(
                false
        );

        recyclerAdminServices.setAdapter(
                serviceAdapter
        );
    }

    private void restoreFilters(
            @Nullable Bundle savedInstanceState
    ) {
        if (savedInstanceState == null
                || screenSession == null) {

            chipGroupAdminServiceStatus.check(
                    R.id.chipAdminServiceAll
            );

            return;
        }

        String savedGeneration =
                savedInstanceState.getString(
                        STATE_SESSION
                );

        if (!Objects.equals(
                screenSession.getGeneration(),
                savedGeneration
        )) {

            chipGroupAdminServiceStatus.check(
                    R.id.chipAdminServiceAll
            );

            return;
        }

        edtAdminServiceSearch.setText(
                savedInstanceState.getString(
                        STATE_SEARCH,
                        ""
                )
        );

        int selectedStatus =
                savedInstanceState.getInt(
                        STATE_STATUS,
                        R.id.chipAdminServiceAll
                );

        if (selectedStatus
                != R.id.chipAdminServiceActive
                && selectedStatus
                != R.id.chipAdminServiceInactive) {

            selectedStatus =
                    R.id.chipAdminServiceAll;
        }

        chipGroupAdminServiceStatus.check(
                selectedStatus
        );
    }

    private void setupListeners() {

        toolbarAdminServiceList
                .setNavigationOnClickListener(
                        view -> getOnBackPressedDispatcher()
                                .onBackPressed()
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
                        scheduleSearch();
                    }

                    @Override
                    public void afterTextChanged(
                            Editable editable
                    ) {
                    }
                }
        );

        chipGroupAdminServiceStatus
                .setOnCheckedStateChangeListener(
                        (group, checkedIds) -> {

                            if (isScreenActive) {

                                loadServices();
                            }
                        }
                );

        btnAdminServiceRetry.setOnClickListener(
                view -> loadServices()
        );

        btnAdminAddService.setOnClickListener(
                view -> openAddService()
        );
    }

    private void scheduleSearch() {

        if (!isScreenActive
                || isFinishing()
                || isDestroyed()
                || isRedirectingToLogin) {

            return;
        }

        if (!ensureAdminSession()) {

            return;
        }

        searchHandler.removeCallbacks(
                searchRunnable
        );

        ++loadRequestVersion;

        serviceAdapter.clearServices();

        txtAdminServiceResultCount.setText(
                "Đang tìm kiếm dịch vụ..."
        );

        showContentState(
                ContentState.LOADING
        );

        searchHandler.postDelayed(
                searchRunnable,
                SEARCH_DELAY
        );
    }

    private void loadServices() {

        searchHandler.removeCallbacks(
                searchRunnable
        );

        if (!isScreenActive
                || isFinishing()
                || isDestroyed()
                || isRedirectingToLogin) {

            return;
        }

        if (!ensureAdminSession()) {

            return;
        }

        int version =
                ++loadRequestVersion;

        String search =
                getSearchQuery();

        String status =
                getSelectedStatus();

        serviceAdapter.clearServices();

        txtAdminServiceResultCount.setText(
                "Đang tải danh sách dịch vụ..."
        );

        showContentState(
                ContentState.LOADING
        );

        AdminServiceRemoteRepository.getServices(
                this,
                search,
                status,
                new AdminServiceRemoteRepository
                        .ResultCallback<List<ServiceResponse>>() {

                    @Override
                    public void onSuccess(
                            @NonNull List<ServiceResponse> services
                    ) {
                        if (!canHandleResult(version)) {

                            return;
                        }

                        handleLoadSuccess(
                                services,
                                search,
                                status
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canHandleResult(version)) {

                            return;
                        }

                        handleLoadError(message);
                    }
                }
        );
    }

    @Nullable
    private String getSearchQuery() {

        String search =
                safeText(
                        edtAdminServiceSearch.getText() == null
                                ? null
                                : edtAdminServiceSearch
                                .getText()
                                .toString()
                );

        return search.isEmpty()
                ? null
                : search;
    }

    @NonNull
    private String getSelectedStatus() {

        int checkedId =
                chipGroupAdminServiceStatus
                        .getCheckedChipId();

        if (checkedId
                == R.id.chipAdminServiceActive) {

            return AdminServiceRemoteRepository
                    .STATUS_ACTIVE;
        }

        if (checkedId
                == R.id.chipAdminServiceInactive) {

            return AdminServiceRemoteRepository
                    .STATUS_INACTIVE;
        }

        return AdminServiceRemoteRepository
                .STATUS_ALL;
    }

    private void handleLoadSuccess(
            @NonNull List<ServiceResponse> services,
            @Nullable String search,
            @NonNull String status
    ) {
        serviceAdapter.updateServices(
                services
        );

        String formattedCount =
                NumberFormat.getIntegerInstance(
                        VIETNAM_LOCALE
                ).format(
                        services.size()
                );

        boolean isFiltering =
                !safeText(search).isEmpty()
                        || !AdminServiceRemoteRepository
                        .STATUS_ALL.equals(status);

        txtAdminServiceResultCount.setText(
                isFiltering
                        ? "Tìm thấy "
                          + formattedCount
                          + " dịch vụ"
                        : formattedCount
                          + " dịch vụ"
        );

        if (services.isEmpty()) {

            showEmptyState(
                    search,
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
            @NonNull String status
    ) {
        boolean hasFilter =
                !safeText(search).isEmpty()
                        || !AdminServiceRemoteRepository
                        .STATUS_ALL.equals(status);

        if (hasFilter) {

            txtAdminServiceEmptyTitle.setText(
                    "Không tìm thấy dịch vụ"
            );

            txtAdminServiceEmptyMessage.setText(
                    "Không có dịch vụ phù hợp với "
                            + "từ khóa hoặc trạng thái đã chọn."
            );

        } else {

            txtAdminServiceEmptyTitle.setText(
                    "Chưa có dịch vụ nào"
            );

            txtAdminServiceEmptyMessage.setText(
                    "Bạn có thể tạo dịch vụ mới "
                            + "bằng nút Thêm dịch vụ bên dưới."
            );
        }

        showContentState(
                ContentState.EMPTY
        );
    }

    private void handleLoadError(
            @Nullable String message
    ) {
        serviceAdapter.clearServices();

        txtAdminServiceResultCount.setText(
                "Không thể tải danh sách dịch vụ"
        );

        String errorMessage =
                safeText(message);

        if (errorMessage.isEmpty()) {

            errorMessage =
                    "Không thể tải dữ liệu dịch vụ. "
                            + "Vui lòng kiểm tra kết nối "
                            + "và thử lại.";
        }

        txtAdminServiceErrorMessage.setText(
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

        progressAdminServiceHeader.setVisibility(
                isLoading
                        ? View.VISIBLE
                        : View.GONE
        );

        recyclerAdminServices.setVisibility(
                isList
                        ? View.VISIBLE
                        : View.GONE
        );

        layoutAdminServiceLoading.setVisibility(
                isLoading
                        ? View.VISIBLE
                        : View.GONE
        );

        layoutAdminServiceUnavailable.setVisibility(
                View.GONE
        );

        layoutAdminServiceEmpty.setVisibility(
                isEmpty
                        ? View.VISIBLE
                        : View.GONE
        );

        layoutAdminServiceError.setVisibility(
                isError
                        ? View.VISIBLE
                        : View.GONE
        );

        btnAdminServiceRetry.setEnabled(
                !isLoading
        );
    }

    private boolean canHandleResult(
            int version
    ) {
        if (!isScreenActive
                || isFinishing()
                || isDestroyed()
                || isRedirectingToLogin
                || version != loadRequestVersion) {

            return false;
        }

        return ensureAdminSession();
    }

    private void openServiceDetail(
            @NonNull ServiceResponse service
    ) {
        if (!isScreenActive
                || !ensureAdminSession()) {

            return;
        }

        String serviceId =
                safeText(
                        service.getId()
                );

        if (serviceId.isEmpty()) {

            Toast.makeText(
                    this,
                    "Không tìm thấy thông tin dịch vụ.",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        Intent intent =
                new Intent(
                        this,
                        AdminServiceDetailActivity.class
                );

        intent.putExtra(
                AdminServiceDetailActivity.EXTRA_SERVICE_ID,
                serviceId
        );

        startActivity(intent);
    }

    private void openAddService() {

        if (!isScreenActive
                || !ensureAdminSession()) {

            return;
        }

        Intent intent =
                new Intent(
                        this,
                        AdminServiceFormActivity.class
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

        ++loadRequestVersion;

        searchHandler.removeCallbacks(
                searchRunnable
        );

        if (serviceAdapter != null) {

            serviceAdapter.clearServices();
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

        if (edtAdminServiceSearch == null
                || chipGroupAdminServiceStatus == null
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
                safeText(
                        getSearchQuery()
                )
        );

        outState.putInt(
                STATE_STATUS,
                chipGroupAdminServiceStatus
                        .getCheckedChipId()
        );
    }

    @Override
    protected void onDestroy() {

        isScreenActive = false;

        ++loadRequestVersion;

        searchHandler.removeCallbacksAndMessages(
                null
        );

        if (recyclerAdminServices != null) {

            recyclerAdminServices.setAdapter(null);
        }

        super.onDestroy();
    }
}
