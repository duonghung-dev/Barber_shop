package com.example.barber_shop.ui.barber.reschedule;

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
import com.example.barber_shop.data.remote.dto.request.CreateRescheduleRequest;
import com.example.barber_shop.data.remote.dto.response.RescheduleResponse;
import com.google.android.material.card.MaterialCardView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Objects;
import java.util.TimeZone;

public class BarberRescheduleAdapter
        extends ListAdapter<RescheduleResponse,
        BarberRescheduleAdapter.RescheduleViewHolder> {

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private static final TimeZone VIETNAM_TIME_ZONE =
            TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    private static final DiffUtil.ItemCallback<RescheduleResponse>
            DIFF_CALLBACK =
            new DiffUtil.ItemCallback<RescheduleResponse>() {

                @Override
                public boolean areItemsTheSame(
                        @NonNull RescheduleResponse oldItem,
                        @NonNull RescheduleResponse newItem
                ) {
                    return oldItem.getId() != null
                            && newItem.getId() != null
                            && oldItem.getId().equalsIgnoreCase(
                            newItem.getId()
                    );
                }

                @Override
                public boolean areContentsTheSame(
                        @NonNull RescheduleResponse oldItem,
                        @NonNull RescheduleResponse newItem
                ) {
                    return Objects.equals(
                            oldItem.getId(),
                            newItem.getId()
                    ) && Objects.equals(
                            oldItem.getBookingId(),
                            newItem.getBookingId()
                    ) && Objects.equals(
                            oldItem.getBarberId(),
                            newItem.getBarberId()
                    ) && Objects.equals(
                            oldItem.getCustomerId(),
                            newItem.getCustomerId()
                    ) && Objects.equals(
                            oldItem.getOriginalStartAt(),
                            newItem.getOriginalStartAt()
                    ) && Objects.equals(
                            oldItem.getOriginalEndAt(),
                            newItem.getOriginalEndAt()
                    ) && Objects.equals(
                            oldItem.getProposedStartAt(),
                            newItem.getProposedStartAt()
                    ) && Objects.equals(
                            oldItem.getProposedEndAt(),
                            newItem.getProposedEndAt()
                    ) && Objects.equals(
                            oldItem.getReason(),
                            newItem.getReason()
                    ) && Objects.equals(
                            oldItem.getStatus(),
                            newItem.getStatus()
                    ) && Objects.equals(
                            oldItem.getDecidedAt(),
                            newItem.getDecidedAt()
                    ) && Objects.equals(
                            oldItem.getDecidedByUserId(),
                            newItem.getDecidedByUserId()
                    ) && Objects.equals(
                            oldItem.getCreatedAt(),
                            newItem.getCreatedAt()
                    ) && Objects.equals(
                            oldItem.getUpdatedAt(),
                            newItem.getUpdatedAt()
                    );
                }
            };

    public BarberRescheduleAdapter() {
        super(DIFF_CALLBACK);
    }

    @NonNull
    @Override
    public RescheduleViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        View itemView =
                LayoutInflater.from(
                        parent.getContext()
                ).inflate(
                        R.layout.item_barber_reschedule_request,
                        parent,
                        false
                );

        return new RescheduleViewHolder(itemView);
    }

    @Override
    public void onBindViewHolder(
            @NonNull RescheduleViewHolder holder,
            int position
    ) {
        RescheduleResponse request =
                getItem(position);

        holder.bind(request);
    }

    static class RescheduleViewHolder
            extends RecyclerView.ViewHolder {

        private final TextView txtService;

        private final TextView txtBookingCode;

        private final MaterialCardView cardStatus;

        private final TextView txtStatus;

        private final TextView txtOriginalDate;

        private final TextView txtOriginalTime;

        private final TextView txtProposedDate;

        private final TextView txtProposedTime;

        private final TextView txtStatusDescription;

        private final TextView txtReason;

        private final TextView txtCreatedAt;

        private final View layoutDecision;

        private final TextView txtDecidedAt;

        private final TextView txtRequestId;

        public RescheduleViewHolder(
                @NonNull View itemView
        ) {
            super(itemView);

            txtService =
                    itemView.findViewById(
                            R.id.txtBarberRescheduleItemService
                    );

            txtBookingCode =
                    itemView.findViewById(
                            R.id.txtBarberRescheduleItemBookingCode
                    );

            cardStatus =
                    itemView.findViewById(
                            R.id.cardBarberRescheduleItemStatus
                    );

            txtStatus =
                    itemView.findViewById(
                            R.id.txtBarberRescheduleItemStatus
                    );

            txtOriginalDate =
                    itemView.findViewById(
                            R.id.txtBarberRescheduleItemOriginalDate
                    );

            txtOriginalTime =
                    itemView.findViewById(
                            R.id.txtBarberRescheduleItemOriginalTime
                    );

            txtProposedDate =
                    itemView.findViewById(
                            R.id.txtBarberRescheduleItemProposedDate
                    );

            txtProposedTime =
                    itemView.findViewById(
                            R.id.txtBarberRescheduleItemProposedTime
                    );

            txtStatusDescription =
                    itemView.findViewById(
                            R.id.txtBarberRescheduleItemStatusDescription
                    );

            txtReason =
                    itemView.findViewById(
                            R.id.txtBarberRescheduleItemReason
                    );

            txtCreatedAt =
                    itemView.findViewById(
                            R.id.txtBarberRescheduleItemCreatedAt
                    );

            layoutDecision =
                    itemView.findViewById(
                            R.id.layoutBarberRescheduleItemDecision
                    );

            txtDecidedAt =
                    itemView.findViewById(
                            R.id.txtBarberRescheduleItemDecidedAt
                    );

            txtRequestId =
                    itemView.findViewById(
                            R.id.txtBarberRescheduleItemRequestId
                    );
        }

        private void bind(
                @NonNull RescheduleResponse request
        ) {
            txtService.setText(
                    "Đề xuất đổi lịch"
            );

            txtBookingCode.setText(
                    displayValue(
                            request.getBookingId()
                    )
            );

            bindStatus(request);

            bindTimeRange(
                    txtOriginalDate,
                    txtOriginalTime,
                    request.getOriginalStartTimestamp(),
                    request.getOriginalEndTimestamp()
            );

            bindTimeRange(
                    txtProposedDate,
                    txtProposedTime,
                    request.getProposedStartTimestamp(),
                    request.getProposedEndTimestamp()
            );

            String reason =
                    CreateRescheduleRequest.normalizeReason(
                            request.getReason()
                    );

            txtReason.setText(
                    reason == null
                            ? "Không có lý do."
                            : reason
            );

            txtCreatedAt.setText(
                    formatDateTime(
                            request.getCreatedTimestamp()
                    )
            );

            bindDecision(request);

            txtRequestId.setText(
                    displayValue(
                            request.getId()
                    )
            );
        }

        private void bindStatus(
                @NonNull RescheduleResponse request
        ) {
            String statusText;

            String statusDescription;

            int statusColorRes;

            if (request.isPending()) {

                statusText =
                        "Chờ phản hồi";

                statusDescription =
                        "Đang chờ khách hàng phản hồi. "
                                + "Khung giờ đề xuất chưa được giữ chỗ.";

                statusColorRes =
                        R.color.status_pending;

            } else if (request.isAccepted()) {

                statusText =
                        "Đã chấp nhận";

                statusDescription =
                        "Khách hàng đã chấp nhận đề xuất "
                                + "và hệ thống đã cập nhật "
                                + "thời gian lịch hẹn.";

                statusColorRes =
                        R.color.success;

            } else if (request.isRejected()) {

                statusText =
                        "Đã từ chối";

                statusDescription =
                        "Khách hàng đã từ chối đề xuất. "
                                + "Đề xuất này không làm "
                                + "thay đổi thời gian lịch hẹn.";

                statusColorRes =
                        R.color.error;

            } else if (request.isCancelled()) {

                statusText =
                        "Đã hủy";

                statusDescription =
                        "Đề xuất đã bị hủy bởi hệ thống "
                                + "và không còn chờ khách hàng phản hồi.";

                statusColorRes =
                        R.color.text_secondary;

            } else {

                statusText =
                        "Không xác định";

                statusDescription =
                        "Không xác định được trạng thái đề xuất.";

                statusColorRes =
                        R.color.text_secondary;
            }

            int statusColor =
                    ContextCompat.getColor(
                            itemView.getContext(),
                            statusColorRes
                    );

            int surfaceColor =
                    ContextCompat.getColor(
                            itemView.getContext(),
                            R.color.surface
                    );

            int backgroundColor =
                    ColorUtils.blendARGB(
                            surfaceColor,
                            statusColor,
                            0.10f
                    );

            txtStatus.setText(
                    statusText
            );

            txtStatus.setTextColor(
                    statusColor
            );

            cardStatus.setCardBackgroundColor(
                    backgroundColor
            );

            txtStatusDescription.setText(
                    statusDescription
            );

            txtStatusDescription.setVisibility(
                    View.VISIBLE
            );
        }

        private void bindTimeRange(
                @NonNull TextView dateView,
                @NonNull TextView timeView,
                @Nullable Long startTimestamp,
                @Nullable Long endTimestamp
        ) {
            if (startTimestamp == null
                    || endTimestamp == null
                    || startTimestamp >= endTimestamp) {

                dateView.setText("—");

                timeView.setText("—");

                return;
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

                dateView.setText(
                        startDate
                );

                timeView.setText(
                        startTime
                                + " – "
                                + endTime
                );

            } else {

                dateView.setText(
                        startDate
                                + " – "
                                + endDate
                );

                timeView.setText(
                        startTime
                                + " – "
                                + endTime
                );
            }
        }

        private void bindDecision(
                @NonNull RescheduleResponse request
        ) {
            Long decidedTimestamp =
                    request.getDecidedTimestamp();

            if (request.isPending()
                    || decidedTimestamp == null) {

                layoutDecision.setVisibility(
                        View.GONE
                );

                txtDecidedAt.setText("—");

                return;
            }

            layoutDecision.setVisibility(
                    View.VISIBLE
            );

            txtDecidedAt.setText(
                    formatDateTime(
                            decidedTimestamp
                    )
            );
        }
    }

    @NonNull
    private static String formatDateTime(
            @Nullable Long timestamp
    ) {
        if (timestamp == null) {
            return "—";
        }

        return formatTimestamp(
                timestamp,
                "dd/MM/yyyy • HH:mm"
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
    private static String displayValue(
            @Nullable String value
    ) {
        if (value == null
                || value.trim().isEmpty()) {
            return "—";
        }

        return value.trim();
    }
}