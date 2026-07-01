package com.mediview.domain.payment.service;

import com.mediview.domain.appointment.entity.Appointment;
import com.mediview.domain.enums.PaymentMethod;
import com.mediview.domain.enums.PaymentStatus;
import com.mediview.domain.exception.BadRequestException;
import com.mediview.domain.organization.entity.Organization;
import com.mediview.domain.organization.repository.OrganizationRepository;
import com.mediview.domain.payment.dto.SettlementResponse;
import com.mediview.domain.payment.entity.Payment;
import com.mediview.domain.payment.repository.PaymentRepository;
import com.mediview.domain.payment.repository.SettlementRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

class SettlementServiceImplTest {

    @Mock private SettlementRepository settlementRepository;
    @Mock private PaymentRepository paymentRepository;
    @Mock private OrganizationRepository organizationRepository;

    private SettlementServiceImpl service;
    private AutoCloseable mocks;

    private static final Long ORG_ID = 7L;

    @BeforeEach
    void setUp() {
        mocks = MockitoAnnotations.openMocks(this);
        service = new SettlementServiceImpl(settlementRepository, paymentRepository, organizationRepository);
        Organization org = Organization.builder().name("의원").build();
        org.setId(ORG_ID);
        lenient().when(organizationRepository.findById(ORG_ID)).thenReturn(Optional.of(org));
        lenient().when(settlementRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @AfterEach
    void tearDown() throws Exception {
        mocks.close();
    }

    private Payment payment(BigDecimal amount, BigDecimal refunded, PaymentStatus status, LocalDateTime paidAt) {
        Organization org = Organization.builder().name("의원").build();
        org.setId(ORG_ID);
        Appointment appt = Appointment.builder().organization(org).build();
        appt.setId(1L);
        return Payment.builder()
                .appointment(appt).amount(amount).refundedAmount(refunded)
                .method(PaymentMethod.CARD).status(status).paidAt(paidAt).build();
    }

    @Test
    void deductsRefunds_fromSettlementTotalAndFee() {
        when(settlementRepository.existsByPeriod("2026-06")).thenReturn(false);
        when(paymentRepository.findByStatusIn(any())).thenReturn(List.of(
                payment(new BigDecimal("10000"), BigDecimal.ZERO, PaymentStatus.PAID,
                        LocalDateTime.of(2026, 6, 10, 12, 0)),
                payment(new BigDecimal("10000"), new BigDecimal("4000"), PaymentStatus.PARTIALLY_REFUNDED,
                        LocalDateTime.of(2026, 6, 20, 12, 0))
        ));

        List<SettlementResponse> result = service.generateSettlements("2026-06");

        assertThat(result).hasSize(1);
        // 순매출 = 10000 + (10000 - 4000) = 16000, 수수료 5% = 800
        assertThat(result.get(0).getTotalAmount()).isEqualByComparingTo("16000");
        assertThat(result.get(0).getPlatformFee()).isEqualByComparingTo("800.00");
    }

    @Test
    void rejects_whenPeriodAlreadySettled() {
        when(settlementRepository.existsByPeriod("2026-06")).thenReturn(true);
        assertThatThrownBy(() -> service.generateSettlements("2026-06"))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void excludesPayments_paidOutsidePeriod() {
        when(settlementRepository.existsByPeriod("2026-06")).thenReturn(false);
        when(paymentRepository.findByStatusIn(any())).thenReturn(List.of(
                payment(new BigDecimal("10000"), BigDecimal.ZERO, PaymentStatus.PAID,
                        LocalDateTime.of(2026, 5, 31, 23, 0)) // 5월 결제 → 6월 정산 제외
        ));

        List<SettlementResponse> result = service.generateSettlements("2026-06");

        assertThat(result).isEmpty();
    }

    @Test
    void rejects_invalidPeriodFormat() {
        assertThatThrownBy(() -> service.generateSettlements("2026/06"))
                .isInstanceOf(BadRequestException.class);
    }
}
