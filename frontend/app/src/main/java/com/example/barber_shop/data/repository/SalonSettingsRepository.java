
package com.example.barber_shop.data.repository;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Patterns;

import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.model.SalonSettings;

import org.json.JSONException;
import org.json.JSONObject;

public final class SalonSettingsRepository {

    private static final String PREF_NAME =
            "barber_update_salon_settings";

    private static final String KEY_SETTINGS =
            "salon_settings_json";

    private static final int MAX_EMAIL_LENGTH = 254;
    private static final int MAX_DESCRIPTION_LENGTH = 1000;
    private static final int MAX_PAUSED_MESSAGE_LENGTH = 300;

    private static final Object LOCK = new Object();

    private SalonSettingsRepository() {
    }

    public static SalonSettings getSettings(
            Context context
    ) {
        Context appContext = requireContext(context);

        SessionManager sessionManager =
                new SessionManager(appContext);

        String adminId = requireAdminSession(
                sessionManager
        );

        synchronized (LOCK) {
            verifyAdminSession(
                    sessionManager,
                    adminId
            );

            SharedPreferences preferences =
                    getPreferences(appContext);

            String savedJson;

            try {
                savedJson = preferences.getString(
                        KEY_SETTINGS,
                        null
                );

            } catch (ClassCastException exception) {
                throw new IllegalStateException(
                        "Dữ liệu thiết lập Salon không hợp lệ.",
                        exception
                );
            }

            SalonSettings settings;

            if (savedJson == null) {
                settings = SalonSettings.createDefault();

            } else {
                try {
                    settings = fromJson(savedJson);
                    validateSettings(settings);

                } catch (JSONException
                         | IllegalArgumentException exception) {

                    throw new IllegalStateException(
                            "Không thể đọc dữ liệu thiết lập Salon.",
                            exception
                    );
                }
            }

            verifyAdminSession(
                    sessionManager,
                    adminId
            );

            return settings;
        }
    }

    public static SalonSettings saveSettings(
            Context context,
            SalonSettings settings
    ) {
        Context appContext = requireContext(context);

        SessionManager sessionManager =
                new SessionManager(appContext);

        String adminId = requireAdminSession(
                sessionManager
        );

        validateSettings(settings);

        synchronized (LOCK) {
            verifyAdminSession(
                    sessionManager,
                    adminId
            );

            SharedPreferences preferences =
                    getPreferences(appContext);

            String jsonText;

            try {
                JSONObject jsonObject = toJson(settings);
                jsonText = jsonObject.toString();

            } catch (JSONException exception) {
                throw new IllegalStateException(
                        "Không thể chuẩn bị dữ liệu thiết lập Salon.",
                        exception
                );
            }

            verifyAdminSession(
                    sessionManager,
                    adminId
            );

            boolean saved = preferences.edit()
                    .putString(
                            KEY_SETTINGS,
                            jsonText
                    )
                    .commit();

            if (!saved) {
                throw new IllegalStateException(
                        "Không thể lưu thiết lập Salon."
                );
            }

            verifyAdminSession(
                    sessionManager,
                    adminId
            );

            return settings;
        }
    }

    private static Context requireContext(
            Context context
    ) {
        if (context == null) {
            throw new IllegalArgumentException(
                    "Không thể truy cập dữ liệu ứng dụng."
            );
        }

        Context appContext =
                context.getApplicationContext();

        return appContext != null
                ? appContext
                : context;
    }

    private static String requireAdminSession(
            SessionManager sessionManager
    ) {
        if (sessionManager == null
                || !sessionManager.isAdmin()) {

            throw new SecurityException(
                    "Bạn cần đăng nhập bằng tài khoản Admin."
            );
        }

        String adminId =
                sessionManager.getUserId();

        if (adminId == null
                || adminId.trim().isEmpty()) {

            throw new SecurityException(
                    "Không tìm thấy phiên đăng nhập Admin."
            );
        }

        return adminId.trim();
    }

    private static void verifyAdminSession(
            SessionManager sessionManager,
            String expectedAdminId
    ) {
        if (sessionManager == null
                || !sessionManager.isAdmin()) {

            throw new SecurityException(
                    "Phiên đăng nhập Admin không còn hợp lệ."
            );
        }

        String currentAdminId =
                sessionManager.getUserId();

        if (currentAdminId == null
                || !expectedAdminId.equals(
                currentAdminId.trim()
        )) {

            throw new SecurityException(
                    "Phiên đăng nhập Admin đã thay đổi."
            );
        }
    }

    private static SharedPreferences getPreferences(
            Context context
    ) {
        return context.getSharedPreferences(
                PREF_NAME,
                Context.MODE_PRIVATE
        );
    }

