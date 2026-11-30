package com.example.barber_shop.ui.barber.schedule;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.util.TypedValue;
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
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.dto.response.BookingResponse;
import com.example.barber_shop.data.remote.dto.response.BranchResponse;
import com.example.barber_shop.data.remote.dto.response.ServiceResponse;
import com.example.barber_shop.data.remote.dto.response.TimeOffResponse;
import com.example.barber_shop.data.remote.dto.response.WeeklyScheduleResponse;
import com.example.barber_shop.data.remote.dto.response.WorkingDayResponse;
import com.example.barber_shop.data.remote.dto.response.WorkingShiftResponse;
import com.example.barber_shop.data.repository.BarberBookingRemoteRepository;
import com.example.barber_shop.data.repository.BarberScheduleRemoteRepository;
import com.example.barber_shop.data.repository.BranchRepository;
import com.example.barber_shop.data.repository.ServiceRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.example.barber_shop.ui.barber.availability.BarberAvailabilityActivity;
import com.example.barber_shop.ui.barber.booking.BarberBookingDetailActivity;
import com.example.barber_shop.ui.barber.booking.BarberTodayBookingAdapter;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;
import java.util.regex.Pattern;

public class BarberScheduleActivity extends AppCompatActivity {

    private static final String STATE_SELECTED_DATE =
            "state_selected_date";

    private static final String TEXT_NOT_AVAILABLE = "—";

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private static final TimeZone VIETNAM_TIME_ZONE =
            TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    private static final TimeZone UTC_TIME_ZONE =
            TimeZone.getTimeZone("UTC");

    private static final Pattern UUID_PATTERN =
            Pattern.compile(
                    "^[0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}$"
            );

    private View btnBarberScheduleBack;
    private View btnBarberScheduleRefresh;

    private View btnBarberScheduleToday;
    private View btnBarberSchedulePrevWeek;
    private View btnBarberScheduleNextWeek;

    private TextView txtBarberScheduleWeekRange;
    private TextView txtBarberScheduleSelectedDate;

    private ChipGroup chipGroupBarberScheduleDays;

    private TextView txtBarberScheduleWeeklyWorkingDays;
    private TextView txtBarberScheduleWeeklyShiftCount;
    private TextView txtBarberScheduleWeeklyDuration;
    private TextView txtBarberScheduleWeeklyMessage;

    private TextView txtBarberScheduleWorkStatus;
    private TextView txtBarberScheduleShiftTime;
    private TextView txtBarberScheduleDailyDuration;

    private TextView txtBarberScheduleTimeOffStatus;
    private TextView txtBarberScheduleTimeOffDetails;

    private TextView txtBarberScheduleTotalBookings;
    private TextView txtBarberSchedulePendingBookings;
    private TextView txtBarberScheduleConfirmedBookings;
    private TextView txtBarberScheduleInProgressBookings;
    private TextView txtBarberScheduleCompletedBookings;
    private TextView txtBarberScheduleCancelledBookings;

    private View btnBarberScheduleAvailability;
    private View btnBarberScheduleTimeOff;

    private TextView txtBarberScheduleBookingResultCount;

    private RecyclerView recyclerBarberScheduleBookings;

    private View layoutBarberScheduleEmpty;
    private TextView txtBarberScheduleEmptyTitle;
    private TextView txtBarberScheduleEmptyMessage;

    private View layoutBarberScheduleLoading;

    private View layoutBarberScheduleError;
    private TextView txtBarberScheduleError;
    private View btnBarberScheduleRetry;

    private SessionManager sessionManager;

    private SessionManager.SessionSnapshot screenSession;

    private BarberTodayBookingAdapter bookingAdapter;

    private WeeklyScheduleResponse weeklySchedule;

    private List<TimeOffResponse> timeOffList;

    private List<BookingResponse> selectedDateBookings;

    private String weeklyScheduleError;
    private String timeOffError;
    private String bookingError;

    private boolean isWeeklyScheduleLoading = true;
    private boolean isTimeOffLoading = true;
    private boolean isBookingLoading = true;

    private boolean isScreenActive = false;
    private boolean isUpdatingWeekChips = false;
    private boolean isRedirectingToLogin = false;

    private long selectedDateMillis;

    private long globalRequestVersion = 0;
    private long bookingRequestVersion = 0;

