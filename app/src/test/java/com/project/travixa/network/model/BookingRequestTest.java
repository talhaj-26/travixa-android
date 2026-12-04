package com.project.travixa.network.model;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.junit.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Guards the booking contract: only the fields the backend accepts may ever
 * leave the device. Customer identity, status, reference and prices are
 * server-derived and must never be sent.
 */
public class BookingRequestTest {

    @Test
    public void serializesOnlyBackendAcceptedFields() {
        BookingRequest request = new BookingRequest(21L, "2026-12-01", "2026-12-03", 2, 1);

        JsonObject json = JsonParser.parseString(new Gson().toJson(request)).getAsJsonObject();
        Set<String> keys = new HashSet<>(json.keySet());

        assertEquals(new HashSet<>(Arrays.asList(
                "roomId", "checkInDate", "checkOutDate", "guestCount", "roomQuantity")), keys);
        assertEquals(21L, json.get("roomId").getAsLong());
        assertEquals("2026-12-01", json.get("checkInDate").getAsString());
        assertEquals("2026-12-03", json.get("checkOutDate").getAsString());
        assertEquals(2, json.get("guestCount").getAsInt());
        assertEquals(1, json.get("roomQuantity").getAsInt());
    }

    @Test
    public void neverSendsTrustedPricingOrOwnershipFields() {
        String payload = new Gson().toJson(
                new BookingRequest(21L, "2026-12-01", "2026-12-03", 2, 1));

        for (String forbidden : new String[]{
                "customerId", "userId", "status", "bookingReference",
                "totalAmount", "subtotal", "pricePerNight", "totalNights"}) {
            assertFalse("Payload must not contain " + forbidden,
                    payload.contains(forbidden));
        }
        assertTrue(payload.startsWith("{"));
    }
}
