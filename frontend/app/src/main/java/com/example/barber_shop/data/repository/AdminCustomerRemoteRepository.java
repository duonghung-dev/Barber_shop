package com.example.barber_shop.data.repository;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.api.UserApi;
import com.example.barber_shop.data.remote.client.RetrofitClient;
import com.example.barber_shop.data.remote.dto.response.AdminCustomerPageResponse;
import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.UserProfileResponse;
import com.google.gson.JsonParseException;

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

public final class AdminCustomerRemoteRepository {

    public static final String STATUS_ALL = "ALL";

    public static final String STATUS_ACTIVE = "ACTIVE";

    public static final String STATUS_INACTIVE = "INACTIVE";

    public static final int DEFAULT_PAGE = 1;

    public static final int DEFAULT_LIMIT = 20;

    public static final int MAX_PAGE_LIMIT = 100;

    public static final int MAX_SEARCH_LENGTH = 100;

    private static final String SESSION_ERROR =
            "Phiên đăng nhập đã thay đổi hoặc hết hạn. "
                    + "Vui lòng đăng nhập lại.";

    private static final Pattern UUID_PATTERN =
            Pattern.compile(
                    "^[0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}$"
            );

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

    private interface RequestFactory<T> {

        Call<ApiResponse<T>> create(
                @NonNull UserApi api
        );
    }

    private interface ResponseValidator<T> {

        boolean isValid(
                @NonNull T data
        );
    }

    private static final class RequestSession {

        private final Context context;

        private final SessionManager sessionManager;

        private final SessionManager.SessionSnapshot snapshot;

        private RequestSession(
                @NonNull Context context
        ) {
            this.context =
                    context.getApplicationContext();

            this.sessionManager =
                    new SessionManager(this.context);

            this.snapshot =
                    sessionManager.getSessionSnapshot();
        }

        private boolean isCurrent() {

            return snapshot != null
                    && snapshot.isAuthenticated()
                    && SessionManager.ROLE_ADMIN.equals(
                    snapshot.getUserRole()
            )
                    && isValidUuid(
                    snapshot.getUserId()
            )
                    && sessionManager.isCurrentSession(
                    snapshot
            );
        }
    }

    private AdminCustomerRemoteRepository() {
    }

    public static void getCustomers(
            @NonNull Context context,
            @Nullable String search,
            @Nullable String status,
            int page,
            int limit,
            @NonNull ResultCallback<
                    AdminCustomerPageResponse> callback
    ) {
        String normalizedSearch =
                normalizeOptional(search);

        String normalizedStatus =
                normalizeStatus(status);

        if (search != null
                && search.indexOf('\0') >= 0) {

            callback.onError(
                    "Từ khóa tìm kiếm chứa ký tự không hợp lệ."
            );

            return;
        }

        if (normalizedSearch != null
                && normalizedSearch.length()
                > MAX_SEARCH_LENGTH) {

            callback.onError(
                    "Từ khóa tìm kiếm không được "
                            + "vượt quá 100 ký tự."
            );

            return;
        }

        if (normalizedStatus != null
                && !isValidStatus(normalizedStatus)) {

            callback.onError(
                    "Trạng thái lọc khách hàng không hợp lệ."
            );

            return;
        }

        if (page < 1) {

            callback.onError(
                    "Số trang phải lớn hơn hoặc bằng 1."
            );

            return;
        }

        if (limit < 1 || limit > MAX_PAGE_LIMIT) {

            callback.onError(
                    "Số khách hàng mỗi trang "
                            + "phải từ 1 đến 100."
            );

            return;
        }

        RequestSession session =
                new RequestSession(context);

        fetchPage(
                session,
                normalizedSearch,
                normalizedStatus,
                page,
                limit,
                callback
        );
    }

    private static void fetchPage(
            @NonNull RequestSession session,
            @Nullable String search,
            @Nullable String status,
            int page,
            int limit,
            @NonNull ResultCallback<
                    AdminCustomerPageResponse> callback
    ) {
        execute(
                session,
                api -> api.getAdminCustomers(
                        search,
                        status,
                        page,
                        limit
                ),
                data -> isValidCustomerPage(
                        data,
                        page,
                        limit,
                        status
                ),
                false,
                callback
        );
    }

