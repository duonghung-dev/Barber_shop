
package com.example.barber_shop.data.repository;

import android.content.Context;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.api.BarberApi;
import com.example.barber_shop.data.remote.client.RetrofitClient;
import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.BarberAccountResponse;
import com.example.barber_shop.data.remote.dto.response.BarberResponse;
import com.google.gson.JsonParseException;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public final class AdminBarberRemoteRepository {

    public static final String STATUS_ALL = "ALL";
    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_INACTIVE = "INACTIVE";

    private static final Pattern UUID_PATTERN =
            Pattern.compile(
                    "^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$",
                    Pattern.CASE_INSENSITIVE
            );

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile(
                    "^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$"
            );

    public interface ResultCallback<T> {

        void onSuccess(@NonNull T data);

        void onError(@NonNull String message);
    }

    private interface RequestFactory<T> {

        Call<ApiResponse<T>> create(BarberApi api);
    }

    private interface ResultValidator<T> {

        boolean isValid(T data);
    }

    private AdminBarberRemoteRepository() {
    }

    public static void getBarbers(
            @NonNull Context context,
            @Nullable String search,
            @Nullable String branchId,
            @Nullable String serviceId,
            @Nullable String status,
            @NonNull ResultCallback<List<BarberResponse>> callback
    ) {
        String normalizedSearch =
                normalizeOptional(search);

        String normalizedBranchId =
                normalizeOptional(branchId);

        String normalizedServiceId =
                normalizeOptional(serviceId);

        String normalizedStatus =
                normalizeOptional(status);

        if (normalizedSearch != null
                && normalizedSearch.length() > 100) {

            callback.onError(
                    "Từ khóa tìm kiếm không được vượt quá 100 ký tự."
            );

            return;
        }

        if (normalizedBranchId != null
                && !isValidUuid(normalizedBranchId)) {

            callback.onError(
                    "ID chi nhánh dùng để lọc không hợp lệ."
            );

            return;
        }

        if (normalizedServiceId != null
                && !isValidUuid(normalizedServiceId)) {

            callback.onError(
                    "ID dịch vụ dùng để lọc không hợp lệ."
            );

            return;
        }

        if (normalizedStatus != null
                && !STATUS_ALL.equals(normalizedStatus)
                && !isValidStatus(normalizedStatus)) {

            callback.onError(
                    "Trạng thái lọc Barber không hợp lệ."
            );

            return;
        }

        String statusFilter =
                STATUS_ALL.equals(normalizedStatus)
                        ? null
                        : normalizedStatus;

        execute(
                context,
                api -> api.getAdminBarbers(
                        normalizedSearch,
                        normalizedBranchId,
                        normalizedServiceId,
                        statusFilter
                ),
                AdminBarberRemoteRepository::isValidBarberList,
                callback
        );
    }

    public static void getBarberById(
            @NonNull Context context,
            @NonNull String barberId,
            @NonNull ResultCallback<BarberResponse> callback
    ) {
        String normalizedId =
                normalizeOptional(barberId);

        if (!isValidUuid(normalizedId)) {

            callback.onError(
                    "ID Barber không hợp lệ."
            );

            return;
        }

        execute(
                context,
                api -> api.getAdminBarberById(
                        normalizedId
                ),
                barber -> isValidBarber(barber)
                        && normalizedId.equalsIgnoreCase(
                        barber.getId()
                ),
                callback
        );
    }

    public static void createBarber(
            @NonNull Context context,
            @NonNull String branchId,
            @NonNull String name,
            @Nullable String bio,
            int experienceYears,
            @Nullable String imageUrl,
            @NonNull ResultCallback<BarberResponse> callback
    ) {
        Map<String, Object> request =
                buildBarberRequest(
                        branchId,
                        name,
                        bio,
                        experienceYears,
                        imageUrl
                );

        String validationError =
                validateBarberRequest(
                        request,
                        true
                );

        if (validationError != null) {

            callback.onError(validationError);

            return;
        }

        execute(
                context,
                api -> api.createAdminBarber(request),
                barber -> isValidBarber(barber)
                        && normalizeText(branchId)
                        .equalsIgnoreCase(
                                barber.getBranchId()
                        ),
                callback
        );
    }

    public static void updateBarber(
            @NonNull Context context,
            @NonNull String barberId,
            @Nullable String branchId,
            @NonNull String name,
            @Nullable String bio,
            int experienceYears,
            @Nullable String imageUrl,
            @NonNull ResultCallback<BarberResponse> callback
    ) {
        String normalizedId =
                normalizeOptional(barberId);

        if (!isValidUuid(normalizedId)) {

            callback.onError(
                    "ID Barber không hợp lệ."
            );

            return;
        }

        Map<String, Object> request =
                buildBarberRequest(
                        branchId,
                        name,
                        bio,
                        experienceYears,
                        imageUrl
                );

        String validationError =
                validateBarberRequest(
                        request,
                        false
                );

        if (validationError != null) {

            callback.onError(validationError);

            return;
        }

        execute(
                context,
                api -> api.updateAdminBarber(
                        normalizedId,
                        request
                ),
                barber -> isValidBarber(barber)
                        && normalizedId.equalsIgnoreCase(
                        barber.getId()
                )
                        && (
                        branchId == null
                                || normalizeText(branchId)
                                .equalsIgnoreCase(
                                        barber.getBranchId()
                                )
                ),
                callback
        );
    }

    public static void updateBarberStatus(
            @NonNull Context context,
            @NonNull String barberId,
            @NonNull String status,
            @NonNull ResultCallback<BarberResponse> callback
    ) {
        String normalizedId =
                normalizeOptional(barberId);

        String normalizedStatus =
                normalizeOptional(status);

        if (!isValidUuid(normalizedId)) {

            callback.onError(
                    "ID Barber không hợp lệ."
            );

            return;
        }

        if (!isValidStatus(normalizedStatus)) {

            callback.onError(
                    "Trạng thái Barber không hợp lệ."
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
                api -> api.updateAdminBarberStatus(
                        normalizedId,
                        request
                ),
                barber -> isValidBarber(barber)
                        && normalizedId.equalsIgnoreCase(
                        barber.getId()
                )
                        && normalizedStatus.equals(
                        barber.getStatus()
                ),
                callback
        );
    }

    public static void createBarberAccount(
            @NonNull Context context,
            @NonNull String barberId,
            @NonNull String email,
            @NonNull ResultCallback<BarberAccountResponse> callback
    ) {
        String normalizedId =
                normalizeOptional(barberId);

        String normalizedEmail =
                normalizeText(email)
                        .toLowerCase(Locale.ROOT);

        if (!isValidUuid(normalizedId)) {

            callback.onError(
                    "ID Barber không hợp lệ."
            );

            return;
        }

        if (!isValidEmail(normalizedEmail)) {

            callback.onError(
                    "Vui lòng nhập địa chỉ email hợp lệ."
            );

            return;
        }

        Map<String, String> request =
                new HashMap<>();

        request.put(
                "email",
                normalizedEmail
        );

        execute(
                context,
                api -> api.createBarberAccount(
                        normalizedId,
                        request
                ),
                account -> account != null
                        && account.isValid()
                        && isValidUuid(
                        account.getUserId()
                )
                        && normalizedId.equalsIgnoreCase(
                        account.getBarberId()
                )
                        && normalizedEmail.equalsIgnoreCase(
                        account.getEmail()
                ),
                callback
        );
    }

    public static void replaceBarberServices(
            @NonNull Context context,
            @NonNull String barberId,
            @NonNull List<String> serviceIds,
            @NonNull ResultCallback<BarberResponse> callback
    ) {
        String normalizedId =
                normalizeOptional(barberId);

        if (!isValidUuid(normalizedId)) {

            callback.onError(
                    "ID Barber không hợp lệ."
            );

            return;
        }

        if (serviceIds == null
                || serviceIds.size() > 50) {

            callback.onError(
                    "Một Barber chỉ được phân công tối đa 50 dịch vụ."
            );

            return;
        }

        Set<String> uniqueIds =
                new HashSet<>();

        List<String> normalizedServiceIds =
                new ArrayList<>();

        for (String serviceId : serviceIds) {

            String normalizedServiceId =
                    normalizeText(serviceId)
                            .toLowerCase(Locale.ROOT);

            if (!isValidUuid(normalizedServiceId)) {

                callback.onError(
                        "Danh sách chứa ID dịch vụ không hợp lệ."
                );

                return;
            }

            if (!uniqueIds.add(normalizedServiceId)) {

                callback.onError(
                        "Danh sách dịch vụ không được chứa ID trùng lặp."
                );

                return;
            }

            normalizedServiceIds.add(
                    normalizedServiceId
            );
        }

        Map<String, List<String>> request =
                new HashMap<>();

        request.put(
                "serviceIds",
                normalizedServiceIds
        );

        execute(
                context,
                api -> api.replaceAdminBarberServices(
                        normalizedId,
                        request
                ),
                barber -> isValidBarber(barber)
                        && normalizedId.equalsIgnoreCase(
                        barber.getId()
                )
                        && matchesServiceIds(
                        barber.getServiceIds(),
                        uniqueIds
                ),
                callback
        );
    }

    @NonNull
    private static Map<String, Object> buildBarberRequest(
            @Nullable String branchId,
            @Nullable String name,
            @Nullable String bio,
            int experienceYears,
            @Nullable String imageUrl
    ) {
        Map<String, Object> request =
                new HashMap<>();

        if (branchId != null) {

            request.put(
                    "branchId",
                    normalizeText(branchId)
            );
        }

        request.put(
                "name",
                normalizeText(name)
        );

        request.put(
                "bio",
                normalizeText(bio)
        );

        request.put(
                "experienceYears",
                experienceYears
        );

        request.put(
                "imageUrl",
                normalizeText(imageUrl)
        );

        return request;
    }

    @Nullable
    private static String validateBarberRequest(
            @NonNull Map<String, Object> request,
            boolean isCreate
    ) {
        String branchId =
                (String) request.get("branchId");

        String name =
                (String) request.get("name");

        String bio =
                (String) request.get("bio");

        Integer experienceYears =
                (Integer) request.get("experienceYears");

        String imageUrl =
                (String) request.get("imageUrl");

        for (Object value : request.values()) {

            if (value instanceof String
                    && ((String) value)
                    .indexOf('\u0000') >= 0) {

                return "Thông tin Barber chứa ký tự không hợp lệ.";
            }
        }

        if ((isCreate || request.containsKey("branchId"))
                && !isValidUuid(branchId)) {

            return "Vui lòng chọn chi nhánh hợp lệ.";
        }

        if (name == null
                || name.length() < 2
                || name.length() > 100) {

            return "Tên Barber phải từ 2 đến 100 ký tự.";
        }

        if (bio != null
                && bio.length() > 1000) {

            return "Tiểu sử không được vượt quá 1000 ký tự.";
        }

        if (experienceYears == null
                || experienceYears < 0
                || experienceYears > 60) {

            return "Số năm kinh nghiệm phải là số nguyên từ 0 đến 60.";
        }

        if (!isBlank(imageUrl)
                && (
                imageUrl.length() > 2048
                        || !isValidImageUrl(imageUrl)
        )) {

            return "Đường dẫn hình ảnh phải là URL HTTP hoặc HTTPS hợp lệ.";
        }

        return null;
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

        try {
            BarberApi barberApi =
                    RetrofitClient
                            .getAuthenticatedInstance(
                                    appContext
                            )
                            .create(BarberApi.class);

            Call<ApiResponse<T>> request =
                    requestFactory.create(barberApi);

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
                                        "Phiên đăng nhập đã thay đổi hoặc hết hạn."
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
                                                ? "Không thể thực hiện yêu cầu."
                                                : translateBackendMessage(
                                                message
                                        )
                                );

                                return;
                            }

                            T data =
                                    body.getData();

                            if (data == null
                                    || !validator.isValid(data)) {

                                callback.onError(
                                        "Không thể xác nhận dữ liệu Barber trả về từ Backend."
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
                                        "Phiên đăng nhập đã thay đổi hoặc hết hạn."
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
                                                ? "Không thể xác thực phiên đăng nhập."
                                                : message
                                );

                                return;
                            }

                            if (throwable instanceof
                                    JsonParseException) {

                                callback.onError(
                                        "Không thể xử lý dữ liệu trả về từ Backend."
                                );

                                return;
                            }

                            callback.onError(
                                    "Không thể nhận phản hồi từ Backend. "
                                            + "Vui lòng kiểm tra kết nối "
                                            + "và dữ liệu hiện tại trước khi thử lại."
                            );
                        }
                    }
            );

        } catch (RuntimeException exception) {

            callback.onError(
                    "Không thể khởi tạo yêu cầu quản lý Barber."
            );
        }
    }

    @Nullable
    private static String getSessionError(
            @Nullable SessionManager.SessionSnapshot snapshot
    ) {
        if (snapshot == null
                || !snapshot.isAuthenticated()) {

            return "Phiên đăng nhập không hợp lệ. Vui lòng đăng nhập lại.";
        }

        if (!SessionManager.ROLE_ADMIN.equals(
                snapshot.getUserRole()
        )) {

            return "Tài khoản không có quyền quản lý Barber.";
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

            return "Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.";
        }

        if (statusCode == 403) {

            return "Tài khoản không có quyền thực hiện chức năng này.";
        }

        if (statusCode == 404) {

            return backendMessage == null
                    ? "Không tìm thấy dữ liệu yêu cầu."
                    : translateBackendMessage(
                    backendMessage
            );
        }

        if (statusCode == 409) {

            return backendMessage == null
                    ? "Không thể thực hiện do xung đột dữ liệu."
                    : translateBackendMessage(
                    backendMessage
            );
        }

        if (statusCode == 429) {

            return "Bạn đang gửi quá nhiều yêu cầu. Vui lòng thử lại sau.";
        }

        if (statusCode >= 500) {

            return "Backend đang gặp sự cố. "
                    + "Vui lòng kiểm tra kết quả trước khi thử lại.";
        }

        if (backendMessage != null) {

            return translateBackendMessage(
                    backendMessage
            );
        }

        if (statusCode == 400
                || statusCode == 422) {

            return "Thông tin Barber không hợp lệ.";
        }

        return "Không thể thực hiện yêu cầu (HTTP "
                + statusCode
                + ").";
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
                    new JSONObject(body.string());

            JSONArray errors =
                    jsonObject.optJSONArray(
                            "errors"
                    );

            if (errors != null) {

                StringBuilder message =
                        new StringBuilder();

                for (int i = 0; i < errors.length(); i++) {

                    JSONObject error =
                            errors.optJSONObject(i);

                    if (error == null) {

                        continue;
                    }

                    String errorMessage =
                            normalizeOptional(
                                    error.optString(
                                            "message",
                                            ""
                                    )
                            );

                    if (errorMessage == null) {

                        continue;
                    }

                    if (message.length() > 0) {

                        message.append("\n");
                    }

                    message.append(
                            translateBackendMessage(
                                    errorMessage
                            )
                    );
                }

                if (message.length() > 0) {

                    return message.toString();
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

            case "Barber not found":
                return "Không tìm thấy Barber.";

            case "Branch not found":
                return "Không tìm thấy chi nhánh.";

            case "Service not found":
                return "Không tìm thấy dịch vụ.";

            case "Invalid barber ID":
            case "Invalid barber ID format":
                return "ID Barber không hợp lệ.";

            case "Branch ID must be a valid UUID":
            case "Invalid branch ID filter":
                return "ID chi nhánh không hợp lệ.";

            case "Invalid service ID filter":
            case "Service ID must be a valid UUID":
                return "ID dịch vụ không hợp lệ.";

            case "Invalid barber status":
            case "Invalid barber status filter":
            case "Status must be ACTIVE or INACTIVE":
                return "Trạng thái Barber không hợp lệ.";

            case "Barber name must contain 2 to 100 characters":
                return "Tên Barber phải từ 2 đến 100 ký tự.";

            case "Bio must not exceed 1000 characters":
                return "Tiểu sử không được vượt quá 1000 ký tự.";

            case "Experience years must be an integer between 0 and 60":
                return "Số năm kinh nghiệm phải là số nguyên từ 0 đến 60.";

            case "Image URL must be a valid HTTP or HTTPS URL":
                return "Đường dẫn hình ảnh không hợp lệ.";

            case "Search must not exceed 100 characters":
                return "Từ khóa tìm kiếm không được vượt quá 100 ký tự.";

            case "Cannot assign barber to an inactive branch":
                return "Không thể phân công hoặc kích hoạt Barber tại chi nhánh đang ngừng hoạt động.";

            case "Cannot change barber branch while active bookings remain":
                return "Không thể chuyển chi nhánh vì Barber vẫn còn lịch hẹn chưa hoàn thành.";

            case "Cannot deactivate barber while active bookings remain":
                return "Không thể ngừng hoạt động Barber vì vẫn còn lịch hẹn chưa hoàn thành.";

            case "Barber already has a linked account":
                return "Barber này đã có tài khoản đăng nhập.";

            case "Barber account provisioning is already in progress":
                return "Tài khoản Barber đang được tạo. Vui lòng kiểm tra lại sau.";

            case "Barber account could not be linked":
                return "Không thể liên kết tài khoản với hồ sơ Barber.";

            case "Email already exists":
                return "Email này đã được sử dụng.";

            case "A valid email address is required":
                return "Vui lòng nhập địa chỉ email hợp lệ.";

            case "Service IDs must be an array":
                return "Danh sách dịch vụ không hợp lệ.";

            case "A barber cannot have more than 50 assigned services":
                return "Một Barber chỉ được phân công tối đa 50 dịch vụ.";

            case "Duplicate service ID is not allowed":
                return "Danh sách dịch vụ không được chứa ID trùng lặp.";

            case "Cannot assign an inactive service to a barber":
                return "Không thể phân công dịch vụ đang ngừng hoạt động.";

            case "Cannot remove a barber service while active bookings use it":
                return "Không thể gỡ dịch vụ vì vẫn còn lịch hẹn đang sử dụng dịch vụ này.";

            case "At least one field must be provided":
                return "Vui lòng cung cấp thông tin cần cập nhật.";

            case "Field is not allowed":
                return "Yêu cầu chứa trường thông tin không được hỗ trợ.";

            case "Request body must be a JSON object":
                return "Định dạng dữ liệu gửi lên không hợp lệ.";

            case "Validation failed":
                return "Thông tin gửi lên không hợp lệ.";

            default:
                return message;
        }
    }

    private static boolean isValidBarberList(
            @Nullable List<BarberResponse> barbers
    ) {
        if (barbers == null) {

            return false;
        }

        Set<String> barberIds =
                new HashSet<>();

        for (BarberResponse barber : barbers) {

            if (!isValidBarber(barber)) {

                return false;
            }

            String id =
                    barber.getId()
                            .toLowerCase(Locale.ROOT);

            if (!barberIds.add(id)) {

                return false;
            }
        }

        return true;
    }

    private static boolean isValidBarber(
            @Nullable BarberResponse barber
    ) {
        if (barber == null) {

            return false;
        }

        if (!isValidUuid(barber.getId())
                || !isValidUuid(barber.getBranchId())
                || isBlank(barber.getName())
                || !isValidStatus(barber.getStatus())
                || barber.getExperienceYears() < 0
                || barber.getExperienceYears() > 60) {

            return false;
        }

        String userId =
                barber.getUserId();

        if (userId != null
                && !isValidUuid(userId)) {

            return false;
        }

        List<String> serviceIds =
                barber.getServiceIds();

        if (serviceIds == null
                || serviceIds.size() > 50) {

            return false;
        }

        Set<String> uniqueIds =
                new HashSet<>();

        for (String serviceId : serviceIds) {

            if (!isValidUuid(serviceId)) {

                return false;
            }

            if (!uniqueIds.add(
                    serviceId.toLowerCase(Locale.ROOT)
            )) {

                return false;
            }
        }

        return true;
    }

    private static boolean matchesServiceIds(
            @NonNull List<String> actualServiceIds,
            @NonNull Set<String> expectedServiceIds
    ) {
        Set<String> actualIds =
                new HashSet<>();

        for (String serviceId : actualServiceIds) {

            if (!isValidUuid(serviceId)) {

                return false;
            }

            actualIds.add(
                    serviceId.toLowerCase(Locale.ROOT)
            );
        }

        return actualIds.equals(
                expectedServiceIds
        );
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

    private static boolean isValidEmail(
            @Nullable String email
    ) {
        return email != null
                && !email.isEmpty()
                && email.length() <= 255
                && email.indexOf('\u0000') < 0
                && EMAIL_PATTERN.matcher(email).matches();
    }

    private static boolean isValidImageUrl(
            @NonNull String value
    ) {
        try {
            Uri uri =
                    Uri.parse(value);

            String scheme =
                    uri.getScheme();

            String host =
                    uri.getHost();

            return (
                    "http".equalsIgnoreCase(scheme)
                            || "https".equalsIgnoreCase(scheme)
            )
                    && !isBlank(host)
                    && !value.matches(".*\\s.*");

        } catch (RuntimeException exception) {

            return false;
        }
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
    private static String normalizeText(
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
        String normalized =
                normalizeText(value);

        return normalized.isEmpty()
                ? null
                : normalized;
    }
}
