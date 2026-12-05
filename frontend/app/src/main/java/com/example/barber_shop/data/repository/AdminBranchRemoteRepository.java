
package com.example.barber_shop.data.repository;

import android.content.Context;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.api.BranchApi;
import com.example.barber_shop.data.remote.client.RetrofitClient;
import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.BranchResponse;
import com.google.gson.JsonParseException;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public final class AdminBranchRemoteRepository {

    public static final String STATUS_ALL = "ALL";
    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_INACTIVE = "INACTIVE";

    private static final Pattern UUID_PATTERN =
            Pattern.compile(
                    "^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$",
                    Pattern.CASE_INSENSITIVE
            );

    private static final Pattern TIME_PATTERN =
            Pattern.compile(
                    "^(?:[01]\\d|2[0-3]):[0-5]\\d$"
            );

    private static final Pattern PHONE_PATTERN =
            Pattern.compile(
                    "^(?:0\\d{9,10}|\\+84\\d{9,10})$"
            );

    public interface ResultCallback<T> {

        void onSuccess(@NonNull T data);

        void onError(@NonNull String message);
    }

    private interface RequestFactory<T> {

        Call<ApiResponse<T>> create(BranchApi api);
    }

    private AdminBranchRemoteRepository() {
    }

    public static void getBranches(
            @NonNull Context context,
            @Nullable String search,
            @Nullable String status,
            @NonNull ResultCallback<List<BranchResponse>> callback
    ) {
        String normalizedSearch =
                normalizeOptional(search);

        String normalizedStatus =
                normalizeOptional(status);

        if (normalizedSearch != null
                && normalizedSearch.length() > 100) {

            callback.onError(
                    "Từ khóa tìm kiếm không được vượt quá 100 ký tự."
            );

            return;
        }

        if (normalizedStatus != null
                && !STATUS_ALL.equals(normalizedStatus)
                && !isValidStatus(normalizedStatus)) {

            callback.onError(
                    "Trạng thái lọc chi nhánh không hợp lệ."
            );

            return;
        }

        String statusFilter =
                STATUS_ALL.equals(normalizedStatus)
                        ? null
                        : normalizedStatus;

        execute(
                context,
                api -> api.getAdminBranches(
                        normalizedSearch,
                        statusFilter
                ),
                new ResultCallback<List<BranchResponse>>() {

                    @Override
                    public void onSuccess(
                            @NonNull List<BranchResponse> branches
                    ) {
                        for (BranchResponse branch : branches) {

                            if (!isValidBranch(branch)) {

                                callback.onError(
                                        "Dữ liệu danh sách chi nhánh không hợp lệ."
                                );

                                return;
                            }
                        }

                        callback.onSuccess(branches);
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        callback.onError(message);
                    }
                }
        );
    }

    public static void getBranchById(
            @NonNull Context context,
            @NonNull String branchId,
            @NonNull ResultCallback<BranchResponse> callback
    ) {
        String normalizedId =
                normalizeOptional(branchId);

        if (!isValidUuid(normalizedId)) {

            callback.onError(
                    "ID chi nhánh không hợp lệ."
            );

            return;
        }

        execute(
                context,
                api -> api.getAdminBranchById(
                        normalizedId
                ),
                createBranchCallback(callback)
        );
    }

    public static void createBranch(
            @NonNull Context context,
            @NonNull String name,
            @NonNull String address,
            @Nullable String phoneNumber,
            @NonNull String openingTime,
            @NonNull String closingTime,
            @Nullable String imageUrl,
            @Nullable String description,
            @NonNull ResultCallback<BranchResponse> callback
    ) {
        Map<String, String> request =
                buildBranchRequest(
                        name,
                        address,
                        phoneNumber,
                        openingTime,
                        closingTime,
                        imageUrl,
                        description
                );

        String validationError =
                validateBranchRequest(request);

        if (validationError != null) {

            callback.onError(validationError);

            return;
        }

        execute(
                context,
                api -> api.createAdminBranch(request),
                createBranchCallback(callback)
        );
    }

    public static void updateBranch(
            @NonNull Context context,
            @NonNull String branchId,
            @NonNull String name,
            @NonNull String address,
            @Nullable String phoneNumber,
            @NonNull String openingTime,
            @NonNull String closingTime,
            @Nullable String imageUrl,
            @Nullable String description,
            @NonNull ResultCallback<BranchResponse> callback
    ) {
        String normalizedId =
                normalizeOptional(branchId);

        if (!isValidUuid(normalizedId)) {

            callback.onError(
                    "ID chi nhánh không hợp lệ."
            );

            return;
        }

        Map<String, String> request =
                buildBranchRequest(
                        name,
                        address,
                        phoneNumber,
                        openingTime,
                        closingTime,
                        imageUrl,
                        description
                );

        String validationError =
                validateBranchRequest(request);

        if (validationError != null) {

            callback.onError(validationError);

            return;
        }

        execute(
                context,
                api -> api.updateAdminBranch(
                        normalizedId,
                        request
                ),
                createBranchCallback(callback)
        );
    }

    public static void updateBranchStatus(
            @NonNull Context context,
            @NonNull String branchId,
            @NonNull String status,
            @NonNull ResultCallback<BranchResponse> callback
    ) {
        String normalizedId =
                normalizeOptional(branchId);

        String normalizedStatus =
                normalizeOptional(status);

        if (!isValidUuid(normalizedId)) {

            callback.onError(
                    "ID chi nhánh không hợp lệ."
            );

            return;
        }

        if (!isValidStatus(normalizedStatus)) {

            callback.onError(
                    "Trạng thái chi nhánh không hợp lệ."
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
                api -> api.updateAdminBranchStatus(
                        normalizedId,
                        request
                ),
                createBranchCallback(callback)
        );
    }

    @NonNull
    private static ResultCallback<BranchResponse>
    createBranchCallback(
            @NonNull ResultCallback<BranchResponse> callback
    ) {
        return new ResultCallback<BranchResponse>() {

            @Override
            public void onSuccess(
                    @NonNull BranchResponse branch
            ) {
                if (!isValidBranch(branch)) {

                    callback.onError(
                            "Dữ liệu chi nhánh từ Backend không hợp lệ."
                    );

                    return;
                }

                callback.onSuccess(branch);
            }

            @Override
            public void onError(
                    @NonNull String message
            ) {
                callback.onError(message);
            }
        };
    }

    @NonNull
    private static Map<String, String> buildBranchRequest(
            String name,
            String address,
            String phoneNumber,
            String openingTime,
            String closingTime,
            String imageUrl,
            String description
    ) {
        Map<String, String> request =
                new HashMap<>();

        request.put(
                "name",
                normalizeText(name)
        );

        request.put(
                "address",
                normalizeText(address)
        );

        request.put(
                "phoneNumber",
                normalizeText(phoneNumber)
        );

        request.put(
                "openingTime",
                normalizeText(openingTime)
        );

        request.put(
                "closingTime",
                normalizeText(closingTime)
        );

        request.put(
                "imageUrl",
                normalizeText(imageUrl)
        );

        request.put(
                "description",
                normalizeText(description)
        );

        return request;
    }

    @Nullable
    private static String validateBranchRequest(
            @NonNull Map<String, String> request
    ) {
        String name = request.get("name");

        String address = request.get("address");

        String phoneNumber = request.get("phoneNumber");

        String openingTime = request.get("openingTime");

        String closingTime = request.get("closingTime");

        String imageUrl = request.get("imageUrl");

        String description = request.get("description");

        for (String value : request.values()) {

            if (value != null
                    && value.indexOf('\u0000') >= 0) {

                return "Thông tin chi nhánh chứa ký tự không hợp lệ.";
            }
        }

        if (name == null
                || name.length() < 2
                || name.length() > 120) {

            return "Tên chi nhánh phải từ 2 đến 120 ký tự.";
        }

        if (address == null
                || address.length() < 5
                || address.length() > 500) {

            return "Địa chỉ phải từ 5 đến 500 ký tự.";
        }

        if (!isBlank(phoneNumber)
                && !PHONE_PATTERN
                .matcher(phoneNumber)
                .matches()) {

            return "Số điện thoại không đúng định dạng.";
        }

        if (!isValidTime(openingTime)) {

            return "Giờ mở cửa phải có định dạng HH:mm.";
        }

        if (!isValidTime(closingTime)) {

            return "Giờ đóng cửa phải có định dạng HH:mm.";
        }

        if (openingTime.compareTo(closingTime) >= 0) {

            return "Giờ đóng cửa phải lớn hơn giờ mở cửa.";
        }

        if (!isBlank(imageUrl)) {

            if (imageUrl.length() > 2048
                    || !isValidImageUrl(imageUrl)) {

                return "Đường dẫn hình ảnh phải là URL HTTP hoặc HTTPS hợp lệ.";
            }
        }

        if (description != null
                && description.length() > 1000) {

            return "Mô tả không được vượt quá 1000 ký tự.";
        }

        return null;
    }

    private static <T> void execute(
            @NonNull Context context,
            @NonNull RequestFactory<T> requestFactory,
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
            BranchApi branchApi =
                    RetrofitClient
                            .getAuthenticatedInstance(
                                    appContext
                            )
                            .create(BranchApi.class);

            Call<ApiResponse<T>> request =
                    requestFactory.create(branchApi);

            request.enqueue(
                    new Callback<ApiResponse<T>>() {

                        @Override
                        public void onResponse(
                                @NonNull Call<ApiResponse<T>> call,
                                @NonNull Response<ApiResponse<T>> response
                        ) {
                            if (!sessionManager.isCurrentSession(
                                    snapshot
                            )) {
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
                                        "Backend không trả về dữ liệu chi nhánh."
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
                                                : translateBackendMessage(message)
                                );

                                return;
                            }

                            T data = body.getData();

                            if (data == null) {

                                callback.onError(
                                        "Dữ liệu chi nhánh không hợp lệ."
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
                            if (!sessionManager.isCurrentSession(
                                    snapshot
                            )) {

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
                                        "Không thể xử lý dữ liệu chi nhánh từ Backend."
                                );

                                return;
                            }

                            callback.onError(
                                    "Không thể kết nối đến Backend. Vui lòng kiểm tra mạng và thử lại."
                            );
                        }
                    }
            );

        } catch (RuntimeException exception) {

            callback.onError(
                    "Không thể khởi tạo yêu cầu quản lý chi nhánh."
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

            return "Tài khoản không có quyền quản lý chi nhánh.";
        }

        return null;
    }

    @NonNull
    private static String getHttpError(
            @NonNull Response<?> response
    ) {
        int statusCode = response.code();

        String backendMessage =
                getBackendErrorMessage(response);

        if (statusCode == 401) {

            return "Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.";
        }

        if (statusCode == 403) {

            return "Tài khoản không có quyền quản lý chi nhánh.";
        }

        if (statusCode == 404) {

            return backendMessage == null
                    ? "Không tìm thấy chi nhánh."
                    : translateBackendMessage(backendMessage);
        }

        if (statusCode == 409) {

            return backendMessage == null
                    ? "Không thể cập nhật do xung đột với dữ liệu hiện tại."
                    : translateBackendMessage(backendMessage);
        }

        if (statusCode == 429) {

            return "Bạn đang gửi quá nhiều yêu cầu. Vui lòng thử lại sau.";
        }

        if (statusCode >= 500) {

            return "Backend đang gặp sự cố. Vui lòng thử lại sau.";
        }

        if (backendMessage != null) {

            return translateBackendMessage(
                    backendMessage
            );
        }

        if (statusCode == 400
                || statusCode == 422) {

            return "Thông tin chi nhánh không hợp lệ.";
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
                    jsonObject.optJSONArray("errors");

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

            case "Branch not found":
                return "Không tìm thấy chi nhánh.";

            case "Invalid branch ID format":
                return "ID chi nhánh không hợp lệ.";

            case "Invalid branch status":
            case "Invalid branch status filter":
            case "Status must be ACTIVE or INACTIVE":
                return "Trạng thái chi nhánh không hợp lệ.";

            case "Branch name must contain 2 to 120 characters":
                return "Tên chi nhánh phải từ 2 đến 120 ký tự.";

            case "Address must contain 5 to 500 characters":
                return "Địa chỉ phải từ 5 đến 500 ký tự.";

            case "Invalid Vietnamese phone number":
                return "Số điện thoại không đúng định dạng.";

            case "Opening time must use HH:mm format":
                return "Giờ mở cửa phải có định dạng HH:mm.";

            case "Closing time must use HH:mm format":
                return "Giờ đóng cửa phải có định dạng HH:mm.";

            case "Closing time must be later than opening time":
                return "Giờ đóng cửa phải lớn hơn giờ mở cửa.";

            case "Image URL must be a valid HTTP or HTTPS URL":
                return "Đường dẫn hình ảnh không hợp lệ.";

            case "Description must not exceed 1000 characters":
                return "Mô tả không được vượt quá 1000 ký tự.";

            case "Search must not exceed 100 characters":
                return "Từ khóa tìm kiếm không được vượt quá 100 ký tự.";

            case "Cannot deactivate branch while active bookings remain":
                return "Không thể ngừng hoạt động chi nhánh vì vẫn còn lịch hẹn chưa hoàn thành.";

            case "Cannot change branch hours while active bookings fall outside the new hours":
                return "Không thể thay đổi giờ hoạt động vì có lịch hẹn nằm ngoài khung giờ mới.";

            case "Cannot change branch hours while barber shifts fall outside the new hours":
                return "Không thể thay đổi giờ hoạt động vì có ca làm việc của Barber nằm ngoài khung giờ mới.";

            case "At least one field must be provided":
                return "Vui lòng cung cấp thông tin cần cập nhật.";

            case "Validation failed":
                return "Thông tin chi nhánh không hợp lệ.";

            default:
                return message;
        }
    }

    private static boolean isValidBranch(
            @Nullable BranchResponse branch
    ) {
        if (branch == null) {

            return false;
        }

        if (!isValidUuid(branch.getId())
                || isBlank(branch.getName())
                || isBlank(branch.getAddress())
                || !isValidStatus(branch.getStatus())) {

            return false;
        }

        String openingTime =
                branch.getOpeningTime();

        String closingTime =
                branch.getClosingTime();

        return isValidTime(openingTime)
                && isValidTime(closingTime)
                && openingTime.compareTo(closingTime) < 0;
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

    private static boolean isValidTime(
            @Nullable String time
    ) {
        return time != null
                && TIME_PATTERN.matcher(time).matches();
    }

    private static boolean isValidImageUrl(
            @NonNull String value
    ) {
        try {

            Uri uri = Uri.parse(value);

            String scheme = uri.getScheme();

            String host = uri.getHost();

            return (
                    "http".equalsIgnoreCase(scheme)
                            || "https".equalsIgnoreCase(scheme)
            )
                    && !isBlank(host)
                    && !value.matches(".*\\s.*");

        } catch (Exception exception) {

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
