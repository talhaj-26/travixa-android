package com.project.travixa.data.catalog;

import android.content.Context;

import com.project.travixa.data.catalog.room.PublicCatalogDatabase;
import com.project.travixa.data.catalog.room.RoomCatalogCache;
import com.project.travixa.network.ApiFailure;
import com.project.travixa.network.ResultCallback;
import com.project.travixa.network.TravixaRepository;
import com.project.travixa.network.model.AccommodationResponse;
import com.project.travixa.network.model.DestinationResponse;
import com.project.travixa.network.model.RoomResponse;
import com.project.travixa.util.AndroidMainThread;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/** Backend-first, public-only catalog flow with Firestore and Room fallbacks. */
public final class CatalogRepository {
    private static volatile CatalogRepository instance;

    private final CatalogBackend backend;
    private final CatalogBackup firebase;
    private final CatalogCache cache;

    public CatalogRepository(CatalogBackend backend, CatalogBackup firebase, CatalogCache cache) {
        this.backend = backend;
        this.firebase = firebase;
        this.cache = cache;
    }

    public static CatalogRepository get(Context context) {
        if (instance == null) {
            synchronized (CatalogRepository.class) {
                if (instance == null) {
                    Context app = context.getApplicationContext();
                    instance = new CatalogRepository(
                            new TravixaCatalogBackend(TravixaRepository.get(app)),
                            new FirebaseCatalogSource(),
                            new RoomCatalogCache(
                                    PublicCatalogDatabase.get(app).publicCatalogDao(),
                                    new AndroidMainThread()));
                }
            }
        }
        return instance;
    }

    public void getDestinations(CatalogResultCallback<List<DestinationResponse>> callback) {
        loadEnriched(cb -> backend.getDestinations(cb), cb -> firebase.getDestinations(cb),
                cacheCallback -> cache.getDestinations(cacheCallback),
                (data, done) -> cache.saveDestinations(data, done),
                CatalogRepository::uniqueDestinations, data -> data != null && !data.isEmpty(),
                CatalogRepository::markDestinations,
                CatalogRepository::mergeDestinations, callback);
    }

    public void getDestination(long id, CatalogResultCallback<DestinationResponse> callback) {
        loadEnriched(cb -> backend.getDestination(id, cb), cb -> firebase.getDestination(id, cb),
                cacheCallback -> cache.getDestination(id, cacheCallback),
                (data, done) -> cache.saveDestinations(singleton(data), done),
                data -> data, data -> data != null, CatalogRepository::markDestination,
                CatalogRepository::mergeDestination, callback);
    }

    public void getAccommodations(CatalogResultCallback<List<AccommodationResponse>> callback) {
        getAccommodations(null, callback);
    }

    public void getAccommodationsForDestination(long destinationId,
            CatalogResultCallback<List<AccommodationResponse>> callback) {
        getAccommodations(destinationId, callback);
    }

    private void getAccommodations(Long destinationId,
            CatalogResultCallback<List<AccommodationResponse>> callback) {
        loadEnriched(cb -> backend.getAccommodations(destinationId, cb),
                cb -> firebase.getAccommodations(destinationId, cb),
                cacheCallback -> cache.getAccommodations(destinationId, cacheCallback),
                (data, done) -> cache.saveAccommodations(data, done),
                CatalogRepository::uniqueAccommodations, data -> data != null && !data.isEmpty(),
                CatalogRepository::markAccommodations,
                CatalogRepository::mergeAccommodations, callback);
    }

    public void getAccommodation(long id, CatalogResultCallback<AccommodationResponse> callback) {
        loadEnriched(cb -> backend.getAccommodation(id, cb), cb -> firebase.getAccommodation(id, cb),
                cacheCallback -> cache.getAccommodation(id, cacheCallback),
                (data, done) -> cache.saveAccommodations(singleton(data), done),
                data -> data, data -> data != null, CatalogRepository::markAccommodation,
                CatalogRepository::mergeAccommodation, callback);
    }

    public void getRooms(long accommodationId, CatalogResultCallback<List<RoomResponse>> callback) {
        loadEnriched(cb -> backend.getRooms(accommodationId, cb), cb -> firebase.getRooms(accommodationId, cb),
                cacheCallback -> cache.getRooms(accommodationId, cacheCallback),
                (data, done) -> cache.saveRooms(data, done),
                CatalogRepository::uniqueRooms, data -> data != null && !data.isEmpty(),
                CatalogRepository::markRooms,
                CatalogRepository::mergeRooms, callback);
    }

