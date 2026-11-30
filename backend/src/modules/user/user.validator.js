
const EMAIL_FREE_PROFILE_FIELDS = [
    "fullName",
    "phoneNumber",
    "birthDate",
    "address"
];

const USER_STATUSES = ["ACTIVE", "INACTIVE"];

const PHONE_REGEX = /^(?:0|\+84)[35789]\d{8}$/;

const DATE_REGEX = /^\d{4}-\d{2}-\d{2}$/;

const UUID_REGEX =
    /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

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

const isValidText = (value) => {
    return (
        typeof value === "string" &&
        !value.includes("\0")
    );
};

const assertAllowedFields = (data, allowedFields) => {
    const invalidFields = Object.keys(data).filter(
        (field) => !allowedFields.includes(field)
    );

    if (invalidFields.length > 0) {
        throw createHttpError(
            400,
            `Unexpected fields: ${invalidFields.join(", ")}`
        );
    }
};

const isValidDate = (value) => {
    if (
        typeof value !== "string" ||
        !DATE_REGEX.test(value) ||
        value.startsWith("0000-")
    ) {
        return false;
    }

    const date = new Date(`${value}T00:00:00.000Z`);

    return (
        Number.isFinite(date.getTime()) &&
        date.toISOString().slice(0, 10) === value
    );
};

const validate = (handler) => {
    return (req, res, next) => {
        try {
            handler(req);

            return next();
        } catch (error) {
            return next(error);
        }
    };
};

const getRequestBody = (req, allowedFields) => {
    const body = req.body;

    if (!isObject(body)) {
        throw createHttpError(
            400,
            "Invalid request body"
        );
    }

    assertAllowedFields(body, allowedFields);

    return body;
};

const validateUpdateProfile = validate((req) => {
    const body = getRequestBody(
        req,
        EMAIL_FREE_PROFILE_FIELDS
    );

    if (Object.keys(body).length === 0) {
        throw createHttpError(
            400,
            "At least one profile field is required"
        );
    }

    const validatedBody = {};

    if (Object.hasOwn(body, "fullName")) {
        if (!isValidText(body.fullName)) {
            throw createHttpError(
                400,
                "Invalid full name"
            );
        }

        const fullName = body.fullName.trim();

        if (
            fullName.length < 2 ||
            fullName.length > 100
        ) {
            throw createHttpError(
                400,
                "Full name must contain between 2 and 100 characters"
            );
        }

        validatedBody.fullName = fullName;
    }

    if (Object.hasOwn(body, "phoneNumber")) {
        const phoneNumber = body.phoneNumber;

        if (
            phoneNumber === null ||
            phoneNumber === ""
        ) {
            validatedBody.phoneNumber = null;
        } else {
            if (!isValidText(phoneNumber)) {
                throw createHttpError(
                    400,
                    "Invalid phone number"
                );
            }

            const normalizedPhone = phoneNumber.trim();

            if (
                normalizedPhone !== "" &&
                !PHONE_REGEX.test(normalizedPhone)
            ) {
                throw createHttpError(
                    400,
                    "Invalid Vietnamese mobile phone number"
                );
            }

            validatedBody.phoneNumber =
                normalizedPhone || null;
        }
    }

    if (Object.hasOwn(body, "birthDate")) {
        const birthDate = body.birthDate;

        if (
            birthDate === null ||
            birthDate === ""
        ) {
            validatedBody.birthDate = null;
        } else {
            if (!isValidDate(birthDate)) {
                throw createHttpError(
                    400,
                    "Birth date must use YYYY-MM-DD format"
                );
            }

            const today = new Date(
                Date.now() + 7 * 60 * 60 * 1000
            ).toISOString().slice(0, 10);

            if (birthDate > today) {
                throw createHttpError(
                    400,
                    "Birth date cannot be in the future"
                );
            }

            validatedBody.birthDate = birthDate;
        }
    }

    if (Object.hasOwn(body, "address")) {
        const address = body.address;

        if (address === null || address === "") {
            validatedBody.address = null;
        } else {
            if (!isValidText(address)) {
                throw createHttpError(
                    400,
                    "Invalid address"
                );
            }

            const normalizedAddress = address.trim();

            if (normalizedAddress.length > 255) {
                throw createHttpError(
                    400,
                    "Address cannot exceed 255 characters"
                );
            }

            validatedBody.address =
                normalizedAddress || null;
        }
    }

    req.validatedBody = validatedBody;
});

