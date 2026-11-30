const express = require("express");

const auditController = require("./audit.controller");

const {
    validateAuditFilters,
    validateAuditLogId
} = require("./audit.validator");

const authenticate = require("../../middlewares/auth.middleware");
const authorizeRoles = require("../../middlewares/role.middleware");

const router = express.Router();

router.get(
    "/manage",
    authenticate,
    authorizeRoles("ADMIN"),
    validateAuditFilters,
    auditController.getAuditLogs
);

router.get(
    "/manage/:auditId",
    authenticate,
    authorizeRoles("ADMIN"),
    validateAuditLogId,
    auditController.getAuditLogById
);

module.exports = router;