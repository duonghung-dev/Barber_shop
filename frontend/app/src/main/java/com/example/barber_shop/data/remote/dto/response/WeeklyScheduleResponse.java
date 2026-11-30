package com.example.barber_shop.data.remote.dto.response;

import com.google.gson.annotations.SerializedName;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

public class WeeklyScheduleResponse {

    public static final int MAX_WORKING_DAYS = 7;

    private static final Pattern UUID_PATTERN = Pattern.compile(
            "^[0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}$"
    );

    @SerializedName("barberId")
    private String barberId;

    @SerializedName("workingDays")
    private List<WorkingDayResponse> workingDays;

    @SerializedName("createdAt")
    private String createdAt;

    @SerializedName("updatedAt")
    private String updatedAt;

    public String getBarberId() {
        return barberId;
    }

    public List<WorkingDayResponse> getWorkingDays() {
        if (workingDays == null) {
            return Collections.emptyList();
        }

        return Collections.unmodifiableList(workingDays);
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public String getUpdatedAt() {
        return updatedAt;
    }

    public boolean hasConfiguredSchedule() {
        return createdAt != null
                && !createdAt.trim().isEmpty();
    }

    public boolean hasWorkingDays() {
        return workingDays != null
                && !workingDays.isEmpty();
    }

    public boolean isEmptySchedule() {
        return workingDays != null
                && workingDays.isEmpty();
    }

    public boolean isValidBarberId() {
        return barberId != null
                && UUID_PATTERN.matcher(barberId).matches();
    }

    public boolean hasValidWorkingDays() {
        if (workingDays == null
                || workingDays.size() > MAX_WORKING_DAYS) {
            return false;
        }

        for (WorkingDayResponse day : workingDays) {
            if (day == null || !day.isValid()) {
                return false;
            }
        }

        return true;
    }

    public boolean hasDuplicateWorkingDays() {
        if (workingDays == null) {
            return false;
        }

        Set<Integer> usedDays = new HashSet<>();

        for (WorkingDayResponse day : workingDays) {
            if (day == null) {
                continue;
            }

            if (!usedDays.add(day.getDayOfWeek())) {
                return true;
            }
        }

        return false;
    }

    public boolean isValid() {
        return isValidBarberId()
                && hasValidWorkingDays()
                && !hasDuplicateWorkingDays();
    }

    public List<WorkingDayResponse> getSortedWorkingDays() {
        if (!isValid()) {
            return Collections.emptyList();
        }

        List<WorkingDayResponse> sortedDays =
                new ArrayList<>(workingDays);

        sortedDays.sort(
                Comparator.comparingInt(
                        WorkingDayResponse::getDayOfWeek
                )
        );

        return Collections.unmodifiableList(sortedDays);
    }

    public WorkingDayResponse getWorkingDay(int dayOfWeek) {
        if (!isValid()
                || dayOfWeek < WorkingDayResponse.MONDAY
                || dayOfWeek > WorkingDayResponse.SUNDAY) {
            return null;
        }

        for (WorkingDayResponse day : workingDays) {
            if (day.getDayOfWeek() == dayOfWeek) {
                return day;
            }
        }

        return null;
    }

    public boolean isWorkingDay(int dayOfWeek) {
        return getWorkingDay(dayOfWeek) != null;
    }

    public boolean isDayOff(int dayOfWeek) {
        if (!isValid()
                || dayOfWeek < WorkingDayResponse.MONDAY
                || dayOfWeek > WorkingDayResponse.SUNDAY) {
            return false;
        }

        return !isWorkingDay(dayOfWeek);
    }

    public List<WorkingShiftResponse> getShiftsForDay(
            int dayOfWeek
    ) {
        WorkingDayResponse day =
                getWorkingDay(dayOfWeek);

        if (day == null) {
            return Collections.emptyList();
        }

        return day.getSortedShifts();
    }

    public int getWorkingDayCount() {
        if (!isValid()) {
            return -1;
        }

        return workingDays.size();
    }

    public int getDayOffCount() {
        if (!isValid()) {
            return -1;
        }

        return MAX_WORKING_DAYS - workingDays.size();
    }

    public int getTotalShiftCount() {
        if (!isValid()) {
            return -1;
        }

        int totalShifts = 0;

        for (WorkingDayResponse day : workingDays) {
            totalShifts += day.getShiftCount();
        }

        return totalShifts;
    }

    public int getTotalDurationMinutes() {
        if (!isValid()) {
            return -1;
        }

        int totalMinutes = 0;

        for (WorkingDayResponse day : workingDays) {
            totalMinutes += day.getTotalDurationMinutes();
        }

        return totalMinutes;
    }

    public int getDurationMinutesForDay(int dayOfWeek) {
        if (!isValid()
                || dayOfWeek < WorkingDayResponse.MONDAY
                || dayOfWeek > WorkingDayResponse.SUNDAY) {
            return -1;
        }

        WorkingDayResponse day =
                getWorkingDay(dayOfWeek);

        if (day == null) {
            return 0;
        }

        return day.getTotalDurationMinutes();
    }
}