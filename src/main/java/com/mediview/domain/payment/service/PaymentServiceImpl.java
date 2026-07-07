package com.mediview.domain.payment.service;

import com.mediview.domain.appointment.entity.Appointment;
import com.mediview.domain.appointment.repository.AppointmentRepository;
import com.mediview.domain.enums.PaymentStatus;
import com.mediview.domain.exception.BadRequestException;
import com.mediview.domain.exception.NotFoundException;
import com.mediview.domain.payment.dto.*;
import com.mediview.domain.payment.entity.Payment;
import com.mediview.domain.payment.entity.Refund;
import com.mediview.domain.payment.repository.PaymentRepository;
import com.mediview.domain.payment.repository.RefundRepository;
import com.mediview.global.security.access.AccessGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PaymentServiceImpl implements PaymentService {

    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;
    private final AppointmentRepository appointmentRepository;
    private final PaymentGateway paymentGateway;
    private final AccessGuard accessGuard;

    @Override
    @Transactional
    public PaymentResponse preparePayment(PaymentPrepareRequest request) {
        Appointment appointment = appointmentRepository.findById(request.getAppointmentId())
                .orElseThrow(() -> new NotFoundException("Appointment not found"));

        // 본인(환자) 의 예약에 대해서만 결제를 생성할 수 있다.
        assertAppointmentOwner(appointment);

        if (request.getAmount() == null || request.getAmount().signum() <= 0) {
            throw new BadRequestException("결제 금액은 0보다 커야 합니다.");
        }

        Payment payment = Payment.builder()
                .appointment(appointment)
                .amount(request.getAmount())
                .method(request.getMethod())
                .status(PaymentStatus.PENDING)
                .build();
        paymentRepository.save(payment);

        return toResponse(payment);
    }

    @Override
    @Transactional
    public PaymentResponse confirmPayment(PaymentConfirmRequest request) {
        Payment payment = paymentRepository.findById(request.getPaymentId())
                .orElseThrow(() -> new NotFoundException("Payment not found"));

        assertPaymentOwner(payment);

        // 멱등성: 이미 처리된 결제는 다시 확정하지 않는다.
        if (payment.getStatus() != PaymentStatus.PENDING) {
            throw new BadRequestException("이미 처리된 결제입니다. (status=" + payment.getStatus() + ")");
        }

        // 핵심: PG 서버로부터 실제 승인 및 금액 일치를 검증한다. 클라이언트의 성공 여부는 신뢰하지 않는다.
        PaymentGateway.PgVerificationResult result =
                paymentGateway.verify(request.getPgTxId(), payment.getAmount());

        if (!result.approved()) {
            payment.setStatus(PaymentStatus.FAILED);
            paymentRepository.save(payment);
            throw new BadRequestException("PG 결제 승인 확인에 실패했습니다.");
        }
        if (result.approvedAmount() == null
                || result.approvedAmount().compareTo(payment.getAmount()) != 0) {
            payment.setStatus(PaymentStatus.FAILED);
            paymentRepository.save(payment);
            throw new BadRequestException("승인 금액이 주문 금액과 일치하지 않습니다.");
        }

        payment.setStatus(PaymentStatus.PAID);
        payment.setPgTxId(request.getPgTxId());
        payment.setPaidAt(LocalDateTime.now());
        paymentRepository.save(payment);

        return toResponse(payment);
    }

    @Override
    @Transactional
    public RefundResponse createRefund(RefundRequest request) {
        Payment payment = paymentRepository.findById(request.getPaymentId())
                .orElseThrow(() -> new NotFoundException("Payment not found"));

        assertPaymentOwner(payment);

        if (payment.getStatus() != PaymentStatus.PAID
                && payment.getStatus() != PaymentStatus.PARTIALLY_REFUNDED) {
            throw new BadRequestException("환불 가능한 상태가 아닙니다. (status=" + payment.getStatus() + ")");
        }

        BigDecimal amount = request.getAmount();
        if (amount == null || amount.signum() <= 0) {
            throw new BadRequestException("환불 금액은 0보다 커야 합니다.");
        }

        BigDecimal remaining = payment.getAmount().subtract(payment.getRefundedAmount());
        if (amount.compareTo(remaining) > 0) {
            throw new BadRequestException(
                    "환불 금액이 잔여 환불 가능 금액(" + remaining + ")을 초과합니다.");
        }

        // 실제 PG 취소를 먼저 수행하고, 성공했을 때에만 로컬 환불 이력을 기록한다.
        PaymentGateway.PgCancelResult cancelResult =
                paymentGateway.cancel(payment.getPgTxId(), amount, request.getReason());
        if (cancelResult == null || !cancelResult.cancelled()) {
            throw new BadRequestException("PG 결제 취소에 실패했습니다.");
        }

        Refund refund = Refund.builder()
                .payment(payment)
                .amount(amount)
                .reason(request.getReason())
                .status(PaymentStatus.REFUNDED)
                .processedAt(LocalDateTime.now())
                .build();
        refundRepository.save(refund);

        BigDecimal newRefunded = payment.getRefundedAmount().add(amount);
        payment.setRefundedAmount(newRefunded);
        payment.setStatus(newRefunded.compareTo(payment.getAmount()) >= 0
                ? PaymentStatus.REFUNDED : PaymentStatus.PARTIALLY_REFUNDED);
        paymentRepository.save(payment);

        return RefundResponse.builder()
                .id(refund.getId())
                .paymentId(refund.getPayment().getId())
                .amount(refund.getAmount())
                .reason(refund.getReason())
                .status(refund.getStatus())
                .processedAt(refund.getProcessedAt())
                .build();
    }

    private void assertPaymentOwner(Payment payment) {
        // 결제는 예약의 환자 소유다.
        accessGuard.assertOwner(payment.getAppointment().getPatient().getId());
    }

    private void assertAppointmentOwner(Appointment appointment) {
        accessGuard.assertOwner(appointment.getPatient().getId());
    }

    private PaymentResponse toResponse(Payment p) {
        return PaymentResponse.builder()
                .id(p.getId())
                .appointmentId(p.getAppointment().getId())
                .amount(p.getAmount())
                .status(p.getStatus())
                .method(p.getMethod())
                .pgTxId(p.getPgTxId())
                .paidAt(p.getPaidAt())
                .build();
    }
}