    /**
     * Loads the backend catalogue and, when the backend answers, enriches it
     * with the Firestore backup so that fields the legacy backend does not
     * expose (facilities, bed configuration, demo flags, division) and
     * Firestore-only records are still visible. The backend remains the
     * primary source; if it is unavailable the normal Firebase/local-cache
     * fallback is used.
     */
    private <T> void loadEnriched(BackendRead<T> primary, BackupRead<T> backup,
            CacheRead<T> localRead, Persist<T> persist, Normalize<T> normalize,
            HasData<T> hasData, MarkSource<T> mark, Merge<T> merge,
            CatalogResultCallback<T> output) {
        primary.read(new ResultCallback<T>() {
            @Override public void onSuccess(T raw) {
                T primaryData = normalize.apply(raw);
                backup.read(new ResultCallback<T>() {
                    @Override public void onSuccess(T rawBackup) {
                        T merged = normalize.apply(merge.apply(primaryData, rawBackup));
                        mark.apply(merged, CatalogDataSource.LIVE_BACKEND);
                        persist.save(merged,
                                () -> output.onSuccess(merged, CatalogDataSource.LIVE_BACKEND));
                    }

                    @Override public void onFailure(ApiFailure ignoredBackupFailure) {
                        mark.apply(primaryData, CatalogDataSource.LIVE_BACKEND);
                        persist.save(primaryData,
                                () -> output.onSuccess(primaryData, CatalogDataSource.LIVE_BACKEND));
                    }
                });
            }

            @Override public void onFailure(ApiFailure primaryFailure) {
                if (!eligibleForBackup(primaryFailure)) {
                    output.onFailure(primaryFailure);
                    return;
                }
                backup.read(new ResultCallback<T>() {
                    @Override public void onSuccess(T raw) {
                        T data = normalize.apply(raw);
                        mark.apply(data, CatalogDataSource.FIREBASE_BACKUP);
                        persist.save(data, () -> output.onSuccess(data, CatalogDataSource.FIREBASE_BACKUP));
                    }

                    @Override public void onFailure(ApiFailure ignoredBackupFailure) {
                        localRead.read(cached -> {
                            T data = normalize.apply(cached);
                            if (hasData.has(data)) {
                                mark.apply(data, CatalogDataSource.LOCAL_CACHE);
                                output.onSuccess(data, CatalogDataSource.LOCAL_CACHE);
                            } else {
                                output.onFailure(primaryFailure);
                            }
                        });
                    }
                });
            }
        });
    }

    static boolean eligibleForBackup(ApiFailure failure) {
        // 404 means the legacy backend does not know this record; the
        // Firestore backup may still have it (for example destination 101+).
        return failure != null && (failure.status == 0 || failure.status == 404
                || failure.status >= 500);
    }

    private static List<DestinationResponse> uniqueDestinations(List<DestinationResponse> rows) {
        LinkedHashMap<Long, DestinationResponse> unique = new LinkedHashMap<>();
        if (rows != null) for (DestinationResponse row : rows) {
            if (row != null && row.getId() != null) unique.put(row.getId(), row);
        }
        return new ArrayList<>(unique.values());
    }

    private static List<AccommodationResponse> uniqueAccommodations(List<AccommodationResponse> rows) {
        LinkedHashMap<Long, AccommodationResponse> unique = new LinkedHashMap<>();
        if (rows != null) for (AccommodationResponse row : rows) {
            if (row != null && row.getId() != null) unique.put(row.getId(), row);
        }
        return new ArrayList<>(unique.values());
    }

    private static List<RoomResponse> uniqueRooms(List<RoomResponse> rows) {
        LinkedHashMap<Long, RoomResponse> unique = new LinkedHashMap<>();
        if (rows != null) for (RoomResponse row : rows) {
            if (row != null && row.getId() != null) unique.put(row.getId(), row);
        }
        return new ArrayList<>(unique.values());
    }

    // ------------------------------------------------------------------
    // Backend + Firestore merge
    // ------------------------------------------------------------------

    private static List<DestinationResponse> mergeDestinations(List<DestinationResponse> primary,
            List<DestinationResponse> backup) {
        LinkedHashMap<Long, DestinationResponse> merged = new LinkedHashMap<>();
        if (primary != null) for (DestinationResponse row : primary) {
            if (row != null && row.getId() != null) merged.put(row.getId(), row);
        }
        if (backup != null) for (DestinationResponse row : backup) {
            if (row == null || row.getId() == null) continue;
            DestinationResponse existing = merged.get(row.getId());
            if (existing == null) {
                merged.put(row.getId(), row);
            } else {
                mergeDestination(existing, row);
            }
        }
        return new ArrayList<>(merged.values());
    }

