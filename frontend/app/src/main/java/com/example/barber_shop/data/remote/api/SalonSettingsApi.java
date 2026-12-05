package com.example.barber_shop.data.remote.api;

import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.SalonSettingsResponse;

import java.util.Map;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.PATCH;

public interface SalonSettingsApi {

    @GET("salon-settings")
    Call<ApiResponse<SalonSettingsResponse>> getSalonSettings();

    @PATCH("salon-settings")
    Call<ApiResponse<SalonSettingsResponse>> updateSalonSettings(
            @Body Map<String, String> request
    );
}