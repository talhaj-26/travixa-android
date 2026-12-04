package com.project.travixa.util;

import android.content.Context;
import android.net.Uri;

import com.project.travixa.network.model.UserResponse;
import com.project.travixa.session.SessionManager;

/** Device-only presentation preferences; these values never modify the backend account. */
public final class LocalProfile {
    private static final String PREFS = "travixa_local_profile";
    private static final String KEY_NAME = "display_name";
    private static final String KEY_PHOTO = "photo_uri";

    private LocalProfile() { }

    public static String displayName(Context context, UserResponse user) {
        String fallback = user == null ? "" : safe(user.getFullName());
        String local = preferences(context)
                .getString(KEY_NAME, "");
        return local == null || local.trim().isEmpty() ? fallback : local.trim();
    }

    public static void setDisplayName(Context context, String name) {
        preferences(context)
                .edit().putString(KEY_NAME, name == null ? "" : name.trim()).apply();
    }

    public static Uri photo(Context context) {
        String saved = preferences(context)
                .getString(KEY_PHOTO, null);
        if (saved == null || saved.trim().isEmpty()) return null;
        try { return Uri.parse(saved); } catch (RuntimeException ignored) { return null; }
    }

    public static void setPhoto(Context context, Uri uri) {
        preferences(context).edit()
                .putString(KEY_PHOTO, uri == null ? "" : uri.toString()).apply();
    }

    private static android.content.SharedPreferences preferences(Context context) {
        UserResponse user = SessionManager.get(context).getUser();
        String account = user == null ? "guest" : user.getId() == null
                ? Integer.toHexString(safe(user.getEmail()).toLowerCase(java.util.Locale.ROOT).hashCode())
                : String.valueOf(user.getId());
        return context.getSharedPreferences(PREFS + "_" + account, Context.MODE_PRIVATE);
    }

    private static String safe(String value) { return value == null ? "" : value.trim(); }
}
