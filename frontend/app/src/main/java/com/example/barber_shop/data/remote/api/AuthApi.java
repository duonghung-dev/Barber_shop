package com.example.barber_shop.data.remote.api;

import com.example.barber_shop.data.remote.dto.request.ForgotPasswordRequest;
import com.example.barber_shop.data.remote.dto.request.LoginRequest;
import com.example.barber_shop.data.remote.dto.request.RegisterRequest;
import com.example.barber_shop.data.remote.dto.request.ResetPasswordRequest;
import com.example.barber_shop.data.remote.dto.request.VerifyOtpRequest;
import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.AuthMeResponse;
import com.example.barber_shop.data.remote.dto.response.LoginResponse;
import com.example.barber_shop.data.remote.dto.response.RegisterResponse;
import com.example.barber_shop.data.remote.dto.response.VerifyOtpResponse;

import java.util.Map;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.POST;

public interface AuthApi {

    @POST("auth/login")
    Call<ApiResponse<LoginResponse>> login(
            @Body LoginRequest request
    );

    @POST("auth/register")
    Call<ApiResponse<RegisterResponse>> register(
            @Body RegisterRequest request
    );

    @GET("auth/me")
    Call<ApiResponse<AuthMeResponse>> getCurrentUser();

    @POST("auth/forgot-password")
    Call<ApiResponse<Void>> forgotPassword(
            @Body ForgotPasswordRequest request
    );

    @POST("auth/resend-otp")
    Call<ApiResponse<Void>> resendOtp(
            @Body ForgotPasswordRequest request
    );

    @POST("auth/verify-otp")
    Call<ApiResponse<VerifyOtpResponse>> verifyOtp(
            @Body VerifyOtpRequest request
    );

    @POST("auth/reset-password")
    Call<ApiResponse<Void>> resetPassword(
            @Body ResetPasswordRequest request
    );

    @POST("auth/refresh-token")
    Call<ApiResponse<LoginResponse>> refreshToken(
            @Body Map<String, String> request
    );

    @POST("auth/logout")
    Call<ApiResponse<Void>> logout(
            @Body Map<String, String> request
    );
}