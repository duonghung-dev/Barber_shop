
package com.example.barber_shop.data.model;

import java.util.Objects;

public final class SalonSettings {

    private final String salonName;
    private final String contactPhone;
    private final String contactEmail;
    private final String description;

    private final int minimumBookingNoticeMinutes;
    private final int maximumBookingAdvanceDays;
    private final int cancellationNoticeHours;
    private final int rescheduleNoticeHours;

    private final boolean notifyNewBookings;
    private final boolean notifyBookingCancellations;
    private final boolean notifyRescheduleRequests;

    private final boolean acceptingNewBookings;
    private final String bookingPausedMessage;

    public SalonSettings(
            String salonName,
            String contactPhone,
            String contactEmail,
            String description,
            int minimumBookingNoticeMinutes,
            int maximumBookingAdvanceDays,
            int cancellationNoticeHours,
            int rescheduleNoticeHours,
            boolean notifyNewBookings,
            boolean notifyBookingCancellations,
            boolean notifyRescheduleRequests,
            boolean acceptingNewBookings,
            String bookingPausedMessage
    ) {
        this.salonName = requireSalonName(salonName);
        this.contactPhone = normalizeOptional(contactPhone);
        this.contactEmail = normalizeOptional(contactEmail);
        this.description = normalizeOptional(description);

        this.minimumBookingNoticeMinutes = requireRange(
                minimumBookingNoticeMinutes,
                0,
                10080,
                "Thời gian đặt trước tối thiểu"
        );

        this.maximumBookingAdvanceDays = requireRange(
                maximumBookingAdvanceDays,
                1,
                365,
                "Số ngày đặt trước tối đa"
        );

        this.cancellationNoticeHours = requireRange(
                cancellationNoticeHours,
                0,
                720,
                "Thời hạn hủy lịch"
        );

        this.rescheduleNoticeHours = requireRange(
                rescheduleNoticeHours,
                0,
                720,
                "Thời hạn đổi lịch"
        );

        this.notifyNewBookings = notifyNewBookings;

        this.notifyBookingCancellations =
                notifyBookingCancellations;

        this.notifyRescheduleRequests =
                notifyRescheduleRequests;

        this.acceptingNewBookings = acceptingNewBookings;

        this.bookingPausedMessage = normalizeOptional(
                bookingPausedMessage
        );
    }

    public static SalonSettings createDefault() {
        return new SalonSettings(
                "BarberUpdate Salon",
                "",
                "",
                "",
                30,
                30,
                2,
                2,
                true,
                true,
                true,
                true,
                "Salon hiện tạm ngừng nhận lịch mới. "
                        + "Vui lòng quay lại sau."
        );
    }

    public String getSalonName() {
        return salonName;
    }

    public String getContactPhone() {
        return contactPhone;
    }

    public String getContactEmail() {
        return contactEmail;
    }

    public String getDescription() {
        return description;
    }

    public int getMinimumBookingNoticeMinutes() {
        return minimumBookingNoticeMinutes;
    }

    public int getMaximumBookingAdvanceDays() {
        return maximumBookingAdvanceDays;
    }

    public int getCancellationNoticeHours() {
        return cancellationNoticeHours;
    }

    public int getRescheduleNoticeHours() {
        return rescheduleNoticeHours;
    }

    public boolean isNotifyNewBookings() {
        return notifyNewBookings;
    }

    public boolean isNotifyBookingCancellations() {
        return notifyBookingCancellations;
    }

    public boolean isNotifyRescheduleRequests() {
        return notifyRescheduleRequests;
    }

    public boolean isAcceptingNewBookings() {
        return acceptingNewBookings;
    }

    public String getBookingPausedMessage() {
        return bookingPausedMessage;
    }

    private static String requireSalonName(
            String value
    ) {
        String normalized = normalizeOptional(value);

        if (normalized.isEmpty()) {
            throw new IllegalArgumentException(
                    "Tên Salon không được để trống."
            );
        }

        if (normalized.length() > 100) {
            throw new IllegalArgumentException(
                    "Tên Salon không được vượt quá 100 ký tự."
            );
        }

        return normalized;
    }

    private static String normalizeOptional(
            String value
    ) {
        return value == null ? "" : value.trim();
    }

    private static int requireRange(
            int value,
            int minimum,
            int maximum,
            String fieldName
    ) {
        if (value < minimum || value > maximum) {
            throw new IllegalArgumentException(
                    fieldName + " không nằm trong phạm vi cho phép."
            );
        }

        return value;
    }

    @Override
    public boolean equals(Object object) {
        if (this == object) {
            return true;
        }

        if (!(object instanceof SalonSettings)) {
            return false;
        }

        SalonSettings other = (SalonSettings) object;

        return minimumBookingNoticeMinutes
                == other.minimumBookingNoticeMinutes
                && maximumBookingAdvanceDays
                == other.maximumBookingAdvanceDays
                && cancellationNoticeHours
                == other.cancellationNoticeHours
                && rescheduleNoticeHours
                == other.rescheduleNoticeHours
                && notifyNewBookings
                == other.notifyNewBookings
                && notifyBookingCancellations
                == other.notifyBookingCancellations
                && notifyRescheduleRequests
                == other.notifyRescheduleRequests
                && acceptingNewBookings
                == other.acceptingNewBookings
                && salonName.equals(other.salonName)
                && contactPhone.equals(other.contactPhone)
                && contactEmail.equals(other.contactEmail)
                && description.equals(other.description)
                && bookingPausedMessage.equals(
                other.bookingPausedMessage
        );
    }

    @Override
    public int hashCode() {
        return Objects.hash(
                salonName,
                contactPhone,
                contactEmail,
                description,
                minimumBookingNoticeMinutes,
                maximumBookingAdvanceDays,
                cancellationNoticeHours,
                rescheduleNoticeHours,
                notifyNewBookings,
                notifyBookingCancellations,
                notifyRescheduleRequests,
                acceptingNewBookings,
                bookingPausedMessage
        );
    }
}

