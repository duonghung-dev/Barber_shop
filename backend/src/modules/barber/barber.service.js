const barberRepository = require("./barber.repository");
const branchRepository = require("../branch/branch.repository");
const serviceRepository = require("../service/service.repository");
const bookingRepository = require("../booking/booking.repository");

const BARBER_EDITABLE_FIELDS = [
    "branchId",
    "name",
    "bio",
    "experienceYears",
    "imageUrl"
];

const BARBER_OPTIONAL_FIELDS = [
    "bio",
    "imageUrl"
];

const BARBER_STATUSES = [
    "ACTIVE",
    "INACTIVE"
];

const OCCUPIED_BOOKING_STATUSES = new Set([
    "PENDING",
    "CONFIRMED",
    "IN_PROGRESS"
]);

const UUID_REGEX =
    /^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$/;

const createHttpError = (statusCode, message) => {
    const error = new Error(message);
    error.statusCode = statusCode;
    return error;
};

const isUnfinishedBooking = (booking, now) => {
    if (!OCCUPIED_BOOKING_STATUSES.has(booking.status)) {
        return false;
    }

    if (booking.status === "IN_PROGRESS") {
        return true;
    }

    const endTimestamp = Date.parse(booking.endAt);

    return Number.isFinite(endTimestamp) && endTimestamp > now;
};

const getUnfinishedBarberBookings = async (barberId) => {
    const bookings = await bookingRepository.findByBarberId(barberId);
    const now = Date.now();

    return bookings.filter(
        (booking) => isUnfinishedBooking(booking, now)
    );
};

const normalizeBarberPayload = (payload) => {
    const normalizedPayload = {};

    for (const field of BARBER_EDITABLE_FIELDS) {
        if (!Object.hasOwn(payload, field)) {
            continue;
        }

        const value = payload[field];

        if (typeof value === "string") {
            const trimmedValue = value.trim();

            if (
                BARBER_OPTIONAL_FIELDS.includes(field) &&
                trimmedValue === ""
            ) {
                normalizedPayload[field] = null;
            } else if (field === "branchId") {
                normalizedPayload[field] = trimmedValue.toLowerCase();
            } else {
                normalizedPayload[field] = trimmedValue;
            }
        } else {
            normalizedPayload[field] = value;
        }
    }

    return normalizedPayload;
};

const ensureActiveBranch = async (branchId) => {
    const branch = await branchRepository.findById(
        branchId,
        { includeInactive: true }
    );

    if (!branch) {
        throw createHttpError(404, "Branch not found");
    }

    if (branch.status !== "ACTIVE") {
        throw createHttpError(
            400,
            "Cannot assign barber to an inactive branch"
        );
    }

    return branch;
};

const ensureActiveService = async (serviceId) => {
    const service = await serviceRepository.findById(
        serviceId,
        { includeInactive: true }
    );

    if (!service) {
        throw createHttpError(404, "Service not found");
    }

    if (service.status !== "ACTIVE") {
        throw createHttpError(
            400,
            "Cannot assign an inactive service to a barber"
        );
    }

    return service;
};

const ensureBarberExists = async (id) => {
    const barber = await barberRepository.findById(
        id,
        { includeInactive: true }
    );

    if (!barber) {
        throw createHttpError(404, "Barber not found");
    }

    return barber;
};

const filterBarbersBySearch = (barbers, search) => {
    if (search === undefined) {
        return barbers;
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
        return barbers;
    }

    return barbers.filter((barber) => {
        const name = barber.name.toLowerCase();
        const bio = (barber.bio ?? "").toLowerCase();

        return (
            name.includes(keyword) ||
            bio.includes(keyword)
        );
    });
};

const filterBarbersByBranch = (barbers, branchId) => {
    if (branchId === undefined) {
        return barbers;
    }

    if (
        typeof branchId !== "string" ||
        !UUID_REGEX.test(branchId)
    ) {
        throw createHttpError(
            400,
            "Invalid branch ID filter"
        );
    }

    const normalizedId = branchId.toLowerCase();

    return barbers.filter(
        (barber) => barber.branchId === normalizedId
    );
};

const filterBarbersByService = (barbers, serviceId) => {
    if (serviceId === undefined) {
        return barbers;
    }

    if (
        typeof serviceId !== "string" ||
        !UUID_REGEX.test(serviceId)
    ) {
        throw createHttpError(
            400,
            "Invalid service ID filter"
        );
    }

    const normalizedId = serviceId.toLowerCase();

    return barbers.filter(
        (barber) => barber.serviceIds.includes(normalizedId)
    );
};

const getVisibleBarber = async (barber) => {
    const branch = await branchRepository.findById(
        barber.branchId
    );

    if (!branch) {
        return null;
    }

    const activeServiceIds = [];

    for (const serviceId of barber.serviceIds) {
        const service = await serviceRepository.findById(
            serviceId
        );

        if (service) {
            activeServiceIds.push(serviceId);
        }
    }

    return {
        ...barber,
        serviceIds: activeServiceIds
    };
};

const getPublicBarbers = async ({
    search,
    branchId,
    serviceId
} = {}) => {
    let barbers = await barberRepository.findAll({
        includeInactive: false
    });

    const visibleBarbers = [];

    for (const barber of barbers) {
        const visibleBarber = await getVisibleBarber(barber);

        if (visibleBarber) {
            visibleBarbers.push(visibleBarber);
        }
    }

    barbers = filterBarbersBySearch(visibleBarbers, search);
    barbers = filterBarbersByBranch(barbers, branchId);
    barbers = filterBarbersByService(barbers, serviceId);

    return barbers;
};

