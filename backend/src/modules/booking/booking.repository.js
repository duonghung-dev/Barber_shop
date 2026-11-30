
const { randomUUID } = require("node:crypto");
const pool = require("../../config/db");

const BOOKING_STATUSES = {
    PENDING: "PENDING",
    CONFIRMED: "CONFIRMED",
    IN_PROGRESS: "IN_PROGRESS",
    COMPLETED: "COMPLETED",
    CANCELLED: "CANCELLED"
};

const RESCHEDULE_STATUSES = {
    PENDING: "PENDING",
    ACCEPTED: "ACCEPTED",
    REJECTED: "REJECTED",
    CANCELLED: "CANCELLED"
};

const OCCUPIED_BOOKING_STATUSES = [
    "PENDING",
    "CONFIRMED",
    "IN_PROGRESS"
];

const UUID_REGEX =
    /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

const PRICE_FIELDS = [
    "originalPrice",
    "promotionId",
    "promotionName",
    "promotionType",
    "discountPercent",
    "discountAmount",
    "finalPrice"
];

const NUMBER_FIELDS = new Set([
    "originalPrice",
    "discountPercent",
    "discountAmount",
    "finalPrice"
]);

const createHttpError = (statusCode, message) => {
    const error = new Error(message);
    error.statusCode = statusCode;
    return error;
};

const normalizeId = (value) => {
    const id = typeof value === "string"
        ? value.trim().toLowerCase()
        : "";

    return UUID_REGEX.test(id) ? id : null;
};

const normalizeDateTime = (value) => {
    const timestamp = typeof value === "string"
        ? Date.parse(value)
        : NaN;

    if (!Number.isFinite(timestamp)) {
        throw createHttpError(400, "Invalid date and time");
    }

    return new Date(timestamp).toISOString();
};

const validateTimeRange = (startAt, endAt) => {
    const start = normalizeDateTime(startAt);
    const end = normalizeDateTime(endAt);

    if (Date.parse(start) >= Date.parse(end)) {
        throw createHttpError(
            400,
            "End time must be later than start time"
        );
    }

    return {
        startAt: start,
        endAt: end
    };
};

const validatePricing = ({
    originalPrice,
    discountPercent,
    discountAmount,
    finalPrice
}) => {
    if (
        !Number.isSafeInteger(originalPrice) ||
        originalPrice < 0 ||
        !Number.isInteger(discountPercent) ||
        discountPercent < 0 ||
        discountPercent > 100 ||
        !Number.isSafeInteger(discountAmount) ||
        discountAmount < 0 ||
        discountAmount > originalPrice ||
        !Number.isSafeInteger(finalPrice) ||
        finalPrice < 0 ||
        finalPrice !== originalPrice - discountAmount
    ) {
        throw createHttpError(
            400,
            "Invalid booking pricing information"
        );
    }
};

const mapRow = (row) => {
    if (!row) return null;

    return Object.fromEntries(
        Object.entries(row).map(([key, value]) => {
            const field = key.replace(
                /_([a-z])/g,
                (_, letter) => letter.toUpperCase()
            );

            if (value instanceof Date) {
                value = value.toISOString();
            }

            if (NUMBER_FIELDS.has(field) && value !== null) {
                value = Number(value);

                if (!Number.isSafeInteger(value)) {
                    throw createHttpError(
                        500,
                        "Invalid database pricing information"
                    );
                }
            }

            return [field, value];
        })
    );
};

const cleanText = (value) =>
    typeof value === "string"
        ? value.trim() || null
        : null;

const transaction = async (
    work,
    conflictMessage = "Selected time slot is already booked"
) => {
    const client = await pool.connect();
    let destroyClient = false;

    try {
        await client.query("BEGIN");

        const result = await work(client);

        await client.query("COMMIT");

        return result;
    } catch (error) {
        try {
            await client.query("ROLLBACK");
        } catch {
            destroyClient = true;
        }

        if (error.code === "23P01") {
            throw createHttpError(409, conflictMessage);
        }

        if (error.code === "23503") {
            throw createHttpError(
                409,
                "Related booking information is no longer available"
            );
        }

        throw error;
    } finally {
        client.release(destroyClient);
    }
};

