
const express = require("express");

const salonSettingsController = require("./salonSettings.controller");

const {
    validateUpdateSettings
} = require("./salonSettings.validator");

const authenticate = require("../../middlewares/auth.middleware");
const authorizeRoles = require("../../middlewares/role.middleware");

const router = express.Router();

router.get(
    "/",
    salonSettingsController.getSalonSettings
);

router.patch(
    "/",
    authenticate,
    authorizeRoles("ADMIN"),
    validateUpdateSettings,
    salonSettingsController.updateSalonSettings
);

module.exports = router;
