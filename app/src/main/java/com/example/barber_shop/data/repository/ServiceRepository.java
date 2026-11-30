
package com.example.barber_shop.data.repository;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.barber_shop.R;
import com.example.barber_shop.data.model.SalonService;
import com.example.barber_shop.data.remote.api.ServiceApi;
import com.example.barber_shop.data.remote.client.RetrofitClient;
import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.ServiceResponse;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public final class ServiceRepository {

    private static final String PREF_NAME =
            "barber_update_admin_services";

    private static final String KEY_MANAGED_SERVICES =
            "managed_services";

    private static final Pattern SERVICE_ID_PATTERN =
            Pattern.compile("^[A-Za-z0-9_-]{3,30}$");

    private static final Pattern SERVICE_UUID_PATTERN =
            Pattern.compile("^[0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}$");

    public interface PublicServicesCallback {
        void onSuccess(@NonNull List<ServiceResponse> services);
        void onError(@NonNull String message);
    }

    public interface PublicServiceCallback {
        void onSuccess(@NonNull ServiceResponse service);
        void onError(@NonNull String message);
    }

    private ServiceRepository() {
    }

    public static void getPublicServices(
            @NonNull PublicServicesCallback callback
    ) {
        requestPublicServices(null, callback);
    }

    public static void searchPublicServices(
            @Nullable String search,
            @NonNull PublicServicesCallback callback
    ) {
        if (callback == null) {
            return;
        }

        if (search == null || search.trim().isEmpty()) {
            requestPublicServices(null, callback);
            return;
        }

        String normalizedSearch = search.trim();

        if (normalizedSearch.length() > 100) {
            callback.onError(
                    "Từ khóa tìm kiếm không được vượt quá 100 ký tự."
            );
            return;
        }

        requestPublicServices(normalizedSearch, callback);
    }

    private static void requestPublicServices(
            @Nullable String search,
            @NonNull PublicServicesCallback callback
    ) {
        if (callback == null) {
            return;
        }

        try {
            ServiceApi api = RetrofitClient
                    .getInstance()
                    .create(ServiceApi.class);

            Call<ApiResponse<List<ServiceResponse>>> request =
                    search == null
                            ? api.getPublicServices()
                            : api.searchPublicServices(search);

            request.enqueue(
                    new Callback<ApiResponse<List<ServiceResponse>>>() {

                        @Override
                        public void onResponse(
                                @NonNull Call<ApiResponse<List<ServiceResponse>>> call,
                                @NonNull Response<ApiResponse<List<ServiceResponse>>> response
                        ) {
                            if (!response.isSuccessful()) {
                                callback.onError(
                                        getPublicServiceError(
                                                response.code()
                                        )
                                );
                                return;
                            }

                            ApiResponse<List<ServiceResponse>> body =
                                    response.body();

                            if (body == null
                                    || !body.isSuccess()
                                    || body.getData() == null) {
                                callback.onError(
                                        "Dữ liệu dịch vụ từ Backend không hợp lệ."
                                );
                                return;
                            }

                            callback.onSuccess(
                                    new ArrayList<>(body.getData())
                            );
                        }

                        @Override
                        public void onFailure(
                                @NonNull Call<ApiResponse<List<ServiceResponse>>> call,
                                @NonNull Throwable throwable
                        ) {
                            if (!call.isCanceled()) {
                                callback.onError(
                                        "Không thể kết nối hoặc đọc dữ liệu dịch vụ từ Backend."
                                );
                            }
                        }
                    }
            );

        } catch (RuntimeException exception) {
            callback.onError(
                    "Không thể khởi tạo yêu cầu lấy dịch vụ."
            );
        }
    }

    public static void getPublicServiceById(
            @Nullable String serviceId,
            @NonNull PublicServiceCallback callback
    ) {
        if (callback == null) {
            return;
        }

        String normalizedId = serviceId == null
                ? ""
                : serviceId.trim();

        if (!SERVICE_UUID_PATTERN.matcher(normalizedId).matches()) {
            callback.onError(
                    "Mã dịch vụ không đúng định dạng UUID."
            );
            return;
        }

        try {
            ServiceApi api = RetrofitClient
                    .getInstance()
                    .create(ServiceApi.class);

            api.getPublicServiceById(normalizedId).enqueue(
                    new Callback<ApiResponse<ServiceResponse>>() {

                        @Override
                        public void onResponse(
                                @NonNull Call<ApiResponse<ServiceResponse>> call,
                                @NonNull Response<ApiResponse<ServiceResponse>> response
                        ) {
                            if (!response.isSuccessful()) {
                                callback.onError(
                                        getPublicServiceError(
                                                response.code()
                                        )
                                );
                                return;
                            }

                            ApiResponse<ServiceResponse> body =
                                    response.body();

                            if (body == null
                                    || !body.isSuccess()
                                    || body.getData() == null) {
                                callback.onError(
                                        "Thông tin dịch vụ từ Backend không hợp lệ."
                                );
                                return;
                            }

                            callback.onSuccess(body.getData());
                        }

                        @Override
                        public void onFailure(
                                @NonNull Call<ApiResponse<ServiceResponse>> call,
                                @NonNull Throwable throwable
                        ) {
                            if (!call.isCanceled()) {
                                callback.onError(
                                        "Không thể kết nối hoặc đọc chi tiết dịch vụ từ Backend."
                                );
                            }
                        }
                    }
            );

        } catch (RuntimeException exception) {
            callback.onError(
                    "Không thể khởi tạo yêu cầu lấy chi tiết dịch vụ."
            );
        }
    }

    @NonNull
    private static String getPublicServiceError(int statusCode) {
        if (statusCode == 400 || statusCode == 422) {
            return "Tham số yêu cầu dịch vụ không hợp lệ.";
        }

        if (statusCode == 404) {
            return "Không tìm thấy dịch vụ hoặc dịch vụ không còn hoạt động.";
        }

        if (statusCode == 429) {
            return "Có quá nhiều yêu cầu. Vui lòng thử lại sau.";
        }

        if (statusCode >= 500) {
            return "Máy chủ đang gặp sự cố. Vui lòng thử lại sau.";
        }

        return "Không thể lấy dữ liệu dịch vụ. Mã lỗi HTTP: " + statusCode;
    }

    public static List<SalonService> getSampleServices() {

        List<SalonService> services = new ArrayList<>();

        services.add(new SalonService(
                "DV001",
                "Cắt tóc nam",
                "Cắt tóc",
                "Tư vấn và cắt tóc phù hợp với khuôn mặt.",
                30,
                100000,
                R.drawable.ic_splash_scissors
        ));

        services.add(new SalonService(
                "DV002",
                "Cắt tóc + Gội",
                "Cắt tóc",
                "Cắt tóc kết hợp gội và sấy hoàn thiện.",
                45,
                150000,
                R.drawable.ic_splash_scissors
        ));

        services.add(new SalonService(
                "DV003",
                "Tạo kiểu Pomade",
                "Tạo kiểu",
                "Tạo kiểu tóc bằng sản phẩm chuyên dụng.",
                20,
                80000,
                R.drawable.ic_splash_scissors
        ));

        services.add(new SalonService(
                "DV004",
                "Uốn tạo kiểu",
                "Tạo kiểu",
                "Tạo độ phồng và định hình kiểu tóc.",
                90,
                350000,
                R.drawable.ic_splash_scissors
        ));

        services.add(new SalonService(
                "DV005",
                "Gội đầu thư giãn",
                "Chăm sóc",
                "Làm sạch da đầu và massage thư giãn.",
                25,
                70000,
                R.drawable.ic_splash_scissors
        ));

        services.add(new SalonService(
                "DV006",
                "Chăm sóc tóc",
                "Chăm sóc",
                "Dưỡng và phục hồi tóc cơ bản.",
                50,
                180000,
                R.drawable.ic_splash_scissors
        ));

        return services;
    }

    public static List<SalonService> getServicesForBranch(
            String branchId
    ) {
        if (branchId == null) {
            return getSampleServices();
        }

        Set<String> serviceIds;

        switch (branchId) {

            case "CN001":
                serviceIds = new HashSet<>(
                        Arrays.asList(
                                "DV001", "DV002", "DV003",
                                "DV004", "DV005", "DV006"
                        )
                );
                break;

            case "CN002":
                serviceIds = new HashSet<>(
                        Arrays.asList(
                                "DV001", "DV002",
                                "DV003", "DV005"
                        )
                );
                break;

            case "CN003":
                serviceIds = new HashSet<>(
                        Arrays.asList(
                                "DV001", "DV003", "DV004",
                                "DV005", "DV006"
                        )
                );
                break;

            default:
                return new ArrayList<>();
        }

        List<SalonService> result = new ArrayList<>();

        for (SalonService service : getSampleServices()) {
            if (serviceIds.contains(service.getId())) {
                result.add(service);
            }
        }

        return result;
    }

    @Nullable
    public static SalonService findById(
            String serviceId
    ) {
        if (serviceId == null) {
            return null;
        }

        for (SalonService service : getSampleServices()) {
            if (service.getId().equals(serviceId)) {
                return service;
            }
        }

        return null;
    }

    @NonNull
    public static synchronized List<SalonService> getManagedServices(
            @NonNull Context context
    ) {
        return readManagedServices(context);
    }

    @Nullable
    public static synchronized SalonService findManagedById(
            @NonNull Context context,
            @Nullable String serviceId
    ) {
        if (serviceId == null
                || serviceId.trim().isEmpty()) {
            return null;
        }

        String normalizedId = serviceId.trim();

        List<SalonService> services =
                readManagedServices(context);

        for (SalonService service : services) {
            if (service.getId().equalsIgnoreCase(
                    normalizedId
            )) {
                return service;
            }
        }

        return null;
    }

    public static synchronized boolean addManagedService(
            @NonNull Context context,
            @NonNull SalonService service
    ) {
        validateService(service);

        List<SalonService> services =
                readManagedServices(context);

        for (SalonService existingService : services) {
            if (existingService.getId().equalsIgnoreCase(
                    service.getId()
            )) {
                return false;
            }
        }

        services.add(service);

        saveManagedServices(
                context,
                services
        );

        return true;
    }

    public static synchronized boolean updateManagedService(
            @NonNull Context context,
            @NonNull SalonService updatedService
    ) {
        validateService(updatedService);

        List<SalonService> services =
                readManagedServices(context);

        for (int i = 0; i < services.size(); i++) {
            SalonService existingService =
                    services.get(i);

            if (existingService.getId().equalsIgnoreCase(
                    updatedService.getId()
            )) {
                services.set(
                        i,
                        updatedService
                );

                saveManagedServices(
                        context,
                        services
                );

                return true;
            }
        }

        return false;
    }

    public static synchronized boolean updateManagedServiceStatus(
            @NonNull Context context,
            @Nullable String serviceId,
            @Nullable String newStatus
    ) {
        if (serviceId == null
                || serviceId.trim().isEmpty()) {
            return false;
        }

        if (!SalonService.STATUS_ACTIVE.equalsIgnoreCase(
                newStatus
        ) && !SalonService.STATUS_INACTIVE.equalsIgnoreCase(
                newStatus
        )) {
            throw new IllegalArgumentException(
                    "Trạng thái dịch vụ không hợp lệ."
            );
        }

        List<SalonService> services =
                readManagedServices(context);

        for (int i = 0; i < services.size(); i++) {
            SalonService existingService =
                    services.get(i);

            if (!existingService.getId().equalsIgnoreCase(
                    serviceId.trim()
            )) {
                continue;
            }

            SalonService updatedService =
                    new SalonService(
                            existingService.getId(),
                            existingService.getName(),
                            existingService.getCategory(),
                            existingService.getDescription(),
                            existingService.getDurationMinutes(),
                            existingService.getPriceVnd(),
                            existingService.getImageResId(),
                            newStatus
                    );

            validateService(updatedService);

            services.set(
                    i,
                    updatedService
            );

            saveManagedServices(
                    context,
                    services
            );

            return true;
        }

        return false;
    }

    @NonNull
    private static List<SalonService> readManagedServices(
            @NonNull Context context
    ) {
        SharedPreferences preferences =
                context.getApplicationContext()
                        .getSharedPreferences(
                                PREF_NAME,
                                Context.MODE_PRIVATE
                        );

        String jsonData = preferences.getString(
                KEY_MANAGED_SERVICES,
                "[]"
        );

        if (jsonData == null) {
            throw new IllegalStateException(
                    "Dữ liệu dịch vụ quản trị không hợp lệ."
            );
        }

        List<SalonService> services =
                new ArrayList<>();

        try {
            JSONArray jsonArray =
                    new JSONArray(jsonData);

            Set<String> usedIds =
                    new HashSet<>();

            for (int i = 0; i < jsonArray.length(); i++) {
                JSONObject jsonObject =
                        jsonArray.getJSONObject(i);

                SalonService service =
                        new SalonService(
                                jsonObject.getString("id"),
                                jsonObject.getString("name"),
                                jsonObject.getString("category"),
                                jsonObject.getString("description"),
                                jsonObject.getInt("durationMinutes"),
                                jsonObject.getLong("priceVnd"),
                                jsonObject.getInt("imageResId"),
                                jsonObject.getString("status")
                        );

                validateService(service);

                String normalizedId =
                        service.getId()
                                .toUpperCase(
                                        java.util.Locale.ROOT
                                );

                if (!usedIds.add(normalizedId)) {
                    throw new IllegalStateException(
                            "Dữ liệu chứa mã dịch vụ bị trùng."
                    );
                }

                services.add(service);
            }

        } catch (JSONException exception) {
            throw new IllegalStateException(
                    "Không thể đọc dữ liệu dịch vụ quản trị.",
                    exception
            );
        }

        return services;
    }

    private static void saveManagedServices(
            @NonNull Context context,
            @NonNull List<SalonService> services
    ) {
        JSONArray jsonArray =
                new JSONArray();

        try {
            for (SalonService service : services) {
                validateService(service);

                JSONObject jsonObject =
                        new JSONObject();

                jsonObject.put(
                        "id",
                        service.getId()
                );

                jsonObject.put(
                        "name",
                        service.getName()
                );

                jsonObject.put(
                        "category",
                        service.getCategory()
                );

                jsonObject.put(
                        "description",
                        service.getDescription()
                );

                jsonObject.put(
                        "durationMinutes",
                        service.getDurationMinutes()
                );

                jsonObject.put(
                        "priceVnd",
                        service.getPriceVnd()
                );

                jsonObject.put(
                        "imageResId",
                        service.getImageResId()
                );

                jsonObject.put(
                        "status",
                        service.getStatus()
                );

                jsonArray.put(jsonObject);
            }

        } catch (JSONException exception) {
            throw new IllegalStateException(
                    "Không thể chuyển đổi dữ liệu dịch vụ.",
                    exception
            );
        }

        SharedPreferences preferences =
                context.getApplicationContext()
                        .getSharedPreferences(
                                PREF_NAME,
                                Context.MODE_PRIVATE
                        );

        boolean saved =
                preferences.edit()
                        .putString(
                                KEY_MANAGED_SERVICES,
                                jsonArray.toString()
                        )
                        .commit();

        if (!saved) {
            throw new IllegalStateException(
                    "Không thể lưu dữ liệu dịch vụ quản trị."
            );
        }
    }

    private static void validateService(
            @NonNull SalonService service
    ) {
        String serviceId = service.getId();

        if (serviceId == null
                || !serviceId.equals(serviceId.trim())
                || !SERVICE_ID_PATTERN.matcher(
                serviceId
        ).matches()) {
            throw new IllegalArgumentException(
                    "Mã dịch vụ phải có từ 3 đến 30 ký tự hợp lệ."
            );
        }

        if (service.getName() == null
                || service.getName().trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "Tên dịch vụ không được để trống."
            );
        }

        if (service.getCategory() == null
                || service.getCategory().trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "Danh mục dịch vụ không được để trống."
            );
        }

        if (service.getDescription() == null) {
            throw new IllegalArgumentException(
                    "Mô tả dịch vụ không hợp lệ."
            );
        }

        if (service.getDurationMinutes() <= 0) {
            throw new IllegalArgumentException(
                    "Thời lượng dịch vụ phải lớn hơn 0 phút."
            );
        }

        if (service.getPriceVnd() < 0) {
            throw new IllegalArgumentException(
                    "Giá dịch vụ không được âm."
            );
        }

        if (service.getImageResId() < 0) {
            throw new IllegalArgumentException(
                    "Ảnh dịch vụ không hợp lệ."
            );
        }

        if (!service.hasKnownStatus()) {
            throw new IllegalArgumentException(
                    "Trạng thái dịch vụ không hợp lệ."
            );
        }
    }
}
