
package com.example.barber_shop.ui.admin.schedule;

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
import com.example.barber_shop.data.remote.dto.response.BranchResponse;
import com.example.barber_shop.data.remote.dto.response.TimeOffResponse;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TimeZone;

public final class AdminTimeOffApprovalAdapter
        extends RecyclerView.Adapter<
        AdminTimeOffApprovalAdapter.RequestViewHolder> {

    public static final String STATUS_ALL = "ALL";
    public static final String STATUS_UPCOMING = "UPCOMING";
    public static final String STATUS_ONGOING = "ONGOING";
    public static final String STATUS_PAST = "PAST";
    public static final String STATUS_UNKNOWN = "UNKNOWN";

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private static final TimeZone VIETNAM_TIME_ZONE =
            TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    public interface OnRequestActionListener {

        void onRequestClick(
                @NonNull TimeOffResponse request
        );

        void onDeleteClick(
                @NonNull TimeOffResponse request
        );
    }

    private static final class TimeOffItem {

        private final TimeOffResponse request;
        private final String status;

        private TimeOffItem(
                @NonNull TimeOffResponse request,
                @NonNull String status
        ) {
            this.request = request;
            this.status = status;
        }
    }

    private final List<TimeOffItem> items =
            new ArrayList<>();

    private final Map<String, String> barberNames =
            new HashMap<>();

    private final Map<String, String> barberBranchIds =
            new HashMap<>();

    private final Map<String, String> branchNames =
            new HashMap<>();

    @Nullable
    private final OnRequestActionListener actionListener;

    private boolean interactionEnabled = false;

    public AdminTimeOffApprovalAdapter(
            @Nullable OnRequestActionListener listener
    ) {
        this.actionListener = listener;
        setHasStableIds(false);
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
                        R.layout.item_admin_time_off_request,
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
        TimeOffItem item = items.get(position);

        TimeOffResponse request = item.request;

        bindBarberInformation(holder, request);

        bindTimeInformation(holder, request);

        bindStatus(holder, item.status);

        bindReason(holder, request);

        bindCreatedAt(holder, request);

        bindActions(holder, request);

        holder.txtCode.setVisibility(View.GONE);

        holder.txtTimeRange.setVisibility(View.GONE);

        holder.layoutNote.setVisibility(View.GONE);

        holder.btnApprove.setVisibility(View.GONE);

        holder.btnReject.setVisibility(View.GONE);

        holder.btnApprove.setEnabled(false);

        holder.btnReject.setEnabled(false);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    @Override
    public void onViewRecycled(
            @NonNull RequestViewHolder holder
    ) {
        holder.cardRequest.setOnClickListener(null);

        holder.btnDetail.setOnClickListener(null);

        holder.btnDelete.setOnClickListener(null);

        holder.btnApprove.setOnClickListener(null);

        holder.btnReject.setOnClickListener(null);

        super.onViewRecycled(holder);
    }

    public void updateReferenceData(
            @NonNull List<BarberResponse> barbers,
            @NonNull List<BranchResponse> branches
    ) {
        barberNames.clear();

        barberBranchIds.clear();

        branchNames.clear();

        for (BarberResponse barber : barbers) {

            if (barber == null) {
                continue;
            }

            String barberId =
                    normalizeKey(barber.getId());

            if (barberId.isEmpty()) {
                continue;
            }

            barberNames.put(
                    barberId,
                    displayText(
                            barber.getName(),
                            barberId
                    )
            );

            String branchId =
                    normalizeKey(barber.getBranchId());

            if (!branchId.isEmpty()) {

                barberBranchIds.put(
                        barberId,
                        branchId
                );
            }
        }

        for (BranchResponse branch : branches) {

            if (branch == null) {
                continue;
            }

            String branchId =
                    normalizeKey(branch.getId());

            if (branchId.isEmpty()) {
                continue;
            }

            branchNames.put(
                    branchId,
                    displayText(
                            branch.getName(),
                            branchId
                    )
            );
        }

        notifyDataSetChanged();
    }

    public void updateRequests(
            @NonNull List<TimeOffResponse> requests
    ) {
        updateRequests(
                requests,
                System.currentTimeMillis()
        );
    }

    public void updateRequests(
            @NonNull List<TimeOffResponse> requests,
            long currentTimestamp
    ) {
        List<TimeOffItem> updated =
                new ArrayList<>();

        Set<String> usedIds =
                new HashSet<>();

        for (TimeOffResponse request : requests) {

            if (request == null
                    || !request.isValid()) {

                continue;
            }

            String id =
                    normalizeKey(request.getId());

            if (id.isEmpty()
                    || !usedIds.add(id)) {

                continue;
            }

            updated.add(
                    new TimeOffItem(
                            request,
                            getStatusCode(
                                    request,
                                    currentTimestamp
                            )
                    )
            );
        }

        replaceItems(updated);
    }

    public void clearRequests() {

        replaceItems(
                new ArrayList<>()
        );
    }

    public void refreshTimeStatuses(
            long currentTimestamp
    ) {
        List<TimeOffResponse> requests =
                new ArrayList<>();

        for (TimeOffItem item : items) {

            requests.add(item.request);
        }

        updateRequests(
                requests,
                currentTimestamp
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

    private void replaceItems(
            @NonNull List<TimeOffItem> updatedItems
    ) {
        List<TimeOffItem> previous =
                new ArrayList<>(items);

        List<TimeOffItem> updated =
                new ArrayList<>(updatedItems);

        DiffUtil.DiffResult result =
                DiffUtil.calculateDiff(
                        new DiffUtil.Callback() {

                            @Override
                            public int getOldListSize() {
                                return previous.size();
                            }

                            @Override
                            public int getNewListSize() {
                                return updated.size();
                            }

                            @Override
                            public boolean areItemsTheSame(
                                    int oldPosition,
                                    int newPosition
                            ) {
                                return normalizeKey(
                                        previous.get(oldPosition)
                                                .request.getId()
                                ).equals(
                                        normalizeKey(
                                                updated.get(newPosition)
                                                        .request.getId()
                                        )
                                );
                            }

                            @Override
                            public boolean areContentsTheSame(
                                    int oldPosition,
                                    int newPosition
                            ) {
                                TimeOffItem oldItem =
                                        previous.get(oldPosition);

                                TimeOffItem newItem =
                                        updated.get(newPosition);

                                TimeOffResponse oldRequest =
                                        oldItem.request;

                                TimeOffResponse newRequest =
                                        newItem.request;

                                return Objects.equals(
                                        oldRequest.getId(),
                                        newRequest.getId()
                                )
                                        && Objects.equals(
                                        oldRequest.getBarberId(),
                                        newRequest.getBarberId()
                                )
                                        && Objects.equals(
                                        oldRequest.getStartAt(),
                                        newRequest.getStartAt()
                                )
                                        && Objects.equals(
                                        oldRequest.getEndAt(),
                                        newRequest.getEndAt()
                                )
                                        && Objects.equals(
                                        oldRequest.getReason(),
                                        newRequest.getReason()
                                )
                                        && Objects.equals(
                                        oldRequest.getCreatedAt(),
                                        newRequest.getCreatedAt()
                                )
                                        && Objects.equals(
                                        oldRequest.getUpdatedAt(),
                                        newRequest.getUpdatedAt()
                                )
                                        && Objects.equals(
                                        oldItem.status,
                                        newItem.status
                                );
                            }
                        }
                );

        items.clear();

        items.addAll(updated);

        result.dispatchUpdatesTo(this);
    }

    private void bindBarberInformation(
            @NonNull RequestViewHolder holder,
            @NonNull TimeOffResponse request
    ) {
        String barberName =
                resolveBarberName(
                        request.getBarberId()
                );

        String branchName =
                resolveBranchName(
                        request.getBarberId()
                );

        holder.txtBarberName.setText(barberName);

        holder.txtBranch.setText(
                "Chi nhánh: " + branchName
        );

        holder.txtCode.setText(
                "UUID: " + request.getId()
        );
    }

    private void bindTimeInformation(
            @NonNull RequestViewHolder holder,
            @NonNull TimeOffResponse request
    ) {
        Long start =
                request.getStartTimestamp();

        Long end =
                request.getEndTimestamp();

        holder.txtDateRange.setText(
                formatDateRange(request)
        );

        holder.txtType.setText(
                formatType(request)
        );

        holder.txtStartTime.setText(
                formatTime(start)
        );

        holder.txtStartDate.setText(
                formatDate(start)
        );

        holder.txtEndTime.setText(
                formatTime(end)
        );

        holder.txtEndDate.setText(
                formatDate(end)
        );

        holder.txtTimeRange.setText(
                formatDateTime(start)
                        + " – "
                        + formatDateTime(end)
        );

        holder.txtDuration.setText(
                "Thời lượng nghỉ: "
                        + formatDuration(
                        request.getDurationMinutes()
                )
        );
    }

    private void bindStatus(
            @NonNull RequestViewHolder holder,
            @NonNull String status
    ) {
        Context context =
                holder.itemView.getContext();

        int colorResource;

        switch (status) {

            case STATUS_UPCOMING:

                colorResource =
                        R.color.status_pending;

                break;

            case STATUS_ONGOING:

                colorResource =
                        R.color.status_confirmed;

                break;

            default:

                colorResource =
                        R.color.text_secondary;

                break;
        }

        int statusColor =
                ContextCompat.getColor(
                        context,
                        colorResource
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

    private void bindReason(
            @NonNull RequestViewHolder holder,
            @NonNull TimeOffResponse request
    ) {
        holder.txtReason.setText(
                displayText(
                        request.getReason(),
                        "Không có lý do"
                )
        );

        holder.txtNote.setText("");

        holder.layoutNote.setVisibility(
                View.GONE
        );
    }

    private void bindCreatedAt(
            @NonNull RequestViewHolder holder,
            @NonNull TimeOffResponse request
    ) {
        String createdAt =
                safeText(request.getCreatedAt());

        holder.txtCreatedAt.setText(
                "Ngày tạo: "
                        + formatApiTimestamp(createdAt)
        );

        holder.txtCreatedAt.setVisibility(
                createdAt.isEmpty()
                        ? View.GONE
                        : View.VISIBLE
        );
    }

    private void bindActions(
            @NonNull RequestViewHolder holder,
            @NonNull TimeOffResponse request
    ) {
        boolean enabled =
                interactionEnabled
                        && actionListener != null;

        holder.cardRequest.setOnClickListener(null);

        holder.cardRequest.setClickable(false);

        holder.cardRequest.setFocusable(false);

        holder.layoutActions.setVisibility(
                View.VISIBLE
        );

        holder.btnDetail.setVisibility(
                View.VISIBLE
        );

        holder.btnDelete.setVisibility(
                View.VISIBLE
        );

        holder.btnDetail.setEnabled(enabled);

        holder.btnDelete.setEnabled(enabled);

        holder.btnDetail.setContentDescription(
                "Xem chi tiết thời gian nghỉ "
                        + formatDateRange(request)
        );

        holder.btnDelete.setContentDescription(
                "Xóa thời gian nghỉ "
                        + formatDateRange(request)
        );

        holder.btnDetail.setOnClickListener(
                view -> {

                    TimeOffResponse selected =
                            getRequestAt(holder);

                    if (selected == null
                            || actionListener == null) {

                        return;
                    }

                    actionListener.onRequestClick(
                            selected
                    );
                }
        );

        holder.btnDelete.setOnClickListener(
                view -> {

                    TimeOffResponse selected =
                            getRequestAt(holder);

                    if (selected == null
                            || actionListener == null) {

                        return;
                    }

                    actionListener.onDeleteClick(
                            selected
                    );
                }
        );
    }

    @Nullable
    private TimeOffResponse getRequestAt(
            @NonNull RequestViewHolder holder
    ) {
        if (!interactionEnabled) {

            return null;
        }

        int position =
                holder.getBindingAdapterPosition();

        if (position == RecyclerView.NO_POSITION
                || position < 0
                || position >= items.size()) {

            return null;
        }

        return items.get(position).request;
    }

    @NonNull
    public String resolveBarberName(
            @Nullable String barberId
    ) {
        String id =
                normalizeKey(barberId);

        return displayText(
                barberNames.get(id),
                "Barber chưa xác định"
        );
    }

    @NonNull
    public String resolveBranchName(
            @Nullable String barberId
    ) {
        String branchId =
                barberBranchIds.get(
                        normalizeKey(barberId)
                );

        return displayText(
                branchNames.get(branchId),
                "Chưa xác định"
        );
    }

    @NonNull
    public static String getStatusCode(
            @Nullable TimeOffResponse request,
            long currentTimestamp
    ) {
        if (request == null
                || !request.isValid()) {

            return STATUS_UNKNOWN;
        }

        if (request.isUpcoming(currentTimestamp)) {

            return STATUS_UPCOMING;
        }

        if (request.isOngoing(currentTimestamp)) {

            return STATUS_ONGOING;
        }

        if (request.isPast(currentTimestamp)) {

            return STATUS_PAST;
        }

        return STATUS_UNKNOWN;
    }

    @NonNull
    public static String getStatusDisplayName(
            @Nullable String status
    ) {
        switch (safeText(status)) {

            case STATUS_ALL:
                return "Tất cả";

            case STATUS_UPCOMING:
                return "Sắp tới";

            case STATUS_ONGOING:
                return "Đang nghỉ";

            case STATUS_PAST:
                return "Đã qua";

            default:
                return "Chưa xác định";
        }
    }

    @NonNull
    public static String formatType(
            @NonNull TimeOffResponse request
    ) {
        Long start =
                request.getStartTimestamp();

        Long end =
                request.getEndTimestamp();

        if (start == null
                || end == null
                || end <= start) {

            return "Chưa xác định";
        }

        if (isMidnight(start)
                && isMidnight(end)) {

            Calendar nextDay =
                    Calendar.getInstance(
                            VIETNAM_TIME_ZONE
                    );

            nextDay.setTimeInMillis(start);

            nextDay.add(
                    Calendar.DAY_OF_MONTH,
                    1
            );

            if (nextDay.getTimeInMillis() == end) {

                return "Nghỉ cả ngày";
            }

            return "Nghỉ nhiều ngày";
        }

        if (formatDate(start).equals(
                formatDate(end - 1L)
        )) {

            return "Nghỉ theo giờ";
        }

        return "Nghỉ qua ngày";
    }

    private static boolean isMidnight(
            long timestamp
    ) {
        Calendar calendar =
                Calendar.getInstance(
                        VIETNAM_TIME_ZONE
                );

        calendar.setTimeInMillis(timestamp);

        return calendar.get(
                Calendar.HOUR_OF_DAY
        ) == 0
                && calendar.get(
                Calendar.MINUTE
        ) == 0
                && calendar.get(
                Calendar.SECOND
        ) == 0
                && calendar.get(
                Calendar.MILLISECOND
        ) == 0;
    }

    @NonNull
    public static String formatDateRange(
            @NonNull TimeOffResponse request
    ) {
        Long start =
                request.getStartTimestamp();

        Long end =
                request.getEndTimestamp();

        if (start == null
                || end == null
                || end <= start) {

            return "Chưa xác định";
        }

        String startDate =
                formatDate(start);

        String lastCoveredDate =
                formatDate(end - 1L);

        if (startDate.equals(lastCoveredDate)) {

            return startDate;
        }

        return startDate
                + " – "
                + lastCoveredDate;
    }

    @NonNull
    public static String formatDate(
            @Nullable Long timestamp
    ) {
        return formatTimestamp(
                timestamp,
                "dd/MM/yyyy"
        );
    }

    @NonNull
    public static String formatTime(
            @Nullable Long timestamp
    ) {
        return formatTimestamp(
                timestamp,
                "HH:mm"
        );
    }

    @NonNull
    public static String formatDateTime(
            @Nullable Long timestamp
    ) {
        return formatTimestamp(
                timestamp,
                "dd/MM/yyyy HH:mm"
        );
    }

    @NonNull
    private static String formatTimestamp(
            @Nullable Long timestamp,
            @NonNull String pattern
    ) {
        if (timestamp == null) {

            return "—";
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
    public static String formatApiTimestamp(
            @Nullable String value
    ) {
        String normalized =
                safeText(value);

        if (normalized.isEmpty()) {

            return "Chưa xác định";
        }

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

            Date parsed =
                    formatter.parse(
                            normalized,
                            position
                    );

            if (parsed != null
                    && position.getIndex()
                    == normalized.length()) {

                return formatDateTime(
                        parsed.getTime()
                );
            }
        }

        return normalized;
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
    private static String normalizeKey(
            @Nullable String value
    ) {
        return safeText(value)
                .toLowerCase(Locale.ROOT);
    }

    @NonNull
    private static String safeText(
            @Nullable String value
    ) {
        return value == null
                ? ""
                : value.trim();
    }

    @NonNull
    private static String displayText(
            @Nullable String value,
            @NonNull String fallback
    ) {
        String normalized =
                safeText(value);

        return normalized.isEmpty()
                ? fallback
                : normalized;
    }

    static final class RequestViewHolder
            extends RecyclerView.ViewHolder {

        private final MaterialCardView cardRequest;
        private final MaterialCardView cardStatus;

        private final TextView txtBarberName;
        private final TextView txtBranch;
        private final TextView txtCode;
        private final TextView txtType;
        private final TextView txtStatus;
        private final TextView txtDateRange;
        private final TextView txtTimeRange;
        private final TextView txtStartTime;
        private final TextView txtStartDate;
        private final TextView txtEndTime;
        private final TextView txtEndDate;
        private final TextView txtDuration;
        private final TextView txtReason;
        private final TextView txtNote;
        private final TextView txtCreatedAt;

        private final View layoutNote;
        private final View layoutActions;

        private final MaterialButton btnApprove;
        private final MaterialButton btnReject;
        private final MaterialButton btnDelete;
        private final MaterialButton btnDetail;

        private RequestViewHolder(
                @NonNull View itemView
        ) {
            super(itemView);

            cardRequest = itemView.findViewById(
                    R.id.cardAdminTimeOffRequestItem
            );

            cardStatus = itemView.findViewById(
                    R.id.cardAdminTimeOffRequestStatus
            );

            txtBarberName = itemView.findViewById(
                    R.id.txtAdminTimeOffRequestBarberName
            );

            txtBranch = itemView.findViewById(
                    R.id.txtAdminTimeOffRequestBranch
            );

            txtCode = itemView.findViewById(
                    R.id.txtAdminTimeOffRequestCode
            );

            txtType = itemView.findViewById(
                    R.id.txtAdminTimeOffRequestType
            );

            txtStatus = itemView.findViewById(
                    R.id.txtAdminTimeOffRequestStatus
            );

            txtDateRange = itemView.findViewById(
                    R.id.txtAdminTimeOffRequestDateRange
            );

            txtTimeRange = itemView.findViewById(
                    R.id.txtAdminTimeOffRequestTimeRange
            );

            txtStartTime = itemView.findViewById(
                    R.id.txtAdminTimeOffRequestStartTime
            );

            txtStartDate = itemView.findViewById(
                    R.id.txtAdminTimeOffRequestStartDate
            );

            txtEndTime = itemView.findViewById(
                    R.id.txtAdminTimeOffRequestEndTime
            );

            txtEndDate = itemView.findViewById(
                    R.id.txtAdminTimeOffRequestEndDate
            );

            txtDuration = itemView.findViewById(
                    R.id.txtAdminTimeOffRequestDuration
            );

            txtReason = itemView.findViewById(
                    R.id.txtAdminTimeOffRequestReason
            );

            txtNote = itemView.findViewById(
                    R.id.txtAdminTimeOffRequestNote
            );

            txtCreatedAt = itemView.findViewById(
                    R.id.txtAdminTimeOffRequestCreatedAt
            );

            layoutNote = itemView.findViewById(
                    R.id.layoutAdminTimeOffRequestNote
            );

            layoutActions = itemView.findViewById(
                    R.id.layoutAdminTimeOffRequestActions
            );

            btnApprove = itemView.findViewById(
                    R.id.btnAdminTimeOffApprove
            );

            btnReject = itemView.findViewById(
                    R.id.btnAdminTimeOffReject
            );

            btnDelete = itemView.findViewById(
                    R.id.btnAdminTimeOffRequestDelete
            );

            btnDetail = itemView.findViewById(
                    R.id.btnAdminTimeOffRequestDetail
            );
        }
    }
}
