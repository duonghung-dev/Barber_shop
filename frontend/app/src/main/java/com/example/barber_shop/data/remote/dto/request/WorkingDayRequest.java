package com.example.barber_shop.data.remote.dto.request;

import com.google.gson.annotations.SerializedName;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

public class WorkingDayRequest {

    public static final int MONDAY = 1;
    public static final int TUESDAY = 2;
    public static final int WEDNESDAY = 3;
    public static final int THURSDAY = 4;
    public static final int FRIDAY = 5;
    public static final int SATURDAY = 6;
    public static final int SUNDAY = 7;

    public static final int MAX_SHIFTS_PER_DAY = 8;

    @SerializedName("dayOfWeek")
    private final int dayOfWeek;

    @SerializedName("shifts")
    private final List<WorkingShiftRequest> shifts;

    public WorkingDayRequest(
            int dayOfWeek,
            List<WorkingShiftRequest> shifts
    ) {
        this.dayOfWeek = dayOfWeek;

        if (shifts == null) {

            this.shifts = null;

        } else {

            List<WorkingShiftRequest> sortedShifts =
                    new ArrayList<>(shifts);

            sortedShifts.sort(
                    Comparator.nullsLast(
                            Comparator.comparingInt(
                                    WorkingShiftRequest::getStartMinutes
                            ).thenComparingInt(
                                    WorkingShiftRequest::getEndMinutes
                            )
                    )
            );

            this.shifts =
                    Collections.unmodifiableList(
                            sortedShifts
                    );
        }
    }

    public int getDayOfWeek() {
        return dayOfWeek;
    }

    public List<WorkingShiftRequest> getShifts() {
        if (shifts == null) {
            return Collections.emptyList();
        }

        return shifts;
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

        for (WorkingShiftRequest shift : shifts) {

            if (shift == null || !shift.isValid()) {
                return false;
            }
        }

        return true;
    }

    public List<WorkingShiftRequest> getSortedShifts() {
        if (!hasValidShifts()) {
            return Collections.emptyList();
        }

        return shifts;
    }

    public boolean hasOverlappingShifts() {
        if (!hasValidShifts()) {
            return false;
        }

        for (int i = 1; i < shifts.size(); i++) {

            WorkingShiftRequest previousShift =
                    shifts.get(i - 1);

            WorkingShiftRequest currentShift =
                    shifts.get(i);

            if (previousShift.overlaps(currentShift)) {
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

        for (WorkingShiftRequest shift : shifts) {

            totalMinutes +=
                    shift.getDurationMinutes();
        }

        return totalMinutes;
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

        WorkingDayRequest other =
                (WorkingDayRequest) object;

        return dayOfWeek == other.dayOfWeek
                && Objects.equals(
                shifts,
                other.shifts
        );
    }

    @Override
    public int hashCode() {
        return Objects.hash(
                dayOfWeek,
                shifts
        );
    }
}