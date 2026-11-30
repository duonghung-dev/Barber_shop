package com.example.barber_shop.data.remote.dto.response;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.annotations.SerializedName;

import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import java.util.regex.Pattern;

public final class ReviewResponse {

    public static final String STATUS_VISIBLE = "VISIBLE";

    public static final String STATUS_HIDDEN = "HIDDEN";

    public static final int MIN_RATING = 1;

    public static final int MAX_RATING = 5;

    public static final int MAX_COMMENT_LENGTH = 1000;

    public static final int MAX_MODERATION_REASON_LENGTH = 500;

    private static final Pattern UUID_PATTERN =
            Pattern.compile(
                    "^[0-9a-fA-F]{8}-"
                            + "[0-9a-fA-F]{4}-"
                            + "[0-9a-fA-F]{4}-"
                            + "[0-9a-fA-F]{4}-"
                            + "[0-9a-fA-F]{12}$"
            );

    private static final Pattern TIMESTAMP_PATTERN =
            Pattern.compile(
                    "^[0-9]{4}-[0-9]{2}-[0-9]{2}"
                            + "T[0-9]{2}:[0-9]{2}:[0-9]{2}"
                            + "\\.[0-9]{3}Z$"
            );

    @SerializedName("id")
    private final String id;

    @SerializedName("bookingId")
    private final String bookingId;

    @SerializedName("customerId")
    private final String customerId;

    @SerializedName("barberId")
    private final String barberId;

    @SerializedName("branchId")
    private final String branchId;

    @SerializedName("serviceId")
    private final String serviceId;

    @SerializedName("rating")
    private final int rating;

    @SerializedName("comment")
    private final String comment;

    @SerializedName("status")
    private final String status;

    @SerializedName("moderationReason")
    private final String moderationReason;

    @SerializedName("moderatedAt")
    private final String moderatedAt;

    @SerializedName("moderatedByUserId")
    private final String moderatedByUserId;

    @SerializedName("createdAt")
    private final String createdAt;

    @SerializedName("updatedAt")
    private final String updatedAt;

    private ReviewResponse(
            @NonNull JsonObject json
    ) {
        id = readRequiredString(
                json,
                "id"
        );

        bookingId = readRequiredString(
                json,
                "bookingId"
        );

        customerId = readRequiredString(
                json,
                "customerId"
        );

        barberId = readRequiredString(
                json,
                "barberId"
        );

        branchId = readRequiredString(
                json,
                "branchId"
        );

        serviceId = readRequiredString(
                json,
                "serviceId"
        );

        rating = readRequiredInteger(
                json,
                "rating"
        );

        comment = readNullableString(
                json,
                "comment"
        );

        status = readRequiredString(
                json,
                "status"
        );

        moderationReason = readNullableString(
                json,
                "moderationReason"
        );

        moderatedAt = readNullableString(
                json,
                "moderatedAt"
        );

        moderatedByUserId = readNullableString(
                json,
                "moderatedByUserId"
        );

        createdAt = readRequiredString(
                json,
                "createdAt"
        );

        updatedAt = readRequiredString(
                json,
                "updatedAt"
        );
    }

    @NonNull
    public String getId() {
        return id;
    }

    @NonNull
    public String getBookingId() {
        return bookingId;
    }

    @NonNull
    public String getCustomerId() {
        return customerId;
    }

    @NonNull
    public String getBarberId() {
        return barberId;
    }

    @NonNull
    public String getBranchId() {
        return branchId;
    }

    @NonNull
    public String getServiceId() {
        return serviceId;
    }

    public int getRating() {
        return rating;
    }

    @Nullable
    public String getComment() {
        return comment;
    }

    @NonNull
    public String getStatus() {
        return status;
    }

    @Nullable
    public String getModerationReason() {
        return moderationReason;
    }

    @Nullable
    public String getModeratedAt() {
        return moderatedAt;
    }

    @Nullable
    public String getModeratedByUserId() {
        return moderatedByUserId;
    }

    @NonNull
    public String getCreatedAt() {
        return createdAt;
    }

    @NonNull
    public String getUpdatedAt() {
        return updatedAt;
    }

    public boolean hasComment() {
        return comment != null
                && !comment.trim().isEmpty();
    }

    public boolean hasModerationReason() {
        return moderationReason != null
                && !moderationReason.trim().isEmpty();
    }

    public boolean hasModeratedAt() {
        return moderatedAt != null
                && getModeratedAtTimestamp() != null;
    }

    public boolean hasModeratedByUserId() {
        return isValidUuid(
                moderatedByUserId
        );
    }

    public boolean hasModerationInformation() {
        return hasModerationReason()
                || hasModeratedAt()
                || hasModeratedByUserId();
    }

    public boolean isVisible() {
        return STATUS_VISIBLE.equals(status);
    }

    public boolean isHidden() {
        return STATUS_HIDDEN.equals(status);
    }

