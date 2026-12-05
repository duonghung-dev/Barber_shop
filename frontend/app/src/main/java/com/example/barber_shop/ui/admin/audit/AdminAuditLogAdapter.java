package com.example.barber_shop.ui.admin.audit;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.barber_shop.R;
import com.example.barber_shop.data.remote.dto.response.AuditLogResponse;
import com.example.barber_shop.data.repository.AdminAuditLogRemoteRepository;
import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public final class AdminAuditLogAdapter
        extends ListAdapter<
        AuditLogResponse,
        AdminAuditLogAdapter.AuditLogViewHolder> {

    private final OnAuditLogClickListener clickListener;

    private boolean interactionEnabled = true;

    public interface OnAuditLogClickListener {

        void onAuditLogClick(
                @NonNull AuditLogResponse auditLog
        );
    }

    private static final DiffUtil.ItemCallback<AuditLogResponse>
            DIFF_CALLBACK =
            new DiffUtil.ItemCallback<AuditLogResponse>() {

                @Override
                public boolean areItemsTheSame(
                        @NonNull AuditLogResponse oldItem,
                        @NonNull AuditLogResponse newItem
                ) {
                    return AdminAuditLogRemoteRepository.sameId(
                            oldItem.getId(),
                            newItem.getId()
                    );
                }

                @Override
                public boolean areContentsTheSame(
                        @NonNull AuditLogResponse oldItem,
                        @NonNull AuditLogResponse newItem
                ) {
                    return Objects.equals(
                            oldItem.getActorUserId(),
                            newItem.getActorUserId()
                    )
                            && Objects.equals(
                            oldItem.getActorName(),
                            newItem.getActorName()
                    )
                            && Objects.equals(
                            oldItem.getActorRole(),
                            newItem.getActorRole()
                    )
                            && Objects.equals(
                            oldItem.getAction(),
                            newItem.getAction()
                    )
                            && Objects.equals(
                            oldItem.getEntityType(),
                            newItem.getEntityType()
                    )
                            && Objects.equals(
                            oldItem.getEntityId(),
                            newItem.getEntityId()
                    )
                            && Objects.equals(
                            oldItem.getCreatedAt(),
                            newItem.getCreatedAt()
                    );
                }
            };

    public AdminAuditLogAdapter(
            @NonNull OnAuditLogClickListener clickListener
    ) {
        super(DIFF_CALLBACK);

        this.clickListener =
                Objects.requireNonNull(clickListener);
    }

    @NonNull
    @Override
    public AuditLogViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        View itemView =
                LayoutInflater.from(
                        parent.getContext()
                ).inflate(
                        R.layout.item_admin_audit_log,
                        parent,
                        false
                );

        return new AuditLogViewHolder(itemView);
    }

    @Override
    public void onBindViewHolder(
            @NonNull AuditLogViewHolder holder,
            int position
    ) {
        AuditLogResponse auditLog =
                getItem(position);

        holder.bind(auditLog);

        holder.itemView.setOnClickListener(
                v -> dispatchAuditLogClick(holder)
        );

        holder.setInteractionEnabled(
                interactionEnabled
        );
    }

    private void dispatchAuditLogClick(
            @NonNull AuditLogViewHolder holder
    ) {
        if (!interactionEnabled) {

            return;
        }

        int position =
                holder.getBindingAdapterPosition();

        if (position == RecyclerView.NO_POSITION
                || position < 0
                || position >= getItemCount()) {

            return;
        }

        AuditLogResponse auditLog =
                getItem(position);

        if (!AdminAuditLogRemoteRepository
                .isValidAuditLog(auditLog)) {

            return;
        }

        clickListener.onAuditLogClick(auditLog);
    }

    @Override
    public void onViewRecycled(
            @NonNull AuditLogViewHolder holder
    ) {
        holder.itemView.setOnClickListener(null);

        holder.setInteractionEnabled(false);

        super.onViewRecycled(holder);
    }

    public void updateAuditLogs(
            @Nullable List<AuditLogResponse> auditLogs
    ) {
        updateAuditLogs(
                auditLogs,
                null
        );
    }

    public void updateAuditLogs(
            @Nullable List<AuditLogResponse> auditLogs,
            @Nullable Runnable commitCallback
    ) {
        List<AuditLogResponse> newList =
                new ArrayList<>();

        Set<String> usedIds =
                new HashSet<>();

        if (auditLogs != null) {

            for (AuditLogResponse auditLog : auditLogs) {

                if (!AdminAuditLogRemoteRepository
                        .isValidAuditLog(auditLog)) {

                    throw new IllegalArgumentException(
                            "Dữ liệu nhật ký hoạt động không hợp lệ."
                    );
                }

                String normalizedId =
                        AdminAuditLogRemoteRepository
                                .normalizeId(
                                        auditLog.getId()
                                );

                if (!usedIds.add(normalizedId)) {

                    throw new IllegalArgumentException(
                            "Danh sách chứa UUID nhật ký trùng lặp."
                    );
                }

                newList.add(auditLog);
            }
        }

        submitList(
                newList,
                commitCallback
        );
    }

    public void clearAuditLogs() {

        submitList(
                Collections.emptyList()
        );
    }

    public void setInteractionEnabled(
            boolean enabled
    ) {
        if (interactionEnabled == enabled) {

            return;
        }

        interactionEnabled = enabled;

        if (getItemCount() > 0) {

            notifyItemRangeChanged(
                    0,
                    getItemCount()
            );
        }
    }

    public boolean isInteractionEnabled() {

        return interactionEnabled;
    }

    public boolean isEmpty() {

        return getItemCount() == 0;
    }

    @NonNull
    public static String getActionLabel(
            @Nullable String action
    ) {
        if (action == null
                || action.trim().isEmpty()) {

            return "Chưa xác định hành động";
        }

        switch (action) {

            case "USER_REGISTERED":

                return "Đăng ký tài khoản";

            case "LOGIN_SUCCESS":

                return "Đăng nhập thành công";

            case "LOGIN_FAILED":

                return "Đăng nhập thất bại";

            case "USER_PROFILE_UPDATED":

                return "Cập nhật hồ sơ người dùng";

            case "USER_STATUS_CHANGED":

                return "Thay đổi trạng thái tài khoản";

            case "PASSWORD_CHANGED":

                return "Đổi mật khẩu";

            case "PASSWORD_RESET":

                return "Đặt lại mật khẩu";

            case "BRANCH_CREATED":

                return "Tạo chi nhánh";

            case "BRANCH_UPDATED":

                return "Cập nhật chi nhánh";

            case "BRANCH_STATUS_CHANGED":

                return "Thay đổi trạng thái chi nhánh";

            case "BARBER_CREATED":

                return "Thêm Barber";

            case "BARBER_UPDATED":

                return "Cập nhật thông tin Barber";

            case "BARBER_STATUS_CHANGED":

                return "Thay đổi trạng thái Barber";

            case "BARBER_ACCOUNT_CREATED":

                return "Tạo tài khoản Barber";

            case "BARBER_SERVICE_ADDED":

                return "Phân công dịch vụ cho Barber";

            case "BARBER_SERVICE_REMOVED":

                return "Gỡ phân công dịch vụ của Barber";

            case "SERVICE_CREATED":

                return "Tạo dịch vụ";

            case "SERVICE_UPDATED":

                return "Cập nhật dịch vụ";

            case "SERVICE_STATUS_CHANGED":

                return "Thay đổi trạng thái dịch vụ";

            case "WEEKLY_SCHEDULE_UPDATED":

                return "Cập nhật lịch làm việc tuần";

            case "TIME_OFF_CREATED":

                return "Tạo thời gian nghỉ";

            case "TIME_OFF_DELETED":

                return "Xóa thời gian nghỉ";

            case "BOOKING_CREATED":

                return "Tạo lịch hẹn";

            case "BOOKING_CONFIRMED":

                return "Xác nhận lịch hẹn";

            case "BOOKING_STATUS_CHANGED":

                return "Thay đổi trạng thái lịch hẹn";

            case "BOOKING_CANCELLED":

                return "Hủy lịch hẹn";

            case "BOOKING_RESCHEDULED":

                return "Thay đổi thời gian lịch hẹn";

            case "RESCHEDULE_REQUEST_CREATED":

                return "Tạo đề xuất đổi lịch";

            case "RESCHEDULE_REQUEST_ACCEPTED":

                return "Chấp nhận đề xuất đổi lịch";

            case "RESCHEDULE_REQUEST_REJECTED":

                return "Từ chối đề xuất đổi lịch";

            case "RESCHEDULE_REQUEST_CANCELLED":

                return "Hủy đề xuất đổi lịch";

            case "REVIEW_CREATED":

                return "Tạo đánh giá";

            case "REVIEW_MODERATED":

                return "Kiểm duyệt đánh giá";

            case "PROMOTION_CREATED":

                return "Tạo khuyến mãi";

            case "PROMOTION_UPDATED":

                return "Cập nhật khuyến mãi";

            case "PROMOTION_STATUS_CHANGED":

                return "Thay đổi trạng thái khuyến mãi";

            case "SALON_SETTINGS_UPDATED":

                return "Cập nhật thiết lập Salon";

            default:

                return action;
        }
    }

    @NonNull
    public static String getRoleCode(
            @Nullable String role
    ) {
        return displayText(
                role,
                "Chưa xác định"
        );
    }

    @NonNull
    public static String getFullRoleLabel(
            @Nullable String role
    ) {
        if (AuditLogResponse.ROLE_ADMIN.equals(role)) {

            return "Quản trị viên (ADMIN)";
        }

        if (AuditLogResponse.ROLE_BARBER.equals(role)) {

            return "Barber (BARBER)";
        }

        if (AuditLogResponse.ROLE_CUSTOMER.equals(role)) {

            return "Khách hàng (CUSTOMER)";
        }

        return displayText(
                role,
                "Chưa xác định"
        );
    }

    public static int getRoleColorResource(
            @Nullable String role
    ) {
        if (AuditLogResponse.ROLE_ADMIN.equals(role)) {

            return R.color.primary_dark;
        }

        if (AuditLogResponse.ROLE_BARBER.equals(role)) {

            return R.color.status_confirmed;
        }

        if (AuditLogResponse.ROLE_CUSTOMER.equals(role)) {

            return R.color.status_completed;
        }

        return R.color.text_secondary;
    }

    public static void bindRoleAppearance(
            @NonNull MaterialCardView card,
            @NonNull TextView textView,
            @Nullable String role
    ) {
        Context context =
                card.getContext();

        int textColor =
                ContextCompat.getColor(
                        context,
                        getRoleColorResource(role)
                );

        int surfaceColor =
                ContextCompat.getColor(
                        context,
                        R.color.surface
                );

        int backgroundColor =
                ColorUtils.blendARGB(
                        surfaceColor,
                        textColor,
                        0.12f
                );

        textView.setText(
                getRoleCode(role)
        );

        textView.setTextColor(
                textColor
        );

        card.setCardBackgroundColor(
                backgroundColor
        );
    }

    public static int getEntityIconResource(
            @Nullable String entityType
    ) {
        if (entityType == null) {

            return android.R.drawable
                    .ic_menu_recent_history;
        }

        switch (entityType) {

            case AuditLogResponse.ENTITY_USERS:

            case AuditLogResponse.ENTITY_BARBERS:

                return android.R.drawable
                        .ic_menu_myplaces;

            case AuditLogResponse.ENTITY_BRANCHES:

                return android.R.drawable
                        .ic_menu_mapmode;

            case AuditLogResponse.ENTITY_SERVICES:

            case AuditLogResponse.ENTITY_BARBER_SERVICES:

                return android.R.drawable
                        .ic_menu_agenda;

            case AuditLogResponse.ENTITY_WEEKLY_SCHEDULES:

            case AuditLogResponse.ENTITY_WORKING_DAYS:

            case AuditLogResponse.ENTITY_WORKING_SHIFTS:

            case AuditLogResponse.ENTITY_TIME_OFF:

            case AuditLogResponse.ENTITY_BOOKINGS:

            case AuditLogResponse.ENTITY_RESCHEDULE_REQUESTS:

                return android.R.drawable
                        .ic_menu_today;

            case AuditLogResponse.ENTITY_PROMOTIONS:

                return android.R.drawable
                        .ic_menu_agenda;

            case AuditLogResponse.ENTITY_REVIEWS:

                return android.R.drawable
                        .ic_menu_edit;

            case AuditLogResponse.ENTITY_SALON_SETTINGS:

                return android.R.drawable
                        .ic_menu_manage;

            default:

                return android.R.drawable
                        .ic_menu_recent_history;
        }
    }

    public static void bindEntityIcon(
            @NonNull ImageView imageView,
            @Nullable String entityType
    ) {
        imageView.setImageResource(
                getEntityIconResource(entityType)
        );

        imageView.setColorFilter(
                ContextCompat.getColor(
                        imageView.getContext(),
                        R.color.primary_dark
                )
        );
    }

    @NonNull
    public static String displayText(
            @Nullable String value,
            @NonNull String fallback
    ) {
        if (value == null
                || value.trim().isEmpty()) {

            return fallback;
        }

        return value.trim();
    }

    static final class AuditLogViewHolder
            extends RecyclerView.ViewHolder {

        private final MaterialCardView cardIcon;

        private final ImageView imgIcon;

        private final TextView txtActionLabel;

        private final TextView txtActionCode;

        private final MaterialCardView cardActorRole;

        private final TextView txtActorRole;

        private final TextView txtActorName;

        private final TextView txtEntityTypeLabel;

        private final TextView txtEntityTypeCode;

        private final TextView txtEntityId;

        private final TextView txtCreatedAt;

        private final TextView txtViewDetail;

        private AuditLogViewHolder(
                @NonNull View itemView
        ) {
            super(itemView);

            cardIcon =
                    itemView.findViewById(
                            R.id.cardAdminAuditLogIcon
                    );

            imgIcon =
                    itemView.findViewById(
                            R.id.imgAdminAuditLogIcon
                    );

            txtActionLabel =
                    itemView.findViewById(
                            R.id.txtAdminAuditLogActionLabel
                    );

            txtActionCode =
                    itemView.findViewById(
                            R.id.txtAdminAuditLogActionCode
                    );

            cardActorRole =
                    itemView.findViewById(
                            R.id.cardAdminAuditLogActorRole
                    );

            txtActorRole =
                    itemView.findViewById(
                            R.id.txtAdminAuditLogActorRole
                    );

            txtActorName =
                    itemView.findViewById(
                            R.id.txtAdminAuditLogActorName
                    );

            txtEntityTypeLabel =
                    itemView.findViewById(
                            R.id.txtAdminAuditLogEntityTypeLabel
                    );

            txtEntityTypeCode =
                    itemView.findViewById(
                            R.id.txtAdminAuditLogEntityTypeCode
                    );

            txtEntityId =
                    itemView.findViewById(
                            R.id.txtAdminAuditLogEntityId
                    );

            txtCreatedAt =
                    itemView.findViewById(
                            R.id.txtAdminAuditLogCreatedAt
                    );

            txtViewDetail =
                    itemView.findViewById(
                            R.id.txtAdminAuditLogViewDetail
                    );
        }

        private void bind(
                @NonNull AuditLogResponse auditLog
        ) {
            bindAction(auditLog);

            bindActor(auditLog);

            bindEntity(auditLog);

            bindCreatedAt(auditLog);

            txtViewDetail.setText(
                    "Xem chi tiết ›"
            );
        }

        private void bindAction(
                @NonNull AuditLogResponse auditLog
        ) {
            String action =
                    auditLog.getAction();

            txtActionLabel.setText(
                    getActionLabel(action)
            );

            txtActionCode.setText(
                    displayText(
                            action,
                            "—"
                    )
            );

            cardIcon.setCardBackgroundColor(
                    ContextCompat.getColor(
                            itemView.getContext(),
                            R.color.primary_light
                    )
            );

            bindEntityIcon(
                    imgIcon,
                    auditLog.getEntityType()
            );
        }

        private void bindActor(
                @NonNull AuditLogResponse auditLog
        ) {
            txtActorName.setText(
                    auditLog.getActorDisplayName()
            );

            bindRoleAppearance(
                    cardActorRole,
                    txtActorRole,
                    auditLog.getActorRole()
            );
        }

        private void bindEntity(
                @NonNull AuditLogResponse auditLog
        ) {
            String entityType =
                    auditLog.getEntityType();

            txtEntityTypeLabel.setText(
                    AdminAuditLogRemoteRepository
                            .getEntityTypeLabel(
                                    entityType
                            )
            );

            txtEntityTypeCode.setText(
                    displayText(
                            entityType,
                            "—"
                    )
            );

            txtEntityId.setText(
                    "UUID: "
                            + displayText(
                            auditLog.getEntityId(),
                            "Không có thông tin"
                    )
            );
        }

        private void bindCreatedAt(
                @NonNull AuditLogResponse auditLog
        ) {
            txtCreatedAt.setText(
                    AdminAuditLogRemoteRepository
                            .formatDateTime(
                                    auditLog.getCreatedAt()
                            )
            );
        }

        private void setInteractionEnabled(
                boolean enabled
        ) {
            itemView.setEnabled(enabled);

            itemView.setClickable(enabled);

            itemView.setFocusable(enabled);

            txtViewDetail.setEnabled(enabled);

            txtViewDetail.setAlpha(
                    enabled ? 1.0f : 0.5f
            );
        }
    }
}