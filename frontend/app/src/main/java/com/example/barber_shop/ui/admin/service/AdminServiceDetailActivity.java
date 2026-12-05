
package com.example.barber_shop.ui.admin.service;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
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
import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.dto.response.ServiceResponse;
import com.example.barber_shop.data.repository.AdminServiceRemoteRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.text.NumberFormat;
import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

public class AdminServiceDetailActivity extends AppCompatActivity {

    public static final String EXTRA_SERVICE_ID =
            "extra_admin_service_id";

    private static final String STATUS_ACTIVE =
            AdminServiceRemoteRepository.STATUS_ACTIVE;

    private static final String STATUS_INACTIVE =
            AdminServiceRemoteRepository.STATUS_INACTIVE;

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private static final TimeZone VIETNAM_TIME_ZONE =
            TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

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

    private SessionManager sessionManager;

    private SessionManager.SessionSnapshot screenSession;

    @Nullable
    private ServiceResponse currentService;

    @Nullable
    private String serviceId;

    @Nullable
    private Call imageCall;

    private boolean isRedirectingToLogin;

    private boolean isUpdatingStatus;

    private int loadRequestVersion;

    private enum DetailState {

        LOADING,
        CONTENT,
        NOT_FOUND,
        ERROR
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

        if (!hasValidAdminSession()) {

            openLogin();

            return;
        }

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_admin_service_detail
        );

        setupWindowInsets();

        readServiceId();

        setupListeners();

        setupBackHandler();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (isFinishing()
                || isDestroyed()
                || isRedirectingToLogin) {

            return;
        }

        if (!ensureAdminSession()) {

            return;
        }

