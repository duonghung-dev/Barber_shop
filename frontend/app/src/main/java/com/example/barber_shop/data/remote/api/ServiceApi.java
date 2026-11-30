
package com.example.barber_shop.data.remote.api;

import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.ServiceResponse;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.GET;
import retrofit2.http.Path;
import retrofit2.http.Query;

public interface ServiceApi {

    @GET("services")
    Call<ApiResponse<List<ServiceResponse>>> getPublicServices();

    @GET("services")
    Call<ApiResponse<List<ServiceResponse>>> searchPublicServices(
            @Query("search") String search
    );

    @GET("services/{id}")
    Call<ApiResponse<ServiceResponse>> getPublicServiceById(
            @Path("id") String serviceId
    );

}
