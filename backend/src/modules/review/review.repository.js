
const { randomUUID } = require("node:crypto");
const pool = require("../../config/db");

const REVIEW_STATUSES = Object.freeze({
    VISIBLE: "VISIBLE",
    HIDDEN: "HIDDEN"
});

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

const normalizeText = (value, maxLength, label) => {
    if (value === undefined || value === null) return null;

    if (
        typeof value !== "string" ||
        value.includes("\0") ||
        value.trim().length > maxLength
    ) {
        throw createHttpError(
            400,
            `${label} must be a string with at most ${maxLength} characters`
        );
    }

    return value.trim() || null;
};

const toIso = (value) =>
    value == null ? null : new Date(value).toISOString();

const mapRow = (row) => row ? {
    id: row.id,
    bookingId: row.booking_id,
    customerId: row.customer_id,
    barberId: row.barber_id,
    branchId: row.branch_id,
    serviceId: row.service_id,
    rating: Number(row.rating),
    comment: row.comment,
    status: row.status,
    moderationReason: row.moderation_reason,
    moderatedAt: toIso(row.moderated_at),
    moderatedByUserId: row.moderated_by_user_id,
    createdAt: toIso(row.created_at),
    updatedAt: toIso(row.updated_at)
} : null;

const withTransaction = async (work) => {
    const client = await pool.connect();

    try {
        await client.query("BEGIN");
        const result = await work(client);
        await client.query("COMMIT");
        return result;
    } catch (error) {
        await client.query("ROLLBACK");
        throw error;
    } finally {
        client.release();
    }
};

const makeAuditContext = (context, actorUserId) => ({
    ...context,
    actorUserId: actorUserId ?? null,
    requestId: context.requestId ?? randomUUID()
});

const toAuditSnapshot = (review) => {
    if (!review) return null;

    return {
        id: review.id,
        bookingId: review.bookingId,
        customerId: review.customerId,
        barberId: review.barberId,
        rating: review.rating,
        status: review.status,
        moderationReason: review.moderationReason,
        moderatedAt: review.moderatedAt,
        moderatedByUserId: review.moderatedByUserId
    };
};

const recordAudit = async (
    client, action, before, after, context
) => {
    const auditService = require("../audit/audit.service");

    await auditService.recordAuditLog({
        actorUserId: context.actorUserId,
        action,
        entityType: "reviews",
        entityId: (after ?? before).id,
        beforeData: toAuditSnapshot(before),
        afterData: toAuditSnapshot(after),
        requestId: context.requestId,
        ipAddress: context.ipAddress ?? null
    }, client);
};

const findAll = async (filters = {}) => {
    const columns = {
        bookingId: "booking_id",
        customerId: "customer_id",
        barberId: "barber_id",
        branchId: "branch_id",
        serviceId: "service_id",
        status: "status",
        rating: "rating"
    };

    const conditions = [];
    const values = [];

    for (const [field, column] of Object.entries(columns)) {
        let value = filters[field];

        if (value === undefined || value === null) continue;

        if (field.endsWith("Id")) {
            if (!value) continue;
            value = normalizeId(value);
        }

        values.push(value);
        conditions.push(`${column} = $${values.length}`);
    }

    const where = conditions.length
        ? `WHERE ${conditions.join(" AND ")}`
        : "";

    const { rows } = await pool.query(
        `SELECT * FROM public.reviews ${where}
         ORDER BY created_at DESC, id ASC`,
        values
    );

    return rows.map(mapRow);
};

const findById = async (id) => {
    if (!normalizeId(id)) return null;

    const { rows } = await pool.query(
        "SELECT * FROM public.reviews WHERE id = $1",
        [normalizeId(id)]
    );

    return mapRow(rows[0]);
};

const findByBookingId = async (bookingId) => {
    if (!normalizeId(bookingId)) return null;

    const { rows } = await pool.query(
        "SELECT * FROM public.reviews WHERE booking_id = $1",
        [normalizeId(bookingId)]
    );

    return mapRow(rows[0]);
};

const findByCustomerId = async (
    customerId,
    filters = {}
) => {
    if (!normalizeId(customerId)) return [];

    return findAll({
        ...filters,
        customerId
    });
};

const findByBarberId = async (
    barberId,
    filters = {}
) => {
    if (!normalizeId(barberId)) return [];

    return findAll({
        ...filters,
        barberId
    });
};

