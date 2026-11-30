
package com.example.barber_shop.ui.admin.service;

import android.app.Activity;
import android.content.Intent;
import android.content.res.Resources;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.ImageView;
import android.widget.ProgressBar;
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
import androidx.core.widget.NestedScrollView;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.model.SalonService;
import com.example.barber_shop.data.repository.ServiceRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Pattern;

public class AdminServiceFormActivity extends AppCompatActivity {

    public static final String EXTRA_SERVICE_ID =
            AdminServiceDetailActivity.EXTRA_SERVICE_ID;

    private static final String TAG = "AdminServiceFormActivity";
    private static final String STATE_DRAFT = "state_admin_service_form_draft";
    private static final String STATE_CODE = "state_admin_service_form_code";
    private static final String STATE_NAME = "state_admin_service_form_name";
    private static final String STATE_CATEGORY = "state_admin_service_form_category";
    private static final String STATE_PRICE = "state_admin_service_form_price";
    private static final String STATE_DURATION = "state_admin_service_form_duration";
    private static final String STATE_DESCRIPTION = "state_admin_service_form_description";
    private static final String STATE_STATUS = "state_admin_service_form_status";

    private static final Pattern SERVICE_ID_PATTERN =
            Pattern.compile("^[A-Za-z0-9_-]{3,30}$");

    private MaterialToolbar toolbarAdminServiceForm;
    private NestedScrollView scrollAdminServiceFormContent;
    private ImageView imgAdminServiceFormImage;
    private TextView txtAdminServiceFormHeading;
    private TextView txtAdminServiceFormSubtitle;
    private TextView txtAdminServiceFormCurrentStatus;
    private TextView txtAdminServiceFormError;
    private TextView txtAdminServiceFormLoadError;

    private TextInputLayout tilAdminServiceFormCode;
    private TextInputLayout tilAdminServiceFormName;
    private TextInputLayout tilAdminServiceFormCategory;
    private TextInputLayout tilAdminServiceFormPrice;
    private TextInputLayout tilAdminServiceFormDuration;
    private TextInputLayout tilAdminServiceFormDescription;

    private TextInputEditText edtAdminServiceFormCode;
    private TextInputEditText edtAdminServiceFormName;
    private TextInputEditText edtAdminServiceFormCategory;
    private TextInputEditText edtAdminServiceFormPrice;
    private TextInputEditText edtAdminServiceFormDuration;
    private TextInputEditText edtAdminServiceFormDescription;

    private ChipGroup chipGroupAdminServiceFormStatus;
    private View layoutAdminServiceFormCreateStatus;
    private View layoutAdminServiceFormEditStatus;
    private View layoutAdminServiceFormLoading;
    private View layoutAdminServiceFormError;
    private View layoutAdminServiceFormActions;
    private View btnAdminServiceFormRetry;
    private View btnAdminServiceFormCancel;
    private View btnAdminServiceFormSave;
    private ProgressBar progressAdminServiceFormSaving;

    private SessionManager sessionManager;
    private final ExecutorService serviceExecutor =
            Executors.newSingleThreadExecutor();

    @Nullable
    private SalonService originalService;

    @Nullable
    private String editingServiceId;

    @Nullable
    private Bundle restoredFormState;

    private boolean isEditMode = false;
    private boolean isFormReady = false;
    private boolean isSaving = false;
    private boolean isRedirectingToLogin = false;
    private int loadRequestVersion = 0;

    private String originalCode = "";
    private String originalName = "";
    private String originalCategory = "";
    private String originalPrice = "";
    private String originalDuration = "";
    private String originalDescription = "";
    private int originalStatusChipId = R.id.chipAdminServiceFormActive;

    private enum FormState {
        LOADING,
        CONTENT,
        ERROR
    }

    private static final class FormValues {
        private final String id;
        private final String name;
        private final String category;
        private final String description;
        private final int durationMinutes;
        private final long priceVnd;
        private final String status;

        private FormValues(
                String id,
                String name,
                String category,
                String description,
                int durationMinutes,
                long priceVnd,
                String status
        ) {
            this.id = id;
            this.name = name;
            this.category = category;
            this.description = description;
            this.durationMinutes = durationMinutes;
            this.priceVnd = priceVnd;
            this.status = status;
        }
    }

    private static final class SaveResult {
        private final boolean success;
        private final String message;

        private SaveResult(boolean success, String message) {
            this.success = success;
            this.message = message;
        }
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);

