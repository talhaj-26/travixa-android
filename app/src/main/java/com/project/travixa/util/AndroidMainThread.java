package com.project.travixa.util;

import android.os.Handler;
import android.os.Looper;

/** Production {@link MainThread} backed by the Android main looper. */
public final class AndroidMainThread implements MainThread {

    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    public void post(Runnable action) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            action.run();
        } else {
            handler.post(action);
        }
    }
}