    private static DestinationResponse mergeDestination(DestinationResponse primary,
            DestinationResponse backup) {
        if (primary == null) return backup;
        if (backup == null) return primary;
        if (isBlank(primary.getName())) primary.setName(backup.getName());
        if (isBlank(primary.getCity())) primary.setCity(backup.getCity());
        if (isBlank(primary.getCountry())) primary.setCountry(backup.getCountry());
        if (isBlank(primary.getImageUrl())) primary.setImageUrl(backup.getImageUrl());
        if (isBlank(primary.getFirebaseImageUrl())) primary.setFirebaseImageUrl(backup.getFirebaseImageUrl());
        if (isBlank(primary.getFirebaseStoragePath())) primary.setFirebaseStoragePath(backup.getFirebaseStoragePath());
        if (isBlank(primary.getDivision())) primary.setDivision(backup.getDivision());
        if (isBlank(primary.getDistrict())) primary.setDistrict(backup.getDistrict());
        if (isBlank(primary.getUpazila())) primary.setUpazila(backup.getUpazila());
        if (isBlank(primary.getHistory())) primary.setHistory(backup.getHistory());
        if (isBlank(primary.getCulture())) primary.setCulture(backup.getCulture());
        if (isBlank(primary.getCuisine())) primary.setCuisine(backup.getCuisine());
        if (primary.getAttractions() == null || primary.getAttractions().isEmpty()) {
            primary.setAttractions(backup.getAttractions());
        }
        if (isBlank(primary.getArea())) primary.setArea(backup.getArea());
        if (isBlank(primary.getBoundaries())) primary.setBoundaries(backup.getBoundaries());
        if (isBlank(primary.getBestTime())) primary.setBestTime(backup.getBestTime());
        if (primary.getInfoSources() == null || primary.getInfoSources().isEmpty()) {
            primary.setInfoSources(backup.getInfoSources());
        }
        // The backend is the authoritative copy; only fill a missing value.
        if (isBlank(primary.getDescription())) primary.setDescription(backup.getDescription());
        return primary;
    }

    private static List<AccommodationResponse> mergeAccommodations(
            List<AccommodationResponse> primary, List<AccommodationResponse> backup) {
        LinkedHashMap<Long, AccommodationResponse> merged = new LinkedHashMap<>();
        if (primary != null) for (AccommodationResponse row : primary) {
            if (row != null && row.getId() != null) merged.put(row.getId(), row);
        }
        if (backup != null) for (AccommodationResponse row : backup) {
            if (row == null || row.getId() == null) continue;
            AccommodationResponse existing = merged.get(row.getId());
            if (existing == null) {
                merged.put(row.getId(), row);
            } else {
                mergeAccommodation(existing, row);
            }
        }
        return new ArrayList<>(merged.values());
    }

    private static AccommodationResponse mergeAccommodation(AccommodationResponse primary,
            AccommodationResponse backup) {
        if (primary == null) return backup;
        if (backup == null) return primary;
        if (isBlank(primary.getName())) primary.setName(backup.getName());
        if (isBlank(primary.getDestinationName())) primary.setDestinationName(backup.getDestinationName());
        if (isBlank(primary.getDestinationCity())) primary.setDestinationCity(backup.getDestinationCity());
        if (isBlank(primary.getType())) primary.setType(backup.getType());
        if (isBlank(primary.getAddress())) primary.setAddress(backup.getAddress());
        if (isBlank(primary.getDescription())) primary.setDescription(backup.getDescription());
        // The legacy backend stores a destination photo for demo accommodations.
        // Once Firestore has a content-matched accommodation image, prefer it.
        if (backup.getImageNote() != null && !backup.getImageNote().trim().isEmpty()) {
            primary.setImageUrl(backup.getImageUrl());
            primary.setFirebaseImageUrl(backup.getFirebaseImageUrl());
        } else if (isBlank(primary.getImageUrl())) {
            primary.setImageUrl(backup.getImageUrl());
        }
        if (isBlank(primary.getFirebaseImageUrl())) primary.setFirebaseImageUrl(backup.getFirebaseImageUrl());
        if (isBlank(primary.getFirebaseStoragePath())) primary.setFirebaseStoragePath(backup.getFirebaseStoragePath());
        if (isBlank(primary.getImageNote())) primary.setImageNote(backup.getImageNote());
        if (isBlank(primary.getContactNumber())) primary.setContactNumber(backup.getContactNumber());
        if (primary.getFacilities() == null || primary.getFacilities().isEmpty()) {
            primary.setFacilities(backup.getFacilities());
        }
        if (backup.isDemoListing()) primary.setDemoListing(true);
        if (backup.isActive()) primary.setActive(true);
        return primary;
    }

