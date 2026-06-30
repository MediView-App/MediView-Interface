package com.mediview.domain.consultation.entity;

import com.mediview.domain.appointment.entity.Appointment;
import com.mediview.domain.audit.BaseEntity;
import com.mediview.global.security.CryptoStringConverter;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "tbl_medical_record")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MedicalRecord extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "appointment_id", nullable = false, unique = true)
    private Appointment appointment;

    // 진료기록은 민감정보이므로 at-rest 암호화한다(AES-256-GCM).
    // 암호문 길이가 늘어나므로 컬럼 길이를 충분히 확보한다.
    @Convert(converter = CryptoStringConverter.class)
    @Column(columnDefinition = "TEXT")
    private String doctorNote;

    private String tags;
}
