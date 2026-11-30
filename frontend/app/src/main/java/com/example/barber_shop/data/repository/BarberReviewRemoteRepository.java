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

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public final class BarberReviewRemoteRepository {

    private static final String SESSION_CHANGED_MESSAGE =
            "Phiên đăng nhập đã thay đổi. Vui lòng đăng nhập lại.";

    private BarberReviewRemoteRepository() {
    }

    public interface ResultCallback<T> {

        void onSuccess(@NonNull T data);

        void onError(@NonNull String message);
    }

    public static final class BarberReviewsData {

        private final List<ReviewResponse> reviews;

        private final String barberId;

        private final int totalCount;

        private final int visibleCount;

        private final int hiddenCount;

        private final double averageRating;

        private final int[] ratingDistribution;

        private BarberReviewsData(
                @NonNull List<ReviewResponse> reviews
        ) {
            this.reviews =
                    Collections.unmodifiableList(
                            new ArrayList<>(reviews)
                    );

            this.barberId =
                    reviews.isEmpty()
                            ? null
                            : reviews.get(0).getBarberId();

            this.totalCount =
                    reviews.size();

            this.ratingDistribution =
                    new int[ReviewResponse.MAX_RATING + 1];

            int visible = 0;

            int hidden = 0;

            long totalRating = 0L;

            for (ReviewResponse review : reviews) {

                if (review.isPublicRating()) {

                    visible++;

                    totalRating += review.getRating();

                    ratingDistribution[
                            review.getRating()
                            ]++;

                } else if (review.isHidden()) {

                    hidden++;
                }
            }

            this.visibleCount = visible;

            this.hiddenCount = hidden;

            this.averageRating =
                    calculateAverageRating(
                            totalRating,
                            visibleCount
                    );
        }

        @NonNull
        public List<ReviewResponse> getReviews() {
            return reviews;
        }

        @Nullable
        public String getBarberId() {
            return barberId;
        }

        public int getTotalCount() {
            return totalCount;
        }

        public int getVisibleCount() {
            return visibleCount;
        }

        public int getHiddenCount() {
            return hiddenCount;
        }

        public double getAverageRating() {
            return averageRating;
        }

        public boolean hasReviews() {
            return totalCount > 0;
        }

        public boolean hasVisibleReviews() {
            return visibleCount > 0;
        }

        public boolean hasHiddenReviews() {
            return hiddenCount > 0;
        }

        public int getRatingCount(int rating) {

            if (rating < ReviewResponse.MIN_RATING
                    || rating > ReviewResponse.MAX_RATING) {

                throw new IllegalArgumentException(
                        "Số sao phải nằm trong khoảng từ 1 đến 5."
                );
            }

            return ratingDistribution[rating];
        }

        public int getFiveStarCount() {
            return getRatingCount(5);
        }

        public int getFourStarCount() {
            return getRatingCount(4);
        }

        public int getThreeStarCount() {
            return getRatingCount(3);
        }

        public int getTwoStarCount() {
            return getRatingCount(2);
        }

        public int getOneStarCount() {
            return getRatingCount(1);
        }

        public int getLowRatingCount() {

            return getOneStarCount()
                    + getTwoStarCount();
        }

        public double getRatingPercentage(
                int rating
        ) {
            int ratingCount =
                    getRatingCount(rating);

            if (visibleCount == 0) {
                return 0.0;
            }

            return ratingCount * 100.0
                    / visibleCount;
        }

        @NonNull
        public int[] getRatingDistribution() {

            return ratingDistribution.clone();
        }

        @Nullable
        public ReviewResponse findReviewById(
                @Nullable String reviewId
        ) {
            if (!ReviewResponse.isValidUuid(
                    reviewId
            )) {

                return null;
            }

            for (ReviewResponse review : reviews) {

                if (review.matchesId(reviewId)) {

                    return review;
                }
            }

            return null;
        }

        private static double calculateAverageRating(
                long totalRating,
                int visibleCount
        ) {
            if (visibleCount == 0) {
                return 0.0;
            }

            return BigDecimal.valueOf(totalRating)
                    .divide(
                            BigDecimal.valueOf(
                                    visibleCount
                            ),
                            2,
                            RoundingMode.HALF_UP
                    )
                    .doubleValue();
        }
    }

    public static void getMyReviews(
            @NonNull Context context,
            @NonNull ResultCallback<
                    List<ReviewResponse>> callback
    ) {
        getMyReviewsByFilter(
                context,
                null,
                null,
                callback
        );
    }

    public static void getMyReviewsByFilter(
            @NonNull Context context,
            @Nullable String status,
            @Nullable Integer rating,
            @NonNull ResultCallback<
                    List<ReviewResponse>> callback
    ) {
        String normalizedStatus =
                normalizeStatus(status);

        if (normalizedStatus != null
                && !ReviewResponse.isValidStatus(
                normalizedStatus
        )) {

            callback.onError(
                    "Trạng thái đánh giá không hợp lệ."
            );

            return;
        }

        if (rating != null
                && (rating < ReviewResponse.MIN_RATING
                || rating > ReviewResponse.MAX_RATING)) {

            callback.onError(
                    "Điểm đánh giá phải nằm trong khoảng từ 1 đến 5."
            );

            return;
        }

        Context appContext =
                context.getApplicationContext();

        SessionManager sessionManager =
                new SessionManager(appContext);

        SessionManager.SessionSnapshot sessionSnapshot =
                sessionManager.getSessionSnapshot();

        if (!isValidBarberSession(
                sessionSnapshot
        )) {

            callback.onError(
                    "Bạn cần đăng nhập bằng tài khoản Barber "
                            + "để xem đánh giá."
            );

            return;
        }

        if (!isCurrentBarberSession(
                sessionManager,
                sessionSnapshot
        )) {

            callback.onError(
                    SESSION_CHANGED_MESSAGE
            );

            return;
        }

        Call<ApiResponse<JsonArray>> call;

        try {

            ReviewApi reviewApi =
                    RetrofitClient
                            .getAuthenticatedInstance(
                                    appContext
                            )
                            .create(
                                    ReviewApi.class
                            );

            call =
                    reviewApi.getMyBarberReviews(
                            normalizedStatus,
                            rating
                    );

            call.request();

        } catch (RuntimeException exception) {

            callback.onError(
                    "Không thể khởi tạo yêu cầu lấy đánh giá."
            );

            return;
        }

        if (!isCurrentBarberSession(
                sessionManager,
                sessionSnapshot
        )) {

            call.cancel();

            callback.onError(
                    SESSION_CHANGED_MESSAGE
            );

            return;
        }

        call.enqueue(
                new Callback<ApiResponse<JsonArray>>() {

                    @Override
                    public void onResponse(
                            @NonNull Call<
                                    ApiResponse<JsonArray>> call,

                            @NonNull Response<
                                    ApiResponse<JsonArray>> response
                    ) {
                        if (!isCurrentBarberSession(
                                sessionManager,
                                sessionSnapshot
                        )) {

                            callback.onError(
                                    SESSION_CHANGED_MESSAGE
                            );

                            return;
                        }

                        if (!response.isSuccessful()) {

                            callback.onError(
                                    getHttpErrorMessage(
                                            response.code()
                                    )
                            );

                            return;
                        }

                        ApiResponse<JsonArray> body =
                                response.body();

                        if (body == null) {

                            callback.onError(
                                    "Backend không trả về dữ liệu đánh giá."
                            );

                            return;
                        }

                        if (!body.isSuccess()) {

                            callback.onError(
                                    getResponseErrorMessage(
                                            body.getMessage()
                                    )
                            );

                            return;
                        }

                        JsonArray jsonArray =
                                body.getData();

                        if (jsonArray == null) {

                            callback.onError(
                                    "Danh sách đánh giá không tồn tại "
                                            + "trong Response."
                            );

                            return;
                        }

                        List<ReviewResponse> reviews;

                        try {

                            reviews = parseReviews(
                                    jsonArray,
                                    normalizedStatus,
                                    rating
                            );

                        } catch (IllegalArgumentException exception) {

                            callback.onError(
                                    getResponseErrorMessage(
                                            exception.getMessage()
                                    )
                            );

                            return;
                        }

                        if (!isCurrentBarberSession(
                                sessionManager,
                                sessionSnapshot
                        )) {

                            callback.onError(
                                    SESSION_CHANGED_MESSAGE
                            );

                            return;
                        }

                        callback.onSuccess(reviews);
                    }

                    @Override
                    public void onFailure(
                            @NonNull Call<
                                    ApiResponse<JsonArray>> call,

                            @NonNull Throwable throwable
                    ) {
                        if (!isCurrentBarberSession(
                                sessionManager,
                                sessionSnapshot
                        )) {

                            callback.onError(
                                    SESSION_CHANGED_MESSAGE
                            );

                            return;
                        }

                        callback.onError(
                                getNetworkErrorMessage(
                                        throwable
                                )
                        );
                    }
                }
        );
    }

    public static void getMyReviewsData(
            @NonNull Context context,
            @NonNull ResultCallback<
                    BarberReviewsData> callback
    ) {
        getMyReviews(
                context,
                new ResultCallback<List<ReviewResponse>>() {

                    @Override
                    public void onSuccess(
                            @NonNull List<ReviewResponse> data
                    ) {
                        BarberReviewsData reviewsData =
                                new BarberReviewsData(data);

                        callback.onSuccess(
                                reviewsData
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

    public static void getMyReviewById(
            @NonNull Context context,
            @Nullable String reviewId,
            @NonNull ResultCallback<
                    ReviewResponse> callback
    ) {
        String normalizedReviewId =
                normalizeId(reviewId);

        if (!ReviewResponse.isValidUuid(
                normalizedReviewId
        )) {

            callback.onError(
                    "UUID đánh giá không hợp lệ."
            );

            return;
        }

        getMyReviews(
                context,
                new ResultCallback<List<ReviewResponse>>() {

                    @Override
                    public void onSuccess(
                            @NonNull List<ReviewResponse> data
                    ) {
                        for (ReviewResponse review : data) {

                            if (review.matchesId(
                                    normalizedReviewId
                            )) {

                                callback.onSuccess(
                                        review
                                );

                                return;
                            }
                        }

                        callback.onError(
                                "Không tìm thấy đánh giá "
                                        + "thuộc hồ sơ Barber hiện tại."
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

    @NonNull
    private static List<ReviewResponse> parseReviews(
            @NonNull JsonArray jsonArray,
            @Nullable String expectedStatus,
            @Nullable Integer expectedRating
    ) {
        List<ReviewResponse> reviews =
                new ArrayList<>();

        Set<String> reviewIds =
                new HashSet<>();

        String responseBarberId = null;

        for (JsonElement element : jsonArray) {

            if (element == null
                    || !element.isJsonObject()) {

                throw new IllegalArgumentException(
                        "Danh sách chứa dữ liệu đánh giá không hợp lệ."
                );
            }

            ReviewResponse review =
                    ReviewResponse.fromJson(
                            element.getAsJsonObject()
                    );

            String reviewId =
                    normalizeId(
                            review.getId()
                    );

            String barberId =
                    normalizeId(
                            review.getBarberId()
                    );

            if (!reviewIds.add(reviewId)) {

                throw new IllegalArgumentException(
                        "Backend trả về UUID đánh giá bị trùng lặp."
                );
            }

            if (responseBarberId == null) {

                responseBarberId = barberId;

            } else if (!review.belongsToBarber(
                    responseBarberId
            )) {

                throw new IllegalArgumentException(
                        "Danh sách đánh giá chứa nhiều hồ sơ Barber khác nhau."
                );
            }

            if (expectedStatus != null
                    && !review.matchesStatus(
                    expectedStatus
            )) {

                throw new IllegalArgumentException(
                        "Trạng thái đánh giá không khớp với bộ lọc."
                );
            }

            if (expectedRating != null
                    && !review.matchesRating(
                    expectedRating
            )) {

                throw new IllegalArgumentException(
                        "Điểm đánh giá không khớp với bộ lọc."
                );
            }

            reviews.add(review);
        }

        return Collections.unmodifiableList(
                reviews
        );
    }

    private static boolean isValidBarberSession(
            @Nullable SessionManager.SessionSnapshot snapshot
    ) {
        return snapshot != null
                && snapshot.isAuthenticated()
                && SessionManager.ROLE_BARBER.equals(
                snapshot.getUserRole()
        )
                && ReviewResponse.isValidUuid(
                snapshot.getUserId()
        );
    }

    private static boolean isCurrentBarberSession(
            @NonNull SessionManager sessionManager,

            @NonNull SessionManager.SessionSnapshot
                    expectedSnapshot
    ) {
        SessionManager.SessionSnapshot currentSnapshot =
                sessionManager.getSessionSnapshot();

        return isValidBarberSession(
                currentSnapshot
        ) && sessionManager.isCurrentSession(
                expectedSnapshot
        );
    }

    @Nullable
    private static String normalizeStatus(
            @Nullable String status
    ) {
        if (status == null) {
            return null;
        }

        return status.trim()
                .toUpperCase(Locale.ROOT);
    }

    @Nullable
    private static String normalizeId(
            @Nullable String value
    ) {
        if (value == null) {
            return null;
        }

        return value.trim()
                .toLowerCase(Locale.ROOT);
    }

    @NonNull
    private static String getResponseErrorMessage(
            @Nullable String message
    ) {
        if (message == null
                || message.trim().isEmpty()) {

            return "Không thể lấy dữ liệu đánh giá của Barber.";
        }

        return message.trim();
    }

    @NonNull
    private static String getHttpErrorMessage(
            int statusCode
    ) {
        if (statusCode == 400
                || statusCode == 422) {

            return "Yêu cầu hoặc bộ lọc đánh giá không hợp lệ.";
        }

        if (statusCode == 401) {

            return "Phiên đăng nhập không hợp lệ "
                    + "hoặc đã hết hạn.";
        }

        if (statusCode == 403) {

            return "Bạn không có quyền truy cập dữ liệu đánh giá.";
        }

        if (statusCode == 404) {

            return "Không tìm thấy hồ sơ Barber.";
        }

        if (statusCode == 429) {

            return "Bạn đã gửi quá nhiều yêu cầu. "
                    + "Vui lòng thử lại sau.";
        }

        if (statusCode >= 500) {

            return "Máy chủ đang gặp sự cố. "
                    + "Vui lòng thử lại sau.";
        }

        return "Không thể lấy dữ liệu đánh giá. "
                + "Mã lỗi HTTP: "
                + statusCode;
    }

    @NonNull
    private static String getNetworkErrorMessage(
            @NonNull Throwable throwable
    ) {
        if (throwable instanceof
                RetrofitClient.SessionRequestException) {

            RetrofitClient.SessionRequestException exception =
                    (RetrofitClient.SessionRequestException)
                            throwable;

            switch (exception.getReason()) {

                case SESSION_CHANGED:

                    return SESSION_CHANGED_MESSAGE;

                case REFRESH_NETWORK_ERROR:

                    return "Không thể kết nối máy chủ "
                            + "để làm mới phiên đăng nhập.";

                case REFRESH_RATE_LIMITED:

                    return "Quá nhiều yêu cầu làm mới phiên. "
                            + "Vui lòng thử lại sau.";

                case REFRESH_SERVER_ERROR:

                    return "Máy chủ đang gặp sự cố "
                            + "khi làm mới phiên đăng nhập.";

                case REFRESH_INVALID_RESPONSE:

                    return "Dữ liệu làm mới phiên đăng nhập "
                            + "không hợp lệ.";

                case REFRESH_STORAGE_ERROR:

                    return "Không thể lưu phiên đăng nhập mới.";

                case REFRESH_HTTP_ERROR:

                    return "Không thể làm mới phiên đăng nhập. "
                            + "Mã lỗi HTTP: "
                            + exception.getHttpStatusCode();

                default:

                    return "Đã xảy ra lỗi phiên đăng nhập.";
            }
        }

        if (throwable instanceof IOException) {

            return "Không thể kết nối Backend. "
                    + "Vui lòng kiểm tra mạng và máy chủ.";
        }

        return "Đã xảy ra lỗi khi xử lý dữ liệu đánh giá từ Backend.";
    }
}