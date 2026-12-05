
package com.example.barber_shop.ui.admin.barber;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.ArrayAdapter;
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
import com.example.barber_shop.data.remote.dto.response.BarberResponse;
import com.example.barber_shop.data.remote.dto.response.BranchResponse;
import com.example.barber_shop.data.repository.AdminBarberRemoteRepository;
import com.example.barber_shop.data.repository.AdminBranchRemoteRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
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

public class AdminBarberFormActivity extends AppCompatActivity {

    public static final String EXTRA_BARBER_ID =
            AdminBarberDetailActivity.EXTRA_BARBER_ID;

    private static final String STATE_DRAFT =
            "state_admin_barber_form_draft";

    private static final String STATE_SESSION =
            "state_admin_barber_form_session";

    private static final String STATE_SAVING =
            "state_admin_barber_form_saving";

    private static final String STATE_BARBER_ID =
            "state_admin_barber_form_id";

    private static final Pattern UUID_PATTERN =
            Pattern.compile(
                    "^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$",
                    Pattern.CASE_INSENSITIVE
            );

    private static final int MAX_IMAGE_BYTES =
            5 * 1024 * 1024;

    private static final OkHttpClient IMAGE_CLIENT =
            new OkHttpClient.Builder()
                    .connectTimeout(10, TimeUnit.SECONDS)
                    .readTimeout(15, TimeUnit.SECONDS)
                    .callTimeout(20, TimeUnit.SECONDS)
                    .build();

    private static final int FIELD_NAME = 0;
    private static final int FIELD_BRANCH = 1;
    private static final int FIELD_EXPERIENCE = 2;
    private static final int FIELD_BIO = 3;
    private static final int FIELD_IMAGE = 4;

    private MaterialToolbar toolbar;

    private MaterialAutoCompleteTextView branchDropdown;

    private TextInputEditText edtName;
    private TextInputEditText edtExperience;
    private TextInputEditText edtBio;
    private TextInputEditText edtImageUrl;

    private TextInputLayout tilName;
    private TextInputLayout tilBranch;
    private TextInputLayout tilExperience;
    private TextInputLayout tilBio;
    private TextInputLayout tilImageUrl;

    private MaterialButton btnSave;
    private MaterialButton btnCancel;
    private MaterialButton btnPreviewImage;

    private ImageView imgAvatar;

    private SessionManager sessionManager;

    private SessionManager.SessionSnapshot screenSession;

    private final List<BranchResponse> managedBranches =
            new ArrayList<>();

    private final List<BranchOption> branchOptions =
            new ArrayList<>();

    @Nullable
    private BarberResponse currentBarber;

    @Nullable
    private String[] pendingDraft;

    @Nullable
    private Call imageCall;

    private String[] initialFormValues = {
            "", "", "0", "", ""
    };

    private String barberId = "";

    private String selectedBranchId = "";

    private boolean isEditMode;
    private boolean isFormReady;
    private boolean isSaving;
    private boolean isImageLoading;
    private boolean isRedirectingToLogin;
    private boolean wasSavingBeforeRecreation;

    private int requestVersion;

    private enum FormState {
        LOADING,
        CONTENT,
        ERROR
    }

    private static final class BranchOption {

        private final String id;

        private final String label;

        private final boolean active;

        private BranchOption(
                @NonNull String id,
                @NonNull String label,
                boolean active
        ) {
            this.id = id;
            this.label = label;
            this.active = active;
        }

        @NonNull
        @Override
        public String toString() {
            return label;
        }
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
                R.layout.activity_admin_barber_form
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

        if (isFinishing()
                || isDestroyed()
                || isRedirectingToLogin) {

            return;
        }

        ensureAdminSession();
    }