    public static void getAllCustomers(
            @NonNull Context context,
            @NonNull ResultCallback<
                    List<UserProfileResponse>> callback
    ) {
        getAllCustomers(
                context,
                null,
                STATUS_ALL,
                callback
        );
    }

    public static void getAllCustomers(
            @NonNull Context context,
            @Nullable String search,
            @Nullable String status,
            @NonNull ResultCallback<
                    List<UserProfileResponse>> callback
    ) {
        String normalizedSearch =
                normalizeOptional(search);

        String normalizedStatus =
                normalizeStatus(status);

        if (search != null
                && search.indexOf('\0') >= 0) {

            callback.onError(
                    "Từ khóa tìm kiếm không hợp lệ."
            );

            return;
        }

        if (normalizedSearch != null
                && normalizedSearch.length()
                > MAX_SEARCH_LENGTH) {

            callback.onError(
                    "Từ khóa tìm kiếm không được "
                            + "vượt quá 100 ký tự."
            );

            return;
        }

        if (normalizedStatus != null
                && !isValidStatus(normalizedStatus)) {

            callback.onError(
                    "Trạng thái lọc khách hàng không hợp lệ."
            );

            return;
        }

        RequestSession session =
                new RequestSession(context);

        List<UserProfileResponse> customers =
                new ArrayList<>();

        Set<String> customerIds =
                new HashSet<>();

        loadAllPages(
                session,
                normalizedSearch,
                normalizedStatus,
                DEFAULT_PAGE,
                -1,
                -1,
                customers,
                customerIds,
                callback
        );
    }

