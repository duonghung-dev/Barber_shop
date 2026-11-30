package com.example.barber_shop.ui.barber.timeoff;

import android.app.DatePickerDialog;
import android.app.Dialog;
import android.app.TimePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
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
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.dto.request.CreateTimeOffRequest;
import com.example.barber_shop.data.remote.dto.response.AvailabilityResponse;
import com.example.barber_shop.data.remote.dto.response.TimeOffResponse;
import com.example.barber_shop.data.remote.dto.response.WeeklyScheduleResponse;
import com.example.barber_shop.data.repository.BarberScheduleRemoteRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.TimeZone;

public class BarberTimeOffActivity extends AppCompatActivity {

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private static final TimeZone VIETNAM_TIME_ZONE =
            TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    private static final int OPERATION_NONE = 0;
    private static final int OPERATION_CREATE = 1;
    private static final int OPERATION_DELETE = 2;

    private static final long STATUS_REFRESH_INTERVAL = 15000L;

    private static final String STATE_USER_ID = "state_user_id";
    private static final String STATE_GENERATION = "state_generation";
    private static final String STATE_FULL_DAY = "state_full_day";
    private static final String STATE_START_DATE = "state_start_date";
    private static final String STATE_END_DATE = "state_end_date";
    private static final String STATE_START_TIME = "state_start_time";
    private static final String STATE_END_TIME = "state_end_time";
    private static final String STATE_REASON = "state_reason";
    private static final String STATE_OPERATION = "state_operation";
    private static final String STATE_OPERATION_BARBER = "state_operation_barber";
    private static final String STATE_OPERATION_ID = "state_operation_id";
    private static final String STATE_OPERATION_START = "state_operation_start";
    private static final String STATE_OPERATION_END = "state_operation_end";
    private static final String STATE_OPERATION_REASON = "state_operation_reason";

    private SessionManager sessionManager;

    private SessionManager.SessionSnapshot screenSession;

    private BarberTimeOffAdapter timeOffAdapter;

    private RecyclerView recyclerTimeOff;

    private ChipGroup chipGroupType;

    private TextInputLayout layoutReason;

    private TextInputEditText edtReason;

    private String barberId;

    private String selectedStartDate;
    private String selectedEndDate;
    private String selectedStartTime;
    private String selectedEndTime;

    private boolean fullDay = true;

    private boolean isBindingForm;

    private boolean isLoading;
    private boolean isMutating;
    private boolean isVerifying;
    private boolean isListLoaded;
    private boolean isRedirectingToLogin;

    private long requestVersion;

    private int pendingOperation = OPERATION_NONE;

    private String pendingBarberId;
    private String pendingTimeOffId;

    private CreateTimeOffRequest pendingCreateRequest;

    private String operationNotice = "";

    private boolean operationNoticeIsError;

    private Dialog activeDialog;

    private List<TimeOffResponse> timeOffList =
            Collections.emptyList();

    private final Handler statusHandler =
            new Handler(Looper.getMainLooper());

    private final Runnable statusRunnable = new Runnable() {

        @Override
        public void run() {
            if (!isActivityAvailable()
                    || !ensureBarberSession()) {
                return;
            }

            refreshTimeStatus();

            updateForm();

            statusHandler.postDelayed(
                    this,
                    STATUS_REFRESH_INTERVAL
            );
        }
    };

