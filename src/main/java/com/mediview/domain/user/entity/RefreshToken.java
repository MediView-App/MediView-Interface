package com.mediview.domain.user.entity;

import com.mediview.domain.audit.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * 서버측 refresh 토큰 레코드. 회수(revoke)·회전(rotation)·재사용 탐지를 위해 상태를 보관한다.
 * 토큰 값 대신 식별자(jti)만 저장한다.
 */
@Entity
@Table(name = "tbl_refresh_token",
        uniqueConstraints = @UniqueConstraint(name = "uk_refresh_token_jti", columnNames = "jti"))
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RefreshToken extends BaseEntity {

    @Column(nullable = false)
    private String jti;

    @Column(nullable = false)
    private Long userId;

    @Column(nullable = false)
    private LocalDateTime expiresAt;

    @Column(nullable = false)
    @Builder.Default
    private boolean revoked = false;
}
