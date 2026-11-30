const { randomUUID } = require("node:crypto");
const pool = require("../../config/db");

const PROMOTION_TYPES = {
    BIRTHDAY_DAY: "BIRTHDAY_DAY",
    BIRTH_MONTH: "BIRTH_MONTH",
    SEASONAL: "SEASONAL"
};

const PROMOTION_STATUSES = {
    ACTIVE: "ACTIVE",
    INACTIVE: "INACTIVE"
};

const UUID_REGEX =
    /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

const PROMOTION_COLUMNS = `
    id, name, description, promotion_type,
    discount_percent,
    TO_CHAR(start_date, 'YYYY-MM-DD') AS start_date,
    TO_CHAR(end_date, 'YYYY-MM-DD') AS end_date,
    status, is_system, created_at, updated_at
`;

const EDITABLE_FIELDS = {
    name: "name",
    description: "description",
    discountPercent: "discount_percent",
    startDate: "start_date",
    endDate: "end_date"
};

const normalizeId = (id) => {
    if (typeof id !== "string") return null;

    const value = id.trim().toLowerCase();

    return UUID_REGEX.test(value) ? value : null;
};

const mapPromotion = (row) => {
    if (!row) return null;

    return {
        id: row.id,
        name: row.name,
        description: row.description,
        promotionType: row.promotion_type,
        discountPercent: Number(row.discount_percent),
        startDate: row.start_date,
        endDate: row.end_date,
        status: row.status,
        isSystem: row.is_system,
        createdAt: new Date(row.created_at).toISOString(),
        updatedAt: new Date(row.updated_at).toISOString()
    };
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

const findPromotionForUpdate = async (client, id) => {
    const result = await client.query(
        `SELECT ${PROMOTION_COLUMNS}
         FROM public.promotions
         WHERE id = $1::uuid
         FOR UPDATE`,
        [id]
    );

    return result.rows[0] ?? null;
};

const toAuditPromotion = (promotion) => {
    if (!promotion) return null;

    return {
        id: promotion.id,
        name: promotion.name,
        type: promotion.promotionType,
        discountPercent: promotion.discountPercent,
        startDate: promotion.startDate,
        endDate: promotion.endDate,
        status: promotion.status
    };
};

const recordPromotionAudit = async (
    client, action, before, after, auditContext
) => {
    const auditService = require("../audit/audit.service");

    await auditService.recordAuditLog({
        actorUserId: auditContext.actorUserId ?? null,
        action,
        entityType: "promotions",
        entityId: after.id,
        beforeData: toAuditPromotion(before),
        afterData: toAuditPromotion(after),
        requestId: auditContext.requestId ?? randomUUID(),
        ipAddress: auditContext.ipAddress ?? null
    }, client);
};

const findAll = async ({
    includeInactive = false
} = {}) => {
    const result = await pool.query(
        `SELECT ${PROMOTION_COLUMNS}
         FROM public.promotions
         WHERE ($1::boolean OR status = 'ACTIVE')
         ORDER BY created_at, id`,
        [Boolean(includeInactive)]
    );

    return result.rows.map(mapPromotion).sort(
        (a, b) => a.name.localeCompare(b.name)
    );
};

const findById = async (id, {
    includeInactive = false
} = {}) => {
    const normalizedId = normalizeId(id);

    if (!normalizedId) return null;

    const result = await pool.query(
        `SELECT ${PROMOTION_COLUMNS}
         FROM public.promotions
         WHERE id = $1::uuid
           AND ($2::boolean OR status = 'ACTIVE')`,
        [normalizedId, Boolean(includeInactive)]
    );

    return mapPromotion(result.rows[0]);
};

const findByType = async (
    promotionType,
    { includeInactive = false } = {}
) => {
    const result = await pool.query(
        `SELECT ${PROMOTION_COLUMNS}
         FROM public.promotions
         WHERE promotion_type = $1::varchar
           AND ($2::boolean OR status = 'ACTIVE')
         ORDER BY created_at, id`,
        [promotionType, Boolean(includeInactive)]
    );

    return result.rows.map(mapPromotion);
};

const createPromotion = async ({
    name,
    description = null,
    promotionType,
    discountPercent,
    startDate = null,
    endDate = null
}, auditContext = {}) => {
    if (promotionType !== PROMOTION_TYPES.SEASONAL) {
        const error = new Error(
            "Only seasonal promotions can be created manually"
        );

        error.statusCode = 400;
        throw error;
    }

    return withTransaction(async (client) => {
        const result = await client.query(
            `INSERT INTO public.promotions (
                name,
                description,
                promotion_type,
                discount_percent,
                start_date,
                end_date,
                status,
                is_system
             )
             VALUES (
                $1, $2, $3, $4,
                $5::date, $6::date,
                'ACTIVE', FALSE
             )
             RETURNING ${PROMOTION_COLUMNS}`,
            [
                name,
                description,
                promotionType,
                discountPercent,
                startDate,
                endDate
            ]
        );

        const promotion = mapPromotion(result.rows[0]);

        await recordPromotionAudit(
            client,
            "PROMOTION_CREATED",
            null,
            promotion,
            auditContext
        );

        return promotion;
    });
};

const updatePromotion = async (id, payload, auditContext = {}) => {
    const normalizedId = normalizeId(id);

    if (!normalizedId) return null;

    return withTransaction(async (client) => {
        const existing = await findPromotionForUpdate(
            client,
            normalizedId
        );

        if (!existing) return null;

        const before = mapPromotion(existing);

        const allowedFields = existing.is_system
            ? ["name", "description"]
            : Object.keys(EDITABLE_FIELDS);

        const assignments = [];
        const values = [];

        for (const field of allowedFields) {
            if (Object.hasOwn(payload, field)) {
                values.push(payload[field]);

                assignments.push(
                    `${EDITABLE_FIELDS[field]} = $${values.length}`
                );
            }
        }

        if (!assignments.length) return before;

        assignments.push("updated_at = NOW()");
        values.push(normalizedId);

        const result = await client.query(
            `UPDATE public.promotions
             SET ${assignments.join(", ")}
             WHERE id = $${values.length}::uuid
             RETURNING ${PROMOTION_COLUMNS}`,
            values
        );

        const after = mapPromotion(result.rows[0]);

        if (!after) return null;

        const changed = allowedFields.some(
            (field) => before[field] !== after[field]
        );

        if (changed) {
            await recordPromotionAudit(
                client,
                "PROMOTION_UPDATED",
                before,
                after,
                auditContext
            );
        }

        return after;
    });
};

const changePromotionStatus = async (id, status, auditContext = {}) => {
    const normalizedId = normalizeId(id);

    if (!normalizedId) return null;

    return withTransaction(async (client) => {
        const existing = await findPromotionForUpdate(
            client,
            normalizedId
        );

        if (!existing) return null;

        const before = mapPromotion(existing);

        const result = await client.query(
            `UPDATE public.promotions
             SET status = $2::varchar,
                 updated_at = NOW()
             WHERE id = $1::uuid
             RETURNING ${PROMOTION_COLUMNS}`,
            [normalizedId, status]
        );

        const after = mapPromotion(result.rows[0]);

        if (!after) return null;

        if (before.status !== after.status) {
            await recordPromotionAudit(
                client,
                "PROMOTION_STATUS_CHANGED",
                before,
                after,
                auditContext
            );
        }

        return after;
    });
};

module.exports = {
    PROMOTION_TYPES,
    PROMOTION_STATUSES,
    findAll,
    findById,
    findByType,
    createPromotion,
    updatePromotion,
    changePromotionStatus
};