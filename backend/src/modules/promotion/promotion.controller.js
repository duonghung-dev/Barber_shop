const { randomUUID } = require("node:crypto");
const promotionService = require("./promotion.service");
const { sendSuccess } = require("../../utils/apiResponse");

const getCurrentUserId = (req) => {
    return (
        req.user?.id ??
        req.user?.userId ??
        req.user?.sub
    );
};

const createAuditContext = (req) => ({
    actorUserId: req.auth.userId,
    requestId: randomUUID(),
    ipAddress: req.ip ?? null
});

const getPublicPromotions = async (req, res, next) => {
    try {
        const promotions =
            await promotionService.getPublicPromotions();

        return sendSuccess(res, {
            statusCode: 200,
            message: "Promotions retrieved successfully",
            data: promotions
        });
    } catch (error) {
        return next(error);
    }
};

const getMyPromotions = async (req, res, next) => {
    try {
        const promotions =
            await promotionService.getMyPromotions(
                getCurrentUserId(req)
            );

        return sendSuccess(res, {
            statusCode: 200,
            message: "My promotions retrieved successfully",
            data: promotions
        });
    } catch (error) {
        return next(error);
    }
};

const previewPromotion = async (req, res, next) => {
    try {
        const preview =
            await promotionService.previewPromotion(
                getCurrentUserId(req),
                req.body
            );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Promotion preview calculated successfully",
            data: preview
        });
    } catch (error) {
        return next(error);
    }
};

const getAdminPromotions = async (req, res, next) => {
    try {
        const promotions =
            await promotionService.getAdminPromotions({
                search: req.query.search,
                promotionType: req.query.promotionType,
                status: req.query.status
            });

        return sendSuccess(res, {
            statusCode: 200,
            message: "Promotion management list retrieved successfully",
            data: promotions
        });
    } catch (error) {
        return next(error);
    }
};

const getAdminPromotionById = async (req, res, next) => {
    try {
        const promotion =
            await promotionService.getAdminPromotionById(
                req.params.id
            );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Promotion management details retrieved successfully",
            data: promotion
        });
    } catch (error) {
        return next(error);
    }
};

const createPromotion = async (req, res, next) => {
    try {
        const promotion =
            await promotionService.createPromotion(
                req.body,
                createAuditContext(req)
            );

        return sendSuccess(res, {
            statusCode: 201,
            message: "Promotion created successfully",
            data: promotion
        });
    } catch (error) {
        return next(error);
    }
};

const updatePromotion = async (req, res, next) => {
    try {
        const promotion =
            await promotionService.updatePromotion(
                req.params.id,
                req.body,
                createAuditContext(req)
            );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Promotion updated successfully",
            data: promotion
        });
    } catch (error) {
        return next(error);
    }
};

const changePromotionStatus = async (req, res, next) => {
    try {
        const promotion =
            await promotionService.changePromotionStatus(
                req.params.id,
                req.body.status,
                createAuditContext(req)
            );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Promotion status updated successfully",
            data: promotion
        });
    } catch (error) {
        return next(error);
    }
};

module.exports = {
    getPublicPromotions,
    getMyPromotions,
    previewPromotion,
    getAdminPromotions,
    getAdminPromotionById,
    createPromotion,
    updatePromotion,
    changePromotionStatus
};