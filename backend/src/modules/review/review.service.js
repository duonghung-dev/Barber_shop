const reviewRepository = require("./review.repository");
const bookingRepository = require("../booking/booking.repository");
const authRepository = require("../auth/auth.repository");
const barberRepository = require("../barber/barber.repository");

const { REVIEW_STATUSES } = reviewRepository;
const { BOOKING_STATUSES } = bookingRepository;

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

const normalizeRatingFilter = (rating) => {
    if (rating === undefined || rating === null) {
        return undefined;
    }

    let normalizedRating = rating;

    if (
        typeof rating === "string" &&
        /^[1-5]$/.test(rating)
    ) {
        normalizedRating = Number(rating);
    }

    if (
        !Number.isInteger(normalizedRating) ||
        normalizedRating < 1 ||
        normalizedRating > 5
    ) {
        throw createHttpError(
            400,
            "Rating filter must be an integer from 1 to 5"
        );
    }

    return normalizedRating;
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

const getBarberOrThrow = async (barberId) => {
    const barber = await barberRepository.findById(
        normalizeId(barberId)
    );

    if (!barber) {
        throw createHttpError(
            404,
            "Barber not found"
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

const getReviewOrThrow = async (reviewId) => {
    const review = await reviewRepository.findById(
        normalizeId(reviewId)
    );

    if (!review) {
        throw createHttpError(
            404,
            "Review not found"
        );
    }

    return review;
};

const toPublicReview = (review) => {
    return {
        id: review.id,
        barberId: review.barberId,
        serviceId: review.serviceId,
        rating: review.rating,
        comment: review.comment,
        createdAt: review.createdAt
    };
};

const getPublicBarberReviews = async (
    barberId,
    filters = {}
) => {
    const barber = await getBarberOrThrow(barberId);

    const rating = normalizeRatingFilter(
        filters.rating
    );

    const reviews = await reviewRepository.findByBarberId(
        barber.id,
        {
            status: REVIEW_STATUSES.VISIBLE,
            rating
        }
    );

    return reviews.map(toPublicReview);
};

const getPublicBarberRatingSummary = async (
    barberId
) => {
    const barber = await getBarberOrThrow(barberId);

    return reviewRepository.getBarberRatingSummary(
        barber.id
    );
};

const createCustomerReview = async (
    customerUserId,
    payload,
    auditContext = {}
) => {
    const customer = await getCurrentCustomer(
        customerUserId
    );

    const booking = await getBookingOrThrow(
        payload.bookingId
    );

    if (
        normalizeId(booking.customerId) !==
        normalizeId(customer.id)
    ) {
        throw createHttpError(
            404,
            "Booking not found"
        );
    }

    if (
        booking.status !==
        BOOKING_STATUSES.COMPLETED
    ) {
        throw createHttpError(
            409,
            "Only completed bookings can be reviewed"
        );
    }

    const existingReview =
        await reviewRepository.findByBookingId(
            booking.id
        );

    if (existingReview) {
        throw createHttpError(
            409,
            "This booking has already been reviewed"
        );
    }

    return reviewRepository.createReview({
        bookingId: booking.id,
        customerId: customer.id,
        barberId: booking.barberId,
        branchId: booking.branchId,
        serviceId: booking.serviceId,
        rating: payload.rating,
        comment: payload.comment ?? null
    }, { ...auditContext, actorUserId: customer.id });
};

const getMyReviews = async (
    customerUserId,
    filters = {}
) => {
    const customer = await getCurrentCustomer(
        customerUserId
    );

    const rating = normalizeRatingFilter(
        filters.rating
    );

    return reviewRepository.findByCustomerId(
        customer.id,
        {
            status: filters.status,
            rating
        }
    );
};

const getMyBarberReviews = async (
    barberUserId,
    filters = {}
) => {
    const barber = await getCurrentBarber(
        barberUserId
    );

    const rating = normalizeRatingFilter(
        filters.rating
    );

    return reviewRepository.findByBarberId(
        barber.id,
        {
            status: filters.status,
            rating
        }
    );
};

const getAdminReviews = async (
    adminUserId,
    filters = {}
) => {
    await getCurrentAdmin(
        adminUserId
    );

    const rating = normalizeRatingFilter(
        filters.rating
    );

    return reviewRepository.findAll({
        bookingId: filters.bookingId,
        customerId: filters.customerId,
        barberId: filters.barberId,
        branchId: filters.branchId,
        serviceId: filters.serviceId,
        status: filters.status,
        rating
    });
};

const getAdminReviewById = async (
    adminUserId,
    reviewId
) => {
    await getCurrentAdmin(
        adminUserId
    );

    return getReviewOrThrow(
        reviewId
    );
};

const moderateAdminReview = async (
    adminUserId,
    reviewId,
    payload,
    auditContext = {}
) => {
    const admin = await getCurrentAdmin(
        adminUserId
    );

    const review = await getReviewOrThrow(
        reviewId
    );

    if (
        payload.status !== REVIEW_STATUSES.VISIBLE &&
        payload.status !== REVIEW_STATUSES.HIDDEN
    ) {
        throw createHttpError(
            400,
            "Invalid review moderation status"
        );
    }

    if (review.status === payload.status) {
        throw createHttpError(
            409,
            "Review already has the requested status"
        );
    }

    return reviewRepository.moderateReview({
        reviewId: review.id,
        status: payload.status,
        reason: payload.reason ?? null,
        moderatedByUserId: admin.id
    }, { ...auditContext, actorUserId: admin.id });
};

module.exports = {
    getPublicBarberReviews,
    getPublicBarberRatingSummary,
    createCustomerReview,
    getMyReviews,
    getMyBarberReviews,
    getAdminReviews,
    getAdminReviewById,
    moderateAdminReview
};