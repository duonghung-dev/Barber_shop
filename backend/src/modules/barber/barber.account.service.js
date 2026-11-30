const { randomBytes, scrypt } = require("node:crypto");
const { promisify } = require("node:util");

const barberAccountRepository = require("./barber.account.repository");

const {
    sendBarberAccountInvitation
} = require("../../utils/emailService");

const scryptAsync = promisify(scrypt);

const UUID_REGEX =
    /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

const EMAIL_REGEX = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

const provisioningBarberIds = new Set();

const createHttpError = (statusCode, message) => {
    const error = new Error(message);
    error.statusCode = statusCode;
    return error;
};

const generatePasswordHash = async () => {
    const temporaryPassword = randomBytes(32).toString("hex");
    const salt = randomBytes(16).toString("hex");

    const derivedKey = await scryptAsync(
        temporaryPassword,
        salt,
        64
    );

    return `scrypt$${salt}$${derivedKey.toString("hex")}`;
};

const createBarberAccount = async (barberId, payload, auditContext = {}) => {
    if (
        typeof barberId !== "string" ||
        !UUID_REGEX.test(barberId)
    ) {
        throw createHttpError(
            400,
            "Invalid barber ID"
        );
    }

    if (
        !payload ||
        typeof payload !== "object" ||
        Array.isArray(payload) ||
        typeof payload.email !== "string"
    ) {
        throw createHttpError(
            400,
            "A valid email address is required"
        );
    }

    const normalizedBarberId = barberId.toLowerCase();
    const email = payload.email.trim().toLowerCase();

    if (
        email.length > 255 ||
        email.includes("\0") ||
        !EMAIL_REGEX.test(email)
    ) {
        throw createHttpError(
            400,
            "A valid email address is required"
        );
    }

    if (provisioningBarberIds.has(normalizedBarberId)) {
        throw createHttpError(
            409,
            "Barber account provisioning is already in progress"
        );
    }

    provisioningBarberIds.add(normalizedBarberId);

    try {
        const passwordHash = await generatePasswordHash();

        const account = await barberAccountRepository.createLinkedAccount(
            normalizedBarberId,
            {
                email,
                passwordHash
            },
            auditContext
        );

        let invitationSent = false;

        try {
            await sendBarberAccountInvitation({
                to: account.email,
                fullName: account.fullName
            });

            invitationSent = true;
        } catch (error) {
            console.warn(
                "Barber account invitation could not be sent",
                {
                    barberId: account.barberId,
                    errorCode: error?.code ?? "UNKNOWN"
                }
            );
        }

        return {
            ...account,
            invitationSent
        };
    } finally {
        provisioningBarberIds.delete(normalizedBarberId);
    }
};

module.exports = {
    createBarberAccount
};