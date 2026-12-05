
package com.example.barber_shop.ui.admin.branch;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.NestedScrollView;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.dto.response.BranchResponse;
import com.example.barber_shop.data.repository.AdminBranchRemoteRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

public class AdminBranchDetailActivity extends AppCompatActivity {

    public static final String EXTRA_BRANCH_ID =
            "extra_admin_branch_id";

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private static final TimeZone VIETNAM_TIME_ZONE =
            TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    private static final int MAX_IMAGE_BYTES =
            5 * 1024 * 1024;

    private static final int MAX_IMAGE_DIMENSION = 8192;

    private static final int TARGET_IMAGE_SIZE = 768;

    private static final OkHttpClient IMAGE_CLIENT =
            new OkHttpClient.Builder()
                    .connectTimeout(10, TimeUnit.SECONDS)
                    .readTimeout(15, TimeUnit.SECONDS)
                    .callTimeout(20, TimeUnit.SECONDS)
                    .build();

    private MaterialToolbar toolbarAdminBranchDetail;

    private NestedScrollView scrollAdminBranchDetailContent;

    private ImageView imgAdminBranchDetail;

    private TextView txtAdminBranchDetailName;
    private TextView txtAdminBranchDetailCode;
    private TextView txtAdminBranchDetailStatus;
    private TextView txtAdminBranchDetailAddress;
    private TextView txtAdminBranchDetailPhone;
    private TextView txtAdminBranchDetailWorkingHours;
    private TextView txtAdminBranchDetailDescription;
    private TextView txtAdminBranchDetailRating;
    private TextView txtAdminBranchDetailStatusDescription;
    private TextView txtAdminBranchDetailCreatedAt;
    private TextView txtAdminBranchDetailUpdatedAt;

    private MaterialCardView cardAdminBranchDetailStatus;

    private View layoutAdminBranchDetailLoading;
    private View layoutAdminBranchDetailNotFound;
    private View layoutAdminBranchDetailError;
    private View layoutAdminBranchDetailActions;

    private TextView txtAdminBranchDetailErrorMessage;

    private View btnAdminBranchDetailBackToList;
    private View btnAdminBranchDetailRetry;
    private View btnAdminBranchDetailEdit;
    private TextView btnAdminBranchDetailToggleStatus;

    private ProgressBar progressAdminBranchDetailAction;

    private SessionManager sessionManager;

    @Nullable
    private BranchResponse currentBranch;

    @Nullable
    private String branchId;

    @Nullable
    private Call imageCall;

    private boolean isRedirectingToLogin;
    private boolean isUpdatingStatus;

    private int loadRequestVersion;

    private enum DetailState {
        LOADING,
        CONTENT,
        NOT_FOUND,
        ERROR
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sessionManager =
                new SessionManager(this);

        if (!hasValidAdminSession()) {
            openLogin();
            return;
        }

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_admin_branch_detail
        );

        setupWindowInsets();

        initViews();

        readBranchId();

        setupListeners();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (isFinishing()
                || isDestroyed()
                || isRedirectingToLogin) {
            return;
        }

        if (!ensureAdminSession()) {
            return;
        }

