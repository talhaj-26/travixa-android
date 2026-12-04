package com.project.travixa.network;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

/**
 * Verifies that backend image paths resolve against the backend host root
 * rather than the {@code /api/} prefix.
 */
public class ImageUrlsTest {

    @Test
    public void resolvesUploadsPathAgainstHostRoot() {
        assertEquals(configuredOrigin() + "/uploads/abc.jpg", ImageUrls.resolve("/uploads/abc.jpg"));
    }

    @Test
    public void resolvesRelativePathWithoutLeadingSlash() {
        assertEquals(configuredOrigin() + "/uploads/abc.jpg", ImageUrls.resolve("uploads/abc.jpg"));
    }

    @Test
    public void keepsAbsoluteHttpUrlsUntouched() {
        assertEquals("https://cdn.example.com/a.jpg",
                ImageUrls.resolve("https://cdn.example.com/a.jpg"));
        assertEquals("http://cdn.example.com/a.jpg",
                ImageUrls.resolve("http://cdn.example.com/a.jpg"));
    }

    @Test
    public void trimsWhitespace() {
        assertEquals(configuredOrigin() + "/uploads/abc.jpg", ImageUrls.resolve("  /uploads/abc.jpg  "));
    }

    @Test
    public void returnsNullForMissingPath() {
        assertNull(ImageUrls.resolve(null));
        assertNull(ImageUrls.resolve(""));
        assertNull(ImageUrls.resolve("   "));
    }

    private static String configuredOrigin() {
        String origin = ApiConfig.origin();
        return origin.substring(0, origin.length() - 1);
    }
}
