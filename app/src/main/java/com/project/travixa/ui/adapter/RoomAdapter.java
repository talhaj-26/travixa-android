package com.project.travixa.ui.adapter;

import android.content.res.ColorStateList;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.card.MaterialCardView;
import com.project.travixa.R;
import com.project.travixa.network.model.RoomResponse;
import com.project.travixa.util.Images;
import com.project.travixa.util.UiUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Room cards with quantity steppers. Only one room type can be selected at a
 * time, because the backend booking request accepts a single room id.
 */
public class RoomAdapter extends RecyclerView.Adapter<RoomAdapter.ViewHolder> {

    public interface Listener {
        void onSelectionChanged();
    }

    private final List<RoomResponse> items = new ArrayList<>();
    private final Map<Long, Integer> quantities = new HashMap<>();
    private final Listener listener;
    private Long selectedRoomId;

    public RoomAdapter(Listener listener) {
        this.listener = listener;
    }

    public void submitList(List<RoomResponse> rooms) {
        items.clear();
        quantities.clear();
        selectedRoomId = null;
        if (rooms != null) {
            items.addAll(rooms);
        }
        notifyDataSetChanged();
        if (listener != null) {
            listener.onSelectionChanged();
        }
    }

    public RoomResponse getSelectedRoom() {
        if (selectedRoomId == null) {
            return null;
        }
        for (RoomResponse room : items) {
            if (room.getId() != null && room.getId().equals(selectedRoomId)) {
                return room;
            }
        }
        return null;
    }

    public int getSelectedQuantity() {
        RoomResponse room = getSelectedRoom();
        if (room == null) {
            return 0;
        }
        Integer quantity = quantities.get(room.getId());
        return quantity == null ? 0 : quantity;
    }

    public int getTotalRooms() {
        return items.size();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_room, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        RoomResponse room = items.get(position);
        int inventory = room.getTotalRooms() == null ? 0 : room.getTotalRooms();
        int quantity = quantityOf(room);
        boolean selected = room.getId() != null && room.getId().equals(selectedRoomId);

        holder.type.setText(UiUtils.safe(room.getRoomType(), "Room"));
        holder.description.setText(UiUtils.safe(room.getDescription(), ""));

        String bed = room.getBedConfiguration();
        if (bed == null || bed.trim().isEmpty()) {
            holder.bed.setVisibility(View.GONE);
        } else {
            holder.bed.setVisibility(View.VISIBLE);
            holder.bed.setText(holder.itemView.getContext()
                    .getString(R.string.room_bed_label, bed.trim()));
        }

        List<String> facilities = room.getFacilities();
        if (facilities == null || facilities.isEmpty()) {
            holder.facilities.setVisibility(View.GONE);
        } else {
            holder.facilities.setVisibility(View.VISIBLE);
            holder.facilities.setText(TextUtils.join(" · ", facilities));
        }

        holder.priceNote.setVisibility(room.isDemoPrice() ? View.VISIBLE : View.GONE);
        holder.price.setText(UiUtils.money(room.getPricePerNight()));
        holder.capacity.setText(room.getCapacity() == null
                ? "—"
                : "Sleeps " + room.getCapacity());
        holder.inventory.setText(inventory + " rooms in this category");
        holder.inventoryHint.setText("Up to " + inventory + " of this room type");
        holder.quantity.setText(String.valueOf(quantity));
        holder.badge.setVisibility(quantity > 0 ? View.VISIBLE : View.GONE);

        Images.loadCatalog(holder.image, room.getImageUrl(), room.getFirebaseStoragePath(),
                room.getFirebaseImageUrl(), room.getCatalogDataSource());

        int activeColor = ContextCompat.getColor(holder.itemView.getContext(), R.color.teal_600);
        int lineColor = ContextCompat.getColor(holder.itemView.getContext(), R.color.line);
        holder.card.setStrokeColor(selected ? activeColor : lineColor);
        holder.card.setStrokeWidth(selected
                ? dp(holder.itemView, 2)
                : dp(holder.itemView, 1));

        holder.minus.setEnabled(quantity > 0);
        holder.minus.setAlpha(quantity > 0 ? 1f : 0.35f);
        holder.plus.setEnabled(quantity < inventory);
        holder.plus.setAlpha(quantity < inventory ? 1f : 0.35f);

        holder.plus.setOnClickListener(view -> changeQuantity(room, quantity + 1));
        holder.minus.setOnClickListener(view -> changeQuantity(room, quantity - 1));
    }

    private void changeQuantity(RoomResponse room, int newQuantity) {
        int inventory = room.getTotalRooms() == null ? 0 : room.getTotalRooms();
        int clamped = Math.max(0, Math.min(newQuantity, inventory));
        if (room.getId() == null) {
            return;
        }
        if (clamped > 0) {
            if (selectedRoomId != null && !selectedRoomId.equals(room.getId())) {
                quantities.clear();
            }
            selectedRoomId = room.getId();
            quantities.put(room.getId(), clamped);
        } else {
            quantities.remove(room.getId());
            if (room.getId().equals(selectedRoomId)) {
                selectedRoomId = null;
            }
        }
        notifyDataSetChanged();
        if (listener != null) {
            listener.onSelectionChanged();
        }
    }

    private int quantityOf(RoomResponse room) {
        if (room.getId() == null) {
            return 0;
        }
        Integer quantity = quantities.get(room.getId());
        return quantity == null ? 0 : quantity;
    }

    private static int dp(View view, int value) {
        return Math.round(value * view.getResources().getDisplayMetrics().density);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final MaterialCardView card;
        final ImageView image;
        final TextView type;
        final TextView description;
        final TextView bed;
        final TextView facilities;
        final TextView price;
        final TextView priceNote;
        final TextView capacity;
        final TextView inventory;
        final TextView inventoryHint;
        final TextView quantity;
        final TextView badge;
        final ImageButton minus;
        final ImageButton plus;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            card = itemView.findViewById(R.id.roomCard);
            image = itemView.findViewById(R.id.roomImage);
            type = itemView.findViewById(R.id.roomType);
            description = itemView.findViewById(R.id.roomDescription);
            bed = itemView.findViewById(R.id.roomBed);
            facilities = itemView.findViewById(R.id.roomFacilities);
            price = itemView.findViewById(R.id.roomPrice);
            priceNote = itemView.findViewById(R.id.roomPriceNote);
            capacity = itemView.findViewById(R.id.roomCapacity);
            inventory = itemView.findViewById(R.id.roomInventory);
            inventoryHint = itemView.findViewById(R.id.roomInventoryHint);
            quantity = itemView.findViewById(R.id.roomQuantity);
            badge = itemView.findViewById(R.id.roomSelectedBadge);
            minus = itemView.findViewById(R.id.roomMinus);
            plus = itemView.findViewById(R.id.roomPlus);
        }
    }
}
