package com.mediview.domain.payment.service;

import com.mediview.domain.appointment.entity.Appointment;
import com.mediview.domain.document.pdf.HtmlToPdf;
import com.mediview.domain.enums.PaymentStatus;
import com.mediview.domain.exception.BadRequestException;
import com.mediview.domain.exception.NotFoundException;
import com.mediview.domain.organization.entity.Organization;
import com.mediview.domain.payment.entity.Payment;
import com.mediview.domain.payment.repository.PaymentRepository;
import com.mediview.domain.user.entity.UserProfile;
import com.mediview.domain.user.repository.UserProfileRepository;
import com.mediview.global.security.access.AccessGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.thymeleaf.ITemplateEngine;
import org.thymeleaf.context.Context;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 결제 영수증 PDF 렌더링. 결제 완료(또는 환불) 건에 대해 서식(Thymeleaf) 기반 PDF 를 생성한다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PaymentReceiptService {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final PaymentRepository paymentRepository;
    private final UserProfileRepository userProfileRepository;
    private final AccessGuard accessGuard;
    private final ITemplateEngine templateEngine;
    private final HtmlToPdf htmlToPdf;

    public record RenderedReceipt(byte[] bytes, String fileName) {
    }

    public RenderedReceipt render(Long paymentId) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new NotFoundException("Payment not found: " + paymentId));

        Appointment appointment = payment.getAppointment();
        // 영수증은 결제 소유자(환자)만 발급받을 수 있다.
        accessGuard.assertOwner(appointment.getPatient().getId());

        if (payment.getStatus() == PaymentStatus.PENDING || payment.getStatus() == PaymentStatus.FAILED) {
            throw new BadRequestException("결제 완료된 건만 영수증을 발급할 수 있습니다.");
        }

        UserProfile patient = userProfileRepository.findByUserId(appointment.getPatient().getId()).orElse(null);
        UserProfile doctor = userProfileRepository.findByUserId(appointment.getDoctor().getId()).orElse(null);
        Organization org = appointment.getOrganization();
        LocalDateTime paidAt = payment.getPaidAt() != null ? payment.getPaidAt() : payment.getCreatedAt();

        Context ctx = new Context();
        ctx.setVariable("receiptNo", String.format("MV-R-%d-%06d",
                paidAt != null ? paidAt.getYear() : 0, payment.getId()));
        ctx.setVariable("paidAt", paidAt != null ? paidAt.format(DATE_TIME) : "-");
        ctx.setVariable("patientName", patient != null ? patient.getName() : "-");
        ctx.setVariable("doctorName", doctor != null ? doctor.getName() : "-");
        ctx.setVariable("orgName", org != null ? org.getName() : "-");
        ctx.setVariable("orgBizNo", org != null ? org.getBizNo() : "-");
        ctx.setVariable("orgAddress", org != null && org.getAddress() != null ? org.getAddress() : "-");
        ctx.setVariable("method", payment.getMethod() != null ? payment.getMethod().name() : "-");
        ctx.setVariable("status", payment.getStatus().name());
        ctx.setVariable("amount", format(payment.getAmount()));
        ctx.setVariable("refunded", format(payment.getRefundedAmount()));
        ctx.setVariable("netAmount", format(payment.getAmount().subtract(payment.getRefundedAmount())));
        ctx.setVariable("pgTxId", payment.getPgTxId() != null ? payment.getPgTxId() : "-");

        String html = templateEngine.process("documents/receipt", ctx);
        byte[] bytes = htmlToPdf.convert(html);
        return new RenderedReceipt(bytes, "MediView_receipt_" + payment.getId() + ".pdf");
    }

    private String format(BigDecimal v) {
        if (v == null) {
            return "0";
        }
        return String.format("%,d", v.longValue());
    }
}
