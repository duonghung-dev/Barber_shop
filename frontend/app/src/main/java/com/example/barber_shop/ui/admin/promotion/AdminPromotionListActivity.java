package com.example.barber_shop.ui.admin.promotion;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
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
import com.example.barber_shop.data.remote.dto.response.PromotionResponse;
import com.example.barber_shop.data.repository.AdminPromotionRemoteRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public final class AdminPromotionListActivity
        extends AppCompatActivity {

    public static final String EXTRA_PROMOTION_ID =
            "extra_admin_promotion_id";

    public static final String EXTRA_MODE =
            "extra_admin_promotion_mode";

    public static final String MODE_CREATE = "CREATE";

    public static final String MODE_EDIT = "EDIT";

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private static final String STATE_SESSION =
            "admin_promotion_session";

    private static final String STATE_APPLIED_SEARCH =
            "admin_promotion_applied_search";

    private static final String STATE_APPLIED_TYPE =
            "admin_promotion_applied_type";

    private static final String STATE_APPLIED_STATUS =
            "admin_promotion_applied_status";

    private static final String STATE_DRAFT_SEARCH =
            "admin_promotion_draft_search";

    private static final String STATE_DRAFT_TYPE =
            "admin_promotion_draft_type";

    private static final String STATE_DRAFT_STATUS =
            "admin_promotion_draft_status";

    private static final String STATE_FILTERS_EXPANDED =
            "admin_promotion_filters_expanded";

    private static final String[] TYPE_LABELS = {
            "Tất cả loại",
            "Ưu đãi ngày sinh nhật",
            "Ưu đãi tháng sinh",
            "Ưu đãi theo mùa"
    };

    private static final String[] TYPE_VALUES = {
            AdminPromotionRemoteRepository.TYPE_ALL,
            AdminPromotionRemoteRepository.TYPE_BIRTHDAY_DAY,
            AdminPromotionRemoteRepository.TYPE_BIRTH_MONTH,
            AdminPromotionRemoteRepository.TYPE_SEASONAL
    };

    private static final String[] STATUS_LABELS = {
            "Tất cả trạng thái",
            "Đang kích hoạt",
            "Ngừng kích hoạt"
    };

    private static final String[] STATUS_VALUES = {
            AdminPromotionRemoteRepository.STATUS_ALL,
            AdminPromotionRemoteRepository.STATUS_ACTIVE,
            AdminPromotionRemoteRepository.STATUS_INACTIVE
    };

    private SessionManager sessionManager;

    private SessionManager.SessionSnapshot screenSession;

    private TextInputLayout tilSearch;

    private TextInputEditText edtSearch;

    private MaterialAutoCompleteTextView actTypeFilter;

    private MaterialAutoCompleteTextView actStatusFilter;

    private RecyclerView recyclerPromotions;

    private AdminPromotionAdapter promotionAdapter;

    private String appliedSearch = "";

    private String appliedType =
            AdminPromotionRemoteRepository.TYPE_ALL;

    private String appliedStatus =
            AdminPromotionRemoteRepository.STATUS_ALL;

    private String draftType =
            AdminPromotionRemoteRepository.TYPE_ALL;

    private String draftStatus =
            AdminPromotionRemoteRepository.STATUS_ALL;

    private boolean initialized = false;

    private boolean screenActive = false;

    private boolean loading = false;

    private boolean navigationPending = false;

    private boolean bindingFilters = false;

    private boolean filtersExpanded = false;

    private boolean redirectingToLogin = false;

    private int requestVersion = 0;

    private ContentState contentState =
            ContentState.LOADING;

    private enum ContentState {

        LOADING,
        CONTENT,
        EMPTY,
        ERROR
    }

    @Override
    protected void onCreate(
            @Nullable Bundle savedInstanceState
    ) {
        super.onCreate(savedInstanceState);

        sessionManager =
                new SessionManager(this);

        screenSession =
                sessionManager.getSessionSnapshot();

        if (!ensureAdminSession()) {

            return;
        }

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_admin_promotion_list
        );

        setupWindowInsets();

        initViews();

        setupRecyclerView();

        setupFilterDropdowns();

        restoreFilters(savedInstanceState);

        bindFilterControls();

        setupListeners();

        initialized = true;

        setFiltersExpanded(filtersExpanded);

        updateAppliedFilterDescription();

        updateControlAvailability();
    }

    @Override
    protected void onResume() {

        super.onResume();

        if (!initialized
                || !isActivityActive()
                || !ensureAdminSession()) {

            return;
        }

        screenActive = true;

        navigationPending = false;

        loadPromotions();
    }

    @Override
    protected void onPause() {

        screenActive = false;

        loading = false;

        ++requestVersion;

        if (initialized) {

            promotionAdapter.setInteractionEnabled(false);

            updateControlAvailability();
        }

        super.onPause();
    }

    private void setupWindowInsets() {

        View root =
                view(R.id.adminPromotionListRoot);

        int initialLeft =
                root.getPaddingLeft();

        int initialTop =
                root.getPaddingTop();

        int initialRight =
                root.getPaddingRight();

        int initialBottom =
                root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (v, windowInsets) -> {

                    Insets systemBars =
                            windowInsets.getInsets(
                                    WindowInsetsCompat.Type
                                            .systemBars()
                            );

                    Insets keyboardInsets =
                            windowInsets.getInsets(
                                    WindowInsetsCompat.Type
                                            .ime()
                            );

                    v.setPadding(
                            initialLeft + systemBars.left,
                            initialTop + systemBars.top,
                            initialRight + systemBars.right,
                            initialBottom + Math.max(
                                    systemBars.bottom,
                                    keyboardInsets.bottom
                            )
                    );

                    return windowInsets;
                }
        );

        ViewCompat.requestApplyInsets(root);
    }

    private void initViews() {

        tilSearch = findViewById(
                R.id.tilAdminPromotionSearch
        );

        edtSearch = findViewById(
                R.id.edtAdminPromotionSearch
        );

        actTypeFilter = findViewById(
                R.id.actAdminPromotionTypeFilter
        );

        actStatusFilter = findViewById(
                R.id.actAdminPromotionStatusFilter
        );

        recyclerPromotions = findViewById(
                R.id.recyclerAdminPromotions
        );

        edtSearch.setSaveEnabled(false);

        actTypeFilter.setSaveEnabled(false);

        actStatusFilter.setSaveEnabled(false);

        tilSearch.setSaveEnabled(false);

        view(R.id.tilAdminPromotionTypeFilter)
                .setSaveEnabled(false);

        view(R.id.tilAdminPromotionStatusFilter)
                .setSaveEnabled(false);
    }

    private void setupRecyclerView() {

        promotionAdapter =
                new AdminPromotionAdapter(
                        promotion -> openPromotionDetail(
                                promotion.getId()
                        )
                );

        recyclerPromotions.setLayoutManager(
                new LinearLayoutManager(this)
        );

        recyclerPromotions.setHasFixedSize(false);

        recyclerPromotions.setAdapter(
                promotionAdapter
        );

        promotionAdapter.setInteractionEnabled(false);
    }

    private void setupFilterDropdowns() {

        ArrayAdapter<String> typeAdapter =
                new ArrayAdapter<>(
                        this,
                        android.R.layout
                                .simple_dropdown_item_1line,
                        TYPE_LABELS
                );

        ArrayAdapter<String> statusAdapter =
                new ArrayAdapter<>(
                        this,
                        android.R.layout
                                .simple_dropdown_item_1line,
                        STATUS_LABELS
                );

        actTypeFilter.setAdapter(typeAdapter);

        actStatusFilter.setAdapter(statusAdapter);

        actTypeFilter.setKeyListener(null);

        actStatusFilter.setKeyListener(null);

        actTypeFilter.setOnClickListener(
                v -> {

                    if (canUseControls()) {

                        actTypeFilter.showDropDown();
                    }
                }
        );

        actStatusFilter.setOnClickListener(
                v -> {

                    if (canUseControls()) {

                        actStatusFilter.showDropDown();
                    }
                }
        );

        actTypeFilter.setOnItemClickListener(
                (parent, selectedView, position, id) -> {

                    if (bindingFilters
                            || !canUseControls()
                            || position < 0
                            || position >= TYPE_VALUES.length) {

                        return;
                    }

                    draftType =
                            TYPE_VALUES[position];
                }
        );

        actStatusFilter.setOnItemClickListener(
                (parent, selectedView, position, id) -> {

                    if (bindingFilters
                            || !canUseControls()
                            || position < 0
                            || position >= STATUS_VALUES.length) {

                        return;
                    }

                    draftStatus =
                            STATUS_VALUES[position];
                }
        );
    }

    private void setupListeners() {

        MaterialToolbar toolbar =
                findViewById(
                        R.id.toolbarAdminPromotionList
                );

        toolbar.setNavigationOnClickListener(
                v -> finish()
        );

        view(R.id.btnAdminPromotionToggleFilters)
                .setOnClickListener(
                        v -> {

                            if (!canUseControls()) {

                                return;
                            }

                            hideKeyboard();

                            setFiltersExpanded(
                                    !filtersExpanded
                            );
                        }
                );

        view(R.id.btnAdminPromotionSearch)
                .setOnClickListener(
                        v -> applyFilters()
                );

        view(R.id.btnAdminPromotionApplyFilters)
                .setOnClickListener(
                        v -> applyFilters()
                );

        view(R.id.btnAdminPromotionResetFilters)
                .setOnClickListener(
                        v -> resetFilters()
                );

        view(R.id.btnAdminPromotionEmptyReset)
                .setOnClickListener(
                        v -> resetFilters()
                );

        view(R.id.btnAdminPromotionRefresh)
                .setOnClickListener(
                        v -> refreshPromotions()
                );

        view(R.id.btnAdminPromotionRetry)
                .setOnClickListener(
                        v -> refreshPromotions()
                );

        view(R.id.btnAdminPromotionAdd)
                .setOnClickListener(
                        v -> openCreatePromotion()
                );

        edtSearch.setOnEditorActionListener(
                (textView, actionId, event) -> {

                    boolean searchAction =
                            actionId == EditorInfo.IME_ACTION_SEARCH;

                    boolean enterAction =
                            event != null
                                    && event.getKeyCode()
                                    == KeyEvent.KEYCODE_ENTER
                                    && event.getAction()
                                    == KeyEvent.ACTION_UP;

                    if (searchAction || enterAction) {

                        applyFilters();

                        return true;
                    }

                    return false;
                }
        );
    }

    private void restoreFilters(
            @Nullable Bundle savedState
    ) {
        if (savedState == null
                || screenSession == null
                || !Objects.equals(
                screenSession.getGeneration(),
                savedState.getString(
                        STATE_SESSION
                )
        )) {

            return;
        }

        appliedSearch =
                normalizeSearch(
                        savedState.getString(
                                STATE_APPLIED_SEARCH,
                                ""
                        )
                );

        appliedType =
                normalizeFilter(
                        savedState.getString(
                                STATE_APPLIED_TYPE
                        ),
                        TYPE_VALUES,
                        AdminPromotionRemoteRepository.TYPE_ALL
                );

        appliedStatus =
                normalizeFilter(
                        savedState.getString(
                                STATE_APPLIED_STATUS
                        ),
                        STATUS_VALUES,
                        AdminPromotionRemoteRepository.STATUS_ALL
                );

        draftType =
                normalizeFilter(
                        savedState.getString(
                                STATE_DRAFT_TYPE
                        ),
                        TYPE_VALUES,
                        appliedType
                );

        draftStatus =
                normalizeFilter(
                        savedState.getString(
                                STATE_DRAFT_STATUS
                        ),
                        STATUS_VALUES,
                        appliedStatus
                );

        String restoredSearch =
                savedState.getString(
                        STATE_DRAFT_SEARCH,
                        appliedSearch
                );

        edtSearch.setText(
                restoredSearch
        );

        filtersExpanded =
                savedState.getBoolean(
                        STATE_FILTERS_EXPANDED,
                        false
                );
    }

    private void bindFilterControls() {

        bindingFilters = true;

        actTypeFilter.setText(
                findLabel(
                        draftType,
                        TYPE_VALUES,
                        TYPE_LABELS
                ),
                false
        );

        actStatusFilter.setText(
                findLabel(
                        draftStatus,
                        STATUS_VALUES,
                        STATUS_LABELS
                ),
                false
        );

        bindingFilters = false;
    }

    private void setFiltersExpanded(
            boolean expanded
    ) {
        filtersExpanded = expanded;

        visible(
                R.id.cardAdminPromotionFilters,
                expanded
        );

        text(R.id.btnAdminPromotionToggleFilters)
                .setText(
                        expanded
                                ? "Thu gọn"
                                : "Bộ lọc"
                );

        if (!expanded) {

            actTypeFilter.dismissDropDown();

            actStatusFilter.dismissDropDown();
        }
    }

    private void applyFilters() {

        if (!canUseControls()
                || !ensureAdminSession()) {

            return;
        }

        String search =
                normalizeSearch(
                        getSearchInput()
                );

        if (search.indexOf('\0') >= 0) {

            tilSearch.setError(
                    "Nội dung tìm kiếm không hợp lệ."
            );

            return;
        }

        if (!AdminPromotionRemoteRepository
                .TYPE_ALL.equals(draftType)
                && !AdminPromotionRemoteRepository
                .isValidPromotionType(draftType)) {

            showMessage(
                    "Loại khuyến mãi không hợp lệ."
            );

            return;
        }

        if (!AdminPromotionRemoteRepository
                .STATUS_ALL.equals(draftStatus)
                && !AdminPromotionRemoteRepository
                .isValidStatus(draftStatus)) {

            showMessage(
                    "Trạng thái khuyến mãi không hợp lệ."
            );

            return;
        }

        tilSearch.setError(null);

        appliedSearch = search;

        appliedType = draftType;

        appliedStatus = draftStatus;

        edtSearch.setText(appliedSearch);

        hideKeyboard();

        edtSearch.clearFocus();

        setFiltersExpanded(false);

        updateAppliedFilterDescription();

        loadPromotions();
    }

    private void resetFilters() {

        if (!canUseControls()
                || !ensureAdminSession()) {

            return;
        }

        appliedSearch = "";

        appliedType =
                AdminPromotionRemoteRepository.TYPE_ALL;

        appliedStatus =
                AdminPromotionRemoteRepository.STATUS_ALL;

        draftType = appliedType;

        draftStatus = appliedStatus;

        edtSearch.setText("");

        tilSearch.setError(null);

        bindFilterControls();

        hideKeyboard();

        edtSearch.clearFocus();

        setFiltersExpanded(false);

        updateAppliedFilterDescription();

        loadPromotions();
    }

    private void refreshPromotions() {

        if (!canUseControls()
                || !ensureAdminSession()) {

            return;
        }

        hideKeyboard();

        edtSearch.clearFocus();

        loadPromotions();
    }

    private void updateAppliedFilterDescription() {

        StringBuilder description =
                new StringBuilder();

        if (!appliedSearch.isEmpty()) {

            description.append(
                    "Từ khóa: "
            ).append(
                    appliedSearch
            );
        }

        if (!AdminPromotionRemoteRepository
                .TYPE_ALL.equals(appliedType)) {

            appendFilterDescription(
                    description,
                    findLabel(
                            appliedType,
                            TYPE_VALUES,
                            TYPE_LABELS
                    )
            );
        }

        if (!AdminPromotionRemoteRepository
                .STATUS_ALL.equals(appliedStatus)) {

            appendFilterDescription(
                    description,
                    findLabel(
                            appliedStatus,
                            STATUS_VALUES,
                            STATUS_LABELS
                    )
            );
        }

        boolean hasFilters =
                description.length() > 0;

        text(R.id.txtAdminPromotionAppliedFilters)
                .setText(
                        hasFilters
                                ? "Đang lọc: " + description
                                : ""
                );

        visible(
                R.id.txtAdminPromotionAppliedFilters,
                hasFilters
        );
    }

    private static void appendFilterDescription(
            @NonNull StringBuilder builder,
            @NonNull String value
    ) {
        if (builder.length() > 0) {

            builder.append(" · ");
        }

        builder.append(value);
    }

    private void loadPromotions() {

        if (!initialized
                || !screenActive
                || !isActivityActive()
                || loading
                || navigationPending
                || !ensureAdminSession()) {

            return;
        }

        loading = true;

        final int currentVersion =
                ++requestVersion;

        final String requestSearch =
                appliedSearch;

        final String requestType =
                appliedType;

        final String requestStatus =
                appliedStatus;

        promotionAdapter.setInteractionEnabled(false);

        clearStatistics();

        setContentState(
                ContentState.LOADING
        );

        text(R.id.txtAdminPromotionResultCount)
                .setText(
                        "Đang tải danh sách..."
                );

        text(R.id.txtAdminPromotionLoadingMessage)
                .setText(
                        "Đang tải danh sách khuyến mãi..."
                );

        updateAppliedFilterDescription();

        updateControlAvailability();

        try {

            AdminPromotionRemoteRepository.getPromotions(
                    getApplicationContext(),
                    requestSearch,
                    requestType,
                    requestStatus,
                    new AdminPromotionRemoteRepository
                            .ResultCallback<List<PromotionResponse>>() {

                        @Override
                        public void onSuccess(
                                @NonNull List<PromotionResponse> promotions
                        ) {
                            runOnUiThread(
                                    () -> handleLoadSuccess(
                                            currentVersion,
                                            promotions
                                    )
                            );
                        }

                        @Override
                        public void onError(
                                @NonNull String message
                        ) {
                            runOnUiThread(
                                    () -> handleLoadError(
                                            currentVersion,
                                            message
                                    )
                            );
                        }
                    }
            );

        } catch (RuntimeException exception) {

            handleLoadError(
                    currentVersion,
                    "Không thể khởi tạo yêu cầu "
                            + "tải danh sách khuyến mãi."
            );
        }
    }

    private void handleLoadSuccess(
            int version,
            @NonNull List<PromotionResponse> promotions
    ) {
        if (!canHandleResponse(version)) {

            return;
        }

        if (!AdminPromotionRemoteRepository
                .isValidPromotionList(promotions)) {

            handleLoadError(
                    version,
                    "Dữ liệu khuyến mãi từ Backend "
                            + "không hợp lệ."
            );

            return;
        }

        for (PromotionResponse promotion : promotions) {

            if (!AdminPromotionRemoteRepository
                    .TYPE_ALL.equals(appliedType)
                    && !appliedType.equals(
                    promotion.getPromotionType()
            )) {

                handleLoadError(
                        version,
                        "Dữ liệu trả về không khớp "
                                + "bộ lọc loại khuyến mãi."
                );

                return;
            }

            if (!AdminPromotionRemoteRepository
                    .STATUS_ALL.equals(appliedStatus)
                    && !appliedStatus.equals(
                    promotion.getStatus()
            )) {

                handleLoadError(
                        version,
                        "Dữ liệu trả về không khớp "
                                + "bộ lọc trạng thái."
                );

                return;
            }
        }

        try {

            promotionAdapter.updatePromotions(
                    promotions,
                    () -> {

                        if (!canHandleResponse(version)) {

                            return;
                        }

                        loading = false;

                        updateStatistics(promotions);

                        promotionAdapter
                                .refreshEffectiveStatuses();

                        if (promotions.isEmpty()) {

                            showEmptyState();

                        } else {

                            setContentState(
                                    ContentState.CONTENT
                            );
                        }

                        updateControlAvailability();
                    }
            );

        } catch (RuntimeException exception) {

            handleLoadError(
                    version,
                    "Không thể hiển thị "
                            + "danh sách khuyến mãi."
            );
        }
    }

    private void handleLoadError(
            int version,
            @Nullable String message
    ) {
        if (!canHandleResponse(version)) {

            return;
        }

        loading = false;

        ++requestVersion;

        promotionAdapter.setInteractionEnabled(false);

        promotionAdapter.clearPromotions();

        clearStatistics();

        text(R.id.txtAdminPromotionResultCount)
                .setText(
                        "Không thể tải danh sách"
                );

        text(R.id.txtAdminPromotionErrorMessage)
                .setText(
                        displayMessage(
                                message,
                                "Không thể tải dữ liệu "
                                        + "khuyến mãi từ hệ thống."
                        )
                );

        setContentState(
                ContentState.ERROR
        );

        updateControlAvailability();
    }

    private void updateStatistics(
            @NonNull List<PromotionResponse> promotions
    ) {
        int totalCount =
                promotions.size();

        int activeCount = 0;

        int inactiveCount = 0;

        for (PromotionResponse promotion : promotions) {

            if (PromotionResponse.STATUS_ACTIVE.equals(
                    promotion.getStatus()
            )) {

                activeCount++;

            } else if (PromotionResponse.STATUS_INACTIVE.equals(
                    promotion.getStatus()
            )) {

                inactiveCount++;
            }
        }

        text(R.id.txtAdminPromotionTotalCount)
                .setText(
                        formatNumber(totalCount)
                );

        text(R.id.txtAdminPromotionActiveCount)
                .setText(
                        formatNumber(activeCount)
                );

        text(R.id.txtAdminPromotionInactiveCount)
                .setText(
                        formatNumber(inactiveCount)
                );

        text(R.id.txtAdminPromotionResultCount)
                .setText(
                        "Tìm thấy "
                                + formatNumber(totalCount)
                                + " khuyến mãi"
                );
    }

    private void clearStatistics() {

        text(R.id.txtAdminPromotionTotalCount)
                .setText("—");

        text(R.id.txtAdminPromotionActiveCount)
                .setText("—");

        text(R.id.txtAdminPromotionInactiveCount)
                .setText("—");
    }

    private void showEmptyState() {

        boolean hasFilters =
                hasAppliedFilters();

        text(R.id.txtAdminPromotionEmptyTitle)
                .setText(
                        hasFilters
                                ? "Không tìm thấy khuyến mãi"
                                : "Chưa có khuyến mãi"
                );

        text(R.id.txtAdminPromotionEmptyMessage)
                .setText(
                        hasFilters
                                ? "Hãy thay đổi từ khóa "
                                  + "hoặc bộ lọc "
                                  + "để tìm kiếm lại."
                                : "Hiện chưa có chương trình "
                                  + "khuyến mãi trên hệ thống. "
                                  + "Bạn có thể tạo "
                                  + "khuyến mãi theo mùa."
                );

        visible(
                R.id.btnAdminPromotionEmptyReset,
                hasFilters
        );

        setContentState(
                ContentState.EMPTY
        );
    }

    private void setContentState(
            @NonNull ContentState state
    ) {
        contentState = state;

        visible(
                R.id.recyclerAdminPromotions,
                state == ContentState.CONTENT
        );

        visible(
                R.id.layoutAdminPromotionLoading,
                state == ContentState.LOADING
        );

        visible(
                R.id.layoutAdminPromotionEmpty,
                state == ContentState.EMPTY
        );

        visible(
                R.id.layoutAdminPromotionError,
                state == ContentState.ERROR
        );

        visible(
                R.id.progressAdminPromotionHeader,
                state == ContentState.LOADING
        );
    }

    private boolean hasAppliedFilters() {

        return !appliedSearch.isEmpty()
                || !AdminPromotionRemoteRepository
                .TYPE_ALL.equals(appliedType)
                || !AdminPromotionRemoteRepository
                .STATUS_ALL.equals(appliedStatus);
    }

    private void updateControlAvailability() {

        if (!initialized) {

            return;
        }

        boolean enabled =
                canUseControls();

        boolean canOpenDetail =
                enabled
                        && contentState
                        == ContentState.CONTENT;

        boolean canCreate =
                enabled
                        && (contentState
                        == ContentState.CONTENT
                        || contentState
                        == ContentState.EMPTY);

        edtSearch.setEnabled(enabled);

        tilSearch.setEnabled(enabled);

        actTypeFilter.setEnabled(enabled);

        actStatusFilter.setEnabled(enabled);

        view(R.id.tilAdminPromotionTypeFilter)
                .setEnabled(enabled);

        view(R.id.tilAdminPromotionStatusFilter)
                .setEnabled(enabled);

        view(R.id.btnAdminPromotionSearch)
                .setEnabled(enabled);

        view(R.id.btnAdminPromotionToggleFilters)
                .setEnabled(enabled);

        view(R.id.btnAdminPromotionResetFilters)
                .setEnabled(enabled);

        view(R.id.btnAdminPromotionApplyFilters)
                .setEnabled(enabled);

        view(R.id.btnAdminPromotionRefresh)
                .setEnabled(enabled);

        view(R.id.btnAdminPromotionRetry)
                .setEnabled(enabled);

        view(R.id.btnAdminPromotionEmptyReset)
                .setEnabled(enabled);

        view(R.id.btnAdminPromotionAdd)
                .setEnabled(canCreate);

        promotionAdapter.setInteractionEnabled(
                canOpenDetail
        );

        if (!enabled) {

            actTypeFilter.dismissDropDown();

            actStatusFilter.dismissDropDown();
        }
    }

    private void openPromotionDetail(
            @Nullable String promotionId
    ) {
        if (!canUseControls()
                || contentState != ContentState.CONTENT
                || !ensureAdminSession()) {

            return;
        }

        if (!AdminPromotionRemoteRepository
                .isValidUuid(promotionId)) {

            showMessage(
                    "Mã khuyến mãi không hợp lệ."
            );

            return;
        }

        Intent intent = new Intent();

        intent.setClassName(
                this,
                getPackageName()
                        + ".ui.admin.promotion."
                        + "AdminPromotionDetailActivity"
        );

        intent.putExtra(
                EXTRA_PROMOTION_ID,
                AdminPromotionRemoteRepository
                        .normalizeId(promotionId)
        );

        launchPromotionScreen(
                intent
        );
    }

    private void openCreatePromotion() {

        if (!canUseControls()
                || !ensureAdminSession()) {

            return;
        }

        if (contentState != ContentState.CONTENT
                && contentState != ContentState.EMPTY) {

            return;
        }

        Intent intent = new Intent();

        intent.setClassName(
                this,
                getPackageName()
                        + ".ui.admin.promotion."
                        + "AdminPromotionFormActivity"
        );

        intent.putExtra(
                EXTRA_MODE,
                MODE_CREATE
        );

        launchPromotionScreen(
                intent
        );
    }

    private void launchPromotionScreen(
            @NonNull Intent intent
    ) {
        if (navigationPending
                || !ensureAdminSession()) {

            return;
        }

        navigationPending = true;

        hideKeyboard();

        updateControlAvailability();

        try {

            startActivity(intent);

        } catch (ActivityNotFoundException
                 | SecurityException exception) {

            navigationPending = false;

            updateControlAvailability();

            showMessage(
                    "Màn hình này chưa được "
                            + "đăng ký hoặc chưa sẵn sàng."
            );
        }
    }

    private boolean canUseControls() {

        return initialized
                && screenActive
                && isActivityActive()
                && !loading
                && !navigationPending
                && hasValidAdminSession();
    }

    private boolean canHandleResponse(
            int version
    ) {
        return initialized
                && screenActive
                && loading
                && isActivityActive()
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
                && AdminPromotionRemoteRepository
                .isValidUuid(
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

        loading = false;

        screenActive = false;

        if (promotionAdapter != null) {

            promotionAdapter
                    .setInteractionEnabled(false);

            promotionAdapter.clearPromotions();
        }

        if (sessionManager != null
                && sessionManager.hasAuthenticatedSession()) {

            showMessage(
                    "Phiên tài khoản đã thay đổi "
                            + "hoặc không có quyền ADMIN."
            );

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

    @NonNull
    private String getSearchInput() {

        return edtSearch.getText() == null
                ? ""
                : edtSearch.getText().toString();
    }

    @NonNull
    private static String normalizeSearch(
            @Nullable String search
    ) {
        if (search == null) {

            return "";
        }

        int start = 0;

        int end = search.length();

        while (start < end
                && isTrimCharacter(
                search.charAt(start)
        )) {

            start++;
        }

        while (end > start
                && isTrimCharacter(
                search.charAt(end - 1)
        )) {

            end--;
        }

        return search.substring(
                start,
                end
        );
    }

    private static boolean isTrimCharacter(
            char character
    ) {
        return character == '\t'
                || character == '\n'
                || character == '\u000B'
                || character == '\f'
                || character == '\r'
                || Character.isSpaceChar(character)
                || character == '\uFEFF';
    }

    @NonNull
    private static String normalizeFilter(
            @Nullable String value,
            @NonNull String[] allowedValues,
            @NonNull String fallback
    ) {
        if (value == null) {

            return fallback;
        }

        for (String allowedValue : allowedValues) {

            if (allowedValue.equals(value)) {

                return allowedValue;
            }
        }

        return fallback;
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

    @NonNull
    private static String formatNumber(
            int value
    ) {
        return NumberFormat
                .getIntegerInstance(
                        VIETNAM_LOCALE
                )
                .format(value);
    }

    @NonNull
    private static String displayMessage(
            @Nullable String message,
            @NonNull String fallback
    ) {
        if (message == null
                || message.trim().isEmpty()) {

            return fallback;
        }

        return message.trim();
    }

    private void hideKeyboard() {

        if (edtSearch == null) {

            return;
        }

        InputMethodManager inputMethodManager =
                (InputMethodManager)
                        getSystemService(
                                Context.INPUT_METHOD_SERVICE
                        );

        if (inputMethodManager != null) {

            inputMethodManager.hideSoftInputFromWindow(
                    edtSearch.getWindowToken(),
                    0
            );
        }
    }

    private void showMessage(
            @NonNull String message
    ) {
        if (!isActivityActive()) {

            return;
        }

        Toast.makeText(
                this,
                message,
                Toast.LENGTH_SHORT
        ).show();
    }

    private View view(
            int id
    ) {
        return findViewById(id);
    }

    private TextView text(
            int id
    ) {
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
                STATE_SESSION,
                screenSession.getGeneration()
        );

        outState.putString(
                STATE_APPLIED_SEARCH,
                appliedSearch
        );

        outState.putString(
                STATE_APPLIED_TYPE,
                appliedType
        );

        outState.putString(
                STATE_APPLIED_STATUS,
                appliedStatus
        );

        outState.putString(
                STATE_DRAFT_SEARCH,
                getSearchInput()
        );

        outState.putString(
                STATE_DRAFT_TYPE,
                draftType
        );

        outState.putString(
                STATE_DRAFT_STATUS,
                draftStatus
        );

        outState.putBoolean(
                STATE_FILTERS_EXPANDED,
                filtersExpanded
        );
    }

    @Override
    protected void onDestroy() {

        initialized = false;

        screenActive = false;

        loading = false;

        ++requestVersion;

        if (promotionAdapter != null) {

            promotionAdapter
                    .setInteractionEnabled(false);
        }

        if (recyclerPromotions != null) {

            recyclerPromotions.setAdapter(null);
        }

        super.onDestroy();
    }
}