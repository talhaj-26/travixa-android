package com.project.travixa.util;

/**
 * Abstraction over "run this on the main thread" so that session logic can be
 * unit-tested on the JVM without Android's {@code Looper}.
 */
public interface MainThread {

    void post(Runnable action);
}
