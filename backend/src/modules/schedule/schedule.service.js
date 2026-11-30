const scheduleRepository = require("./schedule.repository");
const barberRepository = require("../barber/barber.repository");
const branchRepository = require("../branch/branch.repository");
const serviceRepository = require("../service/service.repository");
const bookingRepository = require("../booking/booking.repository");
const authRepository = require("../auth/auth.repository");

const TIMEZONE = "Asia/Ho_Chi_Minh";
const TIMEZONE_OFFSET_MINUTES = 420;
const SLOT_INTERVAL_MINUTES = 15;
const MILLISECONDS_PER_MINUTE = 60000;

const pendingTimeOffCreations = new Set();

const createHttpError = (statusCode, message) => {
    const error = new Error(message);
    error.statusCode = statusCode;
    return error;
};

const normalizeId = (id) => {
    if (typeof id !== "string") return "";
    return id.trim().toLowerCase();
};

const timeToMinutes = (time) => {
    if (typeof time !== "string") return null;

    const match = /^([01]\d|2[0-3]):([0-5]\d)$/.exec(time);

    if (!match) return null;

    return Number(match[1]) * 60 + Number(match[2]);
};

const minutesToTime = (minutes) => {
    const hours = Math.floor(minutes / 60);
    const remainingMinutes = minutes % 60;

    return `${String(hours).padStart(2, "0")}:${String(remainingMinutes).padStart(2, "0")}`;
};

const getVietnamDayStartTimestamp = (date) => {
    const [year, month, day] = date.split("-").map(Number);

    return Date.UTC(year, month - 1, day) -
        TIMEZONE_OFFSET_MINUTES * MILLISECONDS_PER_MINUTE;
};

const getDayOfWeek = (date) => {
    const [year, month, day] = date.split("-").map(Number);
    const weekday = new Date(Date.UTC(year, month - 1, day)).getUTCDay();

    return weekday === 0 ? 7 : weekday;
};

const getEmptyWeeklySchedule = (barberId) => {
    return {
        barberId,
        workingDays: [],
        createdAt: null,
        updatedAt: null
    };
};

const getBarberForManagement = async (barberId) => {
    const normalizedBarberId = normalizeId(barberId);

    if (!normalizedBarberId) {
        throw createHttpError(400, "Invalid barber ID");
    }

    const barber = await barberRepository.findById(
        normalizedBarberId,
        { includeInactive: true }
    );

    if (!barber) {
        throw createHttpError(404, "Barber not found");
    }

    return barber;
};

const getBarberForCurrentUser = async (userId) => {
    const normalizedUserId = normalizeId(userId);

    if (!normalizedUserId) {
        throw createHttpError(401, "Authentication required");
    }

    const user = await authRepository.findById(normalizedUserId);

    if (!user) {
        throw createHttpError(401, "User not found");
    }

    if (user.role !== "BARBER") {
        throw createHttpError(403, "Barber access required");
    }

    const barber = await barberRepository.findByUserId(user.id);

    if (!barber) {
        throw createHttpError(404, "Barber profile not found");
    }

    if (barber.userId !== user.id) {
        throw createHttpError(403, "Barber account is not linked to this profile");
    }

    return barber;
};

const getBranchForBarber = async (barber) => {
    const branch = await branchRepository.findById(
        barber.branchId,
        { includeInactive: true }
    );

    if (!branch) {
        throw createHttpError(404, "Barber branch not found");
    }

    return branch;
};

const validateWorkingHoursWithinBranch = (workingDays, branch) => {
    const openingMinutes = timeToMinutes(branch.openingTime);
    const closingMinutes = timeToMinutes(branch.closingTime);

    if (
        openingMinutes === null ||
        closingMinutes === null ||
        openingMinutes >= closingMinutes
    ) {
        throw createHttpError(
            409,
            "Branch working hours are not configured correctly"
        );
    }

    for (const day of workingDays) {
        for (const shift of day.shifts) {
            const startMinutes = timeToMinutes(shift.startTime);
            const endMinutes = timeToMinutes(shift.endTime);

            if (
                startMinutes === null ||
                endMinutes === null ||
                startMinutes >= endMinutes
            ) {
                throw createHttpError(400, "Invalid working shift");
            }

            if (
                startMinutes < openingMinutes ||
                endMinutes > closingMinutes
            ) {
                throw createHttpError(
                    400,
                    "Working shifts must be within branch opening hours"
                );
            }
        }
    }
};

