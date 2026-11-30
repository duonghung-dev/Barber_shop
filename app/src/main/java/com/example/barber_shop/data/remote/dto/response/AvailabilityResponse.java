package com.example.barber_shop.data.remote.dto.response;

import com.google.gson.annotations.SerializedName;

import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TimeZone;
import java.util.regex.Pattern;

public class AvailabilityResponse {

    public static final String EXPECTED_TIMEZONE =
            "Asia/Ho_Chi_Minh";

    public static final int EXPECTED_SLOT_INTERVAL_MINUTES =
            15;

    private static final Pattern UUID_PATTERN =
            Pattern.compile(
                    "^[0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}$"
            );

    private static final Pattern DATE_PATTERN =
            Pattern.compile(
                    "^\\d{4}-\\d{2}-\\d{2}$"
            );

    @SerializedName("barberId")
    private String barberId;

    @SerializedName("serviceId")
    private String serviceId;

    @SerializedName("date")
    private String date;

    @SerializedName("timezone")
    private String timezone;

    @SerializedName("durationMinutes")
    private int durationMinutes;

    @SerializedName("slotIntervalMinutes")
    private int slotIntervalMinutes;

    @SerializedName("slots")
    private List<AvailabilitySlotResponse> slots;

    public String getBarberId() {
        return barberId;
    }

    public String getServiceId() {
        return serviceId;
    }

    public String getDate() {
        return date;
    }

    public String getTimezone() {
        return timezone;
    }

    public int getDurationMinutes() {
        return durationMinutes;
    }

    public int getSlotIntervalMinutes() {
        return slotIntervalMinutes;
    }

    public List<AvailabilitySlotResponse> getSlots() {
        if (slots == null) {
            return Collections.emptyList();
        }

        return Collections.unmodifiableList(slots);
    }

    public boolean isValidBarberId() {
        return isValidUuid(barberId);
    }

    public boolean isValidServiceId() {
        return isValidUuid(serviceId);
    }

    public boolean hasValidDate() {
        return isValidDate(date);
    }

    public boolean hasValidTimezone() {
        return EXPECTED_TIMEZONE.equals(timezone);
    }

    public boolean hasValidDuration() {
        return durationMinutes > 0;
    }

    public boolean hasValidSlotInterval() {
        return slotIntervalMinutes
                == EXPECTED_SLOT_INTERVAL_MINUTES;
    }

    public boolean hasValidMetadata() {
        return isValidBarberId()
                && isValidServiceId()
                && hasValidDate()
                && hasValidTimezone()
                && hasValidDuration()
                && hasValidSlotInterval();
    }

    public boolean hasValidSlots() {
        if (slots == null
                || !hasValidMetadata()) {
            return false;
        }

        for (AvailabilitySlotResponse slot : slots) {

            if (slot == null
                    || !slot.isValidFor(
                    date,
                    durationMinutes,
                    slotIntervalMinutes
            )) {
                return false;
            }
        }

        return true;
    }

    public boolean hasDuplicateSlots() {
        if (!hasValidSlots()) {
            return false;
        }

        Set<Integer> usedStartMinutes =
                new HashSet<>();

        for (AvailabilitySlotResponse slot : slots) {

            if (!usedStartMinutes.add(
                    slot.getStartMinutes()
            )) {
                return true;
            }
        }

        return false;
    }

    public boolean isValid() {
        return hasValidSlots()
                && !hasDuplicateSlots();
    }

    public boolean matchesQuery(
            String requestedBarberId,
            String requestedServiceId,
            String requestedDate
    ) {
        if (!isValid()
                || !isValidUuid(requestedBarberId)
                || !isValidUuid(requestedServiceId)
                || !isValidDate(requestedDate)) {
            return false;
        }

        return barberId.equalsIgnoreCase(
                requestedBarberId
        ) && serviceId.equalsIgnoreCase(
                requestedServiceId
        ) && date.equals(
                requestedDate
        );
    }

    public boolean hasAvailableSlots() {
        return isValid()
                && !slots.isEmpty();
    }

    public boolean isEmptyAvailability() {
        return isValid()
                && slots.isEmpty();
    }

    public int getSlotCount() {
        if (!isValid()) {
            return -1;
        }

        return slots.size();
    }

    public List<AvailabilitySlotResponse> getSortedSlots() {
        if (!isValid()) {
            return Collections.emptyList();
        }

        List<AvailabilitySlotResponse> sortedSlots =
                new ArrayList<>(slots);

        sortedSlots.sort(
                Comparator.comparingInt(
                        AvailabilitySlotResponse::getStartMinutes
                ).thenComparingInt(
                        AvailabilitySlotResponse::getEndMinutes
                )
        );

        return Collections.unmodifiableList(
                sortedSlots
        );
    }

    public AvailabilitySlotResponse getFirstAvailableSlot() {
        List<AvailabilitySlotResponse> sortedSlots =
                getSortedSlots();

        if (sortedSlots.isEmpty()) {
            return null;
        }

        return sortedSlots.get(0);
    }

    public AvailabilitySlotResponse getLastAvailableSlot() {
        List<AvailabilitySlotResponse> sortedSlots =
                getSortedSlots();

        if (sortedSlots.isEmpty()) {
            return null;
        }

        return sortedSlots.get(
                sortedSlots.size() - 1
        );
    }

    public AvailabilitySlotResponse findSlotByStartTime(
            String startTime
    ) {
        if (!isValid()
                || startTime == null) {
            return null;
        }

        for (AvailabilitySlotResponse slot : slots) {

            if (startTime.equals(
                    slot.getStartTime()
            )) {
                return slot;
            }
        }

        return null;
    }

    public List<AvailabilitySlotResponse> getUpcomingSlots(
            long currentTimestamp
    ) {
        if (!isValid()) {
            return Collections.emptyList();
        }

        List<AvailabilitySlotResponse> upcomingSlots =
                new ArrayList<>();

        for (AvailabilitySlotResponse slot
                : getSortedSlots()) {

            if (slot.isUpcoming(
                    currentTimestamp
            )) {
                upcomingSlots.add(slot);
            }
        }

        return Collections.unmodifiableList(
                upcomingSlots
        );
    }

    public int getUpcomingSlotCount(
            long currentTimestamp
    ) {
        if (!isValid()) {
            return -1;
        }

        return getUpcomingSlots(
                currentTimestamp
        ).size();
    }

    public static boolean isValidUuid(
            String value
    ) {
        return value != null
                && UUID_PATTERN.matcher(value).matches();
    }

    public static boolean isValidDate(
            String value
    ) {
        if (value == null
                || !DATE_PATTERN.matcher(value).matches()
                || value.startsWith("0000-")) {
            return false;
        }

        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        "yyyy-MM-dd",
                        Locale.US
                );

        formatter.setTimeZone(
                TimeZone.getTimeZone("UTC")
        );

        formatter.setLenient(false);

        ParsePosition position =
                new ParsePosition(0);

        Date parsedDate =
                formatter.parse(
                        value,
                        position
                );

        if (parsedDate == null
                || position.getIndex() != value.length()) {
            return false;
        }

        return value.equals(
                formatter.format(parsedDate)
        );
    }
}