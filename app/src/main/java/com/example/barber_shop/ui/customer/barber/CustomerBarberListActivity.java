
package com.example.barber_shop.ui.customer.barber;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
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
import com.example.barber_shop.data.model.Barber;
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
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

public class CustomerBarberListActivity extends AppCompatActivity {

    public static final String EXTRA_BRANCH_ID =
            "extra_branch_id";

    public static final String EXTRA_SERVICE_ID =
            "extra_service_id";

    public static final String EXTRA_BOOKING_MODE =
            "extra_booking_mode";

    private static final Pattern UUID_PATTERN = Pattern.compile(
            "^[0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}$"
    );

    private MaterialToolbar toolbarCustomerBarbers;
    private TextInputEditText edtCustomerBarberSearch;
    private RecyclerView recyclerCustomerBarbers;

    private TextView txtCustomerBarbersSubtitle;
    private TextView txtCustomerBarberCount;
    private TextView txtEmptyCustomerBarbers;

    private CustomerBarberAdapter barberAdapter;
    private SessionManager sessionManager;

    private final List<Barber> allBarbers =
            new ArrayList<>();

    private final Map<String, BranchResponse> activeBranches =
            new HashMap<>();

    private String currentBranchId;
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

        setContentView(
                R.layout.activity_customer_barber_list
        );

        setupWindowInsets();
        initViews();
        setupRecyclerView();
        setupListeners();

        if (readIntentData()) {
            startLoadBarbers();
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
                R.id.customerBarberListRoot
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
        toolbarCustomerBarbers = findViewById(
                R.id.toolbarCustomerBarbers
        );

        edtCustomerBarberSearch = findViewById(
                R.id.edtCustomerBarberSearch
        );

        recyclerCustomerBarbers = findViewById(
                R.id.recyclerCustomerBarbers
        );

        txtCustomerBarbersSubtitle = findViewById(
                R.id.txtCustomerBarbersSubtitle
        );

        txtCustomerBarberCount = findViewById(
                R.id.txtCustomerBarberCount
        );

        txtEmptyCustomerBarbers = findViewById(
                R.id.txtEmptyCustomerBarbers
        );
    }

    private void setupRecyclerView() {
        barberAdapter = new BackendBarberAdapter(
                this::openBarberDetail
        );

        recyclerCustomerBarbers.setLayoutManager(
                new LinearLayoutManager(this)
        );

        recyclerCustomerBarbers.setAdapter(
                barberAdapter
        );
    }

    private boolean readIntentData() {
        currentBranchId = normalizeId(
                getIntent().getStringExtra(EXTRA_BRANCH_ID)
        );

        currentServiceId = normalizeId(
                getIntent().getStringExtra(EXTRA_SERVICE_ID)
        );

        bookingMode = getIntent().getBooleanExtra(
                EXTRA_BOOKING_MODE,
                false
        );

        if (currentBranchId != null
                && !isValidUuid(currentBranchId)) {
            showErrorAndFinish(
                    "Mã chi nhánh không đúng định dạng UUID."
            );
            return false;
        }

        if (currentServiceId != null
                && !isValidUuid(currentServiceId)) {
            showErrorAndFinish(
                    "Mã dịch vụ không đúng định dạng UUID."
            );
            return false;
        }

        txtCustomerBarbersSubtitle.setText(
                bookingMode
                        ? "Chọn Barber phù hợp để tiếp tục đặt lịch."
                        : "Lựa chọn thợ cắt tóc phù hợp với bạn."
        );

        return true;
    }

    private void startLoadBarbers() {
        if (!ensureCustomerSession()) {
            return;
        }

        final int version = ++loadRequestVersion;
        final String userId = sessionManager.getUserId();

        currentService = null;
        activeBranches.clear();

        showLoading();

        loadBranches(version, userId);
    }

