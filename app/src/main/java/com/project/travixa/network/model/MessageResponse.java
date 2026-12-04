package com.project.travixa.network.model;

import com.google.gson.annotations.SerializedName;

/**
 * Simple message response DTO. Mirrors {@code MessageResponse} from the
 * Spring Boot backend (used by logout endpoint).
 */
public class MessageResponse {

    @SerializedName("message")
    private String message;

    public String getMessage() {
        return message;
    }
}
