
package com.example.barber_shop.ui.auth.resetpassword;

import android.content.Intent;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.Patterns;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.example.barber_shop.R;
import com.example.barber_shop.data.repository.AuthRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.example.barber_shop.ui.auth.otp.VerifyOtpActivity;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

public class ResetPasswordActivity extends AppCompatActivity {

    private static final int MIN_PASSWORD_LENGTH = 8;
    private static final int MAX_PASSWORD_LENGTH = 128;
    private static final int MAX_EMAIL_LENGTH = 255;

    private static final String RESET_TOKEN_REGEX = "^[0-9a-f]{64}$";
    private static final String STATE_TOKEN_EXPIRES_AT =
            "state_token_expires_at";

    private TextInputLayout tilNewPassword;
    private TextInputLayout tilConfirmPassword;

    private TextInputEditText edtNewPassword;
    private TextInputEditText edtConfirmPassword;

    private MaterialButton btnResetPassword;
    private TextView txtBack;

    private String email;
    private String resetToken;

    private long tokenExpiresAtElapsedRealtime;

    private boolean isResetting = false;
    private boolean screenDestroyed = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_reset_password);

        initViews();

        if (!readRecoveryData(savedInstanceState)) {
            return;
        }

        setupListeners();
    }

    private void initViews() {
        tilNewPassword = findViewById(R.id.tilNewPassword);
        tilConfirmPassword = findViewById(R.id.tilConfirmPassword);

        edtNewPassword = findViewById(R.id.edtNewPassword);
        edtConfirmPassword = findViewById(R.id.edtConfirmPassword);

        btnResetPassword = findViewById(R.id.btnResetPassword);
        txtBack = findViewById(R.id.txtBack);

        edtNewPassword.setSaveEnabled(false);
        edtConfirmPassword.setSaveEnabled(false);
    }

    private boolean readRecoveryData(Bundle savedInstanceState) {
        Intent intent = getIntent();

        email = intent.getStringExtra(
                VerifyOtpActivity.EXTRA_EMAIL
        );

        resetToken = intent.getStringExtra(
                VerifyOtpActivity.EXTRA_RESET_TOKEN
        );

        long expiresInSeconds = intent.getLongExtra(
                VerifyOtpActivity.EXTRA_RESET_TOKEN_EXPIRES_IN,
                0L
        );

        if (email == null) {
            email = "";
        }

        email = email.trim();

        if (email.isEmpty()
                || email.length() > MAX_EMAIL_LENGTH
                || email.indexOf('\0') >= 0
                || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {

            showMessage(
                    "Không tìm thấy email khôi phục hợp lệ. Vui lòng thực hiện lại."
            );

            finish();
            return false;
        }

        if (resetToken == null
                || !resetToken.matches(RESET_TOKEN_REGEX)) {

            showMessage(
                    "Không tìm thấy mã xác nhận hợp lệ. Vui lòng xác minh OTP lại."
            );

            finish();
            return false;
        }

        if (expiresInSeconds <= 0L) {
            showMessage(
                    "Mã xác nhận đã hết hạn. Vui lòng thực hiện lại."
            );

            finish();
            return false;
        }

        if (savedInstanceState != null
                && savedInstanceState.containsKey(STATE_TOKEN_EXPIRES_AT)) {

            tokenExpiresAtElapsedRealtime =
                    savedInstanceState.getLong(
                            STATE_TOKEN_EXPIRES_AT,
                            0L
                    );

        } else {
            long currentTime = SystemClock.elapsedRealtime();

            long maxSeconds =
                    (Long.MAX_VALUE - currentTime) / 1000L;

            long safeSeconds = Math.min(
                    expiresInSeconds,
                    maxSeconds
            );

            tokenExpiresAtElapsedRealtime =
                    currentTime + safeSeconds * 1000L;
        }

        if (isResetTokenExpired()) {
            showMessage(
                    "Mã xác nhận đã hết hạn. Vui lòng xác minh OTP lại."
            );

            finish();
            return false;
        }

        return true;
    }

    private void setupListeners() {
        btnResetPassword.setOnClickListener(
                v -> validatePassword()
        );

        txtBack.setOnClickListener(v -> {
            if (isResetting) {
                return;
            }

            finish();
        });
    }

    private void validatePassword() {
        if (isResetting || screenDestroyed) {
            return;
        }

        if (isResetTokenExpired()) {
            showMessage(
                    "Mã xác nhận đã hết hạn. Vui lòng xác minh OTP lại."
            );

            finish();
            return;
        }

        String newPassword =
                edtNewPassword.getText() == null
                        ? ""
                        : edtNewPassword.getText().toString();

        String confirmPassword =
                edtConfirmPassword.getText() == null
                        ? ""
                        : edtConfirmPassword.getText().toString();

        tilNewPassword.setError(null);
        tilConfirmPassword.setError(null);

        boolean isValid = true;

        if (newPassword.isEmpty()) {
            tilNewPassword.setError(
                    "Vui lòng nhập mật khẩu mới"
            );

            isValid = false;

        } else if (newPassword.length() < MIN_PASSWORD_LENGTH) {
            tilNewPassword.setError(
                    "Mật khẩu phải có ít nhất 8 ký tự"
            );

            isValid = false;

        } else if (newPassword.length() > MAX_PASSWORD_LENGTH) {
            tilNewPassword.setError(
                    "Mật khẩu không được vượt quá 128 ký tự"
            );

            isValid = false;
        }

        if (confirmPassword.isEmpty()) {
            tilConfirmPassword.setError(
                    "Vui lòng xác nhận mật khẩu mới"
            );

            isValid = false;

        } else if (!confirmPassword.equals(newPassword)) {
            tilConfirmPassword.setError(
                    "Mật khẩu xác nhận không khớp"
            );

            isValid = false;
        }

        if (!isValid) {
            if (tilNewPassword.getError() != null) {
                edtNewPassword.requestFocus();
            } else {
                edtConfirmPassword.requestFocus();
            }

            return;
        }

        performResetPassword(newPassword);
    }

    private void performResetPassword(String newPassword) {
        if (isResetting || screenDestroyed) {
            return;
        }

        setResetting(true);

        AuthRepository.resetPassword(
                email,
                resetToken,
                newPassword,
                result -> runOnUiThread(() -> {

                    if (!canUpdateUi()) {
                        return;
                    }

                    setResetting(false);

                    if (result == null) {
                        showMessage(
                                "Không nhận được kết quả từ Backend."
                        );

                        return;
                    }

                    if (!result.isSuccess()) {
                        handleResetPasswordError(result);
                        return;
                    }

                    handleResetPasswordSuccess(
                            result.getMessage()
                    );
                })
        );
    }

    private void handleResetPasswordError(
            AuthRepository.AuthResult result
    ) {
        String message = result.getMessage();

        if (message == null || message.trim().isEmpty()) {
            message = "Không thể đặt lại mật khẩu. Vui lòng thử lại.";
        }

        if (result.getStatus()
                == AuthRepository.AuthStatus.INVALID_OR_EXPIRED_RESET_TOKEN) {

            showMessage(message);
            finish();
            return;
        }

        if (result.getStatus()
                == AuthRepository.AuthStatus.VALIDATION_ERROR) {

            tilNewPassword.setError(message);
            edtNewPassword.requestFocus();
        }

        showMessage(message);
    }

    private void handleResetPasswordSuccess(String message) {
        if (!canUpdateUi()) {
            return;
        }

        if (edtNewPassword.getText() != null) {
            edtNewPassword.getText().clear();
        }

        if (edtConfirmPassword.getText() != null) {
            edtConfirmPassword.getText().clear();
        }

        resetToken = null;

        getIntent().removeExtra(
                VerifyOtpActivity.EXTRA_RESET_TOKEN
        );

        getIntent().removeExtra(
                VerifyOtpActivity.EXTRA_RESET_TOKEN_EXPIRES_IN
        );

        if (message == null || message.trim().isEmpty()) {
            message = "Đặt lại mật khẩu thành công. Vui lòng đăng nhập lại.";
        }

        showMessage(message);

        Intent intent = new Intent(
                ResetPasswordActivity.this,
                LoginActivity.class
        );

        intent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);
        finish();
    }

    private boolean isResetTokenExpired() {
        return tokenExpiresAtElapsedRealtime <= 0L
                || SystemClock.elapsedRealtime()
                >= tokenExpiresAtElapsedRealtime;
    }

    private void setResetting(boolean resetting) {
        isResetting = resetting;

        btnResetPassword.setEnabled(!resetting);

        btnResetPassword.setText(
                resetting
                        ? "Đang đặt lại mật khẩu..."
                        : "Đặt lại mật khẩu"
        );

        edtNewPassword.setEnabled(!resetting);
        edtConfirmPassword.setEnabled(!resetting);
        txtBack.setEnabled(!resetting);
    }

    private void showMessage(String message) {
        if (message == null || message.trim().isEmpty()) {
            message = "Đã xảy ra lỗi. Vui lòng thử lại.";
        }

        Toast.makeText(
                getApplicationContext(),
                message,
                Toast.LENGTH_LONG
        ).show();
    }

    private boolean canUpdateUi() {
        return !screenDestroyed
                && !isFinishing()
                && !isDestroyed();
    }

    @Override
    protected void onSaveInstanceState(
            @NonNull Bundle outState
    ) {
        outState.putLong(
                STATE_TOKEN_EXPIRES_AT,
                tokenExpiresAtElapsedRealtime
        );

        super.onSaveInstanceState(outState);
    }

    @Override
    protected void onDestroy() {
        screenDestroyed = true;
        super.onDestroy();
    }
}
