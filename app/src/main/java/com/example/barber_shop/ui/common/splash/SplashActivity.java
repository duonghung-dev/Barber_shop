package com.example.barber_shop.ui.common.splash;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.splashscreen.SplashScreen;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.core.session.SessionManager.SessionSnapshot;
import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.AuthMeResponse;
import com.example.barber_shop.data.repository.AuthSessionRepository;
import com.example.barber_shop.data.repository.AuthSessionRepository.SessionValidationResult;
import com.example.barber_shop.data.repository.AuthSessionRepository.SessionValidationStatus;
import com.example.barber_shop.ui.admin.dashboard.AdminMainActivity;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.example.barber_shop.ui.barber.home.BarberMainActivity;
import com.example.barber_shop.ui.customer.home.CustomerHomeActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

import retrofit2.Call;

public class SplashActivity extends AppCompatActivity {

    private static final long SPLASH_DURATION_MS = 1200L;

    private SessionManager sessionManager;

    private TextView txtSplashSlogan;

    private final Handler handler =
            new Handler(Looper.getMainLooper());

    private final ExecutorService sessionExecutor =
            Executors.newSingleThreadExecutor();

    private final Runnable navigationRunnable =
            this::checkSessionAndNavigate;

    private final Object validationLock =
            new Object();

    private Call<ApiResponse<AuthMeResponse>>
            sessionValidationCall;

    private AlertDialog retryDialog;

    private volatile boolean screenDestroyed = false;

    private volatile int validationVersion = 0;

    private boolean isValidating = false;

