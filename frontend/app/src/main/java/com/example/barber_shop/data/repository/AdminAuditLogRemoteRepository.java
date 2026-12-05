package com.example.barber_shop.data.repository;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.api.AuditApi;
import com.example.barber_shop.data.remote.client.RetrofitClient;
import com.example.barber_shop.data.remote.dto.response.AdminAuditLogPageResponse;
import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.AuditLogResponse;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;

import org.json.JSONObject;

import java.io.IOException;
import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.GregorianCalendar;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TimeZone;
import java.util.regex.Pattern;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public final class AdminAuditLogRemoteRepository {

    public static final String ROLE_ALL = "ALL";
    public static final String ROLE_ADMIN = AuditLogResponse.ROLE_ADMIN;
    public static final String ROLE_BARBER = AuditLogResponse.ROLE_BARBER;
    public static final String ROLE_CUSTOMER = AuditLogResponse.ROLE_CUSTOMER;

    public static final long DEFAULT_PAGE = 1L;
    public static final int DEFAULT_LIMIT = 20;
    public static final int MAX_LIMIT = 100;

    public static final int MAX_ACTION_LENGTH = 80;
    public static final int MAX_ENTITY_TYPE_LENGTH = 80;

    public static final long MAX_SAFE_INTEGER =
            9007199254740991L;

    private static final TimeZone UTC_TIME_ZONE =
            TimeZone.getTimeZone("UTC");

    private static final TimeZone AUDIT_TIME_ZONE =
            TimeZone.getTimeZone("GMT+07:00");

    private static final Pattern UUID_PATTERN =
            Pattern.compile(
                    "^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-"
                            + "[0-9a-f]{4}-[0-9a-f]{12}$",
                    Pattern.CASE_INSENSITIVE
            );

    private static final Pattern ACTION_PATTERN =
            Pattern.compile(
                    "^[A-Z][A-Z0-9_]{0,79}$"
            );

    private static final Pattern ENTITY_TYPE_PATTERN =
            Pattern.compile(
                    "^[a-z][a-z0-9_]{0,79}$"
            );

    private static final Pattern DATE_PATTERN =
            Pattern.compile(
                    "^[0-9]{4}-[0-9]{2}-[0-9]{2}$"
            );

    private static final Pattern TIMESTAMP_PATTERN =
            Pattern.compile(
                    "^[0-9]{4}-[0-9]{2}-[0-9]{2}T"
                            + "[0-9]{2}:[0-9]{2}:[0-9]{2}"
                            + "\\.[0-9]{3}Z$"
            );

    private static final Gson PRETTY_GSON =
            new GsonBuilder()
                    .setPrettyPrinting()
                    .serializeNulls()
                    .disableHtmlEscaping()
                    .create();

    public static final List<String> SUPPORTED_ROLES =
            Collections.unmodifiableList(
                    Arrays.asList(
                            ROLE_ADMIN,
                            ROLE_BARBER,
                            ROLE_CUSTOMER
                    )
            );

    public static final List<String> KNOWN_ENTITY_TYPES =
            Collections.unmodifiableList(
                    Arrays.asList(
                            AuditLogResponse.ENTITY_USERS,
                            AuditLogResponse.ENTITY_BRANCHES,
                            AuditLogResponse.ENTITY_SERVICES,
                            AuditLogResponse.ENTITY_BARBERS,
                            AuditLogResponse.ENTITY_BARBER_SERVICES,
                            AuditLogResponse.ENTITY_WEEKLY_SCHEDULES,
                            AuditLogResponse.ENTITY_WORKING_DAYS,
                            AuditLogResponse.ENTITY_WORKING_SHIFTS,
                            AuditLogResponse.ENTITY_TIME_OFF,
                            AuditLogResponse.ENTITY_PROMOTIONS,
                            AuditLogResponse.ENTITY_BOOKINGS,
                            AuditLogResponse.ENTITY_RESCHEDULE_REQUESTS,
                            AuditLogResponse.ENTITY_REVIEWS,
                            AuditLogResponse.ENTITY_SALON_SETTINGS
                    )
            );

    private static final String SESSION_ERROR =
            "Phiên đăng nhập đã thay đổi hoặc hết hạn. "
                    + "Vui lòng đăng nhập lại.";

    private AdminAuditLogRemoteRepository() {
    }

    public interface ResultCallback<T> {

        void onSuccess(@NonNull T data);

        void onError(@NonNull String message);
    }

    private interface RequestFactory<T> {

        Call<ApiResponse<T>> create(
                AuditApi api
        );
    }

    private interface ResponseValidator<T> {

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

    public static void getAllAuditLogs(
            @NonNull Context context,
            @NonNull ResultCallback<AdminAuditLogPageResponse> callback
    ) {
        getAllAuditLogs(
                context,
                DEFAULT_PAGE,
                DEFAULT_LIMIT,
                callback
        );
    }

    public static void getAllAuditLogs(
            @NonNull Context context,
            long page,
            int limit,
            @NonNull ResultCallback<AdminAuditLogPageResponse> callback
    ) {
        getAuditLogs(
                context,
                null,
                ROLE_ALL,
                null,
                null,
                null,
                null,
                null,
                page,
                limit,
                callback
        );
    }

    public static void getAuditLogs(
            @NonNull Context context,
            @Nullable String actorUserId,
            @Nullable String actorRole,
            @Nullable String action,
            @Nullable String entityType,
            @Nullable String entityId,
            @Nullable String from,
            @Nullable String to,
            long page,
            int limit,
            @NonNull ResultCallback<AdminAuditLogPageResponse> callback
    ) {
        String validationError =
                validateFilters(
                        actorUserId,
                        actorRole,
                        action,
                        entityType,
                        entityId,
                        from,
                        to,
                        page,
                        limit
                );

        if (validationError != null) {

            callback.onError(validationError);

            return;
        }

        String normalizedActorUserId =
                normalizeOptionalId(actorUserId);

        String normalizedActorRole =
                normalizeRoleFilter(actorRole);

        String normalizedAction =
                normalizeAction(action);

        String normalizedEntityType =
                normalizeEntityType(entityType);

        String normalizedEntityId =
                normalizeOptionalId(entityId);

        String normalizedFrom =
                normalizeOptionalText(from);

        String normalizedTo =
                normalizeOptionalText(to);

        execute(
                context,
                api -> api.getAdminAuditLogs(
                        normalizedActorUserId,
                        normalizedActorRole,
                        normalizedAction,
                        normalizedEntityType,
                        normalizedEntityId,
                        normalizedFrom,
                        normalizedTo,
                        page,
                        limit
                ),
                data -> isValidAuditLogPage(data)
                        && data.matchesPagination(page, limit)
                        && matchesFilters(
                        data,
                        normalizedActorUserId,
                        normalizedActorRole,
                        normalizedAction,
                        normalizedEntityType,
                        normalizedEntityId,
                        normalizedFrom,
                        normalizedTo
                ),
                callback
        );
    }

    public static void getAuditLogById(
            @NonNull Context context,
            @NonNull String auditId,
            @NonNull ResultCallback<AuditLogResponse> callback
    ) {
        String normalizedId =
                normalizeOptionalId(auditId);

        if (!isValidUuid(normalizedId)) {

            callback.onError(
                    "Mã nhật ký hoạt động không hợp lệ."
            );

            return;
        }

        execute(
                context,
                api -> api.getAdminAuditLogById(
                        normalizedId
                ),
                data -> isValidAuditLog(data)
                        && sameId(
                        normalizedId,
                        data.getId()
                )
                        && isValidSnapshot(
                        data.getBeforeData()
                )
                        && isValidSnapshot(
                        data.getAfterData()
                ),
                callback
        );
    }

    @Nullable
    public static String validateFilters(
            @Nullable String actorUserId,
            @Nullable String actorRole,
            @Nullable String action,
            @Nullable String entityType,
            @Nullable String entityId,
            @Nullable String from,
            @Nullable String to,
            long page,
            int limit
    ) {
        String normalizedActorId =
                normalizeOptionalId(actorUserId);

        String normalizedRole =
                normalizeRoleFilter(actorRole);

        String normalizedAction =
                normalizeAction(action);

        String normalizedEntityType =
                normalizeEntityType(entityType);

        String normalizedEntityId =
                normalizeOptionalId(entityId);

        String normalizedFrom =
                normalizeOptionalText(from);

        String normalizedTo =
                normalizeOptionalText(to);

        if (normalizedActorId != null
                && !isValidUuid(normalizedActorId)) {

            return "UUID người thực hiện không hợp lệ.";
        }

        if (normalizedRole != null
                && !isValidRole(normalizedRole)) {

            return "Phân quyền người thực hiện không hợp lệ.";
        }

        if (normalizedAction != null
                && !isValidAction(normalizedAction)) {

            return "Mã hành động phải bắt đầu bằng chữ cái "
                    + "và chỉ chứa chữ cái, chữ số "
                    + "hoặc dấu gạch dưới, tối đa 80 ký tự.";
        }

        if (normalizedEntityType != null
                && !isValidEntityType(normalizedEntityType)) {

            return "Loại đối tượng phải bắt đầu bằng chữ cái "
                    + "và chỉ chứa chữ cái, chữ số "
                    + "hoặc dấu gạch dưới, tối đa 80 ký tự.";
        }

        if (normalizedEntityId != null
                && !isValidUuid(normalizedEntityId)) {

            return "UUID đối tượng không hợp lệ.";
        }

        if (normalizedFrom != null
                && !isValidDate(normalizedFrom)) {

            return "Ngày bắt đầu không hợp lệ.";
        }

        if (normalizedTo != null
                && !isValidDate(normalizedTo)) {

            return "Ngày kết thúc không hợp lệ.";
        }

        if (normalizedFrom != null
                && normalizedTo != null
                && normalizedFrom.compareTo(normalizedTo) > 0) {

            return "Ngày kết thúc không được "
                    + "trước ngày bắt đầu.";
        }

        return validatePagination(
                page,
                limit
        );
    }

    @Nullable
    public static String validatePagination(
            long page,
            int limit
    ) {
        if (page < 1
                || page > MAX_SAFE_INTEGER) {

            return "Số trang không hợp lệ.";
        }

        if (limit < 1
                || limit > MAX_LIMIT) {

            return "Số bản ghi mỗi trang "
                    + "phải từ 1 đến 100.";
        }

        if (page - 1L
                > MAX_SAFE_INTEGER / limit) {

            return "Vị trí phân trang vượt quá "
                    + "giới hạn Backend hỗ trợ.";
        }

        return null;
    }

    public static boolean isValidAuditLog(
            @Nullable AuditLogResponse log
    ) {
        if (log == null
                || !isValidUuid(log.getId())
                || !isValidAction(log.getAction())
                || !isValidEntityType(log.getEntityType())
                || !isValidTimestamp(log.getCreatedAt())) {

            return false;
        }

        String actorUserId =
                log.getActorUserId();

        if (actorUserId != null
                && !isValidUuid(actorUserId)) {

            return false;
        }

        String actorRole =
                log.getActorRole();

        if (actorRole != null
                && !isValidRole(actorRole)) {

            return false;
        }

        String entityId =
                log.getEntityId();

        if (entityId != null
                && !isValidUuid(entityId)) {

            return false;
        }

        return true;
    }

    public static boolean isValidAuditLogPage(
            @Nullable AdminAuditLogPageResponse page
    ) {
        if (page == null || !page.isValid()) {

            return false;
        }

        if (validatePagination(
                page.getPage(),
                page.getLimit()
        ) != null) {

            return false;
        }

        Set<String> usedIds =
                new HashSet<>();

        for (AuditLogResponse log : page.getItems()) {

            if (!isValidAuditLog(log)) {

                return false;
            }

            if (!usedIds.add(
                    normalizeId(log.getId())
            )) {

                return false;
            }
        }

        return true;
    }

    private static boolean matchesFilters(
            @NonNull AdminAuditLogPageResponse page,
            @Nullable String actorUserId,
            @Nullable String actorRole,
            @Nullable String action,
            @Nullable String entityType,
            @Nullable String entityId,
            @Nullable String from,
            @Nullable String to
    ) {
        for (AuditLogResponse log : page.getItems()) {

            if (actorUserId != null
                    && !sameId(
                    actorUserId,
                    log.getActorUserId()
            )) {

                return false;
            }

            if (actorRole != null
                    && !actorRole.equals(
                    log.getActorRole()
            )) {

                return false;
            }

            if (action != null
                    && !action.equals(
                    log.getAction()
            )) {

                return false;
            }

            if (entityType != null
                    && !entityType.equals(
                    log.getEntityType()
            )) {

                return false;
            }

            if (entityId != null
                    && !sameId(
                    entityId,
                    log.getEntityId()
            )) {

                return false;
            }

            if (from != null || to != null) {

                String auditDate =
                        getAuditDate(
                                log.getCreatedAt()
                        );

                if (auditDate == null) {

                    return false;
                }

                if (from != null
                        && auditDate.compareTo(from) < 0) {

                    return false;
                }

                if (to != null
                        && auditDate.compareTo(to) > 0) {

                    return false;
                }
            }
        }

        return true;
    }

    public static boolean isValidUuid(
            @Nullable String value
    ) {
        return value != null
                && UUID_PATTERN.matcher(value).matches();
    }

    public static boolean sameId(
            @Nullable String first,
            @Nullable String second
    ) {
        return isValidUuid(first)
                && isValidUuid(second)
                && first.equalsIgnoreCase(second);
    }

    public static boolean isValidRole(
            @Nullable String role
    ) {
        return ROLE_ADMIN.equals(role)
                || ROLE_BARBER.equals(role)
                || ROLE_CUSTOMER.equals(role);
    }

    public static boolean isValidAction(
            @Nullable String action
    ) {
        return action != null
                && ACTION_PATTERN.matcher(action).matches();
    }

    public static boolean isValidEntityType(
            @Nullable String entityType
    ) {
        return entityType != null
                && ENTITY_TYPE_PATTERN.matcher(
                entityType
        ).matches();
    }

    public static boolean isKnownEntityType(
            @Nullable String entityType
    ) {
        return entityType != null
                && KNOWN_ENTITY_TYPES.contains(entityType);
    }

    public static boolean isValidDate(
            @Nullable String value
    ) {
        if (value == null
                || !DATE_PATTERN.matcher(value).matches()
                || value.startsWith("0000")) {

            return false;
        }

        SimpleDateFormat formatter =
                createDateFormatter(
                        "yyyy-MM-dd",
                        UTC_TIME_ZONE
                );

        ParsePosition position =
                new ParsePosition(0);

        Date parsed =
                formatter.parse(
                        value,
                        position
                );

        return parsed != null
                && position.getIndex() == value.length()
                && formatter.format(parsed).equals(value);
    }

    public static boolean isValidTimestamp(
            @Nullable String value
    ) {
        return parseTimestamp(value) != null;
    }

    @Nullable
    public static Long parseTimestamp(
            @Nullable String value
    ) {
        if (value == null
                || !TIMESTAMP_PATTERN.matcher(value).matches()
                || value.startsWith("0000")) {

            return null;
        }

        SimpleDateFormat formatter =
                createDateFormatter(
                        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
                        UTC_TIME_ZONE
                );

        ParsePosition position =
                new ParsePosition(0);

        Date parsedDate =
                formatter.parse(
                        value,
                        position
                );

        if (parsedDate == null
                || position.getIndex() != value.length()
                || !formatter.format(parsedDate).equals(value)) {

            return null;
        }

        return parsedDate.getTime();
    }

    @Nullable
    public static String getAuditDate(
            @Nullable String timestamp
    ) {
        Long millis =
                parseTimestamp(timestamp);

        if (millis == null) {

            return null;
        }

        SimpleDateFormat formatter =
                createDateFormatter(
                        "yyyy-MM-dd",
                        AUDIT_TIME_ZONE
                );

        return formatter.format(
                new Date(millis)
        );
    }

    @NonNull
    public static String formatDate(
            @Nullable String date
    ) {
        if (!isValidDate(date)) {

            return "—";
        }

        return date.substring(8, 10)
                + "/"
                + date.substring(5, 7)
                + "/"
                + date.substring(0, 4);
    }

    @NonNull
    public static String formatDateTime(
            @Nullable String timestamp
    ) {
        Long millis =
                parseTimestamp(timestamp);

        if (millis == null) {

            return "—";
        }

        SimpleDateFormat formatter =
                createDateFormatter(
                        "dd/MM/yyyy HH:mm:ss",
                        AUDIT_TIME_ZONE
                );

        return formatter.format(
                new Date(millis)
        );
    }

    @NonNull
    public static String getTodayInVietnam() {

        SimpleDateFormat formatter =
                createDateFormatter(
                        "yyyy-MM-dd",
                        AUDIT_TIME_ZONE
                );

        return formatter.format(
                new Date()
        );
    }

    @NonNull
    private static SimpleDateFormat createDateFormatter(
            @NonNull String pattern,
            @NonNull TimeZone timeZone
    ) {
        GregorianCalendar calendar =
                new GregorianCalendar(
                        timeZone,
                        Locale.US
                );

        calendar.setGregorianChange(
                new Date(Long.MIN_VALUE)
        );

        calendar.setLenient(false);

        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        pattern,
                        Locale.US
                );

        formatter.setCalendar(calendar);

        formatter.setTimeZone(timeZone);

        formatter.setLenient(false);

        return formatter;
    }

    public static boolean isValidSnapshot(
            @Nullable JsonElement snapshot
    ) {
        return snapshot == null
                || snapshot.isJsonNull()
                || snapshot.isJsonObject();
    }

    @NonNull
    public static String formatSnapshot(
            @Nullable JsonElement snapshot
    ) {
        if (snapshot == null
                || snapshot.isJsonNull()) {

            return "Không có dữ liệu.";
        }

        if (!isValidSnapshot(snapshot)) {

            return "Dữ liệu snapshot không hợp lệ.";
        }

        if (snapshot.getAsJsonObject().size() == 0) {

            return "{}";
        }

        try {

            return PRETTY_GSON.toJson(snapshot);

        } catch (RuntimeException exception) {

            return "Không thể hiển thị dữ liệu snapshot.";
        }
    }

    @NonNull
    public static String getRoleLabel(
            @Nullable String role
    ) {
        if (ROLE_ADMIN.equals(role)) {

            return "Quản trị viên";
        }

        if (ROLE_BARBER.equals(role)) {

            return "Barber";
        }

        if (ROLE_CUSTOMER.equals(role)) {

            return "Khách hàng";
        }

        if (ROLE_ALL.equals(role)) {

            return "Tất cả phân quyền";
        }

        return "Chưa xác định";
    }

    @NonNull
    public static String getEntityTypeLabel(
            @Nullable String entityType
    ) {
        if (entityType == null) {

            return "Chưa xác định";
        }

        switch (entityType) {

            case AuditLogResponse.ENTITY_USERS:

                return "Tài khoản người dùng";

            case AuditLogResponse.ENTITY_BRANCHES:

                return "Chi nhánh";

            case AuditLogResponse.ENTITY_SERVICES:

                return "Dịch vụ";

            case AuditLogResponse.ENTITY_BARBERS:

                return "Barber";

            case AuditLogResponse.ENTITY_BARBER_SERVICES:

                return "Phân công dịch vụ";

            case AuditLogResponse.ENTITY_WEEKLY_SCHEDULES:

                return "Lịch làm việc tuần";

            case AuditLogResponse.ENTITY_WORKING_DAYS:

                return "Ngày làm việc";

            case AuditLogResponse.ENTITY_WORKING_SHIFTS:

                return "Ca làm việc";

            case AuditLogResponse.ENTITY_TIME_OFF:

                return "Yêu cầu nghỉ";

            case AuditLogResponse.ENTITY_PROMOTIONS:

                return "Khuyến mãi";

            case AuditLogResponse.ENTITY_BOOKINGS:

                return "Lịch hẹn";

            case AuditLogResponse.ENTITY_RESCHEDULE_REQUESTS:

                return "Đề xuất đổi lịch";

            case AuditLogResponse.ENTITY_REVIEWS:

                return "Đánh giá";

            case AuditLogResponse.ENTITY_SALON_SETTINGS:

                return "Thiết lập Salon";

            default:

                return entityType;
        }
    }

    @NonNull
    public static String normalizeId(
            @NonNull String value
    ) {
        return value.toLowerCase(
                Locale.ROOT
        );
    }

    @Nullable
    public static String normalizeOptionalId(
            @Nullable String value
    ) {
        String normalized =
                normalizeOptionalText(value);

        return normalized == null
                ? null
                : normalizeId(normalized);
    }

    @Nullable
    public static String normalizeRoleFilter(
            @Nullable String value
    ) {
        String normalized =
                normalizeOptionalText(value);

        if (normalized == null) {

            return null;
        }

        normalized =
                normalized.toUpperCase(Locale.ROOT);

        return ROLE_ALL.equals(normalized)
                ? null
                : normalized;
    }

    @Nullable
    public static String normalizeAction(
            @Nullable String value
    ) {
        String normalized =
                normalizeOptionalText(value);

        return normalized == null
                ? null
                : normalized.toUpperCase(Locale.ROOT);
    }

    @Nullable
    public static String normalizeEntityType(
            @Nullable String value
    ) {
        String normalized =
                normalizeOptionalText(value);

        return normalized == null
                ? null
                : normalized.toLowerCase(Locale.ROOT);
    }

    @Nullable
    public static String normalizeOptionalText(
            @Nullable String value
    ) {
        if (value == null) {

            return null;
        }

        int start = 0;

        int end = value.length();

        while (start < end
                && isTrimCharacter(
                value.charAt(start)
        )) {

            start++;
        }

        while (end > start
                && isTrimCharacter(
                value.charAt(end - 1)
        )) {

            end--;
        }

        if (start == end) {

            return null;
        }

        return value.substring(
                start,
                end
        );
    }

    private static boolean isTrimCharacter(
            char character
    ) {
        return character == '\t'
                || character == '\n'
                || character == '\u000B'
                || character == '\f'
                || character == '\r'
                || character == '\u0020'
                || character == '\u00A0'
                || character == '\u1680'
                || (character >= '\u2000'
                && character <= '\u200A')
                || character == '\u2028'
                || character == '\u2029'
                || character == '\u202F'
                || character == '\u205F'
                || character == '\u3000'
                || character == '\uFEFF';
    }

    private static <T> void execute(
            @NonNull Context context,
            @NonNull RequestFactory<T> requestFactory,
            @NonNull ResponseValidator<T> responseValidator,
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

            AuditApi api =
                    RetrofitClient
                            .getAuthenticatedInstance(
                                    session.context
                            )
                            .create(AuditApi.class);

            call =
                    requestFactory.create(api);

            call.request();

        } catch (RuntimeException exception) {

            callback.onError(
                    "Không thể khởi tạo yêu cầu "
                            + "tải nhật ký hoạt động."
            );

            return;
        }

        if (!session.isCurrent()) {

            call.cancel();

            callback.onError(SESSION_ERROR);

            return;
        }

        try {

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
                                        "Yêu cầu đã bị hủy."
                                );

                                return;
                            }

                            if (!response.isSuccessful()) {

                                callback.onError(
                                        getHttpErrorMessage(response)
                                );

                                return;
                            }

                            if (response.code() != 200) {

                                callback.onError(
                                        "Mã phản hồi Backend "
                                                + "không đúng dự kiến."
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
                                        translateBackendMessage(
                                                body.getMessage(),
                                                "Không thể lấy "
                                                        + "nhật ký hoạt động."
                                        )
                                );

                                return;
                            }

                            T data =
                                    body.getData();

                            boolean valid;

                            try {

                                valid =
                                        data != null
                                                && responseValidator
                                                .isValid(data);

                            } catch (RuntimeException exception) {

                                valid = false;
                            }

                            if (!valid) {

                                callback.onError(
                                        "Dữ liệu nhật ký hoạt động "
                                                + "không hợp lệ hoặc "
                                                + "không khớp yêu cầu."
                                );

                                return;
                            }

                            if (!session.isCurrent()) {

                                callback.onError(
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
                            if (!session.isCurrent()) {

                                callback.onError(
                                        SESSION_ERROR
                                );

                                return;
                            }

                            if (call.isCanceled()) {

                                callback.onError(
                                        "Yêu cầu đã bị hủy."
                                );

                                return;
                            }

                            callback.onError(
                                    getFailureMessage(
                                            throwable
                                    )
                            );
                        }
                    }
            );

        } catch (RuntimeException exception) {

            callback.onError(
                    "Không thể thực hiện yêu cầu "
                            + "tải nhật ký hoạt động."
            );
        }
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

                return translateBackendMessage(
                        backendMessage,
                        "Tham số truy vấn nhật ký "
                                + "không hợp lệ."
                );

            case 401:

                return "Phiên đăng nhập không còn hợp lệ. "
                        + "Vui lòng đăng nhập lại.";

            case 403:

                return "Tài khoản không có quyền truy cập "
                        + "nhật ký hoạt động.";

            case 404:

                return "Không tìm thấy nhật ký hoạt động.";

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

                return translateBackendMessage(
                        backendMessage,
                        "Không thể tải nhật ký hoạt động "
                                + "(HTTP "
                                + statusCode
                                + ")."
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
                    new JSONObject(
                            body.string()
                    );

            String message =
                    json.optString(
                            "message",
                            ""
                    );

            return normalizeOptionalText(message);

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

    @NonNull
    private static String translateBackendMessage(
            @Nullable String message,
            @NonNull String fallback
    ) {
        if (message == null
                || message.trim().isEmpty()) {

            return fallback;
        }

        String normalized =
                message.trim();

        switch (normalized) {

            case "Invalid actorUserId":

                return "UUID người thực hiện không hợp lệ.";

            case "Invalid actorRole":

                return "Phân quyền người thực hiện không hợp lệ.";

            case "Invalid action":

                return "Mã hành động không hợp lệ.";

            case "Invalid entityType":

                return "Loại đối tượng không hợp lệ.";

            case "Invalid entityId":

                return "UUID đối tượng không hợp lệ.";

            case "Invalid from":
            case "Invalid from. Use YYYY-MM-DD":

                return "Ngày bắt đầu không hợp lệ. "
                        + "Định dạng yêu cầu: YYYY-MM-DD.";

            case "Invalid to":
            case "Invalid to. Use YYYY-MM-DD":

                return "Ngày kết thúc không hợp lệ. "
                        + "Định dạng yêu cầu: YYYY-MM-DD.";

            case "from must not be after to":

                return "Ngày kết thúc không được "
                        + "trước ngày bắt đầu.";

            case "Invalid page":

                return "Số trang không hợp lệ.";

            case "Invalid limit":

                return "Số bản ghi mỗi trang không hợp lệ.";

            case "limit must not exceed 100":

                return "Mỗi trang không được vượt quá "
                        + "100 bản ghi.";

            case "Invalid pagination offset":

                return "Vị trí phân trang không hợp lệ.";

            case "Invalid auditId":
            case "Invalid audit ID":

                return "Mã nhật ký hoạt động không hợp lệ.";

            case "Audit log not found":

                return "Không tìm thấy nhật ký hoạt động.";

            case "Invalid authentication":
            case "Authentication required":

                return "Phiên đăng nhập không hợp lệ. "
                        + "Vui lòng đăng nhập lại.";

            case "Access denied":

                return "Tài khoản không có quyền "
                        + "truy cập nhật ký hoạt động.";

            default:

                if (normalized.startsWith(
                        "Unsupported query parameter:"
                )) {

                    return "Yêu cầu chứa tham số truy vấn "
                            + "không được Backend hỗ trợ.";
                }

                return fallback;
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

                    return "Bạn đã gửi quá nhiều yêu cầu "
                            + "làm mới phiên đăng nhập.";

                case REFRESH_SERVER_ERROR:

                    return "Máy chủ gặp lỗi khi "
                            + "làm mới phiên đăng nhập.";

                case REFRESH_INVALID_RESPONSE:

                    return "Dữ liệu làm mới phiên "
                            + "đăng nhập không hợp lệ.";

                case REFRESH_STORAGE_ERROR:

                    return "Không thể lưu "
                            + "phiên đăng nhập mới.";

                case REFRESH_HTTP_ERROR:

                    return "Không thể làm mới phiên đăng nhập. "
                            + "Vui lòng kiểm tra lại tài khoản "
                            + "hoặc kết nối Backend.";

                default:

                    return "Không thể xác thực phiên đăng nhập.";
            }
        }

        if (throwable instanceof IOException) {

            return "Không thể kết nối Backend. "
                    + "Vui lòng kiểm tra mạng và máy chủ.";
        }

        return "Đã xảy ra lỗi khi xử lý "
                + "dữ liệu nhật ký hoạt động.";
    }
}