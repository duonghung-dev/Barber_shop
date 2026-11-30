package com.example.barber_shop.data.remote.api;

import androidx.annotation.Nullable;

import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.BarberRatingSummaryResponse;
import com.example.barber_shop.data.remote.dto.response.PublicReviewResponse;
import com.google.gson.JsonArray;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.GET;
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
}