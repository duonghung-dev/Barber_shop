
package com.example.barber_shop.ui.admin.schedule;

import android.content.Context;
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
import com.example.barber_shop.data.model.Barber;
import com.example.barber_shop.data.model.BarberTimeOff;
import com.example.barber_shop.data.model.Branch;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

public final class AdminTimeOffApprovalAdapter
        extends RecyclerView.Adapter<AdminTimeOffApprovalAdapter.RequestViewHolder> {

    public interface OnRequestActionListener {

        void onRequestClick(@NonNull BarberTimeOff request);

        void onApproveClick(@NonNull BarberTimeOff request);

        void onRejectClick(@NonNull BarberTimeOff request);
    }

    private static final Locale VIETNAM_LOCALE = new Locale("vi", "VN");

    private final List<BarberTimeOff> requests = new ArrayList<>();

    private final Map<String, String> barberNames = new HashMap<>();
    private final Map<String, String> barberBranchIds = new HashMap<>();
    private final Map<String, String> branchNames = new HashMap<>();

    @Nullable
    private final OnRequestActionListener actionListener;

    private boolean interactionEnabled = true;

    public AdminTimeOffApprovalAdapter(
            @Nullable OnRequestActionListener listener
    ) {
        this.actionListener = listener;
    }

    @NonNull
    @Override
    public RequestViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        View itemView = LayoutInflater.from(parent.getContext()).inflate(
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
        BarberTimeOff request = requests.get(position);

        String barberName = resolveBarberName(request.getBarberId());
        String branchName = resolveBranchName(request.getBarberId());

        holder.txtBarberName.setText(barberName);

        holder.txtCode.setText(
                "Mã yêu cầu: " + request.getRequestId()
        );

        holder.txtBranch.setText(
                "Chi nhánh: " + branchName
        );

        holder.txtType.setText(
                request.getTypeDisplayName()
        );

        holder.txtDateRange.setText(
                formatDateRange(
                        request.getStartDate(),
                        request.getEndDate()
                )
        );

        bindTimeRange(holder, request);
        bindReasonAndNote(holder, request);
        bindStatus(holder, request);
        bindCreatedAt(holder, request);
        bindActions(holder, request);

        holder.cardRequest.setEnabled(interactionEnabled);

        holder.cardRequest.setContentDescription(
                barberName
                        + ", " + request.getTypeDisplayName()
                        + ", " + formatDateRange(
                        request.getStartDate(),
                        request.getEndDate()
                )
                        + ", " + request.getStatusDisplayName()
        );

        holder.cardRequest.setOnClickListener(view -> {
            BarberTimeOff selectedRequest = getRequestAt(holder);

            if (!interactionEnabled
                    || selectedRequest == null
                    || actionListener == null) {
                return;
            }

            actionListener.onRequestClick(selectedRequest);
        });
    }

    @Override
    public int getItemCount() {
        return requests.size();
    }

    public void updateReferenceData(
            @NonNull List<Barber> barbers,
            @NonNull List<Branch> branches
    ) {
        barberNames.clear();
        barberBranchIds.clear();
        branchNames.clear();

        for (Barber barber : barbers) {
            if (barber == null) {
                continue;
            }

            String barberKey = normalizeKey(barber.getId());

            if (barberKey == null) {
                continue;
            }

            barberNames.put(
                    barberKey,
                    displayText(barber.getName(), barber.getId())
            );

            String branchId = normalizeText(barber.getBranchId());

            if (branchId != null) {
                barberBranchIds.put(barberKey, branchId);
            }
        }

        for (Branch branch : branches) {
            if (branch == null) {
                continue;
            }

            String branchKey = normalizeKey(branch.getId());

            if (branchKey == null) {
                continue;
            }

            branchNames.put(
                    branchKey,
                    displayText(branch.getName(), branch.getId())
            );
        }

        notifyDataSetChanged();
    }

    public void updateRequests(
            @NonNull List<BarberTimeOff> newRequests
    ) {
        List<BarberTimeOff> previousRequests =
                new ArrayList<>(requests);

        List<BarberTimeOff> updatedRequests =
                new ArrayList<>();

        for (BarberTimeOff request : newRequests) {
            if (request != null) {
                updatedRequests.add(request);
            }
        }

        DiffUtil.DiffResult diffResult = DiffUtil.calculateDiff(
                new DiffUtil.Callback() {

                    @Override
                    public int getOldListSize() {
                        return previousRequests.size();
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
                        BarberTimeOff oldRequest =
                                previousRequests.get(oldItemPosition);

                        BarberTimeOff newRequest =
                                updatedRequests.get(newItemPosition);

                        return oldRequest.getRequestId().equals(
                                newRequest.getRequestId()
                        );
                    }

                    @Override
                    public boolean areContentsTheSame(
                            int oldItemPosition,
                            int newItemPosition
                    ) {
                        BarberTimeOff oldRequest =
                                previousRequests.get(oldItemPosition);

                        BarberTimeOff newRequest =
                                updatedRequests.get(newItemPosition);

                        return Objects.equals(
                                oldRequest.getRequestId(),
                                newRequest.getRequestId()
                        )
                                && Objects.equals(
                                oldRequest.getBarberId(),
                                newRequest.getBarberId()
                        )
                                && Objects.equals(
                                oldRequest.getType(),
                                newRequest.getType()
                        )
                                && Objects.equals(
                                oldRequest.getStartDate(),
                                newRequest.getStartDate()
                        )
                                && Objects.equals(
                                oldRequest.getEndDate(),
                                newRequest.getEndDate()
                        )
                                && Objects.equals(
                                oldRequest.getStartTime(),
                                newRequest.getStartTime()
                        )
                                && Objects.equals(
                                oldRequest.getEndTime(),
                                newRequest.getEndTime()
                        )
                                && Objects.equals(
                                oldRequest.getReason(),
                                newRequest.getReason()
                        )
                                && Objects.equals(
                                oldRequest.getNote(),
                                newRequest.getNote()
                        )
                                && Objects.equals(
                                oldRequest.getStatus(),
                                newRequest.getStatus()
                        )
                                && oldRequest.getCreatedAtMillis()
                                == newRequest.getCreatedAtMillis();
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

    private void bindTimeRange(
            @NonNull RequestViewHolder holder,
            @NonNull BarberTimeOff request
    ) {
        if (request.isHourly()) {
            holder.txtTimeRange.setVisibility(View.VISIBLE);

            holder.txtTimeRange.setText(
                    request.getStartTime()
                            + " – "
                            + request.getEndTime()
            );
        } else {
            holder.txtTimeRange.setText("");
            holder.txtTimeRange.setVisibility(View.GONE);
        }
    }

    private void bindReasonAndNote(
            @NonNull RequestViewHolder holder,
            @NonNull BarberTimeOff request
    ) {
        holder.txtReason.setText(request.getReason());

        String note = normalizeText(request.getNote());

        if (note == null) {
            holder.layoutNote.setVisibility(View.GONE);
            holder.txtNote.setText("");
        } else {
            holder.layoutNote.setVisibility(View.VISIBLE);
            holder.txtNote.setText(note);
        }
    }

    private void bindStatus(
            @NonNull RequestViewHolder holder,
            @NonNull BarberTimeOff request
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

        holder.txtStatus.setTextColor(statusColor);

        holder.cardStatus.setCardBackgroundColor(
                ColorUtils.blendARGB(
                        surfaceColor,
                        statusColor,
                        0.12f
                )
        );
    }

    private void bindCreatedAt(
            @NonNull RequestViewHolder holder,
            @NonNull BarberTimeOff request
    ) {
        SimpleDateFormat formatter = new SimpleDateFormat(
                "dd/MM/yyyy HH:mm",
                VIETNAM_LOCALE
        );

        String createdAt = formatter.format(
                new Date(request.getCreatedAtMillis())
        );

        holder.txtCreatedAt.setText(
                "Ngày gửi: " + createdAt
        );
    }

    private void bindActions(
            @NonNull RequestViewHolder holder,
            @NonNull BarberTimeOff request
    ) {
        boolean pending = request.isPending();

        holder.layoutActions.setVisibility(
                pending ? View.VISIBLE : View.GONE
        );

        holder.btnApprove.setEnabled(
                pending && interactionEnabled
        );

        holder.btnReject.setEnabled(
                pending && interactionEnabled
        );

        holder.btnApprove.setOnClickListener(view -> {
            BarberTimeOff selectedRequest = getRequestAt(holder);

            if (!interactionEnabled
                    || selectedRequest == null
                    || !selectedRequest.isPending()
                    || actionListener == null) {
                return;
            }

            actionListener.onApproveClick(selectedRequest);
        });

        holder.btnReject.setOnClickListener(view -> {
            BarberTimeOff selectedRequest = getRequestAt(holder);

            if (!interactionEnabled
                    || selectedRequest == null
                    || !selectedRequest.isPending()
                    || actionListener == null) {
                return;
            }

            actionListener.onRejectClick(selectedRequest);
        });
    }

    @Nullable
    private BarberTimeOff getRequestAt(
            @NonNull RequestViewHolder holder
    ) {
        int position = holder.getBindingAdapterPosition();

        if (position == RecyclerView.NO_POSITION
                || position < 0
                || position >= requests.size()) {
            return null;
        }

        return requests.get(position);
    }

    private static int getStatusColor(
            @NonNull Context context,
            @NonNull String status
    ) {
        int colorResId;

        switch (status) {
            case BarberTimeOff.STATUS_PENDING:
                colorResId = R.color.status_pending;
                break;

            case BarberTimeOff.STATUS_APPROVED:
                colorResId = R.color.status_completed;
                break;

            case BarberTimeOff.STATUS_REJECTED:
                colorResId = R.color.status_cancelled;
                break;

            case BarberTimeOff.STATUS_CANCELLED:
                colorResId = R.color.text_secondary;
                break;

            default:
                colorResId = R.color.text_secondary;
                break;
        }

        return ContextCompat.getColor(
                context,
                colorResId
        );
    }

    @NonNull
    private String resolveBarberName(
            @NonNull String barberId
    ) {
        String key = normalizeKey(barberId);

        String name = key == null
                ? null
                : barberNames.get(key);

        return name == null
                ? "Barber (" + barberId + ")"
                : name;
    }

    @NonNull
    private String resolveBranchName(
            @NonNull String barberId
    ) {
        String barberKey = normalizeKey(barberId);

        if (barberKey == null) {
            return "Chưa xác định";
        }

        String branchId = barberBranchIds.get(barberKey);

        if (branchId == null) {
            return "Chưa xác định";
        }

        String branchKey = normalizeKey(branchId);

        String branchName = branchKey == null
                ? null
                : branchNames.get(branchKey);

        return branchName == null
                ? "Chi nhánh (" + branchId + ")"
                : branchName;
    }

    @NonNull
    private static String formatDateRange(
            @NonNull String startDate,
            @NonNull String endDate
    ) {
        String formattedStart = formatDate(startDate);
        String formattedEnd = formatDate(endDate);

        if (startDate.equals(endDate)) {
            return formattedStart;
        }

        return formattedStart + " – " + formattedEnd;
    }

    @NonNull
    private static String formatDate(
            @NonNull String date
    ) {
        SimpleDateFormat source = new SimpleDateFormat(
                "yyyy-MM-dd",
                Locale.US
        );

        SimpleDateFormat destination = new SimpleDateFormat(
                "dd/MM/yyyy",
                VIETNAM_LOCALE
        );

        source.setLenient(false);

        ParsePosition position = new ParsePosition(0);

        Date parsedDate = source.parse(
                date,
                position
        );

        if (parsedDate == null
                || position.getIndex() != date.length()) {
            return date;
        }

        return destination.format(parsedDate);
    }

    @NonNull
    private static String displayText(
            @Nullable String value,
            @Nullable String fallback
    ) {
        String normalized = normalizeText(value);

        if (normalized != null) {
            return normalized;
        }

        return fallback == null ? "" : fallback.trim();
    }

    @Nullable
    private static String normalizeText(
            @Nullable String value
    ) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }

        return value.trim();
    }

    @Nullable
    private static String normalizeKey(
            @Nullable String value
    ) {
        String normalized = normalizeText(value);

        return normalized == null
                ? null
                : normalized.toLowerCase(Locale.ROOT);
    }

    static final class RequestViewHolder
            extends RecyclerView.ViewHolder {

        private final MaterialCardView cardRequest;
        private final MaterialCardView cardStatus;

        private final TextView txtBarberName;
        private final TextView txtCode;
        private final TextView txtBranch;
        private final TextView txtType;
        private final TextView txtDateRange;
        private final TextView txtTimeRange;
        private final TextView txtReason;
        private final TextView txtNote;
        private final TextView txtStatus;
        private final TextView txtCreatedAt;

        private final LinearLayout layoutNote;
        private final LinearLayout layoutActions;

        private final MaterialButton btnApprove;
        private final MaterialButton btnReject;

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

            txtCode = itemView.findViewById(
                    R.id.txtAdminTimeOffRequestCode
            );

            txtBranch = itemView.findViewById(
                    R.id.txtAdminTimeOffRequestBranch
            );

            txtType = itemView.findViewById(
                    R.id.txtAdminTimeOffRequestType
            );

            txtDateRange = itemView.findViewById(
                    R.id.txtAdminTimeOffRequestDateRange
            );

            txtTimeRange = itemView.findViewById(
                    R.id.txtAdminTimeOffRequestTimeRange
            );

            txtReason = itemView.findViewById(
                    R.id.txtAdminTimeOffRequestReason
            );

            txtNote = itemView.findViewById(
                    R.id.txtAdminTimeOffRequestNote
            );

            txtStatus = itemView.findViewById(
                    R.id.txtAdminTimeOffRequestStatus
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
        }
    }
}