    private static void loadAllPages(
            @NonNull RequestSession session,
            @Nullable String search,
            @Nullable String status,
            int page,
            int expectedTotal,
            int expectedPages,
            @NonNull List<UserProfileResponse> customers,
            @NonNull Set<String> customerIds,
            @NonNull ResultCallback<
                    List<UserProfileResponse>> callback
    ) {
        if (!session.isCurrent()) {

            callback.onError(SESSION_ERROR);

            return;
        }

        fetchPage(
                session,
                search,
                status,
                page,
                MAX_PAGE_LIMIT,
                new ResultCallback<
                        AdminCustomerPageResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull AdminCustomerPageResponse data
                    ) {
                        if (!session.isCurrent()) {

                            callback.onError(SESSION_ERROR);

                            return;
                        }

                        int total =
                                data.getTotal();

                        int totalPages =
                                data.getTotalPages();

                        if (expectedTotal >= 0
                                && expectedTotal != total) {

                            callback.onError(
                                    "Danh sách khách hàng đã thay đổi "
                                            + "trong quá trình tải. "
                                            + "Vui lòng làm mới dữ liệu."
                            );

                            return;
                        }

                        if (expectedPages >= 0
                                && expectedPages != totalPages) {

                            callback.onError(
                                    "Số trang khách hàng đã thay đổi. "
                                            + "Vui lòng tải lại dữ liệu."
                            );

                            return;
                        }

                        for (UserProfileResponse customer
                                : data.getCustomers()) {

                            String id =
                                    customer.getId()
                                            .toLowerCase(Locale.ROOT);

                            if (!customerIds.add(id)) {

                                callback.onError(
                                        "Phát hiện khách hàng bị trùng "
                                                + "trong quá trình phân trang. "
                                                + "Vui lòng tải lại dữ liệu."
                                );

                                return;
                            }

                            customers.add(customer);
                        }

                        if (page < totalPages) {

                            loadAllPages(
                                    session,
                                    search,
                                    status,
                                    page + 1,
                                    total,
                                    totalPages,
                                    customers,
                                    customerIds,
                                    callback
                            );

                            return;
                        }

                        if (customers.size() != total) {

                            callback.onError(
                                    "Chưa tải đủ số lượng khách hàng "
                                            + "từ Backend."
                            );

                            return;
                        }

                        if (!session.isCurrent()) {

                            callback.onError(SESSION_ERROR);

                            return;
                        }

                        callback.onSuccess(
                                new ArrayList<>(customers)
                        );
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

    public static void getCustomerById(
            @NonNull Context context,
            @NonNull String customerId,
            @NonNull ResultCallback<
                    UserProfileResponse> callback
    ) {
        String normalizedId =
                normalizeOptional(customerId);

        if (!isValidUuid(normalizedId)) {

            callback.onError(
                    "Mã khách hàng không hợp lệ."
            );

            return;
        }

        RequestSession session =
                new RequestSession(context);

        execute(
                session,
                api -> api.getAdminCustomerById(
                        normalizedId
                ),
                customer -> isValidCustomer(customer)
                        && sameId(
                        normalizedId,
                        customer.getId()
                ),
                false,
                callback
        );
    }

    public static void updateCustomerStatus(
            @NonNull Context context,
            @NonNull String customerId,
            @NonNull String status,
            @NonNull MutationCallback<
                    UserProfileResponse> callback
    ) {
        String normalizedId =
                normalizeOptional(customerId);

        String normalizedStatus =
                normalizeStatus(status);

        if (!isValidUuid(normalizedId)) {

            callback.onError(
                    "Mã khách hàng không hợp lệ."
            );

            return;
        }

        if (!isValidStatus(normalizedStatus)) {

            callback.onError(
                    "Trạng thái tài khoản phải là "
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

        RequestSession session =
                new RequestSession(context);

        execute(
                session,
                api -> api.updateCustomerStatus(
                        normalizedId,
                        request
                ),
                customer -> isValidCustomer(customer)
                        && sameId(
                        normalizedId,
                        customer.getId()
                )
                        && normalizedStatus.equals(
                        customer.getStatus()
                ),
                true,
                callback
        );
    }

    public static void activateCustomer(
            @NonNull Context context,
            @NonNull String customerId,
            @NonNull MutationCallback<
                    UserProfileResponse> callback
    ) {
        updateCustomerStatus(
                context,
                customerId,
                STATUS_ACTIVE,
                callback
        );
    }

    public static void deactivateCustomer(
            @NonNull Context context,
            @NonNull String customerId,
            @NonNull MutationCallback<
                    UserProfileResponse> callback
    ) {
        updateCustomerStatus(
                context,
                customerId,
                STATUS_INACTIVE,
                callback
        );
    }

    private static <T> void execute(
            @NonNull RequestSession session,
            @NonNull RequestFactory<T> requestFactory,
            @NonNull ResponseValidator<T> validator,
            boolean mutation,
            @NonNull ResultCallback<T> callback
    ) {
        if (!session.isCurrent()) {

            callback.onError(
                    "Phiên đăng nhập không hợp lệ "
                            + "hoặc tài khoản không có quyền ADMIN."
            );

            return;
        }

        Call<ApiResponse<T>> request;

        try {

            UserApi api =
                    RetrofitClient
                            .getAuthenticatedInstance(
                                    session.context
                            )
                            .create(UserApi.class);

            request =
                    requestFactory.create(api);

            request.request();

        } catch (RuntimeException exception) {

            callback.onError(
                    "Không thể khởi tạo yêu cầu khách hàng."
            );

            return;
        }

        if (!session.isCurrent()) {

            request.cancel();

            callback.onError(SESSION_ERROR);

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
                                        getHttpError(response);

                                if (!session.isCurrent()) {

                                    reportFailure(
                                            mutation,
                                            SESSION_ERROR,
                                            callback
                                    );

                                    return;
                                }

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

                            ApiResponse<T> body =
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
                                                "Không thể thực hiện "
                                                        + "yêu cầu khách hàng."
                                        ),
                                        callback
                                );

                                return;
                            }

                            T data =
                                    body.getData();

                            if (data == null) {

                                reportFailure(
                                        mutation,
                                        "Dữ liệu khách hàng không tồn tại.",
                                        callback
                                );

                                return;
                            }

                            boolean valid;

                            try {

                                valid =
                                        validator.isValid(data);

                            } catch (RuntimeException exception) {

                                valid = false;
                            }

                            if (!valid) {

                                reportFailure(
                                        mutation,
                                        "Dữ liệu trả về không hợp lệ "
                                                + "hoặc không khớp yêu cầu.",
                                        callback
                                );

                                return;
                            }

                            if (!session.isCurrent()) {

                                reportFailure(
                                        mutation,
                                        SESSION_ERROR,
                                        callback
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

                            if (throwable instanceof
                                    RetrofitClient.SessionRequestException) {

                                String message =
                                        getSessionRequestError(
                                                (RetrofitClient
                                                        .SessionRequestException)
                                                        throwable
                                        );

                                reportFailure(
                                        mutation,
                                        message,
                                        callback
                                );

                                return;
                            }

                            if (throwable instanceof JsonParseException) {

                                reportFailure(
                                        mutation,
                                        "Không thể xử lý dữ liệu "
                                                + "khách hàng từ Backend.",
                                        callback
                                );

                                return;
                            }

                            reportFailure(
                                    mutation,
                                    "Không thể kết nối đến Backend. "
                                            + "Vui lòng kiểm tra kết nối mạng.",
                                    callback
                            );
                        }
                    }
            );

        } catch (RuntimeException exception) {

            reportFailure(
                    mutation,
                    "Không thể thực hiện yêu cầu khách hàng.",
                    callback
            );
        }
    }

