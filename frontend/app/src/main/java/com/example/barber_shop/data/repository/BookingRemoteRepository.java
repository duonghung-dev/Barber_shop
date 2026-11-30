
package com.example.barber_shop.data.repository;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.api.BookingApi;
import com.example.barber_shop.data.remote.client.RetrofitClient;
import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.BookingResponse;

import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public final class BookingRemoteRepository {

    private static final Pattern UUID_PATTERN = Pattern.compile(
            "^[0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}$"
    );

    public interface MyBookingsCallback {
        void onSuccess(@NonNull List<BookingResponse> bookings);
        void onError(@NonNull String message);
    }

    public interface BookingCallback {
        void onSuccess(@NonNull BookingResponse booking);
        void onError(@NonNull String message);
    }

    private interface ResponseHandler<T> {
        void onResult(
                @Nullable T data,
                @Nullable String error
        );
    }

    private BookingRemoteRepository() {
    }

    public static void getMyBookings(
            @NonNull Context context,
            @NonNull MyBookingsCallback callback
    ) {
        getMyBookingsFiltered(
                context,
                null,
                null,
                null,
                callback
        );
    }

    public static void getMyBookingsFiltered(
            @NonNull Context context,
            @Nullable String status,
            @Nullable String startFrom,
            @Nullable String startTo,
            @NonNull MyBookingsCallback callback
    ) {
        String sessionError = getSessionError(context);

        if (sessionError != null) {
            callback.onError(sessionError);
            return;
        }

        String normalizedStatus = normalizeOptional(status);
        String normalizedStartFrom = normalizeOptional(startFrom);
        String normalizedStartTo = normalizeOptional(startTo);

        if (normalizedStatus != null) {
            normalizedStatus = normalizedStatus.toUpperCase(
                    Locale.ROOT
            );

            if (!isValidStatus(normalizedStatus)) {
                callback.onError(
                        "Trạng thái Booking không hợp lệ."
                );
                return;
            }
        }

        try {
            BookingApi api = getBookingApi(context);

            Call<ApiResponse<List<BookingResponse>>> request;

            if (normalizedStatus == null
                    && normalizedStartFrom == null
                    && normalizedStartTo == null) {
                request = api.getMyBookings();
            } else {
                request = api.getMyBookingsFiltered(
                        normalizedStatus,
                        normalizedStartFrom,
                        normalizedStartTo
                );
            }

            executeRequest(
                    request,
                    (data, error) -> {
                        if (error != null) {
                            callback.onError(error);
                            return;
                        }

                        callback.onSuccess(
                                new ArrayList<>(data)
                        );
                    }
            );

        } catch (RuntimeException exception) {
            callback.onError(
                    "Không thể khởi tạo yêu cầu lấy danh sách lịch hẹn."
            );
        }
    }

    public static void getMyBookingById(
            @NonNull Context context,
            @Nullable String bookingId,
            @NonNull BookingCallback callback
    ) {
        String sessionError = getSessionError(context);

        if (sessionError != null) {
            callback.onError(sessionError);
            return;
        }

        if (!isValidUuid(bookingId)) {
            callback.onError(
                    "Mã lịch hẹn không đúng định dạng UUID."
            );
            return;
        }

        try {
            BookingApi api = getBookingApi(context);

            executeRequest(
                    api.getMyBookingById(bookingId.trim()),
                    (data, error) -> {
                        if (error != null) {
                            callback.onError(error);
                            return;
                        }

                        callback.onSuccess(data);
                    }
            );

        } catch (RuntimeException exception) {
            callback.onError(
                    "Không thể khởi tạo yêu cầu xem chi tiết lịch hẹn."
            );
        }
    }

    public static void createBooking(
            @NonNull Context context,
            @Nullable String barberId,
            @Nullable String serviceId,
            @Nullable String startAt,
            @Nullable String note,
            @NonNull BookingCallback callback
    ) {
        String sessionError = getSessionError(context);

        if (sessionError != null) {
            callback.onError(sessionError);
            return;
        }

        if (!isValidUuid(barberId)) {
            callback.onError(
                    "Mã Barber không đúng định dạng UUID."
            );
            return;
        }

        if (!isValidUuid(serviceId)) {
            callback.onError(
                    "Mã dịch vụ không đúng định dạng UUID."
            );
            return;
        }

        if (isBlank(startAt)) {
            callback.onError(
                    "Vui lòng chọn ngày và giờ đặt lịch."
            );
            return;
        }

        String normalizedNote = normalizeOptional(note);

        if (normalizedNote != null
                && normalizedNote.length() > 500) {
            callback.onError(
                    "Ghi chú không được vượt quá 500 ký tự."
            );
            return;
        }

        Map<String, String> requestBody = new HashMap<>();

        requestBody.put(
                "barberId",
                barberId.trim()
        );

        requestBody.put(
                "serviceId",
                serviceId.trim()
        );

        requestBody.put(
                "startAt",
                startAt.trim()
        );

        if (normalizedNote != null) {
            requestBody.put(
                    "note",
                    normalizedNote
            );
        }

        try {
            BookingApi api = getBookingApi(context);

            executeRequest(
                    api.createBooking(requestBody),
                    (data, error) -> {
                        if (error != null) {
                            callback.onError(error);
                            return;
                        }

                        callback.onSuccess(data);
                    }
            );

        } catch (RuntimeException exception) {
            callback.onError(
                    "Không thể khởi tạo yêu cầu đặt lịch."
            );
        }
    }

    public static void cancelMyBooking(
            @NonNull Context context,
            @Nullable String bookingId,
            @Nullable String reason,
            @NonNull BookingCallback callback
    ) {
        String sessionError = getSessionError(context);

        if (sessionError != null) {
            callback.onError(sessionError);
            return;
        }

        if (!isValidUuid(bookingId)) {
            callback.onError(
                    "Mã lịch hẹn không đúng định dạng UUID."
            );
            return;
        }

        String normalizedReason = normalizeOptional(reason);

        if (normalizedReason != null
                && normalizedReason.length() > 500) {
            callback.onError(
                    "Lý do hủy không được vượt quá 500 ký tự."
            );
            return;
        }

        Map<String, String> requestBody = new HashMap<>();

        if (normalizedReason != null) {
            requestBody.put(
                    "reason",
                    normalizedReason
            );
        }

        try {
            BookingApi api = getBookingApi(context);

            executeRequest(
                    api.cancelMyBooking(
                            bookingId.trim(),
                            requestBody
                    ),
                    (data, error) -> {
                        if (error != null) {
                            callback.onError(error);
                            return;
                        }

                        callback.onSuccess(data);
                    }
            );

        } catch (RuntimeException exception) {
            callback.onError(
                    "Không thể khởi tạo yêu cầu hủy lịch hẹn."
            );
        }
    }

    @NonNull
    private static BookingApi getBookingApi(
            @NonNull Context context
    ) {
        return RetrofitClient
                .getAuthenticatedInstance(
                        context.getApplicationContext()
                )
                .create(BookingApi.class);
    }

    private static <T> void executeRequest(
            @NonNull Call<ApiResponse<T>> request,
            @NonNull ResponseHandler<T> handler
    ) {
        request.enqueue(
                new Callback<ApiResponse<T>>() {

                    @Override
                    public void onResponse(
                            @NonNull Call<ApiResponse<T>> call,
                            @NonNull Response<ApiResponse<T>> response
                    ) {
                        if (!response.isSuccessful()) {
                            handler.onResult(
                                    null,
                                    getHttpError(response)
                            );
                            return;
                        }

                        ApiResponse<T> body = response.body();

                        if (body == null
                                || !body.isSuccess()
                                || body.getData() == null) {
                            handler.onResult(
                                    null,
                                    "Dữ liệu Booking từ Backend không hợp lệ."
                            );
                            return;
                        }

                        handler.onResult(
                                body.getData(),
                                null
                        );
                    }

                    @Override
                    public void onFailure(
                            @NonNull Call<ApiResponse<T>> call,
                            @NonNull Throwable throwable
                    ) {
                        if (call.isCanceled()) {
                            handler.onResult(
                                    null,
                                    "Yêu cầu đã bị hủy."
                            );
                            return;
                        }

                        handler.onResult(
                                null,
                                "Không thể kết nối đến Backend. Vui lòng kiểm tra kết nối mạng và thử lại."
                        );
                    }
                }
        );
    }

    @NonNull
    private static String getHttpError(
            @NonNull Response<?> response
    ) {
        int statusCode = response.code();

        if (statusCode == 401) {
            return "Phiên đăng nhập không còn hợp lệ. Vui lòng đăng nhập lại.";
        }

        if (statusCode == 403) {
            return "Tài khoản không có quyền thực hiện thao tác này.";
        }

        if (statusCode >= 500) {
            return "Máy chủ đang gặp sự cố. Vui lòng thử lại sau.";
        }

        if (statusCode == 429) {
            return "Bạn đang gửi quá nhiều yêu cầu. Vui lòng thử lại sau.";
        }

        String backendMessage = getBackendErrorMessage(response);

        if (statusCode == 404) {
            return "Không tìm thấy lịch hẹn hoặc dữ liệu được yêu cầu.";
        }

        if (statusCode == 409) {
            if (!isBlank(backendMessage)) {
                return "Không thể thực hiện: " + backendMessage;
            }

            return "Thao tác không thể thực hiện do xung đột trạng thái hoặc thời gian đặt lịch.";
        }

        if (!isBlank(backendMessage)) {
            return backendMessage;
        }

        if (statusCode == 400 || statusCode == 422) {
            return "Thông tin yêu cầu không hợp lệ. Vui lòng kiểm tra lại.";
        }

        return "Yêu cầu không thành công (HTTP "
                + statusCode + ").";
    }

    @Nullable
    private static String getBackendErrorMessage(
            @NonNull Response<?> response
    ) {
        ResponseBody errorBody = response.errorBody();

        if (errorBody == null) {
            return null;
        }

        try {
            JSONObject json = new JSONObject(
                    errorBody.string()
            );

            return normalizeOptional(
                    json.optString(
                            "message",
                            ""
                    )
            );

        } catch (Exception exception) {
            return null;
        }
    }

    @Nullable
    private static String getSessionError(
            @NonNull Context context
    ) {
        SessionManager sessionManager =
                new SessionManager(
                        context.getApplicationContext()
                );

        if (!sessionManager.isCustomer()) {
            return "Vui lòng đăng nhập bằng tài khoản Customer.";
        }

        if (!sessionManager.hasAuthenticatedSession()) {
            return "Phiên đăng nhập không còn hợp lệ. Vui lòng đăng nhập lại.";
        }

        return null;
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

    private static boolean isValidUuid(
            @Nullable String value
    ) {
        return value != null
                && UUID_PATTERN.matcher(
                value.trim()
        ).matches();
    }

    @Nullable
    private static String normalizeOptional(
            @Nullable String value
    ) {
        if (isBlank(value)) {
            return null;
        }

        return value.trim();
    }

    private static boolean isBlank(
            @Nullable String value
    ) {
        return value == null
                || value.trim().isEmpty();
    }
}
