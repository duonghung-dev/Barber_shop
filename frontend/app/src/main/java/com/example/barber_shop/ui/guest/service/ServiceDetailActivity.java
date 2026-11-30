
package com.example.barber_shop.ui.guest.service;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.ScrollView;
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
import com.example.barber_shop.data.model.Branch;
import com.example.barber_shop.data.model.SalonService;
import com.example.barber_shop.data.remote.dto.response.BarberResponse;
import com.example.barber_shop.data.remote.dto.response.BranchResponse;
import com.example.barber_shop.data.remote.dto.response.ServiceResponse;
import com.example.barber_shop.data.repository.BarberRepository;
import com.example.barber_shop.data.repository.BranchRepository;
import com.example.barber_shop.data.repository.ServiceRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

public class ServiceDetailActivity extends AppCompatActivity {

    public static final String EXTRA_SERVICE_ID = "extra_service_id";
    public static final String EXTRA_BRANCH_ID = "extra_branch_id";

    private static final Pattern UUID_PATTERN = Pattern.compile(
            "^[0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}$"
    );

    private MaterialToolbar toolbarServiceDetail;
    private AppCompatImageView imgDetailService;

    private TextView txtDetailServiceName;
    private TextView txtDetailServiceCategory;
    private TextView txtDetailServiceDescription;
    private TextView txtDetailServiceDuration;
    private TextView txtDetailServicePrice;
    private TextView txtDetailServiceBranch;
    private TextView txtServiceDetailError;

    private View cardDetailServiceCategory;
    private View cardServiceBranch;
    private View layoutServiceDetailError;

    private ScrollView scrollServiceDetail;
    private ProgressBar progressServiceDetail;
    private MaterialButton btnBookService;
    private MaterialButton btnRetryServiceDetail;

