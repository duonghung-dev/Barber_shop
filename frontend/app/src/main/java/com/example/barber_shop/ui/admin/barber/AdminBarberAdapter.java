
package com.example.barber_shop.ui.admin.barber;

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
import com.example.barber_shop.data.remote.dto.response.BarberResponse;
import com.example.barber_shop.data.remote.dto.response.BranchResponse;
import com.google.android.material.card.MaterialCardView;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

public class AdminBarberAdapter extends
        ListAdapter<AdminBarberAdapter.BarberRow,
                AdminBarberAdapter.BarberViewHolder> {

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

    public interface OnBarberClickListener {

        void onBarberClick(
                @NonNull BarberResponse barber
        );
    }

    public static final class BarberRow {

        private final BarberResponse barber;

        private final String branchLabel;

        private BarberRow(
                @NonNull BarberResponse barber,
                @NonNull String branchLabel
        ) {
            this.barber = barber;
            this.branchLabel = branchLabel;
        }
    }

    private final List<BarberResponse> barberList =
            new ArrayList<>();

    private final Map<String, String> branchNameMap =
            new HashMap<>();

    @Nullable
    private final OnBarberClickListener listener;

    private static final DiffUtil.ItemCallback<BarberRow>
            DIFF_CALLBACK =
            new DiffUtil.ItemCallback<BarberRow>() {

                @Override
                public boolean areItemsTheSame(
                        @NonNull BarberRow oldItem,
                        @NonNull BarberRow newItem
                ) {
                    return Objects.equals(
                            oldItem.barber.getId(),
                            newItem.barber.getId()
                    );
                }

                @Override
                public boolean areContentsTheSame(
                        @NonNull BarberRow oldItem,
                        @NonNull BarberRow newItem
                ) {
                    BarberResponse oldBarber =
                            oldItem.barber;

                    BarberResponse newBarber =
                            newItem.barber;

                    return Objects.equals(
                            oldBarber.getName(),
                            newBarber.getName()
                    )
                            && Objects.equals(
                            oldBarber.getBranchId(),
                            newBarber.getBranchId()
                    )
                            && Objects.equals(
                            oldItem.branchLabel,
                            newItem.branchLabel
                    )
                            && Objects.equals(
                            oldBarber.getStatus(),
                            newBarber.getStatus()
                    )
                            && Objects.equals(
                            oldBarber.getUserId(),
                            newBarber.getUserId()
                    )
                            && Objects.equals(
                            oldBarber.getImageUrl(),
                            newBarber.getImageUrl()
                    )
                            && Objects.equals(
                            oldBarber.getServiceIds(),
                            newBarber.getServiceIds()
                    )
                            && Objects.equals(
                            oldBarber.getUpdatedAt(),
                            newBarber.getUpdatedAt()
                    )
                            && oldBarber.getExperienceYears()
                            == newBarber.getExperienceYears();
                }
            };

    public AdminBarberAdapter(
            @Nullable OnBarberClickListener listener
    ) {
        super(DIFF_CALLBACK);

        this.listener = listener;
    }

    @NonNull
    @Override
    public BarberViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        View view = LayoutInflater
                .from(parent.getContext())
                .inflate(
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
        holder.bind(getItem(position));

        View.OnClickListener clickListener = view -> {

            int currentPosition =
                    holder.getBindingAdapterPosition();

            if (listener != null
                    && currentPosition
                    != RecyclerView.NO_POSITION) {

                listener.onBarberClick(
                        getItem(currentPosition).barber
                );
            }
        };

        holder.cardAdminBarberItem.setOnClickListener(
                clickListener
        );

        holder.txtAdminBarberViewDetail.setOnClickListener(
                clickListener
        );
    }

    @Override
    public void onViewRecycled(
            @NonNull BarberViewHolder holder
    ) {
        holder.cancelImageRequest();

        holder.showDefaultImage();

        holder.cardAdminBarberItem.setOnClickListener(null);

        holder.txtAdminBarberViewDetail.setOnClickListener(null);

        super.onViewRecycled(holder);
    }

    public void updateBarbers(
            @Nullable List<BarberResponse> newBarbers
    ) {
        barberList.clear();

        if (newBarbers != null) {

            for (BarberResponse barber : newBarbers) {

                if (barber != null) {
                    barberList.add(barber);
                }
            }
        }

        rebuildDisplayRows();
    }

    public void updateBranches(
            @Nullable List<BranchResponse> branches
    ) {
        branchNameMap.clear();

        if (branches != null) {

            for (BranchResponse branch : branches) {

                if (branch == null
                        || isBlank(branch.getId())) {
                    continue;
                }

                String branchId =
                        normalizeId(branch.getId());

                String branchName =
                        getDisplayText(
                                branch.getName(),
                                "Chi nhánh chưa có tên"
                        );

                if (!branch.isActive()) {

                    branchName +=
                            " (Ngừng hoạt động)";
                }

                branchNameMap.put(
                        branchId,
                        branchName
                );
            }
        }

        rebuildDisplayRows();
    }

    public void clearBarbers() {

        barberList.clear();

        submitList(new ArrayList<>());
    }

    private void rebuildDisplayRows() {

        List<BarberRow> rows =
                new ArrayList<>();

        for (BarberResponse barber : barberList) {

            String branchLabel =
                    resolveBranchName(
                            barber.getBranchId()
                    );

            rows.add(
                    new BarberRow(
                            barber,
                            branchLabel
                    )
            );
        }

        submitList(rows);
    }

    @NonNull
    private String resolveBranchName(
            @Nullable String branchId
    ) {
        if (isBlank(branchId)) {

            return "Chưa xác định chi nhánh";
        }

        String branchName =
                branchNameMap.get(
                        normalizeId(branchId)
                );

        if (!isBlank(branchName)) {

            return branchName;
        }

        return "Chưa tải được tên chi nhánh";
    }

    public static class BarberViewHolder
            extends RecyclerView.ViewHolder {

        private final MaterialCardView cardAdminBarberItem;

        private final MaterialCardView cardAdminBarberStatus;

        private final MaterialCardView
                cardAdminBarberAccountStatus;

        private final ImageView imgAdminBarber;

        private final ImageView imgAdminBarberAccountStatus;

        private final TextView txtAdminBarberName;
        private final TextView txtAdminBarberCode;
        private final TextView txtAdminBarberStatus;
        private final TextView txtAdminBarberBranch;
        private final TextView txtAdminBarberExperience;
        private final TextView txtAdminBarberServiceCount;
        private final TextView txtAdminBarberAccountStatus;
        private final TextView txtAdminBarberSpecialty;
        private final TextView txtAdminBarberPhone;
        private final TextView txtAdminBarberRating;
        private final TextView txtAdminBarberViewDetail;

        @Nullable
        private Call imageCall;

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

            cardAdminBarberAccountStatus = itemView.findViewById(
                    R.id.cardAdminBarberAccountStatus
            );

            imgAdminBarber = itemView.findViewById(
                    R.id.imgAdminBarber
            );

            imgAdminBarberAccountStatus = itemView.findViewById(
                    R.id.imgAdminBarberAccountStatus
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

            txtAdminBarberBranch = itemView.findViewById(
                    R.id.txtAdminBarberBranch
            );

            txtAdminBarberExperience = itemView.findViewById(
                    R.id.txtAdminBarberExperience
            );

            txtAdminBarberServiceCount = itemView.findViewById(
                    R.id.txtAdminBarberServiceCount
            );

            txtAdminBarberAccountStatus = itemView.findViewById(
                    R.id.txtAdminBarberAccountStatus
            );

            txtAdminBarberSpecialty = itemView.findViewById(
                    R.id.txtAdminBarberSpecialty
            );

            txtAdminBarberPhone = itemView.findViewById(
                    R.id.txtAdminBarberPhone
            );

            txtAdminBarberRating = itemView.findViewById(
                    R.id.txtAdminBarberRating
            );

            txtAdminBarberViewDetail = itemView.findViewById(
                    R.id.txtAdminBarberViewDetail
            );
        }

        private void bind(
                @NonNull BarberRow row
        ) {
            BarberResponse barber =
                    row.barber;

            txtAdminBarberName.setText(
                    getDisplayText(
                            barber.getName(),
                            "Chưa có tên Barber"
                    )
            );

            txtAdminBarberCode.setText(
                    "Mã Barber: "
                            + getDisplayText(
                            barber.getId(),
                            "—"
                    )
            );

            txtAdminBarberCode.setVisibility(
                    View.GONE
            );

            txtAdminBarberBranch.setText(
                    row.branchLabel
            );

            txtAdminBarberExperience.setText(
                    barber.getExperienceYears()
                            + " năm"
            );

            txtAdminBarberServiceCount.setText(
                    barber.getServiceIds().size()
                            + " dịch vụ"
            );

            txtAdminBarberSpecialty.setVisibility(
                    View.GONE
            );

            txtAdminBarberPhone.setVisibility(
                    View.GONE
            );

            txtAdminBarberRating.setVisibility(
                    View.GONE
            );

            bindBarberStatus(
                    barber.getStatus()
            );

            bindAccountStatus(
                    barber.getUserId()
            );

            bindBarberImage(
                    barber.getImageUrl()
            );
        }

        private void bindBarberStatus(
                @Nullable String status
        ) {
            Context context =
                    itemView.getContext();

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
                        R.color.text_secondary
                );
            }

            int surfaceColor =
                    ContextCompat.getColor(
                            context,
                            R.color.surface
                    );

            txtAdminBarberStatus.setText(
                    statusText
            );

            txtAdminBarberStatus.setTextColor(
                    statusColor
            );

            cardAdminBarberStatus.setCardBackgroundColor(
                    ColorUtils.blendARGB(
                            surfaceColor,
                            statusColor,
                            0.12f
                    )
            );
        }

        private void bindAccountStatus(
                @Nullable String userId
        ) {
            Context context =
                    itemView.getContext();

            boolean hasAccount =
                    !isBlank(userId);

            int statusColor =
                    ContextCompat.getColor(
                            context,
                            hasAccount
                                    ? R.color.status_completed
                                    : R.color.status_pending
                    );

            int surfaceColor =
                    ContextCompat.getColor(
                            context,
                            R.color.surface
                    );

            txtAdminBarberAccountStatus.setText(
                    hasAccount
                            ? "Đã liên kết tài khoản"
                            : "Chưa có tài khoản"
            );

            txtAdminBarberAccountStatus.setTextColor(
                    statusColor
            );

            imgAdminBarberAccountStatus.setColorFilter(
                    statusColor
            );

            cardAdminBarberAccountStatus
                    .setCardBackgroundColor(
                            ColorUtils.blendARGB(
                                    surfaceColor,
                                    statusColor,
                                    0.08f
                            )
                    );
        }

        private void bindBarberImage(
                @Nullable String imageUrl
        ) {
            cancelImageRequest();

            showDefaultImage();

            if (isBlank(imageUrl)) {
                return;
            }

            HttpUrl url =
                    HttpUrl.parse(imageUrl.trim());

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
                    16 * itemView.getResources()
                            .getDisplayMetrics().density
            );

            imgAdminBarber.setPadding(
                    padding,
                    padding,
                    padding,
                    padding
            );

            imgAdminBarber.setScaleType(
                    ImageView.ScaleType.FIT_CENTER
            );

            imgAdminBarber.setImageTintList(null);

            imgAdminBarber.setImageResource(
                    R.drawable.ic_guest_nav_account
            );

            imgAdminBarber.setColorFilter(
                    ContextCompat.getColor(
                            itemView.getContext(),
                            R.color.primary
                    )
            );
        }

        private void showLoadedImage(
                @NonNull Bitmap bitmap
        ) {
            imgAdminBarber.clearColorFilter();

            imgAdminBarber.setImageTintList(null);

            imgAdminBarber.setPadding(
                    0,
                    0,
                    0,
                    0
            );

            imgAdminBarber.setScaleType(
                    ImageView.ScaleType.CENTER_CROP
            );

            imgAdminBarber.setImageBitmap(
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
    private static String normalizeId(
            @Nullable String value
    ) {
        return value == null
                ? ""
                : value.trim()
                .toLowerCase(Locale.ROOT);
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
