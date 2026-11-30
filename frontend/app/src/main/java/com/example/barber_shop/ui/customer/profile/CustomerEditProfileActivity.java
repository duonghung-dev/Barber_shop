package com.example.barber_shop.ui.customer.profile;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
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
import androidx.core.widget.NestedScrollView;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.model.User;
import com.example.barber_shop.data.remote.dto.request.UpdateProfileRequest;
import com.example.barber_shop.data.repository.UserRemoteRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;

public class CustomerEditProfileActivity extends AppCompatActivity {

    private static final String STATE_USER_ID =
            "state_user_id";

    private static final String STATE_FULL_NAME =
            "state_full_name";

    private static final String STATE_PHONE =
            "state_phone";

    private static final String STATE_BIRTH_DATE =
            "state_birth_date";

    private static final String STATE_ADDRESS =
            "state_address";

    private ImageButton btnCustomerEditProfileBack;

    private NestedScrollView scrollCustomerEditProfileContent;

    private TextView txtCustomerEditProfileAvatar;
    private TextView txtCustomerEditProfileCurrentName;
    private TextView txtCustomerEditProfileCurrentEmail;

    private TextInputLayout tilCustomerEditFullName;
    private TextInputLayout tilCustomerEditEmail;
    private TextInputLayout tilCustomerEditPhone;
    private TextInputLayout tilCustomerEditBirthDate;
    private TextInputLayout tilCustomerEditAddress;

    private TextInputEditText edtCustomerEditFullName;
    private TextInputEditText edtCustomerEditEmail;
    private TextInputEditText edtCustomerEditPhone;
    private TextInputEditText edtCustomerEditBirthDate;
    private TextInputEditText edtCustomerEditAddress;

    private MaterialButton btnCustomerEditClearBirthDate;
    private MaterialButton btnCustomerEditProfileSave;
    private MaterialButton btnCustomerEditProfileCancel;

    private ProgressBar progressCustomerEditProfile;

    private LinearLayout layoutCustomerEditProfileError;

    private TextView txtCustomerEditProfileError;

    private MaterialButton btnCustomerEditProfileRetry;

    private SessionManager sessionManager;

    private User currentUser;

    private String selectedBirthDate = "";

    private int requestVersion = 0;

    private boolean isLoading = false;

    private boolean isSaving = false;

    private boolean isRedirectingToLogin = false;

    private Bundle restoredDraft;

