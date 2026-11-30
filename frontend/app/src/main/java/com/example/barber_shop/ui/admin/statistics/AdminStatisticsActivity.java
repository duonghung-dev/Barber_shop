
package com.example.barber_shop.ui.admin.statistics;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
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
import com.example.barber_shop.data.model.Booking;
import com.example.barber_shop.data.repository.BookingRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;

import java.text.NumberFormat;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AdminStatisticsActivity extends AppCompatActivity {

    private static final String TAG = "AdminStatistics";

    private static final String STATE_PERIOD =
            "state_admin_statistics_period";

    private static final String PERIOD_ALL = "ALL";
    private static final String PERIOD_TODAY = "TODAY";
    private static final String PERIOD_LAST_7_DAYS = "LAST_7_DAYS";
    private static final String PERIOD_THIS_MONTH = "THIS_MONTH";
    private static final String PERIOD_LAST_MONTH = "LAST_MONTH";
    private static final String PERIOD_THIS_YEAR = "THIS_YEAR";

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private static final String[] PERIOD_LABELS = {
            "Tất cả thời gian",
            "Hôm nay",
            "7 ngày gần đây",
            "Tháng này",
            "Tháng trước",
            "Năm nay"
    };

    private static final String[] PERIOD_VALUES = {
            PERIOD_ALL,
            PERIOD_TODAY,
            PERIOD_LAST_7_DAYS,
            PERIOD_THIS_MONTH,
            PERIOD_LAST_MONTH,
            PERIOD_THIS_YEAR
    };

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    private SessionManager sessionManager;

    private AdminStatisticsRankingAdapter barberRankingAdapter;
    private AdminStatisticsRankingAdapter serviceRankingAdapter;

    private MaterialToolbar toolbarStatistics;
    private MaterialAutoCompleteTextView actPeriod;

    private TextView txtPeriodDescription;
    private TextView txtRevenue;
    private TextView txtRevenueBookingCount;

    private TextView txtTotalBookings;
    private TextView txtCompletedBookings;
    private TextView txtPendingBookings;
    private TextView txtConfirmedBookings;
    private TextView txtCancelledBookings;

    private TextView txtCompletionRate;
    private TextView txtCancellationRate;

    private TextView txtBarbersEmpty;
    private TextView txtServicesEmpty;
    private TextView txtDataNote;

    private TextView txtEmptyMessage;
    private TextView txtErrorMessage;

    private ProgressBar progressHeader;
    private ProgressBar progressCompletionRate;
    private ProgressBar progressCancellationRate;

    private RecyclerView recyclerBarbers;
    private RecyclerView recyclerServices;

    private View scrollContent;
    private View layoutLoading;
    private View layoutEmpty;
    private View layoutError;

    private View btnRefresh;
    private View btnEmptyRefresh;
    private View btnRetry;

    private String selectedPeriod = PERIOD_THIS_MONTH;

    private int loadVersion = 0;

    private boolean initialized = false;
    private boolean hasResumedOnce = false;
    private boolean redirectingToLogin = false;
    private boolean loading = false;

    private enum ContentState {
        LOADING,
        CONTENT,
        EMPTY,
        ERROR
    }

    private static final class PeriodRange {

        private final String startDate;
        private final String endDate;
        private final String description;

        private PeriodRange(
                @Nullable String startDate,
                @Nullable String endDate,
                @NonNull String description
        ) {
            this.startDate = startDate;
            this.endDate = endDate;
            this.description = description;
        }

        private boolean contains(
                @NonNull String bookingDate
        ) {
            if (startDate != null
                    && bookingDate.compareTo(startDate) < 0) {
                return false;
            }

            return endDate == null
                    || bookingDate.compareTo(endDate) <= 0;
        }
    }

    private static final class RankingAccumulator {

        private final String id;
        private String name;
        private int bookingCount;
        private long totalValue;

        private RankingAccumulator(
                @NonNull String id,
                @Nullable String name
        ) {
            this.id = id;
            this.name = name == null ? "" : name;
        }

        private void addBooking(
                @Nullable String updatedName,
                long amount
        ) {
            if (name.isEmpty()
                    && updatedName != null
                    && !updatedName.isEmpty()) {
                name = updatedName;
            }

            bookingCount++;

            totalValue = safeAdd(
                    totalValue,
                    amount
            );
        }
    }

    private static final class StatisticsResult {

        private int totalBookings;
        private int pendingBookings;
        private int confirmedBookings;
        private int completedBookings;
        private int cancelledBookings;

        private int invalidDateCount;
        private int invalidPriceCount;
        private int missingBarberIdCount;
        private int missingServiceIdCount;

        private long completedValue;

        private final List<AdminStatisticsRankingAdapter.RankingItem>
                barberRankings = new ArrayList<>();

        private final List<AdminStatisticsRankingAdapter.RankingItem>
                serviceRankings = new ArrayList<>();
    }

    @Override
    protected void onCreate(
            @Nullable Bundle savedInstanceState
    ) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);

        if (!ensureAdminSession()) {
            return;
        }

        restoreState(savedInstanceState);

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_admin_statistics
        );

        setupWindowInsets();
        initViews();
        setupRecyclerViews();
        setupPeriodFilter();
        setupListeners();

        initialized = true;

        loadStatistics();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (!initialized || redirectingToLogin) {
            return;
        }

        if (!ensureAdminSession()) {
            return;
        }

        if (hasResumedOnce) {
            loadStatistics();
        }

        hasResumedOnce = true;
    }

    private void restoreState(
            @Nullable Bundle savedInstanceState
    ) {
        if (savedInstanceState == null) {
            return;
        }

        String restoredPeriod = savedInstanceState.getString(
                STATE_PERIOD
        );

        if (isValidPeriod(restoredPeriod)) {
            selectedPeriod = restoredPeriod;
        }
    }

    private void setupWindowInsets() {
        View root = findViewById(
                R.id.adminStatisticsRoot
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
        toolbarStatistics = findViewById(
                R.id.toolbarAdminStatistics
        );

        actPeriod = findViewById(
                R.id.actAdminStatisticsPeriod
        );

        txtPeriodDescription = findViewById(
                R.id.txtAdminStatisticsPeriodDescription
        );

        txtRevenue = findViewById(
                R.id.txtAdminStatisticsRevenue
        );

        txtRevenueBookingCount = findViewById(
                R.id.txtAdminStatisticsRevenueBookingCount
        );

        txtTotalBookings = findViewById(
                R.id.txtAdminStatisticsTotalBookings
        );

        txtCompletedBookings = findViewById(
                R.id.txtAdminStatisticsCompletedBookings
        );

        txtPendingBookings = findViewById(
                R.id.txtAdminStatisticsPendingBookings
        );

        txtConfirmedBookings = findViewById(
                R.id.txtAdminStatisticsConfirmedBookings
        );

        txtCancelledBookings = findViewById(
                R.id.txtAdminStatisticsCancelledBookings
        );

        txtCompletionRate = findViewById(
                R.id.txtAdminStatisticsCompletionRate
        );

        txtCancellationRate = findViewById(
                R.id.txtAdminStatisticsCancellationRate
        );

        txtBarbersEmpty = findViewById(
                R.id.txtAdminStatisticsBarbersEmpty
        );

        txtServicesEmpty = findViewById(
                R.id.txtAdminStatisticsServicesEmpty
        );

        txtDataNote = findViewById(
                R.id.txtAdminStatisticsDataNote
        );

        txtEmptyMessage = findViewById(
                R.id.txtAdminStatisticsEmptyMessage
        );

        txtErrorMessage = findViewById(
                R.id.txtAdminStatisticsErrorMessage
        );

        progressHeader = findViewById(
                R.id.progressAdminStatisticsHeader
        );

        progressCompletionRate = findViewById(
                R.id.progressAdminStatisticsCompletionRate
        );

        progressCancellationRate = findViewById(
                R.id.progressAdminStatisticsCancellationRate
        );

        recyclerBarbers = findViewById(
                R.id.recyclerAdminStatisticsBarbers
        );

        recyclerServices = findViewById(
                R.id.recyclerAdminStatisticsServices
        );

        scrollContent = findViewById(
                R.id.scrollAdminStatisticsContent
        );

        layoutLoading = findViewById(
                R.id.layoutAdminStatisticsLoading
        );

        layoutEmpty = findViewById(
                R.id.layoutAdminStatisticsEmpty
        );

        layoutError = findViewById(
                R.id.layoutAdminStatisticsError
        );

        btnRefresh = findViewById(
                R.id.btnAdminStatisticsRefresh
        );

        btnEmptyRefresh = findViewById(
                R.id.btnAdminStatisticsEmptyRefresh
        );

        btnRetry = findViewById(
                R.id.btnAdminStatisticsRetry
        );
    }

    private void setupRecyclerViews() {
        barberRankingAdapter =
                new AdminStatisticsRankingAdapter(
                        AdminStatisticsRankingAdapter.RankingType.BARBER
                );

        serviceRankingAdapter =
                new AdminStatisticsRankingAdapter(
                        AdminStatisticsRankingAdapter.RankingType.SERVICE
                );

        recyclerBarbers.setLayoutManager(
                new LinearLayoutManager(this)
        );

        recyclerBarbers.setAdapter(
                barberRankingAdapter
        );

        recyclerBarbers.setHasFixedSize(false);
        recyclerBarbers.setNestedScrollingEnabled(false);

        recyclerServices.setLayoutManager(
                new LinearLayoutManager(this)
        );

        recyclerServices.setAdapter(
                serviceRankingAdapter
        );

        recyclerServices.setHasFixedSize(false);
        recyclerServices.setNestedScrollingEnabled(false);
    }

    private void setupPeriodFilter() {
        actPeriod.setAdapter(
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_list_item_1,
                        PERIOD_LABELS
                )
        );

        updatePeriodLabel();
    }

    private void setupListeners() {
        toolbarStatistics.setNavigationOnClickListener(
                view -> finish()
        );

        actPeriod.setOnItemClickListener(
                (parent, view, position, id) -> {

                    if (loading
                            || position < 0
                            || position >= PERIOD_VALUES.length) {
                        updatePeriodLabel();
                        return;
                    }

                    String newPeriod = PERIOD_VALUES[position];

                    if (newPeriod.equals(selectedPeriod)) {
                        updatePeriodLabel();
                        return;
                    }

                    selectedPeriod = newPeriod;

                    updatePeriodLabel();
                    loadStatistics();
                }
        );

        btnRefresh.setOnClickListener(
                view -> loadStatistics()
        );

        btnEmptyRefresh.setOnClickListener(
                view -> loadStatistics()
        );

        btnRetry.setOnClickListener(
                view -> loadStatistics()
        );
    }

    private void updatePeriodLabel() {
        for (int i = 0; i < PERIOD_VALUES.length; i++) {
            if (PERIOD_VALUES[i].equals(selectedPeriod)) {
                actPeriod.setText(
                        PERIOD_LABELS[i],
                        false
                );
                return;
            }
        }

        selectedPeriod = PERIOD_THIS_MONTH;

        actPeriod.setText(
                "Tháng này",
                false
        );
    }

    private void loadStatistics() {
        if (!ensureAdminSession()
                || executor.isShutdown()) {
            return;
        }

        String expectedAdminId = normalize(
                sessionManager.getUserId()
        );

        String requestedPeriod = selectedPeriod;

        int currentVersion = ++loadVersion;

        loading = true;

        actPeriod.setEnabled(false);
        btnRefresh.setEnabled(false);

        setContentState(
                ContentState.LOADING
        );

        executor.execute(() -> {
            try {
                List<Booking> bookings =
                        BookingRepository.getBookingsForAdmin(
                                getApplicationContext()
                        );

                PeriodRange periodRange =
                        buildPeriodRange(requestedPeriod);

                StatisticsResult result =
                        calculateStatistics(
                                bookings,
                                periodRange
                        );

                runOnUiThread(() -> {
                    if (!canHandleResult(
                            currentVersion,
                            expectedAdminId
                    )) {
                        return;
                    }

                    loading = false;

                    bindStatistics(
                            result,
                            periodRange
                    );

                    updateControlAvailability();

                    if (result.totalBookings == 0) {
                        showEmptyState(
                                result,
                                periodRange
                        );
                    } else {
                        setContentState(
                                ContentState.CONTENT
                        );
                    }
                });

            } catch (RuntimeException exception) {
                Log.e(
                        TAG,
                        "Không thể tổng hợp dữ liệu thống kê.",
                        exception
                );

                runOnUiThread(() -> {
                    if (!canHandleResult(
                            currentVersion,
                            expectedAdminId
                    )) {
                        return;
                    }

                    loading = false;

                    barberRankingAdapter.clearRankings();
                    serviceRankingAdapter.clearRankings();

                    txtErrorMessage.setText(
                            "Không thể tải dữ liệu thống kê. "
                                    + "Vui lòng thử lại."
                    );

                    updateControlAvailability();

                    setContentState(
                            ContentState.ERROR
                    );
                });
            }
        });
    }

    @NonNull
    private static StatisticsResult calculateStatistics(
            @NonNull List<Booking> bookings,
            @NonNull PeriodRange range
    ) {
        StatisticsResult result =
                new StatisticsResult();

        Map<String, RankingAccumulator> barberMap =
                new HashMap<>();

        Map<String, RankingAccumulator> serviceMap =
                new HashMap<>();

        SimpleDateFormat dateParser =
                new SimpleDateFormat(
                        "yyyy-MM-dd",
                        Locale.US
                );

        dateParser.setLenient(false);

        for (Booking booking : bookings) {
            if (booking == null) {
                continue;
            }

            String bookingDate = normalize(
                    booking.getBookingDate()
            );

            if (!isValidBookingDate(
                    bookingDate,
                    dateParser
            )) {
                result.invalidDateCount++;
                continue;
            }

            if (!range.contains(bookingDate)) {
                continue;
            }

            result.totalBookings++;

            String status = booking.getStatus();

            if (Booking.STATUS_PENDING.equals(status)) {
                result.pendingBookings++;

            } else if (Booking.STATUS_CONFIRMED.equals(status)) {
                result.confirmedBookings++;

            } else if (Booking.STATUS_CANCELLED.equals(status)) {
                result.cancelledBookings++;

            } else if (Booking.STATUS_COMPLETED.equals(status)) {
                result.completedBookings++;

                long amount = booking.getTotalPrice();

                if (amount < 0L) {
                    result.invalidPriceCount++;
                    amount = 0L;
                }

                result.completedValue = safeAdd(
                        result.completedValue,
                        amount
                );

                String barberId = normalize(
                        booking.getBarberId()
                );

                if (barberId == null) {
                    result.missingBarberIdCount++;
                } else {
                    RankingAccumulator barber =
                            barberMap.get(barberId);

                    if (barber == null) {
                        barber = new RankingAccumulator(
                                barberId,
                                normalize(
                                        booking.getBarberName()
                                )
                        );

                        barberMap.put(
                                barberId,
                                barber
                        );
                    }

                    barber.addBooking(
                            normalize(
                                    booking.getBarberName()
                            ),
                            amount
                    );
                }

                String serviceId = normalize(
                        booking.getServiceId()
                );

                if (serviceId == null) {
                    result.missingServiceIdCount++;
                } else {
                    RankingAccumulator service =
                            serviceMap.get(serviceId);

                    if (service == null) {
                        service = new RankingAccumulator(
                                serviceId,
                                normalize(
                                        booking.getServiceName()
                                )
                        );

                        serviceMap.put(
                                serviceId,
                                service
                        );
                    }

                    service.addBooking(
                            normalize(
                                    booking.getServiceName()
                            ),
                            amount
                    );
                }
            }
        }

        result.barberRankings.addAll(
                buildRankingItems(barberMap)
        );

        result.serviceRankings.addAll(
                buildRankingItems(serviceMap)
        );

        return result;
    }

    @NonNull
    private static List<AdminStatisticsRankingAdapter.RankingItem>
    buildRankingItems(
            @NonNull Map<String, RankingAccumulator> rankingMap
    ) {
        List<AdminStatisticsRankingAdapter.RankingItem> items =
                new ArrayList<>();

        for (RankingAccumulator item : rankingMap.values()) {
            items.add(
                    new AdminStatisticsRankingAdapter.RankingItem(
                            item.id,
                            item.name,
                            item.bookingCount,
                            item.totalValue
                    )
            );
        }

        Collections.sort(
                items,
                (first, second) -> {

                    int byCount = Integer.compare(
                            second.getCompletedBookingCount(),
                            first.getCompletedBookingCount()
                    );

                    if (byCount != 0) {
                        return byCount;
                    }

                    int byValue = Long.compare(
                            second.getTotalValue(),
                            first.getTotalValue()
                    );

                    if (byValue != 0) {
                        return byValue;
                    }

                    return first.getId().compareTo(
                            second.getId()
                    );
                }
        );

        return items;
    }

    @NonNull
    private static PeriodRange buildPeriodRange(
            @NonNull String period
    ) {
        if (PERIOD_ALL.equals(period)) {
            return new PeriodRange(
                    null,
                    null,
                    "Tất cả ngày hẹn hợp lệ"
            );
        }

        Calendar start = Calendar.getInstance();
        Calendar end = (Calendar) start.clone();

        if (PERIOD_TODAY.equals(period)) {
            end = (Calendar) start.clone();

        } else if (PERIOD_LAST_7_DAYS.equals(period)) {
            start.add(
                    Calendar.DAY_OF_YEAR,
                    -6
            );

        } else if (PERIOD_LAST_MONTH.equals(period)) {
            start.add(
                    Calendar.MONTH,
                    -1
            );

            start.set(
                    Calendar.DAY_OF_MONTH,
                    1
            );

            end = (Calendar) start.clone();

            end.set(
                    Calendar.DAY_OF_MONTH,
                    end.getActualMaximum(
                            Calendar.DAY_OF_MONTH
                    )
            );

        } else if (PERIOD_THIS_YEAR.equals(period)) {
            start.set(
                    Calendar.DAY_OF_YEAR,
                    1
            );

            end.set(
                    Calendar.MONTH,
                    Calendar.DECEMBER
            );

            end.set(
                    Calendar.DAY_OF_MONTH,
                    31
            );

        } else {
            start.set(
                    Calendar.DAY_OF_MONTH,
                    1
            );

            end.set(
                    Calendar.DAY_OF_MONTH,
                    end.getActualMaximum(
                            Calendar.DAY_OF_MONTH
                    )
            );
        }

        SimpleDateFormat storageFormat =
                new SimpleDateFormat(
                        "yyyy-MM-dd",
                        Locale.US
                );

        SimpleDateFormat displayFormat =
                new SimpleDateFormat(
                        "dd/MM/yyyy",
                        VIETNAM_LOCALE
                );

        String startDate = storageFormat.format(
                start.getTime()
        );

        String endDate = storageFormat.format(
                end.getTime()
        );

        String description =
                displayFormat.format(start.getTime())
                        + " – "
                        + displayFormat.format(end.getTime());

        return new PeriodRange(
                startDate,
                endDate,
                description
        );
    }

    private static boolean isValidBookingDate(
            @Nullable String dateText,
            @NonNull SimpleDateFormat formatter
    ) {
        if (dateText == null
                || !dateText.matches(
                "[0-9]{4}-[0-9]{2}-[0-9]{2}"
        )) {
            return false;
        }

        try {
            Date parsed = formatter.parse(dateText);

            return parsed != null
                    && dateText.equals(
                    formatter.format(parsed)
            );

        } catch (ParseException exception) {
            return false;
        }
    }

    private void bindStatistics(
            @NonNull StatisticsResult result,
            @NonNull PeriodRange range
    ) {
        txtPeriodDescription.setText(
                range.description
        );

        txtRevenue.setText(
                formatMoney(
                        result.completedValue
                )
        );

        txtRevenueBookingCount.setText(
                formatCount(
                        result.completedBookings
                ) + " lịch hẹn hoàn thành"
        );

        txtTotalBookings.setText(
                formatCount(result.totalBookings)
        );

        txtCompletedBookings.setText(
                formatCount(result.completedBookings)
        );

        txtPendingBookings.setText(
                formatCount(result.pendingBookings)
        );

        txtConfirmedBookings.setText(
                formatCount(result.confirmedBookings)
        );

        txtCancelledBookings.setText(
                formatCount(result.cancelledBookings)
        );

        double completionRate = calculatePercentage(
                result.completedBookings,
                result.totalBookings
        );

        double cancellationRate = calculatePercentage(
                result.cancelledBookings,
                result.totalBookings
        );

        txtCompletionRate.setText(
                formatPercentage(completionRate)
        );

        txtCancellationRate.setText(
                formatPercentage(cancellationRate)
        );

        progressCompletionRate.setProgress(
                (int) Math.round(completionRate)
        );

        progressCancellationRate.setProgress(
                (int) Math.round(cancellationRate)
        );

        barberRankingAdapter.updateRankings(
                result.barberRankings
        );

        serviceRankingAdapter.updateRankings(
                result.serviceRankings
        );

        boolean hasBarberRankings =
                !result.barberRankings.isEmpty();

        recyclerBarbers.setVisibility(
                hasBarberRankings
                        ? View.VISIBLE
                        : View.GONE
        );

        txtBarbersEmpty.setVisibility(
                hasBarberRankings
                        ? View.GONE
                        : View.VISIBLE
        );

        boolean hasServiceRankings =
                !result.serviceRankings.isEmpty();

        recyclerServices.setVisibility(
                hasServiceRankings
                        ? View.VISIBLE
                        : View.GONE
        );

        txtServicesEmpty.setVisibility(
                hasServiceRankings
                        ? View.GONE
                        : View.VISIBLE
        );

        updateDataNote(result);
    }

    private void updateDataNote(
            @NonNull StatisticsResult result
    ) {
        StringBuilder note = new StringBuilder();

        note.append(
                "Số liệu được tổng hợp từ Booking lưu trên thiết bị. "
        );

        note.append(
                "Giá trị Booking hoàn thành chỉ là ước tính, "
                        + "chưa đối soát thanh toán."
        );

        if (result.invalidDateCount > 0) {
            note.append(
                    "\nĐã bỏ qua "
                            + formatCount(result.invalidDateCount)
                            + " Booking có ngày hẹn không hợp lệ."
            );
        }

        if (result.invalidPriceCount > 0) {
            note.append(
                    "\nCó "
                            + formatCount(result.invalidPriceCount)
                            + " Booking hoàn thành có giá trị âm. "
                            + "Các giá trị này không được cộng vào tổng tiền."
            );
        }

        if (result.missingBarberIdCount > 0) {
            note.append(
                    "\nCó "
                            + formatCount(result.missingBarberIdCount)
                            + " Booking hoàn thành thiếu mã Barber, "
                            + "không được đưa vào bảng xếp hạng Barber."
            );
        }

        if (result.missingServiceIdCount > 0) {
            note.append(
                    "\nCó "
                            + formatCount(result.missingServiceIdCount)
                            + " Booking hoàn thành thiếu mã dịch vụ, "
                            + "không được đưa vào bảng xếp hạng dịch vụ."
            );
        }

        txtDataNote.setText(
                note.toString()
        );
    }

    private void showEmptyState(
            @NonNull StatisticsResult result,
            @NonNull PeriodRange range
    ) {
        String message =
                "Không có Booking trong khoảng thời gian đã chọn: "
                        + range.description
                        + ".";

        if (result.invalidDateCount > 0) {
            message += "\nĐã bỏ qua "
                    + formatCount(result.invalidDateCount)
                    + " Booking có ngày hẹn không hợp lệ.";
        }

        txtEmptyMessage.setText(message);

        setContentState(
                ContentState.EMPTY
        );
    }

    private void updateControlAvailability() {
        actPeriod.setEnabled(!loading);
        btnRefresh.setEnabled(!loading);
        btnEmptyRefresh.setEnabled(!loading);
        btnRetry.setEnabled(!loading);
    }

    private void setContentState(
            @NonNull ContentState state
    ) {
        scrollContent.setVisibility(
                state == ContentState.CONTENT
                        ? View.VISIBLE
                        : View.GONE
        );

        layoutLoading.setVisibility(
                state == ContentState.LOADING
                        ? View.VISIBLE
                        : View.GONE
        );

        layoutEmpty.setVisibility(
                state == ContentState.EMPTY
                        ? View.VISIBLE
                        : View.GONE
        );

        layoutError.setVisibility(
                state == ContentState.ERROR
                        ? View.VISIBLE
                        : View.GONE
        );

        progressHeader.setVisibility(
                state == ContentState.LOADING
                        ? View.VISIBLE
                        : View.GONE
        );
    }

    private boolean canHandleResult(
            int version,
            @Nullable String expectedAdminId
    ) {
        return version == loadVersion
                && !isFinishing()
                && !isDestroyed()
                && !redirectingToLogin
                && ensureAdminSession()
                && expectedAdminId != null
                && expectedAdminId.equals(
                normalize(
                        sessionManager.getUserId()
                )
        );
    }

    private boolean ensureAdminSession() {
        if (sessionManager != null
                && sessionManager.isAdmin()
                && normalize(
                sessionManager.getUserId()
        ) != null) {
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
                AdminStatisticsActivity.this,
                LoginActivity.class
        );

        intent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);
        finish();
    }

    private static boolean isValidPeriod(
            @Nullable String period
    ) {
        if (period == null) {
            return false;
        }

        for (String value : PERIOD_VALUES) {
            if (value.equals(period)) {
                return true;
            }
        }

        return false;
    }

    @NonNull
    private static String formatMoney(
            long amount
    ) {
        NumberFormat formatter =
                NumberFormat.getIntegerInstance(
                        VIETNAM_LOCALE
                );

        return formatter.format(amount) + " đ";
    }

    @NonNull
    private static String formatCount(
            int value
    ) {
        NumberFormat formatter =
                NumberFormat.getIntegerInstance(
                        VIETNAM_LOCALE
                );

        return formatter.format(value);
    }

    @NonNull
    private static String formatPercentage(
            double percentage
    ) {
        return String.format(
                VIETNAM_LOCALE,
                "%.1f%%",
                percentage
        );
    }

    private static double calculatePercentage(
            int count,
            int total
    ) {
        if (total <= 0) {
            return 0.0;
        }

        return count * 100.0 / total;
    }

    private static long safeAdd(
            long current,
            long amount
    ) {
        if (amount < 0L
                || current > Long.MAX_VALUE - amount) {
            throw new IllegalStateException(
                    "Giá trị thống kê vượt quá giới hạn cho phép."
            );
        }

        return current + amount;
    }

    @Nullable
    private static String normalize(
            @Nullable String value
    ) {
        if (value == null) {
            return null;
        }

        String normalized = value.trim();

        return normalized.isEmpty()
                ? null
                : normalized;
    }

    @Override
    protected void onSaveInstanceState(
            @NonNull Bundle outState
    ) {
        outState.putString(
                STATE_PERIOD,
                selectedPeriod
        );

        super.onSaveInstanceState(outState);
    }

    @Override
    protected void onDestroy() {
        ++loadVersion;

        executor.shutdownNow();

        super.onDestroy();
    }
}
