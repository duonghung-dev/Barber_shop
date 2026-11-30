const { randomUUID } = require("node:crypto");
const pool = require("../../config/db");

const UUID_REGEX =
    /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

const SERVICE_COLUMNS = `
    id, name, description, duration_minutes, price,
    image_url, status, created_at, updated_at
`;

const EDITABLE_FIELDS = {
    name: "name",
    description: "description",
    durationMinutes: "duration_minutes",
    price: "price",
    imageUrl: "image_url"
};

const normalizeId = (id) => {
    if (typeof id !== "string") {
        return null;
    }

    const value = id.trim();
    return UUID_REGEX.test(value) ? value : null;
};

const mapService = (row) => {
    if (!row) {
        return null;
    }

    return {
        id: row.id,
        name: row.name,
        description: row.description,
        durationMinutes: row.duration_minutes,
        price: Number(row.price),
        imageUrl: row.image_url,
        status: row.status,
        createdAt: new Date(row.created_at).toISOString(),
        updatedAt: new Date(row.updated_at).toISOString()
    };
};

const handleWriteError = (error) => {
    if (error.code === "23505") {
        const conflict = new Error("Service name already exists");
        conflict.statusCode = 409;
        throw conflict;
    }

    throw error;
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

const findServiceForUpdate = async (client, id) => {
    const result = await client.query(
        `SELECT ${SERVICE_COLUMNS}
         FROM public.services
         WHERE id = $1
         FOR UPDATE`,
        [id]
    );

    return mapService(result.rows[0]);
};

const toAuditService = (service) => {
    if (!service) return null;

    return {
        id: service.id,
        name: service.name,
        price: service.price,
        durationMinutes: service.durationMinutes,
        status: service.status
    };
};

const recordServiceAudit = async (client, action, before, after, auditContext) => {
    const auditService = require("../audit/audit.service");

    await auditService.recordAuditLog({
        actorUserId: auditContext.actorUserId ?? null,
        action,
        entityType: "services",
        entityId: after.id,
        beforeData: toAuditService(before),
        afterData: toAuditService(after),
        requestId: auditContext.requestId ?? randomUUID(),
        ipAddress: auditContext.ipAddress ?? null
    }, client);
};

const findAll = async ({ includeInactive = false } = {}) => {
    const result = await pool.query(
        `
        SELECT ${SERVICE_COLUMNS}
        FROM public.services
        WHERE ($1::boolean OR status = 'ACTIVE')
        ORDER BY created_at ASC, id ASC
        `,
        [Boolean(includeInactive)]
    );

    return result.rows.map(mapService);
};

const findById = async (id, { includeInactive = false } = {}) => {
    const normalizedId = normalizeId(id);

    if (!normalizedId) {
        return null;
    }

    const result = await pool.query(
        `
        SELECT ${SERVICE_COLUMNS}
        FROM public.services
        WHERE id = $1
          AND ($2::boolean OR status = 'ACTIVE')
        `,
        [normalizedId, Boolean(includeInactive)]
    );

    return mapService(result.rows[0]);
};

const findByName = async (name) => {
    if (typeof name !== "string" || name.trim() === "") {
        return null;
    }

    const result = await pool.query(
        `
        SELECT ${SERVICE_COLUMNS}
        FROM public.services
        WHERE LOWER(name) = LOWER($1)
        ORDER BY created_at ASC, id ASC
        LIMIT 1
        `,
        [name.trim()]
    );

    return mapService(result.rows[0]);
};

const createService = async ({
    name,
    description,
    durationMinutes,
    price,
    imageUrl
}, auditContext = {}) => {
    return withTransaction(async (client) => {
        let result;

        try {
            result = await client.query(
                `INSERT INTO public.services (
                    name, description, duration_minutes,
                    price, image_url
                )
                VALUES ($1, $2, $3, $4, $5)
                RETURNING ${SERVICE_COLUMNS}`,
                [
                    name,
                    description ?? null,
                    durationMinutes,
                    price,
                    imageUrl ?? null
                ]
            );
        } catch (error) {
            handleWriteError(error);
        }

        const service = mapService(result.rows[0]);

        await recordServiceAudit(
            client,
            "SERVICE_CREATED",
            null,
            service,
            auditContext
        );

        return service;
    });
};

const updateService = async (id, payload, auditContext = {}) => {
    const normalizedId = normalizeId(id);

    if (
        !normalizedId ||
        !payload ||
        typeof payload !== "object" ||
        Array.isArray(payload)
    ) {
        return null;
    }

    const assignments = [];
    const values = [];

    for (const [field, column] of Object.entries(EDITABLE_FIELDS)) {
        if (Object.hasOwn(payload, field)) {
            values.push(payload[field]);
            assignments.push(`${column} = $${values.length}`);
        }
    }

    assignments.push("updated_at = NOW()");
    values.push(normalizedId);

    return withTransaction(async (client) => {
        const before = await findServiceForUpdate(
            client,
            normalizedId
        );

        if (!before) return null;

        let result;

        try {
            result = await client.query(
                `UPDATE public.services
                 SET ${assignments.join(", ")}
                 WHERE id = $${values.length}
                 RETURNING ${SERVICE_COLUMNS}`,
                values
            );
        } catch (error) {
            handleWriteError(error);
        }

        const after = mapService(result.rows[0]);

        if (!after) return null;

        const changed = Object.keys(EDITABLE_FIELDS).some(
            (field) => before[field] !== after[field]
        );

        if (changed) {
            await recordServiceAudit(
                client,
                "SERVICE_UPDATED",
                before,
                after,
                auditContext
            );
        }

        return after;
    });
};

const changeServiceStatus = async (id, status, auditContext = {}) => {
    const normalizedId = normalizeId(id);

    if (
        !normalizedId ||
        !["ACTIVE", "INACTIVE"].includes(status)
    ) {
        return null;
    }

    return withTransaction(async (client) => {
        const before = await findServiceForUpdate(
            client,
            normalizedId
        );

        if (!before) return null;

        const result = await client.query(
            `UPDATE public.services
             SET status = $2::varchar,
                 updated_at = CASE
                     WHEN status = $2::varchar THEN updated_at
                     ELSE NOW()
                 END
             WHERE id = $1
             RETURNING ${SERVICE_COLUMNS}`,
            [normalizedId, status]
        );

        const after = mapService(result.rows[0]);

        if (!after) return null;

        if (before.status !== after.status) {
            await recordServiceAudit(
                client,
                "SERVICE_STATUS_CHANGED",
                before,
                after,
                auditContext
            );
        }

        return after;
    });
};

module.exports = {
    findAll,
    findById,
    findByName,
    createService,
    updateService,
    changeServiceStatus
};