const validateChangePassword = validate((req) => {
    const body = getRequestBody(req, [
        "currentPassword",
        "newPassword"
    ]);

    const {
        currentPassword,
        newPassword
    } = body;

    if (
        typeof currentPassword !== "string" ||
        currentPassword.length === 0
    ) {
        throw createHttpError(
            400,
            "Current password is required"
        );
    }

    if (
        typeof newPassword !== "string" ||
        newPassword.length < 8 ||
        newPassword.length > 128
    ) {
        throw createHttpError(
            400,
            "New password must contain between 8 and 128 characters"
        );
    }

    if (currentPassword === newPassword) {
        throw createHttpError(
            400,
            "New password must be different from current password"
        );
    }

    req.validatedBody = {
        currentPassword,
        newPassword
    };
});

const validateGetCustomers = validate((req) => {
    const query = req.query ?? {};

    if (!isObject(query)) {
        throw createHttpError(
            400,
            "Invalid query parameters"
        );
    }

    assertAllowedFields(query, [
        "search",
        "status",
        "page",
        "limit"
    ]);

    let search = "";
    let status = null;
    let page = 1;
    let limit = 20;

    if (query.search !== undefined) {
        if (!isValidText(query.search)) {
            throw createHttpError(
                400,
                "Invalid search keyword"
            );
        }

        search = query.search.trim();

        if (search.length > 100) {
            throw createHttpError(
                400,
                "Search keyword cannot exceed 100 characters"
            );
        }
    }

    if (query.status !== undefined) {
        if (typeof query.status !== "string") {
            throw createHttpError(
                400,
                "Invalid status filter"
            );
        }

        status =
            query.status.trim().toUpperCase() || null;

        if (
            status !== null &&
            !USER_STATUSES.includes(status)
        ) {
            throw createHttpError(
                400,
                "Status must be ACTIVE or INACTIVE"
            );
        }
    }

    if (query.page !== undefined) {
        if (
            typeof query.page !== "string" ||
            !/^[1-9]\d*$/.test(query.page)
        ) {
            throw createHttpError(
                400,
                "Invalid page number"
            );
        }

        page = Number(query.page);

        if (!Number.isSafeInteger(page)) {
            throw createHttpError(
                400,
                "Invalid page number"
            );
        }
    }

    if (query.limit !== undefined) {
        if (
            typeof query.limit !== "string" ||
            !/^[1-9]\d*$/.test(query.limit)
        ) {
            throw createHttpError(
                400,
                "Invalid page limit"
            );
        }

        limit = Number(query.limit);

        if (
            !Number.isSafeInteger(limit) ||
            limit > 100
        ) {
            throw createHttpError(
                400,
                "Page limit must be between 1 and 100"
            );
        }
    }

    if (!Number.isSafeInteger((page - 1) * limit)) {
        throw createHttpError(
            400,
            "Invalid page number"
        );
    }

    req.validatedQuery = {
        search,
        status,
        page,
        limit
    };
});

const validateCustomerId = validate((req) => {
    const customerId = req.params.customerId;

    if (
        typeof customerId !== "string" ||
        !UUID_REGEX.test(customerId)
    ) {
        throw createHttpError(
            400,
            "Invalid customer ID"
        );
    }

    req.validatedParams = {
        customerId: customerId.toLowerCase()
    };
});

const validateUpdateCustomerStatus = validate((req) => {
    const body = getRequestBody(req, ["status"]);

    if (typeof body.status !== "string") {
        throw createHttpError(
            400,
            "Customer status is required"
        );
    }

    const status = body.status.trim().toUpperCase();

    if (!USER_STATUSES.includes(status)) {
        throw createHttpError(
            400,
            "Status must be ACTIVE or INACTIVE"
        );
    }

    req.validatedBody = {
        status
    };
});

module.exports = {
    validateUpdateProfile,
    validateChangePassword,
    validateGetCustomers,
    validateCustomerId,
    validateUpdateCustomerStatus
};
