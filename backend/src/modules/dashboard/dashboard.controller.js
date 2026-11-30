
const dashboardService = require("./dashboard.service");

const { sendSuccess } = require("../../utils/apiResponse");

const getAuthenticatedUserId = (req) => {
    const userId = req.auth?.userId;

    if (
        typeof userId !== "string" ||
        userId.trim() === ""
    ) {
        const error = new Error("Authentication is required");
        error.statusCode = 401;
        throw error;
    }

    return userId.trim();
};

const getAdminOverview = async (req, res, next) => {
    try {
        const adminUserId = getAuthenticatedUserId(req);

        const result = await dashboardService.getAdminOverview(
            adminUserId,
            req.validatedQuery
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Admin dashboard overview retrieved successfully",
            data: result
        });
    } catch (error) {
        return next(error);
    }
};

const getAdminBookingStatistics = async (req, res, next) => {
    try {
        const adminUserId = getAuthenticatedUserId(req);

        const result =
            await dashboardService.getAdminBookingStatistics(
                adminUserId,
                req.validatedQuery
            );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Booking statistics retrieved successfully",
            data: result
        });
    } catch (error) {
        return next(error);
    }
};

const getAdminBarberStatistics = async (req, res, next) => {
    try {
        const adminUserId = getAuthenticatedUserId(req);

        const result =
            await dashboardService.getAdminBarberStatistics(
                adminUserId,
                req.validatedQuery
            );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Barber statistics retrieved successfully",
            data: result
        });
    } catch (error) {
        return next(error);
    }
};

const getAdminBranchStatistics = async (req, res, next) => {
    try {
        const adminUserId = getAuthenticatedUserId(req);

        const result =
            await dashboardService.getAdminBranchStatistics(
                adminUserId,
                req.validatedQuery
            );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Branch statistics retrieved successfully",
            data: result
        });
    } catch (error) {
        return next(error);
    }
};

const getBarberDashboard = async (req, res, next) => {
    try {
        const barberUserId = getAuthenticatedUserId(req);

        const result = await dashboardService.getBarberDashboard(
            barberUserId
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Barber dashboard retrieved successfully",
            data: result
        });
    } catch (error) {
        return next(error);
    }
};

module.exports = {
    getAdminOverview,
    getAdminBookingStatistics,
    getAdminBarberStatistics,
    getAdminBranchStatistics,
    getBarberDashboard
};
