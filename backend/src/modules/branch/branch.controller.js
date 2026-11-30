const { randomUUID } = require("node:crypto");
const branchService = require("./branch.service");
const { sendSuccess } = require("../../utils/apiResponse");

const createAuditContext = (req) => ({
    actorUserId: req.auth.userId,
    requestId: randomUUID(),
    ipAddress: req.ip ?? null
});

const getPublicBranches = async (req, res, next) => {
    try {
        const branches = await branchService.getPublicBranches({
            search: req.query.search
        });

        return sendSuccess(res, {
            statusCode: 200,
            message: "Branches retrieved successfully",
            data: branches
        });
    } catch (error) {
        return next(error);
    }
};

const getPublicBranchById = async (req, res, next) => {
    try {
        const branch = await branchService.getPublicBranchById(
            req.params.id
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Branch details retrieved successfully",
            data: branch
        });
    } catch (error) {
        return next(error);
    }
};

const getAdminBranches = async (req, res, next) => {
    try {
        const branches = await branchService.getAdminBranches({
            search: req.query.search,
            status: req.query.status
        });

        return sendSuccess(res, {
            statusCode: 200,
            message: "Branch management list retrieved successfully",
            data: branches
        });
    } catch (error) {
        return next(error);
    }
};

const getAdminBranchById = async (req, res, next) => {
    try {
        const branch = await branchService.getAdminBranchById(
            req.params.id
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Branch management details retrieved successfully",
            data: branch
        });
    } catch (error) {
        return next(error);
    }
};

const createBranch = async (req, res, next) => {
    try {
        const branch = await branchService.createBranch(
            req.body,
            createAuditContext(req)
        );

        return sendSuccess(res, {
            statusCode: 201,
            message: "Branch created successfully",
            data: branch
        });
    } catch (error) {
        return next(error);
    }
};

const updateBranch = async (req, res, next) => {
    try {
        const branch = await branchService.updateBranch(
            req.params.id,
            req.body,
            createAuditContext(req)
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Branch updated successfully",
            data: branch
        });
    } catch (error) {
        return next(error);
    }
};

const changeBranchStatus = async (req, res, next) => {
    try {
        const branch = await branchService.changeBranchStatus(
            req.params.id,
            req.body.status,
            createAuditContext(req)
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Branch status updated successfully",
            data: branch
        });
    } catch (error) {
        return next(error);
    }
};

module.exports = {
    getPublicBranches,
    getPublicBranchById,
    getAdminBranches,
    getAdminBranchById,
    createBranch,
    updateBranch,
    changeBranchStatus
};