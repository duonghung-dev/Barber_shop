
package com.example.barber_shop.ui.admin.statistics;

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
import com.google.android.material.card.MaterialCardView;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public final class AdminStatisticsRankingAdapter
        extends RecyclerView.Adapter<AdminStatisticsRankingAdapter.RankingViewHolder> {

    public enum RankingType {
        BARBER,
        SERVICE
    }

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private final List<RankingItem> rankingItems =
            new ArrayList<>();

    private final RankingType rankingType;

    public static final class RankingItem {

        private final String id;
        private final String name;
        private final int completedBookingCount;
        private final long totalValue;

        public RankingItem(
                @NonNull String id,
                @Nullable String name,
                int completedBookingCount,
                long totalValue
        ) {
            if (id.trim().isEmpty()) {
                throw new IllegalArgumentException(
                        "Mã đối tượng xếp hạng không hợp lệ."
                );
            }

            if (completedBookingCount < 0) {
                throw new IllegalArgumentException(
                        "Số Booking hoàn thành không hợp lệ."
                );
            }

            if (totalValue < 0L) {
                throw new IllegalArgumentException(
                        "Tổng giá trị Booking không hợp lệ."
                );
            }

            this.id = id.trim();
            this.name = name == null ? "" : name.trim();
            this.completedBookingCount = completedBookingCount;
            this.totalValue = totalValue;
        }

        @NonNull
        public String getId() {
            return id;
        }

        @NonNull
        public String getName() {
            return name;
        }

        public int getCompletedBookingCount() {
            return completedBookingCount;
        }

        public long getTotalValue() {
            return totalValue;
        }

        private boolean hasSameContent(
                @NonNull RankingItem other
        ) {
            return Objects.equals(id, other.id)
                    && Objects.equals(name, other.name)
                    && completedBookingCount
                    == other.completedBookingCount
                    && totalValue == other.totalValue;
        }
    }

    public AdminStatisticsRankingAdapter(
            @NonNull RankingType rankingType
    ) {
        if (rankingType == null) {
            throw new IllegalArgumentException(
                    "Loại xếp hạng không hợp lệ."
            );
        }

        this.rankingType = rankingType;
    }

    @NonNull
    @Override
    public RankingViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        View itemView = LayoutInflater.from(
                parent.getContext()
        ).inflate(
                R.layout.item_admin_statistics_ranking,
                parent,
                false
        );

        return new RankingViewHolder(itemView);
    }

    @Override
    public void onBindViewHolder(
            @NonNull RankingViewHolder holder,
            int position
    ) {
        RankingItem item = rankingItems.get(position);

        bindRankingPosition(holder, position);
        bindRankingInformation(holder, item);
        bindRankingStatistics(holder, item);
    }

    @Override
    public int getItemCount() {
        return rankingItems.size();
    }

    public void updateRankings(
            @Nullable List<RankingItem> updatedRankings
    ) {
        List<RankingItem> newItems = new ArrayList<>();

        if (updatedRankings != null) {
            for (RankingItem item : updatedRankings) {
                if (item != null) {
                    newItems.add(item);
                }
            }
        }

        List<RankingItem> oldItems =
                new ArrayList<>(rankingItems);

        DiffUtil.DiffResult diffResult =
                DiffUtil.calculateDiff(
                        new DiffUtil.Callback() {

                            @Override
                            public int getOldListSize() {
                                return oldItems.size();
                            }

                            @Override
                            public int getNewListSize() {
                                return newItems.size();
                            }

                            @Override
                            public boolean areItemsTheSame(
                                    int oldItemPosition,
                                    int newItemPosition
                            ) {
                                RankingItem oldItem =
                                        oldItems.get(oldItemPosition);

                                RankingItem newItem =
                                        newItems.get(newItemPosition);

                                return oldItem.getId().equals(
                                        newItem.getId()
                                );
                            }

                            @Override
                            public boolean areContentsTheSame(
                                    int oldItemPosition,
                                    int newItemPosition
                            ) {
                                RankingItem oldItem =
                                        oldItems.get(oldItemPosition);

                                RankingItem newItem =
                                        newItems.get(newItemPosition);

                                return oldItemPosition == newItemPosition
                                        && oldItem.hasSameContent(
                                        newItem
                                );
                            }
                        }
                );

        rankingItems.clear();
        rankingItems.addAll(newItems);

        diffResult.dispatchUpdatesTo(this);
    }

    public void clearRankings() {
        updateRankings(null);
    }

    private void bindRankingPosition(
            @NonNull RankingViewHolder holder,
            int position
    ) {
        int rank = position + 1;

        holder.txtPosition.setText(
                String.format(
                        VIETNAM_LOCALE,
                        "%02d",
                        rank
                )
        );

        Context context = holder.itemView.getContext();

        int backgroundColor = ContextCompat.getColor(
                context,
                R.color.primary_light
        );

        int textColor = ContextCompat.getColor(
                context,
                R.color.primary_dark
        );

        if (rank == 1) {
            int surfaceColor = ContextCompat.getColor(
                    context,
                    R.color.surface
            );

            int highlightColor = ContextCompat.getColor(
                    context,
                    R.color.status_pending
            );

            backgroundColor = ColorUtils.blendARGB(
                    surfaceColor,
                    highlightColor,
                    0.14f
            );

            textColor = highlightColor;
        }

        holder.cardRankingBadge.setCardBackgroundColor(
                backgroundColor
        );

        holder.txtPosition.setTextColor(
                textColor
        );
    }

    private void bindRankingInformation(
            @NonNull RankingViewHolder holder,
            @NonNull RankingItem item
    ) {
        String fallbackName;
        String codeLabel;

        if (rankingType == RankingType.BARBER) {
            fallbackName = "Barber chưa cập nhật tên";
            codeLabel = "Mã Barber: ";
        } else {
            fallbackName = "Dịch vụ chưa cập nhật tên";
            codeLabel = "Mã dịch vụ: ";
        }

        holder.txtName.setText(
                displayText(
                        item.getName(),
                        fallbackName
                )
        );

        holder.txtCode.setText(
                codeLabel + item.getId()
        );
    }

    private void bindRankingStatistics(
            @NonNull RankingViewHolder holder,
            @NonNull RankingItem item
    ) {
        holder.txtBookingCount.setText(
                formatBookingCount(
                        item.getCompletedBookingCount()
                )
        );

        holder.txtTotalValue.setText(
                formatMoney(
                        item.getTotalValue()
                )
        );
    }

    @NonNull
    private static String formatBookingCount(
            int count
    ) {
        NumberFormat numberFormat =
                NumberFormat.getIntegerInstance(
                        VIETNAM_LOCALE
                );

        return numberFormat.format(count) + " lịch";
    }

    @NonNull
    private static String formatMoney(
            long amount
    ) {
        NumberFormat numberFormat =
                NumberFormat.getIntegerInstance(
                        VIETNAM_LOCALE
                );

        return numberFormat.format(amount) + " đ";
    }

    @NonNull
    private static String displayText(
            @Nullable String value,
            @NonNull String fallback
    ) {
        if (value == null) {
            return fallback;
        }

        String normalized = value.trim();

        return normalized.isEmpty()
                ? fallback
                : normalized;
    }

    static final class RankingViewHolder
            extends RecyclerView.ViewHolder {

        private final MaterialCardView cardRankingBadge;

        private final TextView txtPosition;
        private final TextView txtName;
        private final TextView txtCode;
        private final TextView txtBookingCount;
        private final TextView txtTotalValue;

        private RankingViewHolder(
                @NonNull View itemView
        ) {
            super(itemView);

            cardRankingBadge = itemView.findViewById(
                    R.id.cardAdminStatisticsRankingBadge
            );

            txtPosition = itemView.findViewById(
                    R.id.txtAdminStatisticsRankingPosition
            );

            txtName = itemView.findViewById(
                    R.id.txtAdminStatisticsRankingName
            );

            txtCode = itemView.findViewById(
                    R.id.txtAdminStatisticsRankingCode
            );

            txtBookingCount = itemView.findViewById(
                    R.id.txtAdminStatisticsRankingBookingCount
            );

            txtTotalValue = itemView.findViewById(
                    R.id.txtAdminStatisticsRankingTotalValue
            );
        }
    }
}
