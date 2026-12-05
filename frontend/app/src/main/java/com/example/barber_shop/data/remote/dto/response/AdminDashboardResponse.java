
package com.example.barber_shop.data.remote.dto.response;

import com.google.gson.annotations.SerializedName;

import java.util.Map;

public class AdminDashboardResponse {

    @SerializedName("period")
    private Period period;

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

    @SerializedName("completionRate")
    private Double completionRate;

    @SerializedName("cancellationRate")
    private Double cancellationRate;

    @SerializedName("totalBarbers")
    private Integer totalBarbers;

    @SerializedName("activeBarbers")
    private Integer activeBarbers;

    @SerializedName("totalBranches")
    private Integer totalBranches;

    @SerializedName("activeBranches")
    private Integer activeBranches;

    public Period getPeriod() {
        return period;
    }

    public int getTotalBookings() {
        return totalBookings == null ? 0 : totalBookings;
    }

    public Map<String, Integer> getBookingsByStatus() {
        return bookingsByStatus;
    }

    public int getPendingBookings() {
        return getBookingCountByStatus("PENDING");
    }

    public int getConfirmedBookings() {
        return getBookingCountByStatus("CONFIRMED");
    }

    public int getInProgressBookings() {
        return getBookingCountByStatus("IN_PROGRESS");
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

    public int getTotalBarbers() {
        return totalBarbers == null ? 0 : totalBarbers;
    }

    public int getActiveBarbers() {
        return activeBarbers == null ? 0 : activeBarbers;
    }

    public int getTotalBranches() {
        return totalBranches == null ? 0 : totalBranches;
    }

    public int getActiveBranches() {
        return activeBranches == null ? 0 : activeBranches;
    }

    public int getBookingCountByStatus(String status) {

        if (bookingsByStatus == null || status == null) {
            return 0;
        }

        Integer count = bookingsByStatus.get(status);

        return count == null ? 0 : count;
    }

    public boolean isValid() {

        if (period == null || !period.isValid()) {
            return false;
        }

        if (!isValidCount(totalBookings)
                || !isValidCount(completedBookings)
                || !isValidCount(cancelledBookings)
                || !isValidCount(totalBarbers)
                || !isValidCount(activeBarbers)
                || !isValidCount(totalBranches)
                || !isValidCount(activeBranches)) {
            return false;
        }

        if (estimatedRevenue == null
                || estimatedRevenue < 0) {
            return false;
        }

        if (!isValidRate(completionRate)
                || !isValidRate(cancellationRate)) {
            return false;
        }

        if (activeBarbers > totalBarbers
                || activeBranches > totalBranches) {
            return false;
        }

        if (bookingsByStatus == null) {
            return false;
        }

        String[] statuses = {
                "PENDING",
                "CONFIRMED",
                "IN_PROGRESS",
                "COMPLETED",
                "CANCELLED"
        };

        long totalByStatus = 0;

        for (String status : statuses) {

            Integer count = bookingsByStatus.get(status);

            if (!isValidCount(count)) {
                return false;
            }

            totalByStatus += count;
        }

        return totalByStatus == getTotalBookings()
                && getCompletedBookings()
                == getBookingCountByStatus("COMPLETED")
                && getCancelledBookings()
                == getBookingCountByStatus("CANCELLED");
    }

    private boolean isValidCount(Integer count) {
        return count != null && count >= 0;
    }

    private boolean isValidRate(Double rate) {
        return rate != null
                && !Double.isNaN(rate)
                && !Double.isInfinite(rate)
                && rate >= 0
                && rate <= 100;
    }

    public static class Period {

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

        public boolean isValid() {
            return from != null
                    && !from.trim().isEmpty()
                    && to != null
                    && !to.trim().isEmpty();
        }
    }
}
