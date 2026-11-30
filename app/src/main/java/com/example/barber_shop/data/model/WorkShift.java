
package com.example.barber_shop.data.model;

import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public final class WorkShift {

    public static final String STATUS_SCHEDULED = "SCHEDULED";
    public static final String STATUS_CANCELLED = "CANCELLED";

    private final String shiftId;
    private final String barberId;
    private final String branchId;
    private final String workDate;
    private final String startTime;
    private final String endTime;
    private final String status;
    private final long createdAtMillis;

    public WorkShift(
            String shiftId,
            String barberId,
            String branchId,
            String workDate,
            String startTime,
            String endTime
    ) {
        this(
                shiftId,
                barberId,
                branchId,
                workDate,
                startTime,
                endTime,
                STATUS_SCHEDULED,
                System.currentTimeMillis()
        );
    }

    public WorkShift(
            String shiftId,
            String barberId,
            String branchId,
            String workDate,
            String startTime,
            String endTime,
            String status
    ) {
        this(
                shiftId,
                barberId,
                branchId,
                workDate,
                startTime,
                endTime,
                status,
                System.currentTimeMillis()
        );
    }

    public WorkShift(
            String shiftId,
            String barberId,
            String branchId,
            String workDate,
            String startTime,
            String endTime,
            String status,
            long createdAtMillis
    ) {
        String validatedShiftId = requireText(shiftId, "Mã ca làm");
        String validatedBarberId = requireText(barberId, "Mã Barber");
        String validatedBranchId = requireText(branchId, "Mã chi nhánh");
        String validatedWorkDate = requireText(workDate, "Ngày làm việc");
        String validatedStartTime = requireText(startTime, "Giờ bắt đầu");
        String validatedEndTime = requireText(endTime, "Giờ kết thúc");
        String validatedStatus = normalizeStatus(status);

        if (!isValidDate(validatedWorkDate)) {
            throw new IllegalArgumentException(
                    "Ngày làm việc phải đúng định dạng yyyy-MM-dd và tồn tại."
            );
        }

        int startMinutes = timeToMinutes(validatedStartTime);
        int endMinutes = timeToMinutes(validatedEndTime);

        if (startMinutes < 0 || endMinutes < 0 || startMinutes >= endMinutes) {
            throw new IllegalArgumentException(
                    "Giờ kết thúc phải sau giờ bắt đầu trong cùng một ngày."
            );
        }

        if (createdAtMillis <= 0) {
            throw new IllegalArgumentException(
                    "Thời điểm tạo ca làm không hợp lệ."
            );
        }

        this.shiftId = validatedShiftId;
        this.barberId = validatedBarberId;
        this.branchId = validatedBranchId;
        this.workDate = validatedWorkDate;
        this.startTime = validatedStartTime;
        this.endTime = validatedEndTime;
        this.status = validatedStatus;
        this.createdAtMillis = createdAtMillis;
    }

    private static String requireText(String value, String fieldName) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(fieldName + " không được để trống.");
        }
        return value.trim();
    }

    private static String normalizeStatus(String value) {
        if (value != null) {
            String normalized = value.trim().toUpperCase(Locale.ROOT);
            if (isValidStatus(normalized)) {
                return normalized;
            }
        }
        throw new IllegalArgumentException("Trạng thái ca làm không hợp lệ.");
    }

    public static boolean isValidStatus(String value) {
        return STATUS_SCHEDULED.equals(value)
                || STATUS_CANCELLED.equals(value);
    }

    public static boolean isValidDate(String value) {
        if (value == null || !value.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) {
            return false;
        }

        SimpleDateFormat formatter = new SimpleDateFormat(
                "yyyy-MM-dd",
                Locale.US
        );
        formatter.setLenient(false);

        ParsePosition position = new ParsePosition(0);
        Date parsed = formatter.parse(value, position);

        return parsed != null
                && position.getIndex() == value.length()
                && value.equals(formatter.format(parsed));
    }

    public static int timeToMinutes(String value) {
        if (value == null
                || !value.matches("([01][0-9]|2[0-3]):[0-5][0-9]")) {
            return -1;
        }

        int hours = Integer.parseInt(value.substring(0, 2));
        int minutes = Integer.parseInt(value.substring(3, 5));
        return hours * 60 + minutes;
    }

    public boolean overlaps(WorkShift other) {
        if (other == null
                || !barberId.equalsIgnoreCase(other.barberId)
                || !workDate.equals(other.workDate)) {
            return false;
        }

        return getStartMinutes() < other.getEndMinutes()
                && other.getStartMinutes() < getEndMinutes();
    }

    public WorkShift withStatus(String newStatus) {
        String validatedStatus = normalizeStatus(newStatus);
        if (status.equals(validatedStatus)) {
            return this;
        }

        return new WorkShift(
                shiftId,
                barberId,
                branchId,
                workDate,
                startTime,
                endTime,
                validatedStatus,
                createdAtMillis
        );
    }

    public WorkShift withSchedule(
            String newBranchId,
            String newWorkDate,
            String newStartTime,
            String newEndTime
    ) {
        return new WorkShift(
                shiftId,
                barberId,
                newBranchId,
                newWorkDate,
                newStartTime,
                newEndTime,
                status,
                createdAtMillis
        );
    }

    public String getShiftId() {
        return shiftId;
    }

    public String getBarberId() {
        return barberId;
    }

    public String getBranchId() {
        return branchId;
    }

    public String getWorkDate() {
        return workDate;
    }

    public String getStartTime() {
        return startTime;
    }

    public String getEndTime() {
        return endTime;
    }

    public String getStatus() {
        return status;
    }

    public long getCreatedAtMillis() {
        return createdAtMillis;
    }

    public int getStartMinutes() {
        return timeToMinutes(startTime);
    }

    public int getEndMinutes() {
        return timeToMinutes(endTime);
    }

    public int getDurationMinutes() {
        return getEndMinutes() - getStartMinutes();
    }

    public boolean isScheduled() {
        return STATUS_SCHEDULED.equals(status);
    }

    public boolean isCancelled() {
        return STATUS_CANCELLED.equals(status);
    }

    public String getStatusDisplayName() {
        return isScheduled() ? "Đã phân ca" : "Đã hủy";
    }
}
