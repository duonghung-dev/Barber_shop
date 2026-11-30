
package com.example.barber_shop.ui.admin.dashboard;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.NestedScrollView;
import androidx.recyclerview.widget.RecyclerView;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.ui.admin.branch.AdminBranchListActivity;
import com.example.barber_shop.ui.admin.barber.AdminBarberListActivity;
import com.example.barber_shop.ui.admin.booking.AdminBookingListActivity;
import com.example.barber_shop.ui.admin.customer.AdminCustomerListActivity;
import com.example.barber_shop.ui.admin.notification.AdminNotificationActivity;
import com.example.barber_shop.ui.admin.profile.AdminProfileActivity;
import com.example.barber_shop.ui.admin.review.AdminReviewActivity;
import com.example.barber_shop.ui.admin.statistics.AdminStatisticsActivity;
import com.example.barber_shop.ui.admin.service.AdminBarberServiceAssignmentActivity;
import com.example.barber_shop.ui.admin.service.AdminServiceListActivity;
import com.example.barber_shop.ui.admin.schedule.AdminScheduleActivity;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.bottomnavigation.BottomNavigationView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class AdminMainActivity extends AppCompatActivity {

    private static final String TEXT_NOT_LOADED = "—";

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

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

    private View cardAdminBranches;
    private View cardAdminBarbers;
    private View cardAdminServices;
    private View cardAdminAssignments;
    private View cardAdminSchedules;
    private View cardAdminBookings;
    private View cardAdminCustomers;
    private View cardAdminReviews;

    private View cardAdminStatistics;
    private View cardAdminNotifications;
    private View cardAdminProfileSettings;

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

    private SessionManager sessionManager;

    private boolean isRedirectingToLogin = false;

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
        setupListeners();
        setupBottomNavigation();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (isFinishing() || isRedirectingToLogin) {
            return;
        }

        if (!hasValidAdminSession()) {
            openLogin();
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

        cardAdminBranches = findViewById(
                R.id.cardAdminBranches
        );

        cardAdminBarbers = findViewById(
                R.id.cardAdminBarbers
        );

        cardAdminServices = findViewById(
                R.id.cardAdminServices
        );

        cardAdminAssignments = findViewById(
                R.id.cardAdminAssignments
        );

        cardAdminSchedules = findViewById(
                R.id.cardAdminSchedules
        );

        cardAdminBookings = findViewById(
                R.id.cardAdminBookings
        );

        cardAdminCustomers = findViewById(
                R.id.cardAdminCustomers
        );

        cardAdminReviews = findViewById(
                R.id.cardAdminReviews
        );

        cardAdminStatistics = findViewById(
                R.id.cardAdminStatistics
        );

        cardAdminNotifications = findViewById(
                R.id.cardAdminNotifications
        );

        cardAdminProfileSettings = findViewById(
                R.id.cardAdminProfileSettings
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

    private void loadDashboard() {
        if (!ensureAdminSession()) {
            return;
        }

        showDashboardPendingData();
        showDashboardContent();
    }

    private void showDashboardPendingData() {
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

        txtAdminDashboardDataNote.setText(
                "Các chỉ số tổng quan chưa được kết nối "
                        + "với nguồn dữ liệu quản trị."
        );

        progressAdminSummaryLoading.setVisibility(
                View.GONE
        );

        layoutAdminSummaryError.setVisibility(
                View.VISIBLE
        );

        txtAdminSummaryError.setText(
                "Chưa kết nối nguồn dữ liệu thống kê Admin."
        );

        btnAdminSummaryRetry.setVisibility(
                View.GONE
        );

        showRecentBookingsUnavailable();
    }

    private void showRecentBookingsUnavailable() {
        recyclerAdminRecentBookings.setVisibility(
                View.GONE
        );

        layoutAdminRecentBookingsLoading.setVisibility(
                View.GONE
        );

        layoutAdminRecentBookingsEmpty.setVisibility(
                View.GONE
        );

        layoutAdminRecentBookingsError.setVisibility(
                View.VISIBLE
        );

        txtAdminRecentBookingsError.setText(
                "Danh sách Booking gần đây sẽ được hiển thị "
                        + "sau khi kết nối nguồn dữ liệu Admin."
        );

        btnAdminRecentBookingsRetry.setVisibility(
                View.GONE
        );
    }

    private void showDashboardContent() {
        scrollAdminDashboardContent.setVisibility(
                View.VISIBLE
        );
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

        cardAdminBranches.setOnClickListener(
                v -> openBranches()
        );

        cardAdminBarbers.setOnClickListener(
                v -> openBarbers()
        );

        cardAdminServices.setOnClickListener(
                v -> openServices()
        );

        cardAdminAssignments.setOnClickListener(
                v -> openAssignments()
        );

        cardAdminSchedules.setOnClickListener(
                v -> openSchedules()
        );

        cardAdminBookings.setOnClickListener(
                v -> openBookings()
        );

        cardAdminCustomers.setOnClickListener(
                v -> openCustomers()
        );

        cardAdminReviews.setOnClickListener(
                v -> openReviews()
        );

        cardAdminStatistics.setOnClickListener(
                v -> openStatistics()
        );

        cardAdminNotifications.setOnClickListener(
                v -> openNotifications()
        );

        cardAdminProfileSettings.setOnClickListener(
                v -> openProfile()
        );

        btnAdminSeeAllBookings.setOnClickListener(
                v -> openBookings()
        );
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

    private void refreshDashboard() {
        if (!ensureAdminSession()) {
            return;
        }

        setupAdminHeader();
        loadDashboard();

        Toast.makeText(
                this,
                "Dữ liệu Dashboard Admin chưa được kết nối.",
                Toast.LENGTH_SHORT
        ).show();
    }

    private void openBranches() {
        if (!ensureAdminSession()) {
            return;
        }

        Intent intent = new Intent(
                AdminMainActivity.this,
                AdminBranchListActivity.class
        );

        startActivity(intent);
    }

    private void openBarbers() {
        if (!ensureAdminSession()) {
            return;
        }

        Intent intent = new Intent(
                AdminMainActivity.this,
                AdminBarberListActivity.class
        );

        startActivity(intent);
    }

    private void openServices() {
        if (!ensureAdminSession()) {
            return;
        }

        Intent intent = new Intent(
                AdminMainActivity.this,
                AdminServiceListActivity.class
        );

        startActivity(intent);
    }

    private void openAssignments() {
        if (!ensureAdminSession()) {
            return;
        }

        Intent intent = new Intent(
                AdminMainActivity.this,
                AdminBarberServiceAssignmentActivity.class
        );

        startActivity(intent);
    }

    private void openSchedules() {
        if (!ensureAdminSession()) {
            return;
        }

        Intent intent = new Intent(
                AdminMainActivity.this,
                AdminScheduleActivity.class
        );

        startActivity(intent);
    }

    private void openBookings() {
        if (!ensureAdminSession()) {
            return;
        }

        Intent intent = new Intent(
                AdminMainActivity.this,
                AdminBookingListActivity.class
        );

        startActivity(intent);
    }

    private void openCustomers() {
        if (!ensureAdminSession()) {
            return;
        }

        Intent intent = new Intent(
                AdminMainActivity.this,
                AdminCustomerListActivity.class
        );

        startActivity(intent);
    }

    private void openReviews() {
        if (!ensureAdminSession()) {
            return;
        }

        Intent intent = new Intent(
                AdminMainActivity.this,
                AdminReviewActivity.class
        );

        startActivity(intent);
    }

    private void openStatistics() {
        if (!ensureAdminSession()) {
            return;
        }

        Intent intent = new Intent(
                AdminMainActivity.this,
                AdminStatisticsActivity.class
        );

        startActivity(intent);
    }

    private void openNotifications() {
        if (!ensureAdminSession()) {
            return;
        }

        Intent intent = new Intent(
                AdminMainActivity.this,
                AdminNotificationActivity.class
        );

        startActivity(intent);
    }

    private void openProfile() {
        if (!ensureAdminSession()) {
            return;
        }

        Intent intent = new Intent(
                AdminMainActivity.this,
                AdminProfileActivity.class
        );

        startActivity(intent);
    }

    private void openPendingScreen(String screenName) {
        if (!ensureAdminSession()) {
            return;
        }

        Toast.makeText(
                this,
                screenName
                        + " sẽ được triển khai ở giai đoạn tiếp theo.",
                Toast.LENGTH_SHORT
        ).show();
    }

    private boolean hasValidAdminSession() {
        if (sessionManager == null
                || !sessionManager.isAdmin()) {
            return false;
        }

        String userId = sessionManager.getUserId();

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

        Intent intent = new Intent(
                AdminMainActivity.this,
                LoginActivity.class
        );

        intent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);
        finish();
    }
}
