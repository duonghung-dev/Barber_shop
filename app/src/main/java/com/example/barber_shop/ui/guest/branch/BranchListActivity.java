
package com.example.barber_shop.ui.guest.branch;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.ProgressBar;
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
import com.example.barber_shop.data.model.Branch;
import com.example.barber_shop.data.remote.dto.response.BranchResponse;
import com.example.barber_shop.data.repository.BranchRepository;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class BranchListActivity extends AppCompatActivity {

    public static final String EXTRA_USE_SAMPLE_BRANCHES =
            "extra_use_sample_branches";

    private MaterialToolbar toolbarBranches;
    private TextInputEditText edtBranchSearch;
    private RecyclerView recyclerBranches;

    private TextView txtEmptyBranches;
    private TextView txtBranchCount;

    private ProgressBar progressBranches;
    private MaterialButton btnRetryBranches;

    private BranchAdapter branchAdapter;

    private final List<Branch> allBranches =
            new ArrayList<>();

    private final List<BranchResponse> allPublicBranches =
            new ArrayList<>();

    private boolean usingSampleBranches = false;
    private boolean hasLoadedBranches = false;

    private int loadVersion = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_guest_branch_list);

        setupWindowInsets();
        initViews();
        setupRecyclerView();
        setupListeners();
        loadBranches();
    }

    private void setupWindowInsets() {
        View root = findViewById(R.id.branchListRoot);

        if (root == null) {
            return;
        }

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (view, windowInsets) -> {

                    Insets insets = windowInsets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
                    );

                    view.setPadding(
                            insets.left,
                            insets.top,
                            insets.right,
                            insets.bottom
                    );

                    return windowInsets;
                }
        );
    }

    private void initViews() {
        toolbarBranches = findViewById(
                R.id.toolbarBranches
        );

        edtBranchSearch = findViewById(
                R.id.edtBranchSearch
        );

        recyclerBranches = findViewById(
                R.id.recyclerBranches
        );

        txtEmptyBranches = findViewById(
                R.id.txtEmptyBranches
        );

        txtBranchCount = findViewById(
                R.id.txtBranchCount
        );

        progressBranches = findViewById(
                R.id.progressBranches
        );

        btnRetryBranches = findViewById(
                R.id.btnRetryBranches
        );
    }

    private void setupRecyclerView() {
        branchAdapter = new BranchAdapter(
                this::openBranchDetail
        );

        recyclerBranches.setLayoutManager(
                new LinearLayoutManager(this)
        );

        recyclerBranches.setAdapter(
                branchAdapter
        );
    }

    private void setupListeners() {
        toolbarBranches.setNavigationOnClickListener(
                v -> finish()
        );

        edtBranchSearch.addTextChangedListener(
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
                        filterBranches(s.toString());
                    }

                    @Override
                    public void afterTextChanged(
                            Editable s
                    ) {
                    }
                }
        );

        btnRetryBranches.setOnClickListener(
                v -> loadBranches()
        );
    }

    private void loadBranches() {
        usingSampleBranches = getIntent() != null
                && getIntent().getBooleanExtra(
                EXTRA_USE_SAMPLE_BRANCHES,
                false
        );

        if (usingSampleBranches) {
            loadSampleBranches();
        } else {
            loadPublicBranches();
        }
    }

    private void loadSampleBranches() {
        loadVersion++;

        hasLoadedBranches = false;

        allBranches.clear();
        allPublicBranches.clear();

        showLoading();

        allBranches.addAll(
                BranchRepository.getSampleBranches()
        );

        hasLoadedBranches = true;

        filterBranches(getSearchKeyword());
    }

    private void loadPublicBranches() {
        final int requestId = ++loadVersion;

        hasLoadedBranches = false;

        allBranches.clear();
        allPublicBranches.clear();

        showLoading();

        BranchRepository.getPublicBranches(
                new BranchRepository.PublicBranchesCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull List<BranchResponse> branches
                    ) {
                        runOnUiThread(() -> {
                            if (!canApplyResult(requestId)) {
                                return;
                            }

                            allPublicBranches.clear();

                            for (BranchResponse branch : branches) {
                                if (branch == null
                                        || !branch.isActive()
                                        || isBlank(branch.getId())
                                        || isBlank(branch.getName())) {
                                    continue;
                                }

                                allPublicBranches.add(branch);
                            }

                            hasLoadedBranches = true;

                            filterBranches(
                                    getSearchKeyword()
                            );
                        });
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        runOnUiThread(() -> {
                            if (!canApplyResult(requestId)) {
                                return;
                            }

                            showLoadError(message);
                        });
                    }
                }
        );
    }

    private void filterBranches(
            @Nullable String keyword
    ) {
        if (!hasLoadedBranches) {
            return;
        }

        String query = normalizeText(keyword);

        if (usingSampleBranches) {
            List<Branch> filteredBranches =
                    new ArrayList<>();

            for (Branch branch : allBranches) {
                if (branch == null) {
                    continue;
                }

                String name = normalizeText(
                        branch.getName()
                );

                String address = normalizeText(
                        branch.getAddress()
                );

                if (name.contains(query)
                        || address.contains(query)) {
                    filteredBranches.add(branch);
                }
            }

            updateBranchList(filteredBranches);
            return;
        }

        List<BranchResponse> filteredBranches =
                new ArrayList<>();

        for (BranchResponse branch : allPublicBranches) {
            if (branch == null) {
                continue;
            }

            String name = normalizeText(
                    branch.getName()
            );

            String address = normalizeText(
                    branch.getAddress()
            );

            if (name.contains(query)
                    || address.contains(query)) {
                filteredBranches.add(branch);
            }
        }

        updatePublicBranchList(filteredBranches);
    }

    private void updateBranchList(
            @NonNull List<Branch> branches
    ) {
        branchAdapter.submitList(
                new ArrayList<>(branches)
        );

        updateListState(
                branches.size()
        );
    }

    private void updatePublicBranchList(
            @NonNull List<BranchResponse> branches
    ) {
        branchAdapter.submitPublicBranches(
                new ArrayList<>(branches)
        );

        updateListState(
                branches.size()
        );
    }

    private void updateListState(int branchCount) {
        progressBranches.setVisibility(
                View.GONE
        );

        btnRetryBranches.setVisibility(
                View.GONE
        );

        recyclerBranches.setVisibility(
                View.VISIBLE
        );

        txtBranchCount.setText(
                String.format(
                        new Locale("vi", "VN"),
                        "%d chi nhánh",
                        branchCount
                )
        );

        if (branchCount == 0) {
            String keyword = getSearchKeyword();

            if (!keyword.isEmpty()) {
                txtEmptyBranches.setText(
                        "Không tìm thấy chi nhánh phù hợp."
                );
            } else if (usingSampleBranches) {
                txtEmptyBranches.setText(
                        "Chưa có dữ liệu chi nhánh minh họa."
                );
            } else {
                txtEmptyBranches.setText(
                        "Hiện chưa có chi nhánh đang hoạt động."
                );
            }

            txtEmptyBranches.setVisibility(
                    View.VISIBLE
            );
        } else {
            txtEmptyBranches.setVisibility(
                    View.GONE
            );
        }
    }

    private void showLoading() {
        progressBranches.setVisibility(
                View.VISIBLE
        );

        recyclerBranches.setVisibility(
                View.GONE
        );

        txtEmptyBranches.setVisibility(
                View.GONE
        );

        btnRetryBranches.setVisibility(
                View.GONE
        );

        txtBranchCount.setText(
                "Đang tải danh sách chi nhánh..."
        );
    }

    private void showLoadError(
            @Nullable String message
    ) {
        hasLoadedBranches = false;

        allBranches.clear();
        allPublicBranches.clear();

        branchAdapter.submitList(
                new ArrayList<>()
        );

        progressBranches.setVisibility(
                View.GONE
        );

        recyclerBranches.setVisibility(
                View.GONE
        );

        txtBranchCount.setText(
                "Không thể tải danh sách chi nhánh"
        );

        txtEmptyBranches.setText(
                isBlank(message)
                        ? "Không thể lấy dữ liệu chi nhánh. "
                          + "Vui lòng thử lại."
                        : message
        );

        txtEmptyBranches.setVisibility(
                View.VISIBLE
        );

        btnRetryBranches.setVisibility(
                View.VISIBLE
        );
    }

    @NonNull
    private String getSearchKeyword() {
        Editable editable = edtBranchSearch.getText();

        if (editable == null) {
            return "";
        }

        return editable.toString().trim();
    }

    @NonNull
    private String normalizeText(
            @Nullable String value
    ) {
        String safeValue = value == null
                ? ""
                : value.trim();

        String normalized = Normalizer.normalize(
                safeValue,
                Normalizer.Form.NFD
        );

        return normalized
                .replaceAll("\\p{M}+", "")
                .replace('đ', 'd')
                .replace('Đ', 'D')
                .toLowerCase(Locale.ROOT);
    }

    private boolean isBlank(
            @Nullable String value
    ) {
        return value == null
                || value.trim().isEmpty();
    }

    private boolean canApplyResult(int requestId) {
        return requestId == loadVersion
                && !isFinishing()
                && !isDestroyed();
    }

    private void openBranchDetail(
            @NonNull Branch branch
    ) {
        Intent intent = new Intent(
                BranchListActivity.this,
                BranchDetailActivity.class
        );

        intent.putExtra(
                BranchDetailActivity.EXTRA_BRANCH_ID,
                branch.getId()
        );

        startActivity(intent);
    }

    @Override
    protected void onDestroy() {
        loadVersion++;
        super.onDestroy();
    }
}
