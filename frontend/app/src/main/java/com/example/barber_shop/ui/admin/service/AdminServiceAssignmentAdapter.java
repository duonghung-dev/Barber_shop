
package com.example.barber_shop.ui.admin.service;

import android.content.res.Resources;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import com.example.barber_shop.R;
import com.example.barber_shop.data.model.SalonService;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.checkbox.MaterialCheckBox;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public class AdminServiceAssignmentAdapter
        extends RecyclerView.Adapter<AdminServiceAssignmentAdapter.ServiceViewHolder> {

    public interface OnSelectionChangedListener {
        void onSelectionChanged(@NonNull List<String> selectedServiceIds);
    }

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private final List<SalonService> services = new ArrayList<>();

    private final Map<String, String> selectedServiceIds =
            new LinkedHashMap<>();

    @Nullable
    private final OnSelectionChangedListener selectionChangedListener;

    private boolean interactionEnabled = true;

    public AdminServiceAssignmentAdapter(
            @Nullable OnSelectionChangedListener listener
    ) {
        this.selectionChangedListener = listener;
        setHasStableIds(false);
    }

    @NonNull
    @Override
    public ServiceViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        View itemView = LayoutInflater.from(parent.getContext())
                .inflate(
                        R.layout.item_admin_service_assignment,
                        parent,
                        false
                );

        return new ServiceViewHolder(itemView);
    }

    @Override
    public void onBindViewHolder(
            @NonNull ServiceViewHolder holder,
            int position
    ) {
        SalonService service = services.get(position);

        bindServiceDetails(holder, service);
        bindServiceStatus(holder, service);
        bindSelectionState(holder, service);

        holder.checkService.setOnCheckedChangeListener(
                (buttonView, isChecked) -> {
                    if (!interactionEnabled) {
                        return;
                    }

                    int currentPosition = holder.getBindingAdapterPosition();

                    if (currentPosition == RecyclerView.NO_POSITION) {
                        return;
                    }

                    SalonService currentService = services.get(currentPosition);
                    String id = normalizeId(currentService.getId());

                    if (id == null) {
                        return;
                    }

                    updateSelection(id, isChecked);
                    applySelectionAppearance(holder, currentService);
                }
        );

        holder.cardService.setOnClickListener(view -> {
            if (!interactionEnabled || !holder.checkService.isEnabled()) {
                return;
            }

            if (holder.getBindingAdapterPosition() == RecyclerView.NO_POSITION) {
                return;
            }

            holder.checkService.toggle();
        });
    }

    @Override
    public int getItemCount() {
        return services.size();
    }

    public void updateServices(@NonNull List<SalonService> newServices) {
        List<SalonService> oldServices = new ArrayList<>(services);
        List<SalonService> updatedServices = new ArrayList<>();
        Set<String> seenIds = new HashSet<>();

        for (SalonService service : newServices) {
            if (service == null) {
                continue;
            }

            String serviceId = normalizeId(service.getId());

            if (serviceId == null || !seenIds.add(serviceId.toLowerCase(Locale.ROOT))) {
                continue;
            }

            updatedServices.add(service);
        }

        DiffUtil.DiffResult result = DiffUtil.calculateDiff(
                new DiffUtil.Callback() {
                    @Override
                    public int getOldListSize() {
                        return oldServices.size();
                    }

                    @Override
                    public int getNewListSize() {
                        return updatedServices.size();
                    }

                    @Override
                    public boolean areItemsTheSame(
                            int oldItemPosition,
                            int newItemPosition
                    ) {
                        return oldServices.get(oldItemPosition).getId()
                                .equalsIgnoreCase(
                                        updatedServices.get(newItemPosition).getId()
                                );
                    }

                    @Override
                    public boolean areContentsTheSame(
                            int oldItemPosition,
                            int newItemPosition
                    ) {
                        SalonService oldService = oldServices.get(oldItemPosition);
                        SalonService newService = updatedServices.get(newItemPosition);

                        return Objects.equals(oldService.getId(), newService.getId())
                                && Objects.equals(oldService.getName(), newService.getName())
                                && Objects.equals(oldService.getCategory(), newService.getCategory())
                                && Objects.equals(oldService.getDescription(), newService.getDescription())
                                && Objects.equals(oldService.getStatus(), newService.getStatus())
                                && oldService.getPriceVnd() == newService.getPriceVnd()
                                && oldService.getDurationMinutes() == newService.getDurationMinutes()
                                && oldService.getImageResId() == newService.getImageResId();
                    }
                }
        );

        services.clear();
        services.addAll(updatedServices);
        result.dispatchUpdatesTo(this);
    }

    public void clearServices() {
        updateServices(new ArrayList<>());
    }

    public void setSelectedServiceIds(@NonNull List<String> serviceIds) {
        Map<String, String> updatedSelection = new LinkedHashMap<>();

        for (String rawId : serviceIds) {
            String id = normalizeId(rawId);

            if (id != null) {
                updatedSelection.putIfAbsent(
                        id.toLowerCase(Locale.ROOT),
                        id
                );
            }
        }

        if (selectedServiceIds.equals(updatedSelection)) {
            return;
        }

        selectedServiceIds.clear();
        selectedServiceIds.putAll(updatedSelection);
        notifyDataSetChanged();
    }

    public void clearSelection() {
        setSelectedServiceIds(new ArrayList<>());
    }

    @NonNull
    public List<String> getSelectedServiceIds() {
        return new ArrayList<>(selectedServiceIds.values());
    }

    public int getSelectedCount() {
        return selectedServiceIds.size();
    }

    public boolean isServiceSelected(@Nullable String serviceId) {
        String id = normalizeId(serviceId);

        return id != null
                && selectedServiceIds.containsKey(id.toLowerCase(Locale.ROOT));
    }

    public void setInteractionEnabled(boolean enabled) {
        if (interactionEnabled == enabled) {
            return;
        }

        interactionEnabled = enabled;
        notifyDataSetChanged();
    }

    private void bindServiceDetails(
            @NonNull ServiceViewHolder holder,
            @NonNull SalonService service
    ) {
        holder.txtName.setText(displayText(service.getName(), "Chưa có tên dịch vụ"));
        holder.txtCode.setText("Mã: " + displayText(service.getId(), "—"));
        holder.txtCategory.setText(
                "Danh mục: " + displayText(service.getCategory(), "Chưa cập nhật")
        );

        int duration = service.getDurationMinutes();
        holder.txtDuration.setText(
                duration > 0
                        ? String.format(VIETNAM_LOCALE, "%d phút", duration)
                        : "Chưa cập nhật"
        );

        long price = service.getPriceVnd();
        holder.txtPrice.setText(
                price >= 0
                        ? NumberFormat.getNumberInstance(VIETNAM_LOCALE).format(price) + " đ"
                        : "Chưa cập nhật"
        );

        int imageResource = service.getImageResId();

        if (imageResource <= 0) {
            imageResource = R.drawable.ic_splash_scissors;
        }

        try {
            holder.imgService.setImageResource(imageResource);
        } catch (Resources.NotFoundException exception) {
            holder.imgService.setImageResource(R.drawable.ic_splash_scissors);
        }

        holder.imgService.setContentDescription(
                "Hình ảnh dịch vụ " + displayText(service.getName(), "")
        );
    }

    private void bindServiceStatus(
            @NonNull ServiceViewHolder holder,
            @NonNull SalonService service
    ) {
        int statusColor;
        String statusText;

        if (service.isActive()) {
            statusColor = ContextCompat.getColor(
                    holder.itemView.getContext(),
                    R.color.status_completed
            );
            statusText = "Đang hoạt động";
        } else if (service.isInactive()) {
            statusColor = ContextCompat.getColor(
                    holder.itemView.getContext(),
                    R.color.status_cancelled
            );
            statusText = "Ngừng hoạt động";
        } else {
            statusColor = ContextCompat.getColor(
                    holder.itemView.getContext(),
                    R.color.primary_dark
            );
            statusText = "Chưa xác định";
        }

        int surfaceColor = ContextCompat.getColor(
                holder.itemView.getContext(),
                R.color.surface
        );

        holder.txtStatus.setText(statusText);
        holder.txtStatus.setTextColor(statusColor);
        holder.cardStatus.setCardBackgroundColor(
                ColorUtils.blendARGB(surfaceColor, statusColor, 0.12f)
        );
    }

    private void bindSelectionState(
            @NonNull ServiceViewHolder holder,
            @NonNull SalonService service
    ) {
        holder.checkService.setOnCheckedChangeListener(null);
        holder.checkService.setChecked(isServiceSelected(service.getId()));

        boolean canSelect = interactionEnabled && normalizeId(service.getId()) != null;

        holder.checkService.setEnabled(canSelect);
        holder.cardService.setEnabled(canSelect);
        applySelectionAppearance(holder, service);
    }

    private void applySelectionAppearance(
            @NonNull ServiceViewHolder holder,
            @NonNull SalonService service
    ) {
        boolean selected = isServiceSelected(service.getId());

        holder.cardService.setStrokeColor(
                ContextCompat.getColor(
                        holder.itemView.getContext(),
                        selected ? R.color.primary : R.color.border_default
                )
        );

        int strokeWidthDp = selected ? 2 : 1;
        int strokeWidthPx = Math.round(
                TypedValue.applyDimension(
                        TypedValue.COMPLEX_UNIT_DIP,
                        strokeWidthDp,
                        holder.itemView.getResources().getDisplayMetrics()
                )
        );

        holder.cardService.setStrokeWidth(strokeWidthPx);
        holder.checkService.setContentDescription(
                (selected ? "Bỏ chọn dịch vụ " : "Chọn dịch vụ ")
                        + displayText(service.getName(), "")
        );
    }

    private void updateSelection(
            @NonNull String serviceId,
            boolean selected
    ) {
        String key = serviceId.toLowerCase(Locale.ROOT);
        boolean changed;

        if (selected) {
            changed = !selectedServiceIds.containsKey(key);
            selectedServiceIds.put(key, serviceId);
        } else {
            changed = selectedServiceIds.remove(key) != null;
        }

        if (changed && selectionChangedListener != null) {
            selectionChangedListener.onSelectionChanged(getSelectedServiceIds());
        }
    }

    @Nullable
    private static String normalizeId(@Nullable String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }

        return value.trim();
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

    static final class ServiceViewHolder extends RecyclerView.ViewHolder {

        private final MaterialCardView cardService;
        private final ImageView imgService;
        private final TextView txtName;
        private final TextView txtCode;
        private final TextView txtCategory;
        private final TextView txtDuration;
        private final TextView txtPrice;
        private final TextView txtStatus;
        private final MaterialCardView cardStatus;
        private final MaterialCheckBox checkService;

        private ServiceViewHolder(@NonNull View itemView) {
            super(itemView);

            cardService = itemView.findViewById(R.id.cardAdminAssignmentServiceItem);
            imgService = itemView.findViewById(R.id.imgAdminAssignmentService);
            txtName = itemView.findViewById(R.id.txtAdminAssignmentServiceName);
            txtCode = itemView.findViewById(R.id.txtAdminAssignmentServiceCode);
            txtCategory = itemView.findViewById(R.id.txtAdminAssignmentServiceCategory);
            txtDuration = itemView.findViewById(R.id.txtAdminAssignmentServiceDuration);
            txtPrice = itemView.findViewById(R.id.txtAdminAssignmentServicePrice);
            txtStatus = itemView.findViewById(R.id.txtAdminAssignmentServiceStatus);
            cardStatus = itemView.findViewById(R.id.cardAdminAssignmentServiceStatus);
            checkService = itemView.findViewById(R.id.checkAdminAssignmentService);
        }
    }
}
