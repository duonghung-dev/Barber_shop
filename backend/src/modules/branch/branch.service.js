const branchRepository = require("./branch.repository");
const barberRepository = require("../barber/barber.repository");
const bookingRepository = require("../booking/booking.repository");
const scheduleRepository = require("../schedule/schedule.repository");

const BRANCH_EDITABLE_FIELDS = [
    "name",
    "address",
    "phoneNumber",
    "openingTime",
    "closingTime",
    "imageUrl",
    "description"
];

const OCCUPIED_BOOKING_STATUSES = new Set([
    "PENDING",
    "CONFIRMED",
    "IN_PROGRESS"
]);

const VIETNAM_OFFSET_MS = 7 * 60 * 60 * 1000;

const BRANCH_OPTIONAL_FIELDS = [
    "phoneNumber",
    "imageUrl",
    "description"
];

const createHttpError = (statusCode, message) => {
    const error = new Error(message);
    error.statusCode = statusCode;
    return error;
};

const normalizeBranchPayload = (payload) => {
    const normalizedPayload = {};

    for (const field of BRANCH_EDITABLE_FIELDS) {
        if (!Object.hasOwn(payload, field)) {
            continue;
        }

        const value = payload[field];

        if (typeof value === "string") {
            const trimmedValue = value.trim();

            if (
                BRANCH_OPTIONAL_FIELDS.includes(field) &&
                trimmedValue === ""
            ) {
                normalizedPayload[field] = null;
            } else {
                normalizedPayload[field] = trimmedValue;
            }
        } else {
            normalizedPayload[field] = value;
        }
    }

    return normalizedPayload;
};

const validateOperatingHours = (openingTime, closingTime) => {
    if (openingTime >= closingTime) {
        throw createHttpError(
            400,
            "Closing time must be later than opening time"
        );
    }
};

const getUnfinishedBranchBookings = async (branchId) => {
    const bookings = await bookingRepository.findAll({
        branchId
    });

    const now = Date.now();

    return bookings.filter((booking) => {
        if (!OCCUPIED_BOOKING_STATUSES.has(booking.status)) {
            return false;
        }

        if (booking.status === "IN_PROGRESS") {
            return true;
        }

        const endTimestamp = Date.parse(booking.endAt);

        return Number.isFinite(endTimestamp) && endTimestamp > now;
    });
};

const getVietnamDateTimeParts = (value) => {
    const timestamp = Date.parse(value);

    if (!Number.isFinite(timestamp)) {
        throw createHttpError(409, "Booking time is invalid");
    }

    const localDate = new Date(timestamp + VIETNAM_OFFSET_MS);

    return {
        date: localDate.toISOString().slice(0, 10),
        minutes: localDate.getUTCHours() * 60 + localDate.getUTCMinutes()
    };
};

const getMinutesFromTime = (time) => {
    const [hours, minutes] = time.split(":").map(Number);
    return hours * 60 + minutes;
};

const ensureBookingsWithinOpeningHours = (bookings, openingTime, closingTime) => {
    const openingMinutes = getMinutesFromTime(openingTime);
    const closingMinutes = getMinutesFromTime(closingTime);

    for (const booking of bookings) {
        const start = getVietnamDateTimeParts(booking.startAt);
        const end = getVietnamDateTimeParts(booking.endAt);

        if (
            start.date !== end.date ||
            start.minutes < openingMinutes ||
            end.minutes > closingMinutes
        ) {
            throw createHttpError(
                409,
                "Cannot change branch hours while active bookings fall outside the new hours"
            );
        }
    }
};

const ensureWorkingShiftsWithinOpeningHours = async (
    branchId,
    openingTime,
    closingTime
) => {
    const barbers = await barberRepository.findAll({
        includeInactive: true
    });

    const openingMinutes = getMinutesFromTime(openingTime);
    const closingMinutes = getMinutesFromTime(closingTime);

    for (const barber of barbers) {
        if (barber.branchId !== branchId) {
            continue;
        }

        const schedule = await scheduleRepository.findWeeklyScheduleByBarberId(
            barber.id
        );

        if (!schedule) {
            continue;
        }

        for (const day of schedule.workingDays) {
            for (const shift of day.shifts) {
                const shiftStart = getMinutesFromTime(shift.startTime);
                const shiftEnd = getMinutesFromTime(shift.endTime);

                if (
                    shiftStart < openingMinutes ||
                    shiftEnd > closingMinutes
                ) {
                    throw createHttpError(
                        409,
                        "Cannot change branch hours while barber shifts fall outside the new hours"
                    );
                }
            }
        }
    }
};

