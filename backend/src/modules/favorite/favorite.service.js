
const favoriteRepository = require("./favorite.repository");
const authRepository = require("../auth/auth.repository");
const barberRepository = require("../barber/barber.repository");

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

const getBarberOrThrow = async (barberId) => {
    const barber = await barberRepository.findById(
        normalizeId(barberId),
        {
            includeInactive: true
        }
    );

    if (!barber) {
        throw createHttpError(
            404,
            "Barber not found"
        );
    }

    return barber;
};

const getActiveBarberOrThrow = async (barberId) => {
    const barber = await getBarberOrThrow(
        barberId
    );

    if (barber.status !== "ACTIVE") {
        throw createHttpError(
            409,
            "Only active barbers can be added to favorites"
        );
    }

    return barber;
};

const toBarberSummary = (barber) => {
    if (!barber) {
        return null;
    }

    return {
        id: barber.id,
        name: barber.name,
        imageUrl: barber.imageUrl ?? null,
        branchId: barber.branchId,
        status: barber.status
    };
};

const toFavoriteResponse = (favorite, barber) => {
    return {
        id: favorite.id,
        barberId: favorite.barberId,
        createdAt: favorite.createdAt,
        barber: toBarberSummary(barber)
    };
};

const addFavoriteBarber = async (
    customerUserId,
    barberId
) => {
    const customer = await getCurrentCustomer(
        customerUserId
    );

    const barber = await getActiveBarberOrThrow(
        barberId
    );

    const existingFavorite =
        await favoriteRepository.findByCustomerAndBarber(
            customer.id,
            barber.id
        );

    if (existingFavorite) {
        throw createHttpError(
            409,
            "This barber is already in your favorites"
        );
    }

    const favorite = await favoriteRepository.createFavorite({
        customerId: customer.id,
        barberId: barber.id
    });

    return toFavoriteResponse(
        favorite,
        barber
    );
};

const getMyFavoriteBarbers = async (
    customerUserId
) => {
    const customer = await getCurrentCustomer(
        customerUserId
    );

    const favorites = await favoriteRepository.findByCustomerId(
        customer.id
    );

    const results = await Promise.all(
        favorites.map(async (favorite) => {
            const barber = await barberRepository.findById(
                favorite.barberId,
                {
                    includeInactive: true
                }
            );

            return toFavoriteResponse(
                favorite,
                barber
            );
        })
    );

    return results;
};

const getFavoriteBarberStatus = async (
    customerUserId,
    barberId
) => {
    const customer = await getCurrentCustomer(
        customerUserId
    );

    const barber = await getBarberOrThrow(
        barberId
    );

    const isFavorite =
        await favoriteRepository.existsByCustomerAndBarber(
            customer.id,
            barber.id
        );

    return {
        barberId: barber.id,
        isFavorite
    };
};

const removeFavoriteBarber = async (
    customerUserId,
    barberId
) => {
    const customer = await getCurrentCustomer(
        customerUserId
    );

    const favorite = await favoriteRepository.deleteFavorite(
        customer.id,
        normalizeId(barberId)
    );

    return {
        id: favorite.id,
        barberId: favorite.barberId,
        removed: true
    };
};

module.exports = {
    addFavoriteBarber,
    getMyFavoriteBarbers,
    getFavoriteBarberStatus,
    removeFavoriteBarber
};
