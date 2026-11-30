const {
    randomBytes,
    randomInt,
    createHash,
    createHmac,
    scrypt,
    timingSafeEqual
} = require("node:crypto");

const { promisify } = require("node:util");
const jwt = require("jsonwebtoken");

const authRepository = require("./auth.repository");
const { sendPasswordResetOtp } = require("../../utils/emailService");

const scryptAsync = promisify(scrypt);

const OTP_EXPIRATION_MS = 5 * 60 * 1000;
const OTP_RESEND_DELAY_MS = 60 * 1000;
const OTP_MAX_ATTEMPTS = 5;
const RESET_TOKEN_EXPIRATION_MS = 10 * 60 * 1000;
const REFRESH_TOKEN_EXPIRATION_MS = 7 * 24 * 60 * 60 * 1000;

const createAccessToken = (user) => {
    const jwtSecret = process.env.JWT_SECRET;

    if (
        typeof jwtSecret !== "string" ||
        jwtSecret.length < 32
    ) {
        throw new Error("JWT_SECRET is missing or too short");
    }

    const tokenVersion = user.tokenVersion ?? 0;

    if (
        !Number.isSafeInteger(tokenVersion) ||
        tokenVersion < 0
    ) {
        throw new Error("Invalid user token version");
    }

    return jwt.sign(
        {
            role: user.role,
            tokenVersion
        },
        jwtSecret,
        {
            algorithm: "HS256",
            expiresIn: process.env.JWT_EXPIRES_IN || "15m",
            subject: String(user.id)
        }
    );
};

const createRefreshToken = () => {
    return randomBytes(32).toString("hex");
};

const createRefreshTokenHash = (refreshToken) => {
    return createHash("sha256")
        .update(refreshToken)
        .digest("hex");
};

const registerCustomer = async (payload) => {
    const fullName = payload.fullName.trim();
    const email = payload.email.trim().toLowerCase();

    const phoneNumber =
        typeof payload.phoneNumber === "string" &&
        payload.phoneNumber.trim() !== ""
            ? payload.phoneNumber.trim()
            : null;

    const birthDate =
        typeof payload.birthDate === "string" &&
        payload.birthDate !== ""
            ? payload.birthDate
            : null;

    const address =
        typeof payload.address === "string" &&
        payload.address.trim() !== ""
            ? payload.address.trim()
            : null;

    const existingUser = await authRepository.findByEmail(email);

    if (existingUser) {
        const error = new Error("Email already registered");
        error.statusCode = 409;
        throw error;
    }

    const salt = randomBytes(16).toString("hex");

    const derivedKey = await scryptAsync(
        payload.password,
        salt,
        64
    );

    const passwordHash =
        `scrypt$${salt}$${derivedKey.toString("hex")}`;

    const createdUser = await authRepository.createCustomer({
        fullName,
        email,
        phoneNumber,
        birthDate,
        address,
        passwordHash,
        role: "CUSTOMER"
    });

    return {
        id: createdUser.id,
        fullName: createdUser.fullName,
        email: createdUser.email,
        phoneNumber: createdUser.phoneNumber,
        birthDate: createdUser.birthDate,
        address: createdUser.address,
        role: createdUser.role
    };
};

