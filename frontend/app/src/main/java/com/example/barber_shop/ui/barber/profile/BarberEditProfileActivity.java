package com.example.barber_shop.ui.barber.profile;

import android.app.DatePickerDialog;
import android.content.Context;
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
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.model.User;
import com.example.barber_shop.data.remote.dto.request.UpdateProfileRequest;
import com.example.barber_shop.data.remote.dto.response.ReviewResponse;
import com.example.barber_shop.data.repository.UserRemoteRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.GregorianCalendar;
import java.util.Locale;
import java.util.TimeZone;

public class BarberEditProfileActivity extends AppCompatActivity {

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private static final String VIETNAM_TIME_ZONE =
            "Asia/Ho_Chi_Minh";

    private static final String PHONE_REGEX =
            "^(?:0|\\+84)[35789][0-9]{8}$";

    private static final String DATE_REGEX =
            "[0-9]{4}-[0-9]{2}-[0-9]{2}";

    private static final String STATE_USER_ID =
            "state_user_id";

    private static final String STATE_SESSION_GENERATION =
            "state_session_generation";

    private static final String STATE_DRAFT =
            "state_profile_draft";

    private static final String STATE_NEEDS_VERIFICATION =
            "state_needs_verification";

    private static final int FIELD_FULL_NAME = 0;

    private static final int FIELD_PHONE_NUMBER = 1;

    private static final int FIELD_BIRTH_DATE = 2;

    private static final int FIELD_ADDRESS = 3;

    private static final int FIELD_COUNT = 4;

    private SessionManager sessionManager;

    private SessionManager.SessionSnapshot screenSession;

    private TextInputLayout layoutFullName;
    private TextInputLayout layoutEmail;
    private TextInputLayout layoutPhoneNumber;
    private TextInputLayout layoutBirthDate;
    private TextInputLayout layoutAddress;

    private TextInputEditText edtFullName;
    private TextInputEditText edtEmail;
    private TextInputEditText edtPhoneNumber;
    private TextInputEditText edtBirthDate;
    private TextInputEditText edtAddress;

    private User originalUser;

    private String[] pendingDraft;

    private String[] submittedDraft;

    private String selectedBirthDate = "";

    private long requestVersion;

    private boolean isProfileLoaded;
    private boolean isLoading;
    private boolean isSaving;
    private boolean isVerifying;
    private boolean isBindingData;
    private boolean needsVerification;
    private boolean isRedirectingToLogin;

    private DatePickerDialog birthDateDialog;

    private AlertDialog exitDialog;

    @Override
    protected void onCreate(
            @Nullable Bundle savedInstanceState
    ) {
        super.onCreate(savedInstanceState);

        sessionManager =
                new SessionManager(this);

        screenSession =
                sessionManager.getSessionSnapshot();

        if (!ensureBarberSession()) {
            return;
        }

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_barber_edit_profile
        );

        setupWindowInsets();

        initViews();

        restoreDraft(savedInstanceState);

        setupListeners();

        updateActionButtons();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (!isActivityAvailable()
                || !ensureBarberSession()) {
            return;
        }

