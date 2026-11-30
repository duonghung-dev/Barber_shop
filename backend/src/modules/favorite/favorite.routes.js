
const express = require("express");

const favoriteController = require("./favorite.controller");

const {
    validateBarberId,
    validateCreateFavorite,
    validateFavoriteListQuery
} = require("./favorite.validator");

const authenticate = require("../../middlewares/auth.middleware");
const authorizeRoles = require("../../middlewares/role.middleware");

const router = express.Router();

router.use(authenticate);

router.use(authorizeRoles("CUSTOMER"));

router.get(
    "/barbers",
    validateFavoriteListQuery,
    favoriteController.getMyFavoriteBarbers
);

router.get(
    "/barbers/:barberId/status",
    validateBarberId,
    favoriteController.getFavoriteBarberStatus
);

router.post(
    "/barbers/:barberId",
    validateBarberId,
    validateCreateFavorite,
    favoriteController.addFavoriteBarber
);

router.delete(
    "/barbers/:barberId",
    validateBarberId,
    favoriteController.removeFavoriteBarber
);

module.exports = router;
