package com.example.barber_shop.ui.barber.service;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.LruCache;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.dto.response.ServiceResponse;
import com.example.barber_shop.data.repository.BarberServiceRemoteRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.text.Normalizer;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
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

public class BarberServiceActivity extends AppCompatActivity {

    private static final String STATE_VIEW_MODE =
            "state_view_mode";

    private static final String STATE_SEARCH =
            "state_search";

    private static final String STATE_SESSION_GENERATION =
            "state_session_generation";

    private static final String STATE_SESSION_USER_ID =
            "state_session_user_id";

    private static final int MODE_ASSIGNED = 0;
    private static final int MODE_BRANCH = 1;

    private static final String NOT_AVAILABLE = "—";

    private static final int MAX_IMAGE_BYTES =
            5 * 1024 * 1024;

    private static final int MAX_IMAGE_DIMENSION =
            512;

    private static final int IMAGE_CACHE_BYTES =
            4 * 1024 * 1024;

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private static final Pattern DIACRITICS_PATTERN =
            Pattern.compile("\\p{M}+");

    private static final Pattern WHITESPACE_PATTERN =
            Pattern.compile("\\s+");

    private SessionManager sessionManager;

    private SessionManager.SessionSnapshot screenSession;

    private BarberServiceRemoteRepository.BarberServicesData
            servicesData;

    private ChipGroup chipGroupView;

    private Chip chipAssigned;
    private Chip chipBranch;

    private TextInputLayout searchInputLayout;

    private TextInputEditText searchEditText;

    private RecyclerView servicesRecyclerView;

    private ServiceAdapter serviceAdapter;

    private int selectedViewMode = MODE_ASSIGNED;

    private String searchText = "";

    private String loadError;

    private long loadRequestVersion;

    private boolean isLoading;

    private boolean isScreenActive;

    private boolean isRedirectingToLogin;

    private boolean isRestoringControls;

    private final OkHttpClient imageClient =
            new OkHttpClient.Builder()
                    .connectTimeout(10, TimeUnit.SECONDS)
                    .readTimeout(15, TimeUnit.SECONDS)
                    .callTimeout(20, TimeUnit.SECONDS)
                    .followSslRedirects(false)
                    .build();

