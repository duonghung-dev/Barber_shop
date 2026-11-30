
package com.example.barber_shop.ui.admin.branch;

import android.content.Intent;
import android.content.res.Resources;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.NestedScrollView;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.model.Branch;
import com.example.barber_shop.data.repository.BranchRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AdminBranchDetailActivity extends AppCompatActivity {

    public static final String EXTRA_BRANCH_ID =
            "extra_admin_branch_id";

    private static final String TAG =
            "AdminBranchDetailActivity";

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private MaterialToolbar toolbarAdminBranchDetail;

    private NestedScrollView scrollAdminBranchDetailContent;

    private ImageView imgAdminBranchDetail;

    private TextView txtAdminBranchDetailName;
    private TextView txtAdminBranchDetailCode;
    private TextView txtAdminBranchDetailStatus;
    private TextView txtAdminBranchDetailAddress;
    private TextView txtAdminBranchDetailWorkingHours;
    private TextView txtAdminBranchDetailRating;
    private TextView txtAdminBranchDetailStatusDescription;

    private MaterialCardView cardAdminBranchDetailStatus;

    private View layoutAdminBranchDetailLoading;
    private View layoutAdminBranchDetailNotFound;
    private View layoutAdminBranchDetailError;
    private View layoutAdminBranchDetailActions;

    private TextView txtAdminBranchDetailErrorMessage;

    private View btnAdminBranchDetailBackToList;
    private View btnAdminBranchDetailRetry;
    private View btnAdminBranchDetailEdit;
    private TextView btnAdminBranchDetailToggleStatus;

    private ProgressBar progressAdminBranchDetailAction;

    private SessionManager sessionManager;

    private final ExecutorService branchExecutor =
            Executors.newSingleThreadExecutor();

    @Nullable
    private Branch currentBranch;

    @Nullable
    private String branchId;

    private boolean isRedirectingToLogin = false;
    private boolean isUpdatingStatus = false;

    private int loadRequestVersion = 0;

    private enum DetailState {
        LOADING,
        CONTENT,
        NOT_FOUND,
        ERROR
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);

        if (!hasValidAdminSession()) {
            openLogin();
            return;
        }

        EdgeToEdge.enable(this);

        setContentView(R.layout.activity_admin_branch_detail);

        setupWindowInsets();
        initViews();
        readBranchId();
        setupListeners();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (isFinishing() || isRedirectingToLogin) {
            return;
        }

        if (!ensureAdminSession()) {
            return;
        }

        if (!isUpdatingStatus) {
            loadBranch();
        }
    }

    private void setupWindowInsets() {
        View root = findViewById(R.id.adminBranchDetailRoot);

        final int initialLeft = root.getPaddingLeft();
        final int initialTop = root.getPaddingTop();
        final int initialRight = root.getPaddingRight();
        final int initialBottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (view, windowInsets) -> {
                    Insets insets = windowInsets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
                    );

                    view.setPadding(
                            initialLeft + insets.left,
                            initialTop + insets.top,
                            initialRight + insets.right,
                            initialBottom + insets.bottom
                    );

                    return windowInsets;
                }
        );

        ViewCompat.requestApplyInsets(root);
    }

    private void initViews() {
        toolbarAdminBranchDetail = findViewById(
                R.id.toolbarAdminBranchDetail
        );

        scrollAdminBranchDetailContent = findViewById(
                R.id.scrollAdminBranchDetailContent
        );

        imgAdminBranchDetail = findViewById(
                R.id.imgAdminBranchDetail
        );

        txtAdminBranchDetailName = findViewById(
                R.id.txtAdminBranchDetailName
        );

        txtAdminBranchDetailCode = findViewById(
                R.id.txtAdminBranchDetailCode
        );

        txtAdminBranchDetailStatus = findViewById(
                R.id.txtAdminBranchDetailStatus
        );

        txtAdminBranchDetailAddress = findViewById(
                R.id.txtAdminBranchDetailAddress
        );

        txtAdminBranchDetailWorkingHours = findViewById(
                R.id.txtAdminBranchDetailWorkingHours
        );

        txtAdminBranchDetailRating = findViewById(
                R.id.txtAdminBranchDetailRating
        );

        txtAdminBranchDetailStatusDescription = findViewById(
                R.id.txtAdminBranchDetailStatusDescription
        );

        cardAdminBranchDetailStatus = findViewById(
                R.id.cardAdminBranchDetailStatus
        );

        layoutAdminBranchDetailLoading = findViewById(
                R.id.layoutAdminBranchDetailLoading
        );

        layoutAdminBranchDetailNotFound = findViewById(
                R.id.layoutAdminBranchDetailNotFound
        );

        layoutAdminBranchDetailError = findViewById(
                R.id.layoutAdminBranchDetailError
        );

        layoutAdminBranchDetailActions = findViewById(
                R.id.layoutAdminBranchDetailActions
        );

        txtAdminBranchDetailErrorMessage = findViewById(
                R.id.txtAdminBranchDetailErrorMessage
        );

        btnAdminBranchDetailBackToList = findViewById(
                R.id.btnAdminBranchDetailBackToList
        );

        btnAdminBranchDetailRetry = findViewById(
                R.id.btnAdminBranchDetailRetry
        );

        btnAdminBranchDetailEdit = findViewById(
                R.id.btnAdminBranchDetailEdit
        );

        btnAdminBranchDetailToggleStatus = findViewById(
                R.id.btnAdminBranchDetailToggleStatus
        );

        progressAdminBranchDetailAction = findViewById(
                R.id.progressAdminBranchDetailAction
        );
    }

    private void readBranchId() {
        Intent intent = getIntent();

        if (intent == null) {
            branchId = null;
            return;
        }

        String receivedId = intent.getStringExtra(
                EXTRA_BRANCH_ID
        );

        if (receivedId == null
                || receivedId.trim().isEmpty()) {
            branchId = null;
            return;
        }

        branchId = receivedId.trim();
    }

    private void setupListeners() {
        toolbarAdminBranchDetail.setNavigationOnClickListener(
                v -> getOnBackPressedDispatcher().onBackPressed()
        );

        btnAdminBranchDetailBackToList.setOnClickListener(
                v -> finish()
        );

        btnAdminBranchDetailRetry.setOnClickListener(
                v -> loadBranch()
        );

        btnAdminBranchDetailEdit.setOnClickListener(
                v -> openEditBranch()
        );

        btnAdminBranchDetailToggleStatus.setOnClickListener(
                v -> confirmToggleBranchStatus()
        );
    }

    private void loadBranch() {
        if (!ensureAdminSession()) {
            return;
        }

        if (branchId == null || branchId.isEmpty()) {
            currentBranch = null;

            showDetailState(
                    DetailState.NOT_FOUND
            );

            return;
        }

        if (branchExecutor.isShutdown()) {
            return;
        }

        int currentRequestVersion =
                ++loadRequestVersion;

        showDetailState(
                DetailState.LOADING
        );

        branchExecutor.execute(() -> {
            try {
                Branch branch =
                        BranchRepository.findManagedById(
                                getApplicationContext(),
                                branchId
                        );

                runOnUiThread(() -> {
                    if (!canHandleLoadResult(
                            currentRequestVersion
                    )) {
                        return;
                    }

                    currentBranch = branch;

                    if (branch == null) {
                        showDetailState(
                                DetailState.NOT_FOUND
                        );
                        return;
                    }

                    bindBranchData(branch);

                    showDetailState(
                            DetailState.CONTENT
                    );
                });

            } catch (RuntimeException exception) {
                Log.e(
                        TAG,
                        "Không thể tải chi tiết chi nhánh.",
                        exception
                );

                runOnUiThread(() -> {
                    if (!canHandleLoadResult(
                            currentRequestVersion
                    )) {
                        return;
                    }

                    currentBranch = null;

                    txtAdminBranchDetailErrorMessage.setText(
                            "Không thể đọc dữ liệu chi nhánh. "
                                    + "Vui lòng thử lại."
                    );

                    showDetailState(
                            DetailState.ERROR
                    );
                });
            }
        });
    }

    private boolean canHandleLoadResult(
            int requestVersion
    ) {
        if (isFinishing()
                || isDestroyed()
                || isRedirectingToLogin) {
            return false;
        }

        if (requestVersion != loadRequestVersion) {
            return false;
        }

        return ensureAdminSession();
    }

    private void bindBranchData(
            @NonNull Branch branch
    ) {
        txtAdminBranchDetailName.setText(
                getDisplayText(
                        branch.getName(),
                        "Chưa có tên chi nhánh"
                )
        );

        txtAdminBranchDetailCode.setText(
                "Mã chi nhánh: "
                        + getDisplayText(
                        branch.getId(),
                        "—"
                )
        );

        txtAdminBranchDetailAddress.setText(
                getDisplayText(
                        branch.getAddress(),
                        "Chưa cập nhật địa chỉ"
                )
        );

        txtAdminBranchDetailWorkingHours.setText(
                getDisplayText(
                        branch.getWorkingHours(),
                        "Chưa cập nhật giờ hoạt động"
                )
        );

        bindBranchImage(branch);
        bindBranchRating(branch);
        bindBranchStatus(branch);
    }

    private void bindBranchImage(
            @NonNull Branch branch
    ) {
        int imageResId = branch.getImageResId();

        if (imageResId == 0) {
            imageResId = R.drawable.ic_guest_nav_branch;
        }

        try {
            imgAdminBranchDetail.setImageResource(
                    imageResId
            );

        } catch (Resources.NotFoundException exception) {
            imgAdminBranchDetail.setImageResource(
                    R.drawable.ic_guest_nav_branch
            );
        }
    }

    private void bindBranchRating(
            @NonNull Branch branch
    ) {
        double rating = branch.getRating();

        if (Double.isNaN(rating)
                || Double.isInfinite(rating)
                || rating <= 0
                || rating > 5) {
            txtAdminBranchDetailRating.setText(
                    "Chưa có đánh giá"
            );
            return;
        }

        txtAdminBranchDetailRating.setText(
                String.format(
                        VIETNAM_LOCALE,
                        "%.1f / 5",
                        rating
                )
        );
    }

    private void bindBranchStatus(
            @NonNull Branch branch
    ) {
        int surfaceColor = ContextCompat.getColor(
                this,
                R.color.surface
        );

        if (branch.isActive()) {
            int statusColor = ContextCompat.getColor(
                    this,
                    R.color.status_completed
            );

            txtAdminBranchDetailStatus.setText(
                    "Đang hoạt động"
            );

            txtAdminBranchDetailStatus.setTextColor(
                    statusColor
            );

            cardAdminBranchDetailStatus.setCardBackgroundColor(
                    ColorUtils.blendARGB(
                            surfaceColor,
                            statusColor,
                            0.12f
                    )
            );

            txtAdminBranchDetailStatusDescription.setText(
                    "Chi nhánh đang được đánh dấu "
                            + "là hoạt động trong dữ liệu quản trị."
            );

            btnAdminBranchDetailToggleStatus.setText(
                    "Ngừng hoạt động"
            );

            btnAdminBranchDetailToggleStatus.setEnabled(
                    !isUpdatingStatus
            );

            return;
        }

        if (branch.isInactive()) {
            int statusColor = ContextCompat.getColor(
                    this,
                    R.color.status_cancelled
            );

            txtAdminBranchDetailStatus.setText(
                    "Ngừng hoạt động"
            );

            txtAdminBranchDetailStatus.setTextColor(
                    statusColor
            );

            cardAdminBranchDetailStatus.setCardBackgroundColor(
                    ColorUtils.blendARGB(
                            surfaceColor,
                            statusColor,
                            0.12f
                    )
            );

            txtAdminBranchDetailStatusDescription.setText(
                    "Chi nhánh đang được đánh dấu "
                            + "ngừng hoạt động trong dữ liệu quản trị."
            );

            btnAdminBranchDetailToggleStatus.setText(
                    "Kích hoạt lại"
            );

            btnAdminBranchDetailToggleStatus.setEnabled(
                    !isUpdatingStatus
            );

            return;
        }

        txtAdminBranchDetailStatus.setText(
                "Chưa xác định"
        );

        txtAdminBranchDetailStatus.setTextColor(
                ContextCompat.getColor(
                        this,
                        R.color.primary_dark
                )
        );

        cardAdminBranchDetailStatus.setCardBackgroundColor(
                ContextCompat.getColor(
                        this,
                        R.color.primary_light
                )
        );

        txtAdminBranchDetailStatusDescription.setText(
                "Chưa có thông tin trạng thái hợp lệ. "
                        + "Không thể thay đổi trạng thái chi nhánh."
        );

        btnAdminBranchDetailToggleStatus.setText(
                "Chưa có trạng thái"
        );

        btnAdminBranchDetailToggleStatus.setEnabled(
                false
        );
    }

    private String getDisplayText(
            @Nullable String value,
            String fallback
    ) {
        if (value == null
                || value.trim().isEmpty()) {
            return fallback;
        }

        return value.trim();
    }

    private void showDetailState(
            DetailState state
    ) {
        boolean isLoading =
                state == DetailState.LOADING;

        boolean isContent =
                state == DetailState.CONTENT;

        boolean isNotFound =
                state == DetailState.NOT_FOUND;

        boolean isError =
                state == DetailState.ERROR;

        scrollAdminBranchDetailContent.setVisibility(
                isContent ? View.VISIBLE : View.GONE
        );

        layoutAdminBranchDetailLoading.setVisibility(
                isLoading ? View.VISIBLE : View.GONE
        );

        layoutAdminBranchDetailNotFound.setVisibility(
                isNotFound ? View.VISIBLE : View.GONE
        );

        layoutAdminBranchDetailError.setVisibility(
                isError ? View.VISIBLE : View.GONE
        );

        layoutAdminBranchDetailActions.setVisibility(
                isContent ? View.VISIBLE : View.GONE
        );

        if (isContent) {
            scrollAdminBranchDetailContent.scrollTo(
                    0,
                    0
            );
        }
    }

    private void openEditBranch() {
        if (!ensureAdminSession()) {
            return;
        }

        if (isUpdatingStatus || currentBranch == null) {
            return;
        }

        String selectedBranchId = currentBranch.getId();

        if (selectedBranchId == null
                || selectedBranchId.trim().isEmpty()) {
            Toast.makeText(
                    this,
                    "Không tìm thấy mã chi nhánh cần chỉnh sửa.",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        Intent intent = new Intent(
                AdminBranchDetailActivity.this,
                AdminBranchFormActivity.class
        );

        intent.putExtra(
                AdminBranchFormActivity.EXTRA_BRANCH_ID,
                selectedBranchId.trim()
        );

        startActivity(intent);
    }

    private void confirmToggleBranchStatus() {
        if (!ensureAdminSession()) {
            return;
        }

        if (isUpdatingStatus || currentBranch == null) {
            return;
        }

        final Branch branch = currentBranch;

        if (!branch.hasKnownStatus()) {
            Toast.makeText(
                    this,
                    "Trạng thái chi nhánh chưa hợp lệ.",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        final boolean isDeactivating =
                branch.isActive();

        final String newStatus =
                isDeactivating
                        ? Branch.STATUS_INACTIVE
                        : Branch.STATUS_ACTIVE;

        String title =
                isDeactivating
                        ? "Ngừng hoạt động chi nhánh?"
                        : "Kích hoạt lại chi nhánh?";

        String message;

        if (isDeactivating) {
            message =
                    "Bạn có muốn đánh dấu chi nhánh \""
                            + branch.getName()
                            + "\" là ngừng hoạt động không?\n\n"
                            + "Ứng dụng hiện chưa kiểm tra được "
                            + "Booking liên quan. Thao tác này chỉ "
                            + "cập nhật trạng thái trong dữ liệu "
                            + "cục bộ, chưa xử lý lịch hẹn "
                            + "hoặc đồng bộ lên Backend.";
        } else {
            message =
                    "Bạn có muốn đánh dấu chi nhánh \""
                            + branch.getName()
                            + "\" là đang hoạt động không?\n\n"
                            + "Trạng thái chỉ được cập nhật "
                            + "trên thiết bị hiện tại, "
                            + "chưa đồng bộ lên Backend.";
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setMessage(message)
                .setNegativeButton(
                        "Hủy",
                        (dialog, which) -> dialog.dismiss()
                )
                .setPositiveButton(
                        isDeactivating
                                ? "Xác nhận ngừng"
                                : "Kích hoạt",
                        (dialog, which) -> updateBranchStatus(
                                branch.getId(),
                                newStatus
                        )
                )
                .show();
    }

    private void updateBranchStatus(
            @NonNull String targetBranchId,
            @NonNull String newStatus
    ) {
        if (!ensureAdminSession()) {
            return;
        }

        if (isUpdatingStatus
                || branchExecutor.isShutdown()) {
            return;
        }

        isUpdatingStatus = true;
        setActionLoading(true);

        branchExecutor.execute(() -> {
            boolean isUpdated = false;
            RuntimeException error = null;

            try {
                isUpdated =
                        BranchRepository.updateManagedBranchStatus(
                                getApplicationContext(),
                                targetBranchId,
                                newStatus
                        );

            } catch (RuntimeException exception) {
                error = exception;

                Log.e(
                        TAG,
                        "Không thể cập nhật trạng thái chi nhánh.",
                        exception
                );
            }

            final boolean updateSucceeded = isUpdated;
            final RuntimeException updateError = error;

            runOnUiThread(() -> {
                if (isFinishing()
                        || isDestroyed()
                        || isRedirectingToLogin) {
                    return;
                }

                if (!ensureAdminSession()) {
                    return;
                }

                isUpdatingStatus = false;
                setActionLoading(false);

                if (updateSucceeded) {
                    Toast.makeText(
                            this,
                            "Đã lưu trạng thái chi nhánh trên thiết bị.",
                            Toast.LENGTH_SHORT
                    ).show();

                    loadBranch();
                    return;
                }

                String message = updateError == null
                        ? "Không thể lưu trạng thái chi nhánh."
                        : "Đã xảy ra lỗi khi cập nhật chi nhánh.";

                Toast.makeText(
                        this,
                        message,
                        Toast.LENGTH_LONG
                ).show();
            });
        });
    }

    private void setActionLoading(
            boolean loading
    ) {
        progressAdminBranchDetailAction.setVisibility(
                loading ? View.VISIBLE : View.GONE
        );

        btnAdminBranchDetailEdit.setEnabled(
                !loading
        );

        if (loading) {
            btnAdminBranchDetailToggleStatus.setEnabled(
                    false
            );
            return;
        }

        btnAdminBranchDetailToggleStatus.setEnabled(
                currentBranch != null
                        && currentBranch.hasKnownStatus()
        );
    }

    private boolean hasValidAdminSession() {
        if (sessionManager == null
                || !sessionManager.isAdmin()) {
            return false;
        }

        String userId = sessionManager.getUserId();

        return userId != null
                && !userId.trim().isEmpty();
    }

    private boolean ensureAdminSession() {
        if (hasValidAdminSession()) {
            return true;
        }

        openLogin();
        return false;
    }

    private void openLogin() {
        if (isRedirectingToLogin) {
            return;
        }

        isRedirectingToLogin = true;

        Intent intent = new Intent(
                AdminBranchDetailActivity.this,
                LoginActivity.class
        );

        intent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);
        finish();
    }

    @Override
    protected void onDestroy() {
        branchExecutor.shutdownNow();
        super.onDestroy();
    }
}
