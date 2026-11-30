
const DAY_MS = 24 * 60 * 60 * 1000;
const VIETNAM_OFFSET_MS = 7 * 60 * 60 * 1000;
const MAX_DATE_RANGE_DAYS = 366;

const GROUP_BY_VALUES = [
    "day",
    "week",
    "month"
];

const ADMIN_FILTER_FIELDS = [
    "from",
    "to",
    "branchId"
];

const BOOKING_FILTER_FIELDS = [
    ...ADMIN_FILTER_FIELDS,
    "groupBy"
];

const createHttpError = (statusCode, message) => {
    const error = new Error(message);
    error.statusCode = statusCode;
    return error;
};

const isObject = (value) => {
    return (
        value !== null &&
        typeof value === "object" &&
        !Array.isArray(value)
    );
};

const normalizeQuery = (query) => {
    if (!isObject(query)) {
        throw createHttpError(
            400,
            "Invalid query parameters"
        );
    }

    const normalizedQuery = {};

    for (const [key, value] of Object.entries(query)) {
        if (typeof value !== "string") {
            throw createHttpError(
                400,
                `Invalid value for ${key}`
            );
        }

        normalizedQuery[key] = value.trim();
    }

    return normalizedQuery;
};

const assertAllowedFields = (query, allowedFields) => {
    const invalidFields = Object.keys(query).filter(
        (field) => !allowedFields.includes(field)
    );

    if (invalidFields.length > 0) {
        throw createHttpError(
            400,
            `Unexpected query parameters: ${invalidFields.join(", ")}`
        );
    }
};

const parseDate = (value, field) => {
    if (
        typeof value !== "string" ||
        !/^\d{4}-\d{2}-\d{2}$/.test(value)
    ) {
        throw createHttpError(
            400,
            `${field} must use YYYY-MM-DD format`
        );
    }

    const timestamp = Date.parse(
        `${value}T00:00:00.000Z`
    );

    if (
        !Number.isFinite(timestamp) ||
        new Date(timestamp).toISOString().slice(0, 10) !== value
    ) {
        throw createHttpError(
            400,
            `Invalid ${field} date`
        );
    }

    return timestamp;
};

const getCurrentMonthRange = () => {
    const vietnamDate = new Date(
        Date.now() + VIETNAM_OFFSET_MS
    );

    const year = vietnamDate.getUTCFullYear();
    const month = vietnamDate.getUTCMonth() + 1;

    const formattedYear = String(year).padStart(4, "0");
    const formattedMonth = String(month).padStart(2, "0");

    const lastDay = new Date(
        Date.UTC(year, month, 0)
    ).getUTCDate();

    return {
        from: `${formattedYear}-${formattedMonth}-01`,
        to: `${formattedYear}-${formattedMonth}-${String(lastDay).padStart(2, "0")}`
    };
};

const validateDateRange = (query) => {
    const hasFrom = Object.hasOwn(query, "from");
    const hasTo = Object.hasOwn(query, "to");

    if (hasFrom !== hasTo) {
        throw createHttpError(
            400,
            "Both from and to are required"
        );
    }

    const range = hasFrom
        ? {
            from: query.from,
            to: query.to
        }
        : getCurrentMonthRange();

    const fromTimestamp = parseDate(
        range.from,
        "from"
    );

    const toTimestamp = parseDate(
        range.to,
        "to"
    );

    if (fromTimestamp > toTimestamp) {
        throw createHttpError(
            400,
            "from must not be later than to"
        );
    }

    const totalDays =
        (toTimestamp - fromTimestamp) / DAY_MS + 1;

    if (totalDays > MAX_DATE_RANGE_DAYS) {
        throw createHttpError(
            400,
            `Date range cannot exceed ${MAX_DATE_RANGE_DAYS} days`
        );
    }

    return range;
};

const validateBranchId = (value) => {
    if (value === undefined) {
        return null;
    }

    const uuidRegex =
        /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

    if (
        typeof value !== "string" ||
        !uuidRegex.test(value)
    ) {
        throw createHttpError(
            400,
            "Invalid branchId"
        );
    }

    return value.toLowerCase();
};

const validateGroupBy = (value) => {
    if (value === undefined) {
        return "day";
    }

    if (!GROUP_BY_VALUES.includes(value)) {
        throw createHttpError(
            400,
            "groupBy must be day, week or month"
        );
    }

    return value;
};

const validateAdminFilters = (req, res, next) => {
    try {
        const query = normalizeQuery(req.query);

        assertAllowedFields(
            query,
            ADMIN_FILTER_FIELDS
        );

        const range = validateDateRange(query);

        req.validatedQuery = {
            from: range.from,
            to: range.to,
            branchId: validateBranchId(query.branchId)
        };

        return next();
    } catch (error) {
        return next(error);
    }
};

const validateBookingStatisticsFilters = (
    req,
    res,
    next
) => {
    try {
        const query = normalizeQuery(req.query);

        assertAllowedFields(
            query,
            BOOKING_FILTER_FIELDS
        );

        const range = validateDateRange(query);

        req.validatedQuery = {
            from: range.from,
            to: range.to,
            branchId: validateBranchId(query.branchId),
            groupBy: validateGroupBy(query.groupBy)
        };

        return next();
    } catch (error) {
        return next(error);
    }
};

const validateBarberDashboardFilters = (
    req,
    res,
    next
) => {
    try {
        const query = normalizeQuery(req.query);

        if (Object.keys(query).length > 0) {
            throw createHttpError(
                400,
                "Barber dashboard does not accept query parameters"
            );
        }

        req.validatedQuery = {};

        return next();
    } catch (error) {
        return next(error);
    }
};

module.exports = {
    validateAdminFilters,
    validateBookingStatisticsFilters,
    validateBarberDashboardFilters
};
