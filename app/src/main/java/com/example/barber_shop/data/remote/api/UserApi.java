package com.example.barber_shop.data.remote.api;

import com.example.barber_shop.data.remote.dto.request.ChangePasswordRequest;
import com.example.barber_shop.data.remote.dto.request.UpdateProfileRequest;
import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.UserProfileResponse;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.PATCH;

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
}