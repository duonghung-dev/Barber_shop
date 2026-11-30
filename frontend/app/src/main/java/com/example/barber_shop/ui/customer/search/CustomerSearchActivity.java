package com.example.barber_shop.ui.customer.search;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.model.SearchResult;
import com.example.barber_shop.data.repository.SearchRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.example.barber_shop.ui.customer.barber.CustomerBarberDetailActivity;
import com.example.barber_shop.ui.customer.branch.CustomerBranchDetailActivity;
import com.example.barber_shop.ui.customer.service.CustomerServiceDetailActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputEditText;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class CustomerSearchActivity
        extends AppCompatActivity {

    public static final String EXTRA_INITIAL_SEARCH_KEYWORD =
            "extra_initial_search_keyword";

    private MaterialToolbar toolbarCustomerSearch;

    private TextInputEditText edtCustomerGlobalSearch;

    private ChipGroup chipGroupCustomerSearch;

    private RecyclerView recyclerCustomerSearchResults;

    private TextView txtCustomerSearchResultCount;

    private TextView txtEmptyCustomerSearch;

    private ProgressBar progressCustomerSearch;

    private LinearLayout layoutCustomerSearchError;

    private TextView txtCustomerSearchError;

    private MaterialButton btnCustomerSearchRetry;

    private CustomerSearchAdapter searchAdapter;

    private SessionManager sessionManager;

    private final List<SearchResult> allResults =
            new ArrayList<>();

    private SearchResult.Type selectedType = null;

    private String screenUserId;

    private boolean isLoading = false;

    private boolean isDataReady = false;

    private boolean isRedirectingToLogin = false;

    private int requestVersion = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);

        if (!ensureCustomerSession()) {
            return;
        }

        screenUserId = sessionManager.getUserId();

        EdgeToEdge.enable(this);

        setContentView(
                R.layout.activity_customer_search
        );

        setupWindowInsets();

        initViews();

        setupRecyclerView();

        setupListeners();

        if (savedInstanceState == null) {

            chipGroupCustomerSearch.check(
                    R.id.chipCustomerSearchAll
            );

            applyInitialSearch();
        }

        updateSelectedType();

        loadSearchData();
    }

    @Override
    protected void onResume() {

        super.onResume();

        if (isFinishing()
                || isDestroyed()
                || isRedirectingToLogin) {

            return;
        }

        ensureCustomerSession();
    }

    @Override
    protected void onRestoreInstanceState(
            @NonNull Bundle savedInstanceState
    ) {

        super.onRestoreInstanceState(
                savedInstanceState
        );

        if (isFinishing()
                || isRedirectingToLogin) {

            return;
        }

        updateSelectedType();

        filterResults();
    }

    private void setupWindowInsets() {

        View root = findViewById(
                R.id.customerSearchRoot
        );

        final int initialLeft =
                root.getPaddingLeft();

        final int initialTop =
                root.getPaddingTop();

        final int initialRight =
                root.getPaddingRight();

        final int initialBottom =
                root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (view, windowInsets) -> {

                    Insets insets =
                            windowInsets.getInsets(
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

        toolbarCustomerSearch = findViewById(
                R.id.toolbarCustomerSearch
        );

        edtCustomerGlobalSearch = findViewById(
                R.id.edtCustomerGlobalSearch
        );

        chipGroupCustomerSearch = findViewById(
                R.id.chipGroupCustomerSearch
        );

        recyclerCustomerSearchResults = findViewById(
                R.id.recyclerCustomerSearchResults
        );

        txtCustomerSearchResultCount = findViewById(
                R.id.txtCustomerSearchResultCount
        );

        txtEmptyCustomerSearch = findViewById(
                R.id.txtEmptyCustomerSearch
        );

        progressCustomerSearch = findViewById(
                R.id.progressCustomerSearch
        );

        layoutCustomerSearchError = findViewById(
                R.id.layoutCustomerSearchError
        );

        txtCustomerSearchError = findViewById(
                R.id.txtCustomerSearchError
        );

        btnCustomerSearchRetry = findViewById(
                R.id.btnCustomerSearchRetry
        );
    }

    private void setupRecyclerView() {

        searchAdapter =
                new CustomerSearchAdapter(
                        this::openSearchResult
                );

        recyclerCustomerSearchResults
                .setLayoutManager(
                        new LinearLayoutManager(this)
                );

        recyclerCustomerSearchResults
                .setAdapter(searchAdapter);
    }

    private void loadSearchData() {

        if (isLoading
                || isFinishing()
                || isDestroyed()
                || isRedirectingToLogin) {

            return;
        }

        if (!ensureCustomerSession()) {
            return;
        }

        final String expectedUserId =
                sessionManager.getUserId();

        final int currentRequest =
                ++requestVersion;

        allResults.clear();

        showLoading();

        try {

            SearchRepository.getPublicSearchResults(
                    new SearchRepository
                            .PublicSearchResultsCallback() {

                        @Override
                        public void onSuccess(
                                @NonNull List<SearchResult> results
                        ) {

                            runOnUiThread(() -> {

                                if (!isValidCallback(
                                        currentRequest,
                                        expectedUserId
                                )) {

                                    return;
                                }

                                allResults.clear();

                                for (SearchResult result
                                        : results) {

                                    if (result != null) {

                                        allResults.add(result);
                                    }
                                }

                                isLoading = false;

                                isDataReady = true;

                                progressCustomerSearch
                                        .setVisibility(
                                                View.GONE
                                        );

                                layoutCustomerSearchError
                                        .setVisibility(
                                                View.GONE
                                        );

                                btnCustomerSearchRetry
                                        .setEnabled(true);

                                filterResults();
                            });
                        }

                        @Override
                        public void onError(
                                @NonNull String message
                        ) {

                            runOnUiThread(() -> {

                                if (!isValidCallback(
                                        currentRequest,
                                        expectedUserId
                                )) {

                                    return;
                                }

                                showError(message);
                            });
                        }
                    }
            );

        } catch (RuntimeException exception) {

            if (isValidCallback(
                    currentRequest,
                    expectedUserId
            )) {

                showError(
                        "Không thể khởi tạo yêu cầu tìm kiếm."
                );
            }
        }
    }

    private void setupListeners() {

        toolbarCustomerSearch
                .setNavigationOnClickListener(
                        v -> finish()
                );

        edtCustomerGlobalSearch
                .addTextChangedListener(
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

                                filterResults();
                            }

                            @Override
                            public void afterTextChanged(
                                    Editable s
                            ) {
                            }
                        }
                );

        chipGroupCustomerSearch
                .setOnCheckedStateChangeListener(
                        (group, checkedIds) -> {

                            updateSelectedType();

                            filterResults();
                        }
                );

        btnCustomerSearchRetry
                .setOnClickListener(
                        v -> loadSearchData()
                );
    }

    private void updateSelectedType() {

        int checkedId =
                chipGroupCustomerSearch
                        .getCheckedChipId();

        if (checkedId
                == R.id.chipCustomerSearchBranches) {

            selectedType =
                    SearchResult.Type.BRANCH;

        } else if (checkedId
                == R.id.chipCustomerSearchServices) {

            selectedType =
                    SearchResult.Type.SERVICE;

        } else if (checkedId
                == R.id.chipCustomerSearchBarbers) {

            selectedType =
                    SearchResult.Type.BARBER;

        } else {

            selectedType = null;
        }
    }

    private void applyInitialSearch() {

        String initialKeyword =
                getIntent().getStringExtra(
                        EXTRA_INITIAL_SEARCH_KEYWORD
                );

        if (initialKeyword == null
                || initialKeyword.trim().isEmpty()) {

            return;
        }

        edtCustomerGlobalSearch.setText(
                initialKeyword
        );

        Editable input =
                edtCustomerGlobalSearch.getText();

        if (input != null) {

            edtCustomerGlobalSearch.setSelection(
                    input.length()
            );
        }
    }

    private void filterResults() {

        if (!isDataReady
                || isLoading
                || isFinishing()
                || isDestroyed()
                || isRedirectingToLogin) {

            return;
        }

        Editable input =
                edtCustomerGlobalSearch.getText();

        String keyword = input == null
                ? ""
                : normalizeText(
                input.toString().trim()
        );

        List<SearchResult> filteredResults =
                new ArrayList<>();

        for (SearchResult result : allResults) {

            if (result == null) {

                continue;
            }

            boolean matchesType =
                    selectedType == null
                            || result.getType() == selectedType;

            if (!matchesType) {

                continue;
            }

            String searchableText =
                    normalizeValue(
                            result.getTitle()
                    )
                            + " "
                            + normalizeValue(
                            result.getSubtitle()
                    )
                            + " "
                            + normalizeValue(
                            result.getDescription()
                    );

            boolean matchesKeyword =
                    normalizeText(searchableText)
                            .contains(keyword);

            if (matchesKeyword) {

                filteredResults.add(result);
            }
        }

        updateSearchResults(
                filteredResults
        );
    }

    private String normalizeText(
            String text
    ) {

        if (text == null) {

            return "";
        }

        String normalized =
                Normalizer.normalize(
                        text,
                        Normalizer.Form.NFD
                );

        return normalized
                .replaceAll("\\p{M}+", "")
                .replace('đ', 'd')
                .replace('Đ', 'D')
                .toLowerCase(Locale.ROOT);
    }

    private void updateSearchResults(
            @NonNull List<SearchResult> results
    ) {

        searchAdapter.submitList(
                new ArrayList<>(results)
        );

        txtCustomerSearchResultCount.setText(
                String.format(
                        Locale.getDefault(),
                        "%d kết quả",
                        results.size()
                )
        );

        boolean isEmpty =
                results.isEmpty();

        recyclerCustomerSearchResults
                .setVisibility(
                        isEmpty
                                ? View.GONE
                                : View.VISIBLE
                );

        txtEmptyCustomerSearch.setVisibility(
                isEmpty
                        ? View.VISIBLE
                        : View.GONE
        );

        progressCustomerSearch.setVisibility(
                View.GONE
        );

        layoutCustomerSearchError.setVisibility(
                View.GONE
        );

        if (isEmpty) {

            if (allResults.isEmpty()) {

                txtEmptyCustomerSearch.setText(
                        "Hiện chưa có dữ liệu tìm kiếm."
                );

            } else {

                txtEmptyCustomerSearch.setText(
                        "Không tìm thấy kết quả phù hợp."
                );
            }
        }
    }

    private void showLoading() {

        isLoading = true;

        isDataReady = false;

        searchAdapter.submitList(
                new ArrayList<>()
        );

        recyclerCustomerSearchResults
                .setVisibility(
                        View.GONE
                );

        txtEmptyCustomerSearch.setVisibility(
                View.GONE
        );

        layoutCustomerSearchError.setVisibility(
                View.GONE
        );

        progressCustomerSearch.setVisibility(
                View.VISIBLE
        );

        txtCustomerSearchResultCount.setText(
                "Đang tải dữ liệu..."
        );

        btnCustomerSearchRetry.setEnabled(
                false
        );
    }

    private void showError(
            String message
    ) {

        isLoading = false;

        isDataReady = false;

        allResults.clear();

        searchAdapter.submitList(
                new ArrayList<>()
        );

        progressCustomerSearch.setVisibility(
                View.GONE
        );

        recyclerCustomerSearchResults
                .setVisibility(
                        View.GONE
                );

        txtEmptyCustomerSearch.setVisibility(
                View.GONE
        );

        txtCustomerSearchError.setText(
                getErrorMessage(message)
        );

        layoutCustomerSearchError
                .setVisibility(
                        View.VISIBLE
                );

        txtCustomerSearchResultCount.setText(
                "Chưa thể tải dữ liệu"
        );

        btnCustomerSearchRetry.setEnabled(
                true
        );
    }

    private String getErrorMessage(
            String message
    ) {

        if (message == null
                || message.trim().isEmpty()) {

            return "Không thể tải dữ liệu tìm kiếm. Vui lòng thử lại.";
        }

        return message.trim();
    }

    private void openSearchResult(
            SearchResult result
    ) {

        if (result == null
                || !isDataReady
                || isLoading
                || isFinishing()
                || isDestroyed()
                || isRedirectingToLogin) {

            return;
        }

        if (!ensureCustomerSession()) {

            return;
        }

        if (normalizeValue(
                result.getId()
        ).isEmpty()
                || result.getType() == null) {

            return;
        }

        Intent intent;

        switch (result.getType()) {

            case BRANCH:

                intent = new Intent(
                        CustomerSearchActivity.this,
                        CustomerBranchDetailActivity.class
                );

                intent.putExtra(
                        CustomerBranchDetailActivity.EXTRA_BRANCH_ID,
                        result.getId()
                );

                break;

            case SERVICE:

                intent = new Intent(
                        CustomerSearchActivity.this,
                        CustomerServiceDetailActivity.class
                );

                intent.putExtra(
                        CustomerServiceDetailActivity.EXTRA_SERVICE_ID,
                        result.getId()
                );

                break;

            case BARBER:

                intent = new Intent(
                        CustomerSearchActivity.this,
                        CustomerBarberDetailActivity.class
                );

                intent.putExtra(
                        CustomerBarberDetailActivity.EXTRA_BARBER_ID,
                        result.getId()
                );

                break;

            default:

                return;
        }

        startActivity(intent);
    }

    private boolean ensureCustomerSession() {

        if (isFinishing()
                || isDestroyed()
                || isRedirectingToLogin) {

            return false;
        }

        if (sessionManager == null
                || !sessionManager.isCustomer()
                || !sessionManager.hasAuthenticatedSession()
                || normalizeValue(
                sessionManager.getUserId()
        ).isEmpty()) {

            openLogin();

            return false;
        }

        if (screenUserId != null
                && !screenUserId.equals(
                sessionManager.getUserId()
        )) {

            requestVersion++;

            finish();

            return false;
        }

        return true;
    }

    private boolean isValidCallback(
            int expectedRequestVersion,
            String expectedUserId
    ) {

        if (isFinishing()
                || isDestroyed()
                || isRedirectingToLogin) {

            return false;
        }

        if (expectedRequestVersion
                != requestVersion) {

            return false;
        }

        if (!ensureCustomerSession()) {

            return false;
        }

        if (expectedUserId == null
                || !expectedUserId.equals(
                sessionManager.getUserId()
        )) {

            requestVersion++;

            finish();

            return false;
        }

        return true;
    }

    private String normalizeValue(
            String value
    ) {

        return value == null
                ? ""
                : value.trim();
    }

    private void openLogin() {

        if (isRedirectingToLogin
                || isFinishing()
                || isDestroyed()) {

            return;
        }

        isRedirectingToLogin = true;

        requestVersion++;

        allResults.clear();

        Intent intent = new Intent(
                CustomerSearchActivity.this,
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
    protected void onDestroy() {

        requestVersion++;

        allResults.clear();

        super.onDestroy();
    }
}