
package com.example.barber_shop.data.model;

public class SalonService {

    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_INACTIVE = "INACTIVE";
    public static final String STATUS_UNKNOWN = "UNKNOWN";

    private final String id;
    private final String name;
    private final String category;
    private final String description;
    private final int durationMinutes;
    private final long priceVnd;
    private final int imageResId;
    private final String status;

    public SalonService(
            String id,
            String name,
            String category,
            String description,
            int durationMinutes,
            long priceVnd,
            int imageResId
    ) {
        this(
                id,
                name,
                category,
                description,
                durationMinutes,
                priceVnd,
                imageResId,
                STATUS_UNKNOWN
        );
    }

    public SalonService(
            String id,
            String name,
            String category,
            String description,
            int durationMinutes,
            long priceVnd,
            int imageResId,
            String status
    ) {
        this.id = id;
        this.name = name;
        this.category = category;
        this.description = description;
        this.durationMinutes = durationMinutes;
        this.priceVnd = priceVnd;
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

    public String getCategory() {
        return category;
    }

    public String getDescription() {
        return description;
    }

    public int getDurationMinutes() {
        return durationMinutes;
    }

    public long getPriceVnd() {
        return priceVnd;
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
        return isActive() || isInactive();
    }
}
