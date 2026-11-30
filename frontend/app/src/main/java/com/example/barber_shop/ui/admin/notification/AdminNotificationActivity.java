
package com.example.barber_shop.ui.admin.notification;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.model.AdminNotification;
import com.example.barber_shop.data.repository.AdminNotificationRepository;
import com.example.barber_shop.ui.admin.booking.AdminBookingDetailActivity;
import com.example.barber_shop.ui.admin.review.AdminReviewActivity;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class AdminNotificationActivity
        extends AppCompatActivity
        implements AdminNotificationAdapter.OnNotificationActionListener {

    private static final String FILTER_ALL = "ALL";

    private static final String READ_ALL = "ALL";
    private static final String READ_UNREAD = "UNREAD";
    private static final String READ_READ = "READ";

    private static final String[] CATEGORY_LABELS = {
            "Tất cả loại thông báo",
            "Lịch hẹn mới",
            "Lịch hẹn đã hủy",
            "Cập nhật trạng thái lịch hẹn",
            "Đề xuất đổi lịch",
            "Kết quả đề xuất đổi lịch",
            "Yêu cầu nghỉ phép",
            "Đánh giá mới",
            "Cảnh báo hệ thống",
            "Thông báo chung"
    };

    private static final String[] CATEGORY_VALUES = {
            FILTER_ALL,
            AdminNotification.TYPE_BOOKING_CREATED,
            AdminNotification.TYPE_BOOKING_CANCELLED,
            AdminNotification.TYPE_BOOKING_STATUS_CHANGED,
            AdminNotification.TYPE_RESCHEDULE_REQUEST,
            AdminNotification.TYPE_RESCHEDULE_RESULT,
            AdminNotification.TYPE_LEAVE_REQUEST,
            AdminNotification.TYPE_REVIEW_CREATED,
            AdminNotification.TYPE_SYSTEM_ALERT,
            AdminNotification.TYPE_GENERAL
    };

    private static final String[] READ_LABELS = {
            "Tất cả trạng thái",
            "Chưa xem",
            "Đã xem"
    };

    private static final String[] READ_VALUES = {
            READ_ALL,
            READ_UNREAD,
            READ_READ
    };

    private Toolbar toolbar;

    private TextView txtTotalCount;
    private TextView txtUnreadCount;
    private TextView txtResultCount;
    private TextView txtEmptyTitle;
    private TextView txtEmptyMessage;
    private TextView txtErrorMessage;

    private EditText edtSearch;

    private AutoCompleteTextView actCategoryFilter;
    private AutoCompleteTextView actReadFilter;

    private View btnResetFilters;
    private View btnRefresh;
    private View btnRetry;

    private View progressHeader;
    private View layoutLoading;
    private View layoutEmpty;
    private View layoutError;

    private RecyclerView recyclerNotifications;

    private AdminNotificationAdapter notificationAdapter;

    private final List<AdminNotification> allNotifications =
            new ArrayList<>();

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    private String selectedCategory = FILTER_ALL;
    private String selectedReadStatus = READ_ALL;
    private String searchKeyword = "";

    private int loadGeneration = 0;
    private boolean loading = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_admin_notification
        );

        setupWindowInsets();

        if (!hasAdminSession()) {
            redirectToLogin();
            return;
        }

        initViews();
        setupToolbar();
        setupRecyclerView();
        setupSearch();
        setupCategoryFilter();
        setupReadFilter();
        setupActions();

        updateSummary();
        updateResultCount(0);
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (!hasAdminSession()) {
            if (!isFinishing()) {
                redirectToLogin();
            }
            return;
        }

        if (notificationAdapter != null) {
            loadNotifications();
        }
    }

    private void setupWindowInsets() {
        View root = findViewById(
                R.id.adminNotificationRoot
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
    }

    private void initViews() {
        toolbar = findViewById(
                R.id.toolbarAdminNotification
        );

        txtTotalCount = findViewById(
                R.id.txtAdminNotificationTotalCount
        );

        txtUnreadCount = findViewById(
                R.id.txtAdminNotificationUnreadCount
        );

        txtResultCount = findViewById(
                R.id.txtAdminNotificationResultCount
        );

        txtEmptyTitle = findViewById(
                R.id.txtAdminNotificationEmptyTitle
        );

        txtEmptyMessage = findViewById(
                R.id.txtAdminNotificationEmptyMessage
        );

        txtErrorMessage = findViewById(
                R.id.txtAdminNotificationErrorMessage
        );

        edtSearch = findViewById(
                R.id.edtAdminNotificationSearch
        );

        actCategoryFilter = findViewById(
                R.id.actAdminNotificationCategoryFilter
        );

        actReadFilter = findViewById(
                R.id.actAdminNotificationReadFilter
        );

        btnResetFilters = findViewById(
                R.id.btnAdminNotificationResetFilters
        );

        btnRefresh = findViewById(
                R.id.btnAdminNotificationRefresh
        );

        btnRetry = findViewById(
                R.id.btnAdminNotificationRetry
        );

        progressHeader = findViewById(
                R.id.progressAdminNotificationHeader
        );

        layoutLoading = findViewById(
                R.id.layoutAdminNotificationLoading
        );

        layoutEmpty = findViewById(
                R.id.layoutAdminNotificationEmpty
        );

        layoutError = findViewById(
                R.id.layoutAdminNotificationError
        );

        recyclerNotifications = findViewById(
                R.id.recyclerAdminNotifications
        );
    }

    private void setupToolbar() {
        toolbar.setNavigationOnClickListener(
                view -> getOnBackPressedDispatcher()
                        .onBackPressed()
        );
    }

    private void setupRecyclerView() {
        notificationAdapter =
                new AdminNotificationAdapter(this);

        recyclerNotifications.setLayoutManager(
                new LinearLayoutManager(this)
        );

        recyclerNotifications.setHasFixedSize(false);

        recyclerNotifications.setAdapter(
                notificationAdapter
        );
    }

    private void setupSearch() {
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
                        searchKeyword = normalizeSearch(
                                s == null ? "" : s.toString()
                        );

                        applyFilters();
                    }

                    @Override
                    public void afterTextChanged(
                            Editable s
                    ) {
                    }
                }
        );
    }

    private void setupCategoryFilter() {
        ArrayAdapter<String> adapter =
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_list_item_1,
                        CATEGORY_LABELS
                );

        actCategoryFilter.setAdapter(adapter);

        actCategoryFilter.setText(
                CATEGORY_LABELS[0],
                false
        );

        actCategoryFilter.setOnClickListener(
                view -> actCategoryFilter.showDropDown()
        );

        actCategoryFilter.setOnItemClickListener(
                (parent, view, position, id) -> {
                    if (position < 0
                            || position >= CATEGORY_VALUES.length) {
                        return;
                    }

                    selectedCategory =
                            CATEGORY_VALUES[position];

                    applyFilters();
                }
        );
    }

    private void setupReadFilter() {
        ArrayAdapter<String> adapter =
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_list_item_1,
                        READ_LABELS
                );

        actReadFilter.setAdapter(adapter);

        actReadFilter.setText(
                READ_LABELS[0],
                false
        );

        actReadFilter.setOnClickListener(
                view -> actReadFilter.showDropDown()
        );

        actReadFilter.setOnItemClickListener(
                (parent, view, position, id) -> {
                    if (position < 0
                            || position >= READ_VALUES.length) {
                        return;
                    }

                    selectedReadStatus =
                            READ_VALUES[position];

                    applyFilters();
                }
        );
    }

    private void setupActions() {
        btnResetFilters.setOnClickListener(
                view -> resetFilters()
        );

        btnRefresh.setOnClickListener(
                view -> loadNotifications()
        );

        btnRetry.setOnClickListener(
                view -> loadNotifications()
        );
    }

    private void resetFilters() {
        selectedCategory = FILTER_ALL;
        selectedReadStatus = READ_ALL;
        searchKeyword = "";

        actCategoryFilter.setText(
                CATEGORY_LABELS[0],
                false
        );

        actReadFilter.setText(
                READ_LABELS[0],
                false
        );

        edtSearch.setText("");

        applyFilters();
    }

    private void loadNotifications() {
        if (loading) {
            return;
        }

        if (!hasAdminSession()) {
            redirectToLogin();
            return;
        }

        loading = true;

        final int requestGeneration =
                ++loadGeneration;

        showLoadingState();

        executor.execute(() -> {
            List<AdminNotification> result = null;
            RuntimeException error = null;

            try {
                result =
                        AdminNotificationRepository
                                .getNotificationsForAdmin(
                                        getApplicationContext()
                                );

            } catch (RuntimeException exception) {
                error = exception;
            }

            final List<AdminNotification> loadedNotifications =
                    result;

            final RuntimeException loadError =
                    error;

            runOnUiThread(() -> {
                if (!isActivityActive()
                        || requestGeneration != loadGeneration) {
                    return;
                }

                loading = false;

                progressHeader.setVisibility(
                        View.GONE
                );

                btnRefresh.setEnabled(true);

                if (loadError != null) {
                    if (loadError instanceof SecurityException) {
                        redirectToLogin();
                        return;
                    }

                    showErrorState(
                            "Không thể tải danh sách thông báo. "
                                    + "Vui lòng thử lại."
                    );

                    return;
                }

                allNotifications.clear();

                if (loadedNotifications != null) {
                    allNotifications.addAll(
                            loadedNotifications
                    );
                }

                updateSummary();
                applyFilters();
            });
        });
    }

    private void showLoadingState() {
        progressHeader.setVisibility(
                View.VISIBLE
        );

        btnRefresh.setEnabled(false);

        layoutError.setVisibility(
                View.GONE
        );

        layoutEmpty.setVisibility(
                View.GONE
        );

        if (allNotifications.isEmpty()) {
            layoutLoading.setVisibility(
                    View.VISIBLE
            );

            recyclerNotifications.setVisibility(
                    View.GONE
            );

        } else {
            layoutLoading.setVisibility(
                    View.GONE
            );

            recyclerNotifications.setVisibility(
                    View.VISIBLE
            );
        }
    }

    private void showErrorState(
            @NonNull String errorMessage
    ) {
        layoutLoading.setVisibility(
                View.GONE
        );

        layoutEmpty.setVisibility(
                View.GONE
        );

        recyclerNotifications.setVisibility(
                View.GONE
        );

        layoutError.setVisibility(
                View.VISIBLE
        );

        txtErrorMessage.setText(
                errorMessage
        );
    }

    private void applyFilters() {
        if (notificationAdapter == null || loading) {
            return;
        }

        List<AdminNotification> filtered =
                new ArrayList<>();

        for (AdminNotification notification
                : allNotifications) {

            if (!matchesCategory(notification)) {
                continue;
            }

            if (!matchesReadStatus(notification)) {
                continue;
            }

            if (!matchesSearch(notification)) {
                continue;
            }

            filtered.add(notification);
        }

        notificationAdapter.submitNotifications(
                filtered
        );

        updateResultCount(
                filtered.size()
        );

        layoutLoading.setVisibility(
                View.GONE
        );

        layoutError.setVisibility(
                View.GONE
        );

        if (filtered.isEmpty()) {
            showEmptyState();
        } else {
            layoutEmpty.setVisibility(
                    View.GONE
            );

            recyclerNotifications.setVisibility(
                    View.VISIBLE
            );
        }
    }

    private boolean matchesCategory(
            @NonNull AdminNotification notification
    ) {
        return FILTER_ALL.equals(selectedCategory)
                || selectedCategory.equals(
                notification.getType()
        );
    }

    private boolean matchesReadStatus(
            @NonNull AdminNotification notification
    ) {
        if (READ_ALL.equals(selectedReadStatus)) {
            return true;
        }

        if (READ_UNREAD.equals(selectedReadStatus)) {
            return !notification.isRead();
        }

        if (READ_READ.equals(selectedReadStatus)) {
            return notification.isRead();
        }

        return true;
    }

    private boolean matchesSearch(
            @NonNull AdminNotification notification
    ) {
        if (searchKeyword.isEmpty()) {
            return true;
        }

        String searchContent =
                notification.getTitle()
                        + " "
                        + notification.getMessage()
                        + " "
                        + notification.getTypeDisplayName()
                        + " "
                        + notification.getRelatedEntityId();

        return normalizeSearch(
                searchContent
        ).contains(
                searchKeyword
        );
    }

    private void showEmptyState() {
        layoutLoading.setVisibility(
                View.GONE
        );

        layoutError.setVisibility(
                View.GONE
        );

        recyclerNotifications.setVisibility(
                View.GONE
        );

        layoutEmpty.setVisibility(
                View.VISIBLE
        );

        if (allNotifications.isEmpty()) {
            txtEmptyTitle.setText(
                    "Chưa có thông báo"
            );

            txtEmptyMessage.setText(
                    "Các sự kiện mới của hệ thống "
                            + "sẽ xuất hiện tại đây khi được ghi nhận."
            );

        } else {
            txtEmptyTitle.setText(
                    "Không tìm thấy thông báo"
            );

            txtEmptyMessage.setText(
                    "Không có thông báo phù hợp "
                            + "với điều kiện tìm kiếm hoặc bộ lọc."
            );
        }
    }

    private void updateSummary() {
        int total = allNotifications.size();
        int unread = 0;

        for (AdminNotification notification
                : allNotifications) {

            if (!notification.isRead()) {
                unread++;
            }
        }

        txtTotalCount.setText(
                String.valueOf(total)
        );

        txtUnreadCount.setText(
                String.valueOf(unread)
        );
    }

    private void updateResultCount(
            int resultCount
    ) {
        String resultText =
                "Hiển thị "
                        + resultCount
                        + " / "
                        + allNotifications.size()
                        + " thông báo";

        txtResultCount.setText(
                resultText
        );
    }

    @Override
    public void onNotificationClick(
            @NonNull AdminNotification notification
    ) {
        showNotificationDetails(notification);

        markNotificationAsRead(
                notification,
                false
        );
    }

    @Override
    public void onOpenRelatedClick(
            @NonNull AdminNotification notification
    ) {
        if (!canOpenRelated(notification)) {
            Toast.makeText(
                    this,
                    "Chưa hỗ trợ mở đối tượng liên quan này.",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        markNotificationAsRead(
                notification,
                true
        );
    }

    @Override
    public boolean canOpenRelated(
            @NonNull AdminNotification notification
    ) {
        if (!notification.hasRelatedEntity()) {
            return false;
        }

        String relatedType =
                notification.getRelatedEntityType();

        return AdminNotification.RELATED_TYPE_BOOKING.equals(
                relatedType
        ) || AdminNotification.RELATED_TYPE_REVIEW.equals(
                relatedType
        );
    }

    private void showNotificationDetails(
            @NonNull AdminNotification notification
    ) {
        StringBuilder content =
                new StringBuilder();

        content.append(
                notification.getTypeDisplayName()
        );

        content.append("\n\n");

        content.append(
                notification.getMessage()
        );

        content.append("\n\n");

        content.append("Thời gian: ");

        content.append(
                formatDateTime(
                        notification.getCreatedAtMillis()
                )
        );

        if (notification.hasRelatedEntity()) {
            content.append("\n\n");

            content.append(
                    getRelatedEntityLabel(
                            notification.getRelatedEntityType()
                    )
            );

            content.append(": ");

            content.append(
                    notification.getRelatedEntityId()
            );
        }

        MaterialAlertDialogBuilder builder =
                new MaterialAlertDialogBuilder(this)
                        .setTitle(
                                notification.getTitle()
                        )
                        .setMessage(
                                content.toString()
                        )
                        .setPositiveButton(
                                "Đóng",
                                (dialog, which) -> dialog.dismiss()
                        );

        if (canOpenRelated(notification)) {
            builder.setNeutralButton(
                    "Xem chi tiết",
                    (dialog, which) ->
                            onOpenRelatedClick(notification)
            );
        }

        builder.show();
    }

    private void markNotificationAsRead(
            @NonNull AdminNotification notification,
            boolean openRelatedAfter
    ) {
        if (notification.isRead()) {
            if (openRelatedAfter) {
                navigateToRelated(notification);
            }

            return;
        }

        executor.execute(() -> {
            AdminNotificationRepository.NotificationResult result =
                    null;

            RuntimeException error = null;

            try {
                result =
                        AdminNotificationRepository
                                .markAsReadForAdmin(
                                        getApplicationContext(),
                                        notification.getNotificationId()
                                );

            } catch (RuntimeException exception) {
                error = exception;
            }

            final AdminNotificationRepository.NotificationResult
                    readResult = result;

            final RuntimeException readError = error;

            runOnUiThread(() -> {
                if (!isActivityActive()) {
                    return;
                }

                if (readError instanceof SecurityException) {
                    redirectToLogin();
                    return;
                }

                if (readError != null) {
                    showToast(
                            "Không thể cập nhật trạng thái thông báo."
                    );

                    return;
                }

                if (readResult == null
                        || !readResult.isSuccess()) {

                    showToast(
                            readResult == null
                                    ? "Không thể cập nhật thông báo."
                                    : readResult.getMessage()
                    );

                    return;
                }

                loadNotifications();

                if (openRelatedAfter) {
                    navigateToRelated(
                            notification
                    );
                }
            });
        });
    }

    private void navigateToRelated(
            @NonNull AdminNotification notification
    ) {
        if (!hasAdminSession()) {
            redirectToLogin();
            return;
        }

        if (!canOpenRelated(notification)) {
            showToast(
                    "Chưa hỗ trợ điều hướng đến đối tượng này."
            );
            return;
        }

        String relatedType =
                notification.getRelatedEntityType();

        String relatedId =
                notification.getRelatedEntityId();

        if (AdminNotification.RELATED_TYPE_BOOKING.equals(
                relatedType
        )) {
            Intent intent = new Intent(
                    this,
                    AdminBookingDetailActivity.class
            );

            intent.putExtra(
                    AdminBookingDetailActivity.EXTRA_BOOKING_CODE,
                    relatedId
            );

            startActivity(intent);
            return;
        }

        if (AdminNotification.RELATED_TYPE_REVIEW.equals(
                relatedType
        )) {
            Intent intent = new Intent(
                    this,
                    AdminReviewActivity.class
            );

            startActivity(intent);
        }
    }

    @NonNull
    private static String getRelatedEntityLabel(
            @NonNull String type
    ) {
        switch (type) {
            case AdminNotification.RELATED_TYPE_BOOKING:
                return "Mã Booking";

            case AdminNotification.RELATED_TYPE_RESCHEDULE_REQUEST:
                return "Mã đề xuất đổi lịch";

            case AdminNotification.RELATED_TYPE_LEAVE_REQUEST:
                return "Mã yêu cầu nghỉ phép";

            case AdminNotification.RELATED_TYPE_REVIEW:
                return "Mã đánh giá";

            default:
                return "Đối tượng liên quan";
        }
    }

    @NonNull
    private static String formatDateTime(
            long timestamp
    ) {
        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        "dd/MM/yyyy, HH:mm",
                        new Locale("vi", "VN")
                );

        return formatter.format(
                new Date(timestamp)
        );
    }

    @NonNull
    private static String normalizeSearch(
            String value
    ) {
        if (value == null) {
            return "";
        }

        return value.trim().toLowerCase(
                new Locale("vi", "VN")
        );
    }

    private boolean hasAdminSession() {
        SessionManager sessionManager =
                new SessionManager(this);

        String userId =
                sessionManager.getUserId();

        return sessionManager.isAdmin()
                && userId != null
                && !userId.trim().isEmpty();
    }

    private void redirectToLogin() {
        if (isFinishing() || isDestroyed()) {
            return;
        }

        Toast.makeText(
                this,
                "Phiên Admin không hợp lệ. Vui lòng đăng nhập lại.",
                Toast.LENGTH_LONG
        ).show();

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

    private boolean isActivityActive() {
        return !isFinishing()
                && !isDestroyed();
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

    @Override
    protected void onDestroy() {
        loadGeneration++;

        executor.shutdownNow();

        if (recyclerNotifications != null) {
            recyclerNotifications.setAdapter(null);
        }

        super.onDestroy();
    }
}
