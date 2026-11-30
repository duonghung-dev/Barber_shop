
const { sendError } = require("../../utils/apiResponse");

const {
    RESCHEDULE_STATUSES
} = require("./reschedule.repository");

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

const validateBookingId = (req, res, next) => {
    if (!isValidUUID(req.params.bookingId)) {
        return sendValidationErrors(res, [
            createValidationError(
                "bookingId",
                "A valid booking ID is required"
            )
        ]);
    }

    return next();
};

const validateRescheduleRequestId = (
    req,
    res,
    next
) => {
    if (!isValidUUID(req.params.requestId)) {
        return sendValidationErrors(res, [
            createValidationError(
                "requestId",
                "A valid reschedule request ID is required"
            )
        ]);
    }

    return next();
};

const validateCreateRescheduleRequest = (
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
        [
            "proposedStartAt",
            "reason"
        ],
        errors
    );

    if (!isValidDateTime(body.proposedStartAt)) {
        errors.push(
            createValidationError(
                "proposedStartAt",
                "Proposed start time must be a valid ISO 8601 datetime with timezone"
            )
        );
    }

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

    return next();
};

const validateRescheduleDecision = (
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
        ["decision"],
        errors
    );

    if (
        body.decision !== RESCHEDULE_STATUSES.ACCEPTED &&
        body.decision !== RESCHEDULE_STATUSES.REJECTED
    ) {
        errors.push(
            createValidationError(
                "decision",
                "Decision must be ACCEPTED or REJECTED"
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

const validateRescheduleListQuery = (
    req,
    res,
    next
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
        ["status"],
        errors
    );

    if (hasOwnField(query, "status")) {
        if (
            typeof query.status !== "string" ||
            !Object.values(RESCHEDULE_STATUSES).includes(
                query.status
            )
        ) {
            errors.push(
                createValidationError(
                    "status",
                    "Invalid reschedule request status"
                )
            );
        }
    }

    if (errors.length > 0) {
        return sendValidationErrors(
            res,
            errors
        );
    }

    return next();
};

module.exports = {
    validateBookingId,
    validateRescheduleRequestId,
    validateCreateRescheduleRequest,
    validateRescheduleDecision,
    validateRescheduleListQuery
};
