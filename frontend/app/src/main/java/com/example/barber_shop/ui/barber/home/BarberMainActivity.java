package com.example.barber_shop.ui.barber.home;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.NestedScrollView;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.dto.response.BarberDashboardResponse;
import com.example.barber_shop.data.remote.dto.response.BookingResponse;
import com.example.barber_shop.data.repository.BarberDashboardRemoteRepository;
import com.example.barber_shop.data.repository.BarberDashboardSupportRepository;
import com.example.barber_shop.data.repository.NotificationRemoteRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.example.barber_shop.ui.barber.availability.BarberAvailabilityActivity;
import com.example.barber_shop.ui.barber.booking.BarberBookingActivity;
import com.example.barber_shop.ui.barber.booking.BarberTodayBookingActivity;
import com.example.barber_shop.ui.barber.notification.BarberNotificationActivity;
import com.example.barber_shop.ui.barber.profile.BarberProfileActivity;
import com.example.barber_shop.ui.barber.reschedule.BarberRescheduleRequestActivity;
import com.example.barber_shop.ui.barber.review.BarberReviewActivity;
import com.example.barber_shop.ui.barber.schedule.BarberScheduleActivity;
import com.example.barber_shop.ui.barber.service.BarberServiceActivity;
import com.example.barber_shop.ui.barber.statistics.BarberStatisticsActivity;
import com.example.barber_shop.ui.barber.timeoff.BarberTimeOffActivity;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.card.MaterialCardView;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.text.NumberFormat;
import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

public class BarberMainActivity extends AppCompatActivity {

    private static final String TEXT_NOT_LOADED = "—";

    private static final int MAX_UPCOMING_BOOKINGS = 3;

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private static final TimeZone VIETNAM_TIME_ZONE =
            TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    private TextView txtBarberAvatar;
    private TextView txtBarberName;
    private TextView txtBarberTodayDate;

    private View btnBarberNotifications;
    private View cardBarberNotificationBadge;
    private TextView txtBarberNotificationCount;

    private TextView txtBarberTotalBookingsToday;
    private TextView txtBarberPendingBookingsToday;
    private TextView txtBarberConfirmedBookingsToday;
    private TextView txtBarberCompletedBookingsToday;
    private TextView txtBarberInProgressBookingsToday;
    private TextView txtBarberCancelledBookingsToday;
    private TextView txtBarberEstimatedRevenueToday;

    private TextView txtBarberUpcomingBookingsTotal;
    private TextView txtBarberInProgressBookingsTotal;
    private TextView txtBarberCompletedBookingsTotal;

    private TextView txtBarberWorkStatus;
    private TextView txtBarberShiftTime;
    private View btnBarberViewSchedule;

    private TextView txtBarberUpcomingCount;
    private LinearLayout containerBarberUpcomingBookings;
    private View layoutBarberUpcomingEmpty;
    private TextView txtBarberUpcomingEmptyTitle;
    private TextView txtBarberUpcomingEmptyMessage;
    private View btnBarberSeeAllBookings;

    private View cardBarberTodayBookings;
    private View cardBarberAllBookings;
    private View cardBarberAvailability;
    private View cardBarberServices;
    private View cardBarberReviews;
    private View cardBarberStatistics;
    private View cardBarberTimeOff;
    private View cardBarberReschedule;

    private BottomNavigationView barberBottomNav;

    private NestedScrollView scrollBarberDashboardContent;
    private ProgressBar progressBarberDashboard;
    private LinearLayout layoutBarberDashboardError;
    private TextView txtBarberDashboardError;
    private View btnBarberDashboardRetry;

    private SessionManager sessionManager;

    private boolean isRedirectingToLogin = false;
    private boolean isScreenActive = false;