    private DatePickerDialog birthDatePickerDialog;

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);

        if (!ensureCustomerSession()) {
            return;
        }

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_customer_edit_profile
        );

        setupWindowInsets();

        initViews();

        setupInputFields();

        setupListeners();

        setupBackPressed();

        restoreDraftState(savedInstanceState);

        loadUserProfile();
    }

    private void setupWindowInsets() {

        View root = findViewById(
                R.id.customerEditProfileRoot
        );

        final int initialLeft = root.getPaddingLeft();
        final int initialTop = root.getPaddingTop();
        final int initialRight = root.getPaddingRight();
        final int initialBottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (view, windowInsets) -> {

                    Insets insets = windowInsets.getInsets(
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

        btnCustomerEditProfileBack = findViewById(
                R.id.btnCustomerEditProfileBack
        );

        scrollCustomerEditProfileContent = findViewById(
                R.id.scrollCustomerEditProfileContent
        );

        txtCustomerEditProfileAvatar = findViewById(
                R.id.txtCustomerEditProfileAvatar
        );

        txtCustomerEditProfileCurrentName = findViewById(
                R.id.txtCustomerEditProfileCurrentName
        );

        txtCustomerEditProfileCurrentEmail = findViewById(
                R.id.txtCustomerEditProfileCurrentEmail
        );

        tilCustomerEditFullName = findViewById(
                R.id.tilCustomerEditFullName
        );

        tilCustomerEditEmail = findViewById(
                R.id.tilCustomerEditEmail
        );

        tilCustomerEditPhone = findViewById(
                R.id.tilCustomerEditPhone
        );

        tilCustomerEditBirthDate = findViewById(
                R.id.tilCustomerEditBirthDate
        );

        tilCustomerEditAddress = findViewById(
                R.id.tilCustomerEditAddress
        );

        edtCustomerEditFullName = findViewById(
                R.id.edtCustomerEditFullName
        );

        edtCustomerEditEmail = findViewById(
                R.id.edtCustomerEditEmail
        );

        edtCustomerEditPhone = findViewById(
                R.id.edtCustomerEditPhone
        );

        edtCustomerEditBirthDate = findViewById(
                R.id.edtCustomerEditBirthDate
        );

        edtCustomerEditAddress = findViewById(
                R.id.edtCustomerEditAddress
        );

        btnCustomerEditClearBirthDate = findViewById(
                R.id.btnCustomerEditClearBirthDate
        );

        btnCustomerEditProfileSave = findViewById(
                R.id.btnCustomerEditProfileSave
        );

        btnCustomerEditProfileCancel = findViewById(
                R.id.btnCustomerEditProfileCancel
        );

        progressCustomerEditProfile = findViewById(
                R.id.progressCustomerEditProfile
        );

        layoutCustomerEditProfileError = findViewById(
                R.id.layoutCustomerEditProfileError
        );

        txtCustomerEditProfileError = findViewById(
                R.id.txtCustomerEditProfileError
        );

        btnCustomerEditProfileRetry = findViewById(
                R.id.btnCustomerEditProfileRetry
        );
    }

    private void setupInputFields() {

        edtCustomerEditEmail.setKeyListener(null);

        edtCustomerEditEmail.setFocusable(false);

        edtCustomerEditEmail.setCursorVisible(false);

        edtCustomerEditEmail.setLongClickable(false);

        edtCustomerEditBirthDate.setKeyListener(null);

        edtCustomerEditBirthDate.setFocusable(false);

        edtCustomerEditBirthDate.setCursorVisible(false);

        edtCustomerEditBirthDate.setClickable(true);

        edtCustomerEditFullName.setSaveEnabled(false);

        edtCustomerEditEmail.setSaveEnabled(false);

        edtCustomerEditPhone.setSaveEnabled(false);

        edtCustomerEditBirthDate.setSaveEnabled(false);

        edtCustomerEditAddress.setSaveEnabled(false);
    }

    private void setupListeners() {

        btnCustomerEditProfileBack.setOnClickListener(
                v -> attemptExit()
        );

        btnCustomerEditProfileSave.setOnClickListener(
                v -> validateAndSaveProfile()
        );

        btnCustomerEditProfileCancel.setOnClickListener(
                v -> attemptExit()
        );

        btnCustomerEditProfileRetry.setOnClickListener(
                v -> loadUserProfile()
        );

        edtCustomerEditBirthDate.setOnClickListener(
                v -> showBirthDatePicker()
        );

        btnCustomerEditClearBirthDate.setOnClickListener(
                v -> clearBirthDate()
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

    @Override
    protected void onResume() {

        super.onResume();

        if (isFinishing()
                || isDestroyed()
                || isRedirectingToLogin) {
            return;
        }

        if (!ensureCustomerSession()) {
            return;
        }

        if (currentUser != null
                && !currentUser.getUserId().equals(
                sessionManager.getUserId()
        )) {

            finish();
        }
    }

    private void loadUserProfile() {

        if (isSaving
                || isLoading
                || isFinishing()
                || isDestroyed()) {
            return;
        }

        if (!ensureCustomerSession()) {
            return;
        }

        final String expectedUserId =
                sessionManager.getUserId();

        final int currentRequest =
                ++requestVersion;

        currentUser = null;

        isLoading = true;

        showLoading();

        UserRemoteRepository.getMyProfile(
                getApplicationContext(),
                new UserRemoteRepository.UserCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull User user
                    ) {

                        runOnUiThread(() -> {

                            if (!isValidCallback(
                                    currentRequest,
                                    expectedUserId
                            )) {
                                return;
                            }

                            isLoading = false;

                            if (!expectedUserId.equals(
                                    user.getUserId()
                            ) || !user.isCustomer()
                                    || !user.isActive()) {

                                showError(
                                        "Thông tin khách hàng không hợp lệ."
                                );

                                return;
                            }

                            currentUser = user;

                            displayUserProfile(user);

                            showContent();
                        });
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {

                        runOnUiThread(() -> {

                            if (!isValidCallback(
                                    currentRequest,
                                    expectedUserId
                            )) {
                                return;
                            }

                            isLoading = false;

                            showError(message);
                        });
                    }
                }
        );
    }

    private void displayUserProfile(
            @NonNull User user
    ) {

        txtCustomerEditProfileAvatar.setText(
                getNameInitials(
                        user.getFullName()
                )
        );

        txtCustomerEditProfileCurrentName.setText(
                user.getFullName()
        );

        txtCustomerEditProfileCurrentEmail.setText(
                user.getEmail()
        );

        String fullName = normalizeValue(
                user.getFullName()
        );

        String phoneNumber = normalizeValue(
                user.getPhoneNumber()
        );

        String birthDate = normalizeValue(
                user.getBirthDate()
        );

        String address = normalizeValue(
                user.getAddress()
        );

        if (restoredDraft != null
                && user.getUserId().equals(
                restoredDraft.getString(
                        STATE_USER_ID
                )
        )) {

            fullName = restoredDraft.getString(
                    STATE_FULL_NAME,
                    fullName
            );

            phoneNumber = restoredDraft.getString(
                    STATE_PHONE,
                    phoneNumber
            );

            birthDate = restoredDraft.getString(
                    STATE_BIRTH_DATE,
                    birthDate
            );

            address = restoredDraft.getString(
                    STATE_ADDRESS,
                    address
            );
        }

        restoredDraft = null;

        edtCustomerEditFullName.setText(
                fullName
        );

        edtCustomerEditEmail.setText(
                user.getEmail()
        );

        edtCustomerEditPhone.setText(
                phoneNumber
        );

        edtCustomerEditAddress.setText(
                address
        );

        selectedBirthDate = birthDate;

        updateBirthDateDisplay();

        clearErrors();
    }

    private void showBirthDatePicker() {

        if (!canInteract()
                || !ensureCustomerSession()) {
            return;
        }

        if (birthDatePickerDialog != null
                && birthDatePickerDialog.isShowing()) {
            return;
        }

        Calendar today = getVietnamToday();

        int year = today.get(Calendar.YEAR);

        int month = today.get(Calendar.MONTH);

        int day = today.get(Calendar.DAY_OF_MONTH);

        if (!selectedBirthDate.isEmpty()
                && isValidBirthDate(selectedBirthDate)) {

            String[] dateParts =
                    selectedBirthDate.split("-");

            year = Integer.parseInt(
                    dateParts[0]
            );

            month = Integer.parseInt(
                    dateParts[1]
            ) - 1;

            day = Integer.parseInt(
                    dateParts[2]
            );
        }

        birthDatePickerDialog = new DatePickerDialog(
                this,
                (view, selectedYear, selectedMonth, selectedDay) -> {

                    if (!canInteract()
                            || !ensureCustomerSession()) {
                        return;
                    }

                    selectedBirthDate = String.format(
                            Locale.US,
                            "%04d-%02d-%02d",
                            selectedYear,
                            selectedMonth + 1,
                            selectedDay
                    );

                    tilCustomerEditBirthDate.setError(null);

                    updateBirthDateDisplay();
                },
                year,
                month,
                day
        );

        Calendar maximumDate =
                Calendar.getInstance();

        maximumDate.clear();

        maximumDate.set(
                today.get(Calendar.YEAR),
                today.get(Calendar.MONTH),
                today.get(Calendar.DAY_OF_MONTH),
                23,
                59,
                59
        );

        birthDatePickerDialog
                .getDatePicker()
                .setMaxDate(
                        maximumDate.getTimeInMillis()
                );

        if (isValidBirthDate(selectedBirthDate)
                && !selectedBirthDate.isEmpty()) {

            birthDatePickerDialog
                    .getDatePicker()
                    .updateDate(year, month, day);
        }

        birthDatePickerDialog.setOnDismissListener(
                dialog -> birthDatePickerDialog = null
        );

        birthDatePickerDialog.show();
    }

    private void clearBirthDate() {

        if (!canInteract()
                || !ensureCustomerSession()) {
            return;
        }

        selectedBirthDate = "";

        tilCustomerEditBirthDate.setError(null);

        updateBirthDateDisplay();
    }

    private void updateBirthDateDisplay() {

        if (selectedBirthDate.isEmpty()) {

            edtCustomerEditBirthDate.setText("");

        } else {

            edtCustomerEditBirthDate.setText(
                    formatBirthDateForDisplay(
                            selectedBirthDate
                    )
            );
        }

        btnCustomerEditClearBirthDate.setEnabled(
                canInteract()
                        && !selectedBirthDate.isEmpty()
        );
    }

    private String formatBirthDateForDisplay(
            String birthDate
    ) {

        if (birthDate == null
                || birthDate.trim().isEmpty()) {
            return "";
        }

        if (!birthDate.matches(
                "\\d{4}-\\d{2}-\\d{2}"
        )) {
            return birthDate;
        }

        String[] dateParts =
                birthDate.split("-");

        return dateParts[2]
                + "/"
                + dateParts[1]
                + "/"
                + dateParts[0];
    }

    private Calendar getVietnamToday() {

        return Calendar.getInstance(
                TimeZone.getTimeZone(
                        "Asia/Ho_Chi_Minh"
                )
        );
    }

    private boolean isValidBirthDate(
            String birthDate
    ) {

        if (birthDate == null
                || birthDate.isEmpty()) {
            return true;
        }

        if (!birthDate.matches(
                "\\d{4}-\\d{2}-\\d{2}"
        )) {
            return false;
        }

        try {

            String[] dateParts =
                    birthDate.split("-");

            int year = Integer.parseInt(
                    dateParts[0]
            );

            int month = Integer.parseInt(
                    dateParts[1]
            );

            int day = Integer.parseInt(
                    dateParts[2]
            );

            if (year <= 0) {
                return false;
            }

            Calendar selectedDate =
                    Calendar.getInstance(
                            TimeZone.getTimeZone(
                                    "Asia/Ho_Chi_Minh"
                            )
                    );

            selectedDate.clear();

            selectedDate.setLenient(false);

            selectedDate.set(
                    year,
                    month - 1,
                    day
            );

            selectedDate.getTimeInMillis();

            Calendar today =
                    getVietnamToday();

            today.set(
                    Calendar.HOUR_OF_DAY,
                    23
            );

            today.set(
                    Calendar.MINUTE,
                    59
            );

            today.set(
                    Calendar.SECOND,
                    59
            );

            today.set(
                    Calendar.MILLISECOND,
                    999
            );

            return !selectedDate.after(today);

        } catch (RuntimeException exception) {

            return false;
        }
    }

    private void validateAndSaveProfile() {

        if (!canInteract()) {
            return;
        }

        if (!ensureCustomerSession()) {
            return;
        }

        if (!currentUser.getUserId().equals(
                sessionManager.getUserId()
        )) {

            finish();

            return;
        }

        String fullName = getInput(
                edtCustomerEditFullName
        ).trim();

        String phoneNumber = getInput(
                edtCustomerEditPhone
        ).trim();

        String birthDate =
                selectedBirthDate;

        String address = getInput(
                edtCustomerEditAddress
        ).trim();

        clearErrors();

        boolean isValid = true;

        View firstInvalidView = null;

        if (fullName.length() < 2
                || fullName.length() > 100
                || fullName.indexOf('\0') >= 0) {

            tilCustomerEditFullName.setError(
                    "Họ và tên phải hợp lệ và có từ 2 đến 100 ký tự."
            );

            firstInvalidView =
                    edtCustomerEditFullName;

            isValid = false;
        }

        if (!phoneNumber.isEmpty()
                && !phoneNumber.matches(
                "^(?:0|\\+84)[35789]\\d{8}$"
        )) {

            tilCustomerEditPhone.setError(
                    "Số điện thoại di động Việt Nam không hợp lệ."
            );

            if (firstInvalidView == null) {

                firstInvalidView =
                        edtCustomerEditPhone;
            }

            isValid = false;
        }

        if (!isValidBirthDate(birthDate)) {

            tilCustomerEditBirthDate.setError(
                    "Ngày sinh không hợp lệ hoặc ở tương lai."
            );

            isValid = false;
        }

        if (address.length() > 255
                || address.indexOf('\0') >= 0) {

            tilCustomerEditAddress.setError(
                    "Địa chỉ phải hợp lệ và không vượt quá 255 ký tự."
            );

            if (firstInvalidView == null) {

                firstInvalidView =
                        edtCustomerEditAddress;
            }

            isValid = false;
        }

        if (!isValid) {

            if (firstInvalidView != null) {

                firstInvalidView.requestFocus();
            }

            return;
        }

        if (isSameAsCurrentUser(
                fullName,
                phoneNumber,
                birthDate,
                address
        )) {

            showToast(
                    "Thông tin hồ sơ không thay đổi."
            );

            return;
        }

        UpdateProfileRequest request =
                new UpdateProfileRequest(

                        getChangedValue(
                                fullName,
                                currentUser.getFullName()
                        ),

                        getChangedValue(
                                phoneNumber,
                                currentUser.getPhoneNumber()
                        ),

                        getChangedValue(
                                birthDate,
                                currentUser.getBirthDate()
                        ),

                        getChangedValue(
                                address,
                                currentUser.getAddress()
                        )
                );

        saveProfile(request);
    }

    private String getChangedValue(
            String newValue,
            String oldValue
    ) {

        if (normalizeValue(newValue).equals(
                normalizeValue(oldValue)
        )) {

            return null;
        }

        return normalizeValue(newValue);
    }

    private void saveProfile(
            @NonNull UpdateProfileRequest request
    ) {

        if (!canInteract()
                || !ensureCustomerSession()) {
            return;
        }

        if (!request.hasChanges()) {

            showToast(
                    "Thông tin hồ sơ không thay đổi."
            );

            return;
        }

        isSaving = true;

        final int currentRequest =
                ++requestVersion;

        final String expectedUserId =
                currentUser.getUserId();

        showLoading();

        UserRemoteRepository.updateMyProfile(
                getApplicationContext(),
                request,
                new UserRemoteRepository.UserCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull User updatedUser
                    ) {

                        runOnUiThread(() -> {

                            if (!isValidCallback(
                                    currentRequest,
                                    expectedUserId
                            )) {
                                return;
                            }

                            isSaving = false;

                            if (!expectedUserId.equals(
                                    updatedUser.getUserId()
                            ) || !updatedUser.isCustomer()
                                    || !updatedUser.isActive()) {

                                showContent();

                                showToast(
                                        "Kết quả cập nhật hồ sơ không hợp lệ."
                                );

                                return;
                            }

                            currentUser = updatedUser;

                            showToast(
                                    "Cập nhật thông tin cá nhân thành công."
                            );

                            setResult(RESULT_OK);

                            finish();
                        });
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {

                        runOnUiThread(() -> {

                            if (!isValidCallback(
                                    currentRequest,
                                    expectedUserId
                            )) {
                                return;
                            }

                            isSaving = false;

                            showContent();

                            showToast(
                                    getErrorMessage(message)
                            );
                        });
                    }
                }
        );
    }

    private boolean isSameAsCurrentUser(
            String fullName,
            String phoneNumber,
            String birthDate,
            String address
    ) {

        if (currentUser == null) {
            return false;
        }

        return normalizeValue(fullName).equals(
                normalizeValue(
                        currentUser.getFullName()
                )
        ) && normalizeValue(phoneNumber).equals(
                normalizeValue(
                        currentUser.getPhoneNumber()
                )
        ) && normalizeValue(birthDate).equals(
                normalizeValue(
                        currentUser.getBirthDate()
                )
        ) && normalizeValue(address).equals(
                normalizeValue(
                        currentUser.getAddress()
                )
        );
    }

    private boolean hasUnsavedChanges() {

        if (currentUser == null) {
            return false;
        }

        return !isSameAsCurrentUser(

                getInput(
                        edtCustomerEditFullName
                ),

                getInput(
                        edtCustomerEditPhone
                ),

                selectedBirthDate,

                getInput(
                        edtCustomerEditAddress
                )
        );
    }

    private void attemptExit() {

        if (isSaving) {

            showToast(
                    "Đang lưu thông tin, vui lòng thử lại sau."
            );

            return;
        }

        if (hasUnsavedChanges()
                || restoredDraft != null) {

            showDiscardChangesConfirmation();

            return;
        }

        finish();
    }

    private void showDiscardChangesConfirmation() {

        new MaterialAlertDialogBuilder(this)

                .setTitle(
                        "Hủy chỉnh sửa?"
                )

                .setMessage(
                        "Bạn có thay đổi chưa lưu. "
                                + "Nếu thoát, những thay đổi này "
                                + "sẽ không được giữ lại."
                )

                .setNegativeButton(
                        "Tiếp tục chỉnh sửa",
                        (dialog, which) ->
                                dialog.dismiss()
                )

                .setPositiveButton(
                        "Thoát",
                        (dialog, which) ->
                                finish()
                )

                .show();
    }

    private boolean canInteract() {

        return currentUser != null
                && !isLoading
                && !isSaving
                && !isRedirectingToLogin
                && !isFinishing()
                && !isDestroyed();
    }

    private void updateActionStates() {

        boolean enabled =
                canInteract();

        edtCustomerEditFullName.setEnabled(
                enabled
        );

        edtCustomerEditPhone.setEnabled(
                enabled
        );

        edtCustomerEditAddress.setEnabled(
                enabled
        );

        edtCustomerEditBirthDate.setEnabled(
                enabled
        );

        btnCustomerEditClearBirthDate.setEnabled(
                enabled
                        && !selectedBirthDate.isEmpty()
        );

        btnCustomerEditProfileSave.setEnabled(
                enabled
        );

        btnCustomerEditProfileCancel.setEnabled(
                !isSaving
        );

        btnCustomerEditProfileRetry.setEnabled(
                !isLoading
                        && !isSaving
                        && !isRedirectingToLogin
        );
    }

    private void showLoading() {

        progressCustomerEditProfile.setVisibility(
                View.VISIBLE
        );

        scrollCustomerEditProfileContent.setVisibility(
                View.GONE
        );

        layoutCustomerEditProfileError.setVisibility(
                View.GONE
        );

        updateActionStates();
    }

    private void showContent() {

        progressCustomerEditProfile.setVisibility(
                View.GONE
        );

        layoutCustomerEditProfileError.setVisibility(
                View.GONE
        );

        scrollCustomerEditProfileContent.setVisibility(
                View.VISIBLE
        );

        updateActionStates();
    }

    private void showError(String message) {

        progressCustomerEditProfile.setVisibility(
                View.GONE
        );

        scrollCustomerEditProfileContent.setVisibility(
                View.GONE
        );

        txtCustomerEditProfileError.setText(
                getErrorMessage(message)
        );

        layoutCustomerEditProfileError.setVisibility(
                View.VISIBLE
        );

        updateActionStates();
    }

    private void clearErrors() {

        tilCustomerEditFullName.setError(null);

        tilCustomerEditEmail.setError(null);

        tilCustomerEditPhone.setError(null);

        tilCustomerEditBirthDate.setError(null);

        tilCustomerEditAddress.setError(null);
    }

    private String getInput(
            TextInputEditText input
    ) {

        if (input == null
                || input.getText() == null) {

            return "";
        }

        return input.getText().toString();
    }

    private String normalizeValue(
            String value
    ) {

        return value == null
                ? ""
                : value.trim();
    }

    private String getNameInitials(
            String fullName
    ) {

        if (fullName == null
                || fullName.trim().isEmpty()) {

            return "KH";
        }

        String[] parts =
                fullName.trim().split("\\s+");

        String firstInitial =
                parts[0].substring(0, 1);

        if (parts.length == 1) {

            return firstInitial.toUpperCase(
                    new Locale("vi", "VN")
            );
        }

        String lastInitial =
                parts[parts.length - 1]
                        .substring(0, 1);

        return (firstInitial + lastInitial)
                .toUpperCase(
                        new Locale("vi", "VN")
                );
    }

    private boolean ensureCustomerSession() {

        if (isFinishing()
                || isDestroyed()
                || isRedirectingToLogin) {

            return false;
        }

        if (sessionManager != null
                && sessionManager.isCustomer()
                && sessionManager.hasAuthenticatedSession()
                && !normalizeValue(
                sessionManager.getUserId()
        ).isEmpty()) {

            return true;
        }

        openLogin();

        return false;
    }

    private boolean isValidCallback(
            int expectedRequest,
            String expectedUserId
    ) {

        if (isFinishing()
                || isDestroyed()
                || isRedirectingToLogin
                || expectedRequest != requestVersion) {

            return false;
        }

        if (!ensureCustomerSession()) {
            return false;
        }

        if (!expectedUserId.equals(
                sessionManager.getUserId()
        )) {

            finish();

            return false;
        }

        return true;
    }

    private String getErrorMessage(
            String message
    ) {

        if (message == null
                || message.trim().isEmpty()) {

            return "Không thể xử lý yêu cầu.";
        }

        return message.trim();
    }

    private void showToast(
            String message
    ) {

        if (isFinishing()
                || isDestroyed()) {

            return;
        }

        Toast.makeText(
                this,
                message,
                Toast.LENGTH_LONG
        ).show();
    }

    private void openLogin() {

        if (isRedirectingToLogin
                || isFinishing()
                || isDestroyed()) {

            return;
        }

        isRedirectingToLogin = true;

        requestVersion++;

        currentUser = null;

        restoredDraft = null;

        Intent intent = new Intent(
                CustomerEditProfileActivity.this,
                LoginActivity.class
        );

        intent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);

        finish();
    }

    private void restoreDraftState(
            Bundle savedInstanceState
    ) {

        if (savedInstanceState == null
                || !savedInstanceState.containsKey(
                STATE_USER_ID
        )) {

            return;
        }

        if (!normalizeValue(
                sessionManager.getUserId()
        ).equals(
                savedInstanceState.getString(
                        STATE_USER_ID
                )
        )) {

            return;
        }

        restoredDraft =
                new Bundle(savedInstanceState);
    }

    @Override
    protected void onSaveInstanceState(
            @NonNull Bundle outState
    ) {

        super.onSaveInstanceState(outState);

        if (currentUser != null
                && !isSaving
                && hasUnsavedChanges()) {

            outState.putString(
                    STATE_USER_ID,
                    currentUser.getUserId()
            );

            outState.putString(
                    STATE_FULL_NAME,
                    getInput(
                            edtCustomerEditFullName
                    )
            );

            outState.putString(
                    STATE_PHONE,
                    getInput(
                            edtCustomerEditPhone
                    )
            );

            outState.putString(
                    STATE_BIRTH_DATE,
                    selectedBirthDate
            );

            outState.putString(
                    STATE_ADDRESS,
                    getInput(
                            edtCustomerEditAddress
                    )
            );

        } else if (restoredDraft != null
                && !isSaving) {

            outState.putString(
                    STATE_USER_ID,
                    restoredDraft.getString(
                            STATE_USER_ID
                    )
            );

            outState.putString(
                    STATE_FULL_NAME,
                    restoredDraft.getString(
                            STATE_FULL_NAME
                    )
            );

            outState.putString(
                    STATE_PHONE,
                    restoredDraft.getString(
                            STATE_PHONE
                    )
            );

            outState.putString(
                    STATE_BIRTH_DATE,
                    restoredDraft.getString(
                            STATE_BIRTH_DATE
                    )
            );

            outState.putString(
                    STATE_ADDRESS,
                    restoredDraft.getString(
                            STATE_ADDRESS
                    )
            );
        }
    }

    @Override
    protected void onDestroy() {

        requestVersion++;

        if (birthDatePickerDialog != null) {

            birthDatePickerDialog.dismiss();

            birthDatePickerDialog = null;
        }

        currentUser = null;

        restoredDraft = null;

        super.onDestroy();
    }
}