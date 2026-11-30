package com.example.barber_shop.data.repository;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.model.BarberStatistics;
import com.example.barber_shop.data.remote.dto.response.BookingResponse;
import com.example.barber_shop.data.remote.dto.response.ReviewResponse;
import com.example.barber_shop.data.repository.BarberReviewRemoteRepository.BarberReviewsData;

import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TimeZone;
import java.util.regex.Pattern;

public final class BarberStatisticsRemoteRepository {

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private static final String VIETNAM_TIME_ZONE =
            "Asia/Ho_Chi_Minh";

    private static final String UTC_TIME_ZONE =
            "UTC";

    private static final String ISO_DATE_TIME_PATTERN =
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'";

    private static final String DISPLAY_DATE_PATTERN =
            "dd/MM/yyyy";

    private static final long MAX_SAFE_INTEGER =
            9007199254740991L;

    private static final String SESSION_CHANGED_MESSAGE =
            "Phiên đăng nhập đã thay đổi. Vui lòng đăng nhập lại.";

    private static final Pattern UTC_TIMESTAMP_PATTERN =
            Pattern.compile(
                    "^[0-9]{4}-[0-9]{2}-[0-9]{2}T"
                            + "[0-9]{2}:[0-9]{2}:[0-9]{2}"
                            + "\\.[0-9]{3}Z$"
            );

    private BarberStatisticsRemoteRepository() {
    }

    public interface StatisticsCallback {

        void onSuccess(
                @NonNull BarberStatistics statistics
        );

        void onError(
                @NonNull String message
        );
    }

    public static final class StatisticsPeriod {

        private final String period;

        private final String description;

        private final Long startTimestamp;

        private final Long endTimestamp;

        private final String startFrom;

        private final String startTo;

        private StatisticsPeriod(
                @NonNull String period,
                @NonNull String description,
                @Nullable Long startTimestamp,
                @Nullable Long endTimestamp
        ) {
            if ((startTimestamp == null)
                    != (endTimestamp == null)) {

                throw new IllegalArgumentException(
                        "Khoảng thời gian thống kê không hợp lệ."
                );
            }

            if (startTimestamp != null
                    && endTimestamp <= startTimestamp) {

                throw new IllegalArgumentException(
                        "Thời điểm kết thúc phải sau thời điểm bắt đầu."
                );
            }

            this.period = period;

            this.description = description;

            this.startTimestamp = startTimestamp;

            this.endTimestamp = endTimestamp;

            this.startFrom =
                    startTimestamp == null
                            ? null
                            : formatUtcTimestamp(
                            startTimestamp
                    );

            this.startTo =
                    endTimestamp == null
                            ? null
                            : formatUtcTimestamp(
                            endTimestamp
                    );
        }

        @NonNull
        public String getPeriod() {
            return period;
        }

        @NonNull
        public String getDescription() {
            return description;
        }

        @Nullable
        public Long getStartTimestamp() {
            return startTimestamp;
        }

        @Nullable
        public Long getEndTimestamp() {
            return endTimestamp;
        }

        @Nullable
        public String getStartFrom() {
            return startFrom;
        }

        @Nullable
        public String getStartTo() {
            return startTo;
        }

        public boolean isAllTime() {

            return BarberStatistics.PERIOD_ALL.equals(
                    period
            );
        }

        public boolean includes(
                long timestamp
        ) {
            if (isAllTime()) {
                return true;
            }

            return startTimestamp != null
                    && endTimestamp != null
                    && timestamp >= startTimestamp
                    && timestamp < endTimestamp;
        }
    }

    private static final class BookingSummary {

        private String barberId;

        private int totalBookings;

        private int pendingBookings;

        private int confirmedBookings;

        private int inProgressBookings;

        private int completedBookings;

        private int cancelledBookings;

        private long estimatedRevenue;

        private final Set<String> servedCustomerIds =
                new HashSet<>();

        private BookingSummary() {
        }

        private int getServedCustomerCount() {

            return servedCustomerIds.size();
        }
    }

