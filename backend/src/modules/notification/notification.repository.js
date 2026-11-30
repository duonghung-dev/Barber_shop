
const pool = require("../../config/db");

const NOTIFICATION_STATUSES = Object.freeze({
    UNREAD: "UNREAD",
    READ: "READ"
});

const NOTIFICATION_TYPES = Object.freeze({
    BOOKING_CREATED: "BOOKING_CREATED",
    BOOKING_CONFIRMED: "BOOKING_CONFIRMED",
    BOOKING_CANCELLED: "BOOKING_CANCELLED",
    BOOKING_COMPLETED: "BOOKING_COMPLETED",
    RESCHEDULE_REQUESTED: "RESCHEDULE_REQUESTED",
    RESCHEDULE_ACCEPTED: "RESCHEDULE_ACCEPTED",
    RESCHEDULE_REJECTED: "RESCHEDULE_REJECTED"
});

const NOTIFICATION_REFERENCE_TYPES = Object.freeze({
    BOOKING: "BOOKING",
    RESCHEDULE: "RESCHEDULE"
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

const isValidId = (id) => UUID_REGEX.test(id);

const validateRequiredText = (value, field, maxLength) => {
    if (
        typeof value !== "string" ||
        value.includes("\0") ||
        !value.trim() ||
        (maxLength !== undefined && value.trim().length > maxLength)
    ) {
        throw createHttpError(400, `Invalid ${field}`);
    }

    return value.trim();
};

const validateNotificationStatus = (status) => {
    if (!Object.values(NOTIFICATION_STATUSES).includes(status)) {
        throw createHttpError(400, "Invalid notification status");
    }

    return status;
};

const toIso = (value) =>
    value == null ? null : new Date(value).toISOString();

const mapRow = (row) => row ? {
    id: row.id,
    recipientUserId: row.recipient_user_id,
    type: row.type,
    title: row.title,
    message: row.message,
    referenceType: row.reference_type,
    referenceId: row.reference_id,
    status: row.status,
    readAt: toIso(row.read_at),
    createdAt: toIso(row.created_at),
    updatedAt: toIso(row.updated_at)
} : null;

const createNotification = async ({
    recipientUserId,
    type,
    title,
    message,
    referenceType,
    referenceId
}) => {
    const recipientId = normalizeId(recipientUserId);
    const refId = normalizeId(referenceId);

    if (!isValidId(recipientId)) {
        throw createHttpError(400, "A valid recipient user ID is required");
    }

    if (!isValidId(refId)) {
        throw createHttpError(400, "A valid notification reference ID is required");
    }

    if (!Object.values(NOTIFICATION_TYPES).includes(type)) {
        throw createHttpError(400, "Invalid notification type");
    }

    if (!Object.values(NOTIFICATION_REFERENCE_TYPES).includes(referenceType)) {
        throw createHttpError(400, "Invalid notification reference type");
    }

    const expectedReferenceType = type.startsWith("BOOKING_")
        ? NOTIFICATION_REFERENCE_TYPES.BOOKING
        : NOTIFICATION_REFERENCE_TYPES.RESCHEDULE;

    if (referenceType !== expectedReferenceType) {
        throw createHttpError(400, "Notification type does not match reference type");
    }

    const normalizedTitle = validateRequiredText(title, "notification title", 255);
    const normalizedMessage = validateRequiredText(message, "notification message");

    const referenceTable = referenceType === NOTIFICATION_REFERENCE_TYPES.BOOKING
        ? "public.bookings"
        : "public.reschedule_requests";

    try {
        const { rows } = await pool.query(
            `INSERT INTO public.notifications
                (recipient_user_id, type, title, message, reference_type, reference_id)
             SELECT $1, $2, $3, $4, $5, $6
             WHERE EXISTS (
                 SELECT 1 FROM ${referenceTable} WHERE id = $6
             )
             RETURNING *`,
            [recipientId, type, normalizedTitle, normalizedMessage, referenceType, refId]
        );

        if (!rows.length) {
            throw createHttpError(404, "Notification reference not found");
        }

        return mapRow(rows[0]);
    } catch (error) {
        if (error.code === "23503") {
            throw createHttpError(409, "Notification recipient is no longer available");
        }

        throw error;
    }
};

const findById = async (id) => {
    const normalizedId = normalizeId(id);
    if (!isValidId(normalizedId)) return null;

    const { rows } = await pool.query(
        `SELECT * FROM public.notifications WHERE id = $1`,
        [normalizedId]
    );

    return mapRow(rows[0]);
};

const findByRecipientUserId = async (recipientUserId, filters = {}) => {
    const recipientId = normalizeId(recipientUserId);
    if (!isValidId(recipientId)) return [];

    const values = [recipientId];
    let where = "WHERE recipient_user_id = $1";

    if (filters.status !== undefined && filters.status !== null) {
        values.push(validateNotificationStatus(filters.status));
        where += " AND status = $2";
    }

    const { rows } = await pool.query(
        `SELECT * FROM public.notifications ${where}
         ORDER BY created_at DESC, id ASC`,
        values
    );

    return rows.map(mapRow);
};

const countUnreadByRecipientUserId = async (recipientUserId) => {
    const recipientId = normalizeId(recipientUserId);
    if (!isValidId(recipientId)) return 0;

    const { rows } = await pool.query(
        `SELECT COUNT(*) AS unread_count
         FROM public.notifications
         WHERE recipient_user_id = $1 AND status = 'UNREAD'`,
        [recipientId]
    );

    return Number(rows[0].unread_count);
};

const markAsRead = async (notificationId, recipientUserId) => {
    const ids = [notificationId, recipientUserId].map(normalizeId);

    if (!ids.every(isValidId)) {
        throw createHttpError(404, "Notification not found");
    }

    const { rows } = await pool.query(
        `UPDATE public.notifications
         SET status = 'READ',
             read_at = CASE WHEN status = 'UNREAD' THEN NOW() ELSE read_at END,
             updated_at = CASE WHEN status = 'UNREAD' THEN NOW() ELSE updated_at END
         WHERE id = $1 AND recipient_user_id = $2
         RETURNING *`,
        ids
    );

    if (!rows.length) {
        throw createHttpError(404, "Notification not found");
    }

    return mapRow(rows[0]);
};

const markAllAsRead = async (recipientUserId) => {
    const recipientId = normalizeId(recipientUserId);

    if (!isValidId(recipientId)) {
        return { updatedCount: 0, unreadCount: 0 };
    }

    const result = await pool.query(
        `UPDATE public.notifications
         SET status = 'READ', read_at = NOW(), updated_at = NOW()
         WHERE recipient_user_id = $1 AND status = 'UNREAD'`,
        [recipientId]
    );

    return {
        updatedCount: result.rowCount,
        unreadCount: 0
    };
};

module.exports = {
    NOTIFICATION_STATUSES,
    NOTIFICATION_TYPES,
    NOTIFICATION_REFERENCE_TYPES,
    createNotification,
    findById,
    findByRecipientUserId,
    countUnreadByRecipientUserId,
    markAsRead,
    markAllAsRead
};
