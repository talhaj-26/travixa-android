package com.project.travixa.network;

import com.project.travixa.network.model.AccommodationResponse;
import com.project.travixa.network.model.AuthResponse;
import com.project.travixa.network.model.BookingRequest;
import com.project.travixa.network.model.BookingResponse;
import com.project.travixa.network.model.DestinationResponse;
import com.project.travixa.network.model.LoginRequest;
import com.project.travixa.network.model.MessageResponse;
import com.project.travixa.network.model.PaymentResponse;
import com.project.travixa.network.model.RegisterRequest;
import com.project.travixa.network.model.RoomResponse;
import com.project.travixa.network.model.UserResponse;

import java.util.List;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.PATCH;
import retrofit2.http.POST;
import retrofit2.http.Path;


public interface ApiService {

    // ------------------------------------------------------------
    // Public read endpoints (no authentication required)
    // ------------------------------------------------------------

    @GET("destinations")
    Call<List<DestinationResponse>> getDestinations();

    @GET("destinations/{id}")
    Call<DestinationResponse> getDestination(@Path("id") long id);

    @GET("destinations/{destinationId}/accommodations")
    Call<List<AccommodationResponse>> getAccommodationsForDestination(
            @Path("destinationId") long destinationId);

    @GET("accommodations")
    Call<List<AccommodationResponse>> getAccommodations();

    @GET("accommodations/{id}")
    Call<AccommodationResponse> getAccommodation(@Path("id") long id);

    @GET("accommodations/{accommodationId}/rooms")
    Call<List<RoomResponse>> getRooms(@Path("accommodationId") long accommodationId);

    @GET("rooms/{id}")
    Call<RoomResponse> getRoom(@Path("id") long id);

    // ------------------------------------------------------------
    // Authentication endpoints
    // ------------------------------------------------------------

    @POST("auth/register")
    Call<UserResponse> register(@Body RegisterRequest request);

    @POST("auth/login")
    Call<AuthResponse> login(@Body LoginRequest request);

    @POST("auth/logout")
    Call<MessageResponse> logout();

    @GET("auth/me")
    Call<UserResponse> me();

    // ------------------------------------------------------------
    // Customer booking endpoints (CUSTOMER role required)
    // ------------------------------------------------------------

    @POST("bookings")
    Call<BookingResponse> createBooking(@Body BookingRequest request);

    @GET("bookings/my")
    Call<List<BookingResponse>> getMyBookings();

    @GET("bookings/{id}")
    Call<BookingResponse> getBooking(@Path("id") long id);

    @PATCH("bookings/{id}/cancel")
    Call<BookingResponse> cancelBooking(@Path("id") long bookingId);

    @POST("bookings/{id}/demo-payment")
    Call<PaymentResponse> createDemoPayment(@Path("id") long bookingId);

    @GET("bookings/{id}/invoice")
    Call<ResponseBody> downloadInvoice(@Path("id") long bookingId);
}

