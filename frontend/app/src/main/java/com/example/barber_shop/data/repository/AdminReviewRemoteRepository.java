package com.example.barber_shop.data.repository;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.api.ReviewApi;
import com.example.barber_shop.data.remote.client.RetrofitClient;
import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.ReviewResponse;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public final class AdminReviewRemoteRepository {

    public static final String STATUS_ALL = "ALL";

    public static final String STATUS_VISIBLE =
            ReviewResponse.STATUS_VISIBLE;

    public static final String STATUS_HIDDEN =
            ReviewResponse.STATUS_HIDDEN;

    public static final int MIN_RATING =
            ReviewResponse.MIN_RATING;

    public static final int MAX_RATING =
            ReviewResponse.MAX_RATING;

    public static final int MAX_MODERATION_REASON_LENGTH =
            ReviewResponse.MAX_MODERATION_REASON_LENGTH;

    private static final String SESSION_ERROR =
            "Phiên đăng nhập đã thay đổi hoặc hết hạn. "
                    + "Vui lòng đăng nhập lại.";

    private AdminReviewRemoteRepository() {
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

    private interface RequestFactory<R> {

        Call<ApiResponse<R>> create(
                @NonNull ReviewApi api
        );
    }

    private interface ResponseParser<R, T> {

        T parse(
                @NonNull R data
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
                    && ReviewResponse.isValidUuid(
                    snapshot.getUserId()
            )
                    && sessionManager.isCurrentSession(
                    snapshot
            );
        }

        @Nullable
        private String getUserId() {

            return snapshot == null
                    ? null
                    : snapshot.getUserId();
        }
    }

    public static void getAllReviews(
            @NonNull Context context,
            @NonNull ResultCallback<
                    List<ReviewResponse>> callback
    ) {
        getReviews(
                context,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                callback
        );
    }

    public static void getReviews(
            @NonNull Context context,
            @Nullable String bookingId,
            @Nullable String customerId,
            @Nullable String barberId,
            @Nullable String branchId,
            @Nullable String serviceId,
            @Nullable String status,
            @Nullable Integer rating,
            @NonNull ResultCallback<
                    List<ReviewResponse>> callback
    ) {
        String normalizedBookingId =
                normalizeFilterId(bookingId);

        String normalizedCustomerId =
                normalizeFilterId(customerId);

        String normalizedBarberId =
                normalizeFilterId(barberId);

        String normalizedBranchId =
                normalizeFilterId(branchId);

        String normalizedServiceId =
                normalizeFilterId(serviceId);

        String normalizedStatus =
                normalizeStatus(status);

        if (!isValidOptionalId(normalizedBookingId)) {

            callback.onError(
                    "Mã lịch hẹn không hợp lệ."
            );

            return;
        }

        if (!isValidOptionalId(normalizedCustomerId)) {

            callback.onError(
                    "Mã khách hàng không hợp lệ."
            );

            return;
        }

        if (!isValidOptionalId(normalizedBarberId)) {

            callback.onError(
                    "Mã Barber không hợp lệ."
            );

            return;
        }

        if (!isValidOptionalId(normalizedBranchId)) {

            callback.onError(
                    "Mã chi nhánh không hợp lệ."
            );

            return;
        }

        if (!isValidOptionalId(normalizedServiceId)) {

            callback.onError(
                    "Mã dịch vụ không hợp lệ."
            );

            return;
        }

        if (normalizedStatus != null
                && !isValidStatus(normalizedStatus)) {

            callback.onError(
                    "Trạng thái đánh giá không hợp lệ."
            );

            return;
        }

        if (rating != null && !isValidRating(rating)) {

            callback.onError(
                    "Điểm đánh giá phải từ 1 đến 5 sao."
            );

            return;
        }

        RequestSession session =
                new RequestSession(context);

        execute(
                session,
                api -> api.getAdminReviews(
                        normalizedBookingId,
                        normalizedCustomerId,
                        normalizedBarberId,
                        normalizedBranchId,
                        normalizedServiceId,
                        normalizedStatus,
                        rating
                ),
                data -> parseReviewList(
                        data,
                        normalizedBookingId,
                        normalizedCustomerId,
                        normalizedBarberId,
                        normalizedBranchId,
                        normalizedServiceId,
                        normalizedStatus,
                        rating
                ),
                false,
                callback
        );
    }

    @NonNull
    private static List<ReviewResponse> parseReviewList(
            @NonNull JsonArray data,
            @Nullable String bookingId,
            @Nullable String customerId,
            @Nullable String barberId,
            @Nullable String branchId,
            @Nullable String serviceId,
            @Nullable String status,
            @Nullable Integer rating
    ) {
        List<ReviewResponse> reviews =
                new ArrayList<>();

        Set<String> reviewIds =
                new HashSet<>();

        Set<String> bookingIds =
                new HashSet<>();

        for (JsonElement element : data) {

            if (element == null
                    || !element.isJsonObject()) {

                throw new IllegalArgumentException(
                        "Dữ liệu danh sách đánh giá không hợp lệ."
                );
            }

            ReviewResponse review =
                    ReviewResponse.fromJson(
                            element.getAsJsonObject()
                    );

            if (!isValidReview(review)) {

                throw new IllegalArgumentException(
                        "Dữ liệu đánh giá không hợp lệ."
                );
            }

            if (!matchesFilters(
                    review,
                    bookingId,
                    customerId,
                    barberId,
                    branchId,
                    serviceId,
                    status,
                    rating
            )) {

                throw new IllegalArgumentException(
                        "Đánh giá trả về không khớp bộ lọc."
                );
            }

            String reviewId =
                    review.getId()
                            .toLowerCase(Locale.ROOT);

            String reviewBookingId =
                    review.getBookingId()
                            .toLowerCase(Locale.ROOT);

            if (!reviewIds.add(reviewId)) {

                throw new IllegalArgumentException(
                        "Phát hiện mã đánh giá bị trùng."
                );
            }

            if (!bookingIds.add(reviewBookingId)) {

                throw new IllegalArgumentException(
                        "Phát hiện nhiều đánh giá "
                                + "cho cùng một lịch hẹn."
                );
            }

            reviews.add(review);
        }

        return reviews;
    }

    private static boolean matchesFilters(
            @NonNull ReviewResponse review,
            @Nullable String bookingId,
            @Nullable String customerId,
            @Nullable String barberId,
            @Nullable String branchId,
            @Nullable String serviceId,
            @Nullable String status,
            @Nullable Integer rating
    ) {
        return matchesOptionalId(
                bookingId,
                review.getBookingId()
        )
                && matchesOptionalId(
                customerId,
                review.getCustomerId()
        )
                && matchesOptionalId(
                barberId,
                review.getBarberId()
        )
                && matchesOptionalId(
                branchId,
                review.getBranchId()
        )
                && matchesOptionalId(
                serviceId,
                review.getServiceId()
        )
                && (status == null
                || status.equals(
                review.getStatus()
        ))
                && (rating == null
                || rating == review.getRating());
    }

    public static void getReviewById(
            @NonNull Context context,
            @NonNull String reviewId,
            @NonNull ResultCallback<
                    ReviewResponse> callback
    ) {
        String normalizedId =
                normalizeOptional(reviewId);

        if (!ReviewResponse.isValidUuid(normalizedId)) {

            callback.onError(
                    "Mã đánh giá không hợp lệ."
            );

            return;
        }

        RequestSession session =
                new RequestSession(context);

        execute(
                session,
                api -> api.getAdminReviewById(
                        normalizedId
                ),
                data -> parseReview(
                        data,
                        normalizedId
                ),
                false,
                callback
        );
    }

    @NonNull
    private static ReviewResponse parseReview(
            @NonNull JsonObject data,
            @NonNull String expectedId
    ) {
        ReviewResponse review =
                ReviewResponse.fromJson(data);

        if (!isValidReview(review)
                || !review.matchesId(expectedId)) {

            throw new IllegalArgumentException(
                    "Dữ liệu đánh giá không khớp yêu cầu."
            );
        }

        return review;
    }

    public static void moderateReview(
            @NonNull Context context,
            @NonNull String reviewId,
            @NonNull String status,
            @Nullable String reason,
            @NonNull MutationCallback<
                    ReviewResponse> callback
    ) {
        String normalizedId =
                normalizeOptional(reviewId);

        String normalizedStatus =
                normalizeStatus(status);

        String normalizedReason =
                normalizeOptional(reason);

        if (!ReviewResponse.isValidUuid(normalizedId)) {

            callback.onError(
                    "Mã đánh giá không hợp lệ."
            );

            return;
        }

        if (!isValidStatus(normalizedStatus)) {

            callback.onError(
                    "Trạng thái kiểm duyệt phải là "
                            + "VISIBLE hoặc HIDDEN."
            );

            return;
        }

        if (reason != null
                && reason.indexOf('\0') >= 0) {

            callback.onError(
                    "Lý do kiểm duyệt chứa ký tự "
                            + "không hợp lệ."
            );

            return;
        }

        if (normalizedReason != null
                && normalizedReason.length()
                > MAX_MODERATION_REASON_LENGTH) {

            callback.onError(
                    "Lý do kiểm duyệt không được "
                            + "vượt quá 500 ký tự."
            );

            return;
        }

        if (STATUS_HIDDEN.equals(normalizedStatus)
                && normalizedReason == null) {

            callback.onError(
                    "Vui lòng nhập lý do ẩn đánh giá."
            );

            return;
        }

        Map<String, String> request =
                new HashMap<>();

        request.put(
                "status",
                normalizedStatus
        );

        if (normalizedReason != null) {

            request.put(
                    "reason",
                    normalizedReason
            );
        }

        RequestSession session =
                new RequestSession(context);

        execute(
                session,
                api -> api.moderateAdminReview(
                        normalizedId,
                        request
                ),
                data -> parseModerationResult(
                        data,
                        normalizedId,
                        normalizedStatus,
                        normalizedReason,
                        session.getUserId()
                ),
                true,
                callback
        );
    }

    @NonNull
    private static ReviewResponse parseModerationResult(
            @NonNull JsonObject data,
            @NonNull String expectedId,
            @NonNull String expectedStatus,
            @Nullable String expectedReason,
            @Nullable String expectedAdminId
    ) {
        ReviewResponse review =
                parseReview(
                        data,
                        expectedId
                );

        if (!expectedStatus.equals(
                review.getStatus()
        )) {

            throw new IllegalArgumentException(
                    "Trạng thái đánh giá trả về "
                            + "không khớp yêu cầu."
            );
        }

        if (!Objects.equals(
                expectedReason,
                normalizeOptional(
                        review.getModerationReason()
                )
        )) {

            throw new IllegalArgumentException(
                    "Lý do kiểm duyệt trả về "
                            + "không khớp yêu cầu."
            );
        }

        if (!sameId(
                expectedAdminId,
                review.getModeratedByUserId()
        )) {

            throw new IllegalArgumentException(
                    "Thông tin người kiểm duyệt "
                            + "không khớp tài khoản ADMIN."
            );
        }

        if (!review.hasModeratedAt()) {

            throw new IllegalArgumentException(
                    "Thiếu thời gian kiểm duyệt hợp lệ."
            );
        }

        return review;
    }

    public static void hideReview(
            @NonNull Context context,
            @NonNull String reviewId,
            @NonNull String reason,
            @NonNull MutationCallback<
                    ReviewResponse> callback
    ) {
        moderateReview(
                context,
                reviewId,
                STATUS_HIDDEN,
                reason,
                callback
        );
    }

    public static void restoreReview(
            @NonNull Context context,
            @NonNull String reviewId,
            @Nullable String reason,
            @NonNull MutationCallback<
                    ReviewResponse> callback
    ) {
        moderateReview(
                context,
                reviewId,
                STATUS_VISIBLE,
                reason,
                callback
        );
    }

    private static <R, T> void execute(
            @NonNull RequestSession session,
            @NonNull RequestFactory<R> requestFactory,
            @NonNull ResponseParser<R, T> parser,
            boolean mutation,
            @NonNull ResultCallback<T> callback
    ) {
        if (!session.isCurrent()) {

            callback.onError(
                    "Bạn cần đăng nhập bằng tài khoản "
                            + "ADMIN để quản lý đánh giá."
            );

            return;
        }

        Call<ApiResponse<R>> request;

        try {

            ReviewApi api =
                    RetrofitClient
                            .getAuthenticatedInstance(
                                    session.context
                            )
                            .create(ReviewApi.class);

            request =
                    requestFactory.create(api);

            request.request();

        } catch (RuntimeException exception) {

            callback.onError(
                    "Không thể khởi tạo yêu cầu đánh giá."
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
                    new Callback<ApiResponse<R>>() {

                        @Override
                        public void onResponse(
                                @NonNull Call<ApiResponse<R>> call,
                                @NonNull Response<ApiResponse<R>> response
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

                            ApiResponse<R> body =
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
                                                        + "yêu cầu đánh giá."
                                        ),
                                        callback
                                );

                                return;
                            }

                            R data = body.getData();

                            if (data == null) {

                                reportFailure(
                                        mutation,
                                        "Dữ liệu đánh giá không tồn tại.",
                                        callback
                                );

                                return;
                            }

                            T result;

                            try {

                                result =
                                        parser.parse(data);

                                if (result == null) {

                                    throw new IllegalArgumentException(
                                            "Không thể đọc dữ liệu đánh giá."
                                    );
                                }

                            } catch (RuntimeException exception) {

                                reportFailure(
                                        mutation,
                                        "Dữ liệu đánh giá trả về "
                                                + "không hợp lệ "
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

                            callback.onSuccess(result);
                        }

                        @Override
                        public void onFailure(
                                @NonNull Call<ApiResponse<R>> call,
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

        } catch (RuntimeException exception) {

            reportFailure(
                    mutation,
                    "Không thể thực hiện yêu cầu đánh giá.",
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
                            + "kiểm duyệt đánh giá. "
                            + "Vui lòng tải lại thông tin "
                            + "trước khi thực hiện "
                            + "thao tác tiếp theo."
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

    @NonNull
    private static String getHttpError(
            @NonNull Response<?> response
    ) {
        int code = response.code();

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
                        "Thông tin đánh giá không hợp lệ."
                );

            case 401:

                return "Phiên đăng nhập đã hết hạn. "
                        + "Vui lòng đăng nhập lại.";

            case 403:

                return "Tài khoản không có quyền "
                        + "quản lý đánh giá.";

            case 404:

                return displayMessage(
                        backendMessage,
                        "Không tìm thấy đánh giá."
                );

            case 405:

                return "Backend không hỗ trợ "
                        + "phương thức yêu cầu này.";

            case 409:

                return displayMessage(
                        backendMessage,
                        "Trạng thái đánh giá đã thay đổi. "
                                + "Vui lòng tải lại dữ liệu."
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
    private static String getFailureMessage(
            @NonNull Throwable throwable
    ) {
        if (throwable instanceof
                RetrofitClient.SessionRequestException) {

            RetrofitClient.SessionRequestException exception =
                    (RetrofitClient.SessionRequestException)
                            throwable;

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

                    return "Dữ liệu xác thực trả về "
                            + "không hợp lệ.";

                case REFRESH_STORAGE_ERROR:

                    return "Không thể lưu phiên đăng nhập mới.";

                case REFRESH_HTTP_ERROR:

                    return "Không thể làm mới phiên đăng nhập. "
                            + "HTTP "
                            + exception.getHttpStatusCode();

                default:

                    return "Không thể xác thực yêu cầu.";
            }
        }

        if (throwable instanceof IOException) {

            return "Không thể kết nối đến Backend. "
                    + "Vui lòng kiểm tra mạng và máy chủ.";
        }

        return "Đã xảy ra lỗi khi xử lý "
                + "dữ liệu đánh giá từ Backend.";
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

            case "review not found":

                return "Không tìm thấy đánh giá.";

            case "review already has the requested status":

                return "Đánh giá đã ở trạng thái được yêu cầu. "
                        + "Vui lòng tải lại thông tin.";

            case "invalid review moderation status":
            case "invalid review status":
            case "status must be visible or hidden":

                return "Trạng thái đánh giá không hợp lệ.";

            case "moderation reason is required when hiding a review":

                return "Vui lòng nhập lý do ẩn đánh giá.";

            case "moderation reason must be a string with at most 500 characters":

                return "Lý do kiểm duyệt không được "
                        + "vượt quá 500 ký tự.";

            case "rating filter must be an integer from 1 to 5":
            case "rating must be an integer from 1 to 5":

                return "Điểm đánh giá phải từ 1 đến 5 sao.";

            case "a valid review id is required":

                return "Mã đánh giá không hợp lệ.";

            case "validation failed":

                return "Dữ liệu yêu cầu không hợp lệ. "
                        + "Vui lòng kiểm tra lại.";

            case "authentication required":

                return "Vui lòng đăng nhập để tiếp tục.";

            case "access denied":

                return "Tài khoản không có quyền "
                        + "thực hiện chức năng này.";

            default:

                return normalized;
        }
    }

    public static boolean isValidReview(
            @Nullable ReviewResponse review
    ) {
        return review != null
                && review.isValid();
    }

    public static boolean isValidStatus(
            @Nullable String status
    ) {
        return ReviewResponse.isValidStatus(status);
    }

    public static boolean isValidRating(
            int rating
    ) {
        return rating >= MIN_RATING
                && rating <= MAX_RATING;
    }

    public static boolean isValidUuid(
            @Nullable String value
    ) {
        return ReviewResponse.isValidUuid(value);
    }

    private static boolean isValidOptionalId(
            @Nullable String value
    ) {
        return value == null
                || ReviewResponse.isValidUuid(value);
    }

    private static boolean sameId(
            @Nullable String first,
            @Nullable String second
    ) {
        return ReviewResponse.isValidUuid(first)
                && ReviewResponse.isValidUuid(second)
                && first.equalsIgnoreCase(second);
    }

    private static boolean matchesOptionalId(
            @Nullable String expected,
            @Nullable String actual
    ) {
        return expected == null
                || sameId(expected, actual);
    }

    @Nullable
    private static String normalizeFilterId(
            @Nullable String value
    ) {
        String normalized =
                normalizeOptional(value);

        if (normalized == null
                || STATUS_ALL.equalsIgnoreCase(normalized)) {

            return null;
        }

        return normalized.toLowerCase(Locale.ROOT);
    }

    @Nullable
    private static String normalizeStatus(
            @Nullable String value
    ) {
        String normalized =
                normalizeOptional(value);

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
}