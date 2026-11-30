
package com.example.barber_shop.data.model;

public class Booking {

    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_CONFIRMED = "CONFIRMED";
    public static final String STATUS_COMPLETED = "COMPLETED";
    public static final String STATUS_CANCELLED = "CANCELLED";

    private String bookingCode;
    private String customerId;
    private String branchId;
    private String serviceId;
    private String barberId;

    private String branchName;
    private String serviceName;
    private String barberName;

    private String bookingDate;
    private String bookingTime;

    private int durationMinutes;
    private long totalPrice;

    private String status;
    private long createdAtMillis;

    public Booking(
            String bookingCode,
            String customerId,
            String branchId,
            String serviceId,
            String barberId,
            String branchName,
            String serviceName,
            String barberName,
            String bookingDate,
            String bookingTime,
            int durationMinutes,
            long totalPrice,
            String status
    ) {
        this(
                bookingCode,
                customerId,
                branchId,
                serviceId,
                barberId,
                branchName,
                serviceName,
                barberName,
                bookingDate,
                bookingTime,
                durationMinutes,
                totalPrice,
                status,
                System.currentTimeMillis()
        );
    }

    public Booking(
            String bookingCode,
            String customerId,
            String branchId,
            String serviceId,
            String barberId,
            String branchName,
            String serviceName,
            String barberName,
            String bookingDate,
            String bookingTime,
            int durationMinutes,
            long totalPrice,
            String status,
            long createdAtMillis
    ) {
        this.bookingCode = bookingCode;
        this.customerId = customerId;
        this.branchId = branchId;
        this.serviceId = serviceId;
        this.barberId = barberId;

        this.branchName = branchName;
        this.serviceName = serviceName;
        this.barberName = barberName;

        this.bookingDate = bookingDate;
        this.bookingTime = bookingTime;

        this.durationMinutes = durationMinutes;
        this.totalPrice = totalPrice;

        setStatus(status);

        if (createdAtMillis < 0L) {
            throw new IllegalArgumentException(
                    "Thời điểm tạo Booking không hợp lệ."
            );
        }

        this.createdAtMillis = createdAtMillis;
    }

    public String getBookingCode() {
        return bookingCode;
    }

    public String getCustomerId() {
        return customerId;
    }

    public String getBranchId() {
        return branchId;
    }

    public String getServiceId() {
        return serviceId;
    }

    public String getBarberId() {
        return barberId;
    }

    public String getBranchName() {
        return branchName;
    }

    public String getServiceName() {
        return serviceName;
    }

    public String getBarberName() {
        return barberName;
    }

    public String getBookingDate() {
        return bookingDate;
    }

    public String getBookingTime() {
        return bookingTime;
    }

    public int getDurationMinutes() {
        return durationMinutes;
    }

    public long getCreatedAtMillis() {
        return createdAtMillis;
    }

    public long getTotalPrice() {
        return totalPrice;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        if (!STATUS_PENDING.equals(status)
                && !STATUS_CONFIRMED.equals(status)
                && !STATUS_COMPLETED.equals(status)
                && !STATUS_CANCELLED.equals(status)) {

            throw new IllegalArgumentException(
                    "Trạng thái Booking không hợp lệ."
            );
        }

        this.status = status;
    }

    public String getStatusDisplayName() {
        switch (status) {

            case STATUS_PENDING:
                return "Chờ xác nhận";

            case STATUS_CONFIRMED:
                return "Đã xác nhận";

            case STATUS_COMPLETED:
                return "Đã hoàn thành";

            case STATUS_CANCELLED:
                return "Đã hủy";

            default:
                return "Không xác định";
        }
    }

    public boolean isActive() {
        return STATUS_PENDING.equals(status)
                || STATUS_CONFIRMED.equals(status);
    }

    public boolean isCancelled() {
        return STATUS_CANCELLED.equals(status);
    }

    public void updateBookingDateTime(
            String newBookingDate,
            String newBookingTime
    ) {
        if (!isActive()) {
            throw new IllegalStateException(
                    "Không thể đổi lịch hẹn "
                            + "đã hủy hoặc hoàn thành."
            );
        }

        if (newBookingDate == null
                || newBookingDate.trim().isEmpty()
                || newBookingTime == null
                || newBookingTime.trim().isEmpty()) {

            throw new IllegalArgumentException(
                    "Ngày giờ đặt lịch không hợp lệ."
            );
        }

        this.bookingDate = newBookingDate.trim();
        this.bookingTime = newBookingTime.trim();
    }
}
