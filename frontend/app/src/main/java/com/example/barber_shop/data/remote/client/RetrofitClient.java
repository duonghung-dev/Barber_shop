package com.example.barber_shop.data.remote.client;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.barber_shop.core.constants.ApiConstants;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.core.session.SessionManager.SessionSnapshot;
import com.example.barber_shop.data.remote.api.AuthApi;
import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.LoginResponse;

import java.io.IOException;
import java.util.Collections;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public final class RetrofitClient {

    private static final Object REFRESH_LOCK = new Object();

    private static Retrofit retrofit;
    private static Retrofit authenticatedRetrofit;
    private static Retrofit refreshRetrofit;

    public enum SessionErrorReason {
        SESSION_CHANGED,
        REFRESH_NETWORK_ERROR,
        REFRESH_RATE_LIMITED,
        REFRESH_SERVER_ERROR,
        REFRESH_INVALID_RESPONSE,
        REFRESH_STORAGE_ERROR,
        REFRESH_HTTP_ERROR
    }

    public static final class SessionRequestException
            extends IOException {

        private final SessionErrorReason reason;
        private final int httpStatusCode;

        private SessionRequestException(
                @NonNull SessionErrorReason reason,
                @NonNull String message,
                int httpStatusCode
        ) {
            super(message);
            this.reason = reason;
            this.httpStatusCode = httpStatusCode;
        }

        private SessionRequestException(
                @NonNull SessionErrorReason reason,
                @NonNull String message,
                int httpStatusCode,
                @Nullable Throwable cause
        ) {
            super(message, cause);
            this.reason = reason;
            this.httpStatusCode = httpStatusCode;
        }

        @NonNull
        public SessionErrorReason getReason() {
            return reason;
        }

        public int getHttpStatusCode() {
            return httpStatusCode;
        }
    }

    private RetrofitClient() {
    }

    public static synchronized Retrofit getInstance() {
        if (retrofit == null) {
            OkHttpClient okHttpClient =
                    createHttpClientBuilder().build();

            retrofit = createRetrofit(okHttpClient);
        }

        return retrofit;
    }

    private static synchronized Retrofit getRefreshInstance() {
        if (refreshRetrofit == null) {
            OkHttpClient okHttpClient =
                    createHttpClientBuilder()
                            .retryOnConnectionFailure(false)
                            .followRedirects(false)
                            .followSslRedirects(false)
                            .build();

            refreshRetrofit = createRetrofit(okHttpClient);
        }

        return refreshRetrofit;
    }

    public static synchronized Retrofit getAuthenticatedInstance(
            @NonNull Context context
    ) {
        if (authenticatedRetrofit == null) {
            Context appContext = context.getApplicationContext();

            SessionManager sessionManager =
                    new SessionManager(appContext);

            OkHttpClient okHttpClient = createHttpClientBuilder()
                    .addInterceptor(chain -> {

                        Request originalRequest = chain.request();

                        SessionIdentity identity =
                                originalRequest.tag(
                                        SessionIdentity.class
                                );

                        SessionSnapshot currentSnapshot =
                                sessionManager.getSessionSnapshot();

                        if (identity == null
                                || !identity.matches(currentSnapshot)) {
                            throw sessionChangedException();
                        }

                        Request.Builder requestBuilder =
                                originalRequest.newBuilder();

                        if (currentSnapshot != null
                                && !isBlank(
                                currentSnapshot.getAccessToken()
                        )) {
                            requestBuilder.header(
                                    "Authorization",
                                    currentSnapshot.getAuthorizationHeader()
                            );
                        } else {
                            requestBuilder.removeHeader(
                                    "Authorization"
                            );
                        }

                        Response response = chain.proceed(
                                requestBuilder.build()
                        );

                        SessionSnapshot latestSnapshot =
                                sessionManager.getSessionSnapshot();

                        if (!identity.matches(latestSnapshot)) {
                            response.close();

                            throw sessionChangedException();
                        }

                        return response;
                    })
                    .addNetworkInterceptor(chain -> {

                        Request request = chain.request();

                        SessionIdentity identity =
                                request.tag(SessionIdentity.class);

                        if (identity == null
                                || !identity.matches(
                                sessionManager.getSessionSnapshot()
                        )) {
                            throw sessionChangedException();
                        }

                        return chain.proceed(request);
                    })
                    .authenticator(
                            (route, response) ->
                                    authenticateRequest(
                                            response,
                                            sessionManager
                                    )
                    )
                    .build();

            authenticatedRetrofit = new Retrofit.Builder()
                    .baseUrl(ApiConstants.BASE_URL)
                    .callFactory(request -> {

                        SessionSnapshot snapshot =
                                sessionManager.getSessionSnapshot();

                        Request taggedRequest = request.newBuilder()
                                .tag(
                                        SessionIdentity.class,
                                        new SessionIdentity(snapshot)
                                )
                                .build();

                        return okHttpClient.newCall(taggedRequest);
                    })
                    .addConverterFactory(
                            GsonConverterFactory.create()
                    )
                    .build();
        }

        return authenticatedRetrofit;
    }

    @Nullable
    private static Request authenticateRequest(
            @NonNull Response response,
            @NonNull SessionManager sessionManager
    ) throws IOException {

        if (countUnauthorizedResponses(response) > 1) {
            return null;
        }

        Request failedRequest = response.request();

        String failedAuthorization =
                failedRequest.header("Authorization");

        SessionIdentity identity =
                failedRequest.tag(SessionIdentity.class);

        if (identity == null
                || isBlank(failedAuthorization)) {
            return null;
        }

        synchronized (REFRESH_LOCK) {

            SessionSnapshot currentSnapshot =
                    sessionManager.getSessionSnapshot();

            if (!identity.matches(currentSnapshot)) {
                throw sessionChangedException();
            }

            if (currentSnapshot == null
                    || !currentSnapshot.isAuthenticated()) {
                return null;
            }

            String currentAuthorization =
                    currentSnapshot.getAuthorizationHeader();

            if (isBlank(currentAuthorization)) {
                return null;
            }

            if (!failedAuthorization.equals(
                    currentAuthorization
            )) {
                return failedRequest.newBuilder()
                        .header(
                                "Authorization",
                                currentAuthorization
                        )
                        .build();
            }

            String refreshToken =
                    currentSnapshot.getRefreshToken();

            if (isBlank(refreshToken)) {
                return null;
            }

            retrofit2.Response<ApiResponse<LoginResponse>>
                    refreshResponse;

            try {
                refreshResponse = getRefreshInstance()
                        .create(AuthApi.class)
                        .refreshToken(
                                Collections.singletonMap(
                                        "refreshToken",
                                        refreshToken
                                )
                        )
                        .execute();

            } catch (IOException exception) {

                if (!sessionManager.isCurrentSession(
                        currentSnapshot
                )) {
                    throw sessionChangedException();
                }

                throw new SessionRequestException(
                        SessionErrorReason.REFRESH_NETWORK_ERROR,
                        "Không thể kết nối Backend để làm mới phiên đăng nhập.",
                        0,
                        exception
                );

            } catch (RuntimeException exception) {

                if (!sessionManager.isCurrentSession(
                        currentSnapshot
                )) {
                    throw sessionChangedException();
                }

                throw new SessionRequestException(
                        SessionErrorReason.REFRESH_INVALID_RESPONSE,
                        "Không thể xử lý phản hồi làm mới phiên đăng nhập.",
                        0,
                        exception
                );
            }

            if (!refreshResponse.isSuccessful()) {

                closeErrorBody(refreshResponse);

                if (!sessionManager.isCurrentSession(
                        currentSnapshot
                )) {
                    throw sessionChangedException();
                }

                int statusCode = refreshResponse.code();

                if (statusCode == 400
                        || statusCode == 401
                        || statusCode == 422) {
                    return null;
                }

                if (statusCode == 429) {
                    throw new SessionRequestException(
                            SessionErrorReason.REFRESH_RATE_LIMITED,
                            "Bạn đã gửi quá nhiều yêu cầu làm mới phiên. Vui lòng thử lại sau.",
                            statusCode
                    );
                }

                if (statusCode >= 500) {
                    throw new SessionRequestException(
                            SessionErrorReason.REFRESH_SERVER_ERROR,
                            "Máy chủ đang gặp sự cố khi làm mới phiên đăng nhập.",
                            statusCode
                    );
                }

                throw new SessionRequestException(
                        SessionErrorReason.REFRESH_HTTP_ERROR,
                        "Không thể làm mới phiên đăng nhập. Mã lỗi HTTP: "
                                + statusCode,
                        statusCode
                );
            }

            ApiResponse<LoginResponse> responseBody =
                    refreshResponse.body();

            LoginResponse tokenData = responseBody == null
                    ? null
                    : responseBody.getData();

            boolean validResponse = responseBody != null
                    && responseBody.isSuccess()
                    && isValidTokenResponse(
                    tokenData,
                    currentSnapshot.getUserId(),
                    currentSnapshot.getUserRole()
            );

            if (!sessionManager.isCurrentSession(
                    currentSnapshot
            )) {
                if (validResponse) {
                    revokeUnusedRefreshToken(
                            tokenData.getRefreshToken()
                    );
                }

                throw sessionChangedException();
            }

            if (!validResponse) {

                if (responseBody != null
                        && responseBody.isSuccess()
                        && hasValidTokenFields(tokenData)
                        && currentSnapshot.getUserId().equals(
                        tokenData.getUser().getId()
                )
                        && !currentSnapshot.getUserRole().equals(
                        tokenData.getUser().getRole()
                )) {

                    revokeUnusedRefreshToken(
                            tokenData.getRefreshToken()
                    );

                    return null;
                }

                throw new SessionRequestException(
                        SessionErrorReason.REFRESH_INVALID_RESPONSE,
                        "Backend trả về thông tin làm mới phiên đăng nhập không hợp lệ.",
                        refreshResponse.code()
                );
            }

            boolean updated =
                    sessionManager.updateTokensIfCurrent(
                            currentSnapshot,
                            tokenData.getAccessToken(),
                            tokenData.getRefreshToken(),
                            tokenData.getTokenType(),
                            tokenData.getRefreshTokenExpiresInSeconds()
                    );

            if (!updated) {

                if (!sessionManager.isCurrentSession(
                        currentSnapshot
                )) {
                    revokeUnusedRefreshToken(
                            tokenData.getRefreshToken()
                    );

                    throw sessionChangedException();
                }

                throw new SessionRequestException(
                        SessionErrorReason.REFRESH_STORAGE_ERROR,
                        "Không thể lưu Token mới. Vui lòng thử lại.",
                        0
                );
            }

            SessionSnapshot updatedSnapshot =
                    sessionManager.getSessionSnapshot();

            if (!identity.matches(updatedSnapshot)) {
                revokeUnusedRefreshToken(
                        tokenData.getRefreshToken()
                );

                throw sessionChangedException();
            }

            if (updatedSnapshot == null
                    || !updatedSnapshot.isAuthenticated()) {

                throw new SessionRequestException(
                        SessionErrorReason.REFRESH_STORAGE_ERROR,
                        "Phiên đăng nhập sau khi làm mới không hợp lệ.",
                        0
                );
            }

            String newAuthorization =
                    updatedSnapshot.getAuthorizationHeader();

            if (isBlank(newAuthorization)) {
                throw new SessionRequestException(
                        SessionErrorReason.REFRESH_STORAGE_ERROR,
                        "Không tìm thấy Access Token mới.",
                        0
                );
            }

            return failedRequest.newBuilder()
                    .header(
                            "Authorization",
                            newAuthorization
                    )
                    .build();
        }
    }

    private static boolean hasValidTokenFields(
            @Nullable LoginResponse response
    ) {
        return response != null
                && response.getUser() != null
                && !isBlank(response.getUser().getId())
                && !isBlank(response.getUser().getRole())
                && !isBlank(response.getAccessToken())
                && !isBlank(response.getRefreshToken())
                && "Bearer".equalsIgnoreCase(
                response.getTokenType()
        )
                && response.getRefreshTokenExpiresInSeconds() > 0;
    }

    private static boolean isValidTokenResponse(
            @Nullable LoginResponse response,
            @NonNull String expectedUserId,
            @NonNull String expectedRole
    ) {
        if (!hasValidTokenFields(response)) {
            return false;
        }

        return expectedUserId.equals(
                response.getUser().getId()
        ) && expectedRole.equals(
                response.getUser().getRole()
        );
    }

    private static void revokeUnusedRefreshToken(
            @Nullable String refreshToken
    ) {
        if (isBlank(refreshToken)) {
            return;
        }

        try {
            getRefreshInstance()
                    .create(AuthApi.class)
                    .logout(
                            Collections.singletonMap(
                                    "refreshToken",
                                    refreshToken
                            )
                    )
                    .enqueue(new Callback<ApiResponse<Void>>() {

                        @Override
                        public void onResponse(
                                @NonNull Call<ApiResponse<Void>> call,
                                @NonNull retrofit2.Response<
                                        ApiResponse<Void>> response
                        ) {
                            closeErrorBody(response);
                        }

                        @Override
                        public void onFailure(
                                @NonNull Call<ApiResponse<Void>> call,
                                @NonNull Throwable throwable
                        ) {
                        }
                    });

        } catch (RuntimeException exception) {
        }
    }

    private static void closeErrorBody(
            @NonNull retrofit2.Response<?> response
    ) {
        if (response.errorBody() != null) {
            response.errorBody().close();
        }
    }

    @NonNull
    private static SessionRequestException
    sessionChangedException() {
        return new SessionRequestException(
                SessionErrorReason.SESSION_CHANGED,
                "Phiên đăng nhập đã thay đổi. Kết quả yêu cầu cũ không còn hợp lệ.",
                0
        );
    }

    private static int countUnauthorizedResponses(
            @NonNull Response response
    ) {
        int count = 0;

        Response current = response;

        while (current != null) {
            if (current.code() == 401) {
                count++;
            }

            current = current.priorResponse();
        }

        return count;
    }

    private static boolean isBlank(
            @Nullable String value
    ) {
        return value == null
                || value.trim().isEmpty();
    }

    @NonNull
    private static OkHttpClient.Builder
    createHttpClientBuilder() {
        return new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS);
    }

    @NonNull
    private static Retrofit createRetrofit(
            @NonNull OkHttpClient okHttpClient
    ) {
        return new Retrofit.Builder()
                .baseUrl(ApiConstants.BASE_URL)
                .client(okHttpClient)
                .addConverterFactory(
                        GsonConverterFactory.create()
                )
                .build();
    }

    private static final class SessionIdentity {

        private final String generation;
        private final String userId;
        private final String userRole;

        private SessionIdentity(
                @Nullable SessionSnapshot snapshot
        ) {
            this.generation = snapshot == null
                    ? null
                    : snapshot.getGeneration();

            this.userId = snapshot == null
                    ? null
                    : snapshot.getUserId();

            this.userRole = snapshot == null
                    ? null
                    : snapshot.getUserRole();
        }

        private boolean matches(
                @Nullable SessionSnapshot snapshot
        ) {
            if (snapshot == null) {
                return generation == null
                        && userId == null
                        && userRole == null;
            }

            return generation != null
                    && Objects.equals(
                    generation,
                    snapshot.getGeneration()
            )
                    && Objects.equals(
                    userId,
                    snapshot.getUserId()
            )
                    && Objects.equals(
                    userRole,
                    snapshot.getUserRole()
            );
        }
    }
}