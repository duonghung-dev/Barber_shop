const auditService = require("./audit.service");
const { sendSuccess } = require("../../utils/apiResponse");

const getAuditLogs = async (req, res, next) => {
    try {
        const data = await auditService.getAuditLogs(
            req.auth?.userId,
            req.validatedQuery || {}
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Audit logs retrieved successfully",
            data
        });
    } catch (error) {
        next(error);
    }
};

const getAuditLogById = async (req, res, next) => {
    try {
        const data = await auditService.getAuditLogById(
            req.auth?.userId,
            req.params.auditId
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Audit log details retrieved successfully",
            data
        });
    } catch (error) {
        next(error);
    }
};

module.exports = {
    getAuditLogs,
    getAuditLogById
};