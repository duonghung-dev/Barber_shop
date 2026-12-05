package com.example.barber_shop.data.remote.dto.response;

import com.google.gson.annotations.SerializedName;

import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;
import java.util.regex.Pattern;

public final class AdminStatisticsResponse {

    public static final String GROUP_BY_DAY = "day";
    public static final String GROUP_BY_WEEK = "week";
    public static final String GROUP_BY_MONTH = "month";

    public static final int MAX_DATE_RANGE_DAYS = 366;

    private static final long DAY_MS = 86400000L;

    private static final Pattern UUID_PATTERN =
            Pattern.compile(
                    "^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-"
                            + "[0-9a-f]{4}-[0-9a-f]{12}$",
                    Pattern.CASE_INSENSITIVE
            );

    private static final Pattern DATE_PATTERN =
            Pattern.compile(
                    "^[0-9]{4}-[0-9]{2}-[0-9]{2}$"
            );

    private static final Pattern MONTH_PATTERN =
            Pattern.compile(
                    "^[0-9]{4}-(0[1-9]|1[0-2])$"
            );

    private static final String[] BOOKING_STATUSES = {
            BookingResponse.STATUS_PENDING,
            BookingResponse.STATUS_CONFIRMED,
            BookingResponse.STATUS_IN_PROGRESS,
            BookingResponse.STATUS_COMPLETED,
            BookingResponse.STATUS_CANCELLED
    };

    private AdminStatisticsResponse() {
    }

    public static final class Period {

        @SerializedName("from")
        private String from;

        @SerializedName("to")
        private String to;

        @SerializedName("branchId")
        private String branchId;

        public String getFrom() {
            return from;
        }

        public String getTo() {
            return to;
        }

        public String getBranchId() {
            return branchId;
        }

        public int getTotalDays() {

            Long fromTimestamp = parseDate(from);
            Long toTimestamp = parseDate(to);

            if (fromTimestamp == null
                    || toTimestamp == null
                    || fromTimestamp > toTimestamp) {

                return 0;
            }

            return (int) (
                    (toTimestamp - fromTimestamp)
                            / DAY_MS + 1
            );
        }

        public boolean isValid() {

            int days = getTotalDays();

            return days >= 1
                    && days <= MAX_DATE_RANGE_DAYS
                    && (branchId == null
                    || isValidUuid(branchId));
        }

        public boolean matches(
                String expectedFrom,
                String expectedTo,
                String expectedBranchId
        ) {
            return isValid()
                    && from.equals(expectedFrom)
                    && to.equals(expectedTo)
                    && sameOptionalId(
                    branchId,
                    expectedBranchId
            );
        }
    }

    public static class BookingTotals {

        @SerializedName("totalBookings")
        private Integer totalBookings;

        @SerializedName("bookingsByStatus")
        private Map<String, Integer> bookingsByStatus;

        @SerializedName("completedBookings")
        private Integer completedBookings;

        @SerializedName("cancelledBookings")
        private Integer cancelledBookings;

        @SerializedName("estimatedRevenue")
        private Long estimatedRevenue;

        public int getTotalBookings() {
            return totalBookings == null
                    ? 0
                    : totalBookings;
        }

        public Map<String, Integer> getBookingsByStatus() {

            if (bookingsByStatus == null) {
                return Collections.emptyMap();
            }

            return Collections.unmodifiableMap(
                    new HashMap<>(bookingsByStatus)
            );
        }

        public int getBookingCountByStatus(String status) {

            if (bookingsByStatus == null || status == null) {
                return 0;
            }

            Integer count = bookingsByStatus.get(status);

            return count == null ? 0 : count;
        }

        public int getPendingBookings() {
            return getBookingCountByStatus(
                    BookingResponse.STATUS_PENDING
            );
        }

        public int getConfirmedBookings() {
            return getBookingCountByStatus(
                    BookingResponse.STATUS_CONFIRMED
            );
        }

