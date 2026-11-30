package com.example.barber_shop.data.remote.dto.response;

import com.example.barber_shop.core.session.SessionManager;
import com.google.gson.annotations.SerializedName;

import java.util.regex.Pattern;

public class AuthMeResponse {

    private static final Pattern UUID_PATTERN = Pattern.compile(
            "^[0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}$"
    );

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

    public String getCreatedAt() {
        return createdAt;
    }

    public String getUpdatedAt() {
        return updatedAt;
    }

    public boolean isCustomer() {
        return SessionManager.ROLE_CUSTOMER.equals(role);
    }

    public boolean isBarber() {
        return SessionManager.ROLE_BARBER.equals(role);
    }

    public boolean isAdmin() {
        return SessionManager.ROLE_ADMIN.equals(role);
    }

    public boolean hasValidRole() {
        return isCustomer()
                || isBarber()
                || isAdmin();
    }

    public boolean hasValidId() {
        return id != null
                && UUID_PATTERN.matcher(id).matches();
    }

    public boolean hasPhoneNumber() {
        return hasValue(phoneNumber);
    }

    public boolean hasBirthDate() {
        return hasValue(birthDate);
    }

    public boolean hasAddress() {
        return hasValue(address);
    }

    public boolean isValid() {
        return hasValidId()
                && hasValue(fullName)
                && hasValue(email)
                && hasValidRole();
    }

    private boolean hasValue(String value) {
        return value != null
                && !value.trim().isEmpty();
    }
}
