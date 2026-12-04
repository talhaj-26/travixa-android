package com.project.travixa.security;

public interface TokenStore {

    void saveToken(String token);

    String getToken();

    void clearToken();

    boolean hasToken();
}
