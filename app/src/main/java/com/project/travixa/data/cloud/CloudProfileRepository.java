package com.project.travixa.data.cloud;

import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;

import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;
import com.project.travixa.network.model.UserResponse;
import com.project.travixa.session.SessionManager;
import com.project.travixa.util.LocalProfile;

import java.io.IOException;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Cloud-backed profile avatar and display name.
 *
 * <p>Firebase Storage is the primary image store. When Storage is not
 * provisioned for the project, the compressed JPEG is stored in the owner's
 * Firestore profile document instead, so the avatar still survives restarts.
 * Every path keeps an account-scoped local copy for instant display, and a
 * cloud document is only honoured when its {@code springUserId} matches the
 * currently signed-in TRAVIXA customer.</p>
 */
public final class CloudProfileRepository {

    public interface UploadCallback {
        void onSuccess(Uri localUri, String cloudReference, boolean usedStorage);
        void onLocalOnly(Uri localUri, String message);
        void onFailure(String message);
    }

    public interface LoadCallback {
        void onLoaded(String displayName, Uri localUri, String cloudReference, boolean fromCloud);
    }

    public interface SimpleCallback {
        void onComplete(boolean success, String message);
    }

    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final String COLLECTION = "user_profiles";

    private CloudProfileRepository() {
        // Utility class.
    }

    /** Stable per-account key used for the local avatar file and ownership checks. */
    public static String accountKey(Context context) {
        UserResponse user = SessionManager.get(context).getUser();
        if (user == null) {
            return null;
        }
        if (user.getId() != null) {
            return String.valueOf(user.getId());
        }
        String email = user.getEmail() == null ? "" : user.getEmail().toLowerCase(Locale.ROOT);
        return "e" + Integer.toHexString(email.hashCode());
    }

    /** Loads the cached avatar for the current account. */
    public static Uri localPhoto(Context context) {
        String key = accountKey(context);
        return key == null ? null : ProfileImageStore.loadLocal(context, key);
    }

    /** Fetches the cloud profile and refreshes the local cache when possible. */
    public static void load(Context context, LoadCallback callback) {
        Context app = context.getApplicationContext();
        String key = accountKey(app);
        Uri local = key == null ? null : ProfileImageStore.loadLocal(app, key);

        FirebaseAuthGate.ensure(new FirebaseAuthGate.Callback() {
            @Override public void onReady(FirebaseUser user) {
                FirebaseFirestore.getInstance().collection(COLLECTION)
                        .document(user.getUid()).get()
                        .addOnSuccessListener(document -> MAIN.post(() ->
                                applyDocument(app, key, local, document, callback)))
                        .addOnFailureListener(error -> MAIN.post(() ->
                                callback.onLoaded(null, local, null, false)));
            }

            @Override public void onFailure(String message) {
                MAIN.post(() -> callback.onLoaded(null, local, null, false));
            }
        });
    }

    private static void applyDocument(Context context, String key, Uri local,
            DocumentSnapshot document, LoadCallback callback) {
        if (document == null || !document.exists() || key == null) {
            callback.onLoaded(null, local, null, false);
            return;
        }
        String owner = document.getString("springUserId");
        if (owner == null || !owner.equals(key)) {
            // Never show another customer's avatar on a shared device.
            callback.onLoaded(null, null, null, false);
            return;
        }
        String displayName = document.getString("displayName");
        String photoUrl = document.getString("photoUrl");
        String base64 = document.getString("photoBase64");

        if (base64 != null && !base64.trim().isEmpty()) {
            try {
                byte[] bytes = Base64.decode(base64, Base64.DEFAULT);
                Uri saved = ProfileImageStore.saveLocal(context, key, bytes);
                callback.onLoaded(displayName, saved, "firestore-base64", true);
                return;
            } catch (IllegalArgumentException | IOException ignored) {
                // Fall through to the URL / local copy.
            }
        }
        if (photoUrl != null && photoUrl.startsWith("https://")) {
            callback.onLoaded(displayName, local, photoUrl, true);
            return;
        }
        callback.onLoaded(displayName, local, null, false);
    }

    /** Compresses, caches and uploads a new avatar for the signed-in customer. */
    public static void uploadPhoto(Context context, Uri source, UploadCallback callback) {
        Context app = context.getApplicationContext();
        String key = accountKey(app);
        if (key == null) {
            callback.onFailure("Sign in to save a profile photo.");
            return;
        }
        String displayName = LocalProfile.displayName(app, SessionManager.get(app).getUser());

        IO.execute(() -> {
            byte[] bytes;
            Uri local;
            try {
                bytes = ProfileImageStore.compress(app, source);
                local = ProfileImageStore.saveLocal(app, key, bytes);
            } catch (IOException | RuntimeException failure) {
                MAIN.post(() -> callback.onFailure(
                        "That image could not be prepared. Please choose another."));
                return;
            }
            String base64 = Base64.encodeToString(bytes, Base64.NO_WRAP);

            MAIN.post(() -> FirebaseAuthGate.ensure(new FirebaseAuthGate.Callback() {
                @Override public void onReady(FirebaseUser user) {
                    uploadToStorage(app, user.getUid(), key, displayName, bytes, base64, local, callback);
                }

                @Override public void onFailure(String message) {
                    callback.onLocalOnly(local,
                            "Saved on this device. Cloud sync is unavailable right now.");
                }
            }));
        });
    }

