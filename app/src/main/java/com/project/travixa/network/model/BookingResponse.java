package com.project.travixa.network.model;

import com.google.gson.annotations.SerializedName;

import java.math.BigDecimal;

/**
 * Booking response DTO. Mirrors the backend {@code BookingResponse}. The
 * server is authoritative for reference, price, subtotal and status.
 */
public class BookingResponse {

    @SerializedName("id")
    private Long id;

    @SerializedName("bookingReference")
    private String bookingReference;

    @SerializedName("customerId")
    private Long customerId;

    @SerializedName("customerName")
    private String customerName;

    @SerializedName("customerEmail")
    private String customerEmail;

    @SerializedName("roomId")
    private Long roomId;

    @SerializedName("roomType")
    private String roomType;

    @SerializedName("accommodationId")
    private Long accommodationId;

    @SerializedName("accommodationName")
    private String accommodationName;

    @SerializedName("checkInDate")
    private String checkInDate;

    @SerializedName("checkOutDate")
    private String checkOutDate;

    @SerializedName("guestCount")
    private Integer guestCount;

    @SerializedName("roomQuantity")
    private Integer roomQuantity;

    @SerializedName("pricePerNight")
    private BigDecimal pricePerNight;

    @SerializedName("totalNights")
    private Integer totalNights;

    @SerializedName("subtotal")
    private BigDecimal subtotal;

    @SerializedName("status")
    private String status;

    @SerializedName("createdAt")
    private String createdAt;

    @SerializedName("updatedAt")
    private String updatedAt;

    public Long getId() {
        return id;
    }

    public String getBookingReference() {
        return bookingReference;
    }

    public Long getCustomerId() {
        return customerId;
    }

    public String getCustomerName() {
        return customerName;
    }

    public String getCustomerEmail() {
        return customerEmail;
    }

    public Long getRoomId() {
        return roomId;
    }

    public String getRoomType() {
        return roomType;
    }

    public Long getAccommodationId() {
        return accommodationId;
    }

    public String getAccommodationName() {
        return accommodationName;
    }

    public String getCheckInDate() {
        return checkInDate;
    }

    public String getCheckOutDate() {
        return checkOutDate;
    }

    public Integer getGuestCount() {
        return guestCount;
    }

    public Integer getRoomQuantity() {
        return roomQuantity;
    }

    public BigDecimal getPricePerNight() {
        return pricePerNight;
    }

    public Integer getTotalNights() {
        return totalNights;
    }

    public BigDecimal getSubtotal() {
        return subtotal;
    }

    public String getStatus() {
        return status;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public String getUpdatedAt() {
        return updatedAt;
    }

    /** Convenience check: the backend marks a paid booking as CONFIRMED. */
    public boolean isConfirmed() {
        return "CONFIRMED".equalsIgnoreCase(status);
    }

    /** Convenience check: awaiting the demo payment. */
    public boolean isPendingPayment() {
        return "PENDING_PAYMENT".equalsIgnoreCase(status);
    }

    public boolean isCancelled() {
        return "CANCELLED".equalsIgnoreCase(status);
    }
}