    private void setupWindowInsets() {

        View root = view(
                R.id.adminBarberFormRoot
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
                R.id.toolbarAdminBarberForm
        );

        imgAvatar = findViewById(
                R.id.imgAdminBarberFormAvatar
        );

        edtName = findViewById(
                R.id.edtAdminBarberFormName
        );

        edtExperience = findViewById(
                R.id.edtAdminBarberFormExperience
        );

        edtBio = findViewById(
                R.id.edtAdminBarberFormBio
        );

        edtImageUrl = findViewById(
                R.id.edtAdminBarberFormImageUrl
        );

        branchDropdown = findViewById(
                R.id.actAdminBarberFormBranch
        );

        tilName = findViewById(
                R.id.tilAdminBarberFormName
        );

        tilBranch = findViewById(
                R.id.tilAdminBarberFormBranch
        );

        tilExperience = findViewById(
                R.id.tilAdminBarberFormExperience
        );

        tilBio = findViewById(
                R.id.tilAdminBarberFormBio
        );

        tilImageUrl = findViewById(
                R.id.tilAdminBarberFormImageUrl
        );

        btnSave = findViewById(
                R.id.btnAdminBarberFormSave
        );

        btnCancel = findViewById(
                R.id.btnAdminBarberFormCancel
        );

        btnPreviewImage = findViewById(
                R.id.btnAdminBarberFormPreviewImage
        );

        edtName.setSaveEnabled(false);
        edtExperience.setSaveEnabled(false);
        edtBio.setSaveEnabled(false);
        edtImageUrl.setSaveEnabled(false);

        branchDropdown.setSaveEnabled(false);

        branchDropdown.setKeyListener(null);
    }

    private void readFormMode() {

        Intent intent = getIntent();

        isEditMode = intent != null
                && intent.hasExtra(EXTRA_BARBER_ID);

        barberId = isEditMode
                ? safeText(
                intent.getStringExtra(
                        EXTRA_BARBER_ID
                )
        )
                : "";
    }

