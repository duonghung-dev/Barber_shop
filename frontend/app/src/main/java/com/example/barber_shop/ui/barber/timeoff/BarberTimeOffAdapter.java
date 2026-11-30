package com.example.barber_shop.ui.barber.timeoff;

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
import com.example.barber_shop.data.remote.dto.response.TimeOffResponse;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.Objects;
import java.util.TimeZone;

public class BarberTimeOffAdapter
        extends ListAdapter<
        TimeOffResponse,
        BarberTimeOffAdapter.TimeOffViewHolder> {

    public interface OnDeleteTimeOffClickListener {

        void onDeleteTimeOffClick(
                @NonNull TimeOffResponse timeOff
        );
    }

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private static final TimeZone VIETNAM_TIME_ZONE =
            TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    private static final long MILLIS_PER_SECOND = 1000L;

    private static final long MILLIS_PER_MINUTE = 60000L;

    private static final long MILLIS_PER_HOUR = 3600000L;

    private static final long MILLIS_PER_DAY = 86400000L;

    private static final DiffUtil.ItemCallback<TimeOffResponse>
            DIFF_CALLBACK =
            new DiffUtil.ItemCallback<TimeOffResponse>() {

                @Override
                public boolean areItemsTheSame(
                        @NonNull TimeOffResponse oldItem,
                        @NonNull TimeOffResponse newItem
                ) {
                    return sameId(
                            oldItem.getId(),
                            newItem.getId()
                    );
                }

                @Override
                public boolean areContentsTheSame(
                        @NonNull TimeOffResponse oldItem,
                        @NonNull TimeOffResponse newItem
                ) {
                    return Objects.equals(
                            oldItem.getId(),
                            newItem.getId()
                    ) && Objects.equals(
                            oldItem.getBarberId(),
                            newItem.getBarberId()
                    ) && Objects.equals(
                            oldItem.getStartAt(),
                            newItem.getStartAt()
                    ) && Objects.equals(
                            oldItem.getEndAt(),
                            newItem.getEndAt()
                    ) && Objects.equals(
                            oldItem.getReason(),
                            newItem.getReason()
                    ) && Objects.equals(
                            oldItem.getCreatedAt(),
                            newItem.getCreatedAt()
                    ) && Objects.equals(
                            oldItem.getUpdatedAt(),
                            newItem.getUpdatedAt()
                    );
                }
            };

    private final OnDeleteTimeOffClickListener
            deleteTimeOffClickListener;

    private boolean actionsEnabled = false;

    private long currentTimestamp =
            System.currentTimeMillis();

    public BarberTimeOffAdapter(
            @NonNull OnDeleteTimeOffClickListener listener
    ) {
        super(DIFF_CALLBACK);

        if (listener == null) {
            throw new IllegalArgumentException(
                    "Listener xóa thời gian nghỉ "
                            + "không được để trống."
            );
        }

        this.deleteTimeOffClickListener = listener;
    }

    @NonNull
    @Override
    public TimeOffViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        View itemView =
                LayoutInflater.from(
                        parent.getContext()
                ).inflate(
                        R.layout.item_barber_time_off_request,
                        parent,
                        false
                );

        return new TimeOffViewHolder(itemView);
    }

    @Override
    public void onBindViewHolder(
            @NonNull TimeOffViewHolder holder,
            int position
    ) {
        TimeOffResponse timeOff =
                getItem(position);

        holder.bind(
                timeOff,
                currentTimestamp
        );

        holder.bindActions(
                actionsEnabled
                        && timeOff.isValid()
        );

        holder.btnDelete.setOnClickListener(
                view -> {

                    if (!actionsEnabled) {
                        return;
                    }

                    int currentPosition =
                            holder.getBindingAdapterPosition();

                    if (currentPosition
                            == RecyclerView.NO_POSITION
                            || currentPosition < 0
                            || currentPosition >= getItemCount()) {
                        return;
                    }

                    TimeOffResponse currentTimeOff =
                            getItem(currentPosition);

                    if (!currentTimeOff.isValid()
                            || !sameId(
                            timeOff.getId(),
                            currentTimeOff.getId()
                    )) {
                        return;
                    }

                    deleteTimeOffClickListener
                            .onDeleteTimeOffClick(
                                    currentTimeOff
                            );
                }
        );
    }

    @Override
    public void onViewRecycled(
            @NonNull TimeOffViewHolder holder
    ) {
        holder.btnDelete.setOnClickListener(null);

        holder.btnDelete.setEnabled(false);

        super.onViewRecycled(holder);
    }

    public void setActionsEnabled(
            boolean enabled
    ) {
        if (actionsEnabled == enabled) {
            return;
        }

        actionsEnabled = enabled;

        if (getItemCount() > 0) {
            notifyItemRangeChanged(
                    0,
                    getItemCount()
            );
        }
    }

    public boolean areActionsEnabled() {
        return actionsEnabled;
    }

    public void refreshTimeStatus() {
        refreshTimeStatus(
                System.currentTimeMillis()
        );
    }

    public void refreshTimeStatus(
            long timestamp
    ) {
        long previousTimestamp =
                currentTimestamp;

        currentTimestamp = timestamp;

        for (int position = 0;
             position < getItemCount();
             position++) {

            TimeOffResponse timeOff =
                    getItem(position);

            int previousStatus =
                    resolveTimeStatus(
                            timeOff,
                            previousTimestamp
                    );

            int currentStatus =
                    resolveTimeStatus(
                            timeOff,
                            currentTimestamp
                    );

            if (previousStatus != currentStatus) {
                notifyItemChanged(position);
            }
        }
    }

    private static int resolveTimeStatus(
            @Nullable TimeOffResponse timeOff,
            long timestamp
    ) {
        if (timeOff == null
                || !timeOff.isValid()) {
            return 0;
        }

        if (timeOff.isUpcoming(timestamp)) {
            return 1;
        }

        if (timeOff.isOngoing(timestamp)) {
            return 2;
        }

        if (timeOff.isPast(timestamp)) {
            return 3;
        }

        return 0;
    }

    static class TimeOffViewHolder
            extends RecyclerView.ViewHolder {

        private final TextView txtType;

        private final TextView txtStatus;

        private final MaterialCardView cardStatus;

        private final TextView txtDateRange;

        private final View layoutTimeRange;

        private final TextView txtTimeRange;

        private final TextView txtDuration;

        private final TextView txtReason;

        private final TextView txtCreatedAt;

        private final TextView txtRequestId;

        private final View layoutActions;

        private final MaterialButton btnDelete;

        public TimeOffViewHolder(
                @NonNull View itemView
        ) {
            super(itemView);

            txtType =
                    itemView.findViewById(
                            R.id.txtBarberTimeOffItemType
                    );

            txtStatus =
                    itemView.findViewById(
                            R.id.txtBarberTimeOffItemStatus
                    );

            cardStatus =
                    itemView.findViewById(
                            R.id.cardBarberTimeOffItemStatus
                    );

            txtDateRange =
                    itemView.findViewById(
                            R.id.txtBarberTimeOffItemDateRange
                    );

            layoutTimeRange =
                    itemView.findViewById(
                            R.id.layoutBarberTimeOffItemTimeRange
                    );

            txtTimeRange =
                    itemView.findViewById(
                            R.id.txtBarberTimeOffItemTimeRange
                    );

            txtDuration =
                    itemView.findViewById(
                            R.id.txtBarberTimeOffItemDuration
                    );

            txtReason =
                    itemView.findViewById(
                            R.id.txtBarberTimeOffItemReason
                    );

            txtCreatedAt =
                    itemView.findViewById(
                            R.id.txtBarberTimeOffItemCreatedAt
                    );

            txtRequestId =
                    itemView.findViewById(
                            R.id.txtBarberTimeOffItemRequestId
                    );

            layoutActions =
                    itemView.findViewById(
                            R.id.layoutBarberTimeOffItemActions
                    );

            btnDelete =
                    itemView.findViewById(
                            R.id.btnBarberTimeOffItemCancel
                    );
        }

        private void bind(
                @NonNull TimeOffResponse timeOff,
                long currentTimestamp
        ) {
            Long startTimestamp =
                    timeOff.getStartTimestamp();

            Long endTimestamp =
                    timeOff.getEndTimestamp();

            if (startTimestamp == null
                    || endTimestamp == null
                    || startTimestamp >= endTimestamp) {

                txtType.setText(
                        "Thời gian nghỉ"
                );

                txtDateRange.setText("—");

                txtTimeRange.setText(
                        "Khoảng thời gian không hợp lệ."
                );

                txtDuration.setText("—");

            } else {

                boolean fullDay =
                        isFullDayRange(
                                startTimestamp,
                                endTimestamp
                        );

                txtType.setText(
                        fullDay
                                ? "Nghỉ cả ngày"
                                : "Nghỉ theo giờ"
                );

                bindDateRange(
                        startTimestamp,
                        endTimestamp
                );

                bindTimeRange(
                        startTimestamp,
                        endTimestamp
                );

                txtDuration.setText(
                        formatDuration(
                                timeOff.getDurationMillis()
                        )
                );
            }

            layoutTimeRange.setVisibility(
                    View.VISIBLE
            );

            bindStatus(
                    timeOff,
                    currentTimestamp
            );

            txtReason.setText(
                    timeOff.hasReason()
                            ? timeOff.getReason().trim()
                            : "Không có lý do."
            );

            txtCreatedAt.setText(
                    formatCreatedAt(
                            timeOff.getCreatedAt()
                    )
            );

            txtRequestId.setText(
                    displayValue(
                            timeOff.getId()
                    )
            );

            btnDelete.setText(
                    "Xóa thời gian nghỉ"
            );
        }

        private void bindStatus(
                @NonNull TimeOffResponse timeOff,
                long currentTimestamp
        ) {
            String statusText;

            int statusColorRes;

            switch (
                    resolveTimeStatus(
                            timeOff,
                            currentTimestamp
                    )
            ) {
                case 1:

                    statusText = "Sắp tới";

                    statusColorRes =
                            R.color.status_confirmed;

                    break;

                case 2:

                    statusText = "Đang nghỉ";

                    statusColorRes =
                            R.color.status_pending;

                    break;

                case 3:

                    statusText = "Đã qua";

                    statusColorRes =
                            R.color.text_secondary;

                    break;

                default:

                    statusText = "Không xác định";

                    statusColorRes =
                            R.color.text_secondary;

                    break;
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

            txtStatus.setText(statusText);

            txtStatus.setTextColor(statusColor);

            cardStatus.setCardBackgroundColor(
                    backgroundColor
            );
        }

        private void bindDateRange(
                long startTimestamp,
                long endTimestamp
        ) {
            String startDate =
                    formatTimestamp(
                            startTimestamp,
                            "dd/MM/yyyy"
                    );

            String lastIncludedDate =
                    formatTimestamp(
                            endTimestamp - 1L,
                            "dd/MM/yyyy"
                    );

            if (startDate.equals(
                    lastIncludedDate
            )) {

                txtDateRange.setText(
                        startDate
                );

            } else {

                txtDateRange.setText(
                        startDate
                                + " - "
                                + lastIncludedDate
                );
            }
        }

        private void bindTimeRange(
                long startTimestamp,
                long endTimestamp
        ) {
            String startText =
                    formatRangeTimestamp(
                            startTimestamp
                    );

            String endText =
                    formatRangeTimestamp(
                            endTimestamp
                    );

            txtTimeRange.setText(
                    "Bắt đầu: "
                            + startText
                            + "\n"
                            + "Kết thúc: "
                            + endText
            );
        }

        private void bindActions(
                boolean enabled
        ) {
            layoutActions.setVisibility(
                    View.VISIBLE
            );

            btnDelete.setEnabled(enabled);
        }
    }

    private static boolean isFullDayRange(
            long startTimestamp,
            long endTimestamp
    ) {
        if (startTimestamp >= endTimestamp) {
            return false;
        }

        return isStartOfDay(startTimestamp)
                && isStartOfDay(endTimestamp);
    }

    private static boolean isStartOfDay(
            long timestamp
    ) {
        Calendar calendar =
                Calendar.getInstance(
                        VIETNAM_TIME_ZONE,
                        VIETNAM_LOCALE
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
    private static String formatDuration(
            long durationMillis
    ) {
        if (durationMillis <= 0) {
            return "—";
        }

        if (durationMillis
                < MILLIS_PER_SECOND) {
            return "Dưới 1 giây";
        }

        long days =
                durationMillis
                        / MILLIS_PER_DAY;

        long hours =
                (durationMillis
                        % MILLIS_PER_DAY)
                        / MILLIS_PER_HOUR;

        long minutes =
                (durationMillis
                        % MILLIS_PER_HOUR)
                        / MILLIS_PER_MINUTE;

        long seconds =
                (durationMillis
                        % MILLIS_PER_MINUTE)
                        / MILLIS_PER_SECOND;

        StringBuilder result =
                new StringBuilder();

        appendDuration(
                result,
                days,
                "ngày"
        );

        appendDuration(
                result,
                hours,
                "giờ"
        );

        appendDuration(
                result,
                minutes,
                "phút"
        );

        appendDuration(
                result,
                seconds,
                "giây"
        );

        return result.length() == 0
                ? "—"
                : result.toString();
    }

    private static void appendDuration(
            @NonNull StringBuilder result,
            long value,
            @NonNull String unit
    ) {
        if (value <= 0) {
            return;
        }

        if (result.length() > 0) {
            result.append(" ");
        }

        result.append(value)
                .append(" ")
                .append(unit);
    }

    @NonNull
    private static String formatRangeTimestamp(
            long timestamp
    ) {
        Calendar calendar =
                Calendar.getInstance(
                        VIETNAM_TIME_ZONE,
                        VIETNAM_LOCALE
                );

        calendar.setTimeInMillis(timestamp);

        String pattern;

        if (calendar.get(
                Calendar.MILLISECOND
        ) != 0) {

            pattern =
                    "HH:mm:ss.SSS 'ngày' dd/MM/yyyy";

        } else if (calendar.get(
                Calendar.SECOND
        ) != 0) {

            pattern =
                    "HH:mm:ss 'ngày' dd/MM/yyyy";

        } else {

            pattern =
                    "HH:mm 'ngày' dd/MM/yyyy";
        }

        return formatTimestamp(
                timestamp,
                pattern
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
    private static String formatCreatedAt(
            @Nullable String createdAt
    ) {
        Long timestamp =
                parseIsoTimestamp(
                        createdAt
                );

        if (timestamp == null) {
            return "—";
        }

        return formatTimestamp(
                timestamp,
                "dd/MM/yyyy • HH:mm"
        );
    }

    @Nullable
    private static Long parseIsoTimestamp(
            @Nullable String value
    ) {
        if (value == null
                || value.trim().isEmpty()) {
            return null;
        }

        String normalized =
                value.trim();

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

            formatter.setTimeZone(
                    TimeZone.getTimeZone("UTC")
            );

            formatter.setLenient(false);

            ParsePosition position =
                    new ParsePosition(0);

            Date parsedDate =
                    formatter.parse(
                            normalized,
                            position
                    );

            if (parsedDate != null
                    && position.getErrorIndex() < 0
                    && position.getIndex()
                    == normalized.length()) {

                return parsedDate.getTime();
            }
        }

        return null;
    }

    private static boolean sameId(
            @Nullable String firstId,
            @Nullable String secondId
    ) {
        return firstId != null
                && secondId != null
                && firstId.equalsIgnoreCase(
                secondId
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