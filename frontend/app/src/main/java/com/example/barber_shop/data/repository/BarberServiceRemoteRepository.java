package com.example.barber_shop.data.repository;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.dto.response.BarberResponse;
import com.example.barber_shop.data.remote.dto.response.BranchResponse;
import com.example.barber_shop.data.remote.dto.response.ServiceResponse;
import com.example.barber_shop.data.remote.dto.response.WeeklyScheduleResponse;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

public final class BarberServiceRemoteRepository {

    private static final Pattern UUID_PATTERN =
            Pattern.compile(
                    "^[0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}$"
            );

    private static final long MAX_SERVICE_PRICE =
            1_000_000_000L;

    private static final int MAX_SERVICE_DURATION =
            480;

    private static final String SESSION_CHANGED_MESSAGE =
            "Phiên đăng nhập đã thay đổi hoặc hết hạn. "
                    + "Vui lòng đăng nhập lại.";

    public interface BarberServicesCallback {

        void onSuccess(
                @NonNull BarberServicesData data
        );

        void onError(
                @NonNull String message
        );
    }

    public static final class BarberServicesData {

        private final BarberResponse barber;

        private final BranchResponse branch;

        private final List<ServiceResponse> assignedServices;

        private final List<ServiceResponse> branchServices;

        private final Set<String> assignedServiceIds;

        private final int branchBarberCount;

        private BarberServicesData(
                @NonNull BarberResponse barber,
                @NonNull BranchResponse branch,
                @NonNull List<ServiceResponse> assignedServices,
                @NonNull List<ServiceResponse> branchServices,
                @NonNull Set<String> assignedServiceIds,
                int branchBarberCount
        ) {
            this.barber = barber;

            this.branch = branch;

            this.assignedServices =
                    Collections.unmodifiableList(
                            new ArrayList<>(assignedServices)
                    );

            this.branchServices =
                    Collections.unmodifiableList(
                            new ArrayList<>(branchServices)
                    );

            this.assignedServiceIds =
                    Collections.unmodifiableSet(
                            new HashSet<>(assignedServiceIds)
                    );

            this.branchBarberCount =
                    branchBarberCount;
        }

        @NonNull
        public BarberResponse getBarber() {
            return barber;
        }

        @NonNull
        public BranchResponse getBranch() {
            return branch;
        }

        public String getBarberId() {
            return barber.getId();
        }

        public String getBarberName() {
            return barber.getName();
        }

        public String getBranchId() {
            return branch.getId();
        }

        public String getBranchName() {
            return branch.getName();
        }

        @NonNull
        public List<ServiceResponse> getAssignedServices() {
            return assignedServices;
        }

        @NonNull
        public List<ServiceResponse> getBranchServices() {
            return branchServices;
        }

        @NonNull
        public Set<String> getAssignedServiceIds() {
            return assignedServiceIds;
        }

        public int getAssignedServiceCount() {
            return assignedServices.size();
        }

        public int getBranchServiceCount() {
            return branchServices.size();
        }

        public int getBranchBarberCount() {
            return branchBarberCount;
        }

        public int getUnassignedServiceCount() {
            return branchServices.size()
                    - assignedServices.size();
        }

        public boolean hasAssignedServices() {
            return !assignedServices.isEmpty();
        }

        public boolean hasBranchServices() {
            return !branchServices.isEmpty();
        }

        public boolean isAssignedService(
                @Nullable String serviceId
        ) {
            return isValidUuid(serviceId)
                    && assignedServiceIds.contains(
                    normalizeId(serviceId)
            );
        }

        @Nullable
        public ServiceResponse findServiceById(
                @Nullable String serviceId
        ) {
            if (!isValidUuid(serviceId)) {
                return null;
            }

            for (ServiceResponse service : branchServices) {

                if (serviceId.equalsIgnoreCase(
                        service.getId()
                )) {
                    return service;
                }
            }

            return null;
        }
    }

    private BarberServiceRemoteRepository() {
    }

    public static void getMyServices(
            @NonNull Context context,
            @NonNull BarberServicesCallback callback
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

        LoadTask task =
                new LoadTask(
                        appContext,
                        sessionManager,
                        snapshot,
                        callback
                );

        task.start();
    }

    private static final class LoadTask {

        private final Context context;

        private final SessionManager sessionManager;

        private final SessionManager.SessionSnapshot snapshot;

        private final BarberServicesCallback callback;

        private BarberResponse currentBarber;

        private BranchResponse currentBranch;

        private Set<String> assignedServiceIds;

        private Set<String> branchServiceIds;

