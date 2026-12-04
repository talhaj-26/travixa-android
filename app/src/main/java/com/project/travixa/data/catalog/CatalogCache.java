package com.project.travixa.data.catalog;

import com.project.travixa.network.model.AccommodationResponse;
import com.project.travixa.network.model.DestinationResponse;
import com.project.travixa.network.model.RoomResponse;

import java.util.List;

/** Asynchronous cache contract for public catalogue data only. */
public interface CatalogCache {
    interface ReadCallback<T> { void onResult(T data); }

    void saveDestinations(List<DestinationResponse> data, Runnable complete);
    void getDestinations(ReadCallback<List<DestinationResponse>> callback);
    void getDestination(long id, ReadCallback<DestinationResponse> callback);
    void saveAccommodations(List<AccommodationResponse> data, Runnable complete);
    void getAccommodations(Long destinationId, ReadCallback<List<AccommodationResponse>> callback);
    void getAccommodation(long id, ReadCallback<AccommodationResponse> callback);
    void saveRooms(List<RoomResponse> data, Runnable complete);
    void getRooms(long accommodationId, ReadCallback<List<RoomResponse>> callback);
}
