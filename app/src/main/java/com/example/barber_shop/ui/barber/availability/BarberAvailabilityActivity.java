package com.example.barber_shop.ui.barber.availability;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.NestedScrollView;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.dto.request.WeeklyScheduleRequest;
import com.example.barber_shop.data.remote.dto.request.WorkingDayRequest;
import com.example.barber_shop.data.remote.dto.request.WorkingShiftRequest;
import com.example.barber_shop.data.remote.dto.response.AvailabilityResponse;
import com.example.barber_shop.data.remote.dto.response.AvailabilitySlotResponse;
import com.example.barber_shop.data.remote.dto.response.BarberResponse;
import com.example.barber_shop.data.remote.dto.response.BookingResponse;
import com.example.barber_shop.data.remote.dto.response.BranchResponse;
import com.example.barber_shop.data.remote.dto.response.ServiceResponse;
import com.example.barber_shop.data.remote.dto.response.WeeklyScheduleResponse;
import com.example.barber_shop.data.repository.BarberBookingRemoteRepository;
import com.example.barber_shop.data.repository.BarberRepository;
import com.example.barber_shop.data.repository.BarberScheduleRemoteRepository;
import com.example.barber_shop.data.repository.BranchRepository;
import com.example.barber_shop.data.repository.ServiceRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.switchmaterial.SwitchMaterial;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;
import java.util.TreeMap;

public class BarberAvailabilityActivity extends AppCompatActivity {

    private static final String NOT_AVAILABLE = "—";

    private static final TimeZone VIETNAM_TIME_ZONE =
            TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private static final String[] DAY_NAMES = {
            "Thứ Hai",
            "Thứ Ba",
            "Thứ Tư",
            "Thứ Năm",
            "Thứ Sáu",
            "Thứ Bảy",
            "Chủ nhật"
    };

    private static final int TAB_WEEKLY = 0;
    private static final int TAB_SLOTS = 1;

    private SessionManager sessionManager;

    private SessionManager.SessionSnapshot screenSession;

    private WeeklyScheduleResponse weeklyResponse;

    private WeeklyScheduleRequest originalSchedule;
    private WeeklyScheduleRequest editedSchedule;

    private BarberResponse barberResponse;
    private BranchResponse branchResponse;

    private AvailabilityResponse availabilityResponse;

    private final List<ServiceResponse> assignedServices =
            new ArrayList<>();

    private final Set<Integer> expandedDays =
            new HashSet<>();

    private LinearLayout workingDaysContainer;

    private Spinner serviceSpinner;

    private RecyclerView slotsRecyclerView;

    private SlotAdapter slotAdapter;

    private MaterialButton weeklyTabButton;
    private MaterialButton slotsTabButton;

    private String barberId;
    private String selectedServiceId;

    private String weeklyError;
    private String branchError;
    private String serviceError;
    private String availabilityError;
    private String bookingError;
    private String saveMessage;

    private int saveMessageColor = R.color.text_secondary;

    private Integer bookingCount;

    private long selectedDateMillis;
    private long availabilityReceivedAt;

    private long scheduleRequestVersion;
    private long availabilityRequestVersion;
    private long bookingRequestVersion;
    private long mutationRequestVersion;

    private int selectedTab = TAB_WEEKLY;

