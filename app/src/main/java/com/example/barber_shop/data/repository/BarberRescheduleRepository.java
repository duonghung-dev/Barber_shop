
package com.example.barber_shop.data.repository;

import android.content.Context;
import android.content.SharedPreferences;

import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.model.BarberRescheduleRequest;
import com.example.barber_shop.data.model.Booking;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

public final class BarberRescheduleRepository {

    private static final String PREF_NAME =
            "barber_update_reschedule";

    private static final String KEY_REQUESTS =
            "reschedule_requests_json";

    private static final Object LOCK = new Object();

    private BarberRescheduleRepository() {
    }

    public static List<Booking> getEligibleBookingsForCurrentBarberOnDate(
            Context context,
            String date
    ) {
        Context appContext = requireContext(context);
        SessionManager sessionManager = new SessionManager(appContext);
        String barberId = requireBarberSession(sessionManager);

        if (!BarberRescheduleRequest.isValidDate(date)) {
            throw new IllegalArgumentException(
                    "Ngày tìm lịch hẹn không hợp lệ."
            );
        }

        synchronized (LOCK) {
            List<Booking> bookings =
                    BookingRepository.getBookingsForBarberOnDate(
                            appContext,
                            barberId,
                            date
                    );

            if (bookings == null) {
                throw new IllegalStateException(
                        "Không nhận được dữ liệu lịch hẹn."
                );
            }

            List<BarberRescheduleRequest> existingRequests =
                    readAllRequests(getPreferences(appContext));

            List<Booking> result = new ArrayList<>();
            Set<String> seenBookingCodes = new HashSet<>();
            long now = System.currentTimeMillis();

            for (Booking booking : bookings) {
                if (!isEligibleBooking(
                        booking,
                        barberId,
                        date,
                        now
                )) {
                    continue;
                }

                String bookingCode = normalize(
                        booking.getBookingCode()
                );

                if (!seenBookingCodes.add(bookingCode)) {
                    continue;
                }

                if (hasPendingRequest(
                        existingRequests,
                        barberId,
                        bookingCode
                )) {
                    continue;
                }

                result.add(booking);
            }

            requireSameBarberSession(
                    sessionManager,
                    barberId
            );

            Collections.sort(
                    result,
                    (first, second) -> first.getBookingTime()
                            .compareTo(second.getBookingTime())
            );

            return result;
        }
    }

    public static List<BarberRescheduleRequest> getRequestsForCurrentBarber(
            Context context
    ) {
        Context appContext = requireContext(context);
        SessionManager sessionManager = new SessionManager(appContext);
        String barberId = requireBarberSession(sessionManager);

        synchronized (LOCK) {
            List<BarberRescheduleRequest> allRequests =
                    readAllRequests(getPreferences(appContext));

            List<BarberRescheduleRequest> result =
                    new ArrayList<>();

            for (BarberRescheduleRequest request : allRequests) {
                if (barberId.equals(request.getBarberId())) {
                    result.add(request);
                }
            }

            requireSameBarberSession(
                    sessionManager,
                    barberId
            );

            Collections.sort(result, (first, second) -> {
                int byCreatedAt = Long.compare(
                        second.getCreatedAtMillis(),
                        first.getCreatedAtMillis()
                );

                if (byCreatedAt != 0) {
                    return byCreatedAt;
                }

                return second.getRequestId().compareTo(
                        first.getRequestId()
                );
            });

            return result;
        }
    }

    public static List<BarberRescheduleRequest> getRequestsForAdmin(
            Context context
    ) {
        Context appContext = requireContext(context);
        SessionManager sessionManager = new SessionManager(appContext);
        String adminId = requireAdminSession(sessionManager);

        synchronized (LOCK) {
            requireSameAdminSession(sessionManager, adminId);

            List<BarberRescheduleRequest> result =
                    readAllRequests(getPreferences(appContext));

            requireSameAdminSession(sessionManager, adminId);

            Collections.sort(result, (first, second) -> {
                int byCreatedAt = Long.compare(
                        second.getCreatedAtMillis(),
                        first.getCreatedAtMillis()
                );

                if (byCreatedAt != 0) {
                    return byCreatedAt;
                }

                return second.getRequestId().compareTo(
                        first.getRequestId()
                );
            });

            requireSameAdminSession(sessionManager, adminId);
            return result;
        }
    }

