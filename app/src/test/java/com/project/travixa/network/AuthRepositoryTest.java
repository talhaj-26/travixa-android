package com.project.travixa.network;

import com.google.gson.Gson;
import com.project.travixa.network.model.AccommodationResponse;
import com.project.travixa.network.model.AuthResponse;
import com.project.travixa.network.model.BookingRequest;
import com.project.travixa.network.model.BookingResponse;
import com.project.travixa.network.model.DestinationResponse;
import com.project.travixa.network.model.LoginRequest;
import com.project.travixa.network.model.MessageResponse;
import com.project.travixa.network.model.PaymentResponse;
import com.project.travixa.network.model.RegisterRequest;
import com.project.travixa.network.model.RoomResponse;
import com.project.travixa.network.model.UserResponse;
import com.project.travixa.session.SessionManager;
import com.project.travixa.security.TokenStore;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.JUnit4;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.Collections;
import java.util.List;

import okhttp3.MediaType;
import okhttp3.Request;
import okhttp3.ResponseBody;
import okio.Timeout;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Unit tests for {@link AuthRepository}.
 *
 * <p>Retrofit {@link Call} instances are simulated with hand-written fakes (no
 * extra test dependencies) so that each endpoint can deliver a controlled
 * success, HTTP error or network failure. {@link TokenStore} is faked to verify
 * token save/clear behaviour without Android Keystore.</p>
 *
 * <p>Response bodies are built by deserialising JSON with Gson, exactly as
 * Retrofit does in production. This verifies the real field names of the
 * backend contract rather than hand-built object graphs.</p>
 */
@RunWith(JUnit4.class)
public class AuthRepositoryTest {

    private static final MediaType JSON = MediaType.parse("application/json");

    /** Shape returned by POST /api/auth/login. */
    private static final String LOGIN_SUCCESS_JSON = "{"
            + "\"accessToken\":\"abc123token\","
            + "\"tokenType\":\"Bearer\","
            + "\"expiresInSeconds\":604800,"
            + "\"user\":{"
            + "\"id\":1,"
            + "\"fullName\":\"Demo Customer\","
            + "\"email\":\"demo@travixa.com\","
            + "\"role\":\"CUSTOMER\","
            + "\"createdAt\":\"2026-01-01T00:00:00Z\""
            + "}"
            + "}";

    /** Shape returned by POST /api/auth/register (no token). */
    private static final String REGISTER_SUCCESS_JSON = "{"
            + "\"id\":2,"
            + "\"fullName\":\"New User\","
            + "\"email\":\"newuser@travixa.com\","
            + "\"role\":\"CUSTOMER\","
            + "\"createdAt\":\"2026-01-01T00:00:00Z\""
            + "}";

    private final Gson gson = new Gson();

    private FakeTokenStore tokenStore;
    private FakeApiService apiService;
    private AuthRepository repository;

    @Before
    public void setUp() {
        tokenStore = new FakeTokenStore();
        apiService = new FakeApiService();
        repository = new AuthRepository(apiService, tokenStore);
    }

    // ------------------------------------------------------------------
    // Login tests
    // ------------------------------------------------------------------

    @Test
    public void login_success_savesTokenAndReturnsUser() {
        AuthResponse body = gson.fromJson(LOGIN_SUCCESS_JSON, AuthResponse.class);
        apiService.setLoginResponse(Response.success(body));

        AuthResultHolder holder = new AuthResultHolder();
        repository.login(new LoginRequest("demo@travixa.com", "Demo@12345"), holder);

        assertTrue(holder.success);
        assertFalse(holder.failure);
        assertNotNull(holder.result);

        // Token comes from the real JSON field "accessToken".
        assertEquals("abc123token", holder.result.accessToken);
        assertEquals("abc123token", tokenStore.getToken());
        assertTrue(tokenStore.hasToken());

        // User comes from the nested "user" object.
        assertNotNull(holder.result.user);
        assertEquals(Long.valueOf(1L), holder.result.user.getId());
        assertEquals("demo@travixa.com", holder.result.user.getEmail());
        assertEquals("Demo Customer", holder.result.user.getFullName());
        assertEquals("CUSTOMER", holder.result.user.getRole());
    }

