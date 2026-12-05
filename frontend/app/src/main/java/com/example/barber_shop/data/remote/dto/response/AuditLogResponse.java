package com.example.barber_shop.data.remote.dto.response;

import com.google.gson.JsonElement;
import com.google.gson.annotations.SerializedName;

public class AuditLogResponse {

    public static final String ROLE_ADMIN = "ADMIN";
    public static final String ROLE_BARBER = "BARBER";
    public static final String ROLE_CUSTOMER = "CUSTOMER";

    public static final String ENTITY_USERS = "users";
    public static final String ENTITY_BRANCHES = "branches";
    public static final String ENTITY_SERVICES = "services";
    public static final String ENTITY_BARBERS = "barbers";
    public static final String ENTITY_BARBER_SERVICES = "barber_services";

    public static final String ENTITY_WEEKLY_SCHEDULES =
            "barber_weekly_schedules";

    public static final String ENTITY_WORKING_DAYS =
            "barber_working_days";

    public static final String ENTITY_WORKING_SHIFTS =
            "barber_working_shifts";

    public static final String ENTITY_TIME_OFF =
            "barber_time_off";

    public static final String ENTITY_PROMOTIONS =
            "promotions";

    public static final String ENTITY_BOOKINGS =
            "bookings";

    public static final String ENTITY_RESCHEDULE_REQUESTS =
            "reschedule_requests";

    public static final String ENTITY_REVIEWS =
            "reviews";

    public static final String ENTITY_SALON_SETTINGS =
            "salon_settings";

    @SerializedName("id")
    private String id;

    @SerializedName("actorUserId")
    private String actorUserId;

    @SerializedName("actorName")
    private String actorName;

    @SerializedName("actorRole")
    private String actorRole;

    @SerializedName("action")
    private String action;

    @SerializedName("entityType")
    private String entityType;

    @SerializedName("entityId")
    private String entityId;

    @SerializedName("requestId")
    private String requestId;

    @SerializedName("ipAddress")
    private String ipAddress;

    @SerializedName("beforeData")
    private JsonElement beforeData;

    @SerializedName("afterData")
    private JsonElement afterData;

    @SerializedName("createdAt")
    private String createdAt;

    public String getId() {
        return id;
    }

    public String getActorUserId() {
        return actorUserId;
    }

    public String getActorName() {
        return actorName;
    }

    public String getActorRole() {
        return actorRole;
    }

    public String getAction() {
        return action;
    }

    public String getEntityType() {
        return entityType;
    }

    public String getEntityId() {
        return entityId;
    }

    public String getRequestId() {
        return requestId;
    }

    public String getIpAddress() {
        return ipAddress;
    }

    public JsonElement getBeforeData() {
        return beforeData == null
                ? null
                : beforeData.deepCopy();
    }

    public JsonElement getAfterData() {
        return afterData == null
                ? null
                : afterData.deepCopy();
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public boolean hasActorUserId() {
        return hasText(actorUserId);
    }

    public boolean hasActorName() {
        return hasText(actorName);
    }

    public boolean hasActorRole() {
        return hasText(actorRole);
    }

    public boolean hasEntityId() {
        return hasText(entityId);
    }

    public boolean hasRequestId() {
        return hasText(requestId);
    }

    public boolean hasIpAddress() {
        return hasText(ipAddress);
    }

    public boolean hasBeforeData() {
        return beforeData != null
                && !beforeData.isJsonNull();
    }

    public boolean hasAfterData() {
        return afterData != null
                && !afterData.isJsonNull();
    }

    public boolean hasSnapshotData() {
        return hasBeforeData() || hasAfterData();
    }

    public boolean isAdminActor() {
        return ROLE_ADMIN.equals(actorRole);
    }

    public boolean isBarberActor() {
        return ROLE_BARBER.equals(actorRole);
    }

    public boolean isCustomerActor() {
        return ROLE_CUSTOMER.equals(actorRole);
    }

    public String getActorDisplayName() {
        if (hasActorName()) {
            return actorName.trim();
        }

        if (hasActorUserId()) {
            return "Không có thông tin tên người dùng";
        }

        return "Không xác định người thực hiện";
    }

    public String getActorRoleLabel() {
        if (isAdminActor()) {
            return "Quản trị viên";
        }

        if (isBarberActor()) {
            return "Barber";
        }

        if (isCustomerActor()) {
            return "Khách hàng";
        }

        return "Chưa xác định";
    }

    public String getEntityTypeLabel() {
        if (entityType == null) {
            return "Chưa xác định";
        }

        switch (entityType) {

            case ENTITY_USERS:
                return "Tài khoản người dùng";

            case ENTITY_BRANCHES:
                return "Chi nhánh";

            case ENTITY_SERVICES:
                return "Dịch vụ";

            case ENTITY_BARBERS:
                return "Barber";

            case ENTITY_BARBER_SERVICES:
                return "Phân công dịch vụ";

            case ENTITY_WEEKLY_SCHEDULES:
                return "Lịch làm việc tuần";

            case ENTITY_WORKING_DAYS:
                return "Ngày làm việc";

            case ENTITY_WORKING_SHIFTS:
                return "Ca làm việc";

            case ENTITY_TIME_OFF:
                return "Yêu cầu nghỉ";

            case ENTITY_PROMOTIONS:
                return "Khuyến mãi";

            case ENTITY_BOOKINGS:
                return "Lịch hẹn";

            case ENTITY_RESCHEDULE_REQUESTS:
                return "Đề xuất đổi lịch";

            case ENTITY_REVIEWS:
                return "Đánh giá";

            case ENTITY_SALON_SETTINGS:
                return "Thiết lập Salon";

            default:
                return entityType;
        }
    }

    private static boolean hasText(String value) {
        return value != null
                && !value.trim().isEmpty();
    }
}