package com.example.barber_shop.data.repository;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.api.BookingApi;
import com.example.barber_shop.data.remote.client.RetrofitClient;
import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.BookingResponse;
import com.google.gson.JsonParseException;

import org.json.JSONObject;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public final class BarberBookingRemoteRepository {

    private static final Pattern UUID_PATTERN = Pattern.compile(
            "^[0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}$"
    );

    public interface BarberBookingsCallback {

        void onSuccess(
                @NonNull List<BookingResponse> bookings
        );

        void onError(
                @NonNull String message
        );
    }

    public interface BookingCallback {

        void onSuccess(
                @NonNull BookingResponse booking
        );

        void onError(
                @NonNull String message
        );
    }

    private interface RequestFactory<T> {

        Call<ApiResponse<T>> create(
                @NonNull BookingApi api
        );
    }

    private interface DataCallback<T> {

        void onSuccess(
                @NonNull T data
        );

        void onError(
                @NonNull String message
        );
    }

    private BarberBookingRemoteRepository() {
    }

    public static void getBarberTodayBookings(
            @NonNull Context context,
            @NonNull BarberBookingsCallback callback
    ) {
        executeBookingsRequest(
                context,
                BookingApi::getBarberTodayBookings,
                callback
        );
    }

    public static void getBarberBookings(
            @NonNull Context context,
            @NonNull BarberBookingsCallback callback
    ) {
        getBarberBookingsFiltered(
                context,
                null,
                null,
                null,
                callback
        );
    }

    public static void getBarberBookingsFiltered(
            @NonNull Context context,
            @Nullable String status,
            @Nullable String startFrom,
            @Nullable String startTo,
            @NonNull BarberBookingsCallback callback
    ) {
        String normalizedStatus =
                normalizeOptional(status);

        if (normalizedStatus != null) {

            normalizedStatus =
                    normalizedStatus.toUpperCase(
                            Locale.ROOT
                    );

            if (!isValidStatus(normalizedStatus)) {

                callback.onError(
                        "Trạng thái lịch hẹn không hợp lệ."
                );

                return;
            }
        }

        final String requestStatus =
                normalizedStatus;

        final String requestStartFrom =
                normalizeOptional(startFrom);

        final String requestStartTo =
                normalizeOptional(startTo);

        executeBookingsRequest(
                context,
                api -> api.getBarberBookings(
                        requestStatus,
                        requestStartFrom,
                        requestStartTo
                ),
                callback
        );
    }

    public static void getBarberBookingById(
            @NonNull Context context,
            @NonNull String bookingId,
            @NonNull BookingCallback callback
    ) {
        String normalizedBookingId =
                normalizeOptional(bookingId);

        if (!isValidUuid(normalizedBookingId)) {

            callback.onError(
                    "Mã lịch hẹn không hợp lệ."
            );

            return;
        }

        executeSingleBookingRequest(
                context,
                api -> api.getBarberBookingById(
                        normalizedBookingId
                ),
                normalizedBookingId,
                null,
                false,
                callback
        );
    }

    public static void updateBarberBookingStatus(
            @NonNull Context context,
            @NonNull String bookingId,
            @NonNull String status,
            @NonNull BookingCallback callback
    ) {
        String normalizedBookingId =
                normalizeOptional(bookingId);

        if (!isValidUuid(normalizedBookingId)) {

            callback.onError(
                    "Mã lịch hẹn không hợp lệ."
            );

            return;
        }

        String normalizedStatus =
                normalizeOptional(status);

        if (normalizedStatus != null) {

            normalizedStatus =
                    normalizedStatus.toUpperCase(
                            Locale.ROOT
                    );
        }

        if (!isValidBarberUpdateStatus(
                normalizedStatus
        )) {

            callback.onError(
                    "Barber chỉ được cập nhật trạng thái đang thực hiện hoặc đã hoàn thành."
            );

            return;
        }

        final String requestStatus =
                normalizedStatus;

        Map<String, String> requestBody =
                Collections.singletonMap(
                        "status",
                        requestStatus
                );

        executeSingleBookingRequest(
                context,
                api -> api.updateBarberBookingStatus(
                        normalizedBookingId,
                        requestBody
                ),
                normalizedBookingId,
                requestStatus,
                true,
                callback
        );
    }

    public static void startBooking(
            @NonNull Context context,
            @NonNull String bookingId,
            @NonNull BookingCallback callback
    ) {
        updateBarberBookingStatus(
                context,
                bookingId,
                BookingResponse.STATUS_IN_PROGRESS,
                callback
        );
    }

    public static void completeBooking(
            @NonNull Context context,
            @NonNull String bookingId,
            @NonNull BookingCallback callback
    ) {
        updateBarberBookingStatus(
                context,
                bookingId,
                BookingResponse.STATUS_COMPLETED,
                callback
        );
    }

    private static void executeBookingsRequest(
            @NonNull Context context,
            @NonNull RequestFactory<List<BookingResponse>> requestFactory,
            @NonNull BarberBookingsCallback callback
    ) {
        executeRequest(
                context,
                requestFactory,
                false,
                new DataCallback<List<BookingResponse>>() {

                    @Override
                    public void onSuccess(
                            @NonNull List<BookingResponse> bookings
                    ) {
                        if (!isValidBookingList(bookings)) {

                            callback.onError(
                                    "Danh sách lịch hẹn từ Backend không hợp lệ."
                            );

                            return;
                        }

                        callback.onSuccess(bookings);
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

    private static void executeSingleBookingRequest(
            @NonNull Context context,
            @NonNull RequestFactory<BookingResponse> requestFactory,
            @NonNull String expectedBookingId,
            @Nullable String expectedStatus,
            boolean isMutation,
            @NonNull BookingCallback callback
    ) {
        executeRequest(
                context,
                requestFactory,
                isMutation,
                new DataCallback<BookingResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull BookingResponse booking
                    ) {
                        if (!isValidBooking(booking)) {

                            callback.onError(
                                    isMutation
                                            ? getUnknownUpdateResultMessage()
                                            : "Dữ liệu chi tiết lịch hẹn không hợp lệ."
                            );

                            return;
                        }

                        if (!expectedBookingId.equalsIgnoreCase(
                                booking.getId()
                        )) {

                            callback.onError(
                                    isMutation
                                            ? getUnknownUpdateResultMessage()
                                            : "Mã lịch hẹn trả về không khớp với yêu cầu."
                            );

                            return;
                        }

                        if (expectedStatus != null
                                && !expectedStatus.equalsIgnoreCase(
                                booking.getStatus()
                        )) {

                            callback.onError(
                                    getUnknownUpdateResultMessage()
                            );

                            return;
                        }

                        callback.onSuccess(booking);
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
            @NonNull RequestFactory<T> requestFactory,
            boolean isMutation,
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

        Call<ApiResponse<T>> request;

        try {

            BookingApi api =
                    RetrofitClient
                            .getAuthenticatedInstance(appContext)
                            .create(BookingApi.class);

            request = requestFactory.create(api);

            request.request();

        } catch (RuntimeException exception) {

            callback.onError(
                    "Không thể khởi tạo yêu cầu lịch hẹn."
            );

            return;
        }

        if (!sessionManager.isCurrentSession(snapshot)) {

            request.cancel();

            callback.onError(
                    "Phiên đăng nhập đã thay đổi. Vui lòng tải lại dữ liệu."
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

                            callback.onError(
                                    "Phiên đăng nhập đã thay đổi hoặc hết hạn."
                            );

                            return;
                        }

                        if (!response.isSuccessful()) {

                            callback.onError(
                                    getHttpError(
                                            response,
                                            isMutation
                                    )
                            );

                            return;
                        }

                        ApiResponse<T> body =
                                response.body();

                        if (body == null) {

                            callback.onError(
                                    isMutation
                                            ? getUnknownUpdateResultMessage()
                                            : "Backend không trả về dữ liệu lịch hẹn."
                            );

                            return;
                        }

                        if (!body.isSuccess()) {

                            String message =
                                    normalizeOptional(
                                            body.getMessage()
                                    );

                            if (isMutation) {

                                callback.onError(
                                        message == null
                                                ? getUnknownUpdateResultMessage()
                                                : message + " Vui lòng tải lại lịch hẹn trước khi thử lại."
                                );

                            } else {

                                callback.onError(
                                        message == null
                                                ? "Không thể tải dữ liệu lịch hẹn."
                                                : message
                                );
                            }

                            return;
                        }

                        T data = body.getData();

                        if (data == null) {

                            callback.onError(
                                    isMutation
                                            ? getUnknownUpdateResultMessage()
                                            : "Dữ liệu lịch hẹn từ Backend không hợp lệ."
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

                            callback.onError(
                                    "Phiên đăng nhập đã thay đổi hoặc hết hạn."
                            );

                            return;
                        }

                        if (call.isCanceled()) {

                            callback.onError(
                                    isMutation
                                            ? getUnknownUpdateResultMessage()
                                            : "Yêu cầu tải lịch hẹn đã bị hủy."
                            );

                            return;
                        }

                        if (throwable instanceof
                                RetrofitClient.SessionRequestException) {

                            String message =
                                    normalizeOptional(
                                            throwable.getMessage()
                                    );

                            String errorMessage =
                                    message == null
                                            ? "Không thể xác thực phiên đăng nhập."
                                            : message;

                            if (isMutation) {

                                errorMessage +=
                                        " Vui lòng tải lại lịch hẹn trước khi thử lại.";
                            }

                            callback.onError(errorMessage);

                            return;
                        }

                        if (throwable instanceof JsonParseException) {

                            callback.onError(
                                    isMutation
                                            ? getUnknownUpdateResultMessage()
                                            : "Không thể xử lý dữ liệu lịch hẹn từ Backend."
                            );

                            return;
                        }

                        callback.onError(
                                isMutation
                                        ? getUnknownUpdateResultMessage()
                                        : "Không thể kết nối đến Backend. Vui lòng kiểm tra kết nối mạng và thử lại."
                        );
                    }
                }
        );
    }

    @Nullable
    private static String getSessionError(
            @Nullable SessionManager.SessionSnapshot snapshot
    ) {
        if (snapshot == null) {

            return "Vui lòng đăng nhập để xem lịch hẹn.";
        }

        if (!SessionManager.ROLE_BARBER.equals(
                snapshot.getUserRole()
        )) {

            return "Tài khoản không có quyền truy cập lịch hẹn Barber.";
        }

        if (!snapshot.isAuthenticated()) {

            return "Phiên đăng nhập không còn hợp lệ. Vui lòng đăng nhập lại.";
        }

        return null;
    }

    private static boolean isValidBookingList(
            @Nullable List<BookingResponse> bookings
    ) {
        if (bookings == null) {
            return false;
        }

        for (BookingResponse booking : bookings) {

            if (!isValidBooking(booking)) {
                return false;
            }
        }

        return true;
    }

    private static boolean isValidBooking(
            @Nullable BookingResponse booking
    ) {
        if (booking == null) {
            return false;
        }

        if (!isValidUuid(booking.getId())
                || !isValidUuid(booking.getCustomerId())
                || !isValidUuid(booking.getBarberId())
                || !isValidUuid(booking.getBranchId())
                || !isValidUuid(booking.getServiceId())) {

            return false;
        }

        if (isBlank(booking.getStartAt())
                || isBlank(booking.getEndAt())) {

            return false;
        }

        return isValidStatus(
                booking.getStatus()
        );
    }

    private static boolean isValidStatus(
            @Nullable String status
    ) {
        return BookingResponse.STATUS_PENDING.equals(status)
                || BookingResponse.STATUS_CONFIRMED.equals(status)
                || BookingResponse.STATUS_IN_PROGRESS.equals(status)
                || BookingResponse.STATUS_COMPLETED.equals(status)
                || BookingResponse.STATUS_CANCELLED.equals(status);
    }

    private static boolean isValidBarberUpdateStatus(
            @Nullable String status
    ) {
        return BookingResponse.STATUS_IN_PROGRESS.equals(status)
                || BookingResponse.STATUS_COMPLETED.equals(status);
    }

    private static boolean isValidUuid(
            @Nullable String value
    ) {
        return value != null
                && UUID_PATTERN.matcher(
                value.trim()
        ).matches();
    }

    @NonNull
    private static String getHttpError(
            @NonNull Response<?> response,
            boolean isMutation
    ) {
        int statusCode =
                response.code();

        String backendMessage =
                getBackendErrorMessage(response);

        switch (statusCode) {

            case 400:
            case 422:

                return backendMessage == null
                        ? "Thông tin yêu cầu không hợp lệ."
                        : backendMessage;

            case 401:

                return "Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.";

            case 403:

                if ("Barber account is inactive".equalsIgnoreCase(
                        backendMessage
                )) {

                    return "Tài khoản Barber hiện không hoạt động.";
                }

                return "Tài khoản không có quyền thực hiện thao tác này.";

            case 404:

                return "Không tìm thấy lịch hẹn hoặc hồ sơ Barber.";

            case 409:

                return getConflictError(
                        backendMessage
                );

            case 429:

                return "Bạn đang gửi quá nhiều yêu cầu. Vui lòng thử lại sau.";

            default:

                if (statusCode >= 500) {

                    return isMutation
                            ? getUnknownUpdateResultMessage()
                            : "Máy chủ đang gặp sự cố. Vui lòng thử lại sau.";
                }

                if (isMutation) {

                    return getUnknownUpdateResultMessage();
                }

                if (backendMessage != null) {

                    return backendMessage;
                }

                return "Không thể thực hiện yêu cầu lịch hẹn (HTTP "
                        + statusCode
                        + ").";
        }
    }

    @NonNull
    private static String getConflictError(
            @Nullable String backendMessage
    ) {
        if ("Cannot start service before appointment time"
                .equalsIgnoreCase(backendMessage)) {

            return "Chưa đến thời gian hẹn. Bạn chưa thể bắt đầu phục vụ.";
        }

        if ("Invalid booking status transition"
                .equalsIgnoreCase(backendMessage)) {

            return "Trạng thái lịch hẹn hiện tại không cho phép thực hiện thao tác này. Vui lòng tải lại dữ liệu.";
        }

        if (backendMessage != null) {

            return backendMessage;
        }

        return "Thao tác không thể thực hiện do xung đột trạng thái hoặc thời gian lịch hẹn.";
    }

    @NonNull
    private static String getUnknownUpdateResultMessage() {

        return "Chưa thể xác nhận kết quả cập nhật lịch hẹn. Vui lòng tải lại chi tiết lịch hẹn trước khi thực hiện lại thao tác.";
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
        return isBlank(value)
                ? null
                : value.trim();
    }

    private static boolean isBlank(
            @Nullable String value
    ) {
        return value == null
                || value.trim().isEmpty();
    }
}