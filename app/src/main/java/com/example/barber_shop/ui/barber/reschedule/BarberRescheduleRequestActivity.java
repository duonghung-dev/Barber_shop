package com.example.barber_shop.ui.barber.reschedule;

import android.app.DatePickerDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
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
import com.example.barber_shop.data.remote.dto.request.CreateRescheduleRequest;
import com.example.barber_shop.data.remote.dto.response.AvailabilityResponse;
import com.example.barber_shop.data.remote.dto.response.AvailabilitySlotResponse;
import com.example.barber_shop.data.remote.dto.response.BookingResponse;
import com.example.barber_shop.data.remote.dto.response.RescheduleResponse;
import com.example.barber_shop.data.remote.dto.response.ServiceResponse;
import com.example.barber_shop.data.repository.BarberRescheduleRemoteRepository;
import com.example.barber_shop.data.repository.ServiceRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TimeZone;
import java.util.function.Consumer;

public class BarberRescheduleRequestActivity
        extends AppCompatActivity {

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private static final TimeZone VIETNAM_TIME_ZONE =
            TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    private static final int IDLE = 0;
    private static final int LOADING_LIST = 1;
    private static final int LOADING_BOOKINGS = 2;
    private static final int LOADING_SLOTS = 3;
    private static final int SUBMITTING = 4;

    private static final long REFRESH_INTERVAL = 15000L;

    private static final int[] FILTER_IDS = {
            R.id.chipBarberRescheduleFilterAll,
            R.id.chipBarberRescheduleFilterPending,
            R.id.chipBarberRescheduleFilterAccepted,
            R.id.chipBarberRescheduleFilterRejected,
            R.id.chipBarberRescheduleFilterCancelled
    };

    private static final String[] FILTER_STATUSES = {
            null,
            RescheduleResponse.STATUS_PENDING,
            RescheduleResponse.STATUS_ACCEPTED,
            RescheduleResponse.STATUS_REJECTED,
            RescheduleResponse.STATUS_CANCELLED
    };

    private SessionManager sessionManager;
    private SessionManager.SessionSnapshot screenSession;

    private BarberRescheduleAdapter rescheduleAdapter;

    private RecyclerView recyclerRequests;

    private ChipGroup chipGroupSlots;
    private ChipGroup chipGroupFilter;

    private TextInputLayout layoutReason;
    private TextInputEditText edtReason;

    private String barberId;
    private String bookingId;
    private String bookingDate;
    private String bookingSnapshotKey;
    private String proposedDate;
    private String desiredStartAt;
    private String desiredEndAt;
    private String serviceName;
    private String selectedFilter;

    private BookingResponse selectedBooking;

    private AvailabilitySlotResponse selectedSlot;

    private List<RescheduleResponse> allRequests =
            Collections.emptyList();

    private List<AvailabilitySlotResponse> availableSlots =
            Collections.emptyList();

    private final Map<Integer, AvailabilitySlotResponse>
            slotByChipId = new HashMap<>();

    private int phase = IDLE;

    private long requestVersion;
    private long serviceRequestVersion;

    private boolean listLoaded;
    private boolean slotsLoaded;
    private boolean verifyingOperation;
    private boolean bindingSlots;
    private boolean bindingFilter;
    private boolean bindingForm;
    private boolean resumed;
    private boolean redirectingToLogin;

    private String listError;
    private String bookingError;
    private String slotError;
    private String operationNotice;
    private boolean operationNoticeIsError;

    private Bundle pendingCreation;

    private Dialog activeDialog;

    private final Handler handler =
            new Handler(Looper.getMainLooper());

    private final Runnable statusRunnable = new Runnable() {

        @Override
        public void run() {
            if (!resumed || !ensureSession()) {
                return;
            }

            renderForm();

            handler.postDelayed(
                    this,
                    REFRESH_INTERVAL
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

        if (!ensureSession()) {
            return;
        }

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_barber_reschedule_request
        );

        setupWindowInsets();

        initViews();

        setupRecyclerView();

        restoreState(savedInstanceState);

        setupListeners();

        bindFilter();

        renderList();

        renderForm();

        renderOperation();
    }

    @Override
    protected void onResume() {
        super.onResume();

        resumed = true;

        if (rescheduleAdapter == null
                || !ensureSession()) {
            return;
        }

        handler.removeCallbacks(statusRunnable);

        handler.post(statusRunnable);

        if (phase == IDLE && !hasActiveDialog()) {
            refreshData(false);
        }
    }

    @Override
    protected void onPause() {
        resumed = false;

        handler.removeCallbacks(statusRunnable);

        super.onPause();
    }

    @Override
    protected void onDestroy() {
        requestVersion++;

        serviceRequestVersion++;

        handler.removeCallbacksAndMessages(null);

        if (activeDialog != null) {
            activeDialog.dismiss();
            activeDialog = null;
        }

        allRequests = Collections.emptyList();

        availableSlots = Collections.emptyList();

        slotByChipId.clear();

        super.onDestroy();
    }

    @Override
    protected void onSaveInstanceState(
            @NonNull Bundle outState
    ) {
        super.onSaveInstanceState(outState);

        if (edtReason == null || !hasValidSession()) {
            return;
        }

        outState.putString(
                "user_id",
                screenSession.getUserId()
        );

        outState.putString(
                "session_generation",
                screenSession.getGeneration()
        );

        outState.putString("barber_id", barberId);
        outState.putString("booking_id", bookingId);
        outState.putString("booking_date", bookingDate);
        outState.putString("booking_key", bookingSnapshotKey);
        outState.putString("proposed_date", proposedDate);
        outState.putString("desired_start", desiredStartAt);
        outState.putString("desired_end", desiredEndAt);
        outState.putString("reason", getReason());
        outState.putString("filter", selectedFilter);

        if (pendingCreation != null) {
            outState.putBundle(
                    "pending_creation",
                    new Bundle(pendingCreation)
            );
        }
    }

    private void setupWindowInsets() {
        View root =
                findViewById(R.id.barberRescheduleRoot);

        int left = root.getPaddingLeft();
        int top = root.getPaddingTop();
        int right = root.getPaddingRight();
        int bottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (view, windowInsets) -> {

                    Insets insets =
                            windowInsets.getInsets(
                                    WindowInsetsCompat.Type.systemBars()
                                            | WindowInsetsCompat.Type.displayCutout()
                                            | WindowInsetsCompat.Type.ime()
                            );

                    view.setPadding(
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
        recyclerRequests =
                findViewById(
                        R.id.recyclerBarberRescheduleRequests
                );

        chipGroupSlots =
                findViewById(
                        R.id.chipGroupBarberRescheduleSlots
                );

        chipGroupFilter =
                findViewById(
                        R.id.chipGroupBarberRescheduleFilter
                );

        layoutReason =
                findViewById(
                        R.id.layoutBarberRescheduleReason
                );

        edtReason =
                findViewById(
                        R.id.edtBarberRescheduleReason
                );

        chipGroupSlots.setSaveEnabled(false);

        chipGroupFilter.setSaveEnabled(false);

        edtReason.setSaveEnabled(false);
    }

    private void setupRecyclerView() {
        rescheduleAdapter =
                new BarberRescheduleAdapter();

        recyclerRequests.setLayoutManager(
                new LinearLayoutManager(this)
        );

        recyclerRequests.setNestedScrollingEnabled(false);

        recyclerRequests.setAdapter(
                rescheduleAdapter
        );
    }

    private void restoreState(
            @Nullable Bundle state
    ) {
        if (state == null) {
            return;
        }

        if (!sameId(
                state.getString("user_id"),
                screenSession.getUserId()
        ) || !Objects.equals(
                state.getString("session_generation"),
                screenSession.getGeneration()
        )) {
            return;
        }

        barberId =
                validUuidOrNull(
                        state.getString("barber_id")
                );

        bookingId =
                validUuidOrNull(
                        state.getString("booking_id")
                );

        bookingDate =
                validDateOrNull(
                        state.getString("booking_date")
                );

        bookingSnapshotKey =
                state.getString("booking_key");

        proposedDate =
                validDateOrNull(
                        state.getString("proposed_date")
                );

        desiredStartAt =
                state.getString("desired_start");

        desiredEndAt =
                state.getString("desired_end");

        if (CreateRescheduleRequest.parseIsoTimestamp(
                desiredStartAt
        ) == null || CreateRescheduleRequest.parseIsoTimestamp(
                desiredEndAt
        ) == null) {

            desiredStartAt = null;

            desiredEndAt = null;
        }

        if (bookingId == null
                || bookingDate == null
                || bookingSnapshotKey == null) {

            bookingId = null;

            bookingSnapshotKey = null;

            proposedDate = null;

            desiredStartAt = null;

            desiredEndAt = null;
        }

        String filter =
                state.getString("filter");

        selectedFilter =
                RescheduleResponse.isValidStatus(filter)
                        ? filter
                        : null;

        edtReason.setText(
                state.getString("reason", "")
        );

        Bundle restoredPending =
                state.getBundle("pending_creation");

        if (isValidPendingCreation(restoredPending)) {

            pendingCreation =
                    new Bundle(restoredPending);

            operationNotice =
                    "Thao tác gửi đề xuất trước đó "
                            + "chưa được xác nhận kết quả. "
                            + "Vui lòng kiểm tra lại danh sách.";

            operationNoticeIsError = true;
        }
    }

    private void setupListeners() {
        findViewById(
                R.id.btnBarberRescheduleBack
        ).setOnClickListener(
                view -> requestExit()
        );

        findViewById(
                R.id.btnBarberRescheduleRefresh
        ).setOnClickListener(
                view -> refreshData(
                        pendingCreation != null
                )
        );

        findViewById(
                R.id.btnBarberRescheduleRetry
        ).setOnClickListener(
                view -> refreshData(
                        pendingCreation != null
                )
        );

        findViewById(
                R.id.btnBarberRescheduleVerifyOperation
        ).setOnClickListener(
                view -> refreshData(true)
        );

        findViewById(
                R.id.btnBarberRescheduleChooseBooking
        ).setOnClickListener(
                view -> chooseBookingDate()
        );

        findViewById(
                R.id.btnBarberRescheduleBookingRetry
        ).setOnClickListener(
                view -> {

                    if (bookingDate != null) {

                        loadBookings(
                                bookingDate,
                                bookingId != null
                        );

                    } else {

                        chooseBookingDate();
                    }
                }
        );

        findViewById(
                R.id.btnBarberRescheduleNewDate
        ).setOnClickListener(
                view -> chooseProposedDate()
        );

        findViewById(
                R.id.btnBarberRescheduleRefreshSlots
        ).setOnClickListener(
                view -> loadSlots(true)
        );

        findViewById(
                R.id.btnBarberRescheduleSlotRetry
        ).setOnClickListener(
                view -> loadSlots(true)
        );

        findViewById(
                R.id.btnBarberRescheduleSubmit
        ).setOnClickListener(
                view -> confirmSubmit()
        );

        chipGroupFilter.setOnCheckedStateChangeListener(
                (group, checkedIds) -> {

                    if (bindingFilter
                            || checkedIds.isEmpty()
                            || !ensureSession()) {
                        return;
                    }

                    if (!listLoaded || phase != IDLE) {
                        bindFilter();
                        return;
                    }

                    int selectedId =
                            checkedIds.get(0);

                    for (int i = 0;
                         i < FILTER_IDS.length;
                         i++) {

                        if (FILTER_IDS[i] == selectedId) {

                            selectedFilter =
                                    FILTER_STATUSES[i];

                            renderList();

                            break;
                        }
                    }
                }
        );

        chipGroupSlots.setOnCheckedStateChangeListener(
                (group, checkedIds) -> {

                    if (bindingSlots
                            || !canEdit()
                            || !ensureSession()) {
                        return;
                    }

                    selectedSlot = null;

                    desiredStartAt = null;

                    desiredEndAt = null;

                    if (!checkedIds.isEmpty()) {

                        AvailabilitySlotResponse slot =
                                slotByChipId.get(
                                        checkedIds.get(0)
                                );

                        if (slot != null
                                && slot.isUpcoming(
                                System.currentTimeMillis()
                        )) {

                            selectedSlot = slot;

                            desiredStartAt =
                                    slot.getStartAt();

                            desiredEndAt =
                                    slot.getEndAt();

                        } else {

                            bindingSlots = true;

                            chipGroupSlots.clearCheck();

                            bindingSlots = false;

                            showMessage(
                                    "Khung giờ đã qua. "
                                            + "Vui lòng chọn giờ khác."
                            );
                        }
                    }

                    clearOperationNotice();

                    renderForm();
                }
        );

        edtReason.addTextChangedListener(
                new TextWatcher() {

                    @Override
                    public void beforeTextChanged(
                            CharSequence value,
                            int start,
                            int count,
                            int after
                    ) {
                    }

                    @Override
                    public void onTextChanged(
                            CharSequence value,
                            int start,
                            int before,
                            int count
                    ) {
                    }

                    @Override
                    public void afterTextChanged(
                            Editable editable
                    ) {
                        if (bindingForm) {
                            return;
                        }

                        if (canEdit()) {
                            clearOperationNotice();
                        }

                        renderForm();
                    }
                }
        );

        getOnBackPressedDispatcher().addCallback(
                this,
                new OnBackPressedCallback(true) {

                    @Override
                    public void handleOnBackPressed() {
                        requestExit();
                    }
                }
        );
    }

    private void refreshData(
            boolean verifyPending
    ) {
        if (!ensureSession()
                || phase != IDLE
                || hasActiveDialog()) {
            return;
        }

        verifyingOperation =
                verifyPending
                        && pendingCreation != null;

        phase = LOADING_LIST;

        long version =
                ++requestVersion;

        serviceRequestVersion++;

        selectedBooking = null;

        serviceName = null;

        clearSlotViews();

        listLoaded = false;

        listError = null;

        bookingError = null;

        slotError = null;

        allRequests =
                Collections.emptyList();

        rescheduleAdapter.submitList(null);

        text(
                R.id.txtBarberRescheduleListLoadingMessage,
                "Đang xác định hồ sơ Barber..."
        );

        renderList();

        renderForm();

        renderOperation();

        BarberRescheduleRemoteRepository.getMyBarberId(
                getApplicationContext(),
                readCallback(
                        version,
                        resolvedId -> {

                            if (!RescheduleResponse.isValidUuid(
                                    resolvedId
                            )) {

                                finishListError(
                                        "Không xác định được hồ sơ Barber."
                                );

                                return;
                            }

                            if (barberId != null
                                    && !sameId(
                                    barberId,
                                    resolvedId
                            )) {

                                resetForm();
                            }

                            barberId = resolvedId;

                            loadRequests(version);
                        },
                        this::finishListError
                )
        );
    }

    private void loadRequests(
            long version
    ) {
        text(
                R.id.txtBarberRescheduleListLoadingMessage,
                "Đang tải đề xuất đổi lịch..."
        );

        BarberRescheduleRemoteRepository
                .getMyRescheduleRequests(
                        getApplicationContext(),
                        barberId,
                        readCallback(
                                version,
                                requests -> {

                                    boolean shouldVerify =
                                            verifyingOperation;

                                    phase = IDLE;

                                    verifyingOperation = false;

                                    listLoaded = true;

                                    listError = null;

                                    allRequests =
                                            new ArrayList<>(requests);

                                    renderList();

                                    renderForm();

                                    renderOperation();

                                    if (pendingCreation != null) {

                                        if (!sameId(
                                                pendingCreation.getString(
                                                        "barber_id"
                                                ),
                                                barberId
                                        )) {

                                            showOperationNotice(
                                                    "Hồ sơ Barber đã thay đổi. "
                                                            + "Không thể đối chiếu "
                                                            + "thao tác trước đó.",
                                                    true
                                            );

                                            return;
                                        }

                                        if (shouldVerify) {
                                            reconcilePendingCreation();
                                        }

                                        return;
                                    }

                                    restoreBookingIfNeeded();
                                },
                                this::finishListError
                        )
                );
    }

    private void finishListError(
            @NonNull String message
    ) {
        phase = IDLE;

        verifyingOperation = false;

        listLoaded = false;

        allRequests =
                Collections.emptyList();

        listError =
                fallback(
                        message,
                        "Không thể tải đề xuất đổi lịch."
                );

        if (pendingCreation != null) {

            showOperationNotice(
                    "Chưa thể kiểm tra kết quả gửi đề xuất.\n\n"
                            + listError,
                    true
            );
        }

        renderList();

        renderForm();

        renderOperation();
    }

    private void restoreBookingIfNeeded() {
        if (bookingId != null
                && bookingDate != null) {

            loadBookings(
                    bookingDate,
                    true
            );

        } else {

            renderForm();
        }
    }

    private void renderList() {
        if (rescheduleAdapter == null) {
            return;
        }

        boolean loading =
                phase == LOADING_LIST
                        || (!listLoaded
                        && listError == null);

        visible(
                R.id.layoutBarberRescheduleListLoading,
                loading
        );

        visible(
                R.id.layoutBarberRescheduleListError,
                !loading && listError != null
        );

        text(
                R.id.txtBarberRescheduleListError,
                fallback(
                        listError,
                        "Vui lòng thử lại."
                )
        );

        if (!listLoaded) {

            renderStatistics(null);

            rescheduleAdapter.submitList(null);

            visible(
                    R.id.recyclerBarberRescheduleRequests,
                    false
            );

            visible(
                    R.id.layoutBarberRescheduleListEmpty,
                    false
            );

            visible(
                    R.id.txtBarberRescheduleListCount,
                    false
            );

            return;
        }

        renderStatistics(allRequests);

        List<RescheduleResponse> filtered =
                new ArrayList<>();

        for (RescheduleResponse request : allRequests) {

            if (request.matchesStatus(selectedFilter)) {
                filtered.add(request);
            }
        }

        rescheduleAdapter.submitList(filtered);

        visible(
                R.id.recyclerBarberRescheduleRequests,
                !filtered.isEmpty()
        );

        visible(
                R.id.layoutBarberRescheduleListEmpty,
                filtered.isEmpty()
        );

        visible(
                R.id.txtBarberRescheduleListCount,
                true
        );

        text(
                R.id.txtBarberRescheduleListCount,
                "Hiển thị "
                        + filtered.size()
                        + "/"
                        + allRequests.size()
                        + " đề xuất"
        );

        text(
                R.id.txtBarberRescheduleListEmptyTitle,
                selectedFilter == null
                        ? "Chưa có đề xuất đổi lịch"
                        : "Không có đề xuất phù hợp"
        );

        text(
                R.id.txtBarberRescheduleListEmptyMessage,
                selectedFilter == null
                        ? "Các đề xuất bạn gửi sẽ xuất hiện tại đây."
                        : "Hãy chọn trạng thái khác hoặc chọn Tất cả."
        );
    }

    private void renderStatistics(
            @Nullable List<RescheduleResponse> requests
    ) {
        if (requests == null) {

            text(R.id.txtBarberRescheduleTotalCount, "—");

            text(R.id.txtBarberReschedulePendingCount, "—");

            text(R.id.txtBarberRescheduleAcceptedCount, "—");

            text(R.id.txtBarberRescheduleRejectedCount, "—");

            text(R.id.txtBarberRescheduleCancelledCount, "—");

            return;
        }

        int pending = 0;
        int accepted = 0;
        int rejected = 0;
        int cancelled = 0;

        for (RescheduleResponse request : requests) {

            if (request.isPending()) {

                pending++;

            } else if (request.isAccepted()) {

                accepted++;

            } else if (request.isRejected()) {

                rejected++;

            } else if (request.isCancelled()) {

                cancelled++;
            }
        }

        text(
                R.id.txtBarberRescheduleTotalCount,
                String.valueOf(requests.size())
        );

        text(
                R.id.txtBarberReschedulePendingCount,
                String.valueOf(pending)
        );

        text(
                R.id.txtBarberRescheduleAcceptedCount,
                String.valueOf(accepted)
        );

        text(
                R.id.txtBarberRescheduleRejectedCount,
                String.valueOf(rejected)
        );

        text(
                R.id.txtBarberRescheduleCancelledCount,
                String.valueOf(cancelled)
        );
    }

    private void bindFilter() {
        bindingFilter = true;

        int checkedId =
                R.id.chipBarberRescheduleFilterAll;

        for (int i = 0;
             i < FILTER_STATUSES.length;
             i++) {

            if (Objects.equals(
                    selectedFilter,
                    FILTER_STATUSES[i]
            )) {

                checkedId = FILTER_IDS[i];

                break;
            }
        }

        chipGroupFilter.check(checkedId);

        bindingFilter = false;
    }

    private void chooseBookingDate() {
        if (!canEdit() || hasActiveDialog()) {
            return;
        }

        showDatePicker(
                "Chọn ngày của lịch hẹn",
                bookingDate,
                date -> {

                    if (!canEdit()) {
                        return;
                    }

                    clearBookingSelection();

                    bookingDate = date;

                    clearOperationNotice();

                    loadBookings(date, false);
                }
        );
    }

    private void loadBookings(
            @NonNull String date,
            boolean restoreSelection
    ) {
        if (!canEdit()
                || !ensureSession()
                || !AvailabilityResponse.isValidDate(date)) {
            return;
        }

        String targetId =
                restoreSelection
                        ? bookingId
                        : null;

        String targetKey =
                restoreSelection
                        ? bookingSnapshotKey
                        : null;

        phase = LOADING_BOOKINGS;

        long version =
                ++requestVersion;

        bookingDate = date;

        bookingError = null;

        slotError = null;

        selectedBooking = null;

        serviceName = null;

        serviceRequestVersion++;

        clearSlotViews();

        renderForm();

        BarberRescheduleRemoteRepository.getEligibleBookings(
                getApplicationContext(),
                barberId,
                date,
                readCallback(
                        version,
                        bookings -> {

                            phase = IDLE;

                            bookingError = null;

                            if (targetId != null) {

                                BookingResponse restored =
                                        findBooking(
                                                bookings,
                                                targetId
                                        );

                                if (restored != null
                                        && Objects.equals(
                                        targetKey,
                                        makeBookingKey(restored)
                                )) {

                                    setSelectedBooking(
                                            restored,
                                            true
                                    );

                                    return;
                                }

                                clearBookingSelection();

                                bookingDate = date;

                                bookingError =
                                        "Lịch hẹn đã thay đổi "
                                                + "hoặc không còn đủ "
                                                + "điều kiện đề xuất. "
                                                + "Vui lòng chọn lại.";

                                renderForm();

                                return;
                            }

                            if (bookings.isEmpty()) {

                                bookingError =
                                        "Không có lịch hẹn đủ điều kiện "
                                                + "trong ngày "
                                                + displayDate(date)
                                                + ".";

                                renderForm();

                                return;
                            }

                            renderForm();

                            if (resumed) {

                                showBookingSelectionDialog(
                                        date,
                                        bookings
                                );
                            }
                        },
                        message -> {

                            phase = IDLE;

                            bookingError =
                                    fallback(
                                            message,
                                            "Không thể tải lịch hẹn."
                                    );

                            renderForm();
                        }
                )
        );
    }

    private void showBookingSelectionDialog(
            @NonNull String date,
            @NonNull List<BookingResponse> bookings
    ) {
        if (!canEdit() || hasActiveDialog()) {
            return;
        }

        CharSequence[] options =
                new CharSequence[bookings.size()];

        for (int i = 0; i < bookings.size(); i++) {

            BookingResponse booking =
                    bookings.get(i);

            options[i] =
                    formatRange(
                            bookingStart(booking),
                            bookingEnd(booking)
                    )
                            + "\nMã lịch hẹn: "
                            + booking.getId()
                            + "\nMã dịch vụ: "
                            + booking.getServiceId();
        }

        Dialog dialog =
                new MaterialAlertDialogBuilder(this)
                        .setTitle(
                                "Chọn lịch hẹn • "
                                        + displayDate(date)
                        )
                        .setItems(
                                options,
                                (value, which) -> {

                                    if (!canEdit()
                                            || !ensureSession()
                                            || which < 0
                                            || which >= bookings.size()) {
                                        return;
                                    }

                                    BookingResponse booking =
                                            bookings.get(which);

                                    if (!isEligibleBooking(
                                            booking
                                    )) {

                                        bookingError =
                                                "Lịch hẹn không còn đủ "
                                                        + "điều kiện đổi lịch.";

                                        renderForm();

                                        return;
                                    }

                                    setSelectedBooking(
                                            booking,
                                            false
                                    );
                                }
                        )
                        .setNegativeButton(
                                "Đóng",
                                null
                        )
                        .create();

        showDialog(dialog);
    }

    @Nullable
    private BookingResponse findBooking(
            @NonNull List<BookingResponse> bookings,
            @Nullable String id
    ) {
        for (BookingResponse booking : bookings) {

            if (sameId(
                    booking.getId(),
                    id
            ) && isEligibleBooking(booking)) {

                return booking;
            }
        }

        return null;
    }

    private void setSelectedBooking(
            @NonNull BookingResponse booking,
            boolean restoring
    ) {
        if (!isEligibleBooking(booking)) {

            clearBookingSelection();

            bookingError =
                    "Lịch hẹn không còn hợp lệ.";

            renderForm();

            return;
        }

        selectedBooking = booking;

        bookingId = booking.getId();

        bookingSnapshotKey =
                makeBookingKey(booking);

        serviceName = null;

        bookingError = null;

        if (!restoring) {

            proposedDate = null;

            desiredStartAt = null;

            desiredEndAt = null;

            clearSlotViews();

            slotError = null;
        }

        renderForm();

        loadServiceName(booking);

        if (restoring
                && proposedDate != null) {

            if (proposedDate.compareTo(today()) < 0) {

                proposedDate = null;

                desiredStartAt = null;

                desiredEndAt = null;

                clearSlotViews();

                renderForm();

            } else {

                loadSlots(true);
            }
        }
    }

    private void loadServiceName(
            @NonNull BookingResponse booking
    ) {
        String expectedBookingId =
                booking.getId();

        String expectedServiceId =
                booking.getServiceId();

        long version =
                ++serviceRequestVersion;

        ServiceRepository.getPublicServiceById(
                expectedServiceId,
                new ServiceRepository.PublicServiceCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull ServiceResponse service
                    ) {
                        runOnUiThread(() -> {

                            if (!ensureSession()
                                    || version != serviceRequestVersion
                                    || selectedBooking == null
                                    || !sameId(
                                    selectedBooking.getId(),
                                    expectedBookingId
                            )
                                    || !sameId(
                                    service.getId(),
                                    expectedServiceId
                            )) {
                                return;
                            }

                            serviceName =
                                    normalize(service.getName());

                            renderForm();
                        });
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        runOnUiThread(() -> {

                            if (!ensureSession()
                                    || version != serviceRequestVersion) {
                                return;
                            }

                            serviceName = null;

                            renderForm();
                        });
                    }
                }
        );
    }

    private void chooseProposedDate() {
        if (!canEdit()
                || !isEligibleBooking(selectedBooking)
                || hasActiveDialog()) {
            return;
        }

        showDatePicker(
                "Chọn ngày hẹn đề xuất",
                proposedDate,
                date -> {

                    if (!canEdit()
                            || !isEligibleBooking(
                            selectedBooking
                    )) {
                        return;
                    }

                    proposedDate = date;

                    desiredStartAt = null;

                    desiredEndAt = null;

                    clearOperationNotice();

                    loadSlots(false);
                }
        );
    }

    private void loadSlots(
            boolean restoreSlot
    ) {
        if (!canEdit()
                || !ensureSession()
                || !isEligibleBooking(selectedBooking)) {
            return;
        }

        if (!AvailabilityResponse.isValidDate(
                proposedDate
        ) || proposedDate.compareTo(today()) < 0) {

            slotError =
                    "Ngày đề xuất không hợp lệ.";

            clearSlotViews();

            renderForm();

            return;
        }

        BookingResponse booking =
                selectedBooking;

        String date =
                proposedDate;

        String expectedStart =
                restoreSlot
                        ? desiredStartAt
                        : null;

        String expectedEnd =
                restoreSlot
                        ? desiredEndAt
                        : null;

        phase = LOADING_SLOTS;

        long version =
                ++requestVersion;

        slotError = null;

        clearSlotViews();

        renderForm();

        BarberRescheduleRemoteRepository.getAvailableSlots(
                getApplicationContext(),
                barberId,
                booking,
                date,
                readCallback(
                        version,
                        slots -> {

                            phase = IDLE;

                            if (selectedBooking == null
                                    || !sameId(
                                    booking.getId(),
                                    selectedBooking.getId()
                            )
                                    || !Objects.equals(
                                    date,
                                    proposedDate
                            )) {

                                renderForm();

                                return;
                            }

                            availableSlots =
                                    new ArrayList<>(slots);

                            slotsLoaded = true;

                            slotError = null;

                            buildSlotChips(
                                    expectedStart,
                                    expectedEnd
                            );

                            renderForm();
                        },
                        message -> {

                            phase = IDLE;

                            slotsLoaded = false;

                            slotError =
                                    fallback(
                                            message,
                                            "Không thể tải khung giờ trống."
                                    );

                            renderForm();
                        }
                )
        );
    }

    private void buildSlotChips(
            @Nullable String expectedStart,
            @Nullable String expectedEnd
    ) {
        bindingSlots = true;

        chipGroupSlots.removeAllViews();

        slotByChipId.clear();

        selectedSlot = null;

        desiredStartAt = null;

        desiredEndAt = null;

        int selectedChipId =
                View.NO_ID;

        int primary =
                ContextCompat.getColor(
                        this,
                        R.color.primary
                );

        int surface =
                ContextCompat.getColor(
                        this,
                        R.color.surface
                );

        int textPrimary =
                ContextCompat.getColor(
                        this,
                        R.color.text_primary
                );

        int textSecondary =
                ContextCompat.getColor(
                        this,
                        R.color.text_secondary
                );

        int white =
                ContextCompat.getColor(
                        this,
                        R.color.white
                );

        int border =
                ContextCompat.getColor(
                        this,
                        R.color.border_default
                );

        int background =
                ContextCompat.getColor(
                        this,
                        R.color.background
                );

        int[][] states = {
                new int[]{-android.R.attr.state_enabled},
                new int[]{android.R.attr.state_checked},
                new int[]{}
        };

        ColorStateList chipBackground =
                new ColorStateList(
                        states,
                        new int[]{
                                background,
                                primary,
                                surface
                        }
                );

        ColorStateList chipText =
                new ColorStateList(
                        states,
                        new int[]{
                                textSecondary,
                                white,
                                textPrimary
                        }
                );

        ColorStateList chipStroke =
                new ColorStateList(
                        states,
                        new int[]{
                                border,
                                primary,
                                border
                        }
                );

        long now =
                System.currentTimeMillis();

        for (AvailabilitySlotResponse slot : availableSlots) {

            if (slot == null
                    || !slot.isValid()
                    || !slot.belongsToDate(proposedDate)
                    || !slot.isUpcoming(now)) {
                continue;
            }

            Chip chip =
                    new Chip(this);

            int id =
                    View.generateViewId();

            chip.setId(id);

            chip.setText(
                    slot.getStartTime()
            );

            chip.setContentDescription(
                    slot.getDisplayTimeRange()
            );

            chip.setCheckable(true);

            chip.setClickable(true);

            chip.setCheckedIconVisible(false);

            chip.setSaveEnabled(false);

            chip.setEnsureMinTouchTargetSize(true);

            chip.setChipBackgroundColor(
                    chipBackground
            );

            chip.setTextColor(
                    chipText
            );

            chip.setChipStrokeColor(
                    chipStroke
            );

            chip.setChipStrokeWidth(
                    getResources()
                            .getDisplayMetrics()
                            .density
            );

            slotByChipId.put(
                    id,
                    slot
            );

            chipGroupSlots.addView(chip);

            if (sameTimestamp(
                    expectedStart,
                    slot.getStartAt()
            ) && sameTimestamp(
                    expectedEnd,
                    slot.getEndAt()
            )) {

                selectedChipId = id;

                selectedSlot = slot;

                desiredStartAt =
                        slot.getStartAt();

                desiredEndAt =
                        slot.getEndAt();
            }
        }

        if (selectedChipId != View.NO_ID) {

            chipGroupSlots.check(
                    selectedChipId
            );
        }

        bindingSlots = false;

        if (expectedStart != null
                && selectedSlot == null) {

            showMessage(
                    "Khung giờ đã chọn trước đó "
                            + "không còn khả dụng."
            );
        }
    }

    private void clearSlotViews() {
        bindingSlots = true;

        chipGroupSlots.clearCheck();

        chipGroupSlots.removeAllViews();

        slotByChipId.clear();

        bindingSlots = false;

        selectedSlot = null;

        slotsLoaded = false;

        availableSlots =
                Collections.emptyList();
    }

    private void renderForm() {
        if (edtReason == null
                || chipGroupSlots == null) {
            return;
        }

        boolean editable =
                canEdit();

        boolean validBooking =
                isEligibleBooking(selectedBooking);

        long now =
                System.currentTimeMillis();

        if (selectedSlot != null
                && !selectedSlot.isUpcoming(now)) {

            bindingSlots = true;

            chipGroupSlots.clearCheck();

            bindingSlots = false;

            selectedSlot = null;

            desiredStartAt = null;

            desiredEndAt = null;
        }

        boolean hasSlot =
                validBooking
                        && selectedSlot != null
                        && selectedSlot.isValid()
                        && selectedSlot.isUpcoming(now);

        enabled(
                R.id.btnBarberRescheduleChooseBooking,
                editable
        );

        enabled(
                R.id.btnBarberRescheduleBookingRetry,
                editable
        );

        enabled(
                R.id.btnBarberRescheduleNewDate,
                editable && validBooking
        );

        boolean canLoadSlots =
                editable
                        && validBooking
                        && proposedDate != null;

        enabled(
                R.id.btnBarberRescheduleRefreshSlots,
                canLoadSlots
        );

        enabled(
                R.id.btnBarberRescheduleSlotRetry,
                canLoadSlots
        );

        visible(
                R.id.layoutBarberRescheduleBookingLoading,
                phase == LOADING_BOOKINGS
        );

        visible(
                R.id.layoutBarberRescheduleBookingError,
                bookingError != null
                        && phase != LOADING_BOOKINGS
        );

        text(
                R.id.txtBarberRescheduleBookingError,
                fallback(bookingError, "")
        );

        visible(
                R.id.cardBarberRescheduleSelectedBooking,
                selectedBooking != null
        );

        renderSelectedBooking(validBooking);

        text(
                R.id.btnBarberRescheduleChooseBooking,
                bookingDate == null
                        ? "Chọn ngày và lịch hẹn"
                        : "Chọn lịch hẹn • "
                          + displayDate(bookingDate)
        );

        text(
                R.id.btnBarberRescheduleNewDate,
                proposedDate == null
                        ? "Chọn ngày hẹn mới"
                        : displayDate(proposedDate)
        );

        visible(
                R.id.layoutBarberRescheduleSlotLoading,
                phase == LOADING_SLOTS
        );

        visible(
                R.id.layoutBarberRescheduleSlotError,
                slotError != null
                        && phase != LOADING_SLOTS
        );

        text(
                R.id.txtBarberRescheduleSlotError,
                fallback(slotError, "")
        );

        int upcomingCount = 0;

        for (Map.Entry<Integer, AvailabilitySlotResponse> entry
                : slotByChipId.entrySet()) {

            Chip chip =
                    chipGroupSlots.findViewById(
                            entry.getKey()
                    );

            boolean upcoming =
                    entry.getValue().isUpcoming(now);

            if (upcoming) {
                upcomingCount++;
            }

            if (chip != null) {

                chip.setEnabled(
                        editable
                                && validBooking
                                && upcoming
                );
            }
        }

        visible(
                R.id.chipGroupBarberRescheduleSlots,
                slotsLoaded && upcomingCount > 0
        );

        visible(
                R.id.layoutBarberRescheduleSlotEmpty,
                slotsLoaded
                        && upcomingCount == 0
                        && phase != LOADING_SLOTS
        );

        visible(
                R.id.txtBarberRescheduleSlotCount,
                slotsLoaded
        );

        text(
                R.id.txtBarberRescheduleSlotCount,
                upcomingCount
                        + " khung giờ còn khả dụng"
        );

        String slotHint;

        if (!validBooking) {

            slotHint =
                    "Vui lòng chọn lịch hẹn đủ điều kiện.";

        } else if (proposedDate == null) {

            slotHint =
                    "Chọn ngày đề xuất để tra cứu lịch trống.";

        } else if (phase == LOADING_SLOTS) {

            slotHint =
                    "Đang kiểm tra lịch làm việc và thời lượng dịch vụ.";

        } else if (slotsLoaded) {

            slotHint =
                    "Chọn một khung giờ để gửi đề xuất.";

        } else {

            slotHint =
                    "Tải lại để kiểm tra các khung giờ khả dụng.";
        }

        text(
                R.id.txtBarberRescheduleSlotHint,
                slotHint
        );

        visible(
                R.id.cardBarberRescheduleProposedPreview,
                hasSlot
        );

        if (hasSlot) {

            text(
                    R.id.txtBarberRescheduleProposedDate,
                    displayDate(proposedDate)
            );

            text(
                    R.id.txtBarberRescheduleProposedTime,
                    selectedSlot.getDisplayTimeRange()
            );

            text(
                    R.id.txtBarberRescheduleProposedDuration,
                    "Thời lượng: "
                            + selectedSlot.getDurationMinutes()
                            + " phút"
            );
        }

        layoutReason.setEnabled(editable);

        edtReason.setEnabled(editable);

        String reason =
                CreateRescheduleRequest.normalizeReason(
                        getReason()
                );

        boolean validReason =
                getReason().indexOf('\0') < 0
                        && (reason == null
                        || reason.length()
                        <= CreateRescheduleRequest.MAX_REASON_LENGTH);

        layoutReason.setError(
                validReason
                        ? null
                        : "Lý do không hợp lệ "
                          + "hoặc vượt quá 500 ký tự."
        );

        String formError = null;

        if (selectedBooking != null
                && !validBooking) {

            formError =
                    "Lịch hẹn đã đến giờ thực hiện "
                            + "hoặc không còn đủ điều kiện. "
                            + "Vui lòng chọn lịch hẹn khác.";
        }

        visible(
                R.id.txtBarberRescheduleFormError,
                formError != null
        );

        text(
                R.id.txtBarberRescheduleFormError,
                fallback(formError, "")
        );

        CreateRescheduleRequest request =
                buildCreateRequest();

        enabled(
                R.id.btnBarberRescheduleSubmit,
                editable
                        && validBooking
                        && hasSlot
                        && validReason
                        && request != null
                        && request.isValidForCreation(now)
        );

        boolean idle =
                phase == IDLE;

        enabled(
                R.id.btnBarberRescheduleRefresh,
                idle
        );

        enabled(
                R.id.btnBarberRescheduleRetry,
                idle
        );

        enabled(
                R.id.btnBarberRescheduleBack,
                phase != SUBMITTING
                        && !verifyingOperation
        );

        for (int filterId : FILTER_IDS) {

            enabled(
                    filterId,
                    idle && listLoaded
            );
        }

        enabled(
                R.id.btnBarberRescheduleVerifyOperation,
                idle && pendingCreation != null
        );
    }

    private void renderSelectedBooking(
            boolean eligible
    ) {
        if (selectedBooking == null) {

            text(
                    R.id.txtBarberRescheduleBookingHint,
                    bookingDate == null
                            ? "Chưa chọn lịch hẹn cần đổi."
                            : "Chọn lịch hẹn phù hợp trong ngày "
                              + displayDate(bookingDate)
            );

            return;
        }

        BookingResponse booking =
                selectedBooking;

        Long start =
                bookingStart(booking);

        Long end =
                bookingEnd(booking);

        text(
                R.id.txtBarberRescheduleSelectedBookingTitle,
                "Lịch hẹn đã chọn"
        );

        text(
                R.id.txtBarberRescheduleCurrentStatus,
                booking.isConfirmed()
                        ? "Đã xác nhận"
                        : booking.getStatus()
        );

        text(
                R.id.txtBarberRescheduleCurrentBookingCode,
                booking.getId()
        );

        text(
                R.id.txtBarberRescheduleCurrentService,
                serviceName != null
                        ? serviceName
                        : "Mã dịch vụ: "
                          + booking.getServiceId()
        );

        text(
                R.id.txtBarberRescheduleCurrentDate,
                formatTimestamp(
                        start,
                        "dd/MM/yyyy"
                )
        );

        text(
                R.id.txtBarberRescheduleCurrentTime,
                formatRange(start, end)
        );

        text(
                R.id.txtBarberRescheduleCurrentDuration,
                start != null
                        && end != null
                        && end > start
                        ? "Thời lượng lịch hẹn: "
                          + ((end - start) / 60000L)
                          + " phút"
                        : "—"
        );

        text(
                R.id.txtBarberRescheduleBookingHint,
                eligible
                        ? "Lịch hẹn đã được lựa chọn."
                        : "Lịch hẹn không còn đủ điều kiện đổi lịch."
        );
    }

    @Nullable
    private CreateRescheduleRequest buildCreateRequest() {
        if (selectedSlot == null) {
            return null;
        }

        return new CreateRescheduleRequest(
                selectedSlot.getStartAt(),
                getReason()
        );
    }

    private void confirmSubmit() {
        if (!canEdit()
                || !ensureSession()
                || hasActiveDialog()) {
            return;
        }

        BookingResponse booking =
                selectedBooking;

        AvailabilitySlotResponse slot =
                selectedSlot;

        CreateRescheduleRequest request =
                buildCreateRequest();

        if (!canSubmit(booking, slot, request)) {

            renderForm();

            showMessage(
                    "Vui lòng kiểm tra lịch hẹn, "
                            + "khung giờ và lý do đề xuất."
            );

            return;
        }

        hideKeyboard();

        String reason =
                request.getReason();

        String message =
                "Lịch hẹn ban đầu:\n"
                        + formatTimestamp(
                        bookingStart(booking),
                        "dd/MM/yyyy"
                )
                        + " • "
                        + formatRange(
                        bookingStart(booking),
                        bookingEnd(booking)
                )
                        + "\n\nThời gian đề xuất:\n"
                        + displayDate(slot.getDate())
                        + " • "
                        + slot.getDisplayTimeRange()
                        + "\n\nLý do:\n"
                        + fallback(reason, "Không có lý do.")
                        + "\n\nLịch hẹn chỉ thay đổi khi "
                        + "khách hàng chấp nhận "
                        + "và hệ thống kiểm tra thành công. "
                        + "Khung giờ đề xuất chưa được giữ chỗ.";

        Dialog dialog =
                new MaterialAlertDialogBuilder(this)
                        .setTitle(
                                "Xác nhận gửi đề xuất"
                        )
                        .setMessage(message)
                        .setNegativeButton(
                                "Hủy",
                                null
                        )
                        .setPositiveButton(
                                "Gửi đề xuất",
                                (value, which) ->
                                        submitRequest(
                                                booking,
                                                slot,
                                                request
                                        )
                        )
                        .create();

        showDialog(dialog);
    }

    private boolean canSubmit(
            @Nullable BookingResponse booking,
            @Nullable AvailabilitySlotResponse slot,
            @Nullable CreateRescheduleRequest request
    ) {
        if (!canEdit()
                || !isEligibleBooking(booking)
                || slot == null
                || !slot.isValid()
                || !slot.isUpcoming(
                System.currentTimeMillis()
        )
                || request == null
                || !request.isValidForCreation()
                || !Objects.equals(
                request.getProposedStartTimestamp(),
                slot.getStartTimestamp()
        )) {
            return false;
        }

        if (!Objects.equals(
                makeBookingKey(booking),
                bookingSnapshotKey
        )) {
            return false;
        }

        if (!slot.belongsToDate(proposedDate)) {
            return false;
        }

        boolean slotStillSelected =
                selectedSlot != null
                        && sameTimestamp(
                        selectedSlot.getStartAt(),
                        slot.getStartAt()
                )
                        && sameTimestamp(
                        selectedSlot.getEndAt(),
                        slot.getEndAt()
                );

        if (!slotStillSelected) {
            return false;
        }

        return !Objects.equals(
                bookingStart(booking),
                slot.getStartTimestamp()
        ) || !Objects.equals(
                bookingEnd(booking),
                slot.getEndTimestamp()
        );
    }

    private void submitRequest(
            @NonNull BookingResponse booking,
            @NonNull AvailabilitySlotResponse slot,
            @NonNull CreateRescheduleRequest request
    ) {
        if (!ensureSession()
                || !canSubmit(
                booking,
                slot,
                request
        )) {

            renderForm();

            showMessage(
                    "Thông tin đề xuất không còn hợp lệ."
            );

            return;
        }

        clearOperationNotice();

        pendingCreation =
                createPendingState(
                        booking,
                        slot,
                        request
                );

        phase = SUBMITTING;

        long version =
                ++requestVersion;

        renderForm();

        renderOperation();

        BarberRescheduleRemoteRepository
                .createRescheduleRequest(
                        getApplicationContext(),
                        barberId,
                        booking,
                        slot,
                        request,
                        new BarberRescheduleRemoteRepository
                                .CreateCallback() {

                            @Override
                            public void onSuccess(
                                    @NonNull RescheduleResponse result
                            ) {
                                runOnUiThread(() -> {

                                    if (!canApplyResult(version)
                                            || phase != SUBMITTING) {
                                        return;
                                    }

                                    if (!matchesPendingCreation(result)) {

                                        handleUnknownResult(
                                                "Dữ liệu trả về không khớp "
                                                        + "với đề xuất vừa gửi."
                                        );

                                        return;
                                    }

                                    phase = IDLE;

                                    pendingCreation = null;

                                    resetForm();

                                    showOperationNotice(
                                            "Đã gửi đề xuất đổi lịch thành công. "
                                                    + "Đang chờ khách hàng phản hồi.",
                                            false
                                    );

                                    showMessage(
                                            "Gửi đề xuất thành công."
                                    );

                                    refreshDataAfterMutation();
                                });
                            }

                            @Override
                            public void onError(
                                    @NonNull String message
                            ) {
                                runOnUiThread(() -> {

                                    if (!canApplyResult(version)
                                            || phase != SUBMITTING) {
                                        return;
                                    }

                                    phase = IDLE;

                                    pendingCreation = null;

                                    showOperationNotice(
                                            message,
                                            true
                                    );

                                    refreshDataAfterMutation();
                                });
                            }

                            @Override
                            public void onUnknownResult(
                                    @NonNull String message
                            ) {
                                runOnUiThread(() -> {

                                    if (!canApplyResult(version)
                                            || phase != SUBMITTING) {
                                        return;
                                    }

                                    handleUnknownResult(message);
                                });
                            }
                        }
                );
    }

    private void refreshDataAfterMutation() {
        renderForm();

        renderOperation();

        if (hasActiveDialog()) {

            activeDialog.dismiss();

            activeDialog = null;
        }

        refreshData(false);
    }

    @NonNull
    private Bundle createPendingState(
            @NonNull BookingResponse booking,
            @NonNull AvailabilitySlotResponse slot,
            @NonNull CreateRescheduleRequest request
    ) {
        Bundle state =
                new Bundle();

        state.putString("barber_id", barberId);

        state.putString(
                "booking_id",
                booking.getId()
        );

        state.putString(
                "customer_id",
                booking.getCustomerId()
        );

        state.putString(
                "original_start",
                booking.getStartAt()
        );

        state.putString(
                "original_end",
                booking.getEndAt()
        );

        state.putString(
                "proposed_start",
                slot.getStartAt()
        );

        state.putString(
                "proposed_end",
                slot.getEndAt()
        );

        state.putString(
                "reason",
                request.getReason()
        );

        ArrayList<String> existingIds =
                new ArrayList<>();

        for (RescheduleResponse existing : allRequests) {

            if (existing.belongsToBooking(
                    booking.getId()
            )) {

                existingIds.add(
                        existing.getId()
                                .toLowerCase(Locale.ROOT)
                );
            }
        }

        state.putStringArrayList(
                "existing_ids",
                existingIds
        );

        return state;
    }

    private boolean isValidPendingCreation(
            @Nullable Bundle state
    ) {
        if (state == null
                || !RescheduleResponse.isValidUuid(
                state.getString("barber_id")
        )
                || !RescheduleResponse.isValidUuid(
                state.getString("booking_id")
        )
                || !RescheduleResponse.isValidUuid(
                state.getString("customer_id")
        )) {
            return false;
        }

        Long originalStart =
                CreateRescheduleRequest.parseIsoTimestamp(
                        state.getString("original_start")
                );

        Long originalEnd =
                CreateRescheduleRequest.parseIsoTimestamp(
                        state.getString("original_end")
                );

        Long proposedStart =
                CreateRescheduleRequest.parseIsoTimestamp(
                        state.getString("proposed_start")
                );

        Long proposedEnd =
                CreateRescheduleRequest.parseIsoTimestamp(
                        state.getString("proposed_end")
                );

        CreateRescheduleRequest request =
                new CreateRescheduleRequest(
                        state.getString("proposed_start"),
                        state.getString("reason")
                );

        return originalStart != null
                && originalEnd != null
                && originalStart < originalEnd
                && proposedStart != null
                && proposedEnd != null
                && proposedStart < proposedEnd
                && request.isValid();
    }

    private void handleUnknownResult(
            @Nullable String message
    ) {
        phase = IDLE;

        verifyingOperation = false;

        showOperationNotice(
                fallback(
                        message,
                        "Chưa xác định được kết quả gửi đề xuất."
                )
                        + "\n\nHãy kiểm tra lại danh sách "
                        + "trước khi thực hiện thao tác khác.",
                true
        );

        renderForm();

        renderOperation();
    }

    private boolean matchesPendingCreation(
            @Nullable RescheduleResponse request
    ) {
        if (request == null
                || !request.isValid()
                || !isValidPendingCreation(
                pendingCreation
        )) {
            return false;
        }

        Bundle state =
                pendingCreation;

        if (!request.belongsToBarber(
                state.getString("barber_id")
        ) || !request.belongsToBooking(
                state.getString("booking_id")
        ) || !request.belongsToCustomer(
                state.getString("customer_id")
        )) {
            return false;
        }

        ArrayList<String> existingIds =
                state.getStringArrayList(
                        "existing_ids"
                );

        if (existingIds != null
                && existingIds.contains(
                request.getId()
                        .toLowerCase(Locale.ROOT)
        )) {
            return false;
        }

        return sameTimestamp(
                request.getOriginalStartAt(),
                state.getString("original_start")
        ) && sameTimestamp(
                request.getOriginalEndAt(),
                state.getString("original_end")
        ) && sameTimestamp(
                request.getProposedStartAt(),
                state.getString("proposed_start")
        ) && sameTimestamp(
                request.getProposedEndAt(),
                state.getString("proposed_end")
        ) && Objects.equals(
                CreateRescheduleRequest.normalizeReason(
                        request.getReason()
                ),
                CreateRescheduleRequest.normalizeReason(
                        state.getString("reason")
                )
        );
    }

    private void reconcilePendingCreation() {
        if (pendingCreation == null
                || !listLoaded) {
            return;
        }

        for (RescheduleResponse request : allRequests) {

            if (matchesPendingCreation(request)) {

                pendingCreation = null;

                resetForm();

                showOperationNotice(
                        "Đã tìm thấy đề xuất mới khớp "
                                + "với thông tin vừa gửi. "
                                + "Trạng thái hiện tại: "
                                + displayStatus(
                                request.getStatus()
                        )
                                + ".",
                        false
                );

                renderForm();

                renderOperation();

                return;
            }
        }

        showOperationNotice(
                "Chưa tìm thấy đề xuất mới khớp "
                        + "với thông tin vừa gửi. "
                        + "Kết quả thao tác trước đó "
                        + "vẫn chưa được xác định.",
                true
        );

        renderForm();

        renderOperation();

        if (!resumed || hasActiveDialog()) {
            return;
        }

        Dialog dialog =
                new MaterialAlertDialogBuilder(this)
                        .setTitle(
                                "Chưa xác định được kết quả"
                        )
                        .setMessage(
                                "Danh sách hiện tại chưa có "
                                        + "đề xuất khớp với thông tin "
                                        + "vừa gửi.\n\n"
                                        + "Điều này không bảo đảm "
                                        + "request trước đó đã kết thúc. "
                                        + "Bạn có thể tiếp tục kiểm tra "
                                        + "hoặc quay lại bản nháp "
                                        + "sau khi cân nhắc."
                        )
                        .setNegativeButton(
                                "Kiểm tra sau",
                                null
                        )
                        .setPositiveButton(
                                "Tiếp tục soạn",
                                (value, which) -> {

                                    if (!ensureSession()
                                            || phase != IDLE) {
                                        return;
                                    }

                                    pendingCreation = null;

                                    showOperationNotice(
                                            "Bản nháp đã được mở lại. "
                                                    + "Hãy kiểm tra kỹ danh sách "
                                                    + "trước khi gửi đề xuất mới.",
                                            true
                                    );

                                    if (activeDialog != null) {

                                        activeDialog.dismiss();

                                        activeDialog = null;
                                    }

                                    refreshData(false);
                                }
                        )
                        .create();

        showDialog(dialog);
    }

    private void renderOperation() {
        boolean processing =
                phase == SUBMITTING
                        || verifyingOperation;

        boolean hasPending =
                pendingCreation != null;

        boolean hasNotice =
                normalize(operationNotice) != null;

        visible(
                R.id.layoutBarberRescheduleOperation,
                processing || hasPending || hasNotice
        );

        visible(
                R.id.layoutBarberRescheduleOperationLoading,
                processing
        );

        text(
                R.id.txtBarberRescheduleOperationMessage,
                verifyingOperation
                        ? "Đang kiểm tra lại đề xuất..."
                        : "Đang kiểm tra và gửi đề xuất..."
        );

        TextView notice =
                findViewById(
                        R.id.txtBarberRescheduleOperationError
                );

        notice.setText(
                fallback(operationNotice, "")
        );

        notice.setTextColor(
                ContextCompat.getColor(
                        this,
                        operationNoticeIsError
                                ? R.color.error
                                : R.color.success
                )
        );

        notice.setVisibility(
                hasNotice
                        ? View.VISIBLE
                        : View.GONE
        );

        visible(
                R.id.btnBarberRescheduleVerifyOperation,
                hasPending && !processing
        );

        enabled(
                R.id.btnBarberRescheduleVerifyOperation,
                hasPending
                        && phase == IDLE
                        && !processing
        );
    }

    private void showOperationNotice(
            @Nullable String message,
            boolean error
    ) {
        operationNotice =
                normalize(message);

        operationNoticeIsError =
                error;

        renderOperation();
    }

    private void clearOperationNotice() {
        if (pendingCreation != null) {
            return;
        }

        operationNotice = null;

        operationNoticeIsError = false;

        renderOperation();
    }

    private void clearBookingSelection() {
        serviceRequestVersion++;

        selectedBooking = null;

        bookingId = null;

        bookingSnapshotKey = null;

        serviceName = null;

        proposedDate = null;

        desiredStartAt = null;

        desiredEndAt = null;

        slotError = null;

        bookingError = null;

        clearSlotViews();
    }

    private void resetForm() {
        bindingForm = true;

        clearBookingSelection();

        bookingDate = null;

        edtReason.setText("");

        layoutReason.setError(null);

        bindingForm = false;

        renderForm();
    }

    private void showDatePicker(
            @NonNull String title,
            @Nullable String initialDate,
            @NonNull Consumer<String> onSelected
    ) {
        if (!canEdit() || hasActiveDialog()) {
            return;
        }

        hideKeyboard();

        String minimumDate =
                today();

        String date =
                validDateOrNull(initialDate);

        if (date == null
                || date.compareTo(minimumDate) < 0) {

            date = minimumDate;
        }

        Calendar initial =
                calendarForPicker(date);

        Calendar minimum =
                calendarForPicker(minimumDate);

        DatePickerDialog dialog =
                new DatePickerDialog(
                        this,
                        (picker, year, month, day) -> {

                            if (!canEdit()
                                    || !ensureSession()) {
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

                            if (!AvailabilityResponse.isValidDate(
                                    result
                            ) || result.compareTo(today()) < 0) {

                                showMessage(
                                        "Ngày được chọn không hợp lệ."
                                );

                                return;
                            }

                            onSelected.accept(result);
                        },
                        initial.get(Calendar.YEAR),
                        initial.get(Calendar.MONTH),
                        initial.get(Calendar.DAY_OF_MONTH)
                );

        dialog.getDatePicker().setMinDate(
                minimum.getTimeInMillis()
        );

        dialog.setTitle(title);

        showDialog(dialog);
    }

    private boolean isEligibleBooking(
            @Nullable BookingResponse booking
    ) {
        if (booking == null
                || !booking.isConfirmed()
                || !sameId(
                booking.getBarberId(),
                barberId
        )
                || !RescheduleResponse.isValidUuid(
                booking.getId()
        )
                || !RescheduleResponse.isValidUuid(
                booking.getServiceId()
        )
                || !RescheduleResponse.isValidUuid(
                booking.getCustomerId()
        )
                || !RescheduleResponse.isValidUuid(
                booking.getBranchId()
        )) {
            return false;
        }

        Long start =
                bookingStart(booking);

        Long end =
                bookingEnd(booking);

        if (start == null
                || end == null
                || start >= end
                || start <= System.currentTimeMillis()) {
            return false;
        }

        for (RescheduleResponse request : allRequests) {

            if (request.isPending()
                    && request.belongsToBooking(
                    booking.getId()
            )) {
                return false;
            }
        }

        return true;
    }

    @NonNull
    private String makeBookingKey(
            @NonNull BookingResponse booking
    ) {
        return booking.getId().toLowerCase(Locale.ROOT)
                + "|"
                + booking.getBarberId().toLowerCase(Locale.ROOT)
                + "|"
                + booking.getCustomerId().toLowerCase(Locale.ROOT)
                + "|"
                + booking.getServiceId().toLowerCase(Locale.ROOT)
                + "|"
                + booking.getBranchId().toLowerCase(Locale.ROOT)
                + "|"
                + bookingStart(booking)
                + "|"
                + bookingEnd(booking)
                + "|"
                + booking.getStatus();
    }

    private boolean canEdit() {
        return isScreenAvailable()
                && hasValidSession()
                && phase == IDLE
                && listLoaded
                && pendingCreation == null
                && RescheduleResponse.isValidUuid(
                barberId
        );
    }

    private boolean canApplyResult(
            long expectedVersion
    ) {
        return isScreenAvailable()
                && requestVersion == expectedVersion
                && ensureSession();
    }

    @NonNull
    private <T> BarberRescheduleRemoteRepository.ResultCallback<T>
    readCallback(
            long expectedVersion,
            @NonNull Consumer<T> success,
            @NonNull Consumer<String> error
    ) {
        return new BarberRescheduleRemoteRepository
                .ResultCallback<T>() {

            @Override
            public void onSuccess(
                    @NonNull T data
            ) {
                runOnUiThread(() -> {

                    if (canApplyResult(expectedVersion)) {
                        success.accept(data);
                    }
                });
            }

            @Override
            public void onError(
                    @NonNull String message
            ) {
                runOnUiThread(() -> {

                    if (canApplyResult(expectedVersion)) {
                        error.accept(message);
                    }
                });
            }
        };
    }

    private boolean isScreenAvailable() {
        return !isFinishing()
                && !isDestroyed()
                && !redirectingToLogin;
    }

    private boolean hasValidSession() {
        if (sessionManager == null
                || screenSession == null) {
            return false;
        }

        SessionManager.SessionSnapshot current =
                sessionManager.getSessionSnapshot();

        return current != null
                && current.isAuthenticated()
                && SessionManager.ROLE_BARBER.equals(
                current.getUserRole()
        )
                && RescheduleResponse.isValidUuid(
                current.getUserId()
        )
                && sessionManager.isCurrentSession(
                screenSession
        );
    }

    private boolean ensureSession() {
        if (!isScreenAvailable()) {
            return false;
        }

        if (hasValidSession()) {
            return true;
        }

        requestVersion++;

        serviceRequestVersion++;

        handler.removeCallbacksAndMessages(null);

        allRequests =
                Collections.emptyList();

        availableSlots =
                Collections.emptyList();

        selectedBooking = null;

        selectedSlot = null;

        pendingCreation = null;

        if (rescheduleAdapter != null) {
            rescheduleAdapter.submitList(null);
        }

        if (sessionManager != null
                && sessionManager.hasAuthenticatedSession()) {

            finish();

        } else {

            openLogin();
        }

        return false;
    }

    private void openLogin() {
        if (!isScreenAvailable()) {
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

    private void requestExit() {
        if (!ensureSession()
                || hasActiveDialog()) {
            return;
        }

        if (phase == SUBMITTING
                || verifyingOperation) {

            showMessage(
                    "Đang xử lý đề xuất. "
                            + "Vui lòng hoàn tất thao tác."
            );

            return;
        }

        boolean hasDraft =
                bookingId != null
                        || proposedDate != null
                        || desiredStartAt != null
                        || normalize(getReason()) != null;

        boolean unknown =
                pendingCreation != null;

        if (!hasDraft && !unknown) {

            finish();

            return;
        }

        hideKeyboard();

        Dialog dialog =
                new MaterialAlertDialogBuilder(this)
                        .setTitle(
                                unknown
                                        ? "Rời màn hình?"
                                        : "Bỏ thông tin đang nhập?"
                        )
                        .setMessage(
                                unknown
                                        ? "Kết quả gửi đề xuất "
                                          + "chưa được xác nhận. "
                                          + "Dữ liệu trên hệ thống "
                                          + "có thể đã thay đổi. "
                                          + "Bạn có muốn rời màn hình?"
                                        : "Thông tin đề xuất chưa gửi "
                                          + "sẽ không được lưu lại. "
                                          + "Bạn có muốn rời màn hình?"
                        )
                        .setNegativeButton(
                                "Ở lại",
                                null
                        )
                        .setPositiveButton(
                                "Rời khỏi",
                                (value, which) ->
                                        finish()
                        )
                        .create();

        showDialog(dialog);
    }

    private boolean hasActiveDialog() {
        return activeDialog != null
                && activeDialog.isShowing();
    }

    private void showDialog(
            @NonNull Dialog dialog
    ) {
        if (!resumed
                || !isScreenAvailable()
                || hasActiveDialog()) {
            return;
        }

        activeDialog = dialog;

        dialog.setOnDismissListener(
                value -> {

                    if (activeDialog == dialog) {
                        activeDialog = null;
                    }
                }
        );

        dialog.show();
    }

    private void hideKeyboard() {
        View focused =
                getCurrentFocus();

        if (focused == null) {
            return;
        }

        InputMethodManager manager =
                (InputMethodManager) getSystemService(
                        Context.INPUT_METHOD_SERVICE
                );

        if (manager != null) {

            manager.hideSoftInputFromWindow(
                    focused.getWindowToken(),
                    0
            );
        }

        focused.clearFocus();
    }

    @NonNull
    private String getReason() {
        return edtReason == null
                || edtReason.getText() == null
                ? ""
                : edtReason.getText().toString();
    }

    @Nullable
    private static Long bookingStart(
            @NonNull BookingResponse booking
    ) {
        return CreateRescheduleRequest.parseIsoTimestamp(
                booking.getStartAt()
        );
    }

    @Nullable
    private static Long bookingEnd(
            @NonNull BookingResponse booking
    ) {
        return CreateRescheduleRequest.parseIsoTimestamp(
                booking.getEndAt()
        );
    }

    private static boolean sameTimestamp(
            @Nullable String first,
            @Nullable String second
    ) {
        Long firstTime =
                CreateRescheduleRequest.parseIsoTimestamp(
                        first
                );

        Long secondTime =
                CreateRescheduleRequest.parseIsoTimestamp(
                        second
                );

        return firstTime != null
                && secondTime != null
                && firstTime.equals(secondTime);
    }

    @NonNull
    private static Calendar calendarForPicker(
            @NonNull String date
    ) {
        Calendar calendar =
                Calendar.getInstance();

        calendar.clear();

        calendar.set(
                Integer.parseInt(
                        date.substring(0, 4)
                ),
                Integer.parseInt(
                        date.substring(5, 7)
                ) - 1,
                Integer.parseInt(
                        date.substring(8, 10)
                ),
                0,
                0,
                0
        );

        return calendar;
    }

    @NonNull
    private static String today() {
        return formatTimestamp(
                System.currentTimeMillis(),
                "yyyy-MM-dd"
        );
    }

    @Nullable
    private static String validDateOrNull(
            @Nullable String value
    ) {
        return AvailabilityResponse.isValidDate(value)
                ? value
                : null;
    }

    @Nullable
    private static String validUuidOrNull(
            @Nullable String value
    ) {
        return RescheduleResponse.isValidUuid(value)
                ? value
                : null;
    }

    @NonNull
    private static String displayDate(
            @Nullable String date
    ) {
        if (!AvailabilityResponse.isValidDate(date)) {
            return "—";
        }

        return date.substring(8, 10)
                + "/"
                + date.substring(5, 7)
                + "/"
                + date.substring(0, 4);
    }

    @NonNull
    private static String formatTimestamp(
            @Nullable Long timestamp,
            @NonNull String pattern
    ) {
        if (timestamp == null) {
            return "—";
        }

        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        pattern,
                        VIETNAM_LOCALE
                );

        formatter.setTimeZone(
                VIETNAM_TIME_ZONE
        );

        return formatter.format(
                new Date(timestamp)
        );
    }

    @NonNull
    private static String formatRange(
            @Nullable Long start,
            @Nullable Long end
    ) {
        if (start == null
                || end == null
                || start >= end) {
            return "—";
        }

        String startDate =
                formatTimestamp(
                        start,
                        "dd/MM/yyyy"
                );

        String endDate =
                formatTimestamp(
                        end,
                        "dd/MM/yyyy"
                );

        if (startDate.equals(endDate)) {

            return formatTimestamp(start, "HH:mm")
                    + " – "
                    + formatTimestamp(end, "HH:mm");
        }

        return formatTimestamp(
                start,
                "dd/MM/yyyy HH:mm"
        ) + " – " + formatTimestamp(
                end,
                "dd/MM/yyyy HH:mm"
        );
    }

    @NonNull
    private static String displayStatus(
            @Nullable String status
    ) {
        if (RescheduleResponse.STATUS_PENDING.equals(status)) {

            return "Chờ phản hồi";

        } else if (RescheduleResponse.STATUS_ACCEPTED.equals(status)) {

            return "Đã chấp nhận";

        } else if (RescheduleResponse.STATUS_REJECTED.equals(status)) {

            return "Đã từ chối";

        } else if (RescheduleResponse.STATUS_CANCELLED.equals(status)) {

            return "Đã hủy";
        }

        return "Không xác định";
    }

    private static boolean sameId(
            @Nullable String first,
            @Nullable String second
    ) {
        return first != null
                && second != null
                && first.equalsIgnoreCase(second);
    }

    @Nullable
    private static String normalize(
            @Nullable String value
    ) {
        if (value == null
                || value.trim().isEmpty()) {
            return null;
        }

        return value.trim();
    }

    @NonNull
    private static String fallback(
            @Nullable String value,
            @NonNull String defaultValue
    ) {
        String normalized =
                normalize(value);

        return normalized == null
                ? defaultValue
                : normalized;
    }

    private void text(
            int id,
            @Nullable String value
    ) {
        TextView textView =
                findViewById(id);

        textView.setText(value);
    }

    private void visible(
            int id,
            boolean visible
    ) {
        findViewById(id).setVisibility(
                visible
                        ? View.VISIBLE
                        : View.GONE
        );
    }

    private void enabled(
            int id,
            boolean enabled
    ) {
        findViewById(id).setEnabled(enabled);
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
}