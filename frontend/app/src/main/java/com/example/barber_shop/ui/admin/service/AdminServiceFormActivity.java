
package com.example.barber_shop.ui.admin.service;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.ImageView;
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

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.dto.response.ServiceResponse;
import com.example.barber_shop.data.repository.AdminServiceRemoteRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.text.NumberFormat;
import java.util.Arrays;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

public class AdminServiceFormActivity extends AppCompatActivity {

    public static final String EXTRA_SERVICE_ID =
            AdminServiceDetailActivity.EXTRA_SERVICE_ID;

    private static final String STATE_DRAFT =
            "state_admin_service_form_draft";

    private static final String STATE_BASELINE =
            "state_admin_service_form_baseline";

    private static final String STATE_SESSION =
            "state_admin_service_form_session";

    private static final String STATE_SERVICE_ID =
            "state_admin_service_form_id";

    private static final String STATE_UNCONFIRMED =
            "state_admin_service_form_unconfirmed";

    private static final int FIELD_NAME = 0;
    private static final int FIELD_PRICE = 1;
    private static final int FIELD_DURATION = 2;
    private static final int FIELD_DESCRIPTION = 3;
    private static final int FIELD_IMAGE = 4;

    private static final long MAX_PRICE = 1000000000L;

    private static final int MAX_DURATION = 480;

    private static final int MAX_IMAGE_BYTES =
            5 * 1024 * 1024;

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private static final Pattern UUID_PATTERN =
            Pattern.compile(
                    "^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$",
                    Pattern.CASE_INSENSITIVE
            );

    private static final OkHttpClient IMAGE_CLIENT =
            new OkHttpClient.Builder()
                    .connectTimeout(10, TimeUnit.SECONDS)
                    .readTimeout(15, TimeUnit.SECONDS)
                    .callTimeout(20, TimeUnit.SECONDS)
                    .build();

    private MaterialToolbar toolbar;

    private ImageView imgService;

    private MaterialButton btnSave;
    private MaterialButton btnCancel;
    private MaterialButton btnPreviewImage;

    private TextInputEditText[] inputFields;

    private TextInputLayout[] inputLayouts;

    private SessionManager sessionManager;

    private SessionManager.SessionSnapshot screenSession;

    @Nullable
    private ServiceResponse originalService;

    @Nullable
    private String[] pendingDraft;

    @Nullable
    private String[] pendingBaseline;

    @Nullable
    private Call imageCall;

    private String[] initialValues = {
            "", "", "", "", ""
    };

    private String serviceId = "";

    private boolean isEditMode;
    private boolean isFormReady;
    private boolean isSaving;
    private boolean isImageLoading;
    private boolean isBindingForm;
    private boolean isRedirectingToLogin;
    private boolean saveResultUnconfirmed;

    private int requestVersion;

    private enum FormState {
        LOADING,
        CONTENT,
        ERROR
    }

