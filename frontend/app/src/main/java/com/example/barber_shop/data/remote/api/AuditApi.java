package com.example.barber_shop.data.remote.api;

import com.example.barber_shop.data.remote.dto.response.AdminAuditLogPageResponse;
import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.AuditLogResponse;

import retrofit2.Call;
import retrofit2.http.GET;
import retrofit2.http.Path;
import retrofit2.http.Query;

public interface AuditApi {

    @GET("audit/manage")
    Call<ApiResponse<AdminAuditLogPageResponse>> getAdminAuditLogs(
            @Query("actorUserId") String actorUserId,
            @Query("actorRole") String actorRole,
            @Query("action") String action,
            @Query("entityType") String entityType,
            @Query("entityId") String entityId,
            @Query("from") String from,
            @Query("to") String to,
            @Query("page") long page,
            @Query("limit") int limit
    );

    @GET("audit/manage/{auditId}")
    Call<ApiResponse<AuditLogResponse>> getAdminAuditLogById(
            @Path("auditId") String auditId
    );
}