        if (!hasValidAdminSession()) {
            openLogin();
            return;
        }

        Intent intent = getIntent();
        isEditMode = intent != null && intent.hasExtra(EXTRA_SERVICE_ID);

        if (isEditMode) {
            editingServiceId = intent.getStringExtra(EXTRA_SERVICE_ID);
            if (editingServiceId != null) {
                editingServiceId = editingServiceId.trim();
            }
        }

        restoredFormState = savedInstanceState;

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_admin_service_form);

        setupWindowInsets();
        initViews();
        setupMode();
        setupListeners();
        setupBackNavigation();
        loadFormData();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (!isFinishing() && !isRedirectingToLogin) {
            ensureAdminSession();
        }
    }

    private void setupWindowInsets() {
        View root = findViewById(R.id.adminServiceFormRoot);
        final int left = root.getPaddingLeft();
        final int top = root.getPaddingTop();
        final int right = root.getPaddingRight();
        final int bottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars()
            );
            view.setPadding(
                    left + bars.left,
                    top + bars.top,
                    right + bars.right,
                    bottom + bars.bottom
            );
            return insets;
        });

        ViewCompat.requestApplyInsets(root);
    }

    private void initViews() {
        toolbarAdminServiceForm = findViewById(R.id.toolbarAdminServiceForm);
        scrollAdminServiceFormContent = findViewById(R.id.scrollAdminServiceFormContent);
        imgAdminServiceFormImage = findViewById(R.id.imgAdminServiceFormImage);
        txtAdminServiceFormHeading = findViewById(R.id.txtAdminServiceFormHeading);
        txtAdminServiceFormSubtitle = findViewById(R.id.txtAdminServiceFormSubtitle);
        txtAdminServiceFormCurrentStatus = findViewById(R.id.txtAdminServiceFormCurrentStatus);
        txtAdminServiceFormError = findViewById(R.id.txtAdminServiceFormError);
        txtAdminServiceFormLoadError = findViewById(R.id.txtAdminServiceFormLoadError);

        tilAdminServiceFormCode = findViewById(R.id.tilAdminServiceFormCode);
        tilAdminServiceFormName = findViewById(R.id.tilAdminServiceFormName);
        tilAdminServiceFormCategory = findViewById(R.id.tilAdminServiceFormCategory);
        tilAdminServiceFormPrice = findViewById(R.id.tilAdminServiceFormPrice);
        tilAdminServiceFormDuration = findViewById(R.id.tilAdminServiceFormDuration);
        tilAdminServiceFormDescription = findViewById(R.id.tilAdminServiceFormDescription);

        edtAdminServiceFormCode = findViewById(R.id.edtAdminServiceFormCode);
        edtAdminServiceFormName = findViewById(R.id.edtAdminServiceFormName);
        edtAdminServiceFormCategory = findViewById(R.id.edtAdminServiceFormCategory);
        edtAdminServiceFormPrice = findViewById(R.id.edtAdminServiceFormPrice);
        edtAdminServiceFormDuration = findViewById(R.id.edtAdminServiceFormDuration);
        edtAdminServiceFormDescription = findViewById(R.id.edtAdminServiceFormDescription);

        chipGroupAdminServiceFormStatus = findViewById(R.id.chipGroupAdminServiceFormStatus);
        layoutAdminServiceFormCreateStatus = findViewById(R.id.layoutAdminServiceFormCreateStatus);
        layoutAdminServiceFormEditStatus = findViewById(R.id.layoutAdminServiceFormEditStatus);
        layoutAdminServiceFormLoading = findViewById(R.id.layoutAdminServiceFormLoading);
        layoutAdminServiceFormError = findViewById(R.id.layoutAdminServiceFormError);
        layoutAdminServiceFormActions = findViewById(R.id.layoutAdminServiceFormActions);
        btnAdminServiceFormRetry = findViewById(R.id.btnAdminServiceFormRetry);
        btnAdminServiceFormCancel = findViewById(R.id.btnAdminServiceFormCancel);
        btnAdminServiceFormSave = findViewById(R.id.btnAdminServiceFormSave);
        progressAdminServiceFormSaving = findViewById(R.id.progressAdminServiceFormSaving);
    }

    private void setupMode() {
        toolbarAdminServiceForm.setTitle(
                isEditMode ? "Chỉnh sửa dịch vụ" : "Thêm dịch vụ"
        );
        txtAdminServiceFormHeading.setText(
                isEditMode ? "Chỉnh sửa dịch vụ" : "Thêm dịch vụ mới"
        );
        txtAdminServiceFormSubtitle.setText(
                isEditMode
                        ? "Cập nhật thông tin dịch vụ đang được quản lý."
                        : "Nhập thông tin dịch vụ để lưu vào dữ liệu quản trị."
        );

        layoutAdminServiceFormCreateStatus.setVisibility(
                isEditMode ? View.GONE : View.VISIBLE
        );
        layoutAdminServiceFormEditStatus.setVisibility(
                isEditMode ? View.VISIBLE : View.GONE
        );
        edtAdminServiceFormCode.setEnabled(!isEditMode);
        chipGroupAdminServiceFormStatus.check(R.id.chipAdminServiceFormActive);
    }

    private void setupListeners() {
        toolbarAdminServiceForm.setNavigationOnClickListener(
                view -> requestExit()
        );
        btnAdminServiceFormCancel.setOnClickListener(
                view -> requestExit()
        );
        btnAdminServiceFormSave.setOnClickListener(
                view -> saveService()
        );
        btnAdminServiceFormRetry.setOnClickListener(
                view -> loadFormData()
        );
    }

    private void setupBackNavigation() {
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

    private void loadFormData() {
        if (!ensureAdminSession() || serviceExecutor.isShutdown() || isSaving) {
            return;
        }

        isFormReady = false;
        int requestVersion = ++loadRequestVersion;
        showFormState(FormState.LOADING);

        if (isEditMode && (editingServiceId == null || editingServiceId.isEmpty())) {
            showLoadError("Không tìm thấy mã dịch vụ cần chỉnh sửa.");
            return;
        }

        serviceExecutor.execute(() -> {
            try {
                SalonService service = null;

                if (isEditMode) {
                    service = ServiceRepository.findManagedById(
                            getApplicationContext(),
                            editingServiceId
                    );
                } else {
                    ServiceRepository.getManagedServices(getApplicationContext());
                }

                final SalonService loadedService = service;
                runOnUiThread(() -> {
                    if (!canHandleLoadResult(requestVersion)) {
                        return;
                    }

                    if (isEditMode && loadedService == null) {
                        showLoadError("Dịch vụ không còn tồn tại trong dữ liệu quản trị.");
                        return;
                    }

                    originalService = loadedService;
                    populateForm(loadedService);
                    captureInitialValues();
                    restoreDraftIfNeeded();
                    isFormReady = true;
                    showFormState(FormState.CONTENT);
                });
            } catch (RuntimeException exception) {
                Log.e(TAG, "Không thể tải biểu mẫu dịch vụ.", exception);
                runOnUiThread(() -> {
                    if (canHandleLoadResult(requestVersion)) {
                        showLoadError("Không thể đọc dữ liệu dịch vụ. Vui lòng thử lại.");
                    }
                });
            }
        });
    }

    private boolean canHandleLoadResult(int requestVersion) {
        return !isFinishing()
                && !isDestroyed()
                && !isRedirectingToLogin
                && !isSaving
                && requestVersion == loadRequestVersion
                && ensureAdminSession();
    }

    private void populateForm(@Nullable SalonService service) {
        if (service == null) {
            edtAdminServiceFormCode.setText("");
            edtAdminServiceFormName.setText("");
            edtAdminServiceFormCategory.setText("");
            edtAdminServiceFormPrice.setText("");
            edtAdminServiceFormDuration.setText("");
            edtAdminServiceFormDescription.setText("");
            chipGroupAdminServiceFormStatus.check(R.id.chipAdminServiceFormActive);
            imgAdminServiceFormImage.setImageResource(R.drawable.ic_splash_scissors);
        } else {
            edtAdminServiceFormCode.setText(service.getId());
            edtAdminServiceFormName.setText(service.getName());
            edtAdminServiceFormCategory.setText(service.getCategory());
            edtAdminServiceFormPrice.setText(String.valueOf(service.getPriceVnd()));
            edtAdminServiceFormDuration.setText(String.valueOf(service.getDurationMinutes()));
            edtAdminServiceFormDescription.setText(service.getDescription());

            String statusLabel = service.isActive()
                    ? "Đang hoạt động"
                    : service.isInactive() ? "Ngừng hoạt động" : "Chưa xác định";
            txtAdminServiceFormCurrentStatus.setText(statusLabel);
            bindServiceImage(service.getImageResId());
        }

        clearErrors();
        scrollAdminServiceFormContent.scrollTo(0, 0);
    }

    private void bindServiceImage(int imageResId) {
        int drawableId = imageResId > 0
                ? imageResId : R.drawable.ic_splash_scissors;
        try {
            imgAdminServiceFormImage.setImageResource(drawableId);
        } catch (Resources.NotFoundException exception) {
            imgAdminServiceFormImage.setImageResource(R.drawable.ic_splash_scissors);
        }
    }

    private void captureInitialValues() {
        originalCode = readText(edtAdminServiceFormCode);
        originalName = readText(edtAdminServiceFormName);
        originalCategory = readText(edtAdminServiceFormCategory);
        originalPrice = readText(edtAdminServiceFormPrice);
        originalDuration = readText(edtAdminServiceFormDuration);
        originalDescription = readText(edtAdminServiceFormDescription);
        originalStatusChipId = chipGroupAdminServiceFormStatus.getCheckedChipId();
    }

    private void restoreDraftIfNeeded() {
        if (restoredFormState == null
                || !restoredFormState.getBoolean(STATE_DRAFT, false)) {
            restoredFormState = null;
            return;
        }

        edtAdminServiceFormCode.setText(
                restoredFormState.getString(STATE_CODE, "")
        );
        edtAdminServiceFormName.setText(
                restoredFormState.getString(STATE_NAME, "")
        );
        edtAdminServiceFormCategory.setText(
                restoredFormState.getString(STATE_CATEGORY, "")
        );
        edtAdminServiceFormPrice.setText(
                restoredFormState.getString(STATE_PRICE, "")
        );
        edtAdminServiceFormDuration.setText(
                restoredFormState.getString(STATE_DURATION, "")
        );
        edtAdminServiceFormDescription.setText(
                restoredFormState.getString(STATE_DESCRIPTION, "")
        );

        if (!isEditMode) {
            int statusId = restoredFormState.getInt(
                    STATE_STATUS,
                    R.id.chipAdminServiceFormActive
            );
            if (statusId == R.id.chipAdminServiceFormActive
                    || statusId == R.id.chipAdminServiceFormInactive) {
                chipGroupAdminServiceFormStatus.check(statusId);
            }
        }
        restoredFormState = null;
    }

    private void saveService() {
        if (!ensureAdminSession() || !isFormReady || isSaving
                || serviceExecutor.isShutdown()) {
            return;
        }

        FormValues values = validateForm();
        if (values == null) {
            return;
        }

        isSaving = true;
        ++loadRequestVersion;
        setSavingState(true);

        serviceExecutor.execute(() -> {
            SaveResult result;

            try {
                if (isEditMode) {
                    SalonService latestService =
                            ServiceRepository.findManagedById(
                                    getApplicationContext(),
                                    editingServiceId
                            );

                    if (latestService == null) {
                        result = new SaveResult(
                                false,
                                "Dịch vụ không còn tồn tại. Không thể lưu thay đổi."
                        );
                    } else {
                        SalonService updatedService = new SalonService(
                                latestService.getId(),
                                values.name,
                                values.category,
                                values.description,
                                values.durationMinutes,
                                values.priceVnd,
                                latestService.getImageResId(),
                                latestService.getStatus()
                        );

                        boolean updated = ServiceRepository.updateManagedService(
                                getApplicationContext(),
                                updatedService
                        );
                        result = new SaveResult(
                                updated,
                                updated ? "Đã cập nhật dịch vụ trên thiết bị."
                                        : "Không thể tìm thấy dịch vụ để cập nhật."
                        );
                    }
                } else {
                    SalonService newService = new SalonService(
                            values.id,
                            values.name,
                            values.category,
                            values.description,
                            values.durationMinutes,
                            values.priceVnd,
                            R.drawable.ic_splash_scissors,
                            values.status
                    );

                    boolean added = ServiceRepository.addManagedService(
                            getApplicationContext(),
                            newService
                    );
                    result = new SaveResult(
                            added,
                            added ? "Đã thêm dịch vụ trên thiết bị."
                                    : "Mã dịch vụ đã tồn tại. Vui lòng nhập mã khác."
                    );
                }
            } catch (RuntimeException exception) {
                Log.e(TAG, "Không thể lưu dịch vụ.", exception);
                String message = exception instanceof IllegalArgumentException
                        && exception.getMessage() != null
                        ? exception.getMessage()
                        : "Không thể lưu dịch vụ. Vui lòng thử lại.";
                result = new SaveResult(false, message);
            }

            final SaveResult saveResult = result;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || isRedirectingToLogin) {
                    return;
                }

                if (!ensureAdminSession()) {
                    return;
                }

                isSaving = false;
                setSavingState(false);

                if (saveResult.success) {
                    Toast.makeText(this, saveResult.message, Toast.LENGTH_SHORT).show();
                    Intent resultIntent = new Intent();
                    resultIntent.putExtra(EXTRA_SERVICE_ID, values.id);
                    setResult(Activity.RESULT_OK, resultIntent);
                    finish();
                } else {
                    showFormError(saveResult.message);
                }
            });
        });
    }

    @Nullable
    private FormValues validateForm() {
        clearErrors();

        String id = readText(edtAdminServiceFormCode).trim();
        String name = readText(edtAdminServiceFormName).trim();
        String category = readText(edtAdminServiceFormCategory).trim();
        String priceText = readText(edtAdminServiceFormPrice).trim();
        String durationText = readText(edtAdminServiceFormDuration).trim();
        String description = readText(edtAdminServiceFormDescription).trim();

        if (!SERVICE_ID_PATTERN.matcher(id).matches()) {
            tilAdminServiceFormCode.setError(
                    "Mã dịch vụ phải gồm 3–30 ký tự chữ, số, _ hoặc -."
            );
            edtAdminServiceFormCode.requestFocus();
            return null;
        }

        if (name.isEmpty()) {
            tilAdminServiceFormName.setError("Vui lòng nhập tên dịch vụ.");
            edtAdminServiceFormName.requestFocus();
            return null;
        }

        if (category.isEmpty()) {
            tilAdminServiceFormCategory.setError("Vui lòng nhập danh mục dịch vụ.");
            edtAdminServiceFormCategory.requestFocus();
            return null;
        }

        long price;
        try {
            if (priceText.isEmpty()) {
                throw new NumberFormatException();
            }
            price = Long.parseLong(priceText);
            if (price < 0) {
                throw new NumberFormatException();
            }
        } catch (NumberFormatException exception) {
            tilAdminServiceFormPrice.setError("Giá phải là số nguyên không âm hợp lệ.");
            edtAdminServiceFormPrice.requestFocus();
            return null;
        }

        int duration;
        try {
            if (durationText.isEmpty()) {
                throw new NumberFormatException();
            }
            duration = Integer.parseInt(durationText);
            if (duration <= 0) {
                throw new NumberFormatException();
            }
        } catch (NumberFormatException exception) {
            tilAdminServiceFormDuration.setError(
                    "Thời lượng phải là số phút nguyên lớn hơn 0."
            );
            edtAdminServiceFormDuration.requestFocus();
            return null;
        }

        String status;
        if (isEditMode) {
            if (originalService == null) {
                showFormError("Không tìm thấy dịch vụ cần chỉnh sửa.");
                return null;
            }
            status = originalService.getStatus();
        } else {
            int statusId = chipGroupAdminServiceFormStatus.getCheckedChipId();
            if (statusId == R.id.chipAdminServiceFormActive) {
                status = SalonService.STATUS_ACTIVE;
            } else if (statusId == R.id.chipAdminServiceFormInactive) {
                status = SalonService.STATUS_INACTIVE;
            } else {
                showFormError("Vui lòng chọn trạng thái dịch vụ.");
                return null;
            }
        }

        return new FormValues(
                id,
                name,
                category,
                description,
                duration,
                price,
                status
        );
    }

    private void clearErrors() {
        tilAdminServiceFormCode.setError(null);
        tilAdminServiceFormName.setError(null);
        tilAdminServiceFormCategory.setError(null);
        tilAdminServiceFormPrice.setError(null);
        tilAdminServiceFormDuration.setError(null);
        tilAdminServiceFormDescription.setError(null);
        txtAdminServiceFormError.setVisibility(View.GONE);
        txtAdminServiceFormError.setText("");
    }

    private void showFormError(@NonNull String message) {
        txtAdminServiceFormError.setText(message);
        txtAdminServiceFormError.setVisibility(View.VISIBLE);
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private void showLoadError(@NonNull String message) {
        isFormReady = false;
        txtAdminServiceFormLoadError.setText(message);
        showFormState(FormState.ERROR);
    }

    private void showFormState(@NonNull FormState state) {
        scrollAdminServiceFormContent.setVisibility(
                state == FormState.CONTENT ? View.VISIBLE : View.GONE
        );
        layoutAdminServiceFormLoading.setVisibility(
                state == FormState.LOADING ? View.VISIBLE : View.GONE
        );
        layoutAdminServiceFormError.setVisibility(
                state == FormState.ERROR ? View.VISIBLE : View.GONE
        );
        layoutAdminServiceFormActions.setVisibility(
                state == FormState.CONTENT ? View.VISIBLE : View.GONE
        );
    }

    private void setSavingState(boolean saving) {
        progressAdminServiceFormSaving.setVisibility(
                saving ? View.VISIBLE : View.GONE
        );
        btnAdminServiceFormSave.setEnabled(!saving);
        btnAdminServiceFormCancel.setEnabled(!saving);
        edtAdminServiceFormCode.setEnabled(!saving && !isEditMode);
        edtAdminServiceFormName.setEnabled(!saving);
        edtAdminServiceFormCategory.setEnabled(!saving);
        edtAdminServiceFormPrice.setEnabled(!saving);
        edtAdminServiceFormDuration.setEnabled(!saving);
        edtAdminServiceFormDescription.setEnabled(!saving);
        chipGroupAdminServiceFormStatus.setEnabled(!saving);
        findViewById(R.id.chipAdminServiceFormActive).setEnabled(!saving);
        findViewById(R.id.chipAdminServiceFormInactive).setEnabled(!saving);
    }

    @NonNull
    private String readText(@NonNull TextInputEditText editText) {
        return editText.getText() == null ? "" : editText.getText().toString();
    }

    private boolean hasUnsavedChanges() {
        if (!isFormReady) {
            return false;
        }

        return !Objects.equals(originalCode, readText(edtAdminServiceFormCode))
                || !Objects.equals(originalName, readText(edtAdminServiceFormName))
                || !Objects.equals(originalCategory, readText(edtAdminServiceFormCategory))
                || !Objects.equals(originalPrice, readText(edtAdminServiceFormPrice))
                || !Objects.equals(originalDuration, readText(edtAdminServiceFormDuration))
                || !Objects.equals(originalDescription, readText(edtAdminServiceFormDescription))
                || (!isEditMode
                && originalStatusChipId != chipGroupAdminServiceFormStatus.getCheckedChipId());
    }

    private void requestExit() {
        if (isSaving) {
            Toast.makeText(this, "Đang lưu dịch vụ, vui lòng không thoát.", Toast.LENGTH_SHORT).show();
            return;
        }

        if (!hasUnsavedChanges()) {
            finish();
            return;
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle("Hủy thay đổi?")
                .setMessage("Những thông tin chưa lưu sẽ bị mất. Bạn có muốn thoát không?")
                .setNegativeButton("Tiếp tục chỉnh sửa", (dialog, which) -> dialog.dismiss())
                .setPositiveButton("Thoát", (dialog, which) -> finish())
                .show();
    }

    private boolean hasValidAdminSession() {
        if (sessionManager == null || !sessionManager.isAdmin()) {
            return false;
        }
        String userId = sessionManager.getUserId();
        return userId != null && !userId.trim().isEmpty();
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
        Intent intent = new Intent(
                AdminServiceFormActivity.this,
                LoginActivity.class
        );
        intent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK
        );
        startActivity(intent);
        finish();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        if (isFormReady) {
            outState.putBoolean(STATE_DRAFT, true);
            outState.putString(STATE_CODE, readText(edtAdminServiceFormCode));
            outState.putString(STATE_NAME, readText(edtAdminServiceFormName));
            outState.putString(STATE_CATEGORY, readText(edtAdminServiceFormCategory));
            outState.putString(STATE_PRICE, readText(edtAdminServiceFormPrice));
            outState.putString(STATE_DURATION, readText(edtAdminServiceFormDuration));
            outState.putString(STATE_DESCRIPTION, readText(edtAdminServiceFormDescription));
            outState.putInt(STATE_STATUS, chipGroupAdminServiceFormStatus.getCheckedChipId());
        }
        super.onSaveInstanceState(outState);
    }

    @Override
    protected void onDestroy() {
        serviceExecutor.shutdownNow();
        super.onDestroy();
    }
}
