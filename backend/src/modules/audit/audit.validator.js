const UUID_PATTERN =
    /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

const ADMIN_FILTERS = new Set([
    "actorUserId", "actorRole", "action", "entityType",
    "entityId", "from", "to", "page", "limit"
]);

const USER_ROLES = new Set(["ADMIN", "BARBER", "CUSTOMER"]);
const DAY_MS = 24 * 60 * 60 * 1000;

const createHttpError = (statusCode, message) => {
    const error = new Error(message);
    error.statusCode = statusCode;
    return error;
};

const readText = (query, field) => {
    const value = query[field];

    if (value === undefined) {
        return undefined;
    }

    if (typeof value !== "string" || !value.trim()) {
        throw createHttpError(400, `Invalid ${field}`);
    }

    return value.trim();
};

const normalizeUuid = (value, field) => {
    if (typeof value !== "string" || !UUID_PATTERN.test(value)) {
        throw createHttpError(400, `Invalid ${field}`);
    }

    return value.toLowerCase();
};

const parsePositiveInteger = (value, field, defaultValue) => {
    if (value === undefined) {
        return defaultValue;
    }

    const number = Number(value);

    if (!/^\d+$/.test(value) || !Number.isSafeInteger(number) || number < 1) {
        throw createHttpError(400, `Invalid ${field}`);
    }

    return number;
};

const parseDate = (value, field) => {
    if (!/^\d{4}-\d{2}-\d{2}$/.test(value) || value.startsWith("0000")) {
        throw createHttpError(400, `Invalid ${field}. Use YYYY-MM-DD`);
    }

    const date = new Date(`${value}T00:00:00.000Z`);

    if (!Number.isFinite(date.getTime()) || date.toISOString().slice(0, 10) !== value) {
        throw createHttpError(400, `Invalid ${field}`);
    }

    return new Date(`${value}T00:00:00+07:00`).getTime();
};

const validateAuditFilters = (req, res, next) => {
    try {
        const query = req.query || {};
        const filters = {};

        for (const key of Object.keys(query)) {
            if (!ADMIN_FILTERS.has(key)) {
                throw createHttpError(400, `Unsupported query parameter: ${key}`);
            }
        }

        for (const field of ["actorUserId", "entityId"]) {
            const value = readText(query, field);

            if (value !== undefined) {
                filters[field] = normalizeUuid(value, field);
            }
        }

        const role = readText(query, "actorRole");

        if (role !== undefined) {
            filters.actorRole = role.toUpperCase();

            if (!USER_ROLES.has(filters.actorRole)) {
                throw createHttpError(400, "Invalid actorRole");
            }
        }

        const action = readText(query, "action");

        if (action !== undefined) {
            filters.action = action.toUpperCase();

            if (!/^[A-Z][A-Z0-9_]{0,79}$/.test(filters.action)) {
                throw createHttpError(400, "Invalid action");
            }
        }

        const entityType = readText(query, "entityType");

        if (entityType !== undefined) {
            filters.entityType = entityType.toLowerCase();

            if (!/^[a-z][a-z0-9_]{0,79}$/.test(filters.entityType)) {
                throw createHttpError(400, "Invalid entityType");
            }
        }

        const from = readText(query, "from");
        const to = readText(query, "to");

        if (from !== undefined) {
            filters.from = new Date(
                parseDate(from, "from")
            ).toISOString();
        }

        if (to !== undefined) {
            filters.to = new Date(
                parseDate(to, "to") + DAY_MS
            ).toISOString();
        }

        if (from !== undefined && to !== undefined && from > to) {
            throw createHttpError(400, "from must not be after to");
        }

        filters.page = parsePositiveInteger(
            readText(query, "page"), "page", 1
        );

        filters.limit = parsePositiveInteger(
            readText(query, "limit"), "limit", 20
        );

        if (filters.limit > 100) {
            throw createHttpError(400, "limit must not exceed 100");
        }

        if (!Number.isSafeInteger((filters.page - 1) * filters.limit)) {
            throw createHttpError(400, "Invalid pagination offset");
        }

        req.validatedQuery = filters;

        next();
    } catch (error) {
        next(error);
    }
};

const validateAuditLogId = (req, res, next) => {
    try {
        normalizeUuid(req.params.auditId, "auditId");

        next();
    } catch (error) {
        next(error);
    }
};

module.exports = {
    validateAuditFilters,
    validateAuditLogId
};