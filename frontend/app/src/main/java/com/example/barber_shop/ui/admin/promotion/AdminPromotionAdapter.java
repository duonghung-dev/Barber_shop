package com.example.barber_shop.ui.admin.promotion;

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
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.barber_shop.R;
import com.example.barber_shop.data.remote.dto.response.PromotionResponse;
import com.example.barber_shop.data.repository.AdminPromotionRemoteRepository;
import com.google.android.material.card.MaterialCardView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.TimeZone;

public final class AdminPromotionAdapter extends
        ListAdapter<PromotionResponse,
                AdminPromotionAdapter.PromotionViewHolder> {

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private static final TimeZone VIETNAM_TIME_ZONE =
            TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    private final OnPromotionClickListener clickListener;

    private boolean interactionEnabled = true;

    public interface OnPromotionClickListener {

        void onPromotionClick(
                @NonNull PromotionResponse promotion
        );
    }

    private static final DiffUtil.ItemCallback<PromotionResponse>
            DIFF_CALLBACK =
            new DiffUtil.ItemCallback<PromotionResponse>() {

                @Override
                public boolean areItemsTheSame(
                        @NonNull PromotionResponse oldItem,
                        @NonNull PromotionResponse newItem
                ) {
                    return AdminPromotionRemoteRepository.sameId(
                            oldItem.getId(),
                            newItem.getId()
                    );
                }

                @Override
                public boolean areContentsTheSame(
                        @NonNull PromotionResponse oldItem,
                        @NonNull PromotionResponse newItem
                ) {
                    return Objects.equals(
                            oldItem.getName(),
                            newItem.getName()
                    )
                            && Objects.equals(
                            oldItem.getDescription(),
                            newItem.getDescription()
                    )
                            && Objects.equals(
                            oldItem.getPromotionType(),
                            newItem.getPromotionType()
                    )
                            && oldItem.getDiscountPercent()
                            == newItem.getDiscountPercent()
                            && Objects.equals(
                            oldItem.getStartDate(),
                            newItem.getStartDate()
                    )
                            && Objects.equals(
                            oldItem.getEndDate(),
                            newItem.getEndDate()
                    )
                            && Objects.equals(
                            oldItem.getStatus(),
                            newItem.getStatus()
                    )
                            && oldItem.isSystem()
                            == newItem.isSystem()
                            && Objects.equals(
                            oldItem.getCreatedAt(),
                            newItem.getCreatedAt()
                    )
                            && Objects.equals(
                            oldItem.getUpdatedAt(),
                            newItem.getUpdatedAt()
                    );
                }
            };

    public AdminPromotionAdapter(
            @NonNull OnPromotionClickListener clickListener
    ) {
        super(DIFF_CALLBACK);

        this.clickListener =
                Objects.requireNonNull(clickListener);
    }

    @NonNull
    @Override
    public PromotionViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        View view =
                LayoutInflater.from(
                        parent.getContext()
                ).inflate(
                        R.layout.item_admin_promotion,
                        parent,
                        false
                );

        return new PromotionViewHolder(view);
    }

    @Override
    public void onBindViewHolder(
            @NonNull PromotionViewHolder holder,
            int position
    ) {
        PromotionResponse promotion =
                getItem(position);

        holder.bind(promotion);

        holder.itemView.setOnClickListener(
                v -> dispatchPromotionClick(holder)
        );

        holder.setInteractionEnabled(
                interactionEnabled
        );
    }

    private void dispatchPromotionClick(
            @NonNull PromotionViewHolder holder
    ) {
        if (!interactionEnabled) {
            return;
        }

        int position =
                holder.getBindingAdapterPosition();

        if (position == RecyclerView.NO_POSITION
                || position < 0
                || position >= getItemCount()) {

            return;
        }

        PromotionResponse promotion =
                getItem(position);

        if (!AdminPromotionRemoteRepository
                .isValidPromotion(promotion)) {

            return;
        }

        clickListener.onPromotionClick(
                promotion
        );
    }

    @Override
    public void onViewRecycled(
            @NonNull PromotionViewHolder holder
    ) {
        holder.itemView.setOnClickListener(null);

        holder.setInteractionEnabled(false);

        super.onViewRecycled(holder);
    }

    public void updatePromotions(
            @Nullable List<PromotionResponse> promotions
    ) {
        updatePromotions(
                promotions,
                null
        );
    }

    public void updatePromotions(
            @Nullable List<PromotionResponse> promotions,
            @Nullable Runnable commitCallback
    ) {
        List<PromotionResponse> newList =
                new ArrayList<>();

        if (promotions != null) {

            newList.addAll(promotions);
        }

        if (!AdminPromotionRemoteRepository
                .isValidPromotionList(newList)) {

            throw new IllegalArgumentException(
                    "Danh sách khuyến mãi không hợp lệ."
            );
        }

        submitList(
                newList,
                commitCallback
        );
    }

    public void clearPromotions() {

        submitList(
                Collections.emptyList()
        );
    }

    public void setInteractionEnabled(
            boolean enabled
    ) {
        if (interactionEnabled == enabled) {
            return;
        }

        interactionEnabled = enabled;

        if (getItemCount() > 0) {

            notifyItemRangeChanged(
                    0,
                    getItemCount()
            );
        }
    }

    public boolean isInteractionEnabled() {

        return interactionEnabled;
    }

    public boolean isEmpty() {

        return getItemCount() == 0;
    }

    public void refreshEffectiveStatuses() {

        if (getItemCount() > 0) {

            notifyItemRangeChanged(
                    0,
                    getItemCount()
            );
        }
    }

    public int getActiveCount() {

        int count = 0;

        for (PromotionResponse promotion
                : getCurrentList()) {

            if (PromotionResponse.STATUS_ACTIVE.equals(
                    promotion.getStatus()
            )) {

                count++;
            }
        }

        return count;
    }

    public int getInactiveCount() {

        int count = 0;

        for (PromotionResponse promotion
                : getCurrentList()) {

            if (PromotionResponse.STATUS_INACTIVE.equals(
                    promotion.getStatus()
            )) {

                count++;
            }
        }

        return count;
    }

    @NonNull
    public static String formatDiscountPercent(
            int discountPercent
    ) {
        if (!AdminPromotionRemoteRepository
                .isValidDiscountPercent(discountPercent)) {

            return "—%";
        }

        return String.format(
                VIETNAM_LOCALE,
                "%d%%",
                discountPercent
        );
    }

    @NonNull
    public static String formatDate(
            @Nullable String value
    ) {
        if (!AdminPromotionRemoteRepository
                .isValidDate(value)) {

            return "—";
        }

        return value.substring(8, 10)
                + "/"
                + value.substring(5, 7)
                + "/"
                + value.substring(0, 4);
    }

    @NonNull
    public static String formatDateTime(
            @Nullable String value
    ) {
        Long timestamp =
                AdminPromotionRemoteRepository
                        .parseTimestamp(value);

        if (timestamp == null) {

            return "—";
        }

        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        "dd/MM/yyyy HH:mm",
                        VIETNAM_LOCALE
                );

        formatter.setTimeZone(
                VIETNAM_TIME_ZONE
        );

        return formatter.format(
                new Date(timestamp)
        );
    }

    @NonNull
    public static String getSourceLabel(
            @NonNull PromotionResponse promotion
    ) {
        return promotion.isSystem()
                ? "Khuyến mãi hệ thống"
                : "Khuyến mãi do Admin tạo";
    }

    @NonNull
    public static String getPeriodLabel(
            @NonNull PromotionResponse promotion
    ) {
        if (promotion.isBirthdayDayPromotion()
                || promotion.isBirthMonthPromotion()) {

            return "Điều kiện áp dụng";
        }

        return "Thời gian áp dụng";
    }

    @NonNull
    public static String getPeriodText(
            @NonNull PromotionResponse promotion
    ) {
        if (promotion.isBirthdayDayPromotion()) {

            return "Ngày hẹn trùng ngày sinh nhật "
                    + "của khách hàng.";
        }

        if (promotion.isBirthMonthPromotion()) {

            return "Ngày hẹn trong tháng sinh, "
                    + "ngoại trừ ngày sinh nhật.";
        }

        if (promotion.isSeasonalPromotion()) {

            String error =
                    AdminPromotionRemoteRepository
                            .validateDateRange(
                                    promotion.getStartDate(),
                                    promotion.getEndDate()
                            );

            if (error != null) {

                return "Chưa xác định thời gian áp dụng";
            }

            return formatDate(
                    promotion.getStartDate()
            )
                    + " - "
                    + formatDate(
                    promotion.getEndDate()
            );
        }

        return "Chưa xác định";
    }

    public static int getStatusColorResource(
            @Nullable String status
    ) {
        if (PromotionResponse.STATUS_ACTIVE.equals(
                status
        )) {

            return R.color.status_completed;
        }

        return R.color.text_secondary;
    }

    public static int getEffectiveStatusColorResource(
            @Nullable String effectiveStatus
    ) {
        if (effectiveStatus == null) {

            return R.color.text_secondary;
        }

        switch (effectiveStatus) {

            case AdminPromotionRemoteRepository
                         .EFFECTIVE_ACTIVE:

                return R.color.status_completed;

            case AdminPromotionRemoteRepository
                         .EFFECTIVE_UPCOMING:

                return R.color.status_pending;

            case AdminPromotionRemoteRepository
                         .EFFECTIVE_EXPIRED:

                return R.color.status_cancelled;

            case AdminPromotionRemoteRepository
                         .EFFECTIVE_CONDITIONAL:

                return R.color.status_confirmed;

            case AdminPromotionRemoteRepository
                         .EFFECTIVE_INACTIVE:

            case AdminPromotionRemoteRepository
                         .EFFECTIVE_UNKNOWN:

            default:

                return R.color.text_secondary;
        }
    }

    @NonNull
    public static String getEffectiveStatusLabel(
            @Nullable String effectiveStatus
    ) {
        if (effectiveStatus == null) {

            return "Chưa xác định";
        }

        switch (effectiveStatus) {

            case AdminPromotionRemoteRepository
                         .EFFECTIVE_ACTIVE:

                return "Đang áp dụng";

            case AdminPromotionRemoteRepository
                         .EFFECTIVE_INACTIVE:

                return "Ngừng kích hoạt";

            case AdminPromotionRemoteRepository
                         .EFFECTIVE_UPCOMING:

                return "Sắp diễn ra";

            case AdminPromotionRemoteRepository
                         .EFFECTIVE_EXPIRED:

                return "Đã hết hạn";

            case AdminPromotionRemoteRepository
                         .EFFECTIVE_CONDITIONAL:

                return "Áp dụng theo ngày sinh";

            default:

                return "Chưa xác định";
        }
    }

    public static void bindStatusAppearance(
            @NonNull MaterialCardView card,
            @NonNull TextView textView,
            @NonNull String label,
            int colorResource
    ) {
        Context context =
                card.getContext();

        int textColor =
                ContextCompat.getColor(
                        context,
                        colorResource
                );

        int surfaceColor =
                ContextCompat.getColor(
                        context,
                        R.color.surface
                );

        int backgroundColor =
                ColorUtils.blendARGB(
                        surfaceColor,
                        textColor,
                        0.12f
                );

        textView.setText(label);

        textView.setTextColor(
                textColor
        );

        card.setCardBackgroundColor(
                backgroundColor
        );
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

    static final class PromotionViewHolder
            extends RecyclerView.ViewHolder {

        private final MaterialCardView cardDiscount;

        private final MaterialCardView cardStatus;

        private final MaterialCardView cardEffectiveStatus;

        private final TextView txtDiscountPercent;

        private final TextView txtName;

        private final TextView txtType;

        private final TextView txtSource;

        private final TextView txtStatus;

        private final TextView txtDescription;

        private final TextView txtPeriodLabel;

        private final TextView txtPeriod;

        private final TextView txtEffectiveStatus;

        private final TextView txtUpdatedAt;

        private final TextView txtViewDetail;

        private PromotionViewHolder(
                @NonNull View itemView
        ) {
            super(itemView);

            cardDiscount =
                    itemView.findViewById(
                            R.id.cardAdminPromotionDiscount
                    );

            cardStatus =
                    itemView.findViewById(
                            R.id.cardAdminPromotionStatus
                    );

            cardEffectiveStatus =
                    itemView.findViewById(
                            R.id.cardAdminPromotionEffectiveStatus
                    );

            txtDiscountPercent =
                    itemView.findViewById(
                            R.id.txtAdminPromotionDiscountPercent
                    );

            txtName =
                    itemView.findViewById(
                            R.id.txtAdminPromotionName
                    );

            txtType =
                    itemView.findViewById(
                            R.id.txtAdminPromotionType
                    );

            txtSource =
                    itemView.findViewById(
                            R.id.txtAdminPromotionSource
                    );

            txtStatus =
                    itemView.findViewById(
                            R.id.txtAdminPromotionStatus
                    );

            txtDescription =
                    itemView.findViewById(
                            R.id.txtAdminPromotionDescription
                    );

            txtPeriodLabel =
                    itemView.findViewById(
                            R.id.txtAdminPromotionPeriodLabel
                    );

            txtPeriod =
                    itemView.findViewById(
                            R.id.txtAdminPromotionPeriod
                    );

            txtEffectiveStatus =
                    itemView.findViewById(
                            R.id.txtAdminPromotionEffectiveStatus
                    );

            txtUpdatedAt =
                    itemView.findViewById(
                            R.id.txtAdminPromotionUpdatedAt
                    );

            txtViewDetail =
                    itemView.findViewById(
                            R.id.txtAdminPromotionViewDetail
                    );
        }

        private void bind(
                @NonNull PromotionResponse promotion
        ) {
            txtName.setText(
                    displayText(
                            promotion.getName(),
                            "Chưa có tên khuyến mãi"
                    )
            );

            txtType.setText(
                    AdminPromotionRemoteRepository
                            .getPromotionTypeLabel(
                                    promotion.getPromotionType()
                            )
            );

            txtSource.setText(
                    getSourceLabel(promotion)
            );

            bindDiscount(promotion);

            bindDescription(
                    promotion.getDescription()
            );

            bindActivationStatus(promotion);

            bindPeriod(promotion);

            bindEffectiveStatus(promotion);

            txtUpdatedAt.setText(
                    "Cập nhật: "
                            + formatDateTime(
                            promotion.getUpdatedAt()
                    )
            );

            txtViewDetail.setText(
                    "Xem chi tiết ›"
            );
        }

        private void bindDiscount(
                @NonNull PromotionResponse promotion
        ) {
            Context context =
                    itemView.getContext();

            txtDiscountPercent.setText(
                    formatDiscountPercent(
                            promotion.getDiscountPercent()
                    )
            );

            if (promotion.isActive()) {

                cardDiscount.setCardBackgroundColor(
                        ContextCompat.getColor(
                                context,
                                R.color.primary_light
                        )
                );

                txtDiscountPercent.setTextColor(
                        ContextCompat.getColor(
                                context,
                                R.color.primary_dark
                        )
                );

            } else {

                cardDiscount.setCardBackgroundColor(
                        ContextCompat.getColor(
                                context,
                                R.color.background
                        )
                );

                txtDiscountPercent.setTextColor(
                        ContextCompat.getColor(
                                context,
                                R.color.text_secondary
                        )
                );
            }
        }

        private void bindDescription(
                @Nullable String description
        ) {
            String normalized =
                    normalizeText(description);

            txtDescription.setText(
                    normalized
            );

            txtDescription.setVisibility(
                    normalized.isEmpty()
                            ? View.GONE
                            : View.VISIBLE
            );
        }

        private void bindActivationStatus(
                @NonNull PromotionResponse promotion
        ) {
            String status =
                    promotion.getStatus();

            String label =
                    AdminPromotionRemoteRepository
                            .getStatusLabel(status);

            bindStatusAppearance(
                    cardStatus,
                    txtStatus,
                    label,
                    getStatusColorResource(status)
            );
        }

        private void bindPeriod(
                @NonNull PromotionResponse promotion
        ) {
            txtPeriodLabel.setText(
                    getPeriodLabel(promotion)
            );

            txtPeriod.setText(
                    getPeriodText(promotion)
            );
        }

        private void bindEffectiveStatus(
                @NonNull PromotionResponse promotion
        ) {
            String effectiveStatus =
                    AdminPromotionRemoteRepository
                            .getEffectiveStatus(promotion);

            String label =
                    getEffectiveStatusLabel(
                            effectiveStatus
                    );

            int colorResource =
                    getEffectiveStatusColorResource(
                            effectiveStatus
                    );

            bindStatusAppearance(
                    cardEffectiveStatus,
                    txtEffectiveStatus,
                    label,
                    colorResource
            );
        }

        private void setInteractionEnabled(
                boolean enabled
        ) {
            itemView.setEnabled(enabled);

            itemView.setClickable(enabled);

            itemView.setFocusable(enabled);

            txtViewDetail.setEnabled(enabled);

            txtViewDetail.setAlpha(
                    enabled ? 1.0f : 0.5f
            );
        }
    }
}