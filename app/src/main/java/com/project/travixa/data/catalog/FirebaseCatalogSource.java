package com.project.travixa.data.catalog;

import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.Source;
import com.project.travixa.data.cloud.FirebaseAuthGate;
import com.project.travixa.network.ApiFailure;
import com.project.travixa.network.ResultCallback;
import com.project.travixa.network.model.AccommodationResponse;
import com.project.travixa.network.model.DestinationResponse;
import com.project.travixa.network.model.RoomResponse;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** Read-only Firestore fallback for the public catalogue collections. */
public final class FirebaseCatalogSource implements CatalogBackup {
    private final FirebaseFirestore firestore;

    public FirebaseCatalogSource() {
        this(FirebaseFirestore.getInstance());
    }

    public FirebaseCatalogSource(FirebaseFirestore firestore) {
        this.firestore = firestore;
    }

    @Override public void getDestinations(ResultCallback<List<DestinationResponse>> callback) {
        whenReady(() -> query("destinations", null, null, documents -> {
            List<DestinationResponse> rows = new ArrayList<>();
            for (DocumentSnapshot document : documents) {
                DestinationResponse row = destination(document);
                if (row != null) rows.add(row);
            }
            callback.onSuccess(rows);
        }, callback), callback);
    }

    @Override public void getDestination(long id, ResultCallback<DestinationResponse> callback) {
        whenReady(() -> {
            try {
                firestore.collection("destinations").document(Long.toString(id)).get(Source.SERVER)
                        .addOnSuccessListener(document -> {
                            DestinationResponse row = destination(document);
                            if (row == null) callback.onFailure(unavailable());
                            else callback.onSuccess(row);
                        })
                        .addOnFailureListener(error -> callback.onFailure(unavailable()));
            } catch (RuntimeException error) {
                callback.onFailure(unavailable());
            }
        }, callback);
    }

    @Override public void getAccommodations(Long destinationId,
            ResultCallback<List<AccommodationResponse>> callback) {
        whenReady(() -> query("accommodations", "destinationId", destinationId, documents -> {
            List<AccommodationResponse> rows = new ArrayList<>();
            for (DocumentSnapshot document : documents) {
                AccommodationResponse row = accommodation(document);
                if (row != null) rows.add(row);
            }
            callback.onSuccess(rows);
        }, callback), callback);
    }

    @Override public void getAccommodation(long id, ResultCallback<AccommodationResponse> callback) {
        whenReady(() -> {
            try {
                firestore.collection("accommodations").document(Long.toString(id)).get(Source.SERVER)
                        .addOnSuccessListener(document -> {
                            AccommodationResponse row = accommodation(document);
                            if (row == null) callback.onFailure(unavailable());
                            else callback.onSuccess(row);
                        })
                        .addOnFailureListener(error -> callback.onFailure(unavailable()));
            } catch (RuntimeException error) {
                callback.onFailure(unavailable());
            }
        }, callback);
    }

    @Override public void getRooms(long accommodationId, ResultCallback<List<RoomResponse>> callback) {
        whenReady(() -> query("rooms", "accommodationId", accommodationId, documents -> {
            List<RoomResponse> rows = new ArrayList<>();
            for (DocumentSnapshot document : documents) {
                RoomResponse row = room(document);
                if (row != null) rows.add(row);
            }
            callback.onSuccess(rows);
        }, callback), callback);
    }

    /** Waits for a Firebase identity, then performs the Firestore read. */
    private void whenReady(Runnable read, ResultCallback<?> callback) {
        FirebaseAuthGate.ensure(new FirebaseAuthGate.Callback() {
            @Override public void onReady(com.google.firebase.auth.FirebaseUser user) {
                read.run();
            }

            @Override public void onFailure(String message) {
                fail(callback);
            }
        });
    }

    private void query(String collection, String field, Object value,
            DocumentsConsumer consumer, ResultCallback<?> callback) {
        try {
            com.google.firebase.firestore.Query query = firestore.collection(collection)
                    .whereEqualTo("isActive", true);
            if (field != null) query = query.whereEqualTo(field, value);
            query.get(Source.SERVER)
                    .addOnSuccessListener(result -> consumer.accept(result.getDocuments()))
                    .addOnFailureListener(error -> fail(callback));
        } catch (RuntimeException error) {
            fail(callback);
        }
    }

    private static DestinationResponse destination(DocumentSnapshot doc) {
        if (doc == null || !doc.exists() || !isActive(doc)) return null;
        Long id = number(doc.get("id"));
        if (id == null) id = parseDocumentId(doc.getId());
        String name = string(doc, "name");
        if (id == null || blank(name)) return null;
        DestinationResponse row = new DestinationResponse();
        row.setId(id); row.setName(name); row.setCity(string(doc, "city"));
        row.setCountry(string(doc, "country")); row.setDescription(string(doc, "description"));
        row.setImageUrl(string(doc, "imageUrl"));
        row.setFirebaseStoragePath(string(doc, "firebaseStoragePath"));
        row.setFirebaseImageUrl(string(doc, "firebaseImageUrl"));
        row.setDivision(string(doc, "division"));
        row.setDistrict(string(doc, "district"));
        row.setUpazila(string(doc, "upazila"));
        row.setHistory(string(doc, "history"));
        row.setCulture(string(doc, "culture"));
        row.setCuisine(string(doc, "cuisine"));
        row.setAttractions(stringList(doc, "attractions"));
        row.setArea(string(doc, "area"));
        row.setBoundaries(string(doc, "boundaries"));
        row.setBestTime(string(doc, "bestTime"));
        row.setInfoSources(stringList(doc, "infoSources"));
        row.setCreatedAt(string(doc, "createdAt")); row.setUpdatedAt(string(doc, "updatedAt"));
        return row;
    }

