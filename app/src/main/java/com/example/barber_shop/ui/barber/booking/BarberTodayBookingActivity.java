package com.example.barber_shop.ui.barber.booking;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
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
import com.example.barber_shop.data.remote.dto.response.BookingResponse;
import com.example.barber_shop.data.remote.dto.response.BranchResponse;
import com.example.barber_shop.data.remote.dto.response.ServiceResponse;
import com.example.barber_shop.data.repository.BarberBookingRemoteRepository;
import com.example.barber_shop.data.repository.BranchRepository;
import com.example.barber_shop.data.repository.ServiceRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.chip.ChipGroup;

import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

public class BarberTodayBookingActivity extends AppCompatActivity {

    private static final String STATE_SELECTED_FILTER =
            "state_selected_filter";

    private static final String COUNT_NOT_LOADED = "—";

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private static final TimeZone VIETNAM_TIME_ZONE =
            TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    private View btnBarberTodayBack;
    private View btnBarberTodayRefresh;

    private TextView txtBarberTodayBookingDate;
    private TextView txtBarberTodayTotalCount;
    private TextView txtBarberTodayPendingCount;
    private TextView txtBarberTodayConfirmedCount;
    private TextView txtBarberTodayInProgressCount;
    private TextView txtBarberTodayCompletedCount;
    private TextView txtBarberTodayCancelledCount;

    private TextView txtBarberTodayResultCount;

    private ChipGroup chipGroupBarberTodayStatus;

    private RecyclerView recyclerBarberTodayBookings;
    private BarberTodayBookingAdapter bookingAdapter;

    private View layoutBarberTodayEmpty;
    private TextView txtBarberTodayEmptyTitle;
    private TextView txtBarberTodayEmptyMessage;
    private View btnBarberTodayEmptyRefresh;

    private View layoutBarberTodayLoading;

    private View layoutBarberTodayError;
    private TextView txtBarberTodayError;
    private View btnBarberTodayRetry;

    private SessionManager sessionManager;

    private SessionManager.SessionSnapshot loadedSession;

    private final List<BookingResponse> allTodayBookings =
            new ArrayList<>();

    private int selectedFilterId =
            R.id.chipBarberTodayAll;

    private long loadRequestVersion = 0;

