const { randomUUID } = require("node:crypto");
const barberService = require("./barber.service");
const barberAccountService = require("./barber.account.service");
const { sendSuccess } = require("../../utils/apiResponse");

const createAuditContext = (req) => ({
    actorUserId: req.auth.userId,
    requestId: randomUUID(),
    ipAddress: req.ip ?? null
});

const getPublicBarbers = async (req, res, next) => {
    try {
        const barbers = await barberService.getPublicBarbers({
            search: req.query.search,
            branchId: req.query.branchId,
            serviceId: req.query.serviceId
        });

        return sendSuccess(res, {
            statusCode: 200,
            message: "Barbers retrieved successfully",
            data: barbers
        });
    } catch (error) {
        return next(error);
    }
};

const getPublicBarberById = async (req, res, next) => {
    try {
        const barber = await barberService.getPublicBarberById(
            req.params.id
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Barber details retrieved successfully",
            data: barber
        });
    } catch (error) {
        return next(error);
    }
};

const getAdminBarbers = async (req, res, next) => {
    try {
        const barbers = await barberService.getAdminBarbers({
            search: req.query.search,
            branchId: req.query.branchId,
            serviceId: req.query.serviceId,
            status: req.query.status
        });

        return sendSuccess(res, {
            statusCode: 200,
            message: "Barber management list retrieved successfully",
            data: barbers
        });
    } catch (error) {
        return next(error);
    }
};

const getAdminBarberById = async (req, res, next) => {
    try {
        const barber = await barberService.getAdminBarberById(
            req.params.id
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Barber management details retrieved successfully",
            data: barber
        });
    } catch (error) {
        return next(error);
    }
};

const createBarber = async (req, res, next) => {
    try {
        const barber = await barberService.createBarber(
            req.body,
            createAuditContext(req)
        );

        return sendSuccess(res, {
            statusCode: 201,
            message: "Barber created successfully",
            data: barber
        });
    } catch (error) {
        return next(error);
    }
};

const updateBarber = async (req, res, next) => {
    try {
        const barber = await barberService.updateBarber(
            req.params.id,
            req.body,
            req.auth.userId,
            createAuditContext(req)
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Barber updated successfully",
            data: barber
        });
    } catch (error) {
        return next(error);
    }
};

const changeBarberStatus = async (req, res, next) => {
    try {
        const barber = await barberService.changeBarberStatus(
            req.params.id,
            req.body.status,
            createAuditContext(req)
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Barber status updated successfully",
            data: barber
        });
    } catch (error) {
        return next(error);
    }
};

const replaceBarberServices = async (req, res, next) => {
    try {
        const barber = await barberService.replaceBarberServices(
            req.params.id,
            req.body.serviceIds,
            createAuditContext(req)
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Barber services updated successfully",
            data: barber
        });
    } catch (error) {
        return next(error);
    }
};

const createBarberAccount = async (req, res, next) => {
    try {
        const account = await barberAccountService.createBarberAccount(
            req.params.id,
            req.body,
            createAuditContext(req)
        );

        return sendSuccess(res, {
            statusCode: 201,
            message: "Barber account created successfully",
            data: account
        });
    } catch (error) {
        return next(error);
    }
};

module.exports = {
    getPublicBarbers,
    getPublicBarberById,
    getAdminBarbers,
    getAdminBarberById,
    createBarber,
    updateBarber,
    changeBarberStatus,
    replaceBarberServices,
    createBarberAccount
};