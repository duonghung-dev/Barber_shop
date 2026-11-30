
package com.example.barber_shop.ui.customer.service;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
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
import com.example.barber_shop.data.remote.dto.response.BarberResponse;
import com.example.barber_shop.data.remote.dto.response.BranchResponse;
import com.example.barber_shop.data.remote.dto.response.ServiceResponse;
import com.example.barber_shop.data.repository.BarberRepository;
import com.example.barber_shop.data.repository.BranchRepository;
import com.example.barber_shop.data.repository.ServiceRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputEditText;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

public class CustomerServiceListActivity extends AppCompatActivity {

    public static final String EXTRA_BRANCH_ID = "extra_branch_id";
    public static final String EXTRA_BARBER_ID = "extra_barber_id";
    public static final String EXTRA_BOOKING_MODE = "extra_booking_mode";
    public static final String EXTRA_INITIAL_SEARCH_KEYWORD =
            "extra_initial_search_keyword";

    private static final Pattern UUID_PATTERN = Pattern.compile(
            "^[0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}$"
    );

    private static final String CATEGORY_HAIRCUT = "Cắt tóc";
    private static final String CATEGORY_STYLING = "Tạo kiểu";
    private static final String CATEGORY_CARE = "Chăm sóc";
    private static final String CATEGORY_OTHER = "Khác";

    private MaterialToolbar toolbarCustomerServices;
    private TextInputEditText edtCustomerServiceSearch;
    private RecyclerView recyclerCustomerServices;
    private TextView txtCustomerServicesSubtitle;
    private TextView txtCustomerServiceCount;
    private TextView txtEmptyCustomerServices;
    private ChipGroup chipGroupCustomerServices;

    private CustomerServiceAdapter serviceAdapter;
    private SessionManager sessionManager;

    private final List<SalonService> allServices = new ArrayList<>();