const verifyPassword = async (password, storedHash) => {
    if (typeof storedHash !== "string") {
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

const login = async (payload) => {
    const email = payload.email.trim().toLowerCase();

    const user = await authRepository.findByEmail(email);

    if (!user) {
        const error = new Error("Invalid email or password");
        error.statusCode = 401;
        throw error;
    }

    const isPasswordValid = await verifyPassword(
        payload.password,
        user.passwordHash
    );

    if (!isPasswordValid) {
        const error = new Error("Invalid email or password");
        error.statusCode = 401;
        throw error;
    }

    if ((user.status ?? "ACTIVE") !== "ACTIVE") {
        const error = new Error("User account is inactive");
        error.statusCode = 403;
        throw error;
    }

    const accessToken = createAccessToken(user);
    const refreshToken = createRefreshToken();

    const refreshTokenHash =
        createRefreshTokenHash(refreshToken);

    const refreshTokenExpiresAt =
        Date.now() + REFRESH_TOKEN_EXPIRATION_MS;

    await authRepository.createRefreshSession({
        userId: user.id,
        tokenHash: refreshTokenHash,
        expiresAt: refreshTokenExpiresAt,
        expectedTokenVersion: user.tokenVersion ?? 0
    });

    return {
        accessToken,
        refreshToken,
        tokenType: "Bearer",
        refreshTokenExpiresInSeconds:
            REFRESH_TOKEN_EXPIRATION_MS / 1000,
        user: {
            id: user.id,
            fullName: user.fullName,
            email: user.email,
            role: user.role
        }
    };
};

const refreshAccessToken = async (payload) => {
    const invalidTokenError = () => {
        const error = new Error(
            "Invalid or expired refresh token"
        );

        error.statusCode = 401;

        return error;
    };

    const refreshToken = payload?.refreshToken;

    if (
        typeof refreshToken !== "string" ||
        !/^[0-9a-f]{64}$/.test(refreshToken)
    ) {
        throw invalidTokenError();
    }

    const oldTokenHash =
        createRefreshTokenHash(refreshToken);

    const newRefreshToken = createRefreshToken();

    const newTokenHash =
        createRefreshTokenHash(newRefreshToken);

    const newExpiresAt =
        Date.now() + REFRESH_TOKEN_EXPIRATION_MS;

    const session = await authRepository.rotateRefreshSession({
        oldTokenHash,
        newTokenHash,
        expiresAt: newExpiresAt
    });

    if (!session) {
        throw invalidTokenError();
    }

    const user = await authRepository.findById(
        session.userId
    );

    if (
        !user ||
        (user.status ?? "ACTIVE") !== "ACTIVE" ||
        (user.tokenVersion ?? 0) !== session.tokenVersion
    ) {
        await authRepository.revokeRefreshSession(newTokenHash);

        throw invalidTokenError();
    }

    const accessToken = createAccessToken(user);

    return {
        accessToken,
        refreshToken: newRefreshToken,
        tokenType: "Bearer",
        refreshTokenExpiresInSeconds:
            REFRESH_TOKEN_EXPIRATION_MS / 1000,
        user: {
            id: user.id,
            fullName: user.fullName,
            email: user.email,
            role: user.role
        }
    };
};

const logout = async (payload) => {
    const refreshToken = payload?.refreshToken;

    if (
        typeof refreshToken !== "string" ||
        !/^[0-9a-f]{64}$/.test(refreshToken)
    ) {
        const error = new Error("Invalid refresh token format");
        error.statusCode = 400;
        throw error;
    }

    const refreshTokenHash =
        createRefreshTokenHash(refreshToken);

    await authRepository.revokeRefreshSession(
        refreshTokenHash
    );

    return null;
};

const getCurrentUser = async (userId) => {
    const user = await authRepository.findById(userId);

    if (!user) {
        const error = new Error("User account not found");
        error.statusCode = 401;
        throw error;
    }

    return {
        id: user.id,
        fullName: user.fullName,
        email: user.email,
        phoneNumber: user.phoneNumber,
        birthDate: user.birthDate,
        address: user.address,
        role: user.role,
        createdAt: user.createdAt,
        updatedAt: user.updatedAt
    };
};

const createOtpHash = (email, otp) => {
    const otpSecret = process.env.OTP_HASH_SECRET;

    if (
        typeof otpSecret !== "string" ||
        otpSecret.length < 64
    ) {
        throw new Error("OTP_HASH_SECRET is missing or too short");
    }

    return createHmac("sha256", otpSecret)
        .update(`${email}:${otp}`)
        .digest("hex");
};

const forgotPassword = async (payload) => {
    const email = payload.email.trim().toLowerCase();

    const user = await authRepository.findByEmail(email);

    if (!user) {
        return null;
    }

    const existingRequest =
        await authRepository.findPasswordResetByEmail(email);

    const now = Date.now();

    if (
        existingRequest &&
        now < existingRequest.resendAvailableAt
    ) {
        return null;
    }

    const otp = randomInt(0, 1000000)
        .toString()
        .padStart(6, "0");

    const otpHash = createOtpHash(email, otp);

    const savedRequest = await authRepository.savePasswordReset({
        email,
        otpHash,
        expiresAt: now + OTP_EXPIRATION_MS,
        resendAvailableAt: now + OTP_RESEND_DELAY_MS
    });

    if (!savedRequest) {
        return null;
    }

    try {
        await sendPasswordResetOtp({
            to: email,
            otp
        });
    } catch (error) {
        await authRepository.deletePasswordReset(
            email,
            otpHash
        );

        const emailError = new Error(
            "Unable to send verification email"
        );

        emailError.statusCode = 503;

        throw emailError;
    }

    return null;
};

const verifyOtp = async (payload) => {
    const email = payload.email.trim().toLowerCase();
    const otp = payload.otp;

    const invalidOtpError = () => {
        const error = new Error(
            "Invalid or expired verification code"
        );

        error.statusCode = 400;

        return error;
    };

    const resetRequest =
        await authRepository.findPasswordResetByEmail(email);

    if (
        !resetRequest ||
        typeof resetRequest.otpHash !== "string" ||
        !/^[0-9a-f]{64}$/.test(resetRequest.otpHash) ||
        resetRequest.verifiedAt !== null
    ) {
        throw invalidOtpError();
    }

    const now = Date.now();

    if (now >= resetRequest.expiresAt) {
        throw invalidOtpError();
    }

    if (resetRequest.failedAttempts >= OTP_MAX_ATTEMPTS) {
        throw invalidOtpError();
    }

    const submittedOtpHash = createOtpHash(email, otp);

    const storedHashBuffer = Buffer.from(
        resetRequest.otpHash,
        "hex"
    );

    const submittedHashBuffer = Buffer.from(
        submittedOtpHash,
        "hex"
    );

    const isOtpValid = timingSafeEqual(
        storedHashBuffer,
        submittedHashBuffer
    );

    if (!isOtpValid) {
        await authRepository.incrementPasswordResetAttempts(
            email,
            resetRequest.otpHash
        );

        throw invalidOtpError();
    }

    const resetToken = randomBytes(32).toString("hex");

    const resetTokenHash = createHash("sha256")
        .update(resetToken)
        .digest("hex");

    const resetTokenExpiresAt =
        Date.now() + RESET_TOKEN_EXPIRATION_MS;

    const verifiedRequest =
        await authRepository.markPasswordResetVerified(
            email,
            resetTokenHash,
            resetTokenExpiresAt,
            resetRequest.otpHash
        );

    if (!verifiedRequest) {
        throw invalidOtpError();
    }

    return {
        resetToken,
        expiresInSeconds: RESET_TOKEN_EXPIRATION_MS / 1000
    };
};

const resetPassword = async (payload, auditContext = {}) => {
    const email = payload.email.trim().toLowerCase();

    const resetTokenHash = createHash("sha256")
        .update(payload.resetToken)
        .digest("hex");

    const salt = randomBytes(16).toString("hex");

    const derivedKey = await scryptAsync(
        payload.newPassword,
        salt,
        64
    );

    const passwordHash =
        `scrypt$${salt}$${derivedKey.toString("hex")}`;

    const isUpdated =
        await authRepository.resetPasswordWithToken({
            email,
            resetTokenHash,
            passwordHash,
            auditContext: {
                requestId: auditContext.requestId ?? null,
                ipAddress: auditContext.ipAddress ?? null
            }
        });

    if (!isUpdated) {
        const error = new Error(
            "Invalid or expired reset token"
        );

        error.statusCode = 400;

        throw error;
    }

    return null;
};

module.exports = {
    registerCustomer,
    login,
    refreshAccessToken,
    logout,
    getCurrentUser,
    forgotPassword,
    verifyOtp,
    resetPassword
};