
package com.example.barber_shop.ui.admin.branch;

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
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.dto.response.BranchResponse;
import com.example.barber_shop.data.repository.AdminBranchRemoteRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputEditText;

import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;

public class AdminBranchListActivity
        extends AppCompatActivity {

    private static final long SEARCH_DELAY = 350L;

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private MaterialToolbar toolbarAdminBranchList;

    private TextInputEditText edtAdminBranchSearch;

    private ChipGroup chipGroupAdminBranchStatus;

    private TextView txtAdminBranchResultCount;

    private ProgressBar progressAdminBranchHeader;

    private RecyclerView recyclerAdminBranches;

    private View layoutAdminBranchLoading;
    private View layoutAdminBranchUnavailable;
    private View layoutAdminBranchEmpty;
    private View layoutAdminBranchError;

    private TextView txtAdminBranchEmptyTitle;
    private TextView txtAdminBranchEmptyMessage;
    private TextView txtAdminBranchErrorMessage;

    private View btnAdminBranchRetry;
    private View btnAdminAddBranch;

    private AdminBranchAdapter branchAdapter;

    private SessionManager sessionManager;

    private final Handler searchHandler =
            new Handler(Looper.getMainLooper());

    private final Runnable searchRunnable =
            this::loadBranches;

    private boolean isRedirectingToLogin;

    private boolean isScreenActive;

    private int loadRequestVersion;

    private enum ContentState {
        LOADING,
        LIST,
        EMPTY,
        ERROR
    }

    @Override
    protected void onCreate(
            Bundle savedInstanceState
    ) {
        super.onCreate(savedInstanceState);

        sessionManager =
                new SessionManager(this);

        if (!hasValidAdminSession()) {

            openLogin();

            return;
        }

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_admin_branch_list
        );

        setupWindowInsets();

        initViews();

        setupRecyclerView();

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

        loadBranches();
    }

    @Override
    protected void onPause() {

        isScreenActive = false;

        searchHandler.removeCallbacks(
                searchRunnable
        );

        ++loadRequestVersion;

        super.onPause();
    }

    private void setupWindowInsets() {

        View root = findViewById(
                R.id.adminBranchListRoot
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

        ViewCompat.requestApplyInsets(
                root
        );
    }

    private void initViews() {

        toolbarAdminBranchList = findViewById(
                R.id.toolbarAdminBranchList
        );

        edtAdminBranchSearch = findViewById(
                R.id.edtAdminBranchSearch
        );

        chipGroupAdminBranchStatus = findViewById(
                R.id.chipGroupAdminBranchStatus
        );

        txtAdminBranchResultCount = findViewById(
                R.id.txtAdminBranchResultCount
        );

        progressAdminBranchHeader = findViewById(
                R.id.progressAdminBranchHeader
        );

        recyclerAdminBranches = findViewById(
                R.id.recyclerAdminBranches
        );

        layoutAdminBranchLoading = findViewById(
                R.id.layoutAdminBranchLoading
        );

        layoutAdminBranchUnavailable = findViewById(
                R.id.layoutAdminBranchUnavailable
        );

        layoutAdminBranchEmpty = findViewById(
                R.id.layoutAdminBranchEmpty
        );

        layoutAdminBranchError = findViewById(
                R.id.layoutAdminBranchError
        );

        txtAdminBranchEmptyTitle = findViewById(
                R.id.txtAdminBranchEmptyTitle
        );

        txtAdminBranchEmptyMessage = findViewById(
                R.id.txtAdminBranchEmptyMessage
        );

        txtAdminBranchErrorMessage = findViewById(
                R.id.txtAdminBranchErrorMessage
        );

        btnAdminBranchRetry = findViewById(
                R.id.btnAdminBranchRetry
        );

        btnAdminAddBranch = findViewById(
                R.id.btnAdminAddBranch
        );
    }

    private void setupRecyclerView() {

        branchAdapter =
                new AdminBranchAdapter(
                        this::openBranchDetail
                );

        recyclerAdminBranches.setLayoutManager(
                new LinearLayoutManager(this)
        );

        recyclerAdminBranches.setHasFixedSize(
                false
        );

        recyclerAdminBranches.setAdapter(
                branchAdapter
        );
    }

    private void setupListeners() {

        toolbarAdminBranchList
                .setNavigationOnClickListener(
                        view -> getOnBackPressedDispatcher()
                                .onBackPressed()
                );

        edtAdminBranchSearch.addTextChangedListener(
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

        chipGroupAdminBranchStatus
                .setOnCheckedStateChangeListener(
                        (group, checkedIds) -> {

                            if (isScreenActive) {
                                loadBranches();
                            }
                        }
                );

        btnAdminBranchRetry.setOnClickListener(
                view -> loadBranches()
        );

        btnAdminAddBranch.setOnClickListener(
                view -> openAddBranch()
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

        ++loadRequestVersion;

        txtAdminBranchResultCount.setText(
                "Đang tìm kiếm chi nhánh..."
        );

        branchAdapter.clearBranches();

        showContentState(
                ContentState.LOADING
        );

        searchHandler.postDelayed(
                searchRunnable,
                SEARCH_DELAY
        );
    }

    private void loadBranches() {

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

        int currentRequestVersion =
                ++loadRequestVersion;

        SessionManager.SessionSnapshot snapshot =
                sessionManager.getSessionSnapshot();

        String search =
                getSearchKeyword();

        String status =
                getSelectedStatus();

        txtAdminBranchResultCount.setText(
                "Đang tải danh sách chi nhánh..."
        );

        branchAdapter.clearBranches();

        showContentState(
                ContentState.LOADING
        );

        AdminBranchRemoteRepository.getBranches(
                this,
                search,
                status,
                new AdminBranchRemoteRepository
                        .ResultCallback<List<BranchResponse>>() {

                    @Override
                    public void onSuccess(
                            @NonNull List<BranchResponse> branches
                    ) {
                        if (!canHandleLoadResult(
                                currentRequestVersion,
                                snapshot
                        )) {

                            return;
                        }

                        handleLoadSuccess(
                                branches,
                                search,
                                status
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canHandleLoadResult(
                                currentRequestVersion,
                                snapshot
                        )) {

                            return;
                        }

                        handleLoadError(
                                message
                        );
                    }
                }
        );
    }

    private String getSearchKeyword() {

        Editable editable =
                edtAdminBranchSearch.getText();

        if (editable == null) {
            return null;
        }

        String keyword =
                editable.toString().trim();

        return keyword.isEmpty()
                ? null
                : keyword;
    }

    private String getSelectedStatus() {

        int checkedId =
                chipGroupAdminBranchStatus
                        .getCheckedChipId();

        if (checkedId == R.id.chipAdminBranchActive) {

            return AdminBranchRemoteRepository
                    .STATUS_ACTIVE;
        }

        if (checkedId == R.id.chipAdminBranchInactive) {

            return AdminBranchRemoteRepository
                    .STATUS_INACTIVE;
        }

        return AdminBranchRemoteRepository
                .STATUS_ALL;
    }

    private void handleLoadSuccess(
            @NonNull List<BranchResponse> branches,
            String search,
            String status
    ) {
        branchAdapter.updateBranches(
                branches
        );

        String formattedCount =
                NumberFormat
                        .getIntegerInstance(
                                VIETNAM_LOCALE
                        )
                        .format(branches.size());

        txtAdminBranchResultCount.setText(
                formattedCount + " chi nhánh"
        );

        if (branches.isEmpty()) {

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
            String search,
            String status
    ) {
        boolean hasSearch =
                search != null
                        && !search.trim().isEmpty();

        boolean hasStatusFilter =
                status != null
                        && !AdminBranchRemoteRepository
                        .STATUS_ALL.equals(status);

        if (hasSearch || hasStatusFilter) {

            txtAdminBranchEmptyTitle.setText(
                    "Không tìm thấy chi nhánh"
            );

            txtAdminBranchEmptyMessage.setText(
                    "Không có chi nhánh phù hợp với từ khóa "
                            + "hoặc bộ lọc trạng thái."
            );

        } else {

            txtAdminBranchEmptyTitle.setText(
                    "Danh sách chi nhánh trống"
            );

            txtAdminBranchEmptyMessage.setText(
                    "Chưa có chi nhánh nào. "
                            + "Bạn có thể thêm chi nhánh mới."
            );
        }

        showContentState(
                ContentState.EMPTY
        );
    }

    private void handleLoadError(
            String message
    ) {
        branchAdapter.clearBranches();

        txtAdminBranchResultCount.setText(
                "Không thể tải danh sách chi nhánh"
        );

        txtAdminBranchErrorMessage.setText(
                message == null
                        || message.trim().isEmpty()
                        ? "Không thể tải dữ liệu chi nhánh. "
                          + "Vui lòng kiểm tra kết nối và thử lại."
                        : message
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

        progressAdminBranchHeader.setVisibility(
                isLoading
                        ? View.VISIBLE
                        : View.GONE
        );

        recyclerAdminBranches.setVisibility(
                isList
                        ? View.VISIBLE
                        : View.GONE
        );

        layoutAdminBranchLoading.setVisibility(
                isLoading
                        ? View.VISIBLE
                        : View.GONE
        );

        layoutAdminBranchUnavailable.setVisibility(
                View.GONE
        );

        layoutAdminBranchEmpty.setVisibility(
                isEmpty
                        ? View.VISIBLE
                        : View.GONE
        );

        layoutAdminBranchError.setVisibility(
                isError
                        ? View.VISIBLE
                        : View.GONE
        );

        btnAdminBranchRetry.setEnabled(
                !isLoading
        );
    }

    private void openBranchDetail(
            @NonNull BranchResponse branch
    ) {
        if (!ensureAdminSession()) {
            return;
        }

        String branchId =
                branch.getId();

        if (branchId == null
                || branchId.trim().isEmpty()) {

            Toast.makeText(
                    this,
                    "Không tìm thấy thông tin chi nhánh.",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        Intent intent =
                new Intent(
                        this,
                        AdminBranchDetailActivity.class
                );

        intent.putExtra(
                AdminBranchDetailActivity.EXTRA_BRANCH_ID,
                branchId.trim()
        );

        startActivity(
                intent
        );
    }

    private void openAddBranch() {

        if (!ensureAdminSession()) {
            return;
        }

        Intent intent =
                new Intent(
                        this,
                        AdminBranchFormActivity.class
                );

        startActivity(
                intent
        );
    }

    private boolean canHandleLoadResult(
            int requestVersion,
            SessionManager.SessionSnapshot snapshot
    ) {
        if (!isScreenActive
                || isFinishing()
                || isDestroyed()
                || isRedirectingToLogin
                || requestVersion != loadRequestVersion) {

            return false;
        }

        if (!ensureAdminSession()) {
            return false;
        }

        return snapshot != null
                && sessionManager.isCurrentSession(
                snapshot
        );
    }

    private boolean hasValidAdminSession() {

        if (sessionManager == null
                || !sessionManager.isAdmin()
                || !sessionManager.hasAuthenticatedSession()) {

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

        isScreenActive = false;

        ++loadRequestVersion;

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

        startActivity(
                intent
        );

        finish();
    }

    @Override
    protected void onDestroy() {

        isScreenActive = false;

        ++loadRequestVersion;

        searchHandler.removeCallbacksAndMessages(
                null
        );

        if (recyclerAdminBranches != null) {

            recyclerAdminBranches.setAdapter(
                    null
            );
        }

        super.onDestroy();
    }
}
