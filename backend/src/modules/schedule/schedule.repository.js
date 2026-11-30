
const { randomUUID } = require("node:crypto");
const pool = require("../../config/db");

const TIME_OFF_COLUMNS = `
    id, barber_id, start_at, end_at, reason,
    created_at, updated_at
`;

const mapTimeOff = (row) => {
    if (!row) return null;

    return {
        id: row.id,
        barberId: row.barber_id,
        startAt: new Date(row.start_at).toISOString(),
        endAt: new Date(row.end_at).toISOString(),
        reason: row.reason,
        createdAt: new Date(row.created_at).toISOString(),
        updatedAt: new Date(row.updated_at).toISOString()
    };
};

const withTransaction = async (operation) => {
    const client = await pool.connect();
    let destroyClient = false;

    try {
        await client.query("BEGIN");
        const result = await operation(client);
        await client.query("COMMIT");
        return result;
    } catch (error) {
        try {
            await client.query("ROLLBACK");
        } catch {
            destroyClient = true;
        }
        throw error;
    } finally {
        client.release(destroyClient);
    }
};

const toAuditWeeklySchedule = (schedule) => {
    if (!schedule) return null;

    return {
        barberId: schedule.barberId,
        workingDayCount: schedule.workingDays.length,
        shiftCount: schedule.workingDays.reduce(
            (total, day) => total + day.shifts.length,
            0
        ),
        workingDays: schedule.workingDays.map((day) => ({
            dayOfWeek: day.dayOfWeek,
            shifts: day.shifts.map((shift) => ({
                startTime: shift.startTime,
                endTime: shift.endTime
            }))
        }))
    };
};

const toAuditTimeOff = (timeOff) => {
    if (!timeOff) return null;

    return {
        id: timeOff.id,
        barberId: timeOff.barberId,
        startAt: timeOff.startAt,
        endAt: timeOff.endAt
    };
};

const recordScheduleAudit = async (
    client, action, entityType, entityId, beforeData, afterData, auditContext
) => {
    const auditService = require("../audit/audit.service");

    await auditService.recordAuditLog({
        actorUserId: auditContext.actorUserId ?? null,
        action,
        entityType,
        entityId,
        beforeData,
        afterData,
        requestId: auditContext.requestId ?? randomUUID(),
        ipAddress: auditContext.ipAddress ?? null
    }, client);
};

const findWeeklyScheduleByBarberId = async (
    barberId,
    client = pool
) => {
    const result = await client.query(
        `SELECT w.barber_id, w.created_at, w.updated_at,
                d.day_of_week,
                LEFT(s.start_time::text, 5) AS start_time,
                LEFT(s.end_time::text, 5) AS end_time
         FROM public.barber_weekly_schedules w
         LEFT JOIN public.barber_working_days d
             ON d.barber_id = w.barber_id
         LEFT JOIN public.barber_working_shifts s
             ON s.working_day_id = d.id
         WHERE w.barber_id = $1::uuid
         ORDER BY d.day_of_week, s.start_time, s.end_time`,
        [barberId]
    );

    if (!result.rows.length) return null;

    const first = result.rows[0];
    const days = new Map();

    for (const row of result.rows) {
        if (row.day_of_week === null) continue;

        if (!days.has(row.day_of_week)) {
            days.set(row.day_of_week, {
                dayOfWeek: row.day_of_week,
                shifts: []
            });
        }

        if (row.start_time !== null && row.end_time !== null) {
            days.get(row.day_of_week).shifts.push({
                startTime: row.start_time,
                endTime: row.end_time
            });
        }
    }

    return {
        barberId: first.barber_id,
        workingDays: [...days.values()],
        createdAt: new Date(first.created_at).toISOString(),
        updatedAt: new Date(first.updated_at).toISOString()
    };
};

