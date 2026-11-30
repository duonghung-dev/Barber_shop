
const { timingSafeEqual, randomUUID } = require("node:crypto");

const pool = require("../../config/db");

const pendingBarberAccountIds = new Set();

const UUID_REGEX = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

const ROLES = ["CUSTOMER", "BARBER", "ADMIN"];

const USER_STATUSES = ["ACTIVE", "INACTIVE"];

const OTP_MAX_ATTEMPTS = 5;

const USER_FIELDS = `*, TO_CHAR(birth_date, 'YYYY-MM-DD') AS birth_date_string`;

const normalizeEmail = (email) => {
    return typeof email === "string" ? email.trim().toLowerCase() : "";
};

const normalizeId = (id) => {
    if (typeof id !== "string") return null;
    const value = id.trim().toLowerCase();
    return UUID_REGEX.test(value) ? value : null;
};

const createHttpError = (statusCode, message) => {
    const error = new Error(message);
    error.statusCode = statusCode;
    return error;
};

const isValidTokenHash = (value) => {
    return typeof value === "string" && /^[0-9a-f]{64}$/.test(value);
};

const isValidPasswordHash = (value) => {
    return typeof value === "string" &&
        /^scrypt\$[0-9a-f]{32}\$[0-9a-f]{128}$/.test(value);
};

const compareTokenHashes = (firstHash, secondHash) => {
    if (!isValidTokenHash(firstHash) || !isValidTokenHash(secondHash)) return false;
    return timingSafeEqual(Buffer.from(firstHash, "hex"), Buffer.from(secondHash, "hex"));
};

const toISOString = (value) => value == null ? null : new Date(value).toISOString();

const toMilliseconds = (value) => value == null ? null : new Date(value).getTime();

const mapUser = (row) => {
    if (!row) return null;
    return {
        id: row.id,
        fullName: row.full_name,
        email: row.email,
        phoneNumber: row.phone_number,
        birthDate: row.birth_date_string,
        address: row.address,
        passwordHash: row.password_hash,
        role: row.role,
        status: row.status,
        tokenVersion: row.token_version,
        passwordSetupRequired: row.password_setup_required,
        createdAt: toISOString(row.created_at),
        updatedAt: toISOString(row.updated_at)
    };
};

const toPublicUser = (user) => {
    if (!user) return null;
    return {
        id: user.id,
        fullName: user.fullName,
        email: user.email,
        phoneNumber: user.phoneNumber,
        birthDate: user.birthDate,
        address: user.address,
        role: user.role,
        status: user.status,
        createdAt: user.createdAt,
        updatedAt: user.updatedAt
    };
};

const toAuditUser = (user) => ({
    id: user.id,
    fullName: user.fullName,
    role: user.role,
    status: user.status,
    passwordSetupRequired: user.passwordSetupRequired
});

const recordUserAudit = async (client, action, before, after, auditContext, fallbackActor = null) => {
    const auditService = require("../audit/audit.service");
    await auditService.recordAuditLog({
        actorUserId: auditContext.actorUserId ?? fallbackActor,
        action,
        entityType: "users",
        entityId: after.id,
        beforeData: toAuditUser(before),
        afterData: toAuditUser(after),
        requestId: auditContext.requestId ?? randomUUID(),
        ipAddress: auditContext.ipAddress ?? null
    }, client);
};

const mapPasswordReset = (row) => {
    if (!row) return null;
    return {
        email: row.email,
        otpHash: row.otp_hash,
        expiresAt: toMilliseconds(row.expires_at),
        resendAvailableAt: toMilliseconds(row.resend_available_at),
        failedAttempts: row.failed_attempts,
        verifiedAt: toMilliseconds(row.verified_at),
        resetTokenHash: row.reset_token_hash,
        resetTokenExpiresAt: toMilliseconds(row.reset_token_expires_at)
    };
};

