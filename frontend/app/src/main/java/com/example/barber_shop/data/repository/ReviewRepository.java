
package com.example.barber_shop.data.repository;

import android.content.Context;
import android.content.SharedPreferences;

import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.model.Booking;
import com.example.barber_shop.data.model.Review;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

public class ReviewRepository {

    private static final String PREF_NAME =
            "barber_update_reviews";

    private static final String KEY_REVIEWS =
            "reviews_json";

    private static final Object LOCK = new Object();

    private ReviewRepository() {
    }

    public static class ReviewResult {

        private final boolean success;
        private final String message;
        private final Review review;

        private ReviewResult(
                boolean success,
                String message,
                Review review
        ) {
            this.success = success;
            this.message = message;
            this.review = review;
        }

        public boolean isSuccess() {
            return success;
        }

        public String getMessage() {
            return message;
        }

        public Review getReview() {
            return review;
        }

        private static ReviewResult success(
                String message,
                Review review
        ) {
            return new ReviewResult(
                    true,
                    message,
                    review
            );
        }

        private static ReviewResult failure(
                String message
        ) {
            return new ReviewResult(
                    false,
                    message,
                    null
            );
        }
    }

    public static ReviewResult submitReview(
            Context context,
            String customerId,
            String bookingCode,
            int barberRating,
            int serviceRating,
            String comment
    ) {
        if (context == null) {
            return ReviewResult.failure(
                    "Không thể truy cập dữ liệu ứng dụng."
            );
        }

        customerId = normalizeValue(customerId);
        bookingCode = normalizeValue(bookingCode);

        if (customerId == null || bookingCode == null) {
            return ReviewResult.failure(
                    "Thông tin Customer hoặc Booking không hợp lệ."
            );
        }

        if (!Review.isValidRating(barberRating)) {
            return ReviewResult.failure(
                    "Vui lòng đánh giá Barber từ 1 đến 5 sao."
            );
        }

        if (!Review.isValidRating(serviceRating)) {
            return ReviewResult.failure(
                    "Vui lòng đánh giá dịch vụ từ 1 đến 5 sao."
            );
        }

        String normalizedComment =
                comment == null ? "" : comment.trim();

        if (normalizedComment.length()
                > Review.MAX_COMMENT_LENGTH) {
            return ReviewResult.failure(
                    "Nhận xét không được vượt quá 500 ký tự."
            );
        }

        synchronized (LOCK) {
            try {
                Booking booking =
                        BookingRepository.findByCode(
                                context,
                                bookingCode
                        );

                if (booking == null) {
                    return ReviewResult.failure(
                            "Không tìm thấy lịch hẹn cần đánh giá."
                    );
                }

                if (!customerId.equals(
                        booking.getCustomerId()
                )) {
                    return ReviewResult.failure(
                            "Bạn không có quyền đánh giá lịch hẹn này."
                    );
                }

                if (!Booking.STATUS_COMPLETED.equals(
                        booking.getStatus()
                )) {
                    return ReviewResult.failure(
                            "Chỉ có thể đánh giá lịch hẹn đã hoàn thành."
                    );
                }

                SharedPreferences preferences =
                        getPreferences(context);

                List<Review> allReviews =
                        readAllReviews(preferences);

                for (Review existingReview : allReviews) {
                    if (bookingCode.equals(
                            existingReview.getBookingCode()
                    )) {
                        return ReviewResult.failure(
                                "Lịch hẹn này đã được đánh giá."
                        );
                    }
                }

                String barberId = normalizeValue(
                        booking.getBarberId()
                );

                String serviceId = normalizeValue(
                        booking.getServiceId()
                );

                if (barberId == null || serviceId == null) {
                    return ReviewResult.failure(
                            "Thông tin Barber hoặc dịch vụ chưa đầy đủ."
                    );
                }

                String reviewId =
                        "RV-" + UUID.randomUUID();

                Review review = new Review(
                        reviewId,
                        bookingCode,
                        customerId,
                        barberId,
                        serviceId,
                        barberRating,
                        serviceRating,
                        normalizedComment,
                        System.currentTimeMillis()
                );

                allReviews.add(review);

                boolean saved = saveAllReviews(
                        preferences,
                        allReviews
                );

                if (!saved) {
                    return ReviewResult.failure(
                            "Không thể lưu đánh giá. Vui lòng thử lại."
                    );
                }

                return ReviewResult.success(
                        "Gửi đánh giá thành công.",
                        review
                );

            } catch (JSONException
                     | IllegalArgumentException
                     | IllegalStateException e) {
                return ReviewResult.failure(
                        "Không thể xử lý đánh giá. Vui lòng thử lại."
                );
            }
        }
    }

    public static Review getReviewForBooking(
            Context context,
            String customerId,
            String bookingCode
    ) {
        if (context == null) {
            return null;
        }

        customerId = normalizeValue(customerId);
        bookingCode = normalizeValue(bookingCode);

        if (customerId == null || bookingCode == null) {
            return null;
        }

        synchronized (LOCK) {
            try {
                List<Review> allReviews =
                        readAllReviews(
                                getPreferences(context)
                        );

                for (Review review : allReviews) {
                    boolean sameCustomer =
                            customerId.equals(
                                    review.getCustomerId()
                            );

                    boolean sameBooking =
                            bookingCode.equals(
                                    review.getBookingCode()
                            );

                    if (sameCustomer && sameBooking) {
                        return review;
                    }
                }

                return null;

            } catch (JSONException
                     | IllegalArgumentException e) {
                throw new IllegalStateException(
                        "Không thể đọc thông tin đánh giá.",
                        e
                );
            }
        }
    }

