
package com.example.barber_shop.ui.auth.forgotpassword;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.barber_shop.R;
import com.example.barber_shop.data.repository.AuthRepository;
import com.example.barber_shop.ui.auth.otp.VerifyOtpActivity;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

public class ForgotPasswordActivity extends AppCompatActivity {

    private static final int MAX_EMAIL_LENGTH = 255;

    private TextInputLayout tilEmail;
    private TextInputEditText edtEmail;
    private MaterialButton btnSendOtp;
    private TextView txtBackLogin;

    private boolean isSendingOtp = false;
    private boolean screenDestroyed = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_forgot_password);

        initViews();
        setupListeners();
    }

    private void initViews() {
        tilEmail = findViewById(R.id.tilEmail);
        edtEmail = findViewById(R.id.edtEmail);
        btnSendOtp = findViewById(R.id.btnSendOtp);
        txtBackLogin = findViewById(R.id.txtBackLogin);
    }

    private void setupListeners() {
        btnSendOtp.setOnClickListener(v -> validateEmail());

        txtBackLogin.setOnClickListener(v -> {
            if (isSendingOtp) {
                return;
            }

            finish();
        });
    }

    private void validateEmail() {
        if (isSendingOtp || screenDestroyed) {
            return;
        }

        String email = edtEmail.getText() == null
                ? ""
                : edtEmail.getText().toString().trim();

        tilEmail.setError(null);

        if (email.isEmpty()) {
            tilEmail.setError("Vui lòng nhập email");
            edtEmail.requestFocus();
            return;
        }

        if (email.length() > MAX_EMAIL_LENGTH
                || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            tilEmail.setError("Email không hợp lệ");
            edtEmail.requestFocus();
            return;
        }

        performForgotPassword(email);
    }

    private void performForgotPassword(String email) {
        if (isSendingOtp || screenDestroyed) {
            return;
        }

        setSendingOtp(true);

        AuthRepository.forgotPassword(
                email,
                result -> runOnUiThread(() -> {
                    if (screenDestroyed
                            || isFinishing()
                            || isDestroyed()) {
                        return;
                    }

                    if (result == null) {
                        handleForgotPasswordFailure(
                                "Không nhận được kết quả từ Backend."
                        );
                        return;
                    }

                    if (!result.isSuccess()) {
                        handleForgotPasswordError(result);
                        return;
                    }

                    handleForgotPasswordSuccess(
                            email,
                            result.getMessage()
                    );
                })
        );
    }

    private void handleForgotPasswordSuccess(
            String email,
            String message
    ) {
        setSendingOtp(false);

        if (message == null || message.trim().isEmpty()) {
            message = "Nếu email đã được đăng ký, mã OTP sẽ được gửi đến email của bạn.";
        }

        Toast.makeText(
                this,
                message,
                Toast.LENGTH_LONG
        ).show();

        Intent intent = new Intent(
                ForgotPasswordActivity.this,
                VerifyOtpActivity.class
        );

        intent.putExtra(
                VerifyOtpActivity.EXTRA_EMAIL,
                email
        );

        startActivity(intent);
    }

    private void handleForgotPasswordError(
            AuthRepository.AuthResult result
    ) {
        setSendingOtp(false);

        String message = result.getMessage();

        if (message == null || message.trim().isEmpty()) {
            message = "Không thể gửi yêu cầu khôi phục mật khẩu.";
        }

        if (result.getStatus()
                == AuthRepository.AuthStatus.VALIDATION_ERROR) {
            tilEmail.setError(message);
            edtEmail.requestFocus();
        }

        Toast.makeText(
                this,
                message,
                Toast.LENGTH_LONG
        ).show();
    }

    private void handleForgotPasswordFailure(String message) {
        setSendingOtp(false);

        Toast.makeText(
                this,
                message,
                Toast.LENGTH_LONG
        ).show();
    }

    private void setSendingOtp(boolean sending) {
        isSendingOtp = sending;

        btnSendOtp.setEnabled(!sending);
        btnSendOtp.setText(
                sending ? "Đang gửi mã OTP..." : "Gửi mã OTP"
        );

        edtEmail.setEnabled(!sending);
        txtBackLogin.setEnabled(!sending);
    }

    @Override
    protected void onDestroy() {
        screenDestroyed = true;
        super.onDestroy();
    }
}
