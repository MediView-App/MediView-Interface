package com.mediview.domain.admin.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.Map;

@Data
@Builder
public class AdminOverviewResponse {

    private long totalUsers;
    private Map<String, Long> usersByRole;
    private Map<String, Long> usersByStatus;

    private long totalAppointments;
    private Map<String, Long> appointmentsByStatus;

    private long paidPaymentCount;
    private BigDecimal grossRevenue;
    private BigDecimal refundedAmount;
    private BigDecimal netRevenue;

    private long verifiedKyc;

    /** 지금 관리자 조치가 필요한 승인 대기 건수 (대시보드 액션 큐). */
    private long pendingOrganizations;
    private long pendingDoctors;
}