    public static boolean hasReviewedBooking(
            Context context,
            String customerId,
            String bookingCode
    ) {
        Review review = getReviewForBooking(
                context,
                customerId,
                bookingCode
        );

        return review != null;
    }

    public static List<Review> getReviewsForCustomer(
            Context context,
            String customerId
    ) {
        List<Review> result = new ArrayList<>();

        if (context == null) {
            return result;
        }

        customerId = normalizeValue(customerId);

        if (customerId == null) {
            return result;
        }

        synchronized (LOCK) {
            try {
                List<Review> allReviews =
                        readAllReviews(
                                getPreferences(context)
                        );

                for (Review review : allReviews) {
                    if (customerId.equals(
                            review.getCustomerId()
                    )) {
                        result.add(review);
                    }
                }

                Collections.sort(
                        result,
                        (review1, review2) ->
                                Long.compare(
                                        review2.getCreatedAtMillis(),
                                        review1.getCreatedAtMillis()
                                )
                );

                return result;

            } catch (JSONException
                     | IllegalArgumentException e) {
                throw new IllegalStateException(
                        "Không thể đọc danh sách đánh giá.",
                        e
                );
            }
        }
    }

    public static List<Review> getReviewsForAdmin(
            Context context
    ) {
        if (context == null) {
            throw new IllegalArgumentException(
                    "Không thể truy cập dữ liệu ứng dụng."
            );
        }

        Context appContext = context.getApplicationContext();

        if (appContext == null) {
            appContext = context;
        }

        SessionManager sessionManager =
                new SessionManager(appContext);

        String adminId = normalizeValue(
                sessionManager.getUserId()
        );

        if (!sessionManager.isAdmin() || adminId == null) {
            throw new SecurityException(
                    "Bạn cần đăng nhập bằng tài khoản Admin."
            );
        }

        synchronized (LOCK) {
            requireSameAdminSession(
                    sessionManager,
                    adminId
            );

            try {
                List<Review> reviews = readAllReviews(
                        getPreferences(appContext)
                );

                requireSameAdminSession(
                        sessionManager,
                        adminId
                );

                Collections.sort(
                        reviews,
                        (first, second) -> {
                            int byCreatedAt = Long.compare(
                                    second.getCreatedAtMillis(),
                                    first.getCreatedAtMillis()
                            );

                            if (byCreatedAt != 0) {
                                return byCreatedAt;
                            }

                            return second.getReviewId().compareTo(
                                    first.getReviewId()
                            );
                        }
                );

                requireSameAdminSession(
                        sessionManager,
                        adminId
                );

                return reviews;

            } catch (JSONException
                     | IllegalArgumentException e) {
                throw new IllegalStateException(
                        "Không thể tải danh sách đánh giá cho Admin.",
                        e
                );
            }
        }
    }

    private static void requireSameAdminSession(
            SessionManager sessionManager,
            String expectedAdminId
    ) {
        if (!sessionManager.isAdmin()
                || !expectedAdminId.equals(
                normalizeValue(sessionManager.getUserId())
        )) {
            throw new SecurityException(
                    "Phiên đăng nhập Admin đã thay đổi."
            );
        }
    }

    private static SharedPreferences getPreferences(
            Context context
    ) {
        return context.getApplicationContext()
                .getSharedPreferences(
                        PREF_NAME,
                        Context.MODE_PRIVATE
                );
    }

    private static List<Review> readAllReviews(
            SharedPreferences preferences
    ) throws JSONException {
        List<Review> reviews = new ArrayList<>();

        String jsonText = preferences.getString(
                KEY_REVIEWS,
                "[]"
        );

        if (jsonText == null) {
            throw new JSONException(
                    "Dữ liệu đánh giá không hợp lệ."
            );
        }

        JSONArray jsonArray =
                new JSONArray(jsonText);

        for (int i = 0; i < jsonArray.length(); i++) {
            JSONObject item =
                    jsonArray.getJSONObject(i);

            Review review = new Review(
                    item.getString("reviewId"),
                    item.getString("bookingCode"),
                    item.getString("customerId"),
                    item.getString("barberId"),
                    item.getString("serviceId"),
                    item.getInt("barberRating"),
                    item.getInt("serviceRating"),
                    item.getString("comment"),
                    item.getLong("createdAtMillis")
            );

            reviews.add(review);
        }

        return reviews;
    }

    private static boolean saveAllReviews(
            SharedPreferences preferences,
            List<Review> reviews
    ) throws JSONException {
        JSONArray jsonArray = new JSONArray();

        for (Review review : reviews) {
            JSONObject item = new JSONObject();

            item.put(
                    "reviewId",
                    review.getReviewId()
            );

            item.put(
                    "bookingCode",
                    review.getBookingCode()
            );

            item.put(
                    "customerId",
                    review.getCustomerId()
            );

            item.put(
                    "barberId",
                    review.getBarberId()
            );

            item.put(
                    "serviceId",
                    review.getServiceId()
            );

            item.put(
                    "barberRating",
                    review.getBarberRating()
            );

            item.put(
                    "serviceRating",
                    review.getServiceRating()
            );

            item.put(
                    "comment",
                    review.getComment()
            );

            item.put(
                    "createdAtMillis",
                    review.getCreatedAtMillis()
            );

            jsonArray.put(item);
        }

        return preferences.edit()
                .putString(
                        KEY_REVIEWS,
                        jsonArray.toString()
                )
                .commit();
    }

    private static String normalizeValue(
            String value
    ) {
        if (value == null) {
            return null;
        }

        String normalized = value.trim();

        return normalized.isEmpty()
                ? null
                : normalized;
    }
}
