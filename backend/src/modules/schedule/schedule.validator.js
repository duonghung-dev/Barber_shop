
const { sendError } = require("../../utils/apiResponse");

const UUID_REGEX =
    /^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$/;

const TIME_REGEX = /^([01]\d|2[0-3]):[0-5]\d$/;

const DATE_REGEX = /^\d{4}-\d{2}-\d{2}$/;

const DATETIME_REGEX =
    /^(\d{4}-\d{2}-\d{2})T([01]\d|2[0-3]):([0-5]\d)(?::([0-5]\d)(?:\.\d{1,3})?)?(Z|[+-](?:0\d|1[0-4]):[0-5]\d)$/;

const isPlainObject = (value) => {
    return (
        value !== null &&
        typeof value === "object" &&
        !Array.isArray(value)
    );
};

const createValidationError = (field, message) => {
    return {
        field,
        message
    };
};

const sendValidationErrors = (res, errors) => {
    return sendError(res, {
        statusCode: 400,
        message: "Validation failed",
        errors
    });
};

const validateAllowedFields = (
    object,
    allowedFields,
    errors,
    prefix = ""
) => {
    for (const field of Object.keys(object)) {
        if (!allowedFields.includes(field)) {
            errors.push(
                createValidationError(
                    prefix ? `${prefix}.${field}` : field,
                    "Field is not allowed"
                )
            );
        }
    }
};

const isValidDate = (value) => {
    if (
        typeof value !== "string" ||
        !DATE_REGEX.test(value) ||
        value.startsWith("0000-")
    ) {
        return false;
    }

    const date = new Date(`${value}T00:00:00.000Z`);

    return (
        Number.isFinite(date.getTime()) &&
        date.toISOString().slice(0, 10) === value
    );
};

const isValidDateTime = (value) => {
    if (typeof value !== "string") {
        return false;
    }

    const match = DATETIME_REGEX.exec(value);

    if (!match) {
        return false;
    }

    if (!isValidDate(match[1])) {
        return false;
    }

    const timezone = match[5];

    if (timezone !== "Z") {
        const offsetHours = Number(timezone.slice(1, 3));
        const offsetMinutes = Number(timezone.slice(4, 6));

        if (
            offsetHours > 14 ||
            (offsetHours === 14 && offsetMinutes !== 0)
        ) {
            return false;
        }
    }

    return Number.isFinite(Date.parse(value));
};

const timeToMinutes = (time) => {
    if (
        typeof time !== "string" ||
        !TIME_REGEX.test(time)
    ) {
        return null;
    }

    const [hours, minutes] = time.split(":").map(Number);

    return hours * 60 + minutes;
};

const validateBarberId = (req, res, next) => {
    const barberId = req.params.barberId;

    if (
        typeof barberId !== "string" ||
        !UUID_REGEX.test(barberId)
    ) {
        return sendValidationErrors(res, [
            createValidationError(
                "barberId",
                "A valid barber ID is required"
            )
        ]);
    }

    return next();
};

const validateTimeOffId = (req, res, next) => {
    const timeOffId = req.params.id;

    if (
        typeof timeOffId !== "string" ||
        !UUID_REGEX.test(timeOffId)
    ) {
        return sendValidationErrors(res, [
            createValidationError(
                "id",
                "A valid time-off ID is required"
            )
        ]);
    }

    return next();
};

