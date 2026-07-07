package com.mediview.domain.notification.entity;

import com.mediview.domain.audit.BaseEntity;
import com.mediview.domain.user.entity.User;
import jakarta.persistence.*;
import lombok.*;

/**
 * 사용자 디바이스의 푸시 토큰(Expo Push Token). 사용자당 여러 기기를 가질 수 있으며,
 * 토큰은 전역 유일하다(기기가 계정을 바꾸면 소유자만 갱신).
 */
@Entity
@Table(name = "tbl_push_token", uniqueConstraints = @UniqueConstraint(columnNames = "token"))
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PushToken extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, unique = true)
    private String token;

    private String platform;
}