    private static <T> void reportFailure(
            boolean mutation,
            @NonNull String message,
            @NonNull ResultCallback<T> callback
    ) {
        if (mutation) {

            callback.onUnknownResult(
                    message
                            + "\n\nChưa xác định được kết quả "
                            + "cập nhật tài khoản. "
                            + "Vui lòng tải lại thông tin "
                            + "trước khi thực hiện thao tác tiếp theo."
            );

        } else {

            callback.onError(message);
        }
    }

    private static boolean isDefiniteHttpRejection(
            int code
    ) {
        return code == 400
                || code == 401
                || code == 403
                || code == 404
                || code == 405
                || code == 409
                || code == 422;
    }

    public static boolean isValidCustomer(
            @Nullable UserProfileResponse customer
    ) {
        return customer != null
                && isValidUuid(customer.getId())
                && SessionManager.ROLE_CUSTOMER.equals(
                customer.getRole()
        )
                && isValidStatus(
                customer.getStatus()
        )
                && normalizeOptional(
                customer.getFullName()
        ) != null
                && normalizeOptional(
                customer.getEmail()
        ) != null;
    }

    public static boolean isValidStatus(
            @Nullable String status
    ) {
        return STATUS_ACTIVE.equals(status)
                || STATUS_INACTIVE.equals(status);
    }

    private static boolean isValidCustomerPage(
            @Nullable AdminCustomerPageResponse data,
            int expectedPage,
            int expectedLimit,
            @Nullable String expectedStatus
    ) {
        if (data == null
                || !data.isValid()
                || data.getPage() != expectedPage
                || data.getLimit() != expectedLimit) {

            return false;
        }

        int calculatedPages =
                (int) (
                        (data.getTotal()
                                + (long) expectedLimit
                                - 1L)
                                / expectedLimit
                );

        if (data.getTotalPages() != calculatedPages) {

            return false;
        }

        long offset =
                (expectedPage - 1L)
                        * expectedLimit;

        long remaining =
                Math.max(
                        0L,
                        data.getTotal() - offset
                );

        int expectedSize =
                (int) Math.min(
                        expectedLimit,
                        remaining
                );

        if (data.getCustomers().size()
                != expectedSize) {

            return false;
        }

        Set<String> ids =
                new HashSet<>();

        for (UserProfileResponse customer
                : data.getCustomers()) {

            if (!isValidCustomer(customer)) {

                return false;
            }

            if (expectedStatus != null
                    && !expectedStatus.equals(
                    customer.getStatus()
            )) {

                return false;
            }

            String id =
                    customer.getId()
                            .toLowerCase(Locale.ROOT);

            if (!ids.add(id)) {

                return false;
            }
        }

        return true;
    }

    @NonNull
    private static String getHttpError(
            @NonNull Response<?> response
    ) {
        int code =
                response.code();

        String backendMessage =
                readBackendErrorMessage(response);

        if (code >= 500) {

            return "Máy chủ đang gặp sự cố "
                    + "(HTTP " + code + ").";
        }

        switch (code) {

            case 400:
            case 422:

                return displayMessage(
                        backendMessage,
                        "Thông tin khách hàng không hợp lệ."
                );

            case 401:

                return "Phiên đăng nhập đã hết hạn. "
                        + "Vui lòng đăng nhập lại.";

            case 403:

                return "Tài khoản không có quyền "
                        + "quản lý khách hàng.";

            case 404:

                return displayMessage(
                        backendMessage,
                        "Không tìm thấy khách hàng."
                );

            case 405:

                return "Backend không hỗ trợ phương thức này.";

            case 409:

                return displayMessage(
                        backendMessage,
                        "Dữ liệu khách hàng đang có xung đột."
                );

            case 429:

                return "Bạn đang gửi quá nhiều yêu cầu. "
                        + "Vui lòng thử lại sau.";

            default:

                return displayMessage(
                        backendMessage,
                        "Không thể thực hiện yêu cầu "
                                + "(HTTP " + code + ")."
                );
        }
    }

