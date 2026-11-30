
package com.example.barber_shop.data.model;

import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public final class BarberTimeOff {

    public static final String TYPE_FULL_DAY = "FULL_DAY";
    public static final String TYPE_HOURLY = "HOURLY";

    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_APPROVED = "APPROVED";
    public static final String STATUS_REJECTED = "REJECTED";
    public static final String STATUS_CANCELLED = "CANCELLED";

    public static final int MAX_REASON_LENGTH = 200;
    public static final int MAX_NOTE_LENGTH = 500;

    private final String requestId;
    private final String barberId;
    private final String type;
    private final String startDate;
    private final String endDate;
    private final String startTime;
    private final String endTime;
    private final String reason;
    private final String note;
    private final String status;
    private final long createdAtMillis;

    public BarberTimeOff(
            String requestId,
            String barberId,
            String type,
            String startDate,
            String endDate,
            String startTime,
            String endTime,
            String reason,
            String note,
            String status,
            long createdAtMillis
    ) {
        this.requestId = requireText(requestId, "Mã yêu cầu nghỉ");
        this.barberId = requireText(barberId, "Mã Barber");

        if (!isValidType(type)) {
            throw new IllegalArgumentException(
                    "Hình thức nghỉ không hợp lệ."
            );
        }

        this.type = type;

        String normalizedStartDate = requireText(
                startDate,
                "Ngày bắt đầu"
        );

        if (!isValidDate(normalizedStartDate)) {
            throw new IllegalArgumentException(
                    "Ngày bắt đầu không hợp lệ."
            );
        }

        this.startDate = normalizedStartDate;

        String normalizedEndDate = optionalText(endDate);
        String normalizedStartTime = optionalText(startTime);
        String normalizedEndTime = optionalText(endTime);

        if (TYPE_FULL_DAY.equals(type)) {
            if (!isValidDate(normalizedEndDate)
                    || normalizedEndDate.compareTo(normalizedStartDate) < 0) {
                throw new IllegalArgumentException(
                        "Ngày kết thúc phải hợp lệ và không trước ngày bắt đầu."
                );
            }

            if (!normalizedStartTime.isEmpty()
                    || !normalizedEndTime.isEmpty()) {
                throw new IllegalArgumentException(
                        "Yêu cầu nghỉ cả ngày không được có khung giờ."
                );
            }

            this.endDate = normalizedEndDate;
            this.startTime = "";
            this.endTime = "";
        } else {
            if (!normalizedEndDate.isEmpty()
                    && !normalizedEndDate.equals(normalizedStartDate)) {
                throw new IllegalArgumentException(
                        "Nghỉ theo giờ chỉ được đăng ký trong một ngày."
                );
            }

            if (!isValidTime(normalizedStartTime)
                    || !isValidTime(normalizedEndTime)
                    || normalizedStartTime.compareTo(normalizedEndTime) >= 0) {
                throw new IllegalArgumentException(
                        "Giờ kết thúc phải sau giờ bắt đầu trong cùng ngày."
                );
            }

            this.endDate = normalizedStartDate;
            this.startTime = normalizedStartTime;
            this.endTime = normalizedEndTime;
        }

        String normalizedReason = requireText(
                reason,
                "Lý do nghỉ"
        );

        if (normalizedReason.length() > MAX_REASON_LENGTH) {
            throw new IllegalArgumentException(
                    "Lý do nghỉ không được vượt quá 200 ký tự."
            );
        }

        this.reason = normalizedReason;

        String normalizedNote = optionalText(note);

        if (normalizedNote.length() > MAX_NOTE_LENGTH) {
            throw new IllegalArgumentException(
                    "Ghi chú không được vượt quá 500 ký tự."
            );
        }

        this.note = normalizedNote;

        if (!isValidStatus(status)) {
            throw new IllegalArgumentException(
                    "Trạng thái yêu cầu nghỉ không hợp lệ."
            );
        }

        this.status = status;

        if (createdAtMillis <= 0) {
            throw new IllegalArgumentException(
                    "Thời điểm tạo yêu cầu nghỉ không hợp lệ."
            );
        }

        this.createdAtMillis = createdAtMillis;
    }

    public static boolean isValidType(String type) {
        return TYPE_FULL_DAY.equals(type)
                || TYPE_HOURLY.equals(type);
    }

    public static boolean isValidStatus(String status) {
        return STATUS_PENDING.equals(status)
                || STATUS_APPROVED.equals(status)
                || STATUS_REJECTED.equals(status)
                || STATUS_CANCELLED.equals(status);
    }

    public static boolean isValidDate(String value) {
        if (value == null
                || !value.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) {
            return false;
        }

        SimpleDateFormat format = new SimpleDateFormat(
                "yyyy-MM-dd",
                Locale.US
        );

        format.setLenient(false);

        ParsePosition position = new ParsePosition(0);
        Date parsed = format.parse(value, position);

        return parsed != null
                && position.getIndex() == value.length()
                && value.equals(format.format(parsed));
    }

    public static boolean isValidTime(String value) {
        return value != null
                && value.matches(
                "([01][0-9]|2[0-3]):[0-5][0-9]"
        );
    }

    public BarberTimeOff withStatus(String newStatus) {
        if (!isValidStatus(newStatus)) {
            throw new IllegalArgumentException(
                    "Trạng thái yêu cầu nghỉ không hợp lệ."
            );
        }

        if (status.equals(newStatus)) {
            return this;
        }

        if (!STATUS_PENDING.equals(status)
                || STATUS_PENDING.equals(newStatus)) {
            throw new IllegalStateException(
                    "Không thể chuyển trạng thái yêu cầu nghỉ."
            );
        }

        return new BarberTimeOff(
                requestId,
                barberId,
                type,
                startDate,
                endDate,
                startTime,
                endTime,
                reason,
                note,
                newStatus,
                createdAtMillis
        );
    }

    public String getRequestId() {
        return requestId;
    }

    public String getBarberId() {
        return barberId;
    }

    public String getType() {
        return type;
    }

    public String getStartDate() {
        return startDate;
    }

    public String getEndDate() {
        return endDate;
    }

    public String getStartTime() {
        return startTime;
    }

    public String getEndTime() {
        return endTime;
    }

    public String getReason() {
        return reason;
    }

    public String getNote() {
        return note;
    }

    public String getStatus() {
        return status;
    }

    public long getCreatedAtMillis() {
        return createdAtMillis;
    }

    public boolean isFullDay() {
        return TYPE_FULL_DAY.equals(type);
    }

    public boolean isHourly() {
        return TYPE_HOURLY.equals(type);
    }

    public boolean isPending() {
        return STATUS_PENDING.equals(status);
    }

    public boolean isApproved() {
        return STATUS_APPROVED.equals(status);
    }

    public String getTypeDisplayName() {
        return isFullDay()
                ? "Nghỉ cả ngày"
                : "Nghỉ theo giờ";
    }

    public String getStatusDisplayName() {
        switch (status) {
            case STATUS_PENDING:
                return "Chờ duyệt";

            case STATUS_APPROVED:
                return "Đã duyệt";

            case STATUS_REJECTED:
                return "Từ chối";

            case STATUS_CANCELLED:
                return "Đã hủy";

            default:
                throw new IllegalStateException(
                        "Trạng thái yêu cầu nghỉ không hợp lệ."
                );
        }
    }

    private static String requireText(
            String value,
            String fieldName
    ) {
        String normalized = optionalText(value);

        if (normalized.isEmpty()) {
            throw new IllegalArgumentException(
                    fieldName + " không được để trống."
            );
        }

        return normalized;
    }

    private static String optionalText(String value) {
        return value == null ? "" : value.trim();
    }
}
