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
import com.example.barber_shop.data.remote.dto.response.BarberResponse;
import com.example.barber_shop.data.remote.dto.response.BookingResponse;
import com.example.barber_shop.data.remote.dto.response.BranchResponse;
import com.example.barber_shop.data.remote.dto.response.RescheduleResponse;
import com.example.barber_shop.data.remote.dto.response.ServiceResponse;
import com.example.barber_shop.data.remote.dto.response.UserProfileResponse;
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
import java.util.TimeZone;

public final class AdminRescheduleMonitoringAdapter
        extends RecyclerView.Adapter<
        AdminRescheduleMonitoringAdapter.RequestViewHolder> {

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private static final TimeZone VIETNAM_TIME_ZONE =
            TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    public interface OnRequestClickListener {

        void onRequestClick(
                @NonNull RescheduleResponse request
        );
    }

    private final List<RescheduleResponse> requests =
            new ArrayList<>();

    private final Map<String, BookingResponse> bookingsById =
            new HashMap<>();

    private final Map<String, String> customerNamesById =
            new HashMap<>();

    private final Map<String, String> customerPhonesById =
            new HashMap<>();

    private final Map<String, String> barberNamesById =
            new HashMap<>();

    private final Map<String, String> branchNamesById =
            new HashMap<>();

    private final Map<String, String> serviceNamesById =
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
        View itemView = LayoutInflater
                .from(parent.getContext())
                .inflate(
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
        RescheduleResponse request =
                requests.get(position);

        BookingResponse booking =
                findRelatedBooking(request);

        bindBookingInformation(
                holder,
                request,
                booking
        );

        bindDateTime(holder, request);

        bindReason(holder, request);

        bindCreatedAt(holder, request);

        bindDecidedAt(holder, request);

        bindStatus(holder, request);

        bindClickListener(holder);
    }

    @Override
    public int getItemCount() {
        return requests.size();
    }

    @Override
    public void onViewRecycled(
            @NonNull RequestViewHolder holder
    ) {
        holder.cardRequest.setOnClickListener(null);

        holder.btnDetail.setOnClickListener(null);

        super.onViewRecycled(holder);
    }

    public void updateReferenceData(
            @Nullable List<BookingResponse> bookings,
            @Nullable List<UserProfileResponse> customers,
            @Nullable List<BarberResponse> barbers,
            @Nullable List<BranchResponse> branches,
            @Nullable List<ServiceResponse> services
    ) {
        resetReferenceMaps();

        if (bookings != null) {

            for (BookingResponse booking : bookings) {

                if (booking == null) {
                    continue;
                }

                String bookingId =
                        normalizeKey(booking.getId());

                if (bookingId != null) {

                    bookingsById.put(
                            bookingId,
                            booking
                    );
                }
            }
        }

        if (customers != null) {

            for (UserProfileResponse customer : customers) {

                if (customer == null) {
                    continue;
                }

                putReference(
                        customerNamesById,
                        customer.getId(),
                        customer.getFullName()
                );

                putReference(
                        customerPhonesById,
                        customer.getId(),
                        customer.getPhoneNumber()
                );
            }
        }

        if (barbers != null) {

            for (BarberResponse barber : barbers) {

                if (barber == null) {
                    continue;
                }

                putReference(
                        barberNamesById,
                        barber.getId(),
                        barber.getName()
                );
            }
        }

        if (branches != null) {

            for (BranchResponse branch : branches) {

                if (branch == null) {
                    continue;
                }

                putReference(
                        branchNamesById,
                        branch.getId(),
                        branch.getName()
                );
            }
        }

        if (services != null) {

            for (ServiceResponse service : services) {

                if (service == null) {
                    continue;
                }

                putReference(
                        serviceNamesById,
                        service.getId(),
                        service.getName()
                );
            }
        }

        notifyDataSetChanged();
    }

    private void resetReferenceMaps() {

        bookingsById.clear();

        customerNamesById.clear();

        customerPhonesById.clear();

        barberNamesById.clear();

        branchNamesById.clear();

        serviceNamesById.clear();
    }

    public void clearReferenceData() {

        resetReferenceMaps();

        notifyDataSetChanged();
    }

    public void updateRequests(
            @NonNull List<RescheduleResponse> newRequests
    ) {
        List<RescheduleResponse> oldRequests =
                new ArrayList<>(requests);

        List<RescheduleResponse> updatedRequests =
                new ArrayList<>();

        for (RescheduleResponse request : newRequests) {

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
                                RescheduleResponse oldRequest =
                                        oldRequests.get(
                                                oldItemPosition
                                        );

                                RescheduleResponse newRequest =
                                        updatedRequests.get(
                                                newItemPosition
                                        );

                                return sameId(
                                        oldRequest.getId(),
                                        newRequest.getId()
                                );
                            }

                            @Override
                            public boolean areContentsTheSame(
                                    int oldItemPosition,
                                    int newItemPosition
                            ) {
                                return isSameContent(
                                        oldRequests.get(
                                                oldItemPosition
                                        ),
                                        updatedRequests.get(
                                                newItemPosition
                                        )
                                );
                            }
                        }
                );

        requests.clear();

        requests.addAll(updatedRequests);

        diffResult.dispatchUpdatesTo(this);
    }

    public void clearRequests() {

        updateRequests(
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

    @Nullable
    public BookingResponse findRelatedBooking(
            @Nullable RescheduleResponse request
    ) {
        if (request == null) {

            return null;
        }

        String bookingId =
                normalizeKey(
                        request.getBookingId()
                );

        if (bookingId == null) {

            return null;
        }

        BookingResponse booking =
                bookingsById.get(bookingId);

        if (booking == null) {

            return null;
        }

        if (!sameId(
                request.getBookingId(),
                booking.getId()
        )) {

            return null;
        }

        if (!sameId(
                request.getBarberId(),
                booking.getBarberId()
        )) {

            return null;
        }

        if (!sameId(
                request.getCustomerId(),
                booking.getCustomerId()
        )) {

            return null;
        }

        return booking;
    }

    private void bindBookingInformation(
            @NonNull RequestViewHolder holder,
            @NonNull RescheduleResponse request,
            @Nullable BookingResponse booking
    ) {
        holder.txtBookingCode.setText(
                "Booking: "
                        + displayText(
                        request.getBookingId(),
                        "—"
                )
        );

        String requestId =
                normalize(request.getId());

        holder.txtRequestId.setText(
                requestId == null
                        ? ""
                        : "Mã đề xuất: " + requestId
        );

        holder.txtRequestId.setVisibility(
                requestId == null
                        ? View.GONE
                        : View.VISIBLE
        );

        holder.txtCustomer.setText(
                "Khách hàng: "
                        + resolveCustomerName(
                        request.getCustomerId()
                )
        );

        holder.txtBarber.setText(
                "Barber: "
                        + resolveBarberName(
                        request.getBarberId()
                )
        );

        if (booking == null) {

            holder.txtService.setText(
                    "Chưa xác định dịch vụ"
            );

            holder.txtBranch.setText(
                    "Chi nhánh: Chưa có thông tin"
            );

            return;
        }

        holder.txtService.setText(
                resolveServiceName(
                        booking.getServiceId()
                )
        );

        holder.txtBranch.setText(
                "Chi nhánh: "
                        + resolveBranchName(
                        booking.getBranchId()
                )
        );
    }

    private void bindDateTime(
            @NonNull RequestViewHolder holder,
            @NonNull RescheduleResponse request
    ) {
        holder.txtOriginalDateTime.setText(
                formatOriginalDateTime(request)
        );

        holder.txtProposedDateTime.setText(
                formatProposedDateTime(request)
        );
    }

    private void bindReason(
            @NonNull RequestViewHolder holder,
            @NonNull RescheduleResponse request
    ) {
        holder.txtReason.setText(
                displayText(
                        request.getReason(),
                        "Không có lý do"
                )
        );
    }

    private void bindCreatedAt(
            @NonNull RequestViewHolder holder,
            @NonNull RescheduleResponse request
    ) {
        holder.txtCreatedAt.setText(
                "Tạo lúc: "
                        + formatDateTime(
                        request.getCreatedTimestamp()
                )
        );
    }

    private void bindDecidedAt(
            @NonNull RequestViewHolder holder,
            @NonNull RescheduleResponse request
    ) {
        Long decidedTimestamp =
                request.getDecidedTimestamp();

        if (request.isPending()
                || decidedTimestamp == null) {

            holder.txtDecidedAt.setText("");

            holder.txtDecidedAt.setVisibility(
                    View.GONE
            );

            return;
        }

        String prefix =
                request.isCancelled()
                        ? "Hủy lúc: "
                        : "Phản hồi lúc: ";

        holder.txtDecidedAt.setText(
                prefix
                        + formatDateTime(
                        decidedTimestamp
                )
        );

        holder.txtDecidedAt.setVisibility(
                View.VISIBLE
        );
    }

    private void bindStatus(
            @NonNull RequestViewHolder holder,
            @NonNull RescheduleResponse request
    ) {
        Context context =
                holder.itemView.getContext();

        int statusColor =
                getStatusColor(
                        context,
                        request.getStatus()
                );

        int surfaceColor =
                ContextCompat.getColor(
                        context,
                        R.color.surface
                );

        holder.txtStatus.setText(
                getStatusDisplayName(
                        request.getStatus()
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
            @NonNull RequestViewHolder holder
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
                    || position >= requests.size()) {

                return;
            }

            clickListener.onRequestClick(
                    requests.get(position)
            );
        };

        holder.cardRequest.setOnClickListener(
                clickable
                        ? listener
                        : null
        );

        holder.btnDetail.setOnClickListener(
                clickable
                        ? listener
                        : null
        );

        holder.cardRequest.setEnabled(clickable);

        holder.cardRequest.setClickable(clickable);

        holder.cardRequest.setFocusable(clickable);

        holder.btnDetail.setEnabled(clickable);
    }

    @NonNull
    public String resolveCustomerName(
            @Nullable String customerId
    ) {
        return resolveReference(
                customerNamesById,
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

        return normalize(
                customerPhonesById.get(key)
        );
    }

    @NonNull
    public String resolveBarberName(
            @Nullable String barberId
    ) {
        return resolveReference(
                barberNamesById,
                barberId,
                "Barber"
        );
    }

    @NonNull
    public String resolveBranchName(
            @Nullable String branchId
    ) {
        return resolveReference(
                branchNamesById,
                branchId,
                "Chi nhánh"
        );
    }

    @NonNull
    public String resolveServiceName(
            @Nullable String serviceId
    ) {
        return resolveReference(
                serviceNamesById,
                serviceId,
                "Dịch vụ"
        );
    }

    @Nullable
    public String resolveBranchId(
            @Nullable RescheduleResponse request
    ) {
        BookingResponse booking =
                findRelatedBooking(request);

        return booking == null
                ? null
                : normalize(
                booking.getBranchId()
        );
    }

    @Nullable
    public String resolveServiceId(
            @Nullable RescheduleResponse request
    ) {
        BookingResponse booking =
                findRelatedBooking(request);

        return booking == null
                ? null
                : normalize(
                booking.getServiceId()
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
                    normalize(
                            references.get(key)
                    );

            if (name != null) {

                return name;
            }
        }

        String originalId =
                normalize(id);

        if (originalId != null) {

            return "ID: " + originalId;
        }

        return "Chưa xác định " + entityName;
    }

    @NonNull
    public static String getStatusDisplayName(
            @Nullable String status
    ) {
        if (RescheduleResponse.STATUS_PENDING.equals(status)) {

            return "Chờ phản hồi";
        }

        if (RescheduleResponse.STATUS_ACCEPTED.equals(status)) {

            return "Đã chấp nhận";
        }

        if (RescheduleResponse.STATUS_REJECTED.equals(status)) {

            return "Đã từ chối";
        }

        if (RescheduleResponse.STATUS_CANCELLED.equals(status)) {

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

        if (RescheduleResponse.STATUS_PENDING.equals(status)) {

            colorResource =
                    R.color.status_pending;

        } else if (
                RescheduleResponse.STATUS_ACCEPTED.equals(status)
        ) {

            colorResource =
                    R.color.success;

        } else if (
                RescheduleResponse.STATUS_REJECTED.equals(status)
        ) {

            colorResource =
                    R.color.error;

        } else if (
                RescheduleResponse.STATUS_CANCELLED.equals(status)
        ) {

            colorResource =
                    R.color.text_secondary;
        }

        return ContextCompat.getColor(
                context,
                colorResource
        );
    }

    @NonNull
    public static String getStatusDescription(
            @Nullable String status
    ) {
        if (RescheduleResponse.STATUS_PENDING.equals(status)) {

            return "Đề xuất đang chờ khách hàng phản hồi.";
        }

        if (RescheduleResponse.STATUS_ACCEPTED.equals(status)) {

            return "Khách hàng đã chấp nhận đề xuất đổi lịch. "
                    + "Backend đã xử lý cập nhật thời gian lịch hẹn.";
        }

        if (RescheduleResponse.STATUS_REJECTED.equals(status)) {

            return "Khách hàng đã từ chối đề xuất đổi lịch. "
                    + "Đề xuất này không làm thay đổi "
                    + "thời gian lịch hẹn.";
        }

        if (RescheduleResponse.STATUS_CANCELLED.equals(status)) {

            return "Đề xuất đổi lịch đã bị hủy.";
        }

        return "Trạng thái đề xuất chưa xác định.";
    }

    @NonNull
    public static String formatOriginalDateTime(
            @NonNull RescheduleResponse request
    ) {
        return formatDateTimeRange(
                request.getOriginalStartTimestamp(),
                request.getOriginalEndTimestamp()
        );
    }

    @NonNull
    public static String formatProposedDateTime(
            @NonNull RescheduleResponse request
    ) {
        return formatDateTimeRange(
                request.getProposedStartTimestamp(),
                request.getProposedEndTimestamp()
        );
    }

    @NonNull
    public static String formatDateTimeRange(
            @Nullable Long startTimestamp,
            @Nullable Long endTimestamp
    ) {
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

            return startDate
                    + " · "
                    + startTime
                    + " – "
                    + endTime;
        }

        return startDate
                + " "
                + startTime
                + " – "
                + endDate
                + " "
                + endTime;
    }

    @NonNull
    public static String formatDateTime(
            @Nullable Long timestamp
    ) {
        if (timestamp == null) {

            return "Chưa xác định";
        }

        return formatTimestamp(
                timestamp,
                "HH:mm dd/MM/yyyy"
        );
    }

    @NonNull
    public static String formatDate(
            @Nullable Long timestamp
    ) {
        if (timestamp == null) {

            return "Chưa xác định";
        }

        return formatTimestamp(
                timestamp,
                "dd/MM/yyyy"
        );
    }

    @NonNull
    public static String formatTime(
            @Nullable Long timestamp
    ) {
        if (timestamp == null) {

            return "Chưa xác định";
        }

        return formatTimestamp(
                timestamp,
                "HH:mm"
        );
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

    private static boolean isSameContent(
            @NonNull RescheduleResponse first,
            @NonNull RescheduleResponse second
    ) {
        return Objects.equals(
                first.getId(),
                second.getId()
        )
                && Objects.equals(
                first.getBookingId(),
                second.getBookingId()
        )
                && Objects.equals(
                first.getBarberId(),
                second.getBarberId()
        )
                && Objects.equals(
                first.getCustomerId(),
                second.getCustomerId()
        )
                && Objects.equals(
                first.getOriginalStartAt(),
                second.getOriginalStartAt()
        )
                && Objects.equals(
                first.getOriginalEndAt(),
                second.getOriginalEndAt()
        )
                && Objects.equals(
                first.getProposedStartAt(),
                second.getProposedStartAt()
        )
                && Objects.equals(
                first.getProposedEndAt(),
                second.getProposedEndAt()
        )
                && Objects.equals(
                first.getReason(),
                second.getReason()
        )
                && Objects.equals(
                first.getStatus(),
                second.getStatus()
        )
                && Objects.equals(
                first.getDecidedAt(),
                second.getDecidedAt()
        )
                && Objects.equals(
                first.getDecidedByUserId(),
                second.getDecidedByUserId()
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

    private static void putReference(
            @NonNull Map<String, String> destination,
            @Nullable String id,
            @Nullable String value
    ) {
        String key =
                normalizeKey(id);

        String normalizedValue =
                normalize(value);

        if (key != null
                && normalizedValue != null) {

            destination.put(
                    key,
                    normalizedValue
            );
        }
    }

    private static boolean sameId(
            @Nullable String first,
            @Nullable String second
    ) {
        String firstKey =
                normalizeKey(first);

        String secondKey =
                normalizeKey(second);

        return firstKey != null
                && firstKey.equals(secondKey);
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

        String normalized =
                value.trim();

        return normalized.isEmpty()
                ? null
                : normalized;
    }

    @Nullable
    private static String normalizeKey(
            @Nullable String value
    ) {
        String normalized =
                normalize(value);

        return normalized == null
                ? null
                : normalized.toLowerCase(Locale.ROOT);
    }

    static final class RequestViewHolder
            extends RecyclerView.ViewHolder {

        private final MaterialCardView cardRequest;

        private final MaterialCardView cardStatus;

        private final TextView txtBookingCode;

        private final TextView txtRequestId;

        private final TextView txtStatus;

        private final TextView txtService;

        private final TextView txtCustomer;

        private final TextView txtBarber;

        private final TextView txtBranch;

        private final TextView txtOriginalDateTime;

        private final TextView txtProposedDateTime;

        private final TextView txtReason;

        private final TextView txtCreatedAt;

        private final TextView txtDecidedAt;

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

            txtRequestId = itemView.findViewById(
                    R.id.txtAdminRescheduleItemRequestId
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

            txtDecidedAt = itemView.findViewById(
                    R.id.txtAdminRescheduleItemDecidedAt
            );

            btnDetail = itemView.findViewById(
                    R.id.btnAdminRescheduleItemDetail
            );
        }
    }
}