
package com.example.barber_shop.data.model;

public final class BarberReview {

    private final Review review;
    private final String customerName;

    public BarberReview(Review review, String customerName) {
        if (review == null) {
            throw new IllegalArgumentException(
                    "Dữ liệu đánh giá không được để trống."
            );
        }

        this.review = review;
        this.customerName = customerName == null
                ? ""
                : customerName.trim();
    }

    public static BarberReview fromReview(
            Review review,
            String customerName
    ) {
        return new BarberReview(review, customerName);
    }

    public String getReviewId() {
        return review.getReviewId();
    }

    public String getBookingCode() {
        return review.getBookingCode();
    }

    public String getCustomerId() {
        return review.getCustomerId();
    }

    public String getBarberId() {
        return review.getBarberId();
    }

    public String getServiceId() {
        return review.getServiceId();
    }

    public String getCustomerName() {
        return customerName.isEmpty()
                ? "Khách hàng"
                : customerName;
    }

    public boolean hasCustomerName() {
        return !customerName.isEmpty();
    }

    public int getRating() {
        return review.getBarberRating();
    }

    public int getBarberRating() {
        return review.getBarberRating();
    }

    public int getServiceRating() {
        return review.getServiceRating();
    }

    public String getComment() {
        return review.getComment();
    }

    public long getCreatedAtMillis() {
        return review.getCreatedAtMillis();
    }

    public boolean hasComment() {
        return review.hasComment();
    }

    public boolean hasRelatedBooking() {
        return !review.getBookingCode().isEmpty();
    }
}
