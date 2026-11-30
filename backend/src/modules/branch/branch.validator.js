
const { sendError } = require("../../utils/apiResponse");

const BRANCH_FIELDS = [
    "name",
    "address",
    "phoneNumber",
    "openingTime",
    "closingTime",
    "imageUrl",
    "description"
];

const TIME_REGEX = /^(?:[01]\d|2[0-3]):[0-5]\d$/;
const PHONE_REGEX = /^(?:0\d{9,10}|\+84\d{9,10})$/;

const UUID_REGEX =
    /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

const isValidText = (value) => {
    return typeof value === "string" && !value.includes("\0");
};

const isValidTime = (value) => {
    return isValidText(value) && TIME_REGEX.test(value);
};

const isValidImageUrl = (value) => {
    if (!isValidText(value)) {
        return false;
    }

    try {
        const url = new URL(value);

        return (
            (url.protocol === "http:" || url.protocol === "https:") &&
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

const validateBranchPayload = (req, res, next, isUpdate = false) => {
    const body = req.body;

    if (!body || typeof body !== "object" || Array.isArray(body)) {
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
        if (!BRANCH_FIELDS.includes(field)) {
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
                message: "Branch name must contain 2 to 120 characters"
            });
        }
    }

    if (!isUpdate || Object.hasOwn(body, "address")) {
        if (
            !isValidText(body.address) ||
            body.address.trim().length < 5 ||
            body.address.trim().length > 500
        ) {
            errors.push({
                field: "address",
                message: "Address must contain 5 to 500 characters"
            });
        }
    }

    if (Object.hasOwn(body, "phoneNumber")) {
        const phoneNumber = body.phoneNumber;

        if (
            phoneNumber !== null &&
            phoneNumber !== "" &&
            (
                !isValidText(phoneNumber) ||
                !PHONE_REGEX.test(phoneNumber.trim())
            )
        ) {
            errors.push({
                field: "phoneNumber",
                message: "Invalid Vietnamese phone number"
            });
        }
    }

    if (!isUpdate || Object.hasOwn(body, "openingTime")) {
        if (!isValidTime(body.openingTime)) {
            errors.push({
                field: "openingTime",
                message: "Opening time must use HH:mm format"
            });
        }
    }

    if (!isUpdate || Object.hasOwn(body, "closingTime")) {
        if (!isValidTime(body.closingTime)) {
            errors.push({
                field: "closingTime",
                message: "Closing time must use HH:mm format"
            });
        }
    }

    if (
        isValidTime(body.openingTime) &&
        isValidTime(body.closingTime) &&
        body.openingTime >= body.closingTime
    ) {
        errors.push({
            field: "closingTime",
            message: "Closing time must be later than opening time"
        });
    }

    if (Object.hasOwn(body, "imageUrl")) {
        const imageUrl = body.imageUrl;

        if (
            imageUrl !== null &&
            imageUrl !== "" &&
            (
                !isValidText(imageUrl) ||
                imageUrl.length > 2048 ||
                !isValidImageUrl(imageUrl)
            )
        ) {
            errors.push({
                field: "imageUrl",
                message: "Image URL must be a valid HTTP or HTTPS URL"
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

    if (errors.length > 0) {
        return sendValidationErrors(res, errors);
    }

    return next();
};

const validateCreateBranch = (req, res, next) => {
    return validateBranchPayload(req, res, next, false);
};

const validateUpdateBranch = (req, res, next) => {
    return validateBranchPayload(req, res, next, true);
};

const validateBranchStatus = (req, res, next) => {
    const body = req.body;

    if (!body || typeof body !== "object" || Array.isArray(body)) {
        return sendValidationErrors(res, [
            {
                field: "body",
                message: "Request body must be a JSON object"
            }
        ]);
    }

    const errors = [];

    if (!["ACTIVE", "INACTIVE"].includes(body.status)) {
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

const validateBranchId = (req, res, next) => {
    const id = req.params.id;

    if (typeof id !== "string" || !UUID_REGEX.test(id)) {
        return sendValidationErrors(res, [
            {
                field: "id",
                message: "Invalid branch ID format"
            }
        ]);
    }

    return next();
};

module.exports = {
    validateCreateBranch,
    validateUpdateBranch,
    validateBranchStatus,
    validateBranchId
};
