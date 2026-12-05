package com.example.barber_shop.data.repository;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.api.NotificationApi;
import com.example.barber_shop.data.remote.client.RetrofitClient;
import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.NotificationResponse;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public final class AdminNotificationRemoteRepository {

    public static final String STATUS_ALL = "ALL";

    public static final String STATUS_UNREAD =
            NotificationResponse.STATUS_UNREAD;

    public static final String STATUS_READ =
            NotificationResponse.STATUS_READ;

    private static final String SESSION_ERROR =
            "Phiên đăng nhập đã thay đổi hoặc hết hạn. "
                    + "Vui lòng đăng nhập lại.";

    private static final String UNKNOWN_UPDATE_MESSAGE =
            "Chưa xác định được kết quả cập nhật thông báo. "
                    + "Vui lòng tải lại dữ liệu trước khi thử lại.";

    private AdminNotificationRemoteRepository() {
    }

    public interface ResultCallback<T> {

        void onSuccess(@NonNull T data);

        void onError(@NonNull String message);

        default void onUnknownResult(
                @NonNull String message
        ) {
            onError(message);
        }
    }

    public interface UpdateCallback<T>
            extends ResultCallback<T> {

        @Override
        void onUnknownResult(
                @NonNull String message
        );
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

    private interface RequestFactory<R> {

        Call<ApiResponse<R>> create(
                @NonNull NotificationApi api
        );
    }

    private interface ResponseParser<R, T> {

        T parse(
                @NonNull R data
        );
    }

    private static final class RequestSession {

        private final Context context;

        private final SessionManager sessionManager;

        private final SessionManager.SessionSnapshot snapshot;

        private RequestSession(
                @NonNull Context context
        ) {
            this.context =
                    context.getApplicationContext();

            sessionManager =
                    new SessionManager(this.context);

            snapshot =
                    sessionManager.getSessionSnapshot();
        }

        private boolean isCurrent() {

            return snapshot != null
                    && snapshot.isAuthenticated()
                    && SessionManager.ROLE_ADMIN.equals(
                    snapshot.getUserRole()
            )
                    && NotificationResponse.isValidUuid(
                    snapshot.getUserId()
            )
                    && sessionManager.isAdmin()
                    && sessionManager.isCurrentSession(
                    snapshot
            );
        }

        @Nullable
        private String getUserId() {

            return snapshot == null
                    ? null
                    : snapshot.getUserId();
        }
    }

    public static void getMyNotifications(
            @NonNull Context context,
            @NonNull ResultCallback<
                    List<NotificationResponse>> callback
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
            @NonNull ResultCallback<
                    List<NotificationResponse>> callback
    ) {
        String normalizedStatus =
                normalizeStatus(status);

        if (normalizedStatus != null
                && !isValidStatus(normalizedStatus)) {

            callback.onError(
                    "Trạng thái thông báo không hợp lệ."
            );

            return;
        }

        RequestSession session =
                new RequestSession(context);

        execute(
                session,
                api -> normalizedStatus == null
                        ? api.getMyNotifications()
                        : api.getMyNotificationsByStatus(
                        normalizedStatus
                ),
                data -> parseNotificationList(
                        data,
                        session.getUserId(),
                        normalizedStatus
                ),
                false,
                callback
        );
    }

    @NonNull
    private static List<NotificationResponse>
    parseNotificationList(
            @NonNull List<JsonObject> data,
            @Nullable String userId,
            @Nullable String expectedStatus
    ) {
        List<NotificationResponse> notifications =
                new ArrayList<>();

        Set<String> notificationIds =
                new HashSet<>();

        for (JsonObject json : data) {

            NotificationResponse notification =
                    parseNotification(
                            json,
                            userId,
                            null
                    );

            String notificationId =
                    notification.getId()
                            .toLowerCase(Locale.ROOT);

            if (!notificationIds.add(notificationId)) {

                throw new IllegalArgumentException(
                        "Danh sách thông báo chứa UUID bị trùng."
                );
            }

            if (expectedStatus != null
                    && !expectedStatus.equals(
                    notification.getStatus()
            )) {

                throw new IllegalArgumentException(
                        "Trạng thái thông báo không khớp bộ lọc."
                );
            }

            notifications.add(notification);
        }

        notifications.sort(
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

                    int result = Long.compare(
                            secondValue,
                            firstValue
                    );

                    if (result != 0) {

                        return result;
                    }

                    return first.getId()
                            .compareToIgnoreCase(
                                    second.getId()
                            );
                }
        );

        return Collections.unmodifiableList(
                notifications
        );
    }

    public static void getMyUnreadCount(
            @NonNull Context context,
            @NonNull ResultCallback<Integer> callback
    ) {
        RequestSession session =
                new RequestSession(context);

        execute(
                session,
                NotificationApi::getMyUnreadCount,
                data -> {

                    int unreadCount =
                            data.getUnreadCount();

                    if (unreadCount < 0) {

                        throw new IllegalArgumentException(
                                "Số thông báo chưa đọc không hợp lệ."
                        );
                    }

                    return unreadCount;
                },
                false,
                callback
        );
    }

    public static void getMyNotificationById(
            @NonNull Context context,
            @Nullable String notificationId,
            @NonNull ResultCallback<
                    NotificationResponse> callback
    ) {
        String normalizedId =
                normalizeId(notificationId);

        if (normalizedId == null) {

            callback.onError(
                    "Mã thông báo không đúng định dạng UUID."
            );

            return;
        }

        RequestSession session =
                new RequestSession(context);

        execute(
                session,
                api -> api.getMyNotificationById(
                        normalizedId
                ),
                data -> parseNotification(
                        data,
                        session.getUserId(),
                        normalizedId
                ),
                false,
                callback
        );
    }

    public static void markMyNotificationAsRead(
            @NonNull Context context,
            @Nullable String notificationId,
            @NonNull UpdateCallback<
                    NotificationResponse> callback
    ) {
        String normalizedId =
                normalizeId(notificationId);

        if (normalizedId == null) {

            callback.onError(
                    "Mã thông báo không đúng định dạng UUID."
            );

            return;
        }

        RequestSession session =
                new RequestSession(context);

        execute(
                session,
                api -> api.markMyNotificationAsRead(
                        normalizedId
                ),
                data -> {

                    NotificationResponse notification =
                            parseNotification(
                                    data,
                                    session.getUserId(),
                                    normalizedId
                            );

                    if (!notification.isRead()
                            || notification.getReadAtTimestamp()
                            == null) {

                        throw new IllegalArgumentException(
                                "Kết quả đánh dấu đã đọc không hợp lệ."
                        );
                    }

                    return notification;
                },
                true,
                callback
        );
    }

    public static void markAllMyNotificationsAsRead(
            @NonNull Context context,
            @NonNull UpdateCallback<
                    MarkAllReadResult> callback
    ) {
        RequestSession session =
                new RequestSession(context);

        execute(
                session,
                NotificationApi::markAllMyNotificationsAsRead,
                AdminNotificationRemoteRepository
                        ::parseMarkAllReadResult,
                true,
                callback
        );
    }

    @NonNull
    private static MarkAllReadResult parseMarkAllReadResult(
            @NonNull JsonObject data
    ) {
        int updatedCount =
                readNonNegativeInteger(
                        data,
                        "updatedCount"
                );

        int unreadCount =
                readNonNegativeInteger(
                        data,
                        "unreadCount"
                );

        return new MarkAllReadResult(
                updatedCount,
                unreadCount
        );
    }

    private static int readNonNegativeInteger(
            @NonNull JsonObject data,
            @NonNull String field
    ) {
        JsonElement element =
                data.get(field);

        if (element == null
                || element.isJsonNull()
                || !element.isJsonPrimitive()
                || !element.getAsJsonPrimitive().isNumber()) {

            throw new IllegalArgumentException(
                    "Thuộc tính "
                            + field
                            + " không hợp lệ."
            );
        }

        int value;

        try {

            value = element
                    .getAsBigDecimal()
                    .intValueExact();

        } catch (ArithmeticException
                 | NumberFormatException exception) {

            throw new IllegalArgumentException(
                    "Thuộc tính "
                            + field
                            + " phải là số nguyên hợp lệ."
            );
        }

        if (value < 0) {

            throw new IllegalArgumentException(
                    "Thuộc tính "
                            + field
                            + " không được âm."
            );
        }

        return value;
    }

    @NonNull
    private static NotificationResponse parseNotification(
            @Nullable JsonObject data,
            @Nullable String userId,
            @Nullable String expectedNotificationId
    ) {
        if (data == null) {

            throw new IllegalArgumentException(
                    "Dữ liệu thông báo không tồn tại."
            );
        }

        NotificationResponse notification =
                NotificationResponse.fromJson(data);

        if (!notification.isValidForUser(userId)) {

            throw new IllegalArgumentException(
                    "Thông báo không hợp lệ "
                            + "hoặc không thuộc tài khoản hiện tại."
            );
        }

        if (expectedNotificationId != null
                && !notification.matchesId(
                expectedNotificationId
        )) {

            throw new IllegalArgumentException(
                    "UUID thông báo không khớp yêu cầu."
            );
        }

        return notification;
    }

    private static <R, T> void execute(
            @NonNull RequestSession session,
            @NonNull RequestFactory<R> requestFactory,
            @NonNull ResponseParser<R, T> parser,
            boolean mutation,
            @NonNull ResultCallback<T> callback
    ) {
        if (!session.isCurrent()) {

            callback.onError(
                    "Bạn cần đăng nhập bằng tài khoản "
                            + "ADMIN để truy cập thông báo."
            );

            return;
        }

        Call<ApiResponse<R>> request;

        try {

            NotificationApi api =
                    RetrofitClient
                            .getAuthenticatedInstance(
                                    session.context
                            )
                            .create(NotificationApi.class);

            request =
                    requestFactory.create(api);

            request.request();

        } catch (RuntimeException exception) {

            callback.onError(
                    "Không thể khởi tạo yêu cầu thông báo."
            );

            return;
        }

        if (!session.isCurrent()) {

            request.cancel();

            callback.onError(SESSION_ERROR);

            return;
        }

        request.enqueue(
                new Callback<ApiResponse<R>>() {

                    @Override
                    public void onResponse(
                            @NonNull Call<ApiResponse<R>> call,
                            @NonNull Response<ApiResponse<R>> response
                    ) {
                        if (!session.isCurrent()) {

                            closeErrorBody(response);

                            reportFailure(
                                    mutation,
                                    SESSION_ERROR,
                                    callback
                            );

                            return;
                        }

                        if (call.isCanceled()) {

                            closeErrorBody(response);

                            reportFailure(
                                    mutation,
                                    "Yêu cầu đã bị hủy.",
                                    callback
                            );

                            return;
                        }

                        if (!response.isSuccessful()) {

                            String message =
                                    getHttpError(response);

                            if (!session.isCurrent()) {

                                reportFailure(
                                        mutation,
                                        SESSION_ERROR,
                                        callback
                                );

                                return;
                            }

                            if (mutation
                                    && !isDefiniteHttpRejection(
                                    response.code()
                            )) {

                                reportFailure(
                                        true,
                                        message,
                                        callback
                                );

                            } else {

                                callback.onError(message);
                            }

                            return;
                        }

                        ApiResponse<R> body =
                                response.body();

                        if (body == null) {

                            reportFailure(
                                    mutation,
                                    "Backend không trả về dữ liệu.",
                                    callback
                            );

                            return;
                        }

                        if (!body.isSuccess()) {

                            reportFailure(
                                    mutation,
                                    displayMessage(
                                            body.getMessage(),
                                            "Không thể thực hiện "
                                                    + "yêu cầu thông báo."
                                    ),
                                    callback
                            );

                            return;
                        }

                        R data =
                                body.getData();

                        if (data == null) {

                            reportFailure(
                                    mutation,
                                    "Dữ liệu thông báo không tồn tại.",
                                    callback
                            );

                            return;
                        }

                        T result;

                        try {

                            result =
                                    parser.parse(data);

                            if (result == null) {

                                throw new IllegalArgumentException(
                                        "Kết quả trả về không hợp lệ."
                                );
                            }

                        } catch (RuntimeException exception) {

                            reportFailure(
                                    mutation,
                                    "Dữ liệu thông báo từ Backend "
                                            + "không hợp lệ "
                                            + "hoặc không khớp yêu cầu.",
                                    callback
                            );

                            return;
                        }

                        if (!session.isCurrent()) {

                            reportFailure(
                                    mutation,
                                    SESSION_ERROR,
                                    callback
                            );

                            return;
                        }

                        callback.onSuccess(result);
                    }

                    @Override
                    public void onFailure(
                            @NonNull Call<ApiResponse<R>> call,
                            @NonNull Throwable throwable
                    ) {
                        if (!session.isCurrent()) {

                            reportFailure(
                                    mutation,
                                    SESSION_ERROR,
                                    callback
                            );

                            return;
                        }

                        if (call.isCanceled()) {

                            reportFailure(
                                    mutation,
                                    "Yêu cầu đã bị hủy.",
                                    callback
                            );

                            return;
                        }

                        reportFailure(
                                mutation,
                                getFailureMessage(throwable),
                                callback
                        );
                    }
                }
        );
    }

    private static <T> void reportFailure(
            boolean mutation,
            @NonNull String message,
            @NonNull ResultCallback<T> callback
    ) {
        if (mutation) {

            callback.onUnknownResult(
                    message
                            + "\n\n"
                            + UNKNOWN_UPDATE_MESSAGE
            );

        } else {

            callback.onError(message);
        }
    }

    private static boolean isDefiniteHttpRejection(
            int code
    ) {
        return code == 400
                || code == 401
                || code == 403
                || code == 404
                || code == 405
                || code == 422;
    }

    @NonNull
    private static String getHttpError(
            @NonNull Response<?> response
    ) {
        int code =
                response.code();

        String backendMessage =
                readBackendErrorMessage(response);

        if (code >= 500) {

            return "Máy chủ đang gặp sự cố "
                    + "(HTTP "
                    + code
                    + ").";
        }

        switch (code) {

            case 400:
            case 422:

                return displayMessage(
                        backendMessage,
                        "Thông tin yêu cầu không hợp lệ."
                );

            case 401:

                return "Phiên đăng nhập đã hết hạn. "
                        + "Vui lòng đăng nhập lại.";

            case 403:

                return "Tài khoản không có quyền "
                        + "truy cập thông báo.";

            case 404:

                return displayMessage(
                        backendMessage,
                        "Không tìm thấy thông báo."
                );

            case 405:

                return "Backend không hỗ trợ "
                        + "phương thức yêu cầu này.";

            case 409:

                return displayMessage(
                        backendMessage,
                        "Dữ liệu thông báo đã thay đổi. "
                                + "Vui lòng tải lại."
                );

            case 429:

                return "Bạn đang gửi quá nhiều yêu cầu. "
                        + "Vui lòng thử lại sau.";

            default:

                return displayMessage(
                        backendMessage,
                        "Không thể thực hiện yêu cầu thông báo "
                                + "(HTTP "
                                + code
                                + ")."
                );
        }
    }

    @NonNull
    private static String getFailureMessage(
            @NonNull Throwable throwable
    ) {
        if (throwable instanceof
                RetrofitClient.SessionRequestException) {

            return "Không thể xác thực hoặc làm mới "
                    + "phiên đăng nhập hiện tại. "
                    + "Vui lòng kiểm tra kết nối "
                    + "và trạng thái đăng nhập.";
        }

        if (throwable instanceof IOException) {

            return "Không thể kết nối đến Backend. "
                    + "Vui lòng kiểm tra mạng và máy chủ.";
        }

        return "Đã xảy ra lỗi khi xử lý "
                + "dữ liệu thông báo từ Backend.";
    }

    @Nullable
    private static String readBackendErrorMessage(
            @NonNull Response<?> response
    ) {
        ResponseBody errorBody =
                response.errorBody();

        if (errorBody == null) {

            return null;
        }

        try (ResponseBody body = errorBody) {

            JSONObject json =
                    new JSONObject(body.string());

            return normalizeOptional(
                    json.optString(
                            "message",
                            ""
                    )
            );

        } catch (Exception exception) {

            return null;
        }
    }

    private static void closeErrorBody(
            @NonNull Response<?> response
    ) {
        ResponseBody body =
                response.errorBody();

        if (body != null) {

            body.close();
        }
    }

    @NonNull
    private static String displayMessage(
            @Nullable String message,
            @NonNull String fallback
    ) {
        String normalized =
                normalizeOptional(message);

        if (normalized == null) {

            return fallback;
        }

        switch (normalized.toLowerCase(Locale.ROOT)) {

            case "notification not found":

                return "Không tìm thấy thông báo.";

            case "invalid notification status":
            case "status must be unread or read":

                return "Trạng thái thông báo không hợp lệ.";

            case "a valid notification id is required":

                return "Mã thông báo không hợp lệ.";

            case "user account is not available":

                return "Tài khoản hiện không khả dụng.";

            case "validation failed":

                return "Dữ liệu yêu cầu không hợp lệ.";

            case "authentication required":

                return "Vui lòng đăng nhập để tiếp tục.";

            case "access denied":

                return "Tài khoản không có quyền "
                        + "thực hiện chức năng này.";

            default:

                return normalized;
        }
    }

    public static boolean isValidNotification(
            @Nullable NotificationResponse notification
    ) {
        return notification != null
                && notification.isValid();
    }

    public static boolean isValidNotificationForUser(
            @Nullable NotificationResponse notification,
            @Nullable String userId
    ) {
        return notification != null
                && notification.isValidForUser(userId);
    }

    public static boolean isValidStatus(
            @Nullable String status
    ) {
        return STATUS_UNREAD.equals(status)
                || STATUS_READ.equals(status);
    }

    public static boolean isValidUuid(
            @Nullable String value
    ) {
        return NotificationResponse.isValidUuid(value);
    }

    @Nullable
    public static String normalizeId(
            @Nullable String value
    ) {
        String normalized =
                normalizeOptional(value);

        if (!NotificationResponse.isValidUuid(
                normalized
        )) {

            return null;
        }

        return normalized.toLowerCase(Locale.ROOT);
    }

    @Nullable
    private static String normalizeStatus(
            @Nullable String status
    ) {
        String normalized =
                normalizeOptional(status);

        if (normalized == null) {

            return null;
        }

        normalized =
                normalized.toUpperCase(Locale.ROOT);

        return STATUS_ALL.equals(normalized)
                ? null
                : normalized;
    }

    @Nullable
    private static String normalizeOptional(
            @Nullable String value
    ) {
        if (value == null
                || value.trim().isEmpty()) {

            return null;
        }

        return value.trim();
    }
}