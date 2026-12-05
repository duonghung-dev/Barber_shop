package com.example.barber_shop.ui.admin.promotion;

import android.app.Application;
import android.app.DatePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModelProvider;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.dto.response.PromotionResponse;
import com.example.barber_shop.data.repository.AdminPromotionRemoteRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.gson.Gson;

import java.util.Arrays;
import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

public final class AdminPromotionFormActivity
        extends AppCompatActivity {

    public static final String EXTRA_PROMOTION_ID =
            AdminPromotionListActivity.EXTRA_PROMOTION_ID;

    public static final String EXTRA_MODE =
            AdminPromotionListActivity.EXTRA_MODE;

    public static final String MODE_CREATE =
            AdminPromotionListActivity.MODE_CREATE;

    public static final String MODE_EDIT =
            AdminPromotionListActivity.MODE_EDIT;

    private static final String STATE_SESSION = "promotion_form_session";
    private static final String STATE_MODE = "promotion_form_mode";
    private static final String STATE_ID = "promotion_form_id";
    private static final String STATE_DRAFT = "promotion_form_draft";
    private static final String STATE_BASELINE = "promotion_form_baseline";
    private static final String STATE_PENDING = "promotion_form_pending";
    private static final String STATE_SENT_REQUEST = "promotion_form_sent_request";

    private static final String NAME =
            AdminPromotionRemoteRepository.FIELD_NAME;

    private static final String DESCRIPTION =
            AdminPromotionRemoteRepository.FIELD_DESCRIPTION;

    private static final String DISCOUNT =
            AdminPromotionRemoteRepository.FIELD_DISCOUNT_PERCENT;

    private static final String START_DATE =
            AdminPromotionRemoteRepository.FIELD_START_DATE;

    private static final String END_DATE =
            AdminPromotionRemoteRepository.FIELD_END_DATE;

    private static final int INDEX_NAME = 0;
    private static final int INDEX_DESCRIPTION = 1;
    private static final int INDEX_DISCOUNT = 2;
    private static final int INDEX_START_DATE = 3;
    private static final int INDEX_END_DATE = 4;

    private static final String[] EDITABLE_FIELDS = {
            NAME,
            DESCRIPTION,
            DISCOUNT,
            START_DATE,
            END_DATE
    };

    private SessionManager sessionManager;
    private SessionManager.SessionSnapshot screenSession;

    private FormViewModel model;

    private MaterialToolbar toolbar;

    private TextInputLayout tilName;
    private TextInputLayout tilDescription;
    private TextInputLayout tilDiscount;

    private TextInputEditText edtName;
    private TextInputEditText edtDescription;
    private TextInputEditText edtDiscount;

    private boolean initialized = false;
    private boolean bindingForm = false;
    private boolean redirectingToLogin = false;
    private boolean resultDelivered = false;

    @Nullable
    private AlertDialog activeDialog;

    @Nullable
    private DatePickerDialog activeDatePicker;

    private enum Operation {
        IDLE,
        LOADING,
        CHECKING,
        SAVING,
        VERIFYING
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);
        screenSession = sessionManager.getSessionSnapshot();

        if (!ensureAdminSession()) {
            return;
        }

        Intent intent = getIntent();

        String mode = intent == null
                ? null
                : intent.getStringExtra(EXTRA_MODE);

        String promotionId = intent == null
                ? null
                : intent.getStringExtra(EXTRA_PROMOTION_ID);

        if (AdminPromotionRemoteRepository.isValidUuid(promotionId)) {
            promotionId = AdminPromotionRemoteRepository
                    .normalizeId(promotionId);
        }

        if (savedInstanceState != null
                && savedInstanceState.containsKey(STATE_SESSION)
                && !Objects.equals(
                screenSession.getGeneration(),
                savedInstanceState.getString(STATE_SESSION)
        )) {
            finish();
            return;
        }

        EdgeToEdge.enable(this);

        setContentView(R.layout.activity_admin_promotion_form);

        setupWindowInsets();
        initViews();
        setupListeners();
        setupBackHandler();

        model = new ViewModelProvider(this)
                .get(FormViewModel.class);

        if (!model.initialize(
                screenSession,
                mode,
                promotionId,
                savedInstanceState
        )) {
            finish();
            return;
        }

        initialized = true;

        model.changes.observe(this, version -> {
            if (isActivityActive() && ensureAdminSession()) {
                render();
            }
        });

        model.start();
        render();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (initialized && ensureAdminSession()) {
            render();
        }
    }

    private void setupWindowInsets() {
        View root = view(R.id.adminPromotionFormRoot);

        int left = root.getPaddingLeft();
        int top = root.getPaddingTop();
        int right = root.getPaddingRight();
        int bottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (v, windowInsets) -> {

                    Insets bars = windowInsets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
                    );

                    Insets ime = windowInsets.getInsets(
                            WindowInsetsCompat.Type.ime()
                    );

                    v.setPadding(
                            left + bars.left,
                            top + bars.top,
                            right + bars.right,
                            bottom + Math.max(bars.bottom, ime.bottom)
                    );

                    return windowInsets;
                }
        );

        ViewCompat.requestApplyInsets(root);
    }

    private void initViews() {
        toolbar = findViewById(
                R.id.toolbarAdminPromotionForm
        );

        tilName = findViewById(
                R.id.tilAdminPromotionFormName
        );

        tilDescription = findViewById(
                R.id.tilAdminPromotionFormDescription
        );

        tilDiscount = findViewById(
                R.id.tilAdminPromotionFormDiscountPercent
        );

        edtName = findViewById(
                R.id.edtAdminPromotionFormName
        );

        edtDescription = findViewById(
                R.id.edtAdminPromotionFormDescription
        );

        edtDiscount = findViewById(
                R.id.edtAdminPromotionFormDiscountPercent
        );

        edtName.setSaveEnabled(false);
        edtDescription.setSaveEnabled(false);
        edtDiscount.setSaveEnabled(false);

        tilName.setSaveEnabled(false);
        tilDescription.setSaveEnabled(false);
        tilDiscount.setSaveEnabled(false);
    }

    private void setupListeners() {
        toolbar.setNavigationOnClickListener(
                v -> attemptToLeave()
        );

        view(R.id.btnAdminPromotionFormBack)
                .setOnClickListener(v -> attemptToLeave());

        view(R.id.btnAdminPromotionFormCancel)
                .setOnClickListener(v -> attemptToLeave());

        view(R.id.btnAdminPromotionFormSave)
                .setOnClickListener(v -> confirmSave());

        view(R.id.btnAdminPromotionFormRetry)
                .setOnClickListener(v -> reloadData());

        view(R.id.btnAdminPromotionFormReload)
                .setOnClickListener(v -> reloadData());

        view(R.id.btnAdminPromotionFormStartDate)
                .setOnClickListener(v -> showDatePicker(true));

        view(R.id.btnAdminPromotionFormEndDate)
                .setOnClickListener(v -> showDatePicker(false));

        attachTextWatcher(
                edtName,
                INDEX_NAME,
                tilName
        );

        attachTextWatcher(
                edtDescription,
                INDEX_DESCRIPTION,
                tilDescription
        );

        attachTextWatcher(
                edtDiscount,
                INDEX_DISCOUNT,
                tilDiscount
        );
    }

    private void attachTextWatcher(
            @NonNull TextInputEditText editText,
            int fieldIndex,
            @NonNull TextInputLayout inputLayout
    ) {
        editText.addTextChangedListener(
                new TextWatcher() {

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
                    }

                    @Override
                    public void afterTextChanged(Editable editable) {
                        if (!initialized
                                || bindingForm
                                || model == null
                                || !model.canEditField(fieldIndex)) {
                            return;
                        }

                        model.draft[fieldIndex] =
                                editable == null
                                        ? ""
                                        : editable.toString();

                        model.submitError = null;

                        inputLayout.setError(null);

                        bindSubmitError();
                        bindPreview();
                        updateControls();
                    }
                }
        );
    }

    private void setupBackHandler() {
        getOnBackPressedDispatcher().addCallback(
                this,
                new OnBackPressedCallback(true) {

                    @Override
                    public void handleOnBackPressed() {
                        attemptToLeave();
                    }
                }
        );
    }

    private void render() {
        if (!initialized || !isActivityActive()) {
            return;
        }

        if (model.savedPromotion != null) {
            deliverSuccess(model.savedPromotion);
            return;
        }

        boolean hasForm = model.hasForm();

        boolean showLoading =
                !hasForm && model.isBusy();

        boolean showError =
                !hasForm && !model.isBusy();

        visible(
                R.id.scrollAdminPromotionFormContent,
                hasForm
        );

        visible(
                R.id.layoutAdminPromotionFormActions,
                hasForm
        );

        visible(
                R.id.layoutAdminPromotionFormLoading,
                showLoading
        );

        visible(
                R.id.layoutAdminPromotionFormError,
                showError
        );

        if (showError) {
            text(R.id.txtAdminPromotionFormErrorTitle)
                    .setText(
                            model.validMode()
                                    ? "Không thể tải thông tin"
                                    : "Thông tin mở màn hình không hợp lệ"
                    );

            text(R.id.txtAdminPromotionFormErrorMessage)
                    .setText(
                            displayText(
                                    model.loadError,
                                    "Không thể chuẩn bị dữ liệu khuyến mãi."
                            )
                    );

            visible(
                    R.id.btnAdminPromotionFormRetry,
                    model.validMode()
            );
        }

        if (hasForm) {
            bindMode();
            bindDraft();
            bindMetadata();
            bindPreview();
            bindWarning();
            bindSubmitError();
        }

        updateControls();
    }

    private void bindMode() {
        boolean editMode = model.isEditMode();

        PromotionResponse promotion = model.baseline;

        boolean systemPromotion =
                promotion != null && promotion.isSystem();

        boolean seasonal =
                !editMode
                        || (promotion != null
                        && promotion.isSeasonalPromotion());

        toolbar.setTitle(
                editMode
                        ? "Chỉnh sửa khuyến mãi"
                        : "Thêm khuyến mãi"
        );

        text(R.id.txtAdminPromotionFormHeading)
                .setText(
                        editMode
                                ? "Chỉnh sửa khuyến mãi"
                                : "Thêm khuyến mãi mới"
                );

        text(R.id.txtAdminPromotionFormSubtitle)
                .setText(
                        editMode
                                ? "Cập nhật thông tin chương trình ưu đãi."
                                : "Tạo chương trình ưu đãi theo mùa "
                                  + "cho khách hàng của Salon."
                );

        text(R.id.txtAdminPromotionFormType)
                .setText(
                        editMode && promotion != null
                                ? AdminPromotionRemoteRepository
                                .getPromotionTypeLabel(
                                        promotion.getPromotionType()
                                )
                                : "Ưu đãi theo mùa"
                );

        text(R.id.txtAdminPromotionFormTypeNote)
                .setText(
                        editMode
                                ? "Không thể thay đổi loại khuyến mãi."
                                : "Admin chỉ được tạo mới "
                                  + "khuyến mãi theo mùa."
                );

        visible(
                R.id.cardAdminPromotionFormSystemNotice,
                systemPromotion
        );

        visible(
                R.id.layoutAdminPromotionFormDateSection,
                seasonal
        );

        visible(
                R.id.cardAdminPromotionFormCondition,
                !seasonal
        );

        visible(
                R.id.cardAdminPromotionFormMetadata,
                editMode
        );

        visible(
                R.id.cardAdminPromotionFormCreateNotice,
                !editMode
        );

        if (!seasonal && promotion != null) {
            text(R.id.txtAdminPromotionFormCondition)
                    .setText(
                            AdminPromotionAdapter.getPeriodText(
                                    promotion
                            )
                    );
        }

        tilDiscount.setHelperText(
                systemPromotion
                        ? "Mức giảm giá được bảo vệ bởi hệ thống."
                        : "Nhập số nguyên từ 1 đến 100."
        );
    }

    private void bindDraft() {
        bindingForm = true;

        setInputText(
                edtName,
                model.draft[INDEX_NAME]
        );

        setInputText(
                edtDescription,
                model.draft[INDEX_DESCRIPTION]
        );

        setInputText(
                edtDiscount,
                model.draft[INDEX_DISCOUNT]
        );

        String startDate = model.draft[INDEX_START_DATE];
        String endDate = model.draft[INDEX_END_DATE];

        text(R.id.btnAdminPromotionFormStartDate)
                .setText(
                        AdminPromotionRemoteRepository.isValidDate(startDate)
                                ? AdminPromotionAdapter.formatDate(startDate)
                                : "Chọn ngày bắt đầu"
                );

        text(R.id.btnAdminPromotionFormEndDate)
                .setText(
                        AdminPromotionRemoteRepository.isValidDate(endDate)
                                ? AdminPromotionAdapter.formatDate(endDate)
                                : "Chọn ngày kết thúc"
                );

        bindingForm = false;
    }

    private void setInputText(
            @NonNull TextInputEditText editText,
            @NonNull String value
    ) {
        String current = editText.getText() == null
                ? ""
                : editText.getText().toString();

        if (!current.equals(value)) {
            editText.setText(value);
            editText.setSelection(editText.length());
        }
    }

    private void bindMetadata() {
        PromotionResponse promotion = model.baseline;

        if (!model.isEditMode() || promotion == null) {
            return;
        }

        text(R.id.txtAdminPromotionFormId)
                .setText(promotion.getId());

        text(R.id.txtAdminPromotionFormStatus)
                .setText(
                        AdminPromotionRemoteRepository
                                .getStatusLabel(promotion.getStatus())
                );

        text(R.id.txtAdminPromotionFormStatus)
                .setTextColor(
                        ContextCompat.getColor(
                                this,
                                AdminPromotionAdapter
                                        .getStatusColorResource(
                                                promotion.getStatus()
                                        )
                        )
                );

        text(R.id.txtAdminPromotionFormUpdatedAt)
                .setText(
                        AdminPromotionAdapter.formatDateTime(
                                promotion.getUpdatedAt()
                        )
                );
    }

    private void bindPreview() {
        String name = model.draft[INDEX_NAME];

        Integer discount = parseDiscount(
                model.draft[INDEX_DISCOUNT]
        );

        text(R.id.txtAdminPromotionFormPreviewName)
                .setText(
                        displayText(
                                name,
                                "Tên chương trình ưu đãi"
                        )
                );

        text(R.id.txtAdminPromotionFormPreviewDiscount)
                .setText(
                        discount == null
                                ? "—%"
                                : AdminPromotionAdapter
                                .formatDiscountPercent(discount)
                );

        PromotionResponse promotion = model.baseline;

        if (promotion != null
                && !promotion.isSeasonalPromotion()) {

            text(R.id.txtAdminPromotionFormPreviewPeriod)
                    .setText(
                            AdminPromotionAdapter.getPeriodText(
                                    promotion
                            )
                    );

            return;
        }

        String startDate = model.draft[INDEX_START_DATE];
        String endDate = model.draft[INDEX_END_DATE];

        String periodText;

        if (!AdminPromotionRemoteRepository.isValidDate(startDate)
                || !AdminPromotionRemoteRepository.isValidDate(endDate)) {

            periodText = "Chưa chọn đầy đủ thời gian áp dụng";

        } else if (startDate.compareTo(endDate) > 0) {

            periodText = "Khoảng thời gian chưa hợp lệ";

        } else {

            periodText =
                    AdminPromotionAdapter.formatDate(startDate)
                            + " - "
                            + AdminPromotionAdapter.formatDate(endDate);
        }

        text(R.id.txtAdminPromotionFormPreviewPeriod)
                .setText(periodText);
    }

    private void showDatePicker(boolean selectStartDate) {
        if (!canInteract()
                || !model.canEditField(INDEX_START_DATE)) {
            return;
        }

        int index = selectStartDate
                ? INDEX_START_DATE
                : INDEX_END_DATE;

        String selected = model.draft[index];

        if (!AdminPromotionRemoteRepository.isValidDate(selected)) {

            selected = !selectStartDate
                    && AdminPromotionRemoteRepository.isValidDate(
                    model.draft[INDEX_START_DATE]
            )
                    ? model.draft[INDEX_START_DATE]
                    : AdminPromotionRemoteRepository.getTodayInVietnam();
        }

        int year = Integer.parseInt(selected.substring(0, 4));
        int month = Integer.parseInt(selected.substring(5, 7)) - 1;
        int day = Integer.parseInt(selected.substring(8, 10));

        DatePickerDialog dialog = new DatePickerDialog(
                this,
                (picker, selectedYear, selectedMonth, selectedDay) -> {

                    if (!isActivityActive()
                            || !ensureAdminSession()
                            || !model.canEditField(index)) {
                        return;
                    }

                    String date = String.format(
                            Locale.US,
                            "%04d-%02d-%02d",
                            selectedYear,
                            selectedMonth + 1,
                            selectedDay
                    );

                    if (!AdminPromotionRemoteRepository.isValidDate(date)) {
                        showMessage("Ngày được chọn không hợp lệ.");
                        return;
                    }

                    model.draft[index] = date;
                    model.submitError = null;

                    clearDateErrors();
                    bindDraft();
                    bindPreview();
                    bindSubmitError();
                    updateControls();
                },
                year,
                month,
                day
        );

        dialog.setTitle(
                selectStartDate
                        ? "Chọn ngày bắt đầu"
                        : "Chọn ngày kết thúc"
        );

        Calendar minimum = new GregorianCalendar();
        minimum.clear();
        minimum.set(1, Calendar.JANUARY, 1);

        Calendar maximum = new GregorianCalendar();
        maximum.clear();
        maximum.set(9999, Calendar.DECEMBER, 31);

        dialog.getDatePicker().setMinDate(
                minimum.getTimeInMillis()
        );

        dialog.getDatePicker().setMaxDate(
                maximum.getTimeInMillis()
        );

        dialog.getDatePicker().updateDate(
                year,
                month,
                day
        );

        activeDatePicker = dialog;

        dialog.setOnDismissListener(d -> {
            if (activeDatePicker == dialog) {
                activeDatePicker = null;
            }

            if (initialized && isActivityActive()) {
                updateControls();
            }
        });

        dialog.show();
        updateControls();
    }

    private boolean validateForm() {
        clearFieldErrors();

        boolean valid = true;

        String name = model.draft[INDEX_NAME];
        String description = model.draft[INDEX_DESCRIPTION];

        String nameError =
                AdminPromotionRemoteRepository.validateField(
                        NAME,
                        name
                );

        if (nameError != null) {
            tilName.setError(nameError);
            valid = false;
        }

        String descriptionError =
                AdminPromotionRemoteRepository.validateField(
                        DESCRIPTION,
                        description
                );

        if (descriptionError != null) {
            tilDescription.setError(descriptionError);
            valid = false;
        }

        if (model.canEditDiscountAndDates()) {
            Integer discount = parseDiscount(
                    model.draft[INDEX_DISCOUNT]
            );

            String discountError =
                    AdminPromotionRemoteRepository.validateField(
                            DISCOUNT,
                            discount
                    );

            if (discountError != null) {
                tilDiscount.setError(discountError);
                valid = false;
            }

            String startDate = model.draft[INDEX_START_DATE];
            String endDate = model.draft[INDEX_END_DATE];

            if (!AdminPromotionRemoteRepository.isValidDate(startDate)) {
                showFieldError(
                        R.id.txtAdminPromotionFormStartDateError,
                        "Vui lòng chọn ngày bắt đầu hợp lệ."
                );

                valid = false;
            }

            if (!AdminPromotionRemoteRepository.isValidDate(endDate)) {
                showFieldError(
                        R.id.txtAdminPromotionFormEndDateError,
                        "Vui lòng chọn ngày kết thúc hợp lệ."
                );

                valid = false;
            }

            if (AdminPromotionRemoteRepository.isValidDate(startDate)
                    && AdminPromotionRemoteRepository.isValidDate(endDate)
                    && startDate.compareTo(endDate) > 0) {

                showFieldError(
                        R.id.txtAdminPromotionFormDateRangeError,
                        "Ngày kết thúc không được trước ngày bắt đầu."
                );

                valid = false;
            }
        }

        if (!valid) {
            model.submitError =
                    "Vui lòng kiểm tra các thông tin chưa hợp lệ.";

            bindSubmitError();
            return false;
        }

        Map<String, Object> request = model.buildRequest();

        String error = model.isEditMode()
                ? AdminPromotionRemoteRepository.validateUpdateRequest(
                model.baseline,
                request
        )
                : AdminPromotionRemoteRepository.validateCreateRequest(
                request
        );

        if (error != null) {
            model.submitError = error;
            bindSubmitError();
            return false;
        }

        model.submitError = null;
        bindSubmitError();

        return true;
    }

    private void clearFieldErrors() {
        tilName.setError(null);
        tilDescription.setError(null);
        tilDiscount.setError(null);
        clearDateErrors();
    }

    private void clearDateErrors() {
        showFieldError(
                R.id.txtAdminPromotionFormStartDateError,
                null
        );

        showFieldError(
                R.id.txtAdminPromotionFormEndDateError,
                null
        );

        showFieldError(
                R.id.txtAdminPromotionFormDateRangeError,
                null
        );
    }

    private void showFieldError(
            int id,
            @Nullable String message
    ) {
        text(id).setText(
                message == null ? "" : message
        );

        visible(
                id,
                message != null && !message.isEmpty()
        );
    }

    private void confirmSave() {
        if (!canInteract() || !validateForm()) {
            return;
        }

        Map<String, Object> request =
                new LinkedHashMap<>(model.buildRequest());

        boolean editMode = model.isEditMode();

        StringBuilder message = new StringBuilder();

        message.append(
                editMode
                        ? "Bạn có muốn lưu các thay đổi sau?"
                        : "Bạn có muốn tạo chương trình khuyến mãi này?"
        );

        message.append("\n\n");

        for (Map.Entry<String, Object> entry : request.entrySet()) {
            message.append("• ")
                    .append(
                            AdminPromotionRemoteRepository
                                    .getFieldLabel(entry.getKey())
                    )
                    .append(": ")
                    .append(
                            formatRequestValue(
                                    entry.getKey(),
                                    entry.getValue()
                            )
                    )
                    .append("\n");
        }

        if (!editMode) {
            message.append(
                    "\nKhuyến mãi sẽ được kích hoạt mặc định.\n"
            );
        }

        message.append(
                "\nBackend sẽ kiểm tra ảnh hưởng "
                        + "đến các lịch hẹn chưa hoàn thành."
        );

        AlertDialog dialog =
                new MaterialAlertDialogBuilder(this)
                        .setTitle(
                                editMode
                                        ? "Xác nhận lưu thay đổi"
                                        : "Xác nhận tạo khuyến mãi"
                        )
                        .setMessage(message.toString())
                        .setNegativeButton("Hủy", null)
                        .setPositiveButton(
                                editMode ? "Lưu thay đổi" : "Tạo khuyến mãi",
                                (d, which) -> {

                                    activeDialog = null;

                                    if (canInteract()
                                            && validateForm()
                                            && request.equals(
                                            model.buildRequest()
                                    )) {

                                        model.save(request);

                                    } else {

                                        render();
                                    }
                                }
                        )
                        .create();

        showDialog(dialog);
    }

    @NonNull
    private static String formatRequestValue(
            @NonNull String field,
            @Nullable Object value
    ) {
        if (value == null) {
            return "—";
        }

        if (DISCOUNT.equals(field)) {
            return value + "%";
        }

        if (START_DATE.equals(field) || END_DATE.equals(field)) {
            return AdminPromotionAdapter.formatDate(
                    String.valueOf(value)
            );
        }

        if (AdminPromotionRemoteRepository
                .FIELD_PROMOTION_TYPE.equals(field)) {

            return AdminPromotionRemoteRepository
                    .getPromotionTypeLabel(
                            String.valueOf(value)
                    );
        }

        String result = String.valueOf(value);

        return result.isEmpty()
                ? "(Để trống)"
                : result;
    }

    private void reloadData() {
        if (!initialized
                || !isActivityActive()
                || !ensureAdminSession()
                || model.isBusy()
                || isDialogShowing()
                || isDatePickerShowing()) {
            return;
        }

        clearFieldErrors();
        model.reload();
    }

    private void bindWarning() {
        boolean hasWarning =
                model.warningMessage != null
                        && !model.warningMessage.isEmpty();

        visible(
                R.id.cardAdminPromotionFormWarning,
                hasWarning
        );

        text(R.id.txtAdminPromotionFormWarningTitle)
                .setText(
                        displayText(
                                model.warningTitle,
                                "Lưu ý khi lưu khuyến mãi"
                        )
                );

        text(R.id.txtAdminPromotionFormWarning)
                .setText(
                        model.warningMessage == null
                                ? ""
                                : model.warningMessage
                );

        visible(
                R.id.btnAdminPromotionFormReload,
                hasWarning
                        && (model.requiresReload || model.pendingMutation)
        );

        text(R.id.btnAdminPromotionFormReload)
                .setText(
                        model.pendingMutation && !model.isEditMode()
                                ? "Kiểm tra danh sách khuyến mãi"
                                : "Kiểm tra lại dữ liệu"
                );
    }

    private void bindSubmitError() {
        showFieldError(
                R.id.txtAdminPromotionFormSubmitError,
                model.submitError
        );
    }

    private void updateControls() {
        boolean enabled = canInteract();

        boolean editableDiscount =
                enabled && model.canEditDiscountAndDates();

        tilName.setEnabled(enabled);
        tilDescription.setEnabled(enabled);
        tilDiscount.setEnabled(editableDiscount);

        edtName.setEnabled(enabled);
        edtDescription.setEnabled(enabled);
        edtDiscount.setEnabled(editableDiscount);

        view(R.id.btnAdminPromotionFormStartDate)
                .setEnabled(editableDiscount);

        view(R.id.btnAdminPromotionFormEndDate)
                .setEnabled(editableDiscount);

        view(R.id.btnAdminPromotionFormSave)
                .setEnabled(
                        enabled
                                && (!model.isEditMode()
                                || !model.buildRequest().isEmpty())
                );

        boolean canReload =
                initialized
                        && isActivityActive()
                        && hasValidAdminSession()
                        && !model.isBusy()
                        && !isDialogShowing()
                        && !isDatePickerShowing();

        view(R.id.btnAdminPromotionFormReload)
                .setEnabled(canReload);

        view(R.id.btnAdminPromotionFormRetry)
                .setEnabled(canReload);

        view(R.id.btnAdminPromotionFormCancel)
                .setEnabled(
                        !model.isSavingOperation()
                                && !isDialogShowing()
                                && !isDatePickerShowing()
                );

        visible(
                R.id.layoutAdminPromotionFormSaving,
                model.hasForm() && model.isBusy()
        );

        String progressMessage;

        switch (model.operation) {

            case CHECKING:
                progressMessage =
                        "Đang kiểm tra thông tin mới nhất...";
                break;

            case SAVING:
                progressMessage =
                        "Đang lưu thông tin khuyến mãi...";
                break;

            case VERIFYING:
                progressMessage =
                        "Đang xác minh kết quả cập nhật...";
                break;

            default:
                progressMessage =
                        "Đang tải thông tin khuyến mãi...";
                break;
        }

        text(R.id.txtAdminPromotionFormSavingMessage)
                .setText(progressMessage);

        text(R.id.txtAdminPromotionFormLoadingMessage)
                .setText(progressMessage);

        String saveLabel;

        if (model.pendingMutation) {

            saveLabel = model.isBusy()
                    ? "Đang xử lý..."
                    : "Cần xác minh";

        } else if (model.isBusy()) {

            saveLabel = "Đang xử lý...";

        } else {

            saveLabel = model.isEditMode()
                    ? "Lưu thay đổi"
                    : "Tạo khuyến mãi";
        }

        text(R.id.btnAdminPromotionFormSave)
                .setText(saveLabel);
    }

    private boolean canInteract() {
        return initialized
                && isActivityActive()
                && hasValidAdminSession()
                && model != null
                && model.hasForm()
                && !model.isBusy()
                && !model.pendingMutation
                && !model.requiresReload
                && !isDialogShowing()
                && !isDatePickerShowing();
    }

    private void attemptToLeave() {
        if (!initialized || model == null) {
            finish();
            return;
        }

        if (!ensureAdminSession()) {
            return;
        }

        if (model.isSavingOperation()) {
            showMessage(
                    "Đang xử lý yêu cầu lưu khuyến mãi."
            );
            return;
        }

        if (isDialogShowing() || isDatePickerShowing()) {
            return;
        }

        if (model.pendingMutation) {
            showDialog(
                    new MaterialAlertDialogBuilder(this)
                            .setTitle("Kết quả chưa được xác minh")
                            .setMessage(
                                    "Yêu cầu trước đó có thể đã được lưu. "
                                            + "Hãy kiểm tra danh sách hoặc "
                                            + "chi tiết khuyến mãi trước khi "
                                            + "thực hiện thao tác mới."
                            )
                            .setNegativeButton("Ở lại", null)
                            .setPositiveButton(
                                    "Thoát Form",
                                    (d, which) -> {
                                        activeDialog = null;
                                        finish();
                                    }
                            )
                            .create()
            );

            return;
        }

        if (model.hasUnsavedChanges()) {
            showDialog(
                    new MaterialAlertDialogBuilder(this)
                            .setTitle("Hủy thay đổi?")
                            .setMessage(
                                    "Các thông tin chưa được lưu sẽ bị mất."
                            )
                            .setNegativeButton("Tiếp tục chỉnh sửa", null)
                            .setPositiveButton(
                                    "Hủy thay đổi",
                                    (d, which) -> {
                                        activeDialog = null;
                                        finish();
                                    }
                            )
                            .create()
            );

            return;
        }

        finish();
    }

    private void showDialog(@NonNull AlertDialog dialog) {
        if (isDialogShowing() || isDatePickerShowing()) {
            return;
        }

        activeDialog = dialog;

        dialog.setOnDismissListener(d -> {
            if (activeDialog == dialog) {
                activeDialog = null;
            }

            if (initialized && isActivityActive()) {
                updateControls();
            }
        });

        dialog.show();
        updateControls();
    }

    private boolean isDialogShowing() {
        return activeDialog != null
                && activeDialog.isShowing();
    }

    private boolean isDatePickerShowing() {
        return activeDatePicker != null
                && activeDatePicker.isShowing();
    }

    private void deliverSuccess(
            @NonNull PromotionResponse promotion
    ) {
        if (resultDelivered || !isActivityActive()) {
            return;
        }

        resultDelivered = true;

        Intent result = new Intent();

        result.putExtra(
                EXTRA_PROMOTION_ID,
                promotion.getId()
        );

        setResult(RESULT_OK, result);

        showMessage(
                model.isEditMode()
                        ? "Đã cập nhật khuyến mãi thành công."
                        : "Đã tạo khuyến mãi thành công."
        );

        finish();
    }

    private boolean hasValidAdminSession() {
        return sessionManager != null
                && screenSession != null
                && screenSession.isAuthenticated()
                && SessionManager.ROLE_ADMIN.equals(
                screenSession.getUserRole()
        )
                && AdminPromotionRemoteRepository.isValidUuid(
                screenSession.getUserId()
        )
                && sessionManager.isAdmin()
                && sessionManager.hasAuthenticatedSession()
                && sessionManager.isCurrentSession(screenSession);
    }

    private boolean ensureAdminSession() {
        if (hasValidAdminSession()) {
            return true;
        }

        if (!isActivityActive()) {
            return false;
        }

        if (sessionManager != null
                && sessionManager.hasAuthenticatedSession()) {

            showMessage(
                    "Phiên tài khoản đã thay đổi "
                            + "hoặc không có quyền ADMIN."
            );

            finish();
            return false;
        }

        if (sessionManager != null && screenSession != null) {
            sessionManager.logoutIfCurrent(screenSession);
        }

        redirectingToLogin = true;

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

        return false;
    }

    private boolean isActivityActive() {
        return !isFinishing()
                && !isDestroyed()
                && !redirectingToLogin;
    }

    private void showMessage(@NonNull String message) {
        if (isActivityActive()) {
            Toast.makeText(
                    this,
                    message,
                    Toast.LENGTH_SHORT
            ).show();
        }
    }

    @Nullable
    private static Integer parseDiscount(
            @Nullable String value
    ) {
        if (value == null) {
            return null;
        }

        String normalized = value.trim();

        if (!normalized.matches("[0-9]+")) {
            return null;
        }

        try {
            int result = Integer.parseInt(normalized);

            return AdminPromotionRemoteRepository
                    .isValidDiscountPercent(result)
                    ? result
                    : null;

        } catch (NumberFormatException exception) {
            return null;
        }
    }

    @NonNull
    private static String safeText(@Nullable String value) {
        return value == null ? "" : value;
    }

    @NonNull
    private static String displayText(
            @Nullable String value,
            @NonNull String fallback
    ) {
        return value == null || value.trim().isEmpty()
                ? fallback
                : value.trim();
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

    @Override
    protected void onSaveInstanceState(
            @NonNull Bundle outState
    ) {
        super.onSaveInstanceState(outState);

        if (initialized
                && model != null
                && hasValidAdminSession()) {

            model.saveState(outState);
        }
    }

    @Override
    protected void onDestroy() {
        initialized = false;

        if (activeDialog != null) {
            activeDialog.dismiss();
            activeDialog = null;
        }

        if (activeDatePicker != null) {
            activeDatePicker.dismiss();
            activeDatePicker = null;
        }

        super.onDestroy();
    }

    public static final class FormViewModel
            extends AndroidViewModel {

        private final SessionManager sessionManager;

        private final Handler mainHandler =
                new Handler(Looper.getMainLooper());

        private final MutableLiveData<Integer> changes =
                new MutableLiveData<>(0);

        private final Gson gson = new Gson();

        private SessionManager.SessionSnapshot session;

        private String mode;
        private String promotionId;

        private PromotionResponse baseline;
        private PromotionResponse savedPromotion;

        private String[] draft = emptyDraft();

        private Map<String, Object> sentRequest =
                new LinkedHashMap<>();

        private Operation operation = Operation.IDLE;

        private String loadError;
        private String submitError;
        private String warningTitle;
        private String warningMessage;

        private boolean configured = false;
        private boolean started = false;
        private boolean cleared = false;
        private boolean requiresReload = false;
        private boolean pendingMutation = false;

        private int requestVersion = 0;
        private int renderVersion = 0;

        public FormViewModel(
                @NonNull Application application
        ) {
            super(application);

            sessionManager =
                    new SessionManager(application);
        }

        @NonNull
        private static String[] emptyDraft() {
            return new String[]{
                    "",
                    "",
                    "",
                    "",
                    ""
            };
        }

        private boolean initialize(
                @NonNull SessionManager.SessionSnapshot snapshot,
                @Nullable String requestedMode,
                @Nullable String requestedId,
                @Nullable Bundle state
        ) {
            if (configured) {
                return session != null
                        && Objects.equals(
                        session.getGeneration(),
                        snapshot.getGeneration()
                )
                        && Objects.equals(mode, requestedMode)
                        && Objects.equals(promotionId, requestedId)
                        && hasValidSession();
            }

            configured = true;

            session = snapshot;
            mode = requestedMode;
            promotionId = requestedId;

            restoreState(state);

            return hasValidSession();
        }

        private void start() {
            if (started || cleared) {
                return;
            }

            started = true;

            if (!validMode()) {
                loadError =
                        "Chế độ Form hoặc mã khuyến mãi không hợp lệ.";

                publish();
                return;
            }

            if (isEditMode()) {
                reload();

            } else {

                publish();
            }
        }

        private boolean validMode() {
            if (MODE_CREATE.equals(mode)) {
                return promotionId == null;
            }

            return MODE_EDIT.equals(mode)
                    && AdminPromotionRemoteRepository.isValidUuid(
                    promotionId
            );
        }

        private boolean isEditMode() {
            return MODE_EDIT.equals(mode);
        }

        private boolean hasForm() {
            return validMode()
                    && (!isEditMode()
                    || AdminPromotionRemoteRepository
                    .isValidPromotion(baseline));
        }

        private boolean isBusy() {
            return operation != Operation.IDLE;
        }

        private boolean isSavingOperation() {
            return operation == Operation.CHECKING
                    || operation == Operation.SAVING;
        }

        private boolean canEditDiscountAndDates() {
            return !isEditMode()
                    || AdminPromotionRemoteRepository
                    .canEditDiscountAndDates(baseline);
        }

        private boolean canEditField(int index) {
            if (!hasForm()
                    || isBusy()
                    || pendingMutation
                    || requiresReload
                    || !hasValidSession()) {
                return false;
            }

            return index == INDEX_NAME
                    || index == INDEX_DESCRIPTION
                    || canEditDiscountAndDates();
        }

        private boolean hasValidSession() {
            return session != null
                    && session.isAuthenticated()
                    && SessionManager.ROLE_ADMIN.equals(
                    session.getUserRole()
            )
                    && AdminPromotionRemoteRepository.isValidUuid(
                    session.getUserId()
            )
                    && sessionManager.isAdmin()
                    && sessionManager.hasAuthenticatedSession()
                    && sessionManager.isCurrentSession(session);
        }

        @NonNull
        private static String[] draftFromPromotion(
                @Nullable PromotionResponse promotion
        ) {
            if (promotion == null) {
                return emptyDraft();
            }

            return new String[]{
                    safeText(promotion.getName()),
                    safeText(promotion.getDescription()),
                    String.valueOf(promotion.getDiscountPercent()),
                    safeText(promotion.getStartDate()),
                    safeText(promotion.getEndDate())
            };
        }

        @NonNull
        private Map<String, Object> buildRequest() {
            Integer discount = parseDiscount(
                    draft[INDEX_DISCOUNT]
            );

            if (!isEditMode()) {
                return AdminPromotionRemoteRepository
                        .createCreateRequest(
                                draft[INDEX_NAME],
                                draft[INDEX_DESCRIPTION],
                                discount,
                                draft[INDEX_START_DATE],
                                draft[INDEX_END_DATE]
                        );
            }

            if (baseline == null) {
                return new LinkedHashMap<>();
            }

            return AdminPromotionRemoteRepository
                    .createUpdateRequest(
                            baseline,
                            draft[INDEX_NAME],
                            draft[INDEX_DESCRIPTION],
                            discount,
                            draft[INDEX_START_DATE],
                            draft[INDEX_END_DATE]
                    );
        }

        private boolean hasUnsavedChanges() {
            return !Arrays.equals(
                    draft,
                    draftFromPromotion(baseline)
            );
        }

        private void reload() {
            if (cleared
                    || isBusy()
                    || !validMode()) {
                return;
            }

            if (!hasValidSession()) {
                publish();
                return;
            }

            if (!isEditMode()) {

                if (pendingMutation) {
                    verifyCreateResult();
                }

                return;
            }

            final int version = ++requestVersion;

            final Operation expectedOperation =
                    pendingMutation
                            ? Operation.VERIFYING
                            : Operation.LOADING;

            operation = expectedOperation;

            loadError = null;
            submitError = null;

            publish();

            try {

                AdminPromotionRemoteRepository.getPromotionById(
                        getApplication(),
                        promotionId,
                        new AdminPromotionRemoteRepository
                                .ResultCallback<PromotionResponse>() {

                            @Override
                            public void onSuccess(
                                    @NonNull PromotionResponse data
                            ) {
                                runOnMain(() -> handleReloadSuccess(
                                        version,
                                        expectedOperation,
                                        data
                                ));
                            }

                            @Override
                            public void onError(
                                    @NonNull String message
                            ) {
                                runOnMain(() -> handleReloadError(
                                        version,
                                        expectedOperation,
                                        message
                                ));
                            }
                        }
                );

            } catch (RuntimeException exception) {

                handleReloadError(
                        version,
                        expectedOperation,
                        "Không thể tải thông tin khuyến mãi."
                );
            }
        }

        private void handleReloadSuccess(
                int version,
                @NonNull Operation expectedOperation,
                @NonNull PromotionResponse data
        ) {
            if (!acceptResponse(version, expectedOperation)) {
                return;
            }

            if (!isExpectedPromotion(data)
                    || (baseline != null
                    && !AdminPromotionRemoteRepository
                    .hasSamePromotionIdentity(
                            baseline,
                            data
                    ))) {

                handleReloadError(
                        version,
                        expectedOperation,
                        "Dữ liệu trả về không khớp khuyến mãi."
                );

                return;
            }

            if (pendingMutation) {
                operation = Operation.IDLE;

                baseline = data;

                if (!sentRequest.isEmpty()
                        && AdminPromotionRemoteRepository
                        .matchesRequestedFields(
                                data,
                                sentRequest
                        )) {

                    pendingMutation = false;
                    requiresReload = false;
                    sentRequest.clear();

                    draft = draftFromPromotion(data);

                    setWarning(
                            "Đã kiểm tra dữ liệu",
                            "Thông tin hiện tại trên Backend "
                                    + "khớp với nội dung đã yêu cầu. "
                                    + "Không thể khẳng định yêu cầu trước đó "
                                    + "là nguyên nhân duy nhất của thay đổi.",
                            false
                    );

                } else {

                    setWarning(
                            "Kết quả chưa được xác minh",
                            "Dữ liệu hiện tại chưa khớp đầy đủ "
                                    + "với nội dung đã gửi. "
                                    + "Hãy tiếp tục kiểm tra hoặc thoát Form "
                                    + "để xem lại chi tiết khuyến mãi. "
                                    + "Ứng dụng sẽ không tự gửi lại PATCH.",
                            true
                    );
                }

                publish();
                return;
            }

            PromotionResponse previous = baseline;

            String[] previousValues =
                    draftFromPromotion(previous);

            String[] previousDraft = draft.clone();

            baseline = data;

            draft = draftFromPromotion(data);

            boolean hasDraftChanges = false;
            boolean hasServerChanges = false;

            if (previous != null) {
                String[] latestValues =
                        draftFromPromotion(data);

                for (int index = 0;
                     index < EDITABLE_FIELDS.length;
                     index++) {

                    if (index >= INDEX_DISCOUNT
                            && !canEditDiscountAndDates()) {
                        continue;
                    }

                    boolean edited =
                            !Objects.equals(
                                    previousValues[index],
                                    previousDraft[index]
                            );

                    if (edited) {
                        draft[index] = previousDraft[index];
                        hasDraftChanges = true;

                        if (!Objects.equals(
                                previousValues[index],
                                latestValues[index]
                        )) {
                            hasServerChanges = true;
                        }
                    }
                }
            }

            operation = Operation.IDLE;
            requiresReload = false;
            loadError = null;

            if (hasServerChanges) {

                setWarning(
                        "Dữ liệu đã thay đổi",
                        "Backend đã thay đổi một số thông tin "
                                + "mà bạn đang chỉnh sửa. "
                                + "Các giá trị bạn nhập được giữ lại. "
                                + "Vui lòng kiểm tra trước khi lưu.",
                        false
                );

            } else if (hasDraftChanges) {

                setWarning(
                        "Đã tải lại thông tin",
                        "Thông tin chưa lưu của bạn được giữ lại.",
                        false
                );

            } else {

                clearWarning();
            }

            publish();
        }

        private void handleReloadError(
                int version,
                @NonNull Operation expectedOperation,
                @Nullable String message
        ) {
            if (!acceptResponse(version, expectedOperation)) {
                return;
            }

            operation = Operation.IDLE;

            loadError = displayText(
                    message,
                    "Không thể tải dữ liệu khuyến mãi."
            );

            setWarning(
                    "Không thể tải lại dữ liệu",
                    loadError,
                    true
            );

            publish();
        }

        private void save(
                @NonNull Map<String, Object> request
        ) {
            if (cleared
                    || isBusy()
                    || pendingMutation
                    || requiresReload
                    || !hasForm()) {
                return;
            }

            if (!hasValidSession()) {
                publish();
                return;
            }

            Map<String, Object> submitted =
                    new LinkedHashMap<>(request);

            if (!submitted.equals(buildRequest())) {
                submitError =
                        "Nội dung Form đã thay đổi. Vui lòng kiểm tra lại.";

                publish();
                return;
            }

            String error = isEditMode()
                    ? AdminPromotionRemoteRepository
                    .validateUpdateRequest(
                            baseline,
                            submitted
                    )
                    : AdminPromotionRemoteRepository
                    .validateCreateRequest(submitted);

            if (error != null) {
                submitError = error;
                publish();
                return;
            }

            submitError = null;
            clearWarning();

            int version = ++requestVersion;

            if (isEditMode()) {

                checkLatestBeforeUpdate(
                        version,
                        baseline,
                        submitted
                );

            } else {

                submitMutation(
                        version,
                        null,
                        submitted
                );
            }
        }

        private void checkLatestBeforeUpdate(
                int version,
                @NonNull PromotionResponse original,
                @NonNull Map<String, Object> request
        ) {
            operation = Operation.CHECKING;

            publish();

            try {

                AdminPromotionRemoteRepository.getPromotionById(
                        getApplication(),
                        promotionId,
                        new AdminPromotionRemoteRepository
                                .ResultCallback<PromotionResponse>() {

                            @Override
                            public void onSuccess(
                                    @NonNull PromotionResponse latest
                            ) {
                                runOnMain(() -> handlePreflightSuccess(
                                        version,
                                        original,
                                        latest,
                                        request
                                ));
                            }

                            @Override
                            public void onError(
                                    @NonNull String message
                            ) {
                                runOnMain(() -> handlePreflightError(
                                        version,
                                        message
                                ));
                            }
                        }
                );

            } catch (RuntimeException exception) {

                handlePreflightError(
                        version,
                        "Không thể kiểm tra dữ liệu mới nhất."
                );
            }
        }

        private void handlePreflightSuccess(
                int version,
                @NonNull PromotionResponse original,
                @NonNull PromotionResponse latest,
                @NonNull Map<String, Object> request
        ) {
            if (!acceptResponse(version, Operation.CHECKING)) {
                return;
            }

            if (!isExpectedPromotion(latest)
                    || !AdminPromotionRemoteRepository
                    .hasSamePromotionIdentity(
                            original,
                            latest
                    )) {

                handlePreflightError(
                        version,
                        "Thông tin định danh khuyến mãi đã thay đổi."
                );

                return;
            }

            boolean conflict =
                    AdminPromotionRemoteRepository
                            .hasConflictingChanges(
                                    original,
                                    latest,
                                    request
                            );

            baseline = latest;

            draft = draftFromPromotion(latest);

            for (int index = 0;
                 index < EDITABLE_FIELDS.length;
                 index++) {

                String field = EDITABLE_FIELDS[index];

                if (request.containsKey(field)) {
                    Object value = request.get(field);

                    draft[index] =
                            value == null
                                    ? ""
                                    : String.valueOf(value);
                }
            }

            Map<String, Object> remainingChanges =
                    buildRequest();

            if (remainingChanges.isEmpty()) {

                operation = Operation.IDLE;

                setWarning(
                        "Thông tin đã được cập nhật",
                        "Dữ liệu Backend hiện đã khớp "
                                + "với các thay đổi được yêu cầu. "
                                + "Không cần gửi thêm PATCH.",
                        false
                );

                publish();
                return;
            }

            if (conflict) {

                operation = Operation.IDLE;

                setWarning(
                        "Phát hiện thay đổi đồng thời",
                        "Một số trường bạn đang sửa "
                                + "đã được thay đổi trên Backend. "
                                + "Form đã lấy dữ liệu mới nhất "
                                + "và giữ lại nội dung bạn muốn cập nhật. "
                                + "Vui lòng kiểm tra và xác nhận lưu lại.",
                        false
                );

                publish();
                return;
            }

            String validationError =
                    AdminPromotionRemoteRepository
                            .validateUpdateRequest(
                                    latest,
                                    remainingChanges
                            );

            if (validationError != null) {

                operation = Operation.IDLE;

                submitError = validationError;

                setWarning(
                        "Cần kiểm tra lại dữ liệu",
                        "Các thay đổi không còn phù hợp "
                                + "với thông tin mới nhất trên Backend.",
                        false
                );

                publish();
                return;
            }

            submitMutation(
                    version,
                    latest,
                    remainingChanges
            );
        }

        private void handlePreflightError(
                int version,
                @Nullable String message
        ) {
            if (!acceptResponse(version, Operation.CHECKING)) {
                return;
            }

            operation = Operation.IDLE;

            setWarning(
                    "Không thể kiểm tra dữ liệu mới nhất",
                    displayText(
                            message,
                            "Không thể kết nối Backend."
                    )
                            + "\n\nChưa gửi yêu cầu cập nhật. "
                            + "Vui lòng tải lại thông tin.",
                    true
            );

            publish();
        }

        private void submitMutation(
                int version,
                @Nullable PromotionResponse previous,
                @NonNull Map<String, Object> request
        ) {
            if (cleared
                    || version != requestVersion
                    || !hasValidSession()) {

                operation = Operation.IDLE;
                publish();
                return;
            }

            sentRequest = new LinkedHashMap<>(request);

            pendingMutation = true;
            operation = Operation.SAVING;

            publish();

            AdminPromotionRemoteRepository
                    .MutationCallback<PromotionResponse> callback =
                    new AdminPromotionRemoteRepository
                            .MutationCallback<PromotionResponse>() {

                        @Override
                        public void onSuccess(
                                @NonNull PromotionResponse data
                        ) {
                            runOnMain(() -> handleMutationSuccess(
                                    version,
                                    previous,
                                    data
                            ));
                        }

                        @Override
                        public void onError(
                                @NonNull String message
                        ) {
                            runOnMain(() -> handleMutationError(
                                    version,
                                    message
                            ));
                        }

                        @Override
                        public void onUnknownResult(
                                @NonNull String message
                        ) {
                            runOnMain(() -> handleUnknownMutation(
                                    version,
                                    message
                            ));
                        }
                    };

            try {

                if (isEditMode()) {

                    AdminPromotionRemoteRepository.updatePromotion(
                            getApplication(),
                            previous,
                            request,
                            callback
                    );

                } else {

                    AdminPromotionRemoteRepository.createPromotion(
                            getApplication(),
                            request,
                            callback
                    );
                }

            } catch (RuntimeException exception) {

                handleUnknownMutation(
                        version,
                        "Không thể xác định kết quả lưu khuyến mãi."
                );
            }
        }

        private void handleMutationSuccess(
                int version,
                @Nullable PromotionResponse previous,
                @NonNull PromotionResponse data
        ) {
            if (!acceptResponse(version, Operation.SAVING)) {
                return;
            }

            boolean valid =
                    AdminPromotionRemoteRepository.isValidPromotion(data)
                            && AdminPromotionRemoteRepository
                            .matchesRequestedFields(
                                    data,
                                    sentRequest
                            );

            if (valid && isEditMode()) {

                valid = previous != null
                        && isExpectedPromotion(data)
                        && AdminPromotionRemoteRepository
                        .hasSamePromotionIdentity(
                                previous,
                                data
                        );

            } else if (valid) {

                valid = data.isSeasonalPromotion()
                        && !data.isSystem()
                        && data.isActive();
            }

            if (!valid) {

                handleUnknownMutation(
                        version,
                        "Dữ liệu phản hồi không khớp yêu cầu lưu."
                );

                return;
            }

            baseline = data;
            draft = draftFromPromotion(data);

            pendingMutation = false;
            requiresReload = false;

            sentRequest.clear();

            savedPromotion = data;

            operation = Operation.IDLE;

            clearWarning();

            publish();
        }

        private void handleMutationError(
                int version,
                @Nullable String message
        ) {
            if (!acceptResponse(version, Operation.SAVING)) {
                return;
            }

            pendingMutation = false;
            sentRequest.clear();

            operation = Operation.IDLE;

            submitError = displayText(
                    message,
                    "Backend từ chối yêu cầu lưu khuyến mãi."
            );

            if (isEditMode()) {

                setWarning(
                        "Không thể lưu thay đổi",
                        submitError
                                + "\n\nVui lòng kiểm tra lại "
                                + "dữ liệu trước khi tiếp tục.",
                        true
                );

            } else {

                clearWarning();
            }

            publish();
        }

        private void handleUnknownMutation(
                int version,
                @Nullable String message
        ) {
            if (!acceptResponse(version, Operation.SAVING)) {
                return;
            }

            operation = Operation.IDLE;

            pendingMutation = true;

            submitError = null;

            setWarning(
                    "Kết quả lưu chưa xác định",
                    displayText(
                            message,
                            "Chưa thể xác định yêu cầu "
                                    + "đã được Backend lưu hay chưa."
                    )
                            + "\n\nỨng dụng không tự gửi lại yêu cầu. "
                            + (isEditMode()
                            ? "Hãy kiểm tra lại chi tiết khuyến mãi."
                            : "Hãy kiểm tra danh sách khuyến mãi "
                              + "để tránh tạo trùng chương trình."),
                    true
            );

            publish();
        }

        private void verifyCreateResult() {
            if (cleared
                    || isBusy()
                    || isEditMode()
                    || !pendingMutation
                    || !hasValidSession()) {
                return;
            }

            final int version = ++requestVersion;

            operation = Operation.VERIFYING;

            publish();

            try {

                AdminPromotionRemoteRepository.getAllPromotions(
                        getApplication(),
                        new AdminPromotionRemoteRepository
                                .ResultCallback<List<PromotionResponse>>() {

                            @Override
                            public void onSuccess(
                                    @NonNull List<PromotionResponse> data
                            ) {
                                runOnMain(() -> handleCreateVerification(
                                        version,
                                        data
                                ));
                            }

                            @Override
                            public void onError(
                                    @NonNull String message
                            ) {
                                runOnMain(() -> handleVerificationError(
                                        version,
                                        message
                                ));
                            }
                        }
                );

            } catch (RuntimeException exception) {

                handleVerificationError(
                        version,
                        "Không thể kiểm tra danh sách khuyến mãi."
                );
            }
        }

        private void handleCreateVerification(
                int version,
                @NonNull List<PromotionResponse> promotions
        ) {
            if (!acceptResponse(version, Operation.VERIFYING)) {
                return;
            }

            if (!AdminPromotionRemoteRepository
                    .isValidPromotionList(promotions)) {

                handleVerificationError(
                        version,
                        "Danh sách khuyến mãi không hợp lệ."
                );

                return;
            }

            int matchingCount = 0;

            if (!sentRequest.isEmpty()) {

                for (PromotionResponse promotion : promotions) {

                    if (!promotion.isSystem()
                            && promotion.isSeasonalPromotion()
                            && AdminPromotionRemoteRepository
                            .matchesRequestedFields(
                                    promotion,
                                    sentRequest
                            )) {

                        matchingCount++;
                    }
                }
            }

            operation = Operation.IDLE;

            String message;

            if (sentRequest.isEmpty()) {

                message = "Không còn đầy đủ thông tin yêu cầu "
                        + "để đối chiếu kết quả tạo khuyến mãi.";

            } else if (matchingCount == 0) {

                message = "Chưa tìm thấy chương trình khuyến mãi "
                        + "khớp với thông tin đã gửi. "
                        + "Điều này chưa chứng minh "
                        + "yêu cầu tạo mới đã thất bại.";

            } else {

                message = "Tìm thấy "
                        + matchingCount
                        + " chương trình khuyến mãi "
                        + "có thông tin khớp với yêu cầu đã gửi. "
                        + "Không thể xác định chắc chắn chương trình nào "
                        + "được tạo bởi yêu cầu trước đó.";
            }

            setWarning(
                    "Đã kiểm tra danh sách",
                    message
                            + "\n\nHãy thoát Form và kiểm tra "
                            + "danh sách khuyến mãi trước khi tạo mới. "
                            + "Nút tạo khuyến mãi vẫn được khóa "
                            + "để tránh gửi trùng yêu cầu.",
                    true
            );

            publish();
        }

        private void handleVerificationError(
                int version,
                @Nullable String message
        ) {
            if (!acceptResponse(version, Operation.VERIFYING)) {
                return;
            }

            operation = Operation.IDLE;

            setWarning(
                    "Chưa thể xác minh kết quả",
                    displayText(
                            message,
                            "Không thể tải dữ liệu để xác minh."
                    ),
                    true
            );

            publish();
        }

        private boolean isExpectedPromotion(
                @Nullable PromotionResponse promotion
        ) {
            return AdminPromotionRemoteRepository
                    .isValidPromotion(promotion)
                    && AdminPromotionRemoteRepository.sameId(
                    promotionId,
                    promotion.getId()
            );
        }

        private boolean acceptResponse(
                int version,
                @NonNull Operation expectedOperation
        ) {
            if (cleared
                    || version != requestVersion
                    || operation != expectedOperation) {
                return false;
            }

            if (!hasValidSession()) {

                operation = Operation.IDLE;

                baseline = null;
                draft = emptyDraft();

                requiresReload = true;

                publish();

                return false;
            }

            return true;
        }

        private void saveState(@NonNull Bundle state) {
            state.putString(
                    STATE_SESSION,
                    session.getGeneration()
            );

            state.putString(STATE_MODE, mode);
            state.putString(STATE_ID, promotionId);

            state.putStringArray(
                    STATE_DRAFT,
                    draft.clone()
            );

            state.putString(
                    STATE_BASELINE,
                    baseline == null
                            ? null
                            : gson.toJson(baseline)
            );

            state.putBoolean(
                    STATE_PENDING,
                    pendingMutation
            );

            Bundle requestState = new Bundle();

            for (Map.Entry<String, Object> entry : sentRequest.entrySet()) {

                Object value = entry.getValue();

                if (value instanceof Integer) {

                    requestState.putInt(
                            entry.getKey(),
                            (Integer) value
                    );

                } else if (value instanceof String) {

                    requestState.putString(
                            entry.getKey(),
                            (String) value
                    );
                }
            }

            state.putBundle(
                    STATE_SENT_REQUEST,
                    requestState
            );
        }

        private void restoreState(
                @Nullable Bundle state
        ) {
            if (state == null
                    || !Objects.equals(
                    session.getGeneration(),
                    state.getString(STATE_SESSION)
            )
                    || !Objects.equals(
                    mode,
                    state.getString(STATE_MODE)
            )
                    || !Objects.equals(
                    promotionId,
                    state.getString(STATE_ID)
            )) {
                return;
            }

            pendingMutation =
                    state.getBoolean(STATE_PENDING, false);

            if (isEditMode()) {

                String baselineJson =
                        state.getString(STATE_BASELINE);

                if (baselineJson != null) {

                    try {

                        PromotionResponse restored =
                                gson.fromJson(
                                        baselineJson,
                                        PromotionResponse.class
                                );

                        if (isExpectedPromotion(restored)) {
                            baseline = restored;
                        }

                    } catch (RuntimeException exception) {

                        baseline = null;
                    }
                }
            }

            String[] restoredDraft =
                    state.getStringArray(STATE_DRAFT);

            if (restoredDraft != null
                    && restoredDraft.length == EDITABLE_FIELDS.length
                    && (!isEditMode() || baseline != null)) {

                draft = restoredDraft.clone();

                for (int index = 0; index < draft.length; index++) {

                    draft[index] = safeText(draft[index]);
                }

            } else {

                draft = draftFromPromotion(baseline);
            }

            Bundle requestState =
                    state.getBundle(STATE_SENT_REQUEST);

            if (requestState != null) {

                for (String field : requestState.keySet()) {

                    if (!AdminPromotionRemoteRepository
                            .CREATE_FIELDS.contains(field)) {
                        continue;
                    }

                    Object value = requestState.get(field);

                    if (value instanceof String
                            || value instanceof Integer) {

                        sentRequest.put(
                                field,
                                value
                        );
                    }
                }
            }

            if (pendingMutation) {

                setWarning(
                        "Cần xác minh yêu cầu trước đó",
                        "Ứng dụng được khôi phục khi kết quả "
                                + "lưu khuyến mãi chưa được xác nhận. "
                                + "Không tự động gửi lại POST hoặc PATCH.",
                        true
                );
            }
        }

        private void setWarning(
                @NonNull String title,
                @NonNull String message,
                boolean reloadRequired
        ) {
            warningTitle = title;
            warningMessage = message;
            requiresReload = reloadRequired;
        }

        private void clearWarning() {
            warningTitle = null;
            warningMessage = null;
            requiresReload = false;
        }

        private void runOnMain(@NonNull Runnable action) {
            if (Looper.myLooper() == Looper.getMainLooper()) {

                if (!cleared) {
                    action.run();
                }

            } else {

                mainHandler.post(() -> {

                    if (!cleared) {
                        action.run();
                    }
                });
            }
        }

        private void publish() {
            if (!cleared) {
                changes.setValue(++renderVersion);
            }
        }

        @Override
        protected void onCleared() {
            cleared = true;

            ++requestVersion;

            mainHandler.removeCallbacksAndMessages(null);

            baseline = null;
            savedPromotion = null;

            draft = emptyDraft();
            sentRequest.clear();

            super.onCleared();
        }
    }
}