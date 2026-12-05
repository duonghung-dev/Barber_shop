package com.example.barber_shop.data.repository;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.api.SalonSettingsApi;
import com.example.barber_shop.data.remote.client.RetrofitClient;
import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.SalonSettingsResponse;

import org.json.JSONObject;

import java.io.IOException;
import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.regex.Pattern;

import okhttp3.HttpUrl;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public final class AdminSalonSettingsRemoteRepository {

    public static final String FIELD_SALON_NAME = "salonName";
    public static final String FIELD_DESCRIPTION = "description";
    public static final String FIELD_LOGO_URL = "logoUrl";
    public static final String FIELD_WEBSITE_URL = "websiteUrl";
    public static final String FIELD_HOTLINE = "hotline";
    public static final String FIELD_SUPPORT_EMAIL = "supportEmail";
    public static final String FIELD_FACEBOOK_URL = "facebookUrl";
    public static final String FIELD_INSTAGRAM_URL = "instagramUrl";
    public static final String FIELD_BOOKING_POLICY = "bookingPolicy";
    public static final String FIELD_CANCELLATION_POLICY = "cancellationPolicy";

    public static final int MIN_SALON_NAME_LENGTH = 2;
    public static final int MAX_SALON_NAME_LENGTH = 100;
    public static final int MAX_DESCRIPTION_LENGTH = 2000;
    public static final int MAX_URL_LENGTH = 2048;
    public static final int MAX_HOTLINE_LENGTH = 20;
    public static final int MIN_HOTLINE_DIGITS = 8;
    public static final int MAX_HOTLINE_DIGITS = 15;
    public static final int MAX_EMAIL_LENGTH = 254;
    public static final int MAX_POLICY_LENGTH = 5000;

    public static final List<String> ALLOWED_FIELDS =
            Collections.unmodifiableList(
                    Arrays.asList(
                            FIELD_SALON_NAME,
                            FIELD_DESCRIPTION,
                            FIELD_LOGO_URL,
                            FIELD_WEBSITE_URL,
                            FIELD_HOTLINE,
                            FIELD_SUPPORT_EMAIL,
                            FIELD_FACEBOOK_URL,
                            FIELD_INSTAGRAM_URL,
                            FIELD_BOOKING_POLICY,
                            FIELD_CANCELLATION_POLICY
                    )
            );

    private static final Pattern UUID_PATTERN =
            Pattern.compile(
                    "^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-"
                            + "[0-9a-f]{4}-[0-9a-f]{12}$",
                    Pattern.CASE_INSENSITIVE
            );

    private static final Pattern HOTLINE_PATTERN =
            Pattern.compile(
                    "^\\+?[0-9][0-9\\s\\p{Z}\\uFEFF().-]*$"
            );

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile(
                    "^[^\\s\\p{Z}\\uFEFF@]+@"
                            + "[^\\s\\p{Z}\\uFEFF@]+\\."
                            + "[^\\s\\p{Z}\\uFEFF@]+$"
            );

    private static final Pattern WHITESPACE_PATTERN =
            Pattern.compile("[\\s\\p{Z}\\uFEFF]");

    private static final Pattern EDGE_WHITESPACE_PATTERN =
            Pattern.compile(
                    "^[\\s\\p{Z}\\uFEFF]+|[\\s\\p{Z}\\uFEFF]+$"
            );

    private static final Pattern TIMESTAMP_PATTERN =
            Pattern.compile(
                    "^[0-9]{4}-[0-9]{2}-[0-9]{2}T"
                            + "[0-9]{2}:[0-9]{2}:[0-9]{2}"
                            + "\\.[0-9]{3}Z$"
            );

    private static final String SESSION_ERROR =
            "Phiên đăng nhập đã thay đổi hoặc hết hạn. "
                    + "Vui lòng đăng nhập lại.";

    private static final String UNKNOWN_UPDATE_MESSAGE =
            "Chưa xác định được kết quả cập nhật cấu hình Salon. "
                    + "Vui lòng tải lại dữ liệu trước khi thử lại.";

    private AdminSalonSettingsRemoteRepository() {
    }

    public interface ResultCallback<T> {

        void onSuccess(@NonNull T data);

        void onError(@NonNull String message);

        default void onUnknownResult(
                @NonNull String message
        ) {
            onError(message);
        }
    }

    public interface MutationCallback<T>
            extends ResultCallback<T> {

        @Override
        void onUnknownResult(
                @NonNull String message
        );
    }

    private static final class RequestSession {

        private final Context context;

        private final SessionManager sessionManager;

        private final SessionManager.SessionSnapshot snapshot;

        private RequestSession(
                @NonNull Context context
        ) {
            this.context = context.getApplicationContext();

            sessionManager =
                    new SessionManager(this.context);

            snapshot =
                    sessionManager.getSessionSnapshot();
        }

        private boolean isCurrent() {

            return snapshot != null
                    && snapshot.isAuthenticated()
                    && SessionManager.ROLE_ADMIN.equals(
                    snapshot.getUserRole()
            )
                    && isValidUuid(snapshot.getUserId())
                    && sessionManager.isAdmin()
                    && sessionManager.hasAuthenticatedSession()
                    && sessionManager.isCurrentSession(snapshot);
        }
    }

    public static void getSalonSettings(
            @NonNull Context context,
            @NonNull ResultCallback<SalonSettingsResponse> callback
    ) {
        RequestSession session =
                new RequestSession(context);

        if (!session.isCurrent()) {

            callback.onError(
                    "Bạn cần đăng nhập bằng tài khoản ADMIN."
            );

            return;
        }

        Call<ApiResponse<SalonSettingsResponse>> call;

        try {

            SalonSettingsApi api =
                    RetrofitClient
                            .getInstance()
                            .create(SalonSettingsApi.class);

            call = api.getSalonSettings();

            call.request();

        } catch (RuntimeException exception) {

            callback.onError(
                    "Không thể khởi tạo yêu cầu lấy cấu hình Salon."
            );

            return;
        }

        execute(
                session,
                call,
                null,
                null,
                false,
                callback
        );
    }

    public static void updateSalonSettings(
            @NonNull Context context,
            @NonNull SalonSettingsResponse currentSettings,
            @NonNull Map<String, String> request,
            @NonNull MutationCallback<SalonSettingsResponse> callback
    ) {
        RequestSession session =
                new RequestSession(context);

        if (!session.isCurrent()) {

            callback.onError(SESSION_ERROR);

            return;
        }

        if (!isValidSalonSettings(currentSettings)) {

            callback.onError(
                    "Cấu hình Salon hiện tại không hợp lệ. "
                            + "Vui lòng tải lại dữ liệu."
            );

            return;
        }

        String validationError =
                validateSettingsRequest(request);

        if (validationError != null) {

            callback.onError(validationError);

            return;
        }

        Map<String, String> normalizedRequest =
                createUpdateRequest(
                        currentSettings,
                        request
                );

        if (normalizedRequest.isEmpty()) {

            callback.onError(
                    "Không có thông tin nào cần cập nhật."
            );

            return;
        }

        Call<ApiResponse<SalonSettingsResponse>> call;

        try {

            SalonSettingsApi api =
                    RetrofitClient
                            .getAuthenticatedInstance(
                                    session.context
                            )
                            .create(SalonSettingsApi.class);

            call = api.updateSalonSettings(
                    normalizedRequest
            );

            call.request();

        } catch (RuntimeException exception) {

            callback.onError(
                    "Không thể khởi tạo yêu cầu cập nhật Salon."
            );

            return;
        }

        execute(
                session,
                call,
                currentSettings.getId(),
                normalizedRequest,
                true,
                callback
        );
    }

    private static void execute(
            @NonNull RequestSession session,
            @NonNull Call<ApiResponse<SalonSettingsResponse>> call,
            @Nullable String expectedSettingsId,
            @Nullable Map<String, String> expectedChanges,
            boolean mutation,
            @NonNull ResultCallback<SalonSettingsResponse> callback
    ) {
        if (!session.isCurrent()) {

            call.cancel();

            callback.onError(SESSION_ERROR);

            return;
        }

        call.enqueue(
                new Callback<ApiResponse<SalonSettingsResponse>>() {

                    @Override
                    public void onResponse(
                            @NonNull Call<ApiResponse<SalonSettingsResponse>> call,
                            @NonNull Response<ApiResponse<SalonSettingsResponse>> response
                    ) {
                        if (!session.isCurrent()) {

                            closeErrorBody(response);

                            reportFailure(
                                    mutation,
                                    SESSION_ERROR,
                                    callback
                            );

                            return;
                        }

                        if (call.isCanceled()) {

                            closeErrorBody(response);

                            reportFailure(
                                    mutation,
                                    "Yêu cầu đã bị hủy.",
                                    callback
                            );

                            return;
                        }

                        if (!response.isSuccessful()) {

                            String message =
                                    getHttpErrorMessage(response);

                            if (mutation
                                    && !isDefiniteHttpRejection(
                                    response.code()
                            )) {

                                reportFailure(
                                        true,
                                        message,
                                        callback
                                );

                            } else {

                                callback.onError(message);
                            }

                            return;
                        }

                        ApiResponse<SalonSettingsResponse> body =
                                response.body();

                        if (body == null) {

                            reportFailure(
                                    mutation,
                                    "Backend không trả về dữ liệu.",
                                    callback
                            );

                            return;
                        }

                        if (!body.isSuccess()) {

                            reportFailure(
                                    mutation,
                                    displayMessage(
                                            body.getMessage(),
                                            "Không thể thực hiện yêu cầu."
                                    ),
                                    callback
                            );

                            return;
                        }

                        SalonSettingsResponse settings =
                                body.getData();

                        if (!isValidSalonSettings(settings)) {

                            reportFailure(
                                    mutation,
                                    "Dữ liệu cấu hình Salon không hợp lệ.",
                                    callback
                            );

                            return;
                        }

                        if (mutation) {

                            if (!sameId(
                                    expectedSettingsId,
                                    settings.getId()
                            )) {

                                reportFailure(
                                        true,
                                        "UUID cấu hình Salon không khớp.",
                                        callback
                                );

                                return;
                            }

                            if (!sameId(
                                    session.snapshot.getUserId(),
                                    settings.getUpdatedByUserId()
                            )) {

                                reportFailure(
                                        true,
                                        "Người cập nhật Salon "
                                                + "không khớp tài khoản ADMIN.",
                                        callback
                                );

                                return;
                            }

                            if (expectedChanges == null
                                    || !matchesUpdatedFields(
                                    settings,
                                    expectedChanges
                            )) {

                                reportFailure(
                                        true,
                                        "Dữ liệu trả về không khớp "
                                                + "nội dung cập nhật.",
                                        callback
                                );

                                return;
                            }
                        }

                        if (!session.isCurrent()) {

                            reportFailure(
                                    mutation,
                                    SESSION_ERROR,
                                    callback
                            );

                            return;
                        }

                        callback.onSuccess(settings);
                    }

                    @Override
                    public void onFailure(
                            @NonNull Call<ApiResponse<SalonSettingsResponse>> call,
                            @NonNull Throwable throwable
                    ) {
                        if (!session.isCurrent()) {

                            reportFailure(
                                    mutation,
                                    SESSION_ERROR,
                                    callback
                            );

                            return;
                        }

                        if (call.isCanceled()) {

                            reportFailure(
                                    mutation,
                                    "Yêu cầu đã bị hủy.",
                                    callback
                            );

                            return;
                        }

                        reportFailure(
                                mutation,
                                getFailureMessage(throwable),
                                callback
                        );
                    }
                }
        );
    }

    @NonNull
    public static Map<String, String> createUpdateRequest(
            @NonNull SalonSettingsResponse currentSettings,
            @NonNull Map<String, String> inputValues
    ) {
        Map<String, String> changes =
                new LinkedHashMap<>();

        for (Map.Entry<String, String> entry
                : inputValues.entrySet()) {

            String field = entry.getKey();

            String inputValue = entry.getValue();

            if (!ALLOWED_FIELDS.contains(field)) {

                changes.put(field, inputValue);

                continue;
            }

            if (containsNullCharacter(inputValue)) {

                changes.put(field, inputValue);

                continue;
            }

            if (FIELD_SALON_NAME.equals(field)
                    && inputValue == null) {

                changes.put(field, null);

                continue;
            }

            String oldValue =
                    normalizeFieldValue(
                            field,
                            getFieldValue(currentSettings, field)
                    );

            String newValue =
                    normalizeFieldValue(
                            field,
                            inputValue
                    );

            if (!oldValue.equals(newValue)) {

                changes.put(field, newValue);
            }
        }

        return changes;
    }

    @Nullable
    public static String validateSettingsRequest(
            @Nullable Map<String, String> request
    ) {
        if (request == null || request.isEmpty()) {

            return "Không có thông tin nào cần cập nhật.";
        }

        for (Map.Entry<String, String> entry
                : request.entrySet()) {

            String error =
                    validateField(
                            entry.getKey(),
                            entry.getValue()
                    );

            if (error != null) {

                return error;
            }
        }

        return null;
    }

    @Nullable
    public static String validateField(
            @Nullable String field,
            @Nullable String value
    ) {
        if (!ALLOWED_FIELDS.contains(field)) {

            return "Thuộc tính cấu hình không được hỗ trợ.";
        }

        String label = getFieldLabel(field);

        if (containsNullCharacter(value)) {

            return label + " chứa ký tự không hợp lệ.";
        }

        String normalized =
                normalizeValue(value);

        switch (field) {

            case FIELD_SALON_NAME:

                if (normalized.length() < MIN_SALON_NAME_LENGTH
                        || normalized.length() > MAX_SALON_NAME_LENGTH) {

                    return "Tên Salon phải từ 2 đến 100 ký tự.";
                }

                break;

            case FIELD_DESCRIPTION:

                if (normalized.length() > MAX_DESCRIPTION_LENGTH) {

                    return "Mô tả Salon không được vượt quá "
                            + MAX_DESCRIPTION_LENGTH
                            + " ký tự.";
                }

                break;

            case FIELD_LOGO_URL:
            case FIELD_WEBSITE_URL:
            case FIELD_FACEBOOK_URL:
            case FIELD_INSTAGRAM_URL:

                if (!isValidUrl(value)) {

                    return label
                            + " phải là URL HTTP hoặc HTTPS hợp lệ, "
                            + "tối đa 2.048 ký tự.";
                }

                break;

            case FIELD_HOTLINE:

                if (!isValidHotline(value)) {

                    return "Hotline phải chứa từ 8 đến 15 chữ số "
                            + "và không vượt quá 20 ký tự.";
                }

                break;

            case FIELD_SUPPORT_EMAIL:

                if (!isValidSupportEmail(value)) {

                    return "Email hỗ trợ không hợp lệ "
                            + "hoặc vượt quá 254 ký tự.";
                }

                break;

            case FIELD_BOOKING_POLICY:
            case FIELD_CANCELLATION_POLICY:

                if (normalized.length() > MAX_POLICY_LENGTH) {

                    return label
                            + " không được vượt quá "
                            + MAX_POLICY_LENGTH
                            + " ký tự.";
                }

                break;

            default:

                return "Thuộc tính cấu hình không hợp lệ.";
        }

        return null;
    }

    public static boolean isValidUrl(
            @Nullable String value
    ) {
        if (containsNullCharacter(value)) {

            return false;
        }

        String normalized =
                normalizeValue(value);

        if (normalized.isEmpty()) {

            return true;
        }

        if (normalized.length() > MAX_URL_LENGTH
                || WHITESPACE_PATTERN.matcher(
                normalized
        ).find()) {

            return false;
        }

        String lowercase =
                normalized.toLowerCase(Locale.ROOT);

        if (!lowercase.startsWith("http://")
                && !lowercase.startsWith("https://")) {

            return false;
        }

        try {

            HttpUrl url =
                    HttpUrl.parse(normalized);

            return url != null
                    && !url.host().isEmpty()
                    && url.username().isEmpty()
                    && url.password().isEmpty()
                    && (url.scheme().equals("http")
                    || url.scheme().equals("https"));

        } catch (RuntimeException exception) {

            return false;
        }
    }

    public static boolean isValidHotline(
            @Nullable String value
    ) {
        if (containsNullCharacter(value)) {

            return false;
        }

        String normalized =
                normalizeValue(value);

        if (normalized.isEmpty()) {

            return true;
        }

        if (normalized.length() > MAX_HOTLINE_LENGTH
                || !HOTLINE_PATTERN.matcher(
                normalized
        ).matches()) {

            return false;
        }

        String digits =
                normalized.replaceAll("[^0-9]", "");

        return digits.length() >= MIN_HOTLINE_DIGITS
                && digits.length() <= MAX_HOTLINE_DIGITS;
    }

    public static boolean isValidSupportEmail(
            @Nullable String value
    ) {
        if (containsNullCharacter(value)) {

            return false;
        }

        String normalized =
                normalizeValue(value);

        if (normalized.isEmpty()) {

            return true;
        }

        return normalized.length() <= MAX_EMAIL_LENGTH
                && EMAIL_PATTERN.matcher(
                normalized
        ).matches();
    }

    public static boolean hasConflictingChanges(
            @NonNull SalonSettingsResponse originalSettings,
            @NonNull SalonSettingsResponse latestSettings,
            @NonNull Map<String, String> requestedChanges
    ) {
        if (!isValidSalonSettings(originalSettings)
                || !isValidSalonSettings(latestSettings)
                || !sameId(
                originalSettings.getId(),
                latestSettings.getId()
        )) {

            return true;
        }

        for (Map.Entry<String, String> entry
                : requestedChanges.entrySet()) {

            String field = entry.getKey();

            if (!ALLOWED_FIELDS.contains(field)) {

                return true;
            }

            String originalValue =
                    normalizeFieldValue(
                            field,
                            getFieldValue(originalSettings, field)
                    );

            String latestValue =
                    normalizeFieldValue(
                            field,
                            getFieldValue(latestSettings, field)
                    );

            String requestedValue =
                    normalizeFieldValue(
                            field,
                            entry.getValue()
                    );

            if (!originalValue.equals(latestValue)
                    && !requestedValue.equals(latestValue)) {

                return true;
            }
        }

        return false;
    }

    private static boolean matchesUpdatedFields(
            @NonNull SalonSettingsResponse settings,
            @NonNull Map<String, String> request
    ) {
        for (Map.Entry<String, String> entry
                : request.entrySet()) {

            String field = entry.getKey();

            if (!ALLOWED_FIELDS.contains(field)) {

                return false;
            }

            String expected =
                    normalizeFieldValue(
                            field,
                            entry.getValue()
                    );

            String actual =
                    normalizeFieldValue(
                            field,
                            getFieldValue(settings, field)
                    );

            if (!expected.equals(actual)) {

                return false;
            }
        }

        return true;
    }

    @NonNull
    public static String getFieldValue(
            @NonNull SalonSettingsResponse settings,
            @NonNull String field
    ) {
        switch (field) {

            case FIELD_SALON_NAME:

                return normalizeValue(settings.getSalonName());

            case FIELD_DESCRIPTION:

                return normalizeValue(settings.getDescription());

            case FIELD_LOGO_URL:

                return normalizeValue(settings.getLogoUrl());

            case FIELD_WEBSITE_URL:

                return normalizeValue(settings.getWebsiteUrl());

            case FIELD_HOTLINE:

                return normalizeValue(settings.getHotline());

            case FIELD_SUPPORT_EMAIL:

                return normalizeValue(settings.getSupportEmail());

            case FIELD_FACEBOOK_URL:

                return normalizeValue(settings.getFacebookUrl());

            case FIELD_INSTAGRAM_URL:

                return normalizeValue(settings.getInstagramUrl());

            case FIELD_BOOKING_POLICY:

                return normalizeValue(settings.getBookingPolicy());

            case FIELD_CANCELLATION_POLICY:

                return normalizeValue(settings.getCancellationPolicy());

            default:

                throw new IllegalArgumentException(
                        "Thuộc tính cấu hình không được hỗ trợ."
                );
        }
    }

    @NonNull
    public static String getFieldLabel(
            @Nullable String field
    ) {
        if (field == null) {

            return "Thuộc tính";
        }

        switch (field) {

            case FIELD_SALON_NAME:

                return "Tên Salon";

            case FIELD_DESCRIPTION:

                return "Mô tả Salon";

            case FIELD_LOGO_URL:

                return "URL Logo";

            case FIELD_WEBSITE_URL:

                return "Website";

            case FIELD_HOTLINE:

                return "Hotline";

            case FIELD_SUPPORT_EMAIL:

                return "Email hỗ trợ";

            case FIELD_FACEBOOK_URL:

                return "Facebook";

            case FIELD_INSTAGRAM_URL:

                return "Instagram";

            case FIELD_BOOKING_POLICY:

                return "Chính sách đặt lịch";

            case FIELD_CANCELLATION_POLICY:

                return "Chính sách hủy lịch";

            default:

                return "Thuộc tính";
        }
    }

    public static boolean isValidSalonSettings(
            @Nullable SalonSettingsResponse settings
    ) {
        return settings != null
                && settings.isValid()
                && isValidUuid(settings.getId())
                && !normalizeValue(
                settings.getSalonName()
        ).isEmpty()
                && isValidTimestamp(
                settings.getUpdatedAt()
        )
                && (settings.getUpdatedByUserId() == null
                || isValidUuid(
                settings.getUpdatedByUserId()
        ));
    }

    public static boolean isValidUuid(
            @Nullable String value
    ) {
        return value != null
                && UUID_PATTERN.matcher(value).matches();
    }

    public static boolean sameId(
            @Nullable String first,
            @Nullable String second
    ) {
        return isValidUuid(first)
                && isValidUuid(second)
                && first.equalsIgnoreCase(second);
    }

    @Nullable
    public static Long parseTimestamp(
            @Nullable String value
    ) {
        if (value == null
                || !TIMESTAMP_PATTERN.matcher(value).matches()) {

            return null;
        }

        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
                        Locale.US
                );

        formatter.setLenient(false);

        formatter.setTimeZone(
                TimeZone.getTimeZone("UTC")
        );

        ParsePosition position =
                new ParsePosition(0);

        java.util.Date date =
                formatter.parse(value, position);

        if (date == null
                || position.getIndex() != value.length()) {

            return null;
        }

        return date.getTime();
    }

    public static boolean isValidTimestamp(
            @Nullable String value
    ) {
        return parseTimestamp(value) != null;
    }

    private static boolean isDefiniteHttpRejection(
            int statusCode
    ) {
        return statusCode == 400
                || statusCode == 401
                || statusCode == 403
                || statusCode == 404
                || statusCode == 405
                || statusCode == 409
                || statusCode == 422;
    }

    private static void reportFailure(
            boolean mutation,
            @NonNull String message,
            @NonNull ResultCallback<SalonSettingsResponse> callback
    ) {
        if (mutation) {

            callback.onUnknownResult(
                    message
                            + "\n\n"
                            + UNKNOWN_UPDATE_MESSAGE
            );

        } else {

            callback.onError(message);
        }
    }

    @NonNull
    private static String getHttpErrorMessage(
            @NonNull Response<?> response
    ) {
        int statusCode = response.code();

        String backendMessage =
                readBackendErrorMessage(response);

        switch (statusCode) {

            case 400:
            case 422:

                return displayMessage(
                        backendMessage,
                        "Thông tin cấu hình Salon không hợp lệ."
                );

            case 401:

                return "Phiên đăng nhập không còn hợp lệ. "
                        + "Vui lòng đăng nhập lại.";

            case 403:

                return "Tài khoản không có quyền "
                        + "cập nhật cấu hình Salon.";

            case 404:

                return "Không tìm thấy cấu hình Salon.";

            case 405:

                return "Backend không hỗ trợ "
                        + "phương thức yêu cầu này.";

            case 409:

                return "Tài khoản cập nhật không còn khả dụng "
                        + "hoặc dữ liệu đã thay đổi. "
                        + "Vui lòng tải lại.";

            case 429:

                return "Bạn đã gửi quá nhiều yêu cầu. "
                        + "Vui lòng thử lại sau.";

            default:

                if (statusCode >= 500) {

                    return "Máy chủ đang gặp sự cố "
                            + "(HTTP "
                            + statusCode
                            + ").";
                }

                return displayMessage(
                        backendMessage,
                        "Không thể thực hiện yêu cầu "
                                + "(HTTP "
                                + statusCode
                                + ")."
                );
        }
    }

    @NonNull
    private static String getFailureMessage(
            @NonNull Throwable throwable
    ) {
        if (throwable instanceof
                RetrofitClient.SessionRequestException) {

            RetrofitClient.SessionRequestException exception =
                    (RetrofitClient.SessionRequestException) throwable;

            switch (exception.getReason()) {

                case SESSION_CHANGED:

                    return SESSION_ERROR;

                case REFRESH_NETWORK_ERROR:

                    return "Không thể kết nối Backend "
                            + "để làm mới phiên đăng nhập.";

                case REFRESH_RATE_LIMITED:

                    return "Bạn đã gửi quá nhiều yêu cầu "
                            + "làm mới phiên đăng nhập.";

                case REFRESH_SERVER_ERROR:

                    return "Máy chủ gặp lỗi "
                            + "khi làm mới phiên đăng nhập.";

                case REFRESH_INVALID_RESPONSE:

                    return "Thông tin làm mới phiên "
                            + "đăng nhập không hợp lệ.";

                case REFRESH_STORAGE_ERROR:

                    return "Không thể lưu thông tin "
                            + "phiên đăng nhập mới.";

                default:

                    return "Không thể làm mới phiên đăng nhập.";
            }
        }

        if (throwable instanceof IOException) {

            return "Không thể kết nối đến Backend. "
                    + "Vui lòng kiểm tra mạng và máy chủ.";
        }

        return "Đã xảy ra lỗi khi xử lý "
                + "dữ liệu cấu hình Salon.";
    }

    @Nullable
    private static String readBackendErrorMessage(
            @NonNull Response<?> response
    ) {
        ResponseBody errorBody =
                response.errorBody();

        if (errorBody == null) {

            return null;
        }

        try (ResponseBody body = errorBody) {

            JSONObject json =
                    new JSONObject(body.string());

            String message =
                    normalizeValue(
                            json.optString("message", "")
                    );

            return message.isEmpty()
                    ? null
                    : message;

        } catch (Exception exception) {

            return null;
        }
    }

    private static void closeErrorBody(
            @NonNull Response<?> response
    ) {
        ResponseBody body =
                response.errorBody();

        if (body != null) {

            body.close();
        }
    }

    @NonNull
    private static String displayMessage(
            @Nullable String message,
            @NonNull String fallback
    ) {
        String normalized =
                normalizeValue(message);

        if (normalized.isEmpty()) {

            return fallback;
        }

        switch (normalized) {

            case "Salon settings not found":

                return "Không tìm thấy cấu hình Salon.";

            case "At least one setting field is required":

                return "Cần có ít nhất một thông tin cập nhật.";

            case "Salon name must contain between 2 and 100 characters":

                return "Tên Salon phải từ 2 đến 100 ký tự.";

            case "Invalid hotline format":

                return "Định dạng hotline không hợp lệ.";

            case "Hotline must contain between 8 and 15 digits":

                return "Hotline phải chứa từ 8 đến 15 chữ số.";

            case "Invalid support email format":

                return "Email hỗ trợ không hợp lệ.";

            case "Authentication is required":

                return "Vui lòng đăng nhập để tiếp tục.";

            case "User account not found":

                return "Không tìm thấy tài khoản.";

            case "User account is inactive":

                return "Tài khoản đã ngừng hoạt động.";

            case "Admin access is required":

                return "Chức năng yêu cầu quyền ADMIN.";

            case "Updating user is no longer available":

                return "Tài khoản cập nhật không còn khả dụng.";

            default:

                return normalized;
        }
    }

    private static boolean containsNullCharacter(
            @Nullable String value
    ) {
        return value != null
                && value.indexOf('\0') >= 0;
    }

    @NonNull
    private static String normalizeFieldValue(
            @NonNull String field,
            @Nullable String value
    ) {
        String normalized =
                normalizeValue(value);

        if (FIELD_SUPPORT_EMAIL.equals(field)) {

            return normalized.toLowerCase(Locale.ROOT);
        }

        return normalized;
    }

    @NonNull
    private static String normalizeValue(
            @Nullable String value
    ) {
        if (value == null) {

            return "";
        }

        return EDGE_WHITESPACE_PATTERN
                .matcher(value)
                .replaceAll("");
    }
}