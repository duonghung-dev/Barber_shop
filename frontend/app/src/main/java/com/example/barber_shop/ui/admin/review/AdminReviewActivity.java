package com.example.barber_shop.ui.admin.review;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputFilter;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.dto.response.BarberResponse;
import com.example.barber_shop.data.remote.dto.response.BookingResponse;
import com.example.barber_shop.data.remote.dto.response.BranchResponse;
import com.example.barber_shop.data.remote.dto.response.ReviewResponse;
import com.example.barber_shop.data.remote.dto.response.ServiceResponse;
import com.example.barber_shop.data.remote.dto.response.UserProfileResponse;
import com.example.barber_shop.data.repository.AdminBarberRemoteRepository;
import com.example.barber_shop.data.repository.AdminBookingRemoteRepository;
import com.example.barber_shop.data.repository.AdminBranchRemoteRepository;
import com.example.barber_shop.data.repository.AdminCustomerRemoteRepository;
import com.example.barber_shop.data.repository.AdminReviewRemoteRepository;
import com.example.barber_shop.data.repository.AdminServiceRemoteRepository;
import com.example.barber_shop.ui.admin.booking.AdminBookingDetailActivity;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

public class AdminReviewActivity extends AppCompatActivity {

    private static final String STATUS_ALL = "ALL";

    private static final String STATE_SESSION = "admin_review_session";
    private static final String STATE_SEARCH = "admin_review_search";
    private static final String STATE_STATUS = "admin_review_status";
    private static final String STATE_STARS = "admin_review_stars";
    private static final String STATE_BRANCH = "admin_review_branch";
    private static final String STATE_BARBER = "admin_review_barber";
    private static final String STATE_SERVICE = "admin_review_service";
    private static final String STATE_CUSTOMER = "admin_review_customer";
    private static final String STATE_BOOKING = "admin_review_booking";
    private static final String STATE_DISTRIBUTION = "admin_review_distribution";

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private final List<ReviewResponse> allReviews =
            new ArrayList<>();

    private final List<UserProfileResponse> customers =
            new ArrayList<>();

    private final List<BranchResponse> branches =
            new ArrayList<>();

    private final List<BarberResponse> barbers =
            new ArrayList<>();

    private final List<ServiceResponse> services =
            new ArrayList<>();

    private final Map<String, String> referenceErrors =
            new LinkedHashMap<>();

    private SessionManager sessionManager;

    private SessionManager.SessionSnapshot screenSession;

    private AdminReviewAdapter reviewAdapter;

    private TextInputEditText edtSearch;

    private MaterialAutoCompleteTextView actStatusFilter;

    private MaterialAutoCompleteTextView actStarFilter;

    private RecyclerView recyclerReviews;

    @Nullable
    private AlertDialog activeDialog;

    private String searchQuery = "";

    private String selectedStatus = STATUS_ALL;

    private int selectedStars = 0;

    @Nullable
    private String selectedBranchId;

    @Nullable
    private String selectedBarberId;

    @Nullable
    private String selectedServiceId;

    @Nullable
    private String selectedCustomerId;

    @Nullable
    private String selectedBookingId;

    private int requestVersion;

    private int remainingReferences;

    private boolean initialized;

    private boolean hasResumedOnce;

    private boolean redirectingToLogin;

    private boolean loading;

    private boolean dataReady;

    private boolean loadingDetail;

    private boolean processingModeration;

    private boolean verificationRequired;

    private boolean distributionExpanded;

    private boolean updatingControls;

    private enum ContentState {
        LOADING,
        LIST,
        EMPTY,
        ERROR
    }

    private static final class FilterOption {

        @Nullable
        private final String id;

        private final String label;

        private FilterOption(
                @Nullable String id,
                @NonNull String label
        ) {
            this.id = id;
            this.label = label;
        }

        @NonNull
        @Override
        public String toString() {
            return label;
        }
    }

