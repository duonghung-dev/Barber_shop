
package com.example.barber_shop.data.model;

public final class AdminNotification {

    public static final String TYPE_BOOKING_CREATED =
            "BOOKING_CREATED";

    public static final String TYPE_BOOKING_CANCELLED =
            "BOOKING_CANCELLED";

    public static final String TYPE_BOOKING_STATUS_CHANGED =
            "BOOKING_STATUS_CHANGED";

    public static final String TYPE_RESCHEDULE_REQUEST =
            "RESCHEDULE_REQUEST";

    public static final String TYPE_RESCHEDULE_RESULT =
            "RESCHEDULE_RESULT";

    public static final String TYPE_LEAVE_REQUEST =
            "LEAVE_REQUEST";

    public static final String TYPE_REVIEW_CREATED =
            "REVIEW_CREATED";

    public static final String TYPE_SYSTEM_ALERT =
            "SYSTEM_ALERT";

    public static final String TYPE_GENERAL =
            "GENERAL";

    public static final String RELATED_TYPE_NONE =
            "NONE";

    public static final String RELATED_TYPE_BOOKING =
            "BOOKING";

    public static final String RELATED_TYPE_RESCHEDULE_REQUEST =
            "RESCHEDULE_REQUEST";

    public static final String RELATED_TYPE_LEAVE_REQUEST =
            "LEAVE_REQUEST";

    public static final String RELATED_TYPE_REVIEW =
            "REVIEW";

    private final String notificationId;
    private final String adminId;
    private final String type;
    private final String title;
    private final String message;

    private final String relatedEntityType;
    private final String relatedEntityId;

    private final String eventKey;

    private final long createdAtMillis;
    private final boolean read;
    private final long readAtMillis;

    public AdminNotification(
            String notificationId,
            String adminId,
            String type,
            String title,
            String message,
            String relatedEntityType,
            String relatedEntityId,
            String eventKey,
            long createdAtMillis
    ) {
        this(
                notificationId,
                adminId,
                type,
                title,
                message,
                relatedEntityType,
                relatedEntityId,
                eventKey,
                createdAtMillis,
                false,
                0L
        );
    }

