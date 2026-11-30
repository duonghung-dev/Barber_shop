
package com.example.barber_shop.ui.admin.booking;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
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
import com.example.barber_shop.data.model.Booking;
import com.example.barber_shop.data.repository.BookingRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.text.NumberFormat;
import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AdminBookingDetailActivity extends AppCompatActivity {

    public static final String EXTRA_BOOKING_CODE =
            "extra_admin_booking_code";

    private static final String TAG =
            "AdminBookingDetailActivity";

    private static final String STATE_BOOKING_CODE =
            "state_admin_booking_detail_code";

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    private SessionManager sessionManager;

    private MaterialToolbar toolbarAdminBookingDetail;

    private NestedScrollView scrollAdminBookingDetail;

    private MaterialCardView cardAdminBookingDetailStatus;

    private TextView txtAdminBookingDetailCode;
    private TextView txtAdminBookingDetailStatus;

    private TextView txtAdminBookingDetailCustomerName;
    private TextView txtAdminBookingDetailCustomerId;
    private TextView txtAdminBookingDetailCustomerPhone;

    private TextView txtAdminBookingDetailBranchName;
    private TextView txtAdminBookingDetailBranchId;

    private TextView txtAdminBookingDetailServiceName;
    private TextView txtAdminBookingDetailServiceId;

    private TextView txtAdminBookingDetailBarberName;
    private TextView txtAdminBookingDetailBarberId;

    private TextView txtAdminBookingDetailDate;
    private TextView txtAdminBookingDetailTime;
    private TextView txtAdminBookingDetailDuration;
    private TextView txtAdminBookingDetailCreatedAt;
    private TextView txtAdminBookingDetailTotalPrice;

    private TextView txtAdminBookingDetailActionHint;
    private TextView txtAdminBookingDetailErrorMessage;

    private MaterialButton btnAdminBookingDetailConfirm;
    private MaterialButton btnAdminBookingDetailComplete;
    private MaterialButton btnAdminBookingDetailCancel;
    private MaterialButton btnAdminBookingDetailRetry;

    private View layoutAdminBookingDetailCustomerPhone;
    private View layoutAdminBookingDetailLoading;
    private View layoutAdminBookingDetailError;
    private View layoutAdminBookingDetailActions;

    private String bookingCode = "";

    @Nullable
    private Booking currentBooking;

    private int requestVersion;

    private boolean viewsInitialized;
    private boolean hasResumedOnce;
    private boolean redirectingToLogin;
    private boolean loading;
    private boolean processingAction;

    private enum ContentState {
        LOADING,
        CONTENT,
        ERROR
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
            bookingCode = safeString(
                    savedInstanceState.getString(
                            STATE_BOOKING_CODE
                    )
            );
        }

        if (bookingCode.trim().isEmpty()) {
            Intent intent = getIntent();

            if (intent != null) {
                bookingCode = safeString(
                        intent.getStringExtra(
                                EXTRA_BOOKING_CODE
                        )
                );
            }
        }

        bookingCode = bookingCode.trim();

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_admin_booking_detail
        );

        setupWindowInsets();
        initViews();
        setupListeners();

        viewsInitialized = true;

        if (bookingCode.isEmpty()) {
            showError(
                    "Không nhận được mã Booking. "
                            + "Vui lòng quay lại danh sách lịch hẹn."
            );
            return;
        }

        loadBooking();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (!viewsInitialized
                || redirectingToLogin) {
            return;
        }

        if (!ensureAdminSession()) {
            return;
        }

        if (hasResumedOnce
                && !processingAction) {
            loadBooking();
        }

        hasResumedOnce = true;
    }

    private void setupWindowInsets() {
        View root = findViewById(
                R.id.adminBookingDetailRoot
        );

        int left = root.getPaddingLeft();
        int top = root.getPaddingTop();
        int right = root.getPaddingRight();
        int bottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (view, windowInsets) -> {

                    Insets insets = windowInsets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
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
        toolbarAdminBookingDetail = findViewById(
                R.id.toolbarAdminBookingDetail
        );

        scrollAdminBookingDetail = findViewById(
                R.id.scrollAdminBookingDetail
        );

        cardAdminBookingDetailStatus = findViewById(
                R.id.cardAdminBookingDetailStatus
        );

        txtAdminBookingDetailCode = findViewById(
                R.id.txtAdminBookingDetailCode
        );

        txtAdminBookingDetailStatus = findViewById(
                R.id.txtAdminBookingDetailStatus
        );

        txtAdminBookingDetailCustomerName = findViewById(
                R.id.txtAdminBookingDetailCustomerName
        );

        txtAdminBookingDetailCustomerId = findViewById(
                R.id.txtAdminBookingDetailCustomerId
        );

        txtAdminBookingDetailCustomerPhone = findViewById(
                R.id.txtAdminBookingDetailCustomerPhone
        );

        txtAdminBookingDetailBranchName = findViewById(
                R.id.txtAdminBookingDetailBranchName
        );

        txtAdminBookingDetailBranchId = findViewById(
                R.id.txtAdminBookingDetailBranchId
        );

        txtAdminBookingDetailServiceName = findViewById(
                R.id.txtAdminBookingDetailServiceName
        );

        txtAdminBookingDetailServiceId = findViewById(
                R.id.txtAdminBookingDetailServiceId
        );

        txtAdminBookingDetailBarberName = findViewById(
                R.id.txtAdminBookingDetailBarberName
        );

        txtAdminBookingDetailBarberId = findViewById(
                R.id.txtAdminBookingDetailBarberId
        );

        txtAdminBookingDetailDate = findViewById(
                R.id.txtAdminBookingDetailDate
        );

        txtAdminBookingDetailTime = findViewById(
                R.id.txtAdminBookingDetailTime
        );

        txtAdminBookingDetailDuration = findViewById(
                R.id.txtAdminBookingDetailDuration
        );

        txtAdminBookingDetailCreatedAt = findViewById(
                R.id.txtAdminBookingDetailCreatedAt
        );

        txtAdminBookingDetailTotalPrice = findViewById(
                R.id.txtAdminBookingDetailTotalPrice
        );

        txtAdminBookingDetailActionHint = findViewById(
                R.id.txtAdminBookingDetailActionHint
        );

        txtAdminBookingDetailErrorMessage = findViewById(
                R.id.txtAdminBookingDetailErrorMessage
        );

        btnAdminBookingDetailConfirm = findViewById(
                R.id.btnAdminBookingDetailConfirm
        );

        btnAdminBookingDetailComplete = findViewById(
                R.id.btnAdminBookingDetailComplete
        );

        btnAdminBookingDetailCancel = findViewById(
                R.id.btnAdminBookingDetailCancel
        );

        btnAdminBookingDetailRetry = findViewById(
                R.id.btnAdminBookingDetailRetry
        );

        layoutAdminBookingDetailCustomerPhone = findViewById(
                R.id.layoutAdminBookingDetailCustomerPhone
        );

        layoutAdminBookingDetailLoading = findViewById(
                R.id.layoutAdminBookingDetailLoading
        );

        layoutAdminBookingDetailError = findViewById(
                R.id.layoutAdminBookingDetailError
        );

        layoutAdminBookingDetailActions = findViewById(
                R.id.layoutAdminBookingDetailActions
        );
    }

    private void setupListeners() {
        toolbarAdminBookingDetail.setNavigationOnClickListener(
                view -> finish()
        );

        btnAdminBookingDetailRetry.setOnClickListener(
                view -> loadBooking()
        );

        btnAdminBookingDetailConfirm.setOnClickListener(
                view -> confirmStatusChange(
                        Booking.STATUS_CONFIRMED
                )
        );

        btnAdminBookingDetailComplete.setOnClickListener(
                view -> confirmStatusChange(
                        Booking.STATUS_COMPLETED
                )
        );

        btnAdminBookingDetailCancel.setOnClickListener(
                view -> confirmStatusChange(
                        Booking.STATUS_CANCELLED
                )
        );
    }

    private void loadBooking() {
        if (!ensureAdminSession()
                || executor.isShutdown()
                || loading
                || processingAction) {
            return;
        }

        if (bookingCode.isEmpty()) {
            showError(
                    "Không có mã Booking để tra cứu."
            );
            return;
        }

        int currentRequest = ++requestVersion;

        loading = true;
        currentBooking = null;

        setContentState(
                ContentState.LOADING
        );

        executor.execute(() -> {
            try {
                Booking booking =
                        BookingRepository.findBookingForAdminByCode(
                                getApplicationContext(),
                                bookingCode
                        );

                runOnUiThread(() -> {
                    if (!canHandleResult(currentRequest)) {
                        return;
                    }

                    loading = false;

                    if (booking == null) {
                        showError(
                                "Không tìm thấy lịch hẹn có mã "
                                        + bookingCode
                                        + "."
                        );
                        return;
                    }

                    currentBooking = booking;

                    bindBooking(booking);

                    setContentState(
                            ContentState.CONTENT
                    );

                });

            } catch (RuntimeException exception) {
                Log.e(
                        TAG,
                        "Không thể tải chi tiết Booking.",
                        exception
                );

                runOnUiThread(() -> {
                    if (!canHandleResult(currentRequest)) {
                        return;
                    }

                    loading = false;
                    currentBooking = null;

                    if (!ensureAdminSession()) {
                        return;
                    }

                    showError(
                            "Không thể tải chi tiết lịch hẹn. "
                                    + "Vui lòng thử lại."
                    );
                });
            }
        });
    }

    private void bindBooking(
            @NonNull Booking booking
    ) {
        txtAdminBookingDetailCode.setText(
                displayText(
                        booking.getBookingCode(),
                        "—"
                )
        );

        bindStatus(booking);
        bindCustomer(booking);
        bindServiceInfo(booking);
        bindTimeInfo(booking);
        bindPrice(booking);
        updateActions(booking);
    }

    private void bindStatus(
            @NonNull Booking booking
    ) {
        String status = booking.getStatus();

        txtAdminBookingDetailStatus.setText(
                booking.getStatusDisplayName()
        );

        int statusColor = getStatusColor(status);

        int surfaceColor = ContextCompat.getColor(
                this,
                R.color.surface
        );

        txtAdminBookingDetailStatus.setTextColor(
                statusColor
        );

        cardAdminBookingDetailStatus.setCardBackgroundColor(
                ColorUtils.blendARGB(
                        surfaceColor,
                        statusColor,
                        0.12f
                )
        );
    }

    private void bindCustomer(
            @NonNull Booking booking
    ) {
        String customerId = displayText(
                booking.getCustomerId(),
                "Chưa xác định"
        );

        txtAdminBookingDetailCustomerId.setText(
                customerId
        );

        txtAdminBookingDetailCustomerName.setText(
                "Khách hàng (ID: "
                        + customerId
                        + ")"
        );

        txtAdminBookingDetailCustomerPhone.setText("");

        layoutAdminBookingDetailCustomerPhone.setVisibility(
                View.GONE
        );
    }

    private void bindServiceInfo(
            @NonNull Booking booking
    ) {
        txtAdminBookingDetailBranchName.setText(
                displayText(
                        booking.getBranchName(),
                        "Chưa xác định"
                )
        );

        txtAdminBookingDetailBranchId.setText(
                "Mã chi nhánh: "
                        + displayText(
                        booking.getBranchId(),
                        "—"
                )
        );

        txtAdminBookingDetailServiceName.setText(
                displayText(
                        booking.getServiceName(),
                        "Chưa xác định"
                )
        );

        txtAdminBookingDetailServiceId.setText(
                "Mã dịch vụ: "
                        + displayText(
                        booking.getServiceId(),
                        "—"
                )
        );

        txtAdminBookingDetailBarberName.setText(
                displayText(
                        booking.getBarberName(),
                        "Chưa xác định"
                )
        );

        txtAdminBookingDetailBarberId.setText(
                "Mã Barber: "
                        + displayText(
                        booking.getBarberId(),
                        "—"
                )
        );
    }

    private void bindTimeInfo(
            @NonNull Booking booking
    ) {
        txtAdminBookingDetailDate.setText(
                formatBookingDate(
                        booking.getBookingDate()
                )
        );

        txtAdminBookingDetailTime.setText(
                displayText(
                        booking.getBookingTime(),
                        "—"
                )
        );

        txtAdminBookingDetailDuration.setText(
                booking.getDurationMinutes()
                        + " phút"
        );

        txtAdminBookingDetailCreatedAt.setText(
                formatCreatedAt(
                        booking.getCreatedAtMillis()
                )
        );
    }

    private void bindPrice(
            @NonNull Booking booking
    ) {
        txtAdminBookingDetailTotalPrice.setText(
                formatCurrency(
                        booking.getTotalPrice()
                )
        );
    }

    private void updateActions(
            @NonNull Booking booking
    ) {
        btnAdminBookingDetailConfirm.setVisibility(
                View.GONE
        );

        btnAdminBookingDetailComplete.setVisibility(
                View.GONE
        );

        btnAdminBookingDetailCancel.setVisibility(
                View.GONE
        );

        layoutAdminBookingDetailActions.setVisibility(
                View.GONE
        );

        if (processingAction || loading) {
            return;
        }

        long startMillis = getBookingStartMillis(
                booking
        );

        if (startMillis <= 0L
                || booking.getDurationMinutes() <= 0) {
            return;
        }

        long now = System.currentTimeMillis();

        long endMillis = startMillis
                + booking.getDurationMinutes() * 60_000L;

        String status = booking.getStatus();

        boolean showConfirm = false;
        boolean showComplete = false;
        boolean showCancel = false;

        if (Booking.STATUS_PENDING.equals(status)) {
            if (startMillis > now) {
                showConfirm = true;
                showCancel = true;
            }
        } else if (Booking.STATUS_CONFIRMED.equals(status)) {
            if (startMillis > now) {
                showCancel = true;
            }

            if (endMillis <= now) {
                showComplete = true;
            }
        }

        btnAdminBookingDetailConfirm.setVisibility(
                showConfirm ? View.VISIBLE : View.GONE
        );

        btnAdminBookingDetailComplete.setVisibility(
                showComplete ? View.VISIBLE : View.GONE
        );

        btnAdminBookingDetailCancel.setVisibility(
                showCancel ? View.VISIBLE : View.GONE
        );

        boolean hasActions =
                showConfirm || showComplete || showCancel;

        layoutAdminBookingDetailActions.setVisibility(
                hasActions ? View.VISIBLE : View.GONE
        );

        if (showConfirm) {
            txtAdminBookingDetailActionHint.setText(
                    "Bạn có thể xác nhận hoặc hủy lịch hẹn đang chờ."
            );
        } else if (showComplete) {
            txtAdminBookingDetailActionHint.setText(
                    "Dịch vụ đã qua thời điểm kết thúc. "
                            + "Bạn có thể đánh dấu hoàn thành."
            );
        } else if (showCancel) {
            txtAdminBookingDetailActionHint.setText(
                    "Lịch hẹn đã xác nhận và chưa đến giờ bắt đầu."
            );
        }
    }

    private void confirmStatusChange(
            @NonNull String newStatus
    ) {
        if (!ensureAdminSession()
                || loading
                || processingAction) {
            return;
        }

        Booking booking = currentBooking;

        if (booking == null) {
            showMessage(
                    "Không có dữ liệu lịch hẹn để cập nhật."
            );
            return;
        }

        String title;
        String message;
        String actionText;

        if (Booking.STATUS_CONFIRMED.equals(newStatus)) {
            title = "Xác nhận lịch hẹn";
            message = "Bạn có chắc chắn muốn xác nhận lịch hẹn "
                    + booking.getBookingCode()
                    + " không?";
            actionText = "Xác nhận";

        } else if (Booking.STATUS_COMPLETED.equals(newStatus)) {
            title = "Hoàn thành lịch hẹn";
            message = "Bạn có chắc chắn dịch vụ của lịch hẹn "
                    + booking.getBookingCode()
                    + " đã hoàn thành?";
            actionText = "Hoàn thành";

        } else if (Booking.STATUS_CANCELLED.equals(newStatus)) {
            title = "Hủy lịch hẹn";
            message = "Bạn có chắc chắn muốn hủy lịch hẹn "
                    + booking.getBookingCode()
                    + "?\n\n"
                    + "Thao tác này sẽ cập nhật trạng thái "
                    + "Booking và không thể hoàn tác.";
            actionText = "Hủy lịch";

        } else {
            return;
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setMessage(message)
                .setNegativeButton(
                        "Quay lại",
                        (dialog, which) -> dialog.dismiss()
                )
                .setPositiveButton(
                        actionText,
                        (dialog, which) -> updateBookingStatus(
                                newStatus
                        )
                )
                .show();
    }

    private void updateBookingStatus(
            @NonNull String newStatus
    ) {
        if (!ensureAdminSession()
                || executor.isShutdown()
                || loading
                || processingAction
                || currentBooking == null) {
            return;
        }

        int currentRequest = ++requestVersion;

        processingAction = true;

        setContentState(
                ContentState.LOADING
        );

        executor.execute(() -> {
            try {
                BookingRepository.BookingResult result =
                        BookingRepository.updateBookingStatusForAdmin(
                                getApplicationContext(),
                                bookingCode,
                                newStatus
                        );

                runOnUiThread(() -> {
                    if (!canHandleResult(currentRequest)) {
                        return;
                    }

                    processingAction = false;

                    if (!result.isSuccess()) {
                        showActionError(
                                result.getMessage()
                        );
                        return;
                    }

                    showMessage(
                            displayText(
                                    result.getMessage(),
                                    "Cập nhật lịch hẹn thành công."
                            )
                    );

                    loadBooking();
                });

            } catch (RuntimeException exception) {
                Log.e(
                        TAG,
                        "Không thể cập nhật trạng thái Booking.",
                        exception
                );

                runOnUiThread(() -> {
                    if (!canHandleResult(currentRequest)) {
                        return;
                    }

                    processingAction = false;

                    if (!ensureAdminSession()) {
                        return;
                    }

                    showActionError(
                            "Không thể cập nhật trạng thái lịch hẹn. "
                                    + "Vui lòng thử lại."
                    );
                });
            }
        });
    }

    private void showActionError(
            @Nullable String message
    ) {
        if (currentBooking != null) {
            setContentState(
                    ContentState.CONTENT
            );

            updateActions(
                    currentBooking
            );
        } else {
            showError(
                    "Không thể tải lại dữ liệu lịch hẹn."
            );
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle("Không thể cập nhật")
                .setMessage(
                        displayText(
                                message,
                                "Thao tác cập nhật không thành công."
                        )
                )
                .setPositiveButton(
                        "Đóng",
                        (dialog, which) -> loadBooking()
                )
                .show();
    }

    private void showError(
            @NonNull String message
    ) {
        txtAdminBookingDetailErrorMessage.setText(
                message
        );

        btnAdminBookingDetailRetry.setVisibility(
                bookingCode.isEmpty()
                        ? View.GONE
                        : View.VISIBLE
        );

        setContentState(
                ContentState.ERROR
        );
    }

    private void setContentState(
            @NonNull ContentState state
    ) {
        layoutAdminBookingDetailLoading.setVisibility(
                state == ContentState.LOADING
                        ? View.VISIBLE
                        : View.GONE
        );

        scrollAdminBookingDetail.setVisibility(
                state == ContentState.CONTENT
                        ? View.VISIBLE
                        : View.GONE
        );

        layoutAdminBookingDetailError.setVisibility(
                state == ContentState.ERROR
                        ? View.VISIBLE
                        : View.GONE
        );

        if (state != ContentState.CONTENT) {
            layoutAdminBookingDetailActions.setVisibility(
                    View.GONE
            );
        }
    }

    private int getStatusColor(
            @Nullable String status
    ) {
        int colorResource;

        if (Booking.STATUS_PENDING.equals(status)) {
            colorResource = R.color.status_pending;
        } else if (Booking.STATUS_CONFIRMED.equals(status)) {
            colorResource = R.color.status_confirmed;
        } else if (Booking.STATUS_COMPLETED.equals(status)) {
            colorResource = R.color.status_completed;
        } else if (Booking.STATUS_CANCELLED.equals(status)) {
            colorResource = R.color.status_cancelled;
        } else {
            colorResource = R.color.text_secondary;
        }

        return ContextCompat.getColor(
                this,
                colorResource
        );
    }

    private static long getBookingStartMillis(
            @NonNull Booking booking
    ) {
        String date = normalizeText(
                booking.getBookingDate()
        );

        String time = normalizeText(
                booking.getBookingTime()
        );

        if (date == null || time == null) {
            return -1L;
        }

        String text = date + " " + time;

        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        "yyyy-MM-dd HH:mm",
                        Locale.US
                );

        formatter.setLenient(false);

        ParsePosition position =
                new ParsePosition(0);

        Date parsed = formatter.parse(
                text,
                position
        );

        if (parsed == null
                || position.getIndex() != text.length()) {
            return -1L;
        }

        return parsed.getTime();
    }

    @NonNull
    private static String formatBookingDate(
            @Nullable String isoDate
    ) {
        String date = normalizeText(isoDate);

        if (date == null) {
            return "—";
        }

        SimpleDateFormat source =
                new SimpleDateFormat(
                        "yyyy-MM-dd",
                        Locale.US
                );

        source.setLenient(false);

        ParsePosition position =
                new ParsePosition(0);

        Date parsed = source.parse(
                date,
                position
        );

        if (parsed == null
                || position.getIndex() != date.length()) {
            return date;
        }

        return new SimpleDateFormat(
                "dd/MM/yyyy",
                VIETNAM_LOCALE
        ).format(parsed);
    }

    @NonNull
    private static String formatCreatedAt(
            long createdAtMillis
    ) {
        if (createdAtMillis <= 0L) {
            return "Chưa xác định";
        }

        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        "HH:mm - dd/MM/yyyy",
                        VIETNAM_LOCALE
                );

        return formatter.format(
                new Date(createdAtMillis)
        );
    }

    @NonNull
    private static String formatCurrency(
            long amount
    ) {
        NumberFormat formatter =
                NumberFormat.getNumberInstance(
                        VIETNAM_LOCALE
                );

        formatter.setMaximumFractionDigits(0);
        formatter.setMinimumFractionDigits(0);

        return formatter.format(amount) + " ₫";
    }

    @NonNull
    private static String displayText(
            @Nullable String value,
            @NonNull String fallback
    ) {
        String normalized = normalizeText(value);

        return normalized == null
                ? fallback
                : normalized;
    }

    @Nullable
    private static String normalizeText(
            @Nullable String value
    ) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }

        return value.trim();
    }

    @NonNull
    private static String safeString(
            @Nullable String value
    ) {
        return value == null ? "" : value;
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

    private boolean canHandleResult(
            int version
    ) {
        return version == requestVersion
                && !isFinishing()
                && !isDestroyed()
                && !redirectingToLogin
                && ensureAdminSession();
    }

    private boolean ensureAdminSession() {
        if (sessionManager != null
                && sessionManager.isAdmin()
                && normalizeText(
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

    @Override
    protected void onSaveInstanceState(
            @NonNull Bundle outState
    ) {
        outState.putString(
                STATE_BOOKING_CODE,
                bookingCode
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
