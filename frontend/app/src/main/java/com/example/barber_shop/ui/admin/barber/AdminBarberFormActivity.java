
package com.example.barber_shop.ui.admin.barber;

import android.app.Activity;
import android.content.Intent;
import android.content.res.Resources;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.ArrayAdapter;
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
import com.example.barber_shop.data.model.Barber;
import com.example.barber_shop.data.model.Branch;
import com.example.barber_shop.data.repository.BarberRepository;
import com.example.barber_shop.data.repository.BranchRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Pattern;

public class AdminBarberFormActivity extends AppCompatActivity {

    public static final String EXTRA_BARBER_ID =
            AdminBarberDetailActivity.EXTRA_BARBER_ID;

    private static final String TAG =
            "AdminBarberFormActivity";

    private static final String STATE_HAS_DRAFT =
            "state_has_barber_form_draft";

    private static final String STATE_CODE =
            "state_barber_form_code";

    private static final String STATE_NAME =
            "state_barber_form_name";

    private static final String STATE_PHONE =
            "state_barber_form_phone";

    private static final String STATE_BRANCH_ID =
            "state_barber_form_branch_id";

    private static final String STATE_SPECIALTY =
            "state_barber_form_specialty";

    private static final String STATE_EXPERIENCE =
            "state_barber_form_experience";

    private static final String STATE_STATUS =
            "state_barber_form_status";

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private static final Pattern BARBER_ID_PATTERN =
            Pattern.compile("^[A-Za-z0-9_-]{3,30}$");

    private static final Pattern PHONE_PATTERN =
            Pattern.compile("^(0[0-9]{9}|\\+84[0-9]{9})$");

    private MaterialToolbar toolbarAdminBarberForm;

    private NestedScrollView scrollAdminBarberFormContent;

    private ImageView imgAdminBarberFormAvatar;

    private TextView txtAdminBarberFormHeading;
    private TextView txtAdminBarberFormSubtitle;
    private TextView txtAdminBarberFormCurrentStatus;
    private TextView txtAdminBarberFormRating;
    private TextView txtAdminBarberFormError;

    private TextInputLayout tilAdminBarberFormCode;
    private TextInputLayout tilAdminBarberFormName;
    private TextInputLayout tilAdminBarberFormPhone;
    private TextInputLayout tilAdminBarberFormBranch;
    private TextInputLayout tilAdminBarberFormSpecialty;
    private TextInputLayout tilAdminBarberFormExperience;

    private TextInputEditText edtAdminBarberFormCode;
    private TextInputEditText edtAdminBarberFormName;
    private TextInputEditText edtAdminBarberFormPhone;
    private TextInputEditText edtAdminBarberFormSpecialty;
    private TextInputEditText edtAdminBarberFormExperience;

    private MaterialAutoCompleteTextView actAdminBarberFormBranch;

    private ChipGroup chipGroupAdminBarberFormStatus;

    private View layoutAdminBarberFormCreateStatus;
    private View layoutAdminBarberFormEditStatus;
    private View layoutAdminBarberFormLoading;
    private View layoutAdminBarberFormError;
    private View layoutAdminBarberFormActions;

    private View btnAdminBarberFormRetry;
    private View btnAdminBarberFormCancel;
    private View btnAdminBarberFormSave;

    private ProgressBar progressAdminBarberFormSaving;

    private SessionManager sessionManager;

    private final ExecutorService barberExecutor =
            Executors.newSingleThreadExecutor();

    private final List<Branch> managedBranches =
            new ArrayList<>();

    private final List<BranchOption> branchOptions =
            new ArrayList<>();

    @Nullable
    private Barber currentBarber;

    @Nullable
    private Bundle pendingDraft;

    @Nullable
    private List<String> initialFormValues;

    private String barberId = "";
    private String selectedBranchId = "";

    private boolean isEditMode = false;
    private boolean isFormReady = false;
    private boolean isSaving = false;
    private boolean isRedirectingToLogin = false;

    private int loadRequestVersion = 0;

