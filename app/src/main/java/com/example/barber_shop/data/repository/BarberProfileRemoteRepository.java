package com.example.barber_shop.data.repository;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.barber_shop.core.session.SessionManager;
import com.example.barber_shop.data.model.User;
import com.example.barber_shop.data.remote.dto.response.BarberResponse;
import com.example.barber_shop.data.remote.dto.response.BranchResponse;
import com.example.barber_shop.data.remote.dto.response.ReviewResponse;
import com.example.barber_shop.data.remote.dto.response.WeeklyScheduleResponse;
import com.example.barber_shop.data.repository.BarberReviewRemoteRepository.BarberReviewsData;

public final class BarberProfileRemoteRepository {

    private static final int MAX_EXPERIENCE_YEARS = 60;

    private static final String SESSION_CHANGED_MESSAGE =
            "Phiên đăng nhập đã thay đổi. Vui lòng đăng nhập lại.";

    private static final String INVALID_SESSION_MESSAGE =
            "Bạn cần đăng nhập bằng tài khoản Barber để xem hồ sơ.";

    private BarberProfileRemoteRepository() {
    }

    public interface ResultCallback<T> {

        void onSuccess(@NonNull T data);

        void onError(@NonNull String message);
    }

    public static final class ProfessionalProfileData {

        private final String userId;
        private final String barberId;

        private final BarberResponse barber;
        private final BranchResponse branch;
        private final BarberReviewsData reviewsData;

        private final String barberError;
        private final String branchError;
        private final String reviewError;

        private ProfessionalProfileData(
                @NonNull String userId,
                @NonNull String barberId,
                @Nullable BarberResponse barber,
                @Nullable BranchResponse branch,
                @Nullable BarberReviewsData reviewsData,
                @Nullable String barberError,
                @Nullable String branchError,
                @Nullable String reviewError
        ) {
            this.userId = userId;
            this.barberId = barberId;

            this.barber = barber;
            this.branch = branch;
            this.reviewsData = reviewsData;

            this.barberError = barberError;
            this.branchError = branchError;
            this.reviewError = reviewError;
        }

        @NonNull
        public String getUserId() {
            return userId;
        }

        @NonNull
        public String getBarberId() {
            return barberId;
        }

        @Nullable
        public BarberResponse getBarber() {
            return barber;
        }

        @Nullable
        public BranchResponse getBranch() {
            return branch;
        }

        @Nullable
        public BarberReviewsData getReviewsData() {
            return reviewsData;
        }

        @Nullable
        public String getBarberError() {
            return barberError;
        }

        @Nullable
        public String getBranchError() {
            return branchError;
        }

        @Nullable
        public String getReviewError() {
            return reviewError;
        }

        public boolean hasBarberProfile() {
            return barber != null;
        }

        public boolean hasBranchInformation() {
            return branch != null;
        }

        public boolean hasReviewStatistics() {
            return reviewsData != null;
        }

        public boolean hasVisibleReviews() {
            return reviewsData != null
                    && reviewsData.hasVisibleReviews();
        }

        public boolean hasCompleteInformation() {
            return hasBarberProfile()
                    && hasBranchInformation()
                    && hasReviewStatistics();
        }

        public boolean hasPartialInformation() {
            return !hasCompleteInformation()
                    && (hasBarberProfile()
                    || hasBranchInformation()
                    || hasReviewStatistics());
        }

        public boolean hasErrors() {
            return barberError != null
                    || branchError != null
                    || reviewError != null;
        }

        public boolean belongsToUser(
                @Nullable String expectedUserId
        ) {
            return sameUuid(
                    userId,
                    expectedUserId
            );
        }

        public boolean matchesBarberId(
                @Nullable String expectedBarberId
        ) {
            return sameUuid(
                    barberId,
                    expectedBarberId
            );
        }

        @Nullable
        public String getBranchId() {
            return barber == null
                    ? null
                    : barber.getBranchId();
        }

        @Nullable
        public String getBarberName() {
            return barber == null
                    ? null
                    : barber.getName();
        }

