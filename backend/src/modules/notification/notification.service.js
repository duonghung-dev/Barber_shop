
const notificationRepository = require("./notification.repository");
const authRepository = require("../auth/auth.repository");

const {
    NOTIFICATION_STATUSES,
    NOTIFICATION_TYPES,
    NOTIFICATION_REFERENCE_TYPES
} = notificationRepository;

const ALLOWED_USER_ROLES = [
    "CUSTOMER",
    "BARBER",
    "ADMIN"
];

const NOTIFICATION_EVENT_CONFIG = Object.freeze({
    [NOTIFICATION_TYPES.BOOKING_CREATED]: {
        title: "Có lịch hẹn mới",
        message: "Một lịch hẹn mới đang chờ xác nhận.",
        referenceType: NOTIFICATION_REFERENCE_TYPES.BOOKING,
        recipientRoles: ["ADMIN"]
    },
    [NOTIFICATION_TYPES.BOOKING_CONFIRMED]: {
        title: "Lịch hẹn đã được xác nhận",
        message: "Lịch hẹn đã được xác nhận thành công.",
        referenceType: NOTIFICATION_REFERENCE_TYPES.BOOKING,
        recipientRoles: ["CUSTOMER", "BARBER"]
    },
    [NOTIFICATION_TYPES.BOOKING_CANCELLED]: {
        title: "Lịch hẹn đã bị hủy",
        message: "Một lịch hẹn liên quan đến bạn đã bị hủy.",
        referenceType: NOTIFICATION_REFERENCE_TYPES.BOOKING,
        recipientRoles: ["CUSTOMER", "BARBER", "ADMIN"]
    },
    [NOTIFICATION_TYPES.BOOKING_COMPLETED]: {
        title: "Lịch hẹn đã hoàn thành",
        message: "Dịch vụ đã hoàn thành. Bạn có thể đánh giá trải nghiệm của mình.",
        referenceType: NOTIFICATION_REFERENCE_TYPES.BOOKING,
        recipientRoles: ["CUSTOMER"]
    },
    [NOTIFICATION_TYPES.RESCHEDULE_REQUESTED]: {
        title: "Có đề xuất đổi lịch hẹn",
        message: "Barber đã gửi đề xuất thay đổi thời gian lịch hẹn của bạn.",
        referenceType: NOTIFICATION_REFERENCE_TYPES.RESCHEDULE,
        recipientRoles: ["CUSTOMER"]
    },
    [NOTIFICATION_TYPES.RESCHEDULE_ACCEPTED]: {
        title: "Đề xuất đổi lịch được chấp nhận",
        message: "Customer đã chấp nhận thời gian lịch hẹn mới.",
        referenceType: NOTIFICATION_REFERENCE_TYPES.RESCHEDULE,
        recipientRoles: ["BARBER"]
    },
    [NOTIFICATION_TYPES.RESCHEDULE_REJECTED]: {
        title: "Đề xuất đổi lịch bị từ chối",
        message: "Customer đã từ chối đề xuất thay đổi lịch hẹn.",
        referenceType: NOTIFICATION_REFERENCE_TYPES.RESCHEDULE,
        recipientRoles: ["BARBER"]
    }
});

const UUID_REGEX =
    /^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$/;

const createHttpError = (statusCode, message) => {
    const error = new Error(message);
    error.statusCode = statusCode;
    return error;
};

const normalizeId = (value) => {
    return typeof value === "string"
        ? value.trim().toLowerCase()
        : "";
};

const isValidUUID = (value) => {
    return UUID_REGEX.test(
        normalizeId(value)
    );
};

const getCurrentUser = async (userId) => {
    const user = await authRepository.findById(
        normalizeId(userId)
    );

    if (
        !user ||
        !ALLOWED_USER_ROLES.includes(user.role)
    ) {
        throw createHttpError(
            403,
            "User account is not available"
        );
    }

    return user;
};

