package com.example.barber_shop.ui.admin.statistics;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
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
import com.example.barber_shop.data.remote.dto.response.AdminStatisticsResponse;
import com.example.barber_shop.data.repository.AdminStatisticsRemoteRepository;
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
        SERVICE,
        BRANCH
    }

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private final List<RankingItem> rankingItems =
            new ArrayList<>();

    private final RankingType rankingType;

    public static final class RankingItem {

        private final String id;

        private final String name;

        private final String subtitle;

        private final String status;

        private final Integer totalBookings;

        private final int completedBookingCount;

        private final long totalValue;

        private final Double primaryMetric;

        private final Double secondaryMetric;

        public RankingItem(
                @NonNull String id,
                @Nullable String name,
                int completedBookingCount,
                long totalValue
        ) {
            this(
                    id,
                    name,
                    null,
                    null,
                    null,
                    completedBookingCount,
                    totalValue,
                    null,
                    null
            );
        }

        public RankingItem(
                @NonNull String id,
                @Nullable String name,
                @Nullable String subtitle,
                @Nullable String status,
                @Nullable Integer totalBookings,
                int completedBookingCount,
                long totalValue,
                @Nullable Double primaryMetric,
                @Nullable Double secondaryMetric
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

            if (totalBookings != null
                    && (totalBookings < 0
                    || totalBookings < completedBookingCount)) {

                throw new IllegalArgumentException(
                        "Tổng số lịch hẹn không hợp lệ."
                );
            }

            if (!isValidOptionalMetric(primaryMetric)
                    || !isValidOptionalMetric(secondaryMetric)) {

                throw new IllegalArgumentException(
                        "Chỉ số thống kê không hợp lệ."
                );
            }

            if ((primaryMetric == null)
                    != (secondaryMetric == null)) {

                throw new IllegalArgumentException(
                        "Các chỉ số thống kê không đầy đủ."
                );
            }

            this.id = id.trim();

            this.name =
                    normalizeText(name);

            this.subtitle =
                    normalizeText(subtitle);

            this.status =
                    normalizeText(status);

            this.totalBookings =
                    totalBookings;

            this.completedBookingCount =
                    completedBookingCount;

            this.totalValue =
                    totalValue;

            this.primaryMetric =
                    primaryMetric;

            this.secondaryMetric =
                    secondaryMetric;
        }

        @NonNull
        public String getId() {
            return id;
        }

        @NonNull
        public String getName() {
            return name;
        }

        @NonNull
        public String getSubtitle() {
            return subtitle;
        }

        @NonNull
        public String getStatus() {
            return status;
        }

        @Nullable
        public Integer getTotalBookings() {
            return totalBookings;
        }

        public int getCompletedBookingCount() {
            return completedBookingCount;
        }

        public long getTotalValue() {
            return totalValue;
        }

        @Nullable
        public Double getPrimaryMetric() {
            return primaryMetric;
        }

        @Nullable
        public Double getSecondaryMetric() {
            return secondaryMetric;
        }

        public boolean hasTotalBookings() {

            return totalBookings != null;
        }

        public boolean hasSubtitle() {

            return !subtitle.isEmpty();
        }

        public boolean hasStatus() {

            return !status.isEmpty();
        }

        public boolean hasAdditionalMetrics() {

            return primaryMetric != null
                    && secondaryMetric != null;
        }

        public boolean isActive() {

            return "ACTIVE".equals(status);
        }

        public boolean isInactive() {

            return "INACTIVE".equals(status);
        }

        private boolean hasSameContent(
                @NonNull RankingItem other
        ) {
            return Objects.equals(id, other.id)
                    && Objects.equals(name, other.name)
                    && Objects.equals(
                    subtitle,
                    other.subtitle
            )
                    && Objects.equals(
                    status,
                    other.status
            )
                    && Objects.equals(
                    totalBookings,
                    other.totalBookings
            )
                    && completedBookingCount
                    == other.completedBookingCount
                    && totalValue == other.totalValue
                    && Objects.equals(
                    primaryMetric,
                    other.primaryMetric
            )
                    && Objects.equals(
                    secondaryMetric,
                    other.secondaryMetric
            );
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
    public RankingType getRankingType() {

        return rankingType;
    }

    @NonNull
    @Override
    public RankingViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        View itemView =
                LayoutInflater.from(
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
        RankingItem item =
                rankingItems.get(position);

        bindRankingPosition(
                holder,
                position
        );

        bindRankingInformation(
                holder,
                item
        );

        bindRankingStatistics(
                holder,
                item
        );

        bindAdditionalMetrics(
                holder,
                item
        );
    }

    @Override
    public int getItemCount() {

        return rankingItems.size();
    }

    public boolean isEmpty() {

        return rankingItems.isEmpty();
    }

    public void updateBarberRankings(
            @Nullable List<AdminStatisticsResponse.BarberItem> barbers
    ) {
        requireRankingType(
                RankingType.BARBER
        );

        List<RankingItem> items =
                new ArrayList<>();

        if (barbers != null) {

            for (AdminStatisticsResponse.BarberItem barber
                    : barbers) {

                if (barber == null
                        || !barber.isValid()) {

                    throw new IllegalArgumentException(
                            "Dữ liệu thống kê Barber không hợp lệ."
                    );
                }

                items.add(
                        createBarberRankingItem(barber)
                );
            }
        }

        sortRankings(items);

        updateRankings(items);
    }

    public void updateServiceRankings(
            @Nullable List<AdminStatisticsRemoteRepository.ServiceRankingItem>
                    services
    ) {
        requireRankingType(
                RankingType.SERVICE
        );

        List<RankingItem> items =
                new ArrayList<>();

        if (services != null) {

            for (AdminStatisticsRemoteRepository.ServiceRankingItem service
                    : services) {

                if (service == null) {

                    throw new IllegalArgumentException(
                            "Dữ liệu thống kê dịch vụ không hợp lệ."
                    );
                }

                items.add(
                        createServiceRankingItem(service)
                );
            }
        }

        sortRankings(items);

        updateRankings(items);
    }

    public void updateBranchRankings(
            @Nullable List<AdminStatisticsResponse.BranchItem> branches
    ) {
        requireRankingType(
                RankingType.BRANCH
        );

        List<RankingItem> items =
                new ArrayList<>();

        if (branches != null) {

            for (AdminStatisticsResponse.BranchItem branch
                    : branches) {

                if (branch == null
                        || !branch.isValid()) {

                    throw new IllegalArgumentException(
                            "Dữ liệu thống kê chi nhánh không hợp lệ."
                    );
                }

                items.add(
                        createBranchRankingItem(branch)
                );
            }
        }

        sortRankings(items);

        updateRankings(items);
    }

    @NonNull
    public static RankingItem createBarberRankingItem(
            @NonNull AdminStatisticsResponse.BarberItem barber
    ) {
        if (!barber.isValid()) {

            throw new IllegalArgumentException(
                    "Dữ liệu Barber không hợp lệ."
            );
        }

        String branchName =
                normalizeText(
                        barber.getBranchName()
                );

        String branchId =
                normalizeText(
                        barber.getBranchId()
                );

        String subtitle;

        if (!branchName.isEmpty()) {

            subtitle = branchName;

        } else if (!branchId.isEmpty()) {

            subtitle =
                    "Mã chi nhánh: "
                            + branchId;

        } else {

            subtitle =
                    "Chưa có thông tin chi nhánh";
        }

        return new RankingItem(
                barber.getBarberId(),
                barber.getBarberName(),
                subtitle,
                barber.getStatus(),
                barber.getTotalBookings(),
                barber.getCompletedBookings(),
                barber.getEstimatedRevenue(),
                barber.getCompletionRate(),
                barber.getCancellationRate()
        );
    }

    @NonNull
    public static RankingItem createServiceRankingItem(
            @NonNull AdminStatisticsRemoteRepository.ServiceRankingItem service
    ) {
        if (!AdminStatisticsResponse.isValidUuid(
                service.getServiceId()
        )) {

            throw new IllegalArgumentException(
                    "UUID dịch vụ không hợp lệ."
            );
        }

        String subtitle =
                service.hasServiceInformation()
                        ? ""
                        : "Chưa tìm thấy thông tin dịch vụ";

        return new RankingItem(
                service.getServiceId(),
                service.getServiceName(),
                subtitle,
                service.getStatus(),
                null,
                service.getCompletedBookings(),
                service.getEstimatedRevenue(),
                service.getBookingShare(),
                service.getRevenueShare()
        );
    }

    @NonNull
    public static RankingItem createBranchRankingItem(
            @NonNull AdminStatisticsResponse.BranchItem branch
    ) {
        if (!branch.isValid()) {

            throw new IllegalArgumentException(
                    "Dữ liệu chi nhánh không hợp lệ."
            );
        }

        return new RankingItem(
                branch.getBranchId(),
                branch.getBranchName(),
                null,
                branch.getStatus(),
                branch.getTotalBookings(),
                branch.getCompletedBookings(),
                branch.getEstimatedRevenue(),
                branch.getCompletionRate(),
                branch.getCancellationRate()
        );
    }

    private void requireRankingType(
            @NonNull RankingType expectedType
    ) {
        if (rankingType != expectedType) {

            throw new IllegalStateException(
                    "Dữ liệu không phù hợp với loại bảng xếp hạng."
            );
        }
    }

    private static void sortRankings(
            @NonNull List<RankingItem> items
    ) {
        items.sort(
                (first, second) -> {

                    int countComparison =
                            Integer.compare(
                                    second.getCompletedBookingCount(),
                                    first.getCompletedBookingCount()
                            );

                    if (countComparison != 0) {

                        return countComparison;
                    }

                    int revenueComparison =
                            Long.compare(
                                    second.getTotalValue(),
                                    first.getTotalValue()
                            );

                    if (revenueComparison != 0) {

                        return revenueComparison;
                    }

                    return first.getId().compareTo(
                            second.getId()
                    );
                }
        );
    }

    public void updateRankings(
            @Nullable List<RankingItem> updatedRankings
    ) {
        List<RankingItem> newItems =
                new ArrayList<>();

        if (updatedRankings != null) {

            for (RankingItem item
                    : updatedRankings) {

                if (item != null) {

                    newItems.add(item);
                }
            }
        }

        List<RankingItem> oldItems =
                new ArrayList<>(
                        rankingItems
                );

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
                                        oldItems.get(
                                                oldItemPosition
                                        );

                                RankingItem newItem =
                                        newItems.get(
                                                newItemPosition
                                        );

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
                                        oldItems.get(
                                                oldItemPosition
                                        );

                                RankingItem newItem =
                                        newItems.get(
                                                newItemPosition
                                        );

                                return oldItemPosition
                                        == newItemPosition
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

        Context context =
                holder.itemView.getContext();

        int backgroundColor =
                ContextCompat.getColor(
                        context,
                        R.color.primary_light
                );

        int textColor =
                ContextCompat.getColor(
                        context,
                        R.color.primary_dark
                );

        if (rank == 1) {

            int surfaceColor =
                    ContextCompat.getColor(
                            context,
                            R.color.surface
                    );

            int highlightColor =
                    ContextCompat.getColor(
                            context,
                            R.color.status_pending
                    );

            backgroundColor =
                    ColorUtils.blendARGB(
                            surfaceColor,
                            highlightColor,
                            0.14f
                    );

            textColor =
                    highlightColor;
        }

        holder.cardRankingBadge
                .setCardBackgroundColor(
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

        switch (rankingType) {

            case BARBER:

                fallbackName =
                        "Barber chưa cập nhật tên";

                codeLabel =
                        "Mã Barber: ";

                break;

            case SERVICE:

                fallbackName =
                        "Dịch vụ chưa cập nhật tên";

                codeLabel =
                        "Mã dịch vụ: ";

                break;

            case BRANCH:

                fallbackName =
                        "Chi nhánh chưa cập nhật tên";

                codeLabel =
                        "Mã chi nhánh: ";

                break;

            default:

                fallbackName =
                        "Chưa có thông tin";

                codeLabel =
                        "Mã: ";

                break;
        }

        holder.txtName.setText(
                displayText(
                        item.getName(),
                        fallbackName
                )
        );

        holder.txtCode.setText(
                codeLabel
                        + item.getId()
        );

        holder.txtSubtitle.setText(
                item.getSubtitle()
        );

        holder.txtSubtitle.setVisibility(
                item.hasSubtitle()
                        ? View.VISIBLE
                        : View.GONE
        );

        bindStatus(
                holder,
                item
        );
    }

    private void bindStatus(
            @NonNull RankingViewHolder holder,
            @NonNull RankingItem item
    ) {
        Context context =
                holder.itemView.getContext();

        if (!item.hasStatus()
                && !item.hasAdditionalMetrics()) {

            holder.txtStatus.setText("");

            holder.txtStatus.setVisibility(
                    View.GONE
            );

            return;
        }

        String statusText;

        int colorResource;

        if (item.isActive()) {

            statusText =
                    "Đang hoạt động";

            colorResource =
                    R.color.status_completed;

        } else if (item.isInactive()) {

            statusText =
                    "Ngừng hoạt động";

            colorResource =
                    R.color.text_secondary;

        } else {

            statusText =
                    "Chưa xác định trạng thái";

            colorResource =
                    R.color.status_pending;
        }

        int statusColor =
                ContextCompat.getColor(
                        context,
                        colorResource
                );

        int surfaceColor =
                ContextCompat.getColor(
                        context,
                        R.color.surface
                );

        GradientDrawable background =
                new GradientDrawable();

        background.setShape(
                GradientDrawable.RECTANGLE
        );

        background.setColor(
                ColorUtils.blendARGB(
                        surfaceColor,
                        statusColor,
                        0.12f
                )
        );

        background.setCornerRadius(
                dpToPx(context, 8)
        );

        holder.txtStatus.setBackground(
                background
        );

        holder.txtStatus.setPadding(
                dpToPx(context, 10),
                dpToPx(context, 5),
                dpToPx(context, 10),
                dpToPx(context, 5)
        );

        holder.txtStatus.setText(
                statusText
        );

        holder.txtStatus.setTextColor(
                statusColor
        );

        holder.txtStatus.setVisibility(
                View.VISIBLE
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

        Integer totalBookings =
                item.getTotalBookings();

        boolean showTotalBookings =
                rankingType != RankingType.SERVICE
                        && totalBookings != null;

        holder.layoutTotalBookings.setVisibility(
                showTotalBookings
                        ? View.VISIBLE
                        : View.GONE
        );

        holder.txtTotalBookings.setText(
                showTotalBookings
                        ? formatBookingCount(totalBookings)
                        : ""
        );
    }

    private void bindAdditionalMetrics(
            @NonNull RankingViewHolder holder,
            @NonNull RankingItem item
    ) {
        Context context =
                holder.itemView.getContext();

        if (!item.hasAdditionalMetrics()) {

            holder.layoutAdditional.setVisibility(
                    View.GONE
            );

            holder.txtPrimaryMetricLabel.setText("");

            holder.txtPrimaryMetricValue.setText("");

            holder.txtSecondaryMetricLabel.setText("");

            holder.txtSecondaryMetricValue.setText("");

            return;
        }

        String primaryLabel;

        String secondaryLabel;

        int primaryColor;

        int secondaryColor;

        if (rankingType == RankingType.SERVICE) {

            primaryLabel =
                    "Tỷ trọng lịch hoàn thành";

            secondaryLabel =
                    "Tỷ trọng doanh thu";

            primaryColor =
                    ContextCompat.getColor(
                            context,
                            R.color.primary_dark
                    );

            secondaryColor =
                    ContextCompat.getColor(
                            context,
                            R.color.primary_dark
                    );

        } else {

            primaryLabel =
                    "Tỷ lệ hoàn thành";

            secondaryLabel =
                    "Tỷ lệ hủy lịch";

            primaryColor =
                    ContextCompat.getColor(
                            context,
                            R.color.status_completed
                    );

            secondaryColor =
                    ContextCompat.getColor(
                            context,
                            R.color.status_cancelled
                    );
        }

        holder.txtPrimaryMetricLabel.setText(
                primaryLabel
        );

        holder.txtPrimaryMetricValue.setText(
                formatPercentage(
                        item.getPrimaryMetric()
                )
        );

        holder.txtPrimaryMetricValue.setTextColor(
                primaryColor
        );

        holder.txtSecondaryMetricLabel.setText(
                secondaryLabel
        );

        holder.txtSecondaryMetricValue.setText(
                formatPercentage(
                        item.getSecondaryMetric()
                )
        );

        holder.txtSecondaryMetricValue.setTextColor(
                secondaryColor
        );

        holder.layoutAdditional.setVisibility(
                View.VISIBLE
        );
    }

    @NonNull
    public static String formatBookingCount(
            int count
    ) {
        NumberFormat numberFormat =
                NumberFormat.getIntegerInstance(
                        VIETNAM_LOCALE
                );

        return numberFormat.format(count)
                + " lịch";
    }

    @NonNull
    public static String formatNumber(
            long value
    ) {
        NumberFormat numberFormat =
                NumberFormat.getIntegerInstance(
                        VIETNAM_LOCALE
                );

        return numberFormat.format(value);
    }

    @NonNull
    public static String formatMoney(
            long amount
    ) {
        return formatNumber(amount)
                + " đ";
    }

    @NonNull
    public static String formatPercentage(
            @Nullable Double value
    ) {
        if (value == null
                || !isValidOptionalMetric(value)) {

            return "—";
        }

        NumberFormat numberFormat =
                NumberFormat.getNumberInstance(
                        VIETNAM_LOCALE
                );

        numberFormat.setMinimumFractionDigits(0);

        numberFormat.setMaximumFractionDigits(2);

        numberFormat.setGroupingUsed(false);

        return numberFormat.format(value)
                + "%";
    }

    private static boolean isValidOptionalMetric(
            @Nullable Double value
    ) {
        return value == null
                || (!Double.isNaN(value)
                && !Double.isInfinite(value)
                && value >= 0.0
                && value <= 100.0);
    }

    @NonNull
    private static String normalizeText(
            @Nullable String value
    ) {
        return value == null
                ? ""
                : value.trim();
    }

    @NonNull
    private static String displayText(
            @Nullable String value,
            @NonNull String fallback
    ) {
        String normalized =
                normalizeText(value);

        return normalized.isEmpty()
                ? fallback
                : normalized;
    }

    private static int dpToPx(
            @NonNull Context context,
            float dp
    ) {
        return Math.round(
                dp * context.getResources()
                        .getDisplayMetrics()
                        .density
        );
    }

    static final class RankingViewHolder
            extends RecyclerView.ViewHolder {

        private final MaterialCardView cardRankingBadge;

        private final TextView txtPosition;

        private final TextView txtName;

        private final TextView txtCode;

        private final TextView txtSubtitle;

        private final TextView txtStatus;

        private final View layoutTotalBookings;

        private final TextView txtTotalBookings;

        private final TextView txtBookingCount;

        private final TextView txtTotalValue;

        private final View layoutAdditional;

        private final TextView txtPrimaryMetricLabel;

        private final TextView txtPrimaryMetricValue;

        private final TextView txtSecondaryMetricLabel;

        private final TextView txtSecondaryMetricValue;

        private RankingViewHolder(
                @NonNull View itemView
        ) {
            super(itemView);

            cardRankingBadge =
                    itemView.findViewById(
                            R.id.cardAdminStatisticsRankingBadge
                    );

            txtPosition =
                    itemView.findViewById(
                            R.id.txtAdminStatisticsRankingPosition
                    );

            txtName =
                    itemView.findViewById(
                            R.id.txtAdminStatisticsRankingName
                    );

            txtCode =
                    itemView.findViewById(
                            R.id.txtAdminStatisticsRankingCode
                    );

            txtSubtitle =
                    itemView.findViewById(
                            R.id.txtAdminStatisticsRankingSubtitle
                    );

            txtStatus =
                    itemView.findViewById(
                            R.id.txtAdminStatisticsRankingStatus
                    );

            layoutTotalBookings =
                    itemView.findViewById(
                            R.id.layoutAdminStatisticsRankingTotalBookings
                    );

            txtTotalBookings =
                    itemView.findViewById(
                            R.id.txtAdminStatisticsRankingTotalBookings
                    );

            txtBookingCount =
                    itemView.findViewById(
                            R.id.txtAdminStatisticsRankingBookingCount
                    );

            txtTotalValue =
                    itemView.findViewById(
                            R.id.txtAdminStatisticsRankingTotalValue
                    );

            layoutAdditional =
                    itemView.findViewById(
                            R.id.layoutAdminStatisticsRankingAdditional
                    );

            txtPrimaryMetricLabel =
                    itemView.findViewById(
                            R.id.txtAdminStatisticsRankingPrimaryMetricLabel
                    );

            txtPrimaryMetricValue =
                    itemView.findViewById(
                            R.id.txtAdminStatisticsRankingPrimaryMetricValue
                    );

            txtSecondaryMetricLabel =
                    itemView.findViewById(
                            R.id.txtAdminStatisticsRankingSecondaryMetricLabel
                    );

            txtSecondaryMetricValue =
                    itemView.findViewById(
                            R.id.txtAdminStatisticsRankingSecondaryMetricValue
                    );
        }
    }
}