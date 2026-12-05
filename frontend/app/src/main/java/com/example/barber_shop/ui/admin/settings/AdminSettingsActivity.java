package com.example.barber_shop.ui.admin.settings;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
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
import androidx.core.widget.NestedScrollView;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.dto.response.SalonSettingsResponse;
import com.example.barber_shop.data.repository.AdminSalonSettingsRemoteRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TimeZone;

public final class AdminSettingsActivity
        extends AppCompatActivity {

    private static final String STATE_SESSION =
            "admin_settings_session";

    private static final String STATE_DRAFT =
            "admin_settings_draft";

    private static final String STATE_VERIFY =
            "admin_settings_verify";

    private static final String STATE_PENDING =
            "admin_settings_pending";

    private static final TimeZone VIETNAM_TIME_ZONE =
            TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private final Map<String, TextInputLayout> inputLayouts =
            new LinkedHashMap<>();

    private final Map<String, TextInputEditText> inputFields =
            new LinkedHashMap<>();

    private SessionManager sessionManager;

    private SessionManager.SessionSnapshot screenSession;

    private SettingsViewModel settingsViewModel;

    private SalonSettingsResponse currentSettings;

    private Map<String, String> pendingDraft =
            new LinkedHashMap<>();

    private NestedScrollView scrollContent;

    @Nullable
    private AlertDialog activeDialog;

    private int requestVersion = 0;

    private boolean initialized = false;
    private boolean isLoading = false;
    private boolean isBinding = false;
    private boolean verificationRequired = false;
    private boolean isRedirectingToLogin = false;

    private enum SaveResultType {
        SUCCESS,
        NO_CHANGES,
        CONFLICT,
        ERROR,
        UNKNOWN
    }

    private static final class SaveResult {

        private final SaveResultType type;

        private final SalonSettingsResponse settings;

        private final Map<String, String> draft;

        private final String message;

        private SaveResult(
                @NonNull SaveResultType type,
                @Nullable SalonSettingsResponse settings,
                @NonNull Map<String, String> draft,
                @NonNull String message
        ) {
            this.type = type;
            this.settings = settings;
            this.draft = new LinkedHashMap<>(draft);
            this.message = message;
        }
    }

    public static final class SettingsViewModel
            extends ViewModel {

        private final MutableLiveData<SaveResult> result =
                new MutableLiveData<>();

        private final Handler mainHandler =
                new Handler(Looper.getMainLooper());

        private boolean running = false;

        private String generation;

        private SalonSettingsResponse originalSettings;

        private Map<String, String> submittedDraft =
                new LinkedHashMap<>();

        public SettingsViewModel() {
        }

        private void save(
                @NonNull Context context,
                @NonNull SessionManager.SessionSnapshot expectedSession,
                @NonNull SalonSettingsResponse original,
                @NonNull Map<String, String> changes
        ) {
            if (running || result.getValue() != null) {
                return;
            }

            Context appContext =
                    context.getApplicationContext();

            generation =
                    expectedSession.getGeneration();

            originalSettings = original;

            submittedDraft =
                    new LinkedHashMap<>(changes);

            running = true;

            SessionManager manager =
                    new SessionManager(appContext);

            if (!manager.isCurrentSession(expectedSession)
                    || !manager.isAdmin()
                    || !manager.hasAuthenticatedSession()) {

                complete(
                        SaveResultType.ERROR,
                        original,
                        submittedDraft,
                        "Phiên đăng nhập đã thay đổi."
                );

                return;
            }

            AdminSalonSettingsRemoteRepository.getSalonSettings(
                    appContext,
                    new AdminSalonSettingsRemoteRepository
                            .ResultCallback<SalonSettingsResponse>() {

                        @Override
                        public void onSuccess(
                                @NonNull SalonSettingsResponse latest
                        ) {
                            mainHandler.post(() -> {

                                if (!running) {
                                    return;
                                }

                                if (!manager.isCurrentSession(
                                        expectedSession
                                ) || !manager.isAdmin()
                                        || !manager.hasAuthenticatedSession()) {

                                    complete(
                                            SaveResultType.ERROR,
                                            original,
                                            submittedDraft,
                                            "Phiên đăng nhập đã thay đổi."
                                    );

                                    return;
                                }

                                if (!AdminSalonSettingsRemoteRepository
                                        .isValidSalonSettings(latest)) {

                                    complete(
                                            SaveResultType.ERROR,
                                            original,
                                            submittedDraft,
                                            "Cấu hình Salon mới nhất "
                                                    + "không hợp lệ."
                                    );

                                    return;
                                }

                                if (AdminSalonSettingsRemoteRepository
                                        .hasConflictingChanges(
                                                original,
                                                latest,
                                                submittedDraft
                                        )) {

                                    complete(
                                            SaveResultType.CONFLICT,
                                            latest,
                                            submittedDraft,
                                            "Cấu hình Salon đã thay đổi "
                                                    + "trên hệ thống. "
                                                    + "Bản nháp được giữ lại. "
                                                    + "Vui lòng kiểm tra "
                                                    + "trước khi lưu tiếp."
                                    );

                                    return;
                                }

                                Map<String, String> request =
                                        AdminSalonSettingsRemoteRepository
                                                .createUpdateRequest(
                                                        latest,
                                                        submittedDraft
                                                );

                                if (request.isEmpty()) {

                                    complete(
                                            SaveResultType.NO_CHANGES,
                                            latest,
                                            new LinkedHashMap<>(),
                                            "Cấu hình trên hệ thống "
                                                    + "đã khớp với nội dung "
                                                    + "cần cập nhật."
                                    );

                                    return;
                                }

                                submitUpdate(
                                        appContext,
                                        manager,
                                        expectedSession,
                                        latest,
                                        request
                                );
                            });
                        }

                        @Override
                        public void onError(
                                @NonNull String message
                        ) {
                            complete(
                                    SaveResultType.ERROR,
                                    original,
                                    submittedDraft,
                                    "Không thể kiểm tra "
                                            + "cấu hình mới nhất.\n"
                                            + message
                            );
                        }
                    }
            );
        }

        private void submitUpdate(
                @NonNull Context context,
                @NonNull SessionManager manager,
                @NonNull SessionManager.SessionSnapshot expectedSession,
                @NonNull SalonSettingsResponse latest,
                @NonNull Map<String, String> request
        ) {
            if (!running) {
                return;
            }

            if (!manager.isCurrentSession(expectedSession)
                    || !manager.isAdmin()
                    || !manager.hasAuthenticatedSession()) {

                complete(
                        SaveResultType.ERROR,
                        latest,
                        request,
                        "Phiên đăng nhập đã thay đổi."
                );

                return;
            }

            AdminSalonSettingsRemoteRepository.updateSalonSettings(
                    context,
                    latest,
                    request,
                    new AdminSalonSettingsRemoteRepository
                            .MutationCallback<SalonSettingsResponse>() {

                        @Override
                        public void onSuccess(
                                @NonNull SalonSettingsResponse updated
                        ) {
                            complete(
                                    SaveResultType.SUCCESS,
                                    updated,
                                    new LinkedHashMap<>(),
                                    "Cập nhật cấu hình Salon thành công."
                            );
                        }

                        @Override
                        public void onError(
                                @NonNull String message
                        ) {
                            complete(
                                    SaveResultType.ERROR,
                                    latest,
                                    request,
                                    message
                            );
                        }

                        @Override
                        public void onUnknownResult(
                                @NonNull String message
                        ) {
                            complete(
                                    SaveResultType.UNKNOWN,
                                    latest,
                                    request,
                                    message
                            );
                        }
                    }
            );
        }

        private void complete(
                @NonNull SaveResultType type,
                @Nullable SalonSettingsResponse settings,
                @NonNull Map<String, String> draft,
                @NonNull String message
        ) {
            SaveResult completedResult =
                    new SaveResult(
                            type,
                            settings,
                            draft,
                            message
                    );

            mainHandler.post(() -> {

                if (!running) {
                    return;
                }

                running = false;

                result.setValue(completedResult);
            });
        }

        private void clearResult() {

            originalSettings = null;

            submittedDraft.clear();

            generation = null;

            result.setValue(null);
        }
    }

    @Override
    protected void onCreate(
            @Nullable Bundle savedInstanceState
    ) {
        super.onCreate(savedInstanceState);

        sessionManager =
                new SessionManager(this);

        screenSession =
                sessionManager.getSessionSnapshot();

        if (!ensureAdminSession()) {
            return;
        }

        settingsViewModel =
                new ViewModelProvider(this)
                        .get(SettingsViewModel.class);

        if (settingsViewModel.generation != null
                && !Objects.equals(
                settingsViewModel.generation,
                screenSession.getGeneration()
        )) {

            finish();

            return;
        }

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_admin_settings
        );

        setupWindowInsets();
        initViews();
        setupListeners();
        setupBackHandler();
        hideUnsupportedSettings();

        restoreDraft(savedInstanceState);

        initialized = true;

        settingsViewModel.result.observe(
                this,
                result -> {

                    if (result != null
                            && isActivityActive()) {

                        handleSaveResult(result);
                    }
                }
        );

        if (settingsViewModel.running) {

            SalonSettingsResponse original =
                    settingsViewModel.originalSettings;

            if (AdminSalonSettingsRemoteRepository
                    .isValidSalonSettings(original)) {

                bindSettings(
                        original,
                        settingsViewModel.submittedDraft
                );

                showContentState();

                showSavingState();

            } else {

                showLoadingState(
                        "Đang xử lý yêu cầu cập nhật..."
                );
            }

            return;
        }

        if (settingsViewModel.result.getValue() != null) {

            return;
        }

        loadSettings();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (initialized && isActivityActive()) {

            ensureAdminSession();
        }
    }

    private void setupWindowInsets() {

        View root =
                findViewById(R.id.adminSettingsRoot);

        int left = root.getPaddingLeft();
        int top = root.getPaddingTop();
        int right = root.getPaddingRight();
        int bottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (view, windowInsets) -> {

                    Insets insets =
                            windowInsets.getInsets(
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

        scrollContent =
                findViewById(
                        R.id.scrollAdminSettingsContent
                );

        registerField(
                AdminSalonSettingsRemoteRepository.FIELD_SALON_NAME,
                R.id.tilAdminSettingsSalonName,
                R.id.edtAdminSettingsSalonName
        );

        registerField(
                AdminSalonSettingsRemoteRepository.FIELD_DESCRIPTION,
                R.id.tilAdminSettingsDescription,
                R.id.edtAdminSettingsDescription
        );

        registerField(
                AdminSalonSettingsRemoteRepository.FIELD_HOTLINE,
                R.id.tilAdminSettingsContactPhone,
                R.id.edtAdminSettingsContactPhone
        );

        registerField(
                AdminSalonSettingsRemoteRepository.FIELD_SUPPORT_EMAIL,
                R.id.tilAdminSettingsContactEmail,
                R.id.edtAdminSettingsContactEmail
        );

        registerField(
                AdminSalonSettingsRemoteRepository.FIELD_LOGO_URL,
                R.id.tilAdminSettingsLogoUrl,
                R.id.edtAdminSettingsLogoUrl
        );

        registerField(
                AdminSalonSettingsRemoteRepository.FIELD_WEBSITE_URL,
                R.id.tilAdminSettingsWebsiteUrl,
                R.id.edtAdminSettingsWebsiteUrl
        );

        registerField(
                AdminSalonSettingsRemoteRepository.FIELD_FACEBOOK_URL,
                R.id.tilAdminSettingsFacebookUrl,
                R.id.edtAdminSettingsFacebookUrl
        );

        registerField(
                AdminSalonSettingsRemoteRepository.FIELD_INSTAGRAM_URL,
                R.id.tilAdminSettingsInstagramUrl,
                R.id.edtAdminSettingsInstagramUrl
        );

        registerField(
                AdminSalonSettingsRemoteRepository.FIELD_BOOKING_POLICY,
                R.id.tilAdminSettingsBookingPolicy,
                R.id.edtAdminSettingsBookingPolicy
        );

        registerField(
                AdminSalonSettingsRemoteRepository.FIELD_CANCELLATION_POLICY,
                R.id.tilAdminSettingsCancellationPolicy,
                R.id.edtAdminSettingsCancellationPolicy
        );
    }

    private void registerField(
            @NonNull String field,
            int layoutId,
            int inputId
    ) {
        TextInputLayout inputLayout =
                findViewById(layoutId);

        TextInputEditText input =
                findViewById(inputId);

        inputLayout.setSaveEnabled(false);

        input.setSaveEnabled(false);

        inputLayouts.put(field, inputLayout);

        inputFields.put(field, input);
    }

    private void hideUnsupportedSettings() {

        visible(
                R.id.cardAdminSettingsBookingRules,
                false
        );

        visible(
                R.id.cardAdminSettingsNotifications,
                false
        );

        visible(
                R.id.cardAdminSettingsBookingStatus,
                false
        );
    }

    private void setupListeners() {

        MaterialToolbar toolbar =
                findViewById(
                        R.id.toolbarAdminSettings
                );

        toolbar.setNavigationOnClickListener(
                v -> requestExit()
        );

        view(R.id.btnAdminSettingsSave)
                .setOnClickListener(
                        v -> confirmSave()
                );

        view(R.id.btnAdminSettingsCancel)
                .setOnClickListener(
                        v -> requestExit()
                );

        view(R.id.btnAdminSettingsRetry)
                .setOnClickListener(
                        v -> loadSettings()
                );

        view(R.id.btnAdminSettingsReload)
                .setOnClickListener(
                        v -> loadSettings()
                );

        view(R.id.btnAdminSettingsRefresh)
                .setOnClickListener(
                        v -> requestRefresh()
                );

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
                if (initialized && !isBinding) {

                    updateFormState();
                }
            }

            @Override
            public void afterTextChanged(
                    Editable editable
            ) {
            }
        };

        for (TextInputEditText input
                : inputFields.values()) {

            input.addTextChangedListener(watcher);
        }
    }

    private void setupBackHandler() {

        getOnBackPressedDispatcher()
                .addCallback(
                        this,
                        new OnBackPressedCallback(true) {

                            @Override
                            public void handleOnBackPressed() {

                                requestExit();
                            }
                        }
                );
    }

    private void requestRefresh() {

        if (!initialized
                || isLoading
                || isSaving()
                || hasOpenDialog()
                || !ensureAdminSession()) {

            return;
        }

        if (!hasUnsavedChanges()) {

            loadSettings();

            return;
        }

        AlertDialog dialog =
                new MaterialAlertDialogBuilder(this)
                        .setTitle("Làm mới cấu hình")
                        .setMessage(
                                "Hệ thống sẽ tải cấu hình "
                                        + "Salon mới nhất.\n\n"
                                        + "Những thông tin bạn đang "
                                        + "chỉnh sửa sẽ được giữ lại "
                                        + "để kiểm tra trước khi lưu."
                        )
                        .setNegativeButton("Hủy", null)
                        .setPositiveButton("Làm mới", null)
                        .create();

        showTrackedDialog(dialog);

        dialog.getButton(
                AlertDialog.BUTTON_POSITIVE
        ).setOnClickListener(v -> {

            dismissTrackedDialog(dialog);

            loadSettings();
        });
    }

    private void loadSettings() {

        if (!initialized
                || !isActivityActive()
                || isLoading
                || isSaving()
                || hasOpenDialog()
                || !ensureAdminSession()) {

            return;
        }

        if (currentSettings != null) {

            pendingDraft =
                    buildUpdateRequest();
        }

        boolean wasVerificationRequired =
                verificationRequired;

        currentSettings = null;

        isLoading = true;

        int version = ++requestVersion;

        hideKeyboard();

        showLoadingState(
                "Đang tải cấu hình Salon..."
        );

        AdminSalonSettingsRemoteRepository.getSalonSettings(
                getApplicationContext(),
                new AdminSalonSettingsRemoteRepository
                        .ResultCallback<SalonSettingsResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull SalonSettingsResponse settings
                    ) {
                        runOnUiThread(() -> {

                            if (!canHandleResult(version)) {
                                return;
                            }

                            isLoading = false;

                            if (!AdminSalonSettingsRemoteRepository
                                    .isValidSalonSettings(settings)) {

                                showErrorState(
                                        "Dữ liệu cấu hình Salon "
                                                + "không hợp lệ."
                                );

                                return;
                            }

                            Map<String, String> draft =
                                    new LinkedHashMap<>(
                                            pendingDraft
                                    );

                            pendingDraft.clear();

                            verificationRequired = false;

                            bindSettings(settings, draft);

                            showContentState();

                            if (wasVerificationRequired
                                    || !draft.isEmpty()) {

                                if (hasUnsavedChanges()) {

                                    showWarning(
                                            "Đã tải cấu hình mới nhất. "
                                                    + "Các thay đổi chưa lưu "
                                                    + "được giữ lại. "
                                                    + "Vui lòng kiểm tra "
                                                    + "trước khi lưu.",
                                            false
                                    );

                                } else {

                                    showWarning(
                                            "Đã kiểm tra lại cấu hình. "
                                                    + "Không còn thay đổi "
                                                    + "cần lưu.",
                                            false
                                    );
                                }
                            }
                        });
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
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

    private void bindSettings(
            @NonNull SalonSettingsResponse settings,
            @NonNull Map<String, String> draft
    ) {
        currentSettings = settings;

        isBinding = true;

        for (Map.Entry<String, TextInputEditText> entry
                : inputFields.entrySet()) {

            String field = entry.getKey();

            String value =
                    draft.containsKey(field)
                            ? draft.get(field)
                            : AdminSalonSettingsRemoteRepository
                            .getFieldValue(
                                    settings,
                                    field
                            );

            entry.getValue().setText(
                    value == null ? "" : value
            );
        }

        text(R.id.txtAdminSettingsUpdatedAt)
                .setText(
                        formatDateTime(
                                settings.getUpdatedAt()
                        )
                );

        boolean hasUpdatedBy =
                AdminSalonSettingsRemoteRepository
                        .isValidUuid(
                                settings.getUpdatedByUserId()
                        );

        visible(
                R.id.layoutAdminSettingsUpdatedBy,
                hasUpdatedBy
        );

        text(R.id.txtAdminSettingsUpdatedBy)
                .setText(
                        hasUpdatedBy
                                ? settings.getUpdatedByUserId()
                                : ""
                );

        hideUnsupportedSettings();

        clearInputErrors();

        isBinding = false;
    }

    @NonNull
    private Map<String, String> captureInputValues() {

        Map<String, String> values =
                new LinkedHashMap<>();

        for (Map.Entry<String, TextInputEditText> entry
                : inputFields.entrySet()) {

            Editable editable =
                    entry.getValue().getText();

            values.put(
                    entry.getKey(),
                    editable == null
                            ? ""
                            : editable.toString()
            );
        }

        return values;
    }

    @NonNull
    private Map<String, String> buildUpdateRequest() {

        if (currentSettings == null) {

            return new LinkedHashMap<>(
                    pendingDraft
            );
        }

        return AdminSalonSettingsRemoteRepository
                .createUpdateRequest(
                        currentSettings,
                        captureInputValues()
                );
    }

    private boolean hasUnsavedChanges() {

        return !buildUpdateRequest().isEmpty();
    }

    private boolean validateInputs(
            boolean showErrors
    ) {
        if (currentSettings == null) {
            return false;
        }

        Map<String, String> changes =
                buildUpdateRequest();

        boolean valid = true;

        for (String field
                : AdminSalonSettingsRemoteRepository.ALLOWED_FIELDS) {

            TextInputLayout layout =
                    inputLayouts.get(field);

            if (layout == null) {
                continue;
            }

            String error = null;

            if (changes.containsKey(field)) {

                error =
                        AdminSalonSettingsRemoteRepository
                                .validateField(
                                        field,
                                        changes.get(field)
                                );
            }

            if (error != null) {

                valid = false;
            }

            if (showErrors) {

                layout.setError(error);
            }
        }

        return valid;
    }

    private void clearInputErrors() {

        for (TextInputLayout layout
                : inputLayouts.values()) {

            layout.setError(null);
        }
    }

    private void confirmSave() {

        if (!canEditForm()
                || !ensureAdminSession()) {

            return;
        }

        if (!validateInputs(true)) {

            return;
        }

        Map<String, String> request =
                buildUpdateRequest();

        if (request.isEmpty()) {

            showToast(
                    "Không có thông tin nào cần cập nhật."
            );

            return;
        }

        String validationError =
                AdminSalonSettingsRemoteRepository
                        .validateSettingsRequest(request);

        if (validationError != null) {

            showToast(validationError);

            return;
        }

        hideKeyboard();

        StringBuilder message =
                new StringBuilder();

        message.append(
                "Bạn đang thay đổi "
        ).append(
                request.size()
        ).append(
                " thông tin cấu hình Salon:\n"
        );

        for (String field : request.keySet()) {

            message.append("\n• ")
                    .append(
                            AdminSalonSettingsRemoteRepository
                                    .getFieldLabel(field)
                    );
        }

        message.append(
                "\n\nThông tin Salon có thể "
                        + "được hiển thị công khai "
                        + "cho khách hàng và khách truy cập."
        );

        AlertDialog dialog =
                new MaterialAlertDialogBuilder(this)
                        .setTitle("Xác nhận lưu thiết lập")
                        .setMessage(message.toString())
                        .setNegativeButton("Hủy", null)
                        .setPositiveButton("Lưu thiết lập", null)
                        .create();

        showTrackedDialog(dialog);

        dialog.getButton(
                AlertDialog.BUTTON_POSITIVE
        ).setOnClickListener(v -> {

            dismissTrackedDialog(dialog);

            saveSettings();
        });
    }

    private void saveSettings() {

        if (!canEditForm()
                || !ensureAdminSession()
                || !validateInputs(true)) {

            return;
        }

        Map<String, String> request =
                buildUpdateRequest();

        if (request.isEmpty()) {

            showToast(
                    "Không có thông tin nào cần cập nhật."
            );

            return;
        }

        String validationError =
                AdminSalonSettingsRemoteRepository
                        .validateSettingsRequest(request);

        if (validationError != null) {

            showToast(validationError);

            return;
        }

        hideKeyboard();

        for (TextInputEditText input
                : inputFields.values()) {

            input.clearFocus();
        }

        hideWarning();

        pendingDraft =
                new LinkedHashMap<>(request);

        settingsViewModel.save(
                getApplicationContext(),
                screenSession,
                currentSettings,
                request
        );

        showSavingState();

        updateFormState();
    }

    private void handleSaveResult(
            @NonNull SaveResult result
    ) {
        if (!initialized
                || !isActivityActive()
                || !ensureAdminSession()) {

            return;
        }

        if (!Objects.equals(
                screenSession.getGeneration(),
                settingsViewModel.generation
        )) {

            finish();

            return;
        }

        settingsViewModel.clearResult();

        isLoading = false;

        visible(
                R.id.layoutAdminSettingsSaving,
                false
        );

        pendingDraft =
                new LinkedHashMap<>(
                        result.draft
                );

        if (!AdminSalonSettingsRemoteRepository
                .isValidSalonSettings(
                        result.settings
                )) {

            verificationRequired = true;

            showErrorState(
                    "Không thể xác minh dữ liệu "
                            + "cấu hình Salon. "
                            + "Vui lòng tải lại."
            );

            return;
        }

        switch (result.type) {

            case SUCCESS:

                verificationRequired = false;

                pendingDraft.clear();

                bindSettings(
                        result.settings,
                        new LinkedHashMap<>()
                );

                showContentState();

                showToast(result.message);

                break;

            case NO_CHANGES:

                verificationRequired = false;

                pendingDraft.clear();

                bindSettings(
                        result.settings,
                        new LinkedHashMap<>()
                );

                showContentState();

                showWarning(
                        result.message,
                        false
                );

                break;

            case CONFLICT:

                verificationRequired = false;

                bindSettings(
                        result.settings,
                        result.draft
                );

                showContentState();

                showWarning(
                        result.message,
                        false
                );

                break;

            case ERROR:

                verificationRequired = true;

                bindSettings(
                        result.settings,
                        result.draft
                );

                showContentState();

                showWarning(
                        result.message
                                + "\n\nVui lòng kiểm tra "
                                + "lại cấu hình trước "
                                + "khi tiếp tục lưu.",
                        true
                );

                break;

            case UNKNOWN:

                verificationRequired = true;

                bindSettings(
                        result.settings,
                        result.draft
                );

                showContentState();

                showWarning(
                        result.message,
                        true
                );

                break;
        }

        updateFormState();
    }

    private void showWarning(
            @NonNull String message,
            boolean allowReload
    ) {
        text(R.id.txtAdminSettingsWarning)
                .setText(message);

        visible(
                R.id.cardAdminSettingsWarning,
                true
        );

        visible(
                R.id.btnAdminSettingsReload,
                allowReload
        );

        view(R.id.btnAdminSettingsReload)
                .setEnabled(
                        allowReload
                                && !isLoading
                                && !isSaving()
                );

        scrollContent.post(() -> {

            if (isActivityActive()) {

                scrollContent.smoothScrollTo(0, 0);
            }
        });
    }

    private void hideWarning() {

        visible(
                R.id.cardAdminSettingsWarning,
                false
        );

        visible(
                R.id.btnAdminSettingsReload,
                false
        );
    }

    private void showLoadingState(
            @NonNull String message
    ) {
        visible(
                R.id.scrollAdminSettingsContent,
                false
        );

        visible(
                R.id.layoutAdminSettingsActions,
                false
        );

        visible(
                R.id.layoutAdminSettingsError,
                false
        );

        visible(
                R.id.layoutAdminSettingsSaving,
                false
        );

        text(R.id.txtAdminSettingsLoadingMessage)
                .setText(message);

        visible(
                R.id.layoutAdminSettingsLoading,
                true
        );

        updateFormState();
    }

    private void showContentState() {

        visible(
                R.id.layoutAdminSettingsLoading,
                false
        );

        visible(
                R.id.layoutAdminSettingsError,
                false
        );

        visible(
                R.id.scrollAdminSettingsContent,
                true
        );

        visible(
                R.id.layoutAdminSettingsActions,
                true
        );

        hideWarning();

        hideUnsupportedSettings();

        updateFormState();
    }

    private void showErrorState(
            @Nullable String message
    ) {
        currentSettings = null;

        visible(
                R.id.layoutAdminSettingsLoading,
                false
        );

        visible(
                R.id.scrollAdminSettingsContent,
                false
        );

        visible(
                R.id.layoutAdminSettingsActions,
                false
        );

        visible(
                R.id.layoutAdminSettingsSaving,
                false
        );

        String error =
                message == null
                        ? ""
                        : message.trim();

        text(R.id.txtAdminSettingsErrorMessage)
                .setText(
                        error.isEmpty()
                                ? "Không thể tải cấu hình Salon."
                                : error
                );

        visible(
                R.id.layoutAdminSettingsError,
                true
        );

        updateFormState();
    }

    private void showSavingState() {

        text(R.id.txtAdminSettingsSavingMessage)
                .setText(
                        "Đang kiểm tra và lưu thiết lập..."
                );

        visible(
                R.id.layoutAdminSettingsSaving,
                true
        );
    }

    private void updateFormState() {

        if (!initialized) {
            return;
        }

        boolean saving =
                isSaving();

        boolean idle =
                isActivityActive()
                        && !isLoading
                        && !saving
                        && !hasOpenDialog()
                        && hasValidAdminSession();

        boolean canEdit =
                canEditForm();

        for (TextInputLayout layout
                : inputLayouts.values()) {

            layout.setEnabled(canEdit);
        }

        for (TextInputEditText input
                : inputFields.values()) {

            input.setEnabled(canEdit);
        }

        boolean valid =
                canEdit && validateInputs(true);

        view(R.id.btnAdminSettingsSave)
                .setEnabled(
                        valid && hasUnsavedChanges()
                );

        view(R.id.btnAdminSettingsCancel)
                .setEnabled(
                        !saving && !hasOpenDialog()
                );

        view(R.id.btnAdminSettingsRefresh)
                .setEnabled(idle);

        view(R.id.btnAdminSettingsRetry)
                .setEnabled(idle);

        view(R.id.btnAdminSettingsReload)
                .setEnabled(
                        idle && verificationRequired
                );

        visible(
                R.id.layoutAdminSettingsSaving,
                saving && currentSettings != null
        );
    }

    private boolean canEditForm() {

        return initialized
                && isActivityActive()
                && currentSettings != null
                && !isLoading
                && !isSaving()
                && !verificationRequired
                && !hasOpenDialog()
                && hasValidAdminSession();
    }

    private boolean isSaving() {

        return settingsViewModel != null
                && settingsViewModel.running;
    }

    private boolean hasOpenDialog() {

        return activeDialog != null
                && activeDialog.isShowing();
    }

    private void requestExit() {

        if (!isActivityActive()) {
            return;
        }

        if (isSaving()) {

            showToast(
                    "Đang xử lý yêu cầu "
                            + "cập nhật cấu hình Salon."
            );

            return;
        }

        if (hasOpenDialog()) {

            return;
        }

        if (!hasUnsavedChanges()
                && !verificationRequired) {

            finish();

            return;
        }

        String message =
                verificationRequired
                        ? "Kết quả cập nhật chưa được xác minh. "
                          + "Nếu rời màn hình, bản nháp "
                          + "chưa lưu sẽ bị bỏ.\n\n"
                          + "Bạn có muốn tiếp tục?"
                        : "Bạn có thông tin cấu hình chưa lưu. "
                          + "Bạn có muốn bỏ những thay đổi này không?";

        AlertDialog dialog =
                new MaterialAlertDialogBuilder(this)
                        .setTitle("Hủy chỉnh sửa?")
                        .setMessage(message)
                        .setNegativeButton(
                                "Tiếp tục chỉnh sửa",
                                null
                        )
                        .setPositiveButton(
                                "Rời màn hình",
                                (dialogInterface, which) -> {

                                    pendingDraft.clear();

                                    finish();
                                }
                        )
                        .create();

        showTrackedDialog(dialog);
    }

    private void showTrackedDialog(
            @NonNull AlertDialog dialog
    ) {
        if (activeDialog != null) {

            dismissTrackedDialog(activeDialog);
        }

        activeDialog = dialog;

        dialog.setOnDismissListener(
                dismissed -> {

                    if (activeDialog == dialog) {

                        activeDialog = null;
                    }

                    if (initialized
                            && isActivityActive()) {

                        updateFormState();
                    }
                }
        );

        dialog.show();

        updateFormState();
    }

    private void dismissTrackedDialog(
            @NonNull AlertDialog dialog
    ) {
        if (activeDialog == dialog) {

            activeDialog = null;
        }

        dialog.dismiss();
    }

    private boolean hasValidAdminSession() {

        return sessionManager != null
                && screenSession != null
                && screenSession.isAuthenticated()
                && SessionManager.ROLE_ADMIN.equals(
                screenSession.getUserRole()
        )
                && AdminSalonSettingsRemoteRepository
                .isValidUuid(
                        screenSession.getUserId()
                )
                && sessionManager.isAdmin()
                && sessionManager.hasAuthenticatedSession()
                && sessionManager.isCurrentSession(
                screenSession
        );
    }

    private boolean ensureAdminSession() {

        if (hasValidAdminSession()) {

            return true;
        }

        if (!isActivityActive()) {

            return false;
        }

        ++requestVersion;

        currentSettings = null;

        pendingDraft.clear();

        if (sessionManager != null
                && sessionManager.hasAuthenticatedSession()) {

            showToast(
                    "Phiên tài khoản đã thay đổi."
            );

            finish();

            return false;
        }

        if (sessionManager != null
                && screenSession != null) {

            sessionManager.logoutIfCurrent(
                    screenSession
            );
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

        ++requestVersion;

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

    private boolean canHandleResult(
            int version
    ) {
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

    private void restoreDraft(
            @Nullable Bundle state
    ) {
        if (state == null
                || screenSession == null
                || !Objects.equals(
                screenSession.getGeneration(),
                state.getString(STATE_SESSION)
        )) {

            return;
        }

        verificationRequired =
                state.getBoolean(
                        STATE_VERIFY,
                        false
                )
                        || state.getBoolean(
                        STATE_PENDING,
                        false
                );

        Bundle draft =
                state.getBundle(STATE_DRAFT);

        if (draft == null) {

            return;
        }

        pendingDraft.clear();

        for (String field
                : AdminSalonSettingsRemoteRepository.ALLOWED_FIELDS) {

            if (draft.containsKey(field)) {

                String value =
                        draft.getString(field);

                pendingDraft.put(
                        field,
                        value == null ? "" : value
                );
            }
        }
    }

    @Override
    protected void onSaveInstanceState(
            @NonNull Bundle outState
    ) {
        super.onSaveInstanceState(outState);

        if (!initialized
                || !hasValidAdminSession()) {

            return;
        }

        outState.putString(
                STATE_SESSION,
                screenSession.getGeneration()
        );

        outState.putBoolean(
                STATE_VERIFY,
                verificationRequired
        );

        outState.putBoolean(
                STATE_PENDING,
                isSaving()
        );

        Map<String, String> draft =
                buildUpdateRequest();

        if (isSaving()) {

            draft =
                    new LinkedHashMap<>(
                            settingsViewModel.submittedDraft
                    );
        }

        SaveResult completedResult =
                settingsViewModel.result.getValue();

        if (completedResult != null) {

            draft =
                    new LinkedHashMap<>(
                            completedResult.draft
                    );

            if (completedResult.type
                    == SaveResultType.UNKNOWN
                    || completedResult.type
                    == SaveResultType.ERROR) {

                outState.putBoolean(
                        STATE_VERIFY,
                        true
                );
            }
        }

        Bundle draftBundle =
                new Bundle();

        for (Map.Entry<String, String> entry
                : draft.entrySet()) {

            draftBundle.putString(
                    entry.getKey(),
                    entry.getValue()
            );
        }

        outState.putBundle(
                STATE_DRAFT,
                draftBundle
        );
    }

    @NonNull
    private static String formatDateTime(
            @Nullable String value
    ) {
        Long timestamp =
                AdminSalonSettingsRemoteRepository
                        .parseTimestamp(value);

        if (timestamp == null) {

            return "Chưa xác định";
        }

        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        "dd/MM/yyyy HH:mm",
                        VIETNAM_LOCALE
                );

        formatter.setTimeZone(
                VIETNAM_TIME_ZONE
        );

        return formatter.format(
                new Date(timestamp)
        );
    }

    private void hideKeyboard() {

        View focusedView =
                getCurrentFocus();

        if (focusedView == null) {
            return;
        }

        InputMethodManager manager =
                getSystemService(
                        InputMethodManager.class
                );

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

    private void visible(
            int id,
            boolean show
    ) {
        view(id).setVisibility(
                show
                        ? View.VISIBLE
                        : View.GONE
        );
    }

    private void showToast(
            @NonNull String message
    ) {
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

        if (activeDialog != null) {

            activeDialog.dismiss();

            activeDialog = null;
        }

        currentSettings = null;

        pendingDraft.clear();

        inputFields.clear();

        inputLayouts.clear();

        super.onDestroy();
    }
}