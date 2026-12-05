package com.example.barber_shop.ui.admin.review;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.RatingBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import com.example.barber_shop.R;
import com.example.barber_shop.data.remote.dto.response.BarberResponse;
import com.example.barber_shop.data.remote.dto.response.BranchResponse;
import com.example.barber_shop.data.remote.dto.response.ReviewResponse;
import com.example.barber_shop.data.remote.dto.response.ServiceResponse;
import com.example.barber_shop.data.remote.dto.response.UserProfileResponse;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TimeZone;

public final class AdminReviewAdapter
        extends RecyclerView.Adapter<AdminReviewAdapter.ReviewViewHolder> {

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private static final TimeZone VIETNAM_TIME_ZONE =
            TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    public interface OnBookingClickListener {

        void onBookingClick(
                @NonNull ReviewResponse review
        );
    }

    public interface OnReviewClickListener {

        void onReviewClick(
                @NonNull ReviewResponse review
        );
    }

    private final List<ReviewResponse> reviews =
            new ArrayList<>();

    private final Map<String, String> customerNames =
            new HashMap<>();

    private final Map<String, String> customerPhones =
            new HashMap<>();

    private final Map<String, String> customerEmails =
            new HashMap<>();

    private final Map<String, String> branchNames =
            new HashMap<>();

    private final Map<String, String> barberNames =
            new HashMap<>();

    private final Map<String, String> serviceNames =
            new HashMap<>();

    @Nullable
    private final OnBookingClickListener bookingClickListener;

    @Nullable
    private final OnReviewClickListener reviewClickListener;

    private boolean interactionEnabled = true;

    public AdminReviewAdapter(
            @Nullable OnBookingClickListener bookingClickListener,
            @Nullable OnReviewClickListener reviewClickListener
    ) {
        this.bookingClickListener = bookingClickListener;

        this.reviewClickListener = reviewClickListener;
    }

    @NonNull
    @Override
    public ReviewViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        View itemView = LayoutInflater
                .from(parent.getContext())
                .inflate(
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
        ReviewResponse review =
                reviews.get(position);

        bindCustomerInformation(holder, review);

        bindReviewInformation(holder, review);

        bindRatingInformation(holder, review);

        bindReviewStatus(holder, review);

        bindModerationInformation(holder, review);

        bindClickListeners(holder);
    }

    @Override
    public int getItemCount() {

        return reviews.size();
    }

    @Override
    public void onViewRecycled(
            @NonNull ReviewViewHolder holder
    ) {
        holder.cardReview.setOnClickListener(null);

        holder.btnBookingDetail.setOnClickListener(null);

        holder.btnReviewDetail.setOnClickListener(null);

        super.onViewRecycled(holder);
    }

    public void updateReferenceData(
            @Nullable List<UserProfileResponse> customers,
            @Nullable List<BranchResponse> branches,
            @Nullable List<BarberResponse> barbers,
            @Nullable List<ServiceResponse> services
    ) {
        clearReferenceMaps();

        if (customers != null) {

            for (UserProfileResponse customer : customers) {

                if (customer == null
                        || !"CUSTOMER".equals(customer.getRole())) {

                    continue;
                }

                putReference(
                        customerNames,
                        customer.getId(),
                        customer.getFullName()
                );

                putReference(
                        customerPhones,
                        customer.getId(),
                        customer.getPhoneNumber()
                );

                putReference(
                        customerEmails,
                        customer.getId(),
                        customer.getEmail()
                );
            }
        }

        if (branches != null) {

            for (BranchResponse branch : branches) {

                if (branch == null) {
                    continue;
                }

                putReference(
                        branchNames,
                        branch.getId(),
                        branch.getName()
                );
            }
        }

        if (barbers != null) {

            for (BarberResponse barber : barbers) {

                if (barber == null) {
                    continue;
                }

                putReference(
                        barberNames,
                        barber.getId(),
                        barber.getName()
                );
            }
        }

        if (services != null) {

            for (ServiceResponse service : services) {

                if (service == null) {
                    continue;
                }

                putReference(
                        serviceNames,
                        service.getId(),
                        service.getName()
                );
            }
        }

        notifyDataSetChanged();
    }

    public void clearReferenceData() {

        clearReferenceMaps();

        notifyDataSetChanged();
    }

    private void clearReferenceMaps() {

        customerNames.clear();

        customerPhones.clear();

        customerEmails.clear();

        branchNames.clear();

        barberNames.clear();

        serviceNames.clear();
    }

    public void updateReviews(
            @Nullable List<ReviewResponse> newReviews
    ) {
        List<ReviewResponse> updatedReviews =
                new ArrayList<>();

        Set<String> reviewIds =
                new HashSet<>();

        if (newReviews != null) {

            for (ReviewResponse review : newReviews) {

                if (review == null
                        || !review.isValid()) {

                    continue;
                }

                String reviewId =
                        normalizeId(review.getId());

                if (reviewId == null
                        || !reviewIds.add(reviewId)) {

                    continue;
                }

                updatedReviews.add(review);
            }
        }

        List<ReviewResponse> oldReviews =
                new ArrayList<>(reviews);

        DiffUtil.DiffResult diffResult =
                DiffUtil.calculateDiff(
                        new DiffUtil.Callback() {

                            @Override
                            public int getOldListSize() {

                                return oldReviews.size();
                            }

                            @Override
                            public int getNewListSize() {

                                return updatedReviews.size();
                            }

                            @Override
                            public boolean areItemsTheSame(
                                    int oldItemPosition,
                                    int newItemPosition
                            ) {
                                ReviewResponse oldReview =
                                        oldReviews.get(
                                                oldItemPosition
                                        );

                                ReviewResponse newReview =
                                        updatedReviews.get(
                                                newItemPosition
                                        );

                                return oldReview.matchesId(
                                        newReview.getId()
                                );
                            }

                            @Override
                            public boolean areContentsTheSame(
                                    int oldItemPosition,
                                    int newItemPosition
                            ) {
                                return isSameContent(
                                        oldReviews.get(
                                                oldItemPosition
                                        ),
                                        updatedReviews.get(
                                                newItemPosition
                                        )
                                );
                            }
                        }
                );

        reviews.clear();

        reviews.addAll(updatedReviews);

        diffResult.dispatchUpdatesTo(this);
    }

    public void clearReviews() {

        updateReviews(null);
    }

    public void setInteractionEnabled(
            boolean enabled
    ) {
        if (interactionEnabled == enabled) {

            return;
        }

        interactionEnabled = enabled;

        notifyDataSetChanged();
    }

    private void bindCustomerInformation(
            @NonNull ReviewViewHolder holder,
            @NonNull ReviewResponse review
    ) {
        String customerName =
                resolveCustomerName(
                        review.getCustomerId()
                );

        holder.txtCustomerName.setText(
                customerName
        );

        holder.txtCustomerId.setText(
                "Mã KH: "
                        + displayText(
                        review.getCustomerId(),
                        "—"
                )
        );

        holder.txtAvatar.setText(
                getInitials(
                        customerNames.get(
                                normalizeId(
                                        review.getCustomerId()
                                )
                        )
                )
        );

        holder.txtCreatedAt.setText(
                formatDateTime(
                        review.getCreatedAtTimestamp()
                )
        );
    }

    private void bindReviewInformation(
            @NonNull ReviewViewHolder holder,
            @NonNull ReviewResponse review
    ) {
        holder.txtReviewId.setText(
                "Mã đánh giá: "
                        + displayText(
                        review.getId(),
                        "—"
                )
        );

        holder.txtBookingCode.setText(
                displayText(
                        review.getBookingId(),
                        "—"
                )
        );

        holder.txtBranchName.setText(
                resolveBranchName(
                        review.getBranchId()
                )
        );

        holder.txtBarberName.setText(
                resolveBarberName(
                        review.getBarberId()
                )
        );

        holder.txtServiceName.setText(
                resolveServiceName(
                        review.getServiceId()
                )
        );

        holder.txtComment.setText(
                review.getCommentDisplayText()
        );
    }

    private void bindRatingInformation(
            @NonNull ReviewViewHolder holder,
            @NonNull ReviewResponse review
    ) {
        holder.ratingBarber.setRating(
                review.getRating()
        );

        holder.txtBarberRating.setText(
                review.getRatingDisplayText()
        );

        holder.txtRatingLabel.setText(
                review.getRatingDisplayName()
        );

        holder.txtRatingLabel.setTextColor(
                getRatingColor(
                        holder.itemView.getContext(),
                        review.getRating()
                )
        );

        holder.txtRatingLabel.setVisibility(
                View.VISIBLE
        );

        holder.ratingService.setRating(0);

        holder.ratingService.setVisibility(
                View.GONE
        );

        holder.txtServiceRating.setText("");

        holder.txtServiceRating.setVisibility(
                View.GONE
        );
    }

    private void bindReviewStatus(
            @NonNull ReviewViewHolder holder,
            @NonNull ReviewResponse review
    ) {
        Context context =
                holder.itemView.getContext();

        int statusColor =
                getStatusColor(
                        context,
                        review.getStatus()
                );

        int surfaceColor =
                ContextCompat.getColor(
                        context,
                        R.color.surface
                );

        holder.txtStatus.setText(
                getStatusDisplayName(
                        review.getStatus()
                )
        );

        holder.txtStatus.setTextColor(
                statusColor
        );

        holder.cardStatus.setCardBackgroundColor(
                ColorUtils.blendARGB(
                        surfaceColor,
                        statusColor,
                        0.12f
                )
        );

        holder.cardStatus.setVisibility(
                View.VISIBLE
        );
    }

    private void bindModerationInformation(
            @NonNull ReviewViewHolder holder,
            @NonNull ReviewResponse review
    ) {
        if (!review.hasModerationInformation()) {

            holder.txtModerationReason.setText("");

            holder.txtModeratedAt.setText("");

            holder.txtModeratedBy.setText("");

            holder.cardModeration.setVisibility(
                    View.GONE
            );

            return;
        }

        holder.txtModerationReason.setText(
                displayText(
                        review.getModerationReason(),
                        "Không có lý do."
                )
        );

        holder.txtModeratedAt.setText(
                formatDateTime(
                        review.getModeratedAtTimestamp()
                )
        );

        holder.txtModeratedBy.setText(
                formatModerator(
                        review.getModeratedByUserId()
                )
        );

        holder.cardModeration.setVisibility(
                View.VISIBLE
        );
    }

    private void bindClickListeners(
            @NonNull ReviewViewHolder holder
    ) {
        boolean bookingEnabled =
                interactionEnabled
                        && bookingClickListener != null;

        boolean reviewEnabled =
                interactionEnabled
                        && reviewClickListener != null;

        View.OnClickListener bookingListener = view -> {

            if (!interactionEnabled
                    || bookingClickListener == null) {

                return;
            }

            ReviewResponse review =
                    getBoundReview(holder);

            if (review == null
                    || !ReviewResponse.isValidUuid(
                    review.getBookingId()
            )) {

                return;
            }

            bookingClickListener.onBookingClick(
                    review
            );
        };

        View.OnClickListener reviewListener = view -> {

            if (!interactionEnabled
                    || reviewClickListener == null) {

                return;
            }

            ReviewResponse review =
                    getBoundReview(holder);

            if (review == null) {

                return;
            }

            reviewClickListener.onReviewClick(
                    review
            );
        };

        holder.cardReview.setOnClickListener(
                reviewEnabled
                        ? reviewListener
                        : null
        );

        holder.cardReview.setClickable(
                reviewEnabled
        );

        holder.cardReview.setFocusable(
                reviewEnabled
        );

        holder.cardReview.setEnabled(
                bookingEnabled || reviewEnabled
        );

        holder.btnBookingDetail.setOnClickListener(
                bookingEnabled
                        ? bookingListener
                        : null
        );

        holder.btnBookingDetail.setEnabled(
                bookingEnabled
        );

        holder.btnReviewDetail.setVisibility(
                View.VISIBLE
        );

        holder.btnReviewDetail.setOnClickListener(
                reviewEnabled
                        ? reviewListener
                        : null
        );

        holder.btnReviewDetail.setEnabled(
                reviewEnabled
        );
    }

    @Nullable
    private ReviewResponse getBoundReview(
            @NonNull ReviewViewHolder holder
    ) {
        int position =
                holder.getBindingAdapterPosition();

        if (position == RecyclerView.NO_POSITION
                || position < 0
                || position >= reviews.size()) {

            return null;
        }

        return reviews.get(position);
    }

    private static void putReference(
            @NonNull Map<String, String> references,
            @Nullable String id,
            @Nullable String value
    ) {
        String normalizedId =
                normalizeId(id);

        String normalizedValue =
                normalize(value);

        if (normalizedId != null
                && normalizedValue != null) {

            references.put(
                    normalizedId,
                    normalizedValue
            );
        }
    }

    @NonNull
    public String resolveCustomerName(
            @Nullable String customerId
    ) {
        return resolveReference(
                customerNames,
                customerId,
                "Khách hàng chưa xác định",
                false
        );
    }

    @NonNull
    public String resolveCustomerPhone(
            @Nullable String customerId
    ) {
        return resolveReference(
                customerPhones,
                customerId,
                "Chưa xác định",
                false
        );
    }

    @NonNull
    public String resolveCustomerEmail(
            @Nullable String customerId
    ) {
        return resolveReference(
                customerEmails,
                customerId,
                "Chưa xác định",
                false
        );
    }

    @NonNull
    public String resolveBranchName(
            @Nullable String branchId
    ) {
        return resolveReference(
                branchNames,
                branchId,
                "Chưa xác định chi nhánh",
                true
        );
    }

    @NonNull
    public String resolveBarberName(
            @Nullable String barberId
    ) {
        return resolveReference(
                barberNames,
                barberId,
                "Chưa xác định Barber",
                true
        );
    }

    @NonNull
    public String resolveServiceName(
            @Nullable String serviceId
    ) {
        return resolveReference(
                serviceNames,
                serviceId,
                "Chưa xác định dịch vụ",
                true
        );
    }

    @NonNull
    private static String resolveReference(
            @NonNull Map<String, String> references,
            @Nullable String id,
            @NonNull String fallback,
            boolean showId
    ) {
        String normalizedId =
                normalizeId(id);

        if (normalizedId == null) {

            return fallback;
        }

        String value =
                normalize(
                        references.get(normalizedId)
                );

        if (value != null) {

            return value;
        }

        return showId
                ? "ID: " + normalizedId
                : fallback;
    }

    public boolean hasCustomerReference(
            @Nullable String customerId
    ) {
        return hasReference(
                customerNames,
                customerId
        );
    }

    public boolean hasBranchReference(
            @Nullable String branchId
    ) {
        return hasReference(
                branchNames,
                branchId
        );
    }

    public boolean hasBarberReference(
            @Nullable String barberId
    ) {
        return hasReference(
                barberNames,
                barberId
        );
    }

    public boolean hasServiceReference(
            @Nullable String serviceId
    ) {
        return hasReference(
                serviceNames,
                serviceId
        );
    }

    private static boolean hasReference(
            @NonNull Map<String, String> references,
            @Nullable String id
    ) {
        String normalizedId =
                normalizeId(id);

        return normalizedId != null
                && references.containsKey(
                normalizedId
        );
    }

    @NonNull
    public static String getStatusDisplayName(
            @Nullable String status
    ) {
        if (ReviewResponse.STATUS_VISIBLE.equals(status)) {

            return "Đang công khai";
        }

        if (ReviewResponse.STATUS_HIDDEN.equals(status)) {

            return "Đã bị ẩn";
        }

        return "Chưa xác định";
    }

    @NonNull
    public static String getStatusDescription(
            @Nullable String status
    ) {
        if (ReviewResponse.STATUS_VISIBLE.equals(status)) {

            return "Đánh giá đang được hiển thị công khai "
                    + "và được tính vào điểm đánh giá công khai.";
        }

        if (ReviewResponse.STATUS_HIDDEN.equals(status)) {

            return "Đánh giá đã bị ẩn khỏi danh sách công khai "
                    + "và không được tính vào điểm đánh giá công khai.";
        }

        return "Chưa xác định được trạng thái đánh giá.";
    }

    public static int getStatusColor(
            @NonNull Context context,
            @Nullable String status
    ) {
        int colorResource =
                R.color.text_secondary;

        if (ReviewResponse.STATUS_VISIBLE.equals(status)) {

            colorResource = R.color.success;

        } else if (
                ReviewResponse.STATUS_HIDDEN.equals(status)
        ) {

            colorResource = R.color.error;
        }

        return ContextCompat.getColor(
                context,
                colorResource
        );
    }

    public static int getRatingColor(
            @NonNull Context context,
            int rating
    ) {
        int colorResource =
                R.color.text_secondary;

        if (rating >= 4 && rating <= 5) {

            colorResource = R.color.success;

        } else if (rating == 3) {

            colorResource = R.color.status_pending;

        } else if (rating >= 1 && rating <= 2) {

            colorResource = R.color.error;
        }

        return ContextCompat.getColor(
                context,
                colorResource
        );
    }

    @NonNull
    public static String formatDateTime(
            @Nullable Long timestamp
    ) {
        if (timestamp == null) {

            return "Chưa xác định";
        }

        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        "HH:mm dd/MM/yyyy",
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
    public static String formatDate(
            @Nullable Long timestamp
    ) {
        if (timestamp == null) {

            return "Chưa xác định";
        }

        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        "dd/MM/yyyy",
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
    public static String formatModerator(
            @Nullable String moderatorId
    ) {
        String normalizedId =
                normalizeId(moderatorId);

        if (normalizedId == null) {

            return "Chưa xác định";
        }

        return "ID: " + normalizedId;
    }

    @NonNull
    public static String getInitials(
            @Nullable String fullName
    ) {
        String name =
                normalize(fullName);

        if (name == null) {

            return "KH";
        }

        String[] words =
                name.split("\\s+");

        String first =
                firstCharacter(words[0]);

        if (words.length == 1) {

            return first;
        }

        String last =
                firstCharacter(
                        words[words.length - 1]
                );

        return first + last;
    }

    @NonNull
    private static String firstCharacter(
            @NonNull String value
    ) {
        if (value.isEmpty()) {

            return "";
        }

        return new String(
                Character.toChars(
                        value.codePointAt(0)
                )
        ).toUpperCase(VIETNAM_LOCALE);
    }

    private static boolean isSameContent(
            @NonNull ReviewResponse first,
            @NonNull ReviewResponse second
    ) {
        return Objects.equals(
                first.getId(),
                second.getId()
        )
                && Objects.equals(
                first.getBookingId(),
                second.getBookingId()
        )
                && Objects.equals(
                first.getCustomerId(),
                second.getCustomerId()
        )
                && Objects.equals(
                first.getBarberId(),
                second.getBarberId()
        )
                && Objects.equals(
                first.getBranchId(),
                second.getBranchId()
        )
                && Objects.equals(
                first.getServiceId(),
                second.getServiceId()
        )
                && first.getRating()
                == second.getRating()
                && Objects.equals(
                first.getComment(),
                second.getComment()
        )
                && Objects.equals(
                first.getStatus(),
                second.getStatus()
        )
                && Objects.equals(
                first.getModerationReason(),
                second.getModerationReason()
        )
                && Objects.equals(
                first.getModeratedAt(),
                second.getModeratedAt()
        )
                && Objects.equals(
                first.getModeratedByUserId(),
                second.getModeratedByUserId()
        )
                && Objects.equals(
                first.getCreatedAt(),
                second.getCreatedAt()
        )
                && Objects.equals(
                first.getUpdatedAt(),
                second.getUpdatedAt()
        );
    }

    @NonNull
    public static String displayText(
            @Nullable String value,
            @NonNull String fallback
    ) {
        String normalized =
                normalize(value);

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

        String normalized =
                value.trim();

        return normalized.isEmpty()
                ? null
                : normalized;
    }

    @Nullable
    public static String normalizeId(
            @Nullable String value
    ) {
        String normalized =
                normalize(value);

        if (!ReviewResponse.isValidUuid(normalized)) {

            return null;
        }

        return normalized.toLowerCase(
                Locale.ROOT
        );
    }

    static final class ReviewViewHolder
            extends RecyclerView.ViewHolder {

        private final MaterialCardView cardReview;

        private final MaterialCardView cardStatus;

        private final MaterialCardView cardModeration;

        private final TextView txtAvatar;

        private final TextView txtCustomerName;

        private final TextView txtCustomerId;

        private final TextView txtCreatedAt;

        private final TextView txtBookingCode;

        private final TextView txtBranchName;

        private final TextView txtBarberName;

        private final TextView txtServiceName;

        private final TextView txtBarberRating;

        private final TextView txtServiceRating;

        private final TextView txtRatingLabel;

        private final TextView txtComment;

        private final TextView txtReviewId;

        private final TextView txtStatus;

        private final TextView txtModerationReason;

        private final TextView txtModeratedAt;

        private final TextView txtModeratedBy;

        private final RatingBar ratingBarber;

        private final RatingBar ratingService;

        private final MaterialButton btnBookingDetail;

        private final MaterialButton btnReviewDetail;

        private ReviewViewHolder(
                @NonNull View itemView
        ) {
            super(itemView);

            cardReview = itemView.findViewById(
                    R.id.cardAdminReviewItem
            );

            cardStatus = itemView.findViewById(
                    R.id.cardAdminReviewItemStatus
            );

            cardModeration = itemView.findViewById(
                    R.id.cardAdminReviewItemModeration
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

            txtBranchName = itemView.findViewById(
                    R.id.txtAdminReviewItemBranchName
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

            txtRatingLabel = itemView.findViewById(
                    R.id.txtAdminReviewItemRatingLabel
            );

            txtComment = itemView.findViewById(
                    R.id.txtAdminReviewItemComment
            );

            txtReviewId = itemView.findViewById(
                    R.id.txtAdminReviewItemReviewId
            );

            txtStatus = itemView.findViewById(
                    R.id.txtAdminReviewItemStatus
            );

            txtModerationReason = itemView.findViewById(
                    R.id.txtAdminReviewItemModerationReason
            );

            txtModeratedAt = itemView.findViewById(
                    R.id.txtAdminReviewItemModeratedAt
            );

            txtModeratedBy = itemView.findViewById(
                    R.id.txtAdminReviewItemModeratedBy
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

            btnReviewDetail = itemView.findViewById(
                    R.id.btnAdminReviewItemReviewDetail
            );
        }
    }
}