const filterBranchesBySearch = (branches, search) => {
    if (search === undefined) {
        return branches;
    }

    if (
        typeof search !== "string" ||
        search.trim().length > 100
    ) {
        throw createHttpError(
            400,
            "Search must not exceed 100 characters"
        );
    }

    const keyword = search.trim().toLowerCase();

    if (keyword === "") {
        return branches;
    }

    return branches.filter((branch) => {
        const name = branch.name.toLowerCase();
        const address = branch.address.toLowerCase();

        return (
            name.includes(keyword) ||
            address.includes(keyword)
        );
    });
};

const getPublicBranches = async ({ search } = {}) => {
    const branches = await branchRepository.findAll({
        includeInactive: false
    });

    return filterBranchesBySearch(branches, search);
};

const getPublicBranchById = async (id) => {
    const branch = await branchRepository.findById(id, {
        includeInactive: false
    });

    if (!branch) {
        throw createHttpError(
            404,
            "Branch not found"
        );
    }

    return branch;
};

const getAdminBranches = async ({
    search,
    status
} = {}) => {
    let branches = await branchRepository.findAll({
        includeInactive: true
    });

    if (status !== undefined && status !== "ALL") {
        if (!["ACTIVE", "INACTIVE"].includes(status)) {
            throw createHttpError(
                400,
                "Invalid branch status filter"
            );
        }

        branches = branches.filter(
            (branch) => branch.status === status
        );
    }

    return filterBranchesBySearch(branches, search);
};

const getAdminBranchById = async (id) => {
    const branch = await branchRepository.findById(id, {
        includeInactive: true
    });

    if (!branch) {
        throw createHttpError(
            404,
            "Branch not found"
        );
    }

    return branch;
};

const createBranch = async (payload, auditContext = {}) => {
    const normalizedPayload = normalizeBranchPayload(
        payload
    );

    validateOperatingHours(
        normalizedPayload.openingTime,
        normalizedPayload.closingTime
    );

    const createdBranch = await branchRepository.createBranch(
        normalizedPayload,
        auditContext
    );

    return createdBranch;
};

const updateBranch = async (id, payload, auditContext = {}) => {
    const existingBranch = await branchRepository.findById(
        id,
        {
            includeInactive: true
        }
    );

    if (!existingBranch) {
        throw createHttpError(
            404,
            "Branch not found"
        );
    }

    const normalizedPayload = normalizeBranchPayload(
        payload
    );

    const openingTime =
        normalizedPayload.openingTime ??
        existingBranch.openingTime;

    const closingTime =
        normalizedPayload.closingTime ??
        existingBranch.closingTime;

    validateOperatingHours(
        openingTime,
        closingTime
    );

    if (
        openingTime !== existingBranch.openingTime ||
        closingTime !== existingBranch.closingTime
    ) {
        const unfinishedBookings = await getUnfinishedBranchBookings(id);

        ensureBookingsWithinOpeningHours(
            unfinishedBookings,
            openingTime,
            closingTime
        );

        await ensureWorkingShiftsWithinOpeningHours(
            id,
            openingTime,
            closingTime
        );
    }

    const updatedBranch = await branchRepository.updateBranch(
        id,
        normalizedPayload,
        auditContext
    );

    if (!updatedBranch) {
        throw createHttpError(
            404,
            "Branch not found"
        );
    }

    return updatedBranch;
};

const changeBranchStatus = async (id, status, auditContext = {}) => {
    const existingBranch = await branchRepository.findById(
        id,
        {
            includeInactive: true
        }
    );

    if (!existingBranch) {
        throw createHttpError(
            404,
            "Branch not found"
        );
    }

    if (!["ACTIVE", "INACTIVE"].includes(status)) {
        throw createHttpError(
            400,
            "Invalid branch status"
        );
    }

    if (existingBranch.status === status) {
        return existingBranch;
    }

    if (status === "INACTIVE") {
        const unfinishedBookings = await getUnfinishedBranchBookings(id);

        if (unfinishedBookings.length > 0) {
            throw createHttpError(
                409,
                "Cannot deactivate branch while active bookings remain"
            );
        }
    }

    const updatedBranch =
        await branchRepository.changeBranchStatus(
            id,
            status,
            auditContext
        );

    if (!updatedBranch) {
        throw createHttpError(
            404,
            "Branch not found"
        );
    }

    return updatedBranch;
};

module.exports = {
    getPublicBranches,
    getPublicBranchById,
    getAdminBranches,
    getAdminBranchById,
    createBranch,
    updateBranch,
    changeBranchStatus
};