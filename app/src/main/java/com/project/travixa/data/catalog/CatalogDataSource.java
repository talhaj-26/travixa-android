package com.project.travixa.data.catalog;

/** Origin of public catalogue content currently shown by the UI. */
public enum CatalogDataSource {
    LIVE_BACKEND("Live Data"),
    FIREBASE_BACKUP("Firebase Backup"),
    LOCAL_CACHE("Offline Cached"),
    NONE("");

    private final String label;

    CatalogDataSource(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
