
package com.example.barber_shop.data.repository;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.api.DashboardApi;
import com.example.barber_shop.data.remote.client.RetrofitClient;
import com.example.barber_shop.data.remote.dto.response.AdminDashboardResponse;
import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.google.gson.JsonParseException;

import org.json.JSONObject;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public final class AdminDashboardRepository {

    public interface DashboardCallback {

        void onSuccess(
                @NonNull AdminDashboardResponse dashboard
        );

        void onError(
                @NonNull String message
        );
    }

    private AdminDashboardRepository() {
    }

    public static void getAdminDashboard(
            @NonNull Context context,
            @Nullable String from,
            @Nullable String to,
            @Nullable String branchId,
            @NonNull DashboardCallback callback
    ) {
        Context appContext =
                context.getApplicationContext();

        SessionManager sessionManager =
                new SessionManager(appContext);

        SessionManager.SessionSnapshot sessionSnapshot =
                sessionManager.getSessionSnapshot();

        String sessionError =
                getSessionError(sessionSnapshot);

        if (sessionError != null) {
            callback.onError(sessionError);
            return;
        }

        try {
            DashboardApi dashboardApi =
                    RetrofitClient
                            .getAuthenticatedInstance(appContext)
                            .create(DashboardApi.class);

            Call<ApiResponse<AdminDashboardResponse>> request =
                    dashboardApi.getAdminDashboard(
                            normalizeOptional(from),
                            normalizeOptional(to),
                            normalizeOptional(branchId)
                    );

            request.enqueue(
                    new Callback<ApiResponse<AdminDashboardResponse>>() {

                        @Override
                        public void onResponse(
                                @NonNull Call<ApiResponse<AdminDashboardResponse>> call,
                                @NonNull Response<ApiResponse<AdminDashboardResponse>> response
                        ) {
                            if (!sessionManager.isCurrentSession(
                                    sessionSnapshot
                            )) {
                                closeErrorBody(response);

                                callback.onError(
                                        "Phiên đăng nhập đã thay đổi hoặc hết hạn. Vui lòng tải lại dữ liệu."
                                );
                                return;
                            }

                            if (!response.isSuccessful()) {
                                callback.onError(
                                        getHttpError(response)
                                );
                                return;
                            }

                            ApiResponse<AdminDashboardResponse> body =
                                    response.body();

                            if (body == null) {
                                callback.onError(
                                        "Backend không trả về dữ liệu Dashboard Admin."
                                );
                                return;
                            }

                            if (!body.isSuccess()) {
                                String message =
                                        normalizeOptional(
                                                body.getMessage()
                                        );

                                callback.onError(
                                        message == null
                                                ? "Không thể tải dữ liệu Dashboard Admin."
                                                : message
                                );
                                return;
                            }

                            AdminDashboardResponse dashboard =
                                    body.getData();

                            if (dashboard == null
                                    || !dashboard.isValid()) {
                                callback.onError(
                                        "Dữ liệu Dashboard Admin từ Backend không hợp lệ."
                                );
                                return;
                            }

                            callback.onSuccess(dashboard);
                        }

                        @Override
                        public void onFailure(
                                @NonNull Call<ApiResponse<AdminDashboardResponse>> call,
                                @NonNull Throwable throwable
                        ) {
                            if (!sessionManager.isCurrentSession(
                                    sessionSnapshot
                            )) {
                                callback.onError(
                                        "Phiên đăng nhập đã thay đổi hoặc hết hạn. Vui lòng tải lại dữ liệu."
                                );
                                return;
                            }

                            if (call.isCanceled()) {
                                callback.onError(
                                        "Yêu cầu tải Dashboard Admin đã bị hủy."
                                );
                                return;
                            }

                            if (throwable instanceof
                                    RetrofitClient.SessionRequestException) {

                                String message =
                                        normalizeOptional(
                                                throwable.getMessage()
                                        );

                                callback.onError(
                                        message == null
                                                ? "Không thể xác thực phiên đăng nhập."
                                                : message
                                );
                                return;
                            }

                            if (throwable instanceof JsonParseException) {
                                callback.onError(
                                        "Không thể xử lý dữ liệu Dashboard Admin từ Backend."
                                );
                                return;
                            }

                            callback.onError(
                                    "Không thể kết nối đến Backend. Vui lòng kiểm tra mạng và thử lại."
                            );
                        }
                    }
            );

        } catch (RuntimeException exception) {
            callback.onError(
                    "Không thể khởi tạo yêu cầu tải Dashboard Admin."
            );
        }
    }

    @Nullable
    private static String getSessionError(
            @Nullable SessionManager.SessionSnapshot snapshot
    ) {
        if (snapshot == null) {
            return "Vui lòng đăng nhập để xem Dashboard Admin.";
        }

        if (!SessionManager.ROLE_ADMIN.equals(
                snapshot.getUserRole()
        )) {
            return "Tài khoản không có quyền truy cập Dashboard Admin.";
        }

        if (!snapshot.isAuthenticated()) {
            return "Phiên đăng nhập không còn hợp lệ. Vui lòng đăng nhập lại.";
        }

        return null;
    }

    @NonNull
    private static String getHttpError(
            @NonNull Response<?> response
    ) {
        int statusCode = response.code();

        String backendMessage =
                getBackendErrorMessage(response);

        if (statusCode == 401) {
            return "Phiên đăng nhập đã hết hạn hoặc không còn hợp lệ. Vui lòng đăng nhập lại.";
        }

        if (statusCode == 403) {
            return "Tài khoản không có quyền truy cập Dashboard Admin hoặc đã bị vô hiệu hóa.";
        }

        if (statusCode == 404) {
            return backendMessage == null
                    ? "Không tìm thấy dữ liệu Dashboard hoặc chi nhánh."
                    : backendMessage;
        }

        if (statusCode == 429) {
            return "Bạn đang gửi quá nhiều yêu cầu. Vui lòng thử lại sau.";
        }

        if (statusCode >= 500) {
            return "Máy chủ đang gặp sự cố. Vui lòng thử lại sau.";
        }

        if (backendMessage != null) {
            return backendMessage;
        }

        if (statusCode == 400 || statusCode == 422) {
            return "Thông tin yêu cầu Dashboard Admin không hợp lệ.";
        }

        return "Không thể tải Dashboard Admin (HTTP "
                + statusCode
                + ").";
    }

    @Nullable
    private static String getBackendErrorMessage(
            @NonNull Response<?> response
    ) {
        ResponseBody errorBody =
                response.errorBody();

        if (errorBody == null) {
            return null;
        }

        try (ResponseBody body = errorBody) {
            JSONObject jsonObject =
                    new JSONObject(body.string());

            return normalizeOptional(
                    jsonObject.optString("message", "")
            );

        } catch (Exception exception) {
            return null;
        }
    }

    private static void closeErrorBody(
            @NonNull Response<?> response
    ) {
        ResponseBody errorBody =
                response.errorBody();

        if (errorBody != null) {
            errorBody.close();
        }
    }

    @Nullable
    private static String normalizeOptional(
            @Nullable String value
    ) {
        if (value == null) {
            return null;
        }

        String normalizedValue =
                value.trim();

        return normalizedValue.isEmpty()
                ? null
                : normalizedValue;
    }
}
