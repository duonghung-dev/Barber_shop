const { randomUUID } = require("node:crypto");
const reviewService = require("./review.service");
const { sendSuccess } = require("../../utils/apiResponse");

const getCurrentUserId = (req) => {
    return (
        req.auth?.userId ??
        req.user?.id ??
        req.user?.userId ??
        req.user?.sub
    );
};

const createAuditContext = (req) => ({
    actorUserId: getCurrentUserId(req),
    requestId: randomUUID(),
    ipAddress: req.ip ?? null
});

const getPublicBarberReviews = async (req, res, next) => {
    try {
        const reviews = await reviewService.getPublicBarberReviews(
            req.params.barberId,
            req.query
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Barber reviews retrieved successfully",
            data: reviews
        });
    } catch (error) {
        return next(error);
    }
};

const getPublicBarberRatingSummary = async (req, res, next) => {
    try {
        const summary = await reviewService.getPublicBarberRatingSummary(
            req.params.barberId
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Barber rating summary retrieved successfully",
            data: summary
        });
    } catch (error) {
        return next(error);
    }
};

const createCustomerReview = async (req, res, next) => {
    try {
        const review = await reviewService.createCustomerReview(
            getCurrentUserId(req),
            req.body,
            createAuditContext(req)
        );

        return sendSuccess(res, {
            statusCode: 201,
            message: "Review created successfully",
            data: review
        });
    } catch (error) {
        return next(error);
    }
};

const getMyReviews = async (req, res, next) => {
    try {
        const reviews = await reviewService.getMyReviews(
            getCurrentUserId(req),
            req.query
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "My reviews retrieved successfully",
            data: reviews
        });
    } catch (error) {
        return next(error);
    }
};

const getMyBarberReviews = async (req, res, next) => {
    try {
        const reviews = await reviewService.getMyBarberReviews(
            getCurrentUserId(req),
            req.query
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Barber reviews retrieved successfully",
            data: reviews
        });
    } catch (error) {
        return next(error);
    }
};

const getAdminReviews = async (req, res, next) => {
    try {
        const reviews = await reviewService.getAdminReviews(
            getCurrentUserId(req),
            req.query
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Review management list retrieved successfully",
            data: reviews
        });
    } catch (error) {
        return next(error);
    }
};

const getAdminReviewById = async (req, res, next) => {
    try {
        const review = await reviewService.getAdminReviewById(
            getCurrentUserId(req),
            req.params.reviewId
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Review management details retrieved successfully",
            data: review
        });
    } catch (error) {
        return next(error);
    }
};

const moderateAdminReview = async (req, res, next) => {
    try {
        const review = await reviewService.moderateAdminReview(
            getCurrentUserId(req),
            req.params.reviewId,
            req.body,
            createAuditContext(req)
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Review moderation updated successfully",
            data: review
        });
    } catch (error) {
        return next(error);
    }
};

module.exports = {
    getPublicBarberReviews,
    getPublicBarberRatingSummary,
    createCustomerReview,
    getMyReviews,
    getMyBarberReviews,
    getAdminReviews,
    getAdminReviewById,
    moderateAdminReview
};