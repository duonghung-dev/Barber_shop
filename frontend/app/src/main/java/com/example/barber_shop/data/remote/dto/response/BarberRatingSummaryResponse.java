package com.example.barber_shop.data.remote.dto.response;

import com.google.gson.annotations.SerializedName;

import java.util.Collections;
import java.util.Map;

public class BarberRatingSummaryResponse {

    @SerializedName("barberId")
    private String barberId;

    @SerializedName("averageRating")
    private double averageRating;

    @SerializedName("totalReviews")
    private int totalReviews;

    @SerializedName("ratingDistribution")
    private Map<String, Integer> ratingDistribution;

    public String getBarberId() {
        return barberId;
    }

    public double getAverageRating() {
        return averageRating;
    }

    public int getTotalReviews() {
        return totalReviews;
    }

    public Map<String, Integer> getRatingDistribution() {

        return ratingDistribution == null
                ? Collections.emptyMap()
                : Collections.unmodifiableMap(ratingDistribution);
    }

    public int getRatingCount(int rating) {

        if (rating < 1 || rating > 5) {
            return 0;
        }

        if (ratingDistribution == null) {
            return 0;
        }

        Integer count = ratingDistribution.get(
                String.valueOf(rating)
        );

        return count == null ? 0 : count;
    }

    public int getOneStarCount() {
        return getRatingCount(1);
    }

    public int getTwoStarCount() {
        return getRatingCount(2);
    }

    public int getThreeStarCount() {
        return getRatingCount(3);
    }

    public int getFourStarCount() {
        return getRatingCount(4);
    }

    public int getFiveStarCount() {
        return getRatingCount(5);
    }

    public boolean hasReviews() {
        return totalReviews > 0;
    }

    public double getRatingPercentage(int rating) {

        if (totalReviews <= 0) {
            return 0.0;
        }

        return getRatingCount(rating)
                * 100.0 / totalReviews;
    }
}