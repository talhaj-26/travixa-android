package com.project.travixa.data.catalog.room;

import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "public_rooms", indices = {@Index("accommodationId")})
public class RoomEntity {
    @PrimaryKey public long id;
    public long accommodationId;
    public String accommodationName;
    public String roomType;
    public String description;
    /** String storage keeps the backend BigDecimal's decimal value lossless. */
    public String pricePerNight;
    public Integer capacity;
    public Integer totalRooms;
    public String imageUrl;
    public String firebaseStoragePath;
    public String firebaseImageUrl;
    public boolean active;
    public String createdAt;
    public String updatedAt;
}
