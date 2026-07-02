package com.mediview.domain.user.service;

import com.mediview.domain.enums.UserStatus;
import com.mediview.domain.exception.BadRequestException;
import com.mediview.domain.exception.NotFoundException;
import com.mediview.domain.user.dto.*;
import com.mediview.domain.user.entity.RefreshToken;
import com.mediview.domain.user.entity.User;
import com.mediview.domain.user.entity.UserProfile;
import com.mediview.domain.user.rbac.RbacService;
import com.mediview.domain.user.repository.RefreshTokenRepository;
import com.mediview.domain.user.repository.UserProfileRepository;
import com.mediview.domain.user.repository.UserRepository;
import com.mediview.global.security.JwtService;
import io.jsonwebtoken.Claims;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RbacService rbacService;
    private final RefreshTokenRepository refreshTokenRepository;
    private final LoginAttemptService loginAttemptService;

    @Override
    @Transactional
    public LoginResponse signup(SignupRequest request) {
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new BadRequestException("Email already exists: " + request.getEmail());
        }

        User user = User.builder()
                .email(request.getEmail())
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .phone(request.getPhone())
                .role(request.getRole())
                .build();
        userRepository.save(user);

        UserProfile profile = UserProfile.builder()
                .user(user)
                .name(request.getName())
                .build();
        userProfileRepository.save(profile);

        // UserRole 과 동일한 이름의 RBAC 역할을 부여한다.
        rbacService.assignDefaultRole(user, user.getRole());

        return issueTokens(user);
    }

    @Override
    @Transactional
    public LoginResponse login(LoginRequest request) {
        // 브루트포스 방어: 연속 실패로 잠긴 계정은 즉시 거부한다.
        if (loginAttemptService.isLocked(request.getEmail())) {
            throw new BadRequestException("로그인 시도가 너무 많습니다. 잠시 후 다시 시도하세요.");
        }

        // 사용자 미존재와 비밀번호 불일치를 동일한 메시지로 처리해 계정 존재 여부 노출(account enumeration)을 막는다.
        User user = userRepository.findByEmail(request.getEmail()).orElse(null);
        if (user == null || !passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            loginAttemptService.recordFailure(request.getEmail());
            throw new BadRequestException("이메일 또는 비밀번호가 올바르지 않습니다.");
        }

        assertActive(user);
        loginAttemptService.reset(request.getEmail());
        return issueTokens(user);
    }

    @Override
    @Transactional
    public LoginResponse refresh(String refreshToken) {
        final Claims claims;
        try {
            claims = jwtService.parseClaims(refreshToken);
        } catch (Exception e) {
            throw new AccessDeniedException("유효하지 않은 refresh 토큰입니다.");
        }
        if (!jwtService.isRefreshToken(claims)) {
            throw new AccessDeniedException("refresh 토큰이 아닙니다.");
        }

        String jti = jwtService.getJti(claims);
        RefreshToken stored = refreshTokenRepository.findByJti(jti).orElse(null);

        // 재사용 탐지: 존재하지 않거나 이미 회수된 jti 로 재발급을 시도하면 탈취 가능성으로 보고
        // 해당 사용자의 모든 refresh 토큰을 회수한다.
        if (stored == null || stored.isRevoked()) {
            Long userId = jwtService.getUserId(claims);
            if (userId != null) {
                refreshTokenRepository.revokeAllByUserId(userId);
            }
            throw new AccessDeniedException("재사용되었거나 무효화된 refresh 토큰입니다.");
        }
        if (stored.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new AccessDeniedException("만료된 refresh 토큰입니다.");
        }

        // 회전(rotation): 사용한 토큰은 즉시 회수하고 새 토큰을 발급한다.
        stored.setRevoked(true);
        refreshTokenRepository.save(stored);

        User user = userRepository.findByEmail(jwtService.getEmail(claims))
                .orElseThrow(() -> new AccessDeniedException("사용자를 찾을 수 없습니다."));
        assertActive(user);

        return issueTokens(user);
    }

    @Override
    @Transactional
    public void logout(String refreshToken) {
        try {
            Claims claims = jwtService.parseClaims(refreshToken);
            refreshTokenRepository.findByJti(jwtService.getJti(claims)).ifPresent(rt -> {
                rt.setRevoked(true);
                refreshTokenRepository.save(rt);
            });
        } catch (Exception ignored) {
            // 유효하지 않은 토큰의 로그아웃은 조용히 성공 처리(정보 노출 방지).
        }
    }

    private void assertActive(User user) {
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new AccessDeniedException("사용할 수 없는 계정 상태입니다: " + user.getStatus());
        }
    }

    private LoginResponse issueTokens(User user) {
        var permissions = rbacService.getPermissionCodes(user.getId());
        String accessToken = jwtService.generateAccessToken(
                user.getId(), user.getEmail(), user.getRole(), permissions);

        // 새 refresh 토큰(jti)을 발급하고 서버측에 기록한다.
        String jti = UUID.randomUUID().toString();
        String refreshToken = jwtService.generateRefreshToken(user.getId(), user.getEmail(), jti);
        refreshTokenRepository.save(RefreshToken.builder()
                .jti(jti)
                .userId(user.getId())
                .expiresAt(LocalDateTime.now().plusNanos(jwtService.getRefreshExpirationMs() * 1_000_000))
                .revoked(false)
                .build());

        return LoginResponse.builder()
                .token(accessToken)
                .refreshToken(refreshToken)
                .email(user.getEmail())
                .role(user.getRole())
                .build();
    }

    @Override
    public UserProfileResponse getMyProfile(String email) {
        User user = findUserByEmail(email);
        UserProfile profile = userProfileRepository.findByUserId(user.getId())
                .orElse(null);

        return buildProfileResponse(user, profile);
    }

    @Override
    @Transactional
    public UserProfileResponse updateMyProfile(String email, UserProfileUpdateRequest request) {
        User user = findUserByEmail(email);
        UserProfile profile = userProfileRepository.findByUserId(user.getId())
                .orElseGet(() -> UserProfile.builder().user(user).name("").build());

        if (request.getName() != null) profile.setName(request.getName());
        if (request.getPhone() != null) user.setPhone(request.getPhone());
        if (request.getBirthdate() != null) profile.setBirthdate(request.getBirthdate());
        if (request.getGender() != null) profile.setGender(request.getGender());

        userRepository.save(user);
        userProfileRepository.save(profile);

        return buildProfileResponse(user, profile);
    }

    private User findUserByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new NotFoundException("User not found: " + email));
    }

    private UserProfileResponse buildProfileResponse(User user, UserProfile profile) {
        UserProfileResponse.UserProfileResponseBuilder builder = UserProfileResponse.builder()
                .id(user.getId())
                .email(user.getEmail())
                .phone(user.getPhone())
                .role(user.getRole())
                .status(user.getStatus());

        if (profile != null) {
            builder.name(profile.getName())
                    .birthdate(profile.getBirthdate())
                    .gender(profile.getGender());
        }

        return builder.build();
    }
}
