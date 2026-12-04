package com.project.travixa.ui.common;

import android.content.Intent;
import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.project.travixa.session.SessionManager;
import com.project.travixa.ui.auth.LoginActivity;
import com.project.travixa.util.ThemeSettings;

/** Base activity that enables edge-to-edge drawing for every TRAVIXA screen. */
public abstract class BaseActivity extends AppCompatActivity {

    private SessionManager pendingSession;
    private SessionManager.SessionListener pendingListener;
    private Runnable pendingAction;
    private ActivityResultLauncher<Intent> pendingLoginLauncher;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        ThemeSettings.apply(this);
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
    }

    protected void openLogin() {
        startActivity(LoginActivity.intent(this));
    }

    /**
     * Runs {@code onReady} once a verified customer session exists. When no
     * token is present the login screen is launched. While the startup
     * {@code /auth/me} check is still in flight, the action waits for the
     * result instead of incorrectly treating a valid session as a guest.
     */
    protected void requireSession(SessionManager session,
                                  ActivityResultLauncher<Intent> loginLauncher,
                                  Runnable onReady) {
        SessionManager.State state = session.getState();
        if (state == SessionManager.State.UNKNOWN) {
            session.initialize();
            state = session.getState();
        }
        if (state == SessionManager.State.AUTHENTICATED) {
            onReady.run();
            return;
        }
        if (state == SessionManager.State.CHECKING) {
            pendingSession = session;
            pendingAction = onReady;
            pendingLoginLauncher = loginLauncher;
            if (pendingListener == null) {
                pendingListener = (newState, user) -> onPendingSession(newState);
                session.addListener(pendingListener);
            }
            return;
        }
        loginLauncher.launch(LoginActivity.intent(this));
    }

    private void onPendingSession(SessionManager.State state) {
        if (state == SessionManager.State.CHECKING || state == SessionManager.State.UNKNOWN) {
            return;
        }
        SessionManager session = pendingSession;
        if (session != null && pendingListener != null) {
            session.removeListener(pendingListener);
        }
        pendingListener = null;
        pendingSession = null;

        Runnable action = pendingAction;
        pendingAction = null;
        ActivityResultLauncher<Intent> launcher = pendingLoginLauncher;
        pendingLoginLauncher = null;

        if (state == SessionManager.State.AUTHENTICATED) {
            if (action != null) {
                action.run();
            }
        } else if (launcher != null) {
            launcher.launch(LoginActivity.intent(this));
        }
    }

    @Override
    protected void onDestroy() {
        if (pendingSession != null && pendingListener != null) {
            pendingSession.removeListener(pendingListener);
        }
        pendingSession = null;
        pendingListener = null;
        pendingAction = null;
        pendingLoginLauncher = null;
        super.onDestroy();
    }
}