        private int branchBarberCount;

        private boolean completed;

        private LoadTask(
                @NonNull Context context,
                @NonNull SessionManager sessionManager,
                @NonNull SessionManager.SessionSnapshot snapshot,
                @NonNull BarberServicesCallback callback
        ) {
            this.context = context;

            this.sessionManager = sessionManager;

            this.snapshot = snapshot;

            this.callback = callback;
        }

        private void start() {

            if (!ensureCurrentSession()) {
                return;
            }

            BarberScheduleRemoteRepository.getMyWeeklySchedule(
                    context,
                    new BarberScheduleRemoteRepository.WeeklyScheduleCallback() {

                        @Override
                        public void onSuccess(
                                @NonNull WeeklyScheduleResponse schedule
                        ) {
                            if (!ensureCurrentSession()) {
                                return;
                            }

                            if (!schedule.isValid()
                                    || !isValidUuid(
                                    schedule.getBarberId()
                            )) {

                                fail(
                                        "Không xác định được hồ sơ Barber."
                                );

                                return;
                            }

                            loadBarberProfile(
                                    schedule.getBarberId()
                            );
                        }

                        @Override
                        public void onError(
                                @NonNull String message
                        ) {
                            fail(
                                    "Không thể xác định hồ sơ Barber.",
                                    message
                            );
                        }
                    }
            );
        }

        private void loadBarberProfile(
                @NonNull String barberId
        ) {
            if (!ensureCurrentSession()) {
                return;
            }

            BarberRepository.getPublicBarberById(
                    barberId,
                    new BarberRepository.PublicBarberCallback() {

                        @Override
                        public void onSuccess(
                                @NonNull BarberResponse barber
                        ) {
                            if (!ensureCurrentSession()) {
                                return;
                            }

                            if (!isValidPublicBarber(barber)
                                    || !barberId.equalsIgnoreCase(
                                    barber.getId()
                            )
                                    || !snapshot.getUserId()
                                    .equalsIgnoreCase(
                                            barber.getUserId()
                                    )) {

                                fail(
                                        "Thông tin hồ sơ Barber không hợp lệ."
                                );

                                return;
                            }

                            Set<String> serviceIds =
                                    collectServiceIds(
                                            barber.getServiceIds()
                                    );

                            if (serviceIds == null) {

                                fail(
                                        "Danh sách dịch vụ được phân công "
                                                + "không hợp lệ."
                                );

                                return;
                            }

                            currentBarber = barber;

                            assignedServiceIds = serviceIds;

                            loadBranch(
                                    barber.getBranchId()
                            );
                        }

                        @Override
                        public void onError(
                                @NonNull String message
                        ) {
                            fail(
                                    "Không thể tải hồ sơ Barber đang hoạt động.",
                                    message
                            );
                        }
                    }
            );
        }

        private void loadBranch(
                @NonNull String branchId
        ) {
            if (!ensureCurrentSession()) {
                return;
            }

            BranchRepository.getPublicBranchById(
                    branchId,
                    new BranchRepository.PublicBranchCallback() {

                        @Override
                        public void onSuccess(
                                @NonNull BranchResponse branch
                        ) {
                            if (!ensureCurrentSession()) {
                                return;
                            }

                            if (!branchId.equalsIgnoreCase(
                                    branch.getId()
                            )
                                    || !branch.isActive()
                                    || isBlank(branch.getName())) {

                                fail(
                                        "Thông tin chi nhánh không hợp lệ "
                                                + "hoặc không còn hoạt động."
                                );

                                return;
                            }

                            currentBranch = branch;

                            loadBranchBarbers(
                                    branch.getId()
                            );
                        }

                        @Override
                        public void onError(
                                @NonNull String message
                        ) {
                            fail(
                                    "Không thể tải thông tin chi nhánh.",
                                    message
                            );
                        }
                    }
            );
        }

