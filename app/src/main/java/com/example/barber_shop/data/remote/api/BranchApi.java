
package com.example.barber_shop.data.remote.api;

import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.BranchResponse;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.GET;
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

}
