package com.mediview.domain.intake.entity;

import com.mediview.domain.appointment.entity.Appointment;
import com.mediview.domain.audit.BaseEntity;
import com.mediview.global.security.CryptoStringConverter;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "tbl_intake_form")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IntakeForm extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "appointment_id", nullable = false)
    private Appointment appointment;

    // 환자 자유서술 증상은 민감정보이므로 at-rest 암호화한다(진료기록과 동일 정책).
    @Convert(converter = CryptoStringConverter.class)
    @Column(columnDefinition = "TEXT")
    private String rawText;

    @Column(columnDefinition = "JSON")
    private String structuredJson;

    private LocalDateTime submittedAt;
}
