package com.example.barber_shop.data.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.regex.Pattern;

public final class BarberStatistics {

    public static final String PERIOD_LAST_7_DAYS = "LAST_7_DAYS";
    public static final String PERIOD_LAST_30_DAYS = "LAST_30_DAYS";
    public static final String PERIOD_THIS_MONTH = "THIS_MONTH";
    public static final String PERIOD_ALL = "ALL";

    private static final Pattern UUID_PATTERN = Pattern.compile(
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$"
    );

    private final String barberId;
    private final String period;
    private final String periodDescription;

    private final int totalBookings;
    private final int pendingBookings;
    private final int confirmedBookings;
    private final int inProgressBookings;
    private final int completedBookings;
    private final int cancelledBookings;

    private final double completionRate;
    private final long estimatedRevenue;
    private final int servedCustomerCount;

    private final double averageBarberRating;
    private final int totalReviews;
    private final int visibleReviews;
    private final int hiddenReviews;

    private final int[] ratingDistribution;

    private final boolean detailedStatistics;

    public BarberStatistics(
            String barberId,
            String period,
            String periodDescription,
            int totalBookings,
            int pendingBookings,
            int confirmedBookings,
            int completedBookings,
            int cancelledBookings,
            double completionRate,
            double averageBarberRating,
            int totalReviews
    ) {
        this(
                barberId,
                period,
                periodDescription,
                totalBookings,
                pendingBookings,
                confirmedBookings,
                0,
                completedBookings,
                cancelledBookings,
                completionRate,
                0L,
                0,
                averageBarberRating,
                totalReviews,
                0,
                0,
                null,
                false
        );
    }

    public BarberStatistics(
            String barberId,
            String period,
            String periodDescription,
            int totalBookings,
            int pendingBookings,
            int confirmedBookings,
            int inProgressBookings,
            int completedBookings,
            int cancelledBookings,
            long estimatedRevenue,
            int servedCustomerCount,
            double averageBarberRating,
            int totalReviews,
            int visibleReviews,
            int hiddenReviews,
            int[] ratingDistribution
    ) {
        this(
                barberId,
                period,
                periodDescription,
                totalBookings,
                pendingBookings,
                confirmedBookings,
                inProgressBookings,
                completedBookings,
                cancelledBookings,
                calculatePercentage(
                        completedBookings,
                        totalBookings
                ),
                estimatedRevenue,
                servedCustomerCount,
                averageBarberRating,
                totalReviews,
                visibleReviews,
                hiddenReviews,
                ratingDistribution,
                true
        );
    }

    private BarberStatistics(
            String barberId,
            String period,
            String periodDescription,
            int totalBookings,
            int pendingBookings,
            int confirmedBookings,
            int inProgressBookings,
            int completedBookings,
            int cancelledBookings,
            double completionRate,
            long estimatedRevenue,
            int servedCustomerCount,
            double averageBarberRating,
            int totalReviews,
            int visibleReviews,
            int hiddenReviews,
            int[] ratingDistribution,
            boolean detailedStatistics
    ) {
        String normalizedBarberId =
                normalizeId(barberId);

        validateBarberId(
                normalizedBarberId,
                totalBookings,
                totalReviews,
                detailedStatistics
        );

        if (!isValidPeriod(period)) {
            throw new IllegalArgumentException(
                    "Khoảng thời gian thống kê không hợp lệ."
            );
        }

        if (periodDescription == null
                || periodDescription.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "Mô tả khoảng thời gian không hợp lệ."
            );
        }

        validateBookingCounts(
                totalBookings,
                pendingBookings,
                confirmedBookings,
                inProgressBookings,
                completedBookings,
                cancelledBookings
        );

        validateCompletionRate(
                completionRate,
                totalBookings
        );

        if (totalReviews < 0) {
            throw new IllegalArgumentException(
                    "Số lượng đánh giá không được âm."
            );
        }

