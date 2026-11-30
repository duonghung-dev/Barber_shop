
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
import com.example.barber_shop.data.model.User;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

public final class AdminCustomerAdapter
        extends RecyclerView.Adapter<AdminCustomerAdapter.CustomerViewHolder> {

    public interface OnCustomerClickListener {
        void onCustomerClick(@NonNull User customer);
    }

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private final List<CustomerItem> customerItems =
            new ArrayList<>();

    @Nullable
    private final OnCustomerClickListener clickListener;

    private boolean interactionEnabled = true;

    private static final class CustomerItem {

        private final User customer;
        private final int bookingCount;

        private CustomerItem(
                @NonNull User customer,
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
        View itemView = LayoutInflater.from(
                parent.getContext()
        ).inflate(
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
        bindBookingInformation(holder, item.bookingCount);
        bindClickListener(holder);
    }

    @Override
    public int getItemCount() {
        return customerItems.size();
    }

    public void updateCustomers(
            @NonNull List<User> customers,
            @Nullable List<Booking> bookings
    ) {
        Map<String, Integer> bookingCounts =
                calculateBookingCounts(bookings);

        List<CustomerItem> updatedItems =
                new ArrayList<>();

        for (User customer : customers) {
            if (customer == null || !customer.isCustomer()) {
                continue;
            }

            String customerId = normalize(
                    customer.getUserId()
            );

            if (customerId == null) {
                continue;
            }

            int bookingCount = bookingCounts.getOrDefault(
                    customerId,
                    0
            );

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
                                User oldCustomer =
                                        oldItems.get(
                                                oldItemPosition
                                        ).customer;

                                User newCustomer =
                                        updatedItems.get(
                                                newItemPosition
                                        ).customer;

                                return oldCustomer.getUserId().equals(
                                        newCustomer.getUserId()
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

    public void setInteractionEnabled(boolean enabled) {
        if (interactionEnabled == enabled) {
            return;
        }

        interactionEnabled = enabled;
        notifyDataSetChanged();
    }

    private Map<String, Integer> calculateBookingCounts(
            @Nullable List<Booking> bookings
    ) {
        Map<String, Integer> result = new HashMap<>();

        if (bookings == null) {
            return result;
        }

        for (Booking booking : bookings) {
            if (booking == null) {
                continue;
            }

            String customerId = normalize(
                    booking.getCustomerId()
            );

            if (customerId == null) {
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
            @NonNull User customer
    ) {
        holder.txtName.setText(
                displayText(
                        customer.getFullName(),
                        "Chưa có tên khách hàng"
                )
        );

        holder.txtCode.setText(
                "Mã KH: " + displayText(
                        customer.getUserId(),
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

    private void bindBookingInformation(
            @NonNull CustomerViewHolder holder,
            int bookingCount
    ) {
        holder.txtBookingCount.setText(
                String.format(
                        VIETNAM_LOCALE,
                        "%d lịch hẹn",
                        bookingCount
                )
        );

        Context context = holder.itemView.getContext();

        int surfaceColor = ContextCompat.getColor(
                context,
                R.color.surface
        );

        if (bookingCount > 0) {
            int statusColor = ContextCompat.getColor(
                    context,
                    R.color.status_completed
            );

            holder.txtStatus.setText(
                    "Đã đặt lịch"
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

        } else {
            int statusColor = ContextCompat.getColor(
                    context,
                    R.color.status_pending
            );

            holder.txtStatus.setText(
                    "Chưa đặt lịch"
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
    }

    private void bindClickListener(
            @NonNull CustomerViewHolder holder
    ) {
        boolean clickable =
                interactionEnabled && clickListener != null;

        holder.cardCustomer.setEnabled(clickable);
        holder.cardCustomer.setClickable(clickable);
        holder.btnDetail.setEnabled(clickable);

        View.OnClickListener listener = view -> {
            if (!interactionEnabled
                    || clickListener == null) {
                return;
            }

            int position =
                    holder.getBindingAdapterPosition();

            if (position == RecyclerView.NO_POSITION
                    || position >= customerItems.size()) {
                return;
            }

            User customer =
                    customerItems.get(position).customer;

            clickListener.onCustomerClick(customer);
        };

        holder.cardCustomer.setOnClickListener(
                clickable ? listener : null
        );

        holder.btnDetail.setOnClickListener(
                clickable ? listener : null
        );
    }

    private static boolean isSameContent(
            @NonNull CustomerItem first,
            @NonNull CustomerItem second
    ) {
        User firstCustomer = first.customer;
        User secondCustomer = second.customer;

        return Objects.equals(
                firstCustomer.getUserId(),
                secondCustomer.getUserId()
        ) && Objects.equals(
                firstCustomer.getFullName(),
                secondCustomer.getFullName()
        ) && Objects.equals(
                firstCustomer.getEmail(),
                secondCustomer.getEmail()
        ) && Objects.equals(
                firstCustomer.getPhoneNumber(),
                secondCustomer.getPhoneNumber()
        ) && Objects.equals(
                firstCustomer.getRole(),
                secondCustomer.getRole()
        ) && first.bookingCount == second.bookingCount;
    }

    @NonNull
    private static String displayText(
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

    static final class CustomerViewHolder
            extends RecyclerView.ViewHolder {

        private final MaterialCardView cardCustomer;
        private final MaterialCardView cardStatus;

        private final TextView txtName;
        private final TextView txtCode;
        private final TextView txtStatus;
        private final TextView txtEmail;
        private final TextView txtPhone;
        private final TextView txtBookingCount;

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

            btnDetail = itemView.findViewById(
                    R.id.btnAdminCustomerItemDetail
            );
        }
    }
}