    public static void getMyStatistics(
            @NonNull Context context,
            @Nullable String period,
            @NonNull StatisticsCallback callback
    ) {
        if (!BarberStatistics.isValidPeriod(period)) {

            callback.onError(
                    "Khoảng thời gian thống kê không hợp lệ."
            );

            return;
        }

        Context appContext =
                context.getApplicationContext();

        SessionManager sessionManager =
                new SessionManager(appContext);

        SessionManager.SessionSnapshot snapshot =
                sessionManager.getSessionSnapshot();

        if (!isValidBarberSession(snapshot)) {

            callback.onError(
                    "Bạn cần đăng nhập bằng tài khoản Barber "
                            + "để xem thống kê."
            );

            return;
        }

        StatisticsPeriod statisticsPeriod;

        try {

            statisticsPeriod =
                    resolvePeriod(period);

        } catch (IllegalArgumentException exception) {

            callback.onError(
                    safeMessage(
                            exception.getMessage(),
                            "Không thể xác định khoảng thời gian thống kê."
                    )
            );

            return;
        }

        StatisticsRequest request =
                new StatisticsRequest(
                        appContext,
                        sessionManager,
                        snapshot,
                        statisticsPeriod,
                        callback
                );

        request.start();
    }

    @NonNull
    public static StatisticsPeriod resolvePeriod(
            @Nullable String period
    ) {
        if (!BarberStatistics.isValidPeriod(period)) {

            throw new IllegalArgumentException(
                    "Khoảng thời gian thống kê không hợp lệ."
            );
        }

        if (BarberStatistics.PERIOD_ALL.equals(period)) {

            return new StatisticsPeriod(
                    period,
                    "Toàn bộ lịch hẹn đã ghi nhận",
                    null,
                    null
            );
        }

        Calendar today =
                Calendar.getInstance(
                        TimeZone.getTimeZone(
                                VIETNAM_TIME_ZONE
                        ),
                        VIETNAM_LOCALE
                );

        today.set(Calendar.HOUR_OF_DAY, 0);
        today.set(Calendar.MINUTE, 0);
        today.set(Calendar.SECOND, 0);
        today.set(Calendar.MILLISECOND, 0);

        Calendar start =
                (Calendar) today.clone();

        Calendar end =
                (Calendar) today.clone();

        end.add(
                Calendar.DAY_OF_MONTH,
                1
        );

        String title;

        switch (period) {

            case BarberStatistics.PERIOD_LAST_7_DAYS:

                start.add(
                        Calendar.DAY_OF_MONTH,
                        -6
                );

                title = "7 ngày gần nhất";

                break;

            case BarberStatistics.PERIOD_LAST_30_DAYS:

                start.add(
                        Calendar.DAY_OF_MONTH,
                        -29
                );

                title = "30 ngày gần nhất";

                break;

            case BarberStatistics.PERIOD_THIS_MONTH:

                start.set(
                        Calendar.DAY_OF_MONTH,
                        1
                );

                title = "Tháng này";

                break;

            default:

                throw new IllegalArgumentException(
                        "Khoảng thời gian thống kê không được hỗ trợ."
                );
        }

        String description =
                title
                        + ": "
                        + formatDisplayDate(
                        start.getTimeInMillis()
                )
                        + " – "
                        + formatDisplayDate(
                        today.getTimeInMillis()
                );

        return new StatisticsPeriod(
                period,
                description,
                start.getTimeInMillis(),
                end.getTimeInMillis()
        );
    }

    private static final class StatisticsRequest {

        private final Context appContext;

        private final SessionManager sessionManager;

        private final SessionManager.SessionSnapshot
                expectedSession;

        private final StatisticsPeriod statisticsPeriod;

        private final StatisticsCallback callback;

        private boolean finished;

        private boolean bookingsReceived;

        private StatisticsRequest(
                @NonNull Context appContext,
                @NonNull SessionManager sessionManager,
                @NonNull SessionManager.SessionSnapshot
                        expectedSession,
                @NonNull StatisticsPeriod statisticsPeriod,
                @NonNull StatisticsCallback callback
        ) {
            this.appContext = appContext;

            this.sessionManager = sessionManager;

            this.expectedSession = expectedSession;

            this.statisticsPeriod = statisticsPeriod;

            this.callback = callback;
        }

