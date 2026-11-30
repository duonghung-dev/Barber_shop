package com.example.barber_shop.data.remote.dto.response;

import com.google.gson.annotations.SerializedName;

public class VerifyOtpResponse {

    @SerializedName("resetToken")
    private String resetToken;

    @SerializedName("expiresInSeconds")
    private long expiresInSeconds;

    public String getResetToken() {
        return resetToken;
    }

    public long getExpiresInSeconds() {
        return expiresInSeconds;
    }
}