    private void setupFormMode() {

        if (isEditMode) {

            toolbar.setTitle(
                    "Chỉnh sửa Barber"
            );

            text(
                    R.id.txtAdminBarberFormHeading
            ).setText(
                    "Chỉnh sửa Barber"
            );

            text(
                    R.id.txtAdminBarberFormSubtitle
            ).setText(
                    "Cập nhật thông tin nhân viên "
                            + "và chi nhánh làm việc."
            );

            text(
                    R.id.txtAdminBarberFormAccountNote
            ).setText(
                    "Mã Barber không thể thay đổi. "
                            + "Tài khoản đăng nhập và trạng thái "
                            + "được quản lý tại màn hình chi tiết."
            );

        } else {

            toolbar.setTitle(
                    "Thêm Barber"
            );

            text(
                    R.id.txtAdminBarberFormHeading
            ).setText(
                    "Thêm Barber mới"
            );

            text(
                    R.id.txtAdminBarberFormSubtitle
            ).setText(
                    "Nhập thông tin nhân viên "
                            + "và chọn chi nhánh làm việc."
            );

            text(
                    R.id.txtAdminBarberFormAccountNote
            ).setText(
                    "Mã Barber được hệ thống tự động tạo. "
                            + "Sau khi lưu hồ sơ, Admin có thể "
                            + "tạo tài khoản đăng nhập "
                            + "tại màn hình chi tiết Barber."
            );
        }

        visible(
                R.id.layoutAdminBarberFormEditStatus,
                isEditMode
        );

        visible(
                R.id.cardAdminBarberFormBranchNote,
                isEditMode
        );

        visible(
                R.id.layoutAdminBarberFormCreateStatus,
                false
        );

        visible(
                R.id.txtAdminBarberFormRating,
                false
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

        view(R.id.btnAdminBarberFormRetry)
                .setOnClickListener(
                        v -> loadFormData()
                );

        btnPreviewImage.setOnClickListener(
                v -> {

                    if (isFormReady
                            && !isSaving
                            && ensureAdminSession()) {

                        previewImage(
                                getInputText(edtImageUrl)
                        );
                    }
                });

        branchDropdown.setOnItemClickListener(
                (parent, v, position, id) -> {

                    Object item =
                            parent.getItemAtPosition(position);

                    if (item instanceof BranchOption
                            && isFormReady
                            && !isSaving) {

                        BranchOption option =
                                (BranchOption) item;

                        selectedBranchId =
                                option.id;

                        tilBranch.setError(null);

                        updateBranchNote();
                    }
                }
        );

        edtImageUrl.addTextChangedListener(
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
                        cancelImageRequest();

                        showDefaultImage();

                        tilImageUrl.setError(null);

                        showImageMessage(
                                "",
                                R.color.text_secondary
                        );

                        updateActionState();
                    }

                    @Override
                    public void afterTextChanged(
                            Editable editable
                    ) {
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

    private void loadFormData() {

        if (!ensureAdminSession() || isSaving) {

            return;
        }

        if (isEditMode && !isValidUuid(barberId)) {

            showFormError(
                    "Không tìm thấy ID Barber hợp lệ."
            );

            return;
        }

        if (isFormReady) {

            pendingDraft =
                    captureFormValues();
        }

        int version =
                ++requestVersion;

        currentBarber = null;

        managedBranches.clear();

        branchOptions.clear();

        cancelImageRequest();

        showFormState(
                FormState.LOADING
        );

        AdminBranchRemoteRepository.getBranches(
                this,
                null,
                AdminBranchRemoteRepository.STATUS_ALL,
                new AdminBranchRemoteRepository
                        .ResultCallback<List<BranchResponse>>() {

                    @Override
                    public void onSuccess(
                            @NonNull List<BranchResponse> branches
                    ) {
                        if (!canHandleResult(version)) {

                            return;
                        }

                        managedBranches.clear();

                        managedBranches.addAll(branches);

                        if (isEditMode) {

                            loadBarberForEdit(version);

                        } else {

                            prepareCreateForm();
                        }
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canHandleResult(version)) {

                            return;
                        }

                        showFormError(
                                "Không thể tải danh sách chi nhánh."
                                        + "\n" + message
                        );
                    }
                }
        );
    }

    private void loadBarberForEdit(
            int version
    ) {
        AdminBarberRemoteRepository.getBarberById(
                this,
                barberId,
                new AdminBarberRemoteRepository
                        .ResultCallback<BarberResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull BarberResponse barber
                    ) {
                        if (!canHandleResult(version)) {

                            return;
                        }

                        if (!barberId.equalsIgnoreCase(
                                barber.getId()
                        )) {

                            showFormError(
                                    "Thông tin Barber trả về "
                                            + "không chính xác."
                            );

                            return;
                        }

                        currentBarber = barber;

                        prepareEditForm(barber);
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canHandleResult(version)) {

                            return;
                        }

                        showFormError(message);
                    }
                }
        );
    }

    private void prepareCreateForm() {

        initialFormValues = new String[] {
                "",
                "",
                "0",
                "",
                ""
        };

        setFormValues(
                initialFormValues
        );

        completeFormPreparation();
    }

    private void prepareEditForm(
            @NonNull BarberResponse barber
    ) {
        initialFormValues = new String[] {
                safeText(barber.getName()),
                safeText(barber.getBranchId()),
                String.valueOf(
                        barber.getExperienceYears()
                ),
                safeText(barber.getBio()),
                safeText(barber.getImageUrl())
        };

        setFormValues(
                initialFormValues
        );

        bindCurrentStatus(
                barber.getStatus()
        );

        completeFormPreparation();
    }

    private void completeFormPreparation() {

        if (pendingDraft != null
                && pendingDraft.length == 5) {

            setFormValues(
                    pendingDraft
            );
        }

        pendingDraft = null;

        updateBranchOptions();

        clearErrors();

        showFormState(
                FormState.CONTENT
        );

        if (branchOptions.isEmpty()) {

            tilBranch.setError(
                    "Hiện không có chi nhánh "
                            + "đang hoạt động."
            );

        } else if (!selectedBranchId.isEmpty()
                && findBranchOption(selectedBranchId) == null) {

            tilBranch.setError(
                    "Chi nhánh đã chọn không còn hợp lệ. "
                            + "Vui lòng chọn lại."
            );
        }

        updateBranchNote();

        String imageUrl =
                getInputText(edtImageUrl);

        if (!imageUrl.isEmpty()) {

            previewImage(imageUrl);

        } else {

            showDefaultImage();
        }

        showInterruptedSaveWarning();
    }

    private void updateBranchOptions() {

        branchOptions.clear();

        String currentBranchId =
                currentBarber == null
                        ? ""
                        : safeText(
                        currentBarber.getBranchId()
                );

        for (BranchResponse branch : managedBranches) {

            if (branch == null
                    || !isValidUuid(branch.getId())) {

                continue;
            }

            boolean isCurrentBranch =
                    branch.getId().equalsIgnoreCase(
                            currentBranchId
                    );

            if (!branch.isActive()
                    && !isCurrentBranch) {

                continue;
            }

            String label =
                    displayText(
                            branch.getName(),
                            "Chi nhánh chưa có tên"
                    );

            if (!branch.isActive()) {

                label +=
                        " (Ngừng hoạt động)";
            }

            if (isCurrentBranch) {

                label +=
                        " - Hiện tại";
            }

            branchOptions.add(
                    new BranchOption(
                            branch.getId(),
                            label,
                            branch.isActive()
                    )
            );
        }

        if (isEditMode
                && isValidUuid(currentBranchId)
                && findBranchOption(currentBranchId) == null) {

            branchOptions.add(
                    new BranchOption(
                            currentBranchId,
                            "Chi nhánh hiện tại "
                                    + "(Chưa tải được thông tin)",
                            false
                    )
            );
        }

        ArrayAdapter<BranchOption> adapter =
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_dropdown_item_1line,
                        new ArrayList<>(branchOptions)
                );

        branchDropdown.setAdapter(adapter);

        BranchOption selectedOption =
                findBranchOption(
                        selectedBranchId
                );

        branchDropdown.setText(
                selectedOption == null
                        ? ""
                        : selectedOption.label,
                false
        );
    }

    @Nullable
    private BranchOption findBranchOption(
            @Nullable String branchId
    ) {
        if (isBlank(branchId)) {

            return null;
        }

        for (BranchOption option : branchOptions) {

            if (option.id.equalsIgnoreCase(branchId)) {

                return option;
            }
        }

        return null;
    }

    private void updateBranchNote() {

        if (!isEditMode
                || currentBarber == null) {

            visible(
                    R.id.cardAdminBarberFormBranchNote,
                    false
            );

            return;
        }

        visible(
                R.id.cardAdminBarberFormBranchNote,
                true
        );

        boolean branchChanged =
                !selectedBranchId.equalsIgnoreCase(
                        safeText(currentBarber.getBranchId())
                );

        TextView note = text(
                R.id.txtAdminBarberFormBranchNote
        );

        if (branchChanged) {

            note.setText(
                    "Bạn đang thay đổi chi nhánh làm việc. "
                            + "Backend sẽ kiểm tra các lịch hẹn "
                            + "chưa hoàn thành trước khi "
                            + "cho phép chuyển chi nhánh."
            );

        } else {

            note.setText(
                    "Bạn đang giữ nguyên chi nhánh hiện tại. "
                            + "Các thông tin khác của Barber "
                            + "vẫn có thể được cập nhật."
            );
        }
    }

    private void bindCurrentStatus(
            @Nullable String status
    ) {
        String label;

        int statusColor;

        if ("ACTIVE".equalsIgnoreCase(status)) {

            label = "Đang hoạt động";

            statusColor =
                    R.color.status_completed;

        } else if ("INACTIVE".equalsIgnoreCase(status)) {

            label = "Ngừng hoạt động";

            statusColor =
                    R.color.status_cancelled;

        } else {

            label = "Chưa xác định";

            statusColor =
                    R.color.text_secondary;
        }

        TextView statusText = text(
                R.id.txtAdminBarberFormCurrentStatus
        );

        statusText.setText(label);

        statusText.setTextColor(
                color(statusColor)
        );
    }

    private void showFormState(
            @NonNull FormState state
    ) {
        isFormReady =
                state == FormState.CONTENT;

        visible(
                R.id.scrollAdminBarberFormContent,
                isFormReady
        );

        visible(
                R.id.layoutAdminBarberFormActions,
                isFormReady
        );

        visible(
                R.id.layoutAdminBarberFormLoading,
                state == FormState.LOADING
        );

        visible(
                R.id.layoutAdminBarberFormError,
                state == FormState.ERROR
        );

        view(R.id.btnAdminBarberFormRetry)
                .setEnabled(
                        state != FormState.LOADING
                );

        updateActionState();
    }

    private void showFormError(
            @Nullable String message
    ) {
        text(
                R.id.txtAdminBarberFormError
        ).setText(
                displayText(
                        message,
                        "Không thể tải dữ liệu biểu mẫu Barber."
                                + " Vui lòng thử lại."
                )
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

        clearErrors();

        String[] values =
                captureFormValues();

        if (!validateInput(values)) {

            return;
        }

        if (isEditMode) {

            if (currentBarber == null) {

                pendingDraft = values;

                showFormError(
                        "Không tìm thấy hồ sơ Barber "
                                + "cần chỉnh sửa."
                );

                return;
            }

            if (Arrays.equals(
                    values,
                    initialFormValues
            )) {

                Toast.makeText(
                        this,
                        "Bạn chưa thay đổi thông tin Barber.",
                        Toast.LENGTH_SHORT
                ).show();

                return;
            }

            boolean branchChanged =
                    !values[FIELD_BRANCH].equalsIgnoreCase(
                            currentBarber.getBranchId()
                    );

            if (branchChanged) {

                showChangeBranchConfirmation(values);

                return;
            }
        }

        saveBarber(values);
    }

    private boolean validateInput(
            @NonNull String[] values
    ) {
        String name =
                values[FIELD_NAME];

        String branchId =
                values[FIELD_BRANCH];

        String experience =
                values[FIELD_EXPERIENCE];

        String bio =
                values[FIELD_BIO];

        String imageUrl =
                values[FIELD_IMAGE];

        boolean valid = true;

        if (name.length() < 2
                || name.length() > 100
                || name.indexOf('\u0000') >= 0) {

            tilName.setError(
                    "Tên Barber phải từ 2 đến 100 ký tự hợp lệ."
            );

            valid = false;
        }

        BranchOption branchOption =
                findBranchOption(branchId);

        if (!isValidUuid(branchId)
                || branchOption == null) {

            tilBranch.setError(
                    "Vui lòng chọn chi nhánh hợp lệ."
            );

            valid = false;

        } else {

            boolean keepsCurrentBranch =
                    isEditMode
                            && currentBarber != null
                            && branchId.equalsIgnoreCase(
                            currentBarber.getBranchId()
                    );

            if (!keepsCurrentBranch
                    && !branchOption.active) {

                tilBranch.setError(
                        "Chi nhánh được chọn phải đang hoạt động."
                );

                valid = false;
            }
        }

        if (!experience.matches("[0-9]{1,2}")) {

            tilExperience.setError(
                    "Vui lòng nhập số nguyên từ 0 đến 60."
            );

            valid = false;

        } else {

            int experienceYears =
                    Integer.parseInt(experience);

            if (experienceYears < 0
                    || experienceYears > 60) {

                tilExperience.setError(
                        "Số năm kinh nghiệm phải từ 0 đến 60."
                );

                valid = false;
            }
        }

        if (bio.length() > 1000
                || bio.indexOf('\u0000') >= 0) {

            tilBio.setError(
                    "Tiểu sử phải hợp lệ "
                            + "và không vượt quá 1000 ký tự."
            );

            valid = false;
        }

        if (!imageUrl.isEmpty()
                && !isValidImageUrl(imageUrl)) {

            tilImageUrl.setError(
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

        if (tilName.getError() != null) {

            edtName.requestFocus();

        } else if (tilBranch.getError() != null) {

            branchDropdown.requestFocus();

        } else if (tilExperience.getError() != null) {

            edtExperience.requestFocus();

        } else if (tilBio.getError() != null) {

            edtBio.requestFocus();

        } else if (tilImageUrl.getError() != null) {

            edtImageUrl.requestFocus();
        }
    }

    private void clearErrors() {

        tilName.setError(null);

        tilBranch.setError(null);

        tilExperience.setError(null);

        tilBio.setError(null);

        tilImageUrl.setError(null);
    }

    private void showChangeBranchConfirmation(
            @NonNull String[] values
    ) {
        BranchOption option =
                findBranchOption(
                        values[FIELD_BRANCH]
                );

        if (option == null || !option.active) {

            tilBranch.setError(
                    "Chi nhánh mới không hợp lệ."
            );

            return;
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle(
                        "Xác nhận chuyển chi nhánh"
                )
                .setMessage(
                        "Bạn có muốn chuyển Barber sang \""
                                + option.label
                                + "\" không?\n\n"
                                + "Hệ thống sẽ kiểm tra các lịch hẹn "
                                + "liên quan trước khi cho phép cập nhật."
                )
                .setNegativeButton(
                        "Hủy",
                        (dialog, which) -> dialog.dismiss()
                )
                .setPositiveButton(
                        "Xác nhận",
                        (dialog, which) -> {

                            if (!Arrays.equals(
                                    values,
                                    captureFormValues()
                            )) {

                                validateAndSave();

                                return;
                            }

                            saveBarber(values);
                        }
                )
                .show();
    }

    private void saveBarber(
            @NonNull String[] values
    ) {
        if (!ensureAdminSession()
                || !isFormReady
                || isSaving) {

            return;
        }

        if (!validateInput(values)) {

            return;
        }

        if (isEditMode && currentBarber == null) {

            return;
        }

        int experienceYears =
                Integer.parseInt(
                        values[FIELD_EXPERIENCE]
                );

        String branchId =
                values[FIELD_BRANCH];

        String branchIdForUpdate =
                isEditMode
                        && branchId.equalsIgnoreCase(
                        currentBarber.getBranchId()
                )
                        ? null
                        : branchId;

        int version =
                ++requestVersion;

        cancelImageRequest();

        isSaving = true;

        updateActionState();

        AdminBarberRemoteRepository
                .ResultCallback<BarberResponse> callback =
                new AdminBarberRemoteRepository
                        .ResultCallback<BarberResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull BarberResponse barber
                    ) {
                        if (!canHandleResult(version)) {

                            return;
                        }

                        isSaving = false;

                        updateActionState();

                        if (!isValidUuid(barber.getId())
                                || (
                                isEditMode
                                        && !barberId.equalsIgnoreCase(
                                        barber.getId()
                                )
                        )) {

                            showSaveError(
                                    "Không thể xác nhận hồ sơ "
                                            + "Barber đã được lưu."
                            );

                            return;
                        }

                        handleSaveSuccess(barber);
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

            AdminBarberRemoteRepository.updateBarber(
                    this,
                    barberId,
                    branchIdForUpdate,
                    values[FIELD_NAME],
                    values[FIELD_BIO],
                    experienceYears,
                    values[FIELD_IMAGE],
                    callback
            );

        } else {

            AdminBarberRemoteRepository.createBarber(
                    this,
                    branchId,
                    values[FIELD_NAME],
                    values[FIELD_BIO],
                    experienceYears,
                    values[FIELD_IMAGE],
                    callback
            );
        }
    }

    private void handleSaveSuccess(
            @NonNull BarberResponse barber
    ) {
        currentBarber = barber;

        initialFormValues =
                captureFormValues();

        Toast.makeText(
                this,
                isEditMode
                        ? "Đã cập nhật Barber thành công."
                        : "Đã thêm Barber thành công.",
                Toast.LENGTH_SHORT
        ).show();

        Intent resultIntent =
                new Intent();

        resultIntent.putExtra(
                EXTRA_BARBER_ID,
                barber.getId()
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
                displayText(
                        message,
                        "Không thể xác nhận kết quả lưu Barber."
                );

        new MaterialAlertDialogBuilder(this)
                .setTitle(
                        "Không thể xác nhận lưu Barber"
                )
                .setMessage(
                        errorMessage
                                + "\n\n"
                                + "Thông tin bạn đã nhập vẫn được giữ lại. "
                                + "Nếu kết nối bị gián đoạn khi lưu, "
                                + "hãy kiểm tra dữ liệu trên hệ thống "
                                + "trước khi gửi lại yêu cầu."
                )
                .setNegativeButton(
                        "Tiếp tục chỉnh sửa",
                        (dialog, which) -> dialog.dismiss()
                )
                .setPositiveButton(
                        "Quay lại kiểm tra",
                        (dialog, which) -> attemptToLeave()
                )
                .show();
    }

    private void updateActionState() {

        boolean canEdit =
                isFormReady && !isSaving;

        edtName.setEnabled(canEdit);

        edtExperience.setEnabled(canEdit);

        edtBio.setEnabled(canEdit);

        edtImageUrl.setEnabled(canEdit);

        tilName.setEnabled(canEdit);

        tilBranch.setEnabled(
                canEdit && !branchOptions.isEmpty()
        );

        branchDropdown.setEnabled(
                canEdit && !branchOptions.isEmpty()
        );

        tilExperience.setEnabled(canEdit);

        tilBio.setEnabled(canEdit);

        tilImageUrl.setEnabled(canEdit);

        btnCancel.setEnabled(!isSaving);

        btnSave.setEnabled(
                canEdit && !branchOptions.isEmpty()
        );

        btnSave.setText(
                isSaving
                        ? "Đang lưu..."
                        : isEditMode
                          ? "Lưu thay đổi"
                          : "Thêm Barber"
        );

        btnPreviewImage.setEnabled(
                canEdit
                        && !isImageLoading
                        && !getInputText(edtImageUrl).isEmpty()
        );

        visible(
                R.id.progressAdminBarberFormSaving,
                isSaving
        );

        visible(
                R.id.progressAdminBarberFormImage,
                isImageLoading
        );
    }

    private void previewImage(
            @NonNull String imageUrl
    ) {
        if (!isFormReady
                || isSaving
                || !ensureAdminSession()) {

            return;
        }

        cancelImageRequest();

        showDefaultImage();

        tilImageUrl.setError(null);

        if (imageUrl.isEmpty()) {

            showImageMessage(
                    "Đang sử dụng ảnh mặc định.",
                    R.color.text_secondary
            );

            updateActionState();

            return;
        }

        if (!isValidImageUrl(imageUrl)) {

            tilImageUrl.setError(
                    "Đường dẫn hình ảnh không hợp lệ."
            );

            updateActionState();

            return;
        }

        HttpUrl url =
                HttpUrl.parse(imageUrl);

        if (url == null) {

            tilImageUrl.setError(
                    "Không thể xử lý URL hình ảnh."
            );

            updateActionState();

            return;
        }

        isImageLoading = true;

        showImageMessage(
                "Đang tải hình ảnh...",
                R.color.text_secondary
        );

        updateActionState();

        int version =
                requestVersion;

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

                            Bitmap loadedBitmap =
                                    bitmap;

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
                && requestedUrl.equals(
                getInputText(edtImageUrl)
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
        TextView imageMessage = text(
                R.id.txtAdminBarberFormImageMessage
        );

        imageMessage.setText(message);

        imageMessage.setTextColor(
                color(colorResource)
        );

        imageMessage.setVisibility(
                message.isEmpty()
                        ? View.GONE
                        : View.VISIBLE
        );
    }

    private void showDefaultImage() {

        int padding = dp(24);

        imgAvatar.setPadding(
                padding,
                padding,
                padding,
                padding
        );

        imgAvatar.setScaleType(
                ImageView.ScaleType.FIT_CENTER
        );

        imgAvatar.setImageTintList(null);

        imgAvatar.setImageResource(
                R.drawable.ic_guest_nav_account
        );

        imgAvatar.setColorFilter(
                color(R.color.primary)
        );
    }

    private void showLoadedImage(
            @NonNull Bitmap bitmap
    ) {
        imgAvatar.clearColorFilter();

        imgAvatar.setImageTintList(null);

        imgAvatar.setPadding(
                0, 0, 0, 0
        );

        imgAvatar.setScaleType(
                ImageView.ScaleType.CENTER_CROP
        );

        imgAvatar.setImageBitmap(bitmap);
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

            int totalBytes = 0;

            int bytesRead;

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

            imageBytes =
                    output.toByteArray();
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

        Call currentCall =
                imageCall;

        imageCall = null;

        isImageLoading = false;

        if (currentCall != null) {

            currentCall.cancel();
        }
    }

    private boolean isValidImageUrl(
            @NonNull String value
    ) {
        if (value.length() > 2048
                || value.indexOf('\u0000') >= 0
                || value.matches(".*\\s.*")) {

            return false;
        }

        try {

            return HttpUrl.parse(value) != null;

        } catch (RuntimeException exception) {

            return false;
        }
    }

    private void attemptToLeave() {

        if (isSaving) {

            Toast.makeText(
                    this,
                    "Đang gửi yêu cầu lưu Barber.",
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
                        "Thông tin bạn đã nhập chưa được lưu "
                                + "hoặc chưa được xác nhận. "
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

        if (isFormReady) {

            return !Arrays.equals(
                    initialFormValues,
                    captureFormValues()
            );
        }

        return pendingDraft != null
                && !Arrays.equals(
                initialFormValues,
                pendingDraft
        );
    }

    @NonNull
    private String[] captureFormValues() {

        return new String[] {
                getInputText(edtName),
                safeText(selectedBranchId),
                getInputText(edtExperience),
                getInputText(edtBio),
                getInputText(edtImageUrl)
        };
    }

    private void setFormValues(
            @NonNull String[] values
    ) {
        if (values.length != 5) {

            return;
        }

        edtName.setText(
                safeText(values[FIELD_NAME])
        );

        selectedBranchId =
                safeText(values[FIELD_BRANCH]);

        edtExperience.setText(
                safeText(values[FIELD_EXPERIENCE])
        );

        edtBio.setText(
                safeText(values[FIELD_BIO])
        );

        edtImageUrl.setText(
                safeText(values[FIELD_IMAGE])
        );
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
                savedInstanceState.getString(STATE_SESSION)
        )) {

            return;
        }

        if (!Objects.equals(
                barberId,
                savedInstanceState.getString(
                        STATE_BARBER_ID,
                        ""
                )
        )) {

            return;
        }

        String[] savedDraft =
                savedInstanceState.getStringArray(
                        STATE_DRAFT
                );

        if (savedDraft != null
                && savedDraft.length == 5) {

            pendingDraft =
                    savedDraft;
        }

        wasSavingBeforeRecreation =
                savedInstanceState.getBoolean(
                        STATE_SAVING,
                        false
                );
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
                        "Màn hình đã được khởi tạo lại "
                                + "trong lúc gửi yêu cầu lưu. "
                                + "Yêu cầu trước đó có thể "
                                + "đã được Backend xử lý."
                                + "\n\n"
                                + "Vui lòng kiểm tra danh sách "
                                + "hoặc hồ sơ Barber trước khi lưu lại."
                )
                .setNegativeButton(
                        "Tiếp tục chỉnh sửa",
                        (dialog, which) -> dialog.dismiss()
                )
                .setPositiveButton(
                        "Quay lại kiểm tra",
                        (dialog, which) -> attemptToLeave()
                )
                .show();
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
                && !isBlank(
                sessionManager.getUserId()
        );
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
    private String getInputText(
            @Nullable TextInputEditText editText
    ) {
        if (editText == null
                || editText.getText() == null) {

            return "";
        }

        return editText.getText()
                .toString()
                .trim();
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
        return isBlank(value)
                ? fallback
                : value.trim();
    }

    private boolean isBlank(
            @Nullable String value
    ) {
        return value == null
                || value.trim().isEmpty();
    }

    private View view(
            int resourceId
    ) {
        return findViewById(resourceId);
    }

    private TextView text(
            int resourceId
    ) {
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

    private int color(
            int resourceId
    ) {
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
                STATE_BARBER_ID,
                barberId
        );

        if (isFormReady) {

            outState.putStringArray(
                    STATE_DRAFT,
                    captureFormValues()
            );

        } else if (pendingDraft != null) {

            outState.putStringArray(
                    STATE_DRAFT,
                    pendingDraft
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

        cancelImageRequest();

        super.onDestroy();
    }
}
