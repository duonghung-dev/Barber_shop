package com.example.barber_shop.data.remote.dto.request;

import com.google.gson.annotations.SerializedName;

public class ResetPasswordRequest {

    @SerializedName("email")
    private final String email;

    @SerializedName("resetToken")
    private final String resetToken;

    @SerializedName("newPassword")
    private final String newPassword;

    public ResetPasswordRequest(
            String email,
            String resetToken,
            String newPassword
    ) {
        this.email = email;
        this.resetToken = resetToken;
        this.newPassword = newPassword;
    }

    public String getEmail() {
        return email;
    }

    public String getResetToken() {
        return resetToken;
    }

    public String getNewPassword() {
        return newPassword;
    }
}
