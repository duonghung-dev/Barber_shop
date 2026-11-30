
package com.example.barber_shop.data.repository;

import android.content.Context;
import android.content.SharedPreferences;

import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.model.AvailabilitySlot;
import com.example.barber_shop.data.model.Booking;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class AvailabilityRepository {

    private static final String PREF_NAME =
            "barber_update_availability";

    private static final String KEY_SLOTS =
            "availability_slots_json";

    private static final Object LOCK = new Object();

    private static final int MORNING_START = 8 * 60;
    private static final int MORNING_END = 12 * 60;

    private static final int AFTERNOON_START = 13 * 60;
    private static final int AFTERNOON_END = 18 * 60;

    private AvailabilityRepository() {
    }

    public static final class AvailabilityResult {

        private final boolean success;
        private final String message;
        private final AvailabilitySlot slot;

        private AvailabilityResult(
                boolean success,
                String message,
                AvailabilitySlot slot
        ) {
            this.success = success;
            this.message = message;
            this.slot = slot;
        }

        public boolean isSuccess() {
            return success;
        }

        public String getMessage() {
            return message;
        }

        public AvailabilitySlot getSlot() {
            return slot;
        }

        private static AvailabilityResult success(
                String message,
                AvailabilitySlot slot
        ) {
            return new AvailabilityResult(
                    true,
                    message,
                    slot
            );
        }

        private static AvailabilityResult failure(
                String message
        ) {
            return new AvailabilityResult(
                    false,
                    message,
                    null
            );
        }
    }

    public static AvailabilityResult addSlot(
            Context context,
            String barberId,
            String date,
            String startTime,
            String endTime
    ) {
        if (context == null) {
            return AvailabilityResult.failure(
                    "Không thể truy cập dữ liệu ứng dụng."
            );
        }

        barberId = normalize(barberId);
        date = normalize(date);
        startTime = normalize(startTime);
        endTime = normalize(endTime);

        if (!isAuthorizedBarber(context, barberId)) {
            return AvailabilityResult.failure(
                    "Bạn không có quyền quản lý thời gian rảnh này."
            );
        }

        if (BarberRepository.findById(barberId) == null) {
            return AvailabilityResult.failure(
                    "Không tìm thấy hồ sơ Barber hợp lệ."
            );
        }

        if (date == null
                || !AvailabilitySlot.isValidDate(date)
                || startTime == null
                || endTime == null) {
            return AvailabilityResult.failure(
                    "Ngày hoặc giờ không hợp lệ."
            );
        }

        int start = AvailabilitySlot.timeToMinutes(
                startTime
        );

        int end = AvailabilitySlot.timeToMinutes(
                endTime
        );

        if (start < 0
                || end <= start
                || start % 30 != 0
                || end % 30 != 0) {
            return AvailabilityResult.failure(
                    "Khung giờ phải hợp lệ và theo mốc 30 phút."
            );
        }

        if (!isWithinWorkingHours(start, end)) {
            return AvailabilityResult.failure(
                    "Khung giờ phải nằm trong "
                            + "08:00–12:00 hoặc 13:00–18:00."
            );
        }

        if (!isFutureStart(date, startTime)) {
            return AvailabilityResult.failure(
                    "Giờ bắt đầu phải ở trong tương lai."
            );
        }

        synchronized (LOCK) {
            try {
                SharedPreferences preferences =
                        getPreferences(context);

                List<AvailabilitySlot> slots =
                        readAllSlots(preferences);

                AvailabilitySlot newSlot =
                        new AvailabilitySlot(
                                UUID.randomUUID().toString(),
                                barberId,
                                date,
                                startTime,
                                endTime
                        );

                for (AvailabilitySlot existing : slots) {
                    if (newSlot.overlaps(existing)) {
                        return AvailabilityResult.failure(
                                "Khung giờ trùng với thời gian rảnh "
                                        + "đã đăng ký."
                        );
                    }
                }

                if (hasActiveBookingConflict(
                        context,
                        barberId,
                        date,
                        start,
                        end
                )) {
                    return AvailabilityResult.failure(
                            "Khung giờ trùng với lịch hẹn "
                                    + "còn hiệu lực."
                    );
                }

                slots.add(newSlot);

                if (!saveAllSlots(preferences, slots)) {
                    return AvailabilityResult.failure(
                            "Không thể lưu khung giờ. "
                                    + "Vui lòng thử lại."
                    );
                }

                return AvailabilityResult.success(
                        "Đã thêm khung giờ rảnh.",
                        newSlot
                );

            } catch (JSONException
                     | IllegalArgumentException
                     | IllegalStateException e) {
                return AvailabilityResult.failure(
                        "Không thể xử lý dữ liệu thời gian rảnh."
                );
            }
        }
    }

    public static AvailabilityResult deleteSlot(
            Context context,
            String barberId,
            String slotId
    ) {
        if (context == null) {
            return AvailabilityResult.failure(
                    "Không thể truy cập dữ liệu ứng dụng."
            );
        }

        barberId = normalize(barberId);
        slotId = normalize(slotId);

        if (!isAuthorizedBarber(context, barberId)) {
            return AvailabilityResult.failure(
                    "Bạn không có quyền xóa khung giờ này."
            );
        }

        if (slotId == null) {
            return AvailabilityResult.failure(
                    "Mã khung giờ không hợp lệ."
            );
        }

        synchronized (LOCK) {
            try {
                SharedPreferences preferences =
                        getPreferences(context);

                List<AvailabilitySlot> slots =
                        readAllSlots(preferences);

                for (int i = 0; i < slots.size(); i++) {
                    AvailabilitySlot slot = slots.get(i);

                    if (!slotId.equals(slot.getSlotId())) {
                        continue;
                    }

                    if (!barberId.equals(slot.getBarberId())) {
                        return AvailabilityResult.failure(
                                "Bạn không có quyền xóa khung giờ này."
                        );
                    }

                    if (hasActiveBookingConflict(
                            context,
                            barberId,
                            slot.getDate(),
                            slot.getStartMinutes(),
                            slot.getEndMinutes()
                    )) {
                        return AvailabilityResult.failure(
                                "Không thể xóa khung giờ đang có "
                                        + "lịch hẹn còn hiệu lực."
                        );
                    }

                    slots.remove(i);

                    if (!saveAllSlots(preferences, slots)) {
                        return AvailabilityResult.failure(
                                "Không thể xóa khung giờ. "
                                        + "Vui lòng thử lại."
                        );
                    }

                    return AvailabilityResult.success(
                            "Đã xóa khung giờ rảnh.",
                            slot
                    );
                }

                return AvailabilityResult.failure(
                        "Không tìm thấy khung giờ cần xóa."
                );

            } catch (JSONException
                     | IllegalArgumentException
                     | IllegalStateException e) {
                return AvailabilityResult.failure(
                        "Không thể xử lý dữ liệu thời gian rảnh."
                );
            }
        }
    }

    public static List<AvailabilitySlot> getSlotsForBarber(
            Context context,
            String barberId
    ) {
        List<AvailabilitySlot> result = new ArrayList<>();

        barberId = normalize(barberId);

        if (context == null || barberId == null) {
            return result;
        }

        synchronized (LOCK) {
            try {
                List<AvailabilitySlot> allSlots =
                        readAllSlots(getPreferences(context));

                for (AvailabilitySlot slot : allSlots) {
                    if (barberId.equals(slot.getBarberId())) {
                        result.add(slot);
                    }
                }

            } catch (JSONException
                     | IllegalArgumentException e) {
                throw new IllegalStateException(
                        "Không thể đọc dữ liệu thời gian rảnh.",
                        e
                );
            }
        }

        Collections.sort(
                result,
                (a, b) -> {
                    int byDate = a.getDate().compareTo(
                            b.getDate()
                    );

                    if (byDate != 0) {
                        return byDate;
                    }

                    return Integer.compare(
                            a.getStartMinutes(),
                            b.getStartMinutes()
                    );
                }
        );

        return result;
    }

    public static List<AvailabilitySlot> getSlotsForBarberOnDate(
            Context context,
            String barberId,
            String date
    ) {
        List<AvailabilitySlot> result = new ArrayList<>();

        date = normalize(date);

        if (date == null || !AvailabilitySlot.isValidDate(date)) {
            return result;
        }

        List<AvailabilitySlot> barberSlots =
                getSlotsForBarber(context, barberId);

        for (AvailabilitySlot slot : barberSlots) {
            if (date.equals(slot.getDate())) {
                result.add(slot);
            }
        }

        return result;
    }

    public static AvailabilitySlot findById(
            Context context,
            String slotId
    ) {
        slotId = normalize(slotId);

        if (context == null || slotId == null) {
            return null;
        }

        synchronized (LOCK) {
            try {
                List<AvailabilitySlot> slots =
                        readAllSlots(getPreferences(context));

                for (AvailabilitySlot slot : slots) {
                    if (slotId.equals(slot.getSlotId())) {
                        return slot;
                    }
                }

            } catch (JSONException
                     | IllegalArgumentException e) {
                throw new IllegalStateException(
                        "Không thể đọc dữ liệu thời gian rảnh.",
                        e
                );
            }
        }

        return null;
    }

    public static boolean isTimeRangeRegistered(
            Context context,
            String barberId,
            String date,
            String startTime,
            int durationMinutes
    ) {
        int start = AvailabilitySlot.timeToMinutes(
                startTime
        );

        long end = (long) start + durationMinutes;

        if (start < 0
                || durationMinutes <= 0
                || end > 24 * 60) {
            return false;
        }

        List<AvailabilitySlot> slots =
                getSlotsForBarberOnDate(
                        context,
                        barberId,
                        date
                );

        for (AvailabilitySlot slot : slots) {
            if (start >= slot.getStartMinutes()
                    && end <= slot.getEndMinutes()) {
                return true;
            }
        }

        return false;
    }

    private static boolean isAuthorizedBarber(
            Context context,
            String barberId
    ) {
        if (context == null || barberId == null) {
            return false;
        }

        SessionManager session = new SessionManager(
                context
        );

        String loggedInId = normalize(
                session.getUserId()
        );

        return session.isBarber()
                && barberId.equals(loggedInId);
    }

    private static boolean isWithinWorkingHours(
            int start,
            int end
    ) {
        boolean validMorning =
                start >= MORNING_START
                        && end <= MORNING_END;

        boolean validAfternoon =
                start >= AFTERNOON_START
                        && end <= AFTERNOON_END;

        return validMorning || validAfternoon;
    }

    private static boolean isFutureStart(
            String date,
            String startTime
    ) {
        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        "yyyy-MM-dd HH:mm",
                        Locale.US
                );

        formatter.setLenient(false);

        try {
            Date parsed = formatter.parse(
                    date + " " + startTime
            );

            return parsed != null
                    && parsed.getTime() > System.currentTimeMillis();

        } catch (ParseException e) {
            return false;
        }
    }

    private static boolean hasActiveBookingConflict(
            Context context,
            String barberId,
            String date,
            int start,
            int end
    ) {
        List<Booking> bookings =
                BookingRepository.getBookingsForBarberOnDate(
                        context,
                        barberId,
                        date
                );

        for (Booking booking : bookings) {
            if (booking == null || !booking.isActive()) {
                continue;
            }

            int bookingStart =
                    AvailabilitySlot.timeToMinutes(
                            booking.getBookingTime()
                    );

            int duration = booking.getDurationMinutes();

            if (bookingStart < 0 || duration <= 0) {
                throw new IllegalStateException(
                        "Dữ liệu giờ hẹn không hợp lệ."
                );
            }

            int bookingEnd = bookingStart + duration;

            boolean overlapping =
                    start < bookingEnd
                            && bookingStart < end;

            if (overlapping) {
                return true;
            }
        }

        return false;
    }

    private static String normalize(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }

        return value.trim();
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

    private static List<AvailabilitySlot> readAllSlots(
            SharedPreferences preferences
    ) throws JSONException {
        String jsonText = preferences.getString(
                KEY_SLOTS,
                "[]"
        );

        if (jsonText == null) {
            throw new JSONException(
                    "Dữ liệu JSON không hợp lệ."
            );
        }

        JSONArray array = new JSONArray(jsonText);

        List<AvailabilitySlot> slots = new ArrayList<>();

        for (int i = 0; i < array.length(); i++) {
            JSONObject item = array.getJSONObject(i);

            AvailabilitySlot slot = new AvailabilitySlot(
                    item.getString("slotId"),
                    item.getString("barberId"),
                    item.getString("date"),
                    item.getString("startTime"),
                    item.getString("endTime"),
                    item.getLong("createdAtMillis")
            );

            slots.add(slot);
        }

        return slots;
    }

    private static boolean saveAllSlots(
            SharedPreferences preferences,
            List<AvailabilitySlot> slots
    ) throws JSONException {
        JSONArray array = new JSONArray();

        for (AvailabilitySlot slot : slots) {
            JSONObject item = new JSONObject();

            item.put(
                    "slotId",
                    slot.getSlotId()
            );

            item.put(
                    "barberId",
                    slot.getBarberId()
            );

            item.put(
                    "date",
                    slot.getDate()
            );

            item.put(
                    "startTime",
                    slot.getStartTime()
            );

            item.put(
                    "endTime",
                    slot.getEndTime()
            );

            item.put(
                    "createdAtMillis",
                    slot.getCreatedAtMillis()
            );

            array.put(item);
        }

        return preferences.edit()
                .putString(
                        KEY_SLOTS,
                        array.toString()
                )
                .commit();
    }
}