        if (!isUpdatingStatus) {

            loadService();
        }
    }

    private void setupWindowInsets() {

        View root = view(
                R.id.adminServiceDetailRoot
        );

        int initialLeft =
                root.getPaddingLeft();

        int initialTop =
                root.getPaddingTop();

        int initialRight =
                root.getPaddingRight();

        int initialBottom =
                root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (v, windowInsets) -> {

                    Insets insets =
                            windowInsets.getInsets(
                                    WindowInsetsCompat
                                            .Type.systemBars()
                            );

                    v.setPadding(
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

    private void readServiceId() {

        Intent intent =
                getIntent();

        serviceId =
                intent == null
                        ? ""
                        : safeText(
                        intent.getStringExtra(
                                EXTRA_SERVICE_ID
                        )
                );
    }

    private void setupListeners() {

        MaterialToolbar toolbar =
                findViewById(
                        R.id.toolbarAdminServiceDetail
                );

        toolbar.setNavigationOnClickListener(
                v -> attemptToLeave()
        );

        view(
                R.id.btnAdminServiceDetailBackToList
        ).setOnClickListener(
                v -> attemptToLeave()
        );

        view(
                R.id.btnAdminServiceDetailRetry
        ).setOnClickListener(
                v -> loadService()
        );

        view(
                R.id.btnAdminServiceDetailEdit
        ).setOnClickListener(
                v -> openEditService()
        );

        view(
                R.id.btnAdminServiceDetailToggleStatus
        ).setOnClickListener(
                v -> confirmToggleServiceStatus()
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

    private void attemptToLeave() {

        if (isUpdatingStatus) {

            Toast.makeText(
                    this,
                    "Đang cập nhật trạng thái dịch vụ.",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        finish();
    }

    private void loadService() {

        if (isFinishing()
                || isDestroyed()
                || isUpdatingStatus
                || !ensureAdminSession()) {

            return;
        }

        if (!isValidUuid(serviceId)) {

            currentService = null;

            showDetailState(
                    DetailState.NOT_FOUND
            );

            updateActionState();

            return;
        }

        int version =
                ++loadRequestVersion;

        currentService = null;

        cancelImageRequest();

        showDetailState(
                DetailState.LOADING
        );

        updateActionState();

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

                        bindService(service);
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canHandleResult(version)) {

                            return;
                        }

                        currentService = null;

                        if (isNotFoundError(message)) {

                            showDetailState(
                                    DetailState.NOT_FOUND
                            );

                        } else {

                            showLoadError(message);
                        }

                        updateActionState();
                    }
                }
        );
    }

    private void bindService(
            @NonNull ServiceResponse service
    ) {
        currentService =
                service;

        text(
                R.id.txtAdminServiceDetailName
        ).setText(
                displayText(
                        service.getName(),
                        "Chưa có tên dịch vụ"
                )
        );

        text(
                R.id.txtAdminServiceDetailCode
        ).setText(
                "Mã dịch vụ: "
                        + displayText(
                        service.getId(),
                        "—"
                )
        );

        text(
                R.id.txtAdminServiceDetailPrice
        ).setText(
                formatPrice(
                        service.getPrice()
                )
        );

        text(
                R.id.txtAdminServiceDetailDuration
        ).setText(
                service.getDurationMinutes()
                        + " phút"
        );

        text(
                R.id.txtAdminServiceDetailDescription
        ).setText(
                displayText(
                        service.getDescription(),
                        "Chưa cập nhật mô tả dịch vụ."
                )
        );

        text(
                R.id.txtAdminServiceDetailCreatedAt
        ).setText(
                formatDateTime(
                        service.getCreatedAt()
                )
        );

        text(
                R.id.txtAdminServiceDetailUpdatedAt
        ).setText(
                formatDateTime(
                        service.getUpdatedAt()
                )
        );

        visible(
                R.id.txtAdminServiceDetailCategory,
                false
        );

        ImageView image =
                findViewById(
                        R.id.imgAdminServiceDetail
                );

        image.setContentDescription(
                "Hình ảnh dịch vụ "
                        + safeText(
                        service.getName()
                )
        );

        bindServiceStatus(
                service.getStatus()
        );

        bindServiceImage(
                service.getImageUrl()
        );

        showDetailState(
                DetailState.CONTENT
        );

        updateActionState();
    }

    private void bindServiceStatus(
            @Nullable String status
    ) {
        String statusLabel;

        String statusDescription;

        String actionLabel;

        int statusColor;

        if (STATUS_ACTIVE.equals(status)) {

            statusLabel =
                    "Đang hoạt động";

            statusDescription =
                    "Dịch vụ đang hoạt động và có thể "
                            + "được sử dụng khi đặt lịch "
                            + "nếu đáp ứng các điều kiện "
                            + "nghiệp vụ của hệ thống.";

            actionLabel =
                    "Ngừng hoạt động";

            statusColor =
                    color(
                            R.color.status_completed
                    );

        } else if (STATUS_INACTIVE.equals(status)) {

            statusLabel =
                    "Ngừng hoạt động";

            statusDescription =
                    "Dịch vụ hiện không được sử dụng "
                            + "để tạo lịch hẹn mới.";

            actionLabel =
                    "Kích hoạt";

            statusColor =
                    color(
                            R.color.status_cancelled
                    );

        } else {

            statusLabel =
                    "Chưa xác định";

            statusDescription =
                    "Không thể xác định trạng thái dịch vụ.";

            actionLabel =
                    "Thay đổi trạng thái";

            statusColor =
                    color(
                            R.color.text_secondary
                    );
        }

        TextView statusText =
                text(
                        R.id.txtAdminServiceDetailStatus
                );

        statusText.setText(
                statusLabel
        );

        statusText.setTextColor(
                statusColor
        );

        MaterialCardView statusCard =
                findViewById(
                        R.id.cardAdminServiceDetailStatus
                );

        statusCard.setCardBackgroundColor(
                ColorUtils.blendARGB(
                        color(R.color.surface),
                        statusColor,
                        0.12f
                )
        );

        text(
                R.id.txtAdminServiceDetailStatusDescription
        ).setText(
                statusDescription
        );

        text(
                R.id.btnAdminServiceDetailToggleStatus
        ).setText(
                actionLabel
        );
    }

    private void openEditService() {

        if (!ensureAdminSession()
                || isUpdatingStatus
                || currentService == null) {

            return;
        }

        String selectedServiceId =
                currentService.getId();

        if (!isValidUuid(selectedServiceId)) {

            Toast.makeText(
                    this,
                    "Không tìm thấy ID dịch vụ hợp lệ.",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        Intent intent =
                new Intent(
                        this,
                        AdminServiceFormActivity.class
                );

        intent.putExtra(
                AdminServiceFormActivity.EXTRA_SERVICE_ID,
                selectedServiceId
        );

        startActivity(intent);
    }

    private void confirmToggleServiceStatus() {

        if (!ensureAdminSession()
                || isUpdatingStatus
                || currentService == null) {

            return;
        }

        ServiceResponse selectedService =
                currentService;

        String currentStatus =
                selectedService.getStatus();

        if (!hasKnownStatus(currentStatus)) {

            Toast.makeText(
                    this,
                    "Trạng thái dịch vụ không hợp lệ.",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        int version =
                loadRequestVersion;

        boolean isDeactivating =
                STATUS_ACTIVE.equals(
                        currentStatus
                );

        String targetStatus =
                isDeactivating
                        ? STATUS_INACTIVE
                        : STATUS_ACTIVE;

        String serviceName =
                displayText(
                        selectedService.getName(),
                        "Dịch vụ"
                );

        String title =
                isDeactivating
                        ? "Ngừng hoạt động dịch vụ?"
                        : "Kích hoạt dịch vụ?";

        String message;

        if (isDeactivating) {

            message =
                    "Bạn có muốn ngừng hoạt động dịch vụ \""
                            + serviceName
                            + "\" không?\n\n"
                            + "Backend sẽ kiểm tra các lịch hẹn "
                            + "chưa hoàn thành liên quan "
                            + "trước khi cho phép thay đổi trạng thái.";

        } else {

            message =
                    "Bạn có muốn kích hoạt dịch vụ \""
                            + serviceName
                            + "\" không?\n\n"
                            + "Dịch vụ có thể được sử dụng "
                            + "để đặt lịch khi đáp ứng "
                            + "các điều kiện nghiệp vụ khác.";
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setMessage(message)
                .setNegativeButton(
                        "Hủy",
                        (dialog, which) -> dialog.dismiss()
                )
                .setPositiveButton(
                        isDeactivating
                                ? "Ngừng hoạt động"
                                : "Kích hoạt",
                        (dialog, which) -> {

                            if (!canHandleResult(version)
                                    || currentService
                                    != selectedService) {

                                return;
                            }

                            updateServiceStatus(
                                    selectedService.getId(),
                                    targetStatus
                            );
                        }
                )
                .show();
    }

    private void updateServiceStatus(
            @NonNull String targetServiceId,
            @NonNull String newStatus
    ) {
        if (!ensureAdminSession()
                || isUpdatingStatus
                || currentService == null
                || !isValidUuid(targetServiceId)
                || !targetServiceId.equalsIgnoreCase(
                currentService.getId()
        )
                || !hasKnownStatus(newStatus)) {

            return;
        }

        if (newStatus.equals(
                currentService.getStatus()
        )) {

            return;
        }

        int version =
                ++loadRequestVersion;

        cancelImageRequest();

        isUpdatingStatus = true;

        updateActionState();

        AdminServiceRemoteRepository.updateServiceStatus(
                this,
                targetServiceId,
                newStatus,
                new AdminServiceRemoteRepository
                        .ResultCallback<ServiceResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull ServiceResponse service
                    ) {
                        if (!canHandleResult(version)) {

                            return;
                        }

                        isUpdatingStatus = false;

                        if (!targetServiceId.equalsIgnoreCase(
                                service.getId()
                        )
                                || !newStatus.equals(
                                service.getStatus()
                        )) {

                            currentService = null;

                            showLoadError(
                                    "Chưa thể xác nhận trạng thái "
                                            + "mới của dịch vụ. "
                                            + "Vui lòng tải lại dữ liệu."
                            );

                            return;
                        }

                        bindService(service);

                        Toast.makeText(
                                AdminServiceDetailActivity.this,
                                service.isActive()
                                        ? "Đã kích hoạt dịch vụ."
                                        : "Đã ngừng hoạt động dịch vụ.",
                                Toast.LENGTH_SHORT
                        ).show();
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canHandleResult(version)) {

                            return;
                        }

                        isUpdatingStatus = false;

                        currentService = null;

                        showLoadError(
                                displayText(
                                        message,
                                        "Không thể cập nhật "
                                                + "trạng thái dịch vụ."
                                )
                                        + "\n\n"
                                        + "Vui lòng tải lại thông tin "
                                        + "để xác nhận trạng thái "
                                        + "hiện tại trước khi "
                                        + "thực hiện thao tác mới."
                        );
                    }
                }
        );
    }

    private void updateActionState() {

        boolean hasService =
                currentService != null;

        visible(
                R.id.progressAdminServiceDetailAction,
                isUpdatingStatus
        );

        view(
                R.id.btnAdminServiceDetailEdit
        ).setEnabled(
                !isUpdatingStatus
                        && hasService
        );

        view(
                R.id.btnAdminServiceDetailToggleStatus
        ).setEnabled(
                !isUpdatingStatus
                        && hasService
                        && hasKnownStatus(
                        currentService.getStatus()
                )
        );
    }

    private boolean hasKnownStatus(
            @Nullable String status
    ) {
        return STATUS_ACTIVE.equals(status)
                || STATUS_INACTIVE.equals(status);
    }

    private void showDetailState(
            @NonNull DetailState state
    ) {
        visible(
                R.id.scrollAdminServiceDetailContent,
                state == DetailState.CONTENT
        );

        visible(
                R.id.layoutAdminServiceDetailActions,
                state == DetailState.CONTENT
        );

        visible(
                R.id.layoutAdminServiceDetailLoading,
                state == DetailState.LOADING
        );

        visible(
                R.id.layoutAdminServiceDetailNotFound,
                state == DetailState.NOT_FOUND
        );

        visible(
                R.id.layoutAdminServiceDetailError,
                state == DetailState.ERROR
        );

        view(
                R.id.btnAdminServiceDetailRetry
        ).setEnabled(
                state != DetailState.LOADING
                        && !isUpdatingStatus
        );
    }

    private void showLoadError(
            @Nullable String message
    ) {
        text(
                R.id.txtAdminServiceDetailErrorMessage
        ).setText(
                displayText(
                        message,
                        "Không thể tải thông tin dịch vụ. "
                                + "Vui lòng kiểm tra kết nối "
                                + "và thử lại."
                )
        );

        showDetailState(
                DetailState.ERROR
        );

        updateActionState();
    }

    private boolean isNotFoundError(
            @Nullable String message
    ) {
        String value =
                safeText(message);

        return "Không tìm thấy dịch vụ."
                .equalsIgnoreCase(value)
                || "Service not found"
                .equalsIgnoreCase(value);
    }

    private void bindServiceImage(
            @Nullable String imageUrl
    ) {
        cancelImageRequest();

        showDefaultImage();

        if (isBlank(imageUrl)) {

            return;
        }

        HttpUrl url;

        try {

            url = HttpUrl.parse(
                    imageUrl.trim()
            );

        } catch (RuntimeException exception) {

            return;
        }

        if (url == null) {

            return;
        }

        int version =
                loadRequestVersion;

        try {

            Request request =
                    new Request.Builder()
                            .url(url)
                            .get()
                            .build();

            imageCall =
                    IMAGE_CLIENT.newCall(
                            request
                    );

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
                                        version
                                )) {

                                    return;
                                }

                                imageCall = null;

                                showDefaultImage();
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

                                    bitmap =
                                            decodeImage(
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
                                        version
                                )) {

                                    return;
                                }

                                imageCall = null;

                                if (loadedBitmap == null) {

                                    showDefaultImage();

                                } else {

                                    showLoadedImage(
                                            loadedBitmap
                                    );
                                }
                            });
                        }
                    }
            );

        } catch (RuntimeException exception) {

            cancelImageRequest();

            showDefaultImage();
        }
    }

    private boolean canHandleImageResult(
            @NonNull Call call,
            int version
    ) {
        return imageCall == call
                && !call.isCanceled()
                && canHandleResult(version);
    }

    private void showDefaultImage() {

        ImageView image =
                findViewById(
                        R.id.imgAdminServiceDetail
                );

        int padding =
                dp(28);

        image.setPadding(
                padding,
                padding,
                padding,
                padding
        );

        image.setScaleType(
                ImageView.ScaleType.FIT_CENTER
        );

        image.setImageTintList(null);

        image.setImageResource(
                R.drawable.ic_splash_scissors
        );

        image.setColorFilter(
                color(R.color.primary)
        );
    }

    private void showLoadedImage(
            @NonNull Bitmap bitmap
    ) {
        ImageView image =
                findViewById(
                        R.id.imgAdminServiceDetail
                );

        image.clearColorFilter();

        image.setImageTintList(null);

        image.setPadding(
                0, 0, 0, 0
        );

        image.setScaleType(
                ImageView.ScaleType.CENTER_CROP
        );

        image.setImageBitmap(
                bitmap
        );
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
                InputStream input =
                        body.byteStream();

                ByteArrayOutputStream output =
                        new ByteArrayOutputStream()
        ) {
            byte[] buffer =
                    new byte[8192];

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

        options.inSampleSize =
                sampleSize;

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

        if (currentCall != null) {

            currentCall.cancel();
        }
    }

    @NonNull
    private String formatPrice(
            long price
    ) {
        if (price < 0) {

            return "Chưa cập nhật";
        }

        NumberFormat formatter =
                NumberFormat.getIntegerInstance(
                        VIETNAM_LOCALE
                );

        return formatter.format(price) + "đ";
    }

    @NonNull
    private String formatDateTime(
            @Nullable String value
    ) {
        if (isBlank(value)) {

            return "—";
        }

        String normalized =
                value.trim();

        String[] patterns = {
                "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
                "yyyy-MM-dd'T'HH:mm:ssXXX"
        };

        for (String pattern : patterns) {

            SimpleDateFormat inputFormat =
                    new SimpleDateFormat(
                            pattern,
                            Locale.US
                    );

            inputFormat.setLenient(false);

            ParsePosition position =
                    new ParsePosition(0);

            Date date =
                    inputFormat.parse(
                            normalized,
                            position
                    );

            if (date == null
                    || position.getIndex()
                    != normalized.length()) {

                continue;
            }

            SimpleDateFormat outputFormat =
                    new SimpleDateFormat(
                            "HH:mm - dd/MM/yyyy",
                            VIETNAM_LOCALE
                    );

            outputFormat.setTimeZone(
                    VIETNAM_TIME_ZONE
            );

            return outputFormat.format(date);
        }

        return "—";
    }

    private boolean canHandleResult(
            int version
    ) {
        return !isFinishing()
                && !isDestroyed()
                && !isRedirectingToLogin
                && version == loadRequestVersion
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

        ++loadRequestVersion;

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

    private int dp(
            float value
    ) {
        return Math.round(
                value * getResources()
                        .getDisplayMetrics().density
        );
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

    @Override
    protected void onDestroy() {

        ++loadRequestVersion;

        cancelImageRequest();

        super.onDestroy();
    }
}
