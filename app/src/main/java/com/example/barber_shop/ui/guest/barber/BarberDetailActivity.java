
package com.example.barber_shop.ui.guest.barber;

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
import com.example.barber_shop.data.model.Barber;
import com.example.barber_shop.data.model.Branch;
import com.example.barber_shop.data.remote.dto.response.BarberResponse;
import com.example.barber_shop.data.remote.dto.response.BranchResponse;
import com.example.barber_shop.data.remote.dto.response.ServiceResponse;
import com.example.barber_shop.data.repository.BarberRepository;
import com.example.barber_shop.data.repository.BranchRepository;
import com.example.barber_shop.data.repository.ServiceRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.example.barber_shop.ui.guest.branch.BranchDetailActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

public class BarberDetailActivity extends AppCompatActivity {

    public static final String EXTRA_BARBER_ID = "extra_barber_id";

    private static final Pattern UUID_PATTERN = Pattern.compile(
            "^[0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}$"
    );

    private static final Locale VIETNAM_LOCALE = new Locale("vi", "VN");

    private MaterialToolbar toolbarBarberDetail;
    private AppCompatImageView imgDetailBarber;

    private TextView txtDetailBarberName;
    private TextView txtDetailBarberSpecialty;
    private TextView txtDetailBarberRating;
    private TextView txtDetailBarberExperience;
    private TextView txtDetailBarberBranchName;
    private TextView txtDetailBarberBranchAddress;
    private TextView txtDetailBarberServices;
    private TextView txtBarberDetailError;

    private View cardDetailBarberServices;
    private View layoutBarberDetailError;
    private ScrollView scrollBarberDetail;
    private ProgressBar progressBarberDetail;

    private MaterialButton btnViewBarberBranch;
    private MaterialButton btnBookWithBarber;
    private MaterialButton btnRetryBarberDetail;

    private Barber currentBarber;
    private Branch currentBranch;
    private BarberResponse currentPublicBarber;
    private BranchResponse currentPublicBranch;

