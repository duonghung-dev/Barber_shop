
package com.example.barber_shop.data.model;

import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public final class BarberRescheduleRequest {

    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_ACCEPTED = "ACCEPTED";
    public static final String STATUS_REJECTED = "REJECTED";
    public static final String STATUS_CANCELLED = "CANCELLED";

    public static final int MAX_REASON_LENGTH = 200;
    public static final int MAX_NOTE_LENGTH = 500;

    private final String requestId;
    private final String barberId;
    private final String bookingCode;
    private final String serviceName;

    private final String originalDate;
    private final String originalTime;

    private final String proposedDate;
    private final String proposedTime;

    private final String reason;
    private final String note;
    private final String status;
    private final long createdAtMillis;

    public BarberRescheduleRequest(
            String requestId,
            String barberId,
            String bookingCode,
            String serviceName,
            String originalDate,
            String originalTime,
            String proposedDate,
            String proposedTime,
            String reason,
            String note,
            String status,
            long createdAtMillis
    ) {
        this.requestId = requireText(
                requestId,
                "Mã đề xuất"
        );

        this.barberId = requireText(
                barberId,
                "Mã Barber"
        );

        this.bookingCode = requireText(
                bookingCode,
                "Mã lịch hẹn"
        );

        this.serviceName = requireText(
                serviceName,
                "Tên dịch vụ"
        );

        String normalizedOriginalDate = requireText(
                originalDate,
                "Ngày hẹn ban đầu"
        );

        if (!isValidDate(normalizedOriginalDate)) {
            throw new IllegalArgumentException(
                    "Ngày hẹn ban đầu không hợp lệ."
            );
        }

        this.originalDate = normalizedOriginalDate;

        String normalizedOriginalTime = requireText(
                originalTime,
                "Giờ hẹn ban đầu"
        );

        if (!isValidTime(normalizedOriginalTime)) {
            throw new IllegalArgumentException(
                    "Giờ hẹn ban đầu không hợp lệ."
            );
        }

        this.originalTime = normalizedOriginalTime;

        String normalizedProposedDate = requireText(
                proposedDate,
                "Ngày hẹn đề xuất"
        );

        if (!isValidDate(normalizedProposedDate)) {
            throw new IllegalArgumentException(
                    "Ngày hẹn đề xuất không hợp lệ."
            );
        }

        this.proposedDate = normalizedProposedDate;

        String normalizedProposedTime = requireText(
                proposedTime,
                "Giờ hẹn đề xuất"
        );

        if (!isValidTime(normalizedProposedTime)) {
            throw new IllegalArgumentException(
                    "Giờ hẹn đề xuất không hợp lệ."
            );
        }

        this.proposedTime = normalizedProposedTime;

        if (this.originalDate.equals(this.proposedDate)
                && this.originalTime.equals(this.proposedTime)) {
            throw new IllegalArgumentException(
                    "Thời gian đề xuất phải khác thời gian hẹn ban đầu."
            );
        }

        String normalizedReason = requireText(
                reason,
                "Lý do đổi lịch"
        );

        if (normalizedReason.length() > MAX_REASON_LENGTH) {
            throw new IllegalArgumentException(
                    "Lý do đổi lịch không được vượt quá 200 ký tự."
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
                    "Trạng thái đề xuất đổi lịch không hợp lệ."
            );
        }

        this.status = status;

        if (createdAtMillis <= 0) {
            throw new IllegalArgumentException(
                    "Thời điểm tạo đề xuất không hợp lệ."
            );
        }

        this.createdAtMillis = createdAtMillis;
    }

    public static boolean isValidStatus(String status) {
        return STATUS_PENDING.equals(status)
                || STATUS_ACCEPTED.equals(status)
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
        Date parsedDate = format.parse(value, position);

        return parsedDate != null
                && position.getIndex() == value.length()
                && value.equals(format.format(parsedDate));
    }

    public static boolean isValidTime(String value) {
        return value != null
                && value.matches(
                "([01][0-9]|2[0-3]):[0-5][0-9]"
        );
    }

    public BarberRescheduleRequest withStatus(
            String newStatus
    ) {
        if (!isValidStatus(newStatus)) {
            throw new IllegalArgumentException(
                    "Trạng thái đề xuất không hợp lệ."
            );
        }

        if (status.equals(newStatus)) {
            return this;
        }

        if (!STATUS_PENDING.equals(status)
                || STATUS_PENDING.equals(newStatus)) {
            throw new IllegalStateException(
                    "Không thể chuyển trạng thái đề xuất đổi lịch."
            );
        }

        return new BarberRescheduleRequest(
                requestId,
                barberId,
                bookingCode,
                serviceName,
                originalDate,
                originalTime,
                proposedDate,
                proposedTime,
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

    public String getBookingCode() {
        return bookingCode;
    }

    public String getServiceName() {
        return serviceName;
    }

    public String getOriginalDate() {
        return originalDate;
    }

    public String getOriginalTime() {
        return originalTime;
    }

    public String getProposedDate() {
        return proposedDate;
    }

    public String getProposedTime() {
        return proposedTime;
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

    public boolean isPending() {
        return STATUS_PENDING.equals(status);
    }

    public boolean isAccepted() {
        return STATUS_ACCEPTED.equals(status);
    }

    public boolean isRejected() {
        return STATUS_REJECTED.equals(status);
    }

    public boolean isCancelled() {
        return STATUS_CANCELLED.equals(status);
    }

    public boolean canCancel() {
        return isPending();
    }

    public String getStatusDisplayName() {
        switch (status) {
            case STATUS_PENDING:
                return "Chờ phản hồi";

            case STATUS_ACCEPTED:
                return "Đã chấp nhận";

            case STATUS_REJECTED:
                return "Đã từ chối";

            case STATUS_CANCELLED:
                return "Đã hủy";

            default:
                throw new IllegalStateException(
                        "Trạng thái đề xuất không hợp lệ."
                );
        }
    }

    public String getOriginalDateTimeDisplay() {
        return formatDisplayDate(originalDate)
                + " "
                + originalTime;
    }

    public String getProposedDateTimeDisplay() {
        return formatDisplayDate(proposedDate)
                + " "
                + proposedTime;
    }

    private static String formatDisplayDate(String date) {
        if (!isValidDate(date)) {
            return "—";
        }

        return date.substring(8, 10)
                + "/"
                + date.substring(5, 7)
                + "/"
                + date.substring(0, 4);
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
        return value == null
                ? ""
                : value.trim();
    }
}