        private void start() {

            if (!ensureCurrentSession()) {
                return;
            }

            BarberBookingRemoteRepository
                    .getBarberBookingsFiltered(
                            appContext,
                            null,
                            statisticsPeriod.getStartFrom(),
                            statisticsPeriod.getStartTo(),
                            new BarberBookingRemoteRepository
                                    .BarberBookingsCallback() {

                                @Override
                                public void onSuccess(
                                        @NonNull List<BookingResponse> bookings
                                ) {
                                    handleBookings(bookings);
                                }

                                @Override
                                public void onError(
                                        @NonNull String message
                                ) {
                                    if (bookingsReceived
                                            || !ensureCurrentSession()) {
                                        return;
                                    }

                                    finishError(
                                            "Không thể tải thống kê lịch hẹn. "
                                                    + safeMessage(
                                                    message,
                                                    "Vui lòng thử lại."
                                            )
                                    );
                                }
                            }
                    );
        }

        private void handleBookings(
                @NonNull List<BookingResponse> bookings
        ) {
            if (bookingsReceived
                    || !ensureCurrentSession()) {
                return;
            }

            bookingsReceived = true;

            BookingSummary bookingSummary;

            try {

                bookingSummary =
                        summarizeBookings(
                                bookings,
                                statisticsPeriod
                        );

            } catch (IllegalArgumentException
                     | ArithmeticException exception) {

                finishError(
                        safeMessage(
                                exception.getMessage(),
                                "Dữ liệu thống kê lịch hẹn không hợp lệ."
                        )
                );

                return;
            }

            if (!ensureCurrentSession()) {
                return;
            }

            loadReviewStatistics(
                    bookingSummary
            );
        }

        private void loadReviewStatistics(
                @NonNull BookingSummary bookingSummary
        ) {
            if (!ensureCurrentSession()) {
                return;
            }

            BarberReviewRemoteRepository.getMyReviewsData(
                    appContext,
                    new BarberReviewRemoteRepository
                            .ResultCallback<BarberReviewsData>() {

                        @Override
                        public void onSuccess(
                                @NonNull BarberReviewsData reviewsData
                        ) {
                            handleReviewStatistics(
                                    bookingSummary,
                                    reviewsData
                            );
                        }

                        @Override
                        public void onError(
                                @NonNull String message
                        ) {
                            if (!ensureCurrentSession()) {
                                return;
                            }

                            finishError(
                                    "Không thể tải thống kê đánh giá. "
                                            + safeMessage(
                                            message,
                                            "Vui lòng thử lại."
                                    )
                            );
                        }
                    }
            );
        }

        private void handleReviewStatistics(
                @NonNull BookingSummary bookingSummary,
                @NonNull BarberReviewsData reviewsData
        ) {
            if (!ensureCurrentSession()) {
                return;
            }

            BarberStatistics statistics;

            try {

                statistics =
                        buildStatistics(
                                statisticsPeriod,
                                bookingSummary,
                                reviewsData
                        );

            } catch (IllegalArgumentException
                     | IllegalStateException exception) {

                finishError(
                        safeMessage(
                                exception.getMessage(),
                                "Không thể tổng hợp dữ liệu thống kê."
                        )
                );

                return;
            }

            finishSuccess(statistics);
        }

        private boolean ensureCurrentSession() {

            if (finished) {
                return false;
            }

            SessionManager.SessionSnapshot currentSession =
                    sessionManager.getSessionSnapshot();

            boolean validSession =
                    isValidBarberSession(
                            currentSession
                    )
                            && sessionManager.isCurrentSession(
                            expectedSession
                    );

            if (!validSession) {

                finishError(
                        SESSION_CHANGED_MESSAGE
                );

                return false;
            }

            return true;
        }

        private void finishSuccess(
                @NonNull BarberStatistics statistics
        ) {
            if (!ensureCurrentSession()) {
                return;
            }

            finished = true;

            callback.onSuccess(
                    statistics
            );
        }

        private void finishError(
                @NonNull String message
        ) {
            if (finished) {
                return;
            }

            finished = true;

            callback.onError(
                    message
            );
        }
    }