    public AdminNotification(
            String notificationId,
            String adminId,
            String type,
            String title,
            String message,
            String relatedEntityType,
            String relatedEntityId,
            String eventKey,
            long createdAtMillis,
            boolean read,
            long readAtMillis
    ) {
        this.notificationId = requireText(
                notificationId,
                "Mã thông báo Admin không hợp lệ."
        );

        this.adminId = requireText(
                adminId,
                "Mã Admin nhận thông báo không hợp lệ."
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

        this.relatedEntityType =
                validateRelatedEntityType(
                        relatedEntityType
                );

        this.relatedEntityId = normalizeOptionalText(
                relatedEntityId
        );

        validateRelatedEntity(
                this.relatedEntityType,
                this.relatedEntityId
        );

        this.eventKey = normalizeOptionalText(
                eventKey
        );

        if (createdAtMillis <= 0L) {
            throw new IllegalArgumentException(
                    "Thời điểm tạo thông báo không hợp lệ."
            );
        }

        if (read && readAtMillis < createdAtMillis) {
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
                "Loại thông báo Admin không hợp lệ."
        );

        if (!isValidType(normalizedType)) {
            throw new IllegalArgumentException(
                    "Loại thông báo Admin không được hỗ trợ."
            );
        }

        return normalizedType;
    }

    public static boolean isValidType(
            String type
    ) {
        return TYPE_BOOKING_CREATED.equals(type)
                || TYPE_BOOKING_CANCELLED.equals(type)
                || TYPE_BOOKING_STATUS_CHANGED.equals(type)
                || TYPE_RESCHEDULE_REQUEST.equals(type)
                || TYPE_RESCHEDULE_RESULT.equals(type)
                || TYPE_LEAVE_REQUEST.equals(type)
                || TYPE_REVIEW_CREATED.equals(type)
                || TYPE_SYSTEM_ALERT.equals(type)
                || TYPE_GENERAL.equals(type);
    }

    private static String validateRelatedEntityType(
            String value
    ) {
        String normalizedType = requireText(
                value,
                "Loại đối tượng liên quan không hợp lệ."
        );

        if (!isValidRelatedEntityType(normalizedType)) {
            throw new IllegalArgumentException(
                    "Loại đối tượng liên quan không được hỗ trợ."
            );
        }

        return normalizedType;
    }

    public static boolean isValidRelatedEntityType(
            String type
    ) {
        return RELATED_TYPE_NONE.equals(type)
                || RELATED_TYPE_BOOKING.equals(type)
                || RELATED_TYPE_RESCHEDULE_REQUEST.equals(type)
                || RELATED_TYPE_LEAVE_REQUEST.equals(type)
                || RELATED_TYPE_REVIEW.equals(type);
    }

    private static void validateRelatedEntity(
            String relatedEntityType,
            String relatedEntityId
    ) {
        boolean hasRelatedId =
                relatedEntityId != null
                        && !relatedEntityId.isEmpty();

        if (RELATED_TYPE_NONE.equals(relatedEntityType)) {
            if (hasRelatedId) {
                throw new IllegalArgumentException(
                        "Thông báo không có đối tượng liên quan "
                                + "thì không được chứa mã đối tượng."
                );
            }

            return;
        }

        if (!hasRelatedId) {
            throw new IllegalArgumentException(
                    "Thiếu mã đối tượng liên quan đến thông báo."
            );
        }
    }

    public String getNotificationId() {
        return notificationId;
    }

    public String getAdminId() {
        return adminId;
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

    public String getRelatedEntityType() {
        return relatedEntityType;
    }

    public String getRelatedEntityId() {
        return relatedEntityId;
    }

    public String getEventKey() {
        return eventKey;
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

    public boolean hasRelatedEntity() {
        return !RELATED_TYPE_NONE.equals(
                relatedEntityType
        );
    }

    public boolean hasEventKey() {
        return !eventKey.isEmpty();
    }

    public String getTypeDisplayName() {
        switch (type) {

            case TYPE_BOOKING_CREATED:
                return "Lịch hẹn mới";

            case TYPE_BOOKING_CANCELLED:
                return "Lịch hẹn đã hủy";

            case TYPE_BOOKING_STATUS_CHANGED:
                return "Cập nhật trạng thái lịch hẹn";

            case TYPE_RESCHEDULE_REQUEST:
                return "Đề xuất đổi lịch";

            case TYPE_RESCHEDULE_RESULT:
                return "Kết quả đề xuất đổi lịch";

            case TYPE_LEAVE_REQUEST:
                return "Yêu cầu nghỉ phép";

            case TYPE_REVIEW_CREATED:
                return "Đánh giá mới";

            case TYPE_SYSTEM_ALERT:
                return "Cảnh báo hệ thống";

            case TYPE_GENERAL:
                return "Thông báo chung";

            default:
                return "Thông báo Admin";
        }
    }

    public AdminNotification withReadStatus(
            boolean newReadStatus
    ) {
        if (read == newReadStatus) {
            return this;
        }

        if (newReadStatus) {
            long now = System.currentTimeMillis();

            return new AdminNotification(
                    notificationId,
                    adminId,
                    type,
                    title,
                    message,
                    relatedEntityType,
                    relatedEntityId,
                    eventKey,
                    createdAtMillis,
                    true,
                    Math.max(now, createdAtMillis)
            );
        }

        return new AdminNotification(
                notificationId,
                adminId,
                type,
                title,
                message,
                relatedEntityType,
                relatedEntityId,
                eventKey,
                createdAtMillis,
                false,
                0L
        );
    }

    public AdminNotification markAsRead() {
        return withReadStatus(true);
    }

    public AdminNotification markAsUnread() {
        return withReadStatus(false);
    }
}