    private static AccommodationResponse accommodation(DocumentSnapshot doc) {
        if (doc == null || !doc.exists() || !isActive(doc)) return null;
        Long id = number(doc.get("id"));
        if (id == null) id = parseDocumentId(doc.getId());
        Long destinationId = number(doc.get("destinationId"));
        String name = string(doc, "name");
        if (id == null || destinationId == null || blank(name)) return null;
        AccommodationResponse row = new AccommodationResponse();
        row.setId(id); row.setDestinationId(destinationId);
        row.setDestinationName(string(doc, "destinationName"));
        row.setDestinationCity(string(doc, "destinationCity")); row.setName(name);
        row.setType(string(doc, "type")); row.setAddress(string(doc, "address"));
        row.setDescription(string(doc, "description")); row.setImageUrl(string(doc, "imageUrl"));
        row.setFirebaseStoragePath(string(doc, "firebaseStoragePath"));
        row.setFirebaseImageUrl(string(doc, "firebaseImageUrl"));
        row.setImageNote(string(doc, "imageNote"));
        row.setFacilities(stringList(doc, "facilities"));
        row.setDemoListing(Boolean.TRUE.equals(doc.getBoolean("demoListing")));
        row.setContactNumber(string(doc, "contactNumber")); row.setActive(true);
        row.setCreatedAt(string(doc, "createdAt")); row.setUpdatedAt(string(doc, "updatedAt"));
        return row;
    }

    private static RoomResponse room(DocumentSnapshot doc) {
        if (doc == null || !doc.exists() || !isActive(doc)) return null;
        Long id = number(doc.get("id"));
        if (id == null) id = parseDocumentId(doc.getId());
        Long accommodationId = number(doc.get("accommodationId"));
        String roomType = string(doc, "roomType");
        BigDecimal price = decimal(doc.get("pricePerNight"));
        Integer capacity = integer(doc.get("capacity"));
        if (id == null || accommodationId == null || blank(roomType) || price == null || capacity == null) {
            return null;
        }
        RoomResponse row = new RoomResponse();
        row.setId(id); row.setAccommodationId(accommodationId);
        row.setAccommodationName(string(doc, "accommodationName")); row.setRoomType(roomType);
        row.setDescription(string(doc, "description")); row.setPricePerNight(price);
        row.setCapacity(capacity); row.setTotalRooms(integer(doc.get("totalRooms")));
        row.setImageUrl(string(doc, "imageUrl")); row.setFirebaseStoragePath(string(doc, "firebaseStoragePath"));
        row.setFirebaseImageUrl(string(doc, "firebaseImageUrl"));
        row.setImageUrls(stringList(doc, "images"));
        row.setImageNote(string(doc, "imageNote"));
        row.setFacilities(stringList(doc, "facilities"));
        row.setBedConfiguration(string(doc, "bedConfiguration"));
        row.setCurrency(string(doc, "currency"));
        row.setDemoPrice(Boolean.TRUE.equals(doc.getBoolean("demoPrice")));
        row.setActive(true); row.setCreatedAt(string(doc, "createdAt"));
        row.setUpdatedAt(string(doc, "updatedAt"));
        return row;
    }

    private static boolean isActive(DocumentSnapshot doc) {
        Boolean active = doc.getBoolean("isActive");
        if (active == null) active = doc.getBoolean("active");
        return Boolean.TRUE.equals(active);
    }

    private static Long number(Object value) {
        if (value instanceof Number) return ((Number) value).longValue();
        if (value instanceof String) {
            try { return Long.parseLong((String) value); }
            catch (NumberFormatException ignored) { }
        }
        return null;
    }

    private static Integer integer(Object value) {
        Long number = number(value);
        return number == null || number < Integer.MIN_VALUE || number > Integer.MAX_VALUE
                ? null : number.intValue();
    }

    private static BigDecimal decimal(Object value) {
        if (!(value instanceof Number) && !(value instanceof String)) return null;
        try { return new BigDecimal(value.toString()); }
        catch (NumberFormatException ignored) { return null; }
    }

    private static String string(DocumentSnapshot doc, String field) {
        Object value = doc.get(field);
        // Legacy seeded text used the word "demo"; keep the catalogue wording
        // consistent with the current bookable listings in both source modes.
        return value instanceof String
                ? ((String) value).replaceAll("(?i)\\bdemo\\b", "sample") : null;
    }

    private static List<String> stringList(DocumentSnapshot doc, String field) {
        Object value = doc.get(field);
        if (!(value instanceof List)) {
            return null;
        }
        List<String> out = new ArrayList<>();
        for (Object item : (List<?>) value) {
            if (item instanceof String) {
                out.add((String) item);
            }
        }
        return out.isEmpty() ? null : out;
    }

    private static Long parseDocumentId(String id) {
        try { return Long.parseLong(id); }
        catch (RuntimeException ignored) { return null; }
    }

    private static boolean blank(String value) { return value == null || value.trim().isEmpty(); }

    private static ApiFailure unavailable() {
        return new ApiFailure(0, "The Firebase catalogue backup is unavailable.");
    }

    @SuppressWarnings("unchecked")
    private static void fail(ResultCallback<?> callback) {
        ((ResultCallback<Object>) callback).onFailure(unavailable());
    }

    private interface DocumentsConsumer { void accept(List<DocumentSnapshot> documents); }
}
