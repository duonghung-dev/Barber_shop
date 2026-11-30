const { randomUUID } = require("node:crypto");
const bookingService = require("./booking.service");
const { sendSuccess } = require("../../utils/apiResponse");

const getCurrentUserId = (req) => {
    return (
        req.auth?.userId ??
        req.user?.id ??
        req.user?.userId ??
        req.user?.sub
    );
};

const createAuditContext = (req) => ({
    actorUserId: getCurrentUserId(req),
    requestId: randomUUID(),
    ipAddress: req.ip ?? null
});

const createBooking = async (req, res, next) => {
    try {
        const booking = await bookingService.createBooking(
            getCurrentUserId(req),
            req.body,
            createAuditContext(req)
        );

        return sendSuccess(res, {
            statusCode: 201,
            message: "Booking created successfully",
            data: booking
        });
    } catch (error) {
        return next(error);
    }
};

const getMyBookings = async (req, res, next) => {
    try {
        const bookings = await bookingService.getMyBookings(
            getCurrentUserId(req),
            req.query
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "My bookings retrieved successfully",
            data: bookings
        });
    } catch (error) {
        return next(error);
    }
};

const getMyBookingById = async (req, res, next) => {
    try {
        const booking = await bookingService.getMyBookingById(
            getCurrentUserId(req),
            req.params.id
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Booking details retrieved successfully",
            data: booking
        });
    } catch (error) {
        return next(error);
    }
};

const cancelMyBooking = async (req, res, next) => {
    try {
        const booking = await bookingService.cancelMyBooking(
            getCurrentUserId(req),
            req.params.id,
            req.body,
            createAuditContext(req)
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Booking cancelled successfully",
            data: booking
        });
    } catch (error) {
        return next(error);
    }
};

const getBarberTodayBookings = async (req, res, next) => {
    try {
        const bookings = await bookingService.getBarberTodayBookings(
            getCurrentUserId(req)
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Today's barber bookings retrieved successfully",
            data: bookings
        });
    } catch (error) {
        return next(error);
    }
};

const getBarberBookings = async (req, res, next) => {
    try {
        const bookings = await bookingService.getBarberBookings(
            getCurrentUserId(req),
            req.query
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Barber bookings retrieved successfully",
            data: bookings
        });
    } catch (error) {
        return next(error);
    }
};

const getBarberBookingById = async (req, res, next) => {
    try {
        const booking = await bookingService.getBarberBookingById(
            getCurrentUserId(req),
            req.params.id
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Barber booking details retrieved successfully",
            data: booking
        });
    } catch (error) {
        return next(error);
    }
};

const updateBarberBookingStatus = async (req, res, next) => {
    try {
        const booking = await bookingService.updateBarberBookingStatus(
            getCurrentUserId(req),
            req.params.id,
            req.body,
            createAuditContext(req)
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Booking status updated successfully",
            data: booking
        });
    } catch (error) {
        return next(error);
    }
};

const getAdminBookings = async (req, res, next) => {
    try {
        const bookings = await bookingService.getAdminBookings(
            req.query
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Booking management list retrieved successfully",
            data: bookings
        });
    } catch (error) {
        return next(error);
    }
};

const getAdminBookingById = async (req, res, next) => {
    try {
        const booking = await bookingService.getAdminBookingById(
            req.params.id
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Booking management details retrieved successfully",
            data: booking
        });
    } catch (error) {
        return next(error);
    }
};

const confirmAdminBooking = async (req, res, next) => {
    try {
        const booking = await bookingService.confirmAdminBooking(
            req.params.id,
            getCurrentUserId(req),
            createAuditContext(req)
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Booking confirmed successfully",
            data: booking
        });
    } catch (error) {
        return next(error);
    }
};

const cancelAdminBooking = async (req, res, next) => {
    try {
        const booking = await bookingService.cancelAdminBooking(
            getCurrentUserId(req),
            req.params.id,
            req.body,
            createAuditContext(req)
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Booking cancelled by admin successfully",
            data: booking
        });
    } catch (error) {
        return next(error);
    }
};

module.exports = {
    createBooking,
    getMyBookings,
    getMyBookingById,
    cancelMyBooking,
    getBarberTodayBookings,
    getBarberBookings,
    getBarberBookingById,
    updateBarberBookingStatus,
    getAdminBookings,
    getAdminBookingById,
    confirmAdminBooking,
    cancelAdminBooking
};