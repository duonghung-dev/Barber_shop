
package com.example.barber_shop.data.remote.dto.response;

import com.google.gson.annotations.SerializedName;

import java.util.List;

public class AdminCustomerPageResponse {

    @SerializedName("customers")
    private List<UserProfileResponse> customers;

    @SerializedName("total")
    private Integer total;

    @SerializedName("page")
    private Integer page;

    @SerializedName("limit")
    private Integer limit;

    @SerializedName("totalPages")
    private Integer totalPages;

    public List<UserProfileResponse> getCustomers() {
        return customers;
    }

    public int getTotal() {
        return total == null ? 0 : total;
    }

    public int getPage() {
        return page == null ? 0 : page;
    }

    public int getLimit() {
        return limit == null ? 0 : limit;
    }

    public int getTotalPages() {
        return totalPages == null ? 0 : totalPages;
    }

    public boolean isValid() {
        return customers != null
                && total != null
                && total >= 0
                && page != null
                && page > 0
                && limit != null
                && limit > 0
                && totalPages != null
                && totalPages >= 0
                && customers.size() <= limit
                && customers.size() <= total;
    }
}
