package com.project.travixa.data.cloud;

import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

/**
 * Guarantees a Firebase identity before any Firestore or Storage access.
 *
 * <p>The deployed Firestore rules require an authenticated principal, so the
 * catalogue backup and cloud profile features cannot work with a cold
 * {@link FirebaseAuth}. Anonymous sign-in is the only provider that can be
 * established without inventing credentials, and it is used strictly for
 * device-scoped cloud access. It is never treated as a TRAVIXA account and it
 * never grants access to protected Spring Boot endpoints.</p>
 */
public final class FirebaseAuthGate {

    /** Receives the ready Firebase identity or a user-safe failure message. */
    public interface Callback {
        void onReady(FirebaseUser user);
        void onFailure(String message);
    }

    private static final Object LOCK = new Object();
    private static Task<?> pendingSignIn;

    private FirebaseAuthGate() {
        // Utility class.
    }

    /** @return the current Firebase user, or {@code null} when unavailable. */
    public static FirebaseUser currentUser() {
        try {
            return FirebaseAuth.getInstance().getCurrentUser();
        } catch (RuntimeException notConfigured) {
            return null;
        }
    }

    /** @return the Firebase UID, or {@code null} when no identity exists yet. */
    public static String uid() {
        FirebaseUser user = currentUser();
        return user == null ? null : user.getUid();
    }

    /**
     * Runs the callback with an authenticated Firebase user, signing in
     * anonymously once if necessary. Concurrent callers share one sign-in.
     */
    public static void ensure(Callback callback) {
        if (callback == null) {
            return;
        }
        FirebaseUser existing = currentUser();
        if (existing != null) {
            callback.onReady(existing);
            return;
        }
        synchronized (LOCK) {
            if (pendingSignIn == null) {
                try {
                    pendingSignIn = FirebaseAuth.getInstance().signInAnonymously();
                } catch (RuntimeException unavailable) {
                    callback.onFailure("Cloud access is not configured on this build.");
                    return;
                }
            }
            pendingSignIn.addOnCompleteListener(task -> {
                synchronized (LOCK) {
                    pendingSignIn = null;
                }
                FirebaseUser user = currentUser();
                if (task.isSuccessful() && user != null) {
                    callback.onReady(user);
                } else {
                    callback.onFailure("Cloud access is unavailable. Check your connection.");
                }
            });
        }
    }

    /** Signs out the device-scoped cloud identity, e.g. on account switch. */
    public static void signOut() {
        try {
            FirebaseAuth.getInstance().signOut();
        } catch (RuntimeException ignored) {
            // Firebase not configured; nothing to clear.
        }
    }
}
