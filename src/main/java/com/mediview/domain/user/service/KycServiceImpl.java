package com.mediview.domain.user.service;

import com.mediview.domain.enums.KycStatus;
import com.mediview.domain.exception.BadRequestException;
import com.mediview.domain.exception.NotFoundException;
import com.mediview.domain.user.dto.KycRequestDto;
import com.mediview.domain.user.dto.KycResponse;
import com.mediview.domain.user.dto.KycVerifyDto;
import com.mediview.domain.user.entity.KycVerification;
import com.mediview.domain.user.entity.User;
import com.mediview.domain.user.entity.UserProfile;
import com.mediview.domain.user.repository.KycVerificationRepository;
import com.mediview.domain.user.repository.UserProfileRepository;
import com.mediview.domain.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class KycServiceImpl implements KycService {

    /** 이메일 OTP 방식 식별자. */
    private static final String METHOD_EMAIL = "EMAIL";
    /** 인증번호 검증 최대 시도 횟수. */
    private static final int MAX_ATTEMPTS = 5;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final KycVerificationRepository kycRepository;
    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final KycProvider kycProvider;
    private final PasswordEncoder passwordEncoder;
    private final EmailSender emailSender;

    @Override
    @Transactional
    public KycResponse requestVerification(String email, KycRequestDto request) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new NotFoundException("User not found"));

        String requestId = UUID.randomUUID().toString();

        KycVerification kyc = KycVerification.builder()
                .user(user)
                .method(request.getMethod())
                .requestId(requestId)
                .status(KycStatus.PENDING)
                .expiresAt(LocalDateTime.now().plusMinutes(5))
                .build();

        // 이메일 방식: 6자리 인증번호를 생성해 해시로 저장하고 가입 이메일로 발송한다.
        if (isEmailMethod(request.getMethod())) {
            String code = generateCode();
            kyc.setCodeHash(passwordEncoder.encode(code));
            kycRepository.save(kyc);
            emailSender.send(
                    user.getEmail(),
                    "[MediView] 이메일 인증번호",
                    "인증번호 [" + code + "] 를 5분 이내에 입력해 주세요.\n"
                            + "본인이 요청하지 않았다면 이 메일을 무시하세요.");
        } else {
            kycRepository.save(kyc);
        }

        return toResponse(kyc);
    }

    @Override
    @Transactional
    public KycResponse verify(String email, KycVerifyDto request) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new NotFoundException("User not found"));

        KycVerification kyc = kycRepository.findByRequestId(request.getRequestId())
                .orElseThrow(() -> new NotFoundException("KYC request not found"));

        if (kyc.getStatus() != KycStatus.PENDING) {
            throw new BadRequestException("KYC request is not in PENDING status");
        }

        if (kyc.getExpiresAt().isBefore(LocalDateTime.now())) {
            kyc.setStatus(KycStatus.EXPIRED);
            kycRepository.save(kyc);
            throw new BadRequestException("KYC request has expired");
        }

        // 이메일 OTP: 저장된 인증번호 해시와 대조한다(시도 횟수 제한).
        if (isEmailMethod(kyc.getMethod())) {
            return verifyEmailOtp(user, kyc, request.getVerificationCode());
        }

        // 그 외(SMS/PASS): 외부 본인확인기관에 실제 검증을 위임한다.
        KycProvider.KycVerificationResult result =
                kycProvider.verify(kyc.getRequestId(), kyc.getMethod(), request.getVerificationCode());

        if (!result.verified()) {
            kyc.setStatus(KycStatus.FAILED);
            kycRepository.save(kyc);
            throw new BadRequestException("본인확인에 실패했습니다.");
        }

        kyc.setStatus(KycStatus.VERIFIED);
        kyc.setVerifiedAt(LocalDateTime.now());
        kyc.setCiHash(result.ci());
        kyc.setDiHash(result.di());
        kycRepository.save(kyc);

        // Update user profile with verification
        UserProfile profile = userProfileRepository.findByUserId(user.getId()).orElse(null);
        if (profile != null) {
            profile.setCiHash(kyc.getCiHash());
            profile.setVerifiedAt(kyc.getVerifiedAt());
            userProfileRepository.save(profile);
        }

        return toResponse(kyc);
    }

    private KycResponse verifyEmailOtp(User user, KycVerification kyc, String submittedCode) {
        int attempts = kyc.getAttemptCount() == null ? 0 : kyc.getAttemptCount();
        if (attempts >= MAX_ATTEMPTS) {
            kyc.setStatus(KycStatus.FAILED);
            kycRepository.save(kyc);
            throw new BadRequestException("인증 시도 횟수를 초과했습니다. 다시 요청해 주세요.");
        }

        boolean matched = kyc.getCodeHash() != null
                && passwordEncoder.matches(submittedCode, kyc.getCodeHash());
        if (!matched) {
            kyc.setAttemptCount(attempts + 1);
            kycRepository.save(kyc);
            throw new BadRequestException("인증번호가 올바르지 않습니다.");
        }

        kyc.setStatus(KycStatus.VERIFIED);
        kyc.setVerifiedAt(LocalDateTime.now());
        // 이메일 확인은 실명(CI/DI)을 산출하지 않으므로 프로필의 인증 일시만 갱신한다.
        kycRepository.save(kyc);

        UserProfile profile = userProfileRepository.findByUserId(user.getId()).orElse(null);
        if (profile != null) {
            profile.setVerifiedAt(kyc.getVerifiedAt());
            userProfileRepository.save(profile);
        }

        return toResponse(kyc);
    }

    private boolean isEmailMethod(String method) {
        return METHOD_EMAIL.equalsIgnoreCase(method);
    }

    private String generateCode() {
        return String.format("%06d", RANDOM.nextInt(1_000_000));
    }

    private KycResponse toResponse(KycVerification kyc) {
        return KycResponse.builder()
                .id(kyc.getId())
                .requestId(kyc.getRequestId())
                .method(kyc.getMethod())
                .status(kyc.getStatus())
                .verifiedAt(kyc.getVerifiedAt())
                .expiresAt(kyc.getExpiresAt())
                .build();
    }
}
