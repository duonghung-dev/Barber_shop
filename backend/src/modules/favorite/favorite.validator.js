
const { sendError } = require("../../utils/apiResponse");

const UUID_REGEX =
    /^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$/;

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

const isValidUUID = (value) => {
    return (
        typeof value === "string" &&
        UUID_REGEX.test(value)
    );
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

const validateCreateFavorite = (req, res, next) => {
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

        return sendValidationErrors(res, errors);
    }

    return next();
};

const validateFavoriteListQuery = (req, res, next) => {
    const query = req.query || {};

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

        return sendValidationErrors(res, errors);
    }

    return next();
};

module.exports = {
    validateBarberId,
    validateCreateFavorite,
    validateFavoriteListQuery
};
