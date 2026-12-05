package com.example.barber_shop.data.remote.api;

import androidx.annotation.Nullable;

import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.BarberRatingSummaryResponse;
import com.example.barber_shop.data.remote.dto.response.PublicReviewResponse;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.PATCH;
import retrofit2.http.Path;
import retrofit2.http.Query;

public interface ReviewApi {

    @GET("reviews/barbers/{barberId}/summary")
    Call<ApiResponse<BarberRatingSummaryResponse>> getPublicBarberRatingSummary(
            @Path("barberId") String barberId
    );

    @GET("reviews/barbers/{barberId}")
    Call<ApiResponse<List<PublicReviewResponse>>> getPublicBarberReviews(
            @Path("barberId") String barberId
    );

    @GET("reviews/barbers/{barberId}")
    Call<ApiResponse<List<PublicReviewResponse>>> getPublicBarberReviewsByRating(
            @Path("barberId") String barberId,
            @Query("rating") int rating
    );

    @GET("reviews/barber/me")
    Call<ApiResponse<JsonArray>> getMyBarberReviews(
            @Nullable @Query("status") String status,
            @Nullable @Query("rating") Integer rating
    );

    @GET("reviews/manage")
    Call<ApiResponse<JsonArray>> getAdminReviews(
            @Nullable @Query("bookingId") String bookingId,
            @Nullable @Query("customerId") String customerId,
            @Nullable @Query("barberId") String barberId,
            @Nullable @Query("branchId") String branchId,
            @Nullable @Query("serviceId") String serviceId,
            @Nullable @Query("status") String status,
            @Nullable @Query("rating") Integer rating
    );

    @GET("reviews/manage/{reviewId}")
    Call<ApiResponse<JsonObject>> getAdminReviewById(
            @Path("reviewId") String reviewId
    );

    @PATCH("reviews/manage/{reviewId}/moderation")
    Call<ApiResponse<JsonObject>> moderateAdminReview(
            @Path("reviewId") String reviewId,
            @Body Map<String, String> request
    );
}