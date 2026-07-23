package com.mediview.domain.admin.service;

import com.mediview.domain.admin.dto.PeriodReportResponse;
import com.mediview.domain.appointment.repository.AppointmentRepository;
import com.mediview.domain.enums.KycStatus;
import com.mediview.domain.enums.PaymentStatus;
import com.mediview.domain.payment.entity.Payment;
import com.mediview.domain.payment.repository.PaymentRepository;
import com.mediview.domain.user.repository.KycVerificationRepository;
import com.mediview.domain.user.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

class AdminStatsServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private AppointmentRepository appointmentRepository;
    @Mock private PaymentRepository paymentRepository;
    @Mock private KycVerificationRepository kycRepository;
    @Mock private com.mediview.domain.organization.repository.OrganizationRepository organizationRepository;
    @Mock private com.mediview.domain.organization.repository.DoctorProfileRepository doctorProfileRepository;

    private AdminStatsService service;
    private AutoCloseable mocks;

    @BeforeEach
    void setUp() {
        mocks = MockitoAnnotations.openMocks(this);
        service = new AdminStatsService(userRepository, appointmentRepository, paymentRepository,
                kycRepository, organizationRepository, doctorProfileRepository);
    }

    @AfterEach
    void tearDown() throws Exception {
        mocks.close();
    }

    private Payment payment(String amount, String refunded, PaymentStatus status, LocalDateTime paidAt) {
        return Payment.builder()
                .amount(new BigDecimal(amount)).refundedAmount(new BigDecimal(refunded))
                .status(status).paidAt(paidAt).build();
    }

    @Test
    void periodMetrics_computesNetRevenueAndFee() {
        LocalDateTime from = LocalDateTime.of(2026, 6, 1, 0, 0);
        LocalDateTime to = LocalDateTime.of(2026, 7, 1, 0, 0);

        when(paymentRepository.findByStatusIn(any())).thenReturn(List.of(
                payment("10000", "0", PaymentStatus.PAID, LocalDateTime.of(2026, 6, 10, 9, 0)),
                payment("10000", "4000", PaymentStatus.PARTIALLY_REFUNDED, LocalDateTime.of(2026, 6, 20, 9, 0)),
                payment("5000", "0", PaymentStatus.PAID, LocalDateTime.of(2026, 5, 30, 9, 0)) // 범위 밖
        ));
        lenient().when(userRepository.countByCreatedAtBetween(any(), any())).thenReturn(3L);
        lenient().when(appointmentRepository.countByCreatedAtBetween(any(), any())).thenReturn(7L);
        lenient().when(kycRepository.countByStatusAndVerifiedAtBetween(eq(KycStatus.VERIFIED), any(), any()))
                .thenReturn(2L);

        PeriodReportResponse m = service.periodMetrics("2026-06", from, to);

        assertThat(m.getPaidPaymentCount()).isEqualTo(2);          // 범위 밖 1건 제외
        assertThat(m.getGrossRevenue()).isEqualByComparingTo("20000");
        assertThat(m.getRefundedAmount()).isEqualByComparingTo("4000");
        assertThat(m.getNetRevenue()).isEqualByComparingTo("16000");
        assertThat(m.getPlatformFee()).isEqualByComparingTo("800.00"); // 16000 * 5%
        assertThat(m.getNewUsers()).isEqualTo(3);
        assertThat(m.getNewAppointments()).isEqualTo(7);
        assertThat(m.getKycVerified()).isEqualTo(2);
    }
}
