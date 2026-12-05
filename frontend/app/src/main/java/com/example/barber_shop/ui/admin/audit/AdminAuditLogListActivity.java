package com.example.barber_shop.ui.admin.audit;

import android.app.DatePickerDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.dto.response.AdminAuditLogPageResponse;
import com.example.barber_shop.data.repository.AdminAuditLogRemoteRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.text.NumberFormat;
import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.Locale;
import java.util.Objects;

public final class AdminAuditLogListActivity
        extends AppCompatActivity {

    public static final String EXTRA_AUDIT_LOG_ID =
            "extra_admin_audit_log_id";

    private static final String STATE_SESSION =
            "admin_audit_log_session";

    private static final String STATE_APPLIED_FILTERS =
            "admin_audit_log_applied_filters";

    private static final String STATE_DRAFT_FILTERS =
            "admin_audit_log_draft_filters";

    private static final String STATE_PAGE =
            "admin_audit_log_page";

    private static final String STATE_LIMIT =
            "admin_audit_log_limit";

    private static final String STATE_FILTER_PANEL =
            "admin_audit_log_filter_panel";

    private static final String[] ROLE_LABELS = {
            "Tất cả phân quyền",
            "Quản trị viên (ADMIN)",
            "Barber (BARBER)",
            "Khách hàng (CUSTOMER)"
    };

    private static final String[] ROLE_VALUES = {
            AdminAuditLogRemoteRepository.ROLE_ALL,
            AdminAuditLogRemoteRepository.ROLE_ADMIN,
            AdminAuditLogRemoteRepository.ROLE_BARBER,
            AdminAuditLogRemoteRepository.ROLE_CUSTOMER
    };

    private static final String[] PAGE_SIZE_LABELS = {
            "10",
            "20",
            "50",
            "100"
    };

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private SessionManager sessionManager;

    private SessionManager.SessionSnapshot screenSession;

    private AdminAuditLogAdapter auditLogAdapter;

    private RecyclerView recyclerAuditLogs;

    private MaterialAutoCompleteTextView actActorRole;

    private MaterialAutoCompleteTextView actEntityType;

    private MaterialAutoCompleteTextView actPageSize;

    private TextInputEditText edtActorUserId;

    private TextInputEditText edtAction;

    private TextInputEditText edtEntityId;

    private FilterValues appliedFilters =
            FilterValues.empty();

    private String draftRole =
            AdminAuditLogRemoteRepository.ROLE_ALL;

    private String draftFromDate;

    private String draftToDate;

    private long currentPage =
            AdminAuditLogRemoteRepository.DEFAULT_PAGE;

    private int pageSize =
            AdminAuditLogRemoteRepository.DEFAULT_LIMIT;

    @Nullable
    private AdminAuditLogPageResponse pageResponse;

    @Nullable
    private DatePickerDialog activeDatePicker;

    private boolean initialized = false;

    private boolean screenActive = false;

    private boolean loading = false;

    private boolean filterPanelOpen = false;

    private boolean bindingControls = false;

    private boolean navigationPending = false;

    private boolean redirectingToLogin = false;

    private int requestVersion = 0;

    private ContentState contentState =
            ContentState.LOADING;

    private enum ContentState {

        LOADING,
        CONTENT,
        EMPTY,
        ERROR
    }

    private static final class FilterValues {

        private final String actorUserId;

        private final String actorRole;

        private final String action;

        private final String entityType;

        private final String entityId;

        private final String from;

        private final String to;

        private FilterValues(
                @Nullable String actorUserId,
                @Nullable String actorRole,
                @Nullable String action,
                @Nullable String entityType,
                @Nullable String entityId,
                @Nullable String from,
                @Nullable String to
        ) {
            this.actorUserId = actorUserId;
            this.actorRole = actorRole;
            this.action = action;
            this.entityType = entityType;
            this.entityId = entityId;
            this.from = from;
            this.to = to;
        }

        private static FilterValues empty() {

            return new FilterValues(
                    null,
                    AdminAuditLogRemoteRepository.ROLE_ALL,
                    null,
                    null,
                    null,
                    null,
                    null
            );
        }

        private FilterValues normalized() {

            String role =
                    AdminAuditLogRemoteRepository
                            .normalizeRoleFilter(actorRole);

            return new FilterValues(
                    AdminAuditLogRemoteRepository
                            .normalizeOptionalId(actorUserId),
                    role == null
                            ? AdminAuditLogRemoteRepository.ROLE_ALL
                            : role,
                    AdminAuditLogRemoteRepository
                            .normalizeAction(action),
                    AdminAuditLogRemoteRepository
                            .normalizeEntityType(entityType),
                    AdminAuditLogRemoteRepository
                            .normalizeOptionalId(entityId),
                    AdminAuditLogRemoteRepository
                            .normalizeOptionalText(from),
                    AdminAuditLogRemoteRepository
                            .normalizeOptionalText(to)
            );
        }

        private boolean hasFilters() {

            return actorUserId != null
                    || AdminAuditLogRemoteRepository
                    .normalizeRoleFilter(actorRole) != null
                    || action != null
                    || entityType != null
                    || entityId != null
                    || from != null
                    || to != null;
        }

        private String[] toArray() {

            return new String[]{
                    actorUserId,
                    actorRole,
                    action,
                    entityType,
                    entityId,
                    from,
                    to
            };
        }

        private static FilterValues fromArray(
                @Nullable String[] values
        ) {
            if (values == null || values.length != 7) {

                return empty();
            }

            return new FilterValues(
                    values[0],
                    values[1],
                    values[2],
                    values[3],
                    values[4],
                    values[5],
                    values[6]
            );
        }
    }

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
                && savedInstanceState.containsKey(STATE_SESSION)
                && !Objects.equals(
                screenSession.getGeneration(),
                savedInstanceState.getString(STATE_SESSION)
        )) {

            finish();

            return;
        }

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_admin_audit_log_list
        );

        setupWindowInsets();

        initViews();

        setupRecyclerView();

        setupDropdowns();

        restoreState(savedInstanceState);

        setupListeners();

        setupBackHandler();

        initialized = true;

        renderFilterPanel();

        updateAppliedFiltersDescription();

        clearPagination();

        setContentState(
                ContentState.LOADING
        );

        updateControls();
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

        navigationPending = false;

        loadPage(
                currentPage,
                true
        );
    }

    @Override
    protected void onPause() {

        screenActive = false;

        loading = false;

        ++requestVersion;

        if (activeDatePicker != null) {

            activeDatePicker.dismiss();

            activeDatePicker = null;
        }

        if (initialized) {

            dismissDropdowns();

            pageResponse = null;

            auditLogAdapter
                    .setInteractionEnabled(false);

            auditLogAdapter.clearAuditLogs();

            clearPagination();

            setContentState(
                    ContentState.LOADING
            );

            updateControls();
        }

        super.onPause();
    }

    private void setupWindowInsets() {

        View root =
                view(R.id.adminAuditLogListRoot);

        int left = root.getPaddingLeft();

        int top = root.getPaddingTop();

        int right = root.getPaddingRight();

        int bottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (v, windowInsets) -> {

                    Insets bars =
                            windowInsets.getInsets(
                                    WindowInsetsCompat.Type.systemBars()
                            );

                    Insets ime =
                            windowInsets.getInsets(
                                    WindowInsetsCompat.Type.ime()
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

    private void initViews() {

        recyclerAuditLogs =
                findViewById(
                        R.id.recyclerAdminAuditLogs
                );

        actActorRole =
                findViewById(
                        R.id.actAdminAuditLogActorRole
                );

        actEntityType =
                findViewById(
                        R.id.actAdminAuditLogEntityType
                );

        actPageSize =
                findViewById(
                        R.id.actAdminAuditLogPageSize
                );

        edtActorUserId =
                findViewById(
                        R.id.edtAdminAuditLogActorUserId
                );

        edtAction =
                findViewById(
                        R.id.edtAdminAuditLogAction
                );

        edtEntityId =
                findViewById(
                        R.id.edtAdminAuditLogEntityId
                );

        int[] stateManagedViews = {
                R.id.actAdminAuditLogActorRole,
                R.id.actAdminAuditLogEntityType,
                R.id.actAdminAuditLogPageSize,
                R.id.edtAdminAuditLogActorUserId,
                R.id.edtAdminAuditLogAction,
                R.id.edtAdminAuditLogEntityId,
                R.id.tilAdminAuditLogActorRole,
                R.id.tilAdminAuditLogActorUserId,
                R.id.tilAdminAuditLogAction,
                R.id.tilAdminAuditLogEntityType,
                R.id.tilAdminAuditLogEntityId,
                R.id.tilAdminAuditLogPageSize
        };

        for (int id : stateManagedViews) {

            view(id).setSaveEnabled(false);
        }
    }

    private void setupRecyclerView() {

        auditLogAdapter =
                new AdminAuditLogAdapter(
                        auditLog -> openAuditLogDetail(
                                auditLog.getId()
                        )
                );

        recyclerAuditLogs.setLayoutManager(
                new LinearLayoutManager(this)
        );

        recyclerAuditLogs.setHasFixedSize(false);

        recyclerAuditLogs.setAdapter(
                auditLogAdapter
        );

        auditLogAdapter
                .setInteractionEnabled(false);
    }

    private void setupDropdowns() {

        ArrayAdapter<String> roleAdapter =
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_dropdown_item_1line,
                        ROLE_LABELS
                );

        ArrayAdapter<String> entityAdapter =
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_dropdown_item_1line,
                        AdminAuditLogRemoteRepository.KNOWN_ENTITY_TYPES
                );

        ArrayAdapter<String> pageSizeAdapter =
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_dropdown_item_1line,
                        PAGE_SIZE_LABELS
                );

        actActorRole.setAdapter(
                roleAdapter
        );

        actEntityType.setAdapter(
                entityAdapter
        );

        actPageSize.setAdapter(
                pageSizeAdapter
        );

        actActorRole.setKeyListener(null);

        actPageSize.setKeyListener(null);

        actEntityType.setThreshold(1);

        actActorRole.setOnClickListener(
                v -> {

                    if (canEditFilters()) {

                        actActorRole.showDropDown();
                    }
                }
        );

        actEntityType.setOnClickListener(
                v -> {

                    if (canEditFilters()) {

                        actEntityType.showDropDown();
                    }
                }
        );

        actPageSize.setOnClickListener(
                v -> {

                    if (canUseListControls()) {

                        actPageSize.showDropDown();
                    }
                }
        );

        actActorRole.setOnItemClickListener(
                (parent, selectedView, position, id) -> {

                    if (bindingControls
                            || !canEditFilters()) {

                        return;
                    }

                    Object selected =
                            parent.getItemAtPosition(position);

                    String label =
                            String.valueOf(selected);

                    for (int index = 0;
                         index < ROLE_LABELS.length;
                         index++) {

                        if (ROLE_LABELS[index].equals(label)) {

                            draftRole =
                                    ROLE_VALUES[index];

                            inputLayout(
                                    R.id.tilAdminAuditLogActorRole
                            ).setError(null);

                            break;
                        }
                    }
                }
        );

        actPageSize.setOnItemClickListener(
                (parent, selectedView, position, id) -> {

                    if (bindingControls
                            || !canUseListControls()) {

                        return;
                    }

                    Object selected =
                            parent.getItemAtPosition(position);

                    try {

                        changePageSize(
                                Integer.parseInt(
                                        String.valueOf(selected)
                                )
                        );

                    } catch (NumberFormatException exception) {

                        bindPageSize();

                        showMessage(
                                "Số bản ghi mỗi trang không hợp lệ."
                        );
                    }
                }
        );
    }

    private void setupListeners() {

        MaterialToolbar toolbar =
                findViewById(
                        R.id.toolbarAdminAuditLogList
                );

        toolbar.setNavigationOnClickListener(
                v -> handleBack()
        );

        view(R.id.btnAdminAuditLogToggleFilters)
                .setOnClickListener(
                        v -> openFilterPanel()
                );

        view(R.id.btnAdminAuditLogCloseFilters)
                .setOnClickListener(
                        v -> closeFilterPanel()
                );

        view(R.id.btnAdminAuditLogClearDraftFilters)
                .setOnClickListener(
                        v -> clearDraftFilters()
                );

        view(R.id.btnAdminAuditLogApplyFilters)
                .setOnClickListener(
                        v -> applyFilters()
                );

        view(R.id.btnAdminAuditLogResetFilters)
                .setOnClickListener(
                        v -> resetAppliedFilters()
                );

        view(R.id.btnAdminAuditLogEmptyReset)
                .setOnClickListener(
                        v -> resetAppliedFilters()
                );

        view(R.id.btnAdminAuditLogRefresh)
                .setOnClickListener(
                        v -> refreshCurrentPage()
                );

        view(R.id.btnAdminAuditLogRetry)
                .setOnClickListener(
                        v -> refreshCurrentPage()
                );

        view(R.id.btnAdminAuditLogFromDate)
                .setOnClickListener(
                        v -> showDatePicker(true)
                );

        view(R.id.btnAdminAuditLogToDate)
                .setOnClickListener(
                        v -> showDatePicker(false)
                );

        view(R.id.btnAdminAuditLogClearFromDate)
                .setOnClickListener(
                        v -> clearSelectedDate(true)
                );

        view(R.id.btnAdminAuditLogClearToDate)
                .setOnClickListener(
                        v -> clearSelectedDate(false)
                );

        view(R.id.btnAdminAuditLogPreviousPage)
                .setOnClickListener(
                        v -> previousPage()
                );

        view(R.id.btnAdminAuditLogNextPage)
                .setOnClickListener(
                        v -> nextPage()
                );
    }

    private void setupBackHandler() {

        getOnBackPressedDispatcher()
                .addCallback(
                        this,
                        new OnBackPressedCallback(true) {

                            @Override
                            public void handleOnBackPressed() {

                                handleBack();
                            }
                        }
                );
    }

    private void handleBack() {

        if (filterPanelOpen) {

            closeFilterPanel();

        } else {

            finish();
        }
    }

    private void openFilterPanel() {

        if (!canUseListControls()
                || !ensureAdminSession()) {

            return;
        }

        bindDraftFilters(
                appliedFilters
        );

        clearFilterErrors();

        filterPanelOpen = true;

        renderFilterPanel();

        view(R.id.scrollAdminAuditLogFilters)
                .scrollTo(0, 0);

        updateControls();
    }

    private void closeFilterPanel() {

        if (!initialized
                || !filterPanelOpen) {

            return;
        }

        if (activeDatePicker != null) {

            activeDatePicker.dismiss();

            activeDatePicker = null;
        }

        hideKeyboard();

        dismissDropdowns();

        clearInputFocus();

        bindDraftFilters(
                appliedFilters
        );

        clearFilterErrors();

        filterPanelOpen = false;

        renderFilterPanel();

        updateControls();
    }

    private void renderFilterPanel() {

        visible(
                R.id.layoutAdminAuditLogFilterPanel,
                filterPanelOpen
        );

        visible(
                R.id.layoutAdminAuditLogListPanel,
                !filterPanelOpen
        );
    }

    private void bindDraftFilters(
            @NonNull FilterValues filters
    ) {
        bindingControls = true;

        edtActorUserId.setText(
                safeText(filters.actorUserId)
        );

        edtAction.setText(
                safeText(filters.action)
        );

        actEntityType.setText(
                safeText(filters.entityType),
                false
        );

        edtEntityId.setText(
                safeText(filters.entityId)
        );

        draftRole =
                normalizeRole(filters.actorRole);

        draftFromDate =
                filters.from;

        draftToDate =
                filters.to;

        actActorRole.setText(
                getRoleLabel(draftRole),
                false
        );

        bindDateControls();

        bindingControls = false;
    }

    @NonNull
    private FilterValues readDraftFilters() {

        return new FilterValues(
                readText(edtActorUserId),
                draftRole,
                readText(edtAction),
                readText(actEntityType),
                readText(edtEntityId),
                draftFromDate,
                draftToDate
        );
    }

    private void clearDraftFilters() {

        if (!canEditFilters()
                || !ensureAdminSession()) {

            return;
        }

        hideKeyboard();

        dismissDropdowns();

        clearInputFocus();

        bindDraftFilters(
                FilterValues.empty()
        );

        clearFilterErrors();
    }

    private void resetAppliedFilters() {

        if (!canUseListControls()
                || !ensureAdminSession()) {

            return;
        }

        appliedFilters =
                FilterValues.empty();

        bindDraftFilters(
                appliedFilters
        );

        clearFilterErrors();

        updateAppliedFiltersDescription();

        loadPage(
                1L,
                true
        );
    }

    private void applyFilters() {

        if (!canEditFilters()
                || !ensureAdminSession()) {

            return;
        }

        FilterValues candidate =
                readDraftFilters().normalized();

        if (!validateDraftFilters(candidate)) {

            return;
        }

        appliedFilters = candidate;

        hideKeyboard();

        dismissDropdowns();

        clearInputFocus();

        bindDraftFilters(
                appliedFilters
        );

        filterPanelOpen = false;

        renderFilterPanel();

        updateAppliedFiltersDescription();

        loadPage(
                1L,
                true
        );
    }

    private boolean validateDraftFilters(
            @NonNull FilterValues filters
    ) {
        clearFilterErrors();

        boolean valid = true;

        if (filters.actorUserId != null
                && !AdminAuditLogRemoteRepository
                .isValidUuid(filters.actorUserId)) {

            inputLayout(
                    R.id.tilAdminAuditLogActorUserId
            ).setError(
                    "UUID người thực hiện không hợp lệ."
            );

            valid = false;
        }

        if (!AdminAuditLogRemoteRepository
                .ROLE_ALL.equals(filters.actorRole)
                && !AdminAuditLogRemoteRepository
                .isValidRole(filters.actorRole)) {

            inputLayout(
                    R.id.tilAdminAuditLogActorRole
            ).setError(
                    "Phân quyền không hợp lệ."
            );

            valid = false;
        }

        if (filters.action != null
                && !AdminAuditLogRemoteRepository
                .isValidAction(filters.action)) {

            inputLayout(
                    R.id.tilAdminAuditLogAction
            ).setError(
                    "Mã action không hợp lệ, tối đa 80 ký tự."
            );

            valid = false;
        }

        if (filters.entityType != null
                && !AdminAuditLogRemoteRepository
                .isValidEntityType(filters.entityType)) {

            inputLayout(
                    R.id.tilAdminAuditLogEntityType
            ).setError(
                    "Mã đối tượng không hợp lệ, tối đa 80 ký tự."
            );

            valid = false;
        }

        if (filters.entityId != null
                && !AdminAuditLogRemoteRepository
                .isValidUuid(filters.entityId)) {

            inputLayout(
                    R.id.tilAdminAuditLogEntityId
            ).setError(
                    "UUID đối tượng không hợp lệ."
            );

            valid = false;
        }

        if (filters.from != null
                && !AdminAuditLogRemoteRepository
                .isValidDate(filters.from)) {

            showFieldError(
                    R.id.txtAdminAuditLogFromDateError,
                    "Ngày bắt đầu không hợp lệ."
            );

            valid = false;
        }

        if (filters.to != null
                && !AdminAuditLogRemoteRepository
                .isValidDate(filters.to)) {

            showFieldError(
                    R.id.txtAdminAuditLogToDateError,
                    "Ngày kết thúc không hợp lệ."
            );

            valid = false;
        }

        if (AdminAuditLogRemoteRepository
                .isValidDate(filters.from)
                && AdminAuditLogRemoteRepository
                .isValidDate(filters.to)
                && filters.from.compareTo(filters.to) > 0) {

            showFieldError(
                    R.id.txtAdminAuditLogDateRangeError,
                    "Ngày kết thúc không được trước ngày bắt đầu."
            );

            valid = false;
        }

        if (!valid) {

            showFieldError(
                    R.id.txtAdminAuditLogFilterError,
                    "Vui lòng kiểm tra các bộ lọc chưa hợp lệ."
            );

            return false;
        }

        String validationError =
                AdminAuditLogRemoteRepository.validateFilters(
                        filters.actorUserId,
                        filters.actorRole,
                        filters.action,
                        filters.entityType,
                        filters.entityId,
                        filters.from,
                        filters.to,
                        1L,
                        pageSize
                );

        if (validationError != null) {

            showFieldError(
                    R.id.txtAdminAuditLogFilterError,
                    validationError
            );

            return false;
        }

        return true;
    }

    private void clearFilterErrors() {

        int[] inputLayouts = {
                R.id.tilAdminAuditLogActorRole,
                R.id.tilAdminAuditLogActorUserId,
                R.id.tilAdminAuditLogAction,
                R.id.tilAdminAuditLogEntityType,
                R.id.tilAdminAuditLogEntityId
        };

        for (int id : inputLayouts) {

            inputLayout(id).setError(null);
        }

        clearDateErrors();

        showFieldError(
                R.id.txtAdminAuditLogFilterError,
                null
        );
    }

    private void clearDateErrors() {

        showFieldError(
                R.id.txtAdminAuditLogFromDateError,
                null
        );

        showFieldError(
                R.id.txtAdminAuditLogToDateError,
                null
        );

        showFieldError(
                R.id.txtAdminAuditLogDateRangeError,
                null
        );
    }

    private void showFieldError(
            int id,
            @Nullable String message
    ) {
        text(id).setText(
                message == null ? "" : message
        );

        visible(
                id,
                message != null
                        && !message.isEmpty()
        );
    }

    private void bindDateControls() {

        text(R.id.btnAdminAuditLogFromDate)
                .setText(
                        AdminAuditLogRemoteRepository
                                .isValidDate(draftFromDate)
                                ? AdminAuditLogRemoteRepository
                                .formatDate(draftFromDate)
                                : "Chọn ngày bắt đầu"
                );

        text(R.id.btnAdminAuditLogToDate)
                .setText(
                        AdminAuditLogRemoteRepository
                                .isValidDate(draftToDate)
                                ? AdminAuditLogRemoteRepository
                                .formatDate(draftToDate)
                                : "Chọn ngày kết thúc"
                );

        visible(
                R.id.btnAdminAuditLogClearFromDate,
                draftFromDate != null
        );

        visible(
                R.id.btnAdminAuditLogClearToDate,
                draftToDate != null
        );
    }

    private void showDatePicker(
            boolean selectingFrom
    ) {
        if (!canEditFilters()
                || !ensureAdminSession()
                || isDatePickerShowing()) {

            return;
        }

        hideKeyboard();

        dismissDropdowns();

        String selected =
                selectingFrom
                        ? draftFromDate
                        : draftToDate;

        if (!AdminAuditLogRemoteRepository
                .isValidDate(selected)) {

            String otherDate =
                    selectingFrom
                            ? draftToDate
                            : draftFromDate;

            selected =
                    AdminAuditLogRemoteRepository
                            .isValidDate(otherDate)
                            ? otherDate
                            : AdminAuditLogRemoteRepository
                            .getTodayInVietnam();
        }

        int year =
                Integer.parseInt(
                        selected.substring(0, 4)
                );

        int month =
                Integer.parseInt(
                        selected.substring(5, 7)
                ) - 1;

        int day =
                Integer.parseInt(
                        selected.substring(8, 10)
                );

        DatePickerDialog dialog =
                new DatePickerDialog(
                        this,
                        (picker, selectedYear, selectedMonth, selectedDay) -> {

                            if (!initialized
                                    || !screenActive
                                    || !filterPanelOpen
                                    || loading
                                    || !isActivityActive()
                                    || !ensureAdminSession()) {

                                return;
                            }

                            String date =
                                    String.format(
                                            Locale.US,
                                            "%04d-%02d-%02d",
                                            selectedYear,
                                            selectedMonth + 1,
                                            selectedDay
                                    );

                            if (!AdminAuditLogRemoteRepository
                                    .isValidDate(date)) {

                                showMessage(
                                        "Ngày được chọn không hợp lệ."
                                );

                                return;
                            }

                            if (selectingFrom) {

                                draftFromDate = date;

                            } else {

                                draftToDate = date;
                            }

                            clearDateErrors();

                            bindDateControls();

                            showFieldError(
                                    R.id.txtAdminAuditLogFilterError,
                                    null
                            );
                        },
                        year,
                        month,
                        day
                );

        dialog.setTitle(
                selectingFrom
                        ? "Chọn ngày bắt đầu"
                        : "Chọn ngày kết thúc"
        );

        Calendar minimum =
                new GregorianCalendar();

        minimum.clear();

        minimum.set(
                1,
                Calendar.JANUARY,
                1
        );

        Calendar maximum =
                new GregorianCalendar();

        maximum.clear();

        maximum.set(
                9999,
                Calendar.DECEMBER,
                31
        );

        dialog.getDatePicker().setMinDate(
                minimum.getTimeInMillis()
        );

        dialog.getDatePicker().setMaxDate(
                maximum.getTimeInMillis()
        );

        dialog.getDatePicker().updateDate(
                year,
                month,
                day
        );

        activeDatePicker = dialog;

        dialog.setOnDismissListener(
                dismissed -> {

                    if (activeDatePicker == dialog) {

                        activeDatePicker = null;
                    }

                    if (initialized
                            && isActivityActive()) {

                        updateControls();
                    }
                }
        );

        dialog.show();

        updateControls();
    }

    private void clearSelectedDate(
            boolean clearingFrom
    ) {
        if (!canEditFilters()
                || !ensureAdminSession()) {

            return;
        }

        if (clearingFrom) {

            draftFromDate = null;

        } else {

            draftToDate = null;
        }

        bindDateControls();

        clearDateErrors();

        showFieldError(
                R.id.txtAdminAuditLogFilterError,
                null
        );

        updateControls();
    }

    private boolean isDatePickerShowing() {

        return activeDatePicker != null
                && activeDatePicker.isShowing();
    }

    private void updateAppliedFiltersDescription() {

        StringBuilder description =
                new StringBuilder();

        if (appliedFilters.actorUserId != null) {

            appendDescription(
                    description,
                    "Người thực hiện: "
                            + appliedFilters.actorUserId
            );
        }

        if (AdminAuditLogRemoteRepository
                .normalizeRoleFilter(
                        appliedFilters.actorRole
                ) != null) {

            appendDescription(
                    description,
                    getRoleLabel(
                            appliedFilters.actorRole
                    )
            );
        }

        if (appliedFilters.action != null) {

            appendDescription(
                    description,
                    "Hành động: "
                            + appliedFilters.action
            );
        }

        if (appliedFilters.entityType != null) {

            appendDescription(
                    description,
                    AdminAuditLogRemoteRepository
                            .getEntityTypeLabel(
                                    appliedFilters.entityType
                            )
            );
        }

        if (appliedFilters.entityId != null) {

            appendDescription(
                    description,
                    "Đối tượng: "
                            + appliedFilters.entityId
            );
        }

        if (appliedFilters.from != null) {

            appendDescription(
                    description,
                    "Từ "
                            + AdminAuditLogRemoteRepository
                            .formatDate(
                                    appliedFilters.from
                            )
            );
        }

        if (appliedFilters.to != null) {

            appendDescription(
                    description,
                    "Đến "
                            + AdminAuditLogRemoteRepository
                            .formatDate(
                                    appliedFilters.to
                            )
            );
        }

        boolean hasFilters =
                description.length() > 0;

        text(R.id.txtAdminAuditLogAppliedFilters)
                .setText(
                        hasFilters
                                ? "Đang lọc: " + description
                                : ""
                );

        visible(
                R.id.txtAdminAuditLogAppliedFilters,
                hasFilters
        );

        visible(
                R.id.btnAdminAuditLogResetFilters,
                hasFilters
        );
    }

    private static void appendDescription(
            @NonNull StringBuilder builder,
            @NonNull String value
    ) {
        if (builder.length() > 0) {

            builder.append(" · ");
        }

        builder.append(value);
    }

    private void bindPageSize() {

        boolean previousBinding =
                bindingControls;

        bindingControls = true;

        actPageSize.setText(
                String.valueOf(pageSize),
                false
        );

        bindingControls =
                previousBinding;
    }

    private static boolean isSupportedPageSize(
            int limit
    ) {
        return limit == 10
                || limit == 20
                || limit == 50
                || limit == 100;
    }

    private void changePageSize(
            int newSize
    ) {
        if (!canUseListControls()
                || !ensureAdminSession()) {

            return;
        }

        if (!isSupportedPageSize(newSize)) {

            bindPageSize();

            showMessage(
                    "Số bản ghi mỗi trang không hợp lệ."
            );

            return;
        }

        if (pageSize == newSize) {

            return;
        }

        pageSize = newSize;

        bindPageSize();

        loadPage(
                1L,
                true
        );
    }

    private void previousPage() {

        if (!canUseListControls()
                || pageResponse == null
                || !pageResponse.hasPreviousPage()
                || !ensureAdminSession()) {

            return;
        }

        loadPage(
                currentPage - 1L,
                true
        );
    }

    private void nextPage() {

        if (!canUseListControls()
                || pageResponse == null
                || !canGoToNextPage(pageResponse)
                || !ensureAdminSession()) {

            return;
        }

        loadPage(
                currentPage + 1L,
                true
        );
    }

    private boolean canGoToNextPage(
            @NonNull AdminAuditLogPageResponse response
    ) {
        if (currentPage
                >= AdminAuditLogRemoteRepository.MAX_SAFE_INTEGER) {

            return false;
        }

        long nextPage =
                currentPage + 1L;

        if (AdminAuditLogRemoteRepository
                .validatePagination(
                        nextPage,
                        pageSize
                ) != null) {

            return false;
        }

        return response.hasNextPage()
                || (!response.hasConsistentItemCount()
                && response.getItems().size() == pageSize);
    }

    private void refreshCurrentPage() {

        if (!canUseListControls()
                || !ensureAdminSession()) {

            return;
        }

        loadPage(
                currentPage,
                true
        );
    }

    private void loadPage(
            long requestedPage,
            boolean allowPageCorrection
    ) {
        if (!initialized
                || !screenActive
                || !isActivityActive()
                || loading
                || navigationPending
                || !ensureAdminSession()) {

            return;
        }

        final FilterValues filters =
                appliedFilters;

        final int requestedLimit =
                pageSize;

        String validationError =
                AdminAuditLogRemoteRepository.validateFilters(
                        filters.actorUserId,
                        filters.actorRole,
                        filters.action,
                        filters.entityType,
                        filters.entityId,
                        filters.from,
                        filters.to,
                        requestedPage,
                        requestedLimit
                );

        if (validationError != null) {

            showMessage(validationError);

            updateControls();

            return;
        }

        loading = true;

        currentPage = requestedPage;

        pageResponse = null;

        final int version =
                ++requestVersion;

        auditLogAdapter
                .setInteractionEnabled(false);

        clearPagination();

        setContentState(
                ContentState.LOADING
        );

        text(R.id.txtAdminAuditLogLoadingMessage)
                .setText(
                        "Đang tải nhật ký trang "
                                + formatNumber(requestedPage)
                                + "..."
                );

        text(R.id.txtAdminAuditLogResultCount)
                .setText(
                        "Đang tải danh sách..."
                );

        updateAppliedFiltersDescription();

        updateControls();

        try {

            AdminAuditLogRemoteRepository.getAuditLogs(
                    getApplicationContext(),
                    filters.actorUserId,
                    filters.actorRole,
                    filters.action,
                    filters.entityType,
                    filters.entityId,
                    filters.from,
                    filters.to,
                    requestedPage,
                    requestedLimit,
                    new AdminAuditLogRemoteRepository
                            .ResultCallback<AdminAuditLogPageResponse>() {

                        @Override
                        public void onSuccess(
                                @NonNull AdminAuditLogPageResponse data
                        ) {
                            runOnUiThread(
                                    () -> handleLoadSuccess(
                                            version,
                                            requestedPage,
                                            requestedLimit,
                                            allowPageCorrection,
                                            data
                                    )
                            );
                        }

                        @Override
                        public void onError(
                                @NonNull String message
                        ) {
                            runOnUiThread(
                                    () -> handleLoadError(
                                            version,
                                            message
                                    )
                            );
                        }
                    }
            );

        } catch (RuntimeException exception) {

            handleLoadError(
                    version,
                    "Không thể khởi tạo yêu cầu tải nhật ký."
            );
        }
    }

    private void handleLoadSuccess(
            int version,
            long requestedPage,
            int requestedLimit,
            boolean allowPageCorrection,
            @NonNull AdminAuditLogPageResponse response
    ) {
        if (!canHandleResponse(version)) {

            return;
        }

        if (!AdminAuditLogRemoteRepository
                .isValidAuditLogPage(response)
                || !response.matchesPagination(
                requestedPage,
                requestedLimit
        )) {

            handleLoadError(
                    version,
                    "Dữ liệu phân trang từ Backend không hợp lệ."
            );

            return;
        }

        if (allowPageCorrection
                && response.isOutOfRange()
                && response.isEmpty()) {

            long correctedPage =
                    Math.max(
                            1L,
                            response.getTotalPages()
                    );

            if (correctedPage < requestedPage) {

                loading = false;

                loadPage(
                        correctedPage,
                        false
                );

                return;
            }
        }

        try {

            auditLogAdapter.updateAuditLogs(
                    response.getItems(),
                    () -> {

                        if (!canHandleResponse(version)) {

                            return;
                        }

                        loading = false;

                        pageResponse = response;

                        currentPage =
                                response.getPage();

                        pageSize =
                                response.getLimit();

                        bindPageSize();

                        updatePagination(response);

                        if (response.isEmpty()) {

                            showEmptyState(response);

                        } else {

                            setContentState(
                                    ContentState.CONTENT
                            );

                            recyclerAuditLogs
                                    .scrollToPosition(0);
                        }

                        updateControls();
                    }
            );

        } catch (RuntimeException exception) {

            handleLoadError(
                    version,
                    "Không thể hiển thị danh sách nhật ký."
            );
        }
    }

    private void handleLoadError(
            int version,
            @Nullable String message
    ) {
        if (!canHandleResponse(version)) {

            return;
        }

        loading = false;

        ++requestVersion;

        pageResponse = null;

        auditLogAdapter
                .setInteractionEnabled(false);

        auditLogAdapter.clearAuditLogs();

        clearPagination();

        text(R.id.txtAdminAuditLogResultCount)
                .setText(
                        "Không thể tải danh sách"
                );

        text(R.id.txtAdminAuditLogErrorMessage)
                .setText(
                        AdminAuditLogAdapter.displayText(
                                message,
                                "Không thể tải dữ liệu nhật ký hoạt động."
                        )
                );

        setContentState(
                ContentState.ERROR
        );

        updateControls();
    }

    private void updatePagination(
            @NonNull AdminAuditLogPageResponse response
    ) {
        long total =
                response.getTotal();

        long totalPages =
                response.getTotalPages();

        long page =
                response.getPage();

        int itemCount =
                response.getItems().size();

        boolean consistent =
                response.hasConsistentItemCount();

        boolean outOfRange =
                response.isOutOfRange();

        text(R.id.txtAdminAuditLogTotalCount)
                .setText(
                        formatNumber(total)
                );

        String pageIndicator;

        if (outOfRange) {

            pageIndicator =
                    "Trang "
                            + formatNumber(page)
                            + " · Tổng trang tạm tính: "
                            + formatNumber(totalPages);

        } else if (totalPages == 0 && itemCount == 0) {

            pageIndicator =
                    "Trang 0/0";

        } else if (totalPages == 0) {

            pageIndicator =
                    "Trang "
                            + formatNumber(page)
                            + " · Đang có chênh lệch dữ liệu";

        } else {

            pageIndicator =
                    "Trang "
                            + formatNumber(page)
                            + "/"
                            + formatNumber(totalPages);
        }

        text(R.id.txtAdminAuditLogPageIndicator)
                .setText(pageIndicator);

        String resultCount;

        String range;

        if (!consistent) {

            resultCount =
                    "Nhận được "
                            + formatNumber(itemCount)
                            + " nhật ký";

            range =
                    formatNumber(itemCount)
                            + " bản ghi trên trang";

        } else if (itemCount == 0) {

            resultCount =
                    total == 0
                            ? "Không có nhật ký"
                            : "Không có nhật ký trên trang này";

            range =
                    "0 / "
                            + formatNumber(total);

        } else {

            range =
                    formatNumber(
                            response.getFirstItemPosition()
                    )
                            + " - "
                            + formatNumber(
                            response.getLastItemPosition()
                    )
                            + " / "
                            + formatNumber(total);

            resultCount =
                    "Hiển thị "
                            + range
                            + " nhật ký";
        }

        text(R.id.txtAdminAuditLogResultCount)
                .setText(resultCount);

        text(R.id.txtAdminAuditLogPageRange)
                .setText(range);

        String warning = null;

        if (outOfRange) {

            warning =
                    "Trang hiện tại đã vượt phạm vi dữ liệu "
                            + "được Backend thống kê. "
                            + "Hãy làm mới hoặc quay về trang trước.";

        } else if (!consistent) {

            warning =
                    "Số lượng nhật ký có thể đã thay đổi "
                            + "trong quá trình truy vấn. "
                            + "Tổng số bản ghi chỉ là số liệu "
                            + "tại thời điểm đếm. "
                            + "Hãy làm mới để cập nhật.";
        }

        showFieldError(
                R.id.txtAdminAuditLogPaginationWarning,
                warning
        );
    }

    private void clearPagination() {

        text(R.id.txtAdminAuditLogTotalCount)
                .setText("—");

        text(R.id.txtAdminAuditLogPageIndicator)
                .setText("Trang —/—");

        text(R.id.txtAdminAuditLogPageRange)
                .setText("—");

        showFieldError(
                R.id.txtAdminAuditLogPaginationWarning,
                null
        );
    }

    private void showEmptyState(
            @NonNull AdminAuditLogPageResponse response
    ) {
        boolean hasFilters =
                appliedFilters.hasFilters();

        String title;

        String message;

        if (response.isOutOfRange()
                || response.getTotal() > 0) {

            title =
                    "Không có nhật ký trên trang này";

            message =
                    "Danh sách có thể vừa thay đổi. "
                            + "Hãy làm mới hoặc quay về trang trước.";

        } else if (hasFilters) {

            title =
                    "Không tìm thấy nhật ký";

            message =
                    "Không có nhật ký phù hợp "
                            + "với các điều kiện lọc hiện tại.";

        } else {

            title =
                    "Chưa có nhật ký hoạt động";

            message =
                    "Hệ thống chưa trả về nhật ký nào.";
        }

        text(R.id.txtAdminAuditLogEmptyTitle)
                .setText(title);

        text(R.id.txtAdminAuditLogEmptyMessage)
                .setText(message);

        visible(
                R.id.btnAdminAuditLogEmptyReset,
                hasFilters
        );

        setContentState(
                ContentState.EMPTY
        );
    }

    private void setContentState(
            @NonNull ContentState state
    ) {
        contentState = state;

        visible(
                R.id.recyclerAdminAuditLogs,
                state == ContentState.CONTENT
        );

        visible(
                R.id.layoutAdminAuditLogLoading,
                state == ContentState.LOADING
        );

        visible(
                R.id.layoutAdminAuditLogEmpty,
                state == ContentState.EMPTY
        );

        visible(
                R.id.layoutAdminAuditLogError,
                state == ContentState.ERROR
        );

        visible(
                R.id.progressAdminAuditLogHeader,
                state == ContentState.LOADING
        );
    }

    private void updateControls() {

        if (!initialized) {

            return;
        }

        boolean listEnabled =
                canUseListControls();

        boolean filtersEnabled =
                canEditFilters();

        int[] listControls = {
                R.id.btnAdminAuditLogToggleFilters,
                R.id.btnAdminAuditLogResetFilters,
                R.id.btnAdminAuditLogRefresh,
                R.id.btnAdminAuditLogRetry,
                R.id.btnAdminAuditLogEmptyReset,
                R.id.tilAdminAuditLogPageSize,
                R.id.actAdminAuditLogPageSize
        };

        for (int id : listControls) {

            view(id).setEnabled(listEnabled);
        }

        int[] filterControls = {
                R.id.tilAdminAuditLogActorRole,
                R.id.actAdminAuditLogActorRole,
                R.id.tilAdminAuditLogActorUserId,
                R.id.edtAdminAuditLogActorUserId,
                R.id.tilAdminAuditLogAction,
                R.id.edtAdminAuditLogAction,
                R.id.tilAdminAuditLogEntityType,
                R.id.actAdminAuditLogEntityType,
                R.id.tilAdminAuditLogEntityId,
                R.id.edtAdminAuditLogEntityId,
                R.id.btnAdminAuditLogFromDate,
                R.id.btnAdminAuditLogToDate,
                R.id.btnAdminAuditLogClearFromDate,
                R.id.btnAdminAuditLogClearToDate,
                R.id.btnAdminAuditLogClearDraftFilters,
                R.id.btnAdminAuditLogApplyFilters
        };

        for (int id : filterControls) {

            view(id).setEnabled(filtersEnabled);
        }

        view(R.id.btnAdminAuditLogCloseFilters)
                .setEnabled(
                        screenActive
                                && filterPanelOpen
                                && !isDatePickerShowing()
                );

        boolean previousEnabled =
                listEnabled
                        && pageResponse != null
                        && pageResponse.hasPreviousPage();

        boolean nextEnabled =
                listEnabled
                        && pageResponse != null
                        && canGoToNextPage(pageResponse);

        view(R.id.btnAdminAuditLogPreviousPage)
                .setEnabled(previousEnabled);

        view(R.id.btnAdminAuditLogNextPage)
                .setEnabled(nextEnabled);

        auditLogAdapter.setInteractionEnabled(
                listEnabled
                        && contentState
                        == ContentState.CONTENT
                        && pageResponse != null
        );
    }

    private void openAuditLogDetail(
            @Nullable String auditLogId
    ) {
        if (!canUseListControls()
                || contentState != ContentState.CONTENT
                || !ensureAdminSession()) {

            return;
        }

        if (!AdminAuditLogRemoteRepository
                .isValidUuid(auditLogId)) {

            showMessage(
                    "Mã nhật ký hoạt động không hợp lệ."
            );

            return;
        }

        Intent intent = new Intent();

        intent.setClassName(
                this,
                getPackageName()
                        + ".ui.admin.audit."
                        + "AdminAuditLogDetailActivity"
        );

        intent.putExtra(
                EXTRA_AUDIT_LOG_ID,
                AdminAuditLogRemoteRepository
                        .normalizeId(auditLogId)
        );

        navigationPending = true;

        updateControls();

        try {

            startActivity(intent);

        } catch (ActivityNotFoundException
                 | SecurityException exception) {

            navigationPending = false;

            updateControls();

            showMessage(
                    "Màn hình chi tiết chưa được đăng ký "
                            + "hoặc chưa sẵn sàng."
            );
        }
    }

    private boolean canUseListControls() {

        return initialized
                && screenActive
                && isActivityActive()
                && hasValidAdminSession()
                && !loading
                && !filterPanelOpen
                && !navigationPending
                && !isDatePickerShowing();
    }

    private boolean canEditFilters() {

        return initialized
                && screenActive
                && isActivityActive()
                && hasValidAdminSession()
                && filterPanelOpen
                && !loading
                && !navigationPending
                && !isDatePickerShowing();
    }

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

        pageResponse = null;

        if (auditLogAdapter != null) {

            auditLogAdapter
                    .setInteractionEnabled(false);

            auditLogAdapter.clearAuditLogs();
        }

        if (initialized) {

            visible(
                    R.id.recyclerAdminAuditLogs,
                    false
            );

            visible(
                    R.id.layoutAdminAuditLogFilterPanel,
                    false
            );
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

    private void restoreState(
            @Nullable Bundle savedState
    ) {
        if (savedState == null
                || !Objects.equals(
                screenSession.getGeneration(),
                savedState.getString(STATE_SESSION)
        )) {

            bindDraftFilters(
                    appliedFilters
            );

            bindPageSize();

            return;
        }

        int restoredLimit =
                savedState.getInt(
                        STATE_LIMIT,
                        AdminAuditLogRemoteRepository.DEFAULT_LIMIT
                );

        pageSize =
                isSupportedPageSize(restoredLimit)
                        ? restoredLimit
                        : AdminAuditLogRemoteRepository.DEFAULT_LIMIT;

        long restoredPage =
                savedState.getLong(
                        STATE_PAGE,
                        AdminAuditLogRemoteRepository.DEFAULT_PAGE
                );

        currentPage =
                AdminAuditLogRemoteRepository
                        .validatePagination(
                                restoredPage,
                                pageSize
                        ) == null
                        ? restoredPage
                        : AdminAuditLogRemoteRepository.DEFAULT_PAGE;

        FilterValues restoredFilters =
                FilterValues.fromArray(
                        savedState.getStringArray(
                                STATE_APPLIED_FILTERS
                        )
                ).normalized();

        String validationError =
                AdminAuditLogRemoteRepository.validateFilters(
                        restoredFilters.actorUserId,
                        restoredFilters.actorRole,
                        restoredFilters.action,
                        restoredFilters.entityType,
                        restoredFilters.entityId,
                        restoredFilters.from,
                        restoredFilters.to,
                        currentPage,
                        pageSize
                );

        if (validationError == null) {

            appliedFilters =
                    restoredFilters;

        } else {

            appliedFilters =
                    FilterValues.empty();

            currentPage =
                    AdminAuditLogRemoteRepository.DEFAULT_PAGE;
        }

        filterPanelOpen =
                savedState.getBoolean(
                        STATE_FILTER_PANEL,
                        false
                );

        if (filterPanelOpen) {

            FilterValues restoredDraft =
                    FilterValues.fromArray(
                            savedState.getStringArray(
                                    STATE_DRAFT_FILTERS
                            )
                    );

            bindDraftFilters(
                    restoredDraft
            );

        } else {

            bindDraftFilters(
                    appliedFilters
            );
        }

        bindPageSize();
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

        outState.putStringArray(
                STATE_APPLIED_FILTERS,
                appliedFilters.toArray()
        );

        outState.putStringArray(
                STATE_DRAFT_FILTERS,
                readDraftFilters().toArray()
        );

        outState.putLong(
                STATE_PAGE,
                currentPage
        );

        outState.putInt(
                STATE_LIMIT,
                pageSize
        );

        outState.putBoolean(
                STATE_FILTER_PANEL,
                filterPanelOpen
        );
    }

    @NonNull
    private static String normalizeRole(
            @Nullable String role
    ) {
        String normalized =
                AdminAuditLogRemoteRepository
                        .normalizeRoleFilter(role);

        if (normalized == null
                || !AdminAuditLogRemoteRepository
                .isValidRole(normalized)) {

            return AdminAuditLogRemoteRepository.ROLE_ALL;
        }

        return normalized;
    }

    @NonNull
    private static String getRoleLabel(
            @Nullable String role
    ) {
        String normalized =
                normalizeRole(role);

        for (int index = 0;
             index < ROLE_VALUES.length;
             index++) {

            if (ROLE_VALUES[index].equals(normalized)) {

                return ROLE_LABELS[index];
            }
        }

        return ROLE_LABELS[0];
    }

    private boolean isActivityActive() {

        return !isFinishing()
                && !isDestroyed()
                && !redirectingToLogin;
    }

    private void dismissDropdowns() {

        actActorRole.dismissDropDown();

        actEntityType.dismissDropDown();

        actPageSize.dismissDropDown();
    }

    private void clearInputFocus() {

        edtActorUserId.clearFocus();

        edtAction.clearFocus();

        edtEntityId.clearFocus();

        actActorRole.clearFocus();

        actEntityType.clearFocus();
    }

    private void hideKeyboard() {

        View focused =
                getCurrentFocus();

        if (focused == null) {

            focused =
                    view(R.id.adminAuditLogListRoot);
        }

        InputMethodManager manager =
                (InputMethodManager)
                        getSystemService(
                                Context.INPUT_METHOD_SERVICE
                        );

        if (manager != null) {

            manager.hideSoftInputFromWindow(
                    focused.getWindowToken(),
                    0
            );
        }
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

    @NonNull
    private static String safeText(
            @Nullable String value
    ) {
        return value == null
                ? ""
                : value;
    }

    @NonNull
    private static String readText(
            @NonNull TextView textView
    ) {
        return textView.getText() == null
                ? ""
                : textView.getText().toString();
    }

    @NonNull
    private static String formatNumber(
            long value
    ) {
        return NumberFormat
                .getIntegerInstance(VIETNAM_LOCALE)
                .format(value);
    }

    private View view(int id) {

        return findViewById(id);
    }

    private TextView text(int id) {

        return findViewById(id);
    }

    private TextInputLayout inputLayout(int id) {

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
    protected void onDestroy() {

        initialized = false;

        screenActive = false;

        loading = false;

        ++requestVersion;

        if (activeDatePicker != null) {

            activeDatePicker.dismiss();

            activeDatePicker = null;
        }

        if (auditLogAdapter != null) {

            auditLogAdapter
                    .setInteractionEnabled(false);

            auditLogAdapter.clearAuditLogs();
        }

        if (recyclerAuditLogs != null) {

            recyclerAuditLogs.setAdapter(null);
        }

        pageResponse = null;

        super.onDestroy();
    }
}