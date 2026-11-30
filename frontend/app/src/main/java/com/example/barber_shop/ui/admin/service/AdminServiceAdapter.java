
package com.example.barber_shop.ui.admin.service;

import android.content.Context;
import android.content.res.Resources;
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

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public class AdminServiceAdapter
        extends RecyclerView.Adapter<AdminServiceAdapter.ServiceViewHolder> {

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    public interface OnServiceClickListener {
        void onServiceClick(@NonNull SalonService service);
    }

    private final List<SalonService> serviceList =
            new ArrayList<>();

    private final OnServiceClickListener clickListener;

    public AdminServiceAdapter(
            @NonNull OnServiceClickListener clickListener
    ) {
        this.clickListener = clickListener;
    }

    @NonNull
    @Override
    public ServiceViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        View view = LayoutInflater.from(
                parent.getContext()
        ).inflate(
                R.layout.item_admin_service,
                parent,
                false
        );

        return new ServiceViewHolder(view);
    }

    @Override
    public void onBindViewHolder(
            @NonNull ServiceViewHolder holder,
            int position
    ) {
        SalonService service = serviceList.get(position);

        holder.bind(service);

        View.OnClickListener itemClickListener = v -> {
            int adapterPosition =
                    holder.getBindingAdapterPosition();

            if (adapterPosition == RecyclerView.NO_POSITION
                    || adapterPosition < 0
                    || adapterPosition >= serviceList.size()) {
                return;
            }

            SalonService selectedService =
                    serviceList.get(adapterPosition);

            clickListener.onServiceClick(selectedService);
        };

        holder.itemView.setOnClickListener(
                itemClickListener
        );

        holder.txtAdminServiceViewDetail.setOnClickListener(
                itemClickListener
        );
    }

    @Override
    public int getItemCount() {
        return serviceList.size();
    }

    public void updateServices(
            @NonNull List<SalonService> newServices
    ) {
        List<SalonService> oldServices =
                new ArrayList<>(serviceList);

        List<SalonService> updatedServices =
                new ArrayList<>();

        for (SalonService service : newServices) {
            if (service != null) {
                updatedServices.add(service);
            }
        }

        DiffUtil.DiffResult diffResult =
                DiffUtil.calculateDiff(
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
                                SalonService oldService =
                                        oldServices.get(
                                                oldItemPosition
                                        );

                                SalonService newService =
                                        updatedServices.get(
                                                newItemPosition
                                        );

                                String oldId =
                                        oldService.getId();

                                String newId =
                                        newService.getId();

                                if (oldId == null
                                        || newId == null) {
                                    return Objects.equals(
                                            oldId,
                                            newId
                                    );
                                }

                                return oldId.equalsIgnoreCase(
                                        newId
                                );
                            }

                            @Override
                            public boolean areContentsTheSame(
                                    int oldItemPosition,
                                    int newItemPosition
                            ) {
                                SalonService oldService =
                                        oldServices.get(
                                                oldItemPosition
                                        );

                                SalonService newService =
                                        updatedServices.get(
                                                newItemPosition
                                        );

                                return Objects.equals(
                                        oldService.getId(),
                                        newService.getId()
                                )
                                        && Objects.equals(
                                        oldService.getName(),
                                        newService.getName()
                                )
                                        && Objects.equals(
                                        oldService.getCategory(),
                                        newService.getCategory()
                                )
                                        && Objects.equals(
                                        oldService.getDescription(),
                                        newService.getDescription()
                                )
                                        && oldService.getDurationMinutes()
                                        == newService.getDurationMinutes()
                                        && oldService.getPriceVnd()
                                        == newService.getPriceVnd()
                                        && oldService.getImageResId()
                                        == newService.getImageResId()
                                        && Objects.equals(
                                        oldService.getStatus(),
                                        newService.getStatus()
                                );
                            }
                        }
                );

        serviceList.clear();
        serviceList.addAll(updatedServices);

        diffResult.dispatchUpdatesTo(this);
    }

    public void clearServices() {
        updateServices(
                new ArrayList<>()
        );
    }

    @NonNull
    private static String getDisplayText(
            @Nullable String value,
            @NonNull String fallback
    ) {
        if (value == null
                || value.trim().isEmpty()) {
            return fallback;
        }

        return value.trim();
    }

    public static class ServiceViewHolder
            extends RecyclerView.ViewHolder {

        private final MaterialCardView cardAdminServiceStatus;

        private final ImageView imgAdminService;

        private final TextView txtAdminServiceName;
        private final TextView txtAdminServiceCode;
        private final TextView txtAdminServiceStatus;
        private final TextView txtAdminServiceCategory;
        private final TextView txtAdminServiceDuration;
        private final TextView txtAdminServicePrice;

        private final TextView txtAdminServiceViewDetail;

        public ServiceViewHolder(
                @NonNull View itemView
        ) {
            super(itemView);

            cardAdminServiceStatus =
                    itemView.findViewById(
                            R.id.cardAdminServiceStatus
                    );

            imgAdminService =
                    itemView.findViewById(
                            R.id.imgAdminService
                    );

            txtAdminServiceName =
                    itemView.findViewById(
                            R.id.txtAdminServiceName
                    );

            txtAdminServiceCode =
                    itemView.findViewById(
                            R.id.txtAdminServiceCode
                    );

            txtAdminServiceStatus =
                    itemView.findViewById(
                            R.id.txtAdminServiceStatus
                    );

            txtAdminServiceCategory =
                    itemView.findViewById(
                            R.id.txtAdminServiceCategory
                    );

            txtAdminServiceDuration =
                    itemView.findViewById(
                            R.id.txtAdminServiceDuration
                    );

            txtAdminServicePrice =
                    itemView.findViewById(
                            R.id.txtAdminServicePrice
                    );

            txtAdminServiceViewDetail =
                    itemView.findViewById(
                            R.id.txtAdminServiceViewDetail
                    );
        }

        private void bind(
                @NonNull SalonService service
        ) {
            bindNameAndCode(service);
            bindCategory(service);
            bindDuration(service);
            bindPrice(service);
            bindImage(service);
            bindStatus(service);
        }

        private void bindNameAndCode(
                @NonNull SalonService service
        ) {
            txtAdminServiceName.setText(
                    getDisplayText(
                            service.getName(),
                            "Chưa có tên dịch vụ"
                    )
            );

            txtAdminServiceCode.setText(
                    "Mã dịch vụ: "
                            + getDisplayText(
                            service.getId(),
                            "—"
                    )
            );
        }

        private void bindCategory(
                @NonNull SalonService service
        ) {
            txtAdminServiceCategory.setText(
                    getDisplayText(
                            service.getCategory(),
                            "Chưa cập nhật"
                    )
            );
        }

        private void bindDuration(
                @NonNull SalonService service
        ) {
            int durationMinutes =
                    service.getDurationMinutes();

            if (durationMinutes <= 0) {
                txtAdminServiceDuration.setText(
                        "Chưa cập nhật"
                );

                return;
            }

            txtAdminServiceDuration.setText(
                    String.format(
                            VIETNAM_LOCALE,
                            "%d phút",
                            durationMinutes
                    )
            );
        }

        private void bindPrice(
                @NonNull SalonService service
        ) {
            long priceVnd =
                    service.getPriceVnd();

            if (priceVnd < 0) {
                txtAdminServicePrice.setText(
                        "Chưa cập nhật"
                );

                return;
            }

            NumberFormat numberFormat =
                    NumberFormat.getNumberInstance(
                            VIETNAM_LOCALE
                    );

            txtAdminServicePrice.setText(
                    numberFormat.format(priceVnd) + " đ"
            );
        }

        private void bindImage(
                @NonNull SalonService service
        ) {
            int imageResId =
                    service.getImageResId();

            if (imageResId <= 0) {
                imageResId =
                        R.drawable.ic_splash_scissors;
            }

            try {
                imgAdminService.setImageResource(
                        imageResId
                );

            } catch (Resources.NotFoundException exception) {
                imgAdminService.setImageResource(
                        R.drawable.ic_splash_scissors
                );
            }

            imgAdminService.setContentDescription(
                    "Hình ảnh dịch vụ "
                            + getDisplayText(
                            service.getName(),
                            ""
                    )
            );
        }

        private void bindStatus(
                @NonNull SalonService service
        ) {
            Context context =
                    itemView.getContext();

            int surfaceColor =
                    ContextCompat.getColor(
                            context,
                            R.color.surface
                    );

            if (service.isActive()) {
                int statusColor =
                        ContextCompat.getColor(
                                context,
                                R.color.status_completed
                        );

                txtAdminServiceStatus.setText(
                        "Đang hoạt động"
                );

                txtAdminServiceStatus.setTextColor(
                        statusColor
                );

                cardAdminServiceStatus.setCardBackgroundColor(
                        ColorUtils.blendARGB(
                                surfaceColor,
                                statusColor,
                                0.12f
                        )
                );

                return;
            }

            if (service.isInactive()) {
                int statusColor =
                        ContextCompat.getColor(
                                context,
                                R.color.status_cancelled
                        );

                txtAdminServiceStatus.setText(
                        "Ngừng hoạt động"
                );

                txtAdminServiceStatus.setTextColor(
                        statusColor
                );

                cardAdminServiceStatus.setCardBackgroundColor(
                        ColorUtils.blendARGB(
                                surfaceColor,
                                statusColor,
                                0.12f
                        )
                );

                return;
            }

            txtAdminServiceStatus.setText(
                    "Chưa xác định"
            );

            txtAdminServiceStatus.setTextColor(
                    ContextCompat.getColor(
                            context,
                            R.color.primary_dark
                    )
            );

            cardAdminServiceStatus.setCardBackgroundColor(
                    ContextCompat.getColor(
                            context,
                            R.color.primary_light
                    )
            );
        }
    }
}
