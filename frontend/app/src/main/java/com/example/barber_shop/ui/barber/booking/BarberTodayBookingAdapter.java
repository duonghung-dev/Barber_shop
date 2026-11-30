package com.example.barber_shop.ui.barber.booking;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.barber_shop.R;
import com.example.barber_shop.data.remote.dto.response.BookingResponse;
import com.example.barber_shop.data.remote.dto.response.BranchResponse;
import com.example.barber_shop.data.remote.dto.response.ServiceResponse;
import com.google.android.material.chip.Chip;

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
import java.util.TimeZone;

public class BarberTodayBookingAdapter extends ListAdapter<
        BookingResponse,
        BarberTodayBookingAdapter.BookingViewHolder> {

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private static final TimeZone VIETNAM_TIME_ZONE =
            TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    private static final String TEXT_NOT_AVAILABLE = "—";

    private final Map<String, String> serviceNames =
            new HashMap<>();

    private final Map<String, String> branchNames =
            new HashMap<>();

    public interface OnBookingClickListener {

        void onBookingClick(
                @NonNull BookingResponse booking
        );
    }

    private final OnBookingClickListener listener;

    private static final DiffUtil.ItemCallback<BookingResponse>
            DIFF_CALLBACK =
            new DiffUtil.ItemCallback<BookingResponse>() {

                @Override
                public boolean areItemsTheSame(
                        @NonNull BookingResponse oldItem,
                        @NonNull BookingResponse newItem
                ) {
                    return Objects.equals(
                            oldItem.getId(),
                            newItem.getId()
                    );
                }

                @Override
                public boolean areContentsTheSame(
                        @NonNull BookingResponse oldItem,
                        @NonNull BookingResponse newItem
                ) {
                    return Objects.equals(
                            oldItem.getId(),
                            newItem.getId()
                    )
                            && Objects.equals(
                            oldItem.getCustomerId(),
                            newItem.getCustomerId()
                    )
                            && Objects.equals(
                            oldItem.getBarberId(),
                            newItem.getBarberId()
                    )
                            && Objects.equals(
                            oldItem.getBranchId(),
                            newItem.getBranchId()
                    )
                            && Objects.equals(
                            oldItem.getServiceId(),
                            newItem.getServiceId()
                    )
                            && Objects.equals(
                            oldItem.getStartAt(),
                            newItem.getStartAt()
                    )
                            && Objects.equals(
                            oldItem.getEndAt(),
                            newItem.getEndAt()
                    )
                            && Objects.equals(
                            oldItem.getStatus(),
                            newItem.getStatus()
                    )
                            && Objects.equals(
                            oldItem.getNote(),
                            newItem.getNote()
                    )
                            && oldItem.getOriginalPrice()
                            == newItem.getOriginalPrice()
                            && Objects.equals(
                            oldItem.getPromotionId(),
                            newItem.getPromotionId()
                    )
                            && Objects.equals(
                            oldItem.getPromotionName(),
                            newItem.getPromotionName()
                    )
                            && Objects.equals(
                            oldItem.getPromotionType(),
                            newItem.getPromotionType()
                    )
                            && oldItem.getDiscountPercent()
                            == newItem.getDiscountPercent()
                            && oldItem.getDiscountAmount()
                            == newItem.getDiscountAmount()
                            && oldItem.getFinalPrice()
                            == newItem.getFinalPrice()
                            && Objects.equals(
                            oldItem.getCancellationReason(),
                            newItem.getCancellationReason()
                    )
                            && Objects.equals(
                            oldItem.getUpdatedAt(),
                            newItem.getUpdatedAt()
                    );
                }
            };

    public BarberTodayBookingAdapter(
            @NonNull OnBookingClickListener listener
    ) {
        super(DIFF_CALLBACK);

        this.listener = listener;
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
                R.layout.item_barber_today_booking,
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
        BookingResponse booking = getItem(position);

        String serviceName = serviceNames.get(
                normalizeId(booking.getServiceId())
        );

        String branchName = branchNames.get(
                normalizeId(booking.getBranchId())
        );

        holder.bind(
                booking,
                serviceName,
                branchName
        );

        holder.itemView.setOnClickListener(v -> {

            int currentPosition =
                    holder.getBindingAdapterPosition();

            if (currentPosition == RecyclerView.NO_POSITION) {
                return;
            }

            BookingResponse selectedBooking =
                    getItem(currentPosition);

            listener.onBookingClick(selectedBooking);
        });
    }

    public void setBookings(
            @Nullable List<BookingResponse> bookings
    ) {
        List<BookingResponse> newList =
                new ArrayList<>();

        if (bookings != null) {

            for (BookingResponse booking : bookings) {

                if (booking != null) {
                    newList.add(booking);
                }
            }
        }

        submitList(newList);
    }

    public void setServiceCatalog(
            @Nullable List<ServiceResponse> services
    ) {
        Map<String, String> newNames =
                new HashMap<>();

        if (services != null) {

            for (ServiceResponse service : services) {

                if (service == null
                        || isBlank(service.getId())
                        || isBlank(service.getName())) {
                    continue;
                }

                newNames.put(
                        normalizeId(service.getId()),
                        service.getName().trim()
                );
            }
        }

        if (serviceNames.equals(newNames)) {
            return;
        }

        serviceNames.clear();
        serviceNames.putAll(newNames);

        notifyDataSetChanged();
    }

    public void setBranchCatalog(
            @Nullable List<BranchResponse> branches
    ) {
        Map<String, String> newNames =
                new HashMap<>();

        if (branches != null) {

            for (BranchResponse branch : branches) {

                if (branch == null
                        || isBlank(branch.getId())
                        || isBlank(branch.getName())) {
                    continue;
                }

                newNames.put(
                        normalizeId(branch.getId()),
                        branch.getName().trim()
                );
            }
        }

        if (branchNames.equals(newNames)) {
            return;
        }

        branchNames.clear();
        branchNames.putAll(newNames);

        notifyDataSetChanged();
    }

    public void clearReferenceData() {

        boolean hasData =
                !serviceNames.isEmpty()
                        || !branchNames.isEmpty();

        serviceNames.clear();
        branchNames.clear();

        if (hasData) {
            notifyDataSetChanged();
        }
    }

    @Nullable
    public BookingResponse getBookingAt(int position) {

        if (position < 0
                || position >= getItemCount()) {
            return null;
        }

        return getItem(position);
    }

    static class BookingViewHolder
            extends RecyclerView.ViewHolder {

        private final TextView txtBookingCode;
        private final TextView txtBookingTime;
        private final TextView txtBookingDate;
        private final TextView txtServiceName;
        private final TextView txtCustomerId;
        private final TextView txtBranchName;
        private final TextView txtDuration;
        private final TextView txtPrice;

        private final Chip chipBookingStatus;

        private final View layoutPromotion;

        private final TextView txtOriginalPrice;
        private final TextView txtPromotionName;
        private final TextView txtDiscountAmount;
        private final TextView txtNote;
        private final TextView txtCancellationReason;

        BookingViewHolder(
                @NonNull View itemView
        ) {
            super(itemView);

            txtBookingCode = itemView.findViewById(
                    R.id.txtBarberTodayItemBookingCode
            );

            txtBookingTime = itemView.findViewById(
                    R.id.txtBarberTodayItemTime
            );

            txtBookingDate = itemView.findViewById(
                    R.id.txtBarberTodayItemDate
            );

            txtServiceName = itemView.findViewById(
                    R.id.txtBarberTodayItemService
            );

            txtCustomerId = itemView.findViewById(
                    R.id.txtBarberTodayItemCustomerId
            );

            txtBranchName = itemView.findViewById(
                    R.id.txtBarberTodayItemBranch
            );

            txtDuration = itemView.findViewById(
                    R.id.txtBarberTodayItemDuration
            );

            txtPrice = itemView.findViewById(
                    R.id.txtBarberTodayItemPrice
            );

            chipBookingStatus = itemView.findViewById(
                    R.id.chipBarberTodayItemStatus
            );

            layoutPromotion = itemView.findViewById(
                    R.id.layoutBarberTodayItemPromotion
            );

            txtOriginalPrice = itemView.findViewById(
                    R.id.txtBarberTodayItemOriginalPrice
            );

            txtPromotionName = itemView.findViewById(
                    R.id.txtBarberTodayItemPromotionName
            );

            txtDiscountAmount = itemView.findViewById(
                    R.id.txtBarberTodayItemDiscountAmount
            );

            txtNote = itemView.findViewById(
                    R.id.txtBarberTodayItemNote
            );

            txtCancellationReason = itemView.findViewById(
                    R.id.txtBarberTodayItemCancellationReason
            );
        }

        void bind(
                @NonNull BookingResponse booking,
                @Nullable String serviceName,
                @Nullable String branchName
        ) {
            bindBookingInformation(
                    booking,
                    serviceName,
                    branchName
            );

            bindBookingTime(booking);

            bindStatus(booking.getStatus());

            bindPricing(booking);

            bindNote(booking.getNote());

            bindCancellationReason(booking);
        }

        private void bindBookingInformation(
                @NonNull BookingResponse booking,
                @Nullable String serviceName,
                @Nullable String branchName
        ) {
            txtBookingCode.setText(
                    "Mã lịch: "
                            + shortenId(booking.getId())
            );

            txtBookingCode.setContentDescription(
                    "Mã lịch hẹn: "
                            + safeText(booking.getId())
            );

            if (!isBlank(serviceName)) {

                txtServiceName.setText(serviceName);

            } else if (!isBlank(booking.getServiceId())) {

                txtServiceName.setText(
                        "Dịch vụ #"
                                + shortenId(
                                booking.getServiceId()
                        )
                );

            } else {

                txtServiceName.setText(
                        "Chưa có thông tin dịch vụ"
                );
            }

            txtCustomerId.setText(
                    "Mã khách hàng: "
                            + shortenId(
                            booking.getCustomerId()
                    )
            );

            txtCustomerId.setContentDescription(
                    "Mã khách hàng: "
                            + safeText(
                            booking.getCustomerId()
                    )
            );

            if (!isBlank(branchName)) {

                txtBranchName.setText(
                        "Chi nhánh: "
                                + branchName
                );

            } else if (!isBlank(booking.getBranchId())) {

                txtBranchName.setText(
                        "Chi nhánh #"
                                + shortenId(
                                booking.getBranchId()
                        )
                );

            } else {

                txtBranchName.setText(
                        "Chi nhánh: Chưa cập nhật"
                );
            }
        }

        private void bindBookingTime(
                @NonNull BookingResponse booking
        ) {
            Date startAt = parseIsoDate(
                    booking.getStartAt()
            );

            Date endAt = parseIsoDate(
                    booking.getEndAt()
            );

            if (startAt == null) {

                txtBookingTime.setText(
                        TEXT_NOT_AVAILABLE
                );

                txtBookingDate.setText(
                        TEXT_NOT_AVAILABLE
                );

                txtDuration.setText(
                        TEXT_NOT_AVAILABLE
                );

                return;
            }

            String startDate = formatVietnamDate(
                    startAt,
                    "dd/MM/yyyy"
            );

            String startTime = formatVietnamDate(
                    startAt,
                    "HH:mm"
            );

            txtBookingDate.setText(startDate);

            if (endAt == null
                    || !endAt.after(startAt)) {

                txtBookingTime.setText(startTime);

                txtDuration.setText(
                        TEXT_NOT_AVAILABLE
                );

                return;
            }

            String endDate = formatVietnamDate(
                    endAt,
                    "dd/MM/yyyy"
            );

            String endTime = formatVietnamDate(
                    endAt,
                    "HH:mm"
            );

            if (startDate.equals(endDate)) {

                txtBookingTime.setText(
                        startTime
                                + " – "
                                + endTime
                );

            } else {

                txtBookingTime.setText(
                        startTime
                                + " – "
                                + endTime
                                + " ("
                                + endDate
                                + ")"
                );
            }

            long durationMillis =
                    endAt.getTime()
                            - startAt.getTime();

            long durationMinutes =
                    durationMillis / 60000L;

            if (durationMinutes == 0) {

                txtDuration.setText(
                        "Dưới 1 phút"
                );

            } else {

                txtDuration.setText(
                        NumberFormat.getIntegerInstance(
                                VIETNAM_LOCALE
                        ).format(durationMinutes)
                                + " phút"
                );
            }
        }

        private void bindStatus(
                @Nullable String status
        ) {
            String normalizedStatus =
                    isBlank(status)
                            ? ""
                            : status.trim().toUpperCase(
                            Locale.ROOT
                    );

            int colorRes;
            String statusText;

            switch (normalizedStatus) {

                case BookingResponse.STATUS_PENDING:

                    colorRes = R.color.status_pending;
                    statusText = "Chờ xác nhận";
                    break;

                case BookingResponse.STATUS_CONFIRMED:

                    colorRes = R.color.status_confirmed;
                    statusText = "Đã xác nhận";
                    break;

                case BookingResponse.STATUS_IN_PROGRESS:

                    colorRes = R.color.status_in_progress;
                    statusText = "Đang thực hiện";
                    break;

                case BookingResponse.STATUS_COMPLETED:

                    colorRes = R.color.status_completed;
                    statusText = "Đã hoàn thành";
                    break;

                case BookingResponse.STATUS_CANCELLED:

                    colorRes = R.color.status_cancelled;
                    statusText = "Đã hủy";
                    break;

                default:

                    colorRes = R.color.text_secondary;
                    statusText = "Không xác định";
                    break;
            }

            int statusColor = ContextCompat.getColor(
                    itemView.getContext(),
                    colorRes
            );

            int backgroundColor = ColorUtils.blendARGB(
                    Color.WHITE,
                    statusColor,
                    0.12f
            );

            chipBookingStatus.setText(statusText);

            chipBookingStatus.setTextColor(
                    statusColor
            );

            chipBookingStatus.setChipBackgroundColor(
                    ColorStateList.valueOf(
                            backgroundColor
                    )
            );

            chipBookingStatus.setCheckable(false);
            chipBookingStatus.setClickable(false);
        }

        private void bindPricing(
                @NonNull BookingResponse booking
        ) {
            long originalPrice =
                    booking.getOriginalPrice();

            long discountAmount =
                    booking.getDiscountAmount();

            long finalPrice =
                    booking.getFinalPrice();

            int discountPercent =
                    booking.getDiscountPercent();

            boolean validPricing =
                    originalPrice >= 0
                            && discountAmount >= 0
                            && discountAmount <= originalPrice
                            && finalPrice >= 0
                            && finalPrice
                            == originalPrice - discountAmount
                            && discountPercent >= 0
                            && discountPercent <= 100;

            txtPrice.setText(
                    validPricing
                            ? formatCurrency(finalPrice)
                            : TEXT_NOT_AVAILABLE
            );

            boolean hasPromotion =
                    booking.hasPromotion()
                            || !isBlank(
                            booking.getPromotionName()
                    )
                            || discountAmount > 0
                            || discountPercent > 0;

            if (!hasPromotion) {

                layoutPromotion.setVisibility(
                        View.GONE
                );

                txtOriginalPrice.setText("");
                txtPromotionName.setText("");
                txtDiscountAmount.setText("");

                return;
            }

            layoutPromotion.setVisibility(
                    View.VISIBLE
            );

            txtPromotionName.setText(
                    buildPromotionText(booking)
            );

            txtOriginalPrice.setText(
                    validPricing
                            ? formatCurrency(originalPrice)
                            : TEXT_NOT_AVAILABLE
            );

            if (!validPricing) {

                txtDiscountAmount.setText(
                        TEXT_NOT_AVAILABLE
                );

            } else if (discountAmount == 0) {

                txtDiscountAmount.setText(
                        formatCurrency(0)
                );

            } else {

                txtDiscountAmount.setText(
                        "−"
                                + formatCurrency(
                                discountAmount
                        )
                );
            }
        }

        private String buildPromotionText(
                @NonNull BookingResponse booking
        ) {
            String promotionName =
                    booking.getPromotionName();

            int discountPercent =
                    booking.getDiscountPercent();

            if (isBlank(promotionName)) {

                if (booking.hasPromotion()) {

                    promotionName =
                            "Khuyến mãi #"
                                    + shortenId(
                                    booking.getPromotionId()
                            );

                } else {

                    promotionName =
                            "Khuyến mãi áp dụng";
                }
            }

            if (discountPercent > 0
                    && discountPercent <= 100) {

                return promotionName.trim()
                        + " ("
                        + discountPercent
                        + "%)";
            }

            return promotionName.trim();
        }

        private void bindNote(
                @Nullable String note
        ) {
            if (isBlank(note)) {

                txtNote.setText("");

                txtNote.setVisibility(
                        View.GONE
                );

                return;
            }

            txtNote.setText(
                    "Ghi chú: "
                            + note.trim()
            );

            txtNote.setVisibility(
                    View.VISIBLE
            );
        }

        private void bindCancellationReason(
                @NonNull BookingResponse booking
        ) {
            String cancellationReason =
                    booking.getCancellationReason();

            if (!booking.isCancelled()
                    || isBlank(cancellationReason)) {

                txtCancellationReason.setText("");

                txtCancellationReason.setVisibility(
                        View.GONE
                );

                return;
            }

            txtCancellationReason.setText(
                    "Lý do hủy: "
                            + cancellationReason.trim()
            );

            txtCancellationReason.setVisibility(
                    View.VISIBLE
            );
        }
    }

    @Nullable
    private static Date parseIsoDate(
            @Nullable String value
    ) {
        if (isBlank(value)) {
            return null;
        }

        String normalizedValue = value.trim();

        String[] patterns = {
                "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
                "yyyy-MM-dd'T'HH:mm:ssXXX"
        };

        for (String pattern : patterns) {

            SimpleDateFormat formatter =
                    new SimpleDateFormat(
                            pattern,
                            Locale.US
                    );

            formatter.setLenient(false);

            formatter.setTimeZone(
                    TimeZone.getTimeZone("UTC")
            );

            ParsePosition position =
                    new ParsePosition(0);

            Date parsedDate = formatter.parse(
                    normalizedValue,
                    position
            );

            if (parsedDate != null
                    && position.getIndex()
                    == normalizedValue.length()) {

                return parsedDate;
            }
        }

        return null;
    }

    @NonNull
    private static String formatVietnamDate(
            @Nullable Date date,
            @NonNull String pattern
    ) {
        if (date == null) {
            return TEXT_NOT_AVAILABLE;
        }

        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        pattern,
                        VIETNAM_LOCALE
                );

        formatter.setTimeZone(
                VIETNAM_TIME_ZONE
        );

        return formatter.format(date);
    }

    @NonNull
    private static String formatCurrency(
            long amount
    ) {
        if (amount < 0) {
            return TEXT_NOT_AVAILABLE;
        }

        return NumberFormat.getIntegerInstance(
                VIETNAM_LOCALE
        ).format(amount)
                + " ₫";
    }

    @NonNull
    private static String normalizeId(
            @Nullable String id
    ) {
        return isBlank(id)
                ? ""
                : id.trim().toLowerCase(
                Locale.ROOT
        );
    }

    @NonNull
    private static String shortenId(
            @Nullable String id
    ) {
        if (isBlank(id)) {
            return TEXT_NOT_AVAILABLE;
        }

        String normalizedId = id.trim();

        return normalizedId.substring(
                0,
                Math.min(
                        normalizedId.length(),
                        8
                )
        ).toUpperCase(Locale.ROOT);
    }

    @NonNull
    private static String safeText(
            @Nullable String value
    ) {
        return isBlank(value)
                ? TEXT_NOT_AVAILABLE
                : value.trim();
    }

    private static boolean isBlank(
            @Nullable String value
    ) {
        return value == null
                || value.trim().isEmpty();
    }
}