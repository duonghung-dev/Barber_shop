
const express = require("express");

const serviceController = require("./service.controller");

const {
    validateCreateService,
    validateUpdateService,
    validateServiceStatus,
    validateServiceId
} = require("./service.validator");

const authenticate = require("../../middlewares/auth.middleware");
const authorizeRoles = require("../../middlewares/role.middleware");

const router = express.Router();

router.get(
    "/manage",
    authenticate,
    authorizeRoles("ADMIN"),
    serviceController.getAdminServices
);

router.get(
    "/manage/:id",
    authenticate,
    authorizeRoles("ADMIN"),
    validateServiceId,
    serviceController.getAdminServiceById
);

router.get(
    "/",
    serviceController.getPublicServices
);

router.get(
    "/:id",
    validateServiceId,
    serviceController.getPublicServiceById
);

router.post(
    "/",
    authenticate,
    authorizeRoles("ADMIN"),
    validateCreateService,
    serviceController.createService
);

router.patch(
    "/:id/status",
    authenticate,
    authorizeRoles("ADMIN"),
    validateServiceId,
    validateServiceStatus,
    serviceController.changeServiceStatus
);

router.patch(
    "/:id",
    authenticate,
    authorizeRoles("ADMIN"),
    validateServiceId,
    validateUpdateService,
    serviceController.updateService
);

module.exports = router;
