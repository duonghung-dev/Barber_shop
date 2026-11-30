package com.example.barber_shop.ui.barber.review;

import android.graphics.Typeface;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.RatingBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.barber_shop.R;
import com.example.barber_shop.data.remote.dto.response.ReviewResponse;
import com.google.android.material.card.MaterialCardView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Objects;
import java.util.TimeZone;

public class BarberReviewAdapter
        extends ListAdapter<
        ReviewResponse,
        BarberReviewAdapter.ReviewViewHolder> {

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private static final String VIETNAM_TIME_ZONE =
            "Asia/Ho_Chi_Minh";

    private static final String CUSTOMER_LABEL =
            "Khách hàng";

    private static final String CUSTOMER_AVATAR =
            "KH";

    private static final String NOT_AVAILABLE =
            "—";

    private final OnReviewClickListener listener;

    public interface OnReviewClickListener {

        void onReviewClick(
                @NonNull ReviewResponse review
        );
    }

    private static final DiffUtil.ItemCallback<ReviewResponse>
            DIFF_CALLBACK =
            new DiffUtil.ItemCallback<ReviewResponse>() {

                @Override
                public boolean areItemsTheSame(
                        @NonNull ReviewResponse oldItem,
                        @NonNull ReviewResponse newItem
                ) {
                    return oldItem.matchesId(
                            newItem.getId()
                    );
                }

                @Override
                public boolean areContentsTheSame(
                        @NonNull ReviewResponse oldItem,
                        @NonNull ReviewResponse newItem
                ) {
                    return Objects.equals(
                            oldItem.getId(),
                            newItem.getId()
                    )
                            && Objects.equals(
                            oldItem.getBookingId(),
                            newItem.getBookingId()
                    )
                            && Objects.equals(
                            oldItem.getCustomerId(),
                            newItem.getCustomerId()
                    )
                            && Objects.equals(
                            oldItem.getBarberId(),
                            newItem.getBarberId()
                    )
                            && Objects.equals(
                            oldItem.getBranchId(),
                            newItem.getBranchId()
                    )
                            && Objects.equals(
                            oldItem.getServiceId(),
                            newItem.getServiceId()
                    )
                            && oldItem.getRating()
                            == newItem.getRating()
                            && Objects.equals(
                            oldItem.getComment(),
                            newItem.getComment()
                    )
                            && Objects.equals(
                            oldItem.getStatus(),
                            newItem.getStatus()
                    )
                            && Objects.equals(
                            oldItem.getModerationReason(),
                            newItem.getModerationReason()
                    )
                            && Objects.equals(
                            oldItem.getModeratedAt(),
                            newItem.getModeratedAt()
                    )
                            && Objects.equals(
                            oldItem.getModeratedByUserId(),
                            newItem.getModeratedByUserId()
                    )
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

    public BarberReviewAdapter(
            @Nullable OnReviewClickListener listener
    ) {
        super(DIFF_CALLBACK);

        this.listener = listener;
    }

    @NonNull
    @Override
    public ReviewViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        View view =
                LayoutInflater.from(
                        parent.getContext()
                ).inflate(
                        R.layout.item_barber_review,
                        parent,
                        false
                );

        return new ReviewViewHolder(view);
    }

    @Override
    public void onBindViewHolder(
            @NonNull ReviewViewHolder holder,
            int position
    ) {
        ReviewResponse review =
                getItem(position);

        bindCustomerInformation(
                holder,
                review
        );

        bindReviewRating(
                holder,
                review
        );

        bindReviewStatus(
                holder,
                review
        );

        bindReviewComment(
                holder,
                review
        );

        bindBookingInformation(
                holder,
                review
        );

        bindContentDescription(
                holder,
                review
        );

        bindClickListener(
                holder,
                review
        );
    }

    private void bindCustomerInformation(
            @NonNull ReviewViewHolder holder,
            @NonNull ReviewResponse review
    ) {
        holder.txtBarberReviewItemAvatar.setText(
                CUSTOMER_AVATAR
        );

        holder.txtBarberReviewItemCustomerName.setText(
                CUSTOMER_LABEL
        );

        holder.txtBarberReviewItemCreatedAt.setText(
                formatReviewDate(
                        review.getCreatedAtTimestamp()
                )
        );
    }

    private void bindReviewRating(
            @NonNull ReviewViewHolder holder,
            @NonNull ReviewResponse review
    ) {
        boolean validRating =
                review.hasValidRating();

        holder.ratingBarBarberReviewItem.setRating(
                validRating
                        ? review.getRating()
                        : 0
        );

        holder.txtBarberReviewItemRatingValue.setText(
                validRating
                        ? review.getRatingDisplayText()
                        : NOT_AVAILABLE
        );
    }

    private void bindReviewStatus(
            @NonNull ReviewViewHolder holder,
            @NonNull ReviewResponse review
    ) {
        int statusColorResId;

        if (review.isVisible()) {

            statusColorResId =
                    R.color.success;

        } else if (review.isHidden()) {

            statusColorResId =
                    R.color.primary_dark;

        } else {

            statusColorResId =
                    R.color.text_secondary;
        }

        holder.txtBarberReviewItemStatus.setText(
                review.getStatusDisplayName()
        );

        holder.txtBarberReviewItemStatus.setTextColor(
                getColor(
                        holder,
                        statusColorResId
                )
        );

        holder.txtBarberReviewItemStatus.setTypeface(
                holder.txtBarberReviewItemStatus.getTypeface(),
                Typeface.BOLD
        );

        holder.txtBarberReviewItemStatus.setVisibility(
                View.VISIBLE
        );
    }

    private void bindReviewComment(
            @NonNull ReviewViewHolder holder,
            @NonNull ReviewResponse review
    ) {
        holder.txtBarberReviewItemContent.setText(
                review.getCommentDisplayText()
        );

        holder.txtBarberReviewItemContent.setTextColor(
                getColor(
                        holder,
                        R.color.text_secondary
                )
        );

        holder.txtBarberReviewItemContent.setTypeface(
                holder.txtBarberReviewItemContent.getTypeface(),
                review.hasComment()
                        ? Typeface.NORMAL
                        : Typeface.ITALIC
        );

        holder.txtBarberReviewItemContent.setVisibility(
                View.VISIBLE
        );
    }

    private void bindBookingInformation(
            @NonNull ReviewViewHolder holder,
            @NonNull ReviewResponse review
    ) {
        String bookingId =
                review.getBookingId();

        if (ReviewResponse.isValidUuid(
                bookingId
        )) {

            holder.layoutBarberReviewItemBooking.setVisibility(
                    View.VISIBLE
            );

            holder.txtBarberReviewItemBookingCode.setText(
                    bookingId
            );

        } else {

            holder.layoutBarberReviewItemBooking.setVisibility(
                    View.GONE
            );

            holder.txtBarberReviewItemBookingCode.setText(
                    ""
            );
        }
    }

    private void bindContentDescription(
            @NonNull ReviewViewHolder holder,
            @NonNull ReviewResponse review
    ) {
        StringBuilder description =
                new StringBuilder();

        description.append(
                CUSTOMER_LABEL
        );

        if (review.hasValidRating()) {

            description.append(
                    ". Đánh giá "
            );

            description.append(
                    review.getRating()
            );

            description.append(
                    " trên 5 sao"
            );
        }

        description.append(
                ". Trạng thái: "
        );

        description.append(
                review.getStatusDisplayName()
        );

        description.append(
                ". Thời điểm đánh giá: "
        );

        description.append(
                holder.txtBarberReviewItemCreatedAt.getText()
        );

        description.append(
                ". "
        );

        description.append(
                review.getCommentDisplayText()
        );

        if (review.hasValidBookingId()) {

            description.append(
                    ". Mã lịch hẹn: "
            );

            description.append(
                    review.getBookingId()
            );
        }

        if (listener != null) {

            description.append(
                    ". Xem chi tiết đánh giá."
            );
        }

        holder.cardBarberReviewItem.setContentDescription(
                description.toString()
        );
    }

    private void bindClickListener(
            @NonNull ReviewViewHolder holder,
            @NonNull ReviewResponse boundReview
    ) {
        holder.cardBarberReviewItem.setOnClickListener(
                listener == null
                        ? null
                        : view -> {

                    int adapterPosition =
                            holder.getBindingAdapterPosition();

                    if (adapterPosition ==
                        RecyclerView.NO_POSITION) {

                        return;
                    }

                    if (adapterPosition < 0
                        || adapterPosition
                           >= getItemCount()) {

                        return;
                    }

                    ReviewResponse selectedReview =
                            getItem(adapterPosition);

                    if (!selectedReview.matchesId(
                            boundReview.getId()
                    )) {

                        return;
                    }

                    if (!selectedReview.isValid()) {

                        return;
                    }

                    listener.onReviewClick(
                            selectedReview
                    );
                }
        );

        holder.cardBarberReviewItem.setClickable(
                listener != null
        );

        holder.cardBarberReviewItem.setFocusable(
                listener != null
        );
    }

    @NonNull
    private String formatReviewDate(
            @Nullable Long timestamp
    ) {
        if (timestamp == null) {

            return "Chưa có thời gian đánh giá";
        }

        SimpleDateFormat dateFormat =
                new SimpleDateFormat(
                        "dd/MM/yyyy • HH:mm",
                        VIETNAM_LOCALE
                );

        dateFormat.setTimeZone(
                TimeZone.getTimeZone(
                        VIETNAM_TIME_ZONE
                )
        );

        return dateFormat.format(
                new Date(timestamp)
        );
    }

    private int getColor(
            @NonNull ReviewViewHolder holder,
            int colorResId
    ) {
        return ContextCompat.getColor(
                holder.itemView.getContext(),
                colorResId
        );
    }

    @Override
    public void onViewRecycled(
            @NonNull ReviewViewHolder holder
    ) {
        holder.cardBarberReviewItem.setOnClickListener(
                null
        );

        holder.cardBarberReviewItem.setContentDescription(
                null
        );

        holder.cardBarberReviewItem.setClickable(
                false
        );

        holder.cardBarberReviewItem.setFocusable(
                false
        );

        super.onViewRecycled(holder);
    }

    static final class ReviewViewHolder
            extends RecyclerView.ViewHolder {

        private final MaterialCardView
                cardBarberReviewItem;

        private final TextView
                txtBarberReviewItemAvatar;

        private final TextView
                txtBarberReviewItemCustomerName;

        private final TextView
                txtBarberReviewItemCreatedAt;

        private final TextView
                txtBarberReviewItemStatus;

        private final TextView
                txtBarberReviewItemRatingValue;

        private final TextView
                txtBarberReviewItemContent;

        private final RatingBar
                ratingBarBarberReviewItem;

        private final View
                layoutBarberReviewItemBooking;

        private final TextView
                txtBarberReviewItemBookingCode;

        public ReviewViewHolder(
                @NonNull View itemView
        ) {
            super(itemView);

            cardBarberReviewItem =
                    itemView.findViewById(
                            R.id.cardBarberReviewItem
                    );

            txtBarberReviewItemAvatar =
                    itemView.findViewById(
                            R.id.txtBarberReviewItemAvatar
                    );

            txtBarberReviewItemCustomerName =
                    itemView.findViewById(
                            R.id.txtBarberReviewItemCustomerName
                    );

            txtBarberReviewItemCreatedAt =
                    itemView.findViewById(
                            R.id.txtBarberReviewItemCreatedAt
                    );

            txtBarberReviewItemStatus =
                    itemView.findViewById(
                            R.id.txtBarberReviewItemStatus
                    );

            txtBarberReviewItemRatingValue =
                    itemView.findViewById(
                            R.id.txtBarberReviewItemRatingValue
                    );

            txtBarberReviewItemContent =
                    itemView.findViewById(
                            R.id.txtBarberReviewItemContent
                    );

            ratingBarBarberReviewItem =
                    itemView.findViewById(
                            R.id.ratingBarBarberReviewItem
                    );

            layoutBarberReviewItemBooking =
                    itemView.findViewById(
                            R.id.layoutBarberReviewItemBooking
                    );

            txtBarberReviewItemBookingCode =
                    itemView.findViewById(
                            R.id.txtBarberReviewItemBookingCode
                    );
        }
    }
}