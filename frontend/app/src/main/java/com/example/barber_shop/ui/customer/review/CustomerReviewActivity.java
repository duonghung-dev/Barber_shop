
package com.example.barber_shop.ui.customer.review;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.RatingBar;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.barber_shop.R;
import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.remote.client.RetrofitClient;
import com.example.barber_shop.data.remote.dto.response.ApiResponse;
import com.example.barber_shop.data.remote.dto.response.BarberResponse;
import com.example.barber_shop.data.remote.dto.response.ServiceResponse;
import com.example.barber_shop.data.repository.BarberRepository;
import com.example.barber_shop.data.repository.ServiceRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.gson.annotations.SerializedName;

import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.regex.Pattern;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.Path;

public class CustomerReviewActivity extends AppCompatActivity {

    public static final String EXTRA_BOOKING_CODE = "extra_booking_code";

    private static final Pattern UUID_PATTERN = Pattern.compile(
            "^[0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}$"
    );

    private static final Locale VIETNAMESE = new Locale("vi", "VN");

    private static final TimeZone VIETNAM_TIMEZONE =
            TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    private static final int MAX_COMMENT_LENGTH = 500;

    private MaterialToolbar toolbarCustomerReview;
    private TextView txtCustomerReviewBookingCode;
    private TextView txtCustomerReviewServiceName;
    private TextView txtCustomerReviewBarberName;
    private TextView txtCustomerReviewBookingDateTime;
    private RatingBar ratingCustomerBarber;
    private TextView txtCustomerBarberRatingValue;
    private RatingBar ratingCustomerService;
    private TextView txtCustomerServiceRatingValue;
    private TextInputLayout layoutCustomerReviewComment;
    private TextInputEditText edtCustomerReviewComment;
    private MaterialButton btnCustomerSubmitReview;
    private ProgressBar progressCustomerSubmitReview;

    private SessionManager sessionManager;
    private String currentBookingCode;
    private BookingResponse currentBooking;
    private ReviewResponse existingReview;

    private boolean isReady;
    private boolean isLoading;
    private boolean isSubmitting;
    private boolean submissionUncertain;
    private boolean hasLoadError;
    private boolean isSyncingRating;
    private boolean isRedirectingToLogin;

    private int requestVersion;

    private Call<ApiResponse<BookingResponse>> bookingCall;
    private Call<ApiResponse<List<ReviewResponse>>> reviewsCall;
    private Call<ApiResponse<ReviewResponse>> createCall;

    private interface CustomerReviewApi {

        @GET("bookings/me/{id}")
        Call<ApiResponse<BookingResponse>> getMyBooking(
                @Path("id") String bookingId
        );

        @GET("reviews/me")
        Call<ApiResponse<List<ReviewResponse>>> getMyReviews();

        @POST("reviews")
        Call<ApiResponse<ReviewResponse>> createReview(
                @Body CreateReviewRequest request
        );
    }

    private static final class BookingResponse {

        @SerializedName("id")
        private String id;

        @SerializedName("customerId")
        private String customerId;

        @SerializedName("barberId")
        private String barberId;

        @SerializedName("serviceId")
        private String serviceId;

        @SerializedName("status")
        private String status;

        @SerializedName("startAt")
        private String startAt;
    }

    private static final class ReviewResponse {

        @SerializedName("id")
        private String id;

        @SerializedName("bookingId")
        private String bookingId;

        @SerializedName("customerId")
        private String customerId;

        @SerializedName("rating")
        private int rating;

        @SerializedName("comment")
        private String comment;
    }

    private static final class CreateReviewRequest {

        private final String bookingId;
        private final int rating;
        private final String comment;

        private CreateReviewRequest(
                String bookingId,
                int rating,
                String comment
        ) {
            this.bookingId = bookingId;
            this.rating = rating;
            this.comment = comment;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);

        if (!ensureCustomerSession()) {
            return;
        }

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_customer_review);

        setupWindowInsets();
        initViews();
        setupListeners();

        currentBookingCode = normalizeValue(
                getIntent().getStringExtra(EXTRA_BOOKING_CODE)
        );

