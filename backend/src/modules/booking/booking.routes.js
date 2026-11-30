
const express = require("express");

const bookingController = require("./booking.controller");

const {
    validateBookingId,
    validateCreateBooking,
    validateCustomerCancelBooking,
    validateAdminCancelBooking,
    validateBarberBookingStatus,
    validateMyBookingsQuery,
    validateBarberBookingsQuery,
    validateAdminBookingsQuery
} = require("./booking.validator");

const authenticate = require("../../middlewares/auth.middleware");
const authorizeRoles = require("../../middlewares/role.middleware");

const router = express.Router();

router.use(authenticate);

router.post(
    "/",
    authorizeRoles("CUSTOMER"),
    validateCreateBooking,
    bookingController.createBooking
);

router.get(
    "/me",
    authorizeRoles("CUSTOMER"),
    validateMyBookingsQuery,
    bookingController.getMyBookings
);

router.get(
    "/me/:id",
    authorizeRoles("CUSTOMER"),
    validateBookingId,
    bookingController.getMyBookingById
);

router.patch(
    "/me/:id/cancel",
    authorizeRoles("CUSTOMER"),
    validateBookingId,
    validateCustomerCancelBooking,
    bookingController.cancelMyBooking
);

router.get(
    "/barber/today",
    authorizeRoles("BARBER"),
    bookingController.getBarberTodayBookings
);

router.get(
    "/barber",
    authorizeRoles("BARBER"),
    validateBarberBookingsQuery,
    bookingController.getBarberBookings
);

router.get(
    "/barber/:id",
    authorizeRoles("BARBER"),
    validateBookingId,
    bookingController.getBarberBookingById
);

router.patch(
    "/barber/:id/status",
    authorizeRoles("BARBER"),
    validateBookingId,
    validateBarberBookingStatus,
    bookingController.updateBarberBookingStatus
);

router.get(
    "/manage",
    authorizeRoles("ADMIN"),
    validateAdminBookingsQuery,
    bookingController.getAdminBookings
);

router.get(
    "/manage/:id",
    authorizeRoles("ADMIN"),
    validateBookingId,
    bookingController.getAdminBookingById
);

router.patch(
    "/manage/:id/confirm",
    authorizeRoles("ADMIN"),
    validateBookingId,
    bookingController.confirmAdminBooking
);

router.patch(
    "/manage/:id/cancel",
    authorizeRoles("ADMIN"),
    validateBookingId,
    validateAdminCancelBooking,
    bookingController.cancelAdminBooking
);

module.exports = router;