    @Test
    public void login_invalidCredentials_returns401AndDoesNotSaveToken() {
        apiService.setLoginResponse(Response.error(401, ResponseBody.create(
                JSON, "{\"status\":401,\"message\":\"Invalid email or password.\"}")));

        AuthResultHolder holder = new AuthResultHolder();
        repository.login(new LoginRequest("demo@travixa.com", "wrong"), holder);

        assertTrue(holder.failure);
        assertNotNull(holder.error);
        assertEquals(401, holder.error.status);
        assertEquals("Invalid email or password.", holder.error.message);
        assertNull(tokenStore.getToken());
        assertFalse(tokenStore.hasToken());
    }

    @Test
    public void login_disabledAccount_returns403() {
        apiService.setLoginResponse(Response.error(403, ResponseBody.create(
                JSON, "{\"status\":403,\"message\":\"Account is disabled.\"}")));

        AuthResultHolder holder = new AuthResultHolder();
        repository.login(new LoginRequest("demo@travixa.com", "Demo@12345"), holder);

        assertTrue(holder.failure);
        assertEquals(403, holder.error.status);
        assertEquals("Account is disabled.", holder.error.message);
        assertNull(tokenStore.getToken());
    }

    @Test
    public void login_validationError_returns400MessageFromBody() {
        apiService.setLoginResponse(Response.error(400, ResponseBody.create(
                JSON, "{\"status\":400,\"message\":\"Email must be a valid address\"}")));

        AuthResultHolder holder = new AuthResultHolder();
        repository.login(new LoginRequest("not-an-email", "Demo@12345"), holder);

        assertTrue(holder.failure);
        assertEquals(400, holder.error.status);
        assertEquals("Email must be a valid address", holder.error.message);
    }

    @Test
    public void login_serverError_returns500FriendlyMessage() {
        apiService.setLoginResponse(Response.error(500, ResponseBody.create(JSON, "")));

        AuthResultHolder holder = new AuthResultHolder();
        repository.login(new LoginRequest("demo@travixa.com", "Demo@12345"), holder);

        assertTrue(holder.failure);
        assertEquals(500, holder.error.status);
        assertEquals(ApiErrorParser.defaultMessage(500), holder.error.message);
        assertNull(tokenStore.getToken());
    }

    @Test
    public void login_timeout_returnsFriendlyMessageAndDoesNotSaveToken() {
        apiService.setLoginException(new SocketTimeoutException("timeout"));

        AuthResultHolder holder = new AuthResultHolder();
        repository.login(new LoginRequest("demo@travixa.com", "Demo@12345"), holder);

        assertTrue(holder.failure);
        assertEquals(0, holder.error.status);
        assertEquals("The connection to the configured TRAVIXA backend timed out.", holder.error.message);
        assertNull(tokenStore.getToken());
    }

    @Test
    public void login_unknownHost_returnsFriendlyMessage() {
        apiService.setLoginException(new UnknownHostException("host"));

        AuthResultHolder holder = new AuthResultHolder();
        repository.login(new LoginRequest("demo@travixa.com", "Demo@12345"), holder);

        assertTrue(holder.failure);
        assertTrue(holder.error.message.contains("resolve the configured backend host"));
    }

    @Test
    public void login_emptyBody_isTreatedAsFailure() {
        apiService.setLoginResponse(Response.success(null));

        AuthResultHolder holder = new AuthResultHolder();
        repository.login(new LoginRequest("demo@travixa.com", "Demo@12345"), holder);

        assertTrue(holder.failure);
        assertNull(tokenStore.getToken());
    }

