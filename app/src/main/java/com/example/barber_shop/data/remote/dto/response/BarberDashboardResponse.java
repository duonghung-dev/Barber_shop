package com.example.barber_shop.data.remote.dto.response;

import com.google.gson.annotations.SerializedName;

import java.util.Map;

public class BarberDashboardResponse {

    @SerializedName("date")
    private String date;

    @SerializedName("barberId")
    private String barberId;

    @SerializedName("barberName")
    private String barberName;

    @SerializedName("branchId")
    private String branchId;

    @SerializedName("totalBookingsToday")
    private Integer totalBookingsToday;

    @SerializedName("bookingsByStatusToday")
    private Map<String, Integer> bookingsByStatusToday;

    @SerializedName("completedBookingsToday")
    private Integer completedBookingsToday;

    @SerializedName("cancelledBookingsToday")
    private Integer cancelledBookingsToday;

    @SerializedName("estimatedRevenueToday")
    private Long estimatedRevenueToday;

    @SerializedName("upcomingBookings")
    private Integer upcomingBookings;

    @SerializedName("inProgressBookings")
    private Integer inProgressBookings;

    @SerializedName("completedBookingsTotal")
    private Integer completedBookingsTotal;

    public String getDate() {
        return date;
    }

    public String getBarberId() {
        return barberId;
    }

    public String getBarberName() {
        return barberName;
    }

    public String getBranchId() {
        return branchId;
    }

    public int getTotalBookingsToday() {
        return totalBookingsToday == null
                ? 0
                : totalBookingsToday;
    }

    public Map<String, Integer> getBookingsByStatusToday() {
        return bookingsByStatusToday;
    }

    public int getPendingBookingsToday() {
        return getBookingCountByStatus("PENDING");
    }

    public int getConfirmedBookingsToday() {
        return getBookingCountByStatus("CONFIRMED");
    }

    public int getInProgressBookingsToday() {
        return getBookingCountByStatus("IN_PROGRESS");
    }

    public int getCompletedBookingsToday() {
        return completedBookingsToday == null
                ? 0
                : completedBookingsToday;
    }

    public int getCancelledBookingsToday() {
        return cancelledBookingsToday == null
                ? 0
                : cancelledBookingsToday;
    }

    public long getEstimatedRevenueToday() {
        return estimatedRevenueToday == null
                ? 0L
                : estimatedRevenueToday;
    }

    public int getUpcomingBookings() {
        return upcomingBookings == null
                ? 0
                : upcomingBookings;
    }

    public int getInProgressBookings() {
        return inProgressBookings == null
                ? 0
                : inProgressBookings;
    }

    public int getCompletedBookingsTotal() {
        return completedBookingsTotal == null
                ? 0
                : completedBookingsTotal;
    }

    public int getBookingCountByStatus(String status) {

        if (bookingsByStatusToday == null
                || status == null) {
            return 0;
        }

        Integer count = bookingsByStatusToday.get(status);

        return count == null
                ? 0
                : count;
    }

    public boolean isValid() {

        if (date == null
                || date.trim().isEmpty()
                || barberId == null
                || barberId.trim().isEmpty()) {
            return false;
        }

        if (!isValidCount(totalBookingsToday)
                || !isValidCount(completedBookingsToday)
                || !isValidCount(cancelledBookingsToday)
                || !isValidCount(upcomingBookings)
                || !isValidCount(inProgressBookings)
                || !isValidCount(completedBookingsTotal)) {
            return false;
        }

        if (estimatedRevenueToday == null
                || estimatedRevenueToday < 0) {
            return false;
        }

        if (bookingsByStatusToday == null) {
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

            Integer count =
                    bookingsByStatusToday.get(status);

            if (!isValidCount(count)) {
                return false;
            }

            totalByStatus += count;
        }

        return totalByStatus == getTotalBookingsToday()
                && getCompletedBookingsToday()
                == getBookingCountByStatus("COMPLETED")
                && getCancelledBookingsToday()
                == getBookingCountByStatus("CANCELLED");
    }

    private boolean isValidCount(Integer count) {
        return count != null && count >= 0;
    }
}