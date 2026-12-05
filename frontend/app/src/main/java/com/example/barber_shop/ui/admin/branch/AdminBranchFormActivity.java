
package com.example.barber_shop.ui.admin.branch;

import android.app.TimePickerDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.NestedScrollView;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.dto.response.BranchResponse;
import com.example.barber_shop.data.repository.AdminBranchRemoteRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.Arrays;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

public class AdminBranchFormActivity extends AppCompatActivity {

    public static final String EXTRA_BRANCH_ID =
            AdminBranchDetailActivity.EXTRA_BRANCH_ID;

    private static final String STATE_INPUT =
            "state_admin_branch_form_input";

    private static final String STATE_SAVING =
            "state_admin_branch_form_saving";

    private static final String STATE_SESSION =
            "state_admin_branch_form_session";

    private static final Pattern TIME_PATTERN =
            Pattern.compile(
                    "^(?:[01]\\d|2[0-3]):[0-5]\\d$"
            );

    private static final Pattern PHONE_PATTERN =
            Pattern.compile(
                    "^(?:0\\d{9,10}|\\+84\\d{9,10})$"
            );

    private static final int FIELD_NAME = 0;
    private static final int FIELD_ADDRESS = 1;
    private static final int FIELD_PHONE = 2;
    private static final int FIELD_OPENING = 3;
    private static final int FIELD_CLOSING = 4;
    private static final int FIELD_IMAGE = 5;
    private static final int FIELD_DESCRIPTION = 6;

    private MaterialToolbar toolbarAdminBranchForm;

    private NestedScrollView scrollAdminBranchFormContent;

    private TextView txtAdminBranchFormHeading;
    private TextView txtAdminBranchFormSubtitle;
    private TextView txtAdminBranchFormCurrentStatus;
    private TextView txtAdminBranchFormStorageNote;
    private TextView txtAdminBranchFormError;

    private TextInputLayout[] inputLayouts;
    private TextInputEditText[] inputFields;

    private View layoutAdminBranchFormEditStatus;
    private View layoutAdminBranchFormLoading;
    private View layoutAdminBranchFormError;
    private View layoutAdminBranchFormActions;
    private View cardAdminBranchFormHoursNote;

    private View btnAdminBranchFormRetry;

    private MaterialButton btnAdminBranchFormCancel;
    private MaterialButton btnAdminBranchFormSave;

    private ProgressBar progressAdminBranchFormSaving;

    private SessionManager sessionManager;

    @Nullable
    private BranchResponse currentBranch;

    @Nullable
    private String branchId;

    @Nullable
    private String[] pendingInput;

    private String[] originalInput = {
            "", "", "", "", "", "", ""
    };

    private boolean isEditMode;
    private boolean isFormReady;
    private boolean isSaving;
    private boolean isRedirectingToLogin;
    private boolean wasSavingBeforeRecreation;

    private int requestVersion;

    private enum FormState {
        LOADING,
        CONTENT,
        ERROR
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);