    public boolean isFiveStar() {
        return rating == 5;
    }

    public boolean isFourStar() {
        return rating == 4;
    }

    public boolean isThreeStar() {
        return rating == 3;
    }

    public boolean isTwoStar() {
        return rating == 2;
    }

    public boolean isOneStar() {
        return rating == 1;
    }

    public boolean isLowRating() {
        return rating >= MIN_RATING
                && rating <= 2;
    }

    public boolean isPublicRating() {
        return isVisible()
                && hasValidRating();
    }

    public boolean matchesId(
            @Nullable String reviewId
    ) {
        return isValidUuid(id)
                && isValidUuid(reviewId)
                && id.equalsIgnoreCase(reviewId);
    }

    public boolean matchesBookingId(
            @Nullable String expectedBookingId
    ) {
        return isValidUuid(bookingId)
                && isValidUuid(expectedBookingId)
                && bookingId.equalsIgnoreCase(
                expectedBookingId
        );
    }

    public boolean belongsToBarber(
            @Nullable String expectedBarberId
    ) {
        return isValidUuid(barberId)
                && isValidUuid(expectedBarberId)
                && barberId.equalsIgnoreCase(
                expectedBarberId
        );
    }

    public boolean belongsToCustomer(
            @Nullable String expectedCustomerId
    ) {
        return isValidUuid(customerId)
                && isValidUuid(expectedCustomerId)
                && customerId.equalsIgnoreCase(
                expectedCustomerId
        );
    }

    public boolean matchesRating(
            int expectedRating
    ) {
        return expectedRating >= MIN_RATING
                && expectedRating <= MAX_RATING
                && rating == expectedRating;
    }

    public boolean matchesStatus(
            @Nullable String expectedStatus
    ) {
        return isValidStatus(expectedStatus)
                && expectedStatus.equals(status);
    }

    @Nullable
    public Long getCreatedAtTimestamp() {
        return parseTimestamp(createdAt);
    }

    @Nullable
    public Long getUpdatedAtTimestamp() {
        return parseTimestamp(updatedAt);
    }

    @Nullable
    public Long getModeratedAtTimestamp() {
        return parseTimestamp(moderatedAt);
    }

    public boolean hasValidId() {
        return isValidUuid(id);
    }

    public boolean hasValidBookingId() {
        return isValidUuid(bookingId);
    }

    public boolean hasValidCustomerId() {
        return isValidUuid(customerId);
    }

    public boolean hasValidBarberId() {
        return isValidUuid(barberId);
    }

    public boolean hasValidBranchId() {
        return isValidUuid(branchId);
    }

    public boolean hasValidServiceId() {
        return isValidUuid(serviceId);
    }

    public boolean hasValidRating() {
        return rating >= MIN_RATING
                && rating <= MAX_RATING;
    }

    public boolean hasValidComment() {
        return isValidOptionalText(
                comment,
                MAX_COMMENT_LENGTH
        );
    }

    public boolean hasValidStatus() {
        return isValidStatus(status);
    }

    public boolean hasValidModerationReason() {
        return isValidOptionalText(
                moderationReason,
                MAX_MODERATION_REASON_LENGTH
        );
    }

    public boolean hasValidModeratedAt() {
        return moderatedAt == null
                || getModeratedAtTimestamp() != null;
    }

    public boolean hasValidModeratedByUserId() {
        return moderatedByUserId == null
                || isValidUuid(
                moderatedByUserId
        );
    }

    public boolean hasValidCreatedAt() {
        return getCreatedAtTimestamp() != null;
    }

    public boolean hasValidUpdatedAt() {
        return getUpdatedAtTimestamp() != null;
    }

    public boolean hasValidIdentifiers() {
        return hasValidId()
                && hasValidBookingId()
                && hasValidCustomerId()
                && hasValidBarberId()
                && hasValidBranchId()
                && hasValidServiceId();
    }

    public boolean hasValidModerationInformation() {
        return hasValidModerationReason()
                && hasValidModeratedAt()
                && hasValidModeratedByUserId();
    }

    public boolean hasValidTimestamps() {
        return hasValidCreatedAt()
                && hasValidUpdatedAt()
                && hasValidModeratedAt();
    }

    public boolean isValid() {
        return hasValidIdentifiers()
                && hasValidRating()
                && hasValidComment()
                && hasValidStatus()
                && hasValidModerationInformation()
                && hasValidTimestamps();
    }

    public boolean isValidForBarber(
            @Nullable String expectedBarberId
    ) {
        return isValid()
                && belongsToBarber(
                expectedBarberId
        );
    }

    public boolean isValidForRequest(
            @Nullable String expectedBarberId,
            @Nullable String expectedReviewId
    ) {
        return isValidForBarber(
                expectedBarberId
        ) && matchesId(
                expectedReviewId
        );
    }

