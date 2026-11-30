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

public class NotificationResponse {

    public static final String STATUS_UNREAD = "UNREAD";
    public static final String STATUS_READ = "READ";

    public static final String TYPE_BOOKING_CREATED =
            "BOOKING_CREATED";

    public static final String TYPE_BOOKING_CONFIRMED =
            "BOOKING_CONFIRMED";

    public static final String TYPE_BOOKING_CANCELLED =
            "BOOKING_CANCELLED";

    public static final String TYPE_BOOKING_COMPLETED =
            "BOOKING_COMPLETED";

    public static final String TYPE_RESCHEDULE_REQUESTED =
            "RESCHEDULE_REQUESTED";

    public static final String TYPE_RESCHEDULE_ACCEPTED =
            "RESCHEDULE_ACCEPTED";

    public static final String TYPE_RESCHEDULE_REJECTED =
            "RESCHEDULE_REJECTED";

    public static final String REFERENCE_TYPE_BOOKING =
            "BOOKING";

    public static final String REFERENCE_TYPE_RESCHEDULE =
            "RESCHEDULE";

    private static final int MAX_TITLE_LENGTH = 255;

    private static final Pattern UUID_PATTERN =
            Pattern.compile(
                    "^[0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}$"
            );

    private static final Pattern TIMESTAMP_PATTERN =
            Pattern.compile(
                    "^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}\\.\\d{3}Z$"
            );

    @SerializedName("id")
    private String id;

    @SerializedName("recipientUserId")
    private String recipientUserId;

    @SerializedName("type")
    private String type;

    @SerializedName("title")
    private String title;

    @SerializedName("message")
    private String message;

    @SerializedName("referenceType")
    private String referenceType;

    @SerializedName("referenceId")
    private String referenceId;

    @SerializedName("status")
    private String status;

    @SerializedName("readAt")
    private String readAt;

    @SerializedName("createdAt")
    private String createdAt;

    @SerializedName("updatedAt")
    private String updatedAt;

    public String getId() {
        return id;
    }

    public String getRecipientUserId() {
        return recipientUserId;
    }

    public String getType() {
        return type;
    }

    public String getTitle() {
        return title;
    }

    public String getMessage() {
        return message;
    }

    public String getReferenceType() {
        return referenceType;
    }

    public String getReferenceId() {
        return referenceId;
    }

    public String getStatus() {
        return status;
    }