        private void loadBranchBarbers(
                @NonNull String branchId
        ) {
            if (!ensureCurrentSession()) {
                return;
            }

            BarberRepository.getPublicBarbersByBranch(
                    branchId,
                    new BarberRepository.PublicBarbersCallback() {

                        @Override
                        public void onSuccess(
                                @NonNull List<BarberResponse> barbers
                        ) {
                            if (!ensureCurrentSession()) {
                                return;
                            }

                            if (barbers == null) {

                                fail(
                                        "Danh sách Barber tại chi nhánh "
                                                + "không hợp lệ."
                                );

                                return;
                            }

                            Set<String> usedBarberIds =
                                    new HashSet<>();

                            Set<String> collectedServiceIds =
                                    new HashSet<>();

                            boolean containsCurrentBarber =
                                    false;

                            for (BarberResponse barber : barbers) {

                                if (!isValidPublicBarber(barber)
                                        || !branchId.equalsIgnoreCase(
                                        barber.getBranchId()
                                )) {

                                    fail(
                                            "Dữ liệu Barber tại chi nhánh "
                                                    + "không hợp lệ."
                                    );

                                    return;
                                }

                                String normalizedBarberId =
                                        normalizeId(
                                                barber.getId()
                                        );

                                if (!usedBarberIds.add(
                                        normalizedBarberId
                                )) {

                                    fail(
                                            "Danh sách Barber tại chi nhánh "
                                                    + "có hồ sơ bị trùng lặp."
                                    );

                                    return;
                                }

                                Set<String> serviceIds =
                                        collectServiceIds(
                                                barber.getServiceIds()
                                        );

                                if (serviceIds == null) {

                                    fail(
                                            "Danh sách dịch vụ tại chi nhánh "
                                                    + "không hợp lệ."
                                    );

                                    return;
                                }

                                if (currentBarber.getId()
                                        .equalsIgnoreCase(
                                                barber.getId()
                                        )) {

                                    containsCurrentBarber = true;

                                    if (!snapshot.getUserId()
                                            .equalsIgnoreCase(
                                                    barber.getUserId()
                                            )
                                            || !assignedServiceIds.equals(
                                            serviceIds
                                    )) {

                                        fail(
                                                "Thông tin phân công dịch vụ "
                                                        + "đã thay đổi trong lúc tải. "
                                                        + "Vui lòng làm mới dữ liệu."
                                        );

                                        return;
                                    }
                                }

                                collectedServiceIds.addAll(
                                        serviceIds
                                );
                            }

                            if (!containsCurrentBarber) {

                                fail(
                                        "Không tìm thấy hồ sơ của bạn "
                                                + "trong danh sách Barber "
                                                + "đang hoạt động tại chi nhánh. "
                                                + "Vui lòng làm mới dữ liệu."
                                );

                                return;
                            }

                            branchBarberCount =
                                    usedBarberIds.size();

                            branchServiceIds =
                                    collectedServiceIds;

                            loadServiceCatalog();
                        }

                        @Override
                        public void onError(
                                @NonNull String message
                        ) {
                            fail(
                                    "Không thể tải danh sách Barber "
                                            + "tại chi nhánh.",
                                    message
                            );
                        }
                    }
            );
        }

        private void loadServiceCatalog() {

            if (!ensureCurrentSession()) {
                return;
            }

            ServiceRepository.getPublicServices(
                    new ServiceRepository.PublicServicesCallback() {

                        @Override
                        public void onSuccess(
                                @NonNull List<ServiceResponse> services
                        ) {
                            if (!ensureCurrentSession()) {
                                return;
                            }

                            buildResult(services);
                        }

                        @Override
                        public void onError(
                                @NonNull String message
                        ) {
                            fail(
                                    "Không thể tải danh mục dịch vụ.",
                                    message
                            );
                        }
                    }
            );
        }

        private void buildResult(
                @NonNull List<ServiceResponse> services
        ) {
            if (!ensureCurrentSession()) {
                return;
            }

            if (services == null
                    || currentBarber == null
                    || currentBranch == null
                    || assignedServiceIds == null
                    || branchServiceIds == null) {

                fail(
                        "Dữ liệu dịch vụ không đầy đủ."
                );

                return;
            }

            Map<String, ServiceResponse> serviceMap =
                    new HashMap<>();

            for (ServiceResponse service : services) {

                if (!isValidService(service)) {

                    fail(
                            "Danh mục dịch vụ từ Backend "
                                    + "có dữ liệu không hợp lệ."
                    );

                    return;
                }

                String serviceId =
                        normalizeId(service.getId());

                if (serviceMap.containsKey(serviceId)) {

                    fail(
                            "Danh mục dịch vụ có ID bị trùng lặp."
                    );

                    return;
                }

                serviceMap.put(
                        serviceId,
                        service
                );
            }

            if (!branchServiceIds.containsAll(
                    assignedServiceIds
            )) {

                fail(
                        "Danh sách dịch vụ được phân công "
                                + "không nhất quán với chi nhánh."
                );

                return;
            }

            if (!serviceMap.keySet().containsAll(
                    branchServiceIds
            )) {

                fail(
                        "Danh mục dịch vụ đã thay đổi trong lúc tải. "
                                + "Vui lòng làm mới dữ liệu."
                );

                return;
            }

            List<ServiceResponse> assignedServices =
                    resolveServices(
                            assignedServiceIds,
                            serviceMap
                    );

            List<ServiceResponse> branchServices =
                    resolveServices(
                            branchServiceIds,
                            serviceMap
                    );

            BarberServicesData result =
                    new BarberServicesData(
                            currentBarber,
                            currentBranch,
                            assignedServices,
                            branchServices,
                            assignedServiceIds,
                            branchBarberCount
                    );

            complete(result);
        }

