package com.project.travixa.network;

import android.net.Uri;

import com.google.firebase.storage.FirebaseStorage;
import com.project.travixa.data.catalog.CatalogDataSource;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Resolves backend image paths against the configured API origin and backed-up assets through Storage. */
public final class CatalogImageResolver {
    public interface Callback { void onResolved(String url); }

    private static final Map<String, String> resolvedStorageUrls = new HashMap<>();
    private static final Map<String, List<Callback>> pendingStorageUrls = new HashMap<>();

    private CatalogImageResolver() { }

    public static void resolve(String backendImageUrl, String storagePath, String firebaseImageUrl,
            CatalogDataSource source, Callback callback) {
        if (source == CatalogDataSource.FIREBASE_BACKUP) {
            if (validFirebaseDownloadUrl(firebaseImageUrl)) callback.onResolved(firebaseImageUrl.trim());
            else resolveStorage(storagePath, callback, false, backendImageUrl);
        } else if (source == CatalogDataSource.LOCAL_CACHE && hasText(storagePath)) {
            if (validFirebaseDownloadUrl(firebaseImageUrl)) callback.onResolved(firebaseImageUrl.trim());
            else resolveStorage(storagePath, callback, true, backendImageUrl);
        } else {
            callback.onResolved(ImageUrls.resolve(backendImageUrl));
        }
    }

    private static void resolveStorage(String path, Callback callback, boolean allowBackendFallback,
            String backendImageUrl) {
        if (!validStoragePath(path)) {
            callback.onResolved(allowBackendFallback ? ImageUrls.resolve(backendImageUrl) : null);
            return;
        }
        synchronized (resolvedStorageUrls) {
            String resolved = resolvedStorageUrls.get(path);
            if (resolved != null) {
                callback.onResolved(resolved);
                return;
            }
            List<Callback> waiting = pendingStorageUrls.get(path);
            if (waiting != null) {
                waiting.add(url -> callback.onResolved(url != null
                        ? url : allowBackendFallback ? ImageUrls.resolve(backendImageUrl) : null));
                return;
            }
            waiting = new ArrayList<>();
            waiting.add(url -> callback.onResolved(url != null
                    ? url : allowBackendFallback ? ImageUrls.resolve(backendImageUrl) : null));
            pendingStorageUrls.put(path, waiting);
        }
        try {
            FirebaseStorage.getInstance().getReference().child(path).getDownloadUrl()
                    .addOnSuccessListener(uri -> finishStorage(path, uri.toString()))
                    .addOnFailureListener(error -> finishStorage(path, null));
        } catch (RuntimeException error) {
            finishStorage(path, null);
        }
    }

    private static void finishStorage(String path, String url) {
        List<Callback> callbacks;
        synchronized (resolvedStorageUrls) {
            callbacks = pendingStorageUrls.remove(path);
            if (url != null && !url.trim().isEmpty()) resolvedStorageUrls.put(path, url);
        }
        if (callbacks != null) for (Callback callback : callbacks) callback.onResolved(url);
    }

    private static boolean validStoragePath(String path) {
        return hasText(path) && path.startsWith("public-images/")
                && !path.contains("..") && !path.startsWith("/");
    }

    private static boolean validFirebaseDownloadUrl(String value) {
        if (!hasText(value)) return false;
        Uri uri = Uri.parse(value.trim());
        // Backed-up catalogue images may live in Firebase Storage or in a
        // licensed external host (for example Wikimedia Commons). Any HTTPS
        // image URL is safe to load; only HTTP is rejected.
        return "https".equalsIgnoreCase(uri.getScheme()) && hasText(uri.getHost());
    }

    private static boolean hasText(String value) { return value != null && !value.trim().isEmpty(); }
}
