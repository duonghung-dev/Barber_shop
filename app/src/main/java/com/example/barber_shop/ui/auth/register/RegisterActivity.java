package com.example.barber_shop.ui.auth.register;

import android.os.Bundle;
import android.util.Patterns;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.barber_shop.R;
import com.example.barber_shop.data.repository.AuthRepository;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

public class RegisterActivity extends AppCompatActivity {

    private static final int MIN_NAME_LENGTH = 2;
    private static final int MAX_NAME_LENGTH = 100;
    private static final int MAX_EMAIL_LENGTH = 255;
    private static final int MIN_PASSWORD_LENGTH = 8;
    private static final int MAX_PASSWORD_LENGTH = 128;

    private static final String PHONE_REGEX = "^0[35789][0-9]{8}$";

    private TextInputLayout tilFullName;
    private TextInputLayout tilEmail;
    private TextInputLayout tilPhone;
    private TextInputLayout tilPassword;
    private TextInputLayout tilConfirmPassword;

    private TextInputEditText edtFullName;
    private TextInputEditText edtEmail;
    private TextInputEditText edtPhone;
    private TextInputEditText edtPassword;
    private TextInputEditText edtConfirmPassword;

    private MaterialButton btnRegister;
    private TextView txtLogin;

    private boolean isRegistering = false;
    private boolean screenDestroyed = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        WindowCompat.setDecorFitsSystemWindows(
                getWindow(),
                false
        );

        getWindow().setSoftInputMode(
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        );

        setContentView(R.layout.activity_register);