const createReview = async ({
    bookingId, customerId, barberId, branchId, serviceId,
    rating, comment = null
}, auditContext = {}) => {
    const ids = [
        bookingId,
        customerId,
        barberId,
        branchId,
        serviceId
    ].map(normalizeId);

    if (ids.some(id => !id)) {
        throw createHttpError(
            400,
            "Required review information is missing"
        );
    }

    if (!Number.isInteger(rating) || rating < 1 || rating > 5) {
        throw createHttpError(
            400,
            "Rating must be an integer from 1 to 5"
        );
    }

    const normalizedComment = normalizeText(
        comment, 1000, "Comment"
    );

    try {
        return await withTransaction(async client => {
            const { rows } = await client.query(
                `SELECT id, customer_id, barber_id,
                        branch_id, service_id, status
                 FROM public.bookings
                 WHERE id = $1 FOR UPDATE`,
                [ids[0]]
            );

            const booking = rows[0];

            if (!booking || booking.customer_id !== ids[1]) {
                throw createHttpError(404, "Booking not found");
            }

            if (booking.status !== "COMPLETED") {
                throw createHttpError(
                    409,
                    "Only completed bookings can be reviewed"
                );
            }

            if (
                booking.barber_id !== ids[2] ||
                booking.branch_id !== ids[3] ||
                booking.service_id !== ids[4]
            ) {
                throw createHttpError(
                    409,
                    "Booking information has changed"
                );
            }

            const result = await client.query(
                `INSERT INTO public.reviews
                    (booking_id, customer_id, barber_id,
                     branch_id, service_id, rating, comment, status)
                 VALUES ($1, $2, $3, $4, $5, $6, $7, 'VISIBLE')
                 RETURNING *`,
                [...ids, rating, normalizedComment]
            );

            const review = mapRow(result.rows[0]);

            await recordAudit(
                client,
                "REVIEW_CREATED",
                null,
                review,
                makeAuditContext(auditContext, review.customerId)
            );

            return review;
        });
    } catch (error) {
        if (error.code === "23505") {
            throw createHttpError(
                409,
                "This booking has already been reviewed"
            );
        }

        throw error;
    }
};

const moderateReview = async ({
    reviewId,
    status,
    reason = null,
    moderatedByUserId
}, auditContext = {}) => {
    if (!Object.values(REVIEW_STATUSES).includes(status)) {
        throw createHttpError(
            400,
            "Invalid review moderation status"
        );
    }

    const adminId = normalizeId(moderatedByUserId);

    if (!adminId) {
        throw createHttpError(
            400,
            "Moderating admin ID is required"
        );
    }

    const normalizedReason = normalizeText(
        reason, 500, "Moderation reason"
    );

    if (
        status === REVIEW_STATUSES.HIDDEN &&
        !normalizedReason
    ) {
        throw createHttpError(
            400,
            "Moderation reason is required when hiding a review"
        );
    }

    if (!normalizeId(reviewId)) {
        throw createHttpError(404, "Review not found");
    }

    return withTransaction(async client => {
        const { rows } = await client.query(
            `SELECT * FROM public.reviews
             WHERE id = $1 FOR UPDATE`,
            [normalizeId(reviewId)]
        );

        const review = rows[0];

        if (!review) {
            throw createHttpError(404, "Review not found");
        }

        if (review.status === status) {
            throw createHttpError(
                409,
                "Review already has the requested status"
            );
        }

        const result = await client.query(
            `UPDATE public.reviews
             SET status = $2,
                 moderation_reason = $3,
                 moderated_by_user_id = $4,
                 moderated_at = NOW(),
                 updated_at = NOW()
             WHERE id = $1
             RETURNING *`,
            [review.id, status, normalizedReason, adminId]
        );

        await client.query(
            `INSERT INTO public.review_moderation_history
                (review_id, old_status, new_status,
                 reason, moderated_by_user_id, moderated_at)
             VALUES ($1, $2, $3, $4, $5, NOW())`,
            [
                review.id,
                review.status,
                status,
                normalizedReason,
                adminId
            ]
        );

        const updatedReview = mapRow(result.rows[0]);

        await recordAudit(
            client,
            "REVIEW_MODERATED",
            mapRow(review),
            updatedReview,
            makeAuditContext(auditContext, adminId)
        );

        return updatedReview;
    });
};

const getBarberRatingSummary = async (barberId) => {
    const normalizedBarberId = normalizeId(barberId);

    const { rows } = await pool.query(
        `SELECT COUNT(*) AS total_reviews,
                COALESCE(ROUND(AVG(rating), 2), 0) AS average_rating,
                COUNT(*) FILTER (WHERE rating = 1) AS rating_1,
                COUNT(*) FILTER (WHERE rating = 2) AS rating_2,
                COUNT(*) FILTER (WHERE rating = 3) AS rating_3,
                COUNT(*) FILTER (WHERE rating = 4) AS rating_4,
                COUNT(*) FILTER (WHERE rating = 5) AS rating_5
         FROM public.reviews
         WHERE barber_id = $1
           AND status = 'VISIBLE'`,
        [normalizedBarberId]
    );

    const row = rows[0];

    return {
        barberId: normalizedBarberId,
        averageRating: Number(row.average_rating),
        totalReviews: Number(row.total_reviews),
        ratingDistribution: {
            1: Number(row.rating_1),
            2: Number(row.rating_2),
            3: Number(row.rating_3),
            4: Number(row.rating_4),
            5: Number(row.rating_5)
        }
    };
};

module.exports = {
    REVIEW_STATUSES,
    findAll,
    findById,
    findByBookingId,
    findByCustomerId,
    findByBarberId,
    createReview,
    moderateReview,
    getBarberRatingSummary
};
