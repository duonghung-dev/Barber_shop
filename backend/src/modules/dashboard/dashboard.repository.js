
const bookingRepository = require("../booking/booking.repository");
const barberRepository = require("../barber/barber.repository");
const branchRepository = require("../branch/branch.repository");

const normalizeId = (value) => {
    return typeof value === "string"
        ? value.trim().toLowerCase()
        : "";
};

const findBookings = async ({
    branchId,
    barberId,
    startFrom,
    startTo
} = {}) => {
    return bookingRepository.findAll({
        branchId: branchId
            ? normalizeId(branchId)
            : undefined,
        barberId: barberId
            ? normalizeId(barberId)
            : undefined,
        startFrom,
        startTo
    });
};

const findBarbers = async ({
    branchId
} = {}) => {
    const barbers = await barberRepository.findAll({
        includeInactive: true
    });

    if (!branchId) {
        return barbers;
    }

    const normalizedBranchId = normalizeId(branchId);

    return barbers.filter((barber) => {
        return normalizeId(barber.branchId) ===
            normalizedBranchId;
    });
};

const findBranches = async ({
    branchId
} = {}) => {
    const branches = await branchRepository.findAll({
        includeInactive: true
    });

    if (!branchId) {
        return branches;
    }

    const normalizedBranchId = normalizeId(branchId);

    return branches.filter((branch) => {
        return normalizeId(branch.id) ===
            normalizedBranchId;
    });
};

const getAdminOverviewData = async ({
    branchId,
    startFrom,
    startTo
} = {}) => {
    const [bookings, barbers, branches] =
        await Promise.all([
            findBookings({
                branchId,
                startFrom,
                startTo
            }),
            findBarbers({
                branchId
            }),
            findBranches({
                branchId
            })
        ]);

    return {
        bookings,
        barbers,
        branches
    };
};

const getAdminBookingData = async ({
    branchId,
    startFrom,
    startTo
} = {}) => {
    const bookings = await findBookings({
        branchId,
        startFrom,
        startTo
    });

    return {
        bookings
    };
};

const getAdminBarberData = async ({
    branchId,
    startFrom,
    startTo
} = {}) => {
    const [bookings, allBarbers, branches] =
        await Promise.all([
            findBookings({
                branchId,
                startFrom,
                startTo
            }),
            findBarbers(),
            findBranches({
                branchId
            })
        ]);

    const normalizedBranchId = normalizeId(branchId);

    if (!normalizedBranchId) {
        return {
            bookings,
            barbers: allBarbers,
            branches
        };
    }

    const bookedBarberIds = new Set(
        bookings.map((booking) => normalizeId(booking.barberId))
    );

    const barbers = allBarbers
        .filter((barber) => {
            return normalizeId(barber.branchId) === normalizedBranchId ||
                bookedBarberIds.has(normalizeId(barber.id));
        })
        .map((barber) => {
            if (normalizeId(barber.branchId) === normalizedBranchId) {
                return barber;
            }

            return {
                ...barber,
                branchId: normalizedBranchId
            };
        });

    return {
        bookings,
        barbers,
        branches
    };
};

const getAdminBranchData = async ({
    branchId,
    startFrom,
    startTo
} = {}) => {
    const [bookings, branches] =
        await Promise.all([
            findBookings({
                branchId,
                startFrom,
                startTo
            }),
            findBranches({
                branchId
            })
        ]);

    return {
        bookings,
        branches
    };
};

const getBarberDashboardData = async (
    userId
) => {
    const normalizedUserId = normalizeId(userId);

    const barber = await barberRepository.findByUserId(
        normalizedUserId
    );

    if (!barber) {
        return {
            barber: null,
            bookings: []
        };
    }

    const bookings =
        await bookingRepository.findByBarberId(
            barber.id
        );

    return {
        barber,
        bookings
    };
};

module.exports = {
    getAdminOverviewData,
    getAdminBookingData,
    getAdminBarberData,
    getAdminBranchData,
    getBarberDashboardData
};
