const bookingRepository = require("./booking.repository");
const authRepository = require("../auth/auth.repository");
const barberRepository = require("../barber/barber.repository");
const branchRepository = require("../branch/branch.repository");
const serviceRepository = require("../service/service.repository");
const scheduleService = require("../schedule/schedule.service");
const promotionService = require("../promotion/promotion.service");
const notificationService = require("../notification/notification.service");

const { BOOKING_STATUSES } = bookingRepository;
const { NOTIFICATION_TYPES } = require("../notification/notification.repository");

const VIETNAM_OFFSET_MS = 7 * 60 * 60 * 1000;
const DAY_MS = 24 * 60 * 60 * 1000;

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

const getVietnamDate = (value = Date.now()) => {
    return new Date(value + VIETNAM_OFFSET_MS)
        .toISOString()
        .slice(0, 10);
};

const getTimestamp = (value) => {
    const timestamp = Date.parse(value);

    if (!Number.isFinite(timestamp)) {
        throw createHttpError(400, "Invalid date and time");
    }

    return timestamp;
};

const assertFutureTime = (value) => {
    if (getTimestamp(value) <= Date.now()) {
        throw createHttpError(
            409,
            "Selected time must be in the future"
        );
    }
};

const getCurrentCustomer = async (userId) => {
    const user = await authRepository.findById(
        normalizeId(userId)
    );

    if (!user || user.role !== "CUSTOMER") {
        throw createHttpError(
            403,
            "Customer account is not available"
        );
    }

    return user;
};

const getCurrentBarber = async (userId) => {
    const user = await authRepository.findById(
        normalizeId(userId)
    );

    if (!user || user.role !== "BARBER") {
        throw createHttpError(
            403,
            "Barber account is not available"
        );
    }

    const barber = await barberRepository.findByUserId(
        normalizeId(user.id)
    );

    if (!barber) {
        throw createHttpError(404, "Barber profile not found");
    }

    return barber;
};

const getCurrentAdmin = async (userId) => {
    const user = await authRepository.findById(
        normalizeId(userId)
    );

    if (!user || user.role !== "ADMIN") {
        throw createHttpError(
            403,
            "Admin account is not available"
        );
    }

    return user;
};

const getActiveBarber = async (barberId) => {
    const barber = await barberRepository.findById(
        normalizeId(barberId)
    );

    if (!barber || barber.status !== "ACTIVE") {
        throw createHttpError(
            404,
            "Active barber not found"
        );
    }

    return barber;
};

const getActiveService = async (serviceId) => {
    const service = await serviceRepository.findById(
        normalizeId(serviceId)
    );

    if (!service || service.status !== "ACTIVE") {
        throw createHttpError(
            404,
            "Active service not found"
        );
    }

    return service;
};

const checkBookingResources = async (barberId, serviceId) => {
    const barber = await getActiveBarber(barberId);
    const service = await getActiveService(serviceId);

    const branch = await branchRepository.findById(
        normalizeId(barber.branchId)
    );

    if (!branch || branch.status !== "ACTIVE") {
        throw createHttpError(
            409,
            "Barber branch is not active"
        );
    }

    if (
        !Array.isArray(barber.serviceIds) ||
        !barber.serviceIds.some(
            (id) => normalizeId(id) === normalizeId(service.id)
        )
    ) {
        throw createHttpError(
            409,
            "Service is not assigned to this barber"
        );
    }

    return { barber, service, branch };
};

const getAvailableTimeRange = async ({
    barberId,
    serviceId,
    startAt,
    excludeBookingId = null
}) => {
    assertFutureTime(startAt);

    const requestedStart = getTimestamp(startAt);
    const date = getVietnamDate(requestedStart);

    const availability = await scheduleService.getAvailability({
        barberId,
        serviceId,
        date,
        excludeBookingId
    });

    const slot = Array.isArray(availability?.slots)
        ? availability.slots.find((item) => {
            return item.isAvailable !== false &&
                getTimestamp(item.startAt) === requestedStart;
        })
        : null;

    if (!slot || !slot.endAt) {
        throw createHttpError(
            409,
            "Selected time is outside the available schedule"
        );
    }

    const endTimestamp = getTimestamp(slot.endAt);

    if (endTimestamp <= requestedStart) {
        throw createHttpError(
            409,
            "Available schedule contains an invalid time slot"
        );
    }

    return {
        startAt: new Date(requestedStart).toISOString(),
        endAt: new Date(endTimestamp).toISOString(),
        appointmentDate: date
    };
};

const calculateBookingPrice = async (
    customerId,
    serviceId,
    appointmentDate
) => {
    const result = await promotionService.calculateBestPromotion({
        userId: normalizeId(customerId),
        serviceId: normalizeId(serviceId),
        appointmentDate
    });

    return {
        originalPrice: result.originalPrice,
        promotionId: result.promotionId ?? null,
        promotionName: result.promotionName ?? null,
        promotionType: result.promotionType ?? null,
        discountPercent: result.discountPercent,
        discountAmount: result.discountAmount,
        finalPrice: result.finalPrice
    };
};

