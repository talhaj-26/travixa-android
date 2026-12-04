package com.project.travixa.ui.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.project.travixa.R;
import com.project.travixa.network.model.DestinationResponse;
import com.project.travixa.util.Images;

import java.util.ArrayList;
import java.util.List;

/** Full-width data-driven destination carousel used by the discovery home. */
public final class DestinationHeroAdapter extends RecyclerView.Adapter<DestinationHeroAdapter.Holder> {
    public interface Listener { void onClick(DestinationResponse destination); }

    private final List<DestinationResponse> items = new ArrayList<>();
    private final Listener listener;

    public DestinationHeroAdapter(Listener listener) { this.listener = listener; }

    public void submitList(List<DestinationResponse> values) {
        items.clear();
        if (values != null) items.addAll(values);
        notifyDataSetChanged();
    }

    @NonNull @Override public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_destination_hero, parent, false));
    }

    @Override public void onBindViewHolder(@NonNull Holder holder, int position) {
        DestinationResponse item = items.get(position);
        holder.name.setText(item.getName() == null ? "" : item.getName());
        String description = item.getDescription();
        holder.description.setText(description == null || description.trim().isEmpty()
                ? holder.itemView.getContext().getString(R.string.home_hero_fallback)
                : description.trim());
        Images.loadCatalog(holder.image, item.getImageUrl(), item.getFirebaseStoragePath(),
                item.getFirebaseImageUrl(), item.getCatalogDataSource());
        holder.itemView.setOnClickListener(v -> { if (listener != null) listener.onClick(item); });
    }

    @Override public int getItemCount() { return items.size(); }

    static final class Holder extends RecyclerView.ViewHolder {
        final ImageView image;
        final TextView name;
        final TextView description;
        Holder(@NonNull View itemView) {
            super(itemView);
            image = itemView.findViewById(R.id.heroDestinationImage);
            name = itemView.findViewById(R.id.heroDestinationName);
            description = itemView.findViewById(R.id.heroDestinationDescription);
        }
    }
}
