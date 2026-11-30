const { randomUUID } = require("node:crypto");
const pool = require("../../config/db");
const barberRepository = require("./barber.repository");

const createHttpError = (statusCode, message) => {
    const error = new Error(message);
    error.statusCode = statusCode;
    return error;
};

const createLinkedAccount = async (
    barberId,
    { email, passwordHash },
    auditContext = {}
) => {
    const client = await pool.connect();
    let destroyClient = false;

    try {
        await client.query("BEGIN");

        const barberResult = await client.query(
            `SELECT id, name, user_id
             FROM public.barbers
             WHERE id = $1::uuid
             FOR UPDATE`,
            [barberId]
        );

        const barber = barberResult.rows[0];

        if (!barber) {
            throw createHttpError(404, "Barber not found");
        }

        if (barber.user_id !== null) {
            throw createHttpError(
                409,
                "Barber already has a linked account"
            );
        }

        const userResult = await client.query(
            `INSERT INTO public.users (
                full_name,
                email,
                password_hash,
                role,
                status,
                token_version,
                password_setup_required
             )
             VALUES ($1, $2, $3, 'BARBER', 'ACTIVE', 0, TRUE)
             ON CONFLICT DO NOTHING
             RETURNING
                id,
                full_name,
                email,
                role,
                password_setup_required`,
            [
                barber.name.trim(),
                email,
                passwordHash
            ]
        );

        const user = userResult.rows[0];

        if (!user) {
            throw createHttpError(
                409,
                "Email already exists"
            );
        }

        const linkedBarber = await barberRepository.linkBarberUser(
            barberId,
            user.id,
            { client }
        );

        if (!linkedBarber || linkedBarber.userId !== user.id) {
            throw createHttpError(
                500,
                "Barber account could not be linked"
            );
        }

        const auditService = require("../audit/audit.service");

        await auditService.recordAuditLog({
            actorUserId: auditContext.actorUserId ?? null,
            action: "BARBER_ACCOUNT_CREATED",
            entityType: "barbers",
            entityId: linkedBarber.id,
            beforeData: {
                id: barber.id,
                userId: barber.user_id
            },
            afterData: {
                id: linkedBarber.id,
                userId: user.id
            },
            requestId: auditContext.requestId ?? randomUUID(),
            ipAddress: auditContext.ipAddress ?? null
        }, client);

        await client.query("COMMIT");

        return {
            barberId: linkedBarber.id,
            userId: user.id,
            fullName: user.full_name,
            email: user.email,
            role: user.role,
            passwordSetupRequired: user.password_setup_required
        };
    } catch (error) {
        try {
            await client.query("ROLLBACK");
        } catch (rollbackError) {
            destroyClient = true;

            console.error(
                "Barber account rollback failed",
                rollbackError.code
            );
        }

        throw error;
    } finally {
        client.release(destroyClient);
    }
};

module.exports = {
    createLinkedAccount
};