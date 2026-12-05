package com.example.barber_shop.data.repository;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.api.UserApi;
import com.example.barber_shop.data.remote.client.RetrofitClient;
import com.example.barber_shop.data.remote.dto.request.ChangePasswordRequest;
import com.example.barber_shop.data.remote.dto.response.ApiResponse;

import org.json.JSONObject;

import java.io.IOException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;

import okhttp3.Authenticator;
import okhttp3.OkHttpClient;
import okhttp3.ResponseBody;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import retrofit2.Retrofit;

public final class AdminChangePasswordRemoteRepository {

    public static final int MIN_PASSWORD_LENGTH = 8;

    public static final int MAX_PASSWORD_LENGTH = 128;

    private static final Pattern UUID_PATTERN =
            Pattern.compile(
                    "^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-"
                            + "[0-9a-f]{4}-[0-9a-f]{12}$",
                    Pattern.CASE_INSENSITIVE
            );

    private static final String SESSION_CHANGED_MESSAGE =
            "Phiên đăng nhập đã thay đổi hoặc hết hạn. "
                    + "Vui lòng đăng nhập lại nếu cần.";

    private static final String UNKNOWN_RESULT_MESSAGE =
            "Chưa xác định được kết quả đổi mật khẩu. "
                    + "Vui lòng đăng nhập lại bằng mật khẩu mới "
                    + "để kiểm tra. Không tiếp tục gửi lại "
                    + "yêu cầu đổi mật khẩu khi chưa xác minh.";

    private AdminChangePasswordRemoteRepository() {
    }

    public interface ChangePasswordCallback {

        void onSuccess(
                @NonNull String message
        );

        void onError(
                @NonNull String message
        );

        void onUnknownResult(
                @NonNull String message
        );

        void onReauthenticationRequired(
                @NonNull String message
        );
    }

    private static final class RequestSession {

        private final SessionManager sessionManager;

        private final SessionManager.SessionSnapshot snapshot;

        private RequestSession(
                @NonNull Context context
        ) {
            sessionManager =
                    new SessionManager(
                            context.getApplicationContext()
                    );

            snapshot =
                    sessionManager.getSessionSnapshot();
        }

        private boolean isCurrent() {

            return snapshot != null
                    && snapshot.isAuthenticated()
                    && SessionManager.ROLE_ADMIN.equals(
                    snapshot.getUserRole()
            )
                    && isValidUuid(
                    snapshot.getUserId()
            )
                    && sessionManager.isAdmin()
                    && sessionManager.isCurrentSession(
                    snapshot
            );
        }

        private boolean clearExpectedSession() {

            return snapshot != null
                    && sessionManager.logoutIfCurrent(
                    snapshot
            );
        }
    }

    public static void changeMyPassword(
            @NonNull Context context,
            @NonNull ChangePasswordRequest request,
            @NonNull ChangePasswordCallback callback
    ) {
        RequestSession session =
                new RequestSession(context);

        if (!session.isCurrent()) {

            callback.onReauthenticationRequired(
                    "Bạn cần đăng nhập bằng tài khoản ADMIN "
                            + "để đổi mật khẩu."
            );

            return;
        }

        String validationError =
                validatePasswordRequest(request);

        if (validationError != null) {

            callback.onError(
                    validationError
            );

            return;
        }

        Call<ApiResponse<Void>> call;

        try {

            UserApi userApi =
                    createPasswordApi(session);

            call =
                    userApi.changeMyPassword(request);

            call.request();

        } catch (RuntimeException exception) {

            callback.onError(
                    "Không thể khởi tạo yêu cầu đổi mật khẩu."
            );

            return;
        }

        if (!session.isCurrent()) {

            call.cancel();

            callback.onReauthenticationRequired(
                    SESSION_CHANGED_MESSAGE
            );

            return;
        }

        try {

            call.enqueue(
                    new Callback<ApiResponse<Void>>() {

                        @Override
                        public void onResponse(
                                @NonNull Call<ApiResponse<Void>> call,
                                @NonNull Response<ApiResponse<Void>> response
                        ) {
                            handleResponse(
                                    session,
                                    call,
                                    response,
                                    callback
                            );
                        }

                        @Override
                        public void onFailure(
                                @NonNull Call<ApiResponse<Void>> call,
                                @NonNull Throwable throwable
                        ) {
                            handleFailure(
                                    session,
                                    call,
                                    throwable,
                                    callback
                            );
                        }
                    }
            );

        } catch (RuntimeException exception) {

            reportUnknownResult(
                    session,
                    "Không thể xác nhận kết quả "
                            + "gửi yêu cầu đổi mật khẩu.",
                    callback
            );
        }
    }

