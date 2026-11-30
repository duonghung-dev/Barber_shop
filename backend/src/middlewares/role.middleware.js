
const { sendError } = require("../utils/apiResponse");

const authorizeRoles = (...allowedRoles) => {
    return (req, res, next) => {
        if (!req.auth || !req.auth.userId) {
            return sendError(res, {
                statusCode: 401,
                message: "Authentication required"
            });
        }

        if (!allowedRoles.includes(req.auth.role)) {
            return sendError(res, {
                statusCode: 403,
                message: "Access denied"
            });
        }

        return next();
    };
};

module.exports = authorizeRoles;
module.exports.authorizeRoles = authorizeRoles;