        if (!isValidUuid(currentBookingCode)) {
            showToast("Mã lịch hẹn không đúng định dạng UUID.");
            finish();
            return;
        }

        loadReviewData();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (!isFinishing() && !isRedirectingToLogin) {
            ensureCustomerSession();
        }
    }

    @Override
    protected void onDestroy() {
        requestVersion++;

        if (bookingCall != null) {
            bookingCall.cancel();
        }

        if (reviewsCall != null) {
            reviewsCall.cancel();
        }

        if (createCall != null) {
            createCall.cancel();
        }

        super.onDestroy();
    }

    private void setupWindowInsets() {
        View root = findViewById(R.id.customerReviewRoot);

        int left = root.getPaddingLeft();
        int top = root.getPaddingTop();
        int right = root.getPaddingRight();
        int bottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (view, insets) -> {
                    Insets bars = insets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
                    );

                    view.setPadding(
                            left + bars.left,
                            top + bars.top,
                            right + bars.right,
                            bottom + bars.bottom
                    );

                    return insets;
                }
        );

        ViewCompat.requestApplyInsets(root);
    }

    private void initViews() {
        toolbarCustomerReview = findViewById(
                R.id.toolbarCustomerReview
        );

        txtCustomerReviewBookingCode = findViewById(
                R.id.txtCustomerReviewBookingCode
        );

        txtCustomerReviewServiceName = findViewById(
                R.id.txtCustomerReviewServiceName
        );

        txtCustomerReviewBarberName = findViewById(
                R.id.txtCustomerReviewBarberName
        );

        txtCustomerReviewBookingDateTime = findViewById(
                R.id.txtCustomerReviewBookingDateTime
        );

        ratingCustomerBarber = findViewById(
                R.id.ratingCustomerBarber
        );

        txtCustomerBarberRatingValue = findViewById(
                R.id.txtCustomerBarberRatingValue
        );

        ratingCustomerService = findViewById(
                R.id.ratingCustomerService
        );

        txtCustomerServiceRatingValue = findViewById(
                R.id.txtCustomerServiceRatingValue
        );

        layoutCustomerReviewComment = findViewById(
                R.id.layoutCustomerReviewComment
        );

        edtCustomerReviewComment = findViewById(
                R.id.edtCustomerReviewComment
        );

        btnCustomerSubmitReview = findViewById(
                R.id.btnCustomerSubmitReview
        );

        progressCustomerSubmitReview = findViewById(
                R.id.progressCustomerSubmitReview
        );

        layoutCustomerReviewComment.setHelperText(
                "Backend lưu một điểm chung cho Barber và dịch vụ. Hai thanh sao sẽ đồng bộ cùng một mức."
        );

        setReviewInputEnabled(false);
        updateRatingLabels();
        updateSubmitButton();
    }

    private void setupListeners() {
        toolbarCustomerReview.setNavigationOnClickListener(
                v -> finish()
        );

        ratingCustomerBarber.setOnRatingBarChangeListener(
                (bar, rating, fromUser) ->
                        handleRatingChange(rating, true, fromUser)
        );

        ratingCustomerService.setOnRatingBarChangeListener(
                (bar, rating, fromUser) ->
                        handleRatingChange(rating, false, fromUser)
        );

        btnCustomerSubmitReview.setOnClickListener(v -> {
            if (submissionUncertain) {
                checkExistingReview();
            } else if (hasLoadError) {
                loadReviewData();
            } else {
                submitReview();
            }
        });
    }

    private void handleRatingChange(
            float rating,
            boolean fromBarber,
            boolean fromUser
    ) {
        if (isSyncingRating) {
            return;
        }

        if (fromUser) {
            isSyncingRating = true;

            if (fromBarber) {
                ratingCustomerService.setRating(rating);
            } else {
                ratingCustomerBarber.setRating(rating);
            }

            isSyncingRating = false;
        }

        updateRatingLabels();
        updateSubmitButton();
    }

    private void loadReviewData() {
        if (!ensureCustomerSession() || isSubmitting) {
            return;
        }

        String customerId = sessionManager.getUserId();

        if (!isValidUuid(customerId)) {
            showLoadError(
                    "Không tìm thấy tài khoản Customer hợp lệ."
            );
            return;
        }

        final int version = ++requestVersion;

        if (bookingCall != null) {
            bookingCall.cancel();
        }

        if (reviewsCall != null) {
            reviewsCall.cancel();
        }

        isLoading = true;
        isReady = false;
        hasLoadError = false;
        currentBooking = null;
        existingReview = null;

        progressCustomerSubmitReview.setVisibility(View.VISIBLE);

        txtCustomerReviewBookingCode.setText(
                "Mã lịch hẹn: " + currentBookingCode
        );

        txtCustomerReviewServiceName.setText(
                "Đang tải dịch vụ..."
        );

        txtCustomerReviewBarberName.setText(
                "Barber: Đang tải..."
        );

        txtCustomerReviewBookingDateTime.setText(
                "Ngày hẹn: Đang tải..."
        );

        setReviewInputEnabled(false);
        updateSubmitButton();

        try {
            CustomerReviewApi api = RetrofitClient
                    .getAuthenticatedInstance(this)
                    .create(CustomerReviewApi.class);

            bookingCall = api.getMyBooking(currentBookingCode);

            bookingCall.enqueue(
                    new Callback<ApiResponse<BookingResponse>>() {

                        @Override
                        public void onResponse(
                                @NonNull Call<ApiResponse<BookingResponse>> call,
                                @NonNull Response<ApiResponse<BookingResponse>> response
                        ) {
                            if (!isCurrentRequest(version, customerId)) {
                                return;
                            }

                            ApiResponse<BookingResponse> body =
                                    response.body();

                            if (!response.isSuccessful()) {
                                showLoadError(
                                        getHttpError(response.code())
                                );
                                return;
                            }

                            if (body == null
                                    || !body.isSuccess()
                                    || !isValidBooking(
                                    body.getData(),
                                    customerId
                            )) {
                                showLoadError(
                                        "Backend trả về Booking không hợp lệ."
                                );
                                return;
                            }

                            currentBooking = body.getData();

                            displayBookingInfo();
                            loadDisplayNames(version, customerId);

                            if (!"COMPLETED".equalsIgnoreCase(
                                    currentBooking.status
                            )) {
                                isLoading = false;

                                progressCustomerSubmitReview.setVisibility(
                                        View.GONE
                                );

                                setReviewInputEnabled(false);

                                txtCustomerBarberRatingValue.setText(
                                        "Chỉ có thể đánh giá Booking đã hoàn thành."
                                );

                                updateSubmitButton();
                                return;
                            }

                            loadMyReviews(version, customerId);
                        }

                        @Override
                        public void onFailure(
                                @NonNull Call<ApiResponse<BookingResponse>> call,
                                @NonNull Throwable throwable
                        ) {
                            if (isCurrentRequest(version, customerId)
                                    && !call.isCanceled()) {
                                showLoadError(
                                        "Không thể kết nối để lấy thông tin Booking."
                                );
                            }
                        }
                    }
            );

        } catch (RuntimeException exception) {
            if (isCurrentRequest(version, customerId)) {
                showLoadError(
                        "Không thể khởi tạo yêu cầu lấy Booking."
                );
            }
        }
    }

    private boolean isValidBooking(
            @Nullable BookingResponse booking,
            @NonNull String customerId
    ) {
        return booking != null
                && currentBookingCode.equalsIgnoreCase(booking.id)
                && customerId.equalsIgnoreCase(booking.customerId)
                && isValidUuid(booking.barberId)
                && isValidUuid(booking.serviceId)
                && !isBlank(booking.status)
                && parseIsoDate(booking.startAt) != null;
    }

    private void displayBookingInfo() {
        if (currentBooking == null) {
            return;
        }

        txtCustomerReviewBookingCode.setText(
                "Mã lịch hẹn: " + currentBooking.id
        );

        txtCustomerReviewServiceName.setText(
                "Dịch vụ (" + currentBooking.serviceId + ")"
        );

        txtCustomerReviewBarberName.setText(
                "Barber (" + currentBooking.barberId + ")"
        );

        Date date = parseIsoDate(currentBooking.startAt);

        txtCustomerReviewBookingDateTime.setText(
                "Ngày hẹn: "
                        + formatDate(date, "dd/MM/yyyy - HH:mm")
        );
    }

    private void loadDisplayNames(
            int version,
            @NonNull String customerId
    ) {
        if (currentBooking == null) {
            return;
        }

        String serviceId = currentBooking.serviceId;
        String barberId = currentBooking.barberId;

        ServiceRepository.getPublicServiceById(
                serviceId,
                new ServiceRepository.PublicServiceCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull ServiceResponse service
                    ) {
                        if (isCurrentRequest(version, customerId)
                                && serviceId.equalsIgnoreCase(
                                service.getId()
                        )
                                && !isBlank(service.getName())) {
                            txtCustomerReviewServiceName.setText(
                                    service.getName()
                            );
                        }
                    }

                    @Override
                    public void onError(@NonNull String message) {
                    }
                }
        );

        BarberRepository.getPublicBarberById(
                barberId,
                new BarberRepository.PublicBarberCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull BarberResponse barber
                    ) {
                        if (isCurrentRequest(version, customerId)
                                && barberId.equalsIgnoreCase(
                                barber.getId()
                        )
                                && !isBlank(barber.getName())) {
                            txtCustomerReviewBarberName.setText(
                                    "Barber: " + barber.getName()
                            );
                        }
                    }

                    @Override
                    public void onError(@NonNull String message) {
                    }
                }
        );
    }

    private void loadMyReviews(
            int version,
            @NonNull String customerId
    ) {
        if (reviewsCall != null) {
            reviewsCall.cancel();
        }

        try {
            CustomerReviewApi api = RetrofitClient
                    .getAuthenticatedInstance(this)
                    .create(CustomerReviewApi.class);

            reviewsCall = api.getMyReviews();

            reviewsCall.enqueue(
                    new Callback<ApiResponse<List<ReviewResponse>>>() {

                        @Override
                        public void onResponse(
                                @NonNull Call<ApiResponse<List<ReviewResponse>>> call,
                                @NonNull Response<ApiResponse<List<ReviewResponse>>> response
                        ) {
                            if (!isCurrentRequest(version, customerId)) {
                                return;
                            }

                            ApiResponse<List<ReviewResponse>> body =
                                    response.body();

                            if (!response.isSuccessful()
                                    || body == null
                                    || !body.isSuccess()
                                    || body.getData() == null) {
                                showLoadError(
                                        response.isSuccessful()
                                                ? "Không thể xác minh đánh giá đã gửi."
                                                : getHttpError(response.code())
                                );
                                return;
                            }

                            ReviewResponse found = findReview(
                                    body.getData(),
                                    customerId
                            );

                            hasLoadError = false;
                            isLoading = false;

                            progressCustomerSubmitReview.setVisibility(
                                    View.GONE
                            );

                            if (found != null) {
                                if (!isValidReview(found, customerId)) {
                                    showLoadError(
                                            "Đánh giá đã lưu không hợp lệ."
                                    );
                                    return;
                                }

                                existingReview = found;
                                submissionUncertain = false;
                                isReady = true;

                                displayExistingReview();

                            } else {
                                boolean wasUncertain =
                                        submissionUncertain;

                                submissionUncertain = false;
                                isReady = true;

                                setReviewInputEnabled(true);
                                updateRatingLabels();
                                updateSubmitButton();

                                if (wasUncertain) {
                                    showToast(
                                            "Chưa tìm thấy Review đã gửi. Bạn có thể kiểm tra lại trước khi gửi mới."
                                    );
                                }
                            }
                        }

                        @Override
                        public void onFailure(
                                @NonNull Call<ApiResponse<List<ReviewResponse>>> call,
                                @NonNull Throwable throwable
                        ) {
                            if (isCurrentRequest(version, customerId)
                                    && !call.isCanceled()) {
                                showLoadError(
                                        "Không thể kiểm tra đánh giá hiện có. Chạm để thử lại."
                                );
                            }
                        }
                    }
            );

        } catch (RuntimeException exception) {
            if (isCurrentRequest(version, customerId)) {
                showLoadError(
                        "Không thể khởi tạo yêu cầu kiểm tra Review."
                );
            }
        }
    }

    @Nullable
    private ReviewResponse findReview(
            @NonNull List<ReviewResponse> reviews,
            @NonNull String customerId
    ) {
        for (ReviewResponse review : reviews) {
            if (review != null
                    && currentBookingCode.equalsIgnoreCase(
                    review.bookingId
            )
                    && customerId.equalsIgnoreCase(
                    review.customerId
            )) {
                return review;
            }
        }

        return null;
    }

    private boolean isValidReview(
            @Nullable ReviewResponse review,
            @NonNull String customerId
    ) {
        return review != null
                && isValidUuid(review.id)
                && currentBookingCode.equalsIgnoreCase(review.bookingId)
                && customerId.equalsIgnoreCase(review.customerId)
                && review.rating >= 1
                && review.rating <= 5;
    }

    private void displayExistingReview() {
        if (existingReview == null) {
            return;
        }

        isSyncingRating = true;

        ratingCustomerBarber.setRating(
                existingReview.rating
        );

        ratingCustomerService.setRating(
                existingReview.rating
        );

        isSyncingRating = false;

        edtCustomerReviewComment.setText(
                existingReview.comment == null
                        ? ""
                        : existingReview.comment
        );

        layoutCustomerReviewComment.setError(null);

        layoutCustomerReviewComment.setHelperText(
                "Đánh giá chung đã lưu tại Backend. Chỉ xem, không thể chỉnh sửa."
        );

        setReviewInputEnabled(false);
        updateRatingLabels();
        updateSubmitButton();
    }

    private void setReviewInputEnabled(boolean enabled) {
        ratingCustomerBarber.setIsIndicator(!enabled);
        ratingCustomerService.setIsIndicator(!enabled);
        layoutCustomerReviewComment.setEnabled(enabled);
        edtCustomerReviewComment.setEnabled(enabled);
    }

    private void updateRatingLabels() {
        if (ratingCustomerBarber == null
                || ratingCustomerService == null) {
            return;
        }

        int rating = Math.round(
                ratingCustomerBarber.getRating()
        );

        String label = rating == 0
                ? "Chưa chọn số sao"
                : String.format(
                VIETNAMESE,
                "%d/5 sao",
                rating
        );

        txtCustomerBarberRatingValue.setText(label);

        txtCustomerServiceRatingValue.setText(
                label + " · Điểm chung"
        );
    }

    private void updateSubmitButton() {
        if (btnCustomerSubmitReview == null) {
            return;
        }

        if (isSubmitting) {
            btnCustomerSubmitReview.setEnabled(false);
            btnCustomerSubmitReview.setText(
                    "Đang gửi đánh giá..."
            );

        } else if (isLoading) {
            btnCustomerSubmitReview.setEnabled(false);
            btnCustomerSubmitReview.setText(
                    "Đang tải thông tin..."
            );

        } else if (existingReview != null) {
            btnCustomerSubmitReview.setEnabled(false);
            btnCustomerSubmitReview.setText(
                    "Đã gửi đánh giá"
            );

        } else if (submissionUncertain) {
            btnCustomerSubmitReview.setEnabled(true);
            btnCustomerSubmitReview.setText(
                    "Kiểm tra trạng thái đánh giá"
            );

        } else if (hasLoadError) {
            btnCustomerSubmitReview.setEnabled(true);
            btnCustomerSubmitReview.setText(
                    "Thử tải lại"
            );

        } else {
            int rating = Math.round(
                    ratingCustomerBarber.getRating()
            );

            btnCustomerSubmitReview.setEnabled(
                    isReady && rating >= 1 && rating <= 5
            );

            btnCustomerSubmitReview.setText(
                    "Gửi đánh giá"
            );
        }
    }

    private void submitReview() {
        if (!isReady
                || isLoading
                || isSubmitting
                || existingReview != null
                || submissionUncertain
                || !ensureCustomerSession()) {
            return;
        }

        if (currentBooking == null
                || !"COMPLETED".equalsIgnoreCase(
                currentBooking.status
        )) {
            showToast(
                    "Chỉ được đánh giá lịch hẹn đã hoàn thành."
            );
            return;
        }

        int rating = Math.round(
                ratingCustomerBarber.getRating()
        );

        if (rating < 1 || rating > 5) {
            showToast(
                    "Vui lòng chọn từ 1 đến 5 sao."
            );
            return;
        }

        String comment = edtCustomerReviewComment.getText() == null
                ? ""
                : edtCustomerReviewComment
                .getText()
                .toString()
                .trim();

        if (comment.length() > MAX_COMMENT_LENGTH) {
            layoutCustomerReviewComment.setError(
                    "Nhận xét không được vượt quá 500 ký tự."
            );
            return;
        }

        layoutCustomerReviewComment.setError(null);

        final int version = requestVersion;
        final String customerId = sessionManager.getUserId();

        isSubmitting = true;

        setReviewInputEnabled(false);

        progressCustomerSubmitReview.setVisibility(
                View.VISIBLE
        );

        updateSubmitButton();

        try {
            CustomerReviewApi api = RetrofitClient
                    .getAuthenticatedInstance(this)
                    .create(CustomerReviewApi.class);

            createCall = api.createReview(
                    new CreateReviewRequest(
                            currentBookingCode,
                            rating,
                            comment.isEmpty() ? null : comment
                    )
            );

            createCall.enqueue(
                    new Callback<ApiResponse<ReviewResponse>>() {

                        @Override
                        public void onResponse(
                                @NonNull Call<ApiResponse<ReviewResponse>> call,
                                @NonNull Response<ApiResponse<ReviewResponse>> response
                        ) {
                            if (!isCurrentRequest(version, customerId)
                                    || !isSubmitting) {
                                return;
                            }

                            isSubmitting = false;

                            ApiResponse<ReviewResponse> body =
                                    response.body();

                            if (response.code() == 201
                                    && body != null
                                    && body.isSuccess()
                                    && isValidReview(
                                    body.getData(),
                                    customerId
                            )) {
                                progressCustomerSubmitReview.setVisibility(
                                        View.GONE
                                );

                                existingReview = body.getData();
                                submissionUncertain = false;

                                displayExistingReview();

                                showToast(
                                        "Đã gửi đánh giá thành công."
                                );
                                return;
                            }

                            if (response.code() == 409
                                    || response.isSuccessful()
                                    || response.code() >= 500) {
                                submissionUncertain = true;
                                checkExistingReview();
                                return;
                            }

                            progressCustomerSubmitReview.setVisibility(
                                    View.GONE
                            );

                            setReviewInputEnabled(true);
                            updateSubmitButton();

                            showToast(
                                    getHttpError(response.code())
                            );
                        }

                        @Override
                        public void onFailure(
                                @NonNull Call<ApiResponse<ReviewResponse>> call,
                                @NonNull Throwable throwable
                        ) {
                            if (!isCurrentRequest(version, customerId)
                                    || !isSubmitting) {
                                return;
                            }

                            isSubmitting = false;
                            submissionUncertain = true;

                            checkExistingReview();
                        }
                    }
            );

        } catch (RuntimeException exception) {
            if (isCurrentRequest(version, customerId)) {
                isSubmitting = false;
                submissionUncertain = true;

                checkExistingReview();
            }
        }
    }

    private void checkExistingReview() {
        if (!ensureCustomerSession()) {
            return;
        }

        if (currentBooking == null) {
            loadReviewData();
            return;
        }

        if (reviewsCall != null) {
            reviewsCall.cancel();
        }

        isLoading = true;

        progressCustomerSubmitReview.setVisibility(
                View.VISIBLE
        );

        setReviewInputEnabled(false);
        updateSubmitButton();

        loadMyReviews(
                requestVersion,
                sessionManager.getUserId()
        );
    }

    private void showLoadError(@NonNull String message) {
        isLoading = false;
        isReady = false;
        hasLoadError = true;

        progressCustomerSubmitReview.setVisibility(
                View.GONE
        );

        setReviewInputEnabled(false);
        updateSubmitButton();

        showToast(message);
    }

    private boolean isCurrentRequest(
            int version,
            @NonNull String customerId
    ) {
        return version == requestVersion
                && !isFinishing()
                && !isDestroyed()
                && !isRedirectingToLogin
                && sessionManager.isCustomer()
                && sessionManager.hasAuthenticatedSession()
                && customerId.equalsIgnoreCase(
                sessionManager.getUserId()
        );
    }

    private boolean ensureCustomerSession() {
        if (sessionManager.isCustomer()
                && sessionManager.hasAuthenticatedSession()) {
            return true;
        }

        openLogin();
        return false;
    }

    private void openLogin() {
        if (isRedirectingToLogin) {
            return;
        }

        isRedirectingToLogin = true;

        Intent intent = new Intent(
                this,
                LoginActivity.class
        );

        intent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);
        finish();
    }

    @Nullable
    private Date parseIsoDate(@Nullable String value) {
        if (isBlank(value)) {
            return null;
        }

        String[] patterns = {
                "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
                "yyyy-MM-dd'T'HH:mm:ssXXX",
                "yyyy-MM-dd'T'HH:mm:ss.SSSX",
                "yyyy-MM-dd'T'HH:mm:ssX"
        };

        for (String pattern : patterns) {
            SimpleDateFormat parser = new SimpleDateFormat(
                    pattern,
                    Locale.US
            );

            parser.setTimeZone(
                    TimeZone.getTimeZone("UTC")
            );

            parser.setLenient(false);

            ParsePosition position = new ParsePosition(0);
            Date parsed = parser.parse(value, position);

            if (parsed != null
                    && position.getIndex() == value.length()) {
                return parsed;
            }
        }

        return null;
    }

    @NonNull
    private String formatDate(
            @Nullable Date date,
            @NonNull String pattern
    ) {
        if (date == null) {
            return "--";
        }

        SimpleDateFormat formatter = new SimpleDateFormat(
                pattern,
                VIETNAMESE
        );

        formatter.setTimeZone(VIETNAM_TIMEZONE);

        return formatter.format(date);
    }

    @NonNull
    private String getHttpError(int code) {
        if (code == 400) {
            return "Dữ liệu đánh giá không hợp lệ.";
        }

        if (code == 401) {
            return "Phiên đăng nhập không còn hợp lệ. Vui lòng đăng nhập lại.";
        }

        if (code == 403) {
            return "Tài khoản không có quyền đánh giá Booking này.";
        }

        if (code == 404) {
            return "Không tìm thấy Booking cần đánh giá.";
        }

        if (code == 409) {
            return "Booking chưa hoàn thành hoặc đã được đánh giá.";
        }

        if (code == 429) {
            return "Bạn gửi quá nhiều yêu cầu. Vui lòng thử lại sau.";
        }

        if (code >= 500) {
            return "Máy chủ gặp sự cố khi xử lý đánh giá.";
        }

        return "Yêu cầu không thành công (HTTP "
                + code
                + ").";
    }

    private boolean isValidUuid(@Nullable String value) {
        return value != null
                && UUID_PATTERN.matcher(
                value.trim()
        ).matches();
    }

    private boolean isBlank(@Nullable String value) {
        return value == null
                || value.trim().isEmpty();
    }

    @Nullable
    private String normalizeValue(@Nullable String value) {
        return isBlank(value) ? null : value.trim();
    }

    private void showToast(@NonNull String message) {
        Toast.makeText(
                this,
                message,
                Toast.LENGTH_LONG
        ).show();
    }
}
