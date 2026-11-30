
package com.example.barber_shop.ui.customer.booking;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.client.RetrofitClient;
import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.BarberResponse;
import com.example.barber_shop.data.remote.dto.response.BranchResponse;
import com.example.barber_shop.data.remote.dto.response.ServiceResponse;
import com.example.barber_shop.data.repository.BarberRepository;
import com.example.barber_shop.data.repository.BranchRepository;
import com.example.barber_shop.data.repository.ServiceRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.gson.annotations.SerializedName;

import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TimeZone;
import java.util.regex.Pattern;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import retrofit2.http.GET;
import retrofit2.http.Query;

public class CustomerSelectDateTimeActivity extends AppCompatActivity {

    public static final String EXTRA_BRANCH_ID = "extra_branch_id";
    public static final String EXTRA_SERVICE_ID = "extra_service_id";
    public static final String EXTRA_BARBER_ID = "extra_barber_id";
    public static final String EXTRA_BOOKING_DATE = "extra_booking_date";
    public static final String EXTRA_BOOKING_TIME = "extra_booking_time";

    private static final String STATE_HAS_DATE = "state_has_date";
    private static final String STATE_SELECTED_DATE = "state_selected_date";
    private static final String STATE_SELECTED_TIME = "state_selected_time";

    private static final TimeZone VIETNAM_TIMEZONE =
            TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    private static final Locale VIETNAMESE = new Locale("vi", "VN");

    private static final Pattern UUID_PATTERN = Pattern.compile(
            "^[0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}$"
    );

    private static final Pattern TIME_PATTERN = Pattern.compile(
            "^([01]\\d|2[0-3]):[0-5]\\d$"
    );

    private MaterialToolbar toolbarCustomerSelectDateTime;
    private TextView txtBookingBranchName;
    private TextView txtBookingServiceName;
    private TextView txtBookingBarberName;
    private TextView txtBookingServiceDuration;
    private TextView txtBookingTotalPrice;
    private MaterialCardView cardBookingDatePicker;
    private TextView txtBookingSelectedDate;
    private ChipGroup chipGroupBookingTimeSlots;
    private TextView txtBookingTimeStatus;
    private TextView txtBookingSelectedTime;
    private TextView txtBookingContinueHint;
    private TextView txtBookingTimeDisclaimer;
    private MaterialButton btnBookingContinue;

    private SessionManager sessionManager;

    private BranchResponse currentBranch;
    private ServiceResponse currentService;
    private BarberResponse currentBarber;

    private String currentBranchId;
    private String currentServiceId;
    private String currentBarberId;

    private Calendar selectedDate;
    private String selectedTime;
    private String pendingRestoreTime;

    private final List<AvailableSlot> availableSlots = new ArrayList<>();

    private Call<ApiResponse<AvailabilityResponse>> availabilityCall;
    private Call<ApiResponse<AvailabilityResponse>> verificationCall;

    private boolean isDataReady;
    private boolean isLoadingData;
    private boolean isLoadingSlots;
    private boolean isSlotsReady;
    private boolean isVerifying;
    private boolean isUpdatingTimeSlots;
    private boolean isRedirectingToLogin;
    private boolean hasLoadError;

    private int detailRequestVersion;
    private int slotRequestVersion;
    private int verificationRequestVersion;

    private interface ScheduleAvailabilityApi {

        @GET("schedules/availability")
        Call<ApiResponse<AvailabilityResponse>> getAvailability(
                @Query("barberId") String barberId,
                @Query("serviceId") String serviceId,
                @Query("date") String date
        );
    }

    private static final class AvailabilityResponse {

        @SerializedName("barberId")
        private String barberId;

        @SerializedName("serviceId")
        private String serviceId;

        @SerializedName("date")
        private String date;

        @SerializedName("timezone")
        private String timezone;

        @SerializedName("durationMinutes")
        private int durationMinutes;

        @SerializedName("slotIntervalMinutes")
        private int slotIntervalMinutes;

        @SerializedName("slots")
        private List<AvailableSlot> slots;
    }

    private static final class AvailableSlot {

        @SerializedName("startTime")
        private String startTime;

        @SerializedName("endTime")
        private String endTime;

        @SerializedName("startAt")
        private String startAt;

        @SerializedName("endAt")
        private String endAt;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);

