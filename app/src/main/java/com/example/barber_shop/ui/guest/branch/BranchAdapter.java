
package com.example.barber_shop.ui.guest.branch;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.barber_shop.R;
import com.example.barber_shop.data.model.Branch;
import com.example.barber_shop.data.remote.dto.response.BranchResponse;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public class BranchAdapter
        extends ListAdapter<Branch, BranchAdapter.BranchViewHolder> {

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    public interface OnBranchClickListener {
        void onBranchClick(Branch branch);
    }

    private final OnBranchClickListener listener;

    private static final DiffUtil.ItemCallback<Branch> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<Branch>() {

                @Override
                public boolean areItemsTheSame(
                        @NonNull Branch oldItem,
                        @NonNull Branch newItem
                ) {
                    return Objects.equals(
                            oldItem.getId(),
                            newItem.getId()
                    );
                }

                @Override
                public boolean areContentsTheSame(
                        @NonNull Branch oldItem,
                        @NonNull Branch newItem
                ) {
                    return Objects.equals(
                            oldItem.getName(),
                            newItem.getName()
                    )
                            && Objects.equals(
                            oldItem.getAddress(),
                            newItem.getAddress()
                    )
                            && Objects.equals(
                            oldItem.getWorkingHours(),
                            newItem.getWorkingHours()
                    )
                            && Double.compare(
                            oldItem.getRating(),
                            newItem.getRating()
                    ) == 0
                            && oldItem.getImageResId()
                            == newItem.getImageResId()
                            && Objects.equals(
                            oldItem.getStatus(),
                            newItem.getStatus()
                    );
                }
            };

    public BranchAdapter(
            OnBranchClickListener listener
    ) {
        super(DIFF_CALLBACK);
        this.listener = listener;
    }

    public void submitPublicBranches(
            @Nullable List<BranchResponse> branches
    ) {
        List<Branch> mappedBranches =
                new ArrayList<>();

        if (branches == null) {
            submitList(mappedBranches);
            return;
        }

        for (BranchResponse response : branches) {
            if (response == null
                    || !response.isActive()
                    || isBlank(response.getId())
                    || isBlank(response.getName())) {
                continue;
            }

            String address = response.getAddress() == null
                    ? ""
                    : response.getAddress().trim();

            String workingHours = formatWorkingHours(
                    response.getOpeningTime(),
                    response.getClosingTime()
            );

            Branch branch = new Branch(
                    response.getId().trim(),
                    response.getName().trim(),
                    address,
                    workingHours,
                    Double.NaN,
                    R.drawable.ic_guest_nav_branch,
                    response.getStatus()
            );

            mappedBranches.add(branch);
        }

        submitList(mappedBranches);
    }

    @NonNull
    private static String formatWorkingHours(
            @Nullable String openingTime,
            @Nullable String closingTime
    ) {
        String opening = normalizeText(openingTime);
        String closing = normalizeText(closingTime);

        if (!opening.isEmpty() && !closing.isEmpty()) {
            return opening + " - " + closing;
        }

        if (!opening.isEmpty()) {
            return "Mở cửa: " + opening;
        }

        if (!closing.isEmpty()) {
            return "Đóng cửa: " + closing;
        }

        return "Chưa cập nhật giờ hoạt động";
    }

    @NonNull
    @Override
    public BranchViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        View view = LayoutInflater.from(
                parent.getContext()
        ).inflate(
                R.layout.item_guest_branch,
                parent,
                false
        );

        return new BranchViewHolder(view);
    }

    @Override
    public void onBindViewHolder(
            @NonNull BranchViewHolder holder,
            int position
    ) {
        Branch branch = getItem(position);

        holder.txtBranchName.setText(
                getDisplayText(
                        branch.getName(),
                        "Chi nhánh chưa có tên"
                )
        );

        holder.txtBranchAddress.setText(
                getDisplayText(
                        branch.getAddress(),
                        "Chưa cập nhật địa chỉ"
                )
        );

        holder.txtBranchHours.setText(
                getDisplayText(
                        branch.getWorkingHours(),
                        "Chưa cập nhật giờ hoạt động"
                )
        );

        double rating = branch.getRating();

        if (Double.isNaN(rating)
                || Double.isInfinite(rating)
                || rating < 0
                || rating > 5) {
            holder.txtBranchRating.setVisibility(
                    View.GONE
            );

            holder.txtBranchRating.setText("");
        } else {
            holder.txtBranchRating.setVisibility(
                    View.VISIBLE
            );

            holder.txtBranchRating.setText(
                    String.format(
                            VIETNAM_LOCALE,
                            "★ %.1f",
                            rating
                    )
            );
        }

        int imageResId = branch.getImageResId();

        holder.imgBranch.setImageResource(
                imageResId > 0
                        ? imageResId
                        : R.drawable.ic_guest_nav_branch
        );

        holder.itemView.setContentDescription(
                "Xem chi tiết chi nhánh "
                        + getDisplayText(
                        branch.getName(),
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
                listener.onBranchClick(
                        getItem(adapterPosition)
                );
            }
        });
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

    @NonNull
    private static String normalizeText(
            @Nullable String value
    ) {
        return value == null
                ? ""
                : value.trim();
    }

    private static boolean isBlank(
            @Nullable String value
    ) {
        return value == null
                || value.trim().isEmpty();
    }

    static class BranchViewHolder
            extends RecyclerView.ViewHolder {

        final ImageView imgBranch;

        final TextView txtBranchName;
        final TextView txtBranchAddress;
        final TextView txtBranchHours;
        final TextView txtBranchRating;

        BranchViewHolder(
                @NonNull View itemView
        ) {
            super(itemView);

            imgBranch = itemView.findViewById(
                    R.id.imgBranch
            );

            txtBranchName = itemView.findViewById(
                    R.id.txtBranchName
            );

            txtBranchAddress = itemView.findViewById(
                    R.id.txtBranchAddress
            );

            txtBranchHours = itemView.findViewById(
                    R.id.txtBranchHours
            );

            txtBranchRating = itemView.findViewById(
                    R.id.txtBranchRating
            );
        }
    }
}