    @Test
    public void login_successWithoutToken_isTreatedAsFailureAndSavesNothing() {
        // A 2xx response whose body has no accessToken must never be treated
        // as an authenticated session.
        AuthResponse body = gson.fromJson(
                "{\"tokenType\":\"Bearer\",\"expiresInSeconds\":0,\"user\":null}",
                AuthResponse.class);
        apiService.setLoginResponse(Response.success(body));

        AuthResultHolder holder = new AuthResultHolder();
        repository.login(new LoginRequest("demo@travixa.com", "Demo@12345"), holder);

        assertTrue(holder.failure);
        assertEquals("Unexpected server response. Please try again.", holder.error.message);
        assertNull(tokenStore.getToken());
        assertFalse(tokenStore.hasToken());
    }

    @Test
    public void login_duplicateCalls_blocked() {
        apiService.setLoginPending();

        AuthResultHolder holder1 = new AuthResultHolder();
        repository.login(new LoginRequest("demo@travixa.com", "Demo@12345"), holder1);

        AuthResultHolder holder2 = new AuthResultHolder();
        repository.login(new LoginRequest("demo@travixa.com", "Demo@12345"), holder2);

        assertTrue(holder2.failure);
        assertEquals("Login already in progress", holder2.error.message);
        // The first call is still in flight, so it has not reported yet.
        assertFalse(holder1.success);
        assertFalse(holder1.failure);
    }

    // ------------------------------------------------------------------
    // Registration tests
    // ------------------------------------------------------------------

    @Test
    public void register_success_returnsUserWithoutToken() {
        UserResponse body = gson.fromJson(REGISTER_SUCCESS_JSON, UserResponse.class);
        apiService.setRegisterResponse(Response.success(body));

        AuthResultHolder holder = new AuthResultHolder();
        repository.register(
                new RegisterRequest("New User", "newuser@travixa.com", "NewPass@12345"), holder);

        assertTrue(holder.success);
        assertNotNull(holder.result);
        assertEquals(Long.valueOf(2L), holder.result.user.getId());
        assertEquals("newuser@travixa.com", holder.result.user.getEmail());
        assertEquals("CUSTOMER", holder.result.user.getRole());
        // Registration does not issue a token, so none may be stored.
        assertNull(holder.result.accessToken);
        assertNull(tokenStore.getToken());
        assertFalse(tokenStore.hasToken());
    }

    @Test
    public void register_duplicateEmail_returns409() {
        apiService.setRegisterResponse(Response.error(409, ResponseBody.create(
                JSON, "{\"status\":409,\"message\":\"Email is already registered.\"}")));

        AuthResultHolder holder = new AuthResultHolder();
        repository.register(
                new RegisterRequest("Dup User", "demo@travixa.com", "DupPass@12345"), holder);

        assertTrue(holder.failure);
        assertEquals(409, holder.error.status);
        assertEquals("Email is already registered.", holder.error.message);
        assertNull(tokenStore.getToken());
    }

    // ------------------------------------------------------------------
    // Current session tests
    // ------------------------------------------------------------------

    @Test
    public void me_success_returnsAuthenticatedCustomer() {
        UserResponse user = gson.fromJson(REGISTER_SUCCESS_JSON, UserResponse.class);
        apiService.setMeResponse(Response.success(user));

        AuthResultHolder holder = new AuthResultHolder();
        repository.me(holder);

        assertTrue(holder.success);
        assertNotNull(holder.result.user);
        assertEquals("newuser@travixa.com", holder.result.user.getEmail());
        assertEquals("CUSTOMER", holder.result.user.getRole());
    }

    @Test
    public void me_unauthorized_returns401() {
        apiService.setMeResponse(Response.error(401, ResponseBody.create(
                JSON, "{\"status\":401,\"message\":\"Invalid or expired bearer token\"}")));

        AuthResultHolder holder = new AuthResultHolder();
        repository.me(holder);

        assertTrue(holder.failure);
        assertEquals(401, holder.error.status);
    }

