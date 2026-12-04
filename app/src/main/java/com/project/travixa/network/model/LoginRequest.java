package com.project.travixa.network.model;

import com.google.gson.annotations.SerializedName;

/**
 * Login request DTO. Mirrors {@code LoginRequest} from the Spring Boot backend.
 */
public class LoginRequest {

    @SerializedName("email")
    private String email;

    @SerializedName("password")
    private String password;

    public LoginRequest(String email, String password) {
        this.email = email;
        this.password = password;
    }

    public String getEmail() {
        return email;
    }

    public String getPassword() {
        return password;
    }
}