const makeAuditContext = (context, actorUserId) => ({
    ...context,
    actorUserId: actorUserId ?? null,
    requestId: context.requestId ?? randomUUID()
});

const toAuditSnapshot = (entityType, item) => {
    if (!item) return null;

    const fields = entityType === "bookings"
        ? [
            "id", "customerId", "barberId", "branchId",
            "serviceId", "startAt", "endAt", "status",
            "originalPrice", "discountAmount",
            "finalPrice", "promotionId",
            "cancellationReason", "cancelledByUserId",
            "cancelledByRole", "cancelledAt"
        ]
        : [
            "id", "bookingId", "barberId", "customerId",
            "originalStartAt", "originalEndAt",
            "proposedStartAt", "proposedEndAt",
            "reason", "status", "decidedAt", "decidedByUserId"
        ];

    return Object.fromEntries(
        fields.filter(field => Object.hasOwn(item, field))
            .map(field => [field, item[field]])
    );
};

const recordAudit = async (
    db, action, entityType, before, after, context
) => {
    const auditService = require("../audit/audit.service");

    await auditService.recordAuditLog({
        actorUserId: context.actorUserId,
        action,
        entityType,
        entityId: (after ?? before).id,
        beforeData: toAuditSnapshot(entityType, before),
        afterData: toAuditSnapshot(entityType, after),
        requestId: context.requestId,
        ipAddress: context.ipAddress ?? null
    }, db);
};

const findBooking = async (id, db = pool, lock = false) => {
    const normalized = normalizeId(id);

    if (!normalized) return null;

    const result = await db.query(
        `SELECT *
         FROM public.bookings
         WHERE id = $1::uuid
         ${lock ? "FOR UPDATE" : ""}`,
        [normalized]
    );

    return mapRow(result.rows[0]);
};

const findRequest = async (id, db = pool, lock = false) => {
    const normalized = normalizeId(id);

    if (!normalized) return null;

    const result = await db.query(
        `SELECT *
         FROM public.reschedule_requests
         WHERE id = $1::uuid
         ${lock ? "FOR UPDATE" : ""}`,
        [normalized]
    );

    return mapRow(result.rows[0]);
};

const findAll = async ({
    customerId,
    barberId,
    branchId,
    serviceId,
    status,
    startFrom,
    startTo
} = {}) => {
    const clauses = [];
    const values = [];

    for (const [column, value] of Object.entries({
        customer_id: customerId,
        barber_id: barberId,
        branch_id: branchId,
        service_id: serviceId
    })) {
        if (!value) continue;

        const id = normalizeId(value);

        if (!id) return [];

        values.push(id);

        clauses.push(
            `${column} = $${values.length}::uuid`
        );
    }

    if (status) {
        values.push(status);

        clauses.push(
            `status = $${values.length}::varchar`
        );
    }

    for (const [value, operator] of [
        [startFrom, ">="],
        [startTo, "<"]
    ]) {
        if (!value) continue;

        values.push(normalizeDateTime(value));

        clauses.push(
            `start_at ${operator} $${values.length}::timestamptz`
        );
    }

    const result = await pool.query(
        `SELECT *
         FROM public.bookings
         ${clauses.length
            ? "WHERE " + clauses.join(" AND ")
            : ""}
         ORDER BY start_at, id`,
        values
    );

    return result.rows.map(mapRow);
};

const findById = async (id) => findBooking(id);

const findByCustomerId = async (customerId, filters = {}) =>
    normalizeId(customerId)
        ? findAll({ ...filters, customerId })
        : [];

const findByBarberId = async (barberId, filters = {}) =>
    normalizeId(barberId)
        ? findAll({ ...filters, barberId })
        : [];

