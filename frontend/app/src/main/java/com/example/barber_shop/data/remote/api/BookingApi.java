package com.example.barber_shop.data.remote.api;

import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.BookingResponse;

import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.PATCH;
import retrofit2.http.POST;
import retrofit2.http.Path;
import retrofit2.http.Query;

public interface BookingApi {

    @POST("bookings")
    Call<ApiResponse<BookingResponse>> createBooking(
            @Body Map<String, String> request
    );

    @GET("bookings/me")
    Call<ApiResponse<List<BookingResponse>>> getMyBookings();

    @GET("bookings/me")
    Call<ApiResponse<List<BookingResponse>>> getMyBookingsFiltered(
            @Query("status") String status,
            @Query("startFrom") String startFrom,
            @Query("startTo") String startTo
    );

    @GET("bookings/me/{id}")
    Call<ApiResponse<BookingResponse>> getMyBookingById(
            @Path("id") String bookingId
    );

    @PATCH("bookings/me/{id}/cancel")
    Call<ApiResponse<BookingResponse>> cancelMyBooking(
            @Path("id") String bookingId,
            @Body Map<String, String> request
    );

    @GET("bookings/barber")
    Call<ApiResponse<List<BookingResponse>>> getBarberBookings(
            @Query("status") String status,
            @Query("startFrom") String startFrom,
            @Query("startTo") String startTo
    );

    @GET("bookings/barber/today")
    Call<ApiResponse<List<BookingResponse>>> getBarberTodayBookings();

    @GET("bookings/barber/{id}")
    Call<ApiResponse<BookingResponse>> getBarberBookingById(
            @Path("id") String bookingId
    );

    @PATCH("bookings/barber/{id}/status")
    Call<ApiResponse<BookingResponse>> updateBarberBookingStatus(
            @Path("id") String bookingId,
            @Body Map<String, String> request
    );

    @GET("bookings/manage")
    Call<ApiResponse<List<BookingResponse>>> getAdminBookings();

    @GET("bookings/manage")
    Call<ApiResponse<List<BookingResponse>>> getAdminBookings(
            @Query("customerId") String customerId,
            @Query("barberId") String barberId,
            @Query("branchId") String branchId,
            @Query("serviceId") String serviceId,
            @Query("status") String status,
            @Query("startFrom") String startFrom,
            @Query("startTo") String startTo
    );

    @GET("bookings/manage/{id}")
    Call<ApiResponse<BookingResponse>> getAdminBookingById(
            @Path("id") String bookingId
    );

    @PATCH("bookings/manage/{id}/confirm")
    Call<ApiResponse<BookingResponse>> confirmAdminBooking(
            @Path("id") String bookingId
    );

    @PATCH("bookings/manage/{id}/cancel")
    Call<ApiResponse<BookingResponse>> cancelAdminBooking(
            @Path("id") String bookingId,
            @Body Map<String, String> request
    );
}