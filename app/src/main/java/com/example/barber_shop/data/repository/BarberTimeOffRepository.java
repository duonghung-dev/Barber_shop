
package com.example.barber_shop.data.repository;

import android.content.Context;
import android.content.SharedPreferences;

import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.model.BarberTimeOff;
import com.example.barber_shop.data.model.Booking;
import com.example.barber_shop.data.model.WorkShift;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class BarberTimeOffRepository {

    private static final String PREF_NAME = "barber_update_time_off";
    private static final String KEY_REQUESTS = "requests_json";
    private static final Object LOCK = new Object();

    private BarberTimeOffRepository() {
    }

    public static List<BarberTimeOff> getRequestsForCurrentBarber(
            Context context
    ) {
        Context appContext = requireContext(context);
        SessionManager sessionManager = new SessionManager(appContext);
        String barberId = requireBarberSession(sessionManager);

        synchronized (LOCK) {
            List<BarberTimeOff> allRequests = readAllRequests(
                    getPreferences(appContext)
            );

            List<BarberTimeOff> result = new ArrayList<>();

            for (BarberTimeOff request : allRequests) {
                if (barberId.equals(request.getBarberId())) {
                    result.add(request);
                }
            }

            requireSameBarberSession(sessionManager, barberId);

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

    public static BarberTimeOff createTimeOffRequest(
            Context context,
            String type,
            String startDate,
            String endDate,
            String startTime,
            String endTime,
            String reason,
            String note
    ) {
        Context appContext = requireContext(context);
        SessionManager sessionManager = new SessionManager(appContext);
        String barberId = requireBarberSession(sessionManager);

        synchronized (LOCK) {
            requireSameBarberSession(sessionManager, barberId);

            SharedPreferences preferences = getPreferences(appContext);
            JSONArray storedRequests = readRequestsArray(preferences);
            List<BarberTimeOff> allRequests = parseRequests(storedRequests);

            long createdAtMillis = System.currentTimeMillis();
            String requestId;

            do {
                requestId = "TOF_" + UUID.randomUUID()
                        .toString()
                        .replace("-", "")
                        .toUpperCase(Locale.US);
            } while (containsRequestId(allRequests, requestId));

            BarberTimeOff newRequest = new BarberTimeOff(
                    requestId,
                    barberId,
                    type,
                    startDate,
                    endDate,
                    startTime,
                    endTime,
                    reason,
                    note,
                    BarberTimeOff.STATUS_PENDING,
                    createdAtMillis
            );

            requireFutureStart(newRequest, createdAtMillis);

            for (BarberTimeOff existing : allRequests) {
                if (!barberId.equals(existing.getBarberId())) {
                    continue;
                }

                if (!existing.isPending() && !existing.isApproved()) {
                    continue;
                }

                if (overlaps(existing, newRequest)) {
                    throw new IllegalArgumentException(
                            "Thời gian nghỉ trùng với yêu cầu đang chờ duyệt hoặc đã duyệt."
                    );
                }
            }

            try {
                storedRequests.put(toJson(newRequest));
            } catch (JSONException e) {
                throw new IllegalStateException(
                        "Không thể tạo dữ liệu yêu cầu nghỉ.",
                        e
                );
            }

            requireSameBarberSession(sessionManager, barberId);
            saveRequests(preferences, storedRequests);

            return newRequest;
        }
    }

    public static BarberTimeOff cancelTimeOffRequest(
            Context context,
            String requestId
    ) {
        Context appContext = requireContext(context);
        SessionManager sessionManager = new SessionManager(appContext);
        String barberId = requireBarberSession(sessionManager);
        String normalizedRequestId = normalize(requestId);

        if (normalizedRequestId == null) {
            throw new IllegalArgumentException(
                    "Mã yêu cầu nghỉ không hợp lệ."
            );
        }

        synchronized (LOCK) {
            requireSameBarberSession(sessionManager, barberId);

            SharedPreferences preferences = getPreferences(appContext);
            JSONArray storedRequests = readRequestsArray(preferences);
            List<BarberTimeOff> allRequests = parseRequests(storedRequests);
            int matchedIndex = -1;
            BarberTimeOff matchedRequest = null;

            for (int i = 0; i < allRequests.size(); i++) {
                BarberTimeOff request = allRequests.get(i);

                if (!normalizedRequestId.equals(request.getRequestId())) {
                    continue;
                }

                if (matchedIndex >= 0) {
                    throw new IllegalStateException(
                            "Có nhiều yêu cầu nghỉ trùng mã."
                    );
                }

                matchedIndex = i;
                matchedRequest = request;
            }

            if (matchedRequest == null) {
                throw new IllegalArgumentException(
                        "Không tìm thấy yêu cầu nghỉ."
                );
            }

            if (!barberId.equals(matchedRequest.getBarberId())) {
                throw new SecurityException(
                        "Bạn không có quyền hủy yêu cầu nghỉ này."
                );
            }

            if (!matchedRequest.isPending()) {
                throw new IllegalStateException(
                        "Chỉ có thể hủy yêu cầu đang chờ duyệt."
                );
            }

            BarberTimeOff cancelledRequest = matchedRequest.withStatus(
                    BarberTimeOff.STATUS_CANCELLED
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
                        "Không thể cập nhật trạng thái yêu cầu nghỉ.",
                        e
                );
            }

            requireSameBarberSession(sessionManager, barberId);
            saveRequests(preferences, storedRequests);

            return cancelledRequest;
        }
    }

    public static List<BarberTimeOff> getRequestsForAdmin(
            Context context
    ) {
        Context appContext = requireContext(context);
        SessionManager sessionManager = new SessionManager(appContext);
        String adminId = requireAdminSession(sessionManager);

        synchronized (LOCK) {
            requireSameAdminSession(sessionManager, adminId);

            List<BarberTimeOff> result = readAllRequests(
                    getPreferences(appContext)
            );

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

            return result;
        }
    }

    public static BarberTimeOff findRequestForAdminById(
            Context context,
            String requestId
    ) {
        Context appContext = requireContext(context);
        SessionManager sessionManager = new SessionManager(appContext);
        String adminId = requireAdminSession(sessionManager);
        String normalizedRequestId = normalize(requestId);

        if (normalizedRequestId == null) {
            throw new IllegalArgumentException("Mã yêu cầu nghỉ không hợp lệ.");
        }

        synchronized (LOCK) {
            requireSameAdminSession(sessionManager, adminId);
            List<BarberTimeOff> requests = readAllRequests(
                    getPreferences(appContext)
            );

            BarberTimeOff found = null;

            for (BarberTimeOff request : requests) {
                if (!normalizedRequestId.equals(request.getRequestId())) {
                    continue;
                }

                if (found != null) {
                    throw new IllegalStateException("Có nhiều yêu cầu nghỉ trùng mã.");
                }

                found = request;
            }

            requireSameAdminSession(sessionManager, adminId);
            return found;
        }
    }

    public static BarberTimeOff reviewTimeOffRequest(
            Context context,
            String requestId,
            String newStatus
    ) {
        Context appContext = requireContext(context);
        SessionManager sessionManager = new SessionManager(appContext);
        String adminId = requireAdminSession(sessionManager);
        String normalizedRequestId = normalize(requestId);
        String normalizedStatus = normalize(newStatus);

        if (normalizedRequestId == null) {
            throw new IllegalArgumentException("Mã yêu cầu nghỉ không hợp lệ.");
        }

        if (!BarberTimeOff.STATUS_APPROVED.equals(normalizedStatus)
                && !BarberTimeOff.STATUS_REJECTED.equals(normalizedStatus)) {
            throw new IllegalArgumentException(
                    "Admin chỉ có thể duyệt hoặc từ chối yêu cầu nghỉ."
            );
        }

        synchronized (LOCK) {
            requireSameAdminSession(sessionManager, adminId);

            SharedPreferences preferences = getPreferences(appContext);
            JSONArray storedRequests = readRequestsArray(preferences);
            List<BarberTimeOff> requests = parseRequests(storedRequests);
            int matchedIndex = -1;
            BarberTimeOff matchedRequest = null;

            for (int i = 0; i < requests.size(); i++) {
                BarberTimeOff request = requests.get(i);

                if (!normalizedRequestId.equals(request.getRequestId())) {
                    continue;
                }

                if (matchedIndex >= 0) {
                    throw new IllegalStateException("Có nhiều yêu cầu nghỉ trùng mã.");
                }

                matchedIndex = i;
                matchedRequest = request;
            }

            if (matchedRequest == null) {
                throw new IllegalArgumentException("Không tìm thấy yêu cầu nghỉ.");
            }

            if (!matchedRequest.isPending()) {
                throw new IllegalStateException(
                        "Chỉ có thể xét duyệt yêu cầu đang chờ duyệt."
                );
            }

            if (BarberTimeOff.STATUS_APPROVED.equals(normalizedStatus)) {
                requireNoActiveScheduleConflicts(appContext, matchedRequest);
            }

            BarberTimeOff reviewedRequest = matchedRequest.withStatus(
                    normalizedStatus
            );

            try {
                storedRequests.getJSONObject(matchedIndex).put(
                        "status",
                        reviewedRequest.getStatus()
                );
            } catch (JSONException e) {
                throw new IllegalStateException(
                        "Không thể cập nhật trạng thái yêu cầu nghỉ.",
                        e
                );
            }

            requireSameAdminSession(sessionManager, adminId);
            saveRequests(preferences, storedRequests);
            return reviewedRequest;
        }
    }

    private static void requireNoActiveScheduleConflicts(
            Context context,
            BarberTimeOff request
    ) {
        List<Booking> bookings = BookingRepository.getBookingsForBarber(
                context,
                request.getBarberId()
        );

        for (Booking booking : bookings) {
            if (booking == null || !booking.isActive()) {
                continue;
            }

            if (overlapsTimeOff(
                    request,
                    booking.getBookingDate(),
                    booking.getBookingTime(),
                    booking.getDurationMinutes()
            )) {
                throw new IllegalStateException(
                        "Có Booking còn hiệu lực trong thời gian xin nghỉ. "
                                + "Vui lòng xử lý Booking trước khi duyệt."
                );
            }
        }

        List<WorkShift> shifts = WorkShiftRepository.getManagedShifts(context);

        for (WorkShift shift : shifts) {
            if (shift == null
                    || !shift.isScheduled()
                    || !request.getBarberId().equals(shift.getBarberId())) {
                continue;
            }

            if (overlapsTimeOff(
                    request,
                    shift.getWorkDate(),
                    shift.getStartTime(),
                    shift.getDurationMinutes()
            )) {
                throw new IllegalStateException(
                        "Ca làm đã phân công trùng thời gian xin nghỉ. "
                                + "Vui lòng điều chỉnh hoặc hủy ca trước khi duyệt."
                );
            }
        }
    }

    private static boolean overlapsTimeOff(
            BarberTimeOff request,
            String date,
            String startTime,
            int durationMinutes
    ) {
        if (date == null
                || date.compareTo(request.getStartDate()) < 0
                || date.compareTo(request.getEndDate()) > 0) {
            return false;
        }

        if (request.isFullDay()) {
            return true;
        }

        int start = toMinutes(startTime);

        if (durationMinutes <= 0 || (long) start + durationMinutes > 24 * 60) {
            throw new IllegalStateException("Dữ liệu thời gian của lịch không hợp lệ.");
        }

        int end = start + durationMinutes;
        int leaveStart = toMinutes(request.getStartTime());
        int leaveEnd = toMinutes(request.getEndTime());

        return start < leaveEnd && leaveStart < end;
    }

    private static int toMinutes(String time) {
        if (!BarberTimeOff.isValidTime(time)) {
            throw new IllegalStateException("Dữ liệu giờ của lịch không hợp lệ.");
        }

        return Integer.parseInt(time.substring(0, 2)) * 60
                + Integer.parseInt(time.substring(3, 5));
    }

    private static boolean overlaps(
            BarberTimeOff first,
            BarberTimeOff second
    ) {
        if (first.getEndDate().compareTo(
                second.getStartDate()
        ) < 0
                || second.getEndDate().compareTo(
                first.getStartDate()
        ) < 0) {
            return false;
        }

        if (first.isFullDay() || second.isFullDay()) {
            return true;
        }

        return first.getStartTime().compareTo(
                second.getEndTime()
        ) < 0
                && second.getStartTime().compareTo(
                first.getEndTime()
        ) < 0;
    }

    private static void requireFutureStart(
            BarberTimeOff request,
            long currentTimeMillis
    ) {
        Date now = new Date(currentTimeMillis);

        String today = new SimpleDateFormat(
                "yyyy-MM-dd",
                Locale.US
        ).format(now);

        if (request.getStartDate().compareTo(today) < 0) {
            throw new IllegalArgumentException(
                    "Không thể đăng ký nghỉ vào ngày đã qua."
            );
        }

        if (request.isHourly()
                && request.getStartDate().equals(today)) {

            String currentTime = new SimpleDateFormat(
                    "HH:mm",
                    Locale.US
            ).format(now);

            if (request.getStartTime().compareTo(
                    currentTime
            ) <= 0) {
                throw new IllegalArgumentException(
                        "Giờ bắt đầu nghỉ phải sau thời điểm hiện tại."
                );
            }
        }
    }

    private static boolean containsRequestId(
            List<BarberTimeOff> requests,
            String requestId
    ) {
        for (BarberTimeOff request : requests) {
            if (requestId.equals(request.getRequestId())) {
                return true;
            }
        }

        return false;
    }

    private static List<BarberTimeOff> readAllRequests(
            SharedPreferences preferences
    ) {
        return parseRequests(readRequestsArray(preferences));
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
                    "Dữ liệu yêu cầu nghỉ không hợp lệ."
            );
        }

        try {
            return new JSONArray(json);
        } catch (JSONException e) {
            throw new IllegalStateException(
                    "Không thể đọc danh sách yêu cầu nghỉ.",
                    e
            );
        }
    }

    private static List<BarberTimeOff> parseRequests(
            JSONArray items
    ) {
        List<BarberTimeOff> result = new ArrayList<>();

        try {
            for (int i = 0; i < items.length(); i++) {
                JSONObject item = items.getJSONObject(i);

                result.add(new BarberTimeOff(
                        item.getString("requestId"),
                        item.getString("barberId"),
                        item.getString("type"),
                        item.getString("startDate"),
                        item.getString("endDate"),
                        item.optString("startTime", ""),
                        item.optString("endTime", ""),
                        item.getString("reason"),
                        item.optString("note", ""),
                        item.getString("status"),
                        item.getLong("createdAtMillis")
                ));
            }
        } catch (JSONException | IllegalArgumentException e) {
            throw new IllegalStateException(
                    "Dữ liệu yêu cầu nghỉ đã lưu không hợp lệ.",
                    e
            );
        }

        return result;
    }

    private static JSONObject toJson(BarberTimeOff request)
            throws JSONException {

        JSONObject item = new JSONObject();

        item.put("requestId", request.getRequestId());
        item.put("barberId", request.getBarberId());
        item.put("type", request.getType());
        item.put("startDate", request.getStartDate());
        item.put("endDate", request.getEndDate());
        item.put("startTime", request.getStartTime());
        item.put("endTime", request.getEndTime());
        item.put("reason", request.getReason());
        item.put("note", request.getNote());
        item.put("status", request.getStatus());
        item.put("createdAtMillis", request.getCreatedAtMillis());

        return item;
    }

    private static void saveRequests(
            SharedPreferences preferences,
            JSONArray requests
    ) {
        boolean saved = preferences.edit()
                .putString(KEY_REQUESTS, requests.toString())
                .commit();

        if (!saved) {
            throw new IllegalStateException(
                    "Không thể lưu yêu cầu nghỉ. Vui lòng thử lại."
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

        return context.getApplicationContext();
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
        String adminId = normalize(sessionManager.getUserId());

        if (!sessionManager.isAdmin() || adminId == null) {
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
                || !expectedAdminId.equals(normalize(sessionManager.getUserId()))) {
            throw new SecurityException(
                    "Phiên đăng nhập Admin đã thay đổi."
            );
        }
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
