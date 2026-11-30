
package com.example.barber_shop.ui.admin.barber;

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
import com.example.barber_shop.data.model.Barber;
import com.example.barber_shop.data.model.Branch;
import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

public class AdminBarberAdapter
        extends RecyclerView.Adapter<AdminBarberAdapter.BarberViewHolder> {

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    public interface OnBarberClickListener {
        void onBarberClick(Barber barber);
    }

    private static final class BarberRow {

        private final Barber barber;
        private final String branchLabel;

        private BarberRow(
                @NonNull Barber barber,
                @NonNull String branchLabel
        ) {
            this.barber = barber;
            this.branchLabel = branchLabel;
        }
    }

    private final List<Barber> barberList =
            new ArrayList<>();

    private final List<BarberRow> displayRows =
            new ArrayList<>();

    private final Map<String, String> branchNameMap =
            new HashMap<>();

    @Nullable
    private final OnBarberClickListener listener;

    public AdminBarberAdapter(
            @Nullable OnBarberClickListener listener
    ) {
        this.listener = listener;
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
                R.layout.item_admin_barber,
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
        BarberRow row = displayRows.get(position);

        holder.bind(
                row.barber,
                row.branchLabel,
                listener
        );
    }

    @Override
    public int getItemCount() {
        return displayRows.size();
    }

    public void updateBarbers(
            @Nullable List<Barber> newBarbers
    ) {
        barberList.clear();

        if (newBarbers != null) {
            for (Barber barber : newBarbers) {
                if (barber != null) {
                    barberList.add(barber);
                }
            }
        }

        rebuildDisplayRows();
    }

    public void updateBranches(
            @Nullable List<Branch> branches
    ) {
        branchNameMap.clear();

        if (branches != null) {
            for (Branch branch : branches) {
                if (branch == null) {
                    continue;
                }

                String branchId = normalizeBranchId(
                        branch.getId()
                );

                if (branchId.isEmpty()) {
                    continue;
                }

                String branchName = branch.getName();

                if (branchName == null
                        || branchName.trim().isEmpty()) {
                    continue;
                }

                branchNameMap.put(
                        branchId,
                        branchName.trim()
                );
            }
        }

        rebuildDisplayRows();
    }

    public void clearBarbers() {
        updateBarbers(null);
    }

    private void rebuildDisplayRows() {
        List<BarberRow> updatedRows =
                new ArrayList<>();

        for (Barber barber : barberList) {
            updatedRows.add(
                    new BarberRow(
                            barber,
                            resolveBranchLabel(barber)
                    )
            );
        }

        List<BarberRow> oldRows =
                new ArrayList<>(displayRows);

        DiffUtil.DiffResult diffResult =
                DiffUtil.calculateDiff(
                        new DiffUtil.Callback() {

                            @Override
                            public int getOldListSize() {
                                return oldRows.size();
                            }

                            @Override
                            public int getNewListSize() {
                                return updatedRows.size();
                            }

                            @Override
                            public boolean areItemsTheSame(
                                    int oldItemPosition,
                                    int newItemPosition
                            ) {
                                Barber oldBarber =
                                        oldRows.get(
                                                oldItemPosition
                                        ).barber;

                                Barber newBarber =
                                        updatedRows.get(
                                                newItemPosition
                                        ).barber;

                                return Objects.equals(
                                        oldBarber.getId(),
                                        newBarber.getId()
                                );
                            }

                            @Override
                            public boolean areContentsTheSame(
                                    int oldItemPosition,
                                    int newItemPosition
                            ) {
                                BarberRow oldRow =
                                        oldRows.get(
                                                oldItemPosition
                                        );

                                BarberRow newRow =
                                        updatedRows.get(
                                                newItemPosition
                                        );

                                Barber oldBarber = oldRow.barber;
                                Barber newBarber = newRow.barber;

                                return Objects.equals(
                                        oldBarber.getName(),
                                        newBarber.getName()
                                )
                                        && Objects.equals(
                                        oldBarber.getBranchId(),
                                        newBarber.getBranchId()
                                )
                                        && Objects.equals(
                                        oldBarber.getSpecialty(),
                                        newBarber.getSpecialty()
                                )
                                        && oldBarber.getExperienceYears()
                                        == newBarber.getExperienceYears()
                                        && Double.compare(
                                        oldBarber.getRating(),
                                        newBarber.getRating()
                                ) == 0
                                        && oldBarber.getImageResId()
                                        == newBarber.getImageResId()
                                        && Objects.equals(
                                        oldBarber.getPhone(),
                                        newBarber.getPhone()
                                )
                                        && Objects.equals(
                                        oldBarber.getStatus(),
                                        newBarber.getStatus()
                                )
                                        && Objects.equals(
                                        oldRow.branchLabel,
                                        newRow.branchLabel
                                );
                            }
                        }
                );

        displayRows.clear();
        displayRows.addAll(updatedRows);

        diffResult.dispatchUpdatesTo(this);
    }

    @NonNull
    private String resolveBranchLabel(
            @NonNull Barber barber
    ) {
        String branchId = barber.getBranchId();

        if (branchId == null
                || branchId.trim().isEmpty()) {
            return "Chưa xác định chi nhánh";
        }

        String branchName = branchNameMap.get(
                normalizeBranchId(branchId)
        );

        if (branchName != null
                && !branchName.isEmpty()) {
            return branchName;
        }

        return "Mã chi nhánh: " + branchId.trim();
    }

    @NonNull
    private String normalizeBranchId(
            @Nullable String branchId
    ) {
        if (branchId == null) {
            return "";
        }

        return branchId.trim()
                .toUpperCase(Locale.ROOT);
    }

    public static class BarberViewHolder
            extends RecyclerView.ViewHolder {

        private final MaterialCardView cardAdminBarberItem;
        private final MaterialCardView cardAdminBarberStatus;

        private final ImageView imgAdminBarber;

        private final TextView txtAdminBarberName;
        private final TextView txtAdminBarberCode;
        private final TextView txtAdminBarberStatus;
        private final TextView txtAdminBarberSpecialty;
        private final TextView txtAdminBarberBranch;
        private final TextView txtAdminBarberPhone;
        private final TextView txtAdminBarberExperience;
        private final TextView txtAdminBarberRating;
        private final TextView txtAdminBarberViewDetail;

        public BarberViewHolder(
                @NonNull View itemView
        ) {
            super(itemView);

            cardAdminBarberItem = itemView.findViewById(
                    R.id.cardAdminBarberItem
            );

            cardAdminBarberStatus = itemView.findViewById(
                    R.id.cardAdminBarberStatus
            );

            imgAdminBarber = itemView.findViewById(
                    R.id.imgAdminBarber
            );

            txtAdminBarberName = itemView.findViewById(
                    R.id.txtAdminBarberName
            );

            txtAdminBarberCode = itemView.findViewById(
                    R.id.txtAdminBarberCode
            );

            txtAdminBarberStatus = itemView.findViewById(
                    R.id.txtAdminBarberStatus
            );

            txtAdminBarberSpecialty = itemView.findViewById(
                    R.id.txtAdminBarberSpecialty
            );

            txtAdminBarberBranch = itemView.findViewById(
                    R.id.txtAdminBarberBranch
            );

            txtAdminBarberPhone = itemView.findViewById(
                    R.id.txtAdminBarberPhone
            );

            txtAdminBarberExperience = itemView.findViewById(
                    R.id.txtAdminBarberExperience
            );

            txtAdminBarberRating = itemView.findViewById(
                    R.id.txtAdminBarberRating
            );

            txtAdminBarberViewDetail = itemView.findViewById(
                    R.id.txtAdminBarberViewDetail
            );
        }

        public void bind(
                @NonNull Barber barber,
                @NonNull String branchLabel,
                @Nullable OnBarberClickListener listener
        ) {
            String barberName = getDisplayText(
                    barber.getName(),
                    "Chưa có tên Barber"
            );

            txtAdminBarberName.setText(
                    barberName
            );

            txtAdminBarberCode.setText(
                    "Mã Barber: "
                            + getDisplayText(
                            barber.getId(),
                            "—"
                    )
            );

            txtAdminBarberSpecialty.setText(
                    getDisplayText(
                            barber.getSpecialty(),
                            "Chưa cập nhật"
                    )
            );

            txtAdminBarberBranch.setText(
                    branchLabel
            );

            txtAdminBarberPhone.setText(
                    getDisplayText(
                            barber.getPhone(),
                            "Chưa cập nhật"
                    )
            );

            bindBarberExperience(barber);
            bindBarberRating(barber);
            bindBarberStatus(barber);
            bindBarberImage(barber, barberName);

            View.OnClickListener clickListener = v -> {
                if (listener != null) {
                    listener.onBarberClick(barber);
                }
            };

            cardAdminBarberItem.setOnClickListener(
                    clickListener
            );

            txtAdminBarberViewDetail.setOnClickListener(
                    clickListener
            );
        }

        private void bindBarberImage(
                @NonNull Barber barber,
                @NonNull String barberName
        ) {
            int imageResId = barber.getImageResId();

            if (imageResId <= 0) {
                imageResId =
                        R.drawable.ic_guest_nav_account;
            }

            try {
                imgAdminBarber.setImageResource(
                        imageResId
                );

            } catch (Resources.NotFoundException exception) {
                imgAdminBarber.setImageResource(
                        R.drawable.ic_guest_nav_account
                );
            }

            imgAdminBarber.setContentDescription(
                    "Ảnh đại diện của " + barberName
            );
        }

        private void bindBarberExperience(
                @NonNull Barber barber
        ) {
            int experienceYears =
                    barber.getExperienceYears();

            if (experienceYears < 0) {
                txtAdminBarberExperience.setText(
                        "Chưa cập nhật"
                );

                return;
            }

            txtAdminBarberExperience.setText(
                    String.format(
                            VIETNAM_LOCALE,
                            "%d năm",
                            experienceYears
                    )
            );
        }

        private void bindBarberRating(
                @NonNull Barber barber
        ) {
            double rating = barber.getRating();

            if (Double.isNaN(rating)
                    || Double.isInfinite(rating)
                    || rating <= 0
                    || rating > 5) {

                txtAdminBarberRating.setText(
                        "Chưa có đánh giá"
                );

                return;
            }

            txtAdminBarberRating.setText(
                    String.format(
                            VIETNAM_LOCALE,
                            "%.1f / 5",
                            rating
                    )
            );
        }

        private void bindBarberStatus(
                @NonNull Barber barber
        ) {
            Context context = itemView.getContext();

            int surfaceColor = ContextCompat.getColor(
                    context,
                    R.color.surface
            );

            if (barber.isActive()) {
                int activeColor = ContextCompat.getColor(
                        context,
                        R.color.status_completed
                );

                txtAdminBarberStatus.setText(
                        "Đang hoạt động"
                );

                txtAdminBarberStatus.setTextColor(
                        activeColor
                );

                cardAdminBarberStatus.setCardBackgroundColor(
                        ColorUtils.blendARGB(
                                surfaceColor,
                                activeColor,
                                0.12f
                        )
                );

                return;
            }

            if (barber.isInactive()) {
                int inactiveColor = ContextCompat.getColor(
                        context,
                        R.color.status_cancelled
                );

                txtAdminBarberStatus.setText(
                        "Ngừng hoạt động"
                );

                txtAdminBarberStatus.setTextColor(
                        inactiveColor
                );

                cardAdminBarberStatus.setCardBackgroundColor(
                        ColorUtils.blendARGB(
                                surfaceColor,
                                inactiveColor,
                                0.12f
                        )
                );

                return;
            }

            txtAdminBarberStatus.setText(
                    "Chưa xác định"
            );

            txtAdminBarberStatus.setTextColor(
                    ContextCompat.getColor(
                            context,
                            R.color.primary_dark
                    )
            );

            cardAdminBarberStatus.setCardBackgroundColor(
                    ContextCompat.getColor(
                            context,
                            R.color.primary_light
                    )
            );
        }

        @NonNull
        private String getDisplayText(
                @Nullable String value,
                @NonNull String fallback
        ) {
            if (value == null
                    || value.trim().isEmpty()) {
                return fallback;
            }

            return value.trim();
        }
    }
}
