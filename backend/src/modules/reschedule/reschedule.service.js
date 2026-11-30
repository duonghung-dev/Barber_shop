const rescheduleRepository = require("./reschedule.repository");
const bookingRepository = require("../booking/booking.repository");
const authRepository = require("../auth/auth.repository");
const barberRepository = require("../barber/barber.repository");
const branchRepository = require("../branch/branch.repository");
const serviceRepository = require("../service/service.repository");
const scheduleService = require("../schedule/schedule.service");
const notificationService = require("../notification/notification.service");

const {
    NOTIFICATION_TYPES
} = require("../notification/notification.repository");

const { RESCHEDULE_STATUSES } = rescheduleRepository;
const { BOOKING_STATUSES } = bookingRepository;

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

const getTimestamp = (value) => {
    const timestamp = Date.parse(value);

    if (!Number.isFinite(timestamp)) {
        throw createHttpError(
            400,
            "Invalid date and time"
        );
    }

    return timestamp;
};

const getVietnamDate = (timestamp) => {
    return new Date(
        timestamp + VIETNAM_OFFSET_MS
    ).toISOString().slice(0, 10);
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
        throw createHttpError(
            404,
            "Barber profile not found"
        );
    }

    if (barber.status !== "ACTIVE") {
        throw createHttpError(
            403,
            "Barber account is inactive"
        );
    }

    return barber;
};

const getBookingOrThrow = async (bookingId) => {
    const booking = await bookingRepository.findById(
        normalizeId(bookingId)
    );

    if (!booking) {
        throw createHttpError(
            404,
            "Booking not found"
        );
    }

    return booking;
};

const getRescheduleRequestOrThrow = async (requestId) => {
    const request = await rescheduleRepository.findById(
        normalizeId(requestId)
    );

    if (!request) {
        throw createHttpError(
            404,
            "Reschedule request not found"
        );
    }

    return request;
};

const getBarberBookingOrThrow = async (
    barberId,
    bookingId
) => {
    const booking = await getBookingOrThrow(bookingId);

    if (booking.barberId !== normalizeId(barberId)) {
        throw createHttpError(
            404,
            "Booking not found"
        );
    }

    return booking;
};

const getCustomerRequestOrThrow = async (
    customerId,
    requestId
) => {
    const request = await getRescheduleRequestOrThrow(
        requestId
    );

    if (request.customerId !== normalizeId(customerId)) {
        throw createHttpError(
            404,
            "Reschedule request not found"
        );
    }

    return request;
};

const checkBookingResources = async (booking) => {
    const barber = await barberRepository.findById(
        normalizeId(booking.barberId)
    );

    if (!barber || barber.status !== "ACTIVE") {
        throw createHttpError(
            409,
            "Assigned barber is not active"
        );
    }

    const service = await serviceRepository.findById(
        normalizeId(booking.serviceId)
    );

    if (!service || service.status !== "ACTIVE") {
        throw createHttpError(
            409,
            "Booking service is not active"
        );
    }

    const branch = await branchRepository.findById(
        normalizeId(booking.branchId)
    );

    if (!branch || branch.status !== "ACTIVE") {
        throw createHttpError(
            409,
            "Booking branch is not active"
        );
    }

    if (
        normalizeId(barber.branchId) !==
        normalizeId(booking.branchId)
    ) {
        throw createHttpError(
            409,
            "Barber branch has changed"
        );
    }

    if (
        !Array.isArray(barber.serviceIds) ||
        !barber.serviceIds.some(
            (id) =>
                normalizeId(id) ===
                normalizeId(service.id)
        )
    ) {
        throw createHttpError(
            409,
            "Service is not assigned to this barber"
        );
    }

    return {
        barber,
        service,
        branch
    };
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

    const availability =
        await scheduleService.getAvailability({
            barberId,
            serviceId,
            date,
            excludeBookingId
        });

    const slots = Array.isArray(availability?.slots)
        ? availability.slots
        : [];

    const slot = slots.find((item) => {
        return (
            item.isAvailable !== false &&
            getTimestamp(item.startAt) === requestedStart
        );
    });

    if (!slot || !slot.endAt) {
        throw createHttpError(
            409,
            "Proposed time is outside the available schedule"
        );
    }

    const endTimestamp = getTimestamp(slot.endAt);

    if (endTimestamp <= requestedStart) {
        throw createHttpError(
            409,
            "Invalid service time range"
        );
    }

    return {
        startAt: new Date(requestedStart).toISOString(),
        endAt: new Date(endTimestamp).toISOString(),
        appointmentDate: date
    };
};

const getLockedBookingPricing = (booking) => {
    return {
        originalPrice: booking.originalPrice,
        promotionId: booking.promotionId ?? null,
        promotionName: booking.promotionName ?? null,
        promotionType: booking.promotionType ?? null,
        discountPercent: booking.discountPercent,
        discountAmount: booking.discountAmount,
        finalPrice: booking.finalPrice
    };
};

const notifyRescheduleParticipant = async ({
    type,
    requestId,
    recipientUserId,
    actorUserId
}) => {
    if (!recipientUserId) {
        console.warn(
            `Notification recipient not found for reschedule ${requestId}`
        );

        return;
    }

    try {
        await notificationService.createNotificationsForEvent({
            type,
            referenceId: requestId,
            recipientUserIds: [recipientUserId],
            actorUserId
        });
    } catch (error) {
        console.error(
            `Unable to create ${type} notification for reschedule ${requestId}`,
            error
        );
    }
};