    @Test
    public void startupWithoutToken_continuesAsGuestWithoutCallingMe() {
        SessionManager session = new SessionManager(repository, Runnable::run);

        session.initialize();

        assertEquals(SessionManager.State.GUEST, session.getState());
        assertNull(session.getUser());
        assertFalse(tokenStore.hasToken());
        assertEquals(0, apiService.meCallCount);
    }

    @Test
    public void startupWithValidToken_loadsCustomerFromMe() {
        tokenStore.saveToken("valid-token");
        apiService.setMeResponse(Response.success(
                gson.fromJson(REGISTER_SUCCESS_JSON, UserResponse.class)));
        SessionManager session = new SessionManager(repository, Runnable::run);

        session.initialize();

        assertEquals(SessionManager.State.AUTHENTICATED, session.getState());
        assertEquals("newuser@travixa.com", session.getUser().getEmail());
        assertTrue(tokenStore.hasToken());
    }

    @Test
    public void startupWithExpiredToken_clearsTokenAndContinuesAsGuest() {
        tokenStore.saveToken("expired-token");
        apiService.setMeResponse(Response.error(401, ResponseBody.create(
                JSON, "{\"status\":401,\"message\":\"Invalid or expired bearer token\"}")));
        SessionManager session = new SessionManager(repository, Runnable::run);

        session.initialize();

        assertEquals(SessionManager.State.GUEST, session.getState());
        assertNull(session.getUser());
        assertFalse(tokenStore.hasToken());
    }

    @Test
    public void startupOffline_keepsTokenButLocksCustomerSession() {
        tokenStore.saveToken("saved-token");
        apiService.setMeException(new UnknownHostException("offline"));
        SessionManager session = new SessionManager(repository, Runnable::run);

        session.initialize();

        assertEquals(SessionManager.State.GUEST, session.getState());
        assertTrue(tokenStore.hasToken());
        assertNotNull(session.getLastError());
    }

    @Test
    public void sessionLogout_serverUnavailableStillClearsLocalSession() {
        tokenStore.saveToken("saved-token");
        apiService.setLogoutException(new IOException("offline"));
        SessionManager session = new SessionManager(repository, Runnable::run);
        session.onLoginSuccess(gson.fromJson(REGISTER_SUCCESS_JSON, UserResponse.class));
        boolean[] serverRevoked = {true};

        session.logout(revoked -> serverRevoked[0] = revoked);

        assertEquals(SessionManager.State.GUEST, session.getState());
        assertFalse(tokenStore.hasToken());
        assertFalse(serverRevoked[0]);
    }

    @Test
    public void sessionLogout_successReturnsToGuest() {
        tokenStore.saveToken("saved-token");
        apiService.setLogoutResponse(Response.success(new MessageResponse()));
        SessionManager session = new SessionManager(repository, Runnable::run);
        session.onLoginSuccess(gson.fromJson(REGISTER_SUCCESS_JSON, UserResponse.class));
        boolean[] serverRevoked = {false};

        session.logout(revoked -> serverRevoked[0] = revoked);

        assertEquals(SessionManager.State.GUEST, session.getState());
        assertFalse(tokenStore.hasToken());
        assertTrue(serverRevoked[0]);
        assertEquals(1, apiService.logoutCallCount);
    }

    @Test
    public void register_validationError_returns400() {
        apiService.setRegisterResponse(Response.error(400, ResponseBody.create(
                JSON, "{\"status\":400,\"message\":\"Password must be between 8 and 72 characters\"}")));

        AuthResultHolder holder = new AuthResultHolder();
        repository.register(new RegisterRequest("X", "newuser@travixa.com", "short"), holder);

        assertTrue(holder.failure);
        assertEquals(400, holder.error.status);
        assertEquals("Password must be between 8 and 72 characters", holder.error.message);
        assertTrue(holder.error.fieldErrors.isEmpty());
    }

