package com.project.travixa.network.model;

import com.google.gson.annotations.SerializedName;

/**
 * Booking request DTO. Mirrors the backend {@code BookingRequest} exactly:
 * only the room, dates, guest count and room quantity are accepted. Price,
 * totals, status, reference and customer are derived by the server.
 */
public class BookingRequest {

    @SerializedName("roomId")
    private final long roomId;

    @SerializedName("checkInDate")
    private final String checkInDate;

    @SerializedName("checkOutDate")
    private final String checkOutDate;

    @SerializedName("guestCount")
    private final int guestCount;

    @SerializedName("roomQuantity")
    private final int roomQuantity;

    public BookingRequest(long roomId, String checkInDate, String checkOutDate,
                          int guestCount, int roomQuantity) {
        this.roomId = roomId;
        this.checkInDate = checkInDate;
        this.checkOutDate = checkOutDate;
        this.guestCount = guestCount;
        this.roomQuantity = roomQuantity;
    }

    public long getRoomId() {
        return roomId;
    }

    public String getCheckInDate() {
        return checkInDate;
    }

    public String getCheckOutDate() {
        return checkOutDate;
    }

    public int getGuestCount() {
        return guestCount;
    }

    public int getRoomQuantity() {
        return roomQuantity;
    }
}