    private long requestGeneration = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);

        if (!hasValidBarberSession()) {
            openLogin();
            return;
        }

        EdgeToEdge.enable(this);

        setContentView(R.layout.activity_barber_main);

        setupWindowInsets();
        initViews();
        setupListeners();
        setupBottomNavigation();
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

        setupBarberHeader();

        if (barberBottomNav != null) {
            barberBottomNav.setSelectedItemId(
                    R.id.navBarberHome
            );
        }

        loadDashboard();
    }

    @Override
    protected void onPause() {
        isScreenActive = false;
        requestGeneration++;

        super.onPause();
    }

    @Override
    protected void onDestroy() {
        isScreenActive = false;
        requestGeneration++;

        super.onDestroy();
    }

    private void setupWindowInsets() {

        View root = findViewById(
                R.id.barberMainRoot
        );

        final int initialLeft = root.getPaddingLeft();
        final int initialTop = root.getPaddingTop();
        final int initialRight = root.getPaddingRight();
        final int initialBottom = root.getPaddingBottom();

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

        txtBarberAvatar = findViewById(
                R.id.txtBarberAvatar
        );

        txtBarberName = findViewById(
                R.id.txtBarberName
        );

        txtBarberTodayDate = findViewById(
                R.id.txtBarberTodayDate
        );

        btnBarberNotifications = findViewById(
                R.id.btnBarberNotifications
        );

        cardBarberNotificationBadge = findViewById(
                R.id.cardBarberNotificationBadge
        );

        txtBarberNotificationCount = findViewById(
                R.id.txtBarberNotificationCount
        );

        txtBarberTotalBookingsToday = findViewById(
                R.id.txtBarberTotalBookingsToday
        );

        txtBarberPendingBookingsToday = findViewById(
                R.id.txtBarberPendingBookingsToday
        );

        txtBarberConfirmedBookingsToday = findViewById(
                R.id.txtBarberConfirmedBookingsToday
        );

        txtBarberCompletedBookingsToday = findViewById(
                R.id.txtBarberCompletedBookingsToday
        );

        txtBarberInProgressBookingsToday = findViewById(
                R.id.txtBarberInProgressBookingsToday
        );

        txtBarberCancelledBookingsToday = findViewById(
                R.id.txtBarberCancelledBookingsToday
        );

        txtBarberEstimatedRevenueToday = findViewById(
                R.id.txtBarberEstimatedRevenueToday
        );

        txtBarberUpcomingBookingsTotal = findViewById(
                R.id.txtBarberUpcomingBookingsTotal
        );

        txtBarberInProgressBookingsTotal = findViewById(
                R.id.txtBarberInProgressBookingsTotal
        );

        txtBarberCompletedBookingsTotal = findViewById(
                R.id.txtBarberCompletedBookingsTotal
        );

        txtBarberWorkStatus = findViewById(
                R.id.txtBarberWorkStatus
        );

        txtBarberShiftTime = findViewById(
                R.id.txtBarberShiftTime
        );

        btnBarberViewSchedule = findViewById(
                R.id.btnBarberViewSchedule
        );

        txtBarberUpcomingCount = findViewById(
                R.id.txtBarberUpcomingCount
        );

        containerBarberUpcomingBookings = findViewById(
                R.id.containerBarberUpcomingBookings
        );

        layoutBarberUpcomingEmpty = findViewById(
                R.id.layoutBarberUpcomingEmpty
        );

        txtBarberUpcomingEmptyTitle = findViewById(
                R.id.txtBarberUpcomingEmptyTitle
        );

        txtBarberUpcomingEmptyMessage = findViewById(
                R.id.txtBarberUpcomingEmptyMessage
        );

        btnBarberSeeAllBookings = findViewById(
                R.id.btnBarberSeeAllBookings
        );

        cardBarberTodayBookings = findViewById(
                R.id.cardBarberTodayBookings
        );

        cardBarberAllBookings = findViewById(
                R.id.cardBarberAllBookings
        );

        cardBarberAvailability = findViewById(
                R.id.cardBarberAvailability
        );

        cardBarberServices = findViewById(
                R.id.cardBarberServices
        );

        cardBarberReviews = findViewById(
                R.id.cardBarberReviews
        );

        cardBarberStatistics = findViewById(
                R.id.cardBarberStatistics
        );

        cardBarberTimeOff = findViewById(
                R.id.cardBarberTimeOff
        );

        cardBarberReschedule = findViewById(
                R.id.cardBarberReschedule
        );

        barberBottomNav = findViewById(
                R.id.barberBottomNav
        );

        scrollBarberDashboardContent = findViewById(
                R.id.scrollBarberDashboardContent
        );

        progressBarberDashboard = findViewById(
                R.id.progressBarberDashboard
        );

        layoutBarberDashboardError = findViewById(
                R.id.layoutBarberDashboardError
        );

        txtBarberDashboardError = findViewById(
                R.id.txtBarberDashboardError
        );

        btnBarberDashboardRetry = findViewById(
                R.id.btnBarberDashboardRetry
        );
    }

    private void setupBarberHeader() {

        updateBarberName(
                sessionManager.getUserName()
        );

        txtBarberTodayDate.setText(
                formatVietnamDate(
                        new Date(),
                        "EEEE, dd/MM/yyyy"
                )
        );
    }

    private void updateBarberName(String barberName) {

        if (isBlank(barberName)) {
            barberName = "Barber";
        }

        barberName = barberName.trim();

        txtBarberName.setText(barberName);

        txtBarberAvatar.setText(
                getNameInitials(barberName)
        );
    }

    private String getNameInitials(String fullName) {

        if (isBlank(fullName)) {
            return "B";
        }

        String[] parts = fullName.trim().split("\\s+");

        String first = parts[0].substring(0, 1);

        if (parts.length == 1) {
            return first.toUpperCase(VIETNAM_LOCALE);
        }

        String last = parts[parts.length - 1]
                .substring(0, 1);

        return (first + last)
                .toUpperCase(VIETNAM_LOCALE);
    }

    private void loadDashboard() {

        if (!ensureBarberSession()) {
            return;
        }

        final long generation = ++requestGeneration;

        final SessionManager.SessionSnapshot snapshot =
                sessionManager.getSessionSnapshot();

        if (snapshot == null) {
            openLogin();
            return;
        }

        resetDashboardData();
        showDashboardLoading();

        BarberDashboardRemoteRepository.getBarberDashboard(
                this,
                new BarberDashboardRemoteRepository.DashboardCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull BarberDashboardResponse dashboard
                    ) {
                        if (!canApplyResult(
                                generation,
                                snapshot
                        )) {
                            return;
                        }

                        Date dashboardDate = parseDate(
                                dashboard.getDate(),
                                "yyyy-MM-dd",
                                VIETNAM_TIME_ZONE
                        );

                        if (dashboardDate == null) {
                            showDashboardError(
                                    "Ngày thống kê từ Backend không hợp lệ."
                            );
                            return;
                        }

                        bindDashboardData(dashboard);

                        txtBarberTodayDate.setText(
                                formatVietnamDate(
                                        dashboardDate,
                                        "EEEE, dd/MM/yyyy"
                                )
                        );

                        showDashboardContent();

                        loadUpcomingBookings(
                                generation,
                                snapshot
                        );

                        loadWorkSchedule(
                                generation,
                                snapshot,
                                dashboardDate
                        );

                        loadUnreadNotifications(
                                generation,
                                snapshot
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canApplyResult(
                                generation,
                                snapshot
                        )) {
                            return;
                        }

                        showDashboardError(message);
                    }
                }
        );
    }

    private void bindDashboardData(
            @NonNull BarberDashboardResponse dashboard
    ) {
        if (!isBlank(dashboard.getBarberName())) {
            updateBarberName(
                    dashboard.getBarberName()
            );
        }

        setCount(
                txtBarberTotalBookingsToday,
                dashboard.getTotalBookingsToday()
        );

        setCount(
                txtBarberPendingBookingsToday,
                dashboard.getPendingBookingsToday()
        );

        setCount(
                txtBarberConfirmedBookingsToday,
                dashboard.getConfirmedBookingsToday()
        );

        setCount(
                txtBarberCompletedBookingsToday,
                dashboard.getCompletedBookingsToday()
        );

        setCount(
                txtBarberInProgressBookingsToday,
                dashboard.getInProgressBookingsToday()
        );

        setCount(
                txtBarberCancelledBookingsToday,
                dashboard.getCancelledBookingsToday()
        );

        txtBarberEstimatedRevenueToday.setText(
                formatCurrency(
                        dashboard.getEstimatedRevenueToday()
                )
        );

        setCount(
                txtBarberUpcomingBookingsTotal,
                dashboard.getUpcomingBookings()
        );

        setCount(
                txtBarberInProgressBookingsTotal,
                dashboard.getInProgressBookings()
        );

        setCount(
                txtBarberCompletedBookingsTotal,
                dashboard.getCompletedBookingsTotal()
        );
    }

    private void loadUpcomingBookings(
            long generation,
            SessionManager.SessionSnapshot snapshot
    ) {
        BarberDashboardSupportRepository.getUpcomingBookings(
                this,
                new BarberDashboardSupportRepository.ResultCallback<List<BookingResponse>>() {

                    @Override
                    public void onSuccess(
                            @NonNull List<BookingResponse> bookings
                    ) {
                        if (!canApplyResult(
                                generation,
                                snapshot
                        )) {
                            return;
                        }

                        try {
                            bindUpcomingBookings(bookings);

                        } catch (RuntimeException exception) {
                            showUpcomingError(
                                    "Dữ liệu lịch hẹn không hợp lệ."
                            );
                        }
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canApplyResult(
                                generation,
                                snapshot
                        )) {
                            return;
                        }

                        showUpcomingError(message);
                    }
                }
        );
    }

    private void bindUpcomingBookings(
            @NonNull List<BookingResponse> bookings
    ) {
        List<BookingResponse> upcomingBookings =
                new ArrayList<>();

        long now = System.currentTimeMillis();

        for (BookingResponse booking : bookings) {

            if (booking == null
                    || isBlank(booking.getId())) {

                throw new IllegalArgumentException(
                        "Invalid booking"
                );
            }

            if (!booking.isPending()
                    && !booking.isConfirmed()
                    && !booking.isInProgress()
                    && !booking.isCompleted()
                    && !booking.isCancelled()) {

                throw new IllegalArgumentException(
                        "Invalid booking status"
                );
            }

            Date startAt = parseIsoDate(
                    booking.getStartAt()
            );

            Date endAt = parseIsoDate(
                    booking.getEndAt()
            );

            if (startAt == null
                    || endAt == null
                    || !endAt.after(startAt)) {

                throw new IllegalArgumentException(
                        "Invalid booking time"
                );
            }

            if (booking.isPendingOrConfirmed()
                    && startAt.getTime() > now) {

                upcomingBookings.add(booking);
            }
        }

        upcomingBookings.sort(
                Comparator.comparingLong(
                        booking -> {
                            Date date = parseIsoDate(
                                    booking.getStartAt()
                            );

                            return date == null
                                    ? Long.MAX_VALUE
                                    : date.getTime();
                        }
                )
        );

        containerBarberUpcomingBookings.removeAllViews();

        txtBarberUpcomingCount.setText(
                upcomingBookings.size()
                        + " lịch hẹn sắp tới"
        );

        if (upcomingBookings.isEmpty()) {

            containerBarberUpcomingBookings.setVisibility(
                    View.GONE
            );

            layoutBarberUpcomingEmpty.setVisibility(
                    View.VISIBLE
            );

            txtBarberUpcomingEmptyTitle.setText(
                    "Không có lịch hẹn sắp tới"
            );

            txtBarberUpcomingEmptyMessage.setText(
                    "Các lịch hẹn mới sẽ xuất hiện tại đây."
            );

            return;
        }

        layoutBarberUpcomingEmpty.setVisibility(
                View.GONE
        );

        containerBarberUpcomingBookings.setVisibility(
                View.VISIBLE
        );

        int count = Math.min(
                upcomingBookings.size(),
                MAX_UPCOMING_BOOKINGS
        );

        for (int i = 0; i < count; i++) {

            View bookingCard = createBookingCard(
                    upcomingBookings.get(i)
            );

            containerBarberUpcomingBookings.addView(
                    bookingCard
            );
        }
    }

    private View createBookingCard(
            @NonNull BookingResponse booking
    ) {
        MaterialCardView card =
                new MaterialCardView(this);

        LinearLayout.LayoutParams cardParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        cardParams.bottomMargin = dp(12);

        card.setLayoutParams(cardParams);

        card.setRadius(dp(16));

        card.setCardElevation(0);

        card.setCardBackgroundColor(
                getColorValue(R.color.surface)
        );

        card.setStrokeWidth(dp(1));

        card.setStrokeColor(
                ColorStateList.valueOf(
                        getColorValue(
                                R.color.border_default
                        )
                )
        );

        LinearLayout content = new LinearLayout(this);

        content.setOrientation(LinearLayout.VERTICAL);

        content.setPadding(
                dp(16),
                dp(16),
                dp(16),
                dp(16)
        );

        TextView title = createTextView(
                "Lịch hẹn #" + shortenId(booking.getId()),
                15,
                R.color.text_primary,
                true
        );

        TextView status = createTextView(
                getBookingStatusText(booking),
                13,
                booking.isConfirmed()
                        ? R.color.status_confirmed
                        : R.color.status_pending,
                true
        );

        Date startDate = parseIsoDate(
                booking.getStartAt()
        );

        Date endDate = parseIsoDate(
                booking.getEndAt()
        );

        String timeText = formatVietnamDate(
                startDate,
                "dd/MM/yyyy HH:mm"
        ) + " – " + formatVietnamDate(
                endDate,
                "dd/MM/yyyy HH:mm"
        );

        TextView time = createTextView(
                timeText,
                13,
                R.color.text_secondary,
                false
        );

        content.addView(title);
        content.addView(status);
        content.addView(time);

        if (!isBlank(booking.getNote())) {

            TextView note = createTextView(
                    "Ghi chú: " + booking.getNote().trim(),
                    13,
                    R.color.text_secondary,
                    false
            );

            content.addView(note);
        }

        card.addView(content);

        return card;
    }

    private TextView createTextView(
            String text,
            int textSize,
            int colorResource,
            boolean bold
    ) {
        TextView textView = new TextView(this);

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        params.bottomMargin = dp(6);

        textView.setLayoutParams(params);

        textView.setText(text);

        textView.setTextSize(textSize);

        textView.setTextColor(
                getColorValue(colorResource)
        );

        if (bold) {
            textView.setTypeface(
                    textView.getTypeface(),
                    android.graphics.Typeface.BOLD
            );
        }

        return textView;
    }

    private void loadWorkSchedule(
            long generation,
            SessionManager.SessionSnapshot snapshot,
            Date dashboardDate
    ) {
        BarberDashboardSupportRepository.getWeeklySchedule(
                this,
                new BarberDashboardSupportRepository.ResultCallback<JsonObject>() {

                    @Override
                    public void onSuccess(
                            @NonNull JsonObject weeklySchedule
                    ) {
                        if (!canApplyResult(
                                generation,
                                snapshot
                        )) {
                            return;
                        }

                        try {
                            List<String> shifts =
                                    getTodayShifts(
                                            weeklySchedule,
                                            dashboardDate
                                    );

                            bindWeeklySchedule(shifts);

                            loadTimeOff(
                                    generation,
                                    snapshot,
                                    dashboardDate,
                                    shifts
                            );

                        } catch (RuntimeException exception) {
                            showWorkScheduleError(
                                    "Dữ liệu lịch làm việc không hợp lệ."
                            );
                        }
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canApplyResult(
                                generation,
                                snapshot
                        )) {
                            return;
                        }

                        showWorkScheduleError(message);
                    }
                }
        );
    }

    private List<String> getTodayShifts(
            @NonNull JsonObject schedule,
            @NonNull Date dashboardDate
    ) {
        Calendar calendar = Calendar.getInstance(
                VIETNAM_TIME_ZONE
        );

        calendar.setTime(dashboardDate);

        int calendarDay = calendar.get(
                Calendar.DAY_OF_WEEK
        );

        int today = calendarDay == Calendar.SUNDAY
                ? 7
                : calendarDay - 1;

        List<String> shifts = new ArrayList<>();

        JsonElement workingDays =
                schedule.get("workingDays");

        if (workingDays == null
                || !workingDays.isJsonArray()) {

            throw new IllegalArgumentException(
                    "Invalid working days"
            );
        }

        for (JsonElement dayElement
                : workingDays.getAsJsonArray()) {

            JsonObject day = dayElement.getAsJsonObject();

            int dayOfWeek = day.get("dayOfWeek")
                    .getAsInt();

            if (dayOfWeek < 1 || dayOfWeek > 7) {
                throw new IllegalArgumentException(
                        "Invalid day of week"
                );
            }

            if (dayOfWeek != today) {
                continue;
            }

            JsonElement shiftElements =
                    day.get("shifts");

            if (shiftElements == null
                    || !shiftElements.isJsonArray()) {

                throw new IllegalArgumentException(
                        "Invalid working shifts"
                );
            }

            for (JsonElement shiftElement
                    : shiftElements.getAsJsonArray()) {

                JsonObject shift =
                        shiftElement.getAsJsonObject();

                String startTime = getRequiredString(
                        shift,
                        "startTime"
                );

                String endTime = getRequiredString(
                        shift,
                        "endTime"
                );

                if (!isValidClockTime(startTime)
                        || !isValidClockTime(endTime)
                        || startTime.compareTo(endTime) >= 0) {

                    throw new IllegalArgumentException(
                            "Invalid shift time"
                    );
                }

                shifts.add(
                        startTime + " – " + endTime
                );
            }
        }

        return shifts;
    }

    private void bindWeeklySchedule(
            @NonNull List<String> shifts
    ) {
        txtBarberWorkStatus.setText(
                shifts.isEmpty()
                        ? "Không có ca làm theo lịch tuần"
                        : "Có lịch làm việc hôm nay"
        );

        txtBarberShiftTime.setText(
                buildShiftText(shifts)
                        + "\nĐang kiểm tra lịch nghỉ..."
        );
    }

    private void loadTimeOff(
            long generation,
            SessionManager.SessionSnapshot snapshot,
            Date dashboardDate,
            List<String> shifts
    ) {
        BarberDashboardSupportRepository.getTimeOff(
                this,
                new BarberDashboardSupportRepository.ResultCallback<List<JsonObject>>() {

                    @Override
                    public void onSuccess(
                            @NonNull List<JsonObject> timeOffList
                    ) {
                        if (!canApplyResult(
                                generation,
                                snapshot
                        )) {
                            return;
                        }

                        try {
                            bindTodayTimeOff(
                                    timeOffList,
                                    dashboardDate,
                                    shifts
                            );

                        } catch (RuntimeException exception) {

                            txtBarberShiftTime.setText(
                                    buildShiftText(shifts)
                                            + "\nDữ liệu lịch nghỉ không hợp lệ."
                            );
                        }
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canApplyResult(
                                generation,
                                snapshot
                        )) {
                            return;
                        }

                        txtBarberShiftTime.setText(
                                buildShiftText(shifts)
                                        + "\nChưa thể kiểm tra lịch nghỉ: "
                                        + message
                        );
                    }
                }
        );
    }

    private void bindTodayTimeOff(
            @NonNull List<JsonObject> timeOffList,
            @NonNull Date dashboardDate,
            @NonNull List<String> shifts
    ) {
        Calendar calendar = Calendar.getInstance(
                VIETNAM_TIME_ZONE
        );

        calendar.setTime(dashboardDate);

        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);

        long dayStart = calendar.getTimeInMillis();

        calendar.add(Calendar.DAY_OF_MONTH, 1);

        long dayEnd = calendar.getTimeInMillis();

        List<String> todayTimeOff = new ArrayList<>();

        boolean fullDayOff = false;

        for (JsonObject timeOff : timeOffList) {

            Date start = parseIsoDate(
                    getRequiredString(timeOff, "startAt")
            );

            Date end = parseIsoDate(
                    getRequiredString(timeOff, "endAt")
            );

            if (start == null
                    || end == null
                    || !end.after(start)) {

                throw new IllegalArgumentException(
                        "Invalid time-off period"
                );
            }

            long startMillis = start.getTime();
            long endMillis = end.getTime();

            if (startMillis >= dayEnd
                    || endMillis <= dayStart) {
                continue;
            }

            if (startMillis <= dayStart
                    && endMillis >= dayEnd) {

                fullDayOff = true;
            }

            Date displayStart = new Date(
                    Math.max(startMillis, dayStart)
            );

            Date displayEnd = new Date(
                    Math.min(endMillis, dayEnd)
            );

            String period = formatVietnamDate(
                    displayStart,
                    "HH:mm"
            ) + " – " + (
                    displayEnd.getTime() == dayEnd
                            ? "24:00"
                            : formatVietnamDate(
                            displayEnd,
                            "HH:mm"
                    )
            );

            todayTimeOff.add(period);
        }

        if (todayTimeOff.isEmpty()) {

            txtBarberWorkStatus.setText(
                    shifts.isEmpty()
                            ? "Không có ca làm hôm nay"
                            : "Có lịch làm việc hôm nay"
            );

            txtBarberShiftTime.setText(
                    buildShiftText(shifts)
                            + "\nKhông có lịch nghỉ đã đăng ký."
            );

            return;
        }

        if (fullDayOff) {

            txtBarberWorkStatus.setText(
                    "Nghỉ cả ngày"
            );

        } else {

            txtBarberWorkStatus.setText(
                    "Có lịch nghỉ trong ngày"
            );
        }

        txtBarberShiftTime.setText(
                buildShiftText(shifts)
                        + "\nLịch nghỉ: "
                        + String.join(
                        ", ",
                        todayTimeOff
                )
        );
    }

    private String buildShiftText(
            @NonNull List<String> shifts
    ) {
        if (shifts.isEmpty()) {
            return "Ca làm theo lịch tuần: Không có";
        }

        return "Ca làm theo lịch tuần: "
                + String.join(", ", shifts);
    }

    private void loadUnreadNotifications(
            long generation,
            SessionManager.SessionSnapshot snapshot
    ) {
        NotificationRemoteRepository.getMyUnreadCount(
                this,
                new NotificationRemoteRepository.UnreadCountCallback() {

                    @Override
                    public void onSuccess(int unreadCount) {

                        if (!canApplyResult(
                                generation,
                                snapshot
                        )) {
                            return;
                        }

                        bindNotificationCount(unreadCount);
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canApplyResult(
                                generation,
                                snapshot
                        )) {
                            return;
                        }

                        cardBarberNotificationBadge.setVisibility(
                                View.GONE
                        );

                        btnBarberNotifications.setContentDescription(
                                "Thông báo. Không thể tải số lượng chưa đọc."
                        );
                    }
                }
        );
    }

    private void bindNotificationCount(int count) {

        if (count <= 0) {

            cardBarberNotificationBadge.setVisibility(
                    View.GONE
            );

            btnBarberNotifications.setContentDescription(
                    "Thông báo. Không có thông báo chưa đọc."
            );

            return;
        }

        txtBarberNotificationCount.setText(
                count > 99
                        ? "99+"
                        : String.valueOf(count)
        );

        cardBarberNotificationBadge.setVisibility(
                View.VISIBLE
        );

        btnBarberNotifications.setContentDescription(
                "Thông báo. "
                        + count
                        + " thông báo chưa đọc."
        );
    }

    private void resetDashboardData() {

        TextView[] statistics = {
                txtBarberTotalBookingsToday,
                txtBarberPendingBookingsToday,
                txtBarberConfirmedBookingsToday,
                txtBarberCompletedBookingsToday,
                txtBarberInProgressBookingsToday,
                txtBarberCancelledBookingsToday,
                txtBarberUpcomingBookingsTotal,
                txtBarberInProgressBookingsTotal,
                txtBarberCompletedBookingsTotal
        };

        for (TextView textView : statistics) {
            textView.setText(TEXT_NOT_LOADED);
        }

        txtBarberEstimatedRevenueToday.setText(
                "— ₫"
        );

        txtBarberWorkStatus.setText(
                "Đang tải lịch làm việc..."
        );

        txtBarberShiftTime.setText(
                "Ca làm việc: —"
        );

        txtBarberUpcomingCount.setText(
                "Đang tải lịch hẹn..."
        );

        containerBarberUpcomingBookings.removeAllViews();

        containerBarberUpcomingBookings.setVisibility(
                View.GONE
        );

        layoutBarberUpcomingEmpty.setVisibility(
                View.VISIBLE
        );

        txtBarberUpcomingEmptyTitle.setText(
                "Đang tải lịch hẹn"
        );

        txtBarberUpcomingEmptyMessage.setText(
                "Đang kết nối dữ liệu Backend."
        );

        cardBarberNotificationBadge.setVisibility(
                View.GONE
        );

        txtBarberNotificationCount.setText(
                TEXT_NOT_LOADED
        );

        btnBarberNotifications.setContentDescription(
                "Thông báo. Đang tải số lượng chưa đọc."
        );
    }

    private void showDashboardLoading() {

        scrollBarberDashboardContent.setVisibility(
                View.GONE
        );

        layoutBarberDashboardError.setVisibility(
                View.GONE
        );

        progressBarberDashboard.setVisibility(
                View.VISIBLE
        );
    }

    private void showDashboardContent() {

        progressBarberDashboard.setVisibility(
                View.GONE
        );

        layoutBarberDashboardError.setVisibility(
                View.GONE
        );

        scrollBarberDashboardContent.setVisibility(
                View.VISIBLE
        );
    }

    private void showDashboardError(
            @NonNull String message
    ) {
        progressBarberDashboard.setVisibility(
                View.GONE
        );

        scrollBarberDashboardContent.setVisibility(
                View.GONE
        );

        txtBarberDashboardError.setText(message);

        layoutBarberDashboardError.setVisibility(
                View.VISIBLE
        );
    }

    private void showUpcomingError(
            @NonNull String message
    ) {
        containerBarberUpcomingBookings.removeAllViews();

        containerBarberUpcomingBookings.setVisibility(
                View.GONE
        );

        layoutBarberUpcomingEmpty.setVisibility(
                View.VISIBLE
        );

        txtBarberUpcomingCount.setText(
                "Không thể tải danh sách lịch hẹn"
        );

        txtBarberUpcomingEmptyTitle.setText(
                "Tải lịch hẹn thất bại"
        );

        txtBarberUpcomingEmptyMessage.setText(
                message
                        + "\nNhấn lại tab Trang chủ để tải lại."
        );
    }

    private void showWorkScheduleError(
            @NonNull String message
    ) {
        txtBarberWorkStatus.setText(
                "Không thể tải lịch làm việc"
        );

        txtBarberShiftTime.setText(
                message
        );
    }

    private boolean canApplyResult(
            long generation,
            SessionManager.SessionSnapshot snapshot
    ) {
        if (!isScreenActive
                || isFinishing()
                || isDestroyed()
                || isRedirectingToLogin
                || generation != requestGeneration) {
            return false;
        }

        if (!hasValidBarberSession()) {
            openLogin();
            return false;
        }

        if (!sessionManager.isCurrentSession(snapshot)) {

            setupBarberHeader();
            loadDashboard();

            return false;
        }

        return true;
    }

    private void setupListeners() {

        btnBarberNotifications.setOnClickListener(
                v -> openScreen(
                        BarberNotificationActivity.class
                )
        );

        btnBarberViewSchedule.setOnClickListener(
                v -> openScreen(
                        BarberScheduleActivity.class
                )
        );

        btnBarberSeeAllBookings.setOnClickListener(
                v -> openScreen(
                        BarberBookingActivity.class
                )
        );

        cardBarberTodayBookings.setOnClickListener(
                v -> openScreen(
                        BarberTodayBookingActivity.class
                )
        );

        cardBarberAllBookings.setOnClickListener(
                v -> openScreen(
                        BarberBookingActivity.class
                )
        );

        cardBarberAvailability.setOnClickListener(
                v -> openScreen(
                        BarberAvailabilityActivity.class
                )
        );

        cardBarberServices.setOnClickListener(
                v -> openScreen(
                        BarberServiceActivity.class
                )
        );

        cardBarberReviews.setOnClickListener(
                v -> openScreen(
                        BarberReviewActivity.class
                )
        );

        cardBarberStatistics.setOnClickListener(
                v -> openScreen(
                        BarberStatisticsActivity.class
                )
        );

        cardBarberTimeOff.setOnClickListener(
                v -> openScreen(
                        BarberTimeOffActivity.class
                )
        );

        cardBarberReschedule.setOnClickListener(
                v -> openScreen(
                        BarberRescheduleRequestActivity.class
                )
        );

        btnBarberDashboardRetry.setOnClickListener(
                v -> loadDashboard()
        );
    }

    private void setupBottomNavigation() {

        barberBottomNav.setOnItemSelectedListener(item -> {

            if (!ensureBarberSession()) {
                return false;
            }

            int itemId = item.getItemId();

            if (itemId == R.id.navBarberHome) {

                scrollBarberDashboardContent.smoothScrollTo(
                        0,
                        0
                );

                return true;
            }

            if (itemId == R.id.navBarberBookings) {

                openScreen(BarberBookingActivity.class);
                return false;
            }

            if (itemId == R.id.navBarberSchedule) {

                openScreen(BarberScheduleActivity.class);
                return false;
            }

            if (itemId == R.id.navBarberNotifications) {

                openScreen(BarberNotificationActivity.class);
                return false;
            }

            if (itemId == R.id.navBarberProfile) {

                openScreen(BarberProfileActivity.class);
                return false;
            }

            return false;
        });

        barberBottomNav.setSelectedItemId(
                R.id.navBarberHome
        );

        barberBottomNav.setOnItemReselectedListener(
                item -> {

                    if (item.getItemId()
                            == R.id.navBarberHome
                            && isScreenActive) {

                        scrollBarberDashboardContent
                                .smoothScrollTo(0, 0);

                        loadDashboard();
                    }
                }
        );
    }

    private void openScreen(
            Class<?> activityClass
    ) {
        if (!ensureBarberSession()) {
            return;
        }

        Intent intent = new Intent(
                this,
                activityClass
        );

        startActivity(intent);
    }

    private boolean hasValidBarberSession() {

        return sessionManager != null
                && sessionManager.isBarber()
                && sessionManager.hasAuthenticatedSession()
                && !isBlank(sessionManager.getUserId());
    }

    private boolean ensureBarberSession() {

        if (hasValidBarberSession()) {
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

        requestGeneration++;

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

    private void setCount(
            TextView textView,
            int value
    ) {
        textView.setText(
                NumberFormat.getIntegerInstance(
                        VIETNAM_LOCALE
                ).format(value)
        );
    }

    private String formatCurrency(long amount) {

        return NumberFormat.getIntegerInstance(
                VIETNAM_LOCALE
        ).format(amount) + " ₫";
    }

    private String getBookingStatusText(
            BookingResponse booking
    ) {
        if (booking.isConfirmed()) {
            return "Đã xác nhận";
        }

        if (booking.isPending()) {
            return "Chờ xác nhận";
        }

        return "Trạng thái khác";
    }

    private String shortenId(String id) {

        if (isBlank(id)) {
            return TEXT_NOT_LOADED;
        }

        return id.substring(
                0,
                Math.min(id.length(), 8)
        ).toUpperCase(Locale.US);
    }

    private Date parseIsoDate(String value) {

        if (isBlank(value)) {
            return null;
        }

        String[] patterns = {
                "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
                "yyyy-MM-dd'T'HH:mm:ssXXX"
        };

        for (String pattern : patterns) {

            Date date = parseDate(
                    value,
                    pattern,
                    TimeZone.getTimeZone("UTC")
            );

            if (date != null) {
                return date;
            }
        }

        return null;
    }

    private Date parseDate(
            String value,
            String pattern,
            TimeZone timeZone
    ) {
        if (isBlank(value)) {
            return null;
        }

        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        pattern,
                        Locale.US
                );

        formatter.setTimeZone(timeZone);

        formatter.setLenient(false);

        ParsePosition position = new ParsePosition(0);

        Date result = formatter.parse(
                value,
                position
        );

        if (result == null
                || position.getIndex() != value.length()) {
            return null;
        }

        return result;
    }

    private String formatVietnamDate(
            Date date,
            String pattern
    ) {
        if (date == null) {
            return TEXT_NOT_LOADED;
        }

        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        pattern,
                        VIETNAM_LOCALE
                );

        formatter.setTimeZone(
                VIETNAM_TIME_ZONE
        );

        return formatter.format(date);
    }

    private String getRequiredString(
            JsonObject object,
            String field
    ) {
        JsonElement element = object.get(field);

        if (element == null
                || element.isJsonNull()
                || !element.isJsonPrimitive()
                || !element.getAsJsonPrimitive().isString()
                || isBlank(element.getAsString())) {

            throw new IllegalArgumentException(
                    "Invalid field: " + field
            );
        }

        return element.getAsString().trim();
    }

    private boolean isValidClockTime(String value) {

        return value != null
                && value.matches(
                "([01][0-9]|2[0-3]):[0-5][0-9]"
        );
    }

    private boolean isBlank(String value) {

        return value == null
                || value.trim().isEmpty();
    }

    private int getColorValue(int resourceId) {

        return ContextCompat.getColor(
                this,
                resourceId
        );
    }

    private int dp(float value) {

        return Math.round(
                value
                        * getResources()
                        .getDisplayMetrics()
                        .density
        );
    }
}