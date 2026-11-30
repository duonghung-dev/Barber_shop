
const ALLOWED_FIELDS = [
    "salonName",
    "description",
    "logoUrl",
    "websiteUrl",
    "hotline",
    "supportEmail",
    "facebookUrl",
    "instagramUrl",
    "bookingPolicy",
    "cancellationPolicy"
];

const URL_FIELDS = [
    "logoUrl",
    "websiteUrl",
    "facebookUrl",
    "instagramUrl"
];

const TEXT_LIMITS = {
    description: 2000,
    bookingPolicy: 5000,
    cancellationPolicy: 5000
};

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

const assertAllowedFields = (data) => {
    const invalidFields = Object.keys(data).filter(
        (field) => !ALLOWED_FIELDS.includes(field)
    );

    if (invalidFields.length > 0) {
        throw createHttpError(
            400,
            `Unexpected setting fields: ${invalidFields.join(", ")}`
        );
    }
};

const validateSalonName = (value) => {
    if (typeof value !== "string" || value.includes("\0")) {
        throw createHttpError(
            400,
            "Salon name must be a string"
        );
    }

    const salonName = value.trim();

    if (
        salonName.length < 2 ||
        salonName.length > 100
    ) {
        throw createHttpError(
            400,
            "Salon name must contain between 2 and 100 characters"
        );
    }

    return salonName;
};

const validateOptionalText = (value, field, maxLength) => {
    if (value === null) {
        return null;
    }

    if (typeof value !== "string" || value.includes("\0")) {
        throw createHttpError(
            400,
            `Invalid ${field}`
        );
    }

    const normalizedValue = value.trim();

    if (normalizedValue === "") {
        return null;
    }

    if (normalizedValue.length > maxLength) {
        throw createHttpError(
            400,
            `${field} cannot exceed ${maxLength} characters`
        );
    }

    return normalizedValue;
};

const validateUrl = (value, field) => {
    const normalizedValue = validateOptionalText(
        value,
        field,
        2048
    );

    if (normalizedValue === null) {
        return null;
    }

    if (/\s/.test(normalizedValue)) {
        throw createHttpError(
            400,
            `Invalid ${field} URL`
        );
    }

    let parsedUrl;

    try {
        parsedUrl = new URL(normalizedValue);
    } catch (error) {
        throw createHttpError(
            400,
            `Invalid ${field} URL`
        );
    }

    if (
        !["http:", "https:"].includes(parsedUrl.protocol) ||
        !parsedUrl.hostname ||
        parsedUrl.username ||
        parsedUrl.password
    ) {
        throw createHttpError(
            400,
            `${field} must be a valid HTTP or HTTPS URL`
        );
    }

    return normalizedValue;
};

const validateHotline = (value) => {
    const hotline = validateOptionalText(
        value,
        "hotline",
        20
    );

    if (hotline === null) {
        return null;
    }

    if (!/^\+?[0-9][0-9\s().-]*$/.test(hotline)) {
        throw createHttpError(
            400,
            "Invalid hotline format"
        );
    }

    const digits = hotline.replace(/\D/g, "");

    if (
        digits.length < 8 ||
        digits.length > 15
    ) {
        throw createHttpError(
            400,
            "Hotline must contain between 8 and 15 digits"
        );
    }

    return hotline;
};

const validateSupportEmail = (value) => {
    const email = validateOptionalText(
        value,
        "supportEmail",
        254
    );

    if (email === null) {
        return null;
    }

    const normalizedEmail = email.toLowerCase();

    if (
        !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(normalizedEmail)
    ) {
        throw createHttpError(
            400,
            "Invalid support email format"
        );
    }

    return normalizedEmail;
};

const validateUpdateSettings = (req, res, next) => {
    try {
        const body = req.body;

        if (!isObject(body)) {
            throw createHttpError(
                400,
                "Invalid request body"
            );
        }

        assertAllowedFields(body);

        if (Object.keys(body).length === 0) {
            throw createHttpError(
                400,
                "At least one setting field is required"
            );
        }

        const validatedBody = {};

        for (const field of Object.keys(body)) {
            const value = body[field];

            if (field === "salonName") {
                validatedBody[field] = validateSalonName(
                    value
                );
            } else if (field === "hotline") {
                validatedBody[field] = validateHotline(
                    value
                );
            } else if (field === "supportEmail") {
                validatedBody[field] = validateSupportEmail(
                    value
                );
            } else if (URL_FIELDS.includes(field)) {
                validatedBody[field] = validateUrl(
                    value,
                    field
                );
            } else if (
                Object.hasOwn(TEXT_LIMITS, field)
            ) {
                validatedBody[field] = validateOptionalText(
                    value,
                    field,
                    TEXT_LIMITS[field]
                );
            }
        }

        req.validatedBody = validatedBody;

        return next();
    } catch (error) {
        return next(error);
    }
};

module.exports = {
    validateUpdateSettings
};