const getBookingOrThrow = async (bookingId) => {
    const booking = await bookingRepository.findById(
        bookingId
    );

    if (!booking) {
        throw createHttpError(404, "Booking not found");
    }

    return booking;
};

const getCustomerBookingOrThrow = async (
    customerId,
    bookingId
) => {
    const booking = await getBookingOrThrow(bookingId);

    if (booking.customerId !== normalizeId(customerId)) {
        throw createHttpError(404, "Booking not found");
    }

    return booking;
};

const getBarberBookingOrThrow = async (
    barberId,
    bookingId
) => {
    const booking = await getBookingOrThrow(bookingId);

    if (booking.barberId !== normalizeId(barberId)) {
        throw createHttpError(404, "Booking not found");
    }

    return booking;
};

const notifyBookingParticipants = async ({
    type,
    booking,
    includeCustomer = false,
    includeBarber = false,
    includeAdmin = false,
    actorUserId = null
}) => {
    const recipientUserIds = [];

    if (includeCustomer) {
        recipientUserIds.push(booking.customerId);
    }

    if (includeBarber) {
        try {
            const barber = await barberRepository.findById(
                normalizeId(booking.barberId)
            );

            if (barber?.userId) {
                recipientUserIds.push(barber.userId);
            } else {
                console.warn(
                    `Barber user account not found for booking ${booking.id}`
                );
            }
        } catch (error) {
            console.error(
                `Unable to resolve barber recipient for booking ${booking.id}`,
                error
            );
        }
    }

    if (includeAdmin) {
        try {
            const adminUserIds =
                await authRepository.findUserIdsByRole("ADMIN");

            if (Array.isArray(adminUserIds)) {
                recipientUserIds.push(...adminUserIds);
            }
        } catch (error) {
            console.error(
                `Unable to resolve admin recipients for booking ${booking.id}`,
                error
            );
        }
    }

    const normalizedActorUserId = normalizeId(actorUserId);

    const uniqueRecipientUserIds = new Set(
        recipientUserIds
            .map(normalizeId)
            .filter(Boolean)
    );

    for (const recipientUserId of uniqueRecipientUserIds) {
        if (recipientUserId === normalizedActorUserId) {
            continue;
        }

        try {
            await notificationService.createNotificationsForEvent({
                type,
                referenceId: booking.id,
                recipientUserIds: [recipientUserId],
                actorUserId: normalizedActorUserId || null
            });
        } catch (error) {
            console.error(
                `Unable to create ${type} notification for user ${recipientUserId}`,
                error
            );
        }
    }
};

const createBooking = async (customerUserId, payload, auditContext = {}) => {
    const customer = await getCurrentCustomer(customerUserId);

    const { barber, service } = await checkBookingResources(
        payload.barberId,
        payload.serviceId
    );

    const range = await getAvailableTimeRange({
        barberId: barber.id,
        serviceId: service.id,
        startAt: payload.startAt
    });

    const pricing = await calculateBookingPrice(
        customer.id,
        service.id,
        range.appointmentDate
    );

    const createdBooking = await bookingRepository.createBooking({
        customerId: customer.id,
        barberId: barber.id,
        branchId: barber.branchId,
        serviceId: service.id,
        startAt: range.startAt,
        endAt: range.endAt,
        note: payload.note ?? null,
        ...pricing
    }, { ...auditContext, actorUserId: customer.id });

    await notifyBookingParticipants({
        type: NOTIFICATION_TYPES.BOOKING_CREATED,
        booking: createdBooking,
        includeAdmin: true,
        actorUserId: customer.id
    });

    return createdBooking;
};

const getMyBookings = async (
    customerUserId,
    filters = {}
) => {
    const customer = await getCurrentCustomer(customerUserId);

    return bookingRepository.findByCustomerId(
        customer.id,
        filters
    );
};

const getMyBookingById = async (
    customerUserId,
    bookingId
) => {
    const customer = await getCurrentCustomer(customerUserId);

    return getCustomerBookingOrThrow(
        customer.id,
        bookingId
    );
};

const cancelMyBooking = async (
    customerUserId,
    bookingId,
    payload = {},
    auditContext = {}
) => {
    const customer = await getCurrentCustomer(customerUserId);

    const booking = await getCustomerBookingOrThrow(
        customer.id,
        bookingId
    );

    assertFutureTime(booking.startAt);

    const cancelledBooking = await bookingRepository.cancelBooking(
        booking.id,
        {
            reason: payload.reason ?? null,
            cancelledByUserId: customer.id,
            cancelledByRole: "CUSTOMER"
        },
        { ...auditContext, actorUserId: customer.id }
    );

    await notifyBookingParticipants({
        type: NOTIFICATION_TYPES.BOOKING_CANCELLED,
        booking: cancelledBooking,
        includeBarber: true,
        includeAdmin: true,
        actorUserId: customer.id
    });

    return cancelledBooking;
};

