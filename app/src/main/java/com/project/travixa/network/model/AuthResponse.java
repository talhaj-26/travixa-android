package com.project.travixa.network.model;

import com.google.gson.annotations.SerializedName;

/**
 * Authentication response DTO. Mirrors {@code AuthResponse} from the Spring Boot backend.
 */
public class AuthResponse {

    @SerializedName("accessToken")
    private String accessToken;

    @SerializedName("tokenType")
    private String tokenType;

    @SerializedName("expiresInSeconds")
    private long expiresInSeconds;

    @SerializedName("user")
    private UserResponse user;

    public String getAccessToken() {
        return accessToken;
    }

    public String getTokenType() {
        return tokenType;
    }

    public long getExpiresInSeconds() {
        return expiresInSeconds;
    }

    public UserResponse getUser() {
        return user;
    }
}
