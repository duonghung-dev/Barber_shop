package com.example.barber_shop.ui.customer.barber;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatImageView;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.client.RetrofitClient;
import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.BarberResponse;
import com.example.barber_shop.data.remote.dto.response.BranchResponse;
import com.example.barber_shop.data.remote.dto.response.ServiceResponse;
import com.example.barber_shop.data.remote.dto.response.BarberRatingSummaryResponse;
import com.example.barber_shop.data.remote.dto.response.PublicReviewResponse;
import com.example.barber_shop.data.repository.BarberRepository;
import com.example.barber_shop.data.repository.BranchRepository;
import com.example.barber_shop.data.repository.ServiceRepository;
import com.example.barber_shop.data.repository.ReviewRemoteRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.example.barber_shop.ui.customer.branch.CustomerBranchDetailActivity;
import com.example.barber_shop.ui.customer.booking.CustomerSelectDateTimeActivity;
import com.example.barber_shop.ui.customer.service.CustomerServiceListActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.Path;

public class CustomerBarberDetailActivity extends AppCompatActivity {

    public static final String EXTRA_BARBER_ID = "extra_barber_id";
    public static final String EXTRA_BRANCH_ID = "extra_branch_id";
    public static final String EXTRA_SERVICE_ID = "extra_service_id";
    public static final String EXTRA_BOOKING_MODE = "extra_booking_mode";

    private static final String STATE_REVIEW_RATING = "state_review_rating";

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private static final Pattern UUID_PATTERN = Pattern.compile(
            "^[0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}$"
    );

    private MaterialToolbar toolbarCustomerBarberDetail;
    private AppCompatImageView imgCustomerDetailBarber;

    private TextView txtCustomerDetailBarberName;
    private TextView txtCustomerDetailBarberSpecialty;
    private TextView txtCustomerDetailBarberRating;
    private TextView txtCustomerDetailBarberExperience;
    private TextView txtCustomerDetailBarberBranchName;
    private TextView txtCustomerDetailBarberBranchAddress;
    private TextView txtCustomerBarberBookingHint;
    private TextView btnCustomerDetailBarberFavorite;

    private MaterialButton btnCustomerViewBarberBranch;
    private MaterialButton btnCustomerBookWithBarber;

    private LinearLayout layoutCustomerBarberReviews;

    private LinearLayout layoutCustomerBarberRatingSummary;
    private ProgressBar progressCustomerBarberRatingSummary;

    private TextView txtCustomerBarberAverageRating;
    private TextView txtCustomerBarberTotalReviews;

    private TextView[] ratingCountViews;
    private ProgressBar[] ratingProgressViews;

    private LinearLayout layoutCustomerBarberSummaryError;
    private TextView txtCustomerBarberSummaryError;
    private MaterialButton btnCustomerBarberSummaryRetry;

    private ChipGroup chipGroupCustomerBarberReviews;

    private RecyclerView recyclerCustomerBarberReviews;
    private CustomerBarberReviewAdapter reviewAdapter;

    private ProgressBar progressCustomerBarberReviews;
    private TextView txtCustomerBarberReviewsCount;
    private TextView txtCustomerBarberReviewsEmpty;

    private LinearLayout layoutCustomerBarberReviewsError;
    private TextView txtCustomerBarberReviewsError;
    private MaterialButton btnCustomerBarberReviewsRetry;

    private SessionManager sessionManager;

    private BarberResponse currentBarber;
    private BranchResponse currentBranch;
    private ServiceResponse currentService;

    private String currentBarberId;
    private String currentBranchId;
    private String selectedBranchId;
    private String currentServiceId;

    private boolean bookingMode;
    private boolean isReady;
    private boolean isLoading;
    private boolean isRedirectingToLogin;
    private boolean isFavorite;
    private boolean favoriteStateLoaded;
    private boolean isLoadingFavoriteStatus;
    private boolean isUpdatingFavorite;

    private boolean isLoadingRatingSummary;
    private boolean isLoadingReviews;

    private int loadRequestVersion;
    private int favoriteRequestVersion;
    private int summaryRequestVersion;
    private int reviewsRequestVersion;

    private int selectedReviewRating = 0;

    private Call<ApiResponse<JsonObject>> favoriteStatusCall;
    private Call<ApiResponse<JsonObject>> favoriteActionCall;

    private interface FavoriteApi {

        @GET("favorites/barbers/{barberId}/status")
        Call<ApiResponse<JsonObject>> getStatus(
                @Path("barberId") String barberId
        );

        @POST("favorites/barbers/{barberId}")
        Call<ApiResponse<JsonObject>> add(
                @Path("barberId") String barberId
        );

        @DELETE("favorites/barbers/{barberId}")
        Call<ApiResponse<JsonObject>> remove(
                @Path("barberId") String barberId
        );
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);

