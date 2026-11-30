
package com.example.barber_shop.data.model;

public final class BarberNotification {

    public static final String TYPE_NEW_BOOKING =
            "NEW_BOOKING";

    public static final String TYPE_BOOKING_CANCELLED =
            "BOOKING_CANCELLED";

    public static final String TYPE_BOOKING_RESCHEDULED =
            "BOOKING_RESCHEDULED";

    public static final String TYPE_BOOKING_STATUS_CHANGED =
            "BOOKING_STATUS_CHANGED";

    public static final String TYPE_GENERAL =
            "GENERAL";

    private final String notificationId;
    private final String barberId;
    private final String type;
    private final String title;
    private final String message;
    private final String bookingCode;
    private final long createdAtMillis;
    private final boolean read;
    private final long readAtMillis;

    public BarberNotification(
            String notificationId,
            String barberId,
            String type,
            String title,
            String message,
            String bookingCode,
            long createdAtMillis
    ) {
        this(
                notificationId,
                barberId,
                type,
                title,
                message,
                bookingCode,
                createdAtMillis,
                false,
                0L
        );
    }

    public BarberNotification(
            String notificationId,
            String barberId,
            String type,
            String title,
            String message,
            String bookingCode,
            long createdAtMillis,
            boolean read,
            long readAtMillis
    ) {
        this.notificationId = requireText(
                notificationId,
                "Mã thông báo không hợp lệ."
        );

        this.barberId = requireText(
                barberId,
                "Mã Barber không hợp lệ."
        );

        this.type = validateType(type);

        this.title = requireText(
                title,
                "Tiêu đề thông báo không hợp lệ."
        );

        this.message = requireText(
                message,
                "Nội dung thông báo không hợp lệ."
        );

        this.bookingCode = normalizeOptionalText(
                bookingCode
        );

        if (createdAtMillis <= 0L) {
            throw new IllegalArgumentException(
                    "Thời điểm tạo thông báo không hợp lệ."
            );
        }

        if (read && readAtMillis <= 0L) {
            throw new IllegalArgumentException(
                    "Thời điểm đọc thông báo không hợp lệ."
            );
        }

        if (!read && readAtMillis != 0L) {
            throw new IllegalArgumentException(
                    "Thông báo chưa đọc không được có thời điểm đọc."
            );
        }

        this.createdAtMillis = createdAtMillis;
        this.read = read;
        this.readAtMillis = readAtMillis;
    }

    private static String requireText(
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

    private static String normalizeOptionalText(
            String value
    ) {
        if (value == null) {
            return "";
        }

        return value.trim();
    }

    private static String validateType(
            String value
    ) {
        String normalizedType = requireText(
                value,
                "Loại thông báo không hợp lệ."
        );

        if (!TYPE_NEW_BOOKING.equals(normalizedType)
                && !TYPE_BOOKING_CANCELLED.equals(normalizedType)
                && !TYPE_BOOKING_RESCHEDULED.equals(normalizedType)
                && !TYPE_BOOKING_STATUS_CHANGED.equals(normalizedType)
                && !TYPE_GENERAL.equals(normalizedType)) {

            throw new IllegalArgumentException(
                    "Loại thông báo không được hỗ trợ."
            );
        }

        return normalizedType;
    }

    public String getNotificationId() {
        return notificationId;
    }

    public String getBarberId() {
        return barberId;
    }

    public String getType() {
        return type;
    }

    public String getTitle() {
        return title;
    }

    public String getMessage() {
        return message;
    }

    public String getBookingCode() {
        return bookingCode;
    }

    public long getCreatedAtMillis() {
        return createdAtMillis;
    }

    public boolean isRead() {
        return read;
    }

    public long getReadAtMillis() {
        return readAtMillis;
    }

    public boolean hasRelatedBooking() {
        return !bookingCode.isEmpty();
    }

    public BarberNotification markAsRead() {
        if (read) {
            return this;
        }

        long now = System.currentTimeMillis();

        return new BarberNotification(
                notificationId,
                barberId,
                type,
                title,
                message,
                bookingCode,
                createdAtMillis,
                true,
                Math.max(now, createdAtMillis)
        );
    }

    public BarberNotification markAsUnread() {
        if (!read) {
            return this;
        }

        return new BarberNotification(
                notificationId,
                barberId,
                type,
                title,
                message,
                bookingCode,
                createdAtMillis,
                false,
                0L
        );
    }
}
