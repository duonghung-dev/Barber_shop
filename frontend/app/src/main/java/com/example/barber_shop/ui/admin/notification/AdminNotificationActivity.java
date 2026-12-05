package com.example.barber_shop.ui.admin.notification;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.dto.response.BookingResponse;
import com.example.barber_shop.data.remote.dto.response.NotificationResponse;
import com.example.barber_shop.data.remote.dto.response.RescheduleResponse;
import com.example.barber_shop.data.repository.AdminBookingRemoteRepository;
import com.example.barber_shop.data.repository.AdminNotificationRemoteRepository;
import com.example.barber_shop.data.repository.AdminRescheduleRemoteRepository;
import com.example.barber_shop.ui.admin.booking.AdminBookingDetailActivity;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public final class AdminNotificationActivity
        extends AppCompatActivity
        implements AdminNotificationAdapter.OnNotificationActionListener {

    private static final String FILTER_ALL = "ALL";

    private static final String STATE_SESSION =
            "admin_notification_session";

    private static final String STATE_SEARCH =
            "admin_notification_search";

    private static final String STATE_CATEGORY =
            "admin_notification_category";

    private static final String STATE_STATUS =
            "admin_notification_status";

    private static final String[] CATEGORY_VALUES = {
            FILTER_ALL,
            NotificationResponse.TYPE_BOOKING_CREATED,
            NotificationResponse.TYPE_BOOKING_CONFIRMED,
            NotificationResponse.TYPE_BOOKING_CANCELLED,
            NotificationResponse.TYPE_BOOKING_COMPLETED,
            NotificationResponse.TYPE_RESCHEDULE_REQUESTED,
            NotificationResponse.TYPE_RESCHEDULE_ACCEPTED,
            NotificationResponse.TYPE_RESCHEDULE_REJECTED
    };

    private static final String[] CATEGORY_LABELS = {
            "Tất cả loại",
            "Lịch hẹn mới",
            "Xác nhận lịch hẹn",
            "Hủy lịch hẹn",
            "Hoàn thành lịch hẹn",
            "Đề xuất đổi lịch",
            "Chấp nhận đổi lịch",
            "Từ chối đổi lịch"
    };

    private static final String[] STATUS_VALUES = {
            FILTER_ALL,
            NotificationResponse.STATUS_UNREAD,
            NotificationResponse.STATUS_READ
    };

    private static final String[] STATUS_LABELS = {
            "Tất cả trạng thái",
            "Chưa đọc",
            "Đã đọc"
    };

    private final List<NotificationResponse> allNotifications =
            new ArrayList<>();

    private SessionManager sessionManager;

    private SessionManager.SessionSnapshot screenSession;

    private AdminNotificationAdapter notificationAdapter;

    private TextInputEditText edtSearch;

    private MaterialAutoCompleteTextView actCategoryFilter;

    private MaterialAutoCompleteTextView actReadFilter;

    private RecyclerView recyclerNotifications;

    @Nullable
    private AlertDialog activeDialog;

    private String selectedCategory = FILTER_ALL;

    private String selectedReadStatus = FILTER_ALL;

    private String searchKeyword = "";

    private int requestVersion = 0;

    private boolean initialized = false;

    private boolean loading = false;

    private boolean loadingDetail = false;

    private boolean updatingReadStatus = false;

    private boolean verificationRequired = false;

    private boolean dataReady = false;

    private boolean updatingControls = false;

    private boolean redirectingToLogin = false;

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

        screenSession =
                sessionManager.getSessionSnapshot();

        if (!ensureAdminSession()) {
            return;
        }

        restoreFilterState(savedInstanceState);

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_admin_notification
        );

        setupWindowInsets();

        initViews();

        setupRecyclerView();

        setupFilters();

        setupListeners();

        setupBackHandler();

        updatingControls = true;

        edtSearch.setText(searchKeyword);

        updateFilterLabels();

        updatingControls = false;

        initialized = true;

        clearStatistics();

        updateControlAvailability();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (!initialized
                || redirectingToLogin
                || !ensureAdminSession()) {

            return;
        }

        if (!isBusy() && activeDialog == null) {

            loadNotifications();
        }
    }

    private void setupWindowInsets() {

        View root = findViewById(
                R.id.adminNotificationRoot
        );

        int initialLeft = root.getPaddingLeft();
        int initialTop = root.getPaddingTop();
        int initialRight = root.getPaddingRight();
        int initialBottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (view, windowInsets) -> {

                    Insets insets =
                            windowInsets.getInsets(
                                    WindowInsetsCompat.Type.systemBars()
                                            | WindowInsetsCompat.Type.ime()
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

        edtSearch = findViewById(
                R.id.edtAdminNotificationSearch
        );

        actCategoryFilter = findViewById(
                R.id.actAdminNotificationCategoryFilter
        );

        actReadFilter = findViewById(
                R.id.actAdminNotificationReadFilter
        );

        recyclerNotifications = findViewById(
                R.id.recyclerAdminNotifications
        );

        edtSearch.setSaveEnabled(false);

        actCategoryFilter.setSaveEnabled(false);

        actReadFilter.setSaveEnabled(false);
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

        notificationAdapter.setInteractionEnabled(false);
    }

    private void setupFilters() {

        ArrayAdapter<String> categoryAdapter =
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_dropdown_item_1line,
                        CATEGORY_LABELS
                );

        actCategoryFilter.setAdapter(
                categoryAdapter
        );

        actCategoryFilter.setOnClickListener(
                v -> {

                    if (canInteract()) {
                        actCategoryFilter.showDropDown();
                    }
                }
        );

        actCategoryFilter.setOnItemClickListener(
                (parent, view, position, id) -> {

                    if (!canInteract()) {

                        updateFilterLabels();

                        return;
                    }

                    if (position >= 0
                            && position < CATEGORY_VALUES.length) {

                        selectedCategory =
                                CATEGORY_VALUES[position];

                        updateFilterLabels();

                        applyFilters();
                    }
                }
        );

        ArrayAdapter<String> statusAdapter =
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_dropdown_item_1line,
                        STATUS_LABELS
                );

        actReadFilter.setAdapter(statusAdapter);

        actReadFilter.setOnClickListener(
                v -> {

                    if (canInteract()) {
                        actReadFilter.showDropDown();
                    }
                }
        );

        actReadFilter.setOnItemClickListener(
                (parent, view, position, id) -> {

                    if (!canInteract()) {

                        updateFilterLabels();

                        return;
                    }

                    if (position >= 0
                            && position < STATUS_VALUES.length) {

                        selectedReadStatus =
                                STATUS_VALUES[position];

                        updateFilterLabels();

                        applyFilters();
                    }
                }
        );
    }

    private void setupListeners() {

        MaterialToolbar toolbar = findViewById(
                R.id.toolbarAdminNotification
        );

        toolbar.setNavigationOnClickListener(
                v -> handleBack()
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

                        searchKeyword = s == null
                                ? ""
                                : s.toString();

                        if (canInteract()) {

                            applyFilters();
                        }
                    }

                    @Override
                    public void afterTextChanged(
                            Editable editable
                    ) {
                    }
                }
        );

        edtSearch.setOnEditorActionListener(
                (v, actionId, event) -> {

                    if (actionId == EditorInfo.IME_ACTION_SEARCH) {

                        hideKeyboard();

                        edtSearch.clearFocus();

                        return true;
                    }

                    return false;
                }
        );

        view(R.id.btnAdminNotificationResetFilters)
                .setOnClickListener(v -> resetFilters());

        view(R.id.btnAdminNotificationRefresh)
                .setOnClickListener(v -> loadNotifications());

        view(R.id.btnAdminNotificationRetry)
                .setOnClickListener(v -> loadNotifications());

        view(R.id.btnAdminNotificationReload)
                .setOnClickListener(v -> loadNotifications());

        view(R.id.btnAdminNotificationMarkAllRead)
                .setOnClickListener(v -> confirmMarkAllRead());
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

        if (updatingReadStatus) {

            showToast(
                    "Đang cập nhật trạng thái thông báo."
            );

            return;
        }

        finish();
    }

    private void loadNotifications() {

        if (!initialized
                || isBusy()
                || activeDialog != null
                || !ensureAdminSession()) {

            return;
        }

        int version = ++requestVersion;

        hideKeyboard();

        edtSearch.clearFocus();

        loading = true;

        dataReady = false;

        allNotifications.clear();

        notificationAdapter.clearNotifications();

        clearStatistics();

        visible(
                R.id.cardAdminNotificationActiveFilters,
                false
        );

        visible(
                R.id.cardAdminNotificationWarning,
                false
        );

        text(R.id.txtAdminNotificationResultCount)
                .setText("Đang tải thông báo...");

        text(R.id.txtAdminNotificationLoadingMessage)
                .setText("Đang tải danh sách thông báo...");

        setContentState(
                ContentState.LOADING
        );

        updateControlAvailability();

        AdminNotificationRemoteRepository
                .getMyNotifications(
                        this,
                        new AdminNotificationRemoteRepository
                                .ResultCallback<List<NotificationResponse>>() {

                            @Override
                            public void onSuccess(
                                    @NonNull List<NotificationResponse> data
                            ) {
                                if (!canHandleResult(version)) {
                                    return;
                                }

                                for (NotificationResponse notification : data) {

                                    if (!isOwnedNotification(notification)) {

                                        showLoadError(
                                                "Dữ liệu thông báo "
                                                        + "không hợp lệ."
                                        );

                                        return;
                                    }
                                }

                                allNotifications.clear();

                                allNotifications.addAll(data);

                                sortNotifications();

                                loading = false;

                                dataReady = true;

                                verificationRequired = false;

                                visible(
                                        R.id.layoutAdminNotificationMarkAll,
                                        true
                                );

                                updateStatistics();

                                applyFilters();

                                updateControlAvailability();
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

    private void sortNotifications() {

        allNotifications.sort(
                (first, second) -> {

                    Long firstTimestamp =
                            first.getCreatedAtTimestamp();

                    Long secondTimestamp =
                            second.getCreatedAtTimestamp();

                    long firstValue =
                            firstTimestamp == null
                                    ? Long.MIN_VALUE
                                    : firstTimestamp;

                    long secondValue =
                            secondTimestamp == null
                                    ? Long.MIN_VALUE
                                    : secondTimestamp;

                    int result =
                            Long.compare(
                                    secondValue,
                                    firstValue
                            );

                    return result != 0
                            ? result
                            : first.getId()
                            .compareToIgnoreCase(second.getId());
                }
        );
    }

    private void updateStatistics() {

        int totalCount =
                allNotifications.size();

        int unreadCount =
                countUnreadNotifications();

        int readCount =
                totalCount - unreadCount;

        text(R.id.txtAdminNotificationTotalCount)
                .setText(String.valueOf(totalCount));

        text(R.id.txtAdminNotificationUnreadCount)
                .setText(String.valueOf(unreadCount));

        text(R.id.txtAdminNotificationReadCount)
                .setText(String.valueOf(readCount));

        text(R.id.txtAdminNotificationSummaryScope)
                .setText("Tất cả");

        text(R.id.txtAdminNotificationMarkAllHint)
                .setText(
                        unreadCount > 0
                                ? "Áp dụng cho toàn bộ thông báo của tài khoản."
                                : "Bạn không còn thông báo chưa đọc."
                );
    }

    private int countUnreadNotifications() {

        int count = 0;

        for (NotificationResponse notification
                : allNotifications) {

            if (notification.isUnread()) {

                count++;
            }
        }

        return count;
    }

    private void clearStatistics() {

        text(R.id.txtAdminNotificationTotalCount)
                .setText("—");

        text(R.id.txtAdminNotificationUnreadCount)
                .setText("—");

        text(R.id.txtAdminNotificationReadCount)
                .setText("—");

        visible(
                R.id.layoutAdminNotificationMarkAll,
                false
        );
    }

    private void applyFilters() {

        if (!dataReady
                || loading
                || !ensureAdminSession()) {

            return;
        }

        List<NotificationResponse> filteredNotifications =
                new ArrayList<>();

        String keyword =
                normalizeSearch(searchKeyword);

        for (NotificationResponse notification
                : allNotifications) {

            if (!FILTER_ALL.equals(selectedCategory)
                    && !selectedCategory.equals(
                    notification.getType()
            )) {

                continue;
            }

            if (!FILTER_ALL.equals(selectedReadStatus)
                    && !selectedReadStatus.equals(
                    notification.getStatus()
            )) {

                continue;
            }

            if (!matchesSearch(
                    notification,
                    keyword
            )) {

                continue;
            }

            filteredNotifications.add(notification);
        }

        notificationAdapter.submitNotifications(
                filteredNotifications
        );

        text(R.id.txtAdminNotificationResultCount)
                .setText(
                        "Hiển thị "
                                + filteredNotifications.size()
                                + "/"
                                + allNotifications.size()
                                + " thông báo"
                );

        updateActiveFilters();

        if (filteredNotifications.isEmpty()) {

            boolean filtered = hasFilters();

            text(R.id.txtAdminNotificationEmptyTitle)
                    .setText(
                            filtered
                                    ? "Không tìm thấy thông báo"
                                    : "Chưa có thông báo"
                    );

            text(R.id.txtAdminNotificationEmptyMessage)
                    .setText(
                            filtered
                                    ? "Không có thông báo phù hợp "
                                      + "với từ khóa hoặc bộ lọc."
                                    : "Thông báo của tài khoản "
                                      + "sẽ xuất hiện tại đây."
                    );

            setContentState(ContentState.EMPTY);

        } else {

            setContentState(ContentState.LIST);
        }

        updateControlAvailability();
    }

    private boolean matchesSearch(
            @NonNull NotificationResponse notification,
            @NonNull String keyword
    ) {
        if (keyword.isEmpty()) {
            return true;
        }

        String searchable =
                safeText(notification.getId())
                        + " "
                        + safeText(notification.getTitle())
                        + " "
                        + safeText(notification.getMessage())
                        + " "
                        + safeText(notification.getType())
                        + " "
                        + notification.getTypeDisplayName()
                        + " "
                        + AdminNotificationAdapter.getTypeDisplayName(
                        notification.getType()
                )
                        + " "
                        + notification.getStatusDisplayName()
                        + " "
                        + safeText(notification.getStatus())
                        + " "
                        + safeText(notification.getReferenceType())
                        + " "
                        + safeText(notification.getReferenceId())
                        + " "
                        + notification.getReferenceTypeDisplayName()
                        + " "
                        + AdminNotificationAdapter.formatDateTime(
                        notification.getCreatedAtTimestamp()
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

    private void resetFilters() {

        if (!canInteract()) {

            return;
        }

        selectedCategory = FILTER_ALL;

        selectedReadStatus = FILTER_ALL;

        searchKeyword = "";

        updatingControls = true;

        edtSearch.setText("");

        updateFilterLabels();

        updatingControls = false;

        hideKeyboard();

        edtSearch.clearFocus();

        applyFilters();
    }

    private void updateFilterLabels() {

        actCategoryFilter.setText(
                findLabel(
                        selectedCategory,
                        CATEGORY_VALUES,
                        CATEGORY_LABELS
                ),
                false
        );

        actReadFilter.setText(
                findLabel(
                        selectedReadStatus,
                        STATUS_VALUES,
                        STATUS_LABELS
                ),
                false
        );
    }

    private void updateActiveFilters() {

        List<String> labels =
                new ArrayList<>();

        if (!safeText(searchKeyword).isEmpty()) {

            labels.add(
                    "Tìm kiếm: "
                            + searchKeyword.trim()
            );
        }

        if (!FILTER_ALL.equals(selectedCategory)) {

            labels.add(
                    findLabel(
                            selectedCategory,
                            CATEGORY_VALUES,
                            CATEGORY_LABELS
                    )
            );
        }

        if (!FILTER_ALL.equals(selectedReadStatus)) {

            labels.add(
                    findLabel(
                            selectedReadStatus,
                            STATUS_VALUES,
                            STATUS_LABELS
                    )
            );
        }

        text(R.id.txtAdminNotificationActiveFilters)
                .setText(
                        android.text.TextUtils.join(
                                " • ",
                                labels
                        )
                );

        visible(
                R.id.cardAdminNotificationActiveFilters,
                !labels.isEmpty()
        );
    }

    private boolean hasFilters() {

        return !safeText(searchKeyword).isEmpty()
                || !FILTER_ALL.equals(selectedCategory)
                || !FILTER_ALL.equals(selectedReadStatus);
    }

    @NonNull
    private static String findLabel(
            @Nullable String value,
            @NonNull String[] values,
            @NonNull String[] labels
    ) {
        for (int i = 0; i < values.length; i++) {

            if (values[i].equals(value)) {

                return labels[i];
            }
        }

        return labels[0];
    }

    @Override
    public void onNotificationClick(
            @NonNull NotificationResponse notification
    ) {
        openNotification(
                notification,
                false
        );
    }

    @Override
    public void onOpenRelatedClick(
            @NonNull NotificationResponse notification
    ) {
        openNotification(
                notification,
                true
        );
    }

    @Override
    public boolean canOpenRelated(
            @NonNull NotificationResponse notification
    ) {
        if (!hasValidAdminSession()
                || !isOwnedNotification(notification)
                || !notification.hasReference()) {

            return false;
        }

        if (notification.isBookingReference()) {

            return NotificationResponse.isValidUuid(
                    notification.getBookingId()
            );
        }

        if (notification.isRescheduleReference()) {

            return NotificationResponse.isValidUuid(
                    notification.getRescheduleRequestId()
            );
        }

        return false;
    }

    private void openNotification(
            @NonNull NotificationResponse notification,
            boolean openRelatedAfter
    ) {
        if (!canInteract()
                || !isOwnedNotification(notification)) {

            return;
        }

        if (openRelatedAfter
                && !canOpenRelated(notification)) {

            showToast(
                    "Không thể mở đối tượng liên quan."
            );

            return;
        }

        hideKeyboard();

        edtSearch.clearFocus();

        loadingDetail = true;

        int version = ++requestVersion;

        updateControlAvailability();

        AdminNotificationRemoteRepository
                .getMyNotificationById(
                        this,
                        notification.getId(),
                        new AdminNotificationRemoteRepository
                                .ResultCallback<NotificationResponse>() {

                            @Override
                            public void onSuccess(
                                    @NonNull NotificationResponse latest
                            ) {
                                if (!canHandleResult(version)) {
                                    return;
                                }

                                if (!isOwnedNotification(latest)
                                        || !latest.matchesId(
                                        notification.getId()
                                )) {

                                    finishDetailError(
                                            "Dữ liệu thông báo không khớp."
                                    );

                                    return;
                                }

                                loadingDetail = false;

                                replaceNotification(latest);

                                if (latest.isUnread()) {

                                    markNotificationAsRead(
                                            version,
                                            latest,
                                            openRelatedAfter
                                    );

                                } else {

                                    updateControlAvailability();

                                    completeNotificationOpen(
                                            latest,
                                            openRelatedAfter
                                    );
                                }
                            }

                            @Override
                            public void onError(
                                    @NonNull String message
                            ) {
                                if (!canHandleResult(version)) {
                                    return;
                                }

                                finishDetailError(message);
                            }
                        }
                );
    }

    private void markNotificationAsRead(
            int version,
            @NonNull NotificationResponse notification,
            boolean openRelatedAfter
    ) {
        if (!canHandleResult(version)) {

            return;
        }

        if (!isOwnedNotification(notification)) {

            finishDetailError(
                    "Thông báo không thuộc tài khoản hiện tại."
            );

            return;
        }

        if (notification.isRead()) {

            completeNotificationOpen(
                    notification,
                    openRelatedAfter
            );

            return;
        }

        updatingReadStatus = true;

        text(R.id.txtAdminNotificationProcessingMessage)
                .setText("Đang đánh dấu thông báo đã đọc...");

        updateControlAvailability();

        AdminNotificationRemoteRepository
                .markMyNotificationAsRead(
                        this,
                        notification.getId(),
                        new AdminNotificationRemoteRepository
                                .UpdateCallback<NotificationResponse>() {

                            @Override
                            public void onSuccess(
                                    @NonNull NotificationResponse updated
                            ) {
                                if (!canHandleResult(version)) {
                                    return;
                                }

                                if (!isOwnedNotification(updated)
                                        || !updated.matchesId(
                                        notification.getId()
                                )
                                        || !updated.isRead()) {

                                    finishUpdateError(
                                            "Kết quả cập nhật thông báo "
                                                    + "không hợp lệ.",
                                            true
                                    );

                                    return;
                                }

                                updatingReadStatus = false;

                                verificationRequired = false;

                                replaceNotification(updated);

                                updateControlAvailability();

                                completeNotificationOpen(
                                        updated,
                                        openRelatedAfter
                                );
                            }

                            @Override
                            public void onError(
                                    @NonNull String message
                            ) {
                                if (!canHandleResult(version)) {
                                    return;
                                }

                                finishUpdateError(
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

                                finishUpdateError(
                                        message,
                                        true
                                );
                            }
                        }
                );
    }

    private void completeNotificationOpen(
            @NonNull NotificationResponse notification,
            boolean openRelatedAfter
    ) {
        if (!ensureAdminSession()
                || !isOwnedNotification(notification)) {

            return;
        }

        if (openRelatedAfter) {

            navigateToRelated(notification);

        } else {

            showNotificationDetails(notification);
        }
    }

    private void replaceNotification(
            @NonNull NotificationResponse updated
    ) {
        if (!isOwnedNotification(updated)) {

            return;
        }

        boolean found = false;

        for (int i = 0; i < allNotifications.size(); i++) {

            if (allNotifications.get(i).matchesId(
                    updated.getId()
            )) {

                allNotifications.set(i, updated);

                found = true;

                break;
            }
        }

        if (!found) {

            allNotifications.add(updated);
        }

        sortNotifications();

        updateStatistics();

        applyFilters();
    }

    private void showNotificationDetails(
            @NonNull NotificationResponse notification
    ) {
        if (!ensureAdminSession()
                || !isOwnedNotification(notification)) {

            return;
        }

        StringBuilder content =
                new StringBuilder();

        content.append("Loại thông báo: ")
                .append(notification.getTypeDisplayName());

        content.append("\n\nTrạng thái: ")
                .append(notification.getStatusDisplayName());

        content.append("\n\nNội dung:\n")
                .append(notification.getMessage());

        content.append("\n\nThời gian tạo: ")
                .append(
                        AdminNotificationAdapter.formatDateTime(
                                notification.getCreatedAtTimestamp()
                        )
                );

        if (notification.isRead()) {

            content.append("\n\nThời gian đọc: ")
                    .append(
                            AdminNotificationAdapter.formatDateTime(
                                    notification.getReadAtTimestamp()
                            )
                    );
        }

        content.append("\n\nCập nhật gần nhất: ")
                .append(
                        AdminNotificationAdapter.formatDateTime(
                                notification.getUpdatedAtTimestamp()
                        )
                );

        content.append("\n\nMã thông báo:\n")
                .append(notification.getId());

        if (notification.hasReference()) {

            content.append("\n\nThông tin liên quan:\n")
                    .append(
                            AdminNotificationAdapter.formatRelatedEntity(
                                    notification
                            )
                    );
        }

        MaterialAlertDialogBuilder builder =
                new MaterialAlertDialogBuilder(this)
                        .setTitle(
                                AdminNotificationAdapter.displayText(
                                        notification.getTitle(),
                                        "Chi tiết thông báo"
                                )
                        )
                        .setMessage(content.toString())
                        .setPositiveButton("Đóng", null);

        boolean relatedAvailable =
                canOpenRelated(notification);

        if (relatedAvailable) {

            builder.setNeutralButton(
                    AdminNotificationAdapter.getRelatedActionLabel(
                            notification
                    ),
                    null
            );
        }

        AlertDialog dialog =
                builder.create();

        showTrackedDialog(dialog);

        if (relatedAvailable) {

            dialog.getButton(
                    AlertDialog.BUTTON_NEUTRAL
            ).setOnClickListener(v -> {

                dialog.dismiss();

                onOpenRelatedClick(notification);
            });
        }
    }

    private void confirmMarkAllRead() {

        if (!canInteract()) {

            return;
        }

        int unreadCount =
                countUnreadNotifications();

        if (unreadCount <= 0) {

            showToast(
                    "Bạn không còn thông báo chưa đọc."
            );

            return;
        }

        AlertDialog dialog =
                new MaterialAlertDialogBuilder(this)
                        .setTitle("Đánh dấu tất cả đã đọc")
                        .setMessage(
                                "Hiện có "
                                        + unreadCount
                                        + " thông báo chưa đọc.\n\n"
                                        + "Thao tác này áp dụng cho toàn bộ "
                                        + "thông báo chưa đọc của tài khoản, "
                                        + "không phụ thuộc vào bộ lọc hiện tại.\n\n"
                                        + "Bạn có muốn tiếp tục không?"
                        )
                        .setNegativeButton("Hủy", null)
                        .setPositiveButton("Xác nhận", null)
                        .create();

        showTrackedDialog(dialog);

        dialog.getButton(
                AlertDialog.BUTTON_POSITIVE
        ).setOnClickListener(v -> {

            dialog.dismiss();

            markAllNotificationsAsRead();
        });
    }

    private void markAllNotificationsAsRead() {

        if (!canInteract()
                || countUnreadNotifications() <= 0) {

            return;
        }

        updatingReadStatus = true;

        int version = ++requestVersion;

        text(R.id.txtAdminNotificationProcessingMessage)
                .setText("Đang đánh dấu tất cả đã đọc...");

        updateControlAvailability();

        AdminNotificationRemoteRepository
                .markAllMyNotificationsAsRead(
                        this,
                        new AdminNotificationRemoteRepository
                                .UpdateCallback<
                                AdminNotificationRemoteRepository.MarkAllReadResult>() {

                            @Override
                            public void onSuccess(
                                    @NonNull AdminNotificationRemoteRepository
                                            .MarkAllReadResult result
                            ) {
                                if (!canHandleResult(version)) {
                                    return;
                                }

                                updatingReadStatus = false;

                                verificationRequired = false;

                                showToast(
                                        "Đã đánh dấu "
                                                + result.getUpdatedCount()
                                                + " thông báo là đã đọc."
                                );

                                loadNotifications();
                            }

                            @Override
                            public void onError(
                                    @NonNull String message
                            ) {
                                if (!canHandleResult(version)) {
                                    return;
                                }

                                finishUpdateError(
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

                                finishUpdateError(
                                        message,
                                        true
                                );
                            }
                        }
                );
    }

    private void finishUpdateError(
            @NonNull String message,
            boolean unknownResult
    ) {
        loadingDetail = false;

        updatingReadStatus = false;

        verificationRequired = true;

        visible(
                R.id.cardAdminNotificationWarning,
                true
        );

        visible(
                R.id.btnAdminNotificationReload,
                true
        );

        text(R.id.txtAdminNotificationWarning)
                .setText(
                        message
                                + "\nVui lòng kiểm tra lại "
                                + "trạng thái thông báo."
                );

        text(R.id.txtAdminNotificationSummaryScope)
                .setText("Cần xác minh");

        text(R.id.txtAdminNotificationResultCount)
                .setText("Dữ liệu cần được tải lại");

        updateControlAvailability();

        AlertDialog dialog =
                new MaterialAlertDialogBuilder(this)
                        .setTitle(
                                unknownResult
                                        ? "Chưa xác định kết quả"
                                        : "Không thể cập nhật thông báo"
                        )
                        .setMessage(
                                message
                                        + "\n\nHãy tải lại dữ liệu trước "
                                        + "khi tiếp tục thao tác."
                        )
                        .setNegativeButton("Đóng", null)
                        .setPositiveButton("Tải lại", null)
                        .create();

        showTrackedDialog(dialog);

        dialog.getButton(
                AlertDialog.BUTTON_POSITIVE
        ).setOnClickListener(v -> {

            dialog.dismiss();

            loadNotifications();
        });
    }

    private void navigateToRelated(
            @NonNull NotificationResponse notification
    ) {
        if (!canInteract()
                || !canOpenRelated(notification)) {

            return;
        }

        if (notification.isBookingReference()) {

            openBookingById(
                    notification.getBookingId()
            );

            return;
        }

        if (notification.isRescheduleReference()) {

            openRescheduleById(
                    notification.getRescheduleRequestId()
            );

            return;
        }

        showToast(
                "Chưa hỗ trợ đối tượng liên quan này."
        );
    }

    private void openBookingById(
            @Nullable String bookingId
    ) {
        String normalizedId =
                AdminNotificationRemoteRepository
                        .normalizeId(bookingId);

        if (!canInteract()
                || normalizedId == null) {

            return;
        }

        loadingDetail = true;

        int version = ++requestVersion;

        updateControlAvailability();

        AdminBookingRemoteRepository.getBookingById(
                this,
                normalizedId,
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

                        if (!AdminBookingRemoteRepository
                                .isValidBooking(booking)
                                || !sameId(
                                normalizedId,
                                booking.getId()
                        )) {

                            finishDetailError(
                                    "Thông tin lịch hẹn không hợp lệ "
                                            + "hoặc không khớp thông báo."
                            );

                            return;
                        }

                        Intent intent = new Intent(
                                AdminNotificationActivity.this,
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

                        finishDetailError(
                                "Không thể tải lịch hẹn liên quan.\n"
                                        + message
                        );
                    }
                }
        );
    }

    private void openRescheduleById(
            @Nullable String requestId
    ) {
        String normalizedId =
                AdminNotificationRemoteRepository
                        .normalizeId(requestId);

        if (!canInteract()
                || normalizedId == null) {

            return;
        }

        loadingDetail = true;

        int version = ++requestVersion;

        updateControlAvailability();

        AdminRescheduleRemoteRepository.getRequestById(
                this,
                normalizedId,
                new AdminRescheduleRemoteRepository
                        .ResultCallback<RescheduleResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull RescheduleResponse request
                    ) {
                        if (!canHandleResult(version)) {

                            return;
                        }

                        loadingDetail = false;

                        updateControlAvailability();

                        if (!request.isValid()
                                || !sameId(
                                normalizedId,
                                request.getId()
                        )) {

                            finishDetailError(
                                    "Dữ liệu đề xuất đổi lịch "
                                            + "không khớp thông báo."
                            );

                            return;
                        }

                        showRescheduleDetails(request);
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canHandleResult(version)) {

                            return;
                        }

                        finishDetailError(
                                "Không thể tải đề xuất đổi lịch.\n"
                                        + message
                        );
                    }
                }
        );
    }

    private void showRescheduleDetails(
            @NonNull RescheduleResponse request
    ) {
        if (!ensureAdminSession()
                || !request.isValid()) {

            return;
        }

        StringBuilder content =
                new StringBuilder();

        content.append("Mã đề xuất:\n")
                .append(request.getId());

        content.append("\n\nTrạng thái: ")
                .append(
                        getRescheduleStatusDisplayName(
                                request.getStatus()
                        )
                );

        content.append("\n\nLịch hẹn ban đầu:\n")
                .append(
                        AdminNotificationAdapter.formatDateTime(
                                request.getOriginalStartTimestamp()
                        )
                )
                .append("\nĐến: ")
                .append(
                        AdminNotificationAdapter.formatDateTime(
                                request.getOriginalEndTimestamp()
                        )
                );

        content.append("\n\nThời gian đề xuất:\n")
                .append(
                        AdminNotificationAdapter.formatDateTime(
                                request.getProposedStartTimestamp()
                        )
                )
                .append("\nĐến: ")
                .append(
                        AdminNotificationAdapter.formatDateTime(
                                request.getProposedEndTimestamp()
                        )
                );

        content.append("\n\nLý do đổi lịch:\n")
                .append(
                        AdminNotificationAdapter.displayText(
                                request.getReason(),
                                "Không có lý do."
                        )
                );

        content.append("\n\nNgày tạo: ")
                .append(
                        AdminNotificationAdapter.formatDateTime(
                                request.getCreatedTimestamp()
                        )
                );

        if (request.hasDecisionTime()) {

            content.append("\n\nThời gian quyết định: ")
                    .append(
                            AdminNotificationAdapter.formatDateTime(
                                    request.getDecidedTimestamp()
                            )
                    );
        }

        content.append("\n\nMã lịch hẹn:\n")
                .append(request.getBookingId());

        AlertDialog dialog =
                new MaterialAlertDialogBuilder(this)
                        .setTitle("Chi tiết đề xuất đổi lịch")
                        .setMessage(content.toString())
                        .setPositiveButton("Đóng", null)
                        .setNeutralButton("Xem lịch hẹn", null)
                        .create();

        showTrackedDialog(dialog);

        dialog.getButton(
                AlertDialog.BUTTON_NEUTRAL
        ).setOnClickListener(v -> {

            dialog.dismiss();

            openBookingById(
                    request.getBookingId()
            );
        });
    }

    @NonNull
    private static String getRescheduleStatusDisplayName(
            @Nullable String status
    ) {
        if (RescheduleResponse.STATUS_PENDING.equals(status)) {

            return "Chờ phản hồi";
        }

        if (RescheduleResponse.STATUS_ACCEPTED.equals(status)) {

            return "Đã chấp nhận";
        }

        if (RescheduleResponse.STATUS_REJECTED.equals(status)) {

            return "Đã từ chối";
        }

        if (RescheduleResponse.STATUS_CANCELLED.equals(status)) {

            return "Đã hủy";
        }

        return "Chưa xác định";
    }

    private void finishDetailError(
            @NonNull String message
    ) {
        loadingDetail = false;

        updateControlAvailability();

        showInformationDialog(
                "Không thể tải thông tin",
                message
        );
    }

    private void showLoadError(
            @NonNull String message
    ) {
        loading = false;

        dataReady = false;

        allNotifications.clear();

        notificationAdapter.clearNotifications();

        clearStatistics();

        visible(
                R.id.cardAdminNotificationActiveFilters,
                false
        );

        visible(
                R.id.cardAdminNotificationWarning,
                verificationRequired
        );

        if (verificationRequired) {

            text(R.id.txtAdminNotificationWarning)
                    .setText(
                            "Chưa xác minh được trạng thái "
                                    + "thông báo mới nhất."
                    );

            visible(
                    R.id.btnAdminNotificationReload,
                    true
            );
        }

        text(R.id.txtAdminNotificationResultCount)
                .setText("Không thể tải thông báo");

        text(R.id.txtAdminNotificationErrorMessage)
                .setText(
                        AdminNotificationAdapter.displayText(
                                message,
                                "Không thể tải thông báo từ hệ thống."
                        )
                );

        setContentState(ContentState.ERROR);

        updateControlAvailability();
    }

    private void setContentState(
            @NonNull ContentState state
    ) {
        visible(
                R.id.recyclerAdminNotifications,
                state == ContentState.LIST
        );

        visible(
                R.id.layoutAdminNotificationLoading,
                state == ContentState.LOADING
        );

        visible(
                R.id.layoutAdminNotificationEmpty,
                state == ContentState.EMPTY
        );

        visible(
                R.id.layoutAdminNotificationError,
                state == ContentState.ERROR
        );
    }

    private void updateControlAvailability() {

        if (!initialized) {

            return;
        }

        boolean idle =
                !isBusy()
                        && activeDialog == null
                        && !redirectingToLogin;

        boolean interactionEnabled =
                idle
                        && dataReady
                        && !verificationRequired
                        && hasValidAdminSession();

        edtSearch.setEnabled(
                interactionEnabled
        );

        actCategoryFilter.setEnabled(
                interactionEnabled
        );

        actReadFilter.setEnabled(
                interactionEnabled
        );

        enabled(
                R.id.tilAdminNotificationSearch,
                interactionEnabled
        );

        enabled(
                R.id.tilAdminNotificationCategoryFilter,
                interactionEnabled
        );

        enabled(
                R.id.tilAdminNotificationReadFilter,
                interactionEnabled
        );

        enabled(
                R.id.btnAdminNotificationResetFilters,
                interactionEnabled && hasFilters()
        );

        enabled(
                R.id.btnAdminNotificationRefresh,
                idle
        );

        enabled(
                R.id.btnAdminNotificationRetry,
                idle
        );

        enabled(
                R.id.btnAdminNotificationReload,
                idle
        );

        enabled(
                R.id.btnAdminNotificationMarkAllRead,
                interactionEnabled
                        && countUnreadNotifications() > 0
        );

        notificationAdapter.setInteractionEnabled(
                interactionEnabled
        );

        visible(
                R.id.progressAdminNotificationHeader,
                isBusy()
        );

        visible(
                R.id.layoutAdminNotificationProcessing,
                updatingReadStatus
        );
    }

    private boolean canInteract() {

        return initialized
                && !isBusy()
                && dataReady
                && !verificationRequired
                && activeDialog == null
                && !isFinishing()
                && !isDestroyed()
                && ensureAdminSession();
    }

    private boolean isBusy() {

        return loading
                || loadingDetail
                || updatingReadStatus;
    }

    private boolean canHandleResult(
            int version
    ) {
        return version == requestVersion
                && initialized
                && !isFinishing()
                && !isDestroyed()
                && !redirectingToLogin
                && ensureAdminSession();
    }

    private boolean isOwnedNotification(
            @Nullable NotificationResponse notification
    ) {
        return screenSession != null
                && AdminNotificationRemoteRepository
                .isValidNotificationForUser(
                        notification,
                        screenSession.getUserId()
                );
    }

    private boolean hasValidAdminSession() {

        return sessionManager != null
                && screenSession != null
                && screenSession.isAuthenticated()
                && SessionManager.ROLE_ADMIN.equals(
                screenSession.getUserRole()
        )
                && NotificationResponse.isValidUuid(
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

        redirectToLogin();

        return false;
    }

    private void redirectToLogin() {

        if (redirectingToLogin
                || isFinishing()
                || isDestroyed()) {

            return;
        }

        redirectingToLogin = true;

        ++requestVersion;

        allNotifications.clear();

        dataReady = false;

        if (activeDialog != null) {

            activeDialog.dismiss();

            activeDialog = null;
        }

        if (notificationAdapter != null) {

            notificationAdapter.setInteractionEnabled(false);

            notificationAdapter.clearNotifications();
        }

        Toast.makeText(
                this,
                "Phiên Admin không hợp lệ. "
                        + "Vui lòng đăng nhập lại.",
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

        searchKeyword =
                safeText(
                        state.getString(STATE_SEARCH)
                );

        if (searchKeyword.length() > 100) {

            searchKeyword =
                    searchKeyword.substring(0, 100);
        }

        String category =
                state.getString(STATE_CATEGORY);

        String status =
                state.getString(STATE_STATUS);

        selectedCategory =
                Arrays.asList(CATEGORY_VALUES)
                        .contains(category)
                        ? category
                        : FILTER_ALL;

        selectedReadStatus =
                Arrays.asList(STATUS_VALUES)
                        .contains(status)
                        ? status
                        : FILTER_ALL;
    }

    private static boolean sameId(
            @Nullable String first,
            @Nullable String second
    ) {
        String firstId =
                AdminNotificationRemoteRepository
                        .normalizeId(first);

        String secondId =
                AdminNotificationRemoteRepository
                        .normalizeId(second);

        return firstId != null
                && firstId.equals(secondId);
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

        View focusedView =
                getCurrentFocus();

        if (focusedView == null) {

            return;
        }

        InputMethodManager manager =
                getSystemService(
                        InputMethodManager.class
                );

        if (manager != null) {

            manager.hideSoftInputFromWindow(
                    focusedView.getWindowToken(),
                    0
            );
        }
    }

    private void showToast(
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
                visible
                        ? View.VISIBLE
                        : View.GONE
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
                searchKeyword
        );

        outState.putString(
                STATE_CATEGORY,
                selectedCategory
        );

        outState.putString(
                STATE_STATUS,
                selectedReadStatus
        );
    }

    @Override
    protected void onDestroy() {

        ++requestVersion;

        initialized = false;

        if (activeDialog != null) {

            activeDialog.dismiss();

            activeDialog = null;
        }

        allNotifications.clear();

        if (notificationAdapter != null) {

            notificationAdapter.setInteractionEnabled(false);

            notificationAdapter.clearNotifications();
        }

        if (recyclerNotifications != null) {

            recyclerNotifications.setAdapter(null);
        }

        super.onDestroy();
    }
}