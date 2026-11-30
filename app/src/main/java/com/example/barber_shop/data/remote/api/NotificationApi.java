
package com.example.barber_shop.data.remote.api;

import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.NotificationUnreadCountResponse;
import com.google.gson.JsonObject;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.GET;
import retrofit2.http.PATCH;
import retrofit2.http.Path;
import retrofit2.http.Query;

public interface NotificationApi {

    @GET("notifications/me")
    Call<ApiResponse<List<JsonObject>>> getMyNotifications();

    @GET("notifications/me")
    Call<ApiResponse<List<JsonObject>>> getMyNotificationsByStatus(
            @Query("status") String status
    );

    @GET("notifications/me/unread-count")
    Call<ApiResponse<NotificationUnreadCountResponse>> getMyUnreadCount();

    @GET("notifications/me/{notificationId}")
    Call<ApiResponse<JsonObject>> getMyNotificationById(
            @Path("notificationId") String notificationId
    );

    @PATCH("notifications/me/{notificationId}/read")
    Call<ApiResponse<JsonObject>> markMyNotificationAsRead(
            @Path("notificationId") String notificationId
    );

    @PATCH("notifications/me/read-all")
    Call<ApiResponse<JsonObject>> markAllMyNotificationsAsRead();
}
