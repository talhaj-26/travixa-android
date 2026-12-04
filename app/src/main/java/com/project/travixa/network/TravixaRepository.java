package com.project.travixa.network;

import android.content.Context;

import com.project.travixa.BuildConfig;
import com.project.travixa.network.model.AccommodationResponse;
import com.project.travixa.network.model.BookingRequest;
import com.project.travixa.network.model.BookingResponse;
import com.project.travixa.network.model.DestinationResponse;
import com.project.travixa.network.model.PaymentResponse;
import com.project.travixa.network.model.RoomResponse;
import com.project.travixa.util.AndroidMainThread;
import com.project.travixa.util.MainThread;

import java.util.List;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public final class TravixaRepository {

    /** Callback for invoice downloads (PDF bytes plus server filename). */
    public interface InvoiceCallback {
        void onSuccess(byte[] pdf, String filename);

        void onFailure(ApiFailure failure);
    }

    private static volatile TravixaRepository instance;

    private final ApiService apiService;
    private final MainThread mainThread;
    private final Context context;

    public TravixaRepository(ApiService apiService, MainThread mainThread) {
        this(apiService, mainThread, null);
    }

    public TravixaRepository(ApiService apiService, MainThread mainThread, Context context) {
        this.apiService = apiService;
        this.mainThread = mainThread;
        this.context = context == null ? null : context.getApplicationContext();
    }

    public static TravixaRepository get(Context context) {
        if (instance == null) {
            synchronized (TravixaRepository.class) {
                if (instance == null) {
                    instance = new TravixaRepository(
                            RetrofitClient.getInstance(context).create(ApiService.class),
                            new AndroidMainThread(),
                            context);
                }
            }
        }
        return instance;
    }

    // ------------------------------------------------------------------
    // Public discovery
    // ------------------------------------------------------------------

    public void getDestinations(ResultCallback<List<DestinationResponse>> callback) {
        enqueue(apiService.getDestinations(), callback);
    }

    public void getDestination(long id, ResultCallback<DestinationResponse> callback) {
        enqueue(apiService.getDestination(id), callback);
    }

    public void getAccommodationsForDestination(long destinationId,
                                                ResultCallback<List<AccommodationResponse>> callback) {
        enqueue(apiService.getAccommodationsForDestination(destinationId), callback);
    }

    public void getAccommodations(ResultCallback<List<AccommodationResponse>> callback) {
        enqueue(apiService.getAccommodations(), callback);
    }

    public void getAccommodation(long id, ResultCallback<AccommodationResponse> callback) {
        enqueue(apiService.getAccommodation(id), callback);
    }

    public void getRooms(long accommodationId, ResultCallback<List<RoomResponse>> callback) {
        enqueue(apiService.getRooms(accommodationId), callback);
    }

    // ------------------------------------------------------------------
    // Customer bookings
    // ------------------------------------------------------------------

    public void createBooking(BookingRequest request, ResultCallback<BookingResponse> callback) {
        enqueue(apiService.createBooking(request), callback);
    }

    public void getMyBookings(ResultCallback<List<BookingResponse>> callback) {
        enqueue(apiService.getMyBookings(), callback);
    }

    public void getBooking(long bookingId, ResultCallback<BookingResponse> callback) {
        enqueue(apiService.getBooking(bookingId), callback);
    }

    public void cancelBooking(long bookingId, ResultCallback<BookingResponse> callback) {
        enqueue(apiService.cancelBooking(bookingId), callback);
    }

    public void createDemoPayment(long bookingId, ResultCallback<PaymentResponse> callback) {
        enqueue(apiService.createDemoPayment(bookingId), callback);
    }


    public void downloadInvoice(long bookingId, InvoiceCallback callback) {
        apiService.downloadInvoice(bookingId).enqueue(new Callback<ResponseBody>() {
            @Override
            public void onResponse(Call<ResponseBody> call, Response<ResponseBody> response) {
                if (!response.isSuccessful()) {
                    deliver(() -> callback.onFailure(ApiErrorParser.parse(response)));
                    return;
                }
                ResponseBody body = response.body();
                if (body == null) {
                    deliver(() -> callback.onFailure(new ApiFailure(
                            response.code(), "The invoice response was empty.")));
                    return;
                }
                String filename = parseFilename(response);
                try {
                    byte[] bytes = body.bytes();
                    deliver(() -> callback.onSuccess(bytes, filename));
                } catch (Exception exception) {
                    deliver(() -> callback.onFailure(
                            new ApiFailure(0, "The invoice could not be downloaded. Please try again.")));
                } finally {
                    body.close();
                }
            }

            @Override
            public void onFailure(Call<ResponseBody> call, Throwable throwable) {
                ApiFailure failure = networkFailure(throwable);
                deliver(() -> callback.onFailure(failure));
            }
        });
    }

    // ------------------------------------------------------------------
    // Internals
    // ------------------------------------------------------------------

    private <T> void enqueue(Call<T> call, ResultCallback<T> callback) {
        call.enqueue(new Callback<T>() {
            @Override
            public void onResponse(Call<T> call, Response<T> response) {
                if (response.isSuccessful()) {
                    T body = response.body();
                    if (body == null) {
                        deliver(() -> callback.onFailure(new ApiFailure(
                                response.code(), "The server returned an empty response.")));
                    } else {
                        deliver(() -> callback.onSuccess(body));
                    }
                } else {
                    ApiFailure failure = ApiErrorParser.parse(response);
                    deliver(() -> callback.onFailure(failure));
                }
            }

            @Override
            public void onFailure(Call<T> call, Throwable throwable) {
                ApiFailure failure = networkFailure(throwable);
                deliver(() -> callback.onFailure(failure));
            }
        });
    }

    private void deliver(Runnable action) {
        mainThread.post(action);
    }

    private ApiFailure networkFailure(Throwable throwable) {
        NetworkDiagnostics.logFailure(context, throwable);
        return ApiErrorParser.network(throwable,
                NetworkDiagnostics.hasActiveNetwork(context),
                BuildConfig.NETWORK_DIAGNOSTICS_ENABLED);
    }

    private static String parseFilename(Response<?> response) {
        String disposition = response.headers().get("Content-Disposition");
        if (disposition != null) {
            String[] parts = disposition.split(";");
            for (String part : parts) {
                String trimmed = part.trim();
                if (trimmed.toLowerCase(java.util.Locale.ROOT).startsWith("filename=")) {
                    String name = trimmed.substring("filename=".length()).trim();
                    if (name.startsWith("\"") && name.endsWith("\"") && name.length() > 1) {
                        name = name.substring(1, name.length() - 1);
                    }
                    name = name.replace("\\", "").replace("/", "").replace(":", "");
                    if (!name.isEmpty()) {
                        return name;
                    }
                }
            }
        }
        return null;
    }
}

