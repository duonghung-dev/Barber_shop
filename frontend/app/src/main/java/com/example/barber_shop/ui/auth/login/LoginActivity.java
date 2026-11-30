package com.example.barber_shop.ui.auth.login;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.core.session.SessionManager.SessionSnapshot;
import com.example.barber_shop.data.remote.dto.response.LoginResponse;
import com.example.barber_shop.data.repository.AuthRepository;
import com.example.barber_shop.ui.admin.dashboard.AdminMainActivity;
import com.example.barber_shop.ui.auth.forgotpassword.ForgotPasswordActivity;
import com.example.barber_shop.ui.auth.register.RegisterActivity;
import com.example.barber_shop.ui.barber.home.BarberMainActivity;
import com.example.barber_shop.ui.customer.home.CustomerHomeActivity;
import com.example.barber_shop.ui.guest.home.GuestHomeActivity;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

public class LoginActivity extends AppCompatActivity {

    private static final int MAX_EMAIL_LENGTH = 255;
    private static final int MAX_PASSWORD_LENGTH = 128;

    private TextInputLayout tilEmail;
    private TextInputLayout tilPassword;

    private TextInputEditText edtEmail;
    private TextInputEditText edtPassword;

    private MaterialButton btnLogin;

    private TextView txtRegister;
    private TextView txtForgotPassword;
    private TextView txtContinueGuest;

    private SessionManager sessionManager;

    private final ExecutorService sessionExecutor =
            Executors.newSingleThreadExecutor();

