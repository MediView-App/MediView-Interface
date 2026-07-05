package com.mediview.domain.doctor.service;

import com.mediview.domain.doctor.dto.PublicDoctorResponse;
import com.mediview.domain.enums.DoctorVerificationStatus;
import com.mediview.domain.enums.OrganizationStatus;
import com.mediview.domain.exception.NotFoundException;
import com.mediview.domain.organization.entity.DoctorProfile;
import com.mediview.domain.organization.repository.DoctorProfileRepository;
import com.mediview.domain.user.entity.UserProfile;
import com.mediview.domain.user.repository.UserProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 환자용 의료진 조회. 검증된(VERIFIED) + 승인 기관(APPROVED) 소속 의료진만 노출한다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DoctorQueryService {

    private final DoctorProfileRepository doctorProfileRepository;
    private final UserProfileRepository userProfileRepository;

    public List<PublicDoctorResponse> listBookable(String specialty) {
        List<DoctorProfile> profiles = doctorProfileRepository.findBookable(
                DoctorVerificationStatus.VERIFIED, OrganizationStatus.APPROVED);

        if (StringUtils.hasText(specialty)) {
            profiles = profiles.stream()
                    .filter(dp -> specialty.equalsIgnoreCase(dp.getSpecialty()))
                    .toList();
        }

        // 이름은 UserProfile 에서 배치 조회(N+1 방지)
        List<Long> userIds = profiles.stream().map(dp -> dp.getUser().getId()).toList();
        Map<Long, String> nameByUserId = userProfileRepository.findByUserIdIn(userIds).stream()
                .collect(Collectors.toMap(up -> up.getUser().getId(), UserProfile::getName, (a, b) -> a));

        return profiles.stream()
                .map(dp -> toResponse(dp, nameByUserId.get(dp.getUser().getId())))
                .toList();
    }

    public PublicDoctorResponse getBookable(Long profileId) {
        DoctorProfile dp = doctorProfileRepository.findById(profileId)
                .orElseThrow(() -> new NotFoundException("Doctor not found: " + profileId));

        if (dp.getVerificationStatus() != DoctorVerificationStatus.VERIFIED
                || dp.getOrganization().getStatus() != OrganizationStatus.APPROVED) {
            throw new NotFoundException("Doctor not available: " + profileId);
        }

        String name = userProfileRepository.findByUserId(dp.getUser().getId())
                .map(UserProfile::getName)
                .orElse(null);
        return toResponse(dp, name);
    }

    private PublicDoctorResponse toResponse(DoctorProfile dp, String name) {
        return PublicDoctorResponse.builder()
                .id(dp.getId())
                .userId(dp.getUser().getId())
                .name(name)
                .specialty(dp.getSpecialty())
                .organizationId(dp.getOrganization().getId())
                .organizationName(dp.getOrganization().getName())
                .verified(dp.getVerificationStatus() == DoctorVerificationStatus.VERIFIED)
                .build();
    }
}
