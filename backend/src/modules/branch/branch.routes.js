
const express = require("express");

const branchController = require("./branch.controller");

const {
    validateCreateBranch,
    validateUpdateBranch,
    validateBranchStatus,
    validateBranchId
} = require("./branch.validator");

const authenticate = require("../../middlewares/auth.middleware");
const authorizeRoles = require("../../middlewares/role.middleware");

const router = express.Router();

router.get(
    "/manage",
    authenticate,
    authorizeRoles("ADMIN"),
    branchController.getAdminBranches
);

router.get(
    "/manage/:id",
    authenticate,
    authorizeRoles("ADMIN"),
    validateBranchId,
    branchController.getAdminBranchById
);

router.get(
    "/",
    branchController.getPublicBranches
);

router.get(
    "/:id",
    validateBranchId,
    branchController.getPublicBranchById
);

router.post(
    "/",
    authenticate,
    authorizeRoles("ADMIN"),
    validateCreateBranch,
    branchController.createBranch
);

router.patch(
    "/:id/status",
    authenticate,
    authorizeRoles("ADMIN"),
    validateBranchId,
    validateBranchStatus,
    branchController.changeBranchStatus
);

router.patch(
    "/:id",
    authenticate,
    authorizeRoles("ADMIN"),
    validateBranchId,
    validateUpdateBranch,
    branchController.updateBranch
);

module.exports = router;
