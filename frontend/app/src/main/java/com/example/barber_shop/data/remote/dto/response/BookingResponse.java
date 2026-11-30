package com.example.barber_shop.data.remote.dto.response;

import com.google.gson.annotations.SerializedName;

public class BookingResponse {

    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_CONFIRMED = "CONFIRMED";
    public static final String STATUS_IN_PROGRESS = "IN_PROGRESS";
    public static final String STATUS_COMPLETED = "COMPLETED";
    public static final String STATUS_CANCELLED = "CANCELLED";

    @SerializedName("id")
    private String id;

    @SerializedName("customerId")
    private String customerId;

    @SerializedName("barberId")
    private String barberId;

    @SerializedName("branchId")
    private String branchId;

    @SerializedName("serviceId")
    private String serviceId;

    @SerializedName("startAt")
    private String startAt;

    @SerializedName("endAt")
    private String endAt;

    @SerializedName("note")
    private String note;

    @SerializedName("status")
    private String status;

    @SerializedName("originalPrice")
    private long originalPrice;

    @SerializedName("promotionId")
    private String promotionId;

    @SerializedName("promotionName")
    private String promotionName;

    @SerializedName("promotionType")
    private String promotionType;

    @SerializedName("discountPercent")
    private int discountPercent;

    @SerializedName("discountAmount")
    private long discountAmount;

    @SerializedName("finalPrice")
    private long finalPrice;

    @SerializedName("confirmedAt")
    private String confirmedAt;

    @SerializedName("startedAt")
    private String startedAt;

    @SerializedName("completedAt")
    private String completedAt;

    @SerializedName("cancellationReason")
    private String cancellationReason;

    @SerializedName("cancelledByUserId")
    private String cancelledByUserId;

    @SerializedName("cancelledByRole")
    private String cancelledByRole;

    @SerializedName("cancelledAt")
    private String cancelledAt;

    @SerializedName("createdAt")
    private String createdAt;

    @SerializedName("updatedAt")
    private String updatedAt;

    public String getId() {
        return id;
    }

    public String getCustomerId() {
        return customerId;
    }

    public String getBarberId() {
        return barberId;
    }

    public String getBranchId() {
        return branchId;
    }

    public String getServiceId() {
        return serviceId;
    }

    public String getStartAt() {
        return startAt;
    }

    public String getEndAt() {
        return endAt;
    }

    public String getNote() {
        return note;
    }

    public String getStatus() {
        return status;
    }

    public long getOriginalPrice() {
        return originalPrice;
    }

    public String getPromotionId() {
        return promotionId;
    }

    public String getPromotionName() {
        return promotionName;
    }

    public String getPromotionType() {
        return promotionType;
    }

    public int getDiscountPercent() {
        return discountPercent;
    }

    public long getDiscountAmount() {
        return discountAmount;
    }

    public long getFinalPrice() {
        return finalPrice;
    }

    public String getConfirmedAt() {
        return confirmedAt;
    }

    public String getStartedAt() {
        return startedAt;
    }

    public String getCompletedAt() {
        return completedAt;
    }

    public String getCancellationReason() {
        return cancellationReason;
    }

    public String getCancelledByUserId() {
        return cancelledByUserId;
    }

    public String getCancelledByRole() {
        return cancelledByRole;
    }

    public String getCancelledAt() {
        return cancelledAt;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public String getUpdatedAt() {
        return updatedAt;
    }

    public boolean isPending() {
        return STATUS_PENDING.equalsIgnoreCase(status);
    }

    public boolean isConfirmed() {
        return STATUS_CONFIRMED.equalsIgnoreCase(status);
    }

    public boolean isInProgress() {
        return STATUS_IN_PROGRESS.equalsIgnoreCase(status);
    }

    public boolean isCompleted() {
        return STATUS_COMPLETED.equalsIgnoreCase(status);
    }

    public boolean isCancelled() {
        return STATUS_CANCELLED.equalsIgnoreCase(status);
    }

    public boolean isPendingOrConfirmed() {
        return isPending() || isConfirmed();
    }

    public boolean hasPromotion() {
        return promotionId != null
                && !promotionId.trim().isEmpty();
    }
}