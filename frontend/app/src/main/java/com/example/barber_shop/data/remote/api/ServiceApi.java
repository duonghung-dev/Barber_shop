
package com.example.barber_shop.data.remote.api;

import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.ServiceResponse;

import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.PATCH;
import retrofit2.http.POST;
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

    @GET("services/manage")
    Call<ApiResponse<List<ServiceResponse>>> getAdminServices(
            @Query("search") String search,
            @Query("status") String status
    );

    @GET("services/manage/{id}")
    Call<ApiResponse<ServiceResponse>> getAdminServiceById(
            @Path("id") String serviceId
    );

    @POST("services")
    Call<ApiResponse<ServiceResponse>> createAdminService(
            @Body Map<String, Object> request
    );

    @PATCH("services/{id}")
    Call<ApiResponse<ServiceResponse>> updateAdminService(
            @Path("id") String serviceId,
            @Body Map<String, Object> request
    );

    @PATCH("services/{id}/status")
    Call<ApiResponse<ServiceResponse>> updateAdminServiceStatus(
            @Path("id") String serviceId,
            @Body Map<String, String> request
    );
}