        int[] distributionCopy =
                ratingDistribution == null
                        ? null
                        : ratingDistribution.clone();

        if (detailedStatistics) {
            validateRevenue(
                    estimatedRevenue,
                    completedBookings
            );

            validateServedCustomers(
                    servedCustomerCount,
                    completedBookings
            );

            validateReviewCounts(
                    totalReviews,
                    visibleReviews,
                    hiddenReviews
            );

            validateAverageRating(
                    averageBarberRating,
                    visibleReviews
            );

            validateRatingDistribution(
                    distributionCopy,
                    visibleReviews,
                    averageBarberRating
            );

        } else {
            validateAverageRating(
                    averageBarberRating,
                    totalReviews
            );
        }

        this.barberId = normalizedBarberId;
        this.period = period;
        this.periodDescription = periodDescription.trim();

        this.totalBookings = totalBookings;
        this.pendingBookings = pendingBookings;
        this.confirmedBookings = confirmedBookings;
        this.inProgressBookings = inProgressBookings;
        this.completedBookings = completedBookings;
        this.cancelledBookings = cancelledBookings;

        this.completionRate = completionRate;
        this.estimatedRevenue = estimatedRevenue;
        this.servedCustomerCount = servedCustomerCount;

        this.averageBarberRating = averageBarberRating;
        this.totalReviews = totalReviews;
        this.visibleReviews = visibleReviews;
        this.hiddenReviews = hiddenReviews;

