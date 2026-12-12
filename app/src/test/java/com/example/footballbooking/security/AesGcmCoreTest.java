package com.example.footballbooking.security;

import org.junit.Test;

import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

import javax.crypto.AEADBadTagException;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

/**
 * JVM Unit Tests cho 3.2 AES-256-GCM (AesGcmCore):
 * - Roundtrip mã hóa/giải mã đúng UTF-8
 * - Mỗi lần mã hóa sinh IV 96-bit ngẫu nhiên khác nhau (chống IV reuse)
 * - Chống tráo bản mã giữa các key/user (AAD mismatch -> AEADBadTagException)
 * - Phát hiện sửa đổi 1 bit trên ciphertext/tag (tamper -> AEADBadTagException)
 */
public class AesGcmCoreTest {

    private static SecretKey randomAes256Key() {
        byte[] raw = new byte[32];
        new SecureRandom().nextBytes(raw);
        return new SecretKeySpec(raw, "AES");
    }

    @Test
    public void encryptDecryptRoundtripAndUniqueIvs() throws Exception {
        SecretKey key = randomAes256Key();
        String aad = "secure_pref:last_login_email";
        String plaintext = "owner@footballbooking.vn";

        String c1 = AesGcmCore.encryptWithRandomIv(key, plaintext, aad);
        String c2 = AesGcmCore.encryptWithRandomIv(key, plaintext, aad);

        assertTrue(c1.startsWith(AesGcmCore.VERSION_PREFIX));
        assertNotEquals("Same plaintext must produce different ciphertexts due to random IV", c1, c2);
        assertEquals(plaintext, AesGcmCore.decrypt(key, c1, aad));
        assertEquals(plaintext, AesGcmCore.decrypt(key, c2, aad));
    }

    @Test
    public void aadMismatchRejectsCiphertextSwapping() throws Exception {
        SecretKey key = randomAes256Key();
        String packet = AesGcmCore.encryptWithRandomIv(key, "0912345678", "secure_pref:owner_a");

        assertThrows(AEADBadTagException.class, () ->
                AesGcmCore.decrypt(key, packet, "secure_pref:owner_b"));
    }

    @Test
    public void tamperedCiphertextThrowsAeadBadTag() throws Exception {
        SecretKey key = randomAes256Key();
        String aad = "secure_pref:payment_ref";
        String packet = AesGcmCore.encryptWithRandomIv(key, "a1b2c3d4e5f6", aad);

        byte[] raw = Base64.getUrlDecoder().decode(packet.substring(AesGcmCore.VERSION_PREFIX.length()));
        raw[raw.length - 1] ^= 0x01; // Flip 1 bit in GCM tag
        String tampered = AesGcmCore.VERSION_PREFIX
                + Base64.getUrlEncoder().withoutPadding().encodeToString(raw);

        assertThrows(AEADBadTagException.class, () ->
                AesGcmCore.decrypt(key, tampered, aad));
    }

    @Test
    public void wrongKeyOrTruncatedPacketIsRejected() throws Exception {
        SecretKey key1 = randomAes256Key();
        SecretKey key2 = randomAes256Key();
        String aad = "secure_pref:k";
        String packet = AesGcmCore.encryptWithRandomIv(key1, "secret", aad);

        assertThrows(AEADBadTagException.class, () -> AesGcmCore.decrypt(key2, packet, aad));
        assertThrows(GeneralSecurityException.class, () -> AesGcmCore.decrypt(key1, "v1:AAAA", aad));
        assertThrows(GeneralSecurityException.class, () -> AesGcmCore.decrypt(key1, "v2:AAAA", aad));
    }
}
