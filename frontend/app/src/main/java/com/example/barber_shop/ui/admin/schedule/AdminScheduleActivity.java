
package com.example.barber_shop.ui.admin.schedule;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.graphics.ColorUtils;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.dto.request.WeeklyScheduleRequest;
import com.example.barber_shop.data.remote.dto.request.WorkingDayRequest;
import com.example.barber_shop.data.remote.dto.request.WorkingShiftRequest;
import com.example.barber_shop.data.remote.dto.response.BarberResponse;
import com.example.barber_shop.data.remote.dto.response.BranchResponse;
import com.example.barber_shop.data.remote.dto.response.WeeklyScheduleResponse;
import com.example.barber_shop.data.repository.AdminBarberRemoteRepository;
import com.example.barber_shop.data.repository.AdminBranchRemoteRepository;
import com.example.barber_shop.data.repository.AdminScheduleRemoteRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TimeZone;
import java.util.function.Consumer;
import java.util.regex.Pattern;

public class AdminScheduleActivity extends AppCompatActivity {

    public static final String EXTRA_BARBER_ID =
            "extra_admin_schedule_barber_id";

    public static final String EXTRA_BRANCH_ID =
            "extra_admin_schedule_branch_id";

    public static final String EXTRA_DAY_OF_WEEK =
            "extra_admin_schedule_day_of_week";

    public static final String EXTRA_ORIGINAL_START_TIME =
            "extra_admin_schedule_original_start_time";

    public static final String EXTRA_ORIGINAL_END_TIME =
            "extra_admin_schedule_original_end_time";

    public static final String EXTRA_EDIT_MODE =
            "extra_admin_schedule_edit_mode";

    public static final String EXTRA_SCHEDULE_UPDATED_AT =
            "extra_admin_schedule_updated_at";

    private static final String STATE_SESSION =
            "state_admin_schedule_session";

    private static final String STATE_BRANCH_ID =
            "state_admin_schedule_branch_id";

    private static final String STATE_BARBER_ID =
            "state_admin_schedule_barber_id";

    private static final String STATE_REQUIRES_REFRESH =
            "state_admin_schedule_requires_refresh";

    private static final Pattern UUID_PATTERN =
            Pattern.compile(
                    "^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$",
                    Pattern.CASE_INSENSITIVE
            );

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private final Map<String, BranchResponse> branches =
            new LinkedHashMap<>();

    private final Map<String, BarberResponse> barbers =
            new LinkedHashMap<>();

    private final List<FilterOption> branchOptions =
            new ArrayList<>();

    private final List<FilterOption> barberOptions =
            new ArrayList<>();

    private SessionManager sessionManager;

    private SessionManager.SessionSnapshot screenSession;

    private AdminScheduleAdapter scheduleAdapter;

    private MaterialToolbar toolbar;

    private MaterialAutoCompleteTextView branchDropdown;
    private MaterialAutoCompleteTextView barberDropdown;

    private RecyclerView recyclerShifts;

    private MaterialButton btnAddShift;
    private MaterialButton btnTimeOff;
    private MaterialButton btnRefresh;

    @Nullable
    private WeeklyScheduleResponse currentSchedule;

    @Nullable
    private BarberResponse selectedBarber;

    @Nullable
    private BranchResponse selectedBranch;

    private String selectedBranchId = "";
    private String selectedBarberId = "";

    private boolean dataReady;
    private boolean loading;
    private boolean loadingBarbers;
    private boolean saving;
    private boolean requiresRefresh;
    private boolean hasResumedOnce;
    private boolean viewsInitialized;
    private boolean redirectingToLogin;

    private int requestVersion;

    private enum ContentState {
        LOADING,
        NO_BARBER,
        LIST,
        EMPTY,
        ERROR
    }

    private static final class FilterOption {

        private final String id;
        private final String label;

        private FilterOption(
                @NonNull String id,
                @NonNull String label
        ) {
            this.id = id;
            this.label = label;
        }

        @NonNull
        @Override
        public String toString() {
            return label;
        }
    }

