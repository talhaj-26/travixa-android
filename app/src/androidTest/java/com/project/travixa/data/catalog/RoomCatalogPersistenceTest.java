package com.project.travixa.data.catalog;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import android.content.Context;

import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.project.travixa.data.catalog.room.DestinationEntity;
import com.project.travixa.data.catalog.room.PublicCatalogDatabase;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Collections;
import java.util.UUID;

@RunWith(AndroidJUnit4.class)
public class RoomCatalogPersistenceTest {
    @Test
    public void catalogRowsSurviveDatabaseCloseAndReopen() {
        Context context = ApplicationProvider.getApplicationContext();
        String name = "catalog-persistence-" + UUID.randomUUID() + ".db";
        PublicCatalogDatabase first = Room.databaseBuilder(context, PublicCatalogDatabase.class, name)
                .allowMainThreadQueries().build();
        DestinationEntity original = new DestinationEntity();
        original.id = 6101L;
        original.name = "Persistence check";
        original.city = "Sylhet";
        first.publicCatalogDao().putDestinations(Collections.singletonList(original));
        first.close();

        PublicCatalogDatabase reopened = Room.databaseBuilder(context, PublicCatalogDatabase.class, name)
                .allowMainThreadQueries().build();
        try {
            DestinationEntity restored = reopened.publicCatalogDao().destination(6101L);
            assertNotNull(restored);
            assertEquals(original.id, restored.id);
            assertEquals(original.name, restored.name);
            assertEquals(original.city, restored.city);
        } finally {
            reopened.close();
            context.deleteDatabase(name);
        }
    }
}
