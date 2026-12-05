package com.example.barber_shop.data.remote.api;

import com.example.barber_shop.data.remote.dto.response.AdminDashboardResponse;
import com.example.barber_shop.data.remote.dto.response.AdminStatisticsResponse;
import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.BarberDashboardResponse;

import retrofit2.Call;
import retrofit2.http.GET;
import retrofit2.http.Query;

public interface DashboardApi {

    @GET("dashboard/barber/me")
    Call<ApiResponse<BarberDashboardResponse>> getBarberDashboard();

    @GET("dashboard/admin/overview")
    Call<ApiResponse<AdminDashboardResponse>> getAdminDashboard(
            @Query("from") String from,
            @Query("to") String to,
            @Query("branchId") String branchId
    );

    @GET("dashboard/admin/bookings")
    Call<ApiResponse<AdminStatisticsResponse.BookingStatistics>>
    getAdminBookingStatistics(
            @Query("from") String from,
            @Query("to") String to,
            @Query("branchId") String branchId,
            @Query("groupBy") String groupBy
    );

    @GET("dashboard/admin/barbers")
    Call<ApiResponse<AdminStatisticsResponse.BarberStatistics>>
    getAdminBarberStatistics(
            @Query("from") String from,
            @Query("to") String to,
            @Query("branchId") String branchId
    );

    @GET("dashboard/admin/branches")
    Call<ApiResponse<AdminStatisticsResponse.BranchStatistics>>
    getAdminBranchStatistics(
            @Query("from") String from,
            @Query("to") String to,
            @Query("branchId") String branchId
    );
}