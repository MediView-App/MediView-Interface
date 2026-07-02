package com.mediview.domain.admin.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 기간(yyyy-MM) 집계 보고서. 저장된 메타데이터 + 재계산된 지표를 함께 담는다.
 */
@Data
@Builder
public class PeriodReportResponse {

    private Long id;
    private String period;
    private Long generatedBy;
    private LocalDateTime createdAt;

    private long newUsers;
    private long newAppointments;
    private long paidPaymentCount;
    private BigDecimal grossRevenue;
    private BigDecimal refundedAmount;
    private BigDecimal netRevenue;
    private BigDecimal platformFee;
    private long kycVerified;
}