        if (!ensureCustomerSession()) {
            return;
        }

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_customer_barber_detail);

        setupWindowInsets();
        initViews();
        initReviewViews();
        setupReviewRecyclerView();

        if (savedInstanceState != null) {
            selectedReviewRating = savedInstanceState.getInt(
                    STATE_REVIEW_RATING,
                    0
            );
        }

        if (selectedReviewRating < 0 || selectedReviewRating > 5) {
            selectedReviewRating = 0;
        }

        selectReviewFilter(selectedReviewRating);

        setupListeners();
        setupReviewListeners();

        if (readIntentData()) {
            loadBarberDetail();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (isFinishing()
                || isRedirectingToLogin
                || !ensureCustomerSession()) {
            return;
        }

        if (isReady
                && !isUpdatingFavorite
                && !isLoadingFavoriteStatus) {
            loadFavoriteStatus();
        }
    }

    @Override
    protected void onSaveInstanceState(
            @NonNull Bundle outState
    ) {
        super.onSaveInstanceState(outState);

        outState.putInt(
                STATE_REVIEW_RATING,
                selectedReviewRating
        );
    }

    @Override
    protected void onDestroy() {
        loadRequestVersion++;
        favoriteRequestVersion++;
        summaryRequestVersion++;
        reviewsRequestVersion++;

        if (favoriteStatusCall != null) {
            favoriteStatusCall.cancel();
        }

        if (favoriteActionCall != null) {
            favoriteActionCall.cancel();
        }

        super.onDestroy();
    }

    private void setupWindowInsets() {
        View root = findViewById(
                R.id.customerBarberDetailRoot
        );

        final int left = root.getPaddingLeft();
        final int top = root.getPaddingTop();
        final int right = root.getPaddingRight();
        final int bottom = root.getPaddingBottom();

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

        toolbarCustomerBarberDetail = findViewById(
                R.id.toolbarCustomerBarberDetail
        );

        imgCustomerDetailBarber = findViewById(
                R.id.imgCustomerDetailBarber
        );

        txtCustomerDetailBarberName = findViewById(
                R.id.txtCustomerDetailBarberName
        );

        txtCustomerDetailBarberSpecialty = findViewById(
                R.id.txtCustomerDetailBarberSpecialty
        );

        txtCustomerDetailBarberRating = findViewById(
                R.id.txtCustomerDetailBarberRating
        );

        txtCustomerDetailBarberExperience = findViewById(
                R.id.txtCustomerDetailBarberExperience
        );

        txtCustomerDetailBarberBranchName = findViewById(
                R.id.txtCustomerDetailBarberBranchName
        );

        txtCustomerDetailBarberBranchAddress = findViewById(
                R.id.txtCustomerDetailBarberBranchAddress
        );

        txtCustomerBarberBookingHint = findViewById(
                R.id.txtCustomerBarberBookingHint
        );

        btnCustomerDetailBarberFavorite = findViewById(
                R.id.btnCustomerDetailBarberFavorite
        );

        btnCustomerViewBarberBranch = findViewById(
                R.id.btnCustomerViewBarberBranch
        );

        btnCustomerBookWithBarber = findViewById(
                R.id.btnCustomerBookWithBarber
        );

        imgCustomerDetailBarber.setImageResource(
                R.drawable.ic_guest_nav_account
        );

        txtCustomerDetailBarberRating.setVisibility(View.GONE);

        updateFavoriteButton();
    }

    private void initReviewViews() {

        layoutCustomerBarberReviews = findViewById(
                R.id.layoutCustomerBarberReviews
        );

        layoutCustomerBarberRatingSummary = findViewById(
                R.id.layoutCustomerBarberRatingSummary
        );

        progressCustomerBarberRatingSummary = findViewById(
                R.id.progressCustomerBarberRatingSummary
        );

        txtCustomerBarberAverageRating = findViewById(
                R.id.txtCustomerBarberAverageRating
        );

        txtCustomerBarberTotalReviews = findViewById(
                R.id.txtCustomerBarberTotalReviews
        );

        ratingCountViews = new TextView[]{
                findViewById(R.id.txtCustomerBarberRatingCount1),
                findViewById(R.id.txtCustomerBarberRatingCount2),
                findViewById(R.id.txtCustomerBarberRatingCount3),
                findViewById(R.id.txtCustomerBarberRatingCount4),
                findViewById(R.id.txtCustomerBarberRatingCount5)
        };

        ratingProgressViews = new ProgressBar[]{
                findViewById(R.id.progressCustomerBarberRating1),
                findViewById(R.id.progressCustomerBarberRating2),
                findViewById(R.id.progressCustomerBarberRating3),
                findViewById(R.id.progressCustomerBarberRating4),
                findViewById(R.id.progressCustomerBarberRating5)
        };

        for (ProgressBar progressBar : ratingProgressViews) {
            progressBar.setMax(1000);
        }

        layoutCustomerBarberSummaryError = findViewById(
                R.id.layoutCustomerBarberSummaryError
        );

        txtCustomerBarberSummaryError = findViewById(
                R.id.txtCustomerBarberSummaryError
        );

        btnCustomerBarberSummaryRetry = findViewById(
                R.id.btnCustomerBarberSummaryRetry
        );

        chipGroupCustomerBarberReviews = findViewById(
                R.id.chipGroupCustomerBarberReviews
        );

        recyclerCustomerBarberReviews = findViewById(
                R.id.recyclerCustomerBarberReviews
        );

        progressCustomerBarberReviews = findViewById(
                R.id.progressCustomerBarberReviews
        );

        txtCustomerBarberReviewsCount = findViewById(
                R.id.txtCustomerBarberReviewsCount
        );

        txtCustomerBarberReviewsEmpty = findViewById(
                R.id.txtCustomerBarberReviewsEmpty
        );

        layoutCustomerBarberReviewsError = findViewById(
                R.id.layoutCustomerBarberReviewsError
        );

        txtCustomerBarberReviewsError = findViewById(
                R.id.txtCustomerBarberReviewsError
        );

        btnCustomerBarberReviewsRetry = findViewById(
                R.id.btnCustomerBarberReviewsRetry
        );

        layoutCustomerBarberReviews.setVisibility(View.GONE);
    }

    private void setupReviewRecyclerView() {

        reviewAdapter = new CustomerBarberReviewAdapter();

        recyclerCustomerBarberReviews.setLayoutManager(
                new LinearLayoutManager(this)
        );

        recyclerCustomerBarberReviews.setAdapter(
                reviewAdapter
        );

        recyclerCustomerBarberReviews.setNestedScrollingEnabled(
                false
        );

        recyclerCustomerBarberReviews.setHasFixedSize(
                false
        );
    }

    private void setupListeners() {

        toolbarCustomerBarberDetail.setNavigationOnClickListener(
                v -> finish()
        );

        btnCustomerViewBarberBranch.setOnClickListener(
                v -> openBranchDetail()
        );

        btnCustomerBookWithBarber.setOnClickListener(
                v -> startBooking()
        );

        btnCustomerDetailBarberFavorite.setOnClickListener(
                v -> toggleFavorite()
        );
    }

    private void setupReviewListeners() {

        btnCustomerBarberSummaryRetry.setOnClickListener(
                v -> loadRatingSummary()
        );

        btnCustomerBarberReviewsRetry.setOnClickListener(
                v -> loadPublicReviews()
        );

        chipGroupCustomerBarberReviews
                .setOnCheckedStateChangeListener(
                        (group, checkedIds) -> {

                            int newRating = getSelectedReviewRating();

                            if (newRating == selectedReviewRating) {
                                return;
                            }

                            selectedReviewRating = newRating;

                            if (isReady) {
                                loadPublicReviews();
                            }
                        }
                );
    }

    private int getSelectedReviewRating() {

        int checkedId =
                chipGroupCustomerBarberReviews.getCheckedChipId();

        if (checkedId == R.id.chipCustomerBarberReview5) {
            return 5;
        }

        if (checkedId == R.id.chipCustomerBarberReview4) {
            return 4;
        }

        if (checkedId == R.id.chipCustomerBarberReview3) {
            return 3;
        }

        if (checkedId == R.id.chipCustomerBarberReview2) {
            return 2;
        }

        if (checkedId == R.id.chipCustomerBarberReview1) {
            return 1;
        }

        return 0;
    }

    private void selectReviewFilter(int rating) {

        int chipId;

        switch (rating) {
            case 5:
                chipId = R.id.chipCustomerBarberReview5;
                break;

            case 4:
                chipId = R.id.chipCustomerBarberReview4;
                break;

            case 3:
                chipId = R.id.chipCustomerBarberReview3;
                break;

            case 2:
                chipId = R.id.chipCustomerBarberReview2;
                break;

            case 1:
                chipId = R.id.chipCustomerBarberReview1;
                break;

            default:
                chipId = R.id.chipCustomerBarberReviewAll;
                break;
        }

        chipGroupCustomerBarberReviews.check(chipId);
    }

    private boolean readIntentData() {

        currentBarberId = normalizeId(
                getIntent().getStringExtra(EXTRA_BARBER_ID)
        );

        selectedBranchId = normalizeId(
                getIntent().getStringExtra(EXTRA_BRANCH_ID)
        );

        currentServiceId = normalizeId(
                getIntent().getStringExtra(EXTRA_SERVICE_ID)
        );

        bookingMode = getIntent().getBooleanExtra(
                EXTRA_BOOKING_MODE,
                false
        );

        if (!isValidUuid(currentBarberId)) {
            showErrorAndFinish(
                    "Mã Barber không đúng định dạng UUID."
            );
            return false;
        }

        if (selectedBranchId != null
                && !isValidUuid(selectedBranchId)) {
            showErrorAndFinish(
                    "Mã chi nhánh không đúng định dạng UUID."
            );
            return false;
        }

        if (currentServiceId != null
                && !isValidUuid(currentServiceId)) {
            showErrorAndFinish(
                    "Mã dịch vụ không đúng định dạng UUID."
            );
            return false;
        }

        return true;
    }

    private void loadBarberDetail() {

        if (!ensureCustomerSession()) {
            return;
        }

        int version = ++loadRequestVersion;
        String userId = sessionManager.getUserId();

        currentBarber = null;
        currentBranch = null;
        currentService = null;
        currentBranchId = null;

        isFavorite = false;
        favoriteStateLoaded = false;
        favoriteRequestVersion++;

        if (favoriteStatusCall != null) {
            favoriteStatusCall.cancel();
        }

        if (favoriteActionCall != null) {
            favoriteActionCall.cancel();
        }

        isLoadingFavoriteStatus = false;
        isUpdatingFavorite = false;

        resetReviewSection();

        showLoading();

        BarberRepository.getPublicBarberById(
                currentBarberId,
                new BarberRepository.PublicBarberCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull BarberResponse barber
                    ) {

                        if (!isCurrentRequest(version, userId)) {
                            return;
                        }

                        String barberBranchId = normalizeId(
                                barber.getBranchId()
                        );

                        if (!barber.isActive()
                                || !currentBarberId.equalsIgnoreCase(
                                barber.getId()
                        )
                                || !isValidUuid(barberBranchId)) {

                            showLoadError(
                                    "Barber đã chọn hiện không khả dụng."
                            );
                            return;
                        }

                        if (selectedBranchId != null
                                && !selectedBranchId.equalsIgnoreCase(
                                barberBranchId
                        )) {

                            showLoadError(
                                    "Barber không thuộc chi nhánh đã chọn."
                            );
                            return;
                        }

                        if (currentServiceId != null
                                && !hasService(
                                barber.getServiceIds(),
                                currentServiceId
                        )) {

                            showLoadError(
                                    "Barber đã chọn không cung cấp dịch vụ này."
                            );
                            return;
                        }

                        currentBarber = barber;
                        currentBranchId = barberBranchId;

                        displayBarberInfo();

                        loadBranchInfo(version, userId);
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {

                        if (isCurrentRequest(version, userId)) {
                            showLoadError(message);
                        }
                    }
                }
        );
    }

    private void loadBranchInfo(
            int version,
            @NonNull String userId
    ) {

        BranchRepository.getPublicBranchById(
                currentBranchId,
                new BranchRepository.PublicBranchCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull BranchResponse branch
                    ) {

                        if (!isCurrentRequest(version, userId)) {
                            return;
                        }

                        if (!branch.isActive()
                                || !currentBranchId.equalsIgnoreCase(
                                branch.getId()
                        )) {

                            showLoadError(
                                    "Chi nhánh của Barber hiện không hoạt động."
                            );
                            return;
                        }

                        currentBranch = branch;

                        displayBranchInfo();

                        if (currentServiceId == null) {
                            completeLoad();
                        } else {
                            loadSelectedService(version, userId);
                        }
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {

                        if (isCurrentRequest(version, userId)) {
                            showLoadError(message);
                        }
                    }
                }
        );
    }

    private void loadSelectedService(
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

                        if (!isCurrentRequest(version, userId)) {
                            return;
                        }

                        if (!service.isActive()
                                || !currentServiceId.equalsIgnoreCase(
                                service.getId()
                        )
                                || currentBarber == null
                                || !hasService(
                                currentBarber.getServiceIds(),
                                currentServiceId
                        )) {

                            showLoadError(
                                    "Dịch vụ đã chọn không khả dụng với Barber này."
                            );
                            return;
                        }

                        currentService = service;

                        completeLoad();
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {

                        if (isCurrentRequest(version, userId)) {
                            showLoadError(message);
                        }
                    }
                }
        );
    }

    private void displayBarberInfo() {

        if (currentBarber == null) {
            return;
        }

        txtCustomerDetailBarberName.setText(
                isBlank(currentBarber.getName())
                        ? "Barber"
                        : currentBarber.getName()
        );

        txtCustomerDetailBarberSpecialty.setText(
                isBlank(currentBarber.getBio())
                        ? "Chưa cập nhật thông tin giới thiệu"
                        : currentBarber.getBio()
        );

        txtCustomerDetailBarberExperience.setText(
                String.format(
                        VIETNAM_LOCALE,
                        "%d năm kinh nghiệm",
                        currentBarber.getExperienceYears()
                )
        );

        txtCustomerDetailBarberRating.setVisibility(
                View.GONE
        );

        imgCustomerDetailBarber.setImageResource(
                R.drawable.ic_guest_nav_account
        );
    }

    private void displayBranchInfo() {

        if (currentBranch == null) {
            return;
        }

        txtCustomerDetailBarberBranchName.setText(
                isBlank(currentBranch.getName())
                        ? "Chi nhánh đã chọn"
                        : currentBranch.getName()
        );

        txtCustomerDetailBarberBranchAddress.setText(
                isBlank(currentBranch.getAddress())
                        ? "Chưa cập nhật địa chỉ"
                        : currentBranch.getAddress()
        );

        txtCustomerDetailBarberBranchAddress.setVisibility(
                View.VISIBLE
        );

        btnCustomerViewBarberBranch.setVisibility(
                View.VISIBLE
        );
    }

    private void showLoading() {

        isLoading = true;
        isReady = false;

        btnCustomerBookWithBarber.setEnabled(false);

        btnCustomerBookWithBarber.setText(
                "Đang tải Barber..."
        );

        btnCustomerViewBarberBranch.setEnabled(false);

        btnCustomerViewBarberBranch.setVisibility(
                View.GONE
        );

        txtCustomerDetailBarberName.setText(
                "Đang tải Barber..."
        );

        txtCustomerDetailBarberSpecialty.setText(
                "Vui lòng đợi trong giây lát."
        );

        txtCustomerDetailBarberExperience.setText("--");

        txtCustomerDetailBarberBranchName.setText(
                "Đang tải chi nhánh..."
        );

        txtCustomerDetailBarberBranchAddress.setVisibility(
                View.GONE
        );

        txtCustomerBarberBookingHint.setText(
                "Đang kiểm tra thông tin đặt lịch."
        );

        updateFavoriteButton();
    }

    private void completeLoad() {

        isLoading = false;
        isReady = true;

        btnCustomerBookWithBarber.setEnabled(true);

        btnCustomerBookWithBarber.setText(
                "Đặt lịch với Barber"
        );

        btnCustomerViewBarberBranch.setEnabled(true);

        updateBookingHint();

        updateFavoriteButton();

        loadFavoriteStatus();

        loadReviewSection();
    }

    private void showLoadError(
            @Nullable String message
    ) {

        isLoading = false;
        isReady = false;

        resetReviewSection();

        String error = isBlank(message)
                ? "Không thể tải thông tin Barber."
                : message.trim();

        btnCustomerViewBarberBranch.setEnabled(false);

        btnCustomerBookWithBarber.setEnabled(true);

        btnCustomerBookWithBarber.setText(
                "Thử tải lại"
        );

        txtCustomerBarberBookingHint.setText(error);

        updateFavoriteButton();

        Toast.makeText(
                this,
                error,
                Toast.LENGTH_LONG
        ).show();
    }

    private void updateBookingHint() {

        if (currentService != null) {

            txtCustomerBarberBookingHint.setText(
                    "Dịch vụ đã chọn: "
                            + currentService.getName()
            );

        } else if (bookingMode) {

            txtCustomerBarberBookingHint.setText(
                    "Tiếp tục chọn dịch vụ để đặt lịch."
            );

        } else {

            txtCustomerBarberBookingHint.setText(
                    "Chọn dịch vụ để đặt lịch với Barber này."
            );
        }
    }

    private void resetReviewSection() {

        summaryRequestVersion++;
        reviewsRequestVersion++;

        isLoadingRatingSummary = false;
        isLoadingReviews = false;

        layoutCustomerBarberReviews.setVisibility(View.GONE);

        layoutCustomerBarberRatingSummary.setVisibility(View.GONE);

        progressCustomerBarberRatingSummary.setVisibility(View.GONE);

        layoutCustomerBarberSummaryError.setVisibility(View.GONE);

        txtCustomerDetailBarberRating.setText("");

        txtCustomerDetailBarberRating.setVisibility(View.GONE);

        txtCustomerBarberAverageRating.setText("—");

        txtCustomerBarberTotalReviews.setText("");

        for (int index = 0; index < 5; index++) {

            ratingCountViews[index].setText("0");

            ratingProgressViews[index].setProgress(0);
        }

        reviewAdapter.submitList(new ArrayList<>());

        recyclerCustomerBarberReviews.setVisibility(View.GONE);

        progressCustomerBarberReviews.setVisibility(View.GONE);

        txtCustomerBarberReviewsEmpty.setVisibility(View.GONE);

        layoutCustomerBarberReviewsError.setVisibility(View.GONE);

        txtCustomerBarberReviewsCount.setText("");

        btnCustomerBarberSummaryRetry.setEnabled(true);

        btnCustomerBarberReviewsRetry.setEnabled(true);
    }

    private void loadReviewSection() {

        if (!isReady
                || currentBarber == null
                || !ensureCustomerSession()) {
            return;
        }

        layoutCustomerBarberReviews.setVisibility(
                View.VISIBLE
        );

        loadRatingSummary();

        loadPublicReviews();
    }

    private void loadRatingSummary() {

        if (!isReady
                || isLoadingRatingSummary
                || currentBarber == null
                || !ensureCustomerSession()) {
            return;
        }

        final int requestVersion = ++summaryRequestVersion;

        final int detailVersion = loadRequestVersion;

        final String userId = sessionManager.getUserId();

        final String barberId = currentBarberId;

        showRatingSummaryLoading();

        try {

            ReviewRemoteRepository.getPublicBarberRatingSummary(
                    barberId,
                    new ReviewRemoteRepository.RatingSummaryCallback() {

                        @Override
                        public void onSuccess(
                                @NonNull BarberRatingSummaryResponse summary
                        ) {

                            runOnUiThread(() -> {

                                if (!isCurrentSummaryRequest(
                                        requestVersion,
                                        detailVersion,
                                        userId,
                                        barberId
                                )) {
                                    return;
                                }

                                isLoadingRatingSummary = false;

                                displayRatingSummary(summary);
                            });
                        }

                        @Override
                        public void onError(
                                @NonNull String message
                        ) {

                            runOnUiThread(() -> {

                                if (!isCurrentSummaryRequest(
                                        requestVersion,
                                        detailVersion,
                                        userId,
                                        barberId
                                )) {
                                    return;
                                }

                                showRatingSummaryError(message);
                            });
                        }
                    }
            );

        } catch (RuntimeException exception) {

            if (isCurrentSummaryRequest(
                    requestVersion,
                    detailVersion,
                    userId,
                    barberId
            )) {

                showRatingSummaryError(
                        "Không thể khởi tạo yêu cầu lấy thống kê đánh giá."
                );
            }
        }
    }

    private void showRatingSummaryLoading() {

        isLoadingRatingSummary = true;

        progressCustomerBarberRatingSummary.setVisibility(
                View.VISIBLE
        );

        layoutCustomerBarberRatingSummary.setVisibility(
                View.GONE
        );

        layoutCustomerBarberSummaryError.setVisibility(
                View.GONE
        );

        txtCustomerDetailBarberRating.setVisibility(
                View.GONE
        );

        btnCustomerBarberSummaryRetry.setEnabled(false);
    }

    private void displayRatingSummary(
            @NonNull BarberRatingSummaryResponse summary
    ) {

        progressCustomerBarberRatingSummary.setVisibility(
                View.GONE
        );

        layoutCustomerBarberSummaryError.setVisibility(
                View.GONE
        );

        layoutCustomerBarberRatingSummary.setVisibility(
                View.VISIBLE
        );

        btnCustomerBarberSummaryRetry.setEnabled(true);

        if (summary.hasReviews()) {

            String averageRating = String.format(
                    VIETNAM_LOCALE,
                    "%.2f",
                    summary.getAverageRating()
            );

            txtCustomerBarberAverageRating.setText(
                    averageRating + "/5"
            );

            txtCustomerBarberTotalReviews.setText(
                    String.format(
                            VIETNAM_LOCALE,
                            "%d lượt đánh giá",
                            summary.getTotalReviews()
                    )
            );

            txtCustomerDetailBarberRating.setText(
                    String.format(
                            VIETNAM_LOCALE,
                            "★ %s/5 (%d đánh giá)",
                            averageRating,
                            summary.getTotalReviews()
                    )
            );

        } else {

            txtCustomerBarberAverageRating.setText("—");

            txtCustomerBarberTotalReviews.setText(
                    "Chưa có đánh giá"
            );

            txtCustomerDetailBarberRating.setText(
                    "Chưa có đánh giá"
            );
        }

        txtCustomerDetailBarberRating.setVisibility(
                View.VISIBLE
        );

        for (int rating = 1; rating <= 5; rating++) {

            int count = summary.getRatingCount(rating);

            double percentage =
                    summary.getRatingPercentage(rating);

            int progress = (int) Math.round(
                    percentage * 10
            );

            progress = Math.max(
                    0,
                    Math.min(1000, progress)
            );

            ratingCountViews[rating - 1].setText(
                    String.valueOf(count)
            );

            ratingProgressViews[rating - 1].setProgress(
                    progress
            );
        }
    }

    private void showRatingSummaryError(
            @Nullable String message
    ) {

        isLoadingRatingSummary = false;

        progressCustomerBarberRatingSummary.setVisibility(
                View.GONE
        );

        layoutCustomerBarberRatingSummary.setVisibility(
                View.GONE
        );

        txtCustomerDetailBarberRating.setVisibility(
                View.GONE
        );

        txtCustomerBarberSummaryError.setText(
                isBlank(message)
                        ? "Không thể tải thống kê đánh giá."
                        : message.trim()
        );

        layoutCustomerBarberSummaryError.setVisibility(
                View.VISIBLE
        );

        btnCustomerBarberSummaryRetry.setEnabled(true);
    }

    private void loadPublicReviews() {

        if (!isReady
                || currentBarber == null
                || !ensureCustomerSession()) {
            return;
        }

        final int requestVersion = ++reviewsRequestVersion;

        final int detailVersion = loadRequestVersion;

        final String userId = sessionManager.getUserId();

        final String barberId = currentBarberId;

        final int ratingFilter = selectedReviewRating;

        showPublicReviewsLoading();

        ReviewRemoteRepository.PublicReviewsCallback callback =
                new ReviewRemoteRepository.PublicReviewsCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull List<PublicReviewResponse> reviews
                    ) {

                        runOnUiThread(() -> {

                            if (!isCurrentReviewsRequest(
                                    requestVersion,
                                    detailVersion,
                                    userId,
                                    barberId,
                                    ratingFilter
                            )) {
                                return;
                            }

                            isLoadingReviews = false;

                            displayPublicReviews(reviews);
                        });
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {

                        runOnUiThread(() -> {

                            if (!isCurrentReviewsRequest(
                                    requestVersion,
                                    detailVersion,
                                    userId,
                                    barberId,
                                    ratingFilter
                            )) {
                                return;
                            }

                            showPublicReviewsError(message);
                        });
                    }
                };

        try {

            if (ratingFilter == 0) {

                ReviewRemoteRepository.getPublicBarberReviews(
                        barberId,
                        callback
                );

            } else {

                ReviewRemoteRepository.getPublicBarberReviewsByRating(
                        barberId,
                        ratingFilter,
                        callback
                );
            }

        } catch (RuntimeException exception) {

            if (isCurrentReviewsRequest(
                    requestVersion,
                    detailVersion,
                    userId,
                    barberId,
                    ratingFilter
            )) {

                showPublicReviewsError(
                        "Không thể khởi tạo yêu cầu lấy danh sách đánh giá."
                );
            }
        }
    }

    private void showPublicReviewsLoading() {

        isLoadingReviews = true;

        reviewAdapter.submitList(new ArrayList<>());

        progressCustomerBarberReviews.setVisibility(
                View.VISIBLE
        );

        recyclerCustomerBarberReviews.setVisibility(
                View.GONE
        );

        txtCustomerBarberReviewsEmpty.setVisibility(
                View.GONE
        );

        layoutCustomerBarberReviewsError.setVisibility(
                View.GONE
        );

        txtCustomerBarberReviewsCount.setText(
                "Đang tải đánh giá..."
        );

        btnCustomerBarberReviewsRetry.setEnabled(false);
    }

    private void displayPublicReviews(
            @NonNull List<PublicReviewResponse> reviews
    ) {

        progressCustomerBarberReviews.setVisibility(
                View.GONE
        );

        layoutCustomerBarberReviewsError.setVisibility(
                View.GONE
        );

        btnCustomerBarberReviewsRetry.setEnabled(true);

        reviewAdapter.submitList(
                new ArrayList<>(reviews)
        );

        if (selectedReviewRating == 0) {

            txtCustomerBarberReviewsCount.setText(
                    String.format(
                            VIETNAM_LOCALE,
                            "%d đánh giá",
                            reviews.size()
                    )
            );

        } else {

            txtCustomerBarberReviewsCount.setText(
                    String.format(
                            VIETNAM_LOCALE,
                            "%d đánh giá %d sao",
                            reviews.size(),
                            selectedReviewRating
                    )
            );
        }

        boolean isEmpty = reviews.isEmpty();

        recyclerCustomerBarberReviews.setVisibility(
                isEmpty ? View.GONE : View.VISIBLE
        );

        txtCustomerBarberReviewsEmpty.setVisibility(
                isEmpty ? View.VISIBLE : View.GONE
        );

        if (isEmpty) {

            if (selectedReviewRating == 0) {

                txtCustomerBarberReviewsEmpty.setText(
                        "Barber này chưa có đánh giá."
                );

            } else {

                txtCustomerBarberReviewsEmpty.setText(
                        String.format(
                                VIETNAM_LOCALE,
                                "Chưa có đánh giá %d sao.",
                                selectedReviewRating
                        )
                );
            }
        }
    }

    private void showPublicReviewsError(
            @Nullable String message
    ) {

        isLoadingReviews = false;

        reviewAdapter.submitList(new ArrayList<>());

        progressCustomerBarberReviews.setVisibility(
                View.GONE
        );

        recyclerCustomerBarberReviews.setVisibility(
                View.GONE
        );

        txtCustomerBarberReviewsEmpty.setVisibility(
                View.GONE
        );

        txtCustomerBarberReviewsCount.setText(
                "Chưa thể tải đánh giá"
        );

        txtCustomerBarberReviewsError.setText(
                isBlank(message)
                        ? "Không thể tải danh sách đánh giá."
                        : message.trim()
        );

        layoutCustomerBarberReviewsError.setVisibility(
                View.VISIBLE
        );

        btnCustomerBarberReviewsRetry.setEnabled(true);
    }

    private boolean isCurrentSummaryRequest(
            int requestVersion,
            int detailVersion,
            @NonNull String userId,
            @NonNull String barberId
    ) {

        return isCurrentRequest(detailVersion, userId)
                && requestVersion == summaryRequestVersion
                && isReady
                && currentBarber != null
                && barberId.equalsIgnoreCase(currentBarberId);
    }

    private boolean isCurrentReviewsRequest(
            int requestVersion,
            int detailVersion,
            @NonNull String userId,
            @NonNull String barberId,
            int ratingFilter
    ) {

        return isCurrentRequest(detailVersion, userId)
                && requestVersion == reviewsRequestVersion
                && isReady
                && currentBarber != null
                && barberId.equalsIgnoreCase(currentBarberId)
                && ratingFilter == selectedReviewRating;
    }

    private void loadFavoriteStatus() {

        if (!isReady
                || isUpdatingFavorite
                || isLoadingFavoriteStatus
                || !ensureCustomerSession()) {
            return;
        }

        final int requestVersion = ++favoriteRequestVersion;

        final String userId = sessionManager.getUserId();

        final String barberId = currentBarberId;

        favoriteStateLoaded = false;
        isLoadingFavoriteStatus = true;

        updateFavoriteButton();

        try {

            FavoriteApi api = RetrofitClient
                    .getAuthenticatedInstance(this)
                    .create(FavoriteApi.class);

            favoriteStatusCall = api.getStatus(barberId);

            favoriteStatusCall.enqueue(
                    new Callback<ApiResponse<JsonObject>>() {

                        @Override
                        public void onResponse(
                                @NonNull Call<ApiResponse<JsonObject>> call,
                                @NonNull Response<ApiResponse<JsonObject>> response
                        ) {

                            if (!isCurrentFavoriteRequest(
                                    requestVersion,
                                    userId
                            )) {
                                return;
                            }

                            isLoadingFavoriteStatus = false;

                            ApiResponse<JsonObject> body =
                                    response.body();

                            if (response.isSuccessful()
                                    && body != null
                                    && body.isSuccess()
                                    && body.getData() != null
                                    && body.getData().has("isFavorite")
                                    && body.getData()
                                    .get("isFavorite")
                                    .isJsonPrimitive()) {

                                try {

                                    isFavorite = body.getData()
                                            .get("isFavorite")
                                            .getAsBoolean();

                                    favoriteStateLoaded = true;

                                } catch (RuntimeException exception) {

                                    favoriteStateLoaded = false;
                                }
                            }

                            updateFavoriteButton();

                            if (!favoriteStateLoaded) {

                                showToast(
                                        "Không thể tải trạng thái yêu thích. Chạm trái tim để thử lại."
                                );
                            }
                        }

                        @Override
                        public void onFailure(
                                @NonNull Call<ApiResponse<JsonObject>> call,
                                @NonNull Throwable throwable
                        ) {

                            if (!isCurrentFavoriteRequest(
                                    requestVersion,
                                    userId
                            )) {
                                return;
                            }

                            isLoadingFavoriteStatus = false;

                            favoriteStateLoaded = false;

                            updateFavoriteButton();

                            showToast(
                                    "Không thể tải trạng thái yêu thích. Chạm trái tim để thử lại."
                            );
                        }
                    }
            );

        } catch (RuntimeException exception) {

            isLoadingFavoriteStatus = false;

            favoriteStateLoaded = false;

            updateFavoriteButton();

            showToast(
                    "Không thể khởi tạo yêu cầu kiểm tra yêu thích."
            );
        }
    }

    private void toggleFavorite() {

        if (!isReady
                || isLoadingFavoriteStatus
                || isUpdatingFavorite
                || !ensureCustomerSession()) {
            return;
        }

        if (!favoriteStateLoaded) {

            loadFavoriteStatus();

            return;
        }

        final boolean targetFavorite = !isFavorite;

        final String userId = sessionManager.getUserId();

        final String barberId = currentBarberId;

        final int requestVersion = ++favoriteRequestVersion;

        isUpdatingFavorite = true;

        updateFavoriteButton();

        try {

            FavoriteApi api = RetrofitClient
                    .getAuthenticatedInstance(this)
                    .create(FavoriteApi.class);

            favoriteActionCall = targetFavorite
                    ? api.add(barberId)
                    : api.remove(barberId);

            favoriteActionCall.enqueue(
                    new Callback<ApiResponse<JsonObject>>() {

                        @Override
                        public void onResponse(
                                @NonNull Call<ApiResponse<JsonObject>> call,
                                @NonNull Response<ApiResponse<JsonObject>> response
                        ) {

                            if (!isCurrentFavoriteRequest(
                                    requestVersion,
                                    userId
                            )) {
                                return;
                            }

                            isUpdatingFavorite = false;

                            ApiResponse<JsonObject> body =
                                    response.body();

                            if (response.isSuccessful()
                                    && body != null
                                    && body.isSuccess()
                                    && body.getData() != null) {

                                isFavorite = targetFavorite;

                                favoriteStateLoaded = true;

                                updateFavoriteButton();

                                showToast(
                                        targetFavorite
                                                ? "Đã thêm Barber vào danh sách yêu thích."
                                                : "Đã bỏ Barber khỏi danh sách yêu thích."
                                );

                            } else {

                                favoriteStateLoaded = false;

                                updateFavoriteButton();

                                showToast(
                                        getFavoriteError(
                                                response.code()
                                        )
                                );

                                loadFavoriteStatus();
                            }
                        }

                        @Override
                        public void onFailure(
                                @NonNull Call<ApiResponse<JsonObject>> call,
                                @NonNull Throwable throwable
                        ) {

                            if (!isCurrentFavoriteRequest(
                                    requestVersion,
                                    userId
                            )) {
                                return;
                            }

                            isUpdatingFavorite = false;

                            favoriteStateLoaded = false;

                            updateFavoriteButton();

                            showToast(
                                    "Không thể cập nhật yêu thích. Vui lòng kiểm tra kết nối."
                            );

                            loadFavoriteStatus();
                        }
                    }
            );

        } catch (RuntimeException exception) {

            isUpdatingFavorite = false;

            favoriteStateLoaded = false;

            updateFavoriteButton();

            showToast(
                    "Không thể khởi tạo yêu cầu cập nhật yêu thích."
            );

            loadFavoriteStatus();
        }
    }

    private String getFavoriteError(int statusCode) {

        if (statusCode == 401) {

            return "Phiên đăng nhập không còn hợp lệ. Vui lòng đăng nhập lại.";
        }

        if (statusCode == 403) {

            return "Tài khoản không có quyền thay đổi yêu thích.";
        }

        if (statusCode == 404 || statusCode == 409) {

            return "Trạng thái yêu thích đã thay đổi. Đang đồng bộ lại.";
        }

        return "Không thể cập nhật yêu thích. Vui lòng thử lại.";
    }

    private void updateFavoriteButton() {

        if (btnCustomerDetailBarberFavorite == null) {
            return;
        }

        boolean showFavorite =
                favoriteStateLoaded && isFavorite;

        btnCustomerDetailBarberFavorite.setText(
                showFavorite ? "♥" : "♡"
        );

        btnCustomerDetailBarberFavorite.setTextColor(
                ContextCompat.getColor(
                        this,
                        showFavorite
                                ? R.color.status_cancelled
                                : R.color.primary
                )
        );

        btnCustomerDetailBarberFavorite.setContentDescription(
                !favoriteStateLoaded
                        ? "Tải lại trạng thái Barber yêu thích"
                        : showFavorite
                          ? "Bỏ Barber khỏi yêu thích"
                          : "Thêm Barber vào yêu thích"
        );

        boolean canClick = isReady
                && currentBarber != null
                && !isUpdatingFavorite
                && !isLoadingFavoriteStatus
                && sessionManager.isCustomer();

        btnCustomerDetailBarberFavorite.setEnabled(
                canClick
        );

        btnCustomerDetailBarberFavorite.setAlpha(
                canClick ? 1f : 0.5f
        );
    }

    private void startBooking() {

        if (!ensureCustomerSession() || isLoading) {
            return;
        }

        if (!isReady) {

            loadBarberDetail();

            return;
        }

        if (currentBarber == null
                || currentBranch == null) {

            showToast(
                    "Chưa có đủ thông tin Barber và chi nhánh."
            );

            return;
        }

        bookingMode = true;

        if (currentService == null) {

            openServiceSelection();

        } else {

            openSelectDateTime();
        }
    }

    private void openBranchDetail() {

        if (!ensureCustomerSession()
                || !isReady
                || currentBranch == null) {
            return;
        }

        Intent intent = new Intent(
                this,
                CustomerBranchDetailActivity.class
        );

        intent.putExtra(
                CustomerBranchDetailActivity.EXTRA_BRANCH_ID,
                currentBranchId
        );

        startActivity(intent);
    }

    private void openServiceSelection() {

        if (!ensureCustomerSession()
                || currentBarber == null) {
            return;
        }

        Intent intent = new Intent(
                this,
                CustomerServiceListActivity.class
        );

        intent.putExtra(
                CustomerServiceListActivity.EXTRA_BRANCH_ID,
                currentBranchId
        );

        intent.putExtra(
                CustomerServiceListActivity.EXTRA_BARBER_ID,
                currentBarberId
        );

        intent.putExtra(
                CustomerServiceListActivity.EXTRA_BOOKING_MODE,
                true
        );

        startActivity(intent);
    }

    private void openSelectDateTime() {

        if (!ensureCustomerSession()
                || !isReady
                || currentBarber == null
                || currentBranch == null
                || currentService == null
                || currentBranchId == null) {

            showToast(
                    "Vui lòng chọn đủ chi nhánh, dịch vụ và Barber."
            );

            return;
        }

        Intent intent = new Intent(
                this,
                CustomerSelectDateTimeActivity.class
        );

        intent.putExtra(
                CustomerSelectDateTimeActivity.EXTRA_BRANCH_ID,
                currentBranchId
        );

        intent.putExtra(
                CustomerSelectDateTimeActivity.EXTRA_SERVICE_ID,
                currentServiceId
        );

        intent.putExtra(
                CustomerSelectDateTimeActivity.EXTRA_BARBER_ID,
                currentBarberId
        );

        startActivity(intent);
    }

    private boolean hasService(
            @Nullable List<String> serviceIds,
            @NonNull String serviceId
    ) {

        if (serviceIds == null) {
            return false;
        }

        for (String id : serviceIds) {

            if (serviceId.equalsIgnoreCase(id)) {
                return true;
            }
        }

        return false;
    }

    private boolean isCurrentRequest(
            int version,
            @NonNull String userId
    ) {

        return !isFinishing()
                && !isDestroyed()
                && !isRedirectingToLogin
                && version == loadRequestVersion
                && sessionManager.isCustomer()
                && sessionManager.hasAuthenticatedSession()
                && userId.equals(sessionManager.getUserId());
    }

    private boolean isCurrentFavoriteRequest(
            int version,
            @NonNull String userId
    ) {

        return isCurrentRequest(
                loadRequestVersion,
                userId
        )
                && version == favoriteRequestVersion
                && isReady;
    }

    @Nullable
    private String normalizeId(
            @Nullable String value
    ) {

        return isBlank(value)
                ? null
                : value.trim();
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

    private void showToast(
            @NonNull String message
    ) {

        Toast.makeText(
                this,
                message,
                Toast.LENGTH_SHORT
        ).show();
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

    private void showErrorAndFinish(
            @NonNull String message
    ) {

        showToast(message);

        finish();
    }
}