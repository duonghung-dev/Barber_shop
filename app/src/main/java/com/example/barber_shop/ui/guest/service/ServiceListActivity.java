
package com.example.barber_shop.ui.guest.service;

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
import com.example.barber_shop.data.model.Branch;
import com.example.barber_shop.data.model.SalonService;
import com.example.barber_shop.data.remote.dto.response.BarberResponse;
import com.example.barber_shop.data.remote.dto.response.BranchResponse;
import com.example.barber_shop.data.remote.dto.response.ServiceResponse;
import com.example.barber_shop.data.repository.BarberRepository;
import com.example.barber_shop.data.repository.BranchRepository;
import com.example.barber_shop.data.repository.ServiceRepository;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputEditText;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

public class ServiceListActivity extends AppCompatActivity {

    public static final String EXTRA_BRANCH_ID = "extra_branch_id";

    private static final Pattern UUID_PATTERN = Pattern.compile(
            "^[0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}$"
    );

    private MaterialToolbar toolbarServices;
    private TextInputEditText edtServiceSearch;
    private RecyclerView recyclerServices;

    private TextView txtServicesSubtitle;
    private TextView txtServiceCount;
    private TextView txtEmptyServices;

    private ProgressBar progressServices;
    private MaterialButton btnRetryServices;

    private ChipGroup chipGroupServices;
    private Chip chipAllServices;
    private Chip chipHaircut;
    private Chip chipStyling;
    private Chip chipCare;

    private ServiceAdapter serviceAdapter;

    private final List<SalonService> allServices =
            new ArrayList<>();

    private final List<ServiceResponse> allPublicServices =
            new ArrayList<>();

    private String selectedCategory = "";
    private String currentBranchId;

    private boolean usingDemoServices = false;
    private boolean hasLoadedServices = false;