        @Nullable
        public String getBarberBio() {
            return barber == null
                    ? null
                    : barber.getBio();
        }

        @Nullable
        public Integer getExperienceYears() {
            return barber == null
                    ? null
                    : barber.getExperienceYears();
        }

        @Nullable
        public String getBarberStatus() {
            return barber == null
                    ? null
                    : barber.getStatus();
        }

        @Nullable
        public String getBarberImageUrl() {
            return barber == null
                    ? null
                    : barber.getImageUrl();
        }

        @Nullable
        public String getBranchName() {
            return branch == null
                    ? null
                    : branch.getName();
        }

        @Nullable
        public String getBranchAddress() {
            return branch == null
                    ? null
                    : branch.getAddress();
        }

        @Nullable
        public Integer getTotalReviewCount() {
            return reviewsData == null
                    ? null
                    : reviewsData.getTotalCount();
        }

        @Nullable
        public Integer getVisibleReviewCount() {
            return reviewsData == null
                    ? null
                    : reviewsData.getVisibleCount();
        }

        @Nullable
        public Integer getHiddenReviewCount() {
            return reviewsData == null
                    ? null
                    : reviewsData.getHiddenCount();
        }

        @Nullable
        public Double getAverageRating() {
            if (reviewsData == null
                    || !reviewsData.hasVisibleReviews()) {
                return null;
            }

            return reviewsData.getAverageRating();
        }
    }

    public static void getMyAccountProfile(
            @NonNull Context context,
            @NonNull ResultCallback<User> callback
    ) {
        Context appContext =
                context.getApplicationContext();

        SessionManager sessionManager =
                new SessionManager(appContext);

        SessionManager.SessionSnapshot expectedSession =
                sessionManager.getSessionSnapshot();

        if (!isValidBarberSession(expectedSession)) {
            callback.onError(
                    INVALID_SESSION_MESSAGE
            );
            return;
        }

        if (!isCurrentBarberSession(
                sessionManager,
                expectedSession
        )) {
            callback.onError(
                    SESSION_CHANGED_MESSAGE
            );
            return;
        }

        UserRemoteRepository.getMyProfile(
                appContext,
                new UserRemoteRepository.UserCallback() {

                    @Override
                    public void onSuccess(
                            @NonNull User user
                    ) {
                        if (!isCurrentBarberSession(
                                sessionManager,
                                expectedSession
                        )) {
                            callback.onError(
                                    SESSION_CHANGED_MESSAGE
                            );
                            return;
                        }

                        if (!isValidAccountProfile(
                                user,
                                expectedSession
                        )) {
                            callback.onError(
                                    "Thông tin tài khoản Barber "
                                            + "trả về không hợp lệ."
                            );
                            return;
                        }

                        callback.onSuccess(user);
                    }

                    @Override
                    public void onError(
                            @NonNull String message
                    ) {
                        if (!isCurrentBarberSession(
                                sessionManager,
                                expectedSession
                        )) {
                            callback.onError(
                                    SESSION_CHANGED_MESSAGE
                            );
                            return;
                        }

                        callback.onError(
                                safeMessage(
                                        message,
                                        "Không thể tải hồ sơ tài khoản."
                                )
                        );
                    }
                }
        );
    }

    public static void getMyProfessionalProfile(
            @NonNull Context context,
            @NonNull ResultCallback<ProfessionalProfileData>
                    callback
    ) {
        Context appContext =
                context.getApplicationContext();

        SessionManager sessionManager =
                new SessionManager(appContext);

        SessionManager.SessionSnapshot expectedSession =
                sessionManager.getSessionSnapshot();

        if (!isValidBarberSession(expectedSession)) {
            callback.onError(
                    INVALID_SESSION_MESSAGE
            );
            return;
        }

        ProfessionalProfileRequest request =
                new ProfessionalProfileRequest(
                        appContext,
                        sessionManager,
                        expectedSession,
                        callback
                );

        request.start();
    }

    private static final class ProfessionalProfileRequest {

        private final Context appContext;
        private final SessionManager sessionManager;

