package com.example.barber_shop.data.repository;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.api.RescheduleApi;
import com.example.barber_shop.data.remote.client.RetrofitClient;
import com.example.barber_shop.data.remote.dto.request.CreateRescheduleRequest;
import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.AvailabilityResponse;
import com.example.barber_shop.data.remote.dto.response.AvailabilitySlotResponse;
import com.example.barber_shop.data.remote.dto.response.BookingResponse;
import com.example.barber_shop.data.remote.dto.response.RescheduleResponse;
import com.example.barber_shop.data.remote.dto.response.WeeklyScheduleResponse;
import com.google.gson.JsonParseException;

import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.TimeZone;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public final class BarberRescheduleRemoteRepository {

    private static final TimeZone VIETNAM_TIME_ZONE =
            TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    private static final String SESSION_ERROR =
            "Phiên đăng nhập đã thay đổi hoặc hết hạn. "
                    + "Vui lòng đăng nhập lại hoặc tải lại dữ liệu.";

    private static final String UNKNOWN_CREATE_RESULT =
            "Chưa thể xác định đề xuất đổi lịch đã được tạo hay chưa. "
                    + "Vui lòng tải lại danh sách đề xuất "
                    + "trước khi gửi lại yêu cầu.";

    public interface ResultCallback<T> {

        void onSuccess(@NonNull T data);

        void onError(@NonNull String message);
    }

    public interface CreateCallback
            extends ResultCallback<RescheduleResponse> {

        void onUnknownResult(@NonNull String message);
    }

    private interface RequestFactory<T> {

        Call<ApiResponse<T>> create(
                @NonNull RescheduleApi api
        );
    }

    private interface UnknownResultCallback {

        void onUnknownResult(@NonNull String message);
    }

    private static final class RequestScope {

        private final Context context;

        private final SessionManager sessionManager;

        private final SessionManager.SessionSnapshot snapshot;

        private RequestScope(@NonNull Context context) {

            this.context = context.getApplicationContext();

            this.sessionManager =
                    new SessionManager(this.context);

            this.snapshot =
                    sessionManager.getSessionSnapshot();
        }

        private boolean isCurrent() {

            if (snapshot == null
                    || !snapshot.isAuthenticated()
                    || !SessionManager.ROLE_BARBER.equals(
                    snapshot.getUserRole()
            )
                    || !RescheduleResponse.isValidUuid(
                    snapshot.getUserId()
            )) {
                return false;
            }

            SessionManager.SessionSnapshot current =
                    sessionManager.getSessionSnapshot();

            return current != null
                    && current.isAuthenticated()
                    && sessionManager.isCurrentSession(
                    snapshot
            );
        }

        private boolean check(
                @NonNull ResultCallback<?> callback
        ) {
            if (!isCurrent()) {

                callback.onError(SESSION_ERROR);

                return false;
            }

            return true;
        }
    }

    private BarberRescheduleRemoteRepository() {
    }

    public static void getMyBarberId(
            @NonNull Context context,
            @NonNull ResultCallback<String> callback
    ) {
        RequestScope scope =
                new RequestScope(context);

        if (!scope.check(callback)) {
            return;
        }

        BarberScheduleRemoteRepository.getMyWeeklySchedule(
                scope.context,
                new BarberScheduleRemoteRepository
                        .WeeklyScheduleCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull WeeklyScheduleResponse schedule
                    ) {
                        if (!scope.check(callback)) {
                            return;
                        }

                        if (!schedule.isValid()
                                || !RescheduleResponse.isValidUuid(
                                schedule.getBarberId()
                        )) {

                            callback.onError(
                                    "Không xác định được hồ sơ Barber."
                            );

                            return;
                        }

                        callback.onSuccess(
                                schedule.getBarberId()
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        reportReadError(
                                scope,
                                callback,
                                message
                        );
                    }
                }
        );
    }

    public static void getMyRescheduleRequests(
            @NonNull Context context,
            @NonNull String expectedBarberId,
            @NonNull ResultCallback<List<RescheduleResponse>> callback
    ) {
        getMyRescheduleRequestsByStatus(
                context,
                expectedBarberId,
                null,
                callback
        );
    }

    public static void getMyRescheduleRequestsByStatus(
            @NonNull Context context,
            @NonNull String expectedBarberId,
            @Nullable String status,
            @NonNull ResultCallback<List<RescheduleResponse>> callback
    ) {
        RequestScope scope =
                new RequestScope(context);

        loadRescheduleRequests(
                scope,
                expectedBarberId,
                status,
                callback
        );
    }

    private static void loadRescheduleRequests(
            @NonNull RequestScope scope,
            @NonNull String expectedBarberId,
            @Nullable String status,
            @NonNull ResultCallback<List<RescheduleResponse>> callback
    ) {
        if (!scope.check(callback)) {
            return;
        }

        if (!RescheduleResponse.isValidUuid(
                expectedBarberId
        )) {

            callback.onError(
                    "Mã hồ sơ Barber không hợp lệ."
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

            if (!RescheduleResponse.isValidStatus(
                    normalizedStatus
            )) {

                callback.onError(
                        "Trạng thái đề xuất không hợp lệ."
                );

                return;
            }
        }

        final String requestedStatus =
                normalizedStatus;

        executeRequest(
                scope,
                api -> api.getBarberRescheduleRequests(
                        requestedStatus
                ),
                new ResultCallback<List<RescheduleResponse>>() {

                    @Override
                    public void onSuccess(
                            @NonNull List<RescheduleResponse> requests
                    ) {
                        if (!scope.check(callback)) {
                            return;
                        }

                        if (!isValidRescheduleList(
                                requests,
                                expectedBarberId,
                                requestedStatus
                        )) {

                            callback.onError(
                                    "Danh sách đề xuất đổi lịch "
                                            + "từ Backend không hợp lệ."
                            );

                            return;
                        }

                        List<RescheduleResponse> result =
                                new ArrayList<>(requests);

                        result.sort(
                                (first, second) -> {

                                    int comparison =
                                            Long.compare(
                                                    second.getCreatedTimestamp(),
                                                    first.getCreatedTimestamp()
                                            );

                                    if (comparison != 0) {
                                        return comparison;
                                    }

                                    return first.getId().compareTo(
                                            second.getId()
                                    );
                                }
                        );

                        callback.onSuccess(
                                Collections.unmodifiableList(
                                        result
                                )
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

    public static void getEligibleBookings(
            @NonNull Context context,
            @NonNull String expectedBarberId,
            @Nullable String date,
            @NonNull ResultCallback<List<BookingResponse>> callback
    ) {
        RequestScope scope =
                new RequestScope(context);

        if (!scope.check(callback)) {
            return;
        }

        if (!RescheduleResponse.isValidUuid(
                expectedBarberId
        )) {

            callback.onError(
                    "Không xác định được hồ sơ Barber."
            );

            return;
        }

        String selectedDate =
                normalizeOptional(date);

        if (selectedDate != null
                && !AvailabilityResponse.isValidDate(
                selectedDate
        )) {

            callback.onError(
                    "Ngày lịch hẹn không hợp lệ."
            );

            return;
        }

        final String requestedDate =
                selectedDate;

        loadRescheduleRequests(
                scope,
                expectedBarberId,
                RescheduleResponse.STATUS_PENDING,
                new ResultCallback<List<RescheduleResponse>>() {

                    @Override
                    public void onSuccess(
                            @NonNull List<RescheduleResponse> pendingRequests
                    ) {
                        if (!scope.check(callback)) {
                            return;
                        }

                        Set<String> pendingBookingIds =
                                new HashSet<>();

                        for (RescheduleResponse request
                                : pendingRequests) {

                            pendingBookingIds.add(
                                    normalizeId(
                                            request.getBookingId()
                                    )
                            );
                        }

                        loadEligibleBookingList(
                                scope,
                                expectedBarberId,
                                requestedDate,
                                pendingBookingIds,
                                callback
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

    private static void loadEligibleBookingList(
            @NonNull RequestScope scope,
            @NonNull String expectedBarberId,
            @Nullable String date,
            @NonNull Set<String> pendingBookingIds,
            @NonNull ResultCallback<List<BookingResponse>> callback
    ) {
        if (!scope.check(callback)) {
            return;
        }

        String startFrom = null;

        String startTo = null;

        if (date != null) {

            Long dayStart =
                    CreateRescheduleRequest.parseIsoTimestamp(
                            date + "T00:00:00+07:00"
                    );

            if (dayStart == null) {

                callback.onError(
                        "Không thể xác định ngày lịch hẹn."
                );

                return;
            }

            startFrom =
                    CreateRescheduleRequest.formatIsoTimestamp(
                            dayStart
                    );

            startTo =
                    CreateRescheduleRequest.formatIsoTimestamp(
                            dayStart + 86400000L
                    );
        }

        BarberBookingRemoteRepository.getBarberBookingsFiltered(
                scope.context,
                BookingResponse.STATUS_CONFIRMED,
                startFrom,
                startTo,
                new BarberBookingRemoteRepository
                        .BarberBookingsCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull List<BookingResponse> bookings
                    ) {
                        if (!scope.check(callback)) {
                            return;
                        }

                        List<BookingResponse> result =
                                new ArrayList<>();

                        Set<String> usedIds =
                                new HashSet<>();

                        long now =
                                System.currentTimeMillis();

                        for (BookingResponse booking : bookings) {

                            if (!isValidBooking(
                                    booking,
                                    expectedBarberId
                            )) {

                                callback.onError(
                                        "Dữ liệu lịch hẹn "
                                                + "không thuộc hồ sơ Barber "
                                                + "hoặc không hợp lệ."
                                );

                                return;
                            }

                            String bookingId =
                                    normalizeId(
                                            booking.getId()
                                    );

                            if (!usedIds.add(bookingId)) {

                                callback.onError(
                                        "Danh sách lịch hẹn "
                                                + "chứa UUID bị trùng."
                                );

                                return;
                            }

                            if (!booking.isConfirmed()) {
                                continue;
                            }

                            if (!isBookingUpcoming(
                                    booking,
                                    now
                            )) {
                                continue;
                            }

                            if (pendingBookingIds.contains(
                                    bookingId
                            )) {
                                continue;
                            }

                            if (date != null
                                    && !date.equals(
                                    getBookingDate(
                                            booking
                                    )
                            )) {
                                continue;
                            }

                            result.add(booking);
                        }

                        result.sort(
                                (first, second) -> {

                                    int comparison =
                                            Long.compare(
                                                    getBookingStart(first),
                                                    getBookingStart(second)
                                            );

                                    if (comparison != 0) {
                                        return comparison;
                                    }

                                    return first.getId().compareTo(
                                            second.getId()
                                    );
                                }
                        );

                        callback.onSuccess(
                                Collections.unmodifiableList(
                                        result
                                )
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        reportReadError(
                                scope,
                                callback,
                                message
                        );
                    }
                }
        );
    }

    public static void getAvailableSlots(
            @NonNull Context context,
            @NonNull String expectedBarberId,
            @NonNull BookingResponse booking,
            @NonNull String date,
            @NonNull ResultCallback<List<AvailabilitySlotResponse>> callback
    ) {
        RequestScope scope =
                new RequestScope(context);

        loadAvailableSlots(
                scope,
                expectedBarberId,
                booking,
                date,
                callback
        );
    }

    private static void loadAvailableSlots(
            @NonNull RequestScope scope,
            @NonNull String expectedBarberId,
            @NonNull BookingResponse booking,
            @NonNull String date,
            @NonNull ResultCallback<List<AvailabilitySlotResponse>> callback
    ) {
        if (!scope.check(callback)) {
            return;
        }

        String bookingError =
                getBookingEligibilityError(
                        booking,
                        expectedBarberId
                );

        if (bookingError != null) {

            callback.onError(bookingError);

            return;
        }

        if (!AvailabilityResponse.isValidDate(date)) {

            callback.onError(
                    "Ngày đề xuất không hợp lệ."
            );

            return;
        }

        if (date.compareTo(getTodayDate()) < 0) {

            callback.onError(
                    "Ngày đề xuất không được nằm trong quá khứ."
            );

            return;
        }

        BarberScheduleRemoteRepository.getAvailability(
                scope.context,
                expectedBarberId,
                booking.getServiceId(),
                date,
                new BarberScheduleRemoteRepository
                        .AvailabilityCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull AvailabilityResponse availability
                    ) {
                        if (!scope.check(callback)) {
                            return;
                        }

                        if (!availability.matchesQuery(
                                expectedBarberId,
                                booking.getServiceId(),
                                date
                        )) {

                            callback.onError(
                                    "Dữ liệu lịch trống "
                                            + "không đúng thông tin tra cứu."
                            );

                            return;
                        }

                        List<AvailabilitySlotResponse> result =
                                new ArrayList<>();

                        long now =
                                System.currentTimeMillis();

                        for (AvailabilitySlotResponse slot
                                : availability.getUpcomingSlots(now)) {

                            if (slot == null
                                    || !slot.isValid()) {
                                continue;
                            }

                            if (!hasDifferentTimeRange(
                                    booking,
                                    slot
                            )) {
                                continue;
                            }

                            result.add(slot);
                        }

                        callback.onSuccess(
                                Collections.unmodifiableList(
                                        result
                                )
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        reportReadError(
                                scope,
                                callback,
                                message
                        );
                    }
                }
        );
    }

    public static void createRescheduleRequest(
            @NonNull Context context,
            @NonNull String expectedBarberId,
            @NonNull BookingResponse booking,
            @NonNull AvailabilitySlotResponse selectedSlot,
            @NonNull CreateRescheduleRequest request,
            @NonNull CreateCallback callback
    ) {
        RequestScope scope =
                new RequestScope(context);

        if (!scope.check(callback)) {
            return;
        }

        String validationError =
                getCreationValidationError(
                        expectedBarberId,
                        booking,
                        selectedSlot,
                        request
                );

        if (validationError != null) {

            callback.onError(validationError);

            return;
        }

        BarberBookingRemoteRepository.getBarberBookingById(
                scope.context,
                booking.getId(),
                new BarberBookingRemoteRepository
                        .BookingCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull BookingResponse currentBooking
                    ) {
                        if (!scope.check(callback)) {
                            return;
                        }

                        String currentError =
                                getCreationValidationError(
                                        expectedBarberId,
                                        currentBooking,
                                        selectedSlot,
                                        request
                                );

                        if (currentError != null) {

                            callback.onError(currentError);

                            return;
                        }

                        if (!matchesBookingSnapshot(
                                booking,
                                currentBooking
                        )) {

                            callback.onError(
                                    "Thông tin lịch hẹn đã thay đổi. "
                                            + "Vui lòng tải lại lịch hẹn "
                                            + "và lựa chọn thời gian mới."
                            );

                            return;
                        }

                        checkPendingRequestsBeforeCreation(
                                scope,
                                expectedBarberId,
                                currentBooking,
                                selectedSlot,
                                request,
                                callback
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        reportReadError(
                                scope,
                                callback,
                                message
                        );
                    }
                }
        );
    }

    private static void checkPendingRequestsBeforeCreation(
            @NonNull RequestScope scope,
            @NonNull String expectedBarberId,
            @NonNull BookingResponse booking,
            @NonNull AvailabilitySlotResponse selectedSlot,
            @NonNull CreateRescheduleRequest request,
            @NonNull CreateCallback callback
    ) {
        if (!scope.check(callback)) {
            return;
        }

        loadRescheduleRequests(
                scope,
                expectedBarberId,
                RescheduleResponse.STATUS_PENDING,
                new ResultCallback<List<RescheduleResponse>>() {

                    @Override
                    public void onSuccess(
                            @NonNull List<RescheduleResponse> requests
                    ) {
                        if (!scope.check(callback)) {
                            return;
                        }

                        for (RescheduleResponse existing
                                : requests) {

                            if (existing.isPending()
                                    && existing.belongsToBooking(
                                    booking.getId()
                            )) {

                                callback.onError(
                                        "Lịch hẹn này đã có đề xuất "
                                                + "đổi lịch đang chờ "
                                                + "Customer phản hồi."
                                );

                                return;
                            }
                        }

                        checkAvailabilityBeforeCreation(
                                scope,
                                expectedBarberId,
                                booking,
                                selectedSlot,
                                request,
                                callback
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

    private static void checkAvailabilityBeforeCreation(
            @NonNull RequestScope scope,
            @NonNull String expectedBarberId,
            @NonNull BookingResponse booking,
            @NonNull AvailabilitySlotResponse selectedSlot,
            @NonNull CreateRescheduleRequest request,
            @NonNull CreateCallback callback
    ) {
        if (!scope.check(callback)) {
            return;
        }

        String selectedDate =
                selectedSlot.getDate();

        if (!AvailabilityResponse.isValidDate(
                selectedDate
        )) {

            callback.onError(
                    "Ngày của khung giờ đề xuất không hợp lệ."
            );

            return;
        }

        loadAvailableSlots(
                scope,
                expectedBarberId,
                booking,
                selectedDate,
                new ResultCallback<List<AvailabilitySlotResponse>>() {

                    @Override
                    public void onSuccess(
                            @NonNull List<AvailabilitySlotResponse> slots
                    ) {
                        if (!scope.check(callback)) {
                            return;
                        }

                        AvailabilitySlotResponse matchedSlot = null;

                        for (AvailabilitySlotResponse slot : slots) {

                            if (sameSlot(
                                    selectedSlot,
                                    slot
                            )) {

                                matchedSlot = slot;

                                break;
                            }
                        }

                        if (matchedSlot == null) {

                            callback.onError(
                                    "Khung giờ đã chọn không còn khả dụng "
                                            + "hoặc thời lượng dịch vụ "
                                            + "đã thay đổi. "
                                            + "Vui lòng tải lại lịch trống."
                            );

                            return;
                        }

                        submitCreation(
                                scope,
                                expectedBarberId,
                                booking,
                                matchedSlot,
                                request,
                                callback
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

    private static void submitCreation(
            @NonNull RequestScope scope,
            @NonNull String expectedBarberId,
            @NonNull BookingResponse booking,
            @NonNull AvailabilitySlotResponse selectedSlot,
            @NonNull CreateRescheduleRequest request,
            @NonNull CreateCallback callback
    ) {
        if (!scope.check(callback)) {
            return;
        }

        String validationError =
                getCreationValidationError(
                        expectedBarberId,
                        booking,
                        selectedSlot,
                        request
                );

        if (validationError != null) {

            callback.onError(validationError);

            return;
        }

        executeRequest(
                scope,
                api -> api.createBarberRescheduleRequest(
                        booking.getId(),
                        request
                ),
                new ResultCallback<RescheduleResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull RescheduleResponse response
                    ) {
                        if (!scope.isCurrent()) {

                            callback.onUnknownResult(
                                    SESSION_ERROR
                                            + " "
                                            + UNKNOWN_CREATE_RESULT
                            );

                            return;
                        }

                        if (!matchesCreatedRequest(
                                response,
                                expectedBarberId,
                                booking,
                                selectedSlot,
                                request
                        )) {

                            callback.onUnknownResult(
                                    "Dữ liệu đề xuất trả về "
                                            + "không khớp với yêu cầu đã gửi. "
                                            + UNKNOWN_CREATE_RESULT
                            );

                            return;
                        }

                        callback.onSuccess(response);
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        callback.onError(message);
                    }
                },
                callback::onUnknownResult
        );
    }

    private static <T> void executeRequest(
            @NonNull RequestScope scope,
            @NonNull RequestFactory<T> factory,
            @NonNull ResultCallback<T> callback,
            @Nullable UnknownResultCallback unknownCallback
    ) {
        if (!scope.check(callback)) {
            return;
        }

        Call<ApiResponse<T>> request;

        try {

            RescheduleApi api =
                    RetrofitClient
                            .getAuthenticatedInstance(
                                    scope.context
                            )
                            .create(RescheduleApi.class);

            request = factory.create(api);

            request.request();

        } catch (RuntimeException exception) {

            callback.onError(
                    "Không thể khởi tạo yêu cầu đến Backend."
            );

            return;
        }

        if (!scope.isCurrent()) {

            request.cancel();

            callback.onError(SESSION_ERROR);

            return;
        }

        request.enqueue(
                new Callback<ApiResponse<T>>() {

                    @Override
                    public void onResponse(
                            @NonNull Call<ApiResponse<T>> call,
                            @NonNull Response<ApiResponse<T>> response
                    ) {
                        if (!scope.isCurrent()) {

                            closeErrorBody(response);

                            reportUncertainResult(
                                    callback,
                                    unknownCallback,
                                    SESSION_ERROR
                            );

                            return;
                        }

                        if (!response.isSuccessful()) {

                            String message =
                                    getHttpError(response);

                            closeErrorBody(response);

                            if (!scope.isCurrent()) {

                                reportUncertainResult(
                                        callback,
                                        unknownCallback,
                                        SESSION_ERROR
                                );

                                return;
                            }

                            if (unknownCallback != null
                                    && !isDefiniteRejection(
                                    response.code()
                            )) {

                                reportUncertainResult(
                                        callback,
                                        unknownCallback,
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

                            reportUncertainResult(
                                    callback,
                                    unknownCallback,
                                    "Backend không trả về dữ liệu."
                            );

                            return;
                        }

                        if (!body.isSuccess()) {

                            String message =
                                    normalizeOptional(
                                            body.getMessage()
                                    );

                            String translated =
                                    translateBackendMessage(
                                            message
                                    );

                            reportUncertainResult(
                                    callback,
                                    unknownCallback,
                                    translated != null
                                            ? translated
                                            : message != null
                                              ? message
                                              : "Không thể xác nhận kết quả yêu cầu."
                            );

                            return;
                        }

                        T data =
                                body.getData();

                        if (data == null) {

                            reportUncertainResult(
                                    callback,
                                    unknownCallback,
                                    "Dữ liệu trả về không hợp lệ."
                            );

                            return;
                        }

                        if (!scope.isCurrent()) {

                            reportUncertainResult(
                                    callback,
                                    unknownCallback,
                                    SESSION_ERROR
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
                        if (!scope.isCurrent()) {

                            reportUncertainResult(
                                    callback,
                                    unknownCallback,
                                    SESSION_ERROR
                            );

                            return;
                        }

                        String message;

                        if (call.isCanceled()) {

                            message = "Yêu cầu đã bị hủy.";

                        } else if (throwable instanceof
                                RetrofitClient.SessionRequestException) {

                            message =
                                    getSessionRequestError(
                                            (RetrofitClient.SessionRequestException)
                                                    throwable
                                    );

                        } else if (throwable instanceof
                                JsonParseException) {

                            message =
                                    "Không thể xử lý dữ liệu từ Backend.";

                        } else {

                            message =
                                    "Không thể kết nối đến Backend. "
                                            + "Vui lòng kiểm tra kết nối mạng.";
                        }

                        reportUncertainResult(
                                callback,
                                unknownCallback,
                                message
                        );
                    }
                }
        );
    }

    private static boolean isValidRescheduleList(
            @Nullable List<RescheduleResponse> requests,
            @NonNull String expectedBarberId,
            @Nullable String expectedStatus
    ) {
        if (requests == null) {
            return false;
        }

        Set<String> usedIds =
                new HashSet<>();

        Set<String> pendingBookingIds =
                new HashSet<>();

        for (RescheduleResponse request : requests) {

            if (request == null
                    || !request.isValidForBarber(
                    expectedBarberId
            )
                    || !request.matchesStatus(
                    expectedStatus
            )) {
                return false;
            }

            if (!usedIds.add(
                    normalizeId(request.getId())
            )) {
                return false;
            }

            if (request.isPending()
                    && !pendingBookingIds.add(
                    normalizeId(
                            request.getBookingId()
                    )
            )) {
                return false;
            }
        }

        return true;
    }

    private static boolean isValidBooking(
            @Nullable BookingResponse booking,
            @NonNull String expectedBarberId
    ) {
        if (booking == null
                || !RescheduleResponse.isValidUuid(
                expectedBarberId
        )
                || !RescheduleResponse.isValidUuid(
                booking.getId()
        )
                || !RescheduleResponse.isValidUuid(
                booking.getBarberId()
        )
                || !RescheduleResponse.isValidUuid(
                booking.getCustomerId()
        )
                || !RescheduleResponse.isValidUuid(
                booking.getBranchId()
        )
                || !RescheduleResponse.isValidUuid(
                booking.getServiceId()
        )
                || !sameId(
                expectedBarberId,
                booking.getBarberId()
        )) {
            return false;
        }

        Long start =
                getBookingStart(booking);

        Long end =
                getBookingEnd(booking);

        return start != null
                && end != null
                && start < end;
    }

    private static boolean isBookingUpcoming(
            @NonNull BookingResponse booking,
            long currentTimestamp
    ) {
        Long start =
                getBookingStart(booking);

        return start != null
                && start > currentTimestamp;
    }

    @Nullable
    private static String getBookingEligibilityError(
            @Nullable BookingResponse booking,
            @NonNull String expectedBarberId
    ) {
        if (!isValidBooking(
                booking,
                expectedBarberId
        )) {

            return "Thông tin lịch hẹn không hợp lệ "
                    + "hoặc không thuộc Barber hiện tại.";
        }

        if (!booking.isConfirmed()) {

            return "Chỉ lịch hẹn đã xác nhận "
                    + "mới được đề xuất đổi lịch.";
        }

        if (!isBookingUpcoming(
                booking,
                System.currentTimeMillis()
        )) {

            return "Lịch hẹn đã đến thời gian bắt đầu "
                    + "hoặc đã qua thời gian thực hiện.";
        }

        return null;
    }

    @Nullable
    private static String getCreationValidationError(
            @NonNull String expectedBarberId,
            @Nullable BookingResponse booking,
            @Nullable AvailabilitySlotResponse selectedSlot,
            @Nullable CreateRescheduleRequest request
    ) {
        String bookingError =
                getBookingEligibilityError(
                        booking,
                        expectedBarberId
                );

        if (bookingError != null) {
            return bookingError;
        }

        if (selectedSlot == null
                || !selectedSlot.isValid()) {

            return "Vui lòng lựa chọn khung giờ "
                    + "đề xuất hợp lệ.";
        }

        if (!selectedSlot.isUpcoming(
                System.currentTimeMillis()
        )) {

            return "Khung giờ đề xuất "
                    + "phải nằm trong tương lai.";
        }

        if (!hasDifferentTimeRange(
                booking,
                selectedSlot
        )) {

            return "Thời gian đề xuất phải khác "
                    + "thời gian lịch hẹn hiện tại.";
        }

        if (request == null
                || !request.hasValidProposedStartAt()) {

            return "Thời điểm bắt đầu đề xuất "
                    + "không hợp lệ.";
        }

        if (!request.hasValidReason()) {

            return "Lý do đổi lịch không hợp lệ "
                    + "hoặc vượt quá "
                    + CreateRescheduleRequest.MAX_REASON_LENGTH
                    + " ký tự.";
        }

        if (!request.isValidForCreation()) {

            return "Thời gian đề xuất phải nằm trong tương lai.";
        }

        if (!Objects.equals(
                request.getProposedStartTimestamp(),
                selectedSlot.getStartTimestamp()
        )) {

            return "Thời gian gửi Backend "
                    + "không khớp với khung giờ đã chọn.";
        }

        return null;
    }

    private static boolean matchesBookingSnapshot(
            @NonNull BookingResponse expected,
            @NonNull BookingResponse actual
    ) {
        return sameId(
                expected.getId(),
                actual.getId()
        ) && sameId(
                expected.getBarberId(),
                actual.getBarberId()
        ) && sameId(
                expected.getCustomerId(),
                actual.getCustomerId()
        ) && sameId(
                expected.getBranchId(),
                actual.getBranchId()
        ) && sameId(
                expected.getServiceId(),
                actual.getServiceId()
        ) && Objects.equals(
                getBookingStart(expected),
                getBookingStart(actual)
        ) && Objects.equals(
                getBookingEnd(expected),
                getBookingEnd(actual)
        ) && Objects.equals(
                expected.getStatus(),
                actual.getStatus()
        );
    }

    private static boolean hasDifferentTimeRange(
            @NonNull BookingResponse booking,
            @NonNull AvailabilitySlotResponse slot
    ) {
        return !Objects.equals(
                getBookingStart(booking),
                slot.getStartTimestamp()
        ) || !Objects.equals(
                getBookingEnd(booking),
                slot.getEndTimestamp()
        );
    }

    private static boolean sameSlot(
            @NonNull AvailabilitySlotResponse first,
            @NonNull AvailabilitySlotResponse second
    ) {
        return first.isValid()
                && second.isValid()
                && Objects.equals(
                first.getStartTimestamp(),
                second.getStartTimestamp()
        )
                && Objects.equals(
                first.getEndTimestamp(),
                second.getEndTimestamp()
        );
    }

    private static boolean matchesCreatedRequest(
            @Nullable RescheduleResponse response,
            @NonNull String expectedBarberId,
            @NonNull BookingResponse booking,
            @NonNull AvailabilitySlotResponse selectedSlot,
            @NonNull CreateRescheduleRequest request
    ) {
        if (response == null
                || !response.isValidForBarber(
                expectedBarberId
        )
                || !response.isPending()
                || !response.belongsToBooking(
                booking.getId()
        )
                || !response.belongsToCustomer(
                booking.getCustomerId()
        )
                || !response.matchesCreationRequest(
                request
        )) {
            return false;
        }

        return Objects.equals(
                response.getOriginalStartTimestamp(),
                getBookingStart(booking)
        ) && Objects.equals(
                response.getOriginalEndTimestamp(),
                getBookingEnd(booking)
        ) && Objects.equals(
                response.getProposedStartTimestamp(),
                selectedSlot.getStartTimestamp()
        ) && Objects.equals(
                response.getProposedEndTimestamp(),
                selectedSlot.getEndTimestamp()
        );
    }

    @Nullable
    private static Long getBookingStart(
            @NonNull BookingResponse booking
    ) {
        return CreateRescheduleRequest.parseIsoTimestamp(
                booking.getStartAt()
        );
    }

    @Nullable
    private static Long getBookingEnd(
            @NonNull BookingResponse booking
    ) {
        return CreateRescheduleRequest.parseIsoTimestamp(
                booking.getEndAt()
        );
    }

    @Nullable
    private static String getBookingDate(
            @NonNull BookingResponse booking
    ) {
        Long timestamp =
                getBookingStart(booking);

        if (timestamp == null) {
            return null;
        }

        return formatVietnamDate(timestamp);
    }

    @NonNull
    private static String getTodayDate() {

        return formatVietnamDate(
                System.currentTimeMillis()
        );
    }

    @NonNull
    private static String formatVietnamDate(
            long timestamp
    ) {
        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        "yyyy-MM-dd",
                        Locale.US
                );

        formatter.setTimeZone(
                VIETNAM_TIME_ZONE
        );

        return formatter.format(
                new Date(timestamp)
        );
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

    private static void reportReadError(
            @NonNull RequestScope scope,
            @NonNull ResultCallback<?> callback,
            @NonNull String message
    ) {
        callback.onError(
                scope.isCurrent()
                        ? message
                        : SESSION_ERROR
        );
    }

    private static void reportUncertainResult(
            @NonNull ResultCallback<?> callback,
            @Nullable UnknownResultCallback unknownCallback,
            @NonNull String message
    ) {
        if (unknownCallback == null) {

            callback.onError(message);

        } else {

            unknownCallback.onUnknownResult(
                    message
                            + "\n\n"
                            + UNKNOWN_CREATE_RESULT
            );
        }
    }

    @NonNull
    private static String getSessionRequestError(
            @NonNull RetrofitClient.SessionRequestException exception
    ) {
        switch (exception.getReason()) {

            case SESSION_CHANGED:

                return SESSION_ERROR;

            case REFRESH_NETWORK_ERROR:

                return "Không thể làm mới phiên đăng nhập "
                        + "do lỗi kết nối mạng.";

            case REFRESH_RATE_LIMITED:

                return "Đã gửi quá nhiều yêu cầu xác thực. "
                        + "Vui lòng thử lại sau.";

            case REFRESH_SERVER_ERROR:

                return "Máy chủ xác thực đang gặp sự cố.";

            case REFRESH_INVALID_RESPONSE:

                return "Dữ liệu xác thực trả về không hợp lệ.";

            case REFRESH_STORAGE_ERROR:

                return "Không thể cập nhật thông tin phiên đăng nhập.";

            case REFRESH_HTTP_ERROR:

                return "Không thể làm mới phiên đăng nhập.";

            default:

                return "Không thể xác thực yêu cầu.";
        }
    }

    @NonNull
    private static String getHttpError(
            @NonNull Response<?> response
    ) {
        String backendMessage =
                getBackendErrorMessage(response);

        String translated =
                translateBackendMessage(
                        backendMessage
                );

        if (translated != null) {
            return translated;
        }

        int statusCode =
                response.code();

        switch (statusCode) {

            case 400:
            case 422:

                return "Thông tin đề xuất đổi lịch "
                        + "không hợp lệ.";

            case 401:

                return "Phiên đăng nhập đã hết hạn. "
                        + "Vui lòng đăng nhập lại.";

            case 403:

                return "Tài khoản không có quyền "
                        + "thực hiện chức năng này.";

            case 404:

                return "Không tìm thấy lịch hẹn "
                        + "hoặc đề xuất đổi lịch.";

            case 405:

                return "Backend không hỗ trợ phương thức này.";

            case 409:

                return "Dữ liệu lịch hẹn hoặc khung giờ "
                        + "đang có xung đột. "
                        + "Vui lòng tải lại dữ liệu.";

            case 429:

                return "Bạn đang gửi quá nhiều yêu cầu. "
                        + "Vui lòng thử lại sau.";

            default:

                if (statusCode >= 500) {

                    return "Máy chủ đang gặp sự cố. "
                            + "Vui lòng thử lại sau.";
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

            case "barber account is not available":

                return "Tài khoản Barber không khả dụng.";

            case "barber account is inactive":

                return "Tài khoản Barber hiện không hoạt động.";

            case "barber profile not found":

                return "Không tìm thấy hồ sơ Barber.";

            case "booking not found":

                return "Không tìm thấy lịch hẹn "
                        + "thuộc Barber hiện tại.";

            case "reschedule request not found":

                return "Không tìm thấy đề xuất đổi lịch.";

            case "barber is not assigned to this booking":

                return "Lịch hẹn không được phân công "
                        + "cho Barber hiện tại.";

            case "only confirmed bookings can be rescheduled":

                return "Chỉ lịch hẹn đã xác nhận "
                        + "mới được đề xuất đổi lịch.";

            case "selected time must be in the future":

                return "Thời gian được lựa chọn "
                        + "phải nằm trong tương lai.";

            case "assigned barber is not active":

                return "Barber được phân công "
                        + "hiện không hoạt động.";

            case "booking service is not active":

                return "Dịch vụ của lịch hẹn "
                        + "hiện không hoạt động.";

            case "booking branch is not active":

                return "Chi nhánh của lịch hẹn "
                        + "hiện không hoạt động.";

            case "barber branch has changed":

                return "Chi nhánh làm việc của Barber "
                        + "đã thay đổi.";

            case "service is not assigned to this barber":

                return "Dịch vụ này không còn được "
                        + "phân công cho Barber.";

            case "a pending reschedule request already exists":

                return "Lịch hẹn đã có đề xuất đổi lịch "
                        + "đang chờ Customer phản hồi.";

            case "proposed time is outside the available schedule":

                return "Thời gian đề xuất không nằm "
                        + "trong lịch làm việc khả dụng.";

            case "proposed time slot is already booked":

                return "Khung giờ đề xuất đã được đặt. "
                        + "Vui lòng lựa chọn khung giờ khác.";

            case "proposed time must differ from the current booking time":

                return "Thời gian đề xuất phải khác "
                        + "thời gian lịch hẹn hiện tại.";

            case "invalid service time range":

                return "Khoảng thời gian thực hiện "
                        + "dịch vụ không hợp lệ.";

            case "invalid date and time":

                return "Thông tin ngày và giờ không hợp lệ.";

            case "end time must be later than start time":

                return "Thời gian kết thúc phải sau "
                        + "thời gian bắt đầu.";

            case "validation failed":

                return "Thông tin đề xuất đổi lịch không hợp lệ. "
                        + "Vui lòng kiểm tra lại.";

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

    private static boolean sameId(
            @Nullable String first,
            @Nullable String second
    ) {
        return first != null
                && second != null
                && first.equalsIgnoreCase(second);
    }

    @Nullable
    private static String normalizeId(
            @Nullable String value
    ) {
        return value == null
                ? null
                : value.toLowerCase(Locale.ROOT);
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