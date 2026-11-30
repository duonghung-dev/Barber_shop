const express = require("express");

const userController = require("./user.controller");

const {
    validateUpdateProfile,
    validateChangePassword,
    validateGetCustomers,
    validateCustomerId,
    validateUpdateCustomerStatus
} = require("./user.validator");

const {
    authenticate
} = require("../../middlewares/auth.middleware");

const {
    authorizeRoles
} = require("../../middlewares/role.middleware");

const {
    createRateLimiter
} = require("../../middlewares/rateLimit.middleware");

const router = express.Router();

const changePasswordLimiter = createRateLimiter({
    windowMs: 15 * 60 * 1000,
    maxRequests: 5,
    message: "Too many password change attempts. Please try again later"
});

router.use(authenticate);

router.use(
    authorizeRoles("CUSTOMER", "BARBER", "ADMIN")
);

router.get(
    "/me",
    userController.getMyProfile
);

router.patch(
    "/me",
    validateUpdateProfile,
    userController.updateMyProfile
);

router.patch(
    "/me/password",
    changePasswordLimiter,
    validateChangePassword,
    userController.changeMyPassword
);

router.get(
    "/customers",
    authorizeRoles("ADMIN"),
    validateGetCustomers,
    userController.getCustomers
);

router.get(
    "/customers/:customerId",
    authorizeRoles("ADMIN"),
    validateCustomerId,
    userController.getCustomerById
);

router.patch(
    "/customers/:customerId/status",
    authorizeRoles("ADMIN"),
    validateCustomerId,
    validateUpdateCustomerStatus,
    userController.updateCustomerStatus
);

module.exports = router;