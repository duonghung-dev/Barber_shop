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
import com.example.barber_shop.data.remote.dto.response.AvailabilityResponse;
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

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public final class BarberScheduleRemoteRepository {

    private static final String UNKNOWN_SAVE_RESULT =
            "Chưa thể xác định lịch làm việc đã được lưu hay chưa. "
                    + "Vui lòng tải lại cấu hình từ hệ thống trước khi lưu lại.";

    private static final String UNKNOWN_CREATE_TIME_OFF_RESULT =
            "Chưa thể xác định thời gian nghỉ đã được tạo hay chưa. "
                    + "Vui lòng tải lại danh sách thời gian nghỉ "
                    + "trước khi đăng ký lại.";

    private static final String UNKNOWN_DELETE_TIME_OFF_RESULT =
            "Chưa thể xác định thời gian nghỉ đã được xóa hay chưa. "
                    + "Vui lòng tải lại danh sách thời gian nghỉ "
                    + "trước khi thực hiện lại.";

    public interface WeeklyScheduleCallback {

        void onSuccess(
                @NonNull WeeklyScheduleResponse schedule
        );

        void onError(
                @NonNull String message
        );
    }

    public interface TimeOffListCallback {

        void onSuccess(
                @NonNull List<TimeOffResponse> timeOffList
        );

        void onError(
                @NonNull String message
        );
    }

    public interface AvailabilityCallback {

        void onSuccess(
                @NonNull AvailabilityResponse availability
        );

        void onError(
                @NonNull String message
        );
    }

    public interface WeeklyScheduleUpdateCallback {

        void onSuccess(
                @NonNull WeeklyScheduleResponse schedule
        );

        void onError(
                @NonNull String message
        );

        void onUnknownResult(
                @NonNull String message
        );
    }

    public interface TimeOffMutationCallback {

        void onSuccess(
                @NonNull TimeOffResponse timeOff
        );

        void onError(
                @NonNull String message
        );

        void onUnknownResult(
                @NonNull String message
        );
    }

    private interface RequestFactory<T> {

        Call<ApiResponse<T>> create(
                @NonNull ScheduleApi api
        );
    }

    private interface DataCallback<T> {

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

    private BarberScheduleRemoteRepository() {
    }

    public static void getMyWeeklySchedule(
            @NonNull Context context,
            @NonNull WeeklyScheduleCallback callback
    ) {
        executeRequest(
                context,
                true,
                false,
                ScheduleApi::getMyWeeklyScheduleDetails,
                new DataCallback<WeeklyScheduleResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull WeeklyScheduleResponse schedule
                    ) {
                        if (!schedule.isValid()) {
                            callback.onError(
                                    "Dữ liệu lịch làm việc từ Backend không hợp lệ."
                            );
                            return;
                        }

                        callback.onSuccess(schedule);
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        callback.onError(message);
                    }
                }
        );
    }

    public static void getMyTimeOff(
            @NonNull Context context,
            @NonNull TimeOffListCallback callback
    ) {
        loadMyTimeOff(
                context,
                null,
                callback
        );
    }

    public static void getMyTimeOff(
            @NonNull Context context,
            @NonNull String expectedBarberId,
            @NonNull TimeOffListCallback callback
    ) {
        if (!AvailabilityResponse.isValidUuid(
                expectedBarberId
        )) {
            callback.onError(
                    "Không xác định được hồ sơ Barber."
            );
            return;
        }

        loadMyTimeOff(
                context,
                expectedBarberId,
                callback
        );
    }

    private static void loadMyTimeOff(
            @NonNull Context context,
            @Nullable String expectedBarberId,
            @NonNull TimeOffListCallback callback
    ) {
        executeRequest(
                context,
                true,
                false,
                ScheduleApi::getMyTimeOffDetails,
                new DataCallback<List<TimeOffResponse>>() {

                    @Override
                    public void onSuccess(
                            @NonNull List<TimeOffResponse> timeOffList
                    ) {
                        if (!isValidTimeOffList(
                                timeOffList,
                                expectedBarberId
                        )) {
                            callback.onError(
                                    "Danh sách thời gian nghỉ từ Backend "
                                            + "không hợp lệ hoặc không thuộc "
                                            + "hồ sơ Barber hiện tại."
                            );
                            return;
                        }

                        List<TimeOffResponse> result =
                                new ArrayList<>(timeOffList);

                        result.sort(
                                (first, second) -> Long.compare(
                                        first.getStartTimestamp(),
                                        second.getStartTimestamp()
                                )
                        );

                        callback.onSuccess(
                                Collections.unmodifiableList(result)
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        callback.onError(message);
                    }
                }
        );
    }

    public static void replaceMyWeeklySchedule(
            @NonNull Context context,
            @NonNull String expectedBarberId,
            @NonNull WeeklyScheduleRequest request,
            @NonNull WeeklyScheduleUpdateCallback callback
    ) {
        if (!AvailabilityResponse.isValidUuid(
                expectedBarberId
        )) {
            callback.onError(
                    "Không xác định được hồ sơ Barber."
            );
            return;
        }

        if (request == null || !request.isValid()) {
            callback.onError(
                    getWeeklyScheduleValidationError(request)
            );
            return;
        }

        executeRequest(
                context,
                true,
                true,
                api -> api.replaceMyWeeklySchedule(request),
                new DataCallback<WeeklyScheduleResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull WeeklyScheduleResponse schedule
                    ) {
                        if (!schedule.isValid()
                                || !expectedBarberId.equalsIgnoreCase(
                                schedule.getBarberId()
                        )) {

                            callback.onUnknownResult(
                                    UNKNOWN_SAVE_RESULT
                            );
                            return;
                        }

                        WeeklyScheduleRequest savedRequest;

                        try {
                            savedRequest =
                                    WeeklyScheduleRequest.fromResponse(
                                            schedule
                                    );

                        } catch (IllegalArgumentException exception) {

                            callback.onUnknownResult(
                                    UNKNOWN_SAVE_RESULT
                            );
                            return;
                        }

                        if (!request.equals(savedRequest)) {
                            callback.onUnknownResult(
                                    "Cấu hình Backend trả về không khớp "
                                            + "với lịch làm việc đã gửi. "
                                            + UNKNOWN_SAVE_RESULT
                            );
                            return;
                        }

                        callback.onSuccess(schedule);
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        callback.onError(message);
                    }

                    @Override
                    public void onUnknownResult(
                            @NonNull String message
                    ) {
                        callback.onUnknownResult(message);
                    }
                }
        );
    }

    public static void createMyTimeOff(
            @NonNull Context context,
            @NonNull String expectedBarberId,
            @NonNull CreateTimeOffRequest request,
            @NonNull TimeOffMutationCallback callback
    ) {
        if (!AvailabilityResponse.isValidUuid(
                expectedBarberId
        )) {
            callback.onError(
                    "Không xác định được hồ sơ Barber."
            );
            return;
        }

        String validationError =
                getCreateTimeOffValidationError(request);

        if (validationError != null) {
            callback.onError(validationError);
            return;
        }

        executeRequest(
                context,
                true,
                true,
                UNKNOWN_CREATE_TIME_OFF_RESULT,
                api -> api.createMyTimeOff(request),
                new DataCallback<TimeOffResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull TimeOffResponse timeOff
                    ) {
                        if (!matchesCreatedTimeOff(
                                timeOff,
                                expectedBarberId,
                                request
                        )) {
                            callback.onUnknownResult(
                                    "Dữ liệu thời gian nghỉ trả về "
                                            + "không khớp với yêu cầu đã gửi. "
                                            + UNKNOWN_CREATE_TIME_OFF_RESULT
                            );
                            return;
                        }

                        callback.onSuccess(timeOff);
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        callback.onError(message);
                    }

                    @Override
                    public void onUnknownResult(
                            @NonNull String message
                    ) {
                        callback.onUnknownResult(message);
                    }
                }
        );
    }

    public static void deleteMyTimeOff(
            @NonNull Context context,
            @NonNull String expectedBarberId,
            @NonNull String timeOffId,
            @NonNull TimeOffMutationCallback callback
    ) {
        if (!AvailabilityResponse.isValidUuid(
                expectedBarberId
        )) {
            callback.onError(
                    "Không xác định được hồ sơ Barber."
            );
            return;
        }

        if (!AvailabilityResponse.isValidUuid(
                timeOffId
        )) {
            callback.onError(
                    "Mã thời gian nghỉ không hợp lệ."
            );
            return;
        }

        executeRequest(
                context,
                true,
                true,
                UNKNOWN_DELETE_TIME_OFF_RESULT,
                api -> api.deleteMyTimeOff(timeOffId),
                new DataCallback<TimeOffResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull TimeOffResponse timeOff
                    ) {
                        if (!matchesDeletedTimeOff(
                                timeOff,
                                expectedBarberId,
                                timeOffId
                        )) {
                            callback.onUnknownResult(
                                    "Dữ liệu bản ghi vừa xóa "
                                            + "không khớp với yêu cầu. "
                                            + UNKNOWN_DELETE_TIME_OFF_RESULT
                            );
                            return;
                        }

                        callback.onSuccess(timeOff);
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        callback.onError(message);
                    }

                    @Override
                    public void onUnknownResult(
                            @NonNull String message
                    ) {
                        callback.onUnknownResult(message);
                    }
                }
        );
    }

    public static void getAvailability(
            @NonNull Context context,
            @NonNull String barberId,
            @NonNull String serviceId,
            @NonNull String date,
            @NonNull AvailabilityCallback callback
    ) {
        if (!AvailabilityResponse.isValidUuid(
                barberId
        )) {
            callback.onError(
                    "Mã hồ sơ Barber không hợp lệ."
            );
            return;
        }

        if (!AvailabilityResponse.isValidUuid(
                serviceId
        )) {
            callback.onError(
                    "Vui lòng lựa chọn dịch vụ hợp lệ."
            );
            return;
        }

        if (!AvailabilityResponse.isValidDate(date)) {
            callback.onError(
                    "Ngày tra cứu không hợp lệ."
            );
            return;
        }

        executeRequest(
                context,
                false,
                false,
                api -> api.getAvailability(
                        barberId,
                        serviceId,
                        date
                ),
                new DataCallback<AvailabilityResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull AvailabilityResponse availability
                    ) {
                        if (!availability.matchesQuery(
                                barberId,
                                serviceId,
                                date
                        )) {
                            callback.onError(
                                    "Dữ liệu khung giờ trống không hợp lệ "
                                            + "hoặc không đúng thông tin tra cứu."
                            );
                            return;
                        }

                        callback.onSuccess(availability);
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        callback.onError(message);
                    }
                }
        );
    }

    private static <T> void executeRequest(
            @NonNull Context context,
            boolean requiresAuthentication,
            boolean isMutation,
            @NonNull RequestFactory<T> requestFactory,
            @NonNull DataCallback<T> callback
    ) {
        executeRequest(
                context,
                requiresAuthentication,
                isMutation,
                UNKNOWN_SAVE_RESULT,
                requestFactory,
                callback
        );
    }

    private static <T> void executeRequest(
            @NonNull Context context,
            boolean requiresAuthentication,
            boolean isMutation,
            @NonNull String unknownResultMessage,
            @NonNull RequestFactory<T> requestFactory,
            @NonNull DataCallback<T> callback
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
            ScheduleApi api;

            if (requiresAuthentication) {

                api = RetrofitClient
                        .getAuthenticatedInstance(appContext)
                        .create(ScheduleApi.class);

            } else {

                api = RetrofitClient
                        .getInstance()
                        .create(ScheduleApi.class);
            }

            request = requestFactory.create(api);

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

                            reportUncertainFailure(
                                    isMutation,
                                    unknownResultMessage,
                                    callback,
                                    "Phiên đăng nhập đã thay đổi hoặc hết hạn."
                            );
                            return;
                        }

                        if (!response.isSuccessful()) {

                            String message =
                                    getHttpError(response);

                            closeErrorBody(response);

                            if (!sessionManager.isCurrentSession(
                                    snapshot
                            )) {
                                reportUncertainFailure(
                                        isMutation,
                                        unknownResultMessage,
                                        callback,
                                        "Phiên đăng nhập đã thay đổi hoặc hết hạn."
                                );
                                return;
                            }

                            if (isMutation
                                    && !isDefiniteRejection(
                                    response.code()
                            )) {

                                callback.onUnknownResult(
                                        message
                                                + " "
                                                + unknownResultMessage
                                );

                            } else {

                                callback.onError(message);
                            }

                            return;
                        }

                        ApiResponse<T> body =
                                response.body();

                        if (body == null) {
                            reportUncertainFailure(
                                    isMutation,
                                    unknownResultMessage,
                                    callback,
                                    "Backend không trả về dữ liệu."
                            );
                            return;
                        }

                        if (!body.isSuccess()) {

                            String message =
                                    normalizeOptional(
                                            body.getMessage()
                                    );

                            String translatedMessage =
                                    translateBackendMessage(
                                            message
                                    );

                            if (translatedMessage != null) {
                                message = translatedMessage;
                            }

                            reportUncertainFailure(
                                    isMutation,
                                    unknownResultMessage,
                                    callback,
                                    message == null
                                            ? "Không thể xử lý yêu cầu."
                                            : message
                            );
                            return;
                        }

                        T data =
                                body.getData();

                        if (data == null) {
                            reportUncertainFailure(
                                    isMutation,
                                    unknownResultMessage,
                                    callback,
                                    "Dữ liệu trả về từ Backend không hợp lệ."
                            );
                            return;
                        }

                        if (!sessionManager.isCurrentSession(
                                snapshot
                        )) {
                            reportUncertainFailure(
                                    isMutation,
                                    unknownResultMessage,
                                    callback,
                                    "Phiên đăng nhập đã thay đổi hoặc hết hạn."
                            );
                            return;
                        }

                        callback.onSuccess(data);
                    }

                    @Override
                    public void onFailure(
                            @NonNull Call<ApiResponse<T>> call,
                            @NonNull Throwable throwable
                    ) {
                        if (!sessionManager.isCurrentSession(
                                snapshot
                        )) {
                            reportUncertainFailure(
                                    isMutation,
                                    unknownResultMessage,
                                    callback,
                                    "Phiên đăng nhập đã thay đổi hoặc hết hạn."
                            );
                            return;
                        }

                        if (call.isCanceled()) {
                            reportUncertainFailure(
                                    isMutation,
                                    unknownResultMessage,
                                    callback,
                                    "Yêu cầu đã bị hủy."
                            );
                            return;
                        }

                        if (throwable instanceof
                                RetrofitClient.SessionRequestException) {

                            String message =
                                    normalizeOptional(
                                            throwable.getMessage()
                                    );

                            reportUncertainFailure(
                                    isMutation,
                                    unknownResultMessage,
                                    callback,
                                    message == null
                                            ? "Không thể xác thực phiên đăng nhập."
                                            : message
                            );
                            return;
                        }

                        if (throwable instanceof JsonParseException) {
                            reportUncertainFailure(
                                    isMutation,
                                    unknownResultMessage,
                                    callback,
                                    "Không thể xử lý dữ liệu từ Backend."
                            );
                            return;
                        }

                        reportUncertainFailure(
                                isMutation,
                                unknownResultMessage,
                                callback,
                                "Không thể kết nối đến Backend. "
                                        + "Vui lòng kiểm tra kết nối mạng."
                        );
                    }
                }
        );
    }

    private static <T> void reportUncertainFailure(
            boolean isMutation,
            @NonNull String unknownResultMessage,
            @NonNull DataCallback<T> callback,
            @NonNull String message
    ) {
        if (isMutation) {

            callback.onUnknownResult(
                    message
                            + " "
                            + unknownResultMessage
            );

        } else {

            callback.onError(message);
        }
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
            return "Cấu hình lịch làm việc không hợp lệ. "
                    + "Mỗi ngày làm việc phải có từ 1 đến 8 ca, "
                    + "giờ kết thúc phải lớn hơn giờ bắt đầu "
                    + "và các ca không được chồng chéo.";
        }

        return "Cấu hình lịch làm việc không hợp lệ.";
    }

    @Nullable
    private static String getCreateTimeOffValidationError(
            @Nullable CreateTimeOffRequest request
    ) {
        if (request == null) {
            return "Chưa có thông tin thời gian nghỉ cần đăng ký.";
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

    private static boolean matchesCreatedTimeOff(
            @Nullable TimeOffResponse timeOff,
            @NonNull String expectedBarberId,
            @NonNull CreateTimeOffRequest request
    ) {
        if (timeOff == null || !timeOff.isValid()) {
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

        String expectedReason =
                normalizeOptional(
                        request.getReason()
                );

        String actualReason =
                normalizeOptional(
                        timeOff.getReason()
                );

        return Objects.equals(
                expectedReason,
                actualReason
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

    @Nullable
    private static String getSessionError(
            @Nullable SessionManager.SessionSnapshot snapshot
    ) {
        if (snapshot == null) {
            return "Vui lòng đăng nhập để quản lý lịch làm việc.";
        }

        if (!SessionManager.ROLE_BARBER.equals(
                snapshot.getUserRole()
        )) {
            return "Tài khoản không có quyền quản lý lịch làm việc của Barber.";
        }

        if (!snapshot.isAuthenticated()) {
            return "Phiên đăng nhập không còn hợp lệ. "
                    + "Vui lòng đăng nhập lại.";
        }

        return null;
    }

    private static boolean isValidTimeOffList(
            @Nullable List<TimeOffResponse> timeOffList,
            @Nullable String expectedBarberId
    ) {
        if (timeOffList == null) {
            return false;
        }

        Set<String> usedIds =
                new HashSet<>();

        String resolvedBarberId =
                expectedBarberId;

        for (TimeOffResponse timeOff : timeOffList) {

            if (timeOff == null || !timeOff.isValid()) {
                return false;
            }

            String normalizedId =
                    timeOff.getId().toLowerCase(
                            Locale.ROOT
                    );

            if (!usedIds.add(normalizedId)) {
                return false;
            }

            if (resolvedBarberId == null) {

                resolvedBarberId =
                        timeOff.getBarberId();

            } else if (!resolvedBarberId.equalsIgnoreCase(
                    timeOff.getBarberId()
            )) {

                return false;
            }
        }

        return true;
    }

    @NonNull
    private static String getHttpError(
            @NonNull Response<?> response
    ) {
        int statusCode =
                response.code();

        String backendMessage =
                getBackendErrorMessage(response);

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

                return backendMessage == null
                        ? "Thông tin yêu cầu không hợp lệ."
                        : backendMessage;

            case 401:

                return "Phiên đăng nhập đã hết hạn. "
                        + "Vui lòng đăng nhập lại.";

            case 403:

                return "Tài khoản không có quyền truy cập "
                        + "hoặc quản lý lịch làm việc.";

            case 404:

                return backendMessage == null
                        ? "Không tìm thấy dữ liệu yêu cầu."
                        : backendMessage;

            case 405:

                return "Backend không hỗ trợ phương thức yêu cầu này.";

            case 409:

                return backendMessage == null
                        ? "Dữ liệu lịch làm việc đang có xung đột."
                        : backendMessage;

            case 429:

                return "Bạn đang gửi quá nhiều yêu cầu. "
                        + "Vui lòng thử lại sau.";

            default:

                if (statusCode >= 500) {
                    return "Máy chủ đang gặp sự cố. "
                            + "Vui lòng thử lại sau.";
                }

                if (backendMessage != null) {
                    return backendMessage;
                }

                return "Không thể xử lý yêu cầu "
                        + "(HTTP "
                        + statusCode
                        + ").";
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

            case "working shifts must be within branch opening hours":

                return "Các ca làm việc phải nằm trong giờ "
                        + "hoạt động của chi nhánh.";

            case "invalid working shift":

                return "Thông tin ca làm việc không hợp lệ.";

            case "working days must be an array":

                return "Danh sách ngày làm việc không hợp lệ.";

            case "branch working hours are not configured correctly":

                return "Giờ hoạt động của chi nhánh chưa được "
                        + "thiết lập hợp lệ. Vui lòng liên hệ Admin.";

            case "cannot change weekly schedule while active bookings fall outside the new working shifts":

                return "Không thể cập nhật lịch làm việc vì có "
                        + "lịch hẹn đang hoạt động nằm ngoài các ca mới. "
                        + "Vui lòng điều chỉnh lại cấu hình.";

            case "service is not assigned to this barber":

                return "Dịch vụ này chưa được phân công cho Barber.";

            case "service duration is invalid":

                return "Thời lượng dịch vụ không hợp lệ. "
                        + "Vui lòng liên hệ Admin.";

            case "barber is not available":

                return "Hồ sơ Barber không tồn tại hoặc "
                        + "không ở trạng thái hoạt động.";

            case "barber branch is not available":

                return "Chi nhánh của Barber hiện không hoạt động.";

            case "service is not available":

                return "Dịch vụ không tồn tại hoặc "
                        + "hiện không hoạt động.";

            case "barber profile not found":

                return "Không tìm thấy hồ sơ Barber.";

            case "barber branch not found":

                return "Không tìm thấy chi nhánh của Barber.";

            case "barber not found":

                return "Không tìm thấy Barber.";

            case "invalid barber id":

                return "Mã hồ sơ Barber không hợp lệ.";

            case "barber account is not linked to this profile":

                return "Tài khoản chưa được liên kết "
                        + "với hồ sơ Barber tương ứng.";

            case "barber access required":

                return "Chức năng này chỉ dành cho tài khoản Barber.";

            case "authentication required":
            case "user not found":

                return "Không thể xác thực tài khoản. "
                        + "Vui lòng đăng nhập lại.";

            case "invalid time-off information":

                return "Thông tin đăng ký nghỉ làm không hợp lệ.";

            case "invalid time-off period":

                return "Khoảng thời gian nghỉ không hợp lệ.";

            case "time off must start in the future":

                return "Thời điểm bắt đầu nghỉ phải nằm trong tương lai.";

            case "another time-off request is being processed":

                return "Một yêu cầu đăng ký nghỉ khác đang được xử lý. "
                        + "Vui lòng tải lại danh sách và thử lại sau.";

            case "time-off period overlaps with an existing time-off period":

                return "Khoảng thời gian nghỉ bị trùng với "
                        + "một khoảng nghỉ đã đăng ký. "
                        + "Vui lòng lựa chọn thời gian khác.";

            case "time-off period overlaps with an existing booking":

                return "Khoảng thời gian nghỉ bị trùng với "
                        + "lịch hẹn đang chiếm chỗ. "
                        + "Vui lòng xử lý lịch hẹn trước "
                        + "hoặc lựa chọn thời gian khác.";

            case "time-off period not found":

                return "Không tìm thấy thời gian nghỉ yêu cầu. "
                        + "Vui lòng tải lại danh sách.";

            case "validation failed":

                return "Dữ liệu yêu cầu không hợp lệ. "
                        + "Vui lòng kiểm tra lại thông tin.";

            default:

                return null;
        }
    }

    @Nullable
    private static String getBackendErrorMessage(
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