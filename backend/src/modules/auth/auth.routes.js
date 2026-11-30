
const express = require("express");

const authController = require("./auth.controller");

const {
    validateRegister,
    validateLogin,
    validateForgotPassword,
    validateVerifyOtp,
    validateResetPassword,
    validateRefreshToken
} = require("./auth.validator");

const authenticate = require("../../middlewares/auth.middleware");
const authorizeRoles = require("../../middlewares/role.middleware");
const { createRateLimiter } = require("../../middlewares/rateLimit.middleware");

const { sendSuccess } = require("../../utils/apiResponse");

const router = express.Router();

const registerLimiter = createRateLimiter({
    windowMs: 60 * 60 * 1000,
    maxRequests: 5,
    message: "Too many registration attempts. Please try again later"
});

const loginLimiter = createRateLimiter({
    windowMs: 15 * 60 * 1000,
    maxRequests: 10,
    message: "Too many login attempts. Please try again later"
});

const passwordRecoveryLimiter = createRateLimiter({
    windowMs: 15 * 60 * 1000,
    maxRequests: 3,
    message: "Too many password recovery requests. Please try again later"
});

const verifyOtpLimiter = createRateLimiter({
    windowMs: 15 * 60 * 1000,
    maxRequests: 10,
    message: "Too many OTP verification attempts. Please try again later"
});

const resetPasswordLimiter = createRateLimiter({
    windowMs: 15 * 60 * 1000,
    maxRequests: 5,
    message: "Too many password reset attempts. Please try again later"
});

const refreshTokenLimiter = createRateLimiter({
    windowMs: 15 * 60 * 1000,
    maxRequests: 30,
    message: "Too many token refresh requests. Please try again later"
});

router.post(
    "/register",
    registerLimiter,
    validateRegister,
    authController.register
);

router.post(
    "/login",
    loginLimiter,
    validateLogin,
    authController.login
);

router.get(
    "/me",
    authenticate,
    authController.getCurrentUser
);

router.post(
    "/forgot-password",
    passwordRecoveryLimiter,
    validateForgotPassword,
    authController.forgotPassword
);

router.post(
    "/verify-otp",
    verifyOtpLimiter,
    validateVerifyOtp,
    authController.verifyOtp
);

router.post(
    "/resend-otp",
    passwordRecoveryLimiter,
    validateForgotPassword,
    authController.forgotPassword
);

router.post(
    "/reset-password",
    resetPasswordLimiter,
    validateResetPassword,
    authController.resetPassword
);

router.post(
    "/refresh-token",
    refreshTokenLimiter,
    validateRefreshToken,
    authController.refreshToken
);

router.post(
    "/logout",
    validateRefreshToken,
    authController.logout
);

if (process.env.NODE_ENV === "development") {
    router.get(
        "/role-check",
        authenticate,
        authorizeRoles("CUSTOMER"),
        (req, res) => {
            return sendSuccess(res, {
                statusCode: 200,
                message: "Customer authorization successful",
                data: {
                    userId: req.auth.userId,
                    role: req.auth.role
                }
            });
        }
    );
}

module.exports = router;