const getMyNotificationOrThrow = async (
    userId,
    notificationId
) => {
    const notification = await notificationRepository.findById(
        normalizeId(notificationId)
    );

    if (
        !notification ||
        notification.recipientUserId !== normalizeId(userId)
    ) {
        throw createHttpError(
            404,
            "Notification not found"
        );
    }

    return notification;
};

const getMyNotifications = async (
    userId,
    filters = {}
) => {
    const user = await getCurrentUser(
        userId
    );

    if (
        filters.status !== undefined &&
        filters.status !== null &&
        !Object.values(NOTIFICATION_STATUSES).includes(
            filters.status
        )
    ) {
        throw createHttpError(
            400,
            "Invalid notification status"
        );
    }

    return notificationRepository.findByRecipientUserId(
        user.id,
        {
            status: filters.status
        }
    );
};

const getMyUnreadNotificationCount = async (
    userId
) => {
    const user = await getCurrentUser(
        userId
    );

    const unreadCount =
        await notificationRepository.countUnreadByRecipientUserId(
            user.id
        );

    return {
        unreadCount
    };
};

const getMyNotificationById = async (
    userId,
    notificationId
) => {
    const user = await getCurrentUser(
        userId
    );

    return getMyNotificationOrThrow(
        user.id,
        notificationId
    );
};

const markMyNotificationAsRead = async (
    userId,
    notificationId
) => {
    const user = await getCurrentUser(
        userId
    );

    await getMyNotificationOrThrow(
        user.id,
        notificationId
    );

    return notificationRepository.markAsRead(
        notificationId,
        user.id
    );
};

const markAllMyNotificationsAsRead = async (
    userId
) => {
    const user = await getCurrentUser(
        userId
    );

    return notificationRepository.markAllAsRead(
        user.id
    );
};

const createNotificationsForEvent = async ({
    type,
    referenceId,
    recipientUserIds,
    actorUserId = null
}) => {
    const eventConfig = NOTIFICATION_EVENT_CONFIG[type];

    if (!eventConfig) {
        throw createHttpError(
            400,
            "Invalid notification event type"
        );
    }

    if (!isValidUUID(referenceId)) {
        throw createHttpError(
            400,
            "A valid notification reference ID is required"
        );
    }

    if (!Array.isArray(recipientUserIds)) {
        throw createHttpError(
            400,
            "Recipient user IDs must be an array"
        );
    }

    const normalizedActorUserId = normalizeId(
        actorUserId
    );

    const uniqueRecipientIds = new Set();

    for (const recipientUserId of recipientUserIds) {
        if (!isValidUUID(recipientUserId)) {
            throw createHttpError(
                400,
                "Invalid notification recipient user ID"
            );
        }

        const normalizedRecipientUserId = normalizeId(
            recipientUserId
        );

        if (normalizedRecipientUserId === normalizedActorUserId) {
            continue;
        }

        uniqueRecipientIds.add(
            normalizedRecipientUserId
        );
    }

    const recipients = [];

    for (const recipientUserId of uniqueRecipientIds) {
        const recipient = await getCurrentUser(
            recipientUserId
        );

        if (
            !eventConfig.recipientRoles.includes(
                recipient.role
            )
        ) {
            throw createHttpError(
                403,
                "Recipient role is not allowed for this notification event"
            );
        }

        recipients.push(recipient);
    }

    const notifications = [];

    for (const recipient of recipients) {
        const notification =
            await notificationRepository.createNotification({
                recipientUserId: recipient.id,
                type,
                title: eventConfig.title,
                message: eventConfig.message,
                referenceType: eventConfig.referenceType,
                referenceId: normalizeId(referenceId)
            });

        notifications.push(notification);
    }

    return notifications;
};

module.exports = {
    getMyNotifications,
    getMyUnreadNotificationCount,
    getMyNotificationById,
    markMyNotificationAsRead,
    markAllMyNotificationsAsRead,
    createNotificationsForEvent
};
