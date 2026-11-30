
package com.example.barber_shop.ui.customer.branch;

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
import com.example.barber_shop.data.model.Branch;
import com.example.barber_shop.data.remote.dto.response.BarberResponse;
import com.example.barber_shop.data.remote.dto.response.BranchResponse;
import com.example.barber_shop.data.remote.dto.response.ServiceResponse;
import com.example.barber_shop.data.repository.BarberRepository;
import com.example.barber_shop.data.repository.BranchRepository;
import com.example.barber_shop.data.repository.ServiceRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.textfield.TextInputEditText;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

public class CustomerBranchListActivity extends AppCompatActivity {

    public static final String EXTRA_SERVICE_ID =
            "extra_service_id";

    public static final String EXTRA_BOOKING_MODE =
            "extra_booking_mode";

    private static final Pattern UUID_PATTERN = Pattern.compile(
            "^[0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}$"
    );

    private MaterialToolbar toolbarCustomerBranches;
    private TextInputEditText edtCustomerBranchSearch;
    private RecyclerView recyclerCustomerBranches;
    private TextView txtEmptyCustomerBranches;
    private TextView txtCustomerBranchCount;

    private CustomerBranchAdapter branchAdapter;
    private SessionManager sessionManager;

    private final List<Branch> allBranches = new ArrayList<>();

