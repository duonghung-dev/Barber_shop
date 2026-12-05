
package com.example.barber_shop.data.remote.api;

import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.BarberResponse;
import com.example.barber_shop.data.remote.dto.response.BarberAccountResponse;

import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.PATCH;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Path;
import retrofit2.http.Query;

public interface BarberApi {

    @GET("barbers")
    Call<ApiResponse<List<BarberResponse>>> getPublicBarbers();

    @GET("barbers")
    Call<ApiResponse<List<BarberResponse>>> searchPublicBarbers(
            @Query("search") String search
    );

    @GET("barbers")
    Call<ApiResponse<List<BarberResponse>>> getPublicBarbersByBranch(
            @Query("branchId") String branchId
    );

    @GET("barbers")
    Call<ApiResponse<List<BarberResponse>>> getPublicBarbersByService(
            @Query("serviceId") String serviceId
    );

    @GET("barbers")
    Call<ApiResponse<List<BarberResponse>>> filterPublicBarbers(
            @Query("search") String search,
            @Query("branchId") String branchId,
            @Query("serviceId") String serviceId
    );

    @GET("barbers/{id}")
    Call<ApiResponse<BarberResponse>> getPublicBarberById(
            @Path("id") String barberId
    );

    @GET("barbers/manage")
    Call<ApiResponse<List<BarberResponse>>> getAdminBarbers(
            @Query("search") String search,
            @Query("branchId") String branchId,
            @Query("serviceId") String serviceId,
            @Query("status") String status
    );

    @GET("barbers/manage/{id}")
    Call<ApiResponse<BarberResponse>> getAdminBarberById(
            @Path("id") String barberId
    );

    @POST("barbers")
    Call<ApiResponse<BarberResponse>> createAdminBarber(
            @Body Map<String, Object> request
    );

    @PATCH("barbers/{id}")
    Call<ApiResponse<BarberResponse>> updateAdminBarber(
            @Path("id") String barberId,
            @Body Map<String, Object> request
    );

    @PATCH("barbers/{id}/status")
    Call<ApiResponse<BarberResponse>> updateAdminBarberStatus(
            @Path("id") String barberId,
            @Body Map<String, String> request
    );

    @POST("barbers/{id}/account")
    Call<ApiResponse<BarberAccountResponse>> createBarberAccount(
            @Path("id") String barberId,
            @Body Map<String, String> request
    );

    @PUT("barbers/{id}/services")
    Call<ApiResponse<BarberResponse>> replaceAdminBarberServices(
            @Path("id") String barberId,
            @Body Map<String, List<String>> request
    );
}
