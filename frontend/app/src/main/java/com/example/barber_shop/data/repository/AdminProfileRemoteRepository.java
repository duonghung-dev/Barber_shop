package com.example.barber_shop.data.repository;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.model.User;
import com.example.barber_shop.data.remote.dto.request.UpdateProfileRequest;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import java.util.regex.Pattern;

public final class AdminProfileRemoteRepository {

    public static final int MIN_FULL_NAME_LENGTH = 2;

    public static final int MAX_FULL_NAME_LENGTH = 100;

    public static final int MAX_ADDRESS_LENGTH = 255;

    private static final Pattern PHONE_PATTERN =
            Pattern.compile("^(?:0|\\+84)[35789][0-9]{8}$");

    private static final Pattern DATE_PATTERN =
            Pattern.compile("^[0-9]{4}-[0-9]{2}-[0-9]{2}$");

    private static final Pattern UUID_PATTERN =
            Pattern.compile(
                    "^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-"
                            + "[0-9a-f]{4}-[0-9a-f]{12}$",
                    Pattern.CASE_INSENSITIVE
            );

    private static final TimeZone VIETNAM_TIME_ZONE =
            TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    private static final String INVALID_SESSION_MESSAGE =
            "Bạn cần đăng nhập bằng tài khoản ADMIN "
                    + "để sử dụng chức năng hồ sơ cá nhân.";

    private static final String SESSION_CHANGED_MESSAGE =
            "Phiên đăng nhập đã thay đổi hoặc hết hạn. "
                    + "Vui lòng đăng nhập lại.";

    private static final String UNKNOWN_UPDATE_MESSAGE =
            "Chưa xác định được kết quả cập nhật hồ sơ. "
                    + "Vui lòng tải lại thông tin trước khi thử lại.";

    private AdminProfileRemoteRepository() {
    }

    public interface ResultCallback<T> {

        void onSuccess(@NonNull T data);

        void onError(@NonNull String message);

        default void onUnknownResult(
                @NonNull String message
        ) {
            onError(message);
        }
    }

    public interface MutationCallback<T>
            extends ResultCallback<T> {

        @Override
        void onUnknownResult(
                @NonNull String message
        );
    }

    private static final class RequestSession {

        private final Context context;

        private final SessionManager sessionManager;

        private final SessionManager.SessionSnapshot snapshot;

        private RequestSession(
                @NonNull Context context
        ) {
            this.context =
                    context.getApplicationContext();

            sessionManager =
                    new SessionManager(this.context);

            snapshot =
                    sessionManager.getSessionSnapshot();
        }

        private boolean isCurrent() {

            return snapshot != null
                    && snapshot.isAuthenticated()
                    && SessionManager.ROLE_ADMIN.equals(
                    snapshot.getUserRole()
            )
                    && isValidUuid(
                    snapshot.getUserId()
            )
                    && sessionManager.isAdmin()
                    && sessionManager.isCurrentSession(
                    snapshot
            )
                    && sessionManager.hasAuthenticatedSession();
        }

        private boolean matchesUser(
                @Nullable User user
        ) {
            return snapshot != null
                    && isValidAdminProfile(user)
                    && snapshot.getUserId().equals(
                    user.getUserId()
            );
        }
    }

