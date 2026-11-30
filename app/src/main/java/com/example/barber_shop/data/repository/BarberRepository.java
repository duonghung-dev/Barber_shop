
package com.example.barber_shop.data.repository;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.barber_shop.R;
import com.example.barber_shop.data.model.Barber;
import com.example.barber_shop.data.remote.api.BarberApi;
import com.example.barber_shop.data.remote.client.RetrofitClient;
import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.BarberResponse;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public final class BarberRepository {

    private static final String PREFS_NAME =
            "barber_update_admin_barbers";

    private static final String KEY_MANAGED_BARBERS =
            "managed_barbers";

    private static final Pattern BARBER_ID_PATTERN =
            Pattern.compile("^[A-Za-z0-9_-]{3,30}$");

    private static final Pattern BARBER_UUID_PATTERN =
            Pattern.compile("^[0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}$");

    private BarberRepository() {
    }

    public interface PublicBarbersCallback {
        void onSuccess(@NonNull List<BarberResponse> barbers);

        void onError(@NonNull String message);
    }

    public interface PublicBarberCallback {
        void onSuccess(@NonNull BarberResponse barber);

        void onError(@NonNull String message);
    }

    public static void getPublicBarbers(
            @NonNull PublicBarbersCallback callback
    ) {
        filterPublicBarbers(null, null, null, callback);
    }

    public static void searchPublicBarbers(
            @Nullable String search,
            @NonNull PublicBarbersCallback callback
    ) {
        filterPublicBarbers(search, null, null, callback);
    }

    public static void getPublicBarbersByBranch(
            @Nullable String branchId,
            @NonNull PublicBarbersCallback callback
    ) {
        if (callback == null) {
            return;
        }

        if (!isValidUuid(branchId)) {
            callback.onError(
                    "Mã chi nhánh không đúng định dạng UUID."
            );
            return;
        }

        filterPublicBarbers(
                null,
                branchId.trim(),
                null,
                callback
        );
    }

    public static void getPublicBarbersByService(
            @Nullable String serviceId,
            @NonNull PublicBarbersCallback callback
    ) {
        if (callback == null) {
            return;
        }

        if (!isValidUuid(serviceId)) {
            callback.onError(
                    "Mã dịch vụ không đúng định dạng UUID."
            );
            return;
        }

        filterPublicBarbers(
                null,
                null,
                serviceId.trim(),
                callback
        );
    }

    public static void filterPublicBarbers(
            @Nullable String search,
            @Nullable String branchId,
            @Nullable String serviceId,
            @NonNull PublicBarbersCallback callback
    ) {
        if (callback == null) {
            return;
        }

        String normalizedSearch =
                normalizeOptionalFilter(search);

        String normalizedBranchId =
                normalizeOptionalFilter(branchId);

        String normalizedServiceId =
                normalizeOptionalFilter(serviceId);

        if (normalizedSearch != null
                && (normalizedSearch.length() > 100
                || normalizedSearch.indexOf('\0') >= 0)) {

            callback.onError(
                    "Từ khóa tìm kiếm không hợp lệ hoặc vượt quá 100 ký tự."
            );
            return;
        }

        if (normalizedBranchId != null
                && !isValidUuid(normalizedBranchId)) {

            callback.onError(
                    "Mã chi nhánh không đúng định dạng UUID."
            );
            return;
        }

        if (normalizedServiceId != null
                && !isValidUuid(normalizedServiceId)) {

            callback.onError(
                    "Mã dịch vụ không đúng định dạng UUID."
            );
            return;
        }

        try {
            BarberApi api = RetrofitClient
                    .getInstance()
                    .create(BarberApi.class);

            Call<ApiResponse<List<BarberResponse>>> call =
                    normalizedSearch == null
                            && normalizedBranchId == null
                            && normalizedServiceId == null
                            ? api.getPublicBarbers()
                            : api.filterPublicBarbers(
                            normalizedSearch,
                            normalizedBranchId,
                            normalizedServiceId
                    );

            call.enqueue(
                    new Callback<ApiResponse<List<BarberResponse>>>() {

                        @Override
                        public void onResponse(
                                @NonNull Call<ApiResponse<List<BarberResponse>>> call,
                                @NonNull Response<ApiResponse<List<BarberResponse>>> response
                        ) {
                            if (!response.isSuccessful()) {
                                callback.onError(
                                        getPublicBarberHttpError(
                                                response.code()
                                        )
                                );
                                return;
                            }

                            ApiResponse<List<BarberResponse>> body =
                                    response.body();

                            if (body == null
                                    || !body.isSuccess()
                                    || body.getData() == null) {

                                callback.onError(
                                        "Danh sách Barber từ Backend không hợp lệ."
                                );
                                return;
                            }

                            callback.onSuccess(
                                    new ArrayList<>(body.getData())
                            );
                        }

                        @Override
                        public void onFailure(
                                @NonNull Call<ApiResponse<List<BarberResponse>>> call,
                                @NonNull Throwable throwable
                        ) {
                            if (!call.isCanceled()) {
                                callback.onError(
                                        getPublicBarberNetworkError(
                                                throwable
                                        )
                                );
                            }
                        }
                    }
            );

        } catch (RuntimeException exception) {
            callback.onError(
                    "Không thể khởi tạo yêu cầu lấy danh sách Barber."
            );
        }
    }

    public static void getPublicBarberById(
            @Nullable String barberId,
            @NonNull PublicBarberCallback callback
    ) {
        if (callback == null) {
            return;
        }

        if (!isValidUuid(barberId)) {
            callback.onError(
                    "Mã Barber không đúng định dạng UUID."
            );
            return;
        }

        try {
            BarberApi api = RetrofitClient
                    .getInstance()
                    .create(BarberApi.class);

            api.getPublicBarberById(barberId.trim()).enqueue(
                    new Callback<ApiResponse<BarberResponse>>() {

                        @Override
                        public void onResponse(
                                @NonNull Call<ApiResponse<BarberResponse>> call,
                                @NonNull Response<ApiResponse<BarberResponse>> response
                        ) {
                            if (!response.isSuccessful()) {
                                callback.onError(
                                        getPublicBarberHttpError(
                                                response.code()
                                        )
                                );
                                return;
                            }

                            ApiResponse<BarberResponse> body =
                                    response.body();

                            if (body == null
                                    || !body.isSuccess()
                                    || body.getData() == null) {

                                callback.onError(
                                        "Thông tin Barber từ Backend không hợp lệ."
                                );
                                return;
                            }

                            callback.onSuccess(
                                    body.getData()
                            );
                        }

                        @Override
                        public void onFailure(
                                @NonNull Call<ApiResponse<BarberResponse>> call,
                                @NonNull Throwable throwable
                        ) {
                            if (!call.isCanceled()) {
                                callback.onError(
                                        getPublicBarberNetworkError(
                                                throwable
                                        )
                                );
                            }
                        }
                    }
            );

        } catch (RuntimeException exception) {
            callback.onError(
                    "Không thể khởi tạo yêu cầu lấy chi tiết Barber."
            );
        }
    }

    @Nullable
    private static String normalizeOptionalFilter(
            @Nullable String value
    ) {
        if (value == null) {
            return null;
        }

        String normalized = value.trim();

        return normalized.isEmpty()
                ? null
                : normalized;
    }

    private static boolean isValidUuid(
            @Nullable String value
    ) {
        return value != null
                && BARBER_UUID_PATTERN.matcher(
                value.trim()
        ).matches();
    }

    @NonNull
    private static String getPublicBarberHttpError(
            int statusCode
    ) {
        if (statusCode == 400 || statusCode == 422) {
            return "Thông tin tìm kiếm hoặc mã Barber không hợp lệ.";
        }

        if (statusCode == 401 || statusCode == 403) {
            return "Bạn không có quyền xem thông tin Barber này.";
        }

        if (statusCode == 404) {
            return "Không tìm thấy Barber hoặc Barber không còn hoạt động.";
        }

        if (statusCode == 429) {
            return "Bạn đã gửi quá nhiều yêu cầu. Vui lòng thử lại sau.";
        }

        if (statusCode >= 500) {
            return "Máy chủ đang gặp sự cố. Vui lòng thử lại sau.";
        }

        return "Không thể lấy dữ liệu Barber. Mã lỗi HTTP: "
                + statusCode;
    }

    @NonNull
    private static String getPublicBarberNetworkError(
            @NonNull Throwable throwable
    ) {
        if (throwable instanceof IOException) {
            return "Không thể kết nối Backend. Vui lòng kiểm tra mạng và máy chủ.";
        }

        return "Đã xảy ra lỗi khi xử lý dữ liệu Barber từ Backend.";
    }

    public static List<Barber> getSampleBarbers() {

        List<Barber> barbers = new ArrayList<>();

        barbers.add(new Barber(
                "B001",
                "Nguyễn Minh Anh",
                "CN001",
                "Cắt tóc nam",
                5,
                4.8,
                R.drawable.ic_guest_nav_account
        ));

        barbers.add(new Barber(
                "B002",
                "Trần Gia Bảo",
                "CN001",
                "Tạo kiểu",
                4,
                4.7,
                R.drawable.ic_guest_nav_account
        ));

        barbers.add(new Barber(
                "B003",
                "Lê Hoàng Nam",
                "CN002",
                "Chăm sóc tóc",
                6,
                4.9,
                R.drawable.ic_guest_nav_account
        ));

        barbers.add(new Barber(
                "B004",
                "Phạm Quốc Huy",
                "CN002",
                "Cắt tóc nam",
                3,
                4.6,
                R.drawable.ic_guest_nav_account
        ));

        barbers.add(new Barber(
                "B005",
                "Đỗ Thanh Phong",
                "CN003",
                "Tạo kiểu",
                7,
                4.9,
                R.drawable.ic_guest_nav_account
        ));

        barbers.add(new Barber(
                "B006",
                "Võ Minh Khang",
                "CN003",
                "Cắt tóc nam",
                5,
                4.8,
                R.drawable.ic_guest_nav_account
        ));

        return barbers;
    }

    @Nullable
    public static Barber findById(String barberId) {

        if (barberId == null) {
            return null;
        }

        for (Barber barber : getSampleBarbers()) {

            if (barber.getId().equals(barberId)) {
                return barber;
            }
        }

        return null;
    }

    public static List<Barber> getBarbersForBranch(
            String branchId
    ) {

        List<Barber> result = new ArrayList<>();

        if (branchId == null) {
            return result;
        }

        for (Barber barber : getSampleBarbers()) {

            if (barber.getBranchId().equals(branchId)) {
                result.add(barber);
            }
        }

        return result;
    }

    @NonNull
    public static synchronized List<Barber> getManagedBarbers(
            @NonNull Context context
    ) {
        return readManagedBarbers(context);
    }

    @Nullable
    public static synchronized Barber findManagedById(
            @NonNull Context context,
            @Nullable String barberId
    ) {
        if (barberId == null
                || barberId.trim().isEmpty()) {
            return null;
        }

        String normalizedId = barberId.trim();

        List<Barber> barbers =
                readManagedBarbers(context);

        for (Barber barber : barbers) {

            if (barber.getId().equalsIgnoreCase(
                    normalizedId
            )) {
                return barber;
            }
        }

        return null;
    }

    @NonNull
    public static synchronized List<Barber>
    getManagedBarbersForBranch(
            @NonNull Context context,
            @Nullable String branchId
    ) {
        List<Barber> result = new ArrayList<>();

        if (branchId == null
                || branchId.trim().isEmpty()) {
            return result;
        }

        String normalizedBranchId =
                branchId.trim();

        List<Barber> barbers =
                readManagedBarbers(context);

        for (Barber barber : barbers) {

            if (barber.getBranchId().equalsIgnoreCase(
                    normalizedBranchId
            )) {
                result.add(barber);
            }
        }

        return result;
    }

    public static synchronized boolean addManagedBarber(
            @NonNull Context context,
            @Nullable Barber barber
    ) {
        if (!isValidManagedBarber(barber)) {
            return false;
        }

        if (!hasExistingManagedBranch(
                context,
                barber.getBranchId()
        )) {
            return false;
        }

        List<Barber> barbers =
                readManagedBarbers(context);

        for (Barber existingBarber : barbers) {

            if (existingBarber.getId().equalsIgnoreCase(
                    barber.getId()
            )) {
                return false;
            }
        }

        barbers.add(barber);

        return writeManagedBarbers(
                context,
                barbers
        );
    }

    public static synchronized boolean updateManagedBarber(
            @NonNull Context context,
            @Nullable Barber barber
    ) {
        if (!isValidManagedBarber(barber)) {
            return false;
        }

        if (!hasExistingManagedBranch(
                context,
                barber.getBranchId()
        )) {
            return false;
        }

        List<Barber> barbers =
                readManagedBarbers(context);

        for (int i = 0; i < barbers.size(); i++) {

            Barber existingBarber =
                    barbers.get(i);

            if (existingBarber.getId().equalsIgnoreCase(
                    barber.getId()
            )) {
                barbers.set(i, barber);

                return writeManagedBarbers(
                        context,
                        barbers
                );
            }
        }

        return false;
    }

    public static synchronized boolean updateManagedBarberStatus(
            @NonNull Context context,
            @Nullable String barberId,
            @Nullable String newStatus
    ) {
        if (barberId == null
                || barberId.trim().isEmpty()) {
            return false;
        }

        String normalizedStatus =
                normalizeStatus(newStatus);

        if (Barber.STATUS_UNKNOWN.equals(
                normalizedStatus
        )) {
            return false;
        }

        List<Barber> barbers =
                readManagedBarbers(context);

        for (int i = 0; i < barbers.size(); i++) {

            Barber currentBarber =
                    barbers.get(i);

            if (!currentBarber.getId().equalsIgnoreCase(
                    barberId.trim()
            )) {
                continue;
            }

            Barber updatedBarber = new Barber(
                    currentBarber.getId(),
                    currentBarber.getName(),
                    currentBarber.getBranchId(),
                    currentBarber.getSpecialty(),
                    currentBarber.getExperienceYears(),
                    currentBarber.getRating(),
                    currentBarber.getImageResId(),
                    currentBarber.getPhone(),
                    normalizedStatus
            );

            barbers.set(
                    i,
                    updatedBarber
            );

            return writeManagedBarbers(
                    context,
                    barbers
            );
        }

        return false;
    }

    private static boolean isValidManagedBarber(
            @Nullable Barber barber
    ) {
        if (barber == null) {
            return false;
        }

        if (!isNonBlank(barber.getId())
                || !BARBER_ID_PATTERN.matcher(
                barber.getId()
        ).matches()) {
            return false;
        }

        if (!isNonBlank(barber.getName())) {
            return false;
        }

        if (!isNonBlank(barber.getBranchId())) {
            return false;
        }

        if (!isNonBlank(barber.getSpecialty())) {
            return false;
        }

        if (!isNonBlank(barber.getPhone())) {
            return false;
        }

        if (barber.getExperienceYears() < 0) {
            return false;
        }

        double rating = barber.getRating();

        if (Double.isNaN(rating)
                || Double.isInfinite(rating)
                || rating < 0
                || rating > 5) {
            return false;
        }

        if (barber.getImageResId() < 0) {
            return false;
        }

        return barber.hasKnownStatus();
    }

    private static boolean hasExistingManagedBranch(
            @NonNull Context context,
            @Nullable String branchId
    ) {
        if (!isNonBlank(branchId)) {
            return false;
        }

        return BranchRepository.findManagedById(
                context,
                branchId.trim()
        ) != null;
    }

    private static boolean isNonBlank(
            @Nullable String value
    ) {
        return value != null
                && !value.trim().isEmpty();
    }

    @NonNull
    private static String normalizeStatus(
            @Nullable String status
    ) {
        if (status == null) {
            return Barber.STATUS_UNKNOWN;
        }

        String normalized =
                status.trim().toUpperCase(
                        Locale.ROOT
                );

        if (Barber.STATUS_ACTIVE.equals(normalized)) {
            return Barber.STATUS_ACTIVE;
        }

        if (Barber.STATUS_INACTIVE.equals(normalized)) {
            return Barber.STATUS_INACTIVE;
        }

        return Barber.STATUS_UNKNOWN;
    }

    @NonNull
    private static List<Barber> readManagedBarbers(
            @NonNull Context context
    ) {
        SharedPreferences preferences =
                context.getApplicationContext()
                        .getSharedPreferences(
                                PREFS_NAME,
                                Context.MODE_PRIVATE
                        );

        String jsonData = preferences.getString(
                KEY_MANAGED_BARBERS,
                "[]"
        );

        List<Barber> result = new ArrayList<>();

        if (jsonData == null) {
            return result;
        }

        try {
            JSONArray jsonArray =
                    new JSONArray(jsonData);

            for (int i = 0; i < jsonArray.length(); i++) {

                JSONObject jsonObject =
                        jsonArray.getJSONObject(i);

                Barber barber = new Barber(
                        jsonObject.getString("id"),
                        jsonObject.getString("name"),
                        jsonObject.getString("branchId"),
                        jsonObject.getString("specialty"),
                        jsonObject.getInt("experienceYears"),
                        jsonObject.getDouble("rating"),
                        jsonObject.optInt("imageResId", 0),
                        jsonObject.optString("phone", ""),
                        jsonObject.optString(
                                "status",
                                Barber.STATUS_UNKNOWN
                        )
                );

                result.add(barber);
            }

            return result;

        } catch (JSONException exception) {
            throw new IllegalStateException(
                    "Dữ liệu Barber đã lưu không hợp lệ.",
                    exception
            );
        }
    }

    private static boolean writeManagedBarbers(
            @NonNull Context context,
            @NonNull List<Barber> barbers
    ) {
        JSONArray jsonArray = new JSONArray();

        try {
            for (Barber barber : barbers) {

                JSONObject jsonObject =
                        new JSONObject();

                jsonObject.put(
                        "id",
                        barber.getId()
                );

                jsonObject.put(
                        "name",
                        barber.getName()
                );

                jsonObject.put(
                        "branchId",
                        barber.getBranchId()
                );

                jsonObject.put(
                        "specialty",
                        barber.getSpecialty()
                );

                jsonObject.put(
                        "experienceYears",
                        barber.getExperienceYears()
                );

                jsonObject.put(
                        "rating",
                        barber.getRating()
                );

                jsonObject.put(
                        "imageResId",
                        barber.getImageResId()
                );

                jsonObject.put(
                        "phone",
                        barber.getPhone()
                );

                jsonObject.put(
                        "status",
                        barber.getStatus()
                );

                jsonArray.put(jsonObject);
            }

        } catch (JSONException exception) {
            throw new IllegalStateException(
                    "Không thể chuyển đổi dữ liệu Barber.",
                    exception
            );
        }

        SharedPreferences preferences =
                context.getApplicationContext()
                        .getSharedPreferences(
                                PREFS_NAME,
                                Context.MODE_PRIVATE
                        );

        return preferences.edit()
                .putString(
                        KEY_MANAGED_BARBERS,
                        jsonArray.toString()
                )
                .commit();
    }
}