    private String currentServiceId;
    private ServiceResponse currentService;
    private boolean bookingMode;
    private boolean isLoading;
    private boolean isRedirectingToLogin;
    private String loadErrorMessage;
    private int loadRequestVersion;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);

        if (!ensureCustomerSession()) {
            return;
        }

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_customer_branch_list);

        setupWindowInsets();
        initViews();
        setupRecyclerView();
        setupListeners();

        if (readIntentData()) {
            startLoadBranches();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (!isFinishing() && !isRedirectingToLogin) {
            ensureCustomerSession();
        }
    }

    @Override
    protected void onDestroy() {
        loadRequestVersion++;
        super.onDestroy();
    }

    private void setupWindowInsets() {
        View root = findViewById(
                R.id.customerBranchListRoot
        );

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
        toolbarCustomerBranches = findViewById(
                R.id.toolbarCustomerBranches
        );

        edtCustomerBranchSearch = findViewById(
                R.id.edtCustomerBranchSearch
        );

        recyclerCustomerBranches = findViewById(
                R.id.recyclerCustomerBranches
        );

        txtEmptyCustomerBranches = findViewById(
                R.id.txtEmptyCustomerBranches
        );

        txtCustomerBranchCount = findViewById(
                R.id.txtCustomerBranchCount
        );
    }

    private void setupRecyclerView() {
        branchAdapter = new CustomerBranchAdapter(
                this::openBranchDetail
        );

        recyclerCustomerBranches.setLayoutManager(
                new LinearLayoutManager(this)
        );

        recyclerCustomerBranches.setAdapter(branchAdapter);

        recyclerCustomerBranches.addOnChildAttachStateChangeListener(
                new RecyclerView.OnChildAttachStateChangeListener() {

                    @Override
                    public void onChildViewAttachedToWindow(
                            @NonNull View view
                    ) {
                        View rating = view.findViewById(
                                R.id.txtCustomerBranchRating
                        );

                        if (rating != null) {
                            rating.setVisibility(View.GONE);
                        }
                    }

                    @Override
                    public void onChildViewDetachedFromWindow(
                            @NonNull View view
                    ) {
                    }
                }
        );
    }

    private boolean readIntentData() {
        currentServiceId = normalizeId(
                getIntent().getStringExtra(EXTRA_SERVICE_ID)
        );

        bookingMode = getIntent().getBooleanExtra(
                EXTRA_BOOKING_MODE,
                false
        );

        if (currentServiceId != null
                && !isValidUuid(currentServiceId)) {
            showErrorAndFinish(
                    "Mã dịch vụ không đúng định dạng UUID."
            );
            return false;
        }

        if (bookingMode) {
            toolbarCustomerBranches.setSubtitle(
                    "Chọn chi nhánh để tiếp tục đặt lịch"
            );
        } else {
            toolbarCustomerBranches.setSubtitle(null);
        }

        return true;
    }

    private void startLoadBranches() {
        if (!ensureCustomerSession()) {
            return;
        }

        int version = ++loadRequestVersion;
        String userId = sessionManager.getUserId();

        currentService = null;
        showLoading();

        if (currentServiceId != null) {
            loadSelectedService(version, userId);
        } else {
            loadPublicBranches(version, userId, null);
        }
    }

    private void loadSelectedService(
            int version,
            @NonNull String userId
    ) {
        ServiceRepository.getPublicServiceById(
                currentServiceId,
                new ServiceRepository.PublicServiceCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull ServiceResponse service
                    ) {
                        if (!isCurrentRequest(version, userId)) {
                            return;
                        }

                        if (!service.isActive()
                                || !currentServiceId.equalsIgnoreCase(
                                service.getId()
                        )) {
                            showLoadError(
                                    "Dịch vụ đã chọn hiện không khả dụng."
                            );
                            return;
                        }

                        currentService = service;

                        if (bookingMode) {
                            String serviceName = isBlank(service.getName())
                                    ? "dịch vụ đã chọn"
                                    : service.getName();

                            toolbarCustomerBranches.setSubtitle(
                                    "Chọn chi nhánh cho " + serviceName
                            );

                            loadBranchesProvidingService(
                                    version,
                                    userId
                            );
                        } else {
                            loadPublicBranches(
                                    version,
                                    userId,
                                    null
                            );
                        }
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (isCurrentRequest(version, userId)) {
                            showLoadError(message);
                        }
                    }
                }
        );
    }

    private void loadBranchesProvidingService(
            int version,
            @NonNull String userId
    ) {
        BarberRepository.getPublicBarbersByService(
                currentServiceId,
                new BarberRepository.PublicBarbersCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull List<BarberResponse> barbers
                    ) {
                        if (!isCurrentRequest(version, userId)) {
                            return;
                        }

                        Set<String> branchIds = new HashSet<>();

                        for (BarberResponse barber : barbers) {
                            if (barber == null
                                    || !barber.isActive()
                                    || !isValidUuid(barber.getBranchId())
                                    || !hasService(
                                    barber.getServiceIds(),
                                    currentServiceId
                            )) {
                                continue;
                            }

                            branchIds.add(
                                    barber.getBranchId()
                                            .trim()
                                            .toLowerCase(Locale.ROOT)
                            );
                        }

                        if (branchIds.isEmpty()) {
                            completeLoad(new ArrayList<>());
                            return;
                        }

                        loadPublicBranches(
                                version,
                                userId,
                                branchIds
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (isCurrentRequest(version, userId)) {
                            showLoadError(message);
                        }
                    }
                }
        );
    }

    private void loadPublicBranches(
            int version,
            @NonNull String userId,
            @Nullable Set<String> allowedBranchIds
    ) {
        BranchRepository.getPublicBranches(
                new BranchRepository.PublicBranchesCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull List<BranchResponse> branches
                    ) {
                        if (!isCurrentRequest(version, userId)) {
                            return;
                        }

                        List<Branch> result = new ArrayList<>();

                        for (BranchResponse branch : branches) {
                            if (branch == null
                                    || !branch.isActive()
                                    || !isValidUuid(branch.getId())) {
                                continue;
                            }

                            if (allowedBranchIds != null
                                    && !allowedBranchIds.contains(
                                    branch.getId()
                                            .trim()
                                            .toLowerCase(Locale.ROOT)
                            )) {
                                continue;
                            }

                            result.add(toBranch(branch));
                        }

                        completeLoad(result);
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (isCurrentRequest(version, userId)) {
                            showLoadError(message);
                        }
                    }
                }
        );
    }

    @NonNull
    private Branch toBranch(
            @NonNull BranchResponse response
    ) {
        String name = isBlank(response.getName())
                ? "Chi nhánh"
                : response.getName().trim();

        String address = isBlank(response.getAddress())
                ? "Chưa cập nhật địa chỉ"
                : response.getAddress().trim();

        return new Branch(
                response.getId(),
                name,
                address,
                formatWorkingHours(
                        response.getOpeningTime(),
                        response.getClosingTime()
                ),
                0.0,
                R.drawable.ic_guest_nav_branch,
                Branch.STATUS_ACTIVE
        );
    }

    @NonNull
    private String formatWorkingHours(
            @Nullable String openingTime,
            @Nullable String closingTime
    ) {
        if (isBlank(openingTime) || isBlank(closingTime)) {
            return "Chưa cập nhật";
        }

        return formatTime(openingTime)
                + " - "
                + formatTime(closingTime);
    }

    @NonNull
    private String formatTime(
            @NonNull String value
    ) {
        String normalized = value.trim();

        if (normalized.matches("\\d{2}:\\d{2}:\\d{2}")) {
            return normalized.substring(0, 5);
        }

        return normalized;
    }

    private boolean hasService(
            @Nullable List<String> serviceIds,
            @NonNull String serviceId
    ) {
        if (serviceIds == null) {
            return false;
        }

        for (String id : serviceIds) {
            if (serviceId.equalsIgnoreCase(id)) {
                return true;
            }
        }

        return false;
    }

    private void showLoading() {
        isLoading = true;
        loadErrorMessage = null;

        allBranches.clear();
        branchAdapter.submitList(new ArrayList<>());

        txtCustomerBranchCount.setText(
                "Đang tải chi nhánh..."
        );

        txtEmptyCustomerBranches.setText(
                "Đang tải danh sách chi nhánh..."
        );

        txtEmptyCustomerBranches.setVisibility(
                View.VISIBLE
        );

        txtEmptyCustomerBranches.setClickable(false);
        txtEmptyCustomerBranches.setOnClickListener(null);
    }

    private void completeLoad(
            @NonNull List<Branch> branches
    ) {
        isLoading = false;
        loadErrorMessage = null;

        allBranches.clear();
        allBranches.addAll(branches);

        filterBranches();
    }

    private void showLoadError(
            @Nullable String message
    ) {
        isLoading = false;

        loadErrorMessage = isBlank(message)
                ? "Không thể tải danh sách chi nhánh."
                : message.trim();

        allBranches.clear();

        updateBranchList(new ArrayList<>());
    }

    private void setupListeners() {
        toolbarCustomerBranches.setNavigationOnClickListener(
                v -> finish()
        );

        edtCustomerBranchSearch.addTextChangedListener(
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
                        filterBranches();
                    }

                    @Override
                    public void afterTextChanged(
                            Editable s
                    ) {
                    }
                }
        );
    }

    private void filterBranches() {
        if (isLoading || loadErrorMessage != null) {
            return;
        }

        Editable editable = edtCustomerBranchSearch.getText();

        String keyword = editable == null
                ? ""
                : editable.toString().trim();

        String query = normalizeText(keyword);

        List<Branch> filtered = new ArrayList<>();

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
                filtered.add(branch);
            }
        }

        updateBranchList(filtered);
    }

    private void updateBranchList(
            @NonNull List<Branch> branches
    ) {
        branchAdapter.submitList(
                new ArrayList<>(branches)
        );

        txtCustomerBranchCount.setText(
                String.format(
                        Locale.getDefault(),
                        "%d chi nhánh",
                        branches.size()
                )
        );

        if (loadErrorMessage != null) {
            txtEmptyCustomerBranches.setText(
                    loadErrorMessage + "\nChạm để thử lại."
            );

            txtEmptyCustomerBranches.setVisibility(
                    View.VISIBLE
            );

            txtEmptyCustomerBranches.setClickable(true);

            txtEmptyCustomerBranches.setOnClickListener(
                    v -> startLoadBranches()
            );

            return;
        }

        txtEmptyCustomerBranches.setClickable(false);
        txtEmptyCustomerBranches.setOnClickListener(null);

        if (branches.isEmpty()) {
            String message;

            if (allBranches.isEmpty()) {
                if (bookingMode && currentService != null) {
                    message =
                            "Hiện chưa có chi nhánh cung cấp dịch vụ "
                                    + currentService.getName() + ".";
                } else {
                    message =
                            "Hiện chưa có chi nhánh đang hoạt động.";
                }
            } else {
                message =
                        "Không tìm thấy chi nhánh phù hợp.";
            }

            txtEmptyCustomerBranches.setText(message);
            txtEmptyCustomerBranches.setVisibility(
                    View.VISIBLE
            );
        } else {
            txtEmptyCustomerBranches.setVisibility(
                    View.GONE
            );
        }
    }

    private void openBranchDetail(
            @Nullable Branch branch
    ) {
        if (branch == null
                || !ensureCustomerSession()) {
            return;
        }

        if (!branch.isActive()
                || !isValidUuid(branch.getId())) {
            Toast.makeText(
                    this,
                    "Chi nhánh không còn khả dụng.",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        Intent intent = new Intent(
                this,
                CustomerBranchDetailActivity.class
        );

        intent.putExtra(
                CustomerBranchDetailActivity.EXTRA_BRANCH_ID,
                branch.getId()
        );

        if (currentServiceId != null) {
            intent.putExtra(
                    EXTRA_SERVICE_ID,
                    currentServiceId
            );
        }

        intent.putExtra(
                EXTRA_BOOKING_MODE,
                bookingMode
        );

        startActivity(intent);
    }

    private boolean isCurrentRequest(
            int version,
            @NonNull String userId
    ) {
        return !isFinishing()
                && !isDestroyed()
                && !isRedirectingToLogin
                && version == loadRequestVersion
                && sessionManager.isCustomer()
                && sessionManager.hasAuthenticatedSession()
                && userId.equals(sessionManager.getUserId());
    }

    private boolean ensureCustomerSession() {
        if (sessionManager.isCustomer()
                && sessionManager.hasAuthenticatedSession()) {
            return true;
        }

        openLogin();
        return false;
    }

    @Nullable
    private String normalizeId(
            @Nullable String value
    ) {
        return isBlank(value)
                ? null
                : value.trim();
    }

    private boolean isValidUuid(
            @Nullable String value
    ) {
        return value != null
                && UUID_PATTERN.matcher(
                value.trim()
        ).matches();
    }

    @NonNull
    private String normalizeText(
            @Nullable String text
    ) {
        if (text == null) {
            return "";
        }

        return Normalizer.normalize(
                        text,
                        Normalizer.Form.NFD
                )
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

    private void showErrorAndFinish(
            @NonNull String message
    ) {
        Toast.makeText(
                this,
                message,
                Toast.LENGTH_SHORT
        ).show();

        finish();
    }

    private void openLogin() {
        if (isRedirectingToLogin) {
            return;
        }

        isRedirectingToLogin = true;

        Intent intent = new Intent(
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
}
