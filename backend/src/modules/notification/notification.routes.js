
const express = require("express");

const notificationController = require("./notification.controller");

const {
    validateNotificationId,
    validateNotificationListQuery,
    validateEmptyQuery,
    validateEmptyBody
} = require("./notification.validator");

const authenticate = require("../../middlewares/auth.middleware");
const authorizeRoles = require("../../middlewares/role.middleware");

const router = express.Router();

router.use(authenticate);

router.use(authorizeRoles("CUSTOMER", "BARBER", "ADMIN"));

router.get(
    "/me",
    validateNotificationListQuery,
    notificationController.getMyNotifications
);

router.get(
    "/me/unread-count",
    validateEmptyQuery,
    notificationController.getMyUnreadNotificationCount
);

router.patch(
    "/me/read-all",
    validateEmptyQuery,
    validateEmptyBody,
    notificationController.markAllMyNotificationsAsRead
);

router.get(
    "/me/:notificationId",
    validateNotificationId,
    validateEmptyQuery,
    notificationController.getMyNotificationById
);

router.patch(
    "/me/:notificationId/read",
    validateNotificationId,
    validateEmptyQuery,
    validateEmptyBody,
    notificationController.markMyNotificationAsRead
);

module.exports = router;
