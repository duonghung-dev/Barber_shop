
const { sendError } = require("../../utils/apiResponse");

const BARBER_FIELDS = [
    "branchId",
    "name",
    "bio",
    "experienceYears",
    "imageUrl"
];

const BARBER_STATUSES = [
    "ACTIVE",
    "INACTIVE"
];

const UUID_REGEX =
    /^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$/;

const MAX_EXPERIENCE_YEARS = 60;
const MAX_BARBER_SERVICES = 50;

const isValidUuid = (value) => {
    return (
        typeof value === "string" &&
        UUID_REGEX.test(value)
    );
};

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

const validateBarberPayload = (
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
        if (!BARBER_FIELDS.includes(field)) {
            errors.push({
                field,
                message: "Field is not allowed"
            });
        }
    }

    if (
        !isUpdate ||
        Object.hasOwn(body, "branchId")
    ) {
        if (!isValidUuid(body.branchId)) {
            errors.push({
                field: "branchId",
                message: "Branch ID must be a valid UUID"
            });
        }
    }

    if (
        !isUpdate ||
        Object.hasOwn(body, "name")
    ) {
        if (
            !isValidText(body.name) ||
            body.name.trim().length < 2 ||
            body.name.trim().length > 100
        ) {
            errors.push({
                field: "name",
                message: "Barber name must contain 2 to 100 characters"
            });
        }
    }

    if (Object.hasOwn(body, "bio")) {
        const bio = body.bio;

        if (
            bio !== null &&
            (
                !isValidText(bio) ||
                bio.trim().length > 1000
            )
        ) {
            errors.push({
                field: "bio",
                message: "Bio must not exceed 1000 characters"
            });
        }
    }

    if (Object.hasOwn(body, "experienceYears")) {
        if (
            !Number.isInteger(body.experienceYears) ||
            body.experienceYears < 0 ||
            body.experienceYears > MAX_EXPERIENCE_YEARS
        ) {
            errors.push({
                field: "experienceYears",
                message: "Experience years must be an integer between 0 and 60"
            });
        }
    }

    if (Object.hasOwn(body, "imageUrl")) {
        const imageUrl = body.imageUrl;

        if (
            imageUrl !== null &&
            (
                !isValidText(imageUrl) ||
                (
                    imageUrl.trim() !== "" &&
                    !isValidImageUrl(imageUrl)
                )
            )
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

const validateCreateBarber = (req, res, next) => {
    return validateBarberPayload(
        req,
        res,
        next,
        false
    );
};

const validateUpdateBarber = (req, res, next) => {
    return validateBarberPayload(
        req,
        res,
        next,
        true
    );
};

const validateBarberStatus = (req, res, next) => {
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

    if (!BARBER_STATUSES.includes(body.status)) {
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

const validateBarberServices = (req, res, next) => {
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
        if (field !== "serviceIds") {
            errors.push({
                field,
                message: "Field is not allowed"
            });
        }
    }

    if (!Array.isArray(body.serviceIds)) {
        errors.push({
            field: "serviceIds",
            message: "Service IDs must be an array"
        });

        return sendValidationErrors(res, errors);
    }

    if (body.serviceIds.length > MAX_BARBER_SERVICES) {
        errors.push({
            field: "serviceIds",
            message: "A barber cannot have more than 50 assigned services"
        });
    }

    const uniqueServiceIds = new Set();

    for (let index = 0; index < body.serviceIds.length; index++) {
        const serviceId = body.serviceIds[index];

        if (!isValidUuid(serviceId)) {
            errors.push({
                field: `serviceIds[${index}]`,
                message: "Service ID must be a valid UUID"
            });

            continue;
        }

        const normalizedId = serviceId.toLowerCase();

        if (uniqueServiceIds.has(normalizedId)) {
            errors.push({
                field: `serviceIds[${index}]`,
                message: "Duplicate service ID is not allowed"
            });
        } else {
            uniqueServiceIds.add(normalizedId);
        }
    }

    if (errors.length > 0) {
        return sendValidationErrors(res, errors);
    }

    return next();
};

const validateBarberId = (req, res, next) => {
    const id = req.params.id;

    if (!isValidUuid(id)) {
        return sendValidationErrors(res, [
            {
                field: "id",
                message: "Invalid barber ID format"
            }
        ]);
    }

    return next();
};

module.exports = {
    validateCreateBarber,
    validateUpdateBarber,
    validateBarberStatus,
    validateBarberServices,
    validateBarberId
};