    public static BarberRescheduleRequest createRescheduleRequest(
            Context context,
            String bookingCode,
            String originalDate,
            String proposedDate,
            String proposedTime,
            String reason,
            String note
    ) {
        Context appContext = requireContext(context);
        SessionManager sessionManager = new SessionManager(appContext);
        String barberId = requireBarberSession(sessionManager);

        String normalizedBookingCode = requireText(
                bookingCode,
                "Mã lịch hẹn"
        );

        if (!BarberRescheduleRequest.isValidDate(originalDate)) {
            throw new IllegalArgumentException(
                    "Ngày hẹn ban đầu không hợp lệ."
            );
        }

        if (!BarberRescheduleRequest.isValidDate(proposedDate)
                || !BarberRescheduleRequest.isValidTime(proposedTime)) {
            throw new IllegalArgumentException(
                    "Ngày hoặc giờ đề xuất không hợp lệ."
            );
        }

        synchronized (LOCK) {
            requireSameBarberSession(
                    sessionManager,
                    barberId
            );

            SharedPreferences preferences =
                    getPreferences(appContext);

            JSONArray storedRequests =
                    readRequestsArray(preferences);

            List<BarberRescheduleRequest> existingRequests =
                    parseRequests(storedRequests);

            long now = System.currentTimeMillis();

            if (parseDateTimeMillis(
                    proposedDate,
                    proposedTime
            ) <= now) {
                throw new IllegalArgumentException(
                        "Thời gian đề xuất phải sau thời điểm hiện tại."
                );
            }

            List<Booking> originalBookings =
                    BookingRepository.getBookingsForBarberOnDate(
                            appContext,
                            barberId,
                            originalDate
                    );

            if (originalBookings == null) {
                throw new IllegalStateException(
                        "Không thể xác minh lịch hẹn ban đầu."
                );
            }

            Booking selectedBooking = null;

            for (Booking booking : originalBookings) {
                if (booking == null
                        || !normalizedBookingCode.equals(
                        normalize(booking.getBookingCode())
                )) {
                    continue;
                }

                if (selectedBooking != null) {
                    throw new IllegalStateException(
                            "Phát hiện mã lịch hẹn bị trùng."
                    );
                }

                selectedBooking = booking;
            }

            if (selectedBooking == null) {
                throw new IllegalArgumentException(
                        "Không tìm thấy lịch hẹn cần đổi."
                );
            }

            if (!barberId.equals(
                    normalize(selectedBooking.getBarberId())
            )) {
                throw new SecurityException(
                        "Bạn không có quyền đề xuất đổi lịch hẹn này."
                );
            }

            if (!isEligibleBooking(
                    selectedBooking,
                    barberId,
                    originalDate,
                    now
            )) {
                throw new IllegalStateException(
                        "Lịch hẹn không còn đủ điều kiện đổi lịch."
                );
            }

            if (hasPendingRequest(
                    existingRequests,
                    barberId,
                    normalizedBookingCode
            )) {
                throw new IllegalStateException(
                        "Lịch hẹn này đã có một đề xuất đang chờ phản hồi."
                );
            }

            String originalTime = normalize(
                    selectedBooking.getBookingTime()
            );

            if (originalDate.equals(proposedDate)
                    && originalTime.equals(proposedTime)) {
                throw new IllegalArgumentException(
                        "Thời gian đề xuất phải khác thời gian hẹn ban đầu."
                );
            }

            ensureNoBookingAtProposedTime(
                    appContext,
                    barberId,
                    normalizedBookingCode,
                    proposedDate,
                    proposedTime
            );

            for (BarberRescheduleRequest existing : existingRequests) {
                if (!barberId.equals(existing.getBarberId())
                        || !existing.isPending()) {
                    continue;
                }

                if (proposedDate.equals(existing.getProposedDate())
                        && proposedTime.equals(existing.getProposedTime())) {
                    throw new IllegalStateException(
                            "Đã có đề xuất khác đang chờ cho khung giờ này."
                    );
                }
            }

            String requestId;

            do {
                requestId = "RSC_"
                        + UUID.randomUUID()
                        .toString()
                        .replace("-", "")
                        .toUpperCase(Locale.US);
            } while (containsRequestId(existingRequests, requestId));

            BarberRescheduleRequest newRequest =
                    new BarberRescheduleRequest(
                            requestId,
                            barberId,
                            normalizedBookingCode,
                            selectedBooking.getServiceName(),
                            originalDate,
                            originalTime,
                            proposedDate,
                            proposedTime,
                            reason,
                            note,
                            BarberRescheduleRequest.STATUS_PENDING,
                            now
                    );

            try {
                storedRequests.put(toJson(newRequest));
            } catch (JSONException e) {
                throw new IllegalStateException(
                        "Không thể tạo dữ liệu đề xuất.",
                        e
                );
            }

            requireSameBarberSession(
                    sessionManager,
                    barberId
            );

            saveRequests(
                    preferences,
                    storedRequests
            );

            return newRequest;
        }
    }

