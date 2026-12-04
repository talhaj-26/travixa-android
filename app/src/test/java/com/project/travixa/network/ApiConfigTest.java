package com.project.travixa.network;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

/** Covers supported development endpoints and production URL validation. */
public class ApiConfigTest {
    @Test
    public void acceptsEmulatorAndUsbDevelopmentEndpoints() {
        assertEquals("http://10.0.2.2:8082/api/",
                ApiConfig.validateBaseUrl("http://10.0.2.2:8082/api/", true));
        assertEquals("http://127.0.0.1:8082/api/",
                ApiConfig.validateBaseUrl("http://127.0.0.1:8082/api/", true));
    }

    @Test
    public void acceptsConfigurableLanAndHttpsEndpoints() {
        assertEquals("http://travixa-laptop.lan:8082/api/",
                ApiConfig.validateBaseUrl("http://travixa-laptop.lan:8082/api/", true));
        assertEquals("https://api.travixa.example/api/",
                ApiConfig.validateBaseUrl("https://api.travixa.example/api/", false));
    }

    @Test
    public void rejectsMissingSlashWrongApiPrefixAndReleaseHttp() {
        assertThrows(IllegalArgumentException.class,
                () -> ApiConfig.validateBaseUrl("http://10.0.2.2:8082/api", true));
        assertThrows(IllegalArgumentException.class,
                () -> ApiConfig.validateBaseUrl("http://10.0.2.2:8082/", true));
        assertThrows(IllegalArgumentException.class,
                () -> ApiConfig.validateBaseUrl("http://api.travixa.example/api/", false));
    }

    @Test
    public void selectedOriginIsUsedForUploadPaths() {
        assertTrue(ApiConfig.origin().endsWith("/"));
        assertTrue(ImageUrls.resolve("/uploads/example.jpg").startsWith(ApiConfig.origin()));
    }
}
