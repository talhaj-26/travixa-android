package com.project.travixa.network;

import android.content.Context;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.project.travixa.BuildConfig;

import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public final class RetrofitClient {

    private static final int CONNECT_TIMEOUT_SECONDS = 30;
    private static final int READ_TIMEOUT_SECONDS = 30;
    private static Retrofit retrofit;

    private RetrofitClient() {
        // Utility class: prevent instantiation.
    }

    public static Retrofit getInstance(Context context) {
        if (retrofit == null) {
            OkHttpClient.Builder httpClient = new OkHttpClient.Builder()
                    .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                    .readTimeout(READ_TIMEOUT_SECONDS, TimeUnit.SECONDS);

            // Authentication stays separate from diagnostics. The diagnostic
            // interceptor logs only host/status/timing, never paths or headers.
            httpClient.addInterceptor(new AuthInterceptor(context));

            if (BuildConfig.NETWORK_DIAGNOSTICS_ENABLED) {
                httpClient.addInterceptor(new NetworkDiagnostics.SafeLoggingInterceptor());
            }

            Gson gson = new GsonBuilder()
                    .setLenient()
                    .create();

            retrofit = new Retrofit.Builder()
                    .baseUrl(ApiConfig.BASE_URL)
                    .client(httpClient.build())
                    .addConverterFactory(GsonConverterFactory.create(gson))
                    .build();
        }
        return retrofit;
    }


}
