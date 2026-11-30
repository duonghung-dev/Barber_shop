const express = require("express");

const authRoutes = require("../modules/auth/auth.routes");
const branchRoutes = require("../modules/branch/branch.routes");
const serviceRoutes = require("../modules/service/service.routes");
const barberRoutes = require("../modules/barber/barber.routes");
const scheduleRoutes = require("../modules/schedule/schedule.routes");
const promotionRoutes = require("../modules/promotion/promotion.routes");
const bookingRoutes = require("../modules/booking/booking.routes");
const rescheduleRoutes = require("../modules/reschedule/reschedule.routes");
const reviewRoutes = require("../modules/review/review.routes");
const favoriteRoutes = require("../modules/favorite/favorite.routes");
const notificationRoutes = require("../modules/notification/notification.routes");
const userRoutes = require("../modules/user/user.routes");
const salonSettingsRoutes = require("../modules/salonSettings/salonSettings.routes");
const dashboardRoutes = require("../modules/dashboard/dashboard.routes");
const auditRoutes = require("../modules/audit/audit.routes");

const router = express.Router();

router.get("/health", (req, res) => {
    return res.status(200).json({
        success: true,
        message: "BarberUpdate Backend is running"
    });
});

router.use("/auth", authRoutes);

router.use("/branches", branchRoutes);

router.use("/services", serviceRoutes);

router.use("/barbers", barberRoutes);

router.use("/schedules", scheduleRoutes);

router.use("/promotions", promotionRoutes);

router.use("/bookings", bookingRoutes);

router.use("/reschedules", rescheduleRoutes);

router.use("/reviews", reviewRoutes);

router.use("/favorites", favoriteRoutes);

router.use("/notifications", notificationRoutes);

router.use("/users", userRoutes);

router.use("/salon-settings", salonSettingsRoutes);

router.use("/dashboard", dashboardRoutes);

router.use("/audit", auditRoutes);

module.exports = router;