package com.example.barber_shop.data.remote.dto.response;

import com.google.gson.annotations.SerializedName;

import java.util.regex.Pattern;

public class WorkingShiftResponse {

    private static final Pattern TIME_PATTERN =
            Pattern.compile("^([01]\\d|2[0-3]):[0-5]\\d$");

    @SerializedName("startTime")
    private String startTime;

    @SerializedName("endTime")
    private String endTime;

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

    private static int convertTimeToMinutes(String time) {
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
}