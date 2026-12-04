package com.project.travixa.network;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.util.Log;

import com.project.travixa.BuildConfig;

import java.io.IOException;
import java.util.Locale;

import okhttp3.Interceptor;
import okhttp3.Request;
import okhttp3.Response;


public final class NetworkDiagnostics {
    private static final String TAG = "TravixaNetwork";

    private NetworkDiagnostics() { }
    public static boolean hasActiveNetwork(Context context) {
        if (context == null) return true;
        try {
            ConnectivityManager manager = (ConnectivityManager)
                    context.getApplicationContext().getSystemService(Context.CONNECTIVITY_SERVICE);
            if (manager == null) return true;
            Network active = manager.getActiveNetwork();
            if (active == null) return false;
            NetworkCapabilities capabilities = manager.getNetworkCapabilities(active);
            if (capabilities == null) return false;
            return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    || capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                    || capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
                    || capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
                    || capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN);
        } catch (RuntimeException unavailable) {
            // If Android cannot report connectivity, let the real API call
            // decide reachability instead of falsely claiming the device is offline.
            return true;
        }
    }

    public static void logFailure(Context context, Throwable throwable) {
        if (context == null || !BuildConfig.NETWORK_DIAGNOSTICS_ENABLED) return;
        String category = ApiErrorParser.networkCategory(throwable);
        Log.d(TAG, "API failure category=" + category + " origin=" + ApiConfig.origin());
    }

    public static final class SafeLoggingInterceptor implements Interceptor {
        @Override
        public Response intercept(Chain chain) throws IOException {
            Request request = chain.request();
            long startNanos = System.nanoTime();
            Response response = chain.proceed(request);
            if (BuildConfig.NETWORK_DIAGNOSTICS_ENABLED) {
                long elapsedMillis = (System.nanoTime() - startNanos) / 1_000_000L;
                Log.d(TAG, String.format(Locale.ROOT, "%s host=%s status=%d durationMs=%d",
                        request.method(), request.url().host(), response.code(), elapsedMillis));
            }
            return response;
        }
    }
}
