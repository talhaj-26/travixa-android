package com.project.travixa.data.catalog;

import com.project.travixa.network.ResultCallback;
import com.project.travixa.network.model.AccommodationResponse;
import com.project.travixa.network.model.DestinationResponse;
import com.project.travixa.network.model.RoomResponse;

import java.util.List;

/** REST-only public catalogue operations; transactional API calls stay in TravixaRepository. */
public interface CatalogBackend {
    void getDestinations(ResultCallback<List<DestinationResponse>> callback);
    void getDestination(long id, ResultCallback<DestinationResponse> callback);
    void getAccommodations(Long destinationId, ResultCallback<List<AccommodationResponse>> callback);
    void getAccommodation(long id, ResultCallback<AccommodationResponse> callback);
    void getRooms(long accommodationId, ResultCallback<List<RoomResponse>> callback);
}
