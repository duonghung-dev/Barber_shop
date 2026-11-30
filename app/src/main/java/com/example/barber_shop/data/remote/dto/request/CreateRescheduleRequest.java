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

public class CreateRescheduleRequest {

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

    @SerializedName("proposedStartAt")
    private final String proposedStartAt;

    @SerializedName("reason")
    private final String reason;

    public CreateRescheduleRequest(
            String proposedStartAt,
            String reason
    ) {
        this.proposedStartAt =
                proposedStartAt == null
                        ? null
                        : proposedStartAt.trim();

        this.reason =
                normalizeReason(reason);
    }

    public static CreateRescheduleRequest fromTimestamp(
            long proposedStartTimestamp,
            String reason
    ) {
        return new CreateRescheduleRequest(
                formatIsoTimestamp(
                        proposedStartTimestamp
                ),
                reason
        );
    }

    public String getProposedStartAt() {
        return proposedStartAt;
    }

    public String getReason() {
        return reason;
    }

    public Long getProposedStartTimestamp() {
        return parseIsoTimestamp(
                proposedStartAt
        );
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

    public boolean hasValidProposedStartAt() {
        return getProposedStartTimestamp() != null;
    }

    public boolean isFutureProposedTime(
            long currentTimestamp
    ) {
        Long proposedTimestamp =
                getProposedStartTimestamp();

        return proposedTimestamp != null
                && proposedTimestamp > currentTimestamp;
    }

    public boolean isValid() {
        return hasValidProposedStartAt()
                && hasValidReason();
    }

    public boolean isValidForCreation(
            long currentTimestamp
    ) {
        return isValid()
                && isFutureProposedTime(
                currentTimestamp
        );
    }

    public boolean isValidForCreation() {
        return isValidForCreation(
                System.currentTimeMillis()
        );
    }

    public static String normalizeReason(
            String value
    ) {
        if (value == null) {
            return null;
        }

        int start = 0;

        int end = value.length();

        while (start < end
                && isTrimCharacter(
                value.charAt(start)
        )) {
            start++;
        }

        while (end > start
                && isTrimCharacter(
                value.charAt(end - 1)
        )) {
            end--;
        }

        String normalized =
                value.substring(start, end);

        return normalized.isEmpty()
                ? null
                : normalized;
    }

    private static boolean isTrimCharacter(
            char character
    ) {
        return character == '\t'
                || character == '\n'
                || character == '\u000B'
                || character == '\f'
                || character == '\r'
                || character == ' '
                || character == '\u00A0'
                || character == '\u1680'
                || (character >= '\u2000'
                && character <= '\u200A')
                || character == '\u2028'
                || character == '\u2029'
                || character == '\u202F'
                || character == '\u205F'
                || character == '\u3000'
                || character == '\uFEFF';
    }

    public static Long parseIsoTimestamp(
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

        String date =
                matcher.group(1);

        String hour =
                matcher.group(2);

        String minute =
                matcher.group(3);

        String second =
                matcher.group(4);

        String fraction =
                matcher.group(5);

        String timezone =
                matcher.group(6);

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
                date
                        + "T"
                        + hour
                        + ":"
                        + minute
                        + ":"
                        + second
                        + "."
                        + fraction
                        + timezone;

        SimpleDateFormat formatter =
                createIsoFormatter();

        ParsePosition position =
                new ParsePosition(0);

        Date parsed =
                formatter.parse(
                        normalized,
                        position
                );

        if (parsed == null
                || position.getErrorIndex() >= 0
                || position.getIndex()
                != normalized.length()) {
            return null;
        }

        return parsed.getTime();
    }

    public static String formatIsoTimestamp(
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

        formatter.setTimeZone(
                UTC_TIME_ZONE
        );

        formatter.setLenient(false);

        return formatter;
    }
}