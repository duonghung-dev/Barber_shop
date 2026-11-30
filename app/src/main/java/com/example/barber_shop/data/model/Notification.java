package com.example.barber_shop.data.model;

public class Notification {

    public static final String TYPE_BOOKING_CREATED =
            "BOOKING_CREATED";

    public static final String TYPE_BOOKING_CONFIRMED =
            "BOOKING_CONFIRMED";

    public static final String TYPE_BOOKING_CANCELLED =
            "BOOKING_CANCELLED";

    public static final String TYPE_BOOKING_COMPLETED =
            "BOOKING_COMPLETED";

    public static final String TYPE_BOOKING_REMINDER =
            "BOOKING_REMINDER";

    public static final String TYPE_BOOKING_RESCHEDULED =
            "BOOKING_RESCHEDULED";

    public static final String TYPE_RESCHEDULE_REQUESTED =
            "RESCHEDULE_REQUESTED";

    public static final String TYPE_RESCHEDULE_ACCEPTED =
            "RESCHEDULE_ACCEPTED";

    public static final String TYPE_RESCHEDULE_REJECTED =
            "RESCHEDULE_REJECTED";

    public static final String REFERENCE_TYPE_BOOKING =
            "BOOKING";

    public static final String REFERENCE_TYPE_RESCHEDULE =
            "RESCHEDULE";

    private final String notificationId;

    private final String customerId;

    private final String bookingCode;

    private final String type;

    private final String title;

    private final String message;

    private final long createdAtMillis;

    private final boolean isRead;

    private final String eventKey;

    private final String referenceType;

    private final String referenceId;

    public Notification(
            String notificationId,
            String customerId,
            String bookingCode,
            String type,
            String title,
            String message,
            long createdAtMillis,
            boolean isRead
    ) {
        this(
                notificationId,
                customerId,
                bookingCode,
                type,
                title,
                message,
                createdAtMillis,
                isRead,
                null
        );
    }

    public Notification(
            String notificationId,
            String customerId,
            String bookingCode,
            String type,
            String title,
            String message,
            long createdAtMillis,
            boolean isRead,
            String eventKey
    ) {
        this(
                notificationId,
                customerId,
                bookingCode,
                type,
                title,
                message,
                createdAtMillis,
                isRead,
                eventKey,
                null,
                null
        );
    }

    public Notification(
            String notificationId,
            String customerId,
            String bookingCode,
            String type,
            String title,
            String message,
            long createdAtMillis,
            boolean isRead,
            String eventKey,
            String referenceType,
            String referenceId
    ) {

        this.notificationId = requireValue(
                notificationId,
                "Notification ID"
        );

        this.customerId = requireValue(
                customerId,
                "Customer ID"
        );

        String normalizedType = requireValue(
                type,
                "Notification Type"
        );

        if (!isValidType(normalizedType)) {

            throw new IllegalArgumentException(
                    "Loại thông báo không hợp lệ."
            );
        }

        this.type = normalizedType;

        this.title = requireValue(
                title,
                "Notification Title"
        );

        this.message = requireValue(
                message,
                "Notification Message"
        );

        if (createdAtMillis <= 0) {

            throw new IllegalArgumentException(
                    "Thời điểm tạo thông báo không hợp lệ."
            );
        }

        this.createdAtMillis = createdAtMillis;

        this.isRead = isRead;

        this.eventKey = normalizeOptionalValue(
                eventKey
        );

        String normalizedReferenceType =
                normalizeOptionalValue(referenceType);

        String normalizedReferenceId =
                normalizeOptionalValue(referenceId);

        if (normalizedReferenceType == null
                && normalizedReferenceId == null) {

            this.bookingCode = requireValue(
                    bookingCode,
                    "Booking Code"
            );

            this.referenceType = null;

            this.referenceId = null;

        } else {

            if (!REFERENCE_TYPE_BOOKING.equals(
                    normalizedReferenceType
            ) && !REFERENCE_TYPE_RESCHEDULE.equals(
                    normalizedReferenceType
            )) {

                throw new IllegalArgumentException(
                        "Loại tham chiếu không hợp lệ."
                );
            }

            if (isRescheduleType(normalizedType)
                    && !REFERENCE_TYPE_RESCHEDULE.equals(
                    normalizedReferenceType
            )) {

                throw new IllegalArgumentException(
                        "Tham chiếu đề xuất đổi lịch không hợp lệ."
                );
            }

            if (!isRescheduleType(normalizedType)
                    && !REFERENCE_TYPE_BOOKING.equals(
                    normalizedReferenceType
            )) {

                throw new IllegalArgumentException(
                        "Tham chiếu lịch hẹn không hợp lệ."
                );
            }

            this.referenceType =
                    normalizedReferenceType;

            this.referenceId = requireValue(
                    normalizedReferenceId,
                    "Reference ID"
            );

            String normalizedBookingCode =
                    normalizeOptionalValue(bookingCode);

            if (normalizedBookingCode != null) {

                this.bookingCode =
                        normalizedBookingCode;

            } else if (REFERENCE_TYPE_BOOKING.equals(
                    normalizedReferenceType
            )) {

                this.bookingCode =
                        this.referenceId;

            } else {

                this.bookingCode = "";
            }
        }
    }

