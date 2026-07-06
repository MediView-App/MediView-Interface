package com.mediview.domain.user.service;

/**
 * 이메일 발송 경계. 서비스 계층은 이 인터페이스에만 의존한다.
 *
 * - 개발/테스트: {@link LogEmailSender} 가 콘솔에 출력(외부 계정 불필요).
 * - 운영: {@link SmtpEmailSender} 가 실제 SMTP 로 발송.
 */
public interface EmailSender {

    /**
     * @param to      수신자 이메일 주소
     * @param subject 제목
     * @param body    본문(plain text)
     */
    void send(String to, String subject, String body);
}