    private void loadBranches(
            int version,
            @NonNull String userId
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

                        activeBranches.clear();

                        for (BranchResponse branch : branches) {
                            if (branch == null
                                    || !branch.isActive()
                                    || !isValidUuid(branch.getId())) {
                                continue;
                            }

                            activeBranches.put(
                                    normalizeKey(branch.getId()),
                                    branch
                            );
                        }

                        if (currentBranchId != null) {
                            BranchResponse selectedBranch =
                                    activeBranches.get(
                                            normalizeKey(currentBranchId)
                                    );

                            if (selectedBranch == null) {
                                showLoadError(
                                        "Chi nhánh đã chọn hiện không khả dụng."
                                );
                                return;
                            }

                            String branchName = isBlank(
                                    selectedBranch.getName()
                            )
                                    ? "chi nhánh đã chọn"
                                    : selectedBranch.getName().trim();

                            txtCustomerBarbersSubtitle.setText(
                                    bookingMode
                                            ? "Chọn Barber tại "
                                              + branchName
                                              + " để tiếp tục đặt lịch."
                                            : "Barber tại " + branchName
                            );
                        }

                        if (currentServiceId != null) {
                            loadSelectedService(version, userId);
                        } else {
                            loadBackendBarbers(version, userId);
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

                        if (currentBranchId == null) {
                            String serviceName = isBlank(
                                    service.getName()
                            )
                                    ? "dịch vụ đã chọn"
                                    : service.getName().trim();

                            txtCustomerBarbersSubtitle.setText(
                                    bookingMode
                                            ? "Chọn Barber cho "
                                              + serviceName
                                              + " để tiếp tục đặt lịch."
                                            : "Barber cung cấp "
                                              + serviceName
                            );
                        }

                        loadBackendBarbers(version, userId);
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

    private void loadBackendBarbers(
            int version,
            @NonNull String userId
    ) {
        BarberRepository.filterPublicBarbers(
                null,
                currentBranchId,
                currentServiceId,
                new BarberRepository.PublicBarbersCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull List<BarberResponse> barbers
                    ) {
                        if (!isCurrentRequest(version, userId)) {
                            return;
                        }

                        List<Barber> result = new ArrayList<>();

                        for (BarberResponse barber : barbers) {
                            if (barber == null
                                    || !barber.isActive()
                                    || !isValidUuid(barber.getId())
                                    || !isValidUuid(barber.getBranchId())) {
                                continue;
                            }

                            if (!activeBranches.containsKey(
                                    normalizeKey(barber.getBranchId())
                            )) {
                                continue;
                            }

                            if (currentBranchId != null
                                    && !currentBranchId.equalsIgnoreCase(
                                    barber.getBranchId()
                            )) {
                                continue;
                            }

                            if (currentServiceId != null
                                    && !hasService(
                                    barber.getServiceIds(),
                                    currentServiceId
                            )) {
                                continue;
                            }

                            result.add(toBarber(barber));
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
    private Barber toBarber(
            @NonNull BarberResponse response
    ) {
        String name = isBlank(response.getName())
                ? "Barber"
                : response.getName().trim();

        String biography = isBlank(response.getBio())
                ? "Chưa cập nhật giới thiệu"
                : response.getBio().trim();

        return new Barber(
                response.getId(),
                name,
                response.getBranchId(),
                biography,
                response.getExperienceYears(),
                0.0,
                R.drawable.ic_guest_nav_account,
                "",
                Barber.STATUS_ACTIVE
        );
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

        allBarbers.clear();

        barberAdapter.submitList(
                new ArrayList<>()
        );

        txtCustomerBarberCount.setText(
                "Đang tải Barber..."
        );

        txtEmptyCustomerBarbers.setText(
                "Đang tải danh sách Barber..."
        );

        txtEmptyCustomerBarbers.setVisibility(
                View.VISIBLE
        );

        txtEmptyCustomerBarbers.setClickable(false);
        txtEmptyCustomerBarbers.setOnClickListener(null);
    }

    private void completeLoad(
            @NonNull List<Barber> barbers
    ) {
        isLoading = false;
        loadErrorMessage = null;

        allBarbers.clear();
        allBarbers.addAll(barbers);

        filterBarbers();
    }

    private void showLoadError(
            @Nullable String message
    ) {
        isLoading = false;

        loadErrorMessage = isBlank(message)
                ? "Không thể tải danh sách Barber."
                : message.trim();

        allBarbers.clear();

        updateBarberList(
                new ArrayList<>()
        );
    }

    private void setupListeners() {
        toolbarCustomerBarbers.setNavigationOnClickListener(
                v -> finish()
        );

        edtCustomerBarberSearch.addTextChangedListener(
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
                        filterBarbers();
                    }

                    @Override
                    public void afterTextChanged(
                            Editable s
                    ) {
                    }
                }
        );
    }

    private void filterBarbers() {
        if (isLoading || loadErrorMessage != null) {
            return;
        }

        Editable editable =
                edtCustomerBarberSearch.getText();

        String keyword = editable == null
                ? ""
                : editable.toString().trim();

        String query = normalizeText(keyword);

        List<Barber> filtered =
                new ArrayList<>();

        for (Barber barber : allBarbers) {
            if (barber == null) {
                continue;
            }

            String name = normalizeText(
                    barber.getName()
            );

            String biography = normalizeText(
                    barber.getSpecialty()
            );

            BranchResponse branch = activeBranches.get(
                    normalizeKey(barber.getBranchId())
            );

            String branchName = branch == null
                    ? ""
                    : normalizeText(branch.getName());

            boolean matchesKeyword =
                    name.contains(query)
                            || biography.contains(query)
                            || branchName.contains(query);

            if (matchesKeyword) {
                filtered.add(barber);
            }
        }

        updateBarberList(filtered);
    }

    private void updateBarberList(
            @NonNull List<Barber> barbers
    ) {
        barberAdapter.submitList(
                new ArrayList<>(barbers)
        );

        txtCustomerBarberCount.setText(
                String.format(
                        Locale.getDefault(),
                        "%d Barber",
                        barbers.size()
                )
        );

        if (loadErrorMessage != null) {
            txtEmptyCustomerBarbers.setText(
                    loadErrorMessage + "\nChạm để thử lại."
            );

            txtEmptyCustomerBarbers.setVisibility(
                    View.VISIBLE
            );

            txtEmptyCustomerBarbers.setClickable(true);

            txtEmptyCustomerBarbers.setOnClickListener(
                    v -> startLoadBarbers()
            );

            return;
        }

        txtEmptyCustomerBarbers.setClickable(false);
        txtEmptyCustomerBarbers.setOnClickListener(null);

        if (barbers.isEmpty()) {
            String message;

            if (allBarbers.isEmpty()) {
                if (currentService != null) {
                    message =
                            "Hiện chưa có Barber đang hoạt động "
                                    + "cung cấp dịch vụ đã chọn.";
                } else if (currentBranchId != null) {
                    message =
                            "Hiện chưa có Barber đang hoạt động "
                                    + "tại chi nhánh này.";
                } else {
                    message =
                            "Hiện chưa có Barber đang hoạt động.";
                }
            } else {
                message =
                        "Không tìm thấy Barber phù hợp.";
            }

            txtEmptyCustomerBarbers.setText(message);
            txtEmptyCustomerBarbers.setVisibility(
                    View.VISIBLE
            );
        } else {
            txtEmptyCustomerBarbers.setVisibility(
                    View.GONE
            );
        }
    }

    private void openBarberDetail(
            @Nullable Barber barber
    ) {
        if (barber == null
                || !ensureCustomerSession()) {
            return;
        }

        if (!barber.isActive()
                || !isValidUuid(barber.getId())) {
            Toast.makeText(
                    this,
                    "Barber không còn khả dụng.",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        Intent intent = new Intent(
                this,
                CustomerBarberDetailActivity.class
        );

        intent.putExtra(
                CustomerBarberDetailActivity.EXTRA_BARBER_ID,
                barber.getId()
        );

        if (currentBranchId != null) {
            intent.putExtra(
                    CustomerBarberDetailActivity.EXTRA_BRANCH_ID,
                    currentBranchId
            );
        }

        if (currentServiceId != null) {
            intent.putExtra(
                    CustomerBarberDetailActivity.EXTRA_SERVICE_ID,
                    currentServiceId
            );
        }

        intent.putExtra(
                CustomerBarberDetailActivity.EXTRA_BOOKING_MODE,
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

    @NonNull
    private String normalizeKey(
            @Nullable String value
    ) {
        return value == null
                ? ""
                : value.trim().toLowerCase(Locale.ROOT);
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

    private final class BackendBarberAdapter
            extends CustomerBarberAdapter {

        private BackendBarberAdapter(
                OnBarberClickListener listener
        ) {
            super(listener);
        }

        @Override
        public void onBindViewHolder(
                @NonNull BarberViewHolder holder,
                int position
        ) {
            super.onBindViewHolder(holder, position);

            Barber barber = getItem(position);

            BranchResponse branch = activeBranches.get(
                    normalizeKey(barber.getBranchId())
            );

            holder.txtBarberBranch.setText(
                    branch != null
                            && !isBlank(branch.getName())
                            ? branch.getName()
                            : "Chưa có thông tin chi nhánh"
            );

            holder.txtBarberSpecialty.setMaxLines(2);

            holder.txtBarberSpecialty.setEllipsize(
                    TextUtils.TruncateAt.END
            );

            holder.txtBarberRating.setVisibility(
                    View.GONE
            );
        }
    }
}
