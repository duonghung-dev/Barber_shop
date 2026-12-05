
package com.example.barber_shop.ui.admin.service;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.dto.response.BarberResponse;
import com.example.barber_shop.data.remote.dto.response.BranchResponse;
import com.example.barber_shop.data.remote.dto.response.ServiceResponse;
import com.example.barber_shop.data.repository.AdminBarberRemoteRepository;
import com.example.barber_shop.data.repository.AdminBranchRemoteRepository;
import com.example.barber_shop.data.repository.AdminServiceRemoteRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

public class AdminBarberServiceAssignmentActivity
        extends AppCompatActivity {

    public static final String EXTRA_BARBER_ID =
            "extra_admin_barber_id";

    private static final String STATE_SESSION =
            "state_assignment_session";

    private static final String STATE_BRANCH_ID =
            "state_assignment_branch_id";

    private static final String STATE_BARBER_ID =
            "state_assignment_barber_id";

    private static final String STATE_SAVED_IDS =
            "state_assignment_saved_ids";

    private static final String STATE_DRAFT_IDS =
            "state_assignment_draft_ids";

    private static final String STATE_SEARCH =
            "state_assignment_search";

    private static final String STATE_STATUS =
            "state_assignment_status";

    private static final String STATE_SELECTION =
            "state_assignment_selection";

    private static final String STATE_UNCONFIRMED =
            "state_assignment_unconfirmed";

    private static final int MAX_SERVICES =
            AdminServiceAssignmentAdapter.MAX_ASSIGNED_SERVICES;

    private static final Pattern UUID_PATTERN =
            Pattern.compile(
                    "^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$",
                    Pattern.CASE_INSENSITIVE
            );

    private MaterialToolbar toolbar;

    private MaterialAutoCompleteTextView branchDropdown;
    private MaterialAutoCompleteTextView barberDropdown;

    private TextInputEditText searchInput;

    private ChipGroup statusGroup;
    private ChipGroup selectionGroup;

    private RecyclerView recyclerServices;

    private MaterialButton btnSave;
    private MaterialButton btnCancel;
    private MaterialButton btnReset;

    private SessionManager sessionManager;

    private SessionManager.SessionSnapshot screenSession;

    private AdminServiceAssignmentAdapter serviceAdapter;

    private final Map<String, BranchResponse> branches =
            new LinkedHashMap<>();

    private final Map<String, BarberResponse> barbers =
            new LinkedHashMap<>();

    private final Map<String, ServiceResponse> services =
            new LinkedHashMap<>();

    private final List<DropdownOption> branchOptions =
            new ArrayList<>();

    private final List<DropdownOption> barberOptions =
            new ArrayList<>();

    @Nullable
    private BarberResponse selectedBarber;

    @Nullable
    private ArrayList<String> restoredSavedIds;

    @Nullable
    private ArrayList<String> restoredDraftIds;

    private String selectedBranchId = "";
    private String selectedBarberId = "";

    private boolean dataReady;
    private boolean assignmentReady;
    private boolean loading;
    private boolean loadingBarbers;
    private boolean saving;
    private boolean redirectingToLogin;
    private boolean concurrentConflict;
    private boolean saveResultUnconfirmed;

    private int requestVersion;

    private enum ContentState {
        LOADING,
        NO_BARBER,
        LIST,
        EMPTY,
        ERROR
    }

    private static final class DropdownOption {

        private final String id;
        private final String label;

        private DropdownOption(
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

        screenSession =
                sessionManager.getSessionSnapshot();

        if (!hasValidAdminSession()) {
            openLogin();
            return;
        }

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_admin_barber_service_assignment
        );

        setupWindowInsets();
        initViews();
        setupRecyclerView();
        restoreState(savedInstanceState);
        setupListeners();
        setupBackNavigation();

        loadAllData();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (!isFinishing()
                && !isDestroyed()
                && !redirectingToLogin) {

            ensureAdminSession();
        }
    }

    private void setupWindowInsets() {

        View root = view(R.id.adminAssignmentRoot);

        int left = root.getPaddingLeft();
        int top = root.getPaddingTop();
        int right = root.getPaddingRight();
        int bottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (v, windowInsets) -> {

                    Insets insets = windowInsets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
                                    | WindowInsetsCompat.Type.ime()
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

    private void initViews() {

        toolbar = findViewById(
                R.id.toolbarAdminAssignment
        );

        branchDropdown = findViewById(
                R.id.actAdminAssignmentBranch
        );

        barberDropdown = findViewById(
                R.id.actAdminAssignmentBarber
        );

        searchInput = findViewById(
                R.id.edtAdminAssignmentSearch
        );

        statusGroup = findViewById(
                R.id.chipGroupAdminAssignmentServiceStatus
        );

        selectionGroup = findViewById(
                R.id.chipGroupAdminAssignmentSelection
        );

        recyclerServices = findViewById(
                R.id.recyclerAdminAssignmentServices
        );

        btnSave = findViewById(
                R.id.btnAdminAssignmentSave
        );

        btnCancel = findViewById(
                R.id.btnAdminAssignmentCancel
        );

        btnReset = findViewById(
                R.id.btnAdminAssignmentReset
        );

        branchDropdown.setSaveEnabled(false);
        barberDropdown.setSaveEnabled(false);
        searchInput.setSaveEnabled(false);

        disableAutomaticChipState(statusGroup);
        disableAutomaticChipState(selectionGroup);
    }

    private void disableAutomaticChipState(
            @NonNull ChipGroup group
    ) {
        group.setSaveEnabled(false);

        for (int i = 0; i < group.getChildCount(); i++) {

            group.getChildAt(i).setSaveEnabled(false);
        }
    }

    private void setupRecyclerView() {

        serviceAdapter =
                new AdminServiceAssignmentAdapter(
                        this::onSelectionChanged
                );

        recyclerServices.setLayoutManager(
                new LinearLayoutManager(this)
        );

        recyclerServices.setHasFixedSize(false);

        recyclerServices.setItemAnimator(null);

        recyclerServices.setAdapter(serviceAdapter);
    }

    private void setupListeners() {

        toolbar.setNavigationOnClickListener(
                v -> attemptToLeave()
        );

        btnCancel.setOnClickListener(
                v -> attemptToLeave()
        );

        btnSave.setOnClickListener(
                v -> confirmSave()
        );

        btnReset.setOnClickListener(
                v -> confirmReset()
        );

        view(R.id.btnAdminAssignmentRetry)
                .setOnClickListener(v -> loadAllData());

        branchDropdown.setOnItemClickListener(
                (parent, v, position, id) -> {

                    if (position < 0
                            || position >= branchOptions.size()) {
                        restoreDropdownLabels();
                        return;
                    }

                    String targetId =
                            branchOptions.get(position).id;

                    restoreDropdownLabels();

                    requestBranchChange(targetId);
                }
        );

        barberDropdown.setOnItemClickListener(
                (parent, v, position, id) -> {

                    if (position < 0
                            || position >= barberOptions.size()) {
                        restoreDropdownLabels();
                        return;
                    }

                    String targetId =
                            barberOptions.get(position).id;

                    restoreDropdownLabels();

                    requestBarberChange(targetId);
                }
        );

        searchInput.addTextChangedListener(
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
                        applyServiceFilters();
                    }

                    @Override
                    public void afterTextChanged(
                            Editable editable
                    ) {
                    }
                }
        );

        statusGroup.setOnCheckedStateChangeListener(
                (group, checkedIds) -> applyServiceFilters()
        );

        selectionGroup.setOnCheckedStateChangeListener(
                (group, checkedIds) -> applyServiceFilters()
        );
    }

    private void setupBackNavigation() {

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

    private void loadAllData() {

        if (loading || saving
                || !ensureAdminSession()) {
            return;
        }

        if (assignmentReady) {

            restoredSavedIds = new ArrayList<>(
                    serviceAdapter.getSavedServiceIds()
            );

            restoredDraftIds = new ArrayList<>(
                    serviceAdapter.getSelectedServiceIds()
            );
        }

        int version = ++requestVersion;

        dataReady = false;
        assignmentReady = false;
        selectedBarber = null;
        concurrentConflict = false;

        branches.clear();
        barbers.clear();
        services.clear();

        branchOptions.clear();
        barberOptions.clear();

        serviceAdapter.clearAssignmentState();
        serviceAdapter.clearServices();

        setLoading(true, false);

        hideInlineError();
        updateBarberInfo();
        updateSummary();

        showContentState(ContentState.LOADING);

        text(R.id.txtAdminAssignmentResultCount)
                .setText("Đang tải dữ liệu quản trị...");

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

                            String id = normalizeId(
                                    branch.getId()
                            );

                            if (id.isEmpty()) {

                                showLoadError(
                                        "Dữ liệu chi nhánh không hợp lệ."
                                );

                                return;
                            }

                            branches.put(id, branch);
                        }

                        if (!selectedBranchId.isEmpty()
                                && !branches.containsKey(
                                selectedBranchId
                        )) {

                            selectedBranchId = "";
                        }

                        buildBranchOptions();

                        loadServiceCatalog(version);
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

    private void loadServiceCatalog(int version) {

        AdminServiceRemoteRepository.getAllServices(
                this,
                new AdminServiceRemoteRepository
                        .ResultCallback<List<ServiceResponse>>() {

                    @Override
                    public void onSuccess(
                            @NonNull List<ServiceResponse> result
                    ) {
                        if (!canHandleResult(version)) {
                            return;
                        }

                        if (!replaceServiceCatalog(result)) {

                            showLoadError(
                                    "Danh mục dịch vụ trả về "
                                            + "không hợp lệ."
                            );

                            return;
                        }

                        dataReady = true;

                        loadBarbersInternal(version);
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

    private boolean replaceServiceCatalog(
            @NonNull List<ServiceResponse> result
    ) {
        Map<String, ServiceResponse> updated =
                new LinkedHashMap<>();

        for (ServiceResponse service : result) {

            if (service == null) {
                return false;
            }

            String id = normalizeId(
                    service.getId()
            );

            if (id.isEmpty()
                    || updated.containsKey(id)) {

                return false;
            }

            if (!"ACTIVE".equals(service.getStatus())
                    && !"INACTIVE".equals(service.getStatus())) {

                return false;
            }

            updated.put(id, service);
        }

        services.clear();
        services.putAll(updated);

        return true;
    }

    private void loadBarbers() {

        if (!dataReady
                || saving
                || !ensureAdminSession()) {
            return;
        }

        int version = ++requestVersion;

        setLoading(true, true);

        showContentState(ContentState.LOADING);

        loadBarbersInternal(version);
    }

    private void loadBarbersInternal(int version) {

        loadingBarbers = true;

        updateControls();

        barbers.clear();
        barberOptions.clear();

        String requestedBranchId =
                selectedBranchId;

        text(R.id.txtAdminAssignmentResultCount)
                .setText("Đang tải danh sách Barber...");

        AdminBarberRemoteRepository.getBarbers(
                this,
                null,
                requestedBranchId.isEmpty()
                        ? null
                        : requestedBranchId,
                null,
                AdminBarberRemoteRepository.STATUS_ALL,
                new AdminBarberRemoteRepository
                        .ResultCallback<List<BarberResponse>>() {

                    @Override
                    public void onSuccess(
                            @NonNull List<BarberResponse> result
                    ) {
                        if (!canHandleResult(version)
                                || !requestedBranchId.equals(
                                selectedBranchId
                        )) {
                            return;
                        }

                        for (BarberResponse barber : result) {

                            String id = normalizeId(
                                    barber.getId()
                            );

                            if (id.isEmpty()) {

                                showLoadError(
                                        "Dữ liệu Barber không hợp lệ."
                                );

                                return;
                            }

                            if (!requestedBranchId.isEmpty()
                                    && !requestedBranchId.equals(
                                    normalizeId(
                                            barber.getBranchId()
                                    )
                            )) {

                                showLoadError(
                                        "Danh sách Barber không đúng "
                                                + "chi nhánh đã chọn."
                                );

                                return;
                            }

                            barbers.put(id, barber);
                        }

                        loadingBarbers = false;

                        buildBarberOptions();

                        restoreDropdownLabels();

                        if (selectedBarberId.isEmpty()) {

                            setLoading(false, false);

                            showNoBarberState();

                            return;
                        }

                        if (!barbers.containsKey(
                                selectedBarberId
                        )) {

                            if (!selectedBranchId.isEmpty()) {

                                selectedBranchId = "";

                                restoreDropdownLabels();

                                loadBarbersInternal(version);

                                return;
                            }

                            showLoadError(
                                    "Không tìm thấy Barber đã chọn. "
                                            + "Vui lòng chọn Barber khác "
                                            + "hoặc tải lại dữ liệu."
                            );

                            return;
                        }

                        loadAssignmentInternal(
                                version,
                                selectedBarberId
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

    private void buildBranchOptions() {

        branchOptions.clear();

        branchOptions.add(
                new DropdownOption(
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

            String id = normalizeId(branch.getId());

            String label = displayText(
                    branch.getName(),
                    id
            );

            if (!branch.isActive()) {

                label += " · Ngừng hoạt động";
            }

            label += " (" + shortId(id) + ")";

            branchOptions.add(
                    new DropdownOption(id, label)
            );
        }

        bindDropdownOptions(
                branchDropdown,
                branchOptions
        );
    }

    private void buildBarberOptions() {

        barberOptions.clear();

        barberOptions.add(
                new DropdownOption(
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

            String id = normalizeId(barber.getId());

            String label = displayText(
                    barber.getName(),
                    id
            );

            if (selectedBranchId.isEmpty()) {

                label += " · "
                        + getBranchName(
                        barber.getBranchId()
                );
            }

            if (!barber.isActive()) {

                label += " · Ngừng hoạt động";
            }

            label += " (" + shortId(id) + ")";

            barberOptions.add(
                    new DropdownOption(id, label)
            );
        }

        bindDropdownOptions(
                barberDropdown,
                barberOptions
        );
    }

    private void bindDropdownOptions(
            @NonNull MaterialAutoCompleteTextView dropdown,
            @NonNull List<DropdownOption> options
    ) {
        List<String> labels = new ArrayList<>();

        for (DropdownOption option : options) {

            labels.add(option.label);
        }

        ArrayAdapter<String> adapter =
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_dropdown_item_1line,
                        labels
                );

        dropdown.setAdapter(adapter);
    }

    private void restoreDropdownLabels() {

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
    }

    @NonNull
    private String findOptionLabel(
            @NonNull List<DropdownOption> options,
            @NonNull String targetId,
            @NonNull String fallback
    ) {
        for (DropdownOption option : options) {

            if (option.id.equals(targetId)) {

                return option.label;
            }
        }

        return fallback;
    }

    private void requestBranchChange(
            @NonNull String branchId
    ) {
        if (loading || saving
                || !dataReady
                || !ensureAdminSession()
                || selectedBranchId.equals(branchId)) {
            return;
        }

        if (!branchId.isEmpty()
                && !branches.containsKey(branchId)) {
            return;
        }

        confirmDiscardChanges(
                "Thay đổi chi nhánh?",
                () -> {

                    clearAssignmentContext();

                    selectedBranchId = branchId;
                    selectedBarberId = "";

                    barbers.clear();
                    barberOptions.clear();

                    restoreDropdownLabels();

                    loadBarbers();
                }
        );
    }

    private void requestBarberChange(
            @NonNull String barberId
    ) {
        if (loading || saving
                || !dataReady
                || !ensureAdminSession()
                || selectedBarberId.equals(barberId)) {
            return;
        }

        if (!barberId.isEmpty()
                && !barbers.containsKey(barberId)) {
            return;
        }

        confirmDiscardChanges(
                "Thay đổi Barber?",
                () -> {

                    clearAssignmentContext();

                    selectedBarberId = barberId;

                    restoreDropdownLabels();

                    if (barberId.isEmpty()) {

                        showNoBarberState();

                    } else {

                        loadAssignment();
                    }
                }
        );
    }

    private void clearAssignmentContext() {

        ++requestVersion;

        assignmentReady = false;

        selectedBarber = null;

        restoredSavedIds = null;
        restoredDraftIds = null;

        concurrentConflict = false;
        saveResultUnconfirmed = false;

        serviceAdapter.clearAssignmentState();
        serviceAdapter.clearServices();

        hideInlineError();

        updateBarberInfo();
        updateSummary();
        updateControls();
    }

    private void loadAssignment() {

        if (loading || saving
                || !dataReady
                || !ensureAdminSession()) {
            return;
        }

        if (selectedBarberId.isEmpty()) {

            showNoBarberState();

            return;
        }

        int version = ++requestVersion;

        setLoading(true, false);

        showContentState(ContentState.LOADING);

        loadAssignmentInternal(
                version,
                selectedBarberId
        );
    }

    private void loadAssignmentInternal(
            int version,
            @NonNull String requestedBarberId
    ) {
        assignmentReady = false;

        text(R.id.txtAdminAssignmentResultCount)
                .setText("Đang tải phân công hiện tại...");

        updateControls();

        AdminBarberRemoteRepository.getBarberById(
                this,
                requestedBarberId,
                new AdminBarberRemoteRepository
                        .ResultCallback<BarberResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull BarberResponse barber
                    ) {
                        if (!canHandleResult(version)
                                || !requestedBarberId.equals(
                                selectedBarberId
                        )) {
                            return;
                        }

                        if (!requestedBarberId.equals(
                                normalizeId(barber.getId())
                        )) {

                            showLoadError(
                                    "Thông tin Barber trả về "
                                            + "không chính xác."
                            );

                            return;
                        }

                        if (!selectedBranchId.isEmpty()
                                && !selectedBranchId.equals(
                                normalizeId(
                                        barber.getBranchId()
                                )
                        )) {

                            selectedBranchId = "";

                            restoreDropdownLabels();

                            loadBarbersInternal(version);

                            return;
                        }

                        prepareAssignment(barber);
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

    private void prepareAssignment(
            @NonNull BarberResponse barber
    ) {
        Set<String> currentIds =
                checkedIdSet(barber.getServiceIds());

        if (currentIds == null) {

            showLoadError(
                    "Danh sách phân công từ Backend "
                            + "không hợp lệ."
            );

            return;
        }

        selectedBarber = barber;

        barbers.put(
                selectedBarberId,
                barber
        );

        Set<String> savedIds =
                new LinkedHashSet<>(currentIds);

        Set<String> selectedIds =
                new LinkedHashSet<>(currentIds);

        concurrentConflict = false;

        boolean restoredResultConfirmed = false;

        if (restoredDraftIds != null
                && restoredSavedIds != null) {

            Set<String> previousSaved =
                    checkedIdSet(restoredSavedIds);

            Set<String> previousDraft =
                    checkedIdSet(restoredDraftIds);

            if (previousSaved == null
                    || previousDraft == null) {

                showLoadError(
                        "Không thể khôi phục "
                                + "lựa chọn đang chỉnh sửa."
                );

                return;
            }

            if (saveResultUnconfirmed
                    && currentIds.equals(previousDraft)) {

                saveResultUnconfirmed = false;

                restoredResultConfirmed = true;

            } else if (currentIds.equals(previousSaved)) {

                selectedIds.clear();
                selectedIds.addAll(previousDraft);

            } else if (!previousSaved.equals(previousDraft)
                    || saveResultUnconfirmed) {

                savedIds.clear();
                savedIds.addAll(previousSaved);

                selectedIds.clear();
                selectedIds.addAll(previousDraft);

                concurrentConflict = true;

            } else {

                saveResultUnconfirmed = false;
            }
        }

        restoredSavedIds = null;
        restoredDraftIds = null;

        serviceAdapter.setAssignmentState(
                savedIds,
                selectedIds
        );

        assignmentReady = true;

        setLoading(false, false);

        updateBarberInfo();

        applyServiceFilters();

        updateSummary();

        if (concurrentConflict) {

            showInlineError(
                    "Phân công đã thay đổi trên hệ thống. "
                            + "Lựa chọn cũ được giữ lại để đối chiếu. "
                            + "Vui lòng tải lại phân công "
                            + "trước khi chỉnh sửa tiếp."
            );

        } else if (saveResultUnconfirmed) {

            showInlineError(
                    "Yêu cầu lưu trước đó chưa được xác nhận. "
                            + "Hệ thống sẽ kiểm tra lại dữ liệu "
                            + "trước khi cho phép lưu."
            );

        } else if (restoredResultConfirmed) {

            hideInlineError();

            reportResult();

            Toast.makeText(
                    this,
                    "Phân công hiện tại đã khớp "
                            + "với lựa chọn trước đó.",
                    Toast.LENGTH_SHORT
            ).show();
        }

        updateControls();
    }

    private void updateBarberInfo() {

        boolean available =
                selectedBarber != null;

        visible(
                R.id.cardAdminAssignmentBarberInfo,
                available
        );

        visible(
                R.id.layoutAdminAssignmentBarberInfo,
                available
        );

        if (!available) {
            return;
        }

        text(R.id.txtAdminAssignmentBarberName)
                .setText(
                        displayText(
                                selectedBarber.getName(),
                                "Chưa có tên Barber"
                        )
                );

        text(R.id.txtAdminAssignmentBarberBranch)
                .setText(
                        "Chi nhánh: "
                                + getBranchName(
                                selectedBarber.getBranchId()
                        )
                );

        TextView statusText =
                text(R.id.txtAdminAssignmentBarberStatus);

        statusText.setText(
                selectedBarber.isActive()
                        ? "Đang hoạt động"
                        : "Ngừng hoạt động"
        );

        statusText.setTextColor(
                color(
                        selectedBarber.isActive()
                                ? R.color.status_completed
                                : R.color.status_cancelled
                )
        );
    }

    @NonNull
    private String getBranchName(
            @Nullable String branchId
    ) {
        String id = normalizeId(branchId);

        BranchResponse branch =
                branches.get(id);

        if (branch == null) {

            return id.isEmpty()
                    ? "Chưa xác định"
                    : "Chi nhánh " + shortId(id);
        }

        return displayText(
                branch.getName(),
                id
        );
    }

    private void applyServiceFilters() {

        if (!assignmentReady
                || serviceAdapter == null) {
            return;
        }

        String keyword = safeText(
                searchInput.getText() == null
                        ? null
                        : searchInput.getText().toString()
        ).toLowerCase(Locale.ROOT);

        int statusFilter =
                statusGroup.getCheckedChipId();

        int selectionFilter =
                selectionGroup.getCheckedChipId();

        List<ServiceResponse> filtered =
                new ArrayList<>();

        for (ServiceResponse service : services.values()) {

            String name = safeText(
                    service.getName()
            ).toLowerCase(Locale.ROOT);

            String description = safeText(
                    service.getDescription()
            ).toLowerCase(Locale.ROOT);

            boolean matchesSearch =
                    keyword.isEmpty()
                            || name.contains(keyword)
                            || description.contains(keyword);

            if (!matchesSearch) {
                continue;
            }

            if (statusFilter == R.id.chipAdminAssignmentActive
                    && !service.isActive()) {
                continue;
            }

            if (statusFilter == R.id.chipAdminAssignmentInactive
                    && service.isActive()) {
                continue;
            }

            boolean selected =
                    serviceAdapter.isServiceSelected(
                            service.getId()
                    );

            if (selectionFilter
                    == R.id.chipAdminAssignmentSelected
                    && !selected) {
                continue;
            }

            if (selectionFilter
                    == R.id.chipAdminAssignmentUnselected
                    && selected) {
                continue;
            }

            filtered.add(service);
        }

        filtered.sort(
                (first, second) -> {

                    boolean firstSelected =
                            serviceAdapter.isServiceSelected(
                                    first.getId()
                            );

                    boolean secondSelected =
                            serviceAdapter.isServiceSelected(
                                    second.getId()
                            );

                    if (firstSelected != secondSelected) {

                        return firstSelected ? -1 : 1;
                    }

                    return safeText(first.getName())
                            .compareToIgnoreCase(
                                    safeText(second.getName())
                            );
                }
        );

        serviceAdapter.updateServices(filtered);

        text(R.id.txtAdminAssignmentResultCount)
                .setText(
                        filtered.size()
                                + "/"
                                + services.size()
                                + " dịch vụ"
                );

        if (filtered.isEmpty()) {

            text(R.id.txtAdminAssignmentEmptyTitle)
                    .setText(
                            services.isEmpty()
                                    ? "Chưa có dịch vụ"
                                    : "Không tìm thấy dịch vụ"
                    );

            text(R.id.txtAdminAssignmentEmptyMessage)
                    .setText(
                            services.isEmpty()
                                    ? "Vui lòng tạo dịch vụ "
                                      + "trong chức năng quản lý dịch vụ."
                                    : "Không có dịch vụ phù hợp "
                                      + "với điều kiện tìm kiếm hoặc bộ lọc."
                    );

            showContentState(ContentState.EMPTY);

        } else {

            showContentState(ContentState.LIST);
        }

        updateControls();
    }

    private void onSelectionChanged(
            @NonNull List<String> selectedIds
    ) {
        if (!assignmentReady
                || loading
                || saving
                || concurrentConflict
                || !ensureAdminSession()) {
            return;
        }

        if (!saveResultUnconfirmed) {

            hideInlineError();
        }

        applyServiceFilters();

        updateSummary();

        updateControls();
    }

    private void updateSummary() {

        if (serviceAdapter == null) {
            return;
        }

        int selected =
                serviceAdapter.getSelectedCount();

        int added =
                serviceAdapter.getAddedCount();

        int removed =
                serviceAdapter.getRemovedCount();

        text(R.id.txtAdminAssignmentSelectedCount)
                .setText(
                        "Đã chọn: "
                                + selected
                                + "/"
                                + MAX_SERVICES
                );

        text(R.id.txtAdminAssignmentSummaryCount)
                .setText(
                        selected + "/" + MAX_SERVICES
                );

        text(R.id.txtAdminAssignmentAddedCount)
                .setText("+" + added);

        text(R.id.txtAdminAssignmentRemovedCount)
                .setText("−" + removed);

        visible(
                R.id.layoutAdminAssignmentSummary,
                assignmentReady
        );

        visible(
                R.id.btnAdminAssignmentReset,
                assignmentReady
        );

        updateWarning();
    }

    private void updateWarning() {

        if (!assignmentReady) {

            visible(
                    R.id.cardAdminAssignmentWarning,
                    false
            );

            return;
        }

        List<String> selectedIds =
                serviceAdapter.getSelectedServiceIds();

        int inactiveCount = 0;

        int missingCount = 0;

        Set<String> allReferencedIds =
                new LinkedHashSet<>(
                        serviceAdapter.getSavedServiceIds()
                );

        allReferencedIds.addAll(selectedIds);

        for (String id : allReferencedIds) {

            if (!services.containsKey(id)) {

                missingCount++;
            }
        }

        for (String id : selectedIds) {

            ServiceResponse service =
                    services.get(id);

            if (service != null
                    && !service.isActive()) {

                inactiveCount++;
            }
        }

        StringBuilder warning =
                new StringBuilder();

        if (concurrentConflict) {

            warning.append(
                    "Phân công đã thay đổi. "
                            + "Cần tải lại dữ liệu trước khi lưu."
            );
        }

        if (missingCount > 0) {

            appendWarning(
                    warning,
                    "Có " + missingCount
                            + " dịch vụ không tìm thấy "
                            + "trong danh mục hiện tại. "
                            + "Cần tải lại và kiểm tra dữ liệu."
            );
        }

        if (inactiveCount > 0) {

            appendWarning(
                    warning,
                    "Còn " + inactiveCount
                            + " dịch vụ ngừng hoạt động "
                            + "trong danh sách đã chọn."
            );
        }

        if (selectedIds.size() > MAX_SERVICES) {

            appendWarning(
                    warning,
                    "Số lượng dịch vụ vượt quá "
                            + MAX_SERVICES + "."
            );
        }

        if (saveResultUnconfirmed) {

            appendWarning(
                    warning,
                    "Kết quả lưu trước đó "
                            + "chưa được xác nhận."
            );
        }

        text(R.id.txtAdminAssignmentWarning)
                .setText(warning.toString());

        visible(
                R.id.cardAdminAssignmentWarning,
                warning.length() > 0
        );
    }

    private void appendWarning(
            @NonNull StringBuilder builder,
            @NonNull String message
    ) {
        if (builder.length() > 0) {

            builder.append("\n\n");
        }

        builder.append(message);
    }

    private boolean hasMissingServices() {

        Set<String> ids =
                new LinkedHashSet<>(
                        serviceAdapter.getSavedServiceIds()
                );

        ids.addAll(
                serviceAdapter.getSelectedServiceIds()
        );

        for (String id : ids) {

            if (!services.containsKey(id)) {

                return true;
            }
        }

        return false;
    }

    @Nullable
    private String validateSelectedServices(
            @NonNull Collection<String> ids
    ) {
        if (ids.size() > MAX_SERVICES) {

            return "Mỗi Barber chỉ được phân công "
                    + "tối đa " + MAX_SERVICES
                    + " dịch vụ.";
        }

        if (checkedIdSet(ids) == null) {

            return "Danh sách UUID dịch vụ "
                    + "không hợp lệ hoặc bị trùng.";
        }

        for (String id : ids) {

            ServiceResponse service =
                    services.get(id);

            if (service == null) {

                return "Không tìm thấy dịch vụ "
                        + "trong danh mục hiện tại.";
            }

            if (!service.isActive()) {

                return "Dịch vụ \""
                        + displayText(
                        service.getName(),
                        id
                )
                        + "\" đã ngừng hoạt động. "
                        + "Vui lòng bỏ chọn trước khi lưu.";
            }
        }

        return null;
    }

    private boolean canSaveAssignment() {

        return assignmentReady
                && selectedBarber != null
                && !loading
                && !saving
                && !concurrentConflict
                && (
                serviceAdapter.hasSelectionChanges()
                        || saveResultUnconfirmed
        )
                && !hasMissingServices()
                && validateSelectedServices(
                serviceAdapter.getSelectedServiceIds()
        ) == null;
    }

    private void updateControls() {

        if (serviceAdapter == null) {
            return;
        }

        boolean idle =
                !loading && !saving;

        boolean canInteract =
                idle
                        && assignmentReady
                        && !concurrentConflict;

        branchDropdown.setEnabled(
                idle
                        && dataReady
                        && !branchOptions.isEmpty()
        );

        barberDropdown.setEnabled(
                idle
                        && dataReady
                        && !barberOptions.isEmpty()
        );

        searchInput.setEnabled(
                idle && assignmentReady
        );

        setChipGroupEnabled(
                statusGroup,
                idle && assignmentReady
        );

        setChipGroupEnabled(
                selectionGroup,
                idle && assignmentReady
        );

        serviceAdapter.setInteractionEnabled(
                canInteract
        );

        btnSave.setEnabled(
                canSaveAssignment()
        );

        btnCancel.setEnabled(!saving);

        boolean requiresReload =
                concurrentConflict
                        || saveResultUnconfirmed
                        || hasMissingServices();

        btnReset.setText(
                requiresReload
                        ? "Tải lại phân công"
                        : "Khôi phục lựa chọn ban đầu"
        );

        btnReset.setEnabled(
                idle
                        && assignmentReady
                        && (
                        requiresReload
                                || serviceAdapter.hasSelectionChanges()
                )
        );

        btnSave.setText(
                saving
                        ? "Đang lưu..."
                        : "Lưu phân công"
        );

        view(R.id.btnAdminAssignmentRetry)
                .setEnabled(idle);

        visible(
                R.id.progressAdminAssignmentHeader,
                loading
        );

        visible(
                R.id.progressAdminAssignmentBarbers,
                loadingBarbers
        );

        visible(
                R.id.progressAdminAssignmentSaving,
                saving
        );
    }

    private void setChipGroupEnabled(
            @NonNull ChipGroup group,
            boolean enabled
    ) {
        group.setEnabled(enabled);

        for (int i = 0; i < group.getChildCount(); i++) {

            group.getChildAt(i).setEnabled(enabled);
        }
    }

    private void confirmReset() {

        if (!assignmentReady
                || loading
                || saving
                || !ensureAdminSession()) {
            return;
        }

        boolean reloadRequired =
                concurrentConflict
                        || saveResultUnconfirmed
                        || hasMissingServices();

        if (reloadRequired) {

            new MaterialAlertDialogBuilder(this)
                    .setTitle("Tải lại phân công?")
                    .setMessage(
                            "Hệ thống sẽ lấy danh sách "
                                    + "phân công mới nhất từ Backend. "
                                    + "Các lựa chọn chưa lưu "
                                    + "sẽ bị loại bỏ."
                    )
                    .setNegativeButton("Hủy", null)
                    .setPositiveButton(
                            "Tải lại",
                            (dialog, which) -> {

                                clearAssignmentContext();

                                loadAllData();
                            }
                    )
                    .show();

            return;
        }

        if (!serviceAdapter.hasSelectionChanges()) {
            return;
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle("Khôi phục lựa chọn?")
                .setMessage(
                        "Danh sách lựa chọn sẽ trở về "
                                + "phân công ban đầu từ Backend."
                )
                .setNegativeButton("Hủy", null)
                .setPositiveButton(
                        "Khôi phục",
                        (dialog, which) -> {

                            if (!loading && !saving) {

                                serviceAdapter.resetSelection();
                            }
                        }
                )
                .show();
    }

    private void confirmSave() {

        if (!ensureAdminSession()
                || !canSaveAssignment()) {
            return;
        }

        List<String> targetIds =
                serviceAdapter.getSelectedServiceIds();

        List<String> previousIds =
                serviceAdapter.getSavedServiceIds();

        int added =
                serviceAdapter.getAddedCount();

        int removed =
                serviceAdapter.getRemovedCount();

        String barberId =
                selectedBarberId;

        String barberName = displayText(
                selectedBarber.getName(),
                barberId
        );

        StringBuilder message =
                new StringBuilder();

        message.append("Barber: ")
                .append(barberName)
                .append("\n\nTổng số dịch vụ sau khi lưu: ")
                .append(targetIds.size())
                .append("\nThêm mới: ")
                .append(added)
                .append("\nGỡ bỏ: ")
                .append(removed);

        if (targetIds.isEmpty()) {

            message.append(
                    "\n\nBạn đang yêu cầu gỡ toàn bộ "
                            + "dịch vụ của Barber này."
            );
        }

        if (saveResultUnconfirmed) {

            message.append(
                    "\n\nKết quả lưu trước đó chưa được xác nhận. "
                            + "Hệ thống sẽ kiểm tra lại phân công "
                            + "trước khi gửi yêu cầu mới."
            );
        }

        message.append(
                "\n\nBackend sẽ kiểm tra "
                        + "các lịch hẹn chưa hoàn thành "
                        + "liên quan trước khi cập nhật."
        );

        int version = requestVersion;

        new MaterialAlertDialogBuilder(this)
                .setTitle("Xác nhận lưu phân công")
                .setMessage(message.toString())
                .setNegativeButton("Hủy", null)
                .setPositiveButton(
                        "Xác nhận lưu",
                        (dialog, which) -> {

                            if (!canHandleResult(version)
                                    || !canSaveAssignment()
                                    || !barberId.equals(
                                    selectedBarberId
                            )
                                    || !sameIds(
                                    targetIds,
                                    serviceAdapter
                                            .getSelectedServiceIds()
                            )
                                    || !sameIds(
                                    previousIds,
                                    serviceAdapter
                                            .getSavedServiceIds()
                            )) {
                                return;
                            }

                            verifyBeforeSave(
                                    barberId,
                                    previousIds,
                                    targetIds
                            );
                        }
                )
                .show();
    }

    private void verifyBeforeSave(
            @NonNull String barberId,
            @NonNull List<String> previousIds,
            @NonNull List<String> targetIds
    ) {
        if (!canSaveAssignment()
                || !ensureAdminSession()) {
            return;
        }

        int version = ++requestVersion;

        saving = true;

        hideInlineError();

        updateControls();

        AdminServiceRemoteRepository.getAllServices(
                this,
                new AdminServiceRemoteRepository
                        .ResultCallback<List<ServiceResponse>>() {

                    @Override
                    public void onSuccess(
                            @NonNull List<ServiceResponse> result
                    ) {
                        if (!canHandleResult(version)) {
                            return;
                        }

                        if (!replaceServiceCatalog(result)) {

                            handleSaveFailure(
                                    "Danh mục dịch vụ "
                                            + "không hợp lệ."
                            );

                            return;
                        }

                        verifyCurrentAssignment(
                                version,
                                barberId,
                                previousIds,
                                targetIds
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (canHandleResult(version)) {

                            handleSaveFailure(
                                    "Không thể kiểm tra "
                                            + "danh mục dịch vụ: "
                                            + message
                            );
                        }
                    }
                }
        );
    }

    private void verifyCurrentAssignment(
            int version,
            @NonNull String barberId,
            @NonNull List<String> previousIds,
            @NonNull List<String> targetIds
    ) {
        AdminBarberRemoteRepository.getBarberById(
                this,
                barberId,
                new AdminBarberRemoteRepository
                        .ResultCallback<BarberResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull BarberResponse latestBarber
                    ) {
                        if (!canHandleResult(version)) {
                            return;
                        }

                        if (!barberId.equals(
                                normalizeId(latestBarber.getId())
                        )) {

                            handleSaveFailure(
                                    "Thông tin Barber trả về "
                                            + "không chính xác."
                            );

                            return;
                        }

                        if (selectedBarber == null
                                || !normalizeId(
                                latestBarber.getBranchId()
                        ).equals(
                                normalizeId(
                                        selectedBarber.getBranchId()
                                )
                        )) {

                            concurrentConflict = true;

                            handleSaveFailure(
                                    "Chi nhánh của Barber đã thay đổi. "
                                            + "Vui lòng tải lại dữ liệu."
                            );

                            return;
                        }

                        Set<String> latestIds =
                                checkedIdSet(
                                        latestBarber.getServiceIds()
                                );

                        if (latestIds == null) {

                            handleSaveFailure(
                                    "Danh sách phân công hiện tại "
                                            + "không hợp lệ."
                            );

                            return;
                        }

                        if (latestIds.equals(
                                checkedIdSet(targetIds)
                        )) {

                            handleSaveSuccess(
                                    latestBarber,
                                    false
                            );

                            return;
                        }

                        if (!latestIds.equals(
                                checkedIdSet(previousIds)
                        )) {

                            concurrentConflict = true;

                            handleSaveFailure(
                                    "Phân công đã được thay đổi "
                                            + "từ nơi khác. "
                                            + "Hệ thống không ghi đè "
                                            + "dữ liệu mới. "
                                            + "Vui lòng tải lại phân công."
                            );

                            return;
                        }

                        selectedBarber =
                                latestBarber;

                        updateBarberInfo();

                        if (hasMissingServices()) {

                            handleSaveFailure(
                                    "Có dịch vụ không còn xuất hiện "
                                            + "trong danh mục. "
                                            + "Vui lòng kiểm tra lại."
                            );

                            return;
                        }

                        String validationError =
                                validateSelectedServices(
                                        targetIds
                                );

                        if (validationError != null) {

                            handleSaveFailure(
                                    validationError
                            );

                            return;
                        }

                        if (!ensureAdminSession()) {
                            return;
                        }

                        submitAssignment(
                                version,
                                barberId,
                                targetIds
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (canHandleResult(version)) {

                            handleSaveFailure(
                                    "Không thể kiểm tra "
                                            + "phân công hiện tại: "
                                            + message
                            );
                        }
                    }
                }
        );
    }

    private void submitAssignment(
            int version,
            @NonNull String barberId,
            @NonNull List<String> targetIds
    ) {
        if (!canHandleResult(version)
                || !saving) {
            return;
        }

        saveResultUnconfirmed = true;

        AdminBarberRemoteRepository.replaceBarberServices(
                this,
                barberId,
                new ArrayList<>(targetIds),
                new AdminBarberRemoteRepository
                        .ResultCallback<BarberResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull BarberResponse barber
                    ) {
                        if (!canHandleResult(version)) {
                            return;
                        }

                        if (!barberId.equals(
                                normalizeId(barber.getId())
                        )
                                || !sameIds(
                                targetIds,
                                barber.getServiceIds()
                        )) {

                            handleSaveFailure(
                                    "Backend trả về phân công "
                                            + "không khớp yêu cầu. "
                                            + "Vui lòng kiểm tra lại "
                                            + "dữ liệu trước khi lưu tiếp."
                            );

                            return;
                        }

                        handleSaveSuccess(
                                barber,
                                true
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (canHandleResult(version)) {

                            handleSaveFailure(message);
                        }
                    }
                }
        );
    }

    private void handleSaveSuccess(
            @NonNull BarberResponse barber,
            boolean submitted
    ) {
        Set<String> ids =
                checkedIdSet(barber.getServiceIds());

        if (ids == null) {

            handleSaveFailure(
                    "Không thể xác nhận "
                            + "danh sách phân công mới."
            );

            return;
        }

        selectedBarber = barber;

        barbers.put(
                selectedBarberId,
                barber
        );

        serviceAdapter.setAssignmentState(
                ids,
                ids
        );

        saving = false;
        concurrentConflict = false;
        saveResultUnconfirmed = false;

        restoredSavedIds = null;
        restoredDraftIds = null;

        hideInlineError();

        updateBarberInfo();

        applyServiceFilters();

        updateSummary();

        updateControls();

        reportResult();

        Toast.makeText(
                this,
                submitted
                        ? "Đã lưu phân công dịch vụ thành công."
                        : "Phân công hiện tại đã khớp "
                          + "với lựa chọn của bạn.",
                Toast.LENGTH_SHORT
        ).show();
    }

    private void reportResult() {

        Intent resultIntent =
                new Intent();

        resultIntent.putExtra(
                EXTRA_BARBER_ID,
                selectedBarberId
        );

        setResult(
                RESULT_OK,
                resultIntent
        );
    }

    private void handleSaveFailure(
            @Nullable String message
    ) {
        saving = false;

        String error = displayText(
                message,
                "Không thể lưu phân công dịch vụ."
        );

        if (saveResultUnconfirmed) {

            error += "\n\nVui lòng kiểm tra "
                    + "kết quả trên hệ thống. "
                    + "Lần lưu tiếp theo sẽ kiểm tra lại "
                    + "phân công trước khi gửi yêu cầu PUT.";
        }

        applyServiceFilters();

        updateSummary();

        updateControls();

        showInlineError(error);

        new MaterialAlertDialogBuilder(this)
                .setTitle("Không thể lưu phân công")
                .setMessage(error)
                .setPositiveButton("Đã hiểu", null)
                .show();
    }

    private void setLoading(
            boolean loading,
            boolean loadingBarbers
    ) {
        this.loading = loading;

        this.loadingBarbers =
                loadingBarbers;

        updateControls();
    }

    private void showContentState(
            @NonNull ContentState state
    ) {
        visible(
                R.id.layoutAdminAssignmentLoading,
                state == ContentState.LOADING
        );

        visible(
                R.id.layoutAdminAssignmentNoBarber,
                state == ContentState.NO_BARBER
        );

        visible(
                R.id.recyclerAdminAssignmentServices,
                state == ContentState.LIST
        );

        visible(
                R.id.layoutAdminAssignmentEmpty,
                state == ContentState.EMPTY
        );

        visible(
                R.id.layoutAdminAssignmentError,
                state == ContentState.ERROR
        );
    }

    private void showNoBarberState() {

        assignmentReady = false;

        selectedBarber = null;

        serviceAdapter.clearAssignmentState();

        serviceAdapter.clearServices();

        text(R.id.txtAdminAssignmentResultCount)
                .setText("Chưa chọn Barber");

        text(R.id.txtAdminAssignmentNoBarberMessage)
                .setText(
                        barbers.isEmpty()
                                ? "Không có Barber phù hợp "
                                  + "với chi nhánh hiện tại."
                                : "Chọn Barber để xem "
                                  + "và cập nhật danh sách "
                                  + "dịch vụ được phân công."
                );

        showContentState(
                ContentState.NO_BARBER
        );

        updateBarberInfo();

        updateSummary();

        updateControls();
    }

    private void showLoadError(
            @Nullable String message
    ) {
        loading = false;
        loadingBarbers = false;
        assignmentReady = false;

        selectedBarber = null;

        serviceAdapter.setInteractionEnabled(false);

        text(R.id.txtAdminAssignmentResultCount)
                .setText("Không thể tải dữ liệu");

        text(R.id.txtAdminAssignmentErrorMessage)
                .setText(
                        displayText(
                                message,
                                "Không thể tải dữ liệu phân công. "
                                        + "Vui lòng thử lại."
                        )
                );

        showContentState(ContentState.ERROR);

        updateBarberInfo();

        updateSummary();

        updateControls();
    }

    private void showInlineError(
            @NonNull String message
    ) {
        text(R.id.txtAdminAssignmentError)
                .setText(message);

        visible(
                R.id.txtAdminAssignmentError,
                true
        );
    }

    private void hideInlineError() {

        text(R.id.txtAdminAssignmentError)
                .setText("");

        visible(
                R.id.txtAdminAssignmentError,
                false
        );
    }

    private boolean hasUnsavedChanges() {

        if (assignmentReady) {

            return serviceAdapter.hasSelectionChanges()
                    || concurrentConflict
                    || saveResultUnconfirmed;
        }

        if (restoredDraftIds != null
                && restoredSavedIds != null) {

            return !sameIds(
                    restoredDraftIds,
                    restoredSavedIds
            ) || saveResultUnconfirmed;
        }

        return saveResultUnconfirmed;
    }

    private void confirmDiscardChanges(
            @NonNull String title,
            @NonNull Runnable action
    ) {
        if (!hasUnsavedChanges()) {

            action.run();

            return;
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setMessage(
                        "Bạn có thay đổi phân công "
                                + "chưa lưu hoặc chưa được xác nhận. "
                                + "Bạn có muốn bỏ các lựa chọn "
                                + "hiện tại không?"
                )
                .setNegativeButton(
                        "Tiếp tục chỉnh sửa",
                        null
                )
                .setPositiveButton(
                        "Bỏ thay đổi",
                        (dialog, which) -> {

                            if (!saving
                                    && !isFinishing()
                                    && ensureAdminSession()) {

                                action.run();
                            }
                        }
                )
                .show();
    }

    private void attemptToLeave() {

        if (saving) {

            Toast.makeText(
                    this,
                    "Đang xử lý yêu cầu phân công.",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        confirmDiscardChanges(
                "Rời khỏi màn hình?",
                this::finish
        );
    }

    private void restoreState(
            @Nullable Bundle savedInstanceState
    ) {
        Intent intent = getIntent();

        selectedBarberId =
                intent == null
                        ? ""
                        : normalizeId(
                        intent.getStringExtra(
                                EXTRA_BARBER_ID
                        )
                );

        statusGroup.check(
                R.id.chipAdminAssignmentAll
        );

        selectionGroup.check(
                R.id.chipAdminAssignmentSelectionAll
        );

        if (savedInstanceState == null
                || !Objects.equals(
                screenSession.getGeneration(),
                savedInstanceState.getString(
                        STATE_SESSION
                )
        )) {
            return;
        }

        selectedBranchId = normalizeId(
                savedInstanceState.getString(
                        STATE_BRANCH_ID
                )
        );

        selectedBarberId = normalizeId(
                savedInstanceState.getString(
                        STATE_BARBER_ID
                )
        );

        restoredSavedIds =
                savedInstanceState.getStringArrayList(
                        STATE_SAVED_IDS
                );

        restoredDraftIds =
                savedInstanceState.getStringArrayList(
                        STATE_DRAFT_IDS
                );

        saveResultUnconfirmed =
                savedInstanceState.getBoolean(
                        STATE_UNCONFIRMED,
                        false
                );

        searchInput.setText(
                savedInstanceState.getString(
                        STATE_SEARCH,
                        ""
                )
        );

        int statusId =
                savedInstanceState.getInt(
                        STATE_STATUS,
                        R.id.chipAdminAssignmentAll
                );

        if (statusId
                != R.id.chipAdminAssignmentActive
                && statusId
                != R.id.chipAdminAssignmentInactive) {

            statusId =
                    R.id.chipAdminAssignmentAll;
        }

        statusGroup.check(statusId);

        int selectionId =
                savedInstanceState.getInt(
                        STATE_SELECTION,
                        R.id.chipAdminAssignmentSelectionAll
                );

        if (selectionId
                != R.id.chipAdminAssignmentSelected
                && selectionId
                != R.id.chipAdminAssignmentUnselected) {

            selectionId =
                    R.id.chipAdminAssignmentSelectionAll;
        }

        selectionGroup.check(selectionId);
    }

    @Nullable
    private Set<String> checkedIdSet(
            @Nullable Collection<String> values
    ) {
        if (values == null) {
            return null;
        }

        Set<String> ids =
                new LinkedHashSet<>();

        for (String value : values) {

            String id = normalizeId(value);

            if (id.isEmpty()
                    || !ids.add(id)) {

                return null;
            }
        }

        return ids;
    }

    private boolean sameIds(
            @NonNull Collection<String> first,
            @NonNull Collection<String> second
    ) {
        Set<String> firstIds =
                checkedIdSet(first);

        Set<String> secondIds =
                checkedIdSet(second);

        return firstIds != null
                && secondIds != null
                && firstIds.equals(secondIds);
    }

    private boolean canHandleResult(
            int version
    ) {
        return !isFinishing()
                && !isDestroyed()
                && !redirectingToLogin
                && version == requestVersion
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
        )
                && !safeText(
                sessionManager.getUserId()
        ).isEmpty();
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

        if (serviceAdapter != null) {

            serviceAdapter.setInteractionEnabled(false);

            serviceAdapter.clearAssignmentState();

            serviceAdapter.clearServices();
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

    @NonNull
    private String normalizeId(
            @Nullable String value
    ) {
        String normalized =
                safeText(value);

        return UUID_PATTERN.matcher(normalized).matches()
                ? normalized.toLowerCase(Locale.ROOT)
                : "";
    }

    @NonNull
    private String shortId(
            @NonNull String id
    ) {
        return id.length() > 8
                ? id.substring(0, 8)
                : id;
    }

    @NonNull
    private String safeText(
            @Nullable String value
    ) {
        return value == null
                ? ""
                : value.trim();
    }

    @NonNull
    private String displayText(
            @Nullable String value,
            @NonNull String fallback
    ) {
        String normalized = safeText(value);

        return normalized.isEmpty()
                ? fallback
                : normalized;
    }

    private View view(int resourceId) {

        return findViewById(resourceId);
    }

    private TextView text(int resourceId) {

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

    private int color(int resourceId) {

        return ContextCompat.getColor(
                this,
                resourceId
        );
    }

    @Override
    protected void onSaveInstanceState(
            @NonNull Bundle outState
    ) {
        super.onSaveInstanceState(outState);

        if (serviceAdapter == null
                || !hasValidAdminSession()) {
            return;
        }

        outState.putString(
                STATE_SESSION,
                screenSession.getGeneration()
        );

        outState.putString(
                STATE_BRANCH_ID,
                selectedBranchId
        );

        outState.putString(
                STATE_BARBER_ID,
                selectedBarberId
        );

        if (assignmentReady) {

            outState.putStringArrayList(
                    STATE_SAVED_IDS,
                    new ArrayList<>(
                            serviceAdapter.getSavedServiceIds()
                    )
            );

            outState.putStringArrayList(
                    STATE_DRAFT_IDS,
                    new ArrayList<>(
                            serviceAdapter.getSelectedServiceIds()
                    )
            );

        } else {

            outState.putStringArrayList(
                    STATE_SAVED_IDS,
                    restoredSavedIds
            );

            outState.putStringArrayList(
                    STATE_DRAFT_IDS,
                    restoredDraftIds
            );
        }

        outState.putString(
                STATE_SEARCH,
                safeText(
                        searchInput.getText() == null
                                ? null
                                : searchInput.getText().toString()
                )
        );

        outState.putInt(
                STATE_STATUS,
                statusGroup.getCheckedChipId()
        );

        outState.putInt(
                STATE_SELECTION,
                selectionGroup.getCheckedChipId()
        );

        outState.putBoolean(
                STATE_UNCONFIRMED,
                saveResultUnconfirmed
        );
    }

    @Override
    protected void onDestroy() {

        ++requestVersion;

        if (recyclerServices != null) {

            recyclerServices.setAdapter(null);
        }

        super.onDestroy();
    }
}
