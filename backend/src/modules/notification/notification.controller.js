
const notificationService = require("./notification.service");
const { sendSuccess } = require("../../utils/apiResponse");

const getCurrentUserId = (req) => {
    return (
        req.auth?.userId ??
        req.user?.id ??
        req.user?.userId ??
        req.user?.sub
    );
};

const getMyNotifications = async (req, res, next) => {
    try {
        const notifications = await notificationService.getMyNotifications(
            getCurrentUserId(req),
            req.query
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "My notifications retrieved successfully",
            data: notifications
        });
    } catch (error) {
        return next(error);
    }
};

const getMyUnreadNotificationCount = async (req, res, next) => {
    try {
        const result = await notificationService.getMyUnreadNotificationCount(
            getCurrentUserId(req)
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Unread notification count retrieved successfully",
            data: result
        });
    } catch (error) {
        return next(error);
    }
};

const getMyNotificationById = async (req, res, next) => {
    try {
        const notification = await notificationService.getMyNotificationById(
            getCurrentUserId(req),
            req.params.notificationId
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Notification details retrieved successfully",
            data: notification
        });
    } catch (error) {
        return next(error);
    }
};

const markMyNotificationAsRead = async (req, res, next) => {
    try {
        const notification = await notificationService.markMyNotificationAsRead(
            getCurrentUserId(req),
            req.params.notificationId
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "Notification marked as read successfully",
            data: notification
        });
    } catch (error) {
        return next(error);
    }
};

const markAllMyNotificationsAsRead = async (req, res, next) => {
    try {
        const result = await notificationService.markAllMyNotificationsAsRead(
            getCurrentUserId(req)
        );

        return sendSuccess(res, {
            statusCode: 200,
            message: "All notifications marked as read successfully",
            data: result
        });
    } catch (error) {
        return next(error);
    }
};

module.exports = {
    getMyNotifications,
    getMyUnreadNotificationCount,
    getMyNotificationById,
    markMyNotificationAsRead,
    markAllMyNotificationsAsRead
};
