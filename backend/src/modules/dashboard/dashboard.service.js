
const dashboardRepository = require("./dashboard.repository");
const authRepository = require("../auth/auth.repository");
const { BOOKING_STATUSES } = require("../booking/booking.repository");

const DAY_MS = 24 * 60 * 60 * 1000;
const VIETNAM_OFFSET_MS = 7 * 60 * 60 * 1000;

const createHttpError = (statusCode, message) => {
    const error = new Error(message);
    error.statusCode = statusCode;
    return error;
};

const normalizeId = (value) => {
    return typeof value === "string"
        ? value.trim().toLowerCase()
        : "";
};

const requireActiveUser = async (userId, requiredRole) => {
    const normalizedUserId = normalizeId(userId);

    if (!normalizedUserId) {
        throw createHttpError(401, "Authentication is required");
    }

    const user = await authRepository.findById(normalizedUserId);

    if (!user) {
        throw createHttpError(401, "User account not found");
    }

    if ((user.status ?? "ACTIVE") !== "ACTIVE") {
        throw createHttpError(403, "User account is inactive");
    }

    if (user.role !== requiredRole) {
        throw createHttpError(403, `${requiredRole} access is required`);
    }

    return user;
};

const getPeriod = (filters) => {
    const from = filters?.from;
    const to = filters?.to;
    const branchId = filters?.branchId
        ? normalizeId(filters.branchId)
        : null;

    const datePattern = /^\d{4}-\d{2}-\d{2}$/;

    if (
        typeof from !== "string" ||
        typeof to !== "string" ||
        !datePattern.test(from) ||
        !datePattern.test(to)
    ) {
        throw createHttpError(400, "A valid date range is required");
    }

    const fromDay = Date.parse(`${from}T00:00:00.000Z`);
    const toDay = Date.parse(`${to}T00:00:00.000Z`);

    if (
        !Number.isFinite(fromDay) ||
        !Number.isFinite(toDay) ||
        new Date(fromDay).toISOString().slice(0, 10) !== from ||
        new Date(toDay).toISOString().slice(0, 10) !== to ||
        fromDay > toDay ||
        (toDay - fromDay) / DAY_MS + 1 > 366
    ) {
        throw createHttpError(400, "Invalid date range");
    }

    return {
        from,
        to,
        branchId,
        startFrom: new Date(fromDay - VIETNAM_OFFSET_MS).toISOString(),
        startTo: new Date(toDay + DAY_MS - VIETNAM_OFFSET_MS).toISOString()
    };
};

const toRepositoryFilters = (period) => {
    return {
        branchId: period.branchId || undefined,
        startFrom: period.startFrom,
        startTo: period.startTo
    };
};

const toPublicPeriod = (period) => {
    return {
        from: period.from,
        to: period.to,
        branchId: period.branchId
    };
};

const getVietnamDate = (dateTime) => {
    const timestamp = Date.parse(dateTime);

    if (!Number.isFinite(timestamp)) {
        throw createHttpError(500, "Booking contains an invalid start time");
    }

    return new Date(timestamp + VIETNAM_OFFSET_MS)
        .toISOString()
        .slice(0, 10);
};

const getCompletedPrice = (booking) => {
    if (booking.status !== BOOKING_STATUSES.COMPLETED) {
        return 0;
    }

    if (
        !Number.isSafeInteger(booking.finalPrice) ||
        booking.finalPrice < 0
    ) {
        throw createHttpError(500, "Completed booking has an invalid final price");
    }

    return booking.finalPrice;
};

const addAmount = (current, amount) => {
    const sum = current + amount;

    if (!Number.isSafeInteger(sum)) {
        throw createHttpError(500, "Statistics amount exceeds the supported range");
    }

    return sum;
};

const getStatusCounts = () => {
    return Object.fromEntries(
        Object.values(BOOKING_STATUSES).map((status) => [status, 0])
    );
};

const getPercentage = (part, total) => {
    return total === 0
        ? 0
        : Math.round((part / total) * 10000) / 100;
};

