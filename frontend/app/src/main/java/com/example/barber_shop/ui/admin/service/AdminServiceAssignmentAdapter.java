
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
import androidx.recyclerview.widget.RecyclerView;

import com.example.barber_shop.R;
import com.example.barber_shop.data.remote.dto.response.ServiceResponse;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.checkbox.MaterialCheckBox;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

public class AdminServiceAssignmentAdapter extends
        RecyclerView.Adapter<AdminServiceAssignmentAdapter.ServiceViewHolder> {

    public static final int MAX_ASSIGNED_SERVICES = 50;

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private static final Pattern UUID_PATTERN =
            Pattern.compile(
                    "^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$",
                    Pattern.CASE_INSENSITIVE
            );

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
                        @NonNull Bitmap bitmap
                ) {
                    return bitmap.getByteCount();
                }
            };

    public interface OnSelectionChangedListener {

        void onSelectionChanged(
                @NonNull List<String> selectedServiceIds
        );
    }

    private final List<ServiceResponse> services =
            new ArrayList<>();

    private final Set<String> savedServiceIds =
            new LinkedHashSet<>();

    private final Set<String> selectedServiceIds =
            new LinkedHashSet<>();

    @Nullable
    private final OnSelectionChangedListener selectionChangedListener;

    private boolean interactionEnabled = false;

    public AdminServiceAssignmentAdapter(
            @Nullable OnSelectionChangedListener listener
    ) {
        this.selectionChangedListener = listener;
        setHasStableIds(false);
    }

    @NonNull
    @Override
    public ServiceViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(
                        R.layout.item_admin_service_assignment,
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
        ServiceResponse service = services.get(position);

        bindServiceDetails(holder, service);

        bindServiceStatus(holder, service);

        bindSelectionState(holder, service);

        holder.checkService.setOnClickListener(
                view -> handleSelectionClick(holder)
        );

        holder.cardService.setOnClickListener(
                view -> handleSelectionClick(holder)
        );
    }

    @Override
    public int getItemCount() {
        return services.size();
    }

    @Override
    public void onViewRecycled(
            @NonNull ServiceViewHolder holder
    ) {
        holder.cancelImageRequest();

        holder.boundImageKey = null;

        holder.showDefaultImage();

        holder.checkService.setOnCheckedChangeListener(null);
        holder.checkService.setOnClickListener(null);
        holder.cardService.setOnClickListener(null);

        super.onViewRecycled(holder);
    }

    public void updateServices(
            @NonNull List<ServiceResponse> newServices
    ) {
        List<ServiceResponse> oldServices =
                new ArrayList<>(services);

        List<ServiceResponse> updatedServices =
                new ArrayList<>();

        Set<String> seenIds =
                new HashSet<>();

        for (ServiceResponse service : newServices) {

            if (service == null) {
                continue;
            }

            String id = normalizeId(service.getId());

            if (id == null || !seenIds.add(id)) {
                continue;
            }

            updatedServices.add(service);
        }

        DiffUtil.DiffResult result =
                DiffUtil.calculateDiff(
                        new DiffUtil.Callback() {

                            @Override
                            public int getOldListSize() {
                                return oldServices.size();
                            }

                            @Override
                            public int getNewListSize() {
                                return updatedServices.size();
                            }

                            @Override
                            public boolean areItemsTheSame(
                                    int oldItemPosition,
                                    int newItemPosition
                            ) {
                                return Objects.equals(
                                        normalizeId(
                                                oldServices.get(
                                                        oldItemPosition
                                                ).getId()
                                        ),
                                        normalizeId(
                                                updatedServices.get(
                                                        newItemPosition
                                                ).getId()
                                        )
                                );
                            }

                            @Override
                            public boolean areContentsTheSame(
                                    int oldItemPosition,
                                    int newItemPosition
                            ) {
                                ServiceResponse oldService =
                                        oldServices.get(oldItemPosition);

                                ServiceResponse newService =
                                        updatedServices.get(newItemPosition);

                                return Objects.equals(
                                        oldService.getName(),
                                        newService.getName()
                                )
                                        && Objects.equals(
                                        oldService.getDescription(),
                                        newService.getDescription()
                                )
                                        && Objects.equals(
                                        oldService.getStatus(),
                                        newService.getStatus()
                                )
                                        && Objects.equals(
                                        oldService.getImageUrl(),
                                        newService.getImageUrl()
                                )
                                        && Objects.equals(
                                        oldService.getUpdatedAt(),
                                        newService.getUpdatedAt()
                                )
                                        && oldService.getPrice()
                                        == newService.getPrice()
                                        && oldService.getDurationMinutes()
                                        == newService.getDurationMinutes();
                            }
                        }
                );

        services.clear();

        services.addAll(updatedServices);

        result.dispatchUpdatesTo(this);
    }

    public void clearServices() {
        updateServices(new ArrayList<>());
    }

    public void setAssignmentState(
            @NonNull Collection<String> savedIds,
            @NonNull Collection<String> selectedIds
    ) {
        Set<String> newSaved =
                normalizeIds(savedIds);

        Set<String> newSelected =
                normalizeIds(selectedIds);

        if (savedServiceIds.equals(newSaved)
                && selectedServiceIds.equals(newSelected)) {
            return;
        }

        savedServiceIds.clear();
        savedServiceIds.addAll(newSaved);

        selectedServiceIds.clear();
        selectedServiceIds.addAll(newSelected);

        notifyDataSetChanged();
    }

    public void setSavedServiceIds(
            @NonNull Collection<String> serviceIds
    ) {
        Set<String> updated =
                normalizeIds(serviceIds);

        if (savedServiceIds.equals(updated)) {
            return;
        }

        savedServiceIds.clear();
        savedServiceIds.addAll(updated);

        notifyDataSetChanged();
    }

    public void setSelectedServiceIds(
            @NonNull Collection<String> serviceIds
    ) {
        Set<String> updated =
                normalizeIds(serviceIds);

        if (selectedServiceIds.equals(updated)) {
            return;
        }

        selectedServiceIds.clear();
        selectedServiceIds.addAll(updated);

        notifyDataSetChanged();
    }

    public void clearSelection() {
        setSelectedServiceIds(new ArrayList<>());
    }

    public void clearAssignmentState() {
        setAssignmentState(
                new ArrayList<>(),
                new ArrayList<>()
        );
    }

    public void resetSelection() {

        if (selectedServiceIds.equals(savedServiceIds)) {
            return;
        }

        selectedServiceIds.clear();

        selectedServiceIds.addAll(savedServiceIds);

        notifyDataSetChanged();

        dispatchSelectionChanged();
    }

    @NonNull
    public List<String> getSelectedServiceIds() {
        return new ArrayList<>(selectedServiceIds);
    }

    @NonNull
    public List<String> getSavedServiceIds() {
        return new ArrayList<>(savedServiceIds);
    }

    @NonNull
    public List<String> getAddedServiceIds() {

        Set<String> added =
                new LinkedHashSet<>(selectedServiceIds);

        added.removeAll(savedServiceIds);

        return new ArrayList<>(added);
    }

    @NonNull
    public List<String> getRemovedServiceIds() {

        Set<String> removed =
                new LinkedHashSet<>(savedServiceIds);

        removed.removeAll(selectedServiceIds);

        return new ArrayList<>(removed);
    }

    public int getSelectedCount() {
        return selectedServiceIds.size();
    }

    public int getAddedCount() {
        return getAddedServiceIds().size();
    }

    public int getRemovedCount() {
        return getRemovedServiceIds().size();
    }

    public boolean hasSelectionChanges() {
        return !savedServiceIds.equals(selectedServiceIds);
    }

    public boolean isServiceSelected(
            @Nullable String serviceId
    ) {
        String id = normalizeId(serviceId);

        return id != null
                && selectedServiceIds.contains(id);
    }

    public boolean wasServiceAssigned(
            @Nullable String serviceId
    ) {
        String id = normalizeId(serviceId);

        return id != null
                && savedServiceIds.contains(id);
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

    private void handleSelectionClick(
            @NonNull ServiceViewHolder holder
    ) {
        int position =
                holder.getBindingAdapterPosition();

        if (position == RecyclerView.NO_POSITION
                || position >= services.size()) {

            holder.checkService.setChecked(
                    holder.boundSelected
            );

            return;
        }

        ServiceResponse service =
                services.get(position);

        String id =
                normalizeId(service.getId());

        if (id == null || !canToggleService(service)) {

            bindSelectionState(holder, service);

            return;
        }

        if (selectedServiceIds.contains(id)) {

            selectedServiceIds.remove(id);

        } else {

            selectedServiceIds.add(id);
        }

        bindSelectionState(holder, service);

        notifyDataSetChanged();

        dispatchSelectionChanged();
    }

    private boolean canToggleService(
            @NonNull ServiceResponse service
    ) {
        if (!interactionEnabled) {
            return false;
        }

        String id = normalizeId(service.getId());

        if (id == null) {
            return false;
        }

        if (selectedServiceIds.contains(id)) {
            return true;
        }

        return service.isActive()
                && selectedServiceIds.size()
                < MAX_ASSIGNED_SERVICES;
    }

    private void dispatchSelectionChanged() {

        if (selectionChangedListener != null) {

            selectionChangedListener.onSelectionChanged(
                    getSelectedServiceIds()
            );
        }
    }

    private void bindServiceDetails(
            @NonNull ServiceViewHolder holder,
            @NonNull ServiceResponse service
    ) {
        holder.txtName.setText(
                displayText(
                        service.getName(),
                        "Chưa có tên dịch vụ"
                )
        );

        holder.txtCode.setText(
                "Mã: "
                        + displayText(
                        service.getId(),
                        "—"
                )
        );

        holder.txtCode.setVisibility(View.GONE);

        holder.txtCategory.setVisibility(View.GONE);

        int duration =
                service.getDurationMinutes();

        holder.txtDuration.setText(
                duration > 0
                        ? duration + " phút"
                        : "Chưa cập nhật"
        );

        long price = service.getPrice();

        holder.txtPrice.setText(
                price >= 0
                        ? NumberFormat
                        .getIntegerInstance(VIETNAM_LOCALE)
                        .format(price) + "đ"
                        : "Chưa cập nhật"
        );

        String description =
                safeText(service.getDescription());

        holder.txtDescription.setText(description);

        holder.txtDescription.setVisibility(
                description.isEmpty()
                        ? View.GONE
                        : View.VISIBLE
        );

        holder.imgService.setContentDescription(
                "Hình ảnh dịch vụ "
                        + safeText(service.getName())
        );

        holder.bindImage(
                service.getImageUrl(),
                service.getUpdatedAt()
        );
    }

    private void bindServiceStatus(
            @NonNull ServiceViewHolder holder,
            @NonNull ServiceResponse service
    ) {
        Context context =
                holder.itemView.getContext();

        int statusColor;

        String statusLabel;

        if (service.isActive()) {

            statusColor = ContextCompat.getColor(
                    context,
                    R.color.status_completed
            );

            statusLabel = "Đang hoạt động";

        } else if ("INACTIVE".equalsIgnoreCase(
                service.getStatus()
        )) {

            statusColor = ContextCompat.getColor(
                    context,
                    R.color.status_cancelled
            );

            statusLabel = "Ngừng hoạt động";

        } else {

            statusColor = ContextCompat.getColor(
                    context,
                    R.color.text_secondary
            );

            statusLabel = "Chưa xác định";
        }

        int surfaceColor =
                ContextCompat.getColor(
                        context,
                        R.color.surface
                );

        holder.txtStatus.setText(statusLabel);

        holder.txtStatus.setTextColor(statusColor);

        holder.cardStatus.setCardBackgroundColor(
                ColorUtils.blendARGB(
                        surfaceColor,
                        statusColor,
                        0.12f
                )
        );
    }

    private void bindSelectionState(
            @NonNull ServiceViewHolder holder,
            @NonNull ServiceResponse service
    ) {
        boolean selected =
                isServiceSelected(service.getId());

        boolean previouslyAssigned =
                wasServiceAssigned(service.getId());

        boolean canToggle =
                canToggleService(service);

        holder.boundSelected = selected;

        holder.checkService.setOnCheckedChangeListener(null);

        holder.checkService.setChecked(selected);

        holder.checkService.setEnabled(canToggle);

        holder.cardService.setEnabled(canToggle);

        holder.cardService.setClickable(canToggle);

        holder.cardService.setFocusable(canToggle);

        holder.checkService.setContentDescription(
                (selected
                        ? "Bỏ chọn dịch vụ "
                        : "Chọn dịch vụ ")
                        + safeText(service.getName())
        );

        applySelectionAppearance(
                holder,
                selected
        );

        bindAssignmentChange(
                holder,
                previouslyAssigned,
                selected
        );

        bindServiceWarning(
                holder,
                service,
                selected,
                previouslyAssigned
        );
    }

    private void applySelectionAppearance(
            @NonNull ServiceViewHolder holder,
            boolean selected
    ) {
        Context context =
                holder.itemView.getContext();

        holder.cardService.setStrokeColor(
                ContextCompat.getColor(
                        context,
                        selected
                                ? R.color.primary
                                : R.color.border_default
                )
        );

        int strokeWidth = Math.round(
                (selected ? 2 : 1)
                        * context.getResources()
                        .getDisplayMetrics().density
        );

        holder.cardService.setStrokeWidth(strokeWidth);
    }

    private void bindAssignmentChange(
            @NonNull ServiceViewHolder holder,
            boolean previouslyAssigned,
            boolean selected
    ) {
        String label;

        int colorResource;

        if (previouslyAssigned && selected) {

            label = "Đã được phân công";

            colorResource = R.color.primary_dark;

        } else if (!previouslyAssigned && selected) {

            label = "+ Thêm vào danh sách phân công";

            colorResource = R.color.success;

        } else if (previouslyAssigned) {

            label = "− Gỡ khỏi danh sách phân công";

            colorResource = R.color.error;

        } else {

            holder.layoutChange.setVisibility(View.GONE);

            holder.txtChange.setText("");

            return;
        }

        int color =
                ContextCompat.getColor(
                        holder.itemView.getContext(),
                        colorResource
                );

        holder.layoutChange.setVisibility(View.VISIBLE);

        holder.txtChange.setText(label);

        holder.txtChange.setTextColor(color);

        holder.imgChange.setColorFilter(color);
    }

    private void bindServiceWarning(
            @NonNull ServiceViewHolder holder,
            @NonNull ServiceResponse service,
            boolean selected,
            boolean previouslyAssigned
    ) {
        String warning;

        if (service.isActive()) {

            warning = "";

        } else if (selected) {

            warning =
                    "Dịch vụ không còn hoạt động. "
                            + "Cần bỏ chọn trước khi lưu "
                            + "danh sách phân công mới.";

        } else if (previouslyAssigned) {

            warning =
                    "Dịch vụ đã ngừng hoạt động "
                            + "và đang được chọn để gỡ bỏ. "
                            + "Không thể phân công lại khi "
                            + "dịch vụ chưa được kích hoạt.";

        } else {

            warning =
                    "Không thể phân công dịch vụ "
                            + "không hoạt động.";
        }

        holder.txtWarning.setText(warning);

        holder.cardWarning.setVisibility(
                warning.isEmpty()
                        ? View.GONE
                        : View.VISIBLE
        );
    }

    @NonNull
    private static Set<String> normalizeIds(
            @NonNull Collection<String> values
    ) {
        Set<String> result =
                new LinkedHashSet<>();

        for (String value : values) {

            String id = normalizeId(value);

            if (id != null) {

                result.add(id);
            }
        }

        return result;
    }

    @Nullable
    private static String normalizeId(
            @Nullable String value
    ) {
        String normalized =
                safeText(value);

        if (!UUID_PATTERN.matcher(normalized).matches()) {

            return null;
        }

        return normalized.toLowerCase(Locale.ROOT);
    }

    @NonNull
    private static String safeText(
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
        String normalized = safeText(value);

        return normalized.isEmpty()
                ? fallback
                : normalized;
    }

    static final class ServiceViewHolder
            extends RecyclerView.ViewHolder {

        private final MaterialCardView cardService;
        private final MaterialCardView cardStatus;
        private final MaterialCardView cardWarning;

        private final ImageView imgService;
        private final ImageView imgChange;

        private final TextView txtName;
        private final TextView txtCode;
        private final TextView txtCategory;
        private final TextView txtDuration;
        private final TextView txtPrice;
        private final TextView txtStatus;
        private final TextView txtDescription;
        private final TextView txtChange;
        private final TextView txtWarning;

        private final View layoutChange;

        private final MaterialCheckBox checkService;

        @Nullable
        private Call imageCall;

        @Nullable
        private String boundImageKey;

        private boolean boundSelected;

        private ServiceViewHolder(
                @NonNull View itemView
        ) {
            super(itemView);

            cardService = itemView.findViewById(
                    R.id.cardAdminAssignmentServiceItem
            );

            cardStatus = itemView.findViewById(
                    R.id.cardAdminAssignmentServiceStatus
            );

            cardWarning = itemView.findViewById(
                    R.id.cardAdminAssignmentServiceWarning
            );

            imgService = itemView.findViewById(
                    R.id.imgAdminAssignmentService
            );

            imgChange = itemView.findViewById(
                    R.id.imgAdminAssignmentServiceChange
            );

            txtName = itemView.findViewById(
                    R.id.txtAdminAssignmentServiceName
            );

            txtCode = itemView.findViewById(
                    R.id.txtAdminAssignmentServiceCode
            );

            txtCategory = itemView.findViewById(
                    R.id.txtAdminAssignmentServiceCategory
            );

            txtDuration = itemView.findViewById(
                    R.id.txtAdminAssignmentServiceDuration
            );

            txtPrice = itemView.findViewById(
                    R.id.txtAdminAssignmentServicePrice
            );

            txtStatus = itemView.findViewById(
                    R.id.txtAdminAssignmentServiceStatus
            );

            txtDescription = itemView.findViewById(
                    R.id.txtAdminAssignmentServiceDescription
            );

            txtChange = itemView.findViewById(
                    R.id.txtAdminAssignmentServiceChange
            );

            txtWarning = itemView.findViewById(
                    R.id.txtAdminAssignmentServiceWarning
            );

            layoutChange = itemView.findViewById(
                    R.id.layoutAdminAssignmentServiceChange
            );

            checkService = itemView.findViewById(
                    R.id.checkAdminAssignmentService
            );
        }

        private void bindImage(
                @Nullable String imageUrl,
                @Nullable String updatedAt
        ) {
            String normalizedUrl =
                    safeText(imageUrl);

            HttpUrl url = null;

            if (!normalizedUrl.isEmpty()) {

                try {

                    url = HttpUrl.parse(normalizedUrl);

                } catch (RuntimeException exception) {

                    url = null;
                }
            }

            if (url == null) {

                cancelImageRequest();

                boundImageKey = null;

                showDefaultImage();

                return;
            }

            String cacheKey =
                    url.toString()
                            + "|"
                            + safeText(updatedAt);

            if (cacheKey.equals(boundImageKey)) {

                return;
            }

            cancelImageRequest();

            boundImageKey = cacheKey;

            showDefaultImage();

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
                                deliverImage(
                                        call,
                                        cacheKey,
                                        null
                                );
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

                                if (bitmap != null
                                        && !call.isCanceled()) {

                                    IMAGE_CACHE.put(
                                            cacheKey,
                                            bitmap
                                    );
                                }

                                deliverImage(
                                        call,
                                        cacheKey,
                                        bitmap
                                );
                            }
                        }
                );

            } catch (RuntimeException exception) {

                cancelImageRequest();

                boundImageKey = null;

                showDefaultImage();
            }
        }

        private void deliverImage(
                @NonNull Call call,
                @NonNull String cacheKey,
                @Nullable Bitmap bitmap
        ) {
            MAIN_HANDLER.post(() -> {

                if (imageCall != call
                        || call.isCanceled()
                        || !cacheKey.equals(boundImageKey)) {

                    return;
                }

                imageCall = null;

                if (bitmap == null) {

                    showDefaultImage();

                } else {

                    showLoadedImage(bitmap);
                }
            });
        }

        private void showDefaultImage() {

            int padding = Math.round(
                    14 * itemView.getResources()
                            .getDisplayMetrics().density
            );

            imgService.setPadding(
                    padding,
                    padding,
                    padding,
                    padding
            );

            imgService.setScaleType(
                    ImageView.ScaleType.FIT_CENTER
            );

            imgService.setImageTintList(null);

            imgService.setImageResource(
                    R.drawable.ic_splash_scissors
            );

            imgService.setColorFilter(
                    ContextCompat.getColor(
                            itemView.getContext(),
                            R.color.primary
                    )
            );
        }

        private void showLoadedImage(
                @NonNull Bitmap bitmap
        ) {
            imgService.clearColorFilter();

            imgService.setImageTintList(null);

            imgService.setPadding(0, 0, 0, 0);

            imgService.setScaleType(
                    ImageView.ScaleType.CENTER_CROP
            );

            imgService.setImageBitmap(bitmap);
        }

        private void cancelImageRequest() {

            Call currentCall = imageCall;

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

            imageBytes = output.toByteArray();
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
}
