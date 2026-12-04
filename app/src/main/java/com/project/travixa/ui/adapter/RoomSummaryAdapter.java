package com.project.travixa.ui.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.project.travixa.R;
import com.project.travixa.network.model.RoomResponse;
import com.project.travixa.util.UiUtils;

import java.util.ArrayList;
import java.util.List;

/** Compact room summary rows shown on the accommodation details screen. */
public class RoomSummaryAdapter extends RecyclerView.Adapter<RoomSummaryAdapter.ViewHolder> {

    private final List<RoomResponse> items = new ArrayList<>();

    public void submitList(List<RoomResponse> rooms) {
        items.clear();
        if (rooms != null) {
            items.addAll(rooms);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_room_summary, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        RoomResponse room = items.get(position);
        holder.type.setText(UiUtils.safe(room.getRoomType(), "Room"));
        StringBuilder meta = new StringBuilder();
        meta.append(room.getCapacity() == null ? "—" : "Sleeps " + room.getCapacity());
        if (room.getTotalRooms() != null) {
            meta.append(" · ").append(room.getTotalRooms()).append(" rooms");
        }
        String bed = room.getBedConfiguration();
        if (bed != null && !bed.trim().isEmpty()) {
            meta.append(" · ").append(bed.trim());
        }
        List<String> facilities = room.getFacilities();
        if (facilities != null && !facilities.isEmpty()) {
            meta.append(" · ").append(android.text.TextUtils.join(" · ", facilities));
        }
        holder.meta.setText(meta.toString());
        holder.price.setText(UiUtils.money(room.getPricePerNight()));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView type;
        final TextView meta;
        final TextView price;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            type = itemView.findViewById(R.id.summaryRoomType);
            meta = itemView.findViewById(R.id.summaryRoomMeta);
            price = itemView.findViewById(R.id.summaryRoomPrice);
        }
    }
}
