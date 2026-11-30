
package com.example.barber_shop.ui.admin.schedule;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.ArrayAdapter;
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
import com.example.barber_shop.data.model.BarberTimeOff;
import com.example.barber_shop.data.model.Branch;
import com.example.barber_shop.data.repository.BarberRepository;
import com.example.barber_shop.data.repository.BarberTimeOffRepository;
import com.example.barber_shop.data.repository.BranchRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AdminTimeOffApprovalActivity extends AppCompatActivity {

    private static final String TAG = "AdminTimeOffApproval";

    private static final String STATE_BRANCH_ID =
            "state_admin_time_off_branch_id";

    private static final String STATE_STATUS =
            "state_admin_time_off_status";

    private static final String STATUS_ALL = "ALL";

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    private final List<BarberTimeOff> allRequests =
            new ArrayList<>();

    private final List<Barber> allBarbers =
            new ArrayList<>();

    private final List<Branch> allBranches =
            new ArrayList<>();

    private final List<FilterOption> branchOptions =
            new ArrayList<>();

    private final List<FilterOption> statusOptions =
            new ArrayList<>();

    private final Map<String, String> barberBranchIds =
            new HashMap<>();

    private SessionManager sessionManager;

    private AdminTimeOffApprovalAdapter timeOffAdapter;

    private MaterialToolbar toolbarAdminTimeOffApproval;

    private MaterialAutoCompleteTextView actAdminTimeOffBranch;
    private MaterialAutoCompleteTextView actAdminTimeOffStatus;

    private RecyclerView recyclerAdminTimeOffRequests;

    private TextView txtAdminTimeOffPendingCount;
    private TextView txtAdminTimeOffApprovedCount;
    private TextView txtAdminTimeOffRejectedCount;
    private TextView txtAdminTimeOffResultCount;
    private TextView txtAdminTimeOffEmptyTitle;
    private TextView txtAdminTimeOffEmptyMessage;
    private TextView txtAdminTimeOffErrorMessage;

    private ProgressBar progressAdminTimeOffHeader;

    private MaterialButton btnAdminTimeOffRefresh;
    private MaterialButton btnAdminTimeOffRetry;

    private View layoutAdminTimeOffLoading;
    private View layoutAdminTimeOffEmpty;
    private View layoutAdminTimeOffError;

    private String selectedBranchId = "";
    private String selectedStatus = STATUS_ALL;

    private int requestVersion;

    private boolean viewsInitialized;
    private boolean hasResumedOnce;
    private boolean redirectingToLogin;
    private boolean loading;
    private boolean processing;
    private boolean dataReady;

    private enum ContentState {
        LOADING,
        LIST,
        EMPTY,
        ERROR
    }

    private static final class FilterOption {

        private final String id;
        private final String label;

        private FilterOption(
                @NonNull String id,
                @NonNull String label
        ) {
            this.id = id;
            this.label = label;
        }
    }

    @Override
    protected void onCreate(
            @Nullable Bundle savedInstanceState
    ) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);

        if (!ensureAdminSession()) {
            return;
        }

        if (savedInstanceState != null) {
            selectedBranchId = safeText(
                    savedInstanceState.getString(STATE_BRANCH_ID)
            );

            String savedStatus = savedInstanceState.getString(
                    STATE_STATUS,
                    STATUS_ALL
            );

            selectedStatus = isValidFilterStatus(savedStatus)
                    ? savedStatus
                    : STATUS_ALL;
        }

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_admin_time_off_approval
        );

        setupWindowInsets();
        initViews();
        setupRecyclerView();
        setupFilters();
        setupListeners();

        viewsInitialized = true;

        loadRequests();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (!viewsInitialized || redirectingToLogin) {
            return;
        }

        if (!ensureAdminSession()) {
            return;
        }

        if (hasResumedOnce && !processing) {
            loadRequests();
        }

        hasResumedOnce = true;
    }

    private void setupWindowInsets() {
        View root = findViewById(
                R.id.adminTimeOffApprovalRoot
        );

        int initialLeft = root.getPaddingLeft();
        int initialTop = root.getPaddingTop();
        int initialRight = root.getPaddingRight();
        int initialBottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (view, windowInsets) -> {
                    Insets insets = windowInsets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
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
        toolbarAdminTimeOffApproval = findViewById(
                R.id.toolbarAdminTimeOffApproval
        );

        actAdminTimeOffBranch = findViewById(
                R.id.actAdminTimeOffBranch
        );

        actAdminTimeOffStatus = findViewById(
                R.id.actAdminTimeOffStatus
        );

        recyclerAdminTimeOffRequests = findViewById(
                R.id.recyclerAdminTimeOffRequests
        );

        txtAdminTimeOffPendingCount = findViewById(
                R.id.txtAdminTimeOffPendingCount
        );

        txtAdminTimeOffApprovedCount = findViewById(
                R.id.txtAdminTimeOffApprovedCount
        );

        txtAdminTimeOffRejectedCount = findViewById(
                R.id.txtAdminTimeOffRejectedCount
        );

        txtAdminTimeOffResultCount = findViewById(
                R.id.txtAdminTimeOffResultCount
        );

        txtAdminTimeOffEmptyTitle = findViewById(
                R.id.txtAdminTimeOffEmptyTitle
        );

        txtAdminTimeOffEmptyMessage = findViewById(
                R.id.txtAdminTimeOffEmptyMessage
        );

        txtAdminTimeOffErrorMessage = findViewById(
                R.id.txtAdminTimeOffErrorMessage
        );

        progressAdminTimeOffHeader = findViewById(
                R.id.progressAdminTimeOffHeader
        );

        btnAdminTimeOffRefresh = findViewById(
                R.id.btnAdminTimeOffRefresh
        );

        btnAdminTimeOffRetry = findViewById(
                R.id.btnAdminTimeOffRetry
        );

        layoutAdminTimeOffLoading = findViewById(
                R.id.layoutAdminTimeOffLoading
        );

        layoutAdminTimeOffEmpty = findViewById(
                R.id.layoutAdminTimeOffEmpty
        );

        layoutAdminTimeOffError = findViewById(
                R.id.layoutAdminTimeOffError
        );
    }

    private void setupRecyclerView() {
        timeOffAdapter = new AdminTimeOffApprovalAdapter(
                new AdminTimeOffApprovalAdapter.OnRequestActionListener() {

                    @Override
                    public void onRequestClick(
                            @NonNull BarberTimeOff request
                    ) {
                        showRequestDetails(request);
                    }

                    @Override
                    public void onApproveClick(
                            @NonNull BarberTimeOff request
                    ) {
                        confirmReview(
                                request,
                                BarberTimeOff.STATUS_APPROVED
                        );
                    }

                    @Override
                    public void onRejectClick(
                            @NonNull BarberTimeOff request
                    ) {
                        confirmReview(
                                request,
                                BarberTimeOff.STATUS_REJECTED
                        );
                    }
                }
        );

        recyclerAdminTimeOffRequests.setLayoutManager(
                new LinearLayoutManager(this)
        );

        recyclerAdminTimeOffRequests.setHasFixedSize(false);

        recyclerAdminTimeOffRequests.setAdapter(
                timeOffAdapter
        );
    }

    private void setupFilters() {
        branchOptions.clear();

        branchOptions.add(
                new FilterOption(
                        "",
                        "Tất cả chi nhánh"
                )
        );

        statusOptions.clear();

        statusOptions.add(
                new FilterOption(
                        STATUS_ALL,
                        "Tất cả trạng thái"
                )
        );

        statusOptions.add(
                new FilterOption(
                        BarberTimeOff.STATUS_PENDING,
                        "Chờ duyệt"
                )
        );

        statusOptions.add(
                new FilterOption(
                        BarberTimeOff.STATUS_APPROVED,
                        "Đã duyệt"
                )
        );

        statusOptions.add(
                new FilterOption(
                        BarberTimeOff.STATUS_REJECTED,
                        "Từ chối"
                )
        );

        statusOptions.add(
                new FilterOption(
                        BarberTimeOff.STATUS_CANCELLED,
                        "Đã hủy"
                )
        );

        updateDropdown(
                actAdminTimeOffBranch,
                branchOptions
        );

        updateDropdown(
                actAdminTimeOffStatus,
                statusOptions
        );

        restoreFilterLabels();
    }

    private void setupListeners() {
        toolbarAdminTimeOffApproval.setNavigationOnClickListener(
                view -> finish()
        );

        btnAdminTimeOffRefresh.setOnClickListener(
                view -> loadRequests()
        );

        btnAdminTimeOffRetry.setOnClickListener(
                view -> loadRequests()
        );

        actAdminTimeOffBranch.setOnItemClickListener(
                (parent, view, position, id) -> {
                    if (!canInteract()
                            || position < 0
                            || position >= branchOptions.size()) {
                        restoreFilterLabels();
                        return;
                    }

                    selectedBranchId = branchOptions.get(position).id;

                    restoreFilterLabels();
                    applyFilters();
                }
        );

        actAdminTimeOffStatus.setOnItemClickListener(
                (parent, view, position, id) -> {
                    if (!canInteract()
                            || position < 0
                            || position >= statusOptions.size()) {
                        restoreFilterLabels();
                        return;
                    }

                    selectedStatus = statusOptions.get(position).id;

                    restoreFilterLabels();
                    applyFilters();
                }
        );
    }

    private void loadRequests() {
        if (!ensureAdminSession()
                || executor.isShutdown()
                || processing) {
            return;
        }

        final int currentRequest = ++requestVersion;

        loading = true;
        dataReady = false;

        txtAdminTimeOffResultCount.setText(
                "Đang tải yêu cầu..."
        );

        txtAdminTimeOffPendingCount.setText("—");
        txtAdminTimeOffApprovedCount.setText("—");
        txtAdminTimeOffRejectedCount.setText("—");

        setContentState(ContentState.LOADING);
        updateControls();

        executor.execute(() -> {
            try {
                List<Branch> branches =
                        BranchRepository.getManagedBranches(
                                getApplicationContext()
                        );

                List<Barber> barbers =
                        BarberRepository.getManagedBarbers(
                                getApplicationContext()
                        );

                List<BarberTimeOff> requests =
                        BarberTimeOffRepository.getRequestsForAdmin(
                                getApplicationContext()
                        );

                runOnUiThread(() -> {
                    if (!canHandleResult(currentRequest)) {
                        return;
                    }

                    allBranches.clear();
                    allBranches.addAll(branches);

                    allBarbers.clear();
                    allBarbers.addAll(barbers);

                    allRequests.clear();
                    allRequests.addAll(requests);

                    rebuildBarberBranchIndex();
                    buildBranchOptions();

                    loading = false;
                    dataReady = true;

                    timeOffAdapter.updateReferenceData(
                            allBarbers,
                            allBranches
                    );

                    restoreFilterLabels();
                    updateControls();
                    applyFilters();
                });

            } catch (RuntimeException exception) {
                Log.e(
                        TAG,
                        "Không thể tải yêu cầu nghỉ.",
                        exception
                );

                runOnUiThread(() -> {
                    if (!canHandleResult(currentRequest)) {
                        return;
                    }

                    loading = false;
                    dataReady = false;

                    allRequests.clear();

                    timeOffAdapter.clearRequests();

                    txtAdminTimeOffResultCount.setText(
                            "Không thể tải dữ liệu"
                    );

                    txtAdminTimeOffErrorMessage.setText(
                            "Không thể tải danh sách yêu cầu nghỉ. "
                                    + "Vui lòng thử lại."
                    );

                    updateControls();

                    setContentState(ContentState.ERROR);
                });
            }
        });
    }

    private void rebuildBarberBranchIndex() {
        barberBranchIds.clear();

        for (Barber barber : allBarbers) {
            if (barber == null) {
                continue;
            }

            String barberKey = normalizeKey(
                    barber.getId()
            );

            String branchId = normalize(
                    barber.getBranchId()
            );

            if (barberKey != null && branchId != null) {
                barberBranchIds.put(
                        barberKey,
                        branchId
                );
            }
        }
    }

    private void buildBranchOptions() {
        branchOptions.clear();

        branchOptions.add(
                new FilterOption(
                        "",
                        "Tất cả chi nhánh"
                )
        );

        List<Branch> sortedBranches =
                new ArrayList<>();

        for (Branch branch : allBranches) {
            if (branch != null
                    && normalize(branch.getId()) != null) {
                sortedBranches.add(branch);
            }
        }

        Collections.sort(
                sortedBranches,
                (first, second) -> displayName(
                        first.getName(),
                        first.getId()
                ).compareToIgnoreCase(
                        displayName(
                                second.getName(),
                                second.getId()
                        )
                )
        );

        Set<String> addedIds = new HashSet<>();

        boolean selectedExists =
                selectedBranchId.isEmpty();

        for (Branch branch : sortedBranches) {
            String branchId = normalize(
                    branch.getId()
            );

            String key = normalizeKey(branchId);

            if (branchId == null
                    || key == null
                    || !addedIds.add(key)) {
                continue;
            }

            String label = displayName(
                    branch.getName(),
                    branchId
            ) + " (" + branchId + ")";

            branchOptions.add(
                    new FilterOption(
                            branchId,
                            label
                    )
            );

            if (branchId.equalsIgnoreCase(
                    selectedBranchId
            )) {
                selectedExists = true;
                selectedBranchId = branchId;
            }
        }

        if (!selectedExists) {
            selectedBranchId = "";
        }

        updateDropdown(
                actAdminTimeOffBranch,
                branchOptions
        );
    }

    private void updateDropdown(
            @NonNull MaterialAutoCompleteTextView dropdown,
            @NonNull List<FilterOption> options
    ) {
        List<String> labels = new ArrayList<>();

        for (FilterOption option : options) {
            labels.add(option.label);
        }

        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_list_item_1,
                labels
        );

        dropdown.setAdapter(adapter);
    }

    private void restoreFilterLabels() {
        actAdminTimeOffBranch.setText(
                findOptionLabel(
                        branchOptions,
                        selectedBranchId
                ),
                false
        );

        actAdminTimeOffStatus.setText(
                findOptionLabel(
                        statusOptions,
                        selectedStatus
                ),
                false
        );
    }

    private String findOptionLabel(
            @NonNull List<FilterOption> options,
            @NonNull String selectedId
    ) {
        for (FilterOption option : options) {
            if (option.id.equalsIgnoreCase(selectedId)) {
                return option.label;
            }
        }

        return options.isEmpty()
                ? ""
                : options.get(0).label;
    }

    private void applyFilters() {
        if (!dataReady) {
            return;
        }

        List<BarberTimeOff> filteredRequests =
                new ArrayList<>();

        int pendingCount = 0;
        int approvedCount = 0;
        int rejectedCount = 0;

        for (BarberTimeOff request : allRequests) {
            if (!matchesSelectedBranch(request)) {
                continue;
            }

            if (request.isPending()) {
                pendingCount++;
            } else if (request.isApproved()) {
                approvedCount++;
            } else if (BarberTimeOff.STATUS_REJECTED.equals(
                    request.getStatus()
            )) {
                rejectedCount++;
            }

            if (!STATUS_ALL.equals(selectedStatus)
                    && !selectedStatus.equals(
                    request.getStatus()
            )) {
                continue;
            }

            filteredRequests.add(request);
        }

        txtAdminTimeOffPendingCount.setText(
                String.valueOf(pendingCount)
        );

        txtAdminTimeOffApprovedCount.setText(
                String.valueOf(approvedCount)
        );

        txtAdminTimeOffRejectedCount.setText(
                String.valueOf(rejectedCount)
        );

        timeOffAdapter.updateRequests(
                filteredRequests
        );

        txtAdminTimeOffResultCount.setText(
                filteredRequests.size() + " yêu cầu"
        );

        if (filteredRequests.isEmpty()) {
            boolean hasFilter =
                    !selectedBranchId.isEmpty()
                            || !STATUS_ALL.equals(selectedStatus);

            txtAdminTimeOffEmptyTitle.setText(
                    hasFilter
                            ? "Không có yêu cầu phù hợp"
                            : "Chưa có yêu cầu nghỉ"
            );

            txtAdminTimeOffEmptyMessage.setText(
                    hasFilter
                            ? "Không tìm thấy yêu cầu nghỉ theo bộ lọc đã chọn."
                            : "Danh sách sẽ hiển thị khi Barber gửi yêu cầu nghỉ."
            );

            setContentState(ContentState.EMPTY);
        } else {
            setContentState(ContentState.LIST);
        }
    }

    private boolean matchesSelectedBranch(
            @NonNull BarberTimeOff request
    ) {
        if (selectedBranchId.isEmpty()) {
            return true;
        }

        String barberKey = normalizeKey(
                request.getBarberId()
        );

        if (barberKey == null) {
            return false;
        }

        String branchId = barberBranchIds.get(
                barberKey
        );

        return branchId != null
                && selectedBranchId.equalsIgnoreCase(
                branchId
        );
    }

    private void showRequestDetails(
            @NonNull BarberTimeOff request
    ) {
        if (!canInteract() || !ensureAdminSession()) {
            return;
        }

        StringBuilder message = new StringBuilder();

        message.append("Mã yêu cầu: ")
                .append(request.getRequestId());

        message.append("\nBarber: ")
                .append(findBarberName(
                        request.getBarberId()
                ));

        message.append("\nChi nhánh: ")
                .append(findBranchName(
                        request.getBarberId()
                ));

        message.append("\nHình thức: ")
                .append(request.getTypeDisplayName());

        message.append("\nNgày nghỉ: ")
                .append(formatDateRange(
                        request.getStartDate(),
                        request.getEndDate()
                ));

        if (request.isHourly()) {
            message.append("\nGiờ nghỉ: ")
                    .append(request.getStartTime())
                    .append(" – ")
                    .append(request.getEndTime());
        }

        message.append("\nLý do: ")
                .append(request.getReason());

        if (!request.getNote().trim().isEmpty()) {
            message.append("\nGhi chú: ")
                    .append(request.getNote());
        }

        message.append("\nNgày gửi: ")
                .append(formatCreatedAt(
                        request.getCreatedAtMillis()
                ));

        message.append("\nTrạng thái: ")
                .append(request.getStatusDisplayName());

        MaterialAlertDialogBuilder builder =
                new MaterialAlertDialogBuilder(this)
                        .setTitle("Chi tiết yêu cầu nghỉ")
                        .setMessage(message.toString())
                        .setPositiveButton(
                                "Đóng",
                                (dialog, which) -> dialog.dismiss()
                        );

        if (request.isPending()) {
            builder.setNeutralButton(
                    "Duyệt",
                    (dialog, which) -> confirmReview(
                            request,
                            BarberTimeOff.STATUS_APPROVED
                    )
            );

            builder.setNegativeButton(
                    "Từ chối",
                    (dialog, which) -> confirmReview(
                            request,
                            BarberTimeOff.STATUS_REJECTED
                    )
            );
        }

        builder.show();
    }

    private void confirmReview(
            @NonNull BarberTimeOff request,
            @NonNull String newStatus
    ) {
        if (!canInteract() || !ensureAdminSession()) {
            return;
        }

        if (!request.isPending()) {
            showMessage(
                    "Yêu cầu nghỉ đã được xử lý."
            );
            return;
        }

        boolean approving =
                BarberTimeOff.STATUS_APPROVED.equals(newStatus);

        String title = approving
                ? "Xác nhận duyệt yêu cầu"
                : "Xác nhận từ chối yêu cầu";

        String message = "Barber: "
                + findBarberName(request.getBarberId())
                + "\nThời gian: "
                + formatDateRange(
                request.getStartDate(),
                request.getEndDate()
        );

        if (request.isHourly()) {
            message += "\nKhung giờ: "
                    + request.getStartTime()
                    + " – "
                    + request.getEndTime();
        }

        if (approving) {
            message += "\n\nHệ thống sẽ kiểm tra Booking "
                    + "và ca làm còn hiệu lực trước khi duyệt.";
        } else {
            message += "\n\nBạn có chắc chắn muốn từ chối yêu cầu này?";
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setMessage(message)
                .setNegativeButton(
                        "Quay lại",
                        (dialog, which) -> dialog.dismiss()
                )
                .setPositiveButton(
                        approving ? "Duyệt" : "Từ chối",
                        (dialog, which) -> reviewRequest(
                                request.getRequestId(),
                                newStatus
                        )
                )
                .show();
    }

    private void reviewRequest(
            @NonNull String requestId,
            @NonNull String newStatus
    ) {
        if (!canInteract()
                || !ensureAdminSession()
                || executor.isShutdown()) {
            return;
        }

        processing = true;
        updateControls();

        executor.execute(() -> {
            try {
                BarberTimeOff reviewed =
                        BarberTimeOffRepository.reviewTimeOffRequest(
                                getApplicationContext(),
                                requestId,
                                newStatus
                        );

                runOnUiThread(() -> {
                    if (!canUpdateUi()) {
                        return;
                    }

                    if (!ensureAdminSession()) {
                        return;
                    }

                    processing = false;

                    showMessage(
                            reviewed.isApproved()
                                    ? "Đã duyệt yêu cầu nghỉ."
                                    : "Đã từ chối yêu cầu nghỉ."
                    );

                    loadRequests();
                });

            } catch (RuntimeException exception) {
                Log.e(
                        TAG,
                        "Không thể xét duyệt yêu cầu nghỉ.",
                        exception
                );

                runOnUiThread(() -> {
                    if (!canUpdateUi()) {
                        return;
                    }

                    if (!ensureAdminSession()) {
                        return;
                    }

                    processing = false;
                    updateControls();

                    new MaterialAlertDialogBuilder(this)
                            .setTitle("Không thể xét duyệt")
                            .setMessage(
                                    getErrorMessage(exception)
                            )
                            .setPositiveButton(
                                    "Đóng",
                                    (dialog, which) -> dialog.dismiss()
                            )
                            .show();

                    loadRequests();
                });
            }
        });
    }

    private String findBarberName(
            @NonNull String barberId
    ) {
        for (Barber barber : allBarbers) {
            if (barber != null
                    && barber.getId() != null
                    && barberId.equalsIgnoreCase(
                    barber.getId()
            )) {
                return displayName(
                        barber.getName(),
                        barberId
                );
            }
        }

        return "Barber (" + barberId + ")";
    }

    private String findBranchName(
            @NonNull String barberId
    ) {
        String barberKey = normalizeKey(
                barberId
        );

        String branchId = barberKey == null
                ? null
                : barberBranchIds.get(barberKey);

        if (branchId == null) {
            return "Chưa xác định";
        }

        for (Branch branch : allBranches) {
            if (branch != null
                    && branch.getId() != null
                    && branchId.equalsIgnoreCase(
                    branch.getId()
            )) {
                return displayName(
                        branch.getName(),
                        branchId
                );
            }
        }

        return "Chi nhánh (" + branchId + ")";
    }

    private void setContentState(
            @NonNull ContentState state
    ) {
        layoutAdminTimeOffLoading.setVisibility(
                state == ContentState.LOADING
                        ? View.VISIBLE
                        : View.GONE
        );

        layoutAdminTimeOffEmpty.setVisibility(
                state == ContentState.EMPTY
                        ? View.VISIBLE
                        : View.GONE
        );

        layoutAdminTimeOffError.setVisibility(
                state == ContentState.ERROR
                        ? View.VISIBLE
                        : View.GONE
        );

        recyclerAdminTimeOffRequests.setVisibility(
                state == ContentState.LIST
                        ? View.VISIBLE
                        : View.GONE
        );
    }

    private void updateControls() {
        boolean filtersEnabled =
                dataReady && !loading && !processing;

        actAdminTimeOffBranch.setEnabled(
                filtersEnabled
        );

        actAdminTimeOffStatus.setEnabled(
                filtersEnabled
        );

        btnAdminTimeOffRefresh.setEnabled(
                !loading && !processing
        );

        btnAdminTimeOffRetry.setEnabled(
                !loading && !processing
        );

        timeOffAdapter.setInteractionEnabled(
                filtersEnabled
        );

        progressAdminTimeOffHeader.setVisibility(
                loading || processing
                        ? View.VISIBLE
                        : View.GONE
        );
    }

    private boolean canInteract() {
        return dataReady
                && !loading
                && !processing
                && !redirectingToLogin;
    }

    private boolean canUpdateUi() {
        return !isFinishing()
                && !isDestroyed()
                && !redirectingToLogin;
    }

    private boolean canHandleResult(int version) {
        return version == requestVersion
                && canUpdateUi()
                && ensureAdminSession();
    }

    private boolean ensureAdminSession() {
        if (sessionManager != null
                && sessionManager.isAdmin()
                && normalize(
                sessionManager.getUserId()
        ) != null) {
            return true;
        }

        openLogin();
        return false;
    }

    private void openLogin() {
        if (redirectingToLogin) {
            return;
        }

        redirectingToLogin = true;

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

    private void showMessage(
            @NonNull String message
    ) {
        Toast.makeText(
                this,
                message,
                Toast.LENGTH_SHORT
        ).show();
    }

    private static boolean isValidFilterStatus(
            @Nullable String status
    ) {
        return STATUS_ALL.equals(status)
                || BarberTimeOff.STATUS_PENDING.equals(status)
                || BarberTimeOff.STATUS_APPROVED.equals(status)
                || BarberTimeOff.STATUS_REJECTED.equals(status)
                || BarberTimeOff.STATUS_CANCELLED.equals(status);
    }

    @NonNull
    private static String formatDateRange(
            @NonNull String startDate,
            @NonNull String endDate
    ) {
        if (startDate.equals(endDate)) {
            return formatDate(startDate);
        }

        return formatDate(startDate)
                + " – "
                + formatDate(endDate);
    }

    @NonNull
    private static String formatDate(
            @NonNull String isoDate
    ) {
        try {
            SimpleDateFormat source =
                    new SimpleDateFormat(
                            "yyyy-MM-dd",
                            Locale.US
                    );

            SimpleDateFormat destination =
                    new SimpleDateFormat(
                            "dd/MM/yyyy",
                            VIETNAM_LOCALE
                    );

            source.setLenient(false);

            Date parsed = source.parse(
                    isoDate
            );

            return parsed == null
                    ? isoDate
                    : destination.format(parsed);

        } catch (ParseException exception) {
            return isoDate;
        }
    }

    @NonNull
    private static String formatCreatedAt(
            long timestamp
    ) {
        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        "dd/MM/yyyy HH:mm",
                        VIETNAM_LOCALE
                );

        return formatter.format(
                new Date(timestamp)
        );
    }

    @NonNull
    private static String displayName(
            @Nullable String value,
            @Nullable String fallback
    ) {
        String normalized = normalize(value);

        if (normalized != null) {
            return normalized;
        }

        return fallback == null
                ? ""
                : fallback;
    }

    @NonNull
    private static String safeText(
            @Nullable String value
    ) {
        return value == null
                ? ""
                : value.trim();
    }

    @Nullable
    private static String normalize(
            @Nullable String value
    ) {
        return value == null || value.trim().isEmpty()
                ? null
                : value.trim();
    }

    @Nullable
    private static String normalizeKey(
            @Nullable String value
    ) {
        String normalized = normalize(value);

        return normalized == null
                ? null
                : normalized.toLowerCase(Locale.ROOT);
    }

    @NonNull
    private static String getErrorMessage(
            @NonNull RuntimeException exception
    ) {
        String message = exception.getMessage();

        return message == null || message.trim().isEmpty()
                ? "Không thể xử lý yêu cầu nghỉ. Vui lòng thử lại."
                : message;
    }

    @Override
    protected void onSaveInstanceState(
            @NonNull Bundle outState
    ) {
        outState.putString(
                STATE_BRANCH_ID,
                selectedBranchId
        );

        outState.putString(
                STATE_STATUS,
                selectedStatus
        );

        super.onSaveInstanceState(outState);
    }

    @Override
    protected void onDestroy() {
        ++requestVersion;

        executor.shutdownNow();

        super.onDestroy();
    }
}
