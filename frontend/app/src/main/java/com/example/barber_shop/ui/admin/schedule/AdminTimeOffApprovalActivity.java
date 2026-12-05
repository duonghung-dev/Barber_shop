
package com.example.barber_shop.ui.admin.schedule;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputFilter;
import android.text.InputType;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.dto.request.CreateTimeOffRequest;
import com.example.barber_shop.data.remote.dto.response.BarberResponse;
import com.example.barber_shop.data.remote.dto.response.BranchResponse;
import com.example.barber_shop.data.remote.dto.response.TimeOffResponse;
import com.example.barber_shop.data.repository.AdminBarberRemoteRepository;
import com.example.barber_shop.data.repository.AdminBranchRemoteRepository;
import com.example.barber_shop.data.repository.AdminScheduleRemoteRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TimeZone;
import java.util.function.Consumer;
import java.util.regex.Pattern;

public class AdminTimeOffApprovalActivity extends AppCompatActivity {

    public static final String EXTRA_BRANCH_ID =
            AdminScheduleActivity.EXTRA_BRANCH_ID;

    public static final String EXTRA_BARBER_ID =
            AdminScheduleActivity.EXTRA_BARBER_ID;

    private static final String STATUS_ALL =
            AdminTimeOffApprovalAdapter.STATUS_ALL;

    private static final String STATUS_UPCOMING =
            AdminTimeOffApprovalAdapter.STATUS_UPCOMING;

    private static final String STATUS_ONGOING =
            AdminTimeOffApprovalAdapter.STATUS_ONGOING;

    private static final String STATUS_PAST =
            AdminTimeOffApprovalAdapter.STATUS_PAST;

    private static final String MUTATION_CREATE = "CREATE";

    private static final String MUTATION_DELETE = "DELETE";

    private static final TimeZone VIETNAM_TIME_ZONE =
            TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    private static final Pattern UUID_PATTERN =
            Pattern.compile(
                    "^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$",
                    Pattern.CASE_INSENSITIVE
            );

    private final Map<String, BranchResponse> branches =
            new LinkedHashMap<>();

    private final Map<String, BarberResponse> barbers =
            new LinkedHashMap<>();

    private final List<TimeOffResponse> allRequests =
            new ArrayList<>();

    private final List<FilterOption> branchOptions =
            new ArrayList<>();

    private final List<FilterOption> barberOptions =
            new ArrayList<>();

    private final List<FilterOption> statusOptions =
            new ArrayList<>();

    private final Handler statusHandler =
            new Handler(Looper.getMainLooper());

    private SessionManager sessionManager;

    private SessionManager.SessionSnapshot screenSession;

    private AdminTimeOffApprovalAdapter timeOffAdapter;

    private MaterialToolbar toolbar;

    private MaterialAutoCompleteTextView branchDropdown;
    private MaterialAutoCompleteTextView barberDropdown;
    private MaterialAutoCompleteTextView statusDropdown;

    private RecyclerView recyclerRequests;

    private MaterialButton btnRefresh;
    private MaterialButton btnRetry;
    private MaterialButton btnAdd;

    private String selectedBranchId = "";
    private String selectedBarberId = "";
    private String selectedStatus = STATUS_ALL;

    private String pendingMutation = "";
    private String pendingBarberId = "";
    private String pendingTimeOffId = "";
    private String pendingReason = "";

    private long pendingStart;
    private long pendingEnd;

    private boolean loading;
    private boolean loadingBarbers;
    private boolean processing;
    private boolean dataReady;
    private boolean requestsReady;
    private boolean requiresRefresh;
    private boolean viewsInitialized;
    private boolean hasResumedOnce;
    private boolean redirectingToLogin;

    private int requestVersion;

    @Nullable
    private CreateTimeOffForm activeForm;

    private enum ContentState {
        LOADING,
        NO_BARBER,
        LIST,
        EMPTY,
        ERROR
    }

    private static final class FilterOption {

        private final String id;
        private final String label;

        private FilterOption(
                String id,
                String label
        ) {
            this.id = id;
            this.label = label;
        }

        @NonNull
        @Override
        public String toString() {
            return label;
        }
    }

    private final Runnable statusRefreshTask =
            new Runnable() {

                @Override
                public void run() {

                    if (!viewsInitialized
                            || isFinishing()
                            || isDestroyed()) {

                        return;
                    }

                    if (!ensureAdminSession()) {

                        return;
                    }

                    if (requestsReady
                            && !loading
                            && !processing) {

                        renderRequests();
                    }

                    statusHandler.postDelayed(
                            this,
                            30000L
                    );
                }
            };