        public int getInProgressBookings() {
            return getBookingCountByStatus(
                    BookingResponse.STATUS_IN_PROGRESS
            );
        }

        public int getCompletedBookings() {
            return completedBookings == null
                    ? 0
                    : completedBookings;
        }

        public int getCancelledBookings() {
            return cancelledBookings == null
                    ? 0
                    : cancelledBookings;
        }

        public long getEstimatedRevenue() {
            return estimatedRevenue == null
                    ? 0L
                    : estimatedRevenue;
        }

        public boolean isValid() {

            if (!isValidCount(totalBookings)
                    || !isValidCount(completedBookings)
                    || !isValidCount(cancelledBookings)
                    || estimatedRevenue == null
                    || estimatedRevenue < 0
                    || bookingsByStatus == null) {

                return false;
            }

            if (bookingsByStatus.size()
                    != BOOKING_STATUSES.length) {

                return false;
            }

            long totalByStatus = 0;

            for (String status : BOOKING_STATUSES) {

                Integer count =
                        bookingsByStatus.get(status);

                if (!isValidCount(count)) {
                    return false;
                }

                totalByStatus += count;
            }

            return totalByStatus == getTotalBookings()
                    && getCompletedBookings()
                    == getBookingCountByStatus(
                    BookingResponse.STATUS_COMPLETED
            )
                    && getCancelledBookings()
                    == getBookingCountByStatus(
                    BookingResponse.STATUS_CANCELLED
            )
                    && (getCompletedBookings() > 0
                    || getEstimatedRevenue() == 0);
        }
    }

    public static class Summary extends BookingTotals {

        @SerializedName("completionRate")
        private Double completionRate;

        @SerializedName("cancellationRate")
        private Double cancellationRate;

        public double getCompletionRate() {
            return completionRate == null
                    ? 0.0
                    : completionRate;
        }

        public double getCancellationRate() {
            return cancellationRate == null
                    ? 0.0
                    : cancellationRate;
        }

        @Override
        public boolean isValid() {

            if (!super.isValid()
                    || !isValidRate(completionRate)
                    || !isValidRate(cancellationRate)) {

                return false;
            }

            double expectedCompletion =
                    calculateRate(
                            getCompletedBookings(),
                            getTotalBookings()
                    );

            double expectedCancellation =
                    calculateRate(
                            getCancelledBookings(),
                            getTotalBookings()
                    );

            return Math.abs(
                    expectedCompletion - getCompletionRate()
            ) < 0.000001
                    && Math.abs(
                    expectedCancellation - getCancellationRate()
            ) < 0.000001;
        }
    }

    public static class PeriodSummary extends Summary {

        @SerializedName("period")
        private Period period;

        public Period getPeriod() {
            return period;
        }

        @Override
        public boolean isValid() {
            return super.isValid()
                    && period != null
                    && period.isValid();
        }
    }

    public static final class BookingSeriesItem
            extends BookingTotals {

        @SerializedName("period")
        private String period;

        public String getPeriod() {
            return period;
        }

        @Override
        public boolean isValid() {

            return super.isValid()
                    && period != null
                    && (parseDate(period) != null
                    || isValidMonth(period));
        }

        public boolean isValidForGroup(String groupBy) {

            if (!isValid()) {
                return false;
            }

            if (GROUP_BY_MONTH.equals(groupBy)) {

                return isValidMonth(period);
            }

            if (GROUP_BY_DAY.equals(groupBy)
                    || GROUP_BY_WEEK.equals(groupBy)) {

                return parseDate(period) != null;
            }

            return false;
        }
    }

