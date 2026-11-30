package com.example.barber_shop.ui.customer.barber;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.RatingBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.barber_shop.R;
import com.example.barber_shop.data.remote.dto.response.PublicReviewResponse;

import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Objects;
import java.util.TimeZone;

public class CustomerBarberReviewAdapter
        extends ListAdapter<
        PublicReviewResponse,
        CustomerBarberReviewAdapter.ReviewViewHolder> {

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private static final TimeZone VIETNAM_TIME_ZONE =
            TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    private static final String[] DATE_PATTERNS = {
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ssXXX"
    };

    private static final DiffUtil.ItemCallback<PublicReviewResponse>
            DIFF_CALLBACK =
            new DiffUtil.ItemCallback<PublicReviewResponse>() {

                @Override
                public boolean areItemsTheSame(
                        @NonNull PublicReviewResponse oldItem,
                        @NonNull PublicReviewResponse newItem
                ) {

                    return Objects.equals(
                            oldItem.getId(),
                            newItem.getId()
                    );
                }

                @Override
                public boolean areContentsTheSame(
                        @NonNull PublicReviewResponse oldItem,
                        @NonNull PublicReviewResponse newItem
                ) {

                    return Objects.equals(
                            oldItem.getBarberId(),
                            newItem.getBarberId()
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
                            oldItem.getCreatedAt(),
                            newItem.getCreatedAt()
                    );
                }
            };

    public CustomerBarberReviewAdapter() {

        super(DIFF_CALLBACK);
    }

    @NonNull
    @Override
    public ReviewViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {

        View view = LayoutInflater
                .from(parent.getContext())
                .inflate(
                        R.layout.item_customer_barber_review,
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

        PublicReviewResponse review =
                getItem(position);

        bindReviewRating(
                holder,
                review
        );

        bindReviewDate(
                holder,
                review
        );

        bindReviewComment(
                holder,
                review
        );
    }

    private void bindReviewRating(
            @NonNull ReviewViewHolder holder,
            @NonNull PublicReviewResponse review
    ) {

        if (!review.isValidRating()) {

            holder.ratingBarCustomerBarberReview
                    .setRating(0);

            holder.txtCustomerBarberReviewRatingValue
                    .setText("—");

            return;
        }

        int rating =
                review.getRating();

        holder.ratingBarCustomerBarberReview
                .setRating(rating);

        holder.txtCustomerBarberReviewRatingValue
                .setText(
                        String.format(
                                VIETNAM_LOCALE,
                                "%d/5",
                                rating
                        )
                );

        holder.txtCustomerBarberReviewRatingValue
                .setContentDescription(
                        "Đánh giá "
                                + rating
                                + " trên 5 sao"
                );
    }

    private void bindReviewDate(
            @NonNull ReviewViewHolder holder,
            @NonNull PublicReviewResponse review
    ) {

        holder.txtCustomerBarberReviewCreatedAt
                .setText(
                        formatReviewDate(
                                review.getCreatedAt()
                        )
                );
    }

    private void bindReviewComment(
            @NonNull ReviewViewHolder holder,
            @NonNull PublicReviewResponse review
    ) {

        if (review.hasComment()) {

            holder.txtCustomerBarberReviewComment
                    .setText(
                            review.getComment().trim()
                    );

            holder.txtCustomerBarberReviewComment
                    .setVisibility(View.VISIBLE);

            holder.txtCustomerBarberReviewNoComment
                    .setVisibility(View.GONE);

        } else {

            holder.txtCustomerBarberReviewComment
                    .setText("");

            holder.txtCustomerBarberReviewComment
                    .setVisibility(View.GONE);

            holder.txtCustomerBarberReviewNoComment
                    .setVisibility(View.VISIBLE);
        }
    }

    @NonNull
    private String formatReviewDate(
            String createdAt
    ) {

        if (createdAt == null
                || createdAt.trim().isEmpty()) {

            return "Chưa có thời gian đánh giá";
        }

        String normalizedDate =
                createdAt.trim();

        Date parsedDate =
                parseReviewDate(normalizedDate);

        if (parsedDate == null) {

            return "Thời gian đánh giá không xác định";
        }

        SimpleDateFormat displayFormat =
                new SimpleDateFormat(
                        "dd/MM/yyyy",
                        VIETNAM_LOCALE
                );

        displayFormat.setTimeZone(
                VIETNAM_TIME_ZONE
        );

        return displayFormat.format(
                parsedDate
        );
    }

    private Date parseReviewDate(
            @NonNull String createdAt
    ) {

        for (String pattern : DATE_PATTERNS) {

            SimpleDateFormat inputFormat =
                    new SimpleDateFormat(
                            pattern,
                            Locale.US
                    );

            inputFormat.setLenient(false);

            inputFormat.setTimeZone(
                    TimeZone.getTimeZone("UTC")
            );

            ParsePosition parsePosition =
                    new ParsePosition(0);

            Date parsedDate =
                    inputFormat.parse(
                            createdAt,
                            parsePosition
                    );

            if (parsedDate != null
                    && parsePosition.getIndex()
                    == createdAt.length()) {

                return parsedDate;
            }
        }

        return null;
    }

    static class ReviewViewHolder
            extends RecyclerView.ViewHolder {

        private final TextView
                txtCustomerBarberReviewCreatedAt;

        private final RatingBar
                ratingBarCustomerBarberReview;

        private final TextView
                txtCustomerBarberReviewRatingValue;

        private final TextView
                txtCustomerBarberReviewComment;

        private final TextView
                txtCustomerBarberReviewNoComment;

        ReviewViewHolder(
                @NonNull View itemView
        ) {

            super(itemView);

            txtCustomerBarberReviewCreatedAt =
                    itemView.findViewById(
                            R.id.txtCustomerBarberReviewCreatedAt
                    );

            ratingBarCustomerBarberReview =
                    itemView.findViewById(
                            R.id.ratingBarCustomerBarberReview
                    );

            txtCustomerBarberReviewRatingValue =
                    itemView.findViewById(
                            R.id.txtCustomerBarberReviewRatingValue
                    );

            txtCustomerBarberReviewComment =
                    itemView.findViewById(
                            R.id.txtCustomerBarberReviewComment
                    );

            txtCustomerBarberReviewNoComment =
                    itemView.findViewById(
                            R.id.txtCustomerBarberReviewNoComment
                    );
        }
    }
}