const { randomUUID } = require("node:crypto");
const authService = require("./auth.service");
const auditService = require("../audit/audit.service");
const { sendSuccess } = require("../../utils/apiResponse");

const createAuditContext = (req) => ({
    requestId: randomUUID(),
    ipAddress: req.ip ?? null
});

const recordAuthAudit = async (req, action, user = null) => {
    try {
        await auditService.recordAuditLog({
            actorUserId: user?.id ?? null,
            action,
            entityType: "users",
            entityId: user?.id ?? null,
            afterData: user ? {
                id: user.id,
                role: user.role
            } : null,
            ...createAuditContext(req)
        });
    } catch (error) {
        console.error("Auth audit log write failed", error.code || "AUDIT_ERROR");
    }
};

const register = async (req, res, next) => {
    try {
        const user = await authService.registerCustomer(req.body);

        await recordAuthAudit(req, "USER_REGISTERED", user);

        return sendSuccess(res, {
            statusCode: 201,
            message: "Registration successful",
            data: user
        });
    } catch (error) {
        return next(error);
    }
};

const login = async (req, res, next) => {
    try {
        const result = await authService.login(req.body);

        await recordAuthAudit(req, "LOGIN_SUCCESS", result.user);

        return sendSuccess(res, {
            statusCode: 200,
            message: "Login successful",
            data: result
        });
    } catch (error) {
        if (error.statusCode === 401 || error.statusCode === 403) {
            await recordAuthAudit(req, "LOGIN_FAILED");
        }

        return next(error);
    }
};

const getCurrentUser = async (req, res, next) => {
    try {
        const userId = req.auth.userId;

        const user = await authService.getCurrentUser(userId);

        return sendSuccess(res, {
            statusCode: 200,
            message: "User profile retrieved successfully",
            data: user
        });
    } catch (error) {
        return next(error);
    }
};

const forgotPassword = async (req, res, next) => {
    try {
        await authService.forgotPassword(req.body);

        return sendSuccess(res, {
            statusCode: 200,
            message: "If the email is registered, a verification code will be sent",
            data: null
        });
    } catch (error) {
        return next(error);
    }
};

const verifyOtp = async (req, res, next) => {
    try {
        const result = await authService.verifyOtp(req.body);

        return sendSuccess(res, {
            statusCode: 200,
            message: "OTP verified successfully",
            data: result
        });
    } catch (error) {
        return next(error);
    }
};

const resetPassword = async (req, res, next) => {
    try {
        await authService.resetPassword(
            req.body,
            createAuditContext(req)
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Password reset successfully",
            data: null
        });
    } catch (error) {
        return next(error);
    }
};

const refreshToken = async (req, res, next) => {
    try {
        const result = await authService.refreshAccessToken(req.body);

        return sendSuccess(res, {
            statusCode: 200,
            message: "Token refreshed successfully",
            data: result
        });
    } catch (error) {
        return next(error);
    }
};

const logout = async (req, res, next) => {
    try {
        await authService.logout(req.body);

        return sendSuccess(res, {
            statusCode: 200,
            message: "Logout successful",
            data: null
        });
    } catch (error) {
        return next(error);
    }
};

module.exports = {
    register,
    login,
    getCurrentUser,
    forgotPassword,
    verifyOtp,
    resetPassword,
    refreshToken,
    logout
};