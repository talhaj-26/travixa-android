package com.project.travixa.ui.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.project.travixa.R;
import com.project.travixa.network.model.BookingResponse;
import com.project.travixa.util.UiUtils;

import java.util.ArrayList;
import java.util.List;

/** Booking history cards used by My Trips and Bookings. */
public class BookingAdapter extends RecyclerView.Adapter<BookingAdapter.ViewHolder> {

    public interface Listener {
        void onBookingClick(BookingResponse booking);
    }

    private final List<BookingResponse> items = new ArrayList<>();
    private final Listener listener;

    public BookingAdapter(Listener listener) {
        this.listener = listener;
    }

    public void submitList(List<BookingResponse> bookings) {
        items.clear();
        if (bookings != null) {
            items.addAll(bookings);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_booking, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        BookingResponse booking = items.get(position);
        holder.reference.setText(UiUtils.safe(booking.getBookingReference(), "—"));
        UiUtils.styleBookingStatus(holder.status, booking);
        holder.accommodation.setText(UiUtils.safe(booking.getAccommodationName(), "Stay"));
        holder.roomType.setText(UiUtils.safe(booking.getRoomType(), ""));
        holder.dates.setText(UiUtils.date(booking.getCheckInDate())
                + "  →  " + UiUtils.date(booking.getCheckOutDate()));
        holder.amount.setText(UiUtils.money(booking.getSubtotal()));

        int guests = booking.getGuestCount() == null ? 0 : booking.getGuestCount();
        int rooms = booking.getRoomQuantity() == null ? 0 : booking.getRoomQuantity();
        holder.meta.setText(guests + " guest" + (guests == 1 ? "" : "s")
                + " · " + rooms + " room" + (rooms == 1 ? "" : "s"));

        holder.itemView.setOnClickListener(view -> {
            if (listener != null) {
                listener.onBookingClick(booking);
            }
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView reference;
        final TextView status;
        final TextView accommodation;
        final TextView roomType;
        final TextView dates;
        final TextView amount;
        final TextView meta;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            reference = itemView.findViewById(R.id.bookingReference);
            status = itemView.findViewById(R.id.bookingStatus);
            accommodation = itemView.findViewById(R.id.bookingAccommodation);
            roomType = itemView.findViewById(R.id.bookingRoomType);
            dates = itemView.findViewById(R.id.bookingDates);
            amount = itemView.findViewById(R.id.bookingAmount);
            meta = itemView.findViewById(R.id.bookingMeta);
        }
    }
}
