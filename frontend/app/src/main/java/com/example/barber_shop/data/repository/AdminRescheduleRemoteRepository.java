package com.example.barber_shop.data.repository;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.api.RescheduleApi;
import com.example.barber_shop.data.remote.client.RetrofitClient;
import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.RescheduleResponse;
import com.google.gson.JsonParseException;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public final class AdminRescheduleRemoteRepository {

    public static final String STATUS_ALL = "ALL";

    public static final String STATUS_PENDING =
            RescheduleResponse.STATUS_PENDING;

    public static final String STATUS_ACCEPTED =
            RescheduleResponse.STATUS_ACCEPTED;

    public static final String STATUS_REJECTED =
            RescheduleResponse.STATUS_REJECTED;

    public static final String STATUS_CANCELLED =
            RescheduleResponse.STATUS_CANCELLED;

    private static final String SESSION_ERROR =
            "Phiên đăng nhập đã thay đổi hoặc hết hạn. "
                    + "Vui lòng đăng nhập lại.";

    public interface ResultCallback<T> {

        void onSuccess(@NonNull T data);

        void onError(@NonNull String message);
    }

    private interface RequestFactory<T> {

        Call<ApiResponse<T>> create(
                @NonNull RescheduleApi api
        );
    }

    private interface ResponseValidator<T> {

        @Nullable
        T validate(@NonNull T data);
    }

    private AdminRescheduleRemoteRepository() {
    }

    public static void getAllRequests(
            @NonNull Context context,
            @NonNull ResultCallback<List<RescheduleResponse>> callback
    ) {
        getRequests(
                context,
                null,
                callback
        );
    }

    public static void getRequests(
            @NonNull Context context,
            @Nullable String status,
            @NonNull ResultCallback<List<RescheduleResponse>> callback
    ) {
        String normalizedStatus =
                normalizeStatus(status);

        if (normalizedStatus != null
                && !isValidStatus(normalizedStatus)) {

            callback.onError(
                    "Trạng thái đề xuất đổi lịch không hợp lệ."
            );

            return;
        }

        executeRequest(
                context,
                api -> api.getAdminRescheduleRequests(
                        normalizedStatus
                ),
                requests -> validateRequestList(
                        requests,
                        normalizedStatus
                ),
                callback
        );
    }

    public static void getRequestById(
            @NonNull Context context,
            @NonNull String requestId,
            @NonNull ResultCallback<RescheduleResponse> callback
    ) {
        String normalizedId =
                normalizeOptional(requestId);

        if (!RescheduleResponse.isValidUuid(
                normalizedId
        )) {

            callback.onError(
                    "Mã đề xuất đổi lịch không hợp lệ."
            );

            return;
        }

        executeRequest(
                context,
                api -> api.getAdminRescheduleRequestById(
                        normalizedId
                ),
                request -> isValidRequest(request)
                        && sameId(
                        normalizedId,
                        request.getId()
                )
                        ? request
                        : null,
                callback
        );
    }

    private static <T> void executeRequest(
            @NonNull Context context,
            @NonNull RequestFactory<T> requestFactory,
            @NonNull ResponseValidator<T> responseValidator,
            @NonNull ResultCallback<T> callback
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

        if (!sessionManager.isCurrentSession(snapshot)) {

            callback.onError(SESSION_ERROR);

            return;
        }

        Call<ApiResponse<T>> request;

        try {

            RescheduleApi api =
                    RetrofitClient
                            .getAuthenticatedInstance(appContext)
                            .create(RescheduleApi.class);

            request =
                    requestFactory.create(api);

            request.request();

        } catch (RuntimeException exception) {

            callback.onError(
                    "Không thể khởi tạo yêu cầu "
                            + "đề xuất đổi lịch."
            );

            return;
        }

        if (!sessionManager.isCurrentSession(snapshot)) {

            request.cancel();

            callback.onError(SESSION_ERROR);

            return;
        }

        try {

            request.enqueue(
                    new Callback<ApiResponse<T>>() {

                        @Override
                        public void onResponse(
                                @NonNull Call<ApiResponse<T>> call,
                                @NonNull Response<ApiResponse<T>> response
                        ) {
                            if (!sessionManager.isCurrentSession(
                                    snapshot
                            )) {

                                closeErrorBody(response);

                                callback.onError(SESSION_ERROR);

                                return;
                            }

                            if (call.isCanceled()) {

                                closeErrorBody(response);

                                callback.onError(
                                        "Yêu cầu tải đề xuất "
                                                + "đổi lịch đã bị hủy."
                                );

                                return;
                            }

                            if (!response.isSuccessful()) {

                                String message =
                                        getHttpError(response);

                                callback.onError(
                                        sessionManager.isCurrentSession(
                                                snapshot
                                        )
                                                ? message
                                                : SESSION_ERROR
                                );

                                return;
                            }

                            ApiResponse<T> body =
                                    response.body();

                            if (body == null) {

                                callback.onError(
                                        "Backend không trả về dữ liệu."
                                );

                                return;
                            }

                            if (!body.isSuccess()) {

                                callback.onError(
                                        displayMessage(
                                                body.getMessage(),
                                                "Không thể tải "
                                                        + "đề xuất đổi lịch."
                                        )
                                );

                                return;
                            }

                            T data =
                                    body.getData();

                            if (data == null) {

                                callback.onError(
                                        "Dữ liệu đề xuất đổi lịch "
                                                + "không tồn tại."
                                );

                                return;
                            }

                            T validatedData;

                            try {

                                validatedData =
                                        responseValidator.validate(data);

                            } catch (RuntimeException exception) {

                                validatedData = null;
                            }

                            if (validatedData == null) {

                                callback.onError(
                                        "Dữ liệu đề xuất đổi lịch "
                                                + "không hợp lệ hoặc "
                                                + "không khớp yêu cầu."
                                );

                                return;
                            }

                            if (!sessionManager.isCurrentSession(
                                    snapshot
                            )) {

                                callback.onError(SESSION_ERROR);

                                return;
                            }

                            callback.onSuccess(validatedData);
                        }

                        @Override
                        public void onFailure(
                                @NonNull Call<ApiResponse<T>> call,
                                @NonNull Throwable throwable
                        ) {
                            if (!sessionManager.isCurrentSession(
                                    snapshot
                            )) {

                                callback.onError(SESSION_ERROR);

                                return;
                            }

                            if (call.isCanceled()) {

                                callback.onError(
                                        "Yêu cầu tải đề xuất "
                                                + "đổi lịch đã bị hủy."
                                );

                                return;
                            }

                            if (throwable instanceof
                                    RetrofitClient.SessionRequestException) {

                                callback.onError(
                                        getSessionRequestError(
                                                (RetrofitClient
                                                        .SessionRequestException)
                                                        throwable
                                        )
                                );

                                return;
                            }

                            if (throwable instanceof JsonParseException) {

                                callback.onError(
                                        "Không thể xử lý dữ liệu "
                                                + "đề xuất đổi lịch "
                                                + "từ Backend."
                                );

                                return;
                            }

                            callback.onError(
                                    "Không thể kết nối đến Backend. "
                                            + "Vui lòng kiểm tra "
                                            + "kết nối mạng."
                            );
                        }
                    }
            );

        } catch (RuntimeException exception) {

            callback.onError(
                    "Không thể thực hiện yêu cầu "
                            + "tải đề xuất đổi lịch."
            );
        }
    }

    @Nullable
    private static List<RescheduleResponse> validateRequestList(
            @Nullable List<RescheduleResponse> requests,
            @Nullable String expectedStatus
    ) {
        if (requests == null) {

            return null;
        }

        List<RescheduleResponse> result =
                new ArrayList<>();

        Set<String> requestIds =
                new HashSet<>();

        for (RescheduleResponse request : requests) {

            if (!isValidRequest(request)) {

                return null;
            }

            String requestId =
                    request.getId()
                            .toLowerCase(Locale.ROOT);

            if (!requestIds.add(requestId)) {

                return null;
            }

            if (expectedStatus != null
                    && !expectedStatus.equals(
                    request.getStatus()
            )) {

                return null;
            }

            result.add(request);
        }

        return result;
    }

    public static boolean isValidRequest(
            @Nullable RescheduleResponse request
    ) {
        return request != null
                && request.isValid();
    }

    public static boolean isValidStatus(
            @Nullable String status
    ) {
        return RescheduleResponse.isValidStatus(status);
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

        if (!SessionManager.ROLE_ADMIN.equals(
                snapshot.getUserRole()
        )) {

            return "Tài khoản không có quyền "
                    + "giám sát đề xuất đổi lịch.";
        }

        if (!RescheduleResponse.isValidUuid(
                snapshot.getUserId()
        )) {

            return "Thông tin tài khoản Admin không hợp lệ.";
        }

        return null;
    }

    @NonNull
    private static String getSessionRequestError(
            @NonNull RetrofitClient.SessionRequestException exception
    ) {
        switch (exception.getReason()) {

            case SESSION_CHANGED:

                return SESSION_ERROR;

            case REFRESH_NETWORK_ERROR:

                return "Không thể làm mới phiên đăng nhập "
                        + "do lỗi kết nối mạng.";

            case REFRESH_RATE_LIMITED:

                return "Đã gửi quá nhiều yêu cầu xác thực. "
                        + "Vui lòng thử lại sau.";

            case REFRESH_SERVER_ERROR:

                return "Máy chủ xác thực đang gặp sự cố.";

            case REFRESH_INVALID_RESPONSE:

                return "Dữ liệu xác thực trả về không hợp lệ.";

            case REFRESH_STORAGE_ERROR:

                return "Không thể cập nhật phiên đăng nhập.";

            case REFRESH_HTTP_ERROR:

                return "Không thể làm mới phiên đăng nhập.";

            default:

                return "Không thể xác thực yêu cầu.";
        }
    }

    @NonNull
    private static String getHttpError(
            @NonNull Response<?> response
    ) {
        int statusCode =
                response.code();

        String backendMessage =
                readBackendErrorMessage(response);

        if (statusCode >= 500) {

            return "Máy chủ đang gặp sự cố. "
                    + "Vui lòng thử lại sau "
                    + "(HTTP " + statusCode + ").";
        }

        switch (statusCode) {

            case 400:
            case 422:

                return displayMessage(
                        backendMessage,
                        "Thông tin đề xuất đổi lịch không hợp lệ."
                );

            case 401:

                return "Phiên đăng nhập đã hết hạn. "
                        + "Vui lòng đăng nhập lại.";

            case 403:

                return "Tài khoản không có quyền "
                        + "giám sát đề xuất đổi lịch.";

            case 404:

                return displayMessage(
                        backendMessage,
                        "Không tìm thấy đề xuất đổi lịch."
                );

            case 405:

                return "Backend không hỗ trợ phương thức này.";

            case 409:

                return displayMessage(
                        backendMessage,
                        "Dữ liệu đề xuất đổi lịch đang có xung đột."
                );

            case 429:

                return "Bạn đang gửi quá nhiều yêu cầu. "
                        + "Vui lòng thử lại sau.";

            default:

                return displayMessage(
                        backendMessage,
                        "Không thể tải đề xuất đổi lịch "
                                + "(HTTP " + statusCode + ")."
                );
        }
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
        ResponseBody errorBody =
                response.errorBody();

        if (errorBody != null) {

            errorBody.close();
        }
    }

    @Nullable
    private static String translateBackendMessage(
            @Nullable String message
    ) {
        String normalized =
                normalizeOptional(message);

        if (normalized == null) {

            return null;
        }

        switch (normalized.toLowerCase(Locale.ROOT)) {

            case "validation failed":

                return "Thông tin yêu cầu không hợp lệ. "
                        + "Vui lòng kiểm tra lại.";

            case "reschedule request not found":

                return "Không tìm thấy đề xuất đổi lịch.";

            case "booking not found":

                return "Không tìm thấy lịch hẹn liên quan.";

            case "invalid reschedule request status":

                return "Trạng thái đề xuất đổi lịch không hợp lệ.";

            case "a valid reschedule request id is required":

                return "Mã đề xuất đổi lịch không hợp lệ.";

            case "authentication required":

                return "Vui lòng đăng nhập để tiếp tục.";

            case "access denied":

                return "Tài khoản không có quyền "
                        + "thực hiện chức năng này.";

            case "user not found":

                return "Không tìm thấy tài khoản đăng nhập.";

            default:

                return null;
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

        String translated =
                translateBackendMessage(normalized);

        return translated == null
                ? normalized
                : translated;
    }

    @Nullable
    private static String normalizeStatus(
            @Nullable String value
    ) {
        String normalized =
                normalizeOptional(value);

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

    private static boolean sameId(
            @Nullable String first,
            @Nullable String second
    ) {
        return RescheduleResponse.isValidUuid(first)
                && RescheduleResponse.isValidUuid(second)
                && first.equalsIgnoreCase(second);
    }
}