package com.example.barber_shop.data.remote.dto.request;

import com.google.gson.annotations.SerializedName;

import java.util.Objects;
import java.util.regex.Pattern;

public class WorkingShiftRequest {

    private static final Pattern TIME_PATTERN =
            Pattern.compile("^([01]\\d|2[0-3]):[0-5]\\d$");

    @SerializedName("startTime")
    private final String startTime;

    @SerializedName("endTime")
    private final String endTime;

    public WorkingShiftRequest(
            String startTime,
            String endTime
    ) {
        this.startTime = startTime;
        this.endTime = endTime;
    }

    public String getStartTime() {
        return startTime;
    }

    public String getEndTime() {
        return endTime;
    }

    public int getStartMinutes() {
        return convertTimeToMinutes(startTime);
    }

    public int getEndMinutes() {
        return convertTimeToMinutes(endTime);
    }

    public boolean isValid() {
        int startMinutes = getStartMinutes();
        int endMinutes = getEndMinutes();

        return startMinutes >= 0
                && endMinutes >= 0
                && startMinutes < endMinutes;
    }

    public int getDurationMinutes() {
        if (!isValid()) {
            return -1;
        }

        return getEndMinutes() - getStartMinutes();
    }

    public boolean overlaps(
            WorkingShiftRequest other
    ) {
        if (other == null
                || !isValid()
                || !other.isValid()) {
            return false;
        }

        return getStartMinutes()
                < other.getEndMinutes()
                && getEndMinutes()
                > other.getStartMinutes();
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

    @Override
    public boolean equals(Object object) {
        if (this == object) {
            return true;
        }

        if (object == null
                || getClass() != object.getClass()) {
            return false;
        }

        WorkingShiftRequest other =
                (WorkingShiftRequest) object;

        return Objects.equals(
                startTime,
                other.startTime
        ) && Objects.equals(
                endTime,
                other.endTime
        );
    }

    @Override
    public int hashCode() {
        return Objects.hash(
                startTime,
                endTime
        );
    }
}