const replaceWeeklySchedule = async (barberId, workingDays, auditContext = {}) => {
    try {
        return await withTransaction(async (client) => {
            await client.query(
                `SELECT id FROM public.barbers WHERE id = $1::uuid FOR UPDATE`,
                [barberId]
            );

            const before = await findWeeklyScheduleByBarberId(barberId, client);

            await client.query(
                `INSERT INTO public.barber_weekly_schedules (barber_id)
                 VALUES ($1::uuid)
                 ON CONFLICT (barber_id)
                 DO UPDATE SET updated_at = NOW()`,
                [barberId]
            );

            await client.query(
                `DELETE FROM public.barber_working_shifts s
                 USING public.barber_working_days d
                 WHERE s.working_day_id = d.id
                   AND d.barber_id = $1::uuid`,
                [barberId]
            );

            await client.query(
                `DELETE FROM public.barber_working_days
                 WHERE barber_id = $1::uuid`,
                [barberId]
            );

            for (const day of workingDays) {
                const dayResult = await client.query(
                    `INSERT INTO public.barber_working_days (
                        barber_id, day_of_week
                     ) VALUES ($1::uuid, $2::smallint)
                     RETURNING id`,
                    [barberId, day.dayOfWeek]
                );

                const workingDayId = dayResult.rows[0].id;

                for (const shift of day.shifts) {
                    await client.query(
                        `INSERT INTO public.barber_working_shifts (
                            working_day_id, start_time, end_time
                         ) VALUES ($1::uuid, $2::time, $3::time)`,
                        [workingDayId, shift.startTime, shift.endTime]
                    );
                }
            }

            const schedule = await findWeeklyScheduleByBarberId(
                barberId,
                client
            );

            if (!before || JSON.stringify(before.workingDays) !== JSON.stringify(schedule.workingDays)) {
                await recordScheduleAudit(
                    client,
                    "WEEKLY_SCHEDULE_UPDATED",
                    "barber_weekly_schedules",
                    barberId,
                    toAuditWeeklySchedule(before),
                    toAuditWeeklySchedule(schedule),
                    auditContext
                );
            }

            return schedule;
        });
    } catch (error) {
        if (error.code === "23P01") {
            const conflict = new Error("Working shifts must not overlap");
            conflict.statusCode = 409;
            throw conflict;
        }

        throw error;
    }
};

const findTimeOffByBarberId = async (barberId) => {
    const result = await pool.query(
        `SELECT ${TIME_OFF_COLUMNS}
         FROM public.barber_time_off
         WHERE barber_id = $1::uuid
         ORDER BY start_at, id`,
        [barberId]
    );

    return result.rows.map(mapTimeOff);
};

const findTimeOffById = async (id) => {
    const result = await pool.query(
        `SELECT ${TIME_OFF_COLUMNS}
         FROM public.barber_time_off
         WHERE id = $1::uuid`,
        [id]
    );

    return mapTimeOff(result.rows[0]);
};

const findTimeOffOverlappingRange = async (
    barberId,
    startAt,
    endAt
) => {
    const result = await pool.query(
        `SELECT ${TIME_OFF_COLUMNS}
         FROM public.barber_time_off
         WHERE barber_id = $1::uuid
           AND start_at < $3::timestamptz
           AND end_at > $2::timestamptz
         ORDER BY start_at, id`,
        [barberId, startAt, endAt]
    );

    return result.rows.map(mapTimeOff);
};

const createTimeOff = async ({
    barberId,
    startAt,
    endAt,
    reason = null
}, auditContext = {}) => {
    try {
        return await withTransaction(async (client) => {
            const result = await client.query(
                `INSERT INTO public.barber_time_off (
                    barber_id, start_at, end_at, reason
                 ) VALUES ($1::uuid, $2::timestamptz, $3::timestamptz, $4)
                 RETURNING ${TIME_OFF_COLUMNS}`,
                [barberId, startAt, endAt, reason]
            );

            const timeOff = mapTimeOff(result.rows[0]);

            await recordScheduleAudit(
                client, "TIME_OFF_CREATED", "barber_time_off", timeOff.id,
                null, toAuditTimeOff(timeOff), auditContext
            );

            return timeOff;
        });
    } catch (error) {
        if (error.code === "23P01") {
            const conflict = new Error(
                "Time-off period overlaps with an existing time-off period"
            );
            conflict.statusCode = 409;
            throw conflict;
        }

        throw error;
    }
};

const deleteTimeOff = async (id, barberId, auditContext = {}) => {
    return withTransaction(async (client) => {
        const result = await client.query(
            `DELETE FROM public.barber_time_off
             WHERE id = $1::uuid
               AND barber_id = $2::uuid
             RETURNING ${TIME_OFF_COLUMNS}`,
            [id, barberId]
        );

        const timeOff = mapTimeOff(result.rows[0]);

        if (!timeOff) return null;

        await recordScheduleAudit(
            client, "TIME_OFF_DELETED", "barber_time_off", timeOff.id,
            toAuditTimeOff(timeOff), null, auditContext
        );

        return timeOff;
    });
};

module.exports = {
    findWeeklyScheduleByBarberId,
    replaceWeeklySchedule,
    findTimeOffByBarberId,
    findTimeOffById,
    findTimeOffOverlappingRange,
    createTimeOff,
    deleteTimeOff
};
