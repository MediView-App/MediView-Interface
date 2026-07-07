package com.mediview.domain.payment.service;

import java.math.BigDecimal;

/**
 * 외부 PG(결제대행)사와의 연동 경계.
 *
 * 결제 확정은 반드시 PG 서버로부터 "실제 승인되었고 승인 금액이 주문 금액과 일치"함을 확인한 뒤에만
 * 이루어져야 한다. 클라이언트가 보낸 결제 성공 여부/금액은 신뢰하지 않는다.
 */
public interface PaymentGateway {

    /**
     * PG 거래를 조회/검증한다.
     *
     * @param pgTxId         PG사 거래 ID
     * @param expectedAmount 우리 시스템이 기대하는 주문 금액
     * @return 검증 결과(승인 여부, PG가 알려준 실제 승인 금액)
     */
    PgVerificationResult verify(String pgTxId, BigDecimal expectedAmount);

    /**
     * PG 거래를 취소(환불)한다. 부분 환불은 amount 로 지정한다.
     *
     * @param pgTxId PG사 거래 ID
     * @param amount 취소(환불) 금액
     * @param reason 취소 사유
     * @return 취소 결과
     */
    PgCancelResult cancel(String pgTxId, BigDecimal amount, String reason);

    record PgVerificationResult(boolean approved, BigDecimal approvedAmount) {
    }

    record PgCancelResult(boolean cancelled) {
    }
}
