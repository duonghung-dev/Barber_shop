package com.example.barber_shop.data.repository;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.barber_shop.data.remote.api.SalonSettingsApi;
import com.example.barber_shop.data.remote.client.RetrofitClient;
import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.SalonSettingsResponse;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.util.regex.Pattern;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public final class SalonSettingsRemoteRepository {

    private static final Pattern UUID_PATTERN =
            Pattern.compile(
                    "^[0-9a-fA-F]{8}-"
                            + "[0-9a-fA-F]{4}-"
                            + "[0-9a-fA-F]{4}-"
                            + "[0-9a-fA-F]{4}-"
                            + "[0-9a-fA-F]{12}$"
            );

    private SalonSettingsRemoteRepository() {
    }

    public interface SalonSettingsCallback {

        void onSuccess(
                @NonNull SalonSettingsResponse settings
        );

        void onError(
                @NonNull String message
        );
    }

    @NonNull
    private static SalonSettingsApi getSalonSettingsApi() {

        return RetrofitClient
                .getInstance()
                .create(SalonSettingsApi.class);
    }

    @Nullable
    public static Call<ApiResponse<SalonSettingsResponse>>
    getSalonSettings(
            @NonNull SalonSettingsCallback callback
    ) {

        try {

            Call<ApiResponse<SalonSettingsResponse>> call =
                    getSalonSettingsApi().getSalonSettings();

            call.enqueue(
                    new Callback<ApiResponse<SalonSettingsResponse>>() {

                        @Override
                        public void onResponse(
                                @NonNull Call<ApiResponse<SalonSettingsResponse>> call,
                                @NonNull Response<ApiResponse<SalonSettingsResponse>> response
                        ) {

                            if (call.isCanceled()) {

                                return;
                            }

                            if (!response.isSuccessful()) {

                                callback.onError(
                                        getHttpErrorMessage(
                                                response.code()
                                        )
                                );

                                return;
                            }

                            ApiResponse<SalonSettingsResponse>
                                    responseBody = response.body();

                            if (responseBody == null) {

                                callback.onError(
                                        "Backend không trả về nội dung phản hồi."
                                );

                                return;
                            }

                            if (!responseBody.isSuccess()) {

                                callback.onError(
                                        getResponseErrorMessage(
                                                responseBody.getMessage()
                                        )
                                );

                                return;
                            }

                            SalonSettingsResponse settings =
                                    responseBody.getData();

                            if (settings == null) {

                                callback.onError(
                                        "Backend không trả về dữ liệu Salon."
                                );

                                return;
                            }

                            if (!isValidSalonSettings(settings)) {

                                callback.onError(
                                        "Thông tin Salon từ Backend không hợp lệ."
                                );

                                return;
                            }

                            callback.onSuccess(settings);
                        }

                        @Override
                        public void onFailure(
                                @NonNull Call<ApiResponse<SalonSettingsResponse>> call,
                                @NonNull Throwable throwable
                        ) {

                            if (call.isCanceled()) {

                                return;
                            }

                            callback.onError(
                                    getNetworkErrorMessage(
                                            throwable
                                    )
                            );
                        }
                    }
            );

            return call;

        } catch (RuntimeException exception) {

            callback.onError(
                    "Không thể khởi tạo yêu cầu lấy thông tin Salon."
            );

            return null;
        }
    }

    private static boolean isValidSalonSettings(
            @Nullable SalonSettingsResponse settings
    ) {

        if (settings == null
                || !settings.isValid()) {

            return false;
        }

        if (!isValidUuid(settings.getId())) {

            return false;
        }

        String salonName =
                settings.getSalonName();

        return salonName != null
                && !salonName.trim().isEmpty();
    }

    private static boolean isValidUuid(
            @Nullable String value
    ) {

        return value != null
                && UUID_PATTERN.matcher(
                value.trim()
        ).matches();
    }

    @NonNull
    private static String getResponseErrorMessage(
            @Nullable String message
    ) {

        if (message == null
                || message.trim().isEmpty()) {

            return "Không thể lấy thông tin Salon.";
        }

        if ("Salon settings not found".equalsIgnoreCase(
                message.trim()
        )) {

            return "Chưa tìm thấy thông tin thiết lập Salon.";
        }

        return message.trim();
    }

    @NonNull
    private static String getHttpErrorMessage(
            int statusCode
    ) {

        if (statusCode == 400
                || statusCode == 422) {

            return "Yêu cầu lấy thông tin Salon không hợp lệ.";
        }

        if (statusCode == 401
                || statusCode == 403) {

            return "Không có quyền truy cập thông tin Salon.";
        }

        if (statusCode == 404) {

            return "Chưa tìm thấy thông tin thiết lập Salon.";
        }

        if (statusCode == 429) {

            return "Bạn đã gửi quá nhiều yêu cầu. Vui lòng thử lại sau.";
        }

        if (statusCode >= 500) {

            return "Máy chủ đang gặp sự cố. Vui lòng thử lại sau.";
        }

        return "Không thể lấy thông tin Salon. Mã lỗi HTTP: "
                + statusCode;
    }

    @NonNull
    private static String getNetworkErrorMessage(
            @NonNull Throwable throwable
    ) {

        if (throwable instanceof SocketTimeoutException) {

            return "Kết nối Backend quá thời gian chờ. Vui lòng thử lại.";
        }

        if (throwable instanceof IOException) {

            return "Không thể kết nối Backend. Vui lòng kiểm tra mạng và máy chủ.";
        }

        return "Đã xảy ra lỗi khi xử lý dữ liệu Salon từ Backend.";
    }
}