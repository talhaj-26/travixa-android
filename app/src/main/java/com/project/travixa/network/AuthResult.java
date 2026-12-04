package com.project.travixa.network;

import com.project.travixa.network.model.UserResponse;

import java.util.Collections;
import java.util.Map;

public abstract class AuthResult {

    private AuthResult() {
        // Prevent direct instantiation; use Success or Failure subclasses.
    }

    public boolean isSuccess() {
        return this instanceof Success;
    }

    public boolean isFailure() {
        return this instanceof Failure;
    }


    public static final class Success extends AuthResult {
        public final UserResponse user;

        public final String accessToken;

        public Success(UserResponse user, String accessToken) {
            this.user = user;
            this.accessToken = accessToken;
        }
    }

    public static final class Failure extends AuthResult {
        public final int status;

        public final String message;

        public final Map<String, String> fieldErrors;

        public Failure(int status, String message) {
            this(status, message, Collections.<String, String>emptyMap());
        }

        public Failure(int status, String message, Map<String, String> fieldErrors) {
            this.status = status;
            this.message = message;
            this.fieldErrors = fieldErrors == null
                    ? Collections.<String, String>emptyMap()
                    : Collections.unmodifiableMap(fieldErrors);
        }
    }
}