const mapRefreshSession = (row) => {
    if (!row) return null;
    return {
        userId: row.user_id,
        tokenHash: row.token_hash,
        createdAt: toMilliseconds(row.created_at),
        expiresAt: toMilliseconds(row.expires_at)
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

const findByEmail = async (email) => {
    const result = await pool.query(
        `SELECT ${USER_FIELDS} FROM public.users WHERE email = $1`,
        [normalizeEmail(email)]
    );
    return mapUser(result.rows[0]);
};

const findById = async (id) => {
    const normalizedId = normalizeId(id);
    if (!normalizedId) return null;
    const result = await pool.query(
        `SELECT ${USER_FIELDS} FROM public.users WHERE id = $1`,
        [normalizedId]
    );
    return mapUser(result.rows[0]);
};

const findUserIdsByRole = async (role) => {
    if (typeof role !== "string") return [];
    const normalizedRole = role.trim().toUpperCase();
    if (!ROLES.includes(normalizedRole)) return [];
    const result = await pool.query(
        `SELECT id FROM public.users WHERE role = $1 ORDER BY created_at ASC, id ASC`,
        [normalizedRole]
    );
    return result.rows.map((row) => row.id);
};

const findCustomers = async ({ search = "", status = null, page = 1, limit = 20 } = {}) => {
    if (
        typeof search !== "string" ||
        !Number.isSafeInteger(page) || page < 1 ||
        !Number.isInteger(limit) || limit < 1 || limit > 100 ||
        (status !== null && !USER_STATUSES.includes(status))
    ) {
        throw createHttpError(400, "Invalid customer filters");
    }
    const keyword = search.trim().toLowerCase();
    const offset = (page - 1) * limit;
    if (!Number.isSafeInteger(offset)) {
        throw createHttpError(400, "Invalid customer filters");
    }
    const result = await pool.query(
        `WITH matched AS (
            SELECT ${USER_FIELDS} FROM public.users
            WHERE role = 'CUSTOMER'
              AND ($1::varchar IS NULL OR status = $1)
              AND (
                  $2::text = ''
                  OR STRPOS(LOWER(full_name), $2) > 0
                  OR STRPOS(LOWER(email), $2) > 0
                  OR STRPOS(LOWER(COALESCE(phone_number, '')), $2) > 0
              )
        ),
        page_rows AS (
            SELECT * FROM matched
            ORDER BY created_at DESC, id ASC
            LIMIT $3 OFFSET $4
        )
        SELECT totals.total, page_rows.*
        FROM (SELECT COUNT(*) AS total FROM matched) AS totals
        LEFT JOIN page_rows ON TRUE
        ORDER BY page_rows.created_at DESC, page_rows.id ASC`,
        [status, keyword, limit, offset]
    );
    const total = Number(result.rows[0]?.total ?? 0);
    return {
        customers: result.rows.filter((row) => row.id != null).map(mapUser).map(toPublicUser),
        total, page, limit,
        totalPages: Math.ceil(total / limit)
    };
};

const findCustomerById = async (customerId) => {
    const user = await findById(customerId);
    return !user || user.role !== "CUSTOMER" ? null : toPublicUser(user);
};

const updateUserProfile = async ({
    userId, fullName, phoneNumber, birthDate, address, auditContext = {}
}) => {
    const normalizedId = normalizeId(userId);
    if (!normalizedId) throw createHttpError(404, "User not found");
    const fields = {
        fullName: "full_name",
        phoneNumber: "phone_number",
        birthDate: "birth_date",
        address: "address"
    };
    const updates = { fullName, phoneNumber, birthDate, address };
    if (fullName !== undefined && (typeof fullName !== "string" || fullName.trim() === "")) {
        throw createHttpError(400, "Invalid full name");
    }
    const assignments = [];
    const values = [];
    for (const [field, column] of Object.entries(fields)) {
        const value = updates[field];
        if (value === undefined) continue;
        if (value !== null && typeof value !== "string") {
            throw createHttpError(400, `Invalid ${field}`);
        }
        values.push(typeof value === "string" ? value.trim() : value);
        assignments.push(`${column} = $${values.length}`);
    }
    if (!assignments.length) {
        throw createHttpError(400, "No profile fields provided");
    }
    values.push(normalizedId);
    return withTransaction(async (client) => {
        const currentResult = await client.query(
            `SELECT ${USER_FIELDS} FROM public.users WHERE id = $1 FOR UPDATE`,
            [normalizedId]
        );
        const currentUser = mapUser(currentResult.rows[0]);
        if (!currentUser) throw createHttpError(404, "User not found");
        const result = await client.query(
            `UPDATE public.users
             SET ${assignments.join(", ")}, updated_at = NOW()
             WHERE id = $${values.length}
             RETURNING ${USER_FIELDS}`,
            values
        );
        if (!result.rowCount) throw createHttpError(404, "User not found");
        const updatedUser = mapUser(result.rows[0]);
        if (Object.keys(fields).some(field => currentUser[field] !== updatedUser[field])) {
            await recordUserAudit(client, "USER_PROFILE_UPDATED", currentUser,
                updatedUser, auditContext, normalizedId);
        }
        return toPublicUser(updatedUser);
    });
};

const revokeAllRefreshSessionsForUser = async (userId, executor = pool) => {
    const normalizedId = normalizeId(userId);
    if (!normalizedId) return 0;
    const result = await executor.query(
        `DELETE FROM public.refresh_sessions WHERE user_id = $1`,
        [normalizedId]
    );
    return result.rowCount;
};

const updateUserPasswordHash = async ({ userId, passwordHash, auditContext = {} }) => {
    const normalizedId = normalizeId(userId);
    if (!normalizedId) throw createHttpError(404, "User not found");
    if (!isValidPasswordHash(passwordHash)) throw createHttpError(400, "Invalid password hash");
    return withTransaction(async (client) => {
        const currentResult = await client.query(
            `SELECT ${USER_FIELDS} FROM public.users WHERE id = $1 FOR UPDATE`,
            [normalizedId]
        );
        const currentUser = mapUser(currentResult.rows[0]);
        if (!currentUser) throw createHttpError(404, "User not found");
        const result = await client.query(
            `UPDATE public.users SET password_hash = $2,
                token_version = token_version + 1,
                password_setup_required = FALSE,
                updated_at = NOW()
             WHERE id = $1 RETURNING ${USER_FIELDS}`,
            [normalizedId, passwordHash]
        );
        if (!result.rowCount) throw createHttpError(404, "User not found");
        await revokeAllRefreshSessionsForUser(normalizedId, client);
        await recordUserAudit(client, "PASSWORD_CHANGED", currentUser,
            mapUser(result.rows[0]), auditContext, normalizedId);
        return true;
    });
};

const updateCustomerStatus = async ({ customerId, status, auditContext = {} }) => {
    const normalizedId = normalizeId(customerId);
    if (!normalizedId) throw createHttpError(404, "Customer not found");
    if (!USER_STATUSES.includes(status)) throw createHttpError(400, "Invalid customer status");
    return withTransaction(async (client) => {
        const currentResult = await client.query(
            `SELECT ${USER_FIELDS} FROM public.users
             WHERE id = $1 AND role = 'CUSTOMER' FOR UPDATE`,
            [normalizedId]
        );
        const currentUser = mapUser(currentResult.rows[0]);
        if (!currentUser) throw createHttpError(404, "Customer not found");
        if (currentUser.status === status) return toPublicUser(currentUser);
        const result = await client.query(
            `UPDATE public.users SET status = $2,
                token_version = token_version + 1, updated_at = NOW()
             WHERE id = $1 RETURNING ${USER_FIELDS}`,
            [normalizedId, status]
        );
        await revokeAllRefreshSessionsForUser(normalizedId, client);
        const updatedUser = mapUser(result.rows[0]);
        await recordUserAudit(client, "USER_STATUS_CHANGED", currentUser,
            updatedUser, auditContext);
        return toPublicUser(updatedUser);
    });
};

const createUser = async ({
    fullName, email, phoneNumber = null, birthDate = null, address = null,
    passwordHash, role, passwordSetupRequired = false
}) => {
    const normalizedEmail = normalizeEmail(email);
    if (typeof fullName !== "string" || fullName.trim() === "" ||
        normalizedEmail === "" || typeof passwordHash !== "string" ||
        passwordHash.trim() === "") {
        throw createHttpError(400, "Invalid user information");
    }
    if (!ROLES.includes(role)) throw createHttpError(400, "Invalid user role");
    try {
        const result = await pool.query(
            `INSERT INTO public.users (
                full_name, email, phone_number, birth_date, address,
                password_hash, role, password_setup_required
            ) VALUES ($1,$2,$3,$4,$5,$6,$7,$8) RETURNING ${USER_FIELDS}`,
            [fullName.trim(), normalizedEmail, phoneNumber, birthDate,
                address, passwordHash, role, passwordSetupRequired]
        );
        return mapUser(result.rows[0]);
    } catch (error) {
        if (error.code === "23505") throw createHttpError(409, "Email already exists");
        throw error;
    }
};

const createCustomer = async ({ fullName, email, phoneNumber, birthDate, address, passwordHash }) => {
    return createUser({ fullName, email, phoneNumber, birthDate, address, passwordHash, role: "CUSTOMER" });
};

const createBarberAccount = async ({ fullName, email, passwordHash }) => {
    const user = await createUser({
        fullName, email, passwordHash, role: "BARBER", passwordSetupRequired: true
    });
    pendingBarberAccountIds.add(user.id);
    return user;
};

const createAdminAccount = async ({ fullName, email, passwordHash }) => {
    return createUser({ fullName, email, passwordHash, role: "ADMIN" });
};

const confirmBarberAccountProvisioning = async ({ userId, email }) => {
    const normalizedId = normalizeId(userId);
    const normalizedEmail = normalizeEmail(email);
    if (!normalizedId || !pendingBarberAccountIds.has(normalizedId)) return false;
    const user = await findByEmail(normalizedEmail);
    if (!user || user.id !== normalizedId || user.role !== "BARBER") return false;
    return pendingBarberAccountIds.delete(normalizedId);
};

const rollbackBarberAccountProvisioning = async ({ userId, email }) => {
    const normalizedId = normalizeId(userId);
    const normalizedEmail = normalizeEmail(email);
    if (!normalizedId || !pendingBarberAccountIds.has(normalizedId)) return false;
    const result = await pool.query(
        `DELETE FROM public.users
         WHERE id = $1 AND email = $2 AND role = 'BARBER'
         AND password_setup_required = TRUE`,
        [normalizedId, normalizedEmail]
    );
    if (!result.rowCount) return false;
    pendingBarberAccountIds.delete(normalizedId);
    return true;
};

const findPasswordResetByEmail = async (email) => {
    const result = await pool.query(
        `SELECT * FROM public.password_reset_requests WHERE email = $1`,
        [normalizeEmail(email)]
    );
    return mapPasswordReset(result.rows[0]);
};

const savePasswordReset = async ({ email, otpHash, expiresAt, resendAvailableAt }) => {
    const result = await pool.query(
        `INSERT INTO public.password_reset_requests (
            email, otp_hash, expires_at, resend_available_at, failed_attempts
        ) VALUES ($1,$2,$3,$4,0)
        ON CONFLICT (email) DO UPDATE SET
            otp_hash = EXCLUDED.otp_hash,
            expires_at = EXCLUDED.expires_at,
            resend_available_at = EXCLUDED.resend_available_at,
            failed_attempts = 0, verified_at = NULL,
            reset_token_hash = NULL, reset_token_expires_at = NULL,
            updated_at = NOW()
        WHERE password_reset_requests.resend_available_at <= clock_timestamp()
        RETURNING *`,
        [normalizeEmail(email), otpHash, new Date(expiresAt), new Date(resendAvailableAt)]
    );
    return mapPasswordReset(result.rows[0]);
};

const incrementPasswordResetAttempts = async (email, expectedOtpHash = null) => {
    const result = await pool.query(
        `UPDATE public.password_reset_requests
         SET failed_attempts = failed_attempts + 1, updated_at = NOW()
         WHERE email = $1 AND verified_at IS NULL
         AND otp_hash IS NOT NULL AND expires_at > clock_timestamp()
         AND failed_attempts < $2
         AND ($3::varchar IS NULL OR otp_hash = $3) RETURNING *`,
        [normalizeEmail(email), OTP_MAX_ATTEMPTS, expectedOtpHash]
    );
    return mapPasswordReset(result.rows[0]);
};

const markPasswordResetVerified = async (
    email, resetTokenHash, resetTokenExpiresAt, expectedOtpHash = null
) => {
    if (!isValidTokenHash(resetTokenHash) || !Number.isFinite(resetTokenExpiresAt) ||
        resetTokenExpiresAt <= Date.now()) return null;
    const result = await pool.query(
        `UPDATE public.password_reset_requests
         SET verified_at = clock_timestamp(), otp_hash = NULL,
             reset_token_hash = $2, reset_token_expires_at = $3, updated_at = NOW()
         WHERE email = $1 AND verified_at IS NULL
         AND otp_hash IS NOT NULL AND expires_at > clock_timestamp()
         AND failed_attempts < $4
         AND ($5::varchar IS NULL OR otp_hash = $5) RETURNING *`,
        [normalizeEmail(email), resetTokenHash, new Date(resetTokenExpiresAt),
            OTP_MAX_ATTEMPTS, expectedOtpHash]
    );
    return mapPasswordReset(result.rows[0]);
};

const deletePasswordReset = async (email, expectedOtpHash = null) => {
    const result = await pool.query(
        `DELETE FROM public.password_reset_requests
         WHERE email = $1 AND ($2::varchar IS NULL OR otp_hash = $2)`,
        [normalizeEmail(email), expectedOtpHash]
    );
    return result.rowCount > 0;
};

const resetPasswordWithToken = async ({
    email, resetTokenHash, passwordHash, auditContext = {}
}) => {
    if (!isValidTokenHash(resetTokenHash) || !isValidPasswordHash(passwordHash)) return false;
    const normalizedEmail = normalizeEmail(email);
    return withTransaction(async (client) => {
        const userResult = await client.query(
            `SELECT id, role, status, password_setup_required
             FROM public.users WHERE email = $1 FOR UPDATE`,
            [normalizedEmail]
        );
        const user = userResult.rows[0];
        if (!user) return false;
        const resetResult = await client.query(
            `SELECT * FROM public.password_reset_requests WHERE email = $1 FOR UPDATE`,
            [normalizedEmail]
        );
        const request = mapPasswordReset(resetResult.rows[0]);
        if (!request || request.verifiedAt === null || request.otpHash !== null ||
            !Number.isFinite(request.resetTokenExpiresAt) ||
            request.resetTokenExpiresAt <= Date.now() ||
            !compareTokenHashes(request.resetTokenHash, resetTokenHash)) return false;
        await client.query(
            `UPDATE public.users SET password_hash = $2,
                token_version = token_version + 1,
                password_setup_required = FALSE, updated_at = NOW()
             WHERE id = $1`,
            [user.id, passwordHash]
        );
        await client.query(
            `DELETE FROM public.password_reset_requests WHERE email = $1`,
            [normalizedEmail]
        );
        await revokeAllRefreshSessionsForUser(user.id, client);
        const auditService = require("../audit/audit.service");
        await auditService.recordAuditLog({
            actorUserId: user.id,
            action: "PASSWORD_RESET",
            entityType: "users",
            entityId: user.id,
            beforeData: {
                id: user.id,
                role: user.role,
                status: user.status,
                passwordSetupRequired: user.password_setup_required
            },
            afterData: {
                id: user.id,
                role: user.role,
                status: user.status,
                passwordSetupRequired: false
            },
            requestId: auditContext.requestId ?? randomUUID(),
            ipAddress: auditContext.ipAddress ?? null
        }, client);
        return true;
    });
};

const createRefreshSession = async ({ userId, tokenHash, expiresAt, expectedTokenVersion }) => {
    const normalizedId = normalizeId(userId);
    if (!normalizedId || !isValidTokenHash(tokenHash) ||
        !Number.isFinite(expiresAt) || expiresAt <= Date.now()) {
        throw createHttpError(400, "Invalid refresh session information");
    }
    return withTransaction(async (client) => {
        const userResult = await client.query(
            `SELECT id, status, token_version FROM public.users WHERE id = $1 FOR UPDATE`,
            [normalizedId]
        );
        const user = userResult.rows[0];
        if (!user) throw createHttpError(404, "User not found");
        if (user.status !== "ACTIVE") throw createHttpError(403, "User account is inactive");
        if (expectedTokenVersion !== undefined && user.token_version !== expectedTokenVersion) {
            throw createHttpError(401, "User credentials have changed");
        }
        const result = await client.query(
            `INSERT INTO public.refresh_sessions (user_id, token_hash, expires_at)
             VALUES ($1,$2,$3) ON CONFLICT (token_hash) DO NOTHING RETURNING *`,
            [normalizedId, tokenHash, new Date(expiresAt)]
        );
        if (!result.rowCount) throw createHttpError(409, "Refresh session already exists");
        return mapRefreshSession(result.rows[0]);
    });
};

const rotateRefreshSession = async ({ oldTokenHash, newTokenHash, expiresAt }) => {
    if (!isValidTokenHash(oldTokenHash) || !isValidTokenHash(newTokenHash) ||
        oldTokenHash === newTokenHash ||
        !Number.isFinite(expiresAt) || expiresAt <= Date.now()) return null;
    return withTransaction(async (client) => {
        const ownerResult = await client.query(
            `SELECT user_id FROM public.refresh_sessions WHERE token_hash = $1`,
            [oldTokenHash]
        );
        const owner = ownerResult.rows[0];
        if (!owner) return null;
        const userResult = await client.query(
            `SELECT id, status, token_version FROM public.users WHERE id = $1 FOR UPDATE`,
            [owner.user_id]
        );
        const user = userResult.rows[0];
        if (!user) return null;
        const sessionResult = await client.query(
            `SELECT * FROM public.refresh_sessions
             WHERE token_hash = $1 AND user_id = $2 FOR UPDATE`,
            [oldTokenHash, user.id]
        );
        const oldSession = sessionResult.rows[0];
        if (!oldSession) return null;
        if (oldSession.revoked_at !== null ||
            toMilliseconds(oldSession.expires_at) <= Date.now() ||
            user.status !== "ACTIVE") {
            await client.query(
                `DELETE FROM public.refresh_sessions WHERE id = $1`,
                [oldSession.id]
            );
            return null;
        }
        const newSessionResult = await client.query(
            `INSERT INTO public.refresh_sessions (user_id, token_hash, expires_at)
             VALUES ($1,$2,$3) ON CONFLICT (token_hash) DO NOTHING RETURNING *`,
            [user.id, newTokenHash, new Date(expiresAt)]
        );
        if (!newSessionResult.rowCount) return null;
        await client.query(
            `DELETE FROM public.refresh_sessions WHERE id = $1`,
            [oldSession.id]
        );
        return {
            ...mapRefreshSession(newSessionResult.rows[0]),
            tokenVersion: user.token_version
        };
    });
};

const revokeRefreshSession = async (tokenHash) => {
    if (!isValidTokenHash(tokenHash)) return false;
    const result = await pool.query(
        `DELETE FROM public.refresh_sessions WHERE token_hash = $1`,
        [tokenHash]
    );
    return result.rowCount > 0;
};

module.exports = {
    findByEmail,
    findById,
    findUserIdsByRole,
    findCustomers,
    findCustomerById,
    updateUserProfile,
    updateUserPasswordHash,
    updateCustomerStatus,
    createCustomer,
    createBarberAccount,
    createAdminAccount,
    confirmBarberAccountProvisioning,
    rollbackBarberAccountProvisioning,
    findPasswordResetByEmail,
    savePasswordReset,
    incrementPasswordResetAttempts,
    markPasswordResetVerified,
    deletePasswordReset,
    resetPasswordWithToken,
    createRefreshSession,
    rotateRefreshSession,
    revokeRefreshSession,
    revokeAllRefreshSessionsForUser
};