const findOverlappingBookings = async ({
    barberId,
    startAt,
    endAt,
    excludeBookingId = null
}, db = pool) => {
    const range = validateTimeRange(startAt, endAt);
    const id = normalizeId(barberId);

    if (!id) return [];

    const result = await db.query(
        `SELECT *
         FROM public.bookings
         WHERE barber_id = $1::uuid
           AND status = ANY($2::varchar[])
           AND start_at < $4::timestamptz
           AND end_at > $3::timestamptz
           AND ($5::uuid IS NULL OR id <> $5::uuid)
         ORDER BY start_at, id`,
        [
            id,
            OCCUPIED_BOOKING_STATUSES,
            range.startAt,
            range.endAt,
            normalizeId(excludeBookingId)
        ]
    );

    return result.rows.map(mapRow);
};

const writeHistory = async (
    db,
    bookingId,
    oldStatus,
    newStatus,
    actorId = null,
    reason = null
) => {
    await db.query(
        `INSERT INTO public.booking_status_history (
            booking_id,
            old_status,
            new_status,
            changed_by_user_id,
            change_reason
         )
         VALUES ($1, $2, $3, $4, $5)`,
        [
            bookingId,
            oldStatus,
            newStatus,
            actorId,
            reason
        ]
    );
};

const createBooking = async ({
    customerId,
    barberId,
    branchId,
    serviceId,
    startAt,
    endAt,
    note = null,
    originalPrice,
    promotionId = null,
    promotionName = null,
    promotionType = null,
    discountPercent = 0,
    discountAmount = 0,
    finalPrice
}, auditContext = {}) => {
    const ids = [
        customerId,
        barberId,
        branchId,
        serviceId
    ].map(normalizeId);

    if (ids.some(id => !id)) {
        throw createHttpError(
            400,
            "Required booking information is missing"
        );
    }

    if (promotionId && !normalizeId(promotionId)) {
        throw createHttpError(400, "Invalid promotion ID");
    }

    const range = validateTimeRange(startAt, endAt);

    validatePricing({
        originalPrice,
        discountPercent,
        discountAmount,
        finalPrice
    });

    return transaction(async (db) => {
        const result = await db.query(
            `INSERT INTO public.bookings (
                customer_id,
                barber_id,
                branch_id,
                service_id,
                start_at,
                end_at,
                note,
                status,
                original_price,
                promotion_id,
                promotion_name,
                promotion_type,
                discount_percent,
                discount_amount,
                final_price
             )
             VALUES (
                $1, $2, $3, $4, $5, $6, $7,
                'PENDING',
                $8, $9, $10, $11, $12, $13, $14
             )
             RETURNING *`,
            [
                ...ids,
                range.startAt,
                range.endAt,
                cleanText(note),
                originalPrice,
                normalizeId(promotionId),
                promotionName,
                promotionType,
                discountPercent,
                discountAmount,
                finalPrice
            ]
        );

        const booking = mapRow(result.rows[0]);

        await writeHistory(
            db,
            booking.id,
            null,
            booking.status,
            booking.customerId
        );

        await recordAudit(
            db,
            "BOOKING_CREATED",
            "bookings",
            null,
            booking,
            makeAuditContext(auditContext, booking.customerId)
        );

        return booking;
    });
};

const cancelPendingRequests = async (db, bookingId, context) => {
    const result = await db.query(
        `UPDATE public.reschedule_requests
         SET status = 'CANCELLED',
             decided_at = NOW(),
             decided_by_user_id = NULL,
             updated_at = NOW()
         WHERE booking_id = $1::uuid
           AND status = 'PENDING'
         RETURNING *`,
        [bookingId]
    );

    const requests = result.rows.map(mapRow).sort(
        (a, b) =>
            b.createdAt.localeCompare(a.createdAt) ||
            a.id.localeCompare(b.id)
    );

    for (const request of requests) {
        await recordAudit(
            db,
            "RESCHEDULE_REQUEST_CANCELLED",
            "reschedule_requests",
            { ...request, status: RESCHEDULE_STATUSES.PENDING },
            request,
            context
        );
    }

    return requests;
};