        private boolean isSessionCurrent() {

            SessionManager.SessionSnapshot current =
                    sessionManager.getSessionSnapshot();

            return getSessionError(current) == null
                    && sessionManager.isCurrentSession(
                    snapshot
            );
        }

        private boolean ensureCurrentSession() {

            if (completed) {
                return false;
            }

            if (!isSessionCurrent()) {

                fail(SESSION_CHANGED_MESSAGE);

                return false;
            }

            return true;
        }

        private void complete(
                @NonNull BarberServicesData data
        ) {
            if (!ensureCurrentSession()) {
                return;
            }

            completed = true;

            callback.onSuccess(data);
        }

        private void fail(
                @NonNull String message
        ) {
            if (completed) {
                return;
            }

            completed = true;

            callback.onError(
                    isSessionCurrent()
                            ? message
                            : SESSION_CHANGED_MESSAGE
            );
        }

        private void fail(
                @NonNull String prefix,
                @Nullable String message
        ) {
            String detail =
                    normalizeOptional(message);

            fail(
                    detail == null
                            ? prefix
                            : prefix + "\n" + detail
            );
        }
    }

    @Nullable
    private static Set<String> collectServiceIds(
            @Nullable List<String> serviceIds
    ) {
        if (serviceIds == null) {
            return null;
        }

        Set<String> result =
                new HashSet<>();

        for (String serviceId : serviceIds) {

            if (!isValidUuid(serviceId)) {
                return null;
            }

            result.add(
                    normalizeId(serviceId)
            );
        }

        return result;
    }

    @NonNull
    private static List<ServiceResponse> resolveServices(
            @NonNull Set<String> serviceIds,
            @NonNull Map<String, ServiceResponse> serviceMap
    ) {
        List<ServiceResponse> result =
                new ArrayList<>();

        for (String serviceId : serviceIds) {

            ServiceResponse service =
                    serviceMap.get(serviceId);

            if (service != null) {

                result.add(service);
            }
        }

        result.sort(
                (first, second) -> {

                    int nameComparison =
                            first.getName().compareToIgnoreCase(
                                    second.getName()
                            );

                    if (nameComparison != 0) {
                        return nameComparison;
                    }

                    return first.getId()
                            .compareToIgnoreCase(
                                    second.getId()
                            );
                }
        );

        return result;
    }

    private static boolean isValidPublicBarber(
            @Nullable BarberResponse barber
    ) {
        return barber != null
                && isValidUuid(barber.getId())
                && isValidUuid(barber.getBranchId())
                && !isBlank(barber.getName())
                && barber.isActive();
    }

    private static boolean isValidService(
            @Nullable ServiceResponse service
    ) {
        return service != null
                && isValidUuid(service.getId())
                && !isBlank(service.getName())
                && service.isActive()
                && service.getPrice() >= 0
                && service.getPrice() <= MAX_SERVICE_PRICE
                && service.getDurationMinutes() >= 1
                && service.getDurationMinutes()
                <= MAX_SERVICE_DURATION;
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

        if (!SessionManager.ROLE_BARBER.equals(
                snapshot.getUserRole()
        )) {

            return "Tài khoản không có quyền "
                    + "truy cập chức năng dịch vụ của Barber.";
        }

        if (!isValidUuid(snapshot.getUserId())) {

            return "Thông tin tài khoản Barber không hợp lệ.";
        }

        return null;
    }

    private static boolean isValidUuid(
            @Nullable String value
    ) {
        return value != null
                && UUID_PATTERN.matcher(value).matches();
    }

    @NonNull
    private static String normalizeId(
            @NonNull String value
    ) {
        return value.toLowerCase(
                Locale.ROOT
        );
    }

    private static boolean isBlank(
            @Nullable String value
    ) {
        return value == null
                || value.trim().isEmpty();
    }

    @Nullable
    private static String normalizeOptional(
            @Nullable String value
    ) {
        return isBlank(value)
                ? null
                : value.trim();
    }
}