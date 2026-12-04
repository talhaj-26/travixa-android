package com.project.travixa.network;

import java.util.Collections;
import java.util.Map;

public final class ApiFailure {

    public final int status;
    public final String message;
    public final Map<String, String> fieldErrors;

    public ApiFailure(int status, String message) {
        this(status, message, Collections.<String, String>emptyMap());
    }

    public ApiFailure(int status, String message, Map<String, String> fieldErrors) {
        this.status = status;
        this.message = message;
        this.fieldErrors = fieldErrors == null
                ? Collections.<String, String>emptyMap()
                : Collections.unmodifiableMap(fieldErrors);
    }

    public boolean isNetworkError() {
        return status == 0;
    }

    public boolean isUnauthorized() {
        return status == 401;
    }

    public boolean isForbidden() {
        return status == 403;
    }

    public boolean isNotFound() {
        return status == 404;
    }

    public boolean isConflict() {
        return status == 409;
    }

    public boolean isValidationError() {
        return status == 400;
    }
}
