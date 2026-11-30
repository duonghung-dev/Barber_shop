package com.example.barber_shop.data.remote.dto.response;

import com.google.gson.annotations.SerializedName;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class WorkingDayResponse {

    public static final int MONDAY = 1;
    public static final int TUESDAY = 2;
    public static final int WEDNESDAY = 3;
    public static final int THURSDAY = 4;
    public static final int FRIDAY = 5;
    public static final int SATURDAY = 6;
    public static final int SUNDAY = 7;

    public static final int MAX_SHIFTS_PER_DAY = 8;

    @SerializedName("dayOfWeek")
    private int dayOfWeek;

    @SerializedName("shifts")
    private List<WorkingShiftResponse> shifts;

    public int getDayOfWeek() {
        return dayOfWeek;
    }

    public List<WorkingShiftResponse> getShifts() {
        if (shifts == null) {
            return Collections.emptyList();
        }

        return Collections.unmodifiableList(shifts);
    }

    public int getShiftCount() {
        return shifts == null ? 0 : shifts.size();
    }

    public boolean isValidDayOfWeek() {
        return dayOfWeek >= MONDAY
                && dayOfWeek <= SUNDAY;
    }

    public boolean hasValidShifts() {
        if (shifts == null
                || shifts.isEmpty()
                || shifts.size() > MAX_SHIFTS_PER_DAY) {
            return false;
        }

        for (WorkingShiftResponse shift : shifts) {
            if (shift == null || !shift.isValid()) {
                return false;
            }
        }

        return true;
    }

    public List<WorkingShiftResponse> getSortedShifts() {
        if (!hasValidShifts()) {
            return Collections.emptyList();
        }

        List<WorkingShiftResponse> sortedShifts =
                new ArrayList<>(shifts);

        sortedShifts.sort(
                Comparator.comparingInt(
                        WorkingShiftResponse::getStartMinutes
                )
        );

        return Collections.unmodifiableList(sortedShifts);
    }

    public boolean hasOverlappingShifts() {
        if (!hasValidShifts()) {
            return false;
        }

        List<WorkingShiftResponse> sortedShifts =
                getSortedShifts();

        for (int i = 1; i < sortedShifts.size(); i++) {

            WorkingShiftResponse previousShift =
                    sortedShifts.get(i - 1);

            WorkingShiftResponse currentShift =
                    sortedShifts.get(i);

            if (currentShift.getStartMinutes()
                    < previousShift.getEndMinutes()) {
                return true;
            }
        }

        return false;
    }

    public boolean isValid() {
        return isValidDayOfWeek()
                && hasValidShifts()
                && !hasOverlappingShifts();
    }

    public int getTotalDurationMinutes() {
        if (!isValid()) {
            return -1;
        }

        int totalMinutes = 0;

        for (WorkingShiftResponse shift : shifts) {
            totalMinutes += shift.getDurationMinutes();
        }

        return totalMinutes;
    }
}