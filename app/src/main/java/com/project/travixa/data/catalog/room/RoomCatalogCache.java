package com.project.travixa.data.catalog.room;

import com.project.travixa.data.catalog.CatalogCache;
import com.project.travixa.network.model.AccommodationResponse;
import com.project.travixa.network.model.DestinationResponse;
import com.project.travixa.network.model.RoomResponse;
import com.project.travixa.util.MainThread;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Room-backed public catalogue cache. All DAO access stays off the main thread. */
public final class RoomCatalogCache implements CatalogCache {
    private final PublicCatalogDao dao;
    private final MainThread mainThread;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    public RoomCatalogCache(PublicCatalogDao dao, MainThread mainThread) {
        this.dao = dao;
        this.mainThread = mainThread;
    }

    @Override public void saveDestinations(List<DestinationResponse> data, Runnable complete) {
        executor.execute(() -> {
            try {
                List<DestinationEntity> rows = new ArrayList<>();
                if (data != null) for (DestinationResponse item : data) {
                    if (item != null && item.getId() != null) rows.add(toEntity(item));
                }
                dao.putDestinations(rows);
            } catch (RuntimeException ignored) {
                // A cache write must not turn valid remote content into an error.
            }
            finish(complete);
        });
    }

    @Override public void getDestinations(ReadCallback<List<DestinationResponse>> callback) {
        executor.execute(() -> {
            List<DestinationResponse> result = new ArrayList<>();
            try { for (DestinationEntity row : dao.destinations()) result.add(toModel(row)); }
            catch (RuntimeException ignored) { }
            deliver(() -> callback.onResult(result));
        });
    }

    @Override public void getDestination(long id, ReadCallback<DestinationResponse> callback) {
        executor.execute(() -> {
            DestinationResponse result = null;
            try {
                DestinationEntity row = dao.destination(id);
                if (row != null) result = toModel(row);
            } catch (RuntimeException ignored) { }
            DestinationResponse value = result;
            deliver(() -> callback.onResult(value));
        });
    }

    @Override public void saveAccommodations(List<AccommodationResponse> data, Runnable complete) {
        executor.execute(() -> {
            try {
                List<AccommodationEntity> rows = new ArrayList<>();
                if (data != null) for (AccommodationResponse item : data) {
                    if (item != null && item.getId() != null && item.getDestinationId() != null) {
                        rows.add(toEntity(item));
                    }
                }
                dao.putAccommodations(rows);
            } catch (RuntimeException ignored) { }
            finish(complete);
        });
    }

    @Override public void getAccommodations(Long destinationId,
            ReadCallback<List<AccommodationResponse>> callback) {
        executor.execute(() -> {
            List<AccommodationResponse> result = new ArrayList<>();
            try {
                List<AccommodationEntity> rows = destinationId == null
                        ? dao.accommodations() : dao.accommodationsForDestination(destinationId);
                for (AccommodationEntity row : rows) result.add(toModel(row));
            } catch (RuntimeException ignored) { }
            deliver(() -> callback.onResult(result));
        });
    }

    @Override public void getAccommodation(long id, ReadCallback<AccommodationResponse> callback) {
        executor.execute(() -> {
            AccommodationResponse result = null;
            try {
                AccommodationEntity row = dao.accommodation(id);
                if (row != null) result = toModel(row);
            } catch (RuntimeException ignored) { }
            AccommodationResponse value = result;
            deliver(() -> callback.onResult(value));
        });
    }

    @Override public void saveRooms(List<RoomResponse> data, Runnable complete) {
        executor.execute(() -> {
            try {
                List<RoomEntity> rows = new ArrayList<>();
                if (data != null) for (RoomResponse item : data) {
                    if (item != null && item.getId() != null && item.getAccommodationId() != null) {
                        rows.add(toEntity(item));
                    }
                }
                dao.putRooms(rows);
            } catch (RuntimeException ignored) { }
            finish(complete);
        });
    }

    @Override public void getRooms(long accommodationId, ReadCallback<List<RoomResponse>> callback) {
        executor.execute(() -> {
            List<RoomResponse> result = new ArrayList<>();
            try { for (RoomEntity row : dao.roomsForAccommodation(accommodationId)) result.add(toModel(row)); }
            catch (RuntimeException ignored) { }
            deliver(() -> callback.onResult(result));
        });
    }

    private void finish(Runnable complete) {
        if (complete != null) deliver(complete);
    }