    @Override
    protected void onCreate(
            @Nullable Bundle savedInstanceState
    ) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);

        screenSession = sessionManager.getSessionSnapshot();

        if (!ensureAdminSession()) {
            return;
        }

        restoreFilterState(savedInstanceState);

        EdgeToEdge.enable(this);

        setContentView(R.layout.activity_admin_review);

        setupWindowInsets();

        initViews();

        setupRecyclerView();

        setupFilters();

        setupListeners();

        setupBackHandler();

        updatingControls = true;

        edtSearch.setText(searchQuery);

        updateFilterLabels();

        updatingControls = false;

        initialized = true;

        loadReviews();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (!initialized
                || redirectingToLogin
                || !ensureAdminSession()) {
            return;
        }

        if (hasResumedOnce
                && !isBusy()
                && activeDialog == null) {

            loadReviews();
        }

        hasResumedOnce = true;
    }

    private void setupWindowInsets() {

        View root = findViewById(R.id.adminReviewRoot);

        int left = root.getPaddingLeft();
        int top = root.getPaddingTop();
        int right = root.getPaddingRight();
        int bottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (view, insets) -> {

                    Insets bars = insets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
                                    | WindowInsetsCompat.Type.ime()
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

        edtSearch = findViewById(
                R.id.edtAdminReviewSearch
        );

        actStatusFilter = findViewById(
                R.id.actAdminReviewRatingType
        );

        actStarFilter = findViewById(
                R.id.actAdminReviewStarFilter
        );

        recyclerReviews = findViewById(
                R.id.recyclerAdminReviews
        );

        edtSearch.setSaveEnabled(false);

        actStatusFilter.setSaveEnabled(false);

        actStarFilter.setSaveEnabled(false);
    }

    private void setupRecyclerView() {

        reviewAdapter = new AdminReviewAdapter(
                this::openBookingDetail,
                this::openReviewDetail
        );

        recyclerReviews.setLayoutManager(
                new LinearLayoutManager(this)
        );

        recyclerReviews.setAdapter(reviewAdapter);

        recyclerReviews.setHasFixedSize(false);

        reviewAdapter.setInteractionEnabled(false);
    }

    private void setupFilters() {

        String[] statusLabels = {
                "Tất cả trạng thái",
                "Đang công khai",
                "Đã bị ẩn"
        };

        String[] statusValues = {
                STATUS_ALL,
                ReviewResponse.STATUS_VISIBLE,
                ReviewResponse.STATUS_HIDDEN
        };

        actStatusFilter.setAdapter(
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_dropdown_item_1line,
                        statusLabels
                )
        );

        actStatusFilter.setOnItemClickListener(
                (parent, view, position, id) -> {

                    if (!canUseFilters()) {
                        updateFilterLabels();
                        return;
                    }

                    if (position >= 0
                            && position < statusValues.length) {

                        selectedStatus = statusValues[position];

                        updateFilterLabels();

                        applyFilters();
                    }
                }
        );

        String[] starLabels = {
                "Tất cả số sao",
                "5 sao",
                "4 sao",
                "3 sao",
                "2 sao",
                "1 sao"
        };

        actStarFilter.setAdapter(
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_dropdown_item_1line,
                        starLabels
                )
        );

        actStarFilter.setOnItemClickListener(
                (parent, view, position, id) -> {

                    if (!canUseFilters()) {
                        updateFilterLabels();
                        return;
                    }

                    if (position >= 0 && position <= 5) {

                        selectedStars = position == 0
                                ? 0
                                : 6 - position;

                        updateFilterLabels();

                        applyFilters();
                    }
                }
        );
    }

    private void setupListeners() {

        MaterialToolbar toolbar = findViewById(
                R.id.toolbarAdminReview
        );

        toolbar.setNavigationOnClickListener(
                view -> handleBack()
        );

        edtSearch.addTextChangedListener(
                new TextWatcher() {

                    @Override
                    public void beforeTextChanged(
                            CharSequence s,
                            int start,
                            int count,
                            int after
                    ) {
                    }

                    @Override
                    public void onTextChanged(
                            CharSequence s,
                            int start,
                            int before,
                            int count
                    ) {
                        if (updatingControls) {
                            return;
                        }

                        searchQuery = s == null
                                ? ""
                                : s.toString();

                        if (canUseFilters()) {
                            applyFilters();
                        }
                    }

                    @Override
                    public void afterTextChanged(
                            Editable s
                    ) {
                    }
                }
        );

        edtSearch.setOnEditorActionListener(
                (view, actionId, event) -> {

                    if (actionId == EditorInfo.IME_ACTION_SEARCH) {

                        hideKeyboard();

                        edtSearch.clearFocus();

                        return true;
                    }

                    return false;
                }
        );

        view(R.id.btnAdminReviewRefresh)
                .setOnClickListener(v -> loadReviews());

        view(R.id.btnAdminReviewRetry)
                .setOnClickListener(v -> loadReviews());

        view(R.id.btnAdminReviewResetFilters)
                .setOnClickListener(v -> resetFilters());

        view(R.id.btnAdminReviewAdvancedFilters)
                .setOnClickListener(v -> showAdvancedFilters());

        view(R.id.btnAdminReviewToggleDistribution)
                .setOnClickListener(v -> {

                    if (!canUseFilters()) {
                        return;
                    }

                    distributionExpanded = !distributionExpanded;

                    updateDistributionVisibility();
                });
    }

    private void setupBackHandler() {

        getOnBackPressedDispatcher().addCallback(
                this,
                new OnBackPressedCallback(true) {

                    @Override
                    public void handleOnBackPressed() {
                        handleBack();
                    }
                }
        );
    }

    private void handleBack() {

        if (processingModeration) {

            showMessage(
                    "Đang xử lý kiểm duyệt đánh giá."
            );

            return;
        }

        finish();
    }

    private void loadReviews() {

        if (isBusy()
                || activeDialog != null
                || !ensureAdminSession()) {

            return;
        }

        int version = ++requestVersion;

        hideKeyboard();

        edtSearch.clearFocus();

        loading = true;

        dataReady = false;

        allReviews.clear();

        clearReferenceData();

        reviewAdapter.clearReviews();

        reviewAdapter.setInteractionEnabled(false);

        clearStatistics();

        visible(
                R.id.cardAdminReviewActiveFilters,
                false
        );

        visible(
                R.id.cardAdminReviewReferenceWarning,
                false
        );

        text(R.id.txtAdminReviewResultCount)
                .setText("Đang tải đánh giá...");

        text(R.id.txtAdminReviewLoadingMessage)
                .setText("Đang tải danh sách đánh giá...");

        setContentState(ContentState.LOADING);

        updateControlAvailability();

        AdminReviewRemoteRepository.getAllReviews(
                this,
                new AdminReviewRemoteRepository
                        .ResultCallback<List<ReviewResponse>>() {

                    @Override
                    public void onSuccess(
                            @NonNull List<ReviewResponse> data
                    ) {
                        if (!canHandleResult(version)) {
                            return;
                        }

                        allReviews.clear();

                        allReviews.addAll(data);

                        sortReviews();

                        if (allReviews.isEmpty()) {

                            finishLoading(version);

                            return;
                        }

                        loadReferenceData(version);
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canHandleResult(version)) {
                            return;
                        }

                        showLoadError(message);
                    }
                }
        );
    }

    private void sortReviews() {

        allReviews.sort(
                (first, second) -> {

                    Long firstTime =
                            first.getCreatedAtTimestamp();

                    Long secondTime =
                            second.getCreatedAtTimestamp();

                    long a = firstTime == null
                            ? Long.MIN_VALUE
                            : firstTime;

                    long b = secondTime == null
                            ? Long.MIN_VALUE
                            : secondTime;

                    int result = Long.compare(b, a);

                    if (result != 0) {
                        return result;
                    }

                    return first.getId().compareToIgnoreCase(
                            second.getId()
                    );
                }
        );
    }

    private void loadReferenceData(
            int version
    ) {
        if (!canHandleResult(version)) {
            return;
        }

        remainingReferences = 4;

        text(R.id.txtAdminReviewLoadingMessage)
                .setText(
                        "Đang tải thông tin khách hàng, "
                                + "chi nhánh, Barber và dịch vụ..."
                );

        loadCustomers(version);

        loadBranches(version);

        loadBarbers(version);

        loadServices(version);
    }

    private void loadCustomers(
            int version
    ) {
        AdminCustomerRemoteRepository.getAllCustomers(
                this,
                new AdminCustomerRemoteRepository
                        .ResultCallback<List<UserProfileResponse>>() {

                    @Override
                    public void onSuccess(
                            @NonNull List<UserProfileResponse> data
                    ) {
                        if (!canHandleResult(version)) {
                            return;
                        }

                        customers.clear();

                        customers.addAll(data);

                        finishReference(
                                version,
                                "Khách hàng",
                                null
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        finishReference(
                                version,
                                "Khách hàng",
                                message
                        );
                    }
                }
        );
    }

    private void loadBranches(
            int version
    ) {
        AdminBranchRemoteRepository.getBranches(
                this,
                null,
                AdminBranchRemoteRepository.STATUS_ALL,
                new AdminBranchRemoteRepository
                        .ResultCallback<List<BranchResponse>>() {

                    @Override
                    public void onSuccess(
                            @NonNull List<BranchResponse> data
                    ) {
                        if (!canHandleResult(version)) {
                            return;
                        }

                        branches.clear();

                        branches.addAll(data);

                        finishReference(
                                version,
                                "Chi nhánh",
                                null
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        finishReference(
                                version,
                                "Chi nhánh",
                                message
                        );
                    }
                }
        );
    }

    private void loadBarbers(
            int version
    ) {
        AdminBarberRemoteRepository.getBarbers(
                this,
                null,
                null,
                null,
                AdminBarberRemoteRepository.STATUS_ALL,
                new AdminBarberRemoteRepository
                        .ResultCallback<List<BarberResponse>>() {

                    @Override
                    public void onSuccess(
                            @NonNull List<BarberResponse> data
                    ) {
                        if (!canHandleResult(version)) {
                            return;
                        }

                        barbers.clear();

                        barbers.addAll(data);

                        finishReference(
                                version,
                                "Barber",
                                null
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        finishReference(
                                version,
                                "Barber",
                                message
                        );
                    }
                }
        );
    }

    private void loadServices(
            int version
    ) {
        AdminServiceRemoteRepository.getAllServices(
                this,
                new AdminServiceRemoteRepository
                        .ResultCallback<List<ServiceResponse>>() {

                    @Override
                    public void onSuccess(
                            @NonNull List<ServiceResponse> data
                    ) {
                        if (!canHandleResult(version)) {
                            return;
                        }

                        services.clear();

                        services.addAll(data);

                        finishReference(
                                version,
                                "Dịch vụ",
                                null
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        finishReference(
                                version,
                                "Dịch vụ",
                                message
                        );
                    }
                }
        );
    }

    private void finishReference(
            int version,
            @NonNull String source,
            @Nullable String error
    ) {
        if (!canHandleResult(version)
                || !loading
                || remainingReferences <= 0) {

            return;
        }

        if (error != null) {

            referenceErrors.put(source, error);
        }

        remainingReferences--;

        if (remainingReferences == 0) {

            finishLoading(version);
        }
    }

    private void finishLoading(
            int version
    ) {
        if (!canHandleResult(version)) {
            return;
        }

        loading = false;

        dataReady = true;

        verificationRequired = false;

        reviewAdapter.updateReferenceData(
                customers,
                branches,
                barbers,
                services
        );

        visible(
                R.id.layoutAdminReviewVisibilitySummary,
                true
        );

        visible(
                R.id.btnAdminReviewToggleDistribution,
                true
        );

        visible(
                R.id.btnAdminReviewAdvancedFilters,
                true
        );

        updateStatistics();

        updateReferenceWarning();

        updateDistributionVisibility();

        applyFilters();

        updateControlAvailability();
    }

    private void clearReferenceData() {

        customers.clear();

        branches.clear();

        barbers.clear();

        services.clear();

        referenceErrors.clear();

        remainingReferences = 0;

        reviewAdapter.clearReferenceData();
    }

    private void updateReferenceWarning() {

        List<String> warnings = new ArrayList<>();

        for (Map.Entry<String, String> entry
                : referenceErrors.entrySet()) {

            warnings.add(
                    entry.getKey()
                            + ": "
                            + entry.getValue()
            );
        }

        boolean missingReference = false;

        for (ReviewResponse review : allReviews) {

            if (!reviewAdapter.hasCustomerReference(
                    review.getCustomerId()
            )
                    || !reviewAdapter.hasBranchReference(
                    review.getBranchId()
            )
                    || !reviewAdapter.hasBarberReference(
                    review.getBarberId()
            )
                    || !reviewAdapter.hasServiceReference(
                    review.getServiceId()
            )) {

                missingReference = true;

                break;
            }
        }

        if (missingReference) {

            warnings.add(
                    "Một số thông tin tham chiếu chưa xác định. "
                            + "Bạn vẫn có thể tìm kiếm và lọc theo UUID."
            );
        }

        text(R.id.txtAdminReviewReferenceWarning)
                .setText(
                        android.text.TextUtils.join(
                                "\n",
                                warnings
                        )
                );

        visible(
                R.id.cardAdminReviewReferenceWarning,
                !warnings.isEmpty()
        );
    }

    private void updateStatistics() {

        int total = allReviews.size();

        int visibleCount = 0;

        int hiddenCount = 0;

        long totalRating = 0L;

        long visibleRating = 0L;

        int[] starCounts = new int[6];

        for (ReviewResponse review : allReviews) {

            int rating = review.getRating();

            if (rating >= 1 && rating <= 5) {

                totalRating += rating;

                starCounts[rating]++;
            }

            if (review.isVisible()) {

                visibleCount++;

                visibleRating += rating;

            } else if (review.isHidden()) {

                hiddenCount++;
            }
        }

        text(R.id.txtAdminReviewTotalCount)
                .setText(String.valueOf(total));

        text(R.id.txtAdminReviewBarberAverage)
                .setText(
                        formatAverage(
                                totalRating,
                                total
                        )
                );

        text(R.id.txtAdminReviewServiceAverage)
                .setText(
                        formatAverage(
                                visibleRating,
                                visibleCount
                        )
                );

        text(R.id.txtAdminReviewVisibleCount)
                .setText(String.valueOf(visibleCount));

        text(R.id.txtAdminReviewHiddenCount)
                .setText(String.valueOf(hiddenCount));

        text(R.id.txtAdminReviewFiveStarCount)
                .setText(String.valueOf(starCounts[5]));

        text(R.id.txtAdminReviewFourStarCount)
                .setText(String.valueOf(starCounts[4]));

        text(R.id.txtAdminReviewThreeStarCount)
                .setText(String.valueOf(starCounts[3]));

        text(R.id.txtAdminReviewTwoStarCount)
                .setText(String.valueOf(starCounts[2]));

        text(R.id.txtAdminReviewOneStarCount)
                .setText(String.valueOf(starCounts[1]));

        text(R.id.txtAdminReviewLowRatingCount)
                .setText(
                        "Đánh giá 1–2 sao: "
                                + (starCounts[1] + starCounts[2])
                );

        text(R.id.txtAdminReviewSummaryScope)
                .setText("Tất cả");
    }

    @NonNull
    private String formatAverage(
            long sum,
            int count
    ) {
        if (count <= 0) {
            return "—";
        }

        return String.format(
                VIETNAM_LOCALE,
                "%.2f",
                (double) sum / count
        );
    }

    private void clearStatistics() {

        int[] ids = {
                R.id.txtAdminReviewTotalCount,
                R.id.txtAdminReviewBarberAverage,
                R.id.txtAdminReviewServiceAverage,
                R.id.txtAdminReviewVisibleCount,
                R.id.txtAdminReviewHiddenCount,
                R.id.txtAdminReviewFiveStarCount,
                R.id.txtAdminReviewFourStarCount,
                R.id.txtAdminReviewThreeStarCount,
                R.id.txtAdminReviewTwoStarCount,
                R.id.txtAdminReviewOneStarCount
        };

        for (int id : ids) {

            text(id).setText("—");
        }

        text(R.id.txtAdminReviewLowRatingCount)
                .setText("Đánh giá 1–2 sao: —");

        visible(
                R.id.layoutAdminReviewDistribution,
                false
        );
    }

    private void updateDistributionVisibility() {

        visible(
                R.id.layoutAdminReviewDistribution,
                dataReady && distributionExpanded
        );

        text(R.id.btnAdminReviewToggleDistribution)
                .setText(
                        distributionExpanded
                                ? "Thu gọn phân bố số sao"
                                : "Xem phân bố số sao"
                );
    }

    private void applyFilters() {

        if (!dataReady
                || loading
                || !ensureAdminSession()) {

            return;
        }

        String keyword = normalizeSearch(searchQuery);

        List<ReviewResponse> filteredReviews =
                new ArrayList<>();

        for (ReviewResponse review : allReviews) {

            if (!STATUS_ALL.equals(selectedStatus)
                    && !selectedStatus.equals(
                    review.getStatus()
            )) {

                continue;
            }

            if (selectedStars > 0
                    && review.getRating() != selectedStars) {

                continue;
            }

            if (!matchesOptionalId(
                    selectedBranchId,
                    review.getBranchId()
            )
                    || !matchesOptionalId(
                    selectedBarberId,
                    review.getBarberId()
            )
                    || !matchesOptionalId(
                    selectedServiceId,
                    review.getServiceId()
            )
                    || !matchesOptionalId(
                    selectedCustomerId,
                    review.getCustomerId()
            )
                    || !matchesOptionalId(
                    selectedBookingId,
                    review.getBookingId()
            )) {

                continue;
            }

            if (!matchesSearch(review, keyword)) {

                continue;
            }

            filteredReviews.add(review);
        }

        reviewAdapter.updateReviews(filteredReviews);

        text(R.id.txtAdminReviewResultCount)
                .setText(
                        "Hiển thị "
                                + filteredReviews.size()
                                + "/"
                                + allReviews.size()
                                + " đánh giá"
                );

        updateActiveFilters();

        if (filteredReviews.isEmpty()) {

            boolean filtered = hasFilters();

            text(R.id.txtAdminReviewEmptyTitle)
                    .setText(
                            filtered
                                    ? "Không tìm thấy đánh giá"
                                    : "Chưa có đánh giá"
                    );

            text(R.id.txtAdminReviewEmptyMessage)
                    .setText(
                            filtered
                                    ? "Không có đánh giá phù hợp "
                                      + "với từ khóa hoặc bộ lọc."
                                    : "Đánh giá của khách hàng "
                                      + "sẽ xuất hiện tại đây."
                    );

            setContentState(ContentState.EMPTY);

        } else {

            setContentState(ContentState.LIST);
        }

        updateControlAvailability();
    }

    private boolean matchesSearch(
            @NonNull ReviewResponse review,
            @NonNull String keyword
    ) {
        if (keyword.isEmpty()) {

            return true;
        }

        String searchable =
                safeText(review.getId())
                        + " "
                        + safeText(review.getBookingId())
                        + " "
                        + safeText(review.getCustomerId())
                        + " "
                        + safeText(review.getBranchId())
                        + " "
                        + safeText(review.getBarberId())
                        + " "
                        + safeText(review.getServiceId())
                        + " "
                        + safeText(review.getComment())
                        + " "
                        + reviewAdapter.resolveCustomerName(
                        review.getCustomerId()
                )
                        + " "
                        + reviewAdapter.resolveCustomerEmail(
                        review.getCustomerId()
                )
                        + " "
                        + reviewAdapter.resolveCustomerPhone(
                        review.getCustomerId()
                )
                        + " "
                        + reviewAdapter.resolveBranchName(
                        review.getBranchId()
                )
                        + " "
                        + reviewAdapter.resolveBarberName(
                        review.getBarberId()
                )
                        + " "
                        + reviewAdapter.resolveServiceName(
                        review.getServiceId()
                );

        String normalized =
                normalizeSearch(searchable);

        for (String token : keyword.split("\\s+")) {

            if (!normalized.contains(token)) {
                return false;
            }
        }

        return true;
    }

    private void showAdvancedFilters() {

        if (!canUseFilters()) {

            return;
        }

        hideKeyboard();

        LinearLayout content = createDialogContent();

        Spinner branchSpinner = addFilterSpinner(
                content,
                "Chi nhánh",
                createBranchOptions(),
                selectedBranchId
        );

        Spinner barberSpinner = addFilterSpinner(
                content,
                "Barber",
                createBarberOptions(),
                selectedBarberId
        );

        Spinner serviceSpinner = addFilterSpinner(
                content,
                "Dịch vụ",
                createServiceOptions(),
                selectedServiceId
        );

        TextInputLayout customerInput =
                addTextInput(
                        content,
                        "UUID khách hàng",
                        selectedCustomerId,
                        36
                );

        TextInputLayout bookingInput =
                addTextInput(
                        content,
                        "UUID lịch hẹn",
                        selectedBookingId,
                        36
                );

        AlertDialog dialog =
                new MaterialAlertDialogBuilder(this)
                        .setTitle("Bộ lọc nâng cao")
                        .setView(createScrollView(content))
                        .setNegativeButton("Hủy", null)
                        .setNeutralButton("Xóa lọc", null)
                        .setPositiveButton("Áp dụng", null)
                        .create();

        showTrackedDialog(dialog);

        dialog.getButton(
                AlertDialog.BUTTON_NEUTRAL
        ).setOnClickListener(v -> {

            branchSpinner.setSelection(0);

            barberSpinner.setSelection(0);

            serviceSpinner.setSelection(0);

            customerInput.getEditText().setText("");

            bookingInput.getEditText().setText("");

            customerInput.setError(null);

            bookingInput.setError(null);
        });

        dialog.getButton(
                AlertDialog.BUTTON_POSITIVE
        ).setOnClickListener(v -> {

            if (!ensureAdminSession()) {
                return;
            }

            String customerId = readInput(customerInput);

            String bookingId = readInput(bookingInput);

            boolean valid = true;

            customerInput.setError(null);

            bookingInput.setError(null);

            if (!customerId.isEmpty()
                    && !ReviewResponse.isValidUuid(customerId)) {

                customerInput.setError(
                        "UUID khách hàng không hợp lệ."
                );

                valid = false;
            }

            if (!bookingId.isEmpty()
                    && !ReviewResponse.isValidUuid(bookingId)) {

                bookingInput.setError(
                        "UUID lịch hẹn không hợp lệ."
                );

                valid = false;
            }

            if (!valid) {

                return;
            }

            selectedBranchId =
                    getSelectedOptionId(branchSpinner);

            selectedBarberId =
                    getSelectedOptionId(barberSpinner);

            selectedServiceId =
                    getSelectedOptionId(serviceSpinner);

            selectedCustomerId =
                    AdminReviewAdapter.normalizeId(customerId);

            selectedBookingId =
                    AdminReviewAdapter.normalizeId(bookingId);

            dialog.dismiss();

            applyFilters();
        });
    }

    @NonNull
    private List<FilterOption> createBranchOptions() {

        Map<String, String> options =
                new LinkedHashMap<>();

        for (BranchResponse branch : branches) {

            if (branch != null) {

                putOption(
                        options,
                        branch.getId(),
                        branch.getName()
                );
            }
        }

        for (ReviewResponse review : allReviews) {

            putOptionIfMissing(
                    options,
                    review.getBranchId(),
                    reviewAdapter.resolveBranchName(
                            review.getBranchId()
                    )
            );
        }

        putOptionIfMissing(
                options,
                selectedBranchId,
                selectedBranchId
        );

        return buildOptions(
                options,
                "Tất cả chi nhánh"
        );
    }

    @NonNull
    private List<FilterOption> createBarberOptions() {

        Map<String, String> options =
                new LinkedHashMap<>();

        for (BarberResponse barber : barbers) {

            if (barber != null) {

                putOption(
                        options,
                        barber.getId(),
                        barber.getName()
                );
            }
        }

        for (ReviewResponse review : allReviews) {

            putOptionIfMissing(
                    options,
                    review.getBarberId(),
                    reviewAdapter.resolveBarberName(
                            review.getBarberId()
                    )
            );
        }

        putOptionIfMissing(
                options,
                selectedBarberId,
                selectedBarberId
        );

        return buildOptions(
                options,
                "Tất cả Barber"
        );
    }

    @NonNull
    private List<FilterOption> createServiceOptions() {

        Map<String, String> options =
                new LinkedHashMap<>();

        for (ServiceResponse service : services) {

            if (service != null) {

                putOption(
                        options,
                        service.getId(),
                        service.getName()
                );
            }
        }

        for (ReviewResponse review : allReviews) {

            putOptionIfMissing(
                    options,
                    review.getServiceId(),
                    reviewAdapter.resolveServiceName(
                            review.getServiceId()
                    )
            );
        }

        putOptionIfMissing(
                options,
                selectedServiceId,
                selectedServiceId
        );

        return buildOptions(
                options,
                "Tất cả dịch vụ"
        );
    }

    private void putOption(
            @NonNull Map<String, String> options,
            @Nullable String id,
            @Nullable String label
    ) {
        String normalizedId =
                AdminReviewAdapter.normalizeId(id);

        if (normalizedId != null) {

            options.put(
                    normalizedId,
                    AdminReviewAdapter.displayText(
                            label,
                            normalizedId
                    )
            );
        }
    }

    private void putOptionIfMissing(
            @NonNull Map<String, String> options,
            @Nullable String id,
            @Nullable String label
    ) {
        String normalizedId =
                AdminReviewAdapter.normalizeId(id);

        if (normalizedId != null
                && !options.containsKey(normalizedId)) {

            putOption(options, normalizedId, label);
        }
    }

    @NonNull
    private List<FilterOption> buildOptions(
            @NonNull Map<String, String> values,
            @NonNull String allLabel
    ) {
        List<FilterOption> options =
                new ArrayList<>();

        options.add(
                new FilterOption(null, allLabel)
        );

        List<Map.Entry<String, String>> entries =
                new ArrayList<>(values.entrySet());

        entries.sort(
                (a, b) -> {

                    int result = a.getValue()
                            .compareToIgnoreCase(b.getValue());

                    return result != 0
                            ? result
                            : a.getKey().compareTo(b.getKey());
                }
        );

        for (Map.Entry<String, String> entry : entries) {

            options.add(
                    new FilterOption(
                            entry.getKey(),
                            entry.getValue()
                                    + " ("
                                    + entry.getKey().substring(0, 8)
                                    + ")"
                    )
            );
        }

        return options;
    }

    @NonNull
    private Spinner addFilterSpinner(
            @NonNull LinearLayout parent,
            @NonNull String label,
            @NonNull List<FilterOption> options,
            @Nullable String selectedId
    ) {
        TextView title = new TextView(this);

        title.setText(label);

        title.setTextColor(
                ContextCompat.getColor(
                        this,
                        R.color.text_primary
                )
        );

        title.setTextSize(13);

        title.setPadding(0, dp(12), 0, dp(6));

        parent.addView(title);

        Spinner spinner = new Spinner(this);

        ArrayAdapter<FilterOption> adapter =
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_spinner_item,
                        options
                );

        adapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );

        spinner.setAdapter(adapter);

        spinner.setMinimumHeight(dp(48));

        parent.addView(
                spinner,
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                )
        );

        int selectedPosition = 0;

        for (int i = 0; i < options.size(); i++) {

            if (Objects.equals(
                    selectedId,
                    options.get(i).id
            )) {

                selectedPosition = i;

                break;
            }
        }

        spinner.setSelection(selectedPosition);

        return spinner;
    }

    @Nullable
    private String getSelectedOptionId(
            @NonNull Spinner spinner
    ) {
        Object item = spinner.getSelectedItem();

        if (item instanceof FilterOption) {

            return ((FilterOption) item).id;
        }

        return null;
    }

    private void resetFilters() {

        if (!canUseFilters()) {

            return;
        }

        searchQuery = "";

        selectedStatus = STATUS_ALL;

        selectedStars = 0;

        selectedBranchId = null;

        selectedBarberId = null;

        selectedServiceId = null;

        selectedCustomerId = null;

        selectedBookingId = null;

        updatingControls = true;

        edtSearch.setText("");

        updateFilterLabels();

        updatingControls = false;

        hideKeyboard();

        edtSearch.clearFocus();

        applyFilters();
    }

    private void updateFilterLabels() {

        actStatusFilter.setText(
                STATUS_ALL.equals(selectedStatus)
                        ? "Tất cả trạng thái"
                        : AdminReviewAdapter.getStatusDisplayName(
                        selectedStatus
                ),
                false
        );

        actStarFilter.setText(
                selectedStars == 0
                        ? "Tất cả số sao"
                        : selectedStars + " sao",
                false
        );
    }

    private void updateActiveFilters() {

        List<String> labels = new ArrayList<>();

        if (!safeText(searchQuery).isEmpty()) {

            labels.add(
                    "Tìm kiếm: " + searchQuery.trim()
            );
        }

        if (!STATUS_ALL.equals(selectedStatus)) {

            labels.add(
                    AdminReviewAdapter.getStatusDisplayName(
                            selectedStatus
                    )
            );
        }

        if (selectedStars > 0) {

            labels.add(selectedStars + " sao");
        }

        if (selectedBranchId != null) {

            labels.add(
                    "Chi nhánh: "
                            + reviewAdapter.resolveBranchName(
                            selectedBranchId
                    )
            );
        }

        if (selectedBarberId != null) {

            labels.add(
                    "Barber: "
                            + reviewAdapter.resolveBarberName(
                            selectedBarberId
                    )
            );
        }

        if (selectedServiceId != null) {

            labels.add(
                    "Dịch vụ: "
                            + reviewAdapter.resolveServiceName(
                            selectedServiceId
                    )
            );
        }

        if (selectedCustomerId != null) {

            labels.add(
                    "Khách hàng: " + selectedCustomerId
            );
        }

        if (selectedBookingId != null) {

            labels.add(
                    "Booking: " + selectedBookingId
            );
        }

        text(R.id.txtAdminReviewActiveFilters)
                .setText(
                        android.text.TextUtils.join(
                                " • ",
                                labels
                        )
                );

        visible(
                R.id.cardAdminReviewActiveFilters,
                !labels.isEmpty()
        );
    }

    private boolean hasFilters() {

        return !safeText(searchQuery).isEmpty()
                || !STATUS_ALL.equals(selectedStatus)
                || selectedStars > 0
                || selectedBranchId != null
                || selectedBarberId != null
                || selectedServiceId != null
                || selectedCustomerId != null
                || selectedBookingId != null;
    }

    private void openReviewDetail(
            @NonNull ReviewResponse review
    ) {
        if (!canUseFilters()
                || !AdminReviewRemoteRepository
                .isValidReview(review)) {

            return;
        }

        hideKeyboard();

        String reviewId = review.getId();

        int version = ++requestVersion;

        loadingDetail = true;

        updateControlAvailability();

        AdminReviewRemoteRepository.getReviewById(
                this,
                reviewId,
                new AdminReviewRemoteRepository
                        .ResultCallback<ReviewResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull ReviewResponse latest
                    ) {
                        if (!canHandleResult(version)) {
                            return;
                        }

                        loadingDetail = false;

                        if (!latest.matchesId(reviewId)) {

                            updateControlAvailability();

                            showMessage(
                                    "Dữ liệu đánh giá không khớp."
                            );

                            return;
                        }

                        replaceReview(latest);

                        showReviewDetailDialog(latest);
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canHandleResult(version)) {
                            return;
                        }

                        loadingDetail = false;

                        updateControlAvailability();

                        showInformationDialog(
                                "Không thể tải đánh giá",
                                message
                        );
                    }
                }
        );
    }

    private void showReviewDetailDialog(
            @NonNull ReviewResponse review
    ) {
        if (!ensureAdminSession()) {

            return;
        }

        LinearLayout content = createDialogContent();

        addDetailRow(
                content,
                "Trạng thái",
                AdminReviewAdapter.getStatusDisplayName(
                        review.getStatus()
                ),
                AdminReviewAdapter.getStatusColor(
                        this,
                        review.getStatus()
                )
        );

        addDetailRow(
                content,
                "Điểm đánh giá",
                review.getRatingDisplayText()
                        + " – "
                        + review.getRatingDisplayName(),
                AdminReviewAdapter.getRatingColor(
                        this,
                        review.getRating()
                )
        );

        addDetailRow(
                content,
                "Khách hàng",
                reviewAdapter.resolveCustomerName(
                        review.getCustomerId()
                )
        );

        addDetailRow(
                content,
                "UUID khách hàng",
                review.getCustomerId()
        );

        addDetailRow(
                content,
                "Email",
                reviewAdapter.resolveCustomerEmail(
                        review.getCustomerId()
                )
        );

        addDetailRow(
                content,
                "Số điện thoại",
                reviewAdapter.resolveCustomerPhone(
                        review.getCustomerId()
                )
        );

        addDetailRow(
                content,
                "Chi nhánh",
                reviewAdapter.resolveBranchName(
                        review.getBranchId()
                )
        );

        addDetailRow(
                content,
                "Barber",
                reviewAdapter.resolveBarberName(
                        review.getBarberId()
                )
        );

        addDetailRow(
                content,
                "Dịch vụ",
                reviewAdapter.resolveServiceName(
                        review.getServiceId()
                )
        );

        addDetailRow(
                content,
                "Mã đánh giá",
                review.getId()
        );

        addDetailRow(
                content,
                "Mã lịch hẹn",
                review.getBookingId()
        );

        addDetailRow(
                content,
                "Ngày tạo",
                AdminReviewAdapter.formatDateTime(
                        review.getCreatedAtTimestamp()
                )
        );

        addDetailRow(
                content,
                "Cập nhật gần nhất",
                AdminReviewAdapter.formatDateTime(
                        review.getUpdatedAtTimestamp()
                )
        );

        addDetailRow(
                content,
                "Nhận xét của khách hàng",
                review.getCommentDisplayText()
        );

        if (review.hasModerationInformation()) {

            addDetailRow(
                    content,
                    "Lý do kiểm duyệt gần nhất",
                    AdminReviewAdapter.displayText(
                            review.getModerationReason(),
                            "Không có lý do."
                    )
            );

            addDetailRow(
                    content,
                    "Thời gian kiểm duyệt",
                    AdminReviewAdapter.formatDateTime(
                            review.getModeratedAtTimestamp()
                    )
            );

            addDetailRow(
                    content,
                    "Người kiểm duyệt",
                    AdminReviewAdapter.formatModerator(
                            review.getModeratedByUserId()
                    )
            );
        }

        addDetailRow(
                content,
                "Trạng thái công khai",
                AdminReviewAdapter.getStatusDescription(
                        review.getStatus()
                )
        );

        boolean hide = review.isVisible();

        AlertDialog dialog =
                new MaterialAlertDialogBuilder(this)
                        .setTitle("Chi tiết đánh giá")
                        .setView(createScrollView(content))
                        .setNegativeButton("Đóng", null)
                        .setNeutralButton("Xem lịch hẹn", null)
                        .setPositiveButton(
                                hide
                                        ? "Ẩn đánh giá"
                                        : "Khôi phục",
                                null
                        )
                        .create();

        showTrackedDialog(dialog);

        dialog.getButton(
                AlertDialog.BUTTON_NEUTRAL
        ).setOnClickListener(v -> {

            dialog.dismiss();

            openBookingDetail(review);
        });

        dialog.getButton(
                AlertDialog.BUTTON_POSITIVE
        ).setOnClickListener(v -> {

            dialog.dismiss();

            showModerationDialog(review);
        });

        dialog.getButton(
                AlertDialog.BUTTON_POSITIVE
        ).setEnabled(!verificationRequired);

        if (hide) {

            dialog.getButton(
                    AlertDialog.BUTTON_POSITIVE
            ).setTextColor(
                    ContextCompat.getColor(
                            this,
                            R.color.error
                    )
            );
        }
    }

    private void showModerationDialog(
            @NonNull ReviewResponse review
    ) {
        if (!canUseFilters()
                || verificationRequired
                || !review.isValid()) {

            return;
        }

        boolean hide = review.isVisible();

        String targetStatus = hide
                ? ReviewResponse.STATUS_HIDDEN
                : ReviewResponse.STATUS_VISIBLE;

        LinearLayout content = createDialogContent();

        addDetailRow(
                content,
                "Khách hàng",
                reviewAdapter.resolveCustomerName(
                        review.getCustomerId()
                )
        );

        addDetailRow(
                content,
                "Điểm đánh giá",
                review.getRatingDisplayText()
        );

        addDetailRow(
                content,
                "Nội dung xác nhận",
                hide
                        ? "Đánh giá sẽ không còn xuất hiện "
                          + "trong danh sách công khai và không được "
                          + "tính vào điểm đánh giá công khai. "
                          + "Nội dung gốc vẫn được giữ lại."
                        : "Đánh giá sẽ được hiển thị công khai "
                          + "và được tính lại vào điểm đánh giá công khai."
        );

        TextInputLayout reasonInput =
                addTextInput(
                        content,
                        hide
                                ? "Lý do ẩn đánh giá *"
                                : "Lý do khôi phục (không bắt buộc)",
                        null,
                        AdminReviewRemoteRepository
                                .MAX_MODERATION_REASON_LENGTH
                );

        reasonInput.setCounterEnabled(true);

        reasonInput.setCounterMaxLength(
                AdminReviewRemoteRepository
                        .MAX_MODERATION_REASON_LENGTH
        );

        EditText reasonEditText =
                reasonInput.getEditText();

        reasonEditText.setSingleLine(false);

        reasonEditText.setInputType(
                android.text.InputType.TYPE_CLASS_TEXT
                        | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
                        | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        );

        reasonEditText.setMinLines(3);

        reasonEditText.setMaxLines(6);

        AlertDialog dialog =
                new MaterialAlertDialogBuilder(this)
                        .setTitle(
                                hide
                                        ? "Ẩn đánh giá"
                                        : "Khôi phục đánh giá"
                        )
                        .setView(createScrollView(content))
                        .setNegativeButton("Hủy", null)
                        .setPositiveButton("Xác nhận", null)
                        .create();

        showTrackedDialog(dialog);

        if (hide) {

            dialog.getButton(
                    AlertDialog.BUTTON_POSITIVE
            ).setTextColor(
                    ContextCompat.getColor(
                            this,
                            R.color.error
                    )
            );
        }

        dialog.getButton(
                AlertDialog.BUTTON_POSITIVE
        ).setOnClickListener(v -> {

            if (!ensureAdminSession()) {

                return;
            }

            String reason = readInput(reasonInput);

            reasonInput.setError(null);

            if (hide && reason.isEmpty()) {

                reasonInput.setError(
                        "Vui lòng nhập lý do ẩn đánh giá."
                );

                return;
            }

            if (reason.length()
                    > AdminReviewRemoteRepository
                    .MAX_MODERATION_REASON_LENGTH) {

                reasonInput.setError(
                        "Lý do không được vượt quá 500 ký tự."
                );

                return;
            }

            if (reason.indexOf('\0') >= 0) {

                reasonInput.setError(
                        "Lý do chứa ký tự không hợp lệ."
                );

                return;
            }

            dialog.dismiss();

            beginModeration(
                    review,
                    targetStatus,
                    reason.isEmpty()
                            ? null
                            : reason
            );
        });
    }

    private void beginModeration(
            @NonNull ReviewResponse expected,
            @NonNull String targetStatus,
            @Nullable String reason
    ) {
        if (!canUseFilters()
                || verificationRequired
                || !expected.isValid()
                || !AdminReviewRemoteRepository
                .isValidStatus(targetStatus)
                || targetStatus.equals(expected.getStatus())) {

            return;
        }

        processingModeration = true;

        int version = ++requestVersion;

        updateControlAvailability();

        AdminReviewRemoteRepository.getReviewById(
                this,
                expected.getId(),
                new AdminReviewRemoteRepository
                        .ResultCallback<ReviewResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull ReviewResponse latest
                    ) {
                        if (!canHandleResult(version)) {

                            return;
                        }

                        if (!latest.matchesId(expected.getId())) {

                            finishModerationFailure(
                                    "Dữ liệu đánh giá không khớp.",
                                    true
                            );

                            return;
                        }

                        if (targetStatus.equals(latest.getStatus())) {

                            processingModeration = false;

                            replaceReview(latest);

                            showMessage(
                                    "Đánh giá đã ở trạng thái yêu cầu."
                            );

                            loadReviews();

                            return;
                        }

                        if (!hasSameReviewVersion(
                                expected,
                                latest
                        )) {

                            processingModeration = false;

                            replaceReview(latest);

                            finishModerationFailure(
                                    "Đánh giá đã thay đổi kể từ "
                                            + "lần kiểm tra trước. "
                                            + "Vui lòng xem lại thông tin.",
                                    false
                            );

                            return;
                        }

                        sendModeration(
                                version,
                                latest.getId(),
                                targetStatus,
                                reason
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canHandleResult(version)) {

                            return;
                        }

                        finishModerationFailure(
                                "Không thể kiểm tra trạng thái "
                                        + "mới nhất.\n"
                                        + message,
                                false
                        );
                    }
                }
        );
    }

    private boolean hasSameReviewVersion(
            @NonNull ReviewResponse expected,
            @NonNull ReviewResponse latest
    ) {
        return expected.matchesId(latest.getId())
                && Objects.equals(
                expected.getStatus(),
                latest.getStatus()
        )
                && Objects.equals(
                expected.getUpdatedAt(),
                latest.getUpdatedAt()
        )
                && Objects.equals(
                expected.getComment(),
                latest.getComment()
        )
                && expected.getRating() == latest.getRating()
                && sameId(
                expected.getBookingId(),
                latest.getBookingId()
        )
                && sameId(
                expected.getCustomerId(),
                latest.getCustomerId()
        )
                && sameId(
                expected.getBarberId(),
                latest.getBarberId()
        )
                && sameId(
                expected.getBranchId(),
                latest.getBranchId()
        )
                && sameId(
                expected.getServiceId(),
                latest.getServiceId()
        )
                && Objects.equals(
                expected.getModerationReason(),
                latest.getModerationReason()
        )
                && Objects.equals(
                expected.getModeratedAt(),
                latest.getModeratedAt()
        )
                && Objects.equals(
                expected.getModeratedByUserId(),
                latest.getModeratedByUserId()
        );
    }

    private void sendModeration(
            int version,
            @NonNull String reviewId,
            @NonNull String targetStatus,
            @Nullable String reason
    ) {
        if (!canHandleResult(version)) {

            return;
        }

        AdminReviewRemoteRepository.moderateReview(
                this,
                reviewId,
                targetStatus,
                reason,
                new AdminReviewRemoteRepository
                        .MutationCallback<ReviewResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull ReviewResponse updated
                    ) {
                        if (!canHandleResult(version)) {

                            return;
                        }

                        if (!updated.matchesId(reviewId)
                                || !targetStatus.equals(
                                updated.getStatus()
                        )) {

                            finishModerationFailure(
                                    "Kết quả kiểm duyệt không khớp "
                                            + "với yêu cầu.",
                                    true
                            );

                            return;
                        }

                        processingModeration = false;

                        verificationRequired = false;

                        replaceReview(updated);

                        showMessage(
                                updated.isHidden()
                                        ? "Ẩn đánh giá thành công."
                                        : "Khôi phục đánh giá thành công."
                        );

                        loadReviews();
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canHandleResult(version)) {

                            return;
                        }

                        finishModerationFailure(
                                message,
                                false
                        );
                    }

                    @Override
                    public void onUnknownResult(
                            @NonNull String message
                    ) {
                        if (!canHandleResult(version)) {

                            return;
                        }

                        finishModerationFailure(
                                message,
                                true
                        );
                    }
                }
        );
    }

    private void finishModerationFailure(
            @NonNull String message,
            boolean unknownResult
    ) {
        processingModeration = false;

        verificationRequired = true;

        dataReady = false;

        updateControlAvailability();

        visible(
                R.id.cardAdminReviewReferenceWarning,
                true
        );

        text(R.id.txtAdminReviewReferenceWarning)
                .setText(
                        "Cần tải lại dữ liệu để xác minh "
                                + "trạng thái đánh giá mới nhất."
                );

        String title = unknownResult
                ? "Chưa xác định kết quả kiểm duyệt"
                : "Không thể hoàn tất kiểm duyệt";

        String detail =
                message
                        + "\n\nVui lòng tải lại danh sách "
                        + "trước khi kiểm duyệt tiếp.";

        AlertDialog dialog =
                new MaterialAlertDialogBuilder(this)
                        .setTitle(title)
                        .setMessage(detail)
                        .setCancelable(false)
                        .setPositiveButton(
                                "Tải lại dữ liệu",
                                null
                        )
                        .create();

        showTrackedDialog(dialog);

        dialog.getButton(
                AlertDialog.BUTTON_POSITIVE
        ).setOnClickListener(v -> {

            dialog.dismiss();

            loadReviews();
        });
    }

    private void replaceReview(
            @NonNull ReviewResponse updated
    ) {
        if (!updated.isValid()) {

            return;
        }

        boolean found = false;

        for (int i = 0; i < allReviews.size(); i++) {

            if (allReviews.get(i).matchesId(
                    updated.getId()
            )) {

                allReviews.set(i, updated);

                found = true;

                break;
            }
        }

        if (!found) {

            allReviews.add(updated);
        }

        sortReviews();

        updateStatistics();

        updateReferenceWarning();

        applyFilters();
    }

    private void openBookingDetail(
            @NonNull ReviewResponse review
    ) {
        if (!canUseFilters()
                || !ReviewResponse.isValidUuid(
                review.getBookingId()
        )) {

            return;
        }

        loadingDetail = true;

        int version = ++requestVersion;

        updateControlAvailability();

        AdminBookingRemoteRepository.getBookingById(
                this,
                review.getBookingId(),
                new AdminBookingRemoteRepository
                        .ResultCallback<BookingResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull BookingResponse booking
                    ) {
                        if (!canHandleResult(version)) {

                            return;
                        }

                        loadingDetail = false;

                        updateControlAvailability();

                        if (!sameId(
                                review.getBookingId(),
                                booking.getId()
                        )
                                || !sameId(
                                review.getCustomerId(),
                                booking.getCustomerId()
                        )
                                || !sameId(
                                review.getBarberId(),
                                booking.getBarberId()
                        )
                                || !sameId(
                                review.getBranchId(),
                                booking.getBranchId()
                        )
                                || !sameId(
                                review.getServiceId(),
                                booking.getServiceId()
                        )) {

                            showInformationDialog(
                                    "Thông tin lịch hẹn không khớp",
                                    "Không thể xác minh lịch hẹn "
                                            + "liên quan đến đánh giá."
                            );

                            return;
                        }

                        Intent intent = new Intent(
                                AdminReviewActivity.this,
                                AdminBookingDetailActivity.class
                        );

                        intent.putExtra(
                                AdminBookingDetailActivity
                                        .EXTRA_BOOKING_CODE,
                                booking.getId()
                        );

                        startActivity(intent);
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canHandleResult(version)) {

                            return;
                        }

                        loadingDetail = false;

                        updateControlAvailability();

                        showInformationDialog(
                                "Không thể tải lịch hẹn",
                                message
                        );
                    }
                }
        );
    }

    private void showInformationDialog(
            @NonNull String title,
            @NonNull String message
    ) {
        if (isFinishing()
                || isDestroyed()
                || !ensureAdminSession()) {

            return;
        }

        AlertDialog dialog =
                new MaterialAlertDialogBuilder(this)
                        .setTitle(title)
                        .setMessage(message)
                        .setPositiveButton("Đóng", null)
                        .create();

        showTrackedDialog(dialog);
    }

    private void showTrackedDialog(
            @NonNull AlertDialog dialog
    ) {
        if (activeDialog != null) {

            activeDialog.dismiss();
        }

        activeDialog = dialog;

        dialog.setOnDismissListener(dismissed -> {

            if (activeDialog == dialog) {

                activeDialog = null;
            }

            if (initialized
                    && !isFinishing()
                    && !isDestroyed()) {

                updateControlAvailability();
            }
        });

        dialog.show();

        updateControlAvailability();
    }

    @NonNull
    private LinearLayout createDialogContent() {

        LinearLayout layout =
                new LinearLayout(this);

        layout.setOrientation(
                LinearLayout.VERTICAL
        );

        layout.setPadding(
                dp(20),
                dp(8),
                dp(20),
                dp(16)
        );

        return layout;
    }

    @NonNull
    private ScrollView createScrollView(
            @NonNull LinearLayout content
    ) {
        ScrollView scrollView =
                new ScrollView(this);

        scrollView.setFillViewport(false);

        scrollView.addView(
                content,
                new ScrollView.LayoutParams(
                        ScrollView.LayoutParams.MATCH_PARENT,
                        ScrollView.LayoutParams.WRAP_CONTENT
                )
        );

        return scrollView;
    }

    private void addDetailRow(
            @NonNull LinearLayout parent,
            @NonNull String label,
            @Nullable String value
    ) {
        addDetailRow(
                parent,
                label,
                value,
                ContextCompat.getColor(
                        this,
                        R.color.text_primary
                )
        );
    }

    private void addDetailRow(
            @NonNull LinearLayout parent,
            @NonNull String label,
            @Nullable String value,
            int valueColor
    ) {
        TextView labelView =
                new TextView(this);

        labelView.setText(label);

        labelView.setTextSize(12);

        labelView.setTextColor(
                ContextCompat.getColor(
                        this,
                        R.color.text_secondary
                )
        );

        labelView.setPadding(
                0,
                dp(12),
                0,
                dp(4)
        );

        parent.addView(labelView);

        TextView valueView =
                new TextView(this);

        valueView.setText(
                AdminReviewAdapter.displayText(
                        value,
                        "Chưa xác định"
                )
        );

        valueView.setTextSize(14);

        valueView.setTextColor(valueColor);

        valueView.setTextIsSelectable(true);

        valueView.setLineSpacing(
                dp(3),
                1f
        );

        parent.addView(valueView);
    }

    @NonNull
    private TextInputLayout addTextInput(
            @NonNull LinearLayout parent,
            @NonNull String hint,
            @Nullable String value,
            int maxLength
    ) {
        TextInputLayout inputLayout =
                new TextInputLayout(
                        this,
                        null,
                        com.google.android.material.R.attr
                                .textInputOutlinedStyle
                );

        inputLayout.setHint(hint);

        inputLayout.setBoxBackgroundMode(
                TextInputLayout.BOX_BACKGROUND_OUTLINE
        );

        TextInputEditText editText =
                new TextInputEditText(inputLayout.getContext());

        editText.setText(
                value == null ? "" : value
        );

        editText.setTextSize(14);

        editText.setSingleLine(true);

        editText.setInputType(
                android.text.InputType.TYPE_CLASS_TEXT
        );

        editText.setFilters(
                new InputFilter[]{
                        new InputFilter.LengthFilter(maxLength)
                }
        );

        inputLayout.addView(
                editText,
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                )
        );

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        params.topMargin = dp(16);

        parent.addView(
                inputLayout,
                params
        );

        return inputLayout;
    }

    @NonNull
    private String readInput(
            @NonNull TextInputLayout input
    ) {
        EditText editText = input.getEditText();

        if (editText == null
                || editText.getText() == null) {

            return "";
        }

        return editText.getText()
                .toString()
                .trim();
    }

    private void showLoadError(
            @NonNull String message
    ) {
        loading = false;

        dataReady = false;

        allReviews.clear();

        clearReferenceData();

        reviewAdapter.clearReviews();

        clearStatistics();

        visible(
                R.id.cardAdminReviewActiveFilters,
                false
        );

        visible(
                R.id.cardAdminReviewReferenceWarning,
                false
        );

        text(R.id.txtAdminReviewResultCount)
                .setText("Không thể tải dữ liệu");

        text(R.id.txtAdminReviewErrorMessage)
                .setText(
                        AdminReviewAdapter.displayText(
                                message,
                                "Không thể tải danh sách đánh giá. "
                                        + "Vui lòng thử lại."
                        )
                );

        setContentState(ContentState.ERROR);

        updateControlAvailability();
    }

    private boolean canUseFilters() {

        return dataReady
                && !isBusy()
                && !verificationRequired
                && activeDialog == null
                && ensureAdminSession();
    }

    private boolean isBusy() {

        return loading
                || loadingDetail
                || processingModeration;
    }

    private void updateControlAvailability() {

        boolean idle =
                !isBusy()
                        && activeDialog == null
                        && !redirectingToLogin;

        boolean filtersEnabled =
                idle
                        && dataReady
                        && !verificationRequired;

        edtSearch.setEnabled(filtersEnabled);

        actStatusFilter.setEnabled(filtersEnabled);

        actStarFilter.setEnabled(filtersEnabled);

        enabled(
                R.id.tilAdminReviewSearch,
                filtersEnabled
        );

        enabled(
                R.id.tilAdminReviewRatingType,
                filtersEnabled
        );

        enabled(
                R.id.tilAdminReviewStarFilter,
                filtersEnabled
        );

        enabled(
                R.id.btnAdminReviewAdvancedFilters,
                filtersEnabled
        );

        enabled(
                R.id.btnAdminReviewToggleDistribution,
                filtersEnabled
        );

        enabled(
                R.id.btnAdminReviewResetFilters,
                filtersEnabled && hasFilters()
        );

        enabled(
                R.id.btnAdminReviewRefresh,
                idle
        );

        enabled(
                R.id.btnAdminReviewRetry,
                idle
        );

        reviewAdapter.setInteractionEnabled(
                filtersEnabled
        );

        visible(
                R.id.progressAdminReviewHeader,
                isBusy()
        );
    }

    private void setContentState(
            @NonNull ContentState state
    ) {
        visible(
                R.id.recyclerAdminReviews,
                state == ContentState.LIST
        );

        visible(
                R.id.layoutAdminReviewLoading,
                state == ContentState.LOADING
        );

        visible(
                R.id.layoutAdminReviewEmpty,
                state == ContentState.EMPTY
        );

        visible(
                R.id.layoutAdminReviewError,
                state == ContentState.ERROR
        );

        visible(
                R.id.progressAdminReviewHeader,
                state == ContentState.LOADING
                        || loadingDetail
                        || processingModeration
        );
    }

    private boolean canHandleResult(
            int version
    ) {
        return version == requestVersion
                && !isFinishing()
                && !isDestroyed()
                && !redirectingToLogin
                && ensureAdminSession();
    }

    private boolean hasValidAdminSession() {

        return sessionManager != null
                && screenSession != null
                && screenSession.isAuthenticated()
                && SessionManager.ROLE_ADMIN.equals(
                screenSession.getUserRole()
        )
                && ReviewResponse.isValidUuid(
                screenSession.getUserId()
        )
                && sessionManager.isAdmin()
                && sessionManager.isCurrentSession(
                screenSession
        );
    }

    private boolean ensureAdminSession() {

        if (hasValidAdminSession()) {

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

        ++requestVersion;

        allReviews.clear();

        customers.clear();

        branches.clear();

        barbers.clear();

        services.clear();

        referenceErrors.clear();

        if (activeDialog != null) {

            activeDialog.dismiss();

            activeDialog = null;
        }

        if (reviewAdapter != null) {

            reviewAdapter.setInteractionEnabled(false);

            reviewAdapter.clearReviews();

            reviewAdapter.clearReferenceData();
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

    private void restoreFilterState(
            @Nullable Bundle state
    ) {
        if (state == null
                || screenSession == null
                || !Objects.equals(
                screenSession.getGeneration(),
                state.getString(STATE_SESSION)
        )) {

            return;
        }

        searchQuery = safeText(
                state.getString(STATE_SEARCH)
        );

        if (searchQuery.length() > 100) {

            searchQuery =
                    searchQuery.substring(0, 100);
        }

        String status =
                state.getString(STATE_STATUS);

        selectedStatus =
                AdminReviewRemoteRepository.isValidStatus(status)
                        ? status
                        : STATUS_ALL;

        selectedStars =
                state.getInt(STATE_STARS, 0);

        if (selectedStars < 0
                || selectedStars > 5) {

            selectedStars = 0;
        }

        selectedBranchId =
                AdminReviewAdapter.normalizeId(
                        state.getString(STATE_BRANCH)
                );

        selectedBarberId =
                AdminReviewAdapter.normalizeId(
                        state.getString(STATE_BARBER)
                );

        selectedServiceId =
                AdminReviewAdapter.normalizeId(
                        state.getString(STATE_SERVICE)
                );

        selectedCustomerId =
                AdminReviewAdapter.normalizeId(
                        state.getString(STATE_CUSTOMER)
                );

        selectedBookingId =
                AdminReviewAdapter.normalizeId(
                        state.getString(STATE_BOOKING)
                );

        distributionExpanded =
                state.getBoolean(
                        STATE_DISTRIBUTION,
                        false
                );
    }

    private static boolean matchesOptionalId(
            @Nullable String expected,
            @Nullable String actual
    ) {
        return expected == null
                || sameId(expected, actual);
    }

    private static boolean sameId(
            @Nullable String first,
            @Nullable String second
    ) {
        String a =
                AdminReviewAdapter.normalizeId(first);

        String b =
                AdminReviewAdapter.normalizeId(second);

        return a != null && a.equals(b);
    }

    @NonNull
    private static String normalizeSearch(
            @Nullable String value
    ) {
        return Normalizer.normalize(
                        safeText(value)
                                .toLowerCase(Locale.ROOT),
                        Normalizer.Form.NFD
                )
                .replaceAll("\\p{M}+", "")
                .replace('đ', 'd')
                .replaceAll("\\s+", " ")
                .trim();
    }

    @NonNull
    private static String safeText(
            @Nullable String value
    ) {
        return value == null
                ? ""
                : value.trim();
    }

    private void hideKeyboard() {

        View focused = getCurrentFocus();

        if (focused == null) {

            return;
        }

        InputMethodManager manager =
                getSystemService(InputMethodManager.class);

        if (manager != null) {

            manager.hideSoftInputFromWindow(
                    focused.getWindowToken(),
                    0
            );
        }
    }

    private void showMessage(
            @NonNull String message
    ) {
        if (!isFinishing()
                && !isDestroyed()) {

            Toast.makeText(
                    this,
                    message,
                    Toast.LENGTH_SHORT
            ).show();
        }
    }

    private int dp(
            int value
    ) {
        return Math.round(
                value
                        * getResources()
                        .getDisplayMetrics()
                        .density
        );
    }

    private View view(
            int id
    ) {
        return findViewById(id);
    }

    private TextView text(
            int id
    ) {
        return findViewById(id);
    }

    private void visible(
            int id,
            boolean visible
    ) {
        view(id).setVisibility(
                visible ? View.VISIBLE : View.GONE
        );
    }

    private void enabled(
            int id,
            boolean enabled
    ) {
        view(id).setEnabled(enabled);
    }

    @Override
    protected void onSaveInstanceState(
            @NonNull Bundle outState
    ) {
        super.onSaveInstanceState(outState);

        if (!hasValidAdminSession()) {

            return;
        }

        outState.putString(
                STATE_SESSION,
                screenSession.getGeneration()
        );

        outState.putString(
                STATE_SEARCH,
                searchQuery
        );

        outState.putString(
                STATE_STATUS,
                selectedStatus
        );

        outState.putInt(
                STATE_STARS,
                selectedStars
        );

        outState.putString(
                STATE_BRANCH,
                selectedBranchId
        );

        outState.putString(
                STATE_BARBER,
                selectedBarberId
        );

        outState.putString(
                STATE_SERVICE,
                selectedServiceId
        );

        outState.putString(
                STATE_CUSTOMER,
                selectedCustomerId
        );

        outState.putString(
                STATE_BOOKING,
                selectedBookingId
        );

        outState.putBoolean(
                STATE_DISTRIBUTION,
                distributionExpanded
        );
    }

    @Override
    protected void onDestroy() {

        ++requestVersion;

        initialized = false;

        allReviews.clear();

        customers.clear();

        branches.clear();

        barbers.clear();

        services.clear();

        referenceErrors.clear();

        if (activeDialog != null) {

            activeDialog.dismiss();

            activeDialog = null;
        }

        if (reviewAdapter != null) {

            reviewAdapter.clearReviews();

            reviewAdapter.clearReferenceData();
        }

        if (recyclerReviews != null) {

            recyclerReviews.setAdapter(null);
        }

        super.onDestroy();
    }
}