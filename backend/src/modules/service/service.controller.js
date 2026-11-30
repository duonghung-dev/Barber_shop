const { randomUUID } = require("node:crypto");
const serviceService = require("./service.service");
const { sendSuccess } = require("../../utils/apiResponse");

const createAuditContext = (req) => ({
    actorUserId: req.auth.userId,
    requestId: randomUUID(),
    ipAddress: req.ip ?? null
});

const getPublicServices = async (req, res, next) => {
    try {
        const services = await serviceService.getPublicServices({
            search: req.query.search
        });

        return sendSuccess(res, {
            statusCode: 200,
            message: "Services retrieved successfully",
            data: services
        });
    } catch (error) {
        return next(error);
    }
};

const getPublicServiceById = async (req, res, next) => {
    try {
        const service = await serviceService.getPublicServiceById(
            req.params.id
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Service details retrieved successfully",
            data: service
        });
    } catch (error) {
        return next(error);
    }
};

const getAdminServices = async (req, res, next) => {
    try {
        const services = await serviceService.getAdminServices({
            search: req.query.search,
            status: req.query.status
        });

        return sendSuccess(res, {
            statusCode: 200,
            message: "Service management list retrieved successfully",
            data: services
        });
    } catch (error) {
        return next(error);
    }
};

const getAdminServiceById = async (req, res, next) => {
    try {
        const service = await serviceService.getAdminServiceById(
            req.params.id
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Service management details retrieved successfully",
            data: service
        });
    } catch (error) {
        return next(error);
    }
};

const createService = async (req, res, next) => {
    try {
        const service = await serviceService.createService(
            req.body,
            createAuditContext(req)
        );

        return sendSuccess(res, {
            statusCode: 201,
            message: "Service created successfully",
            data: service
        });
    } catch (error) {
        return next(error);
    }
};

const updateService = async (req, res, next) => {
    try {
        const service = await serviceService.updateService(
            req.params.id,
            req.body,
            createAuditContext(req)
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Service updated successfully",
            data: service
        });
    } catch (error) {
        return next(error);
    }
};

const changeServiceStatus = async (req, res, next) => {
    try {
        const service = await serviceService.changeServiceStatus(
            req.params.id,
            req.body.status,
            createAuditContext(req)
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Service status updated successfully",
            data: service
        });
    } catch (error) {
        return next(error);
    }
};

module.exports = {
    getPublicServices,
    getPublicServiceById,
    getAdminServices,
    getAdminServiceById,
    createService,
    updateService,
    changeServiceStatus
};