    private boolean isWeeklyLoading;
    private boolean isBranchLoading;
    private boolean isServiceLoading;
    private boolean isAvailabilityLoading;
    private boolean isBookingLoading;
    private boolean isSaving;
    private boolean isSaveResultUnknown;
    private boolean isScheduleFresh;
    private boolean isUpdatingSpinner;
    private boolean isRedirectingToLogin;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);
        screenSession = sessionManager.getSessionSnapshot();

        if (!hasValidSession()) {
            openLogin();
            return;
        }

        selectedDateMillis = normalizeDate(
                System.currentTimeMillis()
        );

        expandedDays.add(1);

        restoreScreenState(savedInstanceState);

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_barber_availability
        );

        setupWindowInsets();
        initViews();
        setupRecyclerView();
        setupListeners();
        setupBackPressed();

        isWeeklyLoading = true;

        renderSelectedTab();
        renderWeekly();
        renderSelectedDate();
        renderSavedDailyShifts();
        renderAvailability();
        renderBookingCount();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (!ensureSession()) {
            return;
        }

        if (!isSaving) {
            reloadFromBackend();
        }
    }

    @Override
    protected void onDestroy() {
        scheduleRequestVersion++;
        availabilityRequestVersion++;
        bookingRequestVersion++;
        mutationRequestVersion++;

        if (slotsRecyclerView != null) {
            slotsRecyclerView.setAdapter(null);
        }

        super.onDestroy();
    }

    @Override
    protected void onSaveInstanceState(
            @NonNull Bundle outState
    ) {
        super.onSaveInstanceState(outState);

        if (screenSession == null) {
            return;
        }

        outState.putString(
                "session_generation",
                screenSession.getGeneration()
        );

        outState.putString(
                "session_user_id",
                screenSession.getUserId()
        );

        outState.putLong(
                "selected_date",
                selectedDateMillis
        );

        outState.putInt(
                "selected_tab",
                selectedTab
        );

        outState.putString(
                "selected_service_id",
                selectedServiceId
        );

        outState.putString(
                "barber_id",
                barberId
        );

        outState.putStringArrayList(
                "original_schedule",
                encodeSchedule(originalSchedule)
        );

        outState.putStringArrayList(
                "edited_schedule",
                encodeSchedule(editedSchedule)
        );

        outState.putBoolean(
                "unknown_save_result",
                isSaveResultUnknown || isSaving
        );

        outState.putIntegerArrayList(
                "expanded_days",
                new ArrayList<>(expandedDays)
        );
    }

    private void restoreScreenState(Bundle state) {
        if (state == null || screenSession == null) {
            return;
        }

        if (!screenSession.getGeneration().equals(
                state.getString("session_generation")
        ) || !screenSession.getUserId().equals(
                state.getString("session_user_id")
        )) {
            return;
        }

        selectedDateMillis = normalizeDate(
                state.getLong(
                        "selected_date",
                        selectedDateMillis
                )
        );

        selectedTab = state.getInt(
                "selected_tab",
                TAB_WEEKLY
        ) == TAB_SLOTS ? TAB_SLOTS : TAB_WEEKLY;

        selectedServiceId =
                state.getString("selected_service_id");

        barberId = state.getString("barber_id");

        originalSchedule = decodeSchedule(
                state.getStringArrayList("original_schedule")
        );

        editedSchedule = decodeSchedule(
                state.getStringArrayList("edited_schedule")
        );

        if (!AvailabilityResponse.isValidUuid(barberId)
                || originalSchedule == null
                || editedSchedule == null) {

            barberId = null;
            originalSchedule = null;
            editedSchedule = null;
        }

        isSaveResultUnknown = state.getBoolean(
                "unknown_save_result",
                false
        );

        ArrayList<Integer> restoredDays =
                state.getIntegerArrayList("expanded_days");

        if (restoredDays != null) {
            expandedDays.clear();

            for (Integer day : restoredDays) {
                if (day != null && day >= 1 && day <= 7) {
                    expandedDays.add(day);
                }
            }
        }

        isScheduleFresh = false;
    }

    private void setupWindowInsets() {
        View root = findViewById(
                R.id.barberAvailabilityRoot
        );

        int left = root.getPaddingLeft();
        int top = root.getPaddingTop();
        int right = root.getPaddingRight();
        int bottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (view, windowInsets) -> {

                    Insets insets = windowInsets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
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

        workingDaysContainer = findViewById(
                R.id.layoutBarberAvailabilityWorkingDays
        );

        serviceSpinner = findViewById(
                R.id.spinnerBarberAvailabilityService
        );

        slotsRecyclerView = findViewById(
                R.id.recyclerBarberAvailabilitySlots
        );

        weeklyTabButton = findViewById(
                R.id.btnBarberAvailabilityWeeklyTab
        );

        slotsTabButton = findViewById(
                R.id.btnBarberAvailabilitySlotsTab
        );
    }

    private void setupRecyclerView() {

        slotAdapter = new SlotAdapter();

        slotsRecyclerView.setLayoutManager(
                new GridLayoutManager(this, 2)
        );

        slotsRecyclerView.setNestedScrollingEnabled(false);
        slotsRecyclerView.setHasFixedSize(false);
        slotsRecyclerView.setAdapter(slotAdapter);
    }

    private void setupListeners() {

        findViewById(R.id.btnBarberAvailabilityBack)
                .setOnClickListener(v -> handleBack());

        findViewById(R.id.btnBarberAvailabilityRefresh)
                .setOnClickListener(v -> reloadFromBackend());

        weeklyTabButton.setOnClickListener(
                v -> selectTab(TAB_WEEKLY)
        );

        slotsTabButton.setOnClickListener(
                v -> selectTab(TAB_SLOTS)
        );

        findViewById(R.id.btnBarberAvailabilityWeeklyRetry)
                .setOnClickListener(v -> reloadFromBackend());

        findViewById(R.id.btnBarberAvailabilityAddSlot)
                .setOnClickListener(v -> showSelectWorkingDay());

        findViewById(R.id.btnBarberAvailabilitySaveWeekly)
                .setOnClickListener(v -> confirmSaveSchedule());

        findViewById(R.id.btnBarberAvailabilityRestoreWeekly)
                .setOnClickListener(v -> confirmRestoreSchedule());

        findViewById(R.id.btnBarberAvailabilityVerifyWeekly)
                .setOnClickListener(v -> reloadFromBackend());

        findViewById(R.id.btnBarberAvailabilitySelectDate)
                .setOnClickListener(v -> showDatePicker());

        findViewById(R.id.btnBarberAvailabilityToday)
                .setOnClickListener(v -> selectDate(
                        System.currentTimeMillis()
                ));

        findViewById(R.id.btnBarberAvailabilitySearch)
                .setOnClickListener(v -> searchAvailability());

        findViewById(R.id.btnBarberAvailabilityRetry)
                .setOnClickListener(v -> searchAvailability());

        findViewById(R.id.btnBarberAvailabilityTimeOff)
                .setOnClickListener(v -> openTimeOff());

        serviceSpinner.setOnItemSelectedListener(
                new AdapterView.OnItemSelectedListener() {

                    @Override
                    public void onItemSelected(
                            AdapterView<?> parent,
                            View view,
                            int position,
                            long id
                    ) {
                        if (isUpdatingSpinner) {
                            return;
                        }

                        String newServiceId = null;

                        int index = position - 1;

                        if (index >= 0
                                && index < assignedServices.size()) {

                            newServiceId =
                                    assignedServices.get(index).getId();
                        }

                        if (!sameValue(
                                selectedServiceId,
                                newServiceId
                        )) {

                            selectedServiceId = newServiceId;

                            invalidateAvailability();

                            renderAvailability();
                            renderControls();
                        }
                    }

                    @Override
                    public void onNothingSelected(
                            AdapterView<?> parent
                    ) {
                        if (isUpdatingSpinner) {
                            return;
                        }

                        selectedServiceId = null;

                        invalidateAvailability();

                        renderAvailability();
                        renderControls();
                    }
                }
        );
    }

    private void setupBackPressed() {

        getOnBackPressedDispatcher().addCallback(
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

        if (isSaving) {
            showToast("Đang lưu lịch làm việc.");
            return;
        }

        if (hasUnsavedChanges()
                || isSaveResultUnknown) {

            new MaterialAlertDialogBuilder(this)
                    .setTitle("Rời khỏi màn hình?")
                    .setMessage(
                            isSaveResultUnknown
                                    ? "Kết quả lưu chưa được xác định. "
                                      + "Bạn nên kiểm tra lại cấu hình trên hệ thống."
                                    : "Bạn có thay đổi chưa lưu. "
                                      + "Nếu thoát, bản nháp sẽ bị hủy."
                    )
                    .setNegativeButton(
                            "Ở lại",
                            null
                    )
                    .setPositiveButton(
                            "Thoát",
                            (dialog, which) -> finish()
                    )
                    .show();

            return;
        }

        finish();
    }

    private void selectTab(int tab) {

        if (!ensureSession() || isSaving) {
            return;
        }

        selectedTab = tab;

        renderSelectedTab();

        NestedScrollView scrollView =
                findViewById(
                        R.id.scrollBarberAvailability
                );

        scrollView.scrollTo(0, 0);

        if (tab == TAB_SLOTS) {

            renderSelectedDate();
            renderSavedDailyShifts();
            renderAvailability();

            if (!isBookingLoading
                    && bookingCount == null
                    && AvailabilityResponse.isValidUuid(barberId)) {

                loadBookingCount();
            }
        }

        renderControls();
    }

    private void renderSelectedTab() {

        boolean weeklySelected =
                selectedTab == TAB_WEEKLY;

        show(
                R.id.layoutBarberAvailabilityWeeklyTab,
                weeklySelected
        );

        show(
                R.id.layoutBarberAvailabilitySlotsTab,
                !weeklySelected
        );

        styleTabButton(
                weeklyTabButton,
                weeklySelected
        );

        styleTabButton(
                slotsTabButton,
                !weeklySelected
        );
    }

    private void styleTabButton(
            MaterialButton button,
            boolean selected
    ) {
        button.setBackgroundTintList(
                ColorStateList.valueOf(
                        color(
                                selected
                                        ? R.color.primary
                                        : R.color.primary_light
                        )
                )
        );

        button.setTextColor(
                color(
                        selected
                                ? R.color.white
                                : R.color.primary_dark
                )
        );

        button.setSelected(selected);
    }

    private void reloadFromBackend() {

        if (!ensureSession() || isSaving) {
            return;
        }

        long version = ++scheduleRequestVersion;

        isWeeklyLoading = true;
        isScheduleFresh = false;

        weeklyError = null;
        branchError = null;
        serviceError = null;

        barberResponse = null;
        branchResponse = null;

        assignedServices.clear();

        isBranchLoading = true;
        isServiceLoading = true;

        invalidateAvailability();

        bookingRequestVersion++;
        bookingCount = null;
        bookingError = null;
        isBookingLoading = false;

        renderWeekly();
        renderServiceSpinner();
        renderSavedDailyShifts();
        renderAvailability();
        renderBookingCount();

        BarberScheduleRemoteRepository.getMyWeeklySchedule(
                this,
                new BarberScheduleRemoteRepository.WeeklyScheduleCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull WeeklyScheduleResponse response
                    ) {
                        if (!canApplyScheduleResult(version)) {
                            return;
                        }

                        applyLoadedSchedule(
                                response,
                                version
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canApplyScheduleResult(version)) {
                            return;
                        }

                        handleWeeklyLoadError(message);
                    }
                }
        );
    }

    private void applyLoadedSchedule(
            WeeklyScheduleResponse response,
            long version
    ) {
        if (!response.isValid()) {
            handleWeeklyLoadError(
                    "Dữ liệu lịch làm việc không hợp lệ."
            );

            return;
        }

        WeeklyScheduleRequest loadedSchedule;

        try {

            loadedSchedule =
                    WeeklyScheduleRequest.fromResponse(
                            response
                    );

        } catch (IllegalArgumentException exception) {

            handleWeeklyLoadError(
                    exception.getMessage()
            );

            return;
        }

        boolean sameBarber =
                barberId != null
                        && barberId.equalsIgnoreCase(
                        response.getBarberId()
                );

        boolean preserveDraft =
                sameBarber
                        && editedSchedule != null
                        && editedSchedule.isValid()
                        && (hasUnsavedChanges()
                        || isSaveResultUnknown);

        boolean wasUnknown =
                isSaveResultUnknown && sameBarber;

        WeeklyScheduleRequest previousOriginal =
                originalSchedule;

        WeeklyScheduleRequest previousDraft =
                editedSchedule;

        barberId = response.getBarberId();
        weeklyResponse = response;

        originalSchedule = loadedSchedule;

        editedSchedule = preserveDraft
                ? previousDraft
                : loadedSchedule;

        isWeeklyLoading = false;
        isScheduleFresh = true;
        isSaveResultUnknown = false;

        weeklyError = null;

        if (wasUnknown) {

            if (loadedSchedule.equals(editedSchedule)) {

                setSaveMessage(
                        "Cấu hình trên hệ thống hiện khớp "
                                + "với lịch làm việc cần lưu.",
                        R.color.success
                );

            } else {

                setSaveMessage(
                        "Cấu hình trên hệ thống hiện khác bản nháp. "
                                + "Bản nháp đã được giữ lại. "
                                + "Vui lòng kiểm tra trước khi lưu tiếp.",
                        R.color.status_pending
                );
            }

        } else if (preserveDraft
                && previousOriginal != null
                && !previousOriginal.equals(loadedSchedule)) {

            setSaveMessage(
                    "Cấu hình trên hệ thống đã thay đổi. "
                            + "Bản nháp của bạn vẫn được giữ lại. "
                            + "Hãy kiểm tra hoặc khôi phục lịch đã lưu.",
                    R.color.status_pending
            );

        } else {

            clearSaveMessage();
        }

        renderWeekly();
        renderSavedDailyShifts();

        loadBarberProfile(
                version,
                barberId
        );

        if (selectedTab == TAB_SLOTS) {
            loadBookingCount();
        }
    }

    private void handleWeeklyLoadError(
            String message
    ) {
        isWeeklyLoading = false;
        isScheduleFresh = false;

        isBranchLoading = false;
        isServiceLoading = false;

        weeklyError = safeMessage(
                message,
                "Không thể tải lịch làm việc."
        );

        branchError =
                "Chưa lấy được thông tin hồ sơ Barber.";

        serviceError =
                "Chưa lấy được danh sách dịch vụ.";

        renderWeekly();
        renderServiceSpinner();
        renderSavedDailyShifts();
        renderControls();
    }

    private void loadBarberProfile(
            long version,
            String requestedBarberId
    ) {
        BarberRepository.getPublicBarberById(
                requestedBarberId,
                new BarberRepository.PublicBarberCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull BarberResponse response
                    ) {
                        if (!canApplyScheduleResult(version)) {
                            return;
                        }

                        if (!requestedBarberId.equalsIgnoreCase(
                                response.getId()
                        ) || !response.isActive()
                                || !screenSession.getUserId()
                                .equalsIgnoreCase(response.getUserId())
                                || !AvailabilityResponse.isValidUuid(
                                response.getBranchId()
                        )) {

                            handleBarberProfileError(
                                    "Thông tin hồ sơ Barber không hợp lệ."
                            );

                            return;
                        }

                        barberResponse = response;

                        loadBranch(
                                version,
                                response.getBranchId()
                        );

                        loadAssignedServices(
                                version,
                                response.getServiceIds()
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canApplyScheduleResult(version)) {
                            return;
                        }

                        handleBarberProfileError(message);
                    }
                }
        );
    }

    private void handleBarberProfileError(
            String message
    ) {
        barberResponse = null;
        branchResponse = null;

        isBranchLoading = false;
        isServiceLoading = false;

        branchError = safeMessage(
                message,
                "Không thể tải hồ sơ Barber công khai."
        );

        serviceError = branchError;

        assignedServices.clear();

        renderWeekly();
        renderServiceSpinner();
    }

    private void loadBranch(
            long version,
            String branchId
    ) {
        BranchRepository.getPublicBranchById(
                branchId,
                new BranchRepository.PublicBranchCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull BranchResponse response
                    ) {
                        if (!canApplyScheduleResult(version)) {
                            return;
                        }

                        isBranchLoading = false;

                        if (!branchId.equalsIgnoreCase(
                                response.getId()
                        ) || !response.isActive()) {

                            branchResponse = null;

                            branchError =
                                    "Chi nhánh không khả dụng.";

                        } else {

                            branchResponse = response;
                            branchError = null;
                        }

                        renderWeekly();
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canApplyScheduleResult(version)) {
                            return;
                        }

                        branchResponse = null;

                        isBranchLoading = false;

                        branchError = message;

                        renderWeekly();
                    }
                }
        );
    }

    private void loadAssignedServices(
            long version,
            List<String> serviceIds
    ) {
        Set<String> allowedIds = new HashSet<>();

        for (String id : serviceIds) {

            if (AvailabilityResponse.isValidUuid(id)) {

                allowedIds.add(
                        id.toLowerCase(Locale.ROOT)
                );
            }
        }

        ServiceRepository.getPublicServices(
                new ServiceRepository.PublicServicesCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull List<ServiceResponse> services
                    ) {
                        if (!canApplyScheduleResult(version)) {
                            return;
                        }

                        assignedServices.clear();

                        Set<String> usedIds =
                                new HashSet<>();

                        for (ServiceResponse service : services) {

                            if (service == null
                                    || !service.isActive()
                                    || service.getDurationMinutes() <= 0
                                    || !AvailabilityResponse.isValidUuid(
                                    service.getId()
                            )) {
                                continue;
                            }

                            String id = service.getId()
                                    .toLowerCase(Locale.ROOT);

                            if (allowedIds.contains(id)
                                    && usedIds.add(id)) {

                                assignedServices.add(service);
                            }
                        }

                        assignedServices.sort(
                                (first, second) ->
                                        getServiceName(first)
                                                .compareToIgnoreCase(
                                                        getServiceName(second)
                                                )
                        );

                        isServiceLoading = false;
                        serviceError = null;

                        renderServiceSpinner();
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canApplyScheduleResult(version)) {
                            return;
                        }

                        assignedServices.clear();

                        isServiceLoading = false;

                        serviceError = message;

                        renderServiceSpinner();
                    }
                }
        );
    }

    private void renderWeekly() {

        boolean hasSchedule =
                originalSchedule != null
                        && editedSchedule != null;

        show(
                R.id.layoutBarberAvailabilityWeeklyLoading,
                isWeeklyLoading
        );

        show(
                R.id.layoutBarberAvailabilityWeeklyContent,
                hasSchedule
        );

        show(
                R.id.layoutBarberAvailabilityWeeklyError,
                !isWeeklyLoading && weeklyError != null
        );

        if (weeklyError != null) {

            text(
                    R.id.txtBarberAvailabilityWeeklyError,
                    weeklyError
            );
        }

        if (!hasSchedule) {

            workingDaysContainer.removeAllViews();

            renderControls();

            return;
        }

        text(
                R.id.txtBarberAvailabilityWeeklyWorkingDays,
                editedSchedule.getWorkingDayCount() + "/7"
        );

        text(
                R.id.txtBarberAvailabilityWeeklyShiftCount,
                String.valueOf(
                        editedSchedule.getTotalShiftCount()
                )
        );

        text(
                R.id.txtBarberAvailabilityWeeklyDuration,
                formatDuration(
                        editedSchedule.getTotalDurationMinutes()
                )
        );

        String weeklyMessage;

        if (isWeeklyLoading) {

            weeklyMessage =
                    "Đang kiểm tra cấu hình trên hệ thống...";

        } else if (!isScheduleFresh) {

            weeklyMessage =
                    "Chưa xác minh được cấu hình mới nhất. "
                            + "Bản nháp được giữ lại.";

        } else if (hasUnsavedChanges()) {

            weeklyMessage =
                    "Đang hiển thị cấu hình nháp chưa lưu.";

        } else if (weeklyResponse != null
                && !weeklyResponse.hasConfiguredSchedule()) {

            weeklyMessage =
                    "Bạn chưa thiết lập lịch làm việc cố định.";

        } else if (editedSchedule.isEmptySchedule()) {

            weeklyMessage =
                    "Cấu hình hiện không có ca làm việc.";

        } else {

            weeklyMessage =
                    "Cấu hình lịch làm việc đã được lưu.";
        }

        text(
                R.id.txtBarberAvailabilityWeeklyMessage,
                weeklyMessage
        );

        renderBranchInformation();
        renderWorkingDays();
        renderDraftStatus();
        renderControls();
    }

    private void renderBranchInformation() {

        if (isBranchLoading) {

            text(
                    R.id.txtBarberAvailabilityBranchName,
                    "Đang tải thông tin chi nhánh..."
            );

            text(
                    R.id.txtBarberAvailabilityBranchHours,
                    NOT_AVAILABLE
            );

            text(
                    R.id.txtBarberAvailabilityBranchMessage,
                    "Đang lấy giờ hoạt động từ hệ thống."
            );

            return;
        }

        if (branchResponse == null) {

            text(
                    R.id.txtBarberAvailabilityBranchName,
                    "Chưa tải được chi nhánh"
            );

            text(
                    R.id.txtBarberAvailabilityBranchHours,
                    NOT_AVAILABLE
            );

            text(
                    R.id.txtBarberAvailabilityBranchMessage,
                    safeMessage(
                            branchError,
                            "Không có thông tin giờ hoạt động."
                    ) + " Backend sẽ kiểm tra giờ làm việc khi lưu."
            );

            return;
        }

        text(
                R.id.txtBarberAvailabilityBranchName,
                safeMessage(
                        branchResponse.getName(),
                        branchResponse.getId()
                )
        );

        int opening = timeToMinutes(
                branchResponse.getOpeningTime()
        );

        int closing = timeToMinutes(
                branchResponse.getClosingTime()
        );

        if (opening < 0 || closing <= opening) {

            text(
                    R.id.txtBarberAvailabilityBranchHours,
                    NOT_AVAILABLE
            );

            text(
                    R.id.txtBarberAvailabilityBranchMessage,
                    "Giờ hoạt động chi nhánh không hợp lệ. "
                            + "Vui lòng liên hệ Admin."
            );

            return;
        }

        text(
                R.id.txtBarberAvailabilityBranchHours,
                minutesToTime(opening)
                        + " – "
                        + minutesToTime(closing)
        );

        text(
                R.id.txtBarberAvailabilityBranchMessage,
                "Các ca làm việc phải nằm trong "
                        + "giờ hoạt động của chi nhánh."
        );
    }

    private void renderWorkingDays() {

        workingDaysContainer.removeAllViews();

        if (editedSchedule == null) {
            return;
        }

        for (int day = 1; day <= 7; day++) {

            workingDaysContainer.addView(
                    createWorkingDayCard(day)
            );
        }
    }

    private MaterialCardView createWorkingDayCard(
            int dayOfWeek
    ) {
        List<WorkingShiftRequest> shifts =
                editedSchedule.getShiftsForDay(
                        dayOfWeek
                );

        boolean working = !shifts.isEmpty();

        boolean expanded =
                expandedDays.contains(dayOfWeek);

        MaterialCardView card = new MaterialCardView(this);

        LinearLayout.LayoutParams cardParams =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                );

        cardParams.bottomMargin = dp(12);

        card.setLayoutParams(cardParams);

        card.setRadius(dp(16));
        card.setCardElevation(0);
        card.setCardBackgroundColor(color(R.color.surface));
        card.setStrokeWidth(dp(1));
        card.setStrokeColor(color(R.color.border_default));

        LinearLayout content =
                new LinearLayout(this);

        content.setOrientation(LinearLayout.VERTICAL);

        content.setPadding(
                dp(14),
                dp(12),
                dp(14),
                dp(14)
        );

        card.addView(content);

        LinearLayout header =
                new LinearLayout(this);

        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        content.addView(header);

        LinearLayout titleContainer =
                new LinearLayout(this);

        titleContainer.setOrientation(
                LinearLayout.VERTICAL
        );

        titleContainer.setLayoutParams(
                new LinearLayout.LayoutParams(
                        0,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        1
                )
        );

        TextView title = createText(
                (expanded ? "▾ " : "▸ ")
                        + DAY_NAMES[dayOfWeek - 1],
                16,
                R.color.text_primary,
                true
        );

        TextView summary = createText(
                working
                        ? shifts.size()
                          + " ca · "
                          + formatDuration(
                        editedSchedule.getDurationMinutesForDay(
                                dayOfWeek
                        )
                )
                        : "Ngày nghỉ cố định",
                12,
                R.color.text_secondary,
                false
        );

        titleContainer.addView(title);
        titleContainer.addView(summary);

        titleContainer.setContentDescription(
                DAY_NAMES[dayOfWeek - 1]
                        + (expanded
                        ? ", thu gọn"
                        : ", mở rộng")
        );

        titleContainer.setOnClickListener(v -> {

            if (expandedDays.contains(dayOfWeek)) {
                expandedDays.remove(dayOfWeek);
            } else {
                expandedDays.add(dayOfWeek);
            }

            renderWorkingDays();
        });

        header.addView(titleContainer);

        SwitchMaterial daySwitch =
                new SwitchMaterial(this);

        daySwitch.setContentDescription(
                "Ngày làm việc "
                        + DAY_NAMES[dayOfWeek - 1]
        );

        daySwitch.setChecked(working);

        daySwitch.setEnabled(canEditSchedule());

        daySwitch.setOnCheckedChangeListener(
                (buttonView, checked) -> {

                    if (!canEditSchedule()) {
                        renderWorkingDays();
                        return;
                    }

                    if (checked && !working) {

                        expandedDays.add(dayOfWeek);

                        renderWorkingDays();

                        showShiftEditor(
                                dayOfWeek,
                                -1
                        );

                    } else if (!checked && working) {

                        renderWorkingDays();

                        confirmRemoveWorkingDay(
                                dayOfWeek
                        );
                    }
                }
        );

        header.addView(daySwitch);

        if (expanded) {

            if (shifts.isEmpty()) {

                TextView empty = createText(
                        "Không có ca làm việc trong ngày.",
                        13,
                        R.color.text_secondary,
                        false
                );

                LinearLayout.LayoutParams emptyParams =
                        new LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT
                        );

                emptyParams.topMargin = dp(14);

                content.addView(
                        empty,
                        emptyParams
                );

            } else {

                for (int i = 0; i < shifts.size(); i++) {

                    content.addView(
                            createShiftRow(
                                    dayOfWeek,
                                    i,
                                    shifts.get(i)
                            )
                    );
                }
            }

            MaterialButton addButton =
                    createActionButton(
                            "+ Thêm ca làm việc",
                            R.color.primary_light,
                            R.color.primary_dark
                    );

            addButton.setEnabled(
                    canEditSchedule()
                            && shifts.size()
                            < WorkingDayRequest.MAX_SHIFTS_PER_DAY
            );

            addButton.setOnClickListener(
                    v -> showShiftEditor(
                            dayOfWeek,
                            -1
                    )
            );

            LinearLayout.LayoutParams addParams =
                    new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                    );

            addParams.topMargin = dp(10);

            content.addView(
                    addButton,
                    addParams
            );
        }

        return card;
    }

    private View createShiftRow(
            int dayOfWeek,
            int index,
            WorkingShiftRequest shift
    ) {
        MaterialCardView card =
                new MaterialCardView(this);

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                );

        params.topMargin = dp(12);

        card.setLayoutParams(params);

        card.setRadius(dp(12));
        card.setCardElevation(0);
        card.setStrokeWidth(0);
        card.setCardBackgroundColor(
                color(R.color.primary_light)
        );

        LinearLayout row =
                new LinearLayout(this);

        row.setOrientation(LinearLayout.VERTICAL);

        row.setPadding(
                dp(12),
                dp(12),
                dp(12),
                dp(8)
        );

        row.addView(
                createText(
                        "Ca " + (index + 1)
                                + " · "
                                + formatDuration(
                                shift.getDurationMinutes()
                        ),
                        12,
                        R.color.text_secondary,
                        false
                )
        );

        row.addView(
                createText(
                        shift.getStartTime()
                                + " – "
                                + shift.getEndTime(),
                        16,
                        R.color.primary_dark,
                        true
                )
        );

        LinearLayout actions =
                new LinearLayout(this);

        actions.setOrientation(
                LinearLayout.HORIZONTAL
        );

        MaterialButton editButton =
                createActionButton(
                        "Chỉnh sửa",
                        R.color.surface,
                        R.color.primary
                );

        MaterialButton deleteButton =
                createActionButton(
                        "Xóa ca",
                        R.color.surface,
                        R.color.error
                );

        editButton.setEnabled(canEditSchedule());
        deleteButton.setEnabled(canEditSchedule());

        editButton.setOnClickListener(
                v -> showShiftEditor(
                        dayOfWeek,
                        index
                )
        );

        deleteButton.setOnClickListener(
                v -> confirmDeleteShift(
                        dayOfWeek,
                        index
                )
        );

        LinearLayout.LayoutParams editParams =
                new LinearLayout.LayoutParams(
                        0,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        1
                );

        editParams.rightMargin = dp(6);

        actions.addView(editButton, editParams);

        actions.addView(
                deleteButton,
                new LinearLayout.LayoutParams(
                        0,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        1
                )
        );

        row.addView(actions);

        card.addView(row);

        return card;
    }

    private void showSelectWorkingDay() {

        if (!canEditSchedule()) {
            return;
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle("Chọn ngày thêm ca")
                .setItems(
                        DAY_NAMES,
                        (dialog, which) -> {

                            int day = which + 1;

                            expandedDays.add(day);

                            showShiftEditor(
                                    day,
                                    -1
                            );
                        }
                )
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void showShiftEditor(
            int dayOfWeek,
            int editIndex
    ) {
        if (!canEditSchedule()
                || dayOfWeek < 1
                || dayOfWeek > 7) {
            return;
        }

        List<WorkingShiftRequest> shifts =
                editedSchedule.getShiftsForDay(
                        dayOfWeek
                );

        if (editIndex >= shifts.size()) {
            return;
        }

        if (editIndex < 0
                && shifts.size()
                >= WorkingDayRequest.MAX_SHIFTS_PER_DAY) {

            showToast(
                    "Mỗi ngày chỉ được có tối đa 8 ca làm việc."
            );

            return;
        }

        int suggestedStart = 9 * 60;
        int suggestedEnd = 10 * 60;

        if (editIndex >= 0) {

            WorkingShiftRequest shift =
                    shifts.get(editIndex);

            suggestedStart = shift.getStartMinutes();
            suggestedEnd = shift.getEndMinutes();

        } else if (branchResponse != null) {

            int opening = timeToMinutes(
                    branchResponse.getOpeningTime()
            );

            int closing = timeToMinutes(
                    branchResponse.getClosingTime()
            );

            if (opening >= 0 && closing > opening) {

                suggestedStart = opening;

                suggestedEnd = Math.min(
                        opening + 60,
                        closing
                );
            }
        }

        final int initialEnd = suggestedEnd;

        TimePickerDialog startPicker =
                new TimePickerDialog(
                        this,
                        (view, hour, minute) -> {

                            if (!canEditSchedule()) {
                                return;
                            }

                            int startMinutes =
                                    hour * 60 + minute;

                            int endSuggestion =
                                    initialEnd > startMinutes
                                            ? initialEnd
                                            : Math.min(
                                            startMinutes + 60,
                                            1439
                                    );

                            showEndTimePicker(
                                    dayOfWeek,
                                    editIndex,
                                    startMinutes,
                                    endSuggestion
                            );
                        },
                        suggestedStart / 60,
                        suggestedStart % 60,
                        true
                );

        startPicker.setTitle(
                DAY_NAMES[dayOfWeek - 1]
                        + " – Giờ bắt đầu"
        );

        startPicker.show();
    }

    private void showEndTimePicker(
            int dayOfWeek,
            int editIndex,
            int startMinutes,
            int suggestedEnd
    ) {
        TimePickerDialog endPicker =
                new TimePickerDialog(
                        this,
                        (view, hour, minute) -> {

                            if (!canEditSchedule()) {
                                return;
                            }

                            WorkingShiftRequest shift =
                                    new WorkingShiftRequest(
                                            minutesToTime(
                                                    startMinutes
                                            ),
                                            minutesToTime(
                                                    hour * 60 + minute
                                            )
                                    );

                            applyShift(
                                    dayOfWeek,
                                    editIndex,
                                    shift
                            );
                        },
                        suggestedEnd / 60,
                        suggestedEnd % 60,
                        true
                );

        endPicker.setTitle(
                DAY_NAMES[dayOfWeek - 1]
                        + " – Giờ kết thúc"
        );

        endPicker.show();
    }

    private void applyShift(
            int dayOfWeek,
            int editIndex,
            WorkingShiftRequest shift
    ) {
        if (!canEditSchedule()) {
            return;
        }

        if (!shift.isValid()) {

            showErrorDialog(
                    "Ca làm việc không hợp lệ",
                    "Giờ kết thúc phải lớn hơn giờ bắt đầu."
            );

            return;
        }

        String branchValidation =
                validateShiftWithinBranch(shift);

        if (branchValidation != null) {

            showErrorDialog(
                    "Giờ làm việc không hợp lệ",
                    branchValidation
            );

            return;
        }

        List<WorkingShiftRequest> shifts =
                new ArrayList<>(
                        editedSchedule.getShiftsForDay(
                                dayOfWeek
                        )
                );

        if (editIndex >= 0) {

            if (editIndex >= shifts.size()) {
                return;
            }

            shifts.set(editIndex, shift);

        } else {

            if (shifts.size()
                    >= WorkingDayRequest.MAX_SHIFTS_PER_DAY) {

                showToast(
                        "Đã đạt giới hạn số ca làm việc."
                );

                return;
            }

            shifts.add(shift);
        }

        WorkingDayRequest dayRequest =
                new WorkingDayRequest(
                        dayOfWeek,
                        shifts
                );

        if (dayRequest.hasOverlappingShifts()) {

            showErrorDialog(
                    "Ca làm việc bị chồng chéo",
                    "Vui lòng chọn khoảng thời gian "
                            + "không trùng với các ca hiện có."
            );

            return;
        }

        if (!dayRequest.isValid()) {

            showErrorDialog(
                    "Dữ liệu không hợp lệ",
                    "Không thể cập nhật ca làm việc."
            );

            return;
        }

        replaceDraftDay(
                dayOfWeek,
                shifts
        );

        expandedDays.add(dayOfWeek);

        renderWeekly();
    }

    private void confirmDeleteShift(
            int dayOfWeek,
            int index
    ) {
        if (!canEditSchedule()) {
            return;
        }

        List<WorkingShiftRequest> shifts =
                editedSchedule.getShiftsForDay(
                        dayOfWeek
                );

        if (index < 0 || index >= shifts.size()) {
            return;
        }

        WorkingShiftRequest shift =
                shifts.get(index);

        new MaterialAlertDialogBuilder(this)
                .setTitle("Xóa ca làm việc?")
                .setMessage(
                        DAY_NAMES[dayOfWeek - 1]
                                + "\n"
                                + shift.getStartTime()
                                + " – "
                                + shift.getEndTime()
                                + "\n\n"
                                + "Thay đổi chỉ được áp dụng "
                                + "khi bạn nhấn Lưu lịch làm việc."
                )
                .setNegativeButton("Hủy", null)
                .setPositiveButton(
                        "Xóa",
                        (dialog, which) -> {

                            if (!canEditSchedule()) {
                                return;
                            }

                            List<WorkingShiftRequest> updated =
                                    new ArrayList<>(
                                            editedSchedule.getShiftsForDay(
                                                    dayOfWeek
                                            )
                                    );

                            if (index >= updated.size()
                                    || !shift.equals(
                                    updated.get(index)
                            )) {
                                return;
                            }

                            updated.remove(index);

                            replaceDraftDay(
                                    dayOfWeek,
                                    updated
                            );

                            renderWeekly();
                        }
                )
                .show();
    }

    private void confirmRemoveWorkingDay(
            int dayOfWeek
    ) {
        if (!canEditSchedule()) {
            return;
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle("Thiết lập ngày nghỉ cố định?")
                .setMessage(
                        "Toàn bộ ca làm việc của "
                                + DAY_NAMES[dayOfWeek - 1]
                                + " sẽ được loại khỏi bản nháp."
                )
                .setNegativeButton("Hủy", null)
                .setPositiveButton(
                        "Xác nhận",
                        (dialog, which) -> {

                            if (!canEditSchedule()) {
                                return;
                            }

                            replaceDraftDay(
                                    dayOfWeek,
                                    Collections.emptyList()
                            );

                            renderWeekly();
                        }
                )
                .show();
    }

    private void replaceDraftDay(
            int dayOfWeek,
            List<WorkingShiftRequest> shifts
    ) {
        if (!canEditSchedule()) {
            return;
        }

        List<WorkingDayRequest> updatedDays =
                new ArrayList<>();

        for (WorkingDayRequest day
                : editedSchedule.getWorkingDays()) {

            if (day.getDayOfWeek() != dayOfWeek) {

                updatedDays.add(day);
            }
        }

        if (!shifts.isEmpty()) {

            updatedDays.add(
                    new WorkingDayRequest(
                            dayOfWeek,
                            shifts
                    )
            );
        }

        WeeklyScheduleRequest updatedSchedule =
                new WeeklyScheduleRequest(
                        updatedDays
                );

        if (!updatedSchedule.isValid()) {

            showToast(
                    "Cấu hình lịch làm việc không hợp lệ."
            );

            return;
        }

        editedSchedule = updatedSchedule;

        renderDraftStatus();
        renderControls();
    }

    private String validateShiftWithinBranch(
            WorkingShiftRequest shift
    ) {
        if (branchResponse == null) {
            return null;
        }

        int opening = timeToMinutes(
                branchResponse.getOpeningTime()
        );

        int closing = timeToMinutes(
                branchResponse.getClosingTime()
        );

        if (opening < 0 || closing <= opening) {

            return "Giờ hoạt động chi nhánh "
                    + "chưa được thiết lập hợp lệ.";
        }

        if (shift.getStartMinutes() < opening
                || shift.getEndMinutes() > closing) {

            return "Ca làm việc phải nằm trong khoảng "
                    + minutesToTime(opening)
                    + " – "
                    + minutesToTime(closing)
                    + ".";
        }

        return null;
    }

    private String validateScheduleBeforeSave() {

        if (editedSchedule == null
                || !editedSchedule.isValid()) {

            return "Cấu hình lịch làm việc không hợp lệ.";
        }

        if (branchResponse != null) {

            int opening = timeToMinutes(
                    branchResponse.getOpeningTime()
            );

            int closing = timeToMinutes(
                    branchResponse.getClosingTime()
            );

            if (opening < 0 || closing <= opening) {

                return "Giờ hoạt động chi nhánh không hợp lệ. "
                        + "Vui lòng liên hệ Admin.";
            }
        }

        for (WorkingDayRequest day
                : editedSchedule.getWorkingDays()) {

            for (WorkingShiftRequest shift
                    : day.getShifts()) {

                String error =
                        validateShiftWithinBranch(shift);

                if (error != null) {

                    return DAY_NAMES[
                            day.getDayOfWeek() - 1
                            ] + ": " + error;
                }
            }
        }

        return null;
    }

    private boolean hasUnsavedChanges() {

        return originalSchedule != null
                && editedSchedule != null
                && !originalSchedule.equals(
                editedSchedule
        );
    }

    private boolean canEditSchedule() {

        return hasValidSession()
                && isScheduleFresh
                && !isWeeklyLoading
                && !isSaving
                && !isSaveResultUnknown
                && originalSchedule != null
                && editedSchedule != null;
    }

    private void confirmRestoreSchedule() {

        if (!canEditSchedule()
                || !hasUnsavedChanges()) {
            return;
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle("Khôi phục lịch đã lưu?")
                .setMessage(
                        "Các thay đổi chưa lưu sẽ bị loại bỏ."
                )
                .setNegativeButton("Hủy", null)
                .setPositiveButton(
                        "Khôi phục",
                        (dialog, which) -> {

                            if (!canEditSchedule()) {
                                return;
                            }

                            editedSchedule =
                                    originalSchedule;

                            clearSaveMessage();

                            renderWeekly();
                        }
                )
                .show();
    }

    private void confirmSaveSchedule() {

        if (!canEditSchedule()
                || !hasUnsavedChanges()) {
            return;
        }

        String error =
                validateScheduleBeforeSave();

        if (error != null) {

            showErrorDialog(
                    "Không thể lưu lịch",
                    error
            );

            return;
        }

        String message =
                editedSchedule.isEmptySchedule()
                        ? "Bạn đang thiết lập nghỉ toàn bộ tuần. "
                          + "Khách hàng sẽ không thể đặt lịch mới "
                          + "theo cấu hình này nếu Backend chấp nhận."
                        : "Toàn bộ lịch làm việc hàng tuần "
                          + "trên hệ thống sẽ được thay thế "
                          + "bằng cấu hình đang chỉnh sửa.";

        message += "\n\nSố ngày làm việc: "
                + editedSchedule.getWorkingDayCount()
                + "/7\nSố ca: "
                + editedSchedule.getTotalShiftCount()
                + "\nThời lượng: "
                + formatDuration(
                editedSchedule.getTotalDurationMinutes()
        );

        if (branchResponse == null) {

            message += "\n\nChưa kiểm tra được giờ "
                    + "hoạt động chi nhánh tại ứng dụng. "
                    + "Backend sẽ xác minh khi lưu.";
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle("Xác nhận lưu lịch làm việc")
                .setMessage(message)
                .setNegativeButton("Hủy", null)
                .setPositiveButton(
                        "Lưu lịch",
                        (dialog, which) -> saveSchedule()
                )
                .show();
    }

    private void saveSchedule() {

        if (!ensureSession()
                || !canEditSchedule()
                || !hasUnsavedChanges()) {
            return;
        }

        String error =
                validateScheduleBeforeSave();

        if (error != null) {

            showErrorDialog(
                    "Không thể lưu lịch",
                    error
            );

            return;
        }

        WeeklyScheduleRequest submittedSchedule =
                editedSchedule;

        long version =
                ++mutationRequestVersion;

        isSaving = true;

        clearSaveMessage();

        invalidateAvailability();

        renderWeekly();
        renderAvailability();

        BarberScheduleRemoteRepository
                .replaceMyWeeklySchedule(
                        this,
                        barberId,
                        submittedSchedule,
                        new BarberScheduleRemoteRepository.WeeklyScheduleUpdateCallback() {

                            @Override
                            public void onSuccess(
                                    @NonNull WeeklyScheduleResponse response
                            ) {
                                if (!canApplyMutationResult(
                                        version
                                )) {
                                    return;
                                }

                                WeeklyScheduleRequest savedSchedule;

                                try {

                                    savedSchedule =
                                            WeeklyScheduleRequest.fromResponse(
                                                    response
                                            );

                                } catch (IllegalArgumentException exception) {

                                    handleUnknownSaveResult(
                                            "Không thể xác minh cấu hình đã lưu."
                                    );

                                    return;
                                }

                                if (!submittedSchedule.equals(
                                        savedSchedule
                                )) {

                                    handleUnknownSaveResult(
                                            "Cấu hình trả về không khớp với bản nháp."
                                    );

                                    return;
                                }

                                isSaving = false;

                                isSaveResultUnknown = false;
                                isScheduleFresh = true;

                                weeklyResponse = response;

                                originalSchedule =
                                        savedSchedule;

                                editedSchedule =
                                        savedSchedule;

                                setSaveMessage(
                                        "Lưu lịch làm việc thành công.",
                                        R.color.success
                                );

                                invalidateAvailability();

                                renderWeekly();
                                renderSavedDailyShifts();
                                renderAvailability();

                                showToast(
                                        "Đã lưu lịch làm việc."
                                );
                            }

                            @Override
                            public void onError(
                                    @NonNull String message
                            ) {
                                if (!canApplyMutationResult(
                                        version
                                )) {
                                    return;
                                }

                                isSaving = false;

                                setSaveMessage(
                                        message,
                                        R.color.error
                                );

                                renderWeekly();
                            }

                            @Override
                            public void onUnknownResult(
                                    @NonNull String message
                            ) {
                                if (!canApplyMutationResult(
                                        version
                                )) {
                                    return;
                                }

                                handleUnknownSaveResult(
                                        message
                                );
                            }
                        }
                );
    }

    private void handleUnknownSaveResult(
            String message
    ) {
        isSaving = false;

        isSaveResultUnknown = true;
        isScheduleFresh = false;

        setSaveMessage(
                safeMessage(
                        message,
                        "Chưa xác định được kết quả lưu."
                ),
                R.color.status_pending
        );

        invalidateAvailability();

        renderWeekly();
        renderAvailability();
    }

    private void renderDraftStatus() {

        String status;
        int statusColor;

        if (isSaving) {

            status = "Đang lưu lịch làm việc...";
            statusColor = R.color.status_pending;

        } else if (isSaveResultUnknown) {

            status = "Chưa xác định kết quả lưu.";
            statusColor = R.color.status_pending;

        } else if (!isScheduleFresh) {

            status = "Cần kiểm tra lại cấu hình trên hệ thống.";
            statusColor = R.color.status_pending;

        } else if (hasUnsavedChanges()) {

            status = "Có thay đổi chưa lưu.";
            statusColor = R.color.status_pending;

        } else {

            status = "Không có thay đổi chưa lưu.";
            statusColor = R.color.success;
        }

        text(
                R.id.txtBarberAvailabilityDraftStatus,
                status
        );

        textColor(
                R.id.txtBarberAvailabilityDraftStatus,
                statusColor
        );

        show(
                R.id.layoutBarberAvailabilitySaving,
                isSaving
        );

        show(
                R.id.btnBarberAvailabilityVerifyWeekly,
                !isSaving
                        && !isWeeklyLoading
                        && (isSaveResultUnknown
                        || !isScheduleFresh)
        );

        show(
                R.id.txtBarberAvailabilitySaveMessage,
                saveMessage != null
        );

        if (saveMessage != null) {

            text(
                    R.id.txtBarberAvailabilitySaveMessage,
                    saveMessage
            );

            textColor(
                    R.id.txtBarberAvailabilitySaveMessage,
                    saveMessageColor
            );
        }

        show(
                R.id.txtBarberAvailabilityUnsavedNotice,
                hasUnsavedChanges()
                        || isSaveResultUnknown
        );
    }

    private void renderServiceSpinner() {

        isUpdatingSpinner = true;

        List<String> labels = new ArrayList<>();

        labels.add("Chọn dịch vụ");

        int selectedPosition = 0;

        for (int i = 0; i < assignedServices.size(); i++) {

            ServiceResponse service =
                    assignedServices.get(i);

            labels.add(
                    getServiceName(service)
                            + " · "
                            + service.getDurationMinutes()
                            + " phút"
            );

            if (selectedServiceId != null
                    && selectedServiceId.equalsIgnoreCase(
                    service.getId()
            )) {

                selectedPosition = i + 1;
            }
        }

        ArrayAdapter<String> adapter =
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_spinner_item,
                        labels
                );

        adapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );

        serviceSpinner.setAdapter(adapter);

        serviceSpinner.setSelection(
                selectedPosition,
                false
        );

        if (!isServiceLoading) {

            selectedServiceId =
                    selectedPosition > 0
                            ? assignedServices.get(
                            selectedPosition - 1
                    ).getId()
                            : null;
        }

        isUpdatingSpinner = false;

        if (isServiceLoading) {

            text(
                    R.id.txtBarberAvailabilityServiceMessage,
                    "Đang tải dịch vụ được phân công..."
            );

        } else if (serviceError != null) {

            text(
                    R.id.txtBarberAvailabilityServiceMessage,
                    serviceError
                            + " Vui lòng nhấn Làm mới."
            );

        } else if (assignedServices.isEmpty()) {

            text(
                    R.id.txtBarberAvailabilityServiceMessage,
                    "Bạn chưa có dịch vụ đang hoạt động "
                            + "được phân công."
            );

        } else {

            text(
                    R.id.txtBarberAvailabilityServiceMessage,
                    "Có "
                            + assignedServices.size()
                            + " dịch vụ được phân công."
            );
        }

        renderControls();
    }

    private void showDatePicker() {

        if (!ensureSession() || isSaving) {
            return;
        }

        Calendar calendar =
                vietnamCalendar(selectedDateMillis);

        DatePickerDialog dialog =
                new DatePickerDialog(
                        this,
                        (view, year, month, dayOfMonth) -> {

                            Calendar selected =
                                    Calendar.getInstance(
                                            VIETNAM_TIME_ZONE
                                    );

                            selected.clear();

                            selected.set(
                                    year,
                                    month,
                                    dayOfMonth,
                                    0,
                                    0,
                                    0
                            );

                            selectDate(
                                    selected.getTimeInMillis()
                            );
                        },
                        calendar.get(Calendar.YEAR),
                        calendar.get(Calendar.MONTH),
                        calendar.get(Calendar.DAY_OF_MONTH)
                );

        dialog.show();
    }

    private void selectDate(long timestamp) {

        if (!ensureSession() || isSaving) {
            return;
        }

        selectedDateMillis =
                normalizeDate(timestamp);

        invalidateAvailability();

        renderSelectedDate();
        renderSavedDailyShifts();
        renderAvailability();

        loadBookingCount();
    }

    private void renderSelectedDate() {

        String date = formatVietnamDate(
                selectedDateMillis,
                "EEEE, dd/MM/yyyy"
        );

        if (selectedDateMillis
                == normalizeDate(
                System.currentTimeMillis()
        )) {

            date += " • Hôm nay";
        }

        text(
                R.id.txtBarberAvailabilitySelectedDate,
                date
        );
    }

    private void renderSavedDailyShifts() {

        if (originalSchedule == null
                || !isScheduleFresh) {

            text(
                    R.id.txtBarberAvailabilityShiftStatus,
                    "Chưa xác minh được ca làm việc đã lưu."
            );

            text(
                    R.id.txtBarberAvailabilityShiftTime,
                    NOT_AVAILABLE
            );

            return;
        }

        int dayOfWeek =
                getBackendDayOfWeek(
                        selectedDateMillis
                );

        List<WorkingShiftRequest> shifts =
                originalSchedule.getShiftsForDay(
                        dayOfWeek
                );

        if (shifts.isEmpty()) {

            text(
                    R.id.txtBarberAvailabilityShiftStatus,
                    "Không có ca làm việc cố định."
            );

            text(
                    R.id.txtBarberAvailabilityShiftTime,
                    "Ngày này chưa có ca làm việc đã lưu."
            );

            return;
        }

        StringBuilder builder =
                new StringBuilder();

        for (int i = 0; i < shifts.size(); i++) {

            WorkingShiftRequest shift =
                    shifts.get(i);

            if (i > 0) {
                builder.append("\n");
            }

            builder.append("Ca ")
                    .append(i + 1)
                    .append(": ")
                    .append(shift.getStartTime())
                    .append(" – ")
                    .append(shift.getEndTime());
        }

        text(
                R.id.txtBarberAvailabilityShiftStatus,
                "Có "
                        + shifts.size()
                        + " ca làm việc đã lưu."
        );

        text(
                R.id.txtBarberAvailabilityShiftTime,
                builder.toString()
        );
    }

    private void searchAvailability() {

        if (!ensureSession()
                || isSaving
                || !isScheduleFresh
                || isSaveResultUnknown
                || isWeeklyLoading) {
            return;
        }

        ServiceResponse selectedService =
                findSelectedService();

        if (selectedService == null) {

            showToast(
                    "Vui lòng lựa chọn dịch vụ."
            );

            return;
        }

        if (!AvailabilityResponse.isValidUuid(
                barberId
        )) {

            showToast(
                    "Chưa xác định được hồ sơ Barber."
            );

            return;
        }

        final String requestedBarberId =
                barberId;

        final String requestedServiceId =
                selectedService.getId();

        final String requestedDate =
                formatVietnamDate(
                        selectedDateMillis,
                        "yyyy-MM-dd"
                );

        final long version =
                ++availabilityRequestVersion;

        final long globalVersion =
                scheduleRequestVersion;

        availabilityResponse = null;
        availabilityError = null;

        isAvailabilityLoading = true;

        renderAvailability();
        renderControls();

        loadBookingCount();

        BarberScheduleRemoteRepository.getAvailability(
                this,
                requestedBarberId,
                requestedServiceId,
                requestedDate,
                new BarberScheduleRemoteRepository.AvailabilityCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull AvailabilityResponse response
                    ) {
                        if (!canApplyAvailabilityResult(
                                version,
                                globalVersion,
                                requestedBarberId,
                                requestedServiceId,
                                requestedDate
                        )) {
                            return;
                        }

                        isAvailabilityLoading = false;

                        if (!response.matchesQuery(
                                requestedBarberId,
                                requestedServiceId,
                                requestedDate
                        )) {

                            availabilityResponse = null;

                            availabilityError =
                                    "Dữ liệu tra cứu không hợp lệ.";

                        } else {

                            availabilityResponse =
                                    response;

                            availabilityReceivedAt =
                                    System.currentTimeMillis();

                            availabilityError = null;
                        }

                        renderAvailability();
                        renderControls();
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canApplyAvailabilityResult(
                                version,
                                globalVersion,
                                requestedBarberId,
                                requestedServiceId,
                                requestedDate
                        )) {
                            return;
                        }

                        isAvailabilityLoading = false;

                        availabilityResponse = null;

                        availabilityError = message;

                        renderAvailability();
                        renderControls();
                    }
                }
        );
    }

    private void invalidateAvailability() {

        availabilityRequestVersion++;

        availabilityResponse = null;
        availabilityError = null;

        availabilityReceivedAt = 0;

        isAvailabilityLoading = false;
    }

    private void renderAvailability() {

        show(
                R.id.layoutBarberAvailabilityIdle,
                false
        );

        show(
                R.id.layoutBarberAvailabilityLoading,
                false
        );

        show(
                R.id.layoutBarberAvailabilityEmpty,
                false
        );

        show(
                R.id.layoutBarberAvailabilityError,
                false
        );

        show(
                R.id.recyclerBarberAvailabilitySlots,
                false
        );

        show(
                R.id.cardBarberAvailabilitySlotMetadata,
                false
        );

        show(
                R.id.txtBarberAvailabilityResultNotice,
                false
        );

        text(
                R.id.txtBarberAvailabilityFreeCount,
                NOT_AVAILABLE
        );

        slotAdapter.setSlots(
                Collections.emptyList()
        );

        if (isAvailabilityLoading) {

            show(
                    R.id.layoutBarberAvailabilityLoading,
                    true
            );

            text(
                    R.id.txtBarberAvailabilityResultCount,
                    "Đang tra cứu..."
            );

            return;
        }

        if (availabilityError != null) {

            show(
                    R.id.layoutBarberAvailabilityError,
                    true
            );

            text(
                    R.id.txtBarberAvailabilityError,
                    availabilityError
            );

            text(
                    R.id.txtBarberAvailabilityResultCount,
                    "Tra cứu thất bại"
            );

            return;
        }

        if (availabilityResponse == null) {

            show(
                    R.id.layoutBarberAvailabilityIdle,
                    true
            );

            text(
                    R.id.txtBarberAvailabilityResultCount,
                    "Chưa tra cứu"
            );

            return;
        }

        List<AvailabilitySlotResponse> slots =
                availabilityResponse.getSortedSlots();

        text(
                R.id.txtBarberAvailabilityFreeCount,
                String.valueOf(slots.size())
        );

        text(
                R.id.txtBarberAvailabilityResultCount,
                slots.size() + " khung giờ"
        );

        renderAvailabilityMetadata();

        show(
                R.id.txtBarberAvailabilityResultNotice,
                true
        );

        if (slots.isEmpty()) {

            text(
                    R.id.txtBarberAvailabilityEmptyTitle,
                    "Không có khung giờ trống"
            );

            text(
                    R.id.txtBarberAvailabilityEmptyMessage,
                    "Không có khung giờ có thể đặt "
                            + "cho ngày và dịch vụ đã chọn."
            );

            show(
                    R.id.layoutBarberAvailabilityEmpty,
                    true
            );

        } else {

            slotAdapter.setSlots(slots);

            show(
                    R.id.recyclerBarberAvailabilitySlots,
                    true
            );
        }
    }

    private void renderAvailabilityMetadata() {

        if (availabilityResponse == null) {
            return;
        }

        ServiceResponse service =
                findSelectedService();

        text(
                R.id.txtBarberAvailabilityResultService,
                "Dịch vụ: "
                        + (service == null
                        ? availabilityResponse.getServiceId()
                        : getServiceName(service))
        );

        text(
                R.id.txtBarberAvailabilityServiceDuration,
                availabilityResponse.getDurationMinutes()
                        + " phút"
        );

        text(
                R.id.txtBarberAvailabilitySlotInterval,
                availabilityResponse.getSlotIntervalMinutes()
                        + " phút"
        );

        text(
                R.id.txtBarberAvailabilityResultDate,
                "Ngày tra cứu: "
                        + formatVietnamDate(
                        selectedDateMillis,
                        "dd/MM/yyyy"
                )
        );

        text(
                R.id.txtBarberAvailabilityResultTimezone,
                "Múi giờ: "
                        + availabilityResponse.getTimezone()
        );

        text(
                R.id.txtBarberAvailabilityResultUpdatedAt,
                "Nhận kết quả lúc: "
                        + formatVietnamDate(
                        availabilityReceivedAt,
                        "HH:mm:ss, dd/MM/yyyy"
                )
        );

        show(
                R.id.cardBarberAvailabilitySlotMetadata,
                true
        );
    }

    private void loadBookingCount() {

        long version =
                ++bookingRequestVersion;

        bookingCount = null;
        bookingError = null;
        isBookingLoading = false;

        if (!ensureSession()
                || !AvailabilityResponse.isValidUuid(
                barberId
        )
                || !isScheduleFresh) {

            bookingError =
                    "Chưa xác minh được hồ sơ Barber.";

            renderBookingCount();

            return;
        }

        final long requestedDate =
                selectedDateMillis;

        final long globalVersion =
                scheduleRequestVersion;

        final String requestedBarberId =
                barberId;

        Calendar endCalendar =
                vietnamCalendar(requestedDate);

        endCalendar.add(
                Calendar.DAY_OF_MONTH,
                1
        );

        String startFrom =
                formatUtcTimestamp(
                        requestedDate
                );

        String startTo =
                formatUtcTimestamp(
                        endCalendar.getTimeInMillis()
                );

        isBookingLoading = true;

        renderBookingCount();

        BarberBookingRemoteRepository
                .getBarberBookingsFiltered(
                        this,
                        null,
                        startFrom,
                        startTo,
                        new BarberBookingRemoteRepository.BarberBookingsCallback() {

                            @Override
                            public void onSuccess(
                                    @NonNull List<BookingResponse> bookings
                            ) {
                                if (!canApplyBookingResult(
                                        version,
                                        globalVersion,
                                        requestedDate,
                                        requestedBarberId
                                )) {
                                    return;
                                }

                                isBookingLoading = false;

                                Set<String> bookingIds =
                                        new HashSet<>();

                                for (BookingResponse booking
                                        : bookings) {

                                    if (booking == null
                                            || !requestedBarberId
                                            .equalsIgnoreCase(
                                                    booking.getBarberId()
                                            )
                                            || !AvailabilityResponse
                                            .isValidUuid(
                                                    booking.getId()
                                            )
                                            || !bookingIds.add(
                                            booking.getId()
                                                    .toLowerCase(
                                                            Locale.ROOT
                                                    )
                                    )) {

                                        bookingCount = null;

                                        bookingError =
                                                "Danh sách lịch hẹn không hợp lệ.";

                                        renderBookingCount();

                                        return;
                                    }
                                }

                                bookingCount =
                                        bookings.size();

                                bookingError = null;

                                renderBookingCount();
                            }

                            @Override
                            public void onError(
                                    @NonNull String message
                            ) {
                                if (!canApplyBookingResult(
                                        version,
                                        globalVersion,
                                        requestedDate,
                                        requestedBarberId
                                )) {
                                    return;
                                }

                                isBookingLoading = false;

                                bookingCount = null;

                                bookingError = message;

                                renderBookingCount();
                            }
                        }
                );
    }

    private void renderBookingCount() {

        text(
                R.id.txtBarberAvailabilityBookingCount,
                bookingCount == null
                        ? NOT_AVAILABLE
                        : String.valueOf(bookingCount)
        );

        String message;

        if (isBookingLoading) {

            message = "Đang tải lịch hẹn trong ngày...";

        } else if (bookingError != null) {

            message = bookingError;

        } else if (bookingCount == null) {

            message = "Chưa tải dữ liệu lịch hẹn.";

        } else {

            message = "Tổng số lịch hẹn bắt đầu trong ngày, "
                    + "bao gồm tất cả trạng thái.";
        }

        text(
                R.id.txtBarberAvailabilityBookingMessage,
                message
        );
    }

    private void renderControls() {

        boolean canEdit =
                canEditSchedule();

        boolean dirty =
                hasUnsavedChanges();

        enable(
                R.id.btnBarberAvailabilitySaveWeekly,
                canEdit && dirty
        );

        enable(
                R.id.btnBarberAvailabilityRestoreWeekly,
                canEdit && dirty
        );

        enable(
                R.id.btnBarberAvailabilityAddSlot,
                canEdit
        );

        enable(
                R.id.btnBarberAvailabilityVerifyWeekly,
                !isSaving && !isWeeklyLoading
        );

        enable(
                R.id.btnBarberAvailabilityRefresh,
                !isSaving
        );

        enable(
                R.id.btnBarberAvailabilityWeeklyRetry,
                !isSaving
        );

        enable(
                R.id.btnBarberAvailabilityWeeklyTab,
                !isSaving
        );

        enable(
                R.id.btnBarberAvailabilitySlotsTab,
                !isSaving
        );

        enable(
                R.id.btnBarberAvailabilitySelectDate,
                !isSaving
        );

        enable(
                R.id.btnBarberAvailabilityToday,
                !isSaving
        );

        enable(
                R.id.btnBarberAvailabilityTimeOff,
                !isSaving
        );

        boolean canSearch =
                hasValidSession()
                        && isScheduleFresh
                        && !isWeeklyLoading
                        && !isSaving
                        && !isSaveResultUnknown
                        && !isServiceLoading
                        && !isAvailabilityLoading
                        && findSelectedService() != null;

        enable(
                R.id.btnBarberAvailabilitySearch,
                canSearch
        );

        enable(
                R.id.btnBarberAvailabilityRetry,
                canSearch
        );

        serviceSpinner.setEnabled(
                !isServiceLoading
                        && !isSaving
                        && !assignedServices.isEmpty()
        );

        show(
                R.id.txtBarberAvailabilityUnsavedNotice,
                dirty || isSaveResultUnknown
        );
    }

    private ServiceResponse findSelectedService() {

        if (selectedServiceId == null) {
            return null;
        }

        for (ServiceResponse service : assignedServices) {

            if (selectedServiceId.equalsIgnoreCase(
                    service.getId()
            )) {
                return service;
            }
        }

        return null;
    }

    private String getServiceName(
            ServiceResponse service
    ) {
        return safeMessage(
                service.getName(),
                service.getId()
        );
    }

    private void openTimeOff() {

        if (!ensureSession() || isSaving) {
            return;
        }

        showToast(
                "Chức năng đăng ký nghỉ sẽ được "
                        + "kết nối ở màn hình Time Off."
        );
    }

    private boolean canApplyScheduleResult(
            long version
    ) {
        return version == scheduleRequestVersion
                && ensureSession();
    }

    private boolean canApplyMutationResult(
            long version
    ) {
        return version == mutationRequestVersion
                && ensureSession();
    }

    private boolean canApplyAvailabilityResult(
            long version,
            long globalVersion,
            String requestedBarberId,
            String requestedServiceId,
            String requestedDate
    ) {
        return version == availabilityRequestVersion
                && globalVersion == scheduleRequestVersion
                && sameValue(
                requestedBarberId,
                barberId
        )
                && sameValue(
                requestedServiceId,
                selectedServiceId
        )
                && requestedDate.equals(
                formatVietnamDate(
                        selectedDateMillis,
                        "yyyy-MM-dd"
                )
        )
                && ensureSession();
    }

    private boolean canApplyBookingResult(
            long version,
            long globalVersion,
            long requestedDate,
            String requestedBarberId
    ) {
        return version == bookingRequestVersion
                && globalVersion == scheduleRequestVersion
                && requestedDate == selectedDateMillis
                && sameValue(
                requestedBarberId,
                barberId
        )
                && ensureSession();
    }

    private boolean hasValidSession() {

        if (sessionManager == null
                || screenSession == null
                || isFinishing()
                || isDestroyed()
                || isRedirectingToLogin) {
            return false;
        }

        SessionManager.SessionSnapshot current =
                sessionManager.getSessionSnapshot();

        return current != null
                && current.isAuthenticated()
                && SessionManager.ROLE_BARBER.equals(
                current.getUserRole()
        )
                && sessionManager.isCurrentSession(
                screenSession
        );
    }

    private boolean ensureSession() {

        if (isFinishing()
                || isDestroyed()
                || isRedirectingToLogin) {
            return false;
        }

        if (hasValidSession()) {
            return true;
        }

        openLogin();

        return false;
    }

    private void openLogin() {

        if (isRedirectingToLogin
                || isFinishing()
                || isDestroyed()) {
            return;
        }

        isRedirectingToLogin = true;

        scheduleRequestVersion++;
        availabilityRequestVersion++;
        bookingRequestVersion++;
        mutationRequestVersion++;

        originalSchedule = null;
        editedSchedule = null;
        availabilityResponse = null;

        assignedServices.clear();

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

    private ArrayList<String> encodeSchedule(
            WeeklyScheduleRequest schedule
    ) {
        if (schedule == null || !schedule.isValid()) {
            return null;
        }

        ArrayList<String> result =
                new ArrayList<>();

        for (WorkingDayRequest day
                : schedule.getWorkingDays()) {

            for (WorkingShiftRequest shift
                    : day.getShifts()) {

                result.add(
                        day.getDayOfWeek()
                                + "|"
                                + shift.getStartTime()
                                + "|"
                                + shift.getEndTime()
                );
            }
        }

        return result;
    }

    private WeeklyScheduleRequest decodeSchedule(
            ArrayList<String> encoded
    ) {
        if (encoded == null
                || encoded.size() > 56) {
            return null;
        }

        Map<Integer, List<WorkingShiftRequest>> grouped =
                new TreeMap<>();

        try {

            for (String item : encoded) {

                if (item == null) {
                    return null;
                }

                String[] parts =
                        item.split("\\|", -1);

                if (parts.length != 3) {
                    return null;
                }

                int day =
                        Integer.parseInt(parts[0]);

                if (day < 1 || day > 7) {
                    return null;
                }

                WorkingShiftRequest shift =
                        new WorkingShiftRequest(
                                parts[1],
                                parts[2]
                        );

                if (!shift.isValid()) {
                    return null;
                }

                List<WorkingShiftRequest> shifts =
                        grouped.get(day);

                if (shifts == null) {

                    shifts = new ArrayList<>();

                    grouped.put(day, shifts);
                }

                shifts.add(shift);
            }

        } catch (RuntimeException exception) {

            return null;
        }

        List<WorkingDayRequest> days =
                new ArrayList<>();

        for (Map.Entry<Integer,
                List<WorkingShiftRequest>> entry
                : grouped.entrySet()) {

            days.add(
                    new WorkingDayRequest(
                            entry.getKey(),
                            entry.getValue()
                    )
            );
        }

        WeeklyScheduleRequest schedule =
                new WeeklyScheduleRequest(days);

        return schedule.isValid()
                ? schedule
                : null;
    }

    private void setSaveMessage(
            String message,
            int colorRes
    ) {
        saveMessage = message;
        saveMessageColor = colorRes;
    }

    private void clearSaveMessage() {

        saveMessage = null;
        saveMessageColor = R.color.text_secondary;
    }

    private MaterialButton createActionButton(
            String label,
            int backgroundColorRes,
            int textColorRes
    ) {
        MaterialButton button =
                new MaterialButton(this);

        button.setText(label);
        button.setAllCaps(false);
        button.setTextSize(12);
        button.setMinHeight(dp(48));

        button.setCornerRadius(dp(10));

        button.setBackgroundTintList(
                ColorStateList.valueOf(
                        color(backgroundColorRes)
                )
        );

        button.setTextColor(
                color(textColorRes)
        );

        return button;
    }

    private TextView createText(
            String content,
            float size,
            int colorRes,
            boolean bold
    ) {
        TextView textView =
                new TextView(this);

        textView.setText(content);

        textView.setTextSize(
                TypedValue.COMPLEX_UNIT_SP,
                size
        );

        textView.setTextColor(
                color(colorRes)
        );

        if (bold) {

            textView.setTypeface(
                    textView.getTypeface(),
                    android.graphics.Typeface.BOLD
            );
        }

        return textView;
    }

    private void show(
            int viewId,
            boolean visible
    ) {
        findViewById(viewId).setVisibility(
                visible
                        ? View.VISIBLE
                        : View.GONE
        );
    }

    private void enable(
            int viewId,
            boolean enabled
    ) {
        findViewById(viewId).setEnabled(enabled);
    }

    private void text(
            int viewId,
            String value
    ) {
        TextView textView =
                findViewById(viewId);

        textView.setText(value);
    }

    private void textColor(
            int viewId,
            int colorRes
    ) {
        TextView textView =
                findViewById(viewId);

        textView.setTextColor(
                color(colorRes)
        );
    }

    private int color(int colorRes) {

        return ContextCompat.getColor(
                this,
                colorRes
        );
    }

    private int dp(float value) {

        return Math.round(
                TypedValue.applyDimension(
                        TypedValue.COMPLEX_UNIT_DIP,
                        value,
                        getResources().getDisplayMetrics()
                )
        );
    }

    private Calendar vietnamCalendar(
            long timestamp
    ) {
        Calendar calendar =
                Calendar.getInstance(
                        VIETNAM_TIME_ZONE
                );

        calendar.setTimeInMillis(timestamp);

        return calendar;
    }

    private long normalizeDate(long timestamp) {

        Calendar calendar =
                vietnamCalendar(timestamp);

        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);

        return calendar.getTimeInMillis();
    }

    private int getBackendDayOfWeek(
            long timestamp
    ) {
        int day = vietnamCalendar(timestamp)
                .get(Calendar.DAY_OF_WEEK);

        return day == Calendar.SUNDAY
                ? 7
                : day - 1;
    }

    private String formatVietnamDate(
            long timestamp,
            String pattern
    ) {
        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        pattern,
                        VIETNAM_LOCALE
                );

        formatter.setTimeZone(
                VIETNAM_TIME_ZONE
        );

        return formatter.format(
                new Date(timestamp)
        );
    }

    private String formatUtcTimestamp(
            long timestamp
    ) {
        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
                        Locale.US
                );

        formatter.setTimeZone(
                TimeZone.getTimeZone("UTC")
        );

        return formatter.format(
                new Date(timestamp)
        );
    }

    private int timeToMinutes(String value) {

        if (value == null
                || !value.matches(
                "^([01]\\d|2[0-3]):[0-5]\\d$"
        )) {
            return -1;
        }

        return Integer.parseInt(
                value.substring(0, 2)
        ) * 60
                + Integer.parseInt(
                value.substring(3, 5)
        );
    }

    private String minutesToTime(int minutes) {

        return String.format(
                Locale.US,
                "%02d:%02d",
                minutes / 60,
                minutes % 60
        );
    }

    private String formatDuration(long minutes) {

        if (minutes < 0) {
            return NOT_AVAILABLE;
        }

        long hours = minutes / 60;
        long remaining = minutes % 60;

        if (hours == 0) {
            return remaining + " phút";
        }

        if (remaining == 0) {
            return hours + " giờ";
        }

        return hours
                + " giờ "
                + remaining
                + " phút";
    }

    private String safeMessage(
            String value,
            String fallback
    ) {
        return value == null
                || value.trim().isEmpty()
                ? fallback
                : value.trim();
    }

    private boolean sameValue(
            String first,
            String second
    ) {
        if (first == null || second == null) {
            return first == second;
        }

        return first.equalsIgnoreCase(second);
    }

    private void showToast(String message) {

        if (isFinishing() || isDestroyed()) {
            return;
        }

        Toast.makeText(
                this,
                message,
                Toast.LENGTH_SHORT
        ).show();
    }

    private void showErrorDialog(
            String title,
            String message
    ) {
        if (isFinishing() || isDestroyed()) {
            return;
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton("Đóng", null)
                .show();
    }

    private class SlotAdapter extends
            RecyclerView.Adapter<SlotViewHolder> {

        private final List<AvailabilitySlotResponse> slots =
                new ArrayList<>();

        public void setSlots(
                List<AvailabilitySlotResponse> newSlots
        ) {
            slots.clear();

            if (newSlots != null) {
                slots.addAll(newSlots);
            }

            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public SlotViewHolder onCreateViewHolder(
                @NonNull ViewGroup parent,
                int viewType
        ) {
            MaterialCardView card =
                    new MaterialCardView(parent.getContext());

            RecyclerView.LayoutParams params =
                    new RecyclerView.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                    );

            params.setMargins(
                    dp(4),
                    dp(4),
                    dp(4),
                    dp(4)
            );

            card.setLayoutParams(params);

            card.setRadius(dp(12));
            card.setCardElevation(0);

            card.setStrokeWidth(dp(1));

            card.setStrokeColor(
                    color(R.color.border_default)
            );

            card.setCardBackgroundColor(
                    color(R.color.surface)
            );

            TextView textView = createText(
                    "",
                    14,
                    R.color.success,
                    true
            );

            textView.setGravity(Gravity.CENTER);

            textView.setMinHeight(dp(54));

            textView.setPadding(
                    dp(6),
                    dp(10),
                    dp(6),
                    dp(10)
            );

            card.addView(textView);

            return new SlotViewHolder(
                    card,
                    textView
            );
        }

        @Override
        public void onBindViewHolder(
                @NonNull SlotViewHolder holder,
                int position
        ) {
            AvailabilitySlotResponse slot =
                    slots.get(position);

            holder.timeText.setText(
                    slot.getDisplayTimeRange()
            );

            holder.itemView.setContentDescription(
                    "Khung giờ "
                            + slot.getStartTime()
                            + " đến "
                            + slot.getEndTime()
            );
        }

        @Override
        public int getItemCount() {
            return slots.size();
        }
    }

    private static class SlotViewHolder extends
            RecyclerView.ViewHolder {

        private final TextView timeText;

        public SlotViewHolder(
                @NonNull View itemView,
                @NonNull TextView timeText
        ) {
            super(itemView);

            this.timeText = timeText;
        }
    }
}