const validateWeeklySchedule = (req, res, next) => {
    const body = req.body;

    if (!isPlainObject(body)) {
        return sendValidationErrors(res, [
            createValidationError(
                "body",
                "Request body must be a JSON object"
            )
        ]);
    }

    const errors = [];

    validateAllowedFields(
        body,
        ["workingDays"],
        errors
    );

    if (!Array.isArray(body.workingDays)) {
        errors.push(
            createValidationError(
                "workingDays",
                "Working days must be an array"
            )
        );

        return sendValidationErrors(res, errors);
    }

    if (body.workingDays.length > 7) {
        errors.push(
            createValidationError(
                "workingDays",
                "A weekly schedule cannot have more than 7 days"
            )
        );
    }

    const usedDays = new Set();

    body.workingDays.forEach((day, dayIndex) => {
        const dayField = `workingDays[${dayIndex}]`;

        if (!isPlainObject(day)) {
            errors.push(
                createValidationError(
                    dayField,
                    "Working day must be an object"
                )
            );

            return;
        }

        validateAllowedFields(
            day,
            ["dayOfWeek", "shifts"],
            errors,
            dayField
        );

        if (
            !Number.isInteger(day.dayOfWeek) ||
            day.dayOfWeek < 1 ||
            day.dayOfWeek > 7
        ) {
            errors.push(
                createValidationError(
                    `${dayField}.dayOfWeek`,
                    "Day of week must be an integer from 1 to 7"
                )
            );
        } else {
            if (usedDays.has(day.dayOfWeek)) {
                errors.push(
                    createValidationError(
                        `${dayField}.dayOfWeek`,
                        "Duplicate working day is not allowed"
                    )
                );
            }

            usedDays.add(day.dayOfWeek);
        }

        if (
            !Array.isArray(day.shifts) ||
            day.shifts.length === 0 ||
            day.shifts.length > 8
        ) {
            errors.push(
                createValidationError(
                    `${dayField}.shifts`,
                    "Shifts must be an array containing 1 to 8 shifts"
                )
            );

            return;
        }

        const validShifts = [];

        day.shifts.forEach((shift, shiftIndex) => {
            const shiftField =
                `${dayField}.shifts[${shiftIndex}]`;

            if (!isPlainObject(shift)) {
                errors.push(
                    createValidationError(
                        shiftField,
                        "Shift must be an object"
                    )
                );

                return;
            }

            validateAllowedFields(
                shift,
                ["startTime", "endTime"],
                errors,
                shiftField
            );

            const startMinutes = timeToMinutes(
                shift.startTime
            );

            const endMinutes = timeToMinutes(
                shift.endTime
            );

            if (startMinutes === null) {
                errors.push(
                    createValidationError(
                        `${shiftField}.startTime`,
                        "Start time must use HH:mm format"
                    )
                );
            }

            if (endMinutes === null) {
                errors.push(
                    createValidationError(
                        `${shiftField}.endTime`,
                        "End time must use HH:mm format"
                    )
                );
            }

            if (
                startMinutes === null ||
                endMinutes === null
            ) {
                return;
            }

            if (startMinutes >= endMinutes) {
                errors.push(
                    createValidationError(
                        shiftField,
                        "End time must be later than start time"
                    )
                );

                return;
            }

            validShifts.push({
                startMinutes,
                endMinutes
            });
        });

        validShifts.sort((a, b) => {
            return a.startMinutes - b.startMinutes;
        });

        for (let i = 1; i < validShifts.length; i++) {
            const previousShift = validShifts[i - 1];
            const currentShift = validShifts[i];

            if (
                currentShift.startMinutes <
                previousShift.endMinutes
            ) {
                errors.push(
                    createValidationError(
                        `${dayField}.shifts`,
                        "Working shifts must not overlap"
                    )
                );

                break;
            }
        }
    });

    if (errors.length > 0) {
        return sendValidationErrors(res, errors);
    }

    return next();
};

const validateCreateTimeOff = (req, res, next) => {
    const body = req.body;

    if (!isPlainObject(body)) {
        return sendValidationErrors(res, [
            createValidationError(
                "body",
                "Request body must be a JSON object"
            )
        ]);
    }

    const errors = [];

    validateAllowedFields(
        body,
        ["startAt", "endAt", "reason"],
        errors
    );

    const validStartAt = isValidDateTime(body.startAt);
    const validEndAt = isValidDateTime(body.endAt);

    if (!validStartAt) {
        errors.push(
            createValidationError(
                "startAt",
                "Start time must be a valid ISO 8601 datetime with timezone"
            )
        );
    }

    if (!validEndAt) {
        errors.push(
            createValidationError(
                "endAt",
                "End time must be a valid ISO 8601 datetime with timezone"
            )
        );
    }

    if (validStartAt && validEndAt) {
        const startTimestamp = Date.parse(body.startAt);
        const endTimestamp = Date.parse(body.endAt);

        if (startTimestamp >= endTimestamp) {
            errors.push(
                createValidationError(
                    "endAt",
                    "End time must be later than start time"
                )
            );
        }
    }

    if (
        body.reason !== undefined &&
        body.reason !== null &&
        (
            typeof body.reason !== "string" ||
            body.reason.includes("\0") ||
            body.reason.trim().length > 500
        )
    ) {
        errors.push(
            createValidationError(
                "reason",
                "Reason must be a string with at most 500 characters and no NUL characters"
            )
        );
    }

    if (errors.length > 0) {
        return sendValidationErrors(res, errors);
    }

    return next();
};

const validateAvailabilityQuery = (req, res, next) => {
    const query = req.query;

    if (!isPlainObject(query)) {
        return sendValidationErrors(res, [
            createValidationError(
                "query",
                "Query parameters are invalid"
            )
        ]);
    }

    const errors = [];

    validateAllowedFields(
        query,
        ["barberId", "serviceId", "date"],
        errors
    );

    if (
        typeof query.barberId !== "string" ||
        !UUID_REGEX.test(query.barberId)
    ) {
        errors.push(
            createValidationError(
                "barberId",
                "A valid barber ID is required"
            )
        );
    }

    if (
        typeof query.serviceId !== "string" ||
        !UUID_REGEX.test(query.serviceId)
    ) {
        errors.push(
            createValidationError(
                "serviceId",
                "A valid service ID is required"
            )
        );
    }

    if (!isValidDate(query.date)) {
        errors.push(
            createValidationError(
                "date",
                "Date must be a valid date in YYYY-MM-DD format"
            )
        );
    }

    if (errors.length > 0) {
        return sendValidationErrors(res, errors);
    }

    return next();
};

module.exports = {
    validateBarberId,
    validateTimeOffId,
    validateWeeklySchedule,
    validateCreateTimeOff,
    validateAvailabilityQuery
};
