package com.mediview.domain.admin.service;

import com.mediview.domain.admin.dto.AdminOverviewResponse;
import com.mediview.domain.admin.dto.PeriodReportResponse;
import com.mediview.domain.appointment.repository.AppointmentRepository;
import com.mediview.domain.enums.AppointmentStatus;
import com.mediview.domain.enums.DoctorVerificationStatus;
import com.mediview.domain.enums.KycStatus;
import com.mediview.domain.enums.OrganizationStatus;
import com.mediview.domain.enums.PaymentStatus;
import com.mediview.domain.enums.UserRole;
import com.mediview.domain.enums.UserStatus;
import com.mediview.domain.payment.entity.Payment;
import com.mediview.domain.organization.repository.DoctorProfileRepository;
import com.mediview.domain.organization.repository.OrganizationRepository;
import com.mediview.domain.payment.repository.PaymentRepository;
import com.mediview.domain.user.repository.KycVerificationRepository;
import com.mediview.domain.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * 관리자 대시보드/보고서용 집계. 결제·예약·사용자·KYC 지표를 계산한다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminStatsService {

    private static final BigDecimal PLATFORM_FEE_RATE = new BigDecimal("0.05");

    private final UserRepository userRepository;
    private final AppointmentRepository appointmentRepository;
    private final PaymentRepository paymentRepository;
    private final KycVerificationRepository kycRepository;
    private final OrganizationRepository organizationRepository;
    private final DoctorProfileRepository doctorProfileRepository;

    /** 전체(누적) 개요. */
    public AdminOverviewResponse overview() {
        Map<String, Long> usersByRole = new LinkedHashMap<>();
        for (UserRole r : UserRole.values()) {
            usersByRole.put(r.name(), userRepository.countByRole(r));
        }
        Map<String, Long> usersByStatus = new LinkedHashMap<>();
        for (UserStatus s : UserStatus.values()) {
            usersByStatus.put(s.name(), userRepository.countByStatus(s));
        }
        Map<String, Long> apptByStatus = new LinkedHashMap<>();
        for (AppointmentStatus s : AppointmentStatus.values()) {
            apptByStatus.put(s.name(), appointmentRepository.countByStatus(s));
        }

        PaymentAggregate agg = aggregatePayments(p -> true);

        return AdminOverviewResponse.builder()
                .totalUsers(userRepository.count())
                .usersByRole(usersByRole)
                .usersByStatus(usersByStatus)
                .totalAppointments(appointmentRepository.count())
                .appointmentsByStatus(apptByStatus)
                .paidPaymentCount(agg.count())
                .grossRevenue(agg.gross())
                .refundedAmount(agg.refunded())
                .netRevenue(agg.net())
                .verifiedKyc(kycRepository.countByStatus(KycStatus.VERIFIED))
                .pendingOrganizations(organizationRepository.countByStatus(OrganizationStatus.PENDING))
                .pendingDoctors(doctorProfileRepository.countByVerificationStatus(DoctorVerificationStatus.PENDING))
                .build();
    }

    /** 특정 월(period=[from,to)) 지표를 계산한다. */
    public PeriodReportResponse periodMetrics(String period, LocalDateTime from, LocalDateTime to) {
        PaymentAggregate agg = aggregatePayments(p ->
                p.getPaidAt() != null && !p.getPaidAt().isBefore(from) && p.getPaidAt().isBefore(to));

        BigDecimal fee = agg.net().multiply(PLATFORM_FEE_RATE)
                .setScale(2, java.math.RoundingMode.HALF_UP);

        return PeriodReportResponse.builder()
                .period(period)
                .newUsers(userRepository.countByCreatedAtBetween(from, to))
                .newAppointments(appointmentRepository.countByCreatedAtBetween(from, to))
                .paidPaymentCount(agg.count())
                .grossRevenue(agg.gross())
                .refundedAmount(agg.refunded())
                .netRevenue(agg.net())
                .platformFee(fee)
                .kycVerified(kycRepository.countByStatusAndVerifiedAtBetween(KycStatus.VERIFIED, from, to))
                .build();
    }

    private PaymentAggregate aggregatePayments(Predicate<Payment> filter) {
        List<Payment> payments = paymentRepository
                .findByStatusIn(List.of(PaymentStatus.PAID, PaymentStatus.PARTIALLY_REFUNDED)).stream()
                .filter(filter)
                .toList();

        BigDecimal gross = payments.stream().map(Payment::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal refunded = payments.stream().map(Payment::getRefundedAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new PaymentAggregate(payments.size(), gross, refunded, gross.subtract(refunded));
    }

    private record PaymentAggregate(long count, BigDecimal gross, BigDecimal refunded, BigDecimal net) {
    }
}
