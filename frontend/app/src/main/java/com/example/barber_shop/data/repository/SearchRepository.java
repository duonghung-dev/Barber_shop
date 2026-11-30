
package com.example.barber_shop.data.repository;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.barber_shop.R;
import com.example.barber_shop.data.model.Barber;
import com.example.barber_shop.data.model.Branch;
import com.example.barber_shop.data.model.SalonService;
import com.example.barber_shop.data.model.SearchResult;
import com.example.barber_shop.data.remote.dto.response.BarberResponse;
import com.example.barber_shop.data.remote.dto.response.BranchResponse;
import com.example.barber_shop.data.remote.dto.response.ServiceResponse;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class SearchRepository {

    private static final Locale VIETNAM_LOCALE =
            new Locale("vi", "VN");

    private SearchRepository() {
    }

    public interface PublicSearchResultsCallback {

        void onSuccess(
                @NonNull List<SearchResult> results
        );

        void onError(
                @NonNull String message
        );
    }

    @NonNull
    public static List<SearchResult> getAllResults() {

        List<SearchResult> results = new ArrayList<>();

        for (Branch branch :
                BranchRepository.getSampleBranches()) {

            results.add(new SearchResult(
                    branch.getId(),
                    SearchResult.Type.BRANCH,
                    branch.getName(),
                    branch.getAddress(),
                    "Giờ hoạt động: " + branch.getWorkingHours(),
                    branch.getImageResId()
            ));
        }

        NumberFormat moneyFormatter =
                NumberFormat.getNumberInstance(
                        new Locale("vi", "VN")
                );

        for (SalonService service :
                ServiceRepository.getSampleServices()) {

            String description = String.format(
                    Locale.getDefault(),
                    "%d phút · %s đ",
                    service.getDurationMinutes(),
                    moneyFormatter.format(service.getPriceVnd())
            );

            results.add(new SearchResult(
                    service.getId(),
                    SearchResult.Type.SERVICE,
                    service.getName(),
                    service.getCategory(),
                    description,
                    service.getImageResId()
            ));
        }

        for (Barber barber :
                BarberRepository.getSampleBarbers()) {

            Branch branch = BranchRepository.findById(
                    barber.getBranchId()
            );

            String branchName = branch != null
                    ? branch.getName()
                    : "Chưa có thông tin chi nhánh";

            String description = String.format(
                    Locale.getDefault(),
                    "%d năm kinh nghiệm · ★ %.1f",
                    barber.getExperienceYears(),
                    barber.getRating()
            );

            results.add(new SearchResult(
                    barber.getId(),
                    SearchResult.Type.BARBER,
                    barber.getName(),
                    barber.getSpecialty() + " · " + branchName,
                    description,
                    barber.getImageResId()
            ));
        }

        return results;
    }

    public static void getPublicSearchResults(
            @NonNull PublicSearchResultsCallback callback
    ) {
        BranchRepository.getPublicBranches(
                new BranchRepository.PublicBranchesCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull List<BranchResponse> branches
                    ) {
                        loadPublicServices(
                                branches,
                                callback
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        callback.onError(
                                buildErrorMessage(
                                        "Không thể tải danh sách chi nhánh",
                                        message
                                )
                        );
                    }
                }
        );
    }

    private static void loadPublicServices(
            @NonNull List<BranchResponse> branches,
            @NonNull PublicSearchResultsCallback callback
    ) {
        ServiceRepository.getPublicServices(
                new ServiceRepository.PublicServicesCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull List<ServiceResponse> services
                    ) {
                        loadPublicBarbers(
                                branches,
                                services,
                                callback
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        callback.onError(
                                buildErrorMessage(
                                        "Không thể tải danh sách dịch vụ",
                                        message
                                )
                        );
                    }
                }
        );
    }

    private static void loadPublicBarbers(
            @NonNull List<BranchResponse> branches,
            @NonNull List<ServiceResponse> services,
            @NonNull PublicSearchResultsCallback callback
    ) {
        BarberRepository.getPublicBarbers(
                new BarberRepository.PublicBarbersCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull List<BarberResponse> barbers
                    ) {
                        List<SearchResult> results =
                                buildPublicSearchResults(
                                        branches,
                                        services,
                                        barbers
                                );

                        callback.onSuccess(results);
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        callback.onError(
                                buildErrorMessage(
                                        "Không thể tải danh sách Barber",
                                        message
                                )
                        );
                    }
                }
        );
    }

    @NonNull
    private static List<SearchResult> buildPublicSearchResults(
            @NonNull List<BranchResponse> branches,
            @NonNull List<ServiceResponse> services,
            @NonNull List<BarberResponse> barbers
    ) {
        List<SearchResult> results = new ArrayList<>();

        Map<String, String> branchNames =
                new HashMap<>();

        for (BranchResponse branch : branches) {

            if (branch == null
                    || !branch.isActive()
                    || isBlank(branch.getId())
                    || isBlank(branch.getName())) {
                continue;
            }

            String branchId = branch.getId().trim();
            String branchName = branch.getName().trim();

            branchNames.put(
                    normalizeId(branchId),
                    branchName
            );

            results.add(new SearchResult(
                    branchId,
                    SearchResult.Type.BRANCH,
                    branchName,
                    getDisplayText(
                            branch.getAddress(),
                            "Chưa cập nhật địa chỉ"
                    ),
                    getDisplayText(
                            branch.getDescription(),
                            ""
                    ),
                    R.drawable.ic_guest_nav_branch
            ));
        }

        NumberFormat moneyFormatter =
                NumberFormat.getNumberInstance(
                        VIETNAM_LOCALE
                );

        for (ServiceResponse service : services) {

            if (service == null
                    || !service.isActive()
                    || isBlank(service.getId())
                    || isBlank(service.getName())) {
                continue;
            }

            String subtitle = String.format(
                    VIETNAM_LOCALE,
                    "%d phút · %s đ",
                    service.getDurationMinutes(),
                    moneyFormatter.format(service.getPrice())
            );

            results.add(new SearchResult(
                    service.getId().trim(),
                    SearchResult.Type.SERVICE,
                    service.getName().trim(),
                    subtitle,
                    getDisplayText(
                            service.getDescription(),
                            ""
                    ),
                    R.drawable.ic_guest_nav_service
            ));
        }

        for (BarberResponse barber : barbers) {

            if (barber == null
                    || !barber.isActive()
                    || isBlank(barber.getId())
                    || isBlank(barber.getName())
                    || isBlank(barber.getBranchId())) {
                continue;
            }

            String branchName = branchNames.get(
                    normalizeId(barber.getBranchId())
            );

            String subtitle = getDisplayText(
                    branchName,
                    "Chưa có thông tin chi nhánh"
            );

            String description = String.format(
                    VIETNAM_LOCALE,
                    "%d năm kinh nghiệm",
                    barber.getExperienceYears()
            );

            if (!isBlank(barber.getBio())) {
                description += " · " + barber.getBio().trim();
            }

            results.add(new SearchResult(
                    barber.getId().trim(),
                    SearchResult.Type.BARBER,
                    barber.getName().trim(),
                    subtitle,
                    description,
                    R.drawable.ic_guest_nav_account
            ));
        }

        return results;
    }

    @NonNull
    private static String buildErrorMessage(
            @NonNull String prefix,
            @Nullable String message
    ) {
        if (isBlank(message)) {
            return prefix + ". Vui lòng thử lại.";
        }

        return prefix + ": " + message.trim();
    }

    @NonNull
    private static String normalizeId(
            @Nullable String value
    ) {
        if (value == null) {
            return "";
        }

        return value.trim().toLowerCase(
                Locale.ROOT
        );
    }

    @NonNull
    private static String getDisplayText(
            @Nullable String value,
            @NonNull String fallback
    ) {
        if (isBlank(value)) {
            return fallback;
        }

        return value.trim();
    }

    private static boolean isBlank(
            @Nullable String value
    ) {
        return value == null
                || value.trim().isEmpty();
    }
}
