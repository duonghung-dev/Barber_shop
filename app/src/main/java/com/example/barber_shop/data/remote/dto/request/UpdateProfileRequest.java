package com.example.barber_shop.data.remote.dto.request;

import com.google.gson.annotations.SerializedName;

public class UpdateProfileRequest {

    @SerializedName("fullName")
    private final String fullName;

    @SerializedName("phoneNumber")
    private final String phoneNumber;

    @SerializedName("birthDate")
    private final String birthDate;

    @SerializedName("address")
    private final String address;

    public UpdateProfileRequest(
            String fullName,
            String phoneNumber,
            String birthDate,
            String address
    ) {
        this.fullName = fullName;
        this.phoneNumber = phoneNumber;
        this.birthDate = birthDate;
        this.address = address;
    }

    public String getFullName() {
        return fullName;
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

    public boolean hasChanges() {
        return fullName != null
                || phoneNumber != null
                || birthDate != null
                || address != null;
    }
}