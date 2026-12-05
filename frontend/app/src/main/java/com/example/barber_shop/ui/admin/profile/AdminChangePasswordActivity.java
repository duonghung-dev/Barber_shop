package com.example.barber_shop.ui.admin.profile;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.text.method.PasswordTransformationMethod;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import androidx.core.widget.NestedScrollView;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.model.User;
import com.example.barber_shop.data.remote.dto.request.ChangePasswordRequest;
import com.example.barber_shop.data.repository.AdminChangePasswordRemoteRepository;
import com.example.barber_shop.data.repository.AdminProfileRemoteRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.Objects;

public final class AdminChangePasswordActivity
        extends AppCompatActivity {

    private static final String STATE_GENERATION =
            "admin_password_generation";

    private static final String STATE_PENDING =
            "admin_password_pending";

    private static final String STATE_RESULT =
            "admin_password_result";

    private SessionManager sessionManager;

    private SessionManager.SessionSnapshot screenSession;

    private PasswordViewModel passwordViewModel;

    private User currentAdmin;

    private TextInputLayout tilCurrentPassword;
    private TextInputLayout tilNewPassword;
    private TextInputLayout tilConfirmPassword;

    private TextInputEditText edtCurrentPassword;
    private TextInputEditText edtNewPassword;
    private TextInputEditText edtConfirmPassword;

    @Nullable
    private AlertDialog activeDialog;

    @Nullable
    private String pendingWarning;

    private int requestVersion = 0;

    private boolean initialized = false;
    private boolean isLoading = false;
    private boolean isAccountLoaded = false;
    private boolean isBinding = false;
    private boolean isResultDisplayed = false;
    private boolean isRedirectingToLogin = false;

    public enum ResultType {
        SUCCESS,
        ERROR,
        UNKNOWN,
        REAUTHENTICATION_REQUIRED
    }

    public static final class PasswordResult {

        private final ResultType type;

        private final String message;

        private PasswordResult(
                @NonNull ResultType type,
                @NonNull String message
        ) {
            this.type = type;
            this.message = message;
        }
    }

    public static final class PasswordViewModel
            extends ViewModel {

        private final MutableLiveData<PasswordResult> result =
                new MutableLiveData<>();

        private final Handler mainHandler =
                new Handler(Looper.getMainLooper());

        private boolean running = false;

        private String generation;

        public PasswordViewModel() {
        }

        private void submit(
                @NonNull Context context,
                @NonNull String sessionGeneration,
                @NonNull ChangePasswordRequest request
        ) {
            if (running || result.getValue() != null) {
                return;
            }

            generation = sessionGeneration;
            running = true;

            AdminChangePasswordRemoteRepository.changeMyPassword(
                    context.getApplicationContext(),
                    request,
                    new AdminChangePasswordRemoteRepository
                            .ChangePasswordCallback() {

                        @Override
                        public void onSuccess(
                                @NonNull String message
                        ) {
                            complete(
                                    ResultType.SUCCESS,
                                    message
                            );
                        }

                        @Override
                        public void onError(
                                @NonNull String message
                        ) {
                            complete(
                                    ResultType.ERROR,
                                    message
                            );
                        }

                        @Override
                        public void onUnknownResult(
                                @NonNull String message
                        ) {
                            complete(
                                    ResultType.UNKNOWN,
                                    message
                            );
                        }

                        @Override
                        public void onReauthenticationRequired(
                                @NonNull String message
                        ) {
                            complete(
                                    ResultType.REAUTHENTICATION_REQUIRED,
                                    message
                            );
                        }
                    }
            );
        }

        private void complete(
                @NonNull ResultType type,
                @NonNull String message
        ) {
            mainHandler.post(() -> {

                if (!running) {
                    return;
                }

                running = false;

                result.setValue(
                        new PasswordResult(type, message)
                );
            });
        }

        private void clearError() {

            PasswordResult currentResult =
                    result.getValue();

            if (currentResult != null
                    && currentResult.type == ResultType.ERROR) {

                result.setValue(null);
                generation = null;
            }
        }

        private void restoreTerminalResult(
                @Nullable String sessionGeneration,
                @NonNull ResultType type
        ) {
            generation = sessionGeneration;
            running = false;

            String message;

            switch (type) {

                case SUCCESS:

                    message =
                            "Đổi mật khẩu thành công. "
                                    + "Vui lòng đăng nhập lại "
                                    + "bằng mật khẩu mới.";

                    break;

                case REAUTHENTICATION_REQUIRED:

                    message =
                            "Phiên đăng nhập không còn hợp lệ. "
                                    + "Vui lòng đăng nhập lại.";

                    break;

                default:

                    message =
                            "Chưa xác định được kết quả "
                                    + "đổi mật khẩu. "
                                    + "Vui lòng đăng nhập lại "
                                    + "để kiểm tra.";

                    break;
            }

            result.setValue(
                    new PasswordResult(type, message)
            );
        }
    }

    @Override
    protected void onCreate(
            @Nullable Bundle savedInstanceState
    ) {
        super.onCreate(savedInstanceState);

        getWindow().addFlags(
                WindowManager.LayoutParams.FLAG_SECURE
        );

        sessionManager = new SessionManager(this);

        screenSession =
                sessionManager.getSessionSnapshot();

        passwordViewModel =
                new ViewModelProvider(this)
                        .get(PasswordViewModel.class);

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_admin_change_password
        );

        setupWindowInsets();
        initViews();
        setupPasswordFieldSecurity();
        setupListeners();
        setupBackHandler();

        initialized = true;

        restoreOperationState(savedInstanceState);

        if (hasDifferentActiveSession()) {

            finish();

            return;
        }

        passwordViewModel.result.observe(
                this,
                result -> {

                    if (result != null
                            && isActivityActive()) {

                        handlePasswordResult(result);
                    }
                }
        );

        if (passwordViewModel.running) {

            showLoadingState(
                    "Đang xử lý yêu cầu đổi mật khẩu..."
            );

            return;
        }

        if (passwordViewModel.result.getValue() != null) {

            return;
        }

        if (!ensureAdminSession()) {
            return;
        }

        loadAdminAccount();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (!initialized || !isActivityActive()) {
            return;
        }

        if (passwordViewModel.running
                || passwordViewModel.result.getValue() != null
                || isResultDisplayed) {

            return;
        }

        ensureAdminSession();
    }

    private void setupWindowInsets() {

        View root = findViewById(
                R.id.adminChangePasswordRoot
        );

        int left = root.getPaddingLeft();
        int top = root.getPaddingTop();
        int right = root.getPaddingRight();
        int bottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (view, windowInsets) -> {

                    Insets insets =
                            windowInsets.getInsets(
                                    WindowInsetsCompat.Type.systemBars()
                                            | WindowInsetsCompat.Type.ime()
                            );

                    view.setPadding(
                            left + insets.left,
                            top + insets.top,
                            right + insets.right,
                            bottom + insets.bottom
                    );

                    return windowInsets;
                }
        );

        ViewCompat.requestApplyInsets(root);
    }

    private void initViews() {

        tilCurrentPassword = findViewById(
                R.id.tilAdminChangePasswordCurrent
        );

        tilNewPassword = findViewById(
                R.id.tilAdminChangePasswordNew
        );

        tilConfirmPassword = findViewById(
                R.id.tilAdminChangePasswordConfirm
        );

        edtCurrentPassword = findViewById(
                R.id.edtAdminChangePasswordCurrent
        );

        edtNewPassword = findViewById(
                R.id.edtAdminChangePasswordNew
        );

        edtConfirmPassword = findViewById(
                R.id.edtAdminChangePasswordConfirm
        );
    }

    private void setupPasswordFieldSecurity() {

        edtCurrentPassword.setSaveEnabled(false);
        edtNewPassword.setSaveEnabled(false);
        edtConfirmPassword.setSaveEnabled(false);

        tilCurrentPassword.setSaveEnabled(false);
        tilNewPassword.setSaveEnabled(false);
        tilConfirmPassword.setSaveEnabled(false);

        maskPasswordFields();
    }

    private void maskPasswordFields() {

        edtCurrentPassword.setTransformationMethod(
                PasswordTransformationMethod.getInstance()
        );

        edtNewPassword.setTransformationMethod(
                PasswordTransformationMethod.getInstance()
        );

        edtConfirmPassword.setTransformationMethod(
                PasswordTransformationMethod.getInstance()
        );
    }

    private void setupListeners() {

        MaterialToolbar toolbar = findViewById(
                R.id.toolbarAdminChangePassword
        );

        toolbar.setNavigationOnClickListener(
                v -> requestExit()
        );

        view(R.id.btnAdminChangePasswordSave)
                .setOnClickListener(
                        v -> confirmChangePassword()
                );

        view(R.id.btnAdminChangePasswordCancel)
                .setOnClickListener(
                        v -> requestExit()
                );

        view(R.id.btnAdminChangePasswordRetry)
                .setOnClickListener(
                        v -> loadAdminAccount()
                );

        view(R.id.btnAdminChangePasswordLogin)
                .setOnClickListener(
                        v -> redirectToLogin()
                );

        edtConfirmPassword.setOnEditorActionListener(
                (v, actionId, event) -> {

                    if (actionId == EditorInfo.IME_ACTION_DONE) {

                        hideKeyboard();

                        if (canEditForm()
                                && validateInputs(false)) {

                            confirmChangePassword();
                        }

                        return true;
                    }

                    return false;
                }
        );

        TextWatcher watcher = new TextWatcher() {

            @Override
            public void beforeTextChanged(
                    CharSequence s,
                    int start,
                    int count,
                    int after
            ) {
            }

            @Override
            public void onTextChanged(
                    CharSequence s,
                    int start,
                    int before,
                    int count
            ) {
                if (!initialized || isBinding) {
                    return;
                }

                clearInputErrors();

                updateFormState();
            }

            @Override
            public void afterTextChanged(
                    Editable editable
            ) {
            }
        };

        edtCurrentPassword.addTextChangedListener(watcher);
        edtNewPassword.addTextChangedListener(watcher);
        edtConfirmPassword.addTextChangedListener(watcher);
    }

    private void setupBackHandler() {

        getOnBackPressedDispatcher().addCallback(
                this,
                new OnBackPressedCallback(true) {

                    @Override
                    public void handleOnBackPressed() {

                        requestExit();
                    }
                }
        );
    }

    private void loadAdminAccount() {

        if (!initialized
                || !isActivityActive()
                || isLoading
                || passwordViewModel.running
                || isResultDisplayed
                || !ensureAdminSession()) {

            return;
        }

        isLoading = true;
        isAccountLoaded = false;
        currentAdmin = null;

        int version = ++requestVersion;

        showLoadingState(
                "Đang kiểm tra thông tin tài khoản..."
        );

        AdminProfileRemoteRepository.getMyProfile(
                getApplicationContext(),
                new AdminProfileRemoteRepository
                        .ResultCallback<User>() {

                    @Override
                    public void onSuccess(
                            @NonNull User admin
                    ) {
                        runOnUiThread(() -> {

                            if (!canHandleAccountResult(
                                    version
                            )) {
                                return;
                            }

                            isLoading = false;

                            if (!isValidCurrentAdmin(admin)) {

                                showErrorState(
                                        "Thông tin tài khoản ADMIN "
                                                + "không hợp lệ."
                                );

                                return;
                            }

                            currentAdmin = admin;
                            isAccountLoaded = true;

                            bindAdminAccount(admin);

                            showContentState();

                            if (pendingWarning != null) {

                                showWarning(pendingWarning);

                                pendingWarning = null;
                            }
                        });
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        runOnUiThread(() -> {

                            if (!canHandleAccountResult(
                                    version
                            )) {
                                return;
                            }

                            isLoading = false;
                            isAccountLoaded = false;
                            currentAdmin = null;

                            showErrorState(message);
                        });
                    }
                }
        );
    }

    private void bindAdminAccount(
            @NonNull User admin
    ) {
        text(R.id.txtAdminChangePasswordEmail)
                .setText(admin.getEmail());

        text(R.id.txtAdminChangePasswordRole)
                .setText("Quản trị viên");
    }

    private boolean validateInputs(
            boolean showErrors
    ) {
        String currentPassword =
                getPasswordText(edtCurrentPassword);

        String newPassword =
                getPasswordText(edtNewPassword);

        String confirmPassword =
                getPasswordText(edtConfirmPassword);

        String validationError =
                AdminChangePasswordRemoteRepository
                        .validatePasswords(
                                currentPassword,
                                newPassword,
                                confirmPassword
                        );

        if (validationError == null) {

            return true;
        }

        if (!showErrors) {

            return false;
        }

        clearInputErrors();

        if (currentPassword.isEmpty()) {

            tilCurrentPassword.setError(
                    "Vui lòng nhập mật khẩu hiện tại."
            );

            edtCurrentPassword.requestFocus();

            return false;
        }

        if (newPassword.isEmpty()) {

            tilNewPassword.setError(
                    "Vui lòng nhập mật khẩu mới."
            );

            edtNewPassword.requestFocus();

            return false;
        }

        if (!AdminChangePasswordRemoteRepository
                .isValidNewPassword(newPassword)) {

            tilNewPassword.setError(
                    "Mật khẩu mới phải từ 8 đến 128 ký tự."
            );

            edtNewPassword.requestFocus();

            return false;
        }

        if (currentPassword.equals(newPassword)) {

            tilNewPassword.setError(
                    "Mật khẩu mới phải khác mật khẩu hiện tại."
            );

            edtNewPassword.requestFocus();

            return false;
        }

        if (confirmPassword.isEmpty()) {

            tilConfirmPassword.setError(
                    "Vui lòng xác nhận mật khẩu mới."
            );

            edtConfirmPassword.requestFocus();

            return false;
        }

        if (!newPassword.equals(confirmPassword)) {

            tilConfirmPassword.setError(
                    "Mật khẩu xác nhận không khớp."
            );

            edtConfirmPassword.requestFocus();

            return false;
        }

        showToast(validationError);

        return false;
    }

    private void confirmChangePassword() {

        if (!canEditForm()
                || !ensureAdminSession()) {

            return;
        }

        if (!validateInputs(true)) {
            return;
        }

        hideKeyboard();

        maskPasswordFields();

        AlertDialog dialog =
                new MaterialAlertDialogBuilder(this)
                        .setTitle("Xác nhận đổi mật khẩu")
                        .setMessage(
                                "Sau khi đổi mật khẩu thành công, "
                                        + "các phiên đăng nhập cũ "
                                        + "sẽ không còn hợp lệ.\n\n"
                                        + "Bạn cần đăng nhập lại "
                                        + "bằng mật khẩu mới.\n\n"
                                        + "Bạn có muốn tiếp tục không?"
                        )
                        .setNegativeButton(
                                "Hủy",
                                null
                        )
                        .setPositiveButton(
                                "Xác nhận",
                                null
                        )
                        .create();

        showTrackedDialog(dialog);

        dialog.getButton(
                AlertDialog.BUTTON_POSITIVE
        ).setOnClickListener(v -> {

            dismissTrackedDialog(dialog);

            submitChangePassword();
        });
    }

    private void submitChangePassword() {

        if (!canEditForm()
                || !ensureAdminSession()
                || !validateInputs(true)) {

            return;
        }

        ChangePasswordRequest request =
                new ChangePasswordRequest(
                        getPasswordText(edtCurrentPassword),
                        getPasswordText(edtNewPassword)
                );

        hideKeyboard();

        hideWarning();

        clearPasswordFields();

        showSavingState();

        passwordViewModel.submit(
                getApplicationContext(),
                screenSession.getGeneration(),
                request
        );

        updateFormState();
    }

    private void handlePasswordResult(
            @NonNull PasswordResult result
    ) {
        if (!isActivityActive()) {
            return;
        }

        if (hasDifferentActiveSession()) {

            clearPasswordFields();

            finish();

            return;
        }

        clearPasswordFields();

        switch (result.type) {

            case SUCCESS:

                setResult(RESULT_OK);

                clearExpectedSession();

                showResultState(
                        ResultType.SUCCESS,
                        "Đổi mật khẩu thành công",
                        result.message
                );

                break;

            case ERROR:

                handleRejectedRequest(
                        result.message
                );

                break;

            case UNKNOWN:

                clearExpectedSession();

                showResultState(
                        ResultType.UNKNOWN,
                        "Chưa xác định kết quả",
                        result.message
                );

                break;

            case REAUTHENTICATION_REQUIRED:

                clearExpectedSession();

                showResultState(
                        ResultType.REAUTHENTICATION_REQUIRED,
                        "Cần đăng nhập lại",
                        result.message
                );

                break;
        }
    }

    private void handleRejectedRequest(
            @NonNull String message
    ) {
        passwordViewModel.clearError();

        if (!ensureAdminSession()) {

            return;
        }

        visible(
                R.id.layoutAdminChangePasswordSaving,
                false
        );

        if (!isAccountLoaded
                || currentAdmin == null) {

            pendingWarning = message;

            loadAdminAccount();

            return;
        }

        showContentState();

        showWarning(message);

        if ("Mật khẩu hiện tại không chính xác."
                .equals(message)) {

            tilCurrentPassword.setError(
                    "Mật khẩu hiện tại không chính xác."
            );
        }

        updateFormState();
    }

    private void showWarning(
            @NonNull String message
    ) {
        text(R.id.txtAdminChangePasswordWarning)
                .setText(message);

        visible(
                R.id.cardAdminChangePasswordWarning,
                true
        );

        NestedScrollView scroll =
                findViewById(
                        R.id.scrollAdminChangePasswordContent
                );

        scroll.post(() -> {

            if (isActivityActive()) {

                scroll.fullScroll(
                        View.FOCUS_DOWN
                );
            }
        });
    }

    private void hideWarning() {

        visible(
                R.id.cardAdminChangePasswordWarning,
                false
        );
    }

    private void showLoadingState(
            @NonNull String message
    ) {
        visible(
                R.id.scrollAdminChangePasswordContent,
                false
        );

        visible(
                R.id.layoutAdminChangePasswordActions,
                false
        );

        visible(
                R.id.layoutAdminChangePasswordError,
                false
        );

        visible(
                R.id.layoutAdminChangePasswordResult,
                false
        );

        text(R.id.txtAdminChangePasswordLoadingMessage)
                .setText(message);

        visible(
                R.id.layoutAdminChangePasswordLoading,
                true
        );

        updateFormState();
    }

    private void showContentState() {

        visible(
                R.id.layoutAdminChangePasswordLoading,
                false
        );

        visible(
                R.id.layoutAdminChangePasswordError,
                false
        );

        visible(
                R.id.layoutAdminChangePasswordResult,
                false
        );

        visible(
                R.id.layoutAdminChangePasswordSaving,
                false
        );

        visible(
                R.id.scrollAdminChangePasswordContent,
                true
        );

        visible(
                R.id.layoutAdminChangePasswordActions,
                true
        );

        updateFormState();
    }

    private void showErrorState(
            @Nullable String message
    ) {
        visible(
                R.id.layoutAdminChangePasswordLoading,
                false
        );

        visible(
                R.id.scrollAdminChangePasswordContent,
                false
        );

        visible(
                R.id.layoutAdminChangePasswordActions,
                false
        );

        visible(
                R.id.layoutAdminChangePasswordResult,
                false
        );

        text(R.id.txtAdminChangePasswordErrorMessage)
                .setText(
                        displayMessage(
                                message,
                                "Không thể tải thông tin tài khoản."
                        )
                );

        visible(
                R.id.layoutAdminChangePasswordError,
                true
        );

        updateFormState();
    }

    private void showSavingState() {

        text(R.id.txtAdminChangePasswordSavingMessage)
                .setText(
                        "Đang cập nhật mật khẩu..."
                );

        visible(
                R.id.layoutAdminChangePasswordSaving,
                true
        );
    }

    private void showResultState(
            @NonNull ResultType type,
            @NonNull String title,
            @NonNull String message
    ) {
        isResultDisplayed = true;
        isAccountLoaded = false;
        isLoading = false;
        currentAdmin = null;

        ++requestVersion;

        hideKeyboard();

        clearPasswordFields();

        visible(
                R.id.layoutAdminChangePasswordLoading,
                false
        );

        visible(
                R.id.layoutAdminChangePasswordError,
                false
        );

        visible(
                R.id.scrollAdminChangePasswordContent,
                false
        );

        visible(
                R.id.layoutAdminChangePasswordActions,
                false
        );

        visible(
                R.id.layoutAdminChangePasswordSaving,
                false
        );

        text(R.id.txtAdminChangePasswordEmail)
                .setText("");

        text(R.id.txtAdminChangePasswordResultTitle)
                .setText(title);

        text(R.id.txtAdminChangePasswordResultMessage)
                .setText(message);

        ImageView imgResult = findViewById(
                R.id.imgAdminChangePasswordResult
        );

        MaterialCardView cardResult = findViewById(
                R.id.cardAdminChangePasswordResultIcon
        );

        int colorResource;

        if (type == ResultType.SUCCESS) {

            imgResult.setImageResource(
                    android.R.drawable.checkbox_on_background
            );

            colorResource = R.color.success;

        } else if (type == ResultType.UNKNOWN) {

            imgResult.setImageResource(
                    android.R.drawable.ic_dialog_alert
            );

            colorResource = R.color.status_pending;

        } else {

            imgResult.setImageResource(
                    android.R.drawable.ic_lock_lock
            );

            colorResource = R.color.primary_dark;
        }

        int resultColor =
                ContextCompat.getColor(
                        this,
                        colorResource
                );

        int surfaceColor =
                ContextCompat.getColor(
                        this,
                        R.color.surface
                );

        imgResult.setColorFilter(resultColor);

        cardResult.setCardBackgroundColor(
                ColorUtils.blendARGB(
                        surfaceColor,
                        resultColor,
                        0.14f
                )
        );

        visible(
                R.id.layoutAdminChangePasswordResult,
                true
        );

        updateFormState();
    }

    private void updateFormState() {

        if (!initialized) {

            return;
        }

        boolean canEdit =
                canEditForm();

        boolean saving =
                passwordViewModel.running;

        tilCurrentPassword.setEnabled(canEdit);
        tilNewPassword.setEnabled(canEdit);
        tilConfirmPassword.setEnabled(canEdit);

        edtCurrentPassword.setEnabled(canEdit);
        edtNewPassword.setEnabled(canEdit);
        edtConfirmPassword.setEnabled(canEdit);

        view(R.id.btnAdminChangePasswordSave)
                .setEnabled(
                        canEdit && validateInputs(false)
                );

        view(R.id.btnAdminChangePasswordCancel)
                .setEnabled(
                        !saving && activeDialog == null
                );

        view(R.id.btnAdminChangePasswordRetry)
                .setEnabled(
                        !isLoading
                                && !saving
                                && !isResultDisplayed
                );

        view(R.id.btnAdminChangePasswordLogin)
                .setEnabled(
                        isResultDisplayed
                );

        visible(
                R.id.layoutAdminChangePasswordSaving,
                saving && isAccountLoaded
        );
    }

    private boolean canEditForm() {

        return initialized
                && isActivityActive()
                && isAccountLoaded
                && currentAdmin != null
                && !isLoading
                && !passwordViewModel.running
                && !isResultDisplayed
                && passwordViewModel.result.getValue() == null
                && activeDialog == null
                && hasValidAdminSession();
    }

    private void requestExit() {

        if (!isActivityActive()) {
            return;
        }

        if (passwordViewModel.running) {

            showToast(
                    "Đang xử lý yêu cầu đổi mật khẩu."
            );

            return;
        }

        if (isResultDisplayed) {

            redirectToLogin();

            return;
        }

        if (activeDialog != null) {

            return;
        }

        if (!hasEnteredPassword()) {

            clearPasswordFields();

            finish();

            return;
        }

        hideKeyboard();

        maskPasswordFields();

        AlertDialog dialog =
                new MaterialAlertDialogBuilder(this)
                        .setTitle("Hủy đổi mật khẩu?")
                        .setMessage(
                                "Các mật khẩu đã nhập "
                                        + "sẽ không được lưu.\n\n"
                                        + "Bạn có chắc chắn muốn thoát?"
                        )
                        .setNegativeButton(
                                "Tiếp tục chỉnh sửa",
                                null
                        )
                        .setPositiveButton(
                                "Thoát",
                                (dialogInterface, which) -> {

                                    clearPasswordFields();

                                    setResult(RESULT_CANCELED);

                                    finish();
                                }
                        )
                        .create();

        showTrackedDialog(dialog);
    }

    private void showTrackedDialog(
            @NonNull AlertDialog dialog
    ) {
        if (activeDialog != null) {

            dismissTrackedDialog(activeDialog);
        }

        activeDialog = dialog;

        dialog.setOnDismissListener(
                dismissed -> {

                    if (activeDialog == dialog) {

                        activeDialog = null;
                    }

                    if (initialized
                            && isActivityActive()) {

                        updateFormState();
                    }
                }
        );

        dialog.show();

        updateFormState();
    }

    private void dismissTrackedDialog(
            @NonNull AlertDialog dialog
    ) {
        if (activeDialog == dialog) {

            activeDialog = null;
        }

        dialog.dismiss();
    }

    private void clearInputErrors() {

        tilCurrentPassword.setError(null);

        tilNewPassword.setError(null);

        tilConfirmPassword.setError(null);
    }

    private void clearPasswordFields() {

        if (edtCurrentPassword == null) {

            return;
        }

        isBinding = true;

        edtCurrentPassword.setText("");

        edtNewPassword.setText("");

        edtConfirmPassword.setText("");

        clearInputErrors();

        maskPasswordFields();

        isBinding = false;
    }

    private boolean hasEnteredPassword() {

        return !getPasswordText(
                edtCurrentPassword
        ).isEmpty()
                || !getPasswordText(
                edtNewPassword
        ).isEmpty()
                || !getPasswordText(
                edtConfirmPassword
        ).isEmpty();
    }

    @NonNull
    private static String getPasswordText(
            @NonNull TextInputEditText editText
    ) {
        Editable editable =
                editText.getText();

        return editable == null
                ? ""
                : editable.toString();
    }

    private boolean isValidCurrentAdmin(
            @Nullable User admin
    ) {
        return screenSession != null
                && AdminProfileRemoteRepository
                .isValidAdminProfile(admin)
                && screenSession.getUserId().equals(
                admin.getUserId()
        );
    }

    private boolean hasValidAdminSession() {

        if (sessionManager == null
                || screenSession == null
                || !screenSession.isAuthenticated()
                || !SessionManager.ROLE_ADMIN.equals(
                screenSession.getUserRole()
        )
                || !AdminChangePasswordRemoteRepository
                .isValidUuid(
                        screenSession.getUserId()
                )) {

            return false;
        }

        return sessionManager.isAdmin()
                && sessionManager.hasAuthenticatedSession()
                && sessionManager.isCurrentSession(
                screenSession
        );
    }

    private boolean hasDifferentActiveSession() {

        if (sessionManager == null
                || passwordViewModel == null
                || passwordViewModel.generation == null) {

            return false;
        }

        SessionManager.SessionSnapshot current =
                sessionManager.getSessionSnapshot();

        return current != null
                && current.isAuthenticated()
                && !Objects.equals(
                passwordViewModel.generation,
                current.getGeneration()
        );
    }

    private boolean ensureAdminSession() {

        if (hasValidAdminSession()) {

            return true;
        }

        if (!isActivityActive()) {

            return false;
        }

        clearPasswordFields();

        if (sessionManager.hasAuthenticatedSession()) {

            showToast(
                    "Phiên tài khoản đã thay đổi."
            );

            finish();

            return false;
        }

        if (screenSession != null) {

            sessionManager.logoutIfCurrent(
                    screenSession
            );
        }

        redirectToLogin();

        return false;
    }

    private void clearExpectedSession() {

        if (sessionManager == null
                || passwordViewModel.generation == null) {

            return;
        }

        SessionManager.SessionSnapshot current =
                sessionManager.getSessionSnapshot();

        if (current != null
                && Objects.equals(
                passwordViewModel.generation,
                current.getGeneration()
        )) {

            sessionManager.logoutIfCurrent(current);
        }
    }

    private void redirectToLogin() {

        if (!isActivityActive()) {

            return;
        }

        clearPasswordFields();

        if (hasDifferentActiveSession()) {

            finish();

            return;
        }

        if (isResultDisplayed) {

            clearExpectedSession();
        }

        if (sessionManager.hasAuthenticatedSession()) {

            finish();

            return;
        }

        isRedirectingToLogin = true;

        ++requestVersion;

        Intent intent = new Intent(
                this,
                LoginActivity.class
        );

        intent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);

        finish();
    }

    private void restoreOperationState(
            @Nullable Bundle state
    ) {
        if (state == null
                || passwordViewModel.running
                || passwordViewModel.result.getValue() != null) {

            return;
        }

        String generation =
                state.getString(
                        STATE_GENERATION
                );

        if (generation == null) {

            return;
        }

        if (state.getBoolean(
                STATE_PENDING,
                false
        )) {

            passwordViewModel.restoreTerminalResult(
                    generation,
                    ResultType.UNKNOWN
            );

            return;
        }

        String savedResult =
                state.getString(
                        STATE_RESULT
                );

        if (savedResult == null) {

            return;
        }

        try {

            ResultType type =
                    ResultType.valueOf(savedResult);

            if (type != ResultType.ERROR) {

                passwordViewModel.restoreTerminalResult(
                        generation,
                        type
                );
            }

        } catch (IllegalArgumentException ignored) {

            passwordViewModel.restoreTerminalResult(
                    generation,
                    ResultType.UNKNOWN
            );
        }
    }

    @Override
    protected void onSaveInstanceState(
            @NonNull Bundle outState
    ) {
        super.onSaveInstanceState(outState);

        if (passwordViewModel == null) {

            return;
        }

        if (passwordViewModel.generation != null) {

            outState.putString(
                    STATE_GENERATION,
                    passwordViewModel.generation
            );
        }

        outState.putBoolean(
                STATE_PENDING,
                passwordViewModel.running
        );

        PasswordResult result =
                passwordViewModel.result.getValue();

        if (result != null
                && result.type != ResultType.ERROR) {

            outState.putString(
                    STATE_RESULT,
                    result.type.name()
            );
        }
    }

    private boolean canHandleAccountResult(
            int version
    ) {
        return initialized
                && isActivityActive()
                && version == requestVersion
                && !isResultDisplayed
                && ensureAdminSession();
    }

    private boolean isActivityActive() {

        return !isFinishing()
                && !isDestroyed()
                && !isRedirectingToLogin;
    }

    private void hideKeyboard() {

        View focusedView =
                getCurrentFocus();

        if (focusedView == null) {

            return;
        }

        InputMethodManager manager =
                getSystemService(
                        InputMethodManager.class
                );

        if (manager != null) {

            manager.hideSoftInputFromWindow(
                    focusedView.getWindowToken(),
                    0
            );
        }
    }

    @NonNull
    private static String displayMessage(
            @Nullable String message,
            @NonNull String fallback
    ) {
        return message == null
                || message.trim().isEmpty()
                ? fallback
                : message.trim();
    }

    private View view(int id) {

        return findViewById(id);
    }

    private TextView text(int id) {

        return findViewById(id);
    }

    private void visible(
            int id,
            boolean show
    ) {
        view(id).setVisibility(
                show
                        ? View.VISIBLE
                        : View.GONE
        );
    }

    private void showToast(
            @NonNull String message
    ) {
        if (isActivityActive()) {

            Toast.makeText(
                    this,
                    message,
                    Toast.LENGTH_SHORT
            ).show();
        }
    }

    @Override
    protected void onDestroy() {

        ++requestVersion;

        initialized = false;

        if (activeDialog != null) {

            activeDialog.dismiss();

            activeDialog = null;
        }

        clearPasswordFields();

        currentAdmin = null;
        pendingWarning = null;

        super.onDestroy();
    }
}