const getWeeklyScheduleForBarber = async (barber) => {
    const schedule =
        await scheduleRepository.findWeeklyScheduleByBarberId(barber.id);

    return schedule || getEmptyWeeklySchedule(barber.id);
};

const isUnfinishedBooking = (booking, now) => {
    if (booking.status === "IN_PROGRESS") return true;

    if (
        booking.status !== "PENDING" &&
        booking.status !== "CONFIRMED"
    ) {
        return false;
    }

    const endTimestamp = Date.parse(booking.endAt);

    return !Number.isFinite(endTimestamp) || endTimestamp > now;
};

const isBookingWithinWorkingDays = (booking, workingDays) => {
    const startTimestamp = Date.parse(booking.startAt);
    const endTimestamp = Date.parse(booking.endAt);

    if (
        !Number.isFinite(startTimestamp) ||
        !Number.isFinite(endTimestamp) ||
        startTimestamp >= endTimestamp
    ) {
        return false;
    }

    const vietnamDate = new Date(
        startTimestamp + TIMEZONE_OFFSET_MINUTES * MILLISECONDS_PER_MINUTE
    ).toISOString().slice(0, 10);

    const workingDay = workingDays.find(
        (day) => day.dayOfWeek === getDayOfWeek(vietnamDate)
    );

    if (!workingDay || !Array.isArray(workingDay.shifts)) {
        return false;
    }

    const dayStartTimestamp = getVietnamDayStartTimestamp(vietnamDate);

    return workingDay.shifts.some((shift) => {
        const shiftStartMinutes = timeToMinutes(shift.startTime);
        const shiftEndMinutes = timeToMinutes(shift.endTime);

        if (
            shiftStartMinutes === null ||
            shiftEndMinutes === null ||
            shiftStartMinutes >= shiftEndMinutes
        ) {
            return false;
        }

        const shiftStartTimestamp =
            dayStartTimestamp + shiftStartMinutes * MILLISECONDS_PER_MINUTE;

        const shiftEndTimestamp =
            dayStartTimestamp + shiftEndMinutes * MILLISECONDS_PER_MINUTE;

        return (
            startTimestamp >= shiftStartTimestamp &&
            endTimestamp <= shiftEndTimestamp
        );
    });
};

const ensureBookingsWithinNewWeeklySchedule = async (barberId, workingDays) => {
    const bookings = await bookingRepository.findByBarberId(barberId);
    const now = Date.now();

    for (const booking of bookings) {
        if (
            isUnfinishedBooking(booking, now) &&
            !isBookingWithinWorkingDays(booking, workingDays)
        ) {
            throw createHttpError(
                409,
                "Cannot change weekly schedule while active bookings fall outside the new working shifts"
            );
        }
    }
};

const replaceWeeklyScheduleForBarber = async (
    barber, workingDays, auditContext = {}
) => {
    if (!Array.isArray(workingDays)) {
        throw createHttpError(400, "Working days must be an array");
    }

    const branch = await getBranchForBarber(barber);

    validateWorkingHoursWithinBranch(workingDays, branch);

    await ensureBookingsWithinNewWeeklySchedule(barber.id, workingDays);

    return scheduleRepository.replaceWeeklySchedule(
        barber.id,
        workingDays,
        auditContext
    );
};

const getTimeOffForBarber = async (barber) => {
    return scheduleRepository.findTimeOffByBarberId(barber.id);
};

const createTimeOffForBarber = async (
    barber, payload, auditContext = {}
) => {
    if (
        !payload ||
        typeof payload !== "object" ||
        Array.isArray(payload)
    ) {
        throw createHttpError(400, "Invalid time-off information");
    }

    const startTimestamp = Date.parse(payload.startAt);
    const endTimestamp = Date.parse(payload.endAt);

    if (
        !Number.isFinite(startTimestamp) ||
        !Number.isFinite(endTimestamp) ||
        startTimestamp >= endTimestamp
    ) {
        throw createHttpError(400, "Invalid time-off period");
    }

    if (startTimestamp <= Date.now()) {
        throw createHttpError(400, "Time off must start in the future");
    }

    if (pendingTimeOffCreations.has(barber.id)) {
        throw createHttpError(409, "Another time-off request is being processed");
    }

    pendingTimeOffCreations.add(barber.id);

    try {
        const timeOffStartAt = new Date(startTimestamp).toISOString();
        const timeOffEndAt = new Date(endTimestamp).toISOString();

        const overlappingTimeOff =
            await scheduleRepository.findTimeOffOverlappingRange(
                barber.id,
                timeOffStartAt,
                timeOffEndAt
            );

        if (overlappingTimeOff.length > 0) {
            throw createHttpError(
                409,
                "Time-off period overlaps with an existing time-off period"
            );
        }

        const overlappingBookings =
            await bookingRepository.findOverlappingBookings({
                barberId: barber.id,
                startAt: timeOffStartAt,
                endAt: timeOffEndAt
            });

        if (overlappingBookings.length > 0) {
            throw createHttpError(
                409,
                "Time-off period overlaps with an existing booking"
            );
        }

        const reason =
            typeof payload.reason === "string"
                ? payload.reason.trim() || null
                : null;

        return await scheduleRepository.createTimeOff({
            barberId: barber.id,
            startAt: timeOffStartAt,
            endAt: timeOffEndAt,
            reason
        }, auditContext);
    } finally {
        pendingTimeOffCreations.delete(barber.id);
    }
};