        if (!hasValidAdminSession()) {
            openLogin();
            return;
        }

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_admin_branch_form
        );

        setupWindowInsets();

        initViews();

        readFormMode();

        setupFormMode();

        setupListeners();

        setupBackPressed();

        restoreSavedInput(savedInstanceState);

        if (isEditMode) {

            loadBranchForEdit();

        } else {

            restorePendingInput();

            showFormState(FormState.CONTENT);

            showInterruptedSaveWarning();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (isFinishing()
                || isDestroyed()
                || isRedirectingToLogin) {

            return;
        }

        ensureAdminSession();
    }

    private void setupWindowInsets() {

        View root = findViewById(
                R.id.adminBranchFormRoot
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
                                    WindowInsetsCompat
                                            .Type.systemBars()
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

        toolbarAdminBranchForm = findViewById(
                R.id.toolbarAdminBranchForm
        );

        scrollAdminBranchFormContent = findViewById(
                R.id.scrollAdminBranchFormContent
        );

        txtAdminBranchFormHeading = findViewById(
                R.id.txtAdminBranchFormHeading
        );

        txtAdminBranchFormSubtitle = findViewById(
                R.id.txtAdminBranchFormSubtitle
        );

        txtAdminBranchFormCurrentStatus = findViewById(
                R.id.txtAdminBranchFormCurrentStatus
        );

        txtAdminBranchFormStorageNote = findViewById(
                R.id.txtAdminBranchFormStorageNote
        );

        txtAdminBranchFormError = findViewById(
                R.id.txtAdminBranchFormError
        );

        inputLayouts = new TextInputLayout[] {
                findViewById(R.id.tilAdminBranchFormName),
                findViewById(R.id.tilAdminBranchFormAddress),
                findViewById(R.id.tilAdminBranchFormPhone),
                findViewById(R.id.tilAdminBranchFormOpeningTime),
                findViewById(R.id.tilAdminBranchFormClosingTime),
                findViewById(R.id.tilAdminBranchFormImageUrl),
                findViewById(R.id.tilAdminBranchFormDescription)
        };

        inputFields = new TextInputEditText[] {
                findViewById(R.id.edtAdminBranchFormName),
                findViewById(R.id.edtAdminBranchFormAddress),
                findViewById(R.id.edtAdminBranchFormPhone),
                findViewById(R.id.edtAdminBranchFormOpeningTime),
                findViewById(R.id.edtAdminBranchFormClosingTime),
                findViewById(R.id.edtAdminBranchFormImageUrl),
                findViewById(R.id.edtAdminBranchFormDescription)
        };

        for (TextInputEditText field : inputFields) {
            field.setSaveEnabled(false);
        }

        layoutAdminBranchFormEditStatus = findViewById(
                R.id.layoutAdminBranchFormEditStatus
        );

        layoutAdminBranchFormLoading = findViewById(
                R.id.layoutAdminBranchFormLoading
        );

        layoutAdminBranchFormError = findViewById(
                R.id.layoutAdminBranchFormError
        );

        layoutAdminBranchFormActions = findViewById(
                R.id.layoutAdminBranchFormActions
        );

        cardAdminBranchFormHoursNote = findViewById(
                R.id.cardAdminBranchFormHoursNote
        );

        btnAdminBranchFormRetry = findViewById(
                R.id.btnAdminBranchFormRetry
        );

        btnAdminBranchFormCancel = findViewById(
                R.id.btnAdminBranchFormCancel
        );

        btnAdminBranchFormSave = findViewById(
                R.id.btnAdminBranchFormSave
        );

        progressAdminBranchFormSaving = findViewById(
                R.id.progressAdminBranchFormSaving
        );
    }

    private void readFormMode() {

        Intent intent = getIntent();

        isEditMode = intent != null
                && intent.hasExtra(EXTRA_BRANCH_ID);

        if (!isEditMode) {

            branchId = null;

            return;
        }

        String receivedId =
                intent.getStringExtra(EXTRA_BRANCH_ID);

        branchId = safeText(receivedId);
    }

    private void setupFormMode() {

        if (isEditMode) {

            toolbarAdminBranchForm.setTitle(
                    "Chỉnh sửa chi nhánh"
            );

            txtAdminBranchFormHeading.setText(
                    "Chỉnh sửa chi nhánh"
            );

            txtAdminBranchFormSubtitle.setText(
                    "Cập nhật thông tin chi nhánh trong hệ thống."
            );

            txtAdminBranchFormStorageNote.setText(
                    "Mã chi nhánh không thể thay đổi. "
                            + "Trạng thái hoạt động được quản lý "
                            + "tại màn hình chi tiết chi nhánh."
            );

            layoutAdminBranchFormEditStatus.setVisibility(
                    View.VISIBLE
            );

            cardAdminBranchFormHoursNote.setVisibility(
                    View.VISIBLE
            );

            btnAdminBranchFormSave.setText(
                    "Lưu thay đổi"
            );

        } else {

            toolbarAdminBranchForm.setTitle(
                    "Thêm chi nhánh"
            );

            txtAdminBranchFormHeading.setText(
                    "Thêm chi nhánh mới"
            );

            txtAdminBranchFormSubtitle.setText(
                    "Nhập thông tin để tạo một cơ sở "
                            + "salon mới trong hệ thống."
            );

            txtAdminBranchFormStorageNote.setText(
                    "Mã chi nhánh được hệ thống tự động tạo. "
                            + "Thông tin sẽ được gửi đến máy chủ "
                            + "khi bạn lưu."
            );

            layoutAdminBranchFormEditStatus.setVisibility(
                    View.GONE
            );

            cardAdminBranchFormHoursNote.setVisibility(
                    View.GONE
            );

            btnAdminBranchFormSave.setText(
                    "Thêm chi nhánh"
            );
        }

        findViewById(
                R.id.layoutAdminBranchFormCreateStatus
        ).setVisibility(View.GONE);
    }

    private void setupListeners() {

        toolbarAdminBranchForm
                .setNavigationOnClickListener(
                        view -> requestExit()
                );

        btnAdminBranchFormCancel.setOnClickListener(
                view -> requestExit()
        );

        btnAdminBranchFormSave.setOnClickListener(
                view -> validateAndSave()
        );

        btnAdminBranchFormRetry.setOnClickListener(
                view -> {

                    if (isEditMode && !isSaving) {
                        loadBranchForEdit();
                    }
                }
        );

        setupTimeField(FIELD_OPENING);

        setupTimeField(FIELD_CLOSING);
    }

    private void setupBackPressed() {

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

    private void setupTimeField(int fieldIndex) {

        TextInputEditText field =
                inputFields[fieldIndex];

        field.setKeyListener(null);

        field.setCursorVisible(false);

        field.setShowSoftInputOnFocus(false);

        field.setFocusable(true);

        field.setClickable(true);

        field.setOnClickListener(
                view -> showTimePicker(fieldIndex)
        );
    }

    private void showTimePicker(int fieldIndex) {

        if (!isFormReady
                || isSaving
                || !ensureAdminSession()) {

            return;
        }

        String currentValue =
                getInputText(fieldIndex);

        int defaultHour =
                fieldIndex == FIELD_OPENING ? 8 : 21;

        int defaultMinute = 0;

        if (TIME_PATTERN.matcher(currentValue).matches()) {

            defaultHour = Integer.parseInt(
                    currentValue.substring(0, 2)
            );

            defaultMinute = Integer.parseInt(
                    currentValue.substring(3, 5)
            );
        }

        TimePickerDialog dialog =
                new TimePickerDialog(
                        this,
                        (view, hourOfDay, minute) -> {

                            String selectedTime =
                                    String.format(
                                            Locale.US,
                                            "%02d:%02d",
                                            hourOfDay,
                                            minute
                                    );

                            inputFields[fieldIndex]
                                    .setText(selectedTime);

                            inputLayouts[FIELD_OPENING]
                                    .setError(null);

                            inputLayouts[FIELD_CLOSING]
                                    .setError(null);

                            String openingTime =
                                    getInputText(FIELD_OPENING);

                            String closingTime =
                                    getInputText(FIELD_CLOSING);

                            if (isValidTime(openingTime)
                                    && isValidTime(closingTime)
                                    && openingTime.compareTo(
                                    closingTime
                            ) >= 0) {

                                inputLayouts[FIELD_CLOSING]
                                        .setError(
                                                "Giờ đóng cửa phải lớn hơn giờ mở cửa."
                                        );
                            }
                        },
                        defaultHour,
                        defaultMinute,
                        true
                );

        dialog.setTitle(
                fieldIndex == FIELD_OPENING
                        ? "Chọn giờ mở cửa"
                        : "Chọn giờ đóng cửa"
        );

        dialog.show();
    }

    private void loadBranchForEdit() {

        if (!ensureAdminSession()
                || isSaving) {

            return;
        }

        if (safeText(branchId).isEmpty()) {

            showFormError(
                    "Không tìm thấy mã chi nhánh cần chỉnh sửa."
            );

            return;
        }

        int version =
                ++requestVersion;

        SessionManager.SessionSnapshot snapshot =
                sessionManager.getSessionSnapshot();

        currentBranch = null;

        showFormState(FormState.LOADING);

        AdminBranchRemoteRepository.getBranchById(
                this,
                branchId,
                new AdminBranchRemoteRepository
                        .ResultCallback<BranchResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull BranchResponse branch
                    ) {
                        if (!canHandleResult(
                                version,
                                snapshot
                        )) {

                            return;
                        }

                        if (!branchId.equalsIgnoreCase(
                                branch.getId()
                        )) {

                            showFormError(
                                    "Dữ liệu chi nhánh trả về không chính xác."
                            );

                            return;
                        }

                        currentBranch = branch;

                        bindBranchForEdit(branch);

                        restorePendingInput();

                        showFormState(
                                FormState.CONTENT
                        );

                        showInterruptedSaveWarning();
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canHandleResult(
                                version,
                                snapshot
                        )) {

                            return;
                        }

                        showFormError(message);
                    }
                }
        );
    }

    private void bindBranchForEdit(
            @NonNull BranchResponse branch
    ) {
        originalInput = new String[] {
                safeText(branch.getName()),
                safeText(branch.getAddress()),
                safeText(branch.getPhoneNumber()),
                safeText(branch.getOpeningTime()),
                safeText(branch.getClosingTime()),
                safeText(branch.getImageUrl()),
                safeText(branch.getDescription())
        };

        setInputValues(originalInput);

        bindCurrentStatus(
                branch.getStatus()
        );
    }

    private void bindCurrentStatus(
            @Nullable String status
    ) {
        String label;

        int color;

        if (AdminBranchRemoteRepository
                .STATUS_ACTIVE.equals(status)) {

            label = "Đang hoạt động";

            color = R.color.status_completed;

        } else if (AdminBranchRemoteRepository
                .STATUS_INACTIVE.equals(status)) {

            label = "Ngừng hoạt động";

            color = R.color.status_cancelled;

        } else {

            label = "Chưa xác định";

            color = R.color.text_secondary;
        }

        txtAdminBranchFormCurrentStatus.setText(
                label
        );

        txtAdminBranchFormCurrentStatus.setTextColor(
                ContextCompat.getColor(
                        this,
                        color
                )
        );
    }

    private void showFormState(
            @NonNull FormState state
    ) {
        isFormReady =
                state == FormState.CONTENT;

        scrollAdminBranchFormContent.setVisibility(
                isFormReady
                        ? View.VISIBLE
                        : View.GONE
        );

        layoutAdminBranchFormLoading.setVisibility(
                state == FormState.LOADING
                        ? View.VISIBLE
                        : View.GONE
        );

        layoutAdminBranchFormError.setVisibility(
                state == FormState.ERROR
                        ? View.VISIBLE
                        : View.GONE
        );

        layoutAdminBranchFormActions.setVisibility(
                isFormReady
                        ? View.VISIBLE
                        : View.GONE
        );

        btnAdminBranchFormRetry.setEnabled(
                state != FormState.LOADING
        );

        setSaving(isSaving);
    }

    private void showFormError(
            @Nullable String message
    ) {
        currentBranch = null;

        String errorMessage =
                safeText(message);

        if (errorMessage.isEmpty()) {

            errorMessage =
                    "Không thể tải thông tin chi nhánh. "
                            + "Vui lòng thử lại.";
        }

        txtAdminBranchFormError.setText(
                errorMessage
        );

        showFormState(
                FormState.ERROR
        );
    }

    private void validateAndSave() {

        if (!ensureAdminSession()
                || !isFormReady
                || isSaving) {

            return;
        }

        clearInputErrors();

        String[] values =
                getInputValues();

        if (!validateInput(values)) {

            return;
        }

        if (isEditMode) {

            if (currentBranch == null
                    || safeText(branchId).isEmpty()) {

                showFormError(
                        "Không tìm thấy thông tin chi nhánh cần cập nhật."
                );

                return;
            }

            if (Arrays.equals(
                    originalInput,
                    values
            )) {

                Toast.makeText(
                        this,
                        "Bạn chưa thay đổi thông tin chi nhánh.",
                        Toast.LENGTH_SHORT
                ).show();

                return;
            }
        }

        saveBranch(values);
    }

    private boolean validateInput(
            @NonNull String[] values
    ) {
        String name =
                values[FIELD_NAME];

        String address =
                values[FIELD_ADDRESS];

        String phone =
                values[FIELD_PHONE];

        String openingTime =
                values[FIELD_OPENING];

        String closingTime =
                values[FIELD_CLOSING];

        String imageUrl =
                values[FIELD_IMAGE];

        String description =
                values[FIELD_DESCRIPTION];

        boolean valid = true;

        for (int i = 0; i < values.length; i++) {

            if (values[i].indexOf('\u0000') >= 0) {

                inputLayouts[i].setError(
                        "Thông tin chứa ký tự không hợp lệ."
                );

                valid = false;
            }
        }

        if (name.length() < 2
                || name.length() > 120) {

            inputLayouts[FIELD_NAME].setError(
                    "Tên chi nhánh phải từ 2 đến 120 ký tự."
            );

            valid = false;
        }

        if (address.length() < 5
                || address.length() > 500) {

            inputLayouts[FIELD_ADDRESS].setError(
                    "Địa chỉ phải từ 5 đến 500 ký tự."
            );

            valid = false;
        }

        if (!phone.isEmpty()
                && !PHONE_PATTERN.matcher(phone).matches()) {

            inputLayouts[FIELD_PHONE].setError(
                    "Số điện thoại không đúng định dạng."
            );

            valid = false;
        }

        boolean validOpeningTime =
                isValidTime(openingTime);

        boolean validClosingTime =
                isValidTime(closingTime);

        if (!validOpeningTime) {

            inputLayouts[FIELD_OPENING].setError(
                    "Vui lòng chọn giờ mở cửa."
            );

            valid = false;
        }

        if (!validClosingTime) {

            inputLayouts[FIELD_CLOSING].setError(
                    "Vui lòng chọn giờ đóng cửa."
            );

            valid = false;
        }

        if (validOpeningTime
                && validClosingTime
                && openingTime.compareTo(closingTime) >= 0) {

            inputLayouts[FIELD_CLOSING].setError(
                    "Giờ đóng cửa phải lớn hơn giờ mở cửa."
            );

            valid = false;
        }

        if (!imageUrl.isEmpty()
                && (
                imageUrl.length() > 2048
                        || !isValidImageUrl(imageUrl)
        )) {

            inputLayouts[FIELD_IMAGE].setError(
                    "URL hình ảnh phải là HTTP hoặc HTTPS hợp lệ."
            );

            valid = false;
        }

        if (description.length() > 1000) {

            inputLayouts[FIELD_DESCRIPTION].setError(
                    "Mô tả không được vượt quá 1000 ký tự."
            );

            valid = false;
        }

        if (!valid) {

            focusFirstInvalidField();
        }

        return valid;
    }

    private void focusFirstInvalidField() {

        for (int i = 0; i < inputLayouts.length; i++) {

            if (inputLayouts[i].getError() != null) {

                inputFields[i].requestFocus();

                break;
            }
        }
    }

    private void clearInputErrors() {

        for (TextInputLayout layout : inputLayouts) {

            layout.setError(null);
        }
    }

    private boolean isValidTime(
            @NonNull String time
    ) {
        return TIME_PATTERN
                .matcher(time)
                .matches();
    }

    private boolean isValidImageUrl(
            @NonNull String value
    ) {
        try {

            Uri uri = Uri.parse(value);

            String scheme = uri.getScheme();

            String host = uri.getHost();

            return (
                    "http".equalsIgnoreCase(scheme)
                            || "https".equalsIgnoreCase(scheme)
            )
                    && host != null
                    && !host.trim().isEmpty()
                    && !value.matches(".*\\s.*");

        } catch (RuntimeException exception) {

            return false;
        }
    }

    private void saveBranch(
            @NonNull String[] values
    ) {
        if (!ensureAdminSession()
                || isSaving
                || !isFormReady) {

            return;
        }

        int version =
                ++requestVersion;

        SessionManager.SessionSnapshot snapshot =
                sessionManager.getSessionSnapshot();

        setSaving(true);

        AdminBranchRemoteRepository
                .ResultCallback<BranchResponse> callback =
                new AdminBranchRemoteRepository
                        .ResultCallback<BranchResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull BranchResponse branch
                    ) {
                        if (!canHandleResult(
                                version,
                                snapshot
                        )) {

                            return;
                        }

                        setSaving(false);

                        String savedId =
                                safeText(branch.getId());

                        if (savedId.isEmpty()
                                || (
                                isEditMode
                                        && !savedId.equalsIgnoreCase(
                                        branchId
                                )
                        )) {

                            showSaveError(
                                    "Không thể xác nhận chi nhánh "
                                            + "đã được lưu chính xác. "
                                            + "Vui lòng kiểm tra lại danh sách "
                                            + "trước khi gửi yêu cầu khác."
                            );

                            return;
                        }

                        handleSaveSuccess(branch);
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canHandleResult(
                                version,
                                snapshot
                        )) {

                            return;
                        }

                        setSaving(false);

                        showSaveError(message);
                    }
                };

        if (isEditMode) {

            AdminBranchRemoteRepository.updateBranch(
                    this,
                    branchId,
                    values[FIELD_NAME],
                    values[FIELD_ADDRESS],
                    values[FIELD_PHONE],
                    values[FIELD_OPENING],
                    values[FIELD_CLOSING],
                    values[FIELD_IMAGE],
                    values[FIELD_DESCRIPTION],
                    callback
            );

        } else {

            AdminBranchRemoteRepository.createBranch(
                    this,
                    values[FIELD_NAME],
                    values[FIELD_ADDRESS],
                    values[FIELD_PHONE],
                    values[FIELD_OPENING],
                    values[FIELD_CLOSING],
                    values[FIELD_IMAGE],
                    values[FIELD_DESCRIPTION],
                    callback
            );
        }
    }

    private void handleSaveSuccess(
            @NonNull BranchResponse branch
    ) {
        currentBranch = branch;

        originalInput =
                getInputValues();

        Toast.makeText(
                this,
                isEditMode
                        ? "Đã cập nhật chi nhánh thành công."
                        : "Đã thêm chi nhánh thành công.",
                Toast.LENGTH_SHORT
        ).show();

        Intent resultIntent =
                new Intent();

        resultIntent.putExtra(
                EXTRA_BRANCH_ID,
                branch.getId()
        );

        setResult(
                RESULT_OK,
                resultIntent
        );

        finish();
    }

    private void showSaveError(
            @Nullable String message
    ) {
        String errorMessage =
                safeText(message);

        if (errorMessage.isEmpty()) {

            errorMessage =
                    "Không thể xác nhận kết quả lưu chi nhánh.";
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle(
                        "Không thể xác nhận lưu chi nhánh"
                )
                .setMessage(
                        errorMessage
                                + "\n\n"
                                + "Thông tin bạn đã nhập vẫn được giữ lại. "
                                + "Nếu kết nối bị gián đoạn khi lưu, "
                                + "hãy kiểm tra dữ liệu hiện tại trước khi thử lại."
                )
                .setPositiveButton(
                        "Đóng",
                        (dialog, which) -> dialog.dismiss()
                )
                .show();
    }

    private void setSaving(boolean saving) {

        isSaving = saving;

        progressAdminBranchFormSaving.setVisibility(
                saving
                        ? View.VISIBLE
                        : View.GONE
        );

        boolean canEdit =
                isFormReady && !saving;

        btnAdminBranchFormSave.setEnabled(
                canEdit
        );

        btnAdminBranchFormCancel.setEnabled(
                !saving
        );

        btnAdminBranchFormSave.setText(
                saving
                        ? "Đang lưu..."
                        : isEditMode
                          ? "Lưu thay đổi"
                          : "Thêm chi nhánh"
        );

        for (TextInputEditText field : inputFields) {

            field.setEnabled(
                    canEdit
            );
        }

        for (TextInputLayout layout : inputLayouts) {

            layout.setEnabled(
                    canEdit
            );
        }
    }

    private void requestExit() {

        if (isSaving) {

            Toast.makeText(
                    this,
                    "Đang gửi yêu cầu lưu chi nhánh.",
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
                        "Bỏ thay đổi?"
                )
                .setMessage(
                        "Thông tin bạn đã nhập chưa được lưu. "
                                + "Bạn có muốn rời khỏi màn hình không?"
                )
                .setNegativeButton(
                        "Tiếp tục chỉnh sửa",
                        (dialog, which) -> dialog.dismiss()
                )
                .setPositiveButton(
                        "Rời trang",
                        (dialog, which) -> finish()
                )
                .show();
    }

    private boolean hasUnsavedChanges() {

        if (!isFormReady) {

            return pendingInput != null
                    && !Arrays.equals(
                    originalInput,
                    pendingInput
            );
        }

        return !Arrays.equals(
                originalInput,
                getInputValues()
        );
    }

    @NonNull
    private String getInputText(
            int fieldIndex
    ) {
        TextInputEditText field =
                inputFields[fieldIndex];

        if (field.getText() == null) {

            return "";
        }

        return field.getText()
                .toString()
                .trim();
    }

    @NonNull
    private String[] getInputValues() {

        String[] values =
                new String[inputFields.length];

        for (int i = 0; i < inputFields.length; i++) {

            values[i] =
                    getInputText(i);
        }

        return values;
    }

    private void setInputValues(
            @NonNull String[] values
    ) {
        if (values.length
                != inputFields.length) {

            return;
        }

        for (int i = 0; i < inputFields.length; i++) {

            inputFields[i].setText(
                    safeText(values[i])
            );
        }
    }

    private void restoreSavedInput(
            @Nullable Bundle savedInstanceState
    ) {
        if (savedInstanceState == null) {

            return;
        }

        SessionManager.SessionSnapshot snapshot =
                sessionManager.getSessionSnapshot();

        if (snapshot == null
                || !Objects.equals(
                snapshot.getGeneration(),
                savedInstanceState.getString(STATE_SESSION)
        )) {

            return;
        }

        pendingInput =
                savedInstanceState.getStringArray(
                        STATE_INPUT
                );

        wasSavingBeforeRecreation =
                savedInstanceState.getBoolean(
                        STATE_SAVING,
                        false
                );
    }

    private void restorePendingInput() {

        if (pendingInput == null) {

            return;
        }

        setInputValues(
                pendingInput
        );

        pendingInput = null;
    }

    private void showInterruptedSaveWarning() {

        if (!wasSavingBeforeRecreation
                || isFinishing()
                || isDestroyed()) {

            return;
        }

        wasSavingBeforeRecreation = false;

        new MaterialAlertDialogBuilder(this)
                .setTitle(
                        "Chưa xác nhận kết quả lưu"
                )
                .setMessage(
                        "Màn hình đã được khởi tạo lại trong lúc "
                                + "gửi yêu cầu lưu. "
                                + "Yêu cầu trước đó có thể đã được máy chủ xử lý. "
                                + "Hãy kiểm tra danh sách chi nhánh "
                                + "trước khi lưu lại để tránh tạo trùng dữ liệu."
                )
                .setNegativeButton(
                        "Tiếp tục chỉnh sửa",
                        (dialog, which) -> dialog.dismiss()
                )
                .setPositiveButton(
                        "Quay lại kiểm tra",
                        (dialog, which) -> finish()
                )
                .show();
    }

    @NonNull
    private String safeText(
            @Nullable String value
    ) {
        return value == null
                ? ""
                : value.trim();
    }

    private boolean canHandleResult(
            int version,
            @Nullable SessionManager.SessionSnapshot snapshot
    ) {
        if (isFinishing()
                || isDestroyed()
                || isRedirectingToLogin
                || version != requestVersion) {

            return false;
        }

        if (!ensureAdminSession()) {

            return false;
        }

        if (snapshot == null
                || !sessionManager.isCurrentSession(
                snapshot
        )) {

            finish();

            return false;
        }

        return true;
    }

    private boolean hasValidAdminSession() {

        return sessionManager != null
                && sessionManager.isAdmin()
                && sessionManager.hasAuthenticatedSession()
                && !safeText(
                sessionManager.getUserId()
        ).isEmpty();
    }

    private boolean ensureAdminSession() {

        if (hasValidAdminSession()) {

            return true;
        }

        openLogin();

        return false;
    }

    private void openLogin() {

        if (isRedirectingToLogin) {

            return;
        }

        isRedirectingToLogin = true;

        ++requestVersion;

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

    @Override
    protected void onSaveInstanceState(
            @NonNull Bundle outState
    ) {
        super.onSaveInstanceState(outState);

        if (sessionManager == null
                || !hasValidAdminSession()) {

            return;
        }

        SessionManager.SessionSnapshot snapshot =
                sessionManager.getSessionSnapshot();

        if (snapshot == null) {

            return;
        }

        outState.putString(
                STATE_SESSION,
                snapshot.getGeneration()
        );

        if (isFormReady
                && inputFields != null) {

            outState.putStringArray(
                    STATE_INPUT,
                    getInputValues()
            );

        } else if (pendingInput != null) {

            outState.putStringArray(
                    STATE_INPUT,
                    pendingInput
            );
        }

        outState.putBoolean(
                STATE_SAVING,
                isSaving || wasSavingBeforeRecreation
        );
    }

    @Override
    protected void onDestroy() {

        ++requestVersion;

        super.onDestroy();
    }
}
