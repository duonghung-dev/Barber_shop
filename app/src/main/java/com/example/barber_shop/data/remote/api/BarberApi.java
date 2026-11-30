
package com.example.barber_shop.data.remote.api;

import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.BarberResponse;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.GET;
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

}
