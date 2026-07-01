package com.mediview.domain.user.service;

import com.mediview.domain.exception.BadRequestException;
import com.mediview.domain.exception.NotFoundException;
import com.mediview.domain.user.dto.*;
import com.mediview.domain.user.entity.User;
import com.mediview.domain.user.entity.UserProfile;
import com.mediview.domain.user.rbac.RbacService;
import com.mediview.domain.user.repository.UserProfileRepository;
import com.mediview.domain.user.repository.UserRepository;
import com.mediview.global.security.JwtService;
import io.jsonwebtoken.Claims;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RbacService rbacService;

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
    public LoginResponse login(LoginRequest request) {
        // 사용자 미존재와 비밀번호 불일치를 동일한 메시지로 처리해 계정 존재 여부 노출(account enumeration)을 막는다.
        User user = userRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> new BadRequestException("이메일 또는 비밀번호가 올바르지 않습니다."));

        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new BadRequestException("이메일 또는 비밀번호가 올바르지 않습니다.");
        }

        return issueTokens(user);
    }

    @Override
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

        // 재발급 시점의 최신 권한을 반영하기 위해 DB 에서 사용자를 다시 조회한다.
        User user = userRepository.findByEmail(jwtService.getEmail(claims))
                .orElseThrow(() -> new AccessDeniedException("사용자를 찾을 수 없습니다."));

        return issueTokens(user);
    }

    private LoginResponse issueTokens(User user) {
        var permissions = rbacService.getPermissionCodes(user.getId());
        String accessToken = jwtService.generateAccessToken(
                user.getId(), user.getEmail(), user.getRole(), permissions);
        String refreshToken = jwtService.generateRefreshToken(user.getId(), user.getEmail());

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
