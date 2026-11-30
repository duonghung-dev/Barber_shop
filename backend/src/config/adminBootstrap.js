
const { randomBytes, scrypt } = require("node:crypto");
const { promisify } = require("node:util");

const authRepository = require("../modules/auth/auth.repository");

const scryptAsync = promisify(scrypt);

const hashPassword = async (password) => {
    const salt = randomBytes(16).toString("hex");

    const derivedKey = await scryptAsync(
        password,
        salt,
        64
    );

    return `scrypt$${salt}$${derivedKey.toString("hex")}`;
};

const getAdminConfig = () => {
    const fullName = process.env.ADMIN_FULL_NAME;
    const email = process.env.ADMIN_EMAIL;
    const password = process.env.ADMIN_PASSWORD;

    const isConfigured = [
        fullName,
        email,
        password
    ].some((value) => {
        return typeof value === "string" && value.length > 0;
    });

    if (!isConfigured) {
        return null;
    }

    if (
        typeof fullName !== "string" ||
        fullName.trim().length === 0
    ) {
        throw new Error("ADMIN_FULL_NAME is required");
    }

    if (
        typeof email !== "string" ||
        !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email.trim())
    ) {
        throw new Error("ADMIN_EMAIL is invalid");
    }

    if (
        typeof password !== "string" ||
        password.length < 12 ||
        password.trim().length === 0
    ) {
        throw new Error(
            "ADMIN_PASSWORD must contain at least 12 characters"
        );
    }

    return {
        fullName: fullName.trim(),
        email: email.trim().toLowerCase(),
        password
    };
};

const bootstrapAdmin = async () => {
    const adminConfig = getAdminConfig();

    if (!adminConfig) {
        return {
            status: "skipped",
            reason: "Admin bootstrap is not configured"
        };
    }

    const existingUser = await authRepository.findByEmail(
        adminConfig.email
    );

    if (existingUser) {
        if (existingUser.role !== "ADMIN") {
            throw new Error(
                "ADMIN_EMAIL belongs to a non-admin account"
            );
        }

        return {
            status: "existing",
            adminId: existingUser.id
        };
    }

    const passwordHash = await hashPassword(
        adminConfig.password
    );

    const admin = await authRepository.createAdminAccount({
        fullName: adminConfig.fullName,
        email: adminConfig.email,
        passwordHash
    });

    return {
        status: "created",
        adminId: admin.id
    };
};

module.exports = {
    bootstrapAdmin
};