    private boolean isRedirectingToLogin = false;
    private boolean isScreenActive = false;
    private boolean hasLoadedData = false;
    private boolean isLoading = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);

        if (!hasValidBarberSession()) {
            openLogin();
            return;
        }

        if (savedInstanceState != null) {

            int restoredFilter =
                    savedInstanceState.getInt(
                            STATE_SELECTED_FILTER,
                            R.id.chipBarberTodayAll
                    );

            if (isSupportedFilter(restoredFilter)) {
                selectedFilterId = restoredFilter;
            }
        }

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_barber_today_booking
        );

        setupWindowInsets();
        initViews();
        setupRecyclerView();
        setupStatusFilters();
        setupListeners();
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

        loadTodayBookings();
    }

    @Override
    protected void onPause() {

        isScreenActive = false;
        isLoading = false;

        loadRequestVersion++;

        super.onPause();
    }

    @Override
    protected void onDestroy() {

        isScreenActive = false;
        isLoading = false;

        loadRequestVersion++;

        loadedSession = null;

        allTodayBookings.clear();

        super.onDestroy();
    }

    private void setupWindowInsets() {

        View root = findViewById(
                R.id.barberTodayBookingRoot
        );

        final int initialLeft =
                root.getPaddingLeft();

        final int initialTop =
                root.getPaddingTop();

        final int initialRight =
                root.getPaddingRight();

        final int initialBottom =
                root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (view, windowInsets) -> {

                    Insets insets =
                            windowInsets.getInsets(
                                    WindowInsetsCompat.Type
                                            .systemBars()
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

        btnBarberTodayBack = findViewById(
                R.id.btnBarberTodayBack
        );

        btnBarberTodayRefresh = findViewById(
                R.id.btnBarberTodayRefresh
        );

        txtBarberTodayBookingDate = findViewById(
                R.id.txtBarberTodayBookingDate
        );

        txtBarberTodayTotalCount = findViewById(
                R.id.txtBarberTodayTotalCount
        );

        txtBarberTodayPendingCount = findViewById(
                R.id.txtBarberTodayPendingCount
        );

        txtBarberTodayConfirmedCount = findViewById(
                R.id.txtBarberTodayConfirmedCount
        );

        txtBarberTodayInProgressCount = findViewById(
                R.id.txtBarberTodayInProgressCount
        );

        txtBarberTodayCompletedCount = findViewById(
                R.id.txtBarberTodayCompletedCount
        );

        txtBarberTodayCancelledCount = findViewById(
                R.id.txtBarberTodayCancelledCount
        );

        txtBarberTodayResultCount = findViewById(
                R.id.txtBarberTodayResultCount
        );

        chipGroupBarberTodayStatus = findViewById(
                R.id.chipGroupBarberTodayStatus
        );

        recyclerBarberTodayBookings = findViewById(
                R.id.recyclerBarberTodayBookings
        );

        layoutBarberTodayEmpty = findViewById(
                R.id.layoutBarberTodayEmpty
        );

        txtBarberTodayEmptyTitle = findViewById(
                R.id.txtBarberTodayEmptyTitle
        );

        txtBarberTodayEmptyMessage = findViewById(
                R.id.txtBarberTodayEmptyMessage
        );

        btnBarberTodayEmptyRefresh = findViewById(
                R.id.btnBarberTodayEmptyRefresh
        );

        layoutBarberTodayLoading = findViewById(
                R.id.layoutBarberTodayLoading
        );

        layoutBarberTodayError = findViewById(
                R.id.layoutBarberTodayError
        );

        txtBarberTodayError = findViewById(
                R.id.txtBarberTodayError
        );

        btnBarberTodayRetry = findViewById(
                R.id.btnBarberTodayRetry
        );
    }

    private void setupRecyclerView() {

        bookingAdapter =
                new BarberTodayBookingAdapter(
                        this::showBookingDetails
                );

        recyclerBarberTodayBookings.setLayoutManager(
                new LinearLayoutManager(this)
        );

        recyclerBarberTodayBookings.setHasFixedSize(
                true
        );

        recyclerBarberTodayBookings.setAdapter(
                bookingAdapter
        );

        recyclerBarberTodayBookings.setVisibility(
                View.GONE
        );
    }

    private void setupStatusFilters() {

        chipGroupBarberTodayStatus.check(
                selectedFilterId
        );

        chipGroupBarberTodayStatus
                .setOnCheckedStateChangeListener(
                        (group, checkedIds) -> {

                            if (checkedIds.isEmpty()) {
                                return;
                            }

                            int checkedId =
                                    checkedIds.get(0);

                            if (!isSupportedFilter(
                                    checkedId
                            )) {
                                return;
                            }

                            selectedFilterId =
                                    checkedId;

                            if (hasLoadedData) {

                                applyStatusFilter();

                            } else if (isLoading) {

                                txtBarberTodayResultCount
                                        .setText(
                                                getSelectedFilterName()
                                                        + " • Đang tải..."
                                        );
                            }
                        }
                );
    }

    private boolean isSupportedFilter(
            int filterId
    ) {
        return filterId == R.id.chipBarberTodayAll
                || filterId == R.id.chipBarberTodayPending
                || filterId == R.id.chipBarberTodayConfirmed
                || filterId == R.id.chipBarberTodayInProgress
                || filterId == R.id.chipBarberTodayCompleted
                || filterId == R.id.chipBarberTodayCancelled;
    }

    private void setupListeners() {

        btnBarberTodayBack.setOnClickListener(
                v -> finish()
        );

        btnBarberTodayRefresh.setOnClickListener(
                v -> refreshTodayBookings()
        );

        btnBarberTodayEmptyRefresh.setOnClickListener(
                v -> refreshTodayBookings()
        );

        btnBarberTodayRetry.setOnClickListener(
                v -> refreshTodayBookings()
        );
    }

    private void refreshTodayBookings() {

        if (!isScreenActive
                || isLoading
                || !ensureBarberSession()) {
            return;
        }

        loadTodayBookings();
    }

    private void setupTodayDate() {

        SimpleDateFormat dateFormat =
                new SimpleDateFormat(
                        "EEEE, dd/MM/yyyy",
                        VIETNAM_LOCALE
                );

        dateFormat.setTimeZone(
                VIETNAM_TIME_ZONE
        );

        String todayText =
                dateFormat.format(new Date());

        if (!todayText.isEmpty()) {

            todayText =
                    todayText.substring(0, 1)
                            .toUpperCase(
                                    VIETNAM_LOCALE
                            )
                            + todayText.substring(1);
        }

        txtBarberTodayBookingDate.setText(
                todayText
        );
    }

    private void loadTodayBookings() {

        if (!isScreenActive
                || !ensureBarberSession()) {
            return;
        }

        final SessionManager.SessionSnapshot snapshot =
                sessionManager.getSessionSnapshot();

        if (!isValidBarberSnapshot(snapshot)) {
            openLogin();
            return;
        }

        final long requestVersion =
                ++loadRequestVersion;

        setupTodayDate();

        resetBookingData();

        showLoading();

        BarberBookingRemoteRepository
                .getBarberTodayBookings(
                        this,
                        new BarberBookingRemoteRepository.BarberBookingsCallback() {

                            @Override
                            public void onSuccess(
                                    @NonNull List<BookingResponse> bookings
                            ) {
                                if (!canApplyResult(
                                        requestVersion,
                                        snapshot
                                )) {
                                    return;
                                }

                                allTodayBookings.clear();

                                allTodayBookings.addAll(
                                        bookings
                                );

                                loadedSession = snapshot;

                                hasLoadedData = true;

                                setLoadingState(false);

                                bindBookingStatistics();

                                applyStatusFilter();

                                if (!bookings.isEmpty()) {

                                    loadServiceCatalog(
                                            requestVersion,
                                            snapshot
                                    );

                                    loadBranchCatalog(
                                            requestVersion,
                                            snapshot
                                    );
                                }
                            }

                            @Override
                            public void onError(
                                    @NonNull String message
                            ) {
                                if (!canApplyResult(
                                        requestVersion,
                                        snapshot
                                )) {
                                    return;
                                }

                                hasLoadedData = false;

                                loadedSession = null;

                                setLoadingState(false);

                                resetStatistics();

                                txtBarberTodayResultCount
                                        .setText(
                                                "Không thể tải lịch hẹn"
                                        );

                                showError(message);
                            }
                        }
                );
    }

    private void loadServiceCatalog(
            long requestVersion,
            @NonNull SessionManager.SessionSnapshot snapshot
    ) {
        ServiceRepository.getPublicServices(
                new ServiceRepository.PublicServicesCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull List<ServiceResponse> services
                    ) {
                        if (!canApplyResult(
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
                        if (!canApplyResult(
                                requestVersion,
                                snapshot
                        )) {
                            return;
                        }

                        bookingAdapter.setServiceCatalog(
                                null
                        );
                    }
                }
        );
    }

    private void loadBranchCatalog(
            long requestVersion,
            @NonNull SessionManager.SessionSnapshot snapshot
    ) {
        BranchRepository.getPublicBranches(
                new BranchRepository.PublicBranchesCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull List<BranchResponse> branches
                    ) {
                        if (!canApplyResult(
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
                        if (!canApplyResult(
                                requestVersion,
                                snapshot
                        )) {
                            return;
                        }

                        bookingAdapter.setBranchCatalog(
                                null
                        );
                    }
                }
        );
    }

    private void bindBookingStatistics() {

        int pendingCount = 0;
        int confirmedCount = 0;
        int inProgressCount = 0;
        int completedCount = 0;
        int cancelledCount = 0;

        for (BookingResponse booking
                : allTodayBookings) {

            if (booking == null) {
                continue;
            }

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

        setCount(
                txtBarberTodayTotalCount,
                allTodayBookings.size()
        );

        setCount(
                txtBarberTodayPendingCount,
                pendingCount
        );

        setCount(
                txtBarberTodayConfirmedCount,
                confirmedCount
        );

        setCount(
                txtBarberTodayInProgressCount,
                inProgressCount
        );

        setCount(
                txtBarberTodayCompletedCount,
                completedCount
        );

        setCount(
                txtBarberTodayCancelledCount,
                cancelledCount
        );
    }

    private void applyStatusFilter() {

        if (!hasLoadedData
                || !isScreenActive
                || !ensureBarberSession()) {
            return;
        }

        if (!sessionManager.isCurrentSession(
                loadedSession
        )) {
            loadTodayBookings();
            return;
        }

        String selectedStatus =
                getSelectedStatus();

        List<BookingResponse> filteredBookings =
                new ArrayList<>();

        for (BookingResponse booking
                : allTodayBookings) {

            if (booking == null) {
                continue;
            }

            if (selectedStatus == null
                    || selectedStatus.equalsIgnoreCase(
                    booking.getStatus()
            )) {
                filteredBookings.add(booking);
            }
        }

        bookingAdapter.setBookings(
                filteredBookings
        );

        txtBarberTodayResultCount.setText(
                getSelectedFilterName()
                        + " • "
                        + formatCount(
                        filteredBookings.size()
                )
                        + " lịch hẹn"
        );

        if (filteredBookings.isEmpty()) {

            if (allTodayBookings.isEmpty()) {

                showEmptyState(
                        "Chưa có lịch hẹn hôm nay",
                        "Hôm nay bạn chưa có lịch hẹn nào được phân công."
                );

            } else {

                showEmptyState(
                        "Không có lịch hẹn phù hợp",
                        "Không có lịch hẹn nào ở trạng thái "
                                + getSelectedFilterName()
                                .toLowerCase(
                                        VIETNAM_LOCALE
                                )
                                + "."
                );
            }

            return;
        }

        showBookingList();
    }

    @Nullable
    private String getSelectedStatus() {

        if (selectedFilterId
                == R.id.chipBarberTodayPending) {

            return BookingResponse.STATUS_PENDING;
        }

        if (selectedFilterId
                == R.id.chipBarberTodayConfirmed) {

            return BookingResponse.STATUS_CONFIRMED;
        }

        if (selectedFilterId
                == R.id.chipBarberTodayInProgress) {

            return BookingResponse.STATUS_IN_PROGRESS;
        }

        if (selectedFilterId
                == R.id.chipBarberTodayCompleted) {

            return BookingResponse.STATUS_COMPLETED;
        }

        if (selectedFilterId
                == R.id.chipBarberTodayCancelled) {

            return BookingResponse.STATUS_CANCELLED;
        }

        return null;
    }

    @NonNull
    private String getSelectedFilterName() {

        if (selectedFilterId
                == R.id.chipBarberTodayPending) {

            return "Chờ xác nhận";
        }

        if (selectedFilterId
                == R.id.chipBarberTodayConfirmed) {

            return "Đã xác nhận";
        }

        if (selectedFilterId
                == R.id.chipBarberTodayInProgress) {

            return "Đang thực hiện";
        }

        if (selectedFilterId
                == R.id.chipBarberTodayCompleted) {

            return "Đã hoàn thành";
        }

        if (selectedFilterId
                == R.id.chipBarberTodayCancelled) {

            return "Đã hủy";
        }

        return "Tất cả";
    }

    private void resetBookingData() {

        hasLoadedData = false;

        loadedSession = null;

        allTodayBookings.clear();

        bookingAdapter.setBookings(
                new ArrayList<>()
        );

        bookingAdapter.clearReferenceData();

        resetStatistics();

        txtBarberTodayResultCount.setText(
                getSelectedFilterName()
                        + " • Đang tải..."
        );
    }

    private void resetStatistics() {

        TextView[] statisticViews = {

                txtBarberTodayTotalCount,
                txtBarberTodayPendingCount,
                txtBarberTodayConfirmedCount,
                txtBarberTodayInProgressCount,
                txtBarberTodayCompletedCount,
                txtBarberTodayCancelledCount
        };

        for (TextView textView : statisticViews) {

            textView.setText(
                    COUNT_NOT_LOADED
            );
        }
    }

    private void setCount(
            @NonNull TextView textView,
            int count
    ) {
        textView.setText(
                formatCount(count)
        );
    }

    @NonNull
    private String formatCount(int count) {

        return NumberFormat.getIntegerInstance(
                VIETNAM_LOCALE
        ).format(count);
    }

    private void setLoadingState(
            boolean loading
    ) {
        isLoading = loading;

        btnBarberTodayRefresh.setEnabled(
                !loading
        );

        btnBarberTodayEmptyRefresh.setEnabled(
                !loading
        );

        btnBarberTodayRetry.setEnabled(
                !loading
        );
    }

    private void showLoading() {

        setLoadingState(true);

        recyclerBarberTodayBookings.setVisibility(
                View.GONE
        );

        layoutBarberTodayEmpty.setVisibility(
                View.GONE
        );

        layoutBarberTodayError.setVisibility(
                View.GONE
        );

        layoutBarberTodayLoading.setVisibility(
                View.VISIBLE
        );
    }

    private void showBookingList() {

        layoutBarberTodayLoading.setVisibility(
                View.GONE
        );

        layoutBarberTodayEmpty.setVisibility(
                View.GONE
        );

        layoutBarberTodayError.setVisibility(
                View.GONE
        );

        recyclerBarberTodayBookings.setVisibility(
                View.VISIBLE
        );
    }

    private void showEmptyState(
            @NonNull String title,
            @NonNull String message
    ) {
        recyclerBarberTodayBookings.setVisibility(
                View.GONE
        );

        layoutBarberTodayLoading.setVisibility(
                View.GONE
        );

        layoutBarberTodayError.setVisibility(
                View.GONE
        );

        txtBarberTodayEmptyTitle.setText(
                title
        );

        txtBarberTodayEmptyMessage.setText(
                message
        );

        layoutBarberTodayEmpty.setVisibility(
                View.VISIBLE
        );
    }

    private void showError(
            @Nullable String message
    ) {
        recyclerBarberTodayBookings.setVisibility(
                View.GONE
        );

        layoutBarberTodayLoading.setVisibility(
                View.GONE
        );

        layoutBarberTodayEmpty.setVisibility(
                View.GONE
        );

        if (isBlank(message)) {

            message =
                    "Không thể tải dữ liệu lịch hẹn. Vui lòng thử lại.";
        }

        txtBarberTodayError.setText(
                message
        );

        layoutBarberTodayError.setVisibility(
                View.VISIBLE
        );
    }

    private void showBookingDetails(
            @NonNull BookingResponse booking
    ) {
        if (!isScreenActive
                || isLoading
                || !hasLoadedData
                || !ensureBarberSession()) {
            return;
        }

        if (!sessionManager.isCurrentSession(
                loadedSession
        )) {
            loadTodayBookings();
            return;
        }

        String bookingId = booking.getId();

        if (isBlank(bookingId)) {
            return;
        }

        BookingResponse selectedBooking =
                findLoadedBookingById(
                        bookingId
                );

        if (selectedBooking == null) {
            return;
        }

        String selectedStatus =
                getSelectedStatus();

        if (selectedStatus != null
                && !selectedStatus.equalsIgnoreCase(
                selectedBooking.getStatus()
        )) {
            return;
        }

        Intent intent = new Intent(
                this,
                BarberBookingDetailActivity.class
        );

        intent.putExtra(
                BarberBookingDetailActivity.EXTRA_BOOKING_CODE,
                selectedBooking.getId()
        );

        startActivity(intent);
    }

    @Nullable
    private BookingResponse findLoadedBookingById(
            @NonNull String bookingId
    ) {
        for (BookingResponse booking
                : allTodayBookings) {

            if (booking != null
                    && bookingId.equals(
                    booking.getId()
            )) {
                return booking;
            }
        }

        return null;
    }

    private boolean canApplyResult(
            long requestVersion,
            @NonNull SessionManager.SessionSnapshot snapshot
    ) {
        if (!isScreenActive
                || isFinishing()
                || isDestroyed()
                || isRedirectingToLogin
                || requestVersion != loadRequestVersion) {
            return false;
        }

        if (!hasValidBarberSession()) {
            openLogin();
            return false;
        }

        if (!sessionManager.isCurrentSession(
                snapshot
        )) {
            loadTodayBookings();
            return false;
        }

        return true;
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

    private boolean hasValidBarberSession() {

        return sessionManager != null
                && isValidBarberSnapshot(
                sessionManager.getSessionSnapshot()
        );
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

        isLoading = false;

        hasLoadedData = false;

        loadedSession = null;

        loadRequestVersion++;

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

    private boolean isBlank(
            @Nullable String value
    ) {
        return value == null
                || value.trim().isEmpty();
    }

    @Override
    protected void onSaveInstanceState(
            @NonNull Bundle outState
    ) {
        outState.putInt(
                STATE_SELECTED_FILTER,
                selectedFilterId
        );

        super.onSaveInstanceState(outState);
    }
}