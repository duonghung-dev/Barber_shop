
package com.example.barber_shop.data.remote.api;

import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.MyPromotionsResponse;
import com.example.barber_shop.data.remote.dto.response.PromotionPreviewResponse;
import com.example.barber_shop.data.remote.dto.response.PromotionResponse;

import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.POST;

public interface PromotionApi {

    @GET("promotions")
    Call<ApiResponse<List<PromotionResponse>>> getPublicPromotions();

    @GET("promotions/me")
    Call<ApiResponse<MyPromotionsResponse>> getMyPromotions();

    @POST("promotions/preview")
    Call<ApiResponse<PromotionPreviewResponse>> previewPromotion(
            @Body Map<String, String> request
    );
}
