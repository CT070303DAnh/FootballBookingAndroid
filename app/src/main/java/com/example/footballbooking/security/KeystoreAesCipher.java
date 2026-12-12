package com.example.footballbooking.security;

import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.KeyStore;

import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;

/**
 * Hardware-backed AndroidKeyStore AES-256-GCM cipher.
 *
 * Key material never leaves the Android TEE/Keymaster process.
 * Randomized encryption is enforced so the OS generates a unique 96-bit IV
 * for every encrypt() call.
 */
public final class KeystoreAesCipher {

    private static final String ANDROID_KEYSTORE = "AndroidKeyStore";
    private static final String DEFAULT_KEY_ALIAS = "fb_aes256_gcm_master_v1";

    private final String keyAlias;

    public KeystoreAesCipher() {
        this(DEFAULT_KEY_ALIAS);
    }

    public KeystoreAesCipher(String keyAlias) {
        this.keyAlias = keyAlias;
    }

    public String encrypt(String plaintext, String aad) throws GeneralSecurityException, IOException {
        SecretKey key = getOrCreateKey();
        return AesGcmCore.encryptWithKeystoreKey(key, plaintext, aad);
    }

    public String decrypt(String packet, String aad) throws GeneralSecurityException, IOException {
        SecretKey key = getExistingKey();
        if (key == null) {
            throw new GeneralSecurityException("Không tìm thấy khóa AES trong AndroidKeyStore");
        }
        return AesGcmCore.decrypt(key, packet, aad);
    }

    public synchronized void deleteKey() {
        try {
            KeyStore ks = KeyStore.getInstance(ANDROID_KEYSTORE);
            ks.load(null);
            if (ks.containsAlias(keyAlias)) {
                ks.deleteEntry(keyAlias);
            }
        } catch (Exception ignored) {
            // Safe cleanup best-effort.
        }
    }

    private synchronized SecretKey getExistingKey() throws GeneralSecurityException, IOException {
        KeyStore ks = KeyStore.getInstance(ANDROID_KEYSTORE);
        ks.load(null);
        KeyStore.Entry entry = ks.getEntry(keyAlias, null);
        if (entry instanceof KeyStore.SecretKeyEntry) {
            return ((KeyStore.SecretKeyEntry) entry).getSecretKey();
        }
        return null;
    }

    private synchronized SecretKey getOrCreateKey() throws GeneralSecurityException, IOException {
        SecretKey existing = getExistingKey();
        if (existing != null) {
            return existing;
        }
        KeyGenerator keyGenerator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE);
        KeyGenParameterSpec spec = new KeyGenParameterSpec.Builder(
                keyAlias,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build();
        keyGenerator.init(spec);
        return keyGenerator.generateKey();
    }
}