    @NonNull
    private static UserApi createPasswordApi(
            @NonNull RequestSession session
    ) {
        Retrofit baseRetrofit =
                RetrofitClient.getInstance();

        if (!(baseRetrofit.callFactory()
                instanceof OkHttpClient)) {

            throw new IllegalStateException(
                    "Cấu hình HTTP Client không hợp lệ."
            );
        }

        OkHttpClient baseClient =
                (OkHttpClient) baseRetrofit.callFactory();

        AtomicBoolean networkAttemptStarted =
                new AtomicBoolean(false);

        OkHttpClient passwordClient =
                baseClient.newBuilder()
                        .retryOnConnectionFailure(false)
                        .followRedirects(false)
                        .followSslRedirects(false)
                        .authenticator(Authenticator.NONE)
                        .proxyAuthenticator(Authenticator.NONE)
                        .addInterceptor(chain -> {

                            if (!session.isCurrent()) {

                                throw new IOException(
                                        SESSION_CHANGED_MESSAGE
                                );
                            }

                            okhttp3.Request authenticatedRequest =
                                    chain.request()
                                            .newBuilder()
                                            .header(
                                                    "Authorization",
                                                    session.snapshot
                                                            .getAuthorizationHeader()
                                            )
                                            .build();

                            return chain.proceed(
                                    authenticatedRequest
                            );
                        })
                        .addNetworkInterceptor(chain -> {

                            if (!session.isCurrent()) {

                                throw new IOException(
                                        SESSION_CHANGED_MESSAGE
                                );
                            }

                            if (!networkAttemptStarted
                                    .compareAndSet(false, true)) {

                                throw new IOException(
                                        "Không cho phép tự động "
                                                + "gửi lại yêu cầu "
                                                + "đổi mật khẩu."
                                );
                            }

                            return chain.proceed(
                                    chain.request()
                            );
                        })
                        .build();

        return baseRetrofit.newBuilder()
                .client(passwordClient)
                .build()
                .create(UserApi.class);
    }

    private static void handleResponse(
            @NonNull RequestSession session,
            @NonNull Call<ApiResponse<Void>> call,
            @NonNull Response<ApiResponse<Void>> response,
            @NonNull ChangePasswordCallback callback
    ) {
        if (call.isCanceled()) {

            closeErrorBody(response);

            reportUnknownResult(
                    session,
                    "Yêu cầu đổi mật khẩu đã bị hủy.",
                    callback
            );

            return;
        }

        if (response.isSuccessful()) {

            ApiResponse<Void> body =
                    response.body();

            if (response.code() != 200
                    || body == null
                    || !body.isSuccess()) {

                reportUnknownResult(
                        session,
                        "Backend không trả về "
                                + "kết quả đổi mật khẩu hợp lệ.",
                        callback
                );

                return;
            }

            session.clearExpectedSession();

            callback.onSuccess(
                    "Đổi mật khẩu thành công. "
                            + "Vui lòng đăng nhập lại "
                            + "bằng mật khẩu mới."
            );

            return;
        }

        int statusCode =
                response.code();

        String backendMessage =
                readBackendErrorMessage(response);

        if (!session.isCurrent()) {

            callback.onReauthenticationRequired(
                    SESSION_CHANGED_MESSAGE
            );

            return;
        }

        switch (statusCode) {

            case 400:

                callback.onError(
                        translateValidationError(
                                backendMessage
                        )
                );

                return;

            case 401:

                session.clearExpectedSession();

                callback.onReauthenticationRequired(
                        "Access Token đã hết hạn hoặc "
                                + "không còn hợp lệ. "
                                + "Vui lòng đăng nhập lại."
                );

                return;

            case 403:

                session.clearExpectedSession();

                callback.onReauthenticationRequired(
                        "Tài khoản không có quyền đổi mật khẩu "
                                + "hoặc không còn khả dụng. "
                                + "Vui lòng đăng nhập lại."
                );

                return;

            case 404:

                callback.onError(
                        "Không tìm thấy tài khoản "
                                + "hoặc chức năng đổi mật khẩu."
                );

                return;

            case 405:

                callback.onError(
                        "Backend không hỗ trợ "
                                + "phương thức yêu cầu này."
                );

                return;

            case 422:

                callback.onError(
                        "Thông tin mật khẩu không hợp lệ."
                );

                return;

            case 429:

                callback.onError(
                        getRateLimitMessage(
                                response.headers()
                                        .get("Retry-After")
                        )
                );

                return;

            default:

                reportUnknownResult(
                        session,
                        "Không thể xác nhận kết quả "
                                + "đổi mật khẩu "
                                + "(HTTP "
                                + statusCode
                                + ").",
                        callback
                );
        }
    }

