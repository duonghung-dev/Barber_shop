const { randomUUID } = require("node:crypto");
const salonSettingsService = require("./salonSettings.service");

const { sendSuccess } = require("../../utils/apiResponse");

const getAuthenticatedAdminId = (req) => {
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

const createAuditContext = (req) => ({
    actorUserId: getAuthenticatedAdminId(req),
    requestId: randomUUID(),
    ipAddress: req.ip ?? null
});

const getSalonSettings = async (req, res, next) => {
    try {
        const settings =
            await salonSettingsService.getSalonSettings();

        return sendSuccess(res, {
            statusCode: 200,
            message: "Salon settings retrieved successfully",
            data: settings
        });
    } catch (error) {
        return next(error);
    }
};

const updateSalonSettings = async (req, res, next) => {
    try {
        const adminUserId = getAuthenticatedAdminId(req);

        const updatedSettings =
            await salonSettingsService.updateSalonSettings(
                adminUserId,
                req.validatedBody,
                createAuditContext(req)
            );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Salon settings updated successfully",
            data: updatedSettings
        });
    } catch (error) {
        return next(error);
    }
};

module.exports = {
    getSalonSettings,
    updateSalonSettings
};