    @NonNull
    public String getStatusDisplayName() {

        if (isVisible()) {
            return "Công khai";
        }

        if (isHidden()) {
            return "Đã bị ẩn";
        }

        return "Không xác định";
    }

    @NonNull
    public String getRatingDisplayName() {

        switch (rating) {

            case 5:
                return "Rất hài lòng";

            case 4:
                return "Hài lòng";

            case 3:
                return "Bình thường";

            case 2:
                return "Không hài lòng";

            case 1:
                return "Rất không hài lòng";

            default:
                return "Không xác định";
        }
    }

    @NonNull
    public String getRatingDisplayText() {

        if (!hasValidRating()) {
            return "Chưa xác định";
        }

        return rating + "/5";
    }

    @NonNull
    public String getCommentDisplayText() {

        if (!hasComment()) {
            return "Khách hàng không để lại nhận xét.";
        }

        return comment;
    }

    @NonNull
    public static ReviewResponse fromJson(
            @Nullable JsonObject json
    ) {
        if (json == null) {

            throw new IllegalArgumentException(
                    "Dữ liệu đánh giá không tồn tại."
            );
        }

        ReviewResponse review =
                new ReviewResponse(json);

        if (!review.isValid()) {

            throw new IllegalArgumentException(
                    "Dữ liệu đánh giá không hợp lệ."
            );
        }

        return review;
    }

    public static boolean isValidUuid(
            @Nullable String value
    ) {
        return value != null
                && UUID_PATTERN.matcher(
                value
        ).matches();
    }

    public static boolean isValidStatus(
            @Nullable String value
    ) {
        return STATUS_VISIBLE.equals(value)
                || STATUS_HIDDEN.equals(value);
    }

    private static boolean isValidOptionalText(
            @Nullable String value,
            int maxLength
    ) {
        if (value == null) {
            return true;
        }

        return value.indexOf('\0') < 0
                && value.trim().length() <= maxLength;
    }

    @Nullable
    private static Long parseTimestamp(
            @Nullable String value
    ) {
        if (value == null
                || !TIMESTAMP_PATTERN.matcher(
                value
        ).matches()) {

            return null;
        }

        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
                        Locale.US
                );

        formatter.setLenient(false);

        formatter.setTimeZone(
                TimeZone.getTimeZone("UTC")
        );

        ParsePosition position =
                new ParsePosition(0);

        Date parsedDate =
                formatter.parse(
                        value,
                        position
                );

        if (parsedDate == null
                || position.getIndex()
                != value.length()) {

            return null;
        }

        return parsedDate.getTime();
    }

    @NonNull
    private static JsonElement readField(
            @NonNull JsonObject json,
            @NonNull String fieldName
    ) {
        if (!json.has(fieldName)) {

            throw new IllegalArgumentException(
                    "Thiếu thuộc tính đánh giá: "
                            + fieldName
            );
        }

        JsonElement element =
                json.get(fieldName);

        if (element == null) {

            throw new IllegalArgumentException(
                    "Không thể đọc thuộc tính đánh giá: "
                            + fieldName
            );
        }

        return element;
    }

    @NonNull
    private static String readRequiredString(
            @NonNull JsonObject json,
            @NonNull String fieldName
    ) {
        JsonElement element =
                readField(
                        json,
                        fieldName
                );

        if (!element.isJsonPrimitive()
                || !element.getAsJsonPrimitive()
                .isString()) {

            throw new IllegalArgumentException(
                    "Thuộc tính phải là chuỗi: "
                            + fieldName
            );
        }

        String value =
                element.getAsString();

        if (value.trim().isEmpty()) {

            throw new IllegalArgumentException(
                    "Thuộc tính không được để trống: "
                            + fieldName
            );
        }

        return value;
    }

    @Nullable
    private static String readNullableString(
            @NonNull JsonObject json,
            @NonNull String fieldName
    ) {
        JsonElement element =
                readField(
                        json,
                        fieldName
                );

        if (element.isJsonNull()) {
            return null;
        }

        if (!element.isJsonPrimitive()
                || !element.getAsJsonPrimitive()
                .isString()) {

            throw new IllegalArgumentException(
                    "Thuộc tính phải là chuỗi hoặc null: "
                            + fieldName
            );
        }

        return element.getAsString();
    }

    private static int readRequiredInteger(
            @NonNull JsonObject json,
            @NonNull String fieldName
    ) {
        JsonElement element =
                readField(
                        json,
                        fieldName
                );

        if (!element.isJsonPrimitive()
                || !element.getAsJsonPrimitive()
                .isNumber()) {

            throw new IllegalArgumentException(
                    "Thuộc tính phải là số nguyên: "
                            + fieldName
            );
        }

        try {

            return element.getAsBigDecimal()
                    .intValueExact();

        } catch (ArithmeticException
                 | NumberFormatException exception) {

            throw new IllegalArgumentException(
                    "Giá trị số nguyên không hợp lệ: "
                            + fieldName,
                    exception
            );
        }
    }
}