    public String getNotificationId() {

        return notificationId;
    }

    public String getCustomerId() {

        return customerId;
    }

    public String getRecipientUserId() {

        return customerId;
    }

    public String getBookingCode() {

        return bookingCode;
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

    public long getCreatedAtMillis() {

        return createdAtMillis;
    }

    public boolean isRead() {

        return isRead;
    }

    public String getStatus() {

        return isRead ? "READ" : "UNREAD";
    }

    public String getEventKey() {

        return eventKey;
    }

    public boolean hasEventKey() {

        return eventKey != null;
    }

    public String getReferenceType() {

        return referenceType;
    }

    public String getReferenceId() {

        return referenceId;
    }

    public boolean hasReference() {

        return referenceType != null
                && referenceId != null;
    }

    public boolean isBookingReference() {

        return REFERENCE_TYPE_BOOKING.equals(
                referenceType
        );
    }

    public boolean isRescheduleReference() {

        return REFERENCE_TYPE_RESCHEDULE.equals(
                referenceType
        );
    }

    public boolean isRescheduleRequest() {

        return TYPE_RESCHEDULE_REQUESTED.equals(type);
    }

    public String getBookingId() {

        if (isBookingReference()) {

            return referenceId;
        }

        return null;
    }

    public String getRescheduleRequestId() {

        if (isRescheduleReference()) {

            return referenceId;
        }

        return null;
    }

    public static boolean isValidType(String type) {

        if (type == null) {

            return false;
        }

        return TYPE_BOOKING_CREATED.equals(type)
                || TYPE_BOOKING_CONFIRMED.equals(type)
                || TYPE_BOOKING_CANCELLED.equals(type)
                || TYPE_BOOKING_COMPLETED.equals(type)
                || TYPE_BOOKING_REMINDER.equals(type)
                || TYPE_BOOKING_RESCHEDULED.equals(type)
                || TYPE_RESCHEDULE_REQUESTED.equals(type)
                || TYPE_RESCHEDULE_ACCEPTED.equals(type)
                || TYPE_RESCHEDULE_REJECTED.equals(type);
    }

    public static boolean isRescheduleType(
            String type
    ) {

        return TYPE_RESCHEDULE_REQUESTED.equals(type)
                || TYPE_RESCHEDULE_ACCEPTED.equals(type)
                || TYPE_RESCHEDULE_REJECTED.equals(type);
    }

    public String getTypeDisplayName() {

        switch (type) {

            case TYPE_BOOKING_CREATED:

                return "Đặt lịch thành công";

            case TYPE_BOOKING_CONFIRMED:

                return "Lịch hẹn đã xác nhận";

            case TYPE_BOOKING_CANCELLED:

                return "Lịch hẹn đã hủy";

            case TYPE_BOOKING_COMPLETED:

                return "Lịch hẹn hoàn thành";

            case TYPE_BOOKING_REMINDER:

                return "Nhắc lịch hẹn";

            case TYPE_BOOKING_RESCHEDULED:

                return "Đổi lịch thành công";

            case TYPE_RESCHEDULE_REQUESTED:

                return "Đề xuất đổi lịch hẹn";

            case TYPE_RESCHEDULE_ACCEPTED:

                return "Đề xuất đổi lịch đã được chấp nhận";

            case TYPE_RESCHEDULE_REJECTED:

                return "Đề xuất đổi lịch đã bị từ chối";

            default:

                return "Thông báo";
        }
    }

    public Notification withReadStatus(
            boolean read
    ) {

        return new Notification(
                notificationId,
                customerId,
                bookingCode,
                type,
                title,
                message,
                createdAtMillis,
                read,
                eventKey,
                referenceType,
                referenceId
        );
    }

    public Notification markAsRead() {

        if (isRead) {

            return this;
        }

        return withReadStatus(true);
    }

    private static String requireValue(
            String value,
            String fieldName
    ) {

        if (value == null
                || value.trim().isEmpty()) {

            throw new IllegalArgumentException(
                    fieldName + " không được để trống."
            );
        }

        return value.trim();
    }

    private static String normalizeOptionalValue(
            String value
    ) {

        if (value == null) {

            return null;
        }

        String normalized = value.trim();

        if (normalized.isEmpty()) {

            return null;
        }

        return normalized;
    }

    @Override
    public String toString() {

        return "Notification{" +
                "notificationId='" + notificationId + '\'' +
                ", customerId='" + customerId + '\'' +
                ", bookingCode='" + bookingCode + '\'' +
                ", type='" + type + '\'' +
                ", title='" + title + '\'' +
                ", message='" + message + '\'' +
                ", createdAtMillis=" + createdAtMillis +
                ", isRead=" + isRead +
                ", eventKey='" + eventKey + '\'' +
                ", referenceType='" + referenceType + '\'' +
                ", referenceId='" + referenceId + '\'' +
                '}';
    }
}