    private int loadVersion = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_guest_service_list);

        setupWindowInsets();
        initViews();
        setupRecyclerView();
        setupListeners();

        loadServices();
    }

    private void setupWindowInsets() {
        View root = findViewById(R.id.serviceListRoot);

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
        toolbarServices = findViewById(R.id.toolbarServices);

        edtServiceSearch = findViewById(R.id.edtServiceSearch);
        recyclerServices = findViewById(R.id.recyclerServices);

        txtServicesSubtitle = findViewById(
                R.id.txtServicesSubtitle
        );

        txtServiceCount = findViewById(
                R.id.txtServiceCount
        );

        txtEmptyServices = findViewById(
                R.id.txtEmptyServices
        );

        progressServices = findViewById(
                R.id.progressServices
        );

        btnRetryServices = findViewById(
                R.id.btnRetryServices
        );

        chipGroupServices = findViewById(
                R.id.chipGroupServices
        );

        chipAllServices = findViewById(
                R.id.chipAllServices
        );

        chipHaircut = findViewById(
                R.id.chipHaircut
        );

        chipStyling = findViewById(
                R.id.chipStyling
        );

        chipCare = findViewById(
                R.id.chipCare
        );
    }

    private void setupRecyclerView() {
        serviceAdapter = new ServiceAdapter(
                this::openServiceDetail
        );

        recyclerServices.setLayoutManager(
                new LinearLayoutManager(this)
        );

        recyclerServices.setAdapter(serviceAdapter);
    }

    private void setupListeners() {
        toolbarServices.setNavigationOnClickListener(
                v -> finish()
        );

        edtServiceSearch.addTextChangedListener(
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
                        filterServices();
                    }

                    @Override
                    public void afterTextChanged(
                            Editable s
                    ) {
                    }
                }
        );

        chipGroupServices.setOnCheckedStateChangeListener(
                (group, checkedIds) -> {
                    if (checkedIds.isEmpty()) {
                        return;
                    }

                    int checkedId = checkedIds.get(0);

                    if (checkedId == R.id.chipHaircut) {
                        selectedCategory = "Cắt tóc";
                    } else if (checkedId == R.id.chipStyling) {
                        selectedCategory = "Tạo kiểu";
                    } else if (checkedId == R.id.chipCare) {
                        selectedCategory = "Chăm sóc";
                    } else {
                        selectedCategory = "";
                    }

                    filterServices();
                }
        );

        btnRetryServices.setOnClickListener(
                v -> loadServices()
        );
    }

    private boolean loadServices() {
        int requestId = ++loadVersion;

        currentBranchId = getIntent().getStringExtra(
                EXTRA_BRANCH_ID
        );

        if (currentBranchId != null) {
            currentBranchId = currentBranchId.trim();

            if (currentBranchId.isEmpty()) {
                currentBranchId = null;
            }
        }

        allServices.clear();
        allPublicServices.clear();

        hasLoadedServices = false;

        showLoading();

        if (currentBranchId == null) {
            usingDemoServices = false;

            setCategoryFiltersAvailable(false);

            txtServicesSubtitle.setText(
                    "Lựa chọn dịch vụ phù hợp với phong cách của bạn. "
                            + "Bộ lọc danh mục hiện chưa khả dụng."
            );

            loadPublicServices(
                    requestId,
                    null
            );

            return true;
        }

        if (UUID_PATTERN.matcher(currentBranchId).matches()) {
            usingDemoServices = false;

            setCategoryFiltersAvailable(false);

            loadPublicServicesForBranch(
                    requestId,
                    currentBranchId
            );

            return true;
        }

        Branch demoBranch = BranchRepository.findById(
                currentBranchId
        );

        if (demoBranch == null) {
            Toast.makeText(
                    this,
                    "Không tìm thấy chi nhánh.",
                    Toast.LENGTH_SHORT
            ).show();

            finish();
            return false;
        }

        usingDemoServices = true;

        setCategoryFiltersAvailable(true);

        txtServicesSubtitle.setText(
                "Dịch vụ tại " + demoBranch.getName()
        );

        allServices.addAll(
                ServiceRepository.getServicesForBranch(
                        currentBranchId
                )
        );

        hasLoadedServices = true;

        filterServices();

        return true;
    }

    private void loadPublicServicesForBranch(
            int requestId,
            @NonNull String branchId
    ) {
        txtServicesSubtitle.setText(
                "Đang tải dịch vụ theo chi nhánh..."
        );

        BranchRepository.getPublicBranchById(
                branchId,
                new BranchRepository.PublicBranchCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull BranchResponse branch
                    ) {
                        runOnUiThread(() -> {
                            if (!canApplyResult(requestId)) {
                                return;
                            }

                            String branchName = branch.getName();

                            if (isBlank(branchName)) {
                                branchName = "chi nhánh này";
                            }

                            txtServicesSubtitle.setText(
                                    "Dịch vụ do Barber đang hoạt động "
                                            + "tại "
                                            + branchName
                                            + " thực hiện"
                            );

                            loadAssignedBranchServices(
                                    requestId,
                                    branchId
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

    private void loadAssignedBranchServices(
            int requestId,
            @NonNull String branchId
    ) {
        BarberRepository.getPublicBarbersByBranch(
                branchId,
                new BarberRepository.PublicBarbersCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull List<BarberResponse> barbers
                    ) {
                        runOnUiThread(() -> {
                            if (!canApplyResult(requestId)) {
                                return;
                            }

                            Set<String> assignedServiceIds =
                                    new HashSet<>();

                            for (BarberResponse barber : barbers) {
                                if (barber == null
                                        || !barber.isActive()) {
                                    continue;
                                }

                                for (String serviceId :
                                        barber.getServiceIds()) {

                                    if (!isBlank(serviceId)) {
                                        assignedServiceIds.add(
                                                serviceId.trim()
                                                        .toLowerCase(
                                                                Locale.ROOT
                                                        )
                                        );
                                    }
                                }
                            }

                            loadPublicServices(
                                    requestId,
                                    assignedServiceIds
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

    private void loadPublicServices(
            int requestId,
            @Nullable Set<String> allowedServiceIds
    ) {
        ServiceRepository.getPublicServices(
                new ServiceRepository.PublicServicesCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull List<ServiceResponse> services
                    ) {
                        runOnUiThread(() -> {
                            if (!canApplyResult(requestId)) {
                                return;
                            }

                            allPublicServices.clear();

                            for (ServiceResponse service : services) {
                                if (service == null
                                        || !service.isActive()
                                        || isBlank(service.getId())
                                        || isBlank(service.getName())) {
                                    continue;
                                }

                                if (allowedServiceIds != null) {
                                    String normalizedId =
                                            service.getId()
                                                    .trim()
                                                    .toLowerCase(
                                                            Locale.ROOT
                                                    );

                                    if (!allowedServiceIds.contains(
                                            normalizedId
                                    )) {
                                        continue;
                                    }
                                }

                                allPublicServices.add(service);
                            }

                            hasLoadedServices = true;

                            filterServices();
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

    private void setCategoryFiltersAvailable(
            boolean available
    ) {
        selectedCategory = "";

        chipGroupServices.check(
                R.id.chipAllServices
        );

        chipAllServices.setEnabled(true);

        chipHaircut.setEnabled(available);
        chipStyling.setEnabled(available);
        chipCare.setEnabled(available);

        String description = available
                ? "Lọc dịch vụ theo danh mục"
                : "Bộ lọc danh mục chưa khả dụng "
                  + "vì Backend chưa cung cấp danh mục dịch vụ";

        chipGroupServices.setContentDescription(
                description
        );
    }

    private void filterServices() {
        if (!hasLoadedServices) {
            return;
        }

        Editable input = edtServiceSearch.getText();

        String keyword = input == null
                ? ""
                : input.toString().trim();

        String normalizedKeyword = normalizeText(keyword);

        if (usingDemoServices) {
            List<SalonService> filtered =
                    new ArrayList<>();

            for (SalonService service : allServices) {
                if (service == null) {
                    continue;
                }

                boolean matchesCategory =
                        selectedCategory.isEmpty()
                                || selectedCategory.equals(
                                service.getCategory()
                        );

                boolean matchesKeyword =
                        normalizeText(service.getName())
                                .contains(normalizedKeyword)
                                || normalizeText(
                                service.getDescription()
                        ).contains(normalizedKeyword);

                if (matchesCategory && matchesKeyword) {
                    filtered.add(service);
                }
            }

            updateServiceList(filtered);

            return;
        }

        List<ServiceResponse> filtered =
                new ArrayList<>();

        for (ServiceResponse service : allPublicServices) {
            if (service == null) {
                continue;
            }

            boolean matchesKeyword =
                    normalizeText(service.getName())
                            .contains(normalizedKeyword)
                            || normalizeText(
                            service.getDescription()
                    ).contains(normalizedKeyword);

            if (matchesKeyword) {
                filtered.add(service);
            }
        }

        updatePublicServiceList(filtered);
    }

    @NonNull
    private String normalizeText(
            @Nullable String text
    ) {
        String safeText = text == null ? "" : text;

        String normalized = Normalizer.normalize(
                safeText,
                Normalizer.Form.NFD
        );

        return normalized
                .replaceAll("\\p{M}+", "")
                .replace('đ', 'd')
                .replace('Đ', 'D')
                .toLowerCase(Locale.ROOT);
    }

    private void updateServiceList(
            @NonNull List<SalonService> services
    ) {
        serviceAdapter.submitList(
                new ArrayList<>(services)
        );

        updateListState(services.size());
    }

    private void updatePublicServiceList(
            @NonNull List<ServiceResponse> services
    ) {
        serviceAdapter.submitPublicServices(services);

        updateListState(services.size());
    }

    private void updateListState(int serviceCount) {
        progressServices.setVisibility(View.GONE);
        btnRetryServices.setVisibility(View.GONE);

        recyclerServices.setVisibility(View.VISIBLE);

        txtServiceCount.setText(
                String.format(
                        Locale.getDefault(),
                        "%d dịch vụ",
                        serviceCount
                )
        );

        if (serviceCount == 0) {
            String keyword = edtServiceSearch.getText() == null
                    ? ""
                    : edtServiceSearch.getText()
                    .toString()
                    .trim();

            if (!keyword.isEmpty()) {
                txtEmptyServices.setText(
                        "Không tìm thấy dịch vụ phù hợp."
                );
            } else if (currentBranchId != null
                    && !usingDemoServices) {
                txtEmptyServices.setText(
                        "Chưa có dịch vụ được phân công cho "
                                + "Barber đang hoạt động tại chi nhánh."
                );
            } else {
                txtEmptyServices.setText(
                        "Hiện chưa có dịch vụ để hiển thị."
                );
            }

            txtEmptyServices.setVisibility(View.VISIBLE);
        } else {
            txtEmptyServices.setVisibility(View.GONE);
        }
    }

    private void showLoading() {
        progressServices.setVisibility(View.VISIBLE);

        btnRetryServices.setVisibility(View.GONE);
        txtEmptyServices.setVisibility(View.GONE);

        recyclerServices.setVisibility(View.GONE);

        txtServiceCount.setText(
                "Đang tải dữ liệu dịch vụ..."
        );
    }

    private void showLoadError(
            @Nullable String message
    ) {
        hasLoadedServices = false;

        allServices.clear();
        allPublicServices.clear();

        serviceAdapter.submitList(
                new ArrayList<>()
        );

        progressServices.setVisibility(View.GONE);
        recyclerServices.setVisibility(View.GONE);

        txtServiceCount.setText(
                "Không thể tải danh sách dịch vụ"
        );

        txtEmptyServices.setText(
                isBlank(message)
                        ? "Không thể lấy dữ liệu dịch vụ. "
                          + "Vui lòng thử lại."
                        : message
        );

        txtEmptyServices.setVisibility(View.VISIBLE);
        btnRetryServices.setVisibility(View.VISIBLE);
    }

    private boolean canApplyResult(int requestId) {
        return requestId == loadVersion
                && !isFinishing()
                && !isDestroyed();
    }

    private boolean isBlank(
            @Nullable String value
    ) {
        return value == null
                || value.trim().isEmpty();
    }

    private void openServiceDetail(
            @NonNull SalonService service
    ) {
        Intent intent = new Intent(
                ServiceListActivity.this,
                ServiceDetailActivity.class
        );

        intent.putExtra(
                ServiceDetailActivity.EXTRA_SERVICE_ID,
                service.getId()
        );

        String branchId = getIntent().getStringExtra(
                EXTRA_BRANCH_ID
        );

        if (branchId != null) {
            intent.putExtra(
                    ServiceDetailActivity.EXTRA_BRANCH_ID,
                    branchId
            );
        }

        startActivity(intent);
    }

    @Override
    protected void onDestroy() {
        loadVersion++;
        super.onDestroy();
    }
}