const summarizeBookings = (bookings) => {
    const bookingsByStatus = getStatusCounts();
    let estimatedRevenue = 0;

    for (const booking of bookings) {
        if (Object.hasOwn(bookingsByStatus, booking.status)) {
            bookingsByStatus[booking.status] += 1;
        }

        estimatedRevenue = addAmount(
            estimatedRevenue,
            getCompletedPrice(booking)
        );
    }

    const totalBookings = bookings.length;
    const completedBookings =
        bookingsByStatus[BOOKING_STATUSES.COMPLETED];
    const cancelledBookings =
        bookingsByStatus[BOOKING_STATUSES.CANCELLED];

    return {
        totalBookings,
        bookingsByStatus,
        completedBookings,
        cancelledBookings,
        estimatedRevenue,
        completionRate: getPercentage(completedBookings, totalBookings),
        cancellationRate: getPercentage(cancelledBookings, totalBookings)
    };
};

const getGroupKey = (date, groupBy) => {
    if (groupBy === "month") {
        return date.slice(0, 7);
    }

    if (groupBy === "week") {
        const dateValue = Date.parse(`${date}T00:00:00.000Z`);
        const weekday = new Date(dateValue).getUTCDay();
        const daysSinceMonday = (weekday + 6) % 7;

        return new Date(dateValue - daysSinceMonday * DAY_MS)
            .toISOString()
            .slice(0, 10);
    }

    return date;
};

const buildBookingSeries = (bookings, period, groupBy) => {
    const groups = new Map();
    const fromDay = Date.parse(`${period.from}T00:00:00.000Z`);
    const toDay = Date.parse(`${period.to}T00:00:00.000Z`);

    for (let current = fromDay; current <= toDay; current += DAY_MS) {
        const date = new Date(current).toISOString().slice(0, 10);
        const key = getGroupKey(date, groupBy);

        if (!groups.has(key)) {
            groups.set(key, {
                period: key,
                totalBookings: 0,
                bookingsByStatus: getStatusCounts(),
                completedBookings: 0,
                cancelledBookings: 0,
                estimatedRevenue: 0
            });
        }
    }

    for (const booking of bookings) {
        const key = getGroupKey(getVietnamDate(booking.startAt), groupBy);
        const group = groups.get(key);

        if (!group) {
            continue;
        }

        group.totalBookings += 1;

        if (Object.hasOwn(group.bookingsByStatus, booking.status)) {
            group.bookingsByStatus[booking.status] += 1;
        }

        if (booking.status === BOOKING_STATUSES.COMPLETED) {
            group.completedBookings += 1;
        }

        if (booking.status === BOOKING_STATUSES.CANCELLED) {
            group.cancelledBookings += 1;
        }

        group.estimatedRevenue = addAmount(
            group.estimatedRevenue,
            getCompletedPrice(booking)
        );
    }

    return Array.from(groups.values());
};

const getAdminOverview = async (adminUserId, filters) => {
    await requireActiveUser(adminUserId, "ADMIN");

    const period = getPeriod(filters);
    const { bookings, barbers, branches } =
        await dashboardRepository.getAdminOverviewData(
            toRepositoryFilters(period)
        );

    return {
        period: toPublicPeriod(period),
        ...summarizeBookings(bookings),
        totalBarbers: barbers.length,
        activeBarbers: barbers.filter((item) => item.status === "ACTIVE").length,
        totalBranches: branches.length,
        activeBranches: branches.filter((item) => item.status === "ACTIVE").length
    };
};

const getAdminBookingStatistics = async (adminUserId, filters) => {
    await requireActiveUser(adminUserId, "ADMIN");

    const period = getPeriod(filters);
    const groupBy = filters?.groupBy ?? "day";

    if (!["day", "week", "month"].includes(groupBy)) {
        throw createHttpError(400, "Invalid groupBy");
    }

    const { bookings } = await dashboardRepository.getAdminBookingData(
        toRepositoryFilters(period)
    );

    return {
        period: toPublicPeriod(period),
        groupBy,
        ...summarizeBookings(bookings),
        series: buildBookingSeries(bookings, period, groupBy)
    };
};

