package com.project.travixa.network;

public final class ImageUrls {

    private ImageUrls() {
        // Utility class.
    }

    public static String resolve(String path) {
        if (path == null) {
            return null;
        }
        String trimmed = path.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            return trimmed;
        }

        if (!trimmed.startsWith("/")) {
            trimmed = "/" + trimmed;
        }
        String origin = ApiConfig.origin();
        return origin.substring(0, origin.length() - 1) + trimmed;
    }
}
