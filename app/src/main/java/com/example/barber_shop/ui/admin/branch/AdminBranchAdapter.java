
package com.example.barber_shop.ui.admin.branch;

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
import com.example.barber_shop.data.model.Branch;
import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public class AdminBranchAdapter
        extends RecyclerView.Adapter<AdminBranchAdapter.BranchViewHolder> {

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    public interface OnBranchClickListener {
        void onBranchClick(Branch branch);
    }

    private final List<Branch> branchList =
            new ArrayList<>();

    @Nullable
    private final OnBranchClickListener listener;

    public AdminBranchAdapter(
            @Nullable OnBranchClickListener listener
    ) {
        this.listener = listener;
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
                R.layout.item_admin_branch,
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
        Branch branch = branchList.get(position);

        holder.bind(
                branch,
                listener
        );
    }

    @Override
    public int getItemCount() {
        return branchList.size();
    }

    public void updateBranches(
            @Nullable List<Branch> newBranches
    ) {
        List<Branch> updatedList =
                new ArrayList<>();

        if (newBranches != null) {
            for (Branch branch : newBranches) {
                if (branch != null) {
                    updatedList.add(branch);
                }
            }
        }

        List<Branch> oldList =
                new ArrayList<>(branchList);

        DiffUtil.DiffResult diffResult =
                DiffUtil.calculateDiff(
                        new DiffUtil.Callback() {

                            @Override
                            public int getOldListSize() {
                                return oldList.size();
                            }

                            @Override
                            public int getNewListSize() {
                                return updatedList.size();
                            }

                            @Override
                            public boolean areItemsTheSame(
                                    int oldItemPosition,
                                    int newItemPosition
                            ) {
                                Branch oldBranch =
                                        oldList.get(
                                                oldItemPosition
                                        );

                                Branch newBranch =
                                        updatedList.get(
                                                newItemPosition
                                        );

                                return Objects.equals(
                                        oldBranch.getId(),
                                        newBranch.getId()
                                );
                            }

                            @Override
                            public boolean areContentsTheSame(
                                    int oldItemPosition,
                                    int newItemPosition
                            ) {
                                Branch oldBranch =
                                        oldList.get(
                                                oldItemPosition
                                        );

                                Branch newBranch =
                                        updatedList.get(
                                                newItemPosition
                                        );

                                return Objects.equals(
                                        oldBranch.getId(),
                                        newBranch.getId()
                                )
                                        && Objects.equals(
                                        oldBranch.getName(),
                                        newBranch.getName()
                                )
                                        && Objects.equals(
                                        oldBranch.getAddress(),
                                        newBranch.getAddress()
                                )
                                        && Objects.equals(
                                        oldBranch.getWorkingHours(),
                                        newBranch.getWorkingHours()
                                )
                                        && Double.compare(
                                        oldBranch.getRating(),
                                        newBranch.getRating()
                                ) == 0
                                        && oldBranch.getImageResId()
                                        == newBranch.getImageResId()
                                        && Objects.equals(
                                        oldBranch.getStatus(),
                                        newBranch.getStatus()
                                );
                            }
                        }
                );

        branchList.clear();
        branchList.addAll(updatedList);

        diffResult.dispatchUpdatesTo(this);
    }

    public void clearBranches() {
        updateBranches(
                new ArrayList<>()
        );
    }

    public static class BranchViewHolder
            extends RecyclerView.ViewHolder {

        private final MaterialCardView cardAdminBranchItem;
        private final MaterialCardView cardAdminBranchStatus;

        private final ImageView imgAdminBranch;

        private final TextView txtAdminBranchName;
        private final TextView txtAdminBranchCode;
        private final TextView txtAdminBranchStatus;
        private final TextView txtAdminBranchAddress;
        private final TextView txtAdminBranchWorkingHours;
        private final TextView txtAdminBranchRating;
        private final TextView txtAdminBranchViewDetail;

        public BranchViewHolder(
                @NonNull View itemView
        ) {
            super(itemView);

            cardAdminBranchItem = itemView.findViewById(
                    R.id.cardAdminBranchItem
            );

            cardAdminBranchStatus = itemView.findViewById(
                    R.id.cardAdminBranchStatus
            );

            imgAdminBranch = itemView.findViewById(
                    R.id.imgAdminBranch
            );

            txtAdminBranchName = itemView.findViewById(
                    R.id.txtAdminBranchName
            );

            txtAdminBranchCode = itemView.findViewById(
                    R.id.txtAdminBranchCode
            );

            txtAdminBranchStatus = itemView.findViewById(
                    R.id.txtAdminBranchStatus
            );

            txtAdminBranchAddress = itemView.findViewById(
                    R.id.txtAdminBranchAddress
            );

            txtAdminBranchWorkingHours = itemView.findViewById(
                    R.id.txtAdminBranchWorkingHours
            );

            txtAdminBranchRating = itemView.findViewById(
                    R.id.txtAdminBranchRating
            );

            txtAdminBranchViewDetail = itemView.findViewById(
                    R.id.txtAdminBranchViewDetail
            );
        }

        public void bind(
                @NonNull Branch branch,
                @Nullable OnBranchClickListener listener
        ) {
            txtAdminBranchName.setText(
                    getDisplayText(
                            branch.getName(),
                            "Chưa có tên chi nhánh"
                    )
            );

            txtAdminBranchCode.setText(
                    "Mã: " + getDisplayText(
                            branch.getId(),
                            "—"
                    )
            );

            txtAdminBranchAddress.setText(
                    getDisplayText(
                            branch.getAddress(),
                            "Chưa cập nhật địa chỉ"
                    )
            );

            txtAdminBranchWorkingHours.setText(
                    getDisplayText(
                            branch.getWorkingHours(),
                            "Chưa cập nhật"
                    )
            );

            bindBranchImage(branch);
            bindBranchRating(branch);
            bindBranchStatus(branch);

            View.OnClickListener clickListener = v -> {
                if (listener != null) {
                    listener.onBranchClick(branch);
                }
            };

            cardAdminBranchItem.setOnClickListener(
                    clickListener
            );

            txtAdminBranchViewDetail.setOnClickListener(
                    clickListener
            );
        }

        private void bindBranchImage(
                Branch branch
        ) {
            int imageResId = branch.getImageResId();

            if (imageResId == 0) {
                imageResId =
                        R.drawable.ic_guest_nav_branch;
            }

            try {
                imgAdminBranch.setImageResource(
                        imageResId
                );
            } catch (Resources.NotFoundException exception) {
                imgAdminBranch.setImageResource(
                        R.drawable.ic_guest_nav_branch
                );
            }
        }

        private void bindBranchRating(
                Branch branch
        ) {
            double rating = branch.getRating();

            if (Double.isNaN(rating)
                    || Double.isInfinite(rating)
                    || rating <= 0
                    || rating > 5) {

                txtAdminBranchRating.setText(
                        "Chưa có đánh giá"
                );

                return;
            }

            txtAdminBranchRating.setText(
                    String.format(
                            VIETNAM_LOCALE,
                            "%.1f / 5",
                            rating
                    )
            );
        }

        private void bindBranchStatus(
                Branch branch
        ) {
            Context context =
                    itemView.getContext();

            int surfaceColor = ContextCompat.getColor(
                    context,
                    R.color.surface
            );

            if (branch.isActive()) {
                int activeColor = ContextCompat.getColor(
                        context,
                        R.color.status_completed
                );

                txtAdminBranchStatus.setText(
                        "Đang hoạt động"
                );

                txtAdminBranchStatus.setTextColor(
                        activeColor
                );

                cardAdminBranchStatus.setCardBackgroundColor(
                        ColorUtils.blendARGB(
                                surfaceColor,
                                activeColor,
                                0.12f
                        )
                );

                return;
            }

            if (branch.isInactive()) {
                int inactiveColor = ContextCompat.getColor(
                        context,
                        R.color.status_cancelled
                );

                txtAdminBranchStatus.setText(
                        "Ngừng hoạt động"
                );

                txtAdminBranchStatus.setTextColor(
                        inactiveColor
                );

                cardAdminBranchStatus.setCardBackgroundColor(
                        ColorUtils.blendARGB(
                                surfaceColor,
                                inactiveColor,
                                0.12f
                        )
                );

                return;
            }

            txtAdminBranchStatus.setText(
                    "Chưa xác định"
            );

            txtAdminBranchStatus.setTextColor(
                    ContextCompat.getColor(
                            context,
                            R.color.primary_dark
                    )
            );

            cardAdminBranchStatus.setCardBackgroundColor(
                    ContextCompat.getColor(
                            context,
                            R.color.primary_light
                    )
            );
        }

        private String getDisplayText(
                String value,
                String fallback
        ) {
            if (value == null
                    || value.trim().isEmpty()) {
                return fallback;
            }

            return value.trim();
        }
    }
}
