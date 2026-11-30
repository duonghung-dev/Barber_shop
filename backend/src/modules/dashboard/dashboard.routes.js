
const express = require("express");

const dashboardController = require("./dashboard.controller");

const {
    validateAdminFilters,
    validateBookingStatisticsFilters,
    validateBarberDashboardFilters
} = require("./dashboard.validator");

const authenticate = require("../../middlewares/auth.middleware");
const authorizeRoles = require("../../middlewares/role.middleware");

const router = express.Router();

router.get(
    "/admin/overview",
    authenticate,
    authorizeRoles("ADMIN"),
    validateAdminFilters,
    dashboardController.getAdminOverview
);

router.get(
    "/admin/bookings",
    authenticate,
    authorizeRoles("ADMIN"),
    validateBookingStatisticsFilters,
    dashboardController.getAdminBookingStatistics
);

router.get(
    "/admin/barbers",
    authenticate,
    authorizeRoles("ADMIN"),
    validateAdminFilters,
    dashboardController.getAdminBarberStatistics
);

router.get(
    "/admin/branches",
    authenticate,
    authorizeRoles("ADMIN"),
    validateAdminFilters,
    dashboardController.getAdminBranchStatistics
);

router.get(
    "/barber/me",
    authenticate,
    authorizeRoles("BARBER"),
    validateBarberDashboardFilters,
    dashboardController.getBarberDashboard
);

module.exports = router;
