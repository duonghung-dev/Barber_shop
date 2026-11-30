
const { isIP } = require("node:net");
const auditRepository = require("./audit.repository");
const authRepository = require("../auth/auth.repository");

const UUID_PATTERN =
    /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

const TIME_PATTERN = /^([01]\d|2[0-3]):[0-5]\d$/;

const AUDIT_FIELDS = {
    users: [
        "id", "fullName", "role", "status", "passwordSetupRequired"
    ],
    branches: [
        "id", "name", "openingTime", "closingTime", "status"
    ],
    services: [
        "id", "name", "price", "durationMinutes", "status"
    ],
    barbers: [
        "id", "userId", "branchId", "experienceYears", "status"
    ],
    barber_services: [
        "barberId", "serviceId"
    ],
    barber_weekly_schedules: [
        "id", "barberId", "workingDayCount", "shiftCount", "workingDays"
    ],
    barber_working_days: [
        "id", "scheduleId", "dayOfWeek"
    ],
    barber_working_shifts: [
        "id", "workingDayId", "startTime", "endTime"
    ],
    barber_time_off: [
        "id", "barberId", "startAt", "endAt", "status"
    ],
    promotions: [
        "id", "name", "type", "discountPercent",
        "startDate", "endDate", "status"
    ],
    bookings: [
        "id", "customerId", "barberId", "branchId",
        "serviceId", "startAt", "endAt", "status",
        "originalPrice", "discountAmount", "finalPrice",
        "promotionId", "cancellationReason", "cancelledByUserId",
        "cancelledByRole", "cancelledAt"
    ],
    reschedule_requests: [
        "id", "bookingId", "barberId", "customerId",
        "originalStartAt", "originalEndAt",
        "proposedStartAt", "proposedEndAt",
        "reason", "status", "decidedAt", "decidedByUserId"
    ],
    reviews: [
        "id", "bookingId", "customerId", "barberId",
        "rating", "status", "moderationReason",
        "moderatedAt", "moderatedByUserId"
    ],
    salon_settings: [
        "id", "salonName", "websiteUrl"
    ]
};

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

const validateOptionalId = (value, fieldName) => {
    if (value === null || value === undefined) {
        return null;
    }

    const id = normalizeId(value);

    if (!UUID_PATTERN.test(id)) {
        throw createHttpError(400, `Invalid ${fieldName}`);
    }

    return id;
};

const requireAdmin = async (userId) => {
    const id = normalizeId(userId);

    if (!UUID_PATTERN.test(id)) {
        throw createHttpError(401, "Invalid authentication");
    }

    const user = await authRepository.findById(id);

    if (
        !user ||
        user.role !== "ADMIN" ||
        user.status !== "ACTIVE"
    ) {
        throw createHttpError(403, "Access denied");
    }

    return user;
};

const sanitizeWeeklyWorkingDays = (workingDays) => {
    if (!Array.isArray(workingDays) || workingDays.length > 7) {
        return null;
    }

    const result = [];
    const usedDays = new Set();

    for (const day of workingDays) {
        if (
            !day ||
            typeof day !== "object" ||
            Array.isArray(day) ||
            !Number.isInteger(day.dayOfWeek) ||
            day.dayOfWeek < 1 ||
            day.dayOfWeek > 7 ||
            usedDays.has(day.dayOfWeek) ||
            !Array.isArray(day.shifts) ||
            day.shifts.length > 8
        ) {
            return null;
        }

        usedDays.add(day.dayOfWeek);
        const shifts = [];

        for (const shift of day.shifts) {
            if (
                !shift ||
                typeof shift !== "object" ||
                Array.isArray(shift) ||
                typeof shift.startTime !== "string" ||
                typeof shift.endTime !== "string" ||
                !TIME_PATTERN.test(shift.startTime) ||
                !TIME_PATTERN.test(shift.endTime) ||
                shift.startTime >= shift.endTime
            ) {
                return null;
            }

            shifts.push({
                startTime: shift.startTime,
                endTime: shift.endTime
            });
        }

        result.push({
            dayOfWeek: day.dayOfWeek,
            shifts
        });
    }

    return result;
};

