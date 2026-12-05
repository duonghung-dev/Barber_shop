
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
import com.example.barber_shop.data.remote.dto.response.BranchResponse;
import com.example.barber_shop.data.remote.dto.response.WeeklyScheduleResponse;
import com.example.barber_shop.data.remote.dto.response.WorkingDayResponse;
import com.example.barber_shop.data.remote.dto.response.WorkingShiftResponse;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

public class AdminScheduleAdapter
        extends RecyclerView.Adapter<AdminScheduleAdapter.ShiftViewHolder> {

    private static final Pattern TIME_PATTERN =
            Pattern.compile("^([01]\\d|2[0-3]):[0-5]\\d$");

    public interface OnScheduleActionListener {

        void onEditShift(
                @NonNull ScheduleItem item
        );

        void onRemoveShift(
                @NonNull ScheduleItem item
        );

        void onAddShift(
                @NonNull ScheduleItem item
        );
    }

    public static final class ScheduleItem {

        private final String barberId;
        private final int dayOfWeek;
        private final String startTime;
        private final String endTime;
        private final int shiftIndex;
        private final int shiftCount;
        private final int durationMinutes;
        private final boolean dayOff;
        private final String warning;

        private ScheduleItem(
                @NonNull String barberId,
                int dayOfWeek,
                @NonNull String startTime,
                @NonNull String endTime,
                int shiftIndex,
                int shiftCount,
                int durationMinutes,
                boolean dayOff,
                @NonNull String warning
        ) {
            this.barberId = barberId;
            this.dayOfWeek = dayOfWeek;
            this.startTime = startTime;
            this.endTime = endTime;
            this.shiftIndex = shiftIndex;
            this.shiftCount = shiftCount;
            this.durationMinutes = durationMinutes;
            this.dayOff = dayOff;
            this.warning = warning;
        }

        @NonNull
        public String getBarberId() {
            return barberId;
        }

        public int getDayOfWeek() {
            return dayOfWeek;
        }

        @NonNull
        public String getStartTime() {
            return startTime;
        }

        @NonNull
        public String getEndTime() {
            return endTime;
        }

        public int getShiftIndex() {
            return shiftIndex;
        }

        public int getShiftCount() {
            return shiftCount;
        }

        public int getDurationMinutes() {
            return durationMinutes;
        }

        public boolean isDayOff() {
            return dayOff;
        }

        @NonNull
        public String getWarning() {
            return warning;
        }

        public boolean hasWarning() {
            return !warning.isEmpty();
        }

        @NonNull
        public String getDayName() {
            return formatDayOfWeek(dayOfWeek);
        }

        @NonNull
        public String getKey() {

            if (dayOff) {

                return barberId
                        + "|"
                        + dayOfWeek
                        + "|DAY_OFF";
            }

            return barberId
                    + "|"
                    + dayOfWeek
                    + "|"
                    + startTime
                    + "|"
                    + endTime;
        }
    }

    private final List<ScheduleItem> items =
            new ArrayList<>();

    @Nullable
    private final OnScheduleActionListener actionListener;

    private boolean interactionEnabled = false;

    public AdminScheduleAdapter(
            @Nullable OnScheduleActionListener listener
    ) {
        this.actionListener = listener;
        setHasStableIds(false);
    }

    @NonNull
    @Override
    public ShiftViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        View itemView = LayoutInflater
                .from(parent.getContext())
                .inflate(
                        R.layout.item_admin_schedule_shift,
                        parent,
                        false
                );

        return new ShiftViewHolder(itemView);
    }

    @Override
    public void onBindViewHolder(
            @NonNull ShiftViewHolder holder,
            int position
    ) {
        ScheduleItem item = items.get(position);

        holder.txtDate.setText(
                item.getDayName()
        );

        holder.txtCode.setVisibility(View.GONE);

        holder.txtBarberName.setVisibility(View.GONE);

        holder.txtBranchName.setVisibility(View.GONE);

        holder.cardShift.setAlpha(1.0f);

        holder.cardShift.setClickable(false);

        holder.cardShift.setFocusable(false);

        holder.cardShift.setOnClickListener(null);

        if (item.isDayOff()) {

            bindDayOff(holder, item);

        } else {

            bindWorkingShift(holder, item);
        }

        bindWarning(holder, item);

        bindActions(holder, item);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    @Override
    public void onViewRecycled(
            @NonNull ShiftViewHolder holder
    ) {
        holder.btnEdit.setOnClickListener(null);

        holder.btnRemove.setOnClickListener(null);

        holder.btnAdd.setOnClickListener(null);

        holder.cardShift.setOnClickListener(null);

        super.onViewRecycled(holder);
    }

    public void updateSchedule(
            @Nullable WeeklyScheduleResponse schedule,
            @Nullable BranchResponse branch
    ) {
        List<ScheduleItem> updated =
                buildScheduleItems(
                        schedule,
                        branch
                );

        replaceItems(updated);
    }

    public void clearSchedule() {

        replaceItems(
                new ArrayList<>()
        );
    }

    public void clearShifts() {

        clearSchedule();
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

    public int getWorkingShiftCount() {

        int count = 0;

        for (ScheduleItem item : items) {

            if (!item.isDayOff()) {

                count++;
            }
        }

        return count;
    }

    public int getDayOffCount() {

        int count = 0;

        for (ScheduleItem item : items) {

            if (item.isDayOff()) {

                count++;
            }
        }

        return count;
    }

    public int getWarningCount() {

        int count = 0;

        for (ScheduleItem item : items) {

            if (item.hasWarning()) {

                count++;
            }
        }

        return count;
    }

    public boolean hasWarnings() {

        return getWarningCount() > 0;
    }

    @NonNull
    private List<ScheduleItem> buildScheduleItems(
            @Nullable WeeklyScheduleResponse schedule,
            @Nullable BranchResponse branch
    ) {
        List<ScheduleItem> result =
                new ArrayList<>();

        if (schedule == null
                || !schedule.isValid()) {

            return result;
        }

        if (!schedule.hasConfiguredSchedule()
                || !schedule.hasWorkingDays()) {

            return result;
        }

        String barberId =
                schedule.getBarberId();

        for (
                int day = WorkingDayResponse.MONDAY;
                day <= WorkingDayResponse.SUNDAY;
                day++
        ) {
            List<WorkingShiftResponse> shifts =
                    schedule.getShiftsForDay(day);

            if (shifts.isEmpty()) {

                result.add(
                        new ScheduleItem(
                                barberId,
                                day,
                                "",
                                "",
                                0,
                                0,
                                0,
                                true,
                                ""
                        )
                );

                continue;
            }

            int shiftCount =
                    shifts.size();

            for (int index = 0; index < shiftCount; index++) {

                WorkingShiftResponse shift =
                        shifts.get(index);

                String warning =
                        getBranchHoursWarning(
                                shift,
                                branch
                        );

                result.add(
                        new ScheduleItem(
                                barberId,
                                day,
                                shift.getStartTime(),
                                shift.getEndTime(),
                                index + 1,
                                shiftCount,
                                shift.getDurationMinutes(),
                                false,
                                warning
                        )
                );
            }
        }

        return result;
    }

    @NonNull
    private String getBranchHoursWarning(
            @NonNull WorkingShiftResponse shift,
            @Nullable BranchResponse branch
    ) {
        if (branch == null) {

            return "Chưa xác định được giờ hoạt động "
                    + "của chi nhánh.";
        }

        String openingTime =
                safeText(branch.getOpeningTime());

        String closingTime =
                safeText(branch.getClosingTime());

        int openingMinutes =
                parseTimeToMinutes(openingTime);

        int closingMinutes =
                parseTimeToMinutes(closingTime);

        if (openingMinutes < 0
                || closingMinutes < 0
                || closingMinutes <= openingMinutes) {

            return "Giờ hoạt động của chi nhánh "
                    + "chưa được cấu hình hợp lệ.";
        }

        if (shift.getStartMinutes() < openingMinutes
                || shift.getEndMinutes() > closingMinutes) {

            return "Ca làm nằm ngoài giờ hoạt động "
                    + "hiện tại của chi nhánh ("
                    + openingTime
                    + " – "
                    + closingTime
                    + ").";
        }

        return "";
    }

    private void replaceItems(
            @NonNull List<ScheduleItem> newItems
    ) {
        List<ScheduleItem> previous =
                new ArrayList<>(items);

        List<ScheduleItem> updated =
                new ArrayList<>(newItems);

        DiffUtil.DiffResult changes =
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
                                return previous
                                        .get(oldPosition)
                                        .getKey()
                                        .equals(
                                                updated
                                                        .get(newPosition)
                                                        .getKey()
                                        );
                            }

                            @Override
                            public boolean areContentsTheSame(
                                    int oldPosition,
                                    int newPosition
                            ) {
                                ScheduleItem oldItem =
                                        previous.get(oldPosition);

                                ScheduleItem newItem =
                                        updated.get(newPosition);

                                return Objects.equals(
                                        oldItem.getBarberId(),
                                        newItem.getBarberId()
                                )
                                        && oldItem.getDayOfWeek()
                                        == newItem.getDayOfWeek()
                                        && Objects.equals(
                                        oldItem.getStartTime(),
                                        newItem.getStartTime()
                                )
                                        && Objects.equals(
                                        oldItem.getEndTime(),
                                        newItem.getEndTime()
                                )
                                        && oldItem.getShiftIndex()
                                        == newItem.getShiftIndex()
                                        && oldItem.getShiftCount()
                                        == newItem.getShiftCount()
                                        && oldItem.getDurationMinutes()
                                        == newItem.getDurationMinutes()
                                        && oldItem.isDayOff()
                                        == newItem.isDayOff()
                                        && Objects.equals(
                                        oldItem.getWarning(),
                                        newItem.getWarning()
                                );
                            }
                        }
                );

        items.clear();

        items.addAll(updated);

        changes.dispatchUpdatesTo(this);
    }

    private void bindWorkingShift(
            @NonNull ShiftViewHolder holder,
            @NonNull ScheduleItem item
    ) {
        holder.layoutTimes.setVisibility(
                View.VISIBLE
        );

        holder.txtDayOff.setVisibility(
                View.GONE
        );

        holder.layoutActions.setVisibility(
                View.VISIBLE
        );

        holder.btnAdd.setVisibility(
                View.GONE
        );

        holder.txtStartTime.setText(
                item.getStartTime()
        );

        holder.txtEndTime.setText(
                item.getEndTime()
        );

        holder.txtDuration.setText(
                "Thời lượng: "
                        + formatDuration(
                        item.getDurationMinutes()
                )
        );

        bindStatus(
                holder,
                "Ca "
                        + item.getShiftIndex()
                        + "/"
                        + item.getShiftCount(),
                R.color.primary_dark
        );

        holder.btnEdit.setContentDescription(
                "Chỉnh sửa ca "
                        + item.getDayName()
                        + ", "
                        + item.getStartTime()
                        + " đến "
                        + item.getEndTime()
        );

        holder.btnRemove.setContentDescription(
                "Gỡ ca "
                        + item.getDayName()
                        + ", "
                        + item.getStartTime()
                        + " đến "
                        + item.getEndTime()
        );
    }

    private void bindDayOff(
            @NonNull ShiftViewHolder holder,
            @NonNull ScheduleItem item
    ) {
        holder.layoutTimes.setVisibility(
                View.GONE
        );

        holder.layoutActions.setVisibility(
                View.GONE
        );

        holder.txtDayOff.setVisibility(
                View.VISIBLE
        );

        holder.txtDayOff.setText(
                "Không có ca làm việc cố định."
        );

        holder.btnAdd.setVisibility(
                View.VISIBLE
        );

        holder.txtStartTime.setText("");

        holder.txtEndTime.setText("");

        holder.txtDuration.setText("");

        bindStatus(
                holder,
                "Ngày nghỉ",
                R.color.text_secondary
        );

        holder.btnAdd.setContentDescription(
                "Thêm ca làm vào "
                        + item.getDayName()
        );
    }

    private void bindStatus(
            @NonNull ShiftViewHolder holder,
            @NonNull String label,
            int colorResource
    ) {
        Context context =
                holder.itemView.getContext();

        int textColor =
                ContextCompat.getColor(
                        context,
                        colorResource
                );

        int surfaceColor =
                ContextCompat.getColor(
                        context,
                        R.color.surface
                );

        holder.txtStatus.setText(label);

        holder.txtStatus.setTextColor(textColor);

        holder.cardStatus.setCardBackgroundColor(
                ColorUtils.blendARGB(
                        surfaceColor,
                        textColor,
                        0.12f
                )
        );
    }

    private void bindWarning(
            @NonNull ShiftViewHolder holder,
            @NonNull ScheduleItem item
    ) {
        boolean showWarning =
                !item.isDayOff()
                        && item.hasWarning();

        holder.txtWarning.setText(
                showWarning
                        ? item.getWarning()
                        : ""
        );

        holder.cardWarning.setVisibility(
                showWarning
                        ? View.VISIBLE
                        : View.GONE
        );
    }

    private void bindActions(
            @NonNull ShiftViewHolder holder,
            @NonNull ScheduleItem item
    ) {
        boolean canInteract =
                interactionEnabled
                        && actionListener != null;

        holder.btnEdit.setEnabled(
                canInteract
                        && !item.isDayOff()
        );

        holder.btnRemove.setEnabled(
                canInteract
                        && !item.isDayOff()
        );

        holder.btnAdd.setEnabled(
                canInteract
                        && item.isDayOff()
        );

        holder.btnEdit.setOnClickListener(
                view -> {

                    ScheduleItem current =
                            getCurrentItem(holder);

                    if (current == null
                            || current.isDayOff()) {

                        return;
                    }

                    if (actionListener != null) {

                        actionListener.onEditShift(
                                current
                        );
                    }
                }
        );

        holder.btnRemove.setOnClickListener(
                view -> {

                    ScheduleItem current =
                            getCurrentItem(holder);

                    if (current == null
                            || current.isDayOff()) {

                        return;
                    }

                    if (actionListener != null) {

                        actionListener.onRemoveShift(
                                current
                        );
                    }
                }
        );

        holder.btnAdd.setOnClickListener(
                view -> {

                    ScheduleItem current =
                            getCurrentItem(holder);

                    if (current == null
                            || !current.isDayOff()) {

                        return;
                    }

                    if (actionListener != null) {

                        actionListener.onAddShift(
                                current
                        );
                    }
                }
        );
    }

    @Nullable
    private ScheduleItem getCurrentItem(
            @NonNull ShiftViewHolder holder
    ) {
        if (!interactionEnabled
                || actionListener == null) {

            return null;
        }

        int position =
                holder.getBindingAdapterPosition();

        if (position == RecyclerView.NO_POSITION
                || position < 0
                || position >= items.size()) {

            return null;
        }

        return items.get(position);
    }

    @NonNull
    public static String formatDayOfWeek(
            int dayOfWeek
    ) {
        switch (dayOfWeek) {

            case WorkingDayResponse.MONDAY:
                return "Thứ hai";

            case WorkingDayResponse.TUESDAY:
                return "Thứ ba";

            case WorkingDayResponse.WEDNESDAY:
                return "Thứ tư";

            case WorkingDayResponse.THURSDAY:
                return "Thứ năm";

            case WorkingDayResponse.FRIDAY:
                return "Thứ sáu";

            case WorkingDayResponse.SATURDAY:
                return "Thứ bảy";

            case WorkingDayResponse.SUNDAY:
                return "Chủ nhật";

            default:
                return "Chưa xác định";
        }
    }

    @NonNull
    public static String formatDuration(
            int durationMinutes
    ) {
        if (durationMinutes < 0) {

            return "Chưa xác định";
        }

        int hours =
                durationMinutes / 60;

        int minutes =
                durationMinutes % 60;

        if (hours == 0) {

            return minutes + " phút";
        }

        if (minutes == 0) {

            return hours + " giờ";
        }

        return hours
                + " giờ "
                + minutes
                + " phút";
    }

    public static int parseTimeToMinutes(
            @Nullable String time
    ) {
        String normalized =
                safeText(time);

        if (!TIME_PATTERN
                .matcher(normalized)
                .matches()) {

            return -1;
        }

        int hours = Integer.parseInt(
                normalized.substring(0, 2)
        );

        int minutes = Integer.parseInt(
                normalized.substring(3, 5)
        );

        return hours * 60 + minutes;
    }

    @NonNull
    private static String safeText(
            @Nullable String value
    ) {
        return value == null
                ? ""
                : value.trim();
    }

    static final class ShiftViewHolder
            extends RecyclerView.ViewHolder {

        private final MaterialCardView cardShift;
        private final MaterialCardView cardStatus;
        private final MaterialCardView cardWarning;

        private final TextView txtDate;
        private final TextView txtCode;
        private final TextView txtBarberName;
        private final TextView txtBranchName;
        private final TextView txtStartTime;
        private final TextView txtEndTime;
        private final TextView txtDuration;
        private final TextView txtStatus;
        private final TextView txtDayOff;
        private final TextView txtWarning;

        private final View layoutTimes;
        private final View layoutActions;

        private final MaterialButton btnEdit;
        private final MaterialButton btnRemove;
        private final MaterialButton btnAdd;

        private ShiftViewHolder(
                @NonNull View itemView
        ) {
            super(itemView);

            cardShift = itemView.findViewById(
                    R.id.cardAdminScheduleShiftItem
            );

            cardStatus = itemView.findViewById(
                    R.id.cardAdminScheduleShiftStatus
            );

            cardWarning = itemView.findViewById(
                    R.id.cardAdminScheduleShiftWarning
            );

            txtDate = itemView.findViewById(
                    R.id.txtAdminScheduleShiftDate
            );

            txtCode = itemView.findViewById(
                    R.id.txtAdminScheduleShiftCode
            );

            txtBarberName = itemView.findViewById(
                    R.id.txtAdminScheduleShiftBarberName
            );

            txtBranchName = itemView.findViewById(
                    R.id.txtAdminScheduleShiftBranchName
            );

            txtStartTime = itemView.findViewById(
                    R.id.txtAdminScheduleShiftStartTime
            );

            txtEndTime = itemView.findViewById(
                    R.id.txtAdminScheduleShiftEndTime
            );

            txtDuration = itemView.findViewById(
                    R.id.txtAdminScheduleShiftDuration
            );

            txtStatus = itemView.findViewById(
                    R.id.txtAdminScheduleShiftStatus
            );

            txtDayOff = itemView.findViewById(
                    R.id.txtAdminScheduleShiftDayOff
            );

            txtWarning = itemView.findViewById(
                    R.id.txtAdminScheduleShiftWarning
            );

            layoutTimes = itemView.findViewById(
                    R.id.layoutAdminScheduleShiftTimes
            );

            layoutActions = itemView.findViewById(
                    R.id.layoutAdminScheduleShiftActions
            );

            btnEdit = itemView.findViewById(
                    R.id.btnAdminScheduleShiftEdit
            );

            btnRemove = itemView.findViewById(
                    R.id.btnAdminScheduleShiftRemove
            );

            btnAdd = itemView.findViewById(
                    R.id.btnAdminScheduleShiftAdd
            );
        }
    }
}
