
package com.example.barber_shop.ui.customer.home;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.api.ServiceApi;
import com.example.barber_shop.data.remote.client.RetrofitClient;
import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.BookingResponse;
import com.example.barber_shop.data.remote.dto.response.MyPromotionsResponse;
import com.example.barber_shop.data.remote.dto.response.PromotionResponse;
import com.example.barber_shop.data.remote.dto.response.ServiceResponse;
import com.example.barber_shop.data.repository.BookingRemoteRepository;
import com.example.barber_shop.data.repository.NotificationRemoteRepository;
import com.example.barber_shop.data.repository.PromotionRemoteRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.example.barber_shop.ui.customer.barber.CustomerBarberListActivity;
import com.example.barber_shop.ui.customer.barber.CustomerFavoriteBarbersActivity;
import com.example.barber_shop.ui.customer.booking.CustomerBookingHistoryActivity;
import com.example.barber_shop.ui.customer.booking.CustomerMyBookingsActivity;
import com.example.barber_shop.ui.customer.branch.CustomerBranchListActivity;
import com.example.barber_shop.ui.customer.notification.CustomerNotificationsActivity;
import com.example.barber_shop.ui.customer.profile.CustomerProfileActivity;
import com.example.barber_shop.ui.customer.search.CustomerSearchActivity;
import com.example.barber_shop.ui.customer.service.CustomerServiceListActivity;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.text.NumberFormat;
import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class CustomerHomeActivity extends AppCompatActivity {

    public static final String EXTRA_CUSTOMER_NAME = "extra_customer_name";

    private static final Locale VIETNAMESE = new Locale("vi", "VN");

    private static final int[] FEATURED_CARD_IDS = {
            R.id.featuredServiceOne,
            R.id.featuredServiceTwo,
            R.id.featuredServiceThree
    };

    private TextView txtCustomerName;
    private TextView txtCustomerUnreadCount;
    private TextView txtCustomerUpcomingBookingTitle;
    private TextView txtCustomerUpcomingBookingTime;
    private TextView txtCustomerUpcomingBookingStatus;
    private TextView txtCustomerPromotionTitle;
    private TextView txtCustomerPromotionDescription;
    private TextView txtCustomerFeaturedMessage;

    private View cardCustomerUnreadCount;
    private View layoutCustomerUpcomingBooking;
    private View cardCustomerPromotion;
    private View progressCustomerFeatured;
    private View btnCustomerRetryFeatured;

    private BottomNavigationView customerBottomNav;
    private SessionManager sessionManager;

    private Call<ApiResponse<List<ServiceResponse>>> featuredServicesCall;

    private final Map<String, ServiceResponse> featuredServiceMap =
            new HashMap<>();

    private int homeRequestVersion = 0;
    private boolean isRedirectingToLogin = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);

        if (!sessionManager.isCustomer()
                || !sessionManager.hasAuthenticatedSession()) {
            openLogin();
            return;
        }

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_customer_home);

        setupWindowInsets();
        initViews();
        setupCustomerGreeting();
        setupFeaturedServices();
        setupListeners();
        setupBottomNavigation();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (isFinishing() || isRedirectingToLogin) {
            return;
        }

        if (!sessionManager.isCustomer()
                || !sessionManager.hasAuthenticatedSession()) {
            openLogin();
            return;
        }

        setupCustomerGreeting();
        refreshHomeData();
    }

    @Override
    protected void onDestroy() {
        homeRequestVersion++;

        if (featuredServicesCall != null) {
            featuredServicesCall.cancel();
            featuredServicesCall = null;
        }

        super.onDestroy();
    }

    private void setupWindowInsets() {
        View root = findViewById(R.id.customerHomeRoot);

        final int left = root.getPaddingLeft();
        final int top = root.getPaddingTop();
        final int right = root.getPaddingRight();
        final int bottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (view, insets) -> {
                    Insets systemBars = insets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
                    );

                    view.setPadding(
                            left + systemBars.left,
                            top + systemBars.top,
                            right + systemBars.right,
                            bottom + systemBars.bottom
                    );

                    return insets;
                }
        );

        ViewCompat.requestApplyInsets(root);
    }

    private void initViews() {
        txtCustomerName = findViewById(
                R.id.txtCustomerName
        );

        customerBottomNav = findViewById(
                R.id.customerBottomNav
        );

        cardCustomerUnreadCount = findViewById(
                R.id.cardCustomerUnreadCount
        );

        txtCustomerUnreadCount = findViewById(
                R.id.txtCustomerUnreadCount
        );

        layoutCustomerUpcomingBooking = findViewById(
                R.id.layoutCustomerUpcomingBooking
        );

        txtCustomerUpcomingBookingTitle = findViewById(
                R.id.txtCustomerUpcomingBookingTitle
        );

        txtCustomerUpcomingBookingTime = findViewById(
                R.id.txtCustomerUpcomingBookingTime
        );

        txtCustomerUpcomingBookingStatus = findViewById(
                R.id.txtCustomerUpcomingBookingStatus
        );

        cardCustomerPromotion = findViewById(
                R.id.cardCustomerPromotion
        );

        txtCustomerPromotionTitle = findViewById(
                R.id.txtCustomerPromotionTitle
        );

        txtCustomerPromotionDescription = findViewById(
                R.id.txtCustomerPromotionDescription
        );

        progressCustomerFeatured = findViewById(
                R.id.progressCustomerFeatured
        );

        txtCustomerFeaturedMessage = findViewById(
                R.id.txtCustomerFeaturedMessage
        );

        btnCustomerRetryFeatured = findViewById(
                R.id.btnCustomerRetryFeatured
        );
    }

    private void setupCustomerGreeting() {
        if (txtCustomerName == null) {
            return;
        }

        String name = sessionManager.getUserName();

        txtCustomerName.setText(
                isBlank(name) ? "Khách hàng" : name.trim()
        );
    }

    private void setupFeaturedServices() {
        showFeaturedCards(false);
        setFeaturedMessage(null, false);

        if (progressCustomerFeatured != null) {
            progressCustomerFeatured.setVisibility(View.GONE);
        }

        if (btnCustomerRetryFeatured != null) {
            btnCustomerRetryFeatured.setOnClickListener(
                    v -> {
                        if (!ensureCustomerSession()) {
                            return;
                        }

                        loadFeaturedServices(
                                homeRequestVersion,
                                sessionManager.getUserId()
                        );
                    }
            );
        }
    }

    private void refreshHomeData() {
        int requestVersion = ++homeRequestVersion;
        String userId = sessionManager.getUserId();

        loadFeaturedServices(requestVersion, userId);
        loadUpcomingBooking(requestVersion, userId);
        loadUnreadCount(requestVersion, userId);
        loadMyPromotions(requestVersion, userId);
    }

    private void loadFeaturedServices(
            int requestVersion,
            @NonNull String userId
    ) {
        if (featuredServicesCall != null) {
            featuredServicesCall.cancel();
        }

        featuredServiceMap.clear();

        showFeaturedCards(false);
        setFeaturedMessage(null, false);

        if (progressCustomerFeatured != null) {
            progressCustomerFeatured.setVisibility(View.VISIBLE);
        }

        try {
            ServiceApi api = RetrofitClient
                    .getInstance()
                    .create(ServiceApi.class);

            featuredServicesCall = api.getPublicServices();

            featuredServicesCall.enqueue(
                    new Callback<ApiResponse<List<ServiceResponse>>>() {

                        @Override
                        public void onResponse(
                                @NonNull Call<ApiResponse<List<ServiceResponse>>> call,
                                @NonNull Response<ApiResponse<List<ServiceResponse>>> response
                        ) {
                            if (!isCurrentRequest(requestVersion, userId)
                                    || call.isCanceled()) {
                                return;
                            }

                            if (progressCustomerFeatured != null) {
                                progressCustomerFeatured.setVisibility(
                                        View.GONE
                                );
                            }

                            ApiResponse<List<ServiceResponse>> body =
                                    response.body();

                            if (!response.isSuccessful()
                                    || body == null
                                    || !body.isSuccess()
                                    || body.getData() == null) {
                                setFeaturedMessage(
                                        "Không thể tải dịch vụ nổi bật.",
                                        true
                                );
                                return;
                            }

                            List<ServiceResponse> activeServices =
                                    new ArrayList<>();

                            for (ServiceResponse service : body.getData()) {
                                if (service != null
                                        && service.isActive()
                                        && !isBlank(service.getId())) {
                                    activeServices.add(service);
                                }
                            }

                            if (activeServices.isEmpty()) {
                                setFeaturedMessage(
                                        "Hiện chưa có dịch vụ đang hoạt động.",
                                        false
                                );
                                return;
                            }

                            for (int i = 0; i < FEATURED_CARD_IDS.length; i++) {
                                View card = findViewById(
                                        FEATURED_CARD_IDS[i]
                                );

                                if (i < activeServices.size()) {
                                    ServiceResponse service =
                                            activeServices.get(i);

                                    featuredServiceMap.put(
                                            service.getId(),
                                            service
                                    );

                                    bindFeaturedService(
                                            FEATURED_CARD_IDS[i],
                                            service.getId()
                                    );
                                } else if (card != null) {
                                    card.setVisibility(View.GONE);
                                }
                            }

                            setFeaturedMessage(null, false);
                        }

                        @Override
                        public void onFailure(
                                @NonNull Call<ApiResponse<List<ServiceResponse>>> call,
                                @NonNull Throwable throwable
                        ) {
                            if (!isCurrentRequest(requestVersion, userId)
                                    || call.isCanceled()) {
                                return;
                            }

                            if (progressCustomerFeatured != null) {
                                progressCustomerFeatured.setVisibility(
                                        View.GONE
                                );
                            }

                            setFeaturedMessage(
                                    "Không thể kết nối để tải dịch vụ. Vui lòng thử lại.",
                                    true
                            );
                        }
                    }
            );

        } catch (RuntimeException exception) {
            if (!isCurrentRequest(requestVersion, userId)) {
                return;
            }

            if (progressCustomerFeatured != null) {
                progressCustomerFeatured.setVisibility(View.GONE);
            }

            setFeaturedMessage(
                    "Không thể khởi tạo yêu cầu tải dịch vụ.",
                    true
            );
        }
    }

    private void bindFeaturedService(
            int cardId,
            String serviceId
    ) {
        View card = findViewById(cardId);
        ServiceResponse service = featuredServiceMap.get(serviceId);

        if (card == null || service == null) {
            if (card != null) {
                card.setVisibility(View.GONE);
            }
            return;
        }

        TextView name = card.findViewById(
                R.id.txtCustomerServiceName
        );

        TextView duration = card.findViewById(
                R.id.txtCustomerServiceDuration
        );

        TextView price = card.findViewById(
                R.id.txtCustomerServicePrice
        );

        if (name != null) {
            name.setText(
                    isBlank(service.getName())
                            ? "Dịch vụ"
                            : service.getName()
            );
        }

        if (duration != null) {
            duration.setText(
                    String.format(
                            VIETNAMESE,
                            "%d phút",
                            service.getDurationMinutes()
                    )
            );
        }

        if (price != null) {
            price.setText(
                    formatPrice(service.getPrice())
            );
        }

        card.setVisibility(View.VISIBLE);

        card.setOnClickListener(
                v -> openFeaturedService(serviceId)
        );
    }

    private void showFeaturedCards(boolean show) {
        for (int cardId : FEATURED_CARD_IDS) {
            View card = findViewById(cardId);

            if (card != null) {
                card.setVisibility(
                        show ? View.VISIBLE : View.GONE
                );
            }
        }
    }

    private void setFeaturedMessage(
            String message,
            boolean showRetry
    ) {
        if (txtCustomerFeaturedMessage != null) {
            txtCustomerFeaturedMessage.setText(
                    message == null ? "" : message
            );

            txtCustomerFeaturedMessage.setVisibility(
                    isBlank(message)
                            ? View.GONE
                            : View.VISIBLE
            );
        }

        if (btnCustomerRetryFeatured != null) {
            btnCustomerRetryFeatured.setVisibility(
                    showRetry
                            ? View.VISIBLE
                            : View.GONE
            );
        }
    }

    private void loadUpcomingBooking(
            int requestVersion,
            @NonNull String userId
    ) {
        setUpcomingBooking(
                "Đang tải lịch hẹn...",
                "",
                ""
        );

        BookingRemoteRepository.getMyBookings(
                this,
                new BookingRemoteRepository.MyBookingsCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull List<BookingResponse> bookings
                    ) {
                        if (!isCurrentRequest(requestVersion, userId)) {
                            return;
                        }

                        BookingResponse nearest = null;
                        Date nearestTime = null;
                        long now = System.currentTimeMillis();

                        for (BookingResponse booking : bookings) {
                            if (booking == null
                                    || !booking.isPendingOrConfirmed()) {
                                continue;
                            }

                            Date start = parseBackendDate(
                                    booking.getStartAt()
                            );

                            if (start == null
                                    || start.getTime() < now) {
                                continue;
                            }

                            if (nearestTime == null
                                    || start.before(nearestTime)) {
                                nearest = booking;
                                nearestTime = start;
                            }
                        }

                        if (nearest == null || nearestTime == null) {
                            setUpcomingBooking(
                                    "Chưa có lịch hẹn sắp tới",
                                    "Khám phá dịch vụ để đặt lịch mới.",
                                    ""
                            );
                            return;
                        }

                        String bookingId = nearest.getId();

                        String title = isBlank(bookingId)
                                ? "Lịch hẹn sắp tới"
                                : "Lịch hẹn #"
                                  + bookingId.substring(
                                0,
                                Math.min(8, bookingId.length())
                        ).toUpperCase(Locale.ROOT);

                        SimpleDateFormat formatter =
                                new SimpleDateFormat(
                                        "HH:mm 'ngày' dd/MM/yyyy",
                                        VIETNAMESE
                                );

                        formatter.setTimeZone(
                                TimeZone.getTimeZone(
                                        "Asia/Ho_Chi_Minh"
                                )
                        );

                        String time = formatter.format(nearestTime);

                        String status = nearest.isConfirmed()
                                ? "Đã xác nhận"
                                : "Chờ xác nhận";

                        setUpcomingBooking(
                                title,
                                time,
                                status
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!isCurrentRequest(requestVersion, userId)) {
                            return;
                        }

                        setUpcomingBooking(
                                "Không thể tải lịch hẹn",
                                message,
                                ""
                        );
                    }
                }
        );
    }

    private void setUpcomingBooking(
            String title,
            String time,
            String status
    ) {
        if (layoutCustomerUpcomingBooking != null) {
            layoutCustomerUpcomingBooking.setVisibility(
                    View.VISIBLE
            );
        }

        if (txtCustomerUpcomingBookingTitle != null) {
            txtCustomerUpcomingBookingTitle.setText(title);
        }

        if (txtCustomerUpcomingBookingTime != null) {
            txtCustomerUpcomingBookingTime.setText(time);
        }

        if (txtCustomerUpcomingBookingStatus != null) {
            txtCustomerUpcomingBookingStatus.setText(status);

            txtCustomerUpcomingBookingStatus.setVisibility(
                    isBlank(status)
                            ? View.GONE
                            : View.VISIBLE
            );
        }
    }

    private Date parseBackendDate(String value) {
        if (isBlank(value)) {
            return null;
        }

        String[] patterns = {
                "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
                "yyyy-MM-dd'T'HH:mm:ssXXX"
        };

        for (String pattern : patterns) {
            SimpleDateFormat formatter =
                    new SimpleDateFormat(
                            pattern,
                            Locale.US
                    );

            formatter.setLenient(false);

            ParsePosition position =
                    new ParsePosition(0);

            Date parsed = formatter.parse(
                    value,
                    position
            );

            if (parsed != null
                    && position.getIndex() == value.length()) {
                return parsed;
            }
        }

        return null;
    }

    private void loadUnreadCount(
            int requestVersion,
            @NonNull String userId
    ) {
        if (cardCustomerUnreadCount != null) {
            cardCustomerUnreadCount.setVisibility(
                    View.GONE
            );
        }

        NotificationRemoteRepository.getMyUnreadCount(
                this,
                new NotificationRemoteRepository.UnreadCountCallback() {

                    @Override
                    public void onSuccess(int unreadCount) {
                        if (!isCurrentRequest(requestVersion, userId)) {
                            return;
                        }

                        if (txtCustomerUnreadCount != null) {
                            txtCustomerUnreadCount.setText(
                                    unreadCount > 99
                                            ? "99+"
                                            : String.valueOf(unreadCount)
                            );
                        }

                        if (cardCustomerUnreadCount != null) {
                            cardCustomerUnreadCount.setVisibility(
                                    unreadCount > 0
                                            ? View.VISIBLE
                                            : View.GONE
                            );
                        }
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!isCurrentRequest(requestVersion, userId)) {
                            return;
                        }

                        if (cardCustomerUnreadCount != null) {
                            cardCustomerUnreadCount.setVisibility(
                                    View.GONE
                            );
                        }
                    }
                }
        );
    }

    private void loadMyPromotions(
            int requestVersion,
            @NonNull String userId
    ) {
        setPromotion(
                "Đang tải ưu đãi...",
                ""
        );

        PromotionRemoteRepository.getMyPromotions(
                this,
                new PromotionRemoteRepository.MyPromotionsCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull MyPromotionsResponse response
                    ) {
                        if (!isCurrentRequest(requestVersion, userId)) {
                            return;
                        }

                        PromotionResponse selected = null;

                        for (PromotionResponse promotion : response.getPromotions()) {
                            if (promotion != null
                                    && (selected == null
                                    || promotion.getDiscountPercent()
                                    > selected.getDiscountPercent())) {
                                selected = promotion;
                            }
                        }

                        if (selected == null) {
                            setPromotion(
                                    "Chưa có ưu đãi phù hợp",
                                    "Ưu đãi mới sẽ được cập nhật khi bạn đủ điều kiện."
                            );
                            return;
                        }

                        String title = isBlank(selected.getName())
                                ? selected.getPromotionTypeLabel()
                                : selected.getName();

                        String description = isBlank(selected.getDescription())
                                ? "Giảm "
                                  + selected.getDiscountPercent()
                                  + "% cho dịch vụ đủ điều kiện."
                                : selected.getDescription();

                        setPromotion(
                                title,
                                description
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!isCurrentRequest(requestVersion, userId)) {
                            return;
                        }

                        setPromotion(
                                "Không thể tải ưu đãi",
                                message
                        );
                    }
                }
        );
    }

    private void setPromotion(
            String title,
            String description
    ) {
        if (cardCustomerPromotion != null) {
            cardCustomerPromotion.setVisibility(
                    View.VISIBLE
            );
        }

        if (txtCustomerPromotionTitle != null) {
            txtCustomerPromotionTitle.setText(title);
        }

        if (txtCustomerPromotionDescription != null) {
            txtCustomerPromotionDescription.setText(
                    description
            );
        }
    }

    private boolean isCurrentRequest(
            int version,
            String userId
    ) {
        return !isFinishing()
                && !isDestroyed()
                && !isRedirectingToLogin
                && version == homeRequestVersion
                && sessionManager.isCustomer()
                && userId.equals(sessionManager.getUserId());
    }

    private String formatPrice(long price) {
        NumberFormat formatter =
                NumberFormat.getNumberInstance(
                        VIETNAMESE
                );

        return formatter.format(price) + " đ";
    }

    private static boolean isBlank(String value) {
        return value == null
                || value.trim().isEmpty();
    }

    private boolean ensureCustomerSession() {
        if (sessionManager.isCustomer()
                && sessionManager.hasAuthenticatedSession()) {
            return true;
        }

        openLogin();
        return false;
    }

    private void setupListeners() {
        findViewById(R.id.btnCustomerNotifications)
                .setOnClickListener(
                        v -> openNotifications()
                );

        findViewById(R.id.cardCustomerSearch)
                .setOnClickListener(
                        v -> openSearch()
                );

        findViewById(R.id.btnCustomerExploreServices)
                .setOnClickListener(
                        v -> openServiceList()
                );

        findViewById(R.id.cardCustomerBranches)
                .setOnClickListener(
                        v -> openBranchList()
                );

        findViewById(R.id.cardCustomerServices)
                .setOnClickListener(
                        v -> openServiceList()
                );

        findViewById(R.id.cardCustomerBarbers)
                .setOnClickListener(
                        v -> openBarberList()
                );

        findViewById(R.id.btnCustomerMyBookings)
                .setOnClickListener(
                        v -> showBookingOptions()
                );

        findViewById(R.id.txtCustomerSeeAllServices)
                .setOnClickListener(
                        v -> openServiceList()
                );

        findViewById(R.id.btnCustomerSeeBarbers)
                .setOnClickListener(
                        v -> openBarberList()
                );

        if (layoutCustomerUpcomingBooking != null) {
            layoutCustomerUpcomingBooking.setOnClickListener(
                    v -> openMyBookings()
            );
        }

        if (cardCustomerPromotion != null) {
            cardCustomerPromotion.setOnClickListener(
                    v -> openServiceList()
            );
        }
    }

    private void setupBottomNavigation() {
        customerBottomNav.setSelectedItemId(
                R.id.navCustomerHome
        );

        customerBottomNav.setOnItemSelectedListener(
                item -> {
                    int itemId = item.getItemId();

                    if (itemId == R.id.navCustomerHome) {
                        return true;
                    }

                    if (itemId == R.id.navCustomerExplore) {
                        openSearch();
                        return false;
                    }

                    if (itemId == R.id.navCustomerBookings) {
                        openMyBookings();
                        return false;
                    }

                    if (itemId == R.id.navCustomerProfile) {
                        showCustomerAccountOptions();
                        return false;
                    }

                    return false;
                }
        );
    }

    private void showBookingOptions() {
        if (!ensureCustomerSession()) {
            return;
        }

        String[] options = {
                "Lịch hẹn của tôi",
                "Lịch sử đặt lịch"
        };

        new MaterialAlertDialogBuilder(this)
                .setTitle("Quản lý lịch hẹn")
                .setItems(
                        options,
                        (dialog, which) -> {
                            if (which == 0) {
                                openMyBookings();
                            } else if (which == 1) {
                                openBookingHistory();
                            }
                        }
                )
                .setNegativeButton(
                        "Đóng",
                        (dialog, which) -> dialog.dismiss()
                )
                .show();
    }

    private void showCustomerAccountOptions() {
        if (!ensureCustomerSession()) {
            return;
        }

        String[] options = {
                "Barber yêu thích",
                "Hồ sơ khách hàng"
        };

        new MaterialAlertDialogBuilder(this)
                .setTitle("Tài khoản Customer")
                .setItems(
                        options,
                        (dialog, which) -> {
                            if (which == 0) {
                                openFavoriteBarbers();
                            } else if (which == 1) {
                                openCustomerProfile();
                            }
                        }
                )
                .setNegativeButton(
                        "Đóng",
                        (dialog, which) -> dialog.dismiss()
                )
                .show();
    }

    private void openBranchList() {
        startActivity(
                new Intent(
                        this,
                        CustomerBranchListActivity.class
                )
        );
    }

    private void openServiceList() {
        startActivity(
                new Intent(
                        this,
                        CustomerServiceListActivity.class
                )
        );
    }

    private void openBarberList() {
        startActivity(
                new Intent(
                        this,
                        CustomerBarberListActivity.class
                )
        );
    }

    private void openSearch() {
        startActivity(
                new Intent(
                        this,
                        CustomerSearchActivity.class
                )
        );
    }

    private void openMyBookings() {
        if (!ensureCustomerSession()) {
            return;
        }

        startActivity(
                new Intent(
                        this,
                        CustomerMyBookingsActivity.class
                )
        );
    }

    private void openBookingHistory() {
        if (!ensureCustomerSession()) {
            return;
        }

        startActivity(
                new Intent(
                        this,
                        CustomerBookingHistoryActivity.class
                )
        );
    }

    private void openFavoriteBarbers() {
        if (!ensureCustomerSession()) {
            return;
        }

        startActivity(
                new Intent(
                        this,
                        CustomerFavoriteBarbersActivity.class
                )
        );
    }

    private void openCustomerProfile() {
        if (!ensureCustomerSession()) {
            return;
        }

        startActivity(
                new Intent(
                        this,
                        CustomerProfileActivity.class
                )
        );
    }

    private void openFeaturedService(String serviceId) {
        ServiceResponse service =
                featuredServiceMap.get(serviceId);

        if (service == null
                || isBlank(service.getName())) {
            Toast.makeText(
                    this,
                    "Không tìm thấy dịch vụ.",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        Intent intent = new Intent(
                this,
                CustomerServiceListActivity.class
        );

        intent.putExtra(
                CustomerServiceListActivity.EXTRA_INITIAL_SEARCH_KEYWORD,
                service.getName()
        );

        startActivity(intent);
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

    private void openNotifications() {
        if (!ensureCustomerSession()) {
            return;
        }

        startActivity(
                new Intent(
                        this,
                        CustomerNotificationsActivity.class
                )
        );
    }

    private void showComingSoon(String feature) {
        Toast.makeText(
                this,
                feature + " sẽ được triển khai ở bước tiếp theo.",
                Toast.LENGTH_SHORT
        ).show();
    }
}
