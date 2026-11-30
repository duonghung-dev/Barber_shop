const promotionRepository = require("./promotion.repository");
const authRepository = require("../auth/auth.repository");
const serviceRepository = require("../service/service.repository");
const bookingRepository = require("../booking/booking.repository");

const {
    PROMOTION_TYPES,
    PROMOTION_STATUSES
} = promotionRepository;

const UUID_REGEX =
    /^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$/;

const DATE_REGEX = /^\d{4}-\d{2}-\d{2}$/;

const TIMEZONE = "Asia/Ho_Chi_Minh";
const VIETNAM_OFFSET_HOURS = 7;

const createHttpError = (statusCode, message) => {
    const error = new Error(message);
    error.statusCode = statusCode;
    return error;
};

const normalizeId = (id) => {
    if (typeof id !== "string") return "";
    return id.trim().toLowerCase();
};

const hasOwnField = (object, field) => {
    return Object.prototype.hasOwnProperty.call(object, field);
};

const isPlainObject = (value) => {
    return (
        value !== null &&
        typeof value === "object" &&
        !Array.isArray(value)
    );
};

const getTodayInVietnam = () => {
    const vietnamTimestamp =
        Date.now() + VIETNAM_OFFSET_HOURS * 60 * 60 * 1000;

    return new Date(vietnamTimestamp)
        .toISOString()
        .slice(0, 10);
};

const isValidDate = (value) => {
    if (typeof value !== "string" || !DATE_REGEX.test(value)) {
        return false;
    }

    const year = Number(value.slice(0, 4));

    if (year < 1) {
        return false;
    }

    const date = new Date(`${value}T00:00:00.000Z`);

    return (
        Number.isFinite(date.getTime()) &&
        date.toISOString().slice(0, 10) === value
    );
};

const validatePromotionName = (name) => {
    if (
        typeof name !== "string" ||
        name.trim().length < 2 ||
        name.trim().length > 100
    ) {
        throw createHttpError(
            400,
            "Promotion name must contain 2 to 100 characters"
        );
    }

    return name.trim();
};

const validatePromotionDescription = (description) => {
    if (description === undefined || description === null) {
        return null;
    }

    if (
        typeof description !== "string" ||
        description.trim().length > 1000
    ) {
        throw createHttpError(
            400,
            "Promotion description is invalid"
        );
    }

    return description.trim() || null;
};

const validateDiscountPercent = (discountPercent) => {
    if (
        !Number.isInteger(discountPercent) ||
        discountPercent < 1 ||
        discountPercent > 100
    ) {
        throw createHttpError(
            400,
            "Discount percent must be an integer from 1 to 100"
        );
    }

    return discountPercent;
};

const validatePromotionDates = (startDate, endDate) => {
    if (!isValidDate(startDate) || !isValidDate(endDate)) {
        throw createHttpError(400, "Promotion dates are invalid");
    }

    if (startDate > endDate) {
        throw createHttpError(
            400,
            "End date must not be earlier than start date"
        );
    }
};

const validateAllowedFields = (payload, allowedFields) => {
    if (!isPlainObject(payload)) {
        throw createHttpError(
            400,
            "Request body must be a JSON object"
        );
    }

    for (const field of Object.keys(payload)) {
        if (!allowedFields.includes(field)) {
            throw createHttpError(
                400,
                `Field ${field} is not allowed`
            );
        }
    }
};

const getCustomerById = async (userId) => {
    const normalizedUserId = normalizeId(userId);

    if (!normalizedUserId) {
        throw createHttpError(401, "Authentication required");
    }

    const user = await authRepository.findById(normalizedUserId);

    if (!user) {
        throw createHttpError(401, "User not found");
    }

    if (user.role !== "CUSTOMER") {
        throw createHttpError(403, "Customer access required");
    }

    return user;
};

const getActiveServiceById = async (serviceId) => {
    const normalizedServiceId = normalizeId(serviceId);

    if (!UUID_REGEX.test(normalizedServiceId)) {
        throw createHttpError(400, "Invalid service ID");
    }

    const service = await serviceRepository.findById(
        normalizedServiceId,
        { includeInactive: true }
    );

    if (!service || service.status !== "ACTIVE") {
        throw createHttpError(404, "Service is not available");
    }

    if (
        !Number.isSafeInteger(service.price) ||
        service.price < 0
    ) {
        throw createHttpError(409, "Service price is invalid");
    }

    return service;
};

