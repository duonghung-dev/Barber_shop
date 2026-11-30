const { randomUUID } = require("node:crypto");
const scheduleService = require("./schedule.service");
const { sendSuccess } = require("../../utils/apiResponse");

const getCurrentUserId = (req) => {
    return (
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

const getMyWeeklySchedule = async (req, res, next) => {
    try {
        const schedule = await scheduleService.getMyWeeklySchedule(
            getCurrentUserId(req)
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Weekly schedule retrieved successfully",
            data: schedule
        });
    } catch (error) {
        return next(error);
    }
};

const replaceMyWeeklySchedule = async (req, res, next) => {
    try {
        const schedule = await scheduleService.replaceMyWeeklySchedule(
            getCurrentUserId(req),
            req.body.workingDays,
            createAuditContext(req)
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Weekly schedule updated successfully",
            data: schedule
        });
    } catch (error) {
        return next(error);
    }
};

const getMyTimeOff = async (req, res, next) => {
    try {
        const timeOffList = await scheduleService.getMyTimeOff(
            getCurrentUserId(req)
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Time-off periods retrieved successfully",
            data: timeOffList
        });
    } catch (error) {
        return next(error);
    }
};

const createMyTimeOff = async (req, res, next) => {
    try {
        const timeOff = await scheduleService.createMyTimeOff(
            getCurrentUserId(req),
            req.body,
            createAuditContext(req)
        );

        return sendSuccess(res, {
            statusCode: 201,
            message: "Time-off period created successfully",
            data: timeOff
        });
    } catch (error) {
        return next(error);
    }
};

const deleteMyTimeOff = async (req, res, next) => {
    try {
        const timeOff = await scheduleService.deleteMyTimeOff(
            getCurrentUserId(req),
            req.params.id,
            createAuditContext(req)
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Time-off period deleted successfully",
            data: timeOff
        });
    } catch (error) {
        return next(error);
    }
};

const getAdminWeeklySchedule = async (req, res, next) => {
    try {
        const schedule = await scheduleService.getAdminWeeklySchedule(
            req.params.barberId
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Barber weekly schedule retrieved successfully",
            data: schedule
        });
    } catch (error) {
        return next(error);
    }
};

const replaceAdminWeeklySchedule = async (req, res, next) => {
    try {
        const schedule = await scheduleService.replaceAdminWeeklySchedule(
            req.params.barberId,
            req.body.workingDays,
            createAuditContext(req)
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Barber weekly schedule updated successfully",
            data: schedule
        });
    } catch (error) {
        return next(error);
    }
};

const getAdminTimeOff = async (req, res, next) => {
    try {
        const timeOffList = await scheduleService.getAdminTimeOff(
            req.params.barberId
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Barber time-off periods retrieved successfully",
            data: timeOffList
        });
    } catch (error) {
        return next(error);
    }
};

const createAdminTimeOff = async (req, res, next) => {
    try {
        const timeOff = await scheduleService.createAdminTimeOff(
            req.params.barberId,
            req.body,
            createAuditContext(req)
        );

        return sendSuccess(res, {
            statusCode: 201,
            message: "Barber time-off period created successfully",
            data: timeOff
        });
    } catch (error) {
        return next(error);
    }
};

const deleteAdminTimeOff = async (req, res, next) => {
    try {
        const timeOff = await scheduleService.deleteAdminTimeOff(
            req.params.barberId,
            req.params.id,
            createAuditContext(req)
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Barber time-off period deleted successfully",
            data: timeOff
        });
    } catch (error) {
        return next(error);
    }
};

const getAvailability = async (req, res, next) => {
    try {
        const availability = await scheduleService.getAvailability({
            barberId: req.query.barberId,
            serviceId: req.query.serviceId,
            date: req.query.date
        });

        return sendSuccess(res, {
            statusCode: 200,
            message: "Available time slots retrieved successfully",
            data: availability
        });
    } catch (error) {
        return next(error);
    }
};

module.exports = {
    getMyWeeklySchedule,
    replaceMyWeeklySchedule,
    getMyTimeOff,
    createMyTimeOff,
    deleteMyTimeOff,
    getAdminWeeklySchedule,
    replaceAdminWeeklySchedule,
    getAdminTimeOff,
    createAdminTimeOff,
    deleteAdminTimeOff,
    getAvailability
};