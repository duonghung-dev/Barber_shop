package com.example.barber_shop.data.remote.dto.response;

import com.example.barber_shop.data.remote.dto.request.CreateRescheduleRequest;
import com.google.gson.annotations.SerializedName;

import java.util.Objects;
import java.util.regex.Pattern;

public class RescheduleResponse {

    public static final String STATUS_PENDING =
            "PENDING";

    public static final String STATUS_ACCEPTED =
            "ACCEPTED";

    public static final String STATUS_REJECTED =
            "REJECTED";

    public static final String STATUS_CANCELLED =
            "CANCELLED";

    private static final Pattern UUID_PATTERN =
            Pattern.compile(
                    "^[0-9a-fA-F]{8}"
                            + "-[0-9a-fA-F]{4}"
                            + "-[0-9a-fA-F]{4}"
                            + "-[0-9a-fA-F]{4}"
                            + "-[0-9a-fA-F]{12}$"
            );

    @SerializedName("id")
    private String id;

    @SerializedName("bookingId")
    private String bookingId;

    @SerializedName("barberId")
    private String barberId;

    @SerializedName("customerId")
    private String customerId;

    @SerializedName("originalStartAt")
    private String originalStartAt;

    @SerializedName("originalEndAt")
    private String originalEndAt;

    @SerializedName("proposedStartAt")
    private String proposedStartAt;

    @SerializedName("proposedEndAt")
    private String proposedEndAt;

    @SerializedName("reason")
    private String reason;

    @SerializedName("status")
    private String status;

    @SerializedName("decidedAt")
    private String decidedAt;

    @SerializedName("decidedByUserId")
    private String decidedByUserId;

    @SerializedName("createdAt")
    private String createdAt;

    @SerializedName("updatedAt")
    private String updatedAt;

    public String getId() {
        return id;
    }

    public String getBookingId() {
        return bookingId;
    }

    public String getBarberId() {
        return barberId;
    }

    public String getCustomerId() {
        return customerId;
    }

    public String getOriginalStartAt() {
        return originalStartAt;
    }

    public String getOriginalEndAt() {
        return originalEndAt;
    }

    public String getProposedStartAt() {
        return proposedStartAt;
    }

    public String getProposedEndAt() {
        return proposedEndAt;
    }

    public String getReason() {
        return reason;
    }

    public String getStatus() {
        return status;
    }

    public String getDecidedAt() {
        return decidedAt;
    }