        private final SessionManager.SessionSnapshot
                expectedSession;

        private final ResultCallback<ProfessionalProfileData>
                callback;

        private String barberId;

        private BarberResponse currentBarber;
        private BranchResponse currentBranch;
        private BarberReviewsData currentReviewsData;

        private String barberError;
        private String branchError;
        private String reviewError;

        private boolean finished;

        private ProfessionalProfileRequest(
                @NonNull Context appContext,
                @NonNull SessionManager sessionManager,
                @NonNull SessionManager.SessionSnapshot
                        expectedSession,
                @NonNull ResultCallback<ProfessionalProfileData>
                        callback
        ) {
            this.appContext = appContext;
            this.sessionManager = sessionManager;
            this.expectedSession = expectedSession;
            this.callback = callback;
        }

        private void start() {
            if (!ensureCurrentSession()) {
                return;
            }

            loadBarberIdentity();
        }

        private void loadBarberIdentity() {
            if (!ensureCurrentSession()) {
                return;
            }

            BarberScheduleRemoteRepository.getMyWeeklySchedule(
                    appContext,
                    new BarberScheduleRemoteRepository
                            .WeeklyScheduleCallback() {

                        @Override
                        public void onSuccess(
                                @NonNull WeeklyScheduleResponse
                                        schedule
                        ) {
                            if (!ensureCurrentSession()) {
                                return;
                            }

                            if (!schedule.isValid()
                                    || !ReviewResponse.isValidUuid(
                                    schedule.getBarberId()
                            )) {
                                finishError(
                                        "Không xác định được UUID "
                                                + "hồ sơ Barber hợp lệ."
                                );
                                return;
                            }

                            barberId =
                                    schedule.getBarberId();

                            loadBarberProfile();
                        }

                        @Override
                        public void onError(
                                @NonNull String message
                        ) {
                            if (!ensureCurrentSession()) {
                                return;
                            }

                            finishError(
                                    buildErrorMessage(
                                            "Không thể xác định "
                                                    + "hồ sơ nghề nghiệp Barber.",
                                            message
                                    )
                            );
                        }
                    }
            );
        }

        private void loadBarberProfile() {
            if (!ensureCurrentSession()) {
                return;
            }

            BarberRepository.getPublicBarberById(
                    barberId,
                    new BarberRepository.PublicBarberCallback() {

                        @Override
                        public void onSuccess(
                                @NonNull BarberResponse barber
                        ) {
                            if (!ensureCurrentSession()) {
                                return;
                            }

                            if (!isValidBarberProfile(
                                    barber,
                                    barberId,
                                    expectedSession.getUserId()
                            )) {
                                handleBarberFailure(
                                        "Thông tin hồ sơ Barber "
                                                + "không hợp lệ."
                                );
                                return;
                            }

                            currentBarber = barber;
                            barberError = null;

                            loadBranchInformation(
                                    barber.getBranchId()
                            );
                        }

                        @Override
                        public void onError(
                                @NonNull String message
                        ) {
                            if (!ensureCurrentSession()) {
                                return;
                            }

                            handleBarberFailure(
                                    buildErrorMessage(
                                            "Không thể tải "
                                                    + "hồ sơ nghề nghiệp.",
                                            message
                                    )
                            );
                        }
                    }
            );
        }

        private void handleBarberFailure(
                @NonNull String message
        ) {
            if (!ensureCurrentSession()) {
                return;
            }

            currentBarber = null;
            currentBranch = null;

            barberError = message;

            branchError =
                    "Chưa xác định được thông tin chi nhánh "
                            + "do không thể tải hồ sơ nghề nghiệp.";

            loadReviewStatistics();
        }

