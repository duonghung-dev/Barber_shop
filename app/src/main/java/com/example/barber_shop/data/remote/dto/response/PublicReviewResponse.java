package com.example.barber_shop.data.remote.dto.response;

import com.google.gson.annotations.SerializedName;

public class PublicReviewResponse {

    @SerializedName("id")
    private String id;

    @SerializedName("barberId")
    private String barberId;

    @SerializedName("serviceId")
    private String serviceId;

    @SerializedName("rating")
    private int rating;

    @SerializedName("comment")
    private String comment;

    @SerializedName("createdAt")
    private String createdAt;

    public String getId() {
        return id;
    }

    public String getBarberId() {
        return barberId;
    }

    public String getServiceId() {
        return serviceId;
    }

    public int getRating() {
        return rating;
    }

    public String getComment() {
        return comment == null ? "" : comment;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public boolean hasComment() {
        return comment != null
                && !comment.trim().isEmpty();
    }

    public boolean hasCreatedAt() {
        return createdAt != null
                && !createdAt.trim().isEmpty();
    }

    public boolean isValidRating() {
        return rating >= 1 && rating <= 5;
    }

    public boolean isValid() {
        return id != null
                && !id.trim().isEmpty()
                && barberId != null
                && !barberId.trim().isEmpty()
                && serviceId != null
                && !serviceId.trim().isEmpty()
                && isValidRating();
    }
}