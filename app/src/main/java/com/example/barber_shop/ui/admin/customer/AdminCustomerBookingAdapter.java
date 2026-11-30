
package com.example.barber_shop.ui.admin.customer;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import com.example.barber_shop.R;
import com.example.barber_shop.data.model.Booking;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

import java.text.NumberFormat;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public final class AdminCustomerBookingAdapter
        extends RecyclerView.Adapter<AdminCustomerBookingAdapter.BookingViewHolder> {

    public interface OnBookingClickListener {
        void onBookingClick(@NonNull Booking booking);
    }

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private static final Locale DATE_LOCALE = Locale.US;

    private final List<BookingItem> bookingItems = new ArrayList<>();

    @Nullable
    private final OnBookingClickListener clickListener;

    private boolean interactionEnabled = true;

    private static final class BookingItem {

        private final Booking booking;
        private final String bookingCode;
        private final String customerId;
        private final String serviceName;
        private final String branchName;
        private final String barberName;
        private final String bookingDate;
        private final String bookingTime;
        private final String status;
        private final int durationMinutes;
        private final long totalPrice;

        private BookingItem(@NonNull Booking booking) {
            this.booking = booking;
            this.bookingCode = booking.getBookingCode();
            this.customerId = booking.getCustomerId();
            this.serviceName = booking.getServiceName();
            this.branchName = booking.getBranchName();
            this.barberName = booking.getBarberName();
            this.bookingDate = booking.getBookingDate();
            this.bookingTime = booking.getBookingTime();
            this.status = booking.getStatus();
            this.durationMinutes = booking.getDurationMinutes();
            this.totalPrice = booking.getTotalPrice();
        }

        private boolean hasSameContent(@NonNull BookingItem other) {
            return Objects.equals(bookingCode, other.bookingCode)
                    && Objects.equals(customerId, other.customerId)
                    && Objects.equals(serviceName, other.serviceName)
                    && Objects.equals(branchName, other.branchName)
                    && Objects.equals(barberName, other.barberName)
                    && Objects.equals(bookingDate, other.bookingDate)
                    && Objects.equals(bookingTime, other.bookingTime)
                    && Objects.equals(status, other.status)
                    && durationMinutes == other.durationMinutes
                    && totalPrice == other.totalPrice;
        }
    }

    public AdminCustomerBookingAdapter(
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
        View view = LayoutInflater.from(
                parent.getContext()
        ).inflate(
                R.layout.item_admin_customer_booking,
                parent,
                false
        );

        return new BookingViewHolder(view);
    }

    @Override
    public void onBindViewHolder(
            @NonNull BookingViewHolder holder,
            int position
    ) {
        BookingItem item = bookingItems.get(position);

        bindBookingInformation(holder, item);
        bindBookingStatus(holder, item.status);
        bindClickListener(holder);
    }

    @Override
    public int getItemCount() {
        return bookingItems.size();
    }

    public void updateBookings(
            @Nullable List<Booking> bookings
    ) {
        List<BookingItem> updatedItems = new ArrayList<>();

        if (bookings != null) {
            for (Booking booking : bookings) {
                if (booking != null) {
                    updatedItems.add(new BookingItem(booking));
                }
            }
        }

        List<BookingItem> oldItems =
                new ArrayList<>(bookingItems);

        DiffUtil.DiffResult diffResult =
                DiffUtil.calculateDiff(
                        new DiffUtil.Callback() {

                            @Override
                            public int getOldListSize() {
                                return oldItems.size();
                            }

                            @Override
                            public int getNewListSize() {
                                return updatedItems.size();
                            }

                            @Override
                            public boolean areItemsTheSame(
                                    int oldItemPosition,
                                    int newItemPosition
                            ) {
                                BookingItem oldItem =
                                        oldItems.get(oldItemPosition);

                                BookingItem newItem =
                                        updatedItems.get(newItemPosition);

                                if (oldItem.bookingCode == null
                                        || newItem.bookingCode == null) {
                                    return oldItem.booking == newItem.booking;
                                }

                                return oldItem.bookingCode.equals(
                                        newItem.bookingCode
                                );
                            }

                            @Override
                            public boolean areContentsTheSame(
                                    int oldItemPosition,
                                    int newItemPosition
                            ) {
                                return oldItems.get(oldItemPosition)
                                        .hasSameContent(
                                                updatedItems.get(newItemPosition)
                                        );
                            }
                        }
                );

        bookingItems.clear();
        bookingItems.addAll(updatedItems);

        diffResult.dispatchUpdatesTo(this);
    }

    public void clearBookings() {
        updateBookings(null);
    }

    public void setInteractionEnabled(boolean enabled) {
        if (interactionEnabled == enabled) {
            return;
        }

        interactionEnabled = enabled;
        notifyDataSetChanged();
    }

    private void bindBookingInformation(
            @NonNull BookingViewHolder holder,
            @NonNull BookingItem item
    ) {
        holder.txtBookingCode.setText(
                "Mã lịch hẹn: " + displayText(
                        item.bookingCode,
                        "—"
                )
        );

        holder.txtServiceName.setText(
                displayText(
                        item.serviceName,
                        "Chưa có thông tin dịch vụ"
                )
        );

        holder.txtBranchName.setText(
                displayText(
                        item.branchName,
                        "Chưa cập nhật"
                )
        );

        holder.txtBarberName.setText(
                displayText(
                        item.barberName,
                        "Chưa cập nhật"
                )
        );

        holder.txtBookingDate.setText(
                formatBookingDate(item.bookingDate)
        );

        holder.txtBookingTime.setText(
                displayText(
                        item.bookingTime,
                        "—"
                )
        );

        if (item.durationMinutes > 0) {
            holder.txtDuration.setText(
                    String.format(
                            VIETNAM_LOCALE,
                            "%d phút",
                            item.durationMinutes
                    )
            );
        } else {
            holder.txtDuration.setText("—");
        }

        holder.txtTotalPrice.setText(
                formatPrice(item.totalPrice)
        );
    }

    private void bindBookingStatus(
            @NonNull BookingViewHolder holder,
            @Nullable String status
    ) {
        Context context = holder.itemView.getContext();

        int colorRes;
        String statusText;

        if (Booking.STATUS_PENDING.equals(status)) {
            colorRes = R.color.status_pending;
            statusText = "Chờ xác nhận";

        } else if (Booking.STATUS_CONFIRMED.equals(status)) {
            colorRes = R.color.status_confirmed;
            statusText = "Đã xác nhận";

        } else if (Booking.STATUS_COMPLETED.equals(status)) {
            colorRes = R.color.status_completed;
            statusText = "Đã hoàn thành";

        } else if (Booking.STATUS_CANCELLED.equals(status)) {
            colorRes = R.color.status_cancelled;
            statusText = "Đã hủy";

        } else {
            colorRes = R.color.text_secondary;
            statusText = "Không xác định";
        }

        int statusColor = ContextCompat.getColor(
                context,
                colorRes
        );

        int surfaceColor = ContextCompat.getColor(
                context,
                R.color.surface
        );

        holder.txtStatus.setText(statusText);
        holder.txtStatus.setTextColor(statusColor);

        holder.cardStatus.setCardBackgroundColor(
                ColorUtils.blendARGB(
                        surfaceColor,
                        statusColor,
                        0.12f
                )
        );
    }

    private void bindClickListener(
            @NonNull BookingViewHolder holder
    ) {
        boolean clickable =
                interactionEnabled && clickListener != null;

        holder.cardBooking.setEnabled(clickable);
        holder.cardBooking.setClickable(clickable);
        holder.btnDetail.setEnabled(clickable);

        View.OnClickListener listener = view -> {
            if (!interactionEnabled
                    || clickListener == null) {
                return;
            }

            int position = holder.getBindingAdapterPosition();

            if (position == RecyclerView.NO_POSITION
                    || position >= bookingItems.size()) {
                return;
            }

            Booking booking = bookingItems.get(position).booking;

            clickListener.onBookingClick(booking);
        };

        holder.cardBooking.setOnClickListener(
                clickable ? listener : null
        );

        holder.btnDetail.setOnClickListener(
                clickable ? listener : null
        );
    }

    @NonNull
    private static String formatBookingDate(
            @Nullable String bookingDate
    ) {
        String normalizedDate = normalize(bookingDate);

        if (normalizedDate == null) {
            return "—";
        }

        SimpleDateFormat inputFormat =
                new SimpleDateFormat(
                        "yyyy-MM-dd",
                        DATE_LOCALE
                );

        SimpleDateFormat outputFormat =
                new SimpleDateFormat(
                        "dd/MM/yyyy",
                        VIETNAM_LOCALE
                );

        inputFormat.setLenient(false);

        try {
            Date parsedDate = inputFormat.parse(normalizedDate);

            if (parsedDate != null) {
                return outputFormat.format(parsedDate);
            }
        } catch (ParseException exception) {
            return normalizedDate;
        }

        return normalizedDate;
    }

    @NonNull
    private static String formatPrice(long totalPrice) {
        if (totalPrice < 0L) {
            return "—";
        }

        NumberFormat numberFormat =
                NumberFormat.getNumberInstance(
                        VIETNAM_LOCALE
                );

        numberFormat.setMaximumFractionDigits(0);

        return numberFormat.format(totalPrice) + " đ";
    }

    @NonNull
    private static String displayText(
            @Nullable String value,
            @NonNull String fallback
    ) {
        String normalized = normalize(value);

        return normalized == null ? fallback : normalized;
    }

    @Nullable
    private static String normalize(
            @Nullable String value
    ) {
        if (value == null) {
            return null;
        }

        String result = value.trim();

        return result.isEmpty() ? null : result;
    }

    static final class BookingViewHolder
            extends RecyclerView.ViewHolder {

        private final MaterialCardView cardBooking;
        private final MaterialCardView cardStatus;

        private final TextView txtBookingCode;
        private final TextView txtStatus;
        private final TextView txtServiceName;
        private final TextView txtBranchName;
        private final TextView txtBarberName;
        private final TextView txtBookingDate;
        private final TextView txtBookingTime;
        private final TextView txtDuration;
        private final TextView txtTotalPrice;

        private final MaterialButton btnDetail;

        private BookingViewHolder(
                @NonNull View itemView
        ) {
            super(itemView);

            cardBooking = itemView.findViewById(
                    R.id.cardAdminCustomerBookingItem
            );

            cardStatus = itemView.findViewById(
                    R.id.cardAdminCustomerBookingStatus
            );

            txtBookingCode = itemView.findViewById(
                    R.id.txtAdminCustomerBookingCode
            );

            txtStatus = itemView.findViewById(
                    R.id.txtAdminCustomerBookingStatus
            );

            txtServiceName = itemView.findViewById(
                    R.id.txtAdminCustomerBookingServiceName
            );

            txtBranchName = itemView.findViewById(
                    R.id.txtAdminCustomerBookingBranchName
            );

            txtBarberName = itemView.findViewById(
                    R.id.txtAdminCustomerBookingBarberName
            );

            txtBookingDate = itemView.findViewById(
                    R.id.txtAdminCustomerBookingDate
            );

            txtBookingTime = itemView.findViewById(
                    R.id.txtAdminCustomerBookingTime
            );

            txtDuration = itemView.findViewById(
                    R.id.txtAdminCustomerBookingDuration
            );

            txtTotalPrice = itemView.findViewById(
                    R.id.txtAdminCustomerBookingTotalPrice
            );

            btnDetail = itemView.findViewById(
                    R.id.btnAdminCustomerBookingDetail
            );
        }
    }
}
