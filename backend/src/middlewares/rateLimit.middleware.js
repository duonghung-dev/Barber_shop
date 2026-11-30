
const { sendError } = require("../utils/apiResponse");

const createRateLimiter = ({
    windowMs = 15 * 60 * 1000,
    maxRequests = 10,
    message = "Too many requests. Please try again later"
} = {}) => {
    if (
        !Number.isSafeInteger(windowMs) ||
        windowMs <= 0 ||
        !Number.isSafeInteger(maxRequests) ||
        maxRequests <= 0
    ) {
        throw new Error("Invalid rate limiter configuration");
    }

    const requestsByIp = new Map();

    const cleanupInterval = setInterval(() => {
        const now = Date.now();

        for (const [ip, record] of requestsByIp) {
            if (record.resetAt <= now) {
                requestsByIp.delete(ip);
            }
        }
    }, Math.min(windowMs, 60 * 1000));

    cleanupInterval.unref?.();

    return (req, res, next) => {
        const ip = req.ip || req.socket?.remoteAddress || "unknown";
        const now = Date.now();
        let record = requestsByIp.get(ip);

        if (!record || record.resetAt <= now) {
            record = {
                count: 0,
                resetAt: now + windowMs
            };

            requestsByIp.set(ip, record);
        }

        const retryAfterSeconds = Math.max(
            1,
            Math.ceil((record.resetAt - now) / 1000)
        );

        res.setHeader("RateLimit-Limit", String(maxRequests));
        res.setHeader("RateLimit-Reset", String(retryAfterSeconds));

        if (record.count >= maxRequests) {
            res.setHeader("RateLimit-Remaining", "0");
            res.setHeader("Retry-After", String(retryAfterSeconds));

            return sendError(res, {
                statusCode: 429,
                message
            });
        }

        record.count += 1;

        res.setHeader(
            "RateLimit-Remaining",
            String(maxRequests - record.count)
        );

        return next();
    };
};

module.exports = {
    createRateLimiter
};
