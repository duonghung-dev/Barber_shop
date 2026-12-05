package com.example.barber_shop.ui.admin.promotion;

import android.app.Application;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModelProvider;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.dto.response.PromotionResponse;
import com.example.barber_shop.data.repository.AdminPromotionRemoteRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.Objects;

public final class AdminPromotionDetailActivity
        extends AppCompatActivity {

    public static final String EXTRA_PROMOTION_ID =
            AdminPromotionListActivity.EXTRA_PROMOTION_ID;

    private static final String STATE_SESSION =
            "promotion_detail_session";

    private static final String STATE_PROMOTION_ID =
            "promotion_detail_id";

    private static final String STATE_PENDING_STATUS =
            "promotion_detail_pending_status";

    private static final String STATUS_ACTIVE =
            AdminPromotionRemoteRepository.STATUS_ACTIVE;

    private static final String STATUS_INACTIVE =
            AdminPromotionRemoteRepository.STATUS_INACTIVE;

    private SessionManager sessionManager;

    private SessionManager.SessionSnapshot screenSession;

    private DetailViewModel model;

    private String promotionId;

    private boolean initialized = false;

    private boolean navigationPending = false;

    private boolean redirectingToLogin = false;

    @Nullable
    private AlertDialog activeDialog;

    private enum Operation {

        IDLE,
        LOADING,
        CHECKING,
        UPDATING,
        VERIFYING
    }

    @Override
    protected void onCreate(
            @Nullable Bundle savedInstanceState
    ) {
        super.onCreate(savedInstanceState);

        sessionManager =
                new SessionManager(this);

        screenSession =
                sessionManager.getSessionSnapshot();

        if (!ensureAdminSession()) {
            return;
        }

        if (savedInstanceState != null
                && savedInstanceState.containsKey(STATE_SESSION)
                && !Objects.equals(
                screenSession.getGeneration(),
                savedInstanceState.getString(STATE_SESSION)
        )) {

            finish();

            return;
        }

        Intent intent = getIntent();

        promotionId = intent == null
                ? null
                : intent.getStringExtra(EXTRA_PROMOTION_ID);

        if (AdminPromotionRemoteRepository
                .isValidUuid(promotionId)) {

            promotionId =
                    AdminPromotionRemoteRepository
                            .normalizeId(promotionId);
        }

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_admin_promotion_detail
        );

        setupWindowInsets();

        setupListeners();

        setupBackHandler();

        model =
                new ViewModelProvider(this)
                        .get(DetailViewModel.class);

        String recoveredStatus = null;

        if (savedInstanceState != null
                && Objects.equals(
                screenSession.getGeneration(),
                savedInstanceState.getString(STATE_SESSION)
        )
                && AdminPromotionRemoteRepository.sameId(
                promotionId,
                savedInstanceState.getString(
                        STATE_PROMOTION_ID
                )
        )) {

            recoveredStatus =
                    savedInstanceState.getString(
                            STATE_PENDING_STATUS
                    );
        }

        if (!model.initialize(
                screenSession,
                promotionId,
                recoveredStatus
        )) {

            finish();

            return;
        }

        initialized = true;

        model.changes.observe(
                this,
                version -> {

                    if (isActivityActive()
                            && ensureAdminSession()) {

                        render();
                    }
                }
        );
    }

    @Override
    protected void onResume() {

        super.onResume();

        if (!initialized
                || !isActivityActive()
                || !ensureAdminSession()) {

            return;
        }

        navigationPending = false;

        if (!model.started) {

            model.loadPromotion();

        } else if (model.refreshAfterEdit
                && !model.isBusy()) {

            model.refreshAfterEdit = false;

            model.loadPromotion();

        } else {

            render();
        }
    }

    private void setupWindowInsets() {

        View root =
                view(R.id.adminPromotionDetailRoot);

        int initialLeft = root.getPaddingLeft();

        int initialTop = root.getPaddingTop();

        int initialRight = root.getPaddingRight();

        int initialBottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (v, windowInsets) -> {

                    Insets insets =
                            windowInsets.getInsets(
                                    WindowInsetsCompat.Type
                                            .systemBars()
                            );

                    v.setPadding(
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

    private void setupListeners() {

        MaterialToolbar toolbar =
                findViewById(
                        R.id.toolbarAdminPromotionDetail
                );

        toolbar.setNavigationOnClickListener(
                v -> attemptToLeave()
        );

        view(R.id.btnAdminPromotionDetailBack)
                .setOnClickListener(
                        v -> attemptToLeave()
                );

        view(R.id.btnAdminPromotionDetailRetry)
                .setOnClickListener(
                        v -> reloadPromotion()
                );

        view(R.id.btnAdminPromotionDetailReload)
                .setOnClickListener(
                        v -> reloadPromotion()
                );

        view(R.id.btnAdminPromotionDetailRefresh)
                .setOnClickListener(
                        v -> reloadPromotion()
                );

        view(R.id.btnAdminPromotionDetailEdit)
                .setOnClickListener(
                        v -> openEditPromotion()
                );

        view(R.id.btnAdminPromotionDetailChangeStatus)
                .setOnClickListener(
                        v -> confirmStatusChange()
                );
    }

    private void setupBackHandler() {

        getOnBackPressedDispatcher()
                .addCallback(
                        this,
                        new OnBackPressedCallback(true) {

                            @Override
                            public void handleOnBackPressed() {

                                attemptToLeave();
                            }
                        }
                );
    }

    private void reloadPromotion() {

        if (!initialized
                || !isActivityActive()
                || !ensureAdminSession()
                || model.isBusy()
                || navigationPending
                || isDialogShowing()) {

            return;
        }

        model.loadPromotion();
    }

    private void render() {

        if (!initialized
                || !isActivityActive()) {

            return;
        }

        PromotionResponse promotion =
                model.currentPromotion;

        boolean hasContent =
                AdminPromotionRemoteRepository
                        .isValidPromotion(promotion);

        boolean showLoading =
                !hasContent && model.isBusy();

        boolean showError =
                !hasContent && !model.isBusy();

        visible(
                R.id.scrollAdminPromotionDetailContent,
                hasContent
        );

        visible(
                R.id.layoutAdminPromotionDetailLoading,
                showLoading
        );

        visible(
                R.id.layoutAdminPromotionDetailError,
                showError
        );

        visible(
                R.id.layoutAdminPromotionDetailActions,
                hasContent
        );

        if (showLoading) {

            text(R.id.txtAdminPromotionDetailLoadingMessage)
                    .setText(
                            model.operation
                                    == Operation.VERIFYING
                                    ? "Đang xác minh trạng thái khuyến mãi..."
                                    : "Đang tải thông tin khuyến mãi..."
                    );
        }

        if (showError) {

            text(R.id.txtAdminPromotionDetailErrorTitle)
                    .setText(
                            AdminPromotionRemoteRepository
                                    .isValidUuid(promotionId)
                                    ? "Không thể tải khuyến mãi"
                                    : "Mã khuyến mãi không hợp lệ"
                    );

            String message =
                    displayText(
                            model.errorMessage,
                            "Không thể tải thông tin khuyến mãi."
                    );

            if (model.pendingStatus != null) {

                message += "\n\n"
                        + "Kết quả cập nhật trước đó "
                        + "chưa được xác minh.";
            }

            text(R.id.txtAdminPromotionDetailErrorMessage)
                    .setText(message);

            visible(
                    R.id.btnAdminPromotionDetailRetry,
                    AdminPromotionRemoteRepository
                            .isValidUuid(promotionId)
            );
        }

        if (hasContent) {

            bindPromotion(promotion);
        }

        bindWarning();

        updateControlAvailability();
    }

    private void bindPromotion(
            @NonNull PromotionResponse promotion
    ) {
        text(R.id.txtAdminPromotionDetailId)
                .setText(promotion.getId());

        text(R.id.txtAdminPromotionDetailName)
                .setText(
                        displayText(
                                promotion.getName(),
                                "Chưa có tên khuyến mãi"
                        )
                );

        text(R.id.txtAdminPromotionDetailDiscountPercent)
                .setText(
                        AdminPromotionAdapter
                                .formatDiscountPercent(
                                        promotion.getDiscountPercent()
                                )
                );

        text(R.id.txtAdminPromotionDetailType)
                .setText(
                        AdminPromotionRemoteRepository
                                .getPromotionTypeLabel(
                                        promotion.getPromotionType()
                                )
                );

        text(R.id.txtAdminPromotionDetailSource)
                .setText(
                        AdminPromotionAdapter
                                .getSourceLabel(promotion)
                );

        text(R.id.txtAdminPromotionDetailDescription)
                .setText(
                        displayText(
                                promotion.getDescription(),
                                "Chưa có mô tả"
                        )
                );

        bindActivationStatus(promotion);

        bindValidity(promotion);

        bindMetadata(promotion);

        visible(
                R.id.cardAdminPromotionDetailSystemNotice,
                promotion.isSystem()
        );

        bindStatusButton(promotion);
    }

    private void bindActivationStatus(
            @NonNull PromotionResponse promotion
    ) {
        MaterialCardView statusCard =
                findViewById(
                        R.id.cardAdminPromotionDetailStatus
                );

        TextView statusText =
                text(
                        R.id.txtAdminPromotionDetailStatus
                );

        String status =
                promotion.getStatus();

        AdminPromotionAdapter.bindStatusAppearance(
                statusCard,
                statusText,
                AdminPromotionRemoteRepository
                        .getStatusLabel(status),
                AdminPromotionAdapter
                        .getStatusColorResource(status)
        );
    }

    private void bindValidity(
            @NonNull PromotionResponse promotion
    ) {
        String effectiveStatus =
                AdminPromotionRemoteRepository
                        .getEffectiveStatus(promotion);

        MaterialCardView effectiveCard =
                findViewById(
                        R.id.cardAdminPromotionDetailEffectiveStatus
                );

        TextView effectiveText =
                text(
                        R.id.txtAdminPromotionDetailEffectiveStatus
                );

        AdminPromotionAdapter.bindStatusAppearance(
                effectiveCard,
                effectiveText,
                AdminPromotionAdapter
                        .getEffectiveStatusLabel(
                                effectiveStatus
                        ),
                AdminPromotionAdapter
                        .getEffectiveStatusColorResource(
                                effectiveStatus
                        )
        );

        text(R.id.txtAdminPromotionDetailEffectiveMessage)
                .setText(
                        getEffectiveMessage(
                                effectiveStatus
                        )
                );

        boolean showDateRange =
                promotion.isSeasonalPromotion()
                        && promotion.hasDateRange();

        visible(
                R.id.layoutAdminPromotionDetailDateRange,
                showDateRange
        );

        text(R.id.txtAdminPromotionDetailStartDate)
                .setText(
                        showDateRange
                                ? AdminPromotionAdapter.formatDate(
                                promotion.getStartDate()
                        )
                                : "—"
                );

        text(R.id.txtAdminPromotionDetailEndDate)
                .setText(
                        showDateRange
                                ? AdminPromotionAdapter.formatDate(
                                promotion.getEndDate()
                        )
                                : "—"
                );

        text(R.id.txtAdminPromotionDetailCondition)
                .setText(
                        getConditionText(promotion)
                );
    }

    @NonNull
    private static String getEffectiveMessage(
            @NonNull String effectiveStatus
    ) {
        switch (effectiveStatus) {

            case AdminPromotionRemoteRepository
                         .EFFECTIVE_ACTIVE:

                return "Khuyến mãi đang kích hoạt "
                        + "và nằm trong khoảng thời gian áp dụng.";

            case AdminPromotionRemoteRepository
                         .EFFECTIVE_UPCOMING:

                return "Khuyến mãi đang kích hoạt "
                        + "nhưng chưa đến ngày bắt đầu áp dụng.";

            case AdminPromotionRemoteRepository
                         .EFFECTIVE_EXPIRED:

                return "Thời gian áp dụng đã kết thúc. "
                        + "Trạng thái kích hoạt trong hệ thống "
                        + "chưa nhất thiết thay đổi.";

            case AdminPromotionRemoteRepository
                         .EFFECTIVE_CONDITIONAL:

                return "Khuyến mãi đang kích hoạt. "
                        + "Điều kiện hưởng ưu đãi phụ thuộc "
                        + "vào ngày sinh và ngày hẹn của khách hàng.";

            case AdminPromotionRemoteRepository
                         .EFFECTIVE_INACTIVE:

                return "Khuyến mãi đã ngừng kích hoạt "
                        + "và không được lựa chọn "
                        + "cho các lần tính ưu đãi mới.";

            default:

                return "Chưa thể xác định hiệu lực "
                        + "của khuyến mãi.";
        }
    }

    @NonNull
    private static String getConditionText(
            @NonNull PromotionResponse promotion
    ) {
        if (promotion.isBirthdayDayPromotion()) {

            return "Ngày hẹn trùng ngày và tháng sinh "
                    + "của khách hàng.";
        }

        if (promotion.isBirthMonthPromotion()) {

            return "Ngày hẹn nằm trong tháng sinh "
                    + "của khách hàng, "
                    + "ngoại trừ đúng ngày sinh nhật.";
        }

        if (promotion.isSeasonalPromotion()) {

            return "Ngày hẹn của khách hàng nằm trong "
                    + "khoảng thời gian khuyến mãi, "
                    + "bao gồm ngày bắt đầu "
                    + "và ngày kết thúc.";
        }

        return "Chưa xác định điều kiện áp dụng.";
    }

    private void bindMetadata(
            @NonNull PromotionResponse promotion
    ) {
        text(R.id.txtAdminPromotionDetailCreatedAt)
                .setText(
                        AdminPromotionAdapter.formatDateTime(
                                promotion.getCreatedAt()
                        )
                );

        text(R.id.txtAdminPromotionDetailUpdatedAt)
                .setText(
                        AdminPromotionAdapter.formatDateTime(
                                promotion.getUpdatedAt()
                        )
                );
    }

    private void bindStatusButton(
            @NonNull PromotionResponse promotion
    ) {
        MaterialButton button =
                findViewById(
                        R.id.btnAdminPromotionDetailChangeStatus
                );

        boolean active =
                STATUS_ACTIVE.equals(
                        promotion.getStatus()
                );

        int colorResource =
                active
                        ? R.color.status_cancelled
                        : R.color.status_completed;

        int color =
                ContextCompat.getColor(
                        this,
                        colorResource
                );

        int disabledColor =
                ContextCompat.getColor(
                        this,
                        R.color.text_secondary
                );

        ColorStateList colors =
                new ColorStateList(
                        new int[][]{
                                new int[]{
                                        -android.R.attr.state_enabled
                                },
                                new int[]{}
                        },
                        new int[]{
                                disabledColor,
                                color
                        }
                );

        button.setTextColor(colors);

        button.setStrokeColor(colors);

        if (model.pendingStatus != null) {

            button.setText(
                    "Cần xác minh trạng thái"
            );

        } else if (model.isMutationInProgress()) {

            button.setText(
                    "Đang xử lý..."
            );

        } else {

            button.setText(
                    active
                            ? "Ngừng kích hoạt"
                            : "Kích hoạt khuyến mãi"
            );
        }
    }

    private void bindWarning() {

        boolean showWarning =
                model.warningMessage != null
                        && !model.warningMessage.trim().isEmpty();

        visible(
                R.id.cardAdminPromotionDetailWarning,
                showWarning
        );

        text(R.id.txtAdminPromotionDetailWarningTitle)
                .setText(
                        displayText(
                                model.warningTitle,
                                "Lưu ý về khuyến mãi"
                        )
                );

        text(R.id.txtAdminPromotionDetailWarning)
                .setText(
                        model.warningMessage == null
                                ? ""
                                : model.warningMessage
                );

        visible(
                R.id.btnAdminPromotionDetailReload,
                showWarning && model.requiresReload
        );
    }

    private void updateControlAvailability() {

        boolean canUse =
                initialized
                        && isActivityActive()
                        && hasValidAdminSession()
                        && !model.isBusy()
                        && !navigationPending
                        && !isDialogShowing();

        boolean canMutate =
                canUse
                        && !model.requiresReload
                        && model.pendingStatus == null
                        && AdminPromotionRemoteRepository
                        .isValidPromotion(
                                model.currentPromotion
                        );

        view(R.id.btnAdminPromotionDetailEdit)
                .setEnabled(canMutate);

        view(R.id.btnAdminPromotionDetailChangeStatus)
                .setEnabled(canMutate);

        view(R.id.btnAdminPromotionDetailRefresh)
                .setEnabled(canUse);

        view(R.id.btnAdminPromotionDetailReload)
                .setEnabled(canUse);

        view(R.id.btnAdminPromotionDetailRetry)
                .setEnabled(canUse);

        view(R.id.btnAdminPromotionDetailBack)
                .setEnabled(
                        !model.isMutationInProgress()
                );

        visible(
                R.id.layoutAdminPromotionDetailUpdating,
                model.isBusy()
                        && model.currentPromotion != null
        );

        String loadingMessage;

        switch (model.operation) {

            case CHECKING:

                loadingMessage =
                        "Đang kiểm tra dữ liệu mới nhất...";

                break;

            case UPDATING:

                loadingMessage =
                        "Đang cập nhật trạng thái khuyến mãi...";

                break;

            case VERIFYING:

                loadingMessage =
                        "Đang xác minh kết quả cập nhật...";

                break;

            default:

                loadingMessage =
                        "Đang tải lại thông tin...";

                break;
        }

        text(R.id.txtAdminPromotionDetailUpdatingMessage)
                .setText(loadingMessage);
    }

    private boolean canPerformMutation() {

        return initialized
                && isActivityActive()
                && ensureAdminSession()
                && !model.isBusy()
                && !model.requiresReload
                && model.pendingStatus == null
                && !navigationPending
                && !isDialogShowing()
                && AdminPromotionRemoteRepository
                .isValidPromotion(
                        model.currentPromotion
                );
    }

    private void confirmStatusChange() {

        if (!canPerformMutation()) {
            return;
        }

        PromotionResponse original =
                model.currentPromotion;

        boolean deactivate =
                AdminPromotionRemoteRepository
                        .canDeactivate(original);

        boolean activate =
                AdminPromotionRemoteRepository
                        .canActivate(original);

        if (!deactivate && !activate) {

            showMessage(
                    "Không thể thay đổi trạng thái khuyến mãi."
            );

            return;
        }

        String targetStatus =
                deactivate
                        ? STATUS_INACTIVE
                        : STATUS_ACTIVE;

        String title =
                deactivate
                        ? "Ngừng kích hoạt khuyến mãi?"
                        : "Kích hoạt khuyến mãi?";

        String message =
                deactivate
                        ? "Bạn có muốn ngừng kích hoạt "
                          + "khuyến mãi \""
                          + original.getName()
                          + "\" không?"
                        : "Bạn có muốn kích hoạt "
                          + "khuyến mãi \""
                          + original.getName()
                          + "\" không?";

        message += "\n\n"
                + "Backend sẽ kiểm tra ảnh hưởng đến "
                + "các lịch hẹn chưa hoàn thành "
                + "trước khi cho phép thay đổi.";

        AlertDialog dialog =
                new MaterialAlertDialogBuilder(this)
                        .setTitle(title)
                        .setMessage(message)
                        .setNegativeButton(
                                "Hủy",
                                null
                        )
                        .setPositiveButton(
                                deactivate
                                        ? "Ngừng kích hoạt"
                                        : "Kích hoạt",
                                (dialogInterface, which) -> {

                                    activeDialog = null;

                                    if (canPerformMutation()) {

                                        model.changeStatus(
                                                original,
                                                targetStatus
                                        );

                                    } else {

                                        render();
                                    }
                                }
                        )
                        .create();

        showTrackedDialog(dialog);

        dialog.getButton(
                AlertDialog.BUTTON_POSITIVE
        ).setTextColor(
                ContextCompat.getColor(
                        this,
                        deactivate
                                ? R.color.status_cancelled
                                : R.color.status_completed
                )
        );
    }

    private void showTrackedDialog(
            @NonNull AlertDialog dialog
    ) {
        if (isDialogShowing()) {
            return;
        }

        activeDialog = dialog;

        dialog.setOnDismissListener(
                dismissed -> {

                    if (activeDialog == dialog) {

                        activeDialog = null;
                    }

                    if (initialized
                            && isActivityActive()) {

                        render();
                    }
                }
        );

        dialog.show();

        updateControlAvailability();
    }

    private boolean isDialogShowing() {

        return activeDialog != null
                && activeDialog.isShowing();
    }

    private void openEditPromotion() {

        if (!canPerformMutation()) {
            return;
        }

        Intent intent = new Intent();

        intent.setClassName(
                this,
                getPackageName()
                        + ".ui.admin.promotion."
                        + "AdminPromotionFormActivity"
        );

        intent.putExtra(
                AdminPromotionListActivity.EXTRA_MODE,
                AdminPromotionListActivity.MODE_EDIT
        );

        intent.putExtra(
                EXTRA_PROMOTION_ID,
                promotionId
        );

        navigationPending = true;

        model.refreshAfterEdit = true;

        updateControlAvailability();

        try {

            startActivity(intent);

        } catch (ActivityNotFoundException
                 | SecurityException exception) {

            navigationPending = false;

            model.refreshAfterEdit = false;

            updateControlAvailability();

            showMessage(
                    "Màn hình chỉnh sửa "
                            + "chưa được đăng ký "
                            + "hoặc chưa sẵn sàng."
            );
        }
    }

    private void attemptToLeave() {

        if (!initialized) {

            finish();

            return;
        }

        if (!ensureAdminSession()) {
            return;
        }

        if (model.isMutationInProgress()) {

            showMessage(
                    "Hệ thống đang xử lý cập nhật. "
                            + "Vui lòng không thực hiện "
                            + "thêm thao tác."
            );

            return;
        }

        if (model.pendingStatus != null) {

            if (isDialogShowing()) {
                return;
            }

            AlertDialog dialog =
                    new MaterialAlertDialogBuilder(this)
                            .setTitle(
                                    "Kết quả chưa được xác minh"
                            )
                            .setMessage(
                                    "Thay đổi trạng thái trước đó "
                                            + "có thể đã được lưu. "
                                            + "Bạn nên tải lại dữ liệu "
                                            + "trước khi tiếp tục."
                            )
                            .setNegativeButton(
                                    "Ở lại",
                                    null
                            )
                            .setPositiveButton(
                                    "Quay lại danh sách",
                                    (d, which) -> {

                                        activeDialog = null;

                                        finish();
                                    }
                            )
                            .create();

            showTrackedDialog(dialog);

            return;
        }

        finish();
    }

    private boolean hasValidAdminSession() {

        return sessionManager != null
                && screenSession != null
                && screenSession.isAuthenticated()
                && SessionManager.ROLE_ADMIN.equals(
                screenSession.getUserRole()
        )
                && AdminPromotionRemoteRepository
                .isValidUuid(
                        screenSession.getUserId()
                )
                && sessionManager.isAdmin()
                && sessionManager.hasAuthenticatedSession()
                && sessionManager.isCurrentSession(
                screenSession
        );
    }

    private boolean ensureAdminSession() {

        if (hasValidAdminSession()) {
            return true;
        }

        if (!isActivityActive()) {
            return false;
        }

        if (sessionManager != null
                && sessionManager.hasAuthenticatedSession()) {

            showMessage(
                    "Phiên tài khoản đã thay đổi "
                            + "hoặc không có quyền ADMIN."
            );

            finish();

            return false;
        }

        if (sessionManager != null
                && screenSession != null) {

            sessionManager.logoutIfCurrent(
                    screenSession
            );
        }

        openLogin();

        return false;
    }

    private void openLogin() {

        if (!isActivityActive()) {
            return;
        }

        if (sessionManager != null
                && sessionManager.hasAuthenticatedSession()) {

            finish();

            return;
        }

        redirectingToLogin = true;

        Intent intent =
                new Intent(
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

    private boolean isActivityActive() {

        return !isFinishing()
                && !isDestroyed()
                && !redirectingToLogin;
    }

    private void showMessage(
            @NonNull String message
    ) {
        if (isActivityActive()) {

            Toast.makeText(
                    this,
                    message,
                    Toast.LENGTH_SHORT
            ).show();
        }
    }

    @NonNull
    private static String displayText(
            @Nullable String value,
            @NonNull String fallback
    ) {
        return value == null
                || value.trim().isEmpty()
                ? fallback
                : value.trim();
    }

    private View view(int id) {

        return findViewById(id);
    }

    private TextView text(int id) {

        return findViewById(id);
    }

    private void visible(
            int id,
            boolean show
    ) {
        view(id).setVisibility(
                show
                        ? View.VISIBLE
                        : View.GONE
        );
    }

    @Override
    protected void onSaveInstanceState(
            @NonNull Bundle outState
    ) {
        super.onSaveInstanceState(outState);

        if (!initialized
                || !hasValidAdminSession()) {

            return;
        }

        outState.putString(
                STATE_SESSION,
                screenSession.getGeneration()
        );

        outState.putString(
                STATE_PROMOTION_ID,
                promotionId
        );

        outState.putString(
                STATE_PENDING_STATUS,
                model.pendingStatus
        );
    }

    @Override
    protected void onDestroy() {

        initialized = false;

        if (activeDialog != null) {

            activeDialog.dismiss();

            activeDialog = null;
        }

        super.onDestroy();
    }

    public static final class DetailViewModel
            extends AndroidViewModel {

        private final SessionManager sessionManager;

        private final Handler mainHandler =
                new Handler(
                        Looper.getMainLooper()
                );

        private final MutableLiveData<Integer> changes =
                new MutableLiveData<>(0);

        private SessionManager.SessionSnapshot session;

        private String promotionId;

        private PromotionResponse currentPromotion;

        private String warningTitle;

        private String warningMessage;

        private String errorMessage;

        private String pendingStatus;

        private Operation operation =
                Operation.IDLE;

        private boolean configured = false;

        private boolean started = false;

        private boolean requiresReload = false;

        private boolean refreshAfterEdit = false;

        private boolean cleared = false;

        private int requestVersion = 0;

        private int renderVersion = 0;

        public DetailViewModel(
                @NonNull Application application
        ) {
            super(application);

            sessionManager =
                    new SessionManager(application);
        }

        private boolean initialize(
                @NonNull SessionManager.SessionSnapshot snapshot,
                @Nullable String id,
                @Nullable String recoveredStatus
        ) {
            if (configured) {

                return session != null
                        && Objects.equals(
                        session.getGeneration(),
                        snapshot.getGeneration()
                )
                        && Objects.equals(
                        promotionId,
                        id
                )
                        && hasValidSession();
            }

            session = snapshot;

            promotionId = id;

            configured = true;

            if (AdminPromotionRemoteRepository
                    .isValidStatus(recoveredStatus)) {

                pendingStatus = recoveredStatus;

                requiresReload = true;

                setWarning(
                        "Cần xác minh trạng thái",
                        "Ứng dụng được khôi phục trong lúc "
                                + "kết quả cập nhật chưa được xác nhận. "
                                + "Hệ thống sẽ tải lại dữ liệu "
                                + "và không tự gửi lại yêu cầu PATCH.",
                        true
                );
            }

            return hasValidSession();
        }

        private boolean isBusy() {

            return operation != Operation.IDLE;
        }

        private boolean isMutationInProgress() {

            return operation == Operation.CHECKING
                    || operation == Operation.UPDATING;
        }

        private boolean hasValidSession() {

            return session != null
                    && session.isAuthenticated()
                    && SessionManager.ROLE_ADMIN.equals(
                    session.getUserRole()
            )
                    && AdminPromotionRemoteRepository
                    .isValidUuid(
                            session.getUserId()
                    )
                    && sessionManager.isAdmin()
                    && sessionManager.hasAuthenticatedSession()
                    && sessionManager.isCurrentSession(
                    session
            );
        }

        private void loadPromotion() {

            if (cleared || isBusy()) {
                return;
            }

            started = true;

            if (!hasValidSession()) {

                publish();

                return;
            }

            if (!AdminPromotionRemoteRepository
                    .isValidUuid(promotionId)) {

                errorMessage =
                        "Mã khuyến mãi không hợp lệ.";

                currentPromotion = null;

                publish();

                return;
            }

            final String expectedStatus =
                    pendingStatus;

            final Operation loadOperation =
                    expectedStatus == null
                            ? Operation.LOADING
                            : Operation.VERIFYING;

            final int version =
                    ++requestVersion;

            operation = loadOperation;

            errorMessage = null;

            publish();

            try {

                AdminPromotionRemoteRepository
                        .getPromotionById(
                                getApplication(),
                                promotionId,
                                new AdminPromotionRemoteRepository
                                        .ResultCallback<PromotionResponse>() {

                                    @Override
                                    public void onSuccess(
                                            @NonNull PromotionResponse data
                                    ) {
                                        runOnMain(
                                                () -> handleLoadSuccess(
                                                        version,
                                                        loadOperation,
                                                        expectedStatus,
                                                        data
                                                )
                                        );
                                    }

                                    @Override
                                    public void onError(
                                            @NonNull String message
                                    ) {
                                        runOnMain(
                                                () -> handleLoadError(
                                                        version,
                                                        loadOperation,
                                                        message
                                                )
                                        );
                                    }
                                }
                        );

            } catch (RuntimeException exception) {

                handleLoadError(
                        version,
                        loadOperation,
                        "Không thể khởi tạo "
                                + "yêu cầu tải khuyến mãi."
                );
            }
        }

        private void handleLoadSuccess(
                int version,
                @NonNull Operation expectedOperation,
                @Nullable String expectedStatus,
                @NonNull PromotionResponse data
        ) {
            if (!acceptResponse(
                    version,
                    expectedOperation
            )) {

                return;
            }

            if (!isExpectedPromotion(data)) {

                handleLoadError(
                        version,
                        expectedOperation,
                        "Dữ liệu khuyến mãi không hợp lệ "
                                + "hoặc không khớp mã yêu cầu."
                );

                return;
            }

            if (currentPromotion != null
                    && !AdminPromotionRemoteRepository
                    .hasSamePromotionIdentity(
                            currentPromotion,
                            data
                    )) {

                handleLoadError(
                        version,
                        expectedOperation,
                        "Thông tin định danh khuyến mãi "
                                + "đã thay đổi."
                );

                return;
            }

            currentPromotion = data;

            operation = Operation.IDLE;

            errorMessage = null;

            pendingStatus = null;

            requiresReload = false;

            if (expectedStatus != null) {

                boolean matches =
                        expectedStatus.equals(
                                data.getStatus()
                        );

                if (matches) {

                    setWarning(
                            "Đã kiểm tra trạng thái",
                            "Trạng thái hiện tại trên Backend "
                                    + "khớp với trạng thái đã yêu cầu. "
                                    + "Điều này không xác nhận "
                                    + "yêu cầu trước đó là nguyên nhân "
                                    + "duy nhất của thay đổi.",
                            false
                    );

                } else {

                    setWarning(
                            "Trạng thái chưa khớp",
                            "Trạng thái hiện tại trên Backend là "
                                    + AdminPromotionRemoteRepository
                                    .getStatusLabel(
                                            data.getStatus()
                                    )
                                    + ". Yêu cầu trước đó có thể "
                                    + "chưa hoàn tất. Hãy kiểm tra "
                                    + "lại trước khi thực hiện "
                                    + "một thay đổi mới.",
                            true
                    );
                }

            } else {

                clearWarning();
            }

            publish();
        }

        private void handleLoadError(
                int version,
                @NonNull Operation expectedOperation,
                @Nullable String message
        ) {
            if (!acceptResponse(
                    version,
                    expectedOperation
            )) {

                return;
            }

            operation = Operation.IDLE;

            errorMessage =
                    displayText(
                            message,
                            "Không thể tải thông tin khuyến mãi."
                    );

            requiresReload = true;

            if (currentPromotion != null) {

                setWarning(
                        "Không thể làm mới dữ liệu",
                        errorMessage
                                + "\n\nThông tin đang hiển thị "
                                + "có thể đã cũ. "
                                + "Vui lòng tải lại trước khi chỉnh sửa.",
                        true
                );
            }

            publish();
        }

        private void changeStatus(
                @NonNull PromotionResponse original,
                @NonNull String targetStatus
        ) {
            if (cleared
                    || isBusy()
                    || requiresReload
                    || pendingStatus != null) {

                return;
            }

            if (!hasValidSession()) {

                publish();

                return;
            }

            if (!isExpectedPromotion(original)
                    || !isExpectedPromotion(currentPromotion)
                    || !samePromotionContent(
                    original,
                    currentPromotion
            )
                    || !AdminPromotionRemoteRepository
                    .isValidStatus(targetStatus)
                    || targetStatus.equals(
                    original.getStatus()
            )) {

                setWarning(
                        "Cần kiểm tra lại dữ liệu",
                        "Thông tin hoặc trạng thái khuyến mãi "
                                + "không còn phù hợp.",
                        true
                );

                publish();

                return;
            }

            final int version =
                    ++requestVersion;

            operation = Operation.CHECKING;

            clearWarning();

            publish();

            try {

                AdminPromotionRemoteRepository
                        .getPromotionById(
                                getApplication(),
                                promotionId,
                                new AdminPromotionRemoteRepository
                                        .ResultCallback<PromotionResponse>() {

                                    @Override
                                    public void onSuccess(
                                            @NonNull PromotionResponse latest
                                    ) {
                                        runOnMain(
                                                () -> handlePreflightSuccess(
                                                        version,
                                                        original,
                                                        latest,
                                                        targetStatus
                                                )
                                        );
                                    }

                                    @Override
                                    public void onError(
                                            @NonNull String message
                                    ) {
                                        runOnMain(
                                                () -> handlePreflightError(
                                                        version,
                                                        message
                                                )
                                        );
                                    }
                                }
                        );

            } catch (RuntimeException exception) {

                handlePreflightError(
                        version,
                        "Không thể kiểm tra "
                                + "dữ liệu khuyến mãi mới nhất."
                );
            }
        }

        private void handlePreflightSuccess(
                int version,
                @NonNull PromotionResponse original,
                @NonNull PromotionResponse latest,
                @NonNull String targetStatus
        ) {
            if (!acceptResponse(
                    version,
                    Operation.CHECKING
            )) {

                return;
            }

            if (!isExpectedPromotion(latest)
                    || !AdminPromotionRemoteRepository
                    .hasSamePromotionIdentity(
                            original,
                            latest
                    )) {

                handlePreflightError(
                        version,
                        "Thông tin định danh khuyến mãi "
                                + "không còn phù hợp."
                );

                return;
            }

            currentPromotion = latest;

            if (targetStatus.equals(
                    latest.getStatus()
            )) {

                operation = Operation.IDLE;

                setWarning(
                        "Trạng thái đã được thay đổi",
                        "Khuyến mãi hiện đã có trạng thái "
                                + "mà bạn lựa chọn. "
                                + "Không cần gửi thêm yêu cầu cập nhật.",
                        false
                );

                publish();

                return;
            }

            if (!samePromotionContent(
                    original,
                    latest
            )) {

                operation = Operation.IDLE;

                setWarning(
                        "Dữ liệu đã thay đổi",
                        "Thông tin khuyến mãi trên Backend "
                                + "đã thay đổi kể từ lần tải trước. "
                                + "Dữ liệu mới nhất đã được hiển thị. "
                                + "Hãy kiểm tra và xác nhận lại "
                                + "nếu vẫn muốn thay đổi trạng thái.",
                        false
                );

                publish();

                return;
            }

            submitStatusChange(
                    version,
                    latest,
                    targetStatus
            );
        }

        private void handlePreflightError(
                int version,
                @Nullable String message
        ) {
            if (!acceptResponse(
                    version,
                    Operation.CHECKING
            )) {

                return;
            }

            operation = Operation.IDLE;

            setWarning(
                    "Không thể kiểm tra dữ liệu",
                    displayText(
                            message,
                            "Không thể tải thông tin mới nhất."
                    )
                            + "\n\nChưa gửi yêu cầu "
                            + "thay đổi trạng thái. "
                            + "Vui lòng tải lại dữ liệu.",
                    true
            );

            publish();
        }

        private void submitStatusChange(
                int version,
                @NonNull PromotionResponse latest,
                @NonNull String targetStatus
        ) {
            if (!acceptResponse(
                    version,
                    Operation.CHECKING
            )) {

                return;
            }

            pendingStatus = targetStatus;

            operation = Operation.UPDATING;

            publish();

            try {

                AdminPromotionRemoteRepository
                        .updatePromotionStatus(
                                getApplication(),
                                latest,
                                targetStatus,
                                new AdminPromotionRemoteRepository
                                        .MutationCallback<PromotionResponse>() {

                                    @Override
                                    public void onSuccess(
                                            @NonNull PromotionResponse data
                                    ) {
                                        runOnMain(
                                                () -> handleMutationSuccess(
                                                        version,
                                                        latest,
                                                        targetStatus,
                                                        data
                                                )
                                        );
                                    }

                                    @Override
                                    public void onError(
                                            @NonNull String message
                                    ) {
                                        runOnMain(
                                                () -> handleMutationError(
                                                        version,
                                                        message
                                                )
                                        );
                                    }

                                    @Override
                                    public void onUnknownResult(
                                            @NonNull String message
                                    ) {
                                        runOnMain(
                                                () -> handleUnknownResult(
                                                        version,
                                                        message
                                                )
                                        );
                                    }
                                }
                        );

            } catch (RuntimeException exception) {

                handleUnknownResult(
                        version,
                        "Không thể xác định kết quả "
                                + "của yêu cầu cập nhật."
                );
            }
        }

        private void handleMutationSuccess(
                int version,
                @NonNull PromotionResponse previous,
                @NonNull String targetStatus,
                @NonNull PromotionResponse data
        ) {
            if (!acceptResponse(
                    version,
                    Operation.UPDATING
            )) {

                return;
            }

            if (!isExpectedPromotion(data)
                    || !AdminPromotionRemoteRepository
                    .hasSamePromotionIdentity(
                            previous,
                            data
                    )
                    || !targetStatus.equals(
                    data.getStatus()
            )) {

                handleUnknownResult(
                        version,
                        "Dữ liệu phản hồi không khớp "
                                + "yêu cầu thay đổi trạng thái."
                );

                return;
            }

            currentPromotion = data;

            pendingStatus = null;

            operation = Operation.IDLE;

            errorMessage = null;

            setWarning(
                    "Cập nhật thành công",
                    STATUS_ACTIVE.equals(targetStatus)
                            ? "Đã kích hoạt khuyến mãi thành công."
                            : "Đã ngừng kích hoạt khuyến mãi thành công.",
                    false
            );

            publish();
        }

        private void handleMutationError(
                int version,
                @Nullable String message
        ) {
            if (!acceptResponse(
                    version,
                    Operation.UPDATING
            )) {

                return;
            }

            pendingStatus = null;

            operation = Operation.IDLE;

            setWarning(
                    "Không thể thay đổi trạng thái",
                    displayText(
                            message,
                            "Backend từ chối yêu cầu cập nhật."
                    )
                            + "\n\nVui lòng tải lại thông tin "
                            + "trước khi thử thay đổi lần nữa.",
                    true
            );

            publish();
        }

        private void handleUnknownResult(
                int version,
                @Nullable String message
        ) {
            if (!acceptResponse(
                    version,
                    Operation.UPDATING
            )) {

                return;
            }

            operation = Operation.IDLE;

            setWarning(
                    "Kết quả cập nhật chưa xác định",
                    displayText(
                            message,
                            "Chưa nhận được kết quả "
                                    + "cập nhật đáng tin cậy."
                    )
                            + "\n\nKhông tự động gửi lại yêu cầu. "
                            + "Hãy tải lại thông tin "
                            + "để kiểm tra trạng thái hiện tại.",
                    true
            );

            publish();
        }

        private boolean acceptResponse(
                int version,
                @NonNull Operation expectedOperation
        ) {
            if (cleared
                    || version != requestVersion
                    || operation != expectedOperation) {

                return false;
            }

            if (!hasValidSession()) {

                operation = Operation.IDLE;

                currentPromotion = null;

                requiresReload = true;

                publish();

                return false;
            }

            return true;
        }

        private boolean isExpectedPromotion(
                @Nullable PromotionResponse promotion
        ) {
            return AdminPromotionRemoteRepository
                    .isValidPromotion(promotion)
                    && AdminPromotionRemoteRepository.sameId(
                    promotionId,
                    promotion.getId()
            );
        }

        private static boolean samePromotionContent(
                @NonNull PromotionResponse first,
                @NonNull PromotionResponse second
        ) {
            return AdminPromotionRemoteRepository
                    .hasSamePromotionIdentity(
                            first,
                            second
                    )
                    && Objects.equals(
                    first.getName(),
                    second.getName()
            )
                    && Objects.equals(
                    first.getDescription(),
                    second.getDescription()
            )
                    && first.getDiscountPercent()
                    == second.getDiscountPercent()
                    && Objects.equals(
                    first.getStartDate(),
                    second.getStartDate()
            )
                    && Objects.equals(
                    first.getEndDate(),
                    second.getEndDate()
            )
                    && Objects.equals(
                    first.getStatus(),
                    second.getStatus()
            )
                    && Objects.equals(
                    first.getUpdatedAt(),
                    second.getUpdatedAt()
            );
        }

        private void setWarning(
                @NonNull String title,
                @NonNull String message,
                boolean reloadRequired
        ) {
            warningTitle = title;

            warningMessage = message;

            requiresReload = reloadRequired;
        }

        private void clearWarning() {

            warningTitle = null;

            warningMessage = null;

            requiresReload = false;
        }

        private void runOnMain(
                @NonNull Runnable action
        ) {
            if (Looper.myLooper()
                    == Looper.getMainLooper()) {

                if (!cleared) {

                    action.run();
                }

            } else {

                mainHandler.post(
                        () -> {

                            if (!cleared) {

                                action.run();
                            }
                        }
                );
            }
        }

        private void publish() {

            if (!cleared) {

                changes.setValue(
                        ++renderVersion
                );
            }
        }

        @Override
        protected void onCleared() {

            cleared = true;

            ++requestVersion;

            currentPromotion = null;

            mainHandler.removeCallbacksAndMessages(
                    null
            );

            super.onCleared();
        }
    }
}