package com.mediview.domain.user.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * 개발/테스트용 이메일 발송기. 실제로 보내지 않고 콘솔에 출력한다.
 * 운영 프로파일에서는 {@link SmtpEmailSender} 로 대체된다.
 */
@Slf4j
@Component
@Profile("!prod")
public class LogEmailSender implements EmailSender {

    @Override
    public void send(String to, String subject, String body) {
        log.info("[DEV-EMAIL] to={} | subject={}\n{}", to, subject, body);
    }
}
