package com.example.barber_shop.data.repository;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.api.PromotionApi;
import com.example.barber_shop.data.remote.client.RetrofitClient;
import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.PromotionResponse;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TimeZone;
import java.util.regex.Pattern;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public final class AdminPromotionRemoteRepository {

    public static final String TYPE_ALL = "ALL";

    public static final String TYPE_BIRTHDAY_DAY =
            PromotionResponse.TYPE_BIRTHDAY_DAY;

    public static final String TYPE_BIRTH_MONTH =
            PromotionResponse.TYPE_BIRTH_MONTH;

    public static final String TYPE_SEASONAL =
            PromotionResponse.TYPE_SEASONAL;

    public static final String STATUS_ALL = "ALL";

    public static final String STATUS_ACTIVE =
            PromotionResponse.STATUS_ACTIVE;

    public static final String STATUS_INACTIVE =
            PromotionResponse.STATUS_INACTIVE;

    public static final String EFFECTIVE_ACTIVE = "ACTIVE";
    public static final String EFFECTIVE_INACTIVE = "INACTIVE";
    public static final String EFFECTIVE_UPCOMING = "UPCOMING";
    public static final String EFFECTIVE_EXPIRED = "EXPIRED";
    public static final String EFFECTIVE_CONDITIONAL = "CONDITIONAL";
    public static final String EFFECTIVE_UNKNOWN = "UNKNOWN";

    public static final String FIELD_NAME = "name";
    public static final String FIELD_DESCRIPTION = "description";
    public static final String FIELD_PROMOTION_TYPE = "promotionType";
    public static final String FIELD_DISCOUNT_PERCENT = "discountPercent";
    public static final String FIELD_START_DATE = "startDate";
    public static final String FIELD_END_DATE = "endDate";
    public static final String FIELD_STATUS = "status";

    public static final int MIN_NAME_LENGTH = 2;
    public static final int MAX_NAME_LENGTH = 100;
    public static final int MAX_DESCRIPTION_LENGTH = 1000;
    public static final int MIN_DISCOUNT_PERCENT = 1;
    public static final int MAX_DISCOUNT_PERCENT = 100;

    private static final TimeZone VIETNAM_TIME_ZONE =
            TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    private static final TimeZone UTC_TIME_ZONE =
            TimeZone.getTimeZone("UTC");

    private static final Pattern UUID_PATTERN =
            Pattern.compile(
                    "^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-"
                            + "[0-9a-f]{4}-[0-9a-f]{12}$",
                    Pattern.CASE_INSENSITIVE
            );

    private static final Pattern DATE_PATTERN =
            Pattern.compile(
                    "^[0-9]{4}-[0-9]{2}-[0-9]{2}$"
            );

    public static final List<String> CREATE_FIELDS =
            Collections.unmodifiableList(
                    Arrays.asList(
                            FIELD_NAME,
                            FIELD_DESCRIPTION,
                            FIELD_PROMOTION_TYPE,
                            FIELD_DISCOUNT_PERCENT,
                            FIELD_START_DATE,
                            FIELD_END_DATE
                    )
            );

    public static final List<String> UPDATE_FIELDS =
            Collections.unmodifiableList(
                    Arrays.asList(
                            FIELD_NAME,
                            FIELD_DESCRIPTION,
                            FIELD_DISCOUNT_PERCENT,
                            FIELD_START_DATE,
                            FIELD_END_DATE
                    )
            );

    public static final List<String> SYSTEM_UPDATE_FIELDS =
            Collections.unmodifiableList(
                    Arrays.asList(
                            FIELD_NAME,
                            FIELD_DESCRIPTION
                    )
            );

    private static final String SESSION_ERROR =
            "Phiên đăng nhập đã thay đổi hoặc hết hạn. "
                    + "Vui lòng đăng nhập lại.";

    private static final String UNKNOWN_RESULT_ERROR =
            "Chưa thể xác định kết quả cập nhật khuyến mãi. "
                    + "Vui lòng tải lại dữ liệu trước khi tiếp tục.";

    private AdminPromotionRemoteRepository() {
    }

    public interface ResultCallback<T> {

        void onSuccess(@NonNull T data);

        void onError(@NonNull String message);

        default void onUnknownResult(
                @NonNull String message
        ) {
            onError(message);
        }
    }

    public interface MutationCallback<T>
            extends ResultCallback<T> {

        @Override
        void onUnknownResult(
                @NonNull String message
        );
    }

    private interface RequestFactory<T> {

        Call<ApiResponse<T>> create(
                PromotionApi api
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

    public static void getAllPromotions(
            @NonNull Context context,
            @NonNull ResultCallback<List<PromotionResponse>> callback
    ) {
        getPromotions(
                context,
                null,
                TYPE_ALL,
                STATUS_ALL,
                callback
        );
    }

    public static void getPromotions(
            @NonNull Context context,
            @Nullable String search,
            @Nullable String promotionType,
            @Nullable String status,
            @NonNull ResultCallback<List<PromotionResponse>> callback
    ) {
        String normalizedSearch =
                normalizeSearch(search);

        String normalizedType =
                normalizeFilter(promotionType);

        String normalizedStatus =
                normalizeFilter(status);

        if (normalizedSearch != null
                && containsNullCharacter(normalizedSearch)) {

            callback.onError(
                    "Nội dung tìm kiếm không hợp lệ."
            );

            return;
        }

        if (normalizedType != null
                && !isValidPromotionType(normalizedType)) {

            callback.onError(
                    "Loại khuyến mãi không hợp lệ."
            );

            return;
        }

        if (normalizedStatus != null
                && !isValidStatus(normalizedStatus)) {

            callback.onError(
                    "Trạng thái khuyến mãi không hợp lệ."
            );

            return;
        }

        execute(
                context,
                api -> api.getAdminPromotions(
                        normalizedSearch,
                        normalizedType,
                        normalizedStatus
                ),
                data -> isValidPromotionList(
                        data,
                        normalizedType,
                        normalizedStatus
                ),
                false,
                200,
                new ResultCallback<List<PromotionResponse>>() {

                    @Override
                    public void onSuccess(
                            @NonNull List<PromotionResponse> data
                    ) {
                        callback.onSuccess(
                                Collections.unmodifiableList(
                                        new ArrayList<>(data)
                                )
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

    public static void getPromotionById(
            @NonNull Context context,
            @NonNull String promotionId,
            @NonNull ResultCallback<PromotionResponse> callback
    ) {
        if (!isValidUuid(promotionId)) {

            callback.onError(
                    "Mã khuyến mãi không hợp lệ."
            );

            return;
        }

        String normalizedId =
                normalizeId(promotionId);

        execute(
                context,
                api -> api.getAdminPromotionById(
                        normalizedId
                ),
                data -> isValidPromotion(data)
                        && sameId(
                        normalizedId,
                        data.getId()
                ),
                false,
                200,
                callback
        );
    }

    public static void createPromotion(
            @NonNull Context context,
            @NonNull Map<String, Object> request,
            @NonNull MutationCallback<PromotionResponse> callback
    ) {
        String error =
                validateCreateRequest(request);

        if (error != null) {

            callback.onError(error);

            return;
        }

        Map<String, Object> normalizedRequest =
                normalizeRequest(request);

        execute(
                context,
                api -> api.createAdminPromotion(
                        normalizedRequest
                ),
                data -> isValidPromotion(data)
                        && data.isSeasonalPromotion()
                        && !data.isSystem()
                        && STATUS_ACTIVE.equals(
                        data.getStatus()
                )
                        && matchesRequestedFields(
                        data,
                        normalizedRequest
                ),
                true,
                201,
                callback
        );
    }

    public static void updatePromotion(
            @NonNull Context context,
            @NonNull PromotionResponse currentPromotion,
            @NonNull Map<String, Object> request,
            @NonNull MutationCallback<PromotionResponse> callback
    ) {
        String error =
                validateUpdateRequest(
                        currentPromotion,
                        request
                );

        if (error != null) {

            callback.onError(error);

            return;
        }

        String promotionId =
                normalizeId(
                        currentPromotion.getId()
                );

        Map<String, Object> normalizedRequest =
                normalizeRequest(request);

        execute(
                context,
                api -> api.updateAdminPromotion(
                        promotionId,
                        normalizedRequest
                ),
                data -> isValidPromotion(data)
                        && sameId(
                        promotionId,
                        data.getId()
                )
                        && hasSamePromotionIdentity(
                        currentPromotion,
                        data
                )
                        && matchesRequestedFields(
                        data,
                        normalizedRequest
                ),
                true,
                200,
                callback
        );
    }

    public static void updatePromotionStatus(
            @NonNull Context context,
            @NonNull PromotionResponse currentPromotion,
            @NonNull String newStatus,
            @NonNull MutationCallback<PromotionResponse> callback
    ) {
        if (!isValidPromotion(currentPromotion)) {

            callback.onError(
                    "Thông tin khuyến mãi hiện tại không hợp lệ."
            );

            return;
        }

        if (!isValidStatus(newStatus)) {

            callback.onError(
                    "Trạng thái khuyến mãi không hợp lệ."
            );

            return;
        }

        if (newStatus.equals(
                currentPromotion.getStatus()
        )) {

            callback.onError(
                    "Khuyến mãi đã có trạng thái được chọn."
            );

            return;
        }

        String promotionId =
                normalizeId(
                        currentPromotion.getId()
                );

        Map<String, String> request =
                Collections.singletonMap(
                        FIELD_STATUS,
                        newStatus
                );

        execute(
                context,
                api -> api.updateAdminPromotionStatus(
                        promotionId,
                        request
                ),
                data -> isValidPromotion(data)
                        && sameId(
                        promotionId,
                        data.getId()
                )
                        && hasSamePromotionIdentity(
                        currentPromotion,
                        data
                )
                        && newStatus.equals(
                        data.getStatus()
                ),
                true,
                200,
                callback
        );
    }

    public static void activatePromotion(
            @NonNull Context context,
            @NonNull PromotionResponse currentPromotion,
            @NonNull MutationCallback<PromotionResponse> callback
    ) {
        updatePromotionStatus(
                context,
                currentPromotion,
                STATUS_ACTIVE,
                callback
        );
    }

    public static void deactivatePromotion(
            @NonNull Context context,
            @NonNull PromotionResponse currentPromotion,
            @NonNull MutationCallback<PromotionResponse> callback
    ) {
        updatePromotionStatus(
                context,
                currentPromotion,
                STATUS_INACTIVE,
                callback
        );
    }

    @NonNull
    public static Map<String, Object> createCreateRequest(
            @Nullable String name,
            @Nullable String description,
            @Nullable Integer discountPercent,
            @Nullable String startDate,
            @Nullable String endDate
    ) {
        Map<String, Object> request =
                new LinkedHashMap<>();

        request.put(
                FIELD_NAME,
                name == null ? "" : name
        );

        request.put(
                FIELD_DESCRIPTION,
                description == null ? "" : description
        );

        request.put(
                FIELD_PROMOTION_TYPE,
                TYPE_SEASONAL
        );

        request.put(
                FIELD_DISCOUNT_PERCENT,
                discountPercent
        );

        request.put(
                FIELD_START_DATE,
                startDate
        );

        request.put(
                FIELD_END_DATE,
                endDate
        );

        return normalizeRequest(request);
    }

    @NonNull
    public static Map<String, Object> createUpdateRequest(
            @NonNull PromotionResponse currentPromotion,
            @Nullable String name,
            @Nullable String description,
            @Nullable Integer discountPercent,
            @Nullable String startDate,
            @Nullable String endDate
    ) {
        Map<String, Object> values =
                new LinkedHashMap<>();

        values.put(
                FIELD_NAME,
                name == null ? "" : name
        );

        values.put(
                FIELD_DESCRIPTION,
                description == null ? "" : description
        );

        if (!currentPromotion.isSystem()) {

            values.put(
                    FIELD_DISCOUNT_PERCENT,
                    discountPercent
            );

            values.put(
                    FIELD_START_DATE,
                    startDate
            );

            values.put(
                    FIELD_END_DATE,
                    endDate
            );
        }

        return createUpdateRequest(
                currentPromotion,
                values
        );
    }

    @NonNull
    public static Map<String, Object> createUpdateRequest(
            @NonNull PromotionResponse currentPromotion,
            @NonNull Map<String, Object> inputValues
    ) {
        Map<String, Object> request =
                new LinkedHashMap<>();

        Map<String, Object> normalizedValues =
                normalizeRequest(inputValues);

        for (Map.Entry<String, Object> entry
                : normalizedValues.entrySet()) {

            String field = entry.getKey();

            Object newValue = entry.getValue();

            if (!UPDATE_FIELDS.contains(field)) {

                request.put(field, newValue);

                continue;
            }

            Object oldValue =
                    getFieldValue(
                            currentPromotion,
                            field
                    );

            if (!Objects.equals(
                    oldValue,
                    newValue
            )) {

                request.put(
                        field,
                        newValue
                );
            }
        }

        return request;
    }

    @Nullable
    public static String validateCreateRequest(
            @Nullable Map<String, Object> request
    ) {
        if (request == null || request.isEmpty()) {

            return "Vui lòng nhập thông tin khuyến mãi.";
        }

        for (String field : request.keySet()) {

            if (!CREATE_FIELDS.contains(field)) {

                return "Không được gửi trường: "
                        + field;
            }
        }

        String error =
                validateField(
                        FIELD_NAME,
                        request.get(FIELD_NAME)
                );

        if (error != null) {
            return error;
        }

        error =
                validateField(
                        FIELD_DESCRIPTION,
                        request.get(FIELD_DESCRIPTION)
                );

        if (error != null) {
            return error;
        }

        if (!TYPE_SEASONAL.equals(
                request.get(FIELD_PROMOTION_TYPE)
        )) {

            return "Chỉ được tạo khuyến mãi theo mùa.";
        }

        error =
                validateField(
                        FIELD_DISCOUNT_PERCENT,
                        request.get(FIELD_DISCOUNT_PERCENT)
                );

        if (error != null) {
            return error;
        }

        error =
                validateField(
                        FIELD_START_DATE,
                        request.get(FIELD_START_DATE)
                );

        if (error != null) {
            return error;
        }

        error =
                validateField(
                        FIELD_END_DATE,
                        request.get(FIELD_END_DATE)
                );

        if (error != null) {
            return error;
        }

        String startDate =
                (String) request.get(FIELD_START_DATE);

        String endDate =
                (String) request.get(FIELD_END_DATE);

        return validateDateRange(
                startDate,
                endDate
        );
    }

    @Nullable
    public static String validateUpdateRequest(
            @Nullable PromotionResponse currentPromotion,
            @Nullable Map<String, Object> request
    ) {
        if (!isValidPromotion(currentPromotion)) {

            return "Thông tin khuyến mãi hiện tại không hợp lệ.";
        }

        if (request == null || request.isEmpty()) {

            return "Không có thông tin nào cần cập nhật.";
        }

        List<String> allowedFields =
                currentPromotion.isSystem()
                        ? SYSTEM_UPDATE_FIELDS
                        : UPDATE_FIELDS;

        for (Map.Entry<String, Object> entry
                : request.entrySet()) {

            String field = entry.getKey();

            if (!allowedFields.contains(field)) {

                if (currentPromotion.isSystem()
                        && UPDATE_FIELDS.contains(field)) {

                    return "Khuyến mãi hệ thống chỉ được "
                            + "chỉnh sửa tên và mô tả.";
                }

                return "Không được cập nhật trường: "
                        + field;
            }

            String error =
                    validateField(
                            field,
                            entry.getValue()
                    );

            if (error != null) {

                return error;
            }
        }

        if (!currentPromotion.isSystem()) {

            String startDate =
                    request.containsKey(FIELD_START_DATE)
                            ? (String) request.get(FIELD_START_DATE)
                            : currentPromotion.getStartDate();

            String endDate =
                    request.containsKey(FIELD_END_DATE)
                            ? (String) request.get(FIELD_END_DATE)
                            : currentPromotion.getEndDate();

            String error =
                    validateDateRange(
                            startDate,
                            endDate
                    );

            if (error != null) {

                return error;
            }
        }

        if (matchesRequestedFields(
                currentPromotion,
                normalizeRequest(request)
        )) {

            return "Không có thông tin nào cần cập nhật.";
        }

        return null;
    }

    @Nullable
    public static String validateField(
            @Nullable String field,
            @Nullable Object value
    ) {
        if (field == null) {

            return "Trường dữ liệu không hợp lệ.";
        }

        switch (field) {

            case FIELD_NAME:

                if (!(value instanceof String)
                        || !isValidName((String) value)) {

                    return "Tên khuyến mãi phải có từ "
                            + MIN_NAME_LENGTH
                            + " đến "
                            + MAX_NAME_LENGTH
                            + " ký tự.";
                }

                return null;

            case FIELD_DESCRIPTION:

                if (value != null
                        && (!(value instanceof String)
                        || !isValidDescription((String) value))) {

                    return "Mô tả không hợp lệ hoặc vượt quá "
                            + MAX_DESCRIPTION_LENGTH
                            + " ký tự.";
                }

                return null;

            case FIELD_PROMOTION_TYPE:

                return TYPE_SEASONAL.equals(value)
                        ? null
                        : "Chỉ được tạo khuyến mãi theo mùa.";

            case FIELD_DISCOUNT_PERCENT:

                if (!(value instanceof Integer)
                        || !isValidDiscountPercent(
                        (Integer) value
                )) {

                    return "Phần trăm giảm giá phải là "
                            + "số nguyên từ 1 đến 100.";
                }

                return null;

            case FIELD_START_DATE:

                if (!(value instanceof String)
                        || !isValidDate((String) value)) {

                    return "Ngày bắt đầu không hợp lệ.";
                }

                return null;

            case FIELD_END_DATE:

                if (!(value instanceof String)
                        || !isValidDate((String) value)) {

                    return "Ngày kết thúc không hợp lệ.";
                }

                return null;

            case FIELD_STATUS:

                if (!(value instanceof String)
                        || !isValidStatus((String) value)) {

                    return "Trạng thái khuyến mãi không hợp lệ.";
                }

                return null;

            default:

                return "Trường dữ liệu không được hỗ trợ: "
                        + field;
        }
    }

    @Nullable
    public static String validateDateRange(
            @Nullable String startDate,
            @Nullable String endDate
    ) {
        if (!isValidDate(startDate)) {

            return "Vui lòng chọn ngày bắt đầu hợp lệ.";
        }

        if (!isValidDate(endDate)) {

            return "Vui lòng chọn ngày kết thúc hợp lệ.";
        }

        if (startDate.compareTo(endDate) > 0) {

            return "Ngày kết thúc không được "
                    + "trước ngày bắt đầu.";
        }

        return null;
    }

    public static boolean isValidPromotion(
            @Nullable PromotionResponse promotion
    ) {
        if (promotion == null
                || !isValidUuid(promotion.getId())
                || !isValidName(promotion.getName())
                || !isValidDescription(
                promotion.getDescription()
        )
                || !isValidPromotionType(
                promotion.getPromotionType()
        )
                || !isValidStatus(
                promotion.getStatus()
        )
                || !isValidDiscountPercent(
                promotion.getDiscountPercent()
        )) {

            return false;
        }

        if (!isValidTimestamp(promotion.getCreatedAt())
                || !isValidTimestamp(promotion.getUpdatedAt())) {

            return false;
        }

        if (promotion.isSeasonalPromotion()) {

            return validateDateRange(
                    promotion.getStartDate(),
                    promotion.getEndDate()
            ) == null;
        }

        if (!promotion.isSystem()) {

            return false;
        }

        return promotion.getStartDate() == null
                && promotion.getEndDate() == null;
    }

    public static boolean isValidPromotionList(
            @Nullable List<PromotionResponse> promotions
    ) {
        return isValidPromotionList(
                promotions,
                null,
                null
        );
    }

    private static boolean isValidPromotionList(
            @Nullable List<PromotionResponse> promotions,
            @Nullable String expectedType,
            @Nullable String expectedStatus
    ) {
        if (promotions == null) {

            return false;
        }

        Set<String> ids =
                new HashSet<>();

        for (PromotionResponse promotion : promotions) {

            if (!isValidPromotion(promotion)
                    || !ids.add(
                    normalizeId(
                            promotion.getId()
                    )
            )) {

                return false;
            }

            if (expectedType != null
                    && !expectedType.equals(
                    promotion.getPromotionType()
            )) {

                return false;
            }

            if (expectedStatus != null
                    && !expectedStatus.equals(
                    promotion.getStatus()
            )) {

                return false;
            }
        }

        return true;
    }

    public static boolean isValidName(
            @Nullable String name
    ) {
        if (name == null
                || containsNullCharacter(name)) {

            return false;
        }

        int length =
                normalizeText(name).length();

        return length >= MIN_NAME_LENGTH
                && length <= MAX_NAME_LENGTH;
    }

    public static boolean isValidDescription(
            @Nullable String description
    ) {
        return description == null
                || (!containsNullCharacter(description)
                && normalizeText(description).length()
                <= MAX_DESCRIPTION_LENGTH);
    }

    public static boolean isValidDiscountPercent(
            int discountPercent
    ) {
        return discountPercent >= MIN_DISCOUNT_PERCENT
                && discountPercent <= MAX_DISCOUNT_PERCENT;
    }

    public static boolean isValidPromotionType(
            @Nullable String promotionType
    ) {
        return TYPE_BIRTHDAY_DAY.equals(promotionType)
                || TYPE_BIRTH_MONTH.equals(promotionType)
                || TYPE_SEASONAL.equals(promotionType);
    }

    public static boolean isValidStatus(
            @Nullable String status
    ) {
        return STATUS_ACTIVE.equals(status)
                || STATUS_INACTIVE.equals(status);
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

    public static boolean isValidDate(
            @Nullable String value
    ) {
        if (value == null
                || !DATE_PATTERN.matcher(value).matches()) {

            return false;
        }

        int year =
                Integer.parseInt(
                        value.substring(0, 4)
                );

        int month =
                Integer.parseInt(
                        value.substring(5, 7)
                );

        int day =
                Integer.parseInt(
                        value.substring(8, 10)
                );

        if (year < 1 || month < 1 || month > 12) {

            return false;
        }

        int[] daysInMonth = {
                31, 28, 31, 30, 31, 30,
                31, 31, 30, 31, 30, 31
        };

        boolean leapYear =
                year % 400 == 0
                        || (year % 4 == 0
                        && year % 100 != 0);

        if (leapYear) {

            daysInMonth[1] = 29;
        }

        return day >= 1
                && day <= daysInMonth[month - 1];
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

    public static boolean canEditDiscountAndDates(
            @Nullable PromotionResponse promotion
    ) {
        return isValidPromotion(promotion)
                && !promotion.isSystem()
                && promotion.isSeasonalPromotion();
    }

    public static boolean canActivate(
            @Nullable PromotionResponse promotion
    ) {
        return isValidPromotion(promotion)
                && STATUS_INACTIVE.equals(
                promotion.getStatus()
        );
    }

    public static boolean canDeactivate(
            @Nullable PromotionResponse promotion
    ) {
        return isValidPromotion(promotion)
                && STATUS_ACTIVE.equals(
                promotion.getStatus()
        );
    }

    public static boolean hasConflictingChanges(
            @NonNull PromotionResponse originalPromotion,
            @NonNull PromotionResponse latestPromotion,
            @NonNull Map<String, Object> requestedChanges
    ) {
        if (!isValidPromotion(originalPromotion)
                || !isValidPromotion(latestPromotion)
                || !hasSamePromotionIdentity(
                originalPromotion,
                latestPromotion
        )) {

            return true;
        }

        Map<String, Object> normalizedChanges =
                normalizeRequest(requestedChanges);

        for (Map.Entry<String, Object> entry
                : normalizedChanges.entrySet()) {

            String field = entry.getKey();

            if (!UPDATE_FIELDS.contains(field)
                    && !FIELD_STATUS.equals(field)) {

                return true;
            }

            Object originalValue =
                    getFieldValue(
                            originalPromotion,
                            field
                    );

            Object latestValue =
                    getFieldValue(
                            latestPromotion,
                            field
                    );

            Object requestedValue =
                    entry.getValue();

            boolean changedOnServer =
                    !Objects.equals(
                            originalValue,
                            latestValue
                    );

            boolean alreadyMatchesRequest =
                    Objects.equals(
                            latestValue,
                            requestedValue
                    );

            if (changedOnServer
                    && !alreadyMatchesRequest) {

                return true;
            }
        }

        return false;
    }

    public static boolean hasSamePromotionIdentity(
            @Nullable PromotionResponse first,
            @Nullable PromotionResponse second
    ) {
        return first != null
                && second != null
                && sameId(
                first.getId(),
                second.getId()
        )
                && Objects.equals(
                first.getPromotionType(),
                second.getPromotionType()
        )
                && first.isSystem() == second.isSystem()
                && Objects.equals(
                first.getCreatedAt(),
                second.getCreatedAt()
        );
    }

    public static boolean matchesRequestedFields(
            @Nullable PromotionResponse promotion,
            @Nullable Map<String, Object> request
    ) {
        if (promotion == null || request == null) {

            return false;
        }

        Map<String, Object> normalizedRequest =
                normalizeRequest(request);

        for (Map.Entry<String, Object> entry
                : normalizedRequest.entrySet()) {

            String field = entry.getKey();

            if (!CREATE_FIELDS.contains(field)
                    && !FIELD_STATUS.equals(field)) {

                return false;
            }

            Object responseValue =
                    getFieldValue(
                            promotion,
                            field
                    );

            if (!Objects.equals(
                    responseValue,
                    entry.getValue()
            )) {

                return false;
            }
        }

        return true;
    }

    @Nullable
    public static Object getFieldValue(
            @NonNull PromotionResponse promotion,
            @Nullable String field
    ) {
        if (field == null) {

            return null;
        }

        switch (field) {

            case FIELD_NAME:

                return normalizeText(
                        promotion.getName()
                );

            case FIELD_DESCRIPTION:

                return normalizeText(
                        promotion.getDescription()
                );

            case FIELD_PROMOTION_TYPE:

                return promotion.getPromotionType();

            case FIELD_DISCOUNT_PERCENT:

                return promotion.getDiscountPercent();

            case FIELD_START_DATE:

                return promotion.getStartDate();

            case FIELD_END_DATE:

                return promotion.getEndDate();

            case FIELD_STATUS:

                return promotion.getStatus();

            default:

                return null;
        }
    }

    @NonNull
    public static String getFieldLabel(
            @Nullable String field
    ) {
        if (field == null) {

            return "Thông tin khuyến mãi";
        }

        switch (field) {

            case FIELD_NAME:

                return "Tên khuyến mãi";

            case FIELD_DESCRIPTION:

                return "Mô tả";

            case FIELD_PROMOTION_TYPE:

                return "Loại khuyến mãi";

            case FIELD_DISCOUNT_PERCENT:

                return "Phần trăm giảm giá";

            case FIELD_START_DATE:

                return "Ngày bắt đầu";

            case FIELD_END_DATE:

                return "Ngày kết thúc";

            case FIELD_STATUS:

                return "Trạng thái";

            default:

                return field;
        }
    }

    @NonNull
    public static String getTodayInVietnam() {

        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        "yyyy-MM-dd",
                        Locale.US
                );

        formatter.setTimeZone(
                VIETNAM_TIME_ZONE
        );

        return formatter.format(
                new Date()
        );
    }

    @NonNull
    public static String getEffectiveStatus(
            @Nullable PromotionResponse promotion
    ) {
        return getEffectiveStatus(
                promotion,
                getTodayInVietnam()
        );
    }

    @NonNull
    public static String getEffectiveStatus(
            @Nullable PromotionResponse promotion,
            @Nullable String referenceDate
    ) {
        if (!isValidPromotion(promotion)
                || !isValidDate(referenceDate)) {

            return EFFECTIVE_UNKNOWN;
        }

        if (STATUS_INACTIVE.equals(
                promotion.getStatus()
        )) {

            return EFFECTIVE_INACTIVE;
        }

        if (promotion.isBirthdayDayPromotion()
                || promotion.isBirthMonthPromotion()) {

            return EFFECTIVE_CONDITIONAL;
        }

        if (promotion.isSeasonalPromotion()) {

            if (referenceDate.compareTo(
                    promotion.getStartDate()
            ) < 0) {

                return EFFECTIVE_UPCOMING;
            }

            if (referenceDate.compareTo(
                    promotion.getEndDate()
            ) > 0) {

                return EFFECTIVE_EXPIRED;
            }

            return EFFECTIVE_ACTIVE;
        }

        return EFFECTIVE_UNKNOWN;
    }

    @NonNull
    public static String getEffectiveStatusLabel(
            @Nullable PromotionResponse promotion
    ) {
        String effectiveStatus =
                getEffectiveStatus(promotion);

        switch (effectiveStatus) {

            case EFFECTIVE_ACTIVE:

                return "Đang áp dụng";

            case EFFECTIVE_INACTIVE:

                return "Ngừng kích hoạt";

            case EFFECTIVE_UPCOMING:

                return "Sắp diễn ra";

            case EFFECTIVE_EXPIRED:

                return "Đã hết hạn";

            case EFFECTIVE_CONDITIONAL:

                return "Áp dụng theo ngày sinh";

            default:

                return "Chưa xác định";
        }
    }

    @NonNull
    public static String getStatusLabel(
            @Nullable String status
    ) {
        if (STATUS_ACTIVE.equals(status)) {

            return "Đang kích hoạt";
        }

        if (STATUS_INACTIVE.equals(status)) {

            return "Ngừng kích hoạt";
        }

        return "Chưa xác định";
    }

    @NonNull
    public static String getPromotionTypeLabel(
            @Nullable String promotionType
    ) {
        if (TYPE_BIRTHDAY_DAY.equals(promotionType)) {

            return "Ưu đãi ngày sinh nhật";
        }

        if (TYPE_BIRTH_MONTH.equals(promotionType)) {

            return "Ưu đãi tháng sinh";
        }

        if (TYPE_SEASONAL.equals(promotionType)) {

            return "Ưu đãi theo mùa";
        }

        return "Chưa xác định";
    }

    @NonNull
    private static Map<String, Object> normalizeRequest(
            @NonNull Map<String, Object> request
    ) {
        Map<String, Object> normalized =
                new LinkedHashMap<>();

        for (Map.Entry<String, Object> entry
                : request.entrySet()) {

            String field = entry.getKey();

            Object value = entry.getValue();

            if (FIELD_DESCRIPTION.equals(field)
                    && value == null) {

                normalized.put(
                        field,
                        ""
                );

            } else if ((FIELD_NAME.equals(field)
                    || FIELD_DESCRIPTION.equals(field))
                    && value instanceof String
                    && !containsNullCharacter((String) value)) {

                normalized.put(
                        field,
                        normalizeText((String) value)
                );

            } else {

                normalized.put(
                        field,
                        value
                );
            }
        }

        return normalized;
    }

    private static <T> void execute(
            @NonNull Context context,
            @NonNull RequestFactory<T> factory,
            @NonNull ResponseValidator<T> validator,
            boolean mutation,
            int expectedStatusCode,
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

            PromotionApi api =
                    RetrofitClient
                            .getAuthenticatedInstance(
                                    session.context
                            )
                            .create(PromotionApi.class);

            call = factory.create(api);

            call.request();

        } catch (RuntimeException exception) {

            callback.onError(
                    "Không thể khởi tạo yêu cầu khuyến mãi."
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

                                dispatchUncertainResult(
                                        mutation,
                                        SESSION_ERROR,
                                        callback
                                );

                                return;
                            }

                            if (call.isCanceled()) {

                                closeErrorBody(response);

                                dispatchUncertainResult(
                                        mutation,
                                        "Yêu cầu đã bị hủy.",
                                        callback
                                );

                                return;
                            }

                            if (!response.isSuccessful()) {

                                int statusCode =
                                        response.code();

                                String message =
                                        getHttpErrorMessage(
                                                response
                                        );

                                if (mutation
                                        && !isDefiniteRejection(
                                        statusCode
                                )) {

                                    callback.onUnknownResult(
                                            message
                                                    + "\n\n"
                                                    + UNKNOWN_RESULT_ERROR
                                    );

                                } else {

                                    callback.onError(message);
                                }

                                return;
                            }

                            if (response.code()
                                    != expectedStatusCode) {

                                dispatchUncertainResult(
                                        mutation,
                                        "Mã phản hồi Backend "
                                                + "không đúng dự kiến.",
                                        callback
                                );

                                return;
                            }

                            ApiResponse<T> body =
                                    response.body();

                            if (body == null) {

                                dispatchUncertainResult(
                                        mutation,
                                        "Backend không trả về dữ liệu.",
                                        callback
                                );

                                return;
                            }

                            if (!body.isSuccess()) {

                                dispatchUncertainResult(
                                        mutation,
                                        translateMessage(
                                                body.getMessage(),
                                                "Yêu cầu không thành công."
                                        ),
                                        callback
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

                                dispatchUncertainResult(
                                        mutation,
                                        "Dữ liệu khuyến mãi "
                                                + "không hợp lệ hoặc "
                                                + "không khớp yêu cầu.",
                                        callback
                                );

                                return;
                            }

                            if (!session.isCurrent()) {

                                dispatchUncertainResult(
                                        mutation,
                                        SESSION_ERROR,
                                        callback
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
                            String message;

                            if (!session.isCurrent()) {

                                message = SESSION_ERROR;

                            } else if (call.isCanceled()) {

                                message = "Yêu cầu đã bị hủy.";

                            } else {

                                message =
                                        getFailureMessage(
                                                throwable
                                        );
                            }

                            dispatchUncertainResult(
                                    mutation,
                                    message,
                                    callback
                            );
                        }
                    }
            );

        } catch (RuntimeException exception) {

            dispatchUncertainResult(
                    mutation,
                    "Không thể thực hiện yêu cầu khuyến mãi.",
                    callback
            );
        }
    }

    private static boolean isDefiniteRejection(
            int statusCode
    ) {
        return statusCode == 400
                || statusCode == 401
                || statusCode == 403
                || statusCode == 404
                || statusCode == 405
                || statusCode == 409
                || statusCode == 422;
    }

    private static <T> void dispatchUncertainResult(
            boolean mutation,
            @NonNull String message,
            @NonNull ResultCallback<T> callback
    ) {
        if (mutation) {

            callback.onUnknownResult(
                    message
                            + "\n\n"
                            + UNKNOWN_RESULT_ERROR
            );

        } else {

            callback.onError(message);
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

                return translateMessage(
                        backendMessage,
                        "Dữ liệu khuyến mãi không hợp lệ."
                );

            case 401:

                return "Phiên đăng nhập không còn hợp lệ. "
                        + "Vui lòng đăng nhập lại.";

            case 403:

                return "Tài khoản không có quyền "
                        + "quản lý khuyến mãi.";

            case 404:

                return "Không tìm thấy khuyến mãi.";

            case 409:

                return translateMessage(
                        backendMessage,
                        "Không thể thay đổi khuyến mãi "
                                + "do xung đột nghiệp vụ. "
                                + "Vui lòng kiểm tra lại dữ liệu."
                );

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

                return translateMessage(
                        backendMessage,
                        "Yêu cầu khuyến mãi không thành công "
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

                default:

                    return "Không thể làm mới "
                            + "phiên đăng nhập.";
            }
        }

        if (throwable instanceof IOException) {

            return "Không thể kết nối Backend. "
                    + "Vui lòng kiểm tra mạng và máy chủ.";
        }

        return "Đã xảy ra lỗi khi xử lý "
                + "dữ liệu khuyến mãi.";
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
                    ).trim();

            JSONArray errors =
                    json.optJSONArray("errors");

            if (errors != null
                    && errors.length() > 0) {

                List<String> validationMessages =
                        new ArrayList<>();

                for (int index = 0;
                     index < errors.length();
                     index++) {

                    JSONObject error =
                            errors.optJSONObject(index);

                    if (error == null) {
                        continue;
                    }

                    String field =
                            error.optString(
                                    "field",
                                    ""
                            );

                    String errorMessage =
                            error.optString(
                                    "message",
                                    ""
                            );

                    if (!errorMessage.trim().isEmpty()) {

                        String translated =
                                translateMessage(
                                        errorMessage,
                                        "Dữ liệu không hợp lệ."
                                );

                        validationMessages.add(
                                field.isEmpty()
                                        ? translated
                                        : getFieldLabel(field)
                                          + ": "
                                          + translated
                        );
                    }
                }

                if (!validationMessages.isEmpty()) {

                    StringBuilder result =
                            new StringBuilder();

                    for (String validationMessage
                            : validationMessages) {

                        if (result.length() > 0) {

                            result.append("\n");
                        }

                        result.append("• ")
                                .append(
                                        validationMessage
                                );
                    }

                    return result.toString();
                }
            }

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
        ResponseBody errorBody =
                response.errorBody();

        if (errorBody != null) {

            errorBody.close();
        }
    }

    @NonNull
    private static String translateMessage(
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

            case "Validation failed":

                return "Dữ liệu khuyến mãi không hợp lệ.";

            case "Name must contain between 2 and 100 characters":
            case "Promotion name must contain 2 to 100 characters":

                return "Phải có từ 2 đến 100 ký tự.";

            case "Description must be a string with at most 1000 characters":
            case "Promotion description is invalid":

                return "Mô tả không hợp lệ hoặc "
                        + "vượt quá 1.000 ký tự.";

            case "Discount percent must be an integer from 1 to 100":

                return "Phải là số nguyên từ 1 đến 100.";

            case "Only SEASONAL promotions can be created manually":
            case "Only seasonal promotions can be created manually":

                return "Chỉ được tạo khuyến mãi theo mùa.";

            case "Start date must be a valid date in YYYY-MM-DD format":

                return "Ngày bắt đầu không hợp lệ.";

            case "End date must be a valid date in YYYY-MM-DD format":

                return "Ngày kết thúc không hợp lệ.";

            case "Promotion dates are invalid":

                return "Khoảng thời gian khuyến mãi không hợp lệ.";

            case "End date must not be earlier than start date":

                return "Ngày kết thúc không được "
                        + "trước ngày bắt đầu.";

            case "At least one field is required":
            case "At least one update field is required":

                return "Không có thông tin nào cần cập nhật.";

            case "Field is not allowed":

                return "Không được phép cập nhật.";

            case "Promotion not found":

                return "Không tìm thấy khuyến mãi.";

            case "A valid promotion ID is required":

                return "Mã khuyến mãi không hợp lệ.";

            case "Status must be ACTIVE or INACTIVE":
            case "Invalid promotion status":

                return "Trạng thái khuyến mãi không hợp lệ.";

            case "Cannot change promotions while unfinished bookings would receive a different discount":

                return "Không thể thay đổi khuyến mãi vì "
                        + "thao tác này sẽ làm thay đổi mức giảm giá "
                        + "của một hoặc nhiều lịch hẹn "
                        + "chưa hoàn thành. "
                        + "Vui lòng kiểm tra các lịch hẹn liên quan.";

            case "Cannot verify promotion impact on an existing booking":

                return "Hệ thống chưa thể xác minh "
                        + "ảnh hưởng của khuyến mãi "
                        + "đối với lịch hẹn hiện có.";

            case "Authentication required":

                return "Vui lòng đăng nhập để tiếp tục.";

            default:

                return normalized;
        }
    }

    @Nullable
    private static String normalizeFilter(
            @Nullable String value
    ) {
        String normalized =
                normalizeText(value)
                        .toUpperCase(Locale.ROOT);

        if (normalized.isEmpty()
                || "ALL".equals(normalized)) {

            return null;
        }

        return normalized;
    }

    @Nullable
    private static String normalizeSearch(
            @Nullable String value
    ) {
        String normalized =
                normalizeText(value);

        return normalized.isEmpty()
                ? null
                : normalized;
    }

    @NonNull
    public static String normalizeId(
            @NonNull String value
    ) {
        return value.toLowerCase(
                Locale.ROOT
        );
    }

    @NonNull
    private static String normalizeText(
            @Nullable String value
    ) {
        if (value == null) {

            return "";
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

        return value.substring(
                start,
                end
        );
    }

    private static boolean isTrimCharacter(
            char character
    ) {
        return character == '\u0009'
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

    private static boolean containsNullCharacter(
            @Nullable String value
    ) {
        return value != null
                && value.indexOf('\0') >= 0;
    }
}