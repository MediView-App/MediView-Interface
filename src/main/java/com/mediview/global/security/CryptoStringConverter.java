package com.mediview.global.security;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

/**
 * 민감 문자열 컬럼을 AES-256-GCM 으로 at-rest 암호화하는 JPA 컨버터.
 *
 * 사용: 암호화가 필요한 엔티티 필드에 {@code @Convert(converter = CryptoStringConverter.class)} 부착.
 *
 * 키 관리(회전 대비)
 * - 활성 키: {@code APP_ENCRYPTION_KEY}(Base64 32B) + {@code APP_ENCRYPTION_KEY_ID}(기본 "v1").
 * - 과거 키(복호화 전용): {@code APP_ENCRYPTION_KEYS}="id1:base64,id2:base64" (선택).
 * - 암호문은 {@code keyId:Base64(IV||ct||tag)} 형태로 저장한다. 키를 교체해도
 *   과거 키로 암호화된 데이터를 계속 복호화할 수 있고, 점진적 재암호화가 가능하다.
 *
 * 컨버터는 Hibernate 가 생성하므로 Spring 주입에 의존하지 않고 환경변수/시스템 프로퍼티에서 직접 읽는다.
 */
@Converter
public class CryptoStringConverter implements AttributeConverter<String, String> {

    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int IV_LENGTH = 12;
    private static final int TAG_BITS = 128;
    private static final String DEFAULT_KEY_ID = "v1";

    private static final SecureRandom RANDOM = new SecureRandom();

    private static volatile String activeKeyId;
    private static volatile Map<String, SecretKeySpec> keys;

    private static void ensureInit() {
        if (keys == null) {
            synchronized (CryptoStringConverter.class) {
                if (keys == null) {
                    Map<String, SecretKeySpec> map = new HashMap<>();

                    String activeB64 = firstNonBlank(
                            System.getenv("APP_ENCRYPTION_KEY"),
                            System.getProperty("app.encryption.key"));
                    if (activeB64 == null) {
                        throw new IllegalStateException(
                                "APP_ENCRYPTION_KEY 가 설정되지 않았습니다. 민감 컬럼 암호화를 위해 Base64(32바이트) 키를 주입하세요.");
                    }
                    String id = firstNonBlank(
                            System.getenv("APP_ENCRYPTION_KEY_ID"),
                            System.getProperty("app.encryption.key.id"));
                    if (id == null) {
                        id = DEFAULT_KEY_ID;
                    }
                    map.put(id, toKey(activeB64));

                    // 과거 키(복호화 전용)
                    String extras = firstNonBlank(
                            System.getenv("APP_ENCRYPTION_KEYS"),
                            System.getProperty("app.encryption.keys"));
                    if (extras != null) {
                        for (String pair : extras.split(",")) {
                            String[] kv = pair.split(":", 2);
                            if (kv.length == 2 && !kv[0].isBlank() && !kv[1].isBlank()) {
                                map.putIfAbsent(kv[0].trim(), toKey(kv[1].trim()));
                            }
                        }
                    }

                    activeKeyId = id;
                    keys = map;
                }
            }
        }
    }

    private static SecretKeySpec toKey(String b64) {
        byte[] raw = Base64.getDecoder().decode(b64);
        if (raw.length != 32) {
            throw new IllegalStateException("암호화 키는 32바이트(AES-256) 여야 합니다.");
        }
        return new SecretKeySpec(raw, "AES");
    }

    private static String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) {
                return v;
            }
        }
        return null;
    }

    @Override
    public String convertToDatabaseColumn(String attribute) {
        if (attribute == null) {
            return null;
        }
        ensureInit();
        try {
            byte[] iv = new byte[IV_LENGTH];
            RANDOM.nextBytes(iv);

            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, keys.get(activeKeyId), new GCMParameterSpec(TAG_BITS, iv));
            byte[] cipherText = cipher.doFinal(attribute.getBytes(StandardCharsets.UTF_8));

            byte[] out = new byte[iv.length + cipherText.length];
            System.arraycopy(iv, 0, out, 0, iv.length);
            System.arraycopy(cipherText, 0, out, iv.length, cipherText.length);
            return activeKeyId + ":" + Base64.getEncoder().encodeToString(out);
        } catch (Exception e) {
            throw new IllegalStateException("민감 데이터 암호화 실패", e);
        }
    }

    @Override
    public String convertToEntityAttribute(String dbData) {
        if (dbData == null) {
            return null;
        }
        ensureInit();
        try {
            // keyId:base64 형태. 과거 무버전 데이터는 활성 키로 시도한다.
            String keyId = activeKeyId;
            String payload = dbData;
            int sep = dbData.indexOf(':');
            if (sep > 0) {
                String candidate = dbData.substring(0, sep);
                if (keys.containsKey(candidate)) {
                    keyId = candidate;
                    payload = dbData.substring(sep + 1);
                }
            }

            SecretKeySpec key = keys.get(keyId);
            if (key == null) {
                throw new IllegalStateException("복호화 키를 찾을 수 없습니다: keyId=" + keyId);
            }

            byte[] decoded = Base64.getDecoder().decode(payload);
            byte[] iv = new byte[IV_LENGTH];
            System.arraycopy(decoded, 0, iv, 0, IV_LENGTH);
            byte[] cipherText = new byte[decoded.length - IV_LENGTH];
            System.arraycopy(decoded, IV_LENGTH, cipherText, 0, cipherText.length);

            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            return new String(cipher.doFinal(cipherText), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IllegalStateException("민감 데이터 복호화 실패", e);
        }
    }
}