    @Override
    protected void onCreate(
            @Nullable Bundle savedInstanceState
    ) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);

        screenSession =
                sessionManager.getSessionSnapshot();

        if (!ensureBarberSession()) {
            return;
        }

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_barber_time_off
        );

        setupWindowInsets();

        initViews();

        setupRecyclerView();

        restoreState(savedInstanceState);

        setupListeners();

        bindSelectedType();

        updateForm();

        renderOperationState();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (!ensureBarberSession()
                || timeOffAdapter == null) {
            return;
        }

        statusHandler.removeCallbacks(
                statusRunnable
        );

        statusHandler.post(
                statusRunnable
        );

        if (!isLoading && !isMutating) {
            loadTimeOff(false);
        }
    }

    @Override
    protected void onPause() {
        statusHandler.removeCallbacks(
                statusRunnable
        );

        super.onPause();
    }

    @Override
    protected void onDestroy() {
        requestVersion++;

        statusHandler.removeCallbacksAndMessages(null);

        if (activeDialog != null) {
            activeDialog.dismiss();
            activeDialog = null;
        }

        timeOffList = Collections.emptyList();

        super.onDestroy();
    }

    @Override
    protected void onSaveInstanceState(
            @NonNull Bundle outState
    ) {
        super.onSaveInstanceState(outState);

        if (edtReason == null
                || !hasValidBarberSession()) {
            return;
        }

        outState.putString(
                STATE_USER_ID,
                screenSession.getUserId()
        );

        outState.putString(
                STATE_GENERATION,
                screenSession.getGeneration()
        );

        outState.putBoolean(
                STATE_FULL_DAY,
                fullDay
        );

        outState.putString(
                STATE_START_DATE,
                selectedStartDate
        );

        outState.putString(
                STATE_END_DATE,
                selectedEndDate
        );

        outState.putString(
                STATE_START_TIME,
                selectedStartTime
        );

        outState.putString(
                STATE_END_TIME,
                selectedEndTime
        );

        outState.putString(
                STATE_REASON,
                getReasonText()
        );

        outState.putInt(
                STATE_OPERATION,
                pendingOperation
        );

        outState.putString(
                STATE_OPERATION_BARBER,
                pendingBarberId
        );

        outState.putString(
                STATE_OPERATION_ID,
                pendingTimeOffId
        );

        if (pendingCreateRequest != null) {

            Long start =
                    pendingCreateRequest.getStartTimestamp();

            Long end =
                    pendingCreateRequest.getEndTimestamp();

            if (start != null && end != null) {

                outState.putLong(
                        STATE_OPERATION_START,
                        start
                );

                outState.putLong(
                        STATE_OPERATION_END,
                        end
                );

                outState.putString(
                        STATE_OPERATION_REASON,
                        pendingCreateRequest.getReason()
                );
            }
        }
    }

    private void setupWindowInsets() {
        View root =
                findViewById(R.id.barberTimeOffRoot);

        int left = root.getPaddingLeft();
        int top = root.getPaddingTop();
        int right = root.getPaddingRight();
        int bottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (view, windowInsets) -> {

                    Insets insets =
                            windowInsets.getInsets(
                                    WindowInsetsCompat.Type.systemBars()
                                            | WindowInsetsCompat.Type.displayCutout()
                                            | WindowInsetsCompat.Type.ime()
                            );

                    view.setPadding(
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
        recyclerTimeOff =
                findViewById(
                        R.id.recyclerBarberTimeOffRequests
                );

        chipGroupType =
                findViewById(
                        R.id.chipGroupBarberTimeOffType
                );

        layoutReason =
                findViewById(
                        R.id.layoutBarberTimeOffReason
                );

        edtReason =
                findViewById(
                        R.id.edtBarberTimeOffReason
                );

        chipGroupType.setSaveEnabled(false);

        findViewById(
                R.id.chipBarberTimeOffFullDay
        ).setSaveEnabled(false);

        findViewById(
                R.id.chipBarberTimeOffHourly
        ).setSaveEnabled(false);

        edtReason.setSaveEnabled(false);
    }

    private void setupRecyclerView() {
        timeOffAdapter =
                new BarberTimeOffAdapter(
                        this::confirmDeleteTimeOff
                );

        recyclerTimeOff.setLayoutManager(
                new LinearLayoutManager(this)
        );

        recyclerTimeOff.setNestedScrollingEnabled(
                false
        );

        recyclerTimeOff.setAdapter(
                timeOffAdapter
        );
    }

    private void setupListeners() {
        findViewById(
                R.id.btnBarberTimeOffBack
        ).setOnClickListener(
                view -> requestExit()
        );

        findViewById(
                R.id.btnBarberTimeOffRefresh
        ).setOnClickListener(
                view -> loadTimeOff(false)
        );

        findViewById(
                R.id.btnBarberTimeOffRetry
        ).setOnClickListener(
                view -> loadTimeOff(
                        pendingOperation != OPERATION_NONE
                )
        );

        findViewById(
                R.id.btnBarberTimeOffVerifyOperation
        ).setOnClickListener(
                view -> loadTimeOff(true)
        );

        findViewById(
                R.id.btnBarberTimeOffSubmit
        ).setOnClickListener(
                view -> submitTimeOff()
        );

        findViewById(
                R.id.btnBarberTimeOffStartDate
        ).setOnClickListener(
                view -> chooseDate(false)
        );

        findViewById(
                R.id.btnBarberTimeOffEndDate
        ).setOnClickListener(
                view -> chooseDate(true)
        );

        findViewById(
                R.id.btnBarberTimeOffStartTime
        ).setOnClickListener(
                view -> chooseTime(false)
        );

        findViewById(
                R.id.btnBarberTimeOffEndTime
        ).setOnClickListener(
                view -> chooseTime(true)
        );

        chipGroupType.setOnCheckedStateChangeListener(
                (group, checkedIds) -> {

                    if (isBindingForm
                            || checkedIds.isEmpty()) {
                        return;
                    }

                    if (!canMutate()
                            || !ensureBarberSession()) {
                        bindSelectedType();
                        return;
                    }

                    boolean newFullDay =
                            checkedIds.get(0)
                                    == R.id.chipBarberTimeOffFullDay;

                    if (fullDay == newFullDay) {
                        return;
                    }

                    fullDay = newFullDay;

                    selectedStartTime = null;

                    selectedEndTime = null;

                    selectedEndDate =
                            selectedStartDate;

                    if (fullDay
                            && selectedStartDate != null
                            && selectedStartDate.compareTo(
                            getMinimumStartDate()
                    ) < 0) {

                        selectedStartDate = null;

                        selectedEndDate = null;
                    }

                    clearOperationNotice();

                    updateForm();
                }
        );

        edtReason.addTextChangedListener(
                new TextWatcher() {

                    @Override
                    public void beforeTextChanged(
                            CharSequence value,
                            int start,
                            int count,
                            int after
                    ) {
                    }

                    @Override
                    public void onTextChanged(
                            CharSequence value,
                            int start,
                            int before,
                            int count
                    ) {
                    }

                    @Override
                    public void afterTextChanged(
                            Editable value
                    ) {
                        if (isBindingForm) {
                            return;
                        }

                        if (canMutate()) {
                            clearOperationNotice();
                        }

                        updateForm();
                    }
                }
        );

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

    private void restoreState(
            @Nullable Bundle state
    ) {
        if (state == null
                || screenSession == null) {
            return;
        }

        if (!sameId(
                state.getString(STATE_USER_ID),
                screenSession.getUserId()
        )) {
            return;
        }

        if (!Objects.equals(
                state.getString(STATE_GENERATION),
                screenSession.getGeneration()
        )) {
            return;
        }

        fullDay =
                state.getBoolean(
                        STATE_FULL_DAY,
                        true
                );

        selectedStartDate =
                validatedDate(
                        state.getString(
                                STATE_START_DATE
                        )
                );

        selectedEndDate =
                validatedDate(
                        state.getString(
                                STATE_END_DATE
                        )
                );

        selectedStartTime =
                validatedTime(
                        state.getString(
                                STATE_START_TIME
                        )
                );

        selectedEndTime =
                validatedTime(
                        state.getString(
                                STATE_END_TIME
                        )
                );

        edtReason.setText(
                state.getString(
                        STATE_REASON,
                        ""
                )
        );

        int operation =
                state.getInt(
                        STATE_OPERATION,
                        OPERATION_NONE
                );

        String operationBarberId =
                state.getString(
                        STATE_OPERATION_BARBER
                );

        if (!AvailabilityResponse.isValidUuid(
                operationBarberId
        )) {
            return;
        }

        if (operation == OPERATION_CREATE) {

            CreateTimeOffRequest request =
                    CreateTimeOffRequest.fromTimestamps(
                            state.getLong(
                                    STATE_OPERATION_START
                            ),
                            state.getLong(
                                    STATE_OPERATION_END
                            ),
                            state.getString(
                                    STATE_OPERATION_REASON
                            )
                    );

            if (request.isValid()) {

                pendingOperation =
                        OPERATION_CREATE;

                pendingBarberId =
                        operationBarberId;

                pendingCreateRequest =
                        request;
            }

        } else if (operation == OPERATION_DELETE) {

            String timeOffId =
                    state.getString(
                            STATE_OPERATION_ID
                    );

            if (AvailabilityResponse.isValidUuid(
                    timeOffId
            )) {

                pendingOperation =
                        OPERATION_DELETE;

                pendingBarberId =
                        operationBarberId;

                pendingTimeOffId =
                        timeOffId;
            }
        }

        if (pendingOperation != OPERATION_NONE) {

            operationNotice =
                    "Thao tác trước đó chưa được xác nhận "
                            + "kết quả đầy đủ. Vui lòng kiểm tra "
                            + "lại danh sách thời gian nghỉ.";

            operationNoticeIsError = true;
        }
    }

    private void loadTimeOff(
            boolean verifyOperation
    ) {
        if (!ensureBarberSession()
                || isLoading
                || isMutating) {
            return;
        }

        if (verifyOperation
                && pendingOperation == OPERATION_NONE) {
            verifyOperation = false;
        }

        final boolean shouldVerify =
                verifyOperation;

        long expectedVersion =
                ++requestVersion;

        isLoading = true;

        isVerifying = shouldVerify;

        isListLoaded = false;

        showListLoading(
                "Đang xác định hồ sơ Barber..."
        );

        renderOperationState();

        updateForm();

        BarberScheduleRemoteRepository.getMyWeeklySchedule(
                getApplicationContext(),
                new BarberScheduleRemoteRepository
                        .WeeklyScheduleCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull WeeklyScheduleResponse schedule
                    ) {
                        runOnUiThread(() -> {

                            if (!canApplyResult(
                                    expectedVersion
                            ) || !isLoading) {
                                return;
                            }

                            if (!schedule.isValid()
                                    || !AvailabilityResponse
                                    .isValidUuid(
                                            schedule.getBarberId()
                                    )) {

                                finishLoadError(
                                        "Không xác định được "
                                                + "hồ sơ Barber hợp lệ."
                                );

                                return;
                            }

                            String resolvedBarberId =
                                    schedule.getBarberId();

                            if (pendingOperation
                                    != OPERATION_NONE
                                    && !sameId(
                                    pendingBarberId,
                                    resolvedBarberId
                            )) {

                                finishLoadError(
                                        "Hồ sơ Barber đã thay đổi. "
                                                + "Không thể đối chiếu "
                                                + "thao tác trước đó."
                                );

                                return;
                            }

                            if (barberId != null
                                    && !sameId(
                                    barberId,
                                    resolvedBarberId
                            )) {

                                clearForm();
                            }

                            barberId = resolvedBarberId;

                            loadTimeOffList(
                                    expectedVersion,
                                    resolvedBarberId,
                                    shouldVerify
                            );
                        });
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        runOnUiThread(() -> {

                            if (!canApplyResult(
                                    expectedVersion
                            ) || !isLoading) {
                                return;
                            }

                            finishLoadError(message);
                        });
                    }
                }
        );
    }

    private void loadTimeOffList(
            long expectedVersion,
            @NonNull String expectedBarberId,
            boolean verifyOperation
    ) {
        if (!canApplyResult(expectedVersion)) {
            return;
        }

        setText(
                R.id.txtBarberTimeOffListLoadingMessage,
                "Đang tải thời gian nghỉ..."
        );

        BarberScheduleRemoteRepository.getMyTimeOff(
                getApplicationContext(),
                expectedBarberId,
                new BarberScheduleRemoteRepository
                        .TimeOffListCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull List<TimeOffResponse> result
                    ) {
                        runOnUiThread(() -> {

                            if (!canApplyResult(
                                    expectedVersion
                            ) || !isLoading) {
                                return;
                            }

                            isLoading = false;

                            isVerifying = false;

                            isListLoaded = true;

                            timeOffList =
                                    new ArrayList<>(result);

                            displayTimeOffList();

                            if (verifyOperation) {
                                reconcilePendingOperation();
                            }

                            renderOperationState();

                            updateForm();
                        });
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        runOnUiThread(() -> {

                            if (!canApplyResult(
                                    expectedVersion
                            ) || !isLoading) {
                                return;
                            }

                            finishLoadError(message);
                        });
                    }
                }
        );
    }

    private void displayTimeOffList() {
        timeOffAdapter.refreshTimeStatus(
                System.currentTimeMillis()
        );

        timeOffAdapter.submitList(
                new ArrayList<>(timeOffList)
        );

        setVisible(
                R.id.layoutBarberTimeOffListLoading,
                false
        );

        setVisible(
                R.id.layoutBarberTimeOffListError,
                false
        );

        setVisible(
                R.id.layoutBarberTimeOffListEmpty,
                timeOffList.isEmpty()
        );

        setVisible(
                R.id.recyclerBarberTimeOffRequests,
                !timeOffList.isEmpty()
        );

        setText(
                R.id.txtBarberTimeOffListCount,
                timeOffList.size()
                        + " khoảng thời gian nghỉ"
        );

        setVisible(
                R.id.txtBarberTimeOffListCount,
                true
        );

        refreshTimeStatus();
    }

    private void refreshTimeStatus() {
        if (timeOffAdapter == null
                || !isListLoaded) {
            return;
        }

        long now =
                System.currentTimeMillis();

        int upcomingCount = 0;

        int ongoingCount = 0;

        int pastCount = 0;

        for (TimeOffResponse timeOff : timeOffList) {

            if (timeOff.isUpcoming(now)) {

                upcomingCount++;

            } else if (timeOff.isOngoing(now)) {

                ongoingCount++;

            } else if (timeOff.isPast(now)) {

                pastCount++;
            }
        }

        setText(
                R.id.txtBarberTimeOffTotalCount,
                String.valueOf(
                        timeOffList.size()
                )
        );

        setText(
                R.id.txtBarberTimeOffUpcomingCount,
                String.valueOf(upcomingCount)
        );

        setText(
                R.id.txtBarberTimeOffOngoingCount,
                String.valueOf(ongoingCount)
        );

        setText(
                R.id.txtBarberTimeOffPastCount,
                String.valueOf(pastCount)
        );

        timeOffAdapter.refreshTimeStatus(now);
    }

    private void showListLoading(
            @NonNull String message
    ) {
        clearDisplayedList();

        setVisible(
                R.id.layoutBarberTimeOffListLoading,
                true
        );

        setVisible(
                R.id.layoutBarberTimeOffListError,
                false
        );

        setText(
                R.id.txtBarberTimeOffListLoadingMessage,
                message
        );
    }

    private void finishLoadError(
            @Nullable String message
    ) {
        isLoading = false;

        isVerifying = false;

        isListLoaded = false;

        clearDisplayedList();

        setVisible(
                R.id.layoutBarberTimeOffListLoading,
                false
        );

        setVisible(
                R.id.layoutBarberTimeOffListError,
                true
        );

        setText(
                R.id.txtBarberTimeOffListError,
                fallback(
                        message,
                        "Không thể tải thời gian nghỉ. "
                                + "Vui lòng thử lại."
                )
        );

        if (pendingOperation != OPERATION_NONE) {

            showOperationNotice(
                    "Chưa thể kiểm tra kết quả "
                            + "thao tác trước đó.\n\n"
                            + fallback(
                            message,
                            "Vui lòng tải lại danh sách."
                    ),
                    true
            );
        }

        renderOperationState();

        updateForm();
    }

    private void clearDisplayedList() {
        timeOffList =
                Collections.emptyList();

        timeOffAdapter.setActionsEnabled(
                false
        );

        timeOffAdapter.submitList(null);

        setVisible(
                R.id.recyclerBarberTimeOffRequests,
                false
        );

        setVisible(
                R.id.layoutBarberTimeOffListEmpty,
                false
        );

        setVisible(
                R.id.txtBarberTimeOffListCount,
                false
        );

        setText(
                R.id.txtBarberTimeOffTotalCount,
                "—"
        );

        setText(
                R.id.txtBarberTimeOffUpcomingCount,
                "—"
        );

        setText(
                R.id.txtBarberTimeOffOngoingCount,
                "—"
        );

        setText(
                R.id.txtBarberTimeOffPastCount,
                "—"
        );
    }

    private void chooseDate(
            boolean choosingEndDate
    ) {
        if (!canMutate()
                || !ensureBarberSession()
                || hasActiveDialog()) {
            return;
        }

        if (choosingEndDate
                && (!fullDay
                || selectedStartDate == null)) {
            return;
        }

        hideKeyboard();

        String minimumDate =
                getMinimumStartDate();

        if (choosingEndDate
                && selectedStartDate.compareTo(
                minimumDate
        ) > 0) {

            minimumDate = selectedStartDate;
        }

        String initialDate =
                choosingEndDate
                        ? selectedEndDate
                        : selectedStartDate;

        if (initialDate == null
                || initialDate.compareTo(
                minimumDate
        ) < 0) {

            initialDate = minimumDate;
        }

        Calendar minimum =
                pickerCalendar(minimumDate);

        Calendar initial =
                pickerCalendar(initialDate);

        final String allowedMinimum =
                minimumDate;

        DatePickerDialog dialog =
                new DatePickerDialog(
                        this,
                        (picker, year, month, day) -> {

                            if (!canMutate()
                                    || !ensureBarberSession()) {
                                return;
                            }

                            String value =
                                    String.format(
                                            Locale.US,
                                            "%04d-%02d-%02d",
                                            year,
                                            month + 1,
                                            day
                                    );

                            if (validatedDate(value) == null
                                    || value.compareTo(
                                    allowedMinimum
                            ) < 0) {

                                showMessage(
                                        "Ngày nghỉ không hợp lệ."
                                );

                                return;
                            }

                            if (choosingEndDate) {

                                selectedEndDate = value;

                            } else {

                                selectedStartDate = value;

                                if (selectedEndDate == null
                                        || selectedEndDate.compareTo(
                                        value
                                ) < 0) {

                                    selectedEndDate = value;
                                }
                            }

                            clearOperationNotice();

                            updateForm();
                        },
                        initial.get(Calendar.YEAR),
                        initial.get(Calendar.MONTH),
                        initial.get(Calendar.DAY_OF_MONTH)
                );

        dialog.getDatePicker().setMinDate(
                minimum.getTimeInMillis()
        );

        dialog.setTitle(
                choosingEndDate
                        ? "Chọn ngày nghỉ cuối cùng"
                        : "Chọn ngày bắt đầu nghỉ"
        );

        showDialog(dialog);
    }

    private void chooseTime(
            boolean choosingEndTime
    ) {
        if (!canMutate()
                || !ensureBarberSession()
                || hasActiveDialog()
                || fullDay
                || selectedStartDate == null) {
            return;
        }

        hideKeyboard();

        Calendar now =
                Calendar.getInstance(
                        VIETNAM_TIME_ZONE
                );

        String currentValue =
                choosingEndTime
                        ? selectedEndTime
                        : selectedStartTime;

        int hour =
                now.get(Calendar.HOUR_OF_DAY);

        int minute =
                now.get(Calendar.MINUTE);

        if (validatedTime(currentValue) != null) {

            hour =
                    Integer.parseInt(
                            currentValue.substring(0, 2)
                    );

            minute =
                    Integer.parseInt(
                            currentValue.substring(3, 5)
                    );
        }

        TimePickerDialog dialog =
                new TimePickerDialog(
                        this,
                        (picker, selectedHour, selectedMinute) -> {

                            if (!canMutate()
                                    || !ensureBarberSession()) {
                                return;
                            }

                            String value =
                                    String.format(
                                            Locale.US,
                                            "%02d:%02d",
                                            selectedHour,
                                            selectedMinute
                                    );

                            if (choosingEndTime) {

                                selectedEndTime = value;

                            } else {

                                selectedStartTime = value;
                            }

                            clearOperationNotice();

                            updateForm();
                        },
                        hour,
                        minute,
                        true
                );

        dialog.setTitle(
                choosingEndTime
                        ? "Chọn giờ kết thúc nghỉ"
                        : "Chọn giờ bắt đầu nghỉ"
        );

        showDialog(dialog);
    }

    @NonNull
    private String getMinimumStartDate() {
        Calendar calendar =
                Calendar.getInstance(
                        VIETNAM_TIME_ZONE
                );

        if (fullDay) {
            calendar.add(
                    Calendar.DAY_OF_MONTH,
                    1
            );
        }

        return formatIsoDate(
                calendar.getTimeInMillis()
        );
    }

    @Nullable
    private CreateTimeOffRequest buildRequest() {
        if (validatedDate(
                selectedStartDate
        ) == null) {
            return null;
        }

        Long startTimestamp;

        Long endTimestamp;

        if (fullDay) {

            if (validatedDate(
                    selectedEndDate
            ) == null) {
                return null;
            }

            startTimestamp =
                    parseLocalDateTime(
                            selectedStartDate,
                            "00:00"
                    );

            Long lastDayStart =
                    parseLocalDateTime(
                            selectedEndDate,
                            "00:00"
                    );

            if (startTimestamp == null
                    || lastDayStart == null) {
                return null;
            }

            Calendar endCalendar =
                    Calendar.getInstance(
                            VIETNAM_TIME_ZONE
                    );

            endCalendar.setTimeInMillis(
                    lastDayStart
            );

            endCalendar.add(
                    Calendar.DAY_OF_MONTH,
                    1
            );

            endTimestamp =
                    endCalendar.getTimeInMillis();

        } else {

            if (validatedTime(
                    selectedStartTime
            ) == null
                    || validatedTime(
                    selectedEndTime
            ) == null) {
                return null;
            }

            startTimestamp =
                    parseLocalDateTime(
                            selectedStartDate,
                            selectedStartTime
                    );

            endTimestamp =
                    parseLocalDateTime(
                            selectedStartDate,
                            selectedEndTime
                    );
        }

        if (startTimestamp == null
                || endTimestamp == null) {
            return null;
        }

        return CreateTimeOffRequest.fromTimestamps(
                startTimestamp,
                endTimestamp,
                getReasonText()
        );
    }

    @Nullable
    private String getRangeError(
            @Nullable CreateTimeOffRequest request
    ) {
        if (request == null) {
            return null;
        }

        if (!request.hasValidTimeRange()) {

            return fullDay
                    ? "Ngày nghỉ cuối cùng không được "
                      + "trước ngày bắt đầu."
                    : "Giờ kết thúc phải sau giờ bắt đầu.";
        }

        if (!request.isFutureTimeOff(
                System.currentTimeMillis()
        )) {

            return fullDay
                    ? "Ngày nghỉ cả ngày phải bắt đầu "
                      + "từ ngày mai trở đi."
                    : "Thời điểm bắt đầu nghỉ "
                      + "phải nằm trong tương lai.";
        }

        if (isListLoaded
                && overlapsExistingTimeOff(request)) {

            return "Khoảng thời gian đã chọn "
                    + "trùng với một khoảng nghỉ hiện có.";
        }

        return null;
    }

    private boolean overlapsExistingTimeOff(
            @NonNull CreateTimeOffRequest request
    ) {
        Long start =
                request.getStartTimestamp();

        Long end =
                request.getEndTimestamp();

        if (start == null
                || end == null
                || start >= end) {
            return false;
        }

        for (TimeOffResponse timeOff : timeOffList) {

            if (timeOff.overlapsRange(
                    start,
                    end
            )) {
                return true;
            }
        }

        return false;
    }

    private void bindSelectedType() {
        isBindingForm = true;

        chipGroupType.check(
                fullDay
                        ? R.id.chipBarberTimeOffFullDay
                        : R.id.chipBarberTimeOffHourly
        );

        isBindingForm = false;
    }

    private void updateForm() {
        if (edtReason == null
                || timeOffAdapter == null) {
            return;
        }

        setVisible(
                R.id.sectionBarberTimeOffEndDate,
                fullDay
        );

        setVisible(
                R.id.sectionBarberTimeOffTimeRange,
                !fullDay
        );

        setText(
                R.id.btnBarberTimeOffStartDate,
                selectedStartDate == null
                        ? "Chọn ngày bắt đầu"
                        : formatDisplayDate(
                        selectedStartDate
                )
        );

        setText(
                R.id.btnBarberTimeOffEndDate,
                selectedEndDate == null
                        ? "Chọn ngày nghỉ cuối cùng"
                        : formatDisplayDate(
                        selectedEndDate
                )
        );

        setText(
                R.id.btnBarberTimeOffStartTime,
                selectedStartTime == null
                        ? "Chọn giờ"
                        : selectedStartTime
        );

        setText(
                R.id.btnBarberTimeOffEndTime,
                selectedEndTime == null
                        ? "Chọn giờ"
                        : selectedEndTime
        );

        CreateTimeOffRequest request =
                buildRequest();

        String rangeError =
                getRangeError(request);

        setText(
                R.id.txtBarberTimeOffRangeError,
                rangeError == null
                        ? ""
                        : rangeError
        );

        setVisible(
                R.id.txtBarberTimeOffRangeError,
                rangeError != null
        );

        updateRangePreview(request);

        boolean validReason =
                getReasonText().indexOf('\0') < 0
                        && getReasonText().trim().length()
                        <= CreateTimeOffRequest.MAX_REASON_LENGTH;

        layoutReason.setError(
                validReason
                        ? null
                        : "Lý do nghỉ không hợp lệ "
                          + "hoặc vượt quá 500 ký tự."
        );

        updateMutationControls(
                request != null
                        && request.isValidForCreation()
                        && rangeError == null
                        && validReason
        );
    }

    private void updateRangePreview(
            @Nullable CreateTimeOffRequest request
    ) {
        if (request == null
                || !request.hasValidTimeRange()) {

            setVisible(
                    R.id.cardBarberTimeOffRangePreview,
                    false
            );

            return;
        }

        Long start =
                request.getStartTimestamp();

        Long end =
                request.getEndTimestamp();

        if (start == null || end == null) {

            setVisible(
                    R.id.cardBarberTimeOffRangePreview,
                    false
            );

            return;
        }

        setText(
                R.id.txtBarberTimeOffRangePreview,
                "Từ "
                        + formatRangeTimestamp(start)
                        + "\nĐến "
                        + formatRangeTimestamp(end)
        );

        setText(
                R.id.txtBarberTimeOffDuration,
                "Tổng thời gian nghỉ: "
                        + formatDuration(
                        request.getDurationMinutes()
                )
        );

        setVisible(
                R.id.cardBarberTimeOffRangePreview,
                true
        );
    }

    private void updateMutationControls(
            boolean validForm
    ) {
        boolean editable =
                canMutate();

        boolean busy =
                isMutating || isVerifying;

        boolean available =
                isActivityAvailable();

        chipGroupType.setEnabled(
                editable
        );

        setEnabled(
                R.id.chipBarberTimeOffFullDay,
                editable
        );

        setEnabled(
                R.id.chipBarberTimeOffHourly,
                editable
        );

        setEnabled(
                R.id.btnBarberTimeOffStartDate,
                editable
        );

        setEnabled(
                R.id.btnBarberTimeOffEndDate,
                editable
                        && fullDay
                        && selectedStartDate != null
        );

        setEnabled(
                R.id.btnBarberTimeOffStartTime,
                editable
                        && !fullDay
                        && selectedStartDate != null
        );

        setEnabled(
                R.id.btnBarberTimeOffEndTime,
                editable
                        && !fullDay
                        && selectedStartDate != null
        );

        layoutReason.setEnabled(
                editable
        );

        edtReason.setEnabled(
                editable
        );

        setEnabled(
                R.id.btnBarberTimeOffSubmit,
                editable
                        && validForm
        );

        setEnabled(
                R.id.btnBarberTimeOffRefresh,
                available
                        && !isLoading
                        && !busy
        );

        setEnabled(
                R.id.btnBarberTimeOffRetry,
                available
                        && !isLoading
                        && !busy
        );

        setEnabled(
                R.id.btnBarberTimeOffBack,
                available
                        && !busy
        );

        setEnabled(
                R.id.btnBarberTimeOffVerifyOperation,
                available
                        && !isLoading
                        && !busy
                        && pendingOperation
                        != OPERATION_NONE
        );

        timeOffAdapter.setActionsEnabled(
                editable
        );
    }

    private void submitTimeOff() {
        if (!canMutate()
                || !ensureBarberSession()
                || hasActiveDialog()) {
            return;
        }

        CreateTimeOffRequest request =
                buildRequest();

        if (request == null) {

            showMessage(
                    "Vui lòng chọn đầy đủ "
                            + "thông tin thời gian nghỉ."
            );

            return;
        }

        if (!request.hasValidReason()
                || !request.isValidForCreation()
                || getRangeError(request) != null) {

            updateForm();

            showMessage(
                    "Vui lòng kiểm tra lại "
                            + "thông tin đăng ký nghỉ."
            );

            return;
        }

        hideKeyboard();

        Long start =
                request.getStartTimestamp();

        Long end =
                request.getEndTimestamp();

        if (start == null || end == null) {
            return;
        }

        Dialog dialog =
                new MaterialAlertDialogBuilder(this)
                        .setTitle(
                                "Xác nhận đăng ký nghỉ"
                        )
                        .setMessage(
                                "Bạn muốn đăng ký nghỉ trong "
                                        + "khoảng thời gian sau?\n\n"
                                        + "Bắt đầu: "
                                        + formatRangeTimestamp(start)
                                        + "\nKết thúc: "
                                        + formatRangeTimestamp(end)
                                        + "\n\nThời gian nghỉ sẽ được "
                                        + "áp dụng sau khi Backend "
                                        + "xác nhận thành công."
                        )
                        .setNegativeButton(
                                "Hủy",
                                null
                        )
                        .setPositiveButton(
                                "Đăng ký",
                                (value, which) ->
                                        createTimeOff(request)
                        )
                        .create();

        showDialog(dialog);
    }

    private void createTimeOff(
            @NonNull CreateTimeOffRequest request
    ) {
        if (!canMutate()
                || !ensureBarberSession()) {
            return;
        }

        if (!request.isValidForCreation()
                || getRangeError(request) != null) {

            updateForm();

            showMessage(
                    "Khoảng thời gian nghỉ "
                            + "không còn hợp lệ."
            );

            return;
        }

        String expectedBarberId =
                barberId;

        if (expectedBarberId == null) {
            return;
        }

        clearOperationNotice();

        pendingOperation =
                OPERATION_CREATE;

        pendingBarberId =
                expectedBarberId;

        pendingTimeOffId = null;

        pendingCreateRequest =
                request;

        isMutating = true;

        long expectedVersion =
                ++requestVersion;

        renderOperationState();

        updateForm();

        BarberScheduleRemoteRepository.createMyTimeOff(
                getApplicationContext(),
                expectedBarberId,
                request,
                createMutationCallback(
                        expectedVersion,
                        OPERATION_CREATE
                )
        );
    }

    private void confirmDeleteTimeOff(
            @NonNull TimeOffResponse timeOff
    ) {
        if (!canMutate()
                || !ensureBarberSession()
                || hasActiveDialog()) {
            return;
        }

        TimeOffResponse current =
                findTimeOffById(
                        timeOff.getId()
                );

        if (current == null
                || !current.isValid()
                || !sameId(
                current.getBarberId(),
                barberId
        )) {

            showMessage(
                    "Không tìm thấy thời gian nghỉ "
                            + "trong danh sách hiện tại."
            );

            return;
        }

        Long start =
                current.getStartTimestamp();

        Long end =
                current.getEndTimestamp();

        if (start == null || end == null) {
            return;
        }

        hideKeyboard();

        Dialog dialog =
                new MaterialAlertDialogBuilder(this)
                        .setTitle(
                                "Xóa thời gian nghỉ?"
                        )
                        .setMessage(
                                "Bắt đầu: "
                                        + formatRangeTimestamp(start)
                                        + "\nKết thúc: "
                                        + formatRangeTimestamp(end)
                                        + "\n\nThời gian nghỉ sẽ bị "
                                        + "xóa khỏi hệ thống. "
                                        + "Các khung giờ tương ứng "
                                        + "có thể được mở lại nếu "
                                        + "đáp ứng điều kiện đặt lịch."
                        )
                        .setNegativeButton(
                                "Hủy",
                                null
                        )
                        .setPositiveButton(
                                "Xóa thời gian nghỉ",
                                (value, which) ->
                                        deleteTimeOff(
                                                current.getId()
                                        )
                        )
                        .create();

        showDialog(dialog);
    }

    private void deleteTimeOff(
            @NonNull String timeOffId
    ) {
        if (!canMutate()
                || !ensureBarberSession()) {
            return;
        }

        TimeOffResponse current =
                findTimeOffById(timeOffId);

        if (current == null
                || !current.isValid()
                || !sameId(
                current.getBarberId(),
                barberId
        )) {

            showMessage(
                    "Thời gian nghỉ không còn hợp lệ."
            );

            return;
        }

        String expectedBarberId =
                barberId;

        if (expectedBarberId == null) {
            return;
        }

        clearOperationNotice();

        pendingOperation =
                OPERATION_DELETE;

        pendingBarberId =
                expectedBarberId;

        pendingTimeOffId =
                timeOffId;

        pendingCreateRequest = null;

        isMutating = true;

        long expectedVersion =
                ++requestVersion;

        renderOperationState();

        updateForm();

        BarberScheduleRemoteRepository.deleteMyTimeOff(
                getApplicationContext(),
                expectedBarberId,
                timeOffId,
                createMutationCallback(
                        expectedVersion,
                        OPERATION_DELETE
                )
        );
    }

    @NonNull
    private BarberScheduleRemoteRepository
            .TimeOffMutationCallback createMutationCallback(
            long expectedVersion,
            int expectedOperation
    ) {

        return new BarberScheduleRemoteRepository
                .TimeOffMutationCallback() {

            @Override
            public void onSuccess(
                    @NonNull TimeOffResponse timeOff
            ) {
                runOnUiThread(() -> {

                    if (!canApplyMutation(
                            expectedVersion,
                            expectedOperation
                    )) {
                        return;
                    }

                    boolean matches;

                    if (expectedOperation
                            == OPERATION_CREATE) {

                        matches =
                                matchesPendingCreation(
                                        timeOff
                                );

                    } else {

                        matches =
                                timeOff.isValid()
                                        && sameId(
                                        timeOff.getBarberId(),
                                        pendingBarberId
                                )
                                        && sameId(
                                        timeOff.getId(),
                                        pendingTimeOffId
                                );
                    }

                    if (!matches) {

                        handleUnknownResult(
                                "Dữ liệu Backend trả về "
                                        + "không khớp với thao tác."
                        );

                        return;
                    }

                    isMutating = false;

                    isListLoaded = false;

                    clearPendingOperation();

                    if (expectedOperation
                            == OPERATION_CREATE) {

                        clearForm();

                        showOperationNotice(
                                "Đăng ký nghỉ thành công.",
                                false
                        );

                        showMessage(
                                "Đăng ký nghỉ thành công."
                        );

                    } else {

                        showOperationNotice(
                                "Đã xóa thời gian nghỉ.",
                                false
                        );

                        showMessage(
                                "Đã xóa thời gian nghỉ."
                        );
                    }

                    loadTimeOff(false);
                });
            }

            @Override
            public void onError(
                    @NonNull String message
            ) {
                runOnUiThread(() -> {

                    if (!canApplyMutation(
                            expectedVersion,
                            expectedOperation
                    )) {
                        return;
                    }

                    isMutating = false;

                    isListLoaded = false;

                    clearPendingOperation();

                    showOperationNotice(
                            message,
                            true
                    );

                    loadTimeOff(false);
                });
            }

            @Override
            public void onUnknownResult(
                    @NonNull String message
            ) {
                runOnUiThread(() -> {

                    if (!canApplyMutation(
                            expectedVersion,
                            expectedOperation
                    )) {
                        return;
                    }

                    handleUnknownResult(message);
                });
            }
        };
    }

    private boolean canApplyMutation(
            long expectedVersion,
            int expectedOperation
    ) {
        return canApplyResult(
                expectedVersion
        ) && isMutating
                && pendingOperation
                == expectedOperation;
    }

    private void handleUnknownResult(
            @Nullable String message
    ) {
        isMutating = false;

        isVerifying = false;

        isListLoaded = false;

        showOperationNotice(
                fallback(
                        message,
                        "Chưa xác định được "
                                + "kết quả thao tác."
                )
                        + "\n\nVui lòng kiểm tra lại "
                        + "danh sách trước khi tiếp tục.",
                true
        );

        clearDisplayedList();

        setVisible(
                R.id.layoutBarberTimeOffListLoading,
                false
        );

        setVisible(
                R.id.layoutBarberTimeOffListError,
                true
        );

        setText(
                R.id.txtBarberTimeOffListError,
                "Danh sách cần được tải lại "
                        + "để xác nhận dữ liệu mới nhất."
        );

        renderOperationState();

        updateForm();
    }

    private void reconcilePendingOperation() {
        if (pendingOperation == OPERATION_NONE
                || !isListLoaded
                || !sameId(
                pendingBarberId,
                barberId
        )) {
            return;
        }

        if (pendingOperation == OPERATION_CREATE) {

            boolean matchingTimeOffFound = false;

            for (TimeOffResponse timeOff : timeOffList) {

                if (matchesPendingCreation(
                        timeOff
                )) {

                    matchingTimeOffFound = true;

                    break;
                }
            }

            clearPendingOperation();

            if (matchingTimeOffFound) {

                clearForm();

                showOperationNotice(
                        "Hệ thống hiện có khoảng nghỉ "
                                + "khớp với thông tin vừa đăng ký.",
                        false
                );

            } else {

                showOperationNotice(
                        "Chưa tìm thấy khoảng nghỉ khớp "
                                + "với yêu cầu trước đó. "
                                + "Bản nháp vẫn được giữ lại. "
                                + "Hãy kiểm tra dữ liệu hiện tại "
                                + "trước khi đăng ký lại.",
                        true
                );
            }

        } else if (pendingOperation == OPERATION_DELETE) {

            boolean stillExists =
                    findTimeOffById(
                            pendingTimeOffId
                    ) != null;

            clearPendingOperation();

            if (stillExists) {

                showOperationNotice(
                        "Thời gian nghỉ vẫn xuất hiện "
                                + "trong danh sách hiện tại. "
                                + "Bạn có thể xem xét "
                                + "và thực hiện lại thao tác xóa.",
                        true
                );

            } else {

                showOperationNotice(
                        "Thời gian nghỉ không còn xuất hiện "
                                + "trong danh sách hiện tại.",
                        false
                );
            }
        }
    }

    private boolean matchesPendingCreation(
            @Nullable TimeOffResponse timeOff
    ) {
        if (timeOff == null
                || !timeOff.isValid()
                || pendingCreateRequest == null
                || !sameId(
                timeOff.getBarberId(),
                pendingBarberId
        )) {
            return false;
        }

        return Objects.equals(
                timeOff.getStartTimestamp(),
                pendingCreateRequest.getStartTimestamp()
        ) && Objects.equals(
                timeOff.getEndTimestamp(),
                pendingCreateRequest.getEndTimestamp()
        ) && normalize(
                timeOff.getReason()
        ).equals(
                normalize(
                        pendingCreateRequest.getReason()
                )
        );
    }

    @Nullable
    private TimeOffResponse findTimeOffById(
            @Nullable String timeOffId
    ) {
        if (timeOffId == null) {
            return null;
        }

        for (TimeOffResponse timeOff : timeOffList) {

            if (sameId(
                    timeOff.getId(),
                    timeOffId
            )) {
                return timeOff;
            }
        }

        return null;
    }

    private void clearPendingOperation() {
        pendingOperation =
                OPERATION_NONE;

        pendingBarberId = null;

        pendingTimeOffId = null;

        pendingCreateRequest = null;
    }

    private void showOperationNotice(
            @Nullable String message,
            boolean isError
    ) {
        operationNotice =
                normalize(message);

        operationNoticeIsError =
                isError;

        renderOperationState();
    }

    private void clearOperationNotice() {
        if (pendingOperation
                != OPERATION_NONE) {
            return;
        }

        operationNotice = "";

        operationNoticeIsError = false;

        renderOperationState();
    }

    private void renderOperationState() {
        boolean processing =
                isMutating || isVerifying;

        boolean pending =
                pendingOperation != OPERATION_NONE;

        boolean hasNotice =
                !operationNotice.isEmpty();

        setVisible(
                R.id.layoutBarberTimeOffOperation,
                processing
                        || pending
                        || hasNotice
        );

        setVisible(
                R.id.layoutBarberTimeOffOperationLoading,
                processing
        );

        String processingMessage;

        if (isVerifying) {

            processingMessage =
                    "Đang kiểm tra lại danh sách...";

        } else if (pendingOperation
                == OPERATION_CREATE) {

            processingMessage =
                    "Đang đăng ký thời gian nghỉ...";

        } else if (pendingOperation
                == OPERATION_DELETE) {

            processingMessage =
                    "Đang xóa thời gian nghỉ...";

        } else {

            processingMessage =
                    "Đang xử lý...";
        }

        setText(
                R.id.txtBarberTimeOffOperationMessage,
                processingMessage
        );

        TextView noticeView =
                findViewById(
                        R.id.txtBarberTimeOffOperationError
                );

        noticeView.setText(
                operationNotice
        );

        noticeView.setTextColor(
                ContextCompat.getColor(
                        this,
                        operationNoticeIsError
                                ? R.color.error
                                : R.color.success
                )
        );

        noticeView.setVisibility(
                hasNotice
                        ? View.VISIBLE
                        : View.GONE
        );

        setVisible(
                R.id.btnBarberTimeOffVerifyOperation,
                pending && !isMutating
        );

        setEnabled(
                R.id.btnBarberTimeOffVerifyOperation,
                pending
                        && !isLoading
                        && !processing
        );
    }

    private void clearForm() {
        isBindingForm = true;

        fullDay = true;

        selectedStartDate = null;

        selectedEndDate = null;

        selectedStartTime = null;

        selectedEndTime = null;

        edtReason.setText("");

        layoutReason.setError(null);

        chipGroupType.check(
                R.id.chipBarberTimeOffFullDay
        );

        isBindingForm = false;

        updateForm();
    }

    private boolean hasDraft() {
        return selectedStartDate != null
                || selectedEndDate != null
                || selectedStartTime != null
                || selectedEndTime != null
                || !normalize(
                getReasonText()
        ).isEmpty();
    }

    private void requestExit() {
        if (!ensureBarberSession()
                || hasActiveDialog()) {
            return;
        }

        if (isMutating || isVerifying) {

            showMessage(
                    "Đang xử lý thời gian nghỉ. "
                            + "Vui lòng hoàn tất thao tác."
            );

            return;
        }

        boolean unknownResult =
                pendingOperation != OPERATION_NONE;

        if (!unknownResult && !hasDraft()) {

            finish();

            return;
        }

        hideKeyboard();

        String title =
                unknownResult
                        ? "Rời màn hình?"
                        : "Bỏ thông tin đang nhập?";

        String message =
                unknownResult
                        ? "Kết quả thao tác trước đó "
                          + "chưa được xác nhận đầy đủ. "
                          + "Dữ liệu có thể đã thay đổi "
                          + "trên hệ thống. "
                          + "Bạn có muốn rời màn hình không?"
                        : "Thông tin đăng ký nghỉ "
                          + "chưa được gửi lên hệ thống. "
                          + "Bạn có muốn rời màn hình không?";

        Dialog dialog =
                new MaterialAlertDialogBuilder(this)
                        .setTitle(title)
                        .setMessage(message)
                        .setNegativeButton(
                                "Ở lại",
                                null
                        )
                        .setPositiveButton(
                                "Rời khỏi",
                                (value, which) ->
                                        finish()
                        )
                        .create();

        showDialog(dialog);
    }

    private boolean canMutate() {
        return isActivityAvailable()
                && hasValidBarberSession()
                && isListLoaded
                && !isLoading
                && !isMutating
                && !isVerifying
                && pendingOperation
                == OPERATION_NONE
                && AvailabilityResponse.isValidUuid(
                barberId
        );
    }

    private boolean canApplyResult(
            long expectedVersion
    ) {
        return isActivityAvailable()
                && requestVersion
                == expectedVersion
                && ensureBarberSession();
    }

    private boolean isActivityAvailable() {
        return !isFinishing()
                && !isDestroyed()
                && !isRedirectingToLogin;
    }

    private boolean hasValidBarberSession() {
        if (sessionManager == null
                || screenSession == null) {
            return false;
        }

        SessionManager.SessionSnapshot current =
                sessionManager.getSessionSnapshot();

        return current != null
                && current.isAuthenticated()
                && SessionManager.ROLE_BARBER.equals(
                current.getUserRole()
        )
                && AvailabilityResponse.isValidUuid(
                current.getUserId()
        )
                && sessionManager.isCurrentSession(
                screenSession
        );
    }

    private boolean ensureBarberSession() {
        if (!isActivityAvailable()) {
            return false;
        }

        if (hasValidBarberSession()) {
            return true;
        }

        requestVersion++;

        statusHandler.removeCallbacksAndMessages(
                null
        );

        if (timeOffAdapter != null) {

            timeOffAdapter.setActionsEnabled(
                    false
            );

            timeOffAdapter.submitList(null);
        }

        timeOffList =
                Collections.emptyList();

        clearPendingOperation();

        if (sessionManager != null
                && sessionManager.hasAuthenticatedSession()) {

            finish();

        } else {

            openLogin();
        }

        return false;
    }

    private void openLogin() {
        if (!isActivityAvailable()) {
            return;
        }

        isRedirectingToLogin = true;

        requestVersion++;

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

    private boolean hasActiveDialog() {
        return activeDialog != null
                && activeDialog.isShowing();
    }

    private void showDialog(
            @NonNull Dialog dialog
    ) {
        if (!isActivityAvailable()
                || hasActiveDialog()) {
            return;
        }

        activeDialog = dialog;

        dialog.setOnDismissListener(
                value -> {

                    if (activeDialog == dialog) {
                        activeDialog = null;
                    }
                }
        );

        dialog.show();
    }

    private void hideKeyboard() {
        View focusedView =
                getCurrentFocus();

        if (focusedView == null) {
            return;
        }

        InputMethodManager manager =
                (InputMethodManager) getSystemService(
                        Context.INPUT_METHOD_SERVICE
                );

        if (manager != null) {

            manager.hideSoftInputFromWindow(
                    focusedView.getWindowToken(),
                    0
            );
        }

        focusedView.clearFocus();
    }

    @NonNull
    private String getReasonText() {
        if (edtReason == null
                || edtReason.getText() == null) {
            return "";
        }

        return edtReason.getText().toString();
    }

    @Nullable
    private static String validatedDate(
            @Nullable String value
    ) {
        return AvailabilityResponse.isValidDate(
                value
        ) ? value : null;
    }

    @Nullable
    private static String validatedTime(
            @Nullable String value
    ) {
        if (value == null
                || !value.matches(
                "([01][0-9]|2[0-3]):[0-5][0-9]"
        )) {
            return null;
        }

        return value;
    }

    @Nullable
    private static Long parseLocalDateTime(
            @Nullable String date,
            @Nullable String time
    ) {
        if (validatedDate(date) == null
                || validatedTime(time) == null) {
            return null;
        }

        String value =
                date + " " + time;

        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        "yyyy-MM-dd HH:mm",
                        Locale.US
                );

        formatter.setTimeZone(
                VIETNAM_TIME_ZONE
        );

        formatter.setLenient(false);

        ParsePosition position =
                new ParsePosition(0);

        Date result =
                formatter.parse(
                        value,
                        position
                );

        if (result == null
                || position.getErrorIndex() >= 0
                || position.getIndex()
                != value.length()) {
            return null;
        }

        return result.getTime();
    }

    @NonNull
    private static Calendar pickerCalendar(
            @NonNull String date
    ) {
        Calendar calendar =
                Calendar.getInstance();

        calendar.clear();

        calendar.set(
                Integer.parseInt(
                        date.substring(0, 4)
                ),
                Integer.parseInt(
                        date.substring(5, 7)
                ) - 1,
                Integer.parseInt(
                        date.substring(8, 10)
                ),
                0,
                0,
                0
        );

        return calendar;
    }

    @NonNull
    private static String formatIsoDate(
            long timestamp
    ) {
        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        "yyyy-MM-dd",
                        Locale.US
                );

        formatter.setTimeZone(
                VIETNAM_TIME_ZONE
        );

        return formatter.format(
                new Date(timestamp)
        );
    }

    @NonNull
    private static String formatDisplayDate(
            @NonNull String date
    ) {
        if (validatedDate(date) == null) {
            return "—";
        }

        return date.substring(8, 10)
                + "/"
                + date.substring(5, 7)
                + "/"
                + date.substring(0, 4);
    }

    @NonNull
    private static String formatRangeTimestamp(
            long timestamp
    ) {
        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        "HH:mm 'ngày' dd/MM/yyyy",
                        VIETNAM_LOCALE
                );

        formatter.setTimeZone(
                VIETNAM_TIME_ZONE
        );

        return formatter.format(
                new Date(timestamp)
        );
    }

    @NonNull
    private static String formatDuration(
            long totalMinutes
    ) {
        if (totalMinutes <= 0) {
            return "—";
        }

        long days =
                totalMinutes / 1440L;

        long hours =
                (totalMinutes % 1440L) / 60L;

        long minutes =
                totalMinutes % 60L;

        StringBuilder result =
                new StringBuilder();

        appendDuration(
                result,
                days,
                "ngày"
        );

        appendDuration(
                result,
                hours,
                "giờ"
        );

        appendDuration(
                result,
                minutes,
                "phút"
        );

        return result.toString();
    }

    private static void appendDuration(
            @NonNull StringBuilder result,
            long value,
            @NonNull String unit
    ) {
        if (value <= 0) {
            return;
        }

        if (result.length() > 0) {
            result.append(" ");
        }

        result.append(value)
                .append(" ")
                .append(unit);
    }

    private static boolean sameId(
            @Nullable String first,
            @Nullable String second
    ) {
        return first != null
                && second != null
                && first.equalsIgnoreCase(
                second
        );
    }

    @NonNull
    private static String normalize(
            @Nullable String value
    ) {
        return value == null
                ? ""
                : value.trim();
    }

    @NonNull
    private static String fallback(
            @Nullable String value,
            @NonNull String defaultValue
    ) {
        String normalized =
                normalize(value);

        return normalized.isEmpty()
                ? defaultValue
                : normalized;
    }

    private void showMessage(
            @NonNull String message
    ) {
        Toast.makeText(
                this,
                message,
                Toast.LENGTH_SHORT
        ).show();
    }

    private void setText(
            int viewId,
            @Nullable String value
    ) {
        TextView textView =
                findViewById(viewId);

        textView.setText(value);
    }

    private void setVisible(
            int viewId,
            boolean visible
    ) {
        findViewById(viewId).setVisibility(
                visible
                        ? View.VISIBLE
                        : View.GONE
        );
    }

    private void setEnabled(
            int viewId,
            boolean enabled
    ) {
        findViewById(viewId).setEnabled(
                enabled
        );
    }
}