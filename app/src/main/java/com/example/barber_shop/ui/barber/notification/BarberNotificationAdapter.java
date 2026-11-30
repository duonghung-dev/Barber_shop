package com.example.barber_shop.ui.barber.notification;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.barber_shop.R;
import com.example.barber_shop.data.remote.dto.response.NotificationResponse;
import com.google.android.material.card.MaterialCardView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Objects;
import java.util.TimeZone;

public class BarberNotificationAdapter extends
        ListAdapter<
                NotificationResponse,
                BarberNotificationAdapter.NotificationViewHolder> {

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private static final String VIETNAM_TIME_ZONE =
            "Asia/Ho_Chi_Minh";

    private final OnNotificationClickListener listener;

    public interface OnNotificationClickListener {

        void onNotificationClick(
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
                    return oldItem.getId() != null
                            && oldItem.getId().equalsIgnoreCase(
                            newItem.getId()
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
                    ) && Objects.equals(
                            oldItem.getRecipientUserId(),
                            newItem.getRecipientUserId()
                    ) && Objects.equals(
                            oldItem.getType(),
                            newItem.getType()
                    ) && Objects.equals(
                            oldItem.getTitle(),
                            newItem.getTitle()
                    ) && Objects.equals(
                            oldItem.getMessage(),
                            newItem.getMessage()
                    ) && Objects.equals(
                            oldItem.getReferenceType(),
                            newItem.getReferenceType()
                    ) && Objects.equals(
                            oldItem.getReferenceId(),
                            newItem.getReferenceId()
                    ) && Objects.equals(
                            oldItem.getStatus(),
                            newItem.getStatus()
                    ) && Objects.equals(
                            oldItem.getReadAt(),
                            newItem.getReadAt()
                    ) && Objects.equals(
                            oldItem.getCreatedAt(),
                            newItem.getCreatedAt()
                    ) && Objects.equals(
                            oldItem.getUpdatedAt(),
                            newItem.getUpdatedAt()
                    );
                }
            };

    public BarberNotificationAdapter(
            @Nullable OnNotificationClickListener listener
    ) {
        super(DIFF_CALLBACK);

        this.listener = listener;
    }

    @NonNull
    @Override
    public NotificationViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        View view =
                LayoutInflater.from(
                        parent.getContext()
                ).inflate(
                        R.layout.item_barber_notification,
                        parent,
                        false
                );

        return new NotificationViewHolder(view);
    }

    @Override
    public void onBindViewHolder(
            @NonNull NotificationViewHolder holder,
            int position
    ) {
        NotificationResponse notification =
                getItem(position);

        bindNotificationContent(
                holder,
                notification
        );

        bindReadStatus(
                holder,
                notification
        );

        bindNotificationIcon(
                holder,
                notification
        );

        bindAccessibility(
                holder,
                notification
        );

        bindClickListener(
                holder,
                notification
        );
    }

    private void bindNotificationContent(
            @NonNull NotificationViewHolder holder,
            @NonNull NotificationResponse notification
    ) {
        holder.txtBarberNotificationItemType.setText(
                notification.getTypeDisplayName()
        );

        holder.txtBarberNotificationItemTitle.setText(
                notification.getTitle()
        );

        holder.txtBarberNotificationItemMessage.setText(
                notification.getMessage()
        );

        holder.txtBarberNotificationItemTime.setText(
                formatNotificationTime(
                        notification.getCreatedAtTimestamp()
                )
        );

        holder.txtBarberNotificationItemReadStatus.setText(
                notification.getStatusDisplayName()
        );
    }

    private void bindNotificationIcon(
            @NonNull NotificationViewHolder holder,
            @NonNull NotificationResponse notification
    ) {
        int iconResId =
                R.drawable.ic_barber_nav_notification;

        int iconColorResId =
                R.color.primary;

        String type =
                notification.getType();

        if (type != null) {

            switch (type) {

                case NotificationResponse.TYPE_BOOKING_CREATED:

                    iconResId =
                            R.drawable.ic_barber_nav_booking;

                    iconColorResId =
                            R.color.primary;

                    break;

                case NotificationResponse.TYPE_BOOKING_CONFIRMED:

                    iconResId =
                            R.drawable.ic_barber_nav_booking;

                    iconColorResId =
                            R.color.status_confirmed;

                    break;

                case NotificationResponse.TYPE_BOOKING_CANCELLED:

                    iconResId =
                            R.drawable.ic_barber_warning;

                    iconColorResId =
                            R.color.status_cancelled;

                    break;

                case NotificationResponse.TYPE_BOOKING_COMPLETED:

                    iconResId =
                            R.drawable.ic_barber_completed;

                    iconColorResId =
                            R.color.status_completed;

                    break;

                case NotificationResponse.TYPE_RESCHEDULE_REQUESTED:

                    iconResId =
                            R.drawable.ic_barber_reschedule;

                    iconColorResId =
                            R.color.status_pending;

                    break;

                case NotificationResponse.TYPE_RESCHEDULE_ACCEPTED:

                    iconResId =
                            R.drawable.ic_barber_reschedule;

                    iconColorResId =
                            R.color.success;

                    break;

                case NotificationResponse.TYPE_RESCHEDULE_REJECTED:

                    iconResId =
                            R.drawable.ic_barber_reschedule;

                    iconColorResId =
                            R.color.error;

                    break;

                default:

                    break;
            }
        }

        Context context =
                holder.itemView.getContext();

        int iconColor =
                ContextCompat.getColor(
                        context,
                        iconColorResId
                );

        holder.imgBarberNotificationItemIcon.setImageResource(
                iconResId
        );

        holder.imgBarberNotificationItemIcon.setImageTintList(
                ColorStateList.valueOf(
                        iconColor
                )
        );

        int typeColorResId =
                notification.isUnread()
                        || notification.isRescheduleRequested()
                        ? R.color.primary_dark
                        : iconColorResId;

        holder.txtBarberNotificationItemType.setTextColor(
                ContextCompat.getColor(
                        context,
                        typeColorResId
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

        int iconBackgroundColor =
                ContextCompat.getColor(
                        context,
                        unread
                                ? R.color.white
                                : R.color.primary_light
                );

        int secondaryTextColor =
                ContextCompat.getColor(
                        context,
                        unread
                                ? R.color.primary_dark
                                : R.color.text_secondary
                );

        holder.cardBarberNotificationItem.setCardBackgroundColor(
                backgroundColor
        );

        holder.cardBarberNotificationItem.setStrokeColor(
                strokeColor
        );

        holder.cardBarberNotificationItemIcon.setCardBackgroundColor(
                iconBackgroundColor
        );

        holder.cardBarberNotificationUnreadDot.setVisibility(
                unread
                        ? View.VISIBLE
                        : View.GONE
        );

        holder.txtBarberNotificationItemTitle.setTypeface(
                holder.titleTypeface,
                unread
                        ? Typeface.BOLD
                        : Typeface.NORMAL
        );

        holder.txtBarberNotificationItemMessage.setTextColor(
                secondaryTextColor
        );

        holder.txtBarberNotificationItemTime.setTextColor(
                secondaryTextColor
        );

        holder.imgBarberNotificationItemTimeIcon.setImageTintList(
                ColorStateList.valueOf(
                        secondaryTextColor
                )
        );

        holder.txtBarberNotificationItemReadStatus.setTextColor(
                secondaryTextColor
        );

        holder.txtBarberNotificationItemReadStatus.setTypeface(
                holder.statusTypeface,
                unread
                        ? Typeface.BOLD
                        : Typeface.NORMAL
        );
    }

    private void bindAccessibility(
            @NonNull NotificationViewHolder holder,
            @NonNull NotificationResponse notification
    ) {
        String description =
                notification.getStatusDisplayName()
                        + ". "
                        + notification.getTypeDisplayName()
                        + ". "
                        + notification.getTitle()
                        + ". "
                        + notification.getMessage()
                        + ". Thời gian: "
                        + formatNotificationTime(
                        notification.getCreatedAtTimestamp()
                )
                        + ". Nhấn để xem chi tiết.";

        holder.cardBarberNotificationItem.setContentDescription(
                description
        );
    }

    private void bindClickListener(
            @NonNull NotificationViewHolder holder,
            @NonNull NotificationResponse boundNotification
    ) {
        holder.cardBarberNotificationItem.setOnClickListener(
                view -> {

                    if (listener == null) {
                        return;
                    }

                    int position =
                            holder.getBindingAdapterPosition();

                    if (position == RecyclerView.NO_POSITION
                            || position < 0
                            || position >= getItemCount()) {

                        return;
                    }

                    NotificationResponse selectedNotification =
                            getItem(position);

                    if (!selectedNotification.matchesId(
                            boundNotification.getId()
                    )) {

                        return;
                    }

                    if (!selectedNotification.isValid()) {
                        return;
                    }

                    listener.onNotificationClick(
                            selectedNotification
                    );
                }
        );
    }

    @NonNull
    private String formatNotificationTime(
            @Nullable Long timestamp
    ) {
        if (timestamp == null) {

            return "Không rõ thời gian";
        }

        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        "dd/MM/yyyy • HH:mm",
                        VIETNAM_LOCALE
                );

        formatter.setTimeZone(
                TimeZone.getTimeZone(
                        VIETNAM_TIME_ZONE
                )
        );

        return formatter.format(
                new Date(timestamp)
        );
    }

    @Override
    public void onViewRecycled(
            @NonNull NotificationViewHolder holder
    ) {
        holder.cardBarberNotificationItem.setOnClickListener(
                null
        );

        holder.cardBarberNotificationItem.setContentDescription(
                null
        );

        super.onViewRecycled(holder);
    }

    static final class NotificationViewHolder
            extends RecyclerView.ViewHolder {

        private final MaterialCardView cardBarberNotificationItem;

        private final MaterialCardView cardBarberNotificationItemIcon;

        private final MaterialCardView cardBarberNotificationUnreadDot;

        private final ImageView imgBarberNotificationItemIcon;

        private final ImageView imgBarberNotificationItemTimeIcon;

        private final TextView txtBarberNotificationItemType;

        private final TextView txtBarberNotificationItemTitle;

        private final TextView txtBarberNotificationItemMessage;

        private final TextView txtBarberNotificationItemTime;

        private final TextView txtBarberNotificationItemReadStatus;

        private final Typeface titleTypeface;

        private final Typeface statusTypeface;

        public NotificationViewHolder(
                @NonNull View itemView
        ) {
            super(itemView);

            cardBarberNotificationItem =
                    itemView.findViewById(
                            R.id.cardBarberNotificationItem
                    );

            cardBarberNotificationItemIcon =
                    itemView.findViewById(
                            R.id.cardBarberNotificationItemIcon
                    );

            cardBarberNotificationUnreadDot =
                    itemView.findViewById(
                            R.id.cardBarberNotificationUnreadDot
                    );

            imgBarberNotificationItemIcon =
                    itemView.findViewById(
                            R.id.imgBarberNotificationItemIcon
                    );

            imgBarberNotificationItemTimeIcon =
                    itemView.findViewById(
                            R.id.imgBarberNotificationItemTimeIcon
                    );

            txtBarberNotificationItemType =
                    itemView.findViewById(
                            R.id.txtBarberNotificationItemType
                    );

            txtBarberNotificationItemTitle =
                    itemView.findViewById(
                            R.id.txtBarberNotificationItemTitle
                    );

            txtBarberNotificationItemMessage =
                    itemView.findViewById(
                            R.id.txtBarberNotificationItemMessage
                    );

            txtBarberNotificationItemTime =
                    itemView.findViewById(
                            R.id.txtBarberNotificationItemTime
                    );

            txtBarberNotificationItemReadStatus =
                    itemView.findViewById(
                            R.id.txtBarberNotificationItemReadStatus
                    );

            titleTypeface =
                    txtBarberNotificationItemTitle.getTypeface();

            statusTypeface =
                    txtBarberNotificationItemReadStatus.getTypeface();
        }
    }
}