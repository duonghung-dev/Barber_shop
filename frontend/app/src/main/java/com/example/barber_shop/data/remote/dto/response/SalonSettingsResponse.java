package com.example.barber_shop.data.remote.dto.response;

import com.google.gson.annotations.SerializedName;

public class SalonSettingsResponse {

    @SerializedName("id")
    private String id;

    @SerializedName("salonName")
    private String salonName;

    @SerializedName("description")
    private String description;

    @SerializedName("logoUrl")
    private String logoUrl;

    @SerializedName("websiteUrl")
    private String websiteUrl;

    @SerializedName("hotline")
    private String hotline;

    @SerializedName("supportEmail")
    private String supportEmail;

    @SerializedName("facebookUrl")
    private String facebookUrl;

    @SerializedName("instagramUrl")
    private String instagramUrl;

    @SerializedName("bookingPolicy")
    private String bookingPolicy;

    @SerializedName("cancellationPolicy")
    private String cancellationPolicy;

    @SerializedName("updatedAt")
    private String updatedAt;

    @SerializedName("updatedByUserId")
    private String updatedByUserId;

    public String getId() {
        return id;
    }

    public String getSalonName() {
        return salonName;
    }

    public String getDescription() {
        return normalizeOptional(description);
    }

    public String getLogoUrl() {
        return normalizeOptional(logoUrl);
    }

    public String getWebsiteUrl() {
        return normalizeOptional(websiteUrl);
    }

    public String getHotline() {
        return normalizeOptional(hotline);
    }

    public String getSupportEmail() {
        return normalizeOptional(supportEmail);
    }

    public String getFacebookUrl() {
        return normalizeOptional(facebookUrl);
    }

    public String getInstagramUrl() {
        return normalizeOptional(instagramUrl);
    }

    public String getBookingPolicy() {
        return normalizeOptional(bookingPolicy);
    }

    public String getCancellationPolicy() {
        return normalizeOptional(cancellationPolicy);
    }

    public String getUpdatedAt() {
        return updatedAt;
    }

    public String getUpdatedByUserId() {
        return updatedByUserId;
    }

    public boolean hasDescription() {
        return hasValue(description);
    }

    public boolean hasLogoUrl() {
        return hasValue(logoUrl);
    }

    public boolean hasWebsiteUrl() {
        return hasValue(websiteUrl);
    }

    public boolean hasHotline() {
        return hasValue(hotline);
    }

    public boolean hasSupportEmail() {
        return hasValue(supportEmail);
    }

    public boolean hasFacebookUrl() {
        return hasValue(facebookUrl);
    }

    public boolean hasInstagramUrl() {
        return hasValue(instagramUrl);
    }

    public boolean hasBookingPolicy() {
        return hasValue(bookingPolicy);
    }

    public boolean hasCancellationPolicy() {
        return hasValue(cancellationPolicy);
    }

    public boolean hasUpdatedAt() {
        return hasValue(updatedAt);
    }

    public boolean hasUpdatedByUserId() {
        return hasValue(updatedByUserId);
    }

    public boolean hasContactInformation() {
        return hasHotline()
                || hasSupportEmail()
                || hasWebsiteUrl()
                || hasFacebookUrl()
                || hasInstagramUrl();
    }

    public boolean hasPolicies() {
        return hasBookingPolicy()
                || hasCancellationPolicy();
    }

    public boolean isValid() {
        return hasValue(id)
                && hasValue(salonName);
    }

    private static boolean hasValue(String value) {
        return value != null
                && !value.trim().isEmpty();
    }

    private static String normalizeOptional(String value) {
        return value == null
                ? ""
                : value.trim();
    }
}