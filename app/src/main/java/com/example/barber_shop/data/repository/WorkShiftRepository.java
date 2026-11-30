
package com.example.barber_shop.data.repository;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.model.Barber;
import com.example.barber_shop.data.model.Branch;
import com.example.barber_shop.data.model.WorkShift;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

public final class WorkShiftRepository {

    private static final String PREF_NAME =
            "barber_update_admin_work_shifts";

    private static final String KEY_SHIFTS =
            "managed_work_shifts_json";

    private static final Object LOCK = new Object();

    private static final Comparator<WorkShift> SHIFT_COMPARATOR =
            (first, second) -> {
                int byDate = first.getWorkDate().compareTo(second.getWorkDate());
                if (byDate != 0) {
                    return byDate;
                }

                int byStart = Integer.compare(
                        first.getStartMinutes(),
                        second.getStartMinutes()
                );
                if (byStart != 0) {
                    return byStart;
                }

                int byBarber = first.getBarberId().compareToIgnoreCase(
                        second.getBarberId()
                );
                if (byBarber != 0) {
                    return byBarber;
                }

                return first.getShiftId().compareToIgnoreCase(second.getShiftId());
            };

    private WorkShiftRepository() {
    }

    public static final class ShiftResult {

        private final boolean success;
        private final String message;

        @Nullable
        private final WorkShift shift;

        private ShiftResult(
                boolean success,
                @NonNull String message,
                @Nullable WorkShift shift
        ) {
            this.success = success;
            this.message = message;
            this.shift = shift;
        }

        public boolean isSuccess() {
            return success;
        }

        @NonNull
        public String getMessage() {
            return message;
        }

        @Nullable
        public WorkShift getShift() {
            return shift;
        }

        private static ShiftResult success(
                @NonNull String message,
                @NonNull WorkShift shift
        ) {
            return new ShiftResult(true, message, shift);
        }

        private static ShiftResult failure(@NonNull String message) {
            return new ShiftResult(false, message, null);
        }
    }

    @NonNull
    public static ShiftResult addManagedShift(
            @Nullable Context context,
            @Nullable String barberId,
            @Nullable String branchId,
            @Nullable String workDate,
            @Nullable String startTime,
            @Nullable String endTime
    ) {
        if (context == null) {
            return ShiftResult.failure("Không thể truy cập dữ liệu ứng dụng.");
        }

        if (!isAuthorizedAdmin(context)) {
            return ShiftResult.failure("Chỉ Admin mới có quyền tạo ca làm việc.");
        }

        try {
            String validBarberId = requireText(barberId, "Mã Barber");
            String validBranchId = requireText(branchId, "Mã chi nhánh");

            validateBarberAndBranch(context, validBarberId, validBranchId);

            synchronized (LOCK) {
                SharedPreferences preferences = getPreferences(context);
                List<WorkShift> shifts = readAllShifts(preferences);
                String shiftId = createUniqueShiftId(shifts);

                WorkShift newShift = new WorkShift(
                        shiftId,
                        validBarberId,
                        validBranchId,
                        workDate,
                        startTime,
                        endTime
                );

                ensureNoOverlap(shifts, newShift);
                shifts.add(newShift);

                if (!saveAllShifts(preferences, shifts)) {
                    return ShiftResult.failure("Không thể lưu ca làm việc trên thiết bị.");
                }

                return ShiftResult.success("Đã tạo ca làm việc thành công.", newShift);
            }
        } catch (JSONException exception) {
            return ShiftResult.failure("Dữ liệu lịch làm việc bị lỗi định dạng.");
        } catch (IllegalArgumentException | IllegalStateException exception) {
            return ShiftResult.failure(getErrorMessage(exception));
        }
    }

