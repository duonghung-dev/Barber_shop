
package com.example.barber_shop.ui.admin.branch;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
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
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.barber_shop.R;
import com.example.barber_shop.data.remote.dto.response.BranchResponse;
import com.google.android.material.card.MaterialCardView;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

public class AdminBranchAdapter extends
        ListAdapter<BranchResponse, AdminBranchAdapter.BranchViewHolder> {

    private static final int MAX_IMAGE_BYTES =
            5 * 1024 * 1024;

    private static final int MAX_IMAGE_DIMENSION = 8192;

    private static final int TARGET_IMAGE_SIZE = 256;

    private static final Handler MAIN_HANDLER =
            new Handler(Looper.getMainLooper());

    private static final OkHttpClient IMAGE_CLIENT =
            new OkHttpClient.Builder()
                    .connectTimeout(10, TimeUnit.SECONDS)
                    .readTimeout(15, TimeUnit.SECONDS)
                    .callTimeout(20, TimeUnit.SECONDS)
                    .build();

    private static final LruCache<String, Bitmap> IMAGE_CACHE =
            new LruCache<String, Bitmap>(4 * 1024 * 1024) {

                @Override
                protected int sizeOf(
                        @NonNull String key,
                        @NonNull Bitmap value
                ) {
                    return value.getByteCount();
                }
            };

    public interface OnBranchClickListener {

        void onBranchClick(
                @NonNull BranchResponse branch
        );
    }

    @Nullable
    private final OnBranchClickListener listener;

    private static final DiffUtil.ItemCallback<BranchResponse>
            DIFF_CALLBACK =
            new DiffUtil.ItemCallback<BranchResponse>() {

                @Override
                public boolean areItemsTheSame(
                        @NonNull BranchResponse oldItem,
                        @NonNull BranchResponse newItem
                ) {
                    return Objects.equals(
                            oldItem.getId(),
                            newItem.getId()
                    );
                }

                @Override
                public boolean areContentsTheSame(
                        @NonNull BranchResponse oldItem,
                        @NonNull BranchResponse newItem
                ) {
                    return Objects.equals(
                            oldItem.getId(),
                            newItem.getId()
                    )
                            && Objects.equals(
                            oldItem.getName(),
                            newItem.getName()
                    )
                            && Objects.equals(
                            oldItem.getAddress(),
                            newItem.getAddress()
                    )
                            && Objects.equals(
                            oldItem.getPhoneNumber(),
                            newItem.getPhoneNumber()
                    )
                            && Objects.equals(
                            oldItem.getOpeningTime(),
                            newItem.getOpeningTime()
                    )
                            && Objects.equals(
                            oldItem.getClosingTime(),
                            newItem.getClosingTime()
                    )
                            && Objects.equals(
                            oldItem.getImageUrl(),
                            newItem.getImageUrl()
                    )
                            && Objects.equals(
                            oldItem.getStatus(),
                            newItem.getStatus()
                    )
                            && Objects.equals(
                            oldItem.getUpdatedAt(),
                            newItem.getUpdatedAt()
                    );
                }
            };

    public AdminBranchAdapter(
            @Nullable OnBranchClickListener listener
    ) {
        super(DIFF_CALLBACK);

        this.listener = listener;
    }

    @NonNull
    @Override
    public BranchViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        View view = LayoutInflater
                .from(parent.getContext())
                .inflate(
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
        holder.bind(getItem(position));

        View.OnClickListener clickListener = view -> {

            int currentPosition =
                    holder.getBindingAdapterPosition();

            if (listener != null
                    && currentPosition
                    != RecyclerView.NO_POSITION) {

                listener.onBranchClick(
                        getItem(currentPosition)
                );
            }
        };

        holder.cardAdminBranchItem.setOnClickListener(
                clickListener
        );

        holder.txtAdminBranchViewDetail.setOnClickListener(
                clickListener
        );
    }

    @Override
    public void onViewRecycled(
            @NonNull BranchViewHolder holder
    ) {
        holder.cancelImageRequest();

        holder.showDefaultImage();

        holder.cardAdminBranchItem.setOnClickListener(null);

        holder.txtAdminBranchViewDetail.setOnClickListener(null);

        super.onViewRecycled(holder);
    }

    public void updateBranches(
            @Nullable List<BranchResponse> newBranches
    ) {
        List<BranchResponse> updatedList =
                new ArrayList<>();

        if (newBranches != null) {

            for (BranchResponse branch : newBranches) {

                if (branch != null) {
                    updatedList.add(branch);
                }
            }
        }

        submitList(updatedList);
    }

    public void clearBranches() {
        submitList(new ArrayList<>());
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
        private final TextView txtAdminBranchPhone;
        private final TextView txtAdminBranchRating;
        private final TextView txtAdminBranchViewDetail;

        @Nullable
        private Call imageCall;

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

            txtAdminBranchPhone = itemView.findViewById(
                    R.id.txtAdminBranchPhone
            );

            txtAdminBranchRating = itemView.findViewById(
                    R.id.txtAdminBranchRating
            );

            txtAdminBranchViewDetail = itemView.findViewById(
                    R.id.txtAdminBranchViewDetail
            );
        }

        public void bind(
                @NonNull BranchResponse branch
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

            txtAdminBranchCode.setVisibility(
                    View.GONE
            );

            txtAdminBranchAddress.setText(
                    getDisplayText(
                            branch.getAddress(),
                            "Chưa cập nhật địa chỉ"
                    )
            );

            txtAdminBranchWorkingHours.setText(
                    formatWorkingHours(
                            branch.getOpeningTime(),
                            branch.getClosingTime()
                    )
            );

            txtAdminBranchPhone.setText(
                    getDisplayText(
                            branch.getPhoneNumber(),
                            "Chưa cập nhật"
                    )
            );

            txtAdminBranchRating.setVisibility(
                    View.GONE
            );

            bindBranchStatus(
                    branch.getStatus()
            );

            bindBranchImage(
                    branch.getImageUrl()
            );
        }

        private void bindBranchStatus(
                @Nullable String status
        ) {
            Context context =
                    itemView.getContext();

            int surfaceColor = ContextCompat.getColor(
                    context,
                    R.color.surface
            );

            String statusText;
            int statusColor;

            if ("ACTIVE".equalsIgnoreCase(status)) {

                statusText = "Đang hoạt động";

                statusColor = ContextCompat.getColor(
                        context,
                        R.color.status_completed
                );

            } else if ("INACTIVE".equalsIgnoreCase(status)) {

                statusText = "Ngừng hoạt động";

                statusColor = ContextCompat.getColor(
                        context,
                        R.color.status_cancelled
                );

            } else {

                statusText = "Chưa xác định";

                statusColor = ContextCompat.getColor(
                        context,
                        R.color.primary_dark
                );
            }

            txtAdminBranchStatus.setText(
                    statusText
            );

            txtAdminBranchStatus.setTextColor(
                    statusColor
            );

            cardAdminBranchStatus.setCardBackgroundColor(
                    ColorUtils.blendARGB(
                            surfaceColor,
                            statusColor,
                            0.12f
                    )
            );
        }

        private void bindBranchImage(
                @Nullable String imageUrl
        ) {
            cancelImageRequest();

            showDefaultImage();

            if (isBlank(imageUrl)) {
                return;
            }

            String normalizedUrl =
                    imageUrl.trim();

            HttpUrl url =
                    HttpUrl.parse(normalizedUrl);

            if (url == null) {
                return;
            }

            String cacheKey =
                    url.toString();

            Bitmap cachedBitmap =
                    IMAGE_CACHE.get(cacheKey);

            if (cachedBitmap != null
                    && !cachedBitmap.isRecycled()) {

                showLoadedImage(cachedBitmap);

                return;
            }

            try {
                Request request =
                        new Request.Builder()
                                .url(url)
                                .get()
                                .build();

                imageCall = IMAGE_CLIENT.newCall(
                        request
                );

                imageCall.enqueue(
                        new Callback() {

                            @Override
                            public void onFailure(
                                    @NonNull Call call,
                                    @NonNull IOException exception
                            ) {
                                MAIN_HANDLER.post(() -> {

                                    if (imageCall != call) {
                                        return;
                                    }

                                    imageCall = null;

                                    showDefaultImage();
                                });
                            }

                            @Override
                            public void onResponse(
                                    @NonNull Call call,
                                    @NonNull Response response
                            ) {
                                Bitmap bitmap = null;

                                try (Response result = response) {

                                    if (result.isSuccessful()
                                            && !call.isCanceled()) {

                                        bitmap = decodeImage(
                                                result.body()
                                        );
                                    }

                                } catch (
                                        IOException
                                        | RuntimeException exception
                                ) {
                                    bitmap = null;
                                }

                                Bitmap loadedBitmap =
                                        bitmap;

                                if (loadedBitmap != null
                                        && !call.isCanceled()) {

                                    IMAGE_CACHE.put(
                                            cacheKey,
                                            loadedBitmap
                                    );
                                }

                                MAIN_HANDLER.post(() -> {

                                    if (imageCall != call
                                            || call.isCanceled()) {
                                        return;
                                    }

                                    imageCall = null;

                                    if (loadedBitmap == null) {

                                        showDefaultImage();

                                        return;
                                    }

                                    showLoadedImage(
                                            loadedBitmap
                                    );
                                });
                            }
                        }
                );

            } catch (RuntimeException exception) {

                cancelImageRequest();

                showDefaultImage();
            }
        }

        private void showDefaultImage() {

            int padding = Math.round(
                    16 * itemView.getResources()
                            .getDisplayMetrics().density
            );

            imgAdminBranch.setPadding(
                    padding,
                    padding,
                    padding,
                    padding
            );

            imgAdminBranch.setScaleType(
                    ImageView.ScaleType.FIT_CENTER
            );

            imgAdminBranch.setImageResource(
                    R.drawable.ic_guest_nav_branch
            );

            imgAdminBranch.setColorFilter(
                    ContextCompat.getColor(
                            itemView.getContext(),
                            R.color.primary
                    )
            );
        }

        private void showLoadedImage(
                @NonNull Bitmap bitmap
        ) {
            imgAdminBranch.clearColorFilter();

            imgAdminBranch.setImageTintList(null);

            imgAdminBranch.setPadding(
                    0,
                    0,
                    0,
                    0
            );

            imgAdminBranch.setScaleType(
                    ImageView.ScaleType.CENTER_CROP
            );

            imgAdminBranch.setImageBitmap(
                    bitmap
            );
        }

        private void cancelImageRequest() {

            Call currentCall =
                    imageCall;

            imageCall = null;

            if (currentCall != null) {
                currentCall.cancel();
            }
        }
    }

    @Nullable
    private static Bitmap decodeImage(
            @Nullable ResponseBody body
    ) throws IOException {

        if (body == null) {
            return null;
        }

        long contentLength =
                body.contentLength();

        if (contentLength > MAX_IMAGE_BYTES) {
            return null;
        }

        byte[] imageBytes;

        try (
                InputStream input = body.byteStream();
                ByteArrayOutputStream output =
                        new ByteArrayOutputStream()
        ) {
            byte[] buffer = new byte[8192];

            int bytesRead;
            int totalBytes = 0;

            while ((bytesRead = input.read(buffer)) != -1) {

                totalBytes += bytesRead;

                if (totalBytes > MAX_IMAGE_BYTES) {
                    return null;
                }

                output.write(
                        buffer,
                        0,
                        bytesRead
                );
            }

            imageBytes =
                    output.toByteArray();
        }

        BitmapFactory.Options bounds =
                new BitmapFactory.Options();

        bounds.inJustDecodeBounds = true;

        BitmapFactory.decodeByteArray(
                imageBytes,
                0,
                imageBytes.length,
                bounds
        );

        if (bounds.outWidth <= 0
                || bounds.outHeight <= 0
                || bounds.outWidth > MAX_IMAGE_DIMENSION
                || bounds.outHeight > MAX_IMAGE_DIMENSION) {

            return null;
        }

        int sampleSize = 1;

        while (
                Math.max(
                        bounds.outWidth,
                        bounds.outHeight
                ) / sampleSize > TARGET_IMAGE_SIZE * 2
        ) {
            sampleSize *= 2;
        }

        BitmapFactory.Options options =
                new BitmapFactory.Options();

        options.inSampleSize = sampleSize;

        options.inPreferredConfig =
                Bitmap.Config.ARGB_8888;

        return BitmapFactory.decodeByteArray(
                imageBytes,
                0,
                imageBytes.length,
                options
        );
    }

    @NonNull
    private static String formatWorkingHours(
            @Nullable String openingTime,
            @Nullable String closingTime
    ) {
        if (isBlank(openingTime)
                || isBlank(closingTime)) {

            return "Chưa cập nhật";
        }

        return formatTime(openingTime)
                + " - "
                + formatTime(closingTime);
    }

    @NonNull
    private static String formatTime(
            @NonNull String time
    ) {
        String value = time.trim();

        return value.length() >= 5
                ? value.substring(0, 5)
                : value;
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

    private static boolean isBlank(
            @Nullable String value
    ) {
        return value == null
                || value.trim().isEmpty();
    }
}
