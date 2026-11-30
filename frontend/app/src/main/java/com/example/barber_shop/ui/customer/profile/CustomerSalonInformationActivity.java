package com.example.barber_shop.ui.customer.profile;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.util.Patterns;
import android.view.View;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.SalonSettingsResponse;
import com.example.barber_shop.data.repository.SalonSettingsRemoteRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.ResponseBody;
import retrofit2.Call;

public class CustomerSalonInformationActivity
        extends AppCompatActivity {

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private static final TimeZone VIETNAM_TIME_ZONE =
            TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    private static final int MAX_LOGO_BYTES =
            4 * 1024 * 1024;

    private static final int MAX_LOGO_DIMENSION = 4096;

    private static final int TARGET_LOGO_SIZE = 512;

    private static final OkHttpClient LOGO_HTTP_CLIENT =
            new OkHttpClient.Builder()
                    .connectTimeout(10, TimeUnit.SECONDS)
                    .readTimeout(15, TimeUnit.SECONDS)
                    .callTimeout(20, TimeUnit.SECONDS)
                    .followSslRedirects(false)
                    .build();

    private MaterialToolbar toolbarCustomerSalonInformation;

    private View layoutCustomerSalonContent;
    private View layoutCustomerSalonError;
    private View layoutCustomerSalonContact;

    private ProgressBar progressCustomerSalonInformation;
    private ProgressBar progressCustomerSalonLogo;

    private ImageView imgCustomerSalonLogo;

    private TextView txtCustomerSalonLogoStatus;
    private TextView txtCustomerSalonName;
    private TextView txtCustomerSalonDescription;

    private TextView txtCustomerSalonHotline;
    private TextView txtCustomerSalonEmail;
    private TextView txtCustomerSalonWebsite;
    private TextView txtCustomerSalonFacebook;
    private TextView txtCustomerSalonInstagram;

    private TextView txtCustomerSalonContactEmpty;

    private TextView txtCustomerSalonBookingPolicy;
    private TextView txtCustomerSalonCancellationPolicy;
    private TextView txtCustomerSalonUpdatedAt;

    private TextView txtCustomerSalonError;

    private MaterialButton btnCustomerSalonRetry;

    private SessionManager sessionManager;

    private SalonSettingsResponse currentSettings;

    private Call<ApiResponse<SalonSettingsResponse>>
            salonSettingsCall;

    private okhttp3.Call logoCall;

    private boolean isLoading;
    private boolean isRedirectingToLogin;

    private int requestVersion;
    private int logoRequestVersion;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);

        if (!ensureCustomerSession()) {
            return;
        }

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_customer_salon_information
        );

        setupWindowInsets();
        initViews();
        setupListeners();

        loadSalonSettings();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (!isFinishing()
                && !isRedirectingToLogin) {

            ensureCustomerSession();
        }
    }

    @Override
    protected void onDestroy() {

        requestVersion++;
        logoRequestVersion++;

        cancelSalonSettingsRequest();
        cancelLogoRequest();

        super.onDestroy();
    }

    private void setupWindowInsets() {

        View root = findViewById(
                R.id.customerSalonInformationRoot
        );

        final int left = root.getPaddingLeft();
        final int top = root.getPaddingTop();
        final int right = root.getPaddingRight();
        final int bottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (view, windowInsets) -> {

                    Insets insets = windowInsets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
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

        toolbarCustomerSalonInformation = findViewById(
                R.id.toolbarCustomerSalonInformation
        );

        layoutCustomerSalonContent = findViewById(
                R.id.layoutCustomerSalonContent
        );

        layoutCustomerSalonError = findViewById(
                R.id.layoutCustomerSalonError
        );

        layoutCustomerSalonContact = findViewById(
                R.id.layoutCustomerSalonContact
        );

        progressCustomerSalonInformation = findViewById(
                R.id.progressCustomerSalonInformation
        );

        progressCustomerSalonLogo = findViewById(
                R.id.progressCustomerSalonLogo
        );

        imgCustomerSalonLogo = findViewById(
                R.id.imgCustomerSalonLogo
        );

        txtCustomerSalonLogoStatus = findViewById(
                R.id.txtCustomerSalonLogoStatus
        );

        txtCustomerSalonName = findViewById(
                R.id.txtCustomerSalonName
        );

        txtCustomerSalonDescription = findViewById(
                R.id.txtCustomerSalonDescription
        );

        txtCustomerSalonHotline = findViewById(
                R.id.txtCustomerSalonHotline
        );

        txtCustomerSalonEmail = findViewById(
                R.id.txtCustomerSalonEmail
        );

        txtCustomerSalonWebsite = findViewById(
                R.id.txtCustomerSalonWebsite
        );

        txtCustomerSalonFacebook = findViewById(
                R.id.txtCustomerSalonFacebook
        );

        txtCustomerSalonInstagram = findViewById(
                R.id.txtCustomerSalonInstagram
        );

        txtCustomerSalonContactEmpty = findViewById(
                R.id.txtCustomerSalonContactEmpty
        );

        txtCustomerSalonBookingPolicy = findViewById(
                R.id.txtCustomerSalonBookingPolicy
        );

        txtCustomerSalonCancellationPolicy = findViewById(
                R.id.txtCustomerSalonCancellationPolicy
        );

        txtCustomerSalonUpdatedAt = findViewById(
                R.id.txtCustomerSalonUpdatedAt
        );

        txtCustomerSalonError = findViewById(
                R.id.txtCustomerSalonError
        );

        btnCustomerSalonRetry = findViewById(
                R.id.btnCustomerSalonRetry
        );

        resetLogo();
    }

    private void setupListeners() {

        toolbarCustomerSalonInformation
                .setNavigationOnClickListener(
                        v -> finish()
                );

        btnCustomerSalonRetry.setOnClickListener(
                v -> loadSalonSettings()
        );

        txtCustomerSalonHotline.setOnClickListener(
                v -> openHotline()
        );

        txtCustomerSalonEmail.setOnClickListener(
                v -> openSupportEmail()
        );

        txtCustomerSalonWebsite.setOnClickListener(
                v -> {

                    if (canInteract()) {
                        openWebLink(
                                currentSettings.getWebsiteUrl()
                        );
                    }
                }
        );

        txtCustomerSalonFacebook.setOnClickListener(
                v -> {

                    if (canInteract()) {
                        openWebLink(
                                currentSettings.getFacebookUrl()
                        );
                    }
                }
        );

        txtCustomerSalonInstagram.setOnClickListener(
                v -> {

                    if (canInteract()) {
                        openWebLink(
                                currentSettings.getInstagramUrl()
                        );
                    }
                }
        );
    }

    private void loadSalonSettings() {

        if (isLoading || !ensureCustomerSession()) {
            return;
        }

        final int version = ++requestVersion;

        final String userId = sessionManager.getUserId();

        cancelSalonSettingsRequest();

        logoRequestVersion++;

        cancelLogoRequest();

        currentSettings = null;

        showLoading();

        salonSettingsCall =
                SalonSettingsRemoteRepository.getSalonSettings(
                        new SalonSettingsRemoteRepository
                                .SalonSettingsCallback() {

                            @Override
                            public void onSuccess(
                                    @NonNull SalonSettingsResponse settings
                            ) {

                                runOnUiThread(() -> {

                                    if (!isCurrentRequest(
                                            version,
                                            userId
                                    )) {
                                        return;
                                    }

                                    isLoading = false;

                                    currentSettings = settings;

                                    displaySalonSettings(settings);
                                });
                            }

                            @Override
                            public void onError(
                                    @NonNull String message
                            ) {

                                runOnUiThread(() -> {

                                    if (!isCurrentRequest(
                                            version,
                                            userId
                                    )) {
                                        return;
                                    }

                                    showError(message);
                                });
                            }
                        }
                );
    }

    private void showLoading() {

        isLoading = true;

        progressCustomerSalonInformation.setVisibility(
                View.VISIBLE
        );

        layoutCustomerSalonContent.setVisibility(
                View.GONE
        );

        layoutCustomerSalonError.setVisibility(
                View.GONE
        );

        btnCustomerSalonRetry.setEnabled(false);

        resetLogo();
    }

    private void displaySalonSettings(
            @NonNull SalonSettingsResponse settings
    ) {

        progressCustomerSalonInformation.setVisibility(
                View.GONE
        );

        layoutCustomerSalonError.setVisibility(
                View.GONE
        );

        layoutCustomerSalonContent.setVisibility(
                View.VISIBLE
        );

        btnCustomerSalonRetry.setEnabled(true);

        txtCustomerSalonName.setText(
                settings.getSalonName().trim()
        );

        txtCustomerSalonDescription.setText(
                settings.hasDescription()
                        ? settings.getDescription()
                        : "Salon chưa cập nhật thông tin giới thiệu."
        );

        displayContactInformation(settings);

        displayPolicies(settings);

        txtCustomerSalonUpdatedAt.setText(
                formatUpdatedAt(settings.getUpdatedAt())
        );

        loadSalonLogo(settings.getLogoUrl());
    }

    private void displayContactInformation(
            @NonNull SalonSettingsResponse settings
    ) {

        bindContactValue(
                txtCustomerSalonHotline,
                settings.getHotline(),
                isValidHotline(settings.getHotline())
        );

        bindContactValue(
                txtCustomerSalonEmail,
                settings.getSupportEmail(),
                isValidEmail(settings.getSupportEmail())
        );

        bindContactValue(
                txtCustomerSalonWebsite,
                settings.getWebsiteUrl(),
                isValidHttpUrl(settings.getWebsiteUrl())
        );

        bindContactValue(
                txtCustomerSalonFacebook,
                settings.getFacebookUrl(),
                isValidHttpUrl(settings.getFacebookUrl())
        );

        bindContactValue(
                txtCustomerSalonInstagram,
                settings.getInstagramUrl(),
                isValidHttpUrl(settings.getInstagramUrl())
        );

        boolean hasContactInformation =
                settings.hasContactInformation();

        layoutCustomerSalonContact.setVisibility(
                hasContactInformation
                        ? View.VISIBLE
                        : View.GONE
        );

        txtCustomerSalonContactEmpty.setVisibility(
                hasContactInformation
                        ? View.GONE
                        : View.VISIBLE
        );

        txtCustomerSalonContactEmpty.setText(
                "Salon chưa cập nhật thông tin liên hệ."
        );
    }

    private void bindContactValue(
            @NonNull TextView textView,
            @Nullable String value,
            boolean valid
    ) {

        if (isBlank(value)) {

            textView.setText("Chưa cập nhật");

            textView.setEnabled(false);

            textView.setClickable(false);

            textView.setAlpha(0.7f);

            return;
        }

        textView.setText(
                value.trim()
        );

        textView.setEnabled(valid);

        textView.setClickable(valid);

        textView.setAlpha(
                valid ? 1.0f : 0.7f
        );
    }

    private void displayPolicies(
            @NonNull SalonSettingsResponse settings
    ) {

        txtCustomerSalonBookingPolicy.setText(
                settings.hasBookingPolicy()
                        ? settings.getBookingPolicy()
                        : "Salon chưa cập nhật chính sách đặt lịch."
        );

        txtCustomerSalonCancellationPolicy.setText(
                settings.hasCancellationPolicy()
                        ? settings.getCancellationPolicy()
                        : "Salon chưa cập nhật chính sách hủy lịch."
        );
    }

    private void showError(
            @Nullable String message
    ) {

        isLoading = false;

        currentSettings = null;

        logoRequestVersion++;

        cancelLogoRequest();

        progressCustomerSalonInformation.setVisibility(
                View.GONE
        );

        layoutCustomerSalonContent.setVisibility(
                View.GONE
        );

        layoutCustomerSalonError.setVisibility(
                View.VISIBLE
        );

        txtCustomerSalonError.setText(
                isBlank(message)
                        ? "Không thể tải thông tin Salon."
                        : message.trim()
        );

        btnCustomerSalonRetry.setEnabled(true);

        resetLogo();
    }

    private void resetLogo() {

        imgCustomerSalonLogo.setImageTintList(null);

        imgCustomerSalonLogo.setImageResource(
                R.mipmap.ic_launcher
        );

        progressCustomerSalonLogo.setVisibility(
                View.GONE
        );

        txtCustomerSalonLogoStatus.setVisibility(
                View.GONE
        );
    }

    private void loadSalonLogo(
            @Nullable String logoUrl
    ) {

        final int version = ++logoRequestVersion;

        final String userId = sessionManager.getUserId();

        cancelLogoRequest();

        resetLogo();

        if (isBlank(logoUrl)) {

            showLogoStatus(
                    "Salon chưa cập nhật logo."
            );

            return;
        }

        if (!isValidHttpUrl(logoUrl)) {

            showLogoStatus(
                    "Đường dẫn logo không hợp lệ."
            );

            return;
        }

        progressCustomerSalonLogo.setVisibility(
                View.VISIBLE
        );

        try {

            Request request = new Request.Builder()
                    .url(logoUrl.trim())
                    .get()
                    .build();

            logoCall = LOGO_HTTP_CLIENT.newCall(request);

            logoCall.enqueue(
                    new okhttp3.Callback() {

                        @Override
                        public void onFailure(
                                @NonNull okhttp3.Call call,
                                @NonNull IOException exception
                        ) {

                            if (!call.isCanceled()) {

                                handleLogoFailure(
                                        version,
                                        userId
                                );
                            }
                        }

                        @Override
                        public void onResponse(
                                @NonNull okhttp3.Call call,
                                @NonNull okhttp3.Response response
                        ) {

                            Bitmap bitmap;

                            try (okhttp3.Response result = response) {

                                if (call.isCanceled()) {
                                    return;
                                }

                                ResponseBody body = result.body();

                                if (!result.isSuccessful()
                                        || body == null) {

                                    handleLogoFailure(
                                            version,
                                            userId
                                    );

                                    return;
                                }

                                bitmap = decodeLogo(body);

                            } catch (IOException
                                     | RuntimeException exception) {

                                handleLogoFailure(
                                        version,
                                        userId
                                );

                                return;
                            }

                            if (bitmap == null) {

                                handleLogoFailure(
                                        version,
                                        userId
                                );

                                return;
                            }

                            final Bitmap loadedBitmap = bitmap;

                            runOnUiThread(() -> {

                                if (!isCurrentLogoRequest(
                                        version,
                                        userId
                                )) {

                                    loadedBitmap.recycle();

                                    return;
                                }

                                progressCustomerSalonLogo
                                        .setVisibility(View.GONE);

                                imgCustomerSalonLogo
                                        .setImageBitmap(loadedBitmap);

                                txtCustomerSalonLogoStatus
                                        .setVisibility(View.GONE);
                            });
                        }
                    }
            );

        } catch (RuntimeException exception) {

            handleLogoFailure(
                    version,
                    userId
            );
        }
    }

    @Nullable
    private Bitmap decodeLogo(
            @NonNull ResponseBody body
    ) throws IOException {

        long contentLength = body.contentLength();

        if (contentLength > MAX_LOGO_BYTES) {
            return null;
        }

        byte[] imageBytes;

        try (
                InputStream inputStream = body.byteStream();

                ByteArrayOutputStream outputStream =
                        new ByteArrayOutputStream()
        ) {

            byte[] buffer = new byte[8192];

            int bytesRead;

            int totalBytes = 0;

            while ((bytesRead =
                    inputStream.read(buffer)) != -1) {

                totalBytes += bytesRead;

                if (totalBytes > MAX_LOGO_BYTES) {
                    return null;
                }

                outputStream.write(
                        buffer,
                        0,
                        bytesRead
                );
            }

            imageBytes = outputStream.toByteArray();
        }

        if (imageBytes.length == 0) {
            return null;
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
                || bounds.outWidth > MAX_LOGO_DIMENSION
                || bounds.outHeight > MAX_LOGO_DIMENSION) {

            return null;
        }

        int sampleSize = 1;

        while (
                bounds.outWidth / sampleSize > TARGET_LOGO_SIZE
                        || bounds.outHeight / sampleSize
                        > TARGET_LOGO_SIZE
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

    private void handleLogoFailure(
            int version,
            @NonNull String userId
    ) {

        runOnUiThread(() -> {

            if (!isCurrentLogoRequest(
                    version,
                    userId
            )) {
                return;
            }

            resetLogo();

            showLogoStatus(
                    "Không thể tải logo Salon."
            );
        });
    }

    private void showLogoStatus(
            @NonNull String message
    ) {

        progressCustomerSalonLogo.setVisibility(
                View.GONE
        );

        txtCustomerSalonLogoStatus.setText(message);

        txtCustomerSalonLogoStatus.setVisibility(
                View.VISIBLE
        );
    }

    private void openHotline() {

        if (!canInteract()) {
            return;
        }

        String hotline = currentSettings.getHotline();

        if (!isValidHotline(hotline)) {

            showToast(
                    "Số điện thoại hỗ trợ không hợp lệ."
            );

            return;
        }

        String normalizedHotline =
                hotline.replaceAll("[^+0-9]", "");

        Intent intent = new Intent(
                Intent.ACTION_DIAL,
                Uri.fromParts(
                        "tel",
                        normalizedHotline,
                        null
                )
        );

        launchExternalIntent(
                intent,
                "Không tìm thấy ứng dụng gọi điện."
        );
    }

    private void openSupportEmail() {

        if (!canInteract()) {
            return;
        }

        String email = currentSettings.getSupportEmail();

        if (!isValidEmail(email)) {

            showToast(
                    "Địa chỉ email hỗ trợ không hợp lệ."
            );

            return;
        }

        Intent intent = new Intent(
                Intent.ACTION_SENDTO,
                Uri.fromParts(
                        "mailto",
                        email.trim(),
                        null
                )
        );

        launchExternalIntent(
                intent,
                "Không tìm thấy ứng dụng gửi email."
        );
    }

    private void openWebLink(
            @Nullable String url
    ) {

        if (!ensureCustomerSession()) {
            return;
        }

        if (!isValidHttpUrl(url)) {

            showToast(
                    "Đường dẫn không hợp lệ."
            );

            return;
        }

        Intent intent = new Intent(
                Intent.ACTION_VIEW,
                Uri.parse(url.trim())
        );

        intent.addCategory(
                Intent.CATEGORY_BROWSABLE
        );

        launchExternalIntent(
                intent,
                "Không tìm thấy ứng dụng mở đường dẫn."
        );
    }

    private void launchExternalIntent(
            @NonNull Intent intent,
            @NonNull String errorMessage
    ) {

        try {

            startActivity(intent);

        } catch (RuntimeException exception) {

            showToast(errorMessage);
        }
    }

    private boolean isValidHttpUrl(
            @Nullable String value
    ) {

        if (isBlank(value)
                || value.length() > 2048) {

            return false;
        }

        try {

            URI uri = new URI(
                    value.trim()
            );

            String scheme = uri.getScheme();

            if (scheme == null) {
                return false;
            }

            boolean validScheme =
                    "http".equalsIgnoreCase(scheme)
                            || "https".equalsIgnoreCase(scheme);

            return validScheme
                    && !isBlank(uri.getHost())
                    && uri.getRawUserInfo() == null;

        } catch (Exception exception) {

            return false;
        }
    }

    private boolean isValidHotline(
            @Nullable String value
    ) {

        if (isBlank(value)
                || value.length() > 20) {

            return false;
        }

        String hotline = value.trim();

        if (!hotline.matches(
                "^\\+?[0-9][0-9\\s().-]*$"
        )) {

            return false;
        }

        String digits = hotline.replaceAll(
                "[^0-9]",
                ""
        );

        return digits.length() >= 8
                && digits.length() <= 15;
    }

    private boolean isValidEmail(
            @Nullable String value
    ) {

        if (isBlank(value)
                || value.length() > 254) {

            return false;
        }

        return Patterns.EMAIL_ADDRESS
                .matcher(value.trim())
                .matches();
    }

    @NonNull
    private String formatUpdatedAt(
            @Nullable String updatedAt
    ) {

        if (isBlank(updatedAt)) {

            return "Chưa có thời gian cập nhật.";
        }

        String[] patterns = {
                "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
                "yyyy-MM-dd'T'HH:mm:ssXXX"
        };

        String normalizedValue =
                updatedAt.trim();

        for (String pattern : patterns) {

            SimpleDateFormat inputFormat =
                    new SimpleDateFormat(
                            pattern,
                            Locale.US
                    );

            inputFormat.setLenient(false);

            inputFormat.setTimeZone(
                    TimeZone.getTimeZone("UTC")
            );

            ParsePosition position =
                    new ParsePosition(0);

            Date date = inputFormat.parse(
                    normalizedValue,
                    position
            );

            if (date == null
                    || position.getIndex()
                    != normalizedValue.length()) {

                continue;
            }

            SimpleDateFormat displayFormat =
                    new SimpleDateFormat(
                            "HH:mm - dd/MM/yyyy",
                            VIETNAM_LOCALE
                    );

            displayFormat.setTimeZone(
                    VIETNAM_TIME_ZONE
            );

            return "Cập nhật lúc: "
                    + displayFormat.format(date);
        }

        return "Thời gian cập nhật không xác định.";
    }

    private boolean isCurrentRequest(
            int version,
            @NonNull String userId
    ) {

        return !isFinishing()
                && !isDestroyed()
                && !isRedirectingToLogin
                && version == requestVersion
                && sessionManager.isCustomer()
                && sessionManager.hasAuthenticatedSession()
                && userId.equals(sessionManager.getUserId());
    }

    private boolean isCurrentLogoRequest(
            int version,
            @NonNull String userId
    ) {

        return !isFinishing()
                && !isDestroyed()
                && !isRedirectingToLogin
                && version == logoRequestVersion
                && currentSettings != null
                && sessionManager.isCustomer()
                && sessionManager.hasAuthenticatedSession()
                && userId.equals(sessionManager.getUserId());
    }

    private boolean canInteract() {

        return ensureCustomerSession()
                && !isLoading
                && currentSettings != null
                && !isFinishing()
                && !isDestroyed();
    }

    private void cancelSalonSettingsRequest() {

        if (salonSettingsCall != null) {

            salonSettingsCall.cancel();

            salonSettingsCall = null;
        }
    }

    private void cancelLogoRequest() {

        if (logoCall != null) {

            logoCall.cancel();

            logoCall = null;
        }
    }

    private boolean isBlank(
            @Nullable String value
    ) {

        return value == null
                || value.trim().isEmpty();
    }

    private boolean ensureCustomerSession() {

        if (sessionManager.isCustomer()
                && sessionManager.hasAuthenticatedSession()) {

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

        requestVersion++;
        logoRequestVersion++;

        cancelSalonSettingsRequest();
        cancelLogoRequest();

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

    private void showToast(
            @NonNull String message
    ) {

        Toast.makeText(
                this,
                message,
                Toast.LENGTH_SHORT
        ).show();
    }
}