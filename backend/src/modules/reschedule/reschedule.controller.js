const { randomUUID } = require("node:crypto");
const rescheduleService = require("./reschedule.service");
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

const createBarberRescheduleRequest = async (req, res, next) => {
    try {
        const request = await rescheduleService.createBarberRescheduleRequest(
            getCurrentUserId(req),
            req.params.bookingId,
            req.body,
            createAuditContext(req)
        );

        return sendSuccess(res, {
            statusCode: 201,
            message: "Reschedule request created successfully",
            data: request
        });
    } catch (error) {
        return next(error);
    }
};

const getBarberRescheduleRequests = async (req, res, next) => {
    try {
        const requests = await rescheduleService.getBarberRescheduleRequests(
            getCurrentUserId(req),
            req.query
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Barber reschedule requests retrieved successfully",
            data: requests
        });
    } catch (error) {
        return next(error);
    }
};

const getMyRescheduleRequests = async (req, res, next) => {
    try {
        const requests = await rescheduleService.getMyRescheduleRequests(
            getCurrentUserId(req),
            req.query
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "My reschedule requests retrieved successfully",
            data: requests
        });
    } catch (error) {
        return next(error);
    }
};

const decideMyRescheduleRequest = async (req, res, next) => {
    try {
        const result = await rescheduleService.decideMyRescheduleRequest(
            getCurrentUserId(req),
            req.params.requestId,
            req.body,
            createAuditContext(req)
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Reschedule decision submitted successfully",
            data: result
        });
    } catch (error) {
        return next(error);
    }
};

const getAdminRescheduleRequests = async (req, res, next) => {
    try {
        const requests = await rescheduleService.getAdminRescheduleRequests(
            req.query
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Reschedule monitoring list retrieved successfully",
            data: requests
        });
    } catch (error) {
        return next(error);
    }
};

const getAdminRescheduleRequestById = async (req, res, next) => {
    try {
        const request = await rescheduleService.getAdminRescheduleRequestById(
            req.params.requestId
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Reschedule monitoring details retrieved successfully",
            data: request
        });
    } catch (error) {
        return next(error);
    }
};

module.exports = {
    createBarberRescheduleRequest,
    getBarberRescheduleRequests,
    getMyRescheduleRequests,
    decideMyRescheduleRequest,
    getAdminRescheduleRequests,
    getAdminRescheduleRequestById
};