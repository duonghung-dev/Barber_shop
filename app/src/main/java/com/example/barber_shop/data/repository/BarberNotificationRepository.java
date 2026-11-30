
package com.example.barber_shop.data.repository;

import android.content.Context;
import android.content.SharedPreferences;

import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.model.BarberNotification;
import com.example.barber_shop.data.model.Booking;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

public final class BarberNotificationRepository {

    private static final String PREF_NAME =
            "barber_update_barber_notifications";

    private static final String KEY_NOTIFICATIONS =
            "barber_notifications_json";

    private static final Object LOCK = new Object();

    private BarberNotificationRepository() {
    }

    public static final class NotificationResult {

        private final boolean success;
        private final String message;
        private final BarberNotification notification;
        private final int affectedCount;

        private NotificationResult(
                boolean success,
                String message,
                BarberNotification notification,
                int affectedCount
        ) {
            this.success = success;
            this.message = message;
            this.notification = notification;
            this.affectedCount = affectedCount;
        }

        public boolean isSuccess() {
            return success;
        }

        public String getMessage() {
            return message;
        }

        public BarberNotification getNotification() {
            return notification;
        }

        public int getAffectedCount() {
            return affectedCount;
        }

        private static NotificationResult success(
                String message,
                BarberNotification notification,
                int affectedCount
        ) {
            return new NotificationResult(
                    true,
                    message,
                    notification,
                    affectedCount
            );
        }

        private static NotificationResult failure(
                String message
        ) {
            return new NotificationResult(
                    false,
                    message,
                    null,
                    0
            );
        }
    }

    public static NotificationResult createNotification(
            Context context,
            String barberId,
            String bookingCode,
            String type,
            String title,
            String message
    ) {
        return createNotification(
                context,
                barberId,
                bookingCode,
                type,
                title,
                message,
                null
        );
    }

    public static NotificationResult createNotification(
            Context context,
            String barberId,
            String bookingCode,
            String type,
            String title,
            String message,
            String eventKey
    ) {
        if (context == null) {
            return NotificationResult.failure(
                    "Không thể truy cập dữ liệu ứng dụng."
            );
        }

        if (!isAdminSession(context)) {
            return NotificationResult.failure(
                    "Chỉ Admin mới có quyền tạo thông báo."
            );
        }

        String recipientId = normalizeRequired(
                barberId
        );

        String relatedBookingCode = normalizeOptional(
                bookingCode
        );

        String notificationType = normalizeRequired(
                type
        );

        String notificationTitle = normalizeRequired(
                title
        );

        String notificationMessage = normalizeRequired(
                message
        );

        String normalizedEventKey = normalizeOptional(
                eventKey
        );

        if (recipientId == null
                || notificationType == null
                || notificationTitle == null
                || notificationMessage == null) {
            return NotificationResult.failure(
                    "Thông tin thông báo chưa đầy đủ."
            );
        }

        if (!isValidType(notificationType)) {
            return NotificationResult.failure(
                    "Loại thông báo không hợp lệ."
            );
        }

        if (!BarberNotification.TYPE_GENERAL.equals(
                notificationType
        ) && relatedBookingCode.isEmpty()) {
            return NotificationResult.failure(
                    "Thông báo lịch hẹn phải có mã lịch hẹn."
            );
        }

        if (BarberRepository.findById(
                recipientId
        ) == null) {
            return NotificationResult.failure(
                    "Không tìm thấy hồ sơ Barber nhận thông báo."
            );
        }

        if (!relatedBookingCode.isEmpty()) {
            try {
                Booking booking =
                        BookingRepository.findByCode(
                                context,
                                relatedBookingCode
                        );

                if (booking == null
                        || !recipientId.equals(
                        booking.getBarberId()
                )) {
                    return NotificationResult.failure(
                            "Lịch hẹn không thuộc Barber nhận thông báo."
                    );
                }

            } catch (RuntimeException e) {
                return NotificationResult.failure(
                        "Không thể kiểm tra lịch hẹn liên quan."
                );
            }
        }

        synchronized (LOCK) {
            try {
                if (!isAdminSession(context)) {
                    return NotificationResult.failure(
                            "Phiên Admin không còn hợp lệ."
                    );
                }

                SharedPreferences preferences =
                        getPreferences(context);

                JSONArray notifications =
                        readArray(preferences);

                if (!normalizedEventKey.isEmpty()) {
                    for (int i = 0;
                         i < notifications.length();
                         i++) {

                        JSONObject item =
                                notifications.getJSONObject(i);

                        if (recipientId.equals(
                                item.getString("barberId")
                        ) && normalizedEventKey.equals(
                                item.optString(
                                        "eventKey",
                                        ""
                                )
                        )) {
                            return NotificationResult.success(
                                    "Thông báo cho sự kiện này đã tồn tại.",
                                    fromJson(item),
                                    0
                            );
                        }
                    }
                }

                BarberNotification notification =
                        new BarberNotification(
                                "BN-" + UUID.randomUUID(),
                                recipientId,
                                notificationType,
                                notificationTitle,
                                notificationMessage,
                                relatedBookingCode,
                                System.currentTimeMillis()
                        );

                notifications.put(
                        toJson(
                                notification,
                                normalizedEventKey
                        )
                );

                if (!saveArray(
                        preferences,
                        notifications
                )) {
                    return NotificationResult.failure(
                            "Không thể lưu thông báo."
                    );
                }

                return NotificationResult.success(
                        "Tạo thông báo thành công.",
                        notification,
                        1
                );

            } catch (JSONException
                     | IllegalArgumentException e) {
                return NotificationResult.failure(
                        "Dữ liệu thông báo không hợp lệ hoặc đã bị lỗi."
                );
            }
        }
    }

