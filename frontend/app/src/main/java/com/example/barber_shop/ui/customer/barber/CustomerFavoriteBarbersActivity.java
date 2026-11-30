
package com.example.barber_shop.ui.customer.barber;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.model.Barber;
import com.example.barber_shop.data.remote.client.RetrofitClient;
import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.BranchResponse;
import com.example.barber_shop.data.repository.BranchRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.gson.JsonObject;
import com.google.gson.annotations.SerializedName;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.Path;

public class CustomerFavoriteBarbersActivity extends AppCompatActivity {

    private static final Pattern UUID_PATTERN = Pattern.compile(
            "^[0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}$"
    );

    private MaterialToolbar toolbarCustomerFavoriteBarbers;
    private TextView txtCustomerFavoriteBarbersCount;
    private RecyclerView recyclerCustomerFavoriteBarbers;
    private LinearLayout layoutEmptyCustomerFavoriteBarbers;
    private TextView txtEmptyCustomerFavoriteTitle;
    private TextView txtEmptyCustomerFavoriteMessage;
    private MaterialButton btnCustomerFavoriteExploreBarbers;
    private ProgressBar progressCustomerFavoriteBarbers;
    private LinearLayout layoutErrorCustomerFavoriteBarbers;
    private TextView txtErrorCustomerFavoriteBarbers;
    private MaterialButton btnRetryCustomerFavoriteBarbers;

    private SessionManager sessionManager;
    private CustomerFavoriteBarberAdapter favoriteBarberAdapter;

    private final List<Barber> favoriteBarbers = new ArrayList<>();
    private final Map<String, String> branchNames = new HashMap<>();

    private Call<ApiResponse<List<FavoriteItemResponse>>> favoritesCall;
    private Call<ApiResponse<JsonObject>> removeCall;

    private int loadRequestVersion;
    private int removeRequestVersion;

    private boolean isLoading;
    private boolean isRemoving;
    private boolean isRedirectingToLogin;

    private interface FavoriteApi {

        @GET("favorites/barbers")
        Call<ApiResponse<List<FavoriteItemResponse>>> getMyFavoriteBarbers();

        @DELETE("favorites/barbers/{barberId}")
        Call<ApiResponse<JsonObject>> removeFavoriteBarber(
                @Path("barberId") String barberId
        );
    }

    private static final class FavoriteItemResponse {

        @SerializedName("barberId")
        private String barberId;

        @SerializedName("barber")
        private FavoriteBarberSummary barber;
    }

    private static final class FavoriteBarberSummary {

        @SerializedName("id")
        private String id;

        @SerializedName("name")
        private String name;

        @SerializedName("branchId")
        private String branchId;

        @SerializedName("status")
        private String status;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);

