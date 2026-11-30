package com.example.barber_shop.data.remote.dto.response;

import com.example.barber_shop.data.model.User;
import com.google.gson.annotations.SerializedName;

public class UserProfileResponse {

    @SerializedName("id")
    private String id;

    @SerializedName("fullName")
    private String fullName;

    @SerializedName("email")
    private String email;

    @SerializedName("phoneNumber")
    private String phoneNumber;

    @SerializedName("birthDate")
    private String birthDate;

    @SerializedName("address")
    private String address;

    @SerializedName("role")
    private String role;

    @SerializedName("status")
    private String status;

    @SerializedName("createdAt")
    private String createdAt;

    @SerializedName("updatedAt")
    private String updatedAt;

    public String getId() {
        return id;
    }

    public String getUserId() {
        return id;
    }

    public String getFullName() {
        return fullName;
    }

    public String getEmail() {
        return email;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public String getBirthDate() {
        return birthDate;
    }

    public String getAddress() {
        return address;
    }

    public String getRole() {
        return role;
    }

    public String getStatus() {
        return status;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public String getUpdatedAt() {
        return updatedAt;
    }

    public boolean isActive() {
        return User.STATUS_ACTIVE.equals(status);
    }

    public User toUser() {
        return new User(
                id,
                fullName,
                email,
                phoneNumber,
                birthDate,
                address,
                role,
                status,
                createdAt,
                updatedAt
        );
    }
}