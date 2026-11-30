
package com.example.barber_shop.data.repository;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.barber_shop.R;
import com.example.barber_shop.data.model.Branch;
import com.example.barber_shop.data.remote.api.BranchApi;
import com.example.barber_shop.data.remote.client.RetrofitClient;
import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.BranchResponse;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public final class BranchRepository {

    private static final String PREF_NAME =
            "barberupdate_managed_branches";

    private static final String KEY_BRANCHES =
            "managed_branches";

    private static final String KEY_ID = "id";
    private static final String KEY_NAME = "name";
    private static final String KEY_ADDRESS = "address";
    private static final String KEY_WORKING_HOURS = "workingHours";
    private static final String KEY_RATING = "rating";
    private static final String KEY_IMAGE_RES_ID = "imageResId";
    private static final String KEY_STATUS = "status";

    private static final int MAX_SEARCH_LENGTH = 100;

    private static final Pattern BRANCH_UUID_PATTERN =
            Pattern.compile(
                    "^[0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}$"
            );

    public interface PublicBranchesCallback {
        void onSuccess(@NonNull List<BranchResponse> branches);

        void onError(@NonNull String message);
    }

    public interface PublicBranchCallback {
        void onSuccess(@NonNull BranchResponse branch);

        void onError(@NonNull String message);
    }

    private BranchRepository() {
    }

    public static void getPublicBranches(
            @NonNull PublicBranchesCallback callback
    ) {
        if (callback == null) {
            return;
        }

        requestPublicBranches(
                null,
                callback
        );
    }

    public static void searchPublicBranches(
            @Nullable String search,
            @NonNull PublicBranchesCallback callback
    ) {
        if (callback == null) {
            return;
        }

        if (search == null || search.trim().isEmpty()) {
            requestPublicBranches(
                    null,
                    callback
            );
            return;
        }

        String normalizedSearch = search.trim();

        if (normalizedSearch.length() > MAX_SEARCH_LENGTH
                || normalizedSearch.indexOf('\0') >= 0) {
            callback.onError(
                    "Từ khóa tìm kiếm không hợp lệ hoặc vượt quá 100 ký tự."
            );
            return;
        }

        requestPublicBranches(
                normalizedSearch,
                callback
        );
    }

    private static void requestPublicBranches(
            @Nullable String search,
            @NonNull PublicBranchesCallback callback
    ) {
        if (callback == null) {
            return;
        }

        try {
            BranchApi branchApi = RetrofitClient
                    .getInstance()
                    .create(BranchApi.class);

            Call<ApiResponse<List<BranchResponse>>> request =
                    search == null
                            ? branchApi.getPublicBranches()
                            : branchApi.searchPublicBranches(search);

            request.enqueue(
                    new Callback<ApiResponse<List<BranchResponse>>>() {

                        @Override
                        public void onResponse(
                                @NonNull Call<ApiResponse<List<BranchResponse>>> call,
                                @NonNull Response<ApiResponse<List<BranchResponse>>> response
                        ) {
                            if (!response.isSuccessful()) {
                                callback.onError(
                                        getPublicBranchHttpError(
                                                response.code()
                                        )
                                );
                                return;
                            }

                            ApiResponse<List<BranchResponse>> body =
                                    response.body();

                            if (body == null
                                    || !body.isSuccess()
                                    || body.getData() == null) {
                                callback.onError(
                                        "Dữ liệu chi nhánh từ Backend không hợp lệ."
                                );
                                return;
                            }

                            callback.onSuccess(
                                    new ArrayList<>(body.getData())
                            );
                        }

                        @Override
                        public void onFailure(
                                @NonNull Call<ApiResponse<List<BranchResponse>>> call,
                                @NonNull Throwable throwable
                        ) {
                            if (call.isCanceled()) {
                                return;
                            }

                            callback.onError(
                                    getConnectionError(
                                            throwable,
                                            "lấy danh sách chi nhánh"
                                    )
                            );
                        }
                    }
            );

        } catch (RuntimeException exception) {
            callback.onError(
                    "Không thể khởi tạo yêu cầu lấy danh sách chi nhánh."
            );
        }
    }

    public static void getPublicBranchById(
            @Nullable String branchId,
            @NonNull PublicBranchCallback callback
    ) {
        if (callback == null) {
            return;
        }

        String normalizedId = branchId == null
                ? ""
                : branchId.trim();

        if (!BRANCH_UUID_PATTERN.matcher(normalizedId).matches()) {
            callback.onError(
                    "Mã chi nhánh không đúng định dạng UUID."
            );
            return;
        }

        try {
            BranchApi branchApi = RetrofitClient
                    .getInstance()
                    .create(BranchApi.class);

            branchApi.getPublicBranchById(normalizedId).enqueue(
                    new Callback<ApiResponse<BranchResponse>>() {

                        @Override
                        public void onResponse(
                                @NonNull Call<ApiResponse<BranchResponse>> call,
                                @NonNull Response<ApiResponse<BranchResponse>> response
                        ) {
                            if (!response.isSuccessful()) {
                                callback.onError(
                                        getPublicBranchHttpError(
                                                response.code()
                                        )
                                );
                                return;
                            }

                            ApiResponse<BranchResponse> body =
                                    response.body();

                            if (body == null
                                    || !body.isSuccess()
                                    || body.getData() == null) {
                                callback.onError(
                                        "Thông tin chi nhánh từ Backend không hợp lệ."
                                );
                                return;
                            }

                            callback.onSuccess(body.getData());
                        }

                        @Override
                        public void onFailure(
                                @NonNull Call<ApiResponse<BranchResponse>> call,
                                @NonNull Throwable throwable
                        ) {
                            if (call.isCanceled()) {
                                return;
                            }

                            callback.onError(
                                    getConnectionError(
                                            throwable,
                                            "lấy chi tiết chi nhánh"
                                    )
                            );
                        }
                    }
            );

        } catch (RuntimeException exception) {
            callback.onError(
                    "Không thể khởi tạo yêu cầu lấy chi tiết chi nhánh."
            );
        }
    }

    @NonNull
    private static String getPublicBranchHttpError(
            int statusCode
    ) {
        if (statusCode == 400 || statusCode == 422) {
            return "Thông tin yêu cầu chi nhánh không hợp lệ.";
        }

        if (statusCode == 401 || statusCode == 403) {
            return "Bạn không có quyền truy cập thông tin chi nhánh này.";
        }

        if (statusCode == 404) {
            return "Không tìm thấy chi nhánh hoặc chi nhánh không còn hoạt động.";
        }

        if (statusCode == 429) {
            return "Bạn đã gửi quá nhiều yêu cầu. Vui lòng thử lại sau.";
        }

        if (statusCode >= 500) {
            return "Máy chủ đang gặp sự cố. Vui lòng thử lại sau.";
        }

        return "Không thể lấy dữ liệu chi nhánh. Mã lỗi HTTP: "
                + statusCode;
    }

    @NonNull
    private static String getConnectionError(
            @Nullable Throwable throwable,
            @NonNull String action
    ) {
        if (throwable instanceof IOException) {
            return "Không thể kết nối Backend để "
                    + action
                    + ". Vui lòng kiểm tra mạng và máy chủ.";
        }

        return "Đã xảy ra lỗi khi xử lý kết quả "
                + action
                + ".";
    }

    public static List<Branch> getSampleBranches() {
        List<Branch> branches = new ArrayList<>();

        branches.add(new Branch(
                "CN001",
                "Barber Shop - Chi nhánh 01",
                "Địa chỉ minh họa 01",
                "08:00 - 21:00",
                4.8,
                R.drawable.ic_guest_nav_branch
        ));

        branches.add(new Branch(
                "CN002",
                "Barber Shop - Chi nhánh 02",
                "Địa chỉ minh họa 02",
                "08:30 - 21:30",
                4.7,
                R.drawable.ic_guest_nav_branch
        ));

        branches.add(new Branch(
                "CN003",
                "Barber Shop - Chi nhánh 03",
                "Địa chỉ minh họa 03",
                "09:00 - 22:00",
                4.9,
                R.drawable.ic_guest_nav_branch
        ));

        return branches;
    }

    @Nullable
    public static Branch findById(String branchId) {
        if (branchId == null) {
            return null;
        }

        for (Branch branch : getSampleBranches()) {
            if (branch.getId().equals(branchId)) {
                return branch;
            }
        }

        return null;
    }

    public static synchronized List<Branch> getManagedBranches(
            Context context
    ) {
        return readManagedBranches(context);
    }

    @Nullable
    public static synchronized Branch findManagedById(
            Context context,
            String branchId
    ) {
        if (branchId == null
                || branchId.trim().isEmpty()) {
            return null;
        }

        List<Branch> branches =
                readManagedBranches(context);

        for (Branch branch : branches) {
            if (branch.getId().equalsIgnoreCase(
                    branchId.trim()
            )) {
                return branch;
            }
        }

        return null;
    }

    public static synchronized boolean addManagedBranch(
            Context context,
            Branch newBranch
    ) {
        if (!isValidManagedBranch(newBranch)) {
            return false;
        }

        List<Branch> branches =
                readManagedBranches(context);

        for (Branch branch : branches) {
            if (branch.getId().equalsIgnoreCase(
                    newBranch.getId().trim()
            )) {
                return false;
            }
        }

        branches.add(newBranch);

        return writeManagedBranches(
                context,
                branches
        );
    }

    public static synchronized boolean updateManagedBranch(
            Context context,
            Branch updatedBranch
    ) {
        if (!isValidManagedBranch(updatedBranch)) {
            return false;
        }

        List<Branch> branches =
                readManagedBranches(context);

        for (int i = 0; i < branches.size(); i++) {
            Branch currentBranch = branches.get(i);

            if (currentBranch.getId().equalsIgnoreCase(
                    updatedBranch.getId().trim()
            )) {
                branches.set(
                        i,
                        updatedBranch
                );

                return writeManagedBranches(
                        context,
                        branches
                );
            }
        }

        return false;
    }

    public static synchronized boolean updateManagedBranchStatus(
            Context context,
            String branchId,
            String newStatus
    ) {
        if (branchId == null
                || branchId.trim().isEmpty()) {
            return false;
        }

        if (!Branch.STATUS_ACTIVE.equals(newStatus)
                && !Branch.STATUS_INACTIVE.equals(newStatus)) {
            return false;
        }

        List<Branch> branches =
                readManagedBranches(context);

        for (int i = 0; i < branches.size(); i++) {
            Branch currentBranch = branches.get(i);

            if (currentBranch.getId().equalsIgnoreCase(
                    branchId.trim()
            )) {
                Branch updatedBranch = new Branch(
                        currentBranch.getId(),
                        currentBranch.getName(),
                        currentBranch.getAddress(),
                        currentBranch.getWorkingHours(),
                        currentBranch.getRating(),
                        currentBranch.getImageResId(),
                        newStatus
                );

                branches.set(
                        i,
                        updatedBranch
                );

                return writeManagedBranches(
                        context,
                        branches
                );
            }
        }

        return false;
    }

    private static boolean isValidManagedBranch(
            Branch branch
    ) {
        if (branch == null) {
            return false;
        }

        if (isBlank(branch.getId())
                || isBlank(branch.getName())
                || isBlank(branch.getAddress())
                || isBlank(branch.getWorkingHours())) {
            return false;
        }

        if (!branch.hasKnownStatus()) {
            return false;
        }

        double rating = branch.getRating();

        return !Double.isNaN(rating)
                && !Double.isInfinite(rating)
                && rating >= 0
                && rating <= 5;
    }

    private static boolean isBlank(String value) {
        return value == null
                || value.trim().isEmpty();
    }

    private static List<Branch> readManagedBranches(
            Context context
    ) {
        SharedPreferences preferences =
                getPreferences(context);

        String storedData = preferences.getString(
                KEY_BRANCHES,
                "[]"
        );

        List<Branch> branches = new ArrayList<>();

        if (storedData == null
                || storedData.trim().isEmpty()) {
            return branches;
        }

        try {
            JSONArray jsonArray =
                    new JSONArray(storedData);

            for (int i = 0; i < jsonArray.length(); i++) {
                JSONObject jsonObject =
                        jsonArray.getJSONObject(i);

                String id = jsonObject.optString(
                        KEY_ID,
                        ""
                );

                String name = jsonObject.optString(
                        KEY_NAME,
                        ""
                );

                String address = jsonObject.optString(
                        KEY_ADDRESS,
                        ""
                );

                String workingHours = jsonObject.optString(
                        KEY_WORKING_HOURS,
                        ""
                );

                double rating = jsonObject.optDouble(
                        KEY_RATING,
                        0.0
                );

                int imageResId = jsonObject.optInt(
                        KEY_IMAGE_RES_ID,
                        R.drawable.ic_guest_nav_branch
                );

                String status = jsonObject.optString(
                        KEY_STATUS,
                        Branch.STATUS_UNKNOWN
                );

                Branch branch = new Branch(
                        id,
                        name,
                        address,
                        workingHours,
                        rating,
                        imageResId,
                        status
                );

                branches.add(branch);
            }

        } catch (JSONException exception) {
            throw new IllegalStateException(
                    "Không thể đọc dữ liệu chi nhánh đã lưu.",
                    exception
            );
        }

        return branches;
    }

    private static boolean writeManagedBranches(
            Context context,
            List<Branch> branches
    ) {
        JSONArray jsonArray = new JSONArray();

        try {
            for (Branch branch : branches) {
                JSONObject jsonObject =
                        new JSONObject();

                jsonObject.put(
                        KEY_ID,
                        branch.getId()
                );

                jsonObject.put(
                        KEY_NAME,
                        branch.getName()
                );

                jsonObject.put(
                        KEY_ADDRESS,
                        branch.getAddress()
                );

                jsonObject.put(
                        KEY_WORKING_HOURS,
                        branch.getWorkingHours()
                );

                jsonObject.put(
                        KEY_RATING,
                        branch.getRating()
                );

                jsonObject.put(
                        KEY_IMAGE_RES_ID,
                        branch.getImageResId()
                );

                jsonObject.put(
                        KEY_STATUS,
                        branch.getStatus()
                );

                jsonArray.put(jsonObject);
            }

        } catch (JSONException exception) {
            return false;
        }

        return getPreferences(context)
                .edit()
                .putString(
                        KEY_BRANCHES,
                        jsonArray.toString()
                )
                .commit();
    }

    private static SharedPreferences getPreferences(
            Context context
    ) {
        return context.getApplicationContext()
                .getSharedPreferences(
                        PREF_NAME,
                        Context.MODE_PRIVATE
                );
    }
}
