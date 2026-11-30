package com.example.barber_shop.ui.auth.otp;

import android.content.Intent;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.SystemClock;
import android.util.Patterns;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.example.barber_shop.R;
import com.example.barber_shop.data.remote.dto.response.VerifyOtpResponse;
import com.example.barber_shop.data.repository.AuthRepository;
import com.example.barber_shop.ui.auth.resetpassword.ResetPasswordActivity;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

public class VerifyOtpActivity extends AppCompatActivity {

    public static final String EXTRA_EMAIL = "extra_email";
    public static final String EXTRA_RESET_TOKEN = "extra_reset_token";
    public static final String EXTRA_RESET_TOKEN_EXPIRES_IN =
            "extra_reset_token_expires_in";

    private static final String STATE_RESEND_AVAILABLE_AT =
            "state_resend_available_at";

    private static final long RESEND_DELAY_MS = 60000L;
    private static final long COUNTDOWN_INTERVAL_MS = 1000L;

    private TextView txtOtpEmail;
    private TextView txtResendCountdown;
    private TextView txtResendOtp;
    private TextView txtBackForgot;

    private TextInputLayout tilOtp;
    private TextInputEditText edtOtp;
    private MaterialButton btnVerifyOtp;

    private CountDownTimer countDownTimer;

    private long resendAvailableAt = 0L;

    private String email;