        private void loadBranchInformation(
                @NonNull String branchId
        ) {
            if (!ensureCurrentSession()) {
                return;
            }

            BranchRepository.getPublicBranchById(
                    branchId,
                    new BranchRepository.PublicBranchCallback() {

                        @Override
                        public void onSuccess(
                                @NonNull BranchResponse branch
                        ) {
                            if (!ensureCurrentSession()) {
                                return;
                            }

                            if (!isValidBranch(
                                    branch,
                                    branchId
                            )) {
                                handleBranchFailure(
                                        "Thông tin chi nhánh "
                                                + "không hợp lệ hoặc "
                                                + "không còn hoạt động."
                                );
                                return;
                            }

                            currentBranch = branch;
                            branchError = null;

                            loadReviewStatistics();
                        }

                        @Override
                        public void onError(
                                @NonNull String message
                        ) {
                            if (!ensureCurrentSession()) {
                                return;
                            }

                            handleBranchFailure(
                                    buildErrorMessage(
                                            "Không thể tải "
                                                    + "thông tin chi nhánh.",
                                            message
                                    )
                            );
                        }
                    }
            );
        }

        private void handleBranchFailure(
                @NonNull String message
        ) {
            if (!ensureCurrentSession()) {
                return;
            }

            currentBranch = null;
            branchError = message;

            loadReviewStatistics();
        }

        private void loadReviewStatistics() {
            if (!ensureCurrentSession()) {
                return;
            }

            BarberReviewRemoteRepository.getMyReviewsData(
                    appContext,
                    new BarberReviewRemoteRepository
                            .ResultCallback<BarberReviewsData>() {

                        @Override
                        public void onSuccess(
                                @NonNull BarberReviewsData
                                        reviewsData
                        ) {
                            if (!ensureCurrentSession()) {
                                return;
                            }

                            if (!isValidReviewStatistics(
                                    reviewsData,
                                    barberId
                            )) {
                                handleReviewFailure(
                                        "Dữ liệu thống kê đánh giá "
                                                + "không thuộc hồ sơ "
                                                + "Barber hiện tại hoặc "
                                                + "không hợp lệ."
                                );
                                return;
                            }

                            currentReviewsData =
                                    reviewsData;

                            reviewError = null;

                            finishSuccess();
                        }

                        @Override
                        public void onError(
                                @NonNull String message
                        ) {
                            if (!ensureCurrentSession()) {
                                return;
                            }

                            handleReviewFailure(
                                    buildErrorMessage(
                                            "Không thể tải "
                                                    + "thống kê đánh giá.",
                                            message
                                    )
                            );
                        }
                    }
            );
        }

        private void handleReviewFailure(
                @NonNull String message
        ) {
            if (!ensureCurrentSession()) {
                return;
            }

            currentReviewsData = null;
            reviewError = message;

            finishSuccess();
        }

        private boolean ensureCurrentSession() {
            if (finished) {
                return false;
            }

            if (!isCurrentBarberSession(
                    sessionManager,
                    expectedSession
            )) {
                finishError(
                        SESSION_CHANGED_MESSAGE
                );
                return false;
            }

            return true;
        }

        private void finishSuccess() {
            if (!ensureCurrentSession()) {
                return;
            }

            if (!ReviewResponse.isValidUuid(
                    barberId
            )) {
                finishError(
                        "UUID hồ sơ Barber không hợp lệ."
                );
                return;
            }

            ProfessionalProfileData data =
                    new ProfessionalProfileData(
                            expectedSession.getUserId(),
                            barberId,
                            currentBarber,
                            currentBranch,
                            currentReviewsData,
                            barberError,
                            branchError,
                            reviewError
                    );

            finished = true;

            callback.onSuccess(data);
        }

        private void finishError(
                @NonNull String message
        ) {
            if (finished) {
                return;
            }

            finished = true;

            callback.onError(message);
        }
    }

    private static boolean isValidAccountProfile(
            @Nullable User user,
            @NonNull SessionManager.SessionSnapshot
                    expectedSession
    ) {
        return user != null
                && sameUuid(
                user.getUserId(),
                expectedSession.getUserId()
        )
                && user.isBarber()
                && user.isActive()
                && !isBlank(user.getFullName())
                && !isBlank(user.getEmail());
    }

