
package com.example.barber_shop.ui.guest.barber;

import android.content.Intent;
import android.os.Bundle;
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
import com.example.barber_shop.data.model.Barber;
import com.example.barber_shop.data.model.Branch;
import com.example.barber_shop.data.remote.dto.response.BarberResponse;
import com.example.barber_shop.data.remote.dto.response.BranchResponse;
import com.example.barber_shop.data.repository.BarberRepository;
import com.example.barber_shop.data.repository.BranchRepository;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

public class BarberListActivity extends AppCompatActivity {

    public static final String EXTRA_BRANCH_ID = "extra_branch_id";
    public static final String EXTRA_USE_SAMPLE_BARBERS = "extra_use_sample_barbers";

    private static final Pattern UUID_PATTERN = Pattern.compile(
            "^[0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}$"
    );

    private static final Locale VIETNAM_LOCALE = new Locale("vi", "VN");

    private MaterialToolbar toolbarBarbers;
    private TextInputEditText edtBarberSearch;
    private RecyclerView recyclerBarbers;
    private TextView txtBarbersSubtitle;
    private TextView txtBarberCount;
    private TextView txtEmptyBarbers;
    private ProgressBar progressBarbers;
    private MaterialButton btnRetryBarbers;
    private BarberAdapter barberAdapter;

    private final List<Barber> allBarbers = new ArrayList<>();
    private final List<BarberResponse> allPublicBarbers = new ArrayList<>();
    private final List<BranchResponse> publicBranches = new ArrayList<>();
    private final Map<String, String> publicBranchNames = new HashMap<>();

