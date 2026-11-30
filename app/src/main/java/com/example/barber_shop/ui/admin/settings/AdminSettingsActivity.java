
package com.example.barber_shop.ui.admin.settings;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.view.View;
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
import com.example.barber_shop.data.model.SalonSettings;
import com.example.barber_shop.data.repository.SalonSettingsRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class AdminSettingsActivity
        extends AppCompatActivity {

    private static final String STATE_ADMIN_ID =
            "admin_settings_admin_id";

    private static final String STATE_DRAFT =
            "admin_settings_draft";

    private MaterialToolbar toolbarAdminSettings;

    private NestedScrollView scrollAdminSettingsContent;

    private TextInputLayout tilAdminSettingsSalonName;
    private TextInputLayout tilAdminSettingsContactPhone;
    private TextInputLayout tilAdminSettingsContactEmail;
    private TextInputLayout tilAdminSettingsDescription;

    private TextInputLayout tilAdminSettingsMinimumBookingNotice;
    private TextInputLayout tilAdminSettingsMaximumBookingAdvance;
    private TextInputLayout tilAdminSettingsCancellationNotice;
    private TextInputLayout tilAdminSettingsRescheduleNotice;
    private TextInputLayout tilAdminSettingsPausedMessage;

    private TextInputEditText edtAdminSettingsSalonName;
    private TextInputEditText edtAdminSettingsContactPhone;
    private TextInputEditText edtAdminSettingsContactEmail;
    private TextInputEditText edtAdminSettingsDescription;

    private TextInputEditText edtAdminSettingsMinimumBookingNotice;
    private TextInputEditText edtAdminSettingsMaximumBookingAdvance;
    private TextInputEditText edtAdminSettingsCancellationNotice;
    private TextInputEditText edtAdminSettingsRescheduleNotice;
    private TextInputEditText edtAdminSettingsPausedMessage;

    private SwitchMaterial switchAdminSettingsNewBookings;
    private SwitchMaterial switchAdminSettingsBookingCancellations;
    private SwitchMaterial switchAdminSettingsRescheduleRequests;
    private SwitchMaterial switchAdminSettingsAcceptingBookings;

    private MaterialButton btnAdminSettingsSave;
    private MaterialButton btnAdminSettingsCancel;
    private MaterialButton btnAdminSettingsRetry;

    private View layoutAdminSettingsLoading;
    private View layoutAdminSettingsError;
    private View layoutAdminSettingsActions;
    private View layoutAdminSettingsSaving;

    private TextView txtAdminSettingsErrorMessage;

    private SessionManager sessionManager;

    private SalonSettings currentSettings;

    private String expectedAdminId;

    private Bundle pendingDraft;

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    private int requestGeneration = 0;

    private boolean isLoading = false;
    private boolean isSaving = false;
    private boolean isRedirectingToLogin = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);

        if (!hasValidAdminSession()) {
            redirectToLogin();
            return;
        }

        expectedAdminId =
                sessionManager.getUserId().trim();

        if (savedInstanceState != null
                && expectedAdminId.equals(
                savedInstanceState.getString(
                        STATE_ADMIN_ID
                )
        )) {

            pendingDraft = savedInstanceState.getBundle(
                    STATE_DRAFT
            );
        }

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_admin_settings
        );

        setupWindowInsets();
        initViews();
        setupToolbar();
        setupListeners();
        setupBackPressed();

        loadSettings();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (isFinishing() || isRedirectingToLogin) {
            return;
        }

        ensureAdminSession();
    }

    @Override
    protected void onSaveInstanceState(
            @NonNull Bundle outState
    ) {
        if (expectedAdminId != null) {
            outState.putString(
                    STATE_ADMIN_ID,
                    expectedAdminId
            );
        }

        if (currentSettings != null
                && !isRedirectingToLogin) {

            outState.putBundle(
                    STATE_DRAFT,
                    captureDraft()
            );
        }

        super.onSaveInstanceState(outState);
    }

    private void setupWindowInsets() {
        View root = findViewById(
                R.id.adminSettingsRoot
        );

        final int initialLeft =
                root.getPaddingLeft();

        final int initialTop =
                root.getPaddingTop();

        final int initialRight =
                root.getPaddingRight();

        final int initialBottom =
                root.getPaddingBottom();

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
        toolbarAdminSettings = findViewById(
                R.id.toolbarAdminSettings
        );

        scrollAdminSettingsContent = findViewById(
                R.id.scrollAdminSettingsContent
        );

        tilAdminSettingsSalonName = findViewById(
                R.id.tilAdminSettingsSalonName
        );

        tilAdminSettingsContactPhone = findViewById(
                R.id.tilAdminSettingsContactPhone
        );

        tilAdminSettingsContactEmail = findViewById(
                R.id.tilAdminSettingsContactEmail
        );

        tilAdminSettingsDescription = findViewById(
                R.id.tilAdminSettingsDescription
        );

        tilAdminSettingsMinimumBookingNotice = findViewById(
                R.id.tilAdminSettingsMinimumBookingNotice
        );

        tilAdminSettingsMaximumBookingAdvance = findViewById(
                R.id.tilAdminSettingsMaximumBookingAdvance
        );

        tilAdminSettingsCancellationNotice = findViewById(
                R.id.tilAdminSettingsCancellationNotice
        );

        tilAdminSettingsRescheduleNotice = findViewById(
                R.id.tilAdminSettingsRescheduleNotice
        );

        tilAdminSettingsPausedMessage = findViewById(
                R.id.tilAdminSettingsPausedMessage
        );

        edtAdminSettingsSalonName = findViewById(
                R.id.edtAdminSettingsSalonName
        );

        edtAdminSettingsContactPhone = findViewById(
                R.id.edtAdminSettingsContactPhone
        );

        edtAdminSettingsContactEmail = findViewById(
                R.id.edtAdminSettingsContactEmail
        );

        edtAdminSettingsDescription = findViewById(
                R.id.edtAdminSettingsDescription
        );

        edtAdminSettingsMinimumBookingNotice = findViewById(
                R.id.edtAdminSettingsMinimumBookingNotice
        );

        edtAdminSettingsMaximumBookingAdvance = findViewById(
                R.id.edtAdminSettingsMaximumBookingAdvance
        );

        edtAdminSettingsCancellationNotice = findViewById(
                R.id.edtAdminSettingsCancellationNotice
        );

        edtAdminSettingsRescheduleNotice = findViewById(
                R.id.edtAdminSettingsRescheduleNotice
        );

        edtAdminSettingsPausedMessage = findViewById(
                R.id.edtAdminSettingsPausedMessage
        );

        switchAdminSettingsNewBookings = findViewById(
                R.id.switchAdminSettingsNewBookings
        );

        switchAdminSettingsBookingCancellations = findViewById(
                R.id.switchAdminSettingsBookingCancellations
        );

        switchAdminSettingsRescheduleRequests = findViewById(
                R.id.switchAdminSettingsRescheduleRequests
        );

        switchAdminSettingsAcceptingBookings = findViewById(
                R.id.switchAdminSettingsAcceptingBookings
        );

        btnAdminSettingsSave = findViewById(
                R.id.btnAdminSettingsSave
        );

        btnAdminSettingsCancel = findViewById(
                R.id.btnAdminSettingsCancel
        );

        btnAdminSettingsRetry = findViewById(
                R.id.btnAdminSettingsRetry
        );

        layoutAdminSettingsLoading = findViewById(
                R.id.layoutAdminSettingsLoading
        );

        layoutAdminSettingsError = findViewById(
                R.id.layoutAdminSettingsError
        );

        layoutAdminSettingsActions = findViewById(
                R.id.layoutAdminSettingsActions
        );

        layoutAdminSettingsSaving = findViewById(
                R.id.layoutAdminSettingsSaving
        );

        txtAdminSettingsErrorMessage = findViewById(
                R.id.txtAdminSettingsErrorMessage
        );
    }

    private void setupToolbar() {
        toolbarAdminSettings.setNavigationOnClickListener(
                view -> requestExit()
        );
    }

    private void setupListeners() {
        btnAdminSettingsSave.setOnClickListener(
                view -> saveSettings()
        );

        btnAdminSettingsCancel.setOnClickListener(
                view -> requestExit()
        );

        btnAdminSettingsRetry.setOnClickListener(
                view -> loadSettings()
        );

        switchAdminSettingsAcceptingBookings
                .setOnCheckedChangeListener(
                        (buttonView, isChecked) ->
                                updatePausedMessageField()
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

    private void loadSettings() {
        if (isLoading
                || isSaving
                || isRedirectingToLogin) {
            return;
        }

        if (!ensureAdminSession()) {
            return;
        }

        isLoading = true;

        final int currentGeneration =
                ++requestGeneration;

        showLoadingState();

        executor.execute(() -> {
            SalonSettings loadedSettings = null;
            RuntimeException loadError = null;

            try {
                loadedSettings =
                        SalonSettingsRepository.getSettings(
                                getApplicationContext()
                        );

            } catch (RuntimeException exception) {
                loadError = exception;
            }

            final SalonSettings resultSettings =
                    loadedSettings;

            final RuntimeException resultError =
                    loadError;

            runOnUiThread(() -> {
                if (!isActivityActive()
                        || currentGeneration != requestGeneration) {
                    return;
                }

                isLoading = false;

                if (!ensureAdminSession()) {
                    return;
                }

                if (resultError instanceof SecurityException) {
                    redirectToLogin();
                    return;
                }

                if (resultError != null) {
                    String message =
                            resultError.getMessage();

                    if (message == null
                            || message.trim().isEmpty()) {

                        message =
                                "Không thể tải thiết lập Salon.";
                    }

                    showErrorState(message);
                    return;
                }

                if (resultSettings == null) {
                    showErrorState(
                            "Không tìm thấy dữ liệu thiết lập Salon."
                    );
                    return;
                }

                currentSettings = resultSettings;

                bindSettings(resultSettings);

                if (pendingDraft != null) {
                    restoreDraft(pendingDraft);
                    pendingDraft = null;
                }

                showContentState();
            });
        });
    }

    private void bindSettings(
            SalonSettings settings
    ) {
        edtAdminSettingsSalonName.setText(
                settings.getSalonName()
        );

        edtAdminSettingsContactPhone.setText(
                settings.getContactPhone()
        );

        edtAdminSettingsContactEmail.setText(
                settings.getContactEmail()
        );

        edtAdminSettingsDescription.setText(
                settings.getDescription()
        );

        edtAdminSettingsMinimumBookingNotice.setText(
                String.valueOf(
                        settings.getMinimumBookingNoticeMinutes()
                )
        );

        edtAdminSettingsMaximumBookingAdvance.setText(
                String.valueOf(
                        settings.getMaximumBookingAdvanceDays()
                )
        );

        edtAdminSettingsCancellationNotice.setText(
                String.valueOf(
                        settings.getCancellationNoticeHours()
                )
        );

        edtAdminSettingsRescheduleNotice.setText(
                String.valueOf(
                        settings.getRescheduleNoticeHours()
                )
        );

        switchAdminSettingsNewBookings.setChecked(
                settings.isNotifyNewBookings()
        );

        switchAdminSettingsBookingCancellations.setChecked(
                settings.isNotifyBookingCancellations()
        );

        switchAdminSettingsRescheduleRequests.setChecked(
                settings.isNotifyRescheduleRequests()
        );

        switchAdminSettingsAcceptingBookings.setChecked(
                settings.isAcceptingNewBookings()
        );

        edtAdminSettingsPausedMessage.setText(
                settings.getBookingPausedMessage()
        );

        clearInputErrors();
        updatePausedMessageField();
    }

    private void saveSettings() {
        if (isLoading
                || isSaving
                || isRedirectingToLogin) {
            return;
        }

        if (!ensureAdminSession()) {
            return;
        }

        if (currentSettings == null) {
            showToast(
                    "Chưa tải được thông tin thiết lập Salon."
            );
            return;
        }

        clearInputErrors();

        String salonName = getInputText(
                edtAdminSettingsSalonName
        );

        String contactPhone = getInputText(
                edtAdminSettingsContactPhone
        );

        String contactEmail = getInputText(
                edtAdminSettingsContactEmail
        );

        String description = getInputText(
                edtAdminSettingsDescription
        );

        String pausedMessage = getInputText(
                edtAdminSettingsPausedMessage
        );

        if (salonName.isEmpty()) {
            showFieldError(
                    tilAdminSettingsSalonName,
                    edtAdminSettingsSalonName,
                    "Vui lòng nhập tên Salon."
            );
            return;
        }

        if (salonName.length() > 100) {
            showFieldError(
                    tilAdminSettingsSalonName,
                    edtAdminSettingsSalonName,
                    "Tên Salon không được vượt quá 100 ký tự."
            );
            return;
        }

        if (!contactPhone.isEmpty()
                && !contactPhone.matches(
                "^\\+?[0-9]{8,15}$"
        )) {

            showFieldError(
                    tilAdminSettingsContactPhone,
                    edtAdminSettingsContactPhone,
                    "Số điện thoại phải gồm 8 đến 15 chữ số."
            );
            return;
        }

        if (!contactEmail.isEmpty()
                && (contactEmail.length() > 254
                || !Patterns.EMAIL_ADDRESS
                .matcher(contactEmail)
                .matches())) {

            showFieldError(
                    tilAdminSettingsContactEmail,
                    edtAdminSettingsContactEmail,
                    "Email liên hệ không hợp lệ."
            );
            return;
        }

        if (description.length() > 1000) {
            showFieldError(
                    tilAdminSettingsDescription,
                    edtAdminSettingsDescription,
                    "Mô tả không được vượt quá 1000 ký tự."
            );
            return;
        }

        Integer minimumBookingNotice = readRequiredNumber(
                edtAdminSettingsMinimumBookingNotice,
                tilAdminSettingsMinimumBookingNotice,
                0,
                10080,
                "Thời gian đặt trước tối thiểu"
        );

        if (minimumBookingNotice == null) {
            return;
        }

        Integer maximumBookingAdvance = readRequiredNumber(
                edtAdminSettingsMaximumBookingAdvance,
                tilAdminSettingsMaximumBookingAdvance,
                1,
                365,
                "Số ngày đặt trước tối đa"
        );

        if (maximumBookingAdvance == null) {
            return;
        }

        Integer cancellationNotice = readRequiredNumber(
                edtAdminSettingsCancellationNotice,
                tilAdminSettingsCancellationNotice,
                0,
                720,
                "Thời hạn hủy lịch"
        );

        if (cancellationNotice == null) {
            return;
        }

        Integer rescheduleNotice = readRequiredNumber(
                edtAdminSettingsRescheduleNotice,
                tilAdminSettingsRescheduleNotice,
                0,
                720,
                "Thời hạn yêu cầu đổi lịch"
        );

        if (rescheduleNotice == null) {
            return;
        }

        if (minimumBookingNotice
                > maximumBookingAdvance * 1440) {

            showFieldError(
                    tilAdminSettingsMinimumBookingNotice,
                    edtAdminSettingsMinimumBookingNotice,
                    "Thời gian tối thiểu không được lớn hơn "
                            + "thời gian đặt trước tối đa."
            );
            return;
        }

        boolean acceptingBookings =
                switchAdminSettingsAcceptingBookings.isChecked();

        if (pausedMessage.length() > 300) {
            showFieldError(
                    tilAdminSettingsPausedMessage,
                    edtAdminSettingsPausedMessage,
                    "Thông báo không được vượt quá 300 ký tự."
            );
            return;
        }

        if (!acceptingBookings
                && pausedMessage.isEmpty()) {

            showFieldError(
                    tilAdminSettingsPausedMessage,
                    edtAdminSettingsPausedMessage,
                    "Vui lòng nhập thông báo tạm ngừng nhận lịch."
            );
            return;
        }

        SalonSettings updatedSettings;

        try {
            updatedSettings = new SalonSettings(
                    salonName,
                    contactPhone,
                    contactEmail,
                    description,
                    minimumBookingNotice,
                    maximumBookingAdvance,
                    cancellationNotice,
                    rescheduleNotice,
                    switchAdminSettingsNewBookings.isChecked(),
                    switchAdminSettingsBookingCancellations.isChecked(),
                    switchAdminSettingsRescheduleRequests.isChecked(),
                    acceptingBookings,
                    pausedMessage
            );

        } catch (IllegalArgumentException exception) {
            showToast(
                    exception.getMessage() == null
                            ? "Thiết lập Salon không hợp lệ."
                            : exception.getMessage()
            );
            return;
        }

        if (updatedSettings.equals(currentSettings)) {
            showToast(
                    "Thông tin thiết lập không có thay đổi."
            );
            finish();
            return;
        }

        if (currentSettings.isAcceptingNewBookings()
                && !updatedSettings.isAcceptingNewBookings()) {

            showPauseBookingConfirmation(updatedSettings);
            return;
        }

        persistSettings(updatedSettings);
    }

    private Integer readRequiredNumber(
            TextInputEditText editText,
            TextInputLayout inputLayout,
            int minimum,
            int maximum,
            String fieldName
    ) {
        String value = getInputText(editText);

        if (value.isEmpty()) {
            showFieldError(
                    inputLayout,
                    editText,
                    "Vui lòng nhập " + fieldName.toLowerCase() + "."
            );
            return null;
        }

        int parsedValue;

        try {
            parsedValue = Integer.parseInt(value);

        } catch (NumberFormatException exception) {
            showFieldError(
                    inputLayout,
                    editText,
                    fieldName + " phải là số nguyên hợp lệ."
            );
            return null;
        }

        if (parsedValue < minimum
                || parsedValue > maximum) {

            showFieldError(
                    inputLayout,
                    editText,
                    fieldName
                            + " phải nằm trong khoảng "
                            + minimum
                            + " đến "
                            + maximum
                            + "."
            );
            return null;
        }

        return parsedValue;
    }

    private void showPauseBookingConfirmation(
            SalonSettings updatedSettings
    ) {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Tạm ngừng nhận đặt lịch?")
                .setMessage(
                        "Bạn đang tắt chức năng nhận đặt lịch mới. "
                                + "Thiết lập này sẽ được lưu trên thiết bị. "
                                + "Để áp dụng trên toàn hệ thống, "
                                + "cần kết nối Backend."
                )
                .setNegativeButton(
                        "Quay lại",
                        (dialog, which) -> dialog.dismiss()
                )
                .setPositiveButton(
                        "Xác nhận lưu",
                        (dialog, which) ->
                                persistSettings(updatedSettings)
                )
                .show();
    }

    private void persistSettings(
            SalonSettings updatedSettings
    ) {
        if (isLoading
                || isSaving
                || isRedirectingToLogin) {
            return;
        }

        if (!ensureAdminSession()) {
            return;
        }

        isSaving = true;

        final int currentGeneration =
                ++requestGeneration;

        showSavingState();

        executor.execute(() -> {
            SalonSettings savedSettings = null;
            RuntimeException saveError = null;

            try {
                savedSettings =
                        SalonSettingsRepository.saveSettings(
                                getApplicationContext(),
                                updatedSettings
                        );

            } catch (RuntimeException exception) {
                saveError = exception;
            }

            final SalonSettings resultSettings =
                    savedSettings;

            final RuntimeException resultError =
                    saveError;

            runOnUiThread(() -> {
                if (!isActivityActive()
                        || currentGeneration != requestGeneration) {
                    return;
                }

                isSaving = false;

                if (!ensureAdminSession()) {
                    return;
                }

                if (resultError instanceof SecurityException) {
                    redirectToLogin();
                    return;
                }

                restoreFormState();

                if (resultError != null) {
                    String message =
                            resultError.getMessage();

                    if (message == null
                            || message.trim().isEmpty()) {

                        message =
                                "Không thể lưu thiết lập Salon.";
                    }

                    showToast(message);
                    return;
                }

                if (resultSettings == null) {
                    showToast(
                            "Không nhận được dữ liệu sau khi lưu."
                    );
                    return;
                }

                currentSettings = resultSettings;

                showToast(
                        "Lưu thiết lập Salon thành công."
                );

                setResult(RESULT_OK);
                finish();
            });
        });
    }

    private void showFieldError(
            TextInputLayout inputLayout,
            TextInputEditText editText,
            String message
    ) {
        inputLayout.setError(message);

        editText.requestFocus();

        scrollAdminSettingsContent.post(
                () -> scrollAdminSettingsContent.smoothScrollTo(
                        0,
                        inputLayout.getTop()
                )
        );
    }

    private void clearInputErrors() {
        tilAdminSettingsSalonName.setError(null);
        tilAdminSettingsContactPhone.setError(null);
        tilAdminSettingsContactEmail.setError(null);
        tilAdminSettingsDescription.setError(null);

        tilAdminSettingsMinimumBookingNotice.setError(null);
        tilAdminSettingsMaximumBookingAdvance.setError(null);
        tilAdminSettingsCancellationNotice.setError(null);
        tilAdminSettingsRescheduleNotice.setError(null);

        tilAdminSettingsPausedMessage.setError(null);
    }

    private void updatePausedMessageField() {
        boolean acceptingBookings =
                switchAdminSettingsAcceptingBookings.isChecked();

        boolean enabled =
                !isSaving
                        && !isLoading
                        && !acceptingBookings;

        tilAdminSettingsPausedMessage.setEnabled(enabled);

        if (acceptingBookings) {
            tilAdminSettingsPausedMessage.setError(null);
        }
    }

    private boolean hasUnsavedChanges() {
        if (currentSettings == null) {
            return false;
        }

        return !getInputText(
                edtAdminSettingsSalonName
        ).equals(currentSettings.getSalonName())

                || !getInputText(
                edtAdminSettingsContactPhone
        ).equals(currentSettings.getContactPhone())

                || !getInputText(
                edtAdminSettingsContactEmail
        ).equals(currentSettings.getContactEmail())

                || !getInputText(
                edtAdminSettingsDescription
        ).equals(currentSettings.getDescription())

                || !getInputText(
                edtAdminSettingsMinimumBookingNotice
        ).equals(String.valueOf(
                currentSettings.getMinimumBookingNoticeMinutes()
        ))

                || !getInputText(
                edtAdminSettingsMaximumBookingAdvance
        ).equals(String.valueOf(
                currentSettings.getMaximumBookingAdvanceDays()
        ))

                || !getInputText(
                edtAdminSettingsCancellationNotice
        ).equals(String.valueOf(
                currentSettings.getCancellationNoticeHours()
        ))

                || !getInputText(
                edtAdminSettingsRescheduleNotice
        ).equals(String.valueOf(
                currentSettings.getRescheduleNoticeHours()
        ))

                || switchAdminSettingsNewBookings.isChecked()
                != currentSettings.isNotifyNewBookings()

                || switchAdminSettingsBookingCancellations.isChecked()
                != currentSettings.isNotifyBookingCancellations()

                || switchAdminSettingsRescheduleRequests.isChecked()
                != currentSettings.isNotifyRescheduleRequests()

                || switchAdminSettingsAcceptingBookings.isChecked()
                != currentSettings.isAcceptingNewBookings()

                || !getInputText(
                edtAdminSettingsPausedMessage
        ).equals(currentSettings.getBookingPausedMessage());
    }

    private void requestExit() {
        if (isSaving) {
            showToast(
                    "Đang lưu thiết lập Salon."
            );
            return;
        }

        if (isLoading || !hasUnsavedChanges()) {
            finish();
            return;
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle("Hủy thay đổi?")
                .setMessage(
                        "Bạn có những thiết lập chưa được lưu. "
                                + "Bạn có muốn rời màn hình "
                                + "và bỏ các thay đổi này không?"
                )
                .setNegativeButton(
                        "Tiếp tục chỉnh sửa",
                        (dialog, which) -> dialog.dismiss()
                )
                .setPositiveButton(
                        "Bỏ thay đổi",
                        (dialog, which) -> finish()
                )
                .show();
    }

    private void showLoadingState() {
        scrollAdminSettingsContent.setVisibility(
                View.GONE
        );

        layoutAdminSettingsActions.setVisibility(
                View.GONE
        );

        layoutAdminSettingsError.setVisibility(
                View.GONE
        );

        layoutAdminSettingsLoading.setVisibility(
                View.VISIBLE
        );
    }

    private void showContentState() {
        layoutAdminSettingsLoading.setVisibility(
                View.GONE
        );

        layoutAdminSettingsError.setVisibility(
                View.GONE
        );

        scrollAdminSettingsContent.setVisibility(
                View.VISIBLE
        );

        layoutAdminSettingsActions.setVisibility(
                View.VISIBLE
        );

        layoutAdminSettingsSaving.setVisibility(
                View.GONE
        );

        setFormEnabled(true);
    }

    private void showErrorState(
            String message
    ) {
        layoutAdminSettingsLoading.setVisibility(
                View.GONE
        );

        scrollAdminSettingsContent.setVisibility(
                View.GONE
        );

        layoutAdminSettingsActions.setVisibility(
                View.GONE
        );

        txtAdminSettingsErrorMessage.setText(
                message
        );

        layoutAdminSettingsError.setVisibility(
                View.VISIBLE
        );
    }

    private void showSavingState() {
        setFormEnabled(false);

        layoutAdminSettingsSaving.setVisibility(
                View.VISIBLE
        );
    }

    private void restoreFormState() {
        layoutAdminSettingsSaving.setVisibility(
                View.GONE
        );

        setFormEnabled(true);
    }

    private void setFormEnabled(
            boolean enabled
    ) {
        tilAdminSettingsSalonName.setEnabled(enabled);
        tilAdminSettingsContactPhone.setEnabled(enabled);
        tilAdminSettingsContactEmail.setEnabled(enabled);
        tilAdminSettingsDescription.setEnabled(enabled);

        tilAdminSettingsMinimumBookingNotice.setEnabled(
                enabled
        );

        tilAdminSettingsMaximumBookingAdvance.setEnabled(
                enabled
        );

        tilAdminSettingsCancellationNotice.setEnabled(
                enabled
        );

        tilAdminSettingsRescheduleNotice.setEnabled(
                enabled
        );

        switchAdminSettingsNewBookings.setEnabled(enabled);

        switchAdminSettingsBookingCancellations.setEnabled(
                enabled
        );

        switchAdminSettingsRescheduleRequests.setEnabled(
                enabled
        );

        switchAdminSettingsAcceptingBookings.setEnabled(
                enabled
        );

        btnAdminSettingsSave.setEnabled(enabled);
        btnAdminSettingsCancel.setEnabled(enabled);

        tilAdminSettingsPausedMessage.setEnabled(
                enabled
                        && !switchAdminSettingsAcceptingBookings
                        .isChecked()
        );
    }

    private Bundle captureDraft() {
        Bundle draft = new Bundle();

        draft.putString(
                "salonName",
                getInputText(edtAdminSettingsSalonName)
        );

        draft.putString(
                "contactPhone",
                getInputText(edtAdminSettingsContactPhone)
        );

        draft.putString(
                "contactEmail",
                getInputText(edtAdminSettingsContactEmail)
        );

        draft.putString(
                "description",
                getInputText(edtAdminSettingsDescription)
        );

        draft.putString(
                "minimumBookingNotice",
                getInputText(
                        edtAdminSettingsMinimumBookingNotice
                )
        );

        draft.putString(
                "maximumBookingAdvance",
                getInputText(
                        edtAdminSettingsMaximumBookingAdvance
                )
        );

        draft.putString(
                "cancellationNotice",
                getInputText(
                        edtAdminSettingsCancellationNotice
                )
        );

        draft.putString(
                "rescheduleNotice",
                getInputText(
                        edtAdminSettingsRescheduleNotice
                )
        );

        draft.putBoolean(
                "notifyNewBookings",
                switchAdminSettingsNewBookings.isChecked()
        );

        draft.putBoolean(
                "notifyCancellations",
                switchAdminSettingsBookingCancellations.isChecked()
        );

        draft.putBoolean(
                "notifyReschedules",
                switchAdminSettingsRescheduleRequests.isChecked()
        );

        draft.putBoolean(
                "acceptingBookings",
                switchAdminSettingsAcceptingBookings.isChecked()
        );

        draft.putString(
                "pausedMessage",
                getInputText(edtAdminSettingsPausedMessage)
        );

        return draft;
    }

    private void restoreDraft(
            Bundle draft
    ) {
        edtAdminSettingsSalonName.setText(
                draft.getString("salonName", "")
        );

        edtAdminSettingsContactPhone.setText(
                draft.getString("contactPhone", "")
        );

        edtAdminSettingsContactEmail.setText(
                draft.getString("contactEmail", "")
        );

        edtAdminSettingsDescription.setText(
                draft.getString("description", "")
        );

        edtAdminSettingsMinimumBookingNotice.setText(
                draft.getString("minimumBookingNotice", "")
        );

        edtAdminSettingsMaximumBookingAdvance.setText(
                draft.getString("maximumBookingAdvance", "")
        );

        edtAdminSettingsCancellationNotice.setText(
                draft.getString("cancellationNotice", "")
        );

        edtAdminSettingsRescheduleNotice.setText(
                draft.getString("rescheduleNotice", "")
        );

        switchAdminSettingsNewBookings.setChecked(
                draft.getBoolean("notifyNewBookings", true)
        );

        switchAdminSettingsBookingCancellations.setChecked(
                draft.getBoolean("notifyCancellations", true)
        );

        switchAdminSettingsRescheduleRequests.setChecked(
                draft.getBoolean("notifyReschedules", true)
        );

        switchAdminSettingsAcceptingBookings.setChecked(
                draft.getBoolean("acceptingBookings", true)
        );

        edtAdminSettingsPausedMessage.setText(
                draft.getString("pausedMessage", "")
        );

        updatePausedMessageField();
    }

    private String getInputText(
            TextInputEditText editText
    ) {
        if (editText.getText() == null) {
            return "";
        }

        return editText.getText()
                .toString()
                .trim();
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
        if (!hasValidAdminSession()) {
            redirectToLogin();
            return false;
        }

        String currentAdminId =
                sessionManager.getUserId().trim();

        if (expectedAdminId != null
                && !expectedAdminId.equals(currentAdminId)) {

            showToast(
                    "Phiên tài khoản đã thay đổi."
            );

            finish();
            return false;
        }

        return true;
    }

    private void redirectToLogin() {
        if (isFinishing() || isDestroyed()) {
            return;
        }

        isRedirectingToLogin = true;
        requestGeneration++;

        Intent intent = new Intent(
                AdminSettingsActivity.this,
                LoginActivity.class
        );

        intent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);
        finish();
    }

    private boolean isActivityActive() {
        return !isFinishing()
                && !isDestroyed()
                && !isRedirectingToLogin;
    }

    private void showToast(
            String message
    ) {
        Toast.makeText(
                this,
                message,
                Toast.LENGTH_SHORT
        ).show();
    }

    @Override
    protected void onDestroy() {
        requestGeneration++;

        executor.shutdown();

        super.onDestroy();
    }
}