        if (!ensureCustomerSession()) {
            return;
        }

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_customer_select_date_time);

        setupWindowInsets();
        initViews();
        setupListeners();

        if (!readIntentData()) {
            return;
        }

        restoreSelection(savedInstanceState);
        updateSelectionState();
        loadBookingData();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (isFinishing() || isRedirectingToLogin) {
            return;
        }

        if (!ensureCustomerSession()) {
            return;
        }

        if (isDataReady && !isLoadingData && !isVerifying) {
            if (selectedDate != null) {
                if (isDateInPast(selectedDate)) {
                    clearDateSelection();
                } else {
                    requestAvailableSlots(selectedTime);
                }
            }
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);

        outState.putBoolean(
                STATE_HAS_DATE,
                selectedDate != null
        );

        if (selectedDate != null) {
            outState.putLong(
                    STATE_SELECTED_DATE,
                    selectedDate.getTimeInMillis()
            );
        }

        outState.putString(
                STATE_SELECTED_TIME,
                selectedTime != null
                        ? selectedTime
                        : pendingRestoreTime
        );
    }

    @Override
    protected void onDestroy() {
        detailRequestVersion++;
        slotRequestVersion++;
        verificationRequestVersion++;

        if (availabilityCall != null) {
            availabilityCall.cancel();
        }

        if (verificationCall != null) {
            verificationCall.cancel();
        }

        super.onDestroy();
    }

    private void setupWindowInsets() {
        View root = findViewById(
                R.id.customerSelectDateTimeRoot
        );

        int left = root.getPaddingLeft();
        int top = root.getPaddingTop();
        int right = root.getPaddingRight();
        int bottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (view, insets) -> {
                    Insets bars = insets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
                    );

                    view.setPadding(
                            left + bars.left,
                            top + bars.top,
                            right + bars.right,
                            bottom + bars.bottom
                    );

                    return insets;
                }
        );

        ViewCompat.requestApplyInsets(root);
    }

    private void initViews() {
        toolbarCustomerSelectDateTime = findViewById(
                R.id.toolbarCustomerSelectDateTime
        );

        txtBookingBranchName = findViewById(
                R.id.txtBookingBranchName
        );

        txtBookingServiceName = findViewById(
                R.id.txtBookingServiceName
        );

        txtBookingBarberName = findViewById(
                R.id.txtBookingBarberName
        );

        txtBookingServiceDuration = findViewById(
                R.id.txtBookingServiceDuration
        );

        txtBookingTotalPrice = findViewById(
                R.id.txtBookingTotalPrice
        );

        cardBookingDatePicker = findViewById(
                R.id.cardBookingDatePicker
        );

        txtBookingSelectedDate = findViewById(
                R.id.txtBookingSelectedDate
        );

        chipGroupBookingTimeSlots = findViewById(
                R.id.chipGroupBookingTimeSlots
        );

        txtBookingTimeStatus = findViewById(
                R.id.txtBookingTimeStatus
        );

        txtBookingSelectedTime = findViewById(
                R.id.txtBookingSelectedTime
        );

        txtBookingContinueHint = findViewById(
                R.id.txtBookingContinueHint
        );

        txtBookingTimeDisclaimer = findViewById(
                R.id.txtBookingTimeDisclaimer
        );

        btnBookingContinue = findViewById(
                R.id.btnBookingContinue
        );

        txtBookingTimeDisclaimer.setText(
                "Khung giờ được lấy từ lịch làm việc và lịch hẹn thực tế của Barber. Thời gian có thể thay đổi trước khi xác nhận đặt lịch."
        );

        txtBookingTimeStatus.setText(
                "Vui lòng chọn ngày để xem khung giờ."
        );

        txtBookingSelectedDate.setText(
                "Chưa chọn ngày"
        );

        clearTimeChips();
    }

    private void setupListeners() {
        toolbarCustomerSelectDateTime.setNavigationOnClickListener(
                v -> finish()
        );

        cardBookingDatePicker.setOnClickListener(
                v -> showDatePicker()
        );

        chipGroupBookingTimeSlots.setOnCheckedStateChangeListener(
                (group, checkedIds) -> {
                    if (isUpdatingTimeSlots || !isSlotsReady) {
                        return;
                    }

                    selectedTime = null;

                    if (!checkedIds.isEmpty()) {
                        View child = group.findViewById(
                                checkedIds.get(0)
                        );

                        if (child instanceof Chip) {
                            Object tag = child.getTag();

                            if (tag instanceof String) {
                                String time = (String) tag;

                                if (containsAvailableTime(time)) {
                                    selectedTime = time;
                                }
                            }
                        }
                    }

                    updateSelectionState();
                }
        );

        txtBookingTimeStatus.setOnClickListener(
                v -> {
                    if (isDataReady
                            && selectedDate != null
                            && !isLoadingSlots
                            && !isVerifying) {
                        requestAvailableSlots(selectedTime);
                    }
                }
        );

        btnBookingContinue.setOnClickListener(
                v -> {
                    if (hasLoadError && !isLoadingData) {
                        loadBookingData();
                    } else {
                        continueBooking();
                    }
                }
        );
    }

    private boolean readIntentData() {
        currentBranchId = normalizeId(
                getIntent().getStringExtra(EXTRA_BRANCH_ID)
        );

        currentServiceId = normalizeId(
                getIntent().getStringExtra(EXTRA_SERVICE_ID)
        );

        currentBarberId = normalizeId(
                getIntent().getStringExtra(EXTRA_BARBER_ID)
        );

        if (!isValidUuid(currentBranchId)
                || !isValidUuid(currentServiceId)
                || !isValidUuid(currentBarberId)) {
            showErrorAndFinish(
                    "Vui lòng chọn đầy đủ chi nhánh, dịch vụ và Barber hợp lệ."
            );
            return false;
        }

        return true;
    }

    private void loadBookingData() {
        if (!ensureCustomerSession()) {
            return;
        }

        final int version = ++detailRequestVersion;
        final String userId = sessionManager.getUserId();

        cancelAvailabilityRequests();

        currentBranch = null;
        currentService = null;
        currentBarber = null;

        isDataReady = false;
        isLoadingData = true;
        hasLoadError = false;

        txtBookingBranchName.setText("Đang tải chi nhánh...");
        txtBookingServiceName.setText("Đang tải dịch vụ...");
        txtBookingBarberName.setText("Đang tải Barber...");
        txtBookingServiceDuration.setText("--");
        txtBookingTotalPrice.setText("--");

        cardBookingDatePicker.setEnabled(false);
        btnBookingContinue.setEnabled(false);
        btnBookingContinue.setText("Đang tải thông tin...");

        showTimeStatus(
                "Đang kiểm tra thông tin đặt lịch...",
                false
        );

        BranchRepository.getPublicBranchById(
                currentBranchId,
                new BranchRepository.PublicBranchCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull BranchResponse branch
                    ) {
                        if (!isCurrentDetailRequest(version, userId)) {
                            return;
                        }

                        if (!branch.isActive()
                                || !currentBranchId.equalsIgnoreCase(
                                branch.getId()
                        )) {
                            showDataError(
                                    "Chi nhánh đã chọn không còn khả dụng."
                            );
                            return;
                        }

                        currentBranch = branch;
                        loadServiceInfo(version, userId);
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (isCurrentDetailRequest(version, userId)) {
                            showDataError(message);
                        }
                    }
                }
        );
    }

    private void loadServiceInfo(
            int version,
            @NonNull String userId
    ) {
        ServiceRepository.getPublicServiceById(
                currentServiceId,
                new ServiceRepository.PublicServiceCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull ServiceResponse service
                    ) {
                        if (!isCurrentDetailRequest(version, userId)) {
                            return;
                        }

                        if (!service.isActive()
                                || service.getDurationMinutes() <= 0
                                || !currentServiceId.equalsIgnoreCase(
                                service.getId()
                        )) {
                            showDataError(
                                    "Dịch vụ đã chọn không còn khả dụng."
                            );
                            return;
                        }

                        currentService = service;
                        loadBarberInfo(version, userId);
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (isCurrentDetailRequest(version, userId)) {
                            showDataError(message);
                        }
                    }
                }
        );
    }

    private void loadBarberInfo(
            int version,
            @NonNull String userId
    ) {
        BarberRepository.getPublicBarberById(
                currentBarberId,
                new BarberRepository.PublicBarberCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull BarberResponse barber
                    ) {
                        if (!isCurrentDetailRequest(version, userId)) {
                            return;
                        }

                        if (!barber.isActive()
                                || !currentBarberId.equalsIgnoreCase(
                                barber.getId()
                        )
                                || !currentBranchId.equalsIgnoreCase(
                                barber.getBranchId()
                        )
                                || !barberProvidesService(barber)) {
                            showDataError(
                                    "Barber không khả dụng với chi nhánh hoặc dịch vụ đã chọn."
                            );
                            return;
                        }

                        currentBarber = barber;
                        completeBookingDataLoad();
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (isCurrentDetailRequest(version, userId)) {
                            showDataError(message);
                        }
                    }
                }
        );
    }

    private boolean barberProvidesService(
            @NonNull BarberResponse barber
    ) {
        for (String serviceId : barber.getServiceIds()) {
            if (currentServiceId.equalsIgnoreCase(serviceId)) {
                return true;
            }
        }

        return false;
    }

    private void completeBookingDataLoad() {
        isLoadingData = false;
        isDataReady = true;
        hasLoadError = false;

        txtBookingBranchName.setText(
                isBlank(currentBranch.getName())
                        ? "Chi nhánh"
                        : currentBranch.getName()
        );

        txtBookingServiceName.setText(
                isBlank(currentService.getName())
                        ? "Dịch vụ"
                        : currentService.getName()
        );

        txtBookingBarberName.setText(
                isBlank(currentBarber.getName())
                        ? "Barber"
                        : currentBarber.getName()
        );

        txtBookingServiceDuration.setText(
                String.format(
                        VIETNAMESE,
                        "%d phút",
                        currentService.getDurationMinutes()
                )
        );

        txtBookingTotalPrice.setText(
                NumberFormat.getNumberInstance(VIETNAMESE)
                        .format(currentService.getPrice()) + " đ"
        );

        cardBookingDatePicker.setEnabled(true);

        if (selectedDate != null) {
            if (isDateInPast(selectedDate)) {
                clearDateSelection();
            } else {
                String timeToRestore = pendingRestoreTime;
                pendingRestoreTime = null;
                requestAvailableSlots(timeToRestore);
            }
        } else {
            showTimeStatus(
                    "Vui lòng chọn ngày để xem khung giờ.",
                    false
            );
            updateSelectionState();
        }
    }

    private void showDataError(@Nullable String message) {
        isLoadingData = false;
        isDataReady = false;
        hasLoadError = true;

        String error = isBlank(message)
                ? "Không thể tải thông tin đặt lịch."
                : message.trim();

        cardBookingDatePicker.setEnabled(false);

        showTimeStatus(error, false);

        btnBookingContinue.setEnabled(true);
        btnBookingContinue.setText("Thử tải lại");

        txtBookingContinueHint.setText(error);

        Toast.makeText(this, error, Toast.LENGTH_LONG).show();
    }

    private void restoreSelection(@Nullable Bundle savedState) {
        if (savedState == null
                || !savedState.getBoolean(STATE_HAS_DATE, false)) {
            return;
        }

        Calendar date = Calendar.getInstance(VIETNAM_TIMEZONE);

        date.setTimeInMillis(
                savedState.getLong(STATE_SELECTED_DATE)
        );

        setStartOfDay(date);

        if (isDateInPast(date)) {
            return;
        }

        selectedDate = date;
        selectedTime = null;

        pendingRestoreTime = savedState.getString(
                STATE_SELECTED_TIME
        );

        txtBookingSelectedDate.setText(
                formatDisplayDate(date)
        );
    }

    private void showDatePicker() {
        if (!isDataReady || isLoadingData || isVerifying) {
            return;
        }

        Calendar initialDate = selectedDate != null
                ? (Calendar) selectedDate.clone()
                : Calendar.getInstance(VIETNAM_TIMEZONE);

        DatePickerDialog picker = new DatePickerDialog(
                this,
                (view, year, month, day) -> {
                    Calendar date = Calendar.getInstance(
                            VIETNAM_TIMEZONE
                    );

                    date.set(year, month, day);
                    setStartOfDay(date);

                    if (isDateInPast(date)) {
                        showToast(
                                "Không thể chọn ngày trong quá khứ."
                        );
                        return;
                    }

                    selectedDate = date;
                    selectedTime = null;
                    pendingRestoreTime = null;

                    txtBookingSelectedDate.setText(
                            formatDisplayDate(date)
                    );

                    requestAvailableSlots(null);
                },
                initialDate.get(Calendar.YEAR),
                initialDate.get(Calendar.MONTH),
                initialDate.get(Calendar.DAY_OF_MONTH)
        );

        picker.getDatePicker().setMinDate(
                getTodayStart().getTimeInMillis()
        );

        picker.show();
    }

    private void requestAvailableSlots(
            @Nullable String timeToRestore
    ) {
        if (!isDataReady
                || selectedDate == null
                || !ensureCustomerSession()) {
            return;
        }

        if (isDateInPast(selectedDate)) {
            clearDateSelection();
            return;
        }

        if (availabilityCall != null) {
            availabilityCall.cancel();
        }

        final int version = ++slotRequestVersion;
        final String userId = sessionManager.getUserId();
        final String date = formatApiDate(selectedDate);

        isLoadingSlots = true;
        isSlotsReady = false;
        selectedTime = null;

        availableSlots.clear();
        clearTimeChips();

        showTimeStatus(
                "Đang tải khung giờ khả dụng từ Backend...",
                false
        );

        updateSelectionState();

        try {
            ScheduleAvailabilityApi api = RetrofitClient
                    .getInstance()
                    .create(ScheduleAvailabilityApi.class);

            availabilityCall = api.getAvailability(
                    currentBarberId,
                    currentServiceId,
                    date
            );

            availabilityCall.enqueue(
                    new Callback<ApiResponse<AvailabilityResponse>>() {

                        @Override
                        public void onResponse(
                                @NonNull Call<ApiResponse<AvailabilityResponse>> call,
                                @NonNull Response<ApiResponse<AvailabilityResponse>> response
                        ) {
                            if (!isCurrentSlotRequest(
                                    version,
                                    userId,
                                    date
                            )) {
                                return;
                            }

                            ApiResponse<AvailabilityResponse> body =
                                    response.body();

                            if (!response.isSuccessful()) {
                                showSlotError(
                                        getAvailabilityError(response.code())
                                );
                                return;
                            }

                            if (body == null
                                    || !body.isSuccess()
                                    || !isValidAvailability(
                                    body.getData(),
                                    date
                            )) {
                                showSlotError(
                                        "Dữ liệu khung giờ từ Backend không hợp lệ."
                                );
                                return;
                            }

                            isLoadingSlots = false;
                            isSlotsReady = true;

                            availableSlots.clear();

                            Set<String> seenTimes = new HashSet<>();

                            for (AvailableSlot slot :
                                    body.getData().slots) {

                                if (isUsableSlot(slot, date)
                                        && seenTimes.add(slot.startTime)) {
                                    availableSlots.add(slot);
                                }
                            }

                            displayAvailableSlots(timeToRestore);
                        }

                        @Override
                        public void onFailure(
                                @NonNull Call<ApiResponse<AvailabilityResponse>> call,
                                @NonNull Throwable throwable
                        ) {
                            if (isCurrentSlotRequest(
                                    version,
                                    userId,
                                    date
                            )) {
                                showSlotError(
                                        "Không thể tải khung giờ. Chạm vào thông báo để thử lại."
                                );
                            }
                        }
                    }
            );

        } catch (RuntimeException exception) {
            if (isCurrentSlotRequest(version, userId, date)) {
                showSlotError(
                        "Không thể khởi tạo yêu cầu tải khung giờ."
                );
            }
        }
    }

    private boolean isValidAvailability(
            @Nullable AvailabilityResponse data,
            @NonNull String date
    ) {
        return data != null
                && currentBarberId.equalsIgnoreCase(data.barberId)
                && currentServiceId.equalsIgnoreCase(data.serviceId)
                && date.equals(data.date)
                && "Asia/Ho_Chi_Minh".equals(data.timezone)
                && currentService != null
                && currentService.getDurationMinutes()
                == data.durationMinutes
                && data.slotIntervalMinutes > 0
                && data.slots != null;
    }

    private boolean isUsableSlot(
            @Nullable AvailableSlot slot,
            @NonNull String date
    ) {
        if (slot == null
                || !isValidTime(slot.startTime)
                || !isValidTime(slot.endTime)
                || isBlank(slot.startAt)
                || isBlank(slot.endAt)) {
            return false;
        }

        String expectedStart =
                date + "T" + slot.startTime + ":00+07:00";

        String expectedEndPrefix =
                date + "T";

        return expectedStart.equals(slot.startAt)
                && slot.endAt.startsWith(expectedEndPrefix)
                && isSlotInFuture(date, slot.startTime);
    }

    private boolean isSlotInFuture(
            @NonNull String date,
            @NonNull String time
    ) {
        if (!isValidTime(time)) {
            return false;
        }

        Calendar slotDate = parseApiDate(date);

        if (slotDate == null) {
            return false;
        }

        String[] parts = time.split(":");

        slotDate.set(
                Calendar.HOUR_OF_DAY,
                Integer.parseInt(parts[0])
        );

        slotDate.set(
                Calendar.MINUTE,
                Integer.parseInt(parts[1])
        );

        slotDate.set(Calendar.SECOND, 0);
        slotDate.set(Calendar.MILLISECOND, 0);

        return slotDate.getTimeInMillis()
                > System.currentTimeMillis();
    }

    private void displayAvailableSlots(
            @Nullable String timeToRestore
    ) {
        clearTimeChips();

        isUpdatingTimeSlots = true;

        for (AvailableSlot slot : availableSlots) {
            addTimeChip(slot.startTime);
        }

        isUpdatingTimeSlots = false;

        selectedTime = null;

        if (timeToRestore != null
                && containsAvailableTime(timeToRestore)) {
            restoreTimeSelection(timeToRestore);
        }

        if (availableSlots.isEmpty()) {
            showTimeStatus(
                    "Barber không có khung giờ trống phù hợp trong ngày này.",
                    false
            );
        } else {
            txtBookingTimeStatus.setVisibility(View.GONE);
            txtBookingTimeStatus.setClickable(false);
        }

        updateSelectionState();
    }

    private void addTimeChip(@NonNull String timeText) {
        Chip chip = new Chip(this);

        chip.setId(View.generateViewId());
        chip.setText(timeText);
        chip.setTag(timeText);
        chip.setCheckable(true);
        chip.setClickable(true);
        chip.setCheckedIconVisible(true);
        chip.setTextSize(14f);

        int checkedBackground = ContextCompat.getColor(
                this,
                R.color.primary_light
        );

        int normalBackground = ContextCompat.getColor(
                this,
                R.color.surface
        );

        int checkedText = ContextCompat.getColor(
                this,
                R.color.primary_dark
        );

        int normalText = ContextCompat.getColor(
                this,
                R.color.text_primary
        );

        int checkedBorder = ContextCompat.getColor(
                this,
                R.color.primary
        );

        int normalBorder = ContextCompat.getColor(
                this,
                R.color.border_default
        );

        int[][] states = {
                new int[]{android.R.attr.state_checked},
                new int[]{}
        };

        chip.setChipBackgroundColor(
                new ColorStateList(
                        states,
                        new int[]{
                                checkedBackground,
                                normalBackground
                        }
                )
        );

        chip.setTextColor(
                new ColorStateList(
                        states,
                        new int[]{
                                checkedText,
                                normalText
                        }
                )
        );

        chip.setChipStrokeColor(
                new ColorStateList(
                        states,
                        new int[]{
                                checkedBorder,
                                normalBorder
                        }
                )
        );

        chip.setChipStrokeWidth(
                getResources().getDisplayMetrics().density
        );

        chipGroupBookingTimeSlots.addView(chip);
    }

    private void restoreTimeSelection(
            @NonNull String timeToRestore
    ) {
        if (!containsAvailableTime(timeToRestore)) {
            return;
        }

        for (int i = 0;
             i < chipGroupBookingTimeSlots.getChildCount();
             i++) {

            View child = chipGroupBookingTimeSlots.getChildAt(i);

            if (!(child instanceof Chip)) {
                continue;
            }

            Chip chip = (Chip) child;

            if (timeToRestore.equals(chip.getTag())) {
                isUpdatingTimeSlots = true;
                chip.setChecked(true);
                isUpdatingTimeSlots = false;

                selectedTime = timeToRestore;
                return;
            }
        }
    }

    private boolean containsAvailableTime(
            @Nullable String time
    ) {
        if (!isSlotsReady
                || selectedDate == null
                || !isValidTime(time)) {
            return false;
        }

        String date = formatApiDate(selectedDate);

        for (AvailableSlot slot : availableSlots) {
            if (time.equals(slot.startTime)
                    && isUsableSlot(slot, date)) {
                return true;
            }
        }

        return false;
    }

    private void clearTimeChips() {
        isUpdatingTimeSlots = true;
        chipGroupBookingTimeSlots.removeAllViews();
        isUpdatingTimeSlots = false;
    }

    private void clearDateSelection() {
        cancelAvailabilityRequests();

        selectedDate = null;
        selectedTime = null;
        pendingRestoreTime = null;

        txtBookingSelectedDate.setText("Chưa chọn ngày");

        clearTimeChips();
        availableSlots.clear();

        showTimeStatus(
                "Vui lòng chọn ngày để xem khung giờ.",
                false
        );

        updateSelectionState();
    }

    private void showSlotError(
            @NonNull String message
    ) {
        isLoadingSlots = false;
        isSlotsReady = false;
        selectedTime = null;

        availableSlots.clear();
        clearTimeChips();

        showTimeStatus(
                message + "\nChạm để thử tải lại.",
                true
        );

        updateSelectionState();
    }

    private void showTimeStatus(
            @NonNull String message,
            boolean canRetry
    ) {
        txtBookingTimeStatus.setText(message);
        txtBookingTimeStatus.setVisibility(View.VISIBLE);
        txtBookingTimeStatus.setClickable(canRetry);
    }

    private void updateSelectionState() {
        if (btnBookingContinue == null) {
            return;
        }

        if (hasLoadError) {
            btnBookingContinue.setEnabled(true);
            btnBookingContinue.setText("Thử tải lại");
            return;
        }

        boolean hasDate = selectedDate != null;
        boolean hasTime = selectedTime != null;

        boolean canContinue = isDataReady
                && isSlotsReady
                && !isLoadingData
                && !isLoadingSlots
                && !isVerifying
                && hasDate
                && hasTime
                && !isDateInPast(selectedDate)
                && containsAvailableTime(selectedTime);

        btnBookingContinue.setEnabled(canContinue);

        btnBookingContinue.setText(
                isVerifying
                        ? "Đang kiểm tra khung giờ..."
                        : "Tiếp tục"
        );

        if (hasDate && hasTime) {
            txtBookingSelectedTime.setText(
                    formatDisplayDate(selectedDate)
                            + " - "
                            + selectedTime
            );

            txtBookingContinueHint.setText(
                    isVerifying
                            ? "Đang xác minh khung giờ với Backend."
                            : "Đã chọn đầy đủ ngày và giờ."
            );
        } else if (hasDate) {
            txtBookingSelectedTime.setText(
                    formatDisplayDate(selectedDate)
                            + " - Chưa chọn giờ"
            );

            txtBookingContinueHint.setText(
                    isLoadingSlots
                            ? "Đang tải giờ trống thực tế của Barber."
                            : "Vui lòng chọn khung giờ để tiếp tục."
            );
        } else {
            txtBookingSelectedTime.setText(
                    "Chưa chọn ngày và giờ"
            );

            txtBookingContinueHint.setText(
                    "Vui lòng chọn ngày và giờ để tiếp tục."
            );
        }
    }

    private void continueBooking() {
        if (!ensureCustomerSession()) {
            return;
        }

        if (!isDataReady
                || isLoadingSlots
                || isVerifying
                || selectedDate == null
                || selectedTime == null) {
            return;
        }

        if (isDateInPast(selectedDate)) {
            showToast("Ngày đã chọn không còn hợp lệ.");
            clearDateSelection();
            return;
        }

        if (!containsAvailableTime(selectedTime)) {
            showToast(
                    "Khung giờ đã chọn không còn hợp lệ. Vui lòng chọn lại."
            );

            requestAvailableSlots(null);
            return;
        }

        verifySelectedSlot();
    }

    private void verifySelectedSlot() {
        if (verificationCall != null) {
            verificationCall.cancel();
        }

        final int version = ++verificationRequestVersion;
        final String userId = sessionManager.getUserId();
        final String date = formatApiDate(selectedDate);
        final String time = selectedTime;

        isVerifying = true;
        updateSelectionState();

        try {
            ScheduleAvailabilityApi api = RetrofitClient
                    .getInstance()
                    .create(ScheduleAvailabilityApi.class);

            verificationCall = api.getAvailability(
                    currentBarberId,
                    currentServiceId,
                    date
            );

            verificationCall.enqueue(
                    new Callback<ApiResponse<AvailabilityResponse>>() {

                        @Override
                        public void onResponse(
                                @NonNull Call<ApiResponse<AvailabilityResponse>> call,
                                @NonNull Response<ApiResponse<AvailabilityResponse>> response
                        ) {
                            if (!isCurrentVerification(
                                    version,
                                    userId,
                                    date,
                                    time
                            )) {
                                return;
                            }

                            isVerifying = false;

                            ApiResponse<AvailabilityResponse> body =
                                    response.body();

                            if (!response.isSuccessful()
                                    || body == null
                                    || !body.isSuccess()
                                    || !isValidAvailability(
                                    body.getData(),
                                    date
                            )) {
                                updateSelectionState();
                                showToast(
                                        "Không thể xác minh khung giờ. Vui lòng thử lại."
                                );
                                return;
                            }

                            boolean stillAvailable = false;

                            for (AvailableSlot slot :
                                    body.getData().slots) {
                                if (isUsableSlot(slot, date)
                                        && time.equals(slot.startTime)) {
                                    stillAvailable = true;
                                    break;
                                }
                            }

                            if (!stillAvailable) {
                                showToast(
                                        "Khung giờ vừa được đặt hoặc không còn khả dụng."
                                );

                                requestAvailableSlots(null);
                                return;
                            }

                            updateSelectionState();
                            openBookingConfirmation(date, time);
                        }

                        @Override
                        public void onFailure(
                                @NonNull Call<ApiResponse<AvailabilityResponse>> call,
                                @NonNull Throwable throwable
                        ) {
                            if (isCurrentVerification(
                                    version,
                                    userId,
                                    date,
                                    time
                            )) {
                                isVerifying = false;
                                updateSelectionState();

                                showToast(
                                        "Không thể kết nối để xác minh khung giờ."
                                );
                            }
                        }
                    }
            );

        } catch (RuntimeException exception) {
            isVerifying = false;
            updateSelectionState();

            showToast(
                    "Không thể khởi tạo yêu cầu kiểm tra khung giờ."
            );
        }
    }

    private void openBookingConfirmation(
            @NonNull String date,
            @NonNull String time
    ) {
        if (!ensureCustomerSession()) {
            return;
        }

        Intent intent = new Intent(
                this,
                CustomerBookingConfirmationActivity.class
        );

        intent.putExtra(
                CustomerBookingConfirmationActivity.EXTRA_BRANCH_ID,
                currentBranchId
        );

        intent.putExtra(
                CustomerBookingConfirmationActivity.EXTRA_SERVICE_ID,
                currentServiceId
        );

        intent.putExtra(
                CustomerBookingConfirmationActivity.EXTRA_BARBER_ID,
                currentBarberId
        );

        intent.putExtra(
                CustomerBookingConfirmationActivity.EXTRA_BOOKING_DATE,
                date
        );

        intent.putExtra(
                CustomerBookingConfirmationActivity.EXTRA_BOOKING_TIME,
                time
        );

        startActivity(intent);
    }

    private boolean isCurrentDetailRequest(
            int version,
            @NonNull String userId
    ) {
        return !isFinishing()
                && !isDestroyed()
                && !isRedirectingToLogin
                && version == detailRequestVersion
                && sessionManager.isCustomer()
                && sessionManager.hasAuthenticatedSession()
                && userId.equals(sessionManager.getUserId());
    }

    private boolean isCurrentSlotRequest(
            int version,
            @NonNull String userId,
            @NonNull String date
    ) {
        return isCurrentDetailRequest(
                detailRequestVersion,
                userId
        )
                && version == slotRequestVersion
                && selectedDate != null
                && date.equals(formatApiDate(selectedDate))
                && !isVerifying;
    }

    private boolean isCurrentVerification(
            int version,
            @NonNull String userId,
            @NonNull String date,
            @NonNull String time
    ) {
        return isCurrentDetailRequest(
                detailRequestVersion,
                userId
        )
                && version == verificationRequestVersion
                && isVerifying
                && selectedDate != null
                && date.equals(formatApiDate(selectedDate))
                && time.equals(selectedTime);
    }

    private void cancelAvailabilityRequests() {
        slotRequestVersion++;
        verificationRequestVersion++;

        if (availabilityCall != null) {
            availabilityCall.cancel();
        }

        if (verificationCall != null) {
            verificationCall.cancel();
        }

        isLoadingSlots = false;
        isSlotsReady = false;
        isVerifying = false;

        selectedTime = null;
        availableSlots.clear();
        clearTimeChips();
    }

    @NonNull
    private String getAvailabilityError(int code) {
        if (code == 400) {
            return "Thông tin Barber, dịch vụ hoặc ngày đặt lịch không hợp lệ.";
        }

        if (code == 404) {
            return "Barber hoặc dịch vụ không còn khả dụng.";
        }

        if (code == 409) {
            return "Lịch làm việc chưa được cấu hình hợp lệ.";
        }

        if (code >= 500) {
            return "Máy chủ gặp sự cố khi tải khung giờ.";
        }

        return "Không thể tải khung giờ (HTTP " + code + ").";
    }

    @NonNull
    private String formatApiDate(@NonNull Calendar date) {
        SimpleDateFormat format = new SimpleDateFormat(
                "yyyy-MM-dd",
                Locale.US
        );

        format.setTimeZone(VIETNAM_TIMEZONE);

        return format.format(date.getTime());
    }

    @NonNull
    private String formatDisplayDate(@NonNull Calendar date) {
        SimpleDateFormat format = new SimpleDateFormat(
                "EEEE, dd/MM/yyyy",
                VIETNAMESE
        );

        format.setTimeZone(VIETNAM_TIMEZONE);

        return format.format(date.getTime());
    }

    @Nullable
    private Calendar parseApiDate(@NonNull String value) {
        try {
            SimpleDateFormat format = new SimpleDateFormat(
                    "yyyy-MM-dd",
                    Locale.US
            );

            format.setTimeZone(VIETNAM_TIMEZONE);
            format.setLenient(false);

            Calendar date = Calendar.getInstance(
                    VIETNAM_TIMEZONE
            );

            date.setTime(format.parse(value));
            setStartOfDay(date);

            return date;
        } catch (Exception exception) {
            return null;
        }
    }

    @NonNull
    private Calendar getTodayStart() {
        Calendar today = Calendar.getInstance(
                VIETNAM_TIMEZONE
        );

        setStartOfDay(today);

        return today;
    }

    private void setStartOfDay(
            @NonNull Calendar date
    ) {
        date.set(Calendar.HOUR_OF_DAY, 0);
        date.set(Calendar.MINUTE, 0);
        date.set(Calendar.SECOND, 0);
        date.set(Calendar.MILLISECOND, 0);
    }

    private boolean isDateInPast(
            @NonNull Calendar date
    ) {
        return date.getTimeInMillis()
                < getTodayStart().getTimeInMillis();
    }

    private boolean isValidTime(
            @Nullable String time
    ) {
        return time != null
                && TIME_PATTERN.matcher(time).matches();
    }

    @Nullable
    private String normalizeId(
            @Nullable String value
    ) {
        return isBlank(value) ? null : value.trim();
    }

    private boolean isValidUuid(
            @Nullable String value
    ) {
        return value != null
                && UUID_PATTERN.matcher(value.trim()).matches();
    }

    private boolean isBlank(
            @Nullable String value
    ) {
        return value == null || value.trim().isEmpty();
    }

    private boolean ensureCustomerSession() {
        if (sessionManager.isCustomer()
                && sessionManager.hasAuthenticatedSession()) {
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

    private void showToast(@NonNull String message) {
        Toast.makeText(
                this,
                message,
                Toast.LENGTH_SHORT
        ).show();
    }

    private void showErrorAndFinish(
            @NonNull String message
    ) {
        showToast(message);
        finish();
    }
}
