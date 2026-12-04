package com.project.travixa.security;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.lang.reflect.Field;
import java.util.Map;

/**
 * On-device verification of {@link TokenStorage}.
 *
 * <p>These tests exercise the real Android Keystore and the real
 * {@code SharedPreferences} file, so they must run on a device or emulator
 * ({@code gradlew :app:connectedDebugAndroidTest}).</p>
 */
@RunWith(AndroidJUnit4.class)
public class TokenStorageInstrumentedTest {

    private static final String PREFS_NAME = "travixa_secure_prefs";

    private Context context;
    private TokenStorage storage;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        storage = TokenStorage.getInstance(context);
        storage.clearToken();
    }

    @Test
    public void saveThenGet_decryptsToOriginalToken() {
        String token = "instrumented.token.value.0123456789";

        storage.saveToken(token);

        assertTrue(storage.hasToken());
        assertEquals(token, storage.getToken());
        // A second read must decrypt again from the same stored ciphertext.
        assertEquals(token, storage.getToken());
    }

    @Test
    public void persistedToken_survivesStorageRecreation() throws Exception {
        String token = "persisted-across-app-restart-token";
        storage.saveToken(token);

        // Recreate the storage wrapper while retaining the real preferences
        // file and Android Keystore key, as happens after a process restart.
        Field instance = TokenStorage.class.getDeclaredField("instance");
        instance.setAccessible(true);
        instance.set(null, null);
        TokenStorage recreated = TokenStorage.getInstance(context);

        assertTrue(recreated.hasToken());
        assertEquals(token, recreated.getToken());
    }

    @Test
    public void persistedPreferences_containNoPlaintextToken() {
        String token = "PLAINTEXT-MUST-NOT-APPEAR-1234567890";

        storage.saveToken(token);

        SharedPreferences prefs =
                context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        Map<String, ?> values = prefs.getAll();
        assertFalse("Expected encrypted values to be persisted", values.isEmpty());
        for (Map.Entry<String, ?> entry : values.entrySet()) {
            assertFalse(
                    "Plaintext token leaked into preference '" + entry.getKey() + "'",
                    String.valueOf(entry.getValue()).contains(token));
        }
    }

    @Test
    public void clearToken_removesStoredData() {
        storage.saveToken("token-to-clear");

        assertTrue(storage.hasToken());

        storage.clearToken();

        assertFalse(storage.hasToken());
        assertNull(storage.getToken());
    }

    @Test
    public void noTokenStored_returnsNull() {
        assertFalse(storage.hasToken());
        assertNull(storage.getToken());
    }
}