    private SalonService currentService;
    private ServiceResponse currentPublicService;
    private String currentServiceId;
    private String currentBranchId;
    private int loadVersion = 0;
    private boolean isServiceReady = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_guest_service_detail);

        setupWindowInsets();
        initViews();
        setupListeners();
        loadServiceDetail();
    }

    private void setupWindowInsets() {
        View root = findViewById(R.id.serviceDetailRoot);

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
        toolbarServiceDetail = findViewById(R.id.toolbarServiceDetail);
        imgDetailService = findViewById(R.id.imgDetailService);

        txtDetailServiceName = findViewById(R.id.txtDetailServiceName);
        txtDetailServiceCategory = findViewById(R.id.txtDetailServiceCategory);
        txtDetailServiceDescription = findViewById(R.id.txtDetailServiceDescription);
        txtDetailServiceDuration = findViewById(R.id.txtDetailServiceDuration);
        txtDetailServicePrice = findViewById(R.id.txtDetailServicePrice);
        txtDetailServiceBranch = findViewById(R.id.txtDetailServiceBranch);
        txtServiceDetailError = findViewById(R.id.txtServiceDetailError);

        cardDetailServiceCategory = findViewById(R.id.cardDetailServiceCategory);
        cardServiceBranch = findViewById(R.id.cardServiceBranch);
        layoutServiceDetailError = findViewById(R.id.layoutServiceDetailError);

        scrollServiceDetail = findViewById(R.id.scrollServiceDetail);
        progressServiceDetail = findViewById(R.id.progressServiceDetail);
        btnBookService = findViewById(R.id.btnBookService);
        btnRetryServiceDetail = findViewById(R.id.btnRetryServiceDetail);
    }

    private void setupListeners() {
        toolbarServiceDetail.setNavigationOnClickListener(
                v -> finish()
        );

        btnBookService.setOnClickListener(
                v -> {
                    if (isServiceReady) {
                        showLoginRequiredDialog();
                    }
                }
        );

        btnRetryServiceDetail.setOnClickListener(
                v -> loadServiceDetail()
        );
    }

    private void loadServiceDetail() {
        final int requestId = ++loadVersion;

        currentService = null;
        currentPublicService = null;
        currentServiceId = normalizeId(
                getIntent().getStringExtra(EXTRA_SERVICE_ID)
        );
        currentBranchId = normalizeId(
                getIntent().getStringExtra(EXTRA_BRANCH_ID)
        );

        isServiceReady = false;
        cardServiceBranch.setVisibility(View.GONE);

        if (currentServiceId == null) {
            showLoadError("Không tìm thấy mã dịch vụ cần xem.", false);
            return;
        }

        showLoading();

        if (isUuid(currentServiceId)) {
            loadPublicService(requestId, currentServiceId);
        } else {
            loadDemoService(requestId, currentServiceId);
        }
    }

    private void loadDemoService(int requestId, @NonNull String serviceId) {
        currentService = ServiceRepository.findById(serviceId);

        if (currentService == null) {
            showErrorAndFinish("Không tìm thấy thông tin dịch vụ.");
            return;
        }

        if (currentBranchId == null) {
            displayServiceInfo();
            showLoadedContent();
            return;
        }

        if (isUuid(currentBranchId)) {
            showErrorAndFinish("Dịch vụ demo không thuộc chi nhánh này.");
            return;
        }

        Branch branch = BranchRepository.findById(currentBranchId);

        if (branch == null) {
            showErrorAndFinish("Không tìm thấy chi nhánh.");
            return;
        }

        List<SalonService> branchServices =
                ServiceRepository.getServicesForBranch(currentBranchId);

        boolean availableAtBranch = false;

        for (SalonService service : branchServices) {
            if (service != null
                    && serviceId.equals(service.getId())) {
                availableAtBranch = true;
                break;
            }
        }

        if (!availableAtBranch) {
            showErrorAndFinish("Dịch vụ không có tại chi nhánh này.");
            return;
        }

        if (!canApplyResult(requestId)) {
            return;
        }

        txtDetailServiceBranch.setText(branch.getName());
        cardServiceBranch.setVisibility(View.VISIBLE);
        displayServiceInfo();
        showLoadedContent();
    }

    private void loadPublicService(
            int requestId,
            @NonNull String serviceId
    ) {
        ServiceRepository.getPublicServiceById(
                serviceId,
                new ServiceRepository.PublicServiceCallback() {

                    @Override
                    public void onSuccess(@NonNull ServiceResponse service) {
                        runOnUiThread(() -> {
                            if (!canApplyResult(requestId)) {
                                return;
                            }

                            if (!service.isActive()
                                    || isBlank(service.getId())
                                    || isBlank(service.getName())
                                    || !serviceId.equalsIgnoreCase(service.getId())) {
                                showLoadError(
                                        "Thông tin dịch vụ từ Backend không hợp lệ.",
                                        true
                                );
                                return;
                            }

                            currentPublicService = service;

                            if (currentBranchId == null) {
                                displayServiceInfo();
                                showLoadedContent();
                                return;
                            }

                            if (!isUuid(currentBranchId)) {
                                showLoadError(
                                        "Mã chi nhánh không phù hợp với dịch vụ từ hệ thống.",
                                        false
                                );
                                return;
                            }

                            loadPublicBranch(requestId, currentBranchId);
                        });
                    }

                    @Override
                    public void onError(@NonNull String message) {
                        runOnUiThread(() -> {
                            if (canApplyResult(requestId)) {
                                showLoadError(message, true);
                            }
                        });
                    }
                }
        );
    }

    private void loadPublicBranch(
            int requestId,
            @NonNull String branchId
    ) {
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
                                        "Chi nhánh không hợp lệ hoặc đã ngừng hoạt động.",
                                        true
                                );
                                return;
                            }

                            verifyServiceAtBranch(requestId, branch);
                        });
                    }

                    @Override
                    public void onError(@NonNull String message) {
                        runOnUiThread(() -> {
                            if (canApplyResult(requestId)) {
                                showLoadError(message, true);
                            }
                        });
                    }
                }
        );
    }

    private void verifyServiceAtBranch(
            int requestId,
            @NonNull BranchResponse branch
    ) {
        BarberRepository.getPublicBarbersByBranch(
                branch.getId(),
                new BarberRepository.PublicBarbersCallback() {

                    @Override
                    public void onSuccess(@NonNull List<BarberResponse> barbers) {
                        runOnUiThread(() -> {
                            if (!canApplyResult(requestId)) {
                                return;
                            }

                            if (!isServiceAssignedToBranch(barbers)) {
                                showLoadError(
                                        "Dịch vụ chưa được phân công cho Barber "
                                                + "đang hoạt động tại chi nhánh này.",
                                        true
                                );
                                return;
                            }

                            String branchName = branch.getName();
                            txtDetailServiceBranch.setText(
                                    isBlank(branchName)
                                            ? "Chi nhánh đang xem"
                                            : branchName
                            );
                            cardServiceBranch.setVisibility(View.VISIBLE);

                            displayServiceInfo();
                            showLoadedContent();
                        });
                    }

                    @Override
                    public void onError(@NonNull String message) {
                        runOnUiThread(() -> {
                            if (canApplyResult(requestId)) {
                                showLoadError(message, true);
                            }
                        });
                    }
                }
        );
    }

    private boolean isServiceAssignedToBranch(
            @Nullable List<BarberResponse> barbers
    ) {
        if (barbers == null || currentPublicService == null) {
            return false;
        }

        String serviceId = currentPublicService.getId();

        for (BarberResponse barber : barbers) {
            if (barber == null || !barber.isActive()) {
                continue;
            }

            List<String> serviceIds = barber.getServiceIds();

            if (serviceIds == null) {
                continue;
            }

            for (String assignedId : serviceIds) {
                if (assignedId != null
                        && serviceId.equalsIgnoreCase(assignedId.trim())) {
                    return true;
                }
            }
        }

        return false;
    }

    private void displayServiceInfo() {
        if (currentPublicService != null) {
            displayPublicServiceInfo(currentPublicService);
        } else if (currentService != null) {
            displayDemoServiceInfo(currentService);
        }
    }

    private void displayPublicServiceInfo(@NonNull ServiceResponse service) {
        txtDetailServiceName.setText(service.getName());

        cardDetailServiceCategory.setVisibility(View.GONE);

        txtDetailServiceDescription.setText(
                getDisplayText(service.getDescription(), "Chưa có mô tả dịch vụ.")
        );

        txtDetailServiceDuration.setText(
                String.format(
                        Locale.getDefault(),
                        "%d phút",
                        service.getDurationMinutes()
                )
        );

        txtDetailServicePrice.setText(formatPrice(service.getPrice()));
        imgDetailService.setImageResource(R.drawable.ic_splash_scissors);
    }

    private void displayDemoServiceInfo(@NonNull SalonService service) {
        txtDetailServiceName.setText(service.getName());

        if (isBlank(service.getCategory())) {
            cardDetailServiceCategory.setVisibility(View.GONE);
        } else {
            txtDetailServiceCategory.setText(service.getCategory());
            cardDetailServiceCategory.setVisibility(View.VISIBLE);
        }

        txtDetailServiceDescription.setText(
                getDisplayText(service.getDescription(), "Chưa có mô tả dịch vụ.")
        );

        txtDetailServiceDuration.setText(
                String.format(
                        Locale.getDefault(),
                        "%d phút",
                        service.getDurationMinutes()
                )
        );

        txtDetailServicePrice.setText(formatPrice(service.getPriceVnd()));
        imgDetailService.setImageResource(
                service.getImageResId() > 0
                        ? service.getImageResId()
                        : R.drawable.ic_splash_scissors
        );
    }

    @NonNull
    private String formatPrice(long price) {
        NumberFormat formatter = NumberFormat.getNumberInstance(
                new Locale("vi", "VN")
        );

        return formatter.format(price) + " đ";
    }

    private void showLoading() {
        isServiceReady = false;

        scrollServiceDetail.setVisibility(View.GONE);
        progressServiceDetail.setVisibility(View.VISIBLE);
        layoutServiceDetailError.setVisibility(View.GONE);
        btnBookService.setEnabled(false);
    }

    private void showLoadedContent() {
        isServiceReady = true;

        scrollServiceDetail.setVisibility(View.VISIBLE);
        progressServiceDetail.setVisibility(View.GONE);
        layoutServiceDetailError.setVisibility(View.GONE);
        btnBookService.setEnabled(true);
    }

    private void showLoadError(
            @Nullable String message,
            boolean canRetry
    ) {
        isServiceReady = false;

        scrollServiceDetail.setVisibility(View.GONE);
        progressServiceDetail.setVisibility(View.GONE);
        layoutServiceDetailError.setVisibility(View.VISIBLE);
        btnBookService.setEnabled(false);

        txtServiceDetailError.setText(
                getDisplayText(message, "Không thể tải thông tin dịch vụ.")
        );

        btnRetryServiceDetail.setVisibility(
                canRetry ? View.VISIBLE : View.GONE
        );
    }

    private void showLoginRequiredDialog() {
        if (!isServiceReady) {
            return;
        }

        String serviceName = currentPublicService != null
                ? currentPublicService.getName()
                : currentService != null
                  ? currentService.getName()
                  : null;

        if (isBlank(serviceName)) {
            return;
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle("Yêu cầu đăng nhập")
                .setMessage(
                        "Bạn cần đăng nhập để đặt lịch sử dụng dịch vụ "
                                + serviceName + "."
                )
                .setNegativeButton(
                        "Để sau",
                        (dialog, which) -> dialog.dismiss()
                )
                .setPositiveButton(
                        "Đăng nhập",
                        (dialog, which) -> openLogin()
                )
                .show();
    }

    private void openLogin() {
        Intent intent = new Intent(
                ServiceDetailActivity.this,
                LoginActivity.class
        );

        intent.addFlags(
                Intent.FLAG_ACTIVITY_CLEAR_TOP
                        | Intent.FLAG_ACTIVITY_SINGLE_TOP
        );

        startActivity(intent);
        finish();
    }

    private void showErrorAndFinish(@NonNull String message) {
        Toast.makeText(
                this,
                message,
                Toast.LENGTH_SHORT
        ).show();

        finish();
    }

    @Nullable
    private String normalizeId(@Nullable String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }

        return value.trim();
    }

    private boolean isUuid(@Nullable String value) {
        return value != null && UUID_PATTERN.matcher(value).matches();
    }

    private boolean isBlank(@Nullable String value) {
        return value == null || value.trim().isEmpty();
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

    @Override
    protected void onDestroy() {
        loadVersion++;
        super.onDestroy();
    }
}
