package com.roottrace.checker;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

public class TraceAdapter extends RecyclerView.Adapter<TraceAdapter.ViewHolder> {

    private final List<TraceCheckResult> items = new ArrayList<>();

    public void submitList(List<TraceCheckResult> newItems) {
        items.clear();
        items.addAll(newItems);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_trace_check, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        TraceCheckResult item = items.get(position);
        holder.tvCategory.setText(item.category);
        holder.tvTitle.setText(item.title);
        holder.tvBadge.setText(item.statusLabel);
        holder.tvDetails.setText(item.details);

        int colorRes = item.detected ? R.color.accent_red : R.color.accent_green;
        int color = ContextCompat.getColor(holder.itemView.getContext(), colorRes);
        holder.tvBadge.setTextColor(color);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView tvCategory;
        final TextView tvBadge;
        final TextView tvTitle;
        final TextView tvDetails;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvCategory = itemView.findViewById(R.id.tvCategory);
            tvBadge = itemView.findViewById(R.id.tvBadge);
            tvTitle = itemView.findViewById(R.id.tvTitle);
            tvDetails = itemView.findViewById(R.id.tvDetails);
        }
    }
}
