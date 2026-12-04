package com.project.travixa.data.catalog;

import com.project.travixa.network.ApiFailure;
import com.project.travixa.network.ResultCallback;
import com.project.travixa.network.model.AccommodationResponse;
import com.project.travixa.network.model.DestinationResponse;
import com.project.travixa.network.model.RoomResponse;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

public class CatalogRepositoryTest {

    @Test
    public void emptyBackendResponseIsSuccessfulAndStillEnrichesFromFirebase() {
        FakeBackend backend = new FakeBackend();
        FakeBackup backup = new FakeBackup();
        FakeCache cache = new FakeCache();
        Capture<List<DestinationResponse>> capture = new Capture<>();

        new CatalogRepository(backend, backup, cache).getDestinations(capture);

        assertNull(capture.failure);
        assertEquals(Collections.emptyList(), capture.data);
        assertEquals(CatalogDataSource.LIVE_BACKEND, capture.source);
        assertEquals(1, backup.destinationReads);
        assertEquals(1, cache.destinationWrites);
    }

    @Test
    public void networkFailureUsesFirebaseAndCachesBackup() {
        FakeBackend backend = new FakeBackend();
        backend.failure = new ApiFailure(0, "offline");
        FakeBackup backup = new FakeBackup();
        backup.destinations = Collections.singletonList(destination(12L));
        FakeCache cache = new FakeCache();
        Capture<List<DestinationResponse>> capture = new Capture<>();

        new CatalogRepository(backend, backup, cache).getDestinations(capture);

        assertNull(capture.failure);
        assertEquals(CatalogDataSource.FIREBASE_BACKUP, capture.source);
        assertEquals(12L, capture.data.get(0).getId().longValue());
        assertEquals(1, backup.destinationReads);
        assertEquals(1, cache.destinationWrites);
    }

    @Test
    public void serverFailureUsesFirebase() {
        FakeBackend backend = new FakeBackend();
        backend.failure = new ApiFailure(503, "server down");
        FakeBackup backup = new FakeBackup();
        backup.destinations = Collections.singletonList(destination(5L));
        Capture<List<DestinationResponse>> capture = new Capture<>();

        new CatalogRepository(backend, backup, new FakeCache()).getDestinations(capture);

        assertEquals(CatalogDataSource.FIREBASE_BACKUP, capture.source);
        assertEquals(1, backup.destinationReads);
    }

    @Test
    public void clientErrorsNeverUseFirebase() {
        for (int status : new int[]{400, 401, 403, 409, 422}) {
            FakeBackend backend = new FakeBackend();
            backend.failure = new ApiFailure(status, "client error");
            FakeBackup backup = new FakeBackup();
            Capture<List<DestinationResponse>> capture = new Capture<>();

            new CatalogRepository(backend, backup, new FakeCache()).getDestinations(capture);

            assertNotNull("expected failure for HTTP " + status, capture.failure);
            assertEquals(status, capture.failure.status);
            assertEquals(0, backup.destinationReads);
        }
    }

    @Test
    public void notFoundUsesFirebaseForFirestoreOnlyRecords() {
        FakeBackend backend = new FakeBackend();
        backend.failure = new ApiFailure(404, "not found");
        FakeBackup backup = new FakeBackup();
        backup.destinations = Collections.singletonList(destination(101L));
        Capture<List<DestinationResponse>> capture = new Capture<>();

        new CatalogRepository(backend, backup, new FakeCache()).getDestinations(capture);

        assertNull(capture.failure);
        assertEquals(CatalogDataSource.FIREBASE_BACKUP, capture.source);
        assertEquals(101L, capture.data.get(0).getId().longValue());
        assertEquals(1, backup.destinationReads);
    }

    @Test
    public void firebaseFailureReturnsRoomCache() {
        FakeBackend backend = new FakeBackend();
        backend.failure = new ApiFailure(0, "offline");
        FakeBackup backup = new FakeBackup();
        backup.failure = new ApiFailure(0, "firebase offline");
        FakeCache cache = new FakeCache();
        cache.cached = Collections.singletonList(destination(77L));
        Capture<List<DestinationResponse>> capture = new Capture<>();

        new CatalogRepository(backend, backup, cache).getDestinations(capture);

        assertNull(capture.failure);
        assertEquals(CatalogDataSource.LOCAL_CACHE, capture.source);
        assertEquals(77L, capture.data.get(0).getId().longValue());
    }

