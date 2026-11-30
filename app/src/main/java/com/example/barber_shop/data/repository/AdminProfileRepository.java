
package com.example.barber_shop.data.repository;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Patterns;

import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.model.User;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public final class AdminProfileRepository {

    private static final String PREF_NAME =
            "barber_update_users";

    private static final String KEY_USERS =
            "users_json";

    private static final Object LOCK = new Object();

    private AdminProfileRepository() {
    }

    public static User getCurrentAdmin(
            Context context
    ) {
        if (context == null) {
            throw new IllegalArgumentException(
                    "Không thể truy cập dữ liệu ứng dụng."
            );
        }

        Context appContext =
                context.getApplicationContext();

        SessionManager sessionManager =
                new SessionManager(appContext);

        String adminId =
                requireAdminSession(sessionManager);

        User storedUser =
                findStoredAdmin(
                        appContext,
                        adminId
                );

        requireSameAdminSession(
                sessionManager,
                adminId
        );

        if (storedUser != null) {
            syncSessionWithUser(
                    sessionManager,
                    storedUser
            );

            return storedUser;
        }

        String fullName = normalize(
                sessionManager.getUserName()
        );

        String email = normalize(
                sessionManager.getUserEmail()
        );

        if (fullName == null || email == null) {
            throw new IllegalStateException(
                    "Hồ sơ Admin chưa được lưu và "
                            + "phiên đăng nhập thiếu thông tin."
            );
        }

        if (!Patterns.EMAIL_ADDRESS
                .matcher(email)
                .matches()) {

            throw new IllegalStateException(
                    "Email trong phiên đăng nhập Admin không hợp lệ."
            );
        }

        requireSameAdminSession(
                sessionManager,
                adminId
        );

        return new User(
                adminId,
                fullName,
                email,
                "",
                SessionManager.ROLE_ADMIN
        );
    }

    public static User updateCurrentAdminProfile(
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

        Context appContext =
                context.getApplicationContext();

        SessionManager sessionManager =
                new SessionManager(appContext);

        String adminId =
                requireAdminSession(sessionManager);

        String fullName =
                normalize(newFullName);

        String email =
                normalize(newEmail);

        String phoneNumber =
                normalize(newPhoneNumber);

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
                || !Patterns.EMAIL_ADDRESS
                .matcher(email)
                .matches()) {

            throw new IllegalArgumentException(
                    "Địa chỉ email không hợp lệ."
            );
        }

        if (phoneNumber != null
                && !phoneNumber.matches(
                "^0[35789][0-9]{8}$"
        )) {

            throw new IllegalArgumentException(
                    "Số điện thoại không hợp lệ."
            );
        }

        if (phoneNumber == null) {
            phoneNumber = "";
        }

        User updatedUser;

        synchronized (LOCK) {
            requireSameAdminSession(
                    sessionManager,
                    adminId
            );

            SharedPreferences preferences =
                    getPreferences(appContext);

            JSONArray users =
                    readUsers(preferences);

            int adminIndex = -1;
            User currentUser = null;

            try {
                for (int i = 0; i < users.length(); i++) {
                    JSONObject item =
                            users.getJSONObject(i);

                    User existingUser =
                            fromJson(item);

                    if (adminId.equals(
                            existingUser.getUserId()
                    )) {
                        if (adminIndex != -1) {
                            throw new IllegalStateException(
                                    "Có nhiều hồ sơ cùng mã tài khoản Admin."
                            );
                        }

                        if (!existingUser.isAdmin()) {
                            throw new SecurityException(
                                    "Mã tài khoản hiện tại "
                                            + "không thuộc vai trò Admin."
                            );
                        }

                        adminIndex = i;
                        currentUser = existingUser;

                    } else if (email.equalsIgnoreCase(
                            existingUser.getEmail()
                    )) {
                        throw new IllegalArgumentException(
                                "Email đã được sử dụng "
                                        + "bởi tài khoản khác."
                        );
                    }
                }

                if (currentUser == null) {
                    updatedUser = new User(
                            adminId,
                            fullName,
                            email,
                            phoneNumber,
                            SessionManager.ROLE_ADMIN
                    );

                } else {
                    updatedUser =
                            currentUser.withUpdatedProfile(
                                    fullName,
                                    email,
                                    phoneNumber
                            );
                }

                boolean changed =
                        currentUser == null
                                || !currentUser.getFullName()
                                .equals(fullName)
                                || !currentUser.getEmail()
                                .equals(email)
                                || !currentUser.getPhoneNumber()
                                .equals(phoneNumber);

                requireSameAdminSession(
                        sessionManager,
                        adminId
                );

                if (changed) {
                    JSONObject item;

                    if (adminIndex >= 0) {
                        item = users.getJSONObject(
                                adminIndex
                        );

                    } else {
                        item = new JSONObject();

                        item.put(
                                "userId",
                                adminId
                        );

                        item.put(
                                "role",
                                SessionManager.ROLE_ADMIN
                        );
                    }

                    item.put(
                            "fullName",
                            updatedUser.getFullName()
                    );

                    item.put(
                            "email",
                            updatedUser.getEmail()
                    );

                    item.put(
                            "phoneNumber",
                            updatedUser.getPhoneNumber()
                    );

                    if (adminIndex < 0) {
                        users.put(item);
                    }

                    requireSameAdminSession(
                            sessionManager,
                            adminId
                    );

                    boolean saved =
                            preferences.edit()
                                    .putString(
                                            KEY_USERS,
                                            users.toString()
                                    )
                                    .commit();

                    if (!saved) {
                        throw new IllegalStateException(
                                "Không thể lưu thông tin hồ sơ Admin."
                        );
                    }
                }

            } catch (JSONException exception) {
                throw new IllegalStateException(
                        "Không thể đọc hoặc lưu hồ sơ Admin.",
                        exception
                );
            }
        }

        syncSessionWithUser(
                sessionManager,
                updatedUser
        );

        return updatedUser;
    }

    private static User findStoredAdmin(
            Context context,
            String adminId
    ) {
        synchronized (LOCK) {
            SharedPreferences preferences =
                    getPreferences(context);

            JSONArray users =
                    readUsers(preferences);

            User matchedUser = null;

            try {
                for (int i = 0; i < users.length(); i++) {
                    JSONObject item =
                            users.getJSONObject(i);

                    String storedId = normalize(
                            item.getString("userId")
                    );

                    if (!adminId.equals(storedId)) {
                        continue;
                    }

                    if (matchedUser != null) {
                        throw new IllegalStateException(
                                "Có nhiều hồ sơ cùng mã tài khoản Admin."
                        );
                    }

                    User user =
                            fromJson(item);

                    if (!user.isAdmin()) {
                        throw new SecurityException(
                                "Mã tài khoản hiện tại "
                                        + "không thuộc vai trò Admin."
                        );
                    }

                    matchedUser = user;
                }

            } catch (JSONException
                     | IllegalArgumentException exception) {

                throw new IllegalStateException(
                        "Không thể đọc hồ sơ Admin đã lưu.",
                        exception
                );
            }

            return matchedUser;
        }
    }

    private static User fromJson(
            JSONObject item
    ) throws JSONException {
        return new User(
                item.getString("userId"),
                item.getString("fullName"),
                item.getString("email"),
                item.optString("phoneNumber", ""),
                item.getString("role")
        );
    }

    private static JSONArray readUsers(
            SharedPreferences preferences
    ) {
        String jsonText =
                preferences.getString(
                        KEY_USERS,
                        "[]"
                );

        if (jsonText == null) {
            throw new IllegalStateException(
                    "Dữ liệu hồ sơ người dùng không hợp lệ."
            );
        }

        try {
            return new JSONArray(jsonText);

        } catch (JSONException exception) {
            throw new IllegalStateException(
                    "Không thể đọc danh sách tài khoản đã lưu.",
                    exception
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

    private static void syncSessionWithUser(
            SessionManager sessionManager,
            User user
    ) {
        requireSameAdminSession(
                sessionManager,
                user.getUserId()
        );

        if (!user.isAdmin()) {
            throw new SecurityException(
                    "Hồ sơ không thuộc vai trò Admin."
            );
        }

        boolean sameName =
                user.getFullName().equals(
                        sessionManager.getUserName()
                );

        boolean sameEmail =
                user.getEmail().equals(
                        sessionManager.getUserEmail()
                );

        if (sameName && sameEmail) {
            return;
        }

        requireSameAdminSession(
                sessionManager,
                user.getUserId()
        );

        boolean saved =
                sessionManager.saveSession(
                        user.getUserId(),
                        user.getFullName(),
                        user.getEmail(),
                        user.getRole()
                );

        if (!saved) {
            throw new IllegalStateException(
                    "Hồ sơ đã lưu nhưng không thể "
                            + "đồng bộ phiên đăng nhập."
            );
        }

        requireSameAdminSession(
                sessionManager,
                user.getUserId()
        );
    }

    private static String requireAdminSession(
            SessionManager sessionManager
    ) {
        String adminId = normalize(
                sessionManager.getUserId()
        );

        if (!sessionManager.isAdmin()
                || adminId == null) {

            throw new SecurityException(
                    "Bạn cần đăng nhập bằng tài khoản Admin."
            );
        }

        return adminId;
    }

    private static void requireSameAdminSession(
            SessionManager sessionManager,
            String expectedAdminId
    ) {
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

    private static String normalize(
            String value
    ) {
        if (value == null) {
            return null;
        }

        String normalized =
                value.trim();

        return normalized.isEmpty()
                ? null
                : normalized;
    }
}

