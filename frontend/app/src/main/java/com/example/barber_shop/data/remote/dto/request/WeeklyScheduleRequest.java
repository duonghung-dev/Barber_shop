package com.example.barber_shop.data.remote.dto.request;

import com.example.barber_shop.data.remote.dto.response.WeeklyScheduleResponse;
import com.example.barber_shop.data.remote.dto.response.WorkingDayResponse;
import com.example.barber_shop.data.remote.dto.response.WorkingShiftResponse;
import com.google.gson.annotations.SerializedName;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public class WeeklyScheduleRequest {

    public static final int MAX_WORKING_DAYS = 7;

    @SerializedName("workingDays")
    private final List<WorkingDayRequest> workingDays;

    public WeeklyScheduleRequest(
            List<WorkingDayRequest> workingDays
    ) {
        if (workingDays == null) {

            this.workingDays = null;

        } else {

            List<WorkingDayRequest> sortedDays =
                    new ArrayList<>(workingDays);

            sortedDays.sort(
                    Comparator.nullsLast(
                            Comparator.comparingInt(
                                    WorkingDayRequest::getDayOfWeek
                            )
                    )
            );

            this.workingDays =
                    Collections.unmodifiableList(
                            sortedDays
                    );
        }
    }

    public static WeeklyScheduleRequest fromResponse(
            WeeklyScheduleResponse response
    ) {
        if (response == null || !response.isValid()) {

            throw new IllegalArgumentException(
                    "Dữ liệu lịch làm việc từ Backend không hợp lệ."
            );
        }

        List<WorkingDayRequest> workingDays =
                new ArrayList<>();

        for (WorkingDayResponse dayResponse
                : response.getSortedWorkingDays()) {

            List<WorkingShiftRequest> shifts =
                    new ArrayList<>();

            for (WorkingShiftResponse shiftResponse
                    : dayResponse.getSortedShifts()) {

                shifts.add(
                        new WorkingShiftRequest(
                                shiftResponse.getStartTime(),
                                shiftResponse.getEndTime()
                        )
                );
            }

            workingDays.add(
                    new WorkingDayRequest(
                            dayResponse.getDayOfWeek(),
                            shifts
                    )
            );
        }

        WeeklyScheduleRequest request =
                new WeeklyScheduleRequest(
                        workingDays
                );

        if (!request.isValid()) {

            throw new IllegalArgumentException(
                    "Không thể chuyển đổi cấu hình lịch làm việc."
            );
        }

        return request;
    }

    public List<WorkingDayRequest> getWorkingDays() {
        if (workingDays == null) {
            return Collections.emptyList();
        }

        return workingDays;
    }

    public boolean hasWorkingDays() {
        return workingDays != null
                && !workingDays.isEmpty();
    }

    public boolean isEmptySchedule() {
        return workingDays != null
                && workingDays.isEmpty();
    }

    public boolean hasValidWorkingDays() {
        if (workingDays == null
                || workingDays.size() > MAX_WORKING_DAYS) {
            return false;
        }

        for (WorkingDayRequest day : workingDays) {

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

        for (WorkingDayRequest day : workingDays) {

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
        return hasValidWorkingDays()
                && !hasDuplicateWorkingDays();
    }

    public List<WorkingDayRequest> getSortedWorkingDays() {
        if (!isValid()) {
            return Collections.emptyList();
        }

        return workingDays;
    }

    public WorkingDayRequest getWorkingDay(
            int dayOfWeek
    ) {
        if (!isValid()
                || dayOfWeek < WorkingDayRequest.MONDAY
                || dayOfWeek > WorkingDayRequest.SUNDAY) {
            return null;
        }

        for (WorkingDayRequest day : workingDays) {

            if (day.getDayOfWeek() == dayOfWeek) {
                return day;
            }
        }

        return null;
    }

    public boolean isWorkingDay(
            int dayOfWeek
    ) {
        return getWorkingDay(dayOfWeek) != null;
    }

    public boolean isDayOff(
            int dayOfWeek
    ) {
        if (!isValid()
                || dayOfWeek < WorkingDayRequest.MONDAY
                || dayOfWeek > WorkingDayRequest.SUNDAY) {
            return false;
        }

        return !isWorkingDay(dayOfWeek);
    }

    public List<WorkingShiftRequest> getShiftsForDay(
            int dayOfWeek
    ) {
        WorkingDayRequest day =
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

        return MAX_WORKING_DAYS
                - workingDays.size();
    }

    public int getTotalShiftCount() {
        if (!isValid()) {
            return -1;
        }

        int totalShifts = 0;

        for (WorkingDayRequest day : workingDays) {

            totalShifts += day.getShiftCount();
        }

        return totalShifts;
    }

    public int getTotalDurationMinutes() {
        if (!isValid()) {
            return -1;
        }

        int totalMinutes = 0;

        for (WorkingDayRequest day : workingDays) {

            totalMinutes +=
                    day.getTotalDurationMinutes();
        }

        return totalMinutes;
    }

    public int getDurationMinutesForDay(
            int dayOfWeek
    ) {
        if (!isValid()
                || dayOfWeek < WorkingDayRequest.MONDAY
                || dayOfWeek > WorkingDayRequest.SUNDAY) {
            return -1;
        }

        WorkingDayRequest day =
                getWorkingDay(dayOfWeek);

        if (day == null) {
            return 0;
        }

        return day.getTotalDurationMinutes();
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

        WeeklyScheduleRequest other =
                (WeeklyScheduleRequest) object;

        return Objects.equals(
                workingDays,
                other.workingDays
        );
    }

    @Override
    public int hashCode() {
        return Objects.hash(
                workingDays
        );
    }
}