    public static BarberRescheduleRequest cancelRescheduleRequest(
            Context context,
            String requestId
    ) {
        Context appContext = requireContext(context);
        SessionManager sessionManager = new SessionManager(appContext);
        String barberId = requireBarberSession(sessionManager);

        String normalizedRequestId = requireText(
                requestId,
                "Mã đề xuất"
        );

        synchronized (LOCK) {
            requireSameBarberSession(
                    sessionManager,
                    barberId
            );

            SharedPreferences preferences =
                    getPreferences(appContext);

            JSONArray storedRequests =
                    readRequestsArray(preferences);

            List<BarberRescheduleRequest> allRequests =
                    parseRequests(storedRequests);

            int matchedIndex = -1;
            BarberRescheduleRequest matchedRequest = null;

            for (int i = 0; i < allRequests.size(); i++) {
                BarberRescheduleRequest request = allRequests.get(i);

                if (!normalizedRequestId.equals(
                        request.getRequestId()
                )) {
                    continue;
                }

                if (matchedIndex >= 0) {
                    throw new IllegalStateException(
                            "Phát hiện mã đề xuất bị trùng."
                    );
                }

                matchedIndex = i;
                matchedRequest = request;
            }

            if (matchedRequest == null) {
                throw new IllegalArgumentException(
                        "Không tìm thấy đề xuất đổi lịch."
                );
            }

            if (!barberId.equals(matchedRequest.getBarberId())) {
                throw new SecurityException(
                        "Bạn không có quyền hủy đề xuất này."
                );
            }

            if (!matchedRequest.canCancel()) {
                throw new IllegalStateException(
                        "Chỉ có thể hủy đề xuất đang chờ phản hồi."
                );
            }

            BarberRescheduleRequest cancelledRequest =
                    matchedRequest.withStatus(
                            BarberRescheduleRequest.STATUS_CANCELLED
                    );

            try {
                JSONObject item = storedRequests.getJSONObject(
                        matchedIndex
                );

                item.put(
                        "status",
                        cancelledRequest.getStatus()
                );
            } catch (JSONException e) {
                throw new IllegalStateException(
                        "Không thể cập nhật trạng thái đề xuất.",
                        e
                );
            }

            requireSameBarberSession(
                    sessionManager,
                    barberId
            );

            saveRequests(
                    preferences,
                    storedRequests
            );

            return cancelledRequest;
        }
    }

