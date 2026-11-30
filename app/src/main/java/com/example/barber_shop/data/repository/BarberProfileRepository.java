
package com.example.barber_shop.data.repository;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Patterns;

import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.model.User;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public final class BarberProfileRepository {

    private static final String PREF_NAME = "barber_update_users";
    private static final String KEY_USERS = "users_json";
    private static final Object LOCK = new Object();

    private BarberProfileRepository() {
    }

    public static User getCurrentBarber(Context context) {
        if (context == null) {
            throw new IllegalArgumentException(
                    "Không thể truy cập dữ liệu ứng dụng."
            );
        }

        Context appContext = context.getApplicationContext();
        SessionManager sessionManager = new SessionManager(appContext);
        String barberId = requireBarberSession(sessionManager);

        User storedUser = findStoredBarber(appContext, barberId);

        requireSameBarberSession(sessionManager, barberId);

        if (storedUser != null) {
            syncSessionWithUser(sessionManager, storedUser);
            return storedUser;
        }

        String fullName = normalize(sessionManager.getUserName());
        String email = normalize(sessionManager.getUserEmail());

        if (fullName == null || email == null) {
            throw new IllegalStateException(
                    "Hồ sơ Barber chưa được lưu và phiên đăng nhập thiếu thông tin."
            );
        }

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            throw new IllegalStateException(
                    "Email trong phiên đăng nhập Barber không hợp lệ."
            );
        }

        requireSameBarberSession(sessionManager, barberId);

        return new User(
                barberId,
                fullName,
                email,
                "",
                SessionManager.ROLE_BARBER
        );
    }

    public static User updateCurrentBarberProfile(
            Context context,
            String newFullName,
            String newEmail,
            String newPhoneNumber
    ) {
        if (context == null) {
            throw new IllegalArgumentException(
                    "Không thể truy cập dữ liệu ứng dụng."
            );
        }

        Context appContext = context.getApplicationContext();
        SessionManager sessionManager = new SessionManager(appContext);
        String barberId = requireBarberSession(sessionManager);

        String fullName = normalize(newFullName);
        String email = normalize(newEmail);
        String phoneNumber = normalize(newPhoneNumber);

        if (fullName == null) {
            throw new IllegalArgumentException(
                    "Vui lòng nhập họ và tên."
            );
        }

        if (fullName.length() > 100) {
            throw new IllegalArgumentException(
                    "Họ và tên không được vượt quá 100 ký tự."
            );
        }

        if (email == null) {
            throw new IllegalArgumentException(
                    "Vui lòng nhập email."
            );
        }

        if (email.length() > 254
                || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            throw new IllegalArgumentException(
                    "Địa chỉ email không hợp lệ."
            );
        }

        if (phoneNumber != null
                && !phoneNumber.matches("^0[35789][0-9]{8}$")) {
            throw new IllegalArgumentException(
                    "Số điện thoại không hợp lệ."
            );
        }

        if (phoneNumber == null) {
            phoneNumber = "";
        }

        User updatedUser;

        synchronized (LOCK) {
            requireSameBarberSession(sessionManager, barberId);

            SharedPreferences preferences = appContext.getSharedPreferences(
                    PREF_NAME,
                    Context.MODE_PRIVATE
            );

            JSONArray users = readUsers(preferences);
            int barberIndex = -1;
            User currentUser = null;

            try {
                for (int i = 0; i < users.length(); i++) {
                    JSONObject item = users.getJSONObject(i);
                    User existingUser = new User(
                            item.getString("userId"),
                            item.getString("fullName"),
                            item.getString("email"),
                            item.optString("phoneNumber", ""),
                            item.getString("role")
                    );

                    if (barberId.equals(existingUser.getUserId())) {
                        if (barberIndex != -1) {
                            throw new IllegalStateException(
                                    "Có nhiều hồ sơ cùng mã tài khoản Barber."
                            );
                        }

                        if (!existingUser.isBarber()) {
                            throw new SecurityException(
                                    "Mã tài khoản hiện tại không thuộc vai trò Barber."
                            );
                        }

                        barberIndex = i;
                        currentUser = existingUser;
                    } else if (email.equalsIgnoreCase(
                            existingUser.getEmail()
                    )) {
                        throw new IllegalArgumentException(
                                "Email đã được sử dụng bởi tài khoản khác."
                        );
                    }
                }

                if (currentUser == null) {
                    updatedUser = new User(
                            barberId,
                            fullName,
                            email,
                            phoneNumber,
                            SessionManager.ROLE_BARBER
                    );
                } else {
                    updatedUser = currentUser.withUpdatedProfile(
                            fullName,
                            email,
                            phoneNumber
                    );
                }

                boolean changed = currentUser == null
                        || !currentUser.getFullName().equals(fullName)
                        || !currentUser.getEmail().equals(email)
                        || !currentUser.getPhoneNumber().equals(phoneNumber);

                requireSameBarberSession(sessionManager, barberId);

                if (changed) {
                    JSONObject item;

                    if (barberIndex >= 0) {
                        item = users.getJSONObject(barberIndex);
                    } else {
                        item = new JSONObject();
                        item.put("userId", barberId);
                        item.put("role", SessionManager.ROLE_BARBER);
                    }

                    item.put("fullName", updatedUser.getFullName());
                    item.put("email", updatedUser.getEmail());
                    item.put("phoneNumber", updatedUser.getPhoneNumber());

                    if (barberIndex < 0) {
                        users.put(item);
                    }

                    boolean saved = preferences.edit()
                            .putString(KEY_USERS, users.toString())
                            .commit();

                    if (!saved) {
                        throw new IllegalStateException(
                                "Không thể lưu thông tin hồ sơ Barber."
                        );
                    }
                }
            } catch (JSONException e) {
                throw new IllegalStateException(
                        "Không thể đọc hoặc lưu hồ sơ Barber.",
                        e
                );
            }
        }

        syncSessionWithUser(sessionManager, updatedUser);
        return updatedUser;
    }

    private static User findStoredBarber(
            Context context,
            String barberId
    ) {
        SharedPreferences preferences = context.getSharedPreferences(
                PREF_NAME,
                Context.MODE_PRIVATE
        );

        synchronized (LOCK) {
            JSONArray users = readUsers(preferences);
            User matchedUser = null;

            try {
                for (int i = 0; i < users.length(); i++) {
                    JSONObject item = users.getJSONObject(i);
                    String storedId = normalize(item.getString("userId"));

                    if (!barberId.equals(storedId)) {
                        continue;
                    }

                    if (matchedUser != null) {
                        throw new IllegalStateException(
                                "Có nhiều hồ sơ cùng mã tài khoản Barber."
                        );
                    }

                    User user = new User(
                            item.getString("userId"),
                            item.getString("fullName"),
                            item.getString("email"),
                            item.optString("phoneNumber", ""),
                            item.getString("role")
                    );

                    if (!user.isBarber()) {
                        throw new SecurityException(
                                "Mã tài khoản hiện tại không thuộc vai trò Barber."
                        );
                    }

                    matchedUser = user;
                }
            } catch (JSONException | IllegalArgumentException e) {
                throw new IllegalStateException(
                        "Không thể đọc hồ sơ Barber đã lưu.",
                        e
                );
            }

            return matchedUser;
        }
    }

    private static JSONArray readUsers(SharedPreferences preferences) {
        String jsonText = preferences.getString(KEY_USERS, "[]");

        if (jsonText == null) {
            throw new IllegalStateException(
                    "Dữ liệu hồ sơ người dùng không hợp lệ."
            );
        }

        try {
            return new JSONArray(jsonText);
        } catch (JSONException e) {
            throw new IllegalStateException(
                    "Không thể đọc danh sách tài khoản đã lưu.",
                    e
            );
        }
    }

    private static void syncSessionWithUser(
            SessionManager sessionManager,
            User user
    ) {
        if (!sessionManager.isBarber()
                || !user.isBarber()
                || !user.getUserId().equals(
                normalize(sessionManager.getUserId())
        )) {
            return;
        }

        if (user.getFullName().equals(sessionManager.getUserName())
                && user.getEmail().equals(sessionManager.getUserEmail())) {
            return;
        }

        boolean saved = sessionManager.saveSession(
                user.getUserId(),
                user.getFullName(),
                user.getEmail(),
                user.getRole()
        );

        if (!saved) {
            throw new IllegalStateException(
                    "Hồ sơ đã lưu nhưng không thể đồng bộ phiên đăng nhập."
            );
        }
    }

    private static String requireBarberSession(
            SessionManager sessionManager
    ) {
        String barberId = normalize(sessionManager.getUserId());

        if (!sessionManager.isBarber() || barberId == null) {
            throw new SecurityException(
                    "Bạn cần đăng nhập bằng tài khoản Barber."
            );
        }

        return barberId;
    }

    private static void requireSameBarberSession(
            SessionManager sessionManager,
            String barberId
    ) {
        if (!sessionManager.isBarber()
                || !barberId.equals(normalize(sessionManager.getUserId()))) {
            throw new SecurityException(
                    "Phiên đăng nhập Barber đã thay đổi."
            );
        }
    }

    private static String normalize(String value) {
        if (value == null) {
            return null;
        }

        String normalized = value.trim();
        return normalized.isEmpty() ? null : normalized;
    }
}