    @NonNull
    public static ShiftResult updateManagedShift(
            @Nullable Context context,
            @Nullable String shiftId,
            @Nullable String branchId,
            @Nullable String workDate,
            @Nullable String startTime,
            @Nullable String endTime
    ) {
        if (context == null) {
            return ShiftResult.failure("Không thể truy cập dữ liệu ứng dụng.");
        }

        if (!isAuthorizedAdmin(context)) {
            return ShiftResult.failure("Chỉ Admin mới có quyền chỉnh sửa ca làm việc.");
        }

        try {
            String validShiftId = requireText(shiftId, "Mã ca làm");
            String validBranchId = requireText(branchId, "Mã chi nhánh");

            synchronized (LOCK) {
                SharedPreferences preferences = getPreferences(context);
                List<WorkShift> shifts = readAllShifts(preferences);
                int index = findShiftIndex(shifts, validShiftId);

                if (index < 0) {
                    return ShiftResult.failure("Không tìm thấy ca làm việc cần chỉnh sửa.");
                }

                WorkShift existing = shifts.get(index);

                if (existing.isCancelled()) {
                    return ShiftResult.failure("Không thể chỉnh sửa ca làm đã hủy.");
                }

                validateBarberAndBranch(
                        context,
                        existing.getBarberId(),
                        validBranchId
                );

                WorkShift updated = existing.withSchedule(
                        validBranchId,
                        workDate,
                        startTime,
                        endTime
                );

                ensureNoOverlap(shifts, updated);
                shifts.set(index, updated);

                if (!saveAllShifts(preferences, shifts)) {
                    return ShiftResult.failure("Không thể lưu thay đổi ca làm việc.");
                }

                return ShiftResult.success("Đã cập nhật ca làm việc.", updated);
            }
        } catch (JSONException exception) {
            return ShiftResult.failure("Dữ liệu lịch làm việc bị lỗi định dạng.");
        } catch (IllegalArgumentException | IllegalStateException exception) {
            return ShiftResult.failure(getErrorMessage(exception));
        }
    }

    @NonNull
    public static ShiftResult cancelManagedShift(
            @Nullable Context context,
            @Nullable String shiftId
    ) {
        if (context == null) {
            return ShiftResult.failure("Không thể truy cập dữ liệu ứng dụng.");
        }

        if (!isAuthorizedAdmin(context)) {
            return ShiftResult.failure("Chỉ Admin mới có quyền hủy ca làm việc.");
        }

        try {
            String validShiftId = requireText(shiftId, "Mã ca làm");

            synchronized (LOCK) {
                SharedPreferences preferences = getPreferences(context);
                List<WorkShift> shifts = readAllShifts(preferences);
                int index = findShiftIndex(shifts, validShiftId);

                if (index < 0) {
                    return ShiftResult.failure("Không tìm thấy ca làm việc cần hủy.");
                }

                WorkShift existing = shifts.get(index);

                if (existing.isCancelled()) {
                    return ShiftResult.success("Ca làm đã được hủy trước đó.", existing);
                }

                WorkShift cancelled = existing.withStatus(
                        WorkShift.STATUS_CANCELLED
                );
                shifts.set(index, cancelled);

                if (!saveAllShifts(preferences, shifts)) {
                    return ShiftResult.failure("Không thể lưu trạng thái hủy ca.");
                }

                return ShiftResult.success("Đã hủy ca làm việc.", cancelled);
            }
        } catch (JSONException exception) {
            return ShiftResult.failure("Dữ liệu lịch làm việc bị lỗi định dạng.");
        } catch (IllegalArgumentException | IllegalStateException exception) {
            return ShiftResult.failure(getErrorMessage(exception));
        }
    }

    @NonNull
    public static List<WorkShift> getManagedShifts(@NonNull Context context) {
        requireAdmin(context);

        synchronized (LOCK) {
            try {
                List<WorkShift> shifts = readAllShifts(getPreferences(context));
                Collections.sort(shifts, SHIFT_COMPARATOR);
                return shifts;
            } catch (JSONException | IllegalArgumentException exception) {
                throw new IllegalStateException(
                        "Không thể đọc dữ liệu lịch làm việc.",
                        exception
                );
            }
        }
    }