    public static List<BarberNotification>
    getNotificationsForBarber(
            Context context,
            String barberId
    ) {
        validateBarberReadAccess(
                context,
                barberId
        );

        String requestedBarberId =
                barberId.trim();

        synchronized (LOCK) {
            try {
                JSONArray notifications =
                        readArray(
                                getPreferences(context)
                        );

                List<BarberNotification> result =
                        new ArrayList<>();

                for (int i = 0;
                     i < notifications.length();
                     i++) {

                    BarberNotification notification =
                            fromJson(
                                    notifications.getJSONObject(i)
                            );

                    if (requestedBarberId.equals(
                            notification.getBarberId()
                    )) {
                        result.add(notification);
                    }
                }

                Collections.sort(
                        result,
                        (first, second) -> {
                            int byDate = Long.compare(
                                    second.getCreatedAtMillis(),
                                    first.getCreatedAtMillis()
                            );

                            if (byDate != 0) {
                                return byDate;
                            }

                            return second.getNotificationId()
                                    .compareTo(
                                            first.getNotificationId()
                                    );
                        }
                );

                return result;

            } catch (JSONException
                     | IllegalArgumentException e) {
                throw new IllegalStateException(
                        "Không thể đọc danh sách thông báo Barber.",
                        e
                );
            }
        }
    }

    public static List<BarberNotification>
    getUnreadNotificationsForBarber(
            Context context,
            String barberId
    ) {
        List<BarberNotification> all =
                getNotificationsForBarber(
                        context,
                        barberId
                );

        List<BarberNotification> unread =
                new ArrayList<>();

        for (BarberNotification notification : all) {
            if (!notification.isRead()) {
                unread.add(notification);
            }
        }

        return unread;
    }

    public static int getUnreadCount(
            Context context,
            String barberId
    ) {
        return getUnreadNotificationsForBarber(
                context,
                barberId
        ).size();
    }

    public static BarberNotification findById(
            Context context,
            String barberId,
            String notificationId
    ) {
        List<BarberNotification> notifications =
                getNotificationsForBarber(
                        context,
                        barberId
                );

        String requestedId = normalizeRequired(
                notificationId
        );

        if (requestedId == null) {
            return null;
        }

        for (BarberNotification notification
                : notifications) {

            if (requestedId.equals(
                    notification.getNotificationId()
            )) {
                return notification;
            }
        }

        return null;
    }