const getAdminBarberStatistics = async (adminUserId, filters) => {
    await requireActiveUser(adminUserId, "ADMIN");

    const period = getPeriod(filters);
    const { bookings, barbers, branches } =
        await dashboardRepository.getAdminBarberData(
            toRepositoryFilters(period)
        );

    const branchNames = new Map(
        branches.map((branch) => [normalizeId(branch.id), branch.name ?? null])
    );

    const results = barbers.map((barber) => {
        const barberId = normalizeId(barber.id);
        const branchId = normalizeId(barber.branchId) || null;
        const barberBookings = bookings.filter(
            (booking) => normalizeId(booking.barberId) === barberId
        );

        return {
            barberId,
            barberName: barber.fullName ?? barber.name ?? null,
            branchId,
            branchName: branchNames.get(branchId) ?? null,
            status: barber.status,
            ...summarizeBookings(barberBookings)
        };
    });

    results.sort((first, second) => {
        return second.completedBookings - first.completedBookings ||
            second.estimatedRevenue - first.estimatedRevenue ||
            first.barberId.localeCompare(second.barberId);
    });

    return {
        period: toPublicPeriod(period),
        ...summarizeBookings(bookings),
        barbers: results
    };
};

const getAdminBranchStatistics = async (adminUserId, filters) => {
    await requireActiveUser(adminUserId, "ADMIN");

    const period = getPeriod(filters);
    const { bookings, branches } =
        await dashboardRepository.getAdminBranchData(
            toRepositoryFilters(period)
        );

    const results = branches.map((branch) => {
        const branchId = normalizeId(branch.id);
        const branchBookings = bookings.filter(
            (booking) => normalizeId(booking.branchId) === branchId
        );

        return {
            branchId,
            branchName: branch.name ?? null,
            status: branch.status,
            ...summarizeBookings(branchBookings)
        };
    });

    results.sort((first, second) => {
        return second.completedBookings - first.completedBookings ||
            second.estimatedRevenue - first.estimatedRevenue ||
            first.branchId.localeCompare(second.branchId);
    });

    return {
        period: toPublicPeriod(period),
        ...summarizeBookings(bookings),
        branches: results
    };
};

const getBarberDashboard = async (barberUserId) => {
    const user = await requireActiveUser(barberUserId, "BARBER");
    const { barber, bookings } =
        await dashboardRepository.getBarberDashboardData(user.id);

    if (!barber) {
        throw createHttpError(404, "Barber profile not found");
    }

    if (barber.status !== "ACTIVE") {
        throw createHttpError(403, "Barber account is inactive");
    }

    const now = Date.now();
    const today = new Date(now + VIETNAM_OFFSET_MS)
        .toISOString()
        .slice(0, 10);
    const todayBookings = bookings.filter(
        (booking) => getVietnamDate(booking.startAt) === today
    );
    const todaySummary = summarizeBookings(todayBookings);
    const upcomingBookings = bookings.filter((booking) => {
        return [
            BOOKING_STATUSES.PENDING,
            BOOKING_STATUSES.CONFIRMED
        ].includes(booking.status) && Date.parse(booking.startAt) > now;
    });

    return {
        date: today,
        barberId: barber.id,
        barberName: barber.fullName ?? barber.name ?? user.fullName ?? null,
        branchId: barber.branchId ?? null,
        totalBookingsToday: todaySummary.totalBookings,
        bookingsByStatusToday: todaySummary.bookingsByStatus,
        completedBookingsToday: todaySummary.completedBookings,
        cancelledBookingsToday: todaySummary.cancelledBookings,
        estimatedRevenueToday: todaySummary.estimatedRevenue,
        upcomingBookings: upcomingBookings.length,
        inProgressBookings: bookings.filter(
            (booking) => booking.status === BOOKING_STATUSES.IN_PROGRESS
        ).length,
        completedBookingsTotal: bookings.filter(
            (booking) => booking.status === BOOKING_STATUSES.COMPLETED
        ).length
    };
};

module.exports = {
    getAdminOverview,
    getAdminBookingStatistics,
    getAdminBarberStatistics,
    getAdminBranchStatistics,
    getBarberDashboard
};
