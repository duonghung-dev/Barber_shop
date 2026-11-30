
const express = require("express");

const barberController = require("./barber.controller");

const {
    validateCreateBarber,
    validateUpdateBarber,
    validateBarberStatus,
    validateBarberServices,
    validateBarberId
} = require("./barber.validator");

const {
    validateCreateBarberAccount
} = require("./barber.account.validator");

const authenticate = require("../../middlewares/auth.middleware");
const authorizeRoles = require("../../middlewares/role.middleware");

const router = express.Router();

router.get(
    "/manage",
    authenticate,
    authorizeRoles("ADMIN"),
    barberController.getAdminBarbers
);

router.get(
    "/manage/:id",
    authenticate,
    authorizeRoles("ADMIN"),
    validateBarberId,
    barberController.getAdminBarberById
);

router.get(
    "/",
    barberController.getPublicBarbers
);

router.get(
    "/:id",
    validateBarberId,
    barberController.getPublicBarberById
);

router.post(
    "/",
    authenticate,
    authorizeRoles("ADMIN"),
    validateCreateBarber,
    barberController.createBarber
);

router.post(
    "/:id/account",
    authenticate,
    authorizeRoles("ADMIN"),
    validateBarberId,
    validateCreateBarberAccount,
    barberController.createBarberAccount
);

router.patch(
    "/:id/status",
    authenticate,
    authorizeRoles("ADMIN"),
    validateBarberId,
    validateBarberStatus,
    barberController.changeBarberStatus
);

router.put(
    "/:id/services",
    authenticate,
    authorizeRoles("ADMIN"),
    validateBarberId,
    validateBarberServices,
    barberController.replaceBarberServices
);

router.patch(
    "/:id",
    authenticate,
    authorizeRoles("ADMIN"),
    validateBarberId,
    validateUpdateBarber,
    barberController.updateBarber
);

module.exports = router;