    @Override
    protected void onCreate(
            @Nullable Bundle savedInstanceState
    ) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);

        screenSession =
                sessionManager.getSessionSnapshot();

        if (!ensureAdminSession()) {

            return;
        }

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_admin_time_off_approval
        );

        readIntentData();

        restoreState(savedInstanceState);

        initViews();

        setupWindowInsets();

        setupRecyclerView();

        setupStatusOptions();

        setupListeners();

        setupBackHandler();

        viewsInitialized = true;

        loadReferenceData(false);
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (!viewsInitialized
                || redirectingToLogin
                || !ensureAdminSession()) {

            return;
        }

        if (hasResumedOnce
                && !loading
                && !processing
                && activeForm == null) {

            loadReferenceData(false);
        }

        hasResumedOnce = true;
    }

    @Override
    protected void onStart() {
        super.onStart();

        if (viewsInitialized) {

            statusHandler.removeCallbacks(
                    statusRefreshTask
            );

            statusHandler.post(
                    statusRefreshTask
            );
        }
    }

    @Override
    protected void onStop() {

        statusHandler.removeCallbacks(
                statusRefreshTask
        );

        super.onStop();
    }

    private void initViews() {

        toolbar = findViewById(
                R.id.toolbarAdminTimeOffApproval
        );

        branchDropdown = findViewById(
                R.id.actAdminTimeOffBranch
        );

        barberDropdown = findViewById(
                R.id.actAdminTimeOffBarber
        );

        statusDropdown = findViewById(
                R.id.actAdminTimeOffStatus
        );

        recyclerRequests = findViewById(
                R.id.recyclerAdminTimeOffRequests
        );

        btnRefresh = findViewById(
                R.id.btnAdminTimeOffRefresh
        );

        btnRetry = findViewById(
                R.id.btnAdminTimeOffRetry
        );

        btnAdd = findViewById(
                R.id.btnAdminTimeOffAdd
        );

        branchDropdown.setSaveEnabled(false);
        barberDropdown.setSaveEnabled(false);
        statusDropdown.setSaveEnabled(false);
    }

    private void setupWindowInsets() {

        View root =
                view(R.id.adminTimeOffApprovalRoot);

        int left = root.getPaddingLeft();
        int top = root.getPaddingTop();
        int right = root.getPaddingRight();
        int bottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (v, windowInsets) -> {

                    Insets insets =
                            windowInsets.getInsets(
                                    WindowInsetsCompat.Type.systemBars()
                            );

                    v.setPadding(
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

    private void setupRecyclerView() {

        timeOffAdapter =
                new AdminTimeOffApprovalAdapter(
                        new AdminTimeOffApprovalAdapter
                                .OnRequestActionListener() {

                            @Override
                            public void onRequestClick(
                                    @NonNull TimeOffResponse request
                            ) {
                                showRequestDetails(request);
                            }

                            @Override
                            public void onDeleteClick(
                                    @NonNull TimeOffResponse request
                            ) {
                                confirmDelete(request);
                            }
                        }
                );

        recyclerRequests.setLayoutManager(
                new LinearLayoutManager(this)
        );

        recyclerRequests.setHasFixedSize(false);

        recyclerRequests.setAdapter(
                timeOffAdapter
        );
    }

    private void setupStatusOptions() {

        statusOptions.clear();

        statusOptions.add(
                new FilterOption(
                        STATUS_ALL,
                        "Tất cả"
                )
        );

        statusOptions.add(
                new FilterOption(
                        STATUS_UPCOMING,
                        "Sắp tới"
                )
        );

        statusOptions.add(
                new FilterOption(
                        STATUS_ONGOING,
                        "Đang nghỉ"
                )
        );

        statusOptions.add(
                new FilterOption(
                        STATUS_PAST,
                        "Đã qua"
                )
        );

        bindOptions(
                statusDropdown,
                statusOptions
        );

        statusDropdown.setText(
                AdminTimeOffApprovalAdapter
                        .getStatusDisplayName(
                                selectedStatus
                        ),
                false
        );
    }

    private void setupListeners() {

        toolbar.setNavigationOnClickListener(
                v -> attemptToLeave()
        );

        btnRefresh.setOnClickListener(
                v -> requestRefresh()
        );

        btnRetry.setOnClickListener(
                v -> requestRefresh()
        );

        btnAdd.setOnClickListener(
                v -> openCreateDialog()
        );

        branchDropdown.setOnItemClickListener(
                (parent, v, position, id) -> {

                    Object item =
                            parent.getItemAtPosition(position);

                    if (!(item instanceof FilterOption)
                            || !canChangeSelection()) {

                        restoreFilterLabels();

                        return;
                    }

                    String nextId =
                            ((FilterOption) item).id;

                    if (!selectedBranchId.equals(nextId)) {

                        selectedBranchId = nextId;

                        selectedBarberId = "";

                        resetRequests();

                        buildBarberOptions();

                        showNoBarberState();
                    }

                    restoreFilterLabels();
                }
        );

        barberDropdown.setOnItemClickListener(
                (parent, v, position, id) -> {

                    Object item =
                            parent.getItemAtPosition(position);

                    if (!(item instanceof FilterOption)
                            || !canChangeSelection()) {

                        restoreFilterLabels();

                        return;
                    }

                    String nextId =
                            ((FilterOption) item).id;

                    if (!selectedBarberId.equals(nextId)) {

                        selectedBarberId = nextId;

                        resetRequests();

                        if (nextId.isEmpty()) {

                            showNoBarberState();

                        } else {

                            loadSelectedRequests(false);
                        }
                    }

                    restoreFilterLabels();
                }
        );

        statusDropdown.setOnItemClickListener(
                (parent, v, position, id) -> {

                    Object item =
                            parent.getItemAtPosition(position);

                    if (!(item instanceof FilterOption)
                            || !requestsReady
                            || loading
                            || processing
                            || !ensureAdminSession()) {

                        restoreFilterLabels();

                        return;
                    }

                    selectedStatus =
                            ((FilterOption) item).id;

                    renderRequests();

                    restoreFilterLabels();
                }
        );
    }

    private void setupBackHandler() {

        getOnBackPressedDispatcher().addCallback(
                this,
                new OnBackPressedCallback(true) {

                    @Override
                    public void handleOnBackPressed() {

                        attemptToLeave();
                    }
                }
        );
    }

    private boolean canChangeSelection() {

        return dataReady
                && !loading
                && !processing
                && !requiresRefresh
                && activeForm == null
                && ensureAdminSession();
    }

    private void loadReferenceData(
            boolean manualRefresh
    ) {
        if (loading
                || processing
                || activeForm != null
                || !ensureAdminSession()) {

            return;
        }

        int version = ++requestVersion;

        loading = true;
        loadingBarbers = false;
        dataReady = false;
        requestsReady = false;

        branches.clear();
        barbers.clear();
        allRequests.clear();

        branchOptions.clear();
        barberOptions.clear();

        timeOffAdapter.clearRequests();

        hideActionError();

        showLoading(
                "Đang tải danh sách chi nhánh..."
        );

        AdminBranchRemoteRepository.getBranches(
                this,
                null,
                AdminBranchRemoteRepository.STATUS_ALL,
                new AdminBranchRemoteRepository
                        .ResultCallback<List<BranchResponse>>() {

                    @Override
                    public void onSuccess(
                            @NonNull List<BranchResponse> result
                    ) {
                        if (!canHandleResult(version)) {

                            return;
                        }

                        for (BranchResponse branch : result) {

                            if (branch == null) {

                                showLoadError(
                                        "Dữ liệu chi nhánh không hợp lệ."
                                );

                                return;
                            }

                            String id =
                                    normalizeId(branch.getId());

                            if (id.isEmpty()
                                    || branches.containsKey(id)) {

                                showLoadError(
                                        "Dữ liệu chi nhánh bị trùng "
                                                + "hoặc không hợp lệ."
                                );

                                return;
                            }

                            branches.put(id, branch);
                        }

                        loadBarbers(
                                version,
                                manualRefresh
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (canHandleResult(version)) {

                            showLoadError(message);
                        }
                    }
                }
        );
    }

    private void loadBarbers(
            int version,
            boolean manualRefresh
    ) {
        loadingBarbers = true;

        showLoading(
                "Đang tải danh sách Barber..."
        );

        AdminBarberRemoteRepository.getBarbers(
                this,
                null,
                null,
                null,
                AdminBarberRemoteRepository.STATUS_ALL,
                new AdminBarberRemoteRepository
                        .ResultCallback<List<BarberResponse>>() {

                    @Override
                    public void onSuccess(
                            @NonNull List<BarberResponse> result
                    ) {
                        if (!canHandleResult(version)) {

                            return;
                        }

                        for (BarberResponse barber : result) {

                            if (barber == null) {

                                showLoadError(
                                        "Dữ liệu Barber không hợp lệ."
                                );

                                return;
                            }

                            String id =
                                    normalizeId(barber.getId());

                            if (id.isEmpty()
                                    || barbers.containsKey(id)) {

                                showLoadError(
                                        "Dữ liệu Barber bị trùng "
                                                + "hoặc không hợp lệ."
                                );

                                return;
                            }

                            barbers.put(id, barber);
                        }

                        loadingBarbers = false;
                        dataReady = true;

                        if (!resolveSelection()) {

                            return;
                        }

                        timeOffAdapter.updateReferenceData(
                                new ArrayList<>(barbers.values()),
                                new ArrayList<>(branches.values())
                        );

                        buildBranchOptions();

                        buildBarberOptions();

                        restoreFilterLabels();

                        if (selectedBarberId.isEmpty()) {

                            showNoBarberState();

                            return;
                        }

                        loadRequestsInternal(
                                version,
                                manualRefresh
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (canHandleResult(version)) {

                            showLoadError(message);
                        }
                    }
                }
        );
    }

    private boolean resolveSelection() {

        if (requiresRefresh
                && !pendingBarberId.isEmpty()) {

            selectedBarberId = pendingBarberId;
        }

        if (!selectedBranchId.isEmpty()
                && !branches.containsKey(
                selectedBranchId
        )) {

            selectedBranchId = "";
        }

        if (selectedBarberId.isEmpty()) {

            return true;
        }

        BarberResponse barber =
                barbers.get(selectedBarberId);

        if (barber == null) {

            if (requiresRefresh) {

                showLoadError(
                        "Không tìm thấy Barber cần xác minh "
                                + "kết quả cập nhật trước đó."
                );

                return false;
            }

            selectedBarberId = "";

            return true;
        }

        String actualBranchId =
                normalizeId(barber.getBranchId());

        if (!selectedBranchId.isEmpty()
                && !selectedBranchId.equals(actualBranchId)) {

            selectedBranchId =
                    branches.containsKey(actualBranchId)
                            ? actualBranchId
                            : "";
        }

        return true;
    }

    private void buildBranchOptions() {

        branchOptions.clear();

        branchOptions.add(
                new FilterOption(
                        "",
                        "Tất cả chi nhánh"
                )
        );

        List<BranchResponse> sorted =
                new ArrayList<>(branches.values());

        sorted.sort(
                (first, second) ->
                        safeText(first.getName())
                                .compareToIgnoreCase(
                                        safeText(second.getName())
                                )
        );

        for (BranchResponse branch : sorted) {

            String id =
                    normalizeId(branch.getId());

            String label =
                    displayText(
                            branch.getName(),
                            id
                    );

            if (!branch.isActive()) {

                label += " · Ngừng hoạt động";
            }

            branchOptions.add(
                    new FilterOption(
                            id,
                            label + " (" + shortId(id) + ")"
                    )
            );
        }

        bindOptions(
                branchDropdown,
                branchOptions
        );
    }

    private void buildBarberOptions() {

        barberOptions.clear();

        barberOptions.add(
                new FilterOption(
                        "",
                        "Chọn Barber"
                )
        );

        List<BarberResponse> sorted =
                new ArrayList<>(barbers.values());

        sorted.sort(
                (first, second) ->
                        safeText(first.getName())
                                .compareToIgnoreCase(
                                        safeText(second.getName())
                                )
        );

        for (BarberResponse barber : sorted) {

            String branchId =
                    normalizeId(barber.getBranchId());

            if (!selectedBranchId.isEmpty()
                    && !selectedBranchId.equals(branchId)) {

                continue;
            }

            String id =
                    normalizeId(barber.getId());

            String label =
                    displayText(
                            barber.getName(),
                            id
                    );

            if (selectedBranchId.isEmpty()) {

                label += " · "
                        + getBranchName(branchId);
            }

            if (!barber.isActive()) {

                label += " · Ngừng hoạt động";
            }

            barberOptions.add(
                    new FilterOption(
                            id,
                            label + " (" + shortId(id) + ")"
                    )
            );
        }

        bindOptions(
                barberDropdown,
                barberOptions
        );
    }

    private void bindOptions(
            MaterialAutoCompleteTextView dropdown,
            List<FilterOption> options
    ) {
        ArrayAdapter<FilterOption> adapter =
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_dropdown_item_1line,
                        new ArrayList<>(options)
                );

        dropdown.setAdapter(adapter);
    }

    private void restoreFilterLabels() {

        branchDropdown.setText(
                findOptionLabel(
                        branchOptions,
                        selectedBranchId,
                        "Tất cả chi nhánh"
                ),
                false
        );

        barberDropdown.setText(
                findOptionLabel(
                        barberOptions,
                        selectedBarberId,
                        "Chọn Barber"
                ),
                false
        );

        statusDropdown.setText(
                AdminTimeOffApprovalAdapter
                        .getStatusDisplayName(
                                selectedStatus
                        ),
                false
        );
    }

    private String findOptionLabel(
            List<FilterOption> options,
            String id,
            String fallback
    ) {
        for (FilterOption option : options) {

            if (option.id.equals(id)) {

                return option.label;
            }
        }

        return fallback;
    }

    private void loadSelectedRequests(
            boolean manualRefresh
    ) {
        if (!dataReady
                || loading
                || processing
                || !ensureAdminSession()) {

            return;
        }

        if (selectedBarberId.isEmpty()) {

            showNoBarberState();

            return;
        }

        int version = ++requestVersion;

        requestsReady = false;

        allRequests.clear();

        timeOffAdapter.clearRequests();

        hideActionError();

        loadRequestsInternal(
                version,
                manualRefresh
        );
    }

    private void loadRequestsInternal(
            int version,
            boolean manualRefresh
    ) {
        String barberId =
                selectedBarberId;

        showLoading(
                "Đang tải danh sách thời gian nghỉ..."
        );

        fetchRequests(
                version,
                barberId,
                result -> {

                    replaceRequests(result);

                    loading = false;
                    loadingBarbers = false;
                    requestsReady = true;

                    if (manualRefresh
                            && requiresRefresh) {

                        verifyPendingMutation();
                    }

                    renderRequests();
                },
                this::showLoadError
        );
    }

    private void fetchRequests(
            int version,
            String barberId,
            Consumer<List<TimeOffResponse>> success,
            Consumer<String> failure
    ) {
        AdminScheduleRemoteRepository.getTimeOff(
                this,
                barberId,
                new AdminScheduleRemoteRepository
                        .ResultCallback<List<TimeOffResponse>>() {

                    @Override
                    public void onSuccess(
                            @NonNull List<TimeOffResponse> result
                    ) {
                        if (!canHandleResult(version)
                                || !barberId.equals(
                                selectedBarberId
                        )) {

                            return;
                        }

                        Set<String> ids =
                                new HashSet<>();

                        for (TimeOffResponse request : result) {

                            if (request == null
                                    || !request.isValid()
                                    || !barberId.equals(
                                    normalizeId(
                                            request.getBarberId()
                                    )
                            )
                                    || !ids.add(
                                    normalizeId(
                                            request.getId()
                                    )
                            )) {

                                failure.accept(
                                        "Danh sách thời gian nghỉ "
                                                + "trả về không hợp lệ."
                                );

                                return;
                            }
                        }

                        success.accept(result);
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (canHandleResult(version)) {

                            failure.accept(message);
                        }
                    }
                }
        );
    }

    private void replaceRequests(
            List<TimeOffResponse> requests
    ) {
        allRequests.clear();

        allRequests.addAll(requests);
    }

    private void renderRequests() {

        if (!requestsReady) {

            return;
        }

        long now =
                System.currentTimeMillis();

        int upcomingCount = 0;
        int ongoingCount = 0;
        int pastCount = 0;

        List<TimeOffResponse> filtered =
                new ArrayList<>();

        for (TimeOffResponse request : allRequests) {

            String status =
                    AdminTimeOffApprovalAdapter
                            .getStatusCode(request, now);

            switch (status) {

                case STATUS_UPCOMING:
                    upcomingCount++;
                    break;

                case STATUS_ONGOING:
                    ongoingCount++;
                    break;

                case STATUS_PAST:
                    pastCount++;
                    break;
            }

            if (STATUS_ALL.equals(selectedStatus)
                    || selectedStatus.equals(status)) {

                filtered.add(request);
            }
        }

        filtered.sort(
                (first, second) -> {

                    int firstRank =
                            getStatusRank(first, now);

                    int secondRank =
                            getStatusRank(second, now);

                    if (firstRank != secondRank) {

                        return Integer.compare(
                                firstRank,
                                secondRank
                        );
                    }

                    long firstStart =
                            first.getStartTimestamp();

                    long secondStart =
                            second.getStartTimestamp();

                    if (firstRank == 2) {

                        return Long.compare(
                                secondStart,
                                firstStart
                        );
                    }

                    return Long.compare(
                            firstStart,
                            secondStart
                    );
                }
        );

        bindSummary(
                upcomingCount,
                ongoingCount,
                pastCount
        );

        timeOffAdapter.updateRequests(
                filtered,
                now
        );

        text(R.id.txtAdminTimeOffResultCount)
                .setText(
                        filtered.size()
                                + "/"
                                + allRequests.size()
                                + " thời gian nghỉ"
                );

        if (filtered.isEmpty()) {

            text(R.id.txtAdminTimeOffEmptyTitle)
                    .setText(
                            allRequests.isEmpty()
                                    ? "Chưa có thời gian nghỉ"
                                    : "Không có kết quả phù hợp"
                    );

            text(R.id.txtAdminTimeOffEmptyMessage)
                    .setText(
                            allRequests.isEmpty()
                                    ? "Barber chưa có khoảng thời gian "
                                      + "nghỉ nào. Bạn có thể tạo mới."
                                    : "Thử thay đổi bộ lọc "
                                      + "để xem các thời gian nghỉ khác."
                    );

            setContentState(
                    ContentState.EMPTY
            );

        } else {

            setContentState(
                    ContentState.LIST
            );
        }

        updateWarnings();

        updateControls();
    }

    private int getStatusRank(
            TimeOffResponse request,
            long now
    ) {
        if (request.isOngoing(now)) {

            return 0;
        }

        if (request.isUpcoming(now)) {

            return 1;
        }

        return 2;
    }

    private void bindSummary(
            int upcoming,
            int ongoing,
            int past
    ) {
        visible(
                R.id.cardAdminTimeOffSummary,
                true
        );

        text(R.id.txtAdminTimeOffBarberName)
                .setText(
                        timeOffAdapter.resolveBarberName(
                                selectedBarberId
                        )
                );

        text(R.id.txtAdminTimeOffBranchName)
                .setText(
                        "Chi nhánh: "
                                + timeOffAdapter.resolveBranchName(
                                selectedBarberId
                        )
                );

        text(R.id.txtAdminTimeOffPendingCount)
                .setText(
                        String.valueOf(upcoming)
                );

        text(R.id.txtAdminTimeOffApprovedCount)
                .setText(
                        String.valueOf(ongoing)
                );

        text(R.id.txtAdminTimeOffRejectedCount)
                .setText(
                        String.valueOf(past)
                );
    }

    private void showRequestDetails(
            TimeOffResponse request
    ) {
        if (!requestsReady
                || loading
                || processing
                || !ensureAdminSession()) {

            return;
        }

        TimeOffResponse current =
                findRequest(request.getId());

        if (current == null) {

            return;
        }

        String status =
                AdminTimeOffApprovalAdapter
                        .getStatusCode(
                                current,
                                System.currentTimeMillis()
                        );

        String message =
                "UUID: "
                        + current.getId()
                        + "\n\nBarber: "
                        + timeOffAdapter.resolveBarberName(
                        current.getBarberId()
                )
                        + "\nChi nhánh: "
                        + timeOffAdapter.resolveBranchName(
                        current.getBarberId()
                )
                        + "\n\nTrạng thái: "
                        + AdminTimeOffApprovalAdapter
                        .getStatusDisplayName(status)
                        + "\nHình thức: "
                        + AdminTimeOffApprovalAdapter
                        .formatType(current)
                        + "\n\nBắt đầu: "
                        + AdminTimeOffApprovalAdapter
                        .formatDateTime(
                                current.getStartTimestamp()
                        )
                        + "\nKết thúc: "
                        + AdminTimeOffApprovalAdapter
                        .formatDateTime(
                                current.getEndTimestamp()
                        )
                        + "\nThời lượng: "
                        + AdminTimeOffApprovalAdapter
                        .formatDuration(
                                current.getDurationMinutes()
                        )
                        + "\n\nLý do nghỉ:\n"
                        + displayText(
                        current.getReason(),
                        "Không có lý do"
                )
                        + "\n\nNgày tạo: "
                        + AdminTimeOffApprovalAdapter
                        .formatApiTimestamp(
                                current.getCreatedAt()
                        )
                        + "\nCập nhật: "
                        + AdminTimeOffApprovalAdapter
                        .formatApiTimestamp(
                                current.getUpdatedAt()
                        );

        MaterialAlertDialogBuilder builder =
                new MaterialAlertDialogBuilder(this)
                        .setTitle("Chi tiết thời gian nghỉ")
                        .setMessage(message)
                        .setPositiveButton(
                                "Đóng",
                                null
                        );

        if (canMutate()) {

            builder.setNeutralButton(
                    "Xóa",
                    (dialog, which) ->
                            confirmDelete(current)
            );
        }

        builder.show();
    }

    private void openCreateDialog() {

        if (!canMutate()
                || activeForm != null) {

            return;
        }

        activeForm =
                new CreateTimeOffForm(
                        selectedBarberId
                );

        activeForm.show();

        updateControls();
    }

    private final class CreateTimeOffForm {

        private final String barberId;

        private final Calendar startDate =
                Calendar.getInstance(
                        VIETNAM_TIME_ZONE
                );

        private final Calendar endDate =
                Calendar.getInstance(
                        VIETNAM_TIME_ZONE
                );

        private int startHour = 8;
        private int startMinute = 0;
        private int endHour = 12;
        private int endMinute = 0;

        private CheckBox fullDayCheck;

        private MaterialButton startDateButton;
        private MaterialButton endDateButton;
        private MaterialButton startTimeButton;
        private MaterialButton endTimeButton;

        private TextInputEditText reasonInput;

        private TextView durationText;
        private TextView errorText;

        private LinearLayout startTimeRow;
        private LinearLayout endTimeRow;

        private AlertDialog dialog;

        private CreateTimeOffForm(
                String barberId
        ) {
            this.barberId = barberId;

            startDate.add(
                    Calendar.DAY_OF_MONTH,
                    1
            );

            setMidnight(startDate);

            endDate.setTimeInMillis(
                    startDate.getTimeInMillis()
            );
        }

        private void show() {

            ScrollView scrollView =
                    new ScrollView(
                            AdminTimeOffApprovalActivity.this
                    );

            scrollView.setFillViewport(true);

            LinearLayout content =
                    new LinearLayout(
                            AdminTimeOffApprovalActivity.this
                    );

            content.setOrientation(
                    LinearLayout.VERTICAL
            );

            content.setPadding(
                    dp(24),
                    dp(8),
                    dp(24),
                    dp(16)
            );

            scrollView.addView(content);

            addDialogText(
                    content,
                    "Barber: "
                            + timeOffAdapter.resolveBarberName(
                            barberId
                    ),
                    16,
                    R.color.text_primary,
                    true
            );

            addDialogText(
                    content,
                    "Chi nhánh: "
                            + timeOffAdapter.resolveBranchName(
                            barberId
                    ),
                    13,
                    R.color.text_secondary,
                    false
            );

            fullDayCheck =
                    new CheckBox(
                            AdminTimeOffApprovalActivity.this
                    );

            fullDayCheck.setText(
                    "Nghỉ cả ngày hoặc nhiều ngày"
            );

            fullDayCheck.setTextColor(
                    color(R.color.text_primary)
            );

            content.addView(fullDayCheck);

            addDialogText(
                    content,
                    "Ngày bắt đầu *",
                    13,
                    R.color.text_secondary,
                    false
            );

            startDateButton =
                    createDialogButton(content);

            startTimeRow =
                    createVerticalContainer(content);

            addDialogText(
                    startTimeRow,
                    "Giờ bắt đầu *",
                    13,
                    R.color.text_secondary,
                    false
            );

            startTimeButton =
                    createDialogButton(startTimeRow);

            addDialogText(
                    content,
                    "Ngày kết thúc *",
                    13,
                    R.color.text_secondary,
                    false
            );

            endDateButton =
                    createDialogButton(content);

            endTimeRow =
                    createVerticalContainer(content);

            addDialogText(
                    endTimeRow,
                    "Giờ kết thúc *",
                    13,
                    R.color.text_secondary,
                    false
            );

            endTimeButton =
                    createDialogButton(endTimeRow);

            durationText =
                    addDialogText(
                            content,
                            "",
                            14,
                            R.color.primary_dark,
                            true
                    );

            TextInputLayout reasonLayout =
                    new TextInputLayout(
                            AdminTimeOffApprovalActivity.this,
                            null,
                            com.google.android.material.R.attr.textInputOutlinedStyle
                    );

            reasonLayout.setHint(
                    "Lý do nghỉ (không bắt buộc)"
            );

            reasonLayout.setBoxBackgroundMode(
                    TextInputLayout.BOX_BACKGROUND_OUTLINE
            );

            reasonLayout.setCounterEnabled(true);

            reasonLayout.setCounterMaxLength(
                    CreateTimeOffRequest.MAX_REASON_LENGTH
            );

            reasonInput =
                    new TextInputEditText(reasonLayout.getContext());

            reasonInput.setInputType(
                    InputType.TYPE_CLASS_TEXT
                            | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                            | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            );

            reasonInput.setMinLines(3);

            reasonInput.setMaxLines(5);

            reasonInput.setGravity(
                    android.view.Gravity.TOP
                            | android.view.Gravity.START
            );

            reasonInput.setFilters(
                    new InputFilter[]{
                            new InputFilter.LengthFilter(
                                    CreateTimeOffRequest.MAX_REASON_LENGTH
                            )
                    }
            );

            reasonLayout.addView(
                    reasonInput,
                    new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                    )
            );

            LinearLayout.LayoutParams reasonParams =
                    new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                    );

            reasonParams.topMargin = dp(12);

            content.addView(
                    reasonLayout,
                    reasonParams
            );

            addDialogText(
                    content,
                    "Thời gian sử dụng múi giờ Việt Nam. "
                            + "Hệ thống sẽ kiểm tra lịch hẹn "
                            + "và các khoảng nghỉ bị trùng.",
                    12,
                    R.color.text_secondary,
                    false
            );

            errorText =
                    addDialogText(
                            content,
                            "",
                            13,
                            R.color.error,
                            false
                    );

            errorText.setVisibility(
                    View.GONE
            );

            fullDayCheck.setOnCheckedChangeListener(
                    (button, checked) -> {

                        hideFormError();

                        renderFields();
                    }
            );

            startDateButton.setOnClickListener(
                    v -> pickDate(true)
            );

            endDateButton.setOnClickListener(
                    v -> pickDate(false)
            );

            startTimeButton.setOnClickListener(
                    v -> pickTime(true)
            );

            endTimeButton.setOnClickListener(
                    v -> pickTime(false)
            );

            dialog =
                    new MaterialAlertDialogBuilder(
                            AdminTimeOffApprovalActivity.this
                    )
                            .setTitle("Thêm thời gian nghỉ")
                            .setView(scrollView)
                            .setNegativeButton(
                                    "Hủy",
                                    null
                            )
                            .setPositiveButton(
                                    "Tạo thời gian nghỉ",
                                    null
                            )
                            .create();

            dialog.setOnDismissListener(
                    dismissed -> {

                        if (activeForm == this) {

                            activeForm = null;
                        }

                        if (viewsInitialized
                                && !isDestroyed()
                                && !isFinishing()) {

                            updateControls();
                        }
                    }
            );

            dialog.show();

            dialog.getButton(
                    AlertDialog.BUTTON_POSITIVE
            ).setOnClickListener(
                    v -> submit()
            );

            renderFields();
        }

        private void pickDate(
                boolean selectingStart
        ) {
            if (processing) {

                return;
            }

            Calendar target =
                    selectingStart
                            ? startDate
                            : endDate;

            DatePickerDialog picker =
                    new DatePickerDialog(
                            AdminTimeOffApprovalActivity.this,
                            (datePicker, year, month, day) -> {

                                target.set(
                                        year,
                                        month,
                                        day,
                                        0,
                                        0,
                                        0
                                );

                                target.set(
                                        Calendar.MILLISECOND,
                                        0
                                );

                                if (selectingStart
                                        && endDate.before(
                                        startDate
                                )) {

                                    endDate.setTimeInMillis(
                                            startDate
                                                    .getTimeInMillis()
                                    );
                                }

                                hideFormError();

                                renderFields();
                            },
                            target.get(Calendar.YEAR),
                            target.get(Calendar.MONTH),
                            target.get(Calendar.DAY_OF_MONTH)
                    );

            Calendar minimum =
                    Calendar.getInstance(
                            VIETNAM_TIME_ZONE
                    );

            setMidnight(minimum);

            if (!selectingStart
                    && startDate.after(minimum)) {

                minimum.setTimeInMillis(
                        startDate.getTimeInMillis()
                );
            }

            Calendar pickerMinimum =
                    Calendar.getInstance();

            pickerMinimum.clear();

            pickerMinimum.set(
                    minimum.get(Calendar.YEAR),
                    minimum.get(Calendar.MONTH),
                    minimum.get(Calendar.DAY_OF_MONTH),
                    0,
                    0,
                    0
            );

            picker.getDatePicker()
                    .setMinDate(
                            pickerMinimum.getTimeInMillis()
                    );

            picker.show();
        }

        private void pickTime(
                boolean selectingStart
        ) {
            if (processing) {

                return;
            }

            new TimePickerDialog(
                    AdminTimeOffApprovalActivity.this,
                    (picker, hour, minute) -> {

                        if (selectingStart) {

                            startHour = hour;
                            startMinute = minute;

                        } else {

                            endHour = hour;
                            endMinute = minute;
                        }

                        hideFormError();

                        renderFields();
                    },
                    selectingStart
                            ? startHour
                            : endHour,
                    selectingStart
                            ? startMinute
                            : endMinute,
                    true
            ).show();
        }

        private long getStartTimestamp() {

            Calendar start =
                    (Calendar) startDate.clone();

            if (fullDayCheck.isChecked()) {

                setMidnight(start);

            } else {

                start.set(
                        Calendar.HOUR_OF_DAY,
                        startHour
                );

                start.set(
                        Calendar.MINUTE,
                        startMinute
                );

                start.set(
                        Calendar.SECOND,
                        0
                );

                start.set(
                        Calendar.MILLISECOND,
                        0
                );
            }

            return start.getTimeInMillis();
        }

        private long getEndTimestamp() {

            Calendar end =
                    (Calendar) endDate.clone();

            if (fullDayCheck.isChecked()) {

                setMidnight(end);

                end.add(
                        Calendar.DAY_OF_MONTH,
                        1
                );

            } else {

                end.set(
                        Calendar.HOUR_OF_DAY,
                        endHour
                );

                end.set(
                        Calendar.MINUTE,
                        endMinute
                );

                end.set(
                        Calendar.SECOND,
                        0
                );

                end.set(
                        Calendar.MILLISECOND,
                        0
                );
            }

            return end.getTimeInMillis();
        }

        private void renderFields() {

            startDateButton.setText(
                    AdminTimeOffApprovalAdapter.formatDate(
                            startDate.getTimeInMillis()
                    )
            );

            endDateButton.setText(
                    AdminTimeOffApprovalAdapter.formatDate(
                            endDate.getTimeInMillis()
                    )
            );

            startTimeButton.setText(
                    formatHour(
                            startHour,
                            startMinute
                    )
            );

            endTimeButton.setText(
                    formatHour(
                            endHour,
                            endMinute
                    )
            );

            boolean fullDay =
                    fullDayCheck.isChecked();

            startTimeRow.setVisibility(
                    fullDay
                            ? View.GONE
                            : View.VISIBLE
            );

            endTimeRow.setVisibility(
                    fullDay
                            ? View.GONE
                            : View.VISIBLE
            );

            long start =
                    getStartTimestamp();

            long end =
                    getEndTimestamp();

            if (end <= start) {

                durationText.setText(
                        "Thời gian kết thúc phải sau "
                                + "thời gian bắt đầu."
                );

                durationText.setTextColor(
                        color(R.color.error)
                );

                return;
            }

            long duration =
                    (end - start) / 60000L;

            String message =
                    "Thời lượng nghỉ: "
                            + AdminTimeOffApprovalAdapter
                            .formatDuration(duration);

            if (fullDay) {

                message += "\nNghỉ đến "
                        + AdminTimeOffApprovalAdapter
                        .formatDateTime(end);
            }

            durationText.setText(message);

            durationText.setTextColor(
                    color(R.color.primary_dark)
            );
        }

        private void submit() {

            if (!canMutate()
                    || processing
                    || !barberId.equals(
                    selectedBarberId
            )) {

                return;
            }

            long start =
                    getStartTimestamp();

            long end =
                    getEndTimestamp();

            if (start <= System.currentTimeMillis()) {

                showFormError(
                        "Thời gian bắt đầu nghỉ "
                                + "phải nằm trong tương lai."
                );

                return;
            }

            if (end <= start) {

                showFormError(
                        "Thời gian kết thúc phải sau "
                                + "thời gian bắt đầu."
                );

                return;
            }

            String reason =
                    reasonInput.getText() == null
                            ? ""
                            : reasonInput.getText().toString();

            CreateTimeOffRequest request =
                    CreateTimeOffRequest.fromTimestamps(
                            start,
                            end,
                            reason
                    );

            if (!request.hasValidReason()) {

                showFormError(
                        "Lý do nghỉ không hợp lệ "
                                + "hoặc vượt quá 500 ký tự."
                );

                return;
            }

            if (!request.isValidForCreation()) {

                showFormError(
                        "Thông tin thời gian nghỉ không hợp lệ."
                );

                return;
            }

            String overlapError =
                    findOverlapError(request);

            if (overlapError != null) {

                showFormError(overlapError);

                return;
            }

            hideFormError();

            verifyBeforeCreate(
                    this,
                    request
            );
        }

        private void setBusy(
                boolean busy
        ) {
            if (dialog == null
                    || !dialog.isShowing()) {

                return;
            }

            dialog.setCancelable(!busy);

            dialog.setCanceledOnTouchOutside(
                    !busy
            );

            dialog.getButton(
                    AlertDialog.BUTTON_POSITIVE
            ).setEnabled(!busy);

            dialog.getButton(
                    AlertDialog.BUTTON_NEGATIVE
            ).setEnabled(!busy);

            dialog.getButton(
                    AlertDialog.BUTTON_POSITIVE
            ).setText(
                    busy
                            ? "Đang xử lý..."
                            : "Tạo thời gian nghỉ"
            );

            fullDayCheck.setEnabled(!busy);

            startDateButton.setEnabled(!busy);
            endDateButton.setEnabled(!busy);

            startTimeButton.setEnabled(!busy);
            endTimeButton.setEnabled(!busy);

            reasonInput.setEnabled(!busy);
        }

        private void showFormError(
                String message
        ) {
            errorText.setText(message);

            errorText.setVisibility(
                    View.VISIBLE
            );
        }

        private void hideFormError() {

            errorText.setText("");

            errorText.setVisibility(
                    View.GONE
            );
        }

        private void dismiss() {

            if (dialog != null
                    && dialog.isShowing()) {

                dialog.dismiss();
            }
        }
    }

    private void verifyBeforeCreate(
            CreateTimeOffForm form,
            CreateTimeOffRequest request
    ) {
        if (!canMutate()) {

            return;
        }

        int version = ++requestVersion;

        String barberId =
                selectedBarberId;

        processing = true;

        hideActionError();

        form.setBusy(true);

        updateControls();

        fetchRequests(
                version,
                barberId,
                latest -> {

                    replaceRequests(latest);

                    if (!request.isValidForCreation()) {

                        handleMutationError(
                                "Thời gian bắt đầu nghỉ "
                                        + "không còn hợp lệ.",
                                false
                        );

                        return;
                    }

                    String overlapError =
                            findOverlapError(request);

                    if (overlapError != null) {

                        handleMutationError(
                                overlapError,
                                false
                        );

                        return;
                    }

                    submitCreate(
                            version,
                            barberId,
                            request
                    );
                },
                message ->
                        handleMutationError(
                                message,
                                false
                        )
        );
    }

    @Nullable
    private String findOverlapError(
            CreateTimeOffRequest request
    ) {
        Long start =
                request.getStartTimestamp();

        Long end =
                request.getEndTimestamp();

        if (start == null
                || end == null) {

            return "Khoảng thời gian nghỉ không hợp lệ.";
        }

        for (TimeOffResponse existing : allRequests) {

            if (existing.overlapsRange(
                    start,
                    end
            )) {

                return "Thời gian nghỉ bị trùng với "
                        + AdminTimeOffApprovalAdapter
                        .formatDateTime(
                                existing.getStartTimestamp()
                        )
                        + " đến "
                        + AdminTimeOffApprovalAdapter
                        .formatDateTime(
                                existing.getEndTimestamp()
                        )
                        + ".";
            }
        }

        return null;
    }

    private void submitCreate(
            int version,
            String barberId,
            CreateTimeOffRequest request
    ) {
        if (!processing
                || !canHandleResult(version)) {

            return;
        }

        pendingMutation = MUTATION_CREATE;

        pendingBarberId = barberId;

        pendingTimeOffId = "";

        pendingStart =
                request.getStartTimestamp();

        pendingEnd =
                request.getEndTimestamp();

        pendingReason =
                safeText(request.getReason());

        AdminScheduleRemoteRepository.createTimeOff(
                this,
                barberId,
                request,
                new AdminScheduleRemoteRepository
                        .MutationCallback<TimeOffResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull TimeOffResponse result
                    ) {
                        if (!canHandleResult(version)) {

                            return;
                        }

                        if (!matchesPendingCreate(result)) {

                            handleMutationError(
                                    "Không xác định được "
                                            + "kết quả tạo thời gian nghỉ.",
                                    true
                            );

                            return;
                        }

                        handleMutationSuccess(
                                "Đã tạo thời gian nghỉ thành công."
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (canHandleResult(version)) {

                            handleMutationError(
                                    message,
                                    false
                            );
                        }
                    }

                    @Override
                    public void onUnknownResult(
                            @NonNull String message
                    ) {
                        if (canHandleResult(version)) {

                            handleMutationError(
                                    message,
                                    true
                            );
                        }
                    }
                }
        );
    }

    private void confirmDelete(
            TimeOffResponse request
    ) {
        if (!canMutate()
                || activeForm != null) {

            return;
        }

        TimeOffResponse current =
                findRequest(request.getId());

        if (current == null) {

            return;
        }

        String message =
                "Barber: "
                        + timeOffAdapter.resolveBarberName(
                        selectedBarberId
                )
                        + "\nBắt đầu: "
                        + AdminTimeOffApprovalAdapter
                        .formatDateTime(
                                current.getStartTimestamp()
                        )
                        + "\nKết thúc: "
                        + AdminTimeOffApprovalAdapter
                        .formatDateTime(
                                current.getEndTimestamp()
                        )
                        + "\n\nBạn có chắc chắn muốn "
                        + "xóa thời gian nghỉ này không?";

        if (current.isOngoing(
                System.currentTimeMillis()
        )) {

            message += "\n\nBarber đang trong thời gian nghỉ. "
                    + "Việc xóa có thể làm các khung giờ "
                    + "tương ứng khả dụng để đặt lịch.";
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle("Xóa thời gian nghỉ?")
                .setMessage(message)
                .setNegativeButton(
                        "Hủy",
                        null
                )
                .setPositiveButton(
                        "Xác nhận xóa",
                        (dialog, which) -> {

                            if (canMutate()) {

                                verifyBeforeDelete(current);
                            }
                        }
                )
                .show();
    }

    private void verifyBeforeDelete(
            TimeOffResponse confirmed
    ) {
        if (!canMutate()) {

            return;
        }

        String barberId =
                selectedBarberId;

        int version =
                ++requestVersion;

        processing = true;

        hideActionError();

        updateControls();

        fetchRequests(
                version,
                barberId,
                latest -> {

                    replaceRequests(latest);

                    TimeOffResponse current =
                            findRequest(
                                    confirmed.getId()
                            );

                    if (current == null) {

                        processing = false;

                        renderRequests();

                        Toast.makeText(
                                this,
                                "Thời gian nghỉ không còn "
                                        + "trong danh sách hiện tại.",
                                Toast.LENGTH_LONG
                        ).show();

                        return;
                    }

                    if (!sameTimeOff(
                            confirmed,
                            current
                    )) {

                        processing = false;

                        renderRequests();

                        showActionError(
                                "Dữ liệu thời gian nghỉ đã thay đổi. "
                                        + "Vui lòng kiểm tra "
                                        + "và xác nhận lại."
                        );

                        return;
                    }

                    submitDelete(
                            version,
                            barberId,
                            current.getId()
                    );
                },
                message ->
                        handleMutationError(
                                message,
                                false
                        )
        );
    }

    private void submitDelete(
            int version,
            String barberId,
            String timeOffId
    ) {
        if (!processing
                || !canHandleResult(version)) {

            return;
        }

        pendingMutation = MUTATION_DELETE;

        pendingBarberId = barberId;

        pendingTimeOffId =
                normalizeId(timeOffId);

        pendingStart = 0L;
        pendingEnd = 0L;
        pendingReason = "";

        AdminScheduleRemoteRepository.deleteTimeOff(
                this,
                barberId,
                timeOffId,
                new AdminScheduleRemoteRepository
                        .MutationCallback<TimeOffResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull TimeOffResponse result
                    ) {
                        if (!canHandleResult(version)) {

                            return;
                        }

                        if (!pendingTimeOffId.equals(
                                normalizeId(result.getId())
                        )
                                || !pendingBarberId.equals(
                                normalizeId(
                                        result.getBarberId()
                                )
                        )) {

                            handleMutationError(
                                    "Không xác định được "
                                            + "kết quả xóa thời gian nghỉ.",
                                    true
                            );

                            return;
                        }

                        handleMutationSuccess(
                                "Đã xóa thời gian nghỉ."
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (canHandleResult(version)) {

                            handleMutationError(
                                    message,
                                    false
                            );
                        }
                    }

                    @Override
                    public void onUnknownResult(
                            @NonNull String message
                    ) {
                        if (canHandleResult(version)) {

                            handleMutationError(
                                    message,
                                    true
                            );
                        }
                    }
                }
        );
    }

    private void handleMutationSuccess(
            String message
    ) {
        processing = false;

        clearPendingMutation();

        requiresRefresh = false;

        if (activeForm != null) {

            activeForm.dismiss();
        }

        hideActionError();

        Toast.makeText(
                this,
                message,
                Toast.LENGTH_SHORT
        ).show();

        loadSelectedRequests(false);
    }

    private void handleMutationError(
            @Nullable String message,
            boolean unknownResult
    ) {
        processing = false;

        String error =
                displayText(
                        message,
                        "Không thể cập nhật thời gian nghỉ."
                );

        if (unknownResult) {

            requiresRefresh = true;

            if (activeForm != null) {

                activeForm.dismiss();
            }

        } else {

            clearPendingMutation();

            if (activeForm != null) {

                activeForm.setBusy(false);

                activeForm.showFormError(error);
            }
        }

        renderRequests();

        showActionError(error);

        updateWarnings();

        updateControls();

        if (activeForm == null) {

            new MaterialAlertDialogBuilder(this)
                    .setTitle(
                            unknownResult
                                    ? "Cần xác minh kết quả"
                                    : "Không thể cập nhật"
                    )
                    .setMessage(error)
                    .setPositiveButton(
                            "Đã hiểu",
                            null
                    )
                    .show();
        }
    }

    private void verifyPendingMutation() {

        String message;

        if (MUTATION_CREATE.equals(
                pendingMutation
        )) {

            boolean found = false;

            for (TimeOffResponse request : allRequests) {

                if (matchesPendingCreate(request)) {

                    found = true;

                    break;
                }
            }

            message = found
                    ? "Danh sách hiện tại có khoảng thời gian "
                      + "nghỉ khớp với yêu cầu tạo trước đó."
                    : "Chưa tìm thấy khoảng thời gian nghỉ "
                      + "khớp yêu cầu trước đó. "
                      + "Điều này không khẳng định yêu cầu "
                      + "ban đầu đã thất bại. "
                      + "Hãy kiểm tra kỹ trước khi tạo lại.";

        } else if (MUTATION_DELETE.equals(
                pendingMutation
        )) {

            boolean exists =
                    findRequest(
                            pendingTimeOffId
                    ) != null;

            message = exists
                    ? "Thời gian nghỉ cần xóa vẫn còn "
                      + "trong danh sách vừa tải. "
                      + "Chưa thể khẳng định yêu cầu trước đó "
                      + "đã thất bại."
                    : "Thời gian nghỉ cần xóa không còn "
                      + "trong danh sách vừa tải.";

        } else {

            message =
                    "Đã tải lại dữ liệu hiện tại. "
                            + "Vui lòng kiểm tra trước khi "
                            + "thực hiện thay đổi mới.";
        }

        clearPendingMutation();

        requiresRefresh = false;

        new MaterialAlertDialogBuilder(this)
                .setTitle("Kết quả kiểm tra lại")
                .setMessage(message)
                .setPositiveButton(
                        "Đã hiểu",
                        null
                )
                .show();
    }

    private boolean matchesPendingCreate(
            TimeOffResponse request
    ) {
        return request != null
                && request.isValid()
                && pendingBarberId.equals(
                normalizeId(
                        request.getBarberId()
                )
        )
                && Objects.equals(
                request.getStartTimestamp(),
                pendingStart
        )
                && Objects.equals(
                request.getEndTimestamp(),
                pendingEnd
        )
                && pendingReason.equals(
                safeText(
                        request.getReason()
                )
        );
    }

    private void clearPendingMutation() {

        pendingMutation = "";
        pendingBarberId = "";
        pendingTimeOffId = "";
        pendingReason = "";

        pendingStart = 0L;
        pendingEnd = 0L;
    }

    @Nullable
    private TimeOffResponse findRequest(
            @Nullable String id
    ) {
        String normalized =
                normalizeId(id);

        if (normalized.isEmpty()) {

            return null;
        }

        for (TimeOffResponse request : allRequests) {

            if (normalized.equals(
                    normalizeId(request.getId())
            )
                    && selectedBarberId.equals(
                    normalizeId(
                            request.getBarberId()
                    )
            )) {

                return request;
            }
        }

        return null;
    }

    private boolean sameTimeOff(
            TimeOffResponse first,
            TimeOffResponse second
    ) {
        return Objects.equals(
                normalizeId(first.getId()),
                normalizeId(second.getId())
        )
                && Objects.equals(
                normalizeId(first.getBarberId()),
                normalizeId(second.getBarberId())
        )
                && Objects.equals(
                first.getStartTimestamp(),
                second.getStartTimestamp()
        )
                && Objects.equals(
                first.getEndTimestamp(),
                second.getEndTimestamp()
        )
                && Objects.equals(
                first.getReason(),
                second.getReason()
        )
                && Objects.equals(
                first.getUpdatedAt(),
                second.getUpdatedAt()
        );
    }

    private void requestRefresh() {

        if (loading
                || processing
                || activeForm != null
                || !ensureAdminSession()) {

            return;
        }

        if (!requiresRefresh) {

            loadReferenceData(true);

            return;
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle("Kiểm tra lại thời gian nghỉ")
                .setMessage(
                        "Kết quả cập nhật trước đó "
                                + "chưa được xác nhận. "
                                + "Hệ thống sẽ tải lại dữ liệu "
                                + "để bạn kiểm tra trước khi "
                                + "thực hiện thay đổi khác."
                )
                .setNegativeButton(
                        "Hủy",
                        null
                )
                .setPositiveButton(
                        "Tải lại",
                        (dialog, which) ->
                                loadReferenceData(true)
                )
                .show();
    }

    private boolean canMutate() {

        return dataReady
                && requestsReady
                && !selectedBarberId.isEmpty()
                && barbers.containsKey(
                selectedBarberId
        )
                && !loading
                && !processing
                && !requiresRefresh
                && ensureAdminSession();
    }

    private void resetRequests() {

        ++requestVersion;

        allRequests.clear();

        requestsReady = false;

        timeOffAdapter.clearRequests();

        hideActionError();

        visible(
                R.id.cardAdminTimeOffSummary,
                false
        );
    }

    private void showNoBarberState() {

        loading = false;
        loadingBarbers = false;
        requestsReady = false;

        allRequests.clear();

        timeOffAdapter.clearRequests();

        visible(
                R.id.cardAdminTimeOffSummary,
                false
        );

        text(R.id.txtAdminTimeOffResultCount)
                .setText(
                        "Chưa chọn Barber"
                );

        text(R.id.txtAdminTimeOffNoBarberMessage)
                .setText(
                        barberOptions.size() <= 1
                                ? "Không có Barber "
                                  + "thuộc chi nhánh đã chọn."
                                : "Chọn một Barber để xem "
                                  + "và quản lý thời gian nghỉ."
                );

        setContentState(
                ContentState.NO_BARBER
        );

        updateWarnings();

        updateControls();
    }

    private void showLoading(
            String message
    ) {
        loading = true;

        visible(
                R.id.cardAdminTimeOffSummary,
                false
        );

        text(R.id.txtAdminTimeOffLoadingMessage)
                .setText(message);

        text(R.id.txtAdminTimeOffResultCount)
                .setText(message);

        setContentState(
                ContentState.LOADING
        );

        updateControls();
    }

    private void showLoadError(
            String message
    ) {
        loading = false;
        loadingBarbers = false;
        processing = false;
        requestsReady = false;

        allRequests.clear();

        timeOffAdapter.clearRequests();

        visible(
                R.id.cardAdminTimeOffSummary,
                false
        );

        text(R.id.txtAdminTimeOffResultCount)
                .setText(
                        "Không thể tải dữ liệu"
                );

        text(R.id.txtAdminTimeOffErrorMessage)
                .setText(
                        displayText(
                                message,
                                "Không thể tải thời gian nghỉ."
                        )
                );

        setContentState(
                ContentState.ERROR
        );

        updateWarnings();

        updateControls();
    }

    private void setContentState(
            ContentState state
    ) {
        visible(
                R.id.layoutAdminTimeOffLoading,
                state == ContentState.LOADING
        );

        visible(
                R.id.layoutAdminTimeOffNoBarber,
                state == ContentState.NO_BARBER
        );

        visible(
                R.id.recyclerAdminTimeOffRequests,
                state == ContentState.LIST
        );

        visible(
                R.id.layoutAdminTimeOffEmpty,
                state == ContentState.EMPTY
        );

        visible(
                R.id.layoutAdminTimeOffError,
                state == ContentState.ERROR
        );
    }

    private void updateWarnings() {

        StringBuilder warning =
                new StringBuilder();

        if (requiresRefresh) {

            appendWarning(
                    warning,
                    "Kết quả cập nhật trước đó "
                            + "chưa được xác nhận. "
                            + "Vui lòng làm mới dữ liệu."
            );
        }

        BarberResponse barber =
                barbers.get(selectedBarberId);

        if (barber != null) {

            if (!barber.isActive()) {

                appendWarning(
                        warning,
                        "Barber hiện đang ngừng hoạt động."
                );
            }

            BranchResponse branch =
                    branches.get(
                            normalizeId(
                                    barber.getBranchId()
                            )
                    );

            if (branch == null) {

                appendWarning(
                        warning,
                        "Chưa xác định được thông tin "
                                + "chi nhánh của Barber."
                );

            } else if (!branch.isActive()) {

                appendWarning(
                        warning,
                        "Chi nhánh hiện đang ngừng hoạt động."
                );
            }
        }

        text(R.id.txtAdminTimeOffWarning)
                .setText(
                        warning.toString()
                );

        visible(
                R.id.cardAdminTimeOffWarning,
                warning.length() > 0
        );
    }

    private void appendWarning(
            StringBuilder builder,
            String message
    ) {
        if (builder.length() > 0) {

            builder.append("\n\n");
        }

        builder.append(message);
    }

    private void updateControls() {

        boolean idle =
                !loading
                        && !processing
                        && activeForm == null;

        boolean canSelect =
                idle
                        && dataReady
                        && !requiresRefresh;

        boolean canEdit =
                canSelect
                        && requestsReady
                        && !selectedBarberId.isEmpty()
                        && barbers.containsKey(
                        selectedBarberId
                );

        branchDropdown.setEnabled(
                canSelect
                        && !branchOptions.isEmpty()
        );

        barberDropdown.setEnabled(
                canSelect
                        && !barberOptions.isEmpty()
        );

        statusDropdown.setEnabled(
                idle && requestsReady
        );

        btnRefresh.setEnabled(idle);

        btnRetry.setEnabled(idle);

        btnAdd.setEnabled(canEdit);

        timeOffAdapter.setInteractionEnabled(
                canEdit
        );

        visible(
                R.id.progressAdminTimeOffHeader,
                loading
        );

        visible(
                R.id.progressAdminTimeOffBarbers,
                loadingBarbers
        );

        visible(
                R.id.progressAdminTimeOffProcessing,
                processing
        );
    }

    private void showActionError(
            String message
    ) {
        text(R.id.txtAdminTimeOffActionError)
                .setText(message);

        visible(
                R.id.txtAdminTimeOffActionError,
                true
        );
    }

    private void hideActionError() {

        text(R.id.txtAdminTimeOffActionError)
                .setText("");

        visible(
                R.id.txtAdminTimeOffActionError,
                false
        );
    }

    private void attemptToLeave() {

        if (processing) {

            Toast.makeText(
                    this,
                    "Đang xử lý yêu cầu cập nhật.",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        if (requiresRefresh) {

            new MaterialAlertDialogBuilder(this)
                    .setTitle("Rời khỏi màn hình?")
                    .setMessage(
                            "Kết quả cập nhật trước đó "
                                    + "chưa được xác nhận. "
                                    + "Bạn nên kiểm tra lại dữ liệu "
                                    + "trước khi rời khỏi màn hình."
                    )
                    .setNegativeButton(
                            "Ở lại",
                            null
                    )
                    .setPositiveButton(
                            "Rời trang",
                            (dialog, which) ->
                                    finish()
                    )
                    .show();

            return;
        }

        finish();
    }

    private void readIntentData() {

        Intent intent =
                getIntent();

        if (intent == null) {

            return;
        }

        selectedBranchId =
                normalizeId(
                        intent.getStringExtra(
                                EXTRA_BRANCH_ID
                        )
                );

        selectedBarberId =
                normalizeId(
                        intent.getStringExtra(
                                EXTRA_BARBER_ID
                        )
                );
    }

    private void restoreState(
            @Nullable Bundle state
    ) {
        if (state == null
                || !Objects.equals(
                screenSession.getGeneration(),
                state.getString("session")
        )) {

            return;
        }

        selectedBranchId =
                normalizeId(
                        state.getString("branchId")
                );

        selectedBarberId =
                normalizeId(
                        state.getString("barberId")
                );

        String savedStatus =
                state.getString(
                        "status",
                        STATUS_ALL
                );

        selectedStatus =
                isValidStatus(savedStatus)
                        ? savedStatus
                        : STATUS_ALL;

        pendingMutation =
                safeText(
                        state.getString("pendingMutation")
                );

        pendingBarberId =
                normalizeId(
                        state.getString("pendingBarberId")
                );

        pendingTimeOffId =
                normalizeId(
                        state.getString("pendingTimeOffId")
                );

        pendingReason =
                safeText(
                        state.getString("pendingReason")
                );

        pendingStart =
                state.getLong("pendingStart", 0L);

        pendingEnd =
                state.getLong("pendingEnd", 0L);

        requiresRefresh =
                state.getBoolean(
                        "requiresRefresh",
                        false
                )
                        || !pendingMutation.isEmpty();
    }

    private boolean isValidStatus(
            String status
    ) {
        return STATUS_ALL.equals(status)
                || STATUS_UPCOMING.equals(status)
                || STATUS_ONGOING.equals(status)
                || STATUS_PAST.equals(status);
    }

    private boolean canHandleResult(
            int version
    ) {
        return version == requestVersion
                && !isDestroyed()
                && !isFinishing()
                && !redirectingToLogin
                && ensureAdminSession();
    }

    private boolean hasValidAdminSession() {

        return sessionManager != null
                && screenSession != null
                && screenSession.isAuthenticated()
                && SessionManager.ROLE_ADMIN.equals(
                screenSession.getUserRole()
        )
                && sessionManager.isAdmin()
                && sessionManager.hasAuthenticatedSession()
                && sessionManager.isCurrentSession(
                screenSession
        );
    }

    private boolean ensureAdminSession() {

        if (hasValidAdminSession()) {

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

        ++requestVersion;

        statusHandler.removeCallbacks(
                statusRefreshTask
        );

        if (activeForm != null) {

            activeForm.dismiss();
        }

        if (timeOffAdapter != null) {

            timeOffAdapter.setInteractionEnabled(
                    false
            );

            timeOffAdapter.clearRequests();
        }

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

    private LinearLayout createVerticalContainer(
            LinearLayout parent
    ) {
        LinearLayout layout =
                new LinearLayout(this);

        layout.setOrientation(
                LinearLayout.VERTICAL
        );

        parent.addView(
                layout,
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                )
        );

        return layout;
    }

    private MaterialButton createDialogButton(
            LinearLayout parent
    ) {
        MaterialButton button =
                new MaterialButton(
                        this,
                        null,
                        com.google.android.material.R.attr.materialButtonOutlinedStyle
                );

        button.setAllCaps(false);

        button.setTextColor(
                color(R.color.primary_dark)
        );

        button.setCornerRadius(dp(12));

        button.setMinHeight(dp(48));

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        params.topMargin = dp(4);
        params.bottomMargin = dp(8);

        parent.addView(
                button,
                params
        );

        return button;
    }

    private TextView addDialogText(
            LinearLayout parent,
            String value,
            int size,
            int colorResource,
            boolean bold
    ) {
        TextView textView =
                new TextView(this);

        textView.setText(value);

        textView.setTextSize(size);

        textView.setTextColor(
                color(colorResource)
        );

        textView.setLineSpacing(
                dp(2),
                1.0f
        );

        if (bold) {

            textView.setTypeface(
                    textView.getTypeface(),
                    android.graphics.Typeface.BOLD
            );
        }

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        params.topMargin = dp(6);

        parent.addView(
                textView,
                params
        );

        return textView;
    }

    private void setMidnight(
            Calendar calendar
    ) {
        calendar.set(
                Calendar.HOUR_OF_DAY,
                0
        );

        calendar.set(
                Calendar.MINUTE,
                0
        );

        calendar.set(
                Calendar.SECOND,
                0
        );

        calendar.set(
                Calendar.MILLISECOND,
                0
        );
    }

    private String formatHour(
            int hour,
            int minute
    ) {
        return String.format(
                Locale.US,
                "%02d:%02d",
                hour,
                minute
        );
    }

    private String getBranchName(
            String branchId
    ) {
        BranchResponse branch =
                branches.get(
                        normalizeId(branchId)
                );

        return branch == null
                ? "Chưa xác định"
                : displayText(
                branch.getName(),
                "Chi nhánh"
        );
    }

    private String normalizeId(
            @Nullable String value
    ) {
        String normalized =
                safeText(value);

        return UUID_PATTERN.matcher(
                normalized
        ).matches()
                ? normalized.toLowerCase(
                Locale.ROOT
        )
                : "";
    }

    private String shortId(
            String id
    ) {
        return id.length() > 8
                ? id.substring(0, 8)
                : id;
    }

    private String safeText(
            @Nullable String value
    ) {
        return value == null
                ? ""
                : value.trim();
    }

    private String displayText(
            @Nullable String value,
            String fallback
    ) {
        String normalized =
                safeText(value);

        return normalized.isEmpty()
                ? fallback
                : normalized;
    }

    private View view(
            int resourceId
    ) {
        return findViewById(resourceId);
    }

    private TextView text(
            int resourceId
    ) {
        return findViewById(resourceId);
    }

    private void visible(
            int resourceId,
            boolean visible
    ) {
        view(resourceId).setVisibility(
                visible
                        ? View.VISIBLE
                        : View.GONE
        );
    }

    private int color(
            int resourceId
    ) {
        return ContextCompat.getColor(
                this,
                resourceId
        );
    }

    private int dp(
            int value
    ) {
        return Math.round(
                value
                        * getResources()
                        .getDisplayMetrics().density
        );
    }

    @Override
    protected void onSaveInstanceState(
            @NonNull Bundle outState
    ) {
        super.onSaveInstanceState(outState);

        if (!hasValidAdminSession()) {

            return;
        }

        outState.putString(
                "session",
                screenSession.getGeneration()
        );

        outState.putString(
                "branchId",
                selectedBranchId
        );

        outState.putString(
                "barberId",
                selectedBarberId
        );

        outState.putString(
                "status",
                selectedStatus
        );

        outState.putString(
                "pendingMutation",
                pendingMutation
        );

        outState.putString(
                "pendingBarberId",
                pendingBarberId
        );

        outState.putString(
                "pendingTimeOffId",
                pendingTimeOffId
        );

        outState.putString(
                "pendingReason",
                pendingReason
        );

        outState.putLong(
                "pendingStart",
                pendingStart
        );

        outState.putLong(
                "pendingEnd",
                pendingEnd
        );

        outState.putBoolean(
                "requiresRefresh",
                requiresRefresh
                        || !pendingMutation.isEmpty()
        );
    }

    @Override
    protected void onDestroy() {

        ++requestVersion;

        viewsInitialized = false;

        statusHandler.removeCallbacks(
                statusRefreshTask
        );

        if (activeForm != null) {

            activeForm.dismiss();
        }

        if (recyclerRequests != null) {

            recyclerRequests.setAdapter(null);
        }

        super.onDestroy();
    }
}