    public static NotificationResult markAsRead(
            Context context,
            String barberId,
            String notificationId
    ) {
        if (!hasBarberReadAccess(
                context,
                barberId
        )) {
            return NotificationResult.failure(
                    "Bạn không có quyền cập nhật thông báo này."
            );
        }

        String requestedBarberId =
                barberId.trim();

        String requestedNotificationId =
                normalizeRequired(notificationId);

        if (requestedNotificationId == null) {
            return NotificationResult.failure(
                    "Mã thông báo không hợp lệ."
            );
        }

        synchronized (LOCK) {
            try {
                if (!hasBarberReadAccess(
                        context,
                        requestedBarberId
                )) {
                    return NotificationResult.failure(
                            "Phiên Barber không còn hợp lệ."
                    );
                }

                SharedPreferences preferences =
                        getPreferences(context);

                JSONArray notifications =
                        readArray(preferences);

                for (int i = 0;
                     i < notifications.length();
                     i++) {

                    JSONObject item =
                            notifications.getJSONObject(i);

                    BarberNotification notification =
                            fromJson(item);

                    if (!requestedNotificationId.equals(
                            notification.getNotificationId()
                    ) || !requestedBarberId.equals(
                            notification.getBarberId()
                    )) {
                        continue;
                    }

                    if (notification.isRead()) {
                        return NotificationResult.success(
                                "Thông báo đã được đọc trước đó.",
                                notification,
                                0
                        );
                    }

                    BarberNotification updated =
                            notification.markAsRead();

                    item.put(
                            "read",
                            true
                    );

                    item.put(
                            "readAtMillis",
                            updated.getReadAtMillis()
                    );

                    if (!saveArray(
                            preferences,
                            notifications
                    )) {
                        return NotificationResult.failure(
                                "Không thể cập nhật trạng thái thông báo."
                        );
                    }

                    return NotificationResult.success(
                            "Đã đánh dấu thông báo là đã đọc.",
                            updated,
                            1
                    );
                }

                return NotificationResult.failure(
                        "Không tìm thấy thông báo cần cập nhật."
                );

            } catch (JSONException
                     | IllegalArgumentException e) {
                return NotificationResult.failure(
                        "Không thể cập nhật dữ liệu thông báo."
                );
            }
        }
    }

    public static NotificationResult markAllAsRead(
            Context context,
            String barberId
    ) {
        if (!hasBarberReadAccess(
                context,
                barberId
        )) {
            return NotificationResult.failure(
                    "Bạn không có quyền cập nhật thông báo."
            );
        }

        String requestedBarberId =
                barberId.trim();

        synchronized (LOCK) {
            try {
                if (!hasBarberReadAccess(
                        context,
                        requestedBarberId
                )) {
                    return NotificationResult.failure(
                            "Phiên Barber không còn hợp lệ."
                    );
                }

                SharedPreferences preferences =
                        getPreferences(context);

                JSONArray notifications =
                        readArray(preferences);

                int updatedCount = 0;
                long now = System.currentTimeMillis();

                for (int i = 0;
                     i < notifications.length();
                     i++) {

                    JSONObject item =
                            notifications.getJSONObject(i);

                    BarberNotification notification =
                            fromJson(item);

                    if (!requestedBarberId.equals(
                            notification.getBarberId()
                    ) || notification.isRead()) {
                        continue;
                    }

                    item.put(
                            "read",
                            true
                    );

                    item.put(
                            "readAtMillis",
                            Math.max(
                                    now,
                                    notification.getCreatedAtMillis()
                            )
                    );

                    updatedCount++;
                }

                if (updatedCount == 0) {
                    return NotificationResult.success(
                            "Không có thông báo chưa đọc.",
                            null,
                            0
                    );
                }

                if (!saveArray(
                        preferences,
                        notifications
                )) {
                    return NotificationResult.failure(
                            "Không thể đánh dấu tất cả thông báo đã đọc."
                    );
                }

                return NotificationResult.success(
                        "Đã đánh dấu tất cả thông báo là đã đọc.",
                        null,
                        updatedCount
                );

            } catch (JSONException
                     | IllegalArgumentException e) {
                return NotificationResult.failure(
                        "Không thể cập nhật danh sách thông báo."
                );
            }
        }
    }

