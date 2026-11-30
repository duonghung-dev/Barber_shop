
package com.example.barber_shop.data.remote.dto.response;

import com.google.gson.annotations.SerializedName;

public class RegisterResponse {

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

    public String getId() {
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
}
