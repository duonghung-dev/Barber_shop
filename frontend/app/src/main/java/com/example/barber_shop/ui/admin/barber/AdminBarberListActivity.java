
package com.example.barber_shop.ui.admin.barber;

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
import com.example.barber_shop.data.model.Barber;
import com.example.barber_shop.data.model.Branch;
import com.example.barber_shop.data.repository.BarberRepository;
import com.example.barber_shop.data.repository.BranchRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AdminBarberListActivity extends AppCompatActivity {

    private static final String TAG =
            "AdminBarberListActivity";

    private static final String STATE_SELECTED_BRANCH_ID =
            "state_selected_admin_barber_branch_id";

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private MaterialToolbar toolbarAdminBarberList;

    private TextInputEditText edtAdminBarberSearch;

    private MaterialAutoCompleteTextView actAdminBarberBranchFilter;

    private ChipGroup chipGroupAdminBarberStatus;

    private TextView txtAdminBarberResultCount;

    private ProgressBar progressAdminBarberHeader;

    private RecyclerView recyclerAdminBarbers;

    private View layoutAdminBarberLoading;
    private View layoutAdminBarberUnavailable;
    private View layoutAdminBarberEmpty;
    private View layoutAdminBarberError;

    private TextView txtAdminBarberEmptyTitle;
    private TextView txtAdminBarberEmptyMessage;
    private TextView txtAdminBarberErrorMessage;

    private View btnAdminBarberRetry;
    private View btnAdminAddBarber;

    private AdminBarberAdapter barberAdapter;

    private SessionManager sessionManager;

    private final ExecutorService barberExecutor =
            Executors.newSingleThreadExecutor();

    private final List<Barber> allBarbers =
            new ArrayList<>();

    private final List<Branch> allBranches =
            new ArrayList<>();

    private final List<BranchOption> branchOptions =
            new ArrayList<>();

    private String selectedBranchId = "";

    private boolean isDataReady = false;
    private boolean isRedirectingToLogin = false;

    private int loadRequestVersion = 0;

    private enum ContentState {
        LOADING,
        LIST,
        EMPTY,
        ERROR
    }

    private static final class BranchOption {

        private final String id;
        private final String label;

        private BranchOption(
                @NonNull String id,
                @NonNull String label
        ) {
            this.id = id;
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
            selectedBranchId =
                    savedInstanceState.getString(
                            STATE_SELECTED_BRANCH_ID,
                            ""
                    );
        }

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_admin_barber_list
        );

        setupWindowInsets();
        initViews();
        setupRecyclerView();
        setupBranchFilter();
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

        loadBarbers();
    }

    private void setupWindowInsets() {
        View root = findViewById(
                R.id.adminBarberListRoot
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
        toolbarAdminBarberList = findViewById(
                R.id.toolbarAdminBarberList
        );

        edtAdminBarberSearch = findViewById(
                R.id.edtAdminBarberSearch
        );

        actAdminBarberBranchFilter = findViewById(
                R.id.actAdminBarberBranchFilter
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

        txtAdminBarberEmptyTitle = findViewById(
                R.id.txtAdminBarberEmptyTitle
        );

        txtAdminBarberEmptyMessage = findViewById(
                R.id.txtAdminBarberEmptyMessage
        );

        txtAdminBarberErrorMessage = findViewById(
                R.id.txtAdminBarberErrorMessage
        );

        btnAdminBarberRetry = findViewById(
                R.id.btnAdminBarberRetry
        );

        btnAdminAddBarber = findViewById(
                R.id.btnAdminAddBarber
        );
    }

    private void setupRecyclerView() {
        barberAdapter = new AdminBarberAdapter(
                this::openBarberDetail
        );

        recyclerAdminBarbers.setLayoutManager(
                new LinearLayoutManager(this)
        );

        recyclerAdminBarbers.setHasFixedSize(false);

        recyclerAdminBarbers.setAdapter(
                barberAdapter
        );
    }

    private void setupBranchFilter() {
        updateBranchFilterOptions(
                new ArrayList<>()
        );

        actAdminBarberBranchFilter.setOnItemClickListener(
                (parent, view, position, id) -> {
                    if (position < 0
                            || position >= branchOptions.size()) {
                        return;
                    }

                    selectedBranchId =
                            branchOptions.get(position).id;

                    if (isDataReady) {
                        applyFilters();
                    }
                }
        );
    }

    private void updateBranchFilterOptions(
            @NonNull List<Branch> branches
    ) {
        branchOptions.clear();

        branchOptions.add(
                new BranchOption(
                        "",
                        "Tất cả chi nhánh"
                )
        );

        for (Branch branch : branches) {
            if (branch == null) {
                continue;
            }

            String branchId = branch.getId();

            if (branchId == null
                    || branchId.trim().isEmpty()) {
                continue;
            }

            String normalizedId =
                    branchId.trim();

            String branchName =
                    branch.getName();

            String label;

            if (branchName == null
                    || branchName.trim().isEmpty()) {
                label = "Mã chi nhánh: " + normalizedId;
            } else {
                label = branchName.trim()
                        + " (" + normalizedId + ")";
            }

            branchOptions.add(
                    new BranchOption(
                            normalizedId,
                            label
                    )
            );
        }

        List<String> labels =
                new ArrayList<>();

        String selectedLabel =
                "Tất cả chi nhánh";

        boolean selectedBranchExists =
                selectedBranchId.isEmpty();

        for (BranchOption option : branchOptions) {
            labels.add(option.label);

            if (!selectedBranchId.isEmpty()
                    && option.id.equalsIgnoreCase(
                    selectedBranchId
            )) {
                selectedBranchExists = true;
                selectedLabel = option.label;
            }
        }

        if (!selectedBranchExists) {
            selectedBranchId = "";
            selectedLabel = "Tất cả chi nhánh";
        }

        ArrayAdapter<String> dropdownAdapter =
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_list_item_1,
                        labels
                );

        actAdminBarberBranchFilter.setAdapter(
                dropdownAdapter
        );

        actAdminBarberBranchFilter.setText(
                selectedLabel,
                false
        );
    }

    private void setupListeners() {
        toolbarAdminBarberList.setNavigationOnClickListener(
                v -> getOnBackPressedDispatcher().onBackPressed()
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

        chipGroupAdminBarberStatus
                .setOnCheckedStateChangeListener(
                        (group, checkedIds) -> {
                            if (isDataReady) {
                                applyFilters();
                            }
                        }
                );

        btnAdminBarberRetry.setOnClickListener(
                v -> loadBarbers()
        );

        btnAdminAddBarber.setOnClickListener(
                v -> openAddBarber()
        );
    }

    private void loadBarbers() {
        if (!ensureAdminSession()) {
            return;
        }

        if (barberExecutor.isShutdown()) {
            return;
        }

        isDataReady = false;

        int currentRequestVersion =
                ++loadRequestVersion;

        txtAdminBarberResultCount.setText(
                "Đang tải danh sách Barber..."
        );

        showContentState(
                ContentState.LOADING
        );

        barberExecutor.execute(() -> {
            try {
                List<Branch> branches =
                        BranchRepository.getManagedBranches(
                                getApplicationContext()
                        );

                List<Barber> barbers =
                        BarberRepository.getManagedBarbers(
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

                    allBarbers.clear();
                    allBarbers.addAll(barbers);

                    updateBranchFilterOptions(
                            allBranches
                    );

                    barberAdapter.updateBranches(
                            allBranches
                    );

                    isDataReady = true;

                    applyFilters();
                });

            } catch (RuntimeException exception) {
                Log.e(
                        TAG,
                        "Không thể tải danh sách Barber.",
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
                chipGroupAdminBarberStatus
                        .getCheckedChipId();

        List<Barber> filteredBarbers =
                new ArrayList<>();

        for (Barber barber : allBarbers) {
            if (!matchesSearch(
                    barber,
                    searchQuery
            )) {
                continue;
            }

            if (!matchesBranch(
                    barber
            )) {
                continue;
            }

            if (!matchesStatus(
                    barber,
                    selectedStatusId
            )) {
                continue;
            }

            filteredBarbers.add(barber);
        }

        barberAdapter.updateBarbers(
                filteredBarbers
        );

        updateResultCount(
                filteredBarbers.size(),
                allBarbers.size(),
                searchQuery,
                selectedStatusId
        );

        if (filteredBarbers.isEmpty()) {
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
        if (edtAdminBarberSearch.getText() == null) {
            return "";
        }

        return edtAdminBarberSearch.getText()
                .toString()
                .trim()
                .toLowerCase(VIETNAM_LOCALE);
    }

    private boolean matchesSearch(
            @NonNull Barber barber,
            @NonNull String searchQuery
    ) {
        if (searchQuery.isEmpty()) {
            return true;
        }

        String name = normalizeSearchText(
                barber.getName()
        );

        String id = normalizeSearchText(
                barber.getId()
        );

        String phone = normalizeSearchText(
                barber.getPhone()
        );

        return name.contains(searchQuery)
                || id.contains(searchQuery)
                || phone.contains(searchQuery);
    }

    private String normalizeSearchText(
            @Nullable String value
    ) {
        if (value == null) {
            return "";
        }

        return value.trim()
                .toLowerCase(VIETNAM_LOCALE);
    }

    private boolean matchesBranch(
            @NonNull Barber barber
    ) {
        if (selectedBranchId.isEmpty()) {
            return true;
        }

        String barberBranchId =
                barber.getBranchId();

        return barberBranchId != null
                && barberBranchId.trim().equalsIgnoreCase(
                selectedBranchId
        );
    }

    private boolean matchesStatus(
            @NonNull Barber barber,
            int selectedStatusId
    ) {
        if (selectedStatusId
                == R.id.chipAdminBarberActive) {
            return barber.isActive();
        }

        if (selectedStatusId
                == R.id.chipAdminBarberInactive) {
            return barber.isInactive();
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
                        || !selectedBranchId.isEmpty()
                        || selectedStatusId
                        == R.id.chipAdminBarberActive
                        || selectedStatusId
                        == R.id.chipAdminBarberInactive;

        if (isFiltering) {
            txtAdminBarberResultCount.setText(
                    String.format(
                            VIETNAM_LOCALE,
                            "Hiển thị %d/%d Barber",
                            filteredCount,
                            totalCount
                    )
            );

            return;
        }

        txtAdminBarberResultCount.setText(
                String.format(
                        VIETNAM_LOCALE,
                        "%d Barber",
                        totalCount
                )
        );
    }

    private void showEmptyState(
            @NonNull String searchQuery,
            int selectedStatusId
    ) {
        if (allBarbers.isEmpty()) {
            txtAdminBarberEmptyTitle.setText(
                    "Chưa có Barber nào"
            );

            txtAdminBarberEmptyMessage.setText(
                    "Hiện chưa có nhân viên Barber "
                            + "được lưu trong dữ liệu quản trị "
                            + "trên thiết bị."
            );

        } else if (!searchQuery.isEmpty()
                || !selectedBranchId.isEmpty()
                || selectedStatusId
                != R.id.chipAdminBarberAll) {

            txtAdminBarberEmptyTitle.setText(
                    "Không tìm thấy Barber"
            );

            txtAdminBarberEmptyMessage.setText(
                    "Không có nhân viên phù hợp. "
                            + "Hãy thử thay đổi từ khóa, "
                            + "chi nhánh hoặc bộ lọc trạng thái."
            );

        } else {
            txtAdminBarberEmptyTitle.setText(
                    "Danh sách Barber trống"
            );

            txtAdminBarberEmptyMessage.setText(
                    "Chưa có nhân viên Barber nào "
                            + "để hiển thị."
            );
        }

        showContentState(
                ContentState.EMPTY
        );
    }

    private void handleLoadError() {
        isDataReady = false;

        allBarbers.clear();
        allBranches.clear();

        barberAdapter.clearBarbers();

        txtAdminBarberResultCount.setText(
                "Không thể tải danh sách Barber"
        );

        txtAdminBarberErrorMessage.setText(
                "Không thể đọc dữ liệu nhân viên "
                        + "hoặc chi nhánh đã lưu. "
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

        progressAdminBarberHeader.setVisibility(
                isLoading ? View.VISIBLE : View.GONE
        );

        recyclerAdminBarbers.setVisibility(
                isList ? View.VISIBLE : View.GONE
        );

        layoutAdminBarberLoading.setVisibility(
                isLoading ? View.VISIBLE : View.GONE
        );

        layoutAdminBarberUnavailable.setVisibility(
                View.GONE
        );

        layoutAdminBarberEmpty.setVisibility(
                isEmpty ? View.VISIBLE : View.GONE
        );

        layoutAdminBarberError.setVisibility(
                isError ? View.VISIBLE : View.GONE
        );
    }

    private void openBarberDetail(
            @Nullable Barber barber
    ) {
        if (!ensureAdminSession()) {
            return;
        }

        if (barber == null
                || barber.getId() == null
                || barber.getId().trim().isEmpty()) {

            Toast.makeText(
                    this,
                    "Không tìm thấy thông tin Barber.",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        Intent intent = new Intent(
                AdminBarberListActivity.this,
                AdminBarberDetailActivity.class
        );

        intent.putExtra(
                AdminBarberDetailActivity.EXTRA_BARBER_ID,
                barber.getId().trim()
        );

        startActivity(intent);
    }

    private void openAddBarber() {
        if (!ensureAdminSession()) {
            return;
        }

        Intent intent = new Intent(
                AdminBarberListActivity.this,
                AdminBarberFormActivity.class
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
                AdminBarberListActivity.this,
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
                STATE_SELECTED_BRANCH_ID,
                selectedBranchId
        );

        super.onSaveInstanceState(outState);
    }

    @Override
    protected void onDestroy() {
        barberExecutor.shutdownNow();

        super.onDestroy();
    }
}
