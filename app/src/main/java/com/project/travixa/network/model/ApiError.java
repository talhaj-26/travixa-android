package com.project.travixa.network.model;

import com.google.gson.annotations.SerializedName;
import java.util.Map;

/**
 * Error response DTO. Mirrors {@code ApiError} from the Spring Boot backend's
 * {@link com.travixa.backend.common.exception.GlobalExceptionHandler}.
 */
public class ApiError {

    @SerializedName("status")
    private int status;

    @SerializedName("message")
    private String message;

    @SerializedName("timestamp")
    private String timestamp;

    @SerializedName("path")
    private String path;

    @SerializedName("fieldErrors")
    private Map<String, String> fieldErrors;

    public int getStatus() {
        return status;
    }

    public String getMessage() {
        return message;
    }

    public String getTimestamp() {
        return timestamp;
    }

    public String getPath() {
        return path;
    }

    public Map<String, String> getFieldErrors() {
        return fieldErrors;
    }
}
