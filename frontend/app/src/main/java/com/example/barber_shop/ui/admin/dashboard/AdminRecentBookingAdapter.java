
package com.example.barber_shop.ui.admin.dashboard;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.barber_shop.R;
import com.example.barber_shop.data.remote.dto.response.BookingResponse;

import java.text.NumberFormat;
import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

public class AdminRecentBookingAdapter extends
        RecyclerView.Adapter<AdminRecentBookingAdapter.BookingViewHolder> {

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private static final TimeZone VIETNAM_TIME_ZONE =
            TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    private final List<BookingResponse> bookings =
            new ArrayList<>();

    public void setBookings(List<BookingResponse> newBookings) {

        bookings.clear();

        if (newBookings != null) {
            bookings.addAll(newBookings);
        }

        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public BookingViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(
                        R.layout.item_admin_booking,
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
        holder.bind(bookings.get(position));
    }

    @Override
    public int getItemCount() {
        return bookings.size();
    }

    static class BookingViewHolder
            extends RecyclerView.ViewHolder {

        private final TextView txtCode;
        private final TextView txtCustomer;
        private final TextView txtBranch;
        private final TextView txtService;
        private final TextView txtBarber;
        private final TextView txtDate;
        private final TextView txtTime;
        private final TextView txtPrice;
        private final TextView txtStatus;

        BookingViewHolder(@NonNull View itemView) {
            super(itemView);

            txtCode = itemView.findViewById(
                    R.id.txtAdminBookingCode
            );

            txtCustomer = itemView.findViewById(
                    R.id.txtAdminBookingCustomerName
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

            txtPrice = itemView.findViewById(
                    R.id.txtAdminBookingTotalPrice
            );

            txtStatus = itemView.findViewById(
                    R.id.txtAdminBookingStatus
            );

            itemView.findViewById(
                    R.id.layoutAdminBookingCustomerPhone
            ).setVisibility(View.GONE);

            itemView.findViewById(
                    R.id.txtAdminBookingDetailAction
            ).setVisibility(View.GONE);

            itemView.setClickable(false);
            itemView.setFocusable(false);
        }

        void bind(BookingResponse booking) {

            txtCode.setText(
                    "Mã lịch hẹn: " + safeText(booking.getId())
            );

            txtCustomer.setText(
                    "ID: " + safeText(booking.getCustomerId())
            );

            txtBranch.setText(
                    "ID: " + safeText(booking.getBranchId())
            );

            txtService.setText(
                    "ID: " + safeText(booking.getServiceId())
            );

            txtBarber.setText(
                    "ID: " + safeText(booking.getBarberId())
            );

            txtDate.setText(
                    formatDateTime(
                            booking.getStartAt(),
                            "dd/MM/yyyy"
                    )
            );

            txtTime.setText(
                    formatDateTime(
                            booking.getStartAt(),
                            "HH:mm"
                    )
                            + " - "
                            + formatDateTime(
                            booking.getEndAt(),
                            "HH:mm"
                    )
            );

            txtPrice.setText(
                    NumberFormat
                            .getIntegerInstance(VIETNAM_LOCALE)
                            .format(booking.getFinalPrice())
                            + " đ"
            );

            bindStatus(booking.getStatus());
        }

        private void bindStatus(String status) {

            String label = "Không xác định";
            int color = R.color.text_secondary;

            if (BookingResponse.STATUS_PENDING.equals(status)) {
                label = "Chờ xác nhận";
                color = R.color.status_pending;

            } else if (BookingResponse.STATUS_CONFIRMED.equals(status)) {
                label = "Đã xác nhận";
                color = R.color.status_confirmed;

            } else if (BookingResponse.STATUS_IN_PROGRESS.equals(status)) {
                label = "Đang thực hiện";
                color = R.color.status_in_progress;

            } else if (BookingResponse.STATUS_COMPLETED.equals(status)) {
                label = "Đã hoàn thành";
                color = R.color.status_completed;

            } else if (BookingResponse.STATUS_CANCELLED.equals(status)) {
                label = "Đã hủy";
                color = R.color.status_cancelled;
            }

            txtStatus.setText(label);

            txtStatus.setTextColor(
                    ContextCompat.getColor(
                            itemView.getContext(),
                            color
                    )
            );
        }
    }

    private static String safeText(String value) {
        return value == null || value.trim().isEmpty()
                ? "—"
                : value.trim();
    }

    private static String formatDateTime(
            String value,
            String outputPattern
    ) {
        if (value == null || value.trim().isEmpty()) {
            return "—";
        }

        String[] patterns = {
                "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
                "yyyy-MM-dd'T'HH:mm:ssXXX"
        };

        for (String pattern : patterns) {

            SimpleDateFormat input =
                    new SimpleDateFormat(
                            pattern,
                            Locale.US
                    );

            input.setLenient(false);

            ParsePosition position = new ParsePosition(0);

            Date date = input.parse(value, position);

            if (date == null
                    || position.getIndex() != value.length()) {
                continue;
            }

            SimpleDateFormat output =
                    new SimpleDateFormat(
                            outputPattern,
                            VIETNAM_LOCALE
                    );

            output.setTimeZone(VIETNAM_TIME_ZONE);

            return output.format(date);
        }

        return "—";
    }
}