    private static void validateSettings(
            SalonSettings settings
    ) {
        if (settings == null) {
            throw new IllegalArgumentException(
                    "Thông tin thiết lập Salon không hợp lệ."
            );
        }

        String salonName = settings.getSalonName();
        String contactPhone = settings.getContactPhone();
        String contactEmail = settings.getContactEmail();
        String description = settings.getDescription();

        String pausedMessage =
                settings.getBookingPausedMessage();

        if (salonName == null
                || salonName.trim().isEmpty()
                || salonName.length() > 100) {

            throw new IllegalArgumentException(
                    "Tên Salon phải có từ 1 đến 100 ký tự."
            );
        }

        if (contactPhone != null
                && !contactPhone.isEmpty()
                && !contactPhone.matches(
                "^\\+?[0-9]{8,15}$"
        )) {

            throw new IllegalArgumentException(
                    "Số điện thoại Salon không hợp lệ."
            );
        }

        if (contactEmail != null
                && !contactEmail.isEmpty()) {

            if (contactEmail.length() > MAX_EMAIL_LENGTH
                    || !Patterns.EMAIL_ADDRESS
                    .matcher(contactEmail)
                    .matches()) {

                throw new IllegalArgumentException(
                        "Email liên hệ Salon không hợp lệ."
                );
            }
        }

        if (description != null
                && description.length()
                > MAX_DESCRIPTION_LENGTH) {

            throw new IllegalArgumentException(
                    "Mô tả Salon không được vượt quá "
                            + MAX_DESCRIPTION_LENGTH
                            + " ký tự."
            );
        }

        if (pausedMessage != null
                && pausedMessage.length()
                > MAX_PAUSED_MESSAGE_LENGTH) {

            throw new IllegalArgumentException(
                    "Thông báo tạm ngừng không được vượt quá "
                            + MAX_PAUSED_MESSAGE_LENGTH
                            + " ký tự."
            );
        }

        if (!settings.isAcceptingNewBookings()
                && (pausedMessage == null
                || pausedMessage.trim().isEmpty())) {

            throw new IllegalArgumentException(
                    "Vui lòng nhập thông báo khi "
                            + "tạm ngừng nhận lịch."
            );
        }
    }

    private static JSONObject toJson(
            SalonSettings settings
    ) throws JSONException {

        JSONObject jsonObject = new JSONObject();

        jsonObject.put(
                "salonName",
                settings.getSalonName()
        );

        jsonObject.put(
                "contactPhone",
                settings.getContactPhone()
        );

        jsonObject.put(
                "contactEmail",
                settings.getContactEmail()
        );

        jsonObject.put(
                "description",
                settings.getDescription()
        );

        jsonObject.put(
                "minimumBookingNoticeMinutes",
                settings.getMinimumBookingNoticeMinutes()
        );

        jsonObject.put(
                "maximumBookingAdvanceDays",
                settings.getMaximumBookingAdvanceDays()
        );

        jsonObject.put(
                "cancellationNoticeHours",
                settings.getCancellationNoticeHours()
        );

        jsonObject.put(
                "rescheduleNoticeHours",
                settings.getRescheduleNoticeHours()
        );

        jsonObject.put(
                "notifyNewBookings",
                settings.isNotifyNewBookings()
        );

        jsonObject.put(
                "notifyBookingCancellations",
                settings.isNotifyBookingCancellations()
        );

        jsonObject.put(
                "notifyRescheduleRequests",
                settings.isNotifyRescheduleRequests()
        );

        jsonObject.put(
                "acceptingNewBookings",
                settings.isAcceptingNewBookings()
        );

        jsonObject.put(
                "bookingPausedMessage",
                settings.getBookingPausedMessage()
        );

        return jsonObject;
    }

    private static SalonSettings fromJson(
            String jsonText
    ) throws JSONException {

        JSONObject jsonObject = new JSONObject(
                jsonText
        );

        return new SalonSettings(
                jsonObject.getString("salonName"),
                jsonObject.getString("contactPhone"),
                jsonObject.getString("contactEmail"),
                jsonObject.getString("description"),
                jsonObject.getInt(
                        "minimumBookingNoticeMinutes"
                ),
                jsonObject.getInt(
                        "maximumBookingAdvanceDays"
                ),
                jsonObject.getInt(
                        "cancellationNoticeHours"
                ),
                jsonObject.getInt(
                        "rescheduleNoticeHours"
                ),
                jsonObject.getBoolean(
                        "notifyNewBookings"
                ),
                jsonObject.getBoolean(
                        "notifyBookingCancellations"
                ),
                jsonObject.getBoolean(
                        "notifyRescheduleRequests"
                ),
                jsonObject.getBoolean(
                        "acceptingNewBookings"
                ),
                jsonObject.getString(
                        "bookingPausedMessage"
                )
        );
    }
}

