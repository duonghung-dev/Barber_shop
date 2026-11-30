
const favoriteService = require("./favorite.service");
const { sendSuccess } = require("../../utils/apiResponse");

const getCurrentUserId = (req) => {
    return (
        req.auth?.userId ??
        req.user?.id ??
        req.user?.userId ??
        req.user?.sub
    );
};

const addFavoriteBarber = async (req, res, next) => {
    try {
        const favorite = await favoriteService.addFavoriteBarber(
            getCurrentUserId(req),
            req.params.barberId
        );

        return sendSuccess(res, {
            statusCode: 201,
            message: "Barber added to favorites successfully",
            data: favorite
        });
    } catch (error) {
        return next(error);
    }
};

const getMyFavoriteBarbers = async (req, res, next) => {
    try {
        const favorites = await favoriteService.getMyFavoriteBarbers(
            getCurrentUserId(req)
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Favorite barbers retrieved successfully",
            data: favorites
        });
    } catch (error) {
        return next(error);
    }
};

const getFavoriteBarberStatus = async (req, res, next) => {
    try {
        const status = await favoriteService.getFavoriteBarberStatus(
            getCurrentUserId(req),
            req.params.barberId
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Barber favorite status retrieved successfully",
            data: status
        });
    } catch (error) {
        return next(error);
    }
};

const removeFavoriteBarber = async (req, res, next) => {
    try {
        const result = await favoriteService.removeFavoriteBarber(
            getCurrentUserId(req),
            req.params.barberId
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Barber removed from favorites successfully",
            data: result
        });
    } catch (error) {
        return next(error);
    }
};

module.exports = {
    addFavoriteBarber,
    getMyFavoriteBarbers,
    getFavoriteBarberStatus,
    removeFavoriteBarber
};
