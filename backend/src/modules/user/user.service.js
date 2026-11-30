const {
    randomBytes,
    scrypt,
    timingSafeEqual
} = require("node:crypto");
const { promisify } = require("node:util");

const userRepository = require("./user.repository");
const bookingRepository = require("../booking/booking.repository");

const scryptAsync = promisify(scrypt);

const createHttpError = (statusCode, message) => {
    const error = new Error(message);
    error.statusCode = statusCode;
    return error;
};

const getActiveUser = async (userId) => {
    const user = await userRepository.findProfileByUserId(userId);

    if (!user) {
        throw createHttpError(401, "User account not found");
    }

    if (user.status !== "ACTIVE") {
        throw createHttpError(403, "User account is inactive");
    }

    if (!["CUSTOMER", "BARBER", "ADMIN"].includes(user.role)) {
        throw createHttpError(403, "User role is not allowed");
    }

    return user;
};

const getActiveAdmin = async (adminUserId) => {
    const admin = await getActiveUser(adminUserId);

    if (admin.role !== "ADMIN") {
        throw createHttpError(403, "Admin access is required");
    }

    return admin;
};

const verifyPassword = async (password, storedHash) => {
    if (
        typeof password !== "string" ||
        typeof storedHash !== "string"
    ) {
        return false;
    }

    const parts = storedHash.split("$");

    if (parts.length !== 3) {
        return false;
    }

    const [algorithm, salt, hash] = parts;

    if (
        algorithm !== "scrypt" ||
        !/^[0-9a-f]{32}$/.test(salt) ||
        !/^[0-9a-f]{128}$/.test(hash)
    ) {
        return false;
    }

    const storedKey = Buffer.from(hash, "hex");
    const derivedKey = await scryptAsync(
        password,
        salt,
        storedKey.length
    );

    return timingSafeEqual(storedKey, derivedKey);
};

const hashPassword = async (password) => {
    const salt = randomBytes(16).toString("hex");

    const derivedKey = await scryptAsync(
        password,
        salt,
        64
    );

    return `scrypt$${salt}$${derivedKey.toString("hex")}`;
};

const buildAuditContext = (actorUserId, auditContext = {}) => ({
    actorUserId,
    requestId: auditContext.requestId ?? null,
    ipAddress: auditContext.ipAddress ?? null
});

const getMyProfile = async (userId) => {
    return getActiveUser(userId);
};

const updateMyProfile = async (userId, payload, auditContext = {}) => {
    const user = await getActiveUser(userId);

    return userRepository.updateProfile({
        userId: user.id,
        fullName: payload.fullName,
        phoneNumber: payload.phoneNumber,
        birthDate: payload.birthDate,
        address: payload.address,
        auditContext: buildAuditContext(user.id, auditContext)
    });
};

const changeMyPassword = async (userId, payload, auditContext = {}) => {
    const user = await getActiveUser(userId);

    const { currentPassword, newPassword } = payload;

    if (
        typeof currentPassword !== "string" ||
        currentPassword.length === 0 ||
        typeof newPassword !== "string" ||
        newPassword.length < 8 ||
        newPassword.length > 128
    ) {
        throw createHttpError(
            400,
            "Invalid password information"
        );
    }

    const credentials =
        await userRepository.findPasswordCredentialsByUserId(
            user.id
        );

    if (!credentials || credentials.status !== "ACTIVE") {
        throw createHttpError(
            403,
            "User account is not available"
        );
    }

    const isCurrentPasswordValid = await verifyPassword(
        currentPassword,
        credentials.passwordHash
    );

    if (!isCurrentPasswordValid) {
        throw createHttpError(
            400,
            "Current password is incorrect"
        );
    }

    const isNewPasswordSame = await verifyPassword(
        newPassword,
        credentials.passwordHash
    );

    if (isNewPasswordSame) {
        throw createHttpError(
            400,
            "New password must be different from current password"
        );
    }

    const passwordHash = await hashPassword(newPassword);

    await userRepository.updatePasswordHash({
        userId: user.id,
        passwordHash,
        auditContext: buildAuditContext(user.id, auditContext)
    });

    return null;
};

const OCCUPIED_BOOKING_STATUSES = new Set([
    "PENDING",
    "CONFIRMED",
    "IN_PROGRESS"
]);

const hasUnfinishedBooking = (booking, now) => {
    if (!OCCUPIED_BOOKING_STATUSES.has(booking.status)) {
        return false;
    }

    if (booking.status === "IN_PROGRESS") {
        return true;
    }

    const endTimestamp = Date.parse(booking.endAt);

    return !Number.isFinite(endTimestamp) || endTimestamp > now;
};

const ensureCustomerHasNoUnfinishedBookings = async (customerId) => {
    const bookings = await bookingRepository.findByCustomerId(customerId);
    const now = Date.now();

    if (bookings.some((booking) => hasUnfinishedBooking(booking, now))) {
        throw createHttpError(
            409,
            "Cannot deactivate customer while active bookings remain"
        );
    }
};

const getCustomers = async (adminUserId, filters = {}) => {
    await getActiveAdmin(adminUserId);

    return userRepository.findCustomers(filters);
};

const getCustomerById = async (adminUserId, customerId) => {
    await getActiveAdmin(adminUserId);

    const customer = await userRepository.findCustomerById(
        customerId
    );

    if (!customer) {
        throw createHttpError(
            404,
            "Customer not found"
        );
    }

    return customer;
};

const updateCustomerStatus = async (
    adminUserId,
    customerId,
    status,
    auditContext = {}
) => {
    const admin = await getActiveAdmin(adminUserId);

    if (!["ACTIVE", "INACTIVE"].includes(status)) {
        throw createHttpError(
            400,
            "Invalid customer status"
        );
    }

    const customer = await userRepository.findCustomerById(
        customerId
    );

    if (!customer) {
        throw createHttpError(
            404,
            "Customer not found"
        );
    }

    if (status === "INACTIVE" && customer.status !== "INACTIVE") {
        await ensureCustomerHasNoUnfinishedBookings(customer.id);
    }

    return userRepository.updateCustomerStatus({
        customerId: customer.id,
        status,
        auditContext: buildAuditContext(admin.id, auditContext)
    });
};

module.exports = {
    getMyProfile,
    updateMyProfile,
    changeMyPassword,
    getCustomers,
    getCustomerById,
    updateCustomerStatus
};