
package com.example.barber_shop.ui.admin.branch;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.model.Branch;
import com.example.barber_shop.data.repository.BranchRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputEditText;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AdminBranchListActivity extends AppCompatActivity {

    private static final String TAG =
            "AdminBranchListActivity";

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

    private final ExecutorService branchExecutor =
            Executors.newSingleThreadExecutor();

    private final List<Branch> allBranches =
            new ArrayList<>();

    private boolean isDataReady = false;
    private boolean isRedirectingToLogin = false;

    private int loadRequestVersion = 0;

    private enum ContentState {
        LOADING,
        LIST,
        EMPTY,
        ERROR
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);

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

        if (isFinishing() || isRedirectingToLogin) {
            return;
        }

        if (!ensureAdminSession()) {
            return;
        }

        loadBranches();
    }

    private void setupWindowInsets() {
        View root = findViewById(
                R.id.adminBranchListRoot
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
        branchAdapter = new AdminBranchAdapter(
                this::openBranchDetail
        );

        recyclerAdminBranches.setLayoutManager(
                new LinearLayoutManager(this)
        );

        recyclerAdminBranches.setHasFixedSize(false);

        recyclerAdminBranches.setAdapter(
                branchAdapter
        );
    }

    private void setupListeners() {
        toolbarAdminBranchList.setNavigationOnClickListener(
                v -> getOnBackPressedDispatcher().onBackPressed()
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

        chipGroupAdminBranchStatus
                .setOnCheckedStateChangeListener(
                        (group, checkedIds) -> {
                            if (isDataReady) {
                                applyFilters();
                            }
                        }
                );

        btnAdminBranchRetry.setOnClickListener(
                v -> loadBranches()
        );

        btnAdminAddBranch.setOnClickListener(
                v -> openAddBranch()
        );
    }

    private void loadBranches() {
        if (!ensureAdminSession()) {
            return;
        }

        if (branchExecutor.isShutdown()) {
            return;
        }

        isDataReady = false;

        int currentRequestVersion =
                ++loadRequestVersion;

        txtAdminBranchResultCount.setText(
                "Đang tải danh sách chi nhánh..."
        );

        showContentState(
                ContentState.LOADING
        );

        branchExecutor.execute(() -> {
            try {
                List<Branch> branches =
                        BranchRepository.getManagedBranches(
                                getApplicationContext()
                        );

                runOnUiThread(() -> {
                    if (!canHandleLoadResult(
                            currentRequestVersion
                    )) {
                        return;
                    }

                    allBranches.clear();
                    allBranches.addAll(branches);

                    isDataReady = true;

                    applyFilters();
                });

            } catch (RuntimeException exception) {
                Log.e(
                        TAG,
                        "Không thể tải danh sách chi nhánh.",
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

        String searchQuery = getSearchQuery();

        int selectedStatusId =
                chipGroupAdminBranchStatus
                        .getCheckedChipId();

        List<Branch> filteredBranches =
                new ArrayList<>();

        for (Branch branch : allBranches) {
            if (!matchesSearch(
                    branch,
                    searchQuery
            )) {
                continue;
            }

            if (!matchesStatus(
                    branch,
                    selectedStatusId
            )) {
                continue;
            }

            filteredBranches.add(branch);
        }

        branchAdapter.updateBranches(
                filteredBranches
        );

        updateResultCount(
                filteredBranches.size(),
                allBranches.size(),
                searchQuery,
                selectedStatusId
        );

        if (filteredBranches.isEmpty()) {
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

    private String getSearchQuery() {
        if (edtAdminBranchSearch.getText() == null) {
            return "";
        }

        return edtAdminBranchSearch.getText()
                .toString()
                .trim()
                .toLowerCase(VIETNAM_LOCALE);
    }

    private boolean matchesSearch(
            Branch branch,
            String searchQuery
    ) {
        if (searchQuery.isEmpty()) {
            return true;
        }

        String branchName =
                normalizeSearchText(
                        branch.getName()
                );

        String branchAddress =
                normalizeSearchText(
                        branch.getAddress()
                );

        return branchName.contains(searchQuery)
                || branchAddress.contains(searchQuery);
    }

    private String normalizeSearchText(
            String value
    ) {
        if (value == null) {
            return "";
        }

        return value.trim()
                .toLowerCase(VIETNAM_LOCALE);
    }

    private boolean matchesStatus(
            Branch branch,
            int selectedStatusId
    ) {
        if (selectedStatusId
                == R.id.chipAdminBranchActive) {
            return branch.isActive();
        }

        if (selectedStatusId
                == R.id.chipAdminBranchInactive) {
            return branch.isInactive();
        }

        return true;
    }

    private void updateResultCount(
            int filteredCount,
            int totalCount,
            String searchQuery,
            int selectedStatusId
    ) {
        boolean isFiltering =
                !searchQuery.isEmpty()
                        || selectedStatusId
                        == R.id.chipAdminBranchActive
                        || selectedStatusId
                        == R.id.chipAdminBranchInactive;

        if (isFiltering) {
            txtAdminBranchResultCount.setText(
                    String.format(
                            VIETNAM_LOCALE,
                            "Hiển thị %d/%d chi nhánh",
                            filteredCount,
                            totalCount
                    )
            );

            return;
        }

        txtAdminBranchResultCount.setText(
                String.format(
                        VIETNAM_LOCALE,
                        "%d chi nhánh",
                        totalCount
                )
        );
    }

    private void showEmptyState(
            String searchQuery,
            int selectedStatusId
    ) {
        if (allBranches.isEmpty()) {
            txtAdminBranchEmptyTitle.setText(
                    "Chưa có chi nhánh nào"
            );

            txtAdminBranchEmptyMessage.setText(
                    "Hiện chưa có chi nhánh được lưu "
                            + "trong dữ liệu quản trị trên thiết bị."
            );

        } else if (!searchQuery.isEmpty()
                || selectedStatusId
                != R.id.chipAdminBranchAll) {

            txtAdminBranchEmptyTitle.setText(
                    "Không tìm thấy chi nhánh"
            );

            txtAdminBranchEmptyMessage.setText(
                    "Không có chi nhánh phù hợp. "
                            + "Hãy thử thay đổi từ khóa "
                            + "hoặc bộ lọc trạng thái."
            );

        } else {
            txtAdminBranchEmptyTitle.setText(
                    "Danh sách chi nhánh trống"
            );

            txtAdminBranchEmptyMessage.setText(
                    "Chưa có chi nhánh nào để hiển thị."
            );
        }

        showContentState(
                ContentState.EMPTY
        );
    }

    private void handleLoadError() {
        isDataReady = false;

        allBranches.clear();

        branchAdapter.clearBranches();

        txtAdminBranchResultCount.setText(
                "Không thể tải danh sách chi nhánh"
        );

        txtAdminBranchErrorMessage.setText(
                "Không thể đọc dữ liệu chi nhánh đã lưu. "
                        + "Vui lòng thử lại."
        );

        showContentState(
                ContentState.ERROR
        );
    }

    private void showContentState(
            ContentState state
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
                isLoading ? View.VISIBLE : View.GONE
        );

        recyclerAdminBranches.setVisibility(
                isList ? View.VISIBLE : View.GONE
        );

        layoutAdminBranchLoading.setVisibility(
                isLoading ? View.VISIBLE : View.GONE
        );

        layoutAdminBranchUnavailable.setVisibility(
                View.GONE
        );

        layoutAdminBranchEmpty.setVisibility(
                isEmpty ? View.VISIBLE : View.GONE
        );

        layoutAdminBranchError.setVisibility(
                isError ? View.VISIBLE : View.GONE
        );
    }

    private void openBranchDetail(
            Branch branch
    ) {
        if (!ensureAdminSession()) {
            return;
        }

        if (branch == null
                || branch.getId() == null
                || branch.getId().trim().isEmpty()) {

            Toast.makeText(
                    this,
                    "Không tìm thấy thông tin chi nhánh.",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        Intent intent = new Intent(
                AdminBranchListActivity.this,
                AdminBranchDetailActivity.class
        );

        intent.putExtra(
                AdminBranchDetailActivity.EXTRA_BRANCH_ID,
                branch.getId().trim()
        );

        startActivity(intent);
    }

    private void openAddBranch() {
        if (!ensureAdminSession()) {
            return;
        }

        Intent intent = new Intent(
                AdminBranchListActivity.this,
                AdminBranchFormActivity.class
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
                AdminBranchListActivity.this,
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
    protected void onDestroy() {
        branchExecutor.shutdownNow();

        super.onDestroy();
    }
}