const isBirthday = (birthDate, appointmentDate) => {
    if (!isValidDate(birthDate)) {
        return false;
    }

    return birthDate.slice(5) === appointmentDate.slice(5);
};

const isBirthMonth = (birthDate, appointmentDate) => {
    if (!isValidDate(birthDate)) {
        return false;
    }

    return birthDate.slice(5, 7) === appointmentDate.slice(5, 7);
};

const isWithinPromotionDates = (promotion, appointmentDate) => {
    if (
        !isValidDate(promotion.startDate) ||
        !isValidDate(promotion.endDate)
    ) {
        return false;
    }

    return (
        appointmentDate >= promotion.startDate &&
        appointmentDate <= promotion.endDate
    );
};

const isPromotionApplicable = (
    promotion,
    appointmentDate,
    birthDate
) => {
    if (promotion.status !== PROMOTION_STATUSES.ACTIVE) {
        return false;
    }

    switch (promotion.promotionType) {
        case PROMOTION_TYPES.BIRTHDAY_DAY:
            return isBirthday(birthDate, appointmentDate);

        case PROMOTION_TYPES.BIRTH_MONTH:
            return (
                isBirthMonth(birthDate, appointmentDate) &&
                !isBirthday(birthDate, appointmentDate)
            );

        case PROMOTION_TYPES.SEASONAL:
            return isWithinPromotionDates(
                promotion,
                appointmentDate
            );

        default:
            return false;
    }
};

const getPromotionPriority = (promotionType) => {
    switch (promotionType) {
        case PROMOTION_TYPES.BIRTHDAY_DAY:
            return 1;

        case PROMOTION_TYPES.BIRTH_MONTH:
            return 2;

        case PROMOTION_TYPES.SEASONAL:
            return 3;

        default:
            return 99;
    }
};

const getEligiblePromotions = async (
    appointmentDate,
    birthDate
) => {
    const promotions = await promotionRepository.findAll();

    return promotions.filter((promotion) => {
        return isPromotionApplicable(
            promotion,
            appointmentDate,
            birthDate
        );
    });
};

const selectBestPromotion = (promotions) => {
    if (!Array.isArray(promotions) || promotions.length === 0) {
        return null;
    }

    const sortedPromotions = [...promotions].sort((first, second) => {
        if (first.discountPercent !== second.discountPercent) {
            return second.discountPercent - first.discountPercent;
        }

        const firstPriority =
            getPromotionPriority(first.promotionType);

        const secondPriority =
            getPromotionPriority(second.promotionType);

        if (firstPriority !== secondPriority) {
            return firstPriority - secondPriority;
        }

        return first.id.localeCompare(second.id);
    });

    return sortedPromotions[0];
};

const getDiscountPercentForDate = (
    promotions,
    appointmentDate,
    birthDate
) => {
    const applicablePromotions = promotions.filter((promotion) => {
        return isPromotionApplicable(
            promotion,
            appointmentDate,
            birthDate
        );
    });

    const bestPromotion = selectBestPromotion(
        applicablePromotions
    );

    return bestPromotion ? bestPromotion.discountPercent : 0;
};

const isUnfinishedBooking = (booking, now) => {
    if (booking.status === "IN_PROGRESS") {
        return true;
    }

    if (
        booking.status !== "PENDING" &&
        booking.status !== "CONFIRMED"
    ) {
        return false;
    }

    const endTimestamp = Date.parse(booking.endAt);

    return (
        !Number.isFinite(endTimestamp) ||
        endTimestamp > now
    );
};

const getAppointmentDateFromBooking = (booking) => {
    const timestamp = Date.parse(booking.startAt);

    if (!Number.isFinite(timestamp)) {
        throw createHttpError(409, "Booking time is invalid");
    }

    const vietnamTimestamp =
        timestamp + VIETNAM_OFFSET_HOURS * 60 * 60 * 1000;

    return new Date(vietnamTimestamp)
        .toISOString()
        .slice(0, 10);
};

