const authRepository = require("../auth/auth.repository");

const toPublicUser = (user) => {
    if (!user) {
        return null;
    }

    return {
        id: user.id,
        fullName: user.fullName,
        email: user.email,
        phoneNumber: user.phoneNumber,
        birthDate: user.birthDate,
        address: user.address,
        role: user.role,
        status: user.status ?? "ACTIVE",
        createdAt: user.createdAt,
        updatedAt: user.updatedAt
    };
};

const findProfileByUserId = async (userId) => {
    const user = await authRepository.findById(userId);

    return toPublicUser(user);
};

const updateProfile = async ({
    userId,
    fullName,
    phoneNumber,
    birthDate,
    address,
    auditContext = {}
}) => {
    return authRepository.updateUserProfile({
        userId,
        fullName,
        phoneNumber,
        birthDate,
        address,
        auditContext
    });
};

const findPasswordCredentialsByUserId = async (userId) => {
    const user = await authRepository.findById(userId);

    if (!user) {
        return null;
    }

    return {
        id: user.id,
        passwordHash: user.passwordHash,
        status: user.status ?? "ACTIVE"
    };
};

const updatePasswordHash = async ({
    userId,
    passwordHash,
    auditContext = {}
}) => {
    return authRepository.updateUserPasswordHash({
        userId,
        passwordHash,
        auditContext
    });
};

const findCustomers = async (filters = {}) => {
    return authRepository.findCustomers(filters);
};

const findCustomerById = async (customerId) => {
    return authRepository.findCustomerById(customerId);
};

const updateCustomerStatus = async ({
    customerId,
    status,
    auditContext = {}
}) => {
    return authRepository.updateCustomerStatus({
        customerId,
        status,
        auditContext
    });
};

module.exports = {
    findProfileByUserId,
    updateProfile,
    findPasswordCredentialsByUserId,
    updatePasswordHash,
    findCustomers,
    findCustomerById,
    updateCustomerStatus
};