    private void deliver(Runnable action) { mainThread.post(action); }

    private static DestinationEntity toEntity(DestinationResponse item) {
        DestinationEntity row = new DestinationEntity();
        row.id = item.getId(); row.name = item.getName(); row.city = item.getCity();
        row.country = item.getCountry(); row.description = item.getDescription();
        row.imageUrl = item.getImageUrl(); row.firebaseStoragePath = item.getFirebaseStoragePath();
        row.firebaseImageUrl = item.getFirebaseImageUrl();
        row.createdAt = item.getCreatedAt(); row.updatedAt = item.getUpdatedAt();
        return row;
    }

    private static DestinationResponse toModel(DestinationEntity row) {
        DestinationResponse item = new DestinationResponse();
        item.setId(row.id); item.setName(row.name); item.setCity(row.city); item.setCountry(row.country);
        item.setDescription(row.description); item.setImageUrl(row.imageUrl);
        item.setFirebaseStoragePath(row.firebaseStoragePath); item.setFirebaseImageUrl(row.firebaseImageUrl);
        item.setCreatedAt(row.createdAt);
        item.setUpdatedAt(row.updatedAt);
        return item;
    }

    private static AccommodationEntity toEntity(AccommodationResponse item) {
        AccommodationEntity row = new AccommodationEntity();
        row.id = item.getId(); row.destinationId = item.getDestinationId();
        row.destinationName = item.getDestinationName(); row.destinationCity = item.getDestinationCity();
        row.name = item.getName(); row.type = item.getType(); row.address = item.getAddress();
        row.description = item.getDescription(); row.imageUrl = item.getImageUrl();
        row.firebaseStoragePath = item.getFirebaseStoragePath(); row.firebaseImageUrl = item.getFirebaseImageUrl();
        row.contactNumber = item.getContactNumber();
        row.active = item.isActive(); row.createdAt = item.getCreatedAt(); row.updatedAt = item.getUpdatedAt();
        return row;
    }

    private static AccommodationResponse toModel(AccommodationEntity row) {
        AccommodationResponse item = new AccommodationResponse();
        item.setId(row.id); item.setDestinationId(row.destinationId); item.setDestinationName(row.destinationName);
        item.setDestinationCity(row.destinationCity); item.setName(row.name); item.setType(row.type);
        item.setAddress(row.address); item.setDescription(row.description); item.setImageUrl(row.imageUrl);
        item.setFirebaseStoragePath(row.firebaseStoragePath); item.setFirebaseImageUrl(row.firebaseImageUrl);
        item.setContactNumber(row.contactNumber);
        item.setActive(row.active); item.setCreatedAt(row.createdAt); item.setUpdatedAt(row.updatedAt);
        return item;
    }

    private static RoomEntity toEntity(RoomResponse item) {
        RoomEntity row = new RoomEntity();
        row.id = item.getId(); row.accommodationId = item.getAccommodationId();
        row.accommodationName = item.getAccommodationName(); row.roomType = item.getRoomType();
        row.description = item.getDescription();
        row.pricePerNight = item.getPricePerNight() == null ? null : item.getPricePerNight().toPlainString();
        row.capacity = item.getCapacity(); row.totalRooms = item.getTotalRooms(); row.imageUrl = item.getImageUrl();
        row.firebaseStoragePath = item.getFirebaseStoragePath(); row.firebaseImageUrl = item.getFirebaseImageUrl();
        row.active = item.isActive();
        row.createdAt = item.getCreatedAt(); row.updatedAt = item.getUpdatedAt();
        return row;
    }

    private static RoomResponse toModel(RoomEntity row) {
        RoomResponse item = new RoomResponse();
        item.setId(row.id); item.setAccommodationId(row.accommodationId);
        item.setAccommodationName(row.accommodationName); item.setRoomType(row.roomType);
        item.setDescription(row.description);
        try { item.setPricePerNight(row.pricePerNight == null ? null : new BigDecimal(row.pricePerNight)); }
        catch (NumberFormatException ignored) { item.setPricePerNight(null); }
        item.setCapacity(row.capacity); item.setTotalRooms(row.totalRooms); item.setImageUrl(row.imageUrl);
        item.setFirebaseStoragePath(row.firebaseStoragePath); item.setFirebaseImageUrl(row.firebaseImageUrl);
        item.setActive(row.active);
        item.setCreatedAt(row.createdAt); item.setUpdatedAt(row.updatedAt);
        return item;
    }
}