    public static final class BookingStatistics
            extends PeriodSummary {

        @SerializedName("groupBy")
        private String groupBy;

        @SerializedName("series")
        private List<BookingSeriesItem> series;

        public String getGroupBy() {
            return groupBy;
        }

        public List<BookingSeriesItem> getSeries() {

            return immutableList(series);
        }

        @Override
        public boolean isValid() {

            if (!super.isValid()
                    || !isValidGroupBy(groupBy)
                    || series == null
                    || series.isEmpty()
                    || series.size() > MAX_DATE_RANGE_DAYS) {

                return false;
            }

            long total = 0;
            long completed = 0;
            long cancelled = 0;
            long revenue = 0;

            Map<String, Long> statusTotals =
                    new HashMap<>();

            Set<String> periods = new HashSet<>();

            String previousPeriod = null;

            for (BookingSeriesItem item : series) {

                if (item == null
                        || !item.isValidForGroup(groupBy)
                        || !periods.add(item.getPeriod())) {

                    return false;
                }

                if (previousPeriod != null
                        && previousPeriod.compareTo(
                        item.getPeriod()
                ) >= 0) {

                    return false;
                }

                previousPeriod = item.getPeriod();

                total += item.getTotalBookings();
                completed += item.getCompletedBookings();
                cancelled += item.getCancelledBookings();

                if (Long.MAX_VALUE - revenue
                        < item.getEstimatedRevenue()) {

                    return false;
                }

                revenue += item.getEstimatedRevenue();

                for (String status : BOOKING_STATUSES) {

                    Long current =
                            statusTotals.get(status);

                    statusTotals.put(
                            status,
                            (current == null ? 0L : current)
                                    + item.getBookingCountByStatus(
                                    status
                            )
                    );
                }
            }

            if (total != getTotalBookings()
                    || completed != getCompletedBookings()
                    || cancelled != getCancelledBookings()
                    || revenue != getEstimatedRevenue()) {

                return false;
            }

            for (String status : BOOKING_STATUSES) {

                Long count = statusTotals.get(status);

                if (count == null
                        || count != getBookingCountByStatus(
                        status
                )) {

                    return false;
                }
            }

            return true;
        }
    }

    public static final class BarberItem extends Summary {

        @SerializedName("barberId")
        private String barberId;

        @SerializedName("barberName")
        private String barberName;

        @SerializedName("branchId")
        private String branchId;

        @SerializedName("branchName")
        private String branchName;

        @SerializedName("status")
        private String status;

        public String getBarberId() {
            return barberId;
        }

        public String getBarberName() {
            return barberName;
        }

        public String getBranchId() {
            return branchId;
        }

        public String getBranchName() {
            return branchName;
        }

        public String getStatus() {
            return status;
        }

        public boolean isActive() {
            return "ACTIVE".equals(status);
        }

        @Override
        public boolean isValid() {

            return super.isValid()
                    && isValidUuid(barberId)
                    && (branchId == null
                    || isValidUuid(branchId))
                    && isValidEntityStatus(status);
        }
    }

    public static final class BarberStatistics
            extends PeriodSummary {

        @SerializedName("barbers")
        private List<BarberItem> barbers;

        public List<BarberItem> getBarbers() {

            return immutableList(barbers);
        }

        @Override
        public boolean isValid() {

            if (!super.isValid() || barbers == null) {
                return false;
            }

            Set<String> ids = new HashSet<>();

            for (BarberItem item : barbers) {

                if (item == null
                        || !item.isValid()
                        || !ids.add(
                        item.getBarberId()
                                .toLowerCase(Locale.ROOT)
                )) {

                    return false;
                }

                String selectedBranch =
                        getPeriod().getBranchId();

                if (selectedBranch != null
                        && !sameOptionalId(
                        selectedBranch,
                        item.getBranchId()
                )) {

                    return false;
                }
            }

            return true;
        }
    }

    public static final class BranchItem extends Summary {

        @SerializedName("branchId")
        private String branchId;

        @SerializedName("branchName")
        private String branchName;

        @SerializedName("status")
        private String status;

        public String getBranchId() {
            return branchId;
        }

