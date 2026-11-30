package com.example.barber_shop.ui.barber.notification;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.dto.response.NotificationResponse;
import com.example.barber_shop.data.repository.BarberNotificationRemoteRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class BarberNotificationActivity extends AppCompatActivity {

    private static final String STATE_SELECTED_FILTER =
            "state_selected_filter";

    private static final String STATE_SESSION_GENERATION =
            "state_session_generation";

    private static final String STATE_SESSION_USER_ID =
            "state_session_user_id";

    private static final String STATE_STATUS_MESSAGE =
            "state_status_message";

    private static final String STATE_UPDATE_IN_PROGRESS =
            "state_update_in_progress";

    private static final int FILTER_ALL = 0;
    private static final int FILTER_UNREAD = 1;
    private static final int FILTER_READ = 2;

    private static final String NOT_AVAILABLE = "—";

    private SessionManager sessionManager;

    private SessionManager.SessionSnapshot screenSession;

    private ChipGroup chipGroupStatus;

    private Chip chipAll;
    private Chip chipUnread;
    private Chip chipRead;

    private RecyclerView recyclerNotifications;

    private BarberNotificationAdapter notificationAdapter;

    private final List<NotificationResponse> allNotifications =
            new ArrayList<>();

    private int selectedFilter = FILTER_ALL;

    private long loadRequestVersion;

    private boolean isDataLoaded;

    private boolean isLoading = true;

    private boolean isUpdating;

    private boolean isScreenActive;

    private boolean isRestoringFilter;

    private boolean isRedirectingToLogin;

    private String loadError;

    private String statusMessage;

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
                R.layout.activity_barber_notification
        );

        setupWindowInsets();

        initViews();

        setupRecyclerView();

        restoreSelectedFilter();

        setupListeners();

        setupBackNavigation();

        renderScreen();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (!ensureBarberSession()) {
            return;
        }

        isScreenActive = true;

        if (isUpdating) {

            renderScreen();

            return;
        }

        loadNotifications();
    }

    @Override
    protected void onPause() {

        isScreenActive = false;

        loadRequestVersion++;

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
                    selectedFilter
            );

            outState.putString(
                    STATE_STATUS_MESSAGE,
                    statusMessage
            );

            outState.putBoolean(
                    STATE_UPDATE_IN_PROGRESS,
                    isUpdating
            );
        }

        super.onSaveInstanceState(outState);
    }

    @Override
    protected void onDestroy() {

        isScreenActive = false;

        loadRequestVersion++;

        isUpdating = false;

        allNotifications.clear();

        if (recyclerNotifications != null) {

            recyclerNotifications.setAdapter(null);
        }

        super.onDestroy();
    }

    private void restoreScreenState(
            @Nullable Bundle savedInstanceState
    ) {
        if (savedInstanceState == null
                || screenSession == null) {

            return;
        }

        String savedGeneration =
                savedInstanceState.getString(
                        STATE_SESSION_GENERATION
                );

        String savedUserId =
                savedInstanceState.getString(
                        STATE_SESSION_USER_ID
                );

        if (!screenSession.getGeneration().equals(
                savedGeneration
        ) || !screenSession.getUserId().equals(
                savedUserId
        )) {

            return;
        }

        int restoredFilter =
                savedInstanceState.getInt(
                        STATE_SELECTED_FILTER,
                        FILTER_ALL
                );

        if (restoredFilter == FILTER_UNREAD
                || restoredFilter == FILTER_READ) {

            selectedFilter = restoredFilter;

        } else {

            selectedFilter = FILTER_ALL;
        }

        statusMessage =
                savedInstanceState.getString(
                        STATE_STATUS_MESSAGE
                );

        boolean wasUpdating =
                savedInstanceState.getBoolean(
                        STATE_UPDATE_IN_PROGRESS,
                        false
                );

        if (wasUpdating) {

            statusMessage =
                    "Chưa xác định được kết quả cập nhật trước đó. "
                            + "Hệ thống đang tải lại trạng thái thông báo.";
        }
    }

    private void setupWindowInsets() {

        View root =
                findViewById(
                        R.id.barberNotificationRoot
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

        chipGroupStatus =
                findViewById(
                        R.id.chipGroupBarberNotificationStatus
                );

        chipAll =
                findViewById(
                        R.id.chipBarberNotificationAll
                );

        chipUnread =
                findViewById(
                        R.id.chipBarberNotificationUnread
                );

        chipRead =
                findViewById(
                        R.id.chipBarberNotificationRead
                );

        recyclerNotifications =
                findViewById(
                        R.id.recyclerBarberNotifications
                );

        chipGroupStatus.setSaveEnabled(false);

        chipAll.setSaveEnabled(false);

        chipUnread.setSaveEnabled(false);

        chipRead.setSaveEnabled(false);
    }

    private void setupRecyclerView() {

        notificationAdapter =
                new BarberNotificationAdapter(
                        this::onNotificationClicked
                );

        recyclerNotifications.setLayoutManager(
                new LinearLayoutManager(this)
        );

        recyclerNotifications.setHasFixedSize(false);

        recyclerNotifications.setAdapter(
                notificationAdapter
        );
    }

    private void restoreSelectedFilter() {

        isRestoringFilter = true;

        int chipId;

        if (selectedFilter == FILTER_UNREAD) {

            chipId =
                    R.id.chipBarberNotificationUnread;

        } else if (selectedFilter == FILTER_READ) {

            chipId =
                    R.id.chipBarberNotificationRead;

        } else {

            selectedFilter = FILTER_ALL;

            chipId =
                    R.id.chipBarberNotificationAll;
        }

        chipGroupStatus.check(chipId);

        isRestoringFilter = false;

        renderFilterStyle();
    }

    private void setupListeners() {

        findViewById(
                R.id.btnBarberNotificationBack
        ).setOnClickListener(
                view -> handleBack()
        );

        findViewById(
                R.id.btnBarberNotificationRefresh
        ).setOnClickListener(
                view -> loadNotifications()
        );

        findViewById(
                R.id.btnBarberNotificationRetry
        ).setOnClickListener(
                view -> loadNotifications()
        );

        findViewById(
                R.id.btnBarberNotificationMarkAllRead
        ).setOnClickListener(
                view -> markAllNotificationsAsRead()
        );

        chipGroupStatus.setOnCheckedStateChangeListener(
                (group, checkedIds) -> {

                    if (isRestoringFilter
                            || checkedIds.isEmpty()) {

                        return;
                    }

                    if (checkedIds.contains(
                            R.id.chipBarberNotificationUnread
                    )) {

                        selectedFilter =
                                FILTER_UNREAD;

                    } else if (checkedIds.contains(
                            R.id.chipBarberNotificationRead
                    )) {

                        selectedFilter =
                                FILTER_READ;

                    } else {

                        selectedFilter =
                                FILTER_ALL;
                    }

                    renderFilterStyle();

                    renderNotificationList();
                }
        );
    }

    private void setupBackNavigation() {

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

        if (isUpdating) {

            showToast(
                    "Đang cập nhật thông báo. "
                            + "Vui lòng không thoát màn hình."
            );

            return;
        }

        finish();
    }

    private void loadNotifications() {

        if (!isScreenActive
                || isUpdating
                || !ensureBarberSession()) {

            return;
        }

        long requestVersion =
                ++loadRequestVersion;

        isLoading = true;

        isDataLoaded = false;

        loadError = null;

        allNotifications.clear();

        renderScreen();

        BarberNotificationRemoteRepository.getMyNotifications(
                this,
                new BarberNotificationRemoteRepository
                        .ResultCallback<List<NotificationResponse>>() {

                    @Override
                    public void onSuccess(
                            @NonNull List<NotificationResponse> data
                    ) {
                        runOnUiThread(() -> {

                            if (!canApplyLoadResult(
                                    requestVersion
                            )) {

                                return;
                            }

                            isLoading = false;

                            isDataLoaded = true;

                            loadError = null;

                            allNotifications.clear();

                            allNotifications.addAll(data);

                            renderScreen();
                        });
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        runOnUiThread(() -> {

                            if (!canApplyLoadResult(
                                    requestVersion
                            )) {

                                return;
                            }

                            isLoading = false;

                            isDataLoaded = false;

                            allNotifications.clear();

                            loadError =
                                    safeMessage(
                                            message,
                                            "Không thể tải thông báo. "
                                                    + "Vui lòng thử lại."
                                    );

                            renderScreen();
                        });
                    }
                }
        );
    }

    private boolean canApplyLoadResult(
            long requestVersion
    ) {
        return requestVersion == loadRequestVersion
                && isScreenActive
                && !isUpdating
                && ensureBarberSession();
    }

    private void markAllNotificationsAsRead() {

        if (!isScreenActive
                || !ensureBarberSession()
                || !isDataLoaded
                || isLoading
                || isUpdating
                || loadError != null
                || getUnreadCount() == 0) {

            return;
        }

        loadRequestVersion++;

        isUpdating = true;

        isLoading = false;

        isDataLoaded = false;

        loadError = null;

        statusMessage = null;

        allNotifications.clear();

        renderScreen();

        BarberNotificationRemoteRepository
                .markAllMyNotificationsAsRead(
                        this,
                        new BarberNotificationRemoteRepository
                                .UpdateCallback<
                                BarberNotificationRemoteRepository
                                        .MarkAllReadResult>() {

                            @Override
                            public void onSuccess(
                                    @NonNull
                                    BarberNotificationRemoteRepository
                                            .MarkAllReadResult result
                            ) {
                                runOnUiThread(() -> {

                                    if (!canApplyUpdateResult()) {

                                        return;
                                    }

                                    String message;

                                    if (result.getUpdatedCount() > 0) {

                                        message =
                                                "Đã đánh dấu "
                                                        + result.getUpdatedCount()
                                                        + " thông báo là đã đọc.";

                                    } else {

                                        message =
                                                "Không có thông báo nào "
                                                        + "cần chuyển sang đã đọc.";
                                    }

                                    finishUpdate(message);
                                });
                            }

                            @Override
                            public void onError(
                                    @NonNull String message
                            ) {
                                runOnUiThread(() -> {

                                    if (!canApplyUpdateResult()) {

                                        return;
                                    }

                                    finishUpdate(
                                            safeMessage(
                                                    message,
                                                    "Không thể thực hiện "
                                                            + "cập nhật thông báo."
                                            )
                                    );
                                });
                            }

                            @Override
                            public void onUnknownResult(
                                    @NonNull String message
                            ) {
                                runOnUiThread(() -> {

                                    if (!canApplyUpdateResult()) {

                                        return;
                                    }

                                    finishUpdate(
                                            safeMessage(
                                                    message,
                                                    "Chưa xác định được "
                                                            + "kết quả cập nhật. "
                                                            + "Vui lòng kiểm tra lại "
                                                            + "dữ liệu từ hệ thống."
                                            )
                                    );
                                });
                            }
                        }
                );
    }

    private boolean canApplyUpdateResult() {

        return isUpdating
                && !isFinishing()
                && !isDestroyed()
                && ensureBarberSession();
    }

    private void finishUpdate(
            @NonNull String message
    ) {
        isUpdating = false;

        isDataLoaded = false;

        isLoading = true;

        loadError = null;

        statusMessage = message;

        allNotifications.clear();

        if (isScreenActive) {

            loadNotifications();
        }
    }

    private void renderScreen() {

        renderSummary();

        renderFilterStyle();

        renderControls();

        renderStatusMessage();

        renderNotificationList();
    }

    private void renderSummary() {

        if (!isDataLoaded
                || isLoading
                || isUpdating
                || loadError != null) {

            setText(
                    R.id.txtBarberNotificationUnreadCount,
                    NOT_AVAILABLE
            );

            setText(
                    R.id.txtBarberNotificationTotalCount,
                    NOT_AVAILABLE
            );

            return;
        }

        setText(
                R.id.txtBarberNotificationUnreadCount,
                String.valueOf(
                        getUnreadCount()
                )
        );

        setText(
                R.id.txtBarberNotificationTotalCount,
                String.valueOf(
                        allNotifications.size()
                )
        );
    }

    private int getUnreadCount() {

        int unreadCount = 0;

        for (NotificationResponse notification
                : allNotifications) {

            if (notification.isUnread()) {

                unreadCount++;
            }
        }

        return unreadCount;
    }

    private void renderFilterStyle() {

        styleChip(
                chipAll,
                selectedFilter == FILTER_ALL
        );

        styleChip(
                chipUnread,
                selectedFilter == FILTER_UNREAD
        );

        styleChip(
                chipRead,
                selectedFilter == FILTER_READ
        );
    }

    private void styleChip(
            @NonNull Chip chip,
            boolean selected
    ) {
        chip.setChipBackgroundColor(
                ColorStateList.valueOf(
                        color(
                                selected
                                        ? R.color.primary
                                        : R.color.primary_light
                        )
                )
        );

        chip.setTextColor(
                color(
                        selected
                                ? R.color.white
                                : R.color.primary_dark
                )
        );

        chip.setCheckedIconVisible(false);

        chip.setSelected(selected);
    }

    private void renderControls() {

        boolean isBusy =
                isLoading || isUpdating;

        boolean canFilter =
                isDataLoaded
                        && !isBusy
                        && loadError == null;

        setEnabled(
                R.id.btnBarberNotificationRefresh,
                !isBusy
        );

        setEnabled(
                R.id.btnBarberNotificationRetry,
                !isBusy
        );

        setEnabled(
                R.id.btnBarberNotificationMarkAllRead,
                canFilter && getUnreadCount() > 0
        );

        chipAll.setEnabled(canFilter);

        chipUnread.setEnabled(canFilter);

        chipRead.setEnabled(canFilter);
    }

    private void renderStatusMessage() {

        boolean hasMessage =
                statusMessage != null
                        && !statusMessage.trim().isEmpty();

        setVisible(
                R.id.txtBarberNotificationStatusMessage,
                hasMessage
        );

        if (hasMessage) {

            setText(
                    R.id.txtBarberNotificationStatusMessage,
                    statusMessage
            );
        }
    }

    private void renderNotificationList() {

        hideAllContentStates();

        if (isUpdating) {

            clearAdapter();

            setText(
                    R.id.txtBarberNotificationResultCount,
                    "Đang cập nhật..."
            );

            setText(
                    R.id.txtBarberNotificationUpdateMessage,
                    "Đang đánh dấu tất cả thông báo đã đọc."
            );

            setVisible(
                    R.id.layoutBarberNotificationUpdating,
                    true
            );

            return;
        }

        if (isLoading) {

            clearAdapter();

            setText(
                    R.id.txtBarberNotificationResultCount,
                    "Đang tải thông báo..."
            );

            setVisible(
                    R.id.layoutBarberNotificationLoading,
                    true
            );

            return;
        }

        if (loadError != null) {

            clearAdapter();

            setText(
                    R.id.txtBarberNotificationResultCount,
                    "Không thể tải"
            );

            setText(
                    R.id.txtBarberNotificationError,
                    loadError
            );

            setVisible(
                    R.id.layoutBarberNotificationError,
                    true
            );

            return;
        }

        if (!isDataLoaded) {

            clearAdapter();

            setText(
                    R.id.txtBarberNotificationResultCount,
                    NOT_AVAILABLE
            );

            return;
        }

        List<NotificationResponse> filteredNotifications =
                getFilteredNotifications();

        setText(
                R.id.txtBarberNotificationResultCount,
                filteredNotifications.size()
                        + " thông báo"
        );

        if (filteredNotifications.isEmpty()) {

            clearAdapter();

            showEmptyForCurrentFilter();

            return;
        }

        notificationAdapter.submitList(
                filteredNotifications
        );

        setVisible(
                R.id.recyclerBarberNotifications,
                true
        );
    }

    @NonNull
    private List<NotificationResponse> getFilteredNotifications() {

        List<NotificationResponse> result =
                new ArrayList<>();

        for (NotificationResponse notification
                : allNotifications) {

            if (matchesCurrentFilter(notification)) {

                result.add(notification);
            }
        }

        return result;
    }

    private boolean matchesCurrentFilter(
            @NonNull NotificationResponse notification
    ) {
        if (selectedFilter == FILTER_UNREAD) {

            return notification.isUnread();
        }

        if (selectedFilter == FILTER_READ) {

            return notification.isRead();
        }

        return true;
    }

    private void showEmptyForCurrentFilter() {

        String title;

        String message;

        if (allNotifications.isEmpty()) {

            title =
                    "Chưa có thông báo";

            message =
                    "Thông báo mới liên quan đến lịch hẹn "
                            + "và công việc sẽ xuất hiện tại đây.";

        } else if (selectedFilter == FILTER_UNREAD) {

            title =
                    "Không có thông báo chưa đọc";

            message =
                    "Bạn đã đọc tất cả thông báo "
                            + "trong danh sách hiện tại.";

        } else if (selectedFilter == FILTER_READ) {

            title =
                    "Chưa có thông báo đã đọc";

            message =
                    "Các thông báo đã đọc "
                            + "sẽ xuất hiện trong danh sách này.";

        } else {

            title =
                    "Chưa có thông báo";

            message =
                    "Hiện chưa có thông báo để hiển thị.";
        }

        setText(
                R.id.txtBarberNotificationEmptyTitle,
                title
        );

        setText(
                R.id.txtBarberNotificationEmptyMessage,
                message
        );

        setVisible(
                R.id.layoutBarberNotificationEmpty,
                true
        );
    }

    private void hideAllContentStates() {

        setVisible(
                R.id.recyclerBarberNotifications,
                false
        );

        setVisible(
                R.id.layoutBarberNotificationLoading,
                false
        );

        setVisible(
                R.id.layoutBarberNotificationUpdating,
                false
        );

        setVisible(
                R.id.layoutBarberNotificationEmpty,
                false
        );

        setVisible(
                R.id.layoutBarberNotificationError,
                false
        );
    }

    private void clearAdapter() {

        if (notificationAdapter != null) {

            notificationAdapter.submitList(
                    Collections.emptyList()
            );
        }
    }

    private void onNotificationClicked(
            @NonNull NotificationResponse notification
    ) {
        if (!isScreenActive
                || !ensureBarberSession()
                || !isDataLoaded
                || isLoading
                || isUpdating
                || loadError != null) {

            return;
        }

        if (!notification.isValidForUser(
                screenSession.getUserId()
        )) {

            showToast(
                    "Thông báo không hợp lệ "
                            + "hoặc không thuộc tài khoản hiện tại."
            );

            return;
        }

        NotificationResponse currentNotification =
                findNotificationById(
                        notification.getId()
                );

        if (currentNotification == null
                || !currentNotification.isValidForUser(
                screenSession.getUserId()
        )
                || !matchesCurrentFilter(
                currentNotification
        )) {

            return;
        }

        Intent intent =
                new Intent(
                        this,
                        BarberNotificationDetailActivity.class
                );

        intent.putExtra(
                BarberNotificationDetailActivity
                        .EXTRA_NOTIFICATION_ID,
                currentNotification.getId()
        );

        startActivity(intent);
    }

    @Nullable
    private NotificationResponse findNotificationById(
            @Nullable String notificationId
    ) {
        if (!NotificationResponse.isValidUuid(
                notificationId
        )) {

            return null;
        }

        for (NotificationResponse notification
                : allNotifications) {

            if (notification.matchesId(notificationId)) {

                return notification;
            }
        }

        return null;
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
                && NotificationResponse.isValidUuid(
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

        isDataLoaded = false;

        isUpdating = false;

        isLoading = false;

        loadRequestVersion++;

        allNotifications.clear();

        clearAdapter();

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
        View view =
                findViewById(viewId);

        view.setVisibility(
                visible
                        ? View.VISIBLE
                        : View.GONE
        );
    }

    private void setEnabled(
            int viewId,
            boolean enabled
    ) {
        findViewById(viewId).setEnabled(enabled);
    }

    private int color(
            int colorResId
    ) {
        return ContextCompat.getColor(
                this,
                colorResId
        );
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