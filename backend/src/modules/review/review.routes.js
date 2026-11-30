
const express = require("express");

const reviewController = require("./review.controller");

const {
    validateBarberId,
    validateReviewId,
    validateCreateReview,
    validateModerateReview,
    validatePublicReviewsQuery,
    validateMyReviewsQuery,
    validateBarberReviewsQuery,
    validateAdminReviewsQuery
} = require("./review.validator");

const authenticate = require("../../middlewares/auth.middleware");
const authorizeRoles = require("../../middlewares/role.middleware");

const router = express.Router();

router.get(
    "/barbers/:barberId/summary",
    validateBarberId,
    reviewController.getPublicBarberRatingSummary
);

router.get(
    "/barbers/:barberId",
    validateBarberId,
    validatePublicReviewsQuery,
    reviewController.getPublicBarberReviews
);

router.use(authenticate);

router.post(
    "/",
    authorizeRoles("CUSTOMER"),
    validateCreateReview,
    reviewController.createCustomerReview
);

router.get(
    "/me",
    authorizeRoles("CUSTOMER"),
    validateMyReviewsQuery,
    reviewController.getMyReviews
);

router.get(
    "/barber/me",
    authorizeRoles("BARBER"),
    validateBarberReviewsQuery,
    reviewController.getMyBarberReviews
);

router.get(
    "/manage",
    authorizeRoles("ADMIN"),
    validateAdminReviewsQuery,
    reviewController.getAdminReviews
);

router.get(
    "/manage/:reviewId",
    authorizeRoles("ADMIN"),
    validateReviewId,
    reviewController.getAdminReviewById
);

router.patch(
    "/manage/:reviewId/moderation",
    authorizeRoles("ADMIN"),
    validateReviewId,
    validateModerateReview,
    reviewController.moderateAdminReview
);

module.exports = router;
