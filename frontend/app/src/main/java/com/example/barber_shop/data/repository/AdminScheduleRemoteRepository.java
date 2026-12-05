
package com.example.barber_shop.data.repository;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.api.ScheduleApi;
import com.example.barber_shop.data.remote.client.RetrofitClient;
import com.example.barber_shop.data.remote.dto.request.CreateTimeOffRequest;
import com.example.barber_shop.data.remote.dto.request.WeeklyScheduleRequest;
import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.TimeOffResponse;
import com.example.barber_shop.data.remote.dto.response.WeeklyScheduleResponse;
import com.google.gson.JsonParseException;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public final class AdminScheduleRemoteRepository {

    private static final Pattern UUID_PATTERN =
            Pattern.compile(
                    "^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$",
                    Pattern.CASE_INSENSITIVE
            );

    private static final String UNKNOWN_SCHEDULE_RESULT =
            "Chưa thể xác định lịch làm việc đã được lưu hay chưa. "
                    + "Vui lòng tải lại lịch làm việc trước khi lưu lại.";

    private static final String UNKNOWN_CREATE_TIME_OFF_RESULT =
            "Chưa thể xác định thời gian nghỉ đã được tạo hay chưa. "
                    + "Vui lòng tải lại danh sách thời gian nghỉ "
                    + "trước khi thực hiện lại.";

    private static final String UNKNOWN_DELETE_TIME_OFF_RESULT =
            "Chưa thể xác định thời gian nghỉ đã được xóa hay chưa. "
                    + "Vui lòng tải lại danh sách thời gian nghỉ "
                    + "trước khi thực hiện lại.";

    public interface ResultCallback<T> {

        void onSuccess(
                @NonNull T data
        );

        void onError(
                @NonNull String message
        );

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

    private interface RequestFactory<T> {

        Call<ApiResponse<T>> create(
                @NonNull ScheduleApi api
        );
    }

    private interface ResponseValidator<T> {

        @Nullable
        T validate(
                @NonNull T data
        );
    }

    private AdminScheduleRemoteRepository() {
    }

    public static void getWeeklySchedule(
            @NonNull Context context,
            @NonNull String barberId,
            @NonNull ResultCallback<WeeklyScheduleResponse> callback
    ) {
        String normalizedBarberId =
                normalizeId(barberId);

        if (normalizedBarberId == null) {

            callback.onError(
                    "Không xác định được Barber cần xem lịch làm việc."
            );

            return;
        }

        executeRequest(
                context,
                api -> api.getAdminWeeklySchedule(
                        normalizedBarberId
                ),
                schedule -> isValidWeeklySchedule(
                        schedule,
                        normalizedBarberId
                )
                        ? schedule
                        : null,
                callback,
                null
        );
    }

    public static void replaceWeeklySchedule(
            @NonNull Context context,
            @NonNull String barberId,
            @NonNull WeeklyScheduleRequest request,
            @NonNull MutationCallback<WeeklyScheduleResponse> callback
    ) {
        String normalizedBarberId =
                normalizeId(barberId);

        if (normalizedBarberId == null) {

            callback.onError(
                    "Không xác định được Barber cần cập nhật lịch làm việc."
            );

            return;
        }

        if (request == null || !request.isValid()) {

            callback.onError(
                    getWeeklyScheduleValidationError(
                            request
                    )
            );

            return;
        }

        executeRequest(
                context,
                api -> api.replaceAdminWeeklySchedule(
                        normalizedBarberId,
                        request
                ),
                schedule -> {

                    if (!isValidWeeklySchedule(
                            schedule,
                            normalizedBarberId
                    )) {

                        return null;
                    }

                    if (!schedule.hasConfiguredSchedule()) {

                        return null;
                    }

                    try {

                        WeeklyScheduleRequest savedRequest =
                                WeeklyScheduleRequest.fromResponse(
                                        schedule
                                );

                        return request.equals(savedRequest)
                                ? schedule
                                : null;

                    } catch (IllegalArgumentException exception) {

                        return null;
                    }
                },
                callback,
                UNKNOWN_SCHEDULE_RESULT
        );
    }

    public static void getTimeOff(
            @NonNull Context context,
            @NonNull String barberId,
            @NonNull ResultCallback<List<TimeOffResponse>> callback
    ) {
        String normalizedBarberId =
                normalizeId(barberId);

        if (normalizedBarberId == null) {

            callback.onError(
                    "Không xác định được Barber cần xem thời gian nghỉ."
            );

            return;
        }

        executeRequest(
                context,
                api -> api.getAdminTimeOff(
                        normalizedBarberId
                ),
                timeOffList -> validateTimeOffList(
                        timeOffList,
                        normalizedBarberId
                ),
                callback,
                null
        );
    }

    public static void createTimeOff(
            @NonNull Context context,
            @NonNull String barberId,
            @NonNull CreateTimeOffRequest request,
            @NonNull MutationCallback<TimeOffResponse> callback
    ) {
        String normalizedBarberId =
                normalizeId(barberId);

        if (normalizedBarberId == null) {

            callback.onError(
                    "Không xác định được Barber cần tạo thời gian nghỉ."
            );

            return;
        }

        String validationError =
                getCreateTimeOffValidationError(
                        request
                );

        if (validationError != null) {

            callback.onError(validationError);

            return;
        }

        executeRequest(
                context,
                api -> api.createAdminTimeOff(
                        normalizedBarberId,
                        request
                ),
                timeOff -> matchesCreatedTimeOff(
                        timeOff,
                        normalizedBarberId,
                        request
                )
                        ? timeOff
                        : null,
                callback,
                UNKNOWN_CREATE_TIME_OFF_RESULT
        );
    }

    public static void deleteTimeOff(
            @NonNull Context context,
            @NonNull String barberId,
            @NonNull String timeOffId,
            @NonNull MutationCallback<TimeOffResponse> callback
    ) {
        String normalizedBarberId =
                normalizeId(barberId);

        String normalizedTimeOffId =
                normalizeId(timeOffId);

        if (normalizedBarberId == null) {

            callback.onError(
                    "Không xác định được Barber."
            );

            return;
        }

        if (normalizedTimeOffId == null) {

            callback.onError(
                    "Không xác định được thời gian nghỉ cần xóa."
            );

            return;
        }

        executeRequest(
                context,
                api -> api.deleteAdminTimeOff(
                        normalizedBarberId,
                        normalizedTimeOffId
                ),
                timeOff -> matchesDeletedTimeOff(
                        timeOff,
                        normalizedBarberId,
                        normalizedTimeOffId
                )
                        ? timeOff
                        : null,
                callback,
                UNKNOWN_DELETE_TIME_OFF_RESULT
        );
    }

    private static <T> void executeRequest(
            @NonNull Context context,
            @NonNull RequestFactory<T> requestFactory,
            @NonNull ResponseValidator<T> responseValidator,
            @NonNull ResultCallback<T> callback,
            @Nullable String unknownResultMessage
    ) {
        Context appContext =
                context.getApplicationContext();

        SessionManager sessionManager =
                new SessionManager(appContext);

        SessionManager.SessionSnapshot snapshot =
                sessionManager.getSessionSnapshot();

        String sessionError =
                getSessionError(snapshot);

        if (sessionError != null) {

            callback.onError(sessionError);

            return;
        }

        if (!sessionManager.isCurrentSession(snapshot)) {

            callback.onError(
                    "Phiên đăng nhập đã thay đổi. "
                            + "Vui lòng tải lại dữ liệu."
            );

            return;
        }

        Call<ApiResponse<T>> request;

        try {

            ScheduleApi api =
                    RetrofitClient
                            .getAuthenticatedInstance(appContext)
                            .create(ScheduleApi.class);

            request =
                    requestFactory.create(api);

            request.request();

        } catch (RuntimeException exception) {

            callback.onError(
                    "Không thể khởi tạo yêu cầu đến Backend."
            );

            return;
        }

        if (!sessionManager.isCurrentSession(snapshot)) {

            request.cancel();

            callback.onError(
                    "Phiên đăng nhập đã thay đổi. "
                            + "Vui lòng tải lại dữ liệu."
            );

            return;
        }

        try {

            request.enqueue(
                    new Callback<ApiResponse<T>>() {

                        @Override
                        public void onResponse(
                                @NonNull Call<ApiResponse<T>> call,
                                @NonNull Response<ApiResponse<T>> response
                        ) {
                            if (!sessionManager.isCurrentSession(
                                    snapshot
                            )) {

                                closeErrorBody(response);

                                reportFailure(
                                        callback,
                                        unknownResultMessage,
                                        "Phiên đăng nhập đã thay đổi "
                                                + "hoặc hết hạn."
                                );

                                return;
                            }

                            if (call.isCanceled()) {

                                closeErrorBody(response);

                                reportFailure(
                                        callback,
                                        unknownResultMessage,
                                        "Yêu cầu đã bị hủy."
                                );

                                return;
                            }

                            if (!response.isSuccessful()) {

                                String message =
                                        getHttpError(response);

                                if (!sessionManager.isCurrentSession(
                                        snapshot
                                )) {

                                    reportFailure(
                                            callback,
                                            unknownResultMessage,
                                            "Phiên đăng nhập đã thay đổi "
                                                    + "hoặc hết hạn."
                                    );

                                    return;
                                }

                                if (unknownResultMessage != null
                                        && !isDefiniteRejection(
                                        response.code()
                                )) {

                                    reportFailure(
                                            callback,
                                            unknownResultMessage,
                                            message
                                    );

                                } else {

                                    callback.onError(message);
                                }

                                return;
                            }

                            ApiResponse<T> body =
                                    response.body();

                            if (body == null) {

                                reportFailure(
                                        callback,
                                        unknownResultMessage,
                                        "Backend không trả về dữ liệu."
                                );

                                return;
                            }

                            if (!body.isSuccess()) {

                                reportFailure(
                                        callback,
                                        unknownResultMessage,
                                        displayMessage(
                                                body.getMessage(),
                                                "Backend không xác nhận "
                                                        + "yêu cầu thành công."
                                        )
                                );

                                return;
                            }

                            T data = body.getData();

                            if (data == null) {

                                reportFailure(
                                        callback,
                                        unknownResultMessage,
                                        "Dữ liệu trả về từ Backend "
                                                + "không hợp lệ."
                                );

                                return;
                            }

                            T validatedData;

                            try {

                                validatedData =
                                        responseValidator.validate(
                                                data
                                        );

                            } catch (RuntimeException exception) {

                                validatedData = null;
                            }

                            if (validatedData == null) {

                                reportFailure(
                                        callback,
                                        unknownResultMessage,
                                        "Dữ liệu Backend trả về "
                                                + "không khớp với yêu cầu."
                                );

                                return;
                            }

                            if (!sessionManager.isCurrentSession(
                                    snapshot
                            )) {

                                reportFailure(
                                        callback,
                                        unknownResultMessage,
                                        "Phiên đăng nhập đã thay đổi "
                                                + "hoặc hết hạn."
                                );

                                return;
                            }

                            callback.onSuccess(validatedData);
                        }

                        @Override
                        public void onFailure(
                                @NonNull Call<ApiResponse<T>> call,
                                @NonNull Throwable throwable
                        ) {
                            if (!sessionManager.isCurrentSession(
                                    snapshot
                            )) {

                                reportFailure(
                                        callback,
                                        unknownResultMessage,
                                        "Phiên đăng nhập đã thay đổi "
                                                + "hoặc hết hạn."
                                );

                                return;
                            }

                            if (call.isCanceled()) {

                                reportFailure(
                                        callback,
                                        unknownResultMessage,
                                        "Yêu cầu đã bị hủy."
                                );

                                return;
                            }

                            if (throwable instanceof
                                    RetrofitClient.SessionRequestException) {

                                reportFailure(
                                        callback,
                                        unknownResultMessage,
                                        displayMessage(
                                                throwable.getMessage(),
                                                "Không thể xác thực "
                                                        + "phiên đăng nhập."
                                        )
                                );

                                return;
                            }

                            if (throwable instanceof JsonParseException) {

                                reportFailure(
                                        callback,
                                        unknownResultMessage,
                                        "Không thể đọc dữ liệu "
                                                + "trả về từ Backend."
                                );

                                return;
                            }

                            reportFailure(
                                    callback,
                                    unknownResultMessage,
                                    "Không thể kết nối đến Backend. "
                                            + "Vui lòng kiểm tra kết nối mạng."
                            );
                        }
                    }
            );

        } catch (RuntimeException exception) {

            request.cancel();

            reportFailure(
                    callback,
                    unknownResultMessage,
                    "Không thể thực hiện yêu cầu đến Backend."
            );
        }
    }

    private static <T> void reportFailure(
            @NonNull ResultCallback<T> callback,
            @Nullable String unknownResultMessage,
            @NonNull String message
    ) {
        if (unknownResultMessage != null) {

            callback.onUnknownResult(
                    message
                            + "\n\n"
                            + unknownResultMessage
            );

        } else {

            callback.onError(message);
        }
    }

    private static boolean isValidWeeklySchedule(
            @Nullable WeeklyScheduleResponse schedule,
            @NonNull String expectedBarberId
    ) {
        return schedule != null
                && schedule.isValid()
                && expectedBarberId.equalsIgnoreCase(
                schedule.getBarberId()
        );
    }

    @Nullable
    private static List<TimeOffResponse> validateTimeOffList(
            @Nullable List<TimeOffResponse> timeOffList,
            @NonNull String expectedBarberId
    ) {
        if (timeOffList == null) {

            return null;
        }

        Set<String> usedIds =
                new HashSet<>();

        List<TimeOffResponse> validatedList =
                new ArrayList<>();

        for (TimeOffResponse timeOff : timeOffList) {

            if (timeOff == null
                    || !timeOff.isValid()) {

                return null;
            }

            if (!expectedBarberId.equalsIgnoreCase(
                    timeOff.getBarberId()
            )) {

                return null;
            }

            String normalizedId =
                    normalizeId(timeOff.getId());

            if (normalizedId == null
                    || !usedIds.add(normalizedId)) {

                return null;
            }

            validatedList.add(timeOff);
        }

        validatedList.sort(
                (first, second) -> Long.compare(
                        first.getStartTimestamp(),
                        second.getStartTimestamp()
                )
        );

        return Collections.unmodifiableList(
                validatedList
        );
    }

    private static boolean matchesCreatedTimeOff(
            @Nullable TimeOffResponse timeOff,
            @NonNull String expectedBarberId,
            @NonNull CreateTimeOffRequest request
    ) {
        if (timeOff == null
                || !timeOff.isValid()) {

            return false;
        }

        if (!expectedBarberId.equalsIgnoreCase(
                timeOff.getBarberId()
        )) {

            return false;
        }

        if (!Objects.equals(
                request.getStartTimestamp(),
                timeOff.getStartTimestamp()
        )) {

            return false;
        }

        if (!Objects.equals(
                request.getEndTimestamp(),
                timeOff.getEndTimestamp()
        )) {

            return false;
        }

        return Objects.equals(
                normalizeOptional(
                        request.getReason()
                ),
                normalizeOptional(
                        timeOff.getReason()
                )
        );
    }

    private static boolean matchesDeletedTimeOff(
            @Nullable TimeOffResponse timeOff,
            @NonNull String expectedBarberId,
            @NonNull String expectedTimeOffId
    ) {
        return timeOff != null
                && timeOff.isValid()
                && expectedBarberId.equalsIgnoreCase(
                timeOff.getBarberId()
        )
                && expectedTimeOffId.equalsIgnoreCase(
                timeOff.getId()
        );
    }

    @NonNull
    private static String getWeeklyScheduleValidationError(
            @Nullable WeeklyScheduleRequest request
    ) {
        if (request == null) {

            return "Chưa có cấu hình lịch làm việc cần lưu.";
        }

        if (request.hasDuplicateWorkingDays()) {

            return "Cấu hình có ngày làm việc bị trùng lặp.";
        }

        if (!request.hasValidWorkingDays()) {

            return "Lịch làm việc không hợp lệ. "
                    + "Mỗi tuần có tối đa 7 ngày, "
                    + "mỗi ngày làm việc có từ 1 đến 8 ca. "
                    + "Giờ kết thúc phải sau giờ bắt đầu "
                    + "và các ca không được chồng lấn.";
        }

        return "Cấu hình lịch làm việc không hợp lệ.";
    }

    @Nullable
    private static String getCreateTimeOffValidationError(
            @Nullable CreateTimeOffRequest request
    ) {
        if (request == null) {

            return "Chưa có thông tin thời gian nghỉ.";
        }

        if (request.getStartTimestamp() == null) {

            return "Thời điểm bắt đầu nghỉ không hợp lệ.";
        }

        if (request.getEndTimestamp() == null) {

            return "Thời điểm kết thúc nghỉ không hợp lệ.";
        }

        if (!request.hasValidTimeRange()) {

            return "Thời điểm kết thúc nghỉ phải sau "
                    + "thời điểm bắt đầu nghỉ.";
        }

        if (!request.isFutureTimeOff(
                System.currentTimeMillis()
        )) {

            return "Thời điểm bắt đầu nghỉ phải nằm trong tương lai.";
        }

        if (!request.hasValidReason()) {

            return "Lý do nghỉ không được vượt quá "
                    + CreateTimeOffRequest.MAX_REASON_LENGTH
                    + " ký tự và không được chứa ký tự không hợp lệ.";
        }

        return null;
    }

    @Nullable
    private static String getSessionError(
            @Nullable SessionManager.SessionSnapshot snapshot
    ) {
        if (snapshot == null) {

            return "Vui lòng đăng nhập để quản lý lịch làm việc.";
        }

        if (!snapshot.isAuthenticated()) {

            return "Phiên đăng nhập không còn hợp lệ. "
                    + "Vui lòng đăng nhập lại.";
        }

        if (!SessionManager.ROLE_ADMIN.equals(
                snapshot.getUserRole()
        )) {

            return "Tài khoản không có quyền quản lý "
                    + "lịch làm việc của Barber.";
        }

        return null;
    }

    private static boolean isDefiniteRejection(
            int statusCode
    ) {
        switch (statusCode) {

            case 400:
            case 401:
            case 403:
            case 404:
            case 405:
            case 409:
            case 422:
            case 429:

                return true;

            default:

                return false;
        }
    }

    @NonNull
    private static String getHttpError(
            @NonNull Response<?> response
    ) {
        int statusCode =
                response.code();

        String backendMessage =
                readBackendErrorMessage(response);

        if (statusCode >= 500) {

            return "Máy chủ đang gặp sự cố. "
                    + "(HTTP " + statusCode + ").";
        }

        String translatedMessage =
                translateBackendMessage(
                        backendMessage
                );

        if (translatedMessage != null) {

            return translatedMessage;
        }

        switch (statusCode) {

            case 400:
            case 422:

                return displayMessage(
                        backendMessage,
                        "Thông tin yêu cầu không hợp lệ."
                );

            case 401:

                return "Phiên đăng nhập không còn hợp lệ. "
                        + "Vui lòng đăng nhập lại.";

            case 403:

                return "Tài khoản không có quyền "
                        + "quản lý lịch làm việc.";

            case 404:

                return displayMessage(
                        backendMessage,
                        "Không tìm thấy dữ liệu yêu cầu."
                );

            case 405:

                return "Backend không hỗ trợ phương thức yêu cầu này.";

            case 409:

                return displayMessage(
                        backendMessage,
                        "Dữ liệu lịch làm việc đang có xung đột."
                );

            case 429:

                return "Bạn đang gửi quá nhiều yêu cầu. "
                        + "Vui lòng thử lại sau.";

            default:

                return displayMessage(
                        backendMessage,
                        "Không thể xử lý yêu cầu "
                                + "(HTTP "
                                + statusCode
                                + ")."
                );
        }
    }

    @Nullable
    private static String readBackendErrorMessage(
            @NonNull Response<?> response
    ) {
        ResponseBody errorBody =
                response.errorBody();

        if (errorBody == null) {

            return null;
        }

        try (ResponseBody body = errorBody) {

            JSONObject json =
                    new JSONObject(body.string());

            return normalizeOptional(
                    json.optString("message", "")
            );

        } catch (Exception exception) {

            return null;
        }
    }

    private static void closeErrorBody(
            @NonNull Response<?> response
    ) {
        ResponseBody errorBody =
                response.errorBody();

        if (errorBody != null) {

            errorBody.close();
        }
    }

    @Nullable
    private static String translateBackendMessage(
            @Nullable String message
    ) {
        String normalized =
                normalizeOptional(message);

        if (normalized == null) {

            return null;
        }

        switch (normalized.toLowerCase(Locale.ROOT)) {

            case "validation failed":

                return "Dữ liệu gửi lên không hợp lệ. "
                        + "Vui lòng kiểm tra lại thông tin.";

            case "invalid barber id":

                return "Mã Barber không hợp lệ.";

            case "barber not found":

                return "Không tìm thấy Barber.";

            case "barber branch not found":

                return "Không tìm thấy chi nhánh của Barber.";

            case "working days must be an array":

                return "Danh sách ngày làm việc không hợp lệ.";

            case "invalid working shift":

                return "Thông tin ca làm việc không hợp lệ.";

            case "working shifts must be within branch opening hours":

                return "Ca làm việc phải nằm trong "
                        + "khung giờ hoạt động của chi nhánh.";

            case "branch working hours are not configured correctly":

                return "Giờ hoạt động của chi nhánh "
                        + "chưa được cấu hình hợp lệ.";

            case "cannot change weekly schedule while active bookings fall outside the new working shifts":

                return "Không thể cập nhật lịch làm việc "
                        + "vì còn lịch hẹn chưa hoàn thành "
                        + "nằm ngoài các ca làm việc mới.";

            case "invalid time-off information":

                return "Thông tin thời gian nghỉ không hợp lệ.";

            case "invalid time-off period":

                return "Khoảng thời gian nghỉ không hợp lệ.";

            case "time off must start in the future":

                return "Thời điểm bắt đầu nghỉ "
                        + "phải nằm trong tương lai.";

            case "another time-off request is being processed":

                return "Một yêu cầu tạo thời gian nghỉ "
                        + "của Barber đang được xử lý.";

            case "time-off period overlaps with an existing time-off period":

                return "Thời gian nghỉ bị trùng "
                        + "với khoảng thời gian nghỉ đã tồn tại.";

            case "time-off period overlaps with an existing booking":

                return "Thời gian nghỉ bị trùng "
                        + "với lịch hẹn hiện có của Barber.";

            case "time-off period not found":

                return "Không tìm thấy thời gian nghỉ.";

            case "authentication required":

                return "Vui lòng đăng nhập để tiếp tục.";

            case "user not found":

                return "Không tìm thấy tài khoản đăng nhập.";

            case "access denied":

                return "Tài khoản không có quyền "
                        + "thực hiện chức năng này.";

            default:

                return null;
        }
    }

    @NonNull
    private static String displayMessage(
            @Nullable String message,
            @NonNull String fallback
    ) {
        String normalized =
                normalizeOptional(message);

        if (normalized == null) {

            return fallback;
        }

        String translated =
                translateBackendMessage(normalized);

        return translated == null
                ? normalized
                : translated;
    }

    @Nullable
    private static String normalizeId(
            @Nullable String value
    ) {
        String normalized =
                normalizeOptional(value);

        if (normalized == null
                || !UUID_PATTERN.matcher(normalized).matches()) {

            return null;
        }

        return normalized.toLowerCase(Locale.ROOT);
    }

    @Nullable
    private static String normalizeOptional(
            @Nullable String value
    ) {
        if (value == null
                || value.trim().isEmpty()) {

            return null;
        }

        return value.trim();
    }
}
