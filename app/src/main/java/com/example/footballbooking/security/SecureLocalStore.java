package com.example.footballbooking.security;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import com.example.footballbooking.utils.BackgroundThreadFactory;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/**
 * AES-256-GCM encrypted local key-value store backed by AndroidKeyStore.
 *
 * All Keystore IPC and AES-GCM operations execute off the Main Thread to avoid
 * UI jank while preserving hardware-backed confidentiality and integrity.
 */
public final class SecureLocalStore {

    private static final String PREF_FILE = "football_booking_secure_vault_v1";
    private static volatile SecureLocalStore instance;

    private final SharedPreferences prefs;
    private final KeystoreAesCipher cipher;
    private final ExecutorService cryptoExecutor;
    private final Handler mainHandler;

    private SecureLocalStore(Context appContext) {
        this.prefs = appContext.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE);
        this.cipher = new KeystoreAesCipher();
        this.cryptoExecutor = Executors.newSingleThreadExecutor(
                new BackgroundThreadFactory("fb-keystore-crypto"));
        this.mainHandler = new Handler(Looper.getMainLooper());
    }

    public static SecureLocalStore getInstance(Context context) {
        if (instance == null) {
            synchronized (SecureLocalStore.class) {
                if (instance == null) {
                    instance = new SecureLocalStore(context.getApplicationContext());
                }
            }
        }
        return instance;
    }

    public void putStringAsync(String key, String value, Runnable onComplete) {
        if (key == null || key.isEmpty()) return;
        cryptoExecutor.execute(() -> {
            try {
                if (value == null) {
                    prefs.edit().remove(key).apply();
                } else {
                    String aad = "secure_pref:" + key;
                    String encrypted = cipher.encrypt(value, aad);
                    prefs.edit().putString(key, encrypted).apply();
                }
            } catch (Exception ignored) {
                // Fail closed: never fall back to plaintext storage.
            } finally {
                if (onComplete != null) {
                    mainHandler.post(onComplete);
                }
            }
        });
    }

    public void getStringAsync(String key, Consumer<String> callback) {
        if (callback == null) return;
        if (key == null || key.isEmpty()) {
            mainHandler.post(() -> callback.accept(null));
            return;
        }
        cryptoExecutor.execute(() -> {
            String decrypted = null;
            try {
                String stored = prefs.getString(key, null);
                if (stored != null) {
                    decrypted = cipher.decrypt(stored, "secure_pref:" + key);
                }
            } catch (Exception e) {
                // Tampered or invalidated key entry: purge corrupted record.
                prefs.edit().remove(key).apply();
            }
            final String result = decrypted;
            mainHandler.post(() -> callback.accept(result));
        });
    }

    public void clearAllAsync(Runnable onComplete) {
        cryptoExecutor.execute(() -> {
            prefs.edit().clear().commit();
            if (onComplete != null) {
                mainHandler.post(onComplete);
            }
        });
    }
}
