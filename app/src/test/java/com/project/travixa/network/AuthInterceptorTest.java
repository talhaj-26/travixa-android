package com.project.travixa.network;

import com.project.travixa.security.TokenStore;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.JUnit4;

import java.io.IOException;

import okhttp3.Interceptor;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

/**
 * Unit tests for {@link AuthInterceptor}.
 *
 * <p>These tests use hand-written fakes (no Mockito dependency) to verify
 * bearer-token attachment and auth-endpoint exclusion.</p>
 */
@RunWith(JUnit4.class)
public class AuthInterceptorTest {

    private static final String TEST_TOKEN = "test-access-token-12345";

    private FakeTokenStore tokenStore;
    private AuthInterceptor interceptor;

    @Before
    public void setUp() {
        tokenStore = new FakeTokenStore();
        interceptor = new AuthInterceptor(null, tokenStore);
    }

    @Test
    public void protectedRequestGetsBearerToken() throws Exception {
        tokenStore.setToken(TEST_TOKEN);

        Request request = new Request.Builder()
                .url("http://api.test/api/bookings/my")
                .get()
                .build();

        FakeChain chain = new FakeChain(request);
        interceptor.intercept(chain);

        assertEquals("Bearer " + TEST_TOKEN, chain.proceededRequest().header("Authorization"));
    }

    @Test
    public void protectedRequestWithoutTokenHasNoAuthHeader() throws Exception {
        tokenStore.setToken(null);

        Request request = new Request.Builder()
                .url("http://api.test/api/bookings/my")
                .get()
                .build();

        FakeChain chain = new FakeChain(request);
        interceptor.intercept(chain);

        assertNull(chain.proceededRequest().header("Authorization"));
    }

    @Test
    public void publicBrowsingEndpointsDoNotGetStoredToken() throws Exception {
        tokenStore.setToken(TEST_TOKEN);

        String[] publicUrls = {
                "http://api.test/api/destinations",
                "http://api.test/api/accommodations/2",
                "http://api.test/api/rooms/3"
        };
        for (String url : publicUrls) {
            Request request = new Request.Builder().url(url).get().build();
            FakeChain chain = new FakeChain(request);

            interceptor.intercept(chain);

            assertNull("Public request should not carry an expired token: " + url,
                    chain.proceededRequest().header("Authorization"));
        }
    }

    @Test
    public void loginEndpointDoesNotGetToken() throws Exception {
        tokenStore.setToken(TEST_TOKEN);

        Request request = new Request.Builder()
                .url("http://api.test/api/auth/login")
                .post(okhttp3.RequestBody.create(null, new byte[0]))
                .build();

        FakeChain chain = new FakeChain(request);
        interceptor.intercept(chain);

        assertNull(chain.proceededRequest().header("Authorization"));
    }

    @Test
    public void registerEndpointDoesNotGetToken() throws Exception {
        tokenStore.setToken(TEST_TOKEN);

        Request request = new Request.Builder()
                .url("http://api.test/api/auth/register")
                .post(okhttp3.RequestBody.create(null, new byte[0]))
                .build();

        FakeChain chain = new FakeChain(request);
        interceptor.intercept(chain);

        assertNull(chain.proceededRequest().header("Authorization"));
    }

    // ------------------------------------------------------------------
    // Test doubles
    // ------------------------------------------------------------------

    /** In-memory TokenStore fake for unit testing (no Android Keystore). */
    private static class FakeTokenStore implements TokenStore {
        private String token;

        void setToken(String token) {
            this.token = token;
        }

        @Override
        public void saveToken(String token) {
            this.token = token;
        }

        @Override
        public String getToken() {
            return token;
        }

        @Override
        public void clearToken() {
            this.token = null;
        }

        @Override
        public boolean hasToken() {
            return token != null && !token.isEmpty();
        }
    }

    private static class FakeChain implements Interceptor.Chain {
        private final Request originalRequest;
        private Request proceededRequest;

        FakeChain(Request request) {
            this.originalRequest = request;
        }

        @Override
        public Request request() {
            return originalRequest;
        }

        /** Returns the request that was passed to proceed() by the interceptor. */
        Request proceededRequest() {
            return proceededRequest;
        }

        @Override
        public Response proceed(Request request) throws IOException {
            this.proceededRequest = request;
            return new Response.Builder()
                    .request(request)
                    .protocol(okhttp3.Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(ResponseBody.create(null, new byte[0]))
                    .build();
        }

        @Override
        public okhttp3.Connection connection() {
            return null;
        }

        @Override
        public okhttp3.Call call() {
            return null;
        }

        @Override
        public int connectTimeoutMillis() {
            return 0;
        }

        @Override
        public okhttp3.Interceptor.Chain withConnectTimeout(int timeout, java.util.concurrent.TimeUnit unit) {
            throw new UnsupportedOperationException();
        }

        @Override
        public int readTimeoutMillis() {
            return 0;
        }

        @Override
        public okhttp3.Interceptor.Chain withReadTimeout(int timeout, java.util.concurrent.TimeUnit unit) {
            throw new UnsupportedOperationException();
        }

        @Override
        public int writeTimeoutMillis() {
            return 0;
        }

        @Override
        public okhttp3.Interceptor.Chain withWriteTimeout(int timeout, java.util.concurrent.TimeUnit unit) {
            throw new UnsupportedOperationException();
        }
    }
}