    @NonNull
    public static List<WorkShift> getManagedShiftsForWeek(
            @NonNull Context context,
            @NonNull String weekStart,
            @NonNull String weekEnd
    ) {
        requireAdmin(context);

        if (!WorkShift.isValidDate(weekStart)
                || !WorkShift.isValidDate(weekEnd)
                || weekStart.compareTo(weekEnd) > 0) {
            throw new IllegalArgumentException("Khoảng ngày xem lịch không hợp lệ.");
        }

        List<WorkShift> result = new ArrayList<>();

        for (WorkShift shift : getManagedShifts(context)) {
            if (shift.getWorkDate().compareTo(weekStart) >= 0
                    && shift.getWorkDate().compareTo(weekEnd) <= 0) {
                result.add(shift);
            }
        }

        return result;
    }

    @NonNull
    public static List<WorkShift> getManagedShiftsForBarberOnDate(
            @NonNull Context context,
            @NonNull String barberId,
            @NonNull String workDate
    ) {
        requireAdmin(context);
        String validBarberId = requireText(barberId, "Mã Barber");

        if (!WorkShift.isValidDate(workDate)) {
            throw new IllegalArgumentException("Ngày làm việc không hợp lệ.");
        }

        List<WorkShift> result = new ArrayList<>();

        for (WorkShift shift : getManagedShifts(context)) {
            if (validBarberId.equalsIgnoreCase(shift.getBarberId())
                    && workDate.equals(shift.getWorkDate())) {
                result.add(shift);
            }
        }

        return result;
    }

    @Nullable
    public static WorkShift findManagedById(
            @NonNull Context context,
            @Nullable String shiftId
    ) {
        requireAdmin(context);
        String validShiftId = normalize(shiftId);

        if (validShiftId == null) {
            return null;
        }

        synchronized (LOCK) {
            try {
                List<WorkShift> shifts = readAllShifts(getPreferences(context));
                int index = findShiftIndex(shifts, validShiftId);
                return index >= 0 ? shifts.get(index) : null;
            } catch (JSONException | IllegalArgumentException exception) {
                throw new IllegalStateException(
                        "Không thể đọc thông tin ca làm việc.",
                        exception
                );
            }
        }
    }

    private static void validateBarberAndBranch(
            @NonNull Context context,
            @NonNull String barberId,
            @NonNull String branchId
    ) {
        Barber barber = BarberRepository.findManagedById(context, barberId);

        if (barber == null) {
            throw new IllegalArgumentException(
                    "Barber không tồn tại trong dữ liệu quản trị."
            );
        }

        if (!barber.isActive()) {
            throw new IllegalArgumentException(
                    "Chỉ có thể phân ca cho Barber đang hoạt động."
            );
        }

        Branch matchedBranch = null;

        for (Branch branch : BranchRepository.getManagedBranches(context)) {
            if (branch != null
                    && branch.getId() != null
                    && branchId.equalsIgnoreCase(branch.getId().trim())) {
                matchedBranch = branch;
                break;
            }
        }

        if (matchedBranch == null) {
            throw new IllegalArgumentException(
                    "Chi nhánh không tồn tại trong dữ liệu quản trị."
            );
        }

        if (!matchedBranch.isActive()) {
            throw new IllegalArgumentException(
                    "Chỉ có thể phân ca tại chi nhánh đang hoạt động."
            );
        }

        String barberBranchId = normalize(barber.getBranchId());

        if (barberBranchId == null
                || !barberBranchId.equalsIgnoreCase(branchId)) {
            throw new IllegalArgumentException(
                    "Chi nhánh ca làm không khớp chi nhánh của Barber."
            );
        }
    }

    private static void ensureNoOverlap(
            @NonNull List<WorkShift> existingShifts,
            @NonNull WorkShift candidate
    ) {
        if (!candidate.isScheduled()) {
            return;
        }

        for (WorkShift existing : existingShifts) {
            if (existing.getShiftId().equalsIgnoreCase(candidate.getShiftId())
                    || existing.isCancelled()) {
                continue;
            }

            if (candidate.overlaps(existing)) {
                throw new IllegalArgumentException(
                        "Ca làm bị trùng giờ với một ca đã phân cho Barber này."
                );
            }
        }
    }

