
const { sendError } = require("../../utils/apiResponse");

const EMAIL_REGEX = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const PHONE_REGEX = /^(?:0|\+84)[35789]\d{8}$/;
const DATE_REGEX = /^\d{4}-\d{2}-\d{2}$/;
const OTP_REGEX = /^[0-9]{6}$/;
const TOKEN_REGEX = /^[0-9a-f]{64}$/;

const isValidBody = (body) => {
    return (
        body !== null &&
        typeof body === "object" &&
        !Array.isArray(body)
    );
};

const isOptionalEmpty = (value) => {
    return (
        value === undefined ||
        value === null ||
        value === ""
    );
};

const isValidEmail = (value) => {
    if (typeof value !== "string") {
        return false;
    }

    const email = value.trim();

    return (
        email.length <= 255 &&
        email.toLowerCase().length <= 255 &&
        !email.includes("\0") &&
        EMAIL_REGEX.test(email)
    );
};

const isValidPassword = (value) => {
    return (
        typeof value === "string" &&
        value.length >= 8 &&
        value.length <= 128
    );
};

const isValidToken = (value) => {
    return (
        typeof value === "string" &&
        TOKEN_REGEX.test(value)
    );
};

const isValidBirthDate = (value) => {
    if (
        typeof value !== "string" ||
        !DATE_REGEX.test(value) ||
        value.startsWith("0000-")
    ) {
        return false;
    }

    const date = new Date(`${value}T00:00:00Z`);

    const today = new Date(
        Date.now() + 7 * 60 * 60 * 1000
    ).toISOString().slice(0, 10);

    return (
        !Number.isNaN(date.getTime()) &&
        date.toISOString().slice(0, 10) === value &&
        value <= today
    );
};

const sendValidationErrors = (res, errors) => {
    return sendError(res, {
        statusCode: 400,
        message: "Validation failed",
        errors
    });
};

const validate = (validationFunction) => {
    return (req, res, next) => {
        if (!isValidBody(req.body)) {
            return sendValidationErrors(res, [
                {
                    field: "body",
                    message: "Request body must be a JSON object"
                }
            ]);
        }

        const errors = validationFunction(req.body);

        if (errors.length > 0) {
            return sendValidationErrors(res, errors);
        }

        return next();
    };
};

const validateRegister = validate((body) => {
    const errors = [];

    if (
        typeof body.fullName !== "string" ||
        body.fullName.trim().length < 2 ||
        body.fullName.trim().length > 100 ||
        body.fullName.includes("\0")
    ) {
        errors.push({
            field: "fullName",
            message: "Full name must contain 2 to 100 characters"
        });
    }

    if (!isValidEmail(body.email)) {
        errors.push({
            field: "email",
            message: "Invalid email format"
        });
    }

    if (!isValidPassword(body.password)) {
        errors.push({
            field: "password",
            message: "Password must contain 8 to 128 characters"
        });
    }

    if (!isOptionalEmpty(body.phoneNumber)) {
        if (
            typeof body.phoneNumber !== "string" ||
            (
                body.phoneNumber.trim() !== "" &&
                !PHONE_REGEX.test(body.phoneNumber.trim())
            )
        ) {
            errors.push({
                field: "phoneNumber",
                message: "Invalid Vietnamese mobile phone number"
            });
        }
    }

    if (!isOptionalEmpty(body.birthDate)) {
        if (
            typeof body.birthDate !== "string" ||
            !DATE_REGEX.test(body.birthDate)
        ) {
            errors.push({
                field: "birthDate",
                message: "Birth date must use YYYY-MM-DD format"
            });
        } else if (!isValidBirthDate(body.birthDate)) {
            errors.push({
                field: "birthDate",
                message: "Invalid birth date"
            });
        }
    }

    if (!isOptionalEmpty(body.address)) {
        if (
            typeof body.address !== "string" ||
            body.address.trim().length > 255 ||
            body.address.includes("\0")
        ) {
            errors.push({
                field: "address",
                message: "Address must not exceed 255 characters"
            });
        }
    }

    if (Object.hasOwn(body, "role")) {
        errors.push({
            field: "role",
            message: "Role cannot be specified during registration"
        });
    }

    return errors;
});

const validateLogin = validate((body) => {
    const errors = [];

    if (!isValidEmail(body.email)) {
        errors.push({
            field: "email",
            message: "Invalid email format"
        });
    }

    if (
        typeof body.password !== "string" ||
        body.password.length === 0 ||
        body.password.length > 128
    ) {
        errors.push({
            field: "password",
            message: "Password is required and must not exceed 128 characters"
        });
    }

    return errors;
});

const validateForgotPassword = validate((body) => {
    const errors = [];

    if (!isValidEmail(body.email)) {
        errors.push({
            field: "email",
            message: "Invalid email format"
        });
    }

    return errors;
});

const validateVerifyOtp = validate((body) => {
    const errors = [];

    if (!isValidEmail(body.email)) {
        errors.push({
            field: "email",
            message: "Invalid email format"
        });
    }

    if (
        typeof body.otp !== "string" ||
        !OTP_REGEX.test(body.otp)
    ) {
        errors.push({
            field: "otp",
            message: "OTP must contain exactly 6 digits"
        });
    }

    return errors;
});

const validateResetPassword = validate((body) => {
    const errors = [];

    if (!isValidEmail(body.email)) {
        errors.push({
            field: "email",
            message: "Invalid email format"
        });
    }

    if (!isValidToken(body.resetToken)) {
        errors.push({
            field: "resetToken",
            message: "Invalid reset token format"
        });
    }

    if (!isValidPassword(body.newPassword)) {
        errors.push({
            field: "newPassword",
            message: "New password must contain 8 to 128 characters"
        });
    }

    return errors;
});

const validateRefreshToken = validate((body) => {
    const errors = [];

    if (!isValidToken(body.refreshToken)) {
        errors.push({
            field: "refreshToken",
            message: "Invalid refresh token format"
        });
    }

    return errors;
});

module.exports = {
    validateRegister,
    validateLogin,
    validateForgotPassword,
    validateVerifyOtp,
    validateResetPassword,
    validateRefreshToken
};