    @NonNull
    private static String getSessionRequestError(
            @NonNull RetrofitClient.SessionRequestException exception
    ) {
        switch (exception.getReason()) {

            case SESSION_CHANGED:

                return SESSION_ERROR;

            case REFRESH_NETWORK_ERROR:

                return "Không thể làm mới phiên đăng nhập "
                        + "do lỗi kết nối mạng.";

            case REFRESH_RATE_LIMITED:

                return "Đã gửi quá nhiều yêu cầu xác thực. "
                        + "Vui lòng thử lại sau.";

            case REFRESH_SERVER_ERROR:

                return "Máy chủ xác thực đang gặp sự cố.";

            case REFRESH_INVALID_RESPONSE:

                return "Dữ liệu xác thực trả về không hợp lệ.";

            case REFRESH_STORAGE_ERROR:

                return "Không thể lưu thông tin phiên đăng nhập.";

            case REFRESH_HTTP_ERROR:

                return "Không thể làm mới phiên đăng nhập.";

            default:

                return "Không thể xác thực yêu cầu.";
        }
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
                    new JSONObject(
                            body.string()
                    );

            return normalizeOptional(
                    json.optString(
                            "message",
                            ""
                    )
            );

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
                normalizeOptional(message);

        if (normalized == null) {

            return fallback;
        }

        switch (normalized.toLowerCase(Locale.ROOT)) {

            case "cannot deactivate customer while active bookings remain":

                return "Không thể vô hiệu hóa tài khoản "
                        + "vì khách hàng vẫn còn lịch hẹn "
                        + "chưa kết thúc.";

            case "customer not found":

                return "Không tìm thấy khách hàng.";

            case "invalid customer id":

                return "Mã khách hàng không hợp lệ.";

            case "invalid customer filters":

                return "Bộ lọc khách hàng không hợp lệ.";

            case "invalid customer status":
            case "status must be active or inactive":

                return "Trạng thái tài khoản không hợp lệ.";

            case "customer status is required":

                return "Vui lòng chọn trạng thái tài khoản.";

            case "search keyword cannot exceed 100 characters":

                return "Từ khóa tìm kiếm không được "
                        + "vượt quá 100 ký tự.";

            case "invalid page number":

                return "Số trang không hợp lệ.";

            case "invalid page limit":
            case "page limit must be between 1 and 100":

                return "Số khách hàng mỗi trang "
                        + "phải từ 1 đến 100.";

            case "validation failed":

                return "Dữ liệu yêu cầu không hợp lệ.";

            case "authentication is required":
            case "authentication required":

                return "Vui lòng đăng nhập để tiếp tục.";

            case "access denied":

                return "Tài khoản không có quyền "
                        + "thực hiện chức năng này.";

            default:

                return normalized;
        }
    }

    @Nullable
    private static String normalizeStatus(
            @Nullable String status
    ) {
        String normalized =
                normalizeOptional(status);

        if (normalized == null) {

            return null;
        }

        normalized =
                normalized.toUpperCase(Locale.ROOT);

        return STATUS_ALL.equals(normalized)
                ? null
                : normalized;
    }

    @Nullable
    private static String normalizeOptional(
            @Nullable String value
    ) {
        if (value == null
                || value.trim().isEmpty()) {

            return null;
        }

        return value.trim();
    }

    public static boolean isValidUuid(
            @Nullable String value
    ) {
        return value != null
                && UUID_PATTERN.matcher(value).matches();
    }

    private static boolean sameId(
            @Nullable String first,
            @Nullable String second
    ) {
        return isValidUuid(first)
                && isValidUuid(second)
                && first.equalsIgnoreCase(second);
    }
}