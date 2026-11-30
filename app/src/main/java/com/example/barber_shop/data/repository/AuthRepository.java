package com.example.barber_shop.data.repository;

import android.content.Context;
import android.util.Patterns;

import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.api.AuthApi;
import com.example.barber_shop.data.remote.client.RetrofitClient;
import com.example.barber_shop.data.remote.dto.request.ForgotPasswordRequest;
import com.example.barber_shop.data.remote.dto.request.LoginRequest;
import com.example.barber_shop.data.remote.dto.request.RegisterRequest;
import com.example.barber_shop.data.remote.dto.request.ResetPasswordRequest;
import com.example.barber_shop.data.remote.dto.request.VerifyOtpRequest;
import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.LoginResponse;
import com.example.barber_shop.data.remote.dto.response.RegisterResponse;
import com.example.barber_shop.data.remote.dto.response.VerifyOtpResponse;

import java.io.IOException;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public final class AuthRepository {

    private static final int MIN_PASSWORD_LENGTH = 8;
    private static final int MAX_PASSWORD_LENGTH = 128;
    private static final int MAX_EMAIL_LENGTH = 255;
    private static final int MIN_NAME_LENGTH = 2;
    private static final int MAX_NAME_LENGTH = 100;
    private static final String VIETNAM_PHONE_REGEX =
            "^(?:0|\\+84)[35789][0-9]{8}$";
    private static final String OTP_REGEX = "^[0-9]{6}$";
    private static final String RESET_TOKEN_REGEX = "^[0-9a-f]{64}$";

    public enum AuthStatus {
        SUCCESS,
        VALIDATION_ERROR,
        SESSION_INVALID,
        NOT_IMPLEMENTED,
        ERROR,
        INVALID_CREDENTIALS,
        ACCOUNT_INACTIVE,
        RATE_LIMITED,
        NETWORK_ERROR,
        SERVER_ERROR,
        INVALID_RESPONSE,
        EMAIL_ALREADY_EXISTS,
        INVALID_OR_EXPIRED_OTP,
        INVALID_OR_EXPIRED_RESET_TOKEN
    }

    public static final class AuthResult {

        private final AuthStatus status;
        private final String message;
        private final LoginResponse loginResponse;
        private final RegisterResponse registerResponse;
        private final VerifyOtpResponse verifyOtpResponse;

        private AuthResult(AuthStatus status, String message) {
            this(status, message, null, null, null);
        }

        private AuthResult(
                AuthStatus status,
                String message,
                LoginResponse loginResponse,
                RegisterResponse registerResponse,
                VerifyOtpResponse verifyOtpResponse
        ) {
            this.status = status;
            this.message = message;
            this.loginResponse = loginResponse;
            this.registerResponse = registerResponse;
            this.verifyOtpResponse = verifyOtpResponse;
        }

        public boolean isSuccess() {
            return status == AuthStatus.SUCCESS;
        }

        public AuthStatus getStatus() {
            return status;
        }

        public String getMessage() {
            return message;
        }

        public LoginResponse getLoginResponse() {
            return loginResponse;
        }

        public RegisterResponse getRegisterResponse() {
            return registerResponse;
        }

        public VerifyOtpResponse getVerifyOtpResponse() {
            return verifyOtpResponse;
        }

        private static AuthResult failure(
                AuthStatus status,
                String message
        ) {
            return new AuthResult(status, message);
        }

        private static AuthResult loginSuccess(
                LoginResponse response
        ) {
            return new AuthResult(
                    AuthStatus.SUCCESS,
                    "Đăng nhập thành công.",
                    response,
                    null,
                    null
            );
        }

        private static AuthResult registerSuccess(
                RegisterResponse response
        ) {
            return new AuthResult(
                    AuthStatus.SUCCESS,
                    "Đăng ký tài khoản thành công.",
                    null,
                    response,
                    null
            );
        }

        private static AuthResult forgotPasswordSuccess() {
            return new AuthResult(
                    AuthStatus.SUCCESS,
                    "Nếu email đã được đăng ký, mã OTP xác minh sẽ được gửi đến email của bạn."
            );
        }

        private static AuthResult resendOtpSuccess() {
            return new AuthResult(
                    AuthStatus.SUCCESS,
                    "Yêu cầu gửi lại OTP đã được tiếp nhận. "
                            + "Nếu email đã được đăng ký và đủ điều kiện gửi lại, "
                            + "mã OTP sẽ được gửi đến email của bạn."
            );
        }

        private static AuthResult verifyOtpSuccess(
                VerifyOtpResponse response
        ) {
            return new AuthResult(
                    AuthStatus.SUCCESS,
                    "Xác minh OTP thành công.",
                    null,
                    null,
                    response
            );
        }

        private static AuthResult resetPasswordSuccess() {
            return new AuthResult(
                    AuthStatus.SUCCESS,
                    "Đặt lại mật khẩu thành công. Vui lòng đăng nhập bằng mật khẩu mới."
            );
        }
    }

    public interface LoginCallback {
        void onComplete(AuthResult result);
    }

    public interface RegisterCallback {
        void onComplete(AuthResult result);
    }

    public interface ForgotPasswordCallback {
        void onComplete(AuthResult result);
    }

    public interface ResendOtpCallback {
        void onComplete(AuthResult result);
    }

    public interface VerifyOtpCallback {
        void onComplete(AuthResult result);
    }

    public interface ResetPasswordCallback {
        void onComplete(AuthResult result);
    }

    private AuthRepository() {
    }

    public static void login(
            String email,
            String password,
            LoginCallback callback
    ) {
        if (callback == null) {
            return;
        }

        String normalizedEmail = email == null
                ? ""
                : email.trim();

        if (normalizedEmail.isEmpty()) {
            callback.onComplete(
                    AuthResult.failure(
                            AuthStatus.VALIDATION_ERROR,
                            "Vui lòng nhập email."
                    )
            );
            return;
        }

        if (normalizedEmail.length() > MAX_EMAIL_LENGTH
                || !Patterns.EMAIL_ADDRESS.matcher(normalizedEmail).matches()) {
            callback.onComplete(
                    AuthResult.failure(
                            AuthStatus.VALIDATION_ERROR,
                            "Email không hợp lệ."
                    )
            );
            return;
        }

        if (password == null || password.isEmpty()) {
            callback.onComplete(
                    AuthResult.failure(
                            AuthStatus.VALIDATION_ERROR,
                            "Vui lòng nhập mật khẩu."
                    )
            );
            return;
        }

        if (password.length() > MAX_PASSWORD_LENGTH) {
            callback.onComplete(
                    AuthResult.failure(
                            AuthStatus.VALIDATION_ERROR,
                            "Mật khẩu không được vượt quá 128 ký tự."
                    )
            );
            return;
        }

        LoginRequest request = new LoginRequest(
                normalizedEmail,
                password
        );

        try {
            AuthApi authApi = RetrofitClient
                    .getInstance()
                    .create(AuthApi.class);

            authApi.login(request).enqueue(
                    new Callback<ApiResponse<LoginResponse>>() {

                        @Override
                        public void onResponse(
                                Call<ApiResponse<LoginResponse>> call,
                                Response<ApiResponse<LoginResponse>> response
                        ) {
                            if (!response.isSuccessful()) {
                                callback.onComplete(
                                        handleLoginHttpError(response.code())
                                );
                                return;
                            }

                            ApiResponse<LoginResponse> body = response.body();

                            if (body == null || !body.isSuccess()) {
                                callback.onComplete(
                                        AuthResult.failure(
                                                AuthStatus.INVALID_RESPONSE,
                                                "Phản hồi đăng nhập không hợp lệ."
                                        )
                                );
                                return;
                            }

                            LoginResponse loginResponse = body.getData();

                            if (!isValidLoginResponse(loginResponse)) {
                                callback.onComplete(
                                        AuthResult.failure(
                                                AuthStatus.INVALID_RESPONSE,
                                                "Backend trả về thông tin đăng nhập không đầy đủ."
                                        )
                                );
                                return;
                            }

                            callback.onComplete(
                                    AuthResult.loginSuccess(loginResponse)
                            );
                        }

                        @Override
                        public void onFailure(
                                Call<ApiResponse<LoginResponse>> call,
                                Throwable throwable
                        ) {
                            if (call.isCanceled()) {
                                return;
                            }

                            callback.onComplete(
                                    handleRequestFailure(
                                            throwable,
                                            "đăng nhập"
                                    )
                            );
                        }
                    }
            );

        } catch (RuntimeException exception) {
            callback.onComplete(
                    AuthResult.failure(
                            AuthStatus.ERROR,
                            "Không thể khởi tạo kết nối Backend."
                    )
            );
        }
    }

    public static void register(
            String fullName,
            String email,
            String phoneNumber,
            String password,
            RegisterCallback callback
    ) {
        if (callback == null) {
            return;
        }

        String normalizedName = fullName == null
                ? ""
                : fullName.trim();

        String normalizedEmail = email == null
                ? ""
                : email.trim();

        String normalizedPhone = phoneNumber == null
                ? ""
                : phoneNumber.trim();

        if (normalizedName.length() < MIN_NAME_LENGTH
                || normalizedName.length() > MAX_NAME_LENGTH
                || normalizedName.indexOf('\0') >= 0) {
            callback.onComplete(
                    AuthResult.failure(
                            AuthStatus.VALIDATION_ERROR,
                            "Họ tên phải có từ 2 đến 100 ký tự."
                    )
            );
            return;
        }

        if (normalizedEmail.isEmpty()
                || normalizedEmail.length() > MAX_EMAIL_LENGTH
                || normalizedEmail.indexOf('\0') >= 0
                || !Patterns.EMAIL_ADDRESS.matcher(normalizedEmail).matches()) {
            callback.onComplete(
                    AuthResult.failure(
                            AuthStatus.VALIDATION_ERROR,
                            "Email không hợp lệ."
                    )
            );
            return;
        }

        if (!normalizedPhone.isEmpty()
                && !normalizedPhone.matches(VIETNAM_PHONE_REGEX)) {
            callback.onComplete(
                    AuthResult.failure(
                            AuthStatus.VALIDATION_ERROR,
                            "Số điện thoại Việt Nam không hợp lệ."
                    )
            );
            return;
        }

        if (password == null
                || password.length() < MIN_PASSWORD_LENGTH
                || password.length() > MAX_PASSWORD_LENGTH) {
            callback.onComplete(
                    AuthResult.failure(
                            AuthStatus.VALIDATION_ERROR,
                            "Mật khẩu phải có từ 8 đến 128 ký tự."
                    )
            );
            return;
        }

        RegisterRequest request = new RegisterRequest(
                normalizedName,
                normalizedEmail,
                normalizedPhone,
                password
        );

        try {
            AuthApi authApi = RetrofitClient
                    .getInstance()
                    .create(AuthApi.class);

            authApi.register(request).enqueue(
                    new Callback<ApiResponse<RegisterResponse>>() {

                        @Override
                        public void onResponse(
                                Call<ApiResponse<RegisterResponse>> call,
                                Response<ApiResponse<RegisterResponse>> response
                        ) {
                            if (!response.isSuccessful()) {
                                callback.onComplete(
                                        handleRegisterHttpError(response.code())
                                );
                                return;
                            }

                            ApiResponse<RegisterResponse> body = response.body();

                            if (body == null
                                    || !body.isSuccess()
                                    || !isValidRegisterResponse(body.getData())) {
                                callback.onComplete(
                                        AuthResult.failure(
                                                AuthStatus.INVALID_RESPONSE,
                                                "Backend trả về thông tin đăng ký không hợp lệ."
                                        )
                                );
                                return;
                            }

                            callback.onComplete(
                                    AuthResult.registerSuccess(body.getData())
                            );
                        }

                        @Override
                        public void onFailure(
                                Call<ApiResponse<RegisterResponse>> call,
                                Throwable throwable
                        ) {
                            if (call.isCanceled()) {
                                return;
                            }

                            callback.onComplete(
                                    handleRequestFailure(
                                            throwable,
                                            "đăng ký"
                                    )
                            );
                        }
                    }
            );

        } catch (RuntimeException exception) {
            callback.onComplete(
                    AuthResult.failure(
                            AuthStatus.ERROR,
                            "Không thể khởi tạo kết nối Backend."
                    )
            );
        }
    }

    public static void forgotPassword(
            String email,
            ForgotPasswordCallback callback
    ) {
        if (callback == null) {
            return;
        }

        String normalizedEmail = email == null
                ? ""
                : email.trim();

        if (normalizedEmail.isEmpty()) {
            callback.onComplete(
                    AuthResult.failure(
                            AuthStatus.VALIDATION_ERROR,
                            "Vui lòng nhập email."
                    )
            );
            return;
        }

        if (normalizedEmail.length() > MAX_EMAIL_LENGTH
                || normalizedEmail.indexOf('\0') >= 0
                || !Patterns.EMAIL_ADDRESS.matcher(normalizedEmail).matches()) {
            callback.onComplete(
                    AuthResult.failure(
                            AuthStatus.VALIDATION_ERROR,
                            "Email không hợp lệ."
                    )
            );
            return;
        }

        ForgotPasswordRequest request =
                new ForgotPasswordRequest(normalizedEmail);

        try {
            AuthApi authApi = RetrofitClient
                    .getInstance()
                    .create(AuthApi.class);

            authApi.forgotPassword(request).enqueue(
                    new Callback<ApiResponse<Void>>() {

                        @Override
                        public void onResponse(
                                Call<ApiResponse<Void>> call,
                                Response<ApiResponse<Void>> response
                        ) {
                            if (!response.isSuccessful()) {
                                callback.onComplete(
                                        handleForgotPasswordHttpError(
                                                response.code()
                                        )
                                );
                                return;
                            }

                            ApiResponse<Void> body = response.body();

                            if (body == null || !body.isSuccess()) {
                                callback.onComplete(
                                        AuthResult.failure(
                                                AuthStatus.INVALID_RESPONSE,
                                                "Phản hồi khôi phục mật khẩu không hợp lệ."
                                        )
                                );
                                return;
                            }

                            callback.onComplete(
                                    AuthResult.forgotPasswordSuccess()
                            );
                        }

                        @Override
                        public void onFailure(
                                Call<ApiResponse<Void>> call,
                                Throwable throwable
                        ) {
                            if (call.isCanceled()) {
                                return;
                            }

                            callback.onComplete(
                                    handleRequestFailure(
                                            throwable,
                                            "yêu cầu khôi phục mật khẩu"
                                    )
                            );
                        }
                    }
            );

        } catch (RuntimeException exception) {
            callback.onComplete(
                    AuthResult.failure(
                            AuthStatus.ERROR,
                            "Không thể khởi tạo kết nối Backend."
                    )
            );
        }
    }

    public static void resendOtp(
            String email,
            ResendOtpCallback callback
    ) {
        if (callback == null) {
            return;
        }

        String normalizedEmail = email == null
                ? ""
                : email.trim();

        if (normalizedEmail.isEmpty()) {
            callback.onComplete(
                    AuthResult.failure(
                            AuthStatus.VALIDATION_ERROR,
                            "Không tìm thấy email cần gửi lại OTP."
                    )
            );
            return;
        }

        if (normalizedEmail.length() > MAX_EMAIL_LENGTH
                || normalizedEmail.indexOf('\0') >= 0
                || !Patterns.EMAIL_ADDRESS.matcher(normalizedEmail).matches()) {
            callback.onComplete(
                    AuthResult.failure(
                            AuthStatus.VALIDATION_ERROR,
                            "Email không hợp lệ."
                    )
            );
            return;
        }

        ForgotPasswordRequest request =
                new ForgotPasswordRequest(normalizedEmail);

        try {
            AuthApi authApi = RetrofitClient
                    .getInstance()
                    .create(AuthApi.class);

            authApi.resendOtp(request).enqueue(
                    new Callback<ApiResponse<Void>>() {

                        @Override
                        public void onResponse(
                                Call<ApiResponse<Void>> call,
                                Response<ApiResponse<Void>> response
                        ) {
                            if (call.isCanceled()) {
                                return;
                            }

                            if (!response.isSuccessful()) {
                                callback.onComplete(
                                        handleForgotPasswordHttpError(
                                                response.code()
                                        )
                                );
                                return;
                            }

                            ApiResponse<Void> body = response.body();

                            if (body == null || !body.isSuccess()) {
                                callback.onComplete(
                                        AuthResult.failure(
                                                AuthStatus.INVALID_RESPONSE,
                                                "Phản hồi gửi lại mã OTP không hợp lệ."
                                        )
                                );
                                return;
                            }

                            callback.onComplete(
                                    AuthResult.resendOtpSuccess()
                            );
                        }

                        @Override
                        public void onFailure(
                                Call<ApiResponse<Void>> call,
                                Throwable throwable
                        ) {
                            if (call.isCanceled()) {
                                return;
                            }

                            callback.onComplete(
                                    handleRequestFailure(
                                            throwable,
                                            "gửi lại mã OTP"
                                    )
                            );
                        }
                    }
            );

        } catch (RuntimeException exception) {
            callback.onComplete(
                    AuthResult.failure(
                            AuthStatus.ERROR,
                            "Không thể khởi tạo kết nối gửi lại mã OTP."
                    )
            );
        }
    }

    public static void verifyOtp(
            String email,
            String otp,
            VerifyOtpCallback callback
    ) {
        if (callback == null) {
            return;
        }

        String normalizedEmail = email == null
                ? ""
                : email.trim();

        String normalizedOtp = otp == null
                ? ""
                : otp.trim();

        if (normalizedEmail.isEmpty()) {
            callback.onComplete(
                    AuthResult.failure(
                            AuthStatus.VALIDATION_ERROR,
                            "Không tìm thấy email cần xác minh."
                    )
            );
            return;
        }

        if (normalizedEmail.length() > MAX_EMAIL_LENGTH
                || normalizedEmail.indexOf('\0') >= 0
                || !Patterns.EMAIL_ADDRESS.matcher(normalizedEmail).matches()) {
            callback.onComplete(
                    AuthResult.failure(
                            AuthStatus.VALIDATION_ERROR,
                            "Email xác minh không hợp lệ."
                    )
            );
            return;
        }

        if (normalizedOtp.isEmpty()) {
            callback.onComplete(
                    AuthResult.failure(
                            AuthStatus.VALIDATION_ERROR,
                            "Vui lòng nhập mã OTP."
                    )
            );
            return;
        }

        if (!normalizedOtp.matches(OTP_REGEX)) {
            callback.onComplete(
                    AuthResult.failure(
                            AuthStatus.VALIDATION_ERROR,
                            "Mã OTP phải gồm đúng 6 chữ số."
                    )
            );
            return;
        }

        VerifyOtpRequest request = new VerifyOtpRequest(
                normalizedEmail,
                normalizedOtp
        );

        try {
            AuthApi authApi = RetrofitClient
                    .getInstance()
                    .create(AuthApi.class);

            authApi.verifyOtp(request).enqueue(
                    new Callback<ApiResponse<VerifyOtpResponse>>() {

                        @Override
                        public void onResponse(
                                Call<ApiResponse<VerifyOtpResponse>> call,
                                Response<ApiResponse<VerifyOtpResponse>> response
                        ) {
                            if (!response.isSuccessful()) {
                                callback.onComplete(
                                        handleVerifyOtpHttpError(
                                                response.code()
                                        )
                                );
                                return;
                            }

                            ApiResponse<VerifyOtpResponse> body =
                                    response.body();

                            if (body == null || !body.isSuccess()) {
                                callback.onComplete(
                                        AuthResult.failure(
                                                AuthStatus.INVALID_RESPONSE,
                                                "Phản hồi xác minh OTP không hợp lệ."
                                        )
                                );
                                return;
                            }

                            VerifyOtpResponse verifyOtpResponse =
                                    body.getData();

                            if (!isValidVerifyOtpResponse(verifyOtpResponse)) {
                                callback.onComplete(
                                        AuthResult.failure(
                                                AuthStatus.INVALID_RESPONSE,
                                                "Backend không trả về resetToken hợp lệ."
                                        )
                                );
                                return;
                            }

                            callback.onComplete(
                                    AuthResult.verifyOtpSuccess(
                                            verifyOtpResponse
                                    )
                            );
                        }

                        @Override
                        public void onFailure(
                                Call<ApiResponse<VerifyOtpResponse>> call,
                                Throwable throwable
                        ) {
                            if (call.isCanceled()) {
                                return;
                            }

                            callback.onComplete(
                                    handleRequestFailure(
                                            throwable,
                                            "xác minh OTP"
                                    )
                            );
                        }
                    }
            );

        } catch (RuntimeException exception) {
            callback.onComplete(
                    AuthResult.failure(
                            AuthStatus.ERROR,
                            "Không thể khởi tạo kết nối xác minh OTP."
                    )
            );
        }
    }

    public static void resetPassword(
            String email,
            String resetToken,
            String newPassword,
            ResetPasswordCallback callback
    ) {
        if (callback == null) {
            return;
        }

        String normalizedEmail = email == null
                ? ""
                : email.trim();

        if (normalizedEmail.isEmpty()) {
            callback.onComplete(
                    AuthResult.failure(
                            AuthStatus.VALIDATION_ERROR,
                            "Không tìm thấy email cần đặt lại mật khẩu."
                    )
            );
            return;
        }

        if (normalizedEmail.length() > MAX_EMAIL_LENGTH
                || normalizedEmail.indexOf('\0') >= 0
                || !Patterns.EMAIL_ADDRESS.matcher(normalizedEmail).matches()) {
            callback.onComplete(
                    AuthResult.failure(
                            AuthStatus.VALIDATION_ERROR,
                            "Email đặt lại mật khẩu không hợp lệ."
                    )
            );
            return;
        }

        if (resetToken == null || resetToken.isEmpty()) {
            callback.onComplete(
                    AuthResult.failure(
                            AuthStatus.INVALID_OR_EXPIRED_RESET_TOKEN,
                            "Không tìm thấy mã xác nhận đặt lại mật khẩu. Vui lòng xác minh OTP lại."
                    )
            );
            return;
        }

        if (!resetToken.matches(RESET_TOKEN_REGEX)) {
            callback.onComplete(
                    AuthResult.failure(
                            AuthStatus.INVALID_OR_EXPIRED_RESET_TOKEN,
                            "Mã xác nhận đặt lại mật khẩu không hợp lệ. Vui lòng xác minh OTP lại."
                    )
            );
            return;
        }

        if (newPassword == null || newPassword.isEmpty()) {
            callback.onComplete(
                    AuthResult.failure(
                            AuthStatus.VALIDATION_ERROR,
                            "Vui lòng nhập mật khẩu mới."
                    )
            );
            return;
        }

        if (newPassword.length() < MIN_PASSWORD_LENGTH) {
            callback.onComplete(
                    AuthResult.failure(
                            AuthStatus.VALIDATION_ERROR,
                            "Mật khẩu mới phải có ít nhất 8 ký tự."
                    )
            );
            return;
        }

        if (newPassword.length() > MAX_PASSWORD_LENGTH) {
            callback.onComplete(
                    AuthResult.failure(
                            AuthStatus.VALIDATION_ERROR,
                            "Mật khẩu mới không được vượt quá 128 ký tự."
                    )
            );
            return;
        }

        ResetPasswordRequest request = new ResetPasswordRequest(
                normalizedEmail,
                resetToken,
                newPassword
        );

        try {
            AuthApi authApi = RetrofitClient
                    .getInstance()
                    .create(AuthApi.class);

            authApi.resetPassword(request).enqueue(
                    new Callback<ApiResponse<Void>>() {

                        @Override
                        public void onResponse(
                                Call<ApiResponse<Void>> call,
                                Response<ApiResponse<Void>> response
                        ) {
                            if (!response.isSuccessful()) {
                                callback.onComplete(
                                        handleResetPasswordHttpError(
                                                response.code()
                                        )
                                );
                                return;
                            }

                            ApiResponse<Void> body = response.body();

                            if (body == null || !body.isSuccess()) {
                                callback.onComplete(
                                        AuthResult.failure(
                                                AuthStatus.INVALID_RESPONSE,
                                                "Phản hồi đặt lại mật khẩu không hợp lệ."
                                        )
                                );
                                return;
                            }

                            callback.onComplete(
                                    AuthResult.resetPasswordSuccess()
                            );
                        }

                        @Override
                        public void onFailure(
                                Call<ApiResponse<Void>> call,
                                Throwable throwable
                        ) {
                            if (call.isCanceled()) {
                                return;
                            }

                            callback.onComplete(
                                    handleRequestFailure(
                                            throwable,
                                            "đặt lại mật khẩu"
                                    )
                            );
                        }
                    }
            );

        } catch (RuntimeException exception) {
            callback.onComplete(
                    AuthResult.failure(
                            AuthStatus.ERROR,
                            "Không thể khởi tạo kết nối đặt lại mật khẩu."
                    )
            );
        }
    }

    private static boolean isValidLoginResponse(
            LoginResponse response
    ) {
        if (response == null
                || isBlank(response.getAccessToken())
                || isBlank(response.getRefreshToken())
                || response.getUser() == null) {
            return false;
        }

        LoginResponse.LoginUser user = response.getUser();

        if (isBlank(user.getId())
                || isBlank(user.getEmail())
                || isBlank(user.getRole())) {
            return false;
        }

        String role = user.getRole();

        return SessionManager.ROLE_CUSTOMER.equals(role)
                || SessionManager.ROLE_BARBER.equals(role)
                || SessionManager.ROLE_ADMIN.equals(role);
    }

    private static boolean isValidRegisterResponse(
            RegisterResponse response
    ) {
        return response != null
                && !isBlank(response.getId())
                && !isBlank(response.getEmail())
                && SessionManager.ROLE_CUSTOMER.equals(response.getRole());
    }

    private static boolean isValidVerifyOtpResponse(
            VerifyOtpResponse response
    ) {
        return response != null
                && !isBlank(response.getResetToken())
                && response.getExpiresInSeconds() > 0;
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private static AuthResult handleRequestFailure(
            Throwable throwable,
            String action
    ) {
        if (throwable instanceof IOException) {
            return AuthResult.failure(
                    AuthStatus.NETWORK_ERROR,
                    "Không thể kết nối Backend để " + action
                            + ". Vui lòng kiểm tra mạng và máy chủ."
            );
        }

        return AuthResult.failure(
                AuthStatus.ERROR,
                "Đã xảy ra lỗi khi xử lý kết quả " + action + "."
        );
    }

    private static AuthResult handleLoginHttpError(int statusCode) {
        if (statusCode == 400 || statusCode == 422) {
            return AuthResult.failure(
                    AuthStatus.VALIDATION_ERROR,
                    "Thông tin đăng nhập không hợp lệ."
            );
        }

        if (statusCode == 401) {
            return AuthResult.failure(
                    AuthStatus.INVALID_CREDENTIALS,
                    "Email hoặc mật khẩu không đúng."
            );
        }

        if (statusCode == 403) {
            return AuthResult.failure(
                    AuthStatus.ACCOUNT_INACTIVE,
                    "Tài khoản không còn hoạt động."
            );
        }

        if (statusCode == 429) {
            return AuthResult.failure(
                    AuthStatus.RATE_LIMITED,
                    "Bạn đã đăng nhập quá nhiều lần. Vui lòng thử lại sau."
            );
        }

        if (statusCode >= 500) {
            return AuthResult.failure(
                    AuthStatus.SERVER_ERROR,
                    "Máy chủ đang gặp sự cố. Vui lòng thử lại sau."
            );
        }

        return AuthResult.failure(
                AuthStatus.ERROR,
                "Đăng nhập thất bại. Mã lỗi HTTP: " + statusCode
        );
    }

    private static AuthResult handleRegisterHttpError(int statusCode) {
        if (statusCode == 400 || statusCode == 422) {
            return AuthResult.failure(
                    AuthStatus.VALIDATION_ERROR,
                    "Thông tin đăng ký không hợp lệ. Vui lòng kiểm tra lại."
            );
        }

        if (statusCode == 409) {
            return AuthResult.failure(
                    AuthStatus.EMAIL_ALREADY_EXISTS,
                    "Email này đã được đăng ký. Vui lòng sử dụng email khác."
            );
        }

        if (statusCode == 429) {
            return AuthResult.failure(
                    AuthStatus.RATE_LIMITED,
                    "Bạn đã gửi quá nhiều yêu cầu đăng ký. Vui lòng thử lại sau."
            );
        }

        if (statusCode >= 500) {
            return AuthResult.failure(
                    AuthStatus.SERVER_ERROR,
                    "Máy chủ đang gặp sự cố. Vui lòng thử lại sau."
            );
        }

        return AuthResult.failure(
                AuthStatus.ERROR,
                "Đăng ký thất bại. Mã lỗi HTTP: " + statusCode
        );
    }

    private static AuthResult handleForgotPasswordHttpError(int statusCode) {
        if (statusCode == 400 || statusCode == 422) {
            return AuthResult.failure(
                    AuthStatus.VALIDATION_ERROR,
                    "Email không hợp lệ. Vui lòng kiểm tra lại."
            );
        }

        if (statusCode == 429) {
            return AuthResult.failure(
                    AuthStatus.RATE_LIMITED,
                    "Bạn đã gửi quá nhiều yêu cầu khôi phục mật khẩu. Vui lòng thử lại sau."
            );
        }

        if (statusCode >= 500) {
            return AuthResult.failure(
                    AuthStatus.SERVER_ERROR,
                    "Máy chủ đang gặp sự cố. Vui lòng thử lại sau."
            );
        }

        return AuthResult.failure(
                AuthStatus.ERROR,
                "Yêu cầu khôi phục mật khẩu thất bại. Mã lỗi HTTP: "
                        + statusCode
        );
    }

    private static AuthResult handleVerifyOtpHttpError(int statusCode) {
        if (statusCode == 400) {
            return AuthResult.failure(
                    AuthStatus.INVALID_OR_EXPIRED_OTP,
                    "Mã OTP không đúng hoặc đã hết hạn. Vui lòng kiểm tra lại."
            );
        }

        if (statusCode == 422) {
            return AuthResult.failure(
                    AuthStatus.VALIDATION_ERROR,
                    "Thông tin xác minh OTP không hợp lệ."
            );
        }

        if (statusCode == 429) {
            return AuthResult.failure(
                    AuthStatus.RATE_LIMITED,
                    "Bạn đã xác minh OTP quá nhiều lần. Vui lòng thử lại sau."
            );
        }

        if (statusCode >= 500) {
            return AuthResult.failure(
                    AuthStatus.SERVER_ERROR,
                    "Máy chủ đang gặp sự cố. Vui lòng thử lại sau."
            );
        }

        return AuthResult.failure(
                AuthStatus.ERROR,
                "Xác minh OTP thất bại. Mã lỗi HTTP: " + statusCode
        );
    }

    private static AuthResult handleResetPasswordHttpError(int statusCode) {
        if (statusCode == 400) {
            return AuthResult.failure(
                    AuthStatus.INVALID_OR_EXPIRED_RESET_TOKEN,
                    "Thông tin đặt lại mật khẩu không hợp lệ hoặc mã xác nhận đã hết hạn. Vui lòng xác minh OTP lại."
            );
        }

        if (statusCode == 422) {
            return AuthResult.failure(
                    AuthStatus.VALIDATION_ERROR,
                    "Thông tin đặt lại mật khẩu không hợp lệ."
            );
        }

        if (statusCode == 429) {
            return AuthResult.failure(
                    AuthStatus.RATE_LIMITED,
                    "Bạn đã gửi quá nhiều yêu cầu đặt lại mật khẩu. Vui lòng thử lại sau."
            );
        }

        if (statusCode >= 500) {
            return AuthResult.failure(
                    AuthStatus.SERVER_ERROR,
                    "Máy chủ đang gặp sự cố. Vui lòng thử lại sau."
            );
        }

        return AuthResult.failure(
                AuthStatus.ERROR,
                "Đặt lại mật khẩu thất bại. Mã lỗi HTTP: " + statusCode
        );
    }

    public static AuthResult changeCurrentUserPassword(
            Context context,
            String currentPassword,
            String newPassword
    ) {
        if (context == null) {
            return AuthResult.failure(
                    AuthStatus.ERROR,
                    "Không thể truy cập dữ liệu ứng dụng."
            );
        }

        Context appContext = context.getApplicationContext();

        if (appContext == null) {
            appContext = context;
        }

        SessionManager sessionManager = new SessionManager(appContext);

        if (!hasValidSession(sessionManager)) {
            return AuthResult.failure(
                    AuthStatus.SESSION_INVALID,
                    "Phiên đăng nhập không hợp lệ. Vui lòng đăng nhập lại."
            );
        }

        AuthResult validationResult = validatePasswordChange(
                currentPassword,
                newPassword
        );

        if (validationResult != null) {
            return validationResult;
        }

        return AuthResult.failure(
                AuthStatus.NOT_IMPLEMENTED,
                "Chức năng đổi mật khẩu chưa được kết nối với Backend."
        );
    }

    private static boolean hasValidSession(
            SessionManager sessionManager
    ) {
        if (sessionManager == null || !sessionManager.isLoggedIn()) {
            return false;
        }

        boolean hasSupportedRole = sessionManager.isAdmin()
                || sessionManager.isBarber()
                || sessionManager.isCustomer();

        if (!hasSupportedRole) {
            return false;
        }

        String userId = sessionManager.getUserId();

        return userId != null && !userId.trim().isEmpty();
    }

    private static AuthResult validatePasswordChange(
            String currentPassword,
            String newPassword
    ) {
        if (currentPassword == null || currentPassword.isEmpty()) {
            return AuthResult.failure(
                    AuthStatus.VALIDATION_ERROR,
                    "Vui lòng nhập mật khẩu hiện tại."
            );
        }

        if (newPassword == null || newPassword.isEmpty()) {
            return AuthResult.failure(
                    AuthStatus.VALIDATION_ERROR,
                    "Vui lòng nhập mật khẩu mới."
            );
        }

        if (newPassword.length() < MIN_PASSWORD_LENGTH) {
            return AuthResult.failure(
                    AuthStatus.VALIDATION_ERROR,
                    "Mật khẩu mới phải có ít nhất "
                            + MIN_PASSWORD_LENGTH + " ký tự."
            );
        }

        if (newPassword.length() > MAX_PASSWORD_LENGTH) {
            return AuthResult.failure(
                    AuthStatus.VALIDATION_ERROR,
                    "Mật khẩu mới không được vượt quá "
                            + MAX_PASSWORD_LENGTH + " ký tự."
            );
        }

        if (currentPassword.equals(newPassword)) {
            return AuthResult.failure(
                    AuthStatus.VALIDATION_ERROR,
                    "Mật khẩu mới phải khác mật khẩu hiện tại."
            );
        }

        return null;
    }
}