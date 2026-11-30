package com.example.barber_shop.data.remote.api;

import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.SalonSettingsResponse;

import retrofit2.Call;
import retrofit2.http.GET;

public interface SalonSettingsApi {

    @GET("salon-settings")
    Call<ApiResponse<SalonSettingsResponse>> getSalonSettings();
}