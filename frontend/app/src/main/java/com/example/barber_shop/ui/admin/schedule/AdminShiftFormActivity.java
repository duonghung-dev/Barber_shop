
package com.example.barber_shop.ui.admin.schedule;

import android.app.TimePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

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
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;

public class AdminShiftFormActivity extends AppCompatActivity {

    public static final String EXTRA_SHIFT_ID =
            "extra_admin_shift_id";

    public static final String EXTRA_BRANCH_ID =
            "extra_admin_shift_branch_id";

    public static final String EXTRA_BARBER_ID =
            "extra_admin_shift_barber_id";

    public static final String EXTRA_WORK_DATE =
            "extra_admin_shift_work_date";

    private static final int MAX_SHIFTS_PER_DAY =
            WorkingDayRequest.MAX_SHIFTS_PER_DAY;

    private static final String[] DAY_NAMES = {
            "Thứ hai",
            "Thứ ba",
            "Thứ tư",
            "Thứ năm",
            "Thứ sáu",
            "Thứ bảy",
            "Chủ nhật"
    };

    private static final Pattern UUID_PATTERN =
            Pattern.compile(
                    "^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$",
                    Pattern.CASE_INSENSITIVE
            );

    private final Map<String, BranchResponse> branches =
            new LinkedHashMap<>();

    private final Map<String, BarberResponse> barbers =
            new LinkedHashMap<>();

    private SessionManager sessionManager;
    private SessionManager.SessionSnapshot screenSession;

    private MaterialToolbar toolbar;

    private MaterialAutoCompleteTextView branchDropdown;
    private MaterialAutoCompleteTextView barberDropdown;

    private TextInputEditText dayInput;
    private TextInputEditText startInput;
    private TextInputEditText endInput;

    private MaterialButton btnSave;
    private MaterialButton btnBack;
    private MaterialButton btnRemove;
    private MaterialButton btnReload;

    private LinearLayout existingShiftsLayout;

    @Nullable
    private WeeklyScheduleResponse currentSchedule;

    @Nullable
    private BranchResponse selectedBranch;

    @Nullable
    private BarberResponse selectedBarber;

    private String selectedBranchId = "";
    private String selectedBarberId = "";

    private int selectedDay;

    private String selectedStart = "";
    private String selectedEnd = "";

    private int originalDay;

    private String originalStart = "";
    private String originalEnd = "";

    private String initialBranchId = "";
    private String initialBarberId = "";

    private int initialDay;

    private String initialStart = "";
    private String initialEnd = "";

    private String expectedUpdatedAt = "";

    private String baselineFingerprint = "";
    private String pendingTargetFingerprint = "";

    private boolean editMode;
    private boolean loading;
    private boolean saving;
    private boolean dataReady;
    private boolean requiresReload;
    private boolean redirectingToLogin;
    private boolean invalidIntent;
    private boolean checkIncomingVersion;
    private boolean viewsInitialized;

    private int requestVersion;

    private static final class Option {

        private final String id;
        private final String label;

