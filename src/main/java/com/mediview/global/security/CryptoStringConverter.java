package com.mediview.global.security;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * 민감 문자열 컬럼을 AES-256-GCM 으로 at-rest 암호화하는 JPA 컨버터.
 *
 * 사용: 암호화가 필요한 엔티티 필드에 {@code @Convert(converter = CryptoStringConverter.class)} 부착.
 *
 * 키는 소스에 두지 않고 환경변수 {@code APP_ENCRYPTION_KEY} (Base64 인코딩된 32바이트) 로 주입한다.
 * 컨버터는 Hibernate 가 생성하므로 Spring 주입에 의존하지 않고 환경변수에서 직접 읽는다.
 *
 * 저장 포맷: Base64( IV(12B) || ciphertext || GCM tag )
 */
@Converter
public class CryptoStringConverter implements AttributeConverter<String, String> {

    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int IV_LENGTH = 12;
    private static final int TAG_BITS = 128;

    private static final SecureRandom RANDOM = new SecureRandom();

    private static volatile SecretKeySpec keySpec;

    private static SecretKeySpec key() {
        if (keySpec == null) {
            synchronized (CryptoStringConverter.class) {
                if (keySpec == null) {
                    String b64 = System.getenv("APP_ENCRYPTION_KEY");
                    if (b64 == null || b64.isBlank()) {
                        b64 = System.getProperty("app.encryption.key");
                    }
                    if (b64 == null || b64.isBlank()) {
                        throw new IllegalStateException(
                                "APP_ENCRYPTION_KEY 가 설정되지 않았습니다. 민감 컬럼 암호화를 위해 Base64(32바이트) 키를 주입하세요.");
                    }
                    byte[] raw = Base64.getDecoder().decode(b64);
                    if (raw.length != 32) {
                        throw new IllegalStateException("APP_ENCRYPTION_KEY 는 32바이트(AES-256) 여야 합니다.");
                    }
                    keySpec = new SecretKeySpec(raw, "AES");
                }
            }
        }
        return keySpec;
    }

    @Override
    public String convertToDatabaseColumn(String attribute) {
        if (attribute == null) {
            return null;
        }
        try {
            byte[] iv = new byte[IV_LENGTH];
            RANDOM.nextBytes(iv);

            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, key(), new GCMParameterSpec(TAG_BITS, iv));
            byte[] cipherText = cipher.doFinal(attribute.getBytes(java.nio.charset.StandardCharsets.UTF_8));

            byte[] out = new byte[iv.length + cipherText.length];
            System.arraycopy(iv, 0, out, 0, iv.length);
            System.arraycopy(cipherText, 0, out, iv.length, cipherText.length);
            return Base64.getEncoder().encodeToString(out);
        } catch (Exception e) {
            throw new IllegalStateException("민감 데이터 암호화 실패", e);
        }
    }

    @Override
    public String convertToEntityAttribute(String dbData) {
        if (dbData == null) {
            return null;
        }
        try {
            byte[] decoded = Base64.getDecoder().decode(dbData);
            byte[] iv = new byte[IV_LENGTH];
            System.arraycopy(decoded, 0, iv, 0, IV_LENGTH);
            byte[] cipherText = new byte[decoded.length - IV_LENGTH];
            System.arraycopy(decoded, IV_LENGTH, cipherText, 0, cipherText.length);

            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(TAG_BITS, iv));
            return new String(cipher.doFinal(cipherText), java.nio.charset.StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IllegalStateException("민감 데이터 복호화 실패", e);
        }
    }
}