    @Override
    protected void onCreate(
            @Nullable Bundle savedInstanceState
    ) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);

        screenSession =
                sessionManager.getSessionSnapshot();

        if (!ensureAdminSession()) {
            return;
        }

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_admin_schedule
        );

        setupWindowInsets();
        initViews();
        restoreState(savedInstanceState);
        setupRecyclerView();
        setupListeners();
        setupBackHandler();

        viewsInitialized = true;

        loadReferenceData(false);
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (!viewsInitialized
                || redirectingToLogin
                || !ensureAdminSession()) {
            return;
        }

        if (hasResumedOnce && !loading && !saving) {

            loadReferenceData(false);
        }

        hasResumedOnce = true;
    }

    private void setupWindowInsets() {

        View root = view(R.id.adminScheduleRoot);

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

    private void initViews() {

        toolbar = findViewById(
                R.id.toolbarAdminSchedule
        );

        branchDropdown = findViewById(
                R.id.actAdminScheduleBranch
        );

        barberDropdown = findViewById(
                R.id.actAdminScheduleBarber
        );

        recyclerShifts = findViewById(
                R.id.recyclerAdminScheduleShifts
        );

        btnAddShift = findViewById(
                R.id.btnAdminScheduleAddShift
        );

        btnTimeOff = findViewById(
                R.id.btnAdminScheduleTimeOffRequests
        );

        btnRefresh = findViewById(
                R.id.btnAdminScheduleRefresh
        );

        branchDropdown.setSaveEnabled(false);

        barberDropdown.setSaveEnabled(false);

        visible(
                R.id.btnAdminSchedulePreviousWeek,
                false
        );

        visible(
                R.id.btnAdminScheduleNextWeek,
                false
        );

        visible(
                R.id.btnAdminScheduleCurrentWeek,
                false
        );
    }

    private void setupRecyclerView() {

        scheduleAdapter = new AdminScheduleAdapter(
                new AdminScheduleAdapter
                        .OnScheduleActionListener() {

                    @Override
                    public void onEditShift(
                            @NonNull AdminScheduleAdapter.ScheduleItem item
                    ) {
                        openEditShift(item);
                    }

                    @Override
                    public void onRemoveShift(
                            @NonNull AdminScheduleAdapter.ScheduleItem item
                    ) {
                        confirmRemoveShift(item);
                    }

                    @Override
                    public void onAddShift(
                            @NonNull AdminScheduleAdapter.ScheduleItem item
                    ) {
                        if (isCurrentItem(item)
                                && item.isDayOff()) {

                            openAddShift(
                                    item.getDayOfWeek()
                            );
                        }
                    }
                }
        );

        recyclerShifts.setLayoutManager(
                new LinearLayoutManager(this)
        );

        recyclerShifts.setHasFixedSize(false);

        recyclerShifts.setAdapter(scheduleAdapter);
    }

    private void setupListeners() {

        toolbar.setNavigationOnClickListener(
                v -> attemptToLeave()
        );

        btnAddShift.setOnClickListener(
                v -> openAddShift(0)
        );

        btnTimeOff.setOnClickListener(
                v -> openTimeOff()
        );

        btnRefresh.setOnClickListener(
                v -> requestRefresh()
        );

        view(R.id.btnAdminScheduleRetry)
                .setOnClickListener(
                        v -> requestRefresh()
                );

        branchDropdown.setOnItemClickListener(
                (parent, v, position, id) -> {

                    Object value =
                            parent.getItemAtPosition(position);

                    if (!(value instanceof FilterOption)
                            || !canChangeSelection()) {

                        restoreFilterLabels();

                        return;
                    }

                    FilterOption option =
                            (FilterOption) value;

                    if (!selectedBranchId.equals(option.id)) {

                        selectedBranchId = option.id;

                        selectedBarberId = "";

                        clearScheduleContext();

                        buildBarberOptions();

                        showNoBarberState();
                    }

                    restoreFilterLabels();
                }
        );

        barberDropdown.setOnItemClickListener(
                (parent, v, position, id) -> {

                    Object value =
                            parent.getItemAtPosition(position);

                    if (!(value instanceof FilterOption)
                            || !canChangeSelection()) {

                        restoreFilterLabels();

                        return;
                    }

                    FilterOption option =
                            (FilterOption) value;

                    if (!selectedBarberId.equals(option.id)) {

                        selectedBarberId = option.id;

                        clearScheduleContext();

                        if (selectedBarberId.isEmpty()) {

                            showNoBarberState();

                        } else {

                            loadSelectedSchedule(false);
                        }
                    }

                    restoreFilterLabels();
                }
        );
    }

    private void setupBackHandler() {

        getOnBackPressedDispatcher().addCallback(
                this,
                new OnBackPressedCallback(true) {

                    @Override
                    public void handleOnBackPressed() {

                        attemptToLeave();
                    }
                }
        );
    }

    private boolean canChangeSelection() {

        return dataReady
                && !loading
                && !saving
                && !requiresRefresh
                && ensureAdminSession();
    }

    private void loadReferenceData(
            boolean manualRefresh
    ) {
        if (loading
                || saving
                || !ensureAdminSession()) {

            return;
        }

        int version = ++requestVersion;

        loading = true;
        loadingBarbers = false;
        dataReady = false;

        currentSchedule = null;
        selectedBarber = null;
        selectedBranch = null;

        branches.clear();
        barbers.clear();

        branchOptions.clear();
        barberOptions.clear();

        scheduleAdapter.clearSchedule();

        hideActionError();

        hideSummary();

        showLoading(
                "Đang tải danh sách chi nhánh..."
        );

        AdminBranchRemoteRepository.getBranches(
                this,
                null,
                AdminBranchRemoteRepository.STATUS_ALL,
                new AdminBranchRemoteRepository
                        .ResultCallback<List<BranchResponse>>() {

                    @Override
                    public void onSuccess(
                            @NonNull List<BranchResponse> result
                    ) {
                        if (!canHandleResult(version)) {
                            return;
                        }

                        for (BranchResponse branch : result) {

                            if (branch == null) {

                                showLoadError(
                                        "Dữ liệu chi nhánh không hợp lệ."
                                );

                                return;
                            }

                            String id =
                                    normalizeId(branch.getId());

                            if (id.isEmpty()
                                    || branches.containsKey(id)) {

                                showLoadError(
                                        "Dữ liệu chi nhánh bị trùng "
                                                + "hoặc không hợp lệ."
                                );

                                return;
                            }

                            branches.put(id, branch);
                        }

                        buildBranchOptions();

                        loadBarbers(
                                version,
                                manualRefresh
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (canHandleResult(version)) {

                            showLoadError(message);
                        }
                    }
                }
        );
    }

    private void loadBarbers(
            int version,
            boolean manualRefresh
    ) {
        loadingBarbers = true;

        showLoading(
                "Đang tải danh sách Barber..."
        );

        AdminBarberRemoteRepository.getBarbers(
                this,
                null,
                null,
                null,
                AdminBarberRemoteRepository.STATUS_ALL,
                new AdminBarberRemoteRepository
                        .ResultCallback<List<BarberResponse>>() {

                    @Override
                    public void onSuccess(
                            @NonNull List<BarberResponse> result
                    ) {
                        if (!canHandleResult(version)) {
                            return;
                        }

                        for (BarberResponse barber : result) {

                            if (barber == null) {

                                showLoadError(
                                        "Dữ liệu Barber không hợp lệ."
                                );

                                return;
                            }

                            String id =
                                    normalizeId(barber.getId());

                            if (id.isEmpty()
                                    || barbers.containsKey(id)) {

                                showLoadError(
                                        "Dữ liệu Barber bị trùng "
                                                + "hoặc không hợp lệ."
                                );

                                return;
                            }

                            barbers.put(id, barber);
                        }

                        loadingBarbers = false;
                        dataReady = true;

                        resolveCurrentSelection();

                        buildBranchOptions();

                        buildBarberOptions();

                        restoreFilterLabels();

                        if (selectedBarberId.isEmpty()) {

                            loading = false;

                            if (manualRefresh) {

                                requiresRefresh = false;
                            }

                            showNoBarberState();

                            return;
                        }

                        loadSelectedScheduleInternal(
                                version,
                                manualRefresh
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (canHandleResult(version)) {

                            showLoadError(message);
                        }
                    }
                }
        );
    }

    private void resolveCurrentSelection() {

        if (!selectedBranchId.isEmpty()
                && !branches.containsKey(
                selectedBranchId
        )) {

            selectedBranchId = "";
        }

        if (selectedBarberId.isEmpty()) {
            return;
        }

        BarberResponse barber =
                barbers.get(selectedBarberId);

        if (barber == null) {

            selectedBarberId = "";

            return;
        }

        String actualBranchId =
                normalizeId(barber.getBranchId());

        if (!selectedBranchId.isEmpty()
                && !selectedBranchId.equals(
                actualBranchId
        )) {

            selectedBranchId =
                    branches.containsKey(actualBranchId)
                            ? actualBranchId
                            : "";
        }
    }

    private void buildBranchOptions() {

        branchOptions.clear();

        branchOptions.add(
                new FilterOption(
                        "",
                        "Tất cả chi nhánh"
                )
        );

        List<BranchResponse> sorted =
                new ArrayList<>(branches.values());

        sorted.sort(
                (first, second) ->
                        safeText(first.getName())
                                .compareToIgnoreCase(
                                        safeText(second.getName())
                                )
        );

        for (BranchResponse branch : sorted) {

            String id = normalizeId(branch.getId());

            String label = displayText(
                    branch.getName(),
                    id
            );

            if (!branch.isActive()) {

                label += " · Ngừng hoạt động";
            }

            label += " (" + shortId(id) + ")";

            branchOptions.add(
                    new FilterOption(id, label)
            );
        }

        bindOptions(
                branchDropdown,
                branchOptions
        );
    }

    private void buildBarberOptions() {

        barberOptions.clear();

        barberOptions.add(
                new FilterOption(
                        "",
                        "Chọn Barber"
                )
        );

        List<BarberResponse> sorted =
                new ArrayList<>(barbers.values());

        sorted.sort(
                (first, second) ->
                        safeText(first.getName())
                                .compareToIgnoreCase(
                                        safeText(second.getName())
                                )
        );

        for (BarberResponse barber : sorted) {

            String barberId =
                    normalizeId(barber.getId());

            String branchId =
                    normalizeId(barber.getBranchId());

            if (!selectedBranchId.isEmpty()
                    && !selectedBranchId.equals(branchId)) {

                continue;
            }

            String label = displayText(
                    barber.getName(),
                    barberId
            );

            if (selectedBranchId.isEmpty()) {

                label += " · "
                        + getBranchName(branchId);
            }

            if (!barber.isActive()) {

                label += " · Ngừng hoạt động";
            }

            label += " (" + shortId(barberId) + ")";

            barberOptions.add(
                    new FilterOption(
                            barberId,
                            label
                    )
            );
        }

        bindOptions(
                barberDropdown,
                barberOptions
        );
    }

    private void bindOptions(
            @NonNull MaterialAutoCompleteTextView dropdown,
            @NonNull List<FilterOption> options
    ) {
        ArrayAdapter<FilterOption> adapter =
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_dropdown_item_1line,
                        new ArrayList<>(options)
                );

        dropdown.setAdapter(adapter);
    }

    private void restoreFilterLabels() {

        branchDropdown.setText(
                findOptionLabel(
                        branchOptions,
                        selectedBranchId,
                        "Tất cả chi nhánh"
                ),
                false
        );

        barberDropdown.setText(
                findOptionLabel(
                        barberOptions,
                        selectedBarberId,
                        "Chọn Barber"
                ),
                false
        );
    }

    @NonNull
    private String findOptionLabel(
            @NonNull List<FilterOption> options,
            @NonNull String id,
            @NonNull String fallback
    ) {
        for (FilterOption option : options) {

            if (option.id.equals(id)) {

                return option.label;
            }
        }

        return fallback;
    }

    private void loadSelectedSchedule(
            boolean manualRefresh
    ) {
        if (!dataReady
                || loading
                || saving
                || !ensureAdminSession()) {

            return;
        }

        if (selectedBarberId.isEmpty()) {

            showNoBarberState();

            return;
        }

        int version = ++requestVersion;

        loading = true;

        currentSchedule = null;

        scheduleAdapter.clearSchedule();

        hideSummary();

        hideActionError();

        loadSelectedScheduleInternal(
                version,
                manualRefresh
        );
    }

    private void loadSelectedScheduleInternal(
            int version,
            boolean manualRefresh
    ) {
        String barberId = selectedBarberId;

        selectedBarber = barbers.get(barberId);

        if (selectedBarber == null) {

            showLoadError(
                    "Không tìm thấy Barber đã chọn."
            );

            return;
        }

        selectedBranch = branches.get(
                normalizeId(
                        selectedBarber.getBranchId()
                )
        );

        showLoading(
                "Đang tải lịch làm việc..."
        );

        AdminScheduleRemoteRepository.getWeeklySchedule(
                this,
                barberId,
                new AdminScheduleRemoteRepository
                        .ResultCallback<WeeklyScheduleResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull WeeklyScheduleResponse schedule
                    ) {
                        if (!canHandleResult(version)
                                || !barberId.equals(
                                selectedBarberId
                        )) {

                            return;
                        }

                        if (!isValidSchedule(
                                schedule,
                                barberId
                        )) {

                            showLoadError(
                                    "Lịch làm việc trả về "
                                            + "không hợp lệ."
                            );

                            return;
                        }

                        if (manualRefresh) {

                            requiresRefresh = false;
                        }

                        renderSchedule(schedule);
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (canHandleResult(version)) {

                            showLoadError(message);
                        }
                    }
                }
        );
    }

    private void renderSchedule(
            @NonNull WeeklyScheduleResponse schedule
    ) {
        currentSchedule = schedule;

        loading = false;
        loadingBarbers = false;
        saving = false;

        scheduleAdapter.updateSchedule(
                schedule,
                selectedBranch
        );

        bindScheduleSummary(schedule);

        if (!schedule.hasConfiguredSchedule()) {

            text(R.id.txtAdminScheduleResultCount)
                    .setText("Chưa cấu hình lịch tuần");

            text(R.id.txtAdminScheduleEmptyTitle)
                    .setText(
                            "Chưa cấu hình lịch làm việc"
                    );

            text(R.id.txtAdminScheduleEmptyMessage)
                    .setText(
                            "Barber chưa có lịch làm việc "
                                    + "hằng tuần. "
                                    + "Chọn Thêm ca làm để bắt đầu."
                    );

            setContentState(ContentState.EMPTY);

        } else if (!schedule.hasWorkingDays()) {

            text(R.id.txtAdminScheduleResultCount)
                    .setText("0 ca/tuần");

            text(R.id.txtAdminScheduleEmptyTitle)
                    .setText("Lịch nghỉ cả tuần");

            text(R.id.txtAdminScheduleEmptyMessage)
                    .setText(
                            "Lịch làm việc đã được cấu hình "
                                    + "nhưng hiện không có ca làm "
                                    + "trong tuần."
                    );

            setContentState(ContentState.EMPTY);

        } else {

            text(R.id.txtAdminScheduleResultCount)
                    .setText(
                            schedule.getTotalShiftCount()
                                    + " ca/tuần · "
                                    + schedule.getDayOffCount()
                                    + " ngày nghỉ"
                    );

            setContentState(ContentState.LIST);
        }

        updateWarnings();

        updateControls();
    }

    private void bindScheduleSummary(
            @NonNull WeeklyScheduleResponse schedule
    ) {
        visible(
                R.id.cardAdminScheduleSummary,
                true
        );

        visible(
                R.id.layoutAdminScheduleWeeklyNote,
                true
        );

        text(R.id.txtAdminScheduleBarberName)
                .setText(
                        selectedBarber == null
                                ? "Barber"
                                : displayText(
                                selectedBarber.getName(),
                                selectedBarberId
                        )
                );

        text(R.id.txtAdminScheduleBranchName)
                .setText(
                        "Chi nhánh: "
                                + (
                                selectedBarber == null
                                        ? "Chưa xác định"
                                        : getBranchName(
                                        selectedBarber.getBranchId()
                                )
                        )
                );

        text(R.id.txtAdminScheduleWeekRange)
                .setText(
                        "Lịch làm việc hằng tuần"
                );

        text(R.id.txtAdminScheduleWorkingDayCount)
                .setText(
                        schedule.getWorkingDayCount()
                                + "/7"
                );

        text(R.id.txtAdminScheduleTotalShiftCount)
                .setText(
                        String.valueOf(
                                schedule.getTotalShiftCount()
                        )
                );

        text(R.id.txtAdminScheduleTotalDuration)
                .setText(
                        formatCompactDuration(
                                schedule.getTotalDurationMinutes()
                        )
                );

        bindConfigStatus(schedule);

        String branchHours = "Chưa xác định";

        if (selectedBranch != null
                && hasValidBranchHours(selectedBranch)) {

            branchHours =
                    safeText(
                            selectedBranch.getOpeningTime()
                    )
                            + " – "
                            + safeText(
                            selectedBranch.getClosingTime()
                    );
        }

        text(R.id.txtAdminScheduleBranchHours)
                .setText(
                        "Giờ hoạt động chi nhánh: "
                                + branchHours
                );

        String updatedAt =
                safeText(schedule.getUpdatedAt());

        visible(
                R.id.txtAdminScheduleUpdatedAt,
                !updatedAt.isEmpty()
        );

        text(R.id.txtAdminScheduleUpdatedAt)
                .setText(
                        updatedAt.isEmpty()
                                ? ""
                                : "Cập nhật: "
                                  + formatTimestamp(updatedAt)
                );
    }

    private void bindConfigStatus(
            @NonNull WeeklyScheduleResponse schedule
    ) {
        String label;

        int colorResource;

        if (!schedule.hasConfiguredSchedule()) {

            label = "Chưa cấu hình";

            colorResource =
                    R.color.status_pending;

        } else if (!schedule.hasWorkingDays()) {

            label = "Nghỉ cả tuần";

            colorResource =
                    R.color.text_secondary;

        } else {

            label = "Đã cấu hình";

            colorResource =
                    R.color.status_completed;
        }

        int statusColor =
                color(colorResource);

        TextView statusText =
                text(R.id.txtAdminScheduleConfigStatus);

        statusText.setText(label);

        statusText.setTextColor(statusColor);

        MaterialCardView statusCard =
                findViewById(
                        R.id.cardAdminScheduleConfigStatus
                );

        statusCard.setCardBackgroundColor(
                ColorUtils.blendARGB(
                        color(R.color.surface),
                        statusColor,
                        0.12f
                )
        );
    }

    private void updateWarnings() {

        StringBuilder message =
                new StringBuilder();

        if (requiresRefresh) {

            appendWarning(
                    message,
                    "Kết quả cập nhật trước đó "
                            + "chưa được xác nhận. "
                            + "Vui lòng tải lại lịch làm việc "
                            + "trước khi tiếp tục chỉnh sửa."
            );
        }

        if (selectedBarber != null
                && !selectedBarber.isActive()) {

            appendWarning(
                    message,
                    "Barber hiện đang ngừng hoạt động."
            );
        }

        if (selectedBranch != null
                && !selectedBranch.isActive()) {

            appendWarning(
                    message,
                    "Chi nhánh hiện đang ngừng hoạt động."
            );
        }

        if (selectedBarber != null
                && (
                selectedBranch == null
                        || !hasValidBranchHours(
                        selectedBranch
                )
        )) {

            appendWarning(
                    message,
                    "Chưa xác định được giờ hoạt động "
                            + "hợp lệ của chi nhánh."
            );
        }

        int warningCount =
                scheduleAdapter.getWarningCount();

        if (warningCount > 0) {

            appendWarning(
                    message,
                    "Có " + warningCount
                            + " ca làm cần kiểm tra lại "
                            + "giờ hoạt động chi nhánh."
            );
        }

        text(R.id.txtAdminScheduleWarning)
                .setText(message.toString());

        visible(
                R.id.cardAdminScheduleWarning,
                message.length() > 0
        );
    }

    private void appendWarning(
            @NonNull StringBuilder builder,
            @NonNull String message
    ) {
        if (builder.length() > 0) {

            builder.append("\n\n");
        }

        builder.append(message);
    }

    private void openAddShift(
            int dayOfWeek
    ) {
        if (!canChangeSelection()) {

            return;
        }

        if (branches.isEmpty()
                || barbers.isEmpty()) {

            Toast.makeText(
                    this,
                    "Chưa có chi nhánh hoặc Barber "
                            + "để cấu hình lịch làm việc.",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        if (!selectedBarberId.isEmpty()
                && currentSchedule == null) {

            return;
        }

        Intent intent =
                new Intent(
                        this,
                        AdminShiftFormActivity.class
                );

        putFormContext(intent);

        intent.putExtra(
                EXTRA_EDIT_MODE,
                false
        );

        if (dayOfWeek >= 1 && dayOfWeek <= 7) {

            intent.putExtra(
                    EXTRA_DAY_OF_WEEK,
                    dayOfWeek
            );
        }

        startActivity(intent);
    }

    private void openEditShift(
            @NonNull AdminScheduleAdapter.ScheduleItem item
    ) {
        if (!canModifySchedule()
                || !isCurrentItem(item)
                || item.isDayOff()) {

            return;
        }

        Intent intent =
                new Intent(
                        this,
                        AdminShiftFormActivity.class
                );

        putFormContext(intent);

        intent.putExtra(
                EXTRA_EDIT_MODE,
                true
        );

        intent.putExtra(
                EXTRA_DAY_OF_WEEK,
                item.getDayOfWeek()
        );

        intent.putExtra(
                EXTRA_ORIGINAL_START_TIME,
                item.getStartTime()
        );

        intent.putExtra(
                EXTRA_ORIGINAL_END_TIME,
                item.getEndTime()
        );

        startActivity(intent);
    }

    private void putFormContext(
            @NonNull Intent intent
    ) {
        String branchId =
                selectedBarber != null
                        ? normalizeId(
                        selectedBarber.getBranchId()
                )
                        : selectedBranchId;

        if (!branchId.isEmpty()) {

            intent.putExtra(
                    EXTRA_BRANCH_ID,
                    branchId
            );

            intent.putExtra(
                    AdminShiftFormActivity.EXTRA_BRANCH_ID,
                    branchId
            );
        }

        if (!selectedBarberId.isEmpty()) {

            intent.putExtra(
                    EXTRA_BARBER_ID,
                    selectedBarberId
            );

            intent.putExtra(
                    AdminShiftFormActivity.EXTRA_BARBER_ID,
                    selectedBarberId
            );
        }

        if (currentSchedule != null) {

            intent.putExtra(
                    EXTRA_SCHEDULE_UPDATED_AT,
                    currentSchedule.getUpdatedAt()
            );
        }
    }

    private void confirmRemoveShift(
            @NonNull AdminScheduleAdapter.ScheduleItem item
    ) {
        if (!canModifySchedule()
                || !isCurrentItem(item)
                || item.isDayOff()) {

            return;
        }

        WeeklyScheduleResponse baseline =
                currentSchedule;

        if (baseline == null) {

            return;
        }

        boolean removesLastShift =
                baseline.getTotalShiftCount() == 1;

        String message =
                "Barber: "
                        + displayText(
                        selectedBarber.getName(),
                        selectedBarberId
                )
                        + "\nThứ: "
                        + item.getDayName()
                        + "\nThời gian: "
                        + item.getStartTime()
                        + " – "
                        + item.getEndTime()
                        + "\n\nCa làm sẽ được gỡ khỏi "
                        + "lịch cố định hằng tuần.";

        if (removesLastShift) {

            message += "\n\nĐây là ca cuối cùng. "
                    + "Sau khi gỡ, Barber sẽ không còn "
                    + "ca làm việc cố định trong tuần.";
        }

        message += "\n\nBackend sẽ kiểm tra "
                + "các lịch hẹn chưa hoàn thành "
                + "trước khi cho phép cập nhật.";

        new MaterialAlertDialogBuilder(this)
                .setTitle("Gỡ ca làm việc?")
                .setMessage(message)
                .setNegativeButton("Hủy", null)
                .setPositiveButton(
                        "Xác nhận gỡ",
                        (dialog, which) -> {

                            if (!canModifySchedule()
                                    || currentSchedule != baseline
                                    || !isCurrentItem(item)) {

                                return;
                            }

                            verifyBeforeRemove(
                                    item,
                                    baseline
                            );
                        }
                )
                .show();
    }

    private void verifyBeforeRemove(
            @NonNull AdminScheduleAdapter.ScheduleItem item,
            @NonNull WeeklyScheduleResponse baseline
    ) {
        if (!canModifySchedule()) {

            return;
        }

        String barberId =
                selectedBarberId;

        String originalBranchId =
                normalizeId(
                        selectedBarber.getBranchId()
                );

        int version = ++requestVersion;

        saving = true;

        hideActionError();

        updateControls();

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

                        if (!barberId.equals(
                                normalizeId(barber.getId())
                        )) {

                            handleMutationError(
                                    "Thông tin Barber trả về "
                                            + "không chính xác.",
                                    false
                            );

                            return;
                        }

                        String latestBranchId =
                                normalizeId(
                                        barber.getBranchId()
                                );

                        if (latestBranchId.isEmpty()
                                || !originalBranchId.equals(
                                latestBranchId
                        )) {

                            handleMutationError(
                                    "Chi nhánh của Barber "
                                            + "đã thay đổi. "
                                            + "Vui lòng tải lại dữ liệu.",
                                    true
                            );

                            return;
                        }

                        selectedBarber = barber;

                        barbers.put(barberId, barber);

                        verifyBranchBeforeRemove(
                                version,
                                item,
                                baseline,
                                latestBranchId
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (canHandleResult(version)) {

                            handleMutationError(
                                    message,
                                    false
                            );
                        }
                    }
                }
        );
    }

    private void verifyBranchBeforeRemove(
            int version,
            @NonNull AdminScheduleAdapter.ScheduleItem item,
            @NonNull WeeklyScheduleResponse baseline,
            @NonNull String branchId
    ) {
        AdminBranchRemoteRepository.getBranchById(
                this,
                branchId,
                new AdminBranchRemoteRepository
                        .ResultCallback<BranchResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull BranchResponse branch
                    ) {
                        if (!canHandleResult(version)) {

                            return;
                        }

                        if (!branchId.equals(
                                normalizeId(branch.getId())
                        )) {

                            handleMutationError(
                                    "Thông tin chi nhánh "
                                            + "không chính xác.",
                                    false
                            );

                            return;
                        }

                        selectedBranch = branch;

                        branches.put(branchId, branch);

                        verifyScheduleBeforeRemove(
                                version,
                                item,
                                baseline
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (canHandleResult(version)) {

                            handleMutationError(
                                    message,
                                    false
                            );
                        }
                    }
                }
        );
    }

    private void verifyScheduleBeforeRemove(
            int version,
            @NonNull AdminScheduleAdapter.ScheduleItem item,
            @NonNull WeeklyScheduleResponse baseline
    ) {
        String barberId =
                selectedBarberId;

        AdminScheduleRemoteRepository.getWeeklySchedule(
                this,
                barberId,
                new AdminScheduleRemoteRepository
                        .ResultCallback<WeeklyScheduleResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull WeeklyScheduleResponse latest
                    ) {
                        if (!canHandleResult(version)) {

                            return;
                        }

                        if (!isValidSchedule(
                                latest,
                                barberId
                        )) {

                            handleMutationError(
                                    "Lịch làm việc hiện tại "
                                            + "không hợp lệ.",
                                    false
                            );

                            return;
                        }

                        if (!sameSchedule(
                                baseline,
                                latest
                        )) {

                            renderSchedule(latest);

                            showActionError(
                                    "Lịch làm việc đã thay đổi "
                                            + "trên hệ thống. "
                                            + "Dữ liệu mới đã được tải. "
                                            + "Vui lòng kiểm tra và "
                                            + "xác nhận lại thao tác."
                            );

                            return;
                        }

                        WeeklyScheduleRequest request =
                                buildRemoveRequest(
                                        latest,
                                        item
                                );

                        if (request == null
                                || !request.isValid()) {

                            renderSchedule(latest);

                            showActionError(
                                    "Không tìm thấy ca cần gỡ "
                                            + "hoặc cấu hình lịch mới "
                                            + "không hợp lệ."
                            );

                            return;
                        }

                        String validationError =
                                validateBranchHours(
                                        request,
                                        selectedBranch
                                );

                        if (validationError != null) {

                            renderSchedule(latest);

                            showActionError(
                                    validationError
                            );

                            return;
                        }

                        currentSchedule = latest;

                        submitSchedule(
                                version,
                                barberId,
                                request
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (canHandleResult(version)) {

                            handleMutationError(
                                    message,
                                    false
                            );
                        }
                    }
                }
        );
    }

    @Nullable
    private WeeklyScheduleRequest buildRemoveRequest(
            @NonNull WeeklyScheduleResponse schedule,
            @NonNull AdminScheduleAdapter.ScheduleItem item
    ) {
        try {

            WeeklyScheduleRequest original =
                    WeeklyScheduleRequest.fromResponse(
                            schedule
                    );

            List<WorkingDayRequest> updatedDays =
                    new ArrayList<>();

            boolean removed = false;

            for (WorkingDayRequest day
                    : original.getSortedWorkingDays()) {

                List<WorkingShiftRequest> updatedShifts =
                        new ArrayList<>();

                for (WorkingShiftRequest shift
                        : day.getSortedShifts()) {

                    boolean matches =
                            day.getDayOfWeek()
                                    == item.getDayOfWeek()
                                    && Objects.equals(
                                    shift.getStartTime(),
                                    item.getStartTime()
                            )
                                    && Objects.equals(
                                    shift.getEndTime(),
                                    item.getEndTime()
                            );

                    if (matches && !removed) {

                        removed = true;

                        continue;
                    }

                    updatedShifts.add(
                            new WorkingShiftRequest(
                                    shift.getStartTime(),
                                    shift.getEndTime()
                            )
                    );
                }

                if (!updatedShifts.isEmpty()) {

                    updatedDays.add(
                            new WorkingDayRequest(
                                    day.getDayOfWeek(),
                                    updatedShifts
                            )
                    );
                }
            }

            if (!removed) {

                return null;
            }

            WeeklyScheduleRequest request =
                    new WeeklyScheduleRequest(
                            updatedDays
                    );

            return request.isValid()
                    ? request
                    : null;

        } catch (RuntimeException exception) {

            return null;
        }
    }

    private void submitSchedule(
            int version,
            @NonNull String barberId,
            @NonNull WeeklyScheduleRequest request
    ) {
        if (!saving
                || !canHandleResult(version)) {

            return;
        }

        AdminScheduleRemoteRepository.replaceWeeklySchedule(
                this,
                barberId,
                request,
                new AdminScheduleRemoteRepository
                        .MutationCallback<WeeklyScheduleResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull WeeklyScheduleResponse schedule
                    ) {
                        if (!canHandleResult(version)) {

                            return;
                        }

                        if (!isValidSchedule(
                                schedule,
                                barberId
                        )) {

                            handleMutationError(
                                    "Không thể xác nhận "
                                            + "lịch làm việc sau cập nhật.",
                                    true
                            );

                            return;
                        }

                        requiresRefresh = false;

                        hideActionError();

                        renderSchedule(schedule);

                        Toast.makeText(
                                AdminScheduleActivity.this,
                                "Đã gỡ ca làm việc thành công.",
                                Toast.LENGTH_SHORT
                        ).show();
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (canHandleResult(version)) {

                            handleMutationError(
                                    message,
                                    false
                            );
                        }
                    }

                    @Override
                    public void onUnknownResult(
                            @NonNull String message
                    ) {
                        if (canHandleResult(version)) {

                            handleMutationError(
                                    message,
                                    true
                            );
                        }
                    }
                }
        );
    }

    private void handleMutationError(
            @Nullable String message,
            boolean refreshRequired
    ) {
        saving = false;

        if (refreshRequired) {

            requiresRefresh = true;
        }

        if (currentSchedule != null) {

            renderSchedule(currentSchedule);
        }

        String error = displayText(
                message,
                "Không thể cập nhật lịch làm việc."
        );

        showActionError(error);

        updateWarnings();

        updateControls();

        new MaterialAlertDialogBuilder(this)
                .setTitle(
                        refreshRequired
                                ? "Cần tải lại lịch làm việc"
                                : "Không thể cập nhật lịch"
                )
                .setMessage(error)
                .setPositiveButton(
                        "Đã hiểu",
                        null
                )
                .show();
    }

    @Nullable
    private String validateBranchHours(
            @NonNull WeeklyScheduleRequest request,
            @Nullable BranchResponse branch
    ) {
        if (branch == null
                || !hasValidBranchHours(branch)) {

            return "Giờ hoạt động chi nhánh "
                    + "chưa được cấu hình hợp lệ.";
        }

        int openingMinutes =
                AdminScheduleAdapter.parseTimeToMinutes(
                        branch.getOpeningTime()
                );

        int closingMinutes =
                AdminScheduleAdapter.parseTimeToMinutes(
                        branch.getClosingTime()
                );

        for (WorkingDayRequest day
                : request.getSortedWorkingDays()) {

            for (WorkingShiftRequest shift
                    : day.getSortedShifts()) {

                if (shift.getStartMinutes()
                        < openingMinutes
                        || shift.getEndMinutes()
                        > closingMinutes) {

                    return "Lịch mới vẫn còn ca "
                            + AdminScheduleAdapter.formatDayOfWeek(
                            day.getDayOfWeek()
                    )
                            + " ("
                            + shift.getStartTime()
                            + " – "
                            + shift.getEndTime()
                            + ") nằm ngoài giờ hoạt động "
                            + "chi nhánh.";
                }
            }
        }

        return null;
    }

    private boolean hasValidBranchHours(
            @NonNull BranchResponse branch
    ) {
        int opening =
                AdminScheduleAdapter.parseTimeToMinutes(
                        branch.getOpeningTime()
                );

        int closing =
                AdminScheduleAdapter.parseTimeToMinutes(
                        branch.getClosingTime()
                );

        return opening >= 0
                && closing > opening;
    }

    private boolean sameSchedule(
            @NonNull WeeklyScheduleResponse first,
            @NonNull WeeklyScheduleResponse second
    ) {
        try {

            return first.hasConfiguredSchedule()
                    == second.hasConfiguredSchedule()
                    && Objects.equals(
                    first.getUpdatedAt(),
                    second.getUpdatedAt()
            )
                    && WeeklyScheduleRequest
                    .fromResponse(first)
                    .equals(
                            WeeklyScheduleRequest
                                    .fromResponse(second)
                    );

        } catch (RuntimeException exception) {

            return false;
        }
    }

    private boolean isValidSchedule(
            @Nullable WeeklyScheduleResponse schedule,
            @NonNull String barberId
    ) {
        return schedule != null
                && schedule.isValid()
                && barberId.equals(
                normalizeId(
                        schedule.getBarberId()
                )
        );
    }

    private boolean isCurrentItem(
            @NonNull AdminScheduleAdapter.ScheduleItem item
    ) {
        return currentSchedule != null
                && selectedBarberId.equals(
                normalizeId(item.getBarberId())
        )
                && selectedBarberId.equals(
                normalizeId(
                        currentSchedule.getBarberId()
                )
        );
    }

    private boolean canModifySchedule() {

        return dataReady
                && currentSchedule != null
                && selectedBarber != null
                && !loading
                && !saving
                && !requiresRefresh
                && ensureAdminSession();
    }

    private void requestRefresh() {

        if (loading
                || saving
                || !ensureAdminSession()) {

            return;
        }

        if (!requiresRefresh) {

            loadReferenceData(true);

            return;
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle("Kiểm tra lại lịch làm việc")
                .setMessage(
                        "Hệ thống sẽ tải lại cấu hình "
                                + "hiện tại từ Backend. "
                                + "Vui lòng kiểm tra kết quả "
                                + "cập nhật trước đó trước khi "
                                + "thực hiện thay đổi mới."
                )
                .setNegativeButton("Hủy", null)
                .setPositiveButton(
                        "Tải lại",
                        (dialog, which) ->
                                loadReferenceData(true)
                )
                .show();
    }

    private void openTimeOff() {

        if (loading
                || saving
                || requiresRefresh
                || !dataReady
                || !ensureAdminSession()) {

            return;
        }

        Intent intent =
                new Intent(
                        this,
                        AdminTimeOffApprovalActivity.class
                );

        if (!selectedBarberId.isEmpty()) {

            intent.putExtra(
                    EXTRA_BARBER_ID,
                    selectedBarberId
            );
        }

        String branchId =
                selectedBarber == null
                        ? selectedBranchId
                        : normalizeId(
                        selectedBarber.getBranchId()
                );

        if (!branchId.isEmpty()) {

            intent.putExtra(
                    EXTRA_BRANCH_ID,
                    branchId
            );
        }

        startActivity(intent);
    }

    private void clearScheduleContext() {

        ++requestVersion;

        currentSchedule = null;
        selectedBarber = null;
        selectedBranch = null;

        scheduleAdapter.clearSchedule();

        hideSummary();

        hideActionError();

        updateWarnings();
    }

    private void hideSummary() {

        visible(
                R.id.cardAdminScheduleSummary,
                false
        );

        visible(
                R.id.layoutAdminScheduleWeeklyNote,
                false
        );
    }

    private void showNoBarberState() {

        currentSchedule = null;
        selectedBarber = null;
        selectedBranch = null;

        loading = false;
        loadingBarbers = false;

        scheduleAdapter.clearSchedule();

        hideSummary();

        text(R.id.txtAdminScheduleResultCount)
                .setText("Chưa chọn Barber");

        text(R.id.txtAdminScheduleNoBarberMessage)
                .setText(
                        barberOptions.size() <= 1
                                ? "Không có Barber "
                                  + "thuộc bộ lọc hiện tại."
                                : "Chọn một Barber để xem "
                                  + "và quản lý lịch làm việc "
                                  + "hằng tuần."
                );

        setContentState(
                ContentState.NO_BARBER
        );

        updateWarnings();

        updateControls();
    }

    private void showLoading(
            @NonNull String message
    ) {
        text(R.id.txtAdminScheduleLoadingMessage)
                .setText(message);

        text(R.id.txtAdminScheduleResultCount)
                .setText(message);

        setContentState(
                ContentState.LOADING
        );

        updateControls();
    }

    private void showLoadError(
            @Nullable String message
    ) {
        loading = false;
        loadingBarbers = false;
        saving = false;

        currentSchedule = null;

        scheduleAdapter.clearSchedule();

        hideSummary();

        text(R.id.txtAdminScheduleResultCount)
                .setText("Không thể tải dữ liệu");

        text(R.id.txtAdminScheduleErrorMessage)
                .setText(
                        displayText(
                                message,
                                "Không thể tải lịch làm việc. "
                                        + "Vui lòng thử lại."
                        )
                );

        setContentState(
                ContentState.ERROR
        );

        updateWarnings();

        updateControls();
    }

    private void setContentState(
            @NonNull ContentState state
    ) {
        visible(
                R.id.layoutAdminScheduleLoading,
                state == ContentState.LOADING
        );

        visible(
                R.id.layoutAdminScheduleNoBarber,
                state == ContentState.NO_BARBER
        );

        visible(
                R.id.recyclerAdminScheduleShifts,
                state == ContentState.LIST
        );

        visible(
                R.id.layoutAdminScheduleEmpty,
                state == ContentState.EMPTY
        );

        visible(
                R.id.layoutAdminScheduleError,
                state == ContentState.ERROR
        );
    }

    private void updateControls() {

        boolean idle =
                !loading && !saving;

        boolean canSelect =
                idle
                        && dataReady
                        && !requiresRefresh;

        boolean scheduleAvailable =
                currentSchedule != null
                        && selectedBarber != null;

        branchDropdown.setEnabled(
                canSelect
                        && !branchOptions.isEmpty()
        );

        barberDropdown.setEnabled(
                canSelect
                        && !barberOptions.isEmpty()
        );

        btnAddShift.setEnabled(
                canSelect
                        && !barbers.isEmpty()
                        && (
                        selectedBarberId.isEmpty()
                                || scheduleAvailable
                )
        );

        btnTimeOff.setEnabled(canSelect);

        btnRefresh.setEnabled(idle);

        visible(
                R.id.btnAdminScheduleRefresh,
                idle
        );

        view(R.id.btnAdminScheduleRetry)
                .setEnabled(idle);

        scheduleAdapter.setInteractionEnabled(
                canSelect && scheduleAvailable
        );

        visible(
                R.id.progressAdminScheduleHeader,
                loading
        );

        visible(
                R.id.progressAdminScheduleBarbers,
                loadingBarbers
        );

        visible(
                R.id.progressAdminScheduleSaving,
                saving
        );
    }

    private void showActionError(
            @NonNull String message
    ) {
        text(R.id.txtAdminScheduleActionError)
                .setText(message);

        visible(
                R.id.txtAdminScheduleActionError,
                true
        );
    }

    private void hideActionError() {

        text(R.id.txtAdminScheduleActionError)
                .setText("");

        visible(
                R.id.txtAdminScheduleActionError,
                false
        );
    }

    private void attemptToLeave() {

        if (saving) {

            Toast.makeText(
                    this,
                    "Đang cập nhật lịch làm việc.",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        if (requiresRefresh) {

            new MaterialAlertDialogBuilder(this)
                    .setTitle("Rời khỏi màn hình?")
                    .setMessage(
                            "Kết quả cập nhật lịch "
                                    + "chưa được xác nhận. "
                                    + "Bạn nên tải lại dữ liệu "
                                    + "trước khi thực hiện "
                                    + "thay đổi khác."
                    )
                    .setNegativeButton(
                            "Ở lại",
                            null
                    )
                    .setPositiveButton(
                            "Rời trang",
                            (dialog, which) -> finish()
                    )
                    .show();

            return;
        }

        finish();
    }

    private boolean canHandleResult(
            int version
    ) {
        return version == requestVersion
                && !isFinishing()
                && !isDestroyed()
                && !redirectingToLogin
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

        if (redirectingToLogin) {

            return;
        }

        redirectingToLogin = true;

        ++requestVersion;

        if (scheduleAdapter != null) {

            scheduleAdapter.setInteractionEnabled(
                    false
            );

            scheduleAdapter.clearSchedule();
        }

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
            @Nullable Bundle savedInstanceState
    ) {
        Intent intent = getIntent();

        if (intent != null) {

            selectedBranchId = normalizeId(
                    intent.getStringExtra(
                            EXTRA_BRANCH_ID
                    )
            );

            selectedBarberId = normalizeId(
                    intent.getStringExtra(
                            EXTRA_BARBER_ID
                    )
            );
        }

        if (savedInstanceState == null
                || !Objects.equals(
                screenSession.getGeneration(),
                savedInstanceState.getString(
                        STATE_SESSION
                )
        )) {

            return;
        }

        selectedBranchId = normalizeId(
                savedInstanceState.getString(
                        STATE_BRANCH_ID
                )
        );

        selectedBarberId = normalizeId(
                savedInstanceState.getString(
                        STATE_BARBER_ID
                )
        );

        requiresRefresh =
                savedInstanceState.getBoolean(
                        STATE_REQUIRES_REFRESH,
                        false
                );
    }

    @NonNull
    private String getBranchName(
            @Nullable String branchId
    ) {
        String id =
                normalizeId(branchId);

        BranchResponse branch =
                branches.get(id);

        return branch == null
                ? (
                id.isEmpty()
                ? "Chưa xác định"
                : "Chi nhánh " + shortId(id)
        )
                : displayText(
                branch.getName(),
                id
        );
    }

    @NonNull
    private String formatCompactDuration(
            int duration
    ) {
        if (duration < 0) {

            return "—";
        }

        int hours = duration / 60;

        int minutes = duration % 60;

        if (hours == 0) {

            return minutes + "p";
        }

        if (minutes == 0) {

            return hours + "h";
        }

        return hours + "h " + minutes + "p";
    }

    @NonNull
    private String formatTimestamp(
            @NonNull String timestamp
    ) {
        String[] patterns = {
                "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
                "yyyy-MM-dd'T'HH:mm:ssXXX"
        };

        for (String pattern : patterns) {

            try {

                SimpleDateFormat input =
                        new SimpleDateFormat(
                                pattern,
                                Locale.US
                        );

                input.setLenient(false);

                Date date =
                        input.parse(timestamp);

                if (date != null) {

                    SimpleDateFormat output =
                            new SimpleDateFormat(
                                    "dd/MM/yyyy HH:mm",
                                    VIETNAM_LOCALE
                            );

                    output.setTimeZone(
                            TimeZone.getTimeZone(
                                    "Asia/Ho_Chi_Minh"
                            )
                    );

                    return output.format(date);
                }

            } catch (
                    java.text.ParseException ignored
            ) {
            }
        }

        return timestamp;
    }

    @NonNull
    private String normalizeId(
            @Nullable String value
    ) {
        String normalized =
                safeText(value);

        return UUID_PATTERN
                .matcher(normalized)
                .matches()
                ? normalized.toLowerCase(Locale.ROOT)
                : "";
    }

    @NonNull
    private String shortId(
            @NonNull String id
    ) {
        return id.length() > 8
                ? id.substring(0, 8)
                : id;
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
        String normalized =
                safeText(value);

        return normalized.isEmpty()
                ? fallback
                : normalized;
    }

    private View view(
            int resourceId
    ) {
        return findViewById(resourceId);
    }

    private TextView text(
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

    private int color(
            int resourceId
    ) {
        return ContextCompat.getColor(
                this,
                resourceId
        );
    }

    @Override
    protected void onSaveInstanceState(
            @NonNull Bundle outState
    ) {
        super.onSaveInstanceState(outState);

        if (!hasValidAdminSession()) {

            return;
        }

        outState.putString(
                STATE_SESSION,
                screenSession.getGeneration()
        );

        outState.putString(
                STATE_BRANCH_ID,
                selectedBranchId
        );

        outState.putString(
                STATE_BARBER_ID,
                selectedBarberId
        );

        outState.putBoolean(
                STATE_REQUIRES_REFRESH,
                requiresRefresh || saving
        );
    }

    @Override
    protected void onDestroy() {

        ++requestVersion;

        if (recyclerShifts != null) {

            recyclerShifts.setAdapter(null);
        }

        super.onDestroy();
    }
}
