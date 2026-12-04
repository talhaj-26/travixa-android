package com.project.travixa.util;

import android.content.Context;

import androidx.appcompat.app.AppCompatDelegate;

/** Persists the user's light, dark or system appearance choice. */
public final class ThemeSettings {
    private static final String PREFS = "travixa_preferences";
    private static final String KEY_THEME = "theme_mode";

    public static final String LIGHT = "light";
    public static final String DARK = "dark";
    public static final String SYSTEM = "system";

    private ThemeSettings() { }

    public static String get(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY_THEME, SYSTEM);
    }

    public static void apply(Context context) {
        setDelegateMode(get(context));
    }

    public static void set(Context context, String mode) {
        if (!LIGHT.equals(mode) && !DARK.equals(mode) && !SYSTEM.equals(mode)) {
            mode = SYSTEM;
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(KEY_THEME, mode).apply();
        setDelegateMode(mode);
    }

    private static void setDelegateMode(String mode) {
        int delegateMode = LIGHT.equals(mode) ? AppCompatDelegate.MODE_NIGHT_NO
                : DARK.equals(mode) ? AppCompatDelegate.MODE_NIGHT_YES
                : AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
        AppCompatDelegate.setDefaultNightMode(delegateMode);
    }
}
