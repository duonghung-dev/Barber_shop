
package com.example.barber_shop.ui.admin.customer;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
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
import com.example.barber_shop.data.model.Booking;
import com.example.barber_shop.data.model.User;
import com.example.barber_shop.data.repository.BookingRepository;
import com.example.barber_shop.data.repository.UserRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AdminCustomerListActivity extends AppCompatActivity {

    private static final String TAG = "AdminCustomerList";
    private static final String STATE_SEARCH = "admin_customer_search";
    private static final String STATE_FILTER = "admin_customer_filter";
    private static final String FILTER_ALL = "ALL";
    private static final String FILTER_BOOKED = "BOOKED";
    private static final String FILTER_NOT_BOOKED = "NOT_BOOKED";

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final List<User> allCustomers = new ArrayList<>();
    private final List<Booking> allBookings = new ArrayList<>();
    private final Map<String, Integer> bookingCounts = new HashMap<>();

    private SessionManager sessionManager;
    private AdminCustomerAdapter customerAdapter;
    private TextInputEditText edtSearch;
    private MaterialAutoCompleteTextView actBookingFilter;
    private RecyclerView recyclerCustomers;
    private ProgressBar progressHeader;
    private TextView txtTotalCount;
    private TextView txtBookedCount;
    private TextView txtNotBookedCount;
    private TextView txtResultCount;
    private TextView txtEmptyTitle;
    private TextView txtEmptyMessage;
    private TextView txtErrorMessage;
    private View layoutLoading;
    private View layoutEmpty;
    private View layoutError;
    private View btnResetFilters;
    private View btnRefresh;
    private View btnRetry;

    private String searchQuery = "";
    private String selectedFilter = FILTER_ALL;
    private int loadVersion;
    private boolean initialized;
    private boolean hasResumedOnce;
    private boolean redirectingToLogin;
    private boolean dataReady;
    private boolean loading;

    private enum ContentState {
        LOADING, LIST, EMPTY, ERROR
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        sessionManager = new SessionManager(this);

        if (!ensureAdminSession()) {
            return;
        }

        if (savedInstanceState != null) {
            searchQuery = safeText(savedInstanceState.getString(STATE_SEARCH));
            selectedFilter = safeText(savedInstanceState.getString(STATE_FILTER));
        }

        if (!FILTER_BOOKED.equals(selectedFilter)
                && !FILTER_NOT_BOOKED.equals(selectedFilter)) {
            selectedFilter = FILTER_ALL;
        }

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_admin_customer_list);
        setupWindowInsets();
        initViews();
        setupRecyclerView();
        setupBookingFilter();
        setupListeners();

        edtSearch.setText(searchQuery);
        if (edtSearch.getText() != null) {
            edtSearch.setSelection(edtSearch.getText().length());
        }

        initialized = true;
        loadCustomers();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (!initialized || redirectingToLogin || !ensureAdminSession()) {
            return;
        }

        if (hasResumedOnce) {
            loadCustomers();
        }

        hasResumedOnce = true;
    }

    private void setupWindowInsets() {
        View root = findViewById(R.id.adminCustomerListRoot);
        int left = root.getPaddingLeft();
        int top = root.getPaddingTop();
        int right = root.getPaddingRight();
        int bottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(
                    left + bars.left,
                    top + bars.top,
                    right + bars.right,
                    bottom + bars.bottom
            );
            return insets;
        });

        ViewCompat.requestApplyInsets(root);
    }

    private void initViews() {
        edtSearch = findViewById(R.id.edtAdminCustomerSearch);
        actBookingFilter = findViewById(R.id.actAdminCustomerBookingFilter);
        recyclerCustomers = findViewById(R.id.recyclerAdminCustomers);
        progressHeader = findViewById(R.id.progressAdminCustomerHeader);
        txtTotalCount = findViewById(R.id.txtAdminCustomerTotalCount);
        txtBookedCount = findViewById(R.id.txtAdminCustomerBookedCount);
        txtNotBookedCount = findViewById(R.id.txtAdminCustomerNotBookedCount);
        txtResultCount = findViewById(R.id.txtAdminCustomerResultCount);
        txtEmptyTitle = findViewById(R.id.txtAdminCustomerEmptyTitle);
        txtEmptyMessage = findViewById(R.id.txtAdminCustomerEmptyMessage);
        txtErrorMessage = findViewById(R.id.txtAdminCustomerErrorMessage);
        layoutLoading = findViewById(R.id.layoutAdminCustomerLoading);
        layoutEmpty = findViewById(R.id.layoutAdminCustomerEmpty);
        layoutError = findViewById(R.id.layoutAdminCustomerError);
        btnResetFilters = findViewById(R.id.btnAdminCustomerResetFilters);
        btnRefresh = findViewById(R.id.btnAdminCustomerRefresh);
        btnRetry = findViewById(R.id.btnAdminCustomerRetry);
    }

    private void setupRecyclerView() {
        customerAdapter = new AdminCustomerAdapter(this::openCustomerDetail);
        recyclerCustomers.setLayoutManager(new LinearLayoutManager(this));
        recyclerCustomers.setAdapter(customerAdapter);
        recyclerCustomers.setHasFixedSize(false);
    }

    private void setupBookingFilter() {
        List<String> labels = new ArrayList<>();
        labels.add("Tất cả khách hàng");
        labels.add("Đã đặt lịch");
        labels.add("Chưa đặt lịch");

        actBookingFilter.setAdapter(new ArrayAdapter<>(
                this,
                android.R.layout.simple_list_item_1,
                labels
        ));
        updateFilterLabel();
    }

    private void setupListeners() {
        MaterialToolbar toolbar = findViewById(R.id.toolbarAdminCustomerList);
        toolbar.setNavigationOnClickListener(view -> finish());

        edtSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(
                    CharSequence s, int start, int count, int after
            ) {
            }

            @Override
            public void onTextChanged(
                    CharSequence s, int start, int before, int count
            ) {
                searchQuery = s == null ? "" : s.toString();
                if (dataReady) {
                    applyFilters();
                }
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        actBookingFilter.setOnItemClickListener((parent, view, position, id) -> {
            if (!dataReady || loading || position < 0 || position > 2) {
                updateFilterLabel();
                return;
            }

            if (position == 1) {
                selectedFilter = FILTER_BOOKED;
            } else if (position == 2) {
                selectedFilter = FILTER_NOT_BOOKED;
            } else {
                selectedFilter = FILTER_ALL;
            }

            updateFilterLabel();
            applyFilters();
        });

        btnResetFilters.setOnClickListener(view -> resetFilters());
        btnRefresh.setOnClickListener(view -> loadCustomers());
        btnRetry.setOnClickListener(view -> loadCustomers());
    }

    private void loadCustomers() {
        if (!ensureAdminSession() || executor.isShutdown()) {
            return;
        }

        String expectedAdminId = normalize(sessionManager.getUserId());
        int currentVersion = ++loadVersion;
        loading = true;
        dataReady = false;
        customerAdapter.setInteractionEnabled(false);
        txtResultCount.setText("Đang tải khách hàng...");
        updateControlAvailability();
        setContentState(ContentState.LOADING);

        executor.execute(() -> {
            try {
                List<User> customers = UserRepository.getCustomersForAdmin(
                        getApplicationContext()
                );
                List<Booking> bookings = BookingRepository.getBookingsForAdmin(
                        getApplicationContext()
                );

                runOnUiThread(() -> {
                    if (!canHandleResult(currentVersion, expectedAdminId)) {
                        return;
                    }

                    allCustomers.clear();
                    allCustomers.addAll(customers);
                    allBookings.clear();
                    allBookings.addAll(bookings);
                    rebuildBookingCounts();
                    updateStatistics();

                    loading = false;
                    dataReady = true;
                    customerAdapter.setInteractionEnabled(true);
                    updateControlAvailability();
                    applyFilters();
                });
            } catch (RuntimeException exception) {
                Log.e(TAG, "Không thể tải dữ liệu khách hàng.", exception);

                runOnUiThread(() -> {
                    if (!canHandleResult(currentVersion, expectedAdminId)) {
                        return;
                    }

                    loading = false;
                    dataReady = false;
                    allCustomers.clear();
                    allBookings.clear();
                    bookingCounts.clear();
                    customerAdapter.clearCustomers();
                    customerAdapter.setInteractionEnabled(false);
                    txtTotalCount.setText("—");
                    txtBookedCount.setText("—");
                    txtNotBookedCount.setText("—");
                    txtResultCount.setText("Không thể tải dữ liệu");
                    txtErrorMessage.setText(
                            "Không thể tải danh sách khách hàng. Vui lòng thử lại."
                    );
                    updateControlAvailability();
                    setContentState(ContentState.ERROR);
                });
            }
        });
    }

    private void rebuildBookingCounts() {
        bookingCounts.clear();
        for (Booking booking : allBookings) {
            if (booking == null) {
                continue;
            }
            String customerId = normalize(booking.getCustomerId());
            if (customerId != null) {
                bookingCounts.put(
                        customerId,
                        bookingCounts.getOrDefault(customerId, 0) + 1
                );
            }
        }
    }

    private void updateStatistics() {
        int booked = 0;
        int notBooked = 0;

        for (User customer : allCustomers) {
            if (customer == null || !customer.isCustomer()) {
                continue;
            }
            if (getBookingCount(customer.getUserId()) > 0) {
                booked++;
            } else {
                notBooked++;
            }
        }

        txtTotalCount.setText(String.valueOf(booked + notBooked));
        txtBookedCount.setText(String.valueOf(booked));
        txtNotBookedCount.setText(String.valueOf(notBooked));
    }

    private void applyFilters() {
        if (!dataReady) {
            return;
        }

        String keyword = searchQuery.trim().toLowerCase(Locale.ROOT);
        List<User> filtered = new ArrayList<>();

        for (User customer : allCustomers) {
            if (customer == null || !customer.isCustomer()) {
                continue;
            }

            int count = getBookingCount(customer.getUserId());
            if (FILTER_BOOKED.equals(selectedFilter) && count == 0) {
                continue;
            }
            if (FILTER_NOT_BOOKED.equals(selectedFilter) && count > 0) {
                continue;
            }
            if (!matchesSearch(customer, keyword)) {
                continue;
            }

            filtered.add(customer);
        }

        customerAdapter.updateCustomers(filtered, allBookings);
        txtResultCount.setText(
                "Hiển thị " + filtered.size() + " / "
                        + allCustomers.size() + " khách hàng"
        );

        if (filtered.isEmpty()) {
            boolean hasFilters = !keyword.isEmpty()
                    || !FILTER_ALL.equals(selectedFilter);

            txtEmptyTitle.setText(
                    hasFilters ? "Không tìm thấy khách hàng" : "Chưa có khách hàng"
            );
            txtEmptyMessage.setText(
                    hasFilters
                            ? "Không có khách hàng phù hợp với từ khóa hoặc bộ lọc."
                            : "Các hồ sơ Customer đã lưu sẽ hiển thị tại đây."
            );
            setContentState(ContentState.EMPTY);
        } else {
            setContentState(ContentState.LIST);
        }
    }

    private boolean matchesSearch(@NonNull User customer, @NonNull String keyword) {
        return keyword.isEmpty()
                || containsKeyword(customer.getFullName(), keyword)
                || containsKeyword(customer.getUserId(), keyword)
                || containsKeyword(customer.getEmail(), keyword)
                || containsKeyword(customer.getPhoneNumber(), keyword);
    }

    private int getBookingCount(@Nullable String customerId) {
        String id = normalize(customerId);
        return id == null ? 0 : bookingCounts.getOrDefault(id, 0);
    }

    private void resetFilters() {
        selectedFilter = FILTER_ALL;
        searchQuery = "";
        updateFilterLabel();
        edtSearch.setText("");
        if (dataReady) {
            applyFilters();
        }
    }

    private void updateFilterLabel() {
        String label;
        if (FILTER_BOOKED.equals(selectedFilter)) {
            label = "Đã đặt lịch";
        } else if (FILTER_NOT_BOOKED.equals(selectedFilter)) {
            label = "Chưa đặt lịch";
        } else {
            label = "Tất cả khách hàng";
        }
        actBookingFilter.setText(label, false);
    }

    private void openCustomerDetail(@NonNull User customer) {
        if (!ensureAdminSession() || !dataReady || loading || !customer.isCustomer()) {
            return;
        }

        String customerId = normalize(customer.getUserId());
        if (customerId == null) {
            return;
        }

        Intent intent = new Intent(this, AdminCustomerDetailActivity.class);
        intent.putExtra(AdminCustomerDetailActivity.EXTRA_CUSTOMER_ID, customerId);
        startActivity(intent);
    }

    private void updateControlAvailability() {
        edtSearch.setEnabled(dataReady && !loading);
        actBookingFilter.setEnabled(dataReady && !loading);
        btnResetFilters.setEnabled(!loading);
        btnRefresh.setEnabled(!loading);
    }

    private void setContentState(@NonNull ContentState state) {
        recyclerCustomers.setVisibility(
                state == ContentState.LIST ? View.VISIBLE : View.GONE
        );
        layoutLoading.setVisibility(
                state == ContentState.LOADING ? View.VISIBLE : View.GONE
        );
        layoutEmpty.setVisibility(
                state == ContentState.EMPTY ? View.VISIBLE : View.GONE
        );
        layoutError.setVisibility(
                state == ContentState.ERROR ? View.VISIBLE : View.GONE
        );
        progressHeader.setVisibility(
                state == ContentState.LOADING ? View.VISIBLE : View.GONE
        );
    }

    private boolean canHandleResult(int version, @Nullable String adminId) {
        return version == loadVersion
                && !isFinishing()
                && !isDestroyed()
                && !redirectingToLogin
                && ensureAdminSession()
                && adminId != null
                && adminId.equals(normalize(sessionManager.getUserId()));
    }

    private boolean ensureAdminSession() {
        if (sessionManager != null
                && sessionManager.isAdmin()
                && normalize(sessionManager.getUserId()) != null) {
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
        intent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK
        );
        startActivity(intent);
        finish();
    }

    private static boolean containsKeyword(@Nullable String value, String keyword) {
        return value != null
                && value.toLowerCase(Locale.ROOT).contains(keyword);
    }

    @NonNull
    private static String safeText(@Nullable String value) {
        return value == null ? "" : value;
    }

    @Nullable
    private static String normalize(@Nullable String value) {
        if (value == null) {
            return null;
        }
        String result = value.trim();
        return result.isEmpty() ? null : result;
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        outState.putString(STATE_SEARCH, searchQuery);
        outState.putString(STATE_FILTER, selectedFilter);
        super.onSaveInstanceState(outState);
    }

    @Override
    protected void onDestroy() {
        ++loadVersion;
        executor.shutdownNow();
        super.onDestroy();
    }
}