const sanitizeSnapshot = (entityType, data) => {
    if (
        !data ||
        typeof data !== "object" ||
        Array.isArray(data)
    ) {
        return null;
    }

    const allowedFields = AUDIT_FIELDS[entityType] || [];
    const result = {};

    for (const field of allowedFields) {
        if (!Object.prototype.hasOwnProperty.call(data, field)) {
            continue;
        }

        const value = data[field];

        if (
            entityType === "barber_weekly_schedules" &&
            field === "workingDays"
        ) {
            const workingDays = sanitizeWeeklyWorkingDays(value);
            if (workingDays !== null) {
                result[field] = workingDays;
            }
            continue;
        }

        if (
            value === null ||
            typeof value === "boolean" ||
            (typeof value === "number" && Number.isFinite(value)) ||
            (typeof value === "string" && value.length <= 500)
        ) {
            result[field] = value;
        } else if (
            value instanceof Date &&
            Number.isFinite(value.getTime())
        ) {
            result[field] = value.toISOString();
        } else if (typeof value === "bigint") {
            result[field] = value.toString();
        }
    }

    return Object.keys(result).length > 0
        ? result
        : null;
};

const normalizeRequestId = (value) => {
    if (typeof value !== "string") {
        return null;
    }

    const requestId = value.trim();

    return /^[a-zA-Z0-9._:-]{1,100}$/.test(requestId)
        ? requestId
        : null;
};

const normalizeIpAddress = (value) => {
    if (typeof value !== "string") {
        return null;
    }

    const ipAddress = value.trim();

    return isIP(ipAddress) ? ipAddress : null;
};

const recordAuditLog = async ({
    actorUserId = null,
    action,
    entityType,
    entityId = null,
    beforeData = null,
    afterData = null,
    requestId = null,
    ipAddress = null
}, executor) => {
    const normalizedAction = typeof action === "string"
        ? action.trim().toUpperCase()
        : "";

    const normalizedEntityType = typeof entityType === "string"
        ? entityType.trim().toLowerCase()
        : "";

    if (!/^[A-Z][A-Z0-9_]{0,79}$/.test(normalizedAction)) {
        throw createHttpError(400, "Invalid audit action");
    }

    if (
        !Object.prototype.hasOwnProperty.call(
            AUDIT_FIELDS,
            normalizedEntityType
        )
    ) {
        throw createHttpError(400, "Invalid audit entity type");
    }

    return auditRepository.create({
        actorUserId: validateOptionalId(
            actorUserId,
            "actor user ID"
        ),
        action: normalizedAction,
        entityType: normalizedEntityType,
        entityId: validateOptionalId(
            entityId,
            "entity ID"
        ),
        beforeData: sanitizeSnapshot(
            normalizedEntityType,
            beforeData
        ),
        afterData: sanitizeSnapshot(
            normalizedEntityType,
            afterData
        ),
        requestId: normalizeRequestId(requestId),
        ipAddress: normalizeIpAddress(ipAddress)
    }, executor);
};

const getAuditLogs = async (adminUserId, filters = {}) => {
    await requireAdmin(adminUserId);

    return auditRepository.findAll(filters);
};

const getAuditLogById = async (adminUserId, auditId) => {
    await requireAdmin(adminUserId);

    const id = normalizeId(auditId);

    if (!UUID_PATTERN.test(id)) {
        throw createHttpError(400, "Invalid audit ID");
    }

    const auditLog = await auditRepository.findById(id);

    if (!auditLog) {
        throw createHttpError(404, "Audit log not found");
    }

    return auditLog;
};

module.exports = {
    recordAuditLog,
    getAuditLogs,
    getAuditLogById
};