    @NonNull
    private static BookingSummary summarizeBookings(
            @NonNull List<BookingResponse> bookings,
            @NonNull StatisticsPeriod statisticsPeriod
    ) {
        BookingSummary summary =
                new BookingSummary();

        Set<String> bookingIds =
                new HashSet<>();

        for (BookingResponse booking : bookings) {

            validateBooking(
                    booking,
                    statisticsPeriod
            );

            String bookingId =
                    normalizeId(
                            booking.getId()
                    );

            String barberId =
                    normalizeId(
                            booking.getBarberId()
                    );

            String customerId =
                    normalizeId(
                            booking.getCustomerId()
                    );

            if (!bookingIds.add(bookingId)) {

                throw new IllegalArgumentException(
                        "Backend trả về UUID lịch hẹn bị trùng lặp."
                );
            }

            if (summary.barberId == null) {

                summary.barberId = barberId;

            } else if (!sameUuid(
                    summary.barberId,
                    barberId
            )) {

                throw new IllegalArgumentException(
                        "Danh sách lịch hẹn chứa nhiều hồ sơ Barber khác nhau."
                );
            }

            if (booking.isPending()) {

                summary.pendingBookings++;

            } else if (booking.isConfirmed()) {

                summary.confirmedBookings++;

            } else if (booking.isInProgress()) {

                summary.inProgressBookings++;

            } else if (booking.isCompleted()) {

                summary.completedBookings++;

                summary.estimatedRevenue =
                        addRevenue(
                                summary.estimatedRevenue,
                                booking.getFinalPrice()
                        );

                summary.servedCustomerIds.add(
                        customerId
                );

            } else if (booking.isCancelled()) {

                summary.cancelledBookings++;

            } else {

                throw new IllegalArgumentException(
                        "Trạng thái lịch hẹn không được hỗ trợ."
                );
            }

            summary.totalBookings++;
        }

        return summary;
    }

    private static void validateBooking(
            @Nullable BookingResponse booking,
            @NonNull StatisticsPeriod statisticsPeriod
    ) {
        if (booking == null) {

            throw new IllegalArgumentException(
                    "Danh sách chứa lịch hẹn không hợp lệ."
            );
        }

        if (!ReviewResponse.isValidUuid(
                booking.getId()
        )
                || !ReviewResponse.isValidUuid(
                booking.getCustomerId()
        )
                || !ReviewResponse.isValidUuid(
                booking.getBarberId()
        )
                || !ReviewResponse.isValidUuid(
                booking.getBranchId()
        )
                || !ReviewResponse.isValidUuid(
                booking.getServiceId()
        )) {

            throw new IllegalArgumentException(
                    "UUID trong dữ liệu lịch hẹn không hợp lệ."
            );
        }

        Long startTimestamp =
                parseUtcTimestamp(
                        booking.getStartAt()
                );

        Long endTimestamp =
                parseUtcTimestamp(
                        booking.getEndAt()
                );

        if (startTimestamp == null
                || endTimestamp == null
                || endTimestamp <= startTimestamp) {

            throw new IllegalArgumentException(
                    "Thời gian lịch hẹn không hợp lệ."
            );
        }

        if (!statisticsPeriod.includes(
                startTimestamp
        )) {

            throw new IllegalArgumentException(
                    "Backend trả về lịch hẹn nằm ngoài kỳ thống kê."
            );
        }

        if (!booking.isPending()
                && !booking.isConfirmed()
                && !booking.isInProgress()
                && !booking.isCompleted()
                && !booking.isCancelled()) {

            throw new IllegalArgumentException(
                    "Trạng thái lịch hẹn không hợp lệ."
            );
        }

        long finalPrice =
                booking.getFinalPrice();

        if (finalPrice < 0L
                || finalPrice > MAX_SAFE_INTEGER) {

            throw new IllegalArgumentException(
                    "Giá trị lịch hẹn không hợp lệ."
            );
        }
    }

