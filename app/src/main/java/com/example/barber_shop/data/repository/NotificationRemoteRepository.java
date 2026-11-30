package com.example.barber_shop.data.repository;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.model.Notification;
import com.example.barber_shop.data.remote.api.NotificationApi;
import com.example.barber_shop.data.remote.client.RetrofitClient;
import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.NotificationUnreadCountResponse;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import org.json.JSONObject;

import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.regex.Pattern;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public final class NotificationRemoteRepository {

    public static final String STATUS_UNREAD = "UNREAD";
    public static final String STATUS_READ = "READ";

    private static final Pattern UUID_PATTERN = Pattern.compile(
            "^[0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}$"
    );

    public interface NotificationsCallback {
        void onSuccess(@NonNull List<JsonObject> notifications);
        void onError(@NonNull String message);
    }

    public interface NotificationCallback {
        void onSuccess(@NonNull JsonObject notification);
        void onError(@NonNull String message);
    }

    public interface NotificationModelsCallback {
        void onSuccess(@NonNull List<Notification> notifications);
        void onError(@NonNull String message);
    }

    public interface NotificationModelCallback {
        void onSuccess(@NonNull Notification notification);
        void onError(@NonNull String message);
    }

    public interface UnreadCountCallback {
        void onSuccess(int unreadCount);
        void onError(@NonNull String message);
    }

    public interface MarkAllReadCallback {
        void onSuccess(int updatedCount, int unreadCount);
        void onError(@NonNull String message);
    }

    private interface ResultHandler<T> {
        void onSuccess(@NonNull T data);
        void onError(@NonNull String message);
    }

    private NotificationRemoteRepository() {
    }

    public static void getMyNotifications(
            @NonNull Context context,
            @NonNull NotificationsCallback callback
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
            @NonNull NotificationsCallback callback
    ) {
        String normalizedStatus = normalizeOptional(status);

        if (normalizedStatus != null) {
            normalizedStatus = normalizedStatus.toUpperCase(
                    Locale.ROOT
            );

            if (!STATUS_UNREAD.equals(normalizedStatus)
                    && !STATUS_READ.equals(normalizedStatus)) {
                callback.onError(
                        "Trạng thái thông báo không hợp lệ."
                );
                return;
            }
        }

        try {
            NotificationApi api = getNotificationApi(context);

            Call<ApiResponse<List<JsonObject>>> request;

            if (normalizedStatus == null) {
                request = api.getMyNotifications();
            } else {
                request = api.getMyNotificationsByStatus(
                        normalizedStatus
                );
            }

            executeRequest(
                    context,
                    request,
                    new ResultHandler<List<JsonObject>>() {

                        @Override
                        public void onSuccess(
                                @NonNull List<JsonObject> data
                        ) {
                            List<JsonObject> notifications =
                                    new ArrayList<>();

                            for (JsonObject notification : data) {
                                if (notification != null) {
                                    notifications.add(notification);
                                }
                            }

                            callback.onSuccess(notifications);
                        }

                        @Override
                        public void onError(
                                @NonNull String message
                        ) {
                            callback.onError(message);
                        }
                    }
            );

        } catch (RuntimeException exception) {
            callback.onError(
                    "Không thể khởi tạo yêu cầu tải thông báo."
            );
        }
    }

    public static void getMyNotificationModels(
            @NonNull Context context,
            @NonNull NotificationModelsCallback callback
    ) {
        getMyNotificationModelsByStatus(
                context,
                null,
                callback
        );
    }

    public static void getMyNotificationModelsByStatus(
            @NonNull Context context,
            @Nullable String status,
            @NonNull NotificationModelsCallback callback
    ) {
        getMyNotificationsByStatus(
                context,
                status,
                new NotificationsCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull List<JsonObject> notifications
                    ) {
                        List<Notification> notificationModels;

                        try {
                            notificationModels = mapToNotifications(
                                    notifications
                            );

                        } catch (RuntimeException exception) {
                            callback.onError(
                                    "Dữ liệu danh sách thông báo từ Backend không hợp lệ."
                            );
                            return;
                        }

                        callback.onSuccess(notificationModels);
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        callback.onError(message);
                    }
                }
        );
    }

    public static void getMyUnreadCount(
            @NonNull Context context,
            @NonNull UnreadCountCallback callback
    ) {
        try {
            NotificationApi api = getNotificationApi(context);

            executeRequest(
                    context,
                    api.getMyUnreadCount(),
                    new ResultHandler<NotificationUnreadCountResponse>() {

                        @Override
                        public void onSuccess(
                                @NonNull NotificationUnreadCountResponse data
                        ) {
                            int unreadCount = data.getUnreadCount();

                            if (unreadCount < 0) {
                                callback.onError(
                                        "Số lượng thông báo từ Backend không hợp lệ."
                                );
                                return;
                            }

                            callback.onSuccess(unreadCount);
                        }

                        @Override
                        public void onError(
                                @NonNull String message
                        ) {
                            callback.onError(message);
                        }
                    }
            );

        } catch (RuntimeException exception) {
            callback.onError(
                    "Không thể khởi tạo yêu cầu đếm thông báo chưa đọc."
            );
        }
    }

    public static void getMyNotificationById(
            @NonNull Context context,
            @Nullable String notificationId,
            @NonNull NotificationCallback callback
    ) {
        if (!isValidUuid(notificationId)) {
            callback.onError(
                    "Mã thông báo không đúng định dạng UUID."
            );
            return;
        }

        try {
            NotificationApi api = getNotificationApi(context);

            executeRequest(
                    context,
                    api.getMyNotificationById(
                            notificationId.trim()
                    ),
                    new ResultHandler<JsonObject>() {

                        @Override
                        public void onSuccess(
                                @NonNull JsonObject data
                        ) {
                            callback.onSuccess(data);
                        }

                        @Override
                        public void onError(
                                @NonNull String message
                        ) {
                            callback.onError(message);
                        }
                    }
            );

        } catch (RuntimeException exception) {
            callback.onError(
                    "Không thể khởi tạo yêu cầu xem chi tiết thông báo."
            );
        }
    }

    public static void getMyNotificationModelById(
            @NonNull Context context,
            @Nullable String notificationId,
            @NonNull NotificationModelCallback callback
    ) {
        getMyNotificationById(
                context,
                notificationId,
                new NotificationCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull JsonObject notification
                    ) {
                        Notification model;

                        try {
                            model = mapToNotification(notification);

                        } catch (RuntimeException exception) {
                            callback.onError(
                                    "Dữ liệu chi tiết thông báo không hợp lệ."
                            );
                            return;
                        }

                        callback.onSuccess(model);
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        callback.onError(message);
                    }
                }
        );
    }

    public static void markMyNotificationAsRead(
            @NonNull Context context,
            @Nullable String notificationId,
            @NonNull NotificationCallback callback
    ) {
        if (!isValidUuid(notificationId)) {
            callback.onError(
                    "Mã thông báo không đúng định dạng UUID."
            );
            return;
        }

        try {
            NotificationApi api = getNotificationApi(context);

            executeRequest(
                    context,
                    api.markMyNotificationAsRead(
                            notificationId.trim()
                    ),
                    new ResultHandler<JsonObject>() {

                        @Override
                        public void onSuccess(
                                @NonNull JsonObject data
                        ) {
                            callback.onSuccess(data);
                        }

                        @Override
                        public void onError(
                                @NonNull String message
                        ) {
                            callback.onError(message);
                        }
                    }
            );

        } catch (RuntimeException exception) {
            callback.onError(
                    "Không thể khởi tạo yêu cầu đánh dấu thông báo đã đọc."
            );
        }
    }

    public static void markMyNotificationModelAsRead(
            @NonNull Context context,
            @Nullable String notificationId,
            @NonNull NotificationModelCallback callback
    ) {
        markMyNotificationAsRead(
                context,
                notificationId,
                new NotificationCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull JsonObject notification
                    ) {
                        Notification model;

                        try {
                            model = mapToNotification(notification);

                            if (!model.isRead()) {
                                throw new IllegalArgumentException(
                                        "Trạng thái thông báo không hợp lệ."
                                );
                            }

                        } catch (RuntimeException exception) {
                            callback.onError(
                                    "Không thể đọc kết quả cập nhật thông báo."
                            );
                            return;
                        }

                        callback.onSuccess(model);
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        callback.onError(message);
                    }
                }
        );
    }

    public static void markAllMyNotificationsAsRead(
            @NonNull Context context,
            @NonNull MarkAllReadCallback callback
    ) {
        try {
            NotificationApi api = getNotificationApi(context);

            executeRequest(
                    context,
                    api.markAllMyNotificationsAsRead(),
                    new ResultHandler<JsonObject>() {

                        @Override
                        public void onSuccess(
                                @NonNull JsonObject data
                        ) {
                            int updatedCount;
                            int unreadCount;

                            try {
                                if (!data.has("updatedCount")
                                        || !data.has("unreadCount")
                                        || data.get("updatedCount").isJsonNull()
                                        || data.get("unreadCount").isJsonNull()) {
                                    callback.onError(
                                            "Kết quả cập nhật thông báo không hợp lệ."
                                    );
                                    return;
                                }

                                updatedCount = data
                                        .get("updatedCount")
                                        .getAsInt();

                                unreadCount = data
                                        .get("unreadCount")
                                        .getAsInt();

                                if (updatedCount < 0
                                        || unreadCount < 0) {
                                    callback.onError(
                                            "Số lượng thông báo được cập nhật không hợp lệ."
                                    );
                                    return;
                                }

                            } catch (RuntimeException exception) {
                                callback.onError(
                                        "Không thể đọc kết quả cập nhật thông báo."
                                );
                                return;
                            }

                            callback.onSuccess(
                                    updatedCount,
                                    unreadCount
                            );
                        }

                        @Override
                        public void onError(
                                @NonNull String message
                        ) {
                            callback.onError(message);
                        }
                    }
            );

        } catch (RuntimeException exception) {
            callback.onError(
                    "Không thể khởi tạo yêu cầu đánh dấu tất cả thông báo."
            );
        }
    }

    @NonNull
    public static List<Notification> mapToNotifications(
            @NonNull List<JsonObject> data
    ) {
        List<Notification> notifications = new ArrayList<>();

        for (JsonObject item : data) {

            if (item == null) {
                continue;
            }

            notifications.add(
                    mapToNotification(item)
            );
        }

        return notifications;
    }

    @NonNull
    public static Notification mapToNotification(
            @NonNull JsonObject data
    ) {
        String notificationId = getRequiredString(
                data,
                "id"
        );

        String recipientUserId = getRequiredString(
                data,
                "recipientUserId"
        );

        String type = getRequiredString(
                data,
                "type"
        );

        String title = getRequiredString(
                data,
                "title"
        );

        String message = getRequiredString(
                data,
                "message"
        );

        String referenceType = getRequiredString(
                data,
                "referenceType"
        );

        String referenceId = getRequiredString(
                data,
                "referenceId"
        );

        String status = getRequiredString(
                data,
                "status"
        );

        String createdAt = getRequiredString(
                data,
                "createdAt"
        );

        if (!isValidUuid(notificationId)
                || !isValidUuid(recipientUserId)
                || !isValidUuid(referenceId)) {

            throw new IllegalArgumentException(
                    "Dữ liệu UUID thông báo không hợp lệ."
            );
        }

        if (!Notification.isValidType(type)) {
            throw new IllegalArgumentException(
                    "Loại thông báo không hợp lệ."
            );
        }

        if (!STATUS_READ.equals(status)
                && !STATUS_UNREAD.equals(status)) {

            throw new IllegalArgumentException(
                    "Trạng thái thông báo không hợp lệ."
            );
        }

        if (!Notification.REFERENCE_TYPE_BOOKING.equals(
                referenceType
        ) && !Notification.REFERENCE_TYPE_RESCHEDULE.equals(
                referenceType
        )) {

            throw new IllegalArgumentException(
                    "Loại tham chiếu thông báo không hợp lệ."
            );
        }

        boolean isRead = STATUS_READ.equals(status);

        long createdAtMillis = parseIsoDateToMillis(
                createdAt
        );

        String bookingCode = null;

        if (Notification.REFERENCE_TYPE_BOOKING.equals(
                referenceType
        )) {

            bookingCode = referenceId;
        }

        return new Notification(
                notificationId,
                recipientUserId,
                bookingCode,
                type,
                title,
                message,
                createdAtMillis,
                isRead,
                null,
                referenceType,
                referenceId
        );
    }

    @NonNull
    private static String getRequiredString(
            @NonNull JsonObject data,
            @NonNull String fieldName
    ) {
        JsonElement element = data.get(fieldName);

        if (element == null
                || element.isJsonNull()
                || !element.isJsonPrimitive()
                || !element.getAsJsonPrimitive().isString()) {

            throw new IllegalArgumentException(
                    "Thiếu dữ liệu hợp lệ: " + fieldName
            );
        }

        String value = element.getAsString();

        if (isBlank(value)) {
            throw new IllegalArgumentException(
                    "Dữ liệu không được để trống: " + fieldName
            );
        }

        return value.trim();
    }

    private static long parseIsoDateToMillis(
            @NonNull String value
    ) {
        String[] patterns = {
                "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
                "yyyy-MM-dd'T'HH:mm:ss'Z'"
        };

        for (String pattern : patterns) {

            SimpleDateFormat formatter =
                    new SimpleDateFormat(
                            pattern,
                            Locale.US
                    );

            formatter.setTimeZone(
                    TimeZone.getTimeZone("UTC")
            );

            formatter.setLenient(false);

            ParsePosition position = new ParsePosition(0);

            Date date = formatter.parse(
                    value,
                    position
            );

            if (date != null
                    && position.getIndex() == value.length()
                    && date.getTime() > 0) {

                return date.getTime();
            }
        }

        throw new IllegalArgumentException(
                "Thời gian thông báo không hợp lệ."
        );
    }

    @NonNull
    private static NotificationApi getNotificationApi(
            @NonNull Context context
    ) {
        return RetrofitClient
                .getAuthenticatedInstance(
                        context.getApplicationContext()
                )
                .create(NotificationApi.class);
    }

    private static <T> void executeRequest(
            @NonNull Context context,
            @NonNull Call<ApiResponse<T>> request,
            @NonNull ResultHandler<T> handler
    ) {
        SessionManager sessionManager =
                new SessionManager(
                        context.getApplicationContext()
                );

        String sessionError = getSessionError(
                sessionManager
        );

        if (sessionError != null) {
            handler.onError(sessionError);
            return;
        }

        String expectedUserId = sessionManager.getUserId();

        request.enqueue(new Callback<ApiResponse<T>>() {

            @Override
            public void onResponse(
                    @NonNull Call<ApiResponse<T>> call,
                    @NonNull Response<ApiResponse<T>> response
            ) {
                if (!isSameSession(
                        sessionManager,
                        expectedUserId
                )) {
                    handler.onError(
                            "Phiên đăng nhập đã thay đổi. Vui lòng tải lại dữ liệu."
                    );
                    return;
                }

                if (!response.isSuccessful()) {
                    handler.onError(
                            getHttpError(response)
                    );
                    return;
                }

                ApiResponse<T> body = response.body();

                if (body == null
                        || !body.isSuccess()
                        || body.getData() == null) {
                    handler.onError(
                            "Dữ liệu Notification từ Backend không hợp lệ."
                    );
                    return;
                }

                handler.onSuccess(
                        body.getData()
                );
            }

            @Override
            public void onFailure(
                    @NonNull Call<ApiResponse<T>> call,
                    @NonNull Throwable throwable
            ) {
                if (!isSameSession(
                        sessionManager,
                        expectedUserId
                )) {
                    handler.onError(
                            "Phiên đăng nhập đã thay đổi. Vui lòng tải lại dữ liệu."
                    );
                    return;
                }

                if (call.isCanceled()) {
                    handler.onError(
                            "Yêu cầu đã bị hủy."
                    );
                    return;
                }

                handler.onError(
                        "Không thể kết nối đến Backend. Vui lòng kiểm tra mạng và thử lại."
                );
            }
        });
    }

    @Nullable
    private static String getSessionError(
            @NonNull SessionManager sessionManager
    ) {
        if (!sessionManager.isLoggedIn()) {
            return "Vui lòng đăng nhập để xem thông báo.";
        }

        String role = sessionManager.getUserRole();

        if (!SessionManager.ROLE_CUSTOMER.equals(role)
                && !SessionManager.ROLE_BARBER.equals(role)
                && !SessionManager.ROLE_ADMIN.equals(role)) {
            return "Tài khoản không có quyền xem thông báo.";
        }

        if (isBlank(sessionManager.getUserId())
                || !sessionManager.hasAuthenticatedSession()) {
            return "Phiên đăng nhập không còn hợp lệ. Vui lòng đăng nhập lại.";
        }

        return null;
    }

    private static boolean isSameSession(
            @NonNull SessionManager sessionManager,
            @NonNull String expectedUserId
    ) {
        return sessionManager.isLoggedIn()
                && expectedUserId.equals(
                sessionManager.getUserId()
        );
    }

    @NonNull
    private static String getHttpError(
            @NonNull Response<?> response
    ) {
        int statusCode = response.code();

        if (statusCode == 401) {
            return "Phiên đăng nhập đã hết hạn hoặc không còn hợp lệ. Vui lòng đăng nhập lại.";
        }

        if (statusCode == 403) {
            return "Tài khoản không có quyền truy cập thông báo.";
        }

        if (statusCode == 404) {
            return "Không tìm thấy thông báo được yêu cầu.";
        }

        if (statusCode == 429) {
            return "Bạn đang gửi quá nhiều yêu cầu. Vui lòng thử lại sau.";
        }

        if (statusCode >= 500) {
            return "Máy chủ đang gặp sự cố. Vui lòng thử lại sau.";
        }

        String backendMessage =
                getBackendErrorMessage(response);

        if (!isBlank(backendMessage)) {
            return backendMessage;
        }

        if (statusCode == 400 || statusCode == 422) {
            return "Thông tin yêu cầu không hợp lệ.";
        }

        return "Yêu cầu không thành công (HTTP "
                + statusCode
                + ").";
    }

    @Nullable
    private static String getBackendErrorMessage(
            @NonNull Response<?> response
    ) {
        ResponseBody errorBody = response.errorBody();

        if (errorBody == null) {
            return null;
        }

        try {
            JSONObject json = new JSONObject(
                    errorBody.string()
            );

            return normalizeOptional(
                    json.optString("message", "")
            );

        } catch (Exception exception) {
            return null;
        }
    }

    private static boolean isValidUuid(
            @Nullable String value
    ) {
        return value != null
                && UUID_PATTERN.matcher(
                value.trim()
        ).matches();
    }

    @Nullable
    private static String normalizeOptional(
            @Nullable String value
    ) {
        if (isBlank(value)) {
            return null;
        }

        return value.trim();
    }

    private static boolean isBlank(
            @Nullable String value
    ) {
        return value == null
                || value.trim().isEmpty();
    }
}