    private String currentBranchId;
    private boolean usingSampleBarbers = false;
    private boolean hasLoadedBarbers = false;
    private int loadVersion = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_guest_barber_list);

        setupWindowInsets();
        initViews();
        setupRecyclerView();
        setupListeners();

        if (!loadBarbers()) {
            return;
        }
    }

    private void setupWindowInsets() {
        View root = findViewById(R.id.barberListRoot);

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
        toolbarBarbers = findViewById(R.id.toolbarBarbers);
        edtBarberSearch = findViewById(R.id.edtBarberSearch);
        recyclerBarbers = findViewById(R.id.recyclerBarbers);
        txtBarbersSubtitle = findViewById(R.id.txtBarbersSubtitle);
        txtBarberCount = findViewById(R.id.txtBarberCount);
        txtEmptyBarbers = findViewById(R.id.txtEmptyBarbers);
        progressBarbers = findViewById(R.id.progressBarbers);
        btnRetryBarbers = findViewById(R.id.btnRetryBarbers);
    }

    private void setupRecyclerView() {
        barberAdapter = new BarberAdapter(this::openBarberDetail);

        recyclerBarbers.setLayoutManager(
                new LinearLayoutManager(this)
        );

        recyclerBarbers.setAdapter(barberAdapter);
    }

    private void setupListeners() {
        toolbarBarbers.setNavigationOnClickListener(v -> finish());

        edtBarberSearch.addTextChangedListener(new TextWatcher() {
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
                filterBarbers(s == null ? "" : s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        btnRetryBarbers.setOnClickListener(v -> loadBarbers());
    }

    private boolean loadBarbers() {
        int requestId = ++loadVersion;

        currentBranchId = normalizeId(
                getIntent() == null
                        ? null
                        : getIntent().getStringExtra(EXTRA_BRANCH_ID)
        );

        boolean useSampleRequested = getIntent() != null
                && getIntent().getBooleanExtra(
                EXTRA_USE_SAMPLE_BARBERS,
                false
        );

        usingSampleBarbers = currentBranchId != null
                && !isUuid(currentBranchId);

        if (currentBranchId == null && useSampleRequested) {
            usingSampleBarbers = true;
        }

        allBarbers.clear();
        allPublicBarbers.clear();
        publicBranches.clear();
        publicBranchNames.clear();
        barberAdapter.setPublicBranches(new ArrayList<>());
        barberAdapter.submitList(new ArrayList<>());
        hasLoadedBarbers = false;

        if (usingSampleBarbers && currentBranchId != null) {
            Branch demoBranch = BranchRepository.findById(currentBranchId);

            if (demoBranch == null) {
                Toast.makeText(
                        this,
                        "Không tìm thấy chi nhánh.",
                        Toast.LENGTH_SHORT
                ).show();
                finish();
                return false;
            }
        }

        showLoading();

        if (usingSampleBarbers) {
            loadSampleBarbers(requestId);
        } else if (currentBranchId == null) {
            loadPublicBranches(requestId);
        } else {
            loadPublicBranchById(requestId, currentBranchId);
        }

        return true;
    }

    private void loadSampleBarbers(int requestId) {
        if (!canApplyResult(requestId)) {
            return;
        }

        allBarbers.clear();

        if (currentBranchId == null) {
            allBarbers.addAll(BarberRepository.getSampleBarbers());
            txtBarbersSubtitle.setText(
                    "Danh sách Barber minh họa"
            );
        } else {
            Branch branch = BranchRepository.findById(currentBranchId);

            if (branch == null) {
                showLoadError("Không tìm thấy chi nhánh.");
                return;
            }

            txtBarbersSubtitle.setText("Barber tại " + branch.getName());
            allBarbers.addAll(
                    BarberRepository.getBarbersForBranch(currentBranchId)
            );
        }

        hasLoadedBarbers = true;
        filterBarbers(getSearchKeyword());
    }

    private void loadPublicBranches(int requestId) {
        txtBarbersSubtitle.setText(
                "Đang tải thông tin chi nhánh và Barber..."
        );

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

                            savePublicBranches(branches);
                            txtBarbersSubtitle.setText(
                                    "Lựa chọn thợ cắt tóc phù hợp với phong cách và nhu cầu của bạn."
                            );
                            loadPublicBarbers(requestId, null);
                        });
                    }

                    @Override
                    public void onError(@NonNull String message) {
                        runOnUiThread(() -> {
                            if (canApplyResult(requestId)) {
                                showLoadError(message);
                            }
                        });
                    }
                }
        );
    }

    private void loadPublicBranchById(
            int requestId,
            @NonNull String branchId
    ) {
        txtBarbersSubtitle.setText(
                "Đang tải Barber theo chi nhánh..."
        );

        BranchRepository.getPublicBranchById(
                branchId,
                new BranchRepository.PublicBranchCallback() {
                    @Override
                    public void onSuccess(@NonNull BranchResponse branch) {
                        runOnUiThread(() -> {
                            if (!canApplyResult(requestId)) {
                                return;
                            }

                            if (!branch.isActive()
                                    || isBlank(branch.getId())
                                    || !branchId.equalsIgnoreCase(branch.getId())) {
                                showLoadError(
                                        "Chi nhánh không hợp lệ hoặc không còn hoạt động."
                                );
                                return;
                            }

                            List<BranchResponse> branches = new ArrayList<>();
                            branches.add(branch);
                            savePublicBranches(branches);

                            txtBarbersSubtitle.setText(
                                    "Barber tại " + getDisplayText(
                                            branch.getName(),
                                            "chi nhánh đang xem"
                                    )
                            );

                            loadPublicBarbers(requestId, branchId);
                        });
                    }

                    @Override
                    public void onError(@NonNull String message) {
                        runOnUiThread(() -> {
                            if (canApplyResult(requestId)) {
                                showLoadError(message);
                            }
                        });
                    }
                }
        );
    }

    private void savePublicBranches(
            @Nullable List<BranchResponse> branches
    ) {
        publicBranches.clear();
        publicBranchNames.clear();

        if (branches != null) {
            for (BranchResponse branch : branches) {
                if (branch == null
                        || !branch.isActive()
                        || isBlank(branch.getId())
                        || isBlank(branch.getName())) {
                    continue;
                }

                publicBranches.add(branch);
                publicBranchNames.put(
                        normalizeKey(branch.getId()),
                        branch.getName().trim()
                );
            }
        }

        barberAdapter.setPublicBranches(
                new ArrayList<>(publicBranches)
        );
    }

    private void loadPublicBarbers(
            int requestId,
            @Nullable String branchId
    ) {
        BarberRepository.PublicBarbersCallback callback =
                new BarberRepository.PublicBarbersCallback() {
                    @Override
                    public void onSuccess(
                            @NonNull List<BarberResponse> barbers
                    ) {
                        runOnUiThread(() -> {
                            if (!canApplyResult(requestId)) {
                                return;
                            }

                            allPublicBarbers.clear();

                            for (BarberResponse barber : barbers) {
                                if (barber == null
                                        || !barber.isActive()
                                        || isBlank(barber.getId())
                                        || isBlank(barber.getName())
                                        || isBlank(barber.getBranchId())) {
                                    continue;
                                }

                                if (branchId != null
                                        && !branchId.equalsIgnoreCase(
                                        barber.getBranchId()
                                )) {
                                    continue;
                                }

                                allPublicBarbers.add(barber);
                            }

                            hasLoadedBarbers = true;
                            filterBarbers(getSearchKeyword());
                        });
                    }

                    @Override
                    public void onError(@NonNull String message) {
                        runOnUiThread(() -> {
                            if (canApplyResult(requestId)) {
                                showLoadError(message);
                            }
                        });
                    }
                };

        if (branchId == null) {
            BarberRepository.getPublicBarbers(callback);
        } else {
            BarberRepository.getPublicBarbersByBranch(branchId, callback);
        }
    }

    private void filterBarbers(@Nullable String keyword) {
        if (!hasLoadedBarbers) {
            return;
        }

        String normalizedKeyword = normalizeText(keyword);

        if (usingSampleBarbers) {
            List<Barber> filtered = new ArrayList<>();

            for (Barber barber : allBarbers) {
                if (barber == null) {
                    continue;
                }

                Branch branch = BranchRepository.findById(barber.getBranchId());
                String branchName = branch == null ? "" : branch.getName();

                if (normalizeText(barber.getName()).contains(normalizedKeyword)
                        || normalizeText(barber.getSpecialty()).contains(normalizedKeyword)
                        || normalizeText(branchName).contains(normalizedKeyword)) {
                    filtered.add(barber);
                }
            }

            updateBarberList(filtered);
            return;
        }

        List<BarberResponse> filtered = new ArrayList<>();

        for (BarberResponse barber : allPublicBarbers) {
            if (barber == null) {
                continue;
            }

            String branchName = publicBranchNames.get(
                    normalizeKey(barber.getBranchId())
            );

            if (normalizeText(barber.getName()).contains(normalizedKeyword)
                    || normalizeText(barber.getBio()).contains(normalizedKeyword)
                    || normalizeText(branchName).contains(normalizedKeyword)) {
                filtered.add(barber);
            }
        }

        updatePublicBarberList(filtered);
    }

    private void updateBarberList(@NonNull List<Barber> barbers) {
        barberAdapter.submitList(new ArrayList<>(barbers));
        updateListState(barbers.size());
    }

    private void updatePublicBarberList(
            @NonNull List<BarberResponse> barbers
    ) {
        barberAdapter.submitPublicBarbers(new ArrayList<>(barbers));
        updateListState(barbers.size());
    }

    private void updateListState(int count) {
        progressBarbers.setVisibility(View.GONE);
        btnRetryBarbers.setVisibility(View.GONE);
        recyclerBarbers.setVisibility(View.VISIBLE);

        txtBarberCount.setText(
                String.format(
                        VIETNAM_LOCALE,
                        usingSampleBarbers
                                ? "%d Barber (dữ liệu minh họa)"
                                : "%d Barber",
                        count
                )
        );

        if (count == 0) {
            if (!getSearchKeyword().isEmpty()) {
                txtEmptyBarbers.setText("Không tìm thấy Barber phù hợp.");
            } else if (currentBranchId != null) {
                txtEmptyBarbers.setText(
                        "Chưa có Barber tại chi nhánh này."
                );
            } else {
                txtEmptyBarbers.setText(
                        "Hiện chưa có Barber để hiển thị."
                );
            }

            txtEmptyBarbers.setVisibility(View.VISIBLE);
        } else {
            txtEmptyBarbers.setVisibility(View.GONE);
        }
    }

    private void showLoading() {
        progressBarbers.setVisibility(View.VISIBLE);
        recyclerBarbers.setVisibility(View.GONE);
        txtEmptyBarbers.setVisibility(View.GONE);
        btnRetryBarbers.setVisibility(View.GONE);
        txtBarberCount.setText("Đang tải danh sách Barber...");
    }

    private void showLoadError(@Nullable String message) {
        hasLoadedBarbers = false;
        allBarbers.clear();
        allPublicBarbers.clear();
        publicBranches.clear();
        publicBranchNames.clear();
        barberAdapter.setPublicBranches(new ArrayList<>());
        barberAdapter.submitList(new ArrayList<>());

        progressBarbers.setVisibility(View.GONE);
        recyclerBarbers.setVisibility(View.GONE);
        txtBarberCount.setText("Không thể tải danh sách Barber");
        txtEmptyBarbers.setText(
                getDisplayText(
                        message,
                        "Không thể lấy dữ liệu Barber. Vui lòng thử lại."
                )
        );
        txtEmptyBarbers.setVisibility(View.VISIBLE);
        btnRetryBarbers.setVisibility(View.VISIBLE);
    }

    @NonNull
    private String getSearchKeyword() {
        Editable input = edtBarberSearch.getText();
        return input == null ? "" : input.toString().trim();
    }

    @NonNull
    private String normalizeText(@Nullable String text) {
        String normalized = Normalizer.normalize(
                text == null ? "" : text.trim(),
                Normalizer.Form.NFD
        );

        return normalized
                .replaceAll("\\p{M}+", "")
                .replace('đ', 'd')
                .replace('Đ', 'D')
                .toLowerCase(Locale.ROOT);
    }

    @Nullable
    private String normalizeId(@Nullable String id) {
        return isBlank(id) ? null : id.trim();
    }

    @NonNull
    private String normalizeKey(@Nullable String id) {
        return id == null ? "" : id.trim().toLowerCase(Locale.ROOT);
    }

    private boolean isUuid(@Nullable String id) {
        return id != null && UUID_PATTERN.matcher(id).matches();
    }

    private boolean isBlank(@Nullable String text) {
        return text == null || text.trim().isEmpty();
    }

    @NonNull
    private String getDisplayText(
            @Nullable String value,
            @NonNull String fallback
    ) {
        return isBlank(value) ? fallback : value.trim();
    }

    private boolean canApplyResult(int requestId) {
        return requestId == loadVersion && !isFinishing() && !isDestroyed();
    }

    private void openBarberDetail(@NonNull Barber barber) {
        Intent intent = new Intent(
                BarberListActivity.this,
                BarberDetailActivity.class
        );

        intent.putExtra(
                BarberDetailActivity.EXTRA_BARBER_ID,
                barber.getId()
        );

        startActivity(intent);
    }

    @Override
    protected void onDestroy() {
        loadVersion++;
        super.onDestroy();
    }
}
