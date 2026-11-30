const { randomUUID } = require("node:crypto");
const userService = require("./user.service");
const { sendSuccess } = require("../../utils/apiResponse");

const getAuthenticatedUserId = (req) => {
    const userId = req.auth?.userId;

    if (
        typeof userId !== "string" ||
        userId.trim() === ""
    ) {
        const error = new Error("Authentication is required");
        error.statusCode = 401;
        throw error;
    }

    return userId.trim();
};

const createAuditContext = (req) => ({
    requestId: randomUUID(),
    ipAddress: req.ip ?? null
});

const getMyProfile = async (req, res, next) => {
    try {
        const userId = getAuthenticatedUserId(req);

        const profile = await userService.getMyProfile(
            userId
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "User profile retrieved successfully",
            data: profile
        });
    } catch (error) {
        return next(error);
    }
};

const updateMyProfile = async (req, res, next) => {
    try {
        const userId = getAuthenticatedUserId(req);

        const profile = await userService.updateMyProfile(
            userId,
            req.validatedBody,
            createAuditContext(req)
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "User profile updated successfully",
            data: profile
        });
    } catch (error) {
        return next(error);
    }
};

const changeMyPassword = async (req, res, next) => {
    try {
        const userId = getAuthenticatedUserId(req);

        await userService.changeMyPassword(
            userId,
            req.validatedBody,
            createAuditContext(req)
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Password changed successfully",
            data: null
        });
    } catch (error) {
        return next(error);
    }
};

const getCustomers = async (req, res, next) => {
    try {
        const adminUserId = getAuthenticatedUserId(req);

        const result = await userService.getCustomers(
            adminUserId,
            req.validatedQuery
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Customer list retrieved successfully",
            data: result
        });
    } catch (error) {
        return next(error);
    }
};

const getCustomerById = async (req, res, next) => {
    try {
        const adminUserId = getAuthenticatedUserId(req);

        const customer = await userService.getCustomerById(
            adminUserId,
            req.validatedParams.customerId
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Customer details retrieved successfully",
            data: customer
        });
    } catch (error) {
        return next(error);
    }
};

const updateCustomerStatus = async (req, res, next) => {
    try {
        const adminUserId = getAuthenticatedUserId(req);

        const customer = await userService.updateCustomerStatus(
            adminUserId,
            req.validatedParams.customerId,
            req.validatedBody.status,
            createAuditContext(req)
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Customer status updated successfully",
            data: customer
        });
    } catch (error) {
        return next(error);
    }
};

module.exports = {
    getMyProfile,
    updateMyProfile,
    changeMyPassword,
    getCustomers,
    getCustomerById,
    updateCustomerStatus
};