    private boolean isNavigating = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        SplashScreen.installSplashScreen(this);

        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_splash);

        sessionManager = new SessionManager(this);

        txtSplashSlogan = findViewById(
                R.id.txtSplashSlogan
        );

        handler.postDelayed(
                navigationRunnable,
                SPLASH_DURATION_MS
        );
    }

    private void checkSessionAndNavigate() {
        if (!canUpdateUi() || isValidating) {
            return;
        }

        dismissRetryDialog();

        final int currentVersion = ++validationVersion;

        cancelSessionValidation();

        isValidating = true;

        updateSplashStatus(
                "Đang xác minh phiên đăng nhập..."
        );

        try {
            sessionExecutor.execute(() -> {

                if (screenDestroyed
                        || currentVersion != validationVersion) {
                    return;
                }

                try {
                    Call<ApiResponse<AuthMeResponse>> call =
                            AuthSessionRepository.validateSession(
                                    getApplicationContext(),
                                    result -> handler.post(() ->
                                            handleValidationResult(
                                                    currentVersion,
                                                    result
                                            )
                                    )
                            );

                    registerValidationCall(
                            currentVersion,
                            call
                    );

                } catch (RuntimeException exception) {

                    handler.post(() ->
                            handleValidationError(
                                    currentVersion,
                                    "Không thể khởi tạo yêu cầu xác minh phiên đăng nhập."
                            )
                    );
                }
            });

        } catch (RejectedExecutionException exception) {

            handleValidationError(
                    currentVersion,
                    "Không thể thực hiện kiểm tra phiên đăng nhập."
            );
        }
    }

    private void registerValidationCall(
            int currentVersion,
            Call<ApiResponse<AuthMeResponse>> call
    ) {
        if (call == null) {
            return;
        }

        synchronized (validationLock) {

            if (screenDestroyed
                    || currentVersion != validationVersion) {

                call.cancel();
                return;
            }

            sessionValidationCall = call;
        }
    }

    private void handleValidationResult(
            int currentVersion,
            SessionValidationResult result
    ) {
        if (!canHandleValidationResult(currentVersion)) {
            return;
        }

        isValidating = false;

        if (result == null) {

            showRetryDialog(
                    "Không nhận được kết quả xác minh phiên đăng nhập."
            );

            return;
        }

        if (result.isVerified()) {

            handleVerifiedSession(result);

            return;
        }

        if (result.requiresReauthentication()) {

            handleReauthentication(result);

            return;
        }

        if (result.getStatus()
                == SessionValidationStatus.SESSION_CHANGED) {

            showRetryDialog(
                    "Phiên đăng nhập đã thay đổi. Vui lòng kiểm tra lại."
            );

            return;
        }

        showRetryDialog(result.getMessage());
    }

    private void handleVerifiedSession(
            SessionValidationResult result
    ) {
        if (!canUpdateUi()) {
            return;
        }

        AuthMeResponse user = result.getUser();

        String expectedGeneration =
                result.getSessionGeneration();

        if (user == null
                || !user.isValid()
                || expectedGeneration == null
                || expectedGeneration.trim().isEmpty()) {

            showRetryDialog(
                    "Thông tin tài khoản được xác minh không hợp lệ."
            );

            return;
        }

        SessionSnapshot currentSnapshot;

        try {
            currentSnapshot =
                    sessionManager.getSessionSnapshot();

        } catch (RuntimeException exception) {

            showRetryDialog(
                    "Không thể đọc thông tin phiên đăng nhập hiện tại."
            );

            return;
        }

        if (currentSnapshot == null) {

            showRetryDialog(
                    "Phiên đăng nhập không còn tồn tại. Vui lòng kiểm tra lại."
            );

            return;
        }

        boolean sameSession =
                expectedGeneration.equals(
                        currentSnapshot.getGeneration()
                )
                        && user.getId().equals(
                        currentSnapshot.getUserId()
                )
                        && user.getRole().equals(
                        currentSnapshot.getUserRole()
                );

        if (!sameSession) {

            showRetryDialog(
                    "Phiên đăng nhập đã thay đổi trong quá trình xác minh."
            );

            return;
        }

        if (!currentSnapshot.isAuthenticated()) {

            showRetryDialog(
                    "Phiên đăng nhập không còn hợp lệ. Vui lòng kiểm tra lại."
            );

            return;
        }

        updateSplashStatus(
                "Đang mở ứng dụng..."
        );

        navigateToNextScreen(
                user.getRole()
        );
    }

    private void handleReauthentication(
            SessionValidationResult result
    ) {
        if (!canUpdateUi()) {
            return;
        }

        if (sessionManager.isLoggedIn()) {

            showRetryDialog(
                    "Phiên đăng nhập đã thay đổi. Vui lòng kiểm tra lại."
            );

            return;
        }

        if (result.getStatus()
                != SessionValidationStatus.SIGNED_OUT) {

            String message = result.getMessage();

            if (message == null
                    || message.trim().isEmpty()) {

                message =
                        "Phiên đăng nhập không còn hợp lệ. Vui lòng đăng nhập lại.";
            }

            Toast.makeText(
                    this,
                    message,
                    Toast.LENGTH_LONG
            ).show();
        }

        openLogin();
    }

    private void handleValidationError(
            int currentVersion,
            String message
    ) {
        if (!canHandleValidationResult(currentVersion)) {
            return;
        }

        isValidating = false;

        showRetryDialog(message);
    }

    private void showRetryDialog(String message) {
        if (!canUpdateUi()) {
            return;
        }

        isValidating = false;

        dismissRetryDialog();

        updateSplashStatus(
                "Chưa xác minh được phiên đăng nhập"
        );

        String displayMessage = message;

        if (displayMessage == null
                || displayMessage.trim().isEmpty()) {

            displayMessage =
                    "Không thể xác minh phiên đăng nhập. Vui lòng thử lại.";
        }

        AlertDialog dialog =
                new MaterialAlertDialogBuilder(this)
                        .setTitle(
                                "Không thể xác minh phiên"
                        )
                        .setMessage(displayMessage)
                        .setCancelable(false)
                        .setPositiveButton(
                                "Thử lại",
                                (dialogInterface, which) ->
                                        checkSessionAndNavigate()
                        )
                        .setNegativeButton(
                                "Thoát",
                                (dialogInterface, which) ->
                                        finish()
                        )
                        .create();

        retryDialog = dialog;

        dialog.setOnDismissListener(
                dialogInterface -> {

                    if (retryDialog == dialog) {
                        retryDialog = null;
                    }
                }
        );

        dialog.show();
    }

    private void dismissRetryDialog() {
        AlertDialog dialog = retryDialog;

        retryDialog = null;

        if (dialog != null) {
            dialog.dismiss();
        }
    }

    private void updateSplashStatus(String message) {
        if (txtSplashSlogan != null
                && canUpdateUi()) {

            txtSplashSlogan.setText(message);
        }
    }

    private void navigateToNextScreen(String userRole) {
        if (!canUpdateUi()) {
            return;
        }

        if (SessionManager.ROLE_ADMIN.equals(userRole)) {
            openAdminHome();
            return;
        }

        if (SessionManager.ROLE_BARBER.equals(userRole)) {
            openBarberHome();
            return;
        }

        if (SessionManager.ROLE_CUSTOMER.equals(userRole)) {
            openCustomerHome();
            return;
        }

        showRetryDialog(
                "Phân quyền tài khoản không được hệ thống hỗ trợ."
        );
    }

    private void openAdminHome() {
        navigateToActivity(AdminMainActivity.class);
    }

    private void openBarberHome() {
        navigateToActivity(BarberMainActivity.class);
    }

    private void openCustomerHome() {
        Intent intent = new Intent(
                SplashActivity.this,
                CustomerHomeActivity.class
        );

        intent.putExtra(
                CustomerHomeActivity.EXTRA_CUSTOMER_NAME,
                sessionManager.getUserName()
        );

        startAndFinish(intent);
    }

    private void openLogin() {
        navigateToActivity(LoginActivity.class);
    }

    private void navigateToActivity(Class<?> activityClass) {
        Intent intent = new Intent(
                SplashActivity.this,
                activityClass
        );

        startAndFinish(intent);
    }

    private void startAndFinish(Intent intent) {
        if (!canUpdateUi()) {
            return;
        }

        isNavigating = true;

        isValidating = false;

        validationVersion++;

        handler.removeCallbacks(
                navigationRunnable
        );

        cancelSessionValidation();

        dismissRetryDialog();

        intent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);

        finish();
    }

    private boolean canHandleValidationResult(
            int currentVersion
    ) {
        return canUpdateUi()
                && isValidating
                && currentVersion == validationVersion;
    }

    private boolean canUpdateUi() {
        return !screenDestroyed
                && !isNavigating
                && !isFinishing()
                && !isDestroyed();
    }

    private void cancelSessionValidation() {
        synchronized (validationLock) {

            if (sessionValidationCall != null) {

                sessionValidationCall.cancel();

                sessionValidationCall = null;
            }
        }
    }

    @Override
    protected void onDestroy() {
        screenDestroyed = true;

        validationVersion++;

        handler.removeCallbacksAndMessages(null);

        cancelSessionValidation();

        dismissRetryDialog();

        sessionExecutor.shutdownNow();

        super.onDestroy();
    }
}