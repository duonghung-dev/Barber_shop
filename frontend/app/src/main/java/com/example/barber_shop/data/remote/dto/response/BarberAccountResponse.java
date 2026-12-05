
package com.example.barber_shop.data.remote.dto.response;

import com.google.gson.annotations.SerializedName;

public class BarberAccountResponse {

    @SerializedName("barberId")
    private String barberId;

    @SerializedName("userId")
    private String userId;

    @SerializedName("fullName")
    private String fullName;

    @SerializedName("email")
    private String email;

    @SerializedName("role")
    private String role;

    @SerializedName("passwordSetupRequired")
    private Boolean passwordSetupRequired;

    @SerializedName("invitationSent")
    private Boolean invitationSent;

    public String getBarberId() {
        return barberId;
    }

    public String getUserId() {
        return userId;
    }

    public String getFullName() {
        return fullName;
    }

    public String getEmail() {
        return email;
    }

    public String getRole() {
        return role;
    }

    public boolean isPasswordSetupRequired() {
        return Boolean.TRUE.equals(passwordSetupRequired);
    }

    public boolean isInvitationSent() {
        return Boolean.TRUE.equals(invitationSent);
    }

    public boolean isValid() {
        return !isBlank(barberId)
                && !isBlank(userId)
                && !isBlank(fullName)
                && !isBlank(email)
                && "BARBER".equals(role)
                && passwordSetupRequired != null
                && invitationSent != null;
    }

    private boolean isBlank(String value) {
        return value == null
                || value.trim().isEmpty();
    }
}