        this.ratingDistribution = distributionCopy;
        this.detailedStatistics = detailedStatistics;
    }

    private static void validateBarberId(
            String barberId,
            int totalBookings,
            int totalReviews,
            boolean detailedStatistics
    ) {
        if (!detailedStatistics) {
            if (barberId == null) {
                throw new IllegalArgumentException(
                        "Không xác định được Barber cần thống kê."
                );
            }

            return;
        }

        if (barberId == null) {
            if (totalBookings == 0 && totalReviews == 0) {
                return;
            }

            throw new IllegalArgumentException(
                    "Không xác định được UUID hồ sơ Barber."
            );
        }

        if (!UUID_PATTERN.matcher(barberId).matches()) {
            throw new IllegalArgumentException(
                    "UUID hồ sơ Barber không hợp lệ."
            );
        }
    }

    private static void validateBookingCounts(
            int totalBookings,
            int pendingBookings,
            int confirmedBookings,
            int inProgressBookings,
            int completedBookings,
            int cancelledBookings
    ) {
        if (totalBookings < 0
                || pendingBookings < 0
                || confirmedBookings < 0
                || inProgressBookings < 0
                || completedBookings < 0
                || cancelledBookings < 0) {
            throw new IllegalArgumentException(
                    "Số lượng lịch hẹn không được âm."
            );
        }

        long totalByStatus =
                (long) pendingBookings
                        + confirmedBookings
                        + inProgressBookings
                        + completedBookings
                        + cancelledBookings;

        if (totalByStatus != totalBookings) {
            throw new IllegalArgumentException(
                    "Tổng các trạng thái không khớp tổng lịch hẹn."
            );
        }
    }

    private static void validateCompletionRate(
            double completionRate,
            int totalBookings
    ) {
        if (Double.isNaN(completionRate)
                || Double.isInfinite(completionRate)
                || completionRate < 0.0
                || completionRate > 100.0
                || (totalBookings == 0
                && completionRate != 0.0)) {
            throw new IllegalArgumentException(
                    "Tỷ lệ hoàn thành không hợp lệ."
            );
        }
    }

    private static void validateRevenue(
            long estimatedRevenue,
            int completedBookings
    ) {
        if (estimatedRevenue < 0) {
            throw new IllegalArgumentException(
                    "Doanh thu ước tính không được âm."
            );
        }

        if (completedBookings == 0
                && estimatedRevenue != 0L) {
            throw new IllegalArgumentException(
                    "Không thể có doanh thu khi chưa hoàn thành lịch hẹn."
            );
        }
    }

    private static void validateServedCustomers(
            int servedCustomerCount,
            int completedBookings
    ) {
        if (servedCustomerCount < 0
                || servedCustomerCount > completedBookings) {
            throw new IllegalArgumentException(
                    "Số khách hàng đã phục vụ không hợp lệ."
            );
        }

        if (completedBookings > 0
                && servedCustomerCount == 0) {
            throw new IllegalArgumentException(
                    "Thiếu dữ liệu khách hàng của lịch hẹn đã hoàn thành."
            );
        }
    }

    private static void validateReviewCounts(
            int totalReviews,
            int visibleReviews,
            int hiddenReviews
    ) {
        if (totalReviews < 0
                || visibleReviews < 0
                || hiddenReviews < 0) {
            throw new IllegalArgumentException(
                    "Số lượng đánh giá không được âm."
            );
        }

        long totalByStatus =
                (long) visibleReviews + hiddenReviews;

        if (totalByStatus != totalReviews) {
            throw new IllegalArgumentException(
                    "Tổng đánh giá không khớp với trạng thái kiểm duyệt."
            );
        }
    }

    private static void validateAverageRating(
            double averageRating,
            int reviewCount
    ) {
        if (Double.isNaN(averageRating)
                || Double.isInfinite(averageRating)
                || (reviewCount == 0 && averageRating != 0.0)
                || (reviewCount > 0
                && (averageRating < Review.MIN_RATING
                || averageRating > Review.MAX_RATING))) {
            throw new IllegalArgumentException(
                    "Điểm đánh giá Barber không hợp lệ."
            );
        }
    }

    private static void validateRatingDistribution(
            int[] ratingDistribution,
            int visibleReviews,
            double averageRating
    ) {
        if (ratingDistribution == null
                || ratingDistribution.length
                != Review.MAX_RATING + 1) {
            throw new IllegalArgumentException(
                    "Phân bố số sao không hợp lệ."
            );
        }

        if (ratingDistribution[0] != 0) {
            throw new IllegalArgumentException(
                    "Không hỗ trợ đánh giá 0 sao."
            );
        }

        long totalRatingCount = 0L;
        long weightedRating = 0L;

        for (int rating = Review.MIN_RATING;
             rating <= Review.MAX_RATING;
             rating++) {

            int count = ratingDistribution[rating];

            if (count < 0) {
                throw new IllegalArgumentException(
                        "Số lượng đánh giá theo sao không được âm."
                );
            }

            totalRatingCount += count;

            weightedRating += (long) rating * count;
        }

        if (totalRatingCount != visibleReviews) {
            throw new IllegalArgumentException(
                    "Phân bố số sao không khớp số đánh giá công khai."
            );
        }

        double expectedAverage =
                calculateAverageRating(
                        weightedRating,
                        visibleReviews
                );

        if (Double.compare(
                expectedAverage,
                averageRating
        ) != 0) {
            throw new IllegalArgumentException(
                    "Điểm trung bình không khớp phân bố số sao."
            );
        }
    }

    private static double calculateAverageRating(
            long weightedRating,
            int reviewCount
    ) {
        if (reviewCount == 0) {
            return 0.0;
        }

        return BigDecimal.valueOf(weightedRating)
                .divide(
                        BigDecimal.valueOf(reviewCount),
                        2,
                        RoundingMode.HALF_UP
                )
                .doubleValue();
    }

    private static double calculatePercentage(
            int part,
            int total
    ) {
        if (total == 0) {
            return 0.0;
        }

        return Math.round(
                (part / (double) total) * 10000.0
        ) / 100.0;
    }

    private static String normalizeId(
            String barberId
    ) {
        if (barberId == null) {
            return null;
        }

        String normalized = barberId.trim();

        return normalized.isEmpty()
                ? null
                : normalized;
    }

    private void requireDetailedStatistics() {
        if (!detailedStatistics) {
            throw new IllegalStateException(
                    "Dữ liệu thống kê chi tiết chưa được cung cấp."
            );
        }
    }

    public static boolean isValidPeriod(
            String period
    ) {
        return PERIOD_LAST_7_DAYS.equals(period)
                || PERIOD_LAST_30_DAYS.equals(period)
                || PERIOD_THIS_MONTH.equals(period)
                || PERIOD_ALL.equals(period);
    }

    public String getBarberId() {
        return barberId;
    }

    public boolean hasBarberId() {
        return barberId != null;
    }

    public String getPeriod() {
        return period;
    }

    public String getPeriodDescription() {
        return periodDescription;
    }

    public int getTotalBookings() {
        return totalBookings;
    }

    public int getPendingBookings() {
        return pendingBookings;
    }

    public int getConfirmedBookings() {
        return confirmedBookings;
    }

    public int getInProgressBookings() {
        requireDetailedStatistics();

        return inProgressBookings;
    }

    public int getCompletedBookings() {
        return completedBookings;
    }

    public int getCancelledBookings() {
        return cancelledBookings;
    }

    public int getActiveBookings() {
        requireDetailedStatistics();

        return pendingBookings
                + confirmedBookings
                + inProgressBookings;
    }

    public double getCompletionRate() {
        return completionRate;
    }

    public double getCancellationRate() {
        return calculatePercentage(
                cancelledBookings,
                totalBookings
        );
    }

    public double getPendingPercentage() {
        return calculatePercentage(
                pendingBookings,
                totalBookings
        );
    }

    public double getConfirmedPercentage() {
        return calculatePercentage(
                confirmedBookings,
                totalBookings
        );
    }

    public double getInProgressPercentage() {
        requireDetailedStatistics();

        return calculatePercentage(
                inProgressBookings,
                totalBookings
        );
    }

    public double getCompletedPercentage() {
        return calculatePercentage(
                completedBookings,
                totalBookings
        );
    }

    public double getCancelledPercentage() {
        return calculatePercentage(
                cancelledBookings,
                totalBookings
        );
    }

    public long getEstimatedRevenue() {
        requireDetailedStatistics();

        return estimatedRevenue;
    }

    public int getServedCustomerCount() {
        requireDetailedStatistics();

        return servedCustomerCount;
    }

    public double getAverageBarberRating() {
        return averageBarberRating;
    }

    public int getTotalReviews() {
        return totalReviews;
    }

    public int getVisibleReviews() {
        requireDetailedStatistics();

        return visibleReviews;
    }

    public int getHiddenReviews() {
        requireDetailedStatistics();

        return hiddenReviews;
    }

    public int getRatingCount(
            int rating
    ) {
        requireDetailedStatistics();

        if (rating < Review.MIN_RATING
                || rating > Review.MAX_RATING) {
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
        return calculatePercentage(
                getRatingCount(rating),
                visibleReviews
        );
    }

    public int[] getRatingDistribution() {
        requireDetailedStatistics();

        return ratingDistribution.clone();
    }

    public boolean hasBookings() {
        return totalBookings > 0;
    }

    public boolean hasCompletedBookings() {
        return completedBookings > 0;
    }

    public boolean hasActiveBookings() {
        return getActiveBookings() > 0;
    }

    public boolean hasReviews() {
        return totalReviews > 0;
    }

    public boolean hasVisibleReviews() {
        requireDetailedStatistics();

        return visibleReviews > 0;
    }

    public boolean hasHiddenReviews() {
        requireDetailedStatistics();

        return hiddenReviews > 0;
    }

    public boolean hasRevenue() {
        return getEstimatedRevenue() > 0L;
    }

    public boolean hasServedCustomers() {
        return getServedCustomerCount() > 0;
    }

    public boolean hasDetailedStatistics() {
        return detailedStatistics;
    }
}