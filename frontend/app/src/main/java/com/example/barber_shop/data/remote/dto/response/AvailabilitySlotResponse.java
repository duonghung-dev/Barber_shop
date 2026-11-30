package com.example.barber_shop.data.remote.dto.response;

import com.google.gson.annotations.SerializedName;

import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import java.util.regex.Pattern;

public class AvailabilitySlotResponse {

    private static final Pattern TIME_PATTERN =
            Pattern.compile(
                    "^([01]\\d|2[0-3]):[0-5]\\d$"
            );

    private static final Pattern TIMESTAMP_PATTERN =
            Pattern.compile(
                    "^\\d{4}-\\d{2}-\\d{2}T([01]\\d|2[0-3]):[0-5]\\d:00\\+07:00$"
            );

    private static final TimeZone VIETNAM_TIME_ZONE =
            TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    @SerializedName("startTime")
    private String startTime;

    @SerializedName("endTime")
    private String endTime;

    @SerializedName("startAt")
    private String startAt;

    @SerializedName("endAt")
    private String endAt;

    public String getStartTime() {
        return startTime;
    }

    public String getEndTime() {
        return endTime;
    }

    public String getStartAt() {
        return startAt;
    }

    public String getEndAt() {
        return endAt;
    }

    public int getStartMinutes() {
        return convertTimeToMinutes(startTime);
    }

    public int getEndMinutes() {
        return convertTimeToMinutes(endTime);
    }

    public Long getStartTimestamp() {
        return parseTimestamp(startAt);
    }

    public Long getEndTimestamp() {
        return parseTimestamp(endAt);
    }

    public String getDate() {
        Long timestamp = getStartTimestamp();

        if (timestamp == null) {
            return null;
        }

        return formatVietnamTimestamp(
                timestamp,
                "yyyy-MM-dd"
        );
    }

    public boolean hasValidTimeRange() {
        int startMinutes = getStartMinutes();
        int endMinutes = getEndMinutes();

        return startMinutes >= 0
                && endMinutes >= 0
                && startMinutes < endMinutes;
    }

    public boolean hasValidTimestampRange() {
        Long startTimestamp = getStartTimestamp();
        Long endTimestamp = getEndTimestamp();

        return startTimestamp != null
                && endTimestamp != null
                && startTimestamp < endTimestamp;
    }

    public boolean hasConsistentTimeValues() {
        if (!hasValidTimeRange()) {
            return false;
        }

        Long startTimestamp = getStartTimestamp();
        Long endTimestamp = getEndTimestamp();

        if (startTimestamp == null
                || endTimestamp == null
                || startTimestamp >= endTimestamp) {
            return false;
        }

        String actualStartTime =
                formatVietnamTimestamp(
                        startTimestamp,
                        "HH:mm"
                );

        String actualEndTime =
                formatVietnamTimestamp(
                        endTimestamp,
                        "HH:mm"
                );

        String actualStartDate =
                formatVietnamTimestamp(
                        startTimestamp,
                        "yyyy-MM-dd"
                );

        String actualEndDate =
                formatVietnamTimestamp(
                        endTimestamp,
                        "yyyy-MM-dd"
                );

        if (!actualStartDate.equals(actualEndDate)) {
            return false;
        }

        if (!startTime.equals(actualStartTime)
                || !endTime.equals(actualEndTime)) {
            return false;
        }

        long expectedDurationMillis =
                (getEndMinutes() - getStartMinutes())
                        * 60000L;

        return endTimestamp - startTimestamp
                == expectedDurationMillis;
    }

    public boolean isValid() {
        return hasConsistentTimeValues();
    }

    public int getDurationMinutes() {
        if (!isValid()) {
            return -1;
        }

        return getEndMinutes()
                - getStartMinutes();
    }

    public boolean belongsToDate(
            String date
    ) {
        return date != null
                && isValid()
                && date.equals(getDate());
    }

    public boolean matchesDuration(
            int durationMinutes
    ) {
        return durationMinutes > 0
                && isValid()
                && getDurationMinutes()
                == durationMinutes;
    }

    public boolean matchesSlotInterval(
            int slotIntervalMinutes
    ) {
        return slotIntervalMinutes > 0
                && isValid()
                && getStartMinutes()
                % slotIntervalMinutes == 0;
    }

    public boolean isValidFor(
            String date,
            int durationMinutes,
            int slotIntervalMinutes
    ) {
        return belongsToDate(date)
                && matchesDuration(durationMinutes)
                && matchesSlotInterval(
                slotIntervalMinutes
        );
    }

    public boolean isUpcoming(
            long currentTimestamp
    ) {
        if (!isValid()) {
            return false;
        }

        Long startTimestamp =
                getStartTimestamp();

        return startTimestamp != null
                && startTimestamp > currentTimestamp;
    }

    public String getDisplayTimeRange() {
        if (!isValid()) {
            return "—";
        }

        return startTime
                + " – "
                + endTime;
    }

    private static int convertTimeToMinutes(
            String time
    ) {
        if (time == null
                || !TIME_PATTERN.matcher(time).matches()) {
            return -1;
        }

        int hours = Integer.parseInt(
                time.substring(0, 2)
        );

        int minutes = Integer.parseInt(
                time.substring(3, 5)
        );

        return hours * 60 + minutes;
    }

    private static Long parseTimestamp(
            String value
    ) {
        if (value == null
                || !TIMESTAMP_PATTERN.matcher(value).matches()) {
            return null;
        }

        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        "yyyy-MM-dd'T'HH:mm:ssXXX",
                        Locale.US
                );

        formatter.setTimeZone(
                VIETNAM_TIME_ZONE
        );

        formatter.setLenient(false);

        ParsePosition position =
                new ParsePosition(0);

        Date parsedDate =
                formatter.parse(
                        value,
                        position
                );

        if (parsedDate == null
                || position.getIndex() != value.length()) {
            return null;
        }

        return parsedDate.getTime();
    }

    private static String formatVietnamTimestamp(
            long timestamp,
            String pattern
    ) {
        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        pattern,
                        Locale.US
                );

        formatter.setTimeZone(
                VIETNAM_TIME_ZONE
        );

        return formatter.format(
                new Date(timestamp)
        );
    }
}