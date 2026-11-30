
package com.example.barber_shop.ui.admin.service;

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
import com.example.barber_shop.data.model.SalonService;
import com.example.barber_shop.data.repository.ServiceRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.text.NumberFormat;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AdminServiceDetailActivity extends AppCompatActivity {

    public static final String EXTRA_SERVICE_ID =
            "extra_admin_service_id";

    private static final String TAG =
            "AdminServiceDetailActivity";

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private MaterialToolbar toolbarAdminServiceDetail;

    private NestedScrollView scrollAdminServiceDetailContent;

    private ImageView imgAdminServiceDetail;

    private TextView txtAdminServiceDetailName;
    private TextView txtAdminServiceDetailCode;
    private TextView txtAdminServiceDetailCategory;
    private TextView txtAdminServiceDetailPrice;
    private TextView txtAdminServiceDetailDuration;
    private TextView txtAdminServiceDetailDescription;
    private TextView txtAdminServiceDetailStatus;
    private TextView txtAdminServiceDetailStatusDescription;

    private MaterialCardView cardAdminServiceDetailStatus;

    private View layoutAdminServiceDetailLoading;
    private View layoutAdminServiceDetailNotFound;
    private View layoutAdminServiceDetailError;
    private View layoutAdminServiceDetailActions;

    private TextView txtAdminServiceDetailErrorMessage;

    private View btnAdminServiceDetailBackToList;
    private View btnAdminServiceDetailRetry;
    private View btnAdminServiceDetailEdit;
    private TextView btnAdminServiceDetailToggleStatus;

    private ProgressBar progressAdminServiceDetailAction;

    private SessionManager sessionManager;

    private final ExecutorService serviceExecutor =
            Executors.newSingleThreadExecutor();

    @Nullable
    private SalonService currentService;

    @Nullable
    private String serviceId;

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
    protected void onCreate(
            @Nullable Bundle savedInstanceState
    ) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);

        if (!hasValidAdminSession()) {
            openLogin();
            return;
        }

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_admin_service_detail
        );

        setupWindowInsets();
        initViews();
        readServiceId();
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
            loadService();
        }
    }

    private void setupWindowInsets() {
        View root = findViewById(
                R.id.adminServiceDetailRoot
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
        toolbarAdminServiceDetail = findViewById(
                R.id.toolbarAdminServiceDetail
        );

        scrollAdminServiceDetailContent = findViewById(
                R.id.scrollAdminServiceDetailContent
        );

        imgAdminServiceDetail = findViewById(
                R.id.imgAdminServiceDetail
        );

        txtAdminServiceDetailName = findViewById(
                R.id.txtAdminServiceDetailName
        );

        txtAdminServiceDetailCode = findViewById(
                R.id.txtAdminServiceDetailCode
        );

        txtAdminServiceDetailCategory = findViewById(
                R.id.txtAdminServiceDetailCategory
        );

        txtAdminServiceDetailPrice = findViewById(
                R.id.txtAdminServiceDetailPrice
        );

        txtAdminServiceDetailDuration = findViewById(
                R.id.txtAdminServiceDetailDuration
        );

        txtAdminServiceDetailDescription = findViewById(
                R.id.txtAdminServiceDetailDescription
        );

        txtAdminServiceDetailStatus = findViewById(
                R.id.txtAdminServiceDetailStatus
        );

        txtAdminServiceDetailStatusDescription = findViewById(
                R.id.txtAdminServiceDetailStatusDescription
        );

        cardAdminServiceDetailStatus = findViewById(
                R.id.cardAdminServiceDetailStatus
        );

        layoutAdminServiceDetailLoading = findViewById(
                R.id.layoutAdminServiceDetailLoading
        );

        layoutAdminServiceDetailNotFound = findViewById(
                R.id.layoutAdminServiceDetailNotFound
        );

        layoutAdminServiceDetailError = findViewById(
                R.id.layoutAdminServiceDetailError
        );

        layoutAdminServiceDetailActions = findViewById(
                R.id.layoutAdminServiceDetailActions
        );

        txtAdminServiceDetailErrorMessage = findViewById(
                R.id.txtAdminServiceDetailErrorMessage
        );

        btnAdminServiceDetailBackToList = findViewById(
                R.id.btnAdminServiceDetailBackToList
        );

        btnAdminServiceDetailRetry = findViewById(
                R.id.btnAdminServiceDetailRetry
        );

        btnAdminServiceDetailEdit = findViewById(
                R.id.btnAdminServiceDetailEdit
        );

        btnAdminServiceDetailToggleStatus = findViewById(
                R.id.btnAdminServiceDetailToggleStatus
        );

        progressAdminServiceDetailAction = findViewById(
                R.id.progressAdminServiceDetailAction
        );
    }

    private void readServiceId() {
        Intent intent = getIntent();

        if (intent == null) {
            serviceId = null;
            return;
        }

        String receivedId = intent.getStringExtra(
                EXTRA_SERVICE_ID
        );

        if (receivedId == null
                || receivedId.trim().isEmpty()) {
            serviceId = null;
            return;
        }

        serviceId = receivedId.trim();
    }

    private void setupListeners() {
        toolbarAdminServiceDetail.setNavigationOnClickListener(
                v -> getOnBackPressedDispatcher().onBackPressed()
        );

        btnAdminServiceDetailBackToList.setOnClickListener(
                v -> finish()
        );

        btnAdminServiceDetailRetry.setOnClickListener(
                v -> loadService()
        );

        btnAdminServiceDetailEdit.setOnClickListener(
                v -> openEditService()
        );

        btnAdminServiceDetailToggleStatus.setOnClickListener(
                v -> confirmToggleServiceStatus()
        );
    }

    private void loadService() {
        if (!ensureAdminSession()) {
            return;
        }

        if (isUpdatingStatus
                || serviceExecutor.isShutdown()) {
            return;
        }

        if (serviceId == null
                || serviceId.isEmpty()) {
            currentService = null;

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

        serviceExecutor.execute(() -> {
            try {
                SalonService service =
                        ServiceRepository.findManagedById(
                                getApplicationContext(),
                                serviceId
                        );

                runOnUiThread(() -> {

                    if (!canHandleLoadResult(
                            currentRequestVersion
                    )) {
                        return;
                    }

                    currentService = service;

                    if (service == null) {
                        showDetailState(
                                DetailState.NOT_FOUND
                        );

                        return;
                    }

                    bindServiceData(service);

                    showDetailState(
                            DetailState.CONTENT
                    );
                });

            } catch (RuntimeException exception) {
                Log.e(
                        TAG,
                        "Không thể tải chi tiết dịch vụ.",
                        exception
                );

                runOnUiThread(() -> {

                    if (!canHandleLoadResult(
                            currentRequestVersion
                    )) {
                        return;
                    }

                    currentService = null;

                    txtAdminServiceDetailErrorMessage.setText(
                            "Không thể đọc thông tin dịch vụ. "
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

    private void bindServiceData(
            @NonNull SalonService service
    ) {
        txtAdminServiceDetailName.setText(
                getDisplayText(
                        service.getName(),
                        "Chưa có tên dịch vụ"
                )
        );

        txtAdminServiceDetailCode.setText(
                "Mã dịch vụ: "
                        + getDisplayText(
                        service.getId(),
                        "—"
                )
        );

        txtAdminServiceDetailCategory.setText(
                getDisplayText(
                        service.getCategory(),
                        "Chưa cập nhật"
                )
        );

        txtAdminServiceDetailDescription.setText(
                getDisplayText(
                        service.getDescription(),
                        "Chưa cập nhật mô tả dịch vụ."
                )
        );

        bindServicePrice(service);
        bindServiceDuration(service);
        bindServiceImage(service);
        bindServiceStatus(service);

        btnAdminServiceDetailEdit.setEnabled(
                !isUpdatingStatus
        );
    }

    private void bindServicePrice(
            @NonNull SalonService service
    ) {
        long priceVnd = service.getPriceVnd();

        if (priceVnd < 0) {
            txtAdminServiceDetailPrice.setText(
                    "Chưa cập nhật"
            );

            return;
        }

        NumberFormat numberFormat =
                NumberFormat.getNumberInstance(
                        VIETNAM_LOCALE
                );

        txtAdminServiceDetailPrice.setText(
                numberFormat.format(priceVnd) + " đ"
        );
    }

    private void bindServiceDuration(
            @NonNull SalonService service
    ) {
        int durationMinutes =
                service.getDurationMinutes();

        if (durationMinutes <= 0) {
            txtAdminServiceDetailDuration.setText(
                    "Chưa cập nhật"
            );

            return;
        }

        txtAdminServiceDetailDuration.setText(
                String.format(
                        VIETNAM_LOCALE,
                        "%d phút",
                        durationMinutes
                )
        );
    }

    private void bindServiceImage(
            @NonNull SalonService service
    ) {
        int imageResId = service.getImageResId();

        if (imageResId <= 0) {
            imageResId =
                    R.drawable.ic_splash_scissors;
        }

        try {
            imgAdminServiceDetail.setImageResource(
                    imageResId
            );

        } catch (Resources.NotFoundException exception) {
            imgAdminServiceDetail.setImageResource(
                    R.drawable.ic_splash_scissors
            );
        }

        imgAdminServiceDetail.setContentDescription(
                "Hình ảnh dịch vụ "
                        + getDisplayText(
                        service.getName(),
                        ""
                )
        );
    }

    private void bindServiceStatus(
            @NonNull SalonService service
    ) {
        int surfaceColor = ContextCompat.getColor(
                this,
                R.color.surface
        );

        if (service.isActive()) {
            int statusColor = ContextCompat.getColor(
                    this,
                    R.color.status_completed
            );

            txtAdminServiceDetailStatus.setText(
                    "Đang hoạt động"
            );

            txtAdminServiceDetailStatus.setTextColor(
                    statusColor
            );

            cardAdminServiceDetailStatus.setCardBackgroundColor(
                    ColorUtils.blendARGB(
                            surfaceColor,
                            statusColor,
                            0.12f
                    )
            );

            txtAdminServiceDetailStatusDescription.setText(
                    "Dịch vụ đang được đánh dấu là hoạt động "
                            + "trong dữ liệu quản trị trên thiết bị."
            );

            btnAdminServiceDetailToggleStatus.setText(
                    "Ngừng hoạt động"
            );

            btnAdminServiceDetailToggleStatus.setEnabled(
                    !isUpdatingStatus
            );

            return;
        }

        if (service.isInactive()) {
            int statusColor = ContextCompat.getColor(
                    this,
                    R.color.status_cancelled
            );

            txtAdminServiceDetailStatus.setText(
                    "Ngừng hoạt động"
            );

            txtAdminServiceDetailStatus.setTextColor(
                    statusColor
            );

            cardAdminServiceDetailStatus.setCardBackgroundColor(
                    ColorUtils.blendARGB(
                            surfaceColor,
                            statusColor,
                            0.12f
                    )
            );

            txtAdminServiceDetailStatusDescription.setText(
                    "Dịch vụ đang được đánh dấu ngừng hoạt động "
                            + "trong dữ liệu quản trị trên thiết bị."
            );

            btnAdminServiceDetailToggleStatus.setText(
                    "Kích hoạt lại"
            );

            btnAdminServiceDetailToggleStatus.setEnabled(
                    !isUpdatingStatus
            );

            return;
        }

        txtAdminServiceDetailStatus.setText(
                "Chưa xác định"
        );

        txtAdminServiceDetailStatus.setTextColor(
                ContextCompat.getColor(
                        this,
                        R.color.primary_dark
                )
        );

        cardAdminServiceDetailStatus.setCardBackgroundColor(
                ContextCompat.getColor(
                        this,
                        R.color.primary_light
                )
        );

        txtAdminServiceDetailStatusDescription.setText(
                "Chưa có thông tin trạng thái hợp lệ. "
                        + "Không thể thay đổi trạng thái dịch vụ."
        );

        btnAdminServiceDetailToggleStatus.setText(
                "Chưa có trạng thái"
        );

        btnAdminServiceDetailToggleStatus.setEnabled(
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

        scrollAdminServiceDetailContent.setVisibility(
                isContent ? View.VISIBLE : View.GONE
        );

        layoutAdminServiceDetailLoading.setVisibility(
                isLoading ? View.VISIBLE : View.GONE
        );

        layoutAdminServiceDetailNotFound.setVisibility(
                isNotFound ? View.VISIBLE : View.GONE
        );

        layoutAdminServiceDetailError.setVisibility(
                isError ? View.VISIBLE : View.GONE
        );

        layoutAdminServiceDetailActions.setVisibility(
                isContent ? View.VISIBLE : View.GONE
        );

        if (isContent) {
            scrollAdminServiceDetailContent.scrollTo(
                    0,
                    0
            );
        }
    }

    private void openEditService() {
        if (!ensureAdminSession()) {
            return;
        }

        if (isUpdatingStatus || currentService == null) {
            return;
        }

        String selectedServiceId = currentService.getId();

        if (selectedServiceId == null
                || selectedServiceId.trim().isEmpty()) {
            Toast.makeText(
                    this,
                    "Không tìm thấy mã dịch vụ để chỉnh sửa.",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        Intent intent = new Intent(
                AdminServiceDetailActivity.this,
                AdminServiceFormActivity.class
        );

        intent.putExtra(
                AdminServiceFormActivity.EXTRA_SERVICE_ID,
                selectedServiceId.trim()
        );

        startActivity(intent);
    }

    private void confirmToggleServiceStatus() {
        if (!ensureAdminSession()) {
            return;
        }

        if (isUpdatingStatus || currentService == null) {
            return;
        }

        final SalonService service = currentService;

        if (!service.hasKnownStatus()) {
            Toast.makeText(
                    this,
                    "Trạng thái dịch vụ chưa hợp lệ.",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        final boolean isDeactivating =
                service.isActive();

        final String newStatus =
                isDeactivating
                        ? SalonService.STATUS_INACTIVE
                        : SalonService.STATUS_ACTIVE;

        String title =
                isDeactivating
                        ? "Ngừng hoạt động dịch vụ?"
                        : "Kích hoạt lại dịch vụ?";

        String serviceName = getDisplayText(
                service.getName(),
                "Dịch vụ"
        );

        String message;

        if (isDeactivating) {
            message =
                    "Bạn có muốn đánh dấu dịch vụ \""
                            + serviceName
                            + "\" là ngừng hoạt động không?\n\n"
                            + "Hệ thống hiện chưa kiểm tra các "
                            + "Booking hoặc phân công dịch vụ "
                            + "đang liên quan.\n\n"
                            + "Thao tác này chỉ cập nhật trạng thái "
                            + "trong dữ liệu cục bộ, chưa đồng bộ "
                            + "lên Backend.";
        } else {
            message =
                    "Bạn có muốn đánh dấu dịch vụ \""
                            + serviceName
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
                        (dialog, which) -> updateServiceStatus(
                                service.getId(),
                                newStatus
                        )
                )
                .show();
    }

    private void updateServiceStatus(
            @NonNull String targetServiceId,
            @NonNull String newStatus
    ) {
        if (!ensureAdminSession()) {
            return;
        }

        if (isUpdatingStatus
                || serviceExecutor.isShutdown()) {
            return;
        }

        isUpdatingStatus = true;

        ++loadRequestVersion;

        setActionLoading(true);

        serviceExecutor.execute(() -> {
            boolean isUpdated = false;
            RuntimeException error = null;

            try {
                isUpdated =
                        ServiceRepository.updateManagedServiceStatus(
                                getApplicationContext(),
                                targetServiceId,
                                newStatus
                        );

            } catch (RuntimeException exception) {
                error = exception;

                Log.e(
                        TAG,
                        "Không thể cập nhật trạng thái dịch vụ.",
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
                            "Đã lưu trạng thái dịch vụ trên thiết bị.",
                            Toast.LENGTH_SHORT
                    ).show();

                    loadService();

                    return;
                }

                String errorMessage = updateError == null
                        ? "Không thể lưu trạng thái dịch vụ."
                        : "Đã xảy ra lỗi khi cập nhật dịch vụ.";

                Toast.makeText(
                        this,
                        errorMessage,
                        Toast.LENGTH_LONG
                ).show();

                loadService();
            });
        });
    }

    private void setActionLoading(
            boolean loading
    ) {
        progressAdminServiceDetailAction.setVisibility(
                loading ? View.VISIBLE : View.GONE
        );

        btnAdminServiceDetailEdit.setEnabled(
                !loading
        );

        if (loading) {
            btnAdminServiceDetailToggleStatus.setEnabled(
                    false
            );

            return;
        }

        btnAdminServiceDetailToggleStatus.setEnabled(
                currentService != null
                        && currentService.hasKnownStatus()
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
                AdminServiceDetailActivity.this,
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
        serviceExecutor.shutdownNow();

        super.onDestroy();
    }
}
