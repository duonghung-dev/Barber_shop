package com.example.barber_shop.ui.admin.notification;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.barber_shop.R;
import com.example.barber_shop.data.remote.dto.response.NotificationResponse;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.TimeZone;

public final class AdminNotificationAdapter
        extends ListAdapter<
        NotificationResponse,
        AdminNotificationAdapter.NotificationViewHolder> {

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private static final TimeZone VIETNAM_TIME_ZONE =
            TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    public interface OnNotificationActionListener {

        void onNotificationClick(
                @NonNull NotificationResponse notification
        );

        void onOpenRelatedClick(
                @NonNull NotificationResponse notification
        );

        boolean canOpenRelated(
                @NonNull NotificationResponse notification
        );
    }

    private static final DiffUtil.ItemCallback<NotificationResponse>
            DIFF_CALLBACK =
            new DiffUtil.ItemCallback<NotificationResponse>() {

                @Override
                public boolean areItemsTheSame(
                        @NonNull NotificationResponse oldItem,
                        @NonNull NotificationResponse newItem
                ) {
                    return oldItem.matchesId(
                            newItem.getId()
                    ) && oldItem.belongsToUser(
                            newItem.getRecipientUserId()
                    );
                }

                @Override
                public boolean areContentsTheSame(
                        @NonNull NotificationResponse oldItem,
                        @NonNull NotificationResponse newItem
                ) {
                    return Objects.equals(
                            oldItem.getId(),
                            newItem.getId()
                    )
                            && Objects.equals(
                            oldItem.getRecipientUserId(),
                            newItem.getRecipientUserId()
                    )
                            && Objects.equals(
                            oldItem.getType(),
                            newItem.getType()
                    )
                            && Objects.equals(
                            oldItem.getTitle(),
                            newItem.getTitle()
                    )
                            && Objects.equals(
                            oldItem.getMessage(),
                            newItem.getMessage()
                    )
                            && Objects.equals(
                            oldItem.getReferenceType(),
                            newItem.getReferenceType()
                    )
                            && Objects.equals(
                            oldItem.getReferenceId(),
                            newItem.getReferenceId()
                    )
                            && Objects.equals(
                            oldItem.getStatus(),
                            newItem.getStatus()
                    )
                            && Objects.equals(
                            oldItem.getReadAt(),
                            newItem.getReadAt()
                    )
                            && Objects.equals(
                            oldItem.getCreatedAt(),
                            newItem.getCreatedAt()
                    )
                            && Objects.equals(
                            oldItem.getUpdatedAt(),
                            newItem.getUpdatedAt()
                    );
                }
            };

    private final OnNotificationActionListener actionListener;

    private boolean interactionEnabled = true;

    public AdminNotificationAdapter(
            @NonNull OnNotificationActionListener actionListener
    ) {
        super(DIFF_CALLBACK);

        if (actionListener == null) {

            throw new IllegalArgumentException(
                    "Notification Action Listener "
                            + "không được để trống."
            );
        }

        this.actionListener = actionListener;
    }

    @NonNull
    @Override
    public NotificationViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        View view = LayoutInflater
                .from(parent.getContext())
                .inflate(
                        R.layout.item_admin_notification,
                        parent,
                        false
                );

        NotificationViewHolder holder =
                new NotificationViewHolder(view);

        holder.cardNotification.setOnClickListener(
                v -> dispatchNotificationClick(holder)
        );

        holder.btnDetail.setOnClickListener(
                v -> dispatchNotificationClick(holder)
        );

        holder.btnOpenRelated.setOnClickListener(
                v -> dispatchRelatedClick(holder)
        );

        return holder;
    }

    @Override
    public void onBindViewHolder(
            @NonNull NotificationViewHolder holder,
            int position
    ) {
        NotificationResponse notification =
                getItem(position);

        bindNotification(
                holder,
                notification
        );
    }

    private void bindNotification(
            @NonNull NotificationViewHolder holder,
            @NonNull NotificationResponse notification
    ) {
        holder.txtCategory.setText(
                notification.getTypeDisplayName()
        );

        holder.txtTitle.setText(
                displayText(
                        notification.getTitle(),
                        "Thông báo"
                )
        );

        holder.txtMessage.setText(
                displayText(
                        notification.getMessage(),
                        "Không có nội dung."
                )
        );

        holder.txtCreatedAt.setText(
                formatDateTime(
                        notification.getCreatedAtTimestamp()
                )
        );

        bindNotificationType(
                holder,
                notification
        );

        bindReadStatus(
                holder,
                notification
        );

        bindRelatedEntity(
                holder,
                notification
        );

        bindInteractionState(holder);
    }

    private void bindNotificationType(
            @NonNull NotificationViewHolder holder,
            @NonNull NotificationResponse notification
    ) {
        Context context =
                holder.itemView.getContext();

        int categoryColor =
                getNotificationColor(
                        context,
                        notification.getType()
                );

        int surfaceColor =
                ContextCompat.getColor(
                        context,
                        R.color.surface
                );

        holder.imgType.setImageResource(
                getNotificationIcon(
                        notification.getType()
                )
        );

        holder.imgType.setContentDescription(
                notification.getTypeDisplayName()
        );

        holder.imgType.setImageTintList(
                ColorStateList.valueOf(categoryColor)
        );

        holder.txtCategory.setTextColor(
                categoryColor
        );

        holder.cardIcon.setCardBackgroundColor(
                ColorUtils.blendARGB(
                        surfaceColor,
                        categoryColor,
                        0.12f
                )
        );
    }

    private void bindReadStatus(
            @NonNull NotificationViewHolder holder,
            @NonNull NotificationResponse notification
    ) {
        Context context =
                holder.itemView.getContext();

        boolean unread =
                notification.isUnread();

        boolean read =
                notification.isRead();

        holder.layoutUnread.setVisibility(
                unread
                        ? View.VISIBLE
                        : View.GONE
        );

        holder.cardUnreadDot.setCardBackgroundColor(
                ContextCompat.getColor(
                        context,
                        R.color.status_pending
                )
        );

        holder.txtReadStatus.setText(
                notification.getStatusDisplayName()
        );

        holder.txtReadStatus.setVisibility(
                unread
                        ? View.GONE
                        : View.VISIBLE
        );

        holder.txtReadStatus.setTextColor(
                getStatusColor(
                        context,
                        notification.getStatus()
                )
        );

        holder.txtTitle.setTypeface(
                Typeface.DEFAULT,
                unread
                        ? Typeface.BOLD
                        : Typeface.NORMAL
        );

        int backgroundColor =
                ContextCompat.getColor(
                        context,
                        unread
                                ? R.color.primary_light
                                : R.color.surface
                );

        int strokeColor =
                ContextCompat.getColor(
                        context,
                        unread
                                ? R.color.primary
                                : R.color.border_default
                );

        holder.cardNotification.setCardBackgroundColor(
                backgroundColor
        );

        holder.cardNotification.setStrokeColor(
                strokeColor
        );

        Long readTimestamp =
                notification.getReadAtTimestamp();

        boolean showReadAt =
                read && readTimestamp != null;

        holder.layoutReadAt.setVisibility(
                showReadAt
                        ? View.VISIBLE
                        : View.GONE
        );

        holder.txtReadAt.setText(
                showReadAt
                        ? formatDateTime(readTimestamp)
                        : ""
        );
    }

    private void bindRelatedEntity(
            @NonNull NotificationViewHolder holder,
            @NonNull NotificationResponse notification
    ) {
        if (!notification.hasReference()) {

            holder.layoutRelated.setVisibility(
                    View.GONE
            );

            holder.txtRelated.setText("");

            holder.btnOpenRelated.setVisibility(
                    View.GONE
            );

            holder.btnOpenRelated.setEnabled(false);

            return;
        }

        holder.layoutRelated.setVisibility(
                View.VISIBLE
        );

        holder.txtRelated.setText(
                formatRelatedEntity(notification)
        );

        holder.btnOpenRelated.setText(
                getRelatedActionLabel(notification)
        );

        boolean supportedReference =
                notification.isBookingReference()
                        || notification.isRescheduleReference();

        boolean canOpen =
                supportedReference
                        && actionListener.canOpenRelated(
                        notification
                );

        holder.btnOpenRelated.setVisibility(
                canOpen
                        ? View.VISIBLE
                        : View.GONE
        );

        holder.btnOpenRelated.setEnabled(
                interactionEnabled && canOpen
        );
    }

    private void bindInteractionState(
            @NonNull NotificationViewHolder holder
    ) {
        holder.cardNotification.setEnabled(
                interactionEnabled
        );

        holder.cardNotification.setClickable(
                interactionEnabled
        );

        holder.cardNotification.setFocusable(
                interactionEnabled
        );

        holder.btnDetail.setVisibility(
                View.VISIBLE
        );

        holder.btnDetail.setEnabled(
                interactionEnabled
        );
    }

    private void dispatchNotificationClick(
            @NonNull NotificationViewHolder holder
    ) {
        if (!interactionEnabled) {

            return;
        }

        NotificationResponse notification =
                getBoundNotification(holder);

        if (notification == null) {

            return;
        }

        actionListener.onNotificationClick(
                notification
        );
    }

    private void dispatchRelatedClick(
            @NonNull NotificationViewHolder holder
    ) {
        if (!interactionEnabled) {

            return;
        }

        NotificationResponse notification =
                getBoundNotification(holder);

        if (notification == null
                || !notification.hasReference()) {

            return;
        }

        if (!notification.isBookingReference()
                && !notification.isRescheduleReference()) {

            return;
        }

        if (!actionListener.canOpenRelated(notification)) {

            return;
        }

        actionListener.onOpenRelatedClick(
                notification
        );
    }

    @Nullable
    private NotificationResponse getBoundNotification(
            @NonNull NotificationViewHolder holder
    ) {
        int position =
                holder.getBindingAdapterPosition();

        if (position == RecyclerView.NO_POSITION
                || position < 0
                || position >= getItemCount()) {

            return null;
        }

        NotificationResponse notification =
                getItem(position);

        return notification.isValid()
                ? notification
                : null;
    }

    public void submitNotifications(
            @Nullable List<NotificationResponse> notifications
    ) {
        if (notifications == null) {

            clearNotifications();

            return;
        }

        submitList(
                new ArrayList<>(notifications)
        );
    }

    public void clearNotifications() {

        submitList(null);
    }

    public void setInteractionEnabled(
            boolean enabled
    ) {
        if (interactionEnabled == enabled) {

            return;
        }

        interactionEnabled = enabled;

        refreshInteractionState();
    }

    public void refreshInteractionState() {

        int count = getItemCount();

        if (count > 0) {

            notifyItemRangeChanged(
                    0,
                    count
            );
        }
    }

    public int getUnreadItemCount() {

        int count = 0;

        for (NotificationResponse notification
                : getCurrentList()) {

            if (notification.isUnread()) {

                count++;
            }
        }

        return count;
    }

    public int getReadItemCount() {

        int count = 0;

        for (NotificationResponse notification
                : getCurrentList()) {

            if (notification.isRead()) {

                count++;
            }
        }

        return count;
    }

    public static int getNotificationIcon(
            @Nullable String type
    ) {
        if (type == null) {

            return android.R.drawable.ic_dialog_info;
        }

        switch (type) {

            case NotificationResponse.TYPE_BOOKING_CREATED:

                return android.R.drawable.ic_menu_add;

            case NotificationResponse.TYPE_BOOKING_CONFIRMED:

                return android.R.drawable.checkbox_on_background;

            case NotificationResponse.TYPE_BOOKING_CANCELLED:

                return android.R.drawable.ic_menu_close_clear_cancel;

            case NotificationResponse.TYPE_BOOKING_COMPLETED:

                return android.R.drawable.checkbox_on_background;

            case NotificationResponse.TYPE_RESCHEDULE_REQUESTED:

                return android.R.drawable.ic_menu_edit;

            case NotificationResponse.TYPE_RESCHEDULE_ACCEPTED:

                return android.R.drawable.ic_menu_today;

            case NotificationResponse.TYPE_RESCHEDULE_REJECTED:

                return android.R.drawable.ic_menu_close_clear_cancel;

            default:

                return android.R.drawable.ic_dialog_info;
        }
    }

    public static int getNotificationColor(
            @NonNull Context context,
            @Nullable String type
    ) {
        return ContextCompat.getColor(
                context,
                getNotificationColorResource(type)
        );
    }

    private static int getNotificationColorResource(
            @Nullable String type
    ) {
        if (type == null) {

            return R.color.primary_dark;
        }

        switch (type) {

            case NotificationResponse.TYPE_BOOKING_CREATED:

            case NotificationResponse.TYPE_BOOKING_CONFIRMED:

                return R.color.status_confirmed;

            case NotificationResponse.TYPE_BOOKING_CANCELLED:

            case NotificationResponse.TYPE_RESCHEDULE_REJECTED:

                return R.color.status_cancelled;

            case NotificationResponse.TYPE_BOOKING_COMPLETED:

            case NotificationResponse.TYPE_RESCHEDULE_ACCEPTED:

                return R.color.status_completed;

            case NotificationResponse.TYPE_RESCHEDULE_REQUESTED:

                return R.color.status_pending;

            default:

                return R.color.primary_dark;
        }
    }

    public static int getStatusColor(
            @NonNull Context context,
            @Nullable String status
    ) {
        int colorResource =
                R.color.text_secondary;

        if (NotificationResponse.STATUS_UNREAD.equals(status)) {

            colorResource =
                    R.color.status_pending;

        } else if (
                NotificationResponse.STATUS_READ.equals(status)
        ) {

            colorResource =
                    R.color.success;
        }

        return ContextCompat.getColor(
                context,
                colorResource
        );
    }

    @NonNull
    public static String getStatusDisplayName(
            @Nullable String status
    ) {
        if (NotificationResponse.STATUS_UNREAD.equals(status)) {

            return "Chưa đọc";
        }

        if (NotificationResponse.STATUS_READ.equals(status)) {

            return "Đã đọc";
        }

        return "Không xác định";
    }

    @NonNull
    public static String getTypeDisplayName(
            @Nullable String type
    ) {
        if (type == null) {

            return "Thông báo";
        }

        switch (type) {

            case NotificationResponse.TYPE_BOOKING_CREATED:

                return "Lịch hẹn mới";

            case NotificationResponse.TYPE_BOOKING_CONFIRMED:

                return "Xác nhận lịch hẹn";

            case NotificationResponse.TYPE_BOOKING_CANCELLED:

                return "Hủy lịch hẹn";

            case NotificationResponse.TYPE_BOOKING_COMPLETED:

                return "Hoàn thành lịch hẹn";

            case NotificationResponse.TYPE_RESCHEDULE_REQUESTED:

                return "Đề xuất đổi lịch";

            case NotificationResponse.TYPE_RESCHEDULE_ACCEPTED:

                return "Chấp nhận đổi lịch";

            case NotificationResponse.TYPE_RESCHEDULE_REJECTED:

                return "Từ chối đổi lịch";

            default:

                return "Thông báo";
        }
    }

    @NonNull
    public static String getRelatedEntityLabel(
            @Nullable String referenceType
    ) {
        if (NotificationResponse.REFERENCE_TYPE_BOOKING.equals(
                referenceType
        )) {

            return "Lịch hẹn";
        }

        if (NotificationResponse.REFERENCE_TYPE_RESCHEDULE.equals(
                referenceType
        )) {

            return "Đề xuất đổi lịch";
        }

        return "Đối tượng liên quan";
    }

    @NonNull
    public static String getRelatedActionLabel(
            @NonNull NotificationResponse notification
    ) {
        if (notification.isBookingReference()) {

            return "Xem lịch hẹn liên quan";
        }

        if (notification.isRescheduleReference()) {

            return "Xem đề xuất đổi lịch";
        }

        return "Xem thông tin liên quan";
    }

    @NonNull
    public static String formatRelatedEntity(
            @NonNull NotificationResponse notification
    ) {
        if (!notification.hasReference()) {

            return "Không có đối tượng liên quan.";
        }

        return getRelatedEntityLabel(
                notification.getReferenceType()
        )
                + ": "
                + displayText(
                notification.getReferenceId(),
                "Chưa xác định"
        );
    }

    @NonNull
    public static String formatDateTime(
            @Nullable Long timestamp
    ) {
        if (timestamp == null) {

            return "Chưa xác định";
        }

        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        "HH:mm dd/MM/yyyy",
                        VIETNAM_LOCALE
                );

        formatter.setTimeZone(
                VIETNAM_TIME_ZONE
        );

        return formatter.format(
                new Date(timestamp)
        );
    }

    @NonNull
    public static String formatDate(
            @Nullable Long timestamp
    ) {
        if (timestamp == null) {

            return "Chưa xác định";
        }

        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        "dd/MM/yyyy",
                        VIETNAM_LOCALE
                );

        formatter.setTimeZone(
                VIETNAM_TIME_ZONE
        );

        return formatter.format(
                new Date(timestamp)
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

    static final class NotificationViewHolder
            extends RecyclerView.ViewHolder {

        private final MaterialCardView cardNotification;

        private final MaterialCardView cardIcon;

        private final MaterialCardView cardUnreadDot;

        private final ImageView imgType;

        private final TextView txtCategory;

        private final TextView txtTitle;

        private final TextView txtMessage;

        private final TextView txtCreatedAt;

        private final TextView txtReadStatus;

        private final TextView txtReadAt;

        private final TextView txtRelated;

        private final LinearLayout layoutUnread;

        private final LinearLayout layoutReadAt;

        private final LinearLayout layoutRelated;

        private final MaterialButton btnOpenRelated;

        private final MaterialButton btnDetail;

        private NotificationViewHolder(
                @NonNull View itemView
        ) {
            super(itemView);

            cardNotification =
                    itemView.findViewById(
                            R.id.cardAdminNotificationItem
                    );

            cardIcon =
                    itemView.findViewById(
                            R.id.cardAdminNotificationItemIcon
                    );

            cardUnreadDot =
                    itemView.findViewById(
                            R.id.cardAdminNotificationUnreadDot
                    );

            imgType =
                    itemView.findViewById(
                            R.id.imgAdminNotificationItemType
                    );

            txtCategory =
                    itemView.findViewById(
                            R.id.txtAdminNotificationItemCategory
                    );

            txtTitle =
                    itemView.findViewById(
                            R.id.txtAdminNotificationItemTitle
                    );

            txtMessage =
                    itemView.findViewById(
                            R.id.txtAdminNotificationItemMessage
                    );

            txtCreatedAt =
                    itemView.findViewById(
                            R.id.txtAdminNotificationItemCreatedAt
                    );

            txtReadStatus =
                    itemView.findViewById(
                            R.id.txtAdminNotificationItemReadStatus
                    );

            txtReadAt =
                    itemView.findViewById(
                            R.id.txtAdminNotificationItemReadAt
                    );

            txtRelated =
                    itemView.findViewById(
                            R.id.txtAdminNotificationItemRelated
                    );

            layoutUnread =
                    itemView.findViewById(
                            R.id.layoutAdminNotificationItemUnread
                    );

            layoutReadAt =
                    itemView.findViewById(
                            R.id.layoutAdminNotificationItemReadAt
                    );

            layoutRelated =
                    itemView.findViewById(
                            R.id.layoutAdminNotificationItemRelated
                    );

            btnOpenRelated =
                    itemView.findViewById(
                            R.id.btnAdminNotificationItemOpenRelated
                    );

            btnDetail =
                    itemView.findViewById(
                            R.id.btnAdminNotificationItemDetail
                    );
        }
    }
}