
package com.example.barber_shop.ui.admin.branch;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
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
import com.example.barber_shop.data.model.Branch;
import com.example.barber_shop.data.repository.BranchRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class AdminBranchFormActivity extends AppCompatActivity {

    public static final String EXTRA_BRANCH_ID =
            AdminBranchDetailActivity.EXTRA_BRANCH_ID;

    private static final String TAG =
            "AdminBranchFormActivity";

    private static final Pattern BRANCH_CODE_PATTERN =
            Pattern.compile("^[A-Za-z0-9_-]{3,30}$");

    private static final Pattern WORKING_HOURS_PATTERN =
            Pattern.compile(
                    "^([01]\\d|2[0-3]):([0-5]\\d)\\s*-\\s*"
                            + "([01]\\d|2[0-3]):([0-5]\\d)$"
            );

    private static final String STATE_NAME =
            "state_admin_branch_form_name";

    private static final String STATE_ADDRESS =
            "state_admin_branch_form_address";

    private static final String STATE_WORKING_HOURS =
            "state_admin_branch_form_working_hours";

    private MaterialToolbar toolbarAdminBranchForm;

    private NestedScrollView scrollAdminBranchFormContent;

    private TextView txtAdminBranchFormHeading;
    private TextView txtAdminBranchFormSubtitle;

    private TextInputLayout tilAdminBranchFormCode;
    private TextInputLayout tilAdminBranchFormName;
    private TextInputLayout tilAdminBranchFormAddress;
    private TextInputLayout tilAdminBranchFormWorkingHours;

    private TextInputEditText edtAdminBranchFormCode;
    private TextInputEditText edtAdminBranchFormName;
    private TextInputEditText edtAdminBranchFormAddress;
    private TextInputEditText edtAdminBranchFormWorkingHours;

    private ChipGroup chipGroupAdminBranchFormStatus;

    private Chip chipAdminBranchFormActive;
    private Chip chipAdminBranchFormInactive;

    private View layoutAdminBranchFormCreateStatus;
    private View layoutAdminBranchFormEditStatus;

    private TextView txtAdminBranchFormCurrentStatus;

    private View layoutAdminBranchFormLoading;
    private View layoutAdminBranchFormError;
    private View layoutAdminBranchFormActions;

    private TextView txtAdminBranchFormError;

    private View btnAdminBranchFormRetry;

    private MaterialButton btnAdminBranchFormCancel;
    private MaterialButton btnAdminBranchFormSave;

    private ProgressBar progressAdminBranchFormSaving;

    private SessionManager sessionManager;

    private final ExecutorService branchExecutor =
            Executors.newSingleThreadExecutor();

    @Nullable
    private Branch currentBranch;

    @Nullable
    private String branchId;

    @Nullable
    private Bundle pendingInputState;

    private boolean isEditMode = false;
    private boolean isFormReady = false;
    private boolean isSaving = false;
    private boolean isRedirectingToLogin = false;

    private int loadRequestVersion = 0;

    private static final class FormData {

        private final String id;
        private final String name;
        private final String address;
        private final String workingHours;
        private final String status;

        private FormData(
                String id,
                String name,
                String address,
                String workingHours,
                String status
        ) {
            this.id = id;
            this.name = name;
            this.address = address;
            this.workingHours = workingHours;
            this.status = status;
        }
    }

    private static final class SaveResult {

        private final boolean success;
        private final boolean duplicateId;
        private final String message;

        private SaveResult(
                boolean success,
                boolean duplicateId,
                String message
        ) {
            this.success = success;
            this.duplicateId = duplicateId;
            this.message = message;
        }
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

        if (isEditMode) {
            pendingInputState = savedInstanceState;
            loadBranchForEdit();
        } else {
            showFormContent();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (isFinishing() || isRedirectingToLogin) {
            return;
        }

        ensureAdminSession();
    }

    private void setupWindowInsets() {
        View root = findViewById(
                R.id.adminBranchFormRoot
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

        tilAdminBranchFormCode = findViewById(
                R.id.tilAdminBranchFormCode
        );

        tilAdminBranchFormName = findViewById(
                R.id.tilAdminBranchFormName
        );

        tilAdminBranchFormAddress = findViewById(
                R.id.tilAdminBranchFormAddress
        );

        tilAdminBranchFormWorkingHours = findViewById(
                R.id.tilAdminBranchFormWorkingHours
        );

        edtAdminBranchFormCode = findViewById(
                R.id.edtAdminBranchFormCode
        );

        edtAdminBranchFormName = findViewById(
                R.id.edtAdminBranchFormName
        );

        edtAdminBranchFormAddress = findViewById(
                R.id.edtAdminBranchFormAddress
        );

        edtAdminBranchFormWorkingHours = findViewById(
                R.id.edtAdminBranchFormWorkingHours
        );

        chipGroupAdminBranchFormStatus = findViewById(
                R.id.chipGroupAdminBranchFormStatus
        );

        chipAdminBranchFormActive = findViewById(
                R.id.chipAdminBranchFormActive
        );

        chipAdminBranchFormInactive = findViewById(
                R.id.chipAdminBranchFormInactive
        );

        layoutAdminBranchFormCreateStatus = findViewById(
                R.id.layoutAdminBranchFormCreateStatus
        );

        layoutAdminBranchFormEditStatus = findViewById(
                R.id.layoutAdminBranchFormEditStatus
        );

        txtAdminBranchFormCurrentStatus = findViewById(
                R.id.txtAdminBranchFormCurrentStatus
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

        txtAdminBranchFormError = findViewById(
                R.id.txtAdminBranchFormError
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

        String receivedId = intent.getStringExtra(
                EXTRA_BRANCH_ID
        );

        if (receivedId == null
                || receivedId.trim().isEmpty()) {
            branchId = null;
            return;
        }

        branchId = receivedId.trim();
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
                    "Cập nhật thông tin chi nhánh. "
                            + "Mã và trạng thái được quản lý riêng."
            );

            btnAdminBranchFormSave.setText(
                    "Lưu thay đổi"
            );

            layoutAdminBranchFormCreateStatus.setVisibility(
                    View.GONE
            );

            layoutAdminBranchFormEditStatus.setVisibility(
                    View.VISIBLE
            );

            edtAdminBranchFormCode.setEnabled(false);

        } else {
            toolbarAdminBranchForm.setTitle(
                    "Thêm chi nhánh"
            );

            txtAdminBranchFormHeading.setText(
                    "Thêm chi nhánh mới"
            );

            txtAdminBranchFormSubtitle.setText(
                    "Nhập thông tin để tạo một chi nhánh "
                            + "mới trong hệ thống quản trị."
            );

            btnAdminBranchFormSave.setText(
                    "Thêm chi nhánh"
            );

            layoutAdminBranchFormCreateStatus.setVisibility(
                    View.VISIBLE
            );

            layoutAdminBranchFormEditStatus.setVisibility(
                    View.GONE
            );

            chipGroupAdminBranchFormStatus.check(
                    R.id.chipAdminBranchFormActive
            );
        }
    }

    private void setupListeners() {
        toolbarAdminBranchForm.setNavigationOnClickListener(
                v -> requestExit()
        );

        btnAdminBranchFormCancel.setOnClickListener(
                v -> requestExit()
        );

        btnAdminBranchFormSave.setOnClickListener(
                v -> validateAndSave()
        );

        btnAdminBranchFormRetry.setOnClickListener(
                v -> {
                    if (isEditMode) {
                        loadBranchForEdit();
                    }
                }
        );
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

    private void loadBranchForEdit() {
        if (!ensureAdminSession()) {
            return;
        }

        if (branchId == null || branchId.isEmpty()) {
            showFormError(
                    "Không tìm thấy mã chi nhánh cần chỉnh sửa."
            );
            return;
        }

        if (branchExecutor.isShutdown()) {
            return;
        }

        isFormReady = false;

        int currentRequestVersion =
                ++loadRequestVersion;

        showFormLoading();

        branchExecutor.execute(() -> {
            try {
                Branch branch =
                        BranchRepository.findManagedById(
                                getApplicationContext(),
                                branchId
                        );

                runOnUiThread(() -> {
                    if (!canHandleLoadResult(
                            currentRequestVersion
                    )) {
                        return;
                    }

                    if (branch == null) {
                        showFormError(
                                "Chi nhánh không tồn tại "
                                        + "hoặc không còn trong "
                                        + "danh sách quản lý."
                        );
                        return;
                    }

                    currentBranch = branch;

                    bindBranchForEdit(branch);

                    restorePendingInput();

                    showFormContent();
                });

            } catch (RuntimeException exception) {
                Log.e(
                        TAG,
                        "Không thể tải chi nhánh để chỉnh sửa.",
                        exception
                );

                runOnUiThread(() -> {
                    if (!canHandleLoadResult(
                            currentRequestVersion
                    )) {
                        return;
                    }

                    showFormError(
                            "Không thể đọc thông tin chi nhánh. "
                                    + "Vui lòng thử lại."
                    );
                });
            }
        });
    }

    private boolean canHandleLoadResult(
            int requestVersion
    ) {
        if (isFinishing()
                || isDestroyed()
                || isRedirectingToLogin) {
            return false;
        }

        if (requestVersion != loadRequestVersion) {
            return false;
        }

        return ensureAdminSession();
    }

    private void bindBranchForEdit(
            @NonNull Branch branch
    ) {
        edtAdminBranchFormCode.setText(
                branch.getId()
        );

        edtAdminBranchFormName.setText(
                branch.getName()
        );

        edtAdminBranchFormAddress.setText(
                branch.getAddress()
        );

        edtAdminBranchFormWorkingHours.setText(
                branch.getWorkingHours()
        );

        if (branch.isActive()) {
            txtAdminBranchFormCurrentStatus.setText(
                    "Đang hoạt động"
            );

        } else if (branch.isInactive()) {
            txtAdminBranchFormCurrentStatus.setText(
                    "Ngừng hoạt động"
            );

        } else {
            txtAdminBranchFormCurrentStatus.setText(
                    "Chưa xác định"
            );
        }
    }

    private void restorePendingInput() {
        if (pendingInputState == null) {
            return;
        }

        if (pendingInputState.containsKey(STATE_NAME)) {
            edtAdminBranchFormName.setText(
                    pendingInputState.getString(
                            STATE_NAME,
                            ""
                    )
            );
        }

        if (pendingInputState.containsKey(STATE_ADDRESS)) {
            edtAdminBranchFormAddress.setText(
                    pendingInputState.getString(
                            STATE_ADDRESS,
                            ""
                    )
            );
        }

        if (pendingInputState.containsKey(
                STATE_WORKING_HOURS
        )) {
            edtAdminBranchFormWorkingHours.setText(
                    pendingInputState.getString(
                            STATE_WORKING_HOURS,
                            ""
                    )
            );
        }

        pendingInputState = null;
    }

    private void showFormLoading() {
        scrollAdminBranchFormContent.setVisibility(
                View.GONE
        );

        layoutAdminBranchFormLoading.setVisibility(
                View.VISIBLE
        );

        layoutAdminBranchFormError.setVisibility(
                View.GONE
        );

        layoutAdminBranchFormActions.setVisibility(
                View.GONE
        );
    }

    private void showFormContent() {
        isFormReady = true;

        scrollAdminBranchFormContent.setVisibility(
                View.VISIBLE
        );

        layoutAdminBranchFormLoading.setVisibility(
                View.GONE
        );

        layoutAdminBranchFormError.setVisibility(
                View.GONE
        );

        layoutAdminBranchFormActions.setVisibility(
                View.VISIBLE
        );
    }

    private void showFormError(
            String message
    ) {
        isFormReady = false;
        currentBranch = null;

        txtAdminBranchFormError.setText(
                message
        );

        scrollAdminBranchFormContent.setVisibility(
                View.GONE
        );

        layoutAdminBranchFormLoading.setVisibility(
                View.GONE
        );

        layoutAdminBranchFormError.setVisibility(
                View.VISIBLE
        );

        layoutAdminBranchFormActions.setVisibility(
                View.GONE
        );
    }

    private void validateAndSave() {
        if (!ensureAdminSession()) {
            return;
        }

        if (!isFormReady || isSaving) {
            return;
        }

        clearInputErrors();

        String id = isEditMode
                ? branchId
                : getInputText(edtAdminBranchFormCode)
                .toUpperCase(Locale.ROOT);

        String name = getInputText(
                edtAdminBranchFormName
        );

        String address = getInputText(
                edtAdminBranchFormAddress
        );

        String workingHours = getInputText(
                edtAdminBranchFormWorkingHours
        );

        boolean isValid = true;

        if (id == null || id.isEmpty()) {
            tilAdminBranchFormCode.setError(
                    "Vui lòng nhập mã chi nhánh."
            );
            isValid = false;

        } else if (!BRANCH_CODE_PATTERN.matcher(id)
                .matches()) {

            tilAdminBranchFormCode.setError(
                    "Mã phải có 3–30 ký tự, "
                            + "chỉ gồm chữ, số, _ hoặc -."
            );

            isValid = false;
        }

        if (name.isEmpty()) {
            tilAdminBranchFormName.setError(
                    "Vui lòng nhập tên chi nhánh."
            );
            isValid = false;
        }

        if (address.isEmpty()) {
            tilAdminBranchFormAddress.setError(
                    "Vui lòng nhập địa chỉ chi nhánh."
            );
            isValid = false;
        }

        Matcher hoursMatcher =
                WORKING_HOURS_PATTERN.matcher(
                        workingHours
                );

        if (workingHours.isEmpty()) {
            tilAdminBranchFormWorkingHours.setError(
                    "Vui lòng nhập giờ hoạt động."
            );

            isValid = false;

        } else if (!hoursMatcher.matches()) {
            tilAdminBranchFormWorkingHours.setError(
                    "Giờ hoạt động phải theo định dạng "
                            + "HH:mm - HH:mm."
            );

            isValid = false;

        } else {
            int openingMinutes =
                    Integer.parseInt(
                            hoursMatcher.group(1)
                    ) * 60
                            + Integer.parseInt(
                            hoursMatcher.group(2)
                    );

            int closingMinutes =
                    Integer.parseInt(
                            hoursMatcher.group(3)
                    ) * 60
                            + Integer.parseInt(
                            hoursMatcher.group(4)
                    );

            if (closingMinutes <= openingMinutes) {
                tilAdminBranchFormWorkingHours.setError(
                        "Giờ đóng cửa phải sau giờ mở cửa "
                                + "trong cùng một ngày."
                );

                isValid = false;
            }
        }

        String status;

        if (isEditMode) {
            if (currentBranch == null
                    || !currentBranch.hasKnownStatus()) {

                Toast.makeText(
                        this,
                        "Trạng thái chi nhánh chưa hợp lệ.",
                        Toast.LENGTH_SHORT
                ).show();

                return;
            }

            status = currentBranch.getStatus();

        } else {
            int selectedStatusId =
                    chipGroupAdminBranchFormStatus
                            .getCheckedChipId();

            if (selectedStatusId
                    == R.id.chipAdminBranchFormActive) {

                status = Branch.STATUS_ACTIVE;

            } else if (selectedStatusId
                    == R.id.chipAdminBranchFormInactive) {

                status = Branch.STATUS_INACTIVE;

            } else {
                Toast.makeText(
                        this,
                        "Vui lòng chọn trạng thái chi nhánh.",
                        Toast.LENGTH_SHORT
                ).show();

                return;
            }
        }

        if (!isValid) {
            scrollAdminBranchFormContent.smoothScrollTo(
                    0,
                    0
            );
            return;
        }

        String normalizedWorkingHours =
                normalizeWorkingHours(
                        hoursMatcher
                );

        FormData formData = new FormData(
                id,
                name,
                address,
                normalizedWorkingHours,
                status
        );

        saveBranch(formData);
    }

    private void clearInputErrors() {
        tilAdminBranchFormCode.setError(null);
        tilAdminBranchFormName.setError(null);
        tilAdminBranchFormAddress.setError(null);
        tilAdminBranchFormWorkingHours.setError(null);
    }

    private String getInputText(
            @NonNull TextInputEditText editText
    ) {
        if (editText.getText() == null) {
            return "";
        }

        return editText.getText()
                .toString()
                .trim();
    }

    private String normalizeWorkingHours(
            @NonNull Matcher matcher
    ) {
        return matcher.group(1)
                + ":"
                + matcher.group(2)
                + " - "
                + matcher.group(3)
                + ":"
                + matcher.group(4);
    }

    private void saveBranch(
            @NonNull FormData formData
    ) {
        if (!ensureAdminSession()) {
            return;
        }

        if (isSaving || branchExecutor.isShutdown()) {
            return;
        }

        setSaving(true);

        branchExecutor.execute(() -> {
            SaveResult result;

            try {
                if (isEditMode) {
                    result = updateExistingBranch(
                            formData
                    );
                } else {
                    result = createNewBranch(
                            formData
                    );
                }

            } catch (RuntimeException exception) {
                Log.e(
                        TAG,
                        "Không thể lưu thông tin chi nhánh.",
                        exception
                );

                result = new SaveResult(
                        false,
                        false,
                        "Đã xảy ra lỗi khi lưu chi nhánh."
                );
            }

            final SaveResult saveResult = result;

            runOnUiThread(() -> {
                if (isFinishing()
                        || isDestroyed()
                        || isRedirectingToLogin) {
                    return;
                }

                if (!ensureAdminSession()) {
                    return;
                }

                setSaving(false);

                if (!saveResult.success) {
                    if (saveResult.duplicateId) {
                        tilAdminBranchFormCode.setError(
                                saveResult.message
                        );
                        edtAdminBranchFormCode.requestFocus();
                    }

                    Toast.makeText(
                            this,
                            saveResult.message,
                            Toast.LENGTH_LONG
                    ).show();

                    return;
                }

                Toast.makeText(
                        this,
                        isEditMode
                                ? "Đã cập nhật chi nhánh trên thiết bị."
                                : "Đã thêm chi nhánh trên thiết bị.",
                        Toast.LENGTH_SHORT
                ).show();

                Intent resultIntent = new Intent();

                resultIntent.putExtra(
                        EXTRA_BRANCH_ID,
                        formData.id
                );

                setResult(
                        RESULT_OK,
                        resultIntent
                );

                finish();
            });
        });
    }

    private SaveResult createNewBranch(
            @NonNull FormData formData
    ) {
        Branch existingBranch =
                BranchRepository.findManagedById(
                        getApplicationContext(),
                        formData.id
                );

        if (existingBranch != null) {
            return new SaveResult(
                    false,
                    true,
                    "Mã chi nhánh đã tồn tại."
            );
        }

        Branch newBranch = new Branch(
                formData.id,
                formData.name,
                formData.address,
                formData.workingHours,
                0.0,
                R.drawable.ic_guest_nav_branch,
                formData.status
        );

        boolean isSaved =
                BranchRepository.addManagedBranch(
                        getApplicationContext(),
                        newBranch
                );

        if (!isSaved) {
            return new SaveResult(
                    false,
                    false,
                    "Không thể thêm chi nhánh. "
                            + "Vui lòng kiểm tra dữ liệu và thử lại."
            );
        }

        return new SaveResult(
                true,
                false,
                ""
        );
    }

    private SaveResult updateExistingBranch(
            @NonNull FormData formData
    ) {
        Branch latestBranch =
                BranchRepository.findManagedById(
                        getApplicationContext(),
                        formData.id
                );

        if (latestBranch == null) {
            return new SaveResult(
                    false,
                    false,
                    "Chi nhánh không còn tồn tại "
                            + "trong dữ liệu quản trị."
            );
        }

        if (!latestBranch.hasKnownStatus()) {
            return new SaveResult(
                    false,
                    false,
                    "Trạng thái chi nhánh không hợp lệ."
            );
        }

        Branch updatedBranch = new Branch(
                latestBranch.getId(),
                formData.name,
                formData.address,
                formData.workingHours,
                latestBranch.getRating(),
                latestBranch.getImageResId(),
                latestBranch.getStatus()
        );

        boolean isSaved =
                BranchRepository.updateManagedBranch(
                        getApplicationContext(),
                        updatedBranch
                );

        if (!isSaved) {
            return new SaveResult(
                    false,
                    false,
                    "Không thể cập nhật chi nhánh. "
                            + "Vui lòng thử lại."
            );
        }

        return new SaveResult(
                true,
                false,
                ""
        );
    }

    private void setSaving(
            boolean saving
    ) {
        isSaving = saving;

        progressAdminBranchFormSaving.setVisibility(
                saving ? View.VISIBLE : View.GONE
        );

        btnAdminBranchFormSave.setEnabled(!saving);
        btnAdminBranchFormCancel.setEnabled(!saving);

        btnAdminBranchFormSave.setText(
                saving
                        ? "Đang lưu..."
                        : isEditMode
                          ? "Lưu thay đổi"
                          : "Thêm chi nhánh"
        );

        edtAdminBranchFormCode.setEnabled(
                !saving && !isEditMode
        );

        edtAdminBranchFormName.setEnabled(!saving);

        edtAdminBranchFormAddress.setEnabled(!saving);

        edtAdminBranchFormWorkingHours.setEnabled(
                !saving
        );

        chipAdminBranchFormActive.setEnabled(!saving);

        chipAdminBranchFormInactive.setEnabled(!saving);
    }

    private void requestExit() {
        if (isSaving) {
            return;
        }

        if (!hasUnsavedChanges()) {
            finish();
            return;
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle("Bỏ thay đổi?")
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
            return false;
        }

        if (isEditMode) {
            if (currentBranch == null) {
                return false;
            }

            return !getInputText(
                    edtAdminBranchFormName
            ).equals(
                    safeText(currentBranch.getName())
            )
                    || !getInputText(
                    edtAdminBranchFormAddress
            ).equals(
                    safeText(currentBranch.getAddress())
            )
                    || !getInputText(
                    edtAdminBranchFormWorkingHours
            ).equals(
                    safeText(currentBranch.getWorkingHours())
            );
        }

        return !getInputText(
                edtAdminBranchFormCode
        ).isEmpty()
                || !getInputText(
                edtAdminBranchFormName
        ).isEmpty()
                || !getInputText(
                edtAdminBranchFormAddress
        ).isEmpty()
                || !getInputText(
                edtAdminBranchFormWorkingHours
        ).isEmpty()
                || chipGroupAdminBranchFormStatus
                .getCheckedChipId()
                == R.id.chipAdminBranchFormInactive;
    }

    private String safeText(
            @Nullable String value
    ) {
        return value == null
                ? ""
                : value.trim();
    }

    private boolean hasValidAdminSession() {
        if (sessionManager == null
                || !sessionManager.isAdmin()) {
            return false;
        }

        String userId = sessionManager.getUserId();

        return userId != null
                && !userId.trim().isEmpty();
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
                AdminBranchFormActivity.this,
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
        if (isEditMode && isFormReady && !isSaving) {
            outState.putString(
                    STATE_NAME,
                    getInputText(edtAdminBranchFormName)
            );

            outState.putString(
                    STATE_ADDRESS,
                    getInputText(edtAdminBranchFormAddress)
            );

            outState.putString(
                    STATE_WORKING_HOURS,
                    getInputText(
                            edtAdminBranchFormWorkingHours
                    )
            );
        }

        super.onSaveInstanceState(outState);
    }

    @Override
    protected void onDestroy() {
        branchExecutor.shutdownNow();

        super.onDestroy();
    }
}