const changeBookingStatus = async (
    id,
    newStatus,
    actorUserId = null,
    auditContext = {}
) => transaction(async (db) => {
    const booking = await findBooking(id, db, true);

    if (!booking) return null;

    const transitions = {
        PENDING: "CONFIRMED",
        CONFIRMED: "IN_PROGRESS",
        IN_PROGRESS: "COMPLETED"
    };

    if (
        !transitions[booking.status] ||
        transitions[booking.status] !== newStatus
    ) {
        throw createHttpError(
            409,
            "Invalid booking status transition"
        );
    }

    const timestampColumn = {
        CONFIRMED: "confirmed_at",
        IN_PROGRESS: "started_at",
        COMPLETED: "completed_at"
    }[newStatus];

    const result = await db.query(
        `UPDATE public.bookings
         SET status = $2::varchar,
             ${timestampColumn} = NOW(),
             updated_at = NOW()
         WHERE id = $1::uuid
         RETURNING *`,
        [booking.id, newStatus]
    );

    const context = makeAuditContext(
        auditContext,
        normalizeId(actorUserId)
    );

    if (newStatus === BOOKING_STATUSES.IN_PROGRESS) {
        await cancelPendingRequests(db, booking.id, context);
    }

    await writeHistory(
        db,
        booking.id,
        booking.status,
        newStatus,
        actorUserId
    );

    const updated = mapRow(result.rows[0]);

    const action = newStatus === BOOKING_STATUSES.CONFIRMED
        ? "BOOKING_CONFIRMED"
        : "BOOKING_STATUS_CHANGED";

    await recordAudit(
        db, action, "bookings", booking, updated, context
    );

    return updated;
}, "Booking time conflicts with another booking");

const cancelBooking = async (id, {
    reason = null,
    cancelledByUserId = null,
    cancelledByRole = null
} = {}, auditContext = {}) => transaction(async (db) => {
    const booking = await findBooking(id, db, true);

    if (!booking) return null;

    if (!["PENDING", "CONFIRMED"].includes(booking.status)) {
        throw createHttpError(
            409,
            "Booking cannot be cancelled in its current status"
        );
    }

    const result = await db.query(
        `UPDATE public.bookings
         SET status = 'CANCELLED',
             cancellation_reason = $2,
             cancelled_by_user_id = $3,
             cancelled_by_role = $4,
             cancelled_at = NOW(),
             updated_at = NOW()
         WHERE id = $1::uuid
         RETURNING *`,
        [
            booking.id,
            cleanText(reason),
            normalizeId(cancelledByUserId),
            cancelledByRole
        ]
    );

    const context = makeAuditContext(
        auditContext,
        normalizeId(cancelledByUserId)
    );

    await cancelPendingRequests(db, booking.id, context);

    await writeHistory(
        db,
        booking.id,
        booking.status,
        "CANCELLED",
        normalizeId(cancelledByUserId),
        cleanText(reason)
    );

    const updated = mapRow(result.rows[0]);

    await recordAudit(
        db,
        "BOOKING_CANCELLED",
        "bookings",
        booking,
        updated,
        context
    );

    return updated;
});

const findAllRescheduleRequests = async ({
    bookingId,
    barberId,
    customerId,
    status
} = {}) => {
    const clauses = [];
    const values = [];

    for (const [column, value] of Object.entries({
        booking_id: bookingId,
        barber_id: barberId,
        customer_id: customerId
    })) {
        if (!value) continue;

        const id = normalizeId(value);

        if (!id) return [];

        values.push(id);

        clauses.push(
            `${column} = $${values.length}::uuid`
        );
    }

    if (status) {
        values.push(status);

        clauses.push(
            `status = $${values.length}::varchar`
        );
    }

    const result = await pool.query(
        `SELECT *
         FROM public.reschedule_requests
         ${clauses.length
            ? "WHERE " + clauses.join(" AND ")
            : ""}
         ORDER BY created_at DESC, id`,
        values
    );

    return result.rows.map(mapRow);
};

