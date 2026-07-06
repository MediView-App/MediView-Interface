package com.mediview.domain.user.entity;

import com.mediview.domain.audit.BaseEntity;
import com.mediview.domain.enums.KycStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "tbl_kyc_verification")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class KycVerification extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false)
    private String method;

    @Column(nullable = false)
    private String requestId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private KycStatus status = KycStatus.PENDING;

    private String ciHash;

    private String diHash;

    /** 이메일 OTP 인증번호의 단방향 해시(BCrypt). SMS/PASS 방식에서는 사용하지 않는다. */
    private String codeHash;

    /** 인증번호 검증 시도 횟수. 무차별 대입을 막기 위한 상한 관리에 사용한다. */
    @Column(nullable = false)
    @Builder.Default
    private Integer attemptCount = 0;

    private LocalDateTime verifiedAt;

    private LocalDateTime expiresAt;
}