        if (!ensureCustomerSession()) {
            return;
        }

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_customer_favorite_barbers
        );

        setupWindowInsets();
        initViews();
        setupRecyclerView();
        setupListeners();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (isFinishing() || isRedirectingToLogin) {
            return;
        }

        if (!ensureCustomerSession()) {
            return;
        }

        if (!isRemoving) {
            loadFavoriteBarbers();
        }
    }

    @Override
    protected void onDestroy() {
        loadRequestVersion++;
        removeRequestVersion++;

        if (favoritesCall != null) {
            favoritesCall.cancel();
        }

        if (removeCall != null) {
            removeCall.cancel();
        }

        super.onDestroy();
    }

    private void setupWindowInsets() {
        View root = findViewById(
                R.id.customerFavoriteBarbersRoot
        );

        int left = root.getPaddingLeft();
        int top = root.getPaddingTop();
        int right = root.getPaddingRight();
        int bottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (view, insets) -> {
                    Insets bars = insets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
                    );

                    view.setPadding(
                            left + bars.left,
                            top + bars.top,
                            right + bars.right,
                            bottom + bars.bottom
                    );

                    return insets;
                }
        );

        ViewCompat.requestApplyInsets(root);
    }

    private void initViews() {
        toolbarCustomerFavoriteBarbers = findViewById(
                R.id.toolbarCustomerFavoriteBarbers
        );

        txtCustomerFavoriteBarbersCount = findViewById(
                R.id.txtCustomerFavoriteBarbersCount
        );

        recyclerCustomerFavoriteBarbers = findViewById(
                R.id.recyclerCustomerFavoriteBarbers
        );

        layoutEmptyCustomerFavoriteBarbers = findViewById(
                R.id.layoutEmptyCustomerFavoriteBarbers
        );

        txtEmptyCustomerFavoriteTitle = findViewById(
                R.id.txtEmptyCustomerFavoriteTitle
        );

        txtEmptyCustomerFavoriteMessage = findViewById(
                R.id.txtEmptyCustomerFavoriteMessage
        );

        btnCustomerFavoriteExploreBarbers = findViewById(
                R.id.btnCustomerFavoriteExploreBarbers
        );

        progressCustomerFavoriteBarbers = findViewById(
                R.id.progressCustomerFavoriteBarbers
        );

        layoutErrorCustomerFavoriteBarbers = findViewById(
                R.id.layoutErrorCustomerFavoriteBarbers
        );

        txtErrorCustomerFavoriteBarbers = findViewById(
                R.id.txtErrorCustomerFavoriteBarbers
        );

        btnRetryCustomerFavoriteBarbers = findViewById(
                R.id.btnRetryCustomerFavoriteBarbers
        );
    }

    private void setupRecyclerView() {
        favoriteBarberAdapter = new RemoteFavoriteBarberAdapter(
                new CustomerFavoriteBarberAdapter
                        .OnFavoriteBarberActionListener() {

                    @Override
                    public void onBarberClick(
                            Barber barber
                    ) {
                        openBarberDetail(barber);
                    }

                    @Override
                    public void onRemoveFavorite(
                            Barber barber
                    ) {
                        confirmRemoveFavorite(barber);
                    }
                }
        );

        recyclerCustomerFavoriteBarbers.setLayoutManager(
                new LinearLayoutManager(this)
        );

        recyclerCustomerFavoriteBarbers.setAdapter(
                favoriteBarberAdapter
        );
    }

    private void setupListeners() {
        toolbarCustomerFavoriteBarbers.setNavigationOnClickListener(
                v -> finish()
        );

        btnCustomerFavoriteExploreBarbers.setOnClickListener(
                v -> openBarberList()
        );

        btnRetryCustomerFavoriteBarbers.setOnClickListener(
                v -> {
                    if (!isLoading && !isRemoving) {
                        loadFavoriteBarbers();
                    }
                }
        );
    }

    private void loadFavoriteBarbers() {
        if (!ensureCustomerSession() || isRemoving) {
            return;
        }

        final String userId = sessionManager.getUserId();
        final int requestVersion = ++loadRequestVersion;

        if (favoritesCall != null) {
            favoritesCall.cancel();
        }

        isLoading = true;
        showLoading();

        try {
            FavoriteApi api = RetrofitClient
                    .getAuthenticatedInstance(
                            getApplicationContext()
                    )
                    .create(FavoriteApi.class);

            favoritesCall = api.getMyFavoriteBarbers();

            favoritesCall.enqueue(
                    new Callback<ApiResponse<List<FavoriteItemResponse>>>() {

                        @Override
                        public void onResponse(
                                @NonNull Call<ApiResponse<List<FavoriteItemResponse>>> call,
                                @NonNull Response<ApiResponse<List<FavoriteItemResponse>>> response
                        ) {
                            if (!isCurrentLoad(
                                    requestVersion,
                                    userId
                            )) {
                                return;
                            }

                            ApiResponse<List<FavoriteItemResponse>> body =
                                    response.body();

                            if (!response.isSuccessful()) {
                                showLoadingError(
                                        getHttpError(response.code())
                                );
                                return;
                            }

                            if (body == null
                                    || !body.isSuccess()
                                    || body.getData() == null) {
                                showLoadingError(
                                        "Dữ liệu Barber yêu thích từ Backend không hợp lệ."
                                );
                                return;
                            }

                            List<Barber> result = mapFavorites(
                                    body.getData()
                            );

                            loadBranchNames(
                                    requestVersion,
                                    userId,
                                    result
                            );
                        }

                        @Override
                        public void onFailure(
                                @NonNull Call<ApiResponse<List<FavoriteItemResponse>>> call,
                                @NonNull Throwable throwable
                        ) {
                            if (isCurrentLoad(
                                    requestVersion,
                                    userId
                            )) {
                                showLoadingError(
                                        "Không thể kết nối để tải Barber yêu thích. Vui lòng thử lại."
                                );
                            }
                        }
                    }
            );

        } catch (RuntimeException exception) {
            if (isCurrentLoad(requestVersion, userId)) {
                showLoadingError(
                        "Không thể khởi tạo yêu cầu tải Barber yêu thích."
                );
            }
        }
    }

    @NonNull
    private List<Barber> mapFavorites(
            @NonNull List<FavoriteItemResponse> items
    ) {
        List<Barber> result = new ArrayList<>();
        Set<String> addedIds = new HashSet<>();

        for (FavoriteItemResponse entry : items) {
            if (entry == null || entry.barber == null) {
                continue;
            }

            FavoriteBarberSummary summary = entry.barber;

            String id = normalizeValue(summary.id);
            String favoriteBarberId = normalizeValue(
                    entry.barberId
            );

            if (!isValidUuid(id)
                    || !isValidUuid(favoriteBarberId)
                    || !id.equalsIgnoreCase(favoriteBarberId)
                    || !addedIds.add(
                    id.toLowerCase(Locale.ROOT)
            )) {
                continue;
            }

            String name = normalizeValue(summary.name);
            String branchId = normalizeValue(summary.branchId);
            String status = normalizeValue(summary.status);

            result.add(
                    new Barber(
                            id,
                            name == null ? "Barber" : name,
                            branchId == null ? "" : branchId,
                            "",
                            0,
                            0.0,
                            0,
                            "",
                            status == null
                                    ? Barber.STATUS_UNKNOWN
                                    : status
                    )
            );
        }

        return result;
    }

    private void loadBranchNames(
            int requestVersion,
            @NonNull String userId,
            @NonNull List<Barber> result
    ) {
        branchNames.clear();

        if (result.isEmpty()) {
            displayFavorites(result);
            return;
        }

        BranchRepository.getPublicBranches(
                new BranchRepository.PublicBranchesCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull List<BranchResponse> branches
                    ) {
                        if (!isCurrentLoad(
                                requestVersion,
                                userId
                        )) {
                            return;
                        }

                        for (BranchResponse branch : branches) {
                            if (branch == null
                                    || !isValidUuid(branch.getId())) {
                                continue;
                            }

                            String name = normalizeValue(
                                    branch.getName()
                            );

                            if (name != null) {
                                branchNames.put(
                                        branch.getId()
                                                .trim()
                                                .toLowerCase(Locale.ROOT),
                                        name
                                );
                            }
                        }

                        displayFavorites(result);
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (isCurrentLoad(
                                requestVersion,
                                userId
                        )) {
                            displayFavorites(result);
                        }
                    }
                }
        );
    }

    private void displayFavorites(
            @NonNull List<Barber> result
    ) {
        isLoading = false;

        favoriteBarbers.clear();
        favoriteBarbers.addAll(result);

        favoriteBarberAdapter.submitList(
                new ArrayList<>(favoriteBarbers)
        );

        updateFavoriteCount();
        showFavoriteContent();
    }

    private void showLoading() {
        progressCustomerFavoriteBarbers.setVisibility(
                View.VISIBLE
        );

        recyclerCustomerFavoriteBarbers.setVisibility(
                View.GONE
        );

        layoutEmptyCustomerFavoriteBarbers.setVisibility(
                View.GONE
        );

        layoutErrorCustomerFavoriteBarbers.setVisibility(
                View.GONE
        );
    }

    private void updateFavoriteCount() {
        txtCustomerFavoriteBarbersCount.setText(
                String.format(
                        Locale.getDefault(),
                        "%d Barber",
                        favoriteBarbers.size()
                )
        );
    }

    private void showFavoriteContent() {
        progressCustomerFavoriteBarbers.setVisibility(
                View.GONE
        );

        layoutErrorCustomerFavoriteBarbers.setVisibility(
                View.GONE
        );

        if (favoriteBarbers.isEmpty()) {
            showEmptyState();
            return;
        }

        layoutEmptyCustomerFavoriteBarbers.setVisibility(
                View.GONE
        );

        recyclerCustomerFavoriteBarbers.setVisibility(
                View.VISIBLE
        );
    }

    private void showEmptyState() {
        recyclerCustomerFavoriteBarbers.setVisibility(
                View.GONE
        );

        layoutEmptyCustomerFavoriteBarbers.setVisibility(
                View.VISIBLE
        );

        txtEmptyCustomerFavoriteTitle.setText(
                "Chưa có Barber yêu thích"
        );

        txtEmptyCustomerFavoriteMessage.setText(
                "Hãy khám phá các Barber và nhấn biểu tượng trái tim để lưu vào danh sách yêu thích."
        );

        btnCustomerFavoriteExploreBarbers.setVisibility(
                View.VISIBLE
        );
    }

    private void showLoadingError(
            @NonNull String message
    ) {
        isLoading = false;

        progressCustomerFavoriteBarbers.setVisibility(
                View.GONE
        );

        favoriteBarbers.clear();

        favoriteBarberAdapter.submitList(
                new ArrayList<>()
        );

        updateFavoriteCount();

        recyclerCustomerFavoriteBarbers.setVisibility(
                View.GONE
        );

        layoutEmptyCustomerFavoriteBarbers.setVisibility(
                View.GONE
        );

        layoutErrorCustomerFavoriteBarbers.setVisibility(
                View.VISIBLE
        );

        txtErrorCustomerFavoriteBarbers.setText(
                message
        );
    }

    private void openBarberDetail(
            @Nullable Barber barber
    ) {
        if (isLoading
                || isRemoving
                || !ensureCustomerSession()
                || barber == null) {
            return;
        }

        if (!isValidUuid(barber.getId())) {
            showToast(
                    "Thông tin Barber không hợp lệ."
            );
            return;
        }

        if (!barber.isActive()) {
            showToast(
                    "Barber này hiện không hoạt động. Bạn vẫn có thể bỏ yêu thích."
            );
            return;
        }

        Intent intent = new Intent(
                this,
                CustomerBarberDetailActivity.class
        );

        intent.putExtra(
                CustomerBarberDetailActivity.EXTRA_BARBER_ID,
                barber.getId()
        );

        startActivity(intent);
    }

    private void confirmRemoveFavorite(
            @Nullable Barber barber
    ) {
        if (isLoading
                || isRemoving
                || !ensureCustomerSession()
                || barber == null) {
            return;
        }

        if (!isValidUuid(barber.getId())) {
            showToast(
                    "Thông tin Barber không hợp lệ."
            );
            return;
        }

        String name = normalizeValue(
                barber.getName()
        );

        String message = "Bạn có chắc chắn muốn bỏ "
                + (name == null ? "Barber này" : name)
                + " khỏi danh sách yêu thích?";

        new MaterialAlertDialogBuilder(this)
                .setTitle("Bỏ Barber yêu thích")
                .setMessage(message)
                .setNegativeButton(
                        "Giữ lại",
                        (dialog, which) -> dialog.dismiss()
                )
                .setPositiveButton(
                        "Bỏ yêu thích",
                        (dialog, which) ->
                                performRemoveFavorite(
                                        barber.getId()
                                )
                )
                .show();
    }

    private void performRemoveFavorite(
            @NonNull String barberId
    ) {
        if (isLoading
                || isRemoving
                || !ensureCustomerSession()) {
            return;
        }

        final String userId = sessionManager.getUserId();
        final int requestVersion = ++removeRequestVersion;

        isRemoving = true;
        loadRequestVersion++;

        if (favoritesCall != null) {
            favoritesCall.cancel();
        }

        showLoading();

        try {
            FavoriteApi api = RetrofitClient
                    .getAuthenticatedInstance(
                            getApplicationContext()
                    )
                    .create(FavoriteApi.class);

            removeCall = api.removeFavoriteBarber(
                    barberId
            );

            removeCall.enqueue(
                    new Callback<ApiResponse<JsonObject>>() {

                        @Override
                        public void onResponse(
                                @NonNull Call<ApiResponse<JsonObject>> call,
                                @NonNull Response<ApiResponse<JsonObject>> response
                        ) {
                            if (!isCurrentRemoval(
                                    requestVersion,
                                    userId
                            )) {
                                return;
                            }

                            isRemoving = false;

                            ApiResponse<JsonObject> body =
                                    response.body();

                            boolean removed =
                                    response.isSuccessful()
                                            && body != null
                                            && body.isSuccess()
                                            && body.getData() != null
                                            && body.getData().has("removed")
                                            && body.getData()
                                            .get("removed")
                                            .isJsonPrimitive()
                                            && body.getData()
                                            .get("removed")
                                            .getAsBoolean();

                            showToast(
                                    removed
                                            ? "Đã bỏ Barber khỏi danh sách yêu thích."
                                            : getHttpError(response.code())
                            );

                            loadFavoriteBarbers();
                        }

                        @Override
                        public void onFailure(
                                @NonNull Call<ApiResponse<JsonObject>> call,
                                @NonNull Throwable throwable
                        ) {
                            if (!isCurrentRemoval(
                                    requestVersion,
                                    userId
                            )) {
                                return;
                            }

                            isRemoving = false;

                            showToast(
                                    "Không thể xác nhận bỏ yêu thích. Đang tải lại danh sách."
                            );

                            loadFavoriteBarbers();
                        }
                    }
            );

        } catch (RuntimeException exception) {
            isRemoving = false;

            showToast(
                    "Không thể khởi tạo yêu cầu bỏ yêu thích."
            );

            loadFavoriteBarbers();
        }
    }

    private void openBarberList() {
        if (!ensureCustomerSession()) {
            return;
        }

        startActivity(
                new Intent(
                        this,
                        CustomerBarberListActivity.class
                )
        );
    }

    private boolean ensureCustomerSession() {
        if (sessionManager.isCustomer()
                && sessionManager.hasAuthenticatedSession()) {
            return true;
        }

        openLogin();
        return false;
    }

    private boolean isCurrentLoad(
            int version,
            @NonNull String userId
    ) {
        return !isFinishing()
                && !isDestroyed()
                && !isRedirectingToLogin
                && !isRemoving
                && version == loadRequestVersion
                && sessionManager.isCustomer()
                && sessionManager.hasAuthenticatedSession()
                && userId.equals(
                sessionManager.getUserId()
        );
    }

    private boolean isCurrentRemoval(
            int version,
            @NonNull String userId
    ) {
        return !isFinishing()
                && !isDestroyed()
                && !isRedirectingToLogin
                && isRemoving
                && version == removeRequestVersion
                && sessionManager.isCustomer()
                && sessionManager.hasAuthenticatedSession()
                && userId.equals(
                sessionManager.getUserId()
        );
    }

    @NonNull
    private String getHttpError(int code) {
        if (code == 401) {
            return "Phiên đăng nhập không còn hợp lệ. Vui lòng đăng nhập lại.";
        }

        if (code == 403) {
            return "Tài khoản không có quyền truy cập danh sách yêu thích.";
        }

        if (code == 404) {
            return "Mục yêu thích không còn tồn tại. Đang đồng bộ lại danh sách.";
        }

        if (code == 429) {
            return "Bạn đang gửi quá nhiều yêu cầu. Vui lòng thử lại sau.";
        }

        if (code >= 500) {
            return "Máy chủ đang gặp sự cố. Vui lòng thử lại sau.";
        }

        return "Yêu cầu không thành công (HTTP "
                + code
                + ").";
    }

    private void openLogin() {
        if (isRedirectingToLogin) {
            return;
        }

        isRedirectingToLogin = true;

        Intent intent = new Intent(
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

    private void showToast(
            @NonNull String message
    ) {
        Toast.makeText(
                this,
                message,
                Toast.LENGTH_LONG
        ).show();
    }

    @Nullable
    private String normalizeValue(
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

    private boolean isValidUuid(
            @Nullable String value
    ) {
        return value != null
                && UUID_PATTERN.matcher(
                value.trim()
        ).matches();
    }

    private final class RemoteFavoriteBarberAdapter
            extends CustomerFavoriteBarberAdapter {

        private RemoteFavoriteBarberAdapter(
                @NonNull OnFavoriteBarberActionListener listener
        ) {
            super(listener);
        }

        @Override
        public void onBindViewHolder(
                @NonNull FavoriteBarberViewHolder holder,
                int position
        ) {
            super.onBindViewHolder(holder, position);

            if (position < 0
                    || position >= favoriteBarbers.size()) {
                return;
            }

            Barber barber = favoriteBarbers.get(position);

            TextView branchView = holder.itemView.findViewById(
                    R.id.txtCustomerFavoriteBarberBranch
            );

            TextView nameView = holder.itemView.findViewById(
                    R.id.txtCustomerFavoriteBarberName
            );

            if (branchView != null) {
                String branchName = branchNames.get(
                        barber.getBranchId()
                                .trim()
                                .toLowerCase(Locale.ROOT)
                );

                branchView.setText(
                        branchName == null
                                ? "Chưa có thông tin chi nhánh"
                                : branchName
                );
            }

            if (nameView != null && !barber.isActive()) {
                nameView.setText(
                        barber.getName()
                                + " (Ngừng hoạt động)"
                );
            }
        }
    }
}