    private static boolean isValidType(
            String type
    ) {
        return BarberNotification.TYPE_NEW_BOOKING.equals(type)
                || BarberNotification.TYPE_BOOKING_CANCELLED.equals(type)
                || BarberNotification.TYPE_BOOKING_RESCHEDULED.equals(type)
                || BarberNotification.TYPE_BOOKING_STATUS_CHANGED.equals(type)
                || BarberNotification.TYPE_GENERAL.equals(type);
    }

    private static boolean isAdminSession(
            Context context
    ) {
        SessionManager sessionManager =
                new SessionManager(context);

        return sessionManager.isAdmin()
                && normalizeRequired(
                sessionManager.getUserId()
        ) != null;
    }

    private static boolean hasBarberReadAccess(
            Context context,
            String barberId
    ) {
        if (context == null) {
            return false;
        }

        String requestedBarberId =
                normalizeRequired(barberId);

        if (requestedBarberId == null) {
            return false;
        }

        SessionManager sessionManager =
                new SessionManager(context);

        return sessionManager.isBarber()
                && requestedBarberId.equals(
                normalizeRequired(
                        sessionManager.getUserId()
                )
        );
    }

    private static void validateBarberReadAccess(
            Context context,
            String barberId
    ) {
        if (!hasBarberReadAccess(
                context,
                barberId
        )) {
            throw new SecurityException(
                    "Bạn không có quyền xem thông báo của Barber này."
            );
        }
    }

    private static String normalizeRequired(
            String value
    ) {
        if (value == null
                || value.trim().isEmpty()) {
            return null;
        }

        return value.trim();
    }

    private static String normalizeOptional(
            String value
    ) {
        return value == null
                ? ""
                : value.trim();
    }

    private static SharedPreferences getPreferences(
            Context context
    ) {
        return context
                .getApplicationContext()
                .getSharedPreferences(
                        PREF_NAME,
                        Context.MODE_PRIVATE
                );
    }

    private static JSONArray readArray(
            SharedPreferences preferences
    ) throws JSONException {
        String storedJson = preferences.getString(
                KEY_NOTIFICATIONS,
                "[]"
        );

        if (storedJson == null) {
            throw new JSONException(
                    "Dữ liệu thông báo không hợp lệ."
            );
        }

        return new JSONArray(storedJson);
    }

    private static boolean saveArray(
            SharedPreferences preferences,
            JSONArray notifications
    ) {
        return preferences.edit()
                .putString(
                        KEY_NOTIFICATIONS,
                        notifications.toString()
                )
                .commit();
    }

    private static JSONObject toJson(
            BarberNotification notification,
            String eventKey
    ) throws JSONException {
        JSONObject item = new JSONObject();

        item.put(
                "notificationId",
                notification.getNotificationId()
        );

        item.put(
                "barberId",
                notification.getBarberId()
        );

        item.put(
                "type",
                notification.getType()
        );

        item.put(
                "title",
                notification.getTitle()
        );

        item.put(
                "message",
                notification.getMessage()
        );

        item.put(
                "bookingCode",
                notification.getBookingCode()
        );

        item.put(
                "createdAtMillis",
                notification.getCreatedAtMillis()
        );

        item.put(
                "read",
                notification.isRead()
        );

        item.put(
                "readAtMillis",
                notification.getReadAtMillis()
        );

        item.put(
                "eventKey",
                eventKey
        );

        return item;
    }

    private static BarberNotification fromJson(
            JSONObject item
    ) throws JSONException {
        return new BarberNotification(
                item.getString("notificationId"),
                item.getString("barberId"),
                item.getString("type"),
                item.getString("title"),
                item.getString("message"),
                item.getString("bookingCode"),
                item.getLong("createdAtMillis"),
                item.getBoolean("read"),
                item.getLong("readAtMillis")
        );
    }
}
