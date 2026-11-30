const salonSettingsRepository = require("./salonSettings.repository");
const authRepository = require("../auth/auth.repository");

const createHttpError = (statusCode, message) => {
    const error = new Error(message);
    error.statusCode = statusCode;
    return error;
};

const normalizeId = (value) => {
    return typeof value === "string"
        ? value.trim().toLowerCase()
        : "";
};

const toPublicSalonSettings = (settings) => {
    if (!settings) {
        return null;
    }

    return {
        id: settings.id,
        salonName: settings.salonName,
        description: settings.description,
        logoUrl: settings.logoUrl,
        websiteUrl: settings.websiteUrl,
        hotline: settings.hotline,
        supportEmail: settings.supportEmail,
        facebookUrl: settings.facebookUrl,
        instagramUrl: settings.instagramUrl,
        bookingPolicy: settings.bookingPolicy,
        cancellationPolicy: settings.cancellationPolicy,
        updatedAt: settings.updatedAt
    };
};

const getActiveAdmin = async (adminUserId) => {
    const normalizedAdminUserId = normalizeId(adminUserId);

    if (!normalizedAdminUserId) {
        throw createHttpError(
            401,
            "Authentication is required"
        );
    }

    const admin = await authRepository.findById(
        normalizedAdminUserId
    );

    if (!admin) {
        throw createHttpError(
            401,
            "User account not found"
        );
    }

    if ((admin.status ?? "ACTIVE") !== "ACTIVE") {
        throw createHttpError(
            403,
            "User account is inactive"
        );
    }

    if (admin.role !== "ADMIN") {
        throw createHttpError(
            403,
            "Admin access is required"
        );
    }

    return admin;
};

const getSalonSettings = async () => {
    const settings = await salonSettingsRepository.findSettings();

    if (!settings) {
        throw createHttpError(
            404,
            "Salon settings not found"
        );
    }

    return toPublicSalonSettings(settings);
};

const updateSalonSettings = async (
    adminUserId,
    payload,
    auditContext = {}
) => {
    const admin = await getActiveAdmin(adminUserId);

    if (
        !payload ||
        typeof payload !== "object" ||
        Array.isArray(payload) ||
        Object.keys(payload).length === 0
    ) {
        throw createHttpError(
            400,
            "At least one setting field is required"
        );
    }

    const updatedSettings =
        await salonSettingsRepository.updateSettings({
            changes: payload,
            updatedByUserId: admin.id
        }, { ...auditContext, actorUserId: admin.id });

    return updatedSettings;
};

module.exports = {
    getSalonSettings,
    updateSalonSettings
};