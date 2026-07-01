package com.mediview.domain.payment.service;

import com.mediview.domain.enums.PaymentStatus;
import com.mediview.domain.exception.BadRequestException;
import com.mediview.domain.organization.entity.Organization;
import com.mediview.domain.organization.repository.OrganizationRepository;
import com.mediview.domain.payment.dto.SettlementResponse;
import com.mediview.domain.payment.entity.Payment;
import com.mediview.domain.payment.entity.Settlement;
import com.mediview.domain.payment.repository.PaymentRepository;
import com.mediview.domain.payment.repository.SettlementRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SettlementServiceImpl implements SettlementService {

    private static final BigDecimal PLATFORM_FEE_RATE = new BigDecimal("0.05");

    private final SettlementRepository settlementRepository;
    private final PaymentRepository paymentRepository;
    private final OrganizationRepository organizationRepository;

    @Override
    @Transactional
    public List<SettlementResponse> generateSettlements(String period) {
        YearMonth month = parsePeriod(period);

        // 멱등성: 같은 기간을 두 번 정산하지 않는다(중복 정산 방지).
        if (settlementRepository.existsByPeriod(period)) {
            throw new BadRequestException("이미 정산이 생성된 기간입니다: " + period);
        }

        LocalDateTime from = month.atDay(1).atStartOfDay();
        LocalDateTime to = month.plusMonths(1).atDay(1).atStartOfDay();

        // 결제 완료/부분환불 건만 대상으로 하고, 해당 기간에 결제된 것만 포함한다.
        List<Payment> payments = paymentRepository
                .findByStatusIn(List.of(PaymentStatus.PAID, PaymentStatus.PARTIALLY_REFUNDED)).stream()
                .filter(p -> p.getPaidAt() != null
                        && !p.getPaidAt().isBefore(from) && p.getPaidAt().isBefore(to))
                .toList();

        Map<Long, List<Payment>> byOrg = payments.stream()
                .collect(Collectors.groupingBy(p -> p.getAppointment().getOrganization().getId()));

        List<Settlement> settlements = new ArrayList<>();
        for (Map.Entry<Long, List<Payment>> entry : byOrg.entrySet()) {
            Organization org = organizationRepository.findById(entry.getKey()).orElse(null);
            if (org == null) continue;

            // 순매출 = Σ(결제금액 − 누적환불금액). 환불된 금액에는 정산/수수료를 매기지 않는다.
            BigDecimal net = entry.getValue().stream()
                    .map(p -> p.getAmount().subtract(p.getRefundedAmount()))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            if (net.signum() <= 0) {
                continue; // 전액 환불 등으로 정산할 금액이 없으면 건너뛴다.
            }

            BigDecimal fee = net.multiply(PLATFORM_FEE_RATE).setScale(2, RoundingMode.HALF_UP);

            settlements.add(Settlement.builder()
                    .organization(org)
                    .period(period)
                    .totalAmount(net)
                    .platformFee(fee)
                    .status("GENERATED")
                    .build());
        }

        settlementRepository.saveAll(settlements);
        return settlements.stream().map(this::toResponse).toList();
    }

    /** period 는 "yyyy-MM" 형식이어야 한다. */
    private YearMonth parsePeriod(String period) {
        try {
            return YearMonth.parse(period);
        } catch (DateTimeParseException e) {
            throw new BadRequestException("정산 기간 형식이 올바르지 않습니다(yyyy-MM): " + period);
        }
    }

    @Override
    public List<SettlementResponse> getSettlementsByPeriod(String period) {
        return settlementRepository.findByPeriod(period).stream()
                .map(this::toResponse).toList();
    }

    @Override
    public List<SettlementResponse> getSettlementsByOrganization(Long organizationId) {
        return settlementRepository.findByOrganizationId(organizationId).stream()
                .map(this::toResponse).toList();
    }

    private SettlementResponse toResponse(Settlement s) {
        return SettlementResponse.builder()
                .id(s.getId())
                .organizationId(s.getOrganization().getId())
                .organizationName(s.getOrganization().getName())
                .period(s.getPeriod())
                .totalAmount(s.getTotalAmount())
                .platformFee(s.getPlatformFee())
                .status(s.getStatus())
                .createdAt(s.getCreatedAt())
                .build();
    }
}
