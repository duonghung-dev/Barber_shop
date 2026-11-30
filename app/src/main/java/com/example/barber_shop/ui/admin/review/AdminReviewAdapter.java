
package com.example.barber_shop.ui.admin.review;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.RatingBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import com.example.barber_shop.R;
import com.example.barber_shop.data.model.Booking;
import com.example.barber_shop.data.model.Review;
import com.example.barber_shop.data.model.User;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

public final class AdminReviewAdapter
        extends RecyclerView.Adapter<AdminReviewAdapter.ReviewViewHolder> {

    public interface OnBookingClickListener {
        void onBookingClick(@NonNull Review review);
    }

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private final List<ReviewItem> reviewItems =
            new ArrayList<>();

    @Nullable
    private final OnBookingClickListener clickListener;

    private boolean interactionEnabled = true;

    private static final class ReviewItem {

        private final Review review;
        private final String customerName;
        private final String barberName;
        private final String serviceName;

        private ReviewItem(
                @NonNull Review review,
                @NonNull String customerName,
                @NonNull String barberName,
                @NonNull String serviceName
        ) {
            this.review = review;
            this.customerName = customerName;
            this.barberName = barberName;
            this.serviceName = serviceName;
        }

        private boolean hasSameContent(
                @NonNull ReviewItem other
        ) {
            return Objects.equals(
                    review.getReviewId(),
                    other.review.getReviewId()
            ) && Objects.equals(
                    review.getBookingCode(),
                    other.review.getBookingCode()
            ) && Objects.equals(
                    review.getCustomerId(),
                    other.review.getCustomerId()
            ) && Objects.equals(
                    review.getBarberId(),
                    other.review.getBarberId()
            ) && Objects.equals(
                    review.getServiceId(),
                    other.review.getServiceId()
            ) && review.getBarberRating()
                    == other.review.getBarberRating()
                    && review.getServiceRating()
                    == other.review.getServiceRating()
                    && Objects.equals(
                    review.getComment(),
                    other.review.getComment()
            ) && review.getCreatedAtMillis()
                    == other.review.getCreatedAtMillis()
                    && Objects.equals(
                    customerName,
                    other.customerName
            ) && Objects.equals(
                    barberName,
                    other.barberName
            ) && Objects.equals(
                    serviceName,
                    other.serviceName
            );
        }
    }

    public AdminReviewAdapter(
            @Nullable OnBookingClickListener listener
    ) {
        this.clickListener = listener;
    }

    @NonNull
    @Override
    public ReviewViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        View itemView = LayoutInflater.from(
                parent.getContext()
        ).inflate(
                R.layout.item_admin_review,
                parent,
                false
        );

        return new ReviewViewHolder(itemView);
    }

    @Override
    public void onBindViewHolder(
            @NonNull ReviewViewHolder holder,
            int position
    ) {
        ReviewItem item = reviewItems.get(position);

        bindCustomerInformation(holder, item);
        bindReviewInformation(holder, item);
        bindRatingInformation(holder, item.review);
        bindClickListener(holder);
    }

    @Override
    public int getItemCount() {
        return reviewItems.size();
    }

    public void updateReviews(
            @NonNull List<Review> reviews,
            @Nullable List<User> customers,
            @Nullable List<Booking> bookings
    ) {
        Map<String, String> customerNames =
                new HashMap<>();

        Map<String, Booking> bookingReferences =
                new HashMap<>();

        if (customers != null) {
            for (User customer : customers) {
                if (customer == null || !customer.isCustomer()) {
                    continue;
                }

                String customerId = normalize(
                        customer.getUserId()
                );

                String customerName = normalize(
                        customer.getFullName()
                );

                if (customerId != null && customerName != null) {
                    customerNames.put(
                            customerId,
                            customerName
                    );
                }
            }
        }

        if (bookings != null) {
            for (Booking booking : bookings) {
                if (booking == null) {
                    continue;
                }

                String bookingCode = normalize(
                        booking.getBookingCode()
                );

                if (bookingCode != null) {
                    bookingReferences.put(
                            bookingCode,
                            booking
                    );
                }
            }
        }

        List<ReviewItem> updatedItems =
                new ArrayList<>();

        for (Review review : reviews) {
            if (review == null) {
                continue;
            }

            String customerName = customerNames.get(
                    review.getCustomerId()
            );

            if (customerName == null) {
                customerName = "Khách hàng";
            }

            String barberName = "Mã Barber: "
                    + review.getBarberId();

            String serviceName = "Mã dịch vụ: "
                    + review.getServiceId();

            Booking booking = bookingReferences.get(
                    review.getBookingCode()
            );

            if (booking != null
                    && review.getCustomerId().equals(
                    booking.getCustomerId()
            )) {
                if (review.getBarberId().equals(
                        booking.getBarberId()
                )) {
                    barberName = displayText(
                            booking.getBarberName(),
                            barberName
                    );
                }

                if (review.getServiceId().equals(
                        booking.getServiceId()
                )) {
                    serviceName = displayText(
                            booking.getServiceName(),
                            serviceName
                    );
                }
            }

            updatedItems.add(
                    new ReviewItem(
                            review,
                            customerName,
                            barberName,
                            serviceName
                    )
            );
        }

        List<ReviewItem> oldItems =
                new ArrayList<>(reviewItems);

        DiffUtil.DiffResult diffResult =
                DiffUtil.calculateDiff(
                        new DiffUtil.Callback() {

                            @Override
                            public int getOldListSize() {
                                return oldItems.size();
                            }

                            @Override
                            public int getNewListSize() {
                                return updatedItems.size();
                            }

                            @Override
                            public boolean areItemsTheSame(
                                    int oldItemPosition,
                                    int newItemPosition
                            ) {
                                return Objects.equals(
                                        oldItems.get(oldItemPosition)
                                                .review.getReviewId(),
                                        updatedItems.get(newItemPosition)
                                                .review.getReviewId()
                                );
                            }

                            @Override
                            public boolean areContentsTheSame(
                                    int oldItemPosition,
                                    int newItemPosition
                            ) {
                                return oldItems.get(oldItemPosition)
                                        .hasSameContent(
                                                updatedItems.get(newItemPosition)
                                        );
                            }
                        }
                );

        reviewItems.clear();
        reviewItems.addAll(updatedItems);

        diffResult.dispatchUpdatesTo(this);
    }

    public void clearReviews() {
        updateReviews(
                new ArrayList<>(),
                null,
                null
        );
    }

    public void setInteractionEnabled(boolean enabled) {
        if (interactionEnabled == enabled) {
            return;
        }

        interactionEnabled = enabled;
        notifyDataSetChanged();
    }

    private void bindCustomerInformation(
            @NonNull ReviewViewHolder holder,
            @NonNull ReviewItem item
    ) {
        holder.txtCustomerName.setText(
                item.customerName
        );

        holder.txtCustomerId.setText(
                "Mã KH: " + displayText(
                        item.review.getCustomerId(),
                        "—"
                )
        );

        holder.txtAvatar.setText(
                getInitials(item.customerName)
        );

        holder.txtCreatedAt.setText(
                formatCreatedAt(
                        item.review.getCreatedAtMillis()
                )
        );
    }

    private void bindReviewInformation(
            @NonNull ReviewViewHolder holder,
            @NonNull ReviewItem item
    ) {
        Review review = item.review;

        holder.txtBookingCode.setText(
                displayText(
                        review.getBookingCode(),
                        "—"
                )
        );

        holder.txtBarberName.setText(
                item.barberName
        );

        holder.txtServiceName.setText(
                item.serviceName
        );

        String comment = normalize(
                review.getComment()
        );

        holder.txtComment.setText(
                comment == null
                        ? "Khách hàng không để lại nhận xét."
                        : comment
        );

        holder.txtReviewId.setText(
                "Mã đánh giá: " + displayText(
                        review.getReviewId(),
                        "—"
                )
        );
    }

    private void bindRatingInformation(
            @NonNull ReviewViewHolder holder,
            @NonNull Review review
    ) {
        int barberRating = review.getBarberRating();
        int serviceRating = review.getServiceRating();

        holder.ratingBarber.setRating(
                barberRating
        );

        holder.ratingService.setRating(
                serviceRating
        );

        holder.txtBarberRating.setText(
                String.format(
                        VIETNAM_LOCALE,
                        "%d/5",
                        barberRating
                )
        );

        holder.txtServiceRating.setText(
                String.format(
                        VIETNAM_LOCALE,
                        "%d/5",
                        serviceRating
                )
        );
    }

    private void bindClickListener(
            @NonNull ReviewViewHolder holder
    ) {
        boolean clickable =
                interactionEnabled && clickListener != null;

        holder.cardReview.setEnabled(clickable);
        holder.cardReview.setClickable(clickable);
        holder.btnBookingDetail.setEnabled(clickable);

        View.OnClickListener listener = view -> {
            if (!interactionEnabled
                    || clickListener == null) {
                return;
            }

            int position =
                    holder.getBindingAdapterPosition();

            if (position == RecyclerView.NO_POSITION
                    || position >= reviewItems.size()) {
                return;
            }

            Review review = reviewItems.get(
                    position
            ).review;

            clickListener.onBookingClick(review);
        };

        holder.cardReview.setOnClickListener(
                clickable ? listener : null
        );

        holder.btnBookingDetail.setOnClickListener(
                clickable ? listener : null
        );
    }

    @NonNull
    private static String formatCreatedAt(
            long createdAtMillis
    ) {
        if (createdAtMillis <= 0L) {
            return "—";
        }

        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        "dd/MM/yyyy\nHH:mm",
                        VIETNAM_LOCALE
                );

        return formatter.format(
                new Date(createdAtMillis)
        );
    }

    @NonNull
    private static String getInitials(
            @Nullable String fullName
    ) {
        String name = normalize(fullName);

        if (name == null || "Khách hàng".equals(name)) {
            return "KH";
        }

        String[] words = name.split("\\s+");

        String first = words[0].substring(0, 1)
                .toUpperCase(VIETNAM_LOCALE);

        if (words.length == 1) {
            return first;
        }

        String lastWord = words[words.length - 1];

        String last = lastWord.substring(0, 1)
                .toUpperCase(VIETNAM_LOCALE);

        return first + last;
    }

    @NonNull
    private static String displayText(
            @Nullable String value,
            @NonNull String fallback
    ) {
        String normalized = normalize(value);

        return normalized == null
                ? fallback
                : normalized;
    }

    @Nullable
    private static String normalize(
            @Nullable String value
    ) {
        if (value == null) {
            return null;
        }

        String normalized = value.trim();

        return normalized.isEmpty()
                ? null
                : normalized;
    }

    static final class ReviewViewHolder
            extends RecyclerView.ViewHolder {

        private final MaterialCardView cardReview;

        private final TextView txtAvatar;
        private final TextView txtCustomerName;
        private final TextView txtCustomerId;
        private final TextView txtCreatedAt;
        private final TextView txtBookingCode;
        private final TextView txtBarberName;
        private final TextView txtServiceName;
        private final TextView txtBarberRating;
        private final TextView txtServiceRating;
        private final TextView txtComment;
        private final TextView txtReviewId;

        private final RatingBar ratingBarber;
        private final RatingBar ratingService;

        private final MaterialButton btnBookingDetail;

        private ReviewViewHolder(
                @NonNull View itemView
        ) {
            super(itemView);

            cardReview = itemView.findViewById(
                    R.id.cardAdminReviewItem
            );

            txtAvatar = itemView.findViewById(
                    R.id.txtAdminReviewItemAvatar
            );

            txtCustomerName = itemView.findViewById(
                    R.id.txtAdminReviewItemCustomerName
            );

            txtCustomerId = itemView.findViewById(
                    R.id.txtAdminReviewItemCustomerId
            );

            txtCreatedAt = itemView.findViewById(
                    R.id.txtAdminReviewItemCreatedAt
            );

            txtBookingCode = itemView.findViewById(
                    R.id.txtAdminReviewItemBookingCode
            );

            txtBarberName = itemView.findViewById(
                    R.id.txtAdminReviewItemBarberName
            );

            txtServiceName = itemView.findViewById(
                    R.id.txtAdminReviewItemServiceName
            );

            txtBarberRating = itemView.findViewById(
                    R.id.txtAdminReviewItemBarberRating
            );

            txtServiceRating = itemView.findViewById(
                    R.id.txtAdminReviewItemServiceRating
            );

            txtComment = itemView.findViewById(
                    R.id.txtAdminReviewItemComment
            );

            txtReviewId = itemView.findViewById(
                    R.id.txtAdminReviewItemReviewId
            );

            ratingBarber = itemView.findViewById(
                    R.id.ratingAdminReviewItemBarber
            );

            ratingService = itemView.findViewById(
                    R.id.ratingAdminReviewItemService
            );

            btnBookingDetail = itemView.findViewById(
                    R.id.btnAdminReviewItemBookingDetail
            );
        }
    }
}
