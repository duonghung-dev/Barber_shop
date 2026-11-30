package com.example.barber_shop.ui.barber.review;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ProgressBar;
import android.widget.RatingBar;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.NestedScrollView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.dto.response.ReviewResponse;
import com.example.barber_shop.data.repository.BarberReviewRemoteRepository;
import com.example.barber_shop.data.repository.BarberReviewRemoteRepository.BarberReviewsData;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.AppBarLayout;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public class BarberReviewActivity extends AppCompatActivity {

    private static final String STATE_SELECTED_FILTER =
            "state_selected_filter";

    private static final String STATE_SELECTED_STATUS =
            "state_selected_status";

    private static final String STATE_SESSION_GENERATION =
            "state_session_generation";

    private static final String STATE_SESSION_USER_ID =
            "state_session_user_id";

    private static final int FILTER_ALL = 0;

    private static final int FILTER_LOW_STAR = -1;

    private static final String STATUS_ALL = "ALL";

    private static final String NOT_AVAILABLE = "—";

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private static final int[] RATING_CHIP_IDS = {
            R.id.chipBarberReviewAll,
            R.id.chipBarberReviewFiveStar,
            R.id.chipBarberReviewFourStar,
            R.id.chipBarberReviewThreeStar,
            R.id.chipBarberReviewTwoStar,
            R.id.chipBarberReviewOneStar,
            R.id.chipBarberReviewLowStar
    };

    private static final int[] STATUS_CHIP_IDS = {
            R.id.chipBarberReviewStatusAll,
            R.id.chipBarberReviewStatusVisible,
            R.id.chipBarberReviewStatusHidden
    };

    private static final int[] RATING_COUNT_IDS = {
            0,
            R.id.txtBarberReviewOneStarCount,
            R.id.txtBarberReviewTwoStarCount,
            R.id.txtBarberReviewThreeStarCount,
            R.id.txtBarberReviewFourStarCount,
            R.id.txtBarberReviewFiveStarCount
    };

    private static final int[] RATING_PROGRESS_IDS = {
            0,
            R.id.progressBarBarberReviewOneStar,
            R.id.progressBarBarberReviewTwoStar,
            R.id.progressBarBarberReviewThreeStar,
            R.id.progressBarBarberReviewFourStar,
            R.id.progressBarBarberReviewFiveStar
    };

    private SessionManager sessionManager;

    private SessionManager.SessionSnapshot screenSession;

    private AppBarLayout appBarReview;

    private ChipGroup chipGroupRating;

    private ChipGroup chipGroupStatus;

    private RatingBar ratingBarAverage;

    private RecyclerView recyclerReviews;

    private NestedScrollView emptyScrollView;

    private BarberReviewAdapter reviewAdapter;

    private BarberReviewsData reviewsData;

    private int selectedRating = FILTER_ALL;

    private String selectedStatus = STATUS_ALL;

    private long loadRequestVersion;

    private long listRenderVersion;

    private boolean isLoading = true;

    private boolean isScreenActive;

    private boolean isRestoringFilters;

    private boolean isOpeningDetail;

    private boolean isRedirectingToLogin;

    private String loadError;

    @Override
    protected void onCreate(
            Bundle savedInstanceState
    ) {
        super.onCreate(savedInstanceState);

        sessionManager =
                new SessionManager(this);

        screenSession =
                sessionManager.getSessionSnapshot();

        if (!hasValidBarberSession()) {

            openLogin();

            return;
        }

        restoreScreenState(savedInstanceState);

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_barber_review
        );

        setupWindowInsets();

        initViews();

        setupEmptyScrollView();

        setupRecyclerView();

        setupChipStyles();

        restoreSelectedFilters();

        setupListeners();

        renderScreen();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (!ensureBarberSession()) {
            return;
        }

        isScreenActive = true;

        isOpeningDetail = false;

        loadReviews();
    }

    @Override
    protected void onPause() {

        isScreenActive = false;

        loadRequestVersion++;

        listRenderVersion++;

        isLoading = false;

        super.onPause();
    }

    @Override
    protected void onSaveInstanceState(
            @NonNull Bundle outState
    ) {
        if (screenSession != null) {

            outState.putString(
                    STATE_SESSION_GENERATION,
                    screenSession.getGeneration()
            );

            outState.putString(
                    STATE_SESSION_USER_ID,
                    screenSession.getUserId()
            );

            outState.putInt(
                    STATE_SELECTED_FILTER,
                    selectedRating
            );

            outState.putString(
                    STATE_SELECTED_STATUS,
                    selectedStatus
            );
        }

        super.onSaveInstanceState(outState);
    }

    @Override
    protected void onDestroy() {

        isScreenActive = false;

        loadRequestVersion++;

        listRenderVersion++;

        reviewsData = null;

        if (recyclerReviews != null) {

            recyclerReviews.setAdapter(null);
        }

        reviewAdapter = null;

        super.onDestroy();
    }

    private void restoreScreenState(
            @Nullable Bundle savedInstanceState
    ) {
        if (savedInstanceState == null
                || screenSession == null) {

            return;
        }

        boolean sameSession =
                Objects.equals(
                        screenSession.getGeneration(),
                        savedInstanceState.getString(
                                STATE_SESSION_GENERATION
                        )
                )
                        && Objects.equals(
                        screenSession.getUserId(),
                        savedInstanceState.getString(
                                STATE_SESSION_USER_ID
                        )
                );

        if (!sameSession) {
            return;
        }

        int restoredRating =
                savedInstanceState.getInt(
                        STATE_SELECTED_FILTER,
                        FILTER_ALL
                );

        if (restoredRating == FILTER_ALL
                || restoredRating == FILTER_LOW_STAR
                || (restoredRating >= ReviewResponse.MIN_RATING
                && restoredRating <= ReviewResponse.MAX_RATING)) {

            selectedRating = restoredRating;
        }

        String restoredStatus =
                savedInstanceState.getString(
                        STATE_SELECTED_STATUS,
                        STATUS_ALL
                );

        if (STATUS_ALL.equals(restoredStatus)
                || ReviewResponse.isValidStatus(
                restoredStatus
        )) {

            selectedStatus = restoredStatus;
        }
    }

    private void setupWindowInsets() {

        View root =
                findViewById(
                        R.id.barberReviewRoot
                );

        int initialLeft =
                root.getPaddingLeft();

        int initialTop =
                root.getPaddingTop();

        int initialRight =
                root.getPaddingRight();

        int initialBottom =
                root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (view, windowInsets) -> {

                    Insets insets =
                            windowInsets.getInsets(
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

        appBarReview =
                findViewById(
                        R.id.appBarBarberReview
                );

        chipGroupRating =
                findViewById(
                        R.id.chipGroupBarberReviewRating
                );

        chipGroupStatus =
                findViewById(
                        R.id.chipGroupBarberReviewStatus
                );

        ratingBarAverage =
                findViewById(
                        R.id.ratingBarBarberReviewAverage
                );

        recyclerReviews =
                findViewById(
                        R.id.recyclerBarberReviews
                );

        chipGroupRating.setSaveEnabled(false);

        chipGroupStatus.setSaveEnabled(false);

        recyclerReviews.setSaveEnabled(false);

        ratingBarAverage.setSaveEnabled(false);

        ratingBarAverage.setIsIndicator(true);
    }

    private void setupEmptyScrollView() {

        View emptyView =
                findViewById(
                        R.id.layoutBarberReviewEmpty
                );

        ViewGroup parent =
                (ViewGroup) emptyView.getParent();

        int originalIndex =
                parent.indexOfChild(emptyView);

        parent.removeView(emptyView);

        emptyScrollView =
                new NestedScrollView(this);

        emptyScrollView.setFillViewport(true);

        emptyScrollView.setNestedScrollingEnabled(true);

        emptyScrollView.setVerticalScrollBarEnabled(false);

        emptyScrollView.setVisibility(View.GONE);

        emptyScrollView.addView(
                emptyView,
                new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                )
        );

        parent.addView(
                emptyScrollView,
                originalIndex,
                new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                )
        );

        emptyView.setVisibility(View.VISIBLE);
    }

    private void setupRecyclerView() {

        reviewAdapter =
                new BarberReviewAdapter(
                        this::onReviewClicked
                );

        recyclerReviews.setLayoutManager(
                new LinearLayoutManager(this)
        );

        recyclerReviews.setHasFixedSize(false);

        recyclerReviews.setNestedScrollingEnabled(true);

        recyclerReviews.setAdapter(
                reviewAdapter
        );
    }

    private void setupChipStyles() {

        for (int chipId : RATING_CHIP_IDS) {

            configureFilterChip(chipId);
        }

        for (int chipId : STATUS_CHIP_IDS) {

            configureFilterChip(chipId);
        }
    }

    private void configureFilterChip(
            int chipId
    ) {
        Chip chip =
                findViewById(chipId);

        int[][] states = {
                new int[]{
                        -android.R.attr.state_enabled
                },
                new int[]{
                        android.R.attr.state_checked
                },
                new int[]{}
        };

        int[] backgroundColors = {
                color(R.color.border_default),
                color(R.color.primary),
                color(R.color.primary_light)
        };

        int[] textColors = {
                color(R.color.text_secondary),
                color(R.color.white),
                color(R.color.primary_dark)
        };

        chip.setChipBackgroundColor(
                new ColorStateList(
                        states,
                        backgroundColors
                )
        );

        chip.setTextColor(
                new ColorStateList(
                        states,
                        textColors
                )
        );

        chip.setCheckedIconVisible(false);

        chip.setSaveEnabled(false);
    }

    private void restoreSelectedFilters() {

        isRestoringFilters = true;

        chipGroupRating.check(
                getRatingChipId(
                        selectedRating
                )
        );

        chipGroupStatus.check(
                getStatusChipId(
                        selectedStatus
                )
        );

        isRestoringFilters = false;
    }

    private void setupListeners() {

        findViewById(
                R.id.btnBarberReviewBack
        ).setOnClickListener(
                view -> finish()
        );

        findViewById(
                R.id.btnBarberReviewRefresh
        ).setOnClickListener(
                view -> refreshReviews()
        );

        findViewById(
                R.id.btnBarberReviewRetry
        ).setOnClickListener(
                view -> refreshReviews()
        );

        findViewById(
                R.id.btnBarberReviewClearFilters
        ).setOnClickListener(
                view -> clearFilters()
        );

        chipGroupRating.setOnCheckedStateChangeListener(
                (group, checkedIds) -> {

                    if (isRestoringFilters
                            || checkedIds.isEmpty()
                            || !canApplyFilter()) {

                        return;
                    }

                    selectedRating =
                            getRatingFromChipId(
                                    checkedIds.get(0)
                            );

                    updateFilterControls();

                    renderReviewList(true);
                }
        );

        chipGroupStatus.setOnCheckedStateChangeListener(
                (group, checkedIds) -> {

                    if (isRestoringFilters
                            || checkedIds.isEmpty()
                            || !canApplyFilter()) {

                        return;
                    }

                    selectedStatus =
                            getStatusFromChipId(
                                    checkedIds.get(0)
                            );

                    updateFilterControls();

                    renderReviewList(true);
                }
        );
    }

    private void refreshReviews() {

        if (!isScreenActive
                || isLoading
                || !ensureBarberSession()) {

            return;
        }

        loadReviews();
    }

    private void loadReviews() {

        if (!isScreenActive
                || !ensureBarberSession()) {

            return;
        }

        long currentRequestVersion =
                ++loadRequestVersion;

        listRenderVersion++;

        isLoading = true;

        isOpeningDetail = false;

        loadError = null;

        reviewsData = null;

        appBarReview.setExpanded(
                true,
                false
        );

        renderScreen();

        BarberReviewRemoteRepository.getMyReviewsData(
                this,
                new BarberReviewRemoteRepository
                        .ResultCallback<BarberReviewsData>() {

                    @Override
                    public void onSuccess(
                            @NonNull BarberReviewsData data
                    ) {
                        runOnUiThread(() -> {

                            if (!canApplyLoadResult(
                                    currentRequestVersion
                            )) {

                                return;
                            }

                            reviewsData = data;

                            isLoading = false;

                            loadError = null;

                            renderScreen();
                        });
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        runOnUiThread(() -> {

                            if (!canApplyLoadResult(
                                    currentRequestVersion
                            )) {

                                return;
                            }

                            reviewsData = null;

                            isLoading = false;

                            loadError =
                                    safeMessage(
                                            message,
                                            "Không thể tải dữ liệu đánh giá. "
                                                    + "Vui lòng thử lại."
                                    );

                            renderScreen();
                        });
                    }
                }
        );
    }

    private boolean canApplyLoadResult(
            long expectedVersion
    ) {
        return expectedVersion == loadRequestVersion
                && isScreenActive
                && !isFinishing()
                && !isDestroyed()
                && !isRedirectingToLogin
                && ensureBarberSession();
    }

    private void renderScreen() {

        boolean hasData =
                reviewsData != null
                        && !isLoading
                        && loadError == null;

        setVisible(
                R.id.appBarBarberReview,
                hasData
        );

        setVisible(
                R.id.layoutBarberReviewHeader,
                hasData
        );

        setVisible(
                R.id.layoutBarberReviewLoading,
                isLoading
        );

        setVisible(
                R.id.layoutBarberReviewError,
                !isLoading && loadError != null
        );

        setEnabled(
                R.id.btnBarberReviewRefresh,
                !isLoading && !isOpeningDetail
        );

        setEnabled(
                R.id.btnBarberReviewRetry,
                !isLoading
        );

        if (loadError != null) {

            setText(
                    R.id.txtBarberReviewError,
                    loadError
            );
        }

        updateFilterControls();

        renderSummary();

        if (hasData) {

            renderReviewList(false);

        } else {

            clearReviewList();
        }
    }

    private void renderSummary() {

        if (reviewsData == null
                || isLoading
                || loadError != null) {

            resetSummary();

            return;
        }

        setText(
                R.id.txtBarberReviewTotalCount,
                String.valueOf(
                        reviewsData.getTotalCount()
                )
        );

        setText(
                R.id.txtBarberReviewVisibleCount,
                String.valueOf(
                        reviewsData.getVisibleCount()
                )
        );

        setText(
                R.id.txtBarberReviewHiddenCount,
                String.valueOf(
                        reviewsData.getHiddenCount()
                )
        );

        if (reviewsData.hasVisibleReviews()) {

            double averageRating =
                    reviewsData.getAverageRating();

            setText(
                    R.id.txtBarberReviewAverageRating,
                    String.format(
                            VIETNAM_LOCALE,
                            "%.2f",
                            averageRating
                    )
            );

            setText(
                    R.id.txtBarberReviewAverageHint,
                    "Điểm công khai / 5"
            );

            ratingBarAverage.setRating(
                    (float) averageRating
            );

        } else {

            setText(
                    R.id.txtBarberReviewAverageRating,
                    NOT_AVAILABLE
            );

            setText(
                    R.id.txtBarberReviewAverageHint,
                    "Chưa có đánh giá công khai"
            );

            ratingBarAverage.setRating(0f);
        }

        for (
                int rating = ReviewResponse.MIN_RATING;
                rating <= ReviewResponse.MAX_RATING;
                rating++
        ) {
            renderRatingDistribution(
                    rating,
                    reviewsData.getRatingCount(
                            rating
                    ),
                    reviewsData.getRatingPercentage(
                            rating
                    )
            );
        }
    }

    private void resetSummary() {

        setText(
                R.id.txtBarberReviewAverageRating,
                NOT_AVAILABLE
        );

        setText(
                R.id.txtBarberReviewTotalCount,
                NOT_AVAILABLE
        );

        setText(
                R.id.txtBarberReviewVisibleCount,
                NOT_AVAILABLE
        );

        setText(
                R.id.txtBarberReviewHiddenCount,
                NOT_AVAILABLE
        );

        setText(
                R.id.txtBarberReviewAverageHint,
                "Điểm công khai / 5"
        );

        ratingBarAverage.setRating(0f);

        for (
                int rating = ReviewResponse.MIN_RATING;
                rating <= ReviewResponse.MAX_RATING;
                rating++
        ) {
            setText(
                    RATING_COUNT_IDS[rating],
                    NOT_AVAILABLE
            );

            ProgressBar progressBar =
                    findViewById(
                            RATING_PROGRESS_IDS[rating]
                    );

            progressBar.setProgress(0);
        }
    }

    private void renderRatingDistribution(
            int rating,
            int count,
            double percentage
    ) {
        setText(
                RATING_COUNT_IDS[rating],
                String.valueOf(count)
        );

        ProgressBar progressBar =
                findViewById(
                        RATING_PROGRESS_IDS[rating]
                );

        int progress =
                (int) Math.round(percentage);

        progressBar.setMax(100);

        progressBar.setProgress(
                Math.max(
                        0,
                        Math.min(
                                100,
                                progress
                        )
                )
        );

        progressBar.setContentDescription(
                String.format(
                        VIETNAM_LOCALE,
                        "%d sao: %d đánh giá công khai, %.1f phần trăm",
                        rating,
                        count,
                        percentage
                )
        );
    }

    private void updateFilterControls() {

        boolean enabled =
                reviewsData != null
                        && !isLoading
                        && loadError == null
                        && !isOpeningDetail;

        for (int chipId : RATING_CHIP_IDS) {

            setEnabled(
                    chipId,
                    enabled
            );
        }

        for (int chipId : STATUS_CHIP_IDS) {

            setEnabled(
                    chipId,
                    enabled
            );
        }

        setEnabled(
                R.id.btnBarberReviewClearFilters,
                enabled && hasActiveFilters()
        );
    }

    private boolean canApplyFilter() {

        return isScreenActive
                && !isLoading
                && !isOpeningDetail
                && reviewsData != null
                && loadError == null
                && ensureBarberSession();
    }

    private boolean hasActiveFilters() {

        return selectedRating != FILTER_ALL
                || !STATUS_ALL.equals(
                selectedStatus
        );
    }

    private void clearFilters() {

        if (!canApplyFilter()) {
            return;
        }

        selectedRating =
                FILTER_ALL;

        selectedStatus =
                STATUS_ALL;

        restoreSelectedFilters();

        updateFilterControls();

        renderReviewList(true);
    }

    @NonNull
    private List<ReviewResponse> getFilteredReviews() {

        List<ReviewResponse> result =
                new ArrayList<>();

        if (reviewsData == null) {

            return result;
        }

        for (ReviewResponse review
                : reviewsData.getReviews()) {

            if (matchesSelectedFilters(review)) {

                result.add(review);
            }
        }

        return result;
    }

    private boolean matchesSelectedFilters(
            @NonNull ReviewResponse review
    ) {
        boolean matchesRating;

        if (selectedRating == FILTER_ALL) {

            matchesRating = true;

        } else if (selectedRating == FILTER_LOW_STAR) {

            matchesRating =
                    review.isLowRating();

        } else {

            matchesRating =
                    review.matchesRating(
                            selectedRating
                    );
        }

        boolean matchesStatus =
                STATUS_ALL.equals(
                        selectedStatus
                ) || review.matchesStatus(
                        selectedStatus
                );

        return matchesRating
                && matchesStatus;
    }

    private void renderReviewList(
            boolean resetScroll
    ) {
        if (reviewsData == null
                || isLoading
                || loadError != null
                || reviewAdapter == null) {

            clearReviewList();

            return;
        }

        long currentRenderVersion =
                ++listRenderVersion;

        List<ReviewResponse> filteredReviews =
                getFilteredReviews();

        setText(
                R.id.txtBarberReviewResultCount,
                filteredReviews.size()
                        + " đánh giá"
        );

        if (filteredReviews.isEmpty()) {

            recyclerReviews.setVisibility(
                    View.GONE
            );

            reviewAdapter.submitList(null);

            showEmptyForCurrentFilters();

            return;
        }

        emptyScrollView.setVisibility(
                View.GONE
        );

        recyclerReviews.setVisibility(
                View.INVISIBLE
        );

        reviewAdapter.submitList(
                filteredReviews,
                () -> {

                    if (currentRenderVersion != listRenderVersion
                            || !isScreenActive
                            || isLoading
                            || reviewsData == null
                            || isFinishing()
                            || isDestroyed()
                            || !ensureBarberSession()) {

                        return;
                    }

                    recyclerReviews.setVisibility(
                            View.VISIBLE
                    );

                    if (resetScroll) {

                        recyclerReviews.scrollToPosition(0);
                    }
                }
        );
    }

    private void showEmptyForCurrentFilters() {

        String title;

        String message;

        if (reviewsData == null
                || !reviewsData.hasReviews()) {

            title =
                    "Chưa có đánh giá";

            message =
                    "Các đánh giá của khách hàng "
                            + "sẽ xuất hiện tại đây.";

        } else {

            title =
                    "Không có đánh giá phù hợp";

            message =
                    "Không tìm thấy đánh giá theo bộ lọc hiện tại. "
                            + "Hãy thay đổi hoặc xóa bộ lọc để xem thêm.";
        }

        setText(
                R.id.txtBarberReviewEmptyTitle,
                title
        );

        setText(
                R.id.txtBarberReviewEmptyMessage,
                message
        );

        emptyScrollView.setVisibility(
                View.VISIBLE
        );

        emptyScrollView.scrollTo(
                0,
                0
        );

        appBarReview.setExpanded(
                true,
                false
        );
    }

    private void clearReviewList() {

        listRenderVersion++;

        recyclerReviews.setVisibility(
                View.GONE
        );

        emptyScrollView.setVisibility(
                View.GONE
        );

        if (reviewAdapter != null) {

            reviewAdapter.submitList(null);
        }

        setText(
                R.id.txtBarberReviewResultCount,
                isLoading
                        ? "Đang tải..."
                        : loadError != null
                          ? "Không thể tải"
                          : NOT_AVAILABLE
        );
    }

    private int getRatingChipId(
            int rating
    ) {
        switch (rating) {

            case 5:
                return R.id.chipBarberReviewFiveStar;

            case 4:
                return R.id.chipBarberReviewFourStar;

            case 3:
                return R.id.chipBarberReviewThreeStar;

            case 2:
                return R.id.chipBarberReviewTwoStar;

            case 1:
                return R.id.chipBarberReviewOneStar;

            case FILTER_LOW_STAR:
                return R.id.chipBarberReviewLowStar;

            default:
                return R.id.chipBarberReviewAll;
        }
    }

    private int getRatingFromChipId(
            int chipId
    ) {
        if (chipId ==
                R.id.chipBarberReviewFiveStar) {

            return 5;
        }

        if (chipId ==
                R.id.chipBarberReviewFourStar) {

            return 4;
        }

        if (chipId ==
                R.id.chipBarberReviewThreeStar) {

            return 3;
        }

        if (chipId ==
                R.id.chipBarberReviewTwoStar) {

            return 2;
        }

        if (chipId ==
                R.id.chipBarberReviewOneStar) {

            return 1;
        }

        if (chipId ==
                R.id.chipBarberReviewLowStar) {

            return FILTER_LOW_STAR;
        }

        return FILTER_ALL;
    }

    private int getStatusChipId(
            @NonNull String status
    ) {
        if (ReviewResponse.STATUS_VISIBLE.equals(
                status
        )) {

            return R.id.chipBarberReviewStatusVisible;
        }

        if (ReviewResponse.STATUS_HIDDEN.equals(
                status
        )) {

            return R.id.chipBarberReviewStatusHidden;
        }

        return R.id.chipBarberReviewStatusAll;
    }

    @NonNull
    private String getStatusFromChipId(
            int chipId
    ) {
        if (chipId ==
                R.id.chipBarberReviewStatusVisible) {

            return ReviewResponse.STATUS_VISIBLE;
        }

        if (chipId ==
                R.id.chipBarberReviewStatusHidden) {

            return ReviewResponse.STATUS_HIDDEN;
        }

        return STATUS_ALL;
    }

    private void onReviewClicked(
            @NonNull ReviewResponse review
    ) {
        if (!isScreenActive
                || !ensureBarberSession()
                || isLoading
                || isOpeningDetail
                || reviewsData == null
                || loadError != null
                || !review.isValid()) {

            return;
        }

        ReviewResponse currentReview =
                reviewsData.findReviewById(
                        review.getId()
                );

        if (currentReview == null
                || !currentReview.isValidForBarber(
                reviewsData.getBarberId()
        )
                || !matchesSelectedFilters(
                currentReview
        )) {

            return;
        }

        isOpeningDetail = true;

        updateFilterControls();

        setEnabled(
                R.id.btnBarberReviewRefresh,
                false
        );

        Intent intent =
                new Intent(
                        this,
                        BarberReviewDetailActivity.class
                );

        intent.putExtra(
                BarberReviewDetailActivity.EXTRA_REVIEW_ID,
                currentReview.getId()
        );

        startActivity(intent);
    }

    private boolean hasValidBarberSession() {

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
                && ReviewResponse.isValidUuid(
                current.getUserId()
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

        isLoading = false;

        loadRequestVersion++;

        listRenderVersion++;

        reviewsData = null;

        if (reviewAdapter != null) {

            reviewAdapter.submitList(null);
        }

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

    private int color(
            int colorResId
    ) {
        return ContextCompat.getColor(
                this,
                colorResId
        );
    }

    @NonNull
    private String safeMessage(
            @Nullable String message,
            @NonNull String fallback
    ) {
        return message == null
                || message.trim().isEmpty()
                ? fallback
                : message.trim();
    }
}