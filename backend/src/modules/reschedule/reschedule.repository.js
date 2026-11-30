const bookingRepository = require("../booking/booking.repository");

const { RESCHEDULE_STATUSES } = bookingRepository;

const findAll = async (filters = {}) => {
    return bookingRepository.findAllRescheduleRequests(filters);
};

const findById = async (requestId) => {
    return bookingRepository.findRescheduleRequestById(
        requestId
    );
};

const findByBookingId = async (bookingId) => {
    return bookingRepository.findRescheduleRequestsByBookingId(
        bookingId
    );
};

const findPendingByBookingId = async (bookingId) => {
    return bookingRepository.findPendingRescheduleRequestByBookingId(
        bookingId
    );
};

const create = async ({
    bookingId,
    barberId,
    proposedStartAt,
    proposedEndAt,
    reason = null
}, auditContext = {}) => {
    return bookingRepository.createRescheduleRequest({
        bookingId,
        barberId,
        proposedStartAt,
        proposedEndAt,
        reason
    }, auditContext);
};

const decide = async ({
    requestId,
    customerId,
    decision,
    pricing = null
}, auditContext = {}) => {
    return bookingRepository.decideRescheduleRequest({
        requestId,
        customerId,
        decision,
        pricing
    }, auditContext);
};

const cancelPendingForBooking = async (bookingId, auditContext = {}) => {
    return bookingRepository.cancelPendingRescheduleRequestsForBooking(
        bookingId,
        auditContext
    );
};

module.exports = {
    RESCHEDULE_STATUSES,
    findAll,
    findById,
    findByBookingId,
    findPendingByBookingId,
    create,
    decide,
    cancelPendingForBooking
};