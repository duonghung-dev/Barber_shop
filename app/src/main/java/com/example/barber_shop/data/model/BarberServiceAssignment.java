
package com.example.barber_shop.data.model;

public final class BarberServiceAssignment {

    private final String barberId;
    private final String serviceId;
    private final long assignedAtMillis;

    public BarberServiceAssignment(
            String barberId,
            String serviceId
    ) {
        this(
                barberId,
                serviceId,
                System.currentTimeMillis()
        );
    }

    public BarberServiceAssignment(
            String barberId,
            String serviceId,
            long assignedAtMillis
    ) {
        this.barberId = requireId(
                barberId,
                "Mã Barber không hợp lệ."
        );

        this.serviceId = requireId(
                serviceId,
                "Mã dịch vụ không hợp lệ."
        );

        if (assignedAtMillis <= 0L) {
            throw new IllegalArgumentException(
                    "Thời điểm phân công không hợp lệ."
            );
        }

        this.assignedAtMillis = assignedAtMillis;
    }

    private static String requireId(
            String value,
            String errorMessage
    ) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    errorMessage
            );
        }

        return value.trim();
    }

    public String getBarberId() {
        return barberId;
    }

    public String getServiceId() {
        return serviceId;
    }

    public long getAssignedAtMillis() {
        return assignedAtMillis;
    }
}
