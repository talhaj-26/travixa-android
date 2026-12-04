package com.project.travixa.network.model;

import com.project.travixa.data.catalog.CatalogDataSource;
import com.google.gson.annotations.SerializedName;

import java.util.List;

/**
 * Accommodation response DTO. Mirrors {@code AccommodationResponse} from the
 * Spring Boot backend.
 */
public class AccommodationResponse {

    @SerializedName("id")
    private Long id;

    @SerializedName("destinationId")
    private Long destinationId;

    @SerializedName("destinationName")
    private String destinationName;

    @SerializedName("destinationCity")
    private String destinationCity;

    @SerializedName("name")
    private String name;

    @SerializedName("type")
    private String type;

    @SerializedName("address")
    private String address;

    @SerializedName("description")
    private String description;

    @SerializedName("imageUrl")
    private String imageUrl;

    @SerializedName("contactNumber")
    private String contactNumber;

    @SerializedName("active")
    private boolean active;

    @SerializedName("createdAt")
    private String createdAt;

    @SerializedName("updatedAt")
    private String updatedAt;

    @SerializedName("firebaseStoragePath")
    private String firebaseStoragePath;

    @SerializedName("firebaseImageUrl")
    private String firebaseImageUrl;

    @SerializedName("imageNote")
    private String imageNote;

    @SerializedName("facilities")
    private List<String> facilities;

    @SerializedName("demoListing")
    private boolean demoListing;

    private transient CatalogDataSource catalogDataSource = CatalogDataSource.LIVE_BACKEND;

    public Long getId() {
        return id;
    }

    public Long getDestinationId() {
        return destinationId;
    }

    public String getDestinationName() {
        return destinationName;
    }

    public String getDestinationCity() {
        return destinationCity;
    }

    public String getName() {
        return name;
    }

    public String getType() {
        return type;
    }

    public String getAddress() {
        return address;
    }

    public String getDescription() {
        return description;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public String getContactNumber() {
        return contactNumber;
    }

    public boolean isActive() {
        return active;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public String getUpdatedAt() {
        return updatedAt;
    }

    public String getFirebaseStoragePath() { return firebaseStoragePath; }
    public String getFirebaseImageUrl() { return firebaseImageUrl; }
    public String getImageNote() { return imageNote; }
    public List<String> getFacilities() { return facilities; }
    public boolean isDemoListing() { return demoListing; }
    public CatalogDataSource getCatalogDataSource() { return catalogDataSource; }
    public void setId(Long id) { this.id = id; }
    public void setDestinationId(Long destinationId) { this.destinationId = destinationId; }
    public void setDestinationName(String destinationName) { this.destinationName = destinationName; }
    public void setDestinationCity(String destinationCity) { this.destinationCity = destinationCity; }
    public void setName(String name) { this.name = name; }
    public void setType(String type) { this.type = type; }
    public void setAddress(String address) { this.address = address; }
    public void setDescription(String description) { this.description = description; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
    public void setContactNumber(String contactNumber) { this.contactNumber = contactNumber; }
    public void setActive(boolean active) { this.active = active; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
    public void setFirebaseStoragePath(String path) { this.firebaseStoragePath = path; }
    public void setFirebaseImageUrl(String url) { this.firebaseImageUrl = url; }
    public void setImageNote(String imageNote) { this.imageNote = imageNote; }
    public void setFacilities(List<String> facilities) { this.facilities = facilities; }
    public void setDemoListing(boolean demoListing) { this.demoListing = demoListing; }
    public void setCatalogDataSource(CatalogDataSource source) {
        this.catalogDataSource = source == null ? CatalogDataSource.LIVE_BACKEND : source;
    }
}
