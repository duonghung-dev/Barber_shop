const serviceRepository = require("./service.repository");
const bookingRepository = require("../booking/booking.repository");

const SERVICE_EDITABLE_FIELDS = [
    "name",
    "description",
    "durationMinutes",
    "price",
    "imageUrl"
];

const SERVICE_OPTIONAL_FIELDS = [
    "description",
    "imageUrl"
];

const OCCUPIED_BOOKING_STATUSES = new Set([
    "PENDING",
    "CONFIRMED",
    "IN_PROGRESS"
]);

const hasUnfinishedBooking = (booking, now) => {
    if (!OCCUPIED_BOOKING_STATUSES.has(booking.status)) {
        return false;
    }

    if (booking.status === "IN_PROGRESS") {
        return true;
    }

    const endTimestamp = Date.parse(booking.endAt);

    return !Number.isFinite(endTimestamp) || endTimestamp > now;
};

const ensureNoUnfinishedServiceBookings = async (serviceId, message) => {
    const bookings = await bookingRepository.findAll({ serviceId });
    const now = Date.now();

    if (bookings.some((booking) => hasUnfinishedBooking(booking, now))) {
        const error = new Error(message);
        error.statusCode = 409;
        throw error;
    }
};

const createHttpError = (statusCode, message) => {
    const error = new Error(message);
    error.statusCode = statusCode;
    return error;
};

const normalizeServicePayload = (payload) => {
    const normalizedPayload = {};

    for (const field of SERVICE_EDITABLE_FIELDS) {
        if (!Object.hasOwn(payload, field)) {
            continue;
        }

        const value = payload[field];

        if (typeof value === "string") {
            const trimmedValue = value.trim();

            if (
                SERVICE_OPTIONAL_FIELDS.includes(field) &&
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

const filterServicesBySearch = (services, search) => {
    if (search === undefined) {
        return services;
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
        return services;
    }

    return services.filter((service) => {
        const name = service.name.toLowerCase();

        const description = (
            service.description ?? ""
        ).toLowerCase();

        return (
            name.includes(keyword) ||
            description.includes(keyword)
        );
    });
};

const getPublicServices = async ({ search } = {}) => {
    const services = await serviceRepository.findAll({
        includeInactive: false
    });

    return filterServicesBySearch(services, search);
};

const getPublicServiceById = async (id) => {
    const service = await serviceRepository.findById(
        id,
        {
            includeInactive: false
        }
    );

    if (!service) {
        throw createHttpError(
            404,
            "Service not found"
        );
    }

    return service;
};

const getAdminServices = async ({
    search,
    status
} = {}) => {
    let services = await serviceRepository.findAll({
        includeInactive: true
    });

    if (status !== undefined && status !== "ALL") {
        if (!["ACTIVE", "INACTIVE"].includes(status)) {
            throw createHttpError(
                400,
                "Invalid service status filter"
            );
        }

        services = services.filter(
            (service) => service.status === status
        );
    }

    return filterServicesBySearch(services, search);
};

const getAdminServiceById = async (id) => {
    const service = await serviceRepository.findById(
        id,
        {
            includeInactive: true
        }
    );

    if (!service) {
        throw createHttpError(
            404,
            "Service not found"
        );
    }

    return service;
};

const createService = async (payload, auditContext = {}) => {
    const normalizedPayload = normalizeServicePayload(
        payload
    );

    const existingService = await serviceRepository.findByName(
        normalizedPayload.name
    );

    if (existingService) {
        throw createHttpError(
            409,
            "Service name already exists"
        );
    }

    const createdService = await serviceRepository.createService(
        normalizedPayload,
        auditContext
    );

    return createdService;
};

const updateService = async (id, payload, auditContext = {}) => {
    const existingService = await serviceRepository.findById(
        id,
        {
            includeInactive: true
        }
    );

    if (!existingService) {
        throw createHttpError(
            404,
            "Service not found"
        );
    }

    const normalizedPayload = normalizeServicePayload(
        payload
    );

    if (Object.hasOwn(normalizedPayload, "name")) {
        const duplicateService =
            await serviceRepository.findByName(
                normalizedPayload.name
            );

        if (
            duplicateService &&
            duplicateService.id !== existingService.id
        ) {
            throw createHttpError(
                409,
                "Service name already exists"
            );
        }
    }

    const pricingOrDurationChanged = (
        (
            Object.hasOwn(normalizedPayload, "price") &&
            normalizedPayload.price !== existingService.price
        ) ||
        (
            Object.hasOwn(normalizedPayload, "durationMinutes") &&
            normalizedPayload.durationMinutes !== existingService.durationMinutes
        )
    );

    if (pricingOrDurationChanged) {
        await ensureNoUnfinishedServiceBookings(
            existingService.id,
            "Cannot change service price or duration while active bookings remain"
        );
    }

    const updatedService = await serviceRepository.updateService(
        id,
        normalizedPayload,
        auditContext
    );

    if (!updatedService) {
        throw createHttpError(
            404,
            "Service not found"
        );
    }

    return updatedService;
};

const changeServiceStatus = async (id, status, auditContext = {}) => {
    const existingService = await serviceRepository.findById(
        id,
        {
            includeInactive: true
        }
    );

    if (!existingService) {
        throw createHttpError(
            404,
            "Service not found"
        );
    }

    if (!["ACTIVE", "INACTIVE"].includes(status)) {
        throw createHttpError(
            400,
            "Invalid service status"
        );
    }

    if (existingService.status === status) {
        return existingService;
    }

    if (status === "INACTIVE") {
        await ensureNoUnfinishedServiceBookings(
            existingService.id,
            "Cannot deactivate service while active bookings remain"
        );
    }

    const updatedService =
        await serviceRepository.changeServiceStatus(
            id,
            status,
            auditContext
        );

    if (!updatedService) {
        throw createHttpError(
            404,
            "Service not found"
        );
    }

    return updatedService;
};

module.exports = {
    getPublicServices,
    getPublicServiceById,
    getAdminServices,
    getAdminServiceById,
    createService,
    updateService,
    changeServiceStatus
};