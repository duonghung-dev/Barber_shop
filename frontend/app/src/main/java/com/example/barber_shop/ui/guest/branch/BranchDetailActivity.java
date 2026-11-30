
package com.example.barber_shop.ui.guest.branch;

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
import com.example.barber_shop.data.remote.dto.response.BranchResponse;
import com.example.barber_shop.data.repository.BranchRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.example.barber_shop.ui.guest.service.ServiceListActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.Locale;
import java.util.regex.Pattern;

public class BranchDetailActivity extends AppCompatActivity {

    public static final String EXTRA_BRANCH_ID = "extra_branch_id";

    private static final Pattern UUID_PATTERN = Pattern.compile(
            "^[0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}$"
    );

    private MaterialToolbar toolbarBranchDetail;
    private AppCompatImageView imgDetailBranch;

    private TextView txtDetailBranchName;
    private TextView txtDetailBranchRating;
    private TextView txtDetailBranchAddress;
    private TextView txtDetailBranchHours;
    private TextView txtDetailBranchPhone;
    private TextView txtDetailBranchDescription;
    private TextView txtBranchDetailError;

    private View layoutDetailBranchPhone;
    private View cardDetailBranchDescription;
    private View layoutBranchDetailError;

    private ScrollView scrollBranchDetail;
    private ProgressBar progressBranchDetail;
    private MaterialButton btnViewBranchServices;
    private MaterialButton btnBookAtBranch;
    private MaterialButton btnRetryBranchDetail;

