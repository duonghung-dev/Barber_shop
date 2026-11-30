
const { sendError } = require("../../utils/apiResponse");

const {
    BOOKING_STATUSES
} = require("./booking.repository");

const UUID_REGEX =
    /^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$/;

const DATE_REGEX = /^\d{4}-\d{2}-\d{2}$/;

const DATETIME_REGEX =
    /^(\d{4}-\d{2}-\d{2})T([01]\d|2[0-3]):([0-5]\d)(?::([0-5]\d)(?:\.\d{1,3})?)?(Z|[+-](?:0\d|1[0-4]):[0-5]\d)$/;

const isPlainObject = (value) => {
    return (
        value !== null &&
        typeof value === "object" &&
        !Array.isArray(value)
    );
};

const hasOwnField = (object, field) => {
    return Object.prototype.hasOwnProperty.call(
        object,
        field
    );
};

const createValidationError = (field, message) => {
    return {
        field,
        message
    };
};

const sendValidationErrors = (res, errors) => {
    return sendError(res, {
        statusCode: 400,
        message: "Validation failed",
        errors
    });
};

const validateAllowedFields = (
    object,
    allowedFields,
    errors
) => {
    for (const field of Object.keys(object)) {
        if (!allowedFields.includes(field)) {
            errors.push(
                createValidationError(
                    field,
                    "Field is not allowed"
                )
            );
        }
    }
};

const isValidUUID = (value) => {
    return (
        typeof value === "string" &&
        UUID_REGEX.test(value)
    );
};

const isValidDate = (value) => {
    if (
        typeof value !== "string" ||
        !DATE_REGEX.test(value)
    ) {
        return false;
    }

    const year = Number(value.slice(0, 4));

    if (year < 1) {
        return false;
    }

    const date = new Date(
        `${value}T00:00:00.000Z`
    );

    return (
        Number.isFinite(date.getTime()) &&
        date.toISOString().slice(0, 10) === value
    );
};

const isValidDateTime = (value) => {
    if (typeof value !== "string") {
        return false;
    }

    const match = DATETIME_REGEX.exec(value);

    if (!match || !isValidDate(match[1])) {
        return false;
    }

    const timezone = match[5];

    if (timezone !== "Z") {
        const offsetHours = Number(
            timezone.slice(1, 3)
        );

        const offsetMinutes = Number(
            timezone.slice(4, 6)
        );

        if (
            offsetHours > 14 ||
            (offsetHours === 14 && offsetMinutes !== 0)
        ) {
            return false;
        }
    }

    return Number.isFinite(Date.parse(value));
};

const validateOptionalText = (
    value,
    field,
    maxLength,
    errors
) => {
    if (
        value === undefined ||
        value === null
    ) {
        return;
    }

    if (
        typeof value !== "string" ||
        value.includes("\0") ||
        value.trim().length > maxLength
    ) {
        errors.push(
            createValidationError(
                field,
                `${field} must be a string with at most ${maxLength} characters`
            )
        );
    }
};

const validateRequiredText = (
    value,
    field,
    maxLength,
    errors
) => {
    if (
        typeof value !== "string" ||
        value.includes("\0") ||
        value.trim().length === 0 ||
        value.trim().length > maxLength
    ) {
        errors.push(
            createValidationError(
                field,
                `${field} must contain between 1 and ${maxLength} characters`
            )
        );
    }
};

const validateBookingId = (req, res, next) => {
    if (!isValidUUID(req.params.id)) {
        return sendValidationErrors(res, [
            createValidationError(
                "id",
                "A valid booking ID is required"
            )
        ]);
    }

    return next();
};

const validateCreateBooking = (req, res, next) => {
    const body = req.body;

    if (!isPlainObject(body)) {
        return sendValidationErrors(res, [
            createValidationError(
                "body",
                "Request body must be a JSON object"
            )
        ]);
    }

    const errors = [];

    validateAllowedFields(
        body,
        [
            "barberId",
            "serviceId",
            "startAt",
            "note"
        ],
        errors
    );

    if (!isValidUUID(body.barberId)) {
        errors.push(
            createValidationError(
                "barberId",
                "A valid barber ID is required"
            )
        );
    }

    if (!isValidUUID(body.serviceId)) {
        errors.push(
            createValidationError(
                "serviceId",
                "A valid service ID is required"
            )
        );
    }

    if (!isValidDateTime(body.startAt)) {
        errors.push(
            createValidationError(
                "startAt",
                "Start time must be a valid ISO 8601 datetime with timezone"
            )
        );
    }

    validateOptionalText(
        body.note,
        "note",
        500,
        errors
    );

    if (errors.length > 0) {
        return sendValidationErrors(
            res,
            errors
        );
    }

    return next();
};

