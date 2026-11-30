
const express = require("express");

const rescheduleController = require("./reschedule.controller");

const {
    validateBookingId,
    validateRescheduleRequestId,
    validateCreateRescheduleRequest,
    validateRescheduleDecision,
    validateRescheduleListQuery
} = require("./reschedule.validator");

const authenticate = require("../../middlewares/auth.middleware");
const authorizeRoles = require("../../middlewares/role.middleware");

const router = express.Router();

router.use(authenticate);

router.post(
    "/barber/bookings/:bookingId",
    authorizeRoles("BARBER"),
    validateBookingId,
    validateCreateRescheduleRequest,
    rescheduleController.createBarberRescheduleRequest
);

router.get(
    "/barber",
    authorizeRoles("BARBER"),
    validateRescheduleListQuery,
    rescheduleController.getBarberRescheduleRequests
);

router.get(
    "/me",
    authorizeRoles("CUSTOMER"),
    validateRescheduleListQuery,
    rescheduleController.getMyRescheduleRequests
);

router.patch(
    "/me/:requestId/decision",
    authorizeRoles("CUSTOMER"),
    validateRescheduleRequestId,
    validateRescheduleDecision,
    rescheduleController.decideMyRescheduleRequest
);

router.get(
    "/manage",
    authorizeRoles("ADMIN"),
    validateRescheduleListQuery,
    rescheduleController.getAdminRescheduleRequests
);

router.get(
    "/manage/:requestId",
    authorizeRoles("ADMIN"),
    validateRescheduleRequestId,
    rescheduleController.getAdminRescheduleRequestById
);

module.exports = router;
