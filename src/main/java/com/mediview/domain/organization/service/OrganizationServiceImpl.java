package com.mediview.domain.organization.service;

import com.mediview.domain.enums.DoctorVerificationStatus;
import com.mediview.domain.enums.OrganizationStatus;
import com.mediview.domain.enums.UserRole;
import com.mediview.domain.exception.BadRequestException;
import com.mediview.domain.exception.NotFoundException;
import com.mediview.domain.organization.dto.*;
import com.mediview.domain.organization.entity.DoctorProfile;
import com.mediview.domain.organization.entity.Organization;
import com.mediview.domain.organization.repository.DoctorProfileRepository;
import com.mediview.domain.organization.repository.OrganizationRepository;
import com.mediview.domain.user.entity.User;
import com.mediview.domain.user.entity.UserProfile;
import com.mediview.domain.user.repository.UserProfileRepository;
import com.mediview.domain.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OrganizationServiceImpl implements OrganizationService {

    private final OrganizationRepository organizationRepository;
    private final DoctorProfileRepository doctorProfileRepository;
    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;

    @Override
    @Transactional
    public OrganizationResponse createOrganization(OrganizationCreateRequest request) {
        if (organizationRepository.existsByBizNo(request.getBizNo())) {
            throw new BadRequestException("Business number already registered: " + request.getBizNo());
        }

        Organization org = Organization.builder()
                .name(request.getName())
                .type(request.getType())
                .bizNo(request.getBizNo())
                .address(request.getAddress())
                .phone(request.getPhone())
                .build();
        organizationRepository.save(org);

        return toResponse(org);
    }

    @Override
    public List<OrganizationResponse> getAllOrganizations() {
        return organizationRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    public Page<OrganizationResponse> getOrganizations(String q, org.springframework.data.domain.Pageable pageable) {
        String kw = (q != null && !q.isBlank()) ? q.trim() : null;
        return organizationRepository.searchForAdmin(kw, pageable).map(this::toResponse);
    }

    @Override
    @Transactional
    public DoctorProfileResponse inviteDoctor(Long organizationId, DoctorInviteRequest request) {
        Organization org = organizationRepository.findById(organizationId)
                .orElseThrow(() -> new NotFoundException("Organization not found: " + organizationId));

        User user = userRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> new NotFoundException("User not found: " + request.getEmail()));

        if (user.getRole() != UserRole.DOCTOR) {
            throw new BadRequestException("User is not a doctor");
        }

        if (doctorProfileRepository.findByUserId(user.getId()).isPresent()) {
            throw new BadRequestException("Doctor profile already exists for this user");
        }

        DoctorProfile dp = DoctorProfile.builder()
                .user(user)
                .organization(org)
                .licenseNoHash(request.getLicenseNo())
                .specialty(request.getSpecialty())
                .build();
        doctorProfileRepository.save(dp);

        return toDoctorResponse(dp);
    }

    @Override
    @Transactional
    public OrganizationResponse approveOrganization(Long organizationId) {
        return changeOrgStatus(organizationId, OrganizationStatus.APPROVED);
    }

    @Override
    @Transactional
    public OrganizationResponse rejectOrganization(Long organizationId) {
        return changeOrgStatus(organizationId, OrganizationStatus.REJECTED);
    }

    @Override
    @Transactional
    public OrganizationResponse suspendOrganization(Long organizationId) {
        return changeOrgStatus(organizationId, OrganizationStatus.SUSPENDED);
    }

    private OrganizationResponse changeOrgStatus(Long organizationId, OrganizationStatus status) {
        Organization org = organizationRepository.findById(organizationId)
                .orElseThrow(() -> new NotFoundException("Organization not found: " + organizationId));
        org.setStatus(status);
        organizationRepository.save(org);
        return toResponse(org);
    }

    @Override
    @Transactional
    public DoctorProfileResponse verifyDoctor(Long doctorProfileId) {
        DoctorProfile dp = doctorProfileRepository.findById(doctorProfileId)
                .orElseThrow(() -> new NotFoundException("Doctor profile not found: " + doctorProfileId));
        dp.setVerificationStatus(DoctorVerificationStatus.VERIFIED);
        dp.setVerifiedAt(LocalDateTime.now());
        doctorProfileRepository.save(dp);
        return toDoctorResponse(dp);
    }

    @Override
    @Transactional
    public DoctorProfileResponse rejectDoctor(Long doctorProfileId) {
        DoctorProfile dp = doctorProfileRepository.findById(doctorProfileId)
                .orElseThrow(() -> new NotFoundException("Doctor profile not found: " + doctorProfileId));
        dp.setVerificationStatus(DoctorVerificationStatus.REJECTED);
        dp.setVerifiedAt(null);
        doctorProfileRepository.save(dp);
        return toDoctorResponse(dp);
    }

    @Override
    public List<AdminDoctorResponse> listDoctorsForAdmin(DoctorVerificationStatus status) {
        return toAdminDoctorResponses(doctorProfileRepository.findForAdmin(status));
    }

    @Override
    public Page<AdminDoctorResponse> listDoctorsForAdmin(DoctorVerificationStatus status, String q,
                                                         org.springframework.data.domain.Pageable pageable) {
        String kw = (q != null && !q.isBlank()) ? q.trim() : null;
        Page<DoctorProfile> page = doctorProfileRepository.findForAdmin(status, kw, pageable);
        List<AdminDoctorResponse> mapped = toAdminDoctorResponses(page.getContent());
        return new org.springframework.data.domain.PageImpl<>(mapped, pageable, page.getTotalElements());
    }

    /** 의료진 프로필을 관리자 응답으로 변환(이름 배치 조회). */
    private List<AdminDoctorResponse> toAdminDoctorResponses(List<DoctorProfile> profiles) {
        List<Long> userIds = profiles.stream().map(dp -> dp.getUser().getId()).distinct().toList();
        Map<Long, String> nameByUserId = userIds.isEmpty() ? Map.of()
                : userProfileRepository.findByUserIdIn(userIds).stream()
                .collect(Collectors.toMap(up -> up.getUser().getId(), UserProfile::getName, (a, b) -> a));

        return profiles.stream()
                .map(dp -> AdminDoctorResponse.builder()
                        .id(dp.getId())
                        .userId(dp.getUser().getId())
                        .name(nameByUserId.get(dp.getUser().getId()))
                        .email(dp.getUser().getEmail())
                        .specialty(dp.getSpecialty())
                        .organizationId(dp.getOrganization().getId())
                        .organizationName(dp.getOrganization().getName())
                        .organizationStatus(dp.getOrganization().getStatus())
                        .verificationStatus(dp.getVerificationStatus())
                        .build())
                .toList();
    }

    private OrganizationResponse toResponse(Organization org) {
        return OrganizationResponse.builder()
                .id(org.getId())
                .name(org.getName())
                .type(org.getType())
                .bizNo(org.getBizNo())
                .status(org.getStatus())
                .address(org.getAddress())
                .phone(org.getPhone())
                .build();
    }

    private DoctorProfileResponse toDoctorResponse(DoctorProfile dp) {
        return DoctorProfileResponse.builder()
                .id(dp.getId())
                .userId(dp.getUser().getId())
                .email(dp.getUser().getEmail())
                .organizationId(dp.getOrganization().getId())
                .organizationName(dp.getOrganization().getName())
                .specialty(dp.getSpecialty())
                .verificationStatus(dp.getVerificationStatus())
                .verifiedAt(dp.getVerifiedAt())
                .build();
    }
}
