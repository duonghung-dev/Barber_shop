package com.example.barber_shop.ui.admin.customer;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.dto.response.BarberResponse;
import com.example.barber_shop.data.remote.dto.response.BookingResponse;
import com.example.barber_shop.data.remote.dto.response.BranchResponse;
import com.example.barber_shop.data.remote.dto.response.ServiceResponse;
import com.example.barber_shop.data.remote.dto.response.UserProfileResponse;
import com.example.barber_shop.data.repository.AdminBarberRemoteRepository;
import com.example.barber_shop.data.repository.AdminBookingRemoteRepository;
import com.example.barber_shop.data.repository.AdminBranchRemoteRepository;
import com.example.barber_shop.data.repository.AdminCustomerRemoteRepository;
import com.example.barber_shop.data.repository.AdminServiceRemoteRepository;
import com.example.barber_shop.ui.admin.booking.AdminBookingDetailActivity;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public class AdminCustomerDetailActivity extends AppCompatActivity {

    public static final String EXTRA_CUSTOMER_ID =
            "extra_admin_customer_id";

    private static final String STATE_CUSTOMER_ID =
            "state_admin_customer_id";

    private static final String STATE_BOOKING_STATUS =
            "state_admin_customer_booking_status";

    private static final String STATE_SESSION =
            "state_admin_customer_session";

    private static final String STATUS_ALL = "ALL";

    private final List<BookingResponse> allBookings =
            new ArrayList<>();

    private final List<BranchResponse> branches =
            new ArrayList<>();

    private final List<BarberResponse> barbers =
            new ArrayList<>();

    private final List<ServiceResponse> services =
            new ArrayList<>();

    private final Map<String, String> referenceErrors =
            new LinkedHashMap<>();

    private SessionManager sessionManager;

    private SessionManager.SessionSnapshot screenSession;

    private AdminCustomerBookingAdapter bookingAdapter;

    private RecyclerView recyclerBookings;

    private MaterialAutoCompleteTextView actBookingStatus;

    @Nullable
    private UserProfileResponse currentCustomer;

    @Nullable
    private AlertDialog activeDialog;

    private String customerId = "";

    private String selectedBookingStatus = STATUS_ALL;

    private String actionError = "";

    private int requestVersion;

    private int remainingReferences;

    private int unfinishedBookingCount;

    private boolean initialized;

    private boolean hasResumedOnce;

    private boolean redirectingToLogin;

    private boolean loadingProfile;

    private boolean loadingHistory;

    private boolean loadingReferences;

    private boolean processingMutation;

    private boolean verificationRequired;

    private boolean historyAvailable;

    private enum ContentState {
        LOADING,
        CONTENT,
        NOT_FOUND,
        ERROR
    }

    private enum HistoryState {
        LOADING,
        LIST,
        EMPTY,
        ERROR
    }

    private static final class StatusOption {

        private final String value;

        private final String label;

        private StatusOption(
                String value,
                String label
        ) {
            this.value = value;
            this.label = label;
        }

        @NonNull
        @Override
        public String toString() {
            return label;
        }
    }

    @Override
    protected void onCreate(
            @Nullable Bundle savedInstanceState
    ) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);

        screenSession = sessionManager.getSessionSnapshot();

        if (!ensureAdminSession()) {
            return;
        }

        readCustomerId(savedInstanceState);

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_admin_customer_detail
        );

        setupWindowInsets();

        initViews();

        setupRecyclerView();

        setupBookingStatusFilter();

        setupListeners();

        setupBackHandler();

        initialized = true;

        if (!AdminCustomerRemoteRepository
                .isValidUuid(customerId)) {

            showNotFound(
                    "Mã khách hàng không tồn tại hoặc không hợp lệ."
            );

            return;
        }

        loadCustomerDetail();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (!initialized
                || redirectingToLogin
                || !ensureAdminSession()) {

            return;
        }

        if (hasResumedOnce
                && !isBusy()
                && activeDialog == null
                && AdminCustomerRemoteRepository
                .isValidUuid(customerId)) {

            loadCustomerDetail();
        }

        hasResumedOnce = true;
    }

    private void readCustomerId(
            @Nullable Bundle state
    ) {
        String intentId =
                getIntent().getStringExtra(EXTRA_CUSTOMER_ID);

        String normalizedId =
                AdminCustomerAdapter.normalizeId(intentId);

        customerId = normalizedId == null
                ? ""
                : normalizedId;

        if (state == null
                || !Objects.equals(
                screenSession.getGeneration(),
                state.getString(STATE_SESSION)
        )
                || !Objects.equals(
                customerId,
                state.getString(STATE_CUSTOMER_ID)
        )) {

            return;
        }

        String savedStatus =
                state.getString(STATE_BOOKING_STATUS);

        if (isValidBookingFilter(savedStatus)) {

            selectedBookingStatus = savedStatus;
        }
    }

    private void setupWindowInsets() {

        View root = findViewById(
                R.id.adminCustomerDetailRoot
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
                                    | WindowInsetsCompat.Type.ime()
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

        recyclerBookings = findViewById(
                R.id.recyclerAdminCustomerDetailBookings
        );

        actBookingStatus = findViewById(
                R.id.actAdminCustomerDetailBookingStatus
        );

        actBookingStatus.setSaveEnabled(false);
    }

    private void setupRecyclerView() {

        bookingAdapter =
                new AdminCustomerBookingAdapter(
                        this::openBookingDetail
                );

        recyclerBookings.setLayoutManager(
                new LinearLayoutManager(this)
        );

        recyclerBookings.setAdapter(bookingAdapter);

        recyclerBookings.setNestedScrollingEnabled(false);

        recyclerBookings.setHasFixedSize(false);

        bookingAdapter.setInteractionEnabled(false);
    }

    private void setupBookingStatusFilter() {

        List<StatusOption> options =
                new ArrayList<>();

        options.add(
                new StatusOption(
                        STATUS_ALL,
                        "Tất cả trạng thái"
                )
        );

        String[] statuses = {
                BookingResponse.STATUS_PENDING,
                BookingResponse.STATUS_CONFIRMED,
                BookingResponse.STATUS_IN_PROGRESS,
                BookingResponse.STATUS_COMPLETED,
                BookingResponse.STATUS_CANCELLED
        };

        for (String status : statuses) {

            options.add(
                    new StatusOption(
                            status,
                            AdminCustomerBookingAdapter
                                    .getStatusDisplayName(status)
                    )
            );
        }

        actBookingStatus.setAdapter(
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_dropdown_item_1line,
                        options
                )
        );

        updateBookingFilterLabel();

        actBookingStatus.setOnItemClickListener(
                (parent, view, position, id) -> {

                    if (!historyAvailable
                            || isBusy()
                            || !ensureAdminSession()) {

                        updateBookingFilterLabel();

                        return;
                    }

                    Object item =
                            parent.getItemAtPosition(position);

                    if (item instanceof StatusOption) {

                        selectedBookingStatus =
                                ((StatusOption) item).value;

                        applyBookingFilter();
                    }
                }
        );
    }

    private void setupListeners() {

        MaterialToolbar toolbar = findViewById(
                R.id.toolbarAdminCustomerDetail
        );

        toolbar.setNavigationOnClickListener(
                view -> handleBack()
        );

        findViewById(
                R.id.btnAdminCustomerDetailBackToList
        ).setOnClickListener(
                view -> handleBack()
        );

        findViewById(
                R.id.btnAdminCustomerDetailRetry
        ).setOnClickListener(
                view -> loadCustomerDetail()
        );

        findViewById(
                R.id.btnAdminCustomerDetailRefresh
        ).setOnClickListener(
                view -> loadCustomerDetail()
        );

        findViewById(
                R.id.btnAdminCustomerDetailReload
        ).setOnClickListener(
                view -> loadCustomerDetail()
        );

        findViewById(
                R.id.btnAdminCustomerDetailHistoryRetry
        ).setOnClickListener(
                view -> retryBookingHistory()
        );

        findViewById(
                R.id.btnAdminCustomerDetailDeactivate
        ).setOnClickListener(
                view -> showStatusConfirmation(
                        AdminCustomerRemoteRepository.STATUS_INACTIVE
                )
        );

        findViewById(
                R.id.btnAdminCustomerDetailActivate
        ).setOnClickListener(
                view -> showStatusConfirmation(
                        AdminCustomerRemoteRepository.STATUS_ACTIVE
                )
        );
    }

    private void setupBackHandler() {

        getOnBackPressedDispatcher().addCallback(
                this,
                new OnBackPressedCallback(true) {

                    @Override
                    public void handleOnBackPressed() {

                        handleBack();
                    }
                }
        );
    }

    private void handleBack() {

        if (processingMutation) {

            showMessage(
                    "Đang xử lý cập nhật tài khoản."
            );

            return;
        }

        finish();
    }

    private void loadCustomerDetail() {

        if (isBusy()
                || activeDialog != null
                || !ensureAdminSession()) {

            return;
        }

        if (!AdminCustomerRemoteRepository
                .isValidUuid(customerId)) {

            showNotFound("Mã khách hàng không hợp lệ.");

            return;
        }

        int version = ++requestVersion;

        loadingProfile = true;

        currentCustomer = null;

        actionError = "";

        clearHistoryData();

        clearStatistics();

        text(R.id.txtAdminCustomerDetailLoadingMessage)
                .setText(
                        "Đang tải thông tin khách hàng..."
                );

        setContentState(ContentState.LOADING);

        updateControls();

        AdminCustomerRemoteRepository.getCustomerById(
                this,
                customerId,
                new AdminCustomerRemoteRepository
                        .ResultCallback<UserProfileResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull UserProfileResponse customer
                    ) {
                        if (!canHandleResult(version)) {
                            return;
                        }

                        loadingProfile = false;

                        if (!isExpectedCustomer(customer)) {

                            showProfileError(
                                    "Dữ liệu khách hàng không khớp yêu cầu."
                            );

                            return;
                        }

                        currentCustomer = customer;

                        verificationRequired = false;

                        bindCustomerInformation(customer);

                        setContentState(ContentState.CONTENT);

                        loadBookingHistory(version);
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canHandleResult(version)) {
                            return;
                        }

                        loadingProfile = false;

                        if (isCustomerNotFound(message)) {

                            showNotFound(message);

                        } else {

                            showProfileError(message);
                        }
                    }
                }
        );
    }

    private void bindCustomerInformation(
            @NonNull UserProfileResponse customer
    ) {
        text(R.id.txtAdminCustomerDetailName)
                .setText(
                        display(
                                customer.getFullName(),
                                "Chưa có tên khách hàng"
                        )
                );

        text(R.id.txtAdminCustomerDetailCode)
                .setText(
                        "Mã khách hàng: " + customer.getId()
                );

        text(R.id.txtAdminCustomerDetailEmail)
                .setText(
                        display(
                                customer.getEmail(),
                                "Chưa cập nhật"
                        )
                );

        text(R.id.txtAdminCustomerDetailPhone)
                .setText(
                        display(
                                customer.getPhoneNumber(),
                                "Chưa cập nhật"
                        )
                );

        text(R.id.txtAdminCustomerDetailAvatar)
                .setText(
                        AdminCustomerAdapter.getAvatarInitial(
                                customer.getFullName()
                        )
                );

        text(R.id.txtAdminCustomerDetailBirthDate)
                .setText(
                        AdminCustomerAdapter.formatBirthDate(
                                customer.getBirthDate()
                        )
                );

        text(R.id.txtAdminCustomerDetailAddress)
                .setText(
                        display(
                                customer.getAddress(),
                                "Chưa cập nhật"
                        )
                );

        text(R.id.txtAdminCustomerDetailCreatedAt)
                .setText(
                        AdminCustomerAdapter.formatDateTime(
                                customer.getCreatedAt()
                        )
                );

        text(R.id.txtAdminCustomerDetailUpdatedAt)
                .setText(
                        AdminCustomerAdapter.formatDateTime(
                                customer.getUpdatedAt()
                        )
                );

        visible(
                R.id.cardAdminCustomerDetailAvatar,
                true
        );

        visible(
                R.id.layoutAdminCustomerDetailAdditionalInfo,
                true
        );

        visible(
                R.id.layoutAdminCustomerDetailExtendedStatistics,
                true
        );

        visible(
                R.id.cardAdminCustomerDetailManagement,
                true
        );

        visible(
                R.id.btnAdminCustomerDetailRefresh,
                true
        );

        visible(
                R.id.tilAdminCustomerDetailBookingStatus,
                true
        );

        bindAccountStatus(customer.getStatus());
    }

    private void bindAccountStatus(
            @Nullable String status
    ) {
        int statusColor =
                AdminCustomerAdapter.getAccountStatusColor(
                        this,
                        status
                );

        int surfaceColor =
                ContextCompat.getColor(
                        this,
                        R.color.surface
                );

        MaterialCardView statusCard = findViewById(
                R.id.cardAdminCustomerDetailAccountStatus
        );

        TextView statusText = text(
                R.id.txtAdminCustomerDetailAccountStatus
        );

        statusText.setText(
                AdminCustomerAdapter.getAccountStatusDisplayName(
                        status
                )
        );

        statusText.setTextColor(statusColor);

        statusCard.setCardBackgroundColor(
                ColorUtils.blendARGB(
                        surfaceColor,
                        statusColor,
                        0.12f
                )
        );

        statusCard.setVisibility(View.VISIBLE);

        text(R.id.txtAdminCustomerDetailAccountStatusDescription)
                .setText(
                        AdminCustomerAdapter
                                .getAccountStatusDescription(status)
                );

        visible(
                R.id.btnAdminCustomerDetailDeactivate,
                AdminCustomerRemoteRepository.STATUS_ACTIVE
                        .equals(status)
        );

        visible(
                R.id.btnAdminCustomerDetailActivate,
                AdminCustomerRemoteRepository.STATUS_INACTIVE
                        .equals(status)
        );
    }

    private void retryBookingHistory() {

        if (isBusy()
                || currentCustomer == null
                || !ensureAdminSession()) {

            return;
        }

        int version = ++requestVersion;

        clearHistoryData();

        clearStatistics();

        loadBookingHistory(version);
    }

    private void loadBookingHistory(
            int version
    ) {
        if (!canHandleResult(version)) {
            return;
        }

        loadingHistory = true;

        historyAvailable = false;

        clearStatistics();

        setHistoryState(HistoryState.LOADING);

        text(R.id.txtAdminCustomerDetailHistoryCount)
                .setText("Đang tải...");

        updateControls();

        AdminBookingRemoteRepository.getBookings(
                this,
                customerId,
                null,
                null,
                null,
                null,
                null,
                null,
                new AdminBookingRemoteRepository
                        .ResultCallback<List<BookingResponse>>() {

                    @Override
                    public void onSuccess(
                            @NonNull List<BookingResponse> data
                    ) {
                        if (!canHandleResult(version)) {
                            return;
                        }

                        loadingHistory = false;

                        if (!validateBookingHistory(data)) {

                            showHistoryError(
                                    "Lịch sử Booking chứa dữ liệu "
                                            + "không hợp lệ."
                            );

                            return;
                        }

                        allBookings.clear();

                        allBookings.addAll(data);

                        sortBookingHistory();

                        historyAvailable = true;

                        bindBookingStatistics();

                        applyBookingFilter();

                        if (allBookings.isEmpty()) {

                            updateControls();

                            return;
                        }

                        loadReferenceData(version);
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canHandleResult(version)) {
                            return;
                        }

                        showHistoryError(message);
                    }
                }
        );
    }

    private boolean validateBookingHistory(
            @NonNull List<BookingResponse> bookings
    ) {
        Set<String> bookingIds = new HashSet<>();

        for (BookingResponse booking : bookings) {

            if (booking == null
                    || !AdminBookingRemoteRepository
                    .isValidBooking(booking)
                    || !sameId(
                    customerId,
                    booking.getCustomerId()
            )) {

                return false;
            }

            String bookingId =
                    AdminCustomerAdapter.normalizeId(
                            booking.getId()
                    );

            if (bookingId == null
                    || !bookingIds.add(bookingId)) {

                return false;
            }
        }

        return true;
    }

    private void sortBookingHistory() {

        allBookings.sort(
                (first, second) -> {

                    Long firstTimestamp =
                            AdminCustomerBookingAdapter.parseTimestamp(
                                    first.getStartAt()
                            );

                    Long secondTimestamp =
                            AdminCustomerBookingAdapter.parseTimestamp(
                                    second.getStartAt()
                            );

                    long firstValue =
                            firstTimestamp == null
                                    ? Long.MIN_VALUE
                                    : firstTimestamp;

                    long secondValue =
                            secondTimestamp == null
                                    ? Long.MIN_VALUE
                                    : secondTimestamp;

                    int result = Long.compare(
                            secondValue,
                            firstValue
                    );

                    if (result != 0) {

                        return result;
                    }

                    return first.getId()
                            .compareToIgnoreCase(second.getId());
                }
        );
    }

    private void loadReferenceData(
            int version
    ) {
        if (!canHandleResult(version)) {
            return;
        }

        loadingReferences = true;

        remainingReferences = 3;

        referenceErrors.clear();

        updateControls();

        loadBranches(version);

        loadBarbers(version);

        loadServices(version);
    }

    private void loadBranches(
            int version
    ) {
        AdminBranchRemoteRepository.getBranches(
                this,
                null,
                AdminBranchRemoteRepository.STATUS_ALL,
                new AdminBranchRemoteRepository
                        .ResultCallback<List<BranchResponse>>() {

                    @Override
                    public void onSuccess(
                            @NonNull List<BranchResponse> data
                    ) {
                        if (!canHandleResult(version)) {
                            return;
                        }

                        branches.clear();

                        branches.addAll(data);

                        finishReference(
                                version,
                                "Chi nhánh",
                                null
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        finishReference(
                                version,
                                "Chi nhánh",
                                message
                        );
                    }
                }
        );
    }

    private void loadBarbers(
            int version
    ) {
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
                            @NonNull List<BarberResponse> data
                    ) {
                        if (!canHandleResult(version)) {
                            return;
                        }

                        barbers.clear();

                        barbers.addAll(data);

                        finishReference(
                                version,
                                "Barber",
                                null
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        finishReference(
                                version,
                                "Barber",
                                message
                        );
                    }
                }
        );
    }

    private void loadServices(
            int version
    ) {
        AdminServiceRemoteRepository.getAllServices(
                this,
                new AdminServiceRemoteRepository
                        .ResultCallback<List<ServiceResponse>>() {

                    @Override
                    public void onSuccess(
                            @NonNull List<ServiceResponse> data
                    ) {
                        if (!canHandleResult(version)) {
                            return;
                        }

                        services.clear();

                        services.addAll(data);

                        finishReference(
                                version,
                                "Dịch vụ",
                                null
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        finishReference(
                                version,
                                "Dịch vụ",
                                message
                        );
                    }
                }
        );
    }

    private void finishReference(
            int version,
            @NonNull String source,
            @Nullable String error
    ) {
        if (!canHandleResult(version)
                || !loadingReferences
                || remainingReferences <= 0) {

            return;
        }

        if (error != null) {

            referenceErrors.put(source, error);
        }

        remainingReferences--;

        if (remainingReferences == 0) {

            loadingReferences = false;

            bookingAdapter.updateReferenceData(
                    branches,
                    barbers,
                    services
            );

            updateReferenceWarning();

            updateControls();
        }
    }

    private void updateReferenceWarning() {

        List<String> warnings = new ArrayList<>();

        for (Map.Entry<String, String> entry
                : referenceErrors.entrySet()) {

            warnings.add(
                    entry.getKey()
                            + ": "
                            + entry.getValue()
            );
        }

        boolean missingReference = false;

        for (BookingResponse booking : allBookings) {

            if (bookingAdapter.resolveBranchName(
                    booking.getBranchId()
            ).startsWith("ID:")
                    || bookingAdapter.resolveBarberName(
                    booking.getBarberId()
            ).startsWith("ID:")
                    || bookingAdapter.resolveServiceName(
                    booking.getServiceId()
            ).startsWith("ID:")) {

                missingReference = true;

                break;
            }
        }

        if (missingReference) {

            warnings.add(
                    "Một số tên chi nhánh, Barber hoặc "
                            + "dịch vụ chưa xác định. "
                            + "Hệ thống hiển thị UUID tương ứng."
            );
        }

        text(R.id.txtAdminCustomerDetailReferenceWarning)
                .setText(
                        android.text.TextUtils.join(
                                "\n",
                                warnings
                        )
                );

        visible(
                R.id.cardAdminCustomerDetailReferenceWarning,
                !warnings.isEmpty()
        );
    }

    private void bindBookingStatistics() {

        if (!historyAvailable) {

            clearStatistics();

            return;
        }

        int pending = 0;

        int confirmed = 0;

        int inProgress = 0;

        int completed = 0;

        int cancelled = 0;

        int unfinished = 0;

        long now = System.currentTimeMillis();

        for (BookingResponse booking : allBookings) {

            if (booking.isPending()) {

                pending++;

            } else if (booking.isConfirmed()) {

                confirmed++;

            } else if (booking.isInProgress()) {

                inProgress++;

            } else if (booking.isCompleted()) {

                completed++;

            } else if (booking.isCancelled()) {

                cancelled++;
            }

            if (isUnfinishedBooking(booking, now)) {

                unfinished++;
            }
        }

        unfinishedBookingCount = unfinished;

        text(R.id.txtAdminCustomerDetailTotalBookings)
                .setText(
                        String.valueOf(allBookings.size())
                );

        text(R.id.txtAdminCustomerDetailActiveBookings)
                .setText(
                        String.valueOf(unfinished)
                );

        text(R.id.txtAdminCustomerDetailPendingBookings)
                .setText(
                        String.valueOf(pending)
                );

        text(R.id.txtAdminCustomerDetailConfirmedBookings)
                .setText(
                        String.valueOf(confirmed)
                );

        text(R.id.txtAdminCustomerDetailInProgressBookings)
                .setText(
                        String.valueOf(inProgress)
                );

        text(R.id.txtAdminCustomerDetailCompletedBookings)
                .setText(
                        String.valueOf(completed)
                );

        text(R.id.txtAdminCustomerDetailCancelledBookings)
                .setText(
                        String.valueOf(cancelled)
                );
    }

    private boolean isUnfinishedBooking(
            @NonNull BookingResponse booking,
            long now
    ) {
        if (booking.isInProgress()) {

            return true;
        }

        if (!booking.isPending()
                && !booking.isConfirmed()) {

            return false;
        }

        Long endTimestamp =
                AdminCustomerBookingAdapter.parseTimestamp(
                        booking.getEndAt()
                );

        return endTimestamp == null
                || endTimestamp > now;
    }

    private void clearStatistics() {

        unfinishedBookingCount = 0;

        int[] ids = {
                R.id.txtAdminCustomerDetailTotalBookings,
                R.id.txtAdminCustomerDetailActiveBookings,
                R.id.txtAdminCustomerDetailPendingBookings,
                R.id.txtAdminCustomerDetailConfirmedBookings,
                R.id.txtAdminCustomerDetailInProgressBookings,
                R.id.txtAdminCustomerDetailCompletedBookings,
                R.id.txtAdminCustomerDetailCancelledBookings
        };

        for (int id : ids) {

            text(id).setText("—");
        }

        text(R.id.txtAdminCustomerDetailHistoryCount)
                .setText("—");
    }

    private void applyBookingFilter() {

        if (!historyAvailable
                || !ensureAdminSession()) {

            return;
        }

        List<BookingResponse> filteredBookings =
                new ArrayList<>();

        for (BookingResponse booking : allBookings) {

            if (STATUS_ALL.equals(selectedBookingStatus)
                    || selectedBookingStatus.equals(
                    booking.getStatus()
            )) {

                filteredBookings.add(booking);
            }
        }

        bookingAdapter.updateBookings(filteredBookings);

        text(R.id.txtAdminCustomerDetailHistoryCount)
                .setText(
                        filteredBookings.size()
                                + "/"
                                + allBookings.size()
                                + " lịch hẹn"
                );

        updateBookingFilterLabel();

        if (filteredBookings.isEmpty()) {

            boolean filtered =
                    !STATUS_ALL.equals(selectedBookingStatus);

            text(R.id.txtAdminCustomerDetailHistoryEmptyTitle)
                    .setText(
                            filtered
                                    ? "Không có lịch hẹn phù hợp"
                                    : "Chưa có lịch hẹn"
                    );

            text(R.id.txtAdminCustomerDetailHistoryEmptyMessage)
                    .setText(
                            filtered
                                    ? "Không có lịch hẹn thuộc "
                                      + "trạng thái đã chọn."
                                    : "Khách hàng này chưa có "
                                      + "lịch hẹn nào."
                    );

            setHistoryState(HistoryState.EMPTY);

        } else {

            setHistoryState(HistoryState.LIST);
        }

        updateControls();
    }

    private void updateBookingFilterLabel() {

        String label =
                STATUS_ALL.equals(selectedBookingStatus)
                        ? "Tất cả trạng thái"
                        : AdminCustomerBookingAdapter
                        .getStatusDisplayName(
                                selectedBookingStatus
                        );

        actBookingStatus.setText(
                label,
                false
        );
    }

    private boolean isValidBookingFilter(
            @Nullable String status
    ) {
        return STATUS_ALL.equals(status)
                || AdminBookingRemoteRepository
                .isValidStatus(status);
    }

    private void showStatusConfirmation(
            @NonNull String targetStatus
    ) {
        if (!canChangeAccountStatus()
                || currentCustomer == null
                || !AdminCustomerRemoteRepository
                .isValidStatus(targetStatus)
                || targetStatus.equals(
                currentCustomer.getStatus()
        )) {

            return;
        }

        boolean deactivate =
                AdminCustomerRemoteRepository.STATUS_INACTIVE
                        .equals(targetStatus);

        String title = deactivate
                ? "Vô hiệu hóa tài khoản"
                : "Kích hoạt lại tài khoản";

        String customerName = display(
                currentCustomer.getFullName(),
                "Khách hàng"
        );

        String message;

        if (deactivate) {

            message =
                    "Bạn có chắc chắn muốn vô hiệu hóa "
                            + "tài khoản của "
                            + customerName
                            + " không?\n\n"
                            + "Khách hàng sẽ không thể tiếp tục "
                            + "sử dụng tài khoản. "
                            + "Lịch sử đặt lịch vẫn được giữ lại.";

            if (historyAvailable) {

                bindBookingStatistics();

                if (unfinishedBookingCount > 0) {

                    message +=
                            "\n\nTheo dữ liệu hiện tại, khách hàng "
                                    + "còn "
                                    + unfinishedBookingCount
                                    + " lịch hẹn chưa kết thúc.";
                }

            } else {

                message +=
                        "\n\nChưa thể xác định đầy đủ "
                                + "lịch sử đặt lịch của khách hàng.";
            }

            message +=
                    "\n\nBackend sẽ kiểm tra điều kiện "
                            + "vô hiệu hóa trước khi cập nhật.";

        } else {

            message =
                    "Bạn có muốn kích hoạt lại tài khoản của "
                            + customerName
                            + " không?\n\n"
                            + "Khách hàng có thể đăng nhập "
                            + "và sử dụng lại các chức năng "
                            + "được cấp quyền.";
        }

        UserProfileResponse expectedCustomer =
                currentCustomer;

        AlertDialog dialog =
                new MaterialAlertDialogBuilder(this)
                        .setTitle(title)
                        .setMessage(message)
                        .setNegativeButton(
                                "Quay lại",
                                null
                        )
                        .setPositiveButton(
                                deactivate
                                        ? "Vô hiệu hóa"
                                        : "Kích hoạt",
                                (dismissed, which) -> {

                                    activeDialog = null;

                                    beginStatusUpdate(
                                            expectedCustomer,
                                            targetStatus
                                    );
                                }
                        )
                        .create();

        activeDialog = dialog;

        dialog.setOnDismissListener(
                dismissed -> {

                    if (activeDialog == dialog) {

                        activeDialog = null;
                    }

                    if (initialized
                            && !isFinishing()
                            && !isDestroyed()) {

                        updateControls();
                    }
                }
        );

        dialog.show();

        if (deactivate) {

            dialog.getButton(
                    AlertDialog.BUTTON_POSITIVE
            ).setTextColor(
                    ContextCompat.getColor(
                            this,
                            R.color.error
                    )
            );
        }

        updateControls();
    }

    private void beginStatusUpdate(
            @NonNull UserProfileResponse expectedCustomer,
            @NonNull String targetStatus
    ) {
        if (!canChangeAccountStatus()
                || currentCustomer == null
                || !isExpectedCustomer(expectedCustomer)
                || targetStatus.equals(
                currentCustomer.getStatus()
        )) {

            return;
        }

        int version = ++requestVersion;

        processingMutation = true;

        actionError = "";

        updateControls();

        AdminCustomerRemoteRepository.getCustomerById(
                this,
                customerId,
                new AdminCustomerRemoteRepository
                        .ResultCallback<UserProfileResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull UserProfileResponse latest
                    ) {
                        if (!canHandleResult(version)) {
                            return;
                        }

                        if (!isExpectedCustomer(latest)) {

                            finishMutationFailure(
                                    "Thông tin khách hàng "
                                            + "không khớp yêu cầu.",
                                    true
                            );

                            return;
                        }

                        currentCustomer = latest;

                        bindCustomerInformation(latest);

                        if (targetStatus.equals(latest.getStatus())) {

                            processingMutation = false;

                            verificationRequired = false;

                            showMessage(
                                    "Tài khoản đã ở trạng thái yêu cầu."
                            );

                            loadCustomerDetail();

                            return;
                        }

                        if (!hasSameAccountVersion(
                                expectedCustomer,
                                latest
                        )) {

                            finishMutationFailure(
                                    "Thông tin tài khoản đã thay đổi. "
                                            + "Vui lòng kiểm tra lại "
                                            + "trước khi xác nhận.",
                                    true
                            );

                            return;
                        }

                        sendStatusUpdate(
                                version,
                                targetStatus
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canHandleResult(version)) {
                            return;
                        }

                        finishMutationFailure(
                                "Không thể xác minh trạng thái mới nhất. "
                                        + message,
                                true
                        );
                    }
                }
        );
    }

    private boolean hasSameAccountVersion(
            @NonNull UserProfileResponse expected,
            @NonNull UserProfileResponse latest
    ) {
        return sameId(
                expected.getId(),
                latest.getId()
        )
                && Objects.equals(
                expected.getStatus(),
                latest.getStatus()
        )
                && Objects.equals(
                expected.getUpdatedAt(),
                latest.getUpdatedAt()
        )
                && Objects.equals(
                expected.getFullName(),
                latest.getFullName()
        )
                && Objects.equals(
                expected.getEmail(),
                latest.getEmail()
        )
                && Objects.equals(
                expected.getPhoneNumber(),
                latest.getPhoneNumber()
        )
                && Objects.equals(
                expected.getBirthDate(),
                latest.getBirthDate()
        )
                && Objects.equals(
                expected.getAddress(),
                latest.getAddress()
        );
    }

    private void sendStatusUpdate(
            int version,
            @NonNull String targetStatus
    ) {
        if (!canHandleResult(version)) {
            return;
        }

        AdminCustomerRemoteRepository.updateCustomerStatus(
                this,
                customerId,
                targetStatus,
                new AdminCustomerRemoteRepository
                        .MutationCallback<UserProfileResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull UserProfileResponse customer
                    ) {
                        if (!canHandleResult(version)) {
                            return;
                        }

                        if (!isExpectedCustomer(customer)
                                || !targetStatus.equals(
                                customer.getStatus()
                        )) {

                            finishMutationFailure(
                                    "Kết quả cập nhật không khớp "
                                            + "với yêu cầu.",
                                    true
                            );

                            return;
                        }

                        processingMutation = false;

                        verificationRequired = false;

                        actionError = "";

                        currentCustomer = customer;

                        bindCustomerInformation(customer);

                        showMessage(
                                AdminCustomerRemoteRepository
                                        .STATUS_ACTIVE
                                        .equals(targetStatus)
                                        ? "Kích hoạt tài khoản thành công."
                                        : "Vô hiệu hóa tài khoản thành công."
                        );

                        loadCustomerDetail();
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!canHandleResult(version)) {
                            return;
                        }

                        finishMutationFailure(
                                message,
                                false
                        );
                    }

                    @Override
                    public void onUnknownResult(
                            @NonNull String message
                    ) {
                        if (!canHandleResult(version)) {
                            return;
                        }

                        finishMutationFailure(
                                message,
                                true
                        );
                    }
                }
        );
    }

    private void finishMutationFailure(
            @NonNull String message,
            boolean requireVerification
    ) {
        processingMutation = false;

        verificationRequired = requireVerification;

        actionError = message;

        if (currentCustomer != null) {

            bindAccountStatus(
                    currentCustomer.getStatus()
            );
        }

        updateControls();
    }

    private void updateActionWarning() {

        String warning = "";

        if (verificationRequired) {

            warning =
                    "Chưa xác minh được trạng thái tài khoản. "
                            + "Vui lòng kiểm tra lại trước khi "
                            + "thực hiện thao tác tiếp theo.";

        } else if (currentCustomer != null
                && currentCustomer.isActive()) {

            if (loadingHistory) {

                warning =
                        "Đang kiểm tra lịch sử đặt lịch.";

            } else if (!historyAvailable) {

                warning =
                        "Chưa tải được lịch sử đặt lịch. "
                                + "Backend vẫn sẽ kiểm tra "
                                + "điều kiện vô hiệu hóa.";

            } else if (unfinishedBookingCount > 0) {

                warning =
                        "Theo dữ liệu đã tải, khách hàng còn "
                                + unfinishedBookingCount
                                + " lịch hẹn chưa kết thúc. "
                                + "Backend có thể từ chối "
                                + "yêu cầu vô hiệu hóa.";
            }
        }

        text(R.id.txtAdminCustomerDetailActionWarning)
                .setText(warning);

        visible(
                R.id.cardAdminCustomerDetailActionWarning,
                !warning.isEmpty()
        );

        text(R.id.txtAdminCustomerDetailActionError)
                .setText(actionError);

        visible(
                R.id.txtAdminCustomerDetailActionError,
                !actionError.isEmpty()
        );

        visible(
                R.id.btnAdminCustomerDetailReload,
                verificationRequired
        );
    }

    private boolean canChangeAccountStatus() {

        return currentCustomer != null
                && isExpectedCustomer(currentCustomer)
                && !isBusy()
                && !verificationRequired
                && activeDialog == null
                && ensureAdminSession();
    }

    private void updateControls() {

        boolean idle =
                !isBusy()
                        && activeDialog == null
                        && !redirectingToLogin;

        boolean hasCustomer =
                currentCustomer != null;

        boolean accountActionsEnabled =
                idle
                        && hasCustomer
                        && !verificationRequired;

        boolean active =
                hasCustomer && currentCustomer.isActive();

        enabled(
                R.id.btnAdminCustomerDetailDeactivate,
                accountActionsEnabled && active
        );

        enabled(
                R.id.btnAdminCustomerDetailActivate,
                accountActionsEnabled && !active
        );

        enabled(
                R.id.btnAdminCustomerDetailReload,
                idle && verificationRequired
        );

        enabled(
                R.id.btnAdminCustomerDetailRefresh,
                idle
        );

        enabled(
                R.id.btnAdminCustomerDetailRetry,
                idle
        );

        enabled(
                R.id.btnAdminCustomerDetailHistoryRetry,
                idle
        );

        enabled(
                R.id.tilAdminCustomerDetailBookingStatus,
                idle && historyAvailable
        );

        actBookingStatus.setEnabled(
                idle && historyAvailable
        );

        visible(
                R.id.progressAdminCustomerDetailProcessing,
                processingMutation
        );

        bookingAdapter.setInteractionEnabled(
                idle && historyAvailable
        );

        updateActionWarning();
    }

    private void showHistoryError(
            @Nullable String message
    ) {
        clearHistoryData();

        clearStatistics();

        text(R.id.txtAdminCustomerDetailHistoryErrorMessage)
                .setText(
                        display(
                                message,
                                "Không thể tải lịch sử đặt lịch. "
                                        + "Vui lòng thử lại."
                        )
                );

        setHistoryState(HistoryState.ERROR);

        updateControls();
    }

    private void clearHistoryData() {

        loadingHistory = false;

        loadingReferences = false;

        historyAvailable = false;

        remainingReferences = 0;

        unfinishedBookingCount = 0;

        allBookings.clear();

        branches.clear();

        barbers.clear();

        services.clear();

        referenceErrors.clear();

        bookingAdapter.clearBookings();

        bookingAdapter.clearReferenceData();

        bookingAdapter.setInteractionEnabled(false);

        visible(
                R.id.cardAdminCustomerDetailReferenceWarning,
                false
        );
    }

    private void showProfileError(
            @Nullable String message
    ) {
        loadingProfile = false;

        currentCustomer = null;

        clearHistoryData();

        clearStatistics();

        text(R.id.txtAdminCustomerDetailErrorMessage)
                .setText(
                        display(
                                message,
                                "Không thể tải thông tin khách hàng. "
                                        + "Vui lòng thử lại."
                        )
                );

        setContentState(ContentState.ERROR);

        updateControls();
    }

    private void showNotFound(
            @NonNull String message
    ) {
        loadingProfile = false;

        currentCustomer = null;

        clearHistoryData();

        clearStatistics();

        text(R.id.txtAdminCustomerDetailNotFoundMessage)
                .setText(message);

        setContentState(ContentState.NOT_FOUND);

        updateControls();
    }

    private boolean isCustomerNotFound(
            @Nullable String message
    ) {
        return "Không tìm thấy khách hàng."
                .equals(message)
                || "Customer not found"
                .equalsIgnoreCase(message);
    }

    private void openBookingDetail(
            @NonNull BookingResponse booking
    ) {
        if (!ensureAdminSession()
                || isBusy()
                || !historyAvailable) {

            return;
        }

        if (!sameId(
                customerId,
                booking.getCustomerId()
        )) {

            showMessage(
                    "Lịch hẹn không thuộc khách hàng đang xem."
            );

            return;
        }

        String bookingId =
                AdminCustomerAdapter.normalizeId(
                        booking.getId()
                );

        if (bookingId == null) {

            showMessage("Mã lịch hẹn không hợp lệ.");

            return;
        }

        Intent intent = new Intent(
                this,
                AdminBookingDetailActivity.class
        );

        intent.putExtra(
                AdminBookingDetailActivity.EXTRA_BOOKING_CODE,
                bookingId
        );

        startActivity(intent);
    }

    private void setContentState(
            @NonNull ContentState state
    ) {
        visible(
                R.id.scrollAdminCustomerDetail,
                state == ContentState.CONTENT
        );

        visible(
                R.id.layoutAdminCustomerDetailLoading,
                state == ContentState.LOADING
        );

        visible(
                R.id.layoutAdminCustomerDetailNotFound,
                state == ContentState.NOT_FOUND
        );

        visible(
                R.id.layoutAdminCustomerDetailError,
                state == ContentState.ERROR
        );
    }

    private void setHistoryState(
            @NonNull HistoryState state
    ) {
        visible(
                R.id.recyclerAdminCustomerDetailBookings,
                state == HistoryState.LIST
        );

        visible(
                R.id.layoutAdminCustomerDetailHistoryLoading,
                state == HistoryState.LOADING
        );

        visible(
                R.id.layoutAdminCustomerDetailHistoryEmpty,
                state == HistoryState.EMPTY
        );

        visible(
                R.id.layoutAdminCustomerDetailHistoryError,
                state == HistoryState.ERROR
        );
    }

    private boolean isExpectedCustomer(
            @Nullable UserProfileResponse customer
    ) {
        return AdminCustomerRemoteRepository
                .isValidCustomer(customer)
                && sameId(
                customerId,
                customer.getId()
        );
    }

    private boolean isBusy() {

        return loadingProfile
                || loadingHistory
                || loadingReferences
                || processingMutation;
    }

    private boolean canHandleResult(
            int version
    ) {
        return version == requestVersion
                && !isFinishing()
                && !isDestroyed()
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
                && AdminCustomerRemoteRepository.isValidUuid(
                screenSession.getUserId()
        )
                && sessionManager.isAdmin()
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

        currentCustomer = null;

        allBookings.clear();

        branches.clear();

        barbers.clear();

        services.clear();

        referenceErrors.clear();

        if (activeDialog != null) {

            activeDialog.dismiss();

            activeDialog = null;
        }

        if (bookingAdapter != null) {

            bookingAdapter.setInteractionEnabled(false);

            bookingAdapter.clearBookings();

            bookingAdapter.clearReferenceData();
        }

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

    private boolean sameId(
            @Nullable String first,
            @Nullable String second
    ) {
        String firstId =
                AdminCustomerAdapter.normalizeId(first);

        String secondId =
                AdminCustomerAdapter.normalizeId(second);

        return firstId != null
                && firstId.equals(secondId);
    }

    @NonNull
    private String display(
            @Nullable String value,
            @NonNull String fallback
    ) {
        return AdminCustomerAdapter.displayText(
                value,
                fallback
        );
    }

    private void showMessage(
            @NonNull String message
    ) {
        if (!isFinishing()
                && !isDestroyed()) {

            Toast.makeText(
                    this,
                    message,
                    Toast.LENGTH_SHORT
            ).show();
        }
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
        findViewById(resourceId).setVisibility(
                visible
                        ? View.VISIBLE
                        : View.GONE
        );
    }

    private void enabled(
            int resourceId,
            boolean enabled
    ) {
        findViewById(resourceId).setEnabled(enabled);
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
                STATE_SESSION,
                screenSession.getGeneration()
        );

        outState.putString(
                STATE_CUSTOMER_ID,
                customerId
        );

        outState.putString(
                STATE_BOOKING_STATUS,
                selectedBookingStatus
        );
    }

    @Override
    protected void onDestroy() {

        ++requestVersion;

        initialized = false;

        currentCustomer = null;

        allBookings.clear();

        branches.clear();

        barbers.clear();

        services.clear();

        referenceErrors.clear();

        if (activeDialog != null) {

            activeDialog.dismiss();

            activeDialog = null;
        }

        if (recyclerBookings != null) {

            recyclerBookings.setAdapter(null);
        }

        super.onDestroy();
    }
}