    private boolean isVerifying = false;
    private boolean isResending = false;
    private boolean screenDestroyed = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_verify_otp);

        initViews();

        email = getIntent().getStringExtra(EXTRA_EMAIL);

        if (email == null) {
            email = "";
        }

        email = email.trim();

        if (email.isEmpty()
                || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {

            Toast.makeText(
                    this,
                    "Không tìm thấy email xác minh hợp lệ.",
                    Toast.LENGTH_SHORT
            ).show();

            finish();
            return;
        }

        txtOtpEmail.setText(email);

        setupListeners();

        if (savedInstanceState != null) {
            resendAvailableAt = savedInstanceState.getLong(
                    STATE_RESEND_AVAILABLE_AT,
                    0L
            );
        }

        if (resendAvailableAt <= 0L) {
            startResendCountdown();
        } else {
            resumeResendCountdown();
        }
    }

    private void initViews() {
        txtOtpEmail = findViewById(R.id.txtOtpEmail);
        txtResendCountdown = findViewById(R.id.txtResendCountdown);
        txtResendOtp = findViewById(R.id.txtResendOtp);
        txtBackForgot = findViewById(R.id.txtBackForgot);

        tilOtp = findViewById(R.id.tilOtp);
        edtOtp = findViewById(R.id.edtOtp);
        btnVerifyOtp = findViewById(R.id.btnVerifyOtp);
    }

    private void setupListeners() {
        btnVerifyOtp.setOnClickListener(v -> validateOtp());

        txtResendOtp.setOnClickListener(v -> resendOtp());

        txtBackForgot.setOnClickListener(v -> {
            if (isVerifying || isResending) {
                return;
            }

            finish();
        });
    }

    private void validateOtp() {
        if (isVerifying || isResending || screenDestroyed) {
            return;
        }

        String otp = edtOtp.getText() == null
                ? ""
                : edtOtp.getText().toString().trim();

        tilOtp.setError(null);

        if (otp.isEmpty()) {
            tilOtp.setError("Vui lòng nhập mã OTP");
            edtOtp.requestFocus();
            return;
        }

        if (!otp.matches("^[0-9]{6}$")) {
            tilOtp.setError("Mã OTP phải gồm đúng 6 chữ số");
            edtOtp.requestFocus();
            return;
        }

        performVerifyOtp(otp);
    }

    private void performVerifyOtp(String otp) {
        if (isVerifying || isResending || screenDestroyed) {
            return;
        }

        isVerifying = true;
        updateLoadingState();

        AuthRepository.verifyOtp(
                email,
                otp,
                result -> runOnUiThread(() -> {

                    if (!canUpdateUi()) {
                        return;
                    }

                    isVerifying = false;
                    updateLoadingState();

                    if (result == null) {
                        showError(
                                "Không nhận được kết quả xác minh từ Backend."
                        );
                        return;
                    }

                    if (!result.isSuccess()) {
                        handleVerifyError(result);
                        return;
                    }

                    VerifyOtpResponse response =
                            result.getVerifyOtpResponse();

                    if (response == null
                            || response.getResetToken() == null
                            || response.getResetToken().trim().isEmpty()
                            || response.getExpiresInSeconds() <= 0) {

                        showError(
                                "Backend không trả về thông tin xác minh hợp lệ."
                        );
                        return;
                    }

                    handleVerifySuccess(response);
                })
        );
    }

    private void handleVerifySuccess(
            VerifyOtpResponse response
    ) {
        if (!canUpdateUi()) {
            return;
        }

        if (countDownTimer != null) {
            countDownTimer.cancel();
            countDownTimer = null;
        }

        if (edtOtp.getText() != null) {
            edtOtp.getText().clear();
        }

        Toast.makeText(
                this,
                "Xác minh OTP thành công.",
                Toast.LENGTH_SHORT
        ).show();

        Intent intent = new Intent(
                VerifyOtpActivity.this,
                ResetPasswordActivity.class
        );

        intent.putExtra(
                EXTRA_EMAIL,
                email
        );

        intent.putExtra(
                EXTRA_RESET_TOKEN,
                response.getResetToken()
        );

        intent.putExtra(
                EXTRA_RESET_TOKEN_EXPIRES_IN,
                response.getExpiresInSeconds()
        );

        startActivity(intent);
        finish();
    }

    private void handleVerifyError(
            AuthRepository.AuthResult result
    ) {
        String message = result.getMessage();

        if (message == null || message.trim().isEmpty()) {
            message = "Không thể xác minh mã OTP.";
        }

        if (result.getStatus()
                == AuthRepository.AuthStatus.INVALID_OR_EXPIRED_OTP
                || result.getStatus()
                == AuthRepository.AuthStatus.VALIDATION_ERROR) {

            tilOtp.setError(message);
            edtOtp.requestFocus();
        }

        showError(message);
    }

    private void resendOtp() {
        if (isVerifying || isResending || screenDestroyed) {
            return;
        }

        long remaining = resendAvailableAt
                - SystemClock.elapsedRealtime();

        if (remaining > 0L) {
            return;
        }

        isResending = true;
        updateLoadingState();

        AuthRepository.resendOtp(
                email,
                result -> runOnUiThread(() -> {

                    if (!canUpdateUi()) {
                        return;
                    }

                    isResending = false;

                    if (result == null) {
                        updateLoadingState();

                        showError(
                                "Không nhận được kết quả gửi lại OTP."
                        );
                        return;
                    }

                    if (!result.isSuccess()) {
                        updateLoadingState();

                        showError(result.getMessage());
                        return;
                    }

                    tilOtp.setError(null);

                    if (edtOtp.getText() != null) {
                        edtOtp.getText().clear();
                    }

                    startResendCountdown();
                    updateLoadingState();

                    Toast.makeText(
                            this,
                            result.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                })
        );
    }

    private void startResendCountdown() {
        resendAvailableAt = SystemClock.elapsedRealtime()
                + RESEND_DELAY_MS;

        resumeResendCountdown();
    }

    private void resumeResendCountdown() {
        if (countDownTimer != null) {
            countDownTimer.cancel();
            countDownTimer = null;
        }

        long remaining = resendAvailableAt
                - SystemClock.elapsedRealtime();

        if (remaining <= 0L) {
            renderResendState();
            return;
        }

        renderResendState();

        countDownTimer = new CountDownTimer(
                remaining,
                COUNTDOWN_INTERVAL_MS
        ) {
            @Override
            public void onTick(long millisUntilFinished) {
                renderResendState();
            }

            @Override
            public void onFinish() {
                countDownTimer = null;
                renderResendState();
            }
        };

        countDownTimer.start();
    }

    private void renderResendState() {
        long remaining = resendAvailableAt
                - SystemClock.elapsedRealtime();

        boolean isBusy = isVerifying || isResending;

        if (remaining > 0L) {
            long seconds = (remaining + 999L) / 1000L;

            txtResendCountdown.setText(
                    "Bạn có thể gửi lại mã sau "
                            + seconds + " giây"
            );

            txtResendOtp.setEnabled(false);
            txtResendOtp.setAlpha(0.5f);
        } else {
            txtResendCountdown.setText(
                    "Chưa nhận được mã OTP?"
            );

            txtResendOtp.setEnabled(!isBusy);
            txtResendOtp.setAlpha(isBusy ? 0.5f : 1.0f);
        }
    }

    private void updateLoadingState() {
        boolean isBusy = isVerifying || isResending;

        btnVerifyOtp.setEnabled(!isBusy);

        btnVerifyOtp.setText(
                isVerifying
                        ? "Đang xác minh..."
                        : "Xác minh OTP"
        );

        edtOtp.setEnabled(!isBusy);
        txtBackForgot.setEnabled(!isBusy);

        renderResendState();

        if (isResending) {
            txtResendCountdown.setText(
                    "Đang gửi lại mã OTP..."
            );
        }
    }

    private void showError(String message) {
        if (!canUpdateUi()) {
            return;
        }

        if (message == null || message.trim().isEmpty()) {
            message = "Đã xảy ra lỗi. Vui lòng thử lại.";
        }

        Toast.makeText(
                this,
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
                STATE_RESEND_AVAILABLE_AT,
                resendAvailableAt
        );

        super.onSaveInstanceState(outState);
    }

    @Override
    protected void onDestroy() {
        screenDestroyed = true;

        if (countDownTimer != null) {
            countDownTimer.cancel();
            countDownTimer = null;
        }

        super.onDestroy();
    }
}