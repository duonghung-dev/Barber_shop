
package com.example.barber_shop.data.model;

public class Barber {

    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_INACTIVE = "INACTIVE";
    public static final String STATUS_UNKNOWN = "UNKNOWN";

    private final String id;
    private final String name;
    private final String branchId;
    private final String specialty;
    private final int experienceYears;
    private final double rating;
    private final int imageResId;
    private final String phone;
    private final String status;

    public Barber(
            String id,
            String name,
            String branchId,
            String specialty,
            int experienceYears,
            double rating,
            int imageResId
    ) {
        this(
                id,
                name,
                branchId,
                specialty,
                experienceYears,
                rating,
                imageResId,
                "",
                STATUS_UNKNOWN
        );
    }

    public Barber(
            String id,
            String name,
            String branchId,
            String specialty,
            int experienceYears,
            double rating,
            int imageResId,
            String phone,
            String status
    ) {
        this.id = id;
        this.name = name;
        this.branchId = branchId;
        this.specialty = specialty;
        this.experienceYears = experienceYears;
        this.rating = rating;
        this.imageResId = imageResId;
        this.phone = phone == null ? "" : phone.trim();
        this.status = normalizeStatus(status);
    }

    private static String normalizeStatus(String status) {
        if (STATUS_ACTIVE.equalsIgnoreCase(status)) {
            return STATUS_ACTIVE;
        }

        if (STATUS_INACTIVE.equalsIgnoreCase(status)) {
            return STATUS_INACTIVE;
        }

        return STATUS_UNKNOWN;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getBranchId() {
        return branchId;
    }

    public String getSpecialty() {
        return specialty;
    }

    public int getExperienceYears() {
        return experienceYears;
    }

    public double getRating() {
        return rating;
    }

    public int getImageResId() {
        return imageResId;
    }

    public String getPhone() {
        return phone;
    }

    public String getStatus() {
        return status;
    }

    public boolean isActive() {
        return STATUS_ACTIVE.equals(status);
    }

    public boolean isInactive() {
        return STATUS_INACTIVE.equals(status);
    }

    public boolean hasKnownStatus() {
        return !STATUS_UNKNOWN.equals(status);
    }
}
