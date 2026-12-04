package com.project.travixa.security;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.security.Key;
import java.security.KeyStore;
import java.security.SecureRandom;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.spec.GCMParameterSpec;

public final class TokenStorage implements TokenStore {

    private static final String PREFS_NAME = "travixa_secure_prefs";
    private static final String KEY_TOKEN_CIPHERTEXT = "token_ct";
    private static final String KEY_TOKEN_IV = "token_iv";

    private static final String KEY_ALIAS = "travixa_access_token_key";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int GCM_TAG_BITS = 128;
    private static final int GCM_IV_BYTES = 12;

    private final SharedPreferences prefs;
    private final Context context;

    private TokenStorage(Context context) {
        this.context = context.getApplicationContext();
        this.prefs = this.context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    private static TokenStorage instance;

    public static TokenStorage getInstance(Context context) {
        if (instance == null) {
            instance = new TokenStorage(context);
        }
        return instance;
    }

    /**
     * Saves the access token after encrypting it with a Keystore-backed key.
     *
     * @param token the access token to store, or {@code null} to clear any
     *              previously stored token.
     */
    public synchronized void saveToken(String token) {
        if (token == null || token.isEmpty()) {
            clearToken();
            return;
        }

        try {
            Key key = getOrCreateKey();
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, key);
            byte[] iv = cipher.getIV();
            byte[] ciphertext = cipher.doFinal(token.getBytes("UTF-8"));

            SharedPreferences.Editor editor = prefs.edit();
            editor.putString(KEY_TOKEN_CIPHERTEXT, Base64.encodeToString(ciphertext, Base64.NO_WRAP));
            editor.putString(KEY_TOKEN_IV, Base64.encodeToString(iv, Base64.NO_WRAP));
            editor.apply();
        } catch (Exception e) {
            // Encryption should not fail on a properly provisioned device.
            // Clear any partial state to avoid corrupted stored data.
            clearToken();
        }
    }

    public synchronized String getToken() {
        String ciphertextB64 = prefs.getString(KEY_TOKEN_CIPHERTEXT, null);
        String ivB64 = prefs.getString(KEY_TOKEN_IV, null);

        if (ciphertextB64 == null || ivB64 == null) {
            return null;
        }

        try {
            Key key = getOrCreateKey();
            byte[] ciphertext = Base64.decode(ciphertextB64, Base64.NO_WRAP);
            byte[] iv = Base64.decode(ivB64, Base64.NO_WRAP);

            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] plaintext = cipher.doFinal(ciphertext);
            return new String(plaintext, "UTF-8");
        } catch (Exception e) {
            // Decryption failed (e.g., key invalidated after unlock, corrupted
            // ciphertext). Clear the invalid data and return null.
            clearToken();
            return null;
        }
    }

    public synchronized void clearToken() {
        prefs.edit()
                .remove(KEY_TOKEN_CIPHERTEXT)
                .remove(KEY_TOKEN_IV)
                .apply();
    }

    public synchronized boolean hasToken() {
        return prefs.contains(KEY_TOKEN_CIPHERTEXT) && prefs.contains(KEY_TOKEN_IV);
    }

    // ------------------------------------------------------------------
    // Keystore key management
    // ------------------------------------------------------------------

    private Key getOrCreateKey() throws Exception {
        KeyStore keyStore = KeyStore.getInstance("AndroidKeyStore");
        keyStore.load(null);

        if (!keyStore.containsAlias(KEY_ALIAS)) {
            createKey(keyStore);
        }

        return keyStore.getKey(KEY_ALIAS, null);
    }

    private void createKey(KeyStore keyStore) throws Exception {
        KeyGenerator keyGenerator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");

        KeyGenParameterSpec spec = new KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(false)
                .setUserAuthenticationRequired(false)
                .build();

        keyGenerator.init(spec);
        keyGenerator.generateKey();
    }
}