const deleteTimeOffForBarber = async (
    barber, timeOffId, auditContext = {}
) => {
    const normalizedTimeOffId = normalizeId(timeOffId);

    const deletedTimeOff = await scheduleRepository.deleteTimeOff(
        normalizedTimeOffId,
        barber.id,
        auditContext
    );

    if (!deletedTimeOff) {
        throw createHttpError(404, "Time-off period not found");
    }

    return deletedTimeOff;
};

const getMyWeeklySchedule = async (userId) => {
    const barber = await getBarberForCurrentUser(userId);

    return getWeeklyScheduleForBarber(barber);
};

const replaceMyWeeklySchedule = async (
    userId, workingDays, auditContext = {}
) => {
    const barber = await getBarberForCurrentUser(userId);

    return replaceWeeklyScheduleForBarber(
        barber,
        workingDays,
        { ...auditContext, actorUserId: barber.userId }
    );
};

const getMyTimeOff = async (userId) => {
    const barber = await getBarberForCurrentUser(userId);

    return getTimeOffForBarber(barber);
};

const createMyTimeOff = async (
    userId, payload, auditContext = {}
) => {
    const barber = await getBarberForCurrentUser(userId);

    return createTimeOffForBarber(
        barber,
        payload,
        { ...auditContext, actorUserId: barber.userId }
    );
};

const deleteMyTimeOff = async (
    userId, timeOffId, auditContext = {}
) => {
    const barber = await getBarberForCurrentUser(userId);

    return deleteTimeOffForBarber(
        barber,
        timeOffId,
        { ...auditContext, actorUserId: barber.userId }
    );
};

const getAdminWeeklySchedule = async (barberId) => {
    const barber = await getBarberForManagement(barberId);

    return getWeeklyScheduleForBarber(barber);
};

const replaceAdminWeeklySchedule = async (
    barberId, workingDays, auditContext = {}
) => {
    const barber = await getBarberForManagement(barberId);

    return replaceWeeklyScheduleForBarber(
        barber,
        workingDays,
        auditContext
    );
};

const getAdminTimeOff = async (barberId) => {
    const barber = await getBarberForManagement(barberId);

    return getTimeOffForBarber(barber);
};

const createAdminTimeOff = async (
    barberId, payload, auditContext = {}
) => {
    const barber = await getBarberForManagement(barberId);

    return createTimeOffForBarber(
        barber,
        payload,
        auditContext
    );
};

const deleteAdminTimeOff = async (
    barberId, timeOffId, auditContext = {}
) => {
    const barber = await getBarberForManagement(barberId);

    return deleteTimeOffForBarber(
        barber,
        timeOffId,
        auditContext
    );
};

