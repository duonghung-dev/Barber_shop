
package com.example.barber_shop.data.remote.dto.response;

import com.google.gson.annotations.SerializedName;

import java.util.Collections;
import java.util.List;

public class MyPromotionsResponse {

    @SerializedName("date")
    private String date;

    @SerializedName("timezone")
    private String timezone;

    @SerializedName("promotions")
    private List<PromotionResponse> promotions;

    public String getDate() {
        return date;
    }

    public String getTimezone() {
        return timezone;
    }

    public List<PromotionResponse> getPromotions() {
        if (promotions == null) {
            return Collections.emptyList();
        }

        return promotions;
    }

    public int getPromotionCount() {
        return getPromotions().size();
    }

    public boolean hasPromotions() {
        return !getPromotions().isEmpty();
    }
}

