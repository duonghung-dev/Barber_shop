
const pool = require("../../config/db");

const UUID_REGEX =
    /^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$/;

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

const isValidId = (id) => UUID_REGEX.test(id);

const mapRow = (row) => {
    return row ? {
        id: row.id,
        customerId: row.customer_id,
        barberId: row.barber_id,
        createdAt: new Date(row.created_at).toISOString()
    } : null;
};

const findAll = async ({ customerId, barberId } = {}) => {
    const conditions = [];
    const values = [];

    for (const [column, value] of [
        ["customer_id", customerId],
        ["barber_id", barberId]
    ]) {
        if (value === undefined || value === null) continue;

        const id = normalizeId(value);
        if (!isValidId(id)) return [];

        values.push(id);
        conditions.push(`${column} = $${values.length}`);
    }

    const where = conditions.length
        ? `WHERE ${conditions.join(" AND ")}`
        : "";

    const { rows } = await pool.query(
        `SELECT * FROM public.favorites ${where}
         ORDER BY created_at DESC, id ASC`,
        values
    );

    return rows.map(mapRow);
};

const findById = async (id) => {
    const normalizedId = normalizeId(id);
    if (!isValidId(normalizedId)) return null;

    const { rows } = await pool.query(
        `SELECT * FROM public.favorites WHERE id = $1`,
        [normalizedId]
    );

    return mapRow(rows[0]);
};

const findByCustomerId = async (customerId) => {
    const id = normalizeId(customerId);
    if (!isValidId(id)) return [];

    return findAll({ customerId: id });
};

const findByCustomerAndBarber = async (customerId, barberId) => {
    const ids = [customerId, barberId].map(normalizeId);
    if (!ids.every(isValidId)) return null;

    const { rows } = await pool.query(
        `SELECT * FROM public.favorites
         WHERE customer_id = $1 AND barber_id = $2`,
        ids
    );

    return mapRow(rows[0]);
};

const existsByCustomerAndBarber = async (customerId, barberId) => {
    const ids = [customerId, barberId].map(normalizeId);
    if (!ids.every(isValidId)) return false;

    const { rows } = await pool.query(
        `SELECT EXISTS (
            SELECT 1 FROM public.favorites
            WHERE customer_id = $1 AND barber_id = $2
         ) AS is_favorite`,
        ids
    );

    return rows[0].is_favorite;
};

const createFavorite = async ({ customerId, barberId }) => {
    const ids = [customerId, barberId].map(normalizeId);

    if (!ids.every(isValidId)) {
        throw createHttpError(
            400,
            "Valid customer ID and barber ID are required"
        );
    }

    try {
        const { rows } = await pool.query(
            `INSERT INTO public.favorites (customer_id, barber_id)
             VALUES ($1, $2)
             RETURNING *`,
            ids
        );

        return mapRow(rows[0]);
    } catch (error) {
        if (error.code === "23505") {
            throw createHttpError(
                409,
                "This barber is already in your favorites"
            );
        }

        if (error.code === "23503") {
            throw createHttpError(
                409,
                "Customer or barber is no longer available"
            );
        }

        throw error;
    }
};

const deleteFavorite = async (customerId, barberId) => {
    const ids = [customerId, barberId].map(normalizeId);

    if (!ids.every(isValidId)) {
        throw createHttpError(404, "Favorite not found");
    }

    const { rows } = await pool.query(
        `DELETE FROM public.favorites
         WHERE customer_id = $1 AND barber_id = $2
         RETURNING *`,
        ids
    );

    if (!rows.length) {
        throw createHttpError(404, "Favorite not found");
    }

    return mapRow(rows[0]);
};

module.exports = {
    findAll,
    findById,
    findByCustomerId,
    findByCustomerAndBarber,
    existsByCustomerAndBarber,
    createFavorite,
    deleteFavorite
};
