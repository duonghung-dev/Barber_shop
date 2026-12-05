
package com.example.barber_shop.ui.admin.audit;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.dto.response.AuditLogResponse;
import com.example.barber_shop.data.repository.AdminAuditLogRemoteRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.card.MaterialCardView;
import com.google.gson.JsonElement;

import java.util.Objects;

public final class AdminAuditLogDetailActivity
        extends AppCompatActivity {

    public static final String EXTRA_AUDIT_LOG_ID =
            AdminAuditLogListActivity.EXTRA_AUDIT_LOG_ID;

    private static final String STATE_SESSION =
            "admin_audit_log_detail_session";

    private static final String STATE_AUDIT_LOG_ID =
            "admin_audit_log_detail_id";

    private static final String EMPTY_VALUE = "—";

    private enum ContentState {
        LOADING,
        CONTENT,
        ERROR
    }

    private SessionManager sessionManager;

    private SessionManager.SessionSnapshot screenSession;

    private String auditLogId;

    private ContentState contentState =
            ContentState.LOADING;

    private boolean initialized = false;

    private boolean screenActive = false;

    private boolean loading = false;

    private boolean redirectingToLogin = false;

    private int requestVersion = 0;

    // =====================================================
    // 1. ACTIVITY LIFECYCLE
    // =====================================================

    @Override
    protected void onCreate(
            @Nullable Bundle savedInstanceState
    ) {
        super.onCreate(savedInstanceState);

        getWindow().addFlags(
                WindowManager.LayoutParams.FLAG_SECURE
        );

        sessionManager =
                new SessionManager(this);

        screenSession =
                sessionManager.getSessionSnapshot();

        if (!ensureAdminSession()) {
            return;
        }

        if (savedInstanceState != null
                && savedInstanceState.containsKey(
                STATE_SESSION
        )
                && !Objects.equals(
                screenSession.getGeneration(),
                savedInstanceState.getString(
                        STATE_SESSION
                )
        )) {

            finish();
            return;
        }

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_admin_audit_log_detail
        );

        setupWindowInsets();

        // Không lưu dữ liệu nhật ký trong trạng thái View.
        view(R.id.adminAuditLogDetailRoot)
                .setSaveFromParentEnabled(false);

        restoreAuditLogId(savedInstanceState);

        setupListeners();

        initialized = true;

        setContentState(ContentState.LOADING);
    }

    @Override
    protected void onResume() {

        super.onResume();

        if (!initialized
                || !isActivityActive()
                || !ensureAdminSession()) {

            return;
        }

        screenActive = true;

        loadAuditLogDetail(false);
    }

    @Override
    protected void onPause() {

        screenActive = false;

        loading = false;

        ++requestVersion;

        if (initialized) {

            clearDisplayedData();

            setContentState(
                    ContentState.LOADING
            );
        }

        super.onPause();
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
                STATE_AUDIT_LOG_ID,
                auditLogId
        );
    }

    @Override
    protected void onDestroy() {

        ++requestVersion;

        initialized = false;

        screenActive = false;

        loading = false;

        super.onDestroy();
    }

    // =====================================================
    // 2. WINDOW INSETS
    // =====================================================

    private void setupWindowInsets() {

        View root =
                view(R.id.adminAuditLogDetailRoot);

        int left = root.getPaddingLeft();

        int top = root.getPaddingTop();

        int right = root.getPaddingRight();

        int bottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (v, windowInsets) -> {

                    Insets bars =
                            windowInsets.getInsets(
                                    WindowInsetsCompat
                                            .Type
                                            .systemBars()
                            );

                    Insets ime =
                            windowInsets.getInsets(
                                    WindowInsetsCompat
                                            .Type
                                            .ime()
                            );

                    v.setPadding(
                            left + bars.left,
                            top + bars.top,
                            right + bars.right,
                            bottom + Math.max(
                                    bars.bottom,
                                    ime.bottom
                            )
                    );

                    return windowInsets;
                }
        );

        ViewCompat.requestApplyInsets(root);
    }

    // =====================================================
    // 3. INTENT DATA
    // =====================================================

    private void restoreAuditLogId(
            @Nullable Bundle savedInstanceState
    ) {
        String receivedId = null;

        if (savedInstanceState != null
                && savedInstanceState.containsKey(
                STATE_AUDIT_LOG_ID
        )) {

            receivedId =
                    savedInstanceState.getString(
                            STATE_AUDIT_LOG_ID
                    );

        } else if (getIntent() != null) {

            receivedId =
                    getIntent().getStringExtra(
                            EXTRA_AUDIT_LOG_ID
                    );
        }

        auditLogId =
                AdminAuditLogRemoteRepository
                        .normalizeOptionalId(receivedId);
    }

    // =====================================================
    // 4. LISTENERS
    // =====================================================

    private void setupListeners() {

        MaterialToolbar toolbar =
                findViewById(
                        R.id.toolbarAdminAuditLogDetail
                );

        toolbar.setNavigationOnClickListener(
                v -> closeScreen()
        );

        view(R.id.btnAdminAuditLogDetailBack)
                .setOnClickListener(
                        v -> closeScreen()
                );

        view(R.id.btnAdminAuditLogDetailErrorBack)
                .setOnClickListener(
                        v -> closeScreen()
                );

        view(R.id.btnAdminAuditLogDetailRetry)
                .setOnClickListener(
                        v -> loadAuditLogDetail(false)
                );

        view(R.id.btnAdminAuditLogDetailRefresh)
                .setOnClickListener(
                        v -> loadAuditLogDetail(true)
                );
    }

    private void closeScreen() {

        if (!isActivityActive()) {
            return;
        }

        ++requestVersion;

        loading = false;

        screenActive = false;

        clearDisplayedData();

        setContentState(ContentState.LOADING);

        finish();
    }

    // =====================================================
    // 5. LOAD AUDIT LOG DETAIL
    // =====================================================

    private void loadAuditLogDetail(
            boolean userInitiatedRefresh
    ) {
        if (!initialized
                || !screenActive
                || !isActivityActive()
                || loading
                || !ensureAdminSession()) {

            return;
        }

        if (!AdminAuditLogRemoteRepository
                .isValidUuid(auditLogId)) {

            showError(
                    "Mã nhật ký không hợp lệ",
                    "Không nhận được UUID nhật ký hợp lệ "
                            + "từ màn hình danh sách.",
                    false
            );

            return;
        }

        final String requestedId = auditLogId;

        final int version = ++requestVersion;

        loading = true;

        clearDisplayedData();

        text(R.id.txtAdminAuditLogDetailLoadingMessage)
                .setText(
                        userInitiatedRefresh
                                ? "Đang làm mới thông tin nhật ký..."
                                : "Đang tải chi tiết nhật ký..."
                );

        setContentState(ContentState.LOADING);

        AdminAuditLogRemoteRepository.getAuditLogById(
                this,
                requestedId,
                new AdminAuditLogRemoteRepository
                        .ResultCallback<AuditLogResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull AuditLogResponse data
                    ) {
                        if (!canHandleResponse(version)) {
                            return;
                        }

                        loading = false;

                        if (!isExpectedAuditLog(data)) {

                            showError(
                                    "Dữ liệu không hợp lệ",
                                    "Thông tin nhật ký nhận được "
                                            + "không khớp với yêu cầu.",
                                    true
                            );

                            return;
                        }

                        renderAuditLog(data);

                        setContentState(
                                ContentState.CONTENT
                        );

                        if (userInitiatedRefresh) {

                            showMessage(
                                    "Đã làm mới thông tin nhật ký."
                            );
                        }
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canHandleResponse(version)) {
                            return;
                        }

                        loading = false;

                        handleLoadError(message);
                    }
                }
        );
    }

    private boolean isExpectedAuditLog(
            @Nullable AuditLogResponse data
    ) {
        return data != null

                && AdminAuditLogRemoteRepository
                .isValidAuditLog(data)

                && AdminAuditLogRemoteRepository
                .sameId(
                        auditLogId,
                        data.getId()
                )

                && AdminAuditLogRemoteRepository
                .isValidSnapshot(
                        data.getBeforeData()
                )

                && AdminAuditLogRemoteRepository
                .isValidSnapshot(
                        data.getAfterData()
                );
    }

    // =====================================================
    // 6. RENDER AUDIT LOG
    // =====================================================

    private void renderAuditLog(
            @NonNull AuditLogResponse auditLog
    ) {
        bindOverview(auditLog);

        bindActorInformation(auditLog);

        bindEntityInformation(auditLog);

        bindSnapshotData(auditLog);

        bindTrackingInformation(auditLog);

        view(R.id.scrollAdminAuditLogDetail)
                .scrollTo(0, 0);
    }

    // =====================================================
    // 6.1. OVERVIEW
    // =====================================================

    private void bindOverview(
            @NonNull AuditLogResponse auditLog
    ) {
        setText(
                R.id.txtAdminAuditLogDetailActionLabel,
                AdminAuditLogAdapter.getActionLabel(
                        auditLog.getAction()
                )
        );

        setText(
                R.id.txtAdminAuditLogDetailActionCode,
                auditLog.getAction()
        );

        setText(
                R.id.txtAdminAuditLogDetailCreatedAt,
                AdminAuditLogRemoteRepository
                        .formatDateTime(
                                auditLog.getCreatedAt()
                        )
        );

        ImageView entityIcon =
                findViewById(
                        R.id.imgAdminAuditLogDetailIcon
                );

        AdminAuditLogAdapter.bindEntityIcon(
                entityIcon,
                auditLog.getEntityType()
        );

        MaterialCardView roleCard =
                findViewById(
                        R.id.cardAdminAuditLogDetailActorRole
                );

        TextView roleText =
                text(
                        R.id.txtAdminAuditLogDetailActorRole
                );

        AdminAuditLogAdapter.bindRoleAppearance(
                roleCard,
                roleText,
                auditLog.getActorRole()
        );
    }

    // =====================================================
    // 6.2. ACTOR INFORMATION
    // =====================================================

    private void bindActorInformation(
            @NonNull AuditLogResponse auditLog
    ) {
        setText(
                R.id.txtAdminAuditLogDetailActorName,
                auditLog.getActorDisplayName()
        );

        setText(
                R.id.txtAdminAuditLogDetailActorUserId,
                auditLog.getActorUserId()
        );

        setText(
                R.id.txtAdminAuditLogDetailActorRoleLabel,
                AdminAuditLogAdapter.getFullRoleLabel(
                        auditLog.getActorRole()
                )
        );
    }

    // =====================================================
    // 6.3. ENTITY INFORMATION
    // =====================================================

    private void bindEntityInformation(
            @NonNull AuditLogResponse auditLog
    ) {
        setText(
                R.id.txtAdminAuditLogDetailEntityTypeLabel,
                auditLog.getEntityTypeLabel()
        );

        setText(
                R.id.txtAdminAuditLogDetailEntityTypeCode,
                auditLog.getEntityType()
        );

        setText(
                R.id.txtAdminAuditLogDetailEntityId,
                auditLog.getEntityId()
        );
    }

    // =====================================================
    // 6.4. BEFORE DATA AND AFTER DATA
    // =====================================================

    private void bindSnapshotData(
            @NonNull AuditLogResponse auditLog
    ) {
        bindSnapshot(
                auditLog.getBeforeData(),
                R.id.txtAdminAuditLogDetailBeforeDataState,
                R.id.txtAdminAuditLogDetailBeforeData
        );

        bindSnapshot(
                auditLog.getAfterData(),
                R.id.txtAdminAuditLogDetailAfterDataState,
                R.id.txtAdminAuditLogDetailAfterData
        );
    }

    private void bindSnapshot(
            @Nullable JsonElement snapshot,
            int stateViewId,
            int dataViewId
    ) {
        TextView stateText =
                text(stateViewId);

        TextView dataText =
                text(dataViewId);

        if (snapshot == null
                || snapshot.isJsonNull()) {

            stateText.setText(
                    "Không có dữ liệu."
            );

            stateText.setVisibility(View.VISIBLE);

            dataText.setText("");

            dataText.setVisibility(View.GONE);

            return;
        }

        if (!AdminAuditLogRemoteRepository
                .isValidSnapshot(snapshot)) {

            stateText.setText(
                    "Dữ liệu snapshot không hợp lệ."
            );

            stateText.setVisibility(View.VISIBLE);

            dataText.setText("");

            dataText.setVisibility(View.GONE);

            return;
        }

        String formattedSnapshot =
                AdminAuditLogRemoteRepository
                        .formatSnapshot(snapshot);

        stateText.setVisibility(View.GONE);

        dataText.setText(formattedSnapshot);

        dataText.setVisibility(View.VISIBLE);
    }

    // =====================================================
    // 6.5. TRACKING INFORMATION
    // =====================================================

    private void bindTrackingInformation(
            @NonNull AuditLogResponse auditLog
    ) {
        setText(
                R.id.txtAdminAuditLogDetailId,
                auditLog.getId()
        );

        setText(
                R.id.txtAdminAuditLogDetailRequestId,
                auditLog.getRequestId()
        );

        setText(
                R.id.txtAdminAuditLogDetailIpAddress,
                auditLog.getIpAddress()
        );
    }

    // =====================================================
    // 7. CONTENT STATE
    // =====================================================

    private void setContentState(
            @NonNull ContentState state
    ) {
        contentState = state;

        visible(
                R.id.scrollAdminAuditLogDetail,
                state == ContentState.CONTENT
        );

        visible(
                R.id.layoutAdminAuditLogDetailLoading,
                state == ContentState.LOADING
        );

        visible(
                R.id.layoutAdminAuditLogDetailError,
                state == ContentState.ERROR
        );

        visible(
                R.id.layoutAdminAuditLogDetailActions,
                state == ContentState.CONTENT
        );

        updateControls();
    }

    private void updateControls() {

        boolean canInteract =
                initialized
                        && screenActive
                        && !loading
                        && isActivityActive()
                        && hasValidAdminSession();

        view(R.id.btnAdminAuditLogDetailRefresh)
                .setEnabled(
                        canInteract
                                && contentState
                                == ContentState.CONTENT
                );

        view(R.id.btnAdminAuditLogDetailRetry)
                .setEnabled(
                        canInteract
                                && contentState
                                == ContentState.ERROR
                                && AdminAuditLogRemoteRepository
                                .isValidUuid(auditLogId)
                );
    }

    // =====================================================
    // 8. ERROR HANDLING
    // =====================================================

    private void handleLoadError(
            @Nullable String message
    ) {
        String errorMessage =
                display(
                        message,
                        "Không thể tải thông tin nhật ký. "
                                + "Vui lòng thử lại."
                );

        if ("Không tìm thấy nhật ký hoạt động."
                .equals(errorMessage)
                || "Audit log not found"
                .equalsIgnoreCase(errorMessage)) {

            showError(
                    "Không tìm thấy nhật ký",
                    errorMessage,
                    false
            );

            return;
        }

        if (errorMessage.equals(
                "Tài khoản không có quyền truy cập "
                        + "nhật ký hoạt động."
        )) {

            showError(
                    "Không có quyền truy cập",
                    errorMessage,
                    false
            );

            return;
        }

        if (errorMessage.equals(
                "Phiên đăng nhập không còn hợp lệ. "
                        + "Vui lòng đăng nhập lại."
        )) {

            showError(
                    "Phiên đăng nhập không hợp lệ",
                    errorMessage,
                    false
            );

            return;
        }

        showError(
                "Không thể tải nhật ký",
                errorMessage,
                true
        );
    }

    private void showError(
            @NonNull String title,
            @NonNull String message,
            boolean allowRetry
    ) {
        loading = false;

        clearDisplayedData();

        text(R.id.txtAdminAuditLogDetailErrorTitle)
                .setText(title);

        text(R.id.txtAdminAuditLogDetailErrorMessage)
                .setText(message);

        visible(
                R.id.btnAdminAuditLogDetailRetry,
                allowRetry
        );

        setContentState(ContentState.ERROR);
    }

    // =====================================================
    // 9. CLEAR DISPLAYED DATA
    // =====================================================

    private void clearDisplayedData() {

        int[] textIds = {

                R.id.txtAdminAuditLogDetailActionLabel,

                R.id.txtAdminAuditLogDetailActionCode,

                R.id.txtAdminAuditLogDetailCreatedAt,

                R.id.txtAdminAuditLogDetailActorRole,

                R.id.txtAdminAuditLogDetailActorName,

                R.id.txtAdminAuditLogDetailActorUserId,

                R.id.txtAdminAuditLogDetailActorRoleLabel,

                R.id.txtAdminAuditLogDetailEntityTypeLabel,

                R.id.txtAdminAuditLogDetailEntityTypeCode,

                R.id.txtAdminAuditLogDetailEntityId,

                R.id.txtAdminAuditLogDetailId,

                R.id.txtAdminAuditLogDetailRequestId,

                R.id.txtAdminAuditLogDetailIpAddress
        };

        for (int resourceId : textIds) {

            text(resourceId).setText(EMPTY_VALUE);
        }

        clearSnapshot(
                R.id.txtAdminAuditLogDetailBeforeDataState,
                R.id.txtAdminAuditLogDetailBeforeData
        );

        clearSnapshot(
                R.id.txtAdminAuditLogDetailAfterDataState,
                R.id.txtAdminAuditLogDetailAfterData
        );
    }

    private void clearSnapshot(
            int stateViewId,
            int dataViewId
    ) {
        text(stateViewId)
                .setText("Không có dữ liệu.");

        visible(stateViewId, true);

        text(dataViewId).setText("");

        visible(dataViewId, false);
    }

    // =====================================================
    // 10. SESSION SECURITY
    // =====================================================

    private boolean hasValidAdminSession() {

        return sessionManager != null

                && screenSession != null

                && screenSession.isAuthenticated()

                && SessionManager.ROLE_ADMIN.equals(
                screenSession.getUserRole()
        )

                && AdminAuditLogRemoteRepository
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

        ++requestVersion;

        loading = false;

        screenActive = false;

        if (initialized) {

            clearDisplayedData();

            setContentState(
                    ContentState.LOADING
            );
        }

        // Không đăng xuất một phiên tài khoản mới
        // chỉ vì Activity thuộc phiên cũ.
        if (sessionManager != null
                && sessionManager
                .hasAuthenticatedSession()) {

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
                && sessionManager
                .hasAuthenticatedSession()) {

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

    // =====================================================
    // 11. REQUEST LIFECYCLE VALIDATION
    // =====================================================

    private boolean canHandleResponse(
            int version
    ) {
        return initialized

                && screenActive

                && isActivityActive()

                && loading

                && version == requestVersion

                && ensureAdminSession();
    }

    private boolean isActivityActive() {

        return !isFinishing()

                && !isDestroyed()

                && !redirectingToLogin;
    }

    // =====================================================
    // 12. UI HELPERS
    // =====================================================

    @NonNull
    private String display(
            @Nullable String value,
            @NonNull String fallback
    ) {
        return AdminAuditLogAdapter.displayText(
                value,
                fallback
        );
    }

    private void setText(
            int resourceId,
            @Nullable String value
    ) {
        text(resourceId).setText(
                display(
                        value,
                        EMPTY_VALUE
                )
        );
    }

    private TextView text(
            int resourceId
    ) {
        return findViewById(resourceId);
    }

    private View view(
            int resourceId
    ) {
        return findViewById(resourceId);
    }

    private void visible(
            int resourceId,
            boolean visible
    ) {
        view(resourceId).setVisibility(
                visible
                        ? View.VISIBLE
                        : View.GONE
        );
    }

    private void showMessage(
            @NonNull String message
    ) {
        if (!isActivityActive()) {

            return;
        }

        Toast.makeText(
                this,
                message,
                Toast.LENGTH_SHORT
        ).show();
    }
}