    private String selectedCategory = "";
    private String currentBranchId;
    private String currentBarberId;
    private boolean bookingMode;
    private boolean isLoadingServices;
    private boolean isRedirectingToLogin;
    private String loadErrorMessage;
    private int loadRequestVersion;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);

        if (!sessionManager.isCustomer()
                || !sessionManager.hasAuthenticatedSession()) {
            openLogin();
            return;
        }

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_customer_service_list);

        setupWindowInsets();
        initViews();
        setupRecyclerView();
        setupListeners();
        applyInitialSearch();
        loadServices();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (isFinishing() || isRedirectingToLogin) {
            return;
        }

        ensureCustomerSession();
    }

    @Override
    protected void onDestroy() {
        loadRequestVersion++;
        super.onDestroy();
    }

    private void setupWindowInsets() {
        View root = findViewById(R.id.customerServiceListRoot);

        final int left = root.getPaddingLeft();
        final int top = root.getPaddingTop();
        final int right = root.getPaddingRight();
        final int bottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (view, windowInsets) -> {
                    Insets insets = windowInsets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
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

    private void initViews() {
        toolbarCustomerServices = findViewById(
                R.id.toolbarCustomerServices
        );
        edtCustomerServiceSearch = findViewById(
                R.id.edtCustomerServiceSearch
        );
        recyclerCustomerServices = findViewById(
                R.id.recyclerCustomerServices
        );
        txtCustomerServicesSubtitle = findViewById(
                R.id.txtCustomerServicesSubtitle
        );
        txtCustomerServiceCount = findViewById(
                R.id.txtCustomerServiceCount
        );
        txtEmptyCustomerServices = findViewById(
                R.id.txtEmptyCustomerServices
        );
        chipGroupCustomerServices = findViewById(
                R.id.chipGroupCustomerServices
        );
    }

    private void setupRecyclerView() {
        serviceAdapter = new CustomerServiceAdapter(
                this::openServiceDetail
        );

        recyclerCustomerServices.setLayoutManager(
                new LinearLayoutManager(this)
        );
        recyclerCustomerServices.setAdapter(serviceAdapter);
    }

    private boolean loadServices() {
        currentBranchId = normalizeId(
                getIntent().getStringExtra(EXTRA_BRANCH_ID)
        );
        currentBarberId = normalizeId(
                getIntent().getStringExtra(EXTRA_BARBER_ID)
        );
        bookingMode = getIntent().getBooleanExtra(
                EXTRA_BOOKING_MODE,
                false
        );

        if (currentBranchId != null
                && !isValidUuid(currentBranchId)) {
            showErrorAndFinish("Mã chi nhánh không hợp lệ.");
            return false;
        }

        if (currentBarberId != null
                && !isValidUuid(currentBarberId)) {
            showErrorAndFinish("Mã Barber không hợp lệ.");
            return false;
        }

        if (currentBranchId == null && currentBarberId == null) {
            txtCustomerServicesSubtitle.setText(
                    bookingMode
                            ? "Chọn dịch vụ để bắt đầu đặt lịch."
                            : "Chọn dịch vụ phù hợp với phong cách của bạn."
            );
        }

        startLoadServices();
        return true;
    }

    private void startLoadServices() {
        if (!ensureCustomerSession()) {
            return;
        }

        int version = ++loadRequestVersion;
        String userId = sessionManager.getUserId();

        showLoading();

        if (currentBarberId != null) {
            loadSelectedBarber(version, userId);
        } else if (currentBranchId != null) {
            loadSelectedBranch(version, userId, null);
        } else {
            loadBackendServices(version, userId, null);
        }
    }

    private void loadSelectedBarber(
            int version,
            @NonNull String userId
    ) {
        BarberRepository.getPublicBarberById(
                currentBarberId,
                new BarberRepository.PublicBarberCallback() {
                    @Override
                    public void onSuccess(@NonNull BarberResponse barber) {
                        if (!isCurrentRequest(version, userId)) {
                            return;
                        }

                        String barberBranchId = normalizeId(
                                barber.getBranchId()
                        );

                        if (!barber.isActive()
                                || !isValidUuid(barberBranchId)) {
                            showLoadError("Barber đã chọn hiện không khả dụng.");
                            return;
                        }

                        if (currentBranchId != null
                                && !currentBranchId.equalsIgnoreCase(
                                barberBranchId
                        )) {
                            showLoadError(
                                    "Barber không thuộc chi nhánh đã chọn."
                            );
                            return;
                        }

                        currentBranchId = barberBranchId;
                        loadSelectedBranch(version, userId, barber);
                    }

                    @Override
                    public void onError(@NonNull String message) {
                        if (isCurrentRequest(version, userId)) {
                            showLoadError(message);
                        }
                    }
                }
        );
    }

    private void loadSelectedBranch(
            int version,
            @NonNull String userId,
            @Nullable BarberResponse selectedBarber
    ) {
        BranchRepository.getPublicBranchById(
                currentBranchId,
                new BranchRepository.PublicBranchCallback() {
                    @Override
                    public void onSuccess(@NonNull BranchResponse branch) {
                        if (!isCurrentRequest(version, userId)) {
                            return;
                        }

                        if (!branch.isActive()) {
                            showLoadError(
                                    "Chi nhánh đã chọn hiện không hoạt động."
                            );
                            return;
                        }

                        String branchName = isBlank(branch.getName())
                                ? "chi nhánh đã chọn"
                                : branch.getName();

                        if (selectedBarber != null) {
                            String barberName = isBlank(selectedBarber.getName())
                                    ? "Barber đã chọn"
                                    : selectedBarber.getName();

                            txtCustomerServicesSubtitle.setText(
                                    "Chọn dịch vụ để đặt lịch với "
                                            + barberName + " tại " + branchName
                            );

                            loadBackendServices(
                                    version,
                                    userId,
                                    toServiceIds(selectedBarber.getServiceIds())
                            );
                            return;
                        }

                        txtCustomerServicesSubtitle.setText(
                                bookingMode
                                        ? "Chọn dịch vụ để đặt lịch tại " + branchName
                                        : "Dịch vụ tại " + branchName
                        );

                        loadBranchBarberServices(version, userId);
                    }

                    @Override
                    public void onError(@NonNull String message) {
                        if (isCurrentRequest(version, userId)) {
                            showLoadError(message);
                        }
                    }
                }
        );
    }

    private void loadBranchBarberServices(
            int version,
            @NonNull String userId
    ) {
        BarberRepository.getPublicBarbersByBranch(
                currentBranchId,
                new BarberRepository.PublicBarbersCallback() {
                    @Override
                    public void onSuccess(@NonNull List<BarberResponse> barbers) {
                        if (!isCurrentRequest(version, userId)) {
                            return;
                        }

                        Set<String> allowedServiceIds = new HashSet<>();

                        for (BarberResponse barber : barbers) {
                            if (barber != null && barber.isActive()) {
                                allowedServiceIds.addAll(
                                        toServiceIds(barber.getServiceIds())
                                );
                            }
                        }

                        loadBackendServices(
                                version,
                                userId,
                                allowedServiceIds
                        );
                    }

                    @Override
                    public void onError(@NonNull String message) {
                        if (isCurrentRequest(version, userId)) {
                            showLoadError(message);
                        }
                    }
                }
        );
    }

    private void loadBackendServices(
            int version,
            @NonNull String userId,
            @Nullable Set<String> allowedServiceIds
    ) {
        if (allowedServiceIds != null && allowedServiceIds.isEmpty()) {
            completeLoad(new ArrayList<>());
            return;
        }

        ServiceRepository.getPublicServices(
                new ServiceRepository.PublicServicesCallback() {
                    @Override
                    public void onSuccess(@NonNull List<ServiceResponse> services) {
                        if (!isCurrentRequest(version, userId)) {
                            return;
                        }

                        List<SalonService> mapped = new ArrayList<>();

                        for (ServiceResponse response : services) {
                            if (response == null
                                    || !response.isActive()
                                    || !isValidUuid(response.getId())) {
                                continue;
                            }

                            if (allowedServiceIds != null
                                    && !allowedServiceIds.contains(
                                    response.getId().toLowerCase(Locale.ROOT)
                            )) {
                                continue;
                            }

                            mapped.add(toSalonService(response));
                        }

                        completeLoad(mapped);
                    }

                    @Override
                    public void onError(@NonNull String message) {
                        if (isCurrentRequest(version, userId)) {
                            showLoadError(message);
                        }
                    }
                }
        );
    }

    @NonNull
    private Set<String> toServiceIds(@Nullable List<String> ids) {
        Set<String> result = new HashSet<>();

        if (ids != null) {
            for (String id : ids) {
                if (isValidUuid(id)) {
                    result.add(id.trim().toLowerCase(Locale.ROOT));
                }
            }
        }

        return result;
    }

    @NonNull
    private SalonService toSalonService(
            @NonNull ServiceResponse response
    ) {
        String name = isBlank(response.getName())
                ? "Dịch vụ"
                : response.getName();

        return new SalonService(
                response.getId(),
                name,
                inferCategory(name),
                response.getDescription() == null
                        ? ""
                        : response.getDescription(),
                response.getDurationMinutes(),
                response.getPrice(),
                R.drawable.ic_splash_scissors,
                SalonService.STATUS_ACTIVE
        );
    }

    @NonNull
    private String inferCategory(@Nullable String name) {
        String value = normalizeText(name);

        if (value.contains("cat toc")
                || value.contains("haircut")
                || value.contains("fade")
                || value.contains("taper")
                || value.contains("undercut")) {
            return CATEGORY_HAIRCUT;
        }

        if (value.contains("tao kieu")
                || value.contains("uon")
                || value.contains("nhuom")
                || value.contains("pomade")
                || value.contains("styling")
                || value.contains("dye")) {
            return CATEGORY_STYLING;
        }

        if (value.contains("goi")
                || value.contains("cham soc")
                || value.contains("duong")
                || value.contains("phuc hoi")
                || value.contains("massage")
                || value.contains("cao rau")
                || value.contains("shave")
                || value.contains("wash")
                || value.contains("spa")) {
            return CATEGORY_CARE;
        }

        return CATEGORY_OTHER;
    }

    private void showLoading() {
        isLoadingServices = true;
        loadErrorMessage = null;
        allServices.clear();
        serviceAdapter.submitList(new ArrayList<>());

        txtCustomerServiceCount.setText("Đang tải dịch vụ...");
        txtEmptyCustomerServices.setText("Đang tải dịch vụ...");
        txtEmptyCustomerServices.setVisibility(View.VISIBLE);
        txtEmptyCustomerServices.setOnClickListener(null);
        txtEmptyCustomerServices.setClickable(false);
    }

    private void completeLoad(@NonNull List<SalonService> services) {
        isLoadingServices = false;
        loadErrorMessage = null;
        allServices.clear();
        allServices.addAll(services);
        filterServices();
    }

    private void showLoadError(@NonNull String message) {
        isLoadingServices = false;
        loadErrorMessage = isBlank(message)
                ? "Không thể tải dịch vụ từ Backend."
                : message;
        allServices.clear();
        updateServiceList(new ArrayList<>());
    }

    private void setupListeners() {
        toolbarCustomerServices.setNavigationOnClickListener(
                v -> finish()
        );

        edtCustomerServiceSearch.addTextChangedListener(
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
                    public void afterTextChanged(Editable s) {
                    }
                }
        );

        chipGroupCustomerServices.setOnCheckedStateChangeListener(
                (group, checkedIds) -> {
                    if (checkedIds.isEmpty()) {
                        return;
                    }

                    int checkedId = checkedIds.get(0);

                    if (checkedId == R.id.chipCustomerHaircut) {
                        selectedCategory = CATEGORY_HAIRCUT;
                    } else if (checkedId == R.id.chipCustomerStyling) {
                        selectedCategory = CATEGORY_STYLING;
                    } else if (checkedId == R.id.chipCustomerCare) {
                        selectedCategory = CATEGORY_CARE;
                    } else {
                        selectedCategory = "";
                    }

                    filterServices();
                }
        );
    }

    private void applyInitialSearch() {
        String keyword = getIntent().getStringExtra(
                EXTRA_INITIAL_SEARCH_KEYWORD
        );

        if (!isBlank(keyword)) {
            edtCustomerServiceSearch.setText(keyword);
            edtCustomerServiceSearch.setSelection(keyword.length());
        }
    }

    private void filterServices() {
        if (isLoadingServices) {
            return;
        }

        Editable input = edtCustomerServiceSearch.getText();
        String keyword = input == null
                ? ""
                : input.toString().trim();
        String normalizedKeyword = normalizeText(keyword);

        List<SalonService> filtered = new ArrayList<>();

        for (SalonService service : allServices) {
            boolean matchesCategory = selectedCategory.isEmpty()
                    || selectedCategory.equals(service.getCategory());
            boolean matchesKeyword = normalizeText(service.getName())
                    .contains(normalizedKeyword)
                    || normalizeText(service.getDescription())
                    .contains(normalizedKeyword);

            if (matchesCategory && matchesKeyword) {
                filtered.add(service);
            }
        }

        updateServiceList(filtered);
    }

    private void updateServiceList(@NonNull List<SalonService> services) {
        serviceAdapter.submitList(new ArrayList<>(services));

        txtCustomerServiceCount.setText(
                String.format(
                        Locale.getDefault(),
                        "%d dịch vụ",
                        services.size()
                )
        );

        if (loadErrorMessage != null) {
            txtEmptyCustomerServices.setText(
                    loadErrorMessage + "\nChạm để thử lại."
            );
            txtEmptyCustomerServices.setVisibility(View.VISIBLE);
            txtEmptyCustomerServices.setClickable(true);
            txtEmptyCustomerServices.setOnClickListener(
                    v -> startLoadServices()
            );
            return;
        }

        txtEmptyCustomerServices.setOnClickListener(null);
        txtEmptyCustomerServices.setClickable(false);

        if (services.isEmpty()) {
            txtEmptyCustomerServices.setText(
                    allServices.isEmpty()
                            ? "Hiện chưa có dịch vụ phù hợp tại đây."
                            : "Không tìm thấy dịch vụ phù hợp."
            );
            txtEmptyCustomerServices.setVisibility(View.VISIBLE);
        } else {
            txtEmptyCustomerServices.setVisibility(View.GONE);
        }
    }

    private void openServiceDetail(@Nullable SalonService service) {
        if (service == null || !ensureCustomerSession()) {
            return;
        }

        Intent intent = new Intent(
                this,
                CustomerServiceDetailActivity.class
        );
        intent.putExtra(
                CustomerServiceDetailActivity.EXTRA_SERVICE_ID,
                service.getId()
        );

        if (currentBranchId != null) {
            intent.putExtra(
                    CustomerServiceDetailActivity.EXTRA_BRANCH_ID,
                    currentBranchId
            );
        }

        if (currentBarberId != null) {
            intent.putExtra(
                    CustomerServiceDetailActivity.EXTRA_BARBER_ID,
                    currentBarberId
            );
        }

        intent.putExtra(
                CustomerServiceDetailActivity.EXTRA_BOOKING_MODE,
                bookingMode
        );

        startActivity(intent);
    }

    private boolean ensureCustomerSession() {
        if (sessionManager.isCustomer()
                && sessionManager.hasAuthenticatedSession()) {
            return true;
        }

        openLogin();
        return false;
    }

    private boolean isCurrentRequest(
            int version,
            @NonNull String userId
    ) {
        return !isFinishing()
                && !isDestroyed()
                && !isRedirectingToLogin
                && loadRequestVersion == version
                && sessionManager.isCustomer()
                && sessionManager.hasAuthenticatedSession()
                && userId.equals(sessionManager.getUserId());
    }

    @Nullable
    private String normalizeId(@Nullable String value) {
        return isBlank(value) ? null : value.trim();
    }

    private boolean isValidUuid(@Nullable String value) {
        return value != null
                && UUID_PATTERN.matcher(value.trim()).matches();
    }

    @NonNull
    private String normalizeText(@Nullable String text) {
        if (text == null) {
            return "";
        }

        String normalized = Normalizer.normalize(
                text,
                Normalizer.Form.NFD
        );

        return normalized.replaceAll("\\p{M}+", "")
                .replace('đ', 'd')
                .replace('Đ', 'D')
                .toLowerCase(Locale.ROOT);
    }

    private boolean isBlank(@Nullable String value) {
        return value == null || value.trim().isEmpty();
    }

    private void showErrorAndFinish(@NonNull String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
        finish();
    }

    private void openLogin() {
        if (isRedirectingToLogin) {
            return;
        }

        isRedirectingToLogin = true;

        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK
        );
        startActivity(intent);
        finish();
    }
}
