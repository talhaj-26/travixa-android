package com.project.travixa.data.catalog.room;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

@Dao
public interface PublicCatalogDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void putDestinations(List<DestinationEntity> rows);

    @Query("SELECT * FROM public_destinations ORDER BY id")
    List<DestinationEntity> destinations();

    @Query("SELECT * FROM public_destinations WHERE id = :id LIMIT 1")
    DestinationEntity destination(long id);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void putAccommodations(List<AccommodationEntity> rows);

    @Query("SELECT * FROM public_accommodations ORDER BY id")
    List<AccommodationEntity> accommodations();

    @Query("SELECT * FROM public_accommodations WHERE destinationId = :destinationId ORDER BY id")
    List<AccommodationEntity> accommodationsForDestination(long destinationId);

    @Query("SELECT * FROM public_accommodations WHERE id = :id LIMIT 1")
    AccommodationEntity accommodation(long id);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void putRooms(List<RoomEntity> rows);

    @Query("SELECT * FROM public_rooms WHERE accommodationId = :accommodationId ORDER BY id")
    List<RoomEntity> roomsForAccommodation(long accommodationId);
}
