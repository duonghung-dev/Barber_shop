
package com.example.barber_shop.data.remote.api;

import com.example.barber_shop.data.remote.dto.request.CreateTimeOffRequest;
import com.example.barber_shop.data.remote.dto.request.WeeklyScheduleRequest;
import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.AvailabilityResponse;
import com.example.barber_shop.data.remote.dto.response.TimeOffResponse;
import com.example.barber_shop.data.remote.dto.response.WeeklyScheduleResponse;
import com.google.gson.JsonObject;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Path;
import retrofit2.http.Query;

public interface ScheduleApi {

    @GET("schedules/me/weekly")
    Call<ApiResponse<JsonObject>> getMyWeeklySchedule();

    @GET("schedules/me/time-off")
    Call<ApiResponse<List<JsonObject>>> getMyTimeOff();

    @GET("schedules/me/weekly")
    Call<ApiResponse<WeeklyScheduleResponse>> getMyWeeklyScheduleDetails();

    @GET("schedules/me/time-off")
    Call<ApiResponse<List<TimeOffResponse>>> getMyTimeOffDetails();

    @PUT("schedules/me/weekly")
    Call<ApiResponse<WeeklyScheduleResponse>> replaceMyWeeklySchedule(
            @Body WeeklyScheduleRequest request
    );

    @POST("schedules/me/time-off")
    Call<ApiResponse<TimeOffResponse>> createMyTimeOff(
            @Body CreateTimeOffRequest request
    );

    @DELETE("schedules/me/time-off/{id}")
    Call<ApiResponse<TimeOffResponse>> deleteMyTimeOff(
            @Path("id") String timeOffId
    );

    @GET("schedules/availability")
    Call<ApiResponse<AvailabilityResponse>> getAvailability(
            @Query("barberId") String barberId,
            @Query("serviceId") String serviceId,
            @Query("date") String date
    );

    @GET("schedules/manage/{barberId}/weekly")
    Call<ApiResponse<WeeklyScheduleResponse>> getAdminWeeklySchedule(
            @Path("barberId") String barberId
    );

    @PUT("schedules/manage/{barberId}/weekly")
    Call<ApiResponse<WeeklyScheduleResponse>> replaceAdminWeeklySchedule(
            @Path("barberId") String barberId,
            @Body WeeklyScheduleRequest request
    );

    @GET("schedules/manage/{barberId}/time-off")
    Call<ApiResponse<List<TimeOffResponse>>> getAdminTimeOff(
            @Path("barberId") String barberId
    );

    @POST("schedules/manage/{barberId}/time-off")
    Call<ApiResponse<TimeOffResponse>> createAdminTimeOff(
            @Path("barberId") String barberId,
            @Body CreateTimeOffRequest request
    );

    @DELETE("schedules/manage/{barberId}/time-off/{id}")
    Call<ApiResponse<TimeOffResponse>> deleteAdminTimeOff(
            @Path("barberId") String barberId,
            @Path("id") String timeOffId
    );
}
