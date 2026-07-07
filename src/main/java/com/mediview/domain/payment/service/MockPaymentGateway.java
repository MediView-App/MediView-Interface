package com.mediview.domain.payment.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;

/**
 * 개발/테스트용 PG 게이트웨이 스텁.
 *
 * 실제 PG 연동(토스페이먼츠/아임포트 등) 전까지 사용한다.
 * 운영 프로파일에서는 이 빈을 사용하지 않고 실제 구현을 주입해야 한다.
 *
 * 주의: 이 스텁도 최소한의 방어는 한다.
 * - pgTxId 가 비어 있으면 승인 거부(거래 ID 없는 결제 확정 차단).
 * - "승인 금액"으로 기대 금액을 그대로 반환하므로, 호출부의 금액 일치 검증 로직이 동작하도록 한다.
 *   (실제 구현에서는 PG 응답의 금액을 그대로 반환해야 한다.)
 */
@Slf4j
@Component
@Profile("!prod")
public class MockPaymentGateway implements PaymentGateway {

    @Override
    public PgVerificationResult verify(String pgTxId, BigDecimal expectedAmount) {
        if (!StringUtils.hasText(pgTxId)) {
            log.warn("PG verify rejected: empty pgTxId");
            return new PgVerificationResult(false, BigDecimal.ZERO);
        }
        log.info("[MOCK] PG verify approved: pgTxId={}, amount={}", pgTxId, expectedAmount);
        return new PgVerificationResult(true, expectedAmount);
    }

    @Override
    public PgCancelResult cancel(String pgTxId, BigDecimal amount, String reason) {
        if (!StringUtils.hasText(pgTxId)) {
            log.warn("PG cancel rejected: empty pgTxId");
            return new PgCancelResult(false);
        }
        log.info("[MOCK] PG cancel approved: pgTxId={}, amount={}, reason={}", pgTxId, amount, reason);
        return new PgCancelResult(true);
    }
}
