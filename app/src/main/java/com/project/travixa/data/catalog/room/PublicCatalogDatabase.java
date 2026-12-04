package com.project.travixa.data.catalog.room;

import android.content.Context;

import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

@Database(
        entities = {DestinationEntity.class, AccommodationEntity.class, RoomEntity.class},
        version = 1,
        exportSchema = false
)
public abstract class PublicCatalogDatabase extends RoomDatabase {
    private static volatile PublicCatalogDatabase instance;

    public abstract PublicCatalogDao publicCatalogDao();

    public static PublicCatalogDatabase get(Context context) {
        if (instance == null) {
            synchronized (PublicCatalogDatabase.class) {
                if (instance == null) {
                    instance = Room.databaseBuilder(
                            context.getApplicationContext(),
                            PublicCatalogDatabase.class,
                            "travixa_public_catalog.db"
                    ).build();
                }
            }
        }
        return instance;
    }
}
