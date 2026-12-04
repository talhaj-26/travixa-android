package com.project.travixa.data.catalog;

import com.project.travixa.network.ResultCallback;
import com.project.travixa.network.TravixaRepository;
import com.project.travixa.network.model.AccommodationResponse;
import com.project.travixa.network.model.DestinationResponse;
import com.project.travixa.network.model.RoomResponse;

import java.util.List;

/** Adapts the existing Retrofit repository without duplicating HTTP/error handling. */
public final class TravixaCatalogBackend implements CatalogBackend {
    private final TravixaRepository repository;

    public TravixaCatalogBackend(TravixaRepository repository) {
        this.repository = repository;
    }

    @Override public void getDestinations(ResultCallback<List<DestinationResponse>> callback) {
        repository.getDestinations(callback);
    }

    @Override public void getDestination(long id, ResultCallback<DestinationResponse> callback) {
        repository.getDestination(id, callback);
    }

    @Override public void getAccommodations(Long destinationId,
            ResultCallback<List<AccommodationResponse>> callback) {
        if (destinationId == null) repository.getAccommodations(callback);
        else repository.getAccommodationsForDestination(destinationId, callback);
    }

    @Override public void getAccommodation(long id, ResultCallback<AccommodationResponse> callback) {
        repository.getAccommodation(id, callback);
    }

    @Override public void getRooms(long accommodationId,
            ResultCallback<List<RoomResponse>> callback) {
        repository.getRooms(accommodationId, callback);
    }
}