    private Branch currentBranch;
    private BranchResponse currentPublicBranch;
    private String currentBranchId;
    private boolean isBranchReady = false;
    private int loadVersion = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_guest_branch_detail);

        setupWindowInsets();
        initViews();
        setupListeners();
        loadBranchDetail();
    }

    private void setupWindowInsets() {
        View root = findViewById(R.id.branchDetailRoot);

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
        toolbarBranchDetail = findViewById(R.id.toolbarBranchDetail);
        imgDetailBranch = findViewById(R.id.imgDetailBranch);

        txtDetailBranchName = findViewById(R.id.txtDetailBranchName);
        txtDetailBranchRating = findViewById(R.id.txtDetailBranchRating);
        txtDetailBranchAddress = findViewById(R.id.txtDetailBranchAddress);
        txtDetailBranchHours = findViewById(R.id.txtDetailBranchHours);
        txtDetailBranchPhone = findViewById(R.id.txtDetailBranchPhone);
        txtDetailBranchDescription = findViewById(R.id.txtDetailBranchDescription);
        txtBranchDetailError = findViewById(R.id.txtBranchDetailError);

        layoutDetailBranchPhone = findViewById(R.id.layoutDetailBranchPhone);
        cardDetailBranchDescription = findViewById(R.id.cardDetailBranchDescription);
        layoutBranchDetailError = findViewById(R.id.layoutBranchDetailError);

        scrollBranchDetail = findViewById(R.id.scrollBranchDetail);
        progressBranchDetail = findViewById(R.id.progressBranchDetail);
        btnViewBranchServices = findViewById(R.id.btnViewBranchServices);
        btnBookAtBranch = findViewById(R.id.btnBookAtBranch);
        btnRetryBranchDetail = findViewById(R.id.btnRetryBranchDetail);
    }

    private void setupListeners() {
        toolbarBranchDetail.setNavigationOnClickListener(
                v -> finish()
        );

        btnViewBranchServices.setOnClickListener(
                v -> {
                    if (isBranchReady) {
                        openServiceList();
                    }
                }
        );

        btnBookAtBranch.setOnClickListener(
                v -> {
                    if (isBranchReady) {
                        showLoginRequiredDialog();
                    }
                }
        );

        btnRetryBranchDetail.setOnClickListener(
                v -> loadBranchDetail()
        );
    }

    private void loadBranchDetail() {
        int requestId = ++loadVersion;

        currentBranch = null;
        currentPublicBranch = null;
        currentBranchId = normalizeOptionalText(
                getIntent() == null
                        ? null
                        : getIntent().getStringExtra(EXTRA_BRANCH_ID)
        );

        if (currentBranchId == null) {
            showLoadError(
                    "Không tìm thấy mã chi nhánh cần xem.",
                    false
            );
            return;
        }

        showLoading();

        if (UUID_PATTERN.matcher(currentBranchId).matches()) {
            loadPublicBranch(requestId, currentBranchId);
        } else {
            loadDemoBranch(requestId, currentBranchId);
        }
    }

    private void loadDemoBranch(
            int requestId,
            @NonNull String branchId
    ) {
        Branch branch = BranchRepository.findById(branchId);

        if (branch == null) {
            showErrorAndFinish("Không tìm thấy thông tin chi nhánh.");
            return;
        }

        if (!canApplyResult(requestId)) {
            return;
        }

        currentBranch = branch;
        displayDemoBranchInfo(branch);
        showLoadedContent();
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
                                    || isBlank(branch.getName())
                                    || !branchId.equalsIgnoreCase(branch.getId())) {
                                showLoadError(
                                        "Thông tin chi nhánh từ Backend không hợp lệ.",
                                        true
                                );
                                return;
                            }

                            currentPublicBranch = branch;
                            displayPublicBranchInfo(branch);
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

    private void displayDemoBranchInfo(@NonNull Branch branch) {
        txtDetailBranchName.setText(
                getDisplayText(branch.getName(), "Chi nhánh chưa có tên")
        );

        txtDetailBranchAddress.setText(
                getDisplayText(branch.getAddress(), "Chưa cập nhật địa chỉ")
        );

        txtDetailBranchHours.setText(
                getDisplayText(branch.getWorkingHours(), "Chưa cập nhật giờ hoạt động")
        );

        double rating = branch.getRating();

        if (Double.isNaN(rating)
                || Double.isInfinite(rating)
                || rating < 0
                || rating > 5) {
            txtDetailBranchRating.setVisibility(View.GONE);
        } else {
            txtDetailBranchRating.setText(
                    String.format(
                            new Locale("vi", "VN"),
                            "★ %.1f / 5.0",
                            rating
                    )
            );
            txtDetailBranchRating.setVisibility(View.VISIBLE);
        }

        imgDetailBranch.setImageResource(
                branch.getImageResId() > 0
                        ? branch.getImageResId()
                        : R.drawable.ic_guest_nav_branch
        );

        layoutDetailBranchPhone.setVisibility(View.GONE);
        cardDetailBranchDescription.setVisibility(View.GONE);
    }

    private void displayPublicBranchInfo(@NonNull BranchResponse branch) {
        txtDetailBranchName.setText(
                getDisplayText(branch.getName(), "Chi nhánh chưa có tên")
        );

        txtDetailBranchAddress.setText(
                getDisplayText(branch.getAddress(), "Chưa cập nhật địa chỉ")
        );

        txtDetailBranchHours.setText(
                formatWorkingHours(
                        branch.getOpeningTime(),
                        branch.getClosingTime()
                )
        );

        txtDetailBranchRating.setVisibility(View.GONE);
        imgDetailBranch.setImageResource(R.drawable.ic_guest_nav_branch);

        String phone = normalizeOptionalText(branch.getPhoneNumber());

        if (phone == null) {
            layoutDetailBranchPhone.setVisibility(View.GONE);
        } else {
            txtDetailBranchPhone.setText(phone);
            layoutDetailBranchPhone.setVisibility(View.VISIBLE);
        }

        String description = normalizeOptionalText(branch.getDescription());

        if (description == null) {
            cardDetailBranchDescription.setVisibility(View.GONE);
        } else {
            txtDetailBranchDescription.setText(description);
            cardDetailBranchDescription.setVisibility(View.VISIBLE);
        }
    }

    @NonNull
    private String formatWorkingHours(
            @Nullable String openingTime,
            @Nullable String closingTime
    ) {
        String opening = normalizeOptionalText(openingTime);
        String closing = normalizeOptionalText(closingTime);

        if (opening != null && closing != null) {
            return opening + " - " + closing;
        }

        if (opening != null) {
            return "Mở cửa: " + opening;
        }

        if (closing != null) {
            return "Đóng cửa: " + closing;
        }

        return "Chưa cập nhật giờ hoạt động";
    }

    private void showLoading() {
        isBranchReady = false;
        scrollBranchDetail.setVisibility(View.GONE);
        progressBranchDetail.setVisibility(View.VISIBLE);
        layoutBranchDetailError.setVisibility(View.GONE);
        btnViewBranchServices.setEnabled(false);
        btnBookAtBranch.setEnabled(false);
    }

    private void showLoadedContent() {
        isBranchReady = true;
        scrollBranchDetail.setVisibility(View.VISIBLE);
        progressBranchDetail.setVisibility(View.GONE);
        layoutBranchDetailError.setVisibility(View.GONE);
        btnViewBranchServices.setEnabled(true);
        btnBookAtBranch.setEnabled(true);
    }

    private void showLoadError(
            @Nullable String message,
            boolean canRetry
    ) {
        isBranchReady = false;
        scrollBranchDetail.setVisibility(View.GONE);
        progressBranchDetail.setVisibility(View.GONE);
        layoutBranchDetailError.setVisibility(View.VISIBLE);
        btnViewBranchServices.setEnabled(false);
        btnBookAtBranch.setEnabled(false);

        txtBranchDetailError.setText(
                getDisplayText(message, "Không thể tải thông tin chi nhánh.")
        );

        btnRetryBranchDetail.setVisibility(
                canRetry ? View.VISIBLE : View.GONE
        );
    }

    private void openServiceList() {
        if (!isBranchReady) {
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
                BranchDetailActivity.this,
                ServiceListActivity.class
        );

        intent.putExtra(
                ServiceListActivity.EXTRA_BRANCH_ID,
                branchId
        );

        startActivity(intent);
    }

    private void showLoginRequiredDialog() {
        if (!isBranchReady) {
            return;
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle("Yêu cầu đăng nhập")
                .setMessage("Bạn cần đăng nhập để đặt lịch tại chi nhánh này.")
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
                BranchDetailActivity.this,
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
        if (value == null || value.trim().isEmpty()) {
            return null;
        }

        return value.trim();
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
