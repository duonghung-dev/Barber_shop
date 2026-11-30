
package com.example.barber_shop.ui.admin.customer;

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
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.model.Booking;
import com.example.barber_shop.data.model.User;
import com.example.barber_shop.data.repository.BookingRepository;
import com.example.barber_shop.data.repository.UserRepository;
import com.example.barber_shop.ui.admin.booking.AdminBookingDetailActivity;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AdminCustomerDetailActivity extends AppCompatActivity {

    public static final String EXTRA_CUSTOMER_ID =
            "extra_admin_customer_id";

    private static final String TAG = "AdminCustomerDetail";

    private static final String STATE_CUSTOMER_ID =
            "state_admin_customer_id";

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    private SessionManager sessionManager;
    private AdminCustomerBookingAdapter bookingAdapter;

    private MaterialToolbar toolbarCustomerDetail;

    private View scrollCustomerDetail;
    private View layoutLoading;
    private View layoutNotFound;
    private View layoutError;
    private View layoutHistoryEmpty;

    private TextView txtCustomerName;
    private TextView txtCustomerCode;
    private TextView txtCustomerEmail;
    private TextView txtCustomerPhone;

    private TextView txtTotalBookings;
    private TextView txtActiveBookings;
    private TextView txtCompletedBookings;
    private TextView txtCancelledBookings;
    private TextView txtHistoryCount;
    private TextView txtErrorMessage;

    private RecyclerView recyclerBookings;

    private MaterialButton btnBackToList;
    private MaterialButton btnRetry;

    private String customerId = "";

    private int requestVersion = 0;

    private boolean viewsInitialized = false;
    private boolean hasResumedOnce = false;
    private boolean redirectingToLogin = false;
    private boolean loading = false;

    private enum ContentState {
        LOADING,
        CONTENT,
        NOT_FOUND,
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

        readCustomerId(savedInstanceState);

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_admin_customer_detail
        );

        setupWindowInsets();
        initViews();
        setupRecyclerView();
        setupListeners();

        viewsInitialized = true;

        if (customerId.isEmpty()) {
            setContentState(ContentState.NOT_FOUND);
            return;
        }

        loadCustomerDetail();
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

        if (hasResumedOnce && !customerId.isEmpty()) {
            loadCustomerDetail();
        }

        hasResumedOnce = true;
    }

    private void readCustomerId(
            @Nullable Bundle savedInstanceState
    ) {
        if (savedInstanceState != null) {
            customerId = safeString(
                    savedInstanceState.getString(
                            STATE_CUSTOMER_ID
                    )
            );
        }

        if (customerId.trim().isEmpty()) {
            Intent intent = getIntent();

            if (intent != null) {
                customerId = safeString(
                        intent.getStringExtra(
                                EXTRA_CUSTOMER_ID
                        )
                );
            }
        }

        customerId = customerId.trim();
    }

    private void setupWindowInsets() {
        View root = findViewById(
                R.id.adminCustomerDetailRoot
        );

        final int initialLeft = root.getPaddingLeft();
        final int initialTop = root.getPaddingTop();
        final int initialRight = root.getPaddingRight();
        final int initialBottom = root.getPaddingBottom();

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
        toolbarCustomerDetail = findViewById(
                R.id.toolbarAdminCustomerDetail
        );

        scrollCustomerDetail = findViewById(
                R.id.scrollAdminCustomerDetail
        );

        layoutLoading = findViewById(
                R.id.layoutAdminCustomerDetailLoading
        );

        layoutNotFound = findViewById(
                R.id.layoutAdminCustomerDetailNotFound
        );

        layoutError = findViewById(
                R.id.layoutAdminCustomerDetailError
        );

        layoutHistoryEmpty = findViewById(
                R.id.layoutAdminCustomerDetailHistoryEmpty
        );

        txtCustomerName = findViewById(
                R.id.txtAdminCustomerDetailName
        );

        txtCustomerCode = findViewById(
                R.id.txtAdminCustomerDetailCode
        );

        txtCustomerEmail = findViewById(
                R.id.txtAdminCustomerDetailEmail
        );

        txtCustomerPhone = findViewById(
                R.id.txtAdminCustomerDetailPhone
        );

        txtTotalBookings = findViewById(
                R.id.txtAdminCustomerDetailTotalBookings
        );

        txtActiveBookings = findViewById(
                R.id.txtAdminCustomerDetailActiveBookings
        );

        txtCompletedBookings = findViewById(
                R.id.txtAdminCustomerDetailCompletedBookings
        );

        txtCancelledBookings = findViewById(
                R.id.txtAdminCustomerDetailCancelledBookings
        );

        txtHistoryCount = findViewById(
                R.id.txtAdminCustomerDetailHistoryCount
        );

        txtErrorMessage = findViewById(
                R.id.txtAdminCustomerDetailErrorMessage
        );

        recyclerBookings = findViewById(
                R.id.recyclerAdminCustomerDetailBookings
        );

        btnBackToList = findViewById(
                R.id.btnAdminCustomerDetailBackToList
        );

        btnRetry = findViewById(
                R.id.btnAdminCustomerDetailRetry
        );
    }

    private void setupRecyclerView() {
        bookingAdapter = new AdminCustomerBookingAdapter(
                this::openBookingDetail
        );

        recyclerBookings.setLayoutManager(
                new LinearLayoutManager(this)
        );

        recyclerBookings.setAdapter(bookingAdapter);

        recyclerBookings.setNestedScrollingEnabled(false);
        recyclerBookings.setHasFixedSize(false);
    }

    private void setupListeners() {
        toolbarCustomerDetail.setNavigationOnClickListener(
                view -> finish()
        );

        btnBackToList.setOnClickListener(
                view -> finish()
        );

        btnRetry.setOnClickListener(
                view -> loadCustomerDetail()
        );
    }

    private void loadCustomerDetail() {
        if (!ensureAdminSession()
                || executor.isShutdown()
                || loading) {
            return;
        }

        if (customerId.isEmpty()) {
            setContentState(ContentState.NOT_FOUND);
            return;
        }

        final int currentVersion = ++requestVersion;

        final String expectedAdminId = normalize(
                sessionManager.getUserId()
        );

        final String requestedCustomerId = customerId;

        loading = true;

        bookingAdapter.setInteractionEnabled(false);

        setContentState(ContentState.LOADING);

        executor.execute(() -> {
            try {
                List<User> customers =
                        UserRepository.getCustomersForAdmin(
                                getApplicationContext()
                        );

                User customer = null;

                for (User item : customers) {
                    if (item != null
                            && item.isCustomer()
                            && requestedCustomerId.equals(
                            item.getUserId()
                    )) {
                        customer = item;
                        break;
                    }
                }

                if (customer == null) {
                    runOnUiThread(() -> {
                        if (!canHandleResult(
                                currentVersion,
                                expectedAdminId
                        )) {
                            return;
                        }

                        loading = false;
                        bookingAdapter.clearBookings();

                        setContentState(
                                ContentState.NOT_FOUND
                        );
                    });

                    return;
                }

                List<Booking> allBookings =
                        BookingRepository.getBookingsForAdmin(
                                getApplicationContext()
                        );

                List<Booking> customerBookings =
                        new ArrayList<>();

                for (Booking booking : allBookings) {
                    if (booking != null
                            && requestedCustomerId.equals(
                            booking.getCustomerId()
                    )) {
                        customerBookings.add(booking);
                    }
                }

                final User loadedCustomer = customer;

                runOnUiThread(() -> {
                    if (!canHandleResult(
                            currentVersion,
                            expectedAdminId
                    )) {
                        return;
                    }

                    loading = false;

                    bindCustomerInformation(
                            loadedCustomer
                    );

                    bindBookingStatistics(
                            customerBookings
                    );

                    bindBookingHistory(
                            customerBookings
                    );

                    bookingAdapter.setInteractionEnabled(true);

                    setContentState(
                            ContentState.CONTENT
                    );
                });

            } catch (RuntimeException exception) {
                Log.e(
                        TAG,
                        "Không thể tải chi tiết khách hàng.",
                        exception
                );

                runOnUiThread(() -> {
                    if (!canHandleResult(
                            currentVersion,
                            expectedAdminId
                    )) {
                        return;
                    }

                    loading = false;
                    bookingAdapter.clearBookings();

                    txtErrorMessage.setText(
                            "Không thể tải thông tin khách hàng. "
                                    + "Vui lòng thử lại."
                    );

                    setContentState(
                            ContentState.ERROR
                    );
                });
            }
        });
    }

    private void bindCustomerInformation(
            @NonNull User customer
    ) {
        txtCustomerName.setText(
                displayText(
                        customer.getFullName(),
                        "Chưa có tên khách hàng"
                )
        );

        txtCustomerCode.setText(
                "Mã khách hàng: "
                        + displayText(
                        customer.getUserId(),
                        "—"
                )
        );

        txtCustomerEmail.setText(
                displayText(
                        customer.getEmail(),
                        "Chưa cập nhật"
                )
        );

        txtCustomerPhone.setText(
                displayText(
                        customer.getPhoneNumber(),
                        "Chưa cập nhật"
                )
        );
    }

    private void bindBookingStatistics(
            @NonNull List<Booking> bookings
    ) {
        int totalCount = bookings.size();
        int activeCount = 0;
        int completedCount = 0;
        int cancelledCount = 0;

        for (Booking booking : bookings) {
            if (booking.isActive()) {
                activeCount++;
            } else if (Booking.STATUS_COMPLETED.equals(
                    booking.getStatus()
            )) {
                completedCount++;
            } else if (booking.isCancelled()) {
                cancelledCount++;
            }
        }

        txtTotalBookings.setText(
                formatCount(totalCount)
        );

        txtActiveBookings.setText(
                formatCount(activeCount)
        );

        txtCompletedBookings.setText(
                formatCount(completedCount)
        );

        txtCancelledBookings.setText(
                formatCount(cancelledCount)
        );
    }

    private void bindBookingHistory(
            @NonNull List<Booking> bookings
    ) {
        bookingAdapter.updateBookings(bookings);

        txtHistoryCount.setText(
                String.format(
                        VIETNAM_LOCALE,
                        "%d lịch hẹn",
                        bookings.size()
                )
        );

        boolean hasBookings = !bookings.isEmpty();

        recyclerBookings.setVisibility(
                hasBookings ? View.VISIBLE : View.GONE
        );

        layoutHistoryEmpty.setVisibility(
                hasBookings ? View.GONE : View.VISIBLE
        );
    }

    private void openBookingDetail(
            @NonNull Booking booking
    ) {
        if (!ensureAdminSession() || loading) {
            return;
        }

        if (!customerId.equals(
                booking.getCustomerId()
        )) {
            showMessage(
                    "Lịch hẹn không thuộc khách hàng đang xem."
            );
            return;
        }

        String bookingCode = normalize(
                booking.getBookingCode()
        );

        if (bookingCode == null) {
            showMessage(
                    "Không tìm thấy mã lịch hẹn."
            );
            return;
        }

        Intent intent = new Intent(
                AdminCustomerDetailActivity.this,
                AdminBookingDetailActivity.class
        );

        intent.putExtra(
                AdminBookingDetailActivity.EXTRA_BOOKING_CODE,
                bookingCode
        );

        startActivity(intent);
    }

    private void setContentState(
            @NonNull ContentState state
    ) {
        scrollCustomerDetail.setVisibility(
                state == ContentState.CONTENT
                        ? View.VISIBLE
                        : View.GONE
        );

        layoutLoading.setVisibility(
                state == ContentState.LOADING
                        ? View.VISIBLE
                        : View.GONE
        );

        layoutNotFound.setVisibility(
                state == ContentState.NOT_FOUND
                        ? View.VISIBLE
                        : View.GONE
        );

        layoutError.setVisibility(
                state == ContentState.ERROR
                        ? View.VISIBLE
                        : View.GONE
        );
    }

    private boolean canHandleResult(
            int version,
            @Nullable String expectedAdminId
    ) {
        if (version != requestVersion
                || isFinishing()
                || isDestroyed()
                || redirectingToLogin) {
            return false;
        }

        if (!ensureAdminSession()) {
            return false;
        }

        String currentAdminId = normalize(
                sessionManager.getUserId()
        );

        return expectedAdminId != null
                && expectedAdminId.equals(currentAdminId);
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
                AdminCustomerDetailActivity.this,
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

    @NonNull
    private static String formatCount(
            int count
    ) {
        return String.format(
                VIETNAM_LOCALE,
                "%d",
                count
        );
    }

    @NonNull
    private static String displayText(
            @Nullable String value,
            @NonNull String fallback
    ) {
        String normalized = normalize(value);

        return normalized == null
                ? fallback
                : normalized;
    }

    @NonNull
    private static String safeString(
            @Nullable String value
    ) {
        return value == null ? "" : value;
    }

    @Nullable
    private static String normalize(
            @Nullable String value
    ) {
        if (value == null) {
            return null;
        }

        String result = value.trim();

        return result.isEmpty()
                ? null
                : result;
    }

    @Override
    protected void onSaveInstanceState(
            @NonNull Bundle outState
    ) {
        outState.putString(
                STATE_CUSTOMER_ID,
                customerId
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