const getPublicBarberById = async (id) => {
    const normalizedId = id.toLowerCase();

    const barber = await barberRepository.findById(
        normalizedId,
        { includeInactive: false }
    );

    if (!barber) {
        throw createHttpError(404, "Barber not found");
    }

    const visibleBarber = await getVisibleBarber(barber);

    if (!visibleBarber) {
        throw createHttpError(404, "Barber not found");
    }

    return visibleBarber;
};

const getAdminBarbers = async ({
    search,
    branchId,
    serviceId,
    status
} = {}) => {
    let barbers = await barberRepository.findAll({
        includeInactive: true
    });

    if (status !== undefined && status !== "ALL") {
        if (
            typeof status !== "string" ||
            !BARBER_STATUSES.includes(status)
        ) {
            throw createHttpError(
                400,
                "Invalid barber status filter"
            );
        }

        barbers = barbers.filter(
            (barber) => barber.status === status
        );
    }

    barbers = filterBarbersBySearch(barbers, search);
    barbers = filterBarbersByBranch(barbers, branchId);
    barbers = filterBarbersByService(barbers, serviceId);

    return barbers;
};

const getAdminBarberById = async (id) => {
    return ensureBarberExists(id.toLowerCase());
};

const createBarber = async (payload, auditContext = {}) => {
    const normalizedPayload = normalizeBarberPayload(payload);

    await ensureActiveBranch(normalizedPayload.branchId);

    const createdBarber = await barberRepository.createBarber(
        normalizedPayload,
        auditContext
    );

    return createdBarber;
};

const updateBarber = async (
    id,
    payload,
    actorUserId = null,
    auditContext = {}
) => {
    const normalizedId = id.toLowerCase();

    const existingBarber = await ensureBarberExists(
        normalizedId
    );

    const normalizedPayload = normalizeBarberPayload(
        payload
    );

    if (Object.hasOwn(normalizedPayload, "branchId")) {
        await ensureActiveBranch(normalizedPayload.branchId);

        if (normalizedPayload.branchId !== existingBarber.branchId) {
            const unfinishedBookings =
                await getUnfinishedBarberBookings(normalizedId);

            const hasActiveBookings = unfinishedBookings.length > 0;

            if (hasActiveBookings) {
                throw createHttpError(
                    409,
                    "Cannot change barber branch while active bookings remain"
                );
            }
        }
    }

    const updatedBarber = await barberRepository.updateBarber(
        normalizedId,
        normalizedPayload,
        { ...auditContext, actorUserId }
    );

    if (!updatedBarber) {
        throw createHttpError(404, "Barber not found");
    }

    return updatedBarber;
};

const changeBarberStatus = async (id, status, auditContext = {}) => {
    const normalizedId = id.toLowerCase();

    const existingBarber = await ensureBarberExists(
        normalizedId
    );

    if (!BARBER_STATUSES.includes(status)) {
        throw createHttpError(400, "Invalid barber status");
    }

    if (existingBarber.status === status) {
        return existingBarber;
    }

    if (status === "ACTIVE") {
        await ensureActiveBranch(existingBarber.branchId);
    }

    if (status === "INACTIVE") {
        const unfinishedBookings =
            await getUnfinishedBarberBookings(normalizedId);

        if (unfinishedBookings.length > 0) {
            throw createHttpError(
                409,
                "Cannot deactivate barber while active bookings remain"
            );
        }
    }

    const updatedBarber = await barberRepository.changeBarberStatus(
        normalizedId,
        status,
        auditContext
    );

    if (!updatedBarber) {
        throw createHttpError(404, "Barber not found");
    }

    return updatedBarber;
};

const replaceBarberServices = async (id, serviceIds, auditContext = {}) => {
    const normalizedId = id.toLowerCase();

    const existingBarber = await ensureBarberExists(
        normalizedId
    );

    if (!Array.isArray(serviceIds)) {
        throw createHttpError(
            400,
            "Service IDs must be an array"
        );
    }

    const normalizedServiceIds = serviceIds.map(
        (serviceId) => serviceId.toLowerCase()
    );

    for (const serviceId of normalizedServiceIds) {
        await ensureActiveService(serviceId);
    }

    const updatedServiceIds = new Set(normalizedServiceIds);

    const removedServiceIds = new Set(
        existingBarber.serviceIds.filter(
            (serviceId) => !updatedServiceIds.has(serviceId)
        )
    );

    if (removedServiceIds.size > 0) {
        const unfinishedBookings =
            await getUnfinishedBarberBookings(normalizedId);

        const hasBookedRemovedService = unfinishedBookings.some(
            (booking) => removedServiceIds.has(booking.serviceId)
        );

        if (hasBookedRemovedService) {
            throw createHttpError(
                409,
                "Cannot remove a barber service while active bookings use it"
            );
        }
    }

    const updatedBarber = await barberRepository.replaceBarberServices(
        normalizedId,
        normalizedServiceIds,
        auditContext
    );

    if (!updatedBarber) {
        throw createHttpError(404, "Barber not found");
    }

    return updatedBarber;
};

module.exports = {
    getPublicBarbers,
    getPublicBarberById,
    getAdminBarbers,
    getAdminBarberById,
    createBarber,
    updateBarber,
    changeBarberStatus,
    replaceBarberServices
};