        if (!isProfileLoaded
                && !isLoading
                && !isSaving
                && !isVerifying) {
            loadProfile();
        }
    }

    @Override
    protected void onSaveInstanceState(
            @NonNull Bundle outState
    ) {
        super.onSaveInstanceState(outState);

        if (!hasValidBarberSession()) {
            return;
        }

        outState.putString(
                STATE_USER_ID,
                screenSession.getUserId()
        );

        outState.putString(
                STATE_SESSION_GENERATION,
                screenSession.getGeneration()
        );

        boolean shouldVerify =
                isSaving
                        || isVerifying
                        || needsVerification;

        outState.putBoolean(
                STATE_NEEDS_VERIFICATION,
                shouldVerify
        );

        String[] draft;

        if (shouldVerify
                && submittedDraft != null) {
            draft = submittedDraft.clone();

        } else if (isProfileLoaded
                && originalUser != null) {
            draft = createDraft();

        } else if (pendingDraft != null) {
            draft = pendingDraft.clone();

        } else {
            draft = null;
        }

        if (hasDraft(draft)) {
            outState.putStringArray(
                    STATE_DRAFT,
                    draft
            );
        }
    }

    @Override
    protected void onDestroy() {
        requestVersion++;

        if (birthDateDialog != null) {
            birthDateDialog.dismiss();
            birthDateDialog = null;
        }

        if (exitDialog != null) {
            exitDialog.dismiss();
            exitDialog = null;
        }

        originalUser = null;

        pendingDraft = null;

        submittedDraft = null;

        super.onDestroy();
    }

    private void setupWindowInsets() {
        View root =
                findViewById(
                        R.id.barberEditProfileRoot
                );

        int initialLeft = root.getPaddingLeft();
        int initialTop = root.getPaddingTop();
        int initialRight = root.getPaddingRight();
        int initialBottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (view, windowInsets) -> {

                    Insets insets =
                            windowInsets.getInsets(
                                    WindowInsetsCompat.Type.systemBars()
                                            | WindowInsetsCompat.Type.displayCutout()
                                            | WindowInsetsCompat.Type.ime()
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
        layoutFullName =
                findViewById(
                        R.id.layoutBarberEditProfileFullName
                );

        layoutEmail =
                findViewById(
                        R.id.layoutBarberEditProfileEmail
                );

        layoutPhoneNumber =
                findViewById(
                        R.id.layoutBarberEditProfilePhoneNumber
                );

        layoutBirthDate =
                findViewById(
                        R.id.layoutBarberEditProfileBirthDate
                );

        layoutAddress =
                findViewById(
                        R.id.layoutBarberEditProfileAddress
                );

        edtFullName =
                findViewById(
                        R.id.edtBarberEditProfileFullName
                );

        edtEmail =
                findViewById(
                        R.id.edtBarberEditProfileEmail
                );

        edtPhoneNumber =
                findViewById(
                        R.id.edtBarberEditProfilePhoneNumber
                );

        edtBirthDate =
                findViewById(
                        R.id.edtBarberEditProfileBirthDate
                );

        edtAddress =
                findViewById(
                        R.id.edtBarberEditProfileAddress
                );

        edtEmail.setKeyListener(null);
        edtEmail.setFocusable(false);
        edtEmail.setFocusableInTouchMode(false);
        edtEmail.setClickable(false);
        edtEmail.setLongClickable(false);
        edtEmail.setCursorVisible(false);

        edtBirthDate.setKeyListener(null);
        edtBirthDate.setFocusable(false);
        edtBirthDate.setFocusableInTouchMode(false);
        edtBirthDate.setLongClickable(false);
        edtBirthDate.setCursorVisible(false);
        edtBirthDate.setClickable(true);
    }

    private void setupListeners() {
        findViewById(
                R.id.btnBarberEditProfileBack
        ).setOnClickListener(
                view -> requestExit()
        );

        findViewById(
                R.id.btnBarberEditProfileCancel
        ).setOnClickListener(
                view -> requestExit()
        );

        findViewById(
                R.id.btnBarberEditProfileRetry
        ).setOnClickListener(
                view -> loadProfile()
        );

        findViewById(
                R.id.btnBarberEditProfileSave
        ).setOnClickListener(
                view -> saveProfile()
        );

        findViewById(
                R.id.btnBarberEditProfileVerifySave
        ).setOnClickListener(
                view -> verifySavedProfile()
        );

        edtBirthDate.setOnClickListener(
                view -> showBirthDatePicker()
        );

        findViewById(
                R.id.btnBarberEditProfileClearBirthDate
        ).setOnClickListener(
                view -> clearBirthDate()
        );

        addInputWatcher(
                edtFullName,
                layoutFullName
        );

        addInputWatcher(
                edtPhoneNumber,
                layoutPhoneNumber
        );

        addInputWatcher(
                edtAddress,
                layoutAddress
        );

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

    private void addInputWatcher(
            @NonNull TextInputEditText editText,
            @NonNull TextInputLayout inputLayout
    ) {
        editText.addTextChangedListener(
                new TextWatcher() {

                    @Override
                    public void beforeTextChanged(
                            CharSequence value,
                            int start,
                            int count,
                            int after
                    ) {
                    }

                    @Override
                    public void onTextChanged(
                            CharSequence value,
                            int start,
                            int before,
                            int count
                    ) {
                    }

                    @Override
                    public void afterTextChanged(
                            Editable value
                    ) {
                        if (isBindingData
                                || !isProfileLoaded
                                || isSaving
                                || isVerifying
                                || needsVerification) {
                            return;
                        }

                        inputLayout.setError(null);

                        clearSaveError();

                        updateActionButtons();
                    }
                }
        );
    }

    private void restoreDraft(
            @Nullable Bundle savedInstanceState
    ) {
        if (savedInstanceState == null
                || screenSession == null) {
            return;
        }

        String savedUserId =
                savedInstanceState.getString(
                        STATE_USER_ID
                );

        String savedGeneration =
                savedInstanceState.getString(
                        STATE_SESSION_GENERATION
                );

        if (!sameUuid(
                savedUserId,
                screenSession.getUserId()
        )) {
            return;
        }

        if (!screenSession.getGeneration().equals(
                savedGeneration
        )) {
            return;
        }

        String[] savedDraft =
                savedInstanceState.getStringArray(
                        STATE_DRAFT
                );

        if (!hasDraft(savedDraft)) {
            return;
        }

        pendingDraft =
                savedDraft.clone();

        needsVerification =
                savedInstanceState.getBoolean(
                        STATE_NEEDS_VERIFICATION,
                        false
                );

        if (needsVerification) {
            submittedDraft =
                    savedDraft.clone();
        }
    }

    private void loadProfile() {
        if (!isActivityAvailable()
                || isLoading
                || isSaving
                || isVerifying
                || !ensureBarberSession()) {
            return;
        }

        long expectedVersion =
                ++requestVersion;

        isLoading = true;

        isProfileLoaded = false;

        originalUser = null;

        showLoading(
                "Đang tải thông tin hồ sơ..."
        );

        UserRemoteRepository.getMyProfile(
                getApplicationContext(),
                new UserRemoteRepository.UserCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull User user
                    ) {
                        runOnUiThread(() -> {

                            if (!canApplyResult(
                                    expectedVersion
                            ) || !isLoading) {
                                return;
                            }

                            isLoading = false;

                            if (!isValidUser(user)) {
                                showLoadError(
                                        "Thông tin tài khoản Barber "
                                                + "không hợp lệ."
                                );
                                return;
                            }

                            String[] draft =
                                    pendingDraft;

                            pendingDraft = null;

                            bindProfile(
                                    user,
                                    draft
                            );

                            showContent();

                            if (needsVerification) {
                                showSaveError(
                                        "Một yêu cầu lưu trước đó "
                                                + "chưa được xác nhận kết quả. "
                                                + "Vui lòng kiểm tra lại hồ sơ "
                                                + "trước khi tiếp tục chỉnh sửa."
                                );
                            }

                            updateActionButtons();
                        });
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        runOnUiThread(() -> {

                            if (!canApplyResult(
                                    expectedVersion
                            ) || !isLoading) {
                                return;
                            }

                            isLoading = false;

                            showLoadError(message);
                        });
                    }
                }
        );
    }

    private void bindProfile(
            @NonNull User user,
            @Nullable String[] draft
    ) {
        isBindingData = true;

        originalUser = user;

        clearInputErrors();

        clearSaveError();

        setText(
                R.id.txtBarberEditProfileAvatar,
                getNameInitials(
                        user.getFullName()
                )
        );

        setText(
                R.id.txtBarberEditProfileHeaderName,
                user.getFullName()
        );

        setText(
                R.id.txtBarberEditProfileHeaderEmail,
                user.getEmail()
        );

        setText(
                R.id.txtBarberEditProfileUserId,
                user.getUserId()
        );

        setText(
                R.id.txtBarberEditProfileRole,
                "Barber"
        );

        edtFullName.setText(
                user.getFullName()
        );

        edtEmail.setText(
                user.getEmail()
        );

        edtPhoneNumber.setText(
                normalize(
                        user.getPhoneNumber()
                )
        );

        edtAddress.setText(
                normalize(
                        user.getAddress()
                )
        );

        selectedBirthDate =
                normalize(
                        user.getBirthDate()
                );

        updateBirthDateDisplay();

        if (hasDraft(draft)) {
            applyDraft(draft);
        }

        isProfileLoaded = true;

        isBindingData = false;

        updateActionButtons();
    }

    private void applyDraft(
            @NonNull String[] draft
    ) {
        if (draft.length != FIELD_COUNT) {
            return;
        }

        if (draft[FIELD_FULL_NAME] != null) {
            edtFullName.setText(
                    draft[FIELD_FULL_NAME]
            );
        }

        if (draft[FIELD_PHONE_NUMBER] != null) {
            edtPhoneNumber.setText(
                    draft[FIELD_PHONE_NUMBER]
            );
        }

        if (draft[FIELD_BIRTH_DATE] != null) {
            selectedBirthDate =
                    draft[FIELD_BIRTH_DATE];

            updateBirthDateDisplay();
        }

        if (draft[FIELD_ADDRESS] != null) {
            edtAddress.setText(
                    draft[FIELD_ADDRESS]
            );
        }
    }

    private void showBirthDatePicker() {
        if (!canEditProfile()
                || !ensureBarberSession()) {
            return;
        }

        if (birthDateDialog != null
                && birthDateDialog.isShowing()) {
            return;
        }

        hideKeyboard();

        Calendar today =
                Calendar.getInstance(
                        TimeZone.getTimeZone(
                                VIETNAM_TIME_ZONE
                        )
                );

        Calendar initialDate =
                Calendar.getInstance(
                        TimeZone.getTimeZone("UTC")
                );

        Date parsedDate =
                parseBirthDate(
                        selectedBirthDate
                );

        if (parsedDate != null
                && isValidBirthDate(
                selectedBirthDate
        )) {

            initialDate.setTime(
                    parsedDate
            );

        } else {

            initialDate.clear();

            initialDate.set(
                    today.get(Calendar.YEAR),
                    today.get(Calendar.MONTH),
                    today.get(Calendar.DAY_OF_MONTH)
            );
        }

        birthDateDialog =
                new DatePickerDialog(
                        this,
                        (datePicker, year, month, day) -> {

                            if (!canEditProfile()
                                    || !ensureBarberSession()) {
                                return;
                            }

                            String value =
                                    String.format(
                                            Locale.US,
                                            "%04d-%02d-%02d",
                                            year,
                                            month + 1,
                                            day
                                    );

                            if (!isValidBirthDate(value)) {
                                layoutBirthDate.setError(
                                        "Ngày sinh không hợp lệ."
                                );
                                return;
                            }

                            selectedBirthDate = value;

                            layoutBirthDate.setError(null);

                            updateBirthDateDisplay();

                            clearSaveError();

                            updateActionButtons();
                        },
                        initialDate.get(Calendar.YEAR),
                        initialDate.get(Calendar.MONTH),
                        initialDate.get(Calendar.DAY_OF_MONTH)
                );

        GregorianCalendar minimumDate =
                new GregorianCalendar();

        minimumDate.setGregorianChange(
                new Date(Long.MIN_VALUE)
        );

        minimumDate.clear();

        minimumDate.set(
                1,
                Calendar.JANUARY,
                1,
                0,
                0,
                0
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

        birthDateDialog
                .getDatePicker()
                .setMinDate(
                        minimumDate.getTimeInMillis()
                );

        birthDateDialog
                .getDatePicker()
                .setMaxDate(
                        maximumDate.getTimeInMillis()
                );

        birthDateDialog.setTitle(
                "Chọn ngày sinh"
        );

        birthDateDialog.setOnDismissListener(
                dialog -> birthDateDialog = null
        );

        birthDateDialog.show();
    }

    private void clearBirthDate() {
        if (!canEditProfile()
                || !ensureBarberSession()) {
            return;
        }

        selectedBirthDate = "";

        layoutBirthDate.setError(null);

        updateBirthDateDisplay();

        clearSaveError();

        updateActionButtons();
    }

    private void updateBirthDateDisplay() {
        if (selectedBirthDate.isEmpty()) {
            edtBirthDate.setText("");
            return;
        }

        Date date =
                parseBirthDate(
                        selectedBirthDate
                );

        if (date == null) {
            edtBirthDate.setText(
                    selectedBirthDate
            );
            return;
        }

        SimpleDateFormat displayFormat =
                createDateFormat(
                        "dd/MM/yyyy",
                        VIETNAM_LOCALE
                );

        edtBirthDate.setText(
                displayFormat.format(date)
        );
    }

    @Nullable
    private Date parseBirthDate(
            @Nullable String value
    ) {
        String normalized =
                normalize(value);

        if (!normalized.matches(DATE_REGEX)
                || normalized.startsWith("0000-")) {
            return null;
        }

        SimpleDateFormat dateFormat =
                createDateFormat(
                        "yyyy-MM-dd",
                        Locale.US
                );

        ParsePosition position =
                new ParsePosition(0);

        Date result =
                dateFormat.parse(
                        normalized,
                        position
                );

        if (result == null
                || position.getErrorIndex() >= 0
                || position.getIndex()
                != normalized.length()) {
            return null;
        }

        if (!normalized.equals(
                dateFormat.format(result)
        )) {
            return null;
        }

        return result;
    }

    @NonNull
    private SimpleDateFormat createDateFormat(
            @NonNull String pattern,
            @NonNull Locale locale
    ) {
        TimeZone utc =
                TimeZone.getTimeZone("UTC");

        GregorianCalendar calendar =
                new GregorianCalendar(
                        utc,
                        locale
                );

        calendar.setGregorianChange(
                new Date(Long.MIN_VALUE)
        );

        calendar.setLenient(false);

        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        pattern,
                        locale
                );

        formatter.setCalendar(calendar);

        formatter.setTimeZone(utc);

        formatter.setLenient(false);

        return formatter;
    }

    private boolean isValidBirthDate(
            @Nullable String value
    ) {
        if (parseBirthDate(value) == null) {
            return false;
        }

        String normalized =
                normalize(value);

        SimpleDateFormat todayFormatter =
                new SimpleDateFormat(
                        "yyyy-MM-dd",
                        Locale.US
                );

        todayFormatter.setTimeZone(
                TimeZone.getTimeZone(
                        VIETNAM_TIME_ZONE
                )
        );

        String today =
                todayFormatter.format(
                        new Date()
                );

        return normalized.compareTo(today) <= 0;
    }

    @NonNull
    private String[] createDraft() {
        String[] draft =
                new String[FIELD_COUNT];

        if (originalUser == null) {
            return draft;
        }

        String fullName =
                normalize(
                        getInputText(edtFullName)
                );

        String phoneNumber =
                normalize(
                        getInputText(edtPhoneNumber)
                );

        String birthDate =
                normalize(selectedBirthDate);

        String address =
                normalize(
                        getInputText(edtAddress)
                );

        if (!fullName.equals(
                normalize(
                        originalUser.getFullName()
                )
        )) {
            draft[FIELD_FULL_NAME] =
                    fullName;
        }

        if (!phoneNumber.equals(
                normalize(
                        originalUser.getPhoneNumber()
                )
        )) {
            draft[FIELD_PHONE_NUMBER] =
                    phoneNumber;
        }

        if (!birthDate.equals(
                normalize(
                        originalUser.getBirthDate()
                )
        )) {
            draft[FIELD_BIRTH_DATE] =
                    birthDate;
        }

        if (!address.equals(
                normalize(
                        originalUser.getAddress()
                )
        )) {
            draft[FIELD_ADDRESS] =
                    address;
        }

        return draft;
    }

    private boolean hasDraft(
            @Nullable String[] draft
    ) {
        if (draft == null
                || draft.length != FIELD_COUNT) {
            return false;
        }

        for (String value : draft) {
            if (value != null) {
                return true;
            }
        }

        return false;
    }

    private boolean hasUnsavedChanges() {
        return isProfileLoaded
                && originalUser != null
                && hasDraft(createDraft());
    }

    private boolean validateDraft(
            @NonNull String[] draft
    ) {
        clearInputErrors();

        boolean valid = true;

        String fullName =
                draft[FIELD_FULL_NAME];

        if (fullName != null) {

            if (fullName.length() < 2
                    || fullName.length() > 100) {

                layoutFullName.setError(
                        "Họ và tên phải từ 2 đến 100 ký tự."
                );

                valid = false;

            } else if (
                    fullName.indexOf('\0') >= 0
            ) {

                layoutFullName.setError(
                        "Họ và tên chứa ký tự không hợp lệ."
                );

                valid = false;
            }
        }

        String phoneNumber =
                draft[FIELD_PHONE_NUMBER];

        if (phoneNumber != null
                && !phoneNumber.isEmpty()
                && !phoneNumber.matches(
                PHONE_REGEX
        )) {

            layoutPhoneNumber.setError(
                    "Số điện thoại di động Việt Nam "
                            + "không hợp lệ."
            );

            valid = false;
        }

        String birthDate =
                draft[FIELD_BIRTH_DATE];

        if (birthDate != null
                && !birthDate.isEmpty()
                && !isValidBirthDate(
                birthDate
        )) {

            layoutBirthDate.setError(
                    "Ngày sinh không hợp lệ "
                            + "hoặc nằm trong tương lai."
            );

            valid = false;
        }

        String address =
                draft[FIELD_ADDRESS];

        if (address != null) {

            if (address.length() > 255) {

                layoutAddress.setError(
                        "Địa chỉ không được vượt quá "
                                + "255 ký tự."
                );

                valid = false;

            } else if (
                    address.indexOf('\0') >= 0
            ) {

                layoutAddress.setError(
                        "Địa chỉ chứa ký tự không hợp lệ."
                );

                valid = false;
            }
        }

        if (!valid) {
            focusFirstInvalidInput();
        }

        return valid;
    }

    private void focusFirstInvalidInput() {
        if (layoutFullName.getError() != null) {
            edtFullName.requestFocus();

        } else if (
                layoutPhoneNumber.getError() != null
        ) {
            edtPhoneNumber.requestFocus();

        } else if (
                layoutBirthDate.getError() != null
        ) {
            layoutBirthDate.requestRectangleOnScreen(
                    new android.graphics.Rect(
                            0,
                            0,
                            layoutBirthDate.getWidth(),
                            layoutBirthDate.getHeight()
                    ),
                    false
            );

        } else if (
                layoutAddress.getError() != null
        ) {
            edtAddress.requestFocus();
        }
    }

    private void saveProfile() {
        if (!canEditProfile()
                || !ensureBarberSession()) {
            return;
        }

        String[] draft =
                createDraft();

        if (!hasDraft(draft)) {
            updateActionButtons();
            return;
        }

        clearSaveError();

        if (!validateDraft(draft)) {
            return;
        }

        UpdateProfileRequest request =
                new UpdateProfileRequest(
                        draft[FIELD_FULL_NAME],
                        draft[FIELD_PHONE_NUMBER],
                        draft[FIELD_BIRTH_DATE],
                        draft[FIELD_ADDRESS]
                );

        if (!request.hasChanges()) {
            updateActionButtons();
            return;
        }

        hideKeyboard();

        submittedDraft =
                draft.clone();

        long expectedVersion =
                ++requestVersion;

        isSaving = true;

        showSavingState(
                "Đang lưu thay đổi..."
        );

        UserRemoteRepository.updateMyProfile(
                getApplicationContext(),
                request,
                new UserRemoteRepository.UserCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull User user
                    ) {
                        runOnUiThread(() -> {

                            if (!canApplyResult(
                                    expectedVersion
                            ) || !isSaving) {
                                return;
                            }

                            isSaving = false;

                            if (!isValidUser(user)
                                    || !matchesDraft(
                                    user,
                                    submittedDraft
                            )) {

                                handleUnconfirmedSave(
                                        "Chưa thể xác nhận toàn bộ "
                                                + "thông tin vừa cập nhật."
                                );

                                return;
                            }

                            finishSuccessfully(
                                    "Cập nhật hồ sơ thành công."
                            );
                        });
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        runOnUiThread(() -> {

                            if (!canApplyResult(
                                    expectedVersion
                            ) || !isSaving) {
                                return;
                            }

                            isSaving = false;

                            handleUnconfirmedSave(
                                    message
                            );
                        });
                    }
                }
        );
    }

    private void handleUnconfirmedSave(
            @Nullable String message
    ) {
        isSaving = false;

        isVerifying = false;

        needsVerification = true;

        hideSavingState();

        String detail =
                displayValue(
                        message,
                        "Không nhận được kết quả "
                                + "cập nhật hợp lệ."
                );

        showSaveError(
                detail
                        + "\n\n"
                        + "Vui lòng kiểm tra lại hồ sơ "
                        + "trước khi gửi yêu cầu lưu tiếp theo."
        );

        updateActionButtons();
    }

    private void verifySavedProfile() {
        if (!isActivityAvailable()
                || !isProfileLoaded
                || !needsVerification
                || isLoading
                || isSaving
                || isVerifying
                || !hasDraft(submittedDraft)
                || !ensureBarberSession()) {
            return;
        }

        long expectedVersion =
                ++requestVersion;

        String[] expectedDraft =
                submittedDraft.clone();

        isVerifying = true;

        clearSaveError();

        showSavingState(
                "Đang kiểm tra lại hồ sơ từ hệ thống..."
        );

        UserRemoteRepository.getMyProfile(
                getApplicationContext(),
                new UserRemoteRepository.UserCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull User user
                    ) {
                        runOnUiThread(() -> {

                            if (!canApplyResult(
                                    expectedVersion
                            ) || !isVerifying) {
                                return;
                            }

                            isVerifying = false;

                            hideSavingState();

                            if (!isValidUser(user)) {

                                handleUnconfirmedSave(
                                        "Thông tin hồ sơ trả về "
                                                + "không hợp lệ."
                                );

                                return;
                            }

                            if (matchesDraft(
                                    user,
                                    expectedDraft
                            )) {

                                finishSuccessfully(
                                        "Hồ sơ hiện đã có đầy đủ "
                                                + "các thông tin bạn yêu cầu."
                                );

                                return;
                            }

                            needsVerification = false;

                            submittedDraft = null;

                            bindProfile(
                                    user,
                                    expectedDraft
                            );

                            showContent();

                            showSaveError(
                                    "Hồ sơ hiện tại trên hệ thống "
                                            + "chưa khớp với toàn bộ "
                                            + "thông tin bạn muốn cập nhật.\n\n"
                                            + "Bản nháp đã được giữ lại. "
                                            + "Vui lòng kiểm tra và nhấn "
                                            + "Lưu thay đổi nếu muốn cập nhật."
                            );

                            updateActionButtons();
                        });
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        runOnUiThread(() -> {

                            if (!canApplyResult(
                                    expectedVersion
                            ) || !isVerifying) {
                                return;
                            }

                            isVerifying = false;

                            handleUnconfirmedSave(
                                    message
                            );
                        });
                    }
                }
        );
    }

    private boolean matchesDraft(
            @Nullable User user,
            @Nullable String[] draft
    ) {
        if (user == null
                || !hasDraft(draft)) {
            return false;
        }

        String[] actualValues = {
                normalize(user.getFullName()),
                normalize(user.getPhoneNumber()),
                normalize(user.getBirthDate()),
                normalize(user.getAddress())
        };

        for (int i = 0; i < FIELD_COUNT; i++) {

            if (draft[i] != null
                    && !draft[i].equals(
                    actualValues[i]
            )) {
                return false;
            }
        }

        return true;
    }

    private void finishSuccessfully(
            @NonNull String message
    ) {
        if (!isActivityAvailable()
                || !ensureBarberSession()) {
            return;
        }

        isSaving = false;

        isVerifying = false;

        needsVerification = false;

        isProfileLoaded = false;

        submittedDraft = null;

        pendingDraft = null;

        originalUser = null;

        requestVersion++;

        setResult(RESULT_OK);

        Toast.makeText(
                getApplicationContext(),
                message,
                Toast.LENGTH_SHORT
        ).show();

        finish();
    }

    private void requestExit() {
        if (!isActivityAvailable()
                || !ensureBarberSession()) {
            return;
        }

        if (isSaving || isVerifying) {

            Toast.makeText(
                    this,
                    "Đang xử lý hồ sơ. "
                            + "Vui lòng hoàn tất thao tác.",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        if (!needsVerification
                && !hasUnsavedChanges()
                && !hasDraft(pendingDraft)) {

            finish();
            return;
        }

        if (exitDialog != null
                && exitDialog.isShowing()) {
            return;
        }

        hideKeyboard();

        String title =
                needsVerification
                        ? "Rời màn hình?"
                        : "Hủy thay đổi?";

        String message =
                needsVerification
                        ? "Kết quả cập nhật hồ sơ "
                          + "chưa được xác nhận đầy đủ. "
                          + "Dữ liệu có thể đã được "
                          + "cập nhật trên hệ thống. "
                          + "Bạn có muốn rời màn hình không?"
                        : "Thông tin bạn vừa chỉnh sửa "
                          + "chưa được lưu. "
                          + "Bạn có muốn rời màn hình không?";

        exitDialog =
                new MaterialAlertDialogBuilder(this)
                        .setTitle(title)
                        .setMessage(message)
                        .setNegativeButton(
                                "Ở lại",
                                null
                        )
                        .setPositiveButton(
                                "Rời khỏi",
                                (dialog, which) -> {

                                    pendingDraft = null;

                                    submittedDraft = null;

                                    finish();
                                }
                        )
                        .create();

        exitDialog.setOnDismissListener(
                dialog -> exitDialog = null
        );

        exitDialog.show();
    }

    private void showLoading(
            @NonNull String message
    ) {
        setVisible(
                R.id.scrollBarberEditProfileContent,
                false
        );

        setVisible(
                R.id.layoutBarberEditProfileError,
                false
        );

        setVisible(
                R.id.layoutBarberEditProfileLoading,
                true
        );

        setText(
                R.id.txtBarberEditProfileLoadingMessage,
                message
        );

        updateActionButtons();
    }

    private void showContent() {
        setVisible(
                R.id.layoutBarberEditProfileLoading,
                false
        );

        setVisible(
                R.id.layoutBarberEditProfileError,
                false
        );

        setVisible(
                R.id.scrollBarberEditProfileContent,
                true
        );

        updateActionButtons();
    }

    private void showLoadError(
            @Nullable String message
    ) {
        isLoading = false;

        isProfileLoaded = false;

        originalUser = null;

        setVisible(
                R.id.scrollBarberEditProfileContent,
                false
        );

        setVisible(
                R.id.layoutBarberEditProfileLoading,
                false
        );

        setVisible(
                R.id.layoutBarberEditProfileError,
                true
        );

        setText(
                R.id.txtBarberEditProfileError,
                displayValue(
                        message,
                        "Không thể tải thông tin hồ sơ. "
                                + "Vui lòng thử lại."
                )
        );

        updateActionButtons();
    }

    private void showSavingState(
            @NonNull String message
    ) {
        setText(
                R.id.txtBarberEditProfileSavingMessage,
                message
        );

        setVisible(
                R.id.layoutBarberEditProfileSaving,
                true
        );

        updateActionButtons();
    }

    private void hideSavingState() {
        setVisible(
                R.id.layoutBarberEditProfileSaving,
                false
        );
    }

    private void showSaveError(
            @Nullable String message
    ) {
        setText(
                R.id.txtBarberEditProfileSaveError,
                displayValue(
                        message,
                        "Không thể xác nhận kết quả "
                                + "cập nhật hồ sơ."
                )
        );

        setVisible(
                R.id.txtBarberEditProfileSaveError,
                true
        );
    }

    private void clearSaveError() {
        setText(
                R.id.txtBarberEditProfileSaveError,
                ""
        );

        setVisible(
                R.id.txtBarberEditProfileSaveError,
                false
        );
    }

    private void clearInputErrors() {
        layoutFullName.setError(null);

        layoutEmail.setError(null);

        layoutPhoneNumber.setError(null);

        layoutBirthDate.setError(null);

        layoutAddress.setError(null);
    }

    private void updateActionButtons() {
        boolean available =
                isActivityAvailable();

        boolean processing =
                isSaving || isVerifying;

        boolean editable =
                available
                        && isProfileLoaded
                        && !isLoading
                        && !processing
                        && !needsVerification;

        layoutFullName.setEnabled(editable);

        layoutPhoneNumber.setEnabled(editable);

        layoutBirthDate.setEnabled(editable);

        layoutAddress.setEnabled(editable);

        edtFullName.setEnabled(editable);

        edtPhoneNumber.setEnabled(editable);

        edtBirthDate.setEnabled(editable);

        edtAddress.setEnabled(editable);

        edtEmail.setKeyListener(null);

        edtEmail.setFocusable(false);

        edtEmail.setClickable(false);

        setEnabled(
                R.id.btnBarberEditProfileClearBirthDate,
                editable
                        && !selectedBirthDate.isEmpty()
        );

        setEnabled(
                R.id.btnBarberEditProfileSave,
                editable
                        && hasUnsavedChanges()
        );

        setEnabled(
                R.id.btnBarberEditProfileBack,
                available
                        && !processing
        );

        setEnabled(
                R.id.btnBarberEditProfileCancel,
                available
                        && !processing
        );

        setEnabled(
                R.id.btnBarberEditProfileRetry,
                available
                        && !isLoading
                        && !processing
        );

        setVisible(
                R.id.btnBarberEditProfileVerifySave,
                isProfileLoaded
                        && needsVerification
        );

        setEnabled(
                R.id.btnBarberEditProfileVerifySave,
                available
                        && isProfileLoaded
                        && needsVerification
                        && !isLoading
                        && !processing
                        && hasDraft(submittedDraft)
        );
    }

    private boolean canEditProfile() {
        return isActivityAvailable()
                && isProfileLoaded
                && originalUser != null
                && !isLoading
                && !isSaving
                && !isVerifying
                && !needsVerification;
    }

    private boolean canApplyResult(
            long expectedVersion
    ) {
        return isActivityAvailable()
                && expectedVersion == requestVersion
                && ensureBarberSession();
    }

    private boolean isValidUser(
            @Nullable User user
    ) {
        return user != null
                && screenSession != null
                && sameUuid(
                user.getUserId(),
                screenSession.getUserId()
        )
                && user.isBarber()
                && user.isActive()
                && !normalize(
                user.getFullName()
        ).isEmpty()
                && !normalize(
                user.getEmail()
        ).isEmpty();
    }

    private boolean isActivityAvailable() {
        return !isFinishing()
                && !isDestroyed()
                && !isRedirectingToLogin;
    }

    private boolean hasValidBarberSession() {
        if (sessionManager == null
                || screenSession == null) {
            return false;
        }

        SessionManager.SessionSnapshot currentSession =
                sessionManager.getSessionSnapshot();

        return currentSession != null
                && currentSession.isAuthenticated()
                && SessionManager.ROLE_BARBER.equals(
                currentSession.getUserRole()
        )
                && ReviewResponse.isValidUuid(
                currentSession.getUserId()
        )
                && sessionManager.isCurrentSession(
                screenSession
        );
    }

    private boolean ensureBarberSession() {
        if (!isActivityAvailable()) {
            return false;
        }

        if (hasValidBarberSession()) {
            return true;
        }

        requestVersion++;

        originalUser = null;

        pendingDraft = null;

        submittedDraft = null;

        isProfileLoaded = false;

        View content =
                findViewById(
                        R.id.scrollBarberEditProfileContent
                );

        if (content != null) {
            content.setVisibility(View.GONE);
        }

        if (sessionManager != null
                && sessionManager.hasAuthenticatedSession()) {

            finish();

        } else {

            openLogin();
        }

        return false;
    }

    private void openLogin() {
        if (!isActivityAvailable()) {
            return;
        }

        isRedirectingToLogin = true;

        requestVersion++;

        Intent intent =
                new Intent(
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

    private void hideKeyboard() {
        View focusedView =
                getCurrentFocus();

        if (focusedView == null) {
            return;
        }

        InputMethodManager inputMethodManager =
                (InputMethodManager) getSystemService(
                        Context.INPUT_METHOD_SERVICE
                );

        if (inputMethodManager != null) {

            inputMethodManager.hideSoftInputFromWindow(
                    focusedView.getWindowToken(),
                    0
            );
        }

        focusedView.clearFocus();
    }

    @NonNull
    private String getNameInitials(
            @Nullable String fullName
    ) {
        String normalized =
                normalize(fullName);

        if (normalized.isEmpty()) {
            return "B";
        }

        String[] parts =
                normalized.split("\\s+");

        String first =
                firstCharacter(parts[0]);

        if (parts.length == 1) {
            return first.toUpperCase(
                    VIETNAM_LOCALE
            );
        }

        String last =
                firstCharacter(
                        parts[parts.length - 1]
                );

        return (first + last)
                .toUpperCase(VIETNAM_LOCALE);
    }

    @NonNull
    private String firstCharacter(
            @NonNull String value
    ) {
        if (value.isEmpty()) {
            return "";
        }

        return new String(
                Character.toChars(
                        value.codePointAt(0)
                )
        );
    }

    private boolean sameUuid(
            @Nullable String firstId,
            @Nullable String secondId
    ) {
        return firstId != null
                && secondId != null
                && ReviewResponse.isValidUuid(firstId)
                && ReviewResponse.isValidUuid(secondId)
                && firstId.equalsIgnoreCase(secondId);
    }

    @NonNull
    private String getInputText(
            @NonNull TextInputEditText input
    ) {
        Editable value =
                input.getText();

        return value == null
                ? ""
                : value.toString();
    }

    @NonNull
    private String normalize(
            @Nullable String value
    ) {
        return value == null
                ? ""
                : value.trim();
    }

    @NonNull
    private String displayValue(
            @Nullable String value,
            @NonNull String fallback
    ) {
        String normalized =
                normalize(value);

        return normalized.isEmpty()
                ? fallback
                : normalized;
    }

    private void setText(
            int viewId,
            @Nullable String value
    ) {
        TextView textView =
                findViewById(viewId);

        textView.setText(value);
    }

    private void setVisible(
            int viewId,
            boolean visible
    ) {
        findViewById(viewId).setVisibility(
                visible
                        ? View.VISIBLE
                        : View.GONE
        );
    }

    private void setEnabled(
            int viewId,
            boolean enabled
    ) {
        findViewById(viewId).setEnabled(
                enabled
        );
    }
}