    public String getDecidedByUserId() {
        return decidedByUserId;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public String getUpdatedAt() {
        return updatedAt;
    }

    public Long getOriginalStartTimestamp() {
        return CreateRescheduleRequest.parseIsoTimestamp(
                originalStartAt
        );
    }

    public Long getOriginalEndTimestamp() {
        return CreateRescheduleRequest.parseIsoTimestamp(
                originalEndAt
        );
    }

    public Long getProposedStartTimestamp() {
        return CreateRescheduleRequest.parseIsoTimestamp(
                proposedStartAt
        );
    }

    public Long getProposedEndTimestamp() {
        return CreateRescheduleRequest.parseIsoTimestamp(
                proposedEndAt
        );
    }

    public Long getCreatedTimestamp() {
        return CreateRescheduleRequest.parseIsoTimestamp(
                createdAt
        );
    }

    public Long getUpdatedTimestamp() {
        return CreateRescheduleRequest.parseIsoTimestamp(
                updatedAt
        );
    }

    public Long getDecidedTimestamp() {
        return CreateRescheduleRequest.parseIsoTimestamp(
                decidedAt
        );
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

    public boolean isResolved() {
        return isAccepted()
                || isRejected()
                || isCancelled();
    }

    public boolean hasReason() {
        return CreateRescheduleRequest.normalizeReason(
                reason
        ) != null;
    }

    public boolean hasValidReason() {
        if (reason == null) {
            return true;
        }

        if (reason.indexOf('\0') >= 0) {
            return false;
        }

        String normalized =
                CreateRescheduleRequest.normalizeReason(
                        reason
                );

        return normalized == null
                || normalized.length()
                <= CreateRescheduleRequest.MAX_REASON_LENGTH;
    }

    public boolean hasDecisionTime() {
        return getDecidedTimestamp() != null;
    }

    public boolean hasDecisionUser() {
        return isValidUuid(
                decidedByUserId
        );
    }

    public boolean hasValidOriginalTimeRange() {
        Long start =
                getOriginalStartTimestamp();

        Long end =
                getOriginalEndTimestamp();

        return start != null
                && end != null
                && start < end;
    }

    public boolean hasValidProposedTimeRange() {
        Long start =
                getProposedStartTimestamp();

        Long end =
                getProposedEndTimestamp();

        return start != null
                && end != null
                && start < end;
    }

    public boolean hasDifferentTimeRange() {
        if (!hasValidOriginalTimeRange()
                || !hasValidProposedTimeRange()) {
            return false;
        }

        return !Objects.equals(
                getOriginalStartTimestamp(),
                getProposedStartTimestamp()
        ) || !Objects.equals(
                getOriginalEndTimestamp(),
                getProposedEndTimestamp()
        );
    }

    public long getOriginalDurationMillis() {
        Long start =
                getOriginalStartTimestamp();

        Long end =
                getOriginalEndTimestamp();

        if (start == null
                || end == null
                || start >= end) {
            return -1L;
        }

        return end - start;
    }

    public long getProposedDurationMillis() {
        Long start =
                getProposedStartTimestamp();

        Long end =
                getProposedEndTimestamp();

        if (start == null
                || end == null
                || start >= end) {
            return -1L;
        }

        return end - start;
    }

    public long getOriginalDurationMinutes() {
        long duration =
                getOriginalDurationMillis();

        return duration < 0
                ? -1L
                : duration / 60000L;
    }

    public long getProposedDurationMinutes() {
        long duration =
                getProposedDurationMillis();

        return duration < 0
                ? -1L
                : duration / 60000L;
    }

    public boolean isOriginalTimeUpcoming(
            long currentTimestamp
    ) {
        Long start =
                getOriginalStartTimestamp();

        return start != null
                && start > currentTimestamp;
    }

    public boolean isProposedTimeUpcoming(
            long currentTimestamp
    ) {
        Long start =
                getProposedStartTimestamp();

        return start != null
                && start > currentTimestamp;
    }

    public boolean belongsToBarber(
            String expectedBarberId
    ) {
        return sameId(
                barberId,
                expectedBarberId
        );
    }

    public boolean belongsToBooking(
            String expectedBookingId
    ) {
        return sameId(
                bookingId,
                expectedBookingId
        );
    }

    public boolean belongsToCustomer(
            String expectedCustomerId
    ) {
        return sameId(
                customerId,
                expectedCustomerId
        );
    }

    public boolean matchesStatus(
            String expectedStatus
    ) {
        return expectedStatus == null
                || expectedStatus.equals(status);
    }

    public boolean matchesProposedTime(
            long expectedStartTimestamp,
            long expectedEndTimestamp
    ) {
        Long start =
                getProposedStartTimestamp();

        Long end =
                getProposedEndTimestamp();

        return start != null
                && end != null
                && start == expectedStartTimestamp
                && end == expectedEndTimestamp;
    }

    public boolean matchesCreationRequest(
            CreateRescheduleRequest request
    ) {
        if (request == null
                || !request.isValid()
                || !isValid()) {
            return false;
        }

        return Objects.equals(
                getProposedStartTimestamp(),
                request.getProposedStartTimestamp()
        ) && Objects.equals(
                CreateRescheduleRequest.normalizeReason(
                        reason
                ),
                request.getReason()
        );
    }

    public boolean hasValidDecisionInformation() {
        if (!isValidStatus(status)) {
            return false;
        }

        if (isPending()) {

            return decidedAt == null
                    && decidedByUserId == null;
        }

        if (!hasDecisionTime()) {
            return false;
        }

        if (isCancelled()) {

            return decidedByUserId == null
                    || isValidUuid(
                    decidedByUserId
            );
        }

        return hasDecisionUser();
    }

    public boolean isValid() {
        return isValidUuid(id)
                && isValidUuid(bookingId)
                && isValidUuid(barberId)
                && isValidUuid(customerId)
                && hasValidOriginalTimeRange()
                && hasValidProposedTimeRange()
                && hasDifferentTimeRange()
                && hasValidReason()
                && isValidStatus(status)
                && hasValidDecisionInformation()
                && getCreatedTimestamp() != null
                && getUpdatedTimestamp() != null;
    }

    public boolean isValidForBarber(
            String expectedBarberId
    ) {
        return isValid()
                && isValidUuid(
                expectedBarberId
        )
                && belongsToBarber(
                expectedBarberId
        );
    }

    public static boolean isValidStatus(
            String value
    ) {
        return STATUS_PENDING.equals(value)
                || STATUS_ACCEPTED.equals(value)
                || STATUS_REJECTED.equals(value)
                || STATUS_CANCELLED.equals(value);
    }

    public static boolean isValidUuid(
            String value
    ) {
        return value != null
                && UUID_PATTERN.matcher(value).matches();
    }

    private static boolean sameId(
            String first,
            String second
    ) {
        return first != null
                && second != null
                && first.equalsIgnoreCase(second);
    }
}