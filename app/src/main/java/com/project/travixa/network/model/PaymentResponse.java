package com.project.travixa.network.model;

import com.google.gson.annotations.SerializedName;

import java.math.BigDecimal;

/**
 * Demo payment response DTO. Mirrors the backend {@code PaymentResponse}.
 */
public class PaymentResponse {

    @SerializedName("id")
    private Long id;

    @SerializedName("transactionReference")
    private String transactionReference;

    @SerializedName("bookingId")
    private Long bookingId;

    @SerializedName("bookingReference")
    private String bookingReference;

    @SerializedName("customerId")
    private Long customerId;

    @SerializedName("customerName")
    private String customerName;

    @SerializedName("customerEmail")
    private String customerEmail;

    @SerializedName("amount")
    private BigDecimal amount;

    @SerializedName("currency")
    private String currency;

    @SerializedName("paymentMethod")
    private String paymentMethod;

    @SerializedName("status")
    private String status;

    @SerializedName("paidAt")
    private String paidAt;

    @SerializedName("createdAt")
    private String createdAt;

    public Long getId() {
        return id;
    }

    public String getTransactionReference() {
        return transactionReference;
    }

    public Long getBookingId() {
        return bookingId;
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

    public BigDecimal getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public String getStatus() {
        return status;
    }

    public String getPaidAt() {
        return paidAt;
    }

    public String getCreatedAt() {
        return createdAt;
    }
}
