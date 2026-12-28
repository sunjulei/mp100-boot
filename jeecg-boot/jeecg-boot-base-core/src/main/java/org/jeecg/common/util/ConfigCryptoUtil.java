package org.jeecg.common.util;

import org.jeecg.common.exception.JeecgBootException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

@Component
public class ConfigCryptoUtil {

    public static final String ENCRYPTED_PREFIX = "ENC:";
    public static final String SECRET_MASK = "******";

    private static final String TRANSFORMATION = "AES/CBC/PKCS5Padding";
    private static final int IV_LENGTH = 16;

    private final SecretKeySpec keySpec;
    private final SecureRandom secureRandom = new SecureRandom();

    public ConfigCryptoUtil(@Value("${miniapp.secret-key:mp100-miniapp-secret-key-change-in-prod}") String secretKey) {
        this.keySpec = deriveKey(secretKey);
    }

    public String encryptSecret(String plainText) {
        if (plainText == null || plainText.isEmpty()) {
            return plainText;
        }
        return ENCRYPTED_PREFIX + encrypt(plainText);
    }

    public String decryptSecret(String value) {
        if (value == null || value.isEmpty()) {
            return value;
        }
        if (value.startsWith(ENCRYPTED_PREFIX)) {
            return decrypt(value.substring(ENCRYPTED_PREFIX.length()));
        }
        return value;
    }

    public String encrypt(String plainText) {
        if (plainText == null || plainText.isEmpty()) {
            return plainText;
        }
        try {
            byte[] iv = new byte[IV_LENGTH];
            secureRandom.nextBytes(iv);
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, keySpec, new IvParameterSpec(iv));
            byte[] encrypted = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));
            byte[] combined = new byte[IV_LENGTH + encrypted.length];
            System.arraycopy(iv, 0, combined, 0, IV_LENGTH);
            System.arraycopy(encrypted, 0, combined, IV_LENGTH, encrypted.length);
            return Base64.getEncoder().encodeToString(combined);
        } catch (Exception e) {
            throw new JeecgBootException("密钥加密失败：" + e.getMessage());
        }
    }

    public String decrypt(String cipherText) {
        if (cipherText == null || cipherText.isEmpty()) {
            return cipherText;
        }
        try {
            byte[] combined = Base64.getDecoder().decode(cipherText);
            if (combined.length <= IV_LENGTH) {
                throw new IllegalArgumentException("密文长度非法");
            }
            byte[] iv = Arrays.copyOfRange(combined, 0, IV_LENGTH);
            byte[] encrypted = Arrays.copyOfRange(combined, IV_LENGTH, combined.length);
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, keySpec, new IvParameterSpec(iv));
            return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new JeecgBootException("密钥解密失败，请检查 miniapp.secret-key 配置是否一致");
        }
    }

    private SecretKeySpec deriveKey(String secretKey) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(secretKey.getBytes(StandardCharsets.UTF_8));
            return new SecretKeySpec(Arrays.copyOf(digest, 16), "AES");
        } catch (Exception e) {
            throw new JeecgBootException("密钥派生失败：" + e.getMessage());
        }
    }
}
