package com.project.travixa.data.catalog.room;

import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "public_accommodations", indices = {@Index("destinationId")})
public class AccommodationEntity {
    @PrimaryKey public long id;
    public long destinationId;
    public String destinationName;
    public String destinationCity;
    public String name;
    public String type;
    public String address;
    public String description;
    public String imageUrl;
    public String firebaseStoragePath;
    public String firebaseImageUrl;
    public String contactNumber;
    public boolean active;
    public String createdAt;
    public String updatedAt;
}