const notifyBarberOfDecision = async (
    type,
    request,
    actorUserId
) => {
    try {
        const barber = await barberRepository.findById(
            normalizeId(request.barberId)
        );

        await notifyRescheduleParticipant({
            type,
            requestId: request.id,
            recipientUserId: barber?.userId,
            actorUserId
        });
    } catch (error) {
        console.error(
            `Unable to notify barber about reschedule ${request.id}`,
            error
        );
    }
};

const createBarberRescheduleRequest = async (
    barberUserId,
    bookingId,
    payload,
    auditContext = {}
) => {
    const barber = await getCurrentBarber(barberUserId);

    const booking = await getBarberBookingOrThrow(
        barber.id,
        bookingId
    );

    if (booking.status !== BOOKING_STATUSES.CONFIRMED) {
        throw createHttpError(
            409,
            "Only confirmed bookings can be rescheduled"
        );
    }

    assertFutureTime(booking.startAt);

    await checkBookingResources(booking);

    const existingRequest =
        await rescheduleRepository.findPendingByBookingId(
            booking.id
        );

    if (existingRequest) {
        throw createHttpError(
            409,
            "A pending reschedule request already exists"
        );
    }

    const range = await getAvailableTimeRange({
        barberId: booking.barberId,
        serviceId: booking.serviceId,
        startAt: payload.proposedStartAt,
        excludeBookingId: booking.id
    });

    if (
        range.startAt === booking.startAt &&
        range.endAt === booking.endAt
    ) {
        throw createHttpError(
            400,
            "Proposed time must differ from the current booking time"
        );
    }

    const createdRequest = await rescheduleRepository.create({
        bookingId: booking.id,
        barberId: barber.id,
        proposedStartAt: range.startAt,
        proposedEndAt: range.endAt,
        reason: payload.reason ?? null
    }, { ...auditContext, actorUserId: normalizeId(barberUserId) });

    await notifyRescheduleParticipant({
        type: NOTIFICATION_TYPES.RESCHEDULE_REQUESTED,
        requestId: createdRequest.id,
        recipientUserId: booking.customerId,
        actorUserId: barberUserId
    });

    return createdRequest;
};

const getBarberRescheduleRequests = async (
    barberUserId,
    filters = {}
) => {
    const barber = await getCurrentBarber(barberUserId);

    return rescheduleRepository.findAll({
        barberId: barber.id,
        status: filters.status
    });
};

const getMyRescheduleRequests = async (
    customerUserId,
    filters = {}
) => {
    const customer = await getCurrentCustomer(customerUserId);

    return rescheduleRepository.findAll({
        customerId: customer.id,
        status: filters.status
    });
};

const decideMyRescheduleRequest = async (
    customerUserId,
    requestId,
    payload,
    auditContext = {}
) => {
    const customer = await getCurrentCustomer(customerUserId);

    const request =
        await getCustomerRequestOrThrow(
            customer.id,
            requestId
        );

    if (request.status !== RESCHEDULE_STATUSES.PENDING) {
        throw createHttpError(
            409,
            "Reschedule request is no longer pending"
        );
    }

    const booking = await getBookingOrThrow(
        request.bookingId
    );

    if (booking.customerId !== normalizeId(customer.id)) {
        throw createHttpError(
            404,
            "Booking not found"
        );
    }

    if (booking.status !== BOOKING_STATUSES.CONFIRMED) {
        throw createHttpError(
            409,
            "Booking is not confirmed"
        );
    }

    if (payload.decision === RESCHEDULE_STATUSES.REJECTED) {
        const result = await rescheduleRepository.decide({
            requestId: request.id,
            customerId: customer.id,
            decision: RESCHEDULE_STATUSES.REJECTED
        }, { ...auditContext, actorUserId: customer.id });

        await notifyBarberOfDecision(
            NOTIFICATION_TYPES.RESCHEDULE_REJECTED,
            result.request,
            customer.id
        );

        return result;
    }

    if (payload.decision !== RESCHEDULE_STATUSES.ACCEPTED) {
        throw createHttpError(
            400,
            "Invalid reschedule decision"
        );
    }

    if (
        booking.startAt !== request.originalStartAt ||
        booking.endAt !== request.originalEndAt
    ) {
        throw createHttpError(
            409,
            "Original booking time has changed"
        );
    }

    await checkBookingResources(booking);

    const range = await getAvailableTimeRange({
        barberId: booking.barberId,
        serviceId: booking.serviceId,
        startAt: request.proposedStartAt,
        excludeBookingId: booking.id
    });

    if (range.endAt !== request.proposedEndAt) {
        throw createHttpError(
            409,
            "Service duration or schedule has changed"
        );
    }

    const pricing = getLockedBookingPricing(booking);

    const result = await rescheduleRepository.decide({
        requestId: request.id,
        customerId: customer.id,
        decision: RESCHEDULE_STATUSES.ACCEPTED,
        pricing
    }, { ...auditContext, actorUserId: customer.id });

    await notifyBarberOfDecision(
        NOTIFICATION_TYPES.RESCHEDULE_ACCEPTED,
        result.request,
        customer.id
    );

    return result;
};

const getAdminRescheduleRequests = async (
    filters = {}
) => {
    return rescheduleRepository.findAll({
        status: filters.status
    });
};

const getAdminRescheduleRequestById = async (requestId) => {
    return getRescheduleRequestOrThrow(requestId);
};

module.exports = {
    createBarberRescheduleRequest,
    getBarberRescheduleRequests,
    getMyRescheduleRequests,
    decideMyRescheduleRequest,
    getAdminRescheduleRequests,
    getAdminRescheduleRequestById
};