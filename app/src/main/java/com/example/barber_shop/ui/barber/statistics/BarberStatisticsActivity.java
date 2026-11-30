package com.example.barber_shop.ui.barber.statistics;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.RatingBar;
import android.widget.TextView;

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
import com.example.barber_shop.data.model.BarberStatistics;
import com.example.barber_shop.data.remote.dto.response.ReviewResponse;
import com.example.barber_shop.data.repository.BarberStatisticsRemoteRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.chip.ChipGroup;

import java.text.NumberFormat;
import java.util.Locale;

public class BarberStatisticsActivity extends AppCompatActivity {

    private static final String STATE_SELECTED_PERIOD =
            "state_selected_period";

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private static final String NOT_AVAILABLE = "—";

    private SessionManager sessionManager;
    private SessionManager.SessionSnapshot screenSession;

    private ChipGroup chipGroupPeriod;
    private NestedScrollView scrollContent;
    private RatingBar ratingBarAverage;

    private String selectedPeriod =
            BarberStatistics.PERIOD_LAST_30_DAYS;

    private long loadRequestVersion;

    private boolean isScreenActive;
    private boolean isLoading;
    private boolean isRedirectingToLogin;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);
        screenSession = sessionManager.getSessionSnapshot();

        if (!hasValidBarberSession()) {
            openLogin();
            return;
        }

        restoreSavedPeriod(savedInstanceState);

        EdgeToEdge.enable(this);

        setContentView(R.layout.activity_barber_statistics);

        setupWindowInsets();
        initViews();
        restoreSelectedPeriod();
        setupListeners();
        updatePeriodDescription();
        updateActionButtons();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (!ensureBarberSession()) {
            return;
        }

        restoreSelectedPeriod();

        isScreenActive = true;

        loadStatistics();
    }

    @Override
    protected void onPause() {
        isScreenActive = false;

        invalidateRequests();

        super.onPause();
    }

    @Override
    protected void onSaveInstanceState(
            @NonNull Bundle outState
    ) {
        outState.putString(
                STATE_SELECTED_PERIOD,
                selectedPeriod
        );

        super.onSaveInstanceState(outState);
    }

    @Override
    protected void onDestroy() {
        isScreenActive = false;

        invalidateRequests();

        super.onDestroy();
    }

    private void restoreSavedPeriod(
            @Nullable Bundle savedInstanceState
    ) {
        if (savedInstanceState == null) {
            return;
        }

        String restoredPeriod =
                savedInstanceState.getString(
                        STATE_SELECTED_PERIOD
                );

        if (BarberStatistics.isValidPeriod(
                restoredPeriod
        )) {
            selectedPeriod = restoredPeriod;
        }
    }

    private void setupWindowInsets() {
        View root =
                findViewById(R.id.barberStatisticsRoot);

        int initialLeft = root.getPaddingLeft();
        int initialTop = root.getPaddingTop();
        int initialRight = root.getPaddingRight();
        int initialBottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (view, windowInsets) -> {

                    Insets insets = windowInsets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
                                    | WindowInsetsCompat.Type.displayCutout()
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
        chipGroupPeriod =
                findViewById(
                        R.id.chipGroupBarberStatisticsPeriod
                );

        scrollContent =
                findViewById(
                        R.id.scrollBarberStatisticsContent
                );

        ratingBarAverage =
                findViewById(
                        R.id.ratingBarBarberStatisticsAverage
                );

        ratingBarAverage.setIsIndicator(true);
        ratingBarAverage.setSaveEnabled(false);

        chipGroupPeriod.setSingleSelection(true);
        chipGroupPeriod.setSelectionRequired(true);
    }

    private void setupListeners() {
        findViewById(
                R.id.btnBarberStatisticsBack
        ).setOnClickListener(
                view -> finish()
        );

        findViewById(
                R.id.btnBarberStatisticsRefresh
        ).setOnClickListener(
                view -> loadStatistics()
        );

        findViewById(
                R.id.btnBarberStatisticsRetry
        ).setOnClickListener(
                view -> loadStatistics()
        );

        chipGroupPeriod.setOnCheckedStateChangeListener(
                (group, checkedIds) -> {

                    if (!canUpdateScreen()
                            || checkedIds.isEmpty()
                            || !ensureBarberSession()) {
                        return;
                    }

                    String nextPeriod =
                            getPeriodForChip(
                                    checkedIds.get(0)
                            );

                    if (!BarberStatistics.isValidPeriod(
                            nextPeriod
                    )
                            || nextPeriod.equals(
                            selectedPeriod
                    )) {
                        return;
                    }

                    selectedPeriod = nextPeriod;

                    updatePeriodDescription();

                    if (!isLoading) {
                        loadStatistics();
                    }
                }
        );
    }

    private void restoreSelectedPeriod() {
        int chipId;

        switch (selectedPeriod) {

            case BarberStatistics.PERIOD_LAST_7_DAYS:
                chipId =
                        R.id.chipBarberStatistics7Days;
                break;

            case BarberStatistics.PERIOD_THIS_MONTH:
                chipId =
                        R.id.chipBarberStatisticsThisMonth;
                break;

            case BarberStatistics.PERIOD_ALL:
                chipId =
                        R.id.chipBarberStatisticsAll;
                break;

            default:
                selectedPeriod =
                        BarberStatistics.PERIOD_LAST_30_DAYS;

                chipId =
                        R.id.chipBarberStatistics30Days;
                break;
        }

        chipGroupPeriod.check(chipId);
    }

    @Nullable
    private String getPeriodForChip(int chipId) {
        if (chipId == R.id.chipBarberStatistics7Days) {
            return BarberStatistics.PERIOD_LAST_7_DAYS;
        }

        if (chipId == R.id.chipBarberStatistics30Days) {
            return BarberStatistics.PERIOD_LAST_30_DAYS;
        }

        if (chipId == R.id.chipBarberStatisticsThisMonth) {
            return BarberStatistics.PERIOD_THIS_MONTH;
        }

        if (chipId == R.id.chipBarberStatisticsAll) {
            return BarberStatistics.PERIOD_ALL;
        }

        return null;
    }

    private void updatePeriodDescription() {
        try {
            BarberStatisticsRemoteRepository.StatisticsPeriod
                    statisticsPeriod =
                    BarberStatisticsRemoteRepository
                            .resolvePeriod(selectedPeriod);

            setText(
                    R.id.txtBarberStatisticsPeriodDescription,
                    statisticsPeriod.getDescription()
            );

        } catch (IllegalArgumentException exception) {
            setText(
                    R.id.txtBarberStatisticsPeriodDescription,
                    "Khoảng thời gian không hợp lệ."
            );
        }
    }

    private void loadStatistics() {
        if (!canUpdateScreen()
                || isLoading
                || !ensureBarberSession()) {
            return;
        }

        if (!BarberStatistics.isValidPeriod(
                selectedPeriod
        )) {
            showError(
                    "Khoảng thời gian thống kê không hợp lệ."
            );
            return;
        }

        long requestVersion =
                ++loadRequestVersion;

        String requestedPeriod =
                selectedPeriod;

        isLoading = true;

        updatePeriodDescription();
        showLoading();

        BarberStatisticsRemoteRepository.getMyStatistics(
                getApplicationContext(),
                requestedPeriod,
                new BarberStatisticsRemoteRepository
                        .StatisticsCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull BarberStatistics statistics
                    ) {
                        runOnUiThread(() -> {

                            if (!canApplyResult(
                                    requestVersion
                            )) {
                                return;
                            }

                            isLoading = false;

                            if (!requestedPeriod.equals(
                                    selectedPeriod
                            )) {
                                loadStatistics();
                                return;
                            }

                            if (!isValidStatistics(
                                    statistics,
                                    requestedPeriod
                            )) {
                                showError(
                                        "Dữ liệu thống kê trả về "
                                                + "không hợp lệ."
                                );
                                return;
                            }

                            displayStatistics(statistics);

                            showContent();
                        });
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        runOnUiThread(() -> {

                            if (!canApplyResult(
                                    requestVersion
                            )) {
                                return;
                            }

                            isLoading = false;

                            if (!requestedPeriod.equals(
                                    selectedPeriod
                            )) {
                                loadStatistics();
                                return;
                            }

                            showError(message);
                        });
                    }
                }
        );
    }

    private boolean isValidStatistics(
            @Nullable BarberStatistics statistics,
            @NonNull String requestedPeriod
    ) {
        if (statistics == null
                || !statistics.hasDetailedStatistics()
                || !requestedPeriod.equals(
                statistics.getPeriod()
        )) {
            return false;
        }

        if (statistics.hasBarberId()) {
            return ReviewResponse.isValidUuid(
                    statistics.getBarberId()
            );
        }

        return !statistics.hasBookings()
                && !statistics.hasReviews();
    }

    private void displayStatistics(
            @NonNull BarberStatistics statistics
    ) {
        setText(
                R.id.txtBarberStatisticsPeriodDescription,
                statistics.getPeriodDescription()
        );

        bindRevenueStatistics(statistics);
        bindBookingOverview(statistics);
        bindBookingRates(statistics);
        bindBookingDistribution(statistics);
        bindReviewStatistics(statistics);
    }

    private void bindRevenueStatistics(
            @NonNull BarberStatistics statistics
    ) {
        setText(
                R.id.txtBarberStatisticsEstimatedRevenue,
                formatCurrency(
                        statistics.getEstimatedRevenue()
                )
        );
    }

    private void bindBookingOverview(
            @NonNull BarberStatistics statistics
    ) {
        setCount(
                R.id.txtBarberStatisticsTotalBookings,
                statistics.getTotalBookings()
        );

        setCount(
                R.id.txtBarberStatisticsCompletedBookings,
                statistics.getCompletedBookings()
        );

        setCount(
                R.id.txtBarberStatisticsCancelledBookings,
                statistics.getCancelledBookings()
        );

        setCount(
                R.id.txtBarberStatisticsServedCustomers,
                statistics.getServedCustomerCount()
        );

        setVisible(
                R.id.txtBarberStatisticsBookingEmpty,
                !statistics.hasBookings()
        );
    }

    private void bindBookingRates(
            @NonNull BarberStatistics statistics
    ) {
        double completionRate =
                statistics.getCompletionRate();

        double cancellationRate =
                statistics.getCancellationRate();

        setText(
                R.id.txtBarberStatisticsCompletionRate,
                formatPercentage(completionRate)
        );

        setText(
                R.id.txtBarberStatisticsCancellationRate,
                formatPercentage(cancellationRate)
        );

        setProgress(
                R.id.progressBarberStatisticsCompletionRate,
                completionRate
        );

        String completionDescription;

        if (statistics.hasBookings()) {
            completionDescription =
                    formatCount(
                            statistics.getCompletedBookings()
                    )
                            + " trên tổng số "
                            + formatCount(
                            statistics.getTotalBookings()
                    )
                            + " lịch hẹn đã hoàn thành.";

        } else {
            completionDescription =
                    "Chưa có lịch hẹn để tính tỷ lệ hoàn thành.";
        }

        setText(
                R.id.txtBarberStatisticsCompletionDescription,
                completionDescription
        );
    }

    private void bindBookingDistribution(
            @NonNull BarberStatistics statistics
    ) {
        bindDistributionRow(
                R.id.txtBarberStatisticsPendingCount,
                R.id.progressBarberStatisticsPending,
                statistics.getPendingBookings(),
                statistics.getPendingPercentage()
        );

        bindDistributionRow(
                R.id.txtBarberStatisticsConfirmedCount,
                R.id.progressBarberStatisticsConfirmed,
                statistics.getConfirmedBookings(),
                statistics.getConfirmedPercentage()
        );

        bindDistributionRow(
                R.id.txtBarberStatisticsInProgressCount,
                R.id.progressBarberStatisticsInProgress,
                statistics.getInProgressBookings(),
                statistics.getInProgressPercentage()
        );

        bindDistributionRow(
                R.id.txtBarberStatisticsCompletedCount,
                R.id.progressBarberStatisticsCompleted,
                statistics.getCompletedBookings(),
                statistics.getCompletedPercentage()
        );

        bindDistributionRow(
                R.id.txtBarberStatisticsCancelledCount,
                R.id.progressBarberStatisticsCancelled,
                statistics.getCancelledBookings(),
                statistics.getCancelledPercentage()
        );

        setCount(
                R.id.txtBarberStatisticsActiveBookings,
                statistics.getActiveBookings()
        );
    }

    private void bindReviewStatistics(
            @NonNull BarberStatistics statistics
    ) {
        bindAverageRating(statistics);
        bindReviewDistribution(statistics);

        setText(
                R.id.txtBarberStatisticsReviewCount,
                formatCount(
                        statistics.getTotalReviews()
                ) + " lượt đánh giá"
        );

        setCount(
                R.id.txtBarberStatisticsTotalReviews,
                statistics.getTotalReviews()
        );

        setCount(
                R.id.txtBarberStatisticsVisibleReviews,
                statistics.getVisibleReviews()
        );

        setCount(
                R.id.txtBarberStatisticsHiddenReviews,
                statistics.getHiddenReviews()
        );
    }

    private void bindAverageRating(
            @NonNull BarberStatistics statistics
    ) {
        if (statistics.hasVisibleReviews()) {

            double averageRating =
                    statistics.getAverageBarberRating();

            setText(
                    R.id.txtBarberStatisticsAverageRating,
                    String.format(
                            VIETNAM_LOCALE,
                            "%.2f/5",
                            averageRating
                    )
            );

            ratingBarAverage.setRating(
                    (float) averageRating
            );

            setVisible(
                    R.id.txtBarberStatisticsReviewEmpty,
                    false
            );

        } else {

            setText(
                    R.id.txtBarberStatisticsAverageRating,
                    NOT_AVAILABLE
            );

            ratingBarAverage.setRating(0f);

            String emptyMessage;

            if (statistics.hasReviews()) {
                emptyMessage =
                        "Hiện không có đánh giá công khai "
                                + "để tính điểm trung bình.";

            } else {
                emptyMessage =
                        "Bạn chưa nhận được đánh giá từ khách hàng.";
            }

            setText(
                    R.id.txtBarberStatisticsReviewEmpty,
                    emptyMessage
            );

            setVisible(
                    R.id.txtBarberStatisticsReviewEmpty,
                    true
            );
        }
    }

    private void bindReviewDistribution(
            @NonNull BarberStatistics statistics
    ) {
        bindDistributionRow(
                R.id.txtBarberStatisticsFiveStarCount,
                R.id.progressBarberStatisticsFiveStar,
                statistics.getFiveStarCount(),
                statistics.getRatingPercentage(5)
        );

        bindDistributionRow(
                R.id.txtBarberStatisticsFourStarCount,
                R.id.progressBarberStatisticsFourStar,
                statistics.getFourStarCount(),
                statistics.getRatingPercentage(4)
        );

        bindDistributionRow(
                R.id.txtBarberStatisticsThreeStarCount,
                R.id.progressBarberStatisticsThreeStar,
                statistics.getThreeStarCount(),
                statistics.getRatingPercentage(3)
        );

        bindDistributionRow(
                R.id.txtBarberStatisticsTwoStarCount,
                R.id.progressBarberStatisticsTwoStar,
                statistics.getTwoStarCount(),
                statistics.getRatingPercentage(2)
        );

        bindDistributionRow(
                R.id.txtBarberStatisticsOneStarCount,
                R.id.progressBarberStatisticsOneStar,
                statistics.getOneStarCount(),
                statistics.getRatingPercentage(1)
        );
    }

    private void bindDistributionRow(
            int countViewId,
            int progressViewId,
            int count,
            double percentage
    ) {
        setCount(countViewId, count);

        setProgress(
                progressViewId,
                percentage
        );
    }

    private void showLoading() {
        setVisible(
                R.id.scrollBarberStatisticsContent,
                false
        );

        setVisible(
                R.id.layoutBarberStatisticsError,
                false
        );

        setVisible(
                R.id.layoutBarberStatisticsLoading,
                true
        );

        updateActionButtons();
    }

    private void showContent() {
        setVisible(
                R.id.layoutBarberStatisticsLoading,
                false
        );

        setVisible(
                R.id.layoutBarberStatisticsError,
                false
        );

        setVisible(
                R.id.scrollBarberStatisticsContent,
                true
        );

        updateActionButtons();
    }

    private void showError(
            @Nullable String message
    ) {
        invalidateRequests();

        setVisible(
                R.id.scrollBarberStatisticsContent,
                false
        );

        setVisible(
                R.id.layoutBarberStatisticsLoading,
                false
        );

        setVisible(
                R.id.layoutBarberStatisticsError,
                true
        );

        setText(
                R.id.txtBarberStatisticsError,
                safeMessage(
                        message,
                        "Không thể tải thống kê. Vui lòng thử lại."
                )
        );

        updateActionButtons();
    }

    private void updateActionButtons() {
        boolean canRequest =
                canUpdateScreen()
                        && !isLoading;

        findViewById(
                R.id.btnBarberStatisticsRefresh
        ).setEnabled(canRequest);

        findViewById(
                R.id.btnBarberStatisticsRetry
        ).setEnabled(canRequest);

        boolean canSelectPeriod =
                canUpdateScreen();

        findViewById(
                R.id.chipBarberStatistics7Days
        ).setEnabled(canSelectPeriod);

        findViewById(
                R.id.chipBarberStatistics30Days
        ).setEnabled(canSelectPeriod);

        findViewById(
                R.id.chipBarberStatisticsThisMonth
        ).setEnabled(canSelectPeriod);

        findViewById(
                R.id.chipBarberStatisticsAll
        ).setEnabled(canSelectPeriod);
    }

    private boolean canApplyResult(
            long expectedRequestVersion
    ) {
        return expectedRequestVersion
                == loadRequestVersion
                && isLoading
                && canUpdateScreen()
                && ensureBarberSession();
    }

    private boolean canUpdateScreen() {
        return isScreenActive
                && !isFinishing()
                && !isDestroyed()
                && !isRedirectingToLogin;
    }

    private void invalidateRequests() {
        loadRequestVersion++;

        isLoading = false;
    }

    private boolean hasValidBarberSession() {
        if (sessionManager == null
                || screenSession == null
                || isFinishing()
                || isDestroyed()
                || isRedirectingToLogin) {
            return false;
        }

        SessionManager.SessionSnapshot currentSnapshot =
                sessionManager.getSessionSnapshot();

        return currentSnapshot != null
                && currentSnapshot.isAuthenticated()
                && SessionManager.ROLE_BARBER.equals(
                currentSnapshot.getUserRole()
        )
                && ReviewResponse.isValidUuid(
                currentSnapshot.getUserId()
        )
                && sessionManager.isCurrentSession(
                screenSession
        );
    }

    private boolean ensureBarberSession() {
        if (isFinishing()
                || isDestroyed()
                || isRedirectingToLogin) {
            return false;
        }

        if (hasValidBarberSession()) {
            return true;
        }

        openLogin();

        return false;
    }

    private void openLogin() {
        if (isFinishing()
                || isDestroyed()
                || isRedirectingToLogin) {
            return;
        }

        isRedirectingToLogin = true;
        isScreenActive = false;

        invalidateRequests();

        if (scrollContent != null) {
            scrollContent.setVisibility(View.GONE);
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

    @NonNull
    private String formatCount(int count) {
        return NumberFormat.getIntegerInstance(
                VIETNAM_LOCALE
        ).format(count);
    }

    @NonNull
    private String formatCurrency(long amount) {
        return NumberFormat.getIntegerInstance(
                VIETNAM_LOCALE
        ).format(amount) + " đ";
    }

    @NonNull
    private String formatPercentage(
            double percentage
    ) {
        return String.format(
                VIETNAM_LOCALE,
                "%.2f%%",
                percentage
        );
    }

    @NonNull
    private String safeMessage(
            @Nullable String message,
            @NonNull String fallback
    ) {
        if (message == null
                || message.trim().isEmpty()) {
            return fallback;
        }

        return message.trim();
    }

    private void setCount(
            int viewId,
            int count
    ) {
        setText(
                viewId,
                formatCount(count)
        );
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

    private void setProgress(
            int viewId,
            double percentage
    ) {
        ProgressBar progressBar =
                findViewById(viewId);

        int progress =
                (int) Math.round(percentage);

        progressBar.setMax(100);

        progressBar.setProgress(
                Math.max(
                        0,
                        Math.min(100, progress)
                )
        );
    }
}