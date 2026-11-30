
package com.example.barber_shop.ui.guest.search;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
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
import com.example.barber_shop.data.model.SearchResult;
import com.example.barber_shop.data.repository.SearchRepository;
import com.example.barber_shop.ui.guest.barber.BarberDetailActivity;
import com.example.barber_shop.ui.guest.branch.BranchDetailActivity;
import com.example.barber_shop.ui.guest.service.ServiceDetailActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputEditText;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class SearchActivity extends AppCompatActivity {

    private MaterialToolbar toolbarSearch;
    private TextInputEditText edtGlobalSearch;
    private ChipGroup chipGroupSearch;
    private RecyclerView recyclerSearchResults;
    private TextView txtSearchResultCount;
    private TextView txtEmptySearch;
    private ProgressBar progressSearch;
    private MaterialButton btnRetrySearch;

    private SearchAdapter searchAdapter;

    private final List<SearchResult> allResults = new ArrayList<>();

    private SearchResult.Type selectedType = null;
    private boolean hasLoadedData = false;
    private int loadVersion = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_guest_search);

        setupWindowInsets();
        initViews();
        setupRecyclerView();
        chipGroupSearch.check(R.id.chipSearchAll);
        setupListeners();
        loadSearchData();
    }

    private void setupWindowInsets() {
        View root = findViewById(R.id.searchRoot);

        if (root == null) {
            return;
        }

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (view, windowInsets) -> {
                    Insets insets = windowInsets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
                    );

                    view.setPadding(
                            insets.left,
                            insets.top,
                            insets.right,
                            insets.bottom
                    );

                    return windowInsets;
                }
        );
    }

    private void initViews() {
        toolbarSearch = findViewById(R.id.toolbarSearch);
        edtGlobalSearch = findViewById(R.id.edtGlobalSearch);
        chipGroupSearch = findViewById(R.id.chipGroupSearch);
        recyclerSearchResults = findViewById(R.id.recyclerSearchResults);
        txtSearchResultCount = findViewById(R.id.txtSearchResultCount);
        txtEmptySearch = findViewById(R.id.txtEmptySearch);
        progressSearch = findViewById(R.id.progressSearch);
        btnRetrySearch = findViewById(R.id.btnRetrySearch);
    }

    private void setupRecyclerView() {
        searchAdapter = new SearchAdapter(this::openSearchResult);

        recyclerSearchResults.setLayoutManager(
                new LinearLayoutManager(this)
        );

        recyclerSearchResults.setAdapter(searchAdapter);
    }

    private void loadSearchData() {
        final int requestId = ++loadVersion;

        hasLoadedData = false;
        allResults.clear();
        searchAdapter.submitList(new ArrayList<>());
        showLoading();

        SearchRepository.getPublicSearchResults(
                new SearchRepository.PublicSearchResultsCallback() {
                    @Override
                    public void onSuccess(@NonNull List<SearchResult> results) {
                        runOnUiThread(() -> {
                            if (!canApplyResult(requestId)) {
                                return;
                            }

                            allResults.clear();

                            for (SearchResult result : results) {
                                if (result != null
                                        && result.getType() != null
                                        && !isBlank(result.getId())) {
                                    allResults.add(result);
                                }
                            }

                            hasLoadedData = true;
                            showLoadedContent();
                            filterResults();
                        });
                    }

                    @Override
                    public void onError(@NonNull String message) {
                        runOnUiThread(() -> {
                            if (canApplyResult(requestId)) {
                                showLoadError(message);
                            }
                        });
                    }
                }
        );
    }

    private void setupListeners() {
        toolbarSearch.setNavigationOnClickListener(v -> finish());

        edtGlobalSearch.addTextChangedListener(new TextWatcher() {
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
            public void afterTextChanged(Editable s) {
            }
        });

        chipGroupSearch.setOnCheckedStateChangeListener(
                (group, checkedIds) -> {
                    if (checkedIds.isEmpty()) {
                        return;
                    }

                    int checkedId = checkedIds.get(0);

                    if (checkedId == R.id.chipSearchBranches) {
                        selectedType = SearchResult.Type.BRANCH;
                    } else if (checkedId == R.id.chipSearchServices) {
                        selectedType = SearchResult.Type.SERVICE;
                    } else if (checkedId == R.id.chipSearchBarbers) {
                        selectedType = SearchResult.Type.BARBER;
                    } else {
                        selectedType = null;
                    }

                    filterResults();
                }
        );

        btnRetrySearch.setOnClickListener(v -> loadSearchData());
    }

    private void filterResults() {
        if (!hasLoadedData) {
            return;
        }

        Editable input = edtGlobalSearch.getText();
        String keyword = normalizeText(input == null ? "" : input.toString());

        List<SearchResult> filtered = new ArrayList<>();

        for (SearchResult result : allResults) {
            boolean matchesType = selectedType == null
                    || result.getType() == selectedType;

            String searchableText = getSafeText(result.getTitle())
                    + " " + getSafeText(result.getSubtitle())
                    + " " + getSafeText(result.getDescription());

            boolean matchesKeyword = normalizeText(searchableText)
                    .contains(keyword);

            if (matchesType && matchesKeyword) {
                filtered.add(result);
            }
        }

        updateSearchResults(filtered);
    }

    @NonNull
    private String normalizeText(@Nullable String text) {
        String normalized = Normalizer.normalize(
                text == null ? "" : text.trim(),
                Normalizer.Form.NFD
        );

        return normalized
                .replaceAll("\\p{M}+", "")
                .replace('đ', 'd')
                .replace('Đ', 'D')
                .toLowerCase(Locale.ROOT);
    }

    private void updateSearchResults(@NonNull List<SearchResult> results) {
        searchAdapter.submitList(new ArrayList<>(results));

        txtSearchResultCount.setText(
                String.format(
                        new Locale("vi", "VN"),
                        "%d kết quả",
                        results.size()
                )
        );

        if (results.isEmpty()) {
            Editable input = edtGlobalSearch.getText();
            boolean hasKeyword = input != null
                    && !input.toString().trim().isEmpty();

            txtEmptySearch.setText(
                    hasKeyword || selectedType != null
                            ? "Không tìm thấy kết quả phù hợp."
                            : "Hiện chưa có chi nhánh, dịch vụ hoặc Barber để hiển thị."
            );

            txtEmptySearch.setVisibility(View.VISIBLE);
        } else {
            txtEmptySearch.setVisibility(View.GONE);
        }
    }

    private void showLoading() {
        progressSearch.setVisibility(View.VISIBLE);
        recyclerSearchResults.setVisibility(View.GONE);
        txtEmptySearch.setVisibility(View.GONE);
        btnRetrySearch.setVisibility(View.GONE);
        txtSearchResultCount.setText("Đang tải dữ liệu tìm kiếm...");
    }

    private void showLoadedContent() {
        progressSearch.setVisibility(View.GONE);
        recyclerSearchResults.setVisibility(View.VISIBLE);
        btnRetrySearch.setVisibility(View.GONE);
    }

    private void showLoadError(@Nullable String message) {
        hasLoadedData = false;
        allResults.clear();
        searchAdapter.submitList(new ArrayList<>());
        progressSearch.setVisibility(View.GONE);
        recyclerSearchResults.setVisibility(View.GONE);
        txtSearchResultCount.setText("Không thể tải dữ liệu tìm kiếm");
        txtEmptySearch.setText(
                isBlank(message)
                        ? "Không thể tải dữ liệu. Vui lòng thử lại."
                        : message.trim()
        );
        txtEmptySearch.setVisibility(View.VISIBLE);
        btnRetrySearch.setVisibility(View.VISIBLE);
    }

    @NonNull
    private String getSafeText(@Nullable String value) {
        return value == null ? "" : value;
    }

    private boolean isBlank(@Nullable String value) {
        return value == null || value.trim().isEmpty();
    }

    private boolean canApplyResult(int requestId) {
        return requestId == loadVersion
                && !isFinishing()
                && !isDestroyed();
    }

    private void openSearchResult(@NonNull SearchResult result) {
        if (result.getType() == null || isBlank(result.getId())) {
            return;
        }

        Intent intent;

        switch (result.getType()) {
            case BRANCH:
                intent = new Intent(this, BranchDetailActivity.class);
                intent.putExtra(
                        BranchDetailActivity.EXTRA_BRANCH_ID,
                        result.getId()
                );
                break;

            case SERVICE:
                intent = new Intent(this, ServiceDetailActivity.class);
                intent.putExtra(
                        ServiceDetailActivity.EXTRA_SERVICE_ID,
                        result.getId()
                );
                break;

            case BARBER:
                intent = new Intent(this, BarberDetailActivity.class);
                intent.putExtra(
                        BarberDetailActivity.EXTRA_BARBER_ID,
                        result.getId()
                );
                break;

            default:
                return;
        }

        startActivity(intent);
    }

    @Override
    protected void onDestroy() {
        loadVersion++;
        super.onDestroy();
    }
}
