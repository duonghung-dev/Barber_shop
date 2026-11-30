
package com.example.barber_shop.ui.guest.search;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatImageView;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.barber_shop.R;
import com.example.barber_shop.data.model.SearchResult;

import java.util.Objects;

public class SearchAdapter
        extends ListAdapter<SearchResult, SearchAdapter.SearchViewHolder> {

    public interface OnSearchResultClickListener {
        void onResultClick(SearchResult result);
    }

    private final OnSearchResultClickListener listener;

    private static final DiffUtil.ItemCallback<SearchResult>
            DIFF_CALLBACK =
            new DiffUtil.ItemCallback<SearchResult>() {

                @Override
                public boolean areItemsTheSame(
                        @NonNull SearchResult oldItem,
                        @NonNull SearchResult newItem
                ) {
                    return oldItem.getType() == newItem.getType()
                            && Objects.equals(
                            oldItem.getId(),
                            newItem.getId()
                    );
                }

                @Override
                public boolean areContentsTheSame(
                        @NonNull SearchResult oldItem,
                        @NonNull SearchResult newItem
                ) {
                    return oldItem.getType() == newItem.getType()
                            && Objects.equals(
                            oldItem.getTitle(),
                            newItem.getTitle()
                    )
                            && Objects.equals(
                            oldItem.getSubtitle(),
                            newItem.getSubtitle()
                    )
                            && Objects.equals(
                            oldItem.getDescription(),
                            newItem.getDescription()
                    )
                            && oldItem.getImageResId()
                            == newItem.getImageResId();
                }
            };

    public SearchAdapter(
            OnSearchResultClickListener listener
    ) {
        super(DIFF_CALLBACK);
        this.listener = listener;
    }

    @NonNull
    @Override
    public SearchViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        View view = LayoutInflater.from(
                parent.getContext()
        ).inflate(
                R.layout.item_guest_search,
                parent,
                false
        );

        return new SearchViewHolder(view);
    }

    @Override
    public void onBindViewHolder(
            @NonNull SearchViewHolder holder,
            int position
    ) {
        SearchResult result = getItem(position);

        String typeLabel = result.getTypeLabel();

        String title = getDisplayText(
                result.getTitle(),
                "Chưa cập nhật tên"
        );

        holder.txtType.setText(typeLabel);
        holder.txtTitle.setText(title);

        setOptionalText(
                holder.txtSubtitle,
                result.getSubtitle()
        );

        setOptionalText(
                holder.txtDescription,
                result.getDescription()
        );

        int imageResId = result.getImageResId();

        if (imageResId <= 0) {
            imageResId = getDefaultImageResId(
                    result.getType()
            );
        }

        holder.imgResult.setImageResource(imageResId);

        holder.imgResult.setContentDescription(
                "Biểu tượng " + typeLabel
        );

        holder.itemView.setContentDescription(
                "Xem chi tiết "
                        + typeLabel
                        + ": "
                        + title
        );

        holder.itemView.setOnClickListener(v -> {
            int adapterPosition =
                    holder.getBindingAdapterPosition();

            if (adapterPosition == RecyclerView.NO_POSITION
                    || adapterPosition >= getItemCount()) {
                return;
            }

            if (listener != null) {
                SearchResult selectedResult =
                        getItem(adapterPosition);

                listener.onResultClick(selectedResult);
            }
        });
    }

    private static void setOptionalText(
            @NonNull TextView textView,
            @Nullable String value
    ) {
        if (isBlank(value)) {
            textView.setText("");
            textView.setVisibility(View.GONE);
        } else {
            textView.setText(value.trim());
            textView.setVisibility(View.VISIBLE);
        }
    }

    @NonNull
    private static String getDisplayText(
            @Nullable String value,
            @NonNull String fallback
    ) {
        return isBlank(value)
                ? fallback
                : value.trim();
    }

    private static boolean isBlank(
            @Nullable String value
    ) {
        return value == null
                || value.trim().isEmpty();
    }

    private static int getDefaultImageResId(
            @Nullable SearchResult.Type type
    ) {
        if (type == SearchResult.Type.SERVICE) {
            return R.drawable.ic_guest_nav_service;
        }

        if (type == SearchResult.Type.BARBER) {
            return R.drawable.ic_guest_nav_account;
        }

        return R.drawable.ic_guest_nav_branch;
    }

    static class SearchViewHolder
            extends RecyclerView.ViewHolder {

        final AppCompatImageView imgResult;

        final TextView txtType;
        final TextView txtTitle;
        final TextView txtSubtitle;
        final TextView txtDescription;

        SearchViewHolder(
                @NonNull View itemView
        ) {
            super(itemView);

            imgResult = itemView.findViewById(
                    R.id.imgSearchResult
            );

            txtType = itemView.findViewById(
                    R.id.txtSearchResultType
            );

            txtTitle = itemView.findViewById(
                    R.id.txtSearchResultTitle
            );

            txtSubtitle = itemView.findViewById(
                    R.id.txtSearchResultSubtitle
            );

            txtDescription = itemView.findViewById(
                    R.id.txtSearchResultDescription
            );
        }
    }
}
