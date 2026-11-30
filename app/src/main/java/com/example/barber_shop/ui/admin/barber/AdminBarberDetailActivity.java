
package com.example.barber_shop.ui.admin.barber;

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
import com.example.barber_shop.data.model.Barber;
import com.example.barber_shop.data.model.Branch;
import com.example.barber_shop.data.repository.BarberRepository;
import com.example.barber_shop.data.repository.BranchRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AdminBarberDetailActivity extends AppCompatActivity {

    public static final String EXTRA_BARBER_ID =
            "extra_admin_barber_id";

    private static final String TAG =
            "AdminBarberDetailActivity";

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private MaterialToolbar toolbarAdminBarberDetail;

    private NestedScrollView scrollAdminBarberDetailContent;

    private ImageView imgAdminBarberDetail;

    private TextView txtAdminBarberDetailName;
    private TextView txtAdminBarberDetailCode;
    private TextView txtAdminBarberDetailStatus;
    private TextView txtAdminBarberDetailBranch;
    private TextView txtAdminBarberDetailPhone;
    private TextView txtAdminBarberDetailSpecialty;
    private TextView txtAdminBarberDetailExperience;
    private TextView txtAdminBarberDetailRating;
    private TextView txtAdminBarberDetailStatusDescription;

    private MaterialCardView cardAdminBarberDetailStatus;

    private View layoutAdminBarberDetailLoading;
    private View layoutAdminBarberDetailNotFound;
    private View layoutAdminBarberDetailError;
    private View layoutAdminBarberDetailActions;

    private TextView txtAdminBarberDetailErrorMessage;

    private View btnAdminBarberDetailBackToList;
    private View btnAdminBarberDetailRetry;
    private View btnAdminBarberDetailEdit;
    private TextView btnAdminBarberDetailToggleStatus;

    private ProgressBar progressAdminBarberDetailAction;

    private SessionManager sessionManager;

    private final ExecutorService barberExecutor =
            Executors.newSingleThreadExecutor();

    @Nullable
    private Barber currentBarber;

    @Nullable
    private String barberId;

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

        setContentView(
                R.layout.activity_admin_barber_detail
        );

        setupWindowInsets();
        initViews();
        readBarberId();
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
            loadBarber();
        }
    }

    private void setupWindowInsets() {
        View root = findViewById(
                R.id.adminBarberDetailRoot
        );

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
        toolbarAdminBarberDetail = findViewById(
                R.id.toolbarAdminBarberDetail
        );

        scrollAdminBarberDetailContent = findViewById(
                R.id.scrollAdminBarberDetailContent
        );

        imgAdminBarberDetail = findViewById(
                R.id.imgAdminBarberDetail
        );

        txtAdminBarberDetailName = findViewById(
                R.id.txtAdminBarberDetailName
        );

        txtAdminBarberDetailCode = findViewById(
                R.id.txtAdminBarberDetailCode
        );

        txtAdminBarberDetailStatus = findViewById(
                R.id.txtAdminBarberDetailStatus
        );

        txtAdminBarberDetailBranch = findViewById(
                R.id.txtAdminBarberDetailBranch
        );

        txtAdminBarberDetailPhone = findViewById(
                R.id.txtAdminBarberDetailPhone
        );

        txtAdminBarberDetailSpecialty = findViewById(
                R.id.txtAdminBarberDetailSpecialty
        );

        txtAdminBarberDetailExperience = findViewById(
                R.id.txtAdminBarberDetailExperience
        );

        txtAdminBarberDetailRating = findViewById(
                R.id.txtAdminBarberDetailRating
        );

        txtAdminBarberDetailStatusDescription = findViewById(
                R.id.txtAdminBarberDetailStatusDescription
        );

        cardAdminBarberDetailStatus = findViewById(
                R.id.cardAdminBarberDetailStatus
        );

        layoutAdminBarberDetailLoading = findViewById(
                R.id.layoutAdminBarberDetailLoading
        );

        layoutAdminBarberDetailNotFound = findViewById(
                R.id.layoutAdminBarberDetailNotFound
        );

        layoutAdminBarberDetailError = findViewById(
                R.id.layoutAdminBarberDetailError
        );

        layoutAdminBarberDetailActions = findViewById(
                R.id.layoutAdminBarberDetailActions
        );

        txtAdminBarberDetailErrorMessage = findViewById(
                R.id.txtAdminBarberDetailErrorMessage
        );

        btnAdminBarberDetailBackToList = findViewById(
                R.id.btnAdminBarberDetailBackToList
        );

        btnAdminBarberDetailRetry = findViewById(
                R.id.btnAdminBarberDetailRetry
        );

        btnAdminBarberDetailEdit = findViewById(
                R.id.btnAdminBarberDetailEdit
        );

        btnAdminBarberDetailToggleStatus = findViewById(
                R.id.btnAdminBarberDetailToggleStatus
        );

        progressAdminBarberDetailAction = findViewById(
                R.id.progressAdminBarberDetailAction
        );
    }

    private void readBarberId() {
        Intent intent = getIntent();

        if (intent == null) {
            barberId = null;
            return;
        }

        String receivedId = intent.getStringExtra(
                EXTRA_BARBER_ID
        );

        if (receivedId == null
                || receivedId.trim().isEmpty()) {
            barberId = null;
            return;
        }

        barberId = receivedId.trim();
    }

    private void setupListeners() {
        toolbarAdminBarberDetail.setNavigationOnClickListener(
                v -> getOnBackPressedDispatcher().onBackPressed()
        );

        btnAdminBarberDetailBackToList.setOnClickListener(
                v -> finish()
        );

        btnAdminBarberDetailRetry.setOnClickListener(
                v -> loadBarber()
        );

        btnAdminBarberDetailEdit.setOnClickListener(
                v -> openEditBarber()
        );

        btnAdminBarberDetailToggleStatus.setOnClickListener(
                v -> confirmToggleBarberStatus()
        );
    }

    private void loadBarber() {
        if (!ensureAdminSession()) {
            return;
        }

        if (isUpdatingStatus || barberExecutor.isShutdown()) {
            return;
        }

        if (barberId == null || barberId.isEmpty()) {
            currentBarber = null;

            showDetailState(
                    DetailState.NOT_FOUND
            );

            return;
        }

        int currentRequestVersion =
                ++loadRequestVersion;

        showDetailState(
                DetailState.LOADING
        );

        barberExecutor.execute(() -> {
            try {
                Barber barber =
                        BarberRepository.findManagedById(
                                getApplicationContext(),
                                barberId
                        );

                String branchLabel = "";

                if (barber != null) {
                    branchLabel = resolveBranchLabel(barber);
                }

                final String resolvedBranchLabel = branchLabel;

                runOnUiThread(() -> {
                    if (!canHandleLoadResult(
                            currentRequestVersion
                    )) {
                        return;
                    }

                    currentBarber = barber;

                    if (barber == null) {
                        showDetailState(
                                DetailState.NOT_FOUND
                        );

                        return;
                    }

                    bindBarberData(
                            barber,
                            resolvedBranchLabel
                    );

                    showDetailState(
                            DetailState.CONTENT
                    );
                });

            } catch (RuntimeException exception) {
                Log.e(
                        TAG,
                        "Không thể tải chi tiết Barber.",
                        exception
                );

                runOnUiThread(() -> {
                    if (!canHandleLoadResult(
                            currentRequestVersion
                    )) {
                        return;
                    }

                    currentBarber = null;

                    txtAdminBarberDetailErrorMessage.setText(
                            "Không thể đọc dữ liệu Barber. "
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

        if (isUpdatingStatus) {
            return false;
        }

        return ensureAdminSession();
    }

    @NonNull
    private String resolveBranchLabel(
            @NonNull Barber barber
    ) {
        String branchId = barber.getBranchId();

        if (branchId == null
                || branchId.trim().isEmpty()) {
            return "Chưa xác định chi nhánh";
        }

        String normalizedBranchId = branchId.trim();

        Branch branch =
                BranchRepository.findManagedById(
                        getApplicationContext(),
                        normalizedBranchId
                );

        if (branch == null) {
            return "Mã chi nhánh: " + normalizedBranchId;
        }

        String branchName = branch.getName();

        if (branchName == null
                || branchName.trim().isEmpty()) {
            return "Mã chi nhánh: " + normalizedBranchId;
        }

        return branchName.trim()
                + " (" + normalizedBranchId + ")";
    }

    private void bindBarberData(
            @NonNull Barber barber,
            @NonNull String branchLabel
    ) {
        txtAdminBarberDetailName.setText(
                getDisplayText(
                        barber.getName(),
                        "Chưa có tên Barber"
                )
        );

        txtAdminBarberDetailCode.setText(
                "Mã Barber: "
                        + getDisplayText(
                        barber.getId(),
                        "—"
                )
        );

        txtAdminBarberDetailBranch.setText(
                branchLabel
        );

        txtAdminBarberDetailPhone.setText(
                getDisplayText(
                        barber.getPhone(),
                        "Chưa cập nhật"
                )
        );

        txtAdminBarberDetailSpecialty.setText(
                getDisplayText(
                        barber.getSpecialty(),
                        "Chưa cập nhật"
                )
        );

        bindBarberExperience(barber);
        bindBarberRating(barber);
        bindBarberImage(barber);
        bindBarberStatus(barber);

        btnAdminBarberDetailEdit.setEnabled(
                !isUpdatingStatus
        );
    }

    private void bindBarberImage(
            @NonNull Barber barber
    ) {
        int imageResId = barber.getImageResId();

        if (imageResId <= 0) {
            imageResId =
                    R.drawable.ic_guest_nav_account;
        }

        try {
            imgAdminBarberDetail.setImageResource(
                    imageResId
            );

        } catch (Resources.NotFoundException exception) {
            imgAdminBarberDetail.setImageResource(
                    R.drawable.ic_guest_nav_account
            );
        }

        imgAdminBarberDetail.setContentDescription(
                "Ảnh đại diện của "
                        + getDisplayText(
                        barber.getName(),
                        "Barber"
                )
        );
    }

    private void bindBarberExperience(
            @NonNull Barber barber
    ) {
        int experienceYears =
                barber.getExperienceYears();

        if (experienceYears < 0) {
            txtAdminBarberDetailExperience.setText(
                    "Chưa cập nhật"
            );

            return;
        }

        txtAdminBarberDetailExperience.setText(
                String.format(
                        VIETNAM_LOCALE,
                        "%d năm",
                        experienceYears
                )
        );
    }

    private void bindBarberRating(
            @NonNull Barber barber
    ) {
        double rating = barber.getRating();

        if (Double.isNaN(rating)
                || Double.isInfinite(rating)
                || rating <= 0
                || rating > 5) {
            txtAdminBarberDetailRating.setText(
                    "Chưa có đánh giá"
            );

            return;
        }

        txtAdminBarberDetailRating.setText(
                String.format(
                        VIETNAM_LOCALE,
                        "%.1f / 5",
                        rating
                )
        );
    }

    private void bindBarberStatus(
            @NonNull Barber barber
    ) {
        int surfaceColor = ContextCompat.getColor(
                this,
                R.color.surface
        );

        if (barber.isActive()) {
            int statusColor = ContextCompat.getColor(
                    this,
                    R.color.status_completed
            );

            txtAdminBarberDetailStatus.setText(
                    "Đang hoạt động"
            );

            txtAdminBarberDetailStatus.setTextColor(
                    statusColor
            );

            cardAdminBarberDetailStatus.setCardBackgroundColor(
                    ColorUtils.blendARGB(
                            surfaceColor,
                            statusColor,
                            0.12f
                    )
            );

            txtAdminBarberDetailStatusDescription.setText(
                    "Barber đang được đánh dấu là hoạt động "
                            + "trong dữ liệu quản trị trên thiết bị."
            );

            btnAdminBarberDetailToggleStatus.setText(
                    "Ngừng hoạt động"
            );

            btnAdminBarberDetailToggleStatus.setEnabled(
                    !isUpdatingStatus
            );

            return;
        }

        if (barber.isInactive()) {
            int statusColor = ContextCompat.getColor(
                    this,
                    R.color.status_cancelled
            );

            txtAdminBarberDetailStatus.setText(
                    "Ngừng hoạt động"
            );

            txtAdminBarberDetailStatus.setTextColor(
                    statusColor
            );

            cardAdminBarberDetailStatus.setCardBackgroundColor(
                    ColorUtils.blendARGB(
                            surfaceColor,
                            statusColor,
                            0.12f
                    )
            );

            txtAdminBarberDetailStatusDescription.setText(
                    "Barber đang được đánh dấu ngừng hoạt động "
                            + "trong dữ liệu quản trị trên thiết bị."
            );

            btnAdminBarberDetailToggleStatus.setText(
                    "Kích hoạt lại"
            );

            btnAdminBarberDetailToggleStatus.setEnabled(
                    !isUpdatingStatus
            );

            return;
        }

        txtAdminBarberDetailStatus.setText(
                "Chưa xác định"
        );

        txtAdminBarberDetailStatus.setTextColor(
                ContextCompat.getColor(
                        this,
                        R.color.primary_dark
                )
        );

        cardAdminBarberDetailStatus.setCardBackgroundColor(
                ContextCompat.getColor(
                        this,
                        R.color.primary_light
                )
        );

        txtAdminBarberDetailStatusDescription.setText(
                "Chưa có thông tin trạng thái hợp lệ. "
                        + "Không thể thay đổi trạng thái Barber."
        );

        btnAdminBarberDetailToggleStatus.setText(
                "Chưa có trạng thái"
        );

        btnAdminBarberDetailToggleStatus.setEnabled(
                false
        );
    }

    @NonNull
    private String getDisplayText(
            @Nullable String value,
            @NonNull String fallback
    ) {
        if (value == null
                || value.trim().isEmpty()) {
            return fallback;
        }

        return value.trim();
    }

    private void showDetailState(
            @NonNull DetailState state
    ) {
        boolean isLoading =
                state == DetailState.LOADING;

        boolean isContent =
                state == DetailState.CONTENT;

        boolean isNotFound =
                state == DetailState.NOT_FOUND;

        boolean isError =
                state == DetailState.ERROR;

        scrollAdminBarberDetailContent.setVisibility(
                isContent ? View.VISIBLE : View.GONE
        );

        layoutAdminBarberDetailLoading.setVisibility(
                isLoading ? View.VISIBLE : View.GONE
        );

        layoutAdminBarberDetailNotFound.setVisibility(
                isNotFound ? View.VISIBLE : View.GONE
        );

        layoutAdminBarberDetailError.setVisibility(
                isError ? View.VISIBLE : View.GONE
        );

        layoutAdminBarberDetailActions.setVisibility(
                isContent ? View.VISIBLE : View.GONE
        );

        if (isContent) {
            scrollAdminBarberDetailContent.scrollTo(
                    0,
                    0
            );
        }
    }

    private void openEditBarber() {
        if (!ensureAdminSession()) {
            return;
        }

        if (isUpdatingStatus || currentBarber == null) {
            return;
        }

        String selectedBarberId = currentBarber.getId();

        if (selectedBarberId == null
                || selectedBarberId.trim().isEmpty()) {
            Toast.makeText(
                    this,
                    "Không tìm thấy mã Barber để chỉnh sửa.",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        Intent intent = new Intent(
                AdminBarberDetailActivity.this,
                AdminBarberFormActivity.class
        );

        intent.putExtra(
                AdminBarberFormActivity.EXTRA_BARBER_ID,
                selectedBarberId.trim()
        );

        startActivity(intent);
    }

    private void confirmToggleBarberStatus() {
        if (!ensureAdminSession()) {
            return;
        }

        if (isUpdatingStatus || currentBarber == null) {
            return;
        }

        final Barber barber = currentBarber;

        if (!barber.hasKnownStatus()) {
            Toast.makeText(
                    this,
                    "Trạng thái Barber chưa hợp lệ.",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        final boolean isDeactivating =
                barber.isActive();

        final String newStatus =
                isDeactivating
                        ? Barber.STATUS_INACTIVE
                        : Barber.STATUS_ACTIVE;

        String title =
                isDeactivating
                        ? "Ngừng hoạt động Barber?"
                        : "Kích hoạt lại Barber?";

        String barberName = getDisplayText(
                barber.getName(),
                "Barber"
        );

        String message;

        if (isDeactivating) {
            message =
                    "Bạn có muốn đánh dấu Barber \""
                            + barberName
                            + "\" là ngừng hoạt động không?\n\n"
                            + "Hệ thống hiện chưa kiểm tra các "
                            + "Booking hoặc ca làm việc liên quan. "
                            + "Thao tác này chỉ cập nhật trạng thái "
                            + "trong dữ liệu cục bộ, chưa khóa tài khoản "
                            + "hoặc đồng bộ lên Backend.";
        } else {
            message =
                    "Bạn có muốn đánh dấu Barber \""
                            + barberName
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
                        (dialog, which) -> updateBarberStatus(
                                barber.getId(),
                                newStatus
                        )
                )
                .show();
    }

    private void updateBarberStatus(
            @NonNull String targetBarberId,
            @NonNull String newStatus
    ) {
        if (!ensureAdminSession()) {
            return;
        }

        if (isUpdatingStatus
                || barberExecutor.isShutdown()) {
            return;
        }

        isUpdatingStatus = true;

        ++loadRequestVersion;

        setActionLoading(true);

        barberExecutor.execute(() -> {
            boolean isUpdated = false;
            RuntimeException error = null;

            try {
                isUpdated =
                        BarberRepository.updateManagedBarberStatus(
                                getApplicationContext(),
                                targetBarberId,
                                newStatus
                        );

            } catch (RuntimeException exception) {
                error = exception;

                Log.e(
                        TAG,
                        "Không thể cập nhật trạng thái Barber.",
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
                            "Đã lưu trạng thái Barber trên thiết bị.",
                            Toast.LENGTH_SHORT
                    ).show();

                    loadBarber();

                    return;
                }

                String errorMessage = updateError == null
                        ? "Không thể lưu trạng thái Barber."
                        : "Đã xảy ra lỗi khi cập nhật Barber.";

                Toast.makeText(
                        this,
                        errorMessage,
                        Toast.LENGTH_LONG
                ).show();

                loadBarber();
            });
        });
    }

    private void setActionLoading(
            boolean loading
    ) {
        progressAdminBarberDetailAction.setVisibility(
                loading ? View.VISIBLE : View.GONE
        );

        btnAdminBarberDetailEdit.setEnabled(
                !loading
        );

        if (loading) {
            btnAdminBarberDetailToggleStatus.setEnabled(
                    false
            );

            return;
        }

        btnAdminBarberDetailToggleStatus.setEnabled(
                currentBarber != null
                        && currentBarber.hasKnownStatus()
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
                AdminBarberDetailActivity.this,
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
        barberExecutor.shutdownNow();

        super.onDestroy();
    }
}
