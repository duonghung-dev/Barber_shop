
package com.example.barber_shop.ui.customer.service;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatImageView;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.dto.response.BarberResponse;
import com.example.barber_shop.data.remote.dto.response.BranchResponse;
import com.example.barber_shop.data.remote.dto.response.ServiceResponse;
import com.example.barber_shop.data.repository.BarberRepository;
import com.example.barber_shop.data.repository.BranchRepository;
import com.example.barber_shop.data.repository.ServiceRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.example.barber_shop.ui.customer.barber.CustomerBarberListActivity;
import com.example.barber_shop.ui.customer.branch.CustomerBranchListActivity;
import com.example.barber_shop.ui.customer.booking.CustomerSelectDateTimeActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;

import java.text.Normalizer;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

public class CustomerServiceDetailActivity extends AppCompatActivity {

    public static final String EXTRA_SERVICE_ID = "extra_service_id";
    public static final String EXTRA_BRANCH_ID = "extra_branch_id";
    public static final String EXTRA_BARBER_ID = "extra_barber_id";
    public static final String EXTRA_BOOKING_MODE = "extra_booking_mode";

    private static final Pattern UUID_PATTERN = Pattern.compile(
            "^[0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}$"
    );

    private static final Locale VIETNAMESE = new Locale("vi", "VN");

    private MaterialToolbar toolbarCustomerServiceDetail;
    private AppCompatImageView imgCustomerDetailService;
    private TextView txtCustomerDetailServiceName;
    private TextView txtCustomerDetailServiceCategory;
    private TextView txtCustomerDetailServiceDescription;
    private TextView txtCustomerDetailServiceDuration;
    private TextView txtCustomerDetailServicePrice;
    private TextView txtCustomerDetailServiceBranch;
    private View cardCustomerServiceBranch;
    private MaterialButton btnCustomerBookService;