    private boolean isLoggingIn = false;
    private volatile boolean screenDestroyed = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_login);

        sessionManager = new SessionManager(this);

        initViews();
        setupListeners();
    }

    private void initViews() {
        tilEmail = findViewById(R.id.tilEmail);
        tilPassword = findViewById(R.id.tilPassword);

        edtEmail = findViewById(R.id.edtEmail);
        edtPassword = findViewById(R.id.edtPassword);

        btnLogin = findViewById(R.id.btnLogin);

        txtRegister = findViewById(R.id.txtRegister);
        txtForgotPassword = findViewById(R.id.txtForgotPassword);
        txtContinueGuest = findViewById(R.id.txtContinueGuest);
    }

    private void setupListeners() {
        btnLogin.setOnClickListener(v -> validateLogin());

        txtRegister.setOnClickListener(v -> {
            if (isLoggingIn) {
                return;
            }

            Intent intent = new Intent(
                    LoginActivity.this,
                    RegisterActivity.class
            );

            startActivity(intent);
        });

        txtForgotPassword.setOnClickListener(v -> {
            if (isLoggingIn) {
                return;
            }

            Intent intent = new Intent(
                    LoginActivity.this,
                    ForgotPasswordActivity.class
            );

            startActivity(intent);
        });

        txtContinueGuest.setOnClickListener(v -> {
            if (isLoggingIn) {
                return;
            }

            openGuestHome();
        });
    }

    private void validateLogin() {
        if (isLoggingIn || !canUpdateUi()) {
            return;
        }

        String email = edtEmail.getText() == null
                ? ""
                : edtEmail.getText().toString().trim();

        String password = edtPassword.getText() == null
                ? ""
                : edtPassword.getText().toString();

        tilEmail.setError(null);
        tilPassword.setError(null);

        boolean isValid = true;

        if (email.isEmpty()) {
            tilEmail.setError("Vui lòng nhập email");
            isValid = false;
        } else if (email.length() > MAX_EMAIL_LENGTH
                || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            tilEmail.setError("Email không hợp lệ");
            isValid = false;
        }

        if (password.isEmpty()) {
            tilPassword.setError("Vui lòng nhập mật khẩu");
            isValid = false;
        } else if (password.length() > MAX_PASSWORD_LENGTH) {
            tilPassword.setError(
                    "Mật khẩu không được vượt quá 128 ký tự"
            );
            isValid = false;
        }

        if (!isValid) {
            return;
        }

        performLogin(email, password);
    }

    private void performLogin(String email, String password) {
        if (isLoggingIn || !canUpdateUi()) {
            return;
        }

        final SessionSnapshot expectedSession;

        try {
            expectedSession =
                    sessionManager.getSessionSnapshot();
        } catch (RuntimeException exception) {
            handleLoginFailure(
                    "Không thể đọc thông tin phiên đăng nhập hiện tại."
            );
            return;
        }

        setLoginLoading(true);

        AuthRepository.login(
                email,
                password,
                result -> runOnUiThread(() -> {

                    if (!canUpdateUi()) {
                        return;
                    }

                    if (!isExpectedSession(expectedSession)) {
                        handleLoginFailure(
                                "Phiên đăng nhập đã thay đổi. "
                                        + "Vui lòng thử lại."
                        );
                        return;
                    }

                    if (result == null || !result.isSuccess()) {
                        String message = result == null
                                ? "Không nhận được kết quả đăng nhập."
                                : result.getMessage();

                        handleLoginFailure(message);
                        return;
                    }

                    LoginResponse loginResponse =
                            result.getLoginResponse();

                    if (!isValidLoginResponse(loginResponse)) {
                        handleLoginFailure(
                                "Thông tin đăng nhập không đầy đủ hoặc không hợp lệ."
                        );
                        return;
                    }

                    saveLoginSession(
                            loginResponse,
                            expectedSession
                    );
                })
        );
    }

    private boolean isValidLoginResponse(
            LoginResponse response
    ) {
        if (response == null
                || response.getUser() == null
                || isBlank(response.getAccessToken())
                || isBlank(response.getRefreshToken())
                || !"Bearer".equalsIgnoreCase(
                response.getTokenType()
        )
                || response.getRefreshTokenExpiresInSeconds() <= 0) {
            return false;
        }

        LoginResponse.LoginUser user =
                response.getUser();

        return !isBlank(user.getId())
                && !isBlank(user.getEmail())
                && hasSupportedRole(user.getRole());
    }

    private boolean hasSupportedRole(String role) {
        return SessionManager.ROLE_ADMIN.equals(role)
                || SessionManager.ROLE_BARBER.equals(role)
                || SessionManager.ROLE_CUSTOMER.equals(role);
    }

    private boolean isExpectedSession(
            SessionSnapshot expectedSession
    ) {
        if (expectedSession == null) {
            return !sessionManager.isLoggedIn();
        }

        return sessionManager.isCurrentSession(
                expectedSession
        );
    }

    private void saveLoginSession(
            LoginResponse loginResponse,
            SessionSnapshot expectedSession
    ) {
        if (!canUpdateUi()
                || sessionExecutor.isShutdown()) {
            return;
        }

        LoginResponse.LoginUser user =
                loginResponse.getUser();

        try {
            sessionExecutor.execute(() -> {

                if (screenDestroyed
                        || Thread.currentThread().isInterrupted()) {
                    return;
                }

                SessionSnapshot savedSnapshot = null;

                String failureMessage =
                        "Không thể lưu phiên đăng nhập. "
                                + "Vui lòng thử lại.";

                try {
                    if (!isExpectedSession(expectedSession)) {
                        runOnUiThread(() -> {

                            if (!canUpdateUi()) {
                                return;
                            }

                            handleLoginFailure(
                                    "Phiên đăng nhập đã thay đổi. "
                                            + "Vui lòng thử lại."
                            );
                        });

                        return;
                    }

                    boolean isSaved =
                            sessionManager.saveAuthenticatedSession(
                                    user.getId(),
                                    user.getFullName(),
                                    user.getEmail(),
                                    user.getRole(),
                                    loginResponse.getAccessToken(),
                                    loginResponse.getRefreshToken(),
                                    loginResponse.getTokenType(),
                                    loginResponse.getRefreshTokenExpiresInSeconds()
                            );

                    SessionSnapshot currentSnapshot =
                            sessionManager.getSessionSnapshot();

                    boolean belongsToLogin =
                            belongsToLoginAttempt(
                                    currentSnapshot,
                                    expectedSession,
                                    loginResponse
                            );

                    if (isSaved
                            && belongsToLogin
                            && currentSnapshot.isAuthenticated()) {

                        savedSnapshot = currentSnapshot;

                    } else if (belongsToLogin) {

                        sessionManager.logoutIfCurrent(
                                currentSnapshot
                        );

                    } else if (isSaved) {

                        failureMessage =
                                "Phiên đăng nhập đã thay đổi trong quá trình lưu. "
                                        + "Vui lòng thử lại.";
                    }

                } catch (RuntimeException exception) {

                    failureMessage =
                            "Đã xảy ra lỗi khi lưu phiên đăng nhập. "
                                    + "Vui lòng thử lại.";
                }

                final SessionSnapshot finalSnapshot =
                        savedSnapshot;

                final String finalFailureMessage =
                        failureMessage;

                runOnUiThread(() -> {

                    if (!canUpdateUi()) {
                        return;
                    }

                    if (finalSnapshot == null) {
                        handleLoginFailure(
                                finalFailureMessage
                        );
                        return;
                    }

                    if (!sessionManager.isCurrentSession(
                            finalSnapshot
                    )) {
                        handleLoginFailure(
                                "Phiên đăng nhập không còn hợp lệ. "
                                        + "Vui lòng thử lại."
                        );
                        return;
                    }

                    handleLoginSuccess(finalSnapshot);
                });
            });

        } catch (RejectedExecutionException exception) {
            handleLoginFailure(
                    "Không thể xử lý phiên đăng nhập."
            );
        }
    }

    private boolean belongsToLoginAttempt(
            SessionSnapshot currentSnapshot,
            SessionSnapshot expectedSession,
            LoginResponse loginResponse
    ) {
        if (currentSnapshot == null
                || loginResponse == null
                || loginResponse.getUser() == null
                || isBlank(currentSnapshot.getGeneration())) {
            return false;
        }

        if (expectedSession != null
                && expectedSession.getGeneration().equals(
                currentSnapshot.getGeneration()
        )) {
            return false;
        }

        LoginResponse.LoginUser user =
                loginResponse.getUser();

        return user.getId().equals(
                currentSnapshot.getUserId()
        )
                && user.getRole().equals(
                currentSnapshot.getUserRole()
        )
                && loginResponse.getAccessToken().equals(
                currentSnapshot.getAccessToken()
        )
                && loginResponse.getRefreshToken().equals(
                currentSnapshot.getRefreshToken()
        );
    }

    private void handleLoginSuccess(
            SessionSnapshot savedSnapshot
    ) {
        if (!canUpdateUi()) {
            return;
        }

        if (savedSnapshot == null
                || !savedSnapshot.isAuthenticated()
                || !sessionManager.isCurrentSession(
                savedSnapshot
        )) {

            handleLoginFailure(
                    "Phiên đăng nhập không hợp lệ."
            );

            return;
        }

        if (edtPassword.getText() != null) {
            edtPassword.getText().clear();
        }

        Toast.makeText(
                this,
                "Đăng nhập thành công",
                Toast.LENGTH_SHORT
        ).show();

        navigateAfterLogin(savedSnapshot);
    }

    private void handleLoginFailure(String message) {
        if (!canUpdateUi()) {
            return;
        }

        setLoginLoading(false);

        if (message == null
                || message.trim().isEmpty()) {
            message = "Đăng nhập không thành công.";
        }

        Toast.makeText(
                this,
                message,
                Toast.LENGTH_LONG
        ).show();
    }

    private void setLoginLoading(boolean loading) {
        isLoggingIn = loading;

        btnLogin.setEnabled(!loading);

        btnLogin.setText(
                loading
                        ? "Đang đăng nhập..."
                        : "Đăng nhập"
        );

        txtRegister.setEnabled(!loading);
        txtForgotPassword.setEnabled(!loading);
        txtContinueGuest.setEnabled(!loading);

        edtEmail.setEnabled(!loading);
        edtPassword.setEnabled(!loading);
    }

    private void navigateAfterLogin(
            SessionSnapshot savedSnapshot
    ) {
        if (!canUpdateUi()) {
            return;
        }

        if (savedSnapshot == null
                || !savedSnapshot.isAuthenticated()
                || !sessionManager.isCurrentSession(
                savedSnapshot
        )) {

            handleLoginFailure(
                    "Không tìm thấy phiên đăng nhập hợp lệ."
            );

            return;
        }

        String role = savedSnapshot.getUserRole();

        if (SessionManager.ROLE_ADMIN.equals(role)) {
            openAdminHome();
            return;
        }

        if (SessionManager.ROLE_BARBER.equals(role)) {
            openBarberHome();
            return;
        }

        if (SessionManager.ROLE_CUSTOMER.equals(role)) {
            openCustomerHome(savedSnapshot);
            return;
        }

        sessionManager.logoutIfCurrent(savedSnapshot);

        handleLoginFailure(
                "Vai trò tài khoản chưa được hỗ trợ."
        );
    }

    private void openAdminHome() {
        Intent intent = new Intent(
                LoginActivity.this,
                AdminMainActivity.class
        );

        intent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);
        finish();
    }

    private void openBarberHome() {
        Intent intent = new Intent(
                LoginActivity.this,
                BarberMainActivity.class
        );

        intent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);
        finish();
    }

    private void openCustomerHome(
            SessionSnapshot savedSnapshot
    ) {
        Intent intent = new Intent(
                LoginActivity.this,
                CustomerHomeActivity.class
        );

        intent.putExtra(
                CustomerHomeActivity.EXTRA_CUSTOMER_NAME,
                savedSnapshot.getUserName()
        );

        intent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);
        finish();
    }

    private void openGuestHome() {
        if (isLoggingIn || !canUpdateUi()) {
            return;
        }

        sessionManager.logout();

        Intent intent = new Intent(
                LoginActivity.this,
                GuestHomeActivity.class
        );

        intent.addFlags(
                Intent.FLAG_ACTIVITY_CLEAR_TOP
                        | Intent.FLAG_ACTIVITY_SINGLE_TOP
        );

        startActivity(intent);
        finish();
    }

    private boolean canUpdateUi() {
        return !screenDestroyed
                && !isFinishing()
                && !isDestroyed();
    }

    private boolean isBlank(String value) {
        return value == null
                || value.trim().isEmpty();
    }

    @Override
    protected void onDestroy() {
        screenDestroyed = true;

        sessionExecutor.shutdownNow();

        super.onDestroy();
    }
}