const findRescheduleRequestById = async (id) =>
    findRequest(id);

const findRescheduleRequestsByBookingId = async (bookingId) =>
    normalizeId(bookingId)
        ? findAllRescheduleRequests({ bookingId })
        : [];

const findPendingRescheduleRequestByBookingId = async (bookingId) =>
    normalizeId(bookingId)
        ? (await findAllRescheduleRequests({
            bookingId,
            status: "PENDING"
        }))[0] ?? null
        : null;

const createRescheduleRequest = async ({
    bookingId,
    barberId,
    proposedStartAt,
    proposedEndAt,
    reason = null
}, auditContext = {}) => transaction(async (db) => {
    const booking = await findBooking(bookingId, db, true);

    if (!booking) {
        throw createHttpError(404, "Booking not found");
    }

    if (booking.barberId !== normalizeId(barberId)) {
        throw createHttpError(
            403,
            "Barber is not assigned to this booking"
        );
    }

    if (booking.status !== "CONFIRMED") {
        throw createHttpError(
            409,
            "Only confirmed bookings can be rescheduled"
        );
    }

    const range = validateTimeRange(
        proposedStartAt,
        proposedEndAt
    );

    if (
        range.startAt === booking.startAt &&
        range.endAt === booking.endAt
    ) {
        throw createHttpError(
            400,
            "Proposed time must differ from the current booking time"
        );
    }

    const pending = await db.query(
        `SELECT 1
         FROM public.reschedule_requests
         WHERE booking_id = $1::uuid
           AND status = 'PENDING'`,
        [booking.id]
    );

    if (pending.rowCount > 0) {
        throw createHttpError(
            409,
            "A pending reschedule request already exists"
        );
    }

    const overlaps = await findOverlappingBookings({
        barberId: booking.barberId,
        ...range,
        excludeBookingId: booking.id
    }, db);

    if (overlaps.length) {
        throw createHttpError(
            409,
            "Proposed time slot is already booked"
        );
    }

    let result;

    try {
        result = await db.query(
            `INSERT INTO public.reschedule_requests (
                booking_id,
                barber_id,
                customer_id,
                original_start_at,
                original_end_at,
                proposed_start_at,
                proposed_end_at,
                reason,
                status
             )
             VALUES (
                $1, $2, $3, $4,
                $5, $6, $7, $8,
                'PENDING'
             )
             RETURNING *`,
            [
                booking.id,
                booking.barberId,
                booking.customerId,
                booking.startAt,
                booking.endAt,
                range.startAt,
                range.endAt,
                cleanText(reason)
            ]
        );
    } catch (error) {
        if (error.code === "23505") {
            throw createHttpError(
                409,
                "A pending reschedule request already exists"
            );
        }

        throw error;
    }

    const request = mapRow(result.rows[0]);

    await recordAudit(
        db,
        "RESCHEDULE_REQUEST_CREATED",
        "reschedule_requests",
        null,
        request,
        makeAuditContext(auditContext, auditContext.actorUserId)
    );

    return request;
}, "Proposed time slot is already booked");

