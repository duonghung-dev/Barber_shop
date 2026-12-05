
package com.example.barber_shop.ui.admin.service;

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
import com.example.barber_shop.data.remote.dto.response.ServiceResponse;
import com.google.android.material.card.MaterialCardView;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

public class AdminServiceAdapter extends
        ListAdapter<ServiceResponse,
                AdminServiceAdapter.ServiceViewHolder> {

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private static final int MAX_IMAGE_BYTES =
            5 * 1024 * 1024;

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

    public interface OnServiceClickListener {

        void onServiceClick(
                @NonNull ServiceResponse service
        );
    }

    private final OnServiceClickListener clickListener;

    private static final DiffUtil.ItemCallback<ServiceResponse>
            DIFF_CALLBACK =
            new DiffUtil.ItemCallback<ServiceResponse>() {

                @Override
                public boolean areItemsTheSame(
                        @NonNull ServiceResponse oldItem,
                        @NonNull ServiceResponse newItem
                ) {
                    return Objects.equals(
                            oldItem.getId(),
                            newItem.getId()
                    );
                }

                @Override
                public boolean areContentsTheSame(
                        @NonNull ServiceResponse oldItem,
                        @NonNull ServiceResponse newItem
                ) {
                    return Objects.equals(
                            oldItem.getName(),
                            newItem.getName()
                    )
                            && Objects.equals(
                            oldItem.getDescription(),
                            newItem.getDescription()
                    )
                            && oldItem.getDurationMinutes()
                            == newItem.getDurationMinutes()
                            && oldItem.getPrice()
                            == newItem.getPrice()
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

    public AdminServiceAdapter(
            @NonNull OnServiceClickListener clickListener
    ) {
        super(DIFF_CALLBACK);

        this.clickListener = clickListener;
    }

    @NonNull
    @Override
    public ServiceViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        View view = LayoutInflater
                .from(parent.getContext())
                .inflate(
                        R.layout.item_admin_service,
                        parent,
                        false
                );

        return new ServiceViewHolder(view);
    }

    @Override
    public void onBindViewHolder(
            @NonNull ServiceViewHolder holder,
            int position
    ) {
        holder.bind(
                getItem(position)
        );

        View.OnClickListener listener = v -> {

            int currentPosition =
                    holder.getBindingAdapterPosition();

            if (currentPosition
                    != RecyclerView.NO_POSITION) {

                clickListener.onServiceClick(
                        getItem(currentPosition)
                );
            }
        };

        holder.itemView.setOnClickListener(
                listener
        );

        holder.txtAdminServiceViewDetail
                .setOnClickListener(listener);
    }

    @Override
    public void onViewRecycled(
            @NonNull ServiceViewHolder holder
    ) {
        holder.cancelImageRequest();

        holder.showDefaultImage();

        holder.itemView.setOnClickListener(null);

        holder.txtAdminServiceViewDetail
                .setOnClickListener(null);

        super.onViewRecycled(holder);
    }

    public void updateServices(
            @Nullable List<ServiceResponse> services
    ) {
        List<ServiceResponse> newList =
                new ArrayList<>();

        if (services != null) {

            for (ServiceResponse service : services) {

                if (service != null) {

                    newList.add(service);
                }
            }
        }

        submitList(newList);
    }

    public void clearServices() {

        submitList(null);
    }

    public static class ServiceViewHolder
            extends RecyclerView.ViewHolder {

        private final MaterialCardView
                cardAdminServiceStatus;

        private final ImageView imgAdminService;

        private final TextView txtAdminServiceName;
        private final TextView txtAdminServiceCode;
        private final TextView txtAdminServiceStatus;
        private final TextView txtAdminServiceCategory;
        private final TextView txtAdminServiceDescription;
        private final TextView txtAdminServiceDuration;
        private final TextView txtAdminServicePrice;
        private final TextView txtAdminServiceViewDetail;

        @Nullable
        private Call imageCall;

        public ServiceViewHolder(
                @NonNull View itemView
        ) {
            super(itemView);

            cardAdminServiceStatus =
                    itemView.findViewById(
                            R.id.cardAdminServiceStatus
                    );

            imgAdminService =
                    itemView.findViewById(
                            R.id.imgAdminService
                    );

            txtAdminServiceName =
                    itemView.findViewById(
                            R.id.txtAdminServiceName
                    );

            txtAdminServiceCode =
                    itemView.findViewById(
                            R.id.txtAdminServiceCode
                    );

            txtAdminServiceStatus =
                    itemView.findViewById(
                            R.id.txtAdminServiceStatus
                    );

            txtAdminServiceCategory =
                    itemView.findViewById(
                            R.id.txtAdminServiceCategory
                    );

            txtAdminServiceDescription =
                    itemView.findViewById(
                            R.id.txtAdminServiceDescription
                    );

            txtAdminServiceDuration =
                    itemView.findViewById(
                            R.id.txtAdminServiceDuration
                    );

            txtAdminServicePrice =
                    itemView.findViewById(
                            R.id.txtAdminServicePrice
                    );

            txtAdminServiceViewDetail =
                    itemView.findViewById(
                            R.id.txtAdminServiceViewDetail
                    );
        }

        private void bind(
                @NonNull ServiceResponse service
        ) {
            txtAdminServiceName.setText(
                    displayText(
                            service.getName(),
                            "Chưa có tên dịch vụ"
                    )
            );

            txtAdminServiceCode.setText(
                    "Mã dịch vụ: "
                            + displayText(
                            service.getId(),
                            "—"
                    )
            );

            txtAdminServiceCode.setVisibility(
                    View.GONE
            );

            txtAdminServiceCategory.setVisibility(
                    View.GONE
            );

            bindDescription(
                    service.getDescription()
            );

            bindDuration(
                    service.getDurationMinutes()
            );

            bindPrice(
                    service.getPrice()
            );

            bindStatus(
                    service.getStatus()
            );

            imgAdminService.setContentDescription(
                    "Hình ảnh dịch vụ "
                            + displayText(
                            service.getName(),
                            ""
                    )
            );

            bindImage(
                    service.getImageUrl()
            );
        }

        private void bindDescription(
                @Nullable String description
        ) {
            String value =
                    description == null
                            ? ""
                            : description.trim();

            txtAdminServiceDescription.setText(
                    value
            );

            txtAdminServiceDescription.setVisibility(
                    value.isEmpty()
                            ? View.GONE
                            : View.VISIBLE
            );
        }

        private void bindDuration(
                int durationMinutes
        ) {
            if (durationMinutes <= 0) {

                txtAdminServiceDuration.setText(
                        "Chưa cập nhật"
                );

                return;
            }

            txtAdminServiceDuration.setText(
                    String.format(
                            VIETNAM_LOCALE,
                            "%d phút",
                            durationMinutes
                    )
            );
        }

        private void bindPrice(
                long price
        ) {
            if (price < 0) {

                txtAdminServicePrice.setText(
                        "Chưa cập nhật"
                );

                return;
            }

            NumberFormat formatter =
                    NumberFormat.getIntegerInstance(
                            VIETNAM_LOCALE
                    );

            txtAdminServicePrice.setText(
                    formatter.format(price) + "đ"
            );
        }

        private void bindStatus(
                @Nullable String status
        ) {
            Context context =
                    itemView.getContext();

            String label;

            int statusColor;

            if ("ACTIVE".equalsIgnoreCase(status)) {

                label = "Đang hoạt động";

                statusColor = ContextCompat.getColor(
                        context,
                        R.color.status_completed
                );

            } else if ("INACTIVE".equalsIgnoreCase(status)) {

                label = "Ngừng hoạt động";

                statusColor = ContextCompat.getColor(
                        context,
                        R.color.status_cancelled
                );

            } else {

                label = "Chưa xác định";

                statusColor = ContextCompat.getColor(
                        context,
                        R.color.text_secondary
                );
            }

            int surfaceColor =
                    ContextCompat.getColor(
                            context,
                            R.color.surface
                    );

            txtAdminServiceStatus.setText(
                    label
            );

            txtAdminServiceStatus.setTextColor(
                    statusColor
            );

            cardAdminServiceStatus.setCardBackgroundColor(
                    ColorUtils.blendARGB(
                            surfaceColor,
                            statusColor,
                            0.12f
                    )
            );
        }

        private void bindImage(
                @Nullable String imageUrl
        ) {
            cancelImageRequest();

            showDefaultImage();

            if (isBlank(imageUrl)) {

                return;
            }

            HttpUrl url =
                    HttpUrl.parse(
                            imageUrl.trim()
                    );

            if (url == null) {

                return;
            }

            String cacheKey =
                    url.toString();

            Bitmap cachedBitmap =
                    IMAGE_CACHE.get(cacheKey);

            if (cachedBitmap != null
                    && !cachedBitmap.isRecycled()) {

                showLoadedImage(
                        cachedBitmap
                );

                return;
            }

            try {

                Request request =
                        new Request.Builder()
                                .url(url)
                                .get()
                                .build();

                imageCall =
                        IMAGE_CLIENT.newCall(request);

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

                                    } else {

                                        showLoadedImage(
                                                loadedBitmap
                                        );
                                    }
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
                    17 * itemView.getResources()
                            .getDisplayMetrics().density
            );

            imgAdminService.setPadding(
                    padding,
                    padding,
                    padding,
                    padding
            );

            imgAdminService.setScaleType(
                    ImageView.ScaleType.FIT_CENTER
            );

            imgAdminService.setImageTintList(null);

            imgAdminService.setImageResource(
                    R.drawable.ic_splash_scissors
            );

            imgAdminService.setColorFilter(
                    ContextCompat.getColor(
                            itemView.getContext(),
                            R.color.primary
                    )
            );
        }

        private void showLoadedImage(
                @NonNull Bitmap bitmap
        ) {
            imgAdminService.clearColorFilter();

            imgAdminService.setImageTintList(null);

            imgAdminService.setPadding(
                    0,
                    0,
                    0,
                    0
            );

            imgAdminService.setScaleType(
                    ImageView.ScaleType.CENTER_CROP
            );

            imgAdminService.setImageBitmap(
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

        if (body == null
                || body.contentLength() > MAX_IMAGE_BYTES) {

            return null;
        }

        byte[] imageBytes;

        try (
                InputStream input = body.byteStream();

                ByteArrayOutputStream output =
                        new ByteArrayOutputStream()
        ) {
            byte[] buffer =
                    new byte[8192];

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
                || bounds.outWidth > 8192
                || bounds.outHeight > 8192) {

            return null;
        }

        int sampleSize = 1;

        while (
                Math.max(
                        bounds.outWidth,
                        bounds.outHeight
                ) / sampleSize > 512
        ) {

            sampleSize *= 2;
        }

        BitmapFactory.Options options =
                new BitmapFactory.Options();

        options.inSampleSize =
                sampleSize;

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
    private static String displayText(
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
