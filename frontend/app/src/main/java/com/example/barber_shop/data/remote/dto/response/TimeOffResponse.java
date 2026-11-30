package com.example.barber_shop.data.remote.dto.response;

import com.google.gson.annotations.SerializedName;

import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import java.util.regex.Pattern;

public class TimeOffResponse {

    private static final TimeZone VIETNAM_TIME_ZONE =
            TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    private static final Pattern UUID_PATTERN =
            Pattern.compile(
                    "^[0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}$"
            );

    @SerializedName("id")
    private String id;

    @SerializedName("barberId")
    private String barberId;

    @SerializedName("startAt")
    private String startAt;

    @SerializedName("endAt")
    private String endAt;

    @SerializedName("reason")
    private String reason;

    @SerializedName("createdAt")
    private String createdAt;

    @SerializedName("updatedAt")
    private String updatedAt;

    public String getId() {
        return id;
    }

    public String getBarberId() {
        return barberId;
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

    public String getCreatedAt() {
        return createdAt;
    }

    public String getUpdatedAt() {
        return updatedAt;
    }

    public boolean hasReason() {
        return reason != null
                && !reason.trim().isEmpty();
    }

    public Long getStartTimestamp() {
        return parseIsoTimestamp(startAt);
    }

    public Long getEndTimestamp() {
        return parseIsoTimestamp(endAt);
    }

    public boolean hasValidTimeRange() {
        Long startTimestamp = getStartTimestamp();
        Long endTimestamp = getEndTimestamp();

        return startTimestamp != null
                && endTimestamp != null
                && startTimestamp < endTimestamp;
    }

    public boolean isValid() {
        return isValidUuid(id)
                && isValidUuid(barberId)
                && hasValidTimeRange();
    }

    public long getDurationMillis() {
        Long startTimestamp = getStartTimestamp();
        Long endTimestamp = getEndTimestamp();

        if (startTimestamp == null
                || endTimestamp == null
                || startTimestamp >= endTimestamp) {
            return -1;
        }

        return endTimestamp - startTimestamp;
    }

    public long getDurationMinutes() {
        long durationMillis = getDurationMillis();

        if (durationMillis < 0) {
            return -1;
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

        Long startTimestamp = getStartTimestamp();
        Long endTimestamp = getEndTimestamp();

        if (startTimestamp == null
                || endTimestamp == null
                || startTimestamp >= endTimestamp) {
            return false;
        }

        return startTimestamp < rangeEndTimestamp
                && endTimestamp > rangeStartTimestamp;
    }

    public boolean overlapsDay(
            long selectedDateTimestamp
    ) {
        Calendar calendar = Calendar.getInstance(
                VIETNAM_TIME_ZONE
        );

        calendar.setTimeInMillis(
                selectedDateTimestamp
        );

        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);

        long dayStartTimestamp =
                calendar.getTimeInMillis();

        calendar.add(Calendar.DAY_OF_MONTH, 1);

        long dayEndTimestamp =
                calendar.getTimeInMillis();

        return overlapsRange(
                dayStartTimestamp,
                dayEndTimestamp
        );
    }

    public boolean isUpcoming(long currentTimestamp) {
        Long startTimestamp = getStartTimestamp();
        Long endTimestamp = getEndTimestamp();

        return startTimestamp != null
                && endTimestamp != null
                && startTimestamp < endTimestamp
                && currentTimestamp < startTimestamp;
    }

    public boolean isOngoing(long currentTimestamp) {
        Long startTimestamp = getStartTimestamp();
        Long endTimestamp = getEndTimestamp();

        return startTimestamp != null
                && endTimestamp != null
                && startTimestamp < endTimestamp
                && currentTimestamp >= startTimestamp
                && currentTimestamp < endTimestamp;
    }

    public boolean isPast(long currentTimestamp) {
        Long startTimestamp = getStartTimestamp();
        Long endTimestamp = getEndTimestamp();

        return startTimestamp != null
                && endTimestamp != null
                && startTimestamp < endTimestamp
                && currentTimestamp >= endTimestamp;
    }

    private static boolean isValidUuid(String value) {
        return value != null
                && UUID_PATTERN.matcher(value).matches();
    }

    private static Long parseIsoTimestamp(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }

        String normalizedValue = value.trim();

        String[] patterns = {
                "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
                "yyyy-MM-dd'T'HH:mm:ssXXX"
        };

        for (String pattern : patterns) {
            SimpleDateFormat formatter =
                    new SimpleDateFormat(
                            pattern,
                            Locale.US
                    );

            formatter.setTimeZone(
                    TimeZone.getTimeZone("UTC")
            );

            formatter.setLenient(false);

            ParsePosition position =
                    new ParsePosition(0);

            Date parsedDate = formatter.parse(
                    normalizedValue,
                    position
            );

            if (parsedDate != null
                    && position.getIndex()
                    == normalizedValue.length()) {

                return parsedDate.getTime();
            }
        }

        return null;
    }
}