const ensurePromotionChangeDoesNotAffectBookings = async (
    getProposedPromotions
) => {
    const bookings = await bookingRepository.findAll();
    const now = Date.now();

    const unfinishedBookings = bookings.filter((booking) => {
        return isUnfinishedBooking(booking, now);
    });

    if (unfinishedBookings.length === 0) {
        return;
    }

    const currentPromotions =
        await promotionRepository.findAll({
            includeInactive: true
        });

    const proposedPromotions =
        getProposedPromotions(currentPromotions);

    const customerCache = new Map();

    for (const booking of unfinishedBookings) {
        let customer = customerCache.get(booking.customerId);

        if (!customer) {
            customer = await authRepository.findById(
                booking.customerId
            );

            if (!customer) {
                throw createHttpError(
                    409,
                    "Cannot verify promotion impact on an existing booking"
                );
            }

            customerCache.set(booking.customerId, customer);
        }

        const appointmentDate =
            getAppointmentDateFromBooking(booking);

        const beforeDiscount = getDiscountPercentForDate(
            currentPromotions,
            appointmentDate,
            customer.birthDate
        );

        const afterDiscount = getDiscountPercentForDate(
            proposedPromotions,
            appointmentDate,
            customer.birthDate
        );

        if (beforeDiscount !== afterDiscount) {
            throw createHttpError(
                409,
                "Cannot change promotions while unfinished bookings would receive a different discount"
            );
        }
    }
};

const getPublicPromotions = async () => {
    const today = getTodayInVietnam();

    const promotions = await promotionRepository.findAll();

    return promotions.filter((promotion) => {
        if (promotion.promotionType === PROMOTION_TYPES.SEASONAL) {
            return isWithinPromotionDates(promotion, today);
        }

        return (
            promotion.promotionType === PROMOTION_TYPES.BIRTHDAY_DAY ||
            promotion.promotionType === PROMOTION_TYPES.BIRTH_MONTH
        );
    });
};

const getMyPromotions = async (userId) => {
    const user = await getCustomerById(userId);
    const today = getTodayInVietnam();

    const promotions = await getEligiblePromotions(
        today,
        user.birthDate
    );

    return {
        date: today,
        timezone: TIMEZONE,
        promotions
    };
};

const calculateBestPromotion = async ({
    userId,
    serviceId,
    appointmentDate
}) => {
    if (!isValidDate(appointmentDate)) {
        throw createHttpError(400, "Appointment date is invalid");
    }

    const today = getTodayInVietnam();

    if (appointmentDate < today) {
        throw createHttpError(
            400,
            "Appointment date cannot be in the past"
        );
    }

    const user = await getCustomerById(userId);

    const service = await getActiveServiceById(serviceId);

    const eligiblePromotions = await getEligiblePromotions(
        appointmentDate,
        user.birthDate
    );

    const bestPromotion = selectBestPromotion(eligiblePromotions);

    const originalPrice = service.price;

    const discountPercent = bestPromotion
        ? bestPromotion.discountPercent
        : 0;

    const discountAmount = Math.round(
        originalPrice * discountPercent / 100
    );

    const finalPrice = Math.max(
        0,
        originalPrice - discountAmount
    );

    return {
        serviceId: service.id,
        appointmentDate,
        timezone: TIMEZONE,
        originalPrice,
        promotionId: bestPromotion
            ? bestPromotion.id
            : null,
        promotionName: bestPromotion
            ? bestPromotion.name
            : null,
        promotionType: bestPromotion
            ? bestPromotion.promotionType
            : null,
        discountPercent,
        discountAmount,
        finalPrice
    };
};

const previewPromotion = async (userId, payload) => {
    validateAllowedFields(
        payload,
        ["serviceId", "appointmentDate"]
    );

    return calculateBestPromotion({
        userId,
        serviceId: payload.serviceId,
        appointmentDate: payload.appointmentDate
    });
};

const getAdminPromotions = async ({
    search,
    promotionType,
    status
} = {}) => {
    let promotions = await promotionRepository.findAll({
        includeInactive: true
    });

    if (typeof search === "string" && search.trim() !== "") {
        const keyword = search.trim().toLowerCase();

        promotions = promotions.filter((promotion) => {
            return (
                promotion.name.toLowerCase().includes(keyword) ||
                (promotion.description || "")
                    .toLowerCase()
                    .includes(keyword)
            );
        });
    }

    if (
        typeof promotionType === "string" &&
        promotionType.trim() !== ""
    ) {
        const normalizedType = promotionType.trim().toUpperCase();

        promotions = promotions.filter((promotion) => {
            return promotion.promotionType === normalizedType;
        });
    }

    if (typeof status === "string" && status.trim() !== "") {
        const normalizedStatus = status.trim().toUpperCase();

        promotions = promotions.filter((promotion) => {
            return promotion.status === normalizedStatus;
        });
    }

    return promotions;
};

const getAdminPromotionById = async (id) => {
    const normalizedId = normalizeId(id);

    const promotion = await promotionRepository.findById(
        normalizedId,
        { includeInactive: true }
    );

    if (!promotion) {
        throw createHttpError(404, "Promotion not found");
    }

    return promotion;
};

