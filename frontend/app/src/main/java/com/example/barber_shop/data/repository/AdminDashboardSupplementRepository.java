
package com.example.barber_shop.data.repository;

import android.content.Context;

import androidx.annotation.NonNull;

import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.api.BookingApi;
import com.example.barber_shop.data.remote.api.UserApi;
import com.example.barber_shop.data.remote.client.RetrofitClient;
import com.example.barber_shop.data.remote.dto.response.AdminCustomerPageResponse;
import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.BookingResponse;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import retrofit2.Retrofit;

public final class AdminDashboardSupplementRepository {

    public interface ResultCallback<T> {

        void onSuccess(@NonNull T data);

        void onError(@NonNull String message);
    }

    private interface RequestFactory<T> {

        Call<ApiResponse<T>> create(Retrofit retrofit);
    }

    private static final int RECENT_BOOKING_LIMIT = 5;

    private AdminDashboardSupplementRepository() {
    }

    public static void getCustomerCount(
            @NonNull Context context,
            @NonNull ResultCallback<Integer> callback
    ) {
        execute(
                context,
                retrofit -> retrofit
                        .create(UserApi.class)
                        .getAdminCustomers(null, null, 1, 1),
                new ResultCallback<AdminCustomerPageResponse>() {

                    @Override
                    public void onSuccess(
                            @NonNull AdminCustomerPageResponse data
                    ) {
                        if (!data.isValid()) {
                            callback.onError(
                                    "Dữ liệu thống kê khách hàng không hợp lệ."
                            );
                            return;
                        }

                        callback.onSuccess(data.getTotal());
                    }

                    @Override
                    public void onError(@NonNull String message) {
                        callback.onError(message);
                    }
                }
        );
    }

    public static void getRecentBookings(
            @NonNull Context context,
            @NonNull ResultCallback<List<BookingResponse>> callback
    ) {
        execute(
                context,
                retrofit -> retrofit
                        .create(BookingApi.class)
                        .getAdminBookings(),
                new ResultCallback<List<BookingResponse>>() {

                    @Override
                    public void onSuccess(
                            @NonNull List<BookingResponse> data
                    ) {
                        List<BookingResponse> bookings =
                                new ArrayList<>();

                        for (BookingResponse booking : data) {
                            if (booking == null
                                    || isBlank(booking.getId())
                                    || isBlank(booking.getCreatedAt())) {
                                callback.onError(
                                        "Dữ liệu lịch hẹn từ Backend không hợp lệ."
                                );
                                return;
                            }

                            bookings.add(booking);
                        }

                        bookings.sort((first, second) -> {
                            int result = second.getCreatedAt()
                                    .compareTo(first.getCreatedAt());

                            if (result != 0) {
                                return result;
                            }

                            return first.getId()
                                    .compareTo(second.getId());
                        });

                        int limit = Math.min(
                                RECENT_BOOKING_LIMIT,
                                bookings.size()
                        );

                        callback.onSuccess(
                                new ArrayList<>(
                                        bookings.subList(0, limit)
                                )
                        );
                    }

                    @Override
                    public void onError(@NonNull String message) {
                        callback.onError(message);
                    }
                }
        );
    }

    private static <T> void execute(
            @NonNull Context context,
            @NonNull RequestFactory<T> requestFactory,
            @NonNull ResultCallback<T> callback
    ) {
        Context appContext = context.getApplicationContext();

        SessionManager sessionManager =
                new SessionManager(appContext);

        SessionManager.SessionSnapshot snapshot =
                sessionManager.getSessionSnapshot();

        if (snapshot == null
                || !snapshot.isAuthenticated()
                || !SessionManager.ROLE_ADMIN.equals(
                snapshot.getUserRole()
        )) {
            callback.onError(
                    "Phiên đăng nhập Admin không hợp lệ."
            );
            return;
        }

        try {
            Retrofit retrofit =
                    RetrofitClient.getAuthenticatedInstance(
                            appContext
                    );

            Call<ApiResponse<T>> call =
                    requestFactory.create(retrofit);

            call.enqueue(new Callback<ApiResponse<T>>() {

                @Override
                public void onResponse(
                        @NonNull Call<ApiResponse<T>> call,
                        @NonNull Response<ApiResponse<T>> response
                ) {
                    if (!sessionManager.isCurrentSession(snapshot)) {
                        ResponseBody errorBody =
                                response.errorBody();

                        if (errorBody != null) {
                            errorBody.close();
                        }

                        callback.onError(
                                "Phiên đăng nhập đã thay đổi."
                        );
                        return;
                    }

                    if (!response.isSuccessful()) {
                        callback.onError(getHttpError(response));
                        return;
                    }

                    ApiResponse<T> body = response.body();

                    if (body == null) {
                        callback.onError(
                                "Backend không trả về dữ liệu."
                        );
                        return;
                    }

                    if (!body.isSuccess()) {
                        callback.onError(
                                isBlank(body.getMessage())
                                        ? "Không thể tải dữ liệu."
                                        : body.getMessage()
                        );
                        return;
                    }

                    if (body.getData() == null) {
                        callback.onError(
                                "Dữ liệu Backend không hợp lệ."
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
                    if (!sessionManager.isCurrentSession(snapshot)) {
                        callback.onError(
                                "Phiên đăng nhập đã thay đổi."
                        );
                        return;
                    }

                    if (throwable instanceof
                            RetrofitClient.SessionRequestException) {
                        callback.onError(
                                isBlank(throwable.getMessage())
                                        ? "Không thể xác thực phiên đăng nhập."
                                        : throwable.getMessage()
                        );
                        return;
                    }

                    callback.onError(
                            "Không thể tải dữ liệu từ Backend. Vui lòng thử lại."
                    );
                }
            });

        } catch (RuntimeException exception) {
            callback.onError(
                    "Không thể khởi tạo yêu cầu."
            );
        }
    }

    private static String getHttpError(Response<?> response) {

        String message = null;

        ResponseBody errorBody = response.errorBody();

        if (errorBody != null) {
            try (ResponseBody body = errorBody) {
                JSONObject jsonObject =
                        new JSONObject(body.string());

                message = jsonObject.optString(
                        "message",
                        ""
                );

            } catch (Exception exception) {
                message = null;
            }
        }

        int code = response.code();

        if (code == 401) {
            return "Phiên đăng nhập đã hết hạn.";
        }

        if (code == 403) {
            return "Tài khoản không có quyền truy cập.";
        }

        if (code == 429) {
            return "Quá nhiều yêu cầu. Vui lòng thử lại sau.";
        }

        if (code >= 500) {
            return "Backend đang gặp sự cố.";
        }

        if (!isBlank(message)) {
            return message;
        }

        return "Không thể tải dữ liệu (HTTP " + code + ").";
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