    private static void uploadToStorage(Context context, String uid, String key,
            String displayName, byte[] bytes, String base64, Uri local, UploadCallback callback) {
        StorageReference reference = FirebaseStorage.getInstance().getReference()
                .child("profiles").child(uid).child("avatar.jpg");
        reference.putBytes(bytes)
                .addOnSuccessListener(snapshot -> snapshot.getStorage().getDownloadUrl()
                        .addOnSuccessListener(uri -> writeDocument(context, uid, key, displayName,
                                uri.toString(), null, local, callback, true))
                        .addOnFailureListener(error -> writeBase64(context, uid, key, displayName,
                                base64, local, callback)))
                .addOnFailureListener(error -> writeBase64(context, uid, key, displayName,
                        base64, local, callback));
    }

    private static void writeBase64(Context context, String uid, String key, String displayName,
            String base64, Uri local, UploadCallback callback) {
        writeDocument(context, uid, key, displayName, null, base64, local, callback, false);
    }

    private static void writeDocument(Context context, String uid, String key, String displayName,
            String photoUrl, String base64, Uri local, UploadCallback callback, boolean usedStorage) {
        Map<String, Object> fields = new HashMap<>();
        fields.put("springUserId", key);
        fields.put("displayName", displayName == null ? "" : displayName);
        fields.put("updatedAt", FieldValue.serverTimestamp());
        if (photoUrl != null) {
            fields.put("photoUrl", photoUrl);
            fields.put("photoBase64", FieldValue.delete());
            fields.put("photoMime", FieldValue.delete());
        } else {
            fields.put("photoBase64", base64);
            fields.put("photoMime", "image/jpeg");
            fields.put("photoUrl", FieldValue.delete());
        }
        FirebaseFirestore.getInstance().collection(COLLECTION).document(uid)
                .set(fields, SetOptions.merge())
                .addOnSuccessListener(done -> MAIN.post(() ->
                        callback.onSuccess(local, photoUrl == null ? "firestore-base64" : photoUrl,
                                usedStorage)))
                .addOnFailureListener(error -> MAIN.post(() -> callback.onLocalOnly(local,
                        "Saved on this device. Cloud sync is unavailable right now.")));
    }

    /** Removes the avatar locally, from Storage and from the profile document. */
    public static void removePhoto(Context context, SimpleCallback callback) {
        Context app = context.getApplicationContext();
        String key = accountKey(app);
        if (key == null) {
            callback.onComplete(false, "Sign in to manage your profile photo.");
            return;
        }
        ProfileImageStore.clearLocal(app, key);
        LocalProfile.setPhoto(app, null);

        FirebaseAuthGate.ensure(new FirebaseAuthGate.Callback() {
            @Override public void onReady(FirebaseUser user) {
                FirebaseStorage.getInstance().getReference()
                        .child("profiles").child(user.getUid()).child("avatar.jpg")
                        .delete()
                        .addOnCompleteListener(ignored -> {
                            Map<String, Object> fields = new HashMap<>();
                            fields.put("photoUrl", FieldValue.delete());
                            fields.put("photoBase64", FieldValue.delete());
                            fields.put("photoMime", FieldValue.delete());
                            fields.put("updatedAt", FieldValue.serverTimestamp());
                            FirebaseFirestore.getInstance().collection(COLLECTION)
                                    .document(user.getUid())
                                    .set(fields, SetOptions.merge())
                                    .addOnSuccessListener(done -> MAIN.post(() ->
                                            callback.onComplete(true, "Profile photo removed.")))
                                    .addOnFailureListener(error -> MAIN.post(() ->
                                            callback.onComplete(false,
                                                    "Photo removed on this device. Cloud cleanup failed.")));
                        });
            }

            @Override public void onFailure(String message) {
                MAIN.post(() -> callback.onComplete(true, "Photo removed on this device."));
            }
        });
    }

    /** Mirrors the display name into the owner's cloud profile (best effort). */
    public static void saveDisplayName(Context context, String displayName) {
        Context app = context.getApplicationContext();
        String key = accountKey(app);
        if (key == null) {
            return;
        }
        FirebaseAuthGate.ensure(new FirebaseAuthGate.Callback() {
            @Override public void onReady(FirebaseUser user) {
                Map<String, Object> fields = new HashMap<>();
                fields.put("springUserId", key);
                fields.put("displayName", displayName == null ? "" : displayName);
                fields.put("updatedAt", FieldValue.serverTimestamp());
                FirebaseFirestore.getInstance().collection(COLLECTION).document(user.getUid())
                        .set(fields, SetOptions.merge());
            }

            @Override public void onFailure(String message) {
                // Local profile already holds the new name.
            }
        });
    }
}