        setupKeyboardHandling();
        initViews();
        setupListeners();
    }

    private void setupKeyboardHandling() {
        ViewGroup content = findViewById(android.R.id.content);

        int initialLeft = content.getPaddingLeft();
        int initialTop = content.getPaddingTop();
        int initialRight = content.getPaddingRight();
        int initialBottom = content.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                content,
                (view, windowInsets) -> {

                    Insets systemBars = windowInsets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
                                    | WindowInsetsCompat.Type.displayCutout()
                    );

                    Insets keyboard = windowInsets.getInsets(
                            WindowInsetsCompat.Type.ime()
                    );

                    int bottomInset = Math.max(
                            systemBars.bottom,
                            keyboard.bottom
                    );

                    view.setPadding(
                            initialLeft + systemBars.left,
                            initialTop + systemBars.top,
                            initialRight + systemBars.right,
                            initialBottom + bottomInset
                    );

                    return WindowInsetsCompat.CONSUMED;
                }
        );

        ViewCompat.requestApplyInsets(content);
    }

    private void initViews() {
        tilFullName = findViewById(R.id.tilFullName);
        tilEmail = findViewById(R.id.tilEmail);
        tilPhone = findViewById(R.id.tilPhone);
        tilPassword = findViewById(R.id.tilPassword);
        tilConfirmPassword = findViewById(R.id.tilConfirmPassword);

        edtFullName = findViewById(R.id.edtFullName);
        edtEmail = findViewById(R.id.edtEmail);
        edtPhone = findViewById(R.id.edtPhone);
        edtPassword = findViewById(R.id.edtPassword);
        edtConfirmPassword = findViewById(R.id.edtConfirmPassword);

        btnRegister = findViewById(R.id.btnRegister);
        txtLogin = findViewById(R.id.txtLogin);
    }

    private void setupListeners() {
        btnRegister.setOnClickListener(v -> validateRegister());

        txtLogin.setOnClickListener(v -> {
            if (isRegistering) {
                return;
            }

            finish();
        });
    }

    private void validateRegister() {
        if (isRegistering || screenDestroyed) {
            return;
        }

        String fullName = getInput(edtFullName).trim();
        String email = getInput(edtEmail).trim();
        String phone = getInput(edtPhone).trim();
        String password = getInput(edtPassword);
        String confirmPassword = getInput(edtConfirmPassword);

        clearErrors();

        boolean isValid = true;

        if (fullName.isEmpty()) {
            tilFullName.setError("Vui lòng nhập họ và tên");
            isValid = false;
        } else if (fullName.length() < MIN_NAME_LENGTH
                || fullName.length() > MAX_NAME_LENGTH) {
            tilFullName.setError(
                    "Họ tên phải có từ 2 đến 100 ký tự"
            );
            isValid = false;
        }

        if (email.isEmpty()) {
            tilEmail.setError("Vui lòng nhập email");
            isValid = false;
        } else if (email.length() > MAX_EMAIL_LENGTH
                || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            tilEmail.setError("Email không hợp lệ");
            isValid = false;
        }

        if (phone.isEmpty()) {
            tilPhone.setError("Vui lòng nhập số điện thoại");
            isValid = false;
        } else if (!phone.matches(PHONE_REGEX)) {
            tilPhone.setError(
                    "Số điện thoại Việt Nam không hợp lệ"
            );
            isValid = false;
        }

        if (password.isEmpty()) {
            tilPassword.setError("Vui lòng nhập mật khẩu");
            isValid = false;
        } else if (password.length() < MIN_PASSWORD_LENGTH
                || password.length() > MAX_PASSWORD_LENGTH) {
            tilPassword.setError(
                    "Mật khẩu phải có từ 8 đến 128 ký tự"
            );
            isValid = false;
        }

        if (confirmPassword.isEmpty()) {
            tilConfirmPassword.setError(
                    "Vui lòng xác nhận mật khẩu"
            );
            isValid = false;
        } else if (!confirmPassword.equals(password)) {
            tilConfirmPassword.setError(
                    "Mật khẩu xác nhận không khớp"
            );
            isValid = false;
        }

        if (!isValid) {
            return;
        }

        performRegister(
                fullName,
                email,
                phone,
                password
        );
    }

    private void performRegister(
            String fullName,
            String email,
            String phone,
            String password
    ) {
        if (isRegistering || screenDestroyed) {
            return;
        }

        setRegisterLoading(true);

        AuthRepository.register(
                fullName,
                email,
                phone,
                password,
                result -> runOnUiThread(() -> {
                    if (screenDestroyed
                            || isFinishing()
                            || isDestroyed()) {
                        return;
                    }

                    if (result == null) {
                        handleRegisterFailure(
                                "Không nhận được kết quả đăng ký."
                        );
                        return;
                    }

                    if (!result.isSuccess()) {
                        handleRegisterError(result);
                        return;
                    }

                    handleRegisterSuccess();
                })
        );
    }

    private void handleRegisterError(
            AuthRepository.AuthResult result
    ) {
        setRegisterLoading(false);

        String message = result.getMessage();

        if (message == null || message.trim().isEmpty()) {
            message = "Đăng ký tài khoản thất bại.";
        }

        if (result.getStatus()
                == AuthRepository.AuthStatus.EMAIL_ALREADY_EXISTS) {

            tilEmail.setError(message);
            edtEmail.requestFocus();
        }

        Toast.makeText(
                this,
                message,
                Toast.LENGTH_LONG
        ).show();
    }

    private void handleRegisterFailure(String message) {
        setRegisterLoading(false);

        Toast.makeText(
                this,
                message,
                Toast.LENGTH_LONG
        ).show();
    }

    private void handleRegisterSuccess() {
        setRegisterLoading(false);

        if (edtPassword.getText() != null) {
            edtPassword.getText().clear();
        }

        if (edtConfirmPassword.getText() != null) {
            edtConfirmPassword.getText().clear();
        }

        Toast.makeText(
                this,
                "Đăng ký thành công! Vui lòng đăng nhập.",
                Toast.LENGTH_LONG
        ).show();

        finish();
    }

    private void setRegisterLoading(boolean loading) {
        isRegistering = loading;

        btnRegister.setEnabled(!loading);
        btnRegister.setText(
                loading ? "Đang đăng ký..." : "Đăng ký"
        );

        txtLogin.setEnabled(!loading);

        edtFullName.setEnabled(!loading);
        edtEmail.setEnabled(!loading);
        edtPhone.setEnabled(!loading);
        edtPassword.setEnabled(!loading);
        edtConfirmPassword.setEnabled(!loading);
    }

    private String getInput(TextInputEditText input) {
        return input.getText() == null
                ? ""
                : input.getText().toString();
    }

    private void clearErrors() {
        tilFullName.setError(null);
        tilEmail.setError(null);
        tilPhone.setError(null);
        tilPassword.setError(null);
        tilConfirmPassword.setError(null);
    }

    @Override
    protected void onDestroy() {
        screenDestroyed = true;
        super.onDestroy();
    }
}