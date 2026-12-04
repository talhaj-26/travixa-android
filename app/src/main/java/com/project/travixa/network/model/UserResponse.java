package com.project.travixa.network.model;

import com.google.gson.annotations.SerializedName;

/**
 * User response DTO (nested inside {@link AuthResponse}). Mirrors
 * {@code UserResponse} from the Spring Boot backend.
 */
public class UserResponse {

    @SerializedName("id")
    private Long id;

    @SerializedName("fullName")
    private String fullName;

    @SerializedName("email")
    private String email;

    @SerializedName("role")
    private String role;

    @SerializedName("createdAt")
    private String createdAt;

    public Long getId() {
        return id;
    }

    public String getFullName() {
        return fullName;
    }

    public String getEmail() {
        return email;
    }

    public String getRole() {
        return role;
    }

    public String getCreatedAt() {
        return createdAt;
    }
}
