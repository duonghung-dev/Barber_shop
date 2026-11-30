
const jwt = require("jsonwebtoken");

const authRepository = require("../modules/auth/auth.repository");
const { sendError } = require("../utils/apiResponse");

const authenticate = async (req, res, next) => {
    const authorization = req.get("Authorization");

    if (typeof authorization !== "string") {
        return sendError(res, {
            statusCode: 401,
            message: "Authentication required"
        });
    }

    const match = authorization.match(/^Bearer\s+(\S+)$/i);

    if (!match) {
        return sendError(res, {
            statusCode: 401,
            message: "Invalid authorization header"
        });
    }

    const token = match[1];

    const jwtSecret = process.env.JWT_SECRET;

    if (
        typeof jwtSecret !== "string" ||
        jwtSecret.length < 32
    ) {
        return next(new Error("JWT configuration is invalid"));
    }

    let decoded;

    try {
        decoded = jwt.verify(token, jwtSecret, {
            algorithms: ["HS256"]
        });
    } catch (error) {
        if (error instanceof jwt.JsonWebTokenError) {
            return sendError(res, {
                statusCode: 401,
                message: "Invalid or expired access token"
            });
        }

        return next(error);
    }

    if (
        !decoded ||
        typeof decoded !== "object" ||
        typeof decoded.sub !== "string" ||
        decoded.sub.trim() === "" ||
        !["CUSTOMER", "BARBER", "ADMIN"].includes(decoded.role) ||
        !Number.isSafeInteger(decoded.tokenVersion) ||
        decoded.tokenVersion < 0
    ) {
        return sendError(res, {
            statusCode: 401,
            message: "Invalid or expired access token"
        });
    }

    try {
        const user = await authRepository.findById(
            decoded.sub
        );

        if (!user) {
            return sendError(res, {
                statusCode: 401,
                message: "User account not found"
            });
        }

        if ((user.status ?? "ACTIVE") !== "ACTIVE") {
            return sendError(res, {
                statusCode: 403,
                message: "User account is inactive"
            });
        }

        if (user.role !== decoded.role) {
            return sendError(res, {
                statusCode: 401,
                message: "User permissions have changed"
            });
        }

        const currentTokenVersion = user.tokenVersion ?? 0;

        if (
            !Number.isSafeInteger(currentTokenVersion) ||
            currentTokenVersion < 0 ||
            decoded.tokenVersion !== currentTokenVersion
        ) {
            return sendError(res, {
                statusCode: 401,
                message: "Access token has been revoked"
            });
        }

        req.auth = {
            userId: user.id,
            role: user.role
        };

        req.user = {
            id: user.id,
            userId: user.id,
            sub: user.id,
            role: user.role
        };

        return next();
    } catch (error) {
        return next(error);
    }
};

module.exports = authenticate;
module.exports.authenticate = authenticate;
