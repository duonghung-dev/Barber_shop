
const express = require("express");

const promotionController = require("./promotion.controller");

const {
    validatePromotionId,
    validateCreatePromotion,
    validateUpdatePromotion,
    validatePromotionStatus,
    validatePromotionPreview
} = require("./promotion.validator");

const authenticate = require("../../middlewares/auth.middleware");
const authorizeRoles = require("../../middlewares/role.middleware");

const router = express.Router();

router.get(
    "/",
    promotionController.getPublicPromotions
);

router.get(
    "/me",
    authenticate,
    authorizeRoles("CUSTOMER"),
    promotionController.getMyPromotions
);

router.post(
    "/preview",
    authenticate,
    authorizeRoles("CUSTOMER"),
    validatePromotionPreview,
    promotionController.previewPromotion
);

router.get(
    "/manage",
    authenticate,
    authorizeRoles("ADMIN"),
    promotionController.getAdminPromotions
);

router.get(
    "/manage/:id",
    authenticate,
    authorizeRoles("ADMIN"),
    validatePromotionId,
    promotionController.getAdminPromotionById
);

router.post(
    "/",
    authenticate,
    authorizeRoles("ADMIN"),
    validateCreatePromotion,
    promotionController.createPromotion
);

router.patch(
    "/:id/status",
    authenticate,
    authorizeRoles("ADMIN"),
    validatePromotionId,
    validatePromotionStatus,
    promotionController.changePromotionStatus
);

router.patch(
    "/:id",
    authenticate,
    authorizeRoles("ADMIN"),
    validatePromotionId,
    validateUpdatePromotion,
    promotionController.updatePromotion
);

module.exports = router;
