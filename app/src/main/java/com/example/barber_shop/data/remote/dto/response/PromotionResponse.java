
package com.example.barber_shop.data.remote.dto.response;

import com.google.gson.annotations.SerializedName;

public class PromotionResponse {

    public static final String TYPE_BIRTHDAY_DAY = "BIRTHDAY_DAY";
    public static final String TYPE_BIRTH_MONTH = "BIRTH_MONTH";
    public static final String TYPE_SEASONAL = "SEASONAL";

    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_INACTIVE = "INACTIVE";

    @SerializedName("id")
    private String id;

    @SerializedName("name")
    private String name;

    @SerializedName("description")
    private String description;

    @SerializedName("promotionType")
    private String promotionType;

    @SerializedName("discountPercent")
    private int discountPercent;

    @SerializedName("startDate")
    private String startDate;

    @SerializedName("endDate")
    private String endDate;

    @SerializedName("status")
    private String status;

    @SerializedName("isSystem")
    private boolean isSystem;

    @SerializedName("createdAt")
    private String createdAt;

    @SerializedName("updatedAt")
    private String updatedAt;

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public String getPromotionType() {
        return promotionType;
    }

    public int getDiscountPercent() {
        return discountPercent;
    }

    public String getStartDate() {
        return startDate;
    }

    public String getEndDate() {
        return endDate;
    }

    public String getStatus() {
        return status;
    }

    public boolean isSystem() {
        return isSystem;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public String getUpdatedAt() {
        return updatedAt;
    }

    public boolean isActive() {
        return STATUS_ACTIVE.equalsIgnoreCase(status);
    }

    public boolean isBirthdayDayPromotion() {
        return TYPE_BIRTHDAY_DAY.equalsIgnoreCase(promotionType);
    }

    public boolean isBirthMonthPromotion() {
        return TYPE_BIRTH_MONTH.equalsIgnoreCase(promotionType);
    }

    public boolean isSeasonalPromotion() {
        return TYPE_SEASONAL.equalsIgnoreCase(promotionType);
    }

    public String getPromotionTypeLabel() {
        if (isBirthdayDayPromotion()) {
            return "Ưu đãi ngày sinh nhật";
        }

        if (isBirthMonthPromotion()) {
            return "Ưu đãi tháng sinh";
        }

        if (isSeasonalPromotion()) {
            return "Ưu đãi theo mùa";
        }

        return "Khuyến mãi";
    }

    public boolean hasDateRange() {
        return startDate != null
                && !startDate.trim().isEmpty()
                && endDate != null
                && !endDate.trim().isEmpty();
    }
}
