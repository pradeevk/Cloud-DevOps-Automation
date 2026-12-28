
package com.devops.platform.integration.github.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

@Service
public class GitHubTokenEncryptionService {

    private final SecretKeySpec secretKey;
    private final SecureRandom secureRandom = new SecureRandom();

    public GitHubTokenEncryptionService(
            @Value("${app.github.token-encryption-key}") String encryptionKey
    ) {
        byte[] key = Base64.getDecoder().decode(encryptionKey);

        if (key.length != 32) {
            throw new IllegalArgumentException(
                    "GitHub encryption key must contain exactly 32 bytes"
            );
        }

        this.secretKey = new SecretKeySpec(key, "AES");
    }

    public String encrypt(String value) {
        try {
            byte[] iv = new byte[12];
            secureRandom.nextBytes(iv);

            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(
                    Cipher.ENCRYPT_MODE,
                    secretKey,
                    new GCMParameterSpec(128, iv)
            );

            byte[] encrypted = cipher.doFinal(value.getBytes());

            byte[] result = new byte[iv.length + encrypted.length];
            System.arraycopy(iv, 0, result, 0, iv.length);
            System.arraycopy(encrypted, 0, result, iv.length, encrypted.length);

            return Base64.getEncoder().encodeToString(result);

        } catch (Exception exception) {
            throw new IllegalStateException("Token encryption failed", exception);
        }
    }

    public String decrypt(String value) {
        try {
            byte[] decoded = Base64.getDecoder().decode(value);

            byte[] iv = Arrays.copyOfRange(decoded, 0, 12);
            byte[] encrypted = Arrays.copyOfRange(decoded, 12, decoded.length);

            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(
                    Cipher.DECRYPT_MODE,
                    secretKey,
                    new GCMParameterSpec(128, iv)
            );

            return new String(cipher.doFinal(encrypted));

        } catch (Exception exception) {
            throw new IllegalStateException("Token decryption failed", exception);
        }
    }
}