    @Test
    public void register_validationError_exposesFieldMessages() {
        // Real backend validation shape (GlobalExceptionHandler):
        // {"status":400,"message":"Validation failed","fieldErrors":{...}}
        apiService.setRegisterResponse(Response.error(400, ResponseBody.create(JSON,
                "{\"status\":400,\"message\":\"Validation failed\","
                        + "\"fieldErrors\":{"
                        + "\"password\":\"Password must be between 8 and 72 characters\","
                        + "\"email\":\"Email must be a valid address\""
                        + "}}")));

        AuthResultHolder holder = new AuthResultHolder();
        repository.register(new RegisterRequest("X", "not-an-email", "short"), holder);

        assertTrue(holder.failure);
        assertEquals(400, holder.error.status);
        assertEquals(2, holder.error.fieldErrors.size());
        assertEquals("Password must be between 8 and 72 characters",
                holder.error.fieldErrors.get("password"));
        assertEquals("Email must be a valid address",
                holder.error.fieldErrors.get("email"));
        assertTrue(holder.error.message.contains("password: "));
        assertTrue(holder.error.message.contains("email: "));
    }

    @Test
    public void login_validationError_exposesFieldMessages() {
        apiService.setLoginResponse(Response.error(400, ResponseBody.create(JSON,
                "{\"status\":400,\"message\":\"Validation failed\","
                        + "\"fieldErrors\":{\"email\":\"Email must be a valid address\"}}")));

        AuthResultHolder holder = new AuthResultHolder();
        repository.login(new LoginRequest("not-an-email", "Demo@12345"), holder);

        assertTrue(holder.failure);
        assertEquals(400, holder.error.status);
        assertEquals("Email must be a valid address",
                holder.error.fieldErrors.get("email"));
    }

    @Test
    public void register_networkFailure_returnsFriendlyMessage() {
        apiService.setRegisterException(new IOException("connection reset"));

        AuthResultHolder holder = new AuthResultHolder();
        repository.register(
                new RegisterRequest("New User", "newuser@travixa.com", "NewPass@12345"), holder);

        assertTrue(holder.failure);
        assertEquals("Network request failed. Check the connection and backend reachability.",
                holder.error.message);
    }

    @Test
    public void register_duplicateCalls_blocked() {
        apiService.setRegisterPending();

        AuthResultHolder holder1 = new AuthResultHolder();
        repository.register(
                new RegisterRequest("New User", "newuser@travixa.com", "NewPass@12345"), holder1);

        AuthResultHolder holder2 = new AuthResultHolder();
        repository.register(
                new RegisterRequest("New User", "newuser@travixa.com", "NewPass@12345"), holder2);

        assertTrue(holder2.failure);
        assertEquals("Registration already in progress", holder2.error.message);
    }

    // ------------------------------------------------------------------
    // Logout tests
    // ------------------------------------------------------------------

    @Test
    public void logout_success_clearsToken() {
        tokenStore.saveToken("some-token");
        assertTrue(tokenStore.hasToken());

        apiService.setLogoutResponse(Response.success(
                gson.fromJson("{\"message\":\"Logged out successfully\"}", MessageResponse.class)));

        AuthResultHolder holder = new AuthResultHolder();
        repository.logout(holder);

        assertTrue(holder.success);
        assertFalse(tokenStore.hasToken());
        assertNull(tokenStore.getToken());
    }

    @Test
    public void logout_noToken_returns401WithoutCallingServer() {
        AuthResultHolder holder = new AuthResultHolder();
        repository.logout(holder);

        assertTrue(holder.failure);
        assertEquals(401, holder.error.status);
        assertEquals("No token stored", holder.error.message);
        assertEquals(0, apiService.logoutCallCount);
    }

