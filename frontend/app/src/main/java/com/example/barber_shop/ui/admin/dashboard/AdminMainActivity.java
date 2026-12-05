
package com.example.barber_shop.ui.admin.dashboard;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.NestedScrollView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.dto.response.AdminDashboardResponse;
import com.example.barber_shop.data.remote.dto.response.BookingResponse;
import com.example.barber_shop.data.repository.AdminDashboardRepository;
import com.example.barber_shop.data.repository.AdminDashboardSupplementRepository;
import com.example.barber_shop.ui.admin.barber.AdminBarberListActivity;
import com.example.barber_shop.ui.admin.booking.AdminBookingListActivity;
import com.example.barber_shop.ui.admin.branch.AdminBranchListActivity;
import com.example.barber_shop.ui.admin.customer.AdminCustomerListActivity;
import com.example.barber_shop.ui.admin.notification.AdminNotificationActivity;
import com.example.barber_shop.ui.admin.profile.AdminProfileActivity;
import com.example.barber_shop.ui.admin.review.AdminReviewActivity;
import com.example.barber_shop.ui.admin.schedule.AdminScheduleActivity;
import com.example.barber_shop.ui.admin.service.AdminBarberServiceAssignmentActivity;
import com.example.barber_shop.ui.admin.service.AdminServiceListActivity;
import com.example.barber_shop.ui.admin.statistics.AdminStatisticsActivity;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.bottomnavigation.BottomNavigationView;

import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

public class AdminMainActivity extends AppCompatActivity {

    private static final String TEXT_NOT_LOADED = "—";

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private static final TimeZone VIETNAM_TIME_ZONE =
            TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    private TextView txtAdminWelcomeName;
    private TextView txtAdminTodayDate;

    private TextView txtAdminBookingTodayCount;
    private TextView txtAdminBookingPendingCount;
    private TextView txtAdminActiveBarberCount;
    private TextView txtAdminCustomerCount;

    private TextView txtAdminDashboardDataNote;

    private View progressAdminSummaryLoading;
    private View layoutAdminSummaryError;
    private TextView txtAdminSummaryError;
    private View btnAdminSummaryRetry;

    private View btnAdminDashboardRefresh;
    private View btnAdminSeeAllBookings;

    private NestedScrollView scrollAdminDashboardContent;

    private RecyclerView recyclerAdminRecentBookings;

    private View layoutAdminRecentBookingsLoading;
    private View layoutAdminRecentBookingsEmpty;
    private View layoutAdminRecentBookingsError;

    private TextView txtAdminRecentBookingsError;
    private View btnAdminRecentBookingsRetry;

    private BottomNavigationView adminBottomNav;

    private AdminRecentBookingAdapter recentBookingAdapter;

    private SessionManager sessionManager;

    private boolean isRedirectingToLogin;

    private boolean overviewLoading;
    private boolean customerCountLoading;
    private boolean recentBookingsLoading;

    private String overviewError;
    private String customerCountError;

    private int loadVersion;

    private enum RecentBookingState {
        LOADING,
        LIST,
        EMPTY,
        ERROR
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);

        if (!hasValidAdminSession()) {
            openLogin();
            return;
        }

        EdgeToEdge.enable(this);

        setContentView(R.layout.activity_admin_main);

        setupWindowInsets();
        initViews();
        setupRecyclerView();
        setupListeners();
        setupBottomNavigation();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (isFinishing()
                || isDestroyed()
                || isRedirectingToLogin) {
            return;
        }

        if (!ensureAdminSession()) {
            return;
        }

        setupAdminHeader();

        loadDashboard();

