
package com.example.barber_shop.data.repository;

import android.content.Context;
import android.content.SharedPreferences;

import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.model.BarberReview;
import com.example.barber_shop.data.model.Booking;
import com.example.barber_shop.data.model.Review;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class BarberReviewRepository {

    private static final String USER_PREF_NAME =
            "barber_update_users";

    private static final String USER_KEY =
            "users_json";

    private BarberReviewRepository() {
    }

    public static final class ReviewSummary {

        private final int totalCount;
        private final double averageRating;
        private final int[] countsByRating;

        private ReviewSummary(
                int totalCount,
                double averageRating,
                int[] countsByRating
        ) {
            this.totalCount = totalCount;
            this.averageRating = averageRating;
            this.countsByRating = countsByRating.clone();
        }

        public int getTotalCount() {
            return totalCount;
        }

        public double getAverageRating() {
            return averageRating;
        }

        public int getCountForRating(int rating) {
            if (!Review.isValidRating(rating)) {
                throw new IllegalArgumentException(
                        "Số sao phải nằm trong khoảng từ 1 đến 5."
                );
            }

            return countsByRating[rating];
        }
    }

    public static List<BarberReview> getReviewsForBarber(
            Context context,
            String barberId
    ) {
        String requestedBarberId = requireBarberAccess(
                context,
                barberId
        );

        List<Booking> bookings =
                BookingRepository.getBookingsForBarber(
                        context,
                        requestedBarberId
                );

        Map<String, String> bookingOwners = new HashMap<>();
        Set<String> customerIds = new HashSet<>();

        for (Booking booking : bookings) {
            if (!requestedBarberId.equals(booking.getBarberId())) {
                continue;
            }

            bookingOwners.put(
                    booking.getBookingCode(),
                    booking.getCustomerId()
            );

            customerIds.add(booking.getCustomerId());
        }

        List<Review> matchedReviews = new ArrayList<>();

        for (String customerId : customerIds) {
            List<Review> customerReviews =
                    ReviewRepository.getReviewsForCustomer(
                            context,
                            customerId
                    );

            for (Review review : customerReviews) {
                String bookingCustomerId = bookingOwners.get(
                        review.getBookingCode()
                );

                if (!requestedBarberId.equals(review.getBarberId())
                        || !customerId.equals(review.getCustomerId())
                        || !customerId.equals(bookingCustomerId)) {
                    continue;
                }

                matchedReviews.add(review);
            }
        }

        requireBarberAccess(context, requestedBarberId);

        Map<String, String> customerNames = readCustomerNames(
                context,
                customerIds
        );

        List<BarberReview> result = new ArrayList<>();

        for (Review review : matchedReviews) {
            result.add(
                    new BarberReview(
                            review,
                            customerNames.get(review.getCustomerId())
                    )
            );
        }

        Collections.sort(
                result,
                (first, second) -> {
                    int dateComparison = Long.compare(
                            second.getCreatedAtMillis(),
                            first.getCreatedAtMillis()
                    );

                    if (dateComparison != 0) {
                        return dateComparison;
                    }

                    return first.getReviewId().compareTo(
                            second.getReviewId()
                    );
                }
        );

        requireBarberAccess(context, requestedBarberId);

        return result;
    }

    public static BarberReview findById(
            Context context,
            String barberId,
            String reviewId
    ) {
        String requestedReviewId = normalize(reviewId);

        List<BarberReview> reviews = getReviewsForBarber(
                context,
                barberId
        );

        if (requestedReviewId == null) {
            return null;
        }

        for (BarberReview review : reviews) {
            if (requestedReviewId.equals(review.getReviewId())) {
                return review;
            }
        }

        return null;
    }

    public static List<BarberReview> getReviewsByRating(
            Context context,
            String barberId,
            int rating
    ) {
        return getReviewsByRatingRange(
                context,
                barberId,
                rating,
                rating
        );
    }

    public static List<BarberReview> getReviewsByRatingRange(
            Context context,
            String barberId,
            int minRating,
            int maxRating
    ) {
        if (!Review.isValidRating(minRating)
                || !Review.isValidRating(maxRating)
                || minRating > maxRating) {
            throw new IllegalArgumentException(
                    "Khoảng số sao đánh giá không hợp lệ."
            );
        }

        List<BarberReview> reviews = getReviewsForBarber(
                context,
                barberId
        );

        List<BarberReview> filtered = new ArrayList<>();

        for (BarberReview review : reviews) {
            int rating = review.getBarberRating();

            if (rating >= minRating && rating <= maxRating) {
                filtered.add(review);
            }
        }

        return filtered;
    }

    public static ReviewSummary getSummaryForBarber(
            Context context,
            String barberId
    ) {
        return calculateSummary(
                getReviewsForBarber(context, barberId)
        );
    }

    public static ReviewSummary calculateSummary(
            List<BarberReview> reviews
    ) {
        int totalCount = 0;
        int totalStars = 0;
        int[] countsByRating = new int[6];

        if (reviews != null) {
            for (BarberReview review : reviews) {
                if (review == null) {
                    continue;
                }

                int rating = review.getBarberRating();

                if (!Review.isValidRating(rating)) {
                    continue;
                }

                totalCount++;
                totalStars += rating;
                countsByRating[rating]++;
            }
        }

        double averageRating = totalCount == 0
                ? 0.0
                : (double) totalStars / totalCount;

        return new ReviewSummary(
                totalCount,
                averageRating,
                countsByRating
        );
    }

    private static String requireBarberAccess(
            Context context,
            String barberId
    ) {
        if (context == null) {
            throw new IllegalArgumentException(
                    "Không thể truy cập dữ liệu ứng dụng."
            );
        }

        String requestedBarberId = normalize(barberId);
        SessionManager sessionManager = new SessionManager(context);

        if (requestedBarberId == null
                || !sessionManager.isBarber()
                || !requestedBarberId.equals(
                normalize(sessionManager.getUserId())
        )) {
            throw new SecurityException(
                    "Bạn không có quyền xem đánh giá của Barber này."
            );
        }

        return requestedBarberId;
    }

    private static Map<String, String> readCustomerNames(
            Context context,
            Set<String> customerIds
    ) {
        Map<String, String> customerNames = new HashMap<>();

        if (customerIds.isEmpty()) {
            return customerNames;
        }

        SharedPreferences preferences = context
                .getApplicationContext()
                .getSharedPreferences(
                        USER_PREF_NAME,
                        Context.MODE_PRIVATE
                );

        String jsonText = preferences.getString(
                USER_KEY,
                "[]"
        );

        if (jsonText == null) {
            return customerNames;
        }

        try {
            JSONArray users = new JSONArray(jsonText);

            for (int i = 0; i < users.length(); i++) {
                JSONObject user = users.optJSONObject(i);

                if (user == null) {
                    continue;
                }

                String customerId = normalize(
                        user.optString("userId", "")
                );

                String role = user.optString("role", "");

                if (customerId == null
                        || !customerIds.contains(customerId)
                        || !SessionManager.ROLE_CUSTOMER.equals(role)) {
                    continue;
                }

                String fullName = normalize(
                        user.optString("fullName", "")
                );

                if (fullName != null) {
                    customerNames.put(customerId, fullName);
                }
            }

        } catch (JSONException e) {
            return Collections.emptyMap();
        }

        return customerNames;
    }

    private static String normalize(String value) {
        if (value == null) {
            return null;
        }

        String normalized = value.trim();

        return normalized.isEmpty() ? null : normalized;
    }
}
