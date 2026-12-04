package com.project.travixa.network;

import com.project.travixa.BuildConfig;

import okhttp3.HttpUrl;

public final class ApiConfig {

    /** Build-selected backend API base URL. Retrofit requires the trailing slash. */
    public static final String BASE_URL = validateBaseUrl(
            BuildConfig.API_BASE_URL,
            BuildConfig.DEBUG
    );

    private ApiConfig() {
        // Utility class: prevent instantiation.
    }

    /**
     * Validates configuration at app startup; it never guesses or falls back
     * to another host when the configured backend is unreachable.
     */
    public static String validateBaseUrl(String value, boolean debuggable) {
        if (value == null || value.isEmpty() || !value.equals(value.trim()) || !value.endsWith("/")) {
            throw new IllegalArgumentException("TRAVIXA API URL must end with /api/ and a trailing slash.");
        }
        HttpUrl parsed = HttpUrl.parse(value);
        if (parsed == null
                || (!"http".equals(parsed.scheme()) && !"https".equals(parsed.scheme()))
                || parsed.host().isEmpty()
                || !parsed.encodedPath().endsWith("/api/")
                || !parsed.username().isEmpty()
                || !parsed.password().isEmpty()
                || parsed.query() != null
                || parsed.fragment() != null) {
            throw new IllegalArgumentException("TRAVIXA API URL must contain a valid host and end in /api/.");
        }
        if (!debuggable && !"https".equals(parsed.scheme())) {
            throw new IllegalArgumentException("Release builds require HTTPS for the TRAVIXA API.");
        }
        return parsed.toString();
    }

    /** Returns the selected backend origin for root-relative upload URLs. */
    public static String origin() {
        HttpUrl base = HttpUrl.parse(BASE_URL);
        if (base == null) {
            throw new IllegalStateException("Invalid TRAVIXA API URL.");
        }
        return base.newBuilder().encodedPath("/").build().toString();
    }
}
