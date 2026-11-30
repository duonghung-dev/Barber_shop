
package com.example.barber_shop.ui.admin.notification;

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
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.barber_shop.R;
import com.example.barber_shop.data.model.AdminNotification;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public final class AdminNotificationAdapter
        extends ListAdapter<
        AdminNotification,
        AdminNotificationAdapter.NotificationViewHolder> {

    public interface OnNotificationActionListener {

        void onNotificationClick(
                @NonNull AdminNotification notification
        );

        void onOpenRelatedClick(
                @NonNull AdminNotification notification
        );

        boolean canOpenRelated(
                @NonNull AdminNotification notification
        );
    }

    private static final DiffUtil.ItemCallback<AdminNotification>
            DIFF_CALLBACK =
            new DiffUtil.ItemCallback<AdminNotification>() {

                @Override
                public boolean areItemsTheSame(
                        @NonNull AdminNotification oldItem,
                        @NonNull AdminNotification newItem
                ) {
                    return oldItem.getNotificationId().equals(
                            newItem.getNotificationId()
                    ) && oldItem.getAdminId().equals(
                            newItem.getAdminId()
                    );
                }

                @Override
                public boolean areContentsTheSame(
                        @NonNull AdminNotification oldItem,
                        @NonNull AdminNotification newItem
                ) {
                    return oldItem.getNotificationId().equals(
                            newItem.getNotificationId()
                    ) && oldItem.getAdminId().equals(
                            newItem.getAdminId()
                    ) && oldItem.getType().equals(
                            newItem.getType()
                    ) && oldItem.getTitle().equals(
                            newItem.getTitle()
                    ) && oldItem.getMessage().equals(
                            newItem.getMessage()
                    ) && oldItem.getRelatedEntityType().equals(
                            newItem.getRelatedEntityType()
                    ) && oldItem.getRelatedEntityId().equals(
                            newItem.getRelatedEntityId()
                    ) && oldItem.getEventKey().equals(
                            newItem.getEventKey()
                    ) && oldItem.getCreatedAtMillis()
                            == newItem.getCreatedAtMillis()
                            && oldItem.isRead() == newItem.isRead()
                            && oldItem.getReadAtMillis()
                            == newItem.getReadAtMillis();
                }
            };

    private final OnNotificationActionListener actionListener;

    public AdminNotificationAdapter(
            @NonNull OnNotificationActionListener actionListener
    ) {
        super(DIFF_CALLBACK);

        if (actionListener == null) {
            throw new IllegalArgumentException(
                    "Notification Action Listener không được để trống."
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
        View view = LayoutInflater.from(
                parent.getContext()
        ).inflate(
                R.layout.item_admin_notification,
                parent,
                false
        );

        NotificationViewHolder holder =
                new NotificationViewHolder(view);

        holder.cardNotification.setOnClickListener(v -> {
            int position = holder.getBindingAdapterPosition();

            if (position == RecyclerView.NO_POSITION) {
                return;
            }

            actionListener.onNotificationClick(
                    getItem(position)
            );
        });

        holder.btnOpenRelated.setOnClickListener(v -> {
            int position = holder.getBindingAdapterPosition();

            if (position == RecyclerView.NO_POSITION) {
                return;
            }

            AdminNotification notification =
                    getItem(position);

            if (!notification.hasRelatedEntity()) {
                return;
            }

            if (!actionListener.canOpenRelated(notification)) {
                return;
            }

            actionListener.onOpenRelatedClick(
                    notification
            );
        });

        return holder;
    }

    @Override
    public void onBindViewHolder(
            @NonNull NotificationViewHolder holder,
            int position
    ) {
        AdminNotification notification =
                getItem(position);

        bindNotification(
                holder,
                notification
        );
    }

    private void bindNotification(
            @NonNull NotificationViewHolder holder,
            @NonNull AdminNotification notification
    ) {
        holder.txtCategory.setText(
                notification.getTypeDisplayName()
        );

        holder.txtTitle.setText(
                notification.getTitle()
        );

        holder.txtMessage.setText(
                notification.getMessage()
        );

        holder.txtCreatedAt.setText(
                formatDateTime(
                        notification.getCreatedAtMillis()
                )
        );

        holder.imgType.setImageResource(
                getNotificationIcon(
                        notification.getType()
                )
        );

        holder.imgType.setContentDescription(
                notification.getTypeDisplayName()
        );

        int categoryColor = ContextCompat.getColor(
                holder.itemView.getContext(),
                getNotificationColor(
                        notification.getType()
                )
        );

        holder.imgType.setImageTintList(
                ColorStateList.valueOf(categoryColor)
        );

        holder.txtCategory.setTextColor(
                categoryColor
        );

        bindReadStatus(
                holder,
                notification
        );

        bindRelatedEntity(
                holder,
                notification
        );
    }

    private void bindReadStatus(
            @NonNull NotificationViewHolder holder,
            @NonNull AdminNotification notification
    ) {
        boolean unread = !notification.isRead();

        holder.layoutUnread.setVisibility(
                unread ? View.VISIBLE : View.GONE
        );

        holder.txtTitle.setTypeface(
                Typeface.DEFAULT,
                unread ? Typeface.BOLD : Typeface.NORMAL
        );

        int backgroundColor = ContextCompat.getColor(
                holder.itemView.getContext(),
                unread
                        ? R.color.primary_light
                        : R.color.surface
        );

        int strokeColor = ContextCompat.getColor(
                holder.itemView.getContext(),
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
    }

    private void bindRelatedEntity(
            @NonNull NotificationViewHolder holder,
            @NonNull AdminNotification notification
    ) {
        if (!notification.hasRelatedEntity()) {
            holder.layoutRelated.setVisibility(
                    View.GONE
            );

            holder.btnOpenRelated.setVisibility(
                    View.GONE
            );

            return;
        }

        holder.layoutRelated.setVisibility(
                View.VISIBLE
        );

        String relatedLabel = getRelatedEntityLabel(
                notification.getRelatedEntityType()
        );

        String relatedText = relatedLabel
                + ": "
                + notification.getRelatedEntityId();

        holder.txtRelated.setText(
                relatedText
        );

        boolean canOpen =
                actionListener.canOpenRelated(
                        notification
                );

        holder.btnOpenRelated.setVisibility(
                canOpen ? View.VISIBLE : View.GONE
        );
    }

    private static int getNotificationIcon(
            @NonNull String type
    ) {
        switch (type) {

            case AdminNotification.TYPE_BOOKING_CREATED:
                return android.R.drawable.ic_menu_add;

            case AdminNotification.TYPE_BOOKING_CANCELLED:
                return android.R.drawable.ic_menu_close_clear_cancel;

            case AdminNotification.TYPE_BOOKING_STATUS_CHANGED:
                return android.R.drawable.ic_menu_recent_history;

            case AdminNotification.TYPE_RESCHEDULE_REQUEST:
                return android.R.drawable.ic_menu_edit;

            case AdminNotification.TYPE_RESCHEDULE_RESULT:
                return android.R.drawable.ic_menu_today;

            case AdminNotification.TYPE_LEAVE_REQUEST:
                return android.R.drawable.ic_menu_today;

            case AdminNotification.TYPE_REVIEW_CREATED:
                return android.R.drawable.btn_star_big_on;

            case AdminNotification.TYPE_SYSTEM_ALERT:
                return android.R.drawable.ic_dialog_alert;

            case AdminNotification.TYPE_GENERAL:
                return android.R.drawable.ic_dialog_info;

            default:
                return android.R.drawable.ic_dialog_info;
        }
    }

    private static int getNotificationColor(
            @NonNull String type
    ) {
        switch (type) {

            case AdminNotification.TYPE_BOOKING_CREATED:
                return R.color.status_confirmed;

            case AdminNotification.TYPE_BOOKING_CANCELLED:
                return R.color.status_cancelled;

            case AdminNotification.TYPE_BOOKING_STATUS_CHANGED:
                return R.color.primary_dark;

            case AdminNotification.TYPE_RESCHEDULE_REQUEST:
                return R.color.status_pending;

            case AdminNotification.TYPE_RESCHEDULE_RESULT:
                return R.color.status_confirmed;

            case AdminNotification.TYPE_LEAVE_REQUEST:
                return R.color.status_pending;

            case AdminNotification.TYPE_REVIEW_CREATED:
                return R.color.status_completed;

            case AdminNotification.TYPE_SYSTEM_ALERT:
                return R.color.status_cancelled;

            case AdminNotification.TYPE_GENERAL:
                return R.color.primary_dark;

            default:
                return R.color.primary_dark;
        }
    }

    @NonNull
    private static String getRelatedEntityLabel(
            @NonNull String relatedEntityType
    ) {
        switch (relatedEntityType) {

            case AdminNotification.RELATED_TYPE_BOOKING:
                return "Booking";

            case AdminNotification.RELATED_TYPE_RESCHEDULE_REQUEST:
                return "Đề xuất đổi lịch";

            case AdminNotification.RELATED_TYPE_LEAVE_REQUEST:
                return "Yêu cầu nghỉ phép";

            case AdminNotification.RELATED_TYPE_REVIEW:
                return "Đánh giá";

            case AdminNotification.RELATED_TYPE_NONE:
                return "Thông báo chung";

            default:
                return "Đối tượng liên quan";
        }
    }

    @NonNull
    private static String formatDateTime(
            long timestamp
    ) {
        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        "dd/MM/yyyy, HH:mm",
                        new Locale("vi", "VN")
                );

        return formatter.format(
                new Date(timestamp)
        );
    }

    public void submitNotifications(
            @Nullable List<AdminNotification> notifications
    ) {
        if (notifications == null) {
            submitList(
                    new ArrayList<>()
            );

            return;
        }

        submitList(
                new ArrayList<>(notifications)
        );
    }

    public void clearNotifications() {
        submitList(
                new ArrayList<>()
        );
    }

    public int getUnreadItemCount() {
        int count = 0;

        for (AdminNotification notification
                : getCurrentList()) {

            if (!notification.isRead()) {
                count++;
            }
        }

        return count;
    }

    static final class NotificationViewHolder
            extends RecyclerView.ViewHolder {

        private final MaterialCardView cardNotification;

        private final ImageView imgType;

        private final TextView txtCategory;
        private final TextView txtTitle;
        private final TextView txtMessage;
        private final TextView txtCreatedAt;
        private final TextView txtRelated;

        private final LinearLayout layoutUnread;
        private final LinearLayout layoutRelated;

        private final MaterialButton btnOpenRelated;

        private NotificationViewHolder(
                @NonNull View itemView
        ) {
            super(itemView);

            cardNotification = itemView.findViewById(
                    R.id.cardAdminNotificationItem
            );

            imgType = itemView.findViewById(
                    R.id.imgAdminNotificationItemType
            );

            txtCategory = itemView.findViewById(
                    R.id.txtAdminNotificationItemCategory
            );

            txtTitle = itemView.findViewById(
                    R.id.txtAdminNotificationItemTitle
            );

            txtMessage = itemView.findViewById(
                    R.id.txtAdminNotificationItemMessage
            );

            txtCreatedAt = itemView.findViewById(
                    R.id.txtAdminNotificationItemCreatedAt
            );

            txtRelated = itemView.findViewById(
                    R.id.txtAdminNotificationItemRelated
            );

            layoutUnread = itemView.findViewById(
                    R.id.layoutAdminNotificationItemUnread
            );

            layoutRelated = itemView.findViewById(
                    R.id.layoutAdminNotificationItemRelated
            );

            btnOpenRelated = itemView.findViewById(
                    R.id.btnAdminNotificationItemOpenRelated
            );
        }
    }
}