const createPromotion = async (payload, auditContext = {}) => {
    validateAllowedFields(
        payload,
        [
            "name",
            "description",
            "promotionType",
            "discountPercent",
            "startDate",
            "endDate"
        ]
    );

    if (payload.promotionType !== PROMOTION_TYPES.SEASONAL) {
        throw createHttpError(
            400,
            "Only seasonal promotions can be created manually"
        );
    }

    const name = validatePromotionName(payload.name);

    const description =
        validatePromotionDescription(payload.description);

    const discountPercent =
        validateDiscountPercent(payload.discountPercent);

    validatePromotionDates(
        payload.startDate,
        payload.endDate
    );

    await ensurePromotionChangeDoesNotAffectBookings(
        (promotions) => {
            return [
                ...promotions,
                {
                    id: "new-seasonal-promotion",
                    name,
                    description,
                    promotionType: PROMOTION_TYPES.SEASONAL,
                    discountPercent,
                    startDate: payload.startDate,
                    endDate: payload.endDate,
                    status: PROMOTION_STATUSES.ACTIVE,
                    isSystem: false
                }
            ];
        }
    );

    return promotionRepository.createPromotion({
        name,
        description,
        promotionType: PROMOTION_TYPES.SEASONAL,
        discountPercent,
        startDate: payload.startDate,
        endDate: payload.endDate
    }, auditContext);
};

const updatePromotion = async (
    id,
    payload,
    auditContext = {}
) => {
    const promotion = await getAdminPromotionById(id);

    if (
        !isPlainObject(payload) ||
        Object.keys(payload).length === 0
    ) {
        throw createHttpError(
            400,
            "At least one update field is required"
        );
    }

    const allowedFields = promotion.isSystem
        ? ["name", "description"]
        : [
            "name",
            "description",
            "discountPercent",
            "startDate",
            "endDate"
        ];

    validateAllowedFields(payload, allowedFields);

    const updateData = {};

    if (hasOwnField(payload, "name")) {
        updateData.name = validatePromotionName(payload.name);
    }

    if (hasOwnField(payload, "description")) {
        updateData.description =
            validatePromotionDescription(payload.description);
    }

    if (hasOwnField(payload, "discountPercent")) {
        updateData.discountPercent =
            validateDiscountPercent(payload.discountPercent);
    }

    if (!promotion.isSystem) {
        const startDate = hasOwnField(payload, "startDate")
            ? payload.startDate
            : promotion.startDate;

        const endDate = hasOwnField(payload, "endDate")
            ? payload.endDate
            : promotion.endDate;

        validatePromotionDates(startDate, endDate);

        if (hasOwnField(payload, "startDate")) {
            updateData.startDate = startDate;
        }

        if (hasOwnField(payload, "endDate")) {
            updateData.endDate = endDate;
        }
    }

    const changesPromotionEligibility = [
        "discountPercent",
        "startDate",
        "endDate"
    ].some((field) => {
        return (
            hasOwnField(updateData, field) &&
            updateData[field] !== promotion[field]
        );
    });

    if (changesPromotionEligibility) {
        await ensurePromotionChangeDoesNotAffectBookings(
            (promotions) => {
                return promotions.map((item) => {
                    return item.id === promotion.id
                        ? { ...item, ...updateData }
                        : item;
                });
            }
        );
    }

    return promotionRepository.updatePromotion(
        promotion.id,
        updateData,
        auditContext
    );
};

const changePromotionStatus = async (
    id,
    status,
    auditContext = {}
) => {
    const promotion = await getAdminPromotionById(id);

    if (
        status !== PROMOTION_STATUSES.ACTIVE &&
        status !== PROMOTION_STATUSES.INACTIVE
    ) {
        throw createHttpError(400, "Invalid promotion status");
    }

    if (promotion.status !== status) {
        await ensurePromotionChangeDoesNotAffectBookings(
            (promotions) => {
                return promotions.map((item) => {
                    return item.id === promotion.id
                        ? { ...item, status }
                        : item;
                });
            }
        );
    }

    return promotionRepository.changePromotionStatus(
        promotion.id,
        status,
        auditContext
    );
};

module.exports = {
    getPublicPromotions,
    getMyPromotions,
    previewPromotion,
    calculateBestPromotion,
    getAdminPromotions,
    getAdminPromotionById,
    createPromotion,
    updatePromotion,
    changePromotionStatus
};