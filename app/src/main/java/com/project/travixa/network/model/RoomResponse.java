package com.project.travixa.network.model;

import com.project.travixa.data.catalog.CatalogDataSource;
import com.google.gson.annotations.SerializedName;
import java.math.BigDecimal;
import java.util.List;

/**
 * Room response DTO. Mirrors {@code RoomResponse} from the Spring Boot backend.
 */
public class RoomResponse {

    @SerializedName("id")
    private Long id;

    @SerializedName("accommodationId")
    private Long accommodationId;

    @SerializedName("accommodationName")
    private String accommodationName;

    @SerializedName("roomType")
    private String roomType;

    @SerializedName("description")
    private String description;

    @SerializedName("pricePerNight")
    private BigDecimal pricePerNight;

    @SerializedName("capacity")
    private Integer capacity;

    @SerializedName("totalRooms")
    private Integer totalRooms;

    @SerializedName("imageUrl")
    private String imageUrl;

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

    @SerializedName("images")
    private List<String> imageUrls;

    @SerializedName("imageNote")
    private String imageNote;

    @SerializedName("facilities")
    private List<String> facilities;

    @SerializedName("bedConfiguration")
    private String bedConfiguration;

    @SerializedName("currency")
    private String currency;

    @SerializedName("demoPrice")
    private boolean demoPrice;

    private transient CatalogDataSource catalogDataSource = CatalogDataSource.LIVE_BACKEND;

    public Long getId() {
        return id;
    }

    public Long getAccommodationId() {
        return accommodationId;
    }

    public String getAccommodationName() {
        return accommodationName;
    }

    public String getRoomType() {
        return roomType;
    }

    public String getDescription() {
        return description;
    }

    public BigDecimal getPricePerNight() {
        return pricePerNight;
    }

    public Integer getCapacity() {
        return capacity;
    }

    public Integer getTotalRooms() {
        return totalRooms;
    }

    public String getImageUrl() {
        return imageUrl;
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
    public List<String> getImageUrls() { return imageUrls; }
    public String getImageNote() { return imageNote; }
    public List<String> getFacilities() { return facilities; }
    public String getBedConfiguration() { return bedConfiguration; }
    public String getCurrency() { return currency; }
    public boolean isDemoPrice() { return demoPrice; }
    public CatalogDataSource getCatalogDataSource() { return catalogDataSource; }
    public void setId(Long id) { this.id = id; }
    public void setAccommodationId(Long accommodationId) { this.accommodationId = accommodationId; }
    public void setAccommodationName(String accommodationName) { this.accommodationName = accommodationName; }
    public void setRoomType(String roomType) { this.roomType = roomType; }
    public void setDescription(String description) { this.description = description; }
    public void setPricePerNight(BigDecimal pricePerNight) { this.pricePerNight = pricePerNight; }
    public void setCapacity(Integer capacity) { this.capacity = capacity; }
    public void setTotalRooms(Integer totalRooms) { this.totalRooms = totalRooms; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
    public void setActive(boolean active) { this.active = active; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
    public void setFirebaseStoragePath(String path) { this.firebaseStoragePath = path; }
    public void setFirebaseImageUrl(String url) { this.firebaseImageUrl = url; }
    public void setImageUrls(List<String> imageUrls) { this.imageUrls = imageUrls; }
    public void setImageNote(String imageNote) { this.imageNote = imageNote; }
    public void setFacilities(List<String> facilities) { this.facilities = facilities; }
    public void setBedConfiguration(String bedConfiguration) { this.bedConfiguration = bedConfiguration; }
    public void setCurrency(String currency) { this.currency = currency; }
    public void setDemoPrice(boolean demoPrice) { this.demoPrice = demoPrice; }
    public void setCatalogDataSource(CatalogDataSource source) {
        this.catalogDataSource = source == null ? CatalogDataSource.LIVE_BACKEND : source;
    }
}