    @Override
    protected void onCreate(
            @Nullable Bundle savedInstanceState
    ) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);

        screenSession =
                sessionManager.getSessionSnapshot();

        if (!hasValidAdminSession()) {
            openLogin();
            return;
        }

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_admin_service_form
        );

        setupWindowInsets();

        initViews();

        readFormMode();

        setupFormMode();

        restoreSavedDraft(savedInstanceState);

        setupListeners();

        setupBackHandler();

        loadFormData();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (!isFinishing()
                && !isDestroyed()
                && !isRedirectingToLogin) {

            ensureAdminSession();
        }
    }

    private void setupWindowInsets() {

        View root = view(
                R.id.adminServiceFormRoot
        );

        int left = root.getPaddingLeft();
        int top = root.getPaddingTop();
        int right = root.getPaddingRight();
        int bottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (v, windowInsets) -> {

                    Insets insets = windowInsets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
                                    | WindowInsetsCompat.Type.ime()
                    );

                    v.setPadding(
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

        toolbar = findViewById(
                R.id.toolbarAdminServiceForm
        );

        imgService = findViewById(
                R.id.imgAdminServiceFormImage
        );

        btnSave = findViewById(
                R.id.btnAdminServiceFormSave
        );

        btnCancel = findViewById(
                R.id.btnAdminServiceFormCancel
        );

        btnPreviewImage = findViewById(
                R.id.btnAdminServiceFormPreviewImage
        );

        inputFields = new TextInputEditText[] {
                findViewById(
                        R.id.edtAdminServiceFormName
                ),
                findViewById(
                        R.id.edtAdminServiceFormPrice
                ),
                findViewById(
                        R.id.edtAdminServiceFormDuration
                ),
                findViewById(
                        R.id.edtAdminServiceFormDescription
                ),
                findViewById(
                        R.id.edtAdminServiceFormImageUrl
                )
        };

        inputLayouts = new TextInputLayout[] {
                findViewById(
                        R.id.tilAdminServiceFormName
                ),
                findViewById(
                        R.id.tilAdminServiceFormPrice
                ),
                findViewById(
                        R.id.tilAdminServiceFormDuration
                ),
                findViewById(
                        R.id.tilAdminServiceFormDescription
                ),
                findViewById(
                        R.id.tilAdminServiceFormImageUrl
                )
        };

        for (TextInputEditText field : inputFields) {

            field.setSaveEnabled(false);
        }

        for (TextInputLayout layout : inputLayouts) {

            layout.setSaveEnabled(false);
        }
    }

    private void readFormMode() {

        Intent intent = getIntent();

        isEditMode = intent != null
                && intent.hasExtra(EXTRA_SERVICE_ID);

        serviceId = isEditMode
                ? safeText(
                intent.getStringExtra(
                        EXTRA_SERVICE_ID
                )
        )
                : "";
    }

    private void setupFormMode() {

        toolbar.setTitle(
                isEditMode
                        ? "Chỉnh sửa dịch vụ"
                        : "Thêm dịch vụ"
        );

        text(
                R.id.txtAdminServiceFormHeading
        ).setText(
                isEditMode
                        ? "Chỉnh sửa dịch vụ"
                        : "Thêm dịch vụ mới"
        );

        text(
                R.id.txtAdminServiceFormSubtitle
        ).setText(
                isEditMode
                        ? "Cập nhật thông tin, giá "
                          + "và thời lượng dịch vụ."
                        : "Nhập thông tin để tạo "
                          + "dịch vụ mới cho salon."
        );

        visible(
                R.id.layoutAdminServiceFormCreateStatus,
                false
        );

        visible(
                R.id.layoutAdminServiceFormEditStatus,
                isEditMode
        );

        visible(
                R.id.cardAdminServiceFormBookingNote,
                isEditMode
        );

        text(
                R.id.txtAdminServiceFormNote
        ).setText(
                isEditMode
                        ? "Mã dịch vụ không thể thay đổi. "
                          + "Trạng thái được quản lý tại "
                          + "màn hình chi tiết dịch vụ."
                        : "Mã dịch vụ được hệ thống tự động tạo. "
                          + "Sau khi lưu, Admin có thể "
                          + "phân công dịch vụ cho các Barber."
        );
    }

    private void setupListeners() {

        toolbar.setNavigationOnClickListener(
                v -> attemptToLeave()
        );

        btnCancel.setOnClickListener(
                v -> attemptToLeave()
        );

        btnSave.setOnClickListener(
                v -> validateAndSave()
        );

        view(
                R.id.btnAdminServiceFormRetry
        ).setOnClickListener(
                v -> loadFormData()
        );

        btnPreviewImage.setOnClickListener(
                v -> previewImage()
        );

        for (int i = 0; i < inputFields.length; i++) {

            final int fieldIndex = i;

            inputFields[i].addTextChangedListener(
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
                            if (isBindingForm) {
                                return;
                            }

                            inputLayouts[fieldIndex]
                                    .setError(null);

                            if (fieldIndex == FIELD_PRICE) {

                                updatePricePreview();
                            }

                            if (fieldIndex == FIELD_IMAGE) {

                                cancelImageRequest();

                                showDefaultImage();

                                showImageMessage(
                                        "",
                                        R.color.text_secondary
                                );

                                updateActionState();
                            }

                            if (fieldIndex == FIELD_PRICE
                                    || fieldIndex == FIELD_DURATION) {

                                updateBookingNote();
                            }
                        }

                        @Override
                        public void afterTextChanged(
                                Editable editable
                        ) {
                        }
                    }
            );
        }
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

    private void loadFormData() {

        if (isFinishing()
                || isDestroyed()
                || isSaving
                || !ensureAdminSession()) {

            return;
        }

        if (isFormReady) {

            pendingDraft = captureFormValues();

            pendingBaseline = initialValues.clone();
        }

        int version = ++requestVersion;

        cancelImageRequest();

        originalService = null;

        showFormState(
                FormState.LOADING
        );

        if (!isEditMode) {

            prepareForm(null);

            return;
        }

        if (!isValidUuid(serviceId)) {

            showLoadError(
                    "Không tìm thấy ID dịch vụ hợp lệ."
            );

            return;
        }

        AdminServiceRemoteRepository.getServiceById(
                this,
                serviceId,
                new AdminServiceRemoteRepository
                        .ResultCallback<ServiceResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull ServiceResponse service
                    ) {
                        if (!canHandleResult(version)) {
                            return;
                        }

                        if (!serviceId.equalsIgnoreCase(
                                service.getId()
                        )) {

                            showLoadError(
                                    "Thông tin dịch vụ trả về "
                                            + "không chính xác."
                            );

                            return;
                        }

                        prepareForm(service);
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canHandleResult(version)) {
                            return;
                        }

                        showLoadError(message);
                    }
                }
        );
    }

    private void prepareForm(
            @Nullable ServiceResponse service
    ) {
        originalService = service;

        if (service == null) {

            initialValues = new String[] {
                    "", "", "", "", ""
            };

        } else {

            initialValues = new String[] {
                    safeText(service.getName()),
                    String.valueOf(service.getPrice()),
                    String.valueOf(
                            service.getDurationMinutes()
                    ),
                    safeText(service.getDescription()),
                    safeText(service.getImageUrl())
            };

            bindCurrentStatus(
                    service.getStatus()
            );
        }

        String[] formValues =
                initialValues.clone();

        boolean hasConcurrentChanges = false;

        if (pendingDraft != null
                && pendingDraft.length == 5) {

            if (pendingBaseline != null
                    && pendingBaseline.length == 5) {

                for (int i = 0; i < 5; i++) {

                    boolean userChangedField =
                            !sameFieldValue(
                                    i,
                                    pendingDraft[i],
                                    pendingBaseline[i]
                            );

                    if (!userChangedField) {
                        continue;
                    }

                    if (!sameFieldValue(
                            i,
                            initialValues[i],
                            pendingBaseline[i]
                    )
                            && !sameFieldValue(
                            i,
                            initialValues[i],
                            pendingDraft[i]
                    )) {

                        hasConcurrentChanges = true;
                    }

                    formValues[i] =
                            safeText(pendingDraft[i]);
                }

            } else {

                formValues = pendingDraft.clone();
            }
        }

        pendingDraft = null;

        pendingBaseline = null;

        setFormValues(formValues);

        clearErrors();

        showFormState(
                FormState.CONTENT
        );

        updatePricePreview();

        updateBookingNote();

        showDefaultImage();

        if (!readField(FIELD_IMAGE).isEmpty()) {

            previewImage();
        }

        if (saveResultUnconfirmed) {

            showFormError(
                    "Yêu cầu lưu trước đó chưa được xác nhận. "
                            + "Vui lòng kiểm tra dữ liệu trên hệ thống "
                            + "trước khi gửi lại."
            );

        } else if (hasConcurrentChanges) {

            showFormError(
                    "Dữ liệu dịch vụ đã thay đổi trên hệ thống "
                            + "trong khi biểu mẫu được khôi phục. "
                            + "Vui lòng kiểm tra lại nội dung "
                            + "trước khi lưu."
            );
        }
    }

    private void setFormValues(
            @NonNull String[] values
    ) {
        if (values.length != 5) {
            return;
        }

        isBindingForm = true;

        try {

            for (int i = 0; i < 5; i++) {

                inputFields[i].setText(
                        safeText(values[i])
                );
            }

        } finally {

            isBindingForm = false;
        }
    }

    private void bindCurrentStatus(
            @Nullable String status
    ) {
        String label;

        int colorResource;

        if (AdminServiceRemoteRepository
                .STATUS_ACTIVE.equals(status)) {

            label = "Đang hoạt động";

            colorResource =
                    R.color.status_completed;

        } else if (AdminServiceRemoteRepository
                .STATUS_INACTIVE.equals(status)) {

            label = "Ngừng hoạt động";

            colorResource =
                    R.color.status_cancelled;

        } else {

            label = "Chưa xác định";

            colorResource =
                    R.color.text_secondary;
        }

        TextView statusText = text(
                R.id.txtAdminServiceFormCurrentStatus
        );

        statusText.setText(label);

        statusText.setTextColor(
                color(colorResource)
        );
    }

    private void updatePricePreview() {

        TextView preview = text(
                R.id.txtAdminServiceFormPricePreview
        );

        Long price = parsePrice(
                readField(FIELD_PRICE)
        );

        if (price == null) {

            preview.setText("");

            preview.setVisibility(View.GONE);

            return;
        }

        preview.setText(
                "Giá dịch vụ: " + formatPrice(price)
        );

        preview.setVisibility(
                View.VISIBLE
        );
    }

    private void updateBookingNote() {

        if (!isEditMode || originalService == null) {

            visible(
                    R.id.cardAdminServiceFormBookingNote,
                    false
            );

            return;
        }

        visible(
                R.id.cardAdminServiceFormBookingNote,
                true
        );

        Long price = parsePrice(
                readField(FIELD_PRICE)
        );

        Integer duration = parseDuration(
                readField(FIELD_DURATION)
        );

        boolean priceChanged =
                price != null
                        && price.longValue()
                        != originalService.getPrice();

        boolean durationChanged =
                duration != null
                        && duration.intValue()
                        != originalService.getDurationMinutes();

        TextView note = text(
                R.id.txtAdminServiceFormBookingNote
        );

        if (priceChanged || durationChanged) {

            note.setText(
                    "Bạn đang thay đổi giá hoặc thời lượng. "
                            + "Backend sẽ kiểm tra các lịch hẹn "
                            + "chưa hoàn thành liên quan "
                            + "trước khi cho phép cập nhật."
            );

        } else {

            note.setText(
                    "Giá và thời lượng hiện chưa thay đổi. "
                            + "Hệ thống sẽ kiểm tra lịch hẹn "
                            + "nếu bạn thay đổi những thông tin này."
            );
        }
    }

    private void validateAndSave() {

        if (!isFormReady
                || isSaving
                || !ensureAdminSession()) {

            return;
        }

        clearErrors();

        String[] values = captureFormValues();

        if (!validateInput(values)) {
            return;
        }

        long price = Long.parseLong(
                values[FIELD_PRICE]
        );

        int duration = Integer.parseInt(
                values[FIELD_DURATION]
        );

        boolean pricingChanged = false;

        if (isEditMode) {

            if (originalService == null) {

                showFormError(
                        "Không tìm thấy dữ liệu dịch vụ "
                                + "cần chỉnh sửa."
                );

                return;
            }

            if (!hasChanges(values, initialValues)) {

                Toast.makeText(
                        this,
                        "Bạn chưa thay đổi thông tin dịch vụ.",
                        Toast.LENGTH_SHORT
                ).show();

                return;
            }

            pricingChanged =
                    price != originalService.getPrice()
                            || duration
                            != originalService.getDurationMinutes();
        }

        if (pricingChanged || saveResultUnconfirmed) {

            showSaveConfirmation(
                    values,
                    price,
                    duration,
                    pricingChanged
            );

            return;
        }

        submitService(values, price, duration);
    }

    private boolean validateInput(
            @NonNull String[] values
    ) {
        String name = values[FIELD_NAME];

        String description = values[FIELD_DESCRIPTION];

        String imageUrl = values[FIELD_IMAGE];

        boolean valid = true;

        if (name.length() < 2
                || name.length() > 120
                || name.indexOf('\u0000') >= 0) {

            inputLayouts[FIELD_NAME].setError(
                    "Tên dịch vụ phải từ 2 đến 120 ký tự."
            );

            valid = false;
        }

        if (parsePrice(values[FIELD_PRICE]) == null) {

            inputLayouts[FIELD_PRICE].setError(
                    "Giá phải là số nguyên từ 0 "
                            + "đến 1.000.000.000 VNĐ."
            );

            valid = false;
        }

        if (parseDuration(values[FIELD_DURATION]) == null) {

            inputLayouts[FIELD_DURATION].setError(
                    "Thời lượng phải là số nguyên "
                            + "từ 1 đến 480 phút."
            );

            valid = false;
        }

        if (description.length() > 1000
                || description.indexOf('\u0000') >= 0) {

            inputLayouts[FIELD_DESCRIPTION].setError(
                    "Mô tả phải hợp lệ "
                            + "và không vượt quá 1000 ký tự."
            );

            valid = false;
        }

        if (!isValidImageUrl(imageUrl)) {

            inputLayouts[FIELD_IMAGE].setError(
                    "URL hình ảnh phải là HTTP hoặc HTTPS "
                            + "và không vượt quá 2048 ký tự."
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

                return;
            }
        }
    }

    private void showSaveConfirmation(
            @NonNull String[] values,
            long price,
            int duration,
            boolean pricingChanged
    ) {
        StringBuilder message =
                new StringBuilder();

        if (saveResultUnconfirmed) {

            message.append(
                    "Kết quả yêu cầu lưu trước đó "
                            + "chưa được xác nhận. "
                            + "Hãy kiểm tra dữ liệu trên hệ thống "
                            + "trước khi gửi lại yêu cầu."
            );
        }

        if (pricingChanged && originalService != null) {

            if (message.length() > 0) {

                message.append("\n\n");
            }

            message.append(
                    "Thông tin thay đổi:"
            );

            if (price != originalService.getPrice()) {

                message.append("\n\nGiá dịch vụ: ")
                        .append(
                                formatPrice(
                                        originalService.getPrice()
                                )
                        )
                        .append(" → ")
                        .append(formatPrice(price));
            }

            if (duration
                    != originalService.getDurationMinutes()) {

                message.append("\n\nThời lượng: ")
                        .append(
                                originalService.getDurationMinutes()
                        )
                        .append(" phút → ")
                        .append(duration)
                        .append(" phút");
            }

            message.append(
                    "\n\nBackend sẽ kiểm tra "
                            + "các lịch hẹn chưa hoàn thành "
                            + "trước khi cho phép cập nhật."
            );
        }

        int version = requestVersion;

        new MaterialAlertDialogBuilder(this)
                .setTitle(
                        saveResultUnconfirmed
                                ? "Xác nhận gửi lại yêu cầu"
                                : "Xác nhận thay đổi dịch vụ"
                )
                .setMessage(
                        message.toString()
                )
                .setNegativeButton(
                        "Hủy",
                        (dialog, which) -> dialog.dismiss()
                )
                .setPositiveButton(
                        "Xác nhận lưu",
                        (dialog, which) -> {

                            if (!canHandleResult(version)
                                    || isSaving
                                    || !isFormReady) {

                                return;
                            }

                            if (!Arrays.equals(
                                    values,
                                    captureFormValues()
                            )) {

                                validateAndSave();

                                return;
                            }

                            submitService(
                                    values,
                                    price,
                                    duration
                            );
                        }
                )
                .show();
    }

    private void submitService(
            @NonNull String[] values,
            long price,
            int duration
    ) {
        if (!isFormReady
                || isSaving
                || !ensureAdminSession()) {

            return;
        }

        if (isEditMode && originalService == null) {

            return;
        }

        String updatedName = values[FIELD_NAME];

        String updatedDescription =
                values[FIELD_DESCRIPTION];

        String updatedImageUrl =
                values[FIELD_IMAGE];

        Integer updatedDuration = duration;

        Long updatedPrice = price;

        if (isEditMode) {

            if (updatedName.equals(
                    safeText(originalService.getName())
            )) {

                updatedName = null;
            }

            if (updatedDescription.equals(
                    safeText(
                            originalService.getDescription()
                    )
            )) {

                updatedDescription = null;
            }

            if (updatedImageUrl.equals(
                    safeText(
                            originalService.getImageUrl()
                    )
            )) {

                updatedImageUrl = null;
            }

            if (duration
                    == originalService.getDurationMinutes()) {

                updatedDuration = null;
            }

            if (price == originalService.getPrice()) {

                updatedPrice = null;
            }

            if (updatedName == null
                    && updatedDescription == null
                    && updatedImageUrl == null
                    && updatedDuration == null
                    && updatedPrice == null) {

                Toast.makeText(
                        this,
                        "Không có thông tin cần cập nhật.",
                        Toast.LENGTH_SHORT
                ).show();

                return;
            }
        }

        int version = ++requestVersion;

        cancelImageRequest();

        isSaving = true;

        saveResultUnconfirmed = true;

        updateActionState();

        AdminServiceRemoteRepository
                .ResultCallback<ServiceResponse> callback =
                new AdminServiceRemoteRepository
                        .ResultCallback<ServiceResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull ServiceResponse service
                    ) {
                        if (!canHandleResult(version)) {
                            return;
                        }

                        isSaving = false;

                        if (!isValidUuid(service.getId())
                                || (
                                isEditMode
                                        && !serviceId.equalsIgnoreCase(
                                        service.getId()
                                )
                        )) {

                            updateActionState();

                            showSaveError(
                                    "Không thể xác nhận dịch vụ "
                                            + "đã được lưu."
                            );

                            return;
                        }

                        saveResultUnconfirmed = false;

                        handleSaveSuccess(service);
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canHandleResult(version)) {
                            return;
                        }

                        isSaving = false;

                        updateActionState();

                        showSaveError(message);
                    }
                };

        if (isEditMode) {

            AdminServiceRemoteRepository.updateService(
                    this,
                    serviceId,
                    updatedName,
                    updatedDescription,
                    updatedDuration,
                    updatedPrice,
                    updatedImageUrl,
                    callback
            );

        } else {

            AdminServiceRemoteRepository.createService(
                    this,
                    values[FIELD_NAME],
                    values[FIELD_DESCRIPTION],
                    duration,
                    price,
                    values[FIELD_IMAGE],
                    callback
            );
        }
    }

    private void handleSaveSuccess(
            @NonNull ServiceResponse service
    ) {
        originalService = service;

        initialValues = captureFormValues();

        Toast.makeText(
                this,
                isEditMode
                        ? "Đã cập nhật dịch vụ thành công."
                        : "Đã thêm dịch vụ thành công.",
                Toast.LENGTH_SHORT
        ).show();

        Intent resultIntent = new Intent();

        resultIntent.putExtra(
                EXTRA_SERVICE_ID,
                service.getId()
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
        String error = displayText(
                message,
                "Không thể xác nhận kết quả lưu dịch vụ."
        );

        showFormError(error);

        new MaterialAlertDialogBuilder(this)
                .setTitle(
                        "Không thể xác nhận lưu dịch vụ"
                )
                .setMessage(
                        error
                                + "\n\n"
                                + "Thông tin bạn đã nhập "
                                + "vẫn được giữ lại."
                                + "\n\n"
                                + "Nếu yêu cầu bị gián đoạn, "
                                + "vui lòng kiểm tra dữ liệu "
                                + "trên hệ thống trước khi lưu lại."
                )
                .setNegativeButton(
                        "Tiếp tục chỉnh sửa",
                        (dialog, which) -> dialog.dismiss()
                )
                .setPositiveButton(
                        isEditMode
                                ? "Tải lại dữ liệu"
                                : "Về danh sách",
                        (dialog, which) -> {

                            if (isEditMode) {

                                loadFormData();

                            } else {

                                attemptToLeave();
                            }
                        }
                )
                .show();
    }

    private void showFormState(
            @NonNull FormState state
    ) {
        isFormReady =
                state == FormState.CONTENT;

        visible(
                R.id.scrollAdminServiceFormContent,
                isFormReady
        );

        visible(
                R.id.layoutAdminServiceFormActions,
                isFormReady
        );

        visible(
                R.id.layoutAdminServiceFormLoading,
                state == FormState.LOADING
        );

        visible(
                R.id.layoutAdminServiceFormError,
                state == FormState.ERROR
        );

        view(
                R.id.btnAdminServiceFormRetry
        ).setEnabled(
                state != FormState.LOADING
        );

        updateActionState();
    }

    private void updateActionState() {

        boolean canEdit =
                isFormReady && !isSaving;

        for (int i = 0; i < inputFields.length; i++) {

            inputLayouts[i].setEnabled(canEdit);

            inputFields[i].setEnabled(canEdit);
        }

        btnSave.setEnabled(canEdit);

        btnCancel.setEnabled(!isSaving);

        btnSave.setText(
                isSaving
                        ? "Đang lưu..."
                        : isEditMode
                          ? "Lưu thay đổi"
                          : "Thêm dịch vụ"
        );

        btnPreviewImage.setEnabled(
                canEdit
                        && !isImageLoading
                        && !readField(FIELD_IMAGE).isEmpty()
        );

        visible(
                R.id.progressAdminServiceFormSaving,
                isSaving
        );

        visible(
                R.id.progressAdminServiceFormImage,
                isImageLoading
        );
    }

    private void clearErrors() {

        for (TextInputLayout layout : inputLayouts) {

            layout.setError(null);
        }

        text(
                R.id.txtAdminServiceFormError
        ).setText("");

        visible(
                R.id.txtAdminServiceFormError,
                false
        );
    }

    private void showFormError(
            @NonNull String message
    ) {
        text(
                R.id.txtAdminServiceFormError
        ).setText(message);

        visible(
                R.id.txtAdminServiceFormError,
                true
        );
    }

    private void showLoadError(
            @Nullable String message
    ) {
        text(
                R.id.txtAdminServiceFormLoadError
        ).setText(
                displayText(
                        message,
                        "Không thể tải biểu mẫu dịch vụ. "
                                + "Vui lòng thử lại."
                )
        );

        showFormState(
                FormState.ERROR
        );
    }

    private void previewImage() {

        if (!isFormReady
                || isSaving
                || !ensureAdminSession()) {

            return;
        }

        cancelImageRequest();

        showDefaultImage();

        String imageUrl =
                readField(FIELD_IMAGE);

        inputLayouts[FIELD_IMAGE].setError(null);

        if (imageUrl.isEmpty()) {

            showImageMessage(
                    "Đang sử dụng hình ảnh mặc định.",
                    R.color.text_secondary
            );

            updateActionState();

            return;
        }

        if (!isValidImageUrl(imageUrl)) {

            inputLayouts[FIELD_IMAGE].setError(
                    "Đường dẫn hình ảnh không hợp lệ."
            );

            updateActionState();

            return;
        }

        HttpUrl url = HttpUrl.parse(imageUrl);

        if (url == null) {

            inputLayouts[FIELD_IMAGE].setError(
                    "Không thể xử lý URL hình ảnh."
            );

            updateActionState();

            return;
        }

        int version = requestVersion;

        isImageLoading = true;

        showImageMessage(
                "Đang tải hình ảnh...",
                R.color.text_secondary
        );

        updateActionState();

        try {

            Request request =
                    new Request.Builder()
                            .url(url)
                            .get()
                            .build();

            imageCall =
                    IMAGE_CLIENT.newCall(request);

            imageCall.enqueue(
                    new Callback() {

                        @Override
                        public void onFailure(
                                @NonNull Call call,
                                @NonNull IOException exception
                        ) {
                            runOnUiThread(() -> {

                                if (!canHandleImageResult(
                                        call,
                                        version,
                                        imageUrl
                                )) {

                                    return;
                                }

                                handleImageResult(null);
                            });
                        }

                        @Override
                        public void onResponse(
                                @NonNull Call call,
                                @NonNull Response response
                        ) {
                            Bitmap bitmap = null;

                            try (Response result = response) {

                                if (result.isSuccessful()
                                        && !call.isCanceled()) {

                                    bitmap = decodeImage(
                                            result.body()
                                    );
                                }

                            } catch (
                                    IOException
                                    | RuntimeException exception
                            ) {

                                bitmap = null;
                            }

                            Bitmap loadedBitmap = bitmap;

                            runOnUiThread(() -> {

                                if (!canHandleImageResult(
                                        call,
                                        version,
                                        imageUrl
                                )) {

                                    return;
                                }

                                handleImageResult(
                                        loadedBitmap
                                );
                            });
                        }
                    }
            );

        } catch (RuntimeException exception) {

            cancelImageRequest();

            handleImageResult(null);
        }
    }

    private boolean canHandleImageResult(
            @NonNull Call call,
            int version,
            @NonNull String requestedUrl
    ) {
        return imageCall == call
                && !call.isCanceled()
                && canHandleResult(version)
                && isFormReady
                && !isSaving
                && requestedUrl.equals(
                readField(FIELD_IMAGE)
        );
    }

    private void handleImageResult(
            @Nullable Bitmap bitmap
    ) {
        imageCall = null;

        isImageLoading = false;

        if (bitmap == null) {

            showDefaultImage();

            showImageMessage(
                    "Không thể tải hình ảnh. "
                            + "Vui lòng kiểm tra URL.",
                    R.color.error
            );

        } else {

            showLoadedImage(bitmap);

            showImageMessage(
                    "Đã tải hình ảnh thành công.",
                    R.color.status_completed
            );
        }

        updateActionState();
    }

    private void showImageMessage(
            @NonNull String message,
            int colorResource
    ) {
        TextView messageText = text(
                R.id.txtAdminServiceFormImageMessage
        );

        messageText.setText(message);

        messageText.setTextColor(
                color(colorResource)
        );

        messageText.setVisibility(
                message.isEmpty()
                        ? View.GONE
                        : View.VISIBLE
        );
    }

    private void showDefaultImage() {

        int padding = dp(24);

        imgService.setPadding(
                padding,
                padding,
                padding,
                padding
        );

        imgService.setScaleType(
                ImageView.ScaleType.FIT_CENTER
        );

        imgService.setImageTintList(null);

        imgService.setImageResource(
                R.drawable.ic_splash_scissors
        );

        imgService.setColorFilter(
                color(R.color.primary)
        );
    }

    private void showLoadedImage(
            @NonNull Bitmap bitmap
    ) {
        imgService.clearColorFilter();

        imgService.setImageTintList(null);

        imgService.setPadding(
                0, 0, 0, 0
        );

        imgService.setScaleType(
                ImageView.ScaleType.CENTER_CROP
        );

        imgService.setImageBitmap(bitmap);
    }

    @Nullable
    private static Bitmap decodeImage(
            @Nullable ResponseBody body
    ) throws IOException {

        if (body == null
                || body.contentLength() > MAX_IMAGE_BYTES) {

            return null;
        }

        byte[] imageBytes;

        try (
                InputStream input = body.byteStream();

                ByteArrayOutputStream output =
                        new ByteArrayOutputStream()
        ) {
            byte[] buffer = new byte[8192];

            int bytesRead;

            int totalBytes = 0;

            while ((bytesRead = input.read(buffer)) != -1) {

                totalBytes += bytesRead;

                if (totalBytes > MAX_IMAGE_BYTES) {

                    return null;
                }

                output.write(
                        buffer,
                        0,
                        bytesRead
                );
            }

            imageBytes = output.toByteArray();
        }

        BitmapFactory.Options bounds =
                new BitmapFactory.Options();

        bounds.inJustDecodeBounds = true;

        BitmapFactory.decodeByteArray(
                imageBytes,
                0,
                imageBytes.length,
                bounds
        );

        if (bounds.outWidth <= 0
                || bounds.outHeight <= 0
                || bounds.outWidth > 8192
                || bounds.outHeight > 8192) {

            return null;
        }

        int sampleSize = 1;

        while (
                Math.max(
                        bounds.outWidth,
                        bounds.outHeight
                ) / sampleSize > 512
        ) {

            sampleSize *= 2;
        }

        BitmapFactory.Options options =
                new BitmapFactory.Options();

        options.inSampleSize = sampleSize;

        options.inPreferredConfig =
                Bitmap.Config.ARGB_8888;

        return BitmapFactory.decodeByteArray(
                imageBytes,
                0,
                imageBytes.length,
                options
        );
    }

    private void cancelImageRequest() {

        Call currentCall = imageCall;

        imageCall = null;

        isImageLoading = false;

        if (currentCall != null) {

            currentCall.cancel();
        }
    }

    private boolean isValidImageUrl(
            @NonNull String value
    ) {
        if (value.isEmpty()) {
            return true;
        }

        if (value.length() > 2048
                || value.indexOf('\u0000') >= 0
                || value.matches(".*\\s.*")) {

            return false;
        }

        try {

            HttpUrl url = HttpUrl.parse(value);

            return url != null
                    && !url.host().isEmpty()
                    && (
                    "http".equalsIgnoreCase(url.scheme())
                            || "https".equalsIgnoreCase(url.scheme())
            );

        } catch (RuntimeException exception) {

            return false;
        }
    }

    @Nullable
    private Long parsePrice(
            @NonNull String value
    ) {
        if (!value.matches("[0-9]{1,10}")) {

            return null;
        }

        try {

            long price = Long.parseLong(value);

            return price >= 0 && price <= MAX_PRICE
                    ? price
                    : null;

        } catch (NumberFormatException exception) {

            return null;
        }
    }

    @Nullable
    private Integer parseDuration(
            @NonNull String value
    ) {
        if (!value.matches("[0-9]{1,3}")) {

            return null;
        }

        try {

            int duration = Integer.parseInt(value);

            return duration >= 1
                    && duration <= MAX_DURATION
                    ? duration
                    : null;

        } catch (NumberFormatException exception) {

            return null;
        }
    }

    @NonNull
    private String formatPrice(long price) {

        return NumberFormat
                .getIntegerInstance(VIETNAM_LOCALE)
                .format(price) + "đ";
    }

    private boolean sameFieldValue(
            int field,
            @Nullable String first,
            @Nullable String second
    ) {
        String a = safeText(first);

        String b = safeText(second);

        if (a.equals(b)) {
            return true;
        }

        if (field == FIELD_PRICE) {

            Long firstPrice = parsePrice(a);

            Long secondPrice = parsePrice(b);

            return firstPrice != null
                    && firstPrice.equals(secondPrice);
        }

        if (field == FIELD_DURATION) {

            Integer firstDuration = parseDuration(a);

            Integer secondDuration = parseDuration(b);

            return firstDuration != null
                    && firstDuration.equals(secondDuration);
        }

        return false;
    }

    private boolean hasChanges(
            @NonNull String[] values,
            @NonNull String[] baseline
    ) {
        if (values.length != baseline.length) {

            return true;
        }

        for (int i = 0; i < values.length; i++) {

            if (!sameFieldValue(
                    i,
                    values[i],
                    baseline[i]
            )) {

                return true;
            }
        }

        return false;
    }

    private boolean hasUnsavedChanges() {

        if (isFormReady) {

            return hasChanges(
                    captureFormValues(),
                    initialValues
            );
        }

        if (pendingDraft != null) {

            String[] baseline =
                    pendingBaseline == null
                            ? initialValues
                            : pendingBaseline;

            return hasChanges(
                    pendingDraft,
                    baseline
            );
        }

        return false;
    }

    private void attemptToLeave() {

        if (isSaving) {

            Toast.makeText(
                    this,
                    "Đang lưu dịch vụ, vui lòng không thoát.",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        if (!hasUnsavedChanges()
                && !saveResultUnconfirmed) {

            finish();

            return;
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle(
                        "Rời khỏi biểu mẫu?"
                )
                .setMessage(
                        "Thông tin bạn đã nhập "
                                + "chưa được lưu hoặc chưa được xác nhận. "
                                + "Bạn có muốn thoát không?"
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

    @NonNull
    private String[] captureFormValues() {

        return new String[] {
                readField(FIELD_NAME),
                readField(FIELD_PRICE),
                readField(FIELD_DURATION),
                readField(FIELD_DESCRIPTION),
                readField(FIELD_IMAGE)
        };
    }

    @NonNull
    private String readField(int fieldIndex) {

        TextInputEditText editText =
                inputFields[fieldIndex];

        return editText.getText() == null
                ? ""
                : editText.getText()
                .toString()
                .trim();
    }

    private void restoreSavedDraft(
            @Nullable Bundle savedInstanceState
    ) {
        if (savedInstanceState == null
                || screenSession == null) {

            return;
        }

        if (!Objects.equals(
                screenSession.getGeneration(),
                savedInstanceState.getString(
                        STATE_SESSION
                )
        )) {

            return;
        }

        if (!Objects.equals(
                serviceId,
                savedInstanceState.getString(
                        STATE_SERVICE_ID,
                        ""
                )
        )) {

            return;
        }

        String[] savedDraft =
                savedInstanceState.getStringArray(
                        STATE_DRAFT
                );

        String[] savedBaseline =
                savedInstanceState.getStringArray(
                        STATE_BASELINE
                );

        if (savedDraft != null
                && savedDraft.length == 5) {

            pendingDraft = savedDraft;
        }

        if (savedBaseline != null
                && savedBaseline.length == 5) {

            pendingBaseline = savedBaseline;
        }

        saveResultUnconfirmed =
                savedInstanceState.getBoolean(
                        STATE_UNCONFIRMED,
                        false
                );
    }

    private boolean canHandleResult(
            int version
    ) {
        return !isFinishing()
                && !isDestroyed()
                && !isRedirectingToLogin
                && version == requestVersion
                && ensureAdminSession();
    }

    private boolean hasValidAdminSession() {

        return sessionManager != null
                && screenSession != null
                && screenSession.isAuthenticated()
                && SessionManager.ROLE_ADMIN.equals(
                screenSession.getUserRole()
        )
                && sessionManager.isAdmin()
                && sessionManager.hasAuthenticatedSession()
                && sessionManager.isCurrentSession(
                screenSession
        )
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

        cancelImageRequest();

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

    private boolean isValidUuid(
            @Nullable String value
    ) {
        return value != null
                && UUID_PATTERN.matcher(value).matches();
    }

    @NonNull
    private String safeText(
            @Nullable String value
    ) {
        return value == null
                ? ""
                : value.trim();
    }

    @NonNull
    private String displayText(
            @Nullable String value,
            @NonNull String fallback
    ) {
        String normalized =
                safeText(value);

        return normalized.isEmpty()
                ? fallback
                : normalized;
    }

    private View view(int resourceId) {

        return findViewById(resourceId);
    }

    private TextView text(int resourceId) {

        return findViewById(resourceId);
    }

    private void visible(
            int resourceId,
            boolean visible
    ) {
        view(resourceId).setVisibility(
                visible
                        ? View.VISIBLE
                        : View.GONE
        );
    }

    private int color(int resourceId) {

        return ContextCompat.getColor(
                this,
                resourceId
        );
    }

    private int dp(float value) {

        return Math.round(
                value * getResources()
                        .getDisplayMetrics().density
        );
    }

    @Override
    protected void onSaveInstanceState(
            @NonNull Bundle outState
    ) {
        super.onSaveInstanceState(outState);

        if (screenSession == null
                || !hasValidAdminSession()) {

            return;
        }

        outState.putString(
                STATE_SESSION,
                screenSession.getGeneration()
        );

        outState.putString(
                STATE_SERVICE_ID,
                serviceId
        );

        if (isFormReady) {

            outState.putStringArray(
                    STATE_DRAFT,
                    captureFormValues()
            );

            outState.putStringArray(
                    STATE_BASELINE,
                    initialValues.clone()
            );

        } else if (pendingDraft != null) {

            outState.putStringArray(
                    STATE_DRAFT,
                    pendingDraft
            );

            outState.putStringArray(
                    STATE_BASELINE,
                    pendingBaseline
            );
        }

        outState.putBoolean(
                STATE_UNCONFIRMED,
                isSaving || saveResultUnconfirmed
        );
    }

    @Override
    protected void onDestroy() {

        ++requestVersion;

        cancelImageRequest();

        super.onDestroy();
    }
}
