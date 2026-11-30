
package com.example.barber_shop.data.model;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public final class AvailabilitySlot {

    private final String slotId;
    private final String barberId;
    private final String date;
    private final String startTime;
    private final String endTime;
    private final long createdAtMillis;

    public AvailabilitySlot(
            String slotId,
            String barberId,
            String date,
            String startTime,
            String endTime
    ) {
        this(
                slotId,
                barberId,
                date,
                startTime,
                endTime,
                System.currentTimeMillis()
        );
    }

    public AvailabilitySlot(
            String slotId,
            String barberId,
            String date,
            String startTime,
            String endTime,
            long createdAtMillis
    ) {
        String validatedSlotId = requireText(
                slotId,
                "Mã khung giờ không hợp lệ."
        );

        String validatedBarberId = requireText(
                barberId,
                "Mã Barber không hợp lệ."
        );

        String validatedDate = requireText(
                date,
                "Ngày không hợp lệ."
        );

        String validatedStartTime = requireText(
                startTime,
                "Giờ bắt đầu không hợp lệ."
        );

        String validatedEndTime = requireText(
                endTime,
                "Giờ kết thúc không hợp lệ."
        );

        if (!isValidDate(validatedDate)) {
            throw new IllegalArgumentException(
                    "Ngày phải đúng định dạng yyyy-MM-dd và tồn tại."
            );
        }

        int startMinutes = timeToMinutes(
                validatedStartTime
        );

        int endMinutes = timeToMinutes(
                validatedEndTime
        );

        if (startMinutes < 0
                || endMinutes < 0
                || startMinutes >= endMinutes) {
            throw new IllegalArgumentException(
                    "Khoảng thời gian không hợp lệ."
            );
        }

        if (startMinutes % 30 != 0
                || endMinutes % 30 != 0) {
            throw new IllegalArgumentException(
                    "Khung giờ phải theo mốc 30 phút."
            );
        }

        if (createdAtMillis <= 0) {
            throw new IllegalArgumentException(
                    "Thời điểm tạo không hợp lệ."
            );
        }

        this.slotId = validatedSlotId;
        this.barberId = validatedBarberId;
        this.date = validatedDate;
        this.startTime = validatedStartTime;
        this.endTime = validatedEndTime;
        this.createdAtMillis = createdAtMillis;
    }

    private static String requireText(
            String value,
            String message
    ) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(message);
        }

        return value.trim();
    }

    public static boolean isValidDate(String date) {
        if (date == null
                || !date.matches(
                "[0-9]{4}-[0-9]{2}-[0-9]{2}"
        )) {
            return false;
        }

        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        "yyyy-MM-dd",
                        Locale.US
                );

        formatter.setLenient(false);

        try {
            Date parsed = formatter.parse(date);

            return parsed != null
                    && date.equals(
                    formatter.format(parsed)
            );

        } catch (ParseException e) {
            return false;
        }
    }

    public static int timeToMinutes(String time) {
        if (time == null
                || !time.matches(
                "([01][0-9]|2[0-3]):[0-5][0-9]"
        )) {
            return -1;
        }

        int hour = Integer.parseInt(
                time.substring(0, 2)
        );

        int minute = Integer.parseInt(
                time.substring(3, 5)
        );

        return hour * 60 + minute;
    }

    public boolean overlaps(AvailabilitySlot other) {
        if (other == null
                || !barberId.equals(other.barberId)
                || !date.equals(other.date)) {
            return false;
        }

        return getStartMinutes() < other.getEndMinutes()
                && other.getStartMinutes() < getEndMinutes();
    }

    public boolean containsTimeRange(
            String requestedStartTime,
            int durationMinutes
    ) {
        int requestedStart = timeToMinutes(
                requestedStartTime
        );

        if (requestedStart < 0
                || durationMinutes <= 0) {
            return false;
        }

        long requestedEnd =
                (long) requestedStart + durationMinutes;

        return requestedStart >= getStartMinutes()
                && requestedEnd <= getEndMinutes();
    }

    public String getSlotId() {
        return slotId;
    }

    public String getBarberId() {
        return barberId;
    }

    public String getDate() {
        return date;
    }

    public String getStartTime() {
        return startTime;
    }

    public String getEndTime() {
        return endTime;
    }

    public long getCreatedAtMillis() {
        return createdAtMillis;
    }

    public int getStartMinutes() {
        return timeToMinutes(startTime);
    }

    public int getEndMinutes() {
        return timeToMinutes(endTime);
    }

    public int getDurationMinutes() {
        return getEndMinutes() - getStartMinutes();
    }
}
