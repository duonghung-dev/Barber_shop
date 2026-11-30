
package com.example.barber_shop.ui.guest.barber;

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
import com.example.barber_shop.data.model.Barber;
import com.example.barber_shop.data.model.Branch;
import com.example.barber_shop.data.remote.dto.response.BarberResponse;
import com.example.barber_shop.data.remote.dto.response.BranchResponse;
import com.example.barber_shop.data.repository.BranchRepository;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

public class BarberAdapter
        extends ListAdapter<Barber, BarberAdapter.BarberViewHolder> {

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    public interface OnBarberClickListener {
        void onBarberClick(Barber barber);
    }

    private final OnBarberClickListener listener;

    private final Map<String, String> publicBranchNames =
            new HashMap<>();

    private static final DiffUtil.ItemCallback<Barber> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<Barber>() {

                @Override
                public boolean areItemsTheSame(
                        @NonNull Barber oldItem,
                        @NonNull Barber newItem
                ) {
                    return Objects.equals(
                            oldItem.getId(),
                            newItem.getId()
                    );
                }

                @Override
                public boolean areContentsTheSame(
                        @NonNull Barber oldItem,
                        @NonNull Barber newItem
                ) {
                    return Objects.equals(
                            oldItem.getName(),
                            newItem.getName()
                    )
                            && Objects.equals(
                            oldItem.getBranchId(),
                            newItem.getBranchId()
                    )
                            && Objects.equals(
                            oldItem.getSpecialty(),
                            newItem.getSpecialty()
                    )
                            && oldItem.getExperienceYears()
                            == newItem.getExperienceYears()
                            && Double.compare(
                            oldItem.getRating(),
                            newItem.getRating()
                    ) == 0
                            && oldItem.getImageResId()
                            == newItem.getImageResId()
                            && Objects.equals(
                            oldItem.getPhone(),
                            newItem.getPhone()
                    )
                            && Objects.equals(
                            oldItem.getStatus(),
                            newItem.getStatus()
                    );
                }
            };

    public BarberAdapter(
            OnBarberClickListener listener
    ) {
        super(DIFF_CALLBACK);
        this.listener = listener;
    }

    public void setPublicBranches(
            @Nullable List<BranchResponse> branches
    ) {
        publicBranchNames.clear();

        if (branches != null) {
            for (BranchResponse branch : branches) {
                if (branch == null
                        || !branch.isActive()
                        || isBlank(branch.getId())
                        || isBlank(branch.getName())) {
                    continue;
                }

                publicBranchNames.put(
                        normalizeId(branch.getId()),
                        branch.getName().trim()
                );
            }
        }

        if (getItemCount() > 0) {
            notifyItemRangeChanged(
                    0,
                    getItemCount()
            );
        }
    }

    public void submitPublicBarbers(
            @Nullable List<BarberResponse> barbers
    ) {
        List<Barber> mappedBarbers =
                new ArrayList<>();

        if (barbers == null) {
            submitList(mappedBarbers);
            return;
        }

        for (BarberResponse response : barbers) {
            if (response == null
                    || !response.isActive()
                    || isBlank(response.getId())
                    || isBlank(response.getName())
                    || isBlank(response.getBranchId())) {
                continue;
            }

            String bio = response.getBio() == null
                    ? ""
                    : response.getBio().trim();

            Barber barber = new Barber(
                    response.getId().trim(),
                    response.getName().trim(),
                    response.getBranchId().trim(),
                    bio,
                    response.getExperienceYears(),
                    Double.NaN,
                    R.drawable.ic_guest_nav_account,
                    "",
                    response.getStatus()
            );

            mappedBarbers.add(barber);
        }

        submitList(mappedBarbers);
    }

    @NonNull
    @Override
    public BarberViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        View view = LayoutInflater.from(
                parent.getContext()
        ).inflate(
                R.layout.item_guest_barber,
                parent,
                false
        );

        return new BarberViewHolder(view);
    }

    @Override
    public void onBindViewHolder(
            @NonNull BarberViewHolder holder,
            int position
    ) {
        Barber barber = getItem(position);

        holder.txtBarberName.setText(
                getDisplayText(
                        barber.getName(),
                        "Barber chưa có tên"
                )
        );

        String specialtyOrBio = barber.getSpecialty();

        if (isBlank(specialtyOrBio)) {
            holder.txtBarberSpecialty.setText("");
            holder.txtBarberSpecialty.setVisibility(
                    View.GONE
            );
        } else {
            holder.txtBarberSpecialty.setText(
                    specialtyOrBio.trim()
            );

            holder.txtBarberSpecialty.setVisibility(
                    View.VISIBLE
            );
        }

        String branchName;

        if (Double.isNaN(barber.getRating())) {
            branchName = publicBranchNames.get(
                    normalizeId(barber.getBranchId())
            );
        } else {
            Branch branch = BranchRepository.findById(
                    barber.getBranchId()
            );

            branchName = branch == null
                    ? null
                    : branch.getName();
        }

        holder.txtBarberBranch.setText(
                getDisplayText(
                        branchName,
                        "Chưa có thông tin chi nhánh"
                )
        );

        holder.txtBarberExperience.setText(
                String.format(
                        VIETNAM_LOCALE,
                        "%d năm kinh nghiệm",
                        barber.getExperienceYears()
                )
        );

        double rating = barber.getRating();

        if (Double.isNaN(rating)
                || Double.isInfinite(rating)
                || rating < 0
                || rating > 5) {
            holder.txtBarberRating.setVisibility(
                    View.GONE
            );

            holder.txtBarberRating.setText("");
        } else {
            holder.txtBarberRating.setVisibility(
                    View.VISIBLE
            );

            holder.txtBarberRating.setText(
                    String.format(
                            VIETNAM_LOCALE,
                            "★ %.1f",
                            rating
                    )
            );
        }

        int imageResId = barber.getImageResId();

        holder.imgBarber.setImageResource(
                imageResId > 0
                        ? imageResId
                        : R.drawable.ic_guest_nav_account
        );

        holder.itemView.setContentDescription(
                "Xem chi tiết Barber "
                        + getDisplayText(
                        barber.getName(),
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
                listener.onBarberClick(
                        getItem(adapterPosition)
                );
            }
        });
    }

    @NonNull
    private static String normalizeId(
            @Nullable String value
    ) {
        if (value == null) {
            return "";
        }

        return value.trim().toLowerCase(
                Locale.ROOT
        );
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

    static class BarberViewHolder
            extends RecyclerView.ViewHolder {

        final AppCompatImageView imgBarber;

        final TextView txtBarberName;
        final TextView txtBarberSpecialty;
        final TextView txtBarberBranch;
        final TextView txtBarberExperience;
        final TextView txtBarberRating;

        BarberViewHolder(
                @NonNull View itemView
        ) {
            super(itemView);

            imgBarber = itemView.findViewById(
                    R.id.imgBarber
            );

            txtBarberName = itemView.findViewById(
                    R.id.txtBarberName
            );

            txtBarberSpecialty = itemView.findViewById(
                    R.id.txtBarberSpecialty
            );

            txtBarberBranch = itemView.findViewById(
                    R.id.txtBarberBranch
            );

            txtBarberExperience = itemView.findViewById(
                    R.id.txtBarberExperience
            );

            txtBarberRating = itemView.findViewById(
                    R.id.txtBarberRating
            );
        }
    }
}