const validateCustomerCancelBooking = (
    req,
    res,
    next
) => {
    const body = req.body === undefined
        ? {}
        : req.body;

    if (!isPlainObject(body)) {
        return sendValidationErrors(res, [
            createValidationError(
                "body",
                "Request body must be a JSON object"
            )
        ]);
    }

    const errors = [];

    validateAllowedFields(
        body,
        ["reason"],
        errors
    );

    validateOptionalText(
        body.reason,
        "reason",
        500,
        errors
    );

    if (errors.length > 0) {
        return sendValidationErrors(
            res,
            errors
        );
    }

    req.body = body;

    return next();
};

const validateAdminCancelBooking = (
    req,
    res,
    next
) => {
    const body = req.body;

    if (!isPlainObject(body)) {
        return sendValidationErrors(res, [
            createValidationError(
                "body",
                "Request body must be a JSON object"
            )
        ]);
    }

    const errors = [];

    validateAllowedFields(
        body,
        ["reason"],
        errors
    );

    validateRequiredText(
        body.reason,
        "reason",
        500,
        errors
    );

    if (errors.length > 0) {
        return sendValidationErrors(
            res,
            errors
        );
    }

    return next();
};

const validateBarberBookingStatus = (
    req,
    res,
    next
) => {
    const body = req.body;

    if (!isPlainObject(body)) {
        return sendValidationErrors(res, [
            createValidationError(
                "body",
                "Request body must be a JSON object"
            )
        ]);
    }

    const errors = [];

    validateAllowedFields(
        body,
        ["status"],
        errors
    );

    if (
        body.status !== BOOKING_STATUSES.IN_PROGRESS &&
        body.status !== BOOKING_STATUSES.COMPLETED
    ) {
        errors.push(
            createValidationError(
                "status",
                "Status must be IN_PROGRESS or COMPLETED"
            )
        );
    }

    if (errors.length > 0) {
        return sendValidationErrors(
            res,
            errors
        );
    }

    return next();
};

const validateBookingListQuery = (
    req,
    res,
    next,
    allowedFields
) => {
    const query = req.query || {};

    if (!isPlainObject(query)) {
        return sendValidationErrors(res, [
            createValidationError(
                "query",
                "Query parameters are invalid"
            )
        ]);
    }

    const errors = [];

    validateAllowedFields(
        query,
        allowedFields,
        errors
    );

    if (hasOwnField(query, "status")) {
        if (
            typeof query.status !== "string" ||
            !Object.values(BOOKING_STATUSES).includes(
                query.status
            )
        ) {
            errors.push(
                createValidationError(
                    "status",
                    "Invalid booking status"
                )
            );
        }
    }

    for (const field of [
        "customerId",
        "barberId",
        "branchId",
        "serviceId"
    ]) {
        if (
            hasOwnField(query, field) &&
            !isValidUUID(query[field])
        ) {
            errors.push(
                createValidationError(
                    field,
                    `A valid ${field} is required`
                )
            );
        }
    }

    for (const field of [
        "startFrom",
        "startTo"
    ]) {
        if (
            hasOwnField(query, field) &&
            !isValidDateTime(query[field])
        ) {
            errors.push(
                createValidationError(
                    field,
                    `${field} must be a valid ISO 8601 datetime with timezone`
                )
            );
        }
    }

    if (
        isValidDateTime(query.startFrom) &&
        isValidDateTime(query.startTo) &&
        Date.parse(query.startFrom) >=
            Date.parse(query.startTo)
    ) {
        errors.push(
            createValidationError(
                "startTo",
                "startTo must be later than startFrom"
            )
        );
    }

    if (errors.length > 0) {
        return sendValidationErrors(
            res,
            errors
        );
    }

    return next();
};

const validateMyBookingsQuery = (
    req,
    res,
    next
) => {
    return validateBookingListQuery(
        req,
        res,
        next,
        [
            "status",
            "startFrom",
            "startTo"
        ]
    );
};

const validateBarberBookingsQuery = (
    req,
    res,
    next
) => {
    return validateBookingListQuery(
        req,
        res,
        next,
        [
            "status",
            "startFrom",
            "startTo"
        ]
    );
};

const validateAdminBookingsQuery = (
    req,
    res,
    next
) => {
    return validateBookingListQuery(
        req,
        res,
        next,
        [
            "customerId",
            "barberId",
            "branchId",
            "serviceId",
            "status",
            "startFrom",
            "startTo"
        ]
    );
};

module.exports = {
    validateBookingId,
    validateCreateBooking,
    validateCustomerCancelBooking,
    validateAdminCancelBooking,
    validateBarberBookingStatus,
    validateMyBookingsQuery,
    validateBarberBookingsQuery,
    validateAdminBookingsQuery
};
