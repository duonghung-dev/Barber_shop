
package com.example.barber_shop.ui.admin.schedule;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.NestedScrollView;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.model.Barber;
import com.example.barber_shop.data.model.Branch;
import com.example.barber_shop.data.model.WorkShift;
import com.example.barber_shop.data.repository.BarberRepository;
import com.example.barber_shop.data.repository.BranchRepository;
import com.example.barber_shop.data.repository.WorkShiftRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AdminShiftFormActivity extends AppCompatActivity {

    public static final String EXTRA_SHIFT_ID = "extra_admin_shift_id";
    public static final String EXTRA_BRANCH_ID = "extra_admin_shift_branch_id";
    public static final String EXTRA_BARBER_ID = "extra_admin_shift_barber_id";
    public static final String EXTRA_WORK_DATE = "extra_admin_shift_work_date";

    private static final String STATE_BRANCH_ID = "state_shift_form_branch_id";
    private static final String STATE_BARBER_ID = "state_shift_form_barber_id";
    private static final String STATE_WORK_DATE = "state_shift_form_work_date";
    private static final String STATE_START_TIME = "state_shift_form_start_time";
    private static final String STATE_END_TIME = "state_shift_form_end_time";

    private static final Locale VIETNAM_LOCALE = new Locale("vi", "VN");

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final List<Branch> branches = new ArrayList<>();
    private final List<Barber> barbers = new ArrayList<>();
    private final List<SelectionOption> branchOptions = new ArrayList<>();
    private final List<SelectionOption> barberOptions = new ArrayList<>();

    private SessionManager sessionManager;

    private MaterialToolbar toolbarAdminShiftForm;
    private NestedScrollView scrollAdminShiftFormContent;

    private MaterialAutoCompleteTextView actAdminShiftFormBranch;
    private MaterialAutoCompleteTextView actAdminShiftFormBarber;

    private TextInputLayout tilAdminShiftFormBranch;
    private TextInputLayout tilAdminShiftFormBarber;
    private TextInputLayout tilAdminShiftFormDate;
    private TextInputLayout tilAdminShiftFormStartTime;
    private TextInputLayout tilAdminShiftFormEndTime;

    private TextInputEditText edtAdminShiftFormDate;
    private TextInputEditText edtAdminShiftFormStartTime;
    private TextInputEditText edtAdminShiftFormEndTime;

    private TextView txtAdminShiftFormDescription;
    private TextView txtAdminShiftFormBarberHint;
    private TextView txtAdminShiftFormDuration;
    private TextView txtAdminShiftFormCode;
    private TextView txtAdminShiftFormStatus;
    private TextView txtAdminShiftFormError;

    private MaterialCardView layoutAdminShiftFormExistingInfo;

    private MaterialButton btnAdminShiftFormSave;
    private MaterialButton btnAdminShiftFormBack;
    private MaterialButton btnAdminShiftFormCancelShift;
    private ProgressBar progressAdminShiftFormSaving;

    private String editingShiftId = "";
    private String selectedBranchId = "";
    private String selectedBarberId = "";
    private String selectedWorkDate = "";
    private String selectedStartTime = "";
    private String selectedEndTime = "";

    @Nullable
    private WorkShift currentShift;

    private boolean editMode;
    private boolean restoredState;
    private boolean formReady;
    private boolean processing;
    private boolean redirectingToLogin;

    private static final class SelectionOption {

        private final String id;
        private final String label;

        private SelectionOption(String id, String label) {
            this.id = id;
            this.label = label;
        }
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);

        if (!ensureAdminSession()) {
            return;
        }

        readIntentData(savedInstanceState);

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_admin_shift_form);

        setupWindowInsets();
        initViews();
        setupListeners();
        setupInitialState();
        loadFormData();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (!redirectingToLogin && sessionManager != null) {
            ensureAdminSession();
        }
    }

    private void readIntentData(@Nullable Bundle savedInstanceState) {
        Intent intent = getIntent();

        String incomingShiftId = normalize(
                intent.getStringExtra(EXTRA_SHIFT_ID)
        );

        editingShiftId = incomingShiftId == null ? "" : incomingShiftId;
        editMode = !editingShiftId.isEmpty();

        if (savedInstanceState != null) {
            restoredState = true;

            selectedBranchId = safeText(
                    savedInstanceState.getString(STATE_BRANCH_ID)
            );
            selectedBarberId = safeText(
                    savedInstanceState.getString(STATE_BARBER_ID)
            );
            selectedWorkDate = safeText(
                    savedInstanceState.getString(STATE_WORK_DATE)
            );
            selectedStartTime = safeText(
                    savedInstanceState.getString(STATE_START_TIME)
            );
            selectedEndTime = safeText(
                    savedInstanceState.getString(STATE_END_TIME)
            );
        } else {
            selectedBranchId = safeText(
                    intent.getStringExtra(EXTRA_BRANCH_ID)
            );
            selectedBarberId = safeText(
                    intent.getStringExtra(EXTRA_BARBER_ID)
            );
            selectedWorkDate = safeText(
                    intent.getStringExtra(EXTRA_WORK_DATE)
            );
        }
    }

    private void setupWindowInsets() {
        View root = findViewById(R.id.adminShiftFormRoot);

        int initialLeft = root.getPaddingLeft();
        int initialTop = root.getPaddingTop();
        int initialRight = root.getPaddingRight();
        int initialBottom = root.getPaddingBottom();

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
        toolbarAdminShiftForm = findViewById(
                R.id.toolbarAdminShiftForm
        );

        scrollAdminShiftFormContent = findViewById(
                R.id.scrollAdminShiftFormContent
        );

        actAdminShiftFormBranch = findViewById(
                R.id.actAdminShiftFormBranch
        );

        actAdminShiftFormBarber = findViewById(
                R.id.actAdminShiftFormBarber
        );

        tilAdminShiftFormBranch = findViewById(
                R.id.tilAdminShiftFormBranch
        );

        tilAdminShiftFormBarber = findViewById(
                R.id.tilAdminShiftFormBarber
        );

        tilAdminShiftFormDate = findViewById(
                R.id.tilAdminShiftFormDate
        );

        tilAdminShiftFormStartTime = findViewById(
                R.id.tilAdminShiftFormStartTime
        );

        tilAdminShiftFormEndTime = findViewById(
                R.id.tilAdminShiftFormEndTime
        );

        edtAdminShiftFormDate = findViewById(
                R.id.edtAdminShiftFormDate
        );

        edtAdminShiftFormStartTime = findViewById(
                R.id.edtAdminShiftFormStartTime
        );

        edtAdminShiftFormEndTime = findViewById(
                R.id.edtAdminShiftFormEndTime
        );

        txtAdminShiftFormDescription = findViewById(
                R.id.txtAdminShiftFormDescription
        );

        txtAdminShiftFormBarberHint = findViewById(
                R.id.txtAdminShiftFormBarberHint
        );

        txtAdminShiftFormDuration = findViewById(
                R.id.txtAdminShiftFormDuration
        );

        txtAdminShiftFormCode = findViewById(
                R.id.txtAdminShiftFormCode
        );

        txtAdminShiftFormStatus = findViewById(
                R.id.txtAdminShiftFormStatus
        );

        txtAdminShiftFormError = findViewById(
                R.id.txtAdminShiftFormError
        );

        layoutAdminShiftFormExistingInfo = findViewById(
                R.id.layoutAdminShiftFormExistingInfo
        );

        btnAdminShiftFormSave = findViewById(
                R.id.btnAdminShiftFormSave
        );

        btnAdminShiftFormBack = findViewById(
                R.id.btnAdminShiftFormBack
        );

        btnAdminShiftFormCancelShift = findViewById(
                R.id.btnAdminShiftFormCancelShift
        );

        progressAdminShiftFormSaving = findViewById(
                R.id.progressAdminShiftFormSaving
        );
    }

    private void setupListeners() {
        toolbarAdminShiftForm.setNavigationOnClickListener(
                view -> finish()
        );

        btnAdminShiftFormBack.setOnClickListener(
                view -> finish()
        );

        actAdminShiftFormBranch.setOnItemClickListener(
                (parent, view, position, id) -> {
                    if (processing || editMode || !formReady) {
                        restoreDropdownLabels();
                        return;
                    }

                    if (position < 0 || position >= branchOptions.size()) {
                        restoreDropdownLabels();
                        return;
                    }

                    String nextBranchId = branchOptions.get(position).id;

                    if (!nextBranchId.equalsIgnoreCase(selectedBranchId)) {
                        selectedBranchId = nextBranchId;
                        selectedBarberId = "";

                        tilAdminShiftFormBranch.setError(null);
                        tilAdminShiftFormBarber.setError(null);

                        buildBarberOptions();
                    }

                    restoreDropdownLabels();
                    clearGeneralError();
                }
        );

        actAdminShiftFormBarber.setOnItemClickListener(
                (parent, view, position, id) -> {
                    if (processing || editMode || !formReady) {
                        restoreDropdownLabels();
                        return;
                    }

                    if (position < 0 || position >= barberOptions.size()) {
                        restoreDropdownLabels();
                        return;
                    }

                    selectedBarberId = barberOptions.get(position).id;
                    tilAdminShiftFormBarber.setError(null);

                    restoreDropdownLabels();
                    clearGeneralError();
                }
        );

        edtAdminShiftFormDate.setOnClickListener(
                view -> showDatePicker()
        );

        edtAdminShiftFormStartTime.setOnClickListener(
                view -> showTimePicker(true)
        );

        edtAdminShiftFormEndTime.setOnClickListener(
                view -> showTimePicker(false)
        );

        btnAdminShiftFormSave.setOnClickListener(
                view -> saveShift()
        );

        btnAdminShiftFormCancelShift.setOnClickListener(
                view -> confirmCancelShift()
        );
    }

    private void setupInitialState() {
        toolbarAdminShiftForm.setTitle(
                editMode ? "Chỉnh sửa ca làm" : "Thêm ca làm việc"
        );

        txtAdminShiftFormDescription.setText(
                editMode
                        ? "Cập nhật ngày và thời gian làm việc của ca đã phân công."
                        : "Chọn chi nhánh, Barber, ngày và khung giờ làm việc."
        );

        txtAdminShiftFormBarberHint.setText(
                editMode
                        ? "Không thể đổi Barber hoặc chi nhánh của ca hiện tại."
                        : "Chỉ hiển thị Barber đang hoạt động thuộc chi nhánh đã chọn."
        );

        btnAdminShiftFormSave.setText(
                editMode ? "Lưu thay đổi" : "Lưu ca làm việc"
        );

        layoutAdminShiftFormExistingInfo.setVisibility(
                editMode ? View.VISIBLE : View.GONE
        );

        btnAdminShiftFormCancelShift.setVisibility(View.GONE);

        updateDateTimeFields();
        clearGeneralError();
        setProcessing(false);
    }

    private void loadFormData() {
        if (!ensureAdminSession() || executor.isShutdown()) {
            return;
        }

        formReady = false;
        setProcessing(true);

        executor.execute(() -> {
            try {
                List<Branch> loadedBranches =
                        BranchRepository.getManagedBranches(
                                getApplicationContext()
                        );

                List<Barber> loadedBarbers =
                        BarberRepository.getManagedBarbers(
                                getApplicationContext()
                        );

                WorkShift loadedShift = null;

                if (editMode) {
                    loadedShift = WorkShiftRepository.findManagedById(
                            getApplicationContext(),
                            editingShiftId
                    );
                }

                WorkShift finalLoadedShift = loadedShift;

                runOnUiThread(() -> {
                    if (!canUpdateUi()) {
                        return;
                    }

                    if (!ensureAdminSession()) {
                        return;
                    }

                    if (editMode && finalLoadedShift == null) {
                        formReady = false;
                        setProcessing(false);
                        showLoadError(
                                "Không tìm thấy ca làm việc cần chỉnh sửa."
                        );
                        return;
                    }

                    branches.clear();
                    branches.addAll(loadedBranches);

                    barbers.clear();
                    barbers.addAll(loadedBarbers);

                    currentShift = finalLoadedShift;

                    if (editMode && currentShift != null) {
                        selectedBranchId = currentShift.getBranchId();
                        selectedBarberId = currentShift.getBarberId();

                        if (!restoredState) {
                            selectedWorkDate = currentShift.getWorkDate();
                            selectedStartTime = currentShift.getStartTime();
                            selectedEndTime = currentShift.getEndTime();
                        }
                    }

                    buildBranchOptions();
                    buildBarberOptions();
                    restoreDropdownLabels();
                    updateDateTimeFields();
                    updateExistingShiftInfo();

                    formReady = true;
                    setProcessing(false);
                });

            } catch (RuntimeException exception) {
                runOnUiThread(() -> {
                    if (!canUpdateUi()) {
                        return;
                    }

                    formReady = false;
                    setProcessing(false);

                    showLoadError(
                            "Không thể tải thông tin phân ca. Vui lòng thử lại."
                    );
                });
            }
        });
    }

    private void buildBranchOptions() {
        branchOptions.clear();

        List<Branch> availableBranches = new ArrayList<>();

        for (Branch branch : branches) {
            if (branch == null || normalize(branch.getId()) == null) {
                continue;
            }

            if (branch.isActive()
                    || (editMode
                    && branch.getId().equalsIgnoreCase(selectedBranchId))) {
                availableBranches.add(branch);
            }
        }

        Collections.sort(
                availableBranches,
                (first, second) -> displayName(
                        first.getName(),
                        first.getId()
                ).compareToIgnoreCase(
                        displayName(second.getName(), second.getId())
                )
        );

        boolean selectedFound = false;

        for (Branch branch : availableBranches) {
            String id = branch.getId().trim();

            String label = displayName(branch.getName(), id)
                    + " (" + id + ")";

            if (!branch.isActive()) {
                label += " - Ngừng hoạt động";
            }

            branchOptions.add(new SelectionOption(id, label));

            if (id.equalsIgnoreCase(selectedBranchId)) {
                selectedFound = true;
                selectedBranchId = id;
            }
        }

        if (editMode && !selectedFound && !selectedBranchId.isEmpty()) {
            branchOptions.add(
                    new SelectionOption(
                            selectedBranchId,
                            "Chi nhánh (" + selectedBranchId + ")"
                    )
            );
        } else if (!editMode && !selectedFound) {
            selectedBranchId = "";
            selectedBarberId = "";
        }

        updateDropdown(
                actAdminShiftFormBranch,
                branchOptions
        );
    }

    private void buildBarberOptions() {
        barberOptions.clear();

        List<Barber> availableBarbers = new ArrayList<>();

        for (Barber barber : barbers) {
            if (barber == null || normalize(barber.getId()) == null) {
                continue;
            }

            if (!selectedBranchId.equalsIgnoreCase(
                    safeText(barber.getBranchId())
            )) {
                continue;
            }

            if (barber.isActive()
                    || (editMode
                    && barber.getId().equalsIgnoreCase(selectedBarberId))) {
                availableBarbers.add(barber);
            }
        }

        Collections.sort(
                availableBarbers,
                (first, second) -> displayName(
                        first.getName(),
                        first.getId()
                ).compareToIgnoreCase(
                        displayName(second.getName(), second.getId())
                )
        );

        boolean selectedFound = false;

        for (Barber barber : availableBarbers) {
            String id = barber.getId().trim();

            String label = displayName(barber.getName(), id)
                    + " (" + id + ")";

            if (!barber.isActive()) {
                label += " - Ngừng hoạt động";
            }

            barberOptions.add(new SelectionOption(id, label));

            if (id.equalsIgnoreCase(selectedBarberId)) {
                selectedFound = true;
                selectedBarberId = id;
            }
        }

        if (editMode && !selectedFound && !selectedBarberId.isEmpty()) {
            barberOptions.add(
                    new SelectionOption(
                            selectedBarberId,
                            "Barber (" + selectedBarberId + ")"
                    )
            );
        } else if (!editMode && !selectedFound) {
            selectedBarberId = "";
        }

        updateDropdown(
                actAdminShiftFormBarber,
                barberOptions
        );

        restoreDropdownLabels();
    }

    private void updateDropdown(
            @NonNull MaterialAutoCompleteTextView dropdown,
            @NonNull List<SelectionOption> options
    ) {
        List<String> labels = new ArrayList<>();

        for (SelectionOption option : options) {
            labels.add(option.label);
        }

        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_list_item_1,
                labels
        );

        dropdown.setAdapter(adapter);
    }

    private void restoreDropdownLabels() {
        actAdminShiftFormBranch.setText(
                findOptionLabel(branchOptions, selectedBranchId),
                false
        );

        actAdminShiftFormBarber.setText(
                findOptionLabel(barberOptions, selectedBarberId),
                false
        );
    }

    private String findOptionLabel(
            @NonNull List<SelectionOption> options,
            @NonNull String selectedId
    ) {
        if (selectedId.isEmpty()) {
            return "";
        }

        for (SelectionOption option : options) {
            if (option.id.equalsIgnoreCase(selectedId)) {
                return option.label;
            }
        }

        return "";
    }

    private void showDatePicker() {
        if (!canEditSchedule()) {
            return;
        }

        Calendar calendar = Calendar.getInstance();

        if (WorkShift.isValidDate(selectedWorkDate)) {
            try {
                SimpleDateFormat formatter = new SimpleDateFormat(
                        "yyyy-MM-dd",
                        Locale.US
                );
                formatter.setLenient(false);

                Date date = formatter.parse(selectedWorkDate);

                if (date != null) {
                    calendar.setTime(date);
                }
            } catch (ParseException ignored) {
            }
        }

        DatePickerDialog dialog = new DatePickerDialog(
                this,
                (datePicker, year, month, dayOfMonth) -> {
                    selectedWorkDate = String.format(
                            Locale.US,
                            "%04d-%02d-%02d",
                            year,
                            month + 1,
                            dayOfMonth
                    );

                    tilAdminShiftFormDate.setError(null);
                    updateDateTimeFields();
                    clearGeneralError();
                },
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)
        );

        dialog.show();
    }

    private void showTimePicker(boolean selectStartTime) {
        if (!canEditSchedule()) {
            return;
        }

        String currentValue = selectStartTime
                ? selectedStartTime
                : selectedEndTime;

        int currentMinutes = WorkShift.timeToMinutes(currentValue);

        int initialHour = currentMinutes >= 0
                ? currentMinutes / 60
                : (selectStartTime ? 8 : 12);

        int initialMinute = currentMinutes >= 0
                ? currentMinutes % 60
                : 0;

        TimePickerDialog dialog = new TimePickerDialog(
                this,
                (timePicker, hourOfDay, minute) -> {
                    String selectedTime = String.format(
                            Locale.US,
                            "%02d:%02d",
                            hourOfDay,
                            minute
                    );

                    if (selectStartTime) {
                        selectedStartTime = selectedTime;
                        tilAdminShiftFormStartTime.setError(null);
                    } else {
                        selectedEndTime = selectedTime;
                        tilAdminShiftFormEndTime.setError(null);
                    }

                    updateDateTimeFields();
                    clearGeneralError();
                },
                initialHour,
                initialMinute,
                true
        );

        dialog.show();
    }

    private void updateDateTimeFields() {
        edtAdminShiftFormDate.setText(
                formatDisplayDate(selectedWorkDate)
        );

        edtAdminShiftFormStartTime.setText(
                selectedStartTime
        );

        edtAdminShiftFormEndTime.setText(
                selectedEndTime
        );

        updateDuration();
    }

    private void updateDuration() {
        int start = WorkShift.timeToMinutes(selectedStartTime);
        int end = WorkShift.timeToMinutes(selectedEndTime);

        if (start < 0 || end < 0) {
            txtAdminShiftFormDuration.setText(
                    "Chưa chọn thời gian"
            );
            return;
        }

        if (start >= end) {
            txtAdminShiftFormDuration.setText(
                    "Giờ kết thúc phải sau giờ bắt đầu"
            );
            return;
        }

        int durationMinutes = end - start;
        int hours = durationMinutes / 60;
        int minutes = durationMinutes % 60;

        String durationText;

        if (hours == 0) {
            durationText = minutes + " phút";
        } else if (minutes == 0) {
            durationText = hours + " giờ";
        } else {
            durationText = hours + " giờ " + minutes + " phút";
        }

        txtAdminShiftFormDuration.setText(durationText);
    }

    private void updateExistingShiftInfo() {
        if (!editMode || currentShift == null) {
            layoutAdminShiftFormExistingInfo.setVisibility(View.GONE);
            return;
        }

        layoutAdminShiftFormExistingInfo.setVisibility(View.VISIBLE);

        txtAdminShiftFormCode.setText(
                "Mã ca: " + currentShift.getShiftId()
        );

        txtAdminShiftFormStatus.setText(
                "Trạng thái: " + currentShift.getStatusDisplayName()
        );

        btnAdminShiftFormCancelShift.setVisibility(
                currentShift.isScheduled()
                        ? View.VISIBLE
                        : View.GONE
        );

        if (currentShift.isCancelled()) {
            showGeneralError(
                    "Ca làm này đã được hủy và không thể chỉnh sửa."
            );
        }
    }

    private boolean validateForm() {
        clearFieldErrors();
        clearGeneralError();

        if (selectedBranchId.isEmpty()) {
            tilAdminShiftFormBranch.setError(
                    "Vui lòng chọn chi nhánh."
            );
            return false;
        }

        Branch branch = findBranchById(selectedBranchId);

        if (branch == null || !branch.isActive()) {
            tilAdminShiftFormBranch.setError(
                    "Chi nhánh không tồn tại hoặc đã ngừng hoạt động."
            );
            return false;
        }

        if (selectedBarberId.isEmpty()) {
            tilAdminShiftFormBarber.setError(
                    "Vui lòng chọn Barber."
            );
            return false;
        }

        Barber barber = findBarberById(selectedBarberId);

        if (barber == null || !barber.isActive()) {
            tilAdminShiftFormBarber.setError(
                    "Barber không tồn tại hoặc đã ngừng hoạt động."
            );
            return false;
        }

        if (!selectedBranchId.equalsIgnoreCase(
                safeText(barber.getBranchId())
        )) {
            tilAdminShiftFormBarber.setError(
                    "Barber không thuộc chi nhánh đã chọn."
            );
            return false;
        }

        if (!WorkShift.isValidDate(selectedWorkDate)) {
            tilAdminShiftFormDate.setError(
                    "Vui lòng chọn ngày làm việc hợp lệ."
            );
            return false;
        }

        int startMinutes = WorkShift.timeToMinutes(
                selectedStartTime
        );

        if (startMinutes < 0) {
            tilAdminShiftFormStartTime.setError(
                    "Vui lòng chọn giờ bắt đầu hợp lệ."
            );
            return false;
        }

        int endMinutes = WorkShift.timeToMinutes(
                selectedEndTime
        );

        if (endMinutes < 0) {
            tilAdminShiftFormEndTime.setError(
                    "Vui lòng chọn giờ kết thúc hợp lệ."
            );
            return false;
        }

        if (startMinutes >= endMinutes) {
            tilAdminShiftFormEndTime.setError(
                    "Giờ kết thúc phải sau giờ bắt đầu."
            );
            return false;
        }

        return true;
    }

    private void saveShift() {
        if (!ensureAdminSession()
                || processing
                || !formReady
                || !canEditSchedule()) {
            return;
        }

        if (!validateForm()) {
            return;
        }

        setProcessing(true);

        final String branchId = selectedBranchId;
        final String barberId = selectedBarberId;
        final String workDate = selectedWorkDate;
        final String startTime = selectedStartTime;
        final String endTime = selectedEndTime;
        final String shiftId = editingShiftId;

        executor.execute(() -> {
            try {
                WorkShiftRepository.ShiftResult result;

                if (editMode) {
                    result = WorkShiftRepository.updateManagedShift(
                            getApplicationContext(),
                            shiftId,
                            branchId,
                            workDate,
                            startTime,
                            endTime
                    );
                } else {
                    result = WorkShiftRepository.addManagedShift(
                            getApplicationContext(),
                            barberId,
                            branchId,
                            workDate,
                            startTime,
                            endTime
                    );
                }

                runOnUiThread(() -> handleShiftResult(result));

            } catch (RuntimeException exception) {
                runOnUiThread(() -> {
                    if (!canUpdateUi()) {
                        return;
                    }

                    setProcessing(false);
                    showGeneralError(
                            "Không thể lưu ca làm việc. Vui lòng thử lại."
                    );
                });
            }
        });
    }

    private void confirmCancelShift() {
        if (!ensureAdminSession()
                || processing
                || !editMode
                || currentShift == null
                || !currentShift.isScheduled()) {
            return;
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle("Xác nhận hủy ca làm")
                .setMessage(
                        "Bạn có chắc chắn muốn hủy ca làm này?\n\n"
                                + "Ca làm sẽ được chuyển sang trạng thái Đã hủy "
                                + "và vẫn được giữ trong lịch sử."
                )
                .setNegativeButton(
                        "Quay lại",
                        (dialog, which) -> dialog.dismiss()
                )
                .setPositiveButton(
                        "Hủy ca",
                        (dialog, which) -> cancelShift()
                )
                .show();
    }

    private void cancelShift() {
        if (!ensureAdminSession()
                || processing
                || currentShift == null) {
            return;
        }

        setProcessing(true);

        final String shiftId = editingShiftId;

        executor.execute(() -> {
            try {
                WorkShiftRepository.ShiftResult result =
                        WorkShiftRepository.cancelManagedShift(
                                getApplicationContext(),
                                shiftId
                        );

                runOnUiThread(() -> handleShiftResult(result));

            } catch (RuntimeException exception) {
                runOnUiThread(() -> {
                    if (!canUpdateUi()) {
                        return;
                    }

                    setProcessing(false);
                    showGeneralError(
                            "Không thể hủy ca làm việc. Vui lòng thử lại."
                    );
                });
            }
        });
    }

    private void handleShiftResult(
            @NonNull WorkShiftRepository.ShiftResult result
    ) {
        if (!canUpdateUi()) {
            return;
        }

        if (!ensureAdminSession()) {
            return;
        }

        setProcessing(false);

        if (!result.isSuccess()) {
            showGeneralError(result.getMessage());
            return;
        }

        WorkShift resultShift = result.getShift();

        Intent resultIntent = new Intent();

        if (resultShift != null) {
            resultIntent.putExtra(
                    EXTRA_SHIFT_ID,
                    resultShift.getShiftId()
            );
        }

        setResult(RESULT_OK, resultIntent);

        Toast.makeText(
                this,
                result.getMessage(),
                Toast.LENGTH_SHORT
        ).show();

        finish();
    }

    private void setProcessing(boolean isProcessing) {
        processing = isProcessing;

        boolean editable = formReady
                && !processing
                && canEditSchedule();

        actAdminShiftFormBranch.setEnabled(
                editable && !editMode
        );

        actAdminShiftFormBarber.setEnabled(
                editable && !editMode
        );

        edtAdminShiftFormDate.setEnabled(editable);
        edtAdminShiftFormStartTime.setEnabled(editable);
        edtAdminShiftFormEndTime.setEnabled(editable);

        btnAdminShiftFormSave.setEnabled(editable);

        btnAdminShiftFormCancelShift.setEnabled(
                formReady
                        && !processing
                        && editMode
                        && currentShift != null
                        && currentShift.isScheduled()
        );

        progressAdminShiftFormSaving.setVisibility(
                processing ? View.VISIBLE : View.GONE
        );
    }

    private boolean canEditSchedule() {
        return !editMode
                || (currentShift != null && currentShift.isScheduled());
    }

    private void clearFieldErrors() {
        tilAdminShiftFormBranch.setError(null);
        tilAdminShiftFormBarber.setError(null);
        tilAdminShiftFormDate.setError(null);
        tilAdminShiftFormStartTime.setError(null);
        tilAdminShiftFormEndTime.setError(null);
    }

    private void clearGeneralError() {
        txtAdminShiftFormError.setText("");
        txtAdminShiftFormError.setVisibility(View.GONE);
    }

    private void showGeneralError(@NonNull String message) {
        txtAdminShiftFormError.setText(message);
        txtAdminShiftFormError.setVisibility(View.VISIBLE);

        scrollAdminShiftFormContent.post(
                () -> scrollAdminShiftFormContent.smoothScrollTo(
                        0,
                        scrollAdminShiftFormContent.getChildAt(0).getHeight()
                )
        );
    }

    private void showLoadError(@NonNull String message) {
        showGeneralError(message);

        new MaterialAlertDialogBuilder(this)
                .setTitle("Không thể tải dữ liệu")
                .setMessage(message)
                .setNegativeButton(
                        "Quay lại",
                        (dialog, which) -> finish()
                )
                .setPositiveButton(
                        "Thử lại",
                        (dialog, which) -> loadFormData()
                )
                .show();
    }

    @Nullable
    private Branch findBranchById(@Nullable String branchId) {
        if (normalize(branchId) == null) {
            return null;
        }

        for (Branch branch : branches) {
            if (branch != null
                    && branch.getId() != null
                    && branchId.equalsIgnoreCase(branch.getId().trim())) {
                return branch;
            }
        }

        return null;
    }

    @Nullable
    private Barber findBarberById(@Nullable String barberId) {
        if (normalize(barberId) == null) {
            return null;
        }

        for (Barber barber : barbers) {
            if (barber != null
                    && barber.getId() != null
                    && barberId.equalsIgnoreCase(barber.getId().trim())) {
                return barber;
            }
        }

        return null;
    }

    private boolean hasValidAdminSession() {
        if (sessionManager == null || !sessionManager.isAdmin()) {
            return false;
        }

        return normalize(sessionManager.getUserId()) != null;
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

    private boolean canUpdateUi() {
        return !isFinishing()
                && !isDestroyed()
                && !redirectingToLogin;
    }

    @NonNull
    private static String formatDisplayDate(
            @Nullable String isoDate
    ) {
        if (!WorkShift.isValidDate(isoDate)) {
            return "";
        }

        try {
            SimpleDateFormat source = new SimpleDateFormat(
                    "yyyy-MM-dd",
                    Locale.US
            );

            SimpleDateFormat destination = new SimpleDateFormat(
                    "dd/MM/yyyy",
                    VIETNAM_LOCALE
            );

            source.setLenient(false);

            Date parsed = source.parse(isoDate);

            if (parsed != null) {
                return destination.format(parsed);
            }

        } catch (ParseException ignored) {
        }

        return "";
    }

    @NonNull
    private static String displayName(
            @Nullable String value,
            @Nullable String fallback
    ) {
        if (value == null || value.trim().isEmpty()) {
            return fallback == null ? "" : fallback;
        }

        return value.trim();
    }

    @NonNull
    private static String safeText(@Nullable String value) {
        return value == null ? "" : value.trim();
    }

    @Nullable
    private static String normalize(@Nullable String value) {
        return value == null || value.trim().isEmpty()
                ? null
                : value.trim();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        outState.putString(
                STATE_BRANCH_ID,
                selectedBranchId
        );

        outState.putString(
                STATE_BARBER_ID,
                selectedBarberId
        );

        outState.putString(
                STATE_WORK_DATE,
                selectedWorkDate
        );

        outState.putString(
                STATE_START_TIME,
                selectedStartTime
        );

        outState.putString(
                STATE_END_TIME,
                selectedEndTime
        );

        super.onSaveInstanceState(outState);
    }

    @Override
    protected void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }
}
