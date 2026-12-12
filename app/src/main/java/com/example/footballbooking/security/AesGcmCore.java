package com.example.footballbooking.security;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Core AES-256-GCM (AEAD) engine shared between Android Keystore and JVM unit tests.
 *
 * Wire format: "v1:" + Base64URL_NoPad(iv_12B || ciphertext || tag_16B)
 *
 * Security guarantees:
 * - AES-GCM provides both confidentiality and 128-bit GMAC authentication.
 * - Mandatory AAD binds ciphertext to its logical key/record context, preventing
 *   ciphertext swapping between preferences or accounts.
 */
public final class AesGcmCore {

    public static final String VERSION_PREFIX = "v1:";
    public static final String TRANSFORMATION = "AES/GCM/NoPadding";
    public static final int IV_LENGTH_BYTES = 12;
    public static final int TAG_LENGTH_BITS = 128;
    public static final int TAG_LENGTH_BYTES = TAG_LENGTH_BITS / 8;

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private AesGcmCore() {}

    /**
     * Encrypts plaintext using a caller-supplied SecretKey (used in JVM tests or
     * software keys) with a fresh 96-bit CSPRNG IV and mandatory AAD.
     */
    public static String encryptWithRandomIv(SecretKey key, String plaintext, String aad)
            throws GeneralSecurityException {
        if (key == null || plaintext == null || aad == null || aad.isEmpty()) {
            throw new IllegalArgumentException("key, plaintext và aad là bắt buộc");
        }
        byte[] iv = new byte[IV_LENGTH_BYTES];
        SECURE_RANDOM.nextBytes(iv);

        Cipher cipher = Cipher.getInstance(TRANSFORMATION);
        cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_LENGTH_BITS, iv));
        cipher.updateAAD(aad.getBytes(StandardCharsets.UTF_8));
        byte[] cipherTextWithTag = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
        return encodePacket(iv, cipherTextWithTag);
    }

    /**
     * Encrypts plaintext using an AndroidKeyStore key where the TEE/OS generates
     * the randomized 96-bit IV internally (setRandomizedEncryptionRequired(true)).
     */
    public static String encryptWithKeystoreKey(SecretKey keystoreKey, String plaintext, String aad)
            throws GeneralSecurityException {
        if (keystoreKey == null || plaintext == null || aad == null || aad.isEmpty()) {
            throw new IllegalArgumentException("keystoreKey, plaintext và aad là bắt buộc");
        }
        Cipher cipher = Cipher.getInstance(TRANSFORMATION);
        cipher.init(Cipher.ENCRYPT_MODE, keystoreKey);
        byte[] iv = cipher.getIV();
        if (iv == null || iv.length != IV_LENGTH_BYTES) {
            throw new GeneralSecurityException("Keystore trả về IV không hợp lệ");
        }
        cipher.updateAAD(aad.getBytes(StandardCharsets.UTF_8));
        byte[] cipherTextWithTag = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
        return encodePacket(iv, cipherTextWithTag);
    }

    /**
     * Decrypts and authenticates a versioned AES-256-GCM packet.
     * Throws AEADBadTagException / GeneralSecurityException on tampering or AAD mismatch.
     */
    public static String decrypt(SecretKey key, String packet, String aad)
            throws GeneralSecurityException {
        if (key == null || packet == null || aad == null || aad.isEmpty()) {
            throw new IllegalArgumentException("key, packet và aad là bắt buộc");
        }
        if (!packet.startsWith(VERSION_PREFIX)) {
            throw new GeneralSecurityException("Định dạng bản mã không được hỗ trợ");
        }
        byte[] raw;
        try {
            raw = Base64.getUrlDecoder().decode(packet.substring(VERSION_PREFIX.length()));
        } catch (IllegalArgumentException e) {
            throw new GeneralSecurityException("Bản mã Base64URL không hợp lệ", e);
        }
        if (raw.length < IV_LENGTH_BYTES + TAG_LENGTH_BYTES) {
            throw new GeneralSecurityException("Bản mã bị cắt ngắn");
        }

        byte[] iv = new byte[IV_LENGTH_BYTES];
        byte[] cipherTextWithTag = new byte[raw.length - IV_LENGTH_BYTES];
        System.arraycopy(raw, 0, iv, 0, IV_LENGTH_BYTES);
        System.arraycopy(raw, IV_LENGTH_BYTES, cipherTextWithTag, 0, cipherTextWithTag.length);

        Cipher cipher = Cipher.getInstance(TRANSFORMATION);
        cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_LENGTH_BITS, iv));
        cipher.updateAAD(aad.getBytes(StandardCharsets.UTF_8));
        byte[] plainBytes = cipher.doFinal(cipherTextWithTag);
        return new String(plainBytes, StandardCharsets.UTF_8);
    }

    private static String encodePacket(byte[] iv, byte[] cipherTextWithTag) {
        byte[] combined = new byte[iv.length + cipherTextWithTag.length];
        System.arraycopy(iv, 0, combined, 0, iv.length);
        System.arraycopy(cipherTextWithTag, 0, combined, iv.length, cipherTextWithTag.length);
        return VERSION_PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(combined);
    }
}
