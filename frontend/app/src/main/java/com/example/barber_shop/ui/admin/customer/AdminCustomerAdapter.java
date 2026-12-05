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
import com.example.barber_shop.data.remote.dto.response.BookingResponse;
import com.example.barber_shop.data.remote.dto.response.UserProfileResponse;
import com.example.barber_shop.data.repository.AdminCustomerRemoteRepository;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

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

public final class AdminCustomerAdapter
        extends RecyclerView.Adapter<AdminCustomerAdapter.CustomerViewHolder> {

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private static final TimeZone VIETNAM_TIME_ZONE =
            TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    public static final int UNKNOWN_BOOKING_COUNT = -1;

    public interface OnCustomerClickListener {

        void onCustomerClick(
                @NonNull UserProfileResponse customer
        );
    }

    private final List<CustomerItem> customerItems =
            new ArrayList<>();

    @Nullable
    private final OnCustomerClickListener clickListener;

    private boolean interactionEnabled = true;

    private static final class CustomerItem {

        private final UserProfileResponse customer;

        private final int bookingCount;

        private CustomerItem(
                @NonNull UserProfileResponse customer,
                int bookingCount
        ) {
            this.customer = customer;
            this.bookingCount = bookingCount;
        }
    }

    public AdminCustomerAdapter(
            @Nullable OnCustomerClickListener listener
    ) {
        this.clickListener = listener;
    }

    @NonNull
    @Override
    public CustomerViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        View itemView = LayoutInflater
                .from(parent.getContext())
                .inflate(
                        R.layout.item_admin_customer,
                        parent,
                        false
                );

        return new CustomerViewHolder(itemView);
    }

    @Override
    public void onBindViewHolder(
            @NonNull CustomerViewHolder holder,
            int position
    ) {
        CustomerItem item = customerItems.get(position);

        bindCustomerInformation(holder, item.customer);

        bindAvatar(holder, item.customer);

        bindAccountStatus(holder, item.customer);

        bindCreatedAt(holder, item.customer);

        bindBookingInformation(holder, item.bookingCount);

        bindClickListener(holder);
    }

    @Override
    public int getItemCount() {
        return customerItems.size();
    }

    @Override
    public void onViewRecycled(
            @NonNull CustomerViewHolder holder
    ) {
        holder.cardCustomer.setOnClickListener(null);

        holder.btnDetail.setOnClickListener(null);

        super.onViewRecycled(holder);
    }

    public void updateCustomers(
            @NonNull List<UserProfileResponse> customers,
            @Nullable List<BookingResponse> bookings
    ) {
        Map<String, Integer> bookingCounts =
                calculateBookingCounts(bookings);

        boolean bookingDataAvailable = bookings != null;

        List<CustomerItem> updatedItems =
                new ArrayList<>();

        Set<String> customerIds =
                new HashSet<>();

        for (UserProfileResponse customer : customers) {

            if (!AdminCustomerRemoteRepository
                    .isValidCustomer(customer)) {

                continue;
            }

            String customerId = normalizeId(
                    customer.getId()
            );

            if (customerId == null
                    || !customerIds.add(customerId)) {

                continue;
            }

            int bookingCount = bookingDataAvailable
                    ? bookingCounts.getOrDefault(customerId, 0)
                    : UNKNOWN_BOOKING_COUNT;

            updatedItems.add(
                    new CustomerItem(
                            customer,
                            bookingCount
                    )
            );
        }

        List<CustomerItem> oldItems =
                new ArrayList<>(customerItems);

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
                                UserProfileResponse oldCustomer =
                                        oldItems.get(oldItemPosition)
                                                .customer;

                                UserProfileResponse newCustomer =
                                        updatedItems.get(newItemPosition)
                                                .customer;

                                return sameId(
                                        oldCustomer.getId(),
                                        newCustomer.getId()
                                );
                            }

                            @Override
                            public boolean areContentsTheSame(
                                    int oldItemPosition,
                                    int newItemPosition
                            ) {
                                return isSameContent(
                                        oldItems.get(oldItemPosition),
                                        updatedItems.get(newItemPosition)
                                );
                            }
                        }
                );

        customerItems.clear();

        customerItems.addAll(updatedItems);

        diffResult.dispatchUpdatesTo(this);
    }

    public void clearCustomers() {

        updateCustomers(
                new ArrayList<>(),
                null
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

    @NonNull
    public static Map<String, Integer> calculateBookingCounts(
            @Nullable List<BookingResponse> bookings
    ) {
        Map<String, Integer> result =
                new HashMap<>();

        if (bookings == null) {

            return result;
        }

        Set<String> bookingIds =
                new HashSet<>();

        for (BookingResponse booking : bookings) {

            if (booking == null) {

                continue;
            }

            String bookingId = normalizeId(
                    booking.getId()
            );

            String customerId = normalizeId(
                    booking.getCustomerId()
            );

            if (bookingId == null
                    || customerId == null
                    || !bookingIds.add(bookingId)) {

                continue;
            }

            int currentCount = result.getOrDefault(
                    customerId,
                    0
            );

            result.put(
                    customerId,
                    currentCount + 1
            );
        }

        return result;
    }

    private void bindCustomerInformation(
            @NonNull CustomerViewHolder holder,
            @NonNull UserProfileResponse customer
    ) {
        holder.txtName.setText(
                displayText(
                        customer.getFullName(),
                        "Chưa có tên khách hàng"
                )
        );

        holder.txtCode.setText(
                "Mã KH: " + displayText(
                        customer.getId(),
                        "—"
                )
        );

        holder.txtEmail.setText(
                displayText(
                        customer.getEmail(),
                        "Chưa cập nhật"
                )
        );

        holder.txtPhone.setText(
                displayText(
                        customer.getPhoneNumber(),
                        "Chưa cập nhật"
                )
        );
    }

    private void bindAvatar(
            @NonNull CustomerViewHolder holder,
            @NonNull UserProfileResponse customer
    ) {
        holder.txtAvatar.setText(
                getAvatarInitial(
                        customer.getFullName()
                )
        );

        holder.cardAvatar.setVisibility(
                View.VISIBLE
        );
    }

    private void bindAccountStatus(
            @NonNull CustomerViewHolder holder,
            @NonNull UserProfileResponse customer
    ) {
        Context context =
                holder.itemView.getContext();

        String status = customer.getStatus();

        int statusColor = getAccountStatusColor(
                context,
                status
        );

        holder.cardAccountStatus.setVisibility(
                View.VISIBLE
        );

        applyStatusStyle(
                context,
                holder.cardAccountStatus,
                holder.txtAccountStatus,
                getAccountStatusDisplayName(status),
                statusColor
        );
    }

    private void bindCreatedAt(
            @NonNull CustomerViewHolder holder,
            @NonNull UserProfileResponse customer
    ) {
        holder.txtCreatedAt.setText(
                formatDate(
                        customer.getCreatedAt()
                )
        );

        holder.layoutCreatedAt.setVisibility(
                View.VISIBLE
        );
    }

    private void bindBookingInformation(
            @NonNull CustomerViewHolder holder,
            int bookingCount
    ) {
        Context context =
                holder.itemView.getContext();

        int statusColor = getBookingStatusColor(
                context,
                bookingCount
        );

        holder.txtBookingCount.setText(
                formatBookingCount(bookingCount)
        );

        applyStatusStyle(
                context,
                holder.cardStatus,
                holder.txtStatus,
                getBookingStatusDisplayName(bookingCount),
                statusColor
        );
    }

    private static void applyStatusStyle(
            @NonNull Context context,
            @NonNull MaterialCardView card,
            @NonNull TextView textView,
            @NonNull String label,
            int color
    ) {
        int surfaceColor = ContextCompat.getColor(
                context,
                R.color.surface
        );

        textView.setText(label);

        textView.setTextColor(color);

        card.setCardBackgroundColor(
                ColorUtils.blendARGB(
                        surfaceColor,
                        color,
                        0.12f
                )
        );
    }

    private void bindClickListener(
            @NonNull CustomerViewHolder holder
    ) {
        boolean clickable = interactionEnabled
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
                    || position >= customerItems.size()) {

                return;
            }

            UserProfileResponse customer =
                    customerItems.get(position).customer;

            clickListener.onCustomerClick(customer);
        };

        holder.cardCustomer.setOnClickListener(
                clickable ? listener : null
        );

        holder.btnDetail.setOnClickListener(
                clickable ? listener : null
        );

        holder.cardCustomer.setEnabled(clickable);

        holder.cardCustomer.setClickable(clickable);

        holder.cardCustomer.setFocusable(clickable);

        holder.btnDetail.setEnabled(clickable);
    }

    @NonNull
    public static String getAccountStatusDisplayName(
            @Nullable String status
    ) {
        if (AdminCustomerRemoteRepository.STATUS_ACTIVE
                .equals(status)) {

            return "Đang hoạt động";
        }

        if (AdminCustomerRemoteRepository.STATUS_INACTIVE
                .equals(status)) {

            return "Đã vô hiệu hóa";
        }

        return "Chưa xác định";
    }

    public static int getAccountStatusColor(
            @NonNull Context context,
            @Nullable String status
    ) {
        int colorResource = R.color.text_secondary;

        if (AdminCustomerRemoteRepository.STATUS_ACTIVE
                .equals(status)) {

            colorResource = R.color.success;

        } else if (
                AdminCustomerRemoteRepository.STATUS_INACTIVE
                        .equals(status)
        ) {

            colorResource = R.color.error;
        }

        return ContextCompat.getColor(
                context,
                colorResource
        );
    }

    @NonNull
    public static String getAccountStatusDescription(
            @Nullable String status
    ) {
        if (AdminCustomerRemoteRepository.STATUS_ACTIVE
                .equals(status)) {

            return "Tài khoản khách hàng đang hoạt động.";
        }

        if (AdminCustomerRemoteRepository.STATUS_INACTIVE
                .equals(status)) {

            return "Tài khoản khách hàng đã bị vô hiệu hóa.";
        }

        return "Chưa xác định được trạng thái tài khoản.";
    }

    @NonNull
    public static String getBookingStatusDisplayName(
            int bookingCount
    ) {
        if (bookingCount < 0) {

            return "Chưa xác định";
        }

        if (bookingCount == 0) {

            return "Chưa đặt lịch";
        }

        return "Đã đặt lịch";
    }

    public static int getBookingStatusColor(
            @NonNull Context context,
            int bookingCount
    ) {
        int colorResource;

        if (bookingCount < 0) {

            colorResource = R.color.text_secondary;

        } else if (bookingCount == 0) {

            colorResource = R.color.status_pending;

        } else {

            colorResource = R.color.status_completed;
        }

        return ContextCompat.getColor(
                context,
                colorResource
        );
    }

    @NonNull
    public static String formatBookingCount(
            int bookingCount
    ) {
        if (bookingCount < 0) {

            return "—";
        }

        return String.format(
                VIETNAM_LOCALE,
                "%d lịch hẹn",
                bookingCount
        );
    }

    @NonNull
    public static String getAvatarInitial(
            @Nullable String fullName
    ) {
        String normalized = normalize(fullName);

        if (normalized == null) {

            return "?";
        }

        String[] nameParts = normalized.split("\\s+");

        String lastName =
                nameParts[nameParts.length - 1];

        int codePoint =
                lastName.codePointAt(0);

        return new String(
                Character.toChars(codePoint)
        ).toUpperCase(VIETNAM_LOCALE);
    }

    @NonNull
    public static String formatDate(
            @Nullable String value
    ) {
        return formatTimestamp(
                value,
                "dd/MM/yyyy"
        );
    }

    @NonNull
    public static String formatDateTime(
            @Nullable String value
    ) {
        return formatTimestamp(
                value,
                "HH:mm dd/MM/yyyy"
        );
    }

    @NonNull
    private static String formatTimestamp(
            @Nullable String value,
            @NonNull String pattern
    ) {
        Long timestamp =
                CreateRescheduleRequest.parseIsoTimestamp(
                        normalize(value)
                );

        if (timestamp == null) {

            return "Chưa xác định";
        }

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

    @NonNull
    public static String formatBirthDate(
            @Nullable String value
    ) {
        String normalized = normalize(value);

        if (normalized == null) {

            return "Chưa cập nhật";
        }

        if (!normalized.matches(
                "[0-9]{4}-[0-9]{2}-[0-9]{2}"
        )) {

            return "Chưa xác định";
        }

        SimpleDateFormat inputFormat =
                new SimpleDateFormat(
                        "yyyy-MM-dd",
                        Locale.US
                );

        inputFormat.setLenient(false);

        inputFormat.setTimeZone(
                VIETNAM_TIME_ZONE
        );

        SimpleDateFormat outputFormat =
                new SimpleDateFormat(
                        "dd/MM/yyyy",
                        VIETNAM_LOCALE
                );

        outputFormat.setTimeZone(
                VIETNAM_TIME_ZONE
        );

        try {

            Date date = inputFormat.parse(normalized);

            if (date != null) {

                return outputFormat.format(date);
            }

        } catch (java.text.ParseException exception) {

            return "Chưa xác định";
        }

        return "Chưa xác định";
    }

    private static boolean isSameContent(
            @NonNull CustomerItem first,
            @NonNull CustomerItem second
    ) {
        UserProfileResponse a = first.customer;

        UserProfileResponse b = second.customer;

        return Objects.equals(a.getId(), b.getId())
                && Objects.equals(a.getFullName(), b.getFullName())
                && Objects.equals(a.getEmail(), b.getEmail())
                && Objects.equals(a.getPhoneNumber(), b.getPhoneNumber())
                && Objects.equals(a.getBirthDate(), b.getBirthDate())
                && Objects.equals(a.getAddress(), b.getAddress())
                && Objects.equals(a.getRole(), b.getRole())
                && Objects.equals(a.getStatus(), b.getStatus())
                && Objects.equals(a.getCreatedAt(), b.getCreatedAt())
                && Objects.equals(a.getUpdatedAt(), b.getUpdatedAt())
                && first.bookingCount == second.bookingCount;
    }

    private static boolean sameId(
            @Nullable String first,
            @Nullable String second
    ) {
        String firstId = normalizeId(first);

        String secondId = normalizeId(second);

        return firstId != null
                && firstId.equals(secondId);
    }

    @NonNull
    public static String displayText(
            @Nullable String value,
            @NonNull String fallback
    ) {
        String normalized = normalize(value);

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

    @Nullable
    public static String normalizeId(
            @Nullable String value
    ) {
        String normalized = normalize(value);

        if (!AdminCustomerRemoteRepository
                .isValidUuid(normalized)) {

            return null;
        }

        return normalized.toLowerCase(Locale.ROOT);
    }

    static final class CustomerViewHolder
            extends RecyclerView.ViewHolder {

        private final MaterialCardView cardCustomer;

        private final MaterialCardView cardStatus;

        private final MaterialCardView cardAvatar;

        private final MaterialCardView cardAccountStatus;

        private final TextView txtName;

        private final TextView txtCode;

        private final TextView txtStatus;

        private final TextView txtEmail;

        private final TextView txtPhone;

        private final TextView txtBookingCount;

        private final TextView txtAvatar;

        private final TextView txtAccountStatus;

        private final TextView txtCreatedAt;

        private final View layoutCreatedAt;

        private final MaterialButton btnDetail;

        private CustomerViewHolder(
                @NonNull View itemView
        ) {
            super(itemView);

            cardCustomer = itemView.findViewById(
                    R.id.cardAdminCustomerItem
            );

            cardStatus = itemView.findViewById(
                    R.id.cardAdminCustomerItemStatus
            );

            cardAvatar = itemView.findViewById(
                    R.id.cardAdminCustomerItemAvatar
            );

            cardAccountStatus = itemView.findViewById(
                    R.id.cardAdminCustomerItemAccountStatus
            );

            txtName = itemView.findViewById(
                    R.id.txtAdminCustomerItemName
            );

            txtCode = itemView.findViewById(
                    R.id.txtAdminCustomerItemCode
            );

            txtStatus = itemView.findViewById(
                    R.id.txtAdminCustomerItemStatus
            );

            txtEmail = itemView.findViewById(
                    R.id.txtAdminCustomerItemEmail
            );

            txtPhone = itemView.findViewById(
                    R.id.txtAdminCustomerItemPhone
            );

            txtBookingCount = itemView.findViewById(
                    R.id.txtAdminCustomerItemBookingCount
            );

            txtAvatar = itemView.findViewById(
                    R.id.txtAdminCustomerItemAvatar
            );

            txtAccountStatus = itemView.findViewById(
                    R.id.txtAdminCustomerItemAccountStatus
            );

            txtCreatedAt = itemView.findViewById(
                    R.id.txtAdminCustomerItemCreatedAt
            );

            layoutCreatedAt = itemView.findViewById(
                    R.id.layoutAdminCustomerItemCreatedAt
            );

            btnDetail = itemView.findViewById(
                    R.id.btnAdminCustomerItemDetail
            );
        }
    }
}