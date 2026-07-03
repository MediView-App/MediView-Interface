package com.mediview.domain.organization.entity;

import com.mediview.domain.audit.BaseEntity;
import com.mediview.domain.enums.DoctorVerificationStatus;
import com.mediview.domain.user.entity.User;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "tbl_doctor_profile")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DoctorProfile extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "org_id", nullable = false)
    private Organization organization;

    private String licenseNoHash;

    private String specialty;

    /** 면허 검증 상태. VERIFIED 인 의사만 진료에 배정될 수 있다. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private DoctorVerificationStatus verificationStatus = DoctorVerificationStatus.PENDING;

    private LocalDateTime verifiedAt;
}
