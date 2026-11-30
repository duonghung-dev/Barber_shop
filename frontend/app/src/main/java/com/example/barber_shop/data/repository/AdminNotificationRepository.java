
package com.example.barber_shop.data.repository;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.model.AdminNotification;
import com.example.barber_shop.data.model.Booking;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

public final class AdminNotificationRepository {

    private static final String PREF_NAME =
            "barber_update_admin_notifications";

    private static final String KEY_EVENTS =
            "admin_notification_events_json";

    private static final String KEY_READ_PREFIX =
            "admin_notification_read_";

    private static final Object LOCK = new Object();

    private AdminNotificationRepository() {
    }

    public static final class NotificationResult {

        private final boolean success;
        private final String message;
        private final AdminNotification notification;
        private final int affectedCount;

        private NotificationResult(
                boolean success,
                String message,
                AdminNotification notification,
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

        @Nullable
        public AdminNotification getNotification() {
            return notification;
        }

        public int getAffectedCount() {
            return affectedCount;
        }

        private static NotificationResult success(
                String message,
                AdminNotification notification,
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

    public static NotificationResult publishSystemEvent(
            Context context,
            String type,
            String title,
            String message,
            String relatedEntityType,
            String relatedEntityId
    ) {
        return publishSystemEvent(
                context,
                type,
                title,
                message,
                relatedEntityType,
                relatedEntityId,
                null
        );
    }

    public static NotificationResult publishSystemEvent(
            Context context,
            String type,
            String title,
            String message,
            String relatedEntityType,
            String relatedEntityId,
            String eventKey
    ) {
        if (context == null) {
            return NotificationResult.failure(
                    "Không thể truy cập dữ liệu ứng dụng."
            );
        }

        String normalizedType = normalize(type);
        String normalizedTitle = normalize(title);
        String normalizedMessage = normalize(message);

        String normalizedRelatedType =
                normalize(relatedEntityType);

        String normalizedRelatedId =
                normalize(relatedEntityId);

        String normalizedEventKey =
                normalize(eventKey);

        if (normalizedType.isEmpty()
                || normalizedTitle.isEmpty()
                || normalizedMessage.isEmpty()
                || normalizedRelatedType.isEmpty()) {
            return NotificationResult.failure(
                    "Thông tin sự kiện chưa đầy đủ."
            );
        }

        if (!AdminNotification.isValidType(
                normalizedType
        )) {
            return NotificationResult.failure(
                    "Loại thông báo không hợp lệ."
            );
        }

        if (!AdminNotification.isValidRelatedEntityType(
                normalizedRelatedType
        )) {
            return NotificationResult.failure(
                    "Loại đối tượng liên quan không hợp lệ."
            );
        }

        if (!isValidEventRelation(
                normalizedType,
                normalizedRelatedType,
                normalizedRelatedId
        )) {
            return NotificationResult.failure(
                    "Đối tượng liên quan không phù hợp với sự kiện."
            );
        }

        try {
            if (!hasEventPublishAccess(
                    context,
                    normalizedType,
                    normalizedRelatedType,
                    normalizedRelatedId
            )) {
                return NotificationResult.failure(
                        "Bạn không có quyền ghi nhận sự kiện này."
                );
            }
        } catch (RuntimeException exception) {
            return NotificationResult.failure(
                    "Không thể xác minh sự kiện liên quan."
            );
        }

        synchronized (LOCK) {
            try {
                if (!hasEventPublishAccess(
                        context,
                        normalizedType,
                        normalizedRelatedType,
                        normalizedRelatedId
                )) {
                    return NotificationResult.failure(
                            "Phiên đăng nhập không còn hợp lệ."
                    );
                }

                SharedPreferences preferences =
                        getPreferences(context);

                JSONArray events =
                        readEvents(preferences);

                if (!normalizedEventKey.isEmpty()) {
                    for (int i = 0; i < events.length(); i++) {
                        JSONObject existing =
                                events.getJSONObject(i);

                        boolean sameEvent =
                                normalizedEventKey.equals(
                                        existing.optString(
                                                "eventKey",
                                                ""
                                        )
                                )
                                        && normalizedType.equals(
                                        existing.getString("type")
                                )
                                        && normalizedRelatedType.equals(
                                        existing.getString(
                                                "relatedEntityType"
                                        )
                                )
                                        && normalizedRelatedId.equals(
                                        existing.getString(
                                                "relatedEntityId"
                                        )
                                );

                        if (sameEvent) {
                            return NotificationResult.success(
                                    "Sự kiện đã được ghi nhận trước đó.",
                                    null,
                                    0
                            );
                        }
                    }
                }

                String eventId = UUID.randomUUID().toString();

                long createdAtMillis =
                        System.currentTimeMillis();

                JSONObject event = new JSONObject();

                event.put(
                        "eventId",
                        eventId
                );

                event.put(
                        "type",
                        normalizedType
                );

                event.put(
                        "title",
                        normalizedTitle
                );

                event.put(
                        "message",
                        normalizedMessage
                );

                event.put(
                        "relatedEntityType",
                        normalizedRelatedType
                );

                event.put(
                        "relatedEntityId",
                        normalizedRelatedId
                );

                event.put(
                        "eventKey",
                        normalizedEventKey
                );

                event.put(
                        "createdAtMillis",
                        createdAtMillis
                );

                events.put(event);

                if (!saveEvents(
                        preferences,
                        events
                )) {
                    return NotificationResult.failure(
                            "Không thể lưu sự kiện thông báo."
                    );
                }

                return NotificationResult.success(
                        "Đã ghi nhận sự kiện thông báo.",
                        null,
                        1
                );

            } catch (JSONException
                     | IllegalArgumentException exception) {
                return NotificationResult.failure(
                        "Không thể xử lý dữ liệu sự kiện thông báo."
                );

            } catch (RuntimeException exception) {
                return NotificationResult.failure(
                        "Không thể ghi nhận sự kiện thông báo."
                );
            }
        }
    }

    @NonNull
    public static List<AdminNotification> getNotificationsForAdmin(
            Context context
    ) {
        String adminId = requireAdminSession(context);

        synchronized (LOCK) {
            requireSameAdminSession(
                    context,
                    adminId
            );

            try {
                SharedPreferences preferences =
                        getPreferences(context);

                JSONArray events =
                        readEvents(preferences);

                JSONObject readStates =
                        readStates(
                                preferences,
                                adminId
                        );

                List<AdminNotification> result =
                        new ArrayList<>();

                for (int i = 0; i < events.length(); i++) {
                    JSONObject event =
                            events.getJSONObject(i);

                    String eventId =
                            event.getString("eventId");

                    long readAtMillis =
                            readStates.optLong(
                                    eventId,
                                    0L
                            );

                    AdminNotification notification =
                            fromEvent(
                                    event,
                                    adminId,
                                    readAtMillis
                            );

                    result.add(notification);
                }

                Collections.sort(
                        result,
                        (first, second) -> {
                            int byCreatedAt = Long.compare(
                                    second.getCreatedAtMillis(),
                                    first.getCreatedAtMillis()
                            );

                            if (byCreatedAt != 0) {
                                return byCreatedAt;
                            }

                            return second.getNotificationId()
                                    .compareTo(
                                            first.getNotificationId()
                                    );
                        }
                );

                requireSameAdminSession(
                        context,
                        adminId
                );

                return result;

            } catch (JSONException
                     | IllegalArgumentException exception) {
                throw new IllegalStateException(
                        "Không thể đọc danh sách thông báo Admin.",
                        exception
                );
            }
        }
    }

    @NonNull
    public static List<AdminNotification>
    getUnreadNotificationsForAdmin(
            Context context
    ) {
        List<AdminNotification> all =
                getNotificationsForAdmin(context);

        List<AdminNotification> unread =
                new ArrayList<>();

        for (AdminNotification notification : all) {
            if (!notification.isRead()) {
                unread.add(notification);
            }
        }

        return unread;
    }

    public static int getUnreadCountForAdmin(
            Context context
    ) {
        return getUnreadNotificationsForAdmin(
                context
        ).size();
    }

    @Nullable
    public static AdminNotification findNotificationForAdminById(
            Context context,
            String notificationId
    ) {
        List<AdminNotification> notifications =
                getNotificationsForAdmin(context);

        String requestedId =
                normalize(notificationId);

        if (requestedId.isEmpty()) {
            return null;
        }

        for (AdminNotification notification : notifications) {
            if (requestedId.equals(
                    notification.getNotificationId()
            )) {
                return notification;
            }
        }

        return null;
    }

    public static NotificationResult markAsReadForAdmin(
            Context context,
            String notificationId
    ) {
        String adminId = requireAdminSession(context);

        String requestedId =
                normalize(notificationId);

        if (requestedId.isEmpty()) {
            return NotificationResult.failure(
                    "Mã thông báo không hợp lệ."
            );
        }

        synchronized (LOCK) {
            requireSameAdminSession(
                    context,
                    adminId
            );

            try {
                SharedPreferences preferences =
                        getPreferences(context);

                JSONArray events =
                        readEvents(preferences);

                JSONObject readStates =
                        readStates(
                                preferences,
                                adminId
                        );

                for (int i = 0; i < events.length(); i++) {
                    JSONObject event =
                            events.getJSONObject(i);

                    String eventId =
                            event.getString("eventId");

                    String currentNotificationId =
                            "AN-" + eventId;

                    if (!requestedId.equals(
                            currentNotificationId
                    )) {
                        continue;
                    }

                    long existingReadAt =
                            readStates.optLong(
                                    eventId,
                                    0L
                            );

                    if (existingReadAt > 0L) {
                        AdminNotification existing =
                                fromEvent(
                                        event,
                                        adminId,
                                        existingReadAt
                                );

                        return NotificationResult.success(
                                "Thông báo đã được đọc trước đó.",
                                existing,
                                0
                        );
                    }

                    long readAtMillis = Math.max(
                            System.currentTimeMillis(),
                            event.getLong("createdAtMillis")
                    );

                    readStates.put(
                            eventId,
                            readAtMillis
                    );

                    requireSameAdminSession(
                            context,
                            adminId
                    );

                    if (!saveReadStates(
                            preferences,
                            adminId,
                            readStates
                    )) {
                        return NotificationResult.failure(
                                "Không thể lưu trạng thái đã đọc."
                        );
                    }

                    AdminNotification updated =
                            fromEvent(
                                    event,
                                    adminId,
                                    readAtMillis
                            );

                    return NotificationResult.success(
                            "Đã đánh dấu thông báo là đã đọc.",
                            updated,
                            1
                    );
                }

                return NotificationResult.failure(
                        "Không tìm thấy thông báo."
                );

            } catch (JSONException
                     | IllegalArgumentException exception) {
                return NotificationResult.failure(
                        "Không thể cập nhật thông báo Admin."
                );
            }
        }
    }

    public static NotificationResult markAllAsReadForAdmin(
            Context context
    ) {
        String adminId = requireAdminSession(context);

        synchronized (LOCK) {
            requireSameAdminSession(
                    context,
                    adminId
            );

            try {
                SharedPreferences preferences =
                        getPreferences(context);

                JSONArray events =
                        readEvents(preferences);

                JSONObject readStates =
                        readStates(
                                preferences,
                                adminId
                        );

                int updatedCount = 0;

                long now = System.currentTimeMillis();

                for (int i = 0; i < events.length(); i++) {
                    JSONObject event =
                            events.getJSONObject(i);

                    String eventId =
                            event.getString("eventId");

                    long existingReadAt =
                            readStates.optLong(
                                    eventId,
                                    0L
                            );

                    if (existingReadAt > 0L) {
                        continue;
                    }

                    long readAtMillis = Math.max(
                            now,
                            event.getLong("createdAtMillis")
                    );

                    readStates.put(
                            eventId,
                            readAtMillis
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

                requireSameAdminSession(
                        context,
                        adminId
                );

                if (!saveReadStates(
                        preferences,
                        adminId,
                        readStates
                )) {
                    return NotificationResult.failure(
                            "Không thể cập nhật danh sách thông báo."
                    );
                }

                return NotificationResult.success(
                        "Đã đánh dấu tất cả thông báo là đã đọc.",
                        null,
                        updatedCount
                );

            } catch (JSONException
                     | IllegalArgumentException exception) {
                return NotificationResult.failure(
                        "Không thể cập nhật trạng thái thông báo."
                );
            }
        }
    }

    private static boolean isValidEventRelation(
            String type,
            String relatedEntityType,
            String relatedEntityId
    ) {
        boolean hasId = !relatedEntityId.isEmpty();

        if (AdminNotification.RELATED_TYPE_NONE.equals(
                relatedEntityType
        )) {
            if (hasId) {
                return false;
            }
        } else if (!hasId) {
            return false;
        }

        if (AdminNotification.TYPE_BOOKING_CREATED.equals(type)
                || AdminNotification.TYPE_BOOKING_CANCELLED.equals(type)
                || AdminNotification.TYPE_BOOKING_STATUS_CHANGED.equals(type)) {
            return AdminNotification.RELATED_TYPE_BOOKING.equals(
                    relatedEntityType
            );
        }

        if (AdminNotification.TYPE_RESCHEDULE_REQUEST.equals(type)
                || AdminNotification.TYPE_RESCHEDULE_RESULT.equals(type)) {
            return AdminNotification.RELATED_TYPE_RESCHEDULE_REQUEST.equals(
                    relatedEntityType
            ) || AdminNotification.RELATED_TYPE_BOOKING.equals(
                    relatedEntityType
            );
        }

        if (AdminNotification.TYPE_LEAVE_REQUEST.equals(type)) {
            return AdminNotification.RELATED_TYPE_LEAVE_REQUEST.equals(
                    relatedEntityType
            );
        }

        if (AdminNotification.TYPE_REVIEW_CREATED.equals(type)) {
            return AdminNotification.RELATED_TYPE_REVIEW.equals(
                    relatedEntityType
            );
        }

        return true;
    }

    private static boolean hasEventPublishAccess(
            Context context,
            String type,
            String relatedEntityType,
            String relatedEntityId
    ) {
        SessionManager sessionManager =
                new SessionManager(
                        context.getApplicationContext()
                );

        String actorId = normalize(
                sessionManager.getUserId()
        );

        if (actorId.isEmpty()) {
            return false;
        }

        if (sessionManager.isAdmin()) {
            return true;
        }

        if (AdminNotification.TYPE_SYSTEM_ALERT.equals(type)
                || AdminNotification.TYPE_GENERAL.equals(type)) {
            return false;
        }

        boolean barberSession =
                sessionManager.isBarber();

        if (AdminNotification.RELATED_TYPE_BOOKING.equals(
                relatedEntityType
        )) {
            Booking booking =
                    BookingRepository.findByCode(
                            context,
                            relatedEntityId
                    );

            if (booking == null) {
                return false;
            }

            if (barberSession) {
                return actorId.equals(
                        normalize(
                                booking.getBarberId()
                        )
                );
            }

            return actorId.equals(
                    normalize(
                            booking.getCustomerId()
                    )
            );
        }

        if (AdminNotification.TYPE_RESCHEDULE_REQUEST.equals(type)
                || AdminNotification.TYPE_LEAVE_REQUEST.equals(type)) {
            return barberSession;
        }

        if (AdminNotification.TYPE_RESCHEDULE_RESULT.equals(type)
                || AdminNotification.TYPE_REVIEW_CREATED.equals(type)) {
            return !barberSession;
        }

        return false;
    }

    @NonNull
    private static AdminNotification fromEvent(
            @NonNull JSONObject event,
            @NonNull String adminId,
            long readAtMillis
    ) throws JSONException {
        boolean read = readAtMillis > 0L;

        return new AdminNotification(
                "AN-" + event.getString("eventId"),
                adminId,
                event.getString("type"),
                event.getString("title"),
                event.getString("message"),
                event.getString("relatedEntityType"),
                event.getString("relatedEntityId"),
                event.optString("eventKey", ""),
                event.getLong("createdAtMillis"),
                read,
                read ? readAtMillis : 0L
        );
    }

    @NonNull
    private static String requireAdminSession(
            Context context
    ) {
        if (context == null) {
            throw new IllegalArgumentException(
                    "Không thể truy cập dữ liệu ứng dụng."
            );
        }

        SessionManager sessionManager =
                new SessionManager(
                        context.getApplicationContext()
                );

        String adminId = normalize(
                sessionManager.getUserId()
        );

        if (!sessionManager.isAdmin()
                || adminId.isEmpty()) {
            throw new SecurityException(
                    "Bạn cần đăng nhập bằng tài khoản Admin."
            );
        }

        return adminId;
    }

    private static void requireSameAdminSession(
            Context context,
            String expectedAdminId
    ) {
        SessionManager sessionManager =
                new SessionManager(
                        context.getApplicationContext()
                );

        String currentAdminId = normalize(
                sessionManager.getUserId()
        );

        if (!sessionManager.isAdmin()
                || !expectedAdminId.equals(currentAdminId)) {
            throw new SecurityException(
                    "Phiên đăng nhập Admin đã thay đổi."
            );
        }
    }

    private static SharedPreferences getPreferences(
            Context context
    ) {
        return context.getApplicationContext()
                .getSharedPreferences(
                        PREF_NAME,
                        Context.MODE_PRIVATE
                );
    }

    private static JSONArray readEvents(
            SharedPreferences preferences
    ) throws JSONException {
        String storedJson = preferences.getString(
                KEY_EVENTS,
                "[]"
        );

        if (storedJson == null) {
            throw new JSONException(
                    "Dữ liệu sự kiện thông báo không hợp lệ."
            );
        }

        return new JSONArray(storedJson);
    }

    private static boolean saveEvents(
            SharedPreferences preferences,
            JSONArray events
    ) {
        return preferences.edit()
                .putString(
                        KEY_EVENTS,
                        events.toString()
                )
                .commit();
    }

    private static JSONObject readStates(
            SharedPreferences preferences,
            String adminId
    ) throws JSONException {
        String storedJson = preferences.getString(
                KEY_READ_PREFIX + adminId,
                "{}"
        );

        if (storedJson == null) {
            throw new JSONException(
                    "Dữ liệu trạng thái thông báo không hợp lệ."
            );
        }

        return new JSONObject(storedJson);
    }

    private static boolean saveReadStates(
            SharedPreferences preferences,
            String adminId,
            JSONObject readStates
    ) {
        return preferences.edit()
                .putString(
                        KEY_READ_PREFIX + adminId,
                        readStates.toString()
                )
                .commit();
    }

    @NonNull
    private static String normalize(
            @Nullable String value
    ) {
        return value == null
                ? ""
                : value.trim();
    }
}