    private static boolean isValidBarberProfile(
            @Nullable BarberResponse barber,
            @Nullable String expectedBarberId,
            @Nullable String expectedUserId
    ) {
        if (barber == null) {
            return false;
        }

        if (!sameUuid(
                barber.getId(),
                expectedBarberId
        )) {
            return false;
        }

        if (!sameUuid(
                barber.getUserId(),
                expectedUserId
        )) {
            return false;
        }

        if (!ReviewResponse.isValidUuid(
                barber.getBranchId()
        )) {
            return false;
        }

        if (!barber.isActive()
                || isBlank(barber.getName())) {
            return false;
        }

        int experienceYears =
                barber.getExperienceYears();

        return experienceYears >= 0
                && experienceYears
                <= MAX_EXPERIENCE_YEARS;
    }

    private static boolean isValidBranch(
            @Nullable BranchResponse branch,
            @Nullable String expectedBranchId
    ) {
        return branch != null
                && sameUuid(
                branch.getId(),
                expectedBranchId
        )
                && branch.isActive()
                && !isBlank(branch.getName());
    }

    private static boolean isValidReviewStatistics(
            @Nullable BarberReviewsData reviewsData,
            @Nullable String expectedBarberId
    ) {
        if (reviewsData == null
                || !ReviewResponse.isValidUuid(
                expectedBarberId
        )) {
            return false;
        }

        int totalCount =
                reviewsData.getTotalCount();

        int visibleCount =
                reviewsData.getVisibleCount();

        int hiddenCount =
                reviewsData.getHiddenCount();

        if (totalCount < 0
                || visibleCount < 0
                || hiddenCount < 0
                || (long) visibleCount + hiddenCount
                != totalCount) {
            return false;
        }

        if (totalCount != reviewsData.getReviews().size()) {
            return false;
        }

        if (reviewsData.hasReviews()
                && !sameUuid(
                reviewsData.getBarberId(),
                expectedBarberId
        )) {
            return false;
        }

        for (ReviewResponse review
                : reviewsData.getReviews()) {

            if (review == null
                    || !review.isValid()
                    || !sameUuid(
                    review.getBarberId(),
                    expectedBarberId
            )) {
                return false;
            }
        }

        double averageRating =
                reviewsData.getAverageRating();

        if (Double.isNaN(averageRating)
                || Double.isInfinite(averageRating)) {
            return false;
        }

        if (visibleCount == 0) {
            return averageRating == 0.0;
        }

        return averageRating >= ReviewResponse.MIN_RATING
                && averageRating <= ReviewResponse.MAX_RATING;
    }

    private static boolean isValidBarberSession(
            @Nullable SessionManager.SessionSnapshot
                    snapshot
    ) {
        return snapshot != null
                && snapshot.isAuthenticated()
                && SessionManager.ROLE_BARBER.equals(
                snapshot.getUserRole()
        )
                && ReviewResponse.isValidUuid(
                snapshot.getUserId()
        );
    }

    private static boolean isCurrentBarberSession(
            @NonNull SessionManager sessionManager,
            @NonNull SessionManager.SessionSnapshot
                    expectedSession
    ) {
        SessionManager.SessionSnapshot currentSession =
                sessionManager.getSessionSnapshot();

        return isValidBarberSession(currentSession)
                && sessionManager.isCurrentSession(
                expectedSession
        );
    }

    private static boolean sameUuid(
            @Nullable String firstId,
            @Nullable String secondId
    ) {
        return firstId != null
                && secondId != null
                && ReviewResponse.isValidUuid(firstId)
                && ReviewResponse.isValidUuid(secondId)
                && firstId.equalsIgnoreCase(secondId);
    }

    private static boolean isBlank(
            @Nullable String value
    ) {
        return value == null
                || value.trim().isEmpty();
    }

    @NonNull
    private static String safeMessage(
            @Nullable String message,
            @NonNull String fallback
    ) {
        return isBlank(message)
                ? fallback
                : message.trim();
    }

    @NonNull
    private static String buildErrorMessage(
            @NonNull String prefix,
            @Nullable String detail
    ) {
        if (isBlank(detail)) {
            return prefix;
        }

        return prefix + " " + detail.trim();
    }
}