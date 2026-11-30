
package com.example.barber_shop.data.remote.dto.response;

import com.google.gson.annotations.SerializedName;

import java.util.Collections;
import java.util.List;

public class BarberResponse {

    @SerializedName("id")
    private String id;

    @SerializedName("userId")
    private String userId;

    @SerializedName("branchId")
    private String branchId;

    @SerializedName("name")
    private String name;

    @SerializedName("bio")
    private String bio;

    @SerializedName("experienceYears")
    private int experienceYears;

    @SerializedName("imageUrl")
    private String imageUrl;

    @SerializedName("serviceIds")
    private List<String> serviceIds;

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
        return userId;
    }

    public String getBranchId() {
        return branchId;
    }

    public String getName() {
        return name;
    }

    public String getBio() {
        return bio;
    }

    public int getExperienceYears() {
        return experienceYears;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public List<String> getServiceIds() {
        return serviceIds == null
                ? Collections.emptyList()
                : serviceIds;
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
        return "ACTIVE".equalsIgnoreCase(status);
    }
}
