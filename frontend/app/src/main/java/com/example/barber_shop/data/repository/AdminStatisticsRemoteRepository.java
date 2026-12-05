package com.example.barber_shop.data.repository;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.api.DashboardApi;
import com.example.barber_shop.data.remote.client.RetrofitClient;
import com.example.barber_shop.data.remote.dto.response.AdminStatisticsResponse;
import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.BookingResponse;
import com.example.barber_shop.data.remote.dto.response.BranchResponse;
import com.example.barber_shop.data.remote.dto.response.ServiceResponse;

import org.json.JSONObject;

import java.io.IOException;
import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public final class AdminStatisticsRemoteRepository {

    public static final String PERIOD_TODAY = "TODAY";
    public static final String PERIOD_LAST_7_DAYS = "LAST_7_DAYS";
    public static final String PERIOD_THIS_MONTH = "THIS_MONTH";
    public static final String PERIOD_LAST_MONTH = "LAST_MONTH";
    public static final String PERIOD_THIS_YEAR = "THIS_YEAR";
    public static final String PERIOD_CUSTOM = "CUSTOM";

    public static final String GROUP_BY_DAY =
            AdminStatisticsResponse.GROUP_BY_DAY;

    public static final String GROUP_BY_WEEK =
            AdminStatisticsResponse.GROUP_BY_WEEK;

    public static final String GROUP_BY_MONTH =
            AdminStatisticsResponse.GROUP_BY_MONTH;

    public static final int MAX_DATE_RANGE_DAYS =
            AdminStatisticsResponse.MAX_DATE_RANGE_DAYS;

    private static final long DAY_MS = 86400000L;

    private static final long VIETNAM_OFFSET_MS =
            7L * 60L * 60L * 1000L;

    private static final long MAX_SAFE_AMOUNT =
            9007199254740991L;

    private static final TimeZone VIETNAM_TIME_ZONE =
            TimeZone.getTimeZone("GMT+07:00");

    private static final TimeZone UTC_TIME_ZONE =
            TimeZone.getTimeZone("UTC");

    private static final String SESSION_ERROR =
            "Phiên đăng nhập đã thay đổi hoặc hết hạn. "
                    + "Vui lòng đăng nhập lại.";

    private AdminStatisticsRemoteRepository() {
    }

    public interface ResultCallback<T> {

        void onSuccess(@NonNull T data);

        void onError(@NonNull String message);
    }

    private interface RequestFactory<T> {

        Call<ApiResponse<T>> create(DashboardApi api);
    }

    private interface ResultValidator<T> {

        boolean isValid(T data);
    }

    private static final class RequestSession {

        private final Context context;

        private final SessionManager sessionManager;

        private final SessionManager.SessionSnapshot snapshot;

        private RequestSession(
                @NonNull Context context
        ) {
            this.context =
                    context.getApplicationContext();

            sessionManager =
                    new SessionManager(this.context);

            snapshot =
                    sessionManager.getSessionSnapshot();
        }

        private boolean isCurrent() {

            return snapshot != null
                    && snapshot.isAuthenticated()
                    && SessionManager.ROLE_ADMIN.equals(
                    snapshot.getUserRole()
            )
                    && isValidUuid(snapshot.getUserId())
                    && sessionManager.isAdmin()
                    && sessionManager.hasAuthenticatedSession()
                    && sessionManager.isCurrentSession(snapshot);
        }
    }

    public static final class DateRange {

        private final String from;

        private final String to;

        private DateRange(
                @NonNull String from,
                @NonNull String to
        ) {
            this.from = from;
            this.to = to;
        }

        public String getFrom() {
            return from;
        }

        public String getTo() {
            return to;
        }

        public boolean isValid() {

            return isValidDateRange(from, to);
        }

        public int getTotalDays() {

            Long fromTimestamp =
                    AdminStatisticsResponse.parseDate(from);

            Long toTimestamp =
                    AdminStatisticsResponse.parseDate(to);

            if (fromTimestamp == null
                    || toTimestamp == null
                    || fromTimestamp > toTimestamp) {

                return 0;
            }

            return (int) (
                    (toTimestamp - fromTimestamp)
                            / DAY_MS + 1
            );
        }

        @Nullable
        public String getStartFrom() {

            Long timestamp =
                    AdminStatisticsResponse.parseDate(from);

            if (!isValid() || timestamp == null) {

                return null;
            }

            return formatUtcDateTime(
                    timestamp - VIETNAM_OFFSET_MS
            );
        }

        @Nullable
        public String getStartTo() {

            Long timestamp =
                    AdminStatisticsResponse.parseDate(to);

            if (!isValid() || timestamp == null) {

                return null;
            }

            return formatUtcDateTime(
                    timestamp
                            + DAY_MS
                            - VIETNAM_OFFSET_MS
            );
        }

        public boolean contains(
                @Nullable String dateTime
        ) {
            Long timestamp =
                    parseTimestamp(dateTime);

            Long fromTimestamp =
                    AdminStatisticsResponse.parseDate(from);

            Long toTimestamp =
                    AdminStatisticsResponse.parseDate(to);

            if (!isValid()
                    || timestamp == null
                    || fromTimestamp == null
                    || toTimestamp == null) {

                return false;
            }

            long start =
                    fromTimestamp - VIETNAM_OFFSET_MS;

            long end =
                    toTimestamp
                            + DAY_MS
                            - VIETNAM_OFFSET_MS;

            return timestamp >= start
                    && timestamp < end;
        }
    }

    public static final class ServiceRankingItem {

        private final String serviceId;

        private final String serviceName;

        private final String status;

        private final int completedBookings;

        private final long estimatedRevenue;

        private final double bookingShare;

        private final double revenueShare;

        private ServiceRankingItem(
                @NonNull String serviceId,
                @NonNull String serviceName,
                @Nullable String status,
                int completedBookings,
                long estimatedRevenue,
                double bookingShare,
                double revenueShare
        ) {
            this.serviceId = serviceId;
            this.serviceName = serviceName;
            this.status = status;
            this.completedBookings = completedBookings;
            this.estimatedRevenue = estimatedRevenue;
            this.bookingShare = bookingShare;
            this.revenueShare = revenueShare;
        }

        public String getServiceId() {
            return serviceId;
        }

        public String getServiceName() {
            return serviceName;
        }

        @Nullable
        public String getStatus() {
            return status;
        }

        public int getCompletedBookings() {
            return completedBookings;
        }

        public long getEstimatedRevenue() {
            return estimatedRevenue;
        }

        public double getBookingShare() {
            return bookingShare;
        }

        public double getRevenueShare() {
            return revenueShare;
        }

        public boolean isActive() {

            return "ACTIVE".equals(status);
        }

        public boolean isInactive() {

            return "INACTIVE".equals(status);
        }

        public boolean hasServiceInformation() {

            return isActive() || isInactive();
        }
    }

    public static final class ServiceStatistics {

        private final DateRange dateRange;

        private final String branchId;

        private final int completedBookings;

        private final long estimatedRevenue;

        private final List<ServiceRankingItem> services;

        private final int missingServiceCount;

        private ServiceStatistics(
                @NonNull DateRange dateRange,
                @Nullable String branchId,
                int completedBookings,
                long estimatedRevenue,
                @NonNull List<ServiceRankingItem> services,
                int missingServiceCount
        ) {
            this.dateRange = dateRange;
            this.branchId = branchId;
            this.completedBookings = completedBookings;
            this.estimatedRevenue = estimatedRevenue;

            this.services =
                    Collections.unmodifiableList(
                            new ArrayList<>(services)
                    );

            this.missingServiceCount =
                    missingServiceCount;
        }

        public DateRange getDateRange() {
            return dateRange;
        }

        @Nullable
        public String getBranchId() {
            return branchId;
        }

        public int getCompletedBookings() {
            return completedBookings;
        }

        public long getEstimatedRevenue() {
            return estimatedRevenue;
        }

        public List<ServiceRankingItem> getServices() {
            return services;
        }

        public int getMissingServiceCount() {
            return missingServiceCount;
        }

        public boolean hasMissingServiceInformation() {

            return missingServiceCount > 0;
        }

        public boolean isEmpty() {

            return services.isEmpty();
        }

        public boolean matchesBookingStatistics(
                @Nullable AdminStatisticsResponse.BookingStatistics statistics
        ) {
            return statistics != null
                    && statistics.isValid()
                    && statistics.getPeriod().matches(
                    dateRange.getFrom(),
                    dateRange.getTo(),
                    branchId
            )
                    && completedBookings
                    == statistics.getCompletedBookings()
                    && estimatedRevenue
                    == statistics.getEstimatedRevenue();
        }
    }

    private static final class ServiceAccumulator {

        private final String serviceId;

        private int completedBookings = 0;

        private long estimatedRevenue = 0L;

        private ServiceAccumulator(
                @NonNull String serviceId
        ) {
            this.serviceId = serviceId;
        }

        private void addBooking(
                long finalPrice
        ) {
            completedBookings =
                    Math.addExact(
                            completedBookings,
                            1
                    );

            estimatedRevenue =
                    safeAdd(
                            estimatedRevenue,
                            finalPrice
                    );
        }
    }

    public static void getBookingStatistics(
            @NonNull Context context,
            @NonNull String from,
            @NonNull String to,
            @Nullable String branchId,
            @NonNull String groupBy,
            @NonNull ResultCallback<
                    AdminStatisticsResponse.BookingStatistics
                    > callback
    ) {
        String validationError =
                validateFilters(
                        from,
                        to,
                        branchId,
                        groupBy
                );

        if (validationError != null) {

            callback.onError(validationError);

            return;
        }

        String normalizedBranchId =
                normalizeOptionalId(branchId);

        execute(
                context,
                api -> api.getAdminBookingStatistics(
                        from,
                        to,
                        normalizedBranchId,
                        groupBy
                ),
                data -> data != null
                        && data.isValid()
                        && data.getPeriod().matches(
                        from,
                        to,
                        normalizedBranchId
                )
                        && groupBy.equals(
                        data.getGroupBy()
                ),
                callback
        );
    }

    public static void getBarberStatistics(
            @NonNull Context context,
            @NonNull String from,
            @NonNull String to,
            @Nullable String branchId,
            @NonNull ResultCallback<
                    AdminStatisticsResponse.BarberStatistics
                    > callback
    ) {
        String validationError =
                validateFilters(
                        from,
                        to,
                        branchId
                );

        if (validationError != null) {

            callback.onError(validationError);

            return;
        }

        String normalizedBranchId =
                normalizeOptionalId(branchId);

        execute(
                context,
                api -> api.getAdminBarberStatistics(
                        from,
                        to,
                        normalizedBranchId
                ),
                data -> data != null
                        && data.isValid()
                        && data.getPeriod().matches(
                        from,
                        to,
                        normalizedBranchId
                ),
                callback
        );
    }

    public static void getBranchStatistics(
            @NonNull Context context,
            @NonNull String from,
            @NonNull String to,
            @Nullable String branchId,
            @NonNull ResultCallback<
                    AdminStatisticsResponse.BranchStatistics
                    > callback
    ) {
        String validationError =
                validateFilters(
                        from,
                        to,
                        branchId
                );

        if (validationError != null) {

            callback.onError(validationError);

            return;
        }

        String normalizedBranchId =
                normalizeOptionalId(branchId);

        execute(
                context,
                api -> api.getAdminBranchStatistics(
                        from,
                        to,
                        normalizedBranchId
                ),
                data -> data != null
                        && data.isValid()
                        && data.getPeriod().matches(
                        from,
                        to,
                        normalizedBranchId
                ),
                callback
        );
    }

    public static void getBranches(
            @NonNull Context context,
            @NonNull ResultCallback<List<BranchResponse>> callback
    ) {
        RequestSession session =
                new RequestSession(context);

        if (!session.isCurrent()) {

            callback.onError(SESSION_ERROR);

            return;
        }

        AdminBranchRemoteRepository.getBranches(
                session.context,
                null,
                AdminBranchRemoteRepository.STATUS_ALL,
                new AdminBranchRemoteRepository
                        .ResultCallback<List<BranchResponse>>() {

                    @Override
                    public void onSuccess(
                            @NonNull List<BranchResponse> branches
                    ) {
                        if (!session.isCurrent()) {

                            callback.onError(SESSION_ERROR);

                            return;
                        }

                        if (!isValidBranchList(branches)) {

                            callback.onError(
                                    "Danh sách chi nhánh không hợp lệ."
                            );

                            return;
                        }

                        callback.onSuccess(
                                Collections.unmodifiableList(
                                        new ArrayList<>(branches)
                                )
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        callback.onError(
                                session.isCurrent()
                                        ? message
                                        : SESSION_ERROR
                        );
                    }
                }
        );
    }

    public static void getServiceStatistics(
            @NonNull Context context,
            @NonNull String from,
            @NonNull String to,
            @Nullable String branchId,
            @NonNull ResultCallback<ServiceStatistics> callback
    ) {
        String validationError =
                validateFilters(
                        from,
                        to,
                        branchId
                );

        if (validationError != null) {

            callback.onError(validationError);

            return;
        }

        RequestSession session =
                new RequestSession(context);

        if (!session.isCurrent()) {

            callback.onError(SESSION_ERROR);

            return;
        }

        DateRange dateRange =
                new DateRange(from, to);

        String normalizedBranchId =
                normalizeOptionalId(branchId);

        String startFrom =
                dateRange.getStartFrom();

        String startTo =
                dateRange.getStartTo();

        if (startFrom == null || startTo == null) {

            callback.onError(
                    "Không thể tạo khoảng thời gian thống kê."
            );

            return;
        }

        AdminBookingRemoteRepository.getBookings(
                session.context,
                null,
                null,
                normalizedBranchId,
                null,
                BookingResponse.STATUS_COMPLETED,
                startFrom,
                startTo,
                new AdminBookingRemoteRepository
                        .ResultCallback<List<BookingResponse>>() {

                    @Override
                    public void onSuccess(
                            @NonNull List<BookingResponse> bookings
                    ) {
                        if (!session.isCurrent()) {

                            callback.onError(SESSION_ERROR);

                            return;
                        }

                        if (!isValidCompletedBookingList(
                                bookings,
                                dateRange,
                                normalizedBranchId
                        )) {

                            callback.onError(
                                    "Dữ liệu lịch hẹn hoàn thành "
                                            + "không hợp lệ hoặc "
                                            + "không khớp bộ lọc."
                            );

                            return;
                        }

                        if (bookings.isEmpty()) {

                            callback.onSuccess(
                                    new ServiceStatistics(
                                            dateRange,
                                            normalizedBranchId,
                                            0,
                                            0L,
                                            Collections.emptyList(),
                                            0
                                    )
                            );

                            return;
                        }

                        loadServicesForStatistics(
                                session,
                                dateRange,
                                normalizedBranchId,
                                new ArrayList<>(bookings),
                                callback
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        callback.onError(
                                session.isCurrent()
                                        ? message
                                        : SESSION_ERROR
                        );
                    }
                }
        );
    }

    private static void loadServicesForStatistics(
            @NonNull RequestSession session,
            @NonNull DateRange dateRange,
            @Nullable String branchId,
            @NonNull List<BookingResponse> bookings,
            @NonNull ResultCallback<ServiceStatistics> callback
    ) {
        if (!session.isCurrent()) {

            callback.onError(SESSION_ERROR);

            return;
        }

        AdminServiceRemoteRepository.getAllServices(
                session.context,
                new AdminServiceRemoteRepository
                        .ResultCallback<List<ServiceResponse>>() {

                    @Override
                    public void onSuccess(
                            @NonNull List<ServiceResponse> services
                    ) {
                        if (!session.isCurrent()) {

                            callback.onError(SESSION_ERROR);

                            return;
                        }

                        ServiceStatistics statistics;

                        try {

                            statistics =
                                    calculateServiceStatistics(
                                            dateRange,
                                            branchId,
                                            bookings,
                                            services
                                    );

                        } catch (IllegalArgumentException
                                 | ArithmeticException exception) {

                            callback.onError(
                                    "Không thể tổng hợp "
                                            + "dữ liệu thống kê dịch vụ."
                            );

                            return;
                        }

                        if (!session.isCurrent()) {

                            callback.onError(SESSION_ERROR);

                            return;
                        }

                        callback.onSuccess(statistics);
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!session.isCurrent()) {

                            callback.onError(SESSION_ERROR);

                            return;
                        }

                        callback.onError(
                                "Không thể tải thông tin dịch vụ.\n"
                                        + message
                        );
                    }
                }
        );
    }

    @NonNull
    public static ServiceStatistics calculateServiceStatistics(
            @NonNull DateRange dateRange,
            @Nullable String branchId,
            @NonNull List<BookingResponse> bookings,
            @NonNull List<ServiceResponse> services
    ) {
        if (!dateRange.isValid()
                || (branchId != null
                && !isValidUuid(branchId))
                || !isValidCompletedBookingList(
                bookings,
                dateRange,
                branchId
        )) {

            throw new IllegalArgumentException(
                    "Invalid completed booking statistics"
            );
        }

        Map<String, ServiceResponse> serviceMap =
                new LinkedHashMap<>();

        for (ServiceResponse service : services) {

            if (service == null
                    || !isValidUuid(service.getId())
                    || isBlank(service.getName())
                    || !isValidEntityStatus(
                    service.getStatus()
            )) {

                throw new IllegalArgumentException(
                        "Invalid service data"
                );
            }

            String serviceId =
                    normalizeOptionalId(
                            service.getId()
                    );

            if (serviceMap.put(
                    serviceId,
                    service
            ) != null) {

                throw new IllegalArgumentException(
                        "Duplicate service ID"
                );
            }
        }

        Map<String, ServiceAccumulator> accumulators =
                new LinkedHashMap<>();

        int completedBookings = 0;

        long estimatedRevenue = 0L;

        for (BookingResponse booking : bookings) {

            String serviceId =
                    normalizeOptionalId(
                            booking.getServiceId()
                    );

            ServiceAccumulator accumulator =
                    accumulators.get(serviceId);

            if (accumulator == null) {

                accumulator =
                        new ServiceAccumulator(serviceId);

                accumulators.put(
                        serviceId,
                        accumulator
                );
            }

            long finalPrice =
                    booking.getFinalPrice();

            accumulator.addBooking(finalPrice);

            completedBookings =
                    Math.addExact(
                            completedBookings,
                            1
                    );

            estimatedRevenue =
                    safeAdd(
                            estimatedRevenue,
                            finalPrice
                    );
        }

        List<ServiceRankingItem> rankings =
                new ArrayList<>();

        int missingServiceCount = 0;

        for (ServiceAccumulator accumulator
                : accumulators.values()) {

            ServiceResponse service =
                    serviceMap.get(
                            accumulator.serviceId
                    );

            String serviceName;

            String serviceStatus;

            if (service == null) {

                serviceName =
                        "Dịch vụ "
                                + accumulator.serviceId;

                serviceStatus = null;

                missingServiceCount++;

            } else {

                serviceName =
                        service.getName().trim();

                serviceStatus =
                        service.getStatus();
            }

            double bookingShare =
                    calculatePercentage(
                            accumulator.completedBookings,
                            completedBookings
                    );

            double revenueShare =
                    calculatePercentage(
                            accumulator.estimatedRevenue,
                            estimatedRevenue
                    );

            rankings.add(
                    new ServiceRankingItem(
                            accumulator.serviceId,
                            serviceName,
                            serviceStatus,
                            accumulator.completedBookings,
                            accumulator.estimatedRevenue,
                            bookingShare,
                            revenueShare
                    )
            );
        }

        rankings.sort(
                (first, second) -> {

                    int comparison =
                            Integer.compare(
                                    second.getCompletedBookings(),
                                    first.getCompletedBookings()
                            );

                    if (comparison != 0) {

                        return comparison;
                    }

                    comparison =
                            Long.compare(
                                    second.getEstimatedRevenue(),
                                    first.getEstimatedRevenue()
                            );

                    if (comparison != 0) {

                        return comparison;
                    }

                    return first.getServiceId()
                            .compareTo(
                                    second.getServiceId()
                            );
                }
        );

        return new ServiceStatistics(
                dateRange,
                normalizeOptionalId(branchId),
                completedBookings,
                estimatedRevenue,
                rankings,
                missingServiceCount
        );
    }

    private static <T> void execute(
            @NonNull Context context,
            @NonNull RequestFactory<T> factory,
            @NonNull ResultValidator<T> validator,
            @NonNull ResultCallback<T> callback
    ) {
        RequestSession session =
                new RequestSession(context);

        if (!session.isCurrent()) {

            callback.onError(
                    "Bạn cần đăng nhập bằng tài khoản ADMIN."
            );

            return;
        }

        Call<ApiResponse<T>> call;

        try {

            DashboardApi api =
                    RetrofitClient
                            .getAuthenticatedInstance(
                                    session.context
                            )
                            .create(DashboardApi.class);

            call = factory.create(api);

            call.request();

        } catch (RuntimeException exception) {

            callback.onError(
                    "Không thể khởi tạo yêu cầu thống kê."
            );

            return;
        }

        if (!session.isCurrent()) {

            call.cancel();

            callback.onError(SESSION_ERROR);

            return;
        }

        call.enqueue(
                new Callback<ApiResponse<T>>() {

                    @Override
                    public void onResponse(
                            @NonNull Call<ApiResponse<T>> call,
                            @NonNull Response<ApiResponse<T>> response
                    ) {
                        if (!session.isCurrent()) {

                            closeErrorBody(response);

                            callback.onError(SESSION_ERROR);

                            return;
                        }

                        if (call.isCanceled()) {

                            closeErrorBody(response);

                            callback.onError(
                                    "Yêu cầu thống kê đã bị hủy."
                            );

                            return;
                        }

                        if (!response.isSuccessful()) {

                            callback.onError(
                                    getHttpErrorMessage(response)
                            );

                            return;
                        }

                        ApiResponse<T> body =
                                response.body();

                        if (body == null) {

                            callback.onError(
                                    "Backend không trả về dữ liệu."
                            );

                            return;
                        }

                        if (!body.isSuccess()) {

                            callback.onError(
                                    displayMessage(
                                            body.getMessage(),
                                            "Không thể tải dữ liệu thống kê."
                                    )
                            );

                            return;
                        }

                        T data = body.getData();

                        boolean valid;

                        try {

                            valid =
                                    data != null
                                            && validator.isValid(data);

                        } catch (RuntimeException exception) {

                            valid = false;
                        }

                        if (!valid) {

                            callback.onError(
                                    "Dữ liệu thống kê không hợp lệ "
                                            + "hoặc không khớp bộ lọc."
                            );

                            return;
                        }

                        if (!session.isCurrent()) {

                            callback.onError(SESSION_ERROR);

                            return;
                        }

                        callback.onSuccess(data);
                    }

                    @Override
                    public void onFailure(
                            @NonNull Call<ApiResponse<T>> call,
                            @NonNull Throwable throwable
                    ) {
                        if (!session.isCurrent()) {

                            callback.onError(SESSION_ERROR);

                            return;
                        }

                        if (call.isCanceled()) {

                            callback.onError(
                                    "Yêu cầu thống kê đã bị hủy."
                            );

                            return;
                        }

                        callback.onError(
                                getFailureMessage(throwable)
                        );
                    }
                }
        );
    }

    @Nullable
    public static DateRange buildDateRange(
            @Nullable String period
    ) {
        if (period == null) {

            return null;
        }

        Calendar today =
                Calendar.getInstance(
                        VIETNAM_TIME_ZONE
                );

        Calendar from =
                (Calendar) today.clone();

        Calendar to =
                (Calendar) today.clone();

        switch (period) {

            case PERIOD_TODAY:

                break;

            case PERIOD_LAST_7_DAYS:

                from.add(
                        Calendar.DAY_OF_MONTH,
                        -6
                );

                break;

            case PERIOD_THIS_MONTH:

                from.set(
                        Calendar.DAY_OF_MONTH,
                        1
                );

                to.set(
                        Calendar.DAY_OF_MONTH,
                        to.getActualMaximum(
                                Calendar.DAY_OF_MONTH
                        )
                );

                break;

            case PERIOD_LAST_MONTH:

                from.set(
                        Calendar.DAY_OF_MONTH,
                        1
                );

                from.add(
                        Calendar.MONTH,
                        -1
                );

                to = (Calendar) from.clone();

                to.set(
                        Calendar.DAY_OF_MONTH,
                        to.getActualMaximum(
                                Calendar.DAY_OF_MONTH
                        )
                );

                break;

            case PERIOD_THIS_YEAR:

                from.set(
                        Calendar.MONTH,
                        Calendar.JANUARY
                );

                from.set(
                        Calendar.DAY_OF_MONTH,
                        1
                );

                to.set(
                        Calendar.DAY_OF_MONTH,
                        1
                );

                to.set(
                        Calendar.MONTH,
                        Calendar.DECEMBER
                );

                to.set(
                        Calendar.DAY_OF_MONTH,
                        31
                );

                break;

            case PERIOD_CUSTOM:

            default:

                return null;
        }

        return buildDateRange(
                formatVietnamDate(from.getTime()),
                formatVietnamDate(to.getTime())
        );
    }

    @Nullable
    public static DateRange buildDateRange(
            @Nullable String from,
            @Nullable String to
    ) {
        if (from == null
                || to == null
                || !isValidDateRange(from, to)) {

            return null;
        }

        return new DateRange(from, to);
    }

    @Nullable
    public static String validateFilters(
            @Nullable String from,
            @Nullable String to,
            @Nullable String branchId
    ) {
        if (from == null || to == null) {

            return "Vui lòng chọn đầy đủ "
                    + "ngày bắt đầu và ngày kết thúc.";
        }

        Long fromTimestamp =
                AdminStatisticsResponse.parseDate(from);

        Long toTimestamp =
                AdminStatisticsResponse.parseDate(to);

        if (fromTimestamp == null
                || toTimestamp == null) {

            return "Ngày thống kê không hợp lệ. "
                    + "Định dạng yêu cầu là YYYY-MM-DD.";
        }

        if (fromTimestamp > toTimestamp) {

            return "Ngày bắt đầu không được lớn hơn "
                    + "ngày kết thúc.";
        }

        long totalDays =
                (toTimestamp - fromTimestamp)
                        / DAY_MS + 1;

        if (totalDays > MAX_DATE_RANGE_DAYS) {

            return "Khoảng thời gian thống kê "
                    + "không được vượt quá "
                    + MAX_DATE_RANGE_DAYS
                    + " ngày.";
        }

        if (branchId != null
                && !isValidUuid(branchId)) {

            return "Chi nhánh được chọn không hợp lệ.";
        }

        return null;
    }

    @Nullable
    public static String validateFilters(
            @Nullable String from,
            @Nullable String to,
            @Nullable String branchId,
            @Nullable String groupBy
    ) {
        String error =
                validateFilters(
                        from,
                        to,
                        branchId
                );

        if (error != null) {

            return error;
        }

        if (!isValidGroupBy(groupBy)) {

            return "Kiểu nhóm thống kê không hợp lệ.";
        }

        return null;
    }

    public static boolean isValidDateRange(
            @Nullable String from,
            @Nullable String to
    ) {
        return AdminStatisticsResponse
                .isValidDateRange(from, to);
    }

    public static boolean isValidGroupBy(
            @Nullable String groupBy
    ) {
        return AdminStatisticsResponse
                .isValidGroupBy(groupBy);
    }

    public static boolean isValidUuid(
            @Nullable String value
    ) {
        return AdminStatisticsResponse
                .isValidUuid(value);
    }

    private static boolean isValidBranchList(
            @Nullable List<BranchResponse> branches
    ) {
        if (branches == null) {

            return false;
        }

        Set<String> ids =
                new HashSet<>();

        for (BranchResponse branch : branches) {

            if (branch == null
                    || !isValidUuid(branch.getId())
                    || isBlank(branch.getName())
                    || !isValidEntityStatus(
                    branch.getStatus()
            )
                    || !ids.add(
                    normalizeOptionalId(
                            branch.getId()
                    )
            )) {

                return false;
            }
        }

        return true;
    }

    private static boolean isValidCompletedBookingList(
            @Nullable List<BookingResponse> bookings,
            @NonNull DateRange dateRange,
            @Nullable String branchId
    ) {
        if (bookings == null
                || !dateRange.isValid()) {

            return false;
        }

        Set<String> ids =
                new HashSet<>();

        for (BookingResponse booking : bookings) {

            if (booking == null
                    || !isValidUuid(booking.getId())
                    || !isValidUuid(booking.getServiceId())
                    || !isValidUuid(booking.getBranchId())
                    || !BookingResponse.STATUS_COMPLETED.equals(
                    booking.getStatus()
            )
                    || booking.getFinalPrice() < 0
                    || booking.getFinalPrice() > MAX_SAFE_AMOUNT
                    || !dateRange.contains(
                    booking.getStartAt()
            )
                    || !ids.add(
                    normalizeOptionalId(
                            booking.getId()
                    )
            )) {

                return false;
            }

            if (branchId != null
                    && !branchId.equalsIgnoreCase(
                    booking.getBranchId()
            )) {

                return false;
            }
        }

        return true;
    }

    private static boolean isValidEntityStatus(
            @Nullable String status
    ) {
        return "ACTIVE".equals(status)
                || "INACTIVE".equals(status);
    }

    public static double calculatePercentage(
            long part,
            long total
    ) {
        if (total <= 0
                || part < 0
                || part > total) {

            return 0.0;
        }

        return Math.round(
                (part / (double) total)
                        * 10000.0
        ) / 100.0;
    }

    private static long safeAdd(
            long first,
            long second
    ) {
        if (first < 0
                || second < 0
                || first > MAX_SAFE_AMOUNT
                || second > MAX_SAFE_AMOUNT
                || MAX_SAFE_AMOUNT - first < second) {

            throw new ArithmeticException(
                    "Statistics amount exceeds supported range"
            );
        }

        return first + second;
    }

    @NonNull
    private static String formatVietnamDate(
            @NonNull Date date
    ) {
        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        "yyyy-MM-dd",
                        Locale.US
                );

        formatter.setTimeZone(
                VIETNAM_TIME_ZONE
        );

        return formatter.format(date);
    }

    @NonNull
    private static String formatUtcDateTime(
            long timestamp
    ) {
        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
                        Locale.US
                );

        formatter.setTimeZone(
                UTC_TIME_ZONE
        );

        return formatter.format(
                new Date(timestamp)
        );
    }

    @Nullable
    public static Long parseTimestamp(
            @Nullable String value
    ) {
        if (value == null
                || !value.matches(
                "[0-9]{4}-[0-9]{2}-[0-9]{2}T"
                        + "[0-9]{2}:[0-9]{2}:[0-9]{2}"
                        + "\\.[0-9]{3}Z"
        )) {

            return null;
        }

        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
                        Locale.US
                );

        formatter.setLenient(false);

        formatter.setTimeZone(
                UTC_TIME_ZONE
        );

        ParsePosition position =
                new ParsePosition(0);

        Date date =
                formatter.parse(
                        value,
                        position
                );

        if (date == null
                || position.getIndex() != value.length()
                || !formatter.format(date).equals(value)) {

            return null;
        }

        return date.getTime();
    }

    @NonNull
    private static String getHttpErrorMessage(
            @NonNull Response<?> response
    ) {
        int statusCode =
                response.code();

        String backendMessage =
                readBackendErrorMessage(response);

        switch (statusCode) {

            case 400:

                return displayMessage(
                        backendMessage,
                        "Bộ lọc thống kê không hợp lệ."
                );

            case 401:

                return "Phiên đăng nhập không còn hợp lệ. "
                        + "Vui lòng đăng nhập lại.";

            case 403:

                return "Tài khoản không có quyền "
                        + "xem thống kê hệ thống.";

            case 404:

                return "Không tìm thấy dữ liệu "
                        + "hoặc chức năng thống kê.";

            case 429:

                return "Bạn đã gửi quá nhiều yêu cầu. "
                        + "Vui lòng thử lại sau.";

            default:

                if (statusCode >= 500) {

                    return "Máy chủ đang gặp sự cố "
                            + "(HTTP "
                            + statusCode
                            + ").";
                }

                return displayMessage(
                        backendMessage,
                        "Không thể tải dữ liệu thống kê "
                                + "(HTTP "
                                + statusCode
                                + ")."
                );
        }
    }

    @NonNull
    private static String getFailureMessage(
            @NonNull Throwable throwable
    ) {
        if (throwable instanceof
                RetrofitClient.SessionRequestException) {

            RetrofitClient.SessionRequestException exception =
                    (RetrofitClient.SessionRequestException)
                            throwable;

            switch (exception.getReason()) {

                case SESSION_CHANGED:

                    return SESSION_ERROR;

                case REFRESH_NETWORK_ERROR:

                    return "Không thể kết nối Backend "
                            + "để làm mới phiên đăng nhập.";

                case REFRESH_RATE_LIMITED:

                    return "Bạn đã gửi quá nhiều "
                            + "yêu cầu làm mới phiên đăng nhập.";

                case REFRESH_SERVER_ERROR:

                    return "Máy chủ gặp lỗi khi "
                            + "làm mới phiên đăng nhập.";

                case REFRESH_INVALID_RESPONSE:

                    return "Dữ liệu làm mới phiên "
                            + "đăng nhập không hợp lệ.";

                case REFRESH_STORAGE_ERROR:

                    return "Không thể lưu "
                            + "phiên đăng nhập mới.";

                default:

                    return "Không thể làm mới "
                            + "phiên đăng nhập.";
            }
        }

        if (throwable instanceof IOException) {

            return "Không thể kết nối đến Backend. "
                    + "Vui lòng kiểm tra mạng và máy chủ.";
        }

        return "Đã xảy ra lỗi khi "
                + "xử lý dữ liệu thống kê.";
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

            String message =
                    json.optString(
                            "message",
                            ""
                    ).trim();

            return message.isEmpty()
                    ? null
                    : message;

        } catch (Exception exception) {

            return null;
        }
    }

    private static void closeErrorBody(
            @NonNull Response<?> response
    ) {
        ResponseBody body =
                response.errorBody();

        if (body != null) {

            body.close();
        }
    }

    @NonNull
    private static String displayMessage(
            @Nullable String message,
            @NonNull String fallback
    ) {
        if (isBlank(message)) {

            return fallback;
        }

        String normalized =
                message.trim();

        switch (normalized) {

            case "Both from and to are required":

                return "Vui lòng chọn đầy đủ "
                        + "khoảng thời gian thống kê.";

            case "from must not be later than to":

                return "Ngày bắt đầu không được "
                        + "lớn hơn ngày kết thúc.";

            case "Date range cannot exceed 366 days":

                return "Khoảng thời gian thống kê "
                        + "không được vượt quá 366 ngày.";

            case "Invalid date range":

                return "Khoảng thời gian không hợp lệ.";

            case "Invalid branchId":

                return "Chi nhánh không hợp lệ.";

            case "groupBy must be day, week or month":

                return "Kiểu nhóm thống kê không hợp lệ.";

            case "Authentication is required":

                return "Vui lòng đăng nhập để tiếp tục.";

            case "User account not found":

                return "Không tìm thấy tài khoản.";

            case "User account is inactive":

                return "Tài khoản đã ngừng hoạt động.";

            case "ADMIN access is required":

                return "Chức năng yêu cầu quyền ADMIN.";

            default:

                return normalized;
        }
    }

    private static boolean isBlank(
            @Nullable String value
    ) {
        return value == null
                || value.trim().isEmpty();
    }

    @Nullable
    private static String normalizeOptionalId(
            @Nullable String value
    ) {
        if (value == null) {

            return null;
        }

        return value.toLowerCase(
                Locale.ROOT
        );
    }
}