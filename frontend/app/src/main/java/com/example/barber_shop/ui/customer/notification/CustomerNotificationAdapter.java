package com.example.barber_shop.ui.customer.notification;

import android.content.Context;
import android.graphics.Typeface;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import com.example.barber_shop.R;
import com.example.barber_shop.data.model.Notification;
import com.google.android.material.card.MaterialCardView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public class CustomerNotificationAdapter
        extends RecyclerView.Adapter<
        CustomerNotificationAdapter.NotificationViewHolder> {

    private final List<Notification> notificationList =
            new ArrayList<>();

    private final OnNotificationClickListener listener;

    public interface OnNotificationClickListener {

        void onNotificationClick(
                Notification notification
        );
    }

    public CustomerNotificationAdapter(
            OnNotificationClickListener listener
    ) {

        this.listener = listener;
    }

    @NonNull
    @Override
    public NotificationViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {

        Context context = parent.getContext();

        View view = LayoutInflater.from(context)
                .inflate(
                        R.layout.item_customer_notification,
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

        Notification notification =
                notificationList.get(position);

        holder.txtCustomerNotificationType.setText(
                notification.getTypeDisplayName()
        );

        holder.txtCustomerNotificationTitle.setText(
                notification.getTitle()
        );

        holder.txtCustomerNotificationMessage.setText(
                notification.getMessage()
        );

        holder.txtCustomerNotificationTime.setText(
                formatNotificationTime(
                        notification.getCreatedAtMillis()
                )
        );

        updateNotificationIcon(
                holder,
                notification
        );

        updateReadStatus(
                holder,
                notification
        );

        holder.cardCustomerNotification
                .setOnClickListener(v -> {

                    if (listener == null) {
                        return;
                    }

                    int adapterPosition =
                            holder.getBindingAdapterPosition();

                    if (adapterPosition
                            == RecyclerView.NO_POSITION) {

                        return;
                    }

                    if (adapterPosition < 0
                            || adapterPosition
                            >= notificationList.size()) {

                        return;
                    }

                    Notification selectedNotification =
                            notificationList.get(
                                    adapterPosition
                            );

                    listener.onNotificationClick(
                            selectedNotification
                    );
                });
    }

    @Override
    public int getItemCount() {

        return notificationList.size();
    }

    public void submitList(
            List<Notification> newNotifications
    ) {

        List<Notification> newList =
                new ArrayList<>();

        if (newNotifications != null) {

            for (Notification notification
                    : newNotifications) {

                if (notification != null) {

                    newList.add(notification);
                }
            }
        }

        List<Notification> oldList =
                new ArrayList<>(
                        notificationList
                );

        DiffUtil.DiffResult diffResult =
                DiffUtil.calculateDiff(
                        new DiffUtil.Callback() {

                            @Override
                            public int getOldListSize() {

                                return oldList.size();
                            }

                            @Override
                            public int getNewListSize() {

                                return newList.size();
                            }

                            @Override
                            public boolean areItemsTheSame(
                                    int oldItemPosition,
                                    int newItemPosition
                            ) {

                                Notification oldItem =
                                        oldList.get(
                                                oldItemPosition
                                        );

                                Notification newItem =
                                        newList.get(
                                                newItemPosition
                                        );

                                return Objects.equals(
                                        oldItem.getNotificationId(),
                                        newItem.getNotificationId()
                                );
                            }

                            @Override
                            public boolean areContentsTheSame(
                                    int oldItemPosition,
                                    int newItemPosition
                            ) {

                                Notification oldItem =
                                        oldList.get(
                                                oldItemPosition
                                        );

                                Notification newItem =
                                        newList.get(
                                                newItemPosition
                                        );

                                boolean sameId =
                                        Objects.equals(
                                                oldItem.getNotificationId(),
                                                newItem.getNotificationId()
                                        );

                                boolean sameCustomer =
                                        Objects.equals(
                                                oldItem.getCustomerId(),
                                                newItem.getCustomerId()
                                        );

                                boolean sameBooking =
                                        Objects.equals(
                                                oldItem.getBookingCode(),
                                                newItem.getBookingCode()
                                        );

                                boolean sameType =
                                        Objects.equals(
                                                oldItem.getType(),
                                                newItem.getType()
                                        );

                                boolean sameTitle =
                                        Objects.equals(
                                                oldItem.getTitle(),
                                                newItem.getTitle()
                                        );

                                boolean sameMessage =
                                        Objects.equals(
                                                oldItem.getMessage(),
                                                newItem.getMessage()
                                        );

                                boolean sameTime =
                                        oldItem.getCreatedAtMillis()
                                                == newItem.getCreatedAtMillis();

                                boolean sameReadStatus =
                                        oldItem.isRead()
                                                == newItem.isRead();

                                boolean sameEventKey =
                                        Objects.equals(
                                                oldItem.getEventKey(),
                                                newItem.getEventKey()
                                        );

                                boolean sameReferenceType =
                                        Objects.equals(
                                                oldItem.getReferenceType(),
                                                newItem.getReferenceType()
                                        );

                                boolean sameReferenceId =
                                        Objects.equals(
                                                oldItem.getReferenceId(),
                                                newItem.getReferenceId()
                                        );

                                return sameId
                                        && sameCustomer
                                        && sameBooking
                                        && sameType
                                        && sameTitle
                                        && sameMessage
                                        && sameTime
                                        && sameReadStatus
                                        && sameEventKey
                                        && sameReferenceType
                                        && sameReferenceId;
                            }
                        }
                );

        notificationList.clear();

        notificationList.addAll(
                newList
        );

        diffResult.dispatchUpdatesTo(this);
    }

    private void updateNotificationIcon(
            NotificationViewHolder holder,
            Notification notification
    ) {

        String type = notification.getType();

        String iconText;

        switch (type) {

            case Notification.TYPE_BOOKING_CREATED:

                iconText = "📅";
                break;

            case Notification.TYPE_BOOKING_CONFIRMED:

                iconText = "✅";
                break;

            case Notification.TYPE_BOOKING_CANCELLED:

                iconText = "❌";
                break;

            case Notification.TYPE_BOOKING_COMPLETED:

                iconText = "⭐";
                break;

            case Notification.TYPE_BOOKING_REMINDER:

                iconText = "⏰";
                break;

            case Notification.TYPE_BOOKING_RESCHEDULED:

                iconText = "🔄";
                break;

            case Notification.TYPE_RESCHEDULE_REQUESTED:

                iconText = "📩";
                break;

            case Notification.TYPE_RESCHEDULE_ACCEPTED:

                iconText = "✅";
                break;

            case Notification.TYPE_RESCHEDULE_REJECTED:

                iconText = "❌";
                break;

            default:

                iconText = "🔔";
                break;
        }

        holder.txtCustomerNotificationIcon.setText(
                iconText
        );

        holder.txtCustomerNotificationIcon
                .setContentDescription(
                        notification.getTypeDisplayName()
                );
    }

    private void updateReadStatus(
            NotificationViewHolder holder,
            Notification notification
    ) {

        Context context =
                holder.itemView.getContext();

        if (notification.isRead()) {

            holder.cardCustomerNotificationUnreadDot
                    .setVisibility(
                            View.GONE
                    );

            holder.cardCustomerNotification
                    .setCardBackgroundColor(
                            ContextCompat.getColor(
                                    context,
                                    R.color.surface
                            )
                    );

            holder.cardCustomerNotification
                    .setStrokeColor(
                            ContextCompat.getColor(
                                    context,
                                    R.color.border_default
                            )
                    );

            holder.txtCustomerNotificationTitle
                    .setTypeface(
                            null,
                            Typeface.NORMAL
                    );

        } else {

            holder.cardCustomerNotificationUnreadDot
                    .setVisibility(
                            View.VISIBLE
                    );

            holder.cardCustomerNotification
                    .setCardBackgroundColor(
                            ContextCompat.getColor(
                                    context,
                                    R.color.primary_light
                            )
                    );

            holder.cardCustomerNotification
                    .setStrokeColor(
                            ContextCompat.getColor(
                                    context,
                                    R.color.primary
                            )
                    );

            holder.txtCustomerNotificationTitle
                    .setTypeface(
                            null,
                            Typeface.BOLD
                    );
        }
    }

    private String formatNotificationTime(
            long createdAtMillis
    ) {

        if (createdAtMillis <= 0) {

            return "--";
        }

        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        "dd/MM/yyyy - HH:mm",
                        new Locale("vi", "VN")
                );

        Date date = new Date(
                createdAtMillis
        );

        return formatter.format(date);
    }

    public static class NotificationViewHolder
            extends RecyclerView.ViewHolder {

        private final MaterialCardView
                cardCustomerNotification;

        private final TextView
                txtCustomerNotificationIcon;

        private final TextView
                txtCustomerNotificationType;

        private final TextView
                txtCustomerNotificationTitle;

        private final TextView
                txtCustomerNotificationMessage;

        private final TextView
                txtCustomerNotificationTime;

        private final MaterialCardView
                cardCustomerNotificationUnreadDot;

        public NotificationViewHolder(
                @NonNull View itemView
        ) {

            super(itemView);

            cardCustomerNotification =
                    itemView.findViewById(
                            R.id.cardCustomerNotification
                    );

            txtCustomerNotificationIcon =
                    itemView.findViewById(
                            R.id.txtCustomerNotificationIcon
                    );

            txtCustomerNotificationType =
                    itemView.findViewById(
                            R.id.txtCustomerNotificationType
                    );

            txtCustomerNotificationTitle =
                    itemView.findViewById(
                            R.id.txtCustomerNotificationTitle
                    );

            txtCustomerNotificationMessage =
                    itemView.findViewById(
                            R.id.txtCustomerNotificationMessage
                    );

            txtCustomerNotificationTime =
                    itemView.findViewById(
                            R.id.txtCustomerNotificationTime
                    );

            cardCustomerNotificationUnreadDot =
                    itemView.findViewById(
                            R.id.cardCustomerNotificationUnreadDot
                    );
        }
    }
}