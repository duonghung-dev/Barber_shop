
package com.example.barber_shop.ui.admin.schedule;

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
import com.example.barber_shop.data.model.Barber;
import com.example.barber_shop.data.model.Branch;
import com.example.barber_shop.data.model.WorkShift;
import com.google.android.material.card.MaterialCardView;

import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public class AdminScheduleAdapter
        extends RecyclerView.Adapter<AdminScheduleAdapter.ShiftViewHolder> {

    public interface OnShiftClickListener {
        void onShiftClick(@NonNull WorkShift shift);
    }

    private static final Locale VIETNAM_LOCALE = new Locale("vi", "VN");

    private final List<WorkShift> shifts = new ArrayList<>();
    private final Map<String, String> barberNames = new HashMap<>();
    private final Map<String, String> branchNames = new HashMap<>();

    @Nullable
    private final OnShiftClickListener onShiftClickListener;

    private boolean interactionEnabled = true;

    public AdminScheduleAdapter(@Nullable OnShiftClickListener listener) {
        this.onShiftClickListener = listener;
    }

    @NonNull
    @Override
    public ShiftViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        View itemView = LayoutInflater.from(parent.getContext()).inflate(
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
        WorkShift shift = shifts.get(position);

        holder.txtDate.setText(formatWorkDate(shift.getWorkDate()));
        holder.txtCode.setText("Mã ca: " + shift.getShiftId());
        holder.txtBarberName.setText(
                resolveName(barberNames, shift.getBarberId(), "Barber")
        );
        holder.txtBranchName.setText(
                "Chi nhánh: " + resolveName(
                        branchNames,
                        shift.getBranchId(),
                        "Chi nhánh"
                )
        );
        holder.txtStartTime.setText(shift.getStartTime());
        holder.txtEndTime.setText(shift.getEndTime());
        holder.txtDuration.setText(
                "Thời lượng: " + formatDuration(shift.getDurationMinutes())
        );

        bindStatus(holder, shift);

        holder.cardShift.setEnabled(interactionEnabled);
        holder.cardShift.setAlpha(shift.isCancelled() ? 0.85f : 1.0f);
        holder.cardShift.setContentDescription(
                shift.getStatusDisplayName()
                        + ", " + formatWorkDate(shift.getWorkDate())
                        + ", " + resolveName(
                        barberNames,
                        shift.getBarberId(),
                        "Barber"
                )
                        + ", " + shift.getStartTime()
                        + " đến " + shift.getEndTime()
        );

        holder.cardShift.setOnClickListener(view -> {
            if (!interactionEnabled || onShiftClickListener == null) {
                return;
            }

            int currentPosition = holder.getBindingAdapterPosition();
            if (currentPosition == RecyclerView.NO_POSITION) {
                return;
            }

            onShiftClickListener.onShiftClick(shifts.get(currentPosition));
        });
    }

    @Override
    public int getItemCount() {
        return shifts.size();
    }

    public void updateReferenceData(
            @NonNull List<Barber> barbers,
            @NonNull List<Branch> branches
    ) {
        barberNames.clear();
        branchNames.clear();

        for (Barber barber : barbers) {
            if (barber == null) {
                continue;
            }

            String key = normalizeKey(barber.getId());
            if (key != null) {
                barberNames.put(key, displayText(barber.getName(), barber.getId()));
            }
        }

        for (Branch branch : branches) {
            if (branch == null) {
                continue;
            }

            String key = normalizeKey(branch.getId());
            if (key != null) {
                branchNames.put(key, displayText(branch.getName(), branch.getId()));
            }
        }

        notifyDataSetChanged();
    }

    public void updateShifts(@NonNull List<WorkShift> newShifts) {
        List<WorkShift> previous = new ArrayList<>(shifts);
        List<WorkShift> updated = new ArrayList<>();
        Set<String> seenIds = new HashSet<>();

        for (WorkShift shift : newShifts) {
            if (shift == null) {
                continue;
            }

            String key = normalizeKey(shift.getShiftId());
            if (key != null && seenIds.add(key)) {
                updated.add(shift);
            }
        }

        Collections.sort(updated, (first, second) -> {
            int dateComparison = first.getWorkDate().compareTo(second.getWorkDate());
            if (dateComparison != 0) {
                return dateComparison;
            }

            int timeComparison = Integer.compare(
                    first.getStartMinutes(), second.getStartMinutes()
            );
            if (timeComparison != 0) {
                return timeComparison;
            }

            int barberComparison = first.getBarberId().compareToIgnoreCase(
                    second.getBarberId()
            );
            if (barberComparison != 0) {
                return barberComparison;
            }

            return first.getShiftId().compareToIgnoreCase(second.getShiftId());
        });

        DiffUtil.DiffResult changes = DiffUtil.calculateDiff(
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
                    public boolean areItemsTheSame(int oldPosition, int newPosition) {
                        return previous.get(oldPosition).getShiftId().equalsIgnoreCase(
                                updated.get(newPosition).getShiftId()
                        );
                    }

                    @Override
                    public boolean areContentsTheSame(int oldPosition, int newPosition) {
                        WorkShift oldShift = previous.get(oldPosition);
                        WorkShift newShift = updated.get(newPosition);

                        return Objects.equals(oldShift.getShiftId(), newShift.getShiftId())
                                && Objects.equals(oldShift.getBarberId(), newShift.getBarberId())
                                && Objects.equals(oldShift.getBranchId(), newShift.getBranchId())
                                && Objects.equals(oldShift.getWorkDate(), newShift.getWorkDate())
                                && Objects.equals(oldShift.getStartTime(), newShift.getStartTime())
                                && Objects.equals(oldShift.getEndTime(), newShift.getEndTime())
                                && Objects.equals(oldShift.getStatus(), newShift.getStatus());
                    }
                }
        );

        shifts.clear();
        shifts.addAll(updated);
        changes.dispatchUpdatesTo(this);
    }

    public void clearShifts() {
        updateShifts(new ArrayList<>());
    }

    public void setInteractionEnabled(boolean enabled) {
        if (interactionEnabled == enabled) {
            return;
        }

        interactionEnabled = enabled;
        notifyDataSetChanged();
    }

    private void bindStatus(
            @NonNull ShiftViewHolder holder,
            @NonNull WorkShift shift
    ) {
        int statusColor = ContextCompat.getColor(
                holder.itemView.getContext(),
                shift.isScheduled() ? R.color.status_confirmed : R.color.status_cancelled
        );
        int surfaceColor = ContextCompat.getColor(
                holder.itemView.getContext(),
                R.color.surface
        );

        holder.txtStatus.setText(shift.getStatusDisplayName());
        holder.txtStatus.setTextColor(statusColor);
        holder.cardStatus.setCardBackgroundColor(
                ColorUtils.blendARGB(surfaceColor, statusColor, 0.12f)
        );
    }

    @NonNull
    private static String formatWorkDate(@NonNull String date) {
        SimpleDateFormat source = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        SimpleDateFormat destination = new SimpleDateFormat(
                "EEEE, dd/MM/yyyy", VIETNAM_LOCALE
        );
        source.setLenient(false);

        ParsePosition position = new ParsePosition(0);
        java.util.Date parsedDate = source.parse(date, position);

        if (parsedDate == null || position.getIndex() != date.length()) {
            return date;
        }

        String formatted = destination.format(parsedDate);
        if (formatted.isEmpty()) {
            return date;
        }

        return formatted.substring(0, 1).toUpperCase(VIETNAM_LOCALE)
                + formatted.substring(1);
    }

    @NonNull
    private static String formatDuration(int durationMinutes) {
        if (durationMinutes <= 0) {
            return "Chưa xác định";
        }

        int hours = durationMinutes / 60;
        int minutes = durationMinutes % 60;

        if (hours == 0) {
            return minutes + " phút";
        }
        if (minutes == 0) {
            return hours + " giờ";
        }
        return hours + " giờ " + minutes + " phút";
    }

    @NonNull
    private static String resolveName(
            @NonNull Map<String, String> names,
            @NonNull String id,
            @NonNull String type
    ) {
        String key = normalizeKey(id);
        String name = key == null ? null : names.get(key);
        return name == null ? type + " (" + id + ")" : name;
    }

    @NonNull
    private static String displayText(
            @Nullable String value,
            @NonNull String fallback
    ) {
        return value == null || value.trim().isEmpty()
                ? fallback
                : value.trim();
    }

    @Nullable
    private static String normalizeKey(@Nullable String value) {
        return value == null || value.trim().isEmpty()
                ? null
                : value.trim().toLowerCase(Locale.ROOT);
    }

    static final class ShiftViewHolder extends RecyclerView.ViewHolder {

        private final MaterialCardView cardShift;
        private final MaterialCardView cardStatus;
        private final TextView txtDate;
        private final TextView txtCode;
        private final TextView txtBarberName;
        private final TextView txtBranchName;
        private final TextView txtStartTime;
        private final TextView txtEndTime;
        private final TextView txtDuration;
        private final TextView txtStatus;

        private ShiftViewHolder(@NonNull View itemView) {
            super(itemView);
            cardShift = itemView.findViewById(R.id.cardAdminScheduleShiftItem);
            cardStatus = itemView.findViewById(R.id.cardAdminScheduleShiftStatus);
            txtDate = itemView.findViewById(R.id.txtAdminScheduleShiftDate);
            txtCode = itemView.findViewById(R.id.txtAdminScheduleShiftCode);
            txtBarberName = itemView.findViewById(R.id.txtAdminScheduleShiftBarberName);
            txtBranchName = itemView.findViewById(R.id.txtAdminScheduleShiftBranchName);
            txtStartTime = itemView.findViewById(R.id.txtAdminScheduleShiftStartTime);
            txtEndTime = itemView.findViewById(R.id.txtAdminScheduleShiftEndTime);
            txtDuration = itemView.findViewById(R.id.txtAdminScheduleShiftDuration);
            txtStatus = itemView.findViewById(R.id.txtAdminScheduleShiftStatus);
        }
    }
}
