package com.example.barber_shop.ui.admin.booking;

import android.content.Context;
import android.graphics.Paint;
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
import com.example.barber_shop.data.remote.dto.response.BarberResponse;
import com.example.barber_shop.data.remote.dto.response.BookingResponse;
import com.example.barber_shop.data.remote.dto.response.BranchResponse;
import com.example.barber_shop.data.remote.dto.response.ServiceResponse;
import com.example.barber_shop.data.remote.dto.response.UserProfileResponse;
import com.example.barber_shop.data.repository.AdminBookingRemoteRepository;
import com.google.android.material.card.MaterialCardView;

import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TimeZone;

public final class AdminBookingAdapter
        extends RecyclerView.Adapter<AdminBookingAdapter.BookingViewHolder> {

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

    private final Map<String, String> customerNames =
            new HashMap<>();

    private final Map<String, String> customerPhones =
            new HashMap<>();

    private final Map<String, String> branchNames =
            new HashMap<>();

    private final Map<String, String> barberNames =
            new HashMap<>();

    private final Map<String, String> serviceNames =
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
        View itemView = LayoutInflater
                .from(parent.getContext())
                .inflate(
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
        BookingResponse booking =
                bookings.get(position);

        bindBookingCode(holder, booking);

        bindCustomerInfo(holder, booking);

        bindServiceInfo(holder, booking);

        bindDateTime(holder, booking);

        bindPrice(holder, booking);

        bindPromotion(holder, booking);

        bindStatus(holder, booking);

        bindClickListener(holder, booking);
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

        super.onViewRecycled(holder);
    }

    public void updateCustomerReferenceData(
            @Nullable Map<String, String> names,
            @Nullable Map<String, String> phones
    ) {
        customerNames.clear();

        customerPhones.clear();

        copyReferenceData(
                names,
                customerNames
        );

        copyReferenceData(
                phones,
                customerPhones
        );

        notifyDataSetChanged();
    }

    public void updateReferenceData(
            @Nullable List<UserProfileResponse> customers,
            @Nullable List<BranchResponse> branches,
            @Nullable List<BarberResponse> barbers,
            @Nullable List<ServiceResponse> services
    ) {
        customerNames.clear();

        customerPhones.clear();

        branchNames.clear();

        barberNames.clear();

        serviceNames.clear();

        if (customers != null) {

            for (UserProfileResponse customer : customers) {

                if (customer == null) {
                    continue;
                }

                putReference(
                        customerNames,
                        customer.getId(),
                        customer.getFullName()
                );

                putReference(
                        customerPhones,
                        customer.getId(),
                        customer.getPhoneNumber()
                );
            }
        }

        if (branches != null) {

            for (BranchResponse branch : branches) {

                if (branch == null) {
                    continue;
                }

                putReference(
                        branchNames,
                        branch.getId(),
                        branch.getName()
                );
            }
        }

        if (barbers != null) {

            for (BarberResponse barber : barbers) {

                if (barber == null) {
                    continue;
                }

                putReference(
                        barberNames,
                        barber.getId(),
                        barber.getName()
                );
            }
        }

        if (services != null) {

            for (ServiceResponse service : services) {

                if (service == null) {
                    continue;
                }

                putReference(
                        serviceNames,
                        service.getId(),
                        service.getName()
                );
            }
        }

        notifyDataSetChanged();
    }

    public void clearReferenceData() {

        customerNames.clear();

        customerPhones.clear();

        branchNames.clear();

        barberNames.clear();

        serviceNames.clear();

        notifyDataSetChanged();
    }

    public void updateBookings(
            @NonNull List<BookingResponse> newBookings
    ) {
        List<BookingResponse> previousBookings =
                new ArrayList<>(bookings);

        List<BookingResponse> updatedBookings =
                new ArrayList<>();

        for (BookingResponse booking : newBookings) {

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
                                BookingResponse oldBooking =
                                        previousBookings.get(
                                                oldItemPosition
                                        );

                                BookingResponse newBooking =
                                        updatedBookings.get(
                                                newItemPosition
                                        );

                                String oldId =
                                        normalizeKey(
                                                oldBooking.getId()
                                        );

                                String newId =
                                        normalizeKey(
                                                newBooking.getId()
                                        );

                                return oldId != null
                                        && oldId.equals(newId);
                            }

                            @Override
                            public boolean areContentsTheSame(
                                    int oldItemPosition,
                                    int newItemPosition
                            ) {
                                return isSameBooking(
                                        previousBookings.get(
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

        updateBookings(
                new ArrayList<>()
        );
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

    private void bindBookingCode(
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
    }

    private void bindCustomerInfo(
            @NonNull BookingViewHolder holder,
            @NonNull BookingResponse booking
    ) {
        String customerId =
                booking.getCustomerId();

        String customerName =
                resolveCustomerName(customerId);

        String customerPhone =
                resolveCustomerPhone(customerId);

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
            @NonNull BookingResponse booking
    ) {
        holder.txtBranch.setText(
                resolveBranchName(
                        booking.getBranchId()
                )
        );

        holder.txtBarber.setText(
                resolveBarberName(
                        booking.getBarberId()
                )
        );

        holder.txtService.setText(
                resolveServiceName(
                        booking.getServiceId()
                )
        );
    }

    private void bindDateTime(
            @NonNull BookingViewHolder holder,
            @NonNull BookingResponse booking
    ) {
        holder.txtDate.setText(
                formatBookingDate(
                        booking.getStartAt()
                )
        );

        holder.txtTime.setText(
                formatBookingTimeRange(
                        booking.getStartAt(),
                        booking.getEndAt()
                )
        );

        long duration =
                getDurationMinutes(booking);

        holder.txtDuration.setText(
                "Thời lượng: "
                        + formatDuration(duration)
        );

        holder.txtDuration.setVisibility(
                duration >= 0
                        ? View.VISIBLE
                        : View.GONE
        );
    }

    private void bindPrice(
            @NonNull BookingViewHolder holder,
            @NonNull BookingResponse booking
    ) {
        holder.txtTotalPrice.setText(
                formatCurrency(
                        booking.getFinalPrice()
                )
        );
    }

    private void bindPromotion(
            @NonNull BookingViewHolder holder,
            @NonNull BookingResponse booking
    ) {
        boolean showPromotion =
                booking.hasPromotion()
                        || booking.getDiscountAmount() > 0;

        holder.cardPromotion.setVisibility(
                showPromotion
                        ? View.VISIBLE
                        : View.GONE
        );

        if (!showPromotion) {

            holder.txtPromotionName.setText("");

            holder.txtOriginalPrice.setText("");

            holder.txtDiscountAmount.setText("");

            holder.txtOriginalPrice.setPaintFlags(
                    holder.txtOriginalPrice.getPaintFlags()
                            & ~Paint.STRIKE_THRU_TEXT_FLAG
            );

            return;
        }

        holder.txtPromotionName.setText(
                formatPromotionName(booking)
        );

        holder.txtOriginalPrice.setText(
                formatCurrency(
                        booking.getOriginalPrice()
                )
        );

        holder.txtDiscountAmount.setText(
                formatDiscountAmount(
                        booking.getDiscountAmount()
                )
        );

        int paintFlags =
                holder.txtOriginalPrice.getPaintFlags();

        if (booking.getDiscountAmount() > 0) {

            holder.txtOriginalPrice.setPaintFlags(
                    paintFlags
                            | Paint.STRIKE_THRU_TEXT_FLAG
            );

        } else {

            holder.txtOriginalPrice.setPaintFlags(
                    paintFlags
                            & ~Paint.STRIKE_THRU_TEXT_FLAG
            );
        }
    }

    private void bindStatus(
            @NonNull BookingViewHolder holder,
            @NonNull BookingResponse booking
    ) {
        Context context =
                holder.itemView.getContext();

        int statusColor =
                getStatusColor(
                        context,
                        booking.getStatus()
                );

        int surfaceColor =
                ContextCompat.getColor(
                        context,
                        R.color.surface
                );

        holder.txtStatus.setText(
                getStatusDisplayName(
                        booking.getStatus()
                )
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
            @NonNull BookingResponse booking
    ) {
        boolean clickable =
                interactionEnabled
                        && clickListener != null;

        holder.cardBooking.setOnClickListener(
                clickable
                        ? view -> {

                    if (!interactionEnabled
                        || clickListener == null) {

                        return;
                    }

                    BookingResponse selectedBooking =
                            getBookingAt(holder);

                    if (selectedBooking != null) {

                        clickListener.onBookingClick(
                                selectedBooking
                        );
                    }
                }
                        : null
        );

        holder.cardBooking.setEnabled(clickable);

        holder.cardBooking.setClickable(clickable);

        holder.cardBooking.setFocusable(clickable);

        holder.txtDetailAction.setVisibility(
                clickable
                        ? View.VISIBLE
                        : View.GONE
        );

        holder.cardBooking.setContentDescription(
                "Lịch hẹn "
                        + displayText(
                        booking.getId(),
                        "không có mã"
                )
                        + ", "
                        + resolveCustomerName(
                        booking.getCustomerId()
                )
                        + ", "
                        + formatBookingDate(
                        booking.getStartAt()
                )
                        + ", "
                        + getStatusDisplayName(
                        booking.getStatus()
                )
        );
    }

    @Nullable
    private BookingResponse getBookingAt(
            @NonNull BookingViewHolder holder
    ) {
        int position =
                holder.getBindingAdapterPosition();

        if (position == RecyclerView.NO_POSITION
                || position < 0
                || position >= bookings.size()) {

            return null;
        }

        return bookings.get(position);
    }

    @NonNull
    public String resolveCustomerName(
            @Nullable String customerId
    ) {
        return resolveReference(
                customerNames,
                customerId,
                "Khách hàng"
        );
    }

    @Nullable
    public String resolveCustomerPhone(
            @Nullable String customerId
    ) {
        String key =
                normalizeKey(customerId);

        if (key == null) {

            return null;
        }

        return normalizeText(
                customerPhones.get(key)
        );
    }

    @NonNull
    public String resolveBranchName(
            @Nullable String branchId
    ) {
        return resolveReference(
                branchNames,
                branchId,
                "Chi nhánh"
        );
    }

    @NonNull
    public String resolveBarberName(
            @Nullable String barberId
    ) {
        return resolveReference(
                barberNames,
                barberId,
                "Barber"
        );
    }

    @NonNull
    public String resolveServiceName(
            @Nullable String serviceId
    ) {
        return resolveReference(
                serviceNames,
                serviceId,
                "Dịch vụ"
        );
    }

    @NonNull
    private static String resolveReference(
            @NonNull Map<String, String> references,
            @Nullable String id,
            @NonNull String entityName
    ) {
        String key =
                normalizeKey(id);

        if (key != null) {

            String name =
                    normalizeText(
                            references.get(key)
                    );

            if (name != null) {

                return name;
            }
        }

        String normalizedId =
                normalizeText(id);

        if (normalizedId != null) {

            return entityName
                    + " (ID: "
                    + normalizedId
                    + ")";
        }

        return entityName
                + " chưa xác định";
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

        return "Không xác định";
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

    @NonNull
    public static String formatBookingDate(
            @Nullable String timestamp
    ) {
        return formatTimestamp(
                timestamp,
                "dd/MM/yyyy"
        );
    }

    @NonNull
    public static String formatBookingTime(
            @Nullable String timestamp
    ) {
        return formatTimestamp(
                timestamp,
                "HH:mm"
        );
    }

    @NonNull
    public static String formatBookingDateTime(
            @Nullable String timestamp
    ) {
        return formatTimestamp(
                timestamp,
                "dd/MM/yyyy HH:mm"
        );
    }

    @NonNull
    public static String formatBookingTimeRange(
            @Nullable String startAt,
            @Nullable String endAt
    ) {
        Long start =
                AdminBookingRemoteRepository.parseTimestamp(
                        startAt
                );

        Long end =
                AdminBookingRemoteRepository.parseTimestamp(
                        endAt
                );

        if (start == null
                || end == null
                || end <= start) {

            return "—";
        }

        String startDate =
                formatMillis(
                        start,
                        "dd/MM/yyyy"
                );

        String endDate =
                formatMillis(
                        end,
                        "dd/MM/yyyy"
                );

        if (startDate.equals(endDate)) {

            return formatMillis(
                    start,
                    "HH:mm"
            )
                    + " – "
                    + formatMillis(
                    end,
                    "HH:mm"
            );
        }

        return formatMillis(
                start,
                "HH:mm"
        )
                + " – "
                + formatMillis(
                end,
                "HH:mm dd/MM/yyyy"
        );
    }

    @NonNull
    private static String formatTimestamp(
            @Nullable String timestamp,
            @NonNull String pattern
    ) {
        Long millis =
                AdminBookingRemoteRepository.parseTimestamp(
                        timestamp
                );

        if (millis == null) {

            return "—";
        }

        return formatMillis(
                millis,
                pattern
        );
    }

    @NonNull
    private static String formatMillis(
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

        Long start =
                AdminBookingRemoteRepository.parseTimestamp(
                        booking.getStartAt()
                );

        Long end =
                AdminBookingRemoteRepository.parseTimestamp(
                        booking.getEndAt()
                );

        if (start == null
                || end == null
                || end <= start) {

            return -1L;
        }

        return (end - start) / 60000L;
    }

    @NonNull
    public static String formatDuration(
            long durationMinutes
    ) {
        if (durationMinutes < 0) {

            return "Chưa xác định";
        }

        if (durationMinutes == 0) {

            return "Dưới 1 phút";
        }

        long days =
                durationMinutes / 1440L;

        long hours =
                (durationMinutes % 1440L) / 60L;

        long minutes =
                durationMinutes % 60L;

        StringBuilder result =
                new StringBuilder();

        if (days > 0) {

            result.append(days)
                    .append(" ngày");
        }

        if (hours > 0) {

            if (result.length() > 0) {

                result.append(" ");
            }

            result.append(hours)
                    .append(" giờ");
        }

        if (minutes > 0) {

            if (result.length() > 0) {

                result.append(" ");
            }

            result.append(minutes)
                    .append(" phút");
        }

        return result.toString();
    }

    @NonNull
    public static String formatCurrency(
            long amount
    ) {
        if (amount < 0) {

            return "—";
        }

        NumberFormat formatter =
                NumberFormat.getIntegerInstance(
                        VIETNAM_LOCALE
                );

        return formatter.format(amount)
                + "đ";
    }

    @NonNull
    public static String formatDiscountAmount(
            long amount
    ) {
        if (amount < 0) {

            return "—";
        }

        if (amount == 0) {

            return formatCurrency(0);
        }

        return "−"
                + formatCurrency(amount);
    }

    @NonNull
    public static String formatPromotionName(
            @NonNull BookingResponse booking
    ) {
        String promotionName =
                displayText(
                        booking.getPromotionName(),
                        "Khuyến mãi"
                );

        int discountPercent =
                booking.getDiscountPercent();

        if (discountPercent > 0
                && discountPercent <= 100) {

            return promotionName
                    + " – "
                    + discountPercent
                    + "%";
        }

        return promotionName;
    }

    @NonNull
    public static String getPromotionTypeDisplayName(
            @Nullable String promotionType
    ) {
        if ("SEASONAL".equals(promotionType)) {

            return "Khuyến mãi theo chương trình";
        }

        if ("BIRTHDAY_DAY".equals(promotionType)) {

            return "Ưu đãi ngày sinh nhật";
        }

        if ("BIRTH_MONTH".equals(promotionType)) {

            return "Ưu đãi tháng sinh nhật";
        }

        return displayText(
                promotionType,
                "Chưa xác định"
        );
    }

    private static boolean isSameBooking(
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
                first.getBranchId(),
                second.getBranchId()
        )
                && Objects.equals(
                first.getBarberId(),
                second.getBarberId()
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
                first.getNote(),
                second.getNote()
        )
                && Objects.equals(
                first.getStatus(),
                second.getStatus()
        )
                && first.getOriginalPrice()
                == second.getOriginalPrice()
                && first.getFinalPrice()
                == second.getFinalPrice()
                && first.getDiscountAmount()
                == second.getDiscountAmount()
                && first.getDiscountPercent()
                == second.getDiscountPercent()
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

    private static void copyReferenceData(
            @Nullable Map<String, String> source,
            @NonNull Map<String, String> destination
    ) {
        if (source == null) {

            return;
        }

        for (Map.Entry<String, String> entry
                : source.entrySet()) {

            putReference(
                    destination,
                    entry.getKey(),
                    entry.getValue()
            );
        }
    }

    private static void putReference(
            @NonNull Map<String, String> destination,
            @Nullable String id,
            @Nullable String value
    ) {
        String key =
                normalizeKey(id);

        String normalizedValue =
                normalizeText(value);

        if (key != null
                && normalizedValue != null) {

            destination.put(
                    key,
                    normalizedValue
            );
        }
    }

    @NonNull
    private static String displayText(
            @Nullable String value,
            @NonNull String fallback
    ) {
        String normalized =
                normalizeText(value);

        return normalized == null
                ? fallback
                : normalized;
    }

    @Nullable
    private static String normalizeText(
            @Nullable String value
    ) {
        if (value == null
                || value.trim().isEmpty()) {

            return null;
        }

        return value.trim();
    }

    @Nullable
    private static String normalizeKey(
            @Nullable String value
    ) {
        String normalized =
                normalizeText(value);

        return normalized == null
                ? null
                : normalized.toLowerCase(Locale.ROOT);
    }

    static final class BookingViewHolder
            extends RecyclerView.ViewHolder {

        private final MaterialCardView cardBooking;

        private final MaterialCardView cardStatus;

        private final MaterialCardView cardPromotion;

        private final TextView txtBookingCode;

        private final TextView txtStatus;

        private final TextView txtCustomerName;

        private final TextView txtCustomerPhone;

        private final TextView txtBranch;

        private final TextView txtService;

        private final TextView txtBarber;

        private final TextView txtDate;

        private final TextView txtTime;

        private final TextView txtDuration;

        private final TextView txtTotalPrice;

        private final TextView txtPromotionName;

        private final TextView txtOriginalPrice;

        private final TextView txtDiscountAmount;

        private final TextView txtDetailAction;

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

            cardPromotion = itemView.findViewById(
                    R.id.cardAdminBookingPromotion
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

            txtDuration = itemView.findViewById(
                    R.id.txtAdminBookingDuration
            );

            txtTotalPrice = itemView.findViewById(
                    R.id.txtAdminBookingTotalPrice
            );

            txtPromotionName = itemView.findViewById(
                    R.id.txtAdminBookingPromotionName
            );

            txtOriginalPrice = itemView.findViewById(
                    R.id.txtAdminBookingOriginalPrice
            );

            txtDiscountAmount = itemView.findViewById(
                    R.id.txtAdminBookingDiscountAmount
            );

            txtDetailAction = itemView.findViewById(
                    R.id.txtAdminBookingDetailAction
            );

            layoutCustomerPhone = itemView.findViewById(
                    R.id.layoutAdminBookingCustomerPhone
            );
        }
    }
}