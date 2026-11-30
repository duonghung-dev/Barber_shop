package com.example.barber_shop.data.repository;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.dto.response.NotificationResponse;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class BarberNotificationRemoteRepository {

    private static final String SESSION_CHANGED_MESSAGE =
            "Phiên đăng nhập đã thay đổi hoặc hết hạn. "
                    + "Vui lòng đăng nhập lại.";

    private static final String UNKNOWN_UPDATE_MESSAGE =
            "Chưa xác định được kết quả cập nhật thông báo. "
                    + "Vui lòng tải lại dữ liệu từ hệ thống trước khi thử lại.";

    public interface ResultCallback<T> {

        void onSuccess(@NonNull T data);

        void onError(@NonNull String message);
    }

    public interface UpdateCallback<T>
            extends ResultCallback<T> {

        void onUnknownResult(@NonNull String message);
    }

    public static final class MarkAllReadResult {

        private final int updatedCount;

        private final int unreadCount;

        private MarkAllReadResult(
                int updatedCount,
                int unreadCount
        ) {
            this.updatedCount = updatedCount;
            this.unreadCount = unreadCount;
        }

        public int getUpdatedCount() {
            return updatedCount;
        }

        public int getUnreadCount() {
            return unreadCount;
        }

        public boolean hasUpdatedNotifications() {
            return updatedCount > 0;
        }

        public boolean hasUnreadNotifications() {
            return unreadCount > 0;
        }
    }

    private interface RequestAction<T> {

        void execute(
                @NonNull Context context,
                @NonNull RequestGuard<T> guard
        );
    }

    private BarberNotificationRemoteRepository() {
    }

    public static void getMyNotifications(
            @NonNull Context context,
            @NonNull ResultCallback<List<NotificationResponse>> callback
    ) {
        getMyNotificationsByStatus(
                context,
                null,
                callback
        );
    }

    public static void getMyNotificationsByStatus(
            @NonNull Context context,
            @Nullable String status,
            @NonNull ResultCallback<List<NotificationResponse>> callback
    ) {
        String normalizedStatus =
                status == null
                        ? null
                        : status.trim().toUpperCase(Locale.ROOT);

        if (normalizedStatus != null
                && !NotificationResponse.STATUS_READ.equals(
                normalizedStatus
        )
                && !NotificationResponse.STATUS_UNREAD.equals(
                normalizedStatus
        )) {

            callback.onError(
                    "Trạng thái thông báo không hợp lệ."
            );

            return;
        }

        execute(
                context,
                callback,
                null,
                (appContext, guard) -> {

                    NotificationRemoteRepository
                            .getMyNotificationsByStatus(
                                    appContext,
                                    normalizedStatus,
                                    new NotificationRemoteRepository.NotificationsCallback() {

                                        @Override
                                        public void onSuccess(
                                                @NonNull List<JsonObject> notifications
                                        ) {
                                            if (!guard.isActive()) {
                                                return;
                                            }

                                            List<NotificationResponse> result;

                                            try {

                                                result = mapNotifications(
                                                        notifications,
                                                        guard.getUserId(),
                                                        normalizedStatus
                                                );

                                            } catch (IllegalArgumentException exception) {

                                                guard.reject(
                                                        exception.getMessage()
                                                );

                                                return;
                                            }

                                            guard.succeed(result);
                                        }

                                        @Override
                                        public void onError(
                                                @NonNull String message
                                        ) {
                                            guard.requestFailed(message);
                                        }
                                    }
                            );
                }
        );
    }

    public static void getMyUnreadCount(
            @NonNull Context context,
            @NonNull ResultCallback<Integer> callback
    ) {
        execute(
                context,
                callback,
                null,
                (appContext, guard) -> {

                    NotificationRemoteRepository.getMyUnreadCount(
                            appContext,
                            new NotificationRemoteRepository.UnreadCountCallback() {

                                @Override
                                public void onSuccess(
                                        int unreadCount
                                ) {
                                    if (!guard.isActive()) {
                                        return;
                                    }

                                    if (unreadCount < 0) {

                                        guard.reject(
                                                "Số thông báo chưa đọc không hợp lệ."
                                        );

                                        return;
                                    }

                                    guard.succeed(unreadCount);
                                }

                                @Override
                                public void onError(
                                        @NonNull String message
                                ) {
                                    guard.requestFailed(message);
                                }
                            }
                    );
                }
        );
    }

    public static void getMyNotificationById(
            @NonNull Context context,
            @Nullable String notificationId,
            @NonNull ResultCallback<NotificationResponse> callback
    ) {
        String normalizedId =
                normalizeNotificationId(notificationId);

        if (normalizedId == null) {

            callback.onError(
                    "Mã thông báo không đúng định dạng UUID."
            );

            return;
        }

        execute(
                context,
                callback,
                null,
                (appContext, guard) ->
                        requestSingleNotification(
                                appContext,
                                normalizedId,
                                false,
                                guard
                        )
        );
    }

    public static void markMyNotificationAsRead(
            @NonNull Context context,
            @Nullable String notificationId,
            @NonNull UpdateCallback<NotificationResponse> callback
    ) {
        String normalizedId =
                normalizeNotificationId(notificationId);

        if (normalizedId == null) {

            callback.onError(
                    "Mã thông báo không đúng định dạng UUID."
            );

            return;
        }

        execute(
                context,
                callback,
                callback,
                (appContext, guard) ->
                        requestSingleNotification(
                                appContext,
                                normalizedId,
                                true,
                                guard
                        )
        );
    }

    public static void markAllMyNotificationsAsRead(
            @NonNull Context context,
            @NonNull UpdateCallback<MarkAllReadResult> callback
    ) {
        execute(
                context,
                callback,
                callback,
                (appContext, guard) -> {

                    NotificationRemoteRepository
                            .markAllMyNotificationsAsRead(
                                    appContext,
                                    new NotificationRemoteRepository.MarkAllReadCallback() {

                                        @Override
                                        public void onSuccess(
                                                int updatedCount,
                                                int unreadCount
                                        ) {
                                            if (!guard.isActive()) {
                                                return;
                                            }

                                            if (updatedCount < 0
                                                    || unreadCount != 0) {

                                                guard.requestFailed(
                                                        "Kết quả đánh dấu tất cả "
                                                                + "thông báo đã đọc không hợp lệ."
                                                );

                                                return;
                                            }

                                            MarkAllReadResult result =
                                                    new MarkAllReadResult(
                                                            updatedCount,
                                                            unreadCount
                                                    );

                                            guard.succeed(result);
                                        }

                                        @Override
                                        public void onError(
                                                @NonNull String message
                                        ) {
                                            guard.requestFailed(message);
                                        }
                                    }
                            );
                }
        );
    }

    private static void requestSingleNotification(
            @NonNull Context context,
            @NonNull String notificationId,
            boolean markAsRead,
            @NonNull RequestGuard<NotificationResponse> guard
    ) {
        if (!guard.isActive()) {
            return;
        }

        NotificationRemoteRepository.NotificationCallback callback =
                new NotificationRemoteRepository.NotificationCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull JsonObject notification
                    ) {
                        if (!guard.isActive()) {
                            return;
                        }

                        NotificationResponse result;

                        try {

                            result = mapNotification(
                                    notification,
                                    guard.getUserId(),
                                    notificationId
                            );

                            if (markAsRead && !result.isRead()) {

                                throw new IllegalArgumentException(
                                        "Trạng thái thông báo trả về "
                                                + "không phải READ."
                                );
                            }

                        } catch (IllegalArgumentException exception) {

                            guard.requestFailed(
                                    exception.getMessage()
                            );

                            return;
                        }

                        guard.succeed(result);
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        guard.requestFailed(message);
                    }
                };

        if (markAsRead) {

            NotificationRemoteRepository.markMyNotificationAsRead(
                    context,
                    notificationId,
                    callback
            );

        } else {

            NotificationRemoteRepository.getMyNotificationById(
                    context,
                    notificationId,
                    callback
            );
        }
    }

    @NonNull
    private static List<NotificationResponse> mapNotifications(
            @Nullable List<JsonObject> notifications,
            @NonNull String userId,
            @Nullable String expectedStatus
    ) {
        if (notifications == null) {

            throw new IllegalArgumentException(
                    "Danh sách thông báo từ Backend không hợp lệ."
            );
        }

        List<NotificationResponse> result =
                new ArrayList<>();

        Set<String> notificationIds =
                new HashSet<>();

        for (JsonObject json : notifications) {

            NotificationResponse notification =
                    mapNotification(
                            json,
                            userId,
                            null
                    );

            String normalizedId =
                    notification.getId()
                            .toLowerCase(Locale.ROOT);

            if (!notificationIds.add(normalizedId)) {

                throw new IllegalArgumentException(
                        "Danh sách thông báo có UUID bị trùng lặp."
                );
            }

            if (expectedStatus != null
                    && !expectedStatus.equals(
                    notification.getStatus()
            )) {

                throw new IllegalArgumentException(
                        "Trạng thái thông báo không khớp "
                                + "với bộ lọc yêu cầu."
                );
            }

            result.add(notification);
        }

        return Collections.unmodifiableList(result);
    }

    @NonNull
    private static NotificationResponse mapNotification(
            @Nullable JsonObject json,
            @NonNull String userId,
            @Nullable String expectedNotificationId
    ) {
        if (json == null) {

            throw new IllegalArgumentException(
                    "Dữ liệu thông báo không được để trống."
            );
        }

        NotificationResponse notification =
                NotificationResponse.fromJson(json);

        if (!notification.isValidForUser(userId)) {

            throw new IllegalArgumentException(
                    "Dữ liệu thông báo không hợp lệ "
                            + "hoặc không thuộc tài khoản hiện tại."
            );
        }

        if (expectedNotificationId != null
                && !notification.matchesId(
                expectedNotificationId
        )) {

            throw new IllegalArgumentException(
                    "UUID thông báo không khớp "
                            + "với yêu cầu gửi đến Backend."
            );
        }

        return notification;
    }

    private static <T> void execute(
            @NonNull Context context,
            @NonNull ResultCallback<T> callback,
            @Nullable UpdateCallback<T> updateCallback,
            @NonNull RequestAction<T> action
    ) {
        Context appContext =
                context.getApplicationContext();

        SessionManager sessionManager =
                new SessionManager(appContext);

        SessionManager.SessionSnapshot snapshot =
                sessionManager.getSessionSnapshot();

        String sessionError =
                getSessionError(snapshot);

        if (sessionError != null) {

            callback.onError(sessionError);

            return;
        }

        RequestGuard<T> guard =
                new RequestGuard<>(
                        sessionManager,
                        snapshot,
                        callback,
                        updateCallback
                );

        if (!guard.isActive()) {
            return;
        }

        try {

            action.execute(
                    appContext,
                    guard
            );

        } catch (RuntimeException exception) {

            if (guard.isCompleted()) {
                throw exception;
            }

            guard.requestFailed(
                    "Không thể thực hiện yêu cầu thông báo."
            );
        }
    }

    private static final class RequestGuard<T> {

        private final SessionManager sessionManager;

        private final SessionManager.SessionSnapshot snapshot;

        private final ResultCallback<T> callback;

        private final UpdateCallback<T> updateCallback;

        private boolean completed;

        private RequestGuard(
                @NonNull SessionManager sessionManager,
                @NonNull SessionManager.SessionSnapshot snapshot,
                @NonNull ResultCallback<T> callback,
                @Nullable UpdateCallback<T> updateCallback
        ) {
            this.sessionManager = sessionManager;
            this.snapshot = snapshot;
            this.callback = callback;
            this.updateCallback = updateCallback;
        }

        @NonNull
        private String getUserId() {
            return snapshot.getUserId();
        }

        private boolean isCompleted() {
            return completed;
        }

        private boolean isSessionCurrent() {

            SessionManager.SessionSnapshot current =
                    sessionManager.getSessionSnapshot();

            return getSessionError(current) == null
                    && sessionManager.isCurrentSession(snapshot);
        }

        private boolean isActive() {

            if (completed) {
                return false;
            }

            if (!isSessionCurrent()) {

                completed = true;

                callback.onError(
                        SESSION_CHANGED_MESSAGE
                );

                return false;
            }

            return true;
        }

        private void succeed(
                @NonNull T data
        ) {
            if (!isActive()) {
                return;
            }

            completed = true;

            callback.onSuccess(data);
        }

        private void reject(
                @Nullable String message
        ) {
            if (!isActive()) {
                return;
            }

            completed = true;

            callback.onError(
                    safeMessage(
                            message,
                            "Dữ liệu thông báo không hợp lệ."
                    )
            );
        }

        private void requestFailed(
                @Nullable String message
        ) {
            if (!isActive()) {
                return;
            }

            completed = true;

            String errorMessage =
                    safeMessage(
                            message,
                            "Không thể thực hiện yêu cầu thông báo."
                    );

            if (updateCallback != null) {

                updateCallback.onUnknownResult(
                        errorMessage
                                + "\n"
                                + UNKNOWN_UPDATE_MESSAGE
                );

            } else {

                callback.onError(errorMessage);
            }
        }
    }

    @Nullable
    private static String getSessionError(
            @Nullable SessionManager.SessionSnapshot snapshot
    ) {
        if (snapshot == null
                || !snapshot.isAuthenticated()) {

            return "Phiên đăng nhập không hợp lệ. "
                    + "Vui lòng đăng nhập lại.";
        }

        if (!SessionManager.ROLE_BARBER.equals(
                snapshot.getUserRole()
        )) {

            return "Tài khoản không có quyền "
                    + "truy cập thông báo của Barber.";
        }

        if (!NotificationResponse.isValidUuid(
                snapshot.getUserId()
        )) {

            return "UUID tài khoản Barber không hợp lệ.";
        }

        return null;
    }

    @Nullable
    private static String normalizeNotificationId(
            @Nullable String notificationId
    ) {
        if (notificationId == null) {
            return null;
        }

        String normalizedId =
                notificationId.trim()
                        .toLowerCase(Locale.ROOT);

        return NotificationResponse.isValidUuid(normalizedId)
                ? normalizedId
                : null;
    }

    @NonNull
    private static String safeMessage(
            @Nullable String message,
            @NonNull String fallback
    ) {
        return message == null
                || message.trim().isEmpty()
                ? fallback
                : message.trim();
    }
}