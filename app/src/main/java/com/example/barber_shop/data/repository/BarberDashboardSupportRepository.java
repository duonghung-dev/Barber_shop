package com.example.barber_shop.data.repository;

import android.content.Context;

import androidx.annotation.NonNull;

import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.api.BookingApi;
import com.example.barber_shop.data.remote.api.ScheduleApi;
import com.example.barber_shop.data.remote.client.RetrofitClient;
import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.BookingResponse;
import com.google.gson.JsonObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.function.Supplier;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public final class BarberDashboardSupportRepository {

    public interface ResultCallback<T> {

        void onSuccess(@NonNull T data);

        void onError(@NonNull String message);
    }

    private BarberDashboardSupportRepository() {
    }

    public static void getUpcomingBookings(
            @NonNull Context context,
            @NonNull ResultCallback<List<BookingResponse>> callback
    ) {
        SimpleDateFormat formatter =
                new SimpleDateFormat(
                        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
                        Locale.US
                );

        formatter.setTimeZone(
                TimeZone.getTimeZone("UTC")
        );

        String startFrom = formatter.format(new Date());

        execute(
                context,
                () -> RetrofitClient
                        .getAuthenticatedInstance(
                                context.getApplicationContext()
                        )
                        .create(BookingApi.class)
                        .getBarberBookings(
                                null,
                                startFrom,
                                null
                        ),
                callback
        );
    }

    public static void getWeeklySchedule(
            @NonNull Context context,
            @NonNull ResultCallback<JsonObject> callback
    ) {
        execute(
                context,
                () -> RetrofitClient
                        .getAuthenticatedInstance(
                                context.getApplicationContext()
                        )
                        .create(ScheduleApi.class)
                        .getMyWeeklySchedule(),
                callback
        );
    }

    public static void getTimeOff(
            @NonNull Context context,
            @NonNull ResultCallback<List<JsonObject>> callback
    ) {
        execute(
                context,
                () -> RetrofitClient
                        .getAuthenticatedInstance(
                                context.getApplicationContext()
                        )
                        .create(ScheduleApi.class)
                        .getMyTimeOff(),
                callback
        );
    }

    private static <T> void execute(
            @NonNull Context context,
            @NonNull Supplier<Call<ApiResponse<T>>> requestFactory,
            @NonNull ResultCallback<T> callback
    ) {
        SessionManager sessionManager =
                new SessionManager(
                        context.getApplicationContext()
                );

        SessionManager.SessionSnapshot snapshot =
                sessionManager.getSessionSnapshot();

        if (snapshot == null
                || !snapshot.isAuthenticated()
                || !SessionManager.ROLE_BARBER.equals(
                snapshot.getUserRole()
        )) {

            callback.onError(
                    "Phiên đăng nhập Barber không hợp lệ."
            );
            return;
        }

        try {
            Call<ApiResponse<T>> request =
                    requestFactory.get();

            request.enqueue(
                    new Callback<ApiResponse<T>>() {

                        @Override
                        public void onResponse(
                                @NonNull Call<ApiResponse<T>> call,
                                @NonNull Response<ApiResponse<T>> response
                        ) {
                            if (!sessionManager.isCurrentSession(
                                    snapshot
                            )) {
                                closeErrorBody(response);

                                callback.onError(
                                        "Phiên đăng nhập đã thay đổi."
                                );
                                return;
                            }

                            if (!response.isSuccessful()) {
                                closeErrorBody(response);

                                callback.onError(
                                        getHttpError(response.code())
                                );
                                return;
                            }

                            ApiResponse<T> body = response.body();

                            if (body == null
                                    || !body.isSuccess()
                                    || body.getData() == null) {

                                callback.onError(
                                        "Dữ liệu Backend trả về không hợp lệ."
                                );
                                return;
                            }

                            callback.onSuccess(body.getData());
                        }

                        @Override
                        public void onFailure(
                                @NonNull Call<ApiResponse<T>> call,
                                @NonNull Throwable throwable
                        ) {
                            if (!sessionManager.isCurrentSession(
                                    snapshot
                            )) {

                                callback.onError(
                                        "Phiên đăng nhập đã thay đổi."
                                );
                                return;
                            }

                            if (call.isCanceled()) {
                                callback.onError(
                                        "Yêu cầu đã bị hủy."
                                );
                                return;
                            }

                            if (throwable instanceof
                                    RetrofitClient.SessionRequestException) {

                                callback.onError(
                                        "Không thể xác thực phiên đăng nhập."
                                );
                                return;
                            }

                            callback.onError(
                                    "Không thể tải dữ liệu từ Backend. Vui lòng thử lại."
                            );
                        }
                    }
            );

        } catch (RuntimeException exception) {
            callback.onError(
                    "Không thể khởi tạo yêu cầu kết nối Backend."
            );
        }
    }

    private static void closeErrorBody(
            @NonNull Response<?> response
    ) {
        ResponseBody body = response.errorBody();

        if (body != null) {
            body.close();
        }
    }

    @NonNull
    private static String getHttpError(int statusCode) {

        switch (statusCode) {

            case 400:
            case 422:
                return "Thông tin yêu cầu không hợp lệ.";

            case 401:
                return "Phiên đăng nhập đã hết hạn.";

            case 403:
                return "Tài khoản không có quyền truy cập.";

            case 404:
                return "Không tìm thấy dữ liệu yêu cầu.";

            case 429:
                return "Bạn đang gửi quá nhiều yêu cầu.";

            default:
                if (statusCode >= 500) {
                    return "Máy chủ đang gặp sự cố.";
                }

                return "Không thể tải dữ liệu (HTTP "
                        + statusCode
                        + ").";
        }
    }
}