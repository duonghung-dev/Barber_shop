
package com.example.barber_shop.data.repository;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;
import android.util.Patterns;

import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.model.User;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class UserRepository {

    private static final String TAG = "UserRepository";
    private static final String PREF_NAME = "barber_update_users";
    private static final String KEY_USERS = "users_json";
    private static final Object LOCK = new Object();

    private UserRepository() {
    }

    public static class UserResult {

        private final boolean success;
        private final String message;
        private final User user;

        private UserResult(
                boolean success,
                String message,
                User user
        ) {
            this.success = success;
            this.message = message;
            this.user = user;
        }

        public boolean isSuccess() {
            return success;
        }

        public String getMessage() {
            return message;
        }

        public User getUser() {
            return user;
        }

        private static UserResult success(
                String message,
                User user
        ) {
            return new UserResult(
                    true,
                    message,
                    user
            );
        }

        private static UserResult failure(
                String message
        ) {
            return new UserResult(
                    false,
                    message,
                    null
            );
        }
    }

    public static List<User> getCustomersForAdmin(
            Context context
    ) {
        if (context == null) {
            throw new IllegalArgumentException(
                    "Không thể truy cập dữ liệu ứng dụng."
            );
        }

        Context appContext = context.getApplicationContext();

        if (appContext == null) {
            appContext = context;
        }

        SessionManager sessionManager =
                new SessionManager(appContext);

        String adminId = normalizeValue(
                sessionManager.getUserId()
        );

        if (!sessionManager.isAdmin() || adminId == null) {
            throw new SecurityException(
                    "Bạn cần đăng nhập bằng tài khoản Admin."
            );
        }

        synchronized (LOCK) {
            if (!sessionManager.isAdmin()
                    || !adminId.equals(
                    normalizeValue(sessionManager.getUserId())
            )) {
                throw new SecurityException(
                        "Phiên đăng nhập Admin đã thay đổi."
                );
            }

            try {
                SharedPreferences preferences =
                        getPreferences(appContext);

                List<User> allUsers =
                        readAllUsers(preferences);

                List<User> customers =
                        new ArrayList<>();

                for (User user : allUsers) {
                    if (user != null && user.isCustomer()) {
                        customers.add(user);
                    }
                }

                if (!sessionManager.isAdmin()
                        || !adminId.equals(
                        normalizeValue(sessionManager.getUserId())
                )) {
                    throw new SecurityException(
                            "Phiên đăng nhập Admin đã thay đổi."
                    );
                }

                customers.sort((first, second) -> {
                    int byName = first.getFullName()
                            .compareToIgnoreCase(
                                    second.getFullName()
                            );

                    if (byName != 0) {
                        return byName;
                    }

                    return first.getUserId()
                            .compareToIgnoreCase(
                                    second.getUserId()
                            );
                });

                return customers;

            } catch (JSONException
                     | IllegalArgumentException
                     | IllegalStateException e) {

                Log.e(
                        TAG,
                        "Lỗi khi đọc danh sách Customer cho Admin.",
                        e
                );

                throw new IllegalStateException(
                        "Không thể tải danh sách khách hàng.",
                        e
                );
            }
        }
    }

    public static UserResult getOrCreateCurrentCustomer(
            Context context
    ) {
        if (context == null) {
            return UserResult.failure(
                    "Không thể truy cập dữ liệu ứng dụng."
            );
        }

        SessionManager sessionManager =
                new SessionManager(context);

        if (!sessionManager.isCustomer()) {
            return UserResult.failure(
                    "Vui lòng đăng nhập tài khoản Customer."
            );
        }

        String customerId = normalizeValue(
                sessionManager.getUserId()
        );

        if (customerId == null) {
            return UserResult.failure(
                    "Không tìm thấy mã tài khoản Customer."
            );
        }

        UserResult result =
                getOrCreateCustomerInternal(
                        context,
                        sessionManager,
                        customerId
                );

        if (result.isSuccess()
                && result.getUser() != null) {

            syncSessionWithUser(
                    context,
                    result.getUser()
            );
        }

        return result;
    }

    private static UserResult getOrCreateCustomerInternal(
            Context context,
            SessionManager sessionManager,
            String customerId
    ) {
        synchronized (LOCK) {
            try {
                SharedPreferences preferences =
                        getPreferences(context);

                List<User> allUsers =
                        readAllUsers(preferences);

                for (User user : allUsers) {
                    if (!customerId.equals(
                            user.getUserId()
                    )) {
                        continue;
                    }

                    if (!user.isCustomer()) {
                        return UserResult.failure(
                                "Tài khoản không thuộc vai trò Customer."
                        );
                    }

                    return UserResult.success(
                            "Lấy hồ sơ Customer thành công.",
                            user
                    );
                }

                String fullName = normalizeValue(
                        sessionManager.getUserName()
                );

                String email = normalizeValue(
                        sessionManager.getUserEmail()
                );

                if (fullName == null) {
                    fullName = "Khách hàng";
                }

                if (email == null
                        || !Patterns.EMAIL_ADDRESS
                        .matcher(email)
                        .matches()) {

                    return UserResult.failure(
                            "Email tài khoản chưa hợp lệ."
                    );
                }

                for (User existingUser : allUsers) {
                    if (email.equalsIgnoreCase(
                            existingUser.getEmail()
                    )) {
                        return UserResult.failure(
                                "Email đã thuộc về tài khoản khác."
                        );
                    }
                }

                User newUser = new User(
                        customerId,
                        fullName,
                        email,
                        "",
                        SessionManager.ROLE_CUSTOMER
                );

                allUsers.add(newUser);

                boolean saved = saveAllUsers(
                        preferences,
                        allUsers
                );

                if (!saved) {
                    return UserResult.failure(
                            "Không thể khởi tạo hồ sơ Customer."
                    );
                }

                return UserResult.success(
                        "Khởi tạo hồ sơ Customer thành công.",
                        newUser
                );

            } catch (JSONException
                     | IllegalArgumentException
                     | IllegalStateException e) {

                Log.e(
                        TAG,
                        "Lỗi khi đọc hoặc khởi tạo hồ sơ.",
                        e
                );

                return UserResult.failure(
                        "Không thể đọc hoặc khởi tạo hồ sơ."
                );
            }
        }
    }

    public static UserResult updateCurrentCustomerProfile(
            Context context,
            String newFullName,
            String newEmail,
            String newPhoneNumber
    ) {
        if (context == null) {
            return UserResult.failure(
                    "Không thể truy cập dữ liệu ứng dụng."
            );
        }

        SessionManager sessionManager =
                new SessionManager(context);

        if (!sessionManager.isCustomer()) {
            return UserResult.failure(
                    "Vui lòng đăng nhập tài khoản Customer."
            );
        }

        String customerId = normalizeValue(
                sessionManager.getUserId()
        );

        if (customerId == null) {
            return UserResult.failure(
                    "Không xác định được tài khoản Customer."
            );
        }

        newFullName = normalizeValue(newFullName);
        newEmail = normalizeValue(newEmail);
        newPhoneNumber = normalizeValue(newPhoneNumber);

        if (newFullName == null) {
            return UserResult.failure(
                    "Vui lòng nhập họ và tên."
            );
        }

        if (newEmail == null) {
            return UserResult.failure(
                    "Vui lòng nhập email."
            );
        }

        if (!Patterns.EMAIL_ADDRESS
                .matcher(newEmail)
                .matches()) {

            return UserResult.failure(
                    "Địa chỉ email không hợp lệ."
            );
        }

        if (newPhoneNumber != null
                && !newPhoneNumber.matches(
                "^0[35789][0-9]{8}$"
        )) {
            return UserResult.failure(
                    "Số điện thoại không hợp lệ."
            );
        }

        if (newPhoneNumber == null) {
            newPhoneNumber = "";
        }

        UserResult initialResult =
                getOrCreateCurrentCustomer(context);

        if (!initialResult.isSuccess()) {
            return initialResult;
        }

        UserResult result =
                updateCustomerProfileInternal(
                        context,
                        customerId,
                        newFullName,
                        newEmail,
                        newPhoneNumber
                );

        if (result.isSuccess()
                && result.getUser() != null) {

            syncSessionWithUser(
                    context,
                    result.getUser()
            );
        }

        return result;
    }

    private static UserResult updateCustomerProfileInternal(
            Context context,
            String customerId,
            String newFullName,
            String newEmail,
            String newPhoneNumber
    ) {
        synchronized (LOCK) {
            try {
                SharedPreferences preferences =
                        getPreferences(context);

                List<User> allUsers =
                        readAllUsers(preferences);

                for (int i = 0; i < allUsers.size(); i++) {
                    User currentUser =
                            allUsers.get(i);

                    if (!customerId.equals(
                            currentUser.getUserId()
                    )) {
                        continue;
                    }

                    if (!currentUser.isCustomer()) {
                        return UserResult.failure(
                                "Bạn không có quyền chỉnh sửa hồ sơ này."
                        );
                    }

                    for (User otherUser : allUsers) {
                        if (customerId.equals(
                                otherUser.getUserId()
                        )) {
                            continue;
                        }

                        if (newEmail.equalsIgnoreCase(
                                otherUser.getEmail()
                        )) {
                            return UserResult.failure(
                                    "Email đã được sử dụng bởi tài khoản khác."
                            );
                        }
                    }

                    boolean sameName =
                            newFullName.equals(
                                    currentUser.getFullName()
                            );

                    boolean sameEmail =
                            newEmail.equals(
                                    currentUser.getEmail()
                            );

                    boolean samePhone =
                            newPhoneNumber.equals(
                                    currentUser.getPhoneNumber()
                            );

                    if (sameName
                            && sameEmail
                            && samePhone) {

                        return UserResult.success(
                                "Thông tin hồ sơ không thay đổi.",
                                currentUser
                        );
                    }

                    User updatedUser =
                            currentUser.withUpdatedProfile(
                                    newFullName,
                                    newEmail,
                                    newPhoneNumber
                            );

                    allUsers.set(
                            i,
                            updatedUser
                    );

                    boolean saved = saveAllUsers(
                            preferences,
                            allUsers
                    );

                    if (!saved) {
                        return UserResult.failure(
                                "Không thể lưu thông tin hồ sơ."
                        );
                    }

                    return UserResult.success(
                            "Cập nhật hồ sơ thành công.",
                            updatedUser
                    );
                }

                return UserResult.failure(
                        "Không tìm thấy hồ sơ Customer."
                );

            } catch (JSONException
                     | IllegalArgumentException
                     | IllegalStateException e) {

                Log.e(
                        TAG,
                        "Lỗi khi cập nhật hồ sơ Customer.",
                        e
                );

                return UserResult.failure(
                        "Không thể cập nhật thông tin hồ sơ."
                );
            }
        }
    }

    private static void syncSessionWithUser(
            Context context,
            User user
    ) {
        if (context == null || user == null) {
            return;
        }

        SessionManager sessionManager =
                new SessionManager(context);

        if (!sessionManager.isCustomer()
                || !user.isCustomer()) {
            return;
        }

        if (!user.getUserId().equals(
                sessionManager.getUserId()
        )) {
            return;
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

        boolean saved =
                sessionManager.saveSession(
                        user.getUserId(),
                        user.getFullName(),
                        user.getEmail(),
                        user.getRole()
                );

        if (!saved) {
            Log.w(
                    TAG,
                    "Không thể đồng bộ hồ sơ vào Session."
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

    private static List<User> readAllUsers(
            SharedPreferences preferences
    ) throws JSONException {

        List<User> users = new ArrayList<>();

        String jsonText = preferences.getString(
                KEY_USERS,
                "[]"
        );

        if (jsonText == null) {
            throw new JSONException(
                    "Dữ liệu hồ sơ không hợp lệ."
            );
        }

        JSONArray jsonArray =
                new JSONArray(jsonText);

        for (int i = 0; i < jsonArray.length(); i++) {
            JSONObject item =
                    jsonArray.getJSONObject(i);

            User user = new User(
                    item.getString("userId"),
                    item.getString("fullName"),
                    item.getString("email"),
                    item.optString("phoneNumber", ""),
                    item.getString("role")
            );

            users.add(user);
        }

        return users;
    }

    private static boolean saveAllUsers(
            SharedPreferences preferences,
            List<User> users
    ) throws JSONException {

        JSONArray jsonArray = new JSONArray();

        for (User user : users) {
            JSONObject item = new JSONObject();

            item.put(
                    "userId",
                    user.getUserId()
            );

            item.put(
                    "fullName",
                    user.getFullName()
            );

            item.put(
                    "email",
                    user.getEmail()
            );

            item.put(
                    "phoneNumber",
                    user.getPhoneNumber()
            );

            item.put(
                    "role",
                    user.getRole()
            );

            jsonArray.put(item);
        }

        return preferences.edit()
                .putString(
                        KEY_USERS,
                        jsonArray.toString()
                )
                .commit();
    }

    private static String normalizeValue(
            String value
    ) {
        if (value == null) {
            return null;
        }

        String normalized = value.trim();

        return normalized.isEmpty()
                ? null
                : normalized;
    }
}
