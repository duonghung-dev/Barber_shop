
const { sendError } = require("../utils/apiResponse");

const errorHandler = (err, req, res, next) => {
    if (res.headersSent) {
        return next(err);
    }

    const rawStatusCode = err.statusCode || err.status || 500;

    const statusCode =
        Number.isInteger(rawStatusCode) &&
        rawStatusCode >= 400 &&
        rawStatusCode <= 599
            ? rawStatusCode
            : 500;

    if (statusCode >= 500) {
        console.error(err);
    }

    const message =
        statusCode >= 500
            ? "Internal server error"
            : err.message || "Request failed";

    return sendError(res, {
        statusCode,
        message,
        errors: statusCode >= 500 ? null : (err.errors ?? null)
    });
};

module.exports = errorHandler;