    private static List<RoomResponse> mergeRooms(List<RoomResponse> primary, List<RoomResponse> backup) {
        LinkedHashMap<Long, RoomResponse> merged = new LinkedHashMap<>();
        if (primary != null) for (RoomResponse row : primary) {
            if (row != null && row.getId() != null) merged.put(row.getId(), row);
        }
        if (backup != null) for (RoomResponse row : backup) {
            if (row == null || row.getId() == null) continue;
            RoomResponse existing = merged.get(row.getId());
            if (existing == null) {
                merged.put(row.getId(), row);
            } else {
                mergeRoom(existing, row);
            }
        }
        return new ArrayList<>(merged.values());
    }

    private static RoomResponse mergeRoom(RoomResponse primary, RoomResponse backup) {
        if (primary == null) return backup;
        if (backup == null) return primary;
        if (isBlank(primary.getRoomType())) primary.setRoomType(backup.getRoomType());
        if (isBlank(primary.getAccommodationName())) primary.setAccommodationName(backup.getAccommodationName());
        if (isBlank(primary.getDescription())) primary.setDescription(backup.getDescription());
        if (primary.getPricePerNight() == null) primary.setPricePerNight(backup.getPricePerNight());
        if (primary.getCapacity() == null) primary.setCapacity(backup.getCapacity());
        if (primary.getTotalRooms() == null) primary.setTotalRooms(backup.getTotalRooms());
        // Legacy demo rooms reused a destination photo; a curated Firestore
        // room gallery must win so room cards and the booking carousel show
        // an actual room interior.
        if (backup.getImageUrls() != null && !backup.getImageUrls().isEmpty()) {
            primary.setImageUrl(backup.getImageUrl());
            primary.setFirebaseImageUrl(backup.getFirebaseImageUrl());
        } else if (isBlank(primary.getImageUrl())) {
            primary.setImageUrl(backup.getImageUrl());
        }
        if (isBlank(primary.getFirebaseImageUrl())) primary.setFirebaseImageUrl(backup.getFirebaseImageUrl());
        if (isBlank(primary.getFirebaseStoragePath())) primary.setFirebaseStoragePath(backup.getFirebaseStoragePath());
        if (primary.getImageUrls() == null || primary.getImageUrls().isEmpty()) {
            primary.setImageUrls(backup.getImageUrls());
        }
        if (isBlank(primary.getImageNote())) primary.setImageNote(backup.getImageNote());
        if (primary.getFacilities() == null || primary.getFacilities().isEmpty()) {
            primary.setFacilities(backup.getFacilities());
        }
        if (isBlank(primary.getBedConfiguration())) primary.setBedConfiguration(backup.getBedConfiguration());
        if (isBlank(primary.getCurrency())) primary.setCurrency(backup.getCurrency());
        if (backup.isDemoPrice()) primary.setDemoPrice(true);
        if (backup.isActive()) primary.setActive(true);
        return primary;
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private static void markDestinations(List<DestinationResponse> rows, CatalogDataSource source) {
        if (rows != null) for (DestinationResponse row : rows) row.setCatalogDataSource(source);
    }

    private static void markDestination(DestinationResponse row, CatalogDataSource source) {
        if (row != null) row.setCatalogDataSource(source);
    }

    private static void markAccommodations(List<AccommodationResponse> rows, CatalogDataSource source) {
        if (rows != null) for (AccommodationResponse row : rows) row.setCatalogDataSource(source);
    }

    private static void markAccommodation(AccommodationResponse row, CatalogDataSource source) {
        if (row != null) row.setCatalogDataSource(source);
    }

    private static void markRooms(List<RoomResponse> rows, CatalogDataSource source) {
        if (rows != null) for (RoomResponse row : rows) row.setCatalogDataSource(source);
    }

    private static <T> List<T> singleton(T value) {
        List<T> result = new ArrayList<>();
        if (value != null) result.add(value);
        return result;
    }

    private interface BackendRead<T> { void read(ResultCallback<T> callback); }
    private interface BackupRead<T> { void read(ResultCallback<T> callback); }
    private interface CacheRead<T> { void read(CatalogCache.ReadCallback<T> callback); }
    private interface Persist<T> { void save(T data, Runnable complete); }
    private interface Normalize<T> { T apply(T data); }
    private interface HasData<T> { boolean has(T data); }
    private interface MarkSource<T> { void apply(T data, CatalogDataSource source); }
    private interface Merge<T> { T apply(T primary, T backup); }
}
