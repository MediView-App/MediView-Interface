package com.mediview.domain.admin.service;

import com.mediview.domain.admin.dto.AdminUserResponse;
import com.mediview.domain.enums.UserRole;
import com.mediview.domain.enums.UserStatus;
import com.mediview.domain.exception.NotFoundException;
import com.mediview.domain.user.entity.User;
import com.mediview.domain.user.repository.RefreshTokenRepository;
import com.mediview.domain.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 관리자 사용자 관리: 목록/검색 및 계정 상태 변경.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminUserService {

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;

    public List<AdminUserResponse> listUsers(UserRole role, UserStatus status, String email) {
        List<User> users;
        if (StringUtils.hasText(email)) {
            users = userRepository.findByEmailContainingIgnoreCase(email);
        } else if (status != null) {
            users = userRepository.findByStatus(status);
        } else if (role != null) {
            users = userRepository.findByRole(role);
        } else {
            users = userRepository.findAll();
        }
        return users.stream().map(this::toResponse).toList();
    }

    /** 서버 페이지네이션 + 필터. 데이터가 늘어도 전체 로딩하지 않는다. */
    public Page<AdminUserResponse> listUsers(UserRole role, UserStatus status, String email, Pageable pageable) {
        String kw = StringUtils.hasText(email) ? email.trim() : null;
        return userRepository.searchForAdmin(role, status, kw, pageable).map(this::toResponse);
    }

    @Transactional
    public AdminUserResponse changeStatus(Long userId, UserStatus status) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("User not found: " + userId));

        user.setStatus(status);
        userRepository.save(user);

        // 정지/탈퇴 시에는 활성 세션을 즉시 끊기 위해 refresh 토큰을 모두 회수한다.
        if (status == UserStatus.SUSPENDED || status == UserStatus.WITHDRAWN || status == UserStatus.INACTIVE) {
            refreshTokenRepository.revokeAllByUserId(userId);
        }
        return toResponse(user);
    }

    private AdminUserResponse toResponse(User u) {
        return AdminUserResponse.builder()
                .id(u.getId())
                .email(u.getEmail())
                .phone(u.getPhone())
                .role(u.getRole())
                .status(u.getStatus())
                .createdAt(u.getCreatedAt())
                .build();
    }
}
