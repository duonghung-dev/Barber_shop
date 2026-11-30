
const { sendError } = require("../../utils/apiResponse");

const EMAIL_REGEX = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

const sendValidationErrors = (res, errors) => {
    return sendError(res, {
        statusCode: 400,
        message: "Validation failed",
        errors
    });
};

const validateCreateBarberAccount = (req, res, next) => {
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

    for (const field of Object.keys(body)) {
        if (field !== "email") {
            errors.push({
                field,
                message: "Field is not allowed"
            });
        }
    }

    if (
        typeof body.email !== "string" ||
        body.email.trim().length === 0 ||
        body.email.trim().length > 255 ||
        body.email.trim().toLowerCase().length > 255 ||
        body.email.includes("\0") ||
        !EMAIL_REGEX.test(body.email.trim())
    ) {
        errors.push({
            field: "email",
            message: "A valid email address is required"
        });
    }

    if (errors.length > 0) {
        return sendValidationErrors(res, errors);
    }

    return next();
};

module.exports = {
    validateCreateBarberAccount
};