    private static void handleFailure(
            @NonNull RequestSession session,
            @NonNull Call<ApiResponse<Void>> call,
            @NonNull Throwable throwable,
            @NonNull ChangePasswordCallback callback
    ) {
        if (call.isCanceled()) {

            reportUnknownResult(
                    session,
                    "Yêu cầu đổi mật khẩu đã bị hủy.",
                    callback
            );

            return;
        }

        if (!session.isCurrent()) {

            callback.onUnknownResult(
                    SESSION_CHANGED_MESSAGE
                            + "\n\n"
                            + UNKNOWN_RESULT_MESSAGE
            );

            return;
        }

        if (throwable instanceof IOException) {

            reportUnknownResult(
                    session,
                    "Kết nối đến Backend bị gián đoạn.",
                    callback
            );

            return;
        }

        reportUnknownResult(
                session,
                "Không thể xử lý kết quả "
                        + "đổi mật khẩu từ Backend.",
                callback
        );
    }

    private static void reportUnknownResult(
            @NonNull RequestSession session,
            @NonNull String message,
            @NonNull ChangePasswordCallback callback
    ) {
        session.clearExpectedSession();

        callback.onUnknownResult(
                message
                        + "\n\n"
                        + UNKNOWN_RESULT_MESSAGE
        );
    }

    @Nullable
    public static String validatePasswordRequest(
            @Nullable ChangePasswordRequest request
    ) {
        if (request == null) {

            return "Thông tin đổi mật khẩu không hợp lệ.";
        }

        String currentPassword =
                request.getCurrentPassword();

        String newPassword =
                request.getNewPassword();

        if (currentPassword == null
                || currentPassword.isEmpty()) {

            return "Vui lòng nhập mật khẩu hiện tại.";
        }

        if (newPassword == null
                || newPassword.isEmpty()) {

            return "Vui lòng nhập mật khẩu mới.";
        }

        if (!isValidNewPassword(newPassword)) {

            return "Mật khẩu mới phải từ 8 đến 128 ký tự.";
        }

        if (currentPassword.equals(newPassword)) {

            return "Mật khẩu mới phải khác "
                    + "mật khẩu hiện tại.";
        }

        return null;
    }

    @Nullable
    public static String validatePasswords(
            @Nullable String currentPassword,
            @Nullable String newPassword,
            @Nullable String confirmPassword
    ) {
        ChangePasswordRequest request =
                new ChangePasswordRequest(
                        currentPassword,
                        newPassword
                );

        String validationError =
                validatePasswordRequest(request);

        if (validationError != null) {

            return validationError;
        }

        if (confirmPassword == null
                || confirmPassword.isEmpty()) {

            return "Vui lòng xác nhận mật khẩu mới.";
        }

        if (!newPassword.equals(confirmPassword)) {

            return "Mật khẩu xác nhận không khớp.";
        }

        return null;
    }

    public static boolean isValidNewPassword(
            @Nullable String password
    ) {
        return password != null
                && password.length() >= MIN_PASSWORD_LENGTH
                && password.length() <= MAX_PASSWORD_LENGTH;
    }

    public static boolean isValidUuid(
            @Nullable String value
    ) {
        return value != null
                && UUID_PATTERN.matcher(value).matches();
    }

    @NonNull
    private static String translateValidationError(
            @Nullable String backendMessage
    ) {
        if (backendMessage == null) {

            return "Thông tin đổi mật khẩu không hợp lệ.";
        }

        switch (backendMessage) {

            case "Current password is incorrect":

                return "Mật khẩu hiện tại không chính xác.";

            case "Current password is required":

                return "Vui lòng nhập mật khẩu hiện tại.";

            case "New password must contain between 8 and 128 characters":

                return "Mật khẩu mới phải từ 8 đến 128 ký tự.";

            case "New password must be different from current password":

                return "Mật khẩu mới phải khác "
                        + "mật khẩu hiện tại.";

            case "Invalid password information":

            case "Validation failed":

                return "Thông tin đổi mật khẩu không hợp lệ.";

            default:

                return "Không thể đổi mật khẩu. "
                        + "Vui lòng kiểm tra thông tin đã nhập.";
        }
    }

    @NonNull
    private static String getRateLimitMessage(
            @Nullable String retryAfter
    ) {
        String defaultMessage =
                "Bạn đã vượt quá giới hạn "
                        + "yêu cầu đổi mật khẩu. "
                        + "Vui lòng thử lại sau.";

        if (retryAfter == null
                || retryAfter.isEmpty()) {

            return defaultMessage;
        }

        try {

            long seconds =
                    Long.parseLong(retryAfter);

            if (seconds <= 0) {

                return defaultMessage;
            }

            long minutes =
                    (seconds - 1) / 60 + 1;

            return defaultMessage
                    + "\nThời gian chờ còn khoảng "
                    + minutes
                    + " phút.";

        } catch (NumberFormatException exception) {

            return defaultMessage;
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

            String message =
                    json.optString(
                            "message",
                            ""
                    );

            return message.isEmpty()
                    ? null
                    : message;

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
}