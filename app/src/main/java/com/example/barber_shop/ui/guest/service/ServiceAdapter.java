
package com.example.barber_shop.ui.guest.service;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatImageView;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.barber_shop.R;
import com.example.barber_shop.data.model.SalonService;
import com.example.barber_shop.data.remote.dto.response.ServiceResponse;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public class ServiceAdapter
        extends ListAdapter<SalonService, ServiceAdapter.ServiceViewHolder> {

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    public interface OnServiceClickListener {
        void onServiceClick(SalonService service);
    }

    private final OnServiceClickListener listener;

    private static final DiffUtil.ItemCallback<SalonService> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<SalonService>() {

                @Override
                public boolean areItemsTheSame(
                        @NonNull SalonService oldItem,
                        @NonNull SalonService newItem
                ) {
                    return Objects.equals(
                            oldItem.getId(),
                            newItem.getId()
                    );
                }

                @Override
                public boolean areContentsTheSame(
                        @NonNull SalonService oldItem,
                        @NonNull SalonService newItem
                ) {
                    return Objects.equals(
                            oldItem.getId(),
                            newItem.getId()
                    )
                            && Objects.equals(
                            oldItem.getName(),
                            newItem.getName()
                    )
                            && Objects.equals(
                            oldItem.getCategory(),
                            newItem.getCategory()
                    )
                            && Objects.equals(
                            oldItem.getDescription(),
                            newItem.getDescription()
                    )
                            && oldItem.getDurationMinutes()
                            == newItem.getDurationMinutes()
                            && oldItem.getPriceVnd()
                            == newItem.getPriceVnd()
                            && oldItem.getImageResId()
                            == newItem.getImageResId()
                            && Objects.equals(
                            oldItem.getStatus(),
                            newItem.getStatus()
                    );
                }
            };

    public ServiceAdapter(
            OnServiceClickListener listener
    ) {
        super(DIFF_CALLBACK);
        this.listener = listener;
    }

    public void submitPublicServices(
            @Nullable List<ServiceResponse> services
    ) {
        List<SalonService> mappedServices =
                new ArrayList<>();

        if (services == null) {
            submitList(mappedServices);
            return;
        }

        for (ServiceResponse response : services) {
            if (response == null
                    || !response.isActive()
                    || isBlank(response.getId())
                    || isBlank(response.getName())) {
                continue;
            }

            SalonService service = new SalonService(
                    response.getId(),
                    response.getName(),
                    "",
                    response.getDescription() == null
                            ? ""
                            : response.getDescription(),
                    response.getDurationMinutes(),
                    response.getPrice(),
                    R.drawable.ic_splash_scissors,
                    response.getStatus()
            );

            mappedServices.add(service);
        }

        submitList(mappedServices);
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
                R.layout.item_guest_service,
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
        SalonService service = getItem(position);

        holder.txtServiceName.setText(
                getDisplayText(
                        service.getName(),
                        "Dịch vụ chưa có tên"
                )
        );

        String category = service.getCategory();

        if (isBlank(category)) {
            holder.txtServiceCategory.setVisibility(
                    View.GONE
            );
        } else {
            holder.txtServiceCategory.setVisibility(
                    View.VISIBLE
            );

            holder.txtServiceCategory.setText(
                    category.trim()
            );
        }

        holder.txtServiceDescription.setText(
                getDisplayText(
                        service.getDescription(),
                        "Chưa có mô tả dịch vụ."
                )
        );

        holder.txtServiceDuration.setText(
                String.format(
                        VIETNAM_LOCALE,
                        "%d phút",
                        service.getDurationMinutes()
                )
        );

        NumberFormat formatter =
                NumberFormat.getNumberInstance(
                        VIETNAM_LOCALE
                );

        String priceText = formatter.format(
                service.getPriceVnd()
        ) + " đ";

        holder.txtServicePrice.setText(
                priceText
        );

        int imageResId = service.getImageResId();

        if (imageResId > 0) {
            holder.imgService.setImageResource(
                    imageResId
            );
        } else {
            holder.imgService.setImageResource(
                    R.drawable.ic_splash_scissors
            );
        }

        holder.itemView.setContentDescription(
                "Xem chi tiết dịch vụ "
                        + getDisplayText(
                        service.getName(),
                        ""
                )
        );

        holder.itemView.setOnClickListener(v -> {
            int adapterPosition =
                    holder.getBindingAdapterPosition();

            if (adapterPosition == RecyclerView.NO_POSITION
                    || adapterPosition >= getItemCount()) {
                return;
            }

            if (listener != null) {
                listener.onServiceClick(
                        getItem(adapterPosition)
                );
            }
        });
    }

    @Override
    public int getItemCount() {
        return super.getItemCount();
    }

    @NonNull
    private static String getDisplayText(
            @Nullable String value,
            @NonNull String fallback
    ) {
        return isBlank(value)
                ? fallback
                : value.trim();
    }

    private static boolean isBlank(
            @Nullable String value
    ) {
        return value == null
                || value.trim().isEmpty();
    }

    static class ServiceViewHolder
            extends RecyclerView.ViewHolder {

        final AppCompatImageView imgService;

        final TextView txtServiceName;
        final TextView txtServiceCategory;
        final TextView txtServiceDescription;
        final TextView txtServiceDuration;
        final TextView txtServicePrice;

        ServiceViewHolder(
                @NonNull View itemView
        ) {
            super(itemView);

            imgService = itemView.findViewById(
                    R.id.imgService
            );

            txtServiceName = itemView.findViewById(
                    R.id.txtServiceName
            );

            txtServiceCategory = itemView.findViewById(
                    R.id.txtServiceCategory
            );

            txtServiceDescription = itemView.findViewById(
                    R.id.txtServiceDescription
            );

            txtServiceDuration = itemView.findViewById(
                    R.id.txtServiceDuration
            );

            txtServicePrice = itemView.findViewById(
                    R.id.txtServicePrice
            );
        }
    }
}
