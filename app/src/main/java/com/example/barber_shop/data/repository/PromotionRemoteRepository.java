
package com.example.barber_shop.data.repository;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.api.PromotionApi;
import com.example.barber_shop.data.remote.client.RetrofitClient;
import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.MyPromotionsResponse;
import com.example.barber_shop.data.remote.dto.response.PromotionPreviewResponse;
import com.example.barber_shop.data.remote.dto.response.PromotionResponse;

import org.json.JSONObject;

import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.regex.Pattern;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public final class PromotionRemoteRepository {

    private static final Pattern UUID_PATTERN = Pattern.compile(
            "^[0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}$"
    );

    private static final Pattern DATE_PATTERN = Pattern.compile(
            "^\\d{4}-\\d{2}-\\d{2}$"
    );

    public interface PublicPromotionsCallback {
        void onSuccess(
                @NonNull List<PromotionResponse> promotions
        );

        void onError(
                @NonNull String message
        );
    }

    public interface MyPromotionsCallback {
        void onSuccess(
                @NonNull MyPromotionsResponse response
        );

        void onError(
                @NonNull String message
        );
    }

    public interface PromotionPreviewCallback {
        void onSuccess(
                @NonNull PromotionPreviewResponse response
        );

        void onError(
                @NonNull String message
        );
    }

    private interface ResultHandler<T> {
        void onSuccess(
                @NonNull T data
        );

        void onError(
                @NonNull String message
        );
    }

    private PromotionRemoteRepository() {
    }

    public static void getPublicPromotions(
            @NonNull PublicPromotionsCallback callback
    ) {
        try {
            PromotionApi promotionApi = RetrofitClient
                    .getInstance()
                    .create(PromotionApi.class);

            executeRequest(
                    promotionApi.getPublicPromotions(),
                    null,
                    null,
                    new ResultHandler<List<PromotionResponse>>() {

                        @Override
                        public void onSuccess(
                                @NonNull List<PromotionResponse> data
                        ) {
                            List<PromotionResponse> promotions =
                                    new ArrayList<>();

                            for (PromotionResponse promotion : data) {
                                if (promotion != null) {
                                    promotions.add(promotion);
                                }
                            }

                            callback.onSuccess(promotions);
                        }

                        @Override
                        public void onError(
                                @NonNull String message
                        ) {
                            callback.onError(message);
                        }
                    }
            );

        } catch (RuntimeException exception) {
            callback.onError(
                    "Không thể khởi tạo yêu cầu lấy danh sách khuyến mãi."
            );
        }
    }

    public static void getMyPromotions(
            @NonNull Context context,
            @NonNull MyPromotionsCallback callback
    ) {
        SessionManager sessionManager =
                new SessionManager(
                        context.getApplicationContext()
                );

        String sessionError =
                getCustomerSessionError(sessionManager);

        if (sessionError != null) {
            callback.onError(sessionError);
            return;
        }

        String expectedUserId =
                sessionManager.getUserId();

        try {
            PromotionApi promotionApi =
                    getAuthenticatedPromotionApi(context);

            executeRequest(
                    promotionApi.getMyPromotions(),
                    sessionManager,
                    expectedUserId,
                    new ResultHandler<MyPromotionsResponse>() {

                        @Override
                        public void onSuccess(
                                @NonNull MyPromotionsResponse data
                        ) {
                            callback.onSuccess(data);
                        }

                        @Override
                        public void onError(
                                @NonNull String message
                        ) {
                            callback.onError(message);
                        }
                    }
            );

        } catch (RuntimeException exception) {
            callback.onError(
                    "Không thể khởi tạo yêu cầu lấy ưu đãi dành cho bạn."
            );
        }
    }

    public static void previewPromotion(
            @NonNull Context context,
            @Nullable String serviceId,
            @Nullable String appointmentDate,
            @NonNull PromotionPreviewCallback callback
    ) {
        SessionManager sessionManager =
                new SessionManager(
                        context.getApplicationContext()
                );

        String sessionError =
                getCustomerSessionError(sessionManager);

        if (sessionError != null) {
            callback.onError(sessionError);
            return;
        }

        if (!isValidUuid(serviceId)) {
            callback.onError(
                    "Mã dịch vụ không đúng định dạng UUID."
            );
            return;
        }

        if (!isValidDate(appointmentDate)) {
            callback.onError(
                    "Ngày đặt lịch phải có định dạng YYYY-MM-DD và là ngày hợp lệ."
            );
            return;
        }

        Map<String, String> requestBody =
                new HashMap<>();

        requestBody.put(
                "serviceId",
                serviceId.trim()
        );

        requestBody.put(
                "appointmentDate",
                appointmentDate.trim()
        );

        String expectedUserId =
                sessionManager.getUserId();

        try {
            PromotionApi promotionApi =
                    getAuthenticatedPromotionApi(context);

            executeRequest(
                    promotionApi.previewPromotion(requestBody),
                    sessionManager,
                    expectedUserId,
                    new ResultHandler<PromotionPreviewResponse>() {

                        @Override
                        public void onSuccess(
                                @NonNull PromotionPreviewResponse data
                        ) {
                            callback.onSuccess(data);
                        }

                        @Override
                        public void onError(
                                @NonNull String message
                        ) {
                            callback.onError(message);
                        }
                    }
            );

        } catch (RuntimeException exception) {
            callback.onError(
                    "Không thể khởi tạo yêu cầu xem trước giá khuyến mãi."
            );
        }
    }

    @NonNull
    private static PromotionApi getAuthenticatedPromotionApi(
            @NonNull Context context
    ) {
        return RetrofitClient
                .getAuthenticatedInstance(
                        context.getApplicationContext()
                )
                .create(PromotionApi.class);
    }

    private static <T> void executeRequest(
            @NonNull Call<ApiResponse<T>> request,
            @Nullable SessionManager sessionManager,
            @Nullable String expectedUserId,
            @NonNull ResultHandler<T> handler
    ) {
        request.enqueue(new Callback<ApiResponse<T>>() {

            @Override
            public void onResponse(
                    @NonNull Call<ApiResponse<T>> call,
                    @NonNull Response<ApiResponse<T>> response
            ) {
                if (!isSameSession(
                        sessionManager,
                        expectedUserId
                )) {
                    handler.onError(
                            "Phiên đăng nhập đã thay đổi. Vui lòng tải lại dữ liệu."
                    );
                    return;
                }

                if (!response.isSuccessful()) {
                    handler.onError(
                            getHttpError(response)
                    );
                    return;
                }

                ApiResponse<T> body =
                        response.body();

                if (body == null) {
                    handler.onError(
                            "Backend không trả về dữ liệu hợp lệ."
                    );
                    return;
                }

                if (!body.isSuccess()) {
                    handler.onError(
                            getResponseMessage(
                                    body.getMessage(),
                                    "Không thể xử lý yêu cầu khuyến mãi."
                            )
                    );
                    return;
                }

                T data = body.getData();

                if (data == null) {
                    handler.onError(
                            "Dữ liệu khuyến mãi từ Backend không hợp lệ."
                    );
                    return;
                }

                handler.onSuccess(data);
            }

            @Override
            public void onFailure(
                    @NonNull Call<ApiResponse<T>> call,
                    @NonNull Throwable throwable
            ) {
                if (!isSameSession(
                        sessionManager,
                        expectedUserId
                )) {
                    handler.onError(
                            "Phiên đăng nhập đã thay đổi. Vui lòng tải lại dữ liệu."
                    );
                    return;
                }

                if (call.isCanceled()) {
                    handler.onError(
                            "Yêu cầu đã bị hủy."
                    );
                    return;
                }

                handler.onError(
                        "Không thể kết nối đến Backend. Vui lòng kiểm tra kết nối mạng và thử lại."
                );
            }
        });
    }

    @Nullable
    private static String getCustomerSessionError(
            @NonNull SessionManager sessionManager
    ) {
        if (!sessionManager.isLoggedIn()) {
            return "Vui lòng đăng nhập để xem ưu đãi dành cho bạn.";
        }

        if (!sessionManager.isCustomer()) {
            return "Chức năng này chỉ dành cho tài khoản Customer.";
        }

        if (isBlank(sessionManager.getUserId())
                || !sessionManager.hasAuthenticatedSession()) {
            return "Phiên đăng nhập không còn hợp lệ. Vui lòng đăng nhập lại.";
        }

        return null;
    }

    private static boolean isSameSession(
            @Nullable SessionManager sessionManager,
            @Nullable String expectedUserId
    ) {
        if (sessionManager == null) {
            return true;
        }

        return expectedUserId != null
                && sessionManager.isCustomer()
                && expectedUserId.equals(
                sessionManager.getUserId()
        );
    }

    @NonNull
    private static String getHttpError(
            @NonNull Response<?> response
    ) {
        int statusCode = response.code();

        if (statusCode == 401) {
            return "Phiên đăng nhập đã hết hạn hoặc không còn hợp lệ. Vui lòng đăng nhập lại.";
        }

        if (statusCode == 403) {
            return "Tài khoản không có quyền sử dụng chức năng này.";
        }

        if (statusCode == 404) {
            return "Không tìm thấy dịch vụ hoặc khuyến mãi được yêu cầu.";
        }

        if (statusCode == 429) {
            return "Bạn đang gửi quá nhiều yêu cầu. Vui lòng thử lại sau.";
        }

        if (statusCode >= 500) {
            return "Máy chủ đang gặp sự cố. Vui lòng thử lại sau.";
        }

        String backendMessage =
                getBackendErrorMessage(response);

        if (!isBlank(backendMessage)) {
            return backendMessage;
        }

        if (statusCode == 400 || statusCode == 422) {
            return "Thông tin yêu cầu không hợp lệ. Vui lòng kiểm tra lại.";
        }

        if (statusCode == 409) {
            return "Không thể áp dụng khuyến mãi do dữ liệu hiện tại không phù hợp.";
        }

        return "Yêu cầu không thành công (HTTP "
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

        try {
            JSONObject json = new JSONObject(
                    errorBody.string()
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

    @NonNull
    private static String getResponseMessage(
            @Nullable String message,
            @NonNull String fallback
    ) {
        String normalized =
                normalizeOptional(message);

        return normalized != null
                ? normalized
                : fallback;
    }

    private static boolean isValidUuid(
            @Nullable String value
    ) {
        return value != null
                && UUID_PATTERN.matcher(
                value.trim()
        ).matches();
    }

    private static boolean isValidDate(
            @Nullable String value
    ) {
        if (value == null) {
            return false;
        }

        String normalized = value.trim();

        if (!DATE_PATTERN.matcher(normalized).matches()) {
            return false;
        }

        try {
            int year = Integer.parseInt(
                    normalized.substring(0, 4)
            );

            if (year < 1) {
                return false;
            }

            SimpleDateFormat dateFormat =
                    new SimpleDateFormat(
                            "yyyy-MM-dd",
                            Locale.US
                    );

            dateFormat.setLenient(false);

            dateFormat.setTimeZone(
                    TimeZone.getTimeZone("UTC")
            );

            ParsePosition position =
                    new ParsePosition(0);

            java.util.Date parsedDate =
                    dateFormat.parse(
                            normalized,
                            position
                    );

            return parsedDate != null
                    && position.getIndex() == normalized.length()
                    && normalized.equals(
                    dateFormat.format(parsedDate)
            );

        } catch (RuntimeException exception) {
            return false;
        }
    }

    @Nullable
    private static String normalizeOptional(
            @Nullable String value
    ) {
        if (isBlank(value)) {
            return null;
        }

        return value.trim();
    }

    private static boolean isBlank(
            @Nullable String value
    ) {
        return value == null
                || value.trim().isEmpty();
    }
}
