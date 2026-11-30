const { randomUUID } = require("node:crypto");
const pool = require("../../config/db");

const UUID_REGEX =
    /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

const BARBER_COLUMNS = `
    b.*,
    ARRAY(
        SELECT bs.service_id
        FROM public.barber_services bs
        WHERE bs.barber_id = b.id
        ORDER BY bs.assigned_at, bs.service_id
    ) AS service_ids
`;

const EDITABLE_FIELDS = {
    branchId: "branch_id",
    name: "name",
    bio: "bio",
    experienceYears: "experience_years",
    imageUrl: "image_url"
};

const normalizeId = (id) => {
    if (typeof id !== "string") return null;

    const value = id.trim().toLowerCase();

    return UUID_REGEX.test(value) ? value : null;
};

const mapBarber = (row) => {
    if (!row) return null;

    return {
        id: row.id,
        userId: row.user_id,
        branchId: row.branch_id,
        name: row.name,
        bio: row.bio,
        experienceYears: row.experience_years,
        imageUrl: row.image_url,
        serviceIds: row.service_ids ?? [],
        status: row.status,
        createdAt: new Date(row.created_at).toISOString(),
        updatedAt: new Date(row.updated_at).toISOString()
    };
};

const withTransaction = async (
    work,
    existingClient = null
) => {
    if (existingClient) return work(existingClient);

    const client = await pool.connect();

    try {
        await client.query("BEGIN");

        const result = await work(client);

        await client.query("COMMIT");

        return result;
    } catch (error) {
        await client.query("ROLLBACK");

        throw error;
    } finally {
        client.release();
    }
};

const findBarberForUpdate = async (client, id) => {
    const locked = await client.query(
        `SELECT id FROM public.barbers
         WHERE id = $1::uuid FOR UPDATE`,
        [id]
    );

    if (!locked.rowCount) return null;

    return findById(id, { includeInactive: true, client });
};

const toAuditBarber = (barber) => barber ? {
    id: barber.id,
    userId: barber.userId,
    branchId: barber.branchId,
    experienceYears: barber.experienceYears,
    status: barber.status
} : null;

const recordBarberAudit = async (client, action, before, after, auditContext) => {
    const auditService = require("../audit/audit.service");

    await auditService.recordAuditLog({
        actorUserId: auditContext.actorUserId ?? null,
        action,
        entityType: "barbers",
        entityId: after.id,
        beforeData: toAuditBarber(before),
        afterData: toAuditBarber(after),
        requestId: auditContext.requestId ?? randomUUID(),
        ipAddress: auditContext.ipAddress ?? null
    }, client);
};

const recordBarberServiceAudit = async (client, barberId, serviceId, added, auditContext) => {
    const auditService = require("../audit/audit.service");
    const relation = { barberId, serviceId };

    await auditService.recordAuditLog({
        actorUserId: auditContext.actorUserId ?? null,
        action: added ? "BARBER_SERVICE_ADDED" : "BARBER_SERVICE_REMOVED",
        entityType: "barber_services",
        entityId: barberId,
        beforeData: added ? null : relation,
        afterData: added ? relation : null,
        requestId: auditContext.requestId,
        ipAddress: auditContext.ipAddress ?? null
    }, client);
};

const findAll = async ({
    includeInactive = false
} = {}) => {
    const result = await pool.query(
        `SELECT ${BARBER_COLUMNS}
         FROM public.barbers b
         WHERE ($1::boolean OR b.status = 'ACTIVE')
         ORDER BY b.created_at, b.id`,
        [Boolean(includeInactive)]
    );

    return result.rows.map(mapBarber);
};

const findById = async (id, {
    includeInactive = false,
    client = pool
} = {}) => {
    const normalizedId = normalizeId(id);

    if (!normalizedId) return null;

    const result = await client.query(
        `SELECT ${BARBER_COLUMNS}
         FROM public.barbers b
         WHERE b.id = $1::uuid
           AND ($2::boolean OR b.status = 'ACTIVE')`,
        [normalizedId, Boolean(includeInactive)]
    );

    return mapBarber(result.rows[0]);
};

const findByUserId = async (userId) => {
    const normalizedId = normalizeId(userId);

    if (!normalizedId) return null;

    const result = await pool.query(
        `SELECT ${BARBER_COLUMNS}
         FROM public.barbers b
         WHERE b.user_id = $1::uuid`,
        [normalizedId]
    );

    return mapBarber(result.rows[0]);
};

const createBarber = async ({
    branchId,
    name,
    bio,
    experienceYears,
    imageUrl
}, auditContext = {}) => {
    return withTransaction(async (client) => {
        const result = await client.query(
            `INSERT INTO public.barbers (
                branch_id,
                name,
                bio,
                experience_years,
                image_url
             )
             VALUES ($1, $2, $3, $4, $5)
             RETURNING id`,
            [
                branchId,
                name,
                bio ?? null,
                experienceYears ?? 0,
                imageUrl ?? null
            ]
        );

        const after = await findById(result.rows[0].id, {
            includeInactive: true,
            client
        });

        await recordBarberAudit(
            client, "BARBER_CREATED", null, after, auditContext
        );

        return after;
    });
};

