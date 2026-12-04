package com.project.travixa.network;

import android.content.Context;

import com.google.gson.Gson;
import com.project.travixa.BuildConfig;
import com.project.travixa.network.model.ApiError;
import com.project.travixa.network.model.AuthResponse;
import com.project.travixa.network.model.LoginRequest;
import com.project.travixa.network.model.MessageResponse;
import com.project.travixa.network.model.RegisterRequest;
import com.project.travixa.network.model.UserResponse;
import com.project.travixa.security.TokenStore;
import com.project.travixa.security.TokenStorage;

import java.io.IOException;
import java.util.Collections;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class AuthRepository {

    public interface AuthCallback {
        void onSuccess(AuthResult.Success result);
        void onFailure(AuthResult.Failure error);
    }

    private final ApiService apiService;
    private final TokenStore tokenStore;
    private final Gson gson;
    private final Context context;

    private volatile boolean isLoggingIn = false;
    private volatile boolean isRegistering = false;
    private volatile boolean isLoggingOut = false;

    public AuthRepository(ApiService apiService, TokenStore tokenStore) {
        this(apiService, tokenStore, null);
    }

    private AuthRepository(ApiService apiService, TokenStore tokenStore, Context context) {
        this.apiService = apiService;
        this.tokenStore = tokenStore;
        this.gson = new Gson();
        this.context = context == null ? null : context.getApplicationContext();
    }

    public AuthRepository(Context context) {
        this(
                RetrofitClient.getInstance(context).create(ApiService.class),
                TokenStorage.getInstance(context),
                context
        );
    }

    // ------------------------------------------------------------------
    // Registration
    // ------------------------------------------------------------------

    public void register(RegisterRequest request, AuthCallback callback) {
        if (isRegistering) {
            callback.onFailure(new AuthResult.Failure(0, "Registration already in progress"));
            return;
        }
        isRegistering = true;

        apiService.register(request).enqueue(new Callback<UserResponse>() {
            @Override
            public void onResponse(Call<UserResponse> call, Response<UserResponse> response) {
                isRegistering = false;
                if (response.isSuccessful() && response.body() != null) {
                    // Registration does not issue a token.
                    callback.onSuccess(new AuthResult.Success(response.body(), null));
                } else {
                    callback.onFailure(parseError(response));
                }
            }

            @Override
            public void onFailure(Call<UserResponse> call, Throwable t) {
                isRegistering = false;
                callback.onFailure(new AuthResult.Failure(0, networkErrorMessage(t)));
            }
        });
    }

    // ------------------------------------------------------------------
    // Login
    // ------------------------------------------------------------------

    public void login(LoginRequest request, AuthCallback callback) {
        if (isLoggingIn) {
            callback.onFailure(new AuthResult.Failure(0, "Login already in progress"));
            return;
        }
        isLoggingIn = true;

        apiService.login(request).enqueue(new Callback<AuthResponse>() {
            @Override
            public void onResponse(Call<AuthResponse> call, Response<AuthResponse> response) {
                isLoggingIn = false;
                if (response.isSuccessful() && response.body() != null) {
                    AuthResponse authResponse = response.body();
                    String token = authResponse.getAccessToken();
                    if (token == null || token.isEmpty()) {
                        // A 2xx response without a token is malformed: never
                        // treat it as a successful authentication.
                        callback.onFailure(new AuthResult.Failure(
                                response.code(),
                                "Unexpected server response. Please try again."));
                        return;
                    }
                    tokenStore.saveToken(token);
                    callback.onSuccess(
                            new AuthResult.Success(authResponse.getUser(), token)
                    );
                } else {
                    callback.onFailure(parseError(response));
                }
            }

            @Override
            public void onFailure(Call<AuthResponse> call, Throwable t) {
                isLoggingIn = false;
                callback.onFailure(new AuthResult.Failure(0, networkErrorMessage(t)));
            }
        });
    }

    // ------------------------------------------------------------------
    // Logout
    // ------------------------------------------------------------------

    public void logout(AuthCallback callback) {
        if (isLoggingOut) {
            callback.onFailure(new AuthResult.Failure(0, "Logout already in progress"));
            return;
        }
        isLoggingOut = true;

        String token = tokenStore.getToken();
        if (token == null || token.isEmpty()) {
            isLoggingOut = false;
            callback.onFailure(new AuthResult.Failure(401, "No token stored"));
            return;
        }

        apiService.logout().enqueue(new Callback<MessageResponse>() {
            @Override
            public void onResponse(Call<MessageResponse> call, Response<MessageResponse> response) {
                isLoggingOut = false;
                // Always clear local token regardless of server response.
                tokenStore.clearToken();
                if (response.isSuccessful()) {
                    callback.onSuccess(new AuthResult.Success(null, null));
                } else {
                    callback.onFailure(new AuthResult.Failure(response.code(), "Logout failed"));
                }
            }

            @Override
            public void onFailure(Call<MessageResponse> call, Throwable t) {
                isLoggingOut = false;
                // Clear local token even on network failure.
                tokenStore.clearToken();
                callback.onFailure(new AuthResult.Failure(0, networkErrorMessage(t)));
            }
        });
    }

    // ------------------------------------------------------------------
    // Current user
    // ------------------------------------------------------------------

    public void me(AuthCallback callback) {
        apiService.me().enqueue(new Callback<UserResponse>() {
            @Override
            public void onResponse(Call<UserResponse> call, Response<UserResponse> response) {
                if (response.isSuccessful() && response.body() != null) {
                    callback.onSuccess(new AuthResult.Success(response.body(), null));
                } else {
                    callback.onFailure(parseError(response));
                }
            }

            @Override
            public void onFailure(Call<UserResponse> call, Throwable t) {
                callback.onFailure(new AuthResult.Failure(0, networkErrorMessage(t)));
            }
        });
    }

    // ------------------------------------------------------------------
    // Token storage helpers
    // ------------------------------------------------------------------

    public String getStoredToken() {
        return tokenStore.getToken();
    }

    public void clearStoredToken() {
        tokenStore.clearToken();
    }

    public boolean hasStoredToken() {
        return tokenStore.hasToken();
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------
    
    private AuthResult.Failure parseError(Response<?> response) {
        int status = response.code();
        if (status >= 500) {
            return new AuthResult.Failure(status, ApiErrorParser.defaultMessage(status));
        }
        String message = "Request failed";
        Map<String, String> fieldErrors = Collections.emptyMap();

        try {
            if (response.errorBody() != null) {
                String errorJson = response.errorBody().string();
                ApiError apiError = gson.fromJson(errorJson, ApiError.class);
                if (apiError != null) {
                    if (apiError.getFieldErrors() != null
                            && !apiError.getFieldErrors().isEmpty()) {
                        fieldErrors = apiError.getFieldErrors();
                        message = joinFieldErrors(fieldErrors);
                    } else if (apiError.getMessage() != null) {
                        message = apiError.getMessage();
                    }
                }
            }
        } catch (IOException ignored) {
            // Ignore body-read errors; fall back to status-based message.
        } catch (Exception ignored) {
            // Ignore parse errors.
        }

        // Map common status codes to friendly messages when the server
        // did not provide a meaningful one.
        switch (status) {
            case 400:
                if (message.equals("Request failed")) {
                    message = "Validation error. Please check your input.";
                }
                break;
            case 401:
                message = "Invalid email or password.";
                break;
            case 403:
                message = "Account is disabled.";
                break;
            case 409:
                message = "Email is already registered.";
                break;
        }

        return new AuthResult.Failure(status, message, fieldErrors);
    }

    private static String joinFieldErrors(Map<String, String> fieldErrors) {
        StringBuilder builder = new StringBuilder();
        for (Map.Entry<String, String> entry : fieldErrors.entrySet()) {
            if (builder.length() > 0) {
                builder.append("; ");
            }
            builder.append(entry.getKey()).append(": ").append(entry.getValue());
        }
        return builder.toString();
    }

    private String networkErrorMessage(Throwable t) {
        NetworkDiagnostics.logFailure(context, t);
        return ApiErrorParser.network(t,
                NetworkDiagnostics.hasActiveNetwork(context),
                BuildConfig.NETWORK_DIAGNOSTICS_ENABLED).message;
    }
}
