
package com.example.barber_shop.data.remote.dto.response;

import com.google.gson.annotations.SerializedName;

public class PromotionPreviewResponse {

    @SerializedName("serviceId")
    private String serviceId;

    @SerializedName("appointmentDate")
    private String appointmentDate;

    @SerializedName("timezone")
    private String timezone;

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

    public String getServiceId() {
        return serviceId;
    }

    public String getAppointmentDate() {
        return appointmentDate;
    }

    public String getTimezone() {
        return timezone;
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

    public boolean hasPromotion() {
        return promotionId != null
                && !promotionId.trim().isEmpty();
    }

    public boolean hasDiscount() {
        return discountAmount > 0;
    }

    public boolean isBirthdayDayPromotion() {
        return PromotionResponse.TYPE_BIRTHDAY_DAY
                .equalsIgnoreCase(promotionType);
    }

    public boolean isBirthMonthPromotion() {
        return PromotionResponse.TYPE_BIRTH_MONTH
                .equalsIgnoreCase(promotionType);
    }

    public boolean isSeasonalPromotion() {
        return PromotionResponse.TYPE_SEASONAL
                .equalsIgnoreCase(promotionType);
    }
}
