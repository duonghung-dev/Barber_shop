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
import com.example.barber_shop.data.remote.dto.request.CreateRescheduleRequest;
import com.example.barber_shop.data.remote.dto.response.BarberResponse;
import com.example.barber_shop.data.remote.dto.response.BookingResponse;
import com.example.barber_shop.data.remote.dto.response.BranchResponse;
import com.example.barber_shop.data.remote.dto.response.ServiceResponse;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TimeZone;

public final class AdminCustomerBookingAdapter
        extends RecyclerView.Adapter<
        AdminCustomerBookingAdapter.BookingViewHolder> {

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private static final TimeZone VIETNAM_TIME_ZONE =
            TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    public interface OnBookingClickListener {

        void onBookingClick(
                @NonNull BookingResponse booking
        );
    }

    private final List<BookingResponse> bookings =
            new ArrayList<>();

    private final Map<String, String> branchNames =
            new HashMap<>();

    private final Map<String, String> barberNames =
            new HashMap<>();

    private final Map<String, String> serviceNames =
            new HashMap<>();

    @Nullable
    private final OnBookingClickListener clickListener;

    private boolean interactionEnabled = true;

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
        View itemView = LayoutInflater
                .from(parent.getContext())
                .inflate(
                        R.layout.item_admin_customer_booking,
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
        BookingResponse booking =
                bookings.get(position);

        bindBookingInformation(holder, booking);

        bindBookingDateTime(holder, booking);

        bindBookingStatus(holder, booking.getStatus());

        bindPromotion(holder, booking);

        bindCancellation(holder, booking);

        bindClickListener(holder);
    }

    @Override
    public int getItemCount() {
        return bookings.size();
    }

    @Override
    public void onViewRecycled(
            @NonNull BookingViewHolder holder
    ) {
        holder.cardBooking.setOnClickListener(null);

        holder.btnDetail.setOnClickListener(null);

        super.onViewRecycled(holder);
    }

    public void updateReferenceData(
            @Nullable List<BranchResponse> branches,
            @Nullable List<BarberResponse> barbers,
            @Nullable List<ServiceResponse> services
    ) {
        branchNames.clear();

        barberNames.clear();

        serviceNames.clear();

        if (branches != null) {

            for (BranchResponse branch : branches) {

                if (branch != null) {

                    putReference(
                            branchNames,
                            branch.getId(),
                            branch.getName()
                    );
                }
            }
        }

        if (barbers != null) {

            for (BarberResponse barber : barbers) {

                if (barber != null) {

                    putReference(
                            barberNames,
                            barber.getId(),
                            barber.getName()
                    );
                }
            }
        }

        if (services != null) {

            for (ServiceResponse service : services) {

                if (service != null) {

                    putReference(
                            serviceNames,
                            service.getId(),
                            service.getName()
                    );
                }
            }
        }

        notifyDataSetChanged();
    }

    public void clearReferenceData() {

        branchNames.clear();

        barberNames.clear();

        serviceNames.clear();

        notifyDataSetChanged();
    }

    public void updateBookings(
            @Nullable List<BookingResponse> newBookings
    ) {
        List<BookingResponse> updatedBookings =
                new ArrayList<>();

        Set<String> bookingIds =
                new HashSet<>();

        if (newBookings != null) {

            for (BookingResponse booking : newBookings) {

                if (booking == null) {

                    continue;
                }

                String bookingId =
                        AdminCustomerAdapter.normalizeId(
                                booking.getId()
                        );

                if (bookingId == null
                        || !bookingIds.add(bookingId)) {

                    continue;
                }

                updatedBookings.add(booking);
            }
        }

        List<BookingResponse> oldBookings =
                new ArrayList<>(bookings);

        DiffUtil.DiffResult diffResult =
                DiffUtil.calculateDiff(
                        new DiffUtil.Callback() {

                            @Override
                            public int getOldListSize() {

                                return oldBookings.size();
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
                                BookingResponse oldBooking =
                                        oldBookings.get(
                                                oldItemPosition
                                        );

                                BookingResponse newBooking =
                                        updatedBookings.get(
                                                newItemPosition
                                        );

                                return sameId(
                                        oldBooking.getId(),
                                        newBooking.getId()
                                );
                            }

                            @Override
                            public boolean areContentsTheSame(
                                    int oldItemPosition,
                                    int newItemPosition
                            ) {
                                return isSameContent(
                                        oldBookings.get(
                                                oldItemPosition
                                        ),
                                        updatedBookings.get(
                                                newItemPosition
                                        )
                                );
                            }
                        }
                );

        bookings.clear();

        bookings.addAll(updatedBookings);

        diffResult.dispatchUpdatesTo(this);
    }

    public void clearBookings() {

        updateBookings(null);
    }

    public void setInteractionEnabled(
            boolean enabled
    ) {
        if (interactionEnabled == enabled) {

            return;
        }

        interactionEnabled = enabled;

        notifyDataSetChanged();
    }

    private void bindBookingInformation(
            @NonNull BookingViewHolder holder,
            @NonNull BookingResponse booking
    ) {
        holder.txtBookingCode.setText(
                "Mã lịch hẹn: "
                        + displayText(
                        booking.getId(),
                        "—"
                )
        );

        holder.txtServiceName.setText(
                resolveServiceName(
                        booking.getServiceId()
                )
        );

        holder.txtBranchName.setText(
                resolveBranchName(
                        booking.getBranchId()
                )
        );

        holder.txtBarberName.setText(
                resolveBarberName(
                        booking.getBarberId()
                )
        );

        holder.txtTotalPrice.setText(
                formatPrice(
                        booking.getFinalPrice()
                )
        );
    }

    private void bindBookingDateTime(
            @NonNull BookingViewHolder holder,
            @NonNull BookingResponse booking
    ) {
        holder.txtBookingDate.setText(
                formatBookingDate(
                        booking.getStartAt()
                )
        );

        holder.txtBookingTime.setText(
                formatBookingTimeRange(
                        booking.getStartAt(),
                        booking.getEndAt()
                )
        );

        holder.txtDuration.setText(
                formatDuration(
                        getDurationMinutes(booking)
                )
        );
    }

    private void bindBookingStatus(
            @NonNull BookingViewHolder holder,
            @Nullable String status
    ) {
        Context context =
                holder.itemView.getContext();

        int statusColor =
                getStatusColor(
                        context,
                        status
                );

        int surfaceColor =
                ContextCompat.getColor(
                        context,
                        R.color.surface
                );

        holder.txtStatus.setText(
                getStatusDisplayName(status)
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

    private void bindPromotion(
            @NonNull BookingViewHolder holder,
            @NonNull BookingResponse booking
    ) {
        if (!booking.hasPromotion()) {

            holder.txtPromotionName.setText("");

            holder.txtOriginalPrice.setText("");

            holder.txtDiscountAmount.setText("");

            holder.cardPromotion.setVisibility(
                    View.GONE
            );

            return;
        }

        holder.txtPromotionName.setText(
                formatPromotionName(booking)
        );

        holder.txtOriginalPrice.setText(
                formatPrice(
                        booking.getOriginalPrice()
                )
        );

        holder.txtDiscountAmount.setText(
                formatDiscountAmount(
                        booking.getDiscountAmount()
                )
        );

        holder.cardPromotion.setVisibility(
                View.VISIBLE
        );
    }

    private void bindCancellation(
            @NonNull BookingViewHolder holder,
            @NonNull BookingResponse booking
    ) {
        String reason =
                normalize(
                        booking.getCancellationReason()
                );

        if (!booking.isCancelled()
                || reason == null) {

            holder.txtCancellationReason.setText("");

            holder.cardCancellation.setVisibility(
                    View.GONE
            );

            return;
        }

        holder.txtCancellationReason.setText(
                reason
        );

        holder.cardCancellation.setVisibility(
                View.VISIBLE
        );
    }

    private void bindClickListener(
            @NonNull BookingViewHolder holder
    ) {
        boolean clickable =
                interactionEnabled
                        && clickListener != null;

        View.OnClickListener listener = view -> {

            if (!interactionEnabled
                    || clickListener == null) {

                return;
            }

            int position =
                    holder.getBindingAdapterPosition();

            if (position == RecyclerView.NO_POSITION
                    || position < 0
                    || position >= bookings.size()) {

                return;
            }

            BookingResponse booking =
                    bookings.get(position);

            clickListener.onBookingClick(booking);
        };

        holder.cardBooking.setOnClickListener(
                clickable ? listener : null
        );

        holder.btnDetail.setOnClickListener(
                clickable ? listener : null
        );

        holder.cardBooking.setEnabled(clickable);

        holder.cardBooking.setClickable(clickable);

        holder.cardBooking.setFocusable(clickable);

        holder.btnDetail.setEnabled(clickable);
    }

    @NonNull
    public String resolveBranchName(
            @Nullable String branchId
    ) {
        return resolveReference(
                branchNames,
                branchId,
                "Chưa xác định chi nhánh"
        );
    }

    @NonNull
    public String resolveBarberName(
            @Nullable String barberId
    ) {
        return resolveReference(
                barberNames,
                barberId,
                "Chưa xác định Barber"
        );
    }

    @NonNull
    public String resolveServiceName(
            @Nullable String serviceId
    ) {
        return resolveReference(
                serviceNames,
                serviceId,
                "Chưa xác định dịch vụ"
        );
    }

    private static void putReference(
            @NonNull Map<String, String> destination,
            @Nullable String id,
            @Nullable String name
    ) {
        String normalizedId =
                AdminCustomerAdapter.normalizeId(id);

        String normalizedName =
                normalize(name);

        if (normalizedId != null
                && normalizedName != null) {

            destination.put(
                    normalizedId,
                    normalizedName
            );
        }
    }

    @NonNull
    private static String resolveReference(
            @NonNull Map<String, String> references,
            @Nullable String id,
            @NonNull String fallback
    ) {
        String normalizedId =
                AdminCustomerAdapter.normalizeId(id);

        if (normalizedId == null) {

            return fallback;
        }

        String name =
                normalize(
                        references.get(normalizedId)
                );

        if (name != null) {

            return name;
        }

        return "ID: " + normalizedId;
    }

    @NonNull
    public static String getStatusDisplayName(
            @Nullable String status
    ) {
        if (BookingResponse.STATUS_PENDING.equals(status)) {

            return "Chờ xác nhận";
        }

        if (BookingResponse.STATUS_CONFIRMED.equals(status)) {

            return "Đã xác nhận";
        }

        if (BookingResponse.STATUS_IN_PROGRESS.equals(status)) {

            return "Đang thực hiện";
        }

        if (BookingResponse.STATUS_COMPLETED.equals(status)) {

            return "Đã hoàn thành";
        }

        if (BookingResponse.STATUS_CANCELLED.equals(status)) {

            return "Đã hủy";
        }

        return "Chưa xác định";
    }

    public static int getStatusColor(
            @NonNull Context context,
            @Nullable String status
    ) {
        int colorResource =
                R.color.text_secondary;

        if (BookingResponse.STATUS_PENDING.equals(status)) {

            colorResource =
                    R.color.status_pending;

        } else if (
                BookingResponse.STATUS_CONFIRMED.equals(status)
        ) {

            colorResource =
                    R.color.status_confirmed;

        } else if (
                BookingResponse.STATUS_IN_PROGRESS.equals(status)
        ) {

            colorResource =
                    R.color.status_in_progress;

        } else if (
                BookingResponse.STATUS_COMPLETED.equals(status)
        ) {

            colorResource =
                    R.color.status_completed;

        } else if (
                BookingResponse.STATUS_CANCELLED.equals(status)
        ) {

            colorResource =
                    R.color.status_cancelled;
        }

        return ContextCompat.getColor(
                context,
                colorResource
        );
    }

    @Nullable
    public static Long parseTimestamp(
            @Nullable String value
    ) {
        return CreateRescheduleRequest.parseIsoTimestamp(
                normalize(value)
        );
    }

    @NonNull
    public static String formatBookingDate(
            @Nullable String value
    ) {
        Long timestamp =
                parseTimestamp(value);

        if (timestamp == null) {

            return "Chưa xác định";
        }

        return formatTimestamp(
                timestamp,
                "dd/MM/yyyy"
        );
    }

    @NonNull
    public static String formatBookingTime(
            @Nullable String value
    ) {
        Long timestamp =
                parseTimestamp(value);

        if (timestamp == null) {

            return "Chưa xác định";
        }

        return formatTimestamp(
                timestamp,
                "HH:mm"
        );
    }

    @NonNull
    public static String formatBookingDateTime(
            @Nullable String value
    ) {
        Long timestamp =
                parseTimestamp(value);

        if (timestamp == null) {

            return "Chưa xác định";
        }

        return formatTimestamp(
                timestamp,
                "HH:mm dd/MM/yyyy"
        );
    }

    @NonNull
    public static String formatBookingTimeRange(
            @Nullable String startAt,
            @Nullable String endAt
    ) {
        Long startTimestamp =
                parseTimestamp(startAt);

        Long endTimestamp =
                parseTimestamp(endAt);

        if (startTimestamp == null
                || endTimestamp == null
                || endTimestamp <= startTimestamp) {

            return "Chưa xác định";
        }

        String startDate =
                formatTimestamp(
                        startTimestamp,
                        "dd/MM/yyyy"
                );

        String endDate =
                formatTimestamp(
                        endTimestamp,
                        "dd/MM/yyyy"
                );

        String startTime =
                formatTimestamp(
                        startTimestamp,
                        "HH:mm"
                );

        String endTime =
                formatTimestamp(
                        endTimestamp,
                        "HH:mm"
                );

        if (startDate.equals(endDate)) {

            return startTime
                    + " – "
                    + endTime;
        }

        return startTime
                + " "
                + startDate
                + " – "
                + endTime
                + " "
                + endDate;
    }

    @NonNull
    private static String formatTimestamp(
            long timestamp,
            @NonNull String pattern
    ) {
        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        pattern,
                        VIETNAM_LOCALE
                );

        formatter.setTimeZone(
                VIETNAM_TIME_ZONE
        );

        return formatter.format(
                new Date(timestamp)
        );
    }

    public static long getDurationMinutes(
            @Nullable BookingResponse booking
    ) {
        if (booking == null) {

            return -1L;
        }

        Long startTimestamp =
                parseTimestamp(
                        booking.getStartAt()
                );

        Long endTimestamp =
                parseTimestamp(
                        booking.getEndAt()
                );

        if (startTimestamp == null
                || endTimestamp == null
                || endTimestamp <= startTimestamp) {

            return -1L;
        }

        return (endTimestamp - startTimestamp)
                / 60000L;
    }

    @NonNull
    public static String formatDuration(
            long durationMinutes
    ) {
        if (durationMinutes < 0L) {

            return "Chưa xác định";
        }

        if (durationMinutes == 0L) {

            return "Dưới 1 phút";
        }

        long hours =
                durationMinutes / 60L;

        long minutes =
                durationMinutes % 60L;

        if (hours == 0L) {

            return minutes + " phút";
        }

        if (minutes == 0L) {

            return hours + " giờ";
        }

        return hours
                + " giờ "
                + minutes
                + " phút";
    }

    @NonNull
    public static String formatPrice(
            long price
    ) {
        if (price < 0L) {

            return "Chưa xác định";
        }

        NumberFormat formatter =
                NumberFormat.getNumberInstance(
                        VIETNAM_LOCALE
                );

        formatter.setMaximumFractionDigits(0);

        formatter.setMinimumFractionDigits(0);

        return formatter.format(price) + " đ";
    }

    @NonNull
    public static String formatDiscountAmount(
            long discountAmount
    ) {
        if (discountAmount < 0L) {

            return "Chưa xác định";
        }

        if (discountAmount == 0L) {

            return formatPrice(0L);
        }

        return "-" + formatPrice(discountAmount);
    }

    @NonNull
    public static String formatPromotionName(
            @NonNull BookingResponse booking
    ) {
        if (!booking.hasPromotion()) {

            return "Không áp dụng khuyến mãi";
        }

        String promotionName =
                normalize(
                        booking.getPromotionName()
                );

        if (promotionName != null) {

            return promotionName;
        }

        String promotionId =
                normalize(
                        booking.getPromotionId()
                );

        if (promotionId != null) {

            return "ID: " + promotionId;
        }

        return "Chưa xác định khuyến mãi";
    }

    private static boolean isSameContent(
            @NonNull BookingResponse first,
            @NonNull BookingResponse second
    ) {
        return Objects.equals(
                first.getId(),
                second.getId()
        )
                && Objects.equals(
                first.getCustomerId(),
                second.getCustomerId()
        )
                && Objects.equals(
                first.getBarberId(),
                second.getBarberId()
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
                first.getStartAt(),
                second.getStartAt()
        )
                && Objects.equals(
                first.getEndAt(),
                second.getEndAt()
        )
                && Objects.equals(
                first.getStatus(),
                second.getStatus()
        )
                && Objects.equals(
                first.getNote(),
                second.getNote()
        )
                && first.getOriginalPrice()
                == second.getOriginalPrice()
                && first.getFinalPrice()
                == second.getFinalPrice()
                && Objects.equals(
                first.getPromotionId(),
                second.getPromotionId()
        )
                && Objects.equals(
                first.getPromotionName(),
                second.getPromotionName()
        )
                && Objects.equals(
                first.getPromotionType(),
                second.getPromotionType()
        )
                && first.getDiscountPercent()
                == second.getDiscountPercent()
                && first.getDiscountAmount()
                == second.getDiscountAmount()
                && Objects.equals(
                first.getConfirmedAt(),
                second.getConfirmedAt()
        )
                && Objects.equals(
                first.getStartedAt(),
                second.getStartedAt()
        )
                && Objects.equals(
                first.getCompletedAt(),
                second.getCompletedAt()
        )
                && Objects.equals(
                first.getCancellationReason(),
                second.getCancellationReason()
        )
                && Objects.equals(
                first.getCancelledByUserId(),
                second.getCancelledByUserId()
        )
                && Objects.equals(
                first.getCancelledByRole(),
                second.getCancelledByRole()
        )
                && Objects.equals(
                first.getCancelledAt(),
                second.getCancelledAt()
        )
                && Objects.equals(
                first.getCreatedAt(),
                second.getCreatedAt()
        )
                && Objects.equals(
                first.getUpdatedAt(),
                second.getUpdatedAt()
        );
    }

    private static boolean sameId(
            @Nullable String first,
            @Nullable String second
    ) {
        String firstId =
                AdminCustomerAdapter.normalizeId(first);

        String secondId =
                AdminCustomerAdapter.normalizeId(second);

        return firstId != null
                && firstId.equals(secondId);
    }

    @NonNull
    private static String displayText(
            @Nullable String value,
            @NonNull String fallback
    ) {
        String normalized =
                normalize(value);

        return normalized == null
                ? fallback
                : normalized;
    }

    @Nullable
    private static String normalize(
            @Nullable String value
    ) {
        if (value == null) {

            return null;
        }

        String normalized = value.trim();

        return normalized.isEmpty()
                ? null
                : normalized;
    }

    static final class BookingViewHolder
            extends RecyclerView.ViewHolder {

        private final MaterialCardView cardBooking;

        private final MaterialCardView cardStatus;

        private final MaterialCardView cardPromotion;

        private final MaterialCardView cardCancellation;

        private final TextView txtBookingCode;

        private final TextView txtStatus;

        private final TextView txtServiceName;

        private final TextView txtBranchName;

        private final TextView txtBarberName;

        private final TextView txtBookingDate;

        private final TextView txtBookingTime;

        private final TextView txtDuration;

        private final TextView txtTotalPrice;

        private final TextView txtPromotionName;

        private final TextView txtOriginalPrice;

        private final TextView txtDiscountAmount;

        private final TextView txtCancellationReason;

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

            cardPromotion = itemView.findViewById(
                    R.id.cardAdminCustomerBookingPromotion
            );

            cardCancellation = itemView.findViewById(
                    R.id.cardAdminCustomerBookingCancellation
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

            txtPromotionName = itemView.findViewById(
                    R.id.txtAdminCustomerBookingPromotionName
            );

            txtOriginalPrice = itemView.findViewById(
                    R.id.txtAdminCustomerBookingOriginalPrice
            );

            txtDiscountAmount = itemView.findViewById(
                    R.id.txtAdminCustomerBookingDiscountAmount
            );

            txtCancellationReason = itemView.findViewById(
                    R.id.txtAdminCustomerBookingCancellationReason
            );

            btnDetail = itemView.findViewById(
                    R.id.btnAdminCustomerBookingDetail
            );
        }
    }
}