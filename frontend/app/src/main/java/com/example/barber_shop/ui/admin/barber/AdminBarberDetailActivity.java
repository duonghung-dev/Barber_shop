
package com.example.barber_shop.ui.admin.barber;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.dto.response.BarberResponse;
import com.example.barber_shop.data.remote.dto.response.BarberAccountResponse;
import com.example.barber_shop.data.remote.dto.response.BranchResponse;
import com.example.barber_shop.data.remote.dto.response.ServiceResponse;
import com.example.barber_shop.data.repository.AdminBarberRemoteRepository;
import com.example.barber_shop.data.repository.AdminBranchRemoteRepository;
import com.example.barber_shop.data.repository.AdminServiceRemoteRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

public class AdminBarberDetailActivity extends AppCompatActivity {

    public static final String EXTRA_BARBER_ID =
            "extra_admin_barber_id";

    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String STATUS_INACTIVE = "INACTIVE";

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private static final TimeZone VIETNAM_TIME_ZONE =
            TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile(
                    "^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$"
            );

    private static final int MAX_IMAGE_BYTES =
            5 * 1024 * 1024;

    private static final OkHttpClient IMAGE_CLIENT =
            new OkHttpClient.Builder()
                    .connectTimeout(10, TimeUnit.SECONDS)
                    .readTimeout(15, TimeUnit.SECONDS)
                    .callTimeout(20, TimeUnit.SECONDS)
                    .build();

    private SessionManager sessionManager;

    private SessionManager.SessionSnapshot screenSession;

    @Nullable
    private BarberResponse currentBarber;

    @Nullable
    private String barberId;

    @Nullable
    private Call imageCall;

    @Nullable
    private AlertDialog accountDialog;

    private boolean isRedirectingToLogin;
    private boolean isUpdatingStatus;
    private boolean isCreatingAccount;

    private int loadRequestVersion;
    private int branchRequestVersion;
    private int serviceRequestVersion;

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

        screenSession =
                sessionManager.getSessionSnapshot();

