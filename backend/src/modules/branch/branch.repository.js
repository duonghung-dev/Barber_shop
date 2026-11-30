const { randomUUID } = require("node:crypto");
const pool = require("../../config/db");

const UUID_REGEX =
    /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

const BRANCH_COLUMNS = `
    id,
    name,
    address,
    phone_number,
    LEFT(opening_time::text, 5) AS opening_time,
    LEFT(closing_time::text, 5) AS closing_time,
    image_url,
    description,
    status,
    created_at,
    updated_at
`;

const EDITABLE_FIELDS = {
    name: "name",
    address: "address",
    phoneNumber: "phone_number",
    openingTime: "opening_time",
    closingTime: "closing_time",
    imageUrl: "image_url",
    description: "description"
};

const normalizeId = (id) => {
    if (typeof id !== "string") {
        return null;
    }

    const value = id.trim();

    return UUID_REGEX.test(value) ? value : null;
};

const mapBranch = (row) => {
    if (!row) {
        return null;
    }

    return {
        id: row.id,
        name: row.name,
        address: row.address,
        phoneNumber: row.phone_number,
        openingTime: row.opening_time,
        closingTime: row.closing_time,
        imageUrl: row.image_url,
        description: row.description,
        status: row.status,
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

const findBranchForUpdate = async (client, id) => {
    const result = await client.query(
        `SELECT ${BRANCH_COLUMNS}
         FROM public.branches
         WHERE id = $1
         FOR UPDATE`,
        [id]
    );

    return mapBranch(result.rows[0]);
};

const toAuditBranch = (branch) => {
    if (!branch) return null;

    return {
        id: branch.id,
        name: branch.name,
        openingTime: branch.openingTime,
        closingTime: branch.closingTime,
        status: branch.status
    };
};

const recordBranchAudit = async (client, action, before, after, auditContext) => {
    const auditService = require("../audit/audit.service");

    await auditService.recordAuditLog({
        actorUserId: auditContext.actorUserId ?? null,
        action,
        entityType: "branches",
        entityId: after.id,
        beforeData: toAuditBranch(before),
        afterData: toAuditBranch(after),
        requestId: auditContext.requestId ?? randomUUID(),
        ipAddress: auditContext.ipAddress ?? null
    }, client);
};

const findAll = async ({ includeInactive = false } = {}) => {
    const result = await pool.query(
        `
        SELECT ${BRANCH_COLUMNS}
        FROM public.branches
        WHERE ($1::boolean OR status = 'ACTIVE')
        ORDER BY created_at ASC, id ASC
        `,
        [Boolean(includeInactive)]
    );

    return result.rows.map(mapBranch);
};

const findById = async (id, { includeInactive = false } = {}) => {
    const normalizedId = normalizeId(id);

    if (!normalizedId) {
        return null;
    }

    const result = await pool.query(
        `
        SELECT ${BRANCH_COLUMNS}
        FROM public.branches
        WHERE id = $1
          AND ($2::boolean OR status = 'ACTIVE')
        `,
        [normalizedId, Boolean(includeInactive)]
    );

    return mapBranch(result.rows[0]);
};

const createBranch = async ({
    name,
    address,
    phoneNumber,
    openingTime,
    closingTime,
    imageUrl,
    description
}, auditContext = {}) => {
    return withTransaction(async (client) => {
        const result = await client.query(
            `
            INSERT INTO public.branches (
                name,
                address,
                phone_number,
                opening_time,
                closing_time,
                image_url,
                description
            )
            VALUES ($1, $2, $3, $4, $5, $6, $7)
            RETURNING ${BRANCH_COLUMNS}
            `,
            [
                name,
                address,
                phoneNumber ?? null,
                openingTime,
                closingTime,
                imageUrl ?? null,
                description ?? null
            ]
        );

        const branch = mapBranch(result.rows[0]);

        await recordBranchAudit(
            client, "BRANCH_CREATED", null, branch, auditContext
        );

        return branch;
    });
};

const updateBranch = async (id, payload, auditContext = {}) => {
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
        const before = await findBranchForUpdate(client, normalizedId);
        if (!before) return null;

        const result = await client.query(
            `
            UPDATE public.branches
            SET ${assignments.join(", ")}
            WHERE id = $${values.length}
            RETURNING ${BRANCH_COLUMNS}
            `,
            values
        );

        const after = mapBranch(result.rows[0]);
        if (!after) return null;

        const changed = Object.keys(EDITABLE_FIELDS).some(
            (field) => before[field] !== after[field]
        );

        if (changed) {
            await recordBranchAudit(
                client, "BRANCH_UPDATED", before, after, auditContext
            );
        }

        return after;
    });
};

const changeBranchStatus = async (id, status, auditContext = {}) => {
    const normalizedId = normalizeId(id);

    if (
        !normalizedId ||
        !["ACTIVE", "INACTIVE"].includes(status)
    ) {
        return null;
    }

    return withTransaction(async (client) => {
        const before = await findBranchForUpdate(client, normalizedId);
        if (!before) return null;

        const result = await client.query(
            `
            UPDATE public.branches
            SET status = $2,
                updated_at = NOW()
            WHERE id = $1
            RETURNING ${BRANCH_COLUMNS}
            `,
            [normalizedId, status]
        );

        const after = mapBranch(result.rows[0]);
        if (!after) return null;

        if (before.status !== after.status) {
            await recordBranchAudit(
                client, "BRANCH_STATUS_CHANGED", before, after, auditContext
            );
        }

        return after;
    });
};

module.exports = {
    findAll,
    findById,
    createBranch,
    updateBranch,
    changeBranchStatus
};