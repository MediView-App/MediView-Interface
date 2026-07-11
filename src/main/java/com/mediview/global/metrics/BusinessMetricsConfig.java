package com.mediview.global.metrics;

import com.mediview.domain.appointment.repository.AppointmentRepository;
import com.mediview.domain.consultation.repository.ConsultSessionRepository;
import com.mediview.domain.enums.PaymentStatus;
import com.mediview.domain.payment.repository.PaymentRepository;
import com.mediview.domain.user.repository.UserRepository;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;

/**
 * 비즈니스 지표를 Prometheus 게이지로 노출한다(/actuator/prometheus).
 * 각 스크레이프마다 count 쿼리를 수행하므로 소규모 서비스에 적합하다.
 *
 * 파생 지표 예:
 *  - 결제 성공률 = mediview_payments_paid_total / mediview_payments_total
 */
@Configuration
@RequiredArgsConstructor
public class BusinessMetricsConfig {

    private final MeterRegistry registry;
    private final UserRepository userRepository;
    private final AppointmentRepository appointmentRepository;
    private final ConsultSessionRepository consultSessionRepository;
    private final PaymentRepository paymentRepository;

    @PostConstruct
    void registerGauges() {
        Gauge.builder("mediview.users.total", userRepository, r -> r.count())
                .description("총 사용자 수").register(registry);
        Gauge.builder("mediview.appointments.total", appointmentRepository, r -> r.count())
                .description("총 예약 수").register(registry);
        Gauge.builder("mediview.consult.sessions.total", consultSessionRepository, r -> r.count())
                .description("총 상담 세션 수").register(registry);
        Gauge.builder("mediview.payments.total", paymentRepository, r -> r.count())
                .description("총 결제 수").register(registry);
        Gauge.builder("mediview.payments.paid.total", paymentRepository,
                        r -> r.countByStatus(PaymentStatus.PAID))
                .description("성공(PAID) 결제 수").register(registry);
        Gauge.builder("mediview.payments.failed.total", paymentRepository,
                        r -> r.countByStatus(PaymentStatus.FAILED))
                .description("실패(FAILED) 결제 수").register(registry);
    }
}