    private final Map<Integer, Long> dayChipDates =
            new HashMap<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);

        screenSession =
                sessionManager.getSessionSnapshot();

        if (!isValidBarberSnapshot(screenSession)) {
            openLogin();
            return;
        }

        selectedDateMillis = normalizeDate(
                System.currentTimeMillis()
        );

        if (savedInstanceState != null) {

            selectedDateMillis = normalizeDate(
                    savedInstanceState.getLong(
                            STATE_SELECTED_DATE,
                            selectedDateMillis
                    )
            );
        }

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_barber_schedule
        );

        setupWindowInsets();
        initViews();
        setupRecyclerView();
        setupWeekDayListener();
        setupListeners();

        renderSelectedWeek();
        renderWeeklySchedule();
        renderDailySchedule();
        renderTimeOff();
        renderBookings();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (isFinishing()
                || isRedirectingToLogin
                || !ensureBarberSession()) {
            return;
        }

        isScreenActive = true;

        loadAllData();
    }

    @Override
    protected void onPause() {

        isScreenActive = false;

        globalRequestVersion++;
        bookingRequestVersion++;

        super.onPause();
    }

    @Override
    protected void onDestroy() {

        isScreenActive = false;

        globalRequestVersion++;
        bookingRequestVersion++;

        weeklySchedule = null;
        timeOffList = null;
        selectedDateBookings = null;

        if (bookingAdapter != null) {

            bookingAdapter.submitList(null);

            bookingAdapter.clearReferenceData();
        }

        super.onDestroy();
    }

    @Override
    protected void onSaveInstanceState(
            @NonNull Bundle outState
    ) {
        outState.putLong(
                STATE_SELECTED_DATE,
                selectedDateMillis
        );

        super.onSaveInstanceState(outState);
    }

    private void setupWindowInsets() {

        View root = findViewById(
                R.id.barberScheduleRoot
        );

        final int initialLeft = root.getPaddingLeft();
        final int initialTop = root.getPaddingTop();
        final int initialRight = root.getPaddingRight();
        final int initialBottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (view, windowInsets) -> {

                    Insets insets =
                            windowInsets.getInsets(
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

        btnBarberScheduleBack = findViewById(
                R.id.btnBarberScheduleBack
        );

        btnBarberScheduleRefresh = findViewById(
                R.id.btnBarberScheduleRefresh
        );

        btnBarberScheduleToday = findViewById(
                R.id.btnBarberScheduleToday
        );

        btnBarberSchedulePrevWeek = findViewById(
                R.id.btnBarberSchedulePrevWeek
        );

        btnBarberScheduleNextWeek = findViewById(
                R.id.btnBarberScheduleNextWeek
        );

        txtBarberScheduleWeekRange = findViewById(
                R.id.txtBarberScheduleWeekRange
        );

        txtBarberScheduleSelectedDate = findViewById(
                R.id.txtBarberScheduleSelectedDate
        );

        chipGroupBarberScheduleDays = findViewById(
                R.id.chipGroupBarberScheduleDays
        );

        txtBarberScheduleWeeklyWorkingDays = findViewById(
                R.id.txtBarberScheduleWeeklyWorkingDays
        );

        txtBarberScheduleWeeklyShiftCount = findViewById(
                R.id.txtBarberScheduleWeeklyShiftCount
        );

        txtBarberScheduleWeeklyDuration = findViewById(
                R.id.txtBarberScheduleWeeklyDuration
        );

        txtBarberScheduleWeeklyMessage = findViewById(
                R.id.txtBarberScheduleWeeklyMessage
        );

        txtBarberScheduleWorkStatus = findViewById(
                R.id.txtBarberScheduleWorkStatus
        );

        txtBarberScheduleShiftTime = findViewById(
                R.id.txtBarberScheduleShiftTime
        );

        txtBarberScheduleDailyDuration = findViewById(
                R.id.txtBarberScheduleDailyDuration
        );

        txtBarberScheduleTimeOffStatus = findViewById(
                R.id.txtBarberScheduleTimeOffStatus
        );

        txtBarberScheduleTimeOffDetails = findViewById(
                R.id.txtBarberScheduleTimeOffDetails
        );

        txtBarberScheduleTotalBookings = findViewById(
                R.id.txtBarberScheduleTotalBookings
        );

        txtBarberSchedulePendingBookings = findViewById(
                R.id.txtBarberSchedulePendingBookings
        );

        txtBarberScheduleConfirmedBookings = findViewById(
                R.id.txtBarberScheduleConfirmedBookings
        );

        txtBarberScheduleInProgressBookings = findViewById(
                R.id.txtBarberScheduleInProgressBookings
        );

        txtBarberScheduleCompletedBookings = findViewById(
                R.id.txtBarberScheduleCompletedBookings
        );

        txtBarberScheduleCancelledBookings = findViewById(
                R.id.txtBarberScheduleCancelledBookings
        );

        btnBarberScheduleAvailability = findViewById(
                R.id.btnBarberScheduleAvailability
        );

        btnBarberScheduleTimeOff = findViewById(
                R.id.btnBarberScheduleTimeOff
        );

        txtBarberScheduleBookingResultCount = findViewById(
                R.id.txtBarberScheduleBookingResultCount
        );

        recyclerBarberScheduleBookings = findViewById(
                R.id.recyclerBarberScheduleBookings
        );

        layoutBarberScheduleEmpty = findViewById(
                R.id.layoutBarberScheduleEmpty
        );

        txtBarberScheduleEmptyTitle = findViewById(
                R.id.txtBarberScheduleEmptyTitle
        );

        txtBarberScheduleEmptyMessage = findViewById(
                R.id.txtBarberScheduleEmptyMessage
        );

        layoutBarberScheduleLoading = findViewById(
                R.id.layoutBarberScheduleLoading
        );

        layoutBarberScheduleError = findViewById(
                R.id.layoutBarberScheduleError
        );

        txtBarberScheduleError = findViewById(
                R.id.txtBarberScheduleError
        );

        btnBarberScheduleRetry = findViewById(
                R.id.btnBarberScheduleRetry
        );
    }

    private void setupRecyclerView() {

        bookingAdapter =
                new BarberTodayBookingAdapter(
                        this::openBookingDetails
                );

        recyclerBarberScheduleBookings.setLayoutManager(
                new LinearLayoutManager(this)
        );

        recyclerBarberScheduleBookings.setNestedScrollingEnabled(
                false
        );

        recyclerBarberScheduleBookings.setHasFixedSize(
                false
        );

        recyclerBarberScheduleBookings.setAdapter(
                bookingAdapter
        );

        recyclerBarberScheduleBookings.setVisibility(
                View.GONE
        );
    }

    private void setupWeekDayListener() {

        chipGroupBarberScheduleDays
                .setOnCheckedStateChangeListener(
                        (group, checkedIds) -> {

                            if (isUpdatingWeekChips
                                    || checkedIds.isEmpty()
                                    || !isScreenActive) {
                                return;
                            }

                            if (!ensureBarberSession()) {
                                return;
                            }

                            Long selectedDay =
                                    dayChipDates.get(
                                            checkedIds.get(0)
                                    );

                            if (selectedDay == null) {
                                return;
                            }

                            long normalizedDay =
                                    normalizeDate(selectedDay);

                            if (normalizedDay
                                    == selectedDateMillis) {
                                return;
                            }

                            selectedDateMillis =
                                    normalizedDay;

                            updateSelectedDateTitle();

                            renderDailySchedule();

                            loadSelectedDateBookings();
                        }
                );
    }

    private void setupListeners() {

        btnBarberScheduleBack.setOnClickListener(
                v -> finish()
        );

        btnBarberScheduleRefresh.setOnClickListener(
                v -> loadAllData()
        );

        btnBarberScheduleToday.setOnClickListener(
                v -> selectToday()
        );

        btnBarberSchedulePrevWeek.setOnClickListener(
                v -> changeWeek(-1)
        );

        btnBarberScheduleNextWeek.setOnClickListener(
                v -> changeWeek(1)
        );

        btnBarberScheduleAvailability.setOnClickListener(
                v -> openAvailability()
        );

        btnBarberScheduleTimeOff.setOnClickListener(
                v -> openTimeOff()
        );

        btnBarberScheduleRetry.setOnClickListener(
                v -> loadAllData()
        );
    }

    private void loadAllData() {

        if (!isScreenActive
                || !ensureBarberSession()) {
            return;
        }

        final SessionManager.SessionSnapshot snapshot =
                sessionManager.getSessionSnapshot();

        final long requestVersion =
                ++globalRequestVersion;

        bookingRequestVersion++;

        weeklySchedule = null;
        timeOffList = null;
        selectedDateBookings = null;

        weeklyScheduleError = null;
        timeOffError = null;
        bookingError = null;

        isWeeklyScheduleLoading = true;
        isTimeOffLoading = true;
        isBookingLoading = true;

        bookingAdapter.submitList(null);

        bookingAdapter.clearReferenceData();

        renderWeeklySchedule();
        renderDailySchedule();
        renderTimeOff();
        renderBookings();

        loadWeeklySchedule(
                requestVersion,
                snapshot
        );

        loadTimeOff(
                requestVersion,
                snapshot
        );

        loadSelectedDateBookings();

        loadReferenceData(
                requestVersion,
                snapshot
        );
    }

    private void loadWeeklySchedule(
            long requestVersion,
            @NonNull SessionManager.SessionSnapshot snapshot
    ) {
        BarberScheduleRemoteRepository.getMyWeeklySchedule(
                this,
                new BarberScheduleRemoteRepository.WeeklyScheduleCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull WeeklyScheduleResponse schedule
                    ) {
                        if (!canApplyGlobalResult(
                                requestVersion,
                                snapshot
                        )) {
                            return;
                        }

                        weeklySchedule = schedule;

                        weeklyScheduleError = null;

                        isWeeklyScheduleLoading = false;

                        renderWeeklySchedule();
                        renderDailySchedule();
                        renderTimeOff();
                        renderBookings();
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canApplyGlobalResult(
                                requestVersion,
                                snapshot
                        )) {
                            return;
                        }

                        weeklySchedule = null;

                        weeklyScheduleError = message;

                        isWeeklyScheduleLoading = false;

                        renderWeeklySchedule();
                        renderDailySchedule();
                        renderTimeOff();
                        renderBookings();
                    }
                }
        );
    }

    private void loadTimeOff(
            long requestVersion,
            @NonNull SessionManager.SessionSnapshot snapshot
    ) {
        BarberScheduleRemoteRepository.getMyTimeOff(
                this,
                new BarberScheduleRemoteRepository.TimeOffListCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull List<TimeOffResponse> result
                    ) {
                        if (!canApplyGlobalResult(
                                requestVersion,
                                snapshot
                        )) {
                            return;
                        }

                        timeOffList = new ArrayList<>(
                                result
                        );

                        timeOffError = null;

                        isTimeOffLoading = false;

                        renderTimeOff();
                        renderBookings();
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canApplyGlobalResult(
                                requestVersion,
                                snapshot
                        )) {
                            return;
                        }

                        timeOffList = null;

                        timeOffError = message;

                        isTimeOffLoading = false;

                        renderTimeOff();
                        renderBookings();
                    }
                }
        );
    }

    private void loadSelectedDateBookings() {

        if (!isScreenActive
                || !ensureBarberSession()) {
            return;
        }

        final long requestDate =
                selectedDateMillis;

        final long requestEndDate =
                addDays(requestDate, 1);

        final long requestVersion =
                ++bookingRequestVersion;

        final long currentGlobalVersion =
                globalRequestVersion;

        final SessionManager.SessionSnapshot snapshot =
                sessionManager.getSessionSnapshot();

        selectedDateBookings = null;
        bookingError = null;
        isBookingLoading = true;

        bookingAdapter.submitList(null);

        renderTimeOff();
        renderBookings();

        String startFrom = formatUtcTimestamp(
                requestDate
        );

        String startTo = formatUtcTimestamp(
                requestEndDate
        );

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
                                        requestVersion,
                                        currentGlobalVersion,
                                        requestDate,
                                        snapshot
                                )) {
                                    return;
                                }

                                isBookingLoading = false;

                                if (!isValidBookingResult(
                                        bookings,
                                        requestDate,
                                        requestEndDate
                                )) {

                                    selectedDateBookings = null;

                                    bookingError =
                                            "Dữ liệu lịch hẹn không nhất quán với ngày được chọn.";

                                    renderTimeOff();
                                    renderBookings();

                                    return;
                                }

                                selectedDateBookings =
                                        new ArrayList<>(
                                                bookings
                                        );

                                selectedDateBookings.sort(
                                        (first, second) -> {

                                            Long firstStart =
                                                    parseIsoTimestamp(
                                                            first.getStartAt()
                                                    );

                                            Long secondStart =
                                                    parseIsoTimestamp(
                                                            second.getStartAt()
                                                    );

                                            int result = Long.compare(
                                                    firstStart,
                                                    secondStart
                                            );

                                            if (result != 0) {
                                                return result;
                                            }

                                            return first.getId()
                                                    .compareTo(
                                                            second.getId()
                                                    );
                                        }
                                );

                                bookingError = null;

                                renderTimeOff();
                                renderBookings();
                            }

                            @Override
                            public void onError(
                                    @NonNull String message
                            ) {
                                if (!canApplyBookingResult(
                                        requestVersion,
                                        currentGlobalVersion,
                                        requestDate,
                                        snapshot
                                )) {
                                    return;
                                }

                                selectedDateBookings = null;

                                bookingError = message;

                                isBookingLoading = false;

                                renderTimeOff();
                                renderBookings();
                            }
                        }
                );
    }

    private boolean isValidBookingResult(
            @Nullable List<BookingResponse> bookings,
            long rangeStart,
            long rangeEnd
    ) {
        if (bookings == null) {
            return false;
        }

        String expectedBarberId = null;

        Set<String> usedBookingIds = new HashSet<>();

        for (BookingResponse booking : bookings) {

            if (booking == null
                    || !isValidUuid(booking.getId())
                    || !isValidUuid(booking.getBarberId())) {
                return false;
            }

            String normalizedBookingId =
                    booking.getId().toLowerCase(
                            Locale.ROOT
                    );

            if (!usedBookingIds.add(
                    normalizedBookingId
            )) {
                return false;
            }

            Long startAt = parseIsoTimestamp(
                    booking.getStartAt()
            );

            Long endAt = parseIsoTimestamp(
                    booking.getEndAt()
            );

            if (startAt == null
                    || endAt == null
                    || endAt <= startAt
                    || startAt < rangeStart
                    || startAt >= rangeEnd) {
                return false;
            }

            if (expectedBarberId == null) {

                expectedBarberId =
                        booking.getBarberId();

            } else if (!expectedBarberId.equalsIgnoreCase(
                    booking.getBarberId()
            )) {

                return false;
            }
        }

        return true;
    }

    private void loadReferenceData(
            long requestVersion,
            @NonNull SessionManager.SessionSnapshot snapshot
    ) {
        ServiceRepository.getPublicServices(
                new ServiceRepository.PublicServicesCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull List<ServiceResponse> services
                    ) {
                        if (!canApplyGlobalResult(
                                requestVersion,
                                snapshot
                        )) {
                            return;
                        }

                        bookingAdapter.setServiceCatalog(
                                services
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canApplyGlobalResult(
                                requestVersion,
                                snapshot
                        )) {
                            return;
                        }

                        bookingAdapter.setServiceCatalog(
                                Collections.emptyList()
                        );
                    }
                }
        );

        BranchRepository.getPublicBranches(
                new BranchRepository.PublicBranchesCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull List<BranchResponse> branches
                    ) {
                        if (!canApplyGlobalResult(
                                requestVersion,
                                snapshot
                        )) {
                            return;
                        }

                        bookingAdapter.setBranchCatalog(
                                branches
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canApplyGlobalResult(
                                requestVersion,
                                snapshot
                        )) {
                            return;
                        }

                        bookingAdapter.setBranchCatalog(
                                Collections.emptyList()
                        );
                    }
                }
        );
    }

    private void renderSelectedWeek() {

        Calendar monday = getStartOfWeek(
                selectedDateMillis
        );

        Calendar sunday =
                (Calendar) monday.clone();

        sunday.add(
                Calendar.DAY_OF_MONTH,
                6
        );

        String weekRange =
                formatVietnamDate(
                        monday.getTimeInMillis(),
                        "dd/MM/yyyy"
                )
                        + " – "
                        + formatVietnamDate(
                        sunday.getTimeInMillis(),
                        "dd/MM/yyyy"
                );

        txtBarberScheduleWeekRange.setText(
                weekRange
        );

        renderWeekDayChips(monday);

        updateSelectedDateTitle();
    }

    private void renderWeekDayChips(
            @NonNull Calendar monday
    ) {
        isUpdatingWeekChips = true;

        chipGroupBarberScheduleDays.removeAllViews();

        dayChipDates.clear();

        int selectedChipId = View.NO_ID;

        Calendar currentDay =
                (Calendar) monday.clone();

        for (int i = 0; i < 7; i++) {

            long dayMillis = normalizeDate(
                    currentDay.getTimeInMillis()
            );

            Chip chip = createDayChip(
                    currentDay
            );

            int chipId =
                    View.generateViewId();

            chip.setId(chipId);

            dayChipDates.put(
                    chipId,
                    dayMillis
            );

            chipGroupBarberScheduleDays.addView(
                    chip
            );

            if (dayMillis == selectedDateMillis) {

                selectedChipId = chipId;
            }

            currentDay.add(
                    Calendar.DAY_OF_MONTH,
                    1
            );
        }

        if (selectedChipId != View.NO_ID) {

            chipGroupBarberScheduleDays.check(
                    selectedChipId
            );
        }

        isUpdatingWeekChips = false;
    }

    @NonNull
    private Chip createDayChip(
            @NonNull Calendar calendar
    ) {
        Chip chip = new Chip(this);

        chip.setText(
                getDayLabel(calendar)
        );

        chip.setCheckable(true);

        chip.setCheckedIconVisible(false);

        chip.setCloseIconVisible(false);

        chip.setTextSize(
                TypedValue.COMPLEX_UNIT_SP,
                13
        );

        chip.setChipMinHeight(
                dpToPx(44)
        );

        chip.setChipCornerRadius(
                dpToPx(12)
        );

        chip.setChipStrokeWidth(
                dpToPx(1)
        );

        int primaryColor = ContextCompat.getColor(
                this,
                R.color.primary
        );

        int surfaceColor = ContextCompat.getColor(
                this,
                R.color.surface
        );

        int whiteColor = ContextCompat.getColor(
                this,
                R.color.white
        );

        int secondaryColor = ContextCompat.getColor(
                this,
                R.color.text_secondary
        );

        int borderColor = ContextCompat.getColor(
                this,
                R.color.border_default
        );

        int[][] states = new int[][]{
                new int[]{
                        android.R.attr.state_checked
                },
                new int[]{}
        };

        chip.setChipBackgroundColor(
                new ColorStateList(
                        states,
                        new int[]{
                                primaryColor,
                                surfaceColor
                        }
                )
        );

        chip.setChipStrokeColor(
                new ColorStateList(
                        states,
                        new int[]{
                                primaryColor,
                                borderColor
                        }
                )
        );

        chip.setTextColor(
                new ColorStateList(
                        states,
                        new int[]{
                                whiteColor,
                                secondaryColor
                        }
                )
        );

        String accessibilityLabel =
                formatVietnamDate(
                        calendar.getTimeInMillis(),
                        "EEEE, dd/MM/yyyy"
                );

        if (normalizeDate(calendar.getTimeInMillis())
                == normalizeDate(System.currentTimeMillis())) {

            accessibilityLabel += ", hôm nay";
        }

        chip.setContentDescription(
                accessibilityLabel
        );

        return chip;
    }

    @NonNull
    private String getDayLabel(
            @NonNull Calendar calendar
    ) {
        int dayOfWeek = calendar.get(
                Calendar.DAY_OF_WEEK
        );

        String label;

        if (dayOfWeek == Calendar.SUNDAY) {

            label = "CN";

        } else {

            label = "T" + dayOfWeek;
        }

        return label
                + " "
                + formatVietnamDate(
                calendar.getTimeInMillis(),
                "dd/MM"
        );
    }

    private void updateSelectedDateTitle() {

        String dateText =
                formatVietnamDate(
                        selectedDateMillis,
                        "EEEE, dd/MM/yyyy"
                );

        if (!dateText.isEmpty()) {

            dateText =
                    dateText.substring(0, 1)
                            .toUpperCase(VIETNAM_LOCALE)
                            + dateText.substring(1);
        }

        if (selectedDateMillis
                == normalizeDate(
                System.currentTimeMillis()
        )) {

            dateText += " • Hôm nay";
        }

        txtBarberScheduleSelectedDate.setText(
                dateText
        );
    }

    private void selectToday() {

        if (!isScreenActive
                || !ensureBarberSession()) {
            return;
        }

        selectedDateMillis = normalizeDate(
                System.currentTimeMillis()
        );

        renderSelectedWeek();

        renderDailySchedule();

        loadSelectedDateBookings();
    }

    private void changeWeek(int weekOffset) {

        if (!isScreenActive
                || !ensureBarberSession()) {
            return;
        }

        selectedDateMillis = addDays(
                selectedDateMillis,
                weekOffset * 7
        );

        renderSelectedWeek();

        renderDailySchedule();

        loadSelectedDateBookings();
    }

    private void renderWeeklySchedule() {

        if (isWeeklyScheduleLoading) {

            resetWeeklyStatistics();

            txtBarberScheduleWeeklyMessage.setText(
                    "Đang tải lịch làm việc..."
            );

            return;
        }

        if (weeklySchedule == null
                || !weeklySchedule.isValid()) {

            resetWeeklyStatistics();

            txtBarberScheduleWeeklyMessage.setText(
                    getErrorMessage(
                            weeklyScheduleError,
                            "Không thể tải lịch làm việc."
                    )
                            + " Vui lòng nhấn Làm mới."
            );

            return;
        }

        int workingDays =
                weeklySchedule.getWorkingDayCount();

        int totalShifts =
                weeklySchedule.getTotalShiftCount();

        int totalMinutes =
                weeklySchedule.getTotalDurationMinutes();

        txtBarberScheduleWeeklyWorkingDays.setText(
                workingDays + "/7"
        );

        txtBarberScheduleWeeklyShiftCount.setText(
                String.valueOf(totalShifts)
        );

        txtBarberScheduleWeeklyDuration.setText(
                formatDuration(totalMinutes)
        );

        if (!weeklySchedule.hasConfiguredSchedule()
                && weeklySchedule.isEmptySchedule()) {

            txtBarberScheduleWeeklyMessage.setText(
                    "Bạn chưa thiết lập lịch làm việc cố định."
            );

        } else if (!weeklySchedule.hasWorkingDays()) {

            txtBarberScheduleWeeklyMessage.setText(
                    "Lịch làm việc hiện không có ca nào."
            );

        } else {

            txtBarberScheduleWeeklyMessage.setText(
                    "Đang hiển thị cấu hình lịch làm việc hiện tại, "
                            + "lặp lại theo từng thứ trong tuần."
            );
        }
    }

    private void resetWeeklyStatistics() {

        txtBarberScheduleWeeklyWorkingDays.setText(
                TEXT_NOT_AVAILABLE
        );

        txtBarberScheduleWeeklyShiftCount.setText(
                TEXT_NOT_AVAILABLE
        );

        txtBarberScheduleWeeklyDuration.setText(
                TEXT_NOT_AVAILABLE
        );
    }

    private void renderDailySchedule() {

        if (isWeeklyScheduleLoading) {

            setWorkStatus(
                    "Đang tải ca làm việc...",
                    R.color.text_secondary
            );

            txtBarberScheduleShiftTime.setText(
                    TEXT_NOT_AVAILABLE
            );

            txtBarberScheduleDailyDuration.setText(
                    TEXT_NOT_AVAILABLE
            );

            return;
        }

        if (weeklySchedule == null
                || !weeklySchedule.isValid()) {

            setWorkStatus(
                    "Không thể tải ca làm việc",
                    R.color.status_cancelled
            );

            txtBarberScheduleShiftTime.setText(
                    getErrorMessage(
                            weeklyScheduleError,
                            "Vui lòng nhấn Làm mới để tải lại dữ liệu."
                    )
            );

            txtBarberScheduleDailyDuration.setText(
                    TEXT_NOT_AVAILABLE
            );

            return;
        }

        if (!weeklySchedule.hasConfiguredSchedule()
                && weeklySchedule.isEmptySchedule()) {

            setWorkStatus(
                    "Chưa thiết lập lịch làm việc",
                    R.color.primary_dark
            );

            txtBarberScheduleShiftTime.setText(
                    "Bạn chưa cấu hình ca làm việc hàng tuần."
            );

            txtBarberScheduleDailyDuration.setText(
                    "0 phút"
            );

            return;
        }

        int dayOfWeek = getBackendDayOfWeek(
                selectedDateMillis
        );

        List<WorkingShiftResponse> shifts =
                weeklySchedule.getShiftsForDay(
                        dayOfWeek
                );

        if (shifts.isEmpty()) {

            setWorkStatus(
                    "Ngày không có ca làm việc",
                    R.color.text_secondary
            );

            txtBarberScheduleShiftTime.setText(
                    "Không có ca làm việc cố định trong ngày này."
            );

            txtBarberScheduleDailyDuration.setText(
                    "0 phút"
            );

            return;
        }

        setWorkStatus(
                "Có "
                        + shifts.size()
                        + " ca làm việc",
                R.color.success
        );

        StringBuilder shiftContent =
                new StringBuilder();

        for (int i = 0; i < shifts.size(); i++) {

            WorkingShiftResponse shift =
                    shifts.get(i);

            if (i > 0) {

                shiftContent.append("\n\n");
            }

            shiftContent
                    .append("Ca ")
                    .append(i + 1)
                    .append(": ")
                    .append(shift.getStartTime())
                    .append(" – ")
                    .append(shift.getEndTime())
                    .append("\n")
                    .append("Thời lượng: ")
                    .append(
                            formatDuration(
                                    shift.getDurationMinutes()
                            )
                    );
        }

        txtBarberScheduleShiftTime.setText(
                shiftContent.toString()
        );

        txtBarberScheduleDailyDuration.setText(
                formatDuration(
                        weeklySchedule.getDurationMinutesForDay(
                                dayOfWeek
                        )
                )
        );
    }

    private void setWorkStatus(
            @NonNull String message,
            int colorRes
    ) {
        txtBarberScheduleWorkStatus.setText(
                message
        );

        txtBarberScheduleWorkStatus.setTextColor(
                ContextCompat.getColor(
                        this,
                        colorRes
                )
        );
    }

    private void renderTimeOff() {

        txtBarberScheduleTimeOffDetails.setText("");

        txtBarberScheduleTimeOffDetails.setVisibility(
                View.GONE
        );

        if (isTimeOffLoading) {

            setTimeOffStatus(
                    "Đang tải thời gian nghỉ...",
                    R.color.text_secondary
            );

            return;
        }

        if (timeOffList == null) {

            setTimeOffStatus(
                    getErrorMessage(
                            timeOffError,
                            "Không thể tải thời gian nghỉ."
                    )
                            + " Vui lòng nhấn Làm mới.",
                    R.color.status_cancelled
            );

            return;
        }

        if (hasTimeOffProfileConflict()) {

            setTimeOffStatus(
                    "Dữ liệu thời gian nghỉ không nhất quán với hồ sơ Barber. "
                            + "Vui lòng tải lại.",
                    R.color.status_cancelled
            );

            return;
        }

        List<TimeOffResponse> dailyTimeOff =
                new ArrayList<>();

        for (TimeOffResponse timeOff : timeOffList) {

            if (timeOff.overlapsDay(
                    selectedDateMillis
            )) {

                dailyTimeOff.add(
                        timeOff
                );
            }
        }

        if (dailyTimeOff.isEmpty()) {

            setTimeOffStatus(
                    "Không có khoảng nghỉ đã đăng ký trong ngày.",
                    R.color.text_secondary
            );

            return;
        }

        setTimeOffStatus(
                "Có "
                        + dailyTimeOff.size()
                        + " khoảng nghỉ đã đăng ký.",
                R.color.status_cancelled
        );

        StringBuilder details =
                new StringBuilder();

        for (int i = 0; i < dailyTimeOff.size(); i++) {

            TimeOffResponse timeOff =
                    dailyTimeOff.get(i);

            Long startTimestamp =
                    timeOff.getStartTimestamp();

            Long endTimestamp =
                    timeOff.getEndTimestamp();

            if (startTimestamp == null
                    || endTimestamp == null) {
                continue;
            }

            if (details.length() > 0) {

                details.append("\n\n");
            }

            details
                    .append("Khoảng nghỉ ")
                    .append(i + 1)
                    .append("\n")
                    .append(
                            formatTimeOffRange(
                                    startTimestamp,
                                    endTimestamp
                            )
                    )
                    .append("\n")
                    .append("Tổng thời lượng: ")
                    .append(
                            formatDuration(
                                    timeOff.getDurationMinutes()
                            )
                    )
                    .append("\n")
                    .append("Lý do: ")
                    .append(
                            timeOff.hasReason()
                                    ? timeOff.getReason().trim()
                                    : "Không có ghi chú"
                    );
        }

        txtBarberScheduleTimeOffDetails.setText(
                details.toString()
        );

        txtBarberScheduleTimeOffDetails.setVisibility(
                View.VISIBLE
        );
    }

    private void setTimeOffStatus(
            @NonNull String message,
            int colorRes
    ) {
        txtBarberScheduleTimeOffStatus.setText(
                message
        );

        txtBarberScheduleTimeOffStatus.setTextColor(
                ContextCompat.getColor(
                        this,
                        colorRes
                )
        );
    }

    @NonNull
    private String formatTimeOffRange(
            long startTimestamp,
            long endTimestamp
    ) {
        String startDate =
                formatVietnamDate(
                        startTimestamp,
                        "dd/MM/yyyy"
                );

        String endDate =
                formatVietnamDate(
                        endTimestamp,
                        "dd/MM/yyyy"
                );

        String startTime =
                formatVietnamDate(
                        startTimestamp,
                        "HH:mm"
                );

        String endTime =
                formatVietnamDate(
                        endTimestamp,
                        "HH:mm"
                );

        if (startDate.equals(endDate)) {

            return startTime
                    + " – "
                    + endTime
                    + " • "
                    + startDate;
        }

        return startTime
                + " "
                + startDate
                + "\nđến "
                + endTime
                + " "
                + endDate;
    }

    private void renderBookings() {

        if (isBookingLoading) {

            resetBookingStatistics();

            showBookingLoading();

            return;
        }

        if (selectedDateBookings == null) {

            resetBookingStatistics();

            showBookingError(
                    getErrorMessage(
                            bookingError,
                            "Không thể tải lịch hẹn."
                    )
            );

            return;
        }

        if (hasBookingProfileConflict()) {

            resetBookingStatistics();

            showBookingError(
                    "Dữ liệu lịch hẹn không nhất quán với hồ sơ Barber. "
                            + "Vui lòng tải lại."
            );

            return;
        }

        updateBookingStatistics(
                selectedDateBookings
        );

        if (selectedDateBookings.isEmpty()) {

            showBookingEmpty();

        } else {

            showBookingList();
        }
    }

    private void updateBookingStatistics(
            @NonNull List<BookingResponse> bookings
    ) {
        int pendingCount = 0;
        int confirmedCount = 0;
        int inProgressCount = 0;
        int completedCount = 0;
        int cancelledCount = 0;

        for (BookingResponse booking : bookings) {

            if (booking.isPending()) {

                pendingCount++;

            } else if (booking.isConfirmed()) {

                confirmedCount++;

            } else if (booking.isInProgress()) {

                inProgressCount++;

            } else if (booking.isCompleted()) {

                completedCount++;

            } else if (booking.isCancelled()) {

                cancelledCount++;
            }
        }

        txtBarberScheduleTotalBookings.setText(
                String.valueOf(bookings.size())
        );

        txtBarberSchedulePendingBookings.setText(
                String.valueOf(pendingCount)
        );

        txtBarberScheduleConfirmedBookings.setText(
                String.valueOf(confirmedCount)
        );

        txtBarberScheduleInProgressBookings.setText(
                String.valueOf(inProgressCount)
        );

        txtBarberScheduleCompletedBookings.setText(
                String.valueOf(completedCount)
        );

        txtBarberScheduleCancelledBookings.setText(
                String.valueOf(cancelledCount)
        );

        txtBarberScheduleBookingResultCount.setText(
                bookings.size() + " lịch hẹn"
        );
    }

    private void resetBookingStatistics() {

        txtBarberScheduleTotalBookings.setText(
                TEXT_NOT_AVAILABLE
        );

        txtBarberSchedulePendingBookings.setText(
                TEXT_NOT_AVAILABLE
        );

        txtBarberScheduleConfirmedBookings.setText(
                TEXT_NOT_AVAILABLE
        );

        txtBarberScheduleInProgressBookings.setText(
                TEXT_NOT_AVAILABLE
        );

        txtBarberScheduleCompletedBookings.setText(
                TEXT_NOT_AVAILABLE
        );

        txtBarberScheduleCancelledBookings.setText(
                TEXT_NOT_AVAILABLE
        );
    }

    private void showBookingLoading() {

        bookingAdapter.submitList(null);

        recyclerBarberScheduleBookings.setVisibility(
                View.GONE
        );

        layoutBarberScheduleEmpty.setVisibility(
                View.GONE
        );

        layoutBarberScheduleError.setVisibility(
                View.GONE
        );

        layoutBarberScheduleLoading.setVisibility(
                View.VISIBLE
        );

        txtBarberScheduleBookingResultCount.setText(
                "Đang tải..."
        );
    }

    private void showBookingEmpty() {

        bookingAdapter.submitList(null);

        recyclerBarberScheduleBookings.setVisibility(
                View.GONE
        );

        layoutBarberScheduleLoading.setVisibility(
                View.GONE
        );

        layoutBarberScheduleError.setVisibility(
                View.GONE
        );

        txtBarberScheduleEmptyTitle.setText(
                "Không có lịch hẹn"
        );

        txtBarberScheduleEmptyMessage.setText(
                "Không có lịch hẹn bắt đầu vào ngày "
                        + formatVietnamDate(
                        selectedDateMillis,
                        "dd/MM/yyyy"
                )
                        + "."
        );

        layoutBarberScheduleEmpty.setVisibility(
                View.VISIBLE
        );

        txtBarberScheduleBookingResultCount.setText(
                "0 lịch hẹn"
        );
    }

    private void showBookingError(
            @NonNull String message
    ) {
        bookingAdapter.submitList(null);

        recyclerBarberScheduleBookings.setVisibility(
                View.GONE
        );

        layoutBarberScheduleLoading.setVisibility(
                View.GONE
        );

        layoutBarberScheduleEmpty.setVisibility(
                View.GONE
        );

        txtBarberScheduleError.setText(
                message
        );

        layoutBarberScheduleError.setVisibility(
                View.VISIBLE
        );

        txtBarberScheduleBookingResultCount.setText(
                "Chưa tải được"
        );
    }

    private void showBookingList() {

        layoutBarberScheduleLoading.setVisibility(
                View.GONE
        );

        layoutBarberScheduleEmpty.setVisibility(
                View.GONE
        );

        layoutBarberScheduleError.setVisibility(
                View.GONE
        );

        bookingAdapter.setBookings(
                selectedDateBookings
        );

        recyclerBarberScheduleBookings.setVisibility(
                View.VISIBLE
        );
    }

    @Nullable
    private String getWeeklyBarberId() {

        if (weeklySchedule == null
                || !weeklySchedule.isValid()) {
            return null;
        }

        return weeklySchedule.getBarberId();
    }

    @Nullable
    private String getTimeOffBarberId() {

        if (timeOffList == null
                || timeOffList.isEmpty()) {
            return null;
        }

        return timeOffList.get(0).getBarberId();
    }

    @Nullable
    private String getBookingBarberId() {

        if (selectedDateBookings == null
                || selectedDateBookings.isEmpty()) {
            return null;
        }

        return selectedDateBookings
                .get(0)
                .getBarberId();
    }

    private boolean hasTimeOffProfileConflict() {

        String weeklyBarberId =
                getWeeklyBarberId();

        String timeOffBarberId =
                getTimeOffBarberId();

        if (timeOffBarberId == null) {
            return false;
        }

        if (weeklyBarberId != null) {

            return !weeklyBarberId.equalsIgnoreCase(
                    timeOffBarberId
            );
        }

        String bookingBarberId =
                getBookingBarberId();

        return bookingBarberId != null
                && !bookingBarberId.equalsIgnoreCase(
                timeOffBarberId
        );
    }

    private boolean hasBookingProfileConflict() {

        String weeklyBarberId =
                getWeeklyBarberId();

        String bookingBarberId =
                getBookingBarberId();

        if (bookingBarberId == null) {
            return false;
        }

        if (weeklyBarberId != null) {

            return !weeklyBarberId.equalsIgnoreCase(
                    bookingBarberId
            );
        }

        String timeOffBarberId =
                getTimeOffBarberId();

        return timeOffBarberId != null
                && !timeOffBarberId.equalsIgnoreCase(
                bookingBarberId
        );
    }

    private void openBookingDetails(
            @NonNull BookingResponse booking
    ) {
        if (!isScreenActive
                || !ensureBarberSession()
                || isBookingLoading
                || selectedDateBookings == null
                || hasBookingProfileConflict()) {
            return;
        }

        if (!isValidUuid(booking.getId())) {

            Toast.makeText(
                    this,
                    "Không xác định được mã lịch hẹn.",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        boolean existsInCurrentList = false;

        for (BookingResponse current : selectedDateBookings) {

            if (booking.getId().equalsIgnoreCase(
                    current.getId()
            )) {

                existsInCurrentList = true;

                break;
            }
        }

        if (!existsInCurrentList) {

            Toast.makeText(
                    this,
                    "Lịch hẹn không thuộc ngày đang được chọn.",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        Intent intent = new Intent(
                this,
                BarberBookingDetailActivity.class
        );

        intent.putExtra(
                BarberBookingDetailActivity.EXTRA_BOOKING_ID,
                booking.getId()
        );

        startActivity(intent);
    }

    private void openAvailability() {

        if (!isScreenActive
                || !ensureBarberSession()) {
            return;
        }

        Intent intent = new Intent(
                this,
                BarberAvailabilityActivity.class
        );

        startActivity(intent);
    }

    private void openTimeOff() {

        if (!isScreenActive
                || !ensureBarberSession()) {
            return;
        }

        Toast.makeText(
                this,
                "Chức năng đăng ký nghỉ chưa được kết nối với Backend.",
                Toast.LENGTH_SHORT
        ).show();
    }

    private boolean canApplyGlobalResult(
            long requestVersion,
            @NonNull SessionManager.SessionSnapshot snapshot
    ) {
        if (!isScreenActive
                || isFinishing()
                || isDestroyed()
                || isRedirectingToLogin
                || requestVersion != globalRequestVersion) {
            return false;
        }

        return ensureBarberSession()
                && sessionManager.isCurrentSession(
                snapshot
        );
    }

    private boolean canApplyBookingResult(
            long requestVersion,
            long requestGlobalVersion,
            long requestDate,
            @NonNull SessionManager.SessionSnapshot snapshot
    ) {
        if (!isScreenActive
                || isFinishing()
                || isDestroyed()
                || isRedirectingToLogin
                || requestVersion != bookingRequestVersion
                || requestGlobalVersion != globalRequestVersion
                || requestDate != selectedDateMillis) {
            return false;
        }

        return ensureBarberSession()
                && sessionManager.isCurrentSession(
                snapshot
        );
    }

    private boolean isValidBarberSnapshot(
            @Nullable SessionManager.SessionSnapshot snapshot
    ) {
        return snapshot != null
                && snapshot.isAuthenticated()
                && SessionManager.ROLE_BARBER.equals(
                snapshot.getUserRole()
        )
                && !isBlank(
                snapshot.getUserId()
        );
    }

    private boolean ensureBarberSession() {

        if (sessionManager != null
                && isValidBarberSnapshot(
                sessionManager.getSessionSnapshot()
        )
                && sessionManager.isCurrentSession(
                screenSession
        )) {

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

        isScreenActive = false;

        globalRequestVersion++;
        bookingRequestVersion++;

        weeklySchedule = null;
        timeOffList = null;
        selectedDateBookings = null;

        if (bookingAdapter != null) {

            bookingAdapter.submitList(null);

            bookingAdapter.clearReferenceData();
        }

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

    private long normalizeDate(long timeInMillis) {

        Calendar calendar =
                Calendar.getInstance(
                        VIETNAM_TIME_ZONE
                );

        calendar.setTimeInMillis(
                timeInMillis
        );

        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);

        return calendar.getTimeInMillis();
    }

    private long addDays(
            long timeInMillis,
            int days
    ) {
        Calendar calendar =
                Calendar.getInstance(
                        VIETNAM_TIME_ZONE
                );

        calendar.setTimeInMillis(
                normalizeDate(timeInMillis)
        );

        calendar.add(
                Calendar.DAY_OF_MONTH,
                days
        );

        return calendar.getTimeInMillis();
    }

    @NonNull
    private Calendar getStartOfWeek(
            long timeInMillis
    ) {
        Calendar calendar =
                Calendar.getInstance(
                        VIETNAM_TIME_ZONE
                );

        calendar.setTimeInMillis(
                normalizeDate(timeInMillis)
        );

        int dayOfWeek =
                calendar.get(
                        Calendar.DAY_OF_WEEK
                );

        int daysFromMonday =
                (dayOfWeek + 5) % 7;

        calendar.add(
                Calendar.DAY_OF_MONTH,
                -daysFromMonday
        );

        return calendar;
    }

    private int getBackendDayOfWeek(
            long timeInMillis
    ) {
        Calendar calendar =
                Calendar.getInstance(
                        VIETNAM_TIME_ZONE
                );

        calendar.setTimeInMillis(
                timeInMillis
        );

        int javaDayOfWeek =
                calendar.get(
                        Calendar.DAY_OF_WEEK
                );

        if (javaDayOfWeek == Calendar.SUNDAY) {

            return WorkingDayResponse.SUNDAY;
        }

        return javaDayOfWeek - 1;
    }

    @NonNull
    private String formatUtcTimestamp(
            long timeInMillis
    ) {
        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
                        Locale.US
                );

        formatter.setTimeZone(
                UTC_TIME_ZONE
        );

        return formatter.format(
                new Date(timeInMillis)
        );
    }

    @NonNull
    private String formatVietnamDate(
            long timeInMillis,
            @NonNull String pattern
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
                new Date(timeInMillis)
        );
    }

    @Nullable
    private Long parseIsoTimestamp(
            @Nullable String value
    ) {
        if (isBlank(value)) {
            return null;
        }

        String normalizedValue =
                value.trim();

        String[] patterns = {
                "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
                "yyyy-MM-dd'T'HH:mm:ssXXX"
        };

        for (String pattern : patterns) {

            SimpleDateFormat formatter =
                    new SimpleDateFormat(
                            pattern,
                            Locale.US
                    );

            formatter.setTimeZone(
                    UTC_TIME_ZONE
            );

            formatter.setLenient(false);

            ParsePosition position =
                    new ParsePosition(0);

            Date parsedDate =
                    formatter.parse(
                            normalizedValue,
                            position
                    );

            if (parsedDate != null
                    && position.getIndex()
                    == normalizedValue.length()) {

                return parsedDate.getTime();
            }
        }

        return null;
    }

    @NonNull
    private String formatDuration(
            long totalMinutes
    ) {
        if (totalMinutes < 0) {
            return TEXT_NOT_AVAILABLE;
        }

        long hours =
                totalMinutes / 60L;

        long minutes =
                totalMinutes % 60L;

        if (hours == 0) {

            return minutes + " phút";
        }

        if (minutes == 0) {

            return hours + " giờ";
        }

        return hours
                + " giờ "
                + minutes
                + " phút";
    }

    @NonNull
    private String getErrorMessage(
            @Nullable String message,
            @NonNull String defaultMessage
    ) {
        return isBlank(message)
                ? defaultMessage
                : message.trim();
    }

    private float dpToPx(float dp) {

        return TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                dp,
                getResources().getDisplayMetrics()
        );
    }

    private boolean isValidUuid(
            @Nullable String value
    ) {
        return value != null
                && UUID_PATTERN.matcher(
                value.trim()
        ).matches();
    }

    private boolean isBlank(
            @Nullable String value
    ) {
        return value == null
                || value.trim().isEmpty();
    }
}