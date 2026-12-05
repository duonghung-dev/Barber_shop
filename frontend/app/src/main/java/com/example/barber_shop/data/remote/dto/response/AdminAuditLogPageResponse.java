package com.example.barber_shop.data.remote.dto.response;

import com.google.gson.annotations.SerializedName;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class AdminAuditLogPageResponse {

    public static final int DEFAULT_PAGE = 1;
    public static final int DEFAULT_LIMIT = 20;
    public static final int MAX_LIMIT = 100;

    private static final long MAX_SAFE_INTEGER =
            9007199254740991L;

    @SerializedName("items")
    private List<AuditLogResponse> items;

    @SerializedName("total")
    private Long total;

    @SerializedName("page")
    private Long page;

    @SerializedName("limit")
    private Integer limit;

    public List<AuditLogResponse> getItems() {
        if (items == null) {
            return Collections.emptyList();
        }

        return Collections.unmodifiableList(
                new ArrayList<>(items)
        );
    }

    public long getTotal() {
        return total == null
                ? 0L
                : total;
    }

    public long getPage() {
        return page == null
                ? 0L
                : page;
    }

    public int getLimit() {
        return limit == null
                ? 0
                : limit;
    }

    public long getTotalPages() {
        if (total == null
                || total <= 0
                || limit == null
                || limit <= 0) {

            return 0L;
        }

        return 1L + (total - 1L) / limit;
    }

    public boolean isEmpty() {
        return items == null
                || items.isEmpty();
    }

    public boolean hasItems() {
        return items != null
                && !items.isEmpty();
    }

    public boolean hasPreviousPage() {
        return isValid()
                && getPage() > 1;
    }

    public boolean hasNextPage() {
        return isValid()
                && getPage() < getTotalPages();
    }

    public boolean isFirstPage() {
        return isValid()
                && getPage() == 1;
    }

    public boolean isLastPage() {
        return isValid()
                && getTotalPages() > 0
                && getPage() >= getTotalPages();
    }

    public boolean isOutOfRange() {
        if (!isValid()) {
            return false;
        }

        if (getTotalPages() == 0) {
            return getPage() > 1;
        }

        return getPage() > getTotalPages();
    }

    public long getFirstItemPosition() {
        if (!isValid() || !hasItems()) {
            return 0L;
        }

        return (getPage() - 1L)
                * getLimit()
                + 1L;
    }

    public long getLastItemPosition() {
        if (!isValid() || !hasItems()) {
            return 0L;
        }

        return getFirstItemPosition()
                + items.size()
                - 1L;
    }

    public boolean matchesPagination(
            long expectedPage,
            int expectedLimit
    ) {
        return isValid()
                && getPage() == expectedPage
                && getLimit() == expectedLimit;
    }

    public boolean hasConsistentItemCount() {
        if (!isValid()) {
            return false;
        }

        long offset =
                (getPage() - 1L)
                        * getLimit();

        long expectedCount =
                Math.min(
                        getLimit(),
                        Math.max(0L, getTotal() - offset)
                );

        return items.size() == expectedCount;
    }

    public boolean isValid() {
        if (items == null
                || total == null
                || page == null
                || limit == null) {

            return false;
        }

        if (total < 0
                || total > MAX_SAFE_INTEGER
                || page < 1
                || page > MAX_SAFE_INTEGER
                || limit < 1
                || limit > MAX_LIMIT) {

            return false;
        }

        if (items.size() > limit) {
            return false;
        }

        if (page - 1L > MAX_SAFE_INTEGER / limit) {
            return false;
        }

        for (AuditLogResponse item : items) {
            if (item == null) {
                return false;
            }
        }

        return true;
    }
}