    private String currentBarberId;
    private boolean isBarberReady = false;
    private int loadVersion = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_guest_barber_detail);

        setupWindowInsets();
        initViews();
        setupListeners();
        loadBarberDetail();
    }

    private void setupWindowInsets() {
        View root = findViewById(R.id.barberDetailRoot);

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
        toolbarBarberDetail = findViewById(R.id.toolbarBarberDetail);
        imgDetailBarber = findViewById(R.id.imgDetailBarber);

        txtDetailBarberName = findViewById(R.id.txtDetailBarberName);
        txtDetailBarberSpecialty = findViewById(R.id.txtDetailBarberSpecialty);
        txtDetailBarberRating = findViewById(R.id.txtDetailBarberRating);
        txtDetailBarberExperience = findViewById(R.id.txtDetailBarberExperience);
        txtDetailBarberBranchName = findViewById(R.id.txtDetailBarberBranchName);
        txtDetailBarberBranchAddress = findViewById(R.id.txtDetailBarberBranchAddress);
        txtDetailBarberServices = findViewById(R.id.txtDetailBarberServices);
        txtBarberDetailError = findViewById(R.id.txtBarberDetailError);

        cardDetailBarberServices = findViewById(R.id.cardDetailBarberServices);
        layoutBarberDetailError = findViewById(R.id.layoutBarberDetailError);
        scrollBarberDetail = findViewById(R.id.scrollBarberDetail);
        progressBarberDetail = findViewById(R.id.progressBarberDetail);

        btnViewBarberBranch = findViewById(R.id.btnViewBarberBranch);
        btnBookWithBarber = findViewById(R.id.btnBookWithBarber);
        btnRetryBarberDetail = findViewById(R.id.btnRetryBarberDetail);
    }

    private void setupListeners() {
        toolbarBarberDetail.setNavigationOnClickListener(v -> finish());

        btnViewBarberBranch.setOnClickListener(v -> {
            if (isBarberReady) {
                openBranchDetail();
            }
        });

        btnBookWithBarber.setOnClickListener(v -> {
            if (isBarberReady) {
                showLoginRequiredDialog();
            }
        });

        btnRetryBarberDetail.setOnClickListener(v -> loadBarberDetail());
    }

    private void loadBarberDetail() {
        final int requestId = ++loadVersion;

        currentBarber = null;
        currentBranch = null;
        currentPublicBarber = null;
        currentPublicBranch = null;
        currentBarberId = normalizeOptionalText(
                getIntent() == null
                        ? null
                        : getIntent().getStringExtra(EXTRA_BARBER_ID)
        );

        cardDetailBarberServices.setVisibility(View.GONE);
        btnViewBarberBranch.setVisibility(View.VISIBLE);
        txtDetailBarberBranchAddress.setVisibility(View.VISIBLE);

        if (currentBarberId == null) {
            showLoadError("Không tìm thấy mã Barber cần xem.", false);
            return;
        }

        showLoading();

        if (isUuid(currentBarberId)) {
            loadPublicBarber(requestId, currentBarberId);
        } else {
            loadDemoBarber(requestId, currentBarberId);
        }
    }

    private void loadDemoBarber(
            int requestId,
            @NonNull String barberId
    ) {
        Barber barber = BarberRepository.findById(barberId);

        if (barber == null) {
            showErrorAndFinish("Không tìm thấy thông tin Barber.");
            return;
        }

        if (!canApplyResult(requestId)) {
            return;
        }

        currentBarber = barber;
        currentBranch = BranchRepository.findById(barber.getBranchId());

        displayDemoBarberInfo(barber);
        showLoadedContent();
    }

    private void loadPublicBarber(
            int requestId,
            @NonNull String barberId
    ) {
        BarberRepository.getPublicBarberById(
                barberId,
                new BarberRepository.PublicBarberCallback() {

                    @Override
                    public void onSuccess(@NonNull BarberResponse barber) {
                        runOnUiThread(() -> {
                            if (!canApplyResult(requestId)) {
                                return;
                            }

                            if (!barber.isActive()
                                    || isBlank(barber.getId())
                                    || isBlank(barber.getName())
                                    || !barberId.equalsIgnoreCase(barber.getId())
                                    || !isUuid(barber.getBranchId())) {
                                showLoadError(
                                        "Thông tin Barber từ Backend không hợp lệ.",
                                        true
                                );
                                return;
                            }

                            currentPublicBarber = barber;
                            loadPublicBranch(requestId, barber.getBranchId());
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
                                        "Chi nhánh của Barber không hợp lệ hoặc đã ngừng hoạt động.",
                                        true
                                );
                                return;
                            }

                            currentPublicBranch = branch;
                            loadPublicBarberServices(requestId);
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

    private void loadPublicBarberServices(int requestId) {
        if (currentPublicBarber == null) {
            showLoadError("Không tìm thấy thông tin Barber.", true);
            return;
        }

        List<String> serviceIds = currentPublicBarber.getServiceIds();

        if (serviceIds == null || serviceIds.isEmpty()) {
            displayPublicBarberInfo();
            cardDetailBarberServices.setVisibility(View.GONE);
            showLoadedContent();
            return;
        }

        ServiceRepository.getPublicServices(
                new ServiceRepository.PublicServicesCallback() {

                    @Override
                    public void onSuccess(@NonNull List<ServiceResponse> services) {
                        runOnUiThread(() -> {
                            if (!canApplyResult(requestId)) {
                                return;
                            }

                            displayPublicBarberInfo();
                            displayAssignedServices(serviceIds, services);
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

    private void displayDemoBarberInfo(@NonNull Barber barber) {
        txtDetailBarberName.setText(
                getDisplayText(barber.getName(), "Barber chưa có tên")
        );

        showOptionalIntroduction(barber.getSpecialty());
        showRating(barber.getRating());
        showExperience(barber.getExperienceYears());

        imgDetailBarber.setImageResource(
                barber.getImageResId() > 0
                        ? barber.getImageResId()
                        : R.drawable.ic_guest_nav_account
        );

        cardDetailBarberServices.setVisibility(View.GONE);

        if (currentBranch != null) {
            txtDetailBarberBranchName.setText(
                    getDisplayText(currentBranch.getName(), "Chi nhánh đang cập nhật")
            );

            txtDetailBarberBranchAddress.setText(
                    getDisplayText(currentBranch.getAddress(), "Chưa cập nhật địa chỉ")
            );

            txtDetailBarberBranchAddress.setVisibility(View.VISIBLE);
            btnViewBarberBranch.setVisibility(View.VISIBLE);
        } else {
            txtDetailBarberBranchName.setText("Chi nhánh đang cập nhật");
            txtDetailBarberBranchAddress.setVisibility(View.GONE);
            btnViewBarberBranch.setVisibility(View.GONE);
        }
    }

    private void displayPublicBarberInfo() {
        if (currentPublicBarber == null || currentPublicBranch == null) {
            return;
        }

        txtDetailBarberName.setText(currentPublicBarber.getName());
        showOptionalIntroduction(currentPublicBarber.getBio());
        txtDetailBarberRating.setVisibility(View.GONE);
        showExperience(currentPublicBarber.getExperienceYears());
        imgDetailBarber.setImageResource(R.drawable.ic_guest_nav_account);

        txtDetailBarberBranchName.setText(
                getDisplayText(currentPublicBranch.getName(), "Chi nhánh đang cập nhật")
        );

        txtDetailBarberBranchAddress.setText(
                getDisplayText(currentPublicBranch.getAddress(), "Chưa cập nhật địa chỉ")
        );

        txtDetailBarberBranchAddress.setVisibility(View.VISIBLE);
        btnViewBarberBranch.setVisibility(View.VISIBLE);
    }

    private void displayAssignedServices(
            @NonNull List<String> serviceIds,
            @NonNull List<ServiceResponse> services
    ) {
        Map<String, String> activeServiceNames = new HashMap<>();

        for (ServiceResponse service : services) {
            if (service == null
                    || !service.isActive()
                    || isBlank(service.getId())
                    || isBlank(service.getName())) {
                continue;
            }

            activeServiceNames.put(
                    normalizeKey(service.getId()),
                    service.getName().trim()
            );
        }

        Set<String> names = new LinkedHashSet<>();

        for (String serviceId : serviceIds) {
            if (isBlank(serviceId)) {
                continue;
            }

            String name = activeServiceNames.get(normalizeKey(serviceId));

            if (!isBlank(name)) {
                names.add(name);
            }
        }

        if (names.isEmpty()) {
            cardDetailBarberServices.setVisibility(View.GONE);
            return;
        }

        StringBuilder builder = new StringBuilder();

        for (String name : names) {
            if (builder.length() > 0) {
                builder.append("\n");
            }

            builder.append("• ").append(name);
        }

        txtDetailBarberServices.setText(builder.toString());
        cardDetailBarberServices.setVisibility(View.VISIBLE);
    }

    private void showOptionalIntroduction(@Nullable String introduction) {
        String content = normalizeOptionalText(introduction);

        if (content == null) {
            txtDetailBarberSpecialty.setText("");
            txtDetailBarberSpecialty.setVisibility(View.GONE);
        } else {
            txtDetailBarberSpecialty.setText(content);
            txtDetailBarberSpecialty.setVisibility(View.VISIBLE);
        }
    }

    private void showRating(double rating) {
        if (!Double.isNaN(rating)
                && !Double.isInfinite(rating)
                && rating >= 0
                && rating <= 5) {
            txtDetailBarberRating.setText(
                    String.format(
                            VIETNAM_LOCALE,
                            "★ %.1f / 5.0",
                            rating
                    )
            );

            txtDetailBarberRating.setVisibility(View.VISIBLE);
        } else {
            txtDetailBarberRating.setVisibility(View.GONE);
        }
    }

    private void showExperience(int years) {
        txtDetailBarberExperience.setText(
                String.format(
                        VIETNAM_LOCALE,
                        "%d năm kinh nghiệm",
                        years
                )
        );
    }

    private void showLoading() {
        isBarberReady = false;
        scrollBarberDetail.setVisibility(View.GONE);
        progressBarberDetail.setVisibility(View.VISIBLE);
        layoutBarberDetailError.setVisibility(View.GONE);
        btnViewBarberBranch.setEnabled(false);
        btnBookWithBarber.setEnabled(false);
    }

    private void showLoadedContent() {
        isBarberReady = true;
        scrollBarberDetail.setVisibility(View.VISIBLE);
        progressBarberDetail.setVisibility(View.GONE);
        layoutBarberDetailError.setVisibility(View.GONE);
        btnViewBarberBranch.setEnabled(
                currentBranch != null || currentPublicBranch != null
        );
        btnBookWithBarber.setEnabled(true);
    }

    private void showLoadError(
            @Nullable String message,
            boolean canRetry
    ) {
        isBarberReady = false;
        scrollBarberDetail.setVisibility(View.GONE);
        progressBarberDetail.setVisibility(View.GONE);
        layoutBarberDetailError.setVisibility(View.VISIBLE);
        btnViewBarberBranch.setEnabled(false);
        btnBookWithBarber.setEnabled(false);

        txtBarberDetailError.setText(
                getDisplayText(message, "Không thể tải thông tin Barber.")
        );

        btnRetryBarberDetail.setVisibility(
                canRetry ? View.VISIBLE : View.GONE
        );
    }

    private void openBranchDetail() {
        if (!isBarberReady) {
            return;
        }

        String branchId = currentPublicBranch != null
                ? currentPublicBranch.getId()
                : currentBranch != null
                  ? currentBranch.getId()
                  : null;

        if (isBlank(branchId)) {
            return;
        }

        Intent intent = new Intent(
                BarberDetailActivity.this,
                BranchDetailActivity.class
        );

        intent.putExtra(
                BranchDetailActivity.EXTRA_BRANCH_ID,
                branchId
        );

        startActivity(intent);
    }

    private void showLoginRequiredDialog() {
        if (!isBarberReady) {
            return;
        }

        String barberName = currentPublicBarber != null
                ? currentPublicBarber.getName()
                : currentBarber != null
                  ? currentBarber.getName()
                  : null;

        if (isBlank(barberName)) {
            return;
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle("Yêu cầu đăng nhập")
                .setMessage(
                        "Bạn cần đăng nhập để đặt lịch với "
                                + barberName + "."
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
                BarberDetailActivity.this,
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
    private String normalizeOptionalText(@Nullable String value) {
        if (isBlank(value)) {
            return null;
        }

        return value.trim();
    }

    @NonNull
    private String normalizeKey(@Nullable String value) {
        return value == null
                ? ""
                : value.trim().toLowerCase(Locale.ROOT);
    }

    @NonNull
    private String getDisplayText(
            @Nullable String value,
            @NonNull String fallback
    ) {
        return isBlank(value) ? fallback : value.trim();
    }

    private boolean isBlank(@Nullable String value) {
        return value == null || value.trim().isEmpty();
    }

    private boolean isUuid(@Nullable String value) {
        return value != null && UUID_PATTERN.matcher(value).matches();
    }

    private boolean canApplyResult(int requestId) {
        return requestId == loadVersion
                && !isFinishing()
                && !isDestroyed();
    }

    @Override
    protected void onDestroy() {
        loadVersion++;
        super.onDestroy();
    }
}