const decideRescheduleRequest = async ({
    requestId,
    customerId,
    decision,
    pricing = null
}, auditContext = {}) => transaction(async (db) => {
    const initial = await findRequest(requestId, db);

    if (!initial) return null;

    let booking = await findBooking(
        initial.bookingId,
        db,
        true
    );

    const request = await findRequest(
        requestId,
        db,
        true
    );

    if (!request) return null;

    const customer = normalizeId(customerId);

    if (request.customerId !== customer) {
        throw createHttpError(
            403,
            "This reschedule request does not belong to the customer"
        );
    }

    if (request.status !== "PENDING") {
        throw createHttpError(
            409,
            "Reschedule request has already been processed"
        );
    }

    if (!["ACCEPTED", "REJECTED"].includes(decision)) {
        throw createHttpError(
            400,
            "Invalid reschedule decision"
        );
    }

    if (!booking) {
        throw createHttpError(404, "Booking not found");
    }

    if (booking.customerId !== customer) {
        throw createHttpError(
            403,
            "This booking does not belong to the customer"
        );
    }

    if (booking.status !== "CONFIRMED") {
        throw createHttpError(
            409,
            "Booking cannot be rescheduled in its current status"
        );
    }

    if (
        booking.startAt !== request.originalStartAt ||
        booking.endAt !== request.originalEndAt
    ) {
        throw createHttpError(
            409,
            "Original booking time has changed"
        );
    }

    const beforeBooking = booking;
    const context = makeAuditContext(auditContext, customer);

    if (decision === "ACCEPTED") {
        const overlaps = await findOverlappingBookings({
            barberId: booking.barberId,
            startAt: request.proposedStartAt,
            endAt: request.proposedEndAt,
            excludeBookingId: booking.id
        }, db);

        if (overlaps.length) {
            throw createHttpError(
                409,
                "Proposed time slot is no longer available"
            );
        }

        if (
            !pricing ||
            typeof pricing !== "object" ||
            Array.isArray(pricing)
        ) {
            throw createHttpError(
                400,
                "Updated pricing information is required"
            );
        }

        validatePricing(pricing);

        if (
            PRICE_FIELDS.some(
                field => booking[field] !== (pricing[field] ?? null)
            )
        ) {
            throw createHttpError(
                409,
                "Booking pricing and promotion must remain unchanged when rescheduling"
            );
        }

        const result = await db.query(
            `UPDATE public.bookings
             SET start_at = $2,
                 end_at = $3,
                 updated_at = NOW()
             WHERE id = $1::uuid
             RETURNING *`,
            [
                booking.id,
                request.proposedStartAt,
                request.proposedEndAt
            ]
        );

        booking = mapRow(result.rows[0]);
    }

    const result = await db.query(
        `UPDATE public.reschedule_requests
         SET status = $2::varchar,
             decided_at = NOW(),
             decided_by_user_id = $3,
             updated_at = NOW()
         WHERE id = $1::uuid
         RETURNING *`,
        [
            request.id,
            decision,
            customer
        ]
    );

    const updatedRequest = mapRow(result.rows[0]);

    await recordAudit(
        db,
        decision === "ACCEPTED"
            ? "RESCHEDULE_REQUEST_ACCEPTED"
            : "RESCHEDULE_REQUEST_REJECTED",
        "reschedule_requests",
        request,
        updatedRequest,
        context
    );

    if (decision === "ACCEPTED") {
        await recordAudit(
            db,
            "BOOKING_RESCHEDULED",
            "bookings",
            beforeBooking,
            booking,
            context
        );
    }

    return {
        request: updatedRequest,
        booking
    };
}, "Proposed time slot is no longer available");

const cancelPendingRescheduleRequestsForBooking = async (
    bookingId,
    auditContext = {}
) => transaction(async (db) => {
    const booking = await findBooking(
        bookingId,
        db,
        true
    );

    return booking
        ? cancelPendingRequests(
            db,
            booking.id,
            makeAuditContext(auditContext, auditContext.actorUserId)
        )
        : [];
});

module.exports = {
    BOOKING_STATUSES,
    RESCHEDULE_STATUSES,
    OCCUPIED_BOOKING_STATUSES,
    findAll,
    findById,
    findByCustomerId,
    findByBarberId,
    findOverlappingBookings,
    createBooking,
    changeBookingStatus,
    cancelBooking,
    findAllRescheduleRequests,
    findRescheduleRequestById,
    findRescheduleRequestsByBookingId,
    findPendingRescheduleRequestByBookingId,
    createRescheduleRequest,
    decideRescheduleRequest,
    cancelPendingRescheduleRequestsForBooking
};
