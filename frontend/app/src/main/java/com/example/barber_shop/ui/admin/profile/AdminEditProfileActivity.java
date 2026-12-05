package com.example.barber_shop.ui.admin.profile;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.model.User;
import com.example.barber_shop.data.remote.dto.request.UpdateProfileRequest;
import com.example.barber_shop.data.repository.AdminProfileRemoteRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.Calendar;
import java.util.Locale;
import java.util.Objects;
import java.util.TimeZone;

public final class AdminEditProfileActivity
        extends AppCompatActivity {

    private static final TimeZone VIETNAM_TIME_ZONE =
            TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    private static final String STATE_SESSION = "profile_session";
    private static final String STATE_FULL_NAME = "profile_full_name";
    private static final String STATE_PHONE = "profile_phone";
    private static final String STATE_BIRTH_DATE = "profile_birth_date";
    private static final String STATE_ADDRESS = "profile_address";
    private static final String STATE_DRAFT = "profile_draft";
    private static final String STATE_VERIFY = "profile_verify";

    private SessionManager sessionManager;

    private SessionManager.SessionSnapshot screenSession;

    private User currentAdmin;

    private UpdateProfileRequest pendingDraft;

    private TextInputLayout tilFullName;
    private TextInputLayout tilEmail;
    private TextInputLayout tilPhone;
    private TextInputLayout tilBirthDate;
    private TextInputLayout tilAddress;

    private TextInputEditText edtFullName;
    private TextInputEditText edtEmail;
    private TextInputEditText edtPhone;
    private TextInputEditText edtBirthDate;
    private TextInputEditText edtAddress;

    private DatePickerDialog datePickerDialog;

    private String selectedBirthDate = "";

    private int requestVersion = 0;

    private boolean initialized = false;
    private boolean isLoading = false;
    private boolean isSaving = false;
    private boolean isBinding = false;
    private boolean verificationRequired = false;
    private boolean isRedirectingToLogin = false;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);
        screenSession = sessionManager.getSessionSnapshot();

        if (!ensureAdminSession()) {
            return;
        }

        EdgeToEdge.enable(this);

        setContentView(R.layout.activity_admin_edit_profile);

        setupWindowInsets();
        initViews();
        setupListeners();
        setupBackHandler();

        restoreDraft(savedInstanceState);

        initialized = true;

        loadAdminProfile();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (initialized && isActivityActive()) {
            ensureAdminSession();
        }
    }

    private void setupWindowInsets() {
        View root = findViewById(R.id.adminEditProfileRoot);

        int left = root.getPaddingLeft();
        int top = root.getPaddingTop();
        int right = root.getPaddingRight();
        int bottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (view, windowInsets) -> {

                    Insets insets = windowInsets.getInsets(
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
        tilFullName = findViewById(R.id.tilAdminEditProfileFullName);
        tilEmail = findViewById(R.id.tilAdminEditProfileEmail);
        tilPhone = findViewById(R.id.tilAdminEditProfilePhone);
        tilBirthDate = findViewById(R.id.tilAdminEditProfileBirthDate);
        tilAddress = findViewById(R.id.tilAdminEditProfileAddress);

        edtFullName = findViewById(R.id.edtAdminEditProfileFullName);
        edtEmail = findViewById(R.id.edtAdminEditProfileEmail);
        edtPhone = findViewById(R.id.edtAdminEditProfilePhone);
        edtBirthDate = findViewById(R.id.edtAdminEditProfileBirthDate);
        edtAddress = findViewById(R.id.edtAdminEditProfileAddress);

        edtEmail.setKeyListener(null);
        edtEmail.setFocusable(false);
        edtEmail.setClickable(false);
        edtEmail.setLongClickable(false);
        edtEmail.setCursorVisible(false);

        edtBirthDate.setKeyListener(null);
        edtBirthDate.setFocusable(false);
        edtBirthDate.setCursorVisible(false);
        edtBirthDate.setLongClickable(false);

        edtFullName.setSaveEnabled(false);
        edtEmail.setSaveEnabled(false);
        edtPhone.setSaveEnabled(false);
        edtBirthDate.setSaveEnabled(false);
        edtAddress.setSaveEnabled(false);
    }

    private void setupListeners() {
        MaterialToolbar toolbar =
                findViewById(R.id.toolbarAdminEditProfile);

        toolbar.setNavigationOnClickListener(v -> requestExit());

        view(R.id.btnAdminEditProfileSave)
                .setOnClickListener(v -> saveChanges());

        view(R.id.btnAdminEditProfileCancel)
                .setOnClickListener(v -> requestExit());

        view(R.id.btnAdminEditProfileRetry)
                .setOnClickListener(v -> loadAdminProfile());

        view(R.id.btnAdminEditProfileReload)
                .setOnClickListener(v -> loadAdminProfile());

        edtBirthDate.setOnClickListener(v -> showBirthDatePicker());

        tilBirthDate.setStartIconOnClickListener(
                v -> showBirthDatePicker()
        );

        view(R.id.btnAdminEditProfileClearBirthDate)
                .setOnClickListener(v -> clearBirthDate());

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
                if (!isBinding && initialized) {
                    updateFormState();
                }
            }

            @Override
            public void afterTextChanged(Editable editable) {
            }
        };

        edtFullName.addTextChangedListener(watcher);
        edtPhone.addTextChangedListener(watcher);
        edtAddress.addTextChangedListener(watcher);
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

    private void loadAdminProfile() {
        if (!initialized
                || !isActivityActive()
                || isLoading
                || isSaving
                || !ensureAdminSession()) {
            return;
        }

        if (currentAdmin != null) {
            UpdateProfileRequest draft = buildUpdateRequest();

            pendingDraft = draft.hasChanges() ? draft : null;
        }

        boolean wasVerificationRequired = verificationRequired;

        hideKeyboard();

        currentAdmin = null;
        isLoading = true;

        int version = ++requestVersion;

        showLoadingState("Đang tải thông tin hồ sơ...");

        AdminProfileRemoteRepository.getMyProfile(
                getApplicationContext(),
                new AdminProfileRemoteRepository.ResultCallback<User>() {

                    @Override
                    public void onSuccess(@NonNull User admin) {
                        runOnUiThread(() -> {

                            if (!canHandleResult(version)) {
                                return;
                            }

                            isLoading = false;

                            if (!isValidCurrentAdmin(admin)) {
                                showErrorState(
                                        "Thông tin hồ sơ ADMIN không hợp lệ."
                                );
                                return;
                            }

                            UpdateProfileRequest draft = pendingDraft;

                            verificationRequired = false;
                            pendingDraft = null;

                            bindProfile(admin, draft);

                            showContentState();

                            if (wasVerificationRequired || draft != null) {

                                if (hasUnsavedChanges()) {
                                    showWarning(
                                            "Đã tải hồ sơ mới nhất. "
                                                    + "Các thay đổi chưa lưu "
                                                    + "được giữ lại. "
                                                    + "Vui lòng kiểm tra trước khi lưu."
                                    );
                                } else {
                                    showWarning(
                                            "Đã kiểm tra lại hồ sơ. "
                                                    + "Không còn thay đổi cần lưu."
                                    );
                                }
                            }
                        });
                    }

                    @Override
                    public void onError(@NonNull String message) {
                        runOnUiThread(() -> {

                            if (!canHandleResult(version)) {
                                return;
                            }

                            isLoading = false;

                            showErrorState(message);
                        });
                    }
                }
        );
    }

    private void bindProfile(
            @NonNull User admin,
            @Nullable UpdateProfileRequest draft
    ) {
        currentAdmin = admin;

        isBinding = true;

        text(R.id.txtAdminEditProfileAccountId)
                .setText(admin.getUserId());

        text(R.id.txtAdminEditProfileRole)
                .setText("Quản trị viên");

        edtEmail.setText(admin.getEmail());

        edtFullName.setText(
                chooseValue(
                        admin.getFullName(),
                        draft == null ? null : draft.getFullName()
                )
        );

        edtPhone.setText(
                chooseValue(
                        admin.getPhoneNumber(),
                        draft == null ? null : draft.getPhoneNumber()
                )
        );

        edtAddress.setText(
                chooseValue(
                        admin.getAddress(),
                        draft == null ? null : draft.getAddress()
                )
        );

        selectedBirthDate = chooseValue(
                admin.getBirthDate(),
                draft == null ? null : draft.getBirthDate()
        );

        updateBirthDateDisplay();

        clearInputErrors();

        isBinding = false;
    }

    @NonNull
    private static String chooseValue(
            @Nullable String originalValue,
            @Nullable String draftValue
    ) {
        return draftValue == null
                ? safeText(originalValue)
                : draftValue;
    }

    private void showBirthDatePicker() {
        if (!canEditForm() || !ensureAdminSession()) {
            return;
        }

        if (datePickerDialog != null
                && datePickerDialog.isShowing()) {
            return;
        }

        hideKeyboard();

        Calendar today = Calendar.getInstance(VIETNAM_TIME_ZONE);

        int year = today.get(Calendar.YEAR);
        int month = today.get(Calendar.MONTH);
        int day = today.get(Calendar.DAY_OF_MONTH);

        if (!selectedBirthDate.isEmpty()
                && AdminProfileRemoteRepository.isValidBirthDate(
                selectedBirthDate
        )) {

            year = Integer.parseInt(selectedBirthDate.substring(0, 4));

            month = Integer.parseInt(
                    selectedBirthDate.substring(5, 7)
            ) - 1;

            day = Integer.parseInt(selectedBirthDate.substring(8, 10));
        }

        DatePickerDialog dialog = new DatePickerDialog(
                this,
                (datePicker, selectedYear, selectedMonth, selectedDay) -> {

                    if (!canEditForm() || !ensureAdminSession()) {
                        return;
                    }

                    String value = String.format(
                            Locale.US,
                            "%04d-%02d-%02d",
                            selectedYear,
                            selectedMonth + 1,
                            selectedDay
                    );

                    if (!AdminProfileRemoteRepository.isValidBirthDate(
                            value
                    )) {

                        tilBirthDate.setError("Ngày sinh không hợp lệ.");
                        return;
                    }

                    selectedBirthDate = value;

                    updateBirthDateDisplay();
                    updateFormState();
                },
                year,
                month,
                day
        );

        Calendar maxDate = Calendar.getInstance();

        maxDate.clear();

        maxDate.set(
                today.get(Calendar.YEAR),
                today.get(Calendar.MONTH),
                today.get(Calendar.DAY_OF_MONTH),
                23,
                59,
                59
        );

        dialog.getDatePicker().setMaxDate(
                maxDate.getTimeInMillis()
        );

        datePickerDialog = dialog;

        dialog.setOnDismissListener(dismissed -> {

            if (datePickerDialog == dialog) {
                datePickerDialog = null;
            }
        });

        dialog.show();
    }

    private void clearBirthDate() {
        if (!canEditForm() || !ensureAdminSession()) {
            return;
        }

        selectedBirthDate = "";

        updateBirthDateDisplay();
        updateFormState();
    }

    private void updateBirthDateDisplay() {
        edtBirthDate.setText(formatBirthDate(selectedBirthDate));

        visible(
                R.id.btnAdminEditProfileClearBirthDate,
                !selectedBirthDate.isEmpty()
        );
    }

    @NonNull
    private static String formatBirthDate(@Nullable String value) {
        String normalized = safeText(value);

        if (normalized.isEmpty()) {
            return "";
        }

        if (!AdminProfileRemoteRepository.isValidBirthDate(normalized)) {
            return normalized;
        }

        return normalized.substring(8, 10)
                + "/"
                + normalized.substring(5, 7)
                + "/"
                + normalized.substring(0, 4);
    }

    @NonNull
    private UpdateProfileRequest buildUpdateRequest() {
        if (currentAdmin == null) {
            return new UpdateProfileRequest(null, null, null, null);
        }

        return AdminProfileRemoteRepository.createUpdateRequest(
                currentAdmin,
                getInputText(edtFullName),
                getInputText(edtPhone),
                selectedBirthDate,
                getInputText(edtAddress)
        );
    }

    private boolean hasUnsavedChanges() {
        if (currentAdmin == null) {
            return pendingDraft != null && pendingDraft.hasChanges();
        }

        return buildUpdateRequest().hasChanges();
    }

    private boolean validateInputs() {
        clearInputErrors();

        if (currentAdmin == null) {
            return false;
        }

        String fullName = getInputText(edtFullName);
        String phone = getInputText(edtPhone);
        String address = getInputText(edtAddress);

        boolean valid = true;

        if (fullName.indexOf('\0') >= 0
                || fullName.trim().length()
                < AdminProfileRemoteRepository.MIN_FULL_NAME_LENGTH
                || fullName.trim().length()
                > AdminProfileRemoteRepository.MAX_FULL_NAME_LENGTH) {

            tilFullName.setError(
                    "Họ và tên phải từ 2 đến 100 ký tự hợp lệ."
            );

            valid = false;
        }

        if (!AdminProfileRemoteRepository.isValidPhoneNumber(phone)) {

            tilPhone.setError(
                    "Số điện thoại di động Việt Nam không hợp lệ."
            );

            valid = false;
        }

        if (!AdminProfileRemoteRepository.isValidBirthDate(
                selectedBirthDate
        )) {

            tilBirthDate.setError(
                    "Ngày sinh không hợp lệ."
            );

            valid = false;
        }

        if (address.indexOf('\0') >= 0
                || address.trim().length()
                > AdminProfileRemoteRepository.MAX_ADDRESS_LENGTH) {

            tilAddress.setError(
                    "Địa chỉ không được vượt quá 255 ký tự "
                            + "hoặc chứa ký tự không hợp lệ."
            );

            valid = false;
        }

        return valid;
    }

    private void clearInputErrors() {
        tilFullName.setError(null);
        tilEmail.setError(null);
        tilPhone.setError(null);
        tilBirthDate.setError(null);
        tilAddress.setError(null);
    }

    private void updateFormState() {
        if (!initialized) {
            return;
        }

        boolean canEdit = canEditForm();

        tilFullName.setEnabled(canEdit);
        tilPhone.setEnabled(canEdit);
        tilBirthDate.setEnabled(canEdit);
        tilAddress.setEnabled(canEdit);

        edtFullName.setEnabled(canEdit);
        edtPhone.setEnabled(canEdit);
        edtBirthDate.setEnabled(canEdit);
        edtBirthDate.setClickable(canEdit);
        edtAddress.setEnabled(canEdit);

        edtEmail.setEnabled(false);

        view(R.id.btnAdminEditProfileClearBirthDate)
                .setEnabled(canEdit);

        visible(
                R.id.btnAdminEditProfileClearBirthDate,
                !selectedBirthDate.isEmpty()
        );

        boolean valid = canEdit && validateInputs();

        view(R.id.btnAdminEditProfileSave)
                .setEnabled(
                        valid && hasUnsavedChanges()
                );

        view(R.id.btnAdminEditProfileCancel)
                .setEnabled(!isSaving);

        view(R.id.btnAdminEditProfileRetry)
                .setEnabled(!isLoading && !isSaving);

        view(R.id.btnAdminEditProfileReload)
                .setEnabled(
                        !isLoading && !isSaving && verificationRequired
                );

        visible(
                R.id.layoutAdminEditProfileSaving,
                isSaving
        );
    }

    private boolean canEditForm() {
        return initialized
                && isActivityActive()
                && currentAdmin != null
                && !isLoading
                && !isSaving
                && !verificationRequired
                && hasValidAdminSession();
    }

    private void saveChanges() {
        if (!canEditForm() || !ensureAdminSession()) {
            return;
        }

        if (!validateInputs()) {
            return;
        }

        UpdateProfileRequest request = buildUpdateRequest();

        if (!request.hasChanges()) {
            showToast("Không có thông tin nào cần cập nhật.");
            return;
        }

        String validationError =
                AdminProfileRemoteRepository.validateProfileRequest(
                        request
                );

        if (validationError != null) {
            showToast(validationError);
            return;
        }

        hideKeyboard();

        edtFullName.clearFocus();
        edtPhone.clearFocus();
        edtAddress.clearFocus();

        User originalAdmin = currentAdmin;

        isSaving = true;

        int version = ++requestVersion;

        hideWarning();

        text(R.id.txtAdminEditProfileSavingMessage)
                .setText("Đang kiểm tra hồ sơ mới nhất...");

        updateFormState();

        AdminProfileRemoteRepository.getMyProfile(
                getApplicationContext(),
                new AdminProfileRemoteRepository.ResultCallback<User>() {

                    @Override
                    public void onSuccess(@NonNull User latestAdmin) {
                        runOnUiThread(() -> {

                            if (!canHandleResult(version)) {
                                return;
                            }

                            if (!isValidCurrentAdmin(latestAdmin)) {

                                handleSaveError(
                                        "Không thể xác minh hồ sơ ADMIN."
                                );

                                return;
                            }

                            if (hasConflictingChanges(
                                    originalAdmin,
                                    latestAdmin,
                                    request
                            )) {

                                isSaving = false;
                                verificationRequired = false;

                                bindProfile(latestAdmin, request);

                                showContentState();

                                showWarning(
                                        "Hồ sơ trên hệ thống đã thay đổi "
                                                + "kể từ lúc bạn mở màn hình. "
                                                + "Bản nháp vẫn được giữ lại. "
                                                + "Vui lòng kiểm tra trước khi lưu tiếp."
                                );

                                return;
                            }

                            currentAdmin = latestAdmin;

                            submitProfileUpdate(
                                    version,
                                    request
                            );
                        });
                    }

                    @Override
                    public void onError(@NonNull String message) {
                        runOnUiThread(() -> {

                            if (!canHandleResult(version)) {
                                return;
                            }

                            handleSaveError(
                                    "Không thể kiểm tra hồ sơ mới nhất.\n"
                                            + message
                            );
                        });
                    }
                }
        );
    }

    private static boolean hasConflictingChanges(
            @NonNull User original,
            @NonNull User latest,
            @NonNull UpdateProfileRequest request
    ) {
        return hasFieldConflict(
                request.getFullName(),
                original.getFullName(),
                latest.getFullName()
        )
                || hasFieldConflict(
                request.getPhoneNumber(),
                original.getPhoneNumber(),
                latest.getPhoneNumber()
        )
                || hasFieldConflict(
                request.getBirthDate(),
                original.getBirthDate(),
                latest.getBirthDate()
        )
                || hasFieldConflict(
                request.getAddress(),
                original.getAddress(),
                latest.getAddress()
        );
    }

    private static boolean hasFieldConflict(
            @Nullable String requested,
            @Nullable String original,
            @Nullable String latest
    ) {
        return requested != null
                && !safeText(original).equals(safeText(latest));
    }

    private void submitProfileUpdate(
            int version,
            @NonNull UpdateProfileRequest request
    ) {
        if (!canHandleResult(version)) {
            return;
        }

        text(R.id.txtAdminEditProfileSavingMessage)
                .setText("Đang lưu thay đổi...");

        AdminProfileRemoteRepository.updateMyProfile(
                getApplicationContext(),
                request,
                new AdminProfileRemoteRepository.MutationCallback<User>() {

                    @Override
                    public void onSuccess(@NonNull User updatedAdmin) {
                        runOnUiThread(() -> {

                            if (!canHandleResult(version)) {
                                return;
                            }

                            if (!isValidCurrentAdmin(updatedAdmin)) {

                                handleSaveError(
                                        "Dữ liệu hồ sơ sau khi cập nhật "
                                                + "không hợp lệ."
                                );

                                return;
                            }

                            isSaving = false;
                            verificationRequired = false;
                            pendingDraft = null;

                            currentAdmin = updatedAdmin;

                            showToast(
                                    "Cập nhật hồ sơ Admin thành công."
                            );

                            setResult(RESULT_OK);
                            finish();
                        });
                    }

                    @Override
                    public void onError(@NonNull String message) {
                        runOnUiThread(() -> {

                            if (!canHandleResult(version)) {
                                return;
                            }

                            isSaving = false;

                            updateFormState();

                            showToast(message);
                        });
                    }

                    @Override
                    public void onUnknownResult(@NonNull String message) {
                        runOnUiThread(() -> {

                            if (!canHandleResult(version)) {
                                return;
                            }

                            handleSaveError(message);
                        });
                    }
                }
        );
    }

    private void handleSaveError(@NonNull String message) {
        isSaving = false;
        verificationRequired = true;

        showWarning(
                message
                        + "\n\nVui lòng kiểm tra lại hồ sơ "
                        + "trước khi tiếp tục lưu."
        );

        updateFormState();
    }

    private void showWarning(@NonNull String message) {
        text(R.id.txtAdminEditProfileWarning)
                .setText(message);

        visible(
                R.id.cardAdminEditProfileWarning,
                true
        );

        visible(
                R.id.btnAdminEditProfileReload,
                verificationRequired
        );

        view(R.id.btnAdminEditProfileReload)
                .setEnabled(
                        verificationRequired && !isLoading && !isSaving
                );

        androidx.core.widget.NestedScrollView scroll =
                findViewById(R.id.scrollAdminEditProfileContent);

        scroll.post(() -> {

            if (isActivityActive()) {
                scroll.smoothScrollTo(0, 0);
            }
        });
    }

    private void hideWarning() {
        visible(
                R.id.cardAdminEditProfileWarning,
                false
        );
    }

    private void requestExit() {
        if (!isActivityActive()) {
            return;
        }

        if (isSaving) {
            showToast("Đang xử lý yêu cầu lưu hồ sơ.");
            return;
        }

        if (!hasUnsavedChanges() && !verificationRequired) {
            finish();
            return;
        }

        String message = verificationRequired
                ? "Kết quả cập nhật hồ sơ chưa được xác minh. "
                  + "Nếu rời màn hình, bản nháp chưa lưu sẽ bị bỏ. "
                  + "Bạn có muốn tiếp tục?"
                : "Bạn có thông tin chưa được lưu. "
                  + "Bạn có muốn bỏ những thay đổi này không?";

        new MaterialAlertDialogBuilder(this)
                .setTitle("Hủy chỉnh sửa?")
                .setMessage(message)
                .setNegativeButton("Tiếp tục chỉnh sửa", null)
                .setPositiveButton(
                        "Rời màn hình",
                        (dialog, which) -> {

                            setResult(RESULT_CANCELED);
                            finish();
                        }
                )
                .show();
    }

    private void showLoadingState(@NonNull String message) {
        visible(R.id.scrollAdminEditProfileContent, false);
        visible(R.id.layoutAdminEditProfileActions, false);
        visible(R.id.layoutAdminEditProfileError, false);
        visible(R.id.layoutAdminEditProfileSaving, false);

        text(R.id.txtAdminEditProfileLoadingMessage)
                .setText(message);

        visible(R.id.layoutAdminEditProfileLoading, true);

        updateFormState();
    }

    private void showContentState() {
        visible(R.id.layoutAdminEditProfileLoading, false);
        visible(R.id.layoutAdminEditProfileError, false);
        visible(R.id.scrollAdminEditProfileContent, true);
        visible(R.id.layoutAdminEditProfileActions, true);

        hideWarning();

        updateFormState();
    }

    private void showErrorState(@Nullable String message) {
        currentAdmin = null;

        visible(R.id.layoutAdminEditProfileLoading, false);
        visible(R.id.scrollAdminEditProfileContent, false);
        visible(R.id.layoutAdminEditProfileActions, false);
        visible(R.id.layoutAdminEditProfileSaving, false);

        String error = safeText(message);

        text(R.id.txtAdminEditProfileErrorMessage)
                .setText(
                        error.isEmpty()
                                ? "Không thể tải hồ sơ từ hệ thống."
                                : error
                );

        visible(R.id.layoutAdminEditProfileError, true);

        updateFormState();
    }

    private boolean isValidCurrentAdmin(@Nullable User admin) {
        return screenSession != null
                && AdminProfileRemoteRepository.isValidAdminProfile(admin)
                && screenSession.getUserId().equals(admin.getUserId());
    }

    private boolean hasValidAdminSession() {
        return sessionManager != null
                && screenSession != null
                && screenSession.isAuthenticated()
                && SessionManager.ROLE_ADMIN.equals(
                screenSession.getUserRole()
        )
                && AdminProfileRemoteRepository.isValidUuid(
                screenSession.getUserId()
        )
                && sessionManager.isAdmin()
                && sessionManager.isCurrentSession(screenSession);
    }

    private boolean ensureAdminSession() {
        if (hasValidAdminSession()) {
            return true;
        }

        if (!isActivityActive()) {
            return false;
        }

        ++requestVersion;

        currentAdmin = null;
        pendingDraft = null;

        if (sessionManager != null
                && sessionManager.hasAuthenticatedSession()) {

            showToast("Phiên tài khoản đã thay đổi.");

            finish();

            return false;
        }

        if (sessionManager != null && screenSession != null) {
            sessionManager.logoutIfCurrent(screenSession);
        }

        redirectToLogin();

        return false;
    }

    private void redirectToLogin() {
        if (!isActivityActive()) {
            return;
        }

        if (sessionManager != null
                && sessionManager.hasAuthenticatedSession()) {

            finish();
            return;
        }

        isRedirectingToLogin = true;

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

    private boolean canHandleResult(int version) {
        return initialized
                && isActivityActive()
                && version == requestVersion
                && ensureAdminSession();
    }

    private boolean isActivityActive() {
        return !isFinishing()
                && !isDestroyed()
                && !isRedirectingToLogin;
    }

    private void restoreDraft(@Nullable Bundle state) {
        if (state == null
                || screenSession == null
                || !Objects.equals(
                screenSession.getGeneration(),
                state.getString(STATE_SESSION)
        )) {

            return;
        }

        verificationRequired = state.getBoolean(
                STATE_VERIFY,
                false
        );

        if (state.getBoolean(STATE_DRAFT, false)) {

            pendingDraft = new UpdateProfileRequest(
                    state.getString(STATE_FULL_NAME),
                    state.getString(STATE_PHONE),
                    state.getString(STATE_BIRTH_DATE),
                    state.getString(STATE_ADDRESS)
            );
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);

        if (!initialized || !hasValidAdminSession()) {
            return;
        }

        outState.putString(
                STATE_SESSION,
                screenSession.getGeneration()
        );

        outState.putBoolean(
                STATE_VERIFY,
                verificationRequired || isSaving
        );

        UpdateProfileRequest draft = currentAdmin == null
                ? pendingDraft
                : buildUpdateRequest();

        if (draft != null && draft.hasChanges()) {

            outState.putBoolean(STATE_DRAFT, true);

            outState.putString(
                    STATE_FULL_NAME,
                    draft.getFullName()
            );

            outState.putString(
                    STATE_PHONE,
                    draft.getPhoneNumber()
            );

            outState.putString(
                    STATE_BIRTH_DATE,
                    draft.getBirthDate()
            );

            outState.putString(
                    STATE_ADDRESS,
                    draft.getAddress()
            );
        }
    }

    @NonNull
    private static String getInputText(
            @NonNull TextInputEditText editText
    ) {
        Editable editable = editText.getText();

        return editable == null
                ? ""
                : editable.toString();
    }

    @NonNull
    private static String safeText(@Nullable String value) {
        return value == null ? "" : value.trim();
    }

    private void hideKeyboard() {
        View focusedView = getCurrentFocus();

        if (focusedView == null) {
            return;
        }

        InputMethodManager manager =
                getSystemService(InputMethodManager.class);

        if (manager != null) {

            manager.hideSoftInputFromWindow(
                    focusedView.getWindowToken(),
                    0
            );
        }
    }

    private View view(int id) {
        return findViewById(id);
    }

    private TextView text(int id) {
        return findViewById(id);
    }

    private void visible(int id, boolean show) {
        view(id).setVisibility(
                show ? View.VISIBLE : View.GONE
        );
    }

    private void showToast(@NonNull String message) {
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

        if (datePickerDialog != null) {

            datePickerDialog.dismiss();

            datePickerDialog = null;
        }

        currentAdmin = null;
        pendingDraft = null;

        super.onDestroy();
    }
}