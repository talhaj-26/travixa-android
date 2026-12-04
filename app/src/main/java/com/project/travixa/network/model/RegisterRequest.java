package com.project.travixa.network.model;

import com.google.gson.annotations.SerializedName;

/**
 * Registration request DTO. Mirrors {@code RegisterRequest} from the Spring Boot backend.
 */
public class RegisterRequest {

    @SerializedName("fullName")
    private String fullName;

    @SerializedName("email")
    private String email;

    @SerializedName("password")
    private String password;

    public RegisterRequest(String fullName, String email, String password) {
        this.fullName = fullName;
        this.email = email;
        this.password = password;
    }

    public String getFullName() {
        return fullName;
    }

    public String getEmail() {
        return email;
    }

    public String getPassword() {
        return password;
    }
}
