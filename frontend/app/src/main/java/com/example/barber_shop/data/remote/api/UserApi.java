package com.example.barber_shop.data.remote.api;

import com.example.barber_shop.data.remote.dto.request.ChangePasswordRequest;
import com.example.barber_shop.data.remote.dto.request.UpdateProfileRequest;
import com.example.barber_shop.data.remote.dto.response.AdminCustomerPageResponse;
import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.UserProfileResponse;

import java.util.Map;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.PATCH;
import retrofit2.http.Path;
import retrofit2.http.Query;

public interface UserApi {

    @GET("users/me")
    Call<ApiResponse<UserProfileResponse>> getMyProfile();

    @PATCH("users/me")
    Call<ApiResponse<UserProfileResponse>> updateMyProfile(
            @Body UpdateProfileRequest request
    );

    @PATCH("users/me/password")
    Call<ApiResponse<Void>> changeMyPassword(
            @Body ChangePasswordRequest request
    );

    @GET("users/customers")
    Call<ApiResponse<AdminCustomerPageResponse>> getAdminCustomers(
            @Query("search") String search,
            @Query("status") String status,
            @Query("page") int page,
            @Query("limit") int limit
    );

    @GET("users/customers/{customerId}")
    Call<ApiResponse<UserProfileResponse>> getAdminCustomerById(
            @Path("customerId") String customerId
    );

    @PATCH("users/customers/{customerId}/status")
    Call<ApiResponse<UserProfileResponse>> updateCustomerStatus(
            @Path("customerId") String customerId,
            @Body Map<String, String> request
    );
}