package com.project.travixa.session;

import android.content.Context;

import com.project.travixa.network.ApiFailure;
import com.project.travixa.network.AuthRepository;
import com.project.travixa.network.AuthResult;
import com.project.travixa.network.model.UserResponse;
import com.project.travixa.util.AndroidMainThread;
import com.project.travixa.util.MainThread;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public final class SessionManager {

    public enum State {
        UNKNOWN,
        CHECKING,
        GUEST,
        AUTHENTICATED
    }

    public interface SessionListener {
        void onSessionChanged(State state, UserResponse user);
    }

    public interface LogoutCallback {
        void onComplete(boolean serverRevoked);
    }

    private static volatile SessionManager instance;

    private final AuthRepository authRepository;
    private final MainThread mainThread;
    private final List<SessionListener> listeners = new CopyOnWriteArrayList<>();

    private volatile State state = State.UNKNOWN;
    private volatile UserResponse user;
    private volatile String lastError;
    private volatile boolean checkInFlight;
    private volatile int generation;

    public SessionManager(AuthRepository authRepository, MainThread mainThread) {
        this.authRepository = authRepository;
        this.mainThread = mainThread;
    }

    public static SessionManager get(Context context) {
        if (instance == null) {
            synchronized (SessionManager.class) {
                if (instance == null) {
                    instance = new SessionManager(
                            new AuthRepository(context),
                            new AndroidMainThread());
                }
            }
        }
        return instance;
    }

    // ------------------------------------------------------------------
    // Startup validation
    // ------------------------------------------------------------------

    /**
     * Validates an existing token once at app startup. Safe to call from every
     * activity: repeated calls while a check is running are ignored.
     */
    public void initialize() {
        if (state != State.UNKNOWN) {
            return;
        }
        refresh();
    }

    /**
     * Re-checks the stored token. Used by the "retry session check" action
     * after a transport failure.
     */
    public void refresh() {
        if (checkInFlight) {
            return;
        }
        if (!authRepository.hasStoredToken()) {
            setState(State.GUEST, null, null);
            return;
        }
        checkInFlight = true;
        final int requestGeneration = ++generation;
        setState(State.CHECKING, null, null);

        authRepository.me(new AuthRepository.AuthCallback() {
            @Override
            public void onSuccess(AuthResult.Success result) {
                mainThread.post(() -> {
                    if (requestGeneration != generation) {
                        return;
                    }
                    checkInFlight = false;
                    setState(State.AUTHENTICATED, result.user, null);
                });
            }

            @Override
            public void onFailure(AuthResult.Failure error) {
                mainThread.post(() -> {
                    if (requestGeneration != generation) {
                        return;
                    }
                    checkInFlight = false;
                    if (error.status == 401 || error.status == 403) {
                        // Expired or revoked token: clear it and stay guest.
                        authRepository.clearStoredToken();
                        setState(State.GUEST, null,
                                "Your session has expired. Please sign in again.");
                    } else {
                        // Transport/server failure: keep the token for a retry
                        // but do not expose an unverified authenticated state.
                        setState(State.GUEST, null, error.message);
                    }
                });
            }
        });
    }

    // ------------------------------------------------------------------
    // State transitions
    // ------------------------------------------------------------------

    /** Called after a successful login. */
    public void onLoginSuccess(UserResponse authenticatedUser) {
        generation++;
        checkInFlight = false;
        setState(State.AUTHENTICATED, authenticatedUser, null);
    }

    /**
     * Called when any protected request returns 401: the token is stale, so it
     * is cleared and the app falls back to guest mode.
     */
    public void handleUnauthorized() {
        generation++;
        checkInFlight = false;
        authRepository.clearStoredToken();
        setState(State.GUEST, null, "Your session has expired. Please sign in again.");
    }

    /**
     * Clears the local session and asks the backend to revoke the token. The
     * local state is always cleared, even when the server is unreachable.
     */
    public void logout(LogoutCallback callback) {
        generation++;
        checkInFlight = false;

        if (!authRepository.hasStoredToken()) {
            authRepository.clearStoredToken();
            setState(State.GUEST, null, null);
            if (callback != null) {
                callback.onComplete(false);
            }
            return;
        }

        authRepository.logout(new AuthRepository.AuthCallback() {
            @Override
            public void onSuccess(AuthResult.Success result) {
                authRepository.clearStoredToken();
                setState(State.GUEST, null, null);
                mainThread.post(() -> {
                    if (callback != null) {
                        callback.onComplete(true);
                    }
                });
            }

            @Override
            public void onFailure(AuthResult.Failure error) {
                // AuthRepository already clears the token on every path; do it
                // again defensively so local logout never depends on the server.
                authRepository.clearStoredToken();
                setState(State.GUEST, null, null);
                mainThread.post(() -> {
                    if (callback != null) {
                        callback.onComplete(false);
                    }
                });
            }
        });
    }

    // ------------------------------------------------------------------
    // Accessors
    // ------------------------------------------------------------------

    public State getState() {
        return state;
    }

    public UserResponse getUser() {
        return user;
    }

    public String getLastError() {
        return lastError;
    }

    public boolean isAuthenticated() {
        return state == State.AUTHENTICATED;
    }

    public boolean isGuest() {
        return state == State.GUEST;
    }

    public boolean isChecking() {
        return state == State.CHECKING;
    }

    // ------------------------------------------------------------------
    // Listener management
    // ------------------------------------------------------------------

    public void addListener(SessionListener listener) {
        if (listener == null || listeners.contains(listener)) {
            return;
        }
        listeners.add(listener);
        mainThread.post(() -> listener.onSessionChanged(state, user));
    }

    public void removeListener(SessionListener listener) {
        if (listener != null) {
            listeners.remove(listener);
        }
    }

    private void setState(State newState, UserResponse newUser, String error) {
        state = newState;
        user = newUser;
        lastError = error;
        final State snapshotState = newState;
        final UserResponse snapshotUser = newUser;
        mainThread.post(() -> {
            for (SessionListener listener : listeners) {
                listener.onSessionChanged(snapshotState, snapshotUser);
            }
        });
    }
}
