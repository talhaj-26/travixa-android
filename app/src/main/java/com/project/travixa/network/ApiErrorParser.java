package com.project.travixa.network;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.google.gson.stream.MalformedJsonException;
import com.project.travixa.BuildConfig;
import com.project.travixa.network.model.ApiError;

import java.io.EOFException;
import java.io.IOException;
import java.net.ConnectException;
import java.net.ProtocolException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.Collections;
import java.util.Map;

import retrofit2.Response;


public final class ApiErrorParser {

    private static final Gson GSON = new Gson();

    private ApiErrorParser() {
        // Utility class.
    }

    public static ApiFailure parse(Response<?> response) {
        int status = response.code();
        if (status >= 500) {
            return new ApiFailure(status, defaultMessage(status));
        }
        String message = null;
        Map<String, String> fieldErrors = Collections.emptyMap();

        try {
            if (response.errorBody() != null) {
                String body = response.errorBody().string();
                ApiError apiError = GSON.fromJson(body, ApiError.class);
                if (apiError != null) {
                    if (apiError.getFieldErrors() != null && !apiError.getFieldErrors().isEmpty()) {
                        fieldErrors = apiError.getFieldErrors();
                    }
                    if (apiError.getMessage() != null && !apiError.getMessage().trim().isEmpty()) {
                        message = apiError.getMessage();
                    }
                }
            }
        } catch (IOException | RuntimeException ignored) {
            // Fall through to status-based messaging.
        }

        if (message == null || message.trim().isEmpty() || "Validation failed".equalsIgnoreCase(message)) {
            if (!fieldErrors.isEmpty()) {
                message = joinFieldErrors(fieldErrors);
            }
        }
        if (message == null || message.trim().isEmpty()) {
            message = defaultMessage(status);
        }
        return new ApiFailure(status, message, fieldErrors);
    }

    public static ApiFailure network(Throwable throwable) {
        return network(throwable, true, BuildConfig.NETWORK_DIAGNOSTICS_ENABLED);
    }

    /** Converts transport and response-decoding failures into safe user copy. */
    public static ApiFailure network(Throwable throwable, boolean networkAvailable, boolean debug) {
        if (!networkAvailable) {
            return new ApiFailure(0, "No network connection is available. Connect and try again.");
        }
        String category = networkCategory(throwable);
        String message;
        if (!debug) {
            message = category.equals("MALFORMED_RESPONSE")
                    ? "TRAVIXA could not process the server response. Please try again."
                    : "TRAVIXA is temporarily unavailable. Please try again.";
        } else {
            switch (category) {
                case "CONNECTION_TIMEOUT":
                case "RESPONSE_TIMEOUT":
                    message = "The connection to the configured TRAVIXA backend timed out.";
                    break;
                case "DNS_FAILURE":
                    message = "Could not resolve the configured backend host. Check the API URL and DNS.";
                    break;
                case "CONNECTION_REFUSED":
                    message = "The backend refused the connection. Check that it is running and reachable at the selected address and port.";
                    break;
                case "CONNECTION_FAILURE":
                    message = "Could not connect to the backend. Check the selected address, port, and network.";
                    break;
                case "MALFORMED_RESPONSE":
                    message = "The backend returned an unreadable response. Check the backend/API version.";
                    break;
                default:
                    message = "Network request failed. Check the connection and backend reachability.";
                    break;
            }
        }
        return new ApiFailure(0, message);
    }

    static String networkCategory(Throwable throwable) {
        Throwable cause = rootCause(throwable);
        if (cause instanceof SocketTimeoutException) {
            String detail = cause.getMessage();
            return detail != null && detail.toLowerCase(java.util.Locale.ROOT).contains("connect")
                    ? "CONNECTION_TIMEOUT" : "RESPONSE_TIMEOUT";
        }
        if (cause instanceof UnknownHostException) return "DNS_FAILURE";
        if (cause instanceof ConnectException) {
            String detail = cause.getMessage();
            return detail != null && detail.toLowerCase(java.util.Locale.ROOT).contains("refused")
                    ? "CONNECTION_REFUSED" : "CONNECTION_FAILURE";
        }
        if (cause instanceof JsonParseException || cause instanceof MalformedJsonException
                || cause instanceof EOFException || cause instanceof ProtocolException) {
            return "MALFORMED_RESPONSE";
        }
        if (cause instanceof IOException) return "NETWORK_IO_FAILURE";
        return "UNEXPECTED_FAILURE";
    }

    private static Throwable rootCause(Throwable throwable) {
        Throwable current = throwable;
        for (int depth = 0; current != null && current.getCause() != null && depth < 12; depth++) {
            current = current.getCause();
        }
        return current;
    }

    public static String defaultMessage(int status) {
        if (status >= 500) {
            return "The TRAVIXA server is unavailable right now. Please try again shortly.";
        }
        switch (status) {
            case 400:
                return "Please check the details and try again.";
            case 401:
                return "Your session has expired. Please sign in again.";
            case 403:
                return "You do not have access to this action.";
            case 404:
                return "We could not find what you were looking for.";
            case 409:
                return "This action conflicts with the current state. Please review and try again.";
            default:
                return "Request failed. Please try again.";
        }
    }

    private static String joinFieldErrors(Map<String, String> fieldErrors) {
        StringBuilder builder = new StringBuilder();
        for (Map.Entry<String, String> entry : fieldErrors.entrySet()) {
            if (builder.length() > 0) {
                builder.append(" - ");
            }
            String field = entry.getKey();
            if (field != null && !field.isEmpty()) {
                builder.append(Character.toUpperCase(field.charAt(0)))
                        .append(field.substring(1))
                        .append(": ");
            }
            builder.append(entry.getValue());
        }
        return builder.toString();
    }
}