const getBarberTodayBookings = async (barberUserId) => {
    const barber = await getCurrentBarber(barberUserId);
    const today = getVietnamDate();

    const startOfDay = Date.parse(
        `${today}T00:00:00+07:00`
    );

    return bookingRepository.findByBarberId(barber.id, {
        startFrom: new Date(startOfDay).toISOString(),
        startTo: new Date(startOfDay + DAY_MS).toISOString()
    });
};

const getBarberBookings = async (
    barberUserId,
    filters = {}
) => {
    const barber = await getCurrentBarber(barberUserId);

    return bookingRepository.findByBarberId(
        barber.id,
        filters
    );
};

const getBarberBookingById = async (
    barberUserId,
    bookingId
) => {
    const barber = await getCurrentBarber(barberUserId);

    return getBarberBookingOrThrow(
        barber.id,
        bookingId
    );
};

const updateBarberBookingStatus = async (
    barberUserId,
    bookingId,
    payload,
    auditContext = {}
) => {
    const barber = await getCurrentBarber(barberUserId);

    if (barber.status !== "ACTIVE") {
        throw createHttpError(
            403,
            "Barber account is inactive"
        );
    }

    const booking = await getBarberBookingOrThrow(
        barber.id,
        bookingId
    );

    if (
        payload.status === BOOKING_STATUSES.IN_PROGRESS &&
        getTimestamp(booking.startAt) > Date.now()
    ) {
        throw createHttpError(
            409,
            "Cannot start service before appointment time"
        );
    }

    const updatedBooking = await bookingRepository.changeBookingStatus(
        booking.id,
        payload.status,
        normalizeId(barberUserId),
        { ...auditContext, actorUserId: normalizeId(barberUserId) }
    );

    if (updatedBooking.status === BOOKING_STATUSES.COMPLETED) {
        await notifyBookingParticipants({
            type: NOTIFICATION_TYPES.BOOKING_COMPLETED,
            booking: updatedBooking,
            includeCustomer: true,
            actorUserId: barberUserId
        });
    }

    return updatedBooking;
};

const getAdminBookings = async (filters = {}) => {
    return bookingRepository.findAll(filters);
};

const getAdminBookingById = async (bookingId) => {
    return getBookingOrThrow(bookingId);
};

const confirmAdminBooking = async (
    bookingId,
    adminUserId = null,
    auditContext = {}
) => {
    const admin = adminUserId
        ? await getCurrentAdmin(adminUserId)
        : null;

    const booking = await getBookingOrThrow(bookingId);

    if (booking.status !== BOOKING_STATUSES.PENDING) {
        throw createHttpError(
            409,
            "Only pending bookings can be confirmed"
        );
    }

    const { barber } = await checkBookingResources(
        booking.barberId,
        booking.serviceId
    );

    if (
        normalizeId(booking.branchId) !==
        normalizeId(barber.branchId)
    ) {
        throw createHttpError(
            409,
            "Barber branch has changed"
        );
    }

    const range = await getAvailableTimeRange({
        barberId: booking.barberId,
        serviceId: booking.serviceId,
        startAt: booking.startAt,
        excludeBookingId: booking.id
    });

    if (booking.endAt !== range.endAt) {
        throw createHttpError(
            409,
            "Service duration or schedule has changed"
        );
    }

    const overlaps = await bookingRepository.findOverlappingBookings({
        barberId: booking.barberId,
        startAt: booking.startAt,
        endAt: booking.endAt,
        excludeBookingId: booking.id
    });

    if (overlaps.length > 0) {
        throw createHttpError(
            409,
            "Booking time conflicts with another booking"
        );
    }

    const confirmedBooking = await bookingRepository.changeBookingStatus(
        booking.id,
        BOOKING_STATUSES.CONFIRMED,
        admin?.id ?? null,
        { ...auditContext, actorUserId: admin?.id ?? null }
    );

    await notifyBookingParticipants({
        type: NOTIFICATION_TYPES.BOOKING_CONFIRMED,
        booking: confirmedBooking,
        includeCustomer: true,
        includeBarber: true,
        actorUserId: admin?.id ?? null
    });

    return confirmedBooking;
};

const cancelAdminBooking = async (
    adminUserId,
    bookingId,
    payload,
    auditContext = {}
) => {
    const admin = await getCurrentAdmin(adminUserId);
    const booking = await getBookingOrThrow(bookingId);

    const cancelledBooking = await bookingRepository.cancelBooking(
        booking.id,
        {
            reason: payload.reason,
            cancelledByUserId: admin.id,
            cancelledByRole: "ADMIN"
        },
        { ...auditContext, actorUserId: admin.id }
    );

    await notifyBookingParticipants({
        type: NOTIFICATION_TYPES.BOOKING_CANCELLED,
        booking: cancelledBooking,
        includeCustomer: true,
        includeBarber: true,
        includeAdmin: true,
        actorUserId: admin.id
    });

    return cancelledBooking;
};

module.exports = {
    createBooking,
    getMyBookings,
    getMyBookingById,
    cancelMyBooking,
    getBarberTodayBookings,
    getBarberBookings,
    getBarberBookingById,
    updateBarberBookingStatus,
    getAdminBookings,
    getAdminBookingById,
    confirmAdminBooking,
    cancelAdminBooking
};