        if (adminBottomNav != null
                && adminBottomNav.getSelectedItemId()
                != R.id.navAdminHome) {

            adminBottomNav.setSelectedItemId(
                    R.id.navAdminHome
            );
        }
    }

    private void setupWindowInsets() {

        View root = findViewById(
                R.id.adminMainRoot
        );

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

        txtAdminWelcomeName = findViewById(
                R.id.txtAdminWelcomeName
        );

        txtAdminTodayDate = findViewById(
                R.id.txtAdminTodayDate
        );

        txtAdminBookingTodayCount = findViewById(
                R.id.txtAdminBookingTodayCount
        );

        txtAdminBookingPendingCount = findViewById(
                R.id.txtAdminBookingPendingCount
        );

        txtAdminActiveBarberCount = findViewById(
                R.id.txtAdminActiveBarberCount
        );

        txtAdminCustomerCount = findViewById(
                R.id.txtAdminCustomerCount
        );

        txtAdminDashboardDataNote = findViewById(
                R.id.txtAdminDashboardDataNote
        );

        progressAdminSummaryLoading = findViewById(
                R.id.progressAdminSummaryLoading
        );

        layoutAdminSummaryError = findViewById(
                R.id.layoutAdminSummaryError
        );

        txtAdminSummaryError = findViewById(
                R.id.txtAdminSummaryError
        );

        btnAdminSummaryRetry = findViewById(
                R.id.btnAdminSummaryRetry
        );

        btnAdminDashboardRefresh = findViewById(
                R.id.btnAdminDashboardRefresh
        );

        btnAdminSeeAllBookings = findViewById(
                R.id.btnAdminSeeAllBookings
        );

        scrollAdminDashboardContent = findViewById(
                R.id.scrollAdminDashboardContent
        );

        recyclerAdminRecentBookings = findViewById(
                R.id.recyclerAdminRecentBookings
        );

        layoutAdminRecentBookingsLoading = findViewById(
                R.id.layoutAdminRecentBookingsLoading
        );

        layoutAdminRecentBookingsEmpty = findViewById(
                R.id.layoutAdminRecentBookingsEmpty
        );

        layoutAdminRecentBookingsError = findViewById(
                R.id.layoutAdminRecentBookingsError
        );

        txtAdminRecentBookingsError = findViewById(
                R.id.txtAdminRecentBookingsError
        );

        btnAdminRecentBookingsRetry = findViewById(
                R.id.btnAdminRecentBookingsRetry
        );

        adminBottomNav = findViewById(
                R.id.adminBottomNav
        );
    }

    private void setupRecyclerView() {

        recentBookingAdapter =
                new AdminRecentBookingAdapter();

        recyclerAdminRecentBookings.setLayoutManager(
                new LinearLayoutManager(this)
        );

        recyclerAdminRecentBookings.setAdapter(
                recentBookingAdapter
        );

        recyclerAdminRecentBookings.setNestedScrollingEnabled(
                false
        );
    }

    private void setupAdminHeader() {

        String adminName = sessionManager.getUserName();

        if (adminName == null
                || adminName.trim().isEmpty()) {

            adminName = "Quản trị viên";
        }

        txtAdminWelcomeName.setText(
                adminName.trim()
        );

        txtAdminTodayDate.setText(
                getTodayDisplayText()
        );
    }

    private String getTodayDisplayText() {

        SimpleDateFormat dateFormat =
                new SimpleDateFormat(
                        "EEEE, dd/MM/yyyy",
                        VIETNAM_LOCALE
                );

        dateFormat.setTimeZone(VIETNAM_TIME_ZONE);

        String dateText = dateFormat.format(
                new Date()
        );

        if (dateText.isEmpty()) {
            return "";
        }

        return dateText.substring(0, 1)
                .toUpperCase(VIETNAM_LOCALE)
                + dateText.substring(1);
    }

    private String getTodayApiDate() {

        SimpleDateFormat dateFormat =
                new SimpleDateFormat(
                        "yyyy-MM-dd",
                        Locale.US
                );

        dateFormat.setTimeZone(
                VIETNAM_TIME_ZONE
        );

        return dateFormat.format(new Date());
    }

    private void loadDashboard() {

        if (!ensureAdminSession()) {
            return;
        }

        int version = ++loadVersion;

        SessionManager.SessionSnapshot snapshot =
                sessionManager.getSessionSnapshot();

        overviewLoading = true;
        customerCountLoading = true;
        recentBookingsLoading = true;

        overviewError = null;
        customerCountError = null;

        resetDashboardValues();

        updateSummaryState();

        setRecentBookingState(
                RecentBookingState.LOADING,
                null
        );

        updateRefreshState();

        loadOverview(version, snapshot);
        loadCustomerCount(version, snapshot);
        loadRecentBookings(version, snapshot);
    }

    private void resetDashboardValues() {

        txtAdminBookingTodayCount.setText(
                TEXT_NOT_LOADED
        );

        txtAdminBookingPendingCount.setText(
                TEXT_NOT_LOADED
        );

        txtAdminActiveBarberCount.setText(
                TEXT_NOT_LOADED
        );

        txtAdminCustomerCount.setText(
                TEXT_NOT_LOADED
        );

        recentBookingAdapter.setBookings(null);
    }

    private void loadOverview(
            int version,
            SessionManager.SessionSnapshot snapshot
    ) {
        String today = getTodayApiDate();

        AdminDashboardRepository.getAdminDashboard(
                this,
                today,
                today,
                null,
                new AdminDashboardRepository.DashboardCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull AdminDashboardResponse dashboard
                    ) {
                        if (!canHandleResult(version, snapshot)) {
                            return;
                        }

                        overviewLoading = false;
                        overviewError = null;

                        bindOverview(dashboard);

                        updateSummaryState();
                        updateRefreshState();
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canHandleResult(version, snapshot)) {
                            return;
                        }

                        overviewLoading = false;

                        overviewError =
                                "Thống kê tổng quan: " + message;

                        updateSummaryState();
                        updateRefreshState();
                    }
                }
        );
    }

    private void bindOverview(
            @NonNull AdminDashboardResponse dashboard
    ) {
        txtAdminBookingTodayCount.setText(
                formatCount(dashboard.getTotalBookings())
        );

        txtAdminBookingPendingCount.setText(
                formatCount(dashboard.getPendingBookings())
        );

        txtAdminActiveBarberCount.setText(
                formatCount(dashboard.getActiveBarbers())
        );
    }

    private void loadCustomerCount(
            int version,
            SessionManager.SessionSnapshot snapshot
    ) {
        AdminDashboardSupplementRepository.getCustomerCount(
                this,
                new AdminDashboardSupplementRepository.ResultCallback<Integer>() {

                    @Override
                    public void onSuccess(
                            @NonNull Integer count
                    ) {
                        if (!canHandleResult(version, snapshot)) {
                            return;
                        }

                        customerCountLoading = false;
                        customerCountError = null;

                        txtAdminCustomerCount.setText(
                                formatCount(count)
                        );

                        updateSummaryState();
                        updateRefreshState();
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canHandleResult(version, snapshot)) {
                            return;
                        }

                        customerCountLoading = false;

                        customerCountError =
                                "Thống kê khách hàng: " + message;

                        updateSummaryState();
                        updateRefreshState();
                    }
                }
        );
    }

    private void loadRecentBookings(
            int version,
            SessionManager.SessionSnapshot snapshot
    ) {
        AdminDashboardSupplementRepository.getRecentBookings(
                this,
                new AdminDashboardSupplementRepository.ResultCallback<List<BookingResponse>>() {

                    @Override
                    public void onSuccess(
                            @NonNull List<BookingResponse> bookings
                    ) {
                        if (!canHandleResult(version, snapshot)) {
                            return;
                        }

                        recentBookingsLoading = false;

                        recentBookingAdapter.setBookings(
                                bookings
                        );

                        if (bookings.isEmpty()) {
                            setRecentBookingState(
                                    RecentBookingState.EMPTY,
                                    null
                            );

                        } else {
                            setRecentBookingState(
                                    RecentBookingState.LIST,
                                    null
                            );
                        }

                        updateRefreshState();
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canHandleResult(version, snapshot)) {
                            return;
                        }

                        recentBookingsLoading = false;

                        recentBookingAdapter.setBookings(null);

                        setRecentBookingState(
                                RecentBookingState.ERROR,
                                message
                        );

                        updateRefreshState();
                    }
                }
        );
    }

    private void updateSummaryState() {

        boolean loading =
                overviewLoading || customerCountLoading;

        boolean hasError =
                overviewError != null
                        || customerCountError != null;

        progressAdminSummaryLoading.setVisibility(
                loading ? View.VISIBLE : View.GONE
        );

        layoutAdminSummaryError.setVisibility(
                hasError ? View.VISIBLE : View.GONE
        );

        btnAdminSummaryRetry.setVisibility(
                View.VISIBLE
        );

        btnAdminSummaryRetry.setEnabled(
                !loading && !recentBookingsLoading
        );

        if (hasError) {

            StringBuilder error = new StringBuilder();

            if (overviewError != null) {
                error.append(overviewError);
            }

            if (customerCountError != null) {

                if (error.length() > 0) {
                    error.append("\n\n");
                }

                error.append(customerCountError);
            }

            txtAdminSummaryError.setText(
                    error.toString()
            );
        }

        if (loading) {

            txtAdminDashboardDataNote.setText(
                    "Đang tải dữ liệu tổng quan..."
            );

        } else if (hasError) {

            txtAdminDashboardDataNote.setText(
                    "Một số chỉ số chưa thể cập nhật. Vui lòng thử lại."
            );

        } else {

            SimpleDateFormat timeFormat =
                    new SimpleDateFormat(
                            "HH:mm:ss",
                            VIETNAM_LOCALE
                    );

            timeFormat.setTimeZone(
                    VIETNAM_TIME_ZONE
            );

            txtAdminDashboardDataNote.setText(
                    "Cập nhật lúc "
                            + timeFormat.format(new Date())
                            + " • Dữ liệu từ hệ thống"
            );
        }
    }

    private void setRecentBookingState(
            RecentBookingState state,
            String message
    ) {
        recyclerAdminRecentBookings.setVisibility(
                state == RecentBookingState.LIST
                        ? View.VISIBLE
                        : View.GONE
        );

        layoutAdminRecentBookingsLoading.setVisibility(
                state == RecentBookingState.LOADING
                        ? View.VISIBLE
                        : View.GONE
        );

        layoutAdminRecentBookingsEmpty.setVisibility(
                state == RecentBookingState.EMPTY
                        ? View.VISIBLE
                        : View.GONE
        );

        layoutAdminRecentBookingsError.setVisibility(
                state == RecentBookingState.ERROR
                        ? View.VISIBLE
                        : View.GONE
        );

        btnAdminRecentBookingsRetry.setVisibility(
                View.VISIBLE
        );

        if (state == RecentBookingState.ERROR) {

            txtAdminRecentBookingsError.setText(
                    message == null || message.trim().isEmpty()
                            ? "Không thể tải danh sách lịch hẹn."
                            : message
            );
        }
    }

    private void updateRefreshState() {

        boolean loading =
                overviewLoading
                        || customerCountLoading
                        || recentBookingsLoading;

        btnAdminDashboardRefresh.setEnabled(
                !loading
        );

        btnAdminSummaryRetry.setEnabled(
                !loading
        );

        btnAdminRecentBookingsRetry.setEnabled(
                !loading
        );
    }

    private void refreshDashboard() {

        if (!ensureAdminSession()) {
            return;
        }

        setupAdminHeader();

        loadDashboard();
    }

    private void setupListeners() {

        btnAdminDashboardRefresh.setOnClickListener(
                v -> refreshDashboard()
        );

        btnAdminSummaryRetry.setOnClickListener(
                v -> refreshDashboard()
        );

        btnAdminRecentBookingsRetry.setOnClickListener(
                v -> refreshDashboard()
        );

        btnAdminSeeAllBookings.setOnClickListener(
                v -> openBookings()
        );

        findViewById(R.id.cardAdminBranches)
                .setOnClickListener(v -> openBranches());

        findViewById(R.id.cardAdminBarbers)
                .setOnClickListener(v -> openBarbers());

        findViewById(R.id.cardAdminServices)
                .setOnClickListener(v -> openServices());

        findViewById(R.id.cardAdminAssignments)
                .setOnClickListener(v -> openAssignments());

        findViewById(R.id.cardAdminSchedules)
                .setOnClickListener(v -> openSchedules());

        findViewById(R.id.cardAdminBookings)
                .setOnClickListener(v -> openBookings());

        findViewById(R.id.cardAdminCustomers)
                .setOnClickListener(v -> openCustomers());

        findViewById(R.id.cardAdminReviews)
                .setOnClickListener(v -> openReviews());

        findViewById(R.id.cardAdminStatistics)
                .setOnClickListener(v -> openStatistics());

        findViewById(R.id.cardAdminNotifications)
                .setOnClickListener(v -> openNotifications());

        findViewById(R.id.cardAdminProfileSettings)
                .setOnClickListener(v -> openProfile());
    }

    private void setupBottomNavigation() {

        if (adminBottomNav.getMenu().size() == 0) {

            adminBottomNav.inflateMenu(
                    R.menu.menu_admin_bottom
            );
        }

        adminBottomNav.setOnItemSelectedListener(item -> {

            if (!ensureAdminSession()) {
                return false;
            }

            int itemId = item.getItemId();

            if (itemId == R.id.navAdminHome) {

                scrollAdminDashboardContent.smoothScrollTo(
                        0,
                        0
                );

                setupAdminHeader();

                return true;
            }

            if (itemId == R.id.navAdminBranches) {
                openBranches();
                return false;
            }

            if (itemId == R.id.navAdminBookings) {
                openBookings();
                return false;
            }

            if (itemId == R.id.navAdminNotifications) {
                openNotifications();
                return false;
            }

            if (itemId == R.id.navAdminProfile) {
                openProfile();
                return false;
            }

            return false;
        });

        adminBottomNav.setSelectedItemId(
                R.id.navAdminHome
        );
    }

    private void openBranches() {
        openScreen(AdminBranchListActivity.class);
    }

    private void openBarbers() {
        openScreen(AdminBarberListActivity.class);
    }

    private void openServices() {
        openScreen(AdminServiceListActivity.class);
    }

    private void openAssignments() {
        openScreen(AdminBarberServiceAssignmentActivity.class);
    }

    private void openSchedules() {
        openScreen(AdminScheduleActivity.class);
    }

    private void openBookings() {
        openScreen(AdminBookingListActivity.class);
    }

    private void openCustomers() {
        openScreen(AdminCustomerListActivity.class);
    }

    private void openReviews() {
        openScreen(AdminReviewActivity.class);
    }

    private void openStatistics() {
        openScreen(AdminStatisticsActivity.class);
    }

    private void openNotifications() {
        openScreen(AdminNotificationActivity.class);
    }

    private void openProfile() {
        openScreen(AdminProfileActivity.class);
    }

    private void openScreen(Class<?> activityClass) {

        if (!ensureAdminSession()) {
            return;
        }

        startActivity(
                new Intent(this, activityClass)
        );
    }

    private boolean canHandleResult(
            int version,
            SessionManager.SessionSnapshot snapshot
    ) {
        if (version != loadVersion
                || isFinishing()
                || isDestroyed()
                || isRedirectingToLogin) {
            return false;
        }

        if (!ensureAdminSession()) {
            return false;
        }

        return snapshot != null
                && sessionManager.isCurrentSession(
                snapshot
        );
    }

    private String formatCount(int value) {

        return NumberFormat
                .getIntegerInstance(VIETNAM_LOCALE)
                .format(value);
    }

    private boolean hasValidAdminSession() {

        if (sessionManager == null
                || !sessionManager.isAdmin()
                || !sessionManager.hasAuthenticatedSession()) {
            return false;
        }

        String userId =
                sessionManager.getUserId();

        return userId != null
                && !userId.trim().isEmpty();
    }

    private boolean ensureAdminSession() {

        if (hasValidAdminSession()) {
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

        ++loadVersion;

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

    @Override
    protected void onDestroy() {

        ++loadVersion;

        super.onDestroy();
    }
}
