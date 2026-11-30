const pool = require("../../config/db");

const mapAuditLog = (row) => ({
    id: row.id,
    actorUserId: row.actor_user_id,
    action: row.action,
    entityType: row.entity_type,
    entityId: row.entity_id,
    requestId: row.request_id,
    ipAddress: row.ip_address,
    createdAt: row.created_at,
    ...(row.actor_name !== undefined && {
        actorName: row.actor_name,
        actorRole: row.actor_role
    }),
    ...(row.before_data !== undefined && {
        beforeData: row.before_data,
        afterData: row.after_data
    })
});

const create = async ({
    actorUserId = null,
    action,
    entityType,
    entityId = null,
    beforeData = null,
    afterData = null,
    requestId = null,
    ipAddress = null
}, executor = pool) => {
    const result = await executor.query(
        `INSERT INTO public.audit_logs (
            actor_user_id, action, entity_type, entity_id,
            before_data, after_data, request_id, ip_address
        ) VALUES ($1, $2, $3, $4, $5::jsonb, $6::jsonb, $7, $8::inet)
        RETURNING *`,
        [
            actorUserId,
            action,
            entityType,
            entityId,
            beforeData === null ? null : JSON.stringify(beforeData),
            afterData === null ? null : JSON.stringify(afterData),
            requestId,
            ipAddress
        ]
    );

    return mapAuditLog(result.rows[0]);
};

const findAll = async ({
    actorUserId,
    actorRole,
    action,
    entityType,
    entityId,
    from,
    to,
    page = 1,
    limit = 20
} = {}) => {
    if (
        !Number.isSafeInteger(page) || page < 1 ||
        !Number.isSafeInteger(limit) || limit < 1 || limit > 100 ||
        !Number.isSafeInteger((page - 1) * limit)
    ) {
        throw new RangeError("Invalid audit pagination");
    }

    const conditions = [];
    const values = [];

    const addFilter = (condition, value) => {
        if (value !== undefined && value !== null) {
            values.push(value);
            conditions.push(`${condition} $${values.length}`);
        }
    };

    addFilter("a.actor_user_id =", actorUserId);
    addFilter("u.role =", actorRole);
    addFilter("a.action =", action);
    addFilter("a.entity_type =", entityType);
    addFilter("a.entity_id =", entityId);
    addFilter("a.created_at >=", from);
    addFilter("a.created_at <", to);

    const where = conditions.length
        ? `WHERE ${conditions.join(" AND ")}`
        : "";

    const source = `FROM public.audit_logs a
        LEFT JOIN public.users u ON u.id = a.actor_user_id
        ${where}`;

    const countResult = await pool.query(
        `SELECT COUNT(*) AS total ${source}`,
        values
    );

    const result = await pool.query(
        `SELECT a.id, a.actor_user_id, a.action, a.entity_type,
            a.entity_id, a.request_id, host(a.ip_address) AS ip_address,
            a.created_at, u.full_name AS actor_name, u.role AS actor_role
        ${source}
        ORDER BY a.created_at DESC, a.id DESC
        LIMIT $${values.length + 1} OFFSET $${values.length + 2}`,
        [...values, limit, (page - 1) * limit]
    );

    return {
        items: result.rows.map(mapAuditLog),
        total: Number(countResult.rows[0].total),
        page,
        limit
    };
};

const findById = async (auditId) => {
    const result = await pool.query(
        `SELECT a.*, u.full_name AS actor_name, u.role AS actor_role
        FROM public.audit_logs a
        LEFT JOIN public.users u ON u.id = a.actor_user_id
        WHERE a.id = $1`,
        [auditId]
    );

    return result.rows.length
        ? mapAuditLog(result.rows[0])
        : null;
};

module.exports = {
    create,
    findAll,
    findById
};