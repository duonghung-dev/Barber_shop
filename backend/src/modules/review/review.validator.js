
const { sendError } = require("../../utils/apiResponse");

const {
    REVIEW_STATUSES
} = require("./review.repository");

const UUID_REGEX =
    /^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$/;

const RATING_QUERY_REGEX = /^[1-5]$/;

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

const validateBarberId = (req, res, next) => {
    if (!isValidUUID(req.params.barberId)) {
        return sendValidationErrors(res, [
            createValidationError(
                "barberId",
                "A valid barber ID is required"
            )
        ]);
    }

    return next();
};

const validateReviewId = (req, res, next) => {
    if (!isValidUUID(req.params.reviewId)) {
        return sendValidationErrors(res, [
            createValidationError(
                "reviewId",
                "A valid review ID is required"
            )
        ]);
    }

    return next();
};

const validateCreateReview = (req, res, next) => {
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
            "bookingId",
            "rating",
            "comment"
        ],
        errors
    );

    if (!isValidUUID(body.bookingId)) {
        errors.push(
            createValidationError(
                "bookingId",
                "A valid booking ID is required"
            )
        );
    }

    if (
        !Number.isInteger(body.rating) ||
        body.rating < 1 ||
        body.rating > 5
    ) {
        errors.push(
            createValidationError(
                "rating",
                "Rating must be an integer from 1 to 5"
            )
        );
    }

    validateOptionalText(
        body.comment,
        "comment",
        1000,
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

const validateModerateReview = (req, res, next) => {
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
            "status",
            "reason"
        ],
        errors
    );

    if (
        body.status !== REVIEW_STATUSES.VISIBLE &&
        body.status !== REVIEW_STATUSES.HIDDEN
    ) {
        errors.push(
            createValidationError(
                "status",
                "Status must be VISIBLE or HIDDEN"
            )
        );
    }

    if (body.status === REVIEW_STATUSES.HIDDEN) {
        validateRequiredText(
            body.reason,
            "reason",
            500,
            errors
        );
    } else {
        validateOptionalText(
            body.reason,
            "reason",
            500,
            errors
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

const validateReviewListQuery = (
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
            !Object.values(REVIEW_STATUSES).includes(
                query.status
            )
        ) {
            errors.push(
                createValidationError(
                    "status",
                    "Invalid review status"
                )
            );
        }
    }

    if (hasOwnField(query, "rating")) {
        if (
            typeof query.rating !== "string" ||
            !RATING_QUERY_REGEX.test(query.rating)
        ) {
            errors.push(
                createValidationError(
                    "rating",
                    "Rating filter must be an integer from 1 to 5"
                )
            );
        }
    }

    for (const field of [
        "bookingId",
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

    if (errors.length > 0) {
        return sendValidationErrors(
            res,
            errors
        );
    }

    return next();
};

const validatePublicReviewsQuery = (
    req,
    res,
    next
) => {
    return validateReviewListQuery(
        req,
        res,
        next,
        [
            "rating"
        ]
    );
};

const validateMyReviewsQuery = (
    req,
    res,
    next
) => {
    return validateReviewListQuery(
        req,
        res,
        next,
        [
            "status",
            "rating"
        ]
    );
};

const validateBarberReviewsQuery = (
    req,
    res,
    next
) => {
    return validateReviewListQuery(
        req,
        res,
        next,
        [
            "status",
            "rating"
        ]
    );
};

const validateAdminReviewsQuery = (
    req,
    res,
    next
) => {
    return validateReviewListQuery(
        req,
        res,
        next,
        [
            "bookingId",
            "customerId",
            "barberId",
            "branchId",
            "serviceId",
            "status",
            "rating"
        ]
    );
};

module.exports = {
    validateBarberId,
    validateReviewId,
    validateCreateReview,
    validateModerateReview,
    validatePublicReviewsQuery,
    validateMyReviewsQuery,
    validateBarberReviewsQuery,
    validateAdminReviewsQuery
};
