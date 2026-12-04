package com.project.travixa.ui.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.project.travixa.R;
import com.project.travixa.network.model.AccommodationResponse;
import com.project.travixa.util.Images;
import com.project.travixa.util.UiUtils;

import java.util.ArrayList;
import java.util.List;

/** Reusable accommodation card adapter (wide preview or full list row). */
public class AccommodationAdapter extends RecyclerView.Adapter<AccommodationAdapter.ViewHolder> {

    public interface Listener {
        void onAccommodationClick(AccommodationResponse accommodation);
    }

    private final int layoutRes;
    private final Listener listener;
    private final List<AccommodationResponse> items = new ArrayList<>();

    public AccommodationAdapter(int layoutRes, Listener listener) {
        this.layoutRes = layoutRes;
        this.listener = listener;
    }

    public void submitList(List<AccommodationResponse> accommodations) {
        items.clear();
        if (accommodations != null) {
            items.addAll(accommodations);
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
        AccommodationResponse accommodation = items.get(position);
        holder.name.setText(accommodation.getName());
        holder.type.setText(UiUtils.accommodationType(accommodation.getType()));
        holder.address.setText(UiUtils.safe(accommodation.getAddress(),
                UiUtils.safe(accommodation.getDestinationName(), "—")));
        if (holder.contact != null) {
            String contact = accommodation.getContactNumber();
            if (contact == null || contact.trim().isEmpty()) {
                holder.contact.setVisibility(View.GONE);
            } else {
                holder.contact.setVisibility(View.VISIBLE);
                holder.contact.setText(contact);
            }
        }
        Images.loadCatalog(holder.image, accommodation.getImageUrl(), accommodation.getFirebaseStoragePath(),
                accommodation.getFirebaseImageUrl(), accommodation.getCatalogDataSource());
        holder.itemView.setOnClickListener(view -> {
            if (listener != null) {
                listener.onAccommodationClick(accommodation);
            }
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final ImageView image;
        final TextView type;
        final TextView name;
        final TextView address;
        final TextView contact;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            image = itemView.findViewById(R.id.accommodationImage);
            type = itemView.findViewById(R.id.accommodationType);
            name = itemView.findViewById(R.id.accommodationName);
            address = itemView.findViewById(R.id.accommodationAddress);
            contact = itemView.findViewById(R.id.accommodationContact);
        }
    }
}
