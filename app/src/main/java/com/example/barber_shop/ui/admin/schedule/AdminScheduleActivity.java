
package com.example.barber_shop.ui.admin.schedule;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.ProgressBar;
import android.widget.TextView;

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
import com.example.barber_shop.data.model.Branch;
import com.example.barber_shop.data.model.WorkShift;
import com.example.barber_shop.data.repository.BarberRepository;
import com.example.barber_shop.data.repository.BranchRepository;
import com.example.barber_shop.data.repository.WorkShiftRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AdminScheduleActivity extends AppCompatActivity {

    private static final String TAG = "AdminScheduleActivity";
    private static final String STATE_WEEK_START = "state_admin_schedule_week_start";
    private static final String STATE_BRANCH_ID = "state_admin_schedule_branch_id";
    private static final String STATE_BARBER_ID = "state_admin_schedule_barber_id";
    private static final Locale VIETNAM_LOCALE = new Locale("vi", "VN");

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final List<Branch> allBranches = new ArrayList<>();
    private final List<Barber> allBarbers = new ArrayList<>();
    private final List<WorkShift> weekShifts = new ArrayList<>();
    private final List<FilterOption> branchOptions = new ArrayList<>();
    private final List<FilterOption> barberOptions = new ArrayList<>();

    private SessionManager sessionManager;
    private AdminScheduleAdapter scheduleAdapter;
    private MaterialToolbar toolbarAdminSchedule;
    private MaterialAutoCompleteTextView actAdminScheduleBranch;
    private MaterialAutoCompleteTextView actAdminScheduleBarber;
    private RecyclerView recyclerAdminScheduleShifts;
    private ProgressBar progressAdminScheduleHeader;
    private TextView txtAdminScheduleWeekRange;
    private TextView txtAdminScheduleWeekHint;
    private TextView txtAdminScheduleResultCount;
    private TextView txtAdminScheduleEmptyTitle;
    private TextView txtAdminScheduleEmptyMessage;
    private TextView txtAdminScheduleErrorMessage;
    private View layoutAdminScheduleLoading;
    private View layoutAdminScheduleEmpty;
    private View layoutAdminScheduleError;
    private View btnAdminSchedulePreviousWeek;
    private View btnAdminScheduleNextWeek;
    private View btnAdminScheduleCurrentWeek;
    private View btnAdminScheduleRetry;
    private View btnAdminScheduleAddShift;
    private View btnAdminScheduleTimeOffRequests;

    private long weekStartMillis;
    private String selectedBranchId = "";
    private String selectedBarberId = "";
    private int requestVersion;
    private boolean viewsInitialized;
    private boolean hasResumedOnce;
    private boolean redirectingToLogin;
    private boolean loading;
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

        private FilterOption(@NonNull String id, @NonNull String label) {
            this.id = id;
            this.label = label;
        }
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);
        if (!ensureAdminSession()) {
            return;
        }

        weekStartMillis = firstDayOfWeek(System.currentTimeMillis());
        if (savedInstanceState != null) {
            long savedWeek = savedInstanceState.getLong(STATE_WEEK_START, 0L);
            if (savedWeek > 0L) {
                weekStartMillis = firstDayOfWeek(savedWeek);
            }
            selectedBranchId = savedInstanceState.getString(STATE_BRANCH_ID, "");
            selectedBarberId = savedInstanceState.getString(STATE_BARBER_ID, "");
        }

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_admin_schedule);

        setupWindowInsets();
        initViews();
        setupRecyclerView();
        setupListeners();
        updateWeekLabels();
        setupInitialFilters();
        viewsInitialized = true;
        loadSchedule();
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
        if (hasResumedOnce) {
            loadSchedule();
        }
        hasResumedOnce = true;
    }

    private void setupWindowInsets() {
        View root = findViewById(R.id.adminScheduleRoot);
        int left = root.getPaddingLeft();
        int top = root.getPaddingTop();
        int right = root.getPaddingRight();
        int bottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(root, (view, windowInsets) -> {
            Insets insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(
                    left + insets.left,
                    top + insets.top,
                    right + insets.right,
                    bottom + insets.bottom
            );
            return windowInsets;
        });
        ViewCompat.requestApplyInsets(root);
    }

    private void initViews() {
        toolbarAdminSchedule = findViewById(R.id.toolbarAdminSchedule);
        actAdminScheduleBranch = findViewById(R.id.actAdminScheduleBranch);
        actAdminScheduleBarber = findViewById(R.id.actAdminScheduleBarber);
        recyclerAdminScheduleShifts = findViewById(R.id.recyclerAdminScheduleShifts);
        progressAdminScheduleHeader = findViewById(R.id.progressAdminScheduleHeader);
        txtAdminScheduleWeekRange = findViewById(R.id.txtAdminScheduleWeekRange);
        txtAdminScheduleWeekHint = findViewById(R.id.txtAdminScheduleWeekHint);
        txtAdminScheduleResultCount = findViewById(R.id.txtAdminScheduleResultCount);
        txtAdminScheduleEmptyTitle = findViewById(R.id.txtAdminScheduleEmptyTitle);
        txtAdminScheduleEmptyMessage = findViewById(R.id.txtAdminScheduleEmptyMessage);
        txtAdminScheduleErrorMessage = findViewById(R.id.txtAdminScheduleErrorMessage);
        layoutAdminScheduleLoading = findViewById(R.id.layoutAdminScheduleLoading);
        layoutAdminScheduleEmpty = findViewById(R.id.layoutAdminScheduleEmpty);
        layoutAdminScheduleError = findViewById(R.id.layoutAdminScheduleError);
        btnAdminSchedulePreviousWeek = findViewById(R.id.btnAdminSchedulePreviousWeek);
        btnAdminScheduleNextWeek = findViewById(R.id.btnAdminScheduleNextWeek);
        btnAdminScheduleCurrentWeek = findViewById(R.id.btnAdminScheduleCurrentWeek);
        btnAdminScheduleRetry = findViewById(R.id.btnAdminScheduleRetry);
        btnAdminScheduleAddShift = findViewById(R.id.btnAdminScheduleAddShift);
        btnAdminScheduleTimeOffRequests = findViewById(R.id.btnAdminScheduleTimeOffRequests);
    }

    private void setupRecyclerView() {
        scheduleAdapter = new AdminScheduleAdapter(this::showShiftDetails);
        recyclerAdminScheduleShifts.setLayoutManager(new LinearLayoutManager(this));
        recyclerAdminScheduleShifts.setHasFixedSize(false);
        recyclerAdminScheduleShifts.setAdapter(scheduleAdapter);
    }

    private void setupListeners() {
        toolbarAdminSchedule.setNavigationOnClickListener(view -> finish());

        btnAdminSchedulePreviousWeek.setOnClickListener(view -> changeWeek(-1));
        btnAdminScheduleNextWeek.setOnClickListener(view -> changeWeek(1));
        btnAdminScheduleCurrentWeek.setOnClickListener(view -> {
            weekStartMillis = firstDayOfWeek(System.currentTimeMillis());
            updateWeekLabels();
            loadSchedule();
        });
        btnAdminScheduleRetry.setOnClickListener(view -> loadSchedule());

        actAdminScheduleBranch.setOnItemClickListener((parent, view, position, id) -> {
            if (loading || !dataReady || position < 0 || position >= branchOptions.size()) {
                restoreFilterLabels();
                return;
            }

            String nextBranchId = branchOptions.get(position).id;
            if (!nextBranchId.equalsIgnoreCase(selectedBranchId)) {
                selectedBranchId = nextBranchId;
                selectedBarberId = "";
                buildBarberOptions();
                applyFilters();
            }
            restoreFilterLabels();
        });

        actAdminScheduleBarber.setOnItemClickListener((parent, view, position, id) -> {
            if (loading || !dataReady || position < 0 || position >= barberOptions.size()) {
                restoreFilterLabels();
                return;
            }

            selectedBarberId = barberOptions.get(position).id;
            restoreFilterLabels();
            applyFilters();
        });

        btnAdminScheduleAddShift.setOnClickListener(view -> openAddShift());

        btnAdminScheduleTimeOffRequests.setOnClickListener(
                view -> openTimeOffRequests()
        );
    }

    private void setupInitialFilters() {
        branchOptions.clear();
        branchOptions.add(new FilterOption("", "Tất cả chi nhánh"));
        barberOptions.clear();
        barberOptions.add(new FilterOption("", "Tất cả Barber"));
        updateDropdown(actAdminScheduleBranch, branchOptions);
        updateDropdown(actAdminScheduleBarber, barberOptions);
        restoreFilterLabels();
    }

    private void changeWeek(int offset) {
        if (loading) {
            return;
        }
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(weekStartMillis);
        calendar.add(Calendar.WEEK_OF_YEAR, offset);
        weekStartMillis = firstDayOfWeek(calendar.getTimeInMillis());
        updateWeekLabels();
        loadSchedule();
    }

    private void updateWeekLabels() {
        Calendar lastDay = Calendar.getInstance();
        lastDay.setTimeInMillis(weekStartMillis);
        lastDay.add(Calendar.DAY_OF_YEAR, 6);

        String start = formatDate(weekStartMillis, "dd/MM/yyyy");
        String end = formatDate(lastDay.getTimeInMillis(), "dd/MM/yyyy");
        txtAdminScheduleWeekRange.setText(start + " – " + end);

        boolean isCurrentWeek = weekStartMillis == firstDayOfWeek(
                System.currentTimeMillis()
        );
        txtAdminScheduleWeekHint.setText(
                isCurrentWeek ? "Tuần hiện tại · Thứ Hai đến Chủ Nhật"
                        : "Tuần đã chọn · Thứ Hai đến Chủ Nhật"
        );
    }

    private void loadSchedule() {
        if (!ensureAdminSession() || executor.isShutdown()) {
            return;
        }

        int currentRequest = ++requestVersion;
        long requestedWeek = weekStartMillis;
        Calendar endCalendar = Calendar.getInstance();
        endCalendar.setTimeInMillis(requestedWeek);
        endCalendar.add(Calendar.DAY_OF_YEAR, 6);
        String startDate = formatDate(requestedWeek, "yyyy-MM-dd");
        String endDate = formatDate(endCalendar.getTimeInMillis(), "yyyy-MM-dd");

        loading = true;
        dataReady = false;
        setContentState(ContentState.LOADING);
        txtAdminScheduleResultCount.setText("Đang tải lịch làm việc...");
        updateFilterAvailability();

        executor.execute(() -> {
            try {
                List<Branch> branches = BranchRepository.getManagedBranches(
                        getApplicationContext()
                );
                List<Barber> barbers = BarberRepository.getManagedBarbers(
                        getApplicationContext()
                );
                List<WorkShift> shifts = WorkShiftRepository.getManagedShiftsForWeek(
                        getApplicationContext(), startDate, endDate
                );

                runOnUiThread(() -> {
                    if (!canHandleResult(currentRequest)) {
                        return;
                    }

                    allBranches.clear();
                    allBranches.addAll(branches);
                    allBarbers.clear();
                    allBarbers.addAll(barbers);
                    weekShifts.clear();
                    weekShifts.addAll(shifts);
                    loading = false;
                    dataReady = true;
                    scheduleAdapter.updateReferenceData(allBarbers, allBranches);
                    buildBranchOptions();
                    buildBarberOptions();
                    restoreFilterLabels();
                    updateFilterAvailability();
                    applyFilters();
                });
            } catch (RuntimeException exception) {
                Log.e(TAG, "Không thể tải lịch làm việc.", exception);
                runOnUiThread(() -> {
                    if (!canHandleResult(currentRequest)) {
                        return;
                    }
                    loading = false;
                    dataReady = false;
                    weekShifts.clear();
                    scheduleAdapter.clearShifts();
                    txtAdminScheduleResultCount.setText("Không thể tải dữ liệu");
                    txtAdminScheduleErrorMessage.setText(
                            "Không thể tải lịch làm việc. Vui lòng thử lại."
                    );
                    updateFilterAvailability();
                    setContentState(ContentState.ERROR);
                });
            }
        });
    }

    private void buildBranchOptions() {
        branchOptions.clear();
        branchOptions.add(new FilterOption("", "Tất cả chi nhánh"));

        List<Branch> sorted = new ArrayList<>();
        for (Branch branch : allBranches) {
            if (branch != null) {
                sorted.add(branch);
            }
        }
        Collections.sort(sorted, (first, second) -> displayName(
                first.getName(), first.getId()
        ).compareToIgnoreCase(displayName(second.getName(), second.getId())));

        boolean selectedExists = selectedBranchId.isEmpty();
        for (Branch branch : sorted) {
            String id = normalizeId(branch.getId());
            if (id == null) {
                continue;
            }
            branchOptions.add(new FilterOption(
                    id, displayName(branch.getName(), id) + " (" + id + ")"
            ));
            if (id.equalsIgnoreCase(selectedBranchId)) {
                selectedExists = true;
                selectedBranchId = id;
            }
        }

        if (!selectedExists) {
            selectedBranchId = "";
            selectedBarberId = "";
        }
        updateDropdown(actAdminScheduleBranch, branchOptions);
    }

    private void buildBarberOptions() {
        barberOptions.clear();
        barberOptions.add(new FilterOption("", "Tất cả Barber"));

        List<Barber> matchingBarbers = new ArrayList<>();
        for (Barber barber : allBarbers) {
            if (barber == null || normalizeId(barber.getId()) == null) {
                continue;
            }
            if (!selectedBranchId.isEmpty()
                    && !selectedBranchId.equalsIgnoreCase(barber.getBranchId())) {
                continue;
            }
            matchingBarbers.add(barber);
        }

        Collections.sort(matchingBarbers, (first, second) -> displayName(
                first.getName(), first.getId()
        ).compareToIgnoreCase(displayName(second.getName(), second.getId())));

        boolean selectedExists = selectedBarberId.isEmpty();
        for (Barber barber : matchingBarbers) {
            String id = barber.getId().trim();
            barberOptions.add(new FilterOption(
                    id, displayName(barber.getName(), id) + " (" + id + ")"
            ));
            if (id.equalsIgnoreCase(selectedBarberId)) {
                selectedExists = true;
                selectedBarberId = id;
            }
        }

        if (!selectedExists) {
            selectedBarberId = "";
        }
        updateDropdown(actAdminScheduleBarber, barberOptions);
    }

    private void updateDropdown(
            @NonNull MaterialAutoCompleteTextView dropdown,
            @NonNull List<FilterOption> options
    ) {
        List<String> labels = new ArrayList<>();
        for (FilterOption option : options) {
            labels.add(option.label);
        }
        dropdown.setAdapter(new ArrayAdapter<>(
                this, android.R.layout.simple_list_item_1, labels
        ));
    }

    private void restoreFilterLabels() {
        actAdminScheduleBranch.setText(
                labelForSelection(branchOptions, selectedBranchId), false
        );
        actAdminScheduleBarber.setText(
                labelForSelection(barberOptions, selectedBarberId), false
        );
    }

    private void updateFilterAvailability() {
        actAdminScheduleBranch.setEnabled(!loading && dataReady);
        actAdminScheduleBarber.setEnabled(!loading && dataReady);
        btnAdminSchedulePreviousWeek.setEnabled(!loading);
        btnAdminScheduleNextWeek.setEnabled(!loading);
        btnAdminScheduleCurrentWeek.setEnabled(!loading);
    }

    private void applyFilters() {
        List<WorkShift> filtered = new ArrayList<>();

        for (WorkShift shift : weekShifts) {
            if (!selectedBranchId.isEmpty()
                    && !selectedBranchId.equalsIgnoreCase(shift.getBranchId())) {
                continue;
            }
            if (!selectedBarberId.isEmpty()
                    && !selectedBarberId.equalsIgnoreCase(shift.getBarberId())) {
                continue;
            }
            filtered.add(shift);
        }

        scheduleAdapter.updateShifts(filtered);
        txtAdminScheduleResultCount.setText(filtered.size() + " ca làm trong tuần");

        if (filtered.isEmpty()) {
            boolean filtersApplied = !selectedBranchId.isEmpty()
                    || !selectedBarberId.isEmpty();
            txtAdminScheduleEmptyTitle.setText(
                    filtersApplied ? "Không có ca làm phù hợp" : "Chưa có ca làm"
            );
            txtAdminScheduleEmptyMessage.setText(
                    filtersApplied
                            ? "Không tìm thấy ca làm trong tuần theo bộ lọc đã chọn."
                            : "Chưa có ca làm nào được phân công trong tuần này."
            );
            setContentState(ContentState.EMPTY);
        } else {
            setContentState(ContentState.LIST);
        }
    }

    private void openAddShift() {
        if (!ensureAdminSession()) {
            return;
        }

        Intent intent = new Intent(this, AdminShiftFormActivity.class);

        String branchId = selectedBranchId;
        if (branchId.isEmpty() && !selectedBarberId.isEmpty()) {
            for (Barber barber : allBarbers) {
                if (barber != null
                        && selectedBarberId.equalsIgnoreCase(barber.getId())) {
                    branchId = barber.getBranchId() == null
                            ? ""
                            : barber.getBranchId().trim();
                    break;
                }
            }
        }

        if (!branchId.isEmpty()) {
            intent.putExtra(AdminShiftFormActivity.EXTRA_BRANCH_ID, branchId);
        }
        if (!selectedBarberId.isEmpty()) {
            intent.putExtra(AdminShiftFormActivity.EXTRA_BARBER_ID, selectedBarberId);
        }

        startActivity(intent);
    }

    private void openEditShift(@NonNull WorkShift shift) {
        if (!ensureAdminSession() || shift.isCancelled()) {
            return;
        }

        Intent intent = new Intent(this, AdminShiftFormActivity.class);
        intent.putExtra(AdminShiftFormActivity.EXTRA_SHIFT_ID, shift.getShiftId());
        startActivity(intent);
    }

    private void openTimeOffRequests() {
        if (!ensureAdminSession()) {
            return;
        }

        Intent intent = new Intent(this, AdminTimeOffApprovalActivity.class);
        startActivity(intent);
    }

    private void showShiftDetails(@NonNull WorkShift shift) {
        if (!ensureAdminSession()) {
            return;
        }

        String barberName = findBarberName(shift.getBarberId());
        String branchName = findBranchName(shift.getBranchId());
        String message = "Mã ca: " + shift.getShiftId()
                + "\nBarber: " + barberName
                + "\nChi nhánh: " + branchName
                + "\nNgày: " + formatWorkDate(shift.getWorkDate())
                + "\nThời gian: " + shift.getStartTime() + " – " + shift.getEndTime()
                + "\nTrạng thái: " + shift.getStatusDisplayName();

        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(this)
                .setTitle("Chi tiết ca làm")
                .setMessage(message)
                .setPositiveButton("Đóng", (dialog, which) -> dialog.dismiss());

        if (shift.isScheduled()) {
            builder.setNeutralButton(
                    "Chỉnh sửa",
                    (dialog, which) -> openEditShift(shift)
            );
        }

        builder.show();
    }

    private String findBarberName(@NonNull String barberId) {
        for (Barber barber : allBarbers) {
            if (barber != null && barberId.equalsIgnoreCase(barber.getId())) {
                return displayName(barber.getName(), barberId);
            }
        }
        return "Barber (" + barberId + ")";
    }

    private String findBranchName(@NonNull String branchId) {
        for (Branch branch : allBranches) {
            if (branch != null && branchId.equalsIgnoreCase(branch.getId())) {
                return displayName(branch.getName(), branchId);
            }
        }
        return "Chi nhánh (" + branchId + ")";
    }

    private void setContentState(@NonNull ContentState state) {
        layoutAdminScheduleLoading.setVisibility(
                state == ContentState.LOADING ? View.VISIBLE : View.GONE
        );
        layoutAdminScheduleEmpty.setVisibility(
                state == ContentState.EMPTY ? View.VISIBLE : View.GONE
        );
        layoutAdminScheduleError.setVisibility(
                state == ContentState.ERROR ? View.VISIBLE : View.GONE
        );
        recyclerAdminScheduleShifts.setVisibility(
                state == ContentState.LIST ? View.VISIBLE : View.GONE
        );
        progressAdminScheduleHeader.setVisibility(
                state == ContentState.LOADING ? View.VISIBLE : View.GONE
        );
    }

    private boolean canHandleResult(int version) {
        return version == requestVersion
                && !isFinishing()
                && !isDestroyed()
                && !redirectingToLogin
                && ensureAdminSession();
    }

    private boolean ensureAdminSession() {
        if (sessionManager != null
                && sessionManager.isAdmin()
                && normalizeId(sessionManager.getUserId()) != null) {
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
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private static long firstDayOfWeek(long timestamp) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(timestamp);
        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        int daysSinceMonday = (calendar.get(Calendar.DAY_OF_WEEK) + 5) % 7;
        calendar.add(Calendar.DAY_OF_YEAR, -daysSinceMonday);
        return calendar.getTimeInMillis();
    }

    private static String formatDate(long timestamp, @NonNull String pattern) {
        SimpleDateFormat formatter = new SimpleDateFormat(pattern, Locale.US);
        return formatter.format(new Date(timestamp));
    }

    private static String formatWorkDate(@NonNull String isoDate) {
        try {
            SimpleDateFormat input = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            input.setLenient(false);
            Date parsed = input.parse(isoDate);
            if (parsed != null) {
                return new SimpleDateFormat("dd/MM/yyyy", VIETNAM_LOCALE).format(parsed);
            }
        } catch (java.text.ParseException ignored) {
        }
        return isoDate;
    }

    private static String labelForSelection(
            @NonNull List<FilterOption> options,
            @NonNull String selectedId
    ) {
        for (FilterOption option : options) {
            if (option.id.equalsIgnoreCase(selectedId)) {
                return option.label;
            }
        }
        return options.isEmpty() ? "" : options.get(0).label;
    }

    @NonNull
    private static String displayName(@Nullable String name, @Nullable String fallback) {
        if (name == null || name.trim().isEmpty()) {
            return fallback == null ? "" : fallback;
        }
        return name.trim();
    }

    @Nullable
    private static String normalizeId(@Nullable String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        outState.putLong(STATE_WEEK_START, weekStartMillis);
        outState.putString(STATE_BRANCH_ID, selectedBranchId);
        outState.putString(STATE_BARBER_ID, selectedBarberId);
        super.onSaveInstanceState(outState);
    }

    @Override
    protected void onDestroy() {
        ++requestVersion;
        executor.shutdownNow();
        super.onDestroy();
    }
}