    public static void getMyProfile(
            @NonNull Context context,
            @NonNull ResultCallback<User> callback
    ) {
        RequestSession session =
                new RequestSession(context);

        if (!session.isCurrent()) {

            callback.onError(
                    INVALID_SESSION_MESSAGE
            );

            return;
        }

        UserRemoteRepository.getMyProfile(
                session.context,
                new UserRemoteRepository.UserCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull User user
                    ) {
                        if (!session.isCurrent()) {

                            callback.onError(
                                    SESSION_CHANGED_MESSAGE
                            );

                            return;
                        }

                        if (!session.matchesUser(user)) {

                            callback.onError(
                                    "Thông tin hồ sơ ADMIN "
                                            + "trả về không hợp lệ."
                            );

                            return;
                        }

                        callback.onSuccess(user);
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!session.isCurrent()) {

                            callback.onError(
                                    SESSION_CHANGED_MESSAGE
                            );

                            return;
                        }

                        callback.onError(
                                displayMessage(
                                        message,
                                        "Không thể tải hồ sơ cá nhân."
                                )
                        );
                    }
                }
        );
    }

    public static void updateMyProfile(
            @NonNull Context context,
            @NonNull UpdateProfileRequest request,
            @NonNull MutationCallback<User> callback
    ) {
        RequestSession session =
                new RequestSession(context);

        if (!session.isCurrent()) {

            callback.onError(
                    INVALID_SESSION_MESSAGE
            );

            return;
        }

        String validationError =
                validateProfileRequest(request);

        if (validationError != null) {

            callback.onError(validationError);

            return;
        }

        UpdateProfileRequest normalizedRequest =
                normalizeRequest(request);

        if (!session.isCurrent()) {

            callback.onError(
                    SESSION_CHANGED_MESSAGE
            );

            return;
        }

        UserRemoteRepository.updateMyProfile(
                session.context,
                normalizedRequest,
                new UserRemoteRepository.UserCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull User user
                    ) {
                        if (!session.isCurrent()) {

                            reportUnknownResult(
                                    SESSION_CHANGED_MESSAGE,
                                    callback
                            );

                            return;
                        }

                        if (!session.matchesUser(user)) {

                            reportUnknownResult(
                                    "Dữ liệu hồ sơ trả về "
                                            + "không thuộc tài khoản "
                                            + "ADMIN hiện tại.",
                                    callback
                            );

                            return;
                        }

                        if (!matchesUpdatedFields(
                                normalizedRequest,
                                user
                        )) {

                            reportUnknownResult(
                                    "Thông tin hồ sơ trả về "
                                            + "không khớp với "
                                            + "nội dung cập nhật.",
                                    callback
                            );

                            return;
                        }

                        callback.onSuccess(user);
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!session.isCurrent()) {

                            reportUnknownResult(
                                    SESSION_CHANGED_MESSAGE,
                                    callback
                            );

                            return;
                        }

                        reportUnknownResult(
                                displayMessage(
                                        message,
                                        "Không thể cập nhật hồ sơ."
                                ),
                                callback
                        );
                    }
                }
        );
    }

    @NonNull
    public static UpdateProfileRequest createUpdateRequest(
            @NonNull User currentUser,
            @Nullable String fullName,
            @Nullable String phoneNumber,
            @Nullable String birthDate,
            @Nullable String address
    ) {
        return new UpdateProfileRequest(
                getChangedValue(
                        currentUser.getFullName(),
                        fullName
                ),
                getChangedValue(
                        currentUser.getPhoneNumber(),
                        phoneNumber
                ),
                getChangedValue(
                        currentUser.getBirthDate(),
                        birthDate
                ),
                getChangedValue(
                        currentUser.getAddress(),
                        address
                )
        );
    }

    @Nullable
    private static String getChangedValue(
            @Nullable String oldValue,
            @Nullable String newValue
    ) {
        if (newValue == null) {

            return null;
        }

        if (containsNullCharacter(newValue)) {

            return newValue;
        }

        String normalizedOldValue =
                normalizeValue(oldValue);

        String normalizedNewValue =
                normalizeValue(newValue);

        if (normalizedOldValue.equals(
                normalizedNewValue
        )) {

            return null;
        }

        return normalizedNewValue;
    }

    @Nullable
    public static String validateProfileRequest(
            @Nullable UpdateProfileRequest request
    ) {
        if (request == null
                || !request.hasChanges()) {

            return "Không có thông tin nào cần cập nhật.";
        }

        String fullName =
                request.getFullName();

        if (fullName != null) {

            if (containsNullCharacter(fullName)) {

                return "Họ và tên chứa ký tự không hợp lệ.";
            }

            String normalizedName =
                    normalizeValue(fullName);

            if (normalizedName.length()
                    < MIN_FULL_NAME_LENGTH
                    || normalizedName.length()
                    > MAX_FULL_NAME_LENGTH) {

                return "Họ và tên phải từ 2 đến 100 ký tự.";
            }
        }

        String phoneNumber =
                request.getPhoneNumber();

        if (!isValidPhoneNumber(phoneNumber)) {

            return "Số điện thoại di động Việt Nam "
                    + "không hợp lệ.";
        }

        String birthDate =
                request.getBirthDate();

        if (!isValidBirthDate(birthDate)) {

            return "Ngày sinh không hợp lệ, "
                    + "phải có định dạng YYYY-MM-DD "
                    + "và không được lớn hơn ngày hiện tại.";
        }

        String address =
                request.getAddress();

        if (address != null) {

            if (containsNullCharacter(address)) {

                return "Địa chỉ chứa ký tự không hợp lệ.";
            }

            if (normalizeValue(address).length()
                    > MAX_ADDRESS_LENGTH) {

                return "Địa chỉ không được "
                        + "vượt quá 255 ký tự.";
            }
        }

        return null;
    }

    @NonNull
    private static UpdateProfileRequest normalizeRequest(
            @NonNull UpdateProfileRequest request
    ) {
        return new UpdateProfileRequest(
                normalizeNullable(
                        request.getFullName()
                ),
                normalizeNullable(
                        request.getPhoneNumber()
                ),
                normalizeNullable(
                        request.getBirthDate()
                ),
                normalizeNullable(
                        request.getAddress()
                )
        );
    }

    private static boolean matchesUpdatedFields(
            @NonNull UpdateProfileRequest request,
            @NonNull User user
    ) {
        return matchesOptionalField(
                request.getFullName(),
                user.getFullName()
        )
                && matchesOptionalField(
                request.getPhoneNumber(),
                user.getPhoneNumber()
        )
                && matchesOptionalField(
                request.getBirthDate(),
                user.getBirthDate()
        )
                && matchesOptionalField(
                request.getAddress(),
                user.getAddress()
        );
    }

    private static boolean matchesOptionalField(
            @Nullable String expected,
            @Nullable String actual
    ) {
        return expected == null
                || normalizeValue(expected).equals(
                normalizeValue(actual)
        );
    }

    public static boolean isValidAdminProfile(
            @Nullable User user
    ) {
        return user != null
                && isValidUuid(user.getUserId())
                && user.isAdmin()
                && user.isActive()
                && !normalizeValue(
                user.getFullName()
        ).isEmpty()
                && !normalizeValue(
                user.getEmail()
        ).isEmpty();
    }

    public static boolean isValidPhoneNumber(
            @Nullable String phoneNumber
    ) {
        if (containsNullCharacter(phoneNumber)) {

            return false;
        }

        String normalized =
                normalizeValue(phoneNumber);

        return normalized.isEmpty()
                || PHONE_PATTERN.matcher(
                normalized
        ).matches();
    }

    public static boolean isValidBirthDate(
            @Nullable String birthDate
    ) {
        if (containsNullCharacter(birthDate)) {

            return false;
        }

        String normalized =
                normalizeValue(birthDate);

        if (normalized.isEmpty()) {

            return true;
        }

        if (!DATE_PATTERN.matcher(
                normalized
        ).matches()) {

            return false;
        }

        int year = Integer.parseInt(
                normalized.substring(0, 4)
        );

        int month = Integer.parseInt(
                normalized.substring(5, 7)
        );

        int day = Integer.parseInt(
                normalized.substring(8, 10)
        );

        if (year < 1
                || month < 1
                || month > 12
                || day < 1) {

            return false;
        }

        int[] daysInMonth = {
                31,
                isLeapYear(year) ? 29 : 28,
                31,
                30,
                31,
                30,
                31,
                31,
                30,
                31,
                30,
                31
        };

        if (day > daysInMonth[month - 1]) {

            return false;
        }

        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        "yyyy-MM-dd",
                        Locale.US
                );

        formatter.setTimeZone(
                VIETNAM_TIME_ZONE
        );

        String today =
                formatter.format(new Date());

        return normalized.compareTo(today) <= 0;
    }

    private static boolean isLeapYear(
            int year
    ) {
        return year % 400 == 0
                || (year % 4 == 0
                && year % 100 != 0);
    }

    public static boolean isValidUuid(
            @Nullable String value
    ) {
        return value != null
                && UUID_PATTERN.matcher(value).matches();
    }

    private static boolean containsNullCharacter(
            @Nullable String value
    ) {
        return value != null
                && value.indexOf('\0') >= 0;
    }

    private static void reportUnknownResult(
            @NonNull String message,
            @NonNull MutationCallback<User> callback
    ) {
        callback.onUnknownResult(
                message
                        + "\n\n"
                        + UNKNOWN_UPDATE_MESSAGE
        );
    }

    @NonNull
    private static String displayMessage(
            @Nullable String message,
            @NonNull String fallback
    ) {
        String normalized =
                normalizeValue(message);

        return normalized.isEmpty()
                ? fallback
                : normalized;
    }

    @Nullable
    private static String normalizeNullable(
            @Nullable String value
    ) {
        return value == null
                ? null
                : normalizeValue(value);
    }

    @NonNull
    private static String normalizeValue(
            @Nullable String value
    ) {
        return value == null
                ? ""
                : value.trim();
    }
}