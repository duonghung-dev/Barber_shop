const { randomUUID } = require("node:crypto");
const pool = require("../../config/db");

const FIELD_MAP = Object.freeze({
    salonName: "salon_name",
    description: "description",
    logoUrl: "logo_url",
    websiteUrl: "website_url",
    hotline: "hotline",
    supportEmail: "support_email",
    facebookUrl: "facebook_url",
    instagramUrl: "instagram_url",
    bookingPolicy: "booking_policy",
    cancellationPolicy: "cancellation_policy"
});

const FIELD_LIMITS = Object.freeze({
    salonName: 120,
    logoUrl: 2048,
    websiteUrl: 2048,
    hotline: 20,
    supportEmail: 255,
    facebookUrl: 2048,
    instagramUrl: 2048
});

const UUID_REGEX =
    /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

const createHttpError = (statusCode, message) => {
    const error = new Error(message);
    error.statusCode = statusCode;
    return error;
};

const isObject = (value) => value !== null &&
    typeof value === "object" && !Array.isArray(value);

const mapRow = (row) => row ? {
    id: row.id,
    salonName: row.salon_name,
    description: row.description,
    logoUrl: row.logo_url,
    websiteUrl: row.website_url,
    hotline: row.hotline,
    supportEmail: row.support_email,
    facebookUrl: row.facebook_url,
    instagramUrl: row.instagram_url,
    bookingPolicy: row.booking_policy,
    cancellationPolicy: row.cancellation_policy,
    updatedAt: new Date(row.updated_at).toISOString(),
    updatedByUserId: row.updated_by_user_id
} : null;

const findSettings = async () => {
    const { rows } = await pool.query(
        `SELECT * FROM public.salon_settings
         WHERE singleton_key = 1`
    );

    return mapRow(rows[0]);
};

const withTransaction = async (operation) => {
    const client = await pool.connect();
    let destroyClient = false;

    try {
        await client.query("BEGIN");
        const result = await operation(client);
        await client.query("COMMIT");
        return result;
    } catch (error) {
        try {
            await client.query("ROLLBACK");
        } catch {
            destroyClient = true;
        }
        throw error;
    } finally {
        client.release(destroyClient);
    }
};

const toAuditSnapshot = (settings) => {
    if (!settings) return null;

    return {
        id: settings.id,
        salonName: settings.salonName,
        websiteUrl: settings.websiteUrl
    };
};

const recordSettingsAudit = async (
    client,
    before,
    after,
    adminId,
    auditContext
) => {
    const auditService = require("../audit/audit.service");

    await auditService.recordAuditLog({
        actorUserId: adminId,
        action: "SALON_SETTINGS_UPDATED",
        entityType: "salon_settings",
        entityId: after.id,
        beforeData: toAuditSnapshot(before),
        afterData: toAuditSnapshot(after),
        requestId: auditContext.requestId ?? randomUUID(),
        ipAddress: auditContext.ipAddress ?? null
    }, client);
};

const updateSettings = async (
    { changes, updatedByUserId },
    auditContext = {}
) => {
    if (!isObject(changes) || Object.keys(changes).length === 0) {
        throw createHttpError(400, "At least one setting field is required");
    }

    const adminId = typeof updatedByUserId === "string"
        ? updatedByUserId.trim().toLowerCase()
        : "";

    if (!UUID_REGEX.test(adminId)) {
        throw createHttpError(400, "Invalid updating user ID");
    }

    const fields = Object.keys(changes);
    const invalidFields = fields.filter(
        (field) => !Object.hasOwn(FIELD_MAP, field)
    );

    if (invalidFields.length > 0) {
        throw createHttpError(
            400,
            `Invalid setting fields: ${invalidFields.join(", ")}`
        );
    }

    const assignments = [];
    const values = [];

    for (const field of fields) {
        const value = changes[field];

        if (
            value !== null &&
            (typeof value !== "string" || value.includes("\0"))
        ) {
            throw createHttpError(400, `Invalid value for ${field}`);
        }

        const normalizedValue = typeof value === "string"
            ? value.trim() || null
            : null;

        if (field === "salonName" && normalizedValue === null) {
            throw createHttpError(400, "Salon name cannot be empty");
        }

        if (
            normalizedValue !== null &&
            Object.hasOwn(FIELD_LIMITS, field) &&
            normalizedValue.length > FIELD_LIMITS[field]
        ) {
            throw createHttpError(
                400,
                `${field} cannot exceed ${FIELD_LIMITS[field]} characters`
            );
        }

        values.push(normalizedValue);
        assignments.push(`${FIELD_MAP[field]} = $${values.length}`);
    }

    values.push(adminId);
    assignments.push(`updated_by_user_id = $${values.length}`);
    assignments.push("updated_at = NOW()");

    try {
        return await withTransaction(async (client) => {
            const beforeResult = await client.query(
                `SELECT * FROM public.salon_settings
                 WHERE singleton_key = 1
                 FOR UPDATE`
            );

            const before = mapRow(beforeResult.rows[0]);

            if (!before) {
                throw createHttpError(404, "Salon settings not found");
            }

            const { rows } = await client.query(
                `UPDATE public.salon_settings
                 SET ${assignments.join(", ")}
                 WHERE singleton_key = 1
                 RETURNING *`,
                values
            );

            if (!rows.length) {
                throw createHttpError(404, "Salon settings not found");
            }

            const after = mapRow(rows[0]);

            const changed = Object.keys(FIELD_MAP).some(
                (field) => before[field] !== after[field]
            );

            if (changed) {
                await recordSettingsAudit(
                    client,
                    before,
                    after,
                    adminId,
                    auditContext
                );
            }

            return after;
        });
    } catch (error) {
        if (error.code === "23503") {
            throw createHttpError(
                409,
                "Updating user is no longer available"
            );
        }

        throw error;
    }
};

module.exports = {
    findSettings,
    updateSettings
};