        if (!hasValidAdminSession()) {
            openLogin();
            return;
        }

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_admin_barber_detail
        );

        setupWindowInsets();

        barberId = safeText(
                getIntent().getStringExtra(EXTRA_BARBER_ID)
        );

        setupListeners();

        setupBackPressed();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (isFinishing()
                || isDestroyed()
                || isRedirectingToLogin) {
            return;
        }

        if (!ensureAdminSession()) {
            return;
        }

        if (!isBusy() && accountDialog == null) {
            loadBarber();
        }
    }

    private void setupWindowInsets() {

        View root = view(R.id.adminBarberDetailRoot);

        int left = root.getPaddingLeft();
        int top = root.getPaddingTop();
        int right = root.getPaddingRight();
        int bottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (v, windowInsets) -> {

                    Insets insets = windowInsets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
                    );

                    v.setPadding(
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

    private void setupListeners() {

        MaterialToolbar toolbar = findViewById(
                R.id.toolbarAdminBarberDetail
        );

        toolbar.setNavigationOnClickListener(
                v -> requestExit()
        );

        view(R.id.btnAdminBarberDetailBackToList)
                .setOnClickListener(
                        v -> requestExit()
                );

        view(R.id.btnAdminBarberDetailRetry)
                .setOnClickListener(
                        v -> loadBarber()
                );

        view(R.id.btnAdminBarberDetailEdit)
                .setOnClickListener(
                        v -> openEditBarber()
                );

        view(R.id.btnAdminBarberDetailToggleStatus)
                .setOnClickListener(
                        v -> confirmToggleBarberStatus()
                );

        view(R.id.btnAdminBarberDetailCreateAccount)
                .setOnClickListener(
                        v -> showCreateAccountDialog()
                );

        view(R.id.btnAdminBarberDetailServicesRetry)
                .setOnClickListener(v -> {

                    if (currentBarber != null
                            && ensureAdminSession()) {

                        loadAssignedServices(
                                currentBarber
                        );
                    }
                });
    }

    private void setupBackPressed() {

        getOnBackPressedDispatcher().addCallback(
                this,
                new OnBackPressedCallback(true) {

                    @Override
                    public void handleOnBackPressed() {
                        requestExit();
                    }
                }
        );
    }

    private void requestExit() {

        if (isBusy()) {

            android.widget.Toast.makeText(
                    this,
                    "Hệ thống đang xử lý yêu cầu.",
                    android.widget.Toast.LENGTH_SHORT
            ).show();

            return;
        }

        finish();
    }

    private void loadBarber() {

        if (!ensureAdminSession() || isBusy()) {
            return;
        }

        if (isBlank(barberId)) {

            currentBarber = null;

            showDetailState(
                    DetailState.NOT_FOUND
            );

            return;
        }

        int version = ++loadRequestVersion;

        ++branchRequestVersion;
        ++serviceRequestVersion;

        currentBarber = null;

        cancelImageRequest();

        showDetailState(
                DetailState.LOADING
        );

        updateActionState();

        AdminBarberRemoteRepository.getBarberById(
                this,
                barberId,
                new AdminBarberRemoteRepository
                        .ResultCallback<BarberResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull BarberResponse barber
                    ) {
                        if (!canHandleResult(version)) {
                            return;
                        }

                        bindBarber(barber);
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canHandleResult(version)) {
                            return;
                        }

                        currentBarber = null;

                        if (isNotFoundError(message)) {

                            showDetailState(
                                    DetailState.NOT_FOUND
                            );

                        } else {

                            showLoadError(message);
                        }

                        updateActionState();
                    }
                }
        );
    }

    private void bindBarber(
            @NonNull BarberResponse barber
    ) {
        currentBarber = barber;

        text(R.id.txtAdminBarberDetailName).setText(
                displayText(
                        barber.getName(),
                        "Chưa có tên Barber"
                )
        );

        text(R.id.txtAdminBarberDetailCode).setText(
                "Mã Barber: "
                        + displayText(
                        barber.getId(),
                        "—"
                )
        );

        text(R.id.txtAdminBarberDetailExperience).setText(
                barber.getExperienceYears() + " năm"
        );

        text(R.id.txtAdminBarberDetailBio).setText(
                displayText(
                        barber.getBio(),
                        "Chưa cập nhật tiểu sử"
                )
        );

        text(R.id.txtAdminBarberDetailCreatedAt).setText(
                formatDateTime(
                        barber.getCreatedAt()
                )
        );

        text(R.id.txtAdminBarberDetailUpdatedAt).setText(
                formatDateTime(
                        barber.getUpdatedAt()
                )
        );

        visible(
                R.id.txtAdminBarberDetailPhone,
                false
        );

        visible(
                R.id.txtAdminBarberDetailSpecialty,
                false
        );

        visible(
                R.id.txtAdminBarberDetailRating,
                false
        );

        bindBarberStatus(
                barber.getStatus()
        );

        bindAccountStatus(
                barber.getUserId()
        );

        bindBarberImage(
                barber.getImageUrl()
        );

        showDetailState(
                DetailState.CONTENT
        );

        updateActionState();

        loadBranch(
                barber.getBranchId()
        );

        loadAssignedServices(
                barber
        );
    }

    private void loadBranch(
            @Nullable String branchId
    ) {
        int version = ++branchRequestVersion;

        int barberVersion = loadRequestVersion;

        TextView branchText = text(
                R.id.txtAdminBarberDetailBranch
        );

        branchText.setOnClickListener(null);
        branchText.setClickable(false);

        if (isBlank(branchId)) {

            branchText.setText(
                    "Chưa xác định chi nhánh"
            );

            return;
        }

        branchText.setText(
                "Đang tải thông tin chi nhánh..."
        );

        AdminBranchRemoteRepository.getBranchById(
                this,
                branchId,
                new AdminBranchRemoteRepository
                        .ResultCallback<BranchResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull BranchResponse branch
                    ) {
                        if (!canHandleResult(barberVersion)
                                || version != branchRequestVersion) {
                            return;
                        }

                        String branchName = displayText(
                                branch.getName(),
                                "Chi nhánh chưa có tên"
                        );

                        if (!branch.isActive()) {

                            branchName +=
                                    " (Ngừng hoạt động)";
                        }

                        branchText.setText(branchName);
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canHandleResult(barberVersion)
                                || version != branchRequestVersion) {
                            return;
                        }

                        branchText.setText(
                                "Không thể tải tên chi nhánh."
                                        + "\nNhấn để thử lại."
                        );

                        branchText.setOnClickListener(
                                v -> {

                                    if (ensureAdminSession()) {
                                        loadBranch(branchId);
                                    }
                                }
                        );
                    }
                }
        );
    }

    private void loadAssignedServices(
            @NonNull BarberResponse barber
    ) {
        int version = ++serviceRequestVersion;

        int barberVersion = loadRequestVersion;

        List<String> serviceIds =
                barber.getServiceIds();

        LinearLayout serviceContainer = findViewById(
                R.id.layoutAdminBarberDetailServices
        );

        serviceContainer.removeAllViews();

        text(R.id.txtAdminBarberDetailServiceCount)
                .setText(
                        serviceIds.size() + " dịch vụ"
                );

        showServiceState(
                false,
                serviceIds.isEmpty(),
                false,
                false
        );

        if (serviceIds.isEmpty()) {
            return;
        }

        showServiceState(
                true,
                false,
                false,
                false
        );

        AdminServiceRemoteRepository.getAllServices(
                this,
                new AdminServiceRemoteRepository
                        .ResultCallback<List<ServiceResponse>>() {

                    @Override
                    public void onSuccess(
                            @NonNull List<ServiceResponse> services
                    ) {
                        if (!canHandleResult(barberVersion)
                                || version != serviceRequestVersion) {
                            return;
                        }

                        bindAssignedServices(
                                serviceIds,
                                services
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canHandleResult(barberVersion)
                                || version != serviceRequestVersion) {
                            return;
                        }

                        text(
                                R.id.txtAdminBarberDetailServicesError
                        ).setText(
                                displayText(
                                        message,
                                        "Không thể tải thông tin dịch vụ."
                                )
                        );

                        showServiceState(
                                false,
                                false,
                                false,
                                true
                        );
                    }
                }
        );
    }

    private void bindAssignedServices(
            @NonNull List<String> serviceIds,
            @NonNull List<ServiceResponse> services
    ) {
        Map<String, ServiceResponse> serviceMap =
                new HashMap<>();

        for (ServiceResponse service : services) {

            if (service != null
                    && !isBlank(service.getId())) {

                serviceMap.put(
                        normalizeId(service.getId()),
                        service
                );
            }
        }

        LinearLayout container = findViewById(
                R.id.layoutAdminBarberDetailServices
        );

        container.removeAllViews();

        boolean hasMissingService = false;

        for (int i = 0; i < serviceIds.size(); i++) {

            String serviceId = serviceIds.get(i);

            ServiceResponse service = serviceMap.get(
                    normalizeId(serviceId)
            );

            String label;

            boolean inactive = false;

            if (service == null) {

                hasMissingService = true;

                label =
                        "Chưa tải được tên dịch vụ"
                                + "\nID: " + serviceId;

            } else {

                label = displayText(
                        service.getName(),
                        "Dịch vụ chưa có tên"
                );

                inactive = !service.isActive();

                if (inactive) {

                    label += " (Ngừng hoạt động)";
                }
            }

            TextView serviceText = new TextView(this);

            serviceText.setText(
                    (i + 1) + ". " + label
            );

            serviceText.setTextSize(14);

            serviceText.setTextColor(
                    color(
                            inactive || service == null
                                    ? R.color.text_secondary
                                    : R.color.text_primary
                    )
            );

            serviceText.setPadding(
                    0,
                    dp(10),
                    0,
                    dp(10)
            );

            serviceText.setLineSpacing(
                    dp(3),
                    1f
            );

            container.addView(
                    serviceText,
                    new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                    )
            );

            if (i < serviceIds.size() - 1) {

                View divider = new View(this);

                divider.setBackgroundColor(
                        color(R.color.border_default)
                );

                container.addView(
                        divider,
                        new LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.MATCH_PARENT,
                                dp(1)
                        )
                );
            }
        }

        if (hasMissingService) {

            text(
                    R.id.txtAdminBarberDetailServicesError
            ).setText(
                    "Một số dịch vụ chưa tải được tên. "
                            + "Vui lòng thử lại."
            );
        }

        showServiceState(
                false,
                serviceIds.isEmpty(),
                !serviceIds.isEmpty(),
                hasMissingService
        );
    }

    private void showServiceState(
            boolean loading,
            boolean empty,
            boolean content,
            boolean error
    ) {
        visible(
                R.id.layoutAdminBarberDetailServicesLoading,
                loading
        );

        visible(
                R.id.txtAdminBarberDetailServicesEmpty,
                empty
        );

        visible(
                R.id.layoutAdminBarberDetailServices,
                content
        );

        visible(
                R.id.layoutAdminBarberDetailServicesError,
                error
        );

        view(R.id.btnAdminBarberDetailServicesRetry)
                .setEnabled(!loading);
    }

    private void bindBarberStatus(
            @Nullable String status
    ) {
        String label;

        String description;

        String actionLabel;

        int statusColor;

        if (STATUS_ACTIVE.equals(status)) {

            label = "Đang hoạt động";

            description =
                    "Barber đang hoạt động và có thể "
                            + "tiếp nhận lịch hẹn khi đáp ứng "
                            + "các điều kiện của hệ thống.";

            actionLabel = "Ngừng hoạt động";

            statusColor = color(
                    R.color.status_completed
            );

        } else if (STATUS_INACTIVE.equals(status)) {

            label = "Ngừng hoạt động";

            description =
                    "Barber hiện không được tiếp nhận "
                            + "lịch hẹn mới.";

            actionLabel = "Kích hoạt";

            statusColor = color(
                    R.color.status_cancelled
            );

        } else {

            label = "Chưa xác định";

            description =
                    "Không thể xác định trạng thái Barber.";

            actionLabel = "Thay đổi trạng thái";

            statusColor = color(
                    R.color.text_secondary
            );
        }

        TextView statusText = text(
                R.id.txtAdminBarberDetailStatus
        );

        statusText.setText(label);

        statusText.setTextColor(statusColor);

        MaterialCardView statusCard = findViewById(
                R.id.cardAdminBarberDetailStatus
        );

        statusCard.setCardBackgroundColor(
                ColorUtils.blendARGB(
                        color(R.color.surface),
                        statusColor,
                        0.12f
                )
        );

        text(
                R.id.txtAdminBarberDetailStatusDescription
        ).setText(description);

        text(
                R.id.btnAdminBarberDetailToggleStatus
        ).setText(actionLabel);
    }

    private void bindAccountStatus(
            @Nullable String userId
    ) {
        boolean hasAccount =
                !isBlank(userId);

        int statusColor = color(
                hasAccount
                        ? R.color.status_completed
                        : R.color.status_pending
        );

        TextView statusText = text(
                R.id.txtAdminBarberDetailAccountStatus
        );

        statusText.setText(
                hasAccount
                        ? "Đã liên kết tài khoản"
                        : "Chưa có tài khoản"
        );

        statusText.setTextColor(
                statusColor
        );

        ImageView statusImage = findViewById(
                R.id.imgAdminBarberDetailAccountStatus
        );

        statusImage.setColorFilter(
                statusColor
        );

        MaterialCardView statusCard = findViewById(
                R.id.cardAdminBarberDetailAccountStatus
        );

        statusCard.setCardBackgroundColor(
                ColorUtils.blendARGB(
                        color(R.color.surface),
                        statusColor,
                        0.08f
                )
        );

        text(
                R.id.txtAdminBarberDetailAccountDescription
        ).setText(
                hasAccount
                        ? "Hồ sơ Barber đã được liên kết "
                          + "với một tài khoản đăng nhập. "
                          + "Thông tin này không xác nhận "
                          + "Barber đã thiết lập mật khẩu."
                        : "Tạo tài khoản để Barber có thể "
                          + "thiết lập mật khẩu và đăng nhập "
                          + "vào ứng dụng."
        );

        text(
                R.id.txtAdminBarberDetailUserId
        ).setText(
                hasAccount ? userId : "—"
        );

        visible(
                R.id.layoutAdminBarberDetailLinkedAccount,
                hasAccount
        );

        visible(
                R.id.btnAdminBarberDetailCreateAccount,
                !hasAccount
        );

        visible(
                R.id.cardAdminBarberDetailAccountNote,
                !hasAccount
        );
    }

    private void openEditBarber() {

        if (!ensureAdminSession()
                || isBusy()
                || currentBarber == null) {

            return;
        }

        Intent intent = new Intent(
                this,
                AdminBarberFormActivity.class
        );

        intent.putExtra(
                AdminBarberFormActivity.EXTRA_BARBER_ID,
                currentBarber.getId()
        );

        startActivity(intent);
    }

    private void confirmToggleBarberStatus() {

        if (!ensureAdminSession()
                || isBusy()
                || currentBarber == null) {

            return;
        }

        BarberResponse barber =
                currentBarber;

        String currentStatus =
                barber.getStatus();

        if (!hasKnownStatus(currentStatus)) {
            return;
        }

        boolean deactivating =
                STATUS_ACTIVE.equals(currentStatus);

        String targetStatus =
                deactivating
                        ? STATUS_INACTIVE
                        : STATUS_ACTIVE;

        String title =
                deactivating
                        ? "Ngừng hoạt động Barber?"
                        : "Kích hoạt Barber?";

        String message =
                deactivating
                        ? "Bạn có muốn ngừng hoạt động Barber \""
                          + barber.getName()
                          + "\" không?\n\n"
                          + "Backend sẽ kiểm tra các lịch hẹn "
                          + "chưa hoàn thành trước khi cập nhật."
                        : "Bạn có muốn kích hoạt Barber \""
                          + barber.getName()
                          + "\" không?\n\n"
                          + "Chi nhánh làm việc của Barber "
                          + "phải đang hoạt động.";

        new MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setMessage(message)
                .setNegativeButton(
                        "Hủy",
                        (dialog, which) -> dialog.dismiss()
                )
                .setPositiveButton(
                        deactivating
                                ? "Ngừng hoạt động"
                                : "Kích hoạt",
                        (dialog, which) -> updateBarberStatus(
                                barber.getId(),
                                targetStatus
                        )
                )
                .show();
    }

    private void updateBarberStatus(
            @NonNull String targetBarberId,
            @NonNull String newStatus
    ) {
        if (!ensureAdminSession()
                || isBusy()
                || currentBarber == null
                || !targetBarberId.equalsIgnoreCase(
                currentBarber.getId()
        )
                || !hasKnownStatus(newStatus)) {

            return;
        }

        if (newStatus.equals(
                currentBarber.getStatus()
        )) {
            return;
        }

        int version = loadRequestVersion;

        isUpdatingStatus = true;

        updateActionState();

        AdminBarberRemoteRepository.updateBarberStatus(
                this,
                targetBarberId,
                newStatus,
                new AdminBarberRemoteRepository
                        .ResultCallback<BarberResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull BarberResponse barber
                    ) {
                        if (!canHandleResult(version)) {
                            return;
                        }

                        isUpdatingStatus = false;

                        ++loadRequestVersion;

                        bindBarber(barber);

                        android.widget.Toast.makeText(
                                AdminBarberDetailActivity.this,
                                barber.isActive()
                                        ? "Đã kích hoạt Barber."
                                        : "Đã ngừng hoạt động Barber.",
                                android.widget.Toast.LENGTH_SHORT
                        ).show();
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canHandleResult(version)) {
                            return;
                        }

                        isUpdatingStatus = false;

                        currentBarber = null;

                        updateActionState();

                        showLoadError(
                                "Chưa xác nhận được trạng thái mới."
                        );

                        AlertDialog dialog =
                                new MaterialAlertDialogBuilder(
                                        AdminBarberDetailActivity.this
                                )
                                        .setTitle(
                                                "Không thể xác nhận cập nhật"
                                        )
                                        .setMessage(
                                                message
                                                        + "\n\n"
                                                        + "Vui lòng tải lại "
                                                        + "thông tin Barber."
                                        )
                                        .setPositiveButton(
                                                "Tải lại",
                                                (d, which) -> d.dismiss()
                                        )
                                        .create();

                        dialog.setOnDismissListener(
                                d -> {

                                    if (!isFinishing()
                                            && !isDestroyed()
                                            && ensureAdminSession()) {

                                        loadBarber();
                                    }
                                }
                        );

                        dialog.show();
                    }
                }
        );
    }

    private void showCreateAccountDialog() {

        if (!ensureAdminSession()
                || isBusy()
                || currentBarber == null
                || !isBlank(currentBarber.getUserId())
                || accountDialog != null) {

            return;
        }

        BarberResponse selectedBarber =
                currentBarber;

        View dialogView = getLayoutInflater().inflate(
                R.layout.dialog_admin_barber_account,
                null,
                false
        );

        TextView barberName = dialogView.findViewById(
                R.id.txtAdminBarberAccountName
        );

        TextInputLayout emailLayout =
                dialogView.findViewById(
                        R.id.tilAdminBarberAccountEmail
                );

        TextInputEditText emailInput =
                dialogView.findViewById(
                        R.id.edtAdminBarberAccountEmail
                );

        View loadingLayout =
                dialogView.findViewById(
                        R.id.layoutAdminBarberAccountLoading
                );

        View errorLayout =
                dialogView.findViewById(
                        R.id.layoutAdminBarberAccountError
                );

        TextView errorText =
                dialogView.findViewById(
                        R.id.txtAdminBarberAccountError
                );

        MaterialButton cancelButton =
                dialogView.findViewById(
                        R.id.btnAdminBarberAccountCancel
                );

        MaterialButton createButton =
                dialogView.findViewById(
                        R.id.btnAdminBarberAccountCreate
                );

        barberName.setText(
                selectedBarber.getName()
        );

        AlertDialog dialog =
                new MaterialAlertDialogBuilder(this)
                        .setView(dialogView)
                        .create();

        accountDialog = dialog;

        final boolean[] reloadOnDismiss = {false};

        dialog.setOnDismissListener(d -> {

            if (accountDialog == dialog) {

                accountDialog = null;
            }

            if (reloadOnDismiss[0]
                    && !isFinishing()
                    && !isDestroyed()
                    && !isRedirectingToLogin
                    && ensureAdminSession()) {

                loadBarber();
            }
        });

        cancelButton.setOnClickListener(v -> {

            if (!isCreatingAccount) {
                dialog.dismiss();
            }
        });

        createButton.setOnClickListener(v -> {

            if (isCreatingAccount
                    || !ensureAdminSession()
                    || currentBarber == null
                    || !isBlank(currentBarber.getUserId())
                    || !selectedBarber.getId()
                    .equalsIgnoreCase(currentBarber.getId())) {

                return;
            }

            emailLayout.setError(null);

            errorLayout.setVisibility(View.GONE);

            String email = safeText(
                    emailInput.getText() == null
                            ? null
                            : emailInput.getText().toString()
            ).toLowerCase(Locale.ROOT);

            if (email.isEmpty()) {

                emailLayout.setError(
                        "Vui lòng nhập email đăng nhập."
                );

                emailInput.requestFocus();

                return;
            }

            if (!isValidEmail(email)) {

                emailLayout.setError(
                        "Địa chỉ email không hợp lệ."
                );

                emailInput.requestFocus();

                return;
            }

            int version = loadRequestVersion;

            isCreatingAccount = true;

            updateActionState();

            setAccountDialogLoading(
                    dialog,
                    emailLayout,
                    cancelButton,
                    createButton,
                    loadingLayout,
                    true
            );

            AdminBarberRemoteRepository.createBarberAccount(
                    this,
                    selectedBarber.getId(),
                    email,
                    new AdminBarberRemoteRepository
                            .ResultCallback<BarberAccountResponse>() {

                        @Override
                        public void onSuccess(
                                @NonNull BarberAccountResponse account
                        ) {
                            if (!canHandleResult(version)
                                    || accountDialog != dialog) {

                                return;
                            }

                            isCreatingAccount = false;

                            currentBarber = null;

                            bindAccountStatus(
                                    account.getUserId()
                            );

                            updateActionState();

                            reloadOnDismiss[0] = true;

                            dialog.dismiss();

                            showAccountResult(account);
                        }

                        @Override
                        public void onError(
                                @NonNull String message
                        ) {
                            if (!canHandleResult(version)
                                    || accountDialog != dialog) {

                                return;
                            }

                            isCreatingAccount = false;

                            currentBarber = null;

                            updateActionState();

                            setAccountDialogLoading(
                                    dialog,
                                    emailLayout,
                                    cancelButton,
                                    createButton,
                                    loadingLayout,
                                    false
                            );

                            emailLayout.setEnabled(false);

                            createButton.setEnabled(false);

                            cancelButton.setText(
                                    "Kiểm tra lại"
                            );

                            errorText.setText(
                                    message
                                            + "\n\n"
                                            + "Vui lòng kiểm tra lại "
                                            + "tình trạng tài khoản "
                                            + "trước khi gửi yêu cầu mới."
                            );

                            errorLayout.setVisibility(
                                    View.VISIBLE
                            );

                            reloadOnDismiss[0] = true;
                        }
                    }
            );
        });

        dialog.show();

        if (dialog.getWindow() != null) {

            dialog.getWindow().setSoftInputMode(
                    WindowManager.LayoutParams
                            .SOFT_INPUT_ADJUST_RESIZE
            );
        }
    }

    private void setAccountDialogLoading(
            @NonNull AlertDialog dialog,
            @NonNull TextInputLayout emailLayout,
            @NonNull MaterialButton cancelButton,
            @NonNull MaterialButton createButton,
            @NonNull View loadingLayout,
            boolean loading
    ) {
        emailLayout.setEnabled(!loading);

        cancelButton.setEnabled(!loading);

        createButton.setEnabled(!loading);

        createButton.setText(
                loading
                        ? "Đang tạo..."
                        : "Tạo tài khoản"
        );

        loadingLayout.setVisibility(
                loading
                        ? View.VISIBLE
                        : View.GONE
        );

        dialog.setCancelable(!loading);

        dialog.setCanceledOnTouchOutside(
                !loading
        );
    }

    private void showAccountResult(
            @NonNull BarberAccountResponse account
    ) {
        if (isFinishing()
                || isDestroyed()
                || isRedirectingToLogin) {

            return;
        }

        boolean invitationSent =
                account.isInvitationSent();

        String title;

        String message;

        if (invitationSent) {

            title = "Tạo tài khoản thành công";

            message =
                    "Tài khoản Barber đã được tạo "
                            + "và email mời đã được gửi.";

        } else {

            title = "Đã tạo tài khoản";

            message =
                    "Tài khoản Barber đã được tạo thành công "
                            + "nhưng hệ thống chưa gửi được email mời."
                            + "\n\n"
                            + "Không cần tạo lại tài khoản. "
                            + "Admin có thể thông báo trực tiếp "
                            + "cho Barber.";
        }

        message +=
                "\n\nHọ tên: " + account.getFullName()
                        + "\nEmail: " + account.getEmail()
                        + "\nPhân quyền: " + account.getRole();

        if (account.isPasswordSetupRequired()) {

            message +=
                    "\n\nBarber cần sử dụng chức năng "
                            + "Quên mật khẩu và xác minh OTP "
                            + "để thiết lập mật khẩu đăng nhập.";
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton(
                        "Hoàn tất",
                        (dialog, which) -> dialog.dismiss()
                )
                .show();
    }

    private void updateActionState() {

        boolean busy = isBusy();

        boolean hasBarber =
                currentBarber != null;

        visible(
                R.id.progressAdminBarberDetailAction,
                isUpdatingStatus
        );

        visible(
                R.id.progressAdminBarberDetailAccount,
                isCreatingAccount
        );

        view(R.id.btnAdminBarberDetailEdit).setEnabled(
                !busy && hasBarber
        );

        view(R.id.btnAdminBarberDetailToggleStatus)
                .setEnabled(
                        !busy
                                && hasBarber
                                && hasKnownStatus(
                                currentBarber.getStatus()
                        )
                );

        view(R.id.btnAdminBarberDetailCreateAccount)
                .setEnabled(
                        !busy
                                && hasBarber
                                && isBlank(
                                currentBarber.getUserId()
                        )
                );
    }

    private boolean isBusy() {

        return isUpdatingStatus
                || isCreatingAccount;
    }

    private boolean hasKnownStatus(
            @Nullable String status
    ) {
        return STATUS_ACTIVE.equals(status)
                || STATUS_INACTIVE.equals(status);
    }

    private boolean isValidEmail(
            @NonNull String email
    ) {
        return email.length() <= 255
                && email.indexOf('\u0000') < 0
                && EMAIL_PATTERN.matcher(email).matches();
    }

    private void showDetailState(
            @NonNull DetailState state
    ) {
        visible(
                R.id.scrollAdminBarberDetailContent,
                state == DetailState.CONTENT
        );

        visible(
                R.id.layoutAdminBarberDetailActions,
                state == DetailState.CONTENT
        );

        visible(
                R.id.layoutAdminBarberDetailLoading,
                state == DetailState.LOADING
        );

        visible(
                R.id.layoutAdminBarberDetailNotFound,
                state == DetailState.NOT_FOUND
        );

        visible(
                R.id.layoutAdminBarberDetailError,
                state == DetailState.ERROR
        );

        view(R.id.btnAdminBarberDetailRetry)
                .setEnabled(
                        state != DetailState.LOADING
                );
    }

    private void showLoadError(
            @Nullable String message
    ) {
        text(
                R.id.txtAdminBarberDetailErrorMessage
        ).setText(
                displayText(
                        message,
                        "Không thể tải thông tin Barber. "
                                + "Vui lòng thử lại."
                )
        );

        showDetailState(
                DetailState.ERROR
        );
    }

    private boolean isNotFoundError(
            @Nullable String message
    ) {
        String value = safeText(message);

        return "Không tìm thấy Barber."
                .equalsIgnoreCase(value)
                || "Barber not found"
                .equalsIgnoreCase(value);
    }

    private void bindBarberImage(
            @Nullable String imageUrl
    ) {
        cancelImageRequest();

        showDefaultImage();

        if (isBlank(imageUrl)) {
            return;
        }

        HttpUrl url = HttpUrl.parse(
                imageUrl.trim()
        );

        if (url == null) {
            return;
        }

        int version = loadRequestVersion;

        try {

            Request request =
                    new Request.Builder()
                            .url(url)
                            .get()
                            .build();

            imageCall = IMAGE_CLIENT.newCall(
                    request
            );

            imageCall.enqueue(
                    new Callback() {

                        @Override
                        public void onFailure(
                                @NonNull Call call,
                                @NonNull IOException exception
                        ) {
                            runOnUiThread(() -> {

                                if (!canHandleImage(
                                        call,
                                        version
                                )) {
                                    return;
                                }

                                imageCall = null;

                                showDefaultImage();
                            });
                        }

                        @Override
                        public void onResponse(
                                @NonNull Call call,
                                @NonNull Response response
                        ) {
                            Bitmap bitmap = null;

                            try (Response result = response) {

                                if (result.isSuccessful()
                                        && !call.isCanceled()) {

                                    bitmap = decodeImage(
                                            result.body()
                                    );
                                }

                            } catch (
                                    IOException
                                    | RuntimeException exception
                            ) {
                                bitmap = null;
                            }

                            Bitmap loadedBitmap =
                                    bitmap;

                            runOnUiThread(() -> {

                                if (!canHandleImage(
                                        call,
                                        version
                                )) {
                                    return;
                                }

                                imageCall = null;

                                if (loadedBitmap == null) {

                                    showDefaultImage();

                                } else {

                                    showLoadedImage(
                                            loadedBitmap
                                    );
                                }
                            });
                        }
                    }
            );

        } catch (RuntimeException exception) {

            cancelImageRequest();

            showDefaultImage();
        }
    }

    private boolean canHandleImage(
            @NonNull Call call,
            int version
    ) {
        return imageCall == call
                && !call.isCanceled()
                && canHandleResult(version);
    }

    private void showDefaultImage() {

        ImageView image = findViewById(
                R.id.imgAdminBarberDetail
        );

        int padding = dp(28);

        image.setPadding(
                padding,
                padding,
                padding,
                padding
        );

        image.setScaleType(
                ImageView.ScaleType.FIT_CENTER
        );

        image.setImageTintList(null);

        image.setImageResource(
                R.drawable.ic_guest_nav_account
        );

        image.setColorFilter(
                color(R.color.primary)
        );
    }

    private void showLoadedImage(
            @NonNull Bitmap bitmap
    ) {
        ImageView image = findViewById(
                R.id.imgAdminBarberDetail
        );

        image.clearColorFilter();

        image.setImageTintList(null);

        image.setPadding(
                0, 0, 0, 0
        );

        image.setScaleType(
                ImageView.ScaleType.CENTER_CROP
        );

        image.setImageBitmap(bitmap);
    }

    @Nullable
    private static Bitmap decodeImage(
            @Nullable ResponseBody body
    ) throws IOException {

        if (body == null
                || body.contentLength() > MAX_IMAGE_BYTES) {

            return null;
        }

        byte[] imageBytes;

        try (
                InputStream input = body.byteStream();

                ByteArrayOutputStream output =
                        new ByteArrayOutputStream()
        ) {
            byte[] buffer = new byte[8192];

            int totalBytes = 0;

            int bytesRead;

            while ((bytesRead = input.read(buffer)) != -1) {

                totalBytes += bytesRead;

                if (totalBytes > MAX_IMAGE_BYTES) {
                    return null;
                }

                output.write(
                        buffer,
                        0,
                        bytesRead
                );
            }

            imageBytes = output.toByteArray();
        }

        BitmapFactory.Options bounds =
                new BitmapFactory.Options();

        bounds.inJustDecodeBounds = true;

        BitmapFactory.decodeByteArray(
                imageBytes,
                0,
                imageBytes.length,
                bounds
        );

        if (bounds.outWidth <= 0
                || bounds.outHeight <= 0
                || bounds.outWidth > 8192
                || bounds.outHeight > 8192) {

            return null;
        }

        int sampleSize = 1;

        while (
                Math.max(
                        bounds.outWidth,
                        bounds.outHeight
                ) / sampleSize > 512
        ) {
            sampleSize *= 2;
        }

        BitmapFactory.Options options =
                new BitmapFactory.Options();

        options.inSampleSize = sampleSize;

        options.inPreferredConfig =
                Bitmap.Config.ARGB_8888;

        return BitmapFactory.decodeByteArray(
                imageBytes,
                0,
                imageBytes.length,
                options
        );
    }

    private void cancelImageRequest() {

        Call currentCall = imageCall;

        imageCall = null;

        if (currentCall != null) {
            currentCall.cancel();
        }
    }

    @NonNull
    private String formatDateTime(
            @Nullable String value
    ) {
        if (isBlank(value)) {
            return "—";
        }

        String normalized =
                value.trim();

        String[] patterns = {
                "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
                "yyyy-MM-dd'T'HH:mm:ssXXX"
        };

        for (String pattern : patterns) {

            SimpleDateFormat inputFormat =
                    new SimpleDateFormat(
                            pattern,
                            Locale.US
                    );

            inputFormat.setLenient(false);

            ParsePosition position =
                    new ParsePosition(0);

            Date date = inputFormat.parse(
                    normalized,
                    position
            );

            if (date == null
                    || position.getIndex()
                    != normalized.length()) {

                continue;
            }

            SimpleDateFormat outputFormat =
                    new SimpleDateFormat(
                            "HH:mm - dd/MM/yyyy",
                            VIETNAM_LOCALE
                    );

            outputFormat.setTimeZone(
                    VIETNAM_TIME_ZONE
            );

            return outputFormat.format(date);
        }

        return "—";
    }

    private boolean canHandleResult(
            int version
    ) {
        return !isFinishing()
                && !isDestroyed()
                && !isRedirectingToLogin
                && version == loadRequestVersion
                && ensureAdminSession();
    }

    private boolean hasValidAdminSession() {

        return sessionManager != null
                && screenSession != null
                && screenSession.isAuthenticated()
                && SessionManager.ROLE_ADMIN.equals(
                screenSession.getUserRole()
        )
                && sessionManager.isAdmin()
                && sessionManager.hasAuthenticatedSession()
                && sessionManager.isCurrentSession(
                screenSession
        )
                && !isBlank(
                sessionManager.getUserId()
        );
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

        ++loadRequestVersion;
        ++branchRequestVersion;
        ++serviceRequestVersion;

        cancelImageRequest();

        closeAccountDialog();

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

    private void closeAccountDialog() {

        AlertDialog dialog = accountDialog;

        accountDialog = null;

        if (dialog != null) {

            dialog.setOnDismissListener(null);

            dialog.dismiss();
        }
    }

    private View view(int id) {
        return findViewById(id);
    }

    private TextView text(int id) {
        return findViewById(id);
    }

    private void visible(
            int id,
            boolean visible
    ) {
        view(id).setVisibility(
                visible
                        ? View.VISIBLE
                        : View.GONE
        );
    }

    private int color(int resourceId) {

        return ContextCompat.getColor(
                this,
                resourceId
        );
    }

    private int dp(float value) {

        return Math.round(
                value * getResources()
                        .getDisplayMetrics().density
        );
    }

    @NonNull
    private String normalizeId(
            @Nullable String value
    ) {
        return safeText(value)
                .toLowerCase(Locale.ROOT);
    }

    @NonNull
    private String safeText(
            @Nullable String value
    ) {
        return value == null
                ? ""
                : value.trim();
    }

    @NonNull
    private String displayText(
            @Nullable String value,
            @NonNull String fallback
    ) {
        return isBlank(value)
                ? fallback
                : value.trim();
    }

    private boolean isBlank(
            @Nullable String value
    ) {
        return value == null
                || value.trim().isEmpty();
    }

    @Override
    protected void onDestroy() {

        ++loadRequestVersion;
        ++branchRequestVersion;
        ++serviceRequestVersion;

        cancelImageRequest();

        closeAccountDialog();

        super.onDestroy();
    }
}
