
package com.example.barber_shop.data.repository;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.api.ServiceApi;
import com.example.barber_shop.data.remote.client.RetrofitClient;
import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.ServiceResponse;
import com.google.gson.JsonParseException;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import okhttp3.HttpUrl;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public final class AdminServiceRemoteRepository {

    public static final String STATUS_ALL = "ALL";
    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_INACTIVE = "INACTIVE";

    private static final int MIN_NAME_LENGTH = 2;
    private static final int MAX_NAME_LENGTH = 120;
    private static final int MAX_DESCRIPTION_LENGTH = 1000;
    private static final int MAX_IMAGE_URL_LENGTH = 2048;
    private static final int MAX_SEARCH_LENGTH = 100;
    private static final int MIN_DURATION = 1;
    private static final int MAX_DURATION = 480;
    private static final long MIN_PRICE = 0L;
    private static final long MAX_PRICE = 1000000000L;

    private static final Pattern UUID_PATTERN =
            Pattern.compile(
                    "^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$",
                    Pattern.CASE_INSENSITIVE
            );

    public interface ResultCallback<T> {

        void onSuccess(@NonNull T data);

        void onError(@NonNull String message);
    }

    private interface RequestFactory<T> {

        Call<ApiResponse<T>> create(ServiceApi api);
    }

    private interface ResultValidator<T> {

        boolean isValid(T data);
    }

    private AdminServiceRemoteRepository() {
    }

    public static void getServices(
            @NonNull Context context,
            @Nullable String search,
            @Nullable String status,
            @NonNull ResultCallback<List<ServiceResponse>> callback
    ) {
        String normalizedSearch =
                normalizeOptional(search);

        String normalizedStatus =
                normalizeOptional(status);

        if (normalizedSearch != null
                && normalizedSearch.length() > MAX_SEARCH_LENGTH) {

            callback.onError(
                    "Từ khóa tìm kiếm không được vượt quá 100 ký tự."
            );

            return;
        }

        if (normalizedStatus != null
                && !STATUS_ALL.equals(normalizedStatus)
                && !isValidStatus(normalizedStatus)) {

            callback.onError(
                    "Trạng thái lọc dịch vụ không hợp lệ."
            );

            return;
        }

        String statusFilter =
                STATUS_ALL.equals(normalizedStatus)
                        ? null
                        : normalizedStatus;

        execute(
                context,
                api -> api.getAdminServices(
                        normalizedSearch,
                        statusFilter
                ),
                services -> isValidServiceList(
                        services,
                        statusFilter
                ),
                callback
        );
    }

    public static void getAllServices(
            @NonNull Context context,
            @NonNull ResultCallback<List<ServiceResponse>> callback
    ) {
        getServices(
                context,
                null,
                STATUS_ALL,
                callback
        );
    }

    public static void getActiveServices(
            @NonNull Context context,
            @NonNull ResultCallback<List<ServiceResponse>> callback
    ) {
        getServices(
                context,
                null,
                STATUS_ACTIVE,
                callback
        );
    }

    public static void getServiceById(
            @NonNull Context context,
            @NonNull String serviceId,
            @NonNull ResultCallback<ServiceResponse> callback
    ) {
        String normalizedId =
                normalizeOptional(serviceId);

        if (!isValidUuid(normalizedId)) {

            callback.onError(
                    "ID dịch vụ không hợp lệ."
            );

            return;
        }

        execute(
                context,
                api -> api.getAdminServiceById(
                        normalizedId
                ),
                service -> isValidService(service)
                        && normalizedId.equalsIgnoreCase(
                        service.getId()
                ),
                callback
        );
    }

    public static void createService(
            @NonNull Context context,
            @NonNull String name,
            @Nullable String description,
            int durationMinutes,
            long price,
            @Nullable String imageUrl,
            @NonNull ResultCallback<ServiceResponse> callback
    ) {
        String normalizedName =
                safeText(name);

        String normalizedDescription =
                safeText(description);

        String normalizedImageUrl =
                safeText(imageUrl);

        if (!isValidName(normalizedName)) {

            callback.onError(
                    "Tên dịch vụ phải từ 2 đến 120 ký tự."
            );

            return;
        }

        if (!isValidDescription(normalizedDescription)) {

            callback.onError(
                    "Mô tả dịch vụ không được vượt quá "
                            + "1000 ký tự và phải hợp lệ."
            );

            return;
        }

        if (!isValidDuration(durationMinutes)) {

            callback.onError(
                    "Thời lượng dịch vụ phải từ 1 đến 480 phút."
            );

            return;
        }

        if (!isValidPrice(price)) {

            callback.onError(
                    "Giá dịch vụ phải từ 0 đến "
                            + "1.000.000.000 VNĐ."
            );

            return;
        }

        if (!isValidImageUrl(normalizedImageUrl)) {

            callback.onError(
                    "URL hình ảnh phải là HTTP hoặc HTTPS "
                            + "và không vượt quá 2048 ký tự."
            );

            return;
        }

        Map<String, Object> request =
                new HashMap<>();

        request.put(
                "name",
                normalizedName
        );

        request.put(
                "description",
                normalizedDescription
        );

        request.put(
                "durationMinutes",
                durationMinutes
        );

        request.put(
                "price",
                price
        );

        request.put(
                "imageUrl",
                normalizedImageUrl
        );

        execute(
                context,
                api -> api.createAdminService(
                        request
                ),
                AdminServiceRemoteRepository::isValidService,
                callback
        );
    }

    public static void updateService(
            @NonNull Context context,
            @NonNull String serviceId,
            @Nullable String name,
            @Nullable String description,
            @Nullable Integer durationMinutes,
            @Nullable Long price,
            @Nullable String imageUrl,
            @NonNull ResultCallback<ServiceResponse> callback
    ) {
        String normalizedId =
                normalizeOptional(serviceId);

        if (!isValidUuid(normalizedId)) {

            callback.onError(
                    "ID dịch vụ không hợp lệ."
            );

            return;
        }

        Map<String, Object> request =
                new HashMap<>();

        if (name != null) {

            String normalizedName =
                    name.trim();

            if (!isValidName(normalizedName)) {

                callback.onError(
                        "Tên dịch vụ phải từ 2 đến 120 ký tự."
                );

                return;
            }

            request.put(
                    "name",
                    normalizedName
            );
        }

        if (description != null) {

            String normalizedDescription =
                    description.trim();

            if (!isValidDescription(
                    normalizedDescription
            )) {

                callback.onError(
                        "Mô tả dịch vụ không được vượt quá "
                                + "1000 ký tự và phải hợp lệ."
                );

                return;
            }

            request.put(
                    "description",
                    normalizedDescription
            );
        }

        if (durationMinutes != null) {

            if (!isValidDuration(durationMinutes)) {

                callback.onError(
                        "Thời lượng dịch vụ phải từ "
                                + "1 đến 480 phút."
                );

                return;
            }

            request.put(
                    "durationMinutes",
                    durationMinutes
            );
        }

        if (price != null) {

            if (!isValidPrice(price)) {

                callback.onError(
                        "Giá dịch vụ phải từ 0 đến "
                                + "1.000.000.000 VNĐ."
                );

                return;
            }

            request.put(
                    "price",
                    price
            );
        }

        if (imageUrl != null) {

            String normalizedImageUrl =
                    imageUrl.trim();

            if (!isValidImageUrl(
                    normalizedImageUrl
            )) {

                callback.onError(
                        "URL hình ảnh phải là HTTP hoặc HTTPS "
                                + "và không vượt quá 2048 ký tự."
                );

                return;
            }

            request.put(
                    "imageUrl",
                    normalizedImageUrl
            );
        }

        if (request.isEmpty()) {

            callback.onError(
                    "Không có thông tin dịch vụ cần cập nhật."
            );

            return;
        }

        execute(
                context,
                api -> api.updateAdminService(
                        normalizedId,
                        request
                ),
                service -> isValidService(service)
                        && normalizedId.equalsIgnoreCase(
                        service.getId()
                ),
                callback
        );
    }

    public static void updateServiceStatus(
            @NonNull Context context,
            @NonNull String serviceId,
            @NonNull String status,
            @NonNull ResultCallback<ServiceResponse> callback
    ) {
        String normalizedId =
                normalizeOptional(serviceId);

        String normalizedStatus =
                normalizeOptional(status);

        if (!isValidUuid(normalizedId)) {

            callback.onError(
                    "ID dịch vụ không hợp lệ."
            );

            return;
        }

        if (!isValidStatus(normalizedStatus)) {

            callback.onError(
                    "Trạng thái dịch vụ phải là "
                            + "ACTIVE hoặc INACTIVE."
            );

            return;
        }

        Map<String, String> request =
                new HashMap<>();

        request.put(
                "status",
                normalizedStatus
        );

        execute(
                context,
                api -> api.updateAdminServiceStatus(
                        normalizedId,
                        request
                ),
                service -> isValidService(service)
                        && normalizedId.equalsIgnoreCase(
                        service.getId()
                )
                        && normalizedStatus.equals(
                        service.getStatus()
                ),
                callback
        );
    }

    private static <T> void execute(
            @NonNull Context context,
            @NonNull RequestFactory<T> requestFactory,
            @NonNull ResultValidator<T> validator,
            @NonNull ResultCallback<T> callback
    ) {
        Context appContext =
                context.getApplicationContext();

        SessionManager sessionManager =
                new SessionManager(appContext);

        SessionManager.SessionSnapshot snapshot =
                sessionManager.getSessionSnapshot();

        String sessionError =
                getSessionError(snapshot);

        if (sessionError != null) {

            callback.onError(sessionError);

            return;
        }

        Call<ApiResponse<T>> request;

        try {

            ServiceApi serviceApi =
                    RetrofitClient
                            .getAuthenticatedInstance(
                                    appContext
                            )
                            .create(ServiceApi.class);

            request =
                    requestFactory.create(serviceApi);

            request.request();

        } catch (RuntimeException exception) {

            callback.onError(
                    "Không thể khởi tạo yêu cầu quản lý dịch vụ."
            );

            return;
        }

        if (!sessionManager.isCurrentSession(snapshot)) {

            request.cancel();

            callback.onError(
                    "Phiên đăng nhập đã thay đổi."
            );

            return;
        }

        try {

            request.enqueue(
                    new Callback<ApiResponse<T>>() {

                        @Override
                        public void onResponse(
                                @NonNull Call<ApiResponse<T>> call,
                                @NonNull Response<ApiResponse<T>> response
                        ) {
                            if (!sessionManager
                                    .isCurrentSession(snapshot)) {

                                closeErrorBody(response);

                                callback.onError(
                                        "Phiên đăng nhập đã thay đổi "
                                                + "hoặc hết hạn."
                                );

                                return;
                            }

                            if (!response.isSuccessful()) {

                                callback.onError(
                                        getHttpError(response)
                                );

                                return;
                            }

                            ApiResponse<T> body =
                                    response.body();

                            if (body == null) {

                                callback.onError(
                                        "Backend không trả về dữ liệu."
                                );

                                return;
                            }

                            if (!body.isSuccess()) {

                                String message =
                                        normalizeOptional(
                                                body.getMessage()
                                        );

                                callback.onError(
                                        message == null
                                                ? "Không thể thực hiện "
                                                  + "yêu cầu quản lý dịch vụ."
                                                : translateBackendMessage(
                                                message
                                        )
                                );

                                return;
                            }

                            T data =
                                    body.getData();

                            boolean validData;

                            try {

                                validData =
                                        data != null
                                                && validator.isValid(data);

                            } catch (RuntimeException exception) {

                                validData = false;
                            }

                            if (!validData) {

                                callback.onError(
                                        "Dữ liệu dịch vụ trả về "
                                                + "không hợp lệ."
                                );

                                return;
                            }

                            callback.onSuccess(data);
                        }

                        @Override
                        public void onFailure(
                                @NonNull Call<ApiResponse<T>> call,
                                @NonNull Throwable throwable
                        ) {
                            if (!sessionManager
                                    .isCurrentSession(snapshot)) {

                                callback.onError(
                                        "Phiên đăng nhập đã thay đổi "
                                                + "hoặc hết hạn."
                                );

                                return;
                            }

                            if (call.isCanceled()) {

                                callback.onError(
                                        "Yêu cầu đã bị hủy."
                                );

                                return;
                            }

                            if (throwable instanceof
                                    RetrofitClient.SessionRequestException) {

                                String message =
                                        normalizeOptional(
                                                throwable.getMessage()
                                        );

                                callback.onError(
                                        message == null
                                                ? "Không thể xác thực "
                                                  + "phiên đăng nhập."
                                                : message
                                );

                                return;
                            }

                            if (throwable instanceof
                                    JsonParseException) {

                                callback.onError(
                                        "Không thể xử lý dữ liệu "
                                                + "dịch vụ từ Backend."
                                );

                                return;
                            }

                            callback.onError(
                                    "Không thể kết nối với Backend "
                                            + "hoặc chưa nhận được kết quả. "
                                            + "Vui lòng kiểm tra kết nối."
                            );
                        }
                    }
            );

        } catch (RuntimeException exception) {

            callback.onError(
                    "Không thể gửi yêu cầu quản lý dịch vụ."
            );
        }
    }

    @Nullable
    private static String getSessionError(
            @Nullable SessionManager.SessionSnapshot snapshot
    ) {
        if (snapshot == null
                || !snapshot.isAuthenticated()) {

            return "Phiên đăng nhập không hợp lệ. "
                    + "Vui lòng đăng nhập lại.";
        }

        if (!SessionManager.ROLE_ADMIN.equals(
                snapshot.getUserRole()
        )) {

            return "Tài khoản không có quyền quản lý dịch vụ.";
        }

        return null;
    }

    @NonNull
    private static String getHttpError(
            @NonNull Response<?> response
    ) {
        int statusCode =
                response.code();

        String backendMessage =
                getBackendErrorMessage(response);

        if (statusCode == 401) {

            return "Phiên đăng nhập đã hết hạn. "
                    + "Vui lòng đăng nhập lại.";
        }

        if (statusCode == 403) {

            return "Tài khoản không có quyền "
                    + "thực hiện chức năng này.";
        }

        if (statusCode == 404) {

            return "Không tìm thấy dịch vụ.";
        }

        if (statusCode == 409) {

            return backendMessage == null
                    ? "Yêu cầu xung đột với dữ liệu "
                      + "hoặc nghiệp vụ hiện tại."
                    : translateBackendMessage(
                    backendMessage
            );
        }

        if (statusCode == 429) {

            return "Bạn đang gửi quá nhiều yêu cầu. "
                    + "Vui lòng thử lại sau.";
        }

        if (statusCode >= 500) {

            return "Backend đang gặp sự cố. "
                    + "Vui lòng kiểm tra lại dữ liệu "
                    + "trước khi thực hiện lại thao tác.";
        }

        if (backendMessage != null) {

            return translateBackendMessage(
                    backendMessage
            );
        }

        if (statusCode == 400
                || statusCode == 422) {

            return "Thông tin yêu cầu không hợp lệ.";
        }

        return "Không thể thực hiện yêu cầu quản lý dịch vụ "
                + "(HTTP " + statusCode + ").";
    }

    @Nullable
    private static String getBackendErrorMessage(
            @NonNull Response<?> response
    ) {
        ResponseBody errorBody =
                response.errorBody();

        if (errorBody == null) {

            return null;
        }

        try (ResponseBody body = errorBody) {

            JSONObject jsonObject =
                    new JSONObject(
                            body.string()
                    );

            JSONArray errors =
                    jsonObject.optJSONArray(
                            "errors"
                    );

            if (errors != null) {

                StringBuilder builder =
                        new StringBuilder();

                for (int i = 0; i < errors.length(); i++) {

                    JSONObject error =
                            errors.optJSONObject(i);

                    if (error == null) {

                        continue;
                    }

                    String message =
                            normalizeOptional(
                                    error.optString(
                                            "message",
                                            ""
                                    )
                            );

                    if (message == null) {

                        continue;
                    }

                    if (builder.length() > 0) {

                        builder.append("\n");
                    }

                    builder.append(
                            translateBackendMessage(
                                    message
                            )
                    );
                }

                if (builder.length() > 0) {

                    return builder.toString();
                }
            }

            return normalizeOptional(
                    jsonObject.optString(
                            "message",
                            ""
                    )
            );

        } catch (Exception exception) {

            return null;
        }
    }

    @NonNull
    private static String translateBackendMessage(
            @NonNull String message
    ) {
        switch (message.trim()) {

            case "Service not found":
                return "Không tìm thấy dịch vụ.";

            case "Service name already exists":
                return "Tên dịch vụ này đã tồn tại.";

            case "Invalid service ID format":
                return "ID dịch vụ không hợp lệ.";

            case "Invalid service status filter":
                return "Trạng thái lọc dịch vụ không hợp lệ.";

            case "Invalid service status":
            case "Status must be ACTIVE or INACTIVE":
                return "Trạng thái dịch vụ phải là "
                        + "ACTIVE hoặc INACTIVE.";

            case "Search must not exceed 100 characters":
                return "Từ khóa tìm kiếm không được "
                        + "vượt quá 100 ký tự.";

            case "Service name must contain 2 to 120 characters":
                return "Tên dịch vụ phải từ 2 đến 120 ký tự.";

            case "Description must not exceed 1000 characters":
                return "Mô tả dịch vụ không được "
                        + "vượt quá 1000 ký tự.";

            case "Duration must be an integer between 1 and 480 minutes":
                return "Thời lượng dịch vụ phải là "
                        + "số nguyên từ 1 đến 480 phút.";

            case "Price must be an integer between 0 and 1000000000 VND":
                return "Giá dịch vụ phải là số nguyên từ "
                        + "0 đến 1.000.000.000 VNĐ.";

            case "Image URL must be a valid HTTP or HTTPS URL":
                return "URL hình ảnh phải là đường dẫn "
                        + "HTTP hoặc HTTPS hợp lệ.";

            case "At least one field must be provided":
                return "Phải cung cấp ít nhất một "
                        + "thông tin cần cập nhật.";

            case "Field is not allowed":
                return "Thuộc tính gửi lên không được phép.";

            case "Request body must be a JSON object":
                return "Dữ liệu gửi lên không đúng định dạng.";

            case "Cannot change service price or duration while active bookings remain":
                return "Không thể thay đổi giá hoặc thời lượng "
                        + "dịch vụ khi còn lịch hẹn "
                        + "chưa hoàn thành liên quan.";

            case "Cannot deactivate service while active bookings remain":
                return "Không thể ngừng hoạt động dịch vụ "
                        + "khi còn lịch hẹn "
                        + "chưa hoàn thành liên quan.";

            case "Validation failed":
                return "Thông tin gửi lên không hợp lệ.";

            default:
                return message;
        }
    }

    private static boolean isValidServiceList(
            @Nullable List<ServiceResponse> services,
            @Nullable String expectedStatus
    ) {
        if (services == null) {

            return false;
        }

        Set<String> serviceIds =
                new HashSet<>();

        for (ServiceResponse service : services) {

            if (!isValidService(service)) {

                return false;
            }

            String serviceId =
                    service.getId()
                            .toLowerCase(Locale.ROOT);

            if (!serviceIds.add(serviceId)) {

                return false;
            }

            if (expectedStatus != null
                    && !expectedStatus.equals(
                    service.getStatus()
            )) {

                return false;
            }
        }

        return true;
    }

    private static boolean isValidService(
            @Nullable ServiceResponse service
    ) {
        if (service == null) {

            return false;
        }

        return isValidUuid(service.getId())
                && !isBlank(service.getName())
                && isValidStatus(service.getStatus())
                && isValidDuration(
                service.getDurationMinutes()
        )
                && isValidPrice(
                service.getPrice()
        );
    }

    private static boolean isValidName(
            @Nullable String name
    ) {
        if (name == null
                || name.indexOf('\u0000') >= 0) {

            return false;
        }

        String normalized =
                name.trim();

        return normalized.length() >= MIN_NAME_LENGTH
                && normalized.length() <= MAX_NAME_LENGTH;
    }

    private static boolean isValidDescription(
            @Nullable String description
    ) {
        return description == null
                || (
                description.indexOf('\u0000') < 0
                        && description.trim().length()
                        <= MAX_DESCRIPTION_LENGTH
        );
    }

    private static boolean isValidDuration(
            int durationMinutes
    ) {
        return durationMinutes >= MIN_DURATION
                && durationMinutes <= MAX_DURATION;
    }

    private static boolean isValidPrice(
            long price
    ) {
        return price >= MIN_PRICE
                && price <= MAX_PRICE;
    }

    private static boolean isValidImageUrl(
            @Nullable String imageUrl
    ) {
        if (imageUrl == null) {

            return true;
        }

        if (imageUrl.indexOf('\u0000') >= 0) {

            return false;
        }

        String normalized =
                imageUrl.trim();

        if (normalized.isEmpty()) {

            return true;
        }

        if (normalized.length() > MAX_IMAGE_URL_LENGTH
                || normalized.matches(".*\\s.*")) {

            return false;
        }

        try {

            HttpUrl url =
                    HttpUrl.parse(normalized);

            return url != null
                    && !isBlank(url.host())
                    && (
                    "http".equalsIgnoreCase(url.scheme())
                            || "https".equalsIgnoreCase(url.scheme())
            );

        } catch (RuntimeException exception) {

            return false;
        }
    }

    private static boolean isValidUuid(
            @Nullable String value
    ) {
        return value != null
                && UUID_PATTERN.matcher(value).matches();
    }

    private static boolean isValidStatus(
            @Nullable String status
    ) {
        return STATUS_ACTIVE.equals(status)
                || STATUS_INACTIVE.equals(status);
    }

    private static void closeErrorBody(
            @NonNull Response<?> response
    ) {
        ResponseBody errorBody =
                response.errorBody();

        if (errorBody != null) {

            errorBody.close();
        }
    }

    private static boolean isBlank(
            @Nullable String value
    ) {
        return value == null
                || value.trim().isEmpty();
    }

    @NonNull
    private static String safeText(
            @Nullable String value
    ) {
        return value == null
                ? ""
                : value.trim();
    }

    @Nullable
    private static String normalizeOptional(
            @Nullable String value
    ) {
        if (value == null) {

            return null;
        }

        String normalized =
                value.trim();

        return normalized.isEmpty()
                ? null
                : normalized;
    }
}
