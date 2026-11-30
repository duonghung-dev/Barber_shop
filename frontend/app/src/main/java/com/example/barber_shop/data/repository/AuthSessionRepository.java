package com.example.barber_shop.data.repository;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.core.session.SessionManager.SessionSnapshot;
import com.example.barber_shop.data.remote.api.AuthApi;
import com.example.barber_shop.data.remote.client.RetrofitClient;
import com.example.barber_shop.data.remote.client.RetrofitClient.SessionRequestException;
import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.AuthMeResponse;

import java.io.IOException;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicBoolean;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public final class AuthSessionRepository {

    private static final AtomicBoolean LOGOUT_IN_PROGRESS =
            new AtomicBoolean(false);

    private static final Handler MAIN_HANDLER =
            new Handler(Looper.getMainLooper());

    public enum SessionStatus {
        ACTIVE,
        SIGNED_OUT,
        REAUTHENTICATION_REQUIRED
    }

    public enum LogoutStatus {
        REMOTE_SUCCESS,
        LOCAL_ONLY,
        ALREADY_SIGNED_OUT,
        SESSION_CHANGED,
        IN_PROGRESS
    }

    public enum SessionValidationStatus {
        VERIFIED,
        SIGNED_OUT,
        REAUTHENTICATION_REQUIRED,
        ACCOUNT_INACTIVE,
        SESSION_CHANGED,
        NETWORK_ERROR,
        RATE_LIMITED,
        SERVER_ERROR,
        INVALID_RESPONSE,
        STORAGE_ERROR,
        ERROR
    }

    public interface LogoutCallback {
        void onComplete(@NonNull LogoutResult result);
    }

    public interface SessionValidationCallback {
        void onComplete(@NonNull SessionValidationResult result);
    }

    public static final class LogoutResult {

        private final LogoutStatus status;
        private final String message;

        private LogoutResult(
                @NonNull LogoutStatus status,
                @NonNull String message
        ) {
            this.status = status;
            this.message = message;
        }

        @NonNull
        public LogoutStatus getStatus() {
            return status;
        }

        @NonNull
        public String getMessage() {
            return message;
        }

        public boolean isSignedOut() {
            return status == LogoutStatus.REMOTE_SUCCESS
                    || status == LogoutStatus.LOCAL_ONLY
                    || status == LogoutStatus.ALREADY_SIGNED_OUT;
        }

        public boolean isServerRevoked() {
            return status == LogoutStatus.REMOTE_SUCCESS;
        }
    }

    public static final class SessionValidationResult {

        private final SessionValidationStatus status;
        private final String message;
        private final AuthMeResponse user;
        private final String sessionGeneration;

        private SessionValidationResult(
                @NonNull SessionValidationStatus status,
                @NonNull String message,
                @Nullable AuthMeResponse user,
                @Nullable String sessionGeneration
        ) {
            this.status = status;
            this.message = message;
            this.user = user;
            this.sessionGeneration = sessionGeneration;
        }

        @NonNull
        public SessionValidationStatus getStatus() {
            return status;
        }

        @NonNull
        public String getMessage() {
            return message;
        }

        @Nullable
        public AuthMeResponse getUser() {
            return user;
        }

        @Nullable
        public String getSessionGeneration() {
            return sessionGeneration;
        }

        public boolean isVerified() {
            return status == SessionValidationStatus.VERIFIED
                    && user != null
                    && sessionGeneration != null;
        }

        public boolean requiresReauthentication() {
            return status == SessionValidationStatus.SIGNED_OUT
                    || status == SessionValidationStatus.REAUTHENTICATION_REQUIRED
                    || status == SessionValidationStatus.ACCOUNT_INACTIVE;
        }

        public boolean isRetryable() {
            return status == SessionValidationStatus.NETWORK_ERROR
                    || status == SessionValidationStatus.RATE_LIMITED
                    || status == SessionValidationStatus.SERVER_ERROR
                    || status == SessionValidationStatus.INVALID_RESPONSE
                    || status == SessionValidationStatus.STORAGE_ERROR
                    || status == SessionValidationStatus.ERROR;
        }
    }

    private AuthSessionRepository() {
    }

    @NonNull
    public static SessionStatus getSessionStatus(
            @NonNull Context context
    ) {
        SessionManager sessionManager =
                new SessionManager(
                        context.getApplicationContext()
                );

        SessionSnapshot snapshot =
                sessionManager.getSessionSnapshot();

        if (snapshot == null) {
            return SessionStatus.SIGNED_OUT;
        }

        if (isBlank(snapshot.getUserId())
                || !hasSupportedRole(snapshot.getUserRole())
                || !snapshot.isAuthenticated()) {

            return SessionStatus.REAUTHENTICATION_REQUIRED;
        }

        return SessionStatus.ACTIVE;
    }

    public static boolean requiresReauthentication(
            @NonNull Context context,
            int httpStatusCode
    ) {
        if (httpStatusCode == 401) {
            return true;
        }

        return getSessionStatus(context)
                == SessionStatus.REAUTHENTICATION_REQUIRED;
    }

    @Nullable
    public static Call<ApiResponse<AuthMeResponse>> validateSession(
            @NonNull Context context,
            @NonNull SessionValidationCallback callback
    ) {
        Context appContext = context.getApplicationContext();

        SessionManager sessionManager =
                new SessionManager(appContext);

        SessionSnapshot snapshot =
                sessionManager.getSessionSnapshot();

        if (snapshot == null) {

            runOnMainThread(() -> {

                if (sessionManager.isLoggedIn()) {
                    callback.onComplete(
                            sessionChangedResult()
                    );
                    return;
                }

                callback.onComplete(
                        validationResult(
                                SessionValidationStatus.SIGNED_OUT,
                                "Bạn chưa đăng nhập."
                        )
                );
            });

            return null;
        }

        if (!snapshot.isAuthenticated()
                || isBlank(snapshot.getUserId())
                || !hasSupportedRole(snapshot.getUserRole())) {

            runOnMainThread(() ->
                    invalidateSession(
                            sessionManager,
                            snapshot,
                            SessionValidationStatus.REAUTHENTICATION_REQUIRED,
                            "Phiên đăng nhập đã hết hạn hoặc không hợp lệ. Vui lòng đăng nhập lại.",
                            callback
                    )
            );

            return null;
        }

        try {
            AuthApi authApi = RetrofitClient
                    .getAuthenticatedInstance(appContext)
                    .create(AuthApi.class);

            Call<ApiResponse<AuthMeResponse>> call =
                    authApi.getCurrentUser();

            call.enqueue(
                    new Callback<ApiResponse<AuthMeResponse>>() {

                        @Override
                        public void onResponse(
                                @NonNull Call<ApiResponse<AuthMeResponse>> call,
                                @NonNull Response<ApiResponse<AuthMeResponse>> response
                        ) {
                            runOnMainThread(() -> {

                                if (call.isCanceled()) {
                                    closeErrorBody(response);
                                    return;
                                }

                                handleValidationResponse(
                                        sessionManager,
                                        snapshot,
                                        response,
                                        callback
                                );
                            });
                        }

                        @Override
                        public void onFailure(
                                @NonNull Call<ApiResponse<AuthMeResponse>> call,
                                @NonNull Throwable throwable
                        ) {
                            runOnMainThread(() -> {

                                if (call.isCanceled()) {
                                    return;
                                }

                                handleValidationFailure(
                                        sessionManager,
                                        snapshot,
                                        throwable,
                                        callback
                                );
                            });
                        }
                    }
            );

            return call;

        } catch (RuntimeException exception) {

            runOnMainThread(() ->
                    handleValidationFailure(
                            sessionManager,
                            snapshot,
                            exception,
                            callback
                    )
            );

            return null;
        }
    }

    private static void handleValidationResponse(
            @NonNull SessionManager sessionManager,
            @NonNull SessionSnapshot snapshot,
            @NonNull Response<ApiResponse<AuthMeResponse>> response,
            @NonNull SessionValidationCallback callback
    ) {
        closeErrorBody(response);

        if (!sessionManager.isCurrentSession(snapshot)) {
            callback.onComplete(
                    sessionChangedResult()
            );
            return;
        }

        if (!response.isSuccessful()) {

            handleValidationHttpError(
                    sessionManager,
                    snapshot,
                    response.code(),
                    callback
            );

            return;
        }

        ApiResponse<AuthMeResponse> body =
                response.body();

        if (body == null
                || !body.isSuccess()
                || body.getData() == null) {

            callback.onComplete(
                    validationResult(
                            SessionValidationStatus.INVALID_RESPONSE,
                            "Backend trả về thông tin xác minh phiên không hợp lệ."
                    )
            );

            return;
        }

        AuthMeResponse user = body.getData();

        if (!user.isValid()) {

            callback.onComplete(
                    validationResult(
                            SessionValidationStatus.INVALID_RESPONSE,
                            "Thông tin tài khoản từ Backend không đầy đủ hoặc không hợp lệ."
                    )
            );

            return;
        }

        if (!snapshot.getUserId().equals(user.getId())
                || !snapshot.getUserRole().equals(user.getRole())) {

            invalidateSession(
                    sessionManager,
                    snapshot,
                    SessionValidationStatus.REAUTHENTICATION_REQUIRED,
                    "Thông tin tài khoản hoặc phân quyền đã thay đổi. Vui lòng đăng nhập lại.",
                    callback
            );

            return;
        }

        boolean updated;

        try {
            updated = sessionManager.updateIdentityIfCurrent(
                    snapshot,
                    user.getId(),
                    user.getFullName(),
                    user.getEmail(),
                    user.getRole()
            );

        } catch (RuntimeException exception) {

            if (!sessionManager.isCurrentSession(snapshot)) {

                callback.onComplete(
                        sessionChangedResult()
                );

                return;
            }

            callback.onComplete(
                    validationResult(
                            SessionValidationStatus.STORAGE_ERROR,
                            "Không thể đồng bộ thông tin tài khoản trên thiết bị."
                    )
            );

            return;
        }

        if (!updated) {

            if (!sessionManager.isCurrentSession(snapshot)) {

                callback.onComplete(
                        sessionChangedResult()
                );

                return;
            }

            callback.onComplete(
                    validationResult(
                            SessionValidationStatus.STORAGE_ERROR,
                            "Không thể cập nhật thông tin phiên đăng nhập."
                    )
            );

            return;
        }

        if (!sessionManager.isCurrentSession(snapshot)) {

            callback.onComplete(
                    sessionChangedResult()
            );

            return;
        }

        if (!sessionManager.hasAuthenticatedSession()) {

            invalidateSession(
                    sessionManager,
                    snapshot,
                    SessionValidationStatus.REAUTHENTICATION_REQUIRED,
                    "Phiên đăng nhập không còn hợp lệ. Vui lòng đăng nhập lại.",
                    callback
            );

            return;
        }

        callback.onComplete(
                new SessionValidationResult(
                        SessionValidationStatus.VERIFIED,
                        "Xác minh phiên đăng nhập thành công.",
                        user,
                        snapshot.getGeneration()
                )
        );
    }

    private static void handleValidationHttpError(
            @NonNull SessionManager sessionManager,
            @NonNull SessionSnapshot snapshot,
            int statusCode,
            @NonNull SessionValidationCallback callback
    ) {
        if (!sessionManager.isCurrentSession(snapshot)) {

            callback.onComplete(
                    sessionChangedResult()
            );

            return;
        }

        if (statusCode == 401) {

            invalidateSession(
                    sessionManager,
                    snapshot,
                    SessionValidationStatus.REAUTHENTICATION_REQUIRED,
                    "Phiên đăng nhập đã hết hạn hoặc bị thu hồi. Vui lòng đăng nhập lại.",
                    callback
            );

            return;
        }

        if (statusCode == 403) {

            invalidateSession(
                    sessionManager,
                    snapshot,
                    SessionValidationStatus.ACCOUNT_INACTIVE,
                    "Tài khoản không còn hoạt động. Vui lòng liên hệ quản trị viên để được hỗ trợ.",
                    callback
            );

            return;
        }

        if (statusCode == 429) {

            callback.onComplete(
                    validationResult(
                            SessionValidationStatus.RATE_LIMITED,
                            "Bạn đã gửi quá nhiều yêu cầu xác minh phiên. Vui lòng thử lại sau."
                    )
            );

            return;
        }

        if (statusCode >= 500) {

            callback.onComplete(
                    validationResult(
                            SessionValidationStatus.SERVER_ERROR,
                            "Máy chủ đang gặp sự cố. Vui lòng thử lại sau."
                    )
            );

            return;
        }

        callback.onComplete(
                validationResult(
                        SessionValidationStatus.ERROR,
                        "Không thể xác minh phiên đăng nhập. Mã lỗi HTTP: "
                                + statusCode
                )
        );
    }

    private static void handleValidationFailure(
            @NonNull SessionManager sessionManager,
            @NonNull SessionSnapshot snapshot,
            @NonNull Throwable throwable,
            @NonNull SessionValidationCallback callback
    ) {
        if (!sessionManager.isCurrentSession(snapshot)) {

            callback.onComplete(
                    sessionChangedResult()
            );

            return;
        }

        if (throwable instanceof SessionRequestException) {

            SessionRequestException exception =
                    (SessionRequestException) throwable;

            switch (exception.getReason()) {

                case SESSION_CHANGED:

                    callback.onComplete(
                            sessionChangedResult()
                    );

                    return;

                case REFRESH_NETWORK_ERROR:

                    callback.onComplete(
                            validationResult(
                                    SessionValidationStatus.NETWORK_ERROR,
                                    "Không thể kết nối Backend để làm mới phiên đăng nhập. Vui lòng kiểm tra mạng."
                            )
                    );

                    return;

                case REFRESH_RATE_LIMITED:

                    callback.onComplete(
                            validationResult(
                                    SessionValidationStatus.RATE_LIMITED,
                                    "Bạn đã gửi quá nhiều yêu cầu làm mới phiên. Vui lòng thử lại sau."
                            )
                    );

                    return;

                case REFRESH_SERVER_ERROR:

                    callback.onComplete(
                            validationResult(
                                    SessionValidationStatus.SERVER_ERROR,
                                    "Máy chủ đang gặp sự cố khi làm mới phiên đăng nhập."
                            )
                    );

                    return;

                case REFRESH_INVALID_RESPONSE:

                    callback.onComplete(
                            validationResult(
                                    SessionValidationStatus.INVALID_RESPONSE,
                                    "Backend trả về dữ liệu làm mới phiên không hợp lệ."
                            )
                    );

                    return;

                case REFRESH_STORAGE_ERROR:

                    callback.onComplete(
                            validationResult(
                                    SessionValidationStatus.STORAGE_ERROR,
                                    "Không thể lưu thông tin phiên đăng nhập mới trên thiết bị."
                            )
                    );

                    return;

                case REFRESH_HTTP_ERROR:

                    callback.onComplete(
                            validationResult(
                                    SessionValidationStatus.ERROR,
                                    "Không thể làm mới phiên đăng nhập. Mã lỗi HTTP: "
                                            + exception.getHttpStatusCode()
                            )
                    );

                    return;
            }
        }

        if (throwable instanceof IOException) {

            callback.onComplete(
                    validationResult(
                            SessionValidationStatus.NETWORK_ERROR,
                            "Không thể kết nối Backend. Vui lòng kiểm tra kết nối mạng và thử lại."
                    )
            );

            return;
        }

        callback.onComplete(
                validationResult(
                        SessionValidationStatus.ERROR,
                        "Đã xảy ra lỗi khi xác minh phiên đăng nhập."
                )
        );
    }

    private static void invalidateSession(
            @NonNull SessionManager sessionManager,
            @NonNull SessionSnapshot snapshot,
            @NonNull SessionValidationStatus status,
            @NonNull String message,
            @NonNull SessionValidationCallback callback
    ) {
        boolean cleared =
                sessionManager.logoutIfCurrent(snapshot);

        if (!cleared || sessionManager.isLoggedIn()) {

            callback.onComplete(
                    sessionChangedResult()
            );

            return;
        }

        callback.onComplete(
                validationResult(
                        status,
                        message
                )
        );
    }

    public static void logout(
            @NonNull Context context,
            @NonNull LogoutCallback callback
    ) {
        if (!LOGOUT_IN_PROGRESS.compareAndSet(false, true)) {

            dispatchResult(
                    callback,
                    new LogoutResult(
                            LogoutStatus.IN_PROGRESS,
                            "Yêu cầu đăng xuất đang được xử lý."
                    )
            );

            return;
        }

        SessionManager sessionManager =
                new SessionManager(
                        context.getApplicationContext()
                );

        SessionSnapshot snapshot =
                sessionManager.getSessionSnapshot();

        if (snapshot == null) {

            completeLogout(
                    sessionManager,
                    new LogoutResult(
                            LogoutStatus.ALREADY_SIGNED_OUT,
                            "Tài khoản hiện chưa đăng nhập."
                    ),
                    callback
            );

            return;
        }

        String refreshToken =
                snapshot.getRefreshToken();

        boolean cleared =
                sessionManager.logoutIfCurrent(snapshot);

        if (!cleared) {

            completeLogout(
                    sessionManager,
                    new LogoutResult(
                            LogoutStatus.SESSION_CHANGED,
                            "Phiên đăng nhập đã thay đổi. Vui lòng thử đăng xuất lại."
                    ),
                    callback
            );

            return;
        }

        if (isBlank(refreshToken)) {

            completeLogout(
                    sessionManager,
                    new LogoutResult(
                            LogoutStatus.LOCAL_ONLY,
                            "Đã đăng xuất khỏi thiết bị. Không có Refresh Token để thu hồi phiên trên máy chủ."
                    ),
                    callback
            );

            return;
        }

        try {
            AuthApi authApi = RetrofitClient
                    .getInstance()
                    .create(AuthApi.class);

            authApi.logout(
                    Collections.singletonMap(
                            "refreshToken",
                            refreshToken
                    )
            ).enqueue(
                    new Callback<ApiResponse<Void>>() {

                        @Override
                        public void onResponse(
                                @NonNull Call<ApiResponse<Void>> call,
                                @NonNull Response<ApiResponse<Void>> response
                        ) {
                            closeErrorBody(response);

                            ApiResponse<Void> body =
                                    response.body();

                            boolean serverRevoked =
                                    response.isSuccessful()
                                            && body != null
                                            && body.isSuccess();

                            completeRemoteLogout(
                                    sessionManager,
                                    serverRevoked,
                                    callback
                            );
                        }

                        @Override
                        public void onFailure(
                                @NonNull Call<ApiResponse<Void>> call,
                                @NonNull Throwable throwable
                        ) {
                            completeRemoteLogout(
                                    sessionManager,
                                    false,
                                    callback
                            );
                        }
                    }
            );

        } catch (RuntimeException exception) {

            completeRemoteLogout(
                    sessionManager,
                    false,
                    callback
            );
        }
    }

    private static void completeRemoteLogout(
            @NonNull SessionManager sessionManager,
            boolean serverRevoked,
            @NonNull LogoutCallback callback
    ) {
        LogoutResult result;

        if (serverRevoked) {

            result = new LogoutResult(
                    LogoutStatus.REMOTE_SUCCESS,
                    "Đã đăng xuất và Backend đã tiếp nhận yêu cầu thu hồi Refresh Token."
            );

        } else {

            result = new LogoutResult(
                    LogoutStatus.LOCAL_ONLY,
                    "Đã đăng xuất khỏi thiết bị, nhưng chưa xác nhận được việc thu hồi phiên trên máy chủ."
            );
        }

        completeLogout(
                sessionManager,
                result,
                callback
        );
    }

    private static void completeLogout(
            @NonNull SessionManager sessionManager,
            @NonNull LogoutResult result,
            @NonNull LogoutCallback callback
    ) {
        runOnMainThread(() -> {

            if (sessionManager.isLoggedIn()) {

                finishLogout(
                        callback,
                        new LogoutResult(
                                LogoutStatus.SESSION_CHANGED,
                                "Phiên đăng nhập đã thay đổi. Kết quả đăng xuất cũ không ảnh hưởng đến phiên hiện tại."
                        )
                );

                return;
            }

            finishLogout(
                    callback,
                    result
            );
        });
    }

    private static void finishLogout(
            @NonNull LogoutCallback callback,
            @NonNull LogoutResult result
    ) {
        LOGOUT_IN_PROGRESS.set(false);

        dispatchResult(
                callback,
                result
        );
    }

    private static void dispatchResult(
            @NonNull LogoutCallback callback,
            @NonNull LogoutResult result
    ) {
        runOnMainThread(() ->
                callback.onComplete(result)
        );
    }

    @NonNull
    private static SessionValidationResult validationResult(
            @NonNull SessionValidationStatus status,
            @NonNull String message
    ) {
        return new SessionValidationResult(
                status,
                message,
                null,
                null
        );
    }

    @NonNull
    private static SessionValidationResult sessionChangedResult() {
        return validationResult(
                SessionValidationStatus.SESSION_CHANGED,
                "Phiên đăng nhập đã thay đổi. Vui lòng kiểm tra lại phiên hiện tại."
        );
    }

    private static void runOnMainThread(
            @NonNull Runnable runnable
    ) {
        if (Looper.myLooper() == Looper.getMainLooper()) {

            runnable.run();

        } else {

            MAIN_HANDLER.post(runnable);
        }
    }

    private static void closeErrorBody(
            @NonNull Response<?> response
    ) {
        if (response.errorBody() != null) {
            response.errorBody().close();
        }
    }

    private static boolean hasSupportedRole(
            @Nullable String role
    ) {
        return SessionManager.ROLE_CUSTOMER.equals(role)
                || SessionManager.ROLE_BARBER.equals(role)
                || SessionManager.ROLE_ADMIN.equals(role);
    }

    private static boolean isBlank(
            @Nullable String value
    ) {
        return value == null
                || value.trim().isEmpty();
    }
}