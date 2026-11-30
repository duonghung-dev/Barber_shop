package com.example.barber_shop.data.repository;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.model.User;
import com.example.barber_shop.data.remote.api.UserApi;
import com.example.barber_shop.data.remote.client.RetrofitClient;
import com.example.barber_shop.data.remote.dto.request.ChangePasswordRequest;
import com.example.barber_shop.data.remote.dto.request.UpdateProfileRequest;
import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.UserProfileResponse;

import org.json.JSONObject;

import java.io.IOException;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public final class UserRemoteRepository {

    private static final String SESSION_CHANGED_MESSAGE =
            "Phiên đăng nhập đã thay đổi. Vui lòng đăng nhập lại.";

    private UserRemoteRepository() {
    }

    public interface UserCallback {

        void onSuccess(@NonNull User user);

        void onError(@NonNull String message);
    }

    public interface ChangePasswordCallback {

        void onSuccess(@NonNull String message);

        void onError(@NonNull String message);
    }

    private interface RequestFactory<T> {

        Call<ApiResponse<T>> create(
                @NonNull UserApi api
        );
    }

    private interface ResultHandler<T> {

        void onSuccess(
                @NonNull ApiResponse<T> response,
                @NonNull SessionManager sessionManager,
                @NonNull SessionManager.SessionSnapshot expectedSession
        );

        void onError(@NonNull String message);
    }

    public static void getMyProfile(
            @NonNull Context context,
            @NonNull UserCallback callback
    ) {
        executeRequest(
                context,
                UserApi::getMyProfile,
                true,
                "Không thể khởi tạo yêu cầu tải thông tin cá nhân.",
                createProfileResultHandler(callback)
        );
    }

    public static void updateMyProfile(
            @NonNull Context context,
            @NonNull UpdateProfileRequest request,
            @NonNull UserCallback callback
    ) {
        if (!request.hasChanges()) {
            callback.onError(
                    "Vui lòng nhập thông tin cần cập nhật."
            );
            return;
        }

        String validationError =
                validateProfileRequest(request);

        if (validationError != null) {
            callback.onError(validationError);
            return;
        }

        executeRequest(
                context,
                api -> api.updateMyProfile(request),
                true,
                "Không thể khởi tạo yêu cầu cập nhật thông tin cá nhân.",
                createProfileResultHandler(callback)
        );
    }

    public static void changeMyPassword(
            @NonNull Context context,
            @NonNull ChangePasswordRequest request,
            @NonNull ChangePasswordCallback callback
    ) {
        String validationError =
                validatePasswordRequest(request);

        if (validationError != null) {
            callback.onError(validationError);
            return;
        }

        executeRequest(
                context,
                api -> api.changeMyPassword(request),
                false,
                "Không thể khởi tạo yêu cầu đổi mật khẩu.",
                new ResultHandler<Void>() {

                    @Override
                    public void onSuccess(
                            @NonNull ApiResponse<Void> response,
                            @NonNull SessionManager sessionManager,
                            @NonNull SessionManager.SessionSnapshot expectedSession
                    ) {
                        if (!isSameSession(
                                sessionManager,
                                expectedSession
                        )) {
                            callback.onError(
                                    SESSION_CHANGED_MESSAGE
                            );
                            return;
                        }

                        callback.onSuccess(
                                "Đổi mật khẩu thành công."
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
    }

    @NonNull
    private static ResultHandler<UserProfileResponse>
    createProfileResultHandler(
            @NonNull UserCallback callback
    ) {
        return new ResultHandler<UserProfileResponse>() {

            @Override
            public void onSuccess(
                    @NonNull ApiResponse<UserProfileResponse> response,
                    @NonNull SessionManager sessionManager,
                    @NonNull SessionManager.SessionSnapshot expectedSession
            ) {
                if (!isSameSession(
                        sessionManager,
                        expectedSession
                )) {
                    callback.onError(
                            SESSION_CHANGED_MESSAGE
                    );
                    return;
                }

                UserProfileResponse data =
                        response.getData();

                if (data == null) {
                    callback.onError(
                            "Backend không trả về thông tin người dùng."
                    );
                    return;
                }

                User user;

                try {
                    user = data.toUser();

                } catch (RuntimeException exception) {
                    callback.onError(
                            "Dữ liệu thông tin cá nhân từ Backend không hợp lệ."
                    );
                    return;
                }

                if (!expectedSession.getUserId().equals(
                        user.getUserId()
                )) {
                    callback.onError(
                            "Thông tin người dùng không thuộc tài khoản hiện tại."
                    );
                    return;
                }

                if (!expectedSession.getUserRole().equals(
                        user.getRole()
                )) {
                    callback.onError(
                            "Phân quyền tài khoản không còn phù hợp với phiên đăng nhập."
                    );
                    return;
                }

                if (!user.isActive()) {
                    callback.onError(
                            "Tài khoản hiện không hoạt động."
                    );
                    return;
                }

                if (!syncSessionProfile(
                        sessionManager,
                        user,
                        expectedSession
                )) {
                    callback.onError(
                            isSameSession(
                                    sessionManager,
                                    expectedSession
                            )
                                    ? "Không thể đồng bộ thông tin với phiên đăng nhập hiện tại."
                                    : SESSION_CHANGED_MESSAGE
                    );
                    return;
                }

                if (!isSameSession(
                        sessionManager,
                        expectedSession
                )) {
                    callback.onError(
                            SESSION_CHANGED_MESSAGE
                    );
                    return;
                }

                callback.onSuccess(user);
            }

            @Override
            public void onError(
                    @NonNull String message
            ) {
                callback.onError(message);
            }
        };
    }

    private static boolean syncSessionProfile(
            @NonNull SessionManager sessionManager,
            @NonNull User user,
            @NonNull SessionManager.SessionSnapshot expectedSession
    ) {
        if (!isSameSession(
                sessionManager,
                expectedSession
        )) {
            return false;
        }

        if (!expectedSession.getUserId().equals(
                user.getUserId()
        )) {
            return false;
        }

        if (!expectedSession.getUserRole().equals(
                user.getRole()
        )) {
            return false;
        }

        return sessionManager.updateIdentityIfCurrent(
                expectedSession,
                user.getUserId(),
                user.getFullName(),
                user.getEmail(),
                user.getRole()
        );
    }

    @Nullable
    private static String validateProfileRequest(
            @NonNull UpdateProfileRequest request
    ) {
        String fullName =
                request.getFullName();

        if (fullName != null) {
            String normalizedName =
                    fullName.trim();

            if (normalizedName.length() < 2
                    || normalizedName.length() > 100) {
                return "Họ và tên phải từ 2 đến 100 ký tự.";
            }

            if (fullName.indexOf('\0') >= 0) {
                return "Họ và tên chứa ký tự không hợp lệ.";
            }
        }

        String phoneNumber =
                request.getPhoneNumber();

        if (phoneNumber != null
                && phoneNumber.indexOf('\0') >= 0) {
            return "Số điện thoại chứa ký tự không hợp lệ.";
        }

        String birthDate =
                request.getBirthDate();

        if (birthDate != null
                && !birthDate.isEmpty()
                && !birthDate.matches(
                "\\d{4}-\\d{2}-\\d{2}"
        )) {
            return "Ngày sinh phải có định dạng YYYY-MM-DD.";
        }

        String address =
                request.getAddress();

        if (address != null) {
            if (address.trim().length() > 255) {
                return "Địa chỉ không được vượt quá 255 ký tự.";
            }

            if (address.indexOf('\0') >= 0) {
                return "Địa chỉ chứa ký tự không hợp lệ.";
            }
        }

        return null;
    }

    @Nullable
    private static String validatePasswordRequest(
            @NonNull ChangePasswordRequest request
    ) {
        String currentPassword =
                request.getCurrentPassword();

        String newPassword =
                request.getNewPassword();

        if (currentPassword == null
                || currentPassword.isEmpty()) {
            return "Vui lòng nhập mật khẩu hiện tại.";
        }

        if (newPassword == null
                || newPassword.length() < 8
                || newPassword.length() > 128) {
            return "Mật khẩu mới phải từ 8 đến 128 ký tự.";
        }

        if (currentPassword.equals(newPassword)) {
            return "Mật khẩu mới phải khác mật khẩu hiện tại.";
        }

        return null;
    }

    @NonNull
    private static UserApi getUserApi(
            @NonNull Context context
    ) {
        return RetrofitClient
                .getAuthenticatedInstance(
                        context.getApplicationContext()
                )
                .create(UserApi.class);
    }

    private static <T> void executeRequest(
            @NonNull Context context,
            @NonNull RequestFactory<T> requestFactory,
            boolean requireData,
            @NonNull String initializationError,
            @NonNull ResultHandler<T> handler
    ) {
        Context appContext =
                context.getApplicationContext();

        SessionManager sessionManager =
                new SessionManager(appContext);

        SessionManager.SessionSnapshot expectedSession =
                sessionManager.getSessionSnapshot();

        String sessionError =
                getSessionError(expectedSession);

        if (sessionError != null) {
            handler.onError(sessionError);
            return;
        }

        if (!isSameSession(
                sessionManager,
                expectedSession
        )) {
            handler.onError(
                    SESSION_CHANGED_MESSAGE
            );
            return;
        }

        Call<ApiResponse<T>> request;

        try {
            UserApi api =
                    getUserApi(appContext);

            request =
                    requestFactory.create(api);

            request.request();

        } catch (RuntimeException exception) {
            handler.onError(
                    isSameSession(
                            sessionManager,
                            expectedSession
                    )
                            ? initializationError
                            : SESSION_CHANGED_MESSAGE
            );
            return;
        }

        if (!isSameSession(
                sessionManager,
                expectedSession
        )) {
            request.cancel();

            handler.onError(
                    SESSION_CHANGED_MESSAGE
            );
            return;
        }

        request.enqueue(
                new Callback<ApiResponse<T>>() {

                    @Override
                    public void onResponse(
                            @NonNull Call<ApiResponse<T>> call,
                            @NonNull Response<ApiResponse<T>> response
                    ) {
                        if (!isSameSession(
                                sessionManager,
                                expectedSession
                        )) {
                            closeErrorBody(response);

                            handler.onError(
                                    SESSION_CHANGED_MESSAGE
                            );
                            return;
                        }

                        if (!response.isSuccessful()) {
                            String message =
                                    getHttpError(response);

                            closeErrorBody(response);

                            handler.onError(
                                    isSameSession(
                                            sessionManager,
                                            expectedSession
                                    )
                                            ? message
                                            : SESSION_CHANGED_MESSAGE
                            );
                            return;
                        }

                        ApiResponse<T> body =
                                response.body();

                        if (body == null) {
                            handler.onError(
                                    "Backend không trả về dữ liệu hợp lệ."
                            );
                            return;
                        }

                        if (!body.isSuccess()) {
                            String message =
                                    body.getMessage();

                            handler.onError(
                                    isBlank(message)
                                            ? "Yêu cầu không thành công."
                                            : translateBackendMessage(
                                            message
                                    )
                            );
                            return;
                        }

                        if (requireData
                                && body.getData() == null) {
                            handler.onError(
                                    "Dữ liệu người dùng từ Backend không hợp lệ."
                            );
                            return;
                        }

                        if (!isSameSession(
                                sessionManager,
                                expectedSession
                        )) {
                            handler.onError(
                                    SESSION_CHANGED_MESSAGE
                            );
                            return;
                        }

                        handler.onSuccess(
                                body,
                                sessionManager,
                                expectedSession
                        );
                    }

                    @Override
                    public void onFailure(
                            @NonNull Call<ApiResponse<T>> call,
                            @NonNull Throwable throwable
                    ) {
                        if (!isSameSession(
                                sessionManager,
                                expectedSession
                        )) {
                            handler.onError(
                                    SESSION_CHANGED_MESSAGE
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
                                getNetworkErrorMessage(
                                        throwable
                                )
                        );
                    }
                }
        );
    }

    @Nullable
    private static String getSessionError(
            @Nullable SessionManager.SessionSnapshot snapshot
    ) {
        if (snapshot == null) {
            return "Vui lòng đăng nhập để tiếp tục.";
        }

        if (isBlank(snapshot.getUserId())) {
            return "Không tìm thấy thông tin người dùng.";
        }

        if (!User.isValidRole(
                snapshot.getUserRole()
        )) {
            return "Tài khoản không có quyền thực hiện chức năng này.";
        }

        if (!snapshot.isAuthenticated()) {
            return "Phiên đăng nhập không còn hợp lệ. "
                    + "Vui lòng đăng nhập lại.";
        }

        return null;
    }

    private static boolean isSameSession(
            @NonNull SessionManager sessionManager,
            @Nullable SessionManager.SessionSnapshot expectedSession
    ) {
        if (expectedSession == null) {
            return false;
        }

        SessionManager.SessionSnapshot currentSession =
                sessionManager.getSessionSnapshot();

        return currentSession != null
                && currentSession.isAuthenticated()
                && User.isValidRole(
                currentSession.getUserRole()
        )
                && sessionManager.isCurrentSession(
                expectedSession
        );
    }

    @NonNull
    private static String getHttpError(
            @NonNull Response<?> response
    ) {
        int statusCode =
                response.code();

        if (statusCode == 401) {
            return "Phiên đăng nhập đã hết hạn hoặc "
                    + "không còn hợp lệ. Vui lòng đăng nhập lại.";
        }

        if (statusCode == 429) {
            return "Bạn đã gửi quá nhiều yêu cầu. "
                    + "Vui lòng thử lại sau.";
        }

        if (statusCode >= 500) {
            return "Máy chủ đang gặp sự cố. "
                    + "Vui lòng thử lại sau.";
        }

        String backendMessage =
                getBackendErrorMessage(response);

        if (!isBlank(backendMessage)) {
            return translateBackendMessage(
                    backendMessage
            );
        }

        if (statusCode == 400
                || statusCode == 422) {
            return "Thông tin yêu cầu không hợp lệ.";
        }

        if (statusCode == 403) {
            return "Tài khoản không có quyền thực hiện yêu cầu này.";
        }

        if (statusCode == 404) {
            return "Không tìm thấy thông tin người dùng.";
        }

        if (statusCode == 409) {
            return "Thông tin cập nhật bị trùng hoặc "
                    + "xung đột với dữ liệu hiện tại.";
        }

        return "Yêu cầu không thành công (HTTP "
                + statusCode
                + ").";
    }

    @Nullable
    private static String getBackendErrorMessage(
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

            return isBlank(message)
                    ? null
                    : message.trim();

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

    @NonNull
    private static String getNetworkErrorMessage(
            @NonNull Throwable throwable
    ) {
        if (throwable instanceof
                RetrofitClient.SessionRequestException) {

            RetrofitClient.SessionRequestException exception =
                    (RetrofitClient.SessionRequestException)
                            throwable;

            switch (exception.getReason()) {

                case SESSION_CHANGED:
                    return SESSION_CHANGED_MESSAGE;

                case REFRESH_NETWORK_ERROR:
                    return "Không thể kết nối máy chủ "
                            + "để làm mới phiên đăng nhập.";

                case REFRESH_RATE_LIMITED:
                    return "Quá nhiều yêu cầu làm mới phiên. "
                            + "Vui lòng thử lại sau.";

                case REFRESH_SERVER_ERROR:
                    return "Máy chủ đang gặp sự cố "
                            + "khi làm mới phiên đăng nhập.";

                case REFRESH_INVALID_RESPONSE:
                    return "Dữ liệu làm mới phiên đăng nhập "
                            + "không hợp lệ.";

                case REFRESH_STORAGE_ERROR:
                    return "Không thể lưu phiên đăng nhập mới.";

                case REFRESH_HTTP_ERROR:
                    return "Không thể làm mới phiên đăng nhập. "
                            + "Mã lỗi HTTP: "
                            + exception.getHttpStatusCode();

                default:
                    return "Đã xảy ra lỗi phiên đăng nhập.";
            }
        }

        if (throwable instanceof IOException) {
            return "Không thể kết nối đến Backend. "
                    + "Vui lòng kiểm tra mạng và thử lại.";
        }

        return "Đã xảy ra lỗi khi xử lý dữ liệu người dùng từ Backend.";
    }

    @NonNull
    private static String translateBackendMessage(
            @NonNull String message
    ) {
        switch (message.trim()) {

            case "User account not found":
                return "Không tìm thấy tài khoản người dùng.";

            case "User account is inactive":
                return "Tài khoản đã bị vô hiệu hóa.";

            case "User account is not available":
                return "Tài khoản hiện không khả dụng.";

            case "User role is not allowed":
                return "Phân quyền tài khoản không hợp lệ.";

            case "Current password is incorrect":
                return "Mật khẩu hiện tại không chính xác.";

            case "Current password is required":
                return "Vui lòng nhập mật khẩu hiện tại.";

            case "Invalid password information":
                return "Thông tin mật khẩu không hợp lệ.";

            case "New password must be different from current password":
                return "Mật khẩu mới phải khác mật khẩu hiện tại.";

            case "New password must contain between 8 and 128 characters":
                return "Mật khẩu mới phải từ 8 đến 128 ký tự.";

            case "Invalid full name":
                return "Họ và tên không hợp lệ.";

            case "Full name must contain between 2 and 100 characters":
                return "Họ và tên phải từ 2 đến 100 ký tự.";

            case "Invalid phone number":
                return "Số điện thoại không hợp lệ.";

            case "Invalid Vietnamese mobile phone number":
                return "Số điện thoại di động Việt Nam không hợp lệ.";

            case "Birth date must use YYYY-MM-DD format":
                return "Ngày sinh phải có định dạng YYYY-MM-DD.";

            case "Birth date cannot be in the future":
                return "Ngày sinh không được ở tương lai.";

            case "Invalid address":
                return "Địa chỉ không hợp lệ.";

            case "Address cannot exceed 255 characters":
                return "Địa chỉ không được vượt quá 255 ký tự.";

            case "At least one profile field is required":
                return "Vui lòng nhập ít nhất một thông tin cần cập nhật.";

            case "Invalid request body":
                return "Dữ liệu yêu cầu không hợp lệ.";

            case "Authentication is required":
                return "Vui lòng đăng nhập để tiếp tục.";

            default:
                return message;
        }
    }

    private static boolean isBlank(
            @Nullable String value
    ) {
        return value == null
                || value.trim().isEmpty();
    }
}