    private SessionManager sessionManager;
    private ServiceResponse currentService;
    private BranchResponse currentBranch;
    private BarberResponse currentBarber;
    private String currentServiceId;
    private String currentBranchId;
    private String currentBarberId;
    private boolean bookingMode;
    private boolean isLoading;
    private boolean isReady;
    private boolean isRedirectingToLogin;
    private int loadRequestVersion;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);

        if (!ensureCustomerSession()) {
            return;
        }

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_customer_service_detail);

        setupWindowInsets();
        initViews();
        setupListeners();

        if (readIntentData()) {
            loadServiceDetail();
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
        View root = findViewById(R.id.customerServiceDetailRoot);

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
        toolbarCustomerServiceDetail = findViewById(R.id.toolbarCustomerServiceDetail);
        imgCustomerDetailService = findViewById(R.id.imgCustomerDetailService);
        txtCustomerDetailServiceName = findViewById(R.id.txtCustomerDetailServiceName);
        txtCustomerDetailServiceCategory = findViewById(R.id.txtCustomerDetailServiceCategory);
        txtCustomerDetailServiceDescription = findViewById(R.id.txtCustomerDetailServiceDescription);
        txtCustomerDetailServiceDuration = findViewById(R.id.txtCustomerDetailServiceDuration);
        txtCustomerDetailServicePrice = findViewById(R.id.txtCustomerDetailServicePrice);
        txtCustomerDetailServiceBranch = findViewById(R.id.txtCustomerDetailServiceBranch);
        cardCustomerServiceBranch = findViewById(R.id.cardCustomerServiceBranch);
        btnCustomerBookService = findViewById(R.id.btnCustomerBookService);
    }

    private void setupListeners() {
        toolbarCustomerServiceDetail.setNavigationOnClickListener(v -> finish());
        btnCustomerBookService.setOnClickListener(v -> startBooking());
    }

    private boolean readIntentData() {
        currentServiceId = normalizeId(getIntent().getStringExtra(EXTRA_SERVICE_ID));
        currentBranchId = normalizeId(getIntent().getStringExtra(EXTRA_BRANCH_ID));
        currentBarberId = normalizeId(getIntent().getStringExtra(EXTRA_BARBER_ID));
        bookingMode = getIntent().getBooleanExtra(EXTRA_BOOKING_MODE, false);

        if (!isValidUuid(currentServiceId)) {
            showErrorAndFinish("Mã dịch vụ không đúng định dạng UUID.");
            return false;
        }

        if (currentBranchId != null && !isValidUuid(currentBranchId)) {
            showErrorAndFinish("Mã chi nhánh không đúng định dạng UUID.");
            return false;
        }

        if (currentBarberId != null && !isValidUuid(currentBarberId)) {
            showErrorAndFinish("Mã Barber không đúng định dạng UUID.");
            return false;
        }

        return true;
    }

    private void loadServiceDetail() {
        if (!ensureCustomerSession()) {
            return;
        }

        final int version = ++loadRequestVersion;
        final String userId = sessionManager.getUserId();

        currentService = null;
        currentBarber = null;
        currentBranch = null;
        showLoading();

        ServiceRepository.getPublicServiceById(
                currentServiceId,
                new ServiceRepository.PublicServiceCallback() {
                    @Override
                    public void onSuccess(@NonNull ServiceResponse service) {
                        if (!isCurrentRequest(version, userId)) {
                            return;
                        }

                        if (!service.isActive()
                                || !currentServiceId.equalsIgnoreCase(service.getId())) {
                            showLoadError("Dịch vụ đã chọn hiện không khả dụng.");
                            return;
                        }

                        currentService = service;
                        displayServiceInfo();

                        if (currentBarberId != null) {
                            loadBarberInfo(version, userId);
                        } else if (currentBranchId != null) {
                            loadBranchInfo(version, userId);
                        } else {
                            completeLoad();
                        }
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

    private void loadBarberInfo(int version, @NonNull String userId) {
        BarberRepository.getPublicBarberById(
                currentBarberId,
                new BarberRepository.PublicBarberCallback() {
                    @Override
                    public void onSuccess(@NonNull BarberResponse barber) {
                        if (!isCurrentRequest(version, userId)) {
                            return;
                        }

                        String barberBranchId = normalizeId(barber.getBranchId());

                        if (!barber.isActive()
                                || !currentBarberId.equalsIgnoreCase(barber.getId())
                                || !isValidUuid(barberBranchId)) {
                            showLoadError("Barber đã chọn hiện không khả dụng.");
                            return;
                        }

                        if (!hasService(barber.getServiceIds(), currentServiceId)) {
                            showLoadError("Barber đã chọn không cung cấp dịch vụ này.");
                            return;
                        }

                        if (currentBranchId != null
                                && !currentBranchId.equalsIgnoreCase(barberBranchId)) {
                            showLoadError("Barber không thuộc chi nhánh đã chọn.");
                            return;
                        }

                        currentBarber = barber;
                        currentBranchId = barberBranchId;
                        loadBranchInfo(version, userId);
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

    private void loadBranchInfo(int version, @NonNull String userId) {
        BranchRepository.getPublicBranchById(
                currentBranchId,
                new BranchRepository.PublicBranchCallback() {
                    @Override
                    public void onSuccess(@NonNull BranchResponse branch) {
                        if (!isCurrentRequest(version, userId)) {
                            return;
                        }

                        if (!branch.isActive()
                                || !currentBranchId.equalsIgnoreCase(branch.getId())) {
                            showLoadError("Chi nhánh đã chọn hiện không hoạt động.");
                            return;
                        }

                        currentBranch = branch;
                        txtCustomerDetailServiceBranch.setText(
                                isBlank(branch.getName())
                                        ? "Chi nhánh đã chọn"
                                        : branch.getName()
                        );
                        cardCustomerServiceBranch.setVisibility(View.VISIBLE);

                        if (currentBarber != null) {
                            completeLoad();
                        } else {
                            validateBranchService(version, userId);
                        }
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

    private void validateBranchService(int version, @NonNull String userId) {
        BarberRepository.filterPublicBarbers(
                null,
                currentBranchId,
                currentServiceId,
                new BarberRepository.PublicBarbersCallback() {
                    @Override
                    public void onSuccess(@NonNull List<BarberResponse> barbers) {
                        if (!isCurrentRequest(version, userId)) {
                            return;
                        }

                        for (BarberResponse barber : barbers) {
                            if (barber != null
                                    && barber.isActive()
                                    && currentBranchId.equalsIgnoreCase(barber.getBranchId())
                                    && hasService(barber.getServiceIds(), currentServiceId)) {
                                completeLoad();
                                return;
                            }
                        }

                        showLoadError("Hiện chưa có Barber tại chi nhánh này cung cấp dịch vụ đã chọn.");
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

    private void displayServiceInfo() {
        if (currentService == null) {
            return;
        }

        txtCustomerDetailServiceName.setText(
                isBlank(currentService.getName())
                        ? "Dịch vụ"
                        : currentService.getName()
        );
        txtCustomerDetailServiceCategory.setText(
                inferCategory(currentService.getName())
        );
        txtCustomerDetailServiceDescription.setText(
                isBlank(currentService.getDescription())
                        ? "Chưa có mô tả dịch vụ."
                        : currentService.getDescription()
        );
        txtCustomerDetailServiceDuration.setText(
                String.format(
                        VIETNAMESE,
                        "%d phút",
                        currentService.getDurationMinutes()
                )
        );
        txtCustomerDetailServicePrice.setText(
                NumberFormat.getNumberInstance(VIETNAMESE)
                        .format(currentService.getPrice()) + " đ"
        );
        imgCustomerDetailService.setImageResource(R.drawable.ic_splash_scissors);
    }

    private void showLoading() {
        isLoading = true;
        isReady = false;
        btnCustomerBookService.setEnabled(false);
        btnCustomerBookService.setText("Đang tải dịch vụ...");
        txtCustomerDetailServiceName.setText("Đang tải dịch vụ...");
        txtCustomerDetailServiceCategory.setText("");
        txtCustomerDetailServiceDescription.setText("Vui lòng đợi trong giây lát.");
        txtCustomerDetailServiceDuration.setText("--");
        txtCustomerDetailServicePrice.setText("--");
        cardCustomerServiceBranch.setVisibility(View.GONE);
    }

    private void completeLoad() {
        isLoading = false;
        isReady = true;
        btnCustomerBookService.setEnabled(true);
        btnCustomerBookService.setText("Đặt lịch ngay");
    }

    private void showLoadError(@Nullable String message) {
        isLoading = false;
        isReady = false;
        String text = isBlank(message)
                ? "Không thể tải thông tin dịch vụ."
                : message.trim();

        txtCustomerDetailServiceDescription.setText(text);
        btnCustomerBookService.setEnabled(true);
        btnCustomerBookService.setText("Thử tải lại");
        Toast.makeText(this, text, Toast.LENGTH_LONG).show();
    }

    private void startBooking() {
        if (!ensureCustomerSession()) {
            return;
        }

        if (isLoading) {
            return;
        }

        if (!isReady) {
            loadServiceDetail();
            return;
        }

        if (currentService == null || !currentService.isActive()) {
            Toast.makeText(this, "Dịch vụ không còn khả dụng.", Toast.LENGTH_SHORT).show();
            return;
        }

        bookingMode = true;

        if (currentBranchId == null) {
            openBranchSelection();
        } else if (currentBarberId == null) {
            openBarberSelection();
        } else {
            openSelectDateTime();
        }
    }

    private void openBranchSelection() {
        if (!ensureCustomerSession() || currentService == null) {
            return;
        }

        Intent intent = new Intent(this, CustomerBranchListActivity.class);
        intent.putExtra(EXTRA_SERVICE_ID, currentService.getId());
        intent.putExtra(EXTRA_BOOKING_MODE, true);
        startActivity(intent);
    }

    private void openBarberSelection() {
        if (!ensureCustomerSession() || currentService == null) {
            return;
        }

        if (currentBranch == null || currentBranchId == null) {
            Toast.makeText(this, "Vui lòng chọn chi nhánh trước.", Toast.LENGTH_SHORT).show();
            return;
        }

        Intent intent = new Intent(this, CustomerBarberListActivity.class);
        intent.putExtra(CustomerBarberListActivity.EXTRA_BRANCH_ID, currentBranchId);
        intent.putExtra(CustomerBarberListActivity.EXTRA_SERVICE_ID, currentService.getId());
        intent.putExtra(CustomerBarberListActivity.EXTRA_BOOKING_MODE, true);
        startActivity(intent);
    }

    private void openSelectDateTime() {
        if (!ensureCustomerSession()) {
            return;
        }

        if (!isReady || currentService == null || currentBranch == null
                || currentBarber == null || currentBranchId == null
                || currentBarberId == null) {
            Toast.makeText(
                    this,
                    "Vui lòng chọn đầy đủ chi nhánh, dịch vụ và Barber.",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        Intent intent = new Intent(this, CustomerSelectDateTimeActivity.class);
        intent.putExtra(CustomerSelectDateTimeActivity.EXTRA_BRANCH_ID, currentBranchId);
        intent.putExtra(CustomerSelectDateTimeActivity.EXTRA_SERVICE_ID, currentService.getId());
        intent.putExtra(CustomerSelectDateTimeActivity.EXTRA_BARBER_ID, currentBarberId);
        startActivity(intent);
    }

    private boolean hasService(@Nullable List<String> serviceIds, @NonNull String serviceId) {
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

    @NonNull
    private String inferCategory(@Nullable String name) {
        String text = normalizeText(name);

        if (text.contains("cat toc") || text.contains("haircut")
                || text.contains("fade") || text.contains("taper")
                || text.contains("undercut")) {
            return "Cắt tóc";
        }

        if (text.contains("tao kieu") || text.contains("uon")
                || text.contains("nhuom") || text.contains("pomade")
                || text.contains("styling") || text.contains("dye")) {
            return "Tạo kiểu";
        }

        if (text.contains("goi") || text.contains("cham soc")
                || text.contains("duong") || text.contains("phuc hoi")
                || text.contains("massage") || text.contains("cao rau")
                || text.contains("shave") || text.contains("wash")
                || text.contains("spa")) {
            return "Chăm sóc";
        }

        return "Khác";
    }

    @NonNull
    private String normalizeText(@Nullable String value) {
        if (value == null) {
            return "";
        }

        return Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .replace('đ', 'd')
                .replace('Đ', 'D')
                .toLowerCase(Locale.ROOT);
    }

    private boolean isCurrentRequest(int version, @NonNull String userId) {
        return !isFinishing()
                && !isDestroyed()
                && !isRedirectingToLogin
                && version == loadRequestVersion
                && sessionManager.isCustomer()
                && sessionManager.hasAuthenticatedSession()
                && userId.equals(sessionManager.getUserId());
    }

    private boolean ensureCustomerSession() {
        if (sessionManager.isCustomer() && sessionManager.hasAuthenticatedSession()) {
            return true;
        }

        openLogin();
        return false;
    }

    @Nullable
    private String normalizeId(@Nullable String value) {
        return isBlank(value) ? null : value.trim();
    }

    private boolean isValidUuid(@Nullable String value) {
        return value != null && UUID_PATTERN.matcher(value.trim()).matches();
    }

    private boolean isBlank(@Nullable String value) {
        return value == null || value.trim().isEmpty();
    }

    private void openLogin() {
        if (isRedirectingToLogin) {
            return;
        }

        isRedirectingToLogin = true;
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK
        );
        startActivity(intent);
        finish();
    }

    private void showErrorAndFinish(@NonNull String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
        finish();
    }
}
