package com.mediview.domain.payment.service;

import com.mediview.domain.appointment.entity.Appointment;
import com.mediview.domain.appointment.repository.AppointmentRepository;
import com.mediview.domain.enums.PaymentMethod;
import com.mediview.domain.enums.PaymentStatus;
import com.mediview.domain.enums.UserRole;
import com.mediview.domain.exception.BadRequestException;
import com.mediview.domain.payment.dto.PaymentConfirmRequest;
import com.mediview.domain.payment.dto.PaymentPrepareRequest;
import com.mediview.domain.payment.dto.RefundRequest;
import com.mediview.domain.payment.entity.Payment;
import com.mediview.domain.payment.repository.PaymentRepository;
import com.mediview.domain.payment.repository.RefundRepository;
import com.mediview.domain.user.entity.User;
import com.mediview.global.security.UserPrincipal;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

class PaymentServiceImplTest {

    @Mock private PaymentRepository paymentRepository;
    @Mock private RefundRepository refundRepository;
    @Mock private AppointmentRepository appointmentRepository;
    @Mock private PaymentGateway paymentGateway;

    private PaymentServiceImpl service;
    private AutoCloseable mocks;

    private static final Long PATIENT_ID = 100L;
    private static final Long OTHER_ID = 200L;

    @BeforeEach
    void setUp() {
        mocks = MockitoAnnotations.openMocks(this);
        service = new PaymentServiceImpl(paymentRepository, refundRepository, appointmentRepository,
                paymentGateway, new com.mediview.global.security.access.AccessGuard());
        lenient().when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));
        authenticateAs(PATIENT_ID, UserRole.PATIENT);
    }

    @AfterEach
    void tearDown() throws Exception {
        SecurityContextHolder.clearContext();
        mocks.close();
    }

    // ---- helpers ------------------------------------------------------------

    private void authenticateAs(Long userId, UserRole role) {
        UserPrincipal principal = new UserPrincipal(userId, "user@test.com", role);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    private Appointment appointmentOwnedBy(Long patientId) {
        User patient = User.builder().email("p@test.com").role(UserRole.PATIENT).build();
        patient.setId(patientId);
        Appointment appointment = Appointment.builder().patient(patient).build();
        appointment.setId(1L);
        return appointment;
    }

    private Payment payment(Long id, PaymentStatus status, BigDecimal amount, Long ownerId) {
        Payment p = Payment.builder()
                .appointment(appointmentOwnedBy(ownerId))
                .amount(amount)
                .refundedAmount(BigDecimal.ZERO)
                .method(PaymentMethod.CARD)
                .status(status)
                .build();
        p.setId(id);
        return p;
    }

    // ---- confirmPayment -----------------------------------------------------

    @Test
    void confirmPayment_success_whenPgApprovedAndAmountMatches() {
        Payment p = payment(1L, PaymentStatus.PENDING, new BigDecimal("10000"), PATIENT_ID);
        when(paymentRepository.findById(1L)).thenReturn(java.util.Optional.of(p));
        when(paymentGateway.verify(anyString(), any()))
                .thenReturn(new PaymentGateway.PgVerificationResult(true, new BigDecimal("10000")));

        PaymentConfirmRequest req = new PaymentConfirmRequest();
        req.setPaymentId(1L);
        req.setPgTxId("pg_tx_123");

        var res = service.confirmPayment(req);

        assertThat(res.getStatus()).isEqualTo(PaymentStatus.PAID);
        assertThat(p.getPgTxId()).isEqualTo("pg_tx_123");
        assertThat(p.getPaidAt()).isNotNull();
    }

    @Test
    void confirmPayment_rejects_whenNotOwner() {
        Payment p = payment(1L, PaymentStatus.PENDING, new BigDecimal("10000"), OTHER_ID);
        when(paymentRepository.findById(1L)).thenReturn(java.util.Optional.of(p));

        PaymentConfirmRequest req = new PaymentConfirmRequest();
        req.setPaymentId(1L);
        req.setPgTxId("pg_tx_123");

        assertThatThrownBy(() -> service.confirmPayment(req))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void confirmPayment_idempotent_whenAlreadyPaid() {
        Payment p = payment(1L, PaymentStatus.PAID, new BigDecimal("10000"), PATIENT_ID);
        when(paymentRepository.findById(1L)).thenReturn(java.util.Optional.of(p));

        PaymentConfirmRequest req = new PaymentConfirmRequest();
        req.setPaymentId(1L);
        req.setPgTxId("pg_tx_123");

        assertThatThrownBy(() -> service.confirmPayment(req))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void confirmPayment_fails_whenAmountMismatch() {
        Payment p = payment(1L, PaymentStatus.PENDING, new BigDecimal("10000"), PATIENT_ID);
        when(paymentRepository.findById(1L)).thenReturn(java.util.Optional.of(p));
        when(paymentGateway.verify(anyString(), any()))
                .thenReturn(new PaymentGateway.PgVerificationResult(true, new BigDecimal("9000")));

        PaymentConfirmRequest req = new PaymentConfirmRequest();
        req.setPaymentId(1L);
        req.setPgTxId("pg_tx_123");

        assertThatThrownBy(() -> service.confirmPayment(req)).isInstanceOf(BadRequestException.class);
        assertThat(p.getStatus()).isEqualTo(PaymentStatus.FAILED);
    }

    @Test
    void confirmPayment_fails_whenPgNotApproved() {
        Payment p = payment(1L, PaymentStatus.PENDING, new BigDecimal("10000"), PATIENT_ID);
        when(paymentRepository.findById(1L)).thenReturn(java.util.Optional.of(p));
        when(paymentGateway.verify(anyString(), any()))
                .thenReturn(new PaymentGateway.PgVerificationResult(false, BigDecimal.ZERO));

        PaymentConfirmRequest req = new PaymentConfirmRequest();
        req.setPaymentId(1L);
        req.setPgTxId("pg_tx_123");

        assertThatThrownBy(() -> service.confirmPayment(req)).isInstanceOf(BadRequestException.class);
        assertThat(p.getStatus()).isEqualTo(PaymentStatus.FAILED);
    }

    // ---- createRefund -------------------------------------------------------

    @Test
    void createRefund_rejects_whenAmountExceedsRemaining() {
        Payment p = payment(1L, PaymentStatus.PAID, new BigDecimal("10000"), PATIENT_ID);
        when(paymentRepository.findById(1L)).thenReturn(java.util.Optional.of(p));

        RefundRequest req = new RefundRequest();
        req.setPaymentId(1L);
        req.setAmount(new BigDecimal("15000"));

        assertThatThrownBy(() -> service.createRefund(req)).isInstanceOf(BadRequestException.class);
    }

    @Test
    void createRefund_partialThenFull_transitionsStatus() {
        Payment p = payment(1L, PaymentStatus.PAID, new BigDecimal("10000"), PATIENT_ID);
        when(paymentRepository.findById(1L)).thenReturn(java.util.Optional.of(p));
        when(refundRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(paymentGateway.cancel(any(), any(), any()))
                .thenReturn(new PaymentGateway.PgCancelResult(true));

        RefundRequest partial = new RefundRequest();
        partial.setPaymentId(1L);
        partial.setAmount(new BigDecimal("4000"));
        service.createRefund(partial);

        assertThat(p.getStatus()).isEqualTo(PaymentStatus.PARTIALLY_REFUNDED);
        assertThat(p.getRefundedAmount()).isEqualByComparingTo("4000");

        RefundRequest rest = new RefundRequest();
        rest.setPaymentId(1L);
        rest.setAmount(new BigDecimal("6000"));
        service.createRefund(rest);

        assertThat(p.getStatus()).isEqualTo(PaymentStatus.REFUNDED);
        assertThat(p.getRefundedAmount()).isEqualByComparingTo("10000");
    }

    @Test
    void createRefund_rejects_whenNotPaid() {
        Payment p = payment(1L, PaymentStatus.PENDING, new BigDecimal("10000"), PATIENT_ID);
        when(paymentRepository.findById(1L)).thenReturn(java.util.Optional.of(p));

        RefundRequest req = new RefundRequest();
        req.setPaymentId(1L);
        req.setAmount(new BigDecimal("1000"));

        assertThatThrownBy(() -> service.createRefund(req)).isInstanceOf(BadRequestException.class);
    }

    // ---- preparePayment -----------------------------------------------------

    @Test
    void preparePayment_rejects_whenNotOwnerOfAppointment() {
        Appointment appointment = appointmentOwnedBy(OTHER_ID);
        when(appointmentRepository.findById(1L)).thenReturn(java.util.Optional.of(appointment));

        PaymentPrepareRequest req = new PaymentPrepareRequest();
        req.setAppointmentId(1L);
        req.setAmount(new BigDecimal("10000"));
        req.setMethod(PaymentMethod.CARD);

        assertThatThrownBy(() -> service.preparePayment(req)).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void preparePayment_allowsAdmin_regardlessOfOwner() {
        authenticateAs(999L, UserRole.ADMIN);
        Appointment appointment = appointmentOwnedBy(OTHER_ID);
        when(appointmentRepository.findById(1L)).thenReturn(java.util.Optional.of(appointment));

        PaymentPrepareRequest req = new PaymentPrepareRequest();
        req.setAppointmentId(1L);
        req.setAmount(new BigDecimal("10000"));
        req.setMethod(PaymentMethod.CARD);

        var res = service.preparePayment(req);
        assertThat(res.getStatus()).isEqualTo(PaymentStatus.PENDING);
    }
}
