
package com.example.barber_shop.data.repository;

import android.content.Context;
import android.content.SharedPreferences;

import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.model.Barber;
import com.example.barber_shop.data.model.BarberServiceAssignment;
import com.example.barber_shop.data.model.SalonService;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class BarberServiceAssignmentRepository {

    private static final String PREF_NAME =
            "barber_update_service_assignments";

    private static final String KEY_ASSIGNMENTS =
            "barber_service_assignments_json";

    private static final Object LOCK = new Object();

    private BarberServiceAssignmentRepository() {
    }

    public static final class AssignmentResult {

        private final boolean success;
        private final String message;
        private final BarberServiceAssignment assignment;

        private AssignmentResult(
                boolean success,
                String message,
                BarberServiceAssignment assignment
        ) {
            this.success = success;
            this.message = message;
            this.assignment = assignment;
        }

        public boolean isSuccess() {
            return success;
        }

        public String getMessage() {
            return message;
        }

        public BarberServiceAssignment getAssignment() {
            return assignment;
        }

        private static AssignmentResult success(
                String message,
                BarberServiceAssignment assignment
        ) {
            return new AssignmentResult(
                    true,
                    message,
                    assignment
            );
        }

        private static AssignmentResult failure(
                String message
        ) {
            return new AssignmentResult(
                    false,
                    message,
                    null
            );
        }
    }

    public static AssignmentResult assignService(
            Context context,
            String barberId,
            String serviceId
    ) {
        if (context == null) {
            return AssignmentResult.failure(
                    "Không thể truy cập dữ liệu ứng dụng."
            );
        }

        if (!isAuthorizedAdmin(context)) {
            return AssignmentResult.failure(
                    "Chỉ Admin mới có quyền phân công dịch vụ."
            );
        }

        barberId = normalize(barberId);
        serviceId = normalize(serviceId);

        if (barberId == null || serviceId == null) {
            return AssignmentResult.failure(
                    "Mã Barber hoặc mã dịch vụ không hợp lệ."
            );
        }

        Barber barber = BarberRepository.findById(
                barberId
        );

        if (barber == null) {
            return AssignmentResult.failure(
                    "Không tìm thấy Barber cần phân công."
            );
        }

        SalonService service = ServiceRepository.findById(
                serviceId
        );

        if (service == null) {
            return AssignmentResult.failure(
                    "Không tìm thấy dịch vụ cần phân công."
            );
        }

        if (!isServiceAvailableAtBranch(
                serviceId,
                barber.getBranchId()
        )) {
            return AssignmentResult.failure(
                    "Dịch vụ không thuộc danh mục "
                            + "của chi nhánh Barber."
            );
        }

        synchronized (LOCK) {
            try {
                SharedPreferences preferences =
                        getPreferences(context);

                List<BarberServiceAssignment> assignments =
                        readAllAssignments(preferences);

                for (BarberServiceAssignment assignment
                        : assignments) {

                    if (barberId.equals(
                            assignment.getBarberId()
                    ) && serviceId.equals(
                            assignment.getServiceId()
                    )) {
                        return AssignmentResult.failure(
                                "Barber đã được phân công "
                                        + "dịch vụ này."
                        );
                    }
                }

                BarberServiceAssignment newAssignment =
                        new BarberServiceAssignment(
                                barberId,
                                serviceId
                        );

                assignments.add(newAssignment);

                if (!saveAllAssignments(
                        preferences,
                        assignments
                )) {
                    return AssignmentResult.failure(
                            "Không thể lưu phân công dịch vụ."
                    );
                }

                return AssignmentResult.success(
                        "Đã phân công dịch vụ thành công.",
                        newAssignment
                );

            } catch (JSONException
                     | IllegalArgumentException e) {
                return AssignmentResult.failure(
                        "Dữ liệu phân công không hợp lệ "
                                + "hoặc đã bị lỗi."
                );
            }
        }
    }

    public static AssignmentResult removeAssignment(
            Context context,
            String barberId,
            String serviceId
    ) {
        if (context == null) {
            return AssignmentResult.failure(
                    "Không thể truy cập dữ liệu ứng dụng."
            );
        }

        if (!isAuthorizedAdmin(context)) {
            return AssignmentResult.failure(
                    "Chỉ Admin mới có quyền hủy phân công."
            );
        }

        barberId = normalize(barberId);
        serviceId = normalize(serviceId);

        if (barberId == null || serviceId == null) {
            return AssignmentResult.failure(
                    "Mã Barber hoặc mã dịch vụ không hợp lệ."
            );
        }

        synchronized (LOCK) {
            try {
                SharedPreferences preferences =
                        getPreferences(context);

                List<BarberServiceAssignment> assignments =
                        readAllAssignments(preferences);

                for (int i = 0; i < assignments.size(); i++) {
                    BarberServiceAssignment assignment =
                            assignments.get(i);

                    boolean sameBarber = barberId.equals(
                            assignment.getBarberId()
                    );

                    boolean sameService = serviceId.equals(
                            assignment.getServiceId()
                    );

                    if (!sameBarber || !sameService) {
                        continue;
                    }

                    assignments.remove(i);

                    if (!saveAllAssignments(
                            preferences,
                            assignments
                    )) {
                        return AssignmentResult.failure(
                                "Không thể lưu thay đổi phân công."
                        );
                    }

                    return AssignmentResult.success(
                            "Đã hủy phân công dịch vụ.",
                            assignment
                    );
                }

                return AssignmentResult.failure(
                        "Không tìm thấy phân công cần hủy."
                );

            } catch (JSONException
                     | IllegalArgumentException e) {
                return AssignmentResult.failure(
                        "Dữ liệu phân công không hợp lệ "
                                + "hoặc đã bị lỗi."
                );
            }
        }
    }

    public static List<BarberServiceAssignment>
    getAssignmentsForBarber(
            Context context,
            String barberId
    ) {
        validateReadAccess(context, barberId);

        String requestedBarberId = barberId.trim();

        List<BarberServiceAssignment> result =
                new ArrayList<>();

        synchronized (LOCK) {
            try {
                List<BarberServiceAssignment> allAssignments =
                        readAllAssignments(
                                getPreferences(context)
                        );

                for (BarberServiceAssignment assignment
                        : allAssignments) {

                    if (requestedBarberId.equals(
                            assignment.getBarberId()
                    )) {
                        result.add(assignment);
                    }
                }

            } catch (JSONException
                     | IllegalArgumentException e) {
                throw new IllegalStateException(
                        "Không thể đọc dữ liệu phân công dịch vụ.",
                        e
                );
            }
        }

        return result;
    }

    public static List<SalonService> getAssignedServicesForBarber(
            Context context,
            String barberId
    ) {
        validateReadAccess(context, barberId);

        String requestedBarberId = barberId.trim();

        Barber barber = BarberRepository.findById(
                requestedBarberId
        );

        if (barber == null) {
            throw new IllegalStateException(
                    "Không tìm thấy hồ sơ Barber hợp lệ."
            );
        }

        List<BarberServiceAssignment> assignments =
                getAssignmentsForBarber(
                        context,
                        requestedBarberId
                );

        Set<String> assignedServiceIds =
                new HashSet<>();

        for (BarberServiceAssignment assignment
                : assignments) {

            assignedServiceIds.add(
                    assignment.getServiceId()
            );
        }

        List<SalonService> branchServices =
                ServiceRepository.getServicesForBranch(
                        barber.getBranchId()
                );

        List<SalonService> result =
                new ArrayList<>();

        for (SalonService service : branchServices) {
            if (assignedServiceIds.contains(
                    service.getId()
            )) {
                result.add(service);
            }
        }

        return result;
    }

    public static boolean isServiceAssignedToBarber(
            Context context,
            String barberId,
            String serviceId
    ) {
        String requestedServiceId = normalize(
                serviceId
        );

        if (requestedServiceId == null) {
            return false;
        }

        List<SalonService> assignedServices =
                getAssignedServicesForBarber(
                        context,
                        barberId
                );

        for (SalonService service : assignedServices) {
            if (requestedServiceId.equals(
                    service.getId()
            )) {
                return true;
            }
        }

        return false;
    }

    public static int getAssignedServiceCount(
            Context context,
            String barberId
    ) {
        return getAssignedServicesForBarber(
                context,
                barberId
        ).size();
    }

    public static List<String> getAssignedServiceIds(
            Context context,
            String barberId
    ) {
        validateReadAccess(context, barberId);

        String requestedBarberId = barberId.trim();
        List<String> result = new ArrayList<>();
        Set<String> seenIds = new HashSet<>();

        synchronized (LOCK) {
            try {
                List<BarberServiceAssignment> assignments =
                        readAllAssignments(getPreferences(context));

                for (BarberServiceAssignment assignment : assignments) {
                    if (!requestedBarberId.equalsIgnoreCase(
                            assignment.getBarberId()
                    )) {
                        continue;
                    }

                    String serviceId = normalize(assignment.getServiceId());

                    if (serviceId == null) {
                        continue;
                    }

                    String normalizedId = serviceId.toLowerCase(Locale.ROOT);

                    if (seenIds.add(normalizedId)) {
                        result.add(serviceId);
                    }
                }
            } catch (JSONException | IllegalArgumentException exception) {
                throw new IllegalStateException(
                        "Không thể đọc dữ liệu phân công dịch vụ.",
                        exception
                );
            }
        }

        return result;
    }

    public static List<SalonService> getAssignedServices(
            Context context,
            String barberId
    ) {
        List<String> assignedIds = getAssignedServiceIds(context, barberId);
        List<SalonService> managedServices =
                ServiceRepository.getManagedServices(context);
        Map<String, SalonService> servicesById = new HashMap<>();

        for (SalonService service : managedServices) {
            if (service == null) {
                continue;
            }

            String serviceId = normalize(service.getId());

            if (serviceId != null) {
                servicesById.put(
                        serviceId.toLowerCase(Locale.ROOT),
                        service
                );
            }
        }

        List<SalonService> result = new ArrayList<>();

        for (String assignedId : assignedIds) {
            SalonService service = servicesById.get(
                    assignedId.toLowerCase(Locale.ROOT)
            );

            if (service != null) {
                result.add(service);
            }
        }

        return result;
    }

    public static boolean isServiceAssigned(
            Context context,
            String barberId,
            String serviceId
    ) {
        List<String> assignedIds = getAssignedServiceIds(context, barberId);
        String requestedServiceId = normalize(serviceId);

        if (requestedServiceId == null) {
            return false;
        }

        for (String assignedId : assignedIds) {
            if (assignedId.equalsIgnoreCase(requestedServiceId)) {
                return true;
            }
        }

        return false;
    }

    public static boolean saveAssignments(
            Context context,
            String barberId,
            List<String> selectedServiceIds
    ) {
        if (context == null) {
            throw new IllegalArgumentException("Context không hợp lệ.");
        }

        if (!isAuthorizedAdmin(context)) {
            throw new SecurityException(
                    "Chỉ Admin mới có quyền lưu phân công dịch vụ."
            );
        }

        String requestedBarberId = normalize(barberId);

        if (requestedBarberId == null) {
            throw new IllegalArgumentException("Mã Barber không hợp lệ.");
        }

        if (selectedServiceIds == null) {
            throw new IllegalArgumentException(
                    "Danh sách dịch vụ được chọn không hợp lệ."
            );
        }

        Barber barber = BarberRepository.findManagedById(
                context,
                requestedBarberId
        );

        if (barber == null) {
            throw new IllegalArgumentException(
                    "Barber không tồn tại trong dữ liệu quản trị."
            );
        }

        String canonicalBarberId = normalize(barber.getId());

        if (canonicalBarberId == null) {
            throw new IllegalArgumentException("Mã Barber không hợp lệ.");
        }

        List<SalonService> managedServices =
                ServiceRepository.getManagedServices(context);
        Map<String, String> canonicalServiceIds = new HashMap<>();

        for (SalonService service : managedServices) {
            if (service == null) {
                continue;
            }

            String managedId = normalize(service.getId());

            if (managedId != null) {
                canonicalServiceIds.put(
                        managedId.toLowerCase(Locale.ROOT),
                        managedId
                );
            }
        }

        Set<String> selectedCanonicalIds = new LinkedHashSet<>();

        for (String selectedId : selectedServiceIds) {
            String normalizedSelectedId = normalize(selectedId);

            if (normalizedSelectedId == null) {
                throw new IllegalArgumentException(
                        "Danh sách chứa mã dịch vụ không hợp lệ."
                );
            }

            String canonicalId = canonicalServiceIds.get(
                    normalizedSelectedId.toLowerCase(Locale.ROOT)
            );

            if (canonicalId == null) {
                throw new IllegalArgumentException(
                        "Dịch vụ " + normalizedSelectedId
                                + " không tồn tại trong dữ liệu quản trị."
                );
            }

            selectedCanonicalIds.add(canonicalId);
        }

        synchronized (LOCK) {
            try {
                SharedPreferences preferences = getPreferences(context);
                List<BarberServiceAssignment> allAssignments =
                        readAllAssignments(preferences);
                List<BarberServiceAssignment> updatedAssignments =
                        new ArrayList<>();
                Map<String, BarberServiceAssignment> existingAssignments =
                        new HashMap<>();

                for (BarberServiceAssignment assignment : allAssignments) {
                    if (canonicalBarberId.equalsIgnoreCase(
                            assignment.getBarberId()
                    )) {
                        String existingServiceId = normalize(
                                assignment.getServiceId()
                        );

                        if (existingServiceId != null) {
                            String key = existingServiceId.toLowerCase(
                                    Locale.ROOT
                            );
                            if (!existingAssignments.containsKey(key)) {
                                existingAssignments.put(key, assignment);
                            }
                        }
                    } else {
                        updatedAssignments.add(assignment);
                    }
                }

                for (String selectedId : selectedCanonicalIds) {
                    BarberServiceAssignment existing =
                            existingAssignments.get(
                                    selectedId.toLowerCase(Locale.ROOT)
                            );

                    if (existing == null) {
                        updatedAssignments.add(
                                new BarberServiceAssignment(
                                        canonicalBarberId,
                                        selectedId
                                )
                        );
                    } else {
                        updatedAssignments.add(
                                new BarberServiceAssignment(
                                        canonicalBarberId,
                                        selectedId,
                                        existing.getAssignedAtMillis()
                                )
                        );
                    }
                }

                if (!saveAllAssignments(preferences, updatedAssignments)) {
                    throw new IllegalStateException(
                            "Không thể lưu phân công dịch vụ trên thiết bị."
                    );
                }

                return true;
            } catch (JSONException exception) {
                throw new IllegalStateException(
                        "Dữ liệu phân công dịch vụ không hợp lệ.",
                        exception
                );
            }
        }
    }

    public static boolean clearAssignments(
            Context context,
            String barberId
    ) {
        return saveAssignments(context, barberId, new ArrayList<>());
    }

    private static boolean isAuthorizedAdmin(
            Context context
    ) {
        SessionManager sessionManager =
                new SessionManager(context);

        String userId = normalize(
                sessionManager.getUserId()
        );

        return sessionManager.isAdmin()
                && userId != null;
    }

    private static void validateReadAccess(
            Context context,
            String barberId
    ) {
        if (context == null) {
            throw new IllegalArgumentException(
                    "Context không hợp lệ."
            );
        }

        String requestedBarberId = normalize(
                barberId
        );

        if (requestedBarberId == null) {
            throw new IllegalArgumentException(
                    "Mã Barber không hợp lệ."
            );
        }

        SessionManager sessionManager =
                new SessionManager(context);

        String loggedInUserId = normalize(
                sessionManager.getUserId()
        );

        if (loggedInUserId == null) {
            throw new SecurityException(
                    "Phiên đăng nhập không hợp lệ."
            );
        }

        if (sessionManager.isAdmin()) {
            return;
        }

        if (sessionManager.isBarber()
                && requestedBarberId.equals(
                loggedInUserId
        )) {
            return;
        }

        throw new SecurityException(
                "Bạn không có quyền xem "
                        + "phân công của Barber này."
        );
    }

    private static boolean isServiceAvailableAtBranch(
            String serviceId,
            String branchId
    ) {
        if (serviceId == null
                || branchId == null
                || branchId.trim().isEmpty()) {
            return false;
        }

        List<SalonService> branchServices =
                ServiceRepository.getServicesForBranch(
                        branchId
                );

        for (SalonService service : branchServices) {
            if (serviceId.equals(
                    service.getId()
            )) {
                return true;
            }
        }

        return false;
    }

    private static String normalize(
            String value
    ) {
        if (value == null
                || value.trim().isEmpty()) {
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

    private static List<BarberServiceAssignment>
    readAllAssignments(
            SharedPreferences preferences
    ) throws JSONException {

        String jsonText = preferences.getString(
                KEY_ASSIGNMENTS,
                "[]"
        );

        if (jsonText == null) {
            throw new JSONException(
                    "Dữ liệu phân công JSON không hợp lệ."
            );
        }

        JSONArray array = new JSONArray(
                jsonText
        );

        List<BarberServiceAssignment> assignments =
                new ArrayList<>();

        for (int i = 0; i < array.length(); i++) {
            JSONObject item = array.getJSONObject(i);

            BarberServiceAssignment assignment =
                    new BarberServiceAssignment(
                            item.getString("barberId"),
                            item.getString("serviceId"),
                            item.getLong("assignedAtMillis")
                    );

            assignments.add(assignment);
        }

        return assignments;
    }

    private static boolean saveAllAssignments(
            SharedPreferences preferences,
            List<BarberServiceAssignment> assignments
    ) throws JSONException {

        JSONArray array = new JSONArray();

        for (BarberServiceAssignment assignment
                : assignments) {

            JSONObject item = new JSONObject();

            item.put(
                    "barberId",
                    assignment.getBarberId()
            );

            item.put(
                    "serviceId",
                    assignment.getServiceId()
            );

            item.put(
                    "assignedAtMillis",
                    assignment.getAssignedAtMillis()
            );

            array.put(item);
        }

        return preferences.edit()
                .putString(
                        KEY_ASSIGNMENTS,
                        array.toString()
                )
                .commit();
    }
}
