package com.example.barber_shop.ui.customer.profile;

import android.app.Application;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModelProvider;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.dto.request.ChangePasswordRequest;
import com.example.barber_shop.data.repository.UserRemoteRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

public class CustomerChangePasswordActivity
        extends AppCompatActivity {

    private MaterialToolbar toolbarCustomerChangePassword;

    private TextView txtCustomerChangePasswordEmail;
    private TextView txtCustomerChangePasswordError;

    private TextInputLayout tilCustomerCurrentPassword;
    private TextInputLayout tilCustomerNewPassword;
    private TextInputLayout tilCustomerConfirmPassword;

    private TextInputEditText edtCustomerCurrentPassword;
    private TextInputEditText edtCustomerNewPassword;
    private TextInputEditText edtCustomerConfirmPassword;

    private MaterialButton btnCustomerChangePassword;
    private MaterialButton btnCustomerCancelChangePassword;

    private ProgressBar progressCustomerChangePassword;

    private SessionManager sessionManager;

    private PasswordViewModel viewModel;

    private boolean isRedirectingToLogin = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);

        viewModel = new ViewModelProvider(this)
                .get(PasswordViewModel.class);

        PasswordState state = viewModel.getCurrentState();

        if (state.status == PasswordStatus.SUCCESS) {

            openLogin(true);

            return;
        }

        if (viewModel.expectedUserId == null) {

            if (!ensureCustomerSession()) {
                return;
            }

            viewModel.expectedUserId =
                    sessionManager.getUserId();

        } else if (state.status != PasswordStatus.LOADING
                && !ensureCustomerSession()) {

            return;
        }

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_customer_change_password
        );

        setupWindowInsets();

        initViews();

        setupPasswordFields();

        displayAccountInformation();

        setupListeners();

        setupBackPressed();

        observePasswordState();
    }

    private void setupWindowInsets() {

        View root = findViewById(
                R.id.customerChangePasswordRoot
        );

        final int initialLeft =
                root.getPaddingLeft();

        final int initialTop =
                root.getPaddingTop();

        final int initialRight =
                root.getPaddingRight();

        final int initialBottom =
                root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (view, windowInsets) -> {

                    Insets insets =
                            windowInsets.getInsets(
                                    WindowInsetsCompat.Type.systemBars()
                            );

                    view.setPadding(
                            initialLeft + insets.left,
                            initialTop + insets.top,
                            initialRight + insets.right,
                            initialBottom + insets.bottom
                    );

                    return windowInsets;
                }
        );

        ViewCompat.requestApplyInsets(root);
    }

    private void initViews() {

        toolbarCustomerChangePassword = findViewById(
                R.id.toolbarCustomerChangePassword
        );

        txtCustomerChangePasswordEmail = findViewById(
                R.id.txtCustomerChangePasswordEmail
        );

        txtCustomerChangePasswordError = findViewById(
                R.id.txtCustomerChangePasswordError
        );

        tilCustomerCurrentPassword = findViewById(
                R.id.tilCustomerCurrentPassword
        );

        tilCustomerNewPassword = findViewById(
                R.id.tilCustomerNewPassword
        );

        tilCustomerConfirmPassword = findViewById(
                R.id.tilCustomerConfirmPassword
        );

        edtCustomerCurrentPassword = findViewById(
                R.id.edtCustomerCurrentPassword
        );

        edtCustomerNewPassword = findViewById(
                R.id.edtCustomerNewPassword
        );

        edtCustomerConfirmPassword = findViewById(
                R.id.edtCustomerConfirmPassword
        );

        btnCustomerChangePassword = findViewById(
                R.id.btnCustomerChangePassword
        );

        btnCustomerCancelChangePassword = findViewById(
                R.id.btnCustomerCancelChangePassword
        );

        progressCustomerChangePassword = findViewById(
                R.id.progressCustomerChangePassword
        );
    }

    private void setupPasswordFields() {

        configurePasswordField(
                edtCustomerCurrentPassword
        );

        configurePasswordField(
                edtCustomerNewPassword
        );

        configurePasswordField(
                edtCustomerConfirmPassword
        );

        tilCustomerCurrentPassword
                .setEndIconMode(
                        TextInputLayout.END_ICON_PASSWORD_TOGGLE
                );

        tilCustomerNewPassword
                .setEndIconMode(
                        TextInputLayout.END_ICON_PASSWORD_TOGGLE
                );

        tilCustomerConfirmPassword
                .setEndIconMode(
                        TextInputLayout.END_ICON_PASSWORD_TOGGLE
                );
    }

    private void configurePasswordField(
            @NonNull TextInputEditText editText
    ) {

        editText.setSaveEnabled(false);

        editText.setSaveFromParentEnabled(false);
    }

    private void displayAccountInformation() {

        String email =
                sessionManager.getUserEmail();

        if (email == null
                || email.trim().isEmpty()) {

            email = "Chưa có thông tin email";
        }

        txtCustomerChangePasswordEmail.setText(
                email
        );
    }

    private void setupListeners() {

        toolbarCustomerChangePassword
                .setNavigationOnClickListener(
                        v -> attemptExit()
                );

        btnCustomerCancelChangePassword
                .setOnClickListener(
                        v -> attemptExit()
                );

        btnCustomerChangePassword
                .setOnClickListener(
                        v -> validateAndChangePassword()
                );
    }

    private void setupBackPressed() {

        getOnBackPressedDispatcher().addCallback(
                this,
                new OnBackPressedCallback(true) {

                    @Override
                    public void handleOnBackPressed() {

                        attemptExit();
                    }
                }
        );
    }

    private void observePasswordState() {

        viewModel.state.observe(
                this,
                state -> {

                    if (state == null
                            || isFinishing()
                            || isDestroyed()
                            || isRedirectingToLogin) {

                        return;
                    }

                    switch (state.status) {

                        case IDLE:

                            showLoading(false);

                            hideRequestError();

                            break;

                        case LOADING:

                            hideRequestError();

                            showLoading(true);

                            break;

                        case SUCCESS:

                            clearPasswordFields();

                            openLogin(true);

                            break;

                        case ERROR:

                            showLoading(false);

                            if (ensureCustomerSession()) {

                                showRequestError(
                                        state.message
                                );
                            }

                            break;

                        case SESSION_CHANGED:

                            clearPasswordFields();

                            if (sessionManager.isLoggedIn()) {

                                finish();

                            } else {

                                openLogin(false);
                            }

                            break;
                    }
                }
        );
    }

    @Override
    protected void onResume() {

        super.onResume();

        if (isFinishing()
                || isDestroyed()
                || isRedirectingToLogin
                || viewModel == null) {

            return;
        }

        PasswordState state =
                viewModel.getCurrentState();

        if (state.status == PasswordStatus.SUCCESS) {

            openLogin(true);

            return;
        }

        if (state.status != PasswordStatus.LOADING) {

            ensureCustomerSession();
        }
    }

    private void validateAndChangePassword() {

        if (viewModel.isLoading()
                || isRedirectingToLogin
                || isFinishing()
                || isDestroyed()) {

            return;
        }

        if (!ensureCustomerSession()) {
            return;
        }

        clearInputErrors();

        hideRequestError();

        String currentPassword = getInput(
                edtCustomerCurrentPassword
        );

        String newPassword = getInput(
                edtCustomerNewPassword
        );

        String confirmPassword = getInput(
                edtCustomerConfirmPassword
        );

        boolean isValid = true;

        View firstInvalidView = null;

        if (currentPassword.isEmpty()) {

            tilCustomerCurrentPassword.setError(
                    "Vui lòng nhập mật khẩu hiện tại."
            );

            firstInvalidView =
                    edtCustomerCurrentPassword;

            isValid = false;
        }

        if (newPassword.length() < 8
                || newPassword.length() > 128) {

            tilCustomerNewPassword.setError(
                    "Mật khẩu mới phải từ 8 đến 128 ký tự."
            );

            if (firstInvalidView == null) {

                firstInvalidView =
                        edtCustomerNewPassword;
            }

            isValid = false;

        } else if (newPassword.equals(
                currentPassword
        )) {

            tilCustomerNewPassword.setError(
                    "Mật khẩu mới phải khác mật khẩu hiện tại."
            );

            if (firstInvalidView == null) {

                firstInvalidView =
                        edtCustomerNewPassword;
            }

            isValid = false;
        }

        if (confirmPassword.isEmpty()) {

            tilCustomerConfirmPassword.setError(
                    "Vui lòng xác nhận mật khẩu mới."
            );

            if (firstInvalidView == null) {

                firstInvalidView =
                        edtCustomerConfirmPassword;
            }

            isValid = false;

        } else if (!newPassword.equals(
                confirmPassword
        )) {

            tilCustomerConfirmPassword.setError(
                    "Mật khẩu xác nhận không khớp."
            );

            if (firstInvalidView == null) {

                firstInvalidView =
                        edtCustomerConfirmPassword;
            }

            isValid = false;
        }

        if (!isValid) {

            if (firstInvalidView != null) {

                firstInvalidView.requestFocus();
            }

            return;
        }

        viewModel.submit(
                new ChangePasswordRequest(
                        currentPassword,
                        newPassword
                )
        );
    }

    private void showLoading(
            boolean loading
    ) {

        progressCustomerChangePassword.setVisibility(
                loading ? View.VISIBLE : View.GONE
        );

        tilCustomerCurrentPassword.setEnabled(
                !loading
        );

        tilCustomerNewPassword.setEnabled(
                !loading
        );

        tilCustomerConfirmPassword.setEnabled(
                !loading
        );

        edtCustomerCurrentPassword.setEnabled(
                !loading
        );

        edtCustomerNewPassword.setEnabled(
                !loading
        );

        edtCustomerConfirmPassword.setEnabled(
                !loading
        );

        btnCustomerChangePassword.setEnabled(
                !loading
        );

        btnCustomerCancelChangePassword.setEnabled(
                !loading
        );

        btnCustomerChangePassword.setText(
                loading
                        ? "Đang xử lý..."
                        : "Đổi mật khẩu"
        );
    }

    private void showRequestError(
            String message
    ) {

        if (message == null
                || message.trim().isEmpty()) {

            message =
                    "Không thể đổi mật khẩu. Vui lòng thử lại.";
        }

        txtCustomerChangePasswordError.setText(
                message
        );

        txtCustomerChangePasswordError.setVisibility(
                View.VISIBLE
        );
    }

    private void hideRequestError() {

        txtCustomerChangePasswordError.setText("");

        txtCustomerChangePasswordError.setVisibility(
                View.GONE
        );
    }

    private void clearInputErrors() {

        tilCustomerCurrentPassword.setError(null);

        tilCustomerNewPassword.setError(null);

        tilCustomerConfirmPassword.setError(null);
    }

    private void clearPasswordFields() {

        edtCustomerCurrentPassword.setText("");

        edtCustomerNewPassword.setText("");

        edtCustomerConfirmPassword.setText("");

        clearInputErrors();
    }

    private String getInput(
            TextInputEditText editText
    ) {

        if (editText == null
                || editText.getText() == null) {

            return "";
        }

        return editText.getText().toString();
    }

    private boolean hasUnsavedChanges() {

        return !getInput(
                edtCustomerCurrentPassword
        ).isEmpty()

                || !getInput(
                edtCustomerNewPassword
        ).isEmpty()

                || !getInput(
                edtCustomerConfirmPassword
        ).isEmpty();
    }

    private void attemptExit() {

        if (viewModel.isLoading()) {

            Toast.makeText(
                    this,
                    "Đang xử lý yêu cầu đổi mật khẩu.",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        if (!hasUnsavedChanges()) {

            finish();

            return;
        }

        new MaterialAlertDialogBuilder(this)

                .setTitle(
                        "Hủy đổi mật khẩu?"
                )

                .setMessage(
                        "Thông tin mật khẩu bạn vừa nhập "
                                + "sẽ không được lưu lại."
                )

                .setNegativeButton(
                        "Tiếp tục",
                        (dialog, which) ->
                                dialog.dismiss()
                )

                .setPositiveButton(
                        "Thoát",
                        (dialog, which) -> {

                            clearPasswordFields();

                            finish();
                        }
                )

                .show();
    }

    private boolean ensureCustomerSession() {

        if (isFinishing()
                || isDestroyed()
                || isRedirectingToLogin) {

            return false;
        }

        if (sessionManager.isLoggedIn()
                && viewModel.expectedUserId != null
                && !viewModel.expectedUserId.equals(
                sessionManager.getUserId()
        )) {

            finish();

            return false;
        }

        if (sessionManager.isLoggedIn()
                && !sessionManager.isCustomer()) {

            finish();

            return false;
        }

        if (!sessionManager.isCustomer()
                || !sessionManager.hasAuthenticatedSession()
                || sessionManager.getUserId() == null
                || sessionManager.getUserId().trim().isEmpty()) {

            sessionManager.logout();

            openLogin(false);

            return false;
        }

        return true;
    }

    private void openLogin(
            boolean passwordChanged
    ) {

        if (isRedirectingToLogin
                || isFinishing()
                || isDestroyed()) {

            return;
        }

        if (sessionManager.isLoggedIn()) {

            finish();

            return;
        }

        isRedirectingToLogin = true;

        if (passwordChanged) {

            Toast.makeText(
                    this,
                    "Đổi mật khẩu thành công. "
                            + "Vui lòng đăng nhập lại bằng mật khẩu mới.",
                    Toast.LENGTH_LONG
            ).show();

        } else {

            Toast.makeText(
                    this,
                    "Vui lòng đăng nhập lại để tiếp tục.",
                    Toast.LENGTH_LONG
            ).show();
        }

        Intent intent = new Intent(
                CustomerChangePasswordActivity.this,
                LoginActivity.class
        );

        intent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);

        finish();
    }

    @Override
    protected void onDestroy() {

        if (edtCustomerCurrentPassword != null) {

            edtCustomerCurrentPassword.setText("");
        }

        if (edtCustomerNewPassword != null) {

            edtCustomerNewPassword.setText("");
        }

        if (edtCustomerConfirmPassword != null) {

            edtCustomerConfirmPassword.setText("");
        }

        super.onDestroy();
    }

    private enum PasswordStatus {

        IDLE,
        LOADING,
        SUCCESS,
        ERROR,
        SESSION_CHANGED
    }

    private static final class PasswordState {

        private final PasswordStatus status;

        private final String message;

        private PasswordState(
                PasswordStatus status,
                String message
        ) {

            this.status = status;

            this.message = message;
        }
    }

    public static class PasswordViewModel
            extends AndroidViewModel {

        private final MutableLiveData<PasswordState> state =
                new MutableLiveData<>(
                        new PasswordState(
                                PasswordStatus.IDLE,
                                ""
                        )
                );

        private final SessionManager sessionManager;

        private final Handler mainHandler =
                new Handler(Looper.getMainLooper());

        private String expectedUserId;

        public PasswordViewModel(
                @NonNull Application application
        ) {

            super(application);

            sessionManager =
                    new SessionManager(application);
        }

        private PasswordState getCurrentState() {

            PasswordState currentState =
                    state.getValue();

            if (currentState == null) {

                return new PasswordState(
                        PasswordStatus.IDLE,
                        ""
                );
            }

            return currentState;
        }

        private boolean isLoading() {

            return getCurrentState().status
                    == PasswordStatus.LOADING;
        }

        private boolean isExpectedAccount() {

            return expectedUserId != null
                    && sessionManager.isCustomer()
                    && expectedUserId.equals(
                    sessionManager.getUserId()
            );
        }

        private void submit(
                @NonNull ChangePasswordRequest request
        ) {

            if (isLoading()
                    || getCurrentState().status
                    == PasswordStatus.SUCCESS) {

                return;
            }

            if (!isExpectedAccount()
                    || !sessionManager.hasAuthenticatedSession()) {

                state.setValue(
                        new PasswordState(
                                PasswordStatus.SESSION_CHANGED,
                                ""
                        )
                );

                return;
            }

            state.setValue(
                    new PasswordState(
                            PasswordStatus.LOADING,
                            ""
                    )
            );

            try {

                UserRemoteRepository.changeMyPassword(
                        getApplication(),
                        request,
                        new UserRemoteRepository.ChangePasswordCallback() {

                            @Override
                            public void onSuccess(
                                    @NonNull String message
                            ) {

                                mainHandler.post(() -> {

                                    if (!sessionManager.isLoggedIn()) {

                                        state.setValue(
                                                new PasswordState(
                                                        PasswordStatus.SUCCESS,
                                                        message
                                                )
                                        );

                                        return;
                                    }

                                    if (!isExpectedAccount()) {

                                        state.setValue(
                                                new PasswordState(
                                                        PasswordStatus.SESSION_CHANGED,
                                                        ""
                                                )
                                        );

                                        return;
                                    }

                                    sessionManager.logout();

                                    state.setValue(
                                            new PasswordState(
                                                    PasswordStatus.SUCCESS,
                                                    message
                                            )
                                    );
                                });
                            }

                            @Override
                            public void onError(
                                    @NonNull String message
                            ) {

                                mainHandler.post(() -> {

                                    if (!isExpectedAccount()) {

                                        state.setValue(
                                                new PasswordState(
                                                        PasswordStatus.SESSION_CHANGED,
                                                        ""
                                                )
                                        );

                                        return;
                                    }

                                    state.setValue(
                                            new PasswordState(
                                                    PasswordStatus.ERROR,
                                                    message
                                            )
                                    );
                                });
                            }
                        }
                );

            } catch (RuntimeException exception) {

                state.setValue(
                        new PasswordState(
                                PasswordStatus.ERROR,
                                "Không thể khởi tạo yêu cầu đổi mật khẩu."
                        )
                );
            }
        }
    }
}