    @Nullable
    public String getReadAt() {
        return readAt;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public String getUpdatedAt() {
        return updatedAt;
    }

    public boolean isUnread() {
        return STATUS_UNREAD.equals(status);
    }

    public boolean isRead() {
        return STATUS_READ.equals(status);
    }

    public boolean isBookingCreated() {
        return TYPE_BOOKING_CREATED.equals(type);
    }

    public boolean isBookingConfirmed() {
        return TYPE_BOOKING_CONFIRMED.equals(type);
    }

    public boolean isBookingCancelled() {
        return TYPE_BOOKING_CANCELLED.equals(type);
    }

    public boolean isBookingCompleted() {
        return TYPE_BOOKING_COMPLETED.equals(type);
    }

    public boolean isRescheduleRequested() {
        return TYPE_RESCHEDULE_REQUESTED.equals(type);
    }

    public boolean isRescheduleAccepted() {
        return TYPE_RESCHEDULE_ACCEPTED.equals(type);
    }

    public boolean isRescheduleRejected() {
        return TYPE_RESCHEDULE_REJECTED.equals(type);
    }

    public boolean isBookingNotification() {
        return isBookingCreated()
                || isBookingConfirmed()
                || isBookingCancelled()
                || isBookingCompleted();
    }

    public boolean isRescheduleNotification() {
        return isRescheduleRequested()
                || isRescheduleAccepted()
                || isRescheduleRejected();
    }

    public boolean isBookingReference() {
        return REFERENCE_TYPE_BOOKING.equals(
                referenceType
        );
    }

    public boolean isRescheduleReference() {
        return REFERENCE_TYPE_RESCHEDULE.equals(
                referenceType
        );
    }

    public boolean hasReference() {
        return isValidUuid(referenceId)
                && (isBookingReference()
                || isRescheduleReference());
    }

    @Nullable
    public String getBookingId() {

        if (isBookingNotification()
                && isBookingReference()
                && isValidUuid(referenceId)) {

            return referenceId;
        }

        return null;
    }

    @Nullable
    public String getRescheduleRequestId() {

        if (isRescheduleNotification()
                && isRescheduleReference()
                && isValidUuid(referenceId)) {

            return referenceId;
        }

        return null;
    }

    public boolean hasValidId() {
        return isValidUuid(id);
    }

    public boolean hasValidRecipientUserId() {
        return isValidUuid(recipientUserId);
    }

    public boolean belongsToUser(
            @Nullable String userId
    ) {
        return hasValidRecipientUserId()
                && isValidUuid(userId)
                && recipientUserId.equalsIgnoreCase(
                userId
        );
    }

    public boolean matchesId(
            @Nullable String notificationId
    ) {
        return hasValidId()
                && isValidUuid(notificationId)
                && id.equalsIgnoreCase(notificationId);
    }

    public boolean hasValidType() {
        return isBookingNotification()
                || isRescheduleNotification();
    }

    public boolean hasValidStatus() {
        return isUnread() || isRead();
    }

    public boolean hasValidTitle() {
        return hasRequiredText(title)
                && title.trim().length()
                <= MAX_TITLE_LENGTH;
    }

    public boolean hasValidMessage() {
        return hasRequiredText(message);
    }

    public boolean hasValidReference() {

        if (!hasReference()) {
            return false;
        }

        if (isBookingNotification()) {
            return isBookingReference();
        }

        if (isRescheduleNotification()) {
            return isRescheduleReference();
        }

        return false;
    }

    public boolean hasReadAt() {
        return readAt != null
                && !readAt.trim().isEmpty();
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
    public Long getReadAtTimestamp() {
        return parseTimestamp(readAt);
    }

    public boolean hasValidCreatedAt() {
        return getCreatedAtTimestamp() != null;
    }

    public boolean hasValidUpdatedAt() {
        return getUpdatedAtTimestamp() != null;
    }

    public boolean hasValidReadStatus() {

        if (isUnread()) {
            return readAt == null;
        }

        if (isRead()) {
            return getReadAtTimestamp() != null;
        }

        return false;
    }

    public boolean hasValidTimestamps() {
        return hasValidCreatedAt()
                && hasValidUpdatedAt()
                && hasValidReadStatus();
    }

    public boolean isValid() {
        return hasValidId()
                && hasValidRecipientUserId()
                && hasValidType()
                && hasValidStatus()
                && hasValidTitle()
                && hasValidMessage()
                && hasValidReference()
                && hasValidTimestamps();
    }

    public boolean isValidForUser(
            @Nullable String userId
    ) {
        return isValid()
                && belongsToUser(userId);
    }

    public boolean isValidForRequest(
            @Nullable String userId,
            @Nullable String notificationId
    ) {
        return isValidForUser(userId)
                && matchesId(notificationId);
    }

    @NonNull
    public String getStatusDisplayName() {

        if (isRead()) {
            return "Đã đọc";
        }

        if (isUnread()) {
            return "Chưa đọc";
        }

        return "Không xác định";
    }

    @NonNull
    public String getTypeDisplayName() {

        if (type == null) {
            return "Thông báo";
        }

        switch (type) {

            case TYPE_BOOKING_CREATED:
                return "Lịch hẹn mới";

            case TYPE_BOOKING_CONFIRMED:
                return "Xác nhận lịch hẹn";

            case TYPE_BOOKING_CANCELLED:
                return "Hủy lịch hẹn";

            case TYPE_BOOKING_COMPLETED:
                return "Hoàn thành lịch hẹn";

            case TYPE_RESCHEDULE_REQUESTED:
                return "Đề xuất đổi lịch";

            case TYPE_RESCHEDULE_ACCEPTED:
                return "Chấp nhận đổi lịch";

            case TYPE_RESCHEDULE_REJECTED:
                return "Từ chối đổi lịch";

            default:
                return "Thông báo";
        }
    }

    @NonNull
    public String getReferenceTypeDisplayName() {

        if (isBookingReference()) {
            return "Lịch hẹn";
        }

        if (isRescheduleReference()) {
            return "Đề xuất đổi lịch";
        }

        return "Không xác định";
    }

    @NonNull
    public static NotificationResponse fromJson(
            @NonNull JsonObject json
    ) {
        if (json == null) {

            throw new IllegalArgumentException(
                    "Dữ liệu thông báo không được để trống."
            );
        }

        NotificationResponse notification =
                new NotificationResponse();

        notification.id =
                readRequiredString(json, "id");

        notification.recipientUserId =
                readRequiredString(
                        json,
                        "recipientUserId"
                );

        notification.type =
                readRequiredString(json, "type");

        notification.title =
                readRequiredString(json, "title");

        notification.message =
                readRequiredString(json, "message");

        notification.referenceType =
                readRequiredString(
                        json,
                        "referenceType"
                );

        notification.referenceId =
                readRequiredString(
                        json,
                        "referenceId"
                );

        notification.status =
                readRequiredString(json, "status");

        notification.readAt =
                readNullableString(json, "readAt");

        notification.createdAt =
                readRequiredString(
                        json,
                        "createdAt"
                );

        notification.updatedAt =
                readRequiredString(
                        json,
                        "updatedAt"
                );

        if (!notification.isValid()) {

            throw new IllegalArgumentException(
                    "Dữ liệu thông báo từ Backend không hợp lệ."
            );
        }

        return notification;
    }

    public static boolean isValidUuid(
            @Nullable String value
    ) {
        return value != null
                && UUID_PATTERN.matcher(value).matches();
    }

    private static boolean hasRequiredText(
            @Nullable String value
    ) {
        return value != null
                && !value.trim().isEmpty()
                && value.indexOf('\0') < 0;
    }

    @NonNull
    private static String readRequiredString(
            @NonNull JsonObject json,
            @NonNull String fieldName
    ) {
        JsonElement element =
                json.get(fieldName);

        if (element == null
                || element.isJsonNull()
                || !element.isJsonPrimitive()
                || !element.getAsJsonPrimitive().isString()) {

            throw new IllegalArgumentException(
                    "Thuộc tính "
                            + fieldName
                            + " không hợp lệ."
            );
        }

        return element.getAsString();
    }

    @Nullable
    private static String readNullableString(
            @NonNull JsonObject json,
            @NonNull String fieldName
    ) {
        if (!json.has(fieldName)) {

            throw new IllegalArgumentException(
                    "Thiếu thuộc tính "
                            + fieldName
                            + "."
            );
        }

        JsonElement element =
                json.get(fieldName);

        if (element == null
                || element.isJsonNull()) {

            return null;
        }

        if (!element.isJsonPrimitive()
                || !element.getAsJsonPrimitive().isString()) {

            throw new IllegalArgumentException(
                    "Thuộc tính "
                            + fieldName
                            + " không hợp lệ."
            );
        }

        return element.getAsString();
    }

    @Nullable
    private static Long parseTimestamp(
            @Nullable String value
    ) {
        if (value == null
                || !TIMESTAMP_PATTERN
                .matcher(value)
                .matches()) {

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
                || position.getErrorIndex() >= 0
                || position.getIndex() != value.length()) {

            return null;
        }

        if (!value.equals(
                formatter.format(parsedDate)
        )) {

            return null;
        }

        return parsedDate.getTime();
    }
}