    @Test
    public void allSourcesUnavailableWithoutCacheReturnsFailure() {
        FakeBackend backend = new FakeBackend();
        backend.failure = new ApiFailure(0, "offline");
        FakeBackup backup = new FakeBackup();
        backup.failure = new ApiFailure(0, "firebase offline");
        Capture<List<DestinationResponse>> capture = new Capture<>();

        new CatalogRepository(backend, backup, new FakeCache()).getDestinations(capture);

        assertNotNull(capture.failure);
        assertEquals(0, capture.failure.status);
        assertNull(capture.data);
    }

    @Test
    public void duplicateIdsAreShownOnce() {
        FakeBackend backend = new FakeBackend();
        backend.destinations = Arrays.asList(destination(9L), destination(9L), destination(10L));
        Capture<List<DestinationResponse>> capture = new Capture<>();

        new CatalogRepository(backend, new FakeBackup(), new FakeCache()).getDestinations(capture);

        assertEquals(2, capture.data.size());
        assertEquals(Long.valueOf(9L), capture.data.get(0).getId());
        assertEquals(Long.valueOf(10L), capture.data.get(1).getId());
    }

    private static DestinationResponse destination(long id) {
        DestinationResponse item = new DestinationResponse();
        item.setId(id);
        item.setName("Destination " + id);
        return item;
    }

    private static final class Capture<T> implements CatalogResultCallback<T> {
        T data;
        ApiFailure failure;
        CatalogDataSource source;
        @Override public void onSuccess(T data, CatalogDataSource source) {
            this.data = data;
            this.source = source;
        }
        @Override public void onFailure(ApiFailure failure) { this.failure = failure; }
    }

    private static final class FakeBackend implements CatalogBackend {
        ApiFailure failure;
        List<DestinationResponse> destinations = Collections.emptyList();
        @Override public void getDestinations(ResultCallback<List<DestinationResponse>> callback) {
            if (failure != null) callback.onFailure(failure); else callback.onSuccess(destinations);
        }
        @Override public void getDestination(long id, ResultCallback<DestinationResponse> callback) { unused(callback); }
        @Override public void getAccommodations(Long id, ResultCallback<List<AccommodationResponse>> callback) { unused(callback); }
        @Override public void getAccommodation(long id, ResultCallback<AccommodationResponse> callback) { unused(callback); }
        @Override public void getRooms(long id, ResultCallback<List<RoomResponse>> callback) { unused(callback); }
    }

    private static final class FakeBackup implements CatalogBackup {
        ApiFailure failure;
        int destinationReads;
        List<DestinationResponse> destinations = Collections.emptyList();
        @Override public void getDestinations(ResultCallback<List<DestinationResponse>> callback) {
            destinationReads++;
            if (failure != null) callback.onFailure(failure); else callback.onSuccess(destinations);
        }
        @Override public void getDestination(long id, ResultCallback<DestinationResponse> callback) { unused(callback); }
        @Override public void getAccommodations(Long id, ResultCallback<List<AccommodationResponse>> callback) { unused(callback); }
        @Override public void getAccommodation(long id, ResultCallback<AccommodationResponse> callback) { unused(callback); }
        @Override public void getRooms(long id, ResultCallback<List<RoomResponse>> callback) { unused(callback); }
    }

    private static final class FakeCache implements CatalogCache {
        int destinationWrites;
        List<DestinationResponse> cached = Collections.emptyList();
        @Override public void saveDestinations(List<DestinationResponse> data, Runnable complete) {
            destinationWrites++;
            cached = data;
            complete.run();
        }
        @Override public void getDestinations(ReadCallback<List<DestinationResponse>> callback) { callback.onResult(cached); }
        @Override public void getDestination(long id, ReadCallback<DestinationResponse> callback) { callback.onResult(null); }
        @Override public void saveAccommodations(List<AccommodationResponse> data, Runnable complete) { complete.run(); }
        @Override public void getAccommodations(Long destinationId, ReadCallback<List<AccommodationResponse>> callback) { callback.onResult(Collections.emptyList()); }
        @Override public void getAccommodation(long id, ReadCallback<AccommodationResponse> callback) { callback.onResult(null); }
        @Override public void saveRooms(List<RoomResponse> data, Runnable complete) { complete.run(); }
        @Override public void getRooms(long id, ReadCallback<List<RoomResponse>> callback) { callback.onResult(Collections.emptyList()); }
    }

    private static <T> void unused(ResultCallback<T> callback) {
        callback.onFailure(new ApiFailure(404, "not used by this test"));
    }
}
