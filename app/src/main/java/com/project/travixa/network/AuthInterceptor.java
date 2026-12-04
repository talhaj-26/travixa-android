package com.project.travixa.network;

import android.content.Context;
import java.io.IOException;

import okhttp3.Interceptor;
import okhttp3.Request;
import okhttp3.Response;

import com.project.travixa.security.TokenStore;
import com.project.travixa.security.TokenStorage;

public class AuthInterceptor implements Interceptor {

    private final TokenStore tokenStore;

    public AuthInterceptor(Context context) {
        this.tokenStore = TokenStorage.getInstance(context);
    }

    AuthInterceptor(Context context, TokenStore tokenStore) {
        this.tokenStore = tokenStore;
    }

    @Override
    public Response intercept(Chain chain) throws IOException {
        Request original = chain.request();

        // Never attach a bearer token to authentication endpoints.
        String path = original.url().encodedPath();
        // Public browsing must remain usable while startup validation is
        // resolving an expired token. The backend rejects invalid bearer
        // tokens before applying its public-route rules, so omit credentials
        // entirely from these requests.
        if (isAuthEndpoint(path) || isPublicBrowsingEndpoint(path)) {
            return chain.proceed(original);
        }

        String token = tokenStore.getToken();
        Request.Builder builder = original.newBuilder();

        if (token != null && !token.isEmpty()) {
            builder.header("Authorization", "Bearer " + token);
        }

        return chain.proceed(builder.build());
    }

    private static boolean isAuthEndpoint(String path) {
        return path != null &&
                (path.contains("/auth/login") || path.contains("/auth/register"));
    }

    private static boolean isPublicBrowsingEndpoint(String path) {
        return isUnder(path, "/api/destinations")
                || isUnder(path, "/api/accommodations")
                || isUnder(path, "/api/rooms")
                || isUnder(path, "/uploads");
    }

    private static boolean isUnder(String path, String root) {
        return path != null && (path.equals(root) || path.startsWith(root + "/"));
    }
}
