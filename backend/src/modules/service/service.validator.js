
const { sendError } = require("../../utils/apiResponse");

const SERVICE_FIELDS = [
    "name",
    "description",
    "durationMinutes",
    "price",
    "imageUrl"
];

const SERVICE_STATUSES = [
    "ACTIVE",
    "INACTIVE"
];

const MAX_SERVICE_PRICE = 1000000000;
const MAX_SERVICE_DURATION = 480;

const UUID_REGEX =
    /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

const isValidText = (value) => {
    return typeof value === "string" && !value.includes("\0");
};

const isValidImageUrl = (value) => {
    if (!isValidText(value)) {
        return false;
    }

    const normalizedValue = value.trim();

    if (
        normalizedValue.length === 0 ||
        normalizedValue.length > 2048
    ) {
        return false;
    }

    try {
        const url = new URL(normalizedValue);

        return (
            ["http:", "https:"].includes(url.protocol) &&
            Boolean(url.hostname)
        );
    } catch (error) {
        return false;
    }
};

const sendValidationErrors = (res, errors) => {
    return sendError(res, {
        statusCode: 400,
        message: "Validation failed",
        errors
    });
};

const validateServicePayload = (
    req,
    res,
    next,
    isUpdate = false
) => {
    const body = req.body;

    if (
        !body ||
        typeof body !== "object" ||
        Array.isArray(body)
    ) {
        return sendValidationErrors(res, [
            {
                field: "body",
                message: "Request body must be a JSON object"
            }
        ]);
    }

    const errors = [];
    const fields = Object.keys(body);

    if (isUpdate && fields.length === 0) {
        errors.push({
            field: "body",
            message: "At least one field must be provided"
        });
    }

    for (const field of fields) {
        if (!SERVICE_FIELDS.includes(field)) {
            errors.push({
                field,
                message: "Field is not allowed"
            });
        }
    }

    if (!isUpdate || Object.hasOwn(body, "name")) {
        if (
            !isValidText(body.name) ||
            body.name.trim().length < 2 ||
            body.name.trim().length > 120
        ) {
            errors.push({
                field: "name",
                message: "Service name must contain 2 to 120 characters"
            });
        }
    }

    if (Object.hasOwn(body, "description")) {
        const description = body.description;

        if (
            description !== null &&
            (
                !isValidText(description) ||
                description.trim().length > 1000
            )
        ) {
            errors.push({
                field: "description",
                message: "Description must not exceed 1000 characters"
            });
        }
    }

    if (
        !isUpdate ||
        Object.hasOwn(body, "durationMinutes")
    ) {
        if (
            !Number.isInteger(body.durationMinutes) ||
            body.durationMinutes < 1 ||
            body.durationMinutes > MAX_SERVICE_DURATION
        ) {
            errors.push({
                field: "durationMinutes",
                message: "Duration must be an integer between 1 and 480 minutes"
            });
        }
    }

    if (!isUpdate || Object.hasOwn(body, "price")) {
        if (
            !Number.isSafeInteger(body.price) ||
            body.price < 0 ||
            body.price > MAX_SERVICE_PRICE
        ) {
            errors.push({
                field: "price",
                message: "Price must be an integer between 0 and 1000000000 VND"
            });
        }
    }

    if (Object.hasOwn(body, "imageUrl")) {
        const imageUrl = body.imageUrl;

        if (
            imageUrl !== null &&
            imageUrl !== "" &&
            !isValidImageUrl(imageUrl)
        ) {
            errors.push({
                field: "imageUrl",
                message: "Image URL must be a valid HTTP or HTTPS URL"
            });
        }
    }

    if (errors.length > 0) {
        return sendValidationErrors(res, errors);
    }

    return next();
};

const validateCreateService = (req, res, next) => {
    return validateServicePayload(
        req,
        res,
        next,
        false
    );
};

const validateUpdateService = (req, res, next) => {
    return validateServicePayload(
        req,
        res,
        next,
        true
    );
};

const validateServiceStatus = (req, res, next) => {
    const body = req.body;

    if (
        !body ||
        typeof body !== "object" ||
        Array.isArray(body)
    ) {
        return sendValidationErrors(res, [
            {
                field: "body",
                message: "Request body must be a JSON object"
            }
        ]);
    }

    const errors = [];

    if (!SERVICE_STATUSES.includes(body.status)) {
        errors.push({
            field: "status",
            message: "Status must be ACTIVE or INACTIVE"
        });
    }

    for (const field of Object.keys(body)) {
        if (field !== "status") {
            errors.push({
                field,
                message: "Field is not allowed"
            });
        }
    }

    if (errors.length > 0) {
        return sendValidationErrors(res, errors);
    }

    return next();
};

const validateServiceId = (req, res, next) => {
    const id = req.params.id;

    if (
        typeof id !== "string" ||
        !UUID_REGEX.test(id)
    ) {
        return sendValidationErrors(res, [
            {
                field: "id",
                message: "Invalid service ID format"
            }
        ]);
    }

    return next();
};

module.exports = {
    validateCreateService,
    validateUpdateService,
    validateServiceStatus,
    validateServiceId
};
