package com.project.travixa.network;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.project.travixa.network.model.LoginRequest;
import com.project.travixa.network.model.RegisterRequest;
import com.project.travixa.security.TokenStorage;

import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * End-to-end verification of {@link AuthRepository} against the running
 * TRAVIXA Spring Boot backend.
 *
 * <p>These tests require the backend to be reachable at
 * {@link ApiConfig#BASE_URL}. When it is not reachable, every test is skipped
 * via a JUnit assumption instead of failing, so ordinary builds are not broken
 * by an offline backend.</p>
 *
 * <p>Registration tests create a throw-away customer account with a unique
 * e-mail address. No credentials or tokens are written to Logcat.</p>
 */
@RunWith(AndroidJUnit4.class)
public class AuthBackendIntegrationTest {

    private static final long CALL_TIMEOUT_SECONDS = 30;

    private static final String DEMO_EMAIL = "demo@travixa.com";
    private static final String DEMO_PASSWORD = "Demo@12345";

    private TokenStorage storage;
    private AuthRepository repository;

    @Before
    public void setUp() {
        Assume.assumeTrue(
                "Backend not reachable at " + ApiConfig.BASE_URL,
                isBackendReachable());

        Context context = ApplicationProvider.getApplicationContext();
        storage = TokenStorage.getInstance(context);
        storage.clearToken();
        repository = new AuthRepository(context);
    }

    @Test
    public void login_validCredentials_savesTokenAndReturnsCustomer() throws Exception {
        Waiter waiter = new Waiter();
        repository.login(new LoginRequest(DEMO_EMAIL, DEMO_PASSWORD), waiter);
        waiter.await();

        assertNull("Unexpected failure: " + describe(waiter.failure), waiter.failure);
        assertNotNull(waiter.success);
        assertNotNull(waiter.success.accessToken);
        assertFalse(waiter.success.accessToken.isEmpty());
        assertNotNull(waiter.success.user);
        assertEquals(DEMO_EMAIL, waiter.success.user.getEmail());
        assertEquals("CUSTOMER", waiter.success.user.getRole());

        // The token returned by the backend must be persisted and decryptable.
        assertEquals(waiter.success.accessToken, storage.getToken());
        assertEquals(waiter.success.accessToken, repository.getStoredToken());
        assertTrue(storage.hasToken());

        // Clean up: revoke the token server-side and clear local storage.
        Waiter logout = new Waiter();
        repository.logout(logout);
        logout.await();
        assertFalse(storage.hasToken());
    }

    @Test
    public void login_invalidCredentials_returns401AndSavesNothing() throws Exception {
        Waiter waiter = new Waiter();
        repository.login(new LoginRequest(DEMO_EMAIL, "DefinitelyWrong@1"), waiter);
        waiter.await();

        assertNull(waiter.success);
        assertNotNull(waiter.failure);
        assertEquals(401, waiter.failure.status);
        assertFalse(storage.hasToken());
        assertNull(storage.getToken());
    }

    @Test
    public void register_newCustomer_succeedsWithoutToken_andDuplicateConflicts()
            throws Exception {
        String email = "a04.instrumented" + System.currentTimeMillis() + "@travixa.com";
        RegisterRequest request =
                new RegisterRequest("A04 Instrumented", email, "Instrumented@12345");

        Waiter first = new Waiter();
        repository.register(request, first);
        first.await();

        assertNull("Unexpected failure: " + describe(first.failure), first.failure);
        assertNotNull(first.success);
        assertNotNull(first.success.user);
        assertEquals(email, first.success.user.getEmail());
        assertEquals("CUSTOMER", first.success.user.getRole());
        // Registration must not issue or persist a token.
        assertNull(first.success.accessToken);
        assertFalse(storage.hasToken());

        Waiter duplicate = new Waiter();
        repository.register(request, duplicate);
        duplicate.await();

        assertNull(duplicate.success);
        assertNotNull(duplicate.failure);
        assertEquals(409, duplicate.failure.status);
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private static String describe(AuthResult.Failure failure) {
        return failure == null ? "none" : failure.status + " " + failure.message;
    }

    private static boolean isBackendReachable() {
        HttpURLConnection connection = null;
        try {
            URL url = new URL(ApiConfig.BASE_URL + "destinations");
            connection = (HttpURLConnection) url.openConnection();
            connection.setConnectTimeout(5000);
            connection.setReadTimeout(5000);
            connection.setRequestMethod("GET");
            return connection.getResponseCode() > 0;
        } catch (Exception e) {
            return false;
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    /** Blocking callback holder for asynchronous repository calls. */
    private static final class Waiter implements AuthRepository.AuthCallback {

        private final CountDownLatch latch = new CountDownLatch(1);

        volatile AuthResult.Success success;
        volatile AuthResult.Failure failure;

        @Override
        public void onSuccess(AuthResult.Success result) {
            success = result;
            latch.countDown();
        }

        @Override
        public void onFailure(AuthResult.Failure error) {
            failure = error;
            latch.countDown();
        }

        void await() throws InterruptedException {
            assertTrue(
                    "Repository callback was not invoked within "
                            + CALL_TIMEOUT_SECONDS + " seconds",
                    latch.await(CALL_TIMEOUT_SECONDS, TimeUnit.SECONDS));
        }
    }
}
