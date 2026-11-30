package com.example.barber_shop.data.repository;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.barber_shop.data.remote.api.ReviewApi;
import com.example.barber_shop.data.remote.client.RetrofitClient;
import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.BarberRatingSummaryResponse;
import com.example.barber_shop.data.remote.dto.response.PublicReviewResponse;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public final class ReviewRemoteRepository {

    private static final Pattern UUID_PATTERN =
            Pattern.compile(
                    "^[0-9a-fA-F]{8}-"
                            + "[0-9a-fA-F]{4}-"
                            + "[0-9a-fA-F]{4}-"
                            + "[0-9a-fA-F]{4}-"
                            + "[0-9a-fA-F]{12}$"
            );

    private ReviewRemoteRepository() {
    }

    public interface RatingSummaryCallback {

        void onSuccess(
                @NonNull BarberRatingSummaryResponse summary
        );

        void onError(
                @NonNull String message
        );
    }

    public interface PublicReviewsCallback {

        void onSuccess(
                @NonNull List<PublicReviewResponse> reviews
        );

        void onError(
                @NonNull String message
        );
    }

    private interface ResultCallback<T> {

        void onSuccess(
                @NonNull T data
        );

        void onError(
                @NonNull String message
        );
    }

    @NonNull
    private static ReviewApi getReviewApi() {

        return RetrofitClient
                .getInstance()
                .create(ReviewApi.class);
    }

    public static void getPublicBarberRatingSummary(
            @Nullable String barberId,
            @NonNull RatingSummaryCallback callback
    ) {

        if (!isValidUuid(barberId)) {

            callback.onError(
                    "Mã Barber không đúng định dạng UUID."
            );

            return;
        }

        final String normalizedBarberId =
                normalizeUuid(barberId);

        Call<ApiResponse<BarberRatingSummaryResponse>> call;

        try {

            call = getReviewApi()
                    .getPublicBarberRatingSummary(
                            normalizedBarberId
                    );

        } catch (RuntimeException exception) {

            callback.onError(
                    "Không thể khởi tạo yêu cầu lấy thống kê đánh giá."
            );

            return;
        }

        executeRequest(
                call,
                new ResultCallback<BarberRatingSummaryResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull BarberRatingSummaryResponse summary
                    ) {

                        if (!isValidRatingSummary(
                                summary,
                                normalizedBarberId
                        )) {

                            callback.onError(
                                    "Dữ liệu thống kê đánh giá không hợp lệ."
                            );

                            return;
                        }

                        callback.onSuccess(summary);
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

    public static void getPublicBarberReviews(
            @Nullable String barberId,
            @NonNull PublicReviewsCallback callback
    ) {

        loadPublicBarberReviews(
                barberId,
                null,
                callback
        );
    }

    public static void getPublicBarberReviewsByRating(
            @Nullable String barberId,
            int rating,
            @NonNull PublicReviewsCallback callback
    ) {

        if (rating < 1 || rating > 5) {

            callback.onError(
                    "Điểm đánh giá phải nằm trong khoảng từ 1 đến 5."
            );

            return;
        }

        loadPublicBarberReviews(
                barberId,
                rating,
                callback
        );
    }

    private static void loadPublicBarberReviews(
            @Nullable String barberId,
            @Nullable Integer rating,
            @NonNull PublicReviewsCallback callback
    ) {

        if (!isValidUuid(barberId)) {

            callback.onError(
                    "Mã Barber không đúng định dạng UUID."
            );

            return;
        }

        final String normalizedBarberId =
                normalizeUuid(barberId);

        Call<ApiResponse<List<PublicReviewResponse>>> call;

        try {

            ReviewApi reviewApi = getReviewApi();

            if (rating == null) {

                call = reviewApi.getPublicBarberReviews(
                        normalizedBarberId
                );

            } else {

                call = reviewApi.getPublicBarberReviewsByRating(
                        normalizedBarberId,
                        rating
                );
            }

        } catch (RuntimeException exception) {

            callback.onError(
                    "Không thể khởi tạo yêu cầu lấy danh sách đánh giá."
            );

            return;
        }

        executeRequest(
                call,
                new ResultCallback<List<PublicReviewResponse>>() {

                    @Override
                    public void onSuccess(
                            @NonNull List<PublicReviewResponse> reviews
                    ) {

                        if (!isValidReviewList(
                                reviews,
                                normalizedBarberId,
                                rating
                        )) {

                            callback.onError(
                                    "Danh sách đánh giá từ Backend không hợp lệ."
                            );

                            return;
                        }

                        callback.onSuccess(
                                new ArrayList<>(reviews)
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

    private static <T> void executeRequest(
            @NonNull Call<ApiResponse<T>> call,
            @NonNull ResultCallback<T> callback
    ) {

        call.enqueue(
                new Callback<ApiResponse<T>>() {

                    @Override
                    public void onResponse(
                            @NonNull Call<ApiResponse<T>> call,
                            @NonNull Response<ApiResponse<T>> response
                    ) {

                        if (call.isCanceled()) {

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

                        ApiResponse<T> responseBody =
                                response.body();

                        if (responseBody == null) {

                            callback.onError(
                                    "Backend không trả về nội dung phản hồi."
                            );

                            return;
                        }

                        if (!responseBody.isSuccess()) {

                            callback.onError(
                                    getResponseErrorMessage(
                                            responseBody.getMessage()
                                    )
                            );

                            return;
                        }

                        T data = responseBody.getData();

                        if (data == null) {

                            callback.onError(
                                    "Backend không trả về dữ liệu đánh giá."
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

                        if (call.isCanceled()) {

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

    private static boolean isValidRatingSummary(
            @Nullable BarberRatingSummaryResponse summary,
            @NonNull String expectedBarberId
    ) {

        if (summary == null) {

            return false;
        }

        if (!isValidUuid(summary.getBarberId())) {

            return false;
        }

        if (!expectedBarberId.equals(
                normalizeUuid(summary.getBarberId())
        )) {

            return false;
        }

        int totalReviews =
                summary.getTotalReviews();

        double averageRating =
                summary.getAverageRating();

        if (totalReviews < 0) {

            return false;
        }

        if (Double.isNaN(averageRating)
                || Double.isInfinite(averageRating)) {

            return false;
        }

        if (averageRating < 0.0
                || averageRating > 5.0) {

            return false;
        }

        Map<String, Integer> distribution =
                summary.getRatingDistribution();

        long totalRatingCount = 0;

        for (int rating = 1; rating <= 5; rating++) {

            Integer count = distribution.get(
                    String.valueOf(rating)
            );

            if (count == null || count < 0) {

                return false;
            }

            totalRatingCount += count;
        }

        if (totalRatingCount != totalReviews) {

            return false;
        }

        if (totalReviews == 0) {

            return averageRating == 0.0;
        }

        return averageRating >= 1.0;
    }

    private static boolean isValidReviewList(
            @NonNull List<PublicReviewResponse> reviews,
            @NonNull String expectedBarberId,
            @Nullable Integer expectedRating
    ) {

        Set<String> reviewIds = new HashSet<>();

        for (PublicReviewResponse review : reviews) {

            if (review == null
                    || !review.isValid()) {

                return false;
            }

            if (!isValidUuid(review.getId())
                    || !isValidUuid(review.getBarberId())
                    || !isValidUuid(review.getServiceId())) {

                return false;
            }

            if (!expectedBarberId.equals(
                    normalizeUuid(review.getBarberId())
            )) {

                return false;
            }

            if (expectedRating != null
                    && review.getRating() != expectedRating) {

                return false;
            }

            String reviewId = normalizeUuid(
                    review.getId()
            );

            if (!reviewIds.add(reviewId)) {

                return false;
            }
        }

        return true;
    }

    private static boolean isValidUuid(
            @Nullable String value
    ) {

        return value != null
                && UUID_PATTERN.matcher(
                value.trim()
        ).matches();
    }

    @NonNull
    private static String normalizeUuid(
            @Nullable String value
    ) {

        return value == null
                ? ""
                : value.trim().toLowerCase(Locale.ROOT);
    }

    @NonNull
    private static String getResponseErrorMessage(
            @Nullable String message
    ) {

        if (message == null
                || message.trim().isEmpty()) {

            return "Không thể lấy dữ liệu đánh giá Barber.";
        }

        return message.trim();
    }

    @NonNull
    private static String getHttpErrorMessage(
            int statusCode
    ) {

        if (statusCode == 400
                || statusCode == 422) {

            return "Mã Barber hoặc bộ lọc đánh giá không hợp lệ.";
        }

        if (statusCode == 401
                || statusCode == 403) {

            return "Không có quyền truy cập dữ liệu đánh giá.";
        }

        if (statusCode == 404) {

            return "Không tìm thấy Barber.";
        }

        if (statusCode == 429) {

            return "Bạn đã gửi quá nhiều yêu cầu. Vui lòng thử lại sau.";
        }

        if (statusCode >= 500) {

            return "Máy chủ đang gặp sự cố. Vui lòng thử lại sau.";
        }

        return "Không thể lấy dữ liệu đánh giá. Mã lỗi HTTP: "
                + statusCode;
    }

    @NonNull
    private static String getNetworkErrorMessage(
            @NonNull Throwable throwable
    ) {

        if (throwable instanceof IOException) {

            return "Không thể kết nối Backend. Vui lòng kiểm tra mạng và máy chủ.";
        }

        return "Đã xảy ra lỗi khi xử lý dữ liệu đánh giá từ Backend.";
    }
}
