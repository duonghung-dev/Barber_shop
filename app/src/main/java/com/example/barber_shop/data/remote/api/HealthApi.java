package com.example.barber_shop.data.remote.api;

import com.example.barber_shop.data.remote.dto.response.ApiResponse;

import retrofit2.Call;
import retrofit2.http.GET;

public interface HealthApi {

    @GET("health")
    Call<ApiResponse<Void>> checkHealth();

}
