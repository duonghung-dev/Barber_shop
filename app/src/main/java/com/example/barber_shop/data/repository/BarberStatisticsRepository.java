
package com.example.barber_shop.data.repository;

import android.content.Context;

import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.model.BarberStatistics;
import com.example.barber_shop.data.model.Booking;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public final class BarberStatisticsRepository {

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private BarberStatisticsRepository() {
    }

    public static BarberStatistics getStatistics(
            Context context,
            String barberId,
            String period
    ) {
        String requestedBarberId = requireBarberAccess(
                context,
                barberId
        );

        if (!BarberStatistics.isValidPeriod(period)) {
            throw new IllegalArgumentException(
                    "Khoảng thời gian thống kê không hợp lệ."
            );
        }

        Calendar today = Calendar.getInstance();
        DateRange dateRange = createDateRange(period, today);

        List<Booking> bookings =
                BookingRepository.getBookingsForBarber(
                        context,
                        requestedBarberId
                );

        if (bookings == null) {
            throw new IllegalStateException(
                    "Không thể lấy dữ liệu lịch hẹn của Barber."
            );
        }

        SimpleDateFormat bookingDateFormat =
                new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        bookingDateFormat.setLenient(false);
        bookingDateFormat.setTimeZone(today.getTimeZone());

        int totalBookings = 0;
        int pendingBookings = 0;
        int confirmedBookings = 0;
        int completedBookings = 0;
        int cancelledBookings = 0;

        for (Booking booking : bookings) {
            if (booking == null) {
                throw new IllegalStateException(
                        "Danh sách lịch hẹn chứa dữ liệu không hợp lệ."
                );
            }

            if (!requestedBarberId.equals(booking.getBarberId())) {
                continue;
            }

            String bookingDate = booking.getBookingDate();

            if (!isValidBookingDate(
                    bookingDate,
                    bookingDateFormat
            )) {
                throw new IllegalStateException(
                        "Ngày của lịch hẹn "
                                + booking.getBookingCode()
                                + " không hợp lệ."
                );
            }

            if (!dateRange.includes(bookingDate)) {
                continue;
            }

            String status = booking.getStatus();

            if (Booking.STATUS_PENDING.equals(status)) {
                pendingBookings++;
            } else if (Booking.STATUS_CONFIRMED.equals(status)) {
                confirmedBookings++;
            } else if (Booking.STATUS_COMPLETED.equals(status)) {
                completedBookings++;
            } else if (Booking.STATUS_CANCELLED.equals(status)) {
                cancelledBookings++;
            } else {
                throw new IllegalStateException(
                        "Trạng thái của lịch hẹn "
                                + booking.getBookingCode()
                                + " không hợp lệ."
                );
            }

            totalBookings++;
        }

        double completionRate = totalBookings == 0
                ? 0.0
                : completedBookings * 100.0 / totalBookings;

        BarberReviewRepository.ReviewSummary reviewSummary =
                BarberReviewRepository.getSummaryForBarber(
                        context,
                        requestedBarberId
                );

        if (reviewSummary == null) {
            throw new IllegalStateException(
                    "Không thể lấy thống kê đánh giá của Barber."
            );
        }

        requireBarberAccess(context, requestedBarberId);

        return new BarberStatistics(
                requestedBarberId,
                period,
                dateRange.description,
                totalBookings,
                pendingBookings,
                confirmedBookings,
                completedBookings,
                cancelledBookings,
                completionRate,
                reviewSummary.getAverageRating(),
                reviewSummary.getTotalCount()
        );
    }

    private static DateRange createDateRange(
            String period,
            Calendar today
    ) {
        if (BarberStatistics.PERIOD_ALL.equals(period)) {
            return new DateRange(
                    null,
                    null,
                    "Toàn bộ lịch hẹn đã ghi nhận"
            );
        }

        Calendar start = (Calendar) today.clone();

        String title;

        if (BarberStatistics.PERIOD_LAST_7_DAYS.equals(period)) {
            start.add(Calendar.DAY_OF_MONTH, -6);
            title = "7 ngày gần nhất";
        } else if (BarberStatistics.PERIOD_LAST_30_DAYS.equals(period)) {
            start.add(Calendar.DAY_OF_MONTH, -29);
            title = "30 ngày gần nhất";
        } else {
            start.set(Calendar.DAY_OF_MONTH, 1);
            title = "Tháng này";
        }

        SimpleDateFormat dateFormat =
                new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        dateFormat.setTimeZone(today.getTimeZone());

        SimpleDateFormat displayFormat =
                new SimpleDateFormat("dd/MM/yyyy", VIETNAM_LOCALE);
        displayFormat.setTimeZone(today.getTimeZone());

        String startDate = dateFormat.format(start.getTime());
        String endDate = dateFormat.format(today.getTime());

        String description = title
                + ": "
                + displayFormat.format(start.getTime())
                + " - "
                + displayFormat.format(today.getTime());

        return new DateRange(
                startDate,
                endDate,
                description
        );
    }

    private static boolean isValidBookingDate(
            String bookingDate,
            SimpleDateFormat dateFormat
    ) {
        if (bookingDate == null
                || !bookingDate.matches("\\d{4}-\\d{2}-\\d{2}")) {
            return false;
        }

        try {
            Date parsedDate = dateFormat.parse(bookingDate);

            return parsedDate != null
                    && bookingDate.equals(dateFormat.format(parsedDate));

        } catch (ParseException e) {
            return false;
        }
    }

    private static String requireBarberAccess(
            Context context,
            String barberId
    ) {
        if (context == null) {
            throw new IllegalArgumentException(
                    "Không thể truy cập dữ liệu ứng dụng."
            );
        }

        String requestedBarberId = normalize(barberId);
        SessionManager sessionManager = new SessionManager(context);

        if (requestedBarberId == null
                || !sessionManager.isBarber()
                || !requestedBarberId.equals(
                normalize(sessionManager.getUserId())
        )) {
            throw new SecurityException(
                    "Bạn không có quyền xem thống kê của Barber này."
            );
        }

        return requestedBarberId;
    }

    private static String normalize(String value) {
        if (value == null) {
            return null;
        }

        String normalized = value.trim();
        return normalized.isEmpty() ? null : normalized;
    }

    private static final class DateRange {

        private final String startDate;
        private final String endDate;
        private final String description;

        private DateRange(
                String startDate,
                String endDate,
                String description
        ) {
            this.startDate = startDate;
            this.endDate = endDate;
            this.description = description;
        }

        private boolean includes(String bookingDate) {
            return (startDate == null
                    || bookingDate.compareTo(startDate) >= 0)
                    && (endDate == null
                    || bookingDate.compareTo(endDate) <= 0);
        }
    }
}