const getAvailability = async ({
    barberId,
    serviceId,
    date,
    excludeBookingId = null
}) => {
    const normalizedBarberId = normalizeId(barberId);
    const normalizedServiceId = normalizeId(serviceId);

    const barber = await barberRepository.findById(
        normalizedBarberId,
        { includeInactive: true }
    );

    if (!barber || barber.status !== "ACTIVE") {
        throw createHttpError(404, "Barber is not available");
    }

    const branch = await getBranchForBarber(barber);

    if (branch.status !== "ACTIVE") {
        throw createHttpError(404, "Barber branch is not available");
    }

    const service = await serviceRepository.findById(
        normalizedServiceId,
        { includeInactive: true }
    );

    if (!service || service.status !== "ACTIVE") {
        throw createHttpError(404, "Service is not available");
    }

    if (
        !Array.isArray(barber.serviceIds) ||
        !barber.serviceIds.includes(service.id)
    ) {
        throw createHttpError(400, "Service is not assigned to this barber");
    }

    if (
        !Number.isInteger(service.durationMinutes) ||
        service.durationMinutes <= 0
    ) {
        throw createHttpError(409, "Service duration is invalid");
    }

    const weeklySchedule = await getWeeklyScheduleForBarber(barber);

    const dayOfWeek = getDayOfWeek(date);

    const workingDay = weeklySchedule.workingDays.find(
        (day) => day.dayOfWeek === dayOfWeek
    );

    const result = {
        barberId: barber.id,
        serviceId: service.id,
        date,
        timezone: TIMEZONE,
        durationMinutes: service.durationMinutes,
        slotIntervalMinutes: SLOT_INTERVAL_MINUTES,
        slots: []
    };

    if (!workingDay) return result;

    const openingMinutes = timeToMinutes(branch.openingTime);
    const closingMinutes = timeToMinutes(branch.closingTime);

    if (
        openingMinutes === null ||
        closingMinutes === null ||
        openingMinutes >= closingMinutes
    ) {
        throw createHttpError(
            409,
            "Branch working hours are not configured correctly"
        );
    }

    const dayStartTimestamp = getVietnamDayStartTimestamp(date);

    const dayEndTimestamp =
        dayStartTimestamp + 24 * 60 * MILLISECONDS_PER_MINUTE;

    const timeOffList =
        await scheduleRepository.findTimeOffOverlappingRange(
            barber.id,
            new Date(dayStartTimestamp).toISOString(),
            new Date(dayEndTimestamp).toISOString()
        );

    const timeOffRanges = timeOffList.map((timeOff) => ({
        start: Date.parse(timeOff.startAt),
        end: Date.parse(timeOff.endAt)
    }));

    const overlappingBookings =
        await bookingRepository.findOverlappingBookings({
            barberId: barber.id,
            startAt: new Date(dayStartTimestamp).toISOString(),
            endAt: new Date(dayEndTimestamp).toISOString(),
            excludeBookingId
        });

    const bookingRanges = overlappingBookings.map((booking) => ({
        start: Date.parse(booking.startAt),
        end: Date.parse(booking.endAt)
    }));

    const now = Date.now();

    for (const shift of workingDay.shifts) {
        const shiftStartMinutes = timeToMinutes(shift.startTime);
        const shiftEndMinutes = timeToMinutes(shift.endTime);

        if (
            shiftStartMinutes === null ||
            shiftEndMinutes === null
        ) {
            continue;
        }

        const startMinutes = Math.max(
            shiftStartMinutes,
            openingMinutes
        );

        const endMinutes = Math.min(
            shiftEndMinutes,
            closingMinutes
        );

        const firstSlotMinute =
            Math.ceil(startMinutes / SLOT_INTERVAL_MINUTES) *
            SLOT_INTERVAL_MINUTES;

        for (
            let slotStart = firstSlotMinute;
            slotStart + service.durationMinutes <= endMinutes;
            slotStart += SLOT_INTERVAL_MINUTES
        ) {
            const slotEnd = slotStart + service.durationMinutes;

            const startTimestamp =
                dayStartTimestamp + slotStart * MILLISECONDS_PER_MINUTE;

            const endTimestamp =
                dayStartTimestamp + slotEnd * MILLISECONDS_PER_MINUTE;

            if (startTimestamp <= now) continue;

            const overlapsTimeOff = timeOffRanges.some((timeOff) => {
                return (
                    startTimestamp < timeOff.end &&
                    endTimestamp > timeOff.start
                );
            });

            if (overlapsTimeOff) continue;

            const overlapsBooking = bookingRanges.some((booking) => {
                return (
                    startTimestamp < booking.end &&
                    endTimestamp > booking.start
                );
            });

            if (overlapsBooking) continue;

            const startTime = minutesToTime(slotStart);
            const endTime = minutesToTime(slotEnd);

            result.slots.push({
                startTime,
                endTime,
                startAt: `${date}T${startTime}:00+07:00`,
                endAt: `${date}T${endTime}:00+07:00`
            });
        }
    }

    result.slots.sort((a, b) => {
        return a.startTime.localeCompare(b.startTime);
    });

    return result;
};

module.exports = {
    getMyWeeklySchedule,
    replaceMyWeeklySchedule,
    getMyTimeOff,
    createMyTimeOff,
    deleteMyTimeOff,
    getAdminWeeklySchedule,
    replaceAdminWeeklySchedule,
    getAdminTimeOff,
    createAdminTimeOff,
    deleteAdminTimeOff,
    getAvailability
};