    private enum FormState {
        LOADING,
        CONTENT,
        ERROR
    }

    private static final class BranchOption {

        private final String id;
        private final String label;

        private BranchOption(
                @NonNull String id,
                @NonNull String label
        ) {
            this.id = id;
            this.label = label;
        }
    }

    private static final class FormData {

        private final String id;
        private final String name;
        private final String phone;
        private final String branchId;
        private final String specialty;
        private final int experienceYears;
        private final String status;

        private FormData(
                String id,
                String name,
                String phone,
                String branchId,
                String specialty,
                int experienceYears,
                String status
        ) {
            this.id = id;
            this.name = name;
            this.phone = phone;
            this.branchId = branchId;
            this.specialty = specialty;
            this.experienceYears = experienceYears;
            this.status = status;
        }
    }

    @Override
    protected void onCreate(
            @Nullable Bundle savedInstanceState
    ) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);

        if (!hasValidAdminSession()) {
            openLogin();
            return;
        }

        if (savedInstanceState != null
                && savedInstanceState.getBoolean(
                STATE_HAS_DRAFT,
                false
        )) {
            pendingDraft = new Bundle(savedInstanceState);
        }

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_admin_barber_form
        );

        setupWindowInsets();
        initViews();
        readBarberId();
        setupMode();
        setupListeners();
        setupBackHandler();
        loadFormData();
    }

    private void setupWindowInsets() {
        View root = findViewById(
                R.id.adminBarberFormRoot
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
        toolbarAdminBarberForm = findViewById(
                R.id.toolbarAdminBarberForm
        );

        scrollAdminBarberFormContent = findViewById(
                R.id.scrollAdminBarberFormContent
        );

        imgAdminBarberFormAvatar = findViewById(
                R.id.imgAdminBarberFormAvatar
        );

        txtAdminBarberFormHeading = findViewById(
                R.id.txtAdminBarberFormHeading
        );

        txtAdminBarberFormSubtitle = findViewById(
                R.id.txtAdminBarberFormSubtitle
        );

        txtAdminBarberFormCurrentStatus = findViewById(
                R.id.txtAdminBarberFormCurrentStatus
        );

        txtAdminBarberFormRating = findViewById(
                R.id.txtAdminBarberFormRating
        );

        txtAdminBarberFormError = findViewById(
                R.id.txtAdminBarberFormError
        );

        tilAdminBarberFormCode = findViewById(
                R.id.tilAdminBarberFormCode
        );

        tilAdminBarberFormName = findViewById(
                R.id.tilAdminBarberFormName
        );

        tilAdminBarberFormPhone = findViewById(
                R.id.tilAdminBarberFormPhone
        );

        tilAdminBarberFormBranch = findViewById(
                R.id.tilAdminBarberFormBranch
        );

        tilAdminBarberFormSpecialty = findViewById(
                R.id.tilAdminBarberFormSpecialty
        );

        tilAdminBarberFormExperience = findViewById(
                R.id.tilAdminBarberFormExperience
        );

        edtAdminBarberFormCode = findViewById(
                R.id.edtAdminBarberFormCode
        );

        edtAdminBarberFormName = findViewById(
                R.id.edtAdminBarberFormName
        );

        edtAdminBarberFormPhone = findViewById(
                R.id.edtAdminBarberFormPhone
        );

        edtAdminBarberFormSpecialty = findViewById(
                R.id.edtAdminBarberFormSpecialty
        );

        edtAdminBarberFormExperience = findViewById(
                R.id.edtAdminBarberFormExperience
        );

        actAdminBarberFormBranch = findViewById(
                R.id.actAdminBarberFormBranch
        );

        chipGroupAdminBarberFormStatus = findViewById(
                R.id.chipGroupAdminBarberFormStatus
        );

        layoutAdminBarberFormCreateStatus = findViewById(
                R.id.layoutAdminBarberFormCreateStatus
        );

        layoutAdminBarberFormEditStatus = findViewById(
                R.id.layoutAdminBarberFormEditStatus
        );

        layoutAdminBarberFormLoading = findViewById(
                R.id.layoutAdminBarberFormLoading
        );

        layoutAdminBarberFormError = findViewById(
                R.id.layoutAdminBarberFormError
        );

        layoutAdminBarberFormActions = findViewById(
                R.id.layoutAdminBarberFormActions
        );

        btnAdminBarberFormRetry = findViewById(
                R.id.btnAdminBarberFormRetry
        );

        btnAdminBarberFormCancel = findViewById(
                R.id.btnAdminBarberFormCancel
        );

        btnAdminBarberFormSave = findViewById(
                R.id.btnAdminBarberFormSave
        );

        progressAdminBarberFormSaving = findViewById(
                R.id.progressAdminBarberFormSaving
        );
    }

    private void readBarberId() {
        Intent intent = getIntent();

        isEditMode = intent != null
                && intent.hasExtra(EXTRA_BARBER_ID);

        if (!isEditMode) {
            barberId = "";
            return;
        }

        String receivedId = intent.getStringExtra(
                EXTRA_BARBER_ID
        );

        barberId = receivedId == null
                ? ""
                : receivedId.trim();
    }

    private void setupMode() {
        if (isEditMode) {
            toolbarAdminBarberForm.setTitle(
                    "Chỉnh sửa Barber"
            );

            txtAdminBarberFormHeading.setText(
                    "Chỉnh sửa thông tin Barber"
            );

            txtAdminBarberFormSubtitle.setText(
                    "Cập nhật thông tin nhân viên. "
                            + "Mã Barber và trạng thái "
                            + "không được thay đổi tại đây."
            );

            layoutAdminBarberFormCreateStatus.setVisibility(
                    View.GONE
            );

            layoutAdminBarberFormEditStatus.setVisibility(
                    View.VISIBLE
            );

            edtAdminBarberFormCode.setEnabled(false);

            return;
        }

        toolbarAdminBarberForm.setTitle(
                "Thêm Barber"
        );

        txtAdminBarberFormHeading.setText(
                "Thêm Barber mới"
        );

        txtAdminBarberFormSubtitle.setText(
                "Nhập thông tin nhân viên "
                        + "và chọn chi nhánh làm việc."
        );

        layoutAdminBarberFormCreateStatus.setVisibility(
                View.VISIBLE
        );

        layoutAdminBarberFormEditStatus.setVisibility(
                View.GONE
        );

        chipGroupAdminBarberFormStatus.check(
                R.id.chipAdminBarberFormActive
        );

        edtAdminBarberFormCode.setEnabled(true);
    }

    private void setupListeners() {
        toolbarAdminBarberForm.setNavigationOnClickListener(
                v -> attemptToLeave()
        );

        btnAdminBarberFormCancel.setOnClickListener(
                v -> attemptToLeave()
        );

        btnAdminBarberFormSave.setOnClickListener(
                v -> saveBarber()
        );

        btnAdminBarberFormRetry.setOnClickListener(
                v -> loadFormData()
        );

        actAdminBarberFormBranch.setOnItemClickListener(
                (parent, view, position, id) -> {
                    if (position < 0
                            || position >= branchOptions.size()) {
                        return;
                    }

                    selectedBranchId =
                            branchOptions.get(position).id;

                    tilAdminBarberFormBranch.setError(null);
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

    private void loadFormData() {
        if (!ensureAdminSession()) {
            return;
        }

        if (isSaving || barberExecutor.isShutdown()) {
            return;
        }

        if (isEditMode && barberId.isEmpty()) {
            showFormError(
                    "Không tìm thấy mã Barber cần chỉnh sửa."
            );

            return;
        }

        isFormReady = false;

        int currentRequestVersion =
                ++loadRequestVersion;

        showFormState(
                FormState.LOADING
        );

        barberExecutor.execute(() -> {
            try {
                List<Branch> branches =
                        BranchRepository.getManagedBranches(
                                getApplicationContext()
                        );

                Barber barber = null;

                if (isEditMode) {
                    barber =
                            BarberRepository.findManagedById(
                                    getApplicationContext(),
                                    barberId
                            );
                }

                final Barber loadedBarber = barber;

                runOnUiThread(() -> {
                    if (!canHandleLoadResult(
                            currentRequestVersion
                    )) {
                        return;
                    }

                    if (isEditMode && loadedBarber == null) {
                        showFormError(
                                "Barber cần chỉnh sửa "
                                        + "không còn tồn tại "
                                        + "trong dữ liệu quản trị."
                        );

                        return;
                    }

                    if (branches.isEmpty()) {
                        showFormError(
                                "Chưa có chi nhánh nào trong "
                                        + "dữ liệu quản trị. "
                                        + "Vui lòng tạo chi nhánh "
                                        + "trước khi quản lý Barber."
                        );

                        return;
                    }

                    managedBranches.clear();
                    managedBranches.addAll(branches);

                    currentBarber = loadedBarber;

                    populateForm();

                    initialFormValues =
                            captureFormValues();

                    if (pendingDraft != null) {
                        restoreDraft(pendingDraft);
                        pendingDraft = null;
                    }

                    isFormReady = true;

                    showFormState(
                            FormState.CONTENT
                    );

                    setSaving(false);
                });

            } catch (RuntimeException exception) {
                Log.e(
                        TAG,
                        "Không thể tải biểu mẫu Barber.",
                        exception
                );

                runOnUiThread(() -> {
                    if (!canHandleLoadResult(
                            currentRequestVersion
                    )) {
                        return;
                    }

                    showFormError(
                            "Không thể đọc dữ liệu Barber "
                                    + "hoặc chi nhánh đã lưu. "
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

    private void populateForm() {
        clearErrors();

        if (isEditMode && currentBarber != null) {
            Barber barber = currentBarber;

            edtAdminBarberFormCode.setText(
                    barber.getId()
            );

            edtAdminBarberFormName.setText(
                    barber.getName()
            );

            edtAdminBarberFormPhone.setText(
                    barber.getPhone()
            );

            edtAdminBarberFormSpecialty.setText(
                    barber.getSpecialty()
            );

            edtAdminBarberFormExperience.setText(
                    String.valueOf(
                            barber.getExperienceYears()
                    )
            );

            selectedBranchId =
                    barber.getBranchId() == null
                            ? ""
                            : barber.getBranchId().trim();

            bindCurrentStatus(barber);
            bindRating(barber.getRating());
            bindAvatar(barber.getImageResId());

        } else {
            currentBarber = null;

            edtAdminBarberFormCode.setText("");
            edtAdminBarberFormName.setText("");
            edtAdminBarberFormPhone.setText("");
            edtAdminBarberFormSpecialty.setText("");
            edtAdminBarberFormExperience.setText("");

            selectedBranchId = "";

            chipGroupAdminBarberFormStatus.check(
                    R.id.chipAdminBarberFormActive
            );

            txtAdminBarberFormRating.setText(
                    "Chưa có đánh giá"
            );

            bindAvatar(
                    R.drawable.ic_guest_nav_account
            );
        }

        updateBranchOptions();
    }

    private void updateBranchOptions() {
        branchOptions.clear();

        List<String> labels =
                new ArrayList<>();

        String selectedLabel = "";

        for (Branch branch : managedBranches) {
            if (branch == null
                    || branch.getId() == null
                    || branch.getId().trim().isEmpty()) {
                continue;
            }

            String id = branch.getId().trim();

            String name = branch.getName();

            String label;

            if (name == null || name.trim().isEmpty()) {
                label = "Mã chi nhánh: " + id;
            } else {
                label = name.trim() + " (" + id + ")";
            }

            branchOptions.add(
                    new BranchOption(id, label)
            );

            labels.add(label);

            if (id.equalsIgnoreCase(selectedBranchId)) {
                selectedLabel = label;
            }
        }

        ArrayAdapter<String> adapter =
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_list_item_1,
                        labels
                );

        actAdminBarberFormBranch.setAdapter(adapter);

        if (!selectedBranchId.isEmpty()
                && selectedLabel.isEmpty()) {
            selectedLabel =
                    "Mã chi nhánh: "
                            + selectedBranchId
                            + " (không còn tồn tại)";
        }

        actAdminBarberFormBranch.setText(
                selectedLabel,
                false
        );
    }

    private void bindCurrentStatus(
            @NonNull Barber barber
    ) {
        if (barber.isActive()) {
            txtAdminBarberFormCurrentStatus.setText(
                    "Đang hoạt động"
            );

            return;
        }

        if (barber.isInactive()) {
            txtAdminBarberFormCurrentStatus.setText(
                    "Ngừng hoạt động"
            );

            return;
        }

        txtAdminBarberFormCurrentStatus.setText(
                "Chưa xác định"
        );
    }

    private void bindRating(double rating) {
        if (Double.isNaN(rating)
                || Double.isInfinite(rating)
                || rating <= 0
                || rating > 5) {

            txtAdminBarberFormRating.setText(
                    "Chưa có đánh giá"
            );

            return;
        }

        txtAdminBarberFormRating.setText(
                String.format(
                        VIETNAM_LOCALE,
                        "%.1f / 5",
                        rating
                )
        );
    }

    private void bindAvatar(int imageResId) {
        int selectedImage = imageResId;

        if (selectedImage <= 0) {
            selectedImage =
                    R.drawable.ic_guest_nav_account;
        }

        try {
            imgAdminBarberFormAvatar.setImageResource(
                    selectedImage
            );

        } catch (Resources.NotFoundException exception) {
            imgAdminBarberFormAvatar.setImageResource(
                    R.drawable.ic_guest_nav_account
            );
        }
    }

    private void showFormState(
            @NonNull FormState state
    ) {
        boolean isLoading =
                state == FormState.LOADING;

        boolean isContent =
                state == FormState.CONTENT;

        boolean isError =
                state == FormState.ERROR;

        scrollAdminBarberFormContent.setVisibility(
                isContent ? View.VISIBLE : View.GONE
        );

        layoutAdminBarberFormLoading.setVisibility(
                isLoading ? View.VISIBLE : View.GONE
        );

        layoutAdminBarberFormError.setVisibility(
                isError ? View.VISIBLE : View.GONE
        );

        layoutAdminBarberFormActions.setVisibility(
                isContent ? View.VISIBLE : View.GONE
        );
    }

    private void showFormError(
            @NonNull String message
    ) {
        isFormReady = false;

        txtAdminBarberFormError.setText(message);

        showFormState(
                FormState.ERROR
        );
    }

    private void clearErrors() {
        tilAdminBarberFormCode.setError(null);
        tilAdminBarberFormName.setError(null);
        tilAdminBarberFormPhone.setError(null);
        tilAdminBarberFormBranch.setError(null);
        tilAdminBarberFormSpecialty.setError(null);
        tilAdminBarberFormExperience.setError(null);
    }

    @Nullable
    private FormData validateForm() {
        clearErrors();

        String id = getText(
                edtAdminBarberFormCode
        ).trim().toUpperCase(Locale.ROOT);

        String name = getText(
                edtAdminBarberFormName
        ).trim();

        String phone = getText(
                edtAdminBarberFormPhone
        ).replaceAll("[\\s.-]", "");

        String branchId =
                selectedBranchId.trim();

        String specialty = getText(
                edtAdminBarberFormSpecialty
        ).trim();

        String experienceText = getText(
                edtAdminBarberFormExperience
        ).trim();

        if (!BARBER_ID_PATTERN.matcher(id).matches()) {
            tilAdminBarberFormCode.setError(
                    "Mã Barber phải có 3–30 ký tự, "
                            + "chỉ gồm chữ, số, _ hoặc -."
            );

            if (!isEditMode) {
                edtAdminBarberFormCode.requestFocus();
            }

            return null;
        }

        if (name.isEmpty()) {
            tilAdminBarberFormName.setError(
                    "Vui lòng nhập họ tên Barber."
            );

            edtAdminBarberFormName.requestFocus();
            return null;
        }

        if (!PHONE_PATTERN.matcher(phone).matches()) {
            tilAdminBarberFormPhone.setError(
                    "Số điện thoại phải gồm 10 số "
                            + "bắt đầu bằng 0 hoặc dạng +84."
            );

            edtAdminBarberFormPhone.requestFocus();
            return null;
        }

        if (branchId.isEmpty()
                || !isExistingBranch(branchId)) {
            tilAdminBarberFormBranch.setError(
                    "Vui lòng chọn chi nhánh hợp lệ."
            );

            actAdminBarberFormBranch.requestFocus();
            return null;
        }

        if (specialty.isEmpty()) {
            tilAdminBarberFormSpecialty.setError(
                    "Vui lòng nhập chuyên môn."
            );

            edtAdminBarberFormSpecialty.requestFocus();
            return null;
        }

        if (experienceText.isEmpty()) {
            tilAdminBarberFormExperience.setError(
                    "Vui lòng nhập số năm kinh nghiệm."
            );

            edtAdminBarberFormExperience.requestFocus();
            return null;
        }

        int experienceYears;

        try {
            experienceYears =
                    Integer.parseInt(experienceText);

        } catch (NumberFormatException exception) {
            tilAdminBarberFormExperience.setError(
                    "Số năm kinh nghiệm không hợp lệ."
            );

            edtAdminBarberFormExperience.requestFocus();
            return null;
        }

        if (experienceYears < 0
                || experienceYears > 100) {
            tilAdminBarberFormExperience.setError(
                    "Số năm kinh nghiệm phải từ 0 đến 100."
            );

            edtAdminBarberFormExperience.requestFocus();
            return null;
        }

        String status = getSelectedStatus();

        if (!Barber.STATUS_ACTIVE.equals(status)
                && !Barber.STATUS_INACTIVE.equals(status)) {
            Toast.makeText(
                    this,
                    "Trạng thái Barber chưa hợp lệ.",
                    Toast.LENGTH_SHORT
            ).show();

            return null;
        }

        return new FormData(
                id,
                name,
                phone,
                branchId,
                specialty,
                experienceYears,
                status
        );
    }

    private boolean isExistingBranch(
            @NonNull String branchId
    ) {
        for (BranchOption option : branchOptions) {
            if (option.id.equalsIgnoreCase(branchId)) {
                return true;
            }
        }

        return false;
    }

    @NonNull
    private String getSelectedStatus() {
        if (isEditMode) {
            return currentBarber == null
                    ? Barber.STATUS_UNKNOWN
                    : currentBarber.getStatus();
        }

        int checkedId =
                chipGroupAdminBarberFormStatus
                        .getCheckedChipId();

        if (checkedId
                == R.id.chipAdminBarberFormActive) {
            return Barber.STATUS_ACTIVE;
        }

        if (checkedId
                == R.id.chipAdminBarberFormInactive) {
            return Barber.STATUS_INACTIVE;
        }

        return Barber.STATUS_UNKNOWN;
    }

    private void saveBarber() {
        if (!ensureAdminSession()) {
            return;
        }

        if (!isFormReady
                || isSaving
                || barberExecutor.isShutdown()) {
            return;
        }

        FormData formData = validateForm();

        if (formData == null) {
            return;
        }

        isSaving = true;
        setSaving(true);

        barberExecutor.execute(() -> {
            boolean saved = false;
            String errorMessage = null;

            try {
                Branch branch =
                        BranchRepository.findManagedById(
                                getApplicationContext(),
                                formData.branchId
                        );

                if (branch == null) {
                    errorMessage =
                            "Chi nhánh đã chọn "
                                    + "không còn tồn tại.";
                } else if (isEditMode) {
                    Barber latestBarber =
                            BarberRepository.findManagedById(
                                    getApplicationContext(),
                                    barberId
                            );

                    if (latestBarber == null) {
                        errorMessage =
                                "Barber cần chỉnh sửa "
                                        + "không còn tồn tại.";
                    } else {
                        Barber updatedBarber = new Barber(
                                latestBarber.getId(),
                                formData.name,
                                formData.branchId,
                                formData.specialty,
                                formData.experienceYears,
                                latestBarber.getRating(),
                                latestBarber.getImageResId(),
                                formData.phone,
                                latestBarber.getStatus()
                        );

                        saved =
                                BarberRepository.updateManagedBarber(
                                        getApplicationContext(),
                                        updatedBarber
                                );
                    }

                } else {
                    Barber existingBarber =
                            BarberRepository.findManagedById(
                                    getApplicationContext(),
                                    formData.id
                            );

                    if (existingBarber != null) {
                        errorMessage =
                                "Mã Barber đã tồn tại. "
                                        + "Vui lòng sử dụng mã khác.";
                    } else {
                        Barber newBarber = new Barber(
                                formData.id,
                                formData.name,
                                formData.branchId,
                                formData.specialty,
                                formData.experienceYears,
                                0.0,
                                R.drawable.ic_guest_nav_account,
                                formData.phone,
                                formData.status
                        );

                        saved =
                                BarberRepository.addManagedBarber(
                                        getApplicationContext(),
                                        newBarber
                                );
                    }
                }

            } catch (RuntimeException exception) {
                Log.e(
                        TAG,
                        "Không thể lưu thông tin Barber.",
                        exception
                );

                errorMessage =
                        "Đã xảy ra lỗi khi lưu dữ liệu Barber.";
            }

            final boolean saveSucceeded = saved;
            final String finalErrorMessage = errorMessage;

            runOnUiThread(() -> {
                if (isFinishing()
                        || isDestroyed()
                        || isRedirectingToLogin) {
                    return;
                }

                if (!ensureAdminSession()) {
                    return;
                }

                isSaving = false;
                setSaving(false);

                if (saveSucceeded) {
                    Toast.makeText(
                            this,
                            isEditMode
                                    ? "Đã cập nhật Barber thành công."
                                    : "Đã thêm Barber thành công.",
                            Toast.LENGTH_SHORT
                    ).show();

                    Intent resultIntent = new Intent();

                    resultIntent.putExtra(
                            EXTRA_BARBER_ID,
                            formData.id
                    );

                    setResult(
                            Activity.RESULT_OK,
                            resultIntent
                    );

                    finish();
                    return;
                }

                Toast.makeText(
                        this,
                        finalErrorMessage == null
                                ? "Không thể lưu thông tin Barber."
                                : finalErrorMessage,
                        Toast.LENGTH_LONG
                ).show();
            });
        });
    }

    private void setSaving(boolean saving) {
        progressAdminBarberFormSaving.setVisibility(
                saving ? View.VISIBLE : View.GONE
        );

        btnAdminBarberFormSave.setEnabled(
                !saving
        );

        btnAdminBarberFormCancel.setEnabled(
                !saving
        );

        edtAdminBarberFormCode.setEnabled(
                !saving && !isEditMode
        );

        edtAdminBarberFormName.setEnabled(
                !saving
        );

        edtAdminBarberFormPhone.setEnabled(
                !saving
        );

        edtAdminBarberFormSpecialty.setEnabled(
                !saving
        );

        edtAdminBarberFormExperience.setEnabled(
                !saving
        );

        actAdminBarberFormBranch.setEnabled(
                !saving
        );

        chipGroupAdminBarberFormStatus.setEnabled(
                !saving && !isEditMode
        );

        findViewById(
                R.id.chipAdminBarberFormActive
        ).setEnabled(
                !saving && !isEditMode
        );

        findViewById(
                R.id.chipAdminBarberFormInactive
        ).setEnabled(
                !saving && !isEditMode
        );
    }

    private void attemptToLeave() {
        if (isSaving) {
            Toast.makeText(
                    this,
                    "Đang lưu thông tin Barber.",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        if (!hasUnsavedChanges()) {
            finish();
            return;
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle("Hủy thay đổi?")
                .setMessage(
                        "Bạn có những thay đổi chưa lưu. "
                                + "Bạn có chắc muốn rời biểu mẫu không?"
                )
                .setNegativeButton(
                        "Tiếp tục chỉnh sửa",
                        (dialog, which) -> dialog.dismiss()
                )
                .setPositiveButton(
                        "Rời biểu mẫu",
                        (dialog, which) -> finish()
                )
                .show();
    }

    private boolean hasUnsavedChanges() {
        return isFormReady
                && initialFormValues != null
                && !initialFormValues.equals(
                captureFormValues()
        );
    }

    @NonNull
    private List<String> captureFormValues() {
        List<String> values = new ArrayList<>();

        values.add(getText(edtAdminBarberFormCode));
        values.add(getText(edtAdminBarberFormName));
        values.add(getText(edtAdminBarberFormPhone));
        values.add(selectedBranchId);
        values.add(getText(edtAdminBarberFormSpecialty));
        values.add(getText(edtAdminBarberFormExperience));
        values.add(getSelectedStatus());

        return values;
    }

    @NonNull
    private String getText(
            @Nullable TextInputEditText editText
    ) {
        if (editText == null
                || editText.getText() == null) {
            return "";
        }

        return editText.getText().toString();
    }

    private void restoreDraft(
            @NonNull Bundle savedState
    ) {
        edtAdminBarberFormCode.setText(
                savedState.getString(
                        STATE_CODE,
                        ""
                )
        );

        edtAdminBarberFormName.setText(
                savedState.getString(
                        STATE_NAME,
                        ""
                )
        );

        edtAdminBarberFormPhone.setText(
                savedState.getString(
                        STATE_PHONE,
                        ""
                )
        );

        edtAdminBarberFormSpecialty.setText(
                savedState.getString(
                        STATE_SPECIALTY,
                        ""
                )
        );

        edtAdminBarberFormExperience.setText(
                savedState.getString(
                        STATE_EXPERIENCE,
                        ""
                )
        );

        selectedBranchId = savedState.getString(
                STATE_BRANCH_ID,
                ""
        );

        updateBranchOptions();

        if (!isEditMode) {
            String savedStatus = savedState.getString(
                    STATE_STATUS,
                    Barber.STATUS_ACTIVE
            );

            if (Barber.STATUS_INACTIVE.equals(savedStatus)) {
                chipGroupAdminBarberFormStatus.check(
                        R.id.chipAdminBarberFormInactive
                );
            } else {
                chipGroupAdminBarberFormStatus.check(
                        R.id.chipAdminBarberFormActive
                );
            }
        }
    }

    @Override
    protected void onSaveInstanceState(
            @NonNull Bundle outState
    ) {
        if (isFormReady) {
            outState.putBoolean(
                    STATE_HAS_DRAFT,
                    true
            );

            outState.putString(
                    STATE_CODE,
                    getText(edtAdminBarberFormCode)
            );

            outState.putString(
                    STATE_NAME,
                    getText(edtAdminBarberFormName)
            );

            outState.putString(
                    STATE_PHONE,
                    getText(edtAdminBarberFormPhone)
            );

            outState.putString(
                    STATE_BRANCH_ID,
                    selectedBranchId
            );

            outState.putString(
                    STATE_SPECIALTY,
                    getText(edtAdminBarberFormSpecialty)
            );

            outState.putString(
                    STATE_EXPERIENCE,
                    getText(edtAdminBarberFormExperience)
            );

            outState.putString(
                    STATE_STATUS,
                    getSelectedStatus()
            );
        }

        super.onSaveInstanceState(outState);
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
                AdminBarberFormActivity.this,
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
        barberExecutor.shutdownNow();

        super.onDestroy();
    }
}