    @Test
    public void logout_serverError_stillClearsToken() {
        tokenStore.saveToken("some-token");

        apiService.setLogoutResponse(Response.error(401, ResponseBody.create(
                JSON, "{\"status\":401,\"message\":\"Invalid or expired token\"}")));

        AuthResultHolder holder = new AuthResultHolder();
        repository.logout(holder);

        assertTrue(holder.failure);
        // Local token is cleared even when the server rejects the token.
        assertFalse(tokenStore.hasToken());
        assertNull(tokenStore.getToken());
    }

    @Test
    public void logout_networkFailure_stillClearsToken() {
        tokenStore.saveToken("some-token");
        apiService.setLogoutException(new IOException("offline"));

        AuthResultHolder holder = new AuthResultHolder();
        repository.logout(holder);

        assertTrue(holder.failure);
        assertFalse(tokenStore.hasToken());
    }

    // ------------------------------------------------------------------
    // Test doubles
    // ------------------------------------------------------------------

    private static class FakeTokenStore implements TokenStore {
        private String token;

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

    private static class AuthResultHolder implements AuthRepository.AuthCallback {
        boolean success;
        boolean failure;
        AuthResult.Success result;
        AuthResult.Failure error;

        @Override
        public void onSuccess(AuthResult.Success result) {
            this.success = true;
            this.result = result;
        }

        @Override
        public void onFailure(AuthResult.Failure error) {
            this.failure = true;
            this.error = error;
        }
    }

    /**
     * Fake {@link ApiService} that returns a controllable {@link Call} per
     * endpoint. A {@code null} response with a {@code null} exception means the
     * call stays pending until {@link #completePending()} is invoked.
     */
    private static class FakeApiService implements ApiService {

        private Response<AuthResponse> loginResponse;
        private Throwable loginException;
        private boolean loginPending;

        private Response<UserResponse> registerResponse;
        private Throwable registerException;
        private boolean registerPending;

        private Response<MessageResponse> logoutResponse;
        private Throwable logoutException;

        private Response<UserResponse> meResponse;
        private Throwable meException;
        int meCallCount;

        private Response<List<RoomResponse>> roomsResponse =
                Response.success(Collections.<RoomResponse>emptyList());
        private Throwable roomsException;

        private Response<List<DestinationResponse>> destinationsResponse =
                Response.success(Collections.<DestinationResponse>emptyList());
        private Throwable destinationsException;

        private Response<DestinationResponse> destinationResponse;
        private Throwable destinationException;

        private Response<List<AccommodationResponse>> accommodationsResponse =
                Response.success(Collections.<AccommodationResponse>emptyList());
        private Throwable accommodationsException;

        private Response<AccommodationResponse> accommodationResponse;
        private Throwable accommodationException;

        int logoutCallCount;

        private FakeCall<AuthResponse> pendingLoginCall;

        void setLoginResponse(Response<AuthResponse> response) {
            this.loginResponse = response;
            this.loginException = null;
            this.loginPending = false;
        }

        void setLoginException(Throwable exception) {
            this.loginException = exception;
            this.loginResponse = null;
            this.loginPending = false;
        }

        void setLoginPending() {
            this.loginPending = true;
            this.loginResponse = null;
            this.loginException = null;
        }

        void setRegisterResponse(Response<UserResponse> response) {
            this.registerResponse = response;
            this.registerException = null;
            this.registerPending = false;
        }

        void setRegisterException(Throwable exception) {
            this.registerException = exception;
            this.registerResponse = null;
            this.registerPending = false;
        }

        void setRegisterPending() {
            this.registerPending = true;
            this.registerResponse = null;
            this.registerException = null;
        }

        void setLogoutResponse(Response<MessageResponse> response) {
            this.logoutResponse = response;
            this.logoutException = null;
        }

        void setLogoutException(Throwable exception) {
            this.logoutException = exception;
            this.logoutResponse = null;
        }

        void setMeResponse(Response<UserResponse> response) {
            this.meResponse = response;
            this.meException = null;
        }

        void setMeException(Throwable exception) {
            this.meException = exception;
            this.meResponse = null;
        }

