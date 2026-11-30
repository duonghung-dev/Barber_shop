
package com.example.barber_shop.data.model;

public class Branch {

    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_INACTIVE = "INACTIVE";
    public static final String STATUS_UNKNOWN = "UNKNOWN";

    private final String id;
    private final String name;
    private final String address;
    private final String workingHours;
    private final double rating;
    private final int imageResId;
    private final String status;

    public Branch(
            String id,
            String name,
            String address,
            String workingHours,
            double rating,
            int imageResId
    ) {
        this(
                id,
                name,
                address,
                workingHours,
                rating,
                imageResId,
                STATUS_UNKNOWN
        );
    }

    public Branch(
            String id,
            String name,
            String address,
            String workingHours,
            double rating,
            int imageResId,
            String status
    ) {
        this.id = id;
        this.name = name;
        this.address = address;
        this.workingHours = workingHours;
        this.rating = rating;
        this.imageResId = imageResId;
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

    public String getAddress() {
        return address;
    }

    public String getWorkingHours() {
        return workingHours;
    }

    public double getRating() {
        return rating;
    }

    public int getImageResId() {
        return imageResId;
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
