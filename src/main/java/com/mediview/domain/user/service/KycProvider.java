package com.mediview.domain.user.service;

/**
 * 외부 본인확인(KYC) 사업자와의 연동 경계.
 *
 * 실제 운영에서는 NICE/PASS/KCB 등 본인확인기관 API 응답으로 본인 여부를 판단해야 한다.
 * 서비스 계층은 이 인터페이스에만 의존하고, "검증 코드를 무조건 통과"시키지 않는다.
 */
public interface KycProvider {

    /**
     * 본인확인 결과를 검증한다.
     *
     * @param requestId        본인확인 요청 식별자
     * @param method           인증 수단(SMS, PASS 등)
     * @param verificationCode 사용자가 제출한 인증 코드
     * @return 검증 결과(성공 여부 + CI/DI)
     */
    KycVerificationResult verify(String requestId, String method, String verificationCode);

    /**
     * @param verified 본인확인 성공 여부
     * @param ci       연계정보(Connecting Information) 해시
     * @param di       중복가입확인정보(Duplication Information) 해시
     */
    record KycVerificationResult(boolean verified, String ci, String di) {
    }
}
