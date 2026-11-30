
const { sendError } = require("../../utils/apiResponse");

const UUID_REGEX =
    /^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$/;

const DATE_REGEX = /^\d{4}-\d{2}-\d{2}$/;

const ALLOWED_CREATE_FIELDS = [
    "name",
    "description",
    "promotionType",
    "discountPercent",
    "startDate",
    "endDate"
];

const ALLOWED_UPDATE_FIELDS = [
    "name",
    "description",
    "discountPercent",
    "startDate",
    "endDate"
];

const ALLOWED_PREVIEW_FIELDS = [
    "serviceId",
    "appointmentDate"
];

const isPlainObject = (value) => {
    return (
        value !== null &&
        typeof value === "object" &&
        !Array.isArray(value)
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

const hasOwnField = (object, field) => {
    return Object.prototype.hasOwnProperty.call(
        object,
        field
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

const validateName = (
    name,
    errors,
    required = true
) => {
    if (!required && name === undefined) {
        return;
    }

    if (
        typeof name !== "string" ||
        name.includes("\0") ||
        name.trim().length < 2 ||
        name.trim().length > 100
    ) {
        errors.push(
            createValidationError(
                "name",
                "Name must contain between 2 and 100 characters"
            )
        );
    }
};

const validateDescription = (
    description,
    errors
) => {
    if (
        description === undefined ||
        description === null
    ) {
        return;
    }

    if (
        typeof description !== "string" ||
        description.includes("\0") ||
        description.trim().length > 1000
    ) {
        errors.push(
            createValidationError(
                "description",
                "Description must be a string with at most 1000 characters"
            )
        );
    }
};

const validateDiscountPercent = (
    discountPercent,
    errors
) => {
    if (
        !Number.isInteger(discountPercent) ||
        discountPercent < 1 ||
        discountPercent > 100
    ) {
        errors.push(
            createValidationError(
                "discountPercent",
                "Discount percent must be an integer from 1 to 100"
            )
        );
    }
};

const validatePromotionDates = (
    body,
    errors,
    requireBoth = false
) => {
    const hasStartDate = hasOwnField(
        body,
        "startDate"
    );

    const hasEndDate = hasOwnField(
        body,
        "endDate"
    );

    if (requireBoth || hasStartDate) {
        if (!isValidDate(body.startDate)) {
            errors.push(
                createValidationError(
                    "startDate",
                    "Start date must be a valid date in YYYY-MM-DD format"
                )
            );
        }
    }

    if (requireBoth || hasEndDate) {
        if (!isValidDate(body.endDate)) {
            errors.push(
                createValidationError(
                    "endDate",
                    "End date must be a valid date in YYYY-MM-DD format"
                )
            );
        }
    }

    if (
        hasStartDate &&
        hasEndDate &&
        isValidDate(body.startDate) &&
        isValidDate(body.endDate) &&
        body.startDate > body.endDate
    ) {
        errors.push(
            createValidationError(
                "endDate",
                "End date must not be earlier than start date"
            )
        );
    }
};

const validatePromotionId = (req, res, next) => {
    const promotionId = req.params.id;

    if (
        typeof promotionId !== "string" ||
        !UUID_REGEX.test(promotionId)
    ) {
        return sendValidationErrors(res, [
            createValidationError(
                "id",
                "A valid promotion ID is required"
            )
        ]);
    }

    return next();
};

const validateCreatePromotion = (req, res, next) => {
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
        ALLOWED_CREATE_FIELDS,
        errors
    );

    validateName(
        body.name,
        errors
    );

    validateDescription(
        body.description,
        errors
    );

    if (body.promotionType !== "SEASONAL") {
        errors.push(
            createValidationError(
                "promotionType",
                "Only SEASONAL promotions can be created manually"
            )
        );
    }

    validateDiscountPercent(
        body.discountPercent,
        errors
    );

    validatePromotionDates(
        body,
        errors,
        true
    );

    if (errors.length > 0) {
        return sendValidationErrors(
            res,
            errors
        );
    }

    return next();
};

const validateUpdatePromotion = (req, res, next) => {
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
        ALLOWED_UPDATE_FIELDS,
        errors
    );

    if (Object.keys(body).length === 0) {
        errors.push(
            createValidationError(
                "body",
                "At least one field is required"
            )
        );
    }

    if (hasOwnField(body, "name")) {
        validateName(
            body.name,
            errors
        );
    }

    if (hasOwnField(body, "description")) {
        validateDescription(
            body.description,
            errors
        );
    }

    if (hasOwnField(body, "discountPercent")) {
        validateDiscountPercent(
            body.discountPercent,
            errors
        );
    }

    validatePromotionDates(
        body,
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

const validatePromotionStatus = (req, res, next) => {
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
        body.status !== "ACTIVE" &&
        body.status !== "INACTIVE"
    ) {
        errors.push(
            createValidationError(
                "status",
                "Status must be ACTIVE or INACTIVE"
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

const validatePromotionPreview = (req, res, next) => {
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
        ALLOWED_PREVIEW_FIELDS,
        errors
    );

    if (
        typeof body.serviceId !== "string" ||
        !UUID_REGEX.test(body.serviceId)
    ) {
        errors.push(
            createValidationError(
                "serviceId",
                "A valid service ID is required"
            )
        );
    }

    if (!isValidDate(body.appointmentDate)) {
        errors.push(
            createValidationError(
                "appointmentDate",
                "Appointment date must be a valid date in YYYY-MM-DD format"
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

module.exports = {
    validatePromotionId,
    validateCreatePromotion,
    validateUpdatePromotion,
    validatePromotionStatus,
    validatePromotionPreview
};