        @Override
        public Call<AuthResponse> login(LoginRequest request) {
            pendingLoginCall = new FakeCall<>(loginResponse, loginException, loginPending);
            return pendingLoginCall;
        }

        @Override
        public Call<UserResponse> register(RegisterRequest request) {
            return new FakeCall<>(registerResponse, registerException, registerPending);
        }

        @Override
        public Call<MessageResponse> logout() {
            logoutCallCount++;
            return new FakeCall<>(logoutResponse, logoutException, false);
        }

        @Override
        public Call<UserResponse> me() {
            meCallCount++;
            return new FakeCall<>(meResponse, meException, false);
        }

        @Override
        public Call<List<DestinationResponse>> getDestinations() {
            return new FakeCall<>(destinationsResponse, destinationsException, false);
        }

        @Override
        public Call<DestinationResponse> getDestination(long id) {
            return new FakeCall<>(destinationResponse, destinationException, false);
        }

        @Override
        public Call<List<AccommodationResponse>> getAccommodationsForDestination(long destinationId) {
            return new FakeCall<>(accommodationsResponse, accommodationsException, false);
        }

        @Override
        public Call<List<AccommodationResponse>> getAccommodations() {
            return new FakeCall<>(accommodationsResponse, accommodationsException, false);
        }

        @Override
        public Call<AccommodationResponse> getAccommodation(long id) {
            return new FakeCall<>(accommodationResponse, accommodationException, false);
        }

        @Override
        public Call<List<RoomResponse>> getRooms(long accommodationId) {
            return new FakeCall<>(roomsResponse, roomsException, false);
        }

        @Override
        public Call<RoomResponse> getRoom(long id) {
            return new FakeCall<>(null, null, true);
        }

        @Override
        public Call<BookingResponse> createBooking(BookingRequest request) {
            return new FakeCall<>(null, null, true);
        }

        @Override
        public Call<List<BookingResponse>> getMyBookings() {
            return new FakeCall<>(null, null, true);
        }

        @Override
        public Call<BookingResponse> getBooking(long id) {
            return new FakeCall<>(null, null, true);
        }

        @Override
        public Call<BookingResponse> cancelBooking(long bookingId) {
            return new FakeCall<>(null, null, true);
        }

        @Override
        public Call<PaymentResponse> createDemoPayment(long bookingId) {
            return new FakeCall<>(null, null, true);
        }

        @Override
        public Call<ResponseBody> downloadInvoice(long bookingId) {
            return new FakeCall<>(null, null, true);
        }
    }

    /**
     * Fake {@link Call} that delivers its result synchronously inside
     * {@link #enqueue(Callback)}, mirroring Retrofit's contract of never
     * invoking the callback on the calling thread in production.
     */
    private static class FakeCall<T> implements Call<T> {

        private final Response<T> response;
        private final Throwable exception;
        private final boolean pending;

        FakeCall(Response<T> response, Throwable exception, boolean pending) {
            this.response = response;
            this.exception = exception;
            this.pending = pending;
        }

        @Override
        public Response<T> execute() throws IOException {
            if (exception instanceof IOException) {
                throw (IOException) exception;
            }
            if (exception != null) {
                throw new IOException(exception);
            }
            return response;
        }

        @Override
        public void enqueue(final Callback<T> callback) {
            if (pending) {
                return; // Never completes; used to test in-flight guarding.
            }
            if (exception != null) {
                callback.onFailure(this, exception);
            } else {
                callback.onResponse(this, response);
            }
        }

        @Override
        public boolean isExecuted() {
            return false;
        }

        @Override
        public void cancel() {
        }

        @Override
        public boolean isCanceled() {
            return false;
        }

        @Override
        public Call<T> clone() {
            return new FakeCall<>(response, exception, pending);
        }

        @Override
        public Request request() {
            return new Request.Builder().url("http://localhost/").build();
        }

        @Override
        public Timeout timeout() {
            return Timeout.NONE;
        }
    }
}
