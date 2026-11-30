package com.example.barber_shop.data.remote.dto.request;

import com.google.gson.annotations.SerializedName;

import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.GregorianCalendar;
import java.util.Locale;
import java.util.TimeZone;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class CreateTimeOffRequest {

    public static final int MAX_REASON_LENGTH = 500;

    private static final TimeZone UTC_TIME_ZONE =
            TimeZone.getTimeZone("UTC");

    private static final Pattern DATETIME_PATTERN =
            Pattern.compile(
                    "^([0-9]{4}-[0-9]{2}-[0-9]{2})"
                            + "T([01][0-9]|2[0-3]):([0-5][0-9])"
                            + "(?::([0-5][0-9])(?:\\.([0-9]{1,3}))?)?"
                            + "(Z|[+-](?:0[0-9]|1[0-4]):[0-5][0-9])$"
            );

    @SerializedName("startAt")
    private final String startAt;

    @SerializedName("endAt")
    private final String endAt;

    @SerializedName("reason")
    private final String reason;

    public CreateTimeOffRequest(
            String startAt,
            String endAt,
            String reason
    ) {
        this.startAt = normalizeTimestamp(startAt);
        this.endAt = normalizeTimestamp(endAt);
        this.reason = normalizeReason(reason);
    }

    public static CreateTimeOffRequest fromTimestamps(
            long startTimestamp,
            long endTimestamp,
            String reason
    ) {
        return new CreateTimeOffRequest(
                formatIsoTimestamp(startTimestamp),
                formatIsoTimestamp(endTimestamp),
                reason
        );
    }

    public String getStartAt() {
        return startAt;
    }

    public String getEndAt() {
        return endAt;
    }

    public String getReason() {
        return reason;
    }

    public Long getStartTimestamp() {
        return parseIsoTimestamp(startAt);
    }

    public Long getEndTimestamp() {
        return parseIsoTimestamp(endAt);
    }

    public boolean hasReason() {
        return reason != null
                && !reason.isEmpty();
    }

    public boolean hasValidReason() {
        return reason == null
                || (reason.length() <= MAX_REASON_LENGTH
                && reason.indexOf('\0') < 0);
    }

    public boolean hasValidTimeRange() {
        Long startTimestamp =
                getStartTimestamp();

        Long endTimestamp =
                getEndTimestamp();

        return startTimestamp != null
                && endTimestamp != null
                && startTimestamp < endTimestamp;
    }

    public boolean isFutureTimeOff(
            long currentTimestamp
    ) {
        Long startTimestamp =
                getStartTimestamp();

        return startTimestamp != null
                && startTimestamp > currentTimestamp;
    }

    public boolean isValid() {
        return hasValidTimeRange()
                && hasValidReason();
    }

    public boolean isValidForCreation(
            long currentTimestamp
    ) {
        return isValid()
                && isFutureTimeOff(currentTimestamp);
    }

    public boolean isValidForCreation() {
        return isValidForCreation(
                System.currentTimeMillis()
        );
    }

    public long getDurationMillis() {
        Long startTimestamp =
                getStartTimestamp();

        Long endTimestamp =
                getEndTimestamp();

        if (startTimestamp == null
                || endTimestamp == null
                || startTimestamp >= endTimestamp) {
            return -1L;
        }

        return endTimestamp - startTimestamp;
    }

    public long getDurationMinutes() {
        long durationMillis =
                getDurationMillis();

        if (durationMillis < 0) {
            return -1L;
        }

        return durationMillis / 60000L;
    }

    public boolean overlapsRange(
            long rangeStartTimestamp,
            long rangeEndTimestamp
    ) {
        if (rangeStartTimestamp >= rangeEndTimestamp) {
            return false;
        }

        Long startTimestamp =
                getStartTimestamp();

        Long endTimestamp =
                getEndTimestamp();

        if (startTimestamp == null
                || endTimestamp == null
                || startTimestamp >= endTimestamp) {
            return false;
        }

        return startTimestamp < rangeEndTimestamp
                && endTimestamp > rangeStartTimestamp;
    }

    private static String normalizeTimestamp(
            String value
    ) {
        if (value == null) {
            return null;
        }

        String normalized =
                value.trim();

        return normalized.isEmpty()
                ? null
                : normalized;
    }

    private static String normalizeReason(
            String value
    ) {
        if (value == null) {
            return null;
        }

        if (value.indexOf('\0') >= 0) {
            return value;
        }

        String normalized =
                value.trim();

        return normalized.isEmpty()
                ? null
                : normalized;
    }

    private static Long parseIsoTimestamp(
            String value
    ) {
        if (value == null) {
            return null;
        }

        Matcher matcher =
                DATETIME_PATTERN.matcher(value);

        if (!matcher.matches()) {
            return null;
        }

        String date = matcher.group(1);
        String hour = matcher.group(2);
        String minute = matcher.group(3);
        String second = matcher.group(4);
        String fraction = matcher.group(5);
        String timezone = matcher.group(6);

        if (date == null
                || hour == null
                || minute == null
                || timezone == null
                || date.startsWith("0000-")) {
            return null;
        }

        if (!"Z".equals(timezone)) {
            int offsetHours =
                    Integer.parseInt(
                            timezone.substring(1, 3)
                    );

            int offsetMinutes =
                    Integer.parseInt(
                            timezone.substring(4, 6)
                    );

            if (offsetHours > 14
                    || (offsetHours == 14
                    && offsetMinutes != 0)) {
                return null;
            }
        }

        if (second == null) {
            second = "00";
        }

        if (fraction == null) {
            fraction = "000";

        } else {
            fraction =
                    (fraction + "000")
                            .substring(0, 3);
        }

        String normalized =
                date + "T"
                        + hour + ":"
                        + minute + ":"
                        + second + "."
                        + fraction
                        + timezone;

        SimpleDateFormat formatter =
                createIsoFormatter();

        ParsePosition position =
                new ParsePosition(0);

        Date parsedDate =
                formatter.parse(
                        normalized,
                        position
                );

        if (parsedDate == null
                || position.getErrorIndex() >= 0
                || position.getIndex()
                != normalized.length()) {
            return null;
        }

        return parsedDate.getTime();
    }

    private static String formatIsoTimestamp(
            long timestamp
    ) {
        return createIsoFormatter().format(
                new Date(timestamp)
        );
    }

    private static SimpleDateFormat createIsoFormatter() {
        GregorianCalendar calendar =
                new GregorianCalendar(
                        UTC_TIME_ZONE,
                        Locale.US
                );

        calendar.setGregorianChange(
                new Date(Long.MIN_VALUE)
        );

        calendar.setLenient(false);

        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
                        Locale.US
                );

        formatter.setCalendar(calendar);

        formatter.setTimeZone(UTC_TIME_ZONE);

        formatter.setLenient(false);

        return formatter;
    }
}