        public String getBranchName() {
            return branchName;
        }

        public String getStatus() {
            return status;
        }

        public boolean isActive() {
            return "ACTIVE".equals(status);
        }

        @Override
        public boolean isValid() {

            return super.isValid()
                    && isValidUuid(branchId)
                    && isValidEntityStatus(status);
        }
    }

    public static final class BranchStatistics
            extends PeriodSummary {

        @SerializedName("branches")
        private List<BranchItem> branches;

        public List<BranchItem> getBranches() {

            return immutableList(branches);
        }

        @Override
        public boolean isValid() {

            if (!super.isValid() || branches == null) {
                return false;
            }

            Set<String> ids = new HashSet<>();

            for (BranchItem item : branches) {

                if (item == null
                        || !item.isValid()
                        || !ids.add(
                        item.getBranchId()
                                .toLowerCase(Locale.ROOT)
                )) {

                    return false;
                }

                String selectedBranch =
                        getPeriod().getBranchId();

                if (selectedBranch != null
                        && !sameOptionalId(
                        selectedBranch,
                        item.getBranchId()
                )) {

                    return false;
                }
            }

            return true;
        }
    }

    public static boolean isValidGroupBy(String groupBy) {

        return GROUP_BY_DAY.equals(groupBy)
                || GROUP_BY_WEEK.equals(groupBy)
                || GROUP_BY_MONTH.equals(groupBy);
    }

    public static boolean isValidUuid(String value) {

        return value != null
                && UUID_PATTERN.matcher(value).matches();
    }

    public static boolean sameOptionalId(
            String first,
            String second
    ) {
        if (first == null || second == null) {

            return first == null && second == null;
        }

        return isValidUuid(first)
                && isValidUuid(second)
                && first.equalsIgnoreCase(second);
    }

    public static Long parseDate(String value) {

        if (value == null
                || !DATE_PATTERN.matcher(value).matches()) {

            return null;
        }

        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        "yyyy-MM-dd",
                        Locale.US
                );

        formatter.setLenient(false);

        formatter.setTimeZone(
                TimeZone.getTimeZone("UTC")
        );

        ParsePosition position = new ParsePosition(0);

        Date date = formatter.parse(value, position);

        if (date == null
                || position.getIndex() != value.length()
                || !formatter.format(date).equals(value)) {

            return null;
        }

        return date.getTime();
    }

    public static boolean isValidDateRange(
            String from,
            String to
    ) {
        Long fromTimestamp = parseDate(from);
        Long toTimestamp = parseDate(to);

        if (fromTimestamp == null
                || toTimestamp == null
                || fromTimestamp > toTimestamp) {

            return false;
        }

        long totalDays =
                (toTimestamp - fromTimestamp)
                        / DAY_MS + 1;

        return totalDays >= 1
                && totalDays <= MAX_DATE_RANGE_DAYS;
    }

    private static boolean isValidMonth(String value) {

        return value != null
                && MONTH_PATTERN.matcher(value).matches()
                && parseDate(value + "-01") != null;
    }

    private static boolean isValidEntityStatus(
            String status
    ) {
        return "ACTIVE".equals(status)
                || "INACTIVE".equals(status);
    }

    private static boolean isValidCount(Integer count) {

        return count != null && count >= 0;
    }

    private static boolean isValidRate(Double rate) {

        return rate != null
                && !Double.isNaN(rate)
                && !Double.isInfinite(rate)
                && rate >= 0
                && rate <= 100;
    }

    private static double calculateRate(
            int count,
            int total
    ) {
        if (total == 0) {
            return 0.0;
        }

        return Math.round(
                (count / (double) total) * 10000.0
        ) / 100.0;
    }

    private static <T> List<T> immutableList(
            List<T> values
    ) {
        if (values == null) {
            return Collections.emptyList();
        }

        return Collections.unmodifiableList(
                new ArrayList<>(values)
        );
    }
}