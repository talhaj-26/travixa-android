package com.project.travixa.data.catalog.room;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "public_destinations")
public class DestinationEntity {
    @PrimaryKey public long id;
    public String name;
    public String city;
    public String country;
    public String description;
    public String imageUrl;
    public String firebaseStoragePath;
    public String firebaseImageUrl;
    public String createdAt;
    public String updatedAt;
}