    private final LruCache<String, Bitmap> imageCache =
            new LruCache<String, Bitmap>(
                    IMAGE_CACHE_BYTES
            ) {

                @Override
                protected int sizeOf(
                        @NonNull String key,
                        @NonNull Bitmap value
                ) {
                    return value.getAllocationByteCount();
                }
            };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);

        screenSession =
                sessionManager.getSessionSnapshot();

        if (!hasValidSession()) {
            openLogin();
            return;
        }

        restoreScreenState(savedInstanceState);

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_barber_service
        );

        setupWindowInsets();

        initViews();

        setupRecyclerView();

        restoreFilterControls();

        setupListeners();

        isLoading = true;

        renderScreen();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (!ensureSession()) {
            return;
        }

        isScreenActive = true;

        loadServices();
    }

    @Override
    protected void onPause() {

        isScreenActive = false;

        loadRequestVersion++;

        imageClient.dispatcher().cancelAll();

        super.onPause();
    }

    @Override
    protected void onSaveInstanceState(
            @NonNull Bundle outState
    ) {
        if (screenSession != null) {

            outState.putString(
                    STATE_SESSION_GENERATION,
                    screenSession.getGeneration()
            );

            outState.putString(
                    STATE_SESSION_USER_ID,
                    screenSession.getUserId()
            );

            outState.putInt(
                    STATE_VIEW_MODE,
                    selectedViewMode
            );

            outState.putString(
                    STATE_SEARCH,
                    searchText
            );
        }

        super.onSaveInstanceState(outState);
    }

    @Override
    protected void onDestroy() {

        isScreenActive = false;

        loadRequestVersion++;

        imageClient.dispatcher().cancelAll();

        imageCache.evictAll();

        if (servicesRecyclerView != null) {

            servicesRecyclerView.setAdapter(null);
        }

        servicesData = null;

        super.onDestroy();
    }

    private void restoreScreenState(
            Bundle savedInstanceState
    ) {
        if (savedInstanceState == null
                || screenSession == null) {
            return;
        }

        if (!screenSession.getGeneration().equals(
                savedInstanceState.getString(
                        STATE_SESSION_GENERATION
                )
        ) || !screenSession.getUserId().equals(
                savedInstanceState.getString(
                        STATE_SESSION_USER_ID
                )
        )) {
            return;
        }

        int restoredMode =
                savedInstanceState.getInt(
                        STATE_VIEW_MODE,
                        MODE_ASSIGNED
                );

        selectedViewMode =
                restoredMode == MODE_BRANCH
                        ? MODE_BRANCH
                        : MODE_ASSIGNED;

        searchText =
                savedInstanceState.getString(
                        STATE_SEARCH,
                        ""
                );

        if (searchText == null) {
            searchText = "";
        }
    }

    private void setupWindowInsets() {

        View root = findViewById(
                R.id.barberServiceRoot
        );

        int left = root.getPaddingLeft();
        int top = root.getPaddingTop();
        int right = root.getPaddingRight();
        int bottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (view, windowInsets) -> {

                    Insets insets =
                            windowInsets.getInsets(
                                    WindowInsetsCompat.Type.systemBars()
                            );

                    view.setPadding(
                            left + insets.left,
                            top + insets.top,
                            right + insets.right,
                            bottom + insets.bottom
                    );

                    return windowInsets;
                }
        );

        ViewCompat.requestApplyInsets(root);
    }

    private void initViews() {

        chipGroupView = findViewById(
                R.id.chipGroupBarberServiceView
        );

        chipAssigned = findViewById(
                R.id.chipBarberServiceAssigned
        );

        chipBranch = findViewById(
                R.id.chipBarberServiceBranch
        );

        searchInputLayout = findViewById(
                R.id.tilBarberServiceSearch
        );

        searchEditText = findViewById(
                R.id.edtBarberServiceSearch
        );

        servicesRecyclerView = findViewById(
                R.id.recyclerBarberServices
        );

        chipGroupView.setSaveEnabled(false);
        chipAssigned.setSaveEnabled(false);
        chipBranch.setSaveEnabled(false);

        searchInputLayout.setSaveEnabled(false);
        searchEditText.setSaveEnabled(false);

        View root = findViewById(
                R.id.barberServiceRoot
        );

        root.setFocusableInTouchMode(true);

        root.requestFocus();
    }

    private void setupRecyclerView() {

        serviceAdapter =
                new ServiceAdapter();

        servicesRecyclerView.setLayoutManager(
                new LinearLayoutManager(this)
        );

        servicesRecyclerView.setNestedScrollingEnabled(
                false
        );

        servicesRecyclerView.setHasFixedSize(false);

        servicesRecyclerView.setAdapter(
                serviceAdapter
        );
    }

    private void restoreFilterControls() {

        isRestoringControls = true;

        chipGroupView.check(
                selectedViewMode == MODE_BRANCH
                        ? R.id.chipBarberServiceBranch
                        : R.id.chipBarberServiceAssigned
        );

        searchEditText.setText(searchText);

        if (searchEditText.getText() != null) {

            searchEditText.setSelection(
                    searchEditText.getText().length()
            );
        }

        isRestoringControls = false;

        renderViewMode();
    }

    private void setupListeners() {

        findViewById(R.id.btnBarberServiceBack)
                .setOnClickListener(
                        view -> finish()
                );

        findViewById(R.id.btnBarberServiceRefresh)
                .setOnClickListener(
                        view -> loadServices()
                );

        findViewById(R.id.btnBarberServiceRetry)
                .setOnClickListener(
                        view -> loadServices()
                );

        findViewById(R.id.btnBarberServiceClearSearch)
                .setOnClickListener(
                        view -> clearSearch()
                );

        chipGroupView.setOnCheckedStateChangeListener(
                (group, checkedIds) -> {

                    if (isRestoringControls
                            || checkedIds.isEmpty()) {
                        return;
                    }

                    int newMode =
                            checkedIds.contains(
                                    R.id.chipBarberServiceBranch
                            )
                                    ? MODE_BRANCH
                                    : MODE_ASSIGNED;

                    if (selectedViewMode == newMode) {
                        return;
                    }

                    selectedViewMode = newMode;

                    renderViewMode();

                    renderServiceList();
                }
        );

        searchEditText.addTextChangedListener(
                new TextWatcher() {

                    @Override
                    public void beforeTextChanged(
                            CharSequence s,
                            int start,
                            int count,
                            int after
                    ) {
                    }

                    @Override
                    public void onTextChanged(
                            CharSequence s,
                            int start,
                            int before,
                            int count
                    ) {
                        if (isRestoringControls) {
                            return;
                        }

                        searchText =
                                s == null
                                        ? ""
                                        : s.toString();

                        renderServiceList();
                    }

                    @Override
                    public void afterTextChanged(
                            Editable editable
                    ) {
                    }
                }
        );
    }

    private void clearSearch() {

        searchEditText.setText("");
    }

    private void loadServices() {

        if (!isScreenActive
                || !ensureSession()) {
            return;
        }

        long version =
                ++loadRequestVersion;

        imageClient.dispatcher().cancelAll();

        imageCache.evictAll();

        servicesData = null;

        loadError = null;

        isLoading = true;

        renderScreen();

        BarberServiceRemoteRepository.getMyServices(
                this,
                new BarberServiceRemoteRepository.BarberServicesCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull
                            BarberServiceRemoteRepository.BarberServicesData data
                    ) {
                        runOnUiThread(() -> {

                            if (!canApplyResult(version)) {
                                return;
                            }

                            isLoading = false;

                            loadError = null;

                            servicesData = data;

                            renderScreen();
                        });
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        runOnUiThread(() -> {

                            if (!canApplyResult(version)) {
                                return;
                            }

                            isLoading = false;

                            servicesData = null;

                            loadError = safeMessage(
                                    message,
                                    "Không thể tải danh sách dịch vụ."
                            );

                            renderScreen();
                        });
                    }
                }
        );
    }

    private boolean canApplyResult(
            long version
    ) {
        return version == loadRequestVersion
                && isScreenActive
                && ensureSession();
    }

    private void renderScreen() {

        renderSummary();

        renderViewMode();

        renderControls();

        renderServiceList();
    }

    private void renderSummary() {

        if (isLoading) {

            text(
                    R.id.txtBarberServiceBranchName,
                    "Đang tải thông tin..."
            );

            text(
                    R.id.txtBarberServiceAssignedCount,
                    NOT_AVAILABLE
            );

            text(
                    R.id.txtBarberServiceBranchCount,
                    NOT_AVAILABLE
            );

            text(
                    R.id.txtBarberServiceSummaryMessage,
                    "Đang tải danh sách dịch vụ từ hệ thống..."
            );

            return;
        }

        if (servicesData == null) {

            text(
                    R.id.txtBarberServiceBranchName,
                    "Chưa tải được chi nhánh"
            );

            text(
                    R.id.txtBarberServiceAssignedCount,
                    NOT_AVAILABLE
            );

            text(
                    R.id.txtBarberServiceBranchCount,
                    NOT_AVAILABLE
            );

            text(
                    R.id.txtBarberServiceSummaryMessage,
                    "Chưa có dữ liệu thống kê. "
                            + "Vui lòng tải lại thông tin."
            );

            return;
        }

        text(
                R.id.txtBarberServiceBranchName,
                servicesData.getBranchName()
        );

        text(
                R.id.txtBarberServiceAssignedCount,
                String.valueOf(
                        servicesData.getAssignedServiceCount()
                )
        );

        text(
                R.id.txtBarberServiceBranchCount,
                String.valueOf(
                        servicesData.getBranchServiceCount()
                )
        );

        text(
                R.id.txtBarberServiceSummaryMessage,
                "Thống kê dịch vụ đang hoạt động "
                        + "được phân công cho "
                        + servicesData.getBranchBarberCount()
                        + " Barber đang hoạt động tại chi nhánh."
        );
    }

    private void renderViewMode() {

        boolean assignedMode =
                selectedViewMode == MODE_ASSIGNED;

        styleChip(
                chipAssigned,
                assignedMode
        );

        styleChip(
                chipBranch,
                !assignedMode
        );

        text(
                R.id.txtBarberServiceResultTitle,
                assignedMode
                        ? "Dịch vụ được phân công"
                        : "Dịch vụ tại chi nhánh"
        );

        text(
                R.id.txtBarberServiceAssignmentHint,
                assignedMode
                        ? "Hiển thị dịch vụ đang hoạt động "
                          + "được phân công cho bạn. "
                          + "Dịch vụ và giá tiền do Admin quản lý."
                        : "Hiển thị các dịch vụ được phân công "
                          + "cho Barber đang hoạt động tại chi nhánh. "
                          + "Không phản ánh tình trạng còn lịch trống."
        );
    }

    private void styleChip(
            Chip chip,
            boolean selected
    ) {
        chip.setChipBackgroundColor(
                ColorStateList.valueOf(
                        color(
                                selected
                                        ? R.color.primary
                                        : R.color.primary_light
                        )
                )
        );

        chip.setTextColor(
                color(
                        selected
                                ? R.color.white
                                : R.color.primary_dark
                )
        );

        chip.setCheckedIconVisible(false);

        chip.setSelected(selected);
    }

    private void renderControls() {

        boolean hasData =
                !isLoading
                        && servicesData != null
                        && loadError == null;

        chipAssigned.setEnabled(hasData);

        chipBranch.setEnabled(hasData);

        searchInputLayout.setEnabled(hasData);

        searchEditText.setEnabled(hasData);

        enable(
                R.id.btnBarberServiceRefresh,
                !isLoading
        );

        enable(
                R.id.btnBarberServiceRetry,
                !isLoading
        );

        show(
                R.id.txtBarberServiceFooterNote,
                hasData
        );
    }

    private void renderServiceList() {

        show(
                R.id.layoutBarberServiceLoading,
                false
        );

        show(
                R.id.layoutBarberServiceError,
                false
        );

        show(
                R.id.layoutBarberServiceEmpty,
                false
        );

        show(
                R.id.recyclerBarberServices,
                false
        );

        show(
                R.id.btnBarberServiceClearSearch,
                false
        );

        if (isLoading) {

            clearAdapter();

            text(
                    R.id.txtBarberServiceResultCount,
                    "Đang tải..."
            );

            show(
                    R.id.layoutBarberServiceLoading,
                    true
            );

            return;
        }

        if (loadError != null) {

            clearAdapter();

            text(
                    R.id.txtBarberServiceResultCount,
                    "Chưa có dữ liệu"
            );

            text(
                    R.id.txtBarberServiceError,
                    loadError
            );

            show(
                    R.id.layoutBarberServiceError,
                    true
            );

            return;
        }

        if (servicesData == null) {

            clearAdapter();

            text(
                    R.id.txtBarberServiceResultCount,
                    NOT_AVAILABLE
            );

            return;
        }

        List<ServiceResponse> source =
                selectedViewMode == MODE_ASSIGNED
                        ? servicesData.getAssignedServices()
                        : servicesData.getBranchServices();

        List<ServiceResponse> filteredServices =
                filterServices(
                        source,
                        searchText
                );

        String normalizedQuery =
                normalizeSearch(searchText);

        if (normalizedQuery.isEmpty()) {

            text(
                    R.id.txtBarberServiceResultCount,
                    filteredServices.size()
                            + " dịch vụ"
            );

        } else {

            text(
                    R.id.txtBarberServiceResultCount,
                    filteredServices.size()
                            + "/"
                            + source.size()
                            + " dịch vụ"
            );
        }

        if (filteredServices.isEmpty()) {

            clearAdapter();

            renderEmptyState(
                    source.isEmpty(),
                    !normalizedQuery.isEmpty()
            );

            return;
        }

        serviceAdapter.setServices(
                filteredServices,
                servicesData.getAssignedServiceIds()
        );

        show(
                R.id.recyclerBarberServices,
                true
        );
    }

    private void renderEmptyState(
            boolean sourceEmpty,
            boolean hasSearchQuery
    ) {
        String title;
        String message;

        if (!sourceEmpty && hasSearchQuery) {

            title =
                    "Không tìm thấy dịch vụ";

            message =
                    "Không có dịch vụ phù hợp với "
                            + "từ khóa tìm kiếm. "
                            + "Vui lòng thử từ khóa khác.";

            show(
                    R.id.btnBarberServiceClearSearch,
                    true
            );

        } else if (
                selectedViewMode == MODE_ASSIGNED
        ) {

            title =
                    "Chưa có dịch vụ được phân công";

            message =
                    "Bạn chưa có dịch vụ đang hoạt động "
                            + "được phân công. "
                            + "Vui lòng liên hệ Admin "
                            + "nếu cần cập nhật.";

        } else {

            title =
                    "Chi nhánh chưa có dịch vụ khả dụng";

            message =
                    "Chưa có dịch vụ đang hoạt động "
                            + "được phân công cho Barber "
                            + "đang hoạt động tại chi nhánh.";
        }

        text(
                R.id.txtBarberServiceEmptyTitle,
                title
        );

        text(
                R.id.txtBarberServiceEmptyMessage,
                message
        );

        show(
                R.id.layoutBarberServiceEmpty,
                true
        );
    }

    private void clearAdapter() {

        if (serviceAdapter != null) {

            serviceAdapter.setServices(
                    Collections.emptyList(),
                    Collections.emptySet()
            );
        }
    }

    private List<ServiceResponse> filterServices(
            List<ServiceResponse> source,
            String query
    ) {
        String normalizedQuery =
                normalizeSearch(query);

        if (normalizedQuery.isEmpty()) {

            return new ArrayList<>(source);
        }

        String[] keywords =
                normalizedQuery.split(" ");

        List<ServiceResponse> result =
                new ArrayList<>();

        for (ServiceResponse service : source) {

            String name =
                    normalizeSearch(
                            service.getName()
                    );

            String description =
                    normalizeSearch(
                            service.getDescription()
                    );

            String searchableText =
                    name + " " + description;

            boolean matched = true;

            for (String keyword : keywords) {

                if (!searchableText.contains(keyword)) {

                    matched = false;

                    break;
                }
            }

            if (matched) {

                result.add(service);
            }
        }

        return result;
    }

    private String normalizeSearch(
            String value
    ) {
        if (value == null
                || value.trim().isEmpty()) {
            return "";
        }

        String normalized =
                Normalizer.normalize(
                        value,
                        Normalizer.Form.NFD
                );

        normalized =
                DIACRITICS_PATTERN
                        .matcher(normalized)
                        .replaceAll("");

        normalized = normalized
                .replace('đ', 'd')
                .replace('Đ', 'D')
                .toLowerCase(Locale.ROOT)
                .trim();

        return WHITESPACE_PATTERN
                .matcher(normalized)
                .replaceAll(" ");
    }

    private String formatPrice(
            long price
    ) {
        if (price < 0) {

            return NOT_AVAILABLE;
        }

        NumberFormat formatter =
                NumberFormat.getIntegerInstance(
                        VIETNAM_LOCALE
                );

        return formatter.format(price)
                + " đ";
    }

    private String formatDuration(
            int minutes
    ) {
        if (minutes <= 0) {

            return NOT_AVAILABLE;
        }

        return minutes + " phút";
    }

    private boolean hasValidSession() {

        if (sessionManager == null
                || screenSession == null
                || isFinishing()
                || isDestroyed()
                || isRedirectingToLogin) {

            return false;
        }

        SessionManager.SessionSnapshot current =
                sessionManager.getSessionSnapshot();

        return current != null
                && current.isAuthenticated()
                && SessionManager.ROLE_BARBER.equals(
                current.getUserRole()
        )
                && sessionManager.isCurrentSession(
                screenSession
        );
    }

    private boolean ensureSession() {

        if (isFinishing()
                || isDestroyed()
                || isRedirectingToLogin) {

            return false;
        }

        if (hasValidSession()) {

            return true;
        }

        openLogin();

        return false;
    }

    private void openLogin() {

        if (isFinishing()
                || isDestroyed()
                || isRedirectingToLogin) {

            return;
        }

        isRedirectingToLogin = true;

        isScreenActive = false;

        loadRequestVersion++;

        servicesData = null;

        imageClient.dispatcher().cancelAll();

        imageCache.evictAll();

        clearAdapter();

        Intent intent =
                new Intent(
                        this,
                        LoginActivity.class
                );

        intent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);

        finish();
    }

    private void loadServiceImage(
            ServiceViewHolder holder,
            String imageUrl
    ) {
        cancelImageRequest(holder);

        showDefaultImage(holder.imageView);

        if (!isScreenActive
                || !hasValidSession()
                || imageUrl == null
                || imageUrl.trim().isEmpty()) {

            return;
        }

        HttpUrl url =
                HttpUrl.parse(imageUrl.trim());

        if (url == null
                || !url.username().isEmpty()
                || !url.password().isEmpty()) {

            return;
        }

        String cacheKey =
                url.toString();

        Bitmap cachedBitmap =
                imageCache.get(cacheKey);

        if (cachedBitmap != null
                && !cachedBitmap.isRecycled()) {

            showRemoteBitmap(
                    holder.imageView,
                    cachedBitmap
            );

            return;
        }

        Request request =
                new Request.Builder()
                        .url(url)
                        .header("Accept", "image/*")
                        .get()
                        .build();

        Call imageCall =
                imageClient.newCall(request);

        holder.imageCall = imageCall;

        long version =
                loadRequestVersion;

        imageCall.enqueue(
                new Callback() {

                    @Override
                    public void onFailure(
                            @NonNull Call call,
                            @NonNull IOException exception
                    ) {
                        runOnUiThread(() -> {

                            if (holder.imageCall == call) {

                                holder.imageCall = null;
                            }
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

                                ResponseBody body =
                                        result.body();

                                if (body != null) {

                                    bitmap =
                                            decodeImage(body);
                                }
                            }

                        } catch (
                                IOException
                                | RuntimeException exception
                        ) {
                            bitmap = null;
                        }

                        final Bitmap loadedBitmap =
                                bitmap;

                        runOnUiThread(() -> {

                            if (holder.imageCall != call) {

                                return;
                            }

                            holder.imageCall = null;

                            if (call.isCanceled()
                                    || !isScreenActive
                                    || version != loadRequestVersion
                                    || !hasValidSession()) {

                                return;
                            }

                            if (loadedBitmap == null) {

                                showDefaultImage(
                                        holder.imageView
                                );

                                return;
                            }

                            imageCache.put(
                                    cacheKey,
                                    loadedBitmap
                            );

                            showRemoteBitmap(
                                    holder.imageView,
                                    loadedBitmap
                            );
                        });
                    }
                }
        );
    }

    private Bitmap decodeImage(
            ResponseBody body
    ) throws IOException {

        if (body.contentLength()
                > MAX_IMAGE_BYTES) {

            return null;
        }

        byte[] bytes;

        try (
                InputStream input =
                        body.byteStream();

                ByteArrayOutputStream output =
                        new ByteArrayOutputStream()
        ) {

            byte[] buffer =
                    new byte[8192];

            int totalBytes = 0;

            int read;

            while ((read = input.read(buffer)) != -1) {

                totalBytes += read;

                if (totalBytes > MAX_IMAGE_BYTES) {

                    return null;
                }

                output.write(
                        buffer,
                        0,
                        read
                );
            }

            bytes = output.toByteArray();
        }

        if (bytes.length == 0) {

            return null;
        }

        BitmapFactory.Options bounds =
                new BitmapFactory.Options();

        bounds.inJustDecodeBounds = true;

        BitmapFactory.decodeByteArray(
                bytes,
                0,
                bytes.length,
                bounds
        );

        if (bounds.outWidth <= 0
                || bounds.outHeight <= 0) {

            return null;
        }

        int largestDimension =
                Math.max(
                        bounds.outWidth,
                        bounds.outHeight
                );

        int sampleSize = 1;

        while (largestDimension / sampleSize
                > MAX_IMAGE_DIMENSION) {

            sampleSize *= 2;
        }

        BitmapFactory.Options options =
                new BitmapFactory.Options();

        options.inSampleSize = sampleSize;

        options.inPreferredConfig =
                Bitmap.Config.ARGB_8888;

        return BitmapFactory.decodeByteArray(
                bytes,
                0,
                bytes.length,
                options
        );
    }

    private void cancelImageRequest(
            ServiceViewHolder holder
    ) {
        if (holder.imageCall != null) {

            holder.imageCall.cancel();

            holder.imageCall = null;
        }
    }

    private void showDefaultImage(
            ImageView imageView
    ) {
        imageView.setScaleType(
                ImageView.ScaleType.CENTER_INSIDE
        );

        imageView.setPadding(
                dp(16),
                dp(16),
                dp(16),
                dp(16)
        );

        imageView.setImageResource(
                R.drawable.ic_splash_scissors
        );

        imageView.setImageTintList(
                ColorStateList.valueOf(
                        color(R.color.primary)
                )
        );
    }

    private void showRemoteBitmap(
            ImageView imageView,
            Bitmap bitmap
    ) {
        imageView.setImageTintList(null);

        imageView.setPadding(
                0,
                0,
                0,
                0
        );

        imageView.setScaleType(
                ImageView.ScaleType.CENTER_CROP
        );

        imageView.setImageBitmap(bitmap);
    }

    private TextView createTextView(
            float textSize,
            int colorRes,
            boolean bold
    ) {
        TextView textView =
                new TextView(this);

        textView.setTextSize(
                TypedValue.COMPLEX_UNIT_SP,
                textSize
        );

        textView.setTextColor(
                color(colorRes)
        );

        if (bold) {

            textView.setTypeface(
                    textView.getTypeface(),
                    Typeface.BOLD
            );
        }

        return textView;
    }

    private GradientDrawable createRoundedBackground(
            int colorRes,
            int radius
    ) {
        GradientDrawable drawable =
                new GradientDrawable();

        drawable.setColor(
                color(colorRes)
        );

        drawable.setCornerRadius(
                dp(radius)
        );

        return drawable;
    }

    private LinearLayout.LayoutParams textParams(
            int topMargin
    ) {
        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                );

        params.topMargin =
                dp(topMargin);

        return params;
    }

    private void text(
            int viewId,
            String value
    ) {
        TextView textView =
                findViewById(viewId);

        textView.setText(value);
    }

    private void show(
            int viewId,
            boolean visible
    ) {
        findViewById(viewId).setVisibility(
                visible
                        ? View.VISIBLE
                        : View.GONE
        );
    }

    private void enable(
            int viewId,
            boolean enabled
    ) {
        findViewById(viewId).setEnabled(enabled);
    }

    private int color(
            int colorRes
    ) {
        return ContextCompat.getColor(
                this,
                colorRes
        );
    }

    private int dp(
            float value
    ) {
        return Math.round(
                TypedValue.applyDimension(
                        TypedValue.COMPLEX_UNIT_DIP,
                        value,
                        getResources().getDisplayMetrics()
                )
        );
    }

    private String safeMessage(
            String value,
            String fallback
    ) {
        return value == null
                || value.trim().isEmpty()
                ? fallback
                : value.trim();
    }

    private final class ServiceAdapter extends
            RecyclerView.Adapter<ServiceViewHolder> {

        private final List<ServiceResponse> services =
                new ArrayList<>();

        private final Set<String> assignedIds =
                new HashSet<>();

        public void setServices(
                List<ServiceResponse> newServices,
                Set<String> newAssignedIds
        ) {
            services.clear();

            assignedIds.clear();

            if (newServices != null) {

                services.addAll(newServices);
            }

            if (newAssignedIds != null) {

                assignedIds.addAll(newAssignedIds);
            }

            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public ServiceViewHolder onCreateViewHolder(
                @NonNull ViewGroup parent,
                int viewType
        ) {
            MaterialCardView card =
                    new MaterialCardView(
                            parent.getContext()
                    );

            RecyclerView.LayoutParams cardParams =
                    new RecyclerView.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                    );

            cardParams.bottomMargin =
                    dp(12);

            card.setLayoutParams(cardParams);

            card.setRadius(dp(16));

            card.setCardElevation(0);

            card.setStrokeWidth(dp(1));

            card.setStrokeColor(
                    color(R.color.border_default)
            );

            card.setCardBackgroundColor(
                    color(R.color.surface)
            );

            LinearLayout content =
                    new LinearLayout(
                            parent.getContext()
                    );

            content.setOrientation(
                    LinearLayout.VERTICAL
            );

            content.setPadding(
                    dp(14),
                    dp(14),
                    dp(14),
                    dp(12)
            );

            LinearLayout informationRow =
                    new LinearLayout(
                            parent.getContext()
                    );

            informationRow.setOrientation(
                    LinearLayout.HORIZONTAL
            );

            informationRow.setGravity(
                    Gravity.TOP
            );

            MaterialCardView imageCard =
                    new MaterialCardView(
                            parent.getContext()
                    );

            imageCard.setRadius(dp(12));

            imageCard.setCardElevation(0);

            imageCard.setStrokeWidth(0);

            imageCard.setCardBackgroundColor(
                    color(R.color.primary_light)
            );

            imageCard.setClipToOutline(true);

            ImageView imageView =
                    new ImageView(
                            parent.getContext()
                    );

            imageView.setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO
            );

            showDefaultImage(imageView);

            imageCard.addView(
                    imageView,
                    new ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                    )
            );

            informationRow.addView(
                    imageCard,
                    new LinearLayout.LayoutParams(
                            dp(76),
                            dp(76)
                    )
            );

            LinearLayout information =
                    new LinearLayout(
                            parent.getContext()
                    );

            information.setOrientation(
                    LinearLayout.VERTICAL
            );

            LinearLayout.LayoutParams infoParams =
                    new LinearLayout.LayoutParams(
                            0,
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            1
                    );

            infoParams.setMarginStart(dp(14));

            TextView nameText =
                    createTextView(
                            16,
                            R.color.text_primary,
                            true
                    );

            TextView descriptionText =
                    createTextView(
                            13,
                            R.color.text_secondary,
                            false
                    );

            descriptionText.setLineSpacing(
                    dp(2),
                    1.0f
            );

            TextView durationText =
                    createTextView(
                            12,
                            R.color.text_secondary,
                            false
                    );

            TextView priceText =
                    createTextView(
                            17,
                            R.color.primary_dark,
                            true
                    );

            information.addView(
                    nameText,
                    textParams(0)
            );

            information.addView(
                    descriptionText,
                    textParams(6)
            );

            information.addView(
                    durationText,
                    textParams(10)
            );

            information.addView(
                    priceText,
                    textParams(6)
            );

            informationRow.addView(
                    information,
                    infoParams
            );

            content.addView(
                    informationRow
            );

            View divider =
                    new View(
                            parent.getContext()
                    );

            divider.setBackgroundColor(
                    color(R.color.border_default)
            );

            LinearLayout.LayoutParams dividerParams =
                    new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            dp(1)
                    );

            dividerParams.topMargin =
                    dp(14);

            dividerParams.bottomMargin =
                    dp(12);

            content.addView(
                    divider,
                    dividerParams
            );

            LinearLayout statusRow =
                    new LinearLayout(
                            parent.getContext()
                    );

            statusRow.setOrientation(
                    LinearLayout.HORIZONTAL
            );

            statusRow.setGravity(
                    Gravity.CENTER_VERTICAL
            );

            TextView statusText =
                    createTextView(
                            12,
                            R.color.success,
                            true
                    );

            statusRow.addView(
                    statusText,
                    new LinearLayout.LayoutParams(
                            0,
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            1
                    )
            );

            TextView assignmentText =
                    createTextView(
                            11,
                            R.color.primary_dark,
                            true
                    );

            assignmentText.setGravity(
                    Gravity.CENTER
            );

            assignmentText.setPadding(
                    dp(10),
                    dp(7),
                    dp(10),
                    dp(7)
            );

            LinearLayout.LayoutParams assignmentParams =
                    new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                    );

            assignmentParams.setMarginStart(dp(8));

            statusRow.addView(
                    assignmentText,
                    assignmentParams
            );

            content.addView(statusRow);

            card.addView(content);

            return new ServiceViewHolder(
                    card,
                    imageView,
                    nameText,
                    descriptionText,
                    durationText,
                    priceText,
                    statusText,
                    assignmentText
            );
        }

        @Override
        public void onBindViewHolder(
                @NonNull ServiceViewHolder holder,
                int position
        ) {
            ServiceResponse service =
                    services.get(position);

            holder.nameText.setText(
                    service.getName()
            );

            String description =
                    service.getDescription();

            if (description == null
                    || description.trim().isEmpty()) {

                holder.descriptionText.setText("");

                holder.descriptionText.setVisibility(
                        View.GONE
                );

            } else {

                holder.descriptionText.setText(
                        description.trim()
                );

                holder.descriptionText.setVisibility(
                        View.VISIBLE
                );
            }

            holder.durationText.setText(
                    "Thời lượng: "
                            + formatDuration(
                            service.getDurationMinutes()
                    )
            );

            holder.priceText.setText(
                    formatPrice(
                            service.getPrice()
                    )
            );

            boolean active =
                    service.isActive();

            holder.statusText.setText(
                    active
                            ? "Đang hoạt động"
                            : "Ngừng hoạt động"
            );

            holder.statusText.setTextColor(
                    color(
                            active
                                    ? R.color.success
                                    : R.color.error
                    )
            );

            boolean assigned =
                    service.getId() != null
                            && assignedIds.contains(
                            service.getId()
                                    .toLowerCase(
                                            Locale.ROOT
                                    )
                    );

            holder.assignmentText.setText(
                    assigned
                            ? "Đã phân công"
                            : "Chưa phân công"
            );

            holder.assignmentText.setTextColor(
                    color(
                            assigned
                                    ? R.color.primary_dark
                                    : R.color.text_secondary
                    )
            );

            holder.assignmentText.setBackground(
                    createRoundedBackground(
                            assigned
                                    ? R.color.primary_light
                                    : R.color.background,
                            8
                    )
            );

            loadServiceImage(
                    holder,
                    service.getImageUrl()
            );
        }

        @Override
        public void onViewRecycled(
                @NonNull ServiceViewHolder holder
        ) {
            cancelImageRequest(holder);

            showDefaultImage(holder.imageView);

            super.onViewRecycled(holder);
        }

        @Override
        public int getItemCount() {

            return services.size();
        }
    }

    private static final class ServiceViewHolder extends
            RecyclerView.ViewHolder {

        private final ImageView imageView;

        private final TextView nameText;

        private final TextView descriptionText;

        private final TextView durationText;

        private final TextView priceText;

        private final TextView statusText;

        private final TextView assignmentText;

        private Call imageCall;

        private ServiceViewHolder(
                @NonNull View itemView,
                ImageView imageView,
                TextView nameText,
                TextView descriptionText,
                TextView durationText,
                TextView priceText,
                TextView statusText,
                TextView assignmentText
        ) {
            super(itemView);

            this.imageView = imageView;

            this.nameText = nameText;

            this.descriptionText = descriptionText;

            this.durationText = durationText;

            this.priceText = priceText;

            this.statusText = statusText;

            this.assignmentText = assignmentText;
        }
    }
}