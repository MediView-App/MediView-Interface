package com.mediview.domain.user.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

/**
 * 개발/테스트용 KYC 공급자 스텁. 운영 프로파일에서는 실제 본인확인기관 구현으로 대체한다.
 *
 * 실제 기관 연동 전이지만 "아무 코드나 통과"는 하지 않는다.
 * - 인증 코드는 6자리 숫자 형식이어야 하고, 데모 환경에서는 "000000" 을 실패 코드로 취급한다.
 * - CI/DI 는 requestId 기반의 결정적 해시로 생성한다(난수 남발 방지).
 */
@Slf4j
@Component
@Profile("!prod")
public class MockKycProvider implements KycProvider {

    @Override
    public KycVerificationResult verify(String requestId, String method, String verificationCode) {
        if (!StringUtils.hasText(verificationCode) || !verificationCode.matches("\\d{6}")) {
            log.info("[MOCK-KYC] rejected: invalid code format");
            return new KycVerificationResult(false, null, null);
        }
        if ("000000".equals(verificationCode)) {
            log.info("[MOCK-KYC] rejected: demo failure code");
            return new KycVerificationResult(false, null, null);
        }
        String ci = sha256("CI:" + requestId);
        String di = sha256("DI:" + requestId);
        log.info("[MOCK-KYC] verified: requestId={}, method={}", requestId, method);
        return new KycVerificationResult(true, ci, di);
    }

    private String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("CI/DI 해시 생성 실패", e);
        }
    }
}
