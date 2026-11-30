
const express = require("express");

const scheduleController = require("./schedule.controller");

const {
    validateBarberId,
    validateTimeOffId,
    validateWeeklySchedule,
    validateCreateTimeOff,
    validateAvailabilityQuery
} = require("./schedule.validator");

const authenticate = require("../../middlewares/auth.middleware");
const authorizeRoles = require("../../middlewares/role.middleware");

const router = express.Router();

router.get(
    "/availability",
    validateAvailabilityQuery,
    scheduleController.getAvailability
);

router.get(
    "/me/weekly",
    authenticate,
    authorizeRoles("BARBER"),
    scheduleController.getMyWeeklySchedule
);

router.put(
    "/me/weekly",
    authenticate,
    authorizeRoles("BARBER"),
    validateWeeklySchedule,
    scheduleController.replaceMyWeeklySchedule
);

router.get(
    "/me/time-off",
    authenticate,
    authorizeRoles("BARBER"),
    scheduleController.getMyTimeOff
);

router.post(
    "/me/time-off",
    authenticate,
    authorizeRoles("BARBER"),
    validateCreateTimeOff,
    scheduleController.createMyTimeOff
);

router.delete(
    "/me/time-off/:id",
    authenticate,
    authorizeRoles("BARBER"),
    validateTimeOffId,
    scheduleController.deleteMyTimeOff
);

router.get(
    "/manage/:barberId/weekly",
    authenticate,
    authorizeRoles("ADMIN"),
    validateBarberId,
    scheduleController.getAdminWeeklySchedule
);

router.put(
    "/manage/:barberId/weekly",
    authenticate,
    authorizeRoles("ADMIN"),
    validateBarberId,
    validateWeeklySchedule,
    scheduleController.replaceAdminWeeklySchedule
);

router.get(
    "/manage/:barberId/time-off",
    authenticate,
    authorizeRoles("ADMIN"),
    validateBarberId,
    scheduleController.getAdminTimeOff
);

router.post(
    "/manage/:barberId/time-off",
    authenticate,
    authorizeRoles("ADMIN"),
    validateBarberId,
    validateCreateTimeOff,
    scheduleController.createAdminTimeOff
);

router.delete(
    "/manage/:barberId/time-off/:id",
    authenticate,
    authorizeRoles("ADMIN"),
    validateBarberId,
    validateTimeOffId,
    scheduleController.deleteAdminTimeOff
);

module.exports = router;
