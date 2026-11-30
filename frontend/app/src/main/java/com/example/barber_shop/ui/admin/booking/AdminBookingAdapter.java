
package com.example.barber_shop.ui.admin.booking;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import com.example.barber_shop.R;
import com.example.barber_shop.data.model.Booking;
import com.google.android.material.card.MaterialCardView;

import java.text.NumberFormat;
import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

public final class AdminBookingAdapter
        extends RecyclerView.Adapter<AdminBookingAdapter.BookingViewHolder> {

    public interface OnBookingClickListener {
        void onBookingClick(@NonNull Booking booking);
    }

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private final List<Booking> bookings = new ArrayList<>();

    private final Map<String, String> customerNames =
            new HashMap<>();

    private final Map<String, String> customerPhones =
            new HashMap<>();

    @Nullable
    private final OnBookingClickListener clickListener;

    private boolean interactionEnabled = true;

    public AdminBookingAdapter(
            @Nullable OnBookingClickListener listener
    ) {
        this.clickListener = listener;
    }

    @NonNull
    @Override
    public BookingViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        View itemView = LayoutInflater.from(
                parent.getContext()
        ).inflate(
                R.layout.item_admin_booking,
                parent,
                false
        );

        return new BookingViewHolder(itemView);
    }

    @Override
    public void onBindViewHolder(
            @NonNull BookingViewHolder holder,
            int position
    ) {
        Booking booking = bookings.get(position);

        bindBookingCode(holder, booking);
        bindCustomerInfo(holder, booking);
        bindServiceInfo(holder, booking);
        bindDateTime(holder, booking);
        bindPrice(holder, booking);
        bindStatus(holder, booking);
        bindClickListener(holder, booking);
    }

    @Override
    public int getItemCount() {
        return bookings.size();
    }

    public void updateCustomerReferenceData(
            @Nullable Map<String, String> names,
            @Nullable Map<String, String> phones
    ) {
        customerNames.clear();
        customerPhones.clear();

        copyReferenceData(names, customerNames);
        copyReferenceData(phones, customerPhones);

        notifyDataSetChanged();
    }

    public void updateBookings(
            @NonNull List<Booking> newBookings
    ) {
        List<Booking> previousBookings =
                new ArrayList<>(bookings);

        List<Booking> updatedBookings =
                new ArrayList<>();

        for (Booking booking : newBookings) {
            if (booking != null) {
                updatedBookings.add(booking);
            }
        }

        DiffUtil.DiffResult diffResult =
                DiffUtil.calculateDiff(
                        new DiffUtil.Callback() {

                            @Override
                            public int getOldListSize() {
                                return previousBookings.size();
                            }

                            @Override
                            public int getNewListSize() {
                                return updatedBookings.size();
                            }

                            @Override
                            public boolean areItemsTheSame(
                                    int oldItemPosition,
                                    int newItemPosition
                            ) {
                                Booking oldBooking =
                                        previousBookings.get(
                                                oldItemPosition
                                        );

                                Booking newBooking =
                                        updatedBookings.get(
                                                newItemPosition
                                        );

                                return Objects.equals(
                                        oldBooking.getBookingCode(),
                                        newBooking.getBookingCode()
                                );
                            }

                            @Override
                            public boolean areContentsTheSame(
                                    int oldItemPosition,
                                    int newItemPosition
                            ) {
                                Booking oldBooking =
                                        previousBookings.get(
                                                oldItemPosition
                                        );

                                Booking newBooking =
                                        updatedBookings.get(
                                                newItemPosition
                                        );

                                return isSameBooking(
                                        oldBooking,
                                        newBooking
                                );
                            }
                        }
                );

        bookings.clear();
        bookings.addAll(updatedBookings);

        diffResult.dispatchUpdatesTo(this);
    }

    public void clearBookings() {
        updateBookings(new ArrayList<>());
    }

    public void setInteractionEnabled(boolean enabled) {
        if (interactionEnabled == enabled) {
            return;
        }

        interactionEnabled = enabled;
        notifyDataSetChanged();
    }

    private void bindBookingCode(
            @NonNull BookingViewHolder holder,
            @NonNull Booking booking
    ) {
        holder.txtBookingCode.setText(
                "Mã lịch hẹn: "
                        + displayText(
                        booking.getBookingCode(),
                        "—"
                )
        );
    }

    private void bindCustomerInfo(
            @NonNull BookingViewHolder holder,
            @NonNull Booking booking
    ) {
        String customerId = booking.getCustomerId();

        String customerName = resolveCustomerName(
                customerId
        );

        String customerPhone = resolveCustomerPhone(
                customerId
        );

        holder.txtCustomerName.setText(
                customerName
        );

        if (customerPhone == null) {
            holder.layoutCustomerPhone.setVisibility(
                    View.GONE
            );

            holder.txtCustomerPhone.setText("");
        } else {
            holder.layoutCustomerPhone.setVisibility(
                    View.VISIBLE
            );

            holder.txtCustomerPhone.setText(
                    customerPhone
            );
        }
    }

    private void bindServiceInfo(
            @NonNull BookingViewHolder holder,
            @NonNull Booking booking
    ) {
        holder.txtBranch.setText(
                displayText(
                        booking.getBranchName(),
                        displayText(
                                booking.getBranchId(),
                                "Chưa xác định"
                        )
                )
        );

        holder.txtService.setText(
                displayText(
                        booking.getServiceName(),
                        displayText(
                                booking.getServiceId(),
                                "Chưa xác định"
                        )
                )
        );

        holder.txtBarber.setText(
                displayText(
                        booking.getBarberName(),
                        displayText(
                                booking.getBarberId(),
                                "Chưa xác định"
                        )
                )
        );
    }

    private void bindDateTime(
            @NonNull BookingViewHolder holder,
            @NonNull Booking booking
    ) {
        holder.txtDate.setText(
                formatBookingDate(
                        booking.getBookingDate()
                )
        );

        holder.txtTime.setText(
                displayText(
                        booking.getBookingTime(),
                        "—"
                )
        );
    }

    private void bindPrice(
            @NonNull BookingViewHolder holder,
            @NonNull Booking booking
    ) {
        holder.txtTotalPrice.setText(
                formatCurrency(
                        booking.getTotalPrice()
                )
        );
    }

    private void bindStatus(
            @NonNull BookingViewHolder holder,
            @NonNull Booking booking
    ) {
        Context context = holder.itemView.getContext();

        int statusColor = getStatusColor(
                context,
                booking.getStatus()
        );

        int surfaceColor = ContextCompat.getColor(
                context,
                R.color.surface
        );

        holder.txtStatus.setText(
                booking.getStatusDisplayName()
        );

        holder.txtStatus.setTextColor(
                statusColor
        );

        holder.cardStatus.setCardBackgroundColor(
                ColorUtils.blendARGB(
                        surfaceColor,
                        statusColor,
                        0.12f
                )
        );
    }

    private void bindClickListener(
            @NonNull BookingViewHolder holder,
            @NonNull Booking booking
    ) {
        boolean clickable =
                interactionEnabled && clickListener != null;

        holder.cardBooking.setEnabled(
                clickable
        );

        holder.cardBooking.setClickable(
                clickable
        );

        holder.cardBooking.setContentDescription(
                "Lịch hẹn "
                        + displayText(
                        booking.getBookingCode(),
                        "không có mã"
                )
                        + ", "
                        + resolveCustomerName(
                        booking.getCustomerId()
                )
                        + ", "
                        + formatBookingDate(
                        booking.getBookingDate()
                )
                        + ", "
                        + booking.getStatusDisplayName()
        );

        holder.cardBooking.setOnClickListener(view -> {
            if (!interactionEnabled
                    || clickListener == null) {
                return;
            }

            Booking selectedBooking = getBookingAt(
                    holder
            );

            if (selectedBooking == null) {
                return;
            }

            clickListener.onBookingClick(
                    selectedBooking
            );
        });
    }

    @Nullable
    private Booking getBookingAt(
            @NonNull BookingViewHolder holder
    ) {
        int position = holder.getBindingAdapterPosition();

        if (position == RecyclerView.NO_POSITION
                || position < 0
                || position >= bookings.size()) {
            return null;
        }

        return bookings.get(position);
    }

    @NonNull
    private String resolveCustomerName(
            @Nullable String customerId
    ) {
        String key = normalizeKey(customerId);

        if (key != null) {
            String customerName = normalizeText(
                    customerNames.get(key)
            );

            if (customerName != null) {
                return customerName;
            }
        }

        String normalizedId = normalizeText(customerId);

        if (normalizedId != null) {
            return "Khách hàng (ID: "
                    + normalizedId
                    + ")";
        }

        return "Chưa có thông tin khách hàng";
    }

    @Nullable
    private String resolveCustomerPhone(
            @Nullable String customerId
    ) {
        String key = normalizeKey(customerId);

        if (key == null) {
            return null;
        }

        return normalizeText(
                customerPhones.get(key)
        );
    }

    @NonNull
    private static String formatBookingDate(
            @Nullable String isoDate
    ) {
        String dateText = normalizeText(isoDate);

        if (dateText == null) {
            return "—";
        }

        SimpleDateFormat source = new SimpleDateFormat(
                "yyyy-MM-dd",
                Locale.US
        );

        SimpleDateFormat destination = new SimpleDateFormat(
                "dd/MM/yyyy",
                VIETNAM_LOCALE
        );

        source.setLenient(false);

        ParsePosition parsePosition =
                new ParsePosition(0);

        Date parsedDate = source.parse(
                dateText,
                parsePosition
        );

        if (parsedDate == null
                || parsePosition.getIndex() != dateText.length()) {
            return dateText;
        }

        return destination.format(
                parsedDate
        );
    }

    @NonNull
    private static String formatCurrency(
            long amount
    ) {
        NumberFormat formatter =
                NumberFormat.getNumberInstance(
                        VIETNAM_LOCALE
                );

        formatter.setMaximumFractionDigits(0);
        formatter.setMinimumFractionDigits(0);

        return formatter.format(amount) + " ₫";
    }

    private static int getStatusColor(
            @NonNull Context context,
            @Nullable String status
    ) {
        int colorResId;

        if (Booking.STATUS_PENDING.equals(status)) {
            colorResId = R.color.status_pending;
        } else if (Booking.STATUS_CONFIRMED.equals(status)) {
            colorResId = R.color.status_confirmed;
        } else if (Booking.STATUS_COMPLETED.equals(status)) {
            colorResId = R.color.status_completed;
        } else if (Booking.STATUS_CANCELLED.equals(status)) {
            colorResId = R.color.status_cancelled;
        } else {
            colorResId = R.color.text_secondary;
        }

        return ContextCompat.getColor(
                context,
                colorResId
        );
    }

    private static boolean isSameBooking(
            @NonNull Booking first,
            @NonNull Booking second
    ) {
        return Objects.equals(
                first.getBookingCode(),
                second.getBookingCode()
        )
                && Objects.equals(
                first.getCustomerId(),
                second.getCustomerId()
        )
                && Objects.equals(
                first.getBranchId(),
                second.getBranchId()
        )
                && Objects.equals(
                first.getServiceId(),
                second.getServiceId()
        )
                && Objects.equals(
                first.getBarberId(),
                second.getBarberId()
        )
                && Objects.equals(
                first.getBranchName(),
                second.getBranchName()
        )
                && Objects.equals(
                first.getServiceName(),
                second.getServiceName()
        )
                && Objects.equals(
                first.getBarberName(),
                second.getBarberName()
        )
                && Objects.equals(
                first.getBookingDate(),
                second.getBookingDate()
        )
                && Objects.equals(
                first.getBookingTime(),
                second.getBookingTime()
        )
                && first.getDurationMinutes()
                == second.getDurationMinutes()
                && first.getTotalPrice()
                == second.getTotalPrice()
                && Objects.equals(
                first.getStatus(),
                second.getStatus()
        )
                && first.getCreatedAtMillis()
                == second.getCreatedAtMillis();
    }

    private static void copyReferenceData(
            @Nullable Map<String, String> source,
            @NonNull Map<String, String> destination
    ) {
        if (source == null) {
            return;
        }

        for (Map.Entry<String, String> entry : source.entrySet()) {
            String key = normalizeKey(
                    entry.getKey()
            );

            String value = normalizeText(
                    entry.getValue()
            );

            if (key != null && value != null) {
                destination.put(key, value);
            }
        }
    }

    @NonNull
    private static String displayText(
            @Nullable String value,
            @NonNull String fallback
    ) {
        String normalized = normalizeText(value);

        return normalized == null
                ? fallback
                : normalized;
    }

    @Nullable
    private static String normalizeText(
            @Nullable String value
    ) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }

        return value.trim();
    }

    @Nullable
    private static String normalizeKey(
            @Nullable String value
    ) {
        String normalized = normalizeText(
                value
        );

        return normalized == null
                ? null
                : normalized.toLowerCase(Locale.ROOT);
    }

    static final class BookingViewHolder
            extends RecyclerView.ViewHolder {

        private final MaterialCardView cardBooking;
        private final MaterialCardView cardStatus;

        private final TextView txtBookingCode;
        private final TextView txtStatus;
        private final TextView txtCustomerName;
        private final TextView txtCustomerPhone;
        private final TextView txtBranch;
        private final TextView txtService;
        private final TextView txtBarber;
        private final TextView txtDate;
        private final TextView txtTime;
        private final TextView txtTotalPrice;

        private final LinearLayout layoutCustomerPhone;

        private BookingViewHolder(
                @NonNull View itemView
        ) {
            super(itemView);

            cardBooking = itemView.findViewById(
                    R.id.cardAdminBookingItem
            );

            cardStatus = itemView.findViewById(
                    R.id.cardAdminBookingStatus
            );

            txtBookingCode = itemView.findViewById(
                    R.id.txtAdminBookingCode
            );

            txtStatus = itemView.findViewById(
                    R.id.txtAdminBookingStatus
            );

            txtCustomerName = itemView.findViewById(
                    R.id.txtAdminBookingCustomerName
            );

            txtCustomerPhone = itemView.findViewById(
                    R.id.txtAdminBookingCustomerPhone
            );

            txtBranch = itemView.findViewById(
                    R.id.txtAdminBookingBranch
            );

            txtService = itemView.findViewById(
                    R.id.txtAdminBookingService
            );

            txtBarber = itemView.findViewById(
                    R.id.txtAdminBookingBarber
            );

            txtDate = itemView.findViewById(
                    R.id.txtAdminBookingDate
            );

            txtTime = itemView.findViewById(
                    R.id.txtAdminBookingTime
            );

            txtTotalPrice = itemView.findViewById(
                    R.id.txtAdminBookingTotalPrice
            );

            layoutCustomerPhone = itemView.findViewById(
                    R.id.layoutAdminBookingCustomerPhone
            );
        }
    }
}
