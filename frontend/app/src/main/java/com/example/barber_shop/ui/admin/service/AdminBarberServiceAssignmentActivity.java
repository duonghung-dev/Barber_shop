
package com.example.barber_shop.ui.admin.service;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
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
import com.example.barber_shop.data.model.Branch;
import com.example.barber_shop.data.model.SalonService;
import com.example.barber_shop.data.repository.BarberRepository;
import com.example.barber_shop.data.repository.BarberServiceAssignmentRepository;
import com.example.barber_shop.data.repository.BranchRepository;
import com.example.barber_shop.data.repository.ServiceRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AdminBarberServiceAssignmentActivity extends AppCompatActivity {

    public static final String EXTRA_BARBER_ID = "extra_admin_barber_id";

    private static final String TAG = "AdminBarberServiceAssignment";
    private static final String STATE_BRANCH_ID = "state_assignment_branch_id";
    private static final String STATE_BARBER_ID = "state_assignment_barber_id";
    private static final String STATE_DRAFT_IDS = "state_assignment_draft_ids";
    private static final Locale VIETNAM_LOCALE = new Locale("vi", "VN");

    private MaterialToolbar toolbarAdminAssignment;
    private MaterialAutoCompleteTextView actAdminAssignmentBranch;
    private MaterialAutoCompleteTextView actAdminAssignmentBarber;
    private TextInputEditText edtAdminAssignmentSearch;
    private ChipGroup chipGroupAdminAssignmentServiceStatus;
    private RecyclerView recyclerAdminAssignmentServices;
    private TextView txtAdminAssignmentBarberName;
    private TextView txtAdminAssignmentBarberBranch;
    private TextView txtAdminAssignmentBarberStatus;
    private TextView txtAdminAssignmentSelectedCount;
    private TextView txtAdminAssignmentResultCount;
    private TextView txtAdminAssignmentNoBarberMessage;
    private TextView txtAdminAssignmentEmptyTitle;
    private TextView txtAdminAssignmentEmptyMessage;
    private TextView txtAdminAssignmentErrorMessage;
    private TextView txtAdminAssignmentError;
    private ProgressBar progressAdminAssignmentHeader;
    private ProgressBar progressAdminAssignmentSaving;
    private View layoutAdminAssignmentBarberInfo;
    private View layoutAdminAssignmentNoBarber;
    private View layoutAdminAssignmentLoading;
    private View layoutAdminAssignmentEmpty;
    private View layoutAdminAssignmentError;
    private View layoutAdminAssignmentActions;
    private View btnAdminAssignmentRetry;
    private View btnAdminAssignmentCancel;
    private View btnAdminAssignmentSave;

    private SessionManager sessionManager;
    private AdminServiceAssignmentAdapter serviceAdapter;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final List<Branch> allBranches = new ArrayList<>();
    private final List<Barber> allBarbers = new ArrayList<>();
    private final List<SalonService> allServices = new ArrayList<>();
    private final List<BranchOption> branchOptions = new ArrayList<>();
    private final List<BarberOption> barberOptions = new ArrayList<>();
    private final Set<String> savedServiceIds = new HashSet<>();

    private String selectedBranchId = "";
    private String selectedBarberId = "";

    @Nullable
    private Barber selectedBarber;

    @Nullable
    private ArrayList<String> restoredDraftIds;

    private boolean isDataReady = false;
    private boolean isAssignmentReady = false;
    private boolean isSaving = false;
    private boolean isRedirectingToLogin = false;
    private int loadRequestVersion = 0;
    private int assignmentRequestVersion = 0;
    private int unavailableAssignmentCount = 0;

    private enum ContentState {
        NO_BARBER,
        LOADING,
        LIST,
        EMPTY,
        ERROR
    }

    private static final class BranchOption {
        private final String id;
        private final String label;

        private BranchOption(@NonNull String id, @NonNull String label) {
            this.id = id;
            this.label = label;
        }
    }

    private static final class BarberOption {
        private final String id;
        private final String label;

        private BarberOption(@NonNull String id, @NonNull String label) {
            this.id = id;
            this.label = label;
        }
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);
        if (!hasValidAdminSession()) {
            openLogin();
            return;
        }

        if (savedInstanceState != null) {
            selectedBranchId = savedInstanceState.getString(STATE_BRANCH_ID, "");
            selectedBarberId = savedInstanceState.getString(STATE_BARBER_ID, "");
            restoredDraftIds = savedInstanceState.getStringArrayList(STATE_DRAFT_IDS);
        } else if (getIntent() != null) {
            String incomingBarberId = getIntent().getStringExtra(EXTRA_BARBER_ID);
            if (incomingBarberId != null) {
                selectedBarberId = incomingBarberId.trim();
            }
        }

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_admin_barber_service_assignment);

        setupWindowInsets();
        initViews();
        setupRecyclerView();
        setupListeners();
        setupBackNavigation();
        loadAllData();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!isFinishing() && !isRedirectingToLogin) {
            ensureAdminSession();
        }
    }

    private void setupWindowInsets() {
        View root = findViewById(R.id.adminAssignmentRoot);
        final int left = root.getPaddingLeft();
        final int top = root.getPaddingTop();
        final int right = root.getPaddingRight();
        final int bottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(root, (view, windowInsets) -> {
            Insets bars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(
                    left + bars.left,
                    top + bars.top,
                    right + bars.right,
                    bottom + bars.bottom
            );
            return windowInsets;
        });
        ViewCompat.requestApplyInsets(root);
    }

    private void initViews() {
        toolbarAdminAssignment = findViewById(R.id.toolbarAdminAssignment);
        actAdminAssignmentBranch = findViewById(R.id.actAdminAssignmentBranch);
        actAdminAssignmentBarber = findViewById(R.id.actAdminAssignmentBarber);
        edtAdminAssignmentSearch = findViewById(R.id.edtAdminAssignmentSearch);
        chipGroupAdminAssignmentServiceStatus = findViewById(R.id.chipGroupAdminAssignmentServiceStatus);
        recyclerAdminAssignmentServices = findViewById(R.id.recyclerAdminAssignmentServices);
        txtAdminAssignmentBarberName = findViewById(R.id.txtAdminAssignmentBarberName);
        txtAdminAssignmentBarberBranch = findViewById(R.id.txtAdminAssignmentBarberBranch);
        txtAdminAssignmentBarberStatus = findViewById(R.id.txtAdminAssignmentBarberStatus);
        txtAdminAssignmentSelectedCount = findViewById(R.id.txtAdminAssignmentSelectedCount);
        txtAdminAssignmentResultCount = findViewById(R.id.txtAdminAssignmentResultCount);
        txtAdminAssignmentNoBarberMessage = findViewById(R.id.txtAdminAssignmentNoBarberMessage);
        txtAdminAssignmentEmptyTitle = findViewById(R.id.txtAdminAssignmentEmptyTitle);
        txtAdminAssignmentEmptyMessage = findViewById(R.id.txtAdminAssignmentEmptyMessage);
        txtAdminAssignmentErrorMessage = findViewById(R.id.txtAdminAssignmentErrorMessage);
        txtAdminAssignmentError = findViewById(R.id.txtAdminAssignmentError);
        progressAdminAssignmentHeader = findViewById(R.id.progressAdminAssignmentHeader);
        progressAdminAssignmentSaving = findViewById(R.id.progressAdminAssignmentSaving);
        layoutAdminAssignmentBarberInfo = findViewById(R.id.layoutAdminAssignmentBarberInfo);
        layoutAdminAssignmentNoBarber = findViewById(R.id.layoutAdminAssignmentNoBarber);
        layoutAdminAssignmentLoading = findViewById(R.id.layoutAdminAssignmentLoading);
        layoutAdminAssignmentEmpty = findViewById(R.id.layoutAdminAssignmentEmpty);
        layoutAdminAssignmentError = findViewById(R.id.layoutAdminAssignmentError);
        layoutAdminAssignmentActions = findViewById(R.id.layoutAdminAssignmentActions);
        btnAdminAssignmentRetry = findViewById(R.id.btnAdminAssignmentRetry);
        btnAdminAssignmentCancel = findViewById(R.id.btnAdminAssignmentCancel);
        btnAdminAssignmentSave = findViewById(R.id.btnAdminAssignmentSave);
    }

    private void setupRecyclerView() {
        serviceAdapter = new AdminServiceAssignmentAdapter(
                selectedIds -> {
                    updateSelectedCount();
                    updateSaveAvailability();
                }
        );
        recyclerAdminAssignmentServices.setLayoutManager(new LinearLayoutManager(this));
        recyclerAdminAssignmentServices.setHasFixedSize(false);
        recyclerAdminAssignmentServices.setAdapter(serviceAdapter);
        serviceAdapter.setInteractionEnabled(false);
    }

    private void setupListeners() {
        toolbarAdminAssignment.setNavigationOnClickListener(view -> requestExit());
        btnAdminAssignmentCancel.setOnClickListener(view -> requestExit());
        btnAdminAssignmentSave.setOnClickListener(view -> confirmSave());
        btnAdminAssignmentRetry.setOnClickListener(view -> {
            if (!isDataReady) {
                loadAllData();
            } else if (!selectedBarberId.isEmpty()) {
                loadAssignments();
            } else {
                loadAllData();
            }
        });

        actAdminAssignmentBranch.setOnItemClickListener((parent, view, position, id) -> {
            if (!isDataReady || position < 0 || position >= branchOptions.size()) {
                restoreDropdownLabels();
                return;
            }
            String nextBranchId = branchOptions.get(position).id;
            if (nextBranchId.equalsIgnoreCase(selectedBranchId)) {
                restoreDropdownLabels();
                return;
            }
            confirmDiscardChanges(
                    () -> changeBranch(nextBranchId),
                    this::restoreDropdownLabels
            );
        });

        actAdminAssignmentBarber.setOnItemClickListener((parent, view, position, id) -> {
            if (!isDataReady || position < 0 || position >= barberOptions.size()) {
                restoreDropdownLabels();
                return;
            }
            String nextBarberId = barberOptions.get(position).id;
            if (nextBarberId.equalsIgnoreCase(selectedBarberId)) {
                restoreDropdownLabels();
                return;
            }
            confirmDiscardChanges(
                    () -> changeBarber(nextBarberId),
                    this::restoreDropdownLabels
            );
        });

        edtAdminAssignmentSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (isAssignmentReady) {
                    applyServiceFilters();
                }
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        chipGroupAdminAssignmentServiceStatus.setOnCheckedStateChangeListener(
                (group, checkedIds) -> {
                    if (isAssignmentReady) {
                        applyServiceFilters();
                    }
                }
        );
    }

    private void setupBackNavigation() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                requestExit();
            }
        });
    }

    private void loadAllData() {
        if (!ensureAdminSession() || executor.isShutdown() || isSaving) {
            return;
        }

        isDataReady = false;
        isAssignmentReady = false;
        int requestVersion = ++loadRequestVersion;
        ++assignmentRequestVersion;
        updateSaveAvailability();
        showContentState(ContentState.LOADING);
        txtAdminAssignmentResultCount.setText("Đang tải dữ liệu quản trị...");
        hideInlineError();

        executor.execute(() -> {
            try {
                List<Branch> branches = BranchRepository.getManagedBranches(
                        getApplicationContext()
                );
                List<Barber> barbers = BarberRepository.getManagedBarbers(
                        getApplicationContext()
                );
                List<SalonService> services = ServiceRepository.getManagedServices(
                        getApplicationContext()
                );

                runOnUiThread(() -> {
                    if (!canHandleLoadResult(requestVersion)) {
                        return;
                    }

                    allBranches.clear();
                    allBranches.addAll(branches);
                    allBarbers.clear();
                    allBarbers.addAll(barbers);
                    allServices.clear();
                    allServices.addAll(services);
                    isDataReady = true;

                    buildBranchOptions();
                    updateSelectedBarberFromData();
                    buildBarberOptions();
                    restoreDropdownLabels();
                    updateBarberInfo();

                    if (selectedBarber == null) {
                        clearCurrentAssignments();
                        showNoBarberState();
                    } else {
                        loadAssignments();
                    }
                });
            } catch (RuntimeException exception) {
                Log.e(TAG, "Không thể tải dữ liệu quản trị.", exception);
                runOnUiThread(() -> {
                    if (!canHandleLoadResult(requestVersion)) {
                        return;
                    }
                    isDataReady = false;
                    txtAdminAssignmentErrorMessage.setText(
                            "Không thể tải chi nhánh, Barber hoặc dịch vụ. Vui lòng thử lại."
                    );
                    txtAdminAssignmentResultCount.setText("Không thể tải dữ liệu");
                    showContentState(ContentState.ERROR);
                });
            }
        });
    }

    private boolean canHandleLoadResult(int requestVersion) {
        return !isFinishing()
                && !isDestroyed()
                && !isRedirectingToLogin
                && requestVersion == loadRequestVersion
                && ensureAdminSession();
    }

    private void buildBranchOptions() {
        branchOptions.clear();
        branchOptions.add(new BranchOption("", "Tất cả chi nhánh"));

        List<Branch> sortedBranches = new ArrayList<>(allBranches);
        Collections.sort(sortedBranches, (first, second) ->
                displayName(first.getName(), first.getId()).compareToIgnoreCase(
                        displayName(second.getName(), second.getId())
                )
        );

        boolean foundBranch = selectedBranchId.isEmpty();
        for (Branch branch : sortedBranches) {
            String id = normalizeId(branch.getId());
            if (id == null) {
                continue;
            }
            String label = displayName(branch.getName(), id) + " (" + id + ")";
            branchOptions.add(new BranchOption(id, label));
            if (id.equalsIgnoreCase(selectedBranchId)) {
                selectedBranchId = id;
                foundBranch = true;
            }
        }

        if (!foundBranch) {
            selectedBranchId = "";
        }

        List<String> labels = new ArrayList<>();
        for (BranchOption option : branchOptions) {
            labels.add(option.label);
        }
        actAdminAssignmentBranch.setAdapter(new ArrayAdapter<>(
                this,
                android.R.layout.simple_list_item_1,
                labels
        ));
    }

    private void updateSelectedBarberFromData() {
        selectedBarber = null;
        for (Barber barber : allBarbers) {
            String id = normalizeId(barber.getId());
            if (id != null && id.equalsIgnoreCase(selectedBarberId)) {
                selectedBarber = barber;
                selectedBarberId = id;
                break;
            }
        }

        if (selectedBarber == null) {
            selectedBarberId = "";
            return;
        }

        if (!selectedBranchId.isEmpty()
                && !selectedBranchId.equalsIgnoreCase(selectedBarber.getBranchId())) {
            selectedBranchId = "";
        }
    }

    private void buildBarberOptions() {
        barberOptions.clear();
        barberOptions.add(new BarberOption("", "Chọn Barber"));

        List<Barber> matchingBarbers = new ArrayList<>();
        for (Barber barber : allBarbers) {
            String id = normalizeId(barber.getId());
            if (id == null) {
                continue;
            }
            if (!selectedBranchId.isEmpty()
                    && !selectedBranchId.equalsIgnoreCase(barber.getBranchId())) {
                continue;
            }
            matchingBarbers.add(barber);
        }

        Collections.sort(matchingBarbers, (first, second) ->
                displayName(first.getName(), first.getId()).compareToIgnoreCase(
                        displayName(second.getName(), second.getId())
                )
        );

        List<String> labels = new ArrayList<>();
        labels.add("Chọn Barber");
        for (Barber barber : matchingBarbers) {
            String id = barber.getId().trim();
            String label = displayName(barber.getName(), id) + " (" + id + ")";
            barberOptions.add(new BarberOption(id, label));
            labels.add(label);
        }

        actAdminAssignmentBarber.setAdapter(new ArrayAdapter<>(
                this,
                android.R.layout.simple_list_item_1,
                labels
        ));
    }

    private void restoreDropdownLabels() {
        String branchLabel = "Tất cả chi nhánh";
        for (BranchOption option : branchOptions) {
            if (option.id.equalsIgnoreCase(selectedBranchId)) {
                branchLabel = option.label;
                break;
            }
        }
        actAdminAssignmentBranch.setText(branchLabel, false);

        String barberLabel = "Chọn Barber";
        for (BarberOption option : barberOptions) {
            if (option.id.equalsIgnoreCase(selectedBarberId)) {
                barberLabel = option.label;
                break;
            }
        }
        actAdminAssignmentBarber.setText(barberLabel, false);
    }

    private void changeBranch(@NonNull String branchId) {
        if (!ensureAdminSession() || isSaving) {
            restoreDropdownLabels();
            return;
        }
        selectedBranchId = branchId;
        selectedBarberId = "";
        selectedBarber = null;
        restoredDraftIds = null;
        ++assignmentRequestVersion;
        clearCurrentAssignments();
        buildBarberOptions();
        restoreDropdownLabels();
        updateBarberInfo();
        showNoBarberState();
    }

    private void changeBarber(@NonNull String barberId) {
        if (!ensureAdminSession() || isSaving) {
            restoreDropdownLabels();
            return;
        }
        selectedBarberId = barberId;
        selectedBarber = null;
        for (Barber barber : allBarbers) {
            if (barberId.equalsIgnoreCase(barber.getId())) {
                selectedBarber = barber;
                selectedBarberId = barber.getId().trim();
                break;
            }
        }
        restoredDraftIds = null;
        ++assignmentRequestVersion;
        clearCurrentAssignments();
        restoreDropdownLabels();
        updateBarberInfo();
        if (selectedBarber == null) {
            showNoBarberState();
        } else {
            loadAssignments();
        }
    }

    private void updateBarberInfo() {
        layoutAdminAssignmentBarberInfo.setVisibility(
                selectedBarber == null ? View.GONE : View.VISIBLE
        );
        if (selectedBarber == null) {
            return;
        }

        txtAdminAssignmentBarberName.setText(
                displayName(selectedBarber.getName(), "Barber " + selectedBarberId)
        );
        String branchId = normalizeId(selectedBarber.getBranchId());
        String branchLabel = branchId == null ? "Chưa xác định chi nhánh" : branchId;
        for (Branch branch : allBranches) {
            if (branchId != null && branchId.equalsIgnoreCase(branch.getId())) {
                branchLabel = displayName(branch.getName(), branchId) + " (" + branchId + ")";
                break;
            }
        }
        txtAdminAssignmentBarberBranch.setText("Chi nhánh: " + branchLabel);
        txtAdminAssignmentBarberStatus.setText(
                selectedBarber.isActive()
                        ? "Đang hoạt động"
                        : selectedBarber.isInactive() ? "Ngừng hoạt động" : "Chưa xác định"
        );
    }

    private void loadAssignments() {
        if (!ensureAdminSession() || !isDataReady || isSaving || executor.isShutdown()) {
            return;
        }
        if (selectedBarber == null || selectedBarberId.isEmpty()) {
            clearCurrentAssignments();
            showNoBarberState();
            return;
        }

        isAssignmentReady = false;
        int currentVersion = ++assignmentRequestVersion;
        String requestedBarberId = selectedBarberId;
        serviceAdapter.setInteractionEnabled(false);
        updateSaveAvailability();
        txtAdminAssignmentResultCount.setText("Đang tải phân công...");
        showContentState(ContentState.LOADING);
        hideInlineError();

        executor.execute(() -> {
            try {
                List<String> assignedIds =
                        BarberServiceAssignmentRepository.getAssignedServiceIds(
                                getApplicationContext(),
                                requestedBarberId
                        );

                runOnUiThread(() -> {
                    if (!canHandleAssignmentResult(currentVersion, requestedBarberId)) {
                        return;
                    }
                    savedServiceIds.clear();
                    for (String id : assignedIds) {
                        String normalizedId = normalizeId(id);
                        if (normalizedId != null) {
                            savedServiceIds.add(normalizedId.toLowerCase(Locale.ROOT));
                        }
                    }

                    List<String> validAssignedIds = new ArrayList<>();
                    for (SalonService service : allServices) {
                        String id = normalizeId(service.getId());
                        if (id != null && savedServiceIds.contains(
                                id.toLowerCase(Locale.ROOT)
                        )) {
                            validAssignedIds.add(id);
                        }
                    }

                    unavailableAssignmentCount = Math.max(
                            0,
                            savedServiceIds.size() - normalizeSet(validAssignedIds).size()
                    );

                    if (restoredDraftIds != null) {
                        List<String> validDraftIds = new ArrayList<>();
                        Set<String> draftKeys = normalizeSet(restoredDraftIds);
                        for (SalonService service : allServices) {
                            String id = normalizeId(service.getId());
                            if (id != null && draftKeys.contains(id.toLowerCase(Locale.ROOT))) {
                                validDraftIds.add(id);
                            }
                        }
                        serviceAdapter.setSelectedServiceIds(validDraftIds);
                        restoredDraftIds = null;
                    } else {
                        serviceAdapter.setSelectedServiceIds(validAssignedIds);
                    }

                    isAssignmentReady = true;
                    serviceAdapter.setInteractionEnabled(true);
                    updateSelectedCount();
                    applyServiceFilters();
                    updateSaveAvailability();

                    if (unavailableAssignmentCount > 0) {
                        showInlineError(
                                "Có " + unavailableAssignmentCount
                                        + " phân công cũ không còn trong danh sách dịch vụ quản trị. "
                                        + "Nếu lưu, các mã này sẽ được loại bỏ."
                        );
                    }
                });
            } catch (RuntimeException exception) {
                Log.e(TAG, "Không thể tải phân công Barber.", exception);
                runOnUiThread(() -> {
                    if (!canHandleAssignmentResult(currentVersion, requestedBarberId)) {
                        return;
                    }
                    isAssignmentReady = false;
                    txtAdminAssignmentErrorMessage.setText(
                            "Không thể đọc danh sách dịch vụ đã phân công. Vui lòng thử lại."
                    );
                    txtAdminAssignmentResultCount.setText("Không thể tải phân công");
                    updateSaveAvailability();
                    showContentState(ContentState.ERROR);
                });
            }
        });
    }

    private boolean canHandleAssignmentResult(int requestVersion, @NonNull String barberId) {
        return !isFinishing()
                && !isDestroyed()
                && !isRedirectingToLogin
                && !isSaving
                && requestVersion == assignmentRequestVersion
                && barberId.equalsIgnoreCase(selectedBarberId)
                && ensureAdminSession();
    }

    private void applyServiceFilters() {
        if (!isAssignmentReady || selectedBarber == null) {
            return;
        }

        String query = getSearchQuery();
        int statusId = chipGroupAdminAssignmentServiceStatus.getCheckedChipId();
        List<SalonService> filtered = new ArrayList<>();

        for (SalonService service : allServices) {
            String id = normalizeId(service.getId());
            if (id == null) {
                continue;
            }

            String searchText = (
                    displayName(service.getName(), "") + " " + id
            ).toLowerCase(VIETNAM_LOCALE);

            if (!query.isEmpty() && !searchText.contains(query)) {
                continue;
            }
            if (statusId == R.id.chipAdminAssignmentActive && !service.isActive()) {
                continue;
            }
            if (statusId == R.id.chipAdminAssignmentInactive && !service.isInactive()) {
                continue;
            }
            filtered.add(service);
        }

        serviceAdapter.updateServices(filtered);
        if (filtered.isEmpty()) {
            if (allServices.isEmpty()) {
                txtAdminAssignmentEmptyTitle.setText("Chưa có dịch vụ quản trị");
                txtAdminAssignmentEmptyMessage.setText(
                        "Vui lòng tạo dịch vụ trong mục Quản lý dịch vụ trước khi phân công."
                );
            } else {
                txtAdminAssignmentEmptyTitle.setText("Không tìm thấy dịch vụ");
                txtAdminAssignmentEmptyMessage.setText(
                        "Hãy thử từ khóa khác hoặc thay đổi bộ lọc trạng thái."
                );
            }
            showContentState(ContentState.EMPTY);
        } else {
            showContentState(ContentState.LIST);
        }

        boolean filtering = !query.isEmpty()
                || statusId == R.id.chipAdminAssignmentActive
                || statusId == R.id.chipAdminAssignmentInactive;
        txtAdminAssignmentResultCount.setText(
                filtering
                        ? String.format(
                        VIETNAM_LOCALE,
                        "Hiển thị %d/%d dịch vụ",
                        filtered.size(),
                        allServices.size()
                )
                        : String.format(VIETNAM_LOCALE, "%d dịch vụ", allServices.size())
        );
    }

    @NonNull
    private String getSearchQuery() {
        Editable value = edtAdminAssignmentSearch.getText();
        return value == null ? "" : value.toString().trim().toLowerCase(VIETNAM_LOCALE);
    }

    private void updateSelectedCount() {
        txtAdminAssignmentSelectedCount.setText(
                String.format(
                        VIETNAM_LOCALE,
                        "Đã chọn: %d",
                        serviceAdapter.getSelectedCount()
                )
        );
    }

    private boolean hasUnsavedChanges() {
        return isAssignmentReady
                && !normalizeSet(serviceAdapter.getSelectedServiceIds()).equals(savedServiceIds);
    }

    @NonNull
    private Set<String> normalizeSet(@NonNull List<String> ids) {
        Set<String> result = new HashSet<>();
        for (String id : ids) {
            String value = normalizeId(id);
            if (value != null) {
                result.add(value.toLowerCase(Locale.ROOT));
            }
        }
        return result;
    }

    private void updateSaveAvailability() {
        btnAdminAssignmentSave.setEnabled(
                isDataReady
                        && isAssignmentReady
                        && selectedBarber != null
                        && !isSaving
                        && hasUnsavedChanges()
        );
    }

    private void confirmSave() {
        if (!ensureAdminSession() || !isAssignmentReady || isSaving
                || selectedBarber == null || !hasUnsavedChanges()) {
            return;
        }

        int selectedCount = serviceAdapter.getSelectedCount();
        String barberName = displayName(selectedBarber.getName(), selectedBarberId);
        String message = "Lưu " + selectedCount + " dịch vụ đã chọn cho Barber \""
                + barberName + "\"?";

        if (unavailableAssignmentCount > 0) {
            message += "\n\nLưu ý: " + unavailableAssignmentCount
                    + " mã phân công cũ không còn trong danh sách quản trị "
                    + "sẽ bị loại bỏ khi lưu.";
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle("Xác nhận phân công")
                .setMessage(message)
                .setNegativeButton("Hủy", (dialog, which) -> dialog.dismiss())
                .setPositiveButton("Lưu", (dialog, which) -> saveAssignments())
                .show();
    }

    private void saveAssignments() {
        if (!ensureAdminSession() || isSaving || !isAssignmentReady
                || selectedBarber == null || executor.isShutdown()) {
            return;
        }

        String targetBarberId = selectedBarberId;
        List<String> selectedIds = serviceAdapter.getSelectedServiceIds();
        isSaving = true;
        setSavingState(true);
        hideInlineError();

        executor.execute(() -> {
            boolean success = false;
            String errorMessage = "Không thể lưu phân công dịch vụ.";
            try {
                success = BarberServiceAssignmentRepository.saveAssignments(
                        getApplicationContext(),
                        targetBarberId,
                        selectedIds
                );
            } catch (RuntimeException exception) {
                Log.e(TAG, "Không thể lưu phân công dịch vụ.", exception);
                if (exception.getMessage() != null
                        && !exception.getMessage().trim().isEmpty()) {
                    errorMessage = exception.getMessage();
                }
            }

            boolean saved = success;
            String failedMessage = errorMessage;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || isRedirectingToLogin) {
                    return;
                }
                if (!ensureAdminSession()) {
                    return;
                }

                isSaving = false;
                setSavingState(false);

                if (saved) {
                    savedServiceIds.clear();
                    savedServiceIds.addAll(normalizeSet(selectedIds));
                    unavailableAssignmentCount = 0;
                    updateSaveAvailability();
                    setResult(Activity.RESULT_OK);
                    Toast.makeText(
                            this,
                            "Đã lưu phân công dịch vụ trên thiết bị.",
                            Toast.LENGTH_SHORT
                    ).show();
                } else {
                    showInlineError(failedMessage);
                    updateSaveAvailability();
                    Toast.makeText(this, failedMessage, Toast.LENGTH_LONG).show();
                }
            });
        });
    }

    private void setSavingState(boolean saving) {
        progressAdminAssignmentSaving.setVisibility(saving ? View.VISIBLE : View.GONE);
        actAdminAssignmentBranch.setEnabled(!saving);
        actAdminAssignmentBarber.setEnabled(!saving);
        edtAdminAssignmentSearch.setEnabled(!saving);
        chipGroupAdminAssignmentServiceStatus.setEnabled(!saving);
        findViewById(R.id.chipAdminAssignmentAll).setEnabled(!saving);
        findViewById(R.id.chipAdminAssignmentActive).setEnabled(!saving);
        findViewById(R.id.chipAdminAssignmentInactive).setEnabled(!saving);
        btnAdminAssignmentCancel.setEnabled(!saving);
        serviceAdapter.setInteractionEnabled(!saving && isAssignmentReady);
        updateSaveAvailability();
    }

    private void clearCurrentAssignments() {
        isAssignmentReady = false;
        unavailableAssignmentCount = 0;
        savedServiceIds.clear();
        serviceAdapter.clearSelection();
        serviceAdapter.clearServices();
        serviceAdapter.setInteractionEnabled(false);
        updateSelectedCount();
        updateSaveAvailability();
        hideInlineError();
    }

    private void showNoBarberState() {
        txtAdminAssignmentResultCount.setText("Chưa chọn Barber");
        if (allBarbers.isEmpty()) {
            txtAdminAssignmentNoBarberMessage.setText(
                    "Chưa có Barber trong dữ liệu quản trị. Hãy thêm Barber trước khi phân công."
            );
        } else {
            txtAdminAssignmentNoBarberMessage.setText(
                    "Vui lòng chọn một Barber để xem và cập nhật danh sách dịch vụ được phân công."
            );
        }
        showContentState(ContentState.NO_BARBER);
    }

    private void showContentState(@NonNull ContentState state) {
        layoutAdminAssignmentNoBarber.setVisibility(
                state == ContentState.NO_BARBER ? View.VISIBLE : View.GONE
        );
        layoutAdminAssignmentLoading.setVisibility(
                state == ContentState.LOADING ? View.VISIBLE : View.GONE
        );
        recyclerAdminAssignmentServices.setVisibility(
                state == ContentState.LIST ? View.VISIBLE : View.GONE
        );
        layoutAdminAssignmentEmpty.setVisibility(
                state == ContentState.EMPTY ? View.VISIBLE : View.GONE
        );
        layoutAdminAssignmentError.setVisibility(
                state == ContentState.ERROR ? View.VISIBLE : View.GONE
        );
        progressAdminAssignmentHeader.setVisibility(
                state == ContentState.LOADING ? View.VISIBLE : View.GONE
        );
        layoutAdminAssignmentActions.setVisibility(View.VISIBLE);
    }

    private void showInlineError(@NonNull String message) {
        txtAdminAssignmentError.setText(message);
        txtAdminAssignmentError.setVisibility(View.VISIBLE);
    }

    private void hideInlineError() {
        txtAdminAssignmentError.setText("");
        txtAdminAssignmentError.setVisibility(View.GONE);
    }

    private void confirmDiscardChanges(
            @NonNull Runnable onConfirm,
            @NonNull Runnable onCancel
    ) {
        if (isSaving) {
            onCancel.run();
            Toast.makeText(this, "Đang lưu phân công dịch vụ.", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!hasUnsavedChanges()) {
            onConfirm.run();
            return;
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle("Bỏ thay đổi chưa lưu?")
                .setMessage(
                        "Danh sách dịch vụ đã chọn chưa được lưu. "
                                + "Bạn có muốn bỏ những thay đổi này không?"
                )
                .setNegativeButton("Tiếp tục chỉnh sửa", (dialog, which) -> onCancel.run())
                .setPositiveButton("Bỏ thay đổi", (dialog, which) -> onConfirm.run())
                .setOnCancelListener(dialog -> onCancel.run())
                .show();
    }

    private void requestExit() {
        confirmDiscardChanges(this::finish, () -> {
        });
    }

    @Nullable
    private static String normalizeId(@Nullable String id) {
        return id == null || id.trim().isEmpty() ? null : id.trim();
    }

    @NonNull
    private static String displayName(@Nullable String value, @Nullable String fallback) {
        if (value == null || value.trim().isEmpty()) {
            return fallback == null ? "" : fallback;
        }
        return value.trim();
    }

    private boolean hasValidAdminSession() {
        if (sessionManager == null || !sessionManager.isAdmin()) {
            return false;
        }
        return normalizeId(sessionManager.getUserId()) != null;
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
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        outState.putString(STATE_BRANCH_ID, selectedBranchId);
        outState.putString(STATE_BARBER_ID, selectedBarberId);
        if (isAssignmentReady) {
            outState.putStringArrayList(
                    STATE_DRAFT_IDS,
                    new ArrayList<>(serviceAdapter.getSelectedServiceIds())
            );
        } else if (restoredDraftIds != null) {
            outState.putStringArrayList(STATE_DRAFT_IDS, restoredDraftIds);
        }
        super.onSaveInstanceState(outState);
    }

    @Override
    protected void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }
}
