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

/** Reusable destination card adapter (horizontal carousel or grid). */
public class DestinationAdapter extends RecyclerView.Adapter<DestinationAdapter.ViewHolder> {

    public interface Listener {
        void onDestinationClick(DestinationResponse destination);
    }

    private final int layoutRes;
    private final Listener listener;
    private final List<DestinationResponse> items = new ArrayList<>();

    public DestinationAdapter(int layoutRes, Listener listener) {
        this.layoutRes = layoutRes;
        this.listener = listener;
    }

    public void submitList(List<DestinationResponse> destinations) {
        items.clear();
        if (destinations != null) {
            items.addAll(destinations);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(layoutRes, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        DestinationResponse destination = items.get(position);
        holder.name.setText(destination.getName());
        holder.location.setText(locationOf(destination));
        Images.loadCatalog(holder.image, destination.getImageUrl(), destination.getFirebaseStoragePath(),
                destination.getFirebaseImageUrl(), destination.getCatalogDataSource());
        holder.itemView.setOnClickListener(view -> {
            if (listener != null) {
                listener.onDestinationClick(destination);
            }
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    private static String locationOf(DestinationResponse destination) {
        String city = destination.getCity();
        String country = destination.getCountry();
        if (city != null && !city.trim().isEmpty()
                && country != null && !country.trim().isEmpty()) {
            return city + ", " + country;
        }
        if (city != null && !city.trim().isEmpty()) {
            return city;
        }
        if (country != null && !country.trim().isEmpty()) {
            return country;
        }
        return "—";
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final ImageView image;
        final TextView name;
        final TextView location;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            image = itemView.findViewById(R.id.destinationImage);
            name = itemView.findViewById(R.id.destinationName);
            location = itemView.findViewById(R.id.destinationLocation);
        }
    }
}
