package com.example.barber_shop.data.remote.dto.response;

import com.google.gson.annotations.SerializedName;

public class NotificationUnreadCountResponse {

    @SerializedName("unreadCount")
    private int unreadCount;

    public int getUnreadCount() {
        return unreadCount;
    }

    public boolean hasUnreadNotifications() {
        return unreadCount > 0;
    }
}