    @NonNull
    private static BarberStatistics buildStatistics(
            @NonNull StatisticsPeriod statisticsPeriod,
            @NonNull BookingSummary bookingSummary,
            @NonNull BarberReviewsData reviewsData
    ) {
        String bookingBarberId =
                bookingSummary.barberId;

        String reviewBarberId =
                normalizeId(
                        reviewsData.getBarberId()
                );

        if (reviewsData.hasReviews()
                && !ReviewResponse.isValidUuid(
                reviewBarberId
        )) {

            throw new IllegalArgumentException(
                    "Không xác định được hồ sơ Barber từ đánh giá."
            );
        }

        if (bookingBarberId != null
                && reviewBarberId != null
                && !sameUuid(
                bookingBarberId,
                reviewBarberId
        )) {

            throw new IllegalArgumentException(
                    "Dữ liệu lịch hẹn và đánh giá "
                            + "không thuộc cùng một Barber."
            );
        }

        String barberId =
                bookingBarberId != null
                        ? bookingBarberId
                        : reviewBarberId;

        return new BarberStatistics(
                barberId,
                statisticsPeriod.getPeriod(),
                statisticsPeriod.getDescription(),
                bookingSummary.totalBookings,
                bookingSummary.pendingBookings,
                bookingSummary.confirmedBookings,
                bookingSummary.inProgressBookings,
                bookingSummary.completedBookings,
                bookingSummary.cancelledBookings,
                bookingSummary.estimatedRevenue,
                bookingSummary.getServedCustomerCount(),
                reviewsData.getAverageRating(),
                reviewsData.getTotalCount(),
                reviewsData.getVisibleCount(),
                reviewsData.getHiddenCount(),
                reviewsData.getRatingDistribution()
        );
    }

    private static long addRevenue(
            long currentRevenue,
            long finalPrice
    ) {
        if (currentRevenue < 0
                || finalPrice < 0
                || currentRevenue > MAX_SAFE_INTEGER
                || finalPrice > MAX_SAFE_INTEGER
                || currentRevenue
                > MAX_SAFE_INTEGER - finalPrice) {

            throw new ArithmeticException(
                    "Doanh thu ước tính vượt quá giới hạn được hỗ trợ."
            );
        }

        return currentRevenue
                + finalPrice;
    }

    private static boolean isValidBarberSession(
            @Nullable SessionManager.SessionSnapshot snapshot
    ) {
        return snapshot != null
                && snapshot.isAuthenticated()
                && SessionManager.ROLE_BARBER.equals(
                snapshot.getUserRole()
        )
                && ReviewResponse.isValidUuid(
                snapshot.getUserId()
        );
    }

    private static boolean sameUuid(
            @Nullable String firstId,
            @Nullable String secondId
    ) {
        return firstId != null
                && secondId != null
                && ReviewResponse.isValidUuid(firstId)
                && ReviewResponse.isValidUuid(secondId)
                && firstId.equalsIgnoreCase(secondId);
    }

    @Nullable
    private static String normalizeId(
            @Nullable String value
    ) {
        if (value == null) {
            return null;
        }

        return value.trim()
                .toLowerCase(Locale.ROOT);
    }

    @NonNull
    private static SimpleDateFormat createUtcDateFormat() {

        SimpleDateFormat dateFormat =
                new SimpleDateFormat(
                        ISO_DATE_TIME_PATTERN,
                        Locale.US
                );

        dateFormat.setLenient(false);

        dateFormat.setTimeZone(
                TimeZone.getTimeZone(
                        UTC_TIME_ZONE
                )
        );

        return dateFormat;
    }

    @NonNull
    private static String formatUtcTimestamp(
            long timestamp
    ) {
        return createUtcDateFormat()
                .format(
                        new Date(timestamp)
                );
    }

    @Nullable
    private static Long parseUtcTimestamp(
            @Nullable String value
    ) {
        if (value == null
                || !UTC_TIMESTAMP_PATTERN.matcher(
                value
        ).matches()) {

            return null;
        }

        SimpleDateFormat dateFormat =
                createUtcDateFormat();

        ParsePosition position =
                new ParsePosition(0);

        Date parsedDate =
                dateFormat.parse(
                        value,
                        position
                );

        if (parsedDate == null
                || position.getErrorIndex() >= 0
                || position.getIndex()
                != value.length()) {

            return null;
        }

        return parsedDate.getTime();
    }

    @NonNull
    private static String formatDisplayDate(
            long timestamp
    ) {
        SimpleDateFormat dateFormat =
                new SimpleDateFormat(
                        DISPLAY_DATE_PATTERN,
                        VIETNAM_LOCALE
                );

        dateFormat.setTimeZone(
                TimeZone.getTimeZone(
                        VIETNAM_TIME_ZONE
                )
        );

        return dateFormat.format(
                new Date(timestamp)
        );
    }

    @NonNull
    private static String safeMessage(
            @Nullable String message,
            @NonNull String fallback
    ) {
        if (message == null
                || message.trim().isEmpty()) {

            return fallback;
        }

        return message.trim();
    }
}