        private Option(
                String id,
                String label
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

    private static final class ValidationResult {

        @Nullable
        private final WeeklyScheduleRequest request;

        @Nullable
        private final String error;

        private ValidationResult(
                @Nullable WeeklyScheduleRequest request,
                @Nullable String error
        ) {
            this.request = request;
            this.error = error;
        }

        private boolean isValid() {
            return request != null
                    && error == null;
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
                R.layout.activity_admin_shift_form
        );

        readIntentData();

        restoreState(savedInstanceState);

        initViews();

        setupWindowInsets();

        setupListeners();

        setupInitialUi();

        viewsInitialized = true;

        if (invalidIntent) {

            showLoadError(
                    "Không xác định được ca làm việc theo lịch tuần. "
                            + "Vui lòng quay lại màn hình quản lý lịch "
                            + "và chọn lại ca cần chỉnh sửa."
            );

            view(R.id.btnAdminShiftFormRetry)
                    .setVisibility(View.GONE);

            return;
        }

        loadFormData(false);
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (viewsInitialized
                && !redirectingToLogin) {

            ensureAdminSession();
        }
    }

    private void readIntentData() {

        Intent intent = getIntent();

        if (intent == null) {
            return;
        }

        editMode = intent.getBooleanExtra(
                AdminScheduleActivity.EXTRA_EDIT_MODE,
                false
        );

        selectedBranchId = firstValidId(
                intent.getStringExtra(
                        AdminScheduleActivity.EXTRA_BRANCH_ID
                ),
                intent.getStringExtra(EXTRA_BRANCH_ID)
        );

        selectedBarberId = firstValidId(
                intent.getStringExtra(
                        AdminScheduleActivity.EXTRA_BARBER_ID
                ),
                intent.getStringExtra(EXTRA_BARBER_ID)
        );

        selectedDay = intent.getIntExtra(
                AdminScheduleActivity.EXTRA_DAY_OF_WEEK,
                0
        );

        if (!isValidDay(selectedDay)) {

            selectedDay = 0;
        }

        originalDay = selectedDay;

        originalStart = safeText(
                intent.getStringExtra(
                        AdminScheduleActivity.EXTRA_ORIGINAL_START_TIME
                )
        );

        originalEnd = safeText(
                intent.getStringExtra(
                        AdminScheduleActivity.EXTRA_ORIGINAL_END_TIME
                )
        );

        expectedUpdatedAt = safeText(
                intent.getStringExtra(
                        AdminScheduleActivity.EXTRA_SCHEDULE_UPDATED_AT
                )
        );

        checkIncomingVersion =
                editMode && !expectedUpdatedAt.isEmpty();

        if (editMode) {

            selectedStart = originalStart;
            selectedEnd = originalEnd;

            invalidIntent =
                    selectedBarberId.isEmpty()
                            || selectedBranchId.isEmpty()
                            || !isValidDay(originalDay)
                            || !new WorkingShiftRequest(
                            originalStart,
                            originalEnd
                    ).isValid();
        }

        if (!safeText(
                intent.getStringExtra(EXTRA_SHIFT_ID)
        ).isEmpty() && !editMode) {

            invalidIntent = true;
        }

        if (!safeText(
                intent.getStringExtra(EXTRA_WORK_DATE)
        ).isEmpty() && selectedDay == 0) {

            invalidIntent = true;
        }

        initialBranchId = selectedBranchId;
        initialBarberId = selectedBarberId;
        initialDay = selectedDay;
        initialStart = selectedStart;
        initialEnd = selectedEnd;
    }

    private void restoreState(
            @Nullable Bundle state
    ) {
        if (state == null
                || !screenSession.getGeneration().equals(
                state.getString("session")
        )) {
            return;
        }

        selectedBranchId =
                normalizeId(
                        state.getString("branchId")
                );

        selectedBarberId =
                normalizeId(
                        state.getString("barberId")
                );

        selectedDay =
                state.getInt("dayOfWeek", 0);

        selectedStart =
                safeText(state.getString("startTime"));

        selectedEnd =
                safeText(state.getString("endTime"));

        baselineFingerprint =
                safeText(state.getString("baseline"));

        pendingTargetFingerprint =
                safeText(state.getString("pendingTarget"));

        requiresReload =
                state.getBoolean("requiresReload", false);

        checkIncomingVersion =
                state.getBoolean(
                        "checkIncomingVersion",
                        checkIncomingVersion
                );

        if (editMode) {

            selectedBranchId = initialBranchId;
            selectedBarberId = initialBarberId;
        }
    }

    private void initViews() {

        toolbar = findViewById(
                R.id.toolbarAdminShiftForm
        );

        branchDropdown = findViewById(
                R.id.actAdminShiftFormBranch
        );

        barberDropdown = findViewById(
                R.id.actAdminShiftFormBarber
        );

        dayInput = findViewById(
                R.id.edtAdminShiftFormDate
        );

        startInput = findViewById(
                R.id.edtAdminShiftFormStartTime
        );

        endInput = findViewById(
                R.id.edtAdminShiftFormEndTime
        );

        btnSave = findViewById(
                R.id.btnAdminShiftFormSave
        );

        btnBack = findViewById(
                R.id.btnAdminShiftFormBack
        );

        btnRemove = findViewById(
                R.id.btnAdminShiftFormCancelShift
        );

        btnReload = findViewById(
                R.id.btnAdminShiftFormReload
        );

        existingShiftsLayout = findViewById(
                R.id.layoutAdminShiftFormExistingShifts
        );

        branchDropdown.setSaveEnabled(false);
        barberDropdown.setSaveEnabled(false);
        dayInput.setSaveEnabled(false);
        startInput.setSaveEnabled(false);
        endInput.setSaveEnabled(false);
    }

    private void setupWindowInsets() {

        View root =
                view(R.id.adminShiftFormRoot);

        int left = root.getPaddingLeft();
        int top = root.getPaddingTop();
        int right = root.getPaddingRight();
        int bottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (v, windowInsets) -> {

                    Insets insets =
                            windowInsets.getInsets(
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

    private void setupInitialUi() {

        toolbar.setTitle(
                editMode
                        ? "Chỉnh sửa ca làm"
                        : "Thêm ca làm việc"
        );

        text(R.id.txtAdminShiftFormHeading)
                .setText(
                        editMode
                                ? "Cập nhật thông tin phân ca"
                                : "Thông tin phân ca"
                );

        text(R.id.txtAdminShiftFormDescription)
                .setText(
                        editMode
                                ? "Chỉnh sửa ca làm cố định "
                                  + "trong lịch hằng tuần."
                                : "Chọn Barber, thứ trong tuần "
                                  + "và thời gian làm việc."
                );

        text(R.id.txtAdminShiftFormBarberHint)
                .setText(
                        editMode
                                ? "Không thể thay đổi Barber "
                                  + "hoặc chi nhánh khi sửa ca."
                                : "Hiển thị Barber thuộc "
                                  + "chi nhánh đã chọn."
                );

        visible(
                R.id.layoutAdminShiftFormExistingInfo,
                editMode
        );

        visible(
                R.id.txtAdminShiftFormCode,
                false
        );

        if (editMode) {

            text(R.id.txtAdminShiftFormOriginalDay)
                    .setText(
                            "Thứ: "
                                    + formatDay(originalDay)
                    );

            text(R.id.txtAdminShiftFormOriginalTime)
                    .setText(
                            "Thời gian: "
                                    + originalStart
                                    + " – "
                                    + originalEnd
                    );
        }

        updateControls();
    }

    private void setupListeners() {

        toolbar.setNavigationOnClickListener(
                v -> attemptToLeave()
        );

        btnBack.setOnClickListener(
                v -> attemptToLeave()
        );

        btnSave.setOnClickListener(
                v -> confirmMutation(false)
        );

        btnRemove.setOnClickListener(
                v -> confirmMutation(true)
        );

        btnReload.setOnClickListener(
                v -> confirmReload()
        );

        view(R.id.btnAdminShiftFormRetry)
                .setOnClickListener(
                        v -> loadFormData(false)
                );

        branchDropdown.setOnItemClickListener(
                (parent, v, position, id) -> {

                    Object item =
                            parent.getItemAtPosition(position);

                    if (item instanceof Option
                            && canChangeBarber()) {

                        String nextId =
                                ((Option) item).id;

                        if (!selectedBranchId.equals(nextId)) {

                            restoreDropdownLabels();

                            confirmContextChange(
                                    () -> changeBranch(nextId)
                            );
                        }
                    }

                    restoreDropdownLabels();
                }
        );

        barberDropdown.setOnItemClickListener(
                (parent, v, position, id) -> {

                    Object item =
                            parent.getItemAtPosition(position);

                    if (item instanceof Option
                            && canChangeBarber()) {

                        String nextId =
                                ((Option) item).id;

                        if (!selectedBarberId.equals(nextId)) {

                            restoreDropdownLabels();

                            confirmContextChange(
                                    () -> changeBarber(nextId)
                            );
                        }
                    }

                    restoreDropdownLabels();
                }
        );

        dayInput.setOnClickListener(
                v -> showDayPicker()
        );

        startInput.setOnClickListener(
                v -> showTimePicker(true)
        );

        endInput.setOnClickListener(
                v -> showTimePicker(false)
        );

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

    private void loadFormData(
            boolean acceptLatest
    ) {
        if (loading
                || saving
                || invalidIntent
                || !ensureAdminSession()) {

            return;
        }

        int version = ++requestVersion;

        dataReady = false;
        currentSchedule = null;
        selectedBranch = null;
        selectedBarber = null;

        branches.clear();
        barbers.clear();

        hideError();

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
                                        "Dữ liệu chi nhánh "
                                                + "bị trùng hoặc không hợp lệ."
                                );

                                return;
                            }

                            branches.put(id, branch);
                        }

                        loadBarbers(
                                version,
                                acceptLatest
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
            boolean acceptLatest
    ) {
        showLoading(
                "Đang tải danh sách Barber..."
        );

        visible(
                R.id.progressAdminShiftFormBarbers,
                true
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
                                        "Dữ liệu Barber "
                                                + "bị trùng hoặc không hợp lệ."
                                );

                                return;
                            }

                            barbers.put(id, barber);
                        }

                        visible(
                                R.id.progressAdminShiftFormBarbers,
                                false
                        );

                        dataReady = true;

                        if (!resolveSelection()) {

                            return;
                        }

                        buildBranchOptions();
                        buildBarberOptions();
                        restoreDropdownLabels();

                        if (selectedBarberId.isEmpty()) {

                            showFormContent();

                            return;
                        }

                        loadSelectedContext(
                                version,
                                acceptLatest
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

    private boolean resolveSelection() {

        if (!selectedBarberId.isEmpty()) {

            BarberResponse barber =
                    barbers.get(selectedBarberId);

            if (barber == null) {

                showLoadError(
                        "Không tìm thấy Barber đã chọn. "
                                + "Vui lòng quay lại và chọn lại Barber."
                );

                return false;
            }

            String actualBranchId =
                    normalizeId(barber.getBranchId());

            if (actualBranchId.isEmpty()
                    || !branches.containsKey(actualBranchId)) {

                showLoadError(
                        "Không tìm thấy chi nhánh của Barber."
                );

                return false;
            }

            if (!selectedBranchId.isEmpty()
                    && !selectedBranchId.equals(actualBranchId)
                    && (
                    editMode
                            || !baselineFingerprint.isEmpty()
                            || !pendingTargetFingerprint.isEmpty()
            )) {

                showLoadError(
                        "Chi nhánh của Barber đã thay đổi. "
                                + "Vui lòng quay lại màn hình lịch làm việc."
                );

                return false;
            }

            selectedBranchId = actualBranchId;

            selectedBarber = barber;
        }

        if (!selectedBranchId.isEmpty()
                && !branches.containsKey(selectedBranchId)) {

            selectedBranchId = "";
            selectedBarberId = "";
        }

        selectedBranch =
                branches.get(selectedBranchId);

        return true;
    }

    private void buildBranchOptions() {

        List<BranchResponse> sorted =
                new ArrayList<>(branches.values());

        sorted.sort(
                (first, second) ->
                        safeText(first.getName())
                                .compareToIgnoreCase(
                                        safeText(second.getName())
                                )
        );

        List<Option> options =
                new ArrayList<>();

        for (BranchResponse branch : sorted) {

            String id =
                    normalizeId(branch.getId());

            String label =
                    createOptionLabel(
                            branch.getName(),
                            id,
                            branch.isActive()
                    );

            options.add(new Option(id, label));
        }

        bindOptions(
                branchDropdown,
                options
        );
    }

    private void buildBarberOptions() {

        List<BarberResponse> sorted =
                new ArrayList<>(barbers.values());

        sorted.sort(
                (first, second) ->
                        safeText(first.getName())
                                .compareToIgnoreCase(
                                        safeText(second.getName())
                                )
        );

        List<Option> options =
                new ArrayList<>();

        for (BarberResponse barber : sorted) {

            if (!selectedBranchId.equals(
                    normalizeId(barber.getBranchId())
            )) {

                continue;
            }

            String id =
                    normalizeId(barber.getId());

            String label =
                    createOptionLabel(
                            barber.getName(),
                            id,
                            barber.isActive()
                    );

            options.add(new Option(id, label));
        }

        bindOptions(
                barberDropdown,
                options
        );
    }

    private void bindOptions(
            MaterialAutoCompleteTextView dropdown,
            List<Option> options
    ) {
        ArrayAdapter<Option> adapter =
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_dropdown_item_1line,
                        options
                );

        dropdown.setAdapter(adapter);
    }

    private String createOptionLabel(
            @Nullable String name,
            String id,
            boolean active
    ) {
        String label =
                safeText(name);

        if (label.isEmpty()) {

            label = id;
        }

        if (id.length() >= 8) {

            label += " (" + id.substring(0, 8) + ")";
        }

        if (!active) {

            label += " · Ngừng hoạt động";
        }

        return label;
    }

    private void restoreDropdownLabels() {

        BranchResponse branch =
                branches.get(selectedBranchId);

        BarberResponse barber =
                barbers.get(selectedBarberId);

        branchDropdown.setText(
                branch == null
                        ? ""
                        : createOptionLabel(
                        branch.getName(),
                        selectedBranchId,
                        branch.isActive()
                ),
                false
        );

        barberDropdown.setText(
                barber == null
                        ? ""
                        : createOptionLabel(
                        barber.getName(),
                        selectedBarberId,
                        barber.isActive()
                ),
                false
        );
    }

    private void confirmContextChange(
            Runnable action
    ) {
        if (!canChangeBarber()) {
            return;
        }

        if (selectedStart.isEmpty()
                && selectedEnd.isEmpty()) {

            action.run();

            return;
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle("Thay đổi đối tượng phân ca?")
                .setMessage(
                        "Thông tin giờ bắt đầu và giờ kết thúc "
                                + "đang nhập sẽ được xóa "
                                + "khi bạn chọn chi nhánh hoặc Barber khác."
                )
                .setNegativeButton("Hủy", null)
                .setPositiveButton(
                        "Tiếp tục",
                        (dialog, which) -> {

                            if (canChangeBarber()) {

                                action.run();
                            }
                        }
                )
                .show();
    }

    private void changeBranch(
            String branchId
    ) {
        if (!branches.containsKey(branchId)) {
            return;
        }

        ++requestVersion;

        selectedBranchId = branchId;
        selectedBarberId = "";

        selectedBranch =
                branches.get(branchId);

        selectedBarber = null;

        clearScheduleContext();

        buildBarberOptions();
        restoreDropdownLabels();

        renderForm();
    }

    private void changeBarber(
            String barberId
    ) {
        BarberResponse barber =
                barbers.get(barberId);

        if (barber == null
                || !selectedBranchId.equals(
                normalizeId(barber.getBranchId())
        )) {

            return;
        }

        selectedBarberId = barberId;
        selectedBarber = barber;

        clearScheduleContext();

        restoreDropdownLabels();

        int version = ++requestVersion;

        loadSelectedContext(version, false);
    }

    private void clearScheduleContext() {

        currentSchedule = null;

        baselineFingerprint = "";
        pendingTargetFingerprint = "";

        requiresReload = false;
        checkIncomingVersion = false;

        selectedStart = "";
        selectedEnd = "";

        hideError();
    }

    private void loadSelectedContext(
            int version,
            boolean acceptLatest
    ) {
        String barberId =
                selectedBarberId;

        showLoading(
                "Đang tải thông tin Barber..."
        );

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
                        )
                                || !selectedBranchId.equals(
                                normalizeId(barber.getBranchId())
                        )) {

                            showLoadError(
                                    "Thông tin Barber hoặc chi nhánh "
                                            + "đã thay đổi. "
                                            + "Vui lòng quay lại và chọn lại."
                            );

                            return;
                        }

                        selectedBarber = barber;

                        barbers.put(barberId, barber);

                        loadSelectedBranch(
                                version,
                                acceptLatest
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

    private void loadSelectedBranch(
            int version,
            boolean acceptLatest
    ) {
        String branchId =
                selectedBranchId;

        showLoading(
                "Đang tải giờ hoạt động chi nhánh..."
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
                        if (!canHandleResult(version)) {

                            return;
                        }

                        if (!branchId.equals(
                                normalizeId(branch.getId())
                        )) {

                            showLoadError(
                                    "Thông tin chi nhánh không chính xác."
                            );

                            return;
                        }

                        selectedBranch = branch;

                        branches.put(branchId, branch);

                        loadWeeklySchedule(
                                version,
                                acceptLatest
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

    private void loadWeeklySchedule(
            int version,
            boolean acceptLatest
    ) {
        String barberId =
                selectedBarberId;

        showLoading(
                "Đang tải lịch làm việc hằng tuần..."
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
                        if (!canHandleResult(version)) {

                            return;
                        }

                        if (!isValidSchedule(schedule)) {

                            showLoadError(
                                    "Lịch làm việc trả về không hợp lệ."
                            );

                            return;
                        }

                        acceptLoadedSchedule(
                                schedule,
                                acceptLatest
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

    private void acceptLoadedSchedule(
            WeeklyScheduleResponse schedule,
            boolean acceptLatest
    ) {
        currentSchedule = schedule;

        WeeklyScheduleRequest request =
                WeeklyScheduleRequest.fromResponse(schedule);

        String latestFingerprint =
                scheduleFingerprint(schedule);

        if (!pendingTargetFingerprint.isEmpty()
                && schedule.hasConfiguredSchedule()
                && pendingTargetFingerprint.equals(
                requestFingerprint(request)
        )) {

            finishSuccessfully(
                    "Lịch làm việc hiện tại đã khớp "
                            + "với yêu cầu cập nhật trước đó."
            );

            return;
        }

        boolean incomingConflict =
                checkIncomingVersion
                        && !expectedUpdatedAt.equals(
                        safeText(schedule.getUpdatedAt())
                );

        boolean baselineConflict =
                !baselineFingerprint.isEmpty()
                        && !baselineFingerprint.equals(
                        latestFingerprint
                );

        boolean originalMissing =
                editMode
                        && !containsOriginalShift(request);

        if (originalMissing) {

            requiresReload = true;

            showFormContent();

            showError(
                    "Ca làm ban đầu không còn tồn tại. "
                            + "Vui lòng quay lại danh sách lịch "
                            + "và chọn lại ca cần chỉnh sửa."
            );

            return;
        }

        if (!acceptLatest
                && (
                incomingConflict
                        || baselineConflict
                        || requiresReload
                        || !pendingTargetFingerprint.isEmpty()
        )) {

            requiresReload = true;

            showFormContent();

            showError(
                    "Lịch làm việc đã thay đổi hoặc kết quả "
                            + "cập nhật trước đó chưa được xác nhận. "
                            + "Vui lòng kiểm tra các ca hiện tại "
                            + "và tải lại trước khi lưu."
            );

            return;
        }

        baselineFingerprint = latestFingerprint;

        pendingTargetFingerprint = "";

        requiresReload = false;
        checkIncomingVersion = false;

        buildBranchOptions();
        buildBarberOptions();
        restoreDropdownLabels();

        showFormContent();
    }

    private void showDayPicker() {

        if (!canEditFields()) {
            return;
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle("Chọn thứ trong tuần")
                .setSingleChoiceItems(
                        DAY_NAMES,
                        selectedDay >= 1
                                ? selectedDay - 1
                                : -1,
                        (dialog, which) -> {

                            if (canEditFields()) {

                                selectedDay = which + 1;

                                hideError();

                                renderForm();
                            }

                            dialog.dismiss();
                        }
                )
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void showTimePicker(
            boolean selectStart
    ) {
        if (!canEditFields()) {
            return;
        }

        String currentValue =
                selectStart
                        ? selectedStart
                        : selectedEnd;

        int minutes =
                AdminScheduleAdapter.parseTimeToMinutes(
                        currentValue
                );

        if (minutes < 0) {

            String defaultValue =
                    selectStart
                            ? selectedBranch.getOpeningTime()
                            : selectedBranch.getClosingTime();

            minutes =
                    AdminScheduleAdapter.parseTimeToMinutes(
                            defaultValue
                    );
        }

        if (minutes < 0) {

            minutes = selectStart
                    ? 8 * 60
                    : 17 * 60;
        }

        new TimePickerDialog(
                this,
                (picker, hour, minute) -> {

                    if (!canEditFields()) {
                        return;
                    }

                    String time =
                            String.format(
                                    Locale.US,
                                    "%02d:%02d",
                                    hour,
                                    minute
                            );

                    if (selectStart) {

                        selectedStart = time;

                    } else {

                        selectedEnd = time;
                    }

                    hideError();

                    renderForm();
                },
                minutes / 60,
                minutes % 60,
                true
        ).show();
    }

    private void renderForm() {

        dayInput.setText(
                isValidDay(selectedDay)
                        ? formatDay(selectedDay)
                        : ""
        );

        startInput.setText(selectedStart);
        endInput.setText(selectedEnd);

        int start =
                AdminScheduleAdapter.parseTimeToMinutes(
                        selectedStart
                );

        int end =
                AdminScheduleAdapter.parseTimeToMinutes(
                        selectedEnd
                );

        text(R.id.txtAdminShiftFormDuration)
                .setText(
                        start >= 0 && end > start
                                ? AdminScheduleAdapter.formatDuration(
                                end - start
                        )
                                : "Chưa chọn thời gian hợp lệ"
                );

        renderBranchHours();

        renderExistingShifts();

        renderValidation();

        updateControls();
    }

    private void renderBranchHours() {

        visible(
                R.id.cardAdminShiftFormBranchHours,
                selectedBranch != null
        );

        if (selectedBranch == null) {

            return;
        }

        text(R.id.txtAdminShiftFormBranchHours)
                .setText(
                        hasValidBranchHours(selectedBranch)
                                ? selectedBranch.getOpeningTime()
                                  + " – "
                                  + selectedBranch.getClosingTime()
                                : "Chưa cấu hình hợp lệ"
                );

        StringBuilder hint =
                new StringBuilder(
                        "Ca làm phải nằm trong khung giờ này."
                );

        if (!selectedBranch.isActive()) {

            hint.append(
                    "\nChi nhánh hiện đang ngừng hoạt động."
            );
        }

        if (selectedBarber != null
                && !selectedBarber.isActive()) {

            hint.append(
                    "\nBarber hiện đang ngừng hoạt động."
            );
        }

        text(R.id.txtAdminShiftFormBranchHoursHint)
                .setText(hint.toString());
    }

    private void renderExistingShifts() {

        existingShiftsLayout.removeAllViews();

        boolean available =
                currentSchedule != null
                        && isValidDay(selectedDay);

        visible(
                R.id.cardAdminShiftFormDaySchedule,
                available
        );

        if (!available) {

            return;
        }

        text(R.id.txtAdminShiftFormDayScheduleTitle)
                .setText(
                        "Các ca hiện có – "
                                + formatDay(selectedDay)
                );

        WeeklyScheduleRequest request =
                WeeklyScheduleRequest.fromResponse(
                        currentSchedule
                );

        List<WorkingShiftRequest> shifts =
                request.getShiftsForDay(selectedDay);

        text(R.id.txtAdminShiftFormDayShiftCount)
                .setText(
                        shifts.size()
                                + "/"
                                + MAX_SHIFTS_PER_DAY
                                + " ca"
                );

        visible(
                R.id.txtAdminShiftFormNoExistingShifts,
                shifts.isEmpty()
        );

        for (WorkingShiftRequest shift : shifts) {

            boolean original =
                    editMode
                            && selectedDay == originalDay
                            && originalStart.equals(
                            shift.getStartTime()
                    )
                            && originalEnd.equals(
                            shift.getEndTime()
                    );

            TextView row =
                    new TextView(this);

            row.setTextSize(14);

            row.setTextColor(
                    color(
                            original
                                    ? R.color.primary_dark
                                    : R.color.text_primary
                    )
            );

            row.setBackgroundColor(
                    color(
                            original
                                    ? R.color.primary_light
                                    : R.color.background
                    )
            );

            row.setPadding(
                    dp(12),
                    dp(12),
                    dp(12),
                    dp(12)
            );

            row.setText(
                    shift.getStartTime()
                            + " – "
                            + shift.getEndTime()
                            + (
                            original
                                    ? "\nCa đang chỉnh sửa"
                                    : ""
                    )
            );

            LinearLayout.LayoutParams params =
                    new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                    );

            params.bottomMargin = dp(6);

            existingShiftsLayout.addView(
                    row,
                    params
            );
        }
    }

    private void renderValidation() {

        if (currentSchedule == null
                || selectedDay == 0
                || selectedStart.isEmpty()
                || selectedEnd.isEmpty()) {

            visible(
                    R.id.cardAdminShiftFormValidation,
                    false
            );

            return;
        }

        ValidationResult result =
                buildMutationRequest(
                        currentSchedule,
                        false
                );

        boolean valid =
                result.isValid() && !requiresReload;

        String message =
                requiresReload
                        ? "Cần tải lại lịch trước khi lưu."
                        : valid
                          ? "Ca làm đáp ứng kiểm tra thời gian "
                            + "và cấu hình lịch tuần."
                          : result.error;

        TextView validationText =
                text(R.id.txtAdminShiftFormValidation);

        validationText.setText(message);

        validationText.setTextColor(
                color(
                        valid
                                ? R.color.success
                                : R.color.error
                )
        );

        visible(
                R.id.imgAdminShiftFormValidation,
                !valid
        );

        visible(
                R.id.cardAdminShiftFormValidation,
                true
        );
    }

    private ValidationResult buildMutationRequest(
            @Nullable WeeklyScheduleResponse schedule,
            boolean removeOnly
    ) {
        if (schedule == null
                || !isValidSchedule(schedule)) {

            return invalid(
                    "Chưa tải được lịch làm việc hiện tại."
            );
        }

        if (selectedBranch == null
                || !hasValidBranchHours(selectedBranch)) {

            return invalid(
                    "Giờ hoạt động chi nhánh chưa hợp lệ."
            );
        }

        if (removeOnly && !editMode) {

            return invalid(
                    "Không xác định được ca cần gỡ."
            );
        }

        WeeklyScheduleRequest original =
                WeeklyScheduleRequest.fromResponse(schedule);

        Map<Integer, List<WorkingShiftRequest>> workingDays =
                new TreeMap<>();

        boolean removedOriginal = false;

        for (WorkingDayRequest day
                : original.getSortedWorkingDays()) {

            List<WorkingShiftRequest> shifts =
                    new ArrayList<>();

            for (WorkingShiftRequest shift
                    : day.getSortedShifts()) {

                boolean matchesOriginal =
                        editMode
                                && day.getDayOfWeek() == originalDay
                                && originalStart.equals(
                                shift.getStartTime()
                        )
                                && originalEnd.equals(
                                shift.getEndTime()
                        );

                if (matchesOriginal
                        && !removedOriginal) {

                    removedOriginal = true;

                    continue;
                }

                shifts.add(
                        new WorkingShiftRequest(
                                shift.getStartTime(),
                                shift.getEndTime()
                        )
                );
            }

            if (!shifts.isEmpty()) {

                workingDays.put(
                        day.getDayOfWeek(),
                        shifts
                );
            }
        }

        if (editMode && !removedOriginal) {

            return invalid(
                    "Không tìm thấy ca làm ban đầu."
            );
        }

        if (!removeOnly) {

            if (!isValidDay(selectedDay)) {

                return invalid(
                        "Vui lòng chọn thứ trong tuần."
                );
            }

            WorkingShiftRequest newShift =
                    new WorkingShiftRequest(
                            selectedStart,
                            selectedEnd
                    );

            if (!newShift.isValid()) {

                return invalid(
                        "Giờ kết thúc phải sau giờ bắt đầu "
                                + "và đúng định dạng HH:mm."
                );
            }

            int opening =
                    AdminScheduleAdapter.parseTimeToMinutes(
                            selectedBranch.getOpeningTime()
                    );

            int closing =
                    AdminScheduleAdapter.parseTimeToMinutes(
                            selectedBranch.getClosingTime()
                    );

            if (newShift.getStartMinutes() < opening
                    || newShift.getEndMinutes() > closing) {

                return invalid(
                        "Ca làm phải nằm trong giờ hoạt động "
                                + selectedBranch.getOpeningTime()
                                + " – "
                                + selectedBranch.getClosingTime()
                                + "."
                );
            }

            List<WorkingShiftRequest> targetShifts =
                    workingDays.get(selectedDay);

            if (targetShifts == null) {

                targetShifts =
                        new ArrayList<>();

                workingDays.put(
                        selectedDay,
                        targetShifts
                );
            }

            if (targetShifts.size()
                    >= MAX_SHIFTS_PER_DAY) {

                return invalid(
                        "Mỗi ngày chỉ có tối đa "
                                + MAX_SHIFTS_PER_DAY
                                + " ca làm việc."
                );
            }

            for (WorkingShiftRequest existing
                    : targetShifts) {

                boolean overlaps =
                        newShift.getStartMinutes()
                                < existing.getEndMinutes()
                                && newShift.getEndMinutes()
                                > existing.getStartMinutes();

                if (overlaps) {

                    return invalid(
                            "Ca làm bị chồng lấn với ca "
                                    + existing.getStartTime()
                                    + " – "
                                    + existing.getEndTime()
                                    + "."
                    );
                }
            }

            targetShifts.add(newShift);
        }

        List<WorkingDayRequest> days =
                new ArrayList<>();

        for (Map.Entry<Integer, List<WorkingShiftRequest>> entry
                : workingDays.entrySet()) {

            if (!entry.getValue().isEmpty()) {

                days.add(
                        new WorkingDayRequest(
                                entry.getKey(),
                                entry.getValue()
                        )
                );
            }
        }

        WeeklyScheduleRequest updated =
                new WeeklyScheduleRequest(days);

        if (!updated.isValid()) {

            return invalid(
                    "Cấu hình lịch làm việc mới không hợp lệ."
            );
        }

        String branchError =
                validateAllBranchHours(updated);

        if (branchError != null) {

            return invalid(branchError);
        }

        if (!removeOnly
                && original.equals(updated)
                && schedule.hasConfiguredSchedule()) {

            return invalid(
                    "Thông tin ca làm chưa có thay đổi."
            );
        }

        return new ValidationResult(
                updated,
                null
        );
    }

    @Nullable
    private String validateAllBranchHours(
            WeeklyScheduleRequest request
    ) {
        if (selectedBranch == null
                || !hasValidBranchHours(selectedBranch)) {

            return "Giờ hoạt động chi nhánh không hợp lệ.";
        }

        int opening =
                AdminScheduleAdapter.parseTimeToMinutes(
                        selectedBranch.getOpeningTime()
                );

        int closing =
                AdminScheduleAdapter.parseTimeToMinutes(
                        selectedBranch.getClosingTime()
                );

        for (WorkingDayRequest day
                : request.getSortedWorkingDays()) {

            for (WorkingShiftRequest shift
                    : day.getSortedShifts()) {

                if (shift.getStartMinutes() < opening
                        || shift.getEndMinutes() > closing) {

                    return formatDay(day.getDayOfWeek())
                            + " còn ca "
                            + shift.getStartTime()
                            + " – "
                            + shift.getEndTime()
                            + " nằm ngoài giờ hoạt động chi nhánh. "
                            + "Vui lòng kiểm tra toàn bộ lịch.";
                }
            }
        }

        return null;
    }

    private ValidationResult invalid(
            String message
    ) {
        return new ValidationResult(
                null,
                message
        );
    }

    private boolean containsOriginalShift(
            WeeklyScheduleRequest request
    ) {
        for (WorkingShiftRequest shift
                : request.getShiftsForDay(originalDay)) {

            if (originalStart.equals(
                    shift.getStartTime()
            )
                    && originalEnd.equals(
                    shift.getEndTime()
            )) {

                return true;
            }
        }

        return false;
    }

    private void confirmMutation(
            boolean removeOnly
    ) {
        if (!canEditFields()) {

            return;
        }

        ValidationResult validation =
                buildMutationRequest(
                        currentSchedule,
                        removeOnly
                );

        if (!validation.isValid()) {

            showError(validation.error);

            return;
        }

        WeeklyScheduleRequest target =
                validation.request;

        String action =
                removeOnly
                        ? "Gỡ ca làm"
                        : editMode
                          ? "Cập nhật ca làm"
                          : "Thêm ca làm";

        String message =
                "Barber: "
                        + selectedBarber.getName()
                        + "\nChi nhánh: "
                        + selectedBranch.getName()
                        + "\n\n";

        if (removeOnly) {

            message += formatDay(originalDay)
                    + ": "
                    + originalStart
                    + " – "
                    + originalEnd;

        } else {

            if (editMode) {

                message += "Ca ban đầu: "
                        + formatDay(originalDay)
                        + ", "
                        + originalStart
                        + " – "
                        + originalEnd
                        + "\n\n";
            }

            message += "Ca mới: "
                    + formatDay(selectedDay)
                    + ", "
                    + selectedStart
                    + " – "
                    + selectedEnd;
        }

        message += "\n\nTổng số ca sau cập nhật: "
                + target.getTotalShiftCount();

        if (target.isEmptySchedule()) {

            message += "\nBarber sẽ không còn "
                    + "ca làm việc cố định trong tuần.";
        }

        message += "\n\nBackend sẽ kiểm tra "
                + "các lịch hẹn chưa hoàn thành "
                + "trước khi lưu.";

        new MaterialAlertDialogBuilder(this)
                .setTitle("Xác nhận " + action.toLowerCase(
                        new Locale("vi", "VN")
                ))
                .setMessage(message)
                .setNegativeButton("Hủy", null)
                .setPositiveButton(
                        "Xác nhận",
                        (dialog, which) -> {

                            if (canEditFields()) {

                                verifyBeforeSave(
                                        removeOnly,
                                        target
                                );
                            }
                        }
                )
                .show();
    }

    private void verifyBeforeSave(
            boolean removeOnly,
            WeeklyScheduleRequest confirmedTarget
    ) {
        if (!canEditFields()) {
            return;
        }

        int version = ++requestVersion;

        saving = true;

        hideError();

        updateControls();

        String barberId =
                selectedBarberId;

        String branchId =
                selectedBranchId;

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
                        )
                                || !branchId.equals(
                                normalizeId(barber.getBranchId())
                        )) {

                            handleSaveError(
                                    "Chi nhánh của Barber đã thay đổi. "
                                            + "Vui lòng tải lại dữ liệu.",
                                    true
                            );

                            return;
                        }

                        selectedBarber = barber;

                        verifyLatestBranch(
                                version,
                                removeOnly,
                                confirmedTarget
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (canHandleResult(version)) {

                            handleSaveError(message, false);
                        }
                    }
                }
        );
    }

    private void verifyLatestBranch(
            int version,
            boolean removeOnly,
            WeeklyScheduleRequest confirmedTarget
    ) {
        String branchId =
                selectedBranchId;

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

                            handleSaveError(
                                    "Thông tin chi nhánh không chính xác.",
                                    true
                            );

                            return;
                        }

                        selectedBranch = branch;

                        branches.put(branchId, branch);

                        verifyLatestSchedule(
                                version,
                                removeOnly,
                                confirmedTarget
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (canHandleResult(version)) {

                            handleSaveError(message, false);
                        }
                    }
                }
        );
    }

    private void verifyLatestSchedule(
            int version,
            boolean removeOnly,
            WeeklyScheduleRequest confirmedTarget
    ) {
        AdminScheduleRemoteRepository.getWeeklySchedule(
                this,
                selectedBarberId,
                new AdminScheduleRemoteRepository
                        .ResultCallback<WeeklyScheduleResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull WeeklyScheduleResponse latest
                    ) {
                        if (!canHandleResult(version)) {

                            return;
                        }

                        if (!isValidSchedule(latest)) {

                            handleSaveError(
                                    "Lịch làm việc hiện tại "
                                            + "không hợp lệ.",
                                    false
                            );

                            return;
                        }

                        WeeklyScheduleRequest latestRequest =
                                WeeklyScheduleRequest.fromResponse(
                                        latest
                                );

                        if (!baselineFingerprint.equals(
                                scheduleFingerprint(latest)
                        )) {

                            currentSchedule = latest;

                            if (latest.hasConfiguredSchedule()
                                    && latestRequest.equals(
                                    confirmedTarget
                            )) {

                                finishSuccessfully(
                                        "Lịch hiện tại đã khớp "
                                                + "với cấu hình yêu cầu."
                                );

                                return;
                            }

                            handleSaveError(
                                    "Lịch làm việc đã thay đổi "
                                            + "trên hệ thống. "
                                            + "Vui lòng kiểm tra "
                                            + "và tải lại trước khi lưu.",
                                    true
                            );

                            return;
                        }

                        currentSchedule = latest;

                        ValidationResult validated =
                                buildMutationRequest(
                                        latest,
                                        removeOnly
                                );

                        if (!validated.isValid()) {

                            handleSaveError(
                                    validated.error,
                                    false
                            );

                            return;
                        }

                        if (!confirmedTarget.equals(
                                validated.request
                        )) {

                            handleSaveError(
                                    "Cấu hình mới không còn khớp "
                                            + "với nội dung đã xác nhận.",
                                    true
                            );

                            return;
                        }

                        submitSchedule(
                                version,
                                validated.request,
                                removeOnly
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (canHandleResult(version)) {

                            handleSaveError(message, false);
                        }
                    }
                }
        );
    }

    private void submitSchedule(
            int version,
            WeeklyScheduleRequest request,
            boolean removeOnly
    ) {
        if (!saving
                || !canHandleResult(version)) {

            return;
        }

        pendingTargetFingerprint =
                requestFingerprint(request);

        AdminScheduleRemoteRepository.replaceWeeklySchedule(
                this,
                selectedBarberId,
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

                        if (!isValidSchedule(schedule)
                                || !schedule.hasConfiguredSchedule()
                                || !request.equals(
                                WeeklyScheduleRequest.fromResponse(
                                        schedule
                                )
                        )) {

                            handleSaveError(
                                    "Chưa thể xác nhận lịch làm việc "
                                            + "sau khi cập nhật.",
                                    true
                            );

                            return;
                        }

                        finishSuccessfully(
                                removeOnly
                                        ? "Đã gỡ ca làm việc thành công."
                                        : editMode
                                          ? "Đã cập nhật ca làm việc."
                                          : "Đã thêm ca làm việc thành công."
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (canHandleResult(version)) {

                            pendingTargetFingerprint = "";

                            handleSaveError(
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

                            handleSaveError(
                                    message,
                                    true
                            );
                        }
                    }
                }
        );
    }

    private void handleSaveError(
            @Nullable String message,
            boolean reloadRequired
    ) {
        saving = false;

        if (reloadRequired) {

            requiresReload = true;
        }

        String error =
                safeText(message);

        if (error.isEmpty()) {

            error =
                    "Không thể cập nhật lịch làm việc.";
        }

        renderForm();

        showError(error);

        new MaterialAlertDialogBuilder(this)
                .setTitle(
                        reloadRequired
                                ? "Cần kiểm tra lại lịch"
                                : "Không thể lưu lịch làm việc"
                )
                .setMessage(error)
                .setPositiveButton("Đã hiểu", null)
                .show();
    }

    private void confirmReload() {

        if (loading
                || saving
                || !ensureAdminSession()) {

            return;
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle("Tải lại lịch làm việc?")
                .setMessage(
                        "Hệ thống sẽ tải cấu hình mới nhất "
                                + "từ Backend. Thứ và giờ đang nhập "
                                + "được giữ lại để bạn kiểm tra. "
                                + "Nếu ca ban đầu không còn tồn tại, "
                                + "bạn cần quay lại danh sách lịch."
                )
                .setNegativeButton("Hủy", null)
                .setPositiveButton(
                        "Tải lại",
                        (dialog, which) ->
                                loadFormData(true)
                )
                .show();
    }

    private boolean canChangeBarber() {

        return !editMode
                && dataReady
                && !loading
                && !saving
                && !requiresReload
                && ensureAdminSession();
    }

    private boolean canEditFields() {

        return dataReady
                && currentSchedule != null
                && selectedBarber != null
                && selectedBranch != null
                && !loading
                && !saving
                && !requiresReload
                && ensureAdminSession();
    }

    private void updateControls() {

        boolean idle =
                !loading && !saving;

        boolean editable =
                idle
                        && dataReady
                        && currentSchedule != null
                        && selectedBranch != null
                        && selectedBarber != null
                        && !requiresReload;

        boolean canChoose =
                idle
                        && dataReady
                        && !editMode
                        && !requiresReload;

        branchDropdown.setEnabled(
                canChoose && !branches.isEmpty()
        );

        barberDropdown.setEnabled(
                canChoose
                        && !selectedBranchId.isEmpty()
                        && barberDropdown.getAdapter() != null
                        && barberDropdown.getAdapter().getCount() > 0
        );

        dayInput.setEnabled(editable);
        startInput.setEnabled(editable);
        endInput.setEnabled(editable);

        btnSave.setEnabled(
                editable
                        && buildMutationRequest(
                        currentSchedule,
                        false
                ).isValid()
        );

        btnRemove.setEnabled(
                editable
                        && editMode
                        && buildMutationRequest(
                        currentSchedule,
                        true
                ).isValid()
        );

        visible(
                R.id.btnAdminShiftFormCancelShift,
                editMode
        );

        btnSave.setText(
                saving
                        ? "Đang xử lý..."
                        : editMode
                          ? "Lưu thay đổi"
                          : "Lưu ca làm việc"
        );

        btnBack.setEnabled(!saving);

        btnReload.setEnabled(idle);

        visible(
                R.id.btnAdminShiftFormReload,
                requiresReload && idle
        );

        visible(
                R.id.progressAdminShiftFormSaving,
                saving
        );

        visible(
                R.id.progressAdminShiftFormSchedule,
                false
        );

        view(R.id.btnAdminShiftFormRetry)
                .setEnabled(
                        idle && !invalidIntent
                );
    }

    private void showLoading(
            String message
    ) {
        loading = true;

        text(R.id.txtAdminShiftFormLoadingMessage)
                .setText(message);

        visible(
                R.id.layoutAdminShiftFormLoading,
                true
        );

        visible(
                R.id.layoutAdminShiftFormError,
                false
        );

        visible(
                R.id.scrollAdminShiftFormContent,
                false
        );

        updateControls();
    }

    private void showFormContent() {

        loading = false;

        visible(
                R.id.layoutAdminShiftFormLoading,
                false
        );

        visible(
                R.id.layoutAdminShiftFormError,
                false
        );

        visible(
                R.id.scrollAdminShiftFormContent,
                true
        );

        visible(
                R.id.progressAdminShiftFormBarbers,
                false
        );

        renderForm();
    }

    private void showLoadError(
            String message
    ) {
        loading = false;
        saving = false;
        dataReady = false;

        text(R.id.txtAdminShiftFormLoadError)
                .setText(message);

        visible(
                R.id.layoutAdminShiftFormLoading,
                false
        );

        visible(
                R.id.layoutAdminShiftFormError,
                true
        );

        visible(
                R.id.scrollAdminShiftFormContent,
                false
        );

        visible(
                R.id.progressAdminShiftFormBarbers,
                false
        );

        updateControls();
    }

    private void showError(
            @Nullable String message
    ) {
        text(R.id.txtAdminShiftFormError)
                .setText(
                        safeText(message)
                );

        visible(
                R.id.txtAdminShiftFormError,
                true
        );
    }

    private void hideError() {

        text(R.id.txtAdminShiftFormError)
                .setText("");

        visible(
                R.id.txtAdminShiftFormError,
                false
        );
    }

    private boolean hasUnsavedChanges() {

        return !selectedBranchId.equals(initialBranchId)
                || !selectedBarberId.equals(initialBarberId)
                || selectedDay != initialDay
                || !selectedStart.equals(initialStart)
                || !selectedEnd.equals(initialEnd)
                || requiresReload
                || !pendingTargetFingerprint.isEmpty();
    }

    private void attemptToLeave() {

        if (saving) {

            Toast.makeText(
                    this,
                    "Đang xử lý yêu cầu cập nhật lịch.",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        if (!hasUnsavedChanges()) {

            finish();

            return;
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle("Rời khỏi biểu mẫu?")
                .setMessage(
                        requiresReload
                                || !pendingTargetFingerprint.isEmpty()
                                ? "Kết quả cập nhật cần được kiểm tra lại. "
                                  + "Bạn có muốn quay lại danh sách lịch?"
                                : "Thông tin chưa lưu sẽ bị loại bỏ. "
                                  + "Bạn có muốn quay lại?"
                )
                .setNegativeButton(
                        "Ở lại",
                        null
                )
                .setPositiveButton(
                        "Quay lại",
                        (dialog, which) -> finish()
                )
                .show();
    }

    private void finishSuccessfully(
            String message
    ) {
        saving = false;
        loading = false;

        requiresReload = false;

        pendingTargetFingerprint = "";

        Intent result = new Intent();

        result.putExtra(
                EXTRA_BARBER_ID,
                selectedBarberId
        );

        result.putExtra(
                EXTRA_BRANCH_ID,
                selectedBranchId
        );

        result.putExtra(
                AdminScheduleActivity.EXTRA_BARBER_ID,
                selectedBarberId
        );

        result.putExtra(
                AdminScheduleActivity.EXTRA_BRANCH_ID,
                selectedBranchId
        );

        setResult(RESULT_OK, result);

        Toast.makeText(
                this,
                message,
                Toast.LENGTH_SHORT
        ).show();

        finish();
    }

    private String requestFingerprint(
            WeeklyScheduleRequest request
    ) {
        StringBuilder result =
                new StringBuilder("W");

        for (WorkingDayRequest day
                : request.getSortedWorkingDays()) {

            result.append("|")
                    .append(day.getDayOfWeek());

            for (WorkingShiftRequest shift
                    : day.getSortedShifts()) {

                result.append(":")
                        .append(shift.getStartTime())
                        .append("-")
                        .append(shift.getEndTime());
            }
        }

        return result.toString();
    }

    private String scheduleFingerprint(
            WeeklyScheduleResponse schedule
    ) {
        return schedule.hasConfiguredSchedule()
                + "|"
                + safeText(schedule.getUpdatedAt())
                + "|"
                + requestFingerprint(
                WeeklyScheduleRequest.fromResponse(
                        schedule
                )
        );
    }

    private boolean isValidSchedule(
            @Nullable WeeklyScheduleResponse schedule
    ) {
        return schedule != null
                && schedule.isValid()
                && selectedBarberId.equals(
                normalizeId(schedule.getBarberId())
        );
    }

    private boolean hasValidBranchHours(
            BranchResponse branch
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

    private boolean isValidDay(int day) {

        return day >= 1 && day <= 7;
    }

    private String formatDay(int day) {

        return isValidDay(day)
                ? DAY_NAMES[day - 1]
                : "Chưa xác định";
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

    private String firstValidId(
            @Nullable String first,
            @Nullable String second
    ) {
        String result =
                normalizeId(first);

        return result.isEmpty()
                ? normalizeId(second)
                : result;
    }

    private String normalizeId(
            @Nullable String value
    ) {
        String normalized =
                safeText(value);

        return UUID_PATTERN.matcher(normalized).matches()
                ? normalized.toLowerCase(Locale.ROOT)
                : "";
    }

    private String safeText(
            @Nullable String value
    ) {
        return value == null
                ? ""
                : value.trim();
    }

    private View view(int resourceId) {

        return findViewById(resourceId);
    }

    private TextView text(int resourceId) {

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

    private int color(int resourceId) {

        return ContextCompat.getColor(
                this,
                resourceId
        );
    }

    private int dp(int value) {

        return Math.round(
                value
                        * getResources()
                        .getDisplayMetrics().density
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
                "session",
                screenSession.getGeneration()
        );

        outState.putString(
                "branchId",
                selectedBranchId
        );

        outState.putString(
                "barberId",
                selectedBarberId
        );

        outState.putInt(
                "dayOfWeek",
                selectedDay
        );

        outState.putString(
                "startTime",
                selectedStart
        );

        outState.putString(
                "endTime",
                selectedEnd
        );

        outState.putString(
                "baseline",
                baselineFingerprint
        );

        outState.putString(
                "pendingTarget",
                pendingTargetFingerprint
        );

        outState.putBoolean(
                "requiresReload",
                requiresReload
                        || !pendingTargetFingerprint.isEmpty()
        );

        outState.putBoolean(
                "checkIncomingVersion",
                checkIncomingVersion
        );
    }

    @Override
    protected void onDestroy() {

        ++requestVersion;

        super.onDestroy();
    }
}
