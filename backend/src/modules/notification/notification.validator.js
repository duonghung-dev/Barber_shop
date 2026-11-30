
const { sendError } = require("../../utils/apiResponse");

const {
    NOTIFICATION_STATUSES
} = require("./notification.repository");

const UUID_REGEX =
    /^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$/;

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

const isValidUUID = (value) => {
    return (
        typeof value === "string" &&
        UUID_REGEX.test(value)
    );
};

const validateNotificationId = (req, res, next) => {
    if (!isValidUUID(req.params.notificationId)) {
        return sendValidationErrors(res, [
            createValidationError(
                "notificationId",
                "A valid notification ID is required"
            )
        ]);
    }

    return next();
};

const validateNotificationListQuery = (req, res, next) => {
    const query = req.query ?? {};

    if (!isPlainObject(query)) {
        return sendValidationErrors(res, [
            createValidationError(
                "query",
                "Query parameters are invalid"
            )
        ]);
    }

    const errors = [];

    const allowedFields = [
        "status"
    ];

    for (const field of Object.keys(query)) {
        if (!allowedFields.includes(field)) {
            errors.push(
                createValidationError(
                    field,
                    "Query parameter is not allowed"
                )
            );
        }
    }

    if (hasOwnField(query, "status")) {
        if (
            typeof query.status !== "string" ||
            !Object.values(NOTIFICATION_STATUSES).includes(
                query.status
            )
        ) {
            errors.push(
                createValidationError(
                    "status",
                    "Status must be UNREAD or READ"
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

const validateEmptyQuery = (req, res, next) => {
    const query = req.query ?? {};

    if (!isPlainObject(query)) {
        return sendValidationErrors(res, [
            createValidationError(
                "query",
                "Query parameters are invalid"
            )
        ]);
    }

    const fields = Object.keys(query);

    if (fields.length > 0) {
        const errors = fields.map((field) => {
            return createValidationError(
                field,
                "Query parameter is not allowed"
            );
        });

        return sendValidationErrors(
            res,
            errors
        );
    }

    return next();
};

const validateEmptyBody = (req, res, next) => {
    const body = req.body;

    if (body === undefined) {
        return next();
    }

    if (!isPlainObject(body)) {
        return sendValidationErrors(res, [
            createValidationError(
                "body",
                "Request body must be a JSON object"
            )
        ]);
    }

    const fields = Object.keys(body);

    if (fields.length > 0) {
        const errors = fields.map((field) => {
            return createValidationError(
                field,
                "Field is not allowed"
            );
        });

        return sendValidationErrors(
            res,
            errors
        );
    }

    return next();
};

module.exports = {
    validateNotificationId,
    validateNotificationListQuery,
    validateEmptyQuery,
    validateEmptyBody
};
