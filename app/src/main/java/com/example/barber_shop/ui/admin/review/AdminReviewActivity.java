
package com.example.barber_shop.ui.admin.review;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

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
import com.example.barber_shop.data.model.Review;
import com.example.barber_shop.data.model.User;
import com.example.barber_shop.data.repository.BookingRepository;
import com.example.barber_shop.data.repository.ReviewRepository;
import com.example.barber_shop.data.repository.UserRepository;
import com.example.barber_shop.ui.admin.booking.AdminBookingDetailActivity;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AdminReviewActivity extends AppCompatActivity {

    private static final String TAG = "AdminReviewActivity";

    private static final String STATE_SEARCH = "admin_review_search";
    private static final String STATE_RATING_TYPE = "admin_review_rating_type";
    private static final String STATE_STAR_FILTER = "admin_review_star_filter";

    private static final String TYPE_ALL = "ALL";
    private static final String TYPE_BARBER = "BARBER";
    private static final String TYPE_SERVICE = "SERVICE";

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    private final List<Review> allReviews =
            new ArrayList<>();

    private final List<User> allCustomers =
            new ArrayList<>();

    private final List<Booking> allBookings =
            new ArrayList<>();

    private final Map<String, String> customerNames =
            new HashMap<>();

    private final Map<String, Booking> bookingReferences =
            new HashMap<>();

    private SessionManager sessionManager;
    private AdminReviewAdapter reviewAdapter;

    private TextInputEditText edtSearch;
    private MaterialAutoCompleteTextView actRatingType;
    private MaterialAutoCompleteTextView actStarFilter;

    private TextView txtTotalCount;
    private TextView txtBarberAverage;
    private TextView txtServiceAverage;
    private TextView txtResultCount;
    private TextView txtEmptyTitle;
    private TextView txtEmptyMessage;
    private TextView txtErrorMessage;

    private ProgressBar progressHeader;
    private RecyclerView recyclerReviews;

    private View layoutLoading;
    private View layoutEmpty;
    private View layoutError;

    private View btnResetFilters;
    private View btnRefresh;
    private View btnRetry;

    private String searchQuery = "";
    private String selectedRatingType = TYPE_ALL;

    private int selectedStars = 0;
    private int loadVersion = 0;

    private boolean initialized = false;
    private boolean hasResumedOnce = false;
    private boolean redirectingToLogin = false;
    private boolean loading = false;
    private boolean dataReady = false;

    private enum ContentState {
        LOADING,
        LIST,
        EMPTY,
        ERROR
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

        restoreFilterState(savedInstanceState);

        EdgeToEdge.enable(this);

        setContentView(R.layout.activity_admin_review);

        setupWindowInsets();
        initViews();
        setupRecyclerView();
        setupRatingFilters();
        setupListeners();

        edtSearch.setText(searchQuery);

        if (edtSearch.getText() != null) {
            edtSearch.setSelection(
                    edtSearch.getText().length()
            );
        }

        initialized = true;

        loadReviews();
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
            loadReviews();
        }

        hasResumedOnce = true;
    }

    private void restoreFilterState(
            @Nullable Bundle savedInstanceState
    ) {
        if (savedInstanceState == null) {
            return;
        }

        searchQuery = safeText(
                savedInstanceState.getString(STATE_SEARCH)
        );

        selectedRatingType = safeText(
                savedInstanceState.getString(STATE_RATING_TYPE)
        );

        selectedStars = savedInstanceState.getInt(
                STATE_STAR_FILTER,
                0
        );

        if (!TYPE_BARBER.equals(selectedRatingType)
                && !TYPE_SERVICE.equals(selectedRatingType)) {
            selectedRatingType = TYPE_ALL;
        }

        if (selectedStars < 0 || selectedStars > 5) {
            selectedStars = 0;
        }
    }

    private void setupWindowInsets() {
        View root = findViewById(R.id.adminReviewRoot);

        final int initialLeft = root.getPaddingLeft();
        final int initialTop = root.getPaddingTop();
        final int initialRight = root.getPaddingRight();
        final int initialBottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (view, insets) -> {
                    Insets bars = insets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
                    );

                    view.setPadding(
                            initialLeft + bars.left,
                            initialTop + bars.top,
                            initialRight + bars.right,
                            initialBottom + bars.bottom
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

        actRatingType = findViewById(
                R.id.actAdminReviewRatingType
        );

        actStarFilter = findViewById(
                R.id.actAdminReviewStarFilter
        );

        txtTotalCount = findViewById(
                R.id.txtAdminReviewTotalCount
        );

        txtBarberAverage = findViewById(
                R.id.txtAdminReviewBarberAverage
        );

        txtServiceAverage = findViewById(
                R.id.txtAdminReviewServiceAverage
        );

        txtResultCount = findViewById(
                R.id.txtAdminReviewResultCount
        );

        txtEmptyTitle = findViewById(
                R.id.txtAdminReviewEmptyTitle
        );

        txtEmptyMessage = findViewById(
                R.id.txtAdminReviewEmptyMessage
        );

        txtErrorMessage = findViewById(
                R.id.txtAdminReviewErrorMessage
        );

        progressHeader = findViewById(
                R.id.progressAdminReviewHeader
        );

        recyclerReviews = findViewById(
                R.id.recyclerAdminReviews
        );

        layoutLoading = findViewById(
                R.id.layoutAdminReviewLoading
        );

        layoutEmpty = findViewById(
                R.id.layoutAdminReviewEmpty
        );

        layoutError = findViewById(
                R.id.layoutAdminReviewError
        );

        btnResetFilters = findViewById(
                R.id.btnAdminReviewResetFilters
        );

        btnRefresh = findViewById(
                R.id.btnAdminReviewRefresh
        );

        btnRetry = findViewById(
                R.id.btnAdminReviewRetry
        );
    }

    private void setupRecyclerView() {
        reviewAdapter = new AdminReviewAdapter(
                this::openBookingDetail
        );

        recyclerReviews.setLayoutManager(
                new LinearLayoutManager(this)
        );

        recyclerReviews.setAdapter(reviewAdapter);
        recyclerReviews.setHasFixedSize(false);
    }

    private void setupRatingFilters() {
        String[] ratingTypes = {
                "Tất cả loại điểm",
                "Đánh giá Barber",
                "Đánh giá dịch vụ"
        };

        String[] starOptions = {
                "Tất cả số sao",
                "5 sao",
                "4 sao",
                "3 sao",
                "2 sao",
                "1 sao"
        };

        actRatingType.setAdapter(
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_list_item_1,
                        ratingTypes
                )
        );

        actStarFilter.setAdapter(
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_list_item_1,
                        starOptions
                )
        );

        updateRatingTypeLabel();
        updateStarFilterLabel();
    }

    private void setupListeners() {
        MaterialToolbar toolbar = findViewById(
                R.id.toolbarAdminReview
        );

        toolbar.setNavigationOnClickListener(
                view -> finish()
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
                        searchQuery = s == null
                                ? ""
                                : s.toString();

                        if (dataReady) {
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

        actRatingType.setOnItemClickListener(
                (parent, view, position, id) -> {
                    if (!dataReady || loading) {
                        updateRatingTypeLabel();
                        return;
                    }

                    if (position == 1) {
                        selectedRatingType = TYPE_BARBER;
                    } else if (position == 2) {
                        selectedRatingType = TYPE_SERVICE;
                    } else {
                        selectedRatingType = TYPE_ALL;
                    }

                    updateRatingTypeLabel();
                    applyFilters();
                }
        );

        actStarFilter.setOnItemClickListener(
                (parent, view, position, id) -> {
                    if (!dataReady || loading) {
                        updateStarFilterLabel();
                        return;
                    }

                    if (position >= 1 && position <= 5) {
                        selectedStars = 6 - position;
                    } else {
                        selectedStars = 0;
                    }

                    updateStarFilterLabel();
                    applyFilters();
                }
        );

        btnResetFilters.setOnClickListener(
                view -> resetFilters()
        );

        btnRefresh.setOnClickListener(
                view -> loadReviews()
        );

        btnRetry.setOnClickListener(
                view -> loadReviews()
        );
    }

    private void loadReviews() {
        if (!ensureAdminSession() || executor.isShutdown()) {
            return;
        }

        String expectedAdminId = normalize(
                sessionManager.getUserId()
        );

        int currentVersion = ++loadVersion;

        loading = true;
        dataReady = false;

        reviewAdapter.setInteractionEnabled(false);

        txtResultCount.setText(
                "Đang tải đánh giá..."
        );

        updateControlAvailability();
        setContentState(ContentState.LOADING);

        executor.execute(() -> {
            try {
                List<Review> reviews =
                        ReviewRepository.getReviewsForAdmin(
                                getApplicationContext()
                        );

                List<User> customers =
                        UserRepository.getCustomersForAdmin(
                                getApplicationContext()
                        );

                List<Booking> bookings =
                        BookingRepository.getBookingsForAdmin(
                                getApplicationContext()
                        );

                runOnUiThread(() -> {
                    if (!canHandleResult(
                            currentVersion,
                            expectedAdminId
                    )) {
                        return;
                    }

                    allReviews.clear();
                    allReviews.addAll(reviews);

                    allCustomers.clear();
                    allCustomers.addAll(customers);

                    allBookings.clear();
                    allBookings.addAll(bookings);

                    rebuildReferences();
                    updateStatistics();

                    loading = false;
                    dataReady = true;

                    reviewAdapter.setInteractionEnabled(true);

                    updateControlAvailability();
                    applyFilters();
                });

            } catch (RuntimeException exception) {
                Log.e(
                        TAG,
                        "Không thể tải danh sách đánh giá.",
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
                    dataReady = false;

                    allReviews.clear();
                    allCustomers.clear();
                    allBookings.clear();

                    customerNames.clear();
                    bookingReferences.clear();

                    reviewAdapter.clearReviews();
                    reviewAdapter.setInteractionEnabled(false);

                    txtTotalCount.setText("—");
                    txtBarberAverage.setText("—");
                    txtServiceAverage.setText("—");

                    txtResultCount.setText(
                            "Không thể tải dữ liệu"
                    );

                    txtErrorMessage.setText(
                            "Không thể tải danh sách đánh giá. "
                                    + "Vui lòng thử lại."
                    );

                    updateControlAvailability();
                    setContentState(ContentState.ERROR);
                });
            }
        });
    }

    private void rebuildReferences() {
        customerNames.clear();
        bookingReferences.clear();

        for (User customer : allCustomers) {
            if (customer == null || !customer.isCustomer()) {
                continue;
            }

            String customerId = normalize(
                    customer.getUserId()
            );

            String customerName = normalize(
                    customer.getFullName()
            );

            if (customerId != null && customerName != null) {
                customerNames.put(
                        customerId,
                        customerName
                );
            }
        }

        for (Booking booking : allBookings) {
            if (booking == null) {
                continue;
            }

            String bookingCode = normalize(
                    booking.getBookingCode()
            );

            if (bookingCode != null) {
                bookingReferences.put(
                        bookingCode,
                        booking
                );
            }
        }
    }

    private void updateStatistics() {
        int totalCount = allReviews.size();

        if (totalCount == 0) {
            txtTotalCount.setText("0");
            txtBarberAverage.setText("—");
            txtServiceAverage.setText("—");
            return;
        }

        long totalBarberRating = 0L;
        long totalServiceRating = 0L;

        for (Review review : allReviews) {
            totalBarberRating += review.getBarberRating();
            totalServiceRating += review.getServiceRating();
        }

        double averageBarber =
                (double) totalBarberRating / totalCount;

        double averageService =
                (double) totalServiceRating / totalCount;

        txtTotalCount.setText(
                String.valueOf(totalCount)
        );

        txtBarberAverage.setText(
                String.format(
                        VIETNAM_LOCALE,
                        "%.1f",
                        averageBarber
                )
        );

        txtServiceAverage.setText(
                String.format(
                        VIETNAM_LOCALE,
                        "%.1f",
                        averageService
                )
        );
    }

    private void applyFilters() {
        if (!dataReady) {
            return;
        }

        String keyword = searchQuery
                .trim()
                .toLowerCase(VIETNAM_LOCALE);

        List<Review> filteredReviews =
                new ArrayList<>();

        for (Review review : allReviews) {
            if (review == null) {
                continue;
            }

            if (!matchesRatingFilter(review)) {
                continue;
            }

            if (!matchesSearch(review, keyword)) {
                continue;
            }

            filteredReviews.add(review);
        }

        reviewAdapter.updateReviews(
                filteredReviews,
                allCustomers,
                allBookings
        );

        txtResultCount.setText(
                "Hiển thị "
                        + filteredReviews.size()
                        + " / "
                        + allReviews.size()
                        + " đánh giá"
        );

        if (filteredReviews.isEmpty()) {
            boolean hasFilters =
                    !keyword.isEmpty()
                            || !TYPE_ALL.equals(selectedRatingType)
                            || selectedStars > 0;

            if (hasFilters && !allReviews.isEmpty()) {
                txtEmptyTitle.setText(
                        "Không tìm thấy đánh giá"
                );

                txtEmptyMessage.setText(
                        "Không có đánh giá phù hợp "
                                + "với từ khóa hoặc bộ lọc."
                );
            } else {
                txtEmptyTitle.setText(
                        "Chưa có đánh giá"
                );

                txtEmptyMessage.setText(
                        "Đánh giá của khách hàng "
                                + "sẽ xuất hiện tại đây."
                );
            }

            setContentState(ContentState.EMPTY);
        } else {
            setContentState(ContentState.LIST);
        }
    }

    private boolean matchesRatingFilter(
            @NonNull Review review
    ) {
        if (selectedStars == 0) {
            return true;
        }

        if (TYPE_BARBER.equals(selectedRatingType)) {
            return review.getBarberRating() == selectedStars;
        }

        if (TYPE_SERVICE.equals(selectedRatingType)) {
            return review.getServiceRating() == selectedStars;
        }

        return review.getBarberRating() == selectedStars
                || review.getServiceRating() == selectedStars;
    }

    private boolean matchesSearch(
            @NonNull Review review,
            @NonNull String keyword
    ) {
        if (keyword.isEmpty()) {
            return true;
        }

        if (containsKeyword(review.getReviewId(), keyword)
                || containsKeyword(review.getBookingCode(), keyword)
                || containsKeyword(review.getCustomerId(), keyword)
                || containsKeyword(review.getBarberId(), keyword)
                || containsKeyword(review.getServiceId(), keyword)
                || containsKeyword(review.getComment(), keyword)) {
            return true;
        }

        String customerName = customerNames.get(
                review.getCustomerId()
        );

        if (containsKeyword(customerName, keyword)) {
            return true;
        }

        Booking booking = bookingReferences.get(
                review.getBookingCode()
        );

        if (booking == null
                || !review.getCustomerId().equals(
                booking.getCustomerId()
        )) {
            return false;
        }

        if (review.getBarberId().equals(
                booking.getBarberId()
        ) && containsKeyword(
                booking.getBarberName(),
                keyword
        )) {
            return true;
        }

        return review.getServiceId().equals(
                booking.getServiceId()
        ) && containsKeyword(
                booking.getServiceName(),
                keyword
        );
    }

    private void resetFilters() {
        searchQuery = "";
        selectedRatingType = TYPE_ALL;
        selectedStars = 0;

        updateRatingTypeLabel();
        updateStarFilterLabel();

        edtSearch.setText("");

        if (dataReady) {
            applyFilters();
        }
    }

    private void updateRatingTypeLabel() {
        String label;

        if (TYPE_BARBER.equals(selectedRatingType)) {
            label = "Đánh giá Barber";
        } else if (TYPE_SERVICE.equals(selectedRatingType)) {
            label = "Đánh giá dịch vụ";
        } else {
            label = "Tất cả loại điểm";
        }

        actRatingType.setText(label, false);
    }

    private void updateStarFilterLabel() {
        String label = selectedStars == 0
                ? "Tất cả số sao"
                : selectedStars + " sao";

        actStarFilter.setText(label, false);
    }

    private void openBookingDetail(
            @NonNull Review review
    ) {
        if (!ensureAdminSession() || !dataReady || loading) {
            return;
        }

        String bookingCode = normalize(
                review.getBookingCode()
        );

        if (bookingCode == null) {
            showMessage(
                    "Đánh giá chưa có mã Booking hợp lệ."
            );
            return;
        }

        Booking booking = bookingReferences.get(
                bookingCode
        );

        if (booking == null) {
            showMessage(
                    "Không tìm thấy Booking liên quan đến đánh giá."
            );
            return;
        }

        if (!review.getCustomerId().equals(
                booking.getCustomerId()
        )) {
            showMessage(
                    "Thông tin Customer của Booking không khớp."
            );
            return;
        }

        Intent intent = new Intent(
                AdminReviewActivity.this,
                AdminBookingDetailActivity.class
        );

        intent.putExtra(
                AdminBookingDetailActivity.EXTRA_BOOKING_CODE,
                bookingCode
        );

        startActivity(intent);
    }

    private void updateControlAvailability() {
        boolean enabled = dataReady && !loading;

        edtSearch.setEnabled(enabled);
        actRatingType.setEnabled(enabled);
        actStarFilter.setEnabled(enabled);

        btnResetFilters.setEnabled(!loading);
        btnRefresh.setEnabled(!loading);
    }

    private void setContentState(
            @NonNull ContentState state
    ) {
        recyclerReviews.setVisibility(
                state == ContentState.LIST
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
                normalize(sessionManager.getUserId())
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
                AdminReviewActivity.this,
                LoginActivity.class
        );

        intent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);
        finish();
    }

    private void showMessage(
            @NonNull String message
    ) {
        Toast.makeText(
                this,
                message,
                Toast.LENGTH_SHORT
        ).show();
    }

    private static boolean containsKeyword(
            @Nullable String value,
            @NonNull String keyword
    ) {
        return value != null
                && value.toLowerCase(VIETNAM_LOCALE)
                .contains(keyword);
    }

    @NonNull
    private static String safeText(
            @Nullable String value
    ) {
        return value == null ? "" : value;
    }

    @Nullable
    private static String normalize(
            @Nullable String value
    ) {
        if (value == null) {
            return null;
        }

        String result = value.trim();

        return result.isEmpty() ? null : result;
    }

    @Override
    protected void onSaveInstanceState(
            @NonNull Bundle outState
    ) {
        outState.putString(
                STATE_SEARCH,
                searchQuery
        );

        outState.putString(
                STATE_RATING_TYPE,
                selectedRatingType
        );

        outState.putInt(
                STATE_STAR_FILTER,
                selectedStars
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
