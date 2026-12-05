package com.example.barber_shop.ui.admin.statistics;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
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
import com.example.barber_shop.data.remote.dto.response.AdminStatisticsResponse;
import com.example.barber_shop.data.remote.dto.response.BookingResponse;
import com.example.barber_shop.data.remote.dto.response.BranchResponse;
import com.example.barber_shop.data.repository.AdminStatisticsRemoteRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.TimeZone;

public final class AdminStatisticsActivity
        extends AppCompatActivity {

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private static final TimeZone VIETNAM_TIME_ZONE =
            TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    private static final TimeZone UTC_TIME_ZONE =
            TimeZone.getTimeZone("UTC");

    private static final int SERIES_PAGE_SIZE = 7;

    private static final String STATE_GENERATION =
            "statistics_generation";

    private static final String STATE_APPLIED =
            "statistics_applied";

    private static final String STATE_DRAFT =
            "statistics_draft";

    private static final String STATE_PAGE =
            "statistics_page";

    private static final String STATE_FILTERS_EXPANDED =
            "statistics_filters_expanded";

    private static final String[] PERIOD_LABELS = {
            "Hôm nay",
            "7 ngày gần đây",
            "Tháng này",
            "Tháng trước",
            "Năm nay",
            "Khoảng thời gian tùy chọn"
    };

    private static final String[] PERIOD_VALUES = {
            AdminStatisticsRemoteRepository.PERIOD_TODAY,
            AdminStatisticsRemoteRepository.PERIOD_LAST_7_DAYS,
            AdminStatisticsRemoteRepository.PERIOD_THIS_MONTH,
            AdminStatisticsRemoteRepository.PERIOD_LAST_MONTH,
            AdminStatisticsRemoteRepository.PERIOD_THIS_YEAR,
            AdminStatisticsRemoteRepository.PERIOD_CUSTOM
    };

    private static final String[] GROUP_LABELS = {
            "Theo ngày",
            "Theo tuần",
            "Theo tháng"
    };

    private static final String[] GROUP_VALUES = {
            AdminStatisticsRemoteRepository.GROUP_BY_DAY,
            AdminStatisticsRemoteRepository.GROUP_BY_WEEK,
            AdminStatisticsRemoteRepository.GROUP_BY_MONTH
    };

    private static final String[] BOOKING_STATUSES = {
            BookingResponse.STATUS_PENDING,
            BookingResponse.STATUS_CONFIRMED,
            BookingResponse.STATUS_IN_PROGRESS,
            BookingResponse.STATUS_COMPLETED,
            BookingResponse.STATUS_CANCELLED
    };

    private SessionManager sessionManager;

    private SessionManager.SessionSnapshot screenSession;

    private AdminStatisticsRankingAdapter barberAdapter;
    private AdminStatisticsRankingAdapter serviceAdapter;
    private AdminStatisticsRankingAdapter branchAdapter;

    private MaterialAutoCompleteTextView actPeriod;
    private MaterialAutoCompleteTextView actBranch;
    private MaterialAutoCompleteTextView actGroupBy;

    private LinearLayout seriesContainer;

    private final List<BranchOption> branchOptions =
            new ArrayList<>();

    private List<BranchResponse> availableBranches =
            Collections.emptyList();

    private FilterState appliedFilters;

    private FilterState draftFilters;

    private StatisticsBatch currentBatch;

    private AdminStatisticsResponse.BookingStatistics bookingStatistics;

    private int seriesPage = 0;

    private int requestVersion = 0;

    private boolean initialized = false;
    private boolean loading = false;
    private boolean bindingFilters = false;
    private boolean filtersExpanded = false;
    private boolean hasResumedOnce = false;
    private boolean redirectingToLogin = false;

    @Nullable
    private DatePickerDialog activeDatePicker;

    private enum ContentState {
        LOADING,
        CONTENT,
        EMPTY,
        ERROR
    }

    private static final class FilterState {

        private String period;

        private String from;

        private String to;

        private String branchId;

        private String groupBy;

        private FilterState(
                @NonNull String period,
                @NonNull String from,
                @NonNull String to,
                @Nullable String branchId,
                @NonNull String groupBy
        ) {
            this.period = period;
            this.from = from;
            this.to = to;
            this.branchId = branchId;
            this.groupBy = groupBy;
        }

        private FilterState copy() {

            return new FilterState(
                    period,
                    from,
                    to,
                    branchId,
                    groupBy
            );
        }

        private boolean isValid() {

            return containsValue(
                    PERIOD_VALUES,
                    period
            )
                    && AdminStatisticsRemoteRepository
                    .validateFilters(
                            from,
                            to,
                            branchId,
                            groupBy
                    ) == null;
        }

        private Bundle toBundle() {

            Bundle bundle = new Bundle();

            bundle.putString("period", period);
            bundle.putString("from", from);
            bundle.putString("to", to);
            bundle.putString("branchId", branchId);
            bundle.putString("groupBy", groupBy);

            return bundle;
        }

        @Nullable
        private static FilterState fromBundle(
                @Nullable Bundle bundle
        ) {
            if (bundle == null) {
                return null;
            }

            String period = bundle.getString("period");
            String from = bundle.getString("from");
            String to = bundle.getString("to");
            String branchId = bundle.getString("branchId");
            String groupBy = bundle.getString("groupBy");

            if (period == null
                    || from == null
                    || to == null
                    || groupBy == null) {

                return null;
            }

            FilterState state = new FilterState(
                    period,
                    from,
                    to,
                    branchId,
                    groupBy
            );

            return state.isValid()
                    ? state
                    : null;
        }
    }

    private static final class BranchOption {

        private final String id;

        private final String label;

        private BranchOption(
                @Nullable String id,
                @NonNull String label
        ) {
            this.id = id;
            this.label = label;
        }
    }

    private static final class StatisticsBatch {

        private final int version;

        private final FilterState filters;

        private int remainingRequests = 5;

        private AdminStatisticsResponse.BookingStatistics bookings;

        private AdminStatisticsResponse.BarberStatistics barbers;

        private AdminStatisticsResponse.BranchStatistics branches;

        private AdminStatisticsRemoteRepository.ServiceStatistics services;

        private List<BranchResponse> branchList;

        private String bookingError;

        private String barberError;

        private String branchError;

        private String serviceError;

        private String branchListError;

        private StatisticsBatch(
                int version,
                @NonNull FilterState filters
        ) {
            this.version = version;
            this.filters = filters.copy();
        }
    }

    private interface RequestStarter<T> {

        void start(
                AdminStatisticsRemoteRepository.ResultCallback<T>
                        callback
        );
    }

    private interface ResultConsumer<T> {

        void accept(T data);
    }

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

        restoreFilters(savedInstanceState);

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_admin_statistics
        );

        setupWindowInsets();
        initViews();
        setupRecyclerViews();
        setupFilters();
        setupListeners();

        initialized = true;

        bindFilterControls();

        setFiltersExpanded(filtersExpanded);

        loadStatistics(false);
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (!initialized || !isActivityActive()) {
            return;
        }

        if (!ensureAdminSession()) {
            return;
        }

        if (hasResumedOnce && !loading) {

            loadStatistics(false);
        }

        hasResumedOnce = true;
    }

    private void setupWindowInsets() {

        View root = view(R.id.adminStatisticsRoot);

        int initialLeft = root.getPaddingLeft();
        int initialTop = root.getPaddingTop();
        int initialRight = root.getPaddingRight();
        int initialBottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (v, windowInsets) -> {

                    Insets insets =
                            windowInsets.getInsets(
                                    WindowInsetsCompat.Type.systemBars()
                            );

                    v.setPadding(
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

        actPeriod = findViewById(
                R.id.actAdminStatisticsPeriod
        );

        actBranch = findViewById(
                R.id.actAdminStatisticsBranch
        );

        actGroupBy = findViewById(
                R.id.actAdminStatisticsGroupBy
        );

        seriesContainer = findViewById(
                R.id.containerAdminStatisticsSeries
        );

        actPeriod.setSaveEnabled(false);
        actBranch.setSaveEnabled(false);
        actGroupBy.setSaveEnabled(false);

        view(R.id.tilAdminStatisticsPeriod)
                .setSaveEnabled(false);

        view(R.id.tilAdminStatisticsBranch)
                .setSaveEnabled(false);

        view(R.id.tilAdminStatisticsGroupBy)
                .setSaveEnabled(false);
    }

    private void setupRecyclerViews() {

        barberAdapter =
                new AdminStatisticsRankingAdapter(
                        AdminStatisticsRankingAdapter
                                .RankingType.BARBER
                );

        serviceAdapter =
                new AdminStatisticsRankingAdapter(
                        AdminStatisticsRankingAdapter
                                .RankingType.SERVICE
                );

        branchAdapter =
                new AdminStatisticsRankingAdapter(
                        AdminStatisticsRankingAdapter
                                .RankingType.BRANCH
                );

        setupRecycler(
                R.id.recyclerAdminStatisticsBarbers,
                barberAdapter
        );

        setupRecycler(
                R.id.recyclerAdminStatisticsServices,
                serviceAdapter
        );

        setupRecycler(
                R.id.recyclerAdminStatisticsBranches,
                branchAdapter
        );
    }

    private void setupRecycler(
            int recyclerId,
            @NonNull AdminStatisticsRankingAdapter adapter
    ) {
        RecyclerView recycler =
                findViewById(recyclerId);

        recycler.setLayoutManager(
                new LinearLayoutManager(this)
        );

        recycler.setNestedScrollingEnabled(false);

        recycler.setHasFixedSize(false);

        recycler.setAdapter(adapter);
    }

    private void setupFilters() {

        actPeriod.setAdapter(
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_dropdown_item_1line,
                        PERIOD_LABELS
                )
        );

        actGroupBy.setAdapter(
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_dropdown_item_1line,
                        GROUP_LABELS
                )
        );

        actPeriod.setKeyListener(null);
        actBranch.setKeyListener(null);
        actGroupBy.setKeyListener(null);

        actPeriod.setOnClickListener(
                v -> {

                    if (!loading) {
                        actPeriod.showDropDown();
                    }
                }
        );

        actBranch.setOnClickListener(
                v -> {

                    if (!loading) {
                        actBranch.showDropDown();
                    }
                }
        );

        actGroupBy.setOnClickListener(
                v -> {

                    if (!loading) {
                        actGroupBy.showDropDown();
                    }
                }
        );

        actPeriod.setOnItemClickListener(
                (parent, selectedView, position, id) -> {

                    if (bindingFilters
                            || loading
                            || position < 0
                            || position >= PERIOD_VALUES.length) {

                        return;
                    }

                    selectPeriod(
                            PERIOD_VALUES[position]
                    );
                }
        );

        actBranch.setOnItemClickListener(
                (parent, selectedView, position, id) -> {

                    if (bindingFilters
                            || loading
                            || position < 0
                            || position >= branchOptions.size()) {

                        return;
                    }

                    draftFilters.branchId =
                            branchOptions.get(position).id;

                    hideFilterError();
                }
        );

        actGroupBy.setOnItemClickListener(
                (parent, selectedView, position, id) -> {

                    if (bindingFilters
                            || loading
                            || position < 0
                            || position >= GROUP_VALUES.length) {

                        return;
                    }

                    draftFilters.groupBy =
                            GROUP_VALUES[position];

                    hideFilterError();
                }
        );
    }

    private void setupListeners() {

        MaterialToolbar toolbar =
                findViewById(
                        R.id.toolbarAdminStatistics
                );

        toolbar.setNavigationOnClickListener(
                v -> finish()
        );

        view(R.id.btnAdminStatisticsToggleFilters)
                .setOnClickListener(
                        v -> setFiltersExpanded(
                                !filtersExpanded
                        )
                );

        view(R.id.btnAdminStatisticsApplyFilters)
                .setOnClickListener(
                        v -> applyFilters()
                );

        view(R.id.btnAdminStatisticsResetFilters)
                .setOnClickListener(
                        v -> resetFilters()
                );

        view(R.id.btnAdminStatisticsFromDate)
                .setOnClickListener(
                        v -> showDatePicker(true)
                );

        view(R.id.btnAdminStatisticsToDate)
                .setOnClickListener(
                        v -> showDatePicker(false)
                );

        view(R.id.btnAdminStatisticsRefresh)
                .setOnClickListener(
                        v -> loadStatistics(false)
                );

        view(R.id.btnAdminStatisticsEmptyRefresh)
                .setOnClickListener(
                        v -> loadStatistics(false)
                );

        view(R.id.btnAdminStatisticsRetry)
                .setOnClickListener(
                        v -> loadStatistics(false)
                );

        view(R.id.btnAdminStatisticsSeriesPrevious)
                .setOnClickListener(
                        v -> changeSeriesPage(-1)
                );

        view(R.id.btnAdminStatisticsSeriesNext)
                .setOnClickListener(
                        v -> changeSeriesPage(1)
                );
    }

    @NonNull
    private static FilterState createDefaultFilters() {

        AdminStatisticsRemoteRepository.DateRange range =
                AdminStatisticsRemoteRepository.buildDateRange(
                        AdminStatisticsRemoteRepository
                                .PERIOD_THIS_MONTH
                );

        if (range == null) {

            throw new IllegalStateException(
                    "Không thể tạo khoảng thời gian mặc định."
            );
        }

        return new FilterState(
                AdminStatisticsRemoteRepository.PERIOD_THIS_MONTH,
                range.getFrom(),
                range.getTo(),
                null,
                AdminStatisticsRemoteRepository.GROUP_BY_DAY
        );
    }

    private void restoreFilters(
            @Nullable Bundle state
    ) {
        appliedFilters = createDefaultFilters();

        draftFilters = appliedFilters.copy();

        if (state == null
                || !Objects.equals(
                screenSession.getGeneration(),
                state.getString(STATE_GENERATION)
        )) {

            return;
        }

        FilterState restoredApplied =
                FilterState.fromBundle(
                        state.getBundle(STATE_APPLIED)
                );

        if (restoredApplied != null) {

            appliedFilters = restoredApplied;
        }

        FilterState restoredDraft =
                FilterState.fromBundle(
                        state.getBundle(STATE_DRAFT)
                );

        draftFilters =
                restoredDraft == null
                        ? appliedFilters.copy()
                        : restoredDraft;

        seriesPage = Math.max(
                0,
                state.getInt(STATE_PAGE, 0)
        );

        filtersExpanded =
                state.getBoolean(
                        STATE_FILTERS_EXPANDED,
                        false
                );
    }

    private void selectPeriod(
            @NonNull String period
    ) {
        if (!containsValue(
                PERIOD_VALUES,
                period
        )) {

            return;
        }

        if (!AdminStatisticsRemoteRepository
                .PERIOD_CUSTOM.equals(period)) {

            AdminStatisticsRemoteRepository.DateRange range =
                    AdminStatisticsRemoteRepository
                            .buildDateRange(period);

            if (range == null) {

                showFilterError(
                        "Không thể tạo khoảng thời gian."
                );

                bindFilterControls();

                return;
            }

            draftFilters.from = range.getFrom();

            draftFilters.to = range.getTo();
        }

        draftFilters.period = period;

        bindFilterControls();

        hideFilterError();
    }

    private void bindFilterControls() {

        bindingFilters = true;

        actPeriod.setText(
                findLabel(
                        draftFilters.period,
                        PERIOD_VALUES,
                        PERIOD_LABELS
                ),
                false
        );

        actGroupBy.setText(
                findLabel(
                        draftFilters.groupBy,
                        GROUP_VALUES,
                        GROUP_LABELS
                ),
                false
        );

        bindBranchOptions();

        text(R.id.btnAdminStatisticsFromDate)
                .setText(
                        formatDate(
                                draftFilters.from
                        )
                );

        text(R.id.btnAdminStatisticsToDate)
                .setText(
                        formatDate(
                                draftFilters.to
                        )
                );

        visible(
                R.id.layoutAdminStatisticsCustomRange,
                AdminStatisticsRemoteRepository
                        .PERIOD_CUSTOM.equals(
                                draftFilters.period
                        )
        );

        bindingFilters = false;

        updatePeriodDescription();
    }

    private void bindBranchOptions() {

        branchOptions.clear();

        branchOptions.add(
                new BranchOption(
                        null,
                        "Tất cả chi nhánh"
                )
        );

        List<BranchResponse> sortedBranches =
                new ArrayList<>(
                        availableBranches
                );

        sortedBranches.sort(
                (first, second) -> {

                    int comparison =
                            safeText(first.getName())
                                    .compareToIgnoreCase(
                                            safeText(second.getName())
                                    );

                    if (comparison != 0) {
                        return comparison;
                    }

                    return first.getId().compareTo(
                            second.getId()
                    );
                }
        );

        for (BranchResponse branch : sortedBranches) {

            String label =
                    safeText(branch.getName());

            if (!branch.isActive()) {

                label += " (Ngừng hoạt động)";
            }

            boolean duplicateName = false;

            for (BranchResponse other : sortedBranches) {

                if (!sameBranchId(
                        branch.getId(),
                        other.getId()
                ) && safeText(branch.getName())
                        .equalsIgnoreCase(
                                safeText(other.getName())
                        )) {

                    duplicateName = true;

                    break;
                }
            }

            if (duplicateName) {

                label += " [" + branch.getId() + "]";
            }

            branchOptions.add(
                    new BranchOption(
                            branch.getId(),
                            label
                    )
            );
        }

        addMissingBranchOption(
                appliedFilters.branchId
        );

        addMissingBranchOption(
                draftFilters.branchId
        );

        List<String> labels =
                new ArrayList<>();

        for (BranchOption option : branchOptions) {

            labels.add(option.label);
        }

        actBranch.setAdapter(
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_dropdown_item_1line,
                        labels
                )
        );

        actBranch.setText(
                resolveBranchLabel(
                        draftFilters.branchId
                ),
                false
        );
    }

    private void addMissingBranchOption(
            @Nullable String branchId
    ) {
        if (branchId == null) {
            return;
        }

        for (BranchOption option : branchOptions) {

            if (sameBranchId(
                    branchId,
                    option.id
            )) {

                return;
            }
        }

        branchOptions.add(
                new BranchOption(
                        branchId,
                        "Chi nhánh: " + branchId
                )
        );
    }

    @NonNull
    private String resolveBranchLabel(
            @Nullable String branchId
    ) {
        if (branchId == null) {

            return "Tất cả chi nhánh";
        }

        for (BranchOption option : branchOptions) {

            if (sameBranchId(
                    branchId,
                    option.id
            )) {

                return option.label;
            }
        }

        return "Chi nhánh: " + branchId;
    }

    private void setFiltersExpanded(
            boolean expanded
    ) {
        filtersExpanded = expanded;

        visible(
                R.id.cardAdminStatisticsFilters,
                expanded
        );

        text(R.id.btnAdminStatisticsToggleFilters)
                .setText(
                        expanded
                                ? "Thu gọn"
                                : "Bộ lọc"
                );

        if (!expanded) {

            actPeriod.dismissDropDown();

            actBranch.dismissDropDown();

            actGroupBy.dismissDropDown();
        }
    }

    private void resetFilters() {

        if (loading || !ensureAdminSession()) {
            return;
        }

        draftFilters = createDefaultFilters();

        bindFilterControls();

        hideFilterError();
    }

    private void applyFilters() {

        if (loading || !ensureAdminSession()) {
            return;
        }

        if (!AdminStatisticsRemoteRepository
                .PERIOD_CUSTOM.equals(
                        draftFilters.period
                )) {

            AdminStatisticsRemoteRepository.DateRange range =
                    AdminStatisticsRemoteRepository.buildDateRange(
                            draftFilters.period
                    );

            if (range != null) {

                draftFilters.from =
                        range.getFrom();

                draftFilters.to =
                        range.getTo();
            }
        }

        String validationError =
                AdminStatisticsRemoteRepository
                        .validateFilters(
                                draftFilters.from,
                                draftFilters.to,
                                draftFilters.branchId,
                                draftFilters.groupBy
                        );

        if (validationError != null) {

            showFilterError(validationError);

            return;
        }

        appliedFilters =
                draftFilters.copy();

        seriesPage = 0;

        hideFilterError();

        setFiltersExpanded(false);

        loadStatistics(true);
    }

    private void showDatePicker(
            boolean selectingFrom
    ) {
        if (loading
                || !ensureAdminSession()
                || !AdminStatisticsRemoteRepository
                .PERIOD_CUSTOM.equals(
                        draftFilters.period
                )) {

            return;
        }

        if (activeDatePicker != null
                && activeDatePicker.isShowing()) {

            return;
        }

        String selectedDate =
                selectingFrom
                        ? draftFilters.from
                        : draftFilters.to;

        Long timestamp =
                AdminStatisticsResponse.parseDate(
                        selectedDate
                );

        Calendar calendar =
                Calendar.getInstance(UTC_TIME_ZONE);

        if (timestamp != null) {

            calendar.setTimeInMillis(timestamp);
        }

        DatePickerDialog dialog =
                new DatePickerDialog(
                        this,
                        (datePicker, year, month, day) -> {

                            if (!isActivityActive()
                                    || !ensureAdminSession()) {

                                return;
                            }

                            String result =
                                    String.format(
                                            Locale.US,
                                            "%04d-%02d-%02d",
                                            year,
                                            month + 1,
                                            day
                                    );

                            if (selectingFrom) {

                                draftFilters.from = result;

                            } else {

                                draftFilters.to = result;
                            }

                            bindFilterControls();

                            String error =
                                    AdminStatisticsRemoteRepository
                                            .validateFilters(
                                                    draftFilters.from,
                                                    draftFilters.to,
                                                    draftFilters.branchId,
                                                    draftFilters.groupBy
                                            );

                            if (error == null) {

                                hideFilterError();

                            } else {

                                showFilterError(error);
                            }
                        },
                        calendar.get(Calendar.YEAR),
                        calendar.get(Calendar.MONTH),
                        calendar.get(Calendar.DAY_OF_MONTH)
                );

        dialog.setTitle(
                selectingFrom
                        ? "Chọn ngày bắt đầu"
                        : "Chọn ngày kết thúc"
        );

        activeDatePicker = dialog;

        dialog.setOnDismissListener(
                dismissed -> {

                    if (activeDatePicker == dialog) {

                        activeDatePicker = null;
                    }
                }
        );

        dialog.show();
    }

    private void showFilterError(
            @NonNull String message
    ) {
        text(R.id.txtAdminStatisticsFilterError)
                .setText(message);

        visible(
                R.id.txtAdminStatisticsFilterError,
                true
        );
    }

    private void hideFilterError() {

        visible(
                R.id.txtAdminStatisticsFilterError,
                false
        );
    }

    private void updatePeriodDescription() {

        String description =
                formatDate(appliedFilters.from)
                        + " - "
                        + formatDate(appliedFilters.to)
                        + "\n"
                        + resolveBranchLabel(
                        appliedFilters.branchId
                )
                        + " · "
                        + findLabel(
                        appliedFilters.groupBy,
                        GROUP_VALUES,
                        GROUP_LABELS
                );

        text(R.id.txtAdminStatisticsPeriodDescription)
                .setText(description);
    }

    private void loadStatistics(
            boolean resetPage
    ) {
        if (!initialized
                || !isActivityActive()
                || loading
                || !ensureAdminSession()) {

            return;
        }

        String error =
                AdminStatisticsRemoteRepository
                        .validateFilters(
                                appliedFilters.from,
                                appliedFilters.to,
                                appliedFilters.branchId,
                                appliedFilters.groupBy
                        );

        if (error != null) {

            showErrorState(error);

            return;
        }

        if (resetPage) {

            seriesPage = 0;
        }

        loading = true;

        bookingStatistics = null;

        StatisticsBatch batch =
                new StatisticsBatch(
                        ++requestVersion,
                        appliedFilters
                );

        currentBatch = batch;

        clearStatisticsViews();

        updatePeriodDescription();

        setContentState(ContentState.LOADING);

        text(R.id.txtAdminStatisticsLoadingMessage)
                .setText(
                        "Đang tải dữ liệu thống kê từ hệ thống..."
                );

        updateControlAvailability();

        FilterState filters = batch.filters;

        this.<AdminStatisticsResponse.BookingStatistics>
                startRequest(
                batch,
                callback ->
                        AdminStatisticsRemoteRepository
                                .getBookingStatistics(
                                        getApplicationContext(),
                                        filters.from,
                                        filters.to,
                                        filters.branchId,
                                        filters.groupBy,
                                        callback
                                ),
                data -> batch.bookings = data,
                message -> batch.bookingError = message
        );

        this.<AdminStatisticsResponse.BarberStatistics>
                startRequest(
                batch,
                callback ->
                        AdminStatisticsRemoteRepository
                                .getBarberStatistics(
                                        getApplicationContext(),
                                        filters.from,
                                        filters.to,
                                        filters.branchId,
                                        callback
                                ),
                data -> batch.barbers = data,
                message -> batch.barberError = message
        );

        this.<AdminStatisticsResponse.BranchStatistics>
                startRequest(
                batch,
                callback ->
                        AdminStatisticsRemoteRepository
                                .getBranchStatistics(
                                        getApplicationContext(),
                                        filters.from,
                                        filters.to,
                                        filters.branchId,
                                        callback
                                ),
                data -> batch.branches = data,
                message -> batch.branchError = message
        );

        this.<AdminStatisticsRemoteRepository.ServiceStatistics>
                startRequest(
                batch,
                callback ->
                        AdminStatisticsRemoteRepository
                                .getServiceStatistics(
                                        getApplicationContext(),
                                        filters.from,
                                        filters.to,
                                        filters.branchId,
                                        callback
                                ),
                data -> batch.services = data,
                message -> batch.serviceError = message
        );

        this.<List<BranchResponse>>
                startRequest(
                batch,
                callback ->
                        AdminStatisticsRemoteRepository
                                .getBranches(
                                        getApplicationContext(),
                                        callback
                                ),
                data -> batch.branchList = data,
                message -> batch.branchListError = message
        );
    }

    private <T> void startRequest(
            @NonNull StatisticsBatch batch,
            @NonNull RequestStarter<T> starter,
            @NonNull ResultConsumer<T> successConsumer,
            @NonNull ResultConsumer<String> errorConsumer
    ) {
        if (!canHandleBatch(batch)) {
            return;
        }

        final boolean[] delivered = {false};

        AdminStatisticsRemoteRepository.ResultCallback<T>
                callback =
                new AdminStatisticsRemoteRepository
                        .ResultCallback<T>() {

                    @Override
                    public void onSuccess(
                            @NonNull T data
                    ) {
                        runOnUiThread(() -> {

                            if (delivered[0]
                                    || !canHandleBatch(batch)) {

                                return;
                            }

                            delivered[0] = true;

                            successConsumer.accept(data);

                            completeRequest(batch);
                        });
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        runOnUiThread(() -> {

                            if (delivered[0]
                                    || !canHandleBatch(batch)) {

                                return;
                            }

                            delivered[0] = true;

                            errorConsumer.accept(
                                    displayMessage(
                                            message,
                                            "Không thể tải dữ liệu."
                                    )
                            );

                            completeRequest(batch);
                        });
                    }
                };

        try {

            starter.start(callback);

        } catch (RuntimeException exception) {

            callback.onError(
                    "Không thể khởi tạo yêu cầu thống kê."
            );
        }
    }

    private void completeRequest(
            @NonNull StatisticsBatch batch
    ) {
        if (!canHandleBatch(batch)) {
            return;
        }

        batch.remainingRequests--;

        if (batch.remainingRequests > 0) {

            int completed =
                    5 - batch.remainingRequests;

            text(R.id.txtAdminStatisticsLoadingMessage)
                    .setText(
                            "Đang tải dữ liệu thống kê ("
                                    + completed
                                    + "/5)..."
                    );

            return;
        }

        loading = false;

        renderStatistics(batch);

        currentBatch = null;

        updateControlAvailability();
    }

    private void renderStatistics(
            @NonNull StatisticsBatch batch
    ) {
        if (batch.branchList != null) {

            availableBranches =
                    new ArrayList<>(
                            batch.branchList
                    );

        } else {

            availableBranches =
                    Collections.emptyList();
        }

        bindFilterControls();

        if (batch.bookings == null
                || !batch.bookings.isValid()) {

            showErrorState(
                    displayMessage(
                            batch.bookingError,
                            "Không thể tải thống kê lịch hẹn."
                    )
            );

            return;
        }

        bookingStatistics = batch.bookings;

        bindBookingStatistics(batch.bookings);

        bindBarberStatistics(
                batch.barbers,
                batch.barberError
        );

        bindServiceStatistics(
                batch.services,
                batch.serviceError
        );

        bindBranchStatistics(
                batch.branches,
                batch.branchError
        );

        renderSeriesPage();

        List<String> warnings =
                collectWarnings(batch);

        bindWarnings(warnings);

        text(R.id.txtAdminStatisticsLastUpdated)
                .setText(
                        "Lần tải dữ liệu: "
                                + formatCurrentDateTime()
                );

        boolean showEmpty =
                batch.bookings.getTotalBookings() == 0
                        && barberAdapter.isEmpty()
                        && serviceAdapter.isEmpty()
                        && branchAdapter.isEmpty()
                        && warnings.isEmpty();

        if (showEmpty) {

            text(R.id.txtAdminStatisticsEmptyMessage)
                    .setText(
                            "Không có lịch hẹn hoặc dữ liệu "
                                    + "xếp hạng trong khoảng "
                                    + "thời gian đã chọn."
                    );

            setContentState(ContentState.EMPTY);

        } else {

            setContentState(ContentState.CONTENT);
        }
    }

    private void bindBookingStatistics(
            @NonNull AdminStatisticsResponse.BookingStatistics data
    ) {
        text(R.id.txtAdminStatisticsRevenue)
                .setText(
                        AdminStatisticsRankingAdapter.formatMoney(
                                data.getEstimatedRevenue()
                        )
                );

        text(R.id.txtAdminStatisticsRevenueBookingCount)
                .setText(
                        AdminStatisticsRankingAdapter
                                .formatBookingCount(
                                        data.getCompletedBookings()
                                )
                                + " hẹn hoàn thành"
                );

        setNumber(
                R.id.txtAdminStatisticsTotalBookings,
                data.getTotalBookings()
        );

        setNumber(
                R.id.txtAdminStatisticsPendingBookings,
                data.getPendingBookings()
        );

        setNumber(
                R.id.txtAdminStatisticsConfirmedBookings,
                data.getConfirmedBookings()
        );

        setNumber(
                R.id.txtAdminStatisticsInProgressBookings,
                data.getInProgressBookings()
        );

        setNumber(
                R.id.txtAdminStatisticsCompletedBookings,
                data.getCompletedBookings()
        );

        setNumber(
                R.id.txtAdminStatisticsCancelledBookings,
                data.getCancelledBookings()
        );

        text(R.id.txtAdminStatisticsCompletionRate)
                .setText(
                        AdminStatisticsRankingAdapter
                                .formatPercentage(
                                        data.getCompletionRate()
                                )
                );

        text(R.id.txtAdminStatisticsCancellationRate)
                .setText(
                        AdminStatisticsRankingAdapter
                                .formatPercentage(
                                        data.getCancellationRate()
                                )
                );

        progress(
                R.id.progressAdminStatisticsCompletionRate
        ).setProgress(
                (int) Math.round(
                        data.getCompletionRate()
                )
        );

        progress(
                R.id.progressAdminStatisticsCancellationRate
        ).setProgress(
                (int) Math.round(
                        data.getCancellationRate()
                )
        );
    }

    private void bindBarberStatistics(
            @Nullable AdminStatisticsResponse.BarberStatistics data,
            @Nullable String error
    ) {
        if (data != null && data.isValid()) {

            barberAdapter.updateBarberRankings(
                    data.getBarbers()
            );

        } else {

            barberAdapter.clearRankings();
        }

        bindRankingVisibility(
                barberAdapter,
                R.id.recyclerAdminStatisticsBarbers,
                R.id.txtAdminStatisticsBarbersEmpty,
                data == null
                        ? displayMessage(
                        error,
                        "Không thể tải thống kê Barber."
                )
                        : "Chưa có dữ liệu hiệu suất Barber."
        );
    }

    private void bindServiceStatistics(
            @Nullable AdminStatisticsRemoteRepository.ServiceStatistics data,
            @Nullable String error
    ) {
        if (data != null) {

            serviceAdapter.updateServiceRankings(
                    data.getServices()
            );

        } else {

            serviceAdapter.clearRankings();
        }

        bindRankingVisibility(
                serviceAdapter,
                R.id.recyclerAdminStatisticsServices,
                R.id.txtAdminStatisticsServicesEmpty,
                data == null
                        ? displayMessage(
                        error,
                        "Không thể tải thống kê dịch vụ."
                )
                        : "Chưa có lịch hẹn hoàn thành "
                          + "để xếp hạng dịch vụ."
        );
    }

    private void bindBranchStatistics(
            @Nullable AdminStatisticsResponse.BranchStatistics data,
            @Nullable String error
    ) {
        if (data != null && data.isValid()) {

            branchAdapter.updateBranchRankings(
                    data.getBranches()
            );

        } else {

            branchAdapter.clearRankings();
        }

        bindRankingVisibility(
                branchAdapter,
                R.id.recyclerAdminStatisticsBranches,
                R.id.txtAdminStatisticsBranchesEmpty,
                data == null
                        ? displayMessage(
                        error,
                        "Không thể tải thống kê chi nhánh."
                )
                        : "Chưa có dữ liệu thống kê chi nhánh."
        );
    }

    private void bindRankingVisibility(
            @NonNull AdminStatisticsRankingAdapter adapter,
            int recyclerId,
            int emptyId,
            @NonNull String message
    ) {
        boolean hasItems =
                !adapter.isEmpty();

        visible(
                recyclerId,
                hasItems
        );

        visible(
                emptyId,
                !hasItems
        );

        text(emptyId).setText(message);
    }

    @NonNull
    private List<String> collectWarnings(
            @NonNull StatisticsBatch batch
    ) {
        List<String> warnings =
                new ArrayList<>();

        if (batch.branchListError != null) {

            warnings.add(
                    "Không thể tải danh sách chi nhánh: "
                            + batch.branchListError
            );
        }

        if (batch.barberError != null) {

            warnings.add(
                    "Thống kê Barber chưa đầy đủ: "
                            + batch.barberError
            );
        }

        if (batch.branchError != null) {

            warnings.add(
                    "Thống kê chi nhánh chưa đầy đủ: "
                            + batch.branchError
            );
        }

        if (batch.serviceError != null) {

            warnings.add(
                    "Thống kê dịch vụ chưa đầy đủ: "
                            + batch.serviceError
            );
        }

        if (batch.barbers != null
                && !sameBookingTotals(
                batch.bookings,
                batch.barbers
        )) {

            warnings.add(
                    "Số liệu tổng hợp Barber "
                            + "chưa khớp thống kê lịch hẹn."
            );
        }

        if (batch.branches != null
                && !sameBookingTotals(
                batch.bookings,
                batch.branches
        )) {

            warnings.add(
                    "Số liệu tổng hợp chi nhánh "
                            + "chưa khớp thống kê lịch hẹn."
            );
        }

        if (batch.services != null) {

            if (!batch.services.matchesBookingStatistics(
                    batch.bookings
            )) {

                warnings.add(
                        "Tổng số lịch hoàn thành hoặc "
                                + "doanh thu của dịch vụ "
                                + "chưa khớp thống kê lịch hẹn."
                );
            }

            if (batch.services
                    .hasMissingServiceInformation()) {

                warnings.add(
                        "Có "
                                + batch.services.getMissingServiceCount()
                                + " dịch vụ chưa tìm thấy thông tin. "
                                + "Giá trị lịch hẹn vẫn được giữ "
                                + "trong kết quả thống kê."
                );
            }
        }

        return warnings;
    }

    private static boolean sameBookingTotals(
            @NonNull AdminStatisticsResponse.BookingTotals first,
            @NonNull AdminStatisticsResponse.BookingTotals second
    ) {
        if (first.getTotalBookings()
                != second.getTotalBookings()
                || first.getCompletedBookings()
                != second.getCompletedBookings()
                || first.getCancelledBookings()
                != second.getCancelledBookings()
                || first.getEstimatedRevenue()
                != second.getEstimatedRevenue()) {

            return false;
        }

        for (String status : BOOKING_STATUSES) {

            if (first.getBookingCountByStatus(status)
                    != second.getBookingCountByStatus(status)) {

                return false;
            }
        }

        return true;
    }

    private void bindWarnings(
            @NonNull List<String> warnings
    ) {
        if (warnings.isEmpty()) {

            visible(
                    R.id.cardAdminStatisticsWarning,
                    false
            );

            return;
        }

        StringBuilder message =
                new StringBuilder();

        for (String warning : warnings) {

            if (message.length() > 0) {

                message.append("\n\n");
            }

            message.append("• ")
                    .append(warning);
        }

        message.append(
                "\n\nCác nhóm thống kê được tải "
                        + "bằng những yêu cầu riêng biệt. "
                        + "Vui lòng làm mới để kiểm tra lại."
        );

        text(R.id.txtAdminStatisticsWarning)
                .setText(message.toString());

        visible(
                R.id.cardAdminStatisticsWarning,
                true
        );
    }

    private void renderSeriesPage() {

        seriesContainer.removeAllViews();

        if (bookingStatistics == null) {

            visible(
                    R.id.txtAdminStatisticsSeriesEmpty,
                    true
            );

            visible(
                    R.id.layoutAdminStatisticsSeriesPagination,
                    false
            );

            return;
        }

        String groupBy =
                bookingStatistics.getGroupBy();

        text(R.id.txtAdminStatisticsSeriesTitle)
                .setText(
                        "Thống kê lịch hẹn "
                                + findLabel(
                                groupBy,
                                GROUP_VALUES,
                                GROUP_LABELS
                        ).toLowerCase(VIETNAM_LOCALE)
                );

        List<AdminStatisticsResponse.BookingSeriesItem>
                series =
                bookingStatistics.getSeries();

        if (series.isEmpty()) {

            visible(
                    R.id.txtAdminStatisticsSeriesEmpty,
                    true
            );

            visible(
                    R.id.layoutAdminStatisticsSeriesPagination,
                    false
            );

            return;
        }

        visible(
                R.id.txtAdminStatisticsSeriesEmpty,
                false
        );

        int totalPages =
                (series.size()
                        + SERIES_PAGE_SIZE - 1)
                        / SERIES_PAGE_SIZE;

        seriesPage = Math.max(
                0,
                Math.min(
                        seriesPage,
                        totalPages - 1
                )
        );

        int startIndex =
                seriesPage * SERIES_PAGE_SIZE;

        int endIndex =
                Math.min(
                        startIndex + SERIES_PAGE_SIZE,
                        series.size()
                );

        int maxBookings = 1;

        for (AdminStatisticsResponse.BookingSeriesItem item
                : series) {

            maxBookings =
                    Math.max(
                            maxBookings,
                            item.getTotalBookings()
                    );
        }

        text(R.id.txtAdminStatisticsSeriesDescription)
                .setText(
                        "Hiển thị kỳ "
                                + (startIndex + 1)
                                + " - "
                                + endIndex
                                + " trên "
                                + series.size()
                                + " kỳ. Các thanh sử dụng "
                                + "cùng thang đo trên toàn bộ "
                                + "khoảng thời gian."
                );

        for (int index = startIndex;
             index < endIndex;
             index++) {

            addSeriesRow(
                    series.get(index),
                    groupBy,
                    maxBookings,
                    index == endIndex - 1
            );
        }

        visible(
                R.id.layoutAdminStatisticsSeriesPagination,
                totalPages > 1
        );

        text(R.id.txtAdminStatisticsSeriesPage)
                .setText(
                        (seriesPage + 1)
                                + "/"
                                + totalPages
                );

        view(R.id.btnAdminStatisticsSeriesPrevious)
                .setEnabled(
                        !loading && seriesPage > 0
                );

        view(R.id.btnAdminStatisticsSeriesNext)
                .setEnabled(
                        !loading
                                && seriesPage < totalPages - 1
                );
    }

    private void changeSeriesPage(
            int direction
    ) {
        if (loading
                || bookingStatistics == null
                || !ensureAdminSession()) {

            return;
        }

        int totalPages =
                (bookingStatistics.getSeries().size()
                        + SERIES_PAGE_SIZE - 1)
                        / SERIES_PAGE_SIZE;

        int nextPage =
                seriesPage + direction;

        if (nextPage < 0
                || nextPage >= totalPages) {

            return;
        }

        seriesPage = nextPage;

        renderSeriesPage();
    }

    private void addSeriesRow(
            @NonNull AdminStatisticsResponse.BookingSeriesItem item,
            @NonNull String groupBy,
            int maxBookings,
            boolean lastItem
    ) {
        LinearLayout row =
                new LinearLayout(this);

        row.setOrientation(
                LinearLayout.VERTICAL
        );

        row.setPadding(
                0,
                dp(8),
                0,
                dp(8)
        );

        row.setLayoutParams(
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                )
        );

        String periodLabel =
                formatSeriesPeriod(
                        item.getPeriod(),
                        groupBy
                );

        TextView title =
                createSeriesText(
                        periodLabel,
                        14,
                        R.color.text_primary,
                        true
                );

        row.addView(title);

        addSeriesBar(
                row,
                "Tổng lịch hẹn",
                item.getTotalBookings(),
                maxBookings,
                R.color.primary
        );

        addSeriesBar(
                row,
                "Hoàn thành",
                item.getCompletedBookings(),
                maxBookings,
                R.color.status_completed
        );

        TextView revenue =
                createSeriesText(
                        "Doanh thu ước tính: "
                                + AdminStatisticsRankingAdapter
                                .formatMoney(
                                        item.getEstimatedRevenue()
                                ),
                        12,
                        R.color.primary_dark,
                        true
                );

        LinearLayout.LayoutParams revenueParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        revenueParams.topMargin = dp(10);

        row.addView(
                revenue,
                revenueParams
        );

        TextView statuses =
                createSeriesText(
                        "Chờ: "
                                + formatNumber(
                                item.getPendingBookings()
                        )
                                + " · Xác nhận: "
                                + formatNumber(
                                item.getConfirmedBookings()
                        )
                                + " · Đang làm: "
                                + formatNumber(
                                item.getInProgressBookings()
                        )
                                + " · Hủy: "
                                + formatNumber(
                                item.getCancelledBookings()
                        ),
                        11,
                        R.color.text_secondary,
                        false
                );

        LinearLayout.LayoutParams statusParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        statusParams.topMargin = dp(5);

        row.addView(
                statuses,
                statusParams
        );

        seriesContainer.addView(row);

        if (!lastItem) {

            View divider = new View(this);

            divider.setBackgroundColor(
                    color(R.color.border_default)
            );

            LinearLayout.LayoutParams dividerParams =
                    new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            dp(1)
                    );

            dividerParams.topMargin = dp(8);

            dividerParams.bottomMargin = dp(8);

            seriesContainer.addView(
                    divider,
                    dividerParams
            );
        }
    }

    private void addSeriesBar(
            @NonNull LinearLayout parent,
            @NonNull String label,
            int value,
            int max,
            int colorResource
    ) {
        LinearLayout labels =
                new LinearLayout(this);

        labels.setOrientation(
                LinearLayout.HORIZONTAL
        );

        LinearLayout.LayoutParams labelsParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        labelsParams.topMargin = dp(8);

        TextView name =
                createSeriesText(
                        label,
                        11,
                        R.color.text_secondary,
                        false
                );

        labels.addView(
                name,
                new LinearLayout.LayoutParams(
                        0,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        1f
                )
        );

        TextView count =
                createSeriesText(
                        formatNumber(value),
                        12,
                        colorResource,
                        true
                );

        labels.addView(
                count,
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                )
        );

        parent.addView(
                labels,
                labelsParams
        );

        ProgressBar bar =
                new ProgressBar(
                        this,
                        null,
                        android.R.attr.progressBarStyleHorizontal
                );

        bar.setIndeterminate(false);

        bar.setMax(
                Math.max(1, max)
        );

        bar.setProgress(
                Math.max(
                        0,
                        Math.min(value, max)
                )
        );

        bar.setProgressTintList(
                ColorStateList.valueOf(
                        color(colorResource)
                )
        );

        bar.setProgressBackgroundTintList(
                ColorStateList.valueOf(
                        color(R.color.border_default)
                )
        );

        bar.setContentDescription(
                label + ": "
                        + formatNumber(value)
                        + " lịch"
        );

        LinearLayout.LayoutParams barParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        dp(8)
                );

        barParams.topMargin = dp(4);

        parent.addView(
                bar,
                barParams
        );
    }

    @NonNull
    private TextView createSeriesText(
            @NonNull String value,
            float size,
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

        if (bold) {

            textView.setTypeface(
                    textView.getTypeface(),
                    android.graphics.Typeface.BOLD
            );
        }

        return textView;
    }

    private void clearStatisticsViews() {

        barberAdapter.clearRankings();

        serviceAdapter.clearRankings();

        branchAdapter.clearRankings();

        seriesContainer.removeAllViews();

        visible(
                R.id.cardAdminStatisticsWarning,
                false
        );

        visible(
                R.id.layoutAdminStatisticsSeriesPagination,
                false
        );

        visible(
                R.id.recyclerAdminStatisticsBarbers,
                false
        );

        visible(
                R.id.recyclerAdminStatisticsServices,
                false
        );

        visible(
                R.id.recyclerAdminStatisticsBranches,
                false
        );
    }

    private void setContentState(
            @NonNull ContentState state
    ) {
        visible(
                R.id.scrollAdminStatisticsContent,
                state == ContentState.CONTENT
        );

        visible(
                R.id.layoutAdminStatisticsLoading,
                state == ContentState.LOADING
        );

        visible(
                R.id.layoutAdminStatisticsEmpty,
                state == ContentState.EMPTY
        );

        visible(
                R.id.layoutAdminStatisticsError,
                state == ContentState.ERROR
        );

        visible(
                R.id.progressAdminStatisticsHeader,
                state == ContentState.LOADING
        );
    }

    private void showErrorState(
            @Nullable String message
    ) {
        loading = false;

        text(R.id.txtAdminStatisticsErrorMessage)
                .setText(
                        displayMessage(
                                message,
                                "Không thể tải dữ liệu thống kê."
                        )
                );

        setContentState(ContentState.ERROR);

        updateControlAvailability();
    }

    private void updateControlAvailability() {

        if (!initialized) {
            return;
        }

        boolean enabled =
                !loading
                        && isActivityActive()
                        && hasValidAdminSession();

        actPeriod.setEnabled(enabled);

        actBranch.setEnabled(enabled);

        actGroupBy.setEnabled(enabled);

        view(R.id.tilAdminStatisticsPeriod)
                .setEnabled(enabled);

        view(R.id.tilAdminStatisticsBranch)
                .setEnabled(enabled);

        view(R.id.tilAdminStatisticsGroupBy)
                .setEnabled(enabled);

        view(R.id.btnAdminStatisticsApplyFilters)
                .setEnabled(enabled);

        view(R.id.btnAdminStatisticsResetFilters)
                .setEnabled(enabled);

        view(R.id.btnAdminStatisticsFromDate)
                .setEnabled(enabled);

        view(R.id.btnAdminStatisticsToDate)
                .setEnabled(enabled);

        view(R.id.btnAdminStatisticsRefresh)
                .setEnabled(enabled);

        view(R.id.btnAdminStatisticsEmptyRefresh)
                .setEnabled(enabled);

        view(R.id.btnAdminStatisticsRetry)
                .setEnabled(enabled);

        if (!enabled) {

            actPeriod.dismissDropDown();

            actBranch.dismissDropDown();

            actGroupBy.dismissDropDown();

            view(R.id.btnAdminStatisticsSeriesPrevious)
                    .setEnabled(false);

            view(R.id.btnAdminStatisticsSeriesNext)
                    .setEnabled(false);
        }
    }

    private boolean canHandleBatch(
            @NonNull StatisticsBatch batch
    ) {
        return initialized
                && isActivityActive()
                && loading
                && currentBatch == batch
                && requestVersion == batch.version
                && ensureAdminSession();
    }

    private boolean hasValidAdminSession() {

        return sessionManager != null
                && screenSession != null
                && screenSession.isAuthenticated()
                && SessionManager.ROLE_ADMIN.equals(
                screenSession.getUserRole()
        )
                && AdminStatisticsRemoteRepository.isValidUuid(
                screenSession.getUserId()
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

        if (!isActivityActive()) {

            return false;
        }

        ++requestVersion;

        currentBatch = null;

        bookingStatistics = null;

        loading = false;

        if (sessionManager != null
                && sessionManager.hasAuthenticatedSession()) {

            Toast.makeText(
                    this,
                    "Phiên tài khoản đã thay đổi "
                            + "hoặc không có quyền ADMIN.",
                    Toast.LENGTH_SHORT
            ).show();

            finish();

            return false;
        }

        if (sessionManager != null
                && screenSession != null) {

            sessionManager.logoutIfCurrent(
                    screenSession
            );
        }

        openLogin();

        return false;
    }

    private void openLogin() {

        if (!isActivityActive()) {

            return;
        }

        if (sessionManager != null
                && sessionManager.hasAuthenticatedSession()) {

            finish();

            return;
        }

        redirectingToLogin = true;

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

    private boolean isActivityActive() {

        return !isFinishing()
                && !isDestroyed()
                && !redirectingToLogin;
    }

    private static boolean containsValue(
            @NonNull String[] values,
            @Nullable String value
    ) {
        for (String item : values) {

            if (item.equals(value)) {

                return true;
            }
        }

        return false;
    }

    @NonNull
    private static String findLabel(
            @Nullable String value,
            @NonNull String[] values,
            @NonNull String[] labels
    ) {
        for (int index = 0;
             index < values.length;
             index++) {

            if (values[index].equals(value)) {

                return labels[index];
            }
        }

        return "Chưa xác định";
    }

    private static boolean sameBranchId(
            @Nullable String first,
            @Nullable String second
    ) {
        return AdminStatisticsResponse.sameOptionalId(
                first,
                second
        );
    }

    @NonNull
    private static String formatDate(
            @Nullable String value
    ) {
        Long timestamp =
                AdminStatisticsResponse.parseDate(value);

        if (timestamp == null) {

            return "Chưa chọn ngày";
        }

        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        "dd/MM/yyyy",
                        VIETNAM_LOCALE
                );

        formatter.setTimeZone(
                UTC_TIME_ZONE
        );

        return formatter.format(
                new Date(timestamp)
        );
    }

    @NonNull
    private static String formatSeriesPeriod(
            @NonNull String period,
            @NonNull String groupBy
    ) {
        if (AdminStatisticsRemoteRepository
                .GROUP_BY_MONTH.equals(groupBy)) {

            if (period.length() == 7) {

                return "Tháng "
                        + period.substring(5, 7)
                        + "/"
                        + period.substring(0, 4);
            }

            return period;
        }

        if (AdminStatisticsRemoteRepository
                .GROUP_BY_WEEK.equals(groupBy)) {

            return "Tuần từ "
                    + formatDate(period);
        }

        return formatDate(period);
    }

    @NonNull
    private static String formatCurrentDateTime() {

        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        "dd/MM/yyyy HH:mm:ss",
                        VIETNAM_LOCALE
                );

        formatter.setTimeZone(
                VIETNAM_TIME_ZONE
        );

        return formatter.format(
                new Date()
        );
    }

    @NonNull
    private static String formatNumber(
            long value
    ) {
        return AdminStatisticsRankingAdapter
                .formatNumber(value);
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
    private static String displayMessage(
            @Nullable String value,
            @NonNull String fallback
    ) {
        String normalized =
                safeText(value);

        return normalized.isEmpty()
                ? fallback
                : normalized;
    }

    private void setNumber(
            int id,
            long value
    ) {
        text(id).setText(
                formatNumber(value)
        );
    }

    private View view(int id) {

        return findViewById(id);
    }

    private TextView text(int id) {

        return findViewById(id);
    }

    private ProgressBar progress(int id) {

        return findViewById(id);
    }

    private void visible(
            int id,
            boolean show
    ) {
        view(id).setVisibility(
                show
                        ? View.VISIBLE
                        : View.GONE
        );
    }

    private int color(
            int colorResource
    ) {
        return ContextCompat.getColor(
                this,
                colorResource
        );
    }

    private int dp(float value) {

        return Math.round(
                value * getResources()
                        .getDisplayMetrics()
                        .density
        );
    }

    @Override
    protected void onSaveInstanceState(
            @NonNull Bundle outState
    ) {
        super.onSaveInstanceState(outState);

        if (!initialized
                || !hasValidAdminSession()) {

            return;
        }

        outState.putString(
                STATE_GENERATION,
                screenSession.getGeneration()
        );

        outState.putBundle(
                STATE_APPLIED,
                appliedFilters.toBundle()
        );

        outState.putBundle(
                STATE_DRAFT,
                draftFilters.toBundle()
        );

        outState.putInt(
                STATE_PAGE,
                seriesPage
        );

        outState.putBoolean(
                STATE_FILTERS_EXPANDED,
                filtersExpanded
        );
    }

    @Override
    protected void onDestroy() {

        initialized = false;

        ++requestVersion;

        loading = false;

        currentBatch = null;

        bookingStatistics = null;

        if (activeDatePicker != null) {

            activeDatePicker.dismiss();

            activeDatePicker = null;
        }

        super.onDestroy();
    }
}