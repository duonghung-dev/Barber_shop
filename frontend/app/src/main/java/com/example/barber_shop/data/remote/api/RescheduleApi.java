
package com.example.barber_shop.data.remote.api;

import androidx.annotation.Nullable;

import com.example.barber_shop.data.remote.dto.request.CreateRescheduleRequest;
import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.RescheduleResponse;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.Path;
import retrofit2.http.Query;

public interface RescheduleApi {

    @GET("reschedules/barber")
    Call<ApiResponse<List<RescheduleResponse>>>
    getBarberRescheduleRequests(
            @Nullable
            @Query("status") String status
    );

    @POST("reschedules/barber/bookings/{bookingId}")
    Call<ApiResponse<RescheduleResponse>>
    createBarberRescheduleRequest(
            @Path("bookingId") String bookingId,
            @Body CreateRescheduleRequest request
    );

    @GET("reschedules/manage")
    Call<ApiResponse<List<RescheduleResponse>>>
    getAdminRescheduleRequests(
            @Nullable
            @Query("status") String status
    );

    @GET("reschedules/manage/{requestId}")
    Call<ApiResponse<RescheduleResponse>>
    getAdminRescheduleRequestById(
            @Path("requestId") String requestId
    );
}
