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
import retrofit2.http.PATCH;
import retrofit2.http.POST;
import retrofit2.http.Path;
import retrofit2.http.Query;

public interface PromotionApi {

    @GET("promotions")
    Call<ApiResponse<List<PromotionResponse>>> getPublicPromotions();

    @GET("promotions/me")
    Call<ApiResponse<MyPromotionsResponse>> getMyPromotions();

    @POST("promotions/preview")
    Call<ApiResponse<PromotionPreviewResponse>> previewPromotion(
            @Body Map<String, String> request
    );

    @GET("promotions/manage")
    Call<ApiResponse<List<PromotionResponse>>> getAdminPromotions(
            @Query("search") String search,
            @Query("promotionType") String promotionType,
            @Query("status") String status
    );

    @GET("promotions/manage/{id}")
    Call<ApiResponse<PromotionResponse>> getAdminPromotionById(
            @Path("id") String promotionId
    );

    @POST("promotions")
    Call<ApiResponse<PromotionResponse>> createAdminPromotion(
            @Body Map<String, Object> request
    );

    @PATCH("promotions/{id}")
    Call<ApiResponse<PromotionResponse>> updateAdminPromotion(
            @Path("id") String promotionId,
            @Body Map<String, Object> request
    );

    @PATCH("promotions/{id}/status")
    Call<ApiResponse<PromotionResponse>> updateAdminPromotionStatus(
            @Path("id") String promotionId,
            @Body Map<String, String> request
    );
}