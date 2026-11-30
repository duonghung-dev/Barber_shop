
package com.example.barber_shop.ui.admin.booking;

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
import com.example.barber_shop.data.model.BarberRescheduleRequest;
import com.example.barber_shop.data.model.Booking;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

public final class AdminRescheduleMonitoringAdapter
        extends RecyclerView.Adapter<AdminRescheduleMonitoringAdapter.RequestViewHolder> {

    public interface OnRequestClickListener {
        void onRequestClick(
                @NonNull BarberRescheduleRequest request
        );
    }

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private final List<BarberRescheduleRequest> requests =
            new ArrayList<>();

    private final Map<String, Booking> bookingsByCode =
            new HashMap<>();

    private final Map<String, String> customerNamesById =
            new HashMap<>();

    @Nullable
    private final OnRequestClickListener clickListener;

    private boolean interactionEnabled = true;

    public AdminRescheduleMonitoringAdapter(
            @Nullable OnRequestClickListener listener
    ) {
        this.clickListener = listener;
    }

    @NonNull
    @Override
    public RequestViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        View itemView = LayoutInflater.from(
                parent.getContext()
        ).inflate(
                R.layout.item_admin_reschedule_request,
                parent,
                false
        );

        return new RequestViewHolder(itemView);
    }

    @Override
    public void onBindViewHolder(
            @NonNull RequestViewHolder holder,
            int position
    ) {
        BarberRescheduleRequest request =
                requests.get(position);

        Booking booking = findRelatedBooking(request);

        bindBookingInformation(
                holder,
                request,
                booking
        );

        bindDateTime(holder, request);

        bindReason(holder, request);

        bindCreatedAt(holder, request);

        bindStatus(holder, request);

        bindClickListener(holder);
    }

    @Override
    public int getItemCount() {
        return requests.size();
    }

    public void updateReferenceData(
            @Nullable List<Booking> bookings,
            @Nullable Map<String, String> customerNames
    ) {
        bookingsByCode.clear();
        customerNamesById.clear();

        if (bookings != null) {
            for (Booking booking : bookings) {
                if (booking == null) {
                    continue;
                }

                String bookingCode = normalize(
                        booking.getBookingCode()
                );

                if (bookingCode != null) {
                    bookingsByCode.put(
                            bookingCode,
                            booking
                    );
                }
            }
        }

        if (customerNames != null) {
            for (Map.Entry<String, String> entry
                    : customerNames.entrySet()) {

                String customerId = normalize(
                        entry.getKey()
                );

                String customerName = normalize(
                        entry.getValue()
                );

                if (customerId != null
                        && customerName != null) {
                    customerNamesById.put(
                            customerId,
                            customerName
                    );
                }
            }
        }

        notifyDataSetChanged();
    }

    public void updateRequests(
            @NonNull List<BarberRescheduleRequest> newRequests
    ) {
        List<BarberRescheduleRequest> oldRequests =
                new ArrayList<>(requests);

        List<BarberRescheduleRequest> updatedRequests =
                new ArrayList<>();

        for (BarberRescheduleRequest request : newRequests) {
            if (request != null) {
                updatedRequests.add(request);
            }
        }

        DiffUtil.DiffResult diffResult =
                DiffUtil.calculateDiff(
                        new DiffUtil.Callback() {
                            @Override
                            public int getOldListSize() {
                                return oldRequests.size();
                            }

                            @Override
                            public int getNewListSize() {
                                return updatedRequests.size();
                            }

                            @Override
                            public boolean areItemsTheSame(
                                    int oldItemPosition,
                                    int newItemPosition
                            ) {
                                return oldRequests.get(
                                        oldItemPosition
                                ).getRequestId().equals(
                                        updatedRequests.get(
                                                newItemPosition
                                        ).getRequestId()
                                );
                            }

                            @Override
                            public boolean areContentsTheSame(
                                    int oldItemPosition,
                                    int newItemPosition
                            ) {
                                BarberRescheduleRequest oldRequest =
                                        oldRequests.get(oldItemPosition);

                                BarberRescheduleRequest newRequest =
                                        updatedRequests.get(newItemPosition);

                                return isSameContent(
                                        oldRequest,
                                        newRequest
                                );
                            }
                        }
                );

        requests.clear();
        requests.addAll(updatedRequests);

        diffResult.dispatchUpdatesTo(this);
    }

    public void clearRequests() {
        updateRequests(new ArrayList<>());
    }

    public void setInteractionEnabled(boolean enabled) {
        if (interactionEnabled == enabled) {
            return;
        }

        interactionEnabled = enabled;
        notifyDataSetChanged();
    }

    @Nullable
    private Booking findRelatedBooking(
            @NonNull BarberRescheduleRequest request
    ) {
        Booking booking = bookingsByCode.get(
                request.getBookingCode()
        );

        if (booking == null) {
            return null;
        }

        if (!request.getBarberId().equals(
                booking.getBarberId()
        )) {
            return null;
        }

        return booking;
    }

    private void bindBookingInformation(
            @NonNull RequestViewHolder holder,
            @NonNull BarberRescheduleRequest request,
            @Nullable Booking booking
    ) {
        holder.txtBookingCode.setText(
                request.getBookingCode()
        );

        holder.txtService.setText(
                displayText(
                        request.getServiceName(),
                        "Chưa có thông tin dịch vụ"
                )
        );

        if (booking == null) {
            holder.txtCustomer.setText(
                    "Khách hàng: Chưa có thông tin"
            );

            holder.txtBarber.setText(
                    "Barber: "
                            + displayText(
                            request.getBarberId(),
                            "Chưa có thông tin"
                    )
            );

            holder.txtBranch.setText(
                    "Chi nhánh: Chưa có thông tin"
            );

            return;
        }

        String customerId = normalize(
                booking.getCustomerId()
        );

        String customerName = customerId == null
                ? null
                : customerNamesById.get(customerId);

        if (customerName == null) {
            customerName = displayText(
                    customerId,
                    "Chưa có thông tin"
            );
        }

        holder.txtCustomer.setText(
                "Khách hàng: " + customerName
        );

        holder.txtBarber.setText(
                "Barber: "
                        + displayText(
                        booking.getBarberName(),
                        request.getBarberId()
                )
        );

        holder.txtBranch.setText(
                "Chi nhánh: "
                        + displayText(
                        booking.getBranchName(),
                        displayText(
                                booking.getBranchId(),
                                "Chưa có thông tin"
                        )
                )
        );
    }

    private void bindDateTime(
            @NonNull RequestViewHolder holder,
            @NonNull BarberRescheduleRequest request
    ) {
        holder.txtOriginalDateTime.setText(
                request.getOriginalDateTimeDisplay()
        );

        holder.txtProposedDateTime.setText(
                request.getProposedDateTimeDisplay()
        );
    }

    private void bindReason(
            @NonNull RequestViewHolder holder,
            @NonNull BarberRescheduleRequest request
    ) {
        holder.txtReason.setText(
                "Lý do: "
                        + displayText(
                        request.getReason(),
                        "Không có lý do"
                )
        );
    }

    private void bindCreatedAt(
            @NonNull RequestViewHolder holder,
            @NonNull BarberRescheduleRequest request
    ) {
        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        "HH:mm dd/MM/yyyy",
                        VIETNAM_LOCALE
                );

        String createdAt = formatter.format(
                new Date(request.getCreatedAtMillis())
        );

        holder.txtCreatedAt.setText(
                "Tạo lúc: " + createdAt
        );
    }

    private void bindStatus(
            @NonNull RequestViewHolder holder,
            @NonNull BarberRescheduleRequest request
    ) {
        Context context = holder.itemView.getContext();

        int statusColor = getStatusColor(
                context,
                request.getStatus()
        );

        int surfaceColor = ContextCompat.getColor(
                context,
                R.color.surface
        );

        holder.txtStatus.setText(
                request.getStatusDisplayName()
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

    private int getStatusColor(
            @NonNull Context context,
            @NonNull String status
    ) {
        int colorRes;

        switch (status) {
            case BarberRescheduleRequest.STATUS_PENDING:
                colorRes = R.color.status_pending;
                break;

            case BarberRescheduleRequest.STATUS_ACCEPTED:
                colorRes = R.color.status_completed;
                break;

            case BarberRescheduleRequest.STATUS_REJECTED:
                colorRes = R.color.status_cancelled;
                break;

            case BarberRescheduleRequest.STATUS_CANCELLED:
                colorRes = R.color.text_secondary;
                break;

            default:
                colorRes = R.color.text_secondary;
                break;
        }

        return ContextCompat.getColor(
                context,
                colorRes
        );
    }

    private void bindClickListener(
            @NonNull RequestViewHolder holder
    ) {
        boolean clickable =
                interactionEnabled && clickListener != null;

        holder.cardRequest.setEnabled(clickable);
        holder.cardRequest.setClickable(clickable);

        holder.btnDetail.setEnabled(clickable);

        View.OnClickListener listener = view -> {
            if (!interactionEnabled
                    || clickListener == null) {
                return;
            }

            int position =
                    holder.getBindingAdapterPosition();

            if (position == RecyclerView.NO_POSITION
                    || position >= requests.size()) {
                return;
            }

            clickListener.onRequestClick(
                    requests.get(position)
            );
        };

        holder.cardRequest.setOnClickListener(
                clickable ? listener : null
        );

        holder.btnDetail.setOnClickListener(
                clickable ? listener : null
        );
    }

    private static boolean isSameContent(
            @NonNull BarberRescheduleRequest first,
            @NonNull BarberRescheduleRequest second
    ) {
        return Objects.equals(
                first.getRequestId(),
                second.getRequestId()
        ) && Objects.equals(
                first.getBarberId(),
                second.getBarberId()
        ) && Objects.equals(
                first.getBookingCode(),
                second.getBookingCode()
        ) && Objects.equals(
                first.getServiceName(),
                second.getServiceName()
        ) && Objects.equals(
                first.getOriginalDate(),
                second.getOriginalDate()
        ) && Objects.equals(
                first.getOriginalTime(),
                second.getOriginalTime()
        ) && Objects.equals(
                first.getProposedDate(),
                second.getProposedDate()
        ) && Objects.equals(
                first.getProposedTime(),
                second.getProposedTime()
        ) && Objects.equals(
                first.getReason(),
                second.getReason()
        ) && Objects.equals(
                first.getNote(),
                second.getNote()
        ) && Objects.equals(
                first.getStatus(),
                second.getStatus()
        ) && first.getCreatedAtMillis()
                == second.getCreatedAtMillis();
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

    static final class RequestViewHolder
            extends RecyclerView.ViewHolder {

        private final MaterialCardView cardRequest;
        private final MaterialCardView cardStatus;

        private final TextView txtBookingCode;
        private final TextView txtStatus;
        private final TextView txtService;
        private final TextView txtCustomer;
        private final TextView txtBarber;
        private final TextView txtBranch;
        private final TextView txtOriginalDateTime;
        private final TextView txtProposedDateTime;
        private final TextView txtReason;
        private final TextView txtCreatedAt;

        private final MaterialButton btnDetail;

        private RequestViewHolder(
                @NonNull View itemView
        ) {
            super(itemView);

            cardRequest = itemView.findViewById(
                    R.id.cardAdminRescheduleRequest
            );

            cardStatus = itemView.findViewById(
                    R.id.cardAdminRescheduleItemStatus
            );

            txtBookingCode = itemView.findViewById(
                    R.id.txtAdminRescheduleItemBookingCode
            );

            txtStatus = itemView.findViewById(
                    R.id.txtAdminRescheduleItemStatus
            );

            txtService = itemView.findViewById(
                    R.id.txtAdminRescheduleItemService
            );

            txtCustomer = itemView.findViewById(
                    R.id.txtAdminRescheduleItemCustomer
            );

            txtBarber = itemView.findViewById(
                    R.id.txtAdminRescheduleItemBarber
            );

            txtBranch = itemView.findViewById(
                    R.id.txtAdminRescheduleItemBranch
            );

            txtOriginalDateTime = itemView.findViewById(
                    R.id.txtAdminRescheduleItemOriginalDateTime
            );

            txtProposedDateTime = itemView.findViewById(
                    R.id.txtAdminRescheduleItemProposedDateTime
            );

            txtReason = itemView.findViewById(
                    R.id.txtAdminRescheduleItemReason
            );

            txtCreatedAt = itemView.findViewById(
                    R.id.txtAdminRescheduleItemCreatedAt
            );

            btnDetail = itemView.findViewById(
                    R.id.btnAdminRescheduleItemDetail
            );
        }
    }
}