const updateBarber = async (id, payload, auditContext = {}) => {
    const { actorUserId = null } = auditContext;
    const normalizedId = normalizeId(id);

    if (
        !normalizedId ||
        !payload ||
        typeof payload !== "object" ||
        Array.isArray(payload)
    ) {
        return null;
    }

    return withTransaction(async (client) => {
        const before = await findBarberForUpdate(
            client,
            normalizedId
        );

        if (!before) return null;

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

        const result = await client.query(
            `UPDATE public.barbers
             SET ${assignments.join(", ")}
             WHERE id = $${values.length}::uuid
             RETURNING branch_id`,
            values
        );

        const oldBranchId = before.branchId;
        const newBranchId = result.rows[0].branch_id;

        if (oldBranchId !== newBranchId) {
            await client.query(
                `INSERT INTO public.barber_branch_history (
                    barber_id,
                    old_branch_id,
                    new_branch_id,
                    changed_by_user_id
                 )
                 VALUES ($1, $2, $3, $4)`,
                [
                    normalizedId,
                    oldBranchId,
                    newBranchId,
                    actorUserId
                ]
            );
        }

        const after = await findById(normalizedId, {
            includeInactive: true,
            client
        });

        if (Object.keys(EDITABLE_FIELDS).some(field => before[field] !== after[field])) {
            await recordBarberAudit(
                client,
                "BARBER_UPDATED",
                before,
                after,
                auditContext
            );
        }

        return after;
    });
};

const changeBarberStatus = async (id, status, auditContext = {}) => {
    const normalizedId = normalizeId(id);

    if (
        !normalizedId ||
        !["ACTIVE", "INACTIVE"].includes(status)
    ) {
        return null;
    }

    return withTransaction(async (client) => {
        const before = await findBarberForUpdate(
            client,
            normalizedId
        );

        if (!before) return null;

        const result = await client.query(
            `UPDATE public.barbers
             SET status = $2::varchar,
                 updated_at = CASE
                     WHEN status = $2::varchar THEN updated_at
                     ELSE NOW()
                 END
             WHERE id = $1::uuid
             RETURNING id`,
            [normalizedId, status]
        );

        if (!result.rowCount) return null;

        const after = await findById(normalizedId, {
            includeInactive: true,
            client
        });

        if (before.status !== after.status) {
            await recordBarberAudit(
                client,
                "BARBER_STATUS_CHANGED",
                before,
                after,
                auditContext
            );
        }

        return after;
    });
};

const replaceBarberServices = async (id, serviceIds, auditContext = {}) => {
    const normalizedId = normalizeId(id);

    if (!normalizedId || !Array.isArray(serviceIds)) {
        return null;
    }

    const ids = [...new Set(serviceIds.map(normalizeId))];

    if (ids.includes(null)) return null;

    return withTransaction(async (client) => {
        const before = await findBarberForUpdate(
            client,
            normalizedId
        );

        if (!before) return null;

        await client.query(
            `DELETE FROM public.barber_services
             WHERE barber_id = $1::uuid
               AND NOT (service_id = ANY($2::uuid[]))`,
            [normalizedId, ids]
        );

        await client.query(
            `INSERT INTO public.barber_services (
                barber_id,
                service_id
             )
             SELECT $1::uuid, s.service_id
             FROM unnest($2::uuid[]) AS s(service_id)
             ON CONFLICT (barber_id, service_id) DO NOTHING`,
            [normalizedId, ids]
        );

        await client.query(
            `UPDATE public.barbers
             SET updated_at = NOW()
             WHERE id = $1::uuid`,
            [normalizedId]
        );

        const after = await findById(normalizedId, {
            includeInactive: true,
            client
        });

        const previousIds = new Set(before.serviceIds);
        const currentIds = new Set(after.serviceIds);

        const context = {
            ...auditContext,
            requestId: auditContext.requestId ?? randomUUID()
        };

        for (const serviceId of previousIds) {
            if (!currentIds.has(serviceId)) {
                await recordBarberServiceAudit(
                    client, normalizedId, serviceId, false, context
                );
            }
        }

        for (const serviceId of currentIds) {
            if (!previousIds.has(serviceId)) {
                await recordBarberServiceAudit(
                    client, normalizedId, serviceId, true, context
                );
            }
        }

        return after;
    });
};

const linkBarberUser = async (id, userId, {
    client = null
} = {}) => {
    const normalizedId = normalizeId(id);
    const normalizedUserId = normalizeId(userId);

    if (!normalizedId || !normalizedUserId) {
        return null;
    }

    try {
        return await withTransaction(async (db) => {
            const result = await db.query(
                `UPDATE public.barbers b
                 SET user_id = $2::uuid,
                     updated_at = CASE
                         WHEN b.user_id = $2::uuid THEN b.updated_at
                         ELSE NOW()
                     END
                 WHERE b.id = $1::uuid
                   AND (
                       b.user_id IS NULL
                       OR b.user_id = $2::uuid
                   )
                   AND EXISTS (
                       SELECT 1
                       FROM public.users u
                       WHERE u.id = $2::uuid
                         AND u.role = 'BARBER'
                   )
                   AND NOT EXISTS (
                       SELECT 1
                       FROM public.barbers other
                       WHERE other.user_id = $2::uuid
                         AND other.id <> b.id
                   )
                 RETURNING b.id`,
                [normalizedId, normalizedUserId]
            );

            if (!result.rowCount) return null;

            return findById(normalizedId, {
                includeInactive: true,
                client: db
            });
        }, client);
    } catch (error) {
        if (!client && error.code === "23505") {
            return null;
        }

        throw error;
    }
};

module.exports = {
    findAll,
    findById,
    findByUserId,
    createBarber,
    updateBarber,
    changeBarberStatus,
    replaceBarberServices,
    linkBarberUser
};