package com.example.barber_shop.data.remote.api;

import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.BarberDashboardResponse;

import retrofit2.Call;
import retrofit2.http.GET;

public interface DashboardApi {

    @GET("dashboard/barber/me")
    Call<ApiResponse<BarberDashboardResponse>> getBarberDashboard();
}