    private static boolean isEligibleBooking(
            Booking booking,
            String barberId,
            String bookingDate,
            long now
    ) {
        if (booking == null
                || !barberId.equals(
                normalize(booking.getBarberId())
        )) {
            return false;
        }

        if (!Booking.STATUS_CONFIRMED.equals(
                booking.getStatus()
        )) {
            return false;
        }

        String bookingCode = normalize(
                booking.getBookingCode()
        );

        String serviceName = normalize(
                booking.getServiceName()
        );

        String bookingTime = normalize(
                booking.getBookingTime()
        );

        if (bookingCode == null
                || serviceName == null
                || !BarberRescheduleRequest.isValidTime(
                bookingTime
        )) {
            return false;
        }

        return parseDateTimeMillis(
                bookingDate,
                bookingTime
        ) > now;
    }

    private static void ensureNoBookingAtProposedTime(
            Context context,
            String barberId,
            String excludedBookingCode,
            String proposedDate,
            String proposedTime
    ) {
        List<Booking> bookings =
                BookingRepository.getBookingsForBarberOnDate(
                        context,
                        barberId,
                        proposedDate
                );

        if (bookings == null) {
            throw new IllegalStateException(
                    "Không thể kiểm tra lịch hẹn tại thời gian đề xuất."
            );
        }

        for (Booking booking : bookings) {
            if (booking == null
                    || !barberId.equals(
                    normalize(booking.getBarberId())
            )) {
                continue;
            }

            if (excludedBookingCode.equals(
                    normalize(booking.getBookingCode())
            )) {
                continue;
            }

            if (!Booking.STATUS_CONFIRMED.equals(
                    booking.getStatus()
            )) {
                continue;
            }

            if (proposedTime.equals(
                    normalize(booking.getBookingTime())
            )) {
                throw new IllegalStateException(
                        "Giờ đề xuất trùng giờ bắt đầu của một lịch hẹn khác."
                );
            }
        }
    }

    private static boolean hasPendingRequest(
            List<BarberRescheduleRequest> requests,
            String barberId,
            String bookingCode
    ) {
        for (BarberRescheduleRequest request : requests) {
            if (barberId.equals(request.getBarberId())
                    && bookingCode.equals(request.getBookingCode())
                    && request.isPending()) {
                return true;
            }
        }

        return false;
    }

    private static boolean containsRequestId(
            List<BarberRescheduleRequest> requests,
            String requestId
    ) {
        for (BarberRescheduleRequest request : requests) {
            if (requestId.equals(request.getRequestId())) {
                return true;
            }
        }

        return false;
    }

    private static long parseDateTimeMillis(
            String date,
            String time
    ) {
        if (!BarberRescheduleRequest.isValidDate(date)
                || !BarberRescheduleRequest.isValidTime(time)) {
            throw new IllegalArgumentException(
                    "Ngày hoặc giờ không hợp lệ."
            );
        }

        String value = date + " " + time;

        SimpleDateFormat format = new SimpleDateFormat(
                "yyyy-MM-dd HH:mm",
                Locale.US
        );

        format.setLenient(false);

        ParsePosition position = new ParsePosition(0);
        Date parsed = format.parse(value, position);

        if (parsed == null
                || position.getIndex() != value.length()) {
            throw new IllegalArgumentException(
                    "Không thể xác định thời gian lịch hẹn."
            );
        }

        return parsed.getTime();
    }

    private static List<BarberRescheduleRequest> readAllRequests(
            SharedPreferences preferences
    ) {
        return parseRequests(
                readRequestsArray(preferences)
        );
    }

    private static JSONArray readRequestsArray(
            SharedPreferences preferences
    ) {
        String json = preferences.getString(
                KEY_REQUESTS,
                "[]"
        );

        if (json == null) {
            throw new IllegalStateException(
                    "Dữ liệu đề xuất đổi lịch không hợp lệ."
            );
        }

        try {
            return new JSONArray(json);
        } catch (JSONException e) {
            throw new IllegalStateException(
                    "Không thể đọc danh sách đề xuất.",
                    e
            );
        }
    }

    private static List<BarberRescheduleRequest> parseRequests(
            JSONArray items
    ) {
        List<BarberRescheduleRequest> result =
                new ArrayList<>();

        try {
            for (int i = 0; i < items.length(); i++) {
                JSONObject item = items.getJSONObject(i);

                result.add(
                        new BarberRescheduleRequest(
                                item.getString("requestId"),
                                item.getString("barberId"),
                                item.getString("bookingCode"),
                                item.getString("serviceName"),
                                item.getString("originalDate"),
                                item.getString("originalTime"),
                                item.getString("proposedDate"),
                                item.getString("proposedTime"),
                                item.getString("reason"),
                                item.optString("note", ""),
                                item.getString("status"),
                                item.getLong("createdAtMillis")
                        )
                );
            }
        } catch (JSONException | IllegalArgumentException e) {
            throw new IllegalStateException(
                    "Dữ liệu đề xuất đã lưu không hợp lệ.",
                    e
            );
        }

        return result;
    }

    private static JSONObject toJson(
            BarberRescheduleRequest request
    ) throws JSONException {
        JSONObject item = new JSONObject();

        item.put("requestId", request.getRequestId());
        item.put("barberId", request.getBarberId());
        item.put("bookingCode", request.getBookingCode());
        item.put("serviceName", request.getServiceName());
        item.put("originalDate", request.getOriginalDate());
        item.put("originalTime", request.getOriginalTime());
        item.put("proposedDate", request.getProposedDate());
        item.put("proposedTime", request.getProposedTime());
        item.put("reason", request.getReason());
        item.put("note", request.getNote());
        item.put("status", request.getStatus());
        item.put(
                "createdAtMillis",
                request.getCreatedAtMillis()
        );

        return item;
    }

    private static void saveRequests(
            SharedPreferences preferences,
            JSONArray requests
    ) {
        boolean saved = preferences.edit()
                .putString(
                        KEY_REQUESTS,
                        requests.toString()
                )
                .commit();

        if (!saved) {
            throw new IllegalStateException(
                    "Không thể lưu đề xuất đổi lịch. Vui lòng thử lại."
            );
        }
    }

    private static SharedPreferences getPreferences(
            Context context
    ) {
        return context.getSharedPreferences(
                PREF_NAME,
                Context.MODE_PRIVATE
        );
    }

    private static Context requireContext(Context context) {
        if (context == null) {
            throw new IllegalArgumentException(
                    "Không thể truy cập dữ liệu ứng dụng."
            );
        }

        Context appContext = context.getApplicationContext();

        return appContext == null
                ? context
                : appContext;
    }

    private static String requireBarberSession(
            SessionManager sessionManager
    ) {
        String barberId = normalize(
                sessionManager.getUserId()
        );

        if (!sessionManager.isBarber()
                || barberId == null) {
            throw new SecurityException(
                    "Bạn cần đăng nhập bằng tài khoản Barber."
            );
        }

        return barberId;
    }

    private static void requireSameBarberSession(
            SessionManager sessionManager,
            String expectedBarberId
    ) {
        if (!sessionManager.isBarber()
                || !expectedBarberId.equals(
                normalize(sessionManager.getUserId())
        )) {
            throw new SecurityException(
                    "Phiên đăng nhập Barber đã thay đổi."
            );
        }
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
        if (!sessionManager.isAdmin()
                || !expectedAdminId.equals(
                normalize(sessionManager.getUserId())
        )) {
            throw new SecurityException(
                    "Phiên đăng nhập Admin đã thay đổi."
            );
        }
    }

    private static String requireText(
            String value,
            String fieldName
    ) {
        String normalized = normalize(value);

        if (normalized == null) {
            throw new IllegalArgumentException(
                    fieldName + " không được để trống."
            );
        }

        return normalized;
    }

    private static String normalize(String value) {
        if (value == null) {
            return null;
        }

        String normalized = value.trim();

        return normalized.isEmpty()
                ? null
                : normalized;
    }
}
