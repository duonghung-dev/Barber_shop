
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

import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.GregorianCalendar;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.TimeZone;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public final class AdminBookingRemoteRepository {

    public static final String STATUS_ALL = "ALL";

    public static final String STATUS_PENDING =
            BookingResponse.STATUS_PENDING;

    public static final String STATUS_CONFIRMED =
            BookingResponse.STATUS_CONFIRMED;

    public static final String STATUS_IN_PROGRESS =
            BookingResponse.STATUS_IN_PROGRESS;

    public static final String STATUS_COMPLETED =
            BookingResponse.STATUS_COMPLETED;

    public static final String STATUS_CANCELLED =
            BookingResponse.STATUS_CANCELLED;

    public static final int MAX_CANCEL_REASON_LENGTH = 500;

    private static final Pattern UUID_PATTERN =
            Pattern.compile(
                    "^[0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}$"
            );

    private static final Pattern DATE_TIME_PATTERN =
            Pattern.compile(
                    "^(\\d{4}-\\d{2}-\\d{2})T"
                            + "([01]\\d|2[0-3]):([0-5]\\d)"
                            + "(?::([0-5]\\d)(?:\\.(\\d{1,3}))?)?"
                            + "(Z|[+-](?:0\\d|1[0-4]):[0-5]\\d)$"
            );

    private static final String UNKNOWN_CONFIRM_RESULT =
            "Chưa thể xác định lịch hẹn đã được xác nhận hay chưa. "
                    + "Vui lòng tải lại chi tiết lịch hẹn trước khi thực hiện lại.";

    private static final String UNKNOWN_CANCEL_RESULT =
            "Chưa thể xác định lịch hẹn đã được hủy hay chưa. "
                    + "Vui lòng tải lại chi tiết lịch hẹn trước khi thực hiện lại.";

    public interface ResultCallback<T> {

        void onSuccess(@NonNull T data);

        void onError(@NonNull String message);

        default void onUnknownResult(@NonNull String message) {
            onError(message);
        }
    }

    public interface MutationCallback<T>
            extends ResultCallback<T> {

        @Override
        void onUnknownResult(@NonNull String message);
    }

    private interface RequestFactory<T> {

        Call<ApiResponse<T>> create(
                @NonNull BookingApi api
        );
    }

    private interface ResponseValidator<T> {

        boolean isValid(
                @NonNull T data,
                @NonNull SessionManager.SessionSnapshot snapshot
        );
    }

    private AdminBookingRemoteRepository() {
    }

    public static void getAllBookings(
            @NonNull Context context,
            @NonNull ResultCallback<List<BookingResponse>> callback
    ) {
        getBookings(
                context,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                callback
        );
    }

    public static void getBookings(
            @NonNull Context context,
            @Nullable String customerId,
            @Nullable String barberId,
            @Nullable String branchId,
            @Nullable String serviceId,
            @Nullable String status,
            @Nullable String startFrom,
            @Nullable String startTo,
            @NonNull ResultCallback<List<BookingResponse>> callback
    ) {
        String normalizedCustomerId =
                normalizeOptional(customerId);

        String normalizedBarberId =
                normalizeOptional(barberId);

        String normalizedBranchId =
                normalizeOptional(branchId);

        String normalizedServiceId =
                normalizeOptional(serviceId);

        if (!isValidOptionalUuid(normalizedCustomerId)) {

            callback.onError("Mã khách hàng không hợp lệ.");
            return;
        }

        if (!isValidOptionalUuid(normalizedBarberId)) {

            callback.onError("Mã Barber không hợp lệ.");
            return;
        }

        if (!isValidOptionalUuid(normalizedBranchId)) {

            callback.onError("Mã chi nhánh không hợp lệ.");
            return;
        }

        if (!isValidOptionalUuid(normalizedServiceId)) {

            callback.onError("Mã dịch vụ không hợp lệ.");
            return;
        }

        String normalizedStatus =
                normalizeStatus(status);

        if (normalizedStatus != null
                && !isValidStatus(normalizedStatus)) {

            callback.onError(
                    "Trạng thái lịch hẹn không hợp lệ."
            );

            return;
        }

        String normalizedStartFrom =
                normalizeOptional(startFrom);

        String normalizedStartTo =
                normalizeOptional(startTo);

        Long fromTimestamp =
                parseTimestamp(normalizedStartFrom);

        Long toTimestamp =
                parseTimestamp(normalizedStartTo);

        if (normalizedStartFrom != null
                && fromTimestamp == null) {

            callback.onError(
                    "Thời điểm bắt đầu bộ lọc không hợp lệ."
            );

            return;
        }

        if (normalizedStartTo != null
                && toTimestamp == null) {

            callback.onError(
                    "Thời điểm kết thúc bộ lọc không hợp lệ."
            );

            return;
        }

        if (fromTimestamp != null
                && toTimestamp != null
                && fromTimestamp >= toTimestamp) {

            callback.onError(
                    "Thời điểm kết thúc bộ lọc "
                            + "phải sau thời điểm bắt đầu."
            );

            return;
        }

        boolean hasFilters =
                normalizedCustomerId != null
                        || normalizedBarberId != null
                        || normalizedBranchId != null
                        || normalizedServiceId != null
                        || normalizedStatus != null
                        || normalizedStartFrom != null
                        || normalizedStartTo != null;

        executeRequest(
                context,
                api -> hasFilters
                        ? api.getAdminBookings(
                        normalizedCustomerId,
                        normalizedBarberId,
                        normalizedBranchId,
                        normalizedServiceId,
                        normalizedStatus,
                        normalizedStartFrom,
                        normalizedStartTo
                )
                        : api.getAdminBookings(),
                (bookings, snapshot) ->
                        isValidBookingList(
                                bookings,
                                normalizedCustomerId,
                                normalizedBarberId,
                                normalizedBranchId,
                                normalizedServiceId,
                                normalizedStatus,
                                fromTimestamp,
                                toTimestamp
                        ),
                new ResultCallback<List<BookingResponse>>() {

                    @Override
                    public void onSuccess(
                            @NonNull List<BookingResponse> data
                    ) {
                        callback.onSuccess(
                                new ArrayList<>(data)
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        callback.onError(message);
                    }
                },
                null
        );
    }

    public static void getBookingById(
            @NonNull Context context,
            @NonNull String bookingId,
            @NonNull ResultCallback<BookingResponse> callback
    ) {
        String normalizedId =
                normalizeOptional(bookingId);

        if (!isValidUuid(normalizedId)) {

            callback.onError("Mã lịch hẹn không hợp lệ.");
            return;
        }

        executeRequest(
                context,
                api -> api.getAdminBookingById(normalizedId),
                (booking, snapshot) ->
                        isValidBooking(booking)
                                && sameId(
                                normalizedId,
                                booking.getId()
                        ),
                callback,
                null
        );
    }

    public static void confirmBooking(
            @NonNull Context context,
            @NonNull String bookingId,
            @NonNull MutationCallback<BookingResponse> callback
    ) {
        String normalizedId =
                normalizeOptional(bookingId);

        if (!isValidUuid(normalizedId)) {

            callback.onError("Mã lịch hẹn không hợp lệ.");
            return;
        }

        executeRequest(
                context,
                api -> api.confirmAdminBooking(normalizedId),
                (booking, snapshot) ->
                        isValidBooking(booking)
                                && sameId(
                                normalizedId,
                                booking.getId()
                        )
                                && booking.isConfirmed()
                                && parseTimestamp(
                                booking.getConfirmedAt()
                        ) != null,
                callback,
                UNKNOWN_CONFIRM_RESULT
        );
    }

    public static void cancelBooking(
            @NonNull Context context,
            @NonNull String bookingId,
            @NonNull String reason,
            @NonNull MutationCallback<BookingResponse> callback
    ) {
        String normalizedId =
                normalizeOptional(bookingId);

        if (!isValidUuid(normalizedId)) {

            callback.onError("Mã lịch hẹn không hợp lệ.");
            return;
        }

        String normalizedReason =
                normalizeOptional(reason);

        if (normalizedReason == null) {

            callback.onError(
                    "Vui lòng nhập lý do hủy lịch hẹn."
            );

            return;
        }

        if (reason.indexOf('\0') >= 0) {

            callback.onError(
                    "Lý do hủy chứa ký tự không hợp lệ."
            );

            return;
        }

        if (normalizedReason.length()
                > MAX_CANCEL_REASON_LENGTH) {

            callback.onError(
                    "Lý do hủy không được vượt quá "
                            + MAX_CANCEL_REASON_LENGTH
                            + " ký tự."
            );

            return;
        }

        executeRequest(
                context,
                api -> api.cancelAdminBooking(
                        normalizedId,
                        Collections.singletonMap(
                                "reason",
                                normalizedReason
                        )
                ),
                (booking, snapshot) ->
                        isValidBooking(booking)
                                && sameId(
                                normalizedId,
                                booking.getId()
                        )
                                && booking.isCancelled()
                                && SessionManager.ROLE_ADMIN.equals(
                                booking.getCancelledByRole()
                        )
                                && sameId(
                                snapshot.getUserId(),
                                booking.getCancelledByUserId()
                        )
                                && Objects.equals(
                                normalizedReason,
                                normalizeOptional(
                                        booking.getCancellationReason()
                                )
                        )
                                && parseTimestamp(
                                booking.getCancelledAt()
                        ) != null,
                callback,
                UNKNOWN_CANCEL_RESULT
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
                                        "Yêu cầu lịch hẹn đã bị hủy."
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

                            boolean valid = false;

                            if (data != null) {

                                try {

                                    valid =
                                            responseValidator.isValid(
                                                    data,
                                                    snapshot
                                            );

                                } catch (RuntimeException exception) {

                                    valid = false;
                                }
                            }

                            if (!valid) {

                                reportFailure(
                                        callback,
                                        unknownResultMessage,
                                        "Dữ liệu lịch hẹn trả về "
                                                + "không hợp lệ hoặc "
                                                + "không khớp yêu cầu."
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
                                        "Yêu cầu lịch hẹn đã bị hủy."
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
                                        "Không thể xử lý dữ liệu "
                                                + "lịch hẹn từ Backend."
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

            reportFailure(
                    callback,
                    unknownResultMessage,
                    "Không thể thực hiện yêu cầu lịch hẹn."
            );
        }
    }

    private static <T> void reportFailure(
            @NonNull ResultCallback<T> callback,
            @Nullable String unknownResultMessage,
            @NonNull String message
    ) {
        if (unknownResultMessage == null) {

            callback.onError(message);

            return;
        }

        callback.onUnknownResult(
                message + "\n\n" + unknownResultMessage
        );
    }

    @Nullable
    private static String getSessionError(
            @Nullable SessionManager.SessionSnapshot snapshot
    ) {
        if (snapshot == null
                || !snapshot.isAuthenticated()) {

            return "Phiên đăng nhập không hợp lệ. "
                    + "Vui lòng đăng nhập lại.";
        }

        if (!SessionManager.ROLE_ADMIN.equals(
                snapshot.getUserRole()
        )) {

            return "Tài khoản không có quyền quản lý lịch hẹn.";
        }

        if (!isValidUuid(snapshot.getUserId())) {

            return "Thông tin tài khoản Admin không hợp lệ.";
        }

        return null;
    }

    private static boolean isValidBookingList(
            @Nullable List<BookingResponse> bookings,
            @Nullable String customerId,
            @Nullable String barberId,
            @Nullable String branchId,
            @Nullable String serviceId,
            @Nullable String status,
            @Nullable Long fromTimestamp,
            @Nullable Long toTimestamp
    ) {
        if (bookings == null) {

            return false;
        }

        Set<String> bookingIds =
                new HashSet<>();

        for (BookingResponse booking : bookings) {

            if (!isValidBooking(booking)) {

                return false;
            }

            String bookingId =
                    booking.getId()
                            .trim()
                            .toLowerCase(Locale.ROOT);

            if (!bookingIds.add(bookingId)) {

                return false;
            }

            if (customerId != null
                    && !sameId(
                    customerId,
                    booking.getCustomerId()
            )) {

                return false;
            }

            if (barberId != null
                    && !sameId(
                    barberId,
                    booking.getBarberId()
            )) {

                return false;
            }

            if (branchId != null
                    && !sameId(
                    branchId,
                    booking.getBranchId()
            )) {

                return false;
            }

            if (serviceId != null
                    && !sameId(
                    serviceId,
                    booking.getServiceId()
            )) {

                return false;
            }

            if (status != null
                    && !status.equals(
                    booking.getStatus()
            )) {

                return false;
            }

            Long startTimestamp =
                    parseTimestamp(booking.getStartAt());

            if (startTimestamp == null) {

                return false;
            }

            if (fromTimestamp != null
                    && startTimestamp < fromTimestamp) {

                return false;
            }

            if (toTimestamp != null
                    && startTimestamp >= toTimestamp) {

                return false;
            }
        }

        return true;
    }

    public static boolean isValidBooking(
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

        if (!isValidStatus(booking.getStatus())) {

            return false;
        }

        Long startTimestamp =
                parseTimestamp(booking.getStartAt());

        Long endTimestamp =
                parseTimestamp(booking.getEndAt());

        if (startTimestamp == null
                || endTimestamp == null
                || endTimestamp <= startTimestamp) {

            return false;
        }

        long originalPrice =
                booking.getOriginalPrice();

        long finalPrice =
                booking.getFinalPrice();

        long discountAmount =
                booking.getDiscountAmount();

        return originalPrice >= 0
                && finalPrice >= 0
                && discountAmount >= 0
                && discountAmount <= originalPrice
                && finalPrice == originalPrice - discountAmount;
    }

    public static boolean canConfirm(
            @Nullable BookingResponse booking
    ) {
        return booking != null
                && isValidBooking(booking)
                && booking.isPending();
    }

    public static boolean canCancel(
            @Nullable BookingResponse booking
    ) {
        return booking != null
                && isValidBooking(booking)
                && booking.isPendingOrConfirmed();
    }

    public static boolean isValidStatus(
            @Nullable String status
    ) {
        return STATUS_PENDING.equals(status)
                || STATUS_CONFIRMED.equals(status)
                || STATUS_IN_PROGRESS.equals(status)
                || STATUS_COMPLETED.equals(status)
                || STATUS_CANCELLED.equals(status);
    }

    @Nullable
    public static Long parseTimestamp(
            @Nullable String value
    ) {
        String normalized =
                normalizeOptional(value);

        if (normalized == null) {

            return null;
        }

        Matcher matcher =
                DATE_TIME_PATTERN.matcher(normalized);

        if (!matcher.matches()) {

            return null;
        }

        String date = matcher.group(1);
        String hour = matcher.group(2);
        String minute = matcher.group(3);
        String second = matcher.group(4);
        String fraction = matcher.group(5);
        String timezone = matcher.group(6);

        if (date == null
                || date.startsWith("0000")
                || timezone == null) {

            return null;
        }

        if (!"Z".equals(timezone)) {

            int offsetHours =
                    Integer.parseInt(
                            timezone.substring(1, 3)
                    );

            int offsetMinutes =
                    Integer.parseInt(
                            timezone.substring(4, 6)
                    );

            if (offsetHours > 14
                    || (
                    offsetHours == 14
                            && offsetMinutes != 0
            )) {

                return null;
            }
        }

        if (second == null) {

            second = "00";
        }

        fraction = fraction == null
                ? "000"
                : (fraction + "000").substring(0, 3);

        String fullValue =
                date
                        + "T"
                        + hour
                        + ":"
                        + minute
                        + ":"
                        + second
                        + "."
                        + fraction
                        + timezone;

        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
                        Locale.US
                );

        GregorianCalendar calendar =
                new GregorianCalendar(
                        TimeZone.getTimeZone("UTC"),
                        Locale.US
                );

        calendar.setGregorianChange(
                new Date(Long.MIN_VALUE)
        );

        formatter.setCalendar(calendar);

        formatter.setLenient(false);

        formatter.setTimeZone(
                TimeZone.getTimeZone("UTC")
        );

        ParsePosition position =
                new ParsePosition(0);

        Date parsed =
                formatter.parse(fullValue, position);

        if (parsed == null
                || position.getIndex() != fullValue.length()) {

            return null;
        }

        return parsed.getTime();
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

                return displayMessage(
                        backendMessage,
                        "Tài khoản không có quyền "
                                + "thực hiện thao tác này."
                );

            case 404:

                return displayMessage(
                        backendMessage,
                        "Không tìm thấy lịch hẹn "
                                + "hoặc dữ liệu liên quan."
                );

            case 405:

                return "Backend không hỗ trợ phương thức yêu cầu này.";

            case 409:

                return displayMessage(
                        backendMessage,
                        "Dữ liệu lịch hẹn đang có xung đột. "
                                + "Vui lòng tải lại dữ liệu."
                );

            case 429:

                return "Bạn đang gửi quá nhiều yêu cầu. "
                        + "Vui lòng thử lại sau.";

            default:

                return displayMessage(
                        backendMessage,
                        "Không thể xử lý yêu cầu "
                                + "(HTTP " + statusCode + ")."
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

            case "booking not found":

                return "Không tìm thấy lịch hẹn.";

            case "only pending bookings can be confirmed":

                return "Chỉ lịch hẹn đang chờ xác nhận "
                        + "mới được xác nhận.";

            case "booking cannot be cancelled in its current status":

                return "Trạng thái hiện tại của lịch hẹn "
                        + "không cho phép hủy.";

            case "invalid booking status transition":

                return "Không thể chuyển trạng thái lịch hẹn. "
                        + "Vui lòng tải lại dữ liệu.";

            case "active barber not found":

                return "Không tìm thấy Barber đang hoạt động.";

            case "active service not found":

                return "Không tìm thấy dịch vụ đang hoạt động.";

            case "barber branch is not active":

                return "Chi nhánh của Barber hiện không hoạt động.";

            case "service is not assigned to this barber":

                return "Dịch vụ chưa được phân công cho Barber này.";

            case "barber branch has changed":

                return "Chi nhánh của Barber đã thay đổi. "
                        + "Không thể xác nhận lịch hẹn.";

            case "service duration or schedule has changed":

                return "Thời lượng dịch vụ hoặc lịch làm việc "
                        + "đã thay đổi.";

            case "booking time conflicts with another booking":

                return "Khung giờ này bị trùng với lịch hẹn khác.";

            case "selected time must be in the future":

                return "Thời gian lịch hẹn phải nằm trong tương lai.";

            case "selected time is outside the available schedule":

                return "Khung giờ đã chọn không còn nằm "
                        + "trong lịch trống của Barber.";

            case "available schedule contains an invalid time slot":

                return "Lịch làm việc chứa khung giờ không hợp lệ.";

            case "related booking information is no longer available":

                return "Thông tin liên quan đến lịch hẹn "
                        + "không còn khả dụng.";

            case "admin account is not available":

                return "Tài khoản Admin hiện không khả dụng.";

            case "invalid booking pricing information":

                return "Thông tin giá tiền của lịch hẹn không hợp lệ.";

            case "invalid date and time":

                return "Ngày hoặc thời gian không hợp lệ.";

            case "end time must be later than start time":

                return "Thời gian kết thúc phải sau thời gian bắt đầu.";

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
    private static String normalizeStatus(
            @Nullable String value
    ) {
        String normalized =
                normalizeOptional(value);

        if (normalized == null) {

            return null;
        }

        normalized =
                normalized.toUpperCase(Locale.ROOT);

        return STATUS_ALL.equals(normalized)
                ? null
                : normalized;
    }

    private static boolean isValidOptionalUuid(
            @Nullable String value
    ) {
        return value == null || isValidUuid(value);
    }

    private static boolean isValidUuid(
            @Nullable String value
    ) {
        return value != null
                && UUID_PATTERN.matcher(value).matches();
    }

    private static boolean sameId(
            @Nullable String first,
            @Nullable String second
    ) {
        return isValidUuid(first)
                && isValidUuid(second)
                && first.equalsIgnoreCase(second);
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
