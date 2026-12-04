package com.project.travixa.network.model;

import com.project.travixa.data.catalog.CatalogDataSource;
import com.google.gson.annotations.SerializedName;

import java.util.List;

/**
 * Destination response DTO. Mirrors {@code DestinationResponse} from the
 * Spring Boot backend.
 */
public class DestinationResponse {

    @SerializedName("id")
    private Long id;

    @SerializedName("name")
    private String name;

    @SerializedName("city")
    private String city;

    @SerializedName("country")
    private String country;

    @SerializedName("description")
    private String description;

    @SerializedName("imageUrl")
    private String imageUrl;

    @SerializedName("createdAt")
    private String createdAt;

    @SerializedName("updatedAt")
    private String updatedAt;

    @SerializedName("firebaseStoragePath")
    private String firebaseStoragePath;

    @SerializedName("firebaseImageUrl")
    private String firebaseImageUrl;

    @SerializedName("division")
    private String division;

    @SerializedName("district")
    private String district;

    @SerializedName("upazila")
    private String upazila;

    @SerializedName("history")
    private String history;

    @SerializedName("culture")
    private String culture;

    @SerializedName("cuisine")
    private String cuisine;

    @SerializedName("attractions")
    private List<String> attractions;

    @SerializedName("area")
    private String area;

    @SerializedName("boundaries")
    private String boundaries;

    @SerializedName("bestTime")
    private String bestTime;

    @SerializedName("infoSources")
    private List<String> infoSources;

    private transient CatalogDataSource catalogDataSource = CatalogDataSource.LIVE_BACKEND;

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getCity() {
        return city;
    }

    public String getCountry() {
        return country;
    }

    public String getDescription() {
        return description;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public String getUpdatedAt() {
        return updatedAt;
    }

    public String getFirebaseStoragePath() { return firebaseStoragePath; }
    public String getFirebaseImageUrl() { return firebaseImageUrl; }
    public String getDivision() { return division; }
    public String getDistrict() { return district; }
    public String getUpazila() { return upazila; }
    public String getHistory() { return history; }
    public String getCulture() { return culture; }
    public String getCuisine() { return cuisine; }
    public List<String> getAttractions() { return attractions; }
    public String getArea() { return area; }
    public String getBoundaries() { return boundaries; }
    public String getBestTime() { return bestTime; }
    public List<String> getInfoSources() { return infoSources; }
    public CatalogDataSource getCatalogDataSource() { return catalogDataSource; }
    public void setId(Long id) { this.id = id; }
    public void setName(String name) { this.name = name; }
    public void setCity(String city) { this.city = city; }
    public void setCountry(String country) { this.country = country; }
    public void setDescription(String description) { this.description = description; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
    public void setFirebaseStoragePath(String path) { this.firebaseStoragePath = path; }
    public void setFirebaseImageUrl(String url) { this.firebaseImageUrl = url; }
    public void setDivision(String division) { this.division = division; }
    public void setDistrict(String district) { this.district = district; }
    public void setUpazila(String upazila) { this.upazila = upazila; }
    public void setHistory(String history) { this.history = history; }
    public void setCulture(String culture) { this.culture = culture; }
    public void setCuisine(String cuisine) { this.cuisine = cuisine; }
    public void setAttractions(List<String> attractions) { this.attractions = attractions; }
    public void setArea(String area) { this.area = area; }
    public void setBoundaries(String boundaries) { this.boundaries = boundaries; }
    public void setBestTime(String bestTime) { this.bestTime = bestTime; }
    public void setInfoSources(List<String> infoSources) { this.infoSources = infoSources; }
    public void setCatalogDataSource(CatalogDataSource source) {
        this.catalogDataSource = source == null ? CatalogDataSource.LIVE_BACKEND : source;
    }
}