        if (!isUpdatingStatus) {
            loadBranch();
        }
    }

    private void setupWindowInsets() {

        View root = findViewById(
                R.id.adminBranchDetailRoot
        );

        int initialLeft = root.getPaddingLeft();
        int initialTop = root.getPaddingTop();
        int initialRight = root.getPaddingRight();
        int initialBottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (view, windowInsets) -> {

                    Insets insets =
                            windowInsets.getInsets(
                                    WindowInsetsCompat
                                            .Type.systemBars()
                            );

                    view.setPadding(
                            initialLeft + insets.left,
                            initialTop + insets.top,
                            initialRight + insets.right,
                            initialBottom + insets.bottom
                    );

                    return windowInsets;
                }
        );

        ViewCompat.requestApplyInsets(root);
    }

    private void initViews() {

        toolbarAdminBranchDetail = findViewById(
                R.id.toolbarAdminBranchDetail
        );

        scrollAdminBranchDetailContent = findViewById(
                R.id.scrollAdminBranchDetailContent
        );

        imgAdminBranchDetail = findViewById(
                R.id.imgAdminBranchDetail
        );

        txtAdminBranchDetailName = findViewById(
                R.id.txtAdminBranchDetailName
        );

        txtAdminBranchDetailCode = findViewById(
                R.id.txtAdminBranchDetailCode
        );

        txtAdminBranchDetailStatus = findViewById(
                R.id.txtAdminBranchDetailStatus
        );

        txtAdminBranchDetailAddress = findViewById(
                R.id.txtAdminBranchDetailAddress
        );

        txtAdminBranchDetailPhone = findViewById(
                R.id.txtAdminBranchDetailPhone
        );

        txtAdminBranchDetailWorkingHours = findViewById(
                R.id.txtAdminBranchDetailWorkingHours
        );

        txtAdminBranchDetailDescription = findViewById(
                R.id.txtAdminBranchDetailDescription
        );

        txtAdminBranchDetailRating = findViewById(
                R.id.txtAdminBranchDetailRating
        );

        txtAdminBranchDetailStatusDescription = findViewById(
                R.id.txtAdminBranchDetailStatusDescription
        );

        txtAdminBranchDetailCreatedAt = findViewById(
                R.id.txtAdminBranchDetailCreatedAt
        );

        txtAdminBranchDetailUpdatedAt = findViewById(
                R.id.txtAdminBranchDetailUpdatedAt
        );

        cardAdminBranchDetailStatus = findViewById(
                R.id.cardAdminBranchDetailStatus
        );

        layoutAdminBranchDetailLoading = findViewById(
                R.id.layoutAdminBranchDetailLoading
        );

        layoutAdminBranchDetailNotFound = findViewById(
                R.id.layoutAdminBranchDetailNotFound
        );

        layoutAdminBranchDetailError = findViewById(
                R.id.layoutAdminBranchDetailError
        );

        layoutAdminBranchDetailActions = findViewById(
                R.id.layoutAdminBranchDetailActions
        );

        txtAdminBranchDetailErrorMessage = findViewById(
                R.id.txtAdminBranchDetailErrorMessage
        );

        btnAdminBranchDetailBackToList = findViewById(
                R.id.btnAdminBranchDetailBackToList
        );

        btnAdminBranchDetailRetry = findViewById(
                R.id.btnAdminBranchDetailRetry
        );

        btnAdminBranchDetailEdit = findViewById(
                R.id.btnAdminBranchDetailEdit
        );

        btnAdminBranchDetailToggleStatus = findViewById(
                R.id.btnAdminBranchDetailToggleStatus
        );

        progressAdminBranchDetailAction = findViewById(
                R.id.progressAdminBranchDetailAction
        );
    }

    private void readBranchId() {

        Intent intent = getIntent();

        if (intent == null) {
            branchId = null;
            return;
        }

        String receivedId =
                intent.getStringExtra(EXTRA_BRANCH_ID);

        branchId = isBlank(receivedId)
                ? null
                : receivedId.trim();
    }

    private void setupListeners() {

        toolbarAdminBranchDetail
                .setNavigationOnClickListener(
                        view -> getOnBackPressedDispatcher()
                                .onBackPressed()
                );

        btnAdminBranchDetailBackToList
                .setOnClickListener(
                        view -> finish()
                );

        btnAdminBranchDetailRetry
                .setOnClickListener(
                        view -> loadBranch()
                );

        btnAdminBranchDetailEdit
                .setOnClickListener(
                        view -> openEditBranch()
                );

        btnAdminBranchDetailToggleStatus
                .setOnClickListener(
                        view -> confirmToggleBranchStatus()
                );
    }

    private void loadBranch() {

        if (!ensureAdminSession()
                || isUpdatingStatus) {
            return;
        }

        if (isBlank(branchId)) {

            currentBranch = null;

            showDetailState(
                    DetailState.NOT_FOUND
            );

            return;
        }

        int requestVersion =
                ++loadRequestVersion;

        SessionManager.SessionSnapshot snapshot =
                sessionManager.getSessionSnapshot();

        currentBranch = null;

        cancelImageRequest();

        showDetailState(
                DetailState.LOADING
        );

        AdminBranchRemoteRepository.getBranchById(
                this,
                branchId,
                new AdminBranchRemoteRepository
                        .ResultCallback<BranchResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull BranchResponse branch
                    ) {
                        if (!canHandleResult(
                                requestVersion,
                                snapshot
                        )) {
                            return;
                        }

                        if (!branch.getId()
                                .equalsIgnoreCase(branchId)) {

                            showLoadError(
                                    "Dữ liệu chi nhánh trả về không chính xác."
                            );

                            return;
                        }

                        currentBranch = branch;

                        bindBranch(branch);

                        showDetailState(
                                DetailState.CONTENT
                        );

                        scrollAdminBranchDetailContent
                                .scrollTo(0, 0);
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canHandleResult(
                                requestVersion,
                                snapshot
                        )) {
                            return;
                        }

                        currentBranch = null;

                        if (isNotFoundError(message)) {

                            showDetailState(
                                    DetailState.NOT_FOUND
                            );

                            return;
                        }

                        showLoadError(message);
                    }
                }
        );
    }

    private void bindBranch(
            @NonNull BranchResponse branch
    ) {
        txtAdminBranchDetailName.setText(
                getDisplayText(
                        branch.getName(),
                        "Chưa có tên chi nhánh"
                )
        );

        txtAdminBranchDetailCode.setText(
                "Mã chi nhánh: "
                        + getDisplayText(
                        branch.getId(),
                        "—"
                )
        );

        txtAdminBranchDetailAddress.setText(
                getDisplayText(
                        branch.getAddress(),
                        "Chưa cập nhật địa chỉ"
                )
        );

        txtAdminBranchDetailPhone.setText(
                getDisplayText(
                        branch.getPhoneNumber(),
                        "Chưa cập nhật số điện thoại"
                )
        );

        txtAdminBranchDetailWorkingHours.setText(
                formatWorkingHours(
                        branch.getOpeningTime(),
                        branch.getClosingTime()
                )
        );

        txtAdminBranchDetailDescription.setText(
                getDisplayText(
                        branch.getDescription(),
                        "Chưa có mô tả chi nhánh"
                )
        );

        txtAdminBranchDetailCreatedAt.setText(
                formatDateTime(
                        branch.getCreatedAt()
                )
        );

        txtAdminBranchDetailUpdatedAt.setText(
                formatDateTime(
                        branch.getUpdatedAt()
                )
        );

        txtAdminBranchDetailRating.setVisibility(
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
        int surfaceColor = ContextCompat.getColor(
                this,
                R.color.surface
        );

        int statusColor;

        String statusLabel;

        String statusDescription;

        String actionLabel;

        if (AdminBranchRemoteRepository
                .STATUS_ACTIVE.equals(status)) {

            statusLabel = "Đang hoạt động";

            statusDescription =
                    "Chi nhánh đang được phép hoạt động "
                            + "và tiếp nhận lịch hẹn theo "
                            + "các điều kiện của hệ thống.";

            actionLabel = "Ngừng hoạt động";

            statusColor = ContextCompat.getColor(
                    this,
                    R.color.status_completed
            );

        } else if (AdminBranchRemoteRepository
                .STATUS_INACTIVE.equals(status)) {

            statusLabel = "Ngừng hoạt động";

            statusDescription =
                    "Chi nhánh hiện đã ngừng hoạt động "
                            + "và không tiếp nhận lịch hẹn mới.";

            actionLabel = "Kích hoạt";

            statusColor = ContextCompat.getColor(
                    this,
                    R.color.status_cancelled
            );

        } else {

            statusLabel = "Chưa xác định";

            statusDescription =
                    "Không thể xác định trạng thái chi nhánh.";

            actionLabel = "Thay đổi trạng thái";

            statusColor = ContextCompat.getColor(
                    this,
                    R.color.text_secondary
            );
        }

        txtAdminBranchDetailStatus.setText(
                statusLabel
        );

        txtAdminBranchDetailStatus.setTextColor(
                statusColor
        );

        cardAdminBranchDetailStatus
                .setCardBackgroundColor(
                        ColorUtils.blendARGB(
                                surfaceColor,
                                statusColor,
                                0.12f
                        )
                );

        txtAdminBranchDetailStatusDescription.setText(
                statusDescription
        );

        btnAdminBranchDetailToggleStatus.setText(
                actionLabel
        );

        setActionLoading(
                isUpdatingStatus
        );
    }

    private void showDetailState(
            @NonNull DetailState state
    ) {
        boolean isContent =
                state == DetailState.CONTENT;

        boolean isLoading =
                state == DetailState.LOADING;

        boolean isNotFound =
                state == DetailState.NOT_FOUND;

        boolean isError =
                state == DetailState.ERROR;

        scrollAdminBranchDetailContent.setVisibility(
                isContent
                        ? View.VISIBLE
                        : View.GONE
        );

        layoutAdminBranchDetailLoading.setVisibility(
                isLoading
                        ? View.VISIBLE
                        : View.GONE
        );

        layoutAdminBranchDetailNotFound.setVisibility(
                isNotFound
                        ? View.VISIBLE
                        : View.GONE
        );

        layoutAdminBranchDetailError.setVisibility(
                isError
                        ? View.VISIBLE
                        : View.GONE
        );

        layoutAdminBranchDetailActions.setVisibility(
                isContent
                        ? View.VISIBLE
                        : View.GONE
        );

        btnAdminBranchDetailRetry.setEnabled(
                !isLoading
        );
    }

    private void showLoadError(
            @Nullable String message
    ) {
        txtAdminBranchDetailErrorMessage.setText(
                getDisplayText(
                        message,
                        "Không thể tải thông tin chi nhánh. "
                                + "Vui lòng thử lại."
                )
        );

        showDetailState(
                DetailState.ERROR
        );
    }

    private boolean isNotFoundError(
            @Nullable String message
    ) {
        if (isBlank(message)) {
            return false;
        }

        String normalized = message.trim();

        return "Branch not found"
                .equalsIgnoreCase(normalized)
                || "Không tìm thấy chi nhánh."
                .equalsIgnoreCase(normalized);
    }

    private void openEditBranch() {

        if (!ensureAdminSession()
                || isUpdatingStatus
                || currentBranch == null) {
            return;
        }

        String selectedBranchId =
                currentBranch.getId();

        if (isBlank(selectedBranchId)) {

            Toast.makeText(
                    this,
                    "Không tìm thấy mã chi nhánh cần chỉnh sửa.",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        Intent intent = new Intent(
                this,
                AdminBranchFormActivity.class
        );

        intent.putExtra(
                AdminBranchFormActivity.EXTRA_BRANCH_ID,
                selectedBranchId.trim()
        );

        startActivity(intent);
    }

    private void confirmToggleBranchStatus() {

        if (!ensureAdminSession()
                || isUpdatingStatus
                || currentBranch == null) {
            return;
        }

        BranchResponse branch =
                currentBranch;

        if (!hasKnownStatus(
                branch.getStatus()
        )) {

            Toast.makeText(
                    this,
                    "Trạng thái chi nhánh không hợp lệ.",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        boolean isDeactivating =
                branch.isActive();

        String targetStatus =
                isDeactivating
                        ? AdminBranchRemoteRepository.STATUS_INACTIVE
                        : AdminBranchRemoteRepository.STATUS_ACTIVE;

        String title =
                isDeactivating
                        ? "Ngừng hoạt động chi nhánh?"
                        : "Kích hoạt lại chi nhánh?";

        String message;

        if (isDeactivating) {

            message =
                    "Bạn có muốn ngừng hoạt động chi nhánh \""
                            + branch.getName()
                            + "\" không?\n\n"
                            + "Hệ thống sẽ kiểm tra các lịch hẹn "
                            + "liên quan trước khi thực hiện.";

        } else {

            message =
                    "Bạn có muốn kích hoạt lại chi nhánh \""
                            + branch.getName()
                            + "\" không?\n\n"
                            + "Chi nhánh có thể tiếp nhận lịch hẹn "
                            + "khi đáp ứng các điều kiện của hệ thống.";
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setMessage(message)
                .setNegativeButton(
                        "Hủy",
                        (dialog, which) -> dialog.dismiss()
                )
                .setPositiveButton(
                        isDeactivating
                                ? "Ngừng hoạt động"
                                : "Kích hoạt",
                        (dialog, which) -> updateBranchStatus(
                                branch.getId(),
                                targetStatus
                        )
                )
                .show();
    }

    private void updateBranchStatus(
            @NonNull String targetBranchId,
            @NonNull String newStatus
    ) {
        if (!ensureAdminSession()
                || isUpdatingStatus
                || currentBranch == null) {
            return;
        }

        if (!targetBranchId.equalsIgnoreCase(
                currentBranch.getId()
        )) {
            return;
        }

        if (!hasKnownStatus(newStatus)
                || newStatus.equals(
                currentBranch.getStatus()
        )) {
            return;
        }

        int requestVersion =
                ++loadRequestVersion;

        SessionManager.SessionSnapshot snapshot =
                sessionManager.getSessionSnapshot();

        isUpdatingStatus = true;

        setActionLoading(true);

        AdminBranchRemoteRepository.updateBranchStatus(
                this,
                targetBranchId,
                newStatus,
                new AdminBranchRemoteRepository
                        .ResultCallback<BranchResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull BranchResponse branch
                    ) {
                        if (!canHandleResult(
                                requestVersion,
                                snapshot
                        )) {
                            return;
                        }

                        isUpdatingStatus = false;

                        if (!targetBranchId.equalsIgnoreCase(
                                branch.getId()
                        ) || !newStatus.equals(
                                branch.getStatus()
                        )) {

                            setActionLoading(false);

                            showActionError(
                                    "Không thể xác nhận trạng thái mới. "
                                            + "Hệ thống sẽ tải lại thông tin."
                            );

                            loadBranch();

                            return;
                        }

                        currentBranch = branch;

                        bindBranch(branch);

                        showDetailState(
                                DetailState.CONTENT
                        );

                        setActionLoading(false);

                        String message =
                                branch.isActive()
                                        ? "Đã kích hoạt chi nhánh."
                                        : "Đã ngừng hoạt động chi nhánh.";

                        Toast.makeText(
                                AdminBranchDetailActivity.this,
                                message,
                                Toast.LENGTH_SHORT
                        ).show();
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canHandleResult(
                                requestVersion,
                                snapshot
                        )) {
                            return;
                        }

                        isUpdatingStatus = false;

                        setActionLoading(false);

                        showActionError(message);
                    }
                }
        );
    }

    private void showActionError(
            @Nullable String message
    ) {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Không thể cập nhật chi nhánh")
                .setMessage(
                        getDisplayText(
                                message,
                                "Không thể xác nhận kết quả cập nhật. "
                                        + "Vui lòng thử lại."
                        )
                )
                .setPositiveButton(
                        "Đóng",
                        (dialog, which) -> dialog.dismiss()
                )
                .show();
    }

    private void setActionLoading(
            boolean loading
    ) {
        progressAdminBranchDetailAction.setVisibility(
                loading
                        ? View.VISIBLE
                        : View.GONE
        );

        btnAdminBranchDetailEdit.setEnabled(
                !loading
                        && currentBranch != null
        );

        btnAdminBranchDetailToggleStatus.setEnabled(
                !loading
                        && currentBranch != null
                        && hasKnownStatus(
                        currentBranch.getStatus()
                )
        );
    }

    private boolean hasKnownStatus(
            @Nullable String status
    ) {
        return AdminBranchRemoteRepository
                .STATUS_ACTIVE.equals(status)
                || AdminBranchRemoteRepository
                .STATUS_INACTIVE.equals(status);
    }

    private void bindBranchImage(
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

        SessionManager.SessionSnapshot snapshot =
                sessionManager.getSessionSnapshot();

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
                            runOnUiThread(() -> {

                                if (!canHandleImageResult(
                                        call,
                                        snapshot
                                )) {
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

                            runOnUiThread(() -> {

                                if (!canHandleImageResult(
                                        call,
                                        snapshot
                                )) {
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

    private boolean canHandleImageResult(
            @NonNull Call call,
            @Nullable SessionManager.SessionSnapshot snapshot
    ) {
        return imageCall == call
                && !call.isCanceled()
                && !isFinishing()
                && !isDestroyed()
                && !isRedirectingToLogin
                && snapshot != null
                && sessionManager.isCurrentSession(snapshot);
    }

    private void showDefaultImage() {

        int padding = Math.round(
                48 * getResources()
                        .getDisplayMetrics().density
        );

        imgAdminBranchDetail.setPadding(
                padding,
                padding,
                padding,
                padding
        );

        imgAdminBranchDetail.setScaleType(
                ImageView.ScaleType.FIT_CENTER
        );

        imgAdminBranchDetail.setImageResource(
                R.drawable.ic_guest_nav_branch
        );

        imgAdminBranchDetail.setColorFilter(
                ContextCompat.getColor(
                        this,
                        R.color.primary
                )
        );
    }

    private void showLoadedImage(
            @NonNull Bitmap bitmap
    ) {
        imgAdminBranchDetail.clearColorFilter();

        imgAdminBranchDetail.setImageTintList(null);

        imgAdminBranchDetail.setPadding(
                0,
                0,
                0,
                0
        );

        imgAdminBranchDetail.setScaleType(
                ImageView.ScaleType.CENTER_CROP
        );

        imgAdminBranchDetail.setImageBitmap(
                bitmap
        );
    }

    @Nullable
    private static Bitmap decodeImage(
            @Nullable ResponseBody body
    ) throws IOException {

        if (body == null) {
            return null;
        }

        if (body.contentLength() > MAX_IMAGE_BYTES) {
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

    private void cancelImageRequest() {

        Call currentCall =
                imageCall;

        imageCall = null;

        if (currentCall != null) {
            currentCall.cancel();
        }
    }

    @NonNull
    private String formatWorkingHours(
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
    private String formatTime(
            @NonNull String value
    ) {
        String time = value.trim();

        return time.length() >= 5
                ? time.substring(0, 5)
                : time;
    }

    @NonNull
    private String formatDateTime(
            @Nullable String value
    ) {
        if (isBlank(value)) {
            return "—";
        }

        String normalized =
                value.trim();

        String[] patterns = {
                "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
                "yyyy-MM-dd'T'HH:mm:ssXXX"
        };

        for (String pattern : patterns) {

            SimpleDateFormat inputFormat =
                    new SimpleDateFormat(
                            pattern,
                            Locale.US
                    );

            inputFormat.setLenient(false);

            ParsePosition position =
                    new ParsePosition(0);

            Date date = inputFormat.parse(
                    normalized,
                    position
            );

            if (date == null
                    || position.getIndex()
                    != normalized.length()) {

                continue;
            }

            SimpleDateFormat outputFormat =
                    new SimpleDateFormat(
                            "HH:mm - dd/MM/yyyy",
                            VIETNAM_LOCALE
                    );

            outputFormat.setTimeZone(
                    VIETNAM_TIME_ZONE
            );

            return outputFormat.format(date);
        }

        return "—";
    }

    @NonNull
    private String getDisplayText(
            @Nullable String value,
            @NonNull String fallback
    ) {
        return isBlank(value)
                ? fallback
                : value.trim();
    }

    private boolean isBlank(
            @Nullable String value
    ) {
        return value == null
                || value.trim().isEmpty();
    }

    private boolean canHandleResult(
            int requestVersion,
            @Nullable SessionManager.SessionSnapshot snapshot
    ) {
        if (isFinishing()
                || isDestroyed()
                || isRedirectingToLogin
                || requestVersion != loadRequestVersion) {

            return false;
        }

        if (!ensureAdminSession()) {
            return false;
        }

        if (snapshot == null
                || !sessionManager.isCurrentSession(snapshot)) {

            finish();

            return false;
        }

        return true;
    }

    private boolean hasValidAdminSession() {

        if (sessionManager == null
                || !sessionManager.isAdmin()
                || !sessionManager.hasAuthenticatedSession()) {

            return false;
        }

        String userId =
                sessionManager.getUserId();

        return !isBlank(userId);
    }

    private boolean ensureAdminSession() {

        if (hasValidAdminSession()) {
            return true;
        }

        openLogin();

        return false;
    }

    private void openLogin() {

        if (isRedirectingToLogin) {
            return;
        }

        isRedirectingToLogin = true;

        ++loadRequestVersion;

        cancelImageRequest();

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

    @Override
    protected void onDestroy() {

        ++loadRequestVersion;

        cancelImageRequest();

        super.onDestroy();
    }
}
