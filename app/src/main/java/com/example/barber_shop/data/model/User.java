package com.example.barber_shop.data.model;

public class User {

    public static final String ROLE_CUSTOMER = "CUSTOMER";
    public static final String ROLE_BARBER = "BARBER";
    public static final String ROLE_ADMIN = "ADMIN";

    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_INACTIVE = "INACTIVE";

    private final String userId;

    private final String fullName;

    private final String email;

    private final String phoneNumber;

    private final String birthDate;

    private final String address;

    private final String role;

    private final String status;

    private final String createdAt;

    private final String updatedAt;

    public User(
            String userId,
            String fullName,
            String email,
            String phoneNumber,
            String role
    ) {

        this(
                userId,
                fullName,
                email,
                phoneNumber,
                null,
                null,
                role,
                STATUS_ACTIVE,
                null,
                null
        );
    }

    public User(
            String userId,
            String fullName,
            String email,
            String phoneNumber,
            String birthDate,
            String address,
            String role,
            String status,
            String createdAt,
            String updatedAt
    ) {

        this.userId = requireValue(
                userId,
                "User ID"
        );

        this.fullName = requireValue(
                fullName,
                "Họ và tên"
        );

        this.email = requireValue(
                email,
                "Email"
        );

        this.phoneNumber =
                normalizeOptionalValue(
                        phoneNumber
                );

        this.birthDate =
                normalizeOptionalValue(
                        birthDate
                );

        this.address =
                normalizeOptionalValue(
                        address
                );

        String normalizedRole = requireValue(
                role,
                "Vai trò"
        );

        if (!isValidRole(normalizedRole)) {

            throw new IllegalArgumentException(
                    "Vai trò người dùng không hợp lệ."
            );
        }

        this.role = normalizedRole;

        String normalizedStatus = requireValue(
                status,
                "Trạng thái tài khoản"
        );

        if (!isValidStatus(normalizedStatus)) {

            throw new IllegalArgumentException(
                    "Trạng thái tài khoản không hợp lệ."
            );
        }

        this.status = normalizedStatus;

        this.createdAt =
                normalizeOptionalValue(
                        createdAt
                );

        this.updatedAt =
                normalizeOptionalValue(
                        updatedAt
                );
    }

    public String getUserId() {

        return userId;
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

    public boolean hasPhoneNumber() {

        return !phoneNumber.isEmpty();
    }

    public boolean hasBirthDate() {

        return !birthDate.isEmpty();
    }

    public boolean hasAddress() {

        return !address.isEmpty();
    }

    public boolean hasCreatedAt() {

        return !createdAt.isEmpty();
    }

    public boolean hasUpdatedAt() {

        return !updatedAt.isEmpty();
    }

    public boolean isCustomer() {

        return ROLE_CUSTOMER.equals(role);
    }

    public boolean isBarber() {

        return ROLE_BARBER.equals(role);
    }

    public boolean isAdmin() {

        return ROLE_ADMIN.equals(role);
    }

    public boolean isActive() {

        return STATUS_ACTIVE.equals(status);
    }

    public boolean isInactive() {

        return STATUS_INACTIVE.equals(status);
    }

    public static boolean isValidRole(
            String role
    ) {

        return ROLE_CUSTOMER.equals(role)
                || ROLE_BARBER.equals(role)
                || ROLE_ADMIN.equals(role);
    }

    public static boolean isValidStatus(
            String status
    ) {

        return STATUS_ACTIVE.equals(status)
                || STATUS_INACTIVE.equals(status);
    }

    public User withUpdatedProfile(
            String newFullName,
            String newEmail,
            String newPhoneNumber
    ) {

        return new User(
                userId,
                newFullName,
                newEmail,
                newPhoneNumber,
                birthDate,
                address,
                role,
                status,
                createdAt,
                updatedAt
        );
    }

    public User withUpdatedProfile(
            String newFullName,
            String newPhoneNumber,
            String newBirthDate,
            String newAddress
    ) {

        return new User(
                userId,
                newFullName,
                email,
                newPhoneNumber,
                newBirthDate,
                newAddress,
                role,
                status,
                createdAt,
                updatedAt
        );
    }

    private static String requireValue(
            String value,
            String fieldName
    ) {

        if (value == null) {

            throw new IllegalArgumentException(
                    fieldName + " không được để trống."
            );
        }

        String normalized = value.trim();

        if (normalized.isEmpty()) {

            throw new IllegalArgumentException(
                    fieldName + " không được để trống."
            );
        }

        return normalized;
    }

    private static String normalizeOptionalValue(
            String value
    ) {

        if (value == null) {

            return "";
        }

        return value.trim();
    }

    @Override
    public String toString() {

        return "User{" +
                "userId='" + userId + '\'' +
                ", role='" + role + '\'' +
                ", status='" + status + '\'' +
                '}';
    }
}