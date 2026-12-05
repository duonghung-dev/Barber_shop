
package com.example.barber_shop.data.remote.api;

import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.BranchResponse;

import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.PATCH;
import retrofit2.http.POST;
import retrofit2.http.Path;
import retrofit2.http.Query;

public interface BranchApi {

    @GET("branches")
    Call<ApiResponse<List<BranchResponse>>> getPublicBranches();

    @GET("branches")
    Call<ApiResponse<List<BranchResponse>>> searchPublicBranches(
            @Query("search") String search
    );

    @GET("branches/{id}")
    Call<ApiResponse<BranchResponse>> getPublicBranchById(
            @Path("id") String branchId
    );

    @GET("branches/manage")
    Call<ApiResponse<List<BranchResponse>>> getAdminBranches(
            @Query("search") String search,
            @Query("status") String status
    );

    @GET("branches/manage/{id}")
    Call<ApiResponse<BranchResponse>> getAdminBranchById(
            @Path("id") String branchId
    );

    @POST("branches")
    Call<ApiResponse<BranchResponse>> createAdminBranch(
            @Body Map<String, String> request
    );

    @PATCH("branches/{id}")
    Call<ApiResponse<BranchResponse>> updateAdminBranch(
            @Path("id") String branchId,
            @Body Map<String, String> request
    );

    @PATCH("branches/{id}/status")
    Call<ApiResponse<BranchResponse>> updateAdminBranchStatus(
            @Path("id") String branchId,
            @Body Map<String, String> request
    );
}
