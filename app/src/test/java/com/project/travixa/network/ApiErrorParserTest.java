package com.project.travixa.network;

import okhttp3.MediaType;
import okhttp3.ResponseBody;
import com.google.gson.JsonSyntaxException;
import org.junit.Test;
import retrofit2.Response;

import java.io.IOException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Verifies user-safe error messages and status classification. */
public class ApiErrorParserTest {

    private static Response<?> error(int status, String body) {
        return Response.error(status,
                ResponseBody.create(MediaType.parse("application/json"), body));
    }

    @Test
    public void usesBackendMessageWhenPresent() {
        ApiFailure failure = ApiErrorParser.parse(error(401,
                "{\"status\":401,\"message\":\"Invalid email or password\"}"));
        assertEquals(401, failure.status);
        assertEquals("Invalid email or password", failure.message);
        assertTrue(failure.isUnauthorized());
    }

    @Test
    public void expandsValidationFieldErrors() {
        ApiFailure failure = ApiErrorParser.parse(error(400,
                "{\"status\":400,\"message\":\"Validation failed\","
                        + "\"fieldErrors\":{\"guestCount\":\"must be greater than 0\"}}"));
        assertEquals(400, failure.status);
        assertTrue(failure.isValidationError());
        assertTrue(failure.message.contains("GuestCount: must be greater than 0"));
    }

    @Test
    public void fallsBackToStatusMessageForMalformedBody() {
        ApiFailure failure = ApiErrorParser.parse(error(409, "not-json"));
        assertEquals(409, failure.status);
        assertTrue(failure.isConflict());
        assertEquals(ApiErrorParser.defaultMessage(409), failure.message);
    }

    @Test
    public void defaultsForEveryRelevantStatus() {
        assertEquals(ApiErrorParser.defaultMessage(400),
                ApiErrorParser.parse(error(400, "")).message);
        assertEquals(ApiErrorParser.defaultMessage(403),
                ApiErrorParser.parse(error(403, "")).message);
        assertEquals(ApiErrorParser.defaultMessage(404),
                ApiErrorParser.parse(error(404, "")).message);
        assertEquals(ApiErrorParser.defaultMessage(500),
                ApiErrorParser.parse(error(500, "")).message);
        ApiFailure server = ApiErrorParser.parse(error(502,
                "{\"message\":\"database password leaked\"}"));
        assertEquals(ApiErrorParser.defaultMessage(502), server.message);
        assertFalse(server.message.contains("database"));
    }

    @Test
    public void mapsTransportFailuresToStatusZero() {
        ApiFailure timeout = ApiErrorParser.network(
                new SocketTimeoutException("connect timed out"), true, true);
        assertEquals(0, timeout.status);
        assertTrue(timeout.isNetworkError());
        assertFalse(timeout.isUnauthorized());
        assertEquals("CONNECTION_TIMEOUT",
                ApiErrorParser.networkCategory(new SocketTimeoutException("connect timed out")));

        ApiFailure dns = ApiErrorParser.network(new UnknownHostException("api.local"), true, true);
        assertTrue(dns.message.contains("resolve"));
        assertEquals("DNS_FAILURE", ApiErrorParser.networkCategory(new UnknownHostException()));

        ApiFailure refused = ApiErrorParser.network(new ConnectException("Connection refused"), true, true);
        assertTrue(refused.message.contains("refused"));
        assertEquals("CONNECTION_REFUSED",
                ApiErrorParser.networkCategory(new ConnectException("Connection refused")));

        ApiFailure io = ApiErrorParser.network(new IOException(), true, true);
        assertTrue(io.isNetworkError());
        assertEquals("No network connection is available. Connect and try again.",
                ApiErrorParser.network(new IOException(), false, true).message);
    }

    @Test
    public void distinguishesMalformedPayloadAndKeepsReleaseMessagesGeneric() {
        ApiFailure malformed = ApiErrorParser.network(new JsonSyntaxException("sensitive response body"), true, true);
        assertEquals("MALFORMED_RESPONSE",
                ApiErrorParser.networkCategory(new JsonSyntaxException("malformed")));
        assertTrue(malformed.message.contains("unreadable response"));

        ApiFailure production = ApiErrorParser.network(
                new UnknownHostException("private-host.internal"), true, false);
        assertEquals("TRAVIXA is temporarily unavailable. Please try again.", production.message);
        assertFalse(production.message.contains("private-host"));
    }
}