    @NonNull
    private static String createUniqueShiftId(@NonNull List<WorkShift> shifts) {
        String shiftId;
        do {
            shiftId = UUID.randomUUID().toString();
        } while (findShiftIndex(shifts, shiftId) >= 0);
        return shiftId;
    }

    private static int findShiftIndex(
            @NonNull List<WorkShift> shifts,
            @NonNull String shiftId
    ) {
        for (int index = 0; index < shifts.size(); index++) {
            if (shiftId.equalsIgnoreCase(shifts.get(index).getShiftId())) {
                return index;
            }
        }
        return -1;
    }

    private static boolean isAuthorizedAdmin(@NonNull Context context) {
        SessionManager session = new SessionManager(context);
        return session.isAdmin() && normalize(session.getUserId()) != null;
    }

    private static void requireAdmin(@NonNull Context context) {
        if (context == null) {
            throw new IllegalArgumentException("Context không hợp lệ.");
        }

        if (!isAuthorizedAdmin(context)) {
            throw new SecurityException(
                    "Chỉ Admin mới có quyền xem lịch làm việc quản trị."
            );
        }
    }

    @NonNull
    private static String requireText(
            @Nullable String value,
            @NonNull String fieldName
    ) {
        String normalized = normalize(value);

        if (normalized == null) {
            throw new IllegalArgumentException(
                    fieldName + " không được để trống."
            );
        }

        return normalized;
    }

    @Nullable
    private static String normalize(@Nullable String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }

    @NonNull
    private static String getErrorMessage(@NonNull RuntimeException exception) {
        String message = exception.getMessage();
        return message == null || message.trim().isEmpty()
                ? "Không thể xử lý ca làm việc."
                : message;
    }

    @NonNull
    private static SharedPreferences getPreferences(@NonNull Context context) {
        return context.getApplicationContext().getSharedPreferences(
                PREF_NAME,
                Context.MODE_PRIVATE
        );
    }

    @NonNull
    private static List<WorkShift> readAllShifts(
            @NonNull SharedPreferences preferences
    ) throws JSONException {
        String jsonText = preferences.getString(KEY_SHIFTS, "[]");

        if (jsonText == null || jsonText.trim().isEmpty()) {
            throw new JSONException("Dữ liệu ca làm việc không hợp lệ.");
        }

        JSONArray array = new JSONArray(jsonText);
        List<WorkShift> shifts = new ArrayList<>();

        for (int index = 0; index < array.length(); index++) {
            JSONObject item = array.getJSONObject(index);
            WorkShift shift = new WorkShift(
                    item.getString("shiftId"),
                    item.getString("barberId"),
                    item.getString("branchId"),
                    item.getString("workDate"),
                    item.getString("startTime"),
                    item.getString("endTime"),
                    item.getString("status"),
                    item.getLong("createdAtMillis")
            );
            shifts.add(shift);
        }

        return shifts;
    }

    private static boolean saveAllShifts(
            @NonNull SharedPreferences preferences,
            @NonNull List<WorkShift> shifts
    ) throws JSONException {
        JSONArray array = new JSONArray();

        for (WorkShift shift : shifts) {
            JSONObject item = new JSONObject();
            item.put("shiftId", shift.getShiftId());
            item.put("barberId", shift.getBarberId());
            item.put("branchId", shift.getBranchId());
            item.put("workDate", shift.getWorkDate());
            item.put("startTime", shift.getStartTime());
            item.put("endTime", shift.getEndTime());
            item.put("status", shift.getStatus());
            item.put("createdAtMillis", shift.getCreatedAtMillis());
            array.put(item);
        }

        return preferences.edit()
                .putString(KEY_SHIFTS, array.toString())
                .commit();
    }
}
