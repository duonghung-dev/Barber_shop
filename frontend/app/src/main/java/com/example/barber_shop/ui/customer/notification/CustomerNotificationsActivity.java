package com.example.barber_shop.ui.customer.notification;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.model.Notification;
import com.example.barber_shop.data.repository.NotificationRemoteRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.example.barber_shop.ui.customer.booking.CustomerBookingDetailActivity;
import com.example.barber_shop.ui.customer.booking.CustomerRescheduleBookingActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class CustomerNotificationsActivity
        extends AppCompatActivity {

    private static final int FILTER_ALL = 0;

    private static final int FILTER_UNREAD = 1;

    private MaterialToolbar toolbarCustomerNotifications;

    private TextView txtCustomerNotificationsUnreadCount;

    private MaterialButton btnCustomerNotificationsMarkAllRead;

    private MaterialButton btnCustomerNotificationsFilterAll;

    private MaterialButton btnCustomerNotificationsFilterUnread;

    private RecyclerView recyclerCustomerNotifications;

    private LinearLayout layoutCustomerNotificationsEmpty;

    private TextView txtCustomerNotificationsEmptyTitle;

    private TextView txtCustomerNotificationsEmptyMessage;

    private ProgressBar progressCustomerNotifications;

    private LinearLayout layoutCustomerNotificationsError;

    private TextView txtCustomerNotificationsError;

    private MaterialButton btnCustomerNotificationsRetry;

    private SessionManager sessionManager;

    private CustomerNotificationAdapter notificationAdapter;

    private final List<Notification> allNotifications =
            new ArrayList<>();

    private int currentFilter = FILTER_ALL;

    private boolean isDataReady = false;

    private boolean isLoading = false;

    private boolean isUpdatingReadStatus = false;

    private boolean isRedirectingToLogin = false;

    private boolean isActivityResumed = false;

    private int loadRequestVersion = 0;

    private int updateRequestVersion = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);

        if (!ensureCustomerSession()) {
            return;
        }

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_customer_notifications
        );

        setupWindowInsets();

        initViews();

        setupRecyclerView();

        setupListeners();

        updateActionStates();
    }

    @Override
    protected void onResume() {
        super.onResume();

        isActivityResumed = true;

        if (isFinishing()
                || isRedirectingToLogin
                || !ensureCustomerSession()) {
            return;
        }

        if (!isUpdatingReadStatus) {
            loadNotifications();
        }
    }

    @Override
    protected void onPause() {

        isActivityResumed = false;

        super.onPause();
    }

    @Override
    protected void onDestroy() {

        loadRequestVersion++;

        updateRequestVersion++;

        super.onDestroy();
    }

    private void setupWindowInsets() {

        View root = findViewById(
                R.id.customerNotificationsRoot
        );

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (view, windowInsets) -> {

                    Insets insets = windowInsets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
                    );

                    view.setPadding(
                            insets.left,
                            insets.top,
                            insets.right,
                            insets.bottom
                    );

                    return windowInsets;
                }
        );
    }

    private void initViews() {

        toolbarCustomerNotifications = findViewById(
                R.id.toolbarCustomerNotifications
        );

        txtCustomerNotificationsUnreadCount = findViewById(
                R.id.txtCustomerNotificationsUnreadCount
        );

        btnCustomerNotificationsMarkAllRead = findViewById(
                R.id.btnCustomerNotificationsMarkAllRead
        );

        btnCustomerNotificationsFilterAll = findViewById(
                R.id.btnCustomerNotificationsFilterAll
        );

        btnCustomerNotificationsFilterUnread = findViewById(
                R.id.btnCustomerNotificationsFilterUnread
        );

        recyclerCustomerNotifications = findViewById(
                R.id.recyclerCustomerNotifications
        );

        layoutCustomerNotificationsEmpty = findViewById(
                R.id.layoutCustomerNotificationsEmpty
        );

        txtCustomerNotificationsEmptyTitle = findViewById(
                R.id.txtCustomerNotificationsEmptyTitle
        );

        txtCustomerNotificationsEmptyMessage = findViewById(
                R.id.txtCustomerNotificationsEmptyMessage
        );

        progressCustomerNotifications = findViewById(
                R.id.progressCustomerNotifications
        );

        layoutCustomerNotificationsError = findViewById(
                R.id.layoutCustomerNotificationsError
        );

        txtCustomerNotificationsError = findViewById(
                R.id.txtCustomerNotificationsError
        );

        btnCustomerNotificationsRetry = findViewById(
                R.id.btnCustomerNotificationsRetry
        );
    }

    private void setupRecyclerView() {

        recyclerCustomerNotifications.setLayoutManager(
                new LinearLayoutManager(this)
        );

        notificationAdapter =
                new CustomerNotificationAdapter(
                        this::handleNotificationClick
                );

        recyclerCustomerNotifications.setAdapter(
                notificationAdapter
        );
    }

    private void setupListeners() {

        toolbarCustomerNotifications
                .setNavigationOnClickListener(
                        v -> finish()
                );

        btnCustomerNotificationsFilterAll
                .setOnClickListener(v -> {

                    if (!canInteract()) {
                        return;
                    }

                    currentFilter = FILTER_ALL;

                    displayNotifications();
                });

        btnCustomerNotificationsFilterUnread
                .setOnClickListener(v -> {

                    if (!canInteract()) {
                        return;
                    }

                    currentFilter = FILTER_UNREAD;

                    displayNotifications();
                });

        btnCustomerNotificationsMarkAllRead
                .setOnClickListener(
                        v -> markAllNotificationsAsRead()
                );

        btnCustomerNotificationsRetry
                .setOnClickListener(
                        v -> loadNotifications()
                );
    }

    private void loadNotifications() {

        if (isFinishing()
                || isDestroyed()
                || isUpdatingReadStatus) {
            return;
        }

        if (!ensureCustomerSession()) {
            return;
        }

        final String customerId = normalizeValue(
                sessionManager.getUserId()
        );

        if (customerId == null) {

            showLoadError(
                    "Không tìm thấy thông tin Customer."
            );

            return;
        }

        final int requestVersion =
                ++loadRequestVersion;

        showLoading();

        NotificationRemoteRepository
                .getMyNotificationModels(
                        getApplicationContext(),
                        new NotificationRemoteRepository
                                .NotificationModelsCallback() {

                            @Override
                            public void onSuccess(
                                    @NonNull List<Notification> notifications
                            ) {

                                runOnUiThread(() -> {

                                    if (!isValidLoadCallback(
                                            requestVersion,
                                            customerId
                                    )) {
                                        return;
                                    }

                                    List<Notification> validNotifications =
                                            new ArrayList<>();

                                    for (Notification notification
                                            : notifications) {

                                        if (notification == null) {
                                            continue;
                                        }

                                        if (!customerId.equals(
                                                notification.getRecipientUserId()
                                        )) {

                                            showLoadError(
                                                    "Dữ liệu thông báo không thuộc tài khoản hiện tại."
                                            );

                                            return;
                                        }

                                        validNotifications.add(
                                                notification
                                        );
                                    }

                                    allNotifications.clear();

                                    allNotifications.addAll(
                                            validNotifications
                                    );

                                    isLoading = false;

                                    isDataReady = true;

                                    displayNotifications();
                                });
                            }

                            @Override
                            public void onError(
                                    @NonNull String message
                            ) {

                                runOnUiThread(() -> {

                                    if (!isValidLoadCallback(
                                            requestVersion,
                                            customerId
                                    )) {
                                        return;
                                    }

                                    showLoadError(
                                            message
                                    );
                                });
                            }
                        }
                );
    }

    private void showLoading() {

        isLoading = true;

        isDataReady = false;

        recyclerCustomerNotifications.setVisibility(
                View.GONE
        );

        layoutCustomerNotificationsEmpty.setVisibility(
                View.GONE
        );

        layoutCustomerNotificationsError.setVisibility(
                View.GONE
        );

        progressCustomerNotifications.setVisibility(
                View.VISIBLE
        );

        txtCustomerNotificationsUnreadCount.setText(
                "Đang tải thông báo..."
        );

        updateActionStates();
    }

    private void displayNotifications() {

        if (!isDataReady) {
            return;
        }

        List<Notification> displayedNotifications =
                new ArrayList<>();

        for (Notification notification
                : allNotifications) {

            if (currentFilter == FILTER_ALL) {

                displayedNotifications.add(
                        notification
                );

                continue;
            }

            if (currentFilter == FILTER_UNREAD
                    && !notification.isRead()) {

                displayedNotifications.add(
                        notification
                );
            }
        }

        notificationAdapter.submitList(
                displayedNotifications
        );

        boolean isEmpty =
                displayedNotifications.isEmpty();

        recyclerCustomerNotifications.setVisibility(
                isEmpty ? View.GONE : View.VISIBLE
        );

        layoutCustomerNotificationsEmpty.setVisibility(
                isEmpty ? View.VISIBLE : View.GONE
        );

        layoutCustomerNotificationsError.setVisibility(
                View.GONE
        );

        progressCustomerNotifications.setVisibility(
                View.GONE
        );

        if (isEmpty) {
            updateEmptyState();
        }

        updateUnreadCount();

        updateActionStates();
    }

    private void updateEmptyState() {

        if (currentFilter == FILTER_ALL) {

            txtCustomerNotificationsEmptyTitle.setText(
                    "Chưa có thông báo"
            );

            txtCustomerNotificationsEmptyMessage.setText(
                    "Các thông báo mới về lịch hẹn "
                            + "của bạn sẽ xuất hiện tại đây."
            );

            return;
        }

        txtCustomerNotificationsEmptyTitle.setText(
                "Bạn đã đọc tất cả thông báo"
        );

        txtCustomerNotificationsEmptyMessage.setText(
                "Hiện tại không có thông báo chưa đọc. "
                        + "Bạn có thể chọn Tất cả để xem lại."
        );
    }

    private int countUnreadNotifications() {

        int unreadCount = 0;

        for (Notification notification
                : allNotifications) {

            if (!notification.isRead()) {

                unreadCount++;
            }
        }

        return unreadCount;
    }

    private void updateUnreadCount() {

        int unreadCount =
                countUnreadNotifications();

        txtCustomerNotificationsUnreadCount.setText(
                String.format(
                        Locale.getDefault(),
                        "%d thông báo chưa đọc",
                        unreadCount
                )
        );
    }

    private boolean canInteract() {

        return isDataReady
                && !isLoading
                && !isUpdatingReadStatus
                && !isFinishing()
                && !isDestroyed()
                && !isRedirectingToLogin;
    }

    private void updateActionStates() {

        boolean canInteract =
                canInteract();

        btnCustomerNotificationsFilterAll.setEnabled(
                canInteract
        );

        btnCustomerNotificationsFilterUnread.setEnabled(
                canInteract
        );

        updateFilterButtonAppearance(
                btnCustomerNotificationsFilterAll,
                currentFilter == FILTER_ALL
        );

        updateFilterButtonAppearance(
                btnCustomerNotificationsFilterUnread,
                currentFilter == FILTER_UNREAD
        );

        boolean hasUnread =
                countUnreadNotifications() > 0;

        btnCustomerNotificationsMarkAllRead.setEnabled(
                canInteract && hasUnread
        );

        btnCustomerNotificationsMarkAllRead.setText(
                isUpdatingReadStatus
                        ? "Đang xử lý..."
                        : "Đọc tất cả"
        );

        btnCustomerNotificationsRetry.setEnabled(
                !isLoading
                        && !isUpdatingReadStatus
                        && !isRedirectingToLogin
        );
    }

    private void updateFilterButtonAppearance(
            MaterialButton button,
            boolean selected
    ) {

        int primaryColor =
                ContextCompat.getColor(
                        this,
                        R.color.primary
                );

        int surfaceColor =
                ContextCompat.getColor(
                        this,
                        R.color.surface
                );

        int borderColor =
                ContextCompat.getColor(
                        this,
                        R.color.border_default
                );

        int whiteColor =
                ContextCompat.getColor(
                        this,
                        android.R.color.white
                );

        int backgroundColor =
                selected
                        ? primaryColor
                        : surfaceColor;

        button.setBackgroundTintList(
                ColorStateList.valueOf(
                        backgroundColor
                )
        );

        button.setTextColor(
                selected
                        ? whiteColor
                        : primaryColor
        );

        button.setStrokeColor(
                ColorStateList.valueOf(
                        borderColor
                )
        );

        button.setStrokeWidth(
                selected
                        ? 0
                        : dpToPx(1)
        );
    }

    private int dpToPx(int dp) {

        float density = getResources()
                .getDisplayMetrics()
                .density;

        return Math.round(
                dp * density
        );
    }

    private void handleNotificationClick(
            Notification notification
    ) {

        if (notification == null
                || !canInteract()) {

            return;
        }

        if (!ensureCustomerSession()) {
            return;
        }

        final String customerId = normalizeValue(
                sessionManager.getUserId()
        );

        if (customerId == null) {
            return;
        }

        if (!customerId.equals(
                notification.getRecipientUserId()
        )) {

            showToast(
                    "Bạn không có quyền xem thông báo này."
            );

            return;
        }

        if (notification.isRead()) {

            openNotificationTarget(
                    notification
            );

            return;
        }

        markNotificationAsRead(
                notification,
                customerId
        );
    }

    private void markNotificationAsRead(
            @NonNull Notification notification,
            @NonNull String customerId
    ) {

        final String notificationId = normalizeValue(
                notification.getNotificationId()
        );

        if (notificationId == null) {

            showToast(
                    "Không tìm thấy mã thông báo."
            );

            return;
        }

        isUpdatingReadStatus = true;

        final int requestVersion =
                ++updateRequestVersion;

        updateActionStates();

        NotificationRemoteRepository
                .markMyNotificationModelAsRead(
                        getApplicationContext(),
                        notificationId,
                        new NotificationRemoteRepository
                                .NotificationModelCallback() {

                            @Override
                            public void onSuccess(
                                    @NonNull Notification updatedNotification
                            ) {

                                runOnUiThread(() -> {

                                    if (!isValidUpdateCallback(
                                            requestVersion,
                                            customerId
                                    )) {
                                        return;
                                    }

                                    isUpdatingReadStatus = false;

                                    if (!notificationId.equals(
                                            updatedNotification
                                                    .getNotificationId()
                                    ) || !customerId.equals(
                                            updatedNotification
                                                    .getRecipientUserId()
                                    ) || !updatedNotification.isRead()) {

                                        showToast(
                                                "Kết quả cập nhật thông báo không hợp lệ."
                                        );

                                        loadNotifications();

                                        return;
                                    }

                                    replaceNotification(
                                            updatedNotification
                                    );

                                    displayNotifications();

                                    if (isActivityResumed) {

                                        openNotificationTarget(
                                                updatedNotification
                                        );
                                    }
                                });
                            }

                            @Override
                            public void onError(
                                    @NonNull String message
                            ) {

                                runOnUiThread(() -> {

                                    if (!isValidUpdateCallback(
                                            requestVersion,
                                            customerId
                                    )) {
                                        return;
                                    }

                                    isUpdatingReadStatus = false;

                                    showToast(
                                            message
                                    );

                                    loadNotifications();
                                });
                            }
                        }
                );
    }

    private void replaceNotification(
            @NonNull Notification updatedNotification
    ) {

        for (int i = 0;
             i < allNotifications.size();
             i++) {

            Notification notification =
                    allNotifications.get(i);

            if (updatedNotification
                    .getNotificationId()
                    .equals(
                            notification.getNotificationId()
                    )) {

                allNotifications.set(
                        i,
                        updatedNotification
                );

                return;
            }
        }

        allNotifications.add(
                updatedNotification
        );
    }

    private void markAllNotificationsAsRead() {

        if (!canInteract()) {
            return;
        }

        if (countUnreadNotifications() == 0) {

            showToast(
                    "Không có thông báo chưa đọc."
            );

            return;
        }

        if (!ensureCustomerSession()) {
            return;
        }

        final String customerId = normalizeValue(
                sessionManager.getUserId()
        );

        if (customerId == null) {
            return;
        }

        isUpdatingReadStatus = true;

        final int requestVersion =
                ++updateRequestVersion;

        updateActionStates();

        NotificationRemoteRepository
                .markAllMyNotificationsAsRead(
                        getApplicationContext(),
                        new NotificationRemoteRepository
                                .MarkAllReadCallback() {

                            @Override
                            public void onSuccess(
                                    int updatedCount,
                                    int unreadCount
                            ) {

                                runOnUiThread(() -> {

                                    if (!isValidUpdateCallback(
                                            requestVersion,
                                            customerId
                                    )) {
                                        return;
                                    }

                                    isUpdatingReadStatus = false;

                                    if (updatedCount > 0) {

                                        showToast(
                                                "Đã đánh dấu "
                                                        + updatedCount
                                                        + " thông báo là đã đọc."
                                        );

                                    } else {

                                        showToast(
                                                "Không còn thông báo chưa đọc."
                                        );
                                    }

                                    loadNotifications();
                                });
                            }

                            @Override
                            public void onError(
                                    @NonNull String message
                            ) {

                                runOnUiThread(() -> {

                                    if (!isValidUpdateCallback(
                                            requestVersion,
                                            customerId
                                    )) {
                                        return;
                                    }

                                    isUpdatingReadStatus = false;

                                    showToast(
                                            message
                                    );

                                    loadNotifications();
                                });
                            }
                        }
                );
    }

    private void openNotificationTarget(
            @NonNull Notification notification
    ) {

        if (!isActivityResumed
                || isFinishing()
                || isDestroyed()) {

            return;
        }

        if (!ensureCustomerSession()) {
            return;
        }

        if (notification.isRescheduleReference()) {

            openRescheduleDetail(
                    notification.getRescheduleRequestId()
            );

            return;
        }

        if (notification.isBookingReference()) {

            openBookingDetail(
                    notification.getBookingId()
            );

            return;
        }

        String bookingCode = normalizeValue(
                notification.getBookingCode()
        );

        if (bookingCode != null) {

            openBookingDetail(
                    bookingCode
            );

            return;
        }

        showToast(
                "Không tìm thấy thông tin liên quan đến thông báo."
        );
    }

    private void openBookingDetail(
            String bookingId
    ) {

        bookingId = normalizeValue(
                bookingId
        );

        if (!isValidUuid(bookingId)) {

            showToast(
                    "Mã lịch hẹn không hợp lệ."
            );

            return;
        }

        if (!ensureCustomerSession()) {
            return;
        }

        Intent intent = new Intent(
                CustomerNotificationsActivity.this,
                CustomerBookingDetailActivity.class
        );

        intent.putExtra(
                CustomerBookingDetailActivity.EXTRA_BOOKING_CODE,
                bookingId
        );

        startActivity(intent);
    }

    private void openRescheduleDetail(
            String requestId
    ) {

        requestId = normalizeValue(
                requestId
        );

        if (!isValidUuid(requestId)) {

            showToast(
                    "Mã đề xuất đổi lịch không hợp lệ."
            );

            return;
        }

        if (!ensureCustomerSession()) {
            return;
        }

        Intent intent = new Intent(
                CustomerNotificationsActivity.this,
                CustomerRescheduleBookingActivity.class
        );

        intent.putExtra(
                CustomerRescheduleBookingActivity
                        .EXTRA_RESCHEDULE_REQUEST_ID,
                requestId
        );

        startActivity(intent);
    }

    private void showLoadError(
            String message
    ) {

        isLoading = false;

        isDataReady = false;

        allNotifications.clear();

        notificationAdapter.submitList(
                new ArrayList<>()
        );

        recyclerCustomerNotifications.setVisibility(
                View.GONE
        );

        layoutCustomerNotificationsEmpty.setVisibility(
                View.GONE
        );

        progressCustomerNotifications.setVisibility(
                View.GONE
        );

        String normalizedMessage = normalizeValue(
                message
        );

        txtCustomerNotificationsError.setText(
                normalizedMessage != null
                        ? normalizedMessage
                        : "Không thể tải danh sách thông báo."
        );

        layoutCustomerNotificationsError.setVisibility(
                View.VISIBLE
        );

        txtCustomerNotificationsUnreadCount.setText(
                "Chưa thể cập nhật"
        );

        updateActionStates();
    }

    private boolean isValidLoadCallback(
            int requestVersion,
            String customerId
    ) {

        if (isFinishing()
                || isDestroyed()
                || isRedirectingToLogin) {

            return false;
        }

        if (requestVersion != loadRequestVersion) {

            return false;
        }

        if (!isSameCustomer(customerId)) {

            openLogin();

            return false;
        }

        return true;
    }

    private boolean isValidUpdateCallback(
            int requestVersion,
            String customerId
    ) {

        if (isFinishing()
                || isDestroyed()
                || isRedirectingToLogin) {

            return false;
        }

        if (requestVersion != updateRequestVersion) {

            return false;
        }

        if (!isSameCustomer(customerId)) {

            openLogin();

            return false;
        }

        return true;
    }

    private boolean ensureCustomerSession() {

        if (isRedirectingToLogin
                || isFinishing()
                || isDestroyed()) {

            return false;
        }

        if (sessionManager == null
                || !sessionManager.isCustomer()
                || !sessionManager.hasAuthenticatedSession()
                || normalizeValue(
                sessionManager.getUserId()
        ) == null) {

            openLogin();

            return false;
        }

        return true;
    }

    private boolean isSameCustomer(
            String expectedCustomerId
    ) {

        if (sessionManager == null
                || !sessionManager.isCustomer()
                || !sessionManager.hasAuthenticatedSession()) {

            return false;
        }

        String currentCustomerId = normalizeValue(
                sessionManager.getUserId()
        );

        return currentCustomerId != null
                && currentCustomerId.equals(
                expectedCustomerId
        );
    }

    private boolean isValidUuid(
            String value
    ) {

        if (value == null) {

            return false;
        }

        return value.matches(
                "^[0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}$"
        );
    }

    private String normalizeValue(
            String value
    ) {

        if (value == null) {

            return null;
        }

        String normalized =
                value.trim();

        return normalized.isEmpty()
                ? null
                : normalized;
    }

    private void showToast(
            String message
    ) {

        if (isFinishing()
                || isDestroyed()
                || !isActivityResumed) {

            return;
        }

        Toast.makeText(
                this,
                message,
                Toast.LENGTH_SHORT
        ).show();
    }

    private void openLogin() {

        if (isRedirectingToLogin
                || isFinishing()
                || isDestroyed()) {

            return;
        }

        isRedirectingToLogin = true;

        loadRequestVersion++;

        updateRequestVersion++;

        Intent intent = new Intent(
                CustomerNotificationsActivity.this,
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