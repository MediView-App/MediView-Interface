package com.mediview.domain.payment.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.Map;

/**
 * 운영용 PortOne(포트원 V2) PG 게이트웨이.
 *
 * 결제 승인/취소를 PortOne 서버에 직접 조회·요청한다. 클라이언트가 보낸 성공 여부/금액은 신뢰하지 않고
 * 항상 서버-서버로 재검증한다.
 *
 * 설정(application-prod.properties):
 * - payment.portone.api-secret : PortOne V2 API Secret (환경변수 주입)
 * - payment.portone.base-url    : 기본 https://api.portone.io
 */
@Slf4j
@Component
@Profile("prod")
public class PortOnePaymentGateway implements PaymentGateway {

    private final RestClient client;

    public PortOnePaymentGateway(
            @Value("${payment.portone.base-url:https://api.portone.io}") String baseUrl,
            @Value("${payment.portone.api-secret:}") String apiSecret) {
        this.client = RestClient.builder()
                .baseUrl(baseUrl)
                .defaultHeader("Authorization", "PortOne " + apiSecret)
                .build();
    }

    @Override
    public PgVerificationResult verify(String pgTxId, BigDecimal expectedAmount) {
        if (!StringUtils.hasText(pgTxId)) {
            return new PgVerificationResult(false, BigDecimal.ZERO);
        }
        try {
            // GET /payments/{paymentId} → { status, amount: { total } }
            Map<String, Object> body = client.get()
                    .uri("/payments/{paymentId}", pgTxId)
                    .retrieve()
                    .body(Map.class);

            if (body == null) {
                return new PgVerificationResult(false, BigDecimal.ZERO);
            }
            String status = String.valueOf(body.get("status"));
            BigDecimal paidTotal = extractTotal(body.get("amount"));
            boolean paid = "PAID".equalsIgnoreCase(status);
            if (!paid) {
                log.warn("PortOne verify not PAID: pgTxId={}, status={}", pgTxId, status);
                return new PgVerificationResult(false, BigDecimal.ZERO);
            }
            return new PgVerificationResult(true, paidTotal);
        } catch (Exception e) {
            log.error("PortOne verify failed: pgTxId={}", pgTxId, e);
            return new PgVerificationResult(false, BigDecimal.ZERO);
        }
    }

    @Override
    public PgCancelResult cancel(String pgTxId, BigDecimal amount, String reason) {
        if (!StringUtils.hasText(pgTxId)) {
            return new PgCancelResult(false);
        }
        try {
            // POST /payments/{paymentId}/cancel  { amount, reason }
            client.post()
                    .uri("/payments/{paymentId}/cancel", pgTxId)
                    .body(Map.of(
                            "amount", amount != null ? amount.longValueExact() : 0L,
                            "reason", reason != null ? reason : "user requested"))
                    .retrieve()
                    .toBodilessEntity();
            return new PgCancelResult(true);
        } catch (Exception e) {
            log.error("PortOne cancel failed: pgTxId={}", pgTxId, e);
            return new PgCancelResult(false);
        }
    }

    @SuppressWarnings("unchecked")
    private BigDecimal extractTotal(Object amount) {
        if (amount instanceof Map<?, ?> m) {
            Object total = ((Map<String, Object>) m).get("total");
            if (total instanceof Number n) {
                return new BigDecimal(n.toString